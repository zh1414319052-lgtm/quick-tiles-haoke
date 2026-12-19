package com.flxholle.quicktiles.tiles

import android.app.NotificationManager
import android.content.Context
import android.graphics.drawable.Icon
import android.media.AudioManager
import com.flxholle.quicktiles.R
import com.flxholle.quicktiles.abstract_tiles.NotificationPolicyTileService

class RingerModeCycleTileService : NotificationPolicyTileService<Int>() {

    override fun isActive(value: Int): Boolean {
        return value != AudioManager.RINGER_MODE_NORMAL
    }

    override fun queryValue(): Int {
        val am = getSystemService(AUDIO_SERVICE) as? AudioManager ?: return AudioManager.RINGER_MODE_NORMAL
        return when (am.ringerMode) {
            AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_SILENT -> AudioManager.RINGER_MODE_SILENT
            else -> AudioManager.RINGER_MODE_NORMAL
        }
    }

    override fun reset() {
        saveValue(AudioManager.RINGER_MODE_NORMAL)
    }

    override fun saveValue(value: Int): Boolean {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        val am = getSystemService(AUDIO_SERVICE) as? AudioManager ?: return false
        if (value == AudioManager.RINGER_MODE_NORMAL || value == AudioManager.RINGER_MODE_VIBRATE) {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        }
        am.ringerMode = value
        return true
    }

    override fun getValueList(): List<Int> {
        return listOf(
            AudioManager.RINGER_MODE_NORMAL,
            AudioManager.RINGER_MODE_VIBRATE,
            AudioManager.RINGER_MODE_SILENT
        )
    }

    override fun getIcon(value: Int): Icon {
        val resId = when (value) {
            AudioManager.RINGER_MODE_VIBRATE -> R.drawable.ic_vibration
            AudioManager.RINGER_MODE_SILENT -> R.drawable.ic_notifications_off
            else -> R.drawable.ic_ring_volume
        }
        return Icon.createWithResource(applicationContext, resId)
    }

    override fun getLabel(value: Int): CharSequence {
        return getString(
            when (value) {
                AudioManager.RINGER_MODE_VIBRATE -> R.string.vibrate
                AudioManager.RINGER_MODE_SILENT -> R.string.silence
                else -> R.string.normal
            }
        )
    }
}
