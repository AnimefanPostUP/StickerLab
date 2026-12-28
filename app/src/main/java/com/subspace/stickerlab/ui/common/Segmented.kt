package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One choice of several as a connected toggle bar (segments hang together, the chosen one is
 * filled), e.g. Target: Self | Self + Children | Target. Fills the width.
 */
@Composable
fun SegmentedBar(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Segments(options, { it == selected }, modifier.fillMaxWidth(), equal = true) { onSelect(it) }
}

/** Several on / off switches as one connected bar (each segment toggles), e.g. Move | Rotate | Scale. */
@Composable
fun SegmentedToggles(options: List<String>, values: List<Boolean>, modifier: Modifier = Modifier, onToggle: (Int, Boolean) -> Unit) {
    Segments(options, { values.getOrElse(it) { false } }, modifier, equal = false) { onToggle(it, !values.getOrElse(it) { false }) }
}

@Composable
private fun Segments(options: List<String>, on: (Int) -> Boolean, modifier: Modifier, equal: Boolean, onClick: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    SegmentedCells(options.size, on, modifier, equal, onClick = onClick) { i, sel ->
        Text(
            options[i], fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
            color = if (sel) c.onPrimary else c.onSurfaceVariant,
        )
    }
}

/** A connected bar of [count] cells with dividers (the chosen ones filled); [cell] draws one (index, chosen). */
@Composable
fun SegmentedCells(
    count: Int, on: (Int) -> Boolean, modifier: Modifier = Modifier.fillMaxWidth(), equal: Boolean = true,
    height: androidx.compose.ui.unit.Dp = 32.dp, onClick: (Int) -> Unit, cell: @Composable (Int, Boolean) -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val c = MaterialTheme.colorScheme
    Row(
        modifier.padding(horizontal = 4.dp, vertical = 2.dp).height(height).clip(shape)
            .background(c.surfaceVariant.copy(alpha = 0.6f)).border(1.dp, c.outlineVariant, shape),
    ) {
        for (i in 0 until count) {
            val sel = on(i)
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(c.outlineVariant))
            Box(
                (if (equal) Modifier.weight(1f) else Modifier).fillMaxHeight()
                    .background(if (sel) c.primary else c.surfaceVariant.copy(alpha = 0f))
                    .clickable { onClick(i) }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) { cell(i, sel) }
        }
    }
}

/**
 * One choice of [items] as rounded bar(s) with dividers: short labels share one row, longer ones
 * wrap into several bars below each other.
 */
@Composable
fun <T> ChoiceBar(items: List<T>, selected: (T) -> Boolean, label: (T) -> String, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    val longest = items.maxOfOrNull { label(it).length } ?: 0
    val perRow = when { longest <= 6 -> 5; longest <= 10 -> 3; else -> 2 }
    androidx.compose.foundation.layout.Column(modifier) {
        items.chunked(perRow).forEach { row ->
            val labels = row.map(label)
            Segments(labels, { selected(row[it]) }, Modifier.fillMaxWidth().height(30.dp).let { m -> if (row.size < perRow && items.size > perRow) Modifier.fillMaxWidth(row.size / perRow.toFloat()) else m }, equal = true) { onSelect(row[it]) }
        }
    }
}

/**
 * One tab of a bar that only picks what is shown (it sets nothing; a value is a [SegmentedBar]): a tiny line on its left
 * unless it is the [first], and a line in color [mark] under the picked one ([on]).
 */
fun Modifier.navTab(on: Boolean, first: Boolean, line: Color, mark: Color): Modifier = drawBehind {
    if (!first) drawLine(line, Offset(0f, size.height), Offset(0f, size.height * 0.4f), 1.dp.toPx())
    if (on) drawRect(mark, Offset(0f, size.height - 2.dp.toPx()), Size(size.width, 2.dp.toPx()))
}

/** What is shown of several views, as a row of tabs of the same width ([navTab]); [icons]: one in front of each name. */
@Composable
fun SubNavbar(names: List<String>, selected: Int, modifier: Modifier = Modifier, height: androidx.compose.ui.unit.Dp = 28.dp, icons: List<ImageVector>? = null, onSelect: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth()) {
        names.forEachIndexed { i, name ->
            val on = i == selected
            val ink = if (on) c.primary else c.onSurfaceVariant
            Row(
                Modifier.weight(1f).height(height).navTab(on, i == 0, c.outlineVariant, c.primary).clickable { onSelect(i) }.padding(horizontal = 3.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                icons?.getOrNull(i)?.let { Icon(it, null, Modifier.padding(end = 4.dp).size(14.dp), tint = ink) }
                Text(name, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = ink)
            }
        }
    }
}
