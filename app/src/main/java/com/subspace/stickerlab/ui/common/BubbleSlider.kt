package com.subspace.stickerlab.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlinx.coroutines.launch

/** Here [CompactSlider]s are bubbles ([BubbleSlider]) and switches picture buttons: inside the settings of an effect or motion card ([SettingBundles]), with [SliderLook.bubbles]. */
val LocalBubbles = compositionLocalOf { false }

/** The other values of the same effect by their keys: a bubble's picture shows some of them too (the distance: which way). */
val LocalBubbleValue = compositionLocalOf<(String) -> Float?> { { null } }

/** The effect's color in its bubbles' pictures; null = each value's own. */
val LocalBubbleInk = compositionLocalOf<Color?> { null }

/** The effect's angle is where its light comes from. */
val LocalBubbleSun = compositionLocalOf { false }

/** How much of a row a bubble takes (1 = one bubble). */
internal class BubbleData(val units: Float)

/** Marks an item that a [PackedColumn] puts beside other bubbles; [units]: its share of the row. */
internal fun Modifier.bubble(units: Float = 1f): Modifier = this.then(BubbleModifier(units))

private data class BubbleModifier(val units: Float) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = BubbleData(units)
}

/** How far a finger goes for the whole range of a bubble's value; fine: ten times as far. */
private val BUBBLE_RUN = 270.dp
private const val FINE = 0.1f
/** So long a finger rests on a bubble before it slides up and down: a quicker swipe scrolls the menu. */
private const val BUBBLE_HOLD_MS = 120L

/** The least step of a number written as [format] in a range [span] wide: as fine as it is shown, but at least 200 steps. */
internal fun bubbleStep(format: String, span: Float, whole: Boolean): Float {
    if (whole) return 1f
    val digits = Regex("%\\.(\\d)f").find(format)?.groupValues?.get(1)?.toInt() ?: return span / 200f
    val q = 10f.pow(-digits)
    return if (span > 0f && span / q < 20f) span / 200f else q
}

/** Which way a drag is taken after it went lately [fast] px along the quick way and [slow] px across: null (at its start) = the longer one; later the other has to win clearly. */
internal fun bubbleFine(now: Boolean?, fast: Float, slow: Float): Boolean = when (now) {
    null -> slow > fast
    true -> !(fast > 2.2f * slow && fast > 8f)
    false -> slow > 2.2f * fast && slow > 8f
}

/** A number as it stands in the disc: without a unit in words (it is in the strip), what a curve makes of it on a line of its own. */
internal fun inDisc(text: String): String = text.replace(Regex("(?<=\\d) (loops?|frames?|px|dp|s|x)\\b"), "").replace(" (", "\n(")

private enum class Strip { FAST, FINE, PINNED }

/**
 * A slider as a bubble with the number inside and the name under it: slid sideways (upright screen) for
 * quick changes, up and down for fine ones; on a wide screen the other way round. It fills from the bottom
 * and is a small picture of what the value does ([BubblePic]). A double tap resets it; the name: a tap for
 * single steps, reset and the property panel, held to type a number.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BubbleSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>, default: Float, onChange: (Float) -> Unit, onCommit: () -> Unit,
    text: (Float) -> String, format: String, accent: Color, propPath: String?, free: Boolean, limited: Boolean, whole: Boolean,
    modifier: Modifier = Modifier, pic: BubblePic = remember(label, format) { bubblePicOf(label, format) },
) {
    val c = MaterialTheme.colorScheme
    val host = LocalPropHost.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val port = LocalConfiguration.current.let { it.screenHeightDp >= it.screenWidthDp }
    val span = range.endInclusive - range.start
    val step = bubbleStep(format, span, whole)
    val zero = if (range.start < 0f && range.endInclusive > 0f) -range.start / span else 0f
    val t = if (span > 0f) ((value - range.start) / span).coerceIn(0f, 1f) else 0f
    val cur by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    val commit by rememberUpdatedState(onCommit)
    val rangeNow by rememberUpdatedState(range)
    val portNow by rememberUpdatedState(port)
    val freeNow by rememberUpdatedState(free)
    val limitedNow by rememberUpdatedState(limited)
    val stepNow by rememberUpdatedState(step)
    val defaultNow by rememberUpdatedState(default)
    var strip by remember { mutableStateOf<Strip?>(null) }
    var typing by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(false) }
    var pull by remember { mutableStateOf(Offset.Zero) }
    val lean = remember { Animatable(0f) }
    // what moves by itself (turns, up and down) does so while it is held and a moment longer
    var time by remember { mutableFloatStateOf(0f) }
    val moves = pic == BubblePic.TURNS || pic == BubblePic.SHRINKS
    if (moves) LaunchedEffect(value, held) {
        val from = withFrameNanos { it }; var last = from
        while (true) { val now = withFrameNanos { it }; time += (now - last) / 1e9f; last = now; if (!held && now - from > 2_000_000_000L) break }
    }
    val angle = LocalBubbleValue.current("angle")
    val ink = LocalBubbleInk.current ?: lerp(accent, c.onSurface, 0.15f)
    val sun = LocalBubbleSun.current
    val shown = withOutput(propPath, value, text)
    val measurer = rememberTextMeasurer(16)
    val isLinked = propPath != null && host?.linked(propPath) == true
    val marks = (if (propPath != null && host?.driven(propPath) == true) " ∿" else "") + (if (propPath != null && host?.input(propPath) == true) " 📌" else "") + (if (free) " ⇢" else "") + if (isLinked) " ⛓" else ""
    val numberColor = when {
        value < range.start - 1e-4f || value > range.endInclusive + 1e-4f -> c.error
        isLinked -> c.tertiary
        else -> c.onSurface
    }
    Column(modifier.zIndex(if (held) 1f else 0f), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(BUBBLE).semantics {
                contentDescription = label; stateDescription = shown
                progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(minOf(range.start, value), maxOf(range.endInclusive, value)), range)
                setProgress { v -> change(v.coerceIn(rangeNow)); commit(); true }
            }.pointerInput(Unit) {
                var lastTap = -1000L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slop = viewConfiguration.touchSlop
                    var pos = down.position
                    var ready = false
                    // already on its way when that time was over: a slow swipe, no rest
                    var swept = false
                    // until it is clear what the finger wants: a tap, a slide, or to scroll what is around
                    while (true) {
                        val e = if (ready || swept) awaitPointerEvent() else withTimeoutOrNull(BUBBLE_HOLD_MS) { awaitPointerEvent() }
                        if (e == null) { ready = true; held = true; continue }
                        val ch = e.changes.firstOrNull { it.id == down.id }
                        if (ch == null || ch.isConsumed) { held = false; return@awaitEachGesture }
                        if (!ch.pressed) {
                            held = false
                            if (ch.uptimeMillis - lastTap < 350) { lastTap = -1000L; ch.consume(); change(defaultNow); commit() } else lastTap = ch.uptimeMillis
                            return@awaitEachGesture
                        }
                        val g = ch.position - down.position
                        if (!ready && !swept && ch.uptimeMillis - down.uptimeMillis >= BUBBLE_HOLD_MS) { if (hypot(g.x, g.y) < slop / 3) { ready = true; held = true } else swept = true }
                        if (hypot(g.x, g.y) < slop) continue
                        if (abs(g.y) > abs(g.x) && !ready) { held = false; return@awaitEachGesture }
                        ch.consume(); pos = ch.position; break
                    }
                    held = true
                    val run = BUBBLE_RUN.toPx()
                    var raw = cur
                    val r = rangeNow
                    val width = r.endInclusive - r.start
                    val rate = freeRate(cur, r.freeLeast())
                    val lo = minOf(r.start, cur); val hi = maxOf(r.endInclusive, cur)
                    val g0 = pos - down.position
                    var ax = abs(g0.x); var ay = abs(g0.y)
                    var fine = bubbleFine(null, if (portNow) ax else ay, if (portNow) ay else ax)
                    strip = if (fine) Strip.FINE else Strip.FAST
                    while (true) {
                        val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) { ch.consume(); break }
                        val d = ch.position - pos; pos = ch.position; ch.consume()
                        // the way the finger went lately decides
                        ax = ax * 0.86f + abs(d.x); ay = ay * 0.86f + abs(d.y)
                        fine = bubbleFine(fine, if (portNow) ax else ay, if (portNow) ay else ax)
                        strip = if (fine) Strip.FINE else Strip.FAST
                        val by = (if (fine == portNow) -d.y else d.x) * if (fine) FINE else 1f
                        val was = raw
                        if (freeNow) { raw += freeStep(rate, by, run.toInt()); if (limitedNow) raw = raw.coerceIn(lo, hi); change(freeTidy(raw, rate)) }
                        else {
                            raw = (raw + by / run * width).coerceIn(lo, hi)
                            if (raw != was && (raw == lo || raw == hi)) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            change((Math.round((raw / stepNow).toDouble()) * stepNow.toDouble()).toFloat().coerceIn(lo, hi))
                        }
                        val g = pos - down.position; val far = 28.dp.toPx()
                        pull = Offset(g.x.coerceIn(-far, far), g.y.coerceIn(-far, far) * 0.6f)
                        val kick = (d.x + d.y * 0.4f) / density * 9f
                        scope.launch { lean.animateTo(0f, spring(dampingRatio = 0.25f, stiffness = 210f), (lean.velocity + kick).coerceIn(-240f, 240f)) }
                    }
                    held = false; pull = Offset.Zero; strip = null
                    commit()
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize().graphicsLayer {
                val k = if (held) 1.12f else 1f
                scaleX = k; scaleY = k; translationX = pull.x; translationY = pull.y
            }) {
                val moment = time
                val look = BubbleLook(t, value, zero, whole, if (pic == BubblePic.ANGLE) value else angle ?: 40f, moment, if (moves && moment > 0f) (1f - kotlin.math.cos(moment * 3f)) / 2f else 0.8f, sun)
                drawBubble(pic, look, accent, ink, c.surfaceContainerLowest, lean.value.coerceIn(-17f, 17f))
                // the number: as large as the disc lets it (what a curve makes of it under it)
                val spot = bubbleSpot(pic, look); val s = size.minDimension / 100f
                val m = measurer.measure(inDisc(shown), androidx.compose.ui.text.TextStyle(color = numberColor, fontSize = 13.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
                val fit = minOf(1f, spot.r * 1.78f * s / m.size.width, spot.r * 1.6f * s / m.size.height)
                val at = Offset(spot.x * s, spot.y * s)
                drawContext.canvas.save()
                drawContext.transform.translate(at.x, at.y); drawContext.transform.scale(fit, fit, Offset.Zero)
                drawText(m, topLeft = Offset(-m.size.width / 2f, -m.size.height / 2f), shadow = androidx.compose.ui.graphics.Shadow(c.surfaceContainerLowest, Offset.Zero, 5f))
                drawContext.canvas.restore()
            }
            strip?.let { s ->
                Popup(
                    remember { AbovePlace() }, onDismissRequest = { if (strip == Strip.PINNED) strip = null },
                    properties = PopupProperties(focusable = s == Strip.PINNED),
                ) {
                    ValueStrip(label, value, text(value), t, zero, if (span > 0f) ((default - range.start) / span).coerceIn(0f, 1f) else 0f, step, range, accent, s, port) {
                        fun bump(n: Int) { change((Math.round((value / step).toDouble()) * step.toDouble() + n * step).toFloat().let { if (limited) it.coerceIn(minOf(range.start, value), maxOf(range.endInclusive, value)) else it }); commit() }
                        StripButton(Icons.Filled.Remove, "One step less") { bump(-1) }
                        StripButton(Icons.Filled.Add, "One step more") { bump(1) }
                        StripButton(Icons.Filled.RestartAlt, "Reset $label") { change(default); commit() }
                        StripButton(Icons.Filled.Keyboard, "Type a number") { strip = null; typing = true }
                        if (propPath != null && host != null) {
                            if (format.contains("°") && pic != BubblePic.HUE) StripButton(Icons.Filled.RotateRight, "Rotation panel") { strip = null; host.rotate(propPath) }
                            StripButton(Icons.Filled.MoreHoriz, "Property panel: copy, paste, link, range") { strip = null; host.open(propPath) }
                        }
                    }
                }
            }
        }
        val name = remember(label) { bubbleName(label) }
        Text(
            // (one long word: smaller, instead of broken)
            name + marks, fontSize = if (name.split(' ').any { it.length > 9 }) 9.sp else 10.5.sp, lineHeight = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            fontWeight = if (value != default) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isLinked) c.tertiary else if (value != default) c.primary else c.onSurfaceVariant,
            modifier = Modifier.clip(RoundedCornerShape(6.dp))
                .combinedClickable(onClickLabel = "Steps, reset and more", onLongClickLabel = "Type a number", onLongClick = { typing = true }) { strip = Strip.PINNED }
                .padding(horizontal = 1.dp, vertical = 3.dp),
        )
    }
    if (typing) NumberEntryDialog(label, value, recommended = range) { v -> typing = false; if (v != null) { change(v); commit() } }
}

/** A bubble's picture is so large. */
internal val BUBBLE = 56.dp

@Composable
private fun StripButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(width = 40.dp, height = 36.dp).clip(RoundedCornerShape(10.dp)).background(c.surfaceContainerHighest).combinedClickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(19.dp), tint = c.onSurface) }
}

/** What shows over a bubble while it is held: the number large, and a rail (quick) or a ruler (fine); opened by its name: [buttons] too. */
@Composable
private fun ValueStrip(
    label: String, value: Float, text: String, t: Float, zero: Float, defaultT: Float, step: Float, range: ClosedFloatingPointRange<Float>,
    accent: Color, kind: Strip, port: Boolean, buttons: @Composable () -> Unit,
) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(14.dp)
    val mark = Color(0xFFFFD35C)
    Column(Modifier.width(288.dp).clip(shape).background(c.surfaceContainerHigh).border(1.dp, c.outlineVariant, shape).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, Modifier.weight(1f), fontSize = 12.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = c.onSurfaceVariant)
            Text(text, fontSize = 22.sp, lineHeight = 24.sp, maxLines = 1, fontWeight = FontWeight.Bold, color = c.onSurface)
            if (kind != Strip.PINNED) Text(
                (if ((kind == Strip.FINE) == port) "↕" else "↔") + if (kind == Strip.FINE) " Fine" else " Fast",
                Modifier.width(48.dp), fontSize = 12.sp, textAlign = TextAlign.End, color = if (kind == Strip.FINE) mark else c.primary,
            )
        }
        Canvas(Modifier.fillMaxWidth().padding(top = 5.dp).height(24.dp)) {
            val d = density; val w = size.width; val y = size.height / 2
            if (kind == Strip.FINE) {
                // a ruler, larger, that runs under a fixed mark
                val px = 8f * d; val at = value / step
                val n = (w / 2 / px).toInt() + 1; val k0 = floor(at).toLong()
                for (k in k0 - n..k0 + n + 1) {
                    val v = k * step
                    if (v < range.start - step * 0.01f || v > range.endInclusive + step * 0.01f) continue
                    val x = w / 2 + (k - at) * px; val ten = k % 10L == 0L
                    drawLine(if (ten) c.onSurface else c.outline, Offset(x, if (ten) 3f * d else 10f * d), Offset(x, 21f * d), (if (ten) 2f else 1f) * d)
                }
                drawLine(mark, Offset(w / 2, 0f), Offset(w / 2, size.height), 3f * d, StrokeCap.Round)
            } else {
                fun x(q: Float) = 8f * d + (w - 16f * d) * q
                drawLine(c.outlineVariant, Offset(x(0f), y), Offset(x(1f), y), 6f * d, StrokeCap.Round)
                drawLine(accent, Offset(x(zero), y), Offset(x(t), y), 6f * d, StrokeCap.Round)
                drawRoundRect(c.outline, Offset(x(defaultT) - d, 2f * d), Size(2f * d, 20f * d), CornerRadius(d))
                drawCircle(Color.White, 7.5f * d, Offset(x(t), y))
            }
        }
        if (kind == Strip.PINNED) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) { buttons() }
    }
}

/** Over what opened it, below it where there is no room; never past the window's sides. */
private class AbovePlace : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val gap = anchorBounds.height / 3
        val x = (anchorBounds.left + anchorBounds.width / 2 - popupContentSize.width / 2).coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val y = anchorBounds.top - gap - popupContentSize.height
        return IntOffset(x, if (y >= 0) y else anchorBounds.bottom + gap)
    }
}
