package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.ST
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The big socket fields ([sockFields], [takesWire], [SockSpots]). */
class NodeDockTest {
    private val prop = { _: String, _: String -> 0 }
    private fun view(g: NodeGraph) = ScopeView(g, null, { NodeLayout.of(it, prop) }, { Offset.Zero })
    private val a = GNode("a", NodeLib.EFFECTS, 0f, 0f)
    private val b = GNode("b", NodeLib.EFFECTS, 500f, 0f)
    private val i = NodeLib.of(a)!!.ins.first { !it.hidden }.key
    private val o = NodeLib.of(a)!!.outs.first().key

    @Test fun fieldsLinkLikeTheSockets() {
        val g = NodeGraph(nodes = listOf(a, b))
        val out = sockFields(view(g), "a").first { !it.input && it.key == o }
        val inp = sockFields(view(g), "b").first { it.input && it.key == i }
        assertFalse(inp.linked)
        val r = connect(g, null, out.src!!, inp.dst!!)
        assertEquals(GLink("a", o, "b", i), r.linkInto("b", i))
        assertTrue(sockFields(view(r), "b").first { it.input && it.key == i }.linked)
        assertTrue(sockFields(view(r), "a").first { !it.input && it.key == o }.linked)
        assertTrue(sockFields(view(g), "gone").isEmpty())
    }

    @Test fun onlyFittingFieldsTakeAWire() {
        fun f(type: ST, input: Boolean) = SockField("n", "k", input, "K", type, false)
        assertTrue(takesWire(f(ST.VECTOR, true), true, ST.FLOAT, "m"))
        assertFalse(takesWire(f(ST.VECTOR, true), false, ST.FLOAT, "m"))
        assertFalse(takesWire(f(ST.VECTOR, true), true, ST.FLOAT, "n"))
        assertFalse(takesWire(f(ST.MATRIX, true), true, ST.FLOAT, "m"))
        assertTrue(takesWire(f(ST.MATRIX, false), false, ST.FLOAT, "m"))
    }

    @Test fun topPanelCountsOnceTheFingerMoved() {
        val s = SockSpots()
        val f = SockField("n", "k", true, "K", ST.FLOAT, false)
        val r = Rect(0f, 0f, 100f, 100f)
        s.panel(SockSpots.TOP, r); s.field(SockSpots.TOP, f, r)
        s.cameUp(Offset(50f, 50f), 20f)
        assertFalse(s.over(Offset(55f, 50f)))
        assertNull(s.at(Offset(55f, 50f)))
        assertEquals(f, s.at(Offset(90f, 50f)))
        assertTrue(s.over(Offset(50f, 50f)))
    }
}
