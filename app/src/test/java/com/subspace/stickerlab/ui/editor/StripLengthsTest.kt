package com.subspace.stickerlab.ui.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The add menus' jump strip: its buttons' lengths follow their categories' heights. */
class StripLengthsTest {
    @Test
    fun allFitTheViewInProportionAboveTheirSmallest() {
        // 100 of room, 10 each at least, the other 70 shared 1 : 3 : 3
        val l = stripLengths(listOf(100f, 300f, 300f), 10f, 2f, 104f)
        assertEquals(20f, l[0], 0.01f)
        assertEquals(40f, l[1], 0.01f)
        assertEquals(100f, l.sum(), 0.01f)
    }

    @Test
    fun nothingUnmeasuredAndTooMany() {
        assertTrue(stripLengths(emptyList(), 6f, 2f, 100f).isEmpty())
        assertEquals(listOf(50f, 50f), stripLengths(listOf(0f, 0f), 6f, 0f, 100f))
        assertEquals(listOf(5f, 5f), stripLengths(listOf(1f, 9f), 6f, 0f, 10f))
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
