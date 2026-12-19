package com.flxholle.quicktiles.abstract_tiles;

import android.content.Intent;
import android.graphics.drawable.Icon;
import android.service.quicksettings.Tile;
import android.text.TextUtils;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.flxholle.quicktiles.R;
import com.flxholle.quicktiles.utils.CustomAppIcons;
import com.flxholle.quicktiles.utils.SelectApp;
import com.flxholle.quicktiles.utils.SharedPreferencesUtil;

public abstract class OpenCustomAppTileService extends IntentTileService {
    private boolean handledSelectionDialog = false;

    @Override
    public void onTileAdded() {
        super.onTileAdded();
        updateState();
    }

    @Override
    public void onStartListening() {
        updateState();
    }

    @Nullable
    @Override
    public Intent createIntent() {
        handledSelectionDialog = false;
        String packageName = SharedPreferencesUtil.getCustomPackage(this, getPreferencesKey());
        if (packageName != null) {
            return getPackageManager().getLaunchIntentForPackage(packageName);
        }
        handledSelectionDialog = true;
        runWhenUnlocked(() -> showDialogSafely(
                SelectApp.selectApps(this, getPreferencesKey(), getLabelPreferenceKey(), (pkg, label) -> {
                    SharedPreferencesUtil.setCustomPackage(this, getPreferencesKey(), pkg);
                    SharedPreferencesUtil.setCustomPackage(this, getLabelPreferenceKey(), label);
                    updateState();
                })
        ));
        return null;
    }

    @Override
    protected void onNoIntent() {
        if (!handledSelectionDialog) {
            Toast.makeText(this, R.string.no_app_found, Toast.LENGTH_LONG).show();
        }
    }

    private void updateState() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        tile.setState(Tile.STATE_INACTIVE);
        String packageName = SharedPreferencesUtil.getCustomPackage(this, getPreferencesKey());
        String label = packageName != null
                ? SharedPreferencesUtil.getCustomPackage(this, getLabelPreferenceKey())
                : null;
        if (!TextUtils.isEmpty(label)) {
            tile.setLabel(label);
        } else {
            tile.setLabel(getString(R.string.custom_app));
        }
        String iconKey = packageName != null
                ? SharedPreferencesUtil.getCustomPackage(this, SharedPreferencesUtil.getCustomIconKey(getPreferencesKey()))
                : null;
        tile.setIcon(Icon.createWithResource(this, CustomAppIcons.resolveDrawable(iconKey)));
        tile.updateTile();
    }

    public abstract String getPreferencesKey();

    public abstract String getLabelPreferenceKey();
}
