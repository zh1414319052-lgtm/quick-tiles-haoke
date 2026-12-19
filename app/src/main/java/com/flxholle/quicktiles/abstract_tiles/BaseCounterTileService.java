package com.flxholle.quicktiles.abstract_tiles;

import android.os.Build;
import android.service.quicksettings.Tile;
import android.text.TextUtils;

import androidx.annotation.StringRes;

import com.flxholle.quicktiles.utils.SharedPreferencesUtil;

public abstract class BaseCounterTileService extends BaseTileService {

    public abstract int getCounterSlot();

    @StringRes
    public abstract int getDefaultLabelRes();

    @Override
    public void onTileAdded() {
        super.onTileAdded();
        updateTileResources();
    }

    @Override
    public void onStartListening() {
        updateTileResources();
    }

    @Override
    public void onClick() {
        SharedPreferencesUtil.incrementCounter(this, getCounterSlot());
        updateTileResources();
    }

    private void updateTileResources() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        int slot = getCounterSlot();
        tile.setLabel(String.valueOf(SharedPreferencesUtil.getCounter(this, slot)));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            String customName = SharedPreferencesUtil.getCounterName(this, slot);
            tile.setSubtitle(TextUtils.isEmpty(customName) ? getString(getDefaultLabelRes()) : customName);
        }
        tile.setState(Tile.STATE_INACTIVE);
        tile.updateTile();
    }

    @Override
    public void reset() {
        SharedPreferencesUtil.resetCounter(this, getCounterSlot());
    }
}
