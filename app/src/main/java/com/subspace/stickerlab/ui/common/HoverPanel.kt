package com.subspace.stickerlab.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
    header: @Composable RowScope.() -> Unit,
    /** The content's scroll (to jump to a part of it from outside); null = its own. */
    scroll: androidx.compose.foundation.ScrollState? = null,
    /** A narrow strip left of the content (e.g. jump buttons), not scrolled with it. */
    side: (@Composable ColumnScope.() -> Unit)? = null,
    /**
     * Set = the panel confirms: ✓ in place of the ✕ closes with [onClose] (keep), an ✕ left of it
     * with this (throw away).
     */
    onCancel: (() -> Unit)? = null,
    /** A row under the header that does not scroll with the content (e.g. a search field). */
    subHeader: (@Composable () -> Unit)? = null,
    /** Set = a sideways swipe on the content calls this: +1 = to the next (swiped left), -1 = back. */
    onSwipe: ((Int) -> Unit)? = null,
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
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val closeDistance = with(LocalDensity.current) { 80.dp.toPx() }
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { it },
        exit = slideOutVertically { it },
        modifier = modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth().then(if (height != null) Modifier.height(height) else Modifier)
                .offset { IntOffset(0, drag.value.roundToInt()) }
                .draggable(
                    rememberDraggableState { d -> scope.launch { drag.snapTo((drag.value + d).coerceAtLeast(0f)) } },
                    Orientation.Vertical,
                    onDragStopped = {
                        if (drag.value > closeDistance) { onClose(); drag.snapTo(0f) } else drag.animateTo(0f)
                    },
                ),
        ) {
            Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 10.dp)) {
                // drag handle
                Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.width(36.dp).height(4.dp).background(MaterialTheme.colorScheme.outline, RoundedCornerShape(2.dp)))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, content = header)
                    if (onCancel != null) {
                        IconButton(onClick = onCancel) { Icon(Icons.Filled.Close, "Close without keeping") }
                        IconButton(onClick = onClose) { Icon(Icons.Filled.Check, "Keep and close", tint = MaterialTheme.colorScheme.primary) }
                    } else IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close") }
                }
                subHeader?.invoke()
                val sc = scroll ?: rememberScrollState()
                val area = (if (height != null) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().heightIn(max = maxContentHeight)).then(swipe)
                if (side == null) {
                    PackedColumn(area.verticalScroll(sc), content = content)
                } else androidx.compose.foundation.layout.Row(area) {
                    Column(
                        Modifier.width(40.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, content = side,
                    )
                    PackedColumn(Modifier.weight(1f).verticalScroll(sc).padding(start = 6.dp), content = content)
                }
            }
        }
    }
}
