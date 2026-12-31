package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

/** Which of the groups ([want]: how wide each has to be, null = the whole width) stand in which row [room] wide, in their order. */
internal fun groupRows(want: List<Int?>, room: Int, gap: Int): List<List<Int>> {
    val rows = ArrayList<ArrayList<Int>>(); var used = room
    want.forEachIndexed { i, w ->
        if (w != null && rows.isNotEmpty() && used + gap + w <= room) { rows.last().add(i); used += gap + w }
        else { rows.add(arrayListOf(i)); used = w ?: room }
    }
    return rows
}

/** The least width of a bubble with its room. */
private val BUBBLE_ROOM = 58.dp

/**
 * The [parts] of a bundle as groups of bubbles: each on its own ground with its title upright at the left and its button
 * ([SettingPart.end]) at the right, as many beside each other as fit ([SettingPart.units]) and all in a row equally high.
 */
@Composable
internal fun BubbleGroups(parts: List<SettingPart>) {
    // alone in its box: the button above it is its title
    if (parts.size == 1 && parts[0].let { it.bare || it.end == null }) {
        CompositionLocalProvider(LocalBubbles provides !parts[0].bars) { PackedColumn(Modifier.fillMaxWidth(), content = parts[0].content) }
        return
    }
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Layout(
        content = {
            parts.forEach { p ->
                val tint = p.tint ?: c.primary
                Box(if (p.bare) Modifier else Modifier.clip(shape).background(tint.copy(alpha = 0.09f)).border(1.dp, tint.copy(alpha = 0.35f), shape))
                Box(if (p.bare) Modifier else Modifier.background(tint.copy(alpha = 0.2f), RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)), contentAlignment = Alignment.Center) {
                    if (!p.bare) Text(p.short ?: p.title, Modifier.upright(), fontSize = 11.sp, lineHeight = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, color = lerp(tint, c.onSurface, 0.35f))
                }
                CompositionLocalProvider(LocalBubbles provides !p.bars) { PackedColumn(if (p.bare) Modifier else Modifier.padding(horizontal = 4.dp, vertical = 3.dp), content = p.content) }
                Box(Modifier.background(if (p.end == null) Color.Transparent else tint.copy(alpha = 0.16f), RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp)), propagateMinConstraints = true) { p.end?.invoke() }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { ms, cs ->
        val gap = 4.dp.roundToPx()
        val sides = parts.map { if (it.bare) 0 else 20.dp.roundToPx() }
        val ends = parts.map { if (it.end != null) 40.dp.roundToPx() else 0 }
        val rows = groupRows(parts.mapIndexed { i, p -> if (p.units <= 0f || p.bare) null else sides[i] + ends[i] + (BUBBLE_ROOM.toPx() * p.units + 8.dp.toPx()).toInt() }, cs.maxWidth, gap)
        class Put(val p: androidx.compose.ui.layout.Placeable, val x: Int, val y: Int, val z: Float)
        val put = ArrayList<Put>()
        var y = 0
        for (row in rows) {
            val all = row.sumOf { parts[it].units.toDouble().coerceAtLeast(1.0) }
            val room = (cs.maxWidth - row.sumOf { sides[it] + ends[it] } - gap * (row.size - 1)).coerceAtLeast(0)
            val inner = row.map { (room * parts[it].units.toDouble().coerceAtLeast(1.0) / all).toInt() }
            val bodies = row.mapIndexed { n, i -> ms[i * 4 + 2].measure(Constraints.fixedWidth(inner[n])) }
            val h = maxOf(bodies.maxOf { it.height }, if (parts[row[0]].bare) 0 else 40.dp.roundToPx())
            var x = 0
            row.forEachIndexed { n, i ->
                put += Put(ms[i * 4].measure(Constraints.fixed(sides[i] + inner[n] + ends[i], h)), x, y, 0f)
                put += Put(ms[i * 4 + 1].measure(Constraints.fixed(sides[i], h)), x, y, 0f)
                put += Put(ms[i * 4 + 3].measure(Constraints.fixed(ends[i], h)), x + sides[i] + inner[n], y, 0f)
                // (above the ground and its button: a bubble that is held goes over them)
                put += Put(bodies[n], x + sides[i], y + (h - bodies[n].height) / 2, 1f)
                x += sides[i] + inner[n] + ends[i] + gap
            }
            y += h + gap
        }
        layout(cs.maxWidth, (y - gap).coerceAtLeast(0)) { put.forEach { it.p.placeRelative(it.x, it.y, it.z) } }
    }
}

/** Turned to be read from the bottom up; the height there is room for is its width. */
private fun Modifier.upright() = layout { m, c ->
    val p = m.measure(Constraints(maxWidth = (c.maxHeight - 8.dp.roundToPx()).coerceAtLeast(0)))
    layout(p.height, p.width) { p.placeWithLayer((p.height - p.width) / 2, (p.width - p.height) / 2) { rotationZ = -90f } }
}

/** The button of a whole group, over its height at the right end: [content] in its color; lit while [on]. */
@Composable
internal fun GroupEnd(label: String, on: Boolean, onClick: () -> Unit, content: @Composable (Color) -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.background(if (on) c.primary else Color.Transparent, RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp))
            .combinedClickable(onClickLabel = label, onClick = onClick).semantics { selected = on; contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { content(if (on) c.onPrimary else c.onSurface) }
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
