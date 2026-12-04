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
    val shape = RoundedCornerShape(10.dp)
    val c = MaterialTheme.colorScheme
    Row(
        modifier.padding(horizontal = 4.dp, vertical = 2.dp).height(32.dp).clip(shape)
            .background(c.surfaceVariant.copy(alpha = 0.6f)).border(1.dp, c.outlineVariant, shape),
    ) {
        options.forEachIndexed { i, label ->
            val sel = on(i)
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(c.outlineVariant))
            Box(
                (if (equal) Modifier.weight(1f) else Modifier).fillMaxHeight()
                    .background(if (sel) c.primary else c.surfaceVariant.copy(alpha = 0f))
                    .clickable { onClick(i) }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (sel) c.onPrimary else c.onSurfaceVariant,
                )
            }
        }
    }
}
