package com.subspace.stickerlab.ui.home

import android.graphics.Bitmap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalHapticFeedback

/** Where dragged projects or a folder can be dropped: a folder, the top level (null), a new folder, or another [project] (both go into a new folder). */
data class DropTarget(val folder: String?, val newFolder: Boolean = false, val project: String? = null)

/** The projects being dragged on the home screen, the finger's position and what is under it. */
@Stable
class DragState {
    /** Dir names of the dragged projects; empty = no drag. */
    var ids by mutableStateOf<List<String>>(emptyList())
        private set
    var thumb by mutableStateOf<Bitmap?>(null)
        private set
    /** Finger position, in window coordinates. */
    var pointer by mutableStateOf(Offset.Zero)
        private set
    var hover by mutableStateOf<DropTarget?>(null)
        private set
    /** The folder being dragged, instead of projects. */
    var folder by mutableStateOf<String?>(null)
        private set
    val active get() = ids.isNotEmpty() || folder != null
    private var takes: (DropTarget) -> Boolean = { true }

    // several places can stand for the same target (folder tile + drop bar chip): keyed by slot
    private val targets = HashMap<String, Pair<DropTarget?, Rect>>()

    fun register(slot: String, target: DropTarget?, bounds: Rect) { targets[slot] = target to bounds }
    fun unregister(slot: String) { targets.remove(slot) }

    /** [takes]: whether the dragged can go there. */
    fun start(ids: List<String>, thumb: Bitmap?, folder: String? = null, takes: (DropTarget) -> Boolean = { true }) {
        this.ids = ids; this.thumb = thumb; this.folder = folder; this.takes = takes; hover = null
    }

    fun moveTo(p: Offset) {
        pointer = p
        // (the bar lies over the tiles, its buttons over the bar)
        hover = targets.entries.filter { it.value.second.contains(p) }
            .minByOrNull { (slot, _) -> if (slot == BAR) 1 else if (slot.startsWith("bar:")) 0 else 2 }?.value?.first?.takeIf(takes)
    }

    fun end() { ids = emptyList(); thumb = null; folder = null; hover = null }

    companion object { const val BAR = "bar" }
}

/** Makes this element a drop target for [state] ([target] null: nothing can be dropped there; its bounds are tracked while it is shown). */
fun Modifier.dropTarget(state: DragState, slot: String, target: DropTarget?): Modifier = composed {
    DisposableEffect(slot) { onDispose { state.unregister(slot) } }
    onGloballyPositioned { state.register(slot, target, it.boundsInWindow()) }
}

/**
 * Held long enough = [onLongPress] (right away, while the finger is still down). Then: release
 * without moving = [onRelease]; move = drag ([onDragStart], [onDrag] with the finger in window
 * coordinates), release = [onDrop]. A drag that is cut off (e.g. the element leaves the screen)
 * ends with [onCancel]. Place it after `clickable`: it consumes the gesture after the long
 * press, so no click follows.
 */
fun Modifier.longPressDrag(
    key: Any,
    onLongPress: () -> Unit,
    onRelease: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDrop: () -> Unit,
    onCancel: () -> Unit,
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val origin = remember { mutableStateOf(Offset.Zero) }
    val longPress by rememberUpdatedState(onLongPress)
    val release by rememberUpdatedState(onRelease)
    val start by rememberUpdatedState(onDragStart)
    val drag by rememberUpdatedState(onDrag)
    val drop by rememberUpdatedState(onDrop)
    val cancel by rememberUpdatedState(onCancel)
    onGloballyPositioned { origin.value = it.positionInWindow() }
        .pointerInput(key) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val lp = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                lp.consume()
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                longPress()
                var moved = false
                var released = false
                var total = Offset.Zero
                try {
                    while (true) {
                        val ch = awaitPointerEvent().changes.firstOrNull { it.id == lp.id } ?: break
                        if (!ch.pressed) { ch.consume(); released = true; break }
                        total += ch.positionChange()
                        ch.consume()
                        if (!moved && total.getDistance() > viewConfiguration.touchSlop) { moved = true; start() }
                        if (moved) drag(origin.value + ch.position)
                    }
                } finally {
                    when {
                        moved && released -> drop()
                        moved -> cancel()
                        released -> release()
                    }
                }
            }
        }
}
