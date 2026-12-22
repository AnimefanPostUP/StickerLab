package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import kotlin.math.abs

/** How much further along the slider than across it a finger must have gone to move it. */
private const val ALONG = 1.5f

/** What a finger that went [d] from where it came down does to a slider: true = moves it, false = swipes across it (never does), null = not clear yet. */
internal fun sliderIntent(d: Offset, horizontal: Boolean, slop: Float, acrossSlop: Float): Boolean? {
    val along = abs(if (horizontal) d.x else d.y); val across = abs(if (horizontal) d.y else d.x)
    return when {
        along >= slop && along >= across * ALONG -> true
        across >= acrossSlop && across > along -> false
        else -> null
    }
}

/** Waits until the finger [down] goes along the slider ([slop] px): that move; null = it swiped across, was let go or something else took it. */
internal suspend fun AwaitPointerEventScope.awaitSliderDrag(down: PointerInputChange, horizontal: Boolean, slop: Float = viewConfiguration.touchSlop): PointerInputChange? {
    while (true) {
        val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return null
        if (!ch.pressed || ch.isConsumed) return null
        when (sliderIntent(ch.position - down.position, horizontal, slop, viewConfiguration.touchSlop)) {
            true -> { ch.consume(); return ch }
            false -> return null
            null -> {}
        }
    }
}

/** Drags along a horizontal slider; a swipe across it is left to what is around it (a list scrolls). */
internal suspend fun PointerInputScope.detectSliderDrags(onStart: (Offset) -> Unit, onEnd: () -> Unit, onDrag: (PointerInputChange, Float) -> Unit) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val first = awaitSliderDrag(down, true) ?: return@awaitEachGesture
    onStart(first.position)
    drag(down.id) { val dx = it.positionChange().x; it.consume(); onDrag(it, dx) }
    onEnd()
}
