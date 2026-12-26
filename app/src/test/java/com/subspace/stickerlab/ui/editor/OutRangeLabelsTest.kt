package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Selecting a node shows its outputs' ranges beside it, unless switched off. */
@RunWith(RobolectricTestRunner::class)
class OutRangeLabelsTest : RealEditor() {
    @Test fun shownOnTheSelectedNode() {
        val g = NodeGraph(listOf(GNode("uv", "texcoord", x = 20f, y = 60f), GNode("o", NodeLib.OUTPUT, x = 320f, y = 60f)), listOf(GLink("uv", NodeLib.def("texcoord")!!.outs[0].key, "o", "color")))
        open(AnimDoc(elements = listOf(Element(id = "s", kind = ElementKind.SHAPE, mods = listOf(VisualMod.create(ModType.NODE_FX).copy(id = "m", graph = g, params = emptyMap()))))))
        prefs.update { it.copy(panelHeightDp = 400, nodePreviews = false) }; idle()
        settings(); click("Edit nodes")
        fun labels() = nodes().filter { "…" in text(it) && text(it).startsWith("xy ") }
        assertTrue("nothing selected", labels().isEmpty())
        find(NodeLib.def("texcoord")!!.label).boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }
        idle(60)
        val l = find("xy 0").boundsInRoot
        assertTrue("beside the card", l.left > find(NodeLib.def("texcoord")!!.label).boundsInRoot.right)
        prefs.update { it.copy(nodeOutRanges = false) }; idle()
        assertTrue("switched off", labels().isEmpty())
    }
}
