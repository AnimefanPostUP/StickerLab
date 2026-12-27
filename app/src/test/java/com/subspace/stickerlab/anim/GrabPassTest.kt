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

    /** A Grab pass that takes the picture as it was before its effect ([from]), given out by the node itself, a green color linked into it. */
    private fun before(from: Int, shown: Boolean = true) = fx(
        NodeGraph(
            listOf(GNode("c", "rgb"), GNode("s", Grabs.STORE, ref = "G"), GNode("o", NodeLib.OUTPUT)),
            listOf(GLink("c", "color", "s", "image")) + if (shown) listOf(GLink("s", "image", "o", "color")) else emptyList(),
        ), mapOf("s.from" to from.toFloat()),
    ).copy(colors = mapOf("c.color" to Color.GREEN))

    @Test fun thePictureBeforeTheEffect() {
        val under = shape("u", 0.75f, emptyList())
        val over = shape("t", 0.5f, emptyList()).let { it.copy(transform = it.transform.copy(y = 0.15f, size = 0.2f)) }
        val plain = render(doc(shape("a", 0.25f, emptyList())))
        // the element alone, whatever is linked in
        assertTrue(plain.sameAs(render(doc(shape("a", 0.25f, listOf(before(Grabs.FROM_ELEMENT)))))))
        assertEquals(Color.GREEN, render(doc(shape("a", 0.25f, listOf(before(Grabs.FROM_INPUT))))).getPixel(24, 48))
        // the layers below with the element over them, not those above: given out and stored, the element shown or hidden
        val el = before(Grabs.FROM_ALL).copy(clip = false)
        val solo = doc(under, shape("a", 0.25f, listOf(el)), over)
        assertEquals(setOf(Grabs.BEFORE), Grabs.read(listOf(el)))
        val all = render(solo)
        assertEquals("under itself nothing changes", render(doc(under, shape("a", 0.25f, emptyList()), over)).getPixel(72, 48), all.getPixel(72, 48))
        for (visible in listOf(true, false)) for (shown in listOf(true, false)) {
            val b = render(doc(under, shape("a", 0.25f, listOf(before(Grabs.FROM_ALL, shown)), visible), over, camera = listOf(read("G"))))
            assertTrue("$visible $shown element", alpha(b, 24) > 200)
            assertTrue("$visible $shown below", alpha(b, 72) > 200)
            assertEquals("$visible $shown above", 0, alpha(b, 48, 14))
        }
        // on the camera: its picture has it all, once
        assertTrue(render(doc(under, shape("a", 0.25f, emptyList()))).sameAs(render(doc(under, shape("a", 0.25f, emptyList()), camera = listOf(before(Grabs.FROM_ALL))))))
        // one below that reads the one above it: no endless loop
        val loop = render(doc(shape("r", 0.5f, listOf(read("G"))), shape("a", 0.25f, listOf(before(Grabs.FROM_ALL)), visible = false)))
        assertTrue(alpha(loop, 24) > 200)
    }

    private fun effect(name: String, get: Boolean) =
        VisualMod.create(ModType.GRAB_PASS).copy(text = name, params = if (get) mapOf("mode" to 1f) else emptyMap())

    /** The effect and the nodes find each other's pictures, and Set leaves the element as it is. */
    @Test fun theEffectSharesNamesWithTheNodes() {
        val pairs = listOf(effect("G", false) to effect("G", true), effect("G", false) to read("G"), store("G") to effect("G", true))
        for ((i, p) in pairs.withIndex()) for (visible in listOf(true, false)) {
            val b = render(doc(shape("a", 0.25f, listOf(p.first), visible), shape("b", 0.75f, emptyList()), camera = listOf(p.second)))
            assertTrue("$i $visible stored", alpha(b, 24) > 200)
            assertEquals("$i $visible only that", 0, alpha(b, 72))
        }
        val plain = render(doc(shape("a", 0.25f, emptyList())))
        val set = render(doc(shape("a", 0.25f, listOf(effect("G", false)))))
        assertTrue(plain.sameAs(set))
        // nothing stored under the name: the element stays
        assertTrue(plain.sameAs(render(doc(shape("a", 0.25f, listOf(effect("nope", true)))))))
    }

    @Test fun theEffectsNamesFollow() {
        val d = doc(shape("a", 0.25f, listOf(effect("Grab 1", false))), camera = listOf(effect("Grab 1", true), read("Grab 1")))
        assertEquals("Grab 2", Grabs.newName(d))
        val r = Grabs.rename(d, "Grab 1", "Star")
        assertEquals("Star", r.elements[0].mods[0].text)
        assertEquals(setOf("Star"), Grabs.read(r.camera.mods))
        // to Get: the only other grab; back to Set: a free name
        val other = effect("Mine", false)
        val got = Grabs.withMode(d, other, 1f)
        assertEquals("Grab 1", got.text)
        assertEquals("Grab 2", Grabs.withMode(d, got, 0f).text)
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
