package com.subspace.stickerlab.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BarItemsTest {
    @Test fun effectsAndMotionsApart() {
        val s = AppSettings().toggled(FxBarItem.ARROWS)
        assertFalse(s.shows(FxBarItem.ARROWS))
        assertTrue(s.shows(MotionBarItem.ARROWS))
        assertTrue(s.toggled(FxBarItem.ARROWS).shows(FxBarItem.ARROWS))
    }

    /** Arrows hidden with the old switch stay hidden in both until chosen. */
    @Test fun oldArrowSwitchCounts() {
        val s = AppSettings(fxArrows = false)
        assertFalse(s.shows(FxBarItem.ARROWS)); assertFalse(s.shows(MotionBarItem.ARROWS))
        assertTrue(s.toggled(MotionBarItem.ARROWS).shows(MotionBarItem.ARROWS))
    }

    @Test fun newOnesStartHidden() {
        assertFalse(AppSettings().shows(FxBarItem.COLOR)); assertFalse(AppSettings().shows(FxBarItem.CAMERA_STATIC)); assertFalse(AppSettings().shows(MotionBarItem.AMOUNT))
        assertTrue(AppSettings().shows(FxBarItem.OPACITY))
    }
}
