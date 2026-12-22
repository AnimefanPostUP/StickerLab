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
}
