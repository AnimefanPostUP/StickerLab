package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** So much of the right side of the settings is never slid up and down: a finger there scrolls. */
private val CALM = 44.dp

/** Which groups stand in a row and how wide the inside of each is ([BubbleGroups]). */
internal class GroupRow(val from: Int, val wide: List<Int>)

/**
 * Puts groups in rows of [room], in their order, so that they need the least height. [least]: the least width each needs ([ALL] = a row of its own),
 * [high]: how high it is in a width, [around]: what stands around it, [last]: how much more that is at the end of a row (for a width inside).
 */
internal fun groupRows(least: List<Int>, around: List<Int>, room: Int, gap: Int, step: Int, high: (Int, Int) -> Int, last: (Int, Int) -> Int): List<GroupRow> {
    val n = least.size
    val cost = IntArray(n + 1) { if (it == n) 0 else Int.MAX_VALUE }; val pick = arrayOfNulls<GroupRow>(n)
    for (a in n - 1 downTo 0) {
        for (b in a until minOf(n, a + 6)) {
            val row = (a..b).toList()
            if (b > a && row.any { least[it] >= ALL }) break
            val free = room - row.sumOf { around[it] } - gap * (b - a)
            val strip = last(b, if (b == a) free else least[b])
            val inside = free - strip
            val wide = row.map { if (b == a) inside else least[it] }.toIntArray()
            if (b > a) {
                if (wide.sum() > inside) break
                // the highest gets wider for as long as that makes it lower
                while (true) {
                    val h = row.map { high(it, wide[it - a]) }; val k = h.indices.maxBy { h[it] }; var w = wide[k]; val most = wide[k] + inside - wide.sum()
                    while (w < most && high(a + k, w) >= h[k]) w = minOf(w + step, most)
                    if (high(a + k, w) >= h[k]) break
                    wide[k] = w
                }
                val spare = inside - wide.sum(); val all = wide.sum(); for (k in wide.indices) wide[k] += (spare.toLong() * wide[k] / all).toInt()
            }
            val h = row.maxOf { high(it, wide[it - a]) } + cost[b + 1] + if (b + 1 < n) gap else 0
            if (h < cost[a]) { cost[a] = h; pick[a] = GroupRow(a, wide.toList()) }
        }
    }
    val rows = ArrayList<GroupRow>(); var i = 0
    while (i < n) { val r = pick[i]!!; rows.add(r); i += r.wide.size }
    return rows
}

/**
 * The [parts] of a bundle as groups of bubbles: each on its own ground with its button ([SettingPart.end]) and its title upright
 * at the right (large where that is all there is in the calm right side, [CALM]), beside each other where that saves height ([groupRows]) and all in a row equally high.
 */
@Composable
internal fun BubbleGroups(parts: List<SettingPart>) {
    // alone in its box: the button above it is its title
    if (parts.size == 1 && parts[0].let { it.bare || it.bars }) {
        CompositionLocalProvider(LocalBubbles provides !parts[0].bars) { PackedColumn(Modifier.fillMaxWidth(), content = parts[0].content) }
        return
    }
    val c = MaterialTheme.colorScheme
    Layout(
        content = {
            parts.forEach { p ->
                val tint = p.tint ?: BoxKind.AMOUNT.color
                Box(if (p.bare) Modifier else Modifier.frame(tint))
                Box(contentAlignment = Alignment.Center) {
                    if (!p.bare && parts.size > 1) androidx.compose.foundation.layout.BoxWithConstraints(contentAlignment = Alignment.Center) {
                        if (maxWidth > 14.dp) Text(p.short ?: p.title, Modifier.upright(), fontSize = 9.5.sp, lineHeight = 11.sp, letterSpacing = 0.6.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, color = lerp(tint, c.onSurface, 0.35f))
                        else if (maxWidth > 0.dp) Text(p.short ?: p.title, Modifier.upright(), fontSize = 5.5.sp, lineHeight = 6.5.sp, letterSpacing = 0.2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, color = lerp(tint, c.onSurface, 0.35f))
                    }
                }
                CompositionLocalProvider(LocalBubbles provides !p.bars) { PackedColumn(if (p.bare) Modifier else Modifier.padding(2.dp), content = p.content) }
                Box(Modifier, propagateMinConstraints = true) { p.end?.invoke() }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { ms, cs ->
        val gap = 3.dp.roundToPx()
        val alone = parts.size == 1
        val slim = 8.dp.roundToPx()
        val ends = parts.map { if (it.end != null) 40.dp.roundToPx() else 0 }
        val body = { i: Int -> ms[i * 4 + 2] }
        val around = parts.mapIndexed { i, p -> if (p.bare) 0 else ends[i] + if (alone) 0 else slim }
        // (more room at the title of what ends a row, where a box would be there otherwise)
        fun strip(i: Int, wide: Int): Int = if (parts[i].bare) 0 else (CALM.roundToPx() - around[i] - body(i).minIntrinsicWidth(wide)).coerceAtLeast(0)
        val rows = groupRows(
            parts.mapIndexed { i, p -> if (p.bare || p.bars) ALL else body(i).maxIntrinsicWidth(Constraints.Infinity) }, around, cs.maxWidth, gap, 8.dp.roundToPx(),
            { i, w -> maxOf(body(i).minIntrinsicHeight(w), 40.dp.roundToPx()) }, ::strip,
        )
        class Put(val p: androidx.compose.ui.layout.Placeable, val x: Int, val y: Int, val z: Float)
        val put = ArrayList<Put>()
        var y = 0
        for (row in rows) {
            val at = row.from; val to = at + row.wide.size - 1; val inner = row.wide.toMutableList()
            // what is left over: at the title of the last one
            val spare = cs.maxWidth - (at..to).sumOf { around[it] } - gap * (to - at) - inner.sum()
            val need = strip(to, inner.last())
            if (spare > need) inner[inner.lastIndex] += spare - need
            val bodies = inner.mapIndexed { n, w -> body(at + n).measure(Constraints.fixedWidth(w)) }
            val h = maxOf(bodies.maxOf { it.height }, if (parts[at].bare) 0 else 40.dp.roundToPx())
            var x = 0
            inner.indices.forEach { n ->
                val i = at + n
                val side = around[i] - ends[i] + if (i == to) minOf(spare, need).coerceAtLeast(0) else 0
                put += Put(ms[i * 4].measure(Constraints.fixed(inner[n] + ends[i] + side, h)), x, y, 0f)
                put += Put(ms[i * 4 + 3].measure(Constraints.fixed(ends[i], h)), x + inner[n], y, 0f)
                put += Put(ms[i * 4 + 1].measure(Constraints.fixed(side, h)), x + inner[n] + ends[i], y, 0f)
                // (above the ground and its button: a bubble that is held goes over them)
                put += Put(bodies[n], x, y + (h - bodies[n].height) / 2, 1f)
                x += inner[n] + ends[i] + side + gap
            }
            y += h + gap
        }
        layout(cs.maxWidth, (y - gap).coerceAtLeast(0)) { put.forEach { it.p.placeRelative(it.x, it.y, it.z) } }
    }
}

/** Turned to be read from the top down; the height there is room for is its width. */
private fun Modifier.upright() = layout { m, c ->
    val p = m.measure(Constraints(maxWidth = (c.maxHeight - 8.dp.roundToPx()).coerceAtLeast(0)))
    layout(p.height, p.width) { p.placeWithLayer((p.height - p.width) / 2, (p.width - p.height) / 2) { rotationZ = 90f } }
}

/** The button of a whole group, over its height at the right end: [content] in its color; lit while [on]. */
@Composable
internal fun GroupEnd(label: String, on: Boolean, onClick: () -> Unit, content: @Composable (Color) -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.background(if (on) c.primary else Color.Transparent)
            .combinedClickable(onClickLabel = label, onClick = onClick).semantics { selected = on; contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { content(if (on) c.onPrimary else c.onSurface) }
}

/** A [PictureToggle] for the right lane ([side]): its picture over its name. */
@Composable
internal fun SideToggle(label: String, on: Boolean, icon: ImageVector, onChange: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(10.dp); val kind = remember(label) { kindOf(label) }.color
    androidx.compose.foundation.layout.Column(
        Modifier.side(if (label.length > 18) 54 else 44).heightIn(min = 40.dp).clip(shape).background(if (on) kind else boxGround(kind))
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange).padding(horizontal = 1.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = if (on) BoxKind.INK else c.onSurfaceVariant)
        Text(label, fontSize = wordSize(label), lineHeight = 10.sp, letterSpacing = 0.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium, color = if (on) BoxKind.INK else c.onSurface)
    }
}

/** A switch as a button with a picture ([draw], else [icon]): filled while it is on. */
@Composable
internal fun PictureToggle(label: String, on: Boolean, icon: ImageVector?, modifier: Modifier = Modifier, draw: (@Composable (Color) -> Unit)? = null, onChange: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(10.dp)
    val ink = if (on) c.onPrimary else c.onSurfaceVariant
    Row(
        modifier.height(34.dp).clip(shape).background(if (on) c.primary else c.surfaceContainerHighest).border(1.dp, if (on) c.primary else c.outlineVariant, shape)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (draw != null) draw(ink) else if (icon != null) Icon(icon, null, Modifier.size(17.dp), tint = ink)
        Text(label, Modifier.weight(1f).padding(start = 6.dp), fontSize = 11.5.sp, lineHeight = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start, fontWeight = FontWeight.Medium, color = if (on) c.onPrimary else c.onSurface)
    }
}

/** A group's frame: a line in [tint] that glows a little way inward; nothing behind what is in it. */
private fun Modifier.frame(tint: Color): Modifier = drawBehind {
    val line = 1.dp.toPx(); val round = 12.dp.toPx(); val n = 9
    fun ring(k: Int, a: Float) { val by = line * (k + 0.5f); drawRoundRect(tint.copy(alpha = a), Offset(by, by), Size(size.width - 2 * by, size.height - 2 * by), CornerRadius((round - by).coerceAtLeast(1f)), style = Stroke(line)) }
    ring(0, 0.55f)
    for (k in 1..n) { val q = 1f - k / (n + 1f); ring(k, 0.16f * q * q) }
}
