package com.subspace.stickerlab.anim

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LayerHistoryTest {
    @Before fun reset() = LayerHistory.clear()

    @Test fun newElementSettlesAfterOneSecond() {
        assertFalse(LayerHistory.settled("a", 1L, at = 0L))
        assertFalse(LayerHistory.settled("a", 1L, at = 999L))
        assertTrue(LayerHistory.settled("a", 1L, at = 1_000L))
    }

    @Test fun anEditUnsettles() {
        LayerHistory.settled("a", 1L, at = 0L)
        assertTrue(LayerHistory.settled("a", 1L, at = 5_000L))
        assertFalse(LayerHistory.settled("a", 2L, at = 5_001L))
    }

    @Test fun frequentEditsWaitLonger() {
        // edited every 100 ms for a while: needs more than the base second to settle again
        var t = 0L
        for (k in 0 until 20) { LayerHistory.settled("a", k.toLong(), at = t); t += 100 }
        val last = t - 100
        assertFalse(LayerHistory.settled("a", 19L, at = last + 2_000L))
        assertTrue(LayerHistory.settled("a", 19L, at = last + LayerHistory.MAX_SETTLE_MS))
    }

    @Test fun elementsAreTrackedApart() {
        LayerHistory.settled("a", 1L, at = 0L)
        LayerHistory.settled("b", 1L, at = 0L)
        LayerHistory.settled("b", 2L, at = 1_500L)
        assertTrue(LayerHistory.settled("a", 1L, at = 1_600L))
        assertFalse(LayerHistory.settled("b", 2L, at = 1_600L))
    }
}
