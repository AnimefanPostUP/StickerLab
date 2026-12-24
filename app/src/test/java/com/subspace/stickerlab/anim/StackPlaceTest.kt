package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** An Effect stack node's Zoom and Offset place its result. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class StackPlaceTest {
    private val n = 200

    /** The columns the square covers in its middle row, with the node's inputs [params]. */
    private fun covered(gpu: Boolean, params: Map<String, Float>): IntRange {
        val g = NodeGraph(
            nodes = listOf(GNode("el", "element"), GNode("s", NodeLib.EFFECTS), GNode("o", NodeLib.OUTPUT)),
            links = listOf(GLink("el", "image", "s", "image"), GLink("s", "image", "o", "color")),
        )
        val m = VisualMod.create(ModType.NODE_FX).copy(graph = g, params = params, blend = ModBlend.REPLACE)
        val e = Element(id = "a", kind = ElementKind.SHAPE, transform = Transform(size = 0.3f), mods = listOf(m))
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        FrameRenderer(n, allowGpu = gpu).render({ null }, AnimDoc(version = 2, elements = listOf(e)), 0f, out, cameraView = true)
        val xs = (0 until n).filter { android.graphics.Color.alpha(out.getPixel(it, n / 2)) > 128 }
        return xs.first()..xs.last()
    }

    @Test fun offsetMovesByTheElementsSize() {
        for (gpu in listOf(false, true)) {
            val a = covered(gpu, emptyMap())
            val b = covered(gpu, mapOf("s.offx" to 0.5f))
            val w = a.last - a.first + 1
            assertEquals((a.first + w / 2).toFloat(), b.first.toFloat(), 2f)
        }
    }

    @Test fun zoomScalesAroundTheMiddle() {
        for (gpu in listOf(false, true)) {
            val a = covered(gpu, emptyMap())
            val b = covered(gpu, mapOf("s.zoom" to 2f))
            assertEquals(2f * (a.last - a.first), (b.last - b.first).toFloat(), 4f)
            assertTrue(b.first < a.first && b.last > a.last)
        }
    }
}
