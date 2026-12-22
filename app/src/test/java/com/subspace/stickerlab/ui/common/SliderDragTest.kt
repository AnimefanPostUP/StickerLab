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
    @Test fun wobbleAndDiagonalsWait() { assertEquals(null, h(4f, 4f)); assertEquals(null, h(12f, 11f)); assertEquals(null, v(11f, 12f)) }
}
