package com.subspace.stickerlab.ui.common

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.layout.layout
import com.subspace.stickerlab.data.AppSettings
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** How wide a [HoverPanel]'s side strip is, from the edge of the screen (its own margin included). */
private val SIDE_STRIP = 13.dp

/** A bar of a panel's top part ([HoverPanel] with bars): what belongs together on one filled strip. */
@Composable
fun MenuBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.menuBar(), verticalAlignment = Alignment.CenterVertically, content = content)
}

/** The look of a [MenuBar]: the whole width, filled, its padding. */
@Composable
fun Modifier.menuBar(): Modifier = fillMaxWidth().clip(RoundedCornerShape(8.dp))
    .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 4.dp, vertical = 3.dp)

/**
 * A panel hovering over the bottom of the screen (slides in / out). Swipe it down or tap ✕ to
 * close. [header] fills the row next to the ✕; [content] scrolls when taller than [maxContentHeight].
 */
@Composable
fun HoverPanel(
    visible: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    maxContentHeight: Dp = 330.dp,
    /** A fixed height for the whole panel (e.g. the bottom panel it covers); the content scrolls inside. */
    height: Dp? = null,
    /** Set = dragging the handle at the top sizes the panel: called with the height the finger wants (pulled well below the least, the panel closes). */
    onHeight: ((Dp) -> Unit)? = null,
    /** Set = the panel's left edge is a grip with this drag (a panel at the side of the screen: its width). */
    edge: Modifier? = null,
    header: @Composable RowScope.() -> Unit,
    /** The content's scroll (to jump to a part of it from outside); null = its own. */
    scroll: androidx.compose.foundation.ScrollState? = null,
    /** A narrow strip left of the content, at the edge of the screen, as tall as its view (e.g. jump buttons), not scrolled with it. */
    side: (@Composable () -> Unit)? = null,
    /**
     * Set = the panel confirms: ✓ in place of the ✕ closes with [onClose] (keep), an ✕ left of it
     * with this (throw away).
     */
    onCancel: (() -> Unit)? = null,
    /** A row under the header that does not scroll with the content (e.g. a search field). */
    subHeader: (@Composable () -> Unit)? = null,
    /** Set = a sideways swipe on the content calls this: +1 = to the next (swiped left), -1 = back. */
    onSwipe: ((Int) -> Unit)? = null,
    /** Which page the content shows: when it changes, the new one slides in from that side. */
    pageAt: Int? = null,
    /** A column right of the content, as tall as its view, not scrolled with it (it sets its own width, from the width of all three). */
    end: (@Composable (Dp) -> Unit)? = null,
    /** The header on a [MenuBar] (the [subHeader] brings its own), all of them on a block of its own color with a line under it, apart from the content. */
    bars: Boolean = false,
    /** A row right over the content, on its background (what the content shows and how), from edge to edge, not scrolled with it. */
    contentHeader: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val swipeNow = androidx.compose.runtime.rememberUpdatedState(onSwipe)
    val swipeDistance = with(LocalDensity.current) { 56.dp.toPx() }
    val swipe = if (onSwipe == null) Modifier else Modifier.pointerInput(Unit) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = { if (kotlin.math.abs(total) > swipeDistance) swipeNow.value?.invoke(if (total < 0f) 1 else -1) },
            onHorizontalDrag = { change, dx -> total += dx; change.consume() },
        )
    }
    // -1..1: how far the new page still is from its place
    val slide = remember { Animatable(0f) }
    val seen = remember { intArrayOf(Int.MIN_VALUE) }
    androidx.compose.runtime.LaunchedEffect(pageAt) {
        val before = seen[0]
        seen[0] = pageAt ?: Int.MIN_VALUE
        if (pageAt == null || before == Int.MIN_VALUE || before == pageAt) return@LaunchedEffect
        slide.snapTo(if (pageAt > before) 1f else -1f)
        slide.animateTo(0f, androidx.compose.animation.core.tween(240))
    }
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val closeDistance = with(LocalDensity.current) { 80.dp.toPx() }
    var tall by remember { mutableIntStateOf(0) }
    val resize = if (onHeight == null) Modifier else {
        val density = LocalDensity.current
        val most = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height.toFloat()
        val least = with(density) { AppSettings.MIN_PANEL_HEIGHT.dp.toPx() }.coerceAtMost(most)
        // where the finger has it: past an end it stays with the finger
        val h = remember { floatArrayOf(0f) }
        Modifier.gripDrag(
            Orientation.Vertical, onStart = { h[0] = tall.toFloat() },
            onEnd = { if (h[0] < least - closeDistance) onClose() },
        ) { dy ->
            h[0] -= dy
            val to = h[0].coerceIn(least, most).roundToInt()
            if (to != tall) onHeight(with(density) { to.toDp() })
        }
    }
    // a field in it is typed into: it stands on the typing bar over the keyboard, no taller than the room left there
    val me = remember { Any() }
    val typing = LocalTypingHost.current
    // what is below its place on the screen (pixels)
    val below = remember { mutableIntStateOf(0) }
    val top = androidx.compose.foundation.layout.WindowInsets.statusBars
    val lifted = Modifier.onGloballyPositioned { c -> below.intValue = (c.findRootCoordinates().size.height - c.positionInRoot().y - c.size.height).toInt().coerceAtLeast(0) }
        .layout { m, c ->
            val up = if (typing?.request?.panel === me) (typing.covered - below.intValue).coerceAtLeast(0) else 0
            if (up == 0 || !c.hasBoundedHeight) m.measure(c).let { p -> layout(p.width, p.height) { p.place(0, 0) } }
            else {
                val p = m.measure(c.copy(minHeight = 0, maxHeight = (c.maxHeight - up - top.getTop(this)).coerceAtLeast(0)))
                layout(p.width, p.height + up) { p.place(0, 0) }
            }
        }
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { it },
        exit = slideOutVertically { it },
        modifier = modifier.then(lifted),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalTypingPanel provides me) {
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth().then(if (height != null) Modifier.height(height) else Modifier).onSizeChanged { tall = it.height }
                .offset { IntOffset(0, drag.value.roundToInt()) }
                .draggable(
                    rememberDraggableState { d -> scope.launch { drag.snapTo((drag.value + d).coerceAtLeast(0f)) } },
                    Orientation.Vertical,
                    onDragStopped = {
                        if (drag.value > closeDistance) { onClose(); drag.snapTo(0f) } else drag.animateTo(0f)
                    },
                ),
        ) {
            val handle: @Composable () -> Unit = {
                // (one that sizes the panel is taller than what shows of it, for the finger)
                Box(Modifier.fillMaxWidth().then(if (onHeight != null) resize.height(20.dp) else Modifier.padding(top = 6.dp)), contentAlignment = Alignment.Center) {
                    Box(Modifier.width(36.dp).height(4.dp).background(MaterialTheme.colorScheme.outline, RoundedCornerShape(2.dp)))
                }
            }
            val title: @Composable RowScope.() -> Unit = {
                val button = if (bars) Modifier.size(38.dp) else Modifier
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, content = header)
                // (closing apart from the tools)
                if (bars) Box(Modifier.padding(start = 6.dp).size(1.dp, 22.dp).background(MaterialTheme.colorScheme.outlineVariant))
                if (onCancel != null) {
                    IconButton(onClick = onCancel, modifier = button) { Icon(Icons.Filled.Close, "Close without keeping", tint = Color(0xFFE5534B)) }
                    IconButton(onClick = onClose, modifier = button) { Icon(Icons.Filled.Check, "Keep and close", tint = Color(0xFF43A653)) }
                } else IconButton(onClick = onClose, modifier = button) { Icon(Icons.Filled.Close, "Close") }
            }
            Column(Modifier.padding(bottom = 10.dp)) {
                if (bars) {
                    Column(
                        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(start = 8.dp, end = 8.dp, bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        handle()
                        MenuHead { MenuBar(content = title) }
                        subHeader?.invoke()
                    }
                    androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                } else Column(Modifier.padding(horizontal = 12.dp)) {
                    handle()
                    MenuHead { Row(verticalAlignment = Alignment.CenterVertically, content = title) }
                    subHeader?.invoke()
                }
                contentHeader?.let { MenuHead(Modifier.padding(top = 5.dp)) { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, content = it) } }
                val sc = scroll ?: rememberScrollState()
                val area = (if (height != null) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().heightIn(max = maxContentHeight)).padding(start = if (side != null) 0.dp else 12.dp, end = 12.dp, top = if (bars) 4.dp else 0.dp).then(swipe)
                val paged = Modifier.graphicsLayer {
                    translationX = slide.value * size.width * 0.45f
                    alpha = 1f - kotlin.math.abs(slide.value) * 0.85f
                }
                if (side == null && end == null) {
                    PackedColumn(area.then(paged).verticalScroll(sc), content = content)
                } else {
                    var wide by remember { mutableIntStateOf(0) }
                    androidx.compose.foundation.layout.Row(area.onSizeChanged { wide = it.width }) {
                    if (side != null) Box(Modifier.width(SIDE_STRIP).fillMaxHeight()) { side() }
                    PackedColumn(Modifier.weight(1f).then(paged).verticalScroll(sc).padding(start = if (side != null) 4.dp else 0.dp), content = content)
                    if (wide > 0) end?.invoke(with(LocalDensity.current) { wide.toDp() })
                    }
                }
            }
            // over the content's left margin, as tall as the panel (it never makes the panel taller)
            if (edge != null) Box(Modifier.layout { m, c ->
                val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(14.dp.roundToPx(), tall))
                layout(c.minWidth, c.minHeight) { p.place(0, 0) }
            }.then(edge)) {
                Box(Modifier.padding(top = 18.dp).width(1.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.7f)))
            }
        }
        }
    }
}
