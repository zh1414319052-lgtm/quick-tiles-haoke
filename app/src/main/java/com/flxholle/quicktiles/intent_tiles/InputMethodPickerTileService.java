package com.flxholle.quicktiles.intent_tiles;

import android.content.Intent;

import com.flxholle.quicktiles.InputMethodPickerActivity;
import com.flxholle.quicktiles.abstract_tiles.IntentTileService;

public class InputMethodPickerTileService extends IntentTileService {

    @Override
    public Intent createIntent() {
        Intent intent = new Intent(this, InputMethodPickerActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        return intent;
    }
}
