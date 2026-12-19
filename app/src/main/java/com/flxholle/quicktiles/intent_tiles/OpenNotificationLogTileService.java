package com.flxholle.quicktiles.intent_tiles;

import android.content.ComponentName;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;

import com.flxholle.quicktiles.abstract_tiles.IntentTileService;

public class OpenNotificationLogTileService extends IntentTileService {

    @Override
    public Intent createIntent() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent history = new Intent("android.settings.NOTIFICATION_HISTORY");
            if (history.resolveActivity(getPackageManager()) != null) {
                return history;
            }
        }
        Intent legacy = new Intent();
        legacy.setComponent(new ComponentName(
                "com.android.settings",
                "com.android.settings.Settings$NotificationStationActivity"
        ));
        if (legacy.resolveActivity(getPackageManager()) != null) {
            return legacy;
        }
        return new Intent(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS);
    }
}
