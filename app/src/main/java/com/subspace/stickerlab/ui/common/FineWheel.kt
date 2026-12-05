package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos

/**
 * A jog wheel for fine adjusting: dragging it across its whole width changes the value by
 * [share] of [span] (a slider of the same width would move it by all of it), so by default a
 * tenth of a slider's way. [onChange] gets the new value while dragging (live), [onDone] at the end.
 * The ridges turn with the finger, like the edge of a wheel seen from the front.
 */
@Composable
fun FineWheel(
    value: Float,
    span: Float,
    onChange: (Float) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    share: Float = 0.1f,
    range: ClosedFloatingPointRange<Float>? = null,
) {
    val change by rememberUpdatedState(onChange)
    val done by rememberUpdatedState(onDone)
    val current by rememberUpdatedState(value)
    // the value without rounding while dragging (an integer variable steps once enough has gathered)
    var exact by remember { mutableFloatStateOf(value) }
    var turn by remember { mutableFloatStateOf(0f) }
    val ridge = MaterialTheme.colorScheme.onSecondaryContainer
    val face = MaterialTheme.colorScheme.secondaryContainer
    Canvas(
        modifier.fillMaxWidth().height(30.dp).clip(RoundedCornerShape(8.dp))
            .pointerInput(span, share, range) {
                detectHorizontalDragGestures(
                    onDragStart = { exact = current },
                    onDragEnd = { done() },
                    onDragCancel = { done() },
                ) { ch, dx ->
                    ch.consume()
                    turn += dx
                    var v = exact + dx / size.width.coerceAtLeast(1) * span * share
                    if (range != null) v = v.coerceIn(range.start, range.endInclusive)
                    exact = v
                    change(v)
                }
            },
    ) {
        drawRoundRect(face, cornerRadius = CornerRadius(8.dp.toPx()))
        // ridges on a turning drum: dense and dim at the edges, wide in the middle
        val gap = 9.dp.toPx()
        val r = size.width / 2
        val shift = turn % gap
        var a = -r - gap + shift
        while (a < r + gap) {
            val k = (a / r).coerceIn(-1f, 1f)
            // seen from the front: x = r·sin(θ), θ taken linearly from the drag
            val x = r + r * kotlin.math.sin(k * PI.toFloat() / 2)
            val light = cos(k * PI.toFloat() / 2)
            drawLine(
                ridge.copy(alpha = 0.15f + 0.55f * light), Offset(x, size.height * 0.22f), Offset(x, size.height * 0.78f),
                strokeWidth = (1.dp.toPx() + 1.5.dp.toPx() * light),
            )
            a += gap
        }
        // shading toward the ends, and the center mark
        drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.25f))))
        drawLine(ridge, Offset(r, 2.dp.toPx()), Offset(r, size.height - 2.dp.toPx()), strokeWidth = 2.dp.toPx())
    }
}
