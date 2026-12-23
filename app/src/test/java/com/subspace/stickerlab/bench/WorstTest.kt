package com.subspace.stickerlab.bench

import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class WorstTest {
    @Test fun colorUnderAllButNoAlphaIsNotSeen() {
        assertEquals(2, Worst.seen(Color.argb(2, 255, 0, 0), Color.argb(2, 0, 0, 255)))
        assertEquals(255, Worst.seen(Color.RED, Color.BLACK))
        assertEquals(255, Worst.seen(Color.WHITE, 0))
    }

    @Test fun aSheetOnlyWhenSomethingCanBeSeen() {
        val w = 120
        val a = IntArray(w * w) { Color.rgb(40, 40, 40) }
        val same = Worst()
        same.offer(a, a.copyOf(), w)
        assertNull(same.sheet())
        assertEquals("", same.note())
        val b = a.copyOf()
        for (y in 90 until 100) for (x in 90 until 100) b[y * w + x] = Color.rgb(140, 40, 40)
        val seen = Worst()
        seen.offer(a, b, w)
        assertTrue(seen.note(), seen.note().contains("largest step 100 of 255"))
        val sheet = seen.sheet()
        assertNotNull(sheet)
        assertTrue(sheet!!.width > sheet.height)
        java.io.File("build/worst-sheet.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
