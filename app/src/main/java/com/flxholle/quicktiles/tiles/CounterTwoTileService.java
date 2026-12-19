package com.flxholle.quicktiles.tiles;

import com.flxholle.quicktiles.R;
import com.flxholle.quicktiles.abstract_tiles.BaseCounterTileService;

public class CounterTwoTileService extends BaseCounterTileService {

    @Override
    public int getCounterSlot() {
        return 2;
    }

    @Override
    public int getDefaultLabelRes() {
        return R.string.counter_two;
    }
}
