package com.subspace.stickerlab.ui.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.ui.geometry.Offset
import com.subspace.stickerlab.anim.BitmapLayer
import com.subspace.stickerlab.anim.EffectContext
import com.subspace.stickerlab.anim.EffectRenderer
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.NodePlans
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.NodeDefaults
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The node editor's packing system, connection tools and clipboard (docs/node-effects.md R17–R19):
 * none of them changes what the effect draws unless it changes the links.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class NodeGroupsTest {
    private val size = 96

    private fun render(m: Effect): IntArray {
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        Canvas(b).drawOval(14f, 18f, 82f, 80f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 140, 40) })
        val ctx = EffectContext(size, size, 0.3f, 66f, BitmapLayer(b), PointF(48f, 49f), 34f, RectF(14f, 18f, 82f, 80f))
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        EffectRenderer(size, size).apply(listOf(m), ctx).draw(Canvas(out), 0f, 0f, null)
        return IntArray(size * size).also { out.getPixels(it, 0, size, 0, 0, size, size) }
    }

    private fun base() = Effect.create(EffectType.NODE_FX).copy(id = "fx", graph = NodeDefaults.shimmerGraph, params = NodeDefaults.shimmerParams, colors = NodeDefaults.shimmerColors)
    private fun prop(m: Effect) = { n: String, k: String -> NodePlans.prop(m, n, k) }
    private fun view(m: Effect, scope: String? = null) = ScopeView(m.graph!!, scope, { NodeLayout.of(it, prop(m)) }, { Offset.Zero })

    /** The default graph with Noise texture and Color ramp packed into one group. */
    private fun packed(m: Effect = base()): Effect = m.copy(graph = m.graph!!.pack("g1", "Group 1", setOf("n2", "n3"), emptySet(), null, 20f, 170f, 0f to 0f, 400f to 0f))

    @Test
    fun packingKeepsWhatTheEffectDrawsAndMakesPorts() {
        val m = base()
        val p = packed(m)
        val g = p.graph!!
        val gr = g.group("g1")!!
        assertEquals(setOf("n2", "n3"), g.members("g1"))
        // the ramp's color goes out to the Mix: one output; nothing comes in
        assertEquals(1, gr.outs.size)
        assertEquals(listOf(com.subspace.stickerlab.data.GRef("n3", "color")), gr.outs.single().targets)
        assertTrue(gr.ins.isEmpty())
        // the same plan (the groups are only a view)
        assertSame(NodePlans.of(m.graph!!, m), NodePlans.of(g, p))
        assertTrue(render(m).contentEquals(render(p)))
        // at the top: the group card stands for both, its wire to the Mix is drawn from its port
        val v = view(p)
        assertEquals(setOf("n1", "n4", "n5"), v.nodes.map { it.n.id }.toSet())
        assertEquals("g1", v.groups.single().gr.id)
        val toMix = g.links.first { it.from == "n3" && it.to == "n4" }
        assertNotNull(v.ends(toMix))
        // the link inside the group is not drawn at the top, but inside it
        val inside = g.links.first { it.from == "n2" && it.to == "n3" }
        assertNull(v.ends(inside))
        val vi = view(p, "g1")
        assertNotNull(vi.ends(inside))
        assertNotNull("drawn to the Group output card inside", vi.ends(toMix))
        // unpacked: as before
        val u = g.unpack("g1")
        assertTrue(u.groups.isEmpty() && u.nodes.all { it.group == null })
    }

    @Test
    fun groupPortsFollowTheLinks() {
        val p = packed()
        // the element's color into the noise's vector from outside: a new input of the group
        val g = p.graph!!.withLink(GLink("n1", "color", "n2", "vector")).tidyGroups()
        val gr = g.group("g1")!!
        assertEquals(1, gr.ins.size)
        assertEquals("n2", gr.ins.single().targets.single().node)
        // a second input inside fed by the same output joins that port
        val g2 = connect(g, null, Src.Real("n1", "color"), Dst.Group("g1", gr.ins.single().key))
        assertEquals(1, g2.group("g1")!!.ins.size)
        // a new port from inside: the Group input's "+" into the noise's scale (its own value shows on the card)
        val g3 = connect(g2, "g1", Src.ScopeInNew, Dst.Real("n2", "scale"))
        val ports = g3.group("g1")!!.ins
        assertEquals(2, ports.size)
        assertTrue(ports.any { p0 -> p0.targets.any { it.key == "scale" } })
        // a node deleted inside: its ports go
        val g4 = g3.without("n2")
        assertTrue(g4.group("g1")!!.ins.none { p0 -> p0.targets.any { it.node == "n2" } })
        // nested: the group packed with the Mix into another group
        val g5 = g3.pack("g2", "Outer", setOf("n4"), setOf("g1"), null, 0f, 0f, 0f to 0f, 0f to 0f)
        assertEquals("g2", g5.group("g1")!!.parent)
        assertTrue(g5.inGroup("n2", "g2"))
        assertEquals("g2", g5.shownAs("n2", null))
        assertEquals("g1", g5.shownAs("n2", "g2"))
        // deleting the outer group takes everything in it
        val g6 = g5.withoutGroup("g2")
        assertTrue(g6.nodes.none { it.id in setOf("n2", "n3", "n4") } && g6.groups.isEmpty())
    }

    @Test
    fun junctionAndJumperKeepWhatTheEffectDraws() {
        val m = base()
        val v = view(m)
        // a stroke across every wire: the junction joins the wires of each output it crossed
        val boxes = v.boxes()
        val stroke = listOf(Offset(190f, -200f), Offset(210f, 900f), Offset(410f, -200f), Offset(415f, 900f), Offset(600f, -200f), Offset(605f, 900f))
        val hits = crossed(v, stroke)
        assertTrue(hits.isNotEmpty())
        val j = m.copy(graph = junction(m.graph!!, hits, null))
        assertTrue(j.graph!!.nodes.any { it.type == NodeLib.REROUTE })
        assertTrue(render(m).contentEquals(render(j)))
        // the jumper: the same wires made wireless
        val w = m.copy(graph = jumper(v, hits))
        val ins = w.graph!!.nodes.filter { it.type == NodeGraph.JUMP_IN }
        assertTrue(ins.isNotEmpty())
        assertEquals(ins.size, ins.map { it.ref }.toSet().size)
        assertTrue(w.graph!!.nodes.any { it.type == NodeGraph.JUMP_OUT })
        assertTrue(NodePlans.of(w.graph!!, w).errors.isEmpty())
        assertTrue(render(m).contentEquals(render(w)))
        // no loop through a jump: the Jump out cannot feed what feeds its Jump in
        val jo = w.graph!!.nodes.first { it.type == NodeGraph.JUMP_OUT }
        val jin = w.graph!!.nodes.first { it.type == NodeGraph.JUMP_IN && it.ref == jo.ref }
        val feeder = w.graph!!.linkInto(jin.id, "in")!!.from
        assertTrue(w.graph!!.reaches(feeder, jo.id))
        assertEquals(boxes.size, v.boxes().size)
    }

    @Test
    fun cutAndAutoSpace() {
        val m = base()
        val v = view(m)
        val spaced = autoSpace(v)
        // the same output's wires share one lane; others get lanes of their own
        assertTrue(spaced.links.all { it.lane != null || v.ends(it)?.let { (a, b) -> b.x - a.x < 24f || kotlin.math.abs(a.y - b.y) < 0.5f } == true })
        assertSame(NodePlans.of(m.graph!!, m), NodePlans.of(spaced, m.copy(graph = spaced)))
        val one = m.graph!!.links.first()
        val cut = cutLinks(m.graph!!, listOf(one.copy(lane = 12f)))
        assertEquals(m.graph!!.links.size - 1, cut.links.size)
    }

    @Test
    fun copyAndPasteNodesWithTheirValues() {
        val p = packed()
        val v = view(p)
        val c = copyItems(v, p, setOf("g1", "n4"))!!
        // the group's nodes and the Mix, with the links among them and their values
        assertEquals(setOf("n2", "n3", "n4"), c.nodes.map { it.id }.toSet())
        assertTrue(c.links.any { it.from == "n2" && it.to == "n3" } && c.links.any { it.from == "n3" && it.to == "n4" })
        assertEquals(p.params["n2.scale"], c.params["n2.scale"])
        val (q, pasted) = pasteNodes(p, p.graph!!, c, null, Offset(500f, 500f))
        val g = q.graph!!
        assertEquals(p.graph!!.nodes.size + 3, g.nodes.size)
        assertEquals(2, g.groups.size)
        assertEquals(2, pasted.size)
        val newGroup = g.groups.first { it.id != "g1" }
        val newNoise = g.nodes.first { it.type == "noise" && it.id != "n2" }
        assertEquals(newGroup.id, newNoise.group)
        assertEquals(p.params["n2.scale"], q.params["${newNoise.id}.scale"])
        // values onto another node of the type
        val vals = copyValues(p, p.graph!!.node("n2")!!)
        val changed = pasteValues(q.copy(params = q.params + ("${newNoise.id}.scale" to 9f)), g, vals, setOf(newNoise.id))
        assertEquals(p.params["n2.scale"], changed.params["${newNoise.id}.scale"])
        // a socket linked into a node
        val ln = pasteLink(g, NodeClipboard.Socket("Noise › Fac", "fx", "n2", "fac"), setOf(newNoise.id)) { n, k -> NodePlans.prop(q, n, k) }
        assertTrue(ln.links.any { it.from == "n2" && it.to == newNoise.id })
        // deleting the group drops its nodes' values
        val d = deleteItems(q, g, setOf(newGroup.id))
        assertTrue(d.params.keys.none { it.startsWith("${newNoise.id}.") })
        // (the pasted Mix stays: only the group was deleted)
        assertEquals(NodeDefaults.shimmerGraph.nodes.size + 1, d.graph!!.nodes.size)
    }

    @Test
    fun wiresRunInLanes() {
        val a = Offset(0f, 0f); val b = Offset(200f, 100f)
        val c = wireCorners(a, b, null, NodeGraph.WIRE_ROUNDED)
        assertEquals(listOf(a, Offset(100f, 0f), Offset(100f, 100f), b), c)
        assertEquals(60f, wireCorners(a, b, 60f, NodeGraph.WIRE_ROUNDED)[1].x, 0f)
        // a wire going back runs round
        assertEquals(6, wireCorners(Offset(200f, 0f), Offset(0f, 10f), null, NodeGraph.WIRE_ROUNDED).size)
        // a straight one is one line, also going back or with a lane from before
        assertEquals(listOf(a, b), wireCorners(a, b, 60f, NodeGraph.WIRE_STRAIGHT, slope = 20f))
        assertEquals(listOf(b, a), wireCorners(b, a, null, NodeGraph.WIRE_STRAIGHT))
        assertEquals(Offset(100f, 50f), polyMiddle(listOf(a, b)))
        assertEquals(2, wireCorners(a, b, null, NodeGraph.WIRE_CURVED).size)
        // diagonal: straight while it is short, flat enough and free; else a curve, past the card in its way
        val r = com.subspace.stickerlab.data.NodeSides.RIGHT; val le = com.subspace.stickerlab.data.NodeSides.LEFT
        fun look(p: Offset, q: Offset, vararg cards: androidx.compose.ui.geometry.Rect) = diagonal(p, q, r, le, cards.toList(), emptyList())
        val o = Offset.Zero
        assertEquals(NodeGraph.WIRE_STRAIGHT to listOf(o, Offset(120f, 100f)), look(o, Offset(120f, 100f)))
        assertEquals("too steep", NodeGraph.WIRE_CURVED, look(o, Offset(40f, 200f)).first)
        assertEquals("too far", NodeGraph.WIRE_CURVED, look(o, Offset(500f, 40f)).first)
        assertEquals("backward", NodeGraph.WIRE_CURVED, look(o, Offset(-200f, 40f)).first)
        // a rounded one goes the same short way, level for a tenth at each end
        val sh = directCorners(o, Offset(80f, 60f), r, le)
        assertEquals(listOf(o, Offset(10f, 0f), Offset(70f, 60f), Offset(80f, 60f)), sh)
        assertTrue(reaches(o, Offset(60f, 200f), r, le, emptyList()) && !reaches(o, Offset(-80f, 60f), r, le, emptyList()))
        val card = androidx.compose.ui.geometry.Rect(100f, -40f, 200f, 60f)
        val (how, round) = look(o, Offset(300f, 0f), card)
        assertEquals(NodeGraph.WIRE_CURVED, how)
        assertTrue("goes around", wirePolyline(round, how).none { card.contains(it) })
        assertTrue(wirePolyline(bent(o, Offset(300f, 0f), r, le, listOf(card), emptyList()), NodeGraph.WIRE_CURVED).none { card.contains(it) })
        // orthogonal: the short side of the card, out and in as its sockets face; also with two cards in the way, and going back
        val way = around(o, Offset(300f, 0f), r, le, listOf(card))!!
        assertTrue("$way", isFree(way, listOf(card)) && way.minOf { it.y } < -40f && way.maxOf { it.y } <= 0f)
        assertTrue(way.zipWithNext().all { (p, q) -> p.x == q.x || p.y == q.y } && way[1].x > 0f && way[way.size - 2].x < 300f)
        val two = listOf(card, androidx.compose.ui.geometry.Rect(90f, -200f, 210f, -50f))
        assertTrue(isFree(around(o, Offset(300f, 0f), r, le, two)!!, two))
        assertTrue(isFree(around(Offset(300f, 0f), o, r, le, listOf(card))!!, listOf(card)))
        // three wires crossing in one place: their handles side by side, each on its wire
        val lines = listOf(listOf(o, Offset(200f, 0f)), listOf(Offset(100f, -100f), Offset(100f, 100f)), listOf(Offset(0f, -100f), Offset(200f, 100f)))
        val hs = spreadHandles(lines, emptyList())
        assertEquals(Offset(100f, 0f), hs[0])
        for (i in hs.indices) { assertTrue(distanceTo(lines[i], hs[i]) < 0.01f); for (j in 0 until i) assertTrue("$hs", (hs[i] - hs[j]).getDistance() >= HANDLE_GAP) }
        assertTrue(spreadHandles(lines.take(1), listOf(androidx.compose.ui.geometry.Rect(90f, -10f, 112f, 10f))).single().x !in 90f..112f)
        assertTrue(distanceTo(c, Offset(100f, 50f)) < 0.01f)
        assertNotNull(crossing(c, listOf(Offset(50f, -10f), Offset(150f, 10f))))
        assertTrue(insideLasso(listOf(Offset(0f, 0f), Offset(10f, 0f), Offset(10f, 10f), Offset(0f, 10f)), Offset(5f, 5f)))
    }

    @Test
    fun theGraphIsSavedWithItsGroupsAndLanes() {
        val p = packed()
        val g = p.graph!!.copy(lineStyle = NodeGraph.WIRE_CURVED, links = p.graph!!.links.map { it.copy(lane = 33f) })
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        assertEquals(g, json.decodeFromString(NodeGraph.serializer(), json.encodeToString(NodeGraph.serializer(), g)))
        // an old graph (none of the new fields) still reads
        val old = json.decodeFromString(NodeGraph.serializer(), """{"nodes":[{"id":"n1","type":"element"}],"links":[]}""")
        assertTrue(old.groups.isEmpty() && old.lineStyle == NodeGraph.WIRE_ROUNDED)
    }

    /** A pasted Effects node gets its own copies of the effects (new ids: their values' paths are by id). */
    @Test
    fun pastedStackGetsNewEffectIds() {
        val glow = Effect.create(EffectType.GLOW).copy(id = "g1")
        val g0 = NodeGraph(listOf(GNode("x", NodeLib.EFFECTS, mods = listOf(glow)), GNode("o", NodeLib.OUTPUT)), listOf(GLink("x", "image", "o", "color")))
        val m = Effect.create(EffectType.NODE_FX).copy(graph = g0, params = emptyMap(), colors = emptyMap())
        val c = copyItems(view(m), m, setOf("x"))!!
        val (q, _) = pasteNodes(m, g0, c, null, Offset(300f, 300f))
        val stacks = q.graph!!.nodes.filter { it.type == NodeLib.EFFECTS }
        assertEquals(2, stacks.size)
        val ids = stacks.map { it.mods.single().id }
        assertTrue(ids[0] != ids[1])
        assertEquals(EffectType.GLOW, stacks.last().mods.single().type)
    }

    /** A new wire whose upright would lie on an existing one runs parallel beside it; one from the same output shares its lane. */
    @Test
    fun newWiresRunBesideExistingOnes() {
        val r = NodeLib.REROUTE
        val g0 = NodeGraph(
            listOf(GNode("a", r, 0f, 0f), GNode("b", r, 0f, 40f), GNode("c", r, 300f, 100f), GNode("d", r, 300f, 140f), GNode("e", r, 300f, 180f), GNode("o", NodeLib.OUTPUT, 600f, 0f)),
            listOf(GLink("a", "out", "c", "in")),
            wireSlope = 0f, // (upright wires: close sloped ones go the short way, without a lane)
        )
        val m = Effect.create(EffectType.NODE_FX).copy(graph = g0, params = emptyMap(), colors = emptyMap())
        val v = view(m)
        val g1 = spaceNewLinks(v, g0, g0.withLink(GLink("b", "out", "d", "in")))
        val lane = g1.links.first { it.from == "b" }.lane
        assertNotNull(lane)
        val mid = (v.ends(g0.links.single())!!.first.x + 300f) / 2f
        assertTrue(kotlin.math.abs(lane!! - mid) >= 10f)
        // the first wire keeps its place; a second wire from a shares its lane (none of its own)
        assertNull(g1.links.first { it.from == "a" }.lane)
        val g2 = spaceNewLinks(v, g1, g1.withLink(GLink("a", "out", "e", "in")))
        assertNull(g2.links.first { it.to == "e" }.lane)
        // sloped: the short way, no lane
        val s0 = g0.copy(wireSlope = 20f)
        assertNull(spaceNewLinks(view(m.copy(graph = s0)), s0, s0.withLink(GLink("b", "out", "d", "in"))).links.first { it.from == "b" }.lane)
    }

    /** Inset: the wire runs through the node (moved onto it); the old wire is gone. */
    @Test
    fun insetPutsANodeIntoAWire() {
        val r = NodeLib.REROUTE
        val g0 = NodeGraph(listOf(GNode("a", r, 0f, 0f), GNode("b", r, 500f, 500f), GNode("c", r, 300f, 0f)), listOf(GLink("a", "out", "c", "in")))
        val g = insetNode(g0, g0.links.single(), "b", Offset(150f, 0f))
        assertTrue(g.links.any { it.from == "a" && it.to == "b" && it.input == "in" })
        assertTrue(g.links.any { it.from == "b" && it.out == "out" && it.to == "c" && it.input == "in" })
        assertTrue(g.links.none { it.from == "a" && it.to == "c" })
        assertEquals(150f, g.node("b")!!.x, 0f)
    }
}
