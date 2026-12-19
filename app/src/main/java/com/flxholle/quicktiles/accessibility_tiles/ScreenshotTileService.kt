package com.flxholle.quicktiles.accessibility_tiles

import android.content.Intent
import android.os.Build
import com.flxholle.quicktiles.CollapseShadeActivity
import com.flxholle.quicktiles.abstract_tiles.AccessibilityTileService
import com.flxholle.quicktiles.utils.CustomAccessibilityService
import com.flxholle.quicktiles.utils.GrantPermissionDialogs
import com.flxholle.quicktiles.utils.SharedPreferencesUtil

class ScreenshotTileService : AccessibilityTileService() {

    override fun onClick() {
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.P..Build.VERSION_CODES.R
            && GrantPermissionDialogs.hasAccessibilityServicePermission(this)
            && SharedPreferencesUtil.getScreenshotDelayMs(this) > 0L
        ) {
            val collapseIntent = Intent(this, CollapseShadeActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            startActivityAndCollapseCompat(collapseIntent)
        }
        super.onClick()
    }

    override fun getActionString() = CustomAccessibilityService.TAKE_SCREENSHOT
}
