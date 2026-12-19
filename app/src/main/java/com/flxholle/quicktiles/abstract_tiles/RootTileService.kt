package com.flxholle.quicktiles.abstract_tiles

import android.annotation.SuppressLint
import com.flxholle.quicktiles.utils.GrantPermissionDialogs

abstract class RootTileService<T : Any> : SelectionTileService<T>() {
    // Intentionally skips super.onClick(): SelectionTileService runs setNextValue() synchronously,
    // whereas root checks and writes must execute asynchronously off the main thread.
    @SuppressLint("MissingSuperCall")
    final override fun onClick() {
        runWhenUnlocked {
            GrantPermissionDialogs.checkRootPermissionAsync { granted ->
                if (granted) {
                    val current = safeQueryValue() ?: return@checkRootPermissionAsync
                    val valueList = getValueList()
                    if (valueList.isEmpty()) return@checkRootPermissionAsync
                    val newValue = valueList[(valueList.indexOf(current) + 1) % valueList.size]
                    GrantPermissionDialogs.runAsync(
                        { safeSaveValue(newValue) },
                        { saved -> updateState(if (saved) newValue else current) }
                    )
                } else {
                    showDialogSafely(GrantPermissionDialogs.getRootPermissionDialog(this))
                }
            }
        }
    }

    override fun checkPermission(): Boolean {
        return GrantPermissionDialogs.hasRootPermission()
    }
}
