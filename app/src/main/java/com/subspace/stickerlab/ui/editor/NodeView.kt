package com.subspace.stickerlab.ui.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.subspace.stickerlab.anim.NodeCompiler
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.ST
import com.subspace.stickerlab.anim.Sock
import com.subspace.stickerlab.data.GGroup
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.GPort
import com.subspace.stickerlab.data.GRef
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.NodeSides
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * What the node editor shows of a graph (docs/node-effects.md §2, R17–R19): the scope being shown
 * (the top or a group, [ScopeView]), where every socket of its cards is, how wires run (rounded
 * orthogonal lanes with hops where they cross, curves or straight lines) and the operations of the
 * selection and connection tools. All in canvas dp; the panel turns them into screen pixels.
 */

/** The Group input / Group output cards inside a group (item ids of [ScopeView]). */
internal const val SCOPE_IN = "@in"
internal const val SCOPE_OUT = "@out"
/** The port key of the "+" row of a Group input / output card: a new port. */
internal const val NEW_PORT = "+"

/** A port of a group with the socket it stands for ([sock]: type and name), and the node of its first target. */
internal class PortSock(val port: GPort, val sock: Sock, val node: GNode?) {
    val label get() = port.label.ifBlank { sock.label }
}

/** A group card: header, its outputs, then its inputs (as a node card). */
internal class GroupLayout(val gr: GGroup, val x: Float, val y: Float, val ins: List<PortSock>, val outs: List<PortSock>) {
    val w = 176f
    val h = if (gr.collapsed) NodeLayout.HEAD else NodeLayout.HEAD + (outs.size + ins.size) * NodeLayout.ROW + NodeLayout.FOOT
    fun outPos(key: String): Offset? {
        val i = outs.indexOfFirst { it.port.key == key }.takeIf { it >= 0 } ?: return null
        return if (gr.collapsed) Offset(x + w, y + NodeLayout.HEAD / 2) else Offset(x + w, y + NodeLayout.HEAD + i * NodeLayout.ROW + NodeLayout.ROW / 2)
    }
    fun inPos(key: String): Offset? {
        val i = ins.indexOfFirst { it.port.key == key }.takeIf { it >= 0 } ?: return null
        return if (gr.collapsed) Offset(x, y + NodeLayout.HEAD / 2) else Offset(x, y + NodeLayout.HEAD + (outs.size + i) * NodeLayout.ROW + NodeLayout.ROW / 2)
    }
}

/** The Group input ([input]: its ports are outputs, on the right) or Group output card of the group shown, with a "+" row. */
internal class PortCardLayout(val input: Boolean, val x: Float, val y: Float, val ports: List<PortSock>) {
    val w = 132f
    val h = NodeLayout.HEAD + (ports.size + 1) * NodeLayout.ROW + NodeLayout.FOOT
    fun pos(key: String): Offset? {
        val i = if (key == NEW_PORT) ports.size else ports.indexOfFirst { it.port.key == key }.takeIf { it >= 0 } ?: return null
        return Offset(if (input) x + w else x, y + NodeLayout.HEAD + i * NodeLayout.ROW + NodeLayout.ROW / 2)
    }
}

/** Where a wire being dragged comes from. */
internal sealed class Src {
    /** [alt]: from the output's socket on the bottom edge ([GNode.ports]). */
    data class Real(val node: String, val out: String, val alt: Boolean = false) : Src()
    /** A Group input port of the group shown: what feeds it outside. */
    data class ScopeIn(val port: String) : Src()
    object ScopeInNew : Src()
}

/** Where a wire being dragged goes to. */
internal sealed class Dst {
    /** [alt]: into the input's socket on the top edge ([GNode.ports]). */
    data class Real(val node: String, val input: String, val alt: Boolean = false) : Dst()
    /** An input of a group card: all its targets. */
    data class Group(val group: String, val port: String) : Dst()
    /** A Group output port of the group shown (the output it shows is replaced). */
    data class ScopeOut(val port: String) : Dst()
    object ScopeOutNew : Dst()
}

/**
 * The cards of [scope] (null = the top): its nodes ([layoutOf]), the group cards packed in it and,
 * inside a group, its Group input / output cards. [shift] moves cards being dragged (item id →
 * offset) before anyone asks where they are.
 */
internal class ScopeView(val g: NodeGraph, val scope: String?, layoutOf: (GNode) -> NodeLayout, shift: (String) -> Offset) {
    // the Preview node is not drawn: a circle on the previewed output's wire stands for it
    val nodes: List<NodeLayout> = g.nodes.filter { it.group == scope && it.type != NodeLib.VIEWER }.map { n ->
        val d = shift(n.id)
        layoutOf(if (d == Offset.Zero) n else n.copy(x = n.x + d.x, y = n.y + d.y))
    }
    private val byNode = nodes.associateBy { it.n.id }
    val groups: List<GroupLayout> = g.groups.filter { it.parent == scope }.map { gr -> val d = shift(gr.id); GroupLayout(gr, gr.x + d.x, gr.y + d.y, gr.ins.map { inSock(it) }, gr.outs.map { outSock(it) }) }
    private val byGroup = groups.associateBy { it.gr.id }
    val here: GGroup? = g.group(scope)
    val inCard: PortCardLayout? = here?.let { h -> val d = shift(SCOPE_IN); PortCardLayout(true, h.inX + d.x, h.inY + d.y, h.ins.map { inSock(it) }) }
    val outCard: PortCardLayout? = here?.let { h -> val d = shift(SCOPE_OUT); PortCardLayout(false, h.outX + d.x, h.outY + d.y, h.outs.map { outSock(it) }) }

    fun node(id: String) = byNode[id]
    fun group(id: String) = byGroup[id]

    private fun inSock(p: GPort): PortSock {
        val t = p.targets.firstOrNull()
        val n = t?.let { g.node(it.node) }
        val s = n?.let { NodeLib.of(it)?.input(t.key) } ?: Sock(t?.key ?: "", t?.key ?: "", ST.ANY)
        return PortSock(p, s, n)
    }

    private fun outSock(p: GPort): PortSock {
        val r = p.targets.firstOrNull()
        val n = r?.let { g.node(it.node) }
        val d = n?.let { NodeLib.of(it) }
        val label = d?.output(r.key)?.label?.takeIf { it.isNotBlank() }?.let { if ((d.outs.size) > 1) "${d.label} › $it" else d.label } ?: d?.label ?: (r?.key ?: "")
        return PortSock(p, Sock(r?.key ?: "", label, if (r == null) ST.ANY else NodeCompiler.outType(g, r.node, r.key)), n)
    }

    /** The link from outside group [gr] into its port [p], if any (what feeds it). */
    fun feed(gr: String, p: GPort): GLink? = g.links.firstOrNull { l -> p.targets.any { it.node == l.to && it.key == l.input } && !g.inGroup(l.from, gr) }

    /** Where link [l] starts and ends here; null = not shown (outside, or inside one group card). */
    fun ends(l: GLink): Pair<Offset, Offset>? {
        val sv = g.shownAs(l.from, scope)
        val dv = g.shownAs(l.to, scope)
        if (sv == null && dv == null) return null
        if (sv != null && sv == dv) return null
        val a = when {
            sv == null -> inCard?.ports?.firstOrNull { p -> p.port.targets.any { it.node == l.to && it.key == l.input } }?.let { inCard.pos(it.port.key) }
            byNode[sv] != null -> byNode[sv]!!.let { if (l.outBottom) it.bottomOutPos(l.out) ?: it.outPos(l.out) else it.outPos(l.out) }
            else -> byGroup[sv]?.let { gl -> gl.outs.firstOrNull { p -> p.port.targets.any { it.node == l.from && it.key == l.out } }?.let { gl.outPos(it.port.key) } }
        } ?: return null
        val b = when {
            dv == null -> outCard?.ports?.firstOrNull { p -> p.port.targets.any { it.node == l.from && it.key == l.out } }?.let { outCard.pos(it.port.key) }
            byNode[dv] != null -> byNode[dv]!!.let { if (l.inTop) it.topInPos(l.input) ?: it.inPos(l.input) else it.inPos(l.input) }
            else -> byGroup[dv]?.let { gl -> gl.ins.firstOrNull { p -> p.port.targets.any { it.node == l.to && it.key == l.input } }?.let { gl.inPos(it.port.key) } }
        } ?: return null
        return a to b
    }

    /**
     * Whether link [l] leaves downward (from a bottom socket) and comes in from above (into a top
     * one). Off when its card has no extra sockets now: then it shows at the side socket.
     */
    fun vert(l: GLink): Pair<Int, Int> {
        val from = byNode[l.from]; val to = byNode[l.to]
        val a = if (l.outBottom) from?.altOut ?: NodeSides.RIGHT else NodeSides.RIGHT
        val b = if (l.inTop && to?.altIn != null) to.altIn else to?.inSide ?: NodeSides.LEFT
        return a to b
    }

    /** Input [key] of [node] is taken on its other socket (side / top): this one is greyed out. */
    fun inputTakenElsewhere(node: String, key: String, top: Boolean): Boolean {
        val l = g.linkInto(node, key) ?: return false
        val onTop = l.inTop && byNode[node]?.altIn != null
        return onTop != top
    }

    /** The links shown here (with where they run), each once; a group input fed by one output draws one wire per card. */
    fun shown(): List<Pair<GLink, Pair<Offset, Offset>>> {
        val seen = HashSet<Pair<Offset, Offset>>()
        return g.links.mapNotNull { l -> ends(l)?.takeIf { seen.add(it) }?.let { l to it } }
    }

    /** Every output here a wire can start from or be dropped on, with where it is. */
    fun outputs(): List<Pair<Offset, Src>> = buildList {
        for (l in nodes) for (s in l.outs) if (l.outShown(s.key)) {
            l.outPos(s.key)?.let { add(it to Src.Real(l.n.id, s.key)) }
            l.bottomOutPos(s.key)?.let { add(it to Src.Real(l.n.id, s.key, alt = true)) }
        }
        for (gl in groups) for (p in gl.outs) p.port.targets.firstOrNull()?.let { r -> gl.outPos(p.port.key)?.let { add(it to Src.Real(r.node, r.key)) } }
        inCard?.let { c -> for (p in c.ports) c.pos(p.port.key)?.let { add(it to Src.ScopeIn(p.port.key)) }; c.pos(NEW_PORT)?.let { add(it to Src.ScopeInNew) } }
    }

    /** Every input here a wire can end at, with where it is. */
    fun inputs(): List<Pair<Offset, Dst>> = buildList {
        // an input taken on its other socket takes no wire here (greyed out)
        for (l in nodes) for (s in l.ins) {
            if (!inputTakenElsewhere(l.n.id, s.key, false)) l.inPos(s.key)?.let { add(it to Dst.Real(l.n.id, s.key)) }
            if (!inputTakenElsewhere(l.n.id, s.key, true)) l.topInPos(s.key)?.let { add(it to Dst.Real(l.n.id, s.key, alt = true)) }
        }
        for (gl in groups) for (p in gl.ins) gl.inPos(p.port.key)?.let { add(it to Dst.Group(gl.gr.id, p.port.key)) }
        outCard?.let { c -> for (p in c.ports) c.pos(p.port.key)?.let { add(it to Dst.ScopeOut(p.port.key)) }; c.pos(NEW_PORT)?.let { add(it to Dst.ScopeOutNew) } }
    }

    /** The box of every card here (item id → rect), for selecting and fitting. */
    fun boxes(): Map<String, Rect> = buildMap {
        for (l in nodes) put(l.n.id, Rect(l.n.x, l.n.y, l.n.x + l.w, l.n.y + l.h))
        for (gl in groups) put(gl.gr.id, Rect(gl.x, gl.y, gl.x + gl.w, gl.y + gl.h))
        inCard?.let { put(SCOPE_IN, Rect(it.x, it.y, it.x + it.w, it.y + it.h)) }
        outCard?.let { put(SCOPE_OUT, Rect(it.x, it.y, it.x + it.w, it.y + it.h)) }
    }

    private val cards: Map<String, Rect> by lazy { boxes() }

    /** How link [l] (running [e]) is drawn here: the style and its corners. A diagonal one: straight or curved, as [between] finds. */
    fun route(l: GLink, e: Pair<Offset, Offset>, lane: Float? = l.lane): Pair<Int, List<Offset>> {
        val (aSide, bSide) = vert(l)
        return between(e.first, e.second, g.styleOf(l), aSide, bSide, lane, ownCards(l), (l.from + l.out).hashCode().mod(4))
    }

    /** The cards link [l] hangs on here. */
    private fun ownCards(l: GLink) = setOf(g.shownAs(l.from, scope) ?: SCOPE_IN, g.shownAs(l.to, scope) ?: SCOPE_OUT)

    /** Whether link [l], a rounded wire, takes the short way ([directCorners]) whatever its lane. */
    fun direct(l: GLink, e: Pair<Offset, Offset>): Boolean = vert(l).let { (aSide, bSide) -> direct(e.first, e.second, g.styleOf(l), aSide, bSide, ownCards(l)) }

    private fun direct(a: Offset, b: Offset, style: Int, aSide: Int, bSide: Int, own: Set<String>) =
        style == NodeGraph.WIRE_ROUNDED && g.wireSlope > 0f && reaches(a, b, aSide, bSide, cards.filterKeys { it !in own }.values)

    /**
     * A wire from [a] to [b] in [style]; [own]: the cards it hangs on. All but the straight ones go round the cards in their way
     * where they can; [spread]: which of a few distances from them it keeps, so wires side by side don't lie on each other.
     */
    fun between(a: Offset, b: Offset, style: Int, aSide: Int, bSide: Int, lane: Float? = null, own: Set<String> = emptySet(), spread: Int = 0): Pair<Int, List<Offset>> {
        // (a wire being dragged: the card under the finger is not in its way)
        val others = cards.filter { (id, r) -> id !in own && r.deflate(1f).let { !it.contains(a) && !it.contains(b) } }.values
        val mine = cards.filterKeys { it in own }.values
        return when (style) {
            NodeGraph.WIRE_DIAGONAL -> diagonal(a, b, aSide, bSide, others, mine)
            NodeGraph.WIRE_CURVED -> style to bent(a, b, aSide, bSide, others, mine)
            NodeGraph.WIRE_STRAIGHT -> style to listOf(a, b)
            else -> style to if (direct(a, b, style, aSide, bSide, own)) directCorners(a, b, aSide, bSide) else {
                val plain = wireCorners(a, b, lane, style, aSide, bSide, g.wireSlope)
                if (isFree(plain, others.map { it.inflate(2f) } + mine.map { it.deflate(3f) })) plain else around(a, b, aSide, bSide, others + mine, spread) ?: plain
            }
        }
    }

    /** Link [l] as a polyline, for hit tests. */
    fun polyline(l: GLink, e: Pair<Offset, Offset>): List<Offset> = route(l, e).let { (style, c) -> wirePolyline(c, style) }

    /** The real nodes standing behind items [items] (nodes, and every node of a group card). */
    fun realNodes(items: Set<String>): Set<String> = g.nodes.filter { n -> n.id in items || items.any { g.group(it) != null && g.inGroup(n.id, it) } }.map { it.id }.toSet()
}

/** A wire shown: link [l], where it starts and ends, its [corners] ([wireCorners]), the [style] it is drawn in ([ScopeView.route]), whether it takes the short way ([directCorners]: it has no lane) and its ends' types ([to]: what comes in, for an input of any type). */
internal data class WireRoute(val l: GLink, val ends: Pair<Offset, Offset>, val corners: List<Offset>, val from: ST, val to: ST, val style: Int, val direct: Boolean = false,
    /** How many lines it is drawn as: a vector's values (2 to 4), else 1. */
    val strands: Int = 1,
    /** Its color has the alpha in it ([com.subspace.stickerlab.anim.NodeWidths.carries]): a thin gray line goes along. */
    val alpha: Boolean = false,
)

/** How many lines a wire of type [t] is drawn as; [values]: how many values the vector in it has. */
internal inline fun strandsOf(t: ST, values: () -> Int): Int = if (t == ST.VECTOR) values().coerceIn(2, 4) else 1

/** The wires of [v] with where they run; [lane]: a wire whose lane is being dragged, and where to. */
internal class Wires(v: ScopeView, lane: Pair<GLink, Float>?, prop: (String, String) -> Int = { _, _ -> 0 }) {
    private val widths = com.subspace.stickerlab.anim.NodeWidths(v.g, prop)
    val routes: List<WireRoute> = v.shown().map { (l, e) ->
        val from = NodeCompiler.outType(v.g, l.from, l.out)
        val to = v.g.node(l.to)?.let { NodeLib.of(it)?.input(l.input)?.type }?.takeIf { it != ST.ANY } ?: from
        val (style, corners) = v.route(l, e, lane?.takeIf { it.first.same(l) }?.second ?: l.lane)
        WireRoute(l, e, corners, from, to, style, v.direct(l, e), strandsOf(from) { widths.output(l.from, l.out) }, from == ST.COLOR && widths.carries(l.from, l.out))
    }
    /** The lane handle of each of [routes] (null: it has no lane): the middle of its upright part. */
    val lanes: List<Offset?> = routes.map { r ->
        if (r.direct || r.style == NodeGraph.WIRE_CURVED || v.vert(r.l) != (NodeSides.RIGHT to NodeSides.LEFT)) null else laneHandle(r.corners)
    }
    /** Where the handle of each of [routes] sits: on its upright part or its wire, beside the other handles and off the cards where it can. */
    val handles: List<Offset> = spreadHandles(
        routes.mapIndexed { i, r -> if (lanes[i] != null) listOf(r.corners[1], r.corners[2]) else wirePolyline(r.corners, r.style) }, v.boxes().values,
    )
    /** The upright parts the other wires hop over. */
    val uprights: Uprights = uprightsOf(routes.filter { it.style != NodeGraph.WIRE_CURVED }.map { it.corners })
}

/** [g] with [src] linked to [dst] (shown in [scope]); unchanged when it cannot be. */
internal fun connect(g: NodeGraph, scope: String?, src: Src, dst: Dst): NodeGraph {
    val here = g.group(scope)
    fun scopePort(k: String) = here?.ins?.firstOrNull { it.key == k }
    fun withPort(gg: NodeGraph, f: (GGroup) -> GGroup) = if (here == null) gg else gg.copy(groups = gg.groups.map { if (it.id == here.id) f(it) else it })
    /** The outside output feeding Group input port [p] of the group shown. */
    fun outside(p: GPort): GLink? = g.links.firstOrNull { l -> p.targets.any { it.node == l.to && it.key == l.input } && here != null && !g.inGroup(l.from, here.id) }
    val targets: List<GRef> = when (dst) {
        is Dst.Real -> listOf(GRef(dst.node, dst.input))
        is Dst.Group -> g.group(dst.group)?.ins?.firstOrNull { it.key == dst.port }?.targets.orEmpty()
        else -> emptyList()
    }
    return when (src) {
        is Src.Real -> when (dst) {
            is Dst.Real, is Dst.Group -> targets.fold(g) { gg, t -> gg.withLink(GLink(src.node, src.out, t.node, t.key, outBottom = src.alt, inTop = dst is Dst.Real && dst.alt)) }
            is Dst.ScopeOutNew -> withPort(g) { it.copy(outs = it.outs + GPort("", "", listOf(GRef(src.node, src.out)))) }
            is Dst.ScopeOut -> {
                // the port shows another output: the links reading it outside follow
                val p = here?.outs?.firstOrNull { it.key == dst.port } ?: return g
                val old = p.targets.firstOrNull() ?: return g
                val gg = withPort(g) { gr -> gr.copy(outs = gr.outs.map { if (it.key == dst.port) it.copy(targets = listOf(GRef(src.node, src.out))) else it }) }
                gg.copy(links = gg.links.map { l -> if (l.from == old.node && l.out == old.key && !g.inGroup(l.to, here.id)) l.copy(from = src.node, out = src.out) else l })
            }
        }
        is Src.ScopeIn -> {
            val p = scopePort(src.port) ?: return g
            if (targets.isEmpty()) return g
            val fed = outside(p)
            val gg = withPort(g) { gr -> gr.copy(ins = gr.ins.map { if (it.key == p.key) it.copy(targets = (it.targets + targets).distinct()) else it }) }
            if (fed == null) gg else targets.fold(gg) { a, t -> a.withLink(GLink(fed.from, fed.out, t.node, t.key)) }
        }
        Src.ScopeInNew -> if (targets.isEmpty()) g else withPort(g) { it.copy(ins = it.ins + GPort("", "", targets)) }
    }.tidyGroups()
}

// ---- wires ------------------------------------------------------------------------------------------

/**
 * The corners a wire from [a] to [b] runs through ([style]: curved and straight: just the ends;
 * rounded: orthogonal ones): out sideways to its lane ([lane], else halfway), up or down, in sideways; a wire going
 * back (into a card left of it) runs round below.
 */
internal fun wireCorners(a: Offset, b: Offset, lane: Float?, style: Int, aSide: Int = NodeSides.RIGHT, bSide: Int = NodeSides.LEFT, slope: Float = 0f): List<Offset> {
    // straight: one line from socket to socket, wherever they are
    if (style == NodeGraph.WIRE_STRAIGHT) return listOf(a, b)
    if (aSide != NodeSides.RIGHT || bSide != NodeSides.LEFT) return sideCorners(a, b, lane, style, aSide, bSide, slope)
    if (style == NodeGraph.WIRE_CURVED) return listOf(a, b)
    if (abs(a.y - b.y) < 0.5f && b.x >= a.x) return listOf(a, b)
    return if (b.x - a.x >= 24f) {
        val lx = (lane ?: ((a.x + b.x) / 2f)).coerceIn(a.x + 10f, b.x - 10f)
        // slanted by [slope]° off upright where the gap leaves room for it (centered on the lane), else upright
        val run = if (slope > 0f) abs(b.y - a.y) * kotlin.math.tan(Math.toRadians(slope.toDouble())).toFloat() else 0f
        if (run > 0.5f && run <= b.x - a.x - 20f) {
            val x1 = (lx - run / 2f).coerceIn(a.x + 10f, b.x - 10f - run)
            listOf(a, Offset(x1, a.y), Offset(x1 + run, b.y), b)
        } else listOf(a, Offset(lx, a.y), Offset(lx, b.y), b)
    } else {
        val x1 = max(a.x + 6f, lane ?: (a.x + 6f))
        val x2 = b.x - 6f
        val my = if (abs(a.y - b.y) > 60f) (a.y + b.y) / 2f else max(a.y, b.y) + 48f
        listOf(a, Offset(x1, a.y), Offset(x1, my), Offset(x2, my), Offset(x2, b.y), b)
    }
}

/** A wire goes the short way up to this length (canvas dp) and this many degrees off its sockets' way out. */
internal const val DIAGONAL_MAX = 340f
internal const val DIAGONAL_ANGLE = 75f

/** Whether a wire can go the short way from [a] to [b]: close, not too steep, and no card of [others] in its way. */
internal fun reaches(a: Offset, b: Offset, aSide: Int, bSide: Int, others: Collection<Rect>): Boolean {
    val d = b - a; val len = d.getDistance()
    if (len < WIRE_NEAR) return true
    if (len > DIAGONAL_MAX) return false
    val na = normal(aSide); val nb = normal(bSide)
    val steep = kotlin.math.cos(Math.toRadians(DIAGONAL_ANGLE.toDouble())).toFloat() * len
    return d.x * na.x + d.y * na.y >= steep && -(d.x * nb.x + d.y * nb.y) >= steep && others.none { cuts(it.deflate(2f), a, b) }
}

/** The short way of a rounded wire: a 25th of the way straight out of each socket, one line in between. */
internal fun directCorners(a: Offset, b: Offset, aSide: Int, bSide: Int): List<Offset> {
    val stub = (b - a).getDistance() * 0.04f
    return listOf(a, a + normal(aSide) * stub, b + normal(bSide) * stub, b)
}

/**
 * A diagonal wire ([NodeGraph.WIRE_DIAGONAL]): straight when it is short, not too steep and no card of [others] is in its way;
 * else a curve, bent as little as gets it past them and the cards it hangs on ([own]) (none does: the plain curve). Its style and corners.
 */
internal fun diagonal(a: Offset, b: Offset, aSide: Int, bSide: Int, others: Collection<Rect>, own: Collection<Rect>): Pair<Int, List<Offset>> {
    if (reaches(a, b, aSide, bSide, others)) return NodeGraph.WIRE_STRAIGHT to listOf(a, b)
    return NodeGraph.WIRE_CURVED to bent(a, b, aSide, bSide, others, own)
}

/** The corners of a curve from [a] to [b], bent as little as gets it past [others] and the cards it hangs on ([own]); none does: the plain curve. */
internal fun bent(a: Offset, b: Offset, aSide: Int, bSide: Int, others: Collection<Rect>, own: Collection<Rect>): List<Offset> {
    val plain = wireCorners(a, b, null, NodeGraph.WIRE_CURVED, aSide, bSide)
    val (c1, c2) = curveHandles(plain)
    val across = if (upright(aSide) && upright(bSide)) Offset(1f, 0f) else Offset(0f, 1f)
    val boxes = others.map { it.inflate(6f) } + own.map { it.deflate(3f) }
    // (its first and last bit may touch the cards it hangs on)
    fun free(c: List<Offset>) = wirePolyline(c, NodeGraph.WIRE_CURVED).let { l -> l.size < 3 || isFree(l.subList(1, l.size - 1), boxes) }
    if (free(plain)) return plain
    for (k in 1..12) for (sign in intArrayOf(1, -1)) {
        val c = listOf(a, c1 + across * (sign * k * 60f), c2 + across * (sign * k * 60f), b)
        if (free(c)) return c
    }
    return plain
}

/** Polyline [l] runs through none of [boxes]. */
internal fun isFree(l: List<Offset>, boxes: Collection<Rect>): Boolean = l.zipWithNext().none { (p, q) -> boxes.any { cuts(it, p, q) } }

/** Room an orthogonal wire going round cards keeps to them; how far it first runs out of its sockets; what a bend costs, as a detour (canvas dp). */
private const val ROUND_GAP = 6f
private const val ROUND_OUT = 4f
private const val ROUND_BEND = 30f

/**
 * The corners of an orthogonal wire from [a] to [b] round [cards] (also those it hangs on): the shortest way with few bends along
 * lines beside the cards in its way. Null: there is none. [spread] (0..3): a little further off the cards.
 */
internal fun around(a: Offset, b: Offset, aSide: Int, bSide: Int, cards: Collection<Rect>, spread: Int = 0): List<Offset>? {
    val run = ROUND_OUT + spread * 1.5f
    val from = a + normal(aSide) * run; val to = b + normal(bSide) * run
    // a card right beside a socket: only not through it
    val boxes = cards.map { r -> r.inflate(ROUND_GAP).let { if (it.contains(from) || it.contains(to)) r.deflate(2f) else it } }
    // first only the cards in the way of the last try count (few lines to search)
    val near = HashSet<Rect>()
    repeat(8) {
        val way = shortest(from, to, normal(aSide), -normal(bSide), near.toList(), 2f + spread * 4f) ?: return null
        val hit = boxes.filter { r -> r !in near && way.zipWithNext().any { (p, q) -> cuts(r, p, q) } }
        if (hit.isEmpty()) return tidy(listOf(a) + way + b)
        near += hit
    }
    return null
}

/** The shortest orthogonal way from [a] to [b] free of [boxes], leaving toward [out] and coming in along [into]; it runs [off] beside them. */
private fun shortest(a: Offset, b: Offset, out: Offset, into: Offset, boxes: List<Rect>, off: Float): List<Offset>? {
    val xs = (listOf(a.x, b.x, (a.x + b.x) / 2f) + boxes.flatMap { listOf(it.left - off, it.right + off) }).distinct().sorted()
    val ys = (listOf(a.y, b.y, (a.y + b.y) / 2f) + boxes.flatMap { listOf(it.top - off, it.bottom + off) }).distinct().sorted()
    val dirs = listOf(Offset(1f, 0f), Offset(-1f, 0f), Offset(0f, 1f), Offset(0f, -1f))
    // (compared by value: -0 is 0)
    fun dir(o: Offset) = dirs.indexOfFirst { it.x == o.x && it.y == o.y }
    fun id(x: Int, y: Int, d: Int) = (y * xs.size + x) * 4 + d
    val cost = FloatArray(xs.size * ys.size * 4) { Float.MAX_VALUE }
    val before = IntArray(cost.size) { -1 }
    val queue = java.util.PriorityQueue<Pair<Float, Int>>(compareBy { it.first })
    val start = id(xs.indexOf(a.x), ys.indexOf(a.y), dir(out))
    cost[start] = 0f; queue += 0f to start
    val gx = xs.indexOf(b.x); val gy = ys.indexOf(b.y); val gd = dir(into)
    while (queue.isNotEmpty()) {
        val (c, k) = queue.poll()!!
        if (c > cost[k]) continue
        val d = k % 4; val x = k / 4 % xs.size; val y = k / 4 / xs.size
        if (x == gx && y == gy && d == gd) {
            val way = ArrayList<Offset>()
            var at = k
            while (at >= 0) { way += Offset(xs[at / 4 % xs.size], ys[at / 4 / xs.size]); at = before[at] }
            return way.reversed()
        }
        fun go(to: Int, price: Float) { if (c + price < cost[to]) { cost[to] = c + price; before[to] = k; queue += c + price to to } }
        // a turn on the spot (never straight back)
        for (e in 0..3) if (e / 2 != d / 2) go(id(x, y, e), ROUND_BEND)
        val nx = x + dirs[d].x.toInt(); val ny = y + dirs[d].y.toInt()
        if (nx !in xs.indices || ny !in ys.indices) continue
        val p = Offset(xs[x], ys[y]); val q = Offset(xs[nx], ys[ny])
        if (boxes.none { cuts(it, p, q) }) go(id(nx, ny, d), (q - p).getDistance())
    }
    return null
}

/** [l] without the points on a straight part or on top of each other. */
private fun tidy(l: List<Offset>): List<Offset> {
    val out = ArrayList<Offset>()
    for (p in l) {
        if (out.isNotEmpty() && (out.last() - p).getDistance() < 0.01f) continue
        if (out.size > 1) {
            val u = out.last() - out[out.size - 2]; val v = p - out.last()
            if (abs(u.x * v.y - u.y * v.x) < 0.01f && u.x * v.x + u.y * v.y > 0f) out.removeAt(out.size - 1)
        }
        out += p
    }
    return out
}

/** Whether the line from [a] to [b] runs through [r]. */
private fun cuts(r: Rect, a: Offset, b: Offset): Boolean {
    if (r.width <= 0f || r.height <= 0f) return false
    var t0 = 0f; var t1 = 1f
    val d = b - a
    fun clip(p: Float, q: Float): Boolean {
        if (p == 0f) return q >= 0f
        val t = q / p
        if (p < 0f) t0 = max(t0, t) else t1 = min(t1, t)
        return t0 <= t1
    }
    return clip(-d.x, a.x - r.left) && clip(d.x, r.right - a.x) && clip(-d.y, a.y - r.top) && clip(d.y, r.bottom - a.y)
}

/** How far a wire runs straight out of a top / bottom socket before it turns. */
private const val STUB = 16f

/** The way out of a card's edge [side] ([NodeSides]). */
private fun normal(side: Int) = when (side) {
    NodeSides.BOTTOM -> Offset(0f, 1f); NodeSides.TOP -> Offset(0f, -1f); NodeSides.LEFT -> Offset(-1f, 0f); else -> Offset(1f, 0f)
}

/** The side is the top or the bottom edge. */
private fun upright(side: Int) = side == NodeSides.TOP || side == NodeSides.BOTTOM

/**
 * A wire leaving edge [aSide] and entering edge [bSide] (not the usual right → left). Curved: its
 * two control points out of the edges ([a], c1, c2, [b]); orthogonal: the fewest bends that fit
 * (straight, one bend, down-across-down), else a short stub out of each edge, routed as usual
 * between them.
 */
private fun sideCorners(a: Offset, b: Offset, lane: Float?, style: Int, aSide: Int, bSide: Int, slope: Float = 0f): List<Offset> {
    val na = normal(aSide); val nb = normal(bSide)
    if (style == NodeGraph.WIRE_CURVED) {
        val d = max(40f, max(abs(b.x - a.x), abs(b.y - a.y)) * 0.5f)
        return listOf(a, a + na * d, b + nb * d, b)
    }
    // how far b lies along a's way out, and a along b's
    val alongA = (b - a).let { it.x * na.x + it.y * na.y }
    val alongB = (a - b).let { it.x * nb.x + it.y * nb.y }
    // facing each other on one line: straight
    if (na == -nb && alongA > 0f && (if (upright(aSide)) abs(a.x - b.x) < 0.5f else abs(a.y - b.y) < 0.5f)) return listOf(a, b)
    // at right angles, each ahead of the other's edge: one bend
    if (upright(aSide) != upright(bSide) && alongA >= STUB && alongB >= STUB) {
        return listOf(a, if (upright(aSide)) Offset(a.x, b.y) else Offset(b.x, a.y), b)
    }
    // facing each other, offset: out, across halfway, in
    if (na == -nb && alongA >= 2 * STUB) {
        return if (upright(aSide)) { val my = (a.y + b.y) / 2f; listOf(a, Offset(a.x, my), Offset(b.x, my), b) }
        else { val mx = lane ?: ((a.x + b.x) / 2f); listOf(a, Offset(mx, a.y), Offset(mx, b.y), b) }
    }
    val a0 = a + na * STUB
    val b0 = b + nb * STUB
    val inner = wireCorners(a0, b0, lane, style, slope = slope)
    val out = ArrayList<Offset>()
    out += a
    for (p in inner) if ((out.last() - p).getDistance() > 0.01f) out += p
    if ((out.last() - b).getDistance() > 0.01f) out += b
    return out
}

/** The upright part of a wire a lane handle moves (its middle and the lane's x), if it has one. */
internal fun laneHandle(c: List<Offset>): Offset? =
    if (c.size != 4 || abs(c[0].y - c[1].y) > 0.5f || abs(c[2].y - c[3].y) > 0.5f) null else Offset((c[1].x + c[2].x) / 2f, (c[1].y + c[2].y) / 2f)

/** The middle of a wire's polyline, for its handle: of its one line, else its middle corner. */
internal fun polyMiddle(l: List<Offset>): Offset = if (l.size == 2) (l[0] + l[1]) / 2f else l[l.size / 2]

/** Handles keep this far from each other (canvas dp). */
internal const val HANDLE_GAP = 22f

/** The point [t] (0..1) of the way along [l]. */
internal fun along(l: List<Offset>, t: Float): Offset {
    var left = l.zipWithNext().sumOf { (p, q) -> (q - p).getDistance().toDouble() }.toFloat() * t
    for ((p, q) in l.zipWithNext()) {
        val d = (q - p).getDistance()
        if (left <= d) return if (d <= 0f) p else p + (q - p) * (left / d)
        left -= d
    }
    return l.last()
}

/** A place for a handle on each of [lines]: its middle, else as little off it as keeps it [HANDLE_GAP] from the ones before and off [cards]; no room: the freest. */
internal fun spreadHandles(lines: List<List<Offset>>, cards: Collection<Rect>): List<Offset> {
    val placed = ArrayList<Offset>()
    for (l in lines) {
        val spots = (0..16).map { k -> along(l, 0.5f + (if (k % 2 == 1) 1 else -1) * ((k + 1) / 2) * 0.05f) }
        fun room(p: Offset) = placed.minOfOrNull { (it - p).getDistance() } ?: Float.MAX_VALUE
        val free = spots.filter { p -> cards.none { it.contains(p) } }.ifEmpty { spots }
        placed += free.firstOrNull { room(it) >= HANDLE_GAP } ?: spots.firstOrNull { room(it) >= HANDLE_GAP } ?: free.maxBy { room(it) }
    }
    return placed
}

/** Sockets closer than this (canvas dp) are joined by a straight line, whatever the wires' style: a bend has no room there. */
internal const val WIRE_NEAR = 56f

private fun near(a: Offset, b: Offset) = (b - a).getDistance() < WIRE_NEAR

/** A wire with corners [c] ([wireCorners]) as a polyline (a curve sampled), for hit tests. */
internal fun wirePolyline(c: List<Offset>, style: Int): List<Offset> {
    val a = c.first(); val b = c.last()
    if (near(a, b)) return listOf(a, b)
    if (style != NodeGraph.WIRE_CURVED) return c
    val (c1, c2) = curveHandles(c)
    return (0..16).map { i ->
        val t = i / 16f; val u = 1 - t
        Offset(
            u * u * u * a.x + 3 * u * u * t * c1.x + 3 * u * t * t * c2.x + t * t * t * b.x,
            u * u * u * a.y + 3 * u * u * t * c1.y + 3 * u * t * t * c2.y + t * t * t * b.y,
        )
    }
}

/** A curved wire's control points: given ([sideCorners]: four points), else sideways from its ends. */
internal fun curveHandles(c: List<Offset>): Pair<Offset, Offset> {
    if (c.size == 4) return c[1] to c[2]
    val a = c.first(); val b = c.last()
    val dx = max(40f, abs(b.x - a.x) * 0.5f)
    return Offset(a.x + dx, a.y) to Offset(b.x - dx, b.y)
}

/** The upright parts of wires (x, y0, y1), where others hop over them. */
internal class Uprights(val list: List<Triple<Float, Float, Float>>)

internal fun uprightsOf(wires: List<List<Offset>>): Uprights = Uprights(wires.flatMap { c ->
    c.zipWithNext().filter { (p, q) -> abs(p.x - q.x) < 0.5f && abs(p.y - q.y) > 1f }.map { (p, q) -> Triple(p.x, min(p.y, q.y), max(p.y, q.y)) }
})

/**
 * Wire [c] (corners in canvas dp, see [wireCorners]) drawn: [map] = canvas dp → screen px,
 * [scale] = px per dp; rounded corners, a small hop over the upright parts of other wires
 * ([others]) on its level parts. [glow]: a wide soft line under it (wires of the selection).
 */
internal fun DrawScope.drawWire(c: List<Offset>, style: Int, from: Color, to: Color, scale: Float, map: (Offset) -> Offset, others: Uprights?, glow: Color? = null, width: Float = 2.5f, dashed: Boolean = false,
    /** So many thin lines side by side, the [gap]'s color between them. */
    strands: Int = 1, gap: Color = Color.Black,
    /** A thin gray line along it. */
    alpha: Boolean = false,
) {
    val p = Path()
    if (near(c.first(), c.last())) {
        val a = map(c.first()); val b = map(c.last())
        p.moveTo(a.x, a.y); p.lineTo(b.x, b.y)
    } else if (style == NodeGraph.WIRE_CURVED) {
        val a = map(c.first()); val b = map(c.last())
        val (h1, h2) = curveHandles(c).let { (x, y) -> map(x) to map(y) }
        p.moveTo(a.x, a.y); p.cubicTo(h1.x, h1.y, h2.x, h2.y, b.x, b.y)
    } else {
        val r = if (style == NodeGraph.WIRE_ROUNDED) 8f else 0f
        val hop = 5f
        p.moveTo(map(c[0]).x, map(c[0]).y)
        for (i in 1 until c.size) {
            val prev = c[i - 1]; val cur = c[i]
            val next = c.getOrNull(i + 1)
            val segLen = (cur - prev).getDistance()
            // where this part ends: short of the corner by the corner's radius
            val rr = if (next == null) 0f else min(r, min(segLen / 2f, (next - cur).getDistance() / 2f))
            val dir = if (segLen > 0f) (cur - prev) / segLen else Offset.Zero
            val end = cur - dir * rr
            // hops on level parts over others' upright parts
            if (others != null && style != NodeGraph.WIRE_STRAIGHT && abs(prev.y - cur.y) < 0.5f && segLen > 2 * hop) {
                val lo = min(prev.x, cur.x) + max(rr, hop) + 1f; val hi = max(prev.x, cur.x) - max(rr, hop) - 1f
                val xs = others.list.filter { (x, y0, y1) -> x in lo..hi && cur.y > y0 + 1f && cur.y < y1 - 1f }.map { it.first }.distinct()
                    .sortedBy { if (dir.x >= 0) it else -it }
                for (x in xs) {
                    val s = map(Offset(x - hop * dir.x, cur.y)); val e = map(Offset(x + hop * dir.x, cur.y))
                    p.lineTo(s.x, s.y)
                    val ctr = map(Offset(x, cur.y)); val rad = hop * scale
                    p.arcTo(Rect(ctr.x - rad, ctr.y - rad, ctr.x + rad, ctr.y + rad), if (dir.x >= 0) 180f else 0f, if (dir.x >= 0) 180f else -180f, false)
                    p.lineTo(e.x, e.y)
                }
            }
            val ep = map(end)
            p.lineTo(ep.x, ep.y)
            if (next != null && rr > 0f) {
                val nd = (next - cur) / (next - cur).getDistance()
                val q = map(cur + nd * rr)
                val cp = map(cur)
                p.quadraticTo(cp.x, cp.y, q.x, q.y)
            }
        }
    }
    // side by side: a wide line with narrower ones in it, in turns the gap's color and its own
    val many = strands > 1 && !dashed
    val full = if (many) strands * STRAND + (strands - 1) * STRAND_GAP else width
    val a = map(c.first()); val b = map(c.last())
    if (glow != null) drawPath(p, glow.copy(alpha = 0.3f), style = Stroke(width = max(6.5f, full + 4f) * scale, cap = StrokeCap.Round))
    else if (!dashed) drawPath(p, Color.Black.copy(alpha = 0.35f), style = Stroke(width = (full + 2f) * scale, cap = StrokeCap.Round))
    val brush = if (from == to) Brush.linearGradient(listOf(from, from)) else Brush.linearGradient(listOf(from, to), start = a, end = b)
    // a wire into the Preview node: dotted (it only shows, it changes nothing)
    val dots = if (dashed) androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(0.1f, 6f * scale), 0f) else null
    drawPath(p, brush, style = Stroke(width = full * scale, cap = StrokeCap.Round, pathEffect = dots))
    if (many) {
        var w = full - 2 * STRAND; var own = false
        while (w > 0.1f) {
            if (own) drawPath(p, brush, style = Stroke(width = w * scale)) else drawPath(p, gap, style = Stroke(width = w * scale))
            w -= 2 * if (own) STRAND else STRAND_GAP
            own = !own
        }
    }
    if (alpha && !dashed) {
        val q = beside(p, (width / 2f + ALPHA_GAP) * scale, 3f * scale)
        drawPath(q, Color.Black.copy(alpha = 0.35f), style = Stroke(width = (STRAND + 1.4f) * scale))
        drawPath(q, ALPHA_GRAY, style = Stroke(width = STRAND * scale))
    }
}

/** [p] moved [by] px to its right side (seen along it), as straight bits of [step] px. */
private fun beside(p: Path, by: Float, step: Float): Path {
    val m = android.graphics.PathMeasure(p.asAndroidPath(), false)
    val n = (m.length / step.coerceAtLeast(1f)).toInt().coerceIn(1, 600)
    val at = FloatArray(2); val dir = FloatArray(2)
    return Path().also { q ->
        for (i in 0..n) {
            if (!m.getPosTan(m.length * i / n, at, dir)) continue
            val x = at[0] - dir[1] * by; val y = at[1] + dir[0] * by
            if (q.isEmpty) q.moveTo(x, y) else q.lineTo(x, y)
        }
    }
}

/** The alpha that goes along a color's wire: its gray, and how far from the wire's edge it runs (canvas dp). */
internal val ALPHA_GRAY = Color(0xFF9A9AA2)
private const val ALPHA_GAP = 2.4f

/** The width of each line of a vector's wire and of the gaps between them (canvas dp). */
private const val STRAND = 1.1f
private const val STRAND_GAP = 1.2f

/** The box (canvas dp) wire [c] stays inside, a little bigger: a level or upright wire has a size too. */
internal fun wireBox(c: List<Offset>, style: Int): Rect {
    // a curve stays inside the box of its ends and handles
    val pts = if (style == NodeGraph.WIRE_CURVED) curveHandles(c).let { (a, b) -> listOf(c.first(), a, b, c.last()) } else c
    return Rect(pts.minOf { it.x }, pts.minOf { it.y }, pts.maxOf { it.x }, pts.maxOf { it.y }).inflate(1f)
}

/** The distance from [p] to polyline [l]. */
internal fun distanceTo(l: List<Offset>, p: Offset): Float = l.zipWithNext().minOfOrNull { (a, b) -> segDist(a, b, p) } ?: Float.MAX_VALUE

private fun segDist(a: Offset, b: Offset, p: Offset): Float {
    val ab = b - a
    val len2 = ab.x * ab.x + ab.y * ab.y
    val t = if (len2 <= 0f) 0f else (((p - a).x * ab.x + (p - a).y * ab.y) / len2).coerceIn(0f, 1f)
    return (p - (a + ab * t)).getDistance()
}

/** Where polylines [a] and [b] first cross, if they do. */
internal fun crossing(a: List<Offset>, b: List<Offset>): Offset? {
    for ((p1, p2) in a.zipWithNext()) for ((q1, q2) in b.zipWithNext()) {
        val r = p2 - p1; val s = q2 - q1
        val den = r.x * s.y - r.y * s.x
        if (abs(den) < 1e-6f) continue
        val qp = q1 - p1
        val t = (qp.x * s.y - qp.y * s.x) / den
        val u = (qp.x * r.y - qp.y * r.x) / den
        if (t in 0f..1f && u in 0f..1f) return p1 + r * t
    }
    return null
}

/** Whether [p] lies inside the closed polygon [poly] (a lasso). */
internal fun insideLasso(poly: List<Offset>, p: Offset): Boolean {
    var inside = false
    var j = poly.size - 1
    for (i in poly.indices) {
        val a = poly[i]; val b = poly[j]
        if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x) inside = !inside
        j = i
    }
    return inside
}

// ---- connection tools ---------------------------------------------------------------------------------

/** The links shown in [v] that stroke [stroke] (canvas dp) crosses, with where it crosses each. */
internal fun crossed(v: ScopeView, stroke: List<Offset>): List<Pair<GLink, Offset>> = v.g.links.mapNotNull { l ->
    val e = v.ends(l) ?: return@mapNotNull null
    crossing(v.polyline(l, e), stroke)?.let { l to it }
}

/** Every wire shown in [v] given its own lane, so upright parts that would lie on top of each other run side by side. */
internal fun autoSpace(v: ScopeView): NodeGraph {
    val gap = 10f
    val placed = ArrayList<Triple<Float, Float, Float>>()
    val lanes = HashMap<GLink, Float>()
    val list = v.g.links.mapNotNull { l -> v.ends(l)?.let { l to it } }.filter { (_, e) -> e.second.x - e.first.x >= 24f && abs(e.first.y - e.second.y) >= 0.5f }
        .sortedBy { (_, e) -> (e.first.x + e.second.x) / 2f }
    for ((l, e) in list) {
        val (a, b) = e
        val y0 = min(a.y, b.y); val y1 = max(a.y, b.y)
        fun free(x: Float) = placed.none { (px, p0, p1) -> abs(px - x) < gap && p0 < y1 + 4f && y0 < p1 + 4f }
        // the same output's wires share their lane (they split at one point)
        val shared = placed.zip(list.take(placed.size)).firstOrNull { (_, o) -> o.first.from == l.from && o.first.out == l.out }?.first?.first
        var x = shared ?: ((a.x + b.x) / 2f)
        if (shared == null) {
            var k = 0
            while (!free(x) && k < 40) { k++; x = (a.x + b.x) / 2f + (if (k % 2 == 1) 1 else -1) * gap * ((k + 1) / 2) }
        }
        x = x.coerceIn(a.x + 10f, b.x - 10f)
        placed += Triple(x, y0, y1)
        lanes[l] = x
    }
    return v.g.copy(links = v.g.links.map { l -> lanes[l]?.let { l.copy(lane = it) } ?: l })
}

/**
 * The links of [g] that [old] does not have, each given a lane beside the wires already there
 * ([gap] apart, parallel to them) instead of on top of one; a wire from an output that already
 * has one shares its lane (they split at one point). [v]: where things are.
 */
internal fun spaceNewLinks(v: ScopeView, old: NodeGraph, g: NodeGraph, gap: Float = 10f): NodeGraph {
    class Up(val l: GLink, val x: Float, val y0: Float, val y1: Float)
    val placed = old.links.mapNotNull { l ->
        val (a, b) = v.ends(l) ?: return@mapNotNull null
        if (g.styleOf(l) != NodeGraph.WIRE_ROUNDED || v.direct(l, a to b)) return@mapNotNull null
        val c = wireCorners(a, b, l.lane, g.styleOf(l), v.vert(l).first, v.vert(l).second, g.wireSlope)
        if (c.size == 4) Up(l, (c[1].x + c[2].x) / 2f, min(a.y, b.y), max(a.y, b.y)) else null
    }.toMutableList()
    var changed = false
    val links = g.links.map { l ->
        if (l.lane != null || g.styleOf(l) != NodeGraph.WIRE_ROUNDED || old.links.any { it.same(l) }) return@map l
        val (a, b) = v.ends(l) ?: return@map l
        if (b.x - a.x < 24f || abs(a.y - b.y) < 0.5f || v.direct(l, a to b)) return@map l
        val y0 = min(a.y, b.y); val y1 = max(a.y, b.y)
        val shared = placed.firstOrNull { it.l.from == l.from && it.l.out == l.out }?.x
        fun free(x: Float) = placed.none { u -> (u.l.from != l.from || u.l.out != l.out) && abs(u.x - x) < gap && u.y0 < y1 + 4f && y0 < u.y1 + 4f }
        val mid = (a.x + b.x) / 2f
        var x = shared ?: mid
        if (shared == null) {
            var k = 0
            while (!free(x) && k < 40) { k++; x = mid + (if (k % 2 == 1) 1 else -1) * gap * ((k + 1) / 2) }
        }
        x = x.coerceIn(a.x + 10f, b.x - 10f)
        placed += Up(l, x, y0, y1)
        // halfway (no other wire there): no lane of its own, it keeps following its cards
        if (abs(x - mid) < 0.01f) l else { changed = true; l.copy(lane = x) }
    }
    return if (changed) g.copy(links = links) else g
}

/**
 * Node [id] put into wire [l] (moved to [at]): the wire's output into its best input (one of the
 * wire's type, else one that converts it), its best output (of the type the wire went into) on
 * to where the wire went. Unchanged when the node has no input or output.
 */
internal fun insetNode(g: NodeGraph, l: GLink, id: String, at: Offset): NodeGraph {
    val n = g.node(id) ?: return g
    val d = NodeLib.of(n) ?: return g
    val ins = d.ins.filter { !it.hidden }
    if (ins.isEmpty() || d.outs.isEmpty()) return g
    val t = com.subspace.stickerlab.anim.NodeCompiler.outType(g, l.from, l.out)
    val input = ins.firstOrNull { it.type == t } ?: (if (t == ST.IMAGE) null else ins.firstOrNull { it.type != ST.IMAGE }) ?: ins.first()
    val want = g.node(l.to)?.let { NodeLib.of(it)?.input(l.input)?.type }
    val output = d.outs.firstOrNull { it.type == want } ?: d.outs.firstOrNull { it.type == t } ?: d.outs.first()
    // the node's own wires out of the way of the new ones (not one into itself)
    val base = g.copy(
        nodes = g.nodes.map { if (it.id == id) it.copy(x = at.x, y = at.y) else it },
        links = g.links.filterNot { it.same(l) },
    )
    return base.withLink(GLink(l.from, l.out, id, input.key)).withLink(GLink(id, output.key, l.to, l.input)).tidyGroups()
}

/** The links [cut] crosses, gone. */
internal fun cutLinks(g: NodeGraph, cut: List<GLink>): NodeGraph = g.copy(links = g.links.filterNot { l -> cut.any { it.same(l) } }).tidyGroups()

/**
 * The crossed wires [hits] of each output joined in a junction (a Reroute) where the stroke
 * crossed them: the output into it, it into every input they went to. Placed in [scope].
 */
internal fun junction(g0: NodeGraph, hits: List<Pair<GLink, Offset>>, scope: String?): NodeGraph {
    var g = g0
    for ((src, group) in hits.groupBy { it.first.from to it.first.out }) {
        val at = group.map { it.second }.let { ps -> Offset(ps.map { it.x }.average().toFloat(), ps.map { it.y }.average().toFloat()) }
        val id = g.newId()
        g = g.copy(nodes = g.nodes + GNode(id, NodeLib.REROUTE, at.x - NodeLayout.DOT / 2, at.y - NodeLayout.DOT / 2, group = scope))
        g = g.copy(links = g.links.filterNot { l -> group.any { it.first.same(l) } } + GLink(src.first, src.second, id, "in") + group.map { (l, _) -> GLink(id, "out", l.to, l.input) })
    }
    return g.tidyGroups()
}

/** The next free Jump name ("J1", "J2"…). */
internal fun nextJump(g: NodeGraph): String {
    val used = g.nodes.filter { it.type == NodeGraph.JUMP_IN }.map { it.ref }.toSet()
    var i = 1
    while ("J$i" in used) i++
    return "J$i"
}

/**
 * The crossed wires [hits] of each output made wireless: a Jump in by the output, a Jump out of
 * the same name by every input they went to (in [v]'s scope).
 */
internal fun jumper(v: ScopeView, hits: List<Pair<GLink, Offset>>): NodeGraph {
    var g = v.g
    for ((src, group) in hits.groupBy { it.first.from to it.first.out }) {
        val name = nextJump(g)
        val (a, _) = v.ends(group.first().first) ?: continue
        val jin = g.newId()
        g = g.copy(nodes = g.nodes + GNode(jin, NodeGraph.JUMP_IN, a.x + 28f, a.y - NodeLayout.PILL / 2, ref = name, group = v.scope))
        var links = g.links.filterNot { l -> group.any { it.first.same(l) } } + GLink(src.first, src.second, jin, "in")
        for ((l, _) in group) {
            val b = v.ends(l)?.second ?: continue
            val jout = g.newId()
            g = g.copy(nodes = g.nodes + GNode(jout, NodeGraph.JUMP_OUT, b.x - NodeLayout.JUMP_W - 28f, b.y - NodeLayout.PILL / 2, ref = name, group = v.scope))
            links = links + GLink(jout, "out", l.to, l.input)
        }
        g = g.copy(links = links)
    }
    return g.tidyGroups()
}

// ---- copy / paste --------------------------------------------------------------------------------------

/** What the node editor's Copy put aside (the newest first), for every Node effect. */
internal object NodeClipboard {
    sealed class Entry(val label: String)
    /** Nodes and groups with their links among themselves and their values. */
    class Nodes(label: String, val nodes: List<GNode>, val links: List<GLink>, val groups: List<GGroup>, val params: Map<String, Float>, val colors: Map<String, Int>) : Entry(label)
    /** The values of one node of type [type] (keys without the node's id). */
    class Values(label: String, val type: String, val params: Map<String, Float>, val colors: Map<String, Int>) : Entry(label)
    /** An output to link from (Link socket), in effect [mod]. */
    /** A socket copied: output [out] of [node], or (an [input]) its input [out]. Pasted, it is linked to a socket of the other side. */
    class Socket(label: String, val mod: String, val node: String, val out: String, val input: Boolean = false) : Entry(label)

    enum class Priority(val label: String) { AUTO("Auto"), VALUES("Values"), LINK("Link") }

    val entries = mutableStateListOf<Entry>()
    var priority by mutableStateOf(Priority.AUTO)

    fun add(e: Entry) {
        entries.add(0, e)
        while (entries.size > 6) entries.removeAt(entries.size - 1)
    }

    /** What Paste uses now, by [priority]. */
    fun current(): Entry? = when (priority) {
        Priority.AUTO -> entries.firstOrNull()
        Priority.VALUES -> entries.firstOrNull { it is Values } ?: entries.firstOrNull()
        Priority.LINK -> entries.firstOrNull { it is Socket } ?: entries.firstOrNull()
    }
}

/** Items [items] of [v] (nodes and group cards, with everything in them) as a clipboard entry. */
internal fun copyItems(v: ScopeView, m: Effect, items: Set<String>): NodeClipboard.Nodes? {
    val g = v.g
    val ids = v.realNodes(items).filter { g.node(it)?.type != NodeLib.OUTPUT }.toSet()
    val gids = g.groups.filter { gr -> items.any { it == gr.id || g.groupIn(gr.id, it) } }.map { it.id }.toSet()
    if (ids.isEmpty() && gids.isEmpty()) return null
    val pre = ids.map { "$it." }
    fun mine(k: String) = pre.any { k.startsWith(it) }
    val names = items.mapNotNull { id -> g.node(id)?.let { NodeLib.of(it)?.label } ?: g.group(id)?.name }
    val label = if (names.size == 1) names[0] else "${names.size} nodes"
    return NodeClipboard.Nodes(
        label, g.nodes.filter { it.id in ids }, g.links.filter { it.from in ids && it.to in ids },
        g.groups.filter { it.id in gids }, m.params.filterKeys(::mine), m.colors.filterKeys(::mine),
    )
}

/**
 * Entry [c] pasted into [m]'s graph in [scope], its top-left at [at]: new ids for everything (a
 * pasted pair of Jumps gets a name of its own). Returns the effect and the items pasted.
 */
internal fun pasteNodes(m: Effect, g0: NodeGraph, c: NodeClipboard.Nodes, scope: String?, at: Offset): Pair<Effect, Set<String>> {
    var g = g0
    val nodeMap = HashMap<String, String>()
    for (n in c.nodes) { val id = g.newId(); nodeMap[n.id] = id; g = g.copy(nodes = g.nodes + GNode(id, "")) }
    val groupMap = HashMap<String, String>()
    for (gr in c.groups) { val id = g.newGroupId(); groupMap[gr.id] = id; g = g.copy(groups = g.groups + GGroup(id, "")) }
    g = g0
    val copied = c.groups.map { it.id }.toSet()
    // the items at the top of what was copied move to [at]
    val tops = c.nodes.filter { it.group !in copied }.map { Offset(it.x, it.y) } + c.groups.filter { it.parent !in copied }.map { Offset(it.x, it.y) }
    val o = Offset(tops.minOfOrNull { it.x } ?: 0f, tops.minOfOrNull { it.y } ?: 0f)
    val d = at - o
    val jumps = HashMap<String, String>()
    var used = g
    for (n in c.nodes.filter { it.type == NodeGraph.JUMP_IN }) {
        val name = nextJump(used); jumps[n.ref] = name
        used = used.copy(nodes = used.nodes + GNode("_", NodeGraph.JUMP_IN, ref = name))
    }
    // the sockets and values of a stack's effects are named by effect id: old id → new id
    val fxIds = HashMap<String, String>()
    fun named(k: String) = k.split('~').let { p -> if (p.size < 2) k else p.mapIndexed { i, s -> if (i == 1) fxIds[s] ?: s else s }.joinToString("~") }
    val nodes = c.nodes.map { n ->
        val top = n.group !in copied
        n.copy(
            id = nodeMap.getValue(n.id), group = if (top) scope else groupMap[n.group],
            x = if (top) n.x + d.x else n.x, y = if (top) n.y + d.y else n.y,
            ref = if (n.type == NodeGraph.JUMP_IN || n.type == NodeGraph.JUMP_OUT) jumps[n.ref] ?: n.ref else n.ref,
            // a stack's effects get new ids (their values' paths are by effect id)
            mods = n.mods.map { fx -> NodeStack.fresh(fx).also { fxIds[fx.id] = it.id } },
            drive = n.drive.map { d -> fxIds[d.substringBefore('~')]?.let { it + "~" + d.substringAfter('~') } ?: d },
        )
    }
    fun ref(r: GRef) = GRef(nodeMap[r.node] ?: r.node, named(r.key))
    val groups = c.groups.map { gr ->
        val top = gr.parent !in copied
        gr.copy(
            id = groupMap.getValue(gr.id), parent = if (top) scope else groupMap[gr.parent],
            x = if (top) gr.x + d.x else gr.x, y = if (top) gr.y + d.y else gr.y,
            ins = gr.ins.map { p -> p.copy(targets = p.targets.map(::ref)) }, outs = gr.outs.map { p -> p.copy(targets = p.targets.map(::ref)) },
        )
    }
    val links = c.links.map { l -> l.copy(from = nodeMap.getValue(l.from), to = nodeMap.getValue(l.to), out = named(l.out), input = named(l.input)) }
    fun key(k: String): String { val id = k.substringBefore('.'); return (nodeMap[id] ?: id) + "." + named(k.substringAfter('.')) }
    val ng = g.copy(nodes = g.nodes + nodes, links = g.links + links, groups = g.groups + groups).tidyGroups()
    val pasted = nodes.filter { it.group == scope }.map { it.id } + groups.filter { it.parent == scope }.map { it.id }
    return m.copy(graph = ng, params = m.params + c.params.mapKeys { key(it.key) }, colors = m.colors + c.colors.mapKeys { key(it.key) }) to pasted.toSet()
}

/** Node [n]'s values as a clipboard entry. */
internal fun copyValues(m: Effect, n: GNode): NodeClipboard.Values {
    val pre = "${n.id}."
    return NodeClipboard.Values(
        "${NodeLib.of(n)?.label ?: n.type} values", n.type,
        m.params.filterKeys { it.startsWith(pre) }.mapKeys { it.key.removePrefix(pre) },
        m.colors.filterKeys { it.startsWith(pre) }.mapKeys { it.key.removePrefix(pre) },
    )
}

/** Values [c] put on nodes [ids] of the same type. */
internal fun pasteValues(m: Effect, g: NodeGraph, c: NodeClipboard.Values, ids: Set<String>): Effect {
    val to = g.nodes.filter { it.id in ids && it.type == c.type }
    if (to.isEmpty()) return m
    return m.copy(
        params = m.params + to.flatMap { n -> c.params.map { (k, v) -> "${n.id}.$k" to v } },
        colors = m.colors + to.flatMap { n -> c.colors.map { (k, v) -> "${n.id}.$k" to v } },
    )
}

/** Output [s] linked into the first free input of each node [ids] that takes its type (else its first input). */
internal fun pasteLink(g: NodeGraph, s: NodeClipboard.Socket, ids: Set<String>, prop: (String, String) -> Int): NodeGraph {
    if (g.node(s.node) == null) return g
    val t = NodeCompiler.outType(g, s.node, s.out)
    var ng = g
    for (id in ids) {
        val n = g.node(id) ?: continue
        if (n.id == s.node) continue
        val ins = NodeLib.of(n)?.visibleInputs { k -> prop(n.id, k) } ?: continue
        val free = ins.filter { g.linkInto(n.id, it.key) == null }
        val target = free.firstOrNull { it.type == t || it.type == ST.ANY } ?: free.firstOrNull { t != ST.IMAGE && it.type != ST.IMAGE } ?: ins.firstOrNull() ?: continue
        ng = ng.withLink(GLink(s.node, s.out, n.id, target.key))
    }
    return ng.tidyGroups()
}

/** A socket picked in the editor (a tap on its dot): node [node]'s input or output [key]. */
internal data class SockRef(val node: String, val key: String, val input: Boolean)

/** Picks a socket ([LocalSockPick]): what is picked now, and the tap. */
internal class SockPick(val picked: SockRef?, val pick: (SockRef) -> Unit)
internal val LocalSockPick = androidx.compose.runtime.compositionLocalOf<SockPick?> { null }

/**
 * Socket [s] pasted: linked to the picked socket [at] of the other side when there is one, else
 * to the best fitting socket of the selected nodes [ids] (an output copied: into their inputs, see
 * [pasteLink]; an input copied: the first node's output of its type into it).
 */
internal fun pasteSocket(g: NodeGraph, s: NodeClipboard.Socket, at: SockRef?, ids: Set<String>, prop: (String, String) -> Int): NodeGraph {
    val src = g.node(s.node) ?: return g
    if (!s.input) {
        if (at != null && at.input && at.node != s.node) return g.withLink(GLink(s.node, s.out, at.node, at.key)).tidyGroups()
        return pasteLink(g, s, ids, prop)
    }
    if (at != null && !at.input && at.node != s.node) return g.withLink(GLink(at.node, at.key, s.node, s.out)).tidyGroups()
    val t = NodeLib.of(src)?.input(s.out)?.type ?: ST.ANY
    for (id in ids) {
        val n = g.node(id) ?: continue
        if (id == s.node) continue
        val outs = NodeLib.of(n)?.outs ?: continue
        val o = outs.firstOrNull { t == ST.ANY || NodeCompiler.outType(g, id, it.key) == t } ?: outs.firstOrNull { t != ST.IMAGE && it.type != ST.IMAGE } ?: continue
        return g.withLink(GLink(id, o.key, s.node, s.out)).tidyGroups()
    }
    return g
}

/** Items [items] gone, with their values (the Output stays). */
/** The junctions (Reroutes) among [items] that have a wire in and a wire out. */
internal fun junctionsWired(g: NodeGraph, items: Set<String>): List<String> = items.filter { id ->
    g.node(id)?.type == NodeLib.REROUTE && g.linkInto(id, "in") != null && g.links.any { it.from == id }
}

/**
 * The junctions among [items] bridged before they go: what comes into each is linked straight to
 * every input it went out to (in order, so junctions in a row join up too).
 */
internal fun bridgeJunctions(g0: NodeGraph, items: Set<String>): NodeGraph {
    var g = g0
    for (id in items) {
        if (g.node(id)?.type != NodeLib.REROUTE) continue
        val src = g.linkInto(id, "in") ?: continue
        for (l in g.links.filter { it.from == id }) g = g.withLink(GLink(src.from, src.out, l.to, l.input))
    }
    return g
}

internal fun deleteItems(m: Effect, g: NodeGraph, items: Set<String>): Effect {
    var mm = m
    var ng = g
    for (id in items) {
        val gr = ng.group(id)
        if (gr != null) {
            for (n in ng.members(id)) mm = NodeGraph.dropValues(mm, n)
            ng = ng.withoutGroup(id)
        } else {
            val n = ng.node(id) ?: continue
            if (n.type == NodeLib.OUTPUT) continue
            mm = NodeGraph.dropValues(mm, id)
            ng = ng.without(id)
        }
    }
    return mm.copy(graph = ng)
}
