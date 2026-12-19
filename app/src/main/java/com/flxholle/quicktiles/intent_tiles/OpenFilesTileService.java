package com.flxholle.quicktiles.intent_tiles;

import android.content.Intent;
import android.os.Build;
import android.provider.DocumentsContract;
import android.service.quicksettings.Tile;

import com.flxholle.quicktiles.R;
import com.flxholle.quicktiles.abstract_tiles.IntentTileService;

import java.util.Locale;

public class OpenFilesTileService extends IntentTileService {

    public String getAvailableInternalMemorySize() {
        double availableBytes = getFilesDir().getUsableSpace();
        double freeGb = availableBytes / 1_000_000_000.0;
        return String.format(Locale.US, "%.2f GB", freeGb);
    }

    @Override
    public Intent createIntent() {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setType(DocumentsContract.Document.MIME_TYPE_DIR);
        return intent;
    }

    @Override
    public void onStartListening() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        String summary = getString(R.string.free_space) + ": " + getAvailableInternalMemorySize();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.setLabel(getString(R.string.open_files));
            tile.setSubtitle(summary);
        } else {
            tile.setLabel(summary);
        }
        tile.setState(Tile.STATE_INACTIVE);
        tile.updateTile();
    }
}
