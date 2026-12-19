package com.flxholle.quicktiles.abstract_tiles;

import android.annotation.SuppressLint;
import android.app.Dialog;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.flxholle.quicktiles.R;
import com.flxholle.quicktiles.utils.AppLanguageHelper;

public abstract class BaseTileService extends TileService {
    private static final String TAG = "BaseTileService";
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private final AppLanguageHelper.LocalizedResourcesCache localizedResourcesCache =
            new AppLanguageHelper.LocalizedResourcesCache();

    @Override
    public Resources getResources() {
        Resources baseResources = super.getResources();
        Context base = getBaseContext();
        if (base == null || baseResources == null) {
            return baseResources;
        }
        return localizedResourcesCache.get(base, baseResources);
    }

    // This should be called when the Tile gets disabled by the user
    public abstract void reset();

    @Override
    public void onTileAdded() {
        super.onTileAdded();
        try {
            TileService.requestListeningState(this, new ComponentName(this, this.getClass()));
        } catch (Exception e) {
            Log.w(TAG, "requestListeningState failed onTileAdded for " + getClass().getSimpleName(), e);
        }
        Tile tile = getQsTile();
        if (tile != null) {
            tile.setState(Tile.STATE_INACTIVE);
            tile.updateTile();
        }
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        Tile tile = getQsTile();
        if (tile != null) {
            tile.setState(Tile.STATE_INACTIVE);
            tile.updateTile();
        }
    }

    protected void runWhenUnlocked(@NonNull Runnable action) {
        if (isLocked()) {
            unlockAndRun(action);
        } else {
            action.run();
        }
    }

    protected void showDialogSafely(@Nullable Dialog dialog) {
        if (dialog == null) {
            return;
        }
        try {
            showDialog(dialog);
        } catch (Exception e) {
            Log.e(TAG, "Failed to show dialog from tile " + getClass().getSimpleName(), e);
            toastOnMain(R.string.an_error_occurred, Toast.LENGTH_LONG);
        }
    }

    protected void startActivityAndCollapseCompat(@NonNull Intent intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                PendingIntent pendingIntent = PendingIntent.getActivity(
                        this,
                        getClass().getName().hashCode(),
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                );
                startActivityAndCollapse(pendingIntent);
            } else {
                startActivityAndCollapseLegacy(intent);
            }
        } catch (ActivityNotFoundException e) {
            Log.w(TAG, "No activity found for tile " + getClass().getSimpleName(), e);
            toastOnMain(R.string.no_app_found, Toast.LENGTH_LONG);
        } catch (Exception e) {
            Log.e(TAG, "Failed to launch activity from tile " + getClass().getSimpleName(), e);
            toastOnMain(R.string.an_error_occurred, Toast.LENGTH_LONG);
        }
    }

    @SuppressWarnings("deprecation")
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private void startActivityAndCollapseLegacy(@NonNull Intent intent) {
        startActivityAndCollapse(intent);
    }

    protected void toastOnMain(@StringRes int resId, int duration) {
        final String message = getString(resId);
        if (Looper.myLooper() == Looper.getMainLooper()) {
            Toast.makeText(getApplicationContext(), message, duration).show();
        } else {
            MAIN_HANDLER.post(() -> Toast.makeText(getApplicationContext(), message, duration).show());
        }
    }
}
