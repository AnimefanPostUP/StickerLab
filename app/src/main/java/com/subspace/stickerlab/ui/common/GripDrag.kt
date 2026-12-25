package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.abs

/**
 * A grip that moves with what it sizes. The finger's way is measured on the screen: Compose's drag
 * detectors measure it on the grip, so the grip's own moves are taken off it (the panel follows at
 * half the speed) and moves the grip kept up with are left out.
 * [onStart] and [onDrag] (px along [way]) are the newest ones given, also during a drag; [onEnd]
 * comes when the finger lifts, not when something else takes the drag over.
 */
@Composable
fun Modifier.gripDrag(way: Orientation, onStart: () -> Unit, onEnd: () -> Unit = {}, onDrag: (Float) -> Unit): Modifier {
    val start by rememberUpdatedState(onStart)
    val end by rememberUpdatedState(onEnd)
    val drag by rememberUpdatedState(onDrag)
    val at = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return onGloballyPositioned { at[0] = it }.pointerInput(way) {
        fun root(p: Offset) = at[0]?.takeIf { it.isAttached }?.localToRoot(p) ?: p
        fun along(p: Offset) = if (way == Orientation.Vertical) p.y else p.x
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val from = root(down.position)
            var last = along(from)
            var on = false
            while (true) {
                val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!ch.pressed) { if (on) { ch.consume(); end() }; break }
                if (ch.isConsumed) break
                val p = root(ch.position)
                if (!on) {
                    val d = p - from
                    val main = abs(along(d)); val cross = abs(d.x) + abs(d.y) - main
                    if (main <= viewConfiguration.touchSlop && cross <= viewConfiguration.touchSlop) continue
                    if (cross > main) break // the other way: not this grip's
                    on = true
                    last = along(p)
                    start()
                }
                ch.consume()
                val now = along(p)
                if (now != last) { drag(now - last); last = now }
            }
        }
    }
}
