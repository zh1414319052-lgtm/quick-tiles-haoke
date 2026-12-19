package com.flxholle.quicktiles.updates

import com.flxholle.quicktiles.updates.HaokeUpdateModels.Availability
import com.flxholle.quicktiles.updates.HaokeUpdateModels.CheckResult
import com.flxholle.quicktiles.updates.HaokeUpdateModels.Checkpoint
import com.flxholle.quicktiles.updates.HaokeUpdateModels.Config
import com.flxholle.quicktiles.updates.HaokeUpdateModels.Device
import com.flxholle.quicktiles.updates.HaokeUpdateModels.HaokeUpdateError
import com.flxholle.quicktiles.updates.HaokeUpdateModels.Release
import com.flxholle.quicktiles.updates.HaokeUpdateModels.ResultKind
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Stateful Haoke Android v2 signed update client.
 * - Scoped persistence per softwareId/applicationId/channel/certificateSha256
 * - 1-minute automatic check debounce (manual bypasses debounce & suppression, never security)
 * - Bounded foreground retries (max 2 retries per foreground session: 60s then 300s)
 * - Single-flight deduplication with manual promotion
 * - Synchronous present() boundary with fail-closed persistence & rollback
 * - 24h Later snooze & indefinite per-version ignore
 */
class HaokeUpdateClient(
    val config: Config,
    private val device: Device,
    private val store: Store,
    private val fetcher: HaokeUpdateTransport.Fetcher,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val timeoutMs: Int = HaokeUpdateTransport.DEFAULT_TIMEOUT_MS,
) {
    interface Store {
        fun load(scope: String): String?

        fun save(scope: String, json: String)
    }

    interface OfferPresenter {
        fun show(release: Release)
    }

    interface RetryScheduler {
        fun schedule(delayMs: Long, task: Runnable)

        fun cancel()
    }

    private data class PersistedState(
        var scope: String,
        var checkpoint: Checkpoint? = null,
        var lastCheckAt: Long? = null,
        var promptedVersionCode: Long? = null,
        var ignoredVersionCode: Long? = null,
        var snoozedVersionCode: Long? = null,
        var snoozedUntil: Long = 0L,
    )

    private data class ActiveOffer(
        val release: Release,
        val expiresAtMs: Long,
        val generation: Int,
    )

    private class Flight(
        val generation: Int,
        @Volatile var manual: Boolean,
    ) {
        val cancelled = AtomicBoolean(false)
    }

    val scope: String

    private val lock = Any()
    private var foreground = false
    private var canPrompt = false
    private var generation = 0
    private var inFlight: Flight? = null
    private var currentOffer: ActiveOffer? = null
    private var offerOpen = false
    private var foregroundRetries = 0

    init {
        HaokeUpdateValidator.validateConfig(config, device)
        if (timeoutMs < 1 || timeoutMs > HaokeUpdateTransport.DEFAULT_TIMEOUT_MS) {
            throw HaokeUpdateError("INVALID_TRANSPORT")
        }
        scope = HaokeUpdateValidator.computeScope(config)
    }

    fun setLifecycle(nextForeground: Boolean, nextCanPrompt: Boolean) {
        synchronized(lock) {
            if (!foreground && nextForeground) {
                foregroundRetries = 0
                offerOpen = false
            }
            if (nextForeground != foreground || nextCanPrompt != canPrompt) {
                cancelLocked()
            }
            foreground = nextForeground
            canPrompt = nextCanPrompt
        }
    }

    fun isEligibleForAutomatic(): Boolean {
        synchronized(lock) {
            if (!foreground || !canPrompt || offerOpen || inFlight != null) return false
            val state = runCatching { loadState() }.getOrNull() ?: return false
            val now = clock()
            val last = state.lastCheckAt ?: return true
            return (now - last) >= HaokeUpdateValidator.AUTOMATIC_INTERVAL_MS || now < last
        }
    }

    fun checkNow(
        manual: Boolean,
        presenter: OfferPresenter? = null,
        retryScheduler: RetryScheduler? = null,
    ): CheckResult {
        val flight: Flight
        synchronized(lock) {
            if (!manual) {
                if (!foreground || !canPrompt || offerOpen) {
                    return CheckResult(ResultKind.SKIPPED)
                }
                val state = runCatching { loadState() }.getOrNull()
                    ?: return CheckResult(ResultKind.FAILED, errorCode = "STORAGE_ERROR")
                val now = clock()
                val last = state.lastCheckAt
                if (last != null && now >= last && (now - last) < HaokeUpdateValidator.AUTOMATIC_INTERVAL_MS) {
                    return CheckResult(ResultKind.SKIPPED)
                }
            }
            val existing = inFlight
            if (existing != null) {
                if (manual) existing.manual = true
                return CheckResult(ResultKind.SKIPPED)
            }
            flight = Flight(generation, manual)
            inFlight = flight
        }

        return try {
            val url = HaokeUpdateValidator.updateFeedUrl(config)
            val response = fetcher.fetch(url, timeoutMs)
            val now = clock()

            if (flight.cancelled.get()) {
                return CheckResult(ResultKind.SKIPPED)
            }

            if (response.statusCode == 404) {
                synchronized(lock) {
                    val state = loadState()
                    state.lastCheckAt = now
                    saveState(state)
                }
                return CheckResult(ResultKind.CHANNEL_NOT_READY)
            }

            val result: CheckResult
            var releaseToShow: Release? = null
            synchronized(lock) {
                if (flight.cancelled.get()) {
                    return CheckResult(ResultKind.SKIPPED)
                }
                val state = loadState()
                val verified = HaokeUpdateValidator.verifyEnvelope(
                    envelopeText = response.body,
                    config = config,
                    device = device,
                    checkpoint = state.checkpoint,
                    nowMs = now,
                )
                state.checkpoint = verified.checkpoint
                state.lastCheckAt = now
                foregroundRetries = 0
                retryScheduler?.cancel()

                when (verified.availability) {
                    Availability.NONE, Availability.WITHDRAWN, Availability.CURRENT -> {
                        saveState(state)
                        result = CheckResult(ResultKind.UP_TO_DATE)
                    }
                    Availability.INCOMPATIBLE -> {
                        saveState(state)
                        result = CheckResult(ResultKind.INCOMPATIBLE, release = verified.release)
                    }
                    Availability.AVAILABLE -> {
                        val rel = verified.release!!
                        if (!flight.manual && isSuppressed(state, rel.versionCode, now)) {
                            saveState(state)
                            result = CheckResult(ResultKind.SUPPRESSED, release = rel)
                        } else {
                            if (!flight.manual && (!foreground || !canPrompt || offerOpen)) {
                                saveState(state)
                                result = CheckResult(ResultKind.SKIPPED, release = rel)
                            } else {
                                saveState(state)
                                currentOffer = ActiveOffer(rel, verified.expiresAtMs, flight.generation)
                                releaseToShow = rel
                                result = CheckResult(ResultKind.UPDATE_AVAILABLE, release = rel)
                            }
                        }
                    }
                }
            }

            if (releaseToShow != null && presenter != null) {
                present(releaseToShow!!, presenter, flight.manual)
            }
            result
        } catch (e: HaokeUpdateError) {
            handleRetryIfEligible(flight, retryScheduler)
            CheckResult(ResultKind.FAILED, errorCode = e.code)
        } catch (_: RuntimeException) {
            handleRetryIfEligible(flight, retryScheduler)
            CheckResult(ResultKind.FAILED, errorCode = "UNEXPECTED_ERROR")
        } finally {
            synchronized(lock) {
                if (inFlight === flight) {
                    inFlight = null
                }
            }
        }
    }

    fun present(release: Release, presenter: OfferPresenter, manual: Boolean): Boolean {
        val snapshot: PersistedState
        synchronized(lock) {
            val offer = currentOffer ?: return false
            if (offer.release.versionCode != release.versionCode) return false
            if (offer.generation != generation || clock() >= offer.expiresAtMs) return false
            if (!manual && (!foreground || !canPrompt || offerOpen)) return false
            val state = loadState()
            if (!manual && isSuppressed(state, release.versionCode, clock())) return false
            snapshot = state.copy()
            state.promptedVersionCode = release.versionCode
            try {
                saveState(state)
            } catch (_: RuntimeException) {
                return false
            }
            offerOpen = true
        }

        return try {
            presenter.show(release)
            true
        } catch (_: RuntimeException) {
            synchronized(lock) {
                offerOpen = false
                runCatching { saveState(snapshot) }
            }
            false
        }
    }

    fun dismissOfferLater(versionCode: Long) {
        synchronized(lock) {
            offerOpen = false
            val state = loadState()
            state.snoozedVersionCode = versionCode
            state.snoozedUntil = clock() + HaokeUpdateValidator.DAY_MS
            saveState(state)
        }
    }

    fun dismissOfferIgnore(versionCode: Long) {
        synchronized(lock) {
            offerOpen = false
            val state = loadState()
            state.ignoredVersionCode = versionCode
            saveState(state)
        }
    }

    fun onOfferClosed() {
        synchronized(lock) {
            offerOpen = false
        }
    }

    private fun handleRetryIfEligible(flight: Flight, retryScheduler: RetryScheduler?) {
        if (retryScheduler == null || flight.manual) return
        val delayMs: Long
        synchronized(lock) {
            if (!foreground || !canPrompt || flight.cancelled.get() || foregroundRetries >= MAX_FOREGROUND_RETRIES) {
                return
            }
            delayMs = if (foregroundRetries == 0) RETRY_FIRST_DELAY_MS else RETRY_SECOND_DELAY_MS
            foregroundRetries++
        }
        retryScheduler.schedule(delayMs) {
            checkNow(manual = false, retryScheduler = retryScheduler)
        }
    }

    private fun isSuppressed(state: PersistedState, versionCode: Long, nowMs: Long): Boolean {
        val ignored = state.ignoredVersionCode
        if (ignored != null && versionCode <= ignored) return true
        val snoozed = state.snoozedVersionCode
        if (snoozed != null && versionCode <= snoozed && nowMs < state.snoozedUntil) return true
        return false
    }

    private fun cancelLocked() {
        generation++
        inFlight?.cancelled?.set(true)
        currentOffer = null
    }

    private fun loadState(): PersistedState {
        val raw = store.load(scope) ?: return PersistedState(scope)
        val map = try {
            StrictJson.parseObject(raw)
        } catch (_: IllegalArgumentException) {
            return PersistedState(scope)
        }
        if (map["scope"] != scope) return PersistedState(scope)
        @Suppress("UNCHECKED_CAST")
        val cpMap = map["checkpoint"] as? Map<String, Any?>
        val checkpoint = if (cpMap != null) {
            val rev = cpMap["revision"] as? Long
            val digest = cpMap["digest"] as? String
            val maxVer = cpMap["maxVersionCode"] as? Long
            if (rev != null && digest != null && maxVer != null) {
                Checkpoint(rev, digest, maxVer)
            } else {
                null
            }
        } else {
            null
        }
        return PersistedState(
            scope = scope,
            checkpoint = checkpoint,
            lastCheckAt = map["lastCheckAt"] as? Long,
            promptedVersionCode = map["promptedVersionCode"] as? Long,
            ignoredVersionCode = map["ignoredVersionCode"] as? Long,
            snoozedVersionCode = map["snoozedVersionCode"] as? Long,
            snoozedUntil = (map["snoozedUntil"] as? Long) ?: 0L,
        )
    }

    private fun saveState(state: PersistedState) {
        val obj = LinkedHashMap<String, Any?>()
        obj["scope"] = state.scope
        obj["checkpoint"] = state.checkpoint?.let {
            LinkedHashMap<String, Any>().apply {
                put("revision", it.revision)
                put("digest", it.digest)
                put("maxVersionCode", it.maxVersionCode)
            }
        }
        obj["lastCheckAt"] = state.lastCheckAt
        obj["promptedVersionCode"] = state.promptedVersionCode
        obj["ignoredVersionCode"] = state.ignoredVersionCode
        obj["snoozedVersionCode"] = state.snoozedVersionCode
        obj["snoozedUntil"] = state.snoozedUntil
        store.save(scope, StrictJson.canonicalize(obj))
    }

    companion object {
        const val RETRY_FIRST_DELAY_MS = 60_000L
        const val RETRY_SECOND_DELAY_MS = 300_000L
        const val MAX_FOREGROUND_RETRIES = 2
    }
}
