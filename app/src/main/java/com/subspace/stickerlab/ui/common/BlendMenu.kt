package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The kinds of blend modes, each with its color: plain, darkening, lightening, contrast, difference, color parts. */
val BLEND_GROUPS: List<Pair<String, Color>> = listOf(
    "Normal" to Color(0xFF8E8E93),
    "Darken" to Color(0xFF5B6CC9),
    "Lighten" to Color(0xFFE0A23A),
    "Contrast" to Color(0xFFB05FC8),
    "Difference" to Color(0xFF2EA39A),
    "Color parts" to Color(0xFFE0508A),
)

/** The kind ([BLEND_GROUPS] index) of the blend mode called [label]. */
fun blendGroup(label: String): Int = when (label.lowercase()) {
    "darken", "multiply", "color burn", "linear burn" -> 1
    "lighten", "screen", "color dodge", "add", "linear dodge" -> 2
    "overlay", "soft light", "hard light", "linear light", "vivid light", "pin light" -> 3
    "difference", "exclusion", "subtract", "divide" -> 4
    "hue", "saturation", "color", "value", "luminosity" -> 5
    else -> 0
}

/**
 * The blend modes [labels] to pick from, by kind in two rows under a small colored name and line for each
 * kind ([BLEND_GROUPS]); [current]: the index chosen (-1: none, or [first] when that is given). [first]:
 * an extra choice before the modes (e.g. "Default"), picked as -1.
 */
@Composable
fun BlendMenu(open: Boolean, onDismiss: () -> Unit, labels: List<String>, current: Int, title: String? = null, first: String? = null, onPick: (Int) -> Unit) {
    DropdownMenu(open, onDismiss, modifier = Modifier.width(340.dp)) {
        Column(Modifier.padding(horizontal = 8.dp)) {
            title?.let { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)) }
            @Composable
            fun chip(text: String, on: Boolean, tint: Color, modifier: Modifier = Modifier, pick: () -> Unit) = Text(
                text, fontSize = 12.sp, maxLines = 1, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                color = if (on) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = modifier.clip(RoundedCornerShape(7.dp)).background(if (on) tint else MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable { pick(); onDismiss() }.padding(horizontal = 8.dp, vertical = 5.dp),
            )
            if (first != null) chip(first, current < 0, MaterialTheme.colorScheme.primary, Modifier.fillMaxWidth()) { onPick(-1) }
            val byKind = labels.indices.groupBy { blendGroup(labels[it]) }
            for ((g, kind) in BLEND_GROUPS.withIndex()) {
                val (name, tint) = kind
                val items = byKind[g] ?: continue
                // the kind: its name, then a line in its color running to the right edge, above the modes
                Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.Bottom) {
                    Text(name.uppercase(), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = tint)
                    Box(Modifier.padding(start = 6.dp, bottom = 2.dp).weight(1f).height(2.dp).clip(RoundedCornerShape(1.dp)).background(tint))
                }
                // two rows, the modes split evenly between them
                val perRow = (items.size + 1) / 2
                for (line in items.chunked(perRow)) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (i in line) chip(labels[i], i == current, tint, Modifier.weight(1f)) { onPick(i) }
                        repeat(perRow - line.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
