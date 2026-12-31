package com.subspace.stickerlab.ui.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange

/** What a finger put on something that can be dragged inside a list wants. */
internal enum class Touch {
    /** It rested a moment and moves now: the drag is taken. */
    DRAG,
    /** It was lifted where it was (not consumed). */
    TAP,
    /** The list under it scrolls. */
    LEFT,
}

/** Waits as the boxes do ([SLIDE_WAIT_MS]): what moves right away is left to the list under it, so a finger that scrolls changes nothing. */
internal suspend fun AwaitPointerEventScope.restFirst(down: PointerInputChange): Touch {
    while (true) {
        val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
        if (ch == null || ch.isConsumed) return Touch.LEFT
        if (!ch.pressed) return Touch.TAP
        if ((ch.position - down.position).getDistance() < viewConfiguration.touchSlop) continue
        if (ch.uptimeMillis - down.uptimeMillis >= SLIDE_WAIT_MS) { ch.consume(); return Touch.DRAG }
        if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.id == down.id && it.isConsumed }) return Touch.LEFT
    }
}

/** Follows the finger of a taken drag until it is lifted. True: it was only a quick short swipe ([isFlick]), what it changed is to be undone. */
internal suspend fun AwaitPointerEventScope.dragOn(down: PointerInputChange, onMove: (Offset) -> Unit): Boolean {
    var last = down.position; var ms = 0L
    while (true) {
        val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
        ms = ch.uptimeMillis - down.uptimeMillis; ch.consume()
        if (!ch.pressed) break
        if (ch.position != ch.previousPosition) { last = ch.position; onMove(last) }
    }
    return isFlick(ms, (last - down.position).getDistance() / density)
}
