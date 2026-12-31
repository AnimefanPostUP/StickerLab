package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.Measured
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.layout.VerticalAlignmentLine
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The "Pack sliders" app setting: [PackedColumn]s put two [packable] items side by side. */
val LocalPackSliders = compositionLocalOf { false }

/** Settings squeezed together (an effect's compact popup): low sliders and switches, two of them side by side. */
val LocalSqueezed = compositionLocalOf { false }

private object PackData

private object PackModifier : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = PackData
}

/** The width of the cells what is only tapped has in the grid ([side]). */
internal val SIDE_ROOM = 42.dp

/** What stands in the right part of the grid: about [high] dp high there. */
internal class SideData(val high: Int)

/** What is wider than a box and only slid sideways: at least [least] dp wide, about [high] dp high ([slim]). */
internal class SlimData(val least: Int, val high: Int)

private class DataModifier(val data: Any) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = data
}

/**
 * Marks what is only tapped (a switch, a choice): in a [PackedColumn] it stands to the right of the boxes beside it, below each other,
 * so that a finger going up or down there scrolls and never moves a value. [high]: about how high it is.
 */
internal fun Modifier.side(high: Int): Modifier = this.then(DataModifier(SideData(high)))

/** Marks a timeline or another low row that needs only [least] of the width: it takes the room beside the boxes where there is enough. */
internal fun Modifier.slim(least: Int, high: Int): Modifier = this.then(DataModifier(SlimData(least, high)))

/** Marks an item (a slider) that a [PackedColumn] may put beside the next [packable] one. */
fun Modifier.packable(): Modifier = this.then(PackModifier)

/** Plain [ColumnScope] for [PackedColumn]'s content (weights and alignments are not used there). */
private object PackScope : ColumnScope {
    override fun Modifier.weight(weight: Float, fill: Boolean): Modifier = this
    override fun Modifier.align(alignment: Alignment.Horizontal): Modifier = this
    override fun Modifier.alignBy(alignmentLine: VerticalAlignmentLine): Modifier = this
    override fun Modifier.alignBy(alignmentLineBlock: (Measured) -> Int): Modifier = this
}

/**
 * A column that lays out boxes ([bubble]) and what goes with them ([side], [slim]) on a grid that wastes little room ([gridPlan]) and, with the
 * Pack sliders setting on, each two consecutive [packable] items (sliders) side by side in one row; everything else keeps its own full-width row.
 */
@Composable
fun PackedColumn(modifier: Modifier = Modifier, spacing: Dp = 2.dp, content: @Composable ColumnScope.() -> Unit) {
    val pack = LocalPackSliders.current || LocalSqueezed.current || LocalBubbles.current
    Layout(content = { PackScope.content() }, modifier = modifier, measurePolicy = remember(pack, spacing) { PackPolicy(pack, spacing) })
}

/** Said of a [PackedColumn] that is nowhere slid up and down, or that needs the whole width ([PackPolicy]). */
internal const val ALL = 100_000

/** About the height of a row of boxes with their names, in dp. */
private const val ROW_HIGH = 70

/** How a stretch of boxes [units] wide, tiles [sides] high and low rows [slims] (least width, height) stands in a width, all in dp. */
internal class GridPlan(
    /** Which boxes stand in which row. */
    val rows: List<List<Int>>,
    /** The width of the boxes' part. */
    val boxes: Float,
    /** Which tiles stand in which column beside them, and how wide such a column is. */
    val lanes: List<List<Int>>, val lane: Float,
    /** The width of the low rows beside them; 0 = they stand below. */
    val beside: Float,
    val high: Float,
)

/** The plan that needs the least height; boxes go to the left, what is only tapped or slid sideways to the right of them. */
internal fun gridPlan(units: List<Float>, sides: List<Int>, slims: List<SlimData>, width: Float, room: Float = 42f, side: Float = 42f, gap: Float = 3f): GridPlan {
    val low = slims.maxOfOrNull { it.least }?.toFloat() ?: 0f; val slimHigh = slims.sumOf { it.high } + gap * (slims.size - 1).coerceAtLeast(0)
    var best: GridPlan? = null
    fun offer(p: GridPlan) { if (best.let { it == null || p.high < it.high - 1f }) best = p }
    // each tile in the column that is the lowest by then
    fun spread(n: Int): List<List<Int>> {
        val cols = List(n) { ArrayList<Int>() }; val h = FloatArray(n)
        sides.forEachIndexed { i, s -> val k = h.indices.minBy { h[it] }; cols[k].add(i); h[k] += s + gap }
        return cols
    }
    val most = if (sides.isEmpty()) 0 else (width / side).toInt().coerceIn(1, sides.size)
    for (n in (if (sides.isEmpty()) 0 else 1)..most) {
        val lanes = if (n == 0) emptyList() else spread(n)
        val tall = lanes.maxOfOrNull { l -> l.sumOf { sides[it] } + gap * (l.size - 1) } ?: 0f
        fun boxed(w: Float, beside: Float) {
            if (units.isNotEmpty() && w < room * units.max() - 0.01f) return
            val rows = if (units.isEmpty()) emptyList() else bubbleSplit(units, w / room)
            val h = maxOf(rows.size * ROW_HIGH.toFloat(), tall)
            // (without boxes the tiles take the width)
            val lane = if (units.isEmpty() && n > 0 && beside == 0f) minOf(width / n, 110f) else side
            offer(GridPlan(rows, w, lanes, lane, beside, if (beside > 0f) maxOf(h, slimHigh) else h + if (slims.isEmpty()) 0f else slimHigh + gap))
        }
        val rest = width - n * side
        if (units.isEmpty() && n == 0) { boxed(width, 0f); continue }
        boxed(rest.coerceAtLeast(0f), 0f)
        if (slims.isNotEmpty()) {
            if (units.isEmpty()) { if (rest >= low) boxed(0f, rest) }
            else {
                // as few boxes beside each other as there may be, up to all in one row
                val all = units.sum(); var k = units.max()
                while (true) { val w = room * 1.1f * k; if (rest - w < low) break; boxed(w, rest - w); if (k >= all) break; k += 0.25f }
            }
        }
    }
    return best ?: GridPlan(units.indices.map { listOf(it) }, (width - side * minOf(1, most)).coerceAtLeast(1f), if (sides.isEmpty()) emptyList() else spread(1), side, 0f, units.size * ROW_HIGH.toFloat() + sides.sum() + slimHigh)
}

/**
 * Lays out a [PackedColumn]. A group asks it before measuring (what it holds is not asked: some of it cannot say):
 * the height it is likely to need in a width ([minIntrinsicHeight]), the least width ([maxIntrinsicWidth], [ALL] = all there is) and, for a width
 * given as the height, how much of its right side is nowhere slid up and down ([minIntrinsicWidth], [ALL] = everything).
 */
private class PackPolicy(val pack: Boolean, val spacing: Dp) : MeasurePolicy {
    private fun boxed(m: IntrinsicMeasurable) = m.parentData is BubbleData || m.parentData is SideData || m.parentData is SlimData

    /** The stretches of what goes on the grid, and single other rows between them. */
    private fun <T : IntrinsicMeasurable> stretches(ms: List<T>): List<List<T>> {
        val out = ArrayList<List<T>>(); var i = 0
        while (i < ms.size) { val run = if (boxed(ms[i])) ms.subList(i, ms.size).takeWhile { boxed(it) } else listOf(ms[i]); out.add(run); i += run.size }
        return out
    }

    private fun plan(run: List<IntrinsicMeasurable>, width: Float) = gridPlan(
        run.mapNotNull { (it.parentData as? BubbleData)?.units }, run.mapNotNull { (it.parentData as? SideData)?.high }, run.mapNotNull { it.parentData as? SlimData }, width, BUBBLE_ROOM.value, SIDE_ROOM.value,
    )

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        stretches(measurables).sumOf { r -> if (boxed(r[0])) plan(r, width / density).high.toDouble() + spacing.value else 38.0 }.dp.roundToPx()

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int {
        if (measurables.any { !boxed(it) }) return ALL
        return stretches(measurables).maxOfOrNull { r ->
            val box = r.maxOf { (it.parentData as? BubbleData)?.units ?: 0f } * BUBBLE_ROOM.value; val slim = r.maxOf { (it.parentData as? SlimData)?.least ?: 0 }
            maxOf(box + if (r.any { it.parentData is SideData }) SIDE_ROOM.value else 0f, slim.toFloat())
        }?.dp?.roundToPx() ?: 0
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        stretches(measurables).filter { r -> r.any { it.parentData is BubbleData } }.minOfOrNull { r -> plan(r, height / density).let { it.lanes.size * it.lane + it.beside } }?.dp?.roundToPx() ?: ALL

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val c = constraints
        val gap = spacing.roundToPx(); val between = 3.dp.roundToPx()
        class Put(val p: Placeable, val x: Int, val y: Int)
        val put = ArrayList<Put>(); var y = 0; var wide = 0
        fun next(high: Int) { y += high + gap }
        val loose = Constraints(maxWidth = c.maxWidth, maxHeight = Constraints.Infinity)
        fun fixed(w: Int) = Constraints(minWidth = w.coerceAtLeast(0), maxWidth = w.coerceAtLeast(0))
        val half = ((c.maxWidth - 4.dp.roundToPx()) / 2).coerceAtLeast(0)
        val runs = if (c.hasBoundedWidth) stretches(measurables) else measurables.map { listOf(it) }
        var i = 0
        while (i < runs.size) {
            val run = runs[i++]
            if (!c.hasBoundedWidth || !boxed(run[0])) {
                val b = runs.getOrNull(i)?.get(0)
                // two sliders beside each other
                if (pack && c.hasBoundedWidth && run[0].parentData === PackData && b?.parentData === PackData) {
                    i++; val p = run[0].measure(fixed(half)); val q = b.measure(fixed(half))
                    put += Put(p, 0, y); put += Put(q, c.maxWidth - half, y); wide = c.maxWidth; next(maxOf(p.height, q.height))
                } else { val p = run[0].measure(loose); put += Put(p, 0, y); wide = maxOf(wide, p.width); next(p.height) }
                continue
            }
            wide = c.maxWidth
            val plan = plan(run, c.maxWidth / density)
            val boxes = run.filter { it.parentData is BubbleData }; val sides = run.filter { it.parentData is SideData }; val slims = run.filter { it.parentData is SlimData }
            var h = 0
            // every row of boxes over the whole width
            val room = if (boxes.isEmpty()) 0f else plan.boxes * density
            for (row in plan.rows) {
                val units = row.map { (boxes[it].parentData as BubbleData).units }; val unit = room / units.sum(); var x = 0f
                val ps = row.mapIndexed { n, b -> val w = unit * units[n]; val p = boxes[b].measure(Constraints(maxWidth = w.toInt())); put += Put(p, (x + (w - p.width) / 2).toInt(), y + h); x += w; p }
                h += ps.maxOf { it.height } + gap
            }
            h = (h - gap).coerceAtLeast(0); var high = h
            val lane = plan.lane * density
            // (alone: spread over the width)
            val alone = boxes.isEmpty() && plan.beside == 0f; val cell = if (alone && plan.lanes.isNotEmpty()) c.maxWidth / plan.lanes.size.toFloat() else lane
            plan.lanes.forEachIndexed { n, l ->
                var ly = y
                for (s in l) { val p = sides[s].measure(fixed((lane - between).toInt())); put += Put(p, (room + n * cell + (cell - p.width) / 2).toInt(), ly); ly += p.height + between }
                high = maxOf(high, ly - between - y)
            }
            if (slims.isNotEmpty()) {
                val beside = plan.beside > 0f; val w = if (beside) (plan.beside * density).toInt() else c.maxWidth
                val x = c.maxWidth - w; var sy = if (beside || high == 0) y else y + high + between
                for (s in slims) { val p = s.measure(fixed(w)); put += Put(p, x, sy); sy += p.height + between }
                high = maxOf(high, sy - between - y)
            }
            next(high)
        }
        val width = wide.coerceIn(c.minWidth, c.maxWidth)
        return layout(width, (y - gap).coerceIn(c.minHeight, c.maxHeight)) { put.forEach { it.p.placeRelative(it.x, it.y) } }
    }
}

/** Which of the bubbles [units] stand in which row of [most] units: as few rows as there can be, about equally full. */
internal fun bubbleSplit(units: List<Float>, most: Float): List<List<Int>> {
    fun fill(cap: Float): List<List<Int>> {
        val rows = ArrayList<ArrayList<Int>>(); var sum = 0f
        units.forEachIndexed { i, u -> if (rows.isEmpty() || sum + u > cap + 0.01f) { rows.add(arrayListOf(i)); sum = u } else { rows.last().add(i); sum += u } }
        return rows
    }
    val best = fill(most)
    if (best.size <= 1) return best
    var cap = units.sum() / best.size
    while (cap < most) { fill(cap).let { if (it.size == best.size) return it }; cap += 0.2f }
    return best
}
