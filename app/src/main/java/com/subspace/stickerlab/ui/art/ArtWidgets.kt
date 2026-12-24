package com.subspace.stickerlab.ui.art

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* Small pieces of the Shape Builder's screen, in the look of the bone screen's rail. */

/** Asks for a color: title, the color now, what to do with it (final = picked for good). */
typealias AskColor = (title: String, now: Int, set: (argb: Int, final: Boolean) -> Unit) -> Unit

/** Width of the rail and of the tiny hierarchy (as on the bone screen). */
internal val ART_RAIL = 96.dp

internal fun percent(v: Float) = "%.0f%%".format(v * 100)

/** A tool of the rail: rounded, icon over a small label; filled while picked. */
@Composable
internal fun ToolButton(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
    Column(
        Modifier.width(42.dp).height(40.dp).clip(RoundedCornerShape(13.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, label, Modifier.size(18.dp), tint = fg)
        Text(label, fontSize = 8.sp, lineHeight = 9.sp, color = fg, maxLines = 1)
    }
}

/** A small button with its name on it. */
@Composable
internal fun ActionPill(
    label: String, icon: ImageVector? = null, modifier: Modifier = Modifier, enabled: Boolean = true,
    selected: Boolean = false, danger: Boolean = false, onClick: () -> Unit,
) {
    val fg = when {
        danger -> MaterialTheme.colorScheme.error
        selected -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    Row(
        modifier.height(30.dp).alpha(if (enabled) 1f else 0.4f).clip(RoundedCornerShape(15.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(15.dp), tint = fg); Spacer(Modifier.width(5.dp)) }
        Text(label, fontSize = 11.sp, color = fg, maxLines = 1)
    }
}

/** Buttons side by side, wrapping. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PillRow(content: @Composable () -> Unit) = FlowRow(
    Modifier.fillMaxWidth().padding(vertical = 2.dp),
    horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp),
) { content() }

/** One of a few, as pills with a caption. */
@Composable
internal fun <T> PickRow(label: String?, options: List<T>, selected: T, name: (T) -> String, onPick: (T) -> Unit) {
    if (label != null) Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
    PillRow { options.forEach { o -> ActionPill(name(o), selected = o == selected) { onPick(o) } } }
}

/** A color to tap, on a hint of checkerboard so see-through ones show. */
@Composable
internal fun Swatch(argb: Int, modifier: Modifier = Modifier, label: String, onClick: () -> Unit) = Box(
    modifier.clip(RoundedCornerShape(9.dp)).background(Color.White).background(Color(argb))
        .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(9.dp)).clickable(onClickLabel = label, onClick = onClick),
)
