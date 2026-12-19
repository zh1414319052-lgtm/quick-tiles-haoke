package com.flxholle.quicktiles.updates

import com.flxholle.quicktiles.updates.HaokeUpdateModels.Availability
import com.flxholle.quicktiles.updates.HaokeUpdateModels.Checkpoint
import com.flxholle.quicktiles.updates.HaokeUpdateModels.Config
import com.flxholle.quicktiles.updates.HaokeUpdateModels.Device
import com.flxholle.quicktiles.updates.HaokeUpdateModels.HaokeUpdateError
import com.flxholle.quicktiles.updates.HaokeUpdateModels.Release
import com.flxholle.quicktiles.updates.HaokeUpdateModels.VerificationResult
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.util.Arrays
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone
import java.util.regex.Pattern

/**
 * Strict Android v2 signed update envelope & payload validator.
 * Compatible with Android API 16+ (uses Charset.forName("UTF-8")) and JVM unit tests.
 */
object HaokeUpdateValidator {
    const val PINNED_KEY_ID = "haoke-updates-000ef7a45a5a58d5"
    const val PINNED_PUBLIC_KEY_B64 = "+8cSV1C+t+6GipgPi3a2zjZ4T3W/Z+tZDKzzO4tQXOY="

    const val DAY_MS = 86_400_000L
    const val AUTOMATIC_INTERVAL_MS = 60_000L
    const val MAX_ENVELOPE_BYTES = 65_536
    const val MAX_PAYLOAD_BYTES = 32_768
    const val CLOCK_SKEW_MS = 300_000L

    val UTF8: Charset = Charset.forName("UTF-8")

    private val ANDROID_ARCHS = setOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
    private val ID_RE = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_-]{0,79}$")
    private val ANDROID_APP_ID_RE = Pattern.compile("^[a-z][a-z0-9_]*(?:\\.[a-z][a-z0-9_]*)+$")
    private val HEX64_RE = Pattern.compile("^[a-f0-9]{64}$")
    private val ANDROID_OS_RE = Pattern.compile("^\\d{1,3}$")
    private val ISO_UTC_MS_RE =
        Pattern.compile("^(\\d{4})-(\\d{2})-(\\d{2})T(\\d{2}):(\\d{2}):(\\d{2})\\.(\\d{3})Z$")
    private val BASE64_RE =
        Pattern.compile("^(?:[A-Za-z0-9+/]{4})*(?:[A-Za-z0-9+/]{2}==|[A-Za-z0-9+/]{3}=)?$")

    private val B64_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray()
    private val B64_REVERSE = IntArray(128) { -1 }.apply {
        B64_ALPHABET.forEachIndexed { idx, c -> this[c.code] = idx }
    }

    fun updateFeedUrl(config: Config): String {
        return "https://haoke.org/api/client-updates/v2/Android/${encodeSegment(config.applicationId)}/${config.channel}"
    }

    fun expectedPageUrl(config: Config, releaseId: String): String {
        return "https://haoke.org/software/${encodeSegment(config.softwareId)}/releases/v2/Android/${config.channel}/${encodeSegment(releaseId)}"
    }

    fun expectedActionUrl(config: Config, releaseId: String): String {
        return "https://haoke.org/api/client-updates/v2/releases/${encodeSegment(config.softwareId)}/Android/${config.channel}/${encodeSegment(releaseId)}/download"
    }

    fun validateConfig(config: Config, device: Device) {
        requireCheck(
            ID_RE.matcher(config.softwareId).matches() &&
                config.applicationId.length <= 128 &&
                ANDROID_APP_ID_RE.matcher(config.applicationId).matches() &&
                config.platform == "Android" &&
                (config.channel == "stable" || config.channel == "qa"),
            "INVALID_CONFIGURATION",
        )
        requireCheck(HEX64_RE.matcher(config.certificateSha256).matches(), "INVALID_IDENTITY")
        requireCheck(config.publicKeys.isNotEmpty(), "MISSING_PIN")
        for ((keyId, pubB64) in config.publicKeys) {
            requireCheck(keyId.isNotEmpty(), "MISSING_PIN")
            decodeBase64Strict(pubB64, 32, 32)
        }
        requireCheck(
            device.versionCode >= 0L &&
                device.architecture in ANDROID_ARCHS &&
                ANDROID_OS_RE.matcher(device.osVersion).matches(),
            "INVALID_DEVICE",
        )
    }

    fun verifyEnvelope(
        envelopeText: String,
        config: Config,
        device: Device,
        checkpoint: Checkpoint?,
        nowMs: Long,
    ): VerificationResult {
        validateConfig(config, device)
        val envelopeUtf8 = envelopeText.toByteArray(UTF8)
        requireCheck(envelopeUtf8.size <= MAX_ENVELOPE_BYTES, "INVALID_ENVELOPE")

        val envelope = try {
            StrictJson.parseObject(envelopeText)
        } catch (_: IllegalArgumentException) {
            throw HaokeUpdateError("INVALID_ENVELOPE")
        }

        requireExactKeys(envelope, "algorithm", "keyId", "payload", "signature")
        val algorithm = asString(envelope["algorithm"])
        val keyId = asString(envelope["keyId"])
        val pinnedPubB64 = if (keyId != null) config.publicKeys[keyId] else null
        requireCheck(algorithm == "Ed25519" && pinnedPubB64 != null, "UNTRUSTED_KEY")

        val payloadBytes = decodeBase64Strict(asString(envelope["payload"]), -1, MAX_PAYLOAD_BYTES)
        val signatureBytes = decodeBase64Strict(asString(envelope["signature"]), 64, 64)
        val pinnedKeyBytes = decodeBase64Strict(pinnedPubB64, 32, 32)

        val verified = try {
            Ed25519Verifier.verify(pinnedKeyBytes, payloadBytes, signatureBytes)
        } catch (_: RuntimeException) {
            throw HaokeUpdateError("CRYPTO_UNAVAILABLE")
        }
        requireCheck(verified, "INVALID_SIGNATURE")

        val payloadText = decodeUtf8Strict(payloadBytes)
        val payload = try {
            StrictJson.parseObject(payloadText)
        } catch (_: IllegalArgumentException) {
            throw HaokeUpdateError("INVALID_PAYLOAD")
        }

        requireExactKeys(
            payload,
            "schemaVersion",
            "platform",
            "softwareId",
            "applicationId",
            "channel",
            "identity",
            "revision",
            "issuedAt",
            "expiresAt",
            "status",
            "release",
        )

        val schemaVersion = requireNonNegInt(payload["schemaVersion"], "UNKNOWN_SCHEMA")
        requireCheck(schemaVersion == 2L, "UNKNOWN_SCHEMA")

        requireCheck(
            config.softwareId == asString(payload["softwareId"]) &&
                config.applicationId == asString(payload["applicationId"]) &&
                config.platform == asString(payload["platform"]) &&
                config.channel == asString(payload["channel"]),
            "IDENTITY_MISMATCH",
        )

        val identity = asObject(payload["identity"]) ?: throw HaokeUpdateError("INVALID_IDENTITY")
        requireExactKeys(identity, "kind", "certificateSha256")
        val idKind = asString(identity["kind"])
        val idCert = asString(identity["certificateSha256"])
        requireCheck(idKind == "android" && idCert != null && HEX64_RE.matcher(idCert).matches(), "INVALID_IDENTITY")
        requireCheck(config.certificateSha256 == idCert, "IDENTITY_MISMATCH")

        val revision = requireNonNegInt(payload["revision"], "INVALID_STATE")
        val status = asString(payload["status"])
        requireCheck(status == "none" || status == "published" || status == "withdrawn", "INVALID_STATE")

        val issuedAtMs = parseUtcIsoMillis(asString(payload["issuedAt"]))
        val expiresAtMs = parseUtcIsoMillis(asString(payload["expiresAt"]))
        requireCheck(
            issuedAtMs <= nowMs + CLOCK_SKEW_MS &&
                expiresAtMs > nowMs &&
                expiresAtMs > issuedAtMs &&
                (expiresAtMs - issuedAtMs) <= 2L * DAY_MS,
            "EXPIRED_OR_FUTURE",
        )

        val availability: Availability
        var parsedRelease: Release? = null
        val rawRelease = payload["release"]
        if (status != "published") {
            requireCheck(
                rawRelease == null && (if (status == "none") revision == 0L else revision > 0L),
                "INVALID_STATE",
            )
            availability = if (status == "none") Availability.NONE else Availability.WITHDRAWN
        } else {
            requireCheck(revision > 0L, "INVALID_STATE")
            val rel = asObject(rawRelease) ?: throw HaokeUpdateError("INVALID_RELEASE")
            requireExactKeys(
                rel,
                "releaseId",
                "softwareId",
                "versionCode",
                "versionName",
                "publishedAt",
                "notes",
                "pageUrl",
                "artifact",
            )

            val releaseId = asString(rel["releaseId"])
            val relSoftwareId = asString(rel["softwareId"])
            val versionCode = requireIntMin(rel["versionCode"], 1L, "INVALID_RELEASE")
            val versionName = asString(rel["versionName"])
            requireCheck(
                releaseId != null &&
                    ID_RE.matcher(releaseId).matches() &&
                    config.softwareId == relSoftwareId &&
                    versionName != null &&
                    isSafePlainText(versionName, 80) &&
                    versionName.trim().isNotEmpty(),
                "INVALID_RELEASE",
            )

            val publishedAt = asString(rel["publishedAt"])!!
            val publishedAtMs = parseUtcIsoMillis(publishedAt)
            requireCheck(publishedAtMs <= issuedAtMs + CLOCK_SKEW_MS, "INVALID_TIME")

            val notes = asObject(rel["notes"]) ?: throw HaokeUpdateError("INVALID_NOTES")
            requireExactKeys(notes, "zh", "en")
            val notesZh = asString(notes["zh"])
            val notesEn = asString(notes["en"])
            requireCheck(
                notesZh != null &&
                    notesEn != null &&
                    isSafePlainText(notesZh, 4000) &&
                    isSafePlainText(notesEn, 4000),
                "INVALID_NOTES",
            )

            val artifact = asObject(rel["artifact"]) ?: throw HaokeUpdateError("INVALID_ARTIFACT")
            requireExactKeys(
                artifact,
                "distribution",
                "sha256",
                "sizeBytes",
                "minOS",
                "architectures",
                "actionUrl",
            )

            val pageUrl = asString(rel["pageUrl"])
            val actionUrl = asString(artifact["actionUrl"])
            requireCheck(
                expectedPageUrl(config, releaseId!!) == pageUrl &&
                    expectedActionUrl(config, releaseId) == actionUrl,
                "UNTRUSTED_URL",
            )

            val distribution = asString(artifact["distribution"])
            requireCheck(distribution == "direct", "DISTRIBUTION_MISMATCH")

            val artifactSha256 = asString(artifact["sha256"])
            val sizeBytes = requireIntMin(artifact["sizeBytes"], 1L, "INVALID_ARTIFACT")
            requireCheck(artifactSha256 != null && HEX64_RE.matcher(artifactSha256).matches(), "INVALID_ARTIFACT")

            val minOS = asString(artifact["minOS"])
            requireCheck(minOS != null && ANDROID_OS_RE.matcher(minOS).matches(), "INVALID_OS_VERSION")

            val archList = parseUniqueAndroidArchs(artifact["architectures"])
            parsedRelease = Release(
                releaseId = releaseId,
                softwareId = relSoftwareId!!,
                versionCode = versionCode,
                versionName = versionName!!,
                publishedAt = publishedAt,
                notesZh = notesZh!!,
                notesEn = notesEn!!,
                pageUrl = pageUrl!!,
                distribution = distribution!!,
                sha256 = artifactSha256!!,
                sizeBytes = sizeBytes,
                minOS = minOS!!,
                architectures = archList,
                actionUrl = actionUrl!!,
            )

            val deviceApi = device.osVersion.toInt()
            val minApi = minOS.toInt()
            availability = when {
                versionCode <= device.versionCode -> Availability.CURRENT
                device.architecture !in archList || deviceApi < minApi -> Availability.INCOMPATIBLE
                else -> Availability.AVAILABLE
            }
        }

        val business = LinkedHashMap(payload)
        business.remove("issuedAt")
        business.remove("expiresAt")
        val digest = sha256Hex(StrictJson.canonicalize(business).toByteArray(UTF8))
        val nextCheckpoint = acceptCheckpoint(revision, parsedRelease, digest, checkpoint)

        return VerificationResult(
            revision = revision,
            issuedAtMs = issuedAtMs,
            expiresAtMs = expiresAtMs,
            status = status!!,
            availability = availability,
            release = parsedRelease,
            checkpoint = nextCheckpoint,
        )
    }

    fun acceptCheckpoint(
        revision: Long,
        release: Release?,
        digest: String,
        previous: Checkpoint?,
    ): Checkpoint {
        if (previous != null) {
            requireCheck(
                previous.revision >= 0L &&
                    HEX64_RE.matcher(previous.digest).matches() &&
                    previous.maxVersionCode >= 0L,
                "INVALID_CHECKPOINT",
            )
            requireCheck(revision >= previous.revision, "REVISION_ROLLBACK")
            requireCheck(revision != previous.revision || digest == previous.digest, "REVISION_CONTENT_CHANGED")
            if (release != null) {
                requireCheck(release.versionCode >= previous.maxVersionCode, "VERSION_ROLLBACK")
            }
        }
        val maxVer = maxOf(previous?.maxVersionCode ?: 0L, release?.versionCode ?: 0L)
        return Checkpoint(revision, digest, maxVer)
    }

    fun computeScope(config: Config): String {
        val scopeObj = LinkedHashMap<String, Any>()
        scopeObj["softwareId"] = config.softwareId
        scopeObj["applicationId"] = config.applicationId
        scopeObj["platform"] = config.platform
        scopeObj["channel"] = config.channel
        scopeObj["identity"] = config.identityMap()
        return "haoke-updates:v2:${StrictJson.canonicalize(scopeObj)}"
    }

    fun decodeBase64Strict(value: String?, exactLen: Int, maxLen: Int): ByteArray {
        val maxEncoded = ((maxLen + 2) / 3) * 4
        requireCheck(value != null && value.length <= maxEncoded && BASE64_RE.matcher(value).matches(), "INVALID_BASE64")
        val str = value!!
        if (str.isEmpty()) {
            requireCheck(exactLen <= 0, "INVALID_BASE64")
            return ByteArray(0)
        }
        val pad = when {
            str.endsWith("==") -> 2
            str.endsWith("=") -> 1
            else -> 0
        }
        val outLen = (str.length / 4) * 3 - pad
        requireCheck(outLen <= maxLen && (exactLen <= 0 || outLen == exactLen), "INVALID_BASE64")
        val out = ByteArray(outLen)
        var outIdx = 0
        var i = 0
        while (i < str.length) {
            val c0 = b64Val(str[i])
            val c1 = b64Val(str[i + 1])
            val ch2 = str[i + 2]
            val ch3 = str[i + 3]
            val c2 = if (ch2 == '=') 0 else b64Val(ch2)
            val c3 = if (ch3 == '=') 0 else b64Val(ch3)
            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            out[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
            if (ch2 != '=') out[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
            if (ch3 != '=') out[outIdx++] = (triple and 0xFF).toByte()
            i += 4
        }
        requireCheck(encodeBase64(out) == str, "INVALID_BASE64")
        return out
    }

    fun encodeBase64(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i++].toInt() and 0xFF
            val has1 = i < bytes.size
            val b1 = if (has1) bytes[i++].toInt() and 0xFF else 0
            val has2 = i < bytes.size
            val b2 = if (has2) bytes[i++].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(B64_ALPHABET[(triple ushr 18) and 0x3F])
            sb.append(B64_ALPHABET[(triple ushr 12) and 0x3F])
            sb.append(if (has1) B64_ALPHABET[(triple ushr 6) and 0x3F] else '=')
            sb.append(if (has2) B64_ALPHABET[triple and 0x3F] else '=')
        }
        return sb.toString()
    }

    fun parseUtcIsoMillis(value: String?): Long {
        requireCheck(value != null, "INVALID_TIME")
        val m = ISO_UTC_MS_RE.matcher(value!!)
        requireCheck(m.matches(), "INVALID_TIME")
        val year = m.group(1)!!.toInt()
        val month = m.group(2)!!.toInt()
        val day = m.group(3)!!.toInt()
        val hour = m.group(4)!!.toInt()
        val minute = m.group(5)!!.toInt()
        val second = m.group(6)!!.toInt()
        val millis = m.group(7)!!.toInt()

        val cal = GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            gregorianChange = java.util.Date(Long.MIN_VALUE)
            isLenient = false
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, second)
            set(Calendar.MILLISECOND, millis)
        }
        val ms = try {
            cal.timeInMillis
        } catch (_: IllegalArgumentException) {
            throw HaokeUpdateError("INVALID_TIME")
        }
        val roundTrip = String.format(
            Locale.US,
            "%04d-%02d-%02dT%02d:%02d:%02d.%03dZ",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            cal.get(Calendar.SECOND),
            cal.get(Calendar.MILLISECOND),
        )
        requireCheck(roundTrip == value, "INVALID_TIME")
        return ms
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val hex = StringBuilder(digest.size * 2)
        for (b in digest) {
            hex.append(String.format(Locale.US, "%02x", b.toInt() and 0xFF))
        }
        return hex.toString()
    }

    private fun decodeUtf8Strict(bytes: ByteArray): String {
        val decoder = UTF8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            throw HaokeUpdateError("INVALID_PAYLOAD")
        }
    }

    private fun parseUniqueAndroidArchs(raw: Any?): List<String> {
        val list = raw as? List<*> ?: throw HaokeUpdateError("INVALID_ARCHITECTURES")
        requireCheck(list.isNotEmpty(), "INVALID_ARCHITECTURES")
        val seen = LinkedHashSet<String>()
        for (item in list) {
            val arch = asString(item)
            requireCheck(arch != null && arch in ANDROID_ARCHS && seen.add(arch), "INVALID_ARCHITECTURES")
        }
        return ArrayList(seen)
    }

    private fun requireExactKeys(obj: Map<String, Any?>, vararg expected: String) {
        val expectedSet = HashSet(Arrays.asList(*expected))
        requireCheck(obj.keys == expectedSet, "INVALID_PAYLOAD")
    }

    private fun asString(value: Any?): String? = value as? String

    @Suppress("UNCHECKED_CAST")
    private fun asObject(value: Any?): Map<String, Any?>? = value as? Map<String, Any?>

    private fun requireNonNegInt(value: Any?, code: String): Long {
        val num = (value as? Long) ?: throw HaokeUpdateError(code)
        requireCheck(num >= 0L, code)
        return num
    }

    private fun requireIntMin(value: Any?, min: Long, code: String): Long {
        val num = (value as? Long) ?: throw HaokeUpdateError(code)
        requireCheck(num >= min, code)
        return num
    }

    private fun isSafePlainText(value: String, maxLen: Int): Boolean {
        if (value.length > maxLen) return false
        for (ch in value) {
            if (ch.code < 0x20 && ch != '\n' && ch != '\r' && ch != '\t') return false
        }
        return true
    }

    private fun b64Val(ch: Char): Int {
        if (ch.code >= 128) throw HaokeUpdateError("INVALID_BASE64")
        val v = B64_REVERSE[ch.code]
        if (v < 0) throw HaokeUpdateError("INVALID_BASE64")
        return v
    }

    private fun encodeSegment(segment: String): String {
        return URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
    }

    private fun requireCheck(condition: Boolean, code: String) {
        if (!condition) throw HaokeUpdateError(code)
    }
}
