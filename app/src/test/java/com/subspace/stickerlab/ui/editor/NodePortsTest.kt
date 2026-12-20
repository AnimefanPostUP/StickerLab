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
        assertEquals(com.subspace.stickerlab.data.NodeSides.BOTTOM to com.subspace.stickerlab.data.NodeSides.TOP, v.vert(l))
        val (a, b) = v.ends(l)!!
        val la = v.node("a")!!; val lb = v.node("b")!!
        assertEquals(la.bottomOutPos(out), a)
        assertEquals(lb.topInPos(inKey), b)
        // the wire leaves downward and comes in from above
        val c = wireCorners(a, b, null, NodeGraph.WIRE_ROUNDED, com.subspace.stickerlab.data.NodeSides.BOTTOM, com.subspace.stickerlab.data.NodeSides.TOP)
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
        assertEquals(com.subspace.stickerlab.data.NodeSides.RIGHT to com.subspace.stickerlab.data.NodeSides.LEFT, v.vert(l))
        assertEquals(v.node("a")!!.outPos(out) to v.node("b")!!.inPos(inKey), v.ends(l))
        assertFalse(v.inputTakenElsewhere("b", inKey, top = false))
    }
}

/** Which edges hold what ([com.subspace.stickerlab.data.NodeSides]). */
class NodeSidesTest {
    private val S = com.subspace.stickerlab.data.NodeSides

    @org.junit.Test fun oneMoreOutputEdgeAndInputsAlwaysSomewhere() {
        // outputs on the top: the bottom's outputs go off
        org.junit.Assert.assertEquals("oi-", S.set("-io", S.I_TOP, 'o'))
        // the only input edge can't go off
        org.junit.Assert.assertEquals("-i-", S.set("-i-", S.I_LEFT, '-'))
        // inputs moved to the top: the left can go off then
        org.junit.Assert.assertEquals("i--", S.set(S.set("-i-", S.I_TOP, 'i'), S.I_LEFT, '-'))
        // three input edges: one of the extra ones goes off
        org.junit.Assert.assertEquals("-ii", S.set("ii-", S.I_BOTTOM, 'i'))
        org.junit.Assert.assertEquals(listOf(S.TOP), S.inSides("i--"))
        org.junit.Assert.assertEquals(S.LEFT, S.outAlt("-o-"))
    }

    @org.junit.Test fun bottomOutputIntoSideInputBendsOnce() {
        val c = wireCorners(androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(100f, 80f), null, com.subspace.stickerlab.data.NodeGraph.WIRE_STRAIGHT, S.BOTTOM, S.LEFT)
        org.junit.Assert.assertEquals(3, c.size)
    }
}
