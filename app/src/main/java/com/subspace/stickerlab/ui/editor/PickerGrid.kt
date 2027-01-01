package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.Canvas
import com.subspace.stickerlab.ui.common.LocalHoldMarks
import com.subspace.stickerlab.ui.common.holdHint
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import com.subspace.stickerlab.ui.common.OverMenuHead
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
        }.clip(RoundedCornerShape(4.dp)).background(sectionFill(i)).padding(sectionPad),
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

/** The jump strip's shortest piece, and the gap between two. */
private val STRIP_MIN = 6.dp
private val STRIP_GAP = 2.dp

/**
 * How long the jump strip's pieces are for categories [heights] tall: all in [view] together
 * ([gap] between them), each at least [min], the rest shared in proportion.
 */
internal fun stripLengths(heights: List<Float>, min: Float, gap: Float, view: Float): List<Float> {
    if (heights.isEmpty()) return emptyList()
    val room = (view - gap * (heights.size - 1)).coerceAtLeast(0f)
    val least = minOf(min, room / heights.size)
    val rest = room - least * heights.size
    val sum = heights.sum()
    return heights.map { least + rest * if (sum > 0f) it / sum else 1f / heights.size }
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
 * The jump strip, very thin: a bar per category in its section's color ([PickerSection]), as long as
 * the section is tall relative to the others, all of them in view. The category scrolled to is in full
 * color with a mark across it that shows how far through it the content is; beside the bars a
 * scrollbar of the whole content. Only an indicator: it takes no taps.
 */
@Composable
fun PickerStrip(nav: PickerNav) {
    val mark = MaterialTheme.colorScheme.onSurface
    val thumb = MaterialTheme.colorScheme.primary

    // (not measured yet: all the same)
    fun lengths(view: Float, min: Float, gap: Float): List<Float> {
        val hs = nav.groups.map { nav.h[it.first] }
        return stripLengths(if (null in hs) hs.map { 1f } else hs.filterNotNull(), min, gap, view)
    }
    Canvas(Modifier.fillMaxSize()) {
        val bar = 3.dp.toPx()
        // the scrollbar of the whole content
        scrollThumb(nav.scroll.value, nav.scroll.maxValue, nav.scroll.viewportSize, size.height, 16.dp.toPx())?.let { (y, h) ->
            val round = CornerRadius(bar / 2)
            drawRoundRect(thumb.copy(alpha = 0.2f), size = Size(bar, size.height), cornerRadius = round)
            drawRoundRect(thumb, Offset(0f, y), Size(bar, h), round)
        }
        // the categories, and where in the one in view
        val left = bar + 2.dp.toPx()
        val wide = 6.dp.toPx()
        val gap = STRIP_GAP.toPx()
        val pos = nav.position()
        val active = pos.toInt().coerceAtMost(nav.groups.lastIndex)
        var top = 0f
        lengths(size.height, STRIP_MIN.toPx(), gap).forEachIndexed { i, len ->
            drawRoundRect(sectionInk(i).copy(alpha = if (i == active) 1f else 0.45f), Offset(left, top), Size(wide, len), CornerRadius(2.dp.toPx()))
            if (i == active) {
                val h = 3.dp.toPx()
                drawRoundRect(mark, Offset(left - 1.dp.toPx(), top + (len - h).coerceAtLeast(0f) * (pos - i).coerceIn(0f, 1f)), Size(wide + 2.dp.toPx(), h), CornerRadius(h / 2))
            }
            top += len + gap
        }
    }
}

/** A switch for what an add menu's tiles show, in the list of the [ColumnsButton]. */
class TileToggle(val label: String, val on: Boolean, val onToggle: () -> Unit)

/** The items-per-row button: a tap opens [ColumnsBar] over the header of the menu it is in. */
@Composable
fun ColumnsButton(
    columns: Int,
    /** More about how the tiles look, right of the numbers. */
    looks: List<TileToggle> = emptyList(),
    /** The numbers to choose from. */
    range: IntRange = AppSettings.MIN_PICKER_COLUMNS..AppSettings.MAX_PICKER_COLUMNS,
    onChange: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(
        Modifier.size(30.dp).clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClickLabel = "Choose items per row") { open = true },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.GridView, "Items per row: $columns", Modifier.size(16.dp))
        if (open) OverMenuHead({ open = false }) { ColumnsBar(columns, range, looks, onChange) { open = false } }
    }
}

/** Changes the items per row by one or four at a time, between them the rows as they come out; then what else the tiles show ([looks]). */
@Composable
private fun ColumnsBar(columns: Int, range: IntRange, looks: List<TileToggle>, onChange: (Int) -> Unit, onDone: () -> Unit) {
    val c = MaterialTheme.colorScheme
    @Composable
    fun step(by: Int) {
        val to = (columns + by).coerceIn(range)
        val on = to != columns
        Box(
            Modifier.size(width = 38.dp, height = 36.dp).clip(RoundedCornerShape(8.dp)).background(c.surfaceVariant.copy(alpha = if (on) 1f else 0.4f))
                .clickable(on, if (by < 0) "${-by} fewer per row" else "$by more per row") { onChange(to) },
            contentAlignment = Alignment.Center,
        ) { Text(if (by < 0) "−${-by}" else "+$by", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface.copy(alpha = if (on) 1f else 0.35f)) }
    }
    Column(Modifier.padding(horizontal = 6.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        // (a range too small for steps of four has none)
        val far = range.last - range.first >= 4
        if (far) step(-4)
        step(-1)
        Canvas(Modifier.weight(1f).height(36.dp).semantics { contentDescription = "$columns per row" }) { rowsPicture(columns, c.primary) }
        step(1)
        if (far) step(4)
        MiniButton(Icons.Filled.Check, "Done", tint = ADD_GREEN) { onDone() }
    }
    if (looks.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (t in looks) Box(
            Modifier.weight(1f).height(30.dp).clip(RoundedCornerShape(8.dp)).background(if (t.on) c.primaryContainer else c.surfaceVariant).clickable { t.onToggle() }.padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) { Text(t.label, fontSize = 11.sp, maxLines = 1, color = if (t.on) c.onPrimaryContainer else c.onSurfaceVariant) }
    }
    }
}

/** Rows of [n] tiles in the middle of the picture, as many rows as fit. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.rowsPicture(n: Int, color: Color) {
    // (few in a row: the tiles are large, as in the menu)
    val wide = minOf(size.width, size.height * 3f)
    val gap = (wide / n * 0.16f).coerceIn(1f * density, 3f * density)
    val tile = (wide - gap * (n - 1)) / n
    val left = (size.width - wide) / 2f
    var y = 0f; var row = 0
    while (y < size.height) {
        val h = minOf(tile, size.height - y)
        for (k in 0 until n) drawRoundRect(color.copy(alpha = if (row == 0) 0.9f else 0.45f), Offset(left + k * (tile + gap), y), Size(tile, h), CornerRadius(tile * 0.18f))
        y += tile + gap; row++
    }
}

/** The add menus' favorites: the [keys] marked ([com.subspace.stickerlab.data.Favorites]), and if they are listed [first]. */
data class FavoriteMarks(val keys: Set<String> = emptySet(), val first: Boolean = false) {
    operator fun contains(key: String) = key in keys
}

/** What the add-effect menu's tiles show: the effects' [names], how many variants each has ([counts], with the user's [saved] ones). */
data class FxTileLook(val names: Boolean = true, val counts: Boolean = false, val saved: List<com.subspace.stickerlab.data.SavedFx> = emptyList())

val LocalFxTileLook = compositionLocalOf { FxTileLook() }

/** Told of each effect tile that is made (near the screen) and let go of. */
val LocalEffectTile = androidx.compose.runtime.staticCompositionLocalOf<(com.subspace.stickerlab.data.EffectType, Boolean) -> Unit> { { _, _ -> } }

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
    /** A button right of the favorite star. */
    extra: (@Composable () -> Unit)? = null,
    looks: List<TileToggle> = emptyList(),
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
    extra?.let { it(); Spacer(Modifier.width(2.dp)) }
    ColumnsButton(columns, looks, onChange = onColumns)
}

/** Grids with this many cells per row or more: tiles get a smaller label. */
private const val DENSE_COLUMNS = 6
private val LocalDenseTiles = compositionLocalOf { false }

/** From this many on a tile is too small for writing on it: only its picture. */
private const val TINY_COLUMNS = 11
private val LocalTinyTiles = compositionLocalOf { false }

/** The "Compact menus" app setting: the add menus' tiles are only their picture, the name written over it, closer together. */
val LocalCompactTiles = compositionLocalOf { false }

/** The add-effect menu: half the room between and around the tiles. */
val LocalTightTiles = compositionLocalOf { false }

/** The room around the tiles of a [PickerSection]. */
private val sectionPad: Dp @Composable get() = if (LocalTightTiles.current) 2.dp else 4.dp

/** The room between the tiles of a grid of [n] per row ([spacing]: the grid's own instead of the menus'). */
@Composable
internal fun tileGap(n: Int, spacing: Dp? = null): Dp = when {
    spacing == null && LocalCompactTiles.current -> 3.dp
    n >= DENSE_COLUMNS -> (spacing ?: 6.dp) * 0.5f
    else -> spacing ?: 6.dp
} * if (spacing == null && LocalTightTiles.current) 0.5f else 1f

/**
 * [items] in rows of [columns], all cells the same width, [spacing] apart (null: as the add menus' tiles are). Only the rows
 * on the screen and a little beyond are made ([ROOM_ABOVE], [ROOM_BELOW]): the menus list thousands. A row not made yet counts
 * as tall as those seen so far.
 */
@Composable
fun <T> ColumnGrid(items: List<T>, columns: Int, spacing: Dp? = null, cell: @Composable (T) -> Unit) {
    val n = columns.coerceIn(1, AppSettings.MAX_PICKER_COLUMNS)
    val gap = tileGap(n, spacing)
    val rows = (items.size + n - 1) / n
    val seen = remember(n) { RowHeights() }
    // (none before the first layout says where the grid is)
    var shown by remember { mutableStateOf(IntRange.EMPTY) }
    CompositionLocalProvider(LocalDenseTiles provides (n >= DENSE_COLUMNS), LocalTinyTiles provides (n >= TINY_COLUMNS)) {
        androidx.compose.ui.layout.Layout(
            content = {
                for (r in shown.first.coerceAtLeast(0)..minOf(shown.last, rows - 1)) androidx.compose.runtime.key(r) {
                    Row(Modifier.layoutId(r).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        for (i in r * n until r * n + n) if (i < items.size) Box(Modifier.weight(1f)) { cell(items[i]) } else Spacer(Modifier.weight(1f))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().onGloballyPositioned { c ->
                var root: androidx.compose.ui.layout.LayoutCoordinates = c
                while (true) root = root.parentLayoutCoordinates ?: break
                val top = -c.positionInRoot().y; val h = root.size.height
                val now = seen.within(rows, top - h * ROOM_ABOVE, top + h * ROOM_BELOW)
                if (now != shown) shown = now
            },
        ) { ms, c ->
            val g = gap.roundToPx()
            val placed = ms.map { it.layoutId as Int to it.measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)) }
            seen.gap = g
            // (nothing seen yet: a square and a line of text)
            seen.guess = (c.maxWidth - g * (n - 1)) / n + 15.dp.roundToPx()
            placed.forEach { (r, p) -> seen.of[r] = p.height }
            layout(c.maxWidth, seen.top(rows).let { if (rows > 0) it - g else 0 }) { placed.forEach { (r, p) -> p.place(0, seen.top(r)) } }
        }
    }
}

/** How large the writing on the tiles is, of what it would be on its own: the pictures say most. */
internal const val TILE_NAME = 0.7f

/** How far beyond the screen rows are made (shares of its height). The menus are on its lower part: there is room above anyway. */
private const val ROOM_ABOVE = 0.1f
private const val ROOM_BELOW = 1.25f

/** The heights of a [ColumnGrid]'s rows, as far as they were made. */
private class RowHeights {
    val of = HashMap<Int, Int>()
    var guess = 0
    var gap = 0
    private fun usual() = if (of.isEmpty()) guess else of.values.sum() / of.size
    /** Where row [r] starts. */
    fun top(r: Int): Int { val u = usual(); var y = 0; for (i in 0 until r) y += (of[i] ?: u) + gap; return y }
    /** The rows of [rows] that lie at [from]..[to]. */
    fun within(rows: Int, from: Float, to: Float): IntRange {
        val u = usual()
        var y = 0; var a = -1; var b = -1
        for (i in 0 until rows) {
            val h = of[i] ?: u
            if (y + h >= from && y <= to) { if (a < 0) a = i; b = i }
            y += h + gap
            if (y > to) break
        }
        return if (a < 0) IntRange.EMPTY else a..b
    }
}

/**
 * The width of one of an add menu's tiles for a column of them beside its grid, in [row] wide of
 * strip, grid and column: the same as the grid's [columns] tiles beside it. [taken]: what else stands beside them.
 */
@Composable
fun sideTileWidth(row: Dp, columns: Int, taken: Dp = 0.dp): Dp {
    val n = columns.coerceIn(1, AppSettings.MAX_PICKER_COLUMNS)
    // the strip and the space after it, the section's padding, the space before the column
    return ((row - taken - 13.dp - 4.dp - sectionPad * 2 - 4.dp - tileGap(n) * (n - 1)) / (n + 1)).coerceAtLeast(8.dp)
}

/** [content] looking as the tiles of a grid of [columns] do. */
@Composable
fun AsTiles(columns: Int, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalDenseTiles provides (columns >= DENSE_COLUMNS), LocalTinyTiles provides (columns >= TINY_COLUMNS), content = content)

/**
 * A tile of an add menu: a square picture and its name. Tap = [onClick]; hold = [onHold]
 * (try it). [preview]: marked as tried (orange outline, "preview" over the picture). Compact
 * ([LocalCompactTiles]): the picture fills the tile, sharper corners, the name over its bottom on a dark gradient.
 * [favorite]: a star in the picture's corner; [count]: a number in its other corner (0 = none).
 * Very many per row ([TINY_COLUMNS]): only the picture, the star and the outline.
 * [named] false: no name, but while it is being tried (then over the picture, so the tile keeps its size).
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
    count: Int = 0,
    named: Boolean = true,
    image: @Composable BoxScope.() -> Unit,
) {
    val compact = LocalCompactTiles.current
    val tiny = LocalTinyTiles.current
    val shape = RoundedCornerShape(if (compact || tiny) 3.dp else 10.dp)
    val dense = LocalDenseTiles.current
    Column(
        Modifier.fillMaxWidth().then(if (tiny) Modifier.semantics { contentDescription = label } else Modifier).clip(shape)
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (dim) 0.4f else 1f))
            .then(if (preview) Modifier.border(2.dp, PreviewOrange, shape) else Modifier)
            .combinedClickable(enabled = onClick != null || onHold != null, onClick = { onClick?.invoke() }, onLongClick = onHold)
            // in a menu: only on the first tile that can be held
            .holdHint(onHold != null && LocalHoldMarks.current?.first(label) != false, inset = 3.5.dp)
            .padding((if (compact) 0.dp else if (dense) 2.dp else 4.dp) * if (LocalTightTiles.current) 0.5f else 1f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(if (compact || tiny) shape else RoundedCornerShape(8.dp)).background(picture), contentAlignment = Alignment.Center) {
            image()
            // (white on black, whatever the theme: it is on the picture)
            if (!tiny && if (named) compact else preview) Text(
                label, fontSize = (if (dense) 8.sp else 10.sp) * TILE_NAME, lineHeight = (if (dense) 9.sp else 11.sp) * TILE_NAME, maxLines = 2, textAlign = TextAlign.Center,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = if (dim) 0.6f else 1f),
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color.Black.copy(alpha = 0.55f), 1f to Color.Black.copy(alpha = 0.85f)))
                    .padding(start = 3.dp, end = 3.dp, top = if (dense) 6.dp else 10.dp, bottom = 3.dp),
            )
            if (favorite) Box(
                Modifier.align(Alignment.TopEnd).padding(2.dp).size(if (tiny) 8.dp else if (dense) 12.dp else 16.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Star, "Favorite", Modifier.size(if (tiny) 7.dp else if (dense) 9.dp else 12.dp), tint = FavoriteGold) }
            // (small tiles have no room for it beside "preview")
            if (count > 0 && !tiny && !(dense && preview)) Text(
                "$count", fontSize = (if (dense) 8.sp else 10.sp) * TILE_NAME, lineHeight = (if (dense) 9.sp else 11.sp) * TILE_NAME, fontWeight = FontWeight.SemiBold, color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.TopStart).padding(2.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    .widthIn(min = if (dense) 12.dp else 16.dp).padding(horizontal = 3.dp, vertical = if (dense) 1.dp else 2.dp)
                    .semantics { contentDescription = if (count == 1) "1 variant" else "$count variants" },
            )
            // (tiny: its orange edge says it)
            if (preview && !tiny) Text(
                "preview", fontSize = (if (dense) 7.sp else 10.sp) * TILE_NAME, lineHeight = (if (dense) 8.sp else 11.sp) * TILE_NAME, maxLines = 1, softWrap = false, fontWeight = FontWeight.Medium, color = PreviewOrange,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp)
                    .background(Color.Black.copy(alpha = 0.2f), RectangleShape).padding(horizontal = if (dense) 1.dp else 4.dp, vertical = 1.dp),
            )
        }
        if (!compact && named && !tiny) Text(
            label, fontSize = (if (dense) 8.sp else 11.sp) * TILE_NAME, lineHeight = (if (dense) 9.sp else 12.sp) * TILE_NAME, maxLines = 2, textAlign = TextAlign.Center,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(top = 3.dp),
        )
    }
}
