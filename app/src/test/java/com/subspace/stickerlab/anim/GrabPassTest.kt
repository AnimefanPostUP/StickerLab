package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.Grabs
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.ShapeSpecs
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Grab pass and Grab texture nodes through the whole frame renderer (CPU). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class GrabPassTest {
    private fun fx(g: NodeGraph, params: Map<String, Float> = emptyMap()) =
        VisualMod.create(ModType.NODE_FX).copy(graph = g, params = params, colors = emptyMap(), blend = ModBlend.REPLACE)

    /** Stores the element; the element itself still draws as it is. */
    private fun store(name: String) = fx(NodeGraph(listOf(GNode("s", Grabs.STORE, ref = name), GNode("o", NodeLib.OUTPUT))))

    /** Shows only what [name] stored. */
    private fun read(name: String, fit: Boolean = false) = fx(
        NodeGraph(listOf(GNode("r", Grabs.READ, ref = name), GNode("o", NodeLib.OUTPUT)), listOf(GLink("r", "color", "o", "color"))),
        if (fit) mapOf("r.place" to 1f) else emptyMap(),
    )

    private fun shape(id: String, x: Float, mods: List<VisualMod>, visible: Boolean = true) = Element(
        id = id, kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()),
        transform = Transform(x = x, y = 0.5f, size = 0.3f), mods = mods, visible = visible,
    )

    private fun doc(vararg els: Element, camera: List<VisualMod> = emptyList()) =
        AnimDoc(version = Migration.VERSION, elements = els.toList()).let { d -> d.copy(camera = d.camera.copy(mods = camera)) }

    private fun render(d: AnimDoc): Bitmap = FrameRenderer(96, allowGpu = false).render(StickerSource { null }, d, 0, 12)

    private fun alpha(b: Bitmap, x: Int, y: Int = 48) = Color.alpha(b.getPixel(x, y))

    @Test fun theCameraReadsAHiddenShape() {
        val b = render(doc(shape("a", 0.25f, listOf(store("Grab 1")), visible = false), camera = listOf(read("Grab 1"))))
        assertTrue("where the shape is: ${alpha(b, 24)}", alpha(b, 24) > 200)
        assertEquals("nowhere else", 0, alpha(b, 72))
    }

    @Test fun anElementReadsOneDrawnAfterIt() {
        // the reader is below its source; fitted to its own box
        val b = render(doc(shape("r", 0.75f, listOf(read("Grab 1", fit = true))), shape("a", 0.25f, listOf(store("Grab 1")), visible = false)))
        assertTrue("in the reader's box: ${alpha(b, 72)}", alpha(b, 72) > 200)
        assertEquals("not where the source is", 0, alpha(b, 24))
    }

    /** Copied while the shape is drawn = drawn again for the reader (the shape hidden). */
    @Test fun theCopyIsThePictureDrawnApart() {
        val shown = render(doc(shape("a", 0.25f, listOf(store("G"))), camera = listOf(read("G"))))
        val apart = render(doc(shape("a", 0.25f, listOf(store("G")), visible = false), camera = listOf(read("G"))))
        assertTrue(alpha(shown, 24) > 200)
        for (y in 0 until 96) for (x in 0 until 96) assertTrue("$x,$y", kotlin.math.abs(alpha(shown, x, y) - alpha(apart, x, y)) <= 2)
    }

    /** A grab pass whose image does not reach the Output is copied too; unread, its stages do not run. */
    @Test fun aSideBranchIsStored() {
        val g = NodeGraph(
            listOf(GNode("c", "rgb"), GNode("s", Grabs.STORE, ref = "G"), GNode("o", NodeLib.OUTPUT)),
            listOf(GLink("c", "color", "s", "image")),
        )
        val m = fx(g).copy(colors = mapOf("c.color" to Color.GREEN))
        val plan = NodePlans.of(g, m)
        assertEquals(setOf("s"), plan.grabs.keys)
        assertTrue(plan.run(false).size < plan.run(true).size)
        val b = render(doc(shape("a", 0.25f, listOf(m)), camera = listOf(read("G"))))
        assertEquals(Color.GREEN, b.getPixel(24, 48))
    }

    private fun storeBelow(name: String) = store(name).let { it.copy(params = it.params + ("s.below" to 1f)) }

    @Test fun theLayersBelowAreTakenToo() {
        val under = shape("u", 0.75f, emptyList())
        val over = shape("t", 0.5f, emptyList()).let { it.copy(transform = it.transform.copy(y = 0.15f, size = 0.2f)) }
        fun shot(m: VisualMod, visible: Boolean = true) = render(doc(under, shape("a", 0.25f, listOf(m), visible), over, camera = listOf(read("G"))))
        val alone = shot(store("G"))
        assertTrue(alpha(alone, 24) > 200); assertEquals(0, alpha(alone, 72))
        // copied as the scene is drawn, and drawn apart for a hidden one
        for (b in listOf(shot(storeBelow("G")), shot(storeBelow("G"), visible = false))) {
            assertTrue("the element", alpha(b, 24) > 200)
            assertTrue("the layer below", alpha(b, 72) > 200)
            assertEquals("not the one above", 0, alpha(b, 48, 14))
        }
    }

    @Test fun aLayerBelowReadsItWithoutItself() {
        // r sits below a and reads a with all below it, r included: no endless loop
        val b = render(doc(shape("u", 0.75f, emptyList()), shape("r", 0.5f, listOf(read("G"))), shape("a", 0.25f, listOf(storeBelow("G")), visible = false)))
        assertTrue(alpha(b, 24) > 200)
        assertTrue(alpha(b, 72) > 200)
    }

    @Test fun missingAndSelfReadingGrabsAreEmpty() {
        assertEquals(0, alpha(render(doc(shape("r", 0.5f, listOf(read("none"))))), 48))
        val loop = fx(NodeGraph(
            listOf(GNode("r", Grabs.READ, ref = "L"), GNode("s", Grabs.STORE, ref = "L"), GNode("o", NodeLib.OUTPUT)),
            listOf(GLink("r", "image", "s", "image"), GLink("s", "image", "o", "color")),
        ))
        assertEquals(0, alpha(render(doc(shape("r", 0.5f, listOf(loop)))), 48))
    }

    @Test fun aCopyReadsItsOwnAndNamesFollow() {
        val d = doc(shape("a", 0.2f, listOf(store("G"))), shape("b", 0.8f, listOf(store("G"), read("G"))))
        assertEquals("b", Grabs.find(d, "G", "b")!!.el.id)
        assertEquals("a", Grabs.find(d, "G", "x")!!.el.id)
        val r = Grabs.rename(d, "G", "New")
        assertEquals(setOf("New"), Grabs.sources(r).map { it.node.ref }.toSet())
        assertEquals(setOf("New"), Grabs.read(r.element("b")!!.mods))
    }
}
