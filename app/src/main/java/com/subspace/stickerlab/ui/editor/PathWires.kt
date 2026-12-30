package com.subspace.stickerlab.ui.editor

import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.anim.FrameTrace

/**
 * What draws what once more in a frame: for each reader (an effect; or what else asked for a picture) the elements and effects
 * that are drawn again because of it, each as the place where it is drawn for the frame itself.
 */
internal class PathWires(trace: FrameTrace) {
    /** [target] is drawn [times] more for [reader]; [moments]: as it is at other times of the loop (afterimages, trails). */
    class Wire(val reader: FrameTrace.Node, val target: FrameTrace.Node, val times: Int, val moments: Boolean)

    val wires: List<Wire>
    /** The wires of each reader, in the order of the frame: they share one track. */
    val byReader: Map<FrameTrace.Node, List<Wire>> get() = grouped
    private val own: Set<FrameTrace.Node>
    private val grouped: Map<FrameTrace.Node, List<Wire>>

    init {
        val all = trace.all().map { it.first }
        val first = HashMap<Any, FrameTrace.Node>()
        for (n in all) if (chain(n).none { it.again }) key(n)?.let { first.putIfAbsent(it, n) }
        // what is only drawn because something reads it: there
        for (n in all) key(n)?.let { first.putIfAbsent(it, n) }
        own = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<FrameTrace.Node, Boolean>()).apply { addAll(first.values) }
        fun own(n: FrameTrace.Node) = key(n)?.let { first[it] } ?: chain(n).lastOrNull { it.again } ?: n
        val times = LinkedHashMap<Triple<FrameTrace.Node, FrameTrace.Node, Boolean>, Int>()
        fun add(reader: FrameTrace.Node, target: FrameTrace.Node, moments: Boolean, k: Int) {
            val a = own(reader); val b = own(target)
            if (a !== b) Triple(a, b, moments).let { times[it] = (times[it] ?: 0) + k }
        }
        for (n in all) {
            if (n.redraws > 0) n.parent?.let { add(n, it, true, n.redraws) }
            if (key(n) == null) continue
            val again = chain(n).firstOrNull { it.again } ?: continue
            val asked = again.parent ?: continue
            add(chain(asked).firstOrNull { it.fx != null } ?: asked, n, false, 1)
        }
        wires = times.map { (k, v) -> Wire(k.first, k.second, v, k.third) }
        grouped = wires.groupBy { it.reader }
    }

    /** [n], or something in it, is drawn nowhere else before: a row of its own, not only the end of a wire. */
    fun shows(n: FrameTrace.Node): Boolean = n in own || n.children.any { shows(it) }

    fun from(n: FrameTrace.Node) = wires.filter { it.reader === n }
    fun to(n: FrameTrace.Node) = wires.filter { it.target === n }

    companion object {
        /** A picture that is drawn once more because something reads it. */
        val FrameTrace.Node.again: Boolean get() = kind == FrameTrace.Kind.GRAB || kind == FrameTrace.Kind.SCENE || kind == FrameTrace.Kind.DEPTH

        /** [n] and all it is in, from the inside out. */
        fun chain(n: FrameTrace.Node): Sequence<FrameTrace.Node> = generateSequence(n) { it.parent }

        private fun key(n: FrameTrace.Node): Any? = when (n.kind) {
            FrameTrace.Kind.ELEMENT, FrameTrace.Kind.GRAB -> n.elementId
            FrameTrace.Kind.EFFECT -> n.elementId to n.fx?.id
            else -> null
        }

        /** Tracks for spans of rows (from, to): ones that overlap get a different one, at most [most]. */
        fun lanes(spans: List<IntRange>, most: Int): List<Int> {
            val taken = ArrayList<MutableList<IntRange>>()
            return spans.map { s ->
                var l = taken.indexOfFirst { t -> t.none { it.first <= s.last && s.first <= it.last } }
                if (l < 0) l = if (taken.size < most) { taken += mutableListOf<IntRange>(); taken.lastIndex } else taken.indices.minBy { i -> taken[i].size }
                taken[l] += s
                l
            }
        }

        fun ink(i: Int): Color = Color.hsv((28f + i * 137.5f) % 360f, 0.6f, 0.95f)
    }
}

/** A reader's wire as it is drawn: its row, its track, its color, and per target the row, if it is dashed, and if it is lit. */
internal class DrawnWire(val from: Int, val lane: Int, val ink: Color, val ends: List<End>) {
    class End(val row: Int, val dashed: Boolean, val lit: Boolean)
}

internal const val PATH_LANE = 7
internal const val PATH_INDENT = 11

/**
 * Over the rows of the Path: thin lines from each row to what is in it, and [wires] in the tracks left of them, from the effect (a
 * dot) to all that it draws again (arrows). [at] = the middle of each row in px, [depth] = how far each is indented, [parent] = the
 * row each is in; [dim]: one is picked, the wires that are not its own step back.
 */
internal fun Modifier.pathWires(wires: List<DrawnWire>, lanes: Int, depth: List<Int>, parent: List<Int>, at: SnapshotStateMap<Int, Float>, line: Color, dim: Boolean): Modifier = drawWithContent {
    drawContent()
    val gutter = (lanes * PATH_LANE).dp.toPx()
    fun x(r: Int) = gutter + (depth[r] * PATH_INDENT).dp.toPx()
    for (r in parent.indices) {
        val p = parent[r]; if (p < 0) continue
        val y0 = at[p] ?: continue; val y1 = at[r] ?: continue
        val tx = x(p) + 6.dp.toPx()
        drawLine(line, Offset(tx, y0 + 8.dp.toPx()), Offset(tx, y1), 1.dp.toPx())
        drawLine(line, Offset(tx, y1), Offset(x(r) - 1.dp.toPx(), y1), 1.dp.toPx())
    }
    // the lit ones last: over the others
    for (lit in listOf(false, true)) for (w in wires) {
        val y0 = at[w.from] ?: continue
        val track = gutter - ((w.lane + 0.5f) * PATH_LANE).dp.toPx()
        for (e in w.ends) if (e.lit == lit) {
            val y1 = at[e.row] ?: continue
            wire(track, x(w.from), y0, x(e.row), y1, w.ink.copy(alpha = if (dim && !lit) 0.25f else 1f), (if (lit) 2.4f else 1.6f).dp.toPx(), e.dashed)
        }
    }
}

private fun DrawScope.wire(track: Float, x0: Float, y0: Float, x1: Float, y1: Float, ink: Color, width: Float, dashed: Boolean) {
    val tip = x1 - 1.dp.toPx()
    val p = Path().apply { moveTo(x0 - 2.dp.toPx(), y0); lineTo(track, y0); lineTo(track, y1); lineTo(tip - 3.dp.toPx(), y1) }
    val round = PathEffect.cornerPathEffect(4.dp.toPx())
    val effect = if (dashed) PathEffect.chainPathEffect(PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())), round) else round
    drawPath(p, ink, style = Stroke(width, join = StrokeJoin.Round, pathEffect = effect))
    drawCircle(ink, 2.6f.dp.toPx(), Offset(x0 - 2.dp.toPx(), y0))
    val h = 3.dp.toPx()
    drawPath(Path().apply { moveTo(tip, y1); lineTo(tip - 5.dp.toPx(), y1 - h); lineTo(tip - 5.dp.toPx(), y1 + h); close() }, ink)
}
