package com.subspace.stickerlab.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Draws in the box left by the insets, in its own coordinates. */
private inline fun DrawScope.within(start: Dp, end: Dp, vertical: Dp, draw: DrawScope.(Size) -> Unit) {
    val box = Size(size.width - (start + end).toPx(), size.height - vertical.toPx() * 2f)
    if (box.width > 0f && box.height > 0f) translate(start.toPx(), vertical.toPx()) { draw(box) }
}

/**
 * The look of something held and dragged ([on]), one for all lists: a strong outline in the main
 * color with a glow around it, and a filled back, so what it passes over does not show through. The
 * thing itself is [shape], [start] / [end] / [vertical] inside this modifier's bounds.
 */
@Composable
fun Modifier.grabbed(on: Boolean, shape: Shape, start: Dp = 0.dp, end: Dp = 0.dp, vertical: Dp = 0.dp): Modifier {
    val a by animateFloatAsState(if (on) 1f else 0f, tween(120), label = "grabbed")
    val ink = MaterialTheme.colorScheme.primary
    val back = MaterialTheme.colorScheme.surfaceContainerHighest
    if (!on && a == 0f) return this
    return drawWithContent {
        within(start, end, vertical) { drawOutline(shape.createOutline(it, layoutDirection, this), back, alpha = a) }
        drawContent()
        within(start, end, vertical) {
            val o = shape.createOutline(it, layoutDirection, this)
            drawOutline(o, ink, alpha = 0.10f * a)
            drawOutline(o, ink, alpha = 0.18f * a, style = Stroke(12.dp.toPx()))
            drawOutline(o, ink, alpha = 0.30f * a, style = Stroke(7.dp.toPx()))
            drawOutline(o, ink, alpha = a, style = Stroke(2.5.dp.toPx()))
        }
    }
}

/** The place a dragged thing goes when let go now: a dashed outline (put it before the thing's own shift). */
@Composable
fun Modifier.dropSlot(shape: Shape, vertical: Dp = 0.dp): Modifier {
    val ink = MaterialTheme.colorScheme.primary
    return drawBehind {
        within(0.dp, 0.dp, vertical) {
            val o = shape.createOutline(it, layoutDirection, this)
            drawOutline(o, ink, alpha = 0.10f)
            drawOutline(o, ink, alpha = 0.7f, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
        }
    }
}
