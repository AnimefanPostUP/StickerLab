package com.subspace.stickerlab.ui.common

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which way a finger must go to move a slider ([sliderIntent]). */
class SliderDragTest {
    private fun h(x: Float, y: Float) = sliderIntent(Offset(x, y), true, 10f, 20f)
    private fun v(x: Float, y: Float) = sliderIntent(Offset(x, y), false, 10f, 20f)

    @Test fun alongMovesIt() { assertEquals(true, h(12f, 2f)); assertEquals(true, h(-12f, 2f)); assertEquals(true, v(2f, -12f)) }
    @Test fun acrossNeverDoes() { assertEquals(false, h(12f, 22f)); assertEquals(false, v(22f, 12f)) }
    @Test fun draggingIsRelative() {
        assertEquals(0.5f, slid(0.5f, 0f, 200, 0f..1f), 0f)
        assertEquals(0.6f, slid(0.5f, 20f, 200, 0f..1f), 1e-5f)
        assertEquals(1f, slid(0.9f, 100f, 200, 0f..1f), 0f)
        // set past the range: comes back by the finger's way, goes no further out
        assertEquals(1.9f, slid(2f, -20f, 200, 0f..1f), 1e-5f)
        assertEquals(2f, slid(2f, 20f, 200, 0f..1f), 0f)
    }
    @Test fun freeSlidesGoByAShareOfTheStart() {
        // half the width: once the value it began at
        assertEquals(0.02f, freeStep(freeRate(0.02f, 0.001f), 100f, 200), 1e-6f)
        assertEquals(300f, freeStep(freeRate(-300f, 0.001f), 100f, 200), 1e-3f)
        // 0 gets going
        assertEquals(0.05f, freeStep(freeRate(0f, (0f..1f).freeLeast()), 100f, 200), 1e-6f)
        // tidy numbers, as fine as the value is small
        assertEquals(0.0213f, freeTidy(0.021314f, 0.02f), 1e-7f)
        assertEquals(313f, freeTidy(313.4f, 300f), 0f)
    }
    @Test fun slidingPicksTheButtonUnderTheFinger() {
        assertEquals(0, buttonAt(10f, 90, 3)); assertEquals(1, buttonAt(31f, 90, 3)); assertEquals(2, buttonAt(89f, 90, 3))
        // past the ends
        assertEquals(0, buttonAt(-50f, 90, 3)); assertEquals(2, buttonAt(400f, 90, 3))
    }
    @Test fun wholeNumbersHaveAStepEach() {
        assertEquals(7, stepsOf(1f..8f)); assertEquals(1, stepsOf(0f..0f)); assertEquals(24, stepsOf(4f..240f))
        // −4 … 4: highest at both ends, lowest at zero
        assertEquals(1f, stairAt(0, 8, 0.5f), 0f); assertEquals(0f, stairAt(4, 8, 0.5f), 0f); assertEquals(0.25f, stairAt(5, 8, 0.5f), 1e-6f)
    }
    @Test fun wobbleAndDiagonalsWait() { assertEquals(null, h(4f, 4f)); assertEquals(null, h(12f, 11f)); assertEquals(null, v(11f, 12f)) }
}
