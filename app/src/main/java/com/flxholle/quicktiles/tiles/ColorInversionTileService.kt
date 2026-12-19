package com.flxholle.quicktiles.tiles

import android.graphics.drawable.Icon
import android.provider.Settings
import com.flxholle.quicktiles.R
import com.flxholle.quicktiles.abstract_tiles.WriteSecureSettingsTileService
import com.flxholle.quicktiles.utils.WriteSystemSettingsUtils

class ColorInversionTileService : WriteSecureSettingsTileService<Int>() {
    companion object {
        const val SETTING = Settings.Secure.ACCESSIBILITY_DISPLAY_INVERSION_ENABLED
    }

    override fun isActive(value: Int): Boolean = value != 0

    override fun queryValue(): Int {
        return WriteSystemSettingsUtils.getIntFromSecureSettings(contentResolver, SETTING, 0)
    }

    override fun reset() {
        saveValue(0)
    }

    override fun saveValue(value: Int): Boolean {
        return WriteSystemSettingsUtils.setIntToSecureSettings(contentResolver, SETTING, value)
    }

    override fun getValueList(): List<Int> = listOf(0, 1)

    override fun getIcon(value: Int): Icon {
        return Icon.createWithResource(applicationContext, R.drawable.ic_invert_colors)
    }

    override fun updateLabel(): Boolean = false

    override fun getLabel(value: Int): CharSequence {
        return getString(R.string.color_inversion)
    }
}
