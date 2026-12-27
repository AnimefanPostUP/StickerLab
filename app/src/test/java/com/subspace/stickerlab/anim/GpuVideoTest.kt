package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The look at the first video that went straight to the encoder ([GpuVideo.check]) tells a wrong one apart. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class GpuVideoTest {
    private fun picture(turn: Boolean = false, swap: Boolean = false, off: Int = 0) = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888).also { b ->
        val c = Canvas(b)
        if (turn) c.scale(1f, -1f, 256f, 256f)
        c.drawColor(Color.rgb(30 + off, 40 + off, 50 + off))
        val p = android.graphics.Paint()
        p.color = if (swap) Color.rgb(40, 90, 220) else Color.rgb(220, 90, 40)
        c.drawCircle(200f, 160f, 120f, p)
    }
    private fun off(b: Bitmap) = GpuVideo.apart(GpuVideo.colors(picture()), GpuVideo.colors(b))

    @Test fun wrongPicturesAreToldApart() {
        assertEquals(0f, off(picture()), 0f)
        assertTrue(off(picture(off = 3)) < GpuVideo.CLOSE)
        assertTrue("upside down", off(picture(turn = true)) > GpuVideo.CLOSE)
        assertTrue("red and blue swapped", off(picture(swap = true)) > GpuVideo.CLOSE)
        assertTrue("black", off(Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)) > GpuVideo.CLOSE)
    }

    @Test fun notWithoutAGpu() { assertFalse(GpuVideo.usable) }
}
