package com.flxholle.quicktiles.tiles;

import android.content.ContentResolver;
import android.content.Context;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.util.Log;

import com.flxholle.quicktiles.abstract_tiles.BaseTileService;
import com.flxholle.quicktiles.utils.GrantPermissionDialogs;

public class GrayscaleTileService extends BaseTileService {
    private static final String TAG = "GrayscaleTileService";
    private static final String DISPLAY_DALTONIZER_ENABLED = "accessibility_display_daltonizer_enabled";
    private static final String DISPLAY_DALTONIZER = "accessibility_display_daltonizer";

    public static boolean isGreyscaleEnable(Context context) {
        ContentResolver contentResolver = context.getContentResolver();
        return Settings.Secure.getInt(contentResolver, DISPLAY_DALTONIZER_ENABLED, 0) == 1
                && Settings.Secure.getInt(contentResolver, DISPLAY_DALTONIZER, 0) == 0;
    }

    public static boolean toggleGreyscale(Context context, boolean greyscale) {
        try {
            ContentResolver contentResolver = context.getContentResolver();
            boolean first = Settings.Secure.putInt(contentResolver, DISPLAY_DALTONIZER_ENABLED, greyscale ? 1 : 0);
            boolean second = Settings.Secure.putInt(contentResolver, DISPLAY_DALTONIZER, greyscale ? 0 : -1);
            return first && second;
        } catch (SecurityException e) {
            Log.w(TAG, "WRITE_SECURE_SETTINGS denied when toggling grayscale", e);
            return false;
        }
    }

    @Override
    public void onTileAdded() {
        super.onTileAdded();
        refreshState();
    }

    @Override
    public void onClick() {
        super.onClick();

        if (!GrantPermissionDialogs.hasWriteSecureSettingsPermission(this)) {
            showDialogSafely(GrantPermissionDialogs.getWriteSecureSettingsDialog(this));
            return;
        }

        boolean currentlyEnabled = isGreyscaleEnable(this);
        boolean nextEnabled = !currentlyEnabled;
        if (toggleGreyscale(this, nextEnabled)) {
            setState(nextEnabled ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        } else {
            showDialogSafely(GrantPermissionDialogs.getWriteSecureSettingsDialog(this));
        }
    }

    private void refreshState() {
        setState(isGreyscaleEnable(this) ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
    }

    private void setState(int state) {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        tile.setState(state);
        tile.updateTile();
    }

    @Override
    public void onStartListening() {
        refreshState();
    }

    @Override
    public void reset() {
        toggleGreyscale(this, false);
    }
}
