package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * The angle (0° = right, 90° = down) from the middle of a dial to a finger ([dx], [dy]) dp away from it: near it in steps of 15°,
 * further out of 5°, far out to the degree. Counted from [zero]; within [min]..[max]: what is beyond them goes to the nearer end.
 */
internal fun pointedAngle(dx: Float, dy: Float, min: Float, max: Float, zero: Float = 0f): Float {
    val far = hypot(dx, dy)
    val step = if (far < 70f) 15f else if (far < 120f) 5f else 1f
    val a = Math.round(Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) / step) * step - zero
    for (k in listOf(a, a + 360f, a - 360f)) if (k in min..max) return k
    fun off(v: Float) = abs((a - v + 540f).mod(360f) - 180f)
    return if (off(min) <= off(max)) min else max
}

/**
 * The one control for a direction: an arrow on a dial that turns to where the finger is dragged, on and beyond the dial (the further out the
 * finer: [pointedAngle]). A tap opens the small menu (to type it, step by step), holding it the property panel, a double tap resets it.
 * As high as a box among boxes, otherwise a row with its name and value.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DirectionDial(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>, default: Float, onChange: (Float) -> Unit, onCommit: () -> Unit,
    format: String, propPath: String?, tint: Color? = null,
    /** Where its arrow points at 0 (0° = right, -90° = up). */
    zero: Float = 0f,
) {
    val c = MaterialTheme.colorScheme
    val host = LocalPropHost.current; val haptic = LocalHapticFeedback.current
    val change by rememberUpdatedState(onChange); val commit by rememberUpdatedState(onCommit); val limits by rememberUpdatedState(range); val cur by rememberUpdatedState(value)
    val own by rememberUpdatedState(default); val from0 by rememberUpdatedState(zero)
    val accent = tint ?: BoxKind.of(BubblePic.ANGLE, label).color
    val text = { v: Float -> format.format(v) }
    val shown = withOutput(propPath, value, text)
    var held by remember { mutableStateOf(false) }
    var small by remember { mutableStateOf(false) }; var big by remember { mutableStateOf(false) }
    val large by rememberUpdatedState({ if (propPath != null && host != null) host.open(propPath) else { big = true; small = true } })
    val linked = propPath != null && host?.linked(propPath) == true
    val marks = (if (propPath != null && host?.driven(propPath) == true) " ∿" else "") + (if (propPath != null && host?.input(propPath) == true) " 📌" else "") + if (linked) " ⛓" else ""
    val touch = Modifier.semantics {
        contentDescription = label; stateDescription = shown
        progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(minOf(range.start, value), maxOf(range.endInclusive, value)), range)
        setProgress { v -> change(v.coerceIn(limits)); commit(); true }
    }.pointerInput(Unit) {
        var lastTap = -1000L; var before = 0f
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val from = cur; val slop = viewConfiguration.touchSlop
            var seen = down.uptimeMillis
            // a tap, held, or dragged; one that moves right away is for the list under it, which scrolls
            while (true) {
                val ev = withTimeoutOrNull((down.uptimeMillis + viewConfiguration.longPressTimeoutMillis - seen).coerceAtLeast(1L)) { awaitPointerEvent() }
                if (ev == null) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress); large()
                    while (true) { val e = awaitPointerEvent(); e.changes.forEach { it.consume() }; if (e.changes.none { it.pressed }) break }
                    return@awaitEachGesture
                }
                val ch = ev.changes.firstOrNull { it.id == down.id }
                if (ch == null || ch.isConsumed) return@awaitEachGesture
                seen = ch.uptimeMillis
                if (!ch.pressed) {
                    ch.consume()
                    if (ch.uptimeMillis - lastTap < 350) { lastTap = -1000L; small = false; change(own); commit() } else { lastTap = ch.uptimeMillis; small = true }
                    return@awaitEachGesture
                }
                if ((ch.position - down.position).getDistance() < slop) continue
                if (ch.uptimeMillis - down.uptimeMillis < SLIDE_WAIT_MS) {
                    if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.id == down.id && it.isConsumed }) return@awaitEachGesture
                    continue
                }
                ch.consume(); break
            }
            held = true; before = from
            var took = 0L; var end = down.position
            while (true) {
                val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                took = ch.uptimeMillis - down.uptimeMillis; end = ch.position; val up = !ch.pressed; ch.consume()
                if (up) break
                val dx = (ch.position.x - size.width / 2f) / density; val dy = (ch.position.y - size.height / 2f) / density
                // (right over the middle it has no direction)
                if (hypot(dx, dy) < 6f) continue
                val to = pointedAngle(dx, dy, limits.start, limits.endInclusive, from0)
                if (to != before) { if (Math.round(to) % 45 == 0) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); before = to; change(to) }
            }
            held = false
            if (isFlick(took, (end - down.position).getDistance() / density)) change(from)
            commit()
        }
    }
    val dial: @Composable (Modifier) -> Unit = { m ->
        Canvas(m) {
            val r = size.minDimension / 2 - 1.5.dp.toPx(); val mid = center
            fun way(deg: Float) = Math.toRadians(deg.toDouble()).let { Offset(cos(it).toFloat(), sin(it).toFloat()) }
            drawCircle(lerp(c.surfaceContainerHighest, accent, 0.18f), r, mid)
            drawCircle(if (held) accent else c.outline, r, mid, style = Stroke(1.3.dp.toPx()))
            for (k in 0 until 8) { val u = way(k * 45f); drawLine(c.onSurfaceVariant.copy(alpha = 0.7f), mid + u * (r - (if (k % 2 == 0) 4.dp else 2.5.dp).toPx()), mid + u * r, 1.dp.toPx()) }
            val u = way(value + zero); val side = Offset(-u.y, u.x); val tip = mid + u * (r * 0.82f); val w = 2.4.dp.toPx(); val h = r * 0.36f
            val ink = lerp(accent, c.onSurface, 0.35f)
            drawLine(ink, mid - u * (r * 0.5f), tip, w, StrokeCap.Round)
            drawLine(ink, tip, tip - u * h + side * h * 0.8f, w, StrokeCap.Round); drawLine(ink, tip, tip - u * h - side * h * 0.8f, w, StrokeCap.Round)
        }
        if (held) Popup(remember { AbovePlace(0) }, properties = PopupProperties(focusable = false)) {
            Text(
                text(value), Modifier.clip(RoundedCornerShape(12.dp)).background(c.surfaceContainerHigh).border(1.dp, c.outlineVariant, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 6.dp),
                fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = c.onSurface,
            )
        }
        if (small) ValuePopup(label, value, range, default, text, format, propPath, onChange, onCommit, limited = true, accent = accent, large = big) { small = false; big = false }
    }
    val numbers = if (linked) c.tertiary else if (value != default) c.primary else c.onSurfaceVariant
    val name = Modifier.clip(RoundedCornerShape(6.dp)).combinedClickable(onClickLabel = "Small menu", onLongClickLabel = "Property panel", onLongClick = { large() }) { small = true }
    if (LocalBubbles.current && !LocalSqueezed.current) Column(Modifier.bubble(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.widthIn(max = 76.dp).fillMaxWidth().height(BUBBLE).then(touch), contentAlignment = Alignment.TopCenter) {
            dial(Modifier.size(35.dp))
            Text(shown, Modifier.align(Alignment.BottomCenter), fontSize = 10.5.sp, lineHeight = 12.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold, color = c.onSurface)
        }
        Text(
            label + marks, name.padding(vertical = 1.dp), fontSize = if (label.split(' ').maxOf { it.length } > 9) 8.sp else 10.sp, lineHeight = 11.sp, letterSpacing = 0.sp, maxLines = 2, textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, color = if (linked) c.tertiary else c.onSurfaceVariant,
        )
    } else Row(Modifier.packable().fillMaxWidth().padding(vertical = 1.dp).height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).then(touch), contentAlignment = Alignment.Center) { dial(Modifier.size(38.dp)) }
        Column(name.padding(horizontal = 6.dp).weight(1f)) {
            Text(label + marks, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(shown, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1, color = numbers, fontWeight = FontWeight.SemiBold)
        }
    }
}
