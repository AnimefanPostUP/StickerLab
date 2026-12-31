package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Blender
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.InvertColors
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** How high the buttons in an effect's bar look (their touch area is higher). */
internal val THIN_BUTTON = 18.dp

/** A blend mode's button, thin to look at: the active one's name [label] and ▾, a tap ([onClick]) opens / closes its menu. */
@Composable
fun BlendButton(label: String, color: Color, clickLabel: String? = null, onClick: () -> Unit) {
    Box(Modifier.height(26.dp).clip(RoundedCornerShape(6.dp)).clickable(onClickLabel = clickLabel, onClick = onClick), contentAlignment = Alignment.Center) {
    Row(
        Modifier.height(THIN_BUTTON).clip(RoundedCornerShape(5.dp)).background(color.copy(alpha = 0.14f)).padding(start = 7.dp, end = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium, color = color, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
        )
        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.ArrowDropDown, null, Modifier.size(16.dp), tint = color)
    }
    }
}

/**
 * An effect bar's title with its blend mode: the [title] on top, the [label] of the active blend mode in a
 * strip beneath it that runs into a square at the end. Only that square is the button ([onClick]: the
 * menu open / closed; [onLongClick] only when given); the strip is just to read. [menu] is shown anchored at the square.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun BlendTitleTab(
    label: String, color: Color, onClick: () -> Unit, onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier, squareModifier: Modifier = Modifier, clickLabel: String? = null, longClickLabel: String? = null,
    menu: @Composable () -> Unit, title: @Composable () -> Unit,
) {
    val tint = color.copy(alpha = 0.12f)
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) { title() }
            Box(
                Modifier.fillMaxWidth().height(14.dp)
                    .clip(RoundedCornerShape(topStart = 5.dp, bottomStart = 5.dp)).background(tint).padding(start = 5.dp, end = 5.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                // no font padding: the name sits in the strip's middle (it sat low)
                Text(
                    label, fontSize = 9.sp, color = color, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    style = androidx.compose.ui.text.TextStyle(
                        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                        lineHeight = 10.sp,
                        lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                            androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center, androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
                        ),
                    ),
                    modifier = Modifier.offset(y = (-1).dp),
                )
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
    "Layer" to Color(0xFF4FB477),
    "Math" to Color(0xFF3F9BD6),
    "Light" to Color(0xFFE0A23A),
    "Color" to Color(0xFFE0508A),
    "Other" to Color(0xFFB05FC8),
)

/** The kind ([BLEND_GROUPS] index) of the blend mode called [label]. */
fun blendGroup(label: String): Int = when (label.lowercase()) {
    "normal", "mix", "replace" -> 0
    "over", "behind", "mask", "cut out", "inside" -> 1
    "add", "subtract", "multiply", "multiply add", "divide", "difference", "exclusion", "linear dodge", "linear burn" -> 2
    "darken", "lighten", "screen", "color dodge", "color burn", "overlay", "soft light", "hard light",
    "linear light", "vivid light", "pin light" -> 3
    "hue", "saturation", "color", "value", "luminosity" -> 4
    else -> 5
}

/** The icon of the blend mode called [label]. */
fun blendIcon(label: String): androidx.compose.ui.graphics.vector.ImageVector = with(Icons.Filled) {
    when (label.lowercase()) {
        "normal", "replace" -> SwapHoriz
        "mix" -> Blender
        "over" -> FlipToFront
        "behind" -> FlipToBack
        "mask", "cut out" -> ContentCut
        "inside" -> FilterCenterFocus
        "add", "linear dodge" -> Add
        "subtract", "linear burn" -> Remove
        "multiply" -> Close
        "multiply add" -> LibraryAdd
        "divide" -> Percent
        "difference" -> Difference
        "exclusion" -> RemoveCircleOutline
        "darken" -> DarkMode
        "lighten" -> LightMode
        "screen" -> WbSunny
        "color dodge" -> Flare
        "color burn" -> LocalFireDepartment
        "overlay" -> Layers
        "soft light" -> WbTwilight
        "hard light" -> Highlight
        "linear light", "vivid light", "pin light" -> FlashOn
        "hue" -> ColorLens
        "saturation" -> InvertColors
        "color" -> Palette
        "value", "luminosity" -> Brightness6
        else -> Contrast
    }
}

/** The highest a [LowMenu] may reach (px from the window's top): the editor's picture ends there. */
val LocalMenuTop = androidx.compose.runtime.staticCompositionLocalOf<() -> Float> { { 0f } }

/** A [LowMenu] gets at least this much room, even when it then covers some of the picture. */
private val LOW_MENU_MIN = 220.dp

/** [y] of a menu [h] high in [top]..[bottom] at an anchor from [anchorTop] to [anchorBottom]: under it, else over it, else as low as it fits. */
internal fun lowMenuY(anchorTop: Int, anchorBottom: Int, h: Int, top: Int, bottom: Int): Int = when {
    anchorBottom >= top && anchorBottom + h <= bottom -> anchorBottom
    anchorTop <= bottom && anchorTop - h >= top -> anchorTop - h
    else -> (bottom - h).coerceAtLeast(top)
}

/**
 * A dropdown menu that stays under the picture ([LocalMenuTop]) as far as there is room: at its
 * anchor when it fits there, else moved; taller than the room, its [content] has to scroll. Closes on a tap outside.
 */
@Composable
private fun LowMenu(open: Boolean, onDismiss: () -> Unit, width: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    if (!open) return
    val density = androidx.compose.ui.platform.LocalDensity.current
    val margin = with(density) { 6.dp.roundToPx() }
    val window = androidx.compose.ui.platform.LocalView.current.rootView.height
    val bottom = window - androidx.compose.foundation.layout.WindowInsets.navigationBars.getBottom(density) - margin
    val status = androidx.compose.foundation.layout.WindowInsets.statusBars.getTop(density)
    val top = minOf(LocalMenuTop.current().toInt() + margin, bottom - with(density) { LOW_MENU_MIN.roundToPx() }).coerceAtLeast(status + margin)
    val place = androidx.compose.runtime.remember(top, bottom, margin) {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect, windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection, popupContentSize: androidx.compose.ui.unit.IntSize,
            ) = androidx.compose.ui.unit.IntOffset(
                anchorBounds.left.coerceAtMost(windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin),
                lowMenuY(anchorBounds.top, anchorBounds.bottom, popupContentSize.height, top, bottom),
            )
        }
    }
    androidx.compose.ui.window.Popup(place, onDismiss, androidx.compose.ui.window.PopupProperties(focusable = true)) {
        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 6.dp,
            modifier = Modifier.width(width).heightIn(max = with(density) { (bottom - top).coerceAtLeast(1).toDp() }),
        ) { content() }
    }
}

/** A small dot in the bottom right corner: the choice as it was when the menu opened. */
private fun Modifier.wasDot() = drawWithContent {
    drawContent()
    val at = Offset(size.width - 6.dp.toPx(), size.height - 6.dp.toPx())
    drawCircle(Color.Black.copy(alpha = 0.6f), 3.5.dp.toPx(), at)
    drawCircle(Color.White, 2.5.dp.toPx(), at)
}.semantics { stateDescription = "Before" }

/**
 * The blend modes [labels] to pick from, packed as compact buttons (no headings) that flow over the
 * menu's width in the order of [BLEND_GROUPS]; each button's gradient carries its kind's color, like the
 * nodes of the add menu, with the mode's icon ([blendIcon]). [current]: the index chosen (-1: none, or [first] when that is given).
 * [first]: an extra choice before the modes (e.g. "Auto"), picked as -1 (its picture: [previews] at -1).
 * Picking keeps the menu open (◀ ▶ step through the modes in that order); it closes on a tap outside
 * or on the mode already chosen (that one is taken). A dot marks the mode that was set when it opened. It stays under the picture ([LowMenu]), the modes scroll when there are too many.
 * [previews] (by index; shown while [showPreviews]): a small picture of each mode; [onShowPreviews]
 * set = the switch for them in the menu.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun BlendMenu(
    open: Boolean, onDismiss: () -> Unit, labels: List<String>, current: Int, title: String? = null, first: String? = null,
    previews: Map<Int, androidx.compose.ui.graphics.painter.Painter>? = null, showPreviews: Boolean = false, onShowPreviews: ((Boolean) -> Unit)? = null,
    onPick: (Int) -> Unit,
) {
    // with pictures as wide as the screen allows: more in a row, less to scroll
    val width = if (showPreviews) (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp - 12.dp).coerceIn(300.dp, 460.dp) else 300.dp
    LowMenu(open, onDismiss, width) {
        // what was chosen when the menu opened: keeps a dot while others are tried
        val before = androidx.compose.runtime.remember { current }
        Column(Modifier.padding(8.dp)) {
            // the order shown: by kind; ◀ ▶ step through it
            val order = (if (first != null) listOf(-1) else emptyList()) + labels.indices.sortedBy { blendGroup(labels[it]) }
            val at = order.indexOf(current).coerceAtLeast(0)
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title ?: "Blend", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp).weight(1f), maxLines = 1)
                if (onShowPreviews != null) {
                    Text("Previews", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    androidx.compose.material3.Switch(showPreviews, onShowPreviews, Modifier.size(width = 44.dp, height = 28.dp).padding(horizontal = 2.dp))
                }
                androidx.compose.material3.IconButton(onClick = { onPick(order[(at - 1 + order.size) % order.size]) }, modifier = Modifier.size(32.dp)) {
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous blend mode", Modifier.size(20.dp))
                }
                androidx.compose.material3.IconButton(onClick = { onPick(order[(at + 1) % order.size]) }, modifier = Modifier.size(32.dp)) {
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next blend mode", Modifier.size(20.dp))
                }
            }
            val base = MaterialTheme.colorScheme.surfaceContainerHighest
            @Composable
            fun chip(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean, was: Boolean, tint: Color, pic: androidx.compose.ui.graphics.painter.Painter?, wait: Boolean = true, pick: () -> Unit) {
                val shape = RoundedCornerShape(7.dp)
                val bg = Modifier.clip(shape)
                    .background(Brush.linearGradient(0f to base, 0.3f to base, 1f to tint.copy(alpha = if (on) 0.95f else 0.38f), start = Offset.Zero, end = Offset.Infinite))
                    .border(1.dp, if (on) tint else Color.Transparent, shape)
                    .then(if (was) Modifier.wasDot() else Modifier)
                    .clickable { if (on) onDismiss() else pick() }
                val ink = if (on) Color.White else MaterialTheme.colorScheme.onSurface
                if (showPreviews) Column(bg.width(68.dp).padding(3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(62.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF2A2A2E)), contentAlignment = Alignment.Center) {
                        if (pic != null) androidx.compose.foundation.Image(pic, text, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                        // the extra choice may have none to wait for
                        else if (!wait) androidx.compose.material3.Icon(icon, null, Modifier.size(22.dp), tint = tint)
                        else androidx.compose.material3.CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.5.dp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Icon(icon, null, Modifier.size(11.dp), tint = if (on) Color.White else tint)
                        Spacer(Modifier.width(2.dp))
                        Text(text, fontSize = 10.sp, maxLines = 1, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = ink, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
                else Row(bg.padding(start = 7.dp, end = 9.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(icon, null, Modifier.size(15.dp), tint = if (on) Color.White else tint)
                    Spacer(Modifier.width(5.dp))
                    Text(text, fontSize = 12.sp, maxLines = 1, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = ink)
                }
            }
            FlowRow(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                for (i in order) {
                    if (i < 0) chip(first!!, Icons.Filled.AutoAwesome, current < 0, before < 0, MaterialTheme.colorScheme.primary, previews?.get(-1), wait = false) { onPick(-1) }
                    else chip(labels[i], blendIcon(labels[i]), i == current, i == before, BLEND_GROUPS[blendGroup(labels[i])].second, previews?.get(i)) { onPick(i) }
                }
            }
        }
    }
}

/**
 * A choice made by wide pictures, working like [BlendMenu]: [labels] in [columns], ◀ ▶ step through them, picking keeps it
 * open, a tap outside or on the one already chosen (or ×, [closeButton]) closes it. [draw] = the picture of a choice.
 */
@Composable
fun PictureMenu(
    open: Boolean, onDismiss: () -> Unit, labels: List<String>, current: Int, title: String, columns: Int = 2, note: String? = null, closeButton: Boolean = false,
    /** How high a picture is. */
    high: androidx.compose.ui.unit.Dp = 46.dp,
    draw: androidx.compose.ui.graphics.drawscope.DrawScope.(Int) -> Unit, onPick: (Int) -> Unit,
) {
    val width = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp - 12.dp).coerceIn(300.dp, 460.dp)
    LowMenu(open, onDismiss, width) {
        Column(Modifier.padding(8.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp).weight(1f), maxLines = 1)
                for ((by, icon, says) in listOf(
                    Triple(-1, androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous"),
                    Triple(1, androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next"),
                )) androidx.compose.material3.IconButton(onClick = { onPick((current + by + labels.size) % labels.size) }, modifier = Modifier.size(32.dp)) {
                    androidx.compose.material3.Icon(icon, says, Modifier.size(20.dp))
                }
                if (closeButton) androidx.compose.material3.IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    androidx.compose.material3.Icon(Icons.Filled.Close, "Close", Modifier.size(18.dp))
                }
            }
            val tint = MaterialTheme.colorScheme.primary
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                labels.indices.chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (i in row) {
                            val on = i == current
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(7.dp)).background(if (on) tint else MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .clickable { if (on) onDismiss() else onPick(i) }.padding(3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(high).clip(RoundedCornerShape(5.dp)).background(Color(0xFF2A2A2E))) { draw(i) }
                                Text(
                                    labels[i], Modifier.padding(top = 2.dp), fontSize = 10.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                if (note != null) Text(note, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** One entry of a [CategoryMenu]. */
class CategoryEntry(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector? = null, val enabled: Boolean = true, val onClick: () -> Unit)

/**
 * A menu laid out like [BlendMenu]: every category ([title], color, entries) is a vertical column with
 * its colored name and line on top, the columns in two horizontal rows.
 */
@Composable
fun CategoryMenu(open: Boolean, onDismiss: () -> Unit, categories: List<Triple<String, Color, List<CategoryEntry>>>, width: androidx.compose.ui.unit.Dp = 340.dp, perRow: Int = ((categories.size + 1) / 2).coerceAtLeast(1)) {
    DropdownMenu(open, onDismiss, modifier = Modifier.width(width)) { CategoryColumns(categories, perRow, onDismiss) }
}

/** What is in a [CategoryMenu]. */
@Composable
internal fun CategoryColumns(categories: List<Triple<String, Color, List<CategoryEntry>>>, perRow: Int, onDismiss: () -> Unit) {
    Column(Modifier.padding(horizontal = 8.dp)) {
        for (rowCats in categories.chunked(perRow)) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((name, tint, entries) in rowCats) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(name.uppercase(), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = tint, maxLines = 1)
                        Box(Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp)).background(tint))
                        for (e in entries) Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .clickable(enabled = e.enabled) { onDismiss(); e.onClick() }.alpha(if (e.enabled) 1f else 0.38f).padding(horizontal = 8.dp, vertical = 6.dp),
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
