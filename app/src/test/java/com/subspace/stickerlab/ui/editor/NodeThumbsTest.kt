package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.NodeThumbs
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The node previews' keys (a change redraws only the nodes after it) and deleting junctions. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NodeThumbsTest {
    /** element → a → b → output, and c on its own. */
    private fun graph(): NodeGraph {
        val type = NodeLib.all.first { d -> d.outs.isNotEmpty() && d.ins.any { !it.hidden && it.type == d.outs[0].type } }
        val inKey = type.ins.first { !it.hidden && it.type == type.outs[0].type }.key
        val out = type.outs[0].key
        return NodeGraph(
            nodes = listOf(
                GNode("a", type.id, 0f, 0f), GNode("b", type.id, 200f, 0f), GNode("c", type.id, 0f, 200f),
                GNode("o", NodeLib.OUTPUT, 400f, 0f),
            ),
            links = listOf(GLink("a", out, "b", inKey)),
        )
    }

    /** One effect (one id), as the editor changes it. */
    private val base = VisualMod.create(ModType.NODE_FX)
    private fun mod(g: NodeGraph, params: Map<String, Float> = emptyMap()) = base.copy(graph = g, params = params, colors = emptyMap())

    @Test fun upstreamFollowsLinks() {
        val g = graph()
        assertEquals(setOf("a", "b"), NodeThumbs.upstream(g, "b"))
        assertEquals(setOf("a"), NodeThumbs.upstream(g, "a"))
    }

    @Test fun aValueChangesOnlyTheNodesAfterIt() {
        val g = graph()
        val before = mod(g)
        val after = mod(g, mapOf(NodeGraph.key("a", "x") to 3f))
        assertNotEquals(NodeThumbs.signature(before, "a"), NodeThumbs.signature(after, "a"))
        assertNotEquals(NodeThumbs.signature(before, "b"), NodeThumbs.signature(after, "b"))
        assertEquals(NodeThumbs.signature(before, "c"), NodeThumbs.signature(after, "c"))
    }

    @Test fun movingANodeChangesNoPicture() {
        val g = graph()
        val moved = g.copy(nodes = g.nodes.map { if (it.id == "a") it.copy(x = 999f, y = -50f) else it })
        assertEquals(NodeThumbs.signature(mod(g), "b"), NodeThumbs.signature(mod(moved), "b"))
    }

    @Test fun junctionKeptJoinsItsWires() {
        val g0 = graph()
        val out = g0.links[0].out; val inKey = g0.links[0].input
        // a → junction j → b
        val g = g0.copy(
            nodes = g0.nodes + GNode("j", NodeLib.REROUTE, 100f, 0f),
            links = listOf(GLink("a", out, "j", "in"), GLink("j", "out", "b", inKey)),
        )
        assertEquals(listOf("j"), junctionsWired(g, setOf("j")))
        val kept = deleteItems(mod(g), bridgeJunctions(g, setOf("j")), setOf("j")).graph!!
        assertTrue(kept.links.any { it.from == "a" && it.to == "b" && it.input == inKey })
        val cut = deleteItems(mod(g), g, setOf("j")).graph!!
        assertNull(cut.linkInto("b", inKey))
    }

    @Test fun pastedSocketsLinkToTheOtherSide() {
        val g = graph()
        val inKey = g.links[0].input; val out = g.links[0].out
        val prop = { _: String, _: String -> 0 }
        // c's input copied, c… pasted on a picked output of a: a → c
        val inC = NodeClipboard.Socket("c in", base.id, "c", inKey, input = true)
        val r1 = pasteSocket(g, inC, SockRef("a", out, false), emptySet(), prop)
        assertTrue(r1.links.any { it.from == "a" && it.to == "c" && it.input == inKey })
        // the same with node b selected: b's fitting output into c
        val r2 = pasteSocket(g, inC, null, setOf("b"), prop)
        assertTrue(r2.links.any { it.from == "b" && it.to == "c" && it.input == inKey })
        // b's output copied, pasted on c's picked input: b → c
        val outB = NodeClipboard.Socket("b out", base.id, "b", out)
        val r3 = pasteSocket(g, outB, SockRef("c", inKey, true), emptySet(), prop)
        assertTrue(r3.links.any { it.from == "b" && it.to == "c" && it.input == inKey })
    }
}
