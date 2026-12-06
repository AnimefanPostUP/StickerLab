package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.LocalHoldMarks
import com.subspace.stickerlab.ui.common.holdHint
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** Orange: the mark of an effect / motion only tried (held) in an add menu. */
val PreviewOrange = Color(0xFFFF9800)

/**
 * The categories of an add menu, for the jump strip beside it: each category's title records
 * where it sits in the scrolled content; a tap on its icon scrolls there.
 */
class PickerNav {
    val scroll = ScrollState(0)
    val y = mutableStateMapOf<String, Float>()
    var groups by mutableStateOf<List<Pair<String, ImageVector>>>(emptyList())
}

/** A category title in an add menu (records its place for [PickerNav]). */
@Composable
fun PickerGroupTitle(text: String, nav: PickerNav?) {
    Text(
        text, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp).onGloballyPositioned { c -> nav?.y?.set(text, c.positionInParent().y) },
    )
}

/** The jump strip: one round icon per category (like the small hierarchy). */
@Composable
fun ColumnScope.PickerStrip(nav: PickerNav) {
    val scope = rememberCoroutineScope()
    nav.groups.forEach { (name, icon) ->
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(17.dp)).background(MaterialTheme.colorScheme.secondaryContainer)
                .combinedClickable(onClick = {
                    val y = nav.y[name] ?: return@combinedClickable
                    scope.launch { nav.scroll.animateScrollTo((y - 4f).toInt().coerceAtLeast(0)) }
                }),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, name, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer) }
    }
}

/** The items-per-row button: cycles 3 → 4 → 5. */
@Composable
fun ColumnsButton(columns: Int, onChange: (Int) -> Unit) {
    Row(
        Modifier.height(30.dp).clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = { onChange(if (columns >= 5) 3 else columns + 1) }).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.GridView, "Items per row: $columns (tap for ${if (columns >= 5) 3 else columns + 1})", Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("$columns", fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

/** [items] in rows of [columns], all cells the same width. */
@Composable
fun <T> ColumnGrid(items: List<T>, columns: Int, spacing: Dp = 6.dp, cell: @Composable (T) -> Unit) {
    val n = columns.coerceIn(1, 8)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
        items.chunked(n).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                row.forEach { Box(Modifier.weight(1f)) { cell(it) } }
                repeat(n - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * A tile of an add menu: a square picture and its name. Tap = [onClick]; hold = [onHold]
 * (try it). [preview]: marked as tried (orange outline, "preview" over the picture).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PickerTile(
    label: String,
    preview: Boolean,
    dim: Boolean,
    picture: Color,
    onClick: (() -> Unit)?,
    onHold: (() -> Unit)?,
    image: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (dim) 0.4f else 1f))
            .then(if (preview) Modifier.border(2.dp, PreviewOrange, shape) else Modifier)
            .combinedClickable(enabled = onClick != null || onHold != null, onClick = { onClick?.invoke() }, onLongClick = onHold)
            // in a menu: only on the first tile that can be held
            .holdHint(onHold != null && LocalHoldMarks.current?.first(label) != false, inset = 3.5.dp)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(picture), contentAlignment = Alignment.Center) {
            image()
            if (preview) Text(
                "preview", fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.Medium, color = PreviewOrange,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp)
                    .background(Color.Black.copy(alpha = 0.2f), RectangleShape).padding(horizontal = 4.dp, vertical = 1.dp),
            )
        }
        Text(
            label, fontSize = 11.sp, lineHeight = 12.sp, maxLines = 2, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(top = 3.dp),
        )
    }
}
