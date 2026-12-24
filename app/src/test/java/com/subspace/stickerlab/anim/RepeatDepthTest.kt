package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A Repeat node whose passes have a Depth shift each: parallax layers ([NodeCopies]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class RepeatDepthTest {
    private val n = 200

    /** The element drawn three times; [depth] = which output of the Repeat node is its depth, [first] = the first pass on top. */
    private fun repeat(depth: String?, first: Boolean = false, blend: ModBlend = ModBlend.REPLACE) = VisualMod.create(ModType.NODE_FX).copy(
        graph = NodeGraph(
            nodes = listOf(GNode("e", "element"), GNode("p", "repeat"), GNode("o", NodeLib.OUTPUT)),
            links = listOfNotNull(GLink("e", "color", "o", "color"), depth?.let { GLink("p", it, "o", "depth") }),
        ),
        params = mapOf("p.count" to 3f, "p.order" to if (first) 1f else 0f), colors = emptyMap(), blend = blend,
    )

    private fun shape(id: String, depth: Float = 0f, mods: List<VisualMod> = emptyList()) =
        Element(id = id, kind = ElementKind.SHAPE, transform = Transform(depth = depth, size = 0.4f), mods = mods)

    private fun draw(els: List<Element>, lens: Map<String, Float>): IntArray {
        val cam = Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA, lens = mapOf("spread" to 0f) + lens)
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        FrameRenderer(n, allowGpu = false).render({ null }, AnimDoc(version = 2, elements = els, camera = cam), 0f, out, cameraView = true)
        return IntArray(n * n).also { out.getPixels(it, 0, n, 0, 0, n, n) }
    }

    private fun off(a: IntArray, b: IntArray, tol: Int = 12) = a.indices.count { i -> intArrayOf(0, 8, 16, 24).any { s -> kotlin.math.abs(((a[i] ushr s) and 255) - ((b[i] ushr s) and 255)) > tol } }
    private fun left(p: IntArray) = p.indices.filter { Color.alpha(p[it]) > 100 }.minOf { it % n }
    private fun width(p: IntArray) = p.indices.filter { Color.alpha(p[it]) > 100 }.let { l -> l.maxOf { it % n } - l.minOf { it % n } }

    @Test fun everyCopyIsFilmedAsAnElementAtItsDepth() {
        for (mode in listOf(0f, 1f)) for (blend in listOf(ModBlend.REPLACE, ModBlend.OVER)) {
            val lens = mapOf("fov" to 0.8f, "panX" to 0.25f, "parallax" to mode)
            val apart = draw(listOf(shape("a", 0f), shape("b", 0.5f), shape("c", 1f)), lens)
            val one = draw(listOf(shape("a", 0f)), lens)
            val copies = draw(listOf(shape("a", 0f, listOf(repeat("fraction", blend = blend)))), lens)
            assertTrue("the depths show ($mode)", off(apart, one) > n)
            // (Over: the element itself lies under its first copy, which makes its soft edge denser, by a quarter at most)
            val d = off(apart, copies, if (blend == ModBlend.OVER) 68 else 12)
            assertTrue("$mode $blend: $d pixels differ", d < n / 2)
        }
    }

    @Test fun theNearerCopyIsOnTopWhicheverPassTheRepeatNodePutsThere() {
        for (first in listOf(false, true)) {
            val c = NodeCopies.of(shape("a", mods = listOf(repeat("index", first = first))), 0f, n.toFloat())!!
            assertEquals(listOf(2f, 1f, 0f), c.map { it.shift })
        }
    }

    @Test fun theOrderIsTheRepeatNodes() {
        val el = shape("a", mods = listOf(repeat("index", first = true)))
        val c = NodeCopies.of(el, 0f, n.toFloat())!!
        assertEquals(listOf(2f, 1f, 0f), c.map { it.shift })
        assertEquals(listOf(2, 1, 0), c.map { NodeCopies.pass(it.el.mods) })
    }

    @Test fun drawnAsOneWithoutDifferentDepths() {
        assertNull(NodeCopies.of(shape("a", mods = listOf(repeat(null))), 0f, n.toFloat()))
        assertNull(NodeCopies.of(shape("a", mods = listOf(repeat("total"))), 0f, n.toFloat()))
        assertNotNull(NodeCopies.of(shape("a", mods = listOf(repeat("index"))), 0f, n.toFloat()))
        // without the camera's depth nothing changes
        val lens = mapOf("panX" to 0.25f)
        assertEquals(0, off(draw(listOf(shape("a", mods = listOf(repeat(null)))), lens), draw(listOf(shape("a", mods = listOf(repeat("fraction")))), lens)))
        assertTrue(width(draw(listOf(shape("a", mods = listOf(repeat("fraction")))), lens)) > 10 && left(draw(listOf(shape("a")), lens)) > 0)
    }
}
