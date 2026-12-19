package com.flxholle.quicktiles.abstract_tiles;

import android.content.Intent;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.flxholle.quicktiles.R;

public abstract class IntentTileService extends BaseTileService {

    @Override
    public final void onClick() {
        Intent intent = createIntent();
        if (intent == null) {
            onNoIntent();
            return;
        }
        if (intent.resolveActivity(getPackageManager()) != null) {
            startActivityAndCollapseCompat(intent);
        } else {
            Toast.makeText(this, R.string.no_app_found, Toast.LENGTH_LONG).show();
        }
    }

    protected void onNoIntent() {
        Toast.makeText(this, R.string.no_app_found, Toast.LENGTH_LONG).show();
    }

    @Override
    public final void reset() {
    }

    @Nullable
    public abstract Intent createIntent();
}
