package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.FrameRenderer
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.NodeRanges
import com.subspace.stickerlab.anim.NodeRanges.Want
import com.subspace.stickerlab.anim.StickerSource
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Normalize nodes get the sampled range of what goes into them ([NodeRanges]). */
@RunWith(RobolectricTestRunner::class)
class NormalizeNodeTest : RealEditor() {
    private val none = StickerSource { null }
    private fun doc(nodes: List<GNode>, links: List<GLink>, p: Map<String, Float>) = AnimDoc(elements = listOf(Element(id = "bg", kind = ElementKind.BACKGROUND, mods = listOf(
        VisualMod.create(ModType.BACKGROUND).copy(id = "b", params = mapOf("speed" to 0f)),
        VisualMod.create(ModType.NODE_FX).copy(id = "m", graph = NodeGraph(nodes, links), params = p, colors = emptyMap()),
    ))))
    private fun AnimDoc.with(p: Map<String, Float>) = updateElement("bg") { e -> e.updateMod("m") { it.copy(params = it.params + p) } }
    private fun norm(d: AnimDoc) = NodeRanges.normalized(none, d, "bg", "m")
    private fun out(d: AnimDoc, id: String) = NodeRanges.sample(none, d, "bg", "m", listOf(Want(id, everywhere = true))).values.single()

    /** x across the picture · 40 + 5, normalized, into the picture's brightness. */
    private fun ramp(more: Map<String, Float> = emptyMap()) = doc(
        listOf(GNode("uv", "texcoord"), GNode("x", "separate_xyz"), GNode("k", "math"), GNode("n", NodeRanges.TYPE), GNode("o", NodeLib.OUTPUT)),
        listOf(GLink("uv", NodeLib.def("texcoord")!!.outs[0].key, "x", NodeLib.def("separate_xyz")!!.ins[0].key), GLink("x", NodeLib.def("separate_xyz")!!.outs[0].key, "k", "a"), GLink("k", "value", "n", "value"), GLink("n", "result", "o", "color")),
        mapOf("k.op" to MUL.toFloat(), "k.b" to 40f) + more,
    )
    private val MUL = NodeLib.def("math")!!.prop("op")!!.options.indexOfFirst { it.equals("Multiply", true) }

    @Test fun anyRangeFillsZeroToOne() {
        val d = ramp(); val set = norm(d)
        assertEquals(setOf("n.lo", "n.hi"), set.keys)
        assertTrue("$set", set.getValue("n.hi") in 35f..45f && set.getValue("n.lo") in -5f..2f)
        val n = d.with(set)
        out(n, "n").let { assertEquals(0f, it.lo[0], 0.01f); assertEquals(1f, it.hi[0], 0.01f) }
        // it settles: nothing more to change
        assertTrue(norm(n).isEmpty())
        // and it is drawn with it: dark on the left, bright on the right
        val b = FrameRenderer(64, allowGpu = false).render(none, n, 0)
        fun at(x: Int) = b.getPixel(x, 32) and 255
        assertTrue("${at(2)} ${at(32)} ${at(61)}", at(2) < 20 && at(32) in 110..145 && at(61) > 235)
        // to another range, around 0, without the extremes
        out(d.with(set + mapOf("n.tmin" to -2f, "n.tmax" to 3f)), "n").let { assertEquals(-2f, it.lo[0], 0.03f); assertEquals(3f, it.hi[0], 0.03f) }
        norm(d.with(mapOf("n.around" to 1f))).let { assertEquals(it.getValue("n.hi"), -it.getValue("n.lo"), 1e-4f) }
        norm(d.with(mapOf("n.trim" to 10f))).let { assertTrue("$it", it.getValue("n.lo") in 3f..5f && it.getValue("n.hi") in 35f..37f) }
        // sampling off: kept
        assertTrue(norm(d.with(mapOf("n.auto" to 0f))).isEmpty())
    }

    @Test fun oneAfterAnotherAndOverTime() {
        val d = doc(
            listOf(GNode("t", "time"), GNode("k", "math"), GNode("n", NodeRanges.TYPE), GNode("k2", "math"), GNode("n2", NodeRanges.TYPE), GNode("v", "combine_xyz"), GNode("nv", NodeRanges.VTYPE), GNode("o", NodeLib.OUTPUT)),
            listOf(GLink("t", NodeLib.def("time")!!.outs[0].key, "k", "a"), GLink("k", "value", "n", "value"), GLink("n", "result", "k2", "a"), GLink("k2", "value", "n2", "value"),
                GLink("k", "value", "v", NodeLib.def("combine_xyz")!!.ins[1].key), GLink("v", NodeLib.def("combine_xyz")!!.outs[0].key, "nv", "vector"), GLink("nv", "vector", "o", "color")),
            mapOf("k.op" to MUL.toFloat(), "k.b" to -30f, "k2.op" to MUL.toFloat(), "k2.b" to 7f),
        )
        val set = norm(d)
        assertEquals(7f, set.getValue("n2.hi"), 0.05f)
        assertTrue("$set", set.getValue("n.lo") < -20f && set.getValue("nv.lo.y") == set["n.lo"])
        for (id in listOf("n", "n2", "nv")) out(d.with(set), id).let { assertEquals(id, 1f, it.hi[1], 0.01f); assertEquals(id, 0f, it.lo[1], 0.01f) }
    }

    @Test fun everyOutputHasItsRange() {
        val d = ramp()
        fun of(id: String) = NodeRanges.outputs(none, d, "bg", "m", id)
        assertEquals("0.01 … 0.99", of("x").values.first())
        // x and y go over the picture, z does not
        assertTrue("${of("uv")}", of("uv").values.first().let { it.startsWith("xy 0.01 … 0.99") && it.endsWith("z 0") })
        assertEquals(NodeLib.def("separate_xyz")!!.outs.map { it.key }.toSet(), of("x").keys)
        // a color, a picture
        val c = doc(listOf(GNode("c", "rgb"), GNode("e", "element"), GNode("o", NodeLib.OUTPUT)), listOf(GLink("c", "color", "o", "color")), emptyMap())
        val rgb = NodeRanges.outputs(none, c.updateElement("bg") { e -> e.updateMod("m") { it.copy(colors = mapOf("c.color" to 0xFFFF0000.toInt())) } }, "bg", "m", "c")
        assertEquals("$rgb", "r 1  gb 0", rgb["color"])
        assertTrue(NodeRanges.outputs(none, c, "bg", "m", "e").getValue("image").startsWith("r "))
    }

    @Test fun theEditorSamplesAfterAChange() {
        open(ramp())
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        fun hi() = vm.ui.value.doc.element("bg")!!.mods[1].params["n.hi"] ?: 1f
        fun wait(ok: () -> Boolean) { repeat(200) { if (!ok()) idle(5) } }
        wait { hi() > 30f }
        assertTrue("${hi()}", hi() in 35f..45f)
        // the node editor shows the ranges over the cards
        prefs.update { it.copy(nodePreviews = true) }; idle()
        vm.requestNodeThumbs("bg", "m", null)
        wait { vm.nodeThumbs.value.ranges.isNotEmpty() }
        assertEquals("0 … 1", vm.nodeThumbs.value.ranges["n"])
        assertTrue("${vm.nodeThumbs.value.ranges}", vm.nodeThumbs.value.ranges.getValue("k").endsWith("39.8"))
        vm.edit { it.with(mapOf("k.b" to 80f)) }
        wait { hi() > 70f }
        assertTrue("${hi()}", hi() in 75f..85f)
        // the change is one step back, not two
        vm.undo()
        assertEquals(40f, vm.ui.value.doc.element("bg")!!.mods[1].params["k.b"])
        assertTrue("${hi()}", hi() in 35f..45f)
        assertEquals(false, vm.ui.value.canUndo)
    }
}
