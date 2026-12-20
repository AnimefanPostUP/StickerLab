package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.geometry.Offset
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The extra sockets of a node ([GNode.ports]): inputs on top, outputs at the bottom. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NodePortsTest {
    private val type = NodeLib.all.first { d -> d.outs.isNotEmpty() && d.ins.any { !it.hidden && it.type == d.outs[0].type } }
    private val inKey = type.ins.first { !it.hidden && it.type == type.outs[0].type }.key
    private val out = type.outs[0].key

    private fun graph(ports: Boolean, link: GLink? = null) = NodeGraph(
        nodes = listOf(GNode("a", type.id, 0f, 0f, ports = ports), GNode("b", type.id, 0f, 300f, ports = ports)),
        links = listOfNotNull(link),
    )

    private fun view(g: NodeGraph) = ScopeView(g, null, { n -> NodeLayout.of(n) { _, _ -> 0 } }, { Offset.Zero })

    @Test fun topAndBottomSocketsMakeAVerticalLink() {
        val g = graph(true)
        val linked = connect(g, null, Src.Real("a", out, alt = true), Dst.Real("b", inKey, alt = true))
        val l = linked.linkInto("b", inKey)!!
        assertTrue(l.outBottom && l.inTop)
        val v = view(linked)
        assertEquals(true to true, v.vert(l))
        val (a, b) = v.ends(l)!!
        val la = v.node("a")!!; val lb = v.node("b")!!
        assertEquals(la.bottomOutPos(out), a)
        assertEquals(lb.topInPos(inKey), b)
        // the wire leaves downward and comes in from above
        val c = wireCorners(a, b, null, NodeGraph.WIRE_ROUNDED, true, true)
        assertEquals(a.x, c[1].x, 0.01f); assertTrue(c[1].y > a.y)
        assertEquals(b.x, c[c.size - 2].x, 0.01f); assertTrue(c[c.size - 2].y < b.y)
    }

    @Test fun anInputTakenOnOneSocketGreysTheOther() {
        val g = graph(true, GLink("a", out, "b", inKey, inTop = true))
        val v = view(g)
        assertTrue(v.inputTakenElsewhere("b", inKey, top = false))
        assertFalse(v.inputTakenElsewhere("b", inKey, top = true))
        assertTrue(v.inputs().none { it.second == Dst.Real("b", inKey) })
    }

    @Test fun switchedOffTheLinkStaysAndShowsAtTheSide() {
        val g = graph(false, GLink("a", out, "b", inKey, outBottom = true, inTop = true))
        val v = view(g)
        val l = g.links[0]
        assertTrue(l.outBottom && l.inTop)
        assertEquals(false to false, v.vert(l))
        assertEquals(v.node("a")!!.outPos(out) to v.node("b")!!.inPos(inKey), v.ends(l))
        assertFalse(v.inputTakenElsewhere("b", inKey, top = false))
    }
}
