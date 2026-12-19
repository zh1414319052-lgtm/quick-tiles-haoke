package com.flxholle.quicktiles.updates

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.flxholle.quicktiles.BuildConfig
import java.util.concurrent.Executors

object HaokeUpdateRuntime {
    private const val PREFS_NAME = "quicktiles_haoke_updates_v2"

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var clientInstance: HaokeUpdateClient? = null

    fun getClient(context: Context): HaokeUpdateClient? {
        clientInstance?.let { return it }
        synchronized(this) {
            clientInstance?.let { return it }
            val softwareId = BuildConfig.HAOKE_SOFTWARE_ID
            val channel = BuildConfig.HAOKE_UPDATE_CHANNEL
            if (softwareId.isBlank()) return null

            val appContext = context.applicationContext
            val certSha256 = readSigningCertSha256(appContext) ?: return null
            val arch = readPrimaryArch()
            val config = HaokeUpdateModels.Config(
                softwareId = softwareId,
                applicationId = appContext.packageName,
                platform = "Android",
                channel = channel,
                certificateSha256 = certSha256,
                publicKeys = mapOf(
                    HaokeUpdateValidator.PINNED_KEY_ID to HaokeUpdateValidator.PINNED_PUBLIC_KEY_B64,
                ),
            )
            val device = HaokeUpdateModels.Device(
                versionCode = BuildConfig.VERSION_CODE.toLong(),
                architecture = arch,
                osVersion = Build.VERSION.SDK_INT.toString(),
            )
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val store = object : HaokeUpdateClient.Store {
                override fun load(scope: String): String? = prefs.getString(scope, null)

                override fun save(scope: String, json: String) {
                    if (!prefs.edit().putString(scope, json).commit()) {
                        throw HaokeUpdateModels.HaokeUpdateError("STORAGE_WRITE_FAILED")
                    }
                }
            }
            val created = runCatching {
                HaokeUpdateClient(
                    config = config,
                    device = device,
                    store = store,
                    fetcher = HaokeUpdateTransport.defaultFetcher,
                )
            }.getOrNull() ?: return null
            clientInstance = created
            return created
        }
    }

    fun checkAsync(
        context: Context,
        manual: Boolean,
        onResult: (HaokeUpdateModels.CheckResult) -> Unit,
    ) {
        val client = getClient(context)
        if (client == null) {
            mainHandler.post {
                onResult(HaokeUpdateModels.CheckResult(HaokeUpdateModels.ResultKind.CHANNEL_NOT_READY))
            }
            return
        }
        val retryScheduler = if (!manual) {
            object : HaokeUpdateClient.RetryScheduler {
                private var pending: Runnable? = null

                override fun schedule(delayMs: Long, task: Runnable) {
                    cancel()
                    val wrapped = Runnable {
                        executor.execute { task.run() }
                    }
                    pending = wrapped
                    mainHandler.postDelayed(wrapped, delayMs)
                }

                override fun cancel() {
                    pending?.let { mainHandler.removeCallbacks(it) }
                    pending = null
                }
            }
        } else {
            null
        }
        executor.execute {
            val result = client.checkNow(manual = manual, retryScheduler = retryScheduler)
            mainHandler.post { onResult(result) }
        }
    }

    private fun readPrimaryArch(): String {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        } else {
            @Suppress("DEPRECATION")
            Build.CPU_ABI.orEmpty()
        }
        return when (raw) {
            "arm64-v8a", "armeabi-v7a", "x86", "x86_64" -> raw
            else -> "arm64-v8a"
        }
    }

    @SuppressLint("PackageManagerGetSignatures")
    private fun readSigningCertSha256(context: Context): String? {
        return runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo ?: return null
                val sigs = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                sigs.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            } ?: return null
            HaokeUpdateValidator.sha256Hex(certBytes)
        }.getOrNull()
    }
}
