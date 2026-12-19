package com.flxholle.quicktiles.tiles;

import com.flxholle.quicktiles.R;
import com.flxholle.quicktiles.abstract_tiles.BaseCounterTileService;

public class CounterTileService extends BaseCounterTileService {

    @Override
    public int getCounterSlot() {
        return 1;
    }

    @Override
    public int getDefaultLabelRes() {
        return R.string.counter;
    }
}
