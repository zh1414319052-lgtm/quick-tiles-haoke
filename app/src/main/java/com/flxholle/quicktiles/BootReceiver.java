package com.flxholle.quicktiles;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.service.quicksettings.TileService;
import android.util.ArrayMap;
import android.util.Log;

import androidx.preference.PreferenceManager;

import java.util.Map;

public class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "BootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) {
            return;
        }
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            return;
        }
        ArrayMap<String, Class<?>> preferencesServices = SettingsActivity.getPreferenceService();
        Map<String, ?> preferences = PreferenceManager.getDefaultSharedPreferences(context).getAll();
        PackageManager pm = context.getPackageManager();
        for (Map.Entry<String, Class<?>> entry : preferencesServices.entrySet()) {
            Class<?> serviceType = entry.getValue();
            if (!SettingsActivity.isServiceSupportedOnCurrentApi(serviceType)) {
                continue;
            }
            Object switchPreference = preferences.get(entry.getKey());
            if (Boolean.TRUE.equals(switchPreference)) {
                ComponentName serviceClass = new ComponentName(context, serviceType);
                try {
                    pm.setComponentEnabledSetting(
                            serviceClass,
                            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                            PackageManager.DONT_KILL_APP
                    );
                    TileService.requestListeningState(context, serviceClass);
                } catch (Exception e) {
                    Log.w(TAG, "Failed to restore tile state for " + serviceType.getSimpleName(), e);
                }
            }
        }
    }
}
