package com.flxholle.quicktiles.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TileCatalogTest {
    @Test
    fun catalogHas68UniqueTilesAndFeaturedFirst8() {
        val all = TileCatalog.allTiles
        assertEquals(68, all.size)
        assertEquals(68, all.map { it.key }.toSet().size)
        assertEquals(68, all.map { it.serviceClass.name }.toSet().size)

        val featured = all.filter { it.featuredRank < Int.MAX_VALUE }.sortedBy { it.featuredRank }
        assertEquals(
            listOf(
                "screen_timeout",
                "take_screenshot",
                "black_screen",
                "open_volume_panel",
                "ringer_mode_cycle",
                "input_method_picker",
                "color_inversion",
                "counter",
            ),
            featured.map { it.key },
        )
    }

    @Test
    fun customAppsHave10SlotsAndCountersHave3Slots() {
        val customApps = TileCatalog.allTiles.filter { it.companion == TileCatalog.CompanionKind.CUSTOM_APP }
        assertEquals(10, customApps.size)
        assertTrue(customApps.all { !it.customAppPrefKey.isNullOrBlank() })
        assertEquals((1..10).toSet(), customApps.map { it.customAppSlot }.toSet())

        val counters = TileCatalog.allTiles.filter { it.companion == TileCatalog.CompanionKind.COUNTER }
        assertEquals(setOf(1, 2, 3), counters.map { it.counterSlot }.toSet())
    }
}
