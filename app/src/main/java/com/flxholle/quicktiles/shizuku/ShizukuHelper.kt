package com.flxholle.quicktiles.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import com.flxholle.quicktiles.BuildConfig
import com.flxholle.quicktiles.utils.GrantPermissionDialogs
import rikka.shizuku.Shizuku
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Optional Shizuku wrapper for granting `WRITE_SECURE_SETTINGS` and `DUMP` without a PC or Root.
 * Fails cleanly when Shizuku is not installed, not running, or denied by the user.
 */
object ShizukuHelper {
    private const val TAG = "ShizukuHelper"
    const val REQUEST_CODE_SHIZUKU = 2001

    enum class Status {
        NOT_RUNNING,
        UNAUTHORIZED,
        READY
    }

    interface GrantCallback {
        fun onResult(success: Boolean, notRunning: Boolean)
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    @JvmStatic
    fun getStatus(): Status {
        return try {
            if (!Shizuku.pingBinder() || Shizuku.isPreV11()) {
                Status.NOT_RUNNING
            } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                Status.READY
            } else {
                Status.UNAUTHORIZED
            }
        } catch (t: Throwable) {
            Log.d(TAG, "Shizuku unavailable: ${t.message}")
            Status.NOT_RUNNING
        }
    }

    @JvmStatic
    fun isReady(): Boolean = getStatus() == Status.READY

    @JvmStatic
    fun grantPermissions(
        context: Context,
        permissions: Array<String>,
        callback: GrantCallback
    ) {
        val appContext = context.applicationContext
        when (getStatus()) {
            Status.NOT_RUNNING -> {
                mainHandler.post { callback.onResult(false, true) }
            }
            Status.UNAUTHORIZED -> {
                val handled = AtomicBoolean(false)
                var listener: Shizuku.OnRequestPermissionResultListener? = null
                listener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
                    if (requestCode != REQUEST_CODE_SHIZUKU) return@OnRequestPermissionResultListener
                    if (!handled.compareAndSet(false, true)) return@OnRequestPermissionResultListener
                    listener?.let {
                        try {
                            Shizuku.removeRequestPermissionResultListener(it)
                        } catch (_: Throwable) {
                        }
                    }
                    if (grantResult == PackageManager.PERMISSION_GRANTED) {
                        performGrantAsync(appContext, permissions, callback)
                    } else {
                        mainHandler.post { callback.onResult(false, false) }
                    }
                }
                try {
                    Shizuku.addRequestPermissionResultListener(listener)
                    Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to request Shizuku permission", t)
                    if (handled.compareAndSet(false, true)) {
                        try {
                            Shizuku.removeRequestPermissionResultListener(listener)
                        } catch (_: Throwable) {
                        }
                        mainHandler.post { callback.onResult(false, true) }
                    }
                }
            }
            Status.READY -> {
                performGrantAsync(appContext, permissions, callback)
            }
        }
    }

    private fun performGrantAsync(
        appContext: Context,
        permissions: Array<String>,
        callback: GrantCallback
    ) {
        GrantPermissionDialogs.runOnIo {
            val allGranted = bindAndGrant(appContext, permissions)
            mainHandler.post { callback.onResult(allGranted, false) }
        }
    }

    private fun bindAndGrant(appContext: Context, permissions: Array<String>): Boolean {
        if (!isReady()) return false
        val component = ComponentName(appContext.packageName, ShizukuGrantService::class.java.name)
        val args = Shizuku.UserServiceArgs(component)
            .daemon(false)
            .processNameSuffix("shizuku_grant")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)

        val latch = CountDownLatch(1)
        val serviceRef = AtomicReference<IShizukuGrantService?>(null)
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                val iface = if (binder != null && binder.pingBinder()) {
                    IShizukuGrantService.Stub.asInterface(binder)
                } else {
                    null
                }
                serviceRef.set(iface)
                latch.countDown()
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                serviceRef.set(null)
            }
        }

        return try {
            Shizuku.bindUserService(args, connection)
            val bound = latch.await(8L, TimeUnit.SECONDS)
            val target = serviceRef.get()
            if (!bound || target == null) {
                Log.w(TAG, "Shizuku grant service failed to bind within timeout")
                return false
            }
            var allOk = true
            for (perm in permissions) {
                val code = target.grantPermission(appContext.packageName, perm)
                if (code != 0) {
                    Log.w(TAG, "Shizuku grant failed for $perm (exit=$code)")
                    allOk = false
                }
            }
            allOk
        } catch (t: Throwable) {
            Log.e(TAG, "Error executing Shizuku grant", t)
            false
        } finally {
            try {
                Shizuku.unbindUserService(args, connection, true)
            } catch (_: Throwable) {
            }
        }
    }
}
