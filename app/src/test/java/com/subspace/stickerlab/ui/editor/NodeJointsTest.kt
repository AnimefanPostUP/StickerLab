package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.geometry.Offset
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Deleted nodes leaving a joint on their wires ([deleteLeavingJoints]). */
class NodeJointsTest {
    private val prop = { _: String, _: String -> 0 }
    private val def = NodeLib.def(NodeLib.EFFECTS)!!
    private val i = def.ins.first { !it.hidden }.key
    private val o = def.outs.first().key
    private fun node(id: String, x: Float) = GNode(id, NodeLib.EFFECTS, x, 0f)
    private fun link(a: String, b: String) = GLink(a, o, b, i)
    private fun delete(g: NodeGraph, vararg ids: String) =
        deleteLeavingJoints(VisualMod.create(ModType.NODE_FX).copy(graph = g), ScopeView(g, null, { NodeLayout.of(it, prop) }, { Offset.Zero }), ids.toSet()).graph!!

    private val chain = NodeGraph(
        nodes = listOf(node("a", 0f), node("b", 400f), node("c", 800f), node("d", 1200f), node("e", 1200f)),
        links = listOf(link("a", "b"), link("b", "c"), link("c", "d"), link("c", "e")),
    )
    private fun joints(g: NodeGraph) = g.nodes.filter { it.type == NodeLib.REROUTE }

    @Test fun theWiresStayConnected() {
        val g = delete(chain, "c")
        val j = joints(g).single()
        assertEquals("b", g.linkInto(j.id, "in")!!.from)
        assertEquals(j.id, g.linkInto("d", i)!!.from); assertEquals(j.id, g.linkInto("e", i)!!.from)
        assertTrue(j.x > 800f)
    }

    @Test fun aRowLeavesOneJoint() {
        val g = delete(chain, "b", "c")
        val j = joints(g).single()
        assertEquals("a", g.linkInto(j.id, "in")!!.from)
        assertEquals(j.id, g.linkInto("d", i)!!.from); assertEquals(j.id, g.linkInto("e", i)!!.from)
        assertEquals(3, g.links.size)
    }

    @Test fun anEndLeavesNothing() {
        assertTrue(joints(delete(chain, "a")).isEmpty())
        assertTrue(joints(delete(chain, "d")).isEmpty())
        // everything after it goes too
        assertTrue(joints(delete(chain, "c", "d", "e")).isEmpty())
    }
}
