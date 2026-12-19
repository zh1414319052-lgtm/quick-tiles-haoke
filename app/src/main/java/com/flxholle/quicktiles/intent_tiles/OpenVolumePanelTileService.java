package com.flxholle.quicktiles.intent_tiles;

import android.content.Intent;

import com.flxholle.quicktiles.VolumePanelActivity;
import com.flxholle.quicktiles.abstract_tiles.IntentTileService;

public class OpenVolumePanelTileService extends IntentTileService {

    @Override
    public Intent createIntent() {
        Intent intent = new Intent(this, VolumePanelActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        return intent;
    }
}
