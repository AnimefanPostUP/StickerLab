package com.subspace.stickerlab.ui.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The add menus' jump strip: its buttons' lengths follow their categories' heights. */
class StripLengthsTest {
    @Test
    fun theSmallestFitsItsIconAndTheOthersAreInProportion() {
        assertEquals(listOf(30f, 90f, 60f), stripLengths(listOf(100f, 300f, 200f), 30f, 3f, 100f))
    }

    @Test
    fun roomLeftIsFilledInProportion() {
        val l = stripLengths(listOf(100f, 300f), 30f, 4f, 404f)
        assertEquals(100f, l[0], 0.01f)
        assertEquals(300f, l[1], 0.01f)
    }

    @Test
    fun nothingAndUnmeasured() {
        assertTrue(stripLengths(emptyList(), 30f, 3f, 100f).isEmpty())
        assertEquals(listOf(30f, 30f), stripLengths(listOf(0f, 0f), 30f, 3f, 10f))
    }

    @Test fun theScrollbarShowsWhereInTheWholeContent() {
        // a quarter in view: a quarter of the track, from its top to its end
        assertEquals(0f to 100f, scrollThumb(0, 1200, 400, 400f, 16f))
        assertEquals(150f to 100f, scrollThumb(600, 1200, 400, 400f, 16f))
        assertEquals(300f to 100f, scrollThumb(1200, 1200, 400, 400f, 16f))
        // never too short to see; nothing to scroll or not measured: none
        assertEquals(384f to 16f, scrollThumb(100000, 100000, 400, 400f, 16f))
        assertEquals(null, scrollThumb(0, 0, 400, 400f, 16f))
        assertEquals(null, scrollThumb(0, Int.MAX_VALUE, 400, 400f, 16f))
    }
}
