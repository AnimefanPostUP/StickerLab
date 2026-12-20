package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
 * The blend modes [labels] to pick from, by kind in color-coded boxes with a small name over each
 * ([BLEND_GROUPS]); [current]: the index chosen (-1: none, or [first] when that is given). [first]:
 * an extra choice before the modes (e.g. "Default"), picked as -1.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlendMenu(open: Boolean, onDismiss: () -> Unit, labels: List<String>, current: Int, title: String? = null, first: String? = null, onPick: (Int) -> Unit) {
    DropdownMenu(open, onDismiss, modifier = Modifier.width(288.dp)) {
        Column(Modifier.padding(horizontal = 8.dp)) {
            title?.let { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)) }
            @Composable
            fun chip(text: String, on: Boolean, tint: Color, pick: () -> Unit) = Text(
                text, fontSize = 12.sp, maxLines = 1, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                color = if (on) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(if (on) tint else MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable { pick(); onDismiss() }.padding(horizontal = 8.dp, vertical = 4.dp),
            )
            if (first != null) chip(first, current < 0, MaterialTheme.colorScheme.primary) { onPick(-1) }
            val byKind = labels.indices.groupBy { blendGroup(labels[it]) }
            for ((g, kind) in BLEND_GROUPS.withIndex()) {
                val (name, tint) = kind
                val items = byKind[g] ?: continue
                val shape = RoundedCornerShape(10.dp)
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(shape).background(tint.copy(alpha = 0.10f))
                        .border(1.dp, tint.copy(alpha = 0.55f), shape).padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    Text(name.uppercase(), fontSize = 8.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = tint, modifier = Modifier.padding(start = 2.dp, bottom = 3.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (i in items) chip(labels[i], i == current, tint) { onPick(i) }
                    }
                }
            }
        }
    }
}
