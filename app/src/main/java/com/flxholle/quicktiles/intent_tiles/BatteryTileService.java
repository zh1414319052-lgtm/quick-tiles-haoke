package com.flxholle.quicktiles.intent_tiles;

import android.content.Intent;
import android.os.BatteryManager;
import android.service.quicksettings.Tile;

import com.flxholle.quicktiles.abstract_tiles.IntentTileService;

public class BatteryTileService extends IntentTileService {

    @Override
    public Intent createIntent() {
        return new Intent(Intent.ACTION_POWER_USAGE_SUMMARY);
    }

    @Override
    public void onStartListening() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
        if (bm != null) {
            int batLevel = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            if (batLevel >= 0 && batLevel <= 100) {
                tile.setLabel(batLevel + " %");
            }
        }
        tile.setState(Tile.STATE_INACTIVE);
        tile.updateTile();
    }
}
