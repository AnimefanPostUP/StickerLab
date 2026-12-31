package com.subspace.stickerlab.ui.common

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Keyboard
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
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ParentDataModifier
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
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.launch
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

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

/** How far a finger goes up for the whole range of a bubble's value, and sideways, where it is set finely. */
private val BUBBLE_RUN = 200.dp
private val BUBBLE_FINE_RUN = 2700.dp

/** The colors of a range's lower and upper limit, as in the property panel. */
internal val LIMIT_LOW = Color(0xFF43B04A)
internal val LIMIT_HIGH = Color(0xFFF2C230)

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

/** So long a finger rests on a box before the box follows it. */
internal const val SLIDE_WAIT_MS = 66L

/** A touch of [ms] over [dp] is a swipe that went over a box, not a change of its value. */
internal fun isFlick(ms: Long, dp: Float): Boolean = ms < 280 && dp < 90f

private enum class Strip { FAST, FINE, PINNED }

/** The shape of a box that is a slider, and of what stands beside such boxes. */
internal val BOX_SHAPE = RoundedCornerShape(8.dp)

/** The ground of such a box: dark, with some of its [accent] in it. */
@Composable
internal fun boxGround(accent: Color): Color = lerp(lerp(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.colorScheme.surfaceContainerHighest, 0.45f), accent, 0.14f)

/**
 * A slider as a small box ("bubble" in code) with the name under it: slid up and down for quick changes, sideways for fine
 * ones. Its background fills from the bottom; in front of it are the number and a picture that acts out what the value does ([BubblePic]). A double tap resets it; the name: a tap for
 * single steps, reset and the property panel, held to type a number.
 */
@OptIn(ExperimentalFoundationApi::class)
/** The slider in here is a height counted from the top ([com.subspace.stickerlab.data.ParamSpec.fromTop]). */
internal val LocalFromTop = androidx.compose.runtime.compositionLocalOf { false }

@Composable
internal fun BubbleSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>, default: Float, onChange: (Float) -> Unit, onCommit: () -> Unit,
    text: (Float) -> String, format: String, accent: Color, propPath: String?, free: Boolean, limited: Boolean, whole: Boolean,
    modifier: Modifier = Modifier, pic: BubblePic = remember(label, format, whole) { bubblePicOf(label, format, whole) },
    down: Boolean = LocalFromTop.current,
) {
    val c = MaterialTheme.colorScheme
    val host = LocalPropHost.current
    val haptic = LocalHapticFeedback.current
    val span = range.endInclusive - range.start
    val step = bubbleStep(format, span, whole)
    val zero = if (range.start < 0f && range.endInclusive > 0f) -range.start / span else 0f
    val t = if (span > 0f) ((value - range.start) / span).coerceIn(0f, 1f) else 0f
    // how high it stands in the box: what is counted from the top stands the other way round
    val high = if (down) 1f - t else t; val zeroHigh = if (down && zero > 0f) 1f - zero else zero
    val downNow by rememberUpdatedState(down)
    val cur by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    val commit by rememberUpdatedState(onCommit)
    val rangeNow by rememberUpdatedState(range)
    val freeNow by rememberUpdatedState(free)
    val limitedNow by rememberUpdatedState(limited)
    val stepNow by rememberUpdatedState(step)
    val defaultNow by rememberUpdatedState(default)
    var strip by remember { mutableStateOf<Strip?>(null) }
    var held by remember { mutableStateOf(false) }
    // held without sliding: its property panel; one tap: the small menu (once it is clear that no second one follows, which puts it back)
    var big by remember { mutableStateOf(false) }
    val large by rememberUpdatedState({ if (propPath != null && host != null) host.open(propPath) else { big = true; strip = Strip.PINNED } })
    val scope = androidx.compose.runtime.rememberCoroutineScope(); val tapped = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    // how far the finger went up over the bubble: what stands there makes way, and stays there for the drag
    var lift by remember { mutableFloatStateOf(0f) }
    var pull by remember { mutableStateOf(Offset.Zero) }
    // the picture swings after the value
    val swing by animateFloatAsState(high, spring(dampingRatio = 0.45f, stiffness = 380f), label = "box")
    // what moves by itself (turns, up and down) does so while it is held and a moment longer
    var time by remember { mutableFloatStateOf(0f) }
    val moves = pic == BubblePic.TURNS || pic == BubblePic.SHRINKS || pic == BubblePic.SPREAD || pic == BubblePic.SPAN || pic == BubblePic.REST
    if (moves) LaunchedEffect(value, held) {
        val from = withFrameNanos { it }; var last = from
        while (true) { val now = withFrameNanos { it }; time += (now - last) / 1e9f; last = now; if (!held && now - from > 2_000_000_000L) break }
    }
    val angle = LocalBubbleValue.current("angle")
    val ink = LocalBubbleInk.current ?: lerp(accent, c.onSurface, 0.55f)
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
            Modifier.widthIn(max = 76.dp).fillMaxWidth().padding(horizontal = 1.dp).height(BUBBLE).semantics {
                contentDescription = label; stateDescription = shown
                progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(minOf(range.start, value), maxOf(range.endInclusive, value)), range)
                setProgress { v -> change(v.coerceIn(rangeNow)); commit(); true }
            }.pointerInput(Unit) {
                var lastTap = -1000L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slop = viewConfiguration.touchSlop
                    var pos = down.position
                    val from = cur
                    // until it is clear what the finger wants: a tap or a slide. One that moves right away is left to the list under
                    // it, which scrolls: the box only takes one that rested on it for a moment
                    var seen = down.uptimeMillis
                    while (true) {
                        val ev = withTimeoutOrNull((down.uptimeMillis + viewConfiguration.longPressTimeoutMillis - seen).coerceAtLeast(1L)) { awaitPointerEvent() }
                        if (ev == null) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress); large()
                            // (what the finger still does is not for the box or the list)
                            while (true) { val e = awaitPointerEvent(); e.changes.forEach { it.consume() }; if (e.changes.none { it.pressed }) break }
                            return@awaitEachGesture
                        }
                        val ch = ev.changes.firstOrNull { it.id == down.id }
                        if (ch == null || ch.isConsumed) return@awaitEachGesture
                        seen = ch.uptimeMillis
                        if (!ch.pressed) {
                            tapped[0]?.cancel(); tapped[0] = null
                            if (ch.uptimeMillis - lastTap < 350) { lastTap = -1000L; ch.consume(); change(defaultNow); commit() }
                            else { lastTap = ch.uptimeMillis; tapped[0] = scope.launch { kotlinx.coroutines.delay(350); strip = Strip.PINNED } }
                            return@awaitEachGesture
                        }
                        if ((ch.position - down.position).getDistance() < slop) continue
                        if (ch.uptimeMillis - down.uptimeMillis < SLIDE_WAIT_MS) {
                            if (awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final).changes.any { it.id == down.id && it.isConsumed }) return@awaitEachGesture
                            continue
                        }
                        ch.consume(); pos = ch.position; break
                    }
                    held = true
                    var took = 0L
                    val run = BUBBLE_RUN.toPx(); val fineRun = BUBBLE_FINE_RUN.toPx()
                    lift = 0f
                    var raw = cur
                    val r = rangeNow
                    val width = r.endInclusive - r.start
                    val rate = freeRate(cur, r.freeLeast())
                    val lo = minOf(r.start, cur); val hi = maxOf(r.endInclusive, cur)
                    val g0 = pos - down.position
                    var ax = abs(g0.x); var ay = abs(g0.y)
                    var fine = bubbleFine(null, ay, ax)
                    strip = if (fine) Strip.FINE else Strip.FAST
                    while (true) {
                        val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        took = ch.uptimeMillis - down.uptimeMillis
                        if (!ch.pressed) { ch.consume(); break }
                        val d = ch.position - pos; pos = ch.position; ch.consume()
                        // the way the finger went lately decides
                        ax = ax * 0.86f + abs(d.x); ay = ay * 0.86f + abs(d.y)
                        fine = bubbleFine(fine, ay, ax)
                        strip = if (fine) Strip.FINE else Strip.FAST
                        val by = (if (fine) d.x * run / fineRun else -d.y) * if (downNow) -1 else 1
                        lift = maxOf(lift, down.position.y - pos.y)
                        val was = raw
                        if (freeNow) { raw += freeStep(rate, by, run.toInt()); if (limitedNow) raw = raw.coerceIn(lo, hi); change(freeTidy(raw, rate)) }
                        else {
                            raw = (raw + by / run * width).coerceIn(lo, hi)
                            if (raw != was && (raw == lo || raw == hi)) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            change((Math.round((raw / stepNow).toDouble()) * stepNow.toDouble()).toFloat().coerceIn(lo, hi))
                        }
                        val g = pos - down.position; val far = 28.dp.toPx()
                        // (only a hint of the way it is pulled: it stays in its place)
                        pull = Offset(g.x.coerceIn(-far, far) * 0.1f, g.y.coerceIn(-far, far) * 0.06f)
                    }
                    held = false; pull = Offset.Zero; strip = null
                    // a quick short swipe was meant for the list: as it was
                    if (isFlick(took, (pos - down.position).getDistance() / density)) change(from)
                    commit()
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                Modifier.fillMaxSize().graphicsLayer {
                    val k = if (held) 1.05f else 1f
                    scaleX = k; scaleY = k; translationX = pull.x; translationY = pull.y
                },
            ) {
                val moment = time
                val far = if (high == swing) value else range.start + span * if (down) 1f - swing else swing
                val look = BubbleLook(swing, far, zeroHigh, whole, if (pic == BubblePic.ANGLE) far else angle ?: 40f, moment, if (moves && moment > 0f) (1f - kotlin.math.cos(moment * 3f)) / 2f else 0.8f, sun)
                drawFill(high, zeroHigh, accent, pic == BubblePic.HUE)
                // where 0 is, when it is not at the bottom
                if (zeroHigh > 0.12f && zeroHigh < 0.95f && pic != BubblePic.HUE) measurer.measure("0", androidx.compose.ui.text.TextStyle(color = c.onSurfaceVariant, fontSize = 8.sp, lineHeight = 9.sp)).let { z ->
                    drawText(z, topLeft = Offset(size.width - z.size.width - 3.dp.toPx(), size.height * (1f - zeroHigh) - z.size.height))
                }
                // the picture above, the number below it: as large as the box lets it (what a curve makes of it under it)
                val m = measurer.measure(inDisc(shown), androidx.compose.ui.text.TextStyle(color = numberColor, fontSize = 11.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
                val low = size.height - 2.dp.toPx(); val room = (if (m.lineCount > 1) 20.dp else 14.dp).toPx()
                inset(0f, 2.dp.toPx(), 0f, size.height - low + room - 2.dp.toPx()) { drawBubble(pic, look, c.onSurface, ink, c.surfaceContainerLowest) }
                val fit = minOf(1f, (size.width - 4.dp.toPx()) / m.size.width, room / m.size.height)
                drawContext.canvas.save()
                drawContext.transform.translate(size.width / 2, low - room / 2); drawContext.transform.scale(fit, fit, Offset.Zero)
                drawText(m, topLeft = Offset(-m.size.width / 2f, -m.size.height / 2f), shadow = androidx.compose.ui.graphics.Shadow(c.surfaceContainerLowest, Offset.Zero, 6f))
                drawContext.canvas.restore()
            }
            strip?.let { s ->
                if (s == Strip.PINNED) ValuePopup(
                    label, value, range, default, text, format, propPath, change, commit, whole, limited, accent, down, BoxKind.of(pic) == BoxKind.TIME, large = big,
                ) { if (strip == Strip.PINNED) strip = null; big = false }
                else Popup(remember(lift) { AbovePlace(lift.toInt()) }, properties = PopupProperties(focusable = false)) {
                    ValueStrip(label, value, text(value), inDisc(text(range.start)), inDisc(text(range.endInclusive)), t, propPath, zero, if (span > 0f) ((default - range.start) / span).coerceIn(0f, 1f) else 0f, step, range, accent, s, BoxKind.of(pic) == BoxKind.TIME, down) {}
                }
            }
        }
        val name = remember(label) { bubbleName(label) }
        Text(
            // (long words: smaller, instead of broken)
            name + marks, fontSize = name.split(' ').maxOf { it.length }.let { if (it > 10) 7.5.sp else if (it > 9) 8.sp else if (it > 7) 9.sp else 10.sp }, lineHeight = 11.sp, letterSpacing = 0.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            fontWeight = if (value != default) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isLinked) c.tertiary else if (value != default) lerp(accent, c.onSurface, 0.25f) else c.onSurfaceVariant,
            modifier = Modifier.clip(RoundedCornerShape(6.dp))
                .combinedClickable(onClickLabel = "Small menu", onLongClickLabel = "Property panel", onLongClick = { large() }) { strip = Strip.PINNED }
                .padding(vertical = 1.dp),
        )
    }
}

/** A bubble's picture is so large. */
internal val BUBBLE = 48.dp

/** The least width of a box with its room. */
internal val BUBBLE_ROOM = 42.dp

@Composable
private fun StripButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(width = 40.dp, height = 36.dp).clip(RoundedCornerShape(10.dp)).background(c.surfaceContainerHighest).combinedClickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(19.dp), tint = c.onSurface) }
}

/** What shows over a bubble while it is held: the number large, a ruler for the fine way and under it a rail over the whole range with its limits [low] and [high] at the ends (the one in use lit); opened by its name: [buttons] too. */
@Composable
private fun ValueStrip(
    label: String, value: Float, text: String, low: String, high: String, t: Float, path: String?, zero: Float, defaultT: Float, step: Float, range: ClosedFloatingPointRange<Float>,
    accent: Color, kind: Strip, turnsBack: Boolean, down: Boolean, onSlide: (Float) -> Unit = {}, onDone: () -> Unit = {}, wide: Boolean = false,
    /** In its top right corner. */
    corner: (@Composable () -> Unit)? = null, buttons: @Composable () -> Unit,
) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(14.dp)
    // opened by a tap, both scales are slid themselves: the rail over the whole range, the ruler a step a mark
    val pinned = kind == Strip.PINNED; val span = range.endInclusive - range.start
    val rail = if (pinned) Modifier.scaleSlide("$label, whole range", value, range, step, { w -> span / (w - 16.dp.toPx()).coerceAtLeast(1f) }, onSlide, onDone) else Modifier
    val ruler = if (pinned) Modifier.scaleSlide("$label, fine", value, range, step, { step / 8.dp.toPx() }, onSlide, onDone) else Modifier
    Column((if (wide) Modifier.fillMaxWidth() else Modifier.width(300.dp)).clip(shape).background(c.surfaceContainerHigh).border(1.dp, c.outlineVariant, shape).padding(horizontal = if (wide) 18.dp else 12.dp, vertical = if (wide) 16.dp else 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, Modifier.weight(1f), fontSize = 12.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = c.onSurfaceVariant)
            Text(text, fontSize = 22.sp, lineHeight = 24.sp, maxLines = 1, fontWeight = FontWeight.Bold, color = c.onSurface)
            corner?.invoke()
        }
        // a ruler, larger, that runs under a fixed mark; it ends at the limits
        StripRow("↔", kind != Strip.FAST) {
            Canvas(Modifier.weight(1f).height(if (pinned) 34.dp else 24.dp).then(ruler).padding(vertical = if (pinned) 5.dp else 0.dp)) {
                val d = density; val w = size.width
                val px = 8f * d; val at = value / step
                val n = (w / 2 / px).toInt(); val k0 = floor(at).toLong()
                for (k in k0 - n..k0 + n + 1) {
                    val v = k * step; val x = w / 2 + (k - at) * px
                    if (v < range.start - step * 0.01f || v > range.endInclusive + step * 0.01f || x < 0f || x > w) continue
                    val ten = k % 10L == 0L
                    drawLine(if (ten) c.onSurface else c.outline, Offset(x, if (ten) 3f * d else 10f * d), Offset(x, 21f * d), (if (ten) 2f else 1f) * d)
                }
                for ((v, tint) in listOf(range.start to LIMIT_LOW, range.endInclusive to LIMIT_HIGH)) {
                    val x = w / 2 + (v / step - at) * px
                    if (x in 0f..w) drawLine(tint, Offset(x, 1f * d), Offset(x, 23f * d), 3f * d, StrokeCap.Round)
                }
                drawLine(c.primary, Offset(w / 2, 1f * d), Offset(w / 2, size.height - 1f * d), 3f * d, StrokeCap.Round)
            }
        }
        StripRow(if (pinned) "⇔" else "↕", kind != Strip.FINE) {
            Text(low, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, fontWeight = FontWeight.SemiBold, color = LIMIT_LOW)
            Canvas(Modifier.weight(1f).height(if (pinned) 34.dp else 24.dp).then(rail).padding(vertical = if (pinned) 5.dp else 0.dp)) {
                val d = density; val y = size.height / 2
                fun x(q: Float) = 8f * d + (size.width - 16f * d) * q
                drawLine(c.outlineVariant, Offset(x(0f), y), Offset(x(1f), y), 6f * d, StrokeCap.Round)
                drawLine(accent, Offset(x(zero), y), Offset(x(t), y), 6f * d, StrokeCap.Round)
                drawRoundRect(c.outline, Offset(x(defaultT) - d, 2f * d), Size(2f * d, 20f * d), CornerRadius(d))
                drawLine(LIMIT_LOW, Offset(x(0f) - 4f * d, 4f * d), Offset(x(0f) - 4f * d, 20f * d), 3f * d, StrokeCap.Round)
                drawLine(LIMIT_HIGH, Offset(x(1f) + 4f * d, 4f * d), Offset(x(1f) + 4f * d, 20f * d), 3f * d, StrokeCap.Round)
                drawCircle(Color.White, 7.5f * d, Offset(x(t), y))
            }
            Text(high, fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1, fontWeight = FontWeight.SemiBold, color = LIMIT_HIGH)
        }
        if (range.start < 0f && turnsBack) Text("Below 0: the other way round", Modifier.padding(top = 4.dp), fontSize = 11.sp, lineHeight = 13.sp, color = if (value < 0f) accent else c.onSurfaceVariant)
        if (down) Text("Counted from the top: ${low.trim()} is the highest", Modifier.padding(top = 4.dp), fontSize = 11.sp, lineHeight = 13.sp, color = c.onSurfaceVariant)
        if (kind == Strip.PINNED) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) { buttons() }
        if (kind == Strip.PINNED) ClipRow(path, Modifier.padding(top = 5.dp)) {}
        if (wide && path == null) Text("This setting stays the same over the loop: it has no curve, range or pin.", Modifier.padding(top = 10.dp), fontSize = 11.sp, lineHeight = 13.sp, color = c.onSurfaceVariant)
    }
}

/** Along the bottom of the window. */
private object BottomPlace : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) = IntOffset((windowSize.width - popupContentSize.width) / 2, windowSize.height - popupContentSize.height)
}

/** Slid sideways from wherever the finger is put down: by [rate] (of the width) a pixel, in steps of [step], not past the limits. */
@Composable
private fun Modifier.scaleSlide(
    name: String, value: Float, range: ClosedFloatingPointRange<Float>, step: Float, rate: androidx.compose.ui.unit.Density.(Float) -> Float, onSlide: (Float) -> Unit, onDone: () -> Unit,
): Modifier {
    val cur by rememberUpdatedState(value); val slide by rememberUpdatedState(onSlide); val done by rememberUpdatedState(onDone)
    val rangeNow by rememberUpdatedState(range); val stepNow by rememberUpdatedState(step); val rateNow by rememberUpdatedState(rate)
    return semantics { contentDescription = name }.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(); down.consume()
            var x = down.position.x; var raw = cur; var moved = false
            val lo = minOf(rangeNow.start, cur); val hi = maxOf(rangeNow.endInclusive, cur); val by = rateNow(size.width.toFloat())
            while (true) {
                val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                ch.consume(); if (!ch.pressed) break
                if (!moved && abs(ch.position.x - x) < viewConfiguration.touchSlop / 2) continue
                raw = (raw + (ch.position.x - x) * by).coerceIn(lo, hi); x = ch.position.x; moved = true
                slide((Math.round((raw / stepNow).toDouble()) * stepNow.toDouble()).toFloat().coerceIn(lo, hi))
            }
            if (moved) done()
        }
    }
}

/** One of the strip's two scales after the [way] a finger moves it; faint while the other one is in use. */
@Composable
private fun StripRow(way: String, lit: Boolean, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) = Row(
    Modifier.fillMaxWidth().padding(top = 4.dp).graphicsLayer { alpha = if (lit) 1f else 0.45f }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
) {
    Text(way, Modifier.width(14.dp), fontSize = 13.sp, lineHeight = 15.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary)
    content()
}

/**
 * The small menu of a number, over what it is put in: the value on its two scales, single steps, back to [default], typing it, copy / paste / link, and the way
 * to its property panel. A tap on a setting opens it, holding the setting opens the panel ([propTap]). [place]: over something else.
 */
@Composable
internal fun ValuePopup(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>, default: Float, text: (Float) -> String, format: String, path: String?,
    onChange: (Float) -> Unit, onCommit: () -> Unit, whole: Boolean = false, limited: Boolean = false, accent: Color = MaterialTheme.colorScheme.primary,
    down: Boolean = false, turnsBack: Boolean = false, place: PopupPositionProvider = remember { AbovePlace(0) }, large: Boolean = false, onClose: () -> Unit,
) {
    val host = LocalPropHost.current
    // (what cannot follow anything has no property panel: its own is this menu, large, at the bottom)
    var big by remember { mutableStateOf(large) }
    val span = range.endInclusive - range.start; val step = bubbleStep(format, span, whole)
    var typing by remember { mutableStateOf(false) }
    if (typing) { NumberEntryDialog(label, value, recommended = range, propPath = path) { v -> onClose(); if (v != null) { onChange(v); onCommit() } }; return }
    fun at(v: Float) = if (span > 0f) ((v - range.start) / span).coerceIn(0f, 1f) else 0f
    Popup(if (big) BottomPlace else place, onDismissRequest = onClose, properties = PopupProperties(focusable = true)) {
        ValueStrip(
            label, value, text(value), inDisc(text(range.start)), inDisc(text(range.endInclusive)), at(value), path, if (range.start < 0f && range.endInclusive > 0f) at(0f) else 0f, at(default),
            step, range, accent, Strip.PINNED, turnsBack, down, onChange, onCommit, big,
            corner = if (big && (path == null || host == null)) null else ({
                StripButton(AppIcons.EnlargePanel, "Property panel: range, curve, random, pin") { if (path != null && host != null) { onClose(); host.open(path) } else big = true }
            }),
        ) {
            fun bump(n: Int) { onChange((Math.round((value / step).toDouble()) * step.toDouble() + n * step).toFloat().let { if (limited) it.coerceIn(minOf(range.start, value), maxOf(range.endInclusive, value)) else it }); onCommit() }
            StripButton(Icons.Filled.Remove, "One step less") { bump(-1) }
            StripButton(Icons.Filled.Add, "One step more") { bump(1) }
            StripButton(Icons.Filled.RestartAlt, "Reset $label") { onChange(default); onCommit() }
            StripButton(Icons.Filled.Keyboard, "Type a number") { typing = true }
            if (path != null && host != null) {
                if (format.contains("°") && !label.contains("hue", true)) StripButton(Icons.Filled.RotateRight, "Rotation panel") { onClose(); host.rotate(path) }
            }
        }
    }
}

/** The small menu of a setting that is no number (a color, a choice, a text, a point): what it is now, copy / paste / link, and the way to its property panel. */
@Composable
internal fun PropPopup(label: String, now: String, color: Color?, path: String, place: PopupPositionProvider, onClose: () -> Unit) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(14.dp); val host = LocalPropHost.current
    Popup(place, onDismissRequest = onClose, properties = PopupProperties(focusable = true)) {
        Column(Modifier.width(300.dp).clip(shape).background(c.surfaceContainerHigh).border(1.dp, c.outlineVariant, shape).padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(label, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = c.onSurfaceVariant)
                    if (now.isNotEmpty()) Text(now, fontSize = 15.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, color = c.onSurface)
                }
                if (color != null) Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(color).border(1.dp, c.outline, RoundedCornerShape(8.dp)))
                if (host != null) StripButton(AppIcons.EnlargePanel, "Property panel") { onClose(); host.open(path) }
            }
            ClipRow(path, Modifier.padding(top = 6.dp)) {}
        }
    }
}

/**
 * The setting at [path] behind what this is on (its name, its value): a tap opens its small menu over it, holding it the large property panel. [before]: what has
 * to be done first; [onDouble]: a double tap. Nothing without a path.
 */
@Composable
internal fun Modifier.propTap(path: String?, onDouble: (() -> Unit)? = null, before: () -> Unit = {}): Modifier {
    val host = LocalPropHost.current
    if (path == null || host == null) return this
    val at = remember { arrayOf(IntRect.Zero) }
    return onGloballyPositioned { at[0] = it.boundsInWindow().roundToIntRect() }
        .combinedClickable(onClickLabel = "Small menu", onLongClickLabel = "Property panel", onLongClick = { before(); host.open(path) }, onDoubleClick = onDouble) { before(); host.small(path, at[0]) }
}

/** As [AbovePlace], over [spot] of the window. */
internal class OverPlace(private val spot: IntRect) : PopupPositionProvider {
    private val above = AbovePlace(0)
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) = above.calculatePosition(spot, windowSize, layoutDirection, popupContentSize)
}

/** Over what opened it ([up] px higher, over the finger), below it where there is no room; never past the window's sides. */
internal class AbovePlace(private val up: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val gap = anchorBounds.height / 3
        val x = (anchorBounds.left + anchorBounds.width / 2 - popupContentSize.width / 2).coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val y = anchorBounds.top - gap - popupContentSize.height
        return IntOffset(x, if (y >= 0) (y - up).coerceAtLeast(0) else anchorBounds.bottom + gap)
    }
}
