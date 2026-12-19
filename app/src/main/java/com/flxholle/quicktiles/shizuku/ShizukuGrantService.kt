package com.flxholle.quicktiles.shizuku

import android.content.Context
import android.os.Build
import androidx.annotation.Keep
import com.flxholle.quicktiles.BuildConfig
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Privileged UserService executed inside Shizuku's server process (ADB shell UID 2000 or root UID 0).
 * Strictly allowlists only this app's own package name and the two required runtime-grantable
 * permissions (`WRITE_SECURE_SETTINGS` and `DUMP`), invoking `pm grant` via direct argv.
 */
@Keep
class ShizukuGrantService : IShizukuGrantService.Stub {

    companion object {
        private val ALLOWED_PERMISSIONS = setOf(
            "android.permission.WRITE_SECURE_SETTINGS",
            "android.permission.DUMP"
        )
    }

    @Keep
    constructor() : super()

    @Keep
    constructor(@Suppress("UNUSED_PARAMETER") context: Context) : super()

    override fun destroy() {
        exitProcess(0)
    }

    override fun grantPermission(packageName: String?, permission: String?): Int {
        if (packageName.isNullOrBlank() || permission.isNullOrBlank()) return -2
        if (packageName != BuildConfig.APPLICATION_ID) return -2
        if (permission !in ALLOWED_PERMISSIONS) return -2
        return execPmGrant(packageName, permission)
    }

    private fun execPmGrant(packageName: String, permission: String): Int {
        var process: Process? = null
        return try {
            val pb = ProcessBuilder("pm", "grant", packageName, permission)
            pb.redirectErrorStream(true)
            process = pb.start()
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                while (reader.readLine() != null) {
                    // Drain output to prevent pipe deadlock
                }
            }
            val finished = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                process.waitFor(15L, TimeUnit.SECONDS)
            } else {
                process.waitFor()
                true
            }
            if (!finished) {
                process.destroy()
                -3
            } else {
                process.exitValue()
            }
        } catch (_: Throwable) {
            -1
        } finally {
            try {
                process?.destroy()
            } catch (_: Throwable) {
            }
        }
    }
}
