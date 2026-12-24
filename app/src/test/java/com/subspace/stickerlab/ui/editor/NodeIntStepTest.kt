package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.ST
import com.subspace.stickerlab.anim.Sock
import com.subspace.stickerlab.data.GNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Whole numbers or fractions per input, and the steps sliders snap to. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NodeIntStepTest {
    private val fine = Sock("f", "Fine", ST.FLOAT, step = 0.01f)
    private val whole = Sock("w", "Whole", ST.FLOAT, step = 1f)
    private val coarse = Sock("c", "Coarse", ST.FLOAT, step = 0.1f)

    @Test fun byTheInputsOwnStepUntilSwitched() {
        val n = GNode("n", "x")
        assertFalse(isInt(n, fine)); assertTrue(isInt(n, whole))
        assertEquals(FLOAT_SNAP, stepOf(n, fine), 0f)
        assertEquals(0.1f, stepOf(n, coarse), 0f)
        assertEquals(1f, stepOf(n, whole), 0f)
        val switched = n.copy(ints = mapOf("f" to true, "w" to false))
        assertTrue(isInt(switched, fine)); assertEquals(1f, stepOf(switched, fine), 0f)
        assertFalse(isInt(switched, whole)); assertEquals(FLOAT_SNAP, stepOf(switched, whole), 0f)
    }

    @Test fun wholeNumbersShowMinus32To32() {
        assertEquals(-32f..32f, intRange(-1e4f, 1e4f, 3f))
        // its own limits win, a value outside widens it
        assertEquals(0f..32f, intRange(0f, 1e4f, 3f))
        assertEquals(-32f..50f, intRange(-1e4f, 1e4f, 49.5f))
    }
}
