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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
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
import kotlin.math.roundToInt

/** Orange: the mark of an effect / motion only tried (held) in an add menu. */
val PreviewOrange = Color(0xFFFF9800)

/**
 * The categories of an add menu, for the jump strip beside it: each category ([PickerSection])
 * records where it sits in the scrolled content and how tall it is; a tap on its icon scrolls there.
 */
class PickerNav {
    val scroll = ScrollState(0)
    val y = mutableStateMapOf<String, Float>()
    /** How tall each category is (px). */
    val h = mutableStateMapOf<String, Float>()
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

/** The color of an add menu's category [i], for its section and its button in the jump strip. */
private fun sectionInk(i: Int): Color = Color.hsv((210f + i * 137.5f) % 360f, 0.55f, 0.95f)

@Composable
private fun sectionFill(i: Int): Color = sectionInk(i).copy(alpha = 0.2f).compositeOver(MaterialTheme.colorScheme.surfaceContainerHigh)

/**
 * Category [i] of an add menu: its title and [content] on its own background, the color of its button
 * in the jump strip ([PickerStrip]); records its place and height for [nav].
 */
@Composable
fun PickerSection(i: Int, text: String, nav: PickerNav?, content: @Composable () -> Unit) {
    val compact = LocalCompactTiles.current
    Column(
        Modifier.fillMaxWidth().padding(bottom = 2.dp).onGloballyPositioned { c ->
            val y = c.positionInParent().y; val h = c.size.height.toFloat()
            if (nav != null) { if (nav.y[text] != y) nav.y[text] = y; if (nav.h[text] != h) nav.h[text] = h }
        }.clip(RoundedCornerShape(4.dp)).background(sectionFill(i)).padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
    ) {
        Text(
            text, fontSize = if (compact) 11.sp else 12.sp, lineHeight = if (compact) 13.sp else 16.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 2.dp),
        )
        content()
    }
}

/** A category title in an add menu without a jump strip, under a divider line. */
@Composable
fun PickerGroupTitle(text: String) {
    val compact = LocalCompactTiles.current
    Column(Modifier.fillMaxWidth().padding(top = if (compact) 2.dp else 6.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text, fontSize = if (compact) 11.sp else 12.sp, lineHeight = if (compact) 13.sp else 16.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = if (compact) 2.dp else 4.dp, top = if (compact) 2.dp else 4.dp),
        )
    }
}

/** The jump strip's shortest button: its icon fits. */
private val STRIP_MIN = 30.dp
private val STRIP_ICON = 18.dp
private val STRIP_GAP = 3.dp

/**
 * How long the jump strip's buttons are for categories [heights] tall: the smallest one [min], the
 * others longer in proportion; all of them stretched when they leave room in [view] ([gap] between them).
 */
internal fun stripLengths(heights: List<Float>, min: Float, gap: Float, view: Float): List<Float> {
    val least = heights.minOrNull() ?: return emptyList()
    val lens = heights.map { if (least > 0f) min * it / least else min }
    val room = view - gap * (heights.size - 1)
    val sum = lens.sum()
    return if (sum in 1f..room) lens.map { it * room / sum } else lens
}

/**
 * A scrollbar's thumb on a track of [length] px: its top and its height (at least [min]), for content
 * scrolled to [value] of [max] seen through [view] px; null = all of it is in view.
 */
internal fun scrollThumb(value: Int, max: Int, view: Int, length: Float, min: Float): Pair<Float, Float>? {
    if (max !in 1 until Int.MAX_VALUE || view <= 0 || length <= 0f) return null
    val h = (length * view / (view.toFloat() + max)).coerceIn(minOf(min, length), length)
    return (length - h) * (value / max.toFloat()).coerceIn(0f, 1f) to h
}

/**
 * The jump strip: a rectangle per category in its section's color ([PickerSection]), as long as the
 * section is tall relative to the others. The category scrolled to is outlined, a line across it
 * shows how far through it the content is; the strip scrolls along with the content. An icon stays
 * in the visible part of a long button. At the edge of the screen a scrollbar of the whole content,
 * which stays where it is.
 */
@Composable
fun PickerStrip(nav: PickerNav) {
    val scope = rememberCoroutineScope()
    val strip = remember(nav) { ScrollState(0) }
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val view = constraints.maxHeight.toFloat()
        val gap = with(density) { STRIP_GAP.toPx() }
        val icon = with(density) { STRIP_ICON.toPx() }
        val min = with(density) { STRIP_MIN.toPx() }
        // (not measured yet: all the same)
        val lens by remember(nav, view, density) {
            derivedStateOf { nav.groups.map { nav.h[it.first] }.let { hs -> stripLengths(if (null in hs) hs.map { 1f } else hs.filterNotNull(), min, gap, view) } }
        }
        val tops by remember(nav, view, density) { derivedStateOf { lens.runningFold(0f) { y, l -> y + l + gap } } }
        val active by remember(nav) { derivedStateOf { nav.position().toInt().coerceAtMost(nav.groups.lastIndex) } }
        // where on the strip the content is scrolled to (px from its top)
        fun at(): Float {
            val pos = nav.position()
            val i = pos.toInt().coerceAtMost(lens.lastIndex)
            return if (i < 0) 0f else tops[i] + lens[i] * (pos - i).coerceIn(0f, 1f)
        }
        // the strip follows the content, that place in its middle (raw: a finger scrolling the strip is not fought over)
        LaunchedEffect(nav, view, density) {
            snapshotFlow { (at() - view / 2f) to strip.maxValue }.collect { (y, max) ->
                if (max in 1 until Int.MAX_VALUE) strip.dispatchRawDelta(y.coerceIn(0f, max.toFloat()) - strip.value)
            }
        }
        val mark = MaterialTheme.colorScheme.onSurface
        val thumb = MaterialTheme.colorScheme.primary
        Box(Modifier.fillMaxSize().verticalScroll(strip)) {
            // close to the edge of the screen: just the scrollbar fits between
            Column(Modifier.fillMaxWidth().padding(start = 4.dp), verticalArrangement = Arrangement.spacedBy(STRIP_GAP)) {
                nav.groups.forEachIndexed { i, (name, image) ->
                    val len = lens.getOrNull(i) ?: return@forEachIndexed
                    val on = i == active
                    Box(
                        Modifier.fillMaxWidth().height(with(density) { len.toDp() }).clip(RoundedCornerShape(4.dp)).background(sectionFill(i))
                            .then(if (on) Modifier.border(2.dp, sectionInk(i), RoundedCornerShape(4.dp)) else Modifier)
                            // the line: at the button's top when its category starts, at its end when it ends (behind the icon)
                            .drawBehind {
                                val pos = nav.position()
                                if (pos.toInt().coerceAtMost(lens.lastIndex) != i) return@drawBehind
                                // (within the outline)
                                val h = 3.dp.toPx(); val edge = 2.dp.toPx()
                                drawRect(mark, Offset(edge, edge + (size.height - 2 * edge - h) * (pos - i).coerceIn(0f, 1f)), Size(size.width - 2 * edge, h))
                            }
                            .combinedClickable(onClick = {
                                val y = nav.y[name] ?: return@combinedClickable
                                scope.launch { nav.scroll.animateScrollTo((y - 4f).toInt().coerceAtLeast(0)) }
                            }),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Icon(
                            image, name,
                            Modifier.offset {
                                val top = tops.getOrElse(i) { 0f }
                                val from = maxOf(top, strip.value.toFloat()); val to = minOf(top + len, strip.value + view)
                                IntOffset(0, ((from + to) / 2f - top - icon / 2f).coerceIn(0f, (len - icon).coerceAtLeast(0f)).roundToInt())
                            }.size(STRIP_ICON),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (on) 1f else 0.75f),
                        )
                    }
                }
            }
        }
        // the scrollbar, in the gap at the left
        Box(
            Modifier.width(3.dp).fillMaxHeight().drawBehind {
                val (y, h) = scrollThumb(nav.scroll.value, nav.scroll.maxValue, nav.scroll.viewportSize, size.height, 16.dp.toPx()) ?: return@drawBehind
                val round = CornerRadius(size.width / 2)
                drawRoundRect(thumb.copy(alpha = 0.2f), cornerRadius = round)
                drawRoundRect(thumb, Offset(0f, y), Size(size.width, h), round)
            },
        )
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
        Box(
            Modifier.size(30.dp).holdHint().clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                .combinedClickable(
                    onClickLabel = "$next per row", onLongClickLabel = "Choose items per row",
                    onClick = { onChange(next) }, onLongClick = { menu = true },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.GridView, "Items per row: $columns (tap for $next, hold to choose)", Modifier.size(16.dp))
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

/** The add menus' favorites: the [keys] marked ([com.subspace.stickerlab.data.Favorites]), and if they are listed [first]. */
data class FavoriteMarks(val keys: Set<String> = emptySet(), val first: Boolean = false) {
    operator fun contains(key: String) = key in keys
}

val LocalFavorites = compositionLocalOf { FavoriteMarks() }

/** The star of a favorite. */
val FavoriteGold = Color(0xFFFFC107)

/** The title of the favorites' own section in the add menus. */
const val FAVORITES_TITLE = "Favorites"

/**
 * The star over an add menu's list: tap = the one being tried is a favorite or not ([on]; null:
 * nothing tried, [onTap] says so), hold = the favorites listed [first] or only marked.
 */
@Composable
private fun FavoriteButton(on: Boolean?, first: Boolean, onTap: () -> Unit, onFirst: () -> Unit) {
    Box(
        Modifier.size(30.dp).holdHint().clip(CircleShape)
            // lit while the favorites are listed first
            .background(if (first) FavoriteGold.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onLongClickLabel = if (first) "Favorites back in their places" else "Favorites first", onClick = onTap, onLongClick = onFirst),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (on == true) Icons.Filled.Star else Icons.Filled.StarBorder,
            when (on) { true -> "Remove from the favorites"; false -> "Add to the favorites"; null -> "Favorite (try one first)" },
            Modifier.size(18.dp), tint = if (on != null) FavoriteGold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        )
    }
}

/**
 * The row over an add menu's list: its main categories ([tabs]), an arrow to the kinds in the one
 * picked ([pages]); at the right the star of the one being tried ([favorite], [FavoriteButton]) and
 * the items per row. [searching]: every category's matches, so neither tabs nor kinds.
 */
@Composable
fun RowScope.PickerListHeader(
    searching: Boolean, columns: Int, onColumns: (Int) -> Unit,
    /** The key of the one being tried ([com.subspace.stickerlab.data.Favorites]; null = none). */
    favorite: String?, onFavorite: (String?) -> Unit, onFavoritesFirst: () -> Unit,
    tabs: @Composable () -> Unit, pages: @Composable () -> Unit,
) {
    if (!searching) tabs()
    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        if (searching) Text("Matches", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) else pages()
    }
    Spacer(Modifier.width(2.dp))
    val marks = LocalFavorites.current
    FavoriteButton(favorite?.let { it in marks }, marks.first, { onFavorite(favorite) }, onFavoritesFirst)
    Spacer(Modifier.width(2.dp))
    ColumnsButton(columns, onColumns)
}

/** Grids with this many cells per row or more: tiles get a smaller label. */
private const val DENSE_COLUMNS = 6
private val LocalDenseTiles = compositionLocalOf { false }

/** The "Compact menus" app setting: the add menus' tiles are only their picture, the name written over it, closer together. */
val LocalCompactTiles = compositionLocalOf { false }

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
 * [favorite]: a star in the picture's corner.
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
    favorite: Boolean = false,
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
            if (favorite) Box(
                Modifier.align(Alignment.TopEnd).padding(2.dp).size(if (dense) 12.dp else 16.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Star, "Favorite", Modifier.size(if (dense) 9.dp else 12.dp), tint = FavoriteGold) }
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
