/*
 * Copyright (C) 2017 Adrián García
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.flxholle.quicktiles.abstract_tiles

import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.util.Log
import android.widget.Toast
import androidx.annotation.CallSuper
import com.flxholle.quicktiles.R

abstract class SelectionTileService<T : Any> : BaseTileService() {

    companion object {
        private const val TAG = "SelectionTileService"
    }

    override fun onTileAdded() {
        super.onTileAdded()
        refreshState()
    }

    final override fun onStartListening() {
        refreshState()
    }

    @CallSuper
    override fun onClick() {
        setNextValue()
    }

    protected fun refreshState() {
        val current = safeQueryValue() ?: return
        updateState(current)
    }

    protected fun setNextValue() {
        val current = safeQueryValue() ?: return
        val valueList = getValueList()
        if (valueList.isEmpty()) return

        val newIndex = (valueList.indexOf(current) + 1) % valueList.size
        val newValue = valueList[newIndex]

        var resultingValue = current
        if (checkPermission()) {
            if (safeSaveValue(newValue)) {
                resultingValue = newValue
            }
        }

        updateState(resultingValue)
    }

    protected fun safeQueryValue(): T? {
        return try {
            queryValue()
        } catch (e: Exception) {
            Log.e(TAG, "queryValue failed in ${javaClass.simpleName}", e)
            null
        }
    }

    protected fun safeSaveValue(value: T): Boolean {
        return try {
            saveValue(value)
        } catch (e: SecurityException) {
            Log.w(TAG, "saveValue denied in ${javaClass.simpleName}", e)
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
                checkPermission()
            } else {
                toastOnMain(R.string.permission_required, Toast.LENGTH_LONG)
            }
            false
        } catch (e: Exception) {
            Log.e(TAG, "saveValue failed in ${javaClass.simpleName}", e)
            toastOnMain(R.string.an_error_occurred, Toast.LENGTH_LONG)
            false
        }
    }

    open fun checkPermission(): Boolean {
        return true
    }

    protected fun updateState(value: T) {
        val tile = qsTile ?: return
        tile.state = if (isActive(value)) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (updateLabel()) {
            tile.label = getLabel(value)
        }
        if (updateIcon()) {
            tile.icon = getIcon(value)
        }
        tile.updateTile()
    }

    abstract fun isActive(value: T): Boolean

    abstract fun getValueList(): List<T>

    abstract fun queryValue(): T

    abstract fun saveValue(value: T): Boolean

    abstract fun getIcon(value: T): Icon

    abstract fun getLabel(value: T): CharSequence

    open fun updateLabel(): Boolean {
        return true
    }

    open fun updateIcon(): Boolean {
        return true
    }
}
