package com.flxholle.quicktiles.tiles

import android.graphics.drawable.Icon
import android.media.AudioManager
import com.flxholle.quicktiles.R
import com.flxholle.quicktiles.abstract_tiles.SelectionTileService

class RingVibrateTileService : SelectionTileService<Int>() {

    override fun isActive(value: Int): Boolean {
        return value == AudioManager.RINGER_MODE_VIBRATE
    }

    override fun queryValue(): Int {
        val am = getSystemService(AUDIO_SERVICE) as? AudioManager ?: return AudioManager.RINGER_MODE_NORMAL
        return if (am.ringerMode == AudioManager.RINGER_MODE_VIBRATE) {
            AudioManager.RINGER_MODE_VIBRATE
        } else {
            AudioManager.RINGER_MODE_NORMAL
        }
    }

    override fun reset() {
        saveValue(AudioManager.RINGER_MODE_NORMAL)
    }

    override fun saveValue(value: Int): Boolean {
        val am = getSystemService(AUDIO_SERVICE) as? AudioManager ?: return false
        return try {
            am.ringerMode = value
            true
        } catch (_: SecurityException) {
            false
        }
    }

    override fun getValueList(): List<Int> {
        return listOf(AudioManager.RINGER_MODE_NORMAL, AudioManager.RINGER_MODE_VIBRATE)
    }

    override fun getIcon(value: Int): Icon {
        val resId = if (value == AudioManager.RINGER_MODE_VIBRATE) {
            R.drawable.ic_vibration
        } else {
            R.drawable.ic_ring_volume
        }
        return Icon.createWithResource(applicationContext, resId)
    }

    override fun getLabel(value: Int): CharSequence {
        return getString(
            if (value == AudioManager.RINGER_MODE_VIBRATE) R.string.vibrate else R.string.normal
        )
    }
}
