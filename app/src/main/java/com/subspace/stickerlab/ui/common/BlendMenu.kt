package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * An effect bar's title with its blend mode: the [title] on top, the [label] of the active blend mode in a
 * strip beneath it that runs into a square at the end. Only that square is the button ([onClick]: next
 * mode, [onLongClick]: all of them); the strip is just to read. [menu] is shown anchored at the square.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun BlendTitleTab(
    label: String, color: Color, onClick: () -> Unit, onLongClick: () -> Unit,
    modifier: Modifier = Modifier, squareModifier: Modifier = Modifier, clickLabel: String? = null, longClickLabel: String? = null,
    menu: @Composable () -> Unit, title: @Composable () -> Unit,
) {
    val tint = color.copy(alpha = 0.12f)
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) { title() }
            Box(
                Modifier.fillMaxWidth().height(14.dp)
                    .clip(RoundedCornerShape(topStart = 5.dp, bottomStart = 5.dp)).background(tint).padding(start = 5.dp, end = 5.dp, bottom = 2.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(label, fontSize = 9.sp, color = color, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        Box {
            Box(
                squareModifier.size(26.dp).clip(RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp, topStart = 6.dp))
                    .combinedClickable(onClickLabel = clickLabel, onLongClickLabel = longClickLabel, onClick = onClick, onLongClick = onLongClick)
                    .background(tint),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.ArrowDropDown, "Blend mode", Modifier.size(20.dp), tint = color)
            }
            menu()
        }
    }
}

/** The kinds of blend modes, each with its color: default, layer placement, math, light, color parts, other. */
val BLEND_GROUPS: List<Pair<String, Color>> = listOf(
    "Default" to Color(0xFF8E8E93),
    "Layer" to Color(0xFF3F9BD6),
    "Math" to Color(0xFF4FB477),
    "Light" to Color(0xFFE0A23A),
    "Color" to Color(0xFFE0508A),
    "Other" to Color(0xFFB05FC8),
)

/** The kind ([BLEND_GROUPS] index) of the blend mode called [label]. */
fun blendGroup(label: String): Int = when (label.lowercase()) {
    "normal", "mix", "replace" -> 0
    "over", "behind", "mask" -> 1
    "add", "subtract", "multiply", "divide", "difference", "exclusion", "linear dodge", "linear burn" -> 2
    "darken", "lighten", "screen", "color dodge", "color burn", "overlay", "soft light", "hard light",
    "linear light", "vivid light", "pin light" -> 3
    "hue", "saturation", "color", "value", "luminosity" -> 4
    else -> 5
}

/**
 * The blend modes [labels] to pick from, packed as compact buttons (no headings) that flow over the
 * menu's width in the order of [BLEND_GROUPS]; each button's gradient carries its kind's color, like the
 * nodes of the add menu. [current]: the index chosen (-1: none, or [first] when that is given).
 * [first]: an extra choice before the modes (e.g. "Default"), picked as -1.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun BlendMenu(open: Boolean, onDismiss: () -> Unit, labels: List<String>, current: Int, title: String? = null, first: String? = null, onPick: (Int) -> Unit) {
    DropdownMenu(open, onDismiss, modifier = Modifier.width(300.dp)) {
        Column(Modifier.padding(horizontal = 8.dp)) {
            title?.let { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)) }
            val base = MaterialTheme.colorScheme.surfaceContainerHighest
            @Composable
            fun chip(text: String, on: Boolean, tint: Color, pick: () -> Unit) {
                val shape = RoundedCornerShape(7.dp)
                Text(
                    text, fontSize = 12.sp, maxLines = 1, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) Color.White else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.clip(shape)
                        .background(Brush.linearGradient(0f to base, 0.3f to base, 1f to tint.copy(alpha = if (on) 0.95f else 0.38f), start = Offset.Zero, end = Offset.Infinite))
                        .border(1.dp, if (on) tint else Color.Transparent, shape)
                        .clickable { pick(); onDismiss() }.padding(horizontal = 9.dp, vertical = 5.dp),
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (first != null) chip(first, current < 0, MaterialTheme.colorScheme.primary) { onPick(-1) }
                for (i in labels.indices.sortedBy { blendGroup(labels[it]) }) {
                    chip(labels[i], i == current, BLEND_GROUPS[blendGroup(labels[i])].second) { onPick(i) }
                }
            }
        }
    }
}

/** One entry of a [CategoryMenu]. */
class CategoryEntry(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector? = null, val onClick: () -> Unit)

/**
 * A menu laid out like [BlendMenu]: every category ([title], color, entries) is a vertical column with
 * its colored name and line on top, the columns in two horizontal rows.
 */
@Composable
fun CategoryMenu(open: Boolean, onDismiss: () -> Unit, categories: List<Triple<String, Color, List<CategoryEntry>>>, width: androidx.compose.ui.unit.Dp = 340.dp) {
    DropdownMenu(open, onDismiss, modifier = Modifier.width(width)) {
        Column(Modifier.padding(horizontal = 8.dp)) {
            val perRow = ((categories.size + 1) / 2).coerceAtLeast(1)
            for (rowCats in categories.chunked(perRow)) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((name, tint, entries) in rowCats) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(name.uppercase(), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = tint, maxLines = 1)
                            Box(Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp)).background(tint))
                            for (e in entries) Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .clickable { onDismiss(); e.onClick() }.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                e.icon?.let { androidx.compose.material3.Icon(it, null, Modifier.size(14.dp), tint = tint); Spacer(Modifier.width(6.dp)) }
                                Text(e.label, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                    repeat(perRow - rowCats.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
