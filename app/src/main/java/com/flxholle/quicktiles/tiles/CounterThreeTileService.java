package com.flxholle.quicktiles.tiles;

import com.flxholle.quicktiles.R;
import com.flxholle.quicktiles.abstract_tiles.BaseCounterTileService;

public class CounterThreeTileService extends BaseCounterTileService {

    @Override
    public int getCounterSlot() {
        return 3;
    }

    @Override
    public int getDefaultLabelRes() {
        return R.string.counter_three;
    }
}
