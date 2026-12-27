package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What the slices of an element share is drawn once, as long as it is still there ([SharedStarts]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SharedStartsTest {
    private val nodes = NodePool()
    private var drawn = 0
    private fun layer() = BitmapLayer(Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)).also { drawn++ }
    private fun ask(id: String, key: String, pad: Int = 8) = nodes.starts.of(id, key, 32 + 2 * pad, pad) { layer() }

    @Test fun drawnOncePerElement() {
        val a = ask("a", "k")
        repeat(15) { assertSame(a, ask("a", "k")) }
        val b = ask("b", "k")
        assertNotSame(a, b)
        assertSame(a, ask("a", "k"))
        assertEquals(2, drawn)
        // another moment, or an effect changed
        assertNotSame(a, ask("a", "k2"))
        assertEquals(3, drawn)
    }

    @Test fun moreRoomIsDrawnAgainLessIsCutOut() {
        ask("a", "k", 8)
        val small = ask("a", "k", 4) as NodeLayer
        assertEquals(40, small.w)
        assertEquals(1, drawn)
        ask("a", "k", 16)
        assertEquals(2, drawn)
    }

    @Test fun drawnAgainAfterTheGpuDrew() {
        val a = ask("a", "k")
        GpuFx.drawn.get()!![0]++ // its node is empty now
        assertNotSame(a, ask("a", "k"))
        assertEquals(2, drawn)
    }

    @Test fun goneAfterTheLastSliceAndTheFrame() {
        ask("a", "k"); val b = ask("b", "k")
        nodes.starts.scenes = 2 // inside another scene nothing goes
        nodes.starts.only(emptySet())
        assertSame(b, ask("b", "k"))
        nodes.starts.scenes = 1
        nodes.starts.only(setOf("b"))
        assertSame(b, ask("b", "k"))
        ask("a", "k")
        assertEquals(3, drawn)
        nodes.reset()
        assertNotSame(b, ask("b", "k"))
    }
}
