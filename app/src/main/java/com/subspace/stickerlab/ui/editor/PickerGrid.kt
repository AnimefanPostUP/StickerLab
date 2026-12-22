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
import androidx.compose.material.icons.filled.ViewCompact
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import com.subspace.stickerlab.data.AppSettings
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

    /**
     * Where the content is scrolled to, in categories: 2.5 = halfway through the third one. The
     * line it is read at runs from the top of the view (scrolled to the start) to its bottom
     * (scrolled to the end), so the last, short categories are reached too.
     */
    fun position(): Float {
        val starts = groups.map { (n, _) -> y[n] ?: return 0f }
        if (starts.isEmpty()) return 0f
        val max = scroll.maxValue
        val view = scroll.viewportSize
        val at = scroll.value + if (max in 1 until Int.MAX_VALUE) view * (scroll.value / max.toFloat()) else 0f
        val i = starts.indexOfLast { it <= at + 1f }.coerceAtLeast(0)
        val from = starts[i]
        val to = starts.getOrNull(i + 1) ?: (view + max.coerceIn(0, Int.MAX_VALUE / 2)).toFloat()
        val part = if (to > from) ((at - from) / (to - from)).coerceIn(0f, 1f) else 0f
        return i + part
    }
}

/** A category title in an add menu (records its place for [PickerNav]), under a divider line. */
@Composable
fun PickerGroupTitle(text: String, nav: PickerNav?) {
    val compact = LocalCompactTiles.current
    Column(Modifier.fillMaxWidth().padding(top = if (compact) 2.dp else 6.dp).onGloballyPositioned { c -> nav?.y?.set(text, c.positionInParent().y) }) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text, fontSize = if (compact) 11.sp else 12.sp, lineHeight = if (compact) 13.sp else 16.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = if (compact) 2.dp else 4.dp, top = if (compact) 2.dp else 4.dp),
        )
    }
}

private val STRIP_BUTTON = 34.dp
private val STRIP_GAP = 4.dp

/**
 * The jump strip: one round icon per category (like the small hierarchy). The category scrolled to
 * is highlighted; a small dot beside the buttons follows the scrolling.
 */
@Composable
fun ColumnScope.PickerStrip(nav: PickerNav) {
    val scope = rememberCoroutineScope()
    val pos by remember(nav) { derivedStateOf { nav.position() } }
    val active = pos.toInt()
    Box(Modifier.padding(start = 4.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(STRIP_GAP), horizontalAlignment = Alignment.CenterHorizontally) {
            nav.groups.forEachIndexed { i, (name, icon) ->
                val on = i == active
                Box(
                    Modifier.size(STRIP_BUTTON).clip(RoundedCornerShape(17.dp))
                        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer)
                        .combinedClickable(onClick = {
                            val y = nav.y[name] ?: return@combinedClickable
                            scope.launch { nav.scroll.animateScrollTo((y - 4f).toInt().coerceAtLeast(0)) }
                        }),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        icon, name, Modifier.size(18.dp),
                        tint = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
        if (nav.groups.isNotEmpty()) {
            // the dot: at a button's top when its category starts, at the next button when it ends
            val step = STRIP_BUTTON + STRIP_GAP
            val y = step * pos.coerceIn(0f, nav.groups.size.toFloat()) + 1.dp
            Box(
                Modifier.align(Alignment.TopStart).offset(x = (-5).dp, y = y.coerceAtMost(step * nav.groups.size - STRIP_GAP - 4.dp))
                    .size(4.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
            )
        }
    }
}

/** The items-per-row button: tap cycles [AppSettings.MIN_PICKER_COLUMNS]..[AppSettings.MAX_PICKER_COLUMNS], hold for a list of them. */
@Composable
fun ColumnsButton(columns: Int, onChange: (Int) -> Unit) {
    val min = AppSettings.MIN_PICKER_COLUMNS
    val max = AppSettings.MAX_PICKER_COLUMNS
    val next = if (columns >= max) min else columns + 1
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.height(30.dp).holdHint().clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                .combinedClickable(
                    onClickLabel = "$next per row", onLongClickLabel = "Choose items per row",
                    onClick = { onChange(next) }, onLongClick = { menu = true },
                ).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.GridView, "Items per row: $columns (tap for $next, hold to choose)", Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("$columns", fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        DropdownMenu(menu, { menu = false }) {
            Text("Items per row", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            for (n in min..max) {
                DropdownMenuItem(
                    text = { Text("$n", fontSize = 13.sp, fontWeight = if (n == columns) FontWeight.SemiBold else FontWeight.Normal) },
                    onClick = { onChange(n); menu = false },
                    modifier = Modifier.height(36.dp),
                )
            }
        }
    }
}

/** Grids with this many cells per row or more: tiles get a smaller label. */
private const val DENSE_COLUMNS = 6
private val LocalDenseTiles = compositionLocalOf { false }

/** The "Compact menus" app setting: the add menus' tiles are only their picture, the name written over it, closer together. */
val LocalCompactTiles = compositionLocalOf { false }

/** Switches the add menus between compact tiles and pictures with the name under them. */
@Composable
fun CompactTilesButton(onChange: (Boolean) -> Unit) {
    val on = LocalCompactTiles.current
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.padding(end = 4.dp).size(30.dp).clip(CircleShape).background(if (on) c.primary else c.surfaceVariant)
            .combinedClickable(onClickLabel = if (on) "Larger tiles" else "Compact tiles", onClick = { onChange(!on) }),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.ViewCompact, if (on) "Compact tiles on" else "Compact tiles off", Modifier.size(17.dp), tint = if (on) c.onPrimary else c.onSurfaceVariant)
    }
}

/** [items] in rows of [columns], all cells the same width, [spacing] apart (null: as the add menus' tiles are). */
@Composable
fun <T> ColumnGrid(items: List<T>, columns: Int, spacing: Dp? = null, cell: @Composable (T) -> Unit) {
    val n = columns.coerceIn(1, 8)
    val gap = when {
        spacing == null && LocalCompactTiles.current -> 3.dp
        n >= DENSE_COLUMNS -> (spacing ?: 6.dp) * 0.5f
        else -> spacing ?: 6.dp
    }
    CompositionLocalProvider(LocalDenseTiles provides (n >= DENSE_COLUMNS)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
            items.chunked(n).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { Box(Modifier.weight(1f)) { cell(it) } }
                    repeat(n - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * A tile of an add menu: a square picture and its name. Tap = [onClick]; hold = [onHold]
 * (try it). [preview]: marked as tried (orange outline, "preview" over the picture). Compact
 * ([LocalCompactTiles]): the picture fills the tile, sharper corners, the name over its bottom on a dark gradient.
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
    val compact = LocalCompactTiles.current
    val shape = RoundedCornerShape(if (compact) 3.dp else 10.dp)
    val dense = LocalDenseTiles.current
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (dim) 0.4f else 1f))
            .then(if (preview) Modifier.border(2.dp, PreviewOrange, shape) else Modifier)
            .combinedClickable(enabled = onClick != null || onHold != null, onClick = { onClick?.invoke() }, onLongClick = onHold)
            // in a menu: only on the first tile that can be held
            .holdHint(onHold != null && LocalHoldMarks.current?.first(label) != false, inset = 3.5.dp)
            .padding(if (compact) 0.dp else if (dense) 2.dp else 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(if (compact) shape else RoundedCornerShape(8.dp)).background(picture), contentAlignment = Alignment.Center) {
            image()
            // (white on black, whatever the theme: it is on the picture)
            if (compact) Text(
                label, fontSize = if (dense) 8.sp else 10.sp, lineHeight = if (dense) 9.sp else 11.sp, maxLines = 2, textAlign = TextAlign.Center,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = if (dim) 0.6f else 1f),
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color.Black.copy(alpha = 0.55f), 1f to Color.Black.copy(alpha = 0.85f)))
                    .padding(start = 3.dp, end = 3.dp, top = if (dense) 6.dp else 10.dp, bottom = 3.dp),
            )
            if (preview) Text(
                "preview", fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.Medium, color = PreviewOrange,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp)
                    .background(Color.Black.copy(alpha = 0.2f), RectangleShape).padding(horizontal = 4.dp, vertical = 1.dp),
            )
        }
        if (!compact) Text(
            label, fontSize = if (dense) 8.sp else 11.sp, lineHeight = if (dense) 9.sp else 12.sp, maxLines = 2, textAlign = TextAlign.Center,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(top = 3.dp),
        )
    }
}
