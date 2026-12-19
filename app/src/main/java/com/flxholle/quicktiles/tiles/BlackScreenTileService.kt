package com.flxholle.quicktiles.tiles

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.Tile
import com.flxholle.quicktiles.CollapseShadeActivity
import com.flxholle.quicktiles.abstract_tiles.BaseTileService
import com.flxholle.quicktiles.utils.BlackScreenOverlayController
import com.flxholle.quicktiles.utils.GrantPermissionDialogs

class BlackScreenTileService : BaseTileService() {
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onTileAdded() {
        super.onTileAdded()
        updateTileState()
    }

    override fun onStartListening() {
        updateTileState()
    }

    override fun onClick() {
        if (BlackScreenOverlayController.isShowing()) {
            BlackScreenOverlayController.hide(this)
            updateTileState()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            showDialogSafely(GrantPermissionDialogs.getOverlayPermissionDialog(this))
            return
        }
        val collapseIntent = Intent(this, CollapseShadeActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
        startActivityAndCollapseCompat(collapseIntent)
        val appCtx = applicationContext
        mainHandler.postDelayed({
            BlackScreenOverlayController.show(appCtx)
        }, 120L)
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        tile.state = if (BlackScreenOverlayController.isShowing()) {
            Tile.STATE_ACTIVE
        } else {
            Tile.STATE_INACTIVE
        }
        tile.updateTile()
    }

    override fun reset() {
        BlackScreenOverlayController.hide(this)
    }
}
