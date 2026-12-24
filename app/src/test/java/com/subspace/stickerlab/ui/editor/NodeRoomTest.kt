package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.geometry.Offset
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Nodes before an inserted / deleted one moving to make room / close the gap ([insetWithRoom], [closeGap]). */
class NodeRoomTest {
    private val prop = { _: String, _: String -> 0 }
    private fun view(g: NodeGraph) = ScopeView(g, null, { NodeLayout.of(it, prop) }, { Offset.Zero })
    private fun w(n: GNode) = NodeLayout.of(n, prop).w
    private fun node(id: String, x: Float) = GNode(id, NodeLib.EFFECTS, x, 0f)
    private val def = NodeLib.of(node("a", 0f))!!
    private val i = def.ins.first { !it.hidden }.key
    private val o = def.outs.first().key
    private fun link(a: String, b: String) = GLink(a, o, b, i)
    private val nw = w(node("a", 0f))

    /** a → b → c, [gap] apart. */
    private fun chain(gap: Float) = NodeGraph(
        nodes = listOf(node("a", 0f), node("b", nw + gap), node("c", 2 * (nw + gap))), links = listOf(link("a", "b"), link("b", "c")),
    )

    @Test fun insertMovesOnlyWhatIsBefore() {
        val g = chain(30f).let { it.copy(nodes = it.nodes + node("n", 0f) + node("free", 5f)) }
        val r = insetWithRoom(view(g), g, link("b", "c"), "n", Offset(0f, 50f), nw)
        fun x(id: String) = r.node(id)!!.x
        assertEquals(g.node("c")!!.x, x("c"), 0.01f)
        assertEquals(5f, x("free"), 0.01f)
        assertEquals(ROOM_GAP, x("c") - (x("n") + nw), 0.01f)
        assertEquals(ROOM_GAP, x("n") - (x("b") + nw), 0.01f)
        // the ones before keep their distance
        assertEquals(nw + 30f, x("b") - x("a"), 0.01f)
        assertEquals("b", r.linkInto("n", i)!!.from)
        assertEquals("n", r.linkInto("c", i)!!.from)
    }

    @Test fun insertWithRoomMovesNothing() {
        val g = chain(nw + 500f).let { it.copy(nodes = it.nodes + node("n", 0f)) }
        val r = insetWithRoom(view(g), g, link("b", "c"), "n", Offset(-900f, 0f), nw)
        for (id in listOf("a", "b", "c")) assertEquals(g.node(id)!!.x, r.node(id)!!.x, 0.01f)
        assertEquals(g.node("b")!!.x + nw + ROOM_GAP, r.node("n")!!.x, 0.01f)
    }

    @Test fun insertKeepsToTheGrid() {
        val g = chain(30f).let { it.copy(nodes = it.nodes + node("n", 0f)) }
        val dx = g.node("a")!!.x - insetWithRoom(view(g), g, link("b", "c"), "n", Offset.Zero, nw, 24f).node("a")!!.x
        assertTrue(dx > 0f); assertEquals(0f, dx % 24f, 0.01f)
    }

    @Test fun deleteClosesTheGap() {
        val g = chain(30f)
        val r = closeGap(view(g), setOf("b"))
        assertEquals(g.node("c")!!.x, r.node("c")!!.x, 0.01f)
        assertEquals(30f, r.node("c")!!.x - (r.node("a")!!.x + nw), 0.01f)
    }

    @Test fun deleteAtAnEndMovesNothing() {
        val g = chain(30f)
        assertSame(g, closeGap(view(g), setOf("a")))
        assertSame(g, closeGap(view(g), setOf("c")))
    }

    @Test fun deleteStopsBeforeOtherLinkedCards() {
        // a also feeds d, right behind it: it must not move past it
        val g = chain(30f).let { it.copy(nodes = it.nodes + node("d", nw + 50f), links = it.links + link("a", "d")) }
        val r = closeGap(view(g), setOf("b"))
        assertTrue(r.node("a")!!.x + nw <= r.node("d")!!.x)
        assertTrue(r.node("a")!!.x > 0f)
    }
}
