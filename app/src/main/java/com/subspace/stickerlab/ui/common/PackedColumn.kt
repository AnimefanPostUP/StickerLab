package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Layout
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
 * A column that, with the Pack sliders setting on, lays out each two consecutive [packable] items
 * (sliders) side by side in one row; everything else keeps its own full-width row.
 */
@Composable
fun PackedColumn(modifier: Modifier = Modifier, spacing: Dp = 2.dp, content: @Composable ColumnScope.() -> Unit) {
    val pack = LocalPackSliders.current || LocalSqueezed.current || LocalBubbles.current
    Layout(content = { PackScope.content() }, modifier = modifier) { ms, c ->
        val gap = spacing.roundToPx()
        val side = 4.dp.roundToPx()
        val canPack = pack && c.hasBoundedWidth
        val loose = Constraints(maxWidth = c.maxWidth, maxHeight = Constraints.Infinity)
        val rows = ArrayList<List<androidx.compose.ui.layout.Placeable>>()
        var packedAny = false
        // how wide a bubble's place is (it stands in the middle of it)
        val cells = java.util.IdentityHashMap<androidx.compose.ui.layout.Placeable, Int>()
        var i = 0
        while (i < ms.size) {
            val a = ms[i]
            // bubbles: as many beside each other as fit, spread over the width
            if (a.parentData is BubbleData && c.hasBoundedWidth) {
                val run = ms.subList(i, ms.size).takeWhile { it.parentData is BubbleData }
                val units = run.map { (it.parentData as BubbleData).units }
                val split = bubbleSplit(units, c.maxWidth / BUBBLE_ROOM.toPx())
                val unit = c.maxWidth / split.maxOf { r -> r.sumOf { units[it].toDouble() } }
                split.forEach { r -> rows.add(r.map { n -> run[n].measure(Constraints(maxWidth = (unit * units[n]).toInt(), maxHeight = Constraints.Infinity)).also { cells[it] = (unit * units[n]).toInt() } }) }
                i += run.size
                continue
            }
            val b = ms.getOrNull(i + 1)
            if (canPack && b != null && a.parentData === PackData && b.parentData === PackData) {
                val w = ((c.maxWidth - side) / 2).coerceAtLeast(0)
                val cc = Constraints(minWidth = w, maxWidth = w, maxHeight = Constraints.Infinity)
                rows.add(listOf(a.measure(cc), b.measure(cc)))
                packedAny = true
                i += 2
            } else {
                rows.add(listOf(a.measure(loose)))
                i++
            }
        }
        val width = (if (packedAny || cells.isNotEmpty()) c.maxWidth else rows.maxOfOrNull { r -> r.maxOf { it.width } } ?: 0).coerceIn(c.minWidth, c.maxWidth)
        val heights = rows.map { r -> r.maxOf { it.height } }
        val height = (heights.sum() + gap * (rows.size - 1).coerceAtLeast(0)).coerceIn(c.minHeight, c.maxHeight)
        layout(width, height) {
            var y = 0
            rows.forEachIndexed { n, r ->
                if (r[0] in cells) {
                    var x = 0
                    r.forEach { p -> val w = cells.getValue(p); p.placeRelative(x + (w - p.width) / 2, y); x += w }
                } else if (r.size == 2) {
                    r[0].placeRelative(0, y)
                    r[1].placeRelative(r[0].width + side, y)
                } else r[0].placeRelative(0, y)
                y += heights[n] + gap
            }
        }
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
