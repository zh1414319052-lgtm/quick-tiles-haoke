package com.flxholle.quicktiles.abstract_tiles

import android.content.Intent
import android.os.Build
import android.util.Log
import android.widget.Toast
import com.flxholle.quicktiles.R
import com.flxholle.quicktiles.utils.CustomAccessibilityService
import com.flxholle.quicktiles.utils.GrantPermissionDialogs

abstract class AccessibilityTileService : BaseTileService() {

    override fun onClick() {
        if (!GrantPermissionDialogs.hasAccessibilityServicePermission(this)) {
            showDialogSafely(GrantPermissionDialogs.getAccessibilityServiceDialog(this))
            return
        }

        val action = getActionString()
        val running = CustomAccessibilityService.getRunningInstance()
        if (running != null) {
            if (!running.performTileAction(action)) {
                toastOnMain(R.string.an_error_occurred, Toast.LENGTH_LONG)
            }
            return
        }

        // On Android 8+ startService() from background throws IllegalStateException /
        // BackgroundServiceStartNotAllowedException. When the accessibility service is enabled
        // in settings but not yet bound, inform the user instead of crashing.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Log.w("AccessibilityTileService", "Accessibility service enabled but not currently bound")
            toastOnMain(R.string.accessibility_not_bound, Toast.LENGTH_LONG)
            return
        }

        try {
            startService(Intent(this, CustomAccessibilityService::class.java).setAction(action))
        } catch (e: Exception) {
            Log.e("AccessibilityTileService", "Error starting service", e)
            toastOnMain(R.string.an_error_occurred, Toast.LENGTH_LONG)
        }
    }

    override fun reset() {}

    abstract fun getActionString(): String
}
