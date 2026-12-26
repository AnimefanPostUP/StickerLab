package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * The option of a half round menu (opening downwards, [n] options from left to right) in the direction
 * ([dx], [dy]) from its middle; -1 = none: nearer than [dead], or pointing up. How far does not matter.
 */
fun halfRoundPick(dx: Float, dy: Float, n: Int, dead: Float): Int {
    if (n <= 0 || hypot(dx, dy) < dead) return -1
    var a = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
    // a little above the ends still counts as them
    if (a < 0) a = when { a > -SLACK -> 0.0; a < SLACK - 180 -> 180.0; else -> return -1 }
    return ((180 - a) / 180 * n).toInt().coerceIn(0, n - 1)
}

private const val SLACK = 25.0
private val INNER = 30.dp
private val OUTER = 108.dp

/**
 * A button with a half round menu: a tap is [onClick]; held (or dragged off right away) its [options]
 * (name, icon) fan out below it, the finger's direction lights one up and letting go takes it
 * ([onPick]). Let go on the button, or above it: nothing. [current] = the option marked as in use.
 */
@Composable
fun HalfRoundMenuButton(
    options: List<Pair<String, ImageVector>>, current: Int, enabled: Boolean, label: String,
    onClick: () -> Unit, onPick: (Int) -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    var aim by remember { mutableIntStateOf(-1) }
    val click by rememberUpdatedState(onClick)
    val pick by rememberUpdatedState(onPick)
    val count by rememberUpdatedState(options.size)
    val haptic = LocalHapticFeedback.current
    Box(
        modifier
            .semantics { role = Role.Button; if (enabled) onClick(label) { click(); true } else disabled() }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val middle = Offset(size.width / 2f, size.height / 2f)
                    try {
                        // null = held still for long enough; true = let go (a tap), false = dragged off or lost
                        val tapped = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            var r: Boolean? = null
                            while (r == null) {
                                val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                                r = if (ch == null) false else if (!ch.pressed) { ch.consume(); true }
                                else if ((ch.position - down.position).getDistance() > viewConfiguration.touchSlop) false else null
                            }
                            r
                        }
                        if (tapped == true) { click(); return@awaitEachGesture }
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        aim = -1; open = true
                        while (true) {
                            val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            val d = ch.position - middle
                            val at = halfRoundPick(d.x, d.y, count, INNER.toPx())
                            ch.consume()
                            if (!ch.pressed) { if (at >= 0) pick(at); break }
                            if (at != aim) {
                                aim = at
                                if (at >= 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    } finally { open = false }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        content()
        if (open) Popup(BelowMiddle, properties = PopupProperties(focusable = false, clippingEnabled = false)) { Fan(options, current, aim) }
    }
}

/** The menu's flat side centered on the button's middle, kept inside the window sideways. */
private object BelowMiddle : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset =
        IntOffset((anchorBounds.center.x - popupContentSize.width / 2).coerceIn(0, maxOf(0, windowSize.width - popupContentSize.width)), anchorBounds.center.y)
}

@Composable
private fun Fan(options: List<Pair<String, ImageVector>>, current: Int, aim: Int) {
    val c = MaterialTheme.colorScheme
    val step = 180f / options.size
    Box(Modifier.size(OUTER * 2, OUTER)) {
        Canvas(Modifier.fillMaxSize()) {
            val mid = (INNER + OUTER).toPx() / 2
            val wide = (OUTER - INNER).toPx()
            options.indices.forEach { i ->
                // (canvas angles: clockwise from the right, so the left end is 180)
                val from = 180f - step * (i + 1)
                drawArc(
                    if (i == aim) c.primary else c.surfaceContainerHighest.copy(alpha = 0.96f), from + 0.7f, step - 1.4f, false,
                    Offset(size.width / 2 - mid, -mid), Size(2 * mid, 2 * mid), style = Stroke(wide),
                )
                // in use: a line along its outer edge
                if (i == current) (OUTER.toPx() - 2.dp.toPx()).let { r ->
                    drawArc(if (i == aim) c.onPrimary else c.primary, from + 3f, step - 6f, false, Offset(size.width / 2 - r, -r), Size(2 * r, 2 * r), style = Stroke(3.dp.toPx()))
                }
            }
        }
        options.forEachIndexed { i, (name, icon) ->
            val a = (180f - step * (i + 0.5f)) * PI.toFloat() / 180f
            val r = 72.dp
            val tint = if (i == aim) c.onPrimary else c.onSurface
            Column(
                Modifier.offset(OUTER + r * cos(a) - 24.dp, r * sin(a) - 16.dp).size(48.dp, 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(icon, name, Modifier.size(20.dp), tint = tint)
                Text(name, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1, color = tint)
            }
        }
    }
}
