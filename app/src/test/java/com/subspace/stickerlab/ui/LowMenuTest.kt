package com.subspace.stickerlab.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class LowMenuTest {
    /** Under its button, else over it, else moved: never over the picture (above 1000). */
    @Test fun staysUnderThePicture() {
        assertEquals(1140, lowMenuY(1100, 1140, 500, 1000, 2000))
        assertEquals(1200, lowMenuY(1700, 1740, 500, 1000, 2000))
        assertEquals(1100, lowMenuY(1500, 1540, 900, 1000, 2000))
        assertEquals(1000, lowMenuY(1500, 1540, 1000, 1000, 2000))
        // a button above the picture's end
        assertEquals(1500, lowMenuY(300, 340, 500, 1000, 2000))
    }
}
