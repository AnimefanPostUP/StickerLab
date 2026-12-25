package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The ranges of a Node effect on the camera are of the scene it films. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class CameraRangesTest {
    private fun doc(g: NodeGraph, params: Map<String, Float> = emptyMap()): AnimDoc {
        val fx = VisualMod.create(ModType.NODE_FX).copy(id = "m", graph = g, params = params)
        val d = AnimDoc(version = 2, elements = listOf(Element(id = "s", kind = ElementKind.SHAPE, transform = Transform(size = 0.4f))))
        val cam = d.camera
        return if (d.element(cam.id) != null) d.updateElement(cam.id) { it.copy(mods = listOf(fx)) } else d.copy(elements = d.elements + cam.copy(mods = listOf(fx)))
    }

    @Test fun theyAreOfTheSceneItFilms() {
        val d = doc(NodeGraph(listOf(GNode("e", "element"), GNode("uv", "texcoord"), GNode("t", "time"), GNode("o", NodeLib.OUTPUT)), emptyList()))
        val r = NodeRanges.outputs({ null }, d, d.camera.id, "m", "e")
        // the yellow shape on nothing
        assertTrue("$r", r.getValue("alpha").endsWith("1") && r.getValue("color") != "0")
    }

    @Test fun aNormalizeNodeGetsThemToo() {
        val g = NodeGraph(listOf(GNode("uv", "texcoord"), GNode("sep", "separate_xyz"), GNode("n", NodeRanges.TYPE), GNode("o", NodeLib.OUTPUT)),
            listOf(GLink("uv", NodeLib.def("texcoord")!!.outs[0].key, "sep", "vector"), GLink("sep", "x", "n", "value")))
        val d = doc(g, mapOf("n.auto" to 1f, "n.lo" to 5f, "n.hi" to 6f))
        val f = NodeRanges.normalized({ null }, d, d.camera.id, "m")
        assertEquals(0f, f.getValue("n.lo"), 0.4f); assertEquals(1f, f.getValue("n.hi"), 0.4f)
    }

    @Test fun theCardsPicturesShowTheScene() {
        val d = doc(NodeGraph(listOf(GNode("e", "element"), GNode("uv", "texcoord"), GNode("o", NodeLib.OUTPUT)), emptyList()))
        fun middle(node: String) = FrameRenderer(64, allowGpu = false).render({ null }, NodeThumbs.doc(d, d.camera.id, "m", node)!!, 0, 30).getPixel(32, 32)
        assertTrue(android.graphics.Color.red(middle("e")) > 200 && android.graphics.Color.blue(middle("e")) < 120)
        assertTrue("a node of its own", middle("uv") != middle("e"))
    }
}
