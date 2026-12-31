package com.subspace.stickerlab.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/** The two ends of a [WindowSlider] after its [part] (0 start, 1 end, 2 both) went [by] from [start]..[end]; [least]: the shortest there is; [wraps]: it may run on over the loop's end (then [end] is above 1). */
internal fun moveWindow(start: Float, end: Float, part: Int, by: Float, least: Float, wraps: Boolean): Pair<Float, Float> = when (part) {
    0 -> { val s = (start + by).coerceIn(if (wraps) maxOf(0f, end - 1f) else 0f, maxOf(0f, minOf(1f, end - least))); s to end }
    1 -> { val e = (end + by).coerceIn(minOf(1f, start + least), if (wraps) start + 1f else 1f); start to e }
    else -> {
        val d = if (wraps) by.coerceIn(-start, 1f - start) else by.coerceIn(-start, maxOf(-start, 1f - end))
        (start + d) to (end + d)
    }
}

/** What a finger at [at] (0..1) takes hold of: 0 the start, 1 the end, 2 the part between them ([near]: how close counts as on a handle). */
internal fun windowPart(at: Float, start: Float, end: Float, near: Float): Int {
    val e = if (end > 1f) end - 1f else end
    val a = abs(at - start); val b = abs(at - e)
    // (both on one spot: the side the finger is on)
    if (minOf(a, b) <= near) return if (a == b) (if (at < start) 0 else 1) else if (a < b) 0 else 1
    val inside = if (end > 1f) at > start || at < e else at in start..end
    return if (inside && end - start < 0.999f) 2 else if (a < b) 0 else 1
}

/**
 * A part of the loop as one wide slider with two handles: green where it starts, yellow where it ends; dragged between them both go
 * along. [draw] paints what happens over the loop behind them. A double tap takes the [default] again. The numbers under it: a tap
 * types one, held: its property panel.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WindowSlider(
    label: String, start: Float, end: Float, default: Pair<Float, Float>, startPath: String?, endPath: String?, onChange: (Float, Float) -> Unit, onCommit: () -> Unit,
    wraps: Boolean = false, least: Float = 0.02f, endName: String = "Ends at", endText: (Float, Float) -> String = { _, e -> "%.2f".format(e) }, typed: (Float, Float) -> Float = { _, v -> v }, draw: DrawScope.(Color, Color) -> Unit,
) {
    val c = MaterialTheme.colorScheme; val host = LocalPropHost.current
    val s0 by rememberUpdatedState(start); val e0 by rememberUpdatedState(end)
    val change by rememberUpdatedState(onChange); val commit by rememberUpdatedState(onCommit); val def by rememberUpdatedState(default)
    var held by remember { mutableIntStateOf(-1) }
    var typing by remember { mutableStateOf<Int?>(null) }
    var small by remember { mutableStateOf<Int?>(null) }
    fun set(n: Int, v: Float) { val (a, b) = if (n == 0) moveWindow(start, end, 0, v - start, least, wraps) else moveWindow(start, end, 1, typed(start, v) - end, least, wraps); change(a, b) }
    val pad = 9.dp
    Column(Modifier.slim(170, 58).fillMaxWidth().padding(horizontal = 2.dp)) {
        Canvas(
            Modifier.fillMaxWidth().height(38.dp).clip(BOX_SHAPE).background(if (held >= 0) BoxKind.TIME.color.copy(alpha = 0.1f) else Color.Transparent)
                .semantics { contentDescription = label; stateDescription = "%.2f – %.2f".format(start, end) }
                .pointerInput(wraps, least) {
                    var lastTap = -1000L
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val edge = pad.toPx(); val wide = (size.width - 2 * edge).coerceAtLeast(1f)
                        val part = windowPart(((down.position.x - edge) / wide).coerceIn(0f, 1f), s0, e0, 26.dp.toPx() / wide)
                        // a tap, a slide sideways, or up and down: the menu scrolls
                        while (true) {
                            val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            if (ch == null || ch.isConsumed) return@awaitEachGesture
                            if (!ch.pressed) {
                                if (ch.uptimeMillis - lastTap < 350) { lastTap = -1000L; ch.consume(); change(def.first, def.second); commit() } else lastTap = ch.uptimeMillis
                                return@awaitEachGesture
                            }
                            val g = ch.position - down.position
                            if (g.getDistance() < viewConfiguration.touchSlop) continue
                            if (abs(g.y) > abs(g.x)) return@awaitEachGesture
                            ch.consume(); break
                        }
                        held = part
                        val s = s0; val e = e0
                        while (true) {
                            val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            val by = (ch.position.x - down.position.x) / wide
                            ch.consume()
                            if (!ch.pressed) break
                            val (a, b) = moveWindow(s, e, part, by, least, wraps)
                            fun tidy(v: Float) = Math.round(v * 100f) / 100f
                            change(tidy(a), tidy(b))
                        }
                        held = -1; commit()
                    }
                },
        ) {
            val edge = pad.toPx(); val wide = size.width - 2 * edge
            fun x(q: Float) = edge + wide * q
            val last = if (end > 1f) end - 1f else end
            // the part it is on
            val tint = BoxKind.TIME.color.copy(alpha = 0.16f)
            if (end > 1f) { drawRect(tint, Offset(x(start), 0f), Size(x(1f) - x(start), size.height)); drawRect(tint, Offset(x(0f), 0f), Size(x(last) - x(0f), size.height)) }
            else drawRect(tint, Offset(x(start), 0f), Size((x(end) - x(start)).coerceAtLeast(0f), size.height))
            inset(edge, 4.dp.toPx(), edge, 4.dp.toPx()) { draw(c.onSurface, BoxKind.TIME.color) }
            for ((n, at) in listOf(start, last).withIndex()) {
                val col = if (n == 0) LIMIT_LOW else LIMIT_HIGH; val w = (if (held == n || held == 2) 4 else 3).dp.toPx()
                drawLine(col, Offset(x(at), 3.dp.toPx()), Offset(x(at), size.height - 3.dp.toPx()), w, StrokeCap.Round)
                // the grip: at the top for the start, at the bottom for the end, so both show on one spot
                val g = Size(9.dp.toPx(), 11.dp.toPx())
                drawRoundRect(col, Offset(x(at) - g.width / 2, if (n == 0) 3.dp.toPx() else size.height - 3.dp.toPx() - g.height), g, CornerRadius(4.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 1.dp)) {
            @Composable
            fun number(n: Int, name: String, value: String, path: String?, tint: Color) = Row(
                Modifier.clip(RoundedCornerShape(6.dp)).combinedClickable(onClickLabel = "Small menu", onLongClickLabel = "Property panel", onLongClick = { if (path != null && host != null) host.open(path) else typing = n }) { small = n }
                    .semantics(mergeDescendants = true) { contentDescription = "$name $value" }.padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                if (small == n) Box {
                    ValuePopup(
                        name, if (n == 0) start else typedBack(typed, start, end), 0f..1f, if (n == 0) def.first else typedBack(typed, def.first, def.second), { "%.2f".format(it) }, "%.2f", path,
                        { v -> set(n, v) }, commit, limited = true, accent = BoxKind.TIME.color,
                    ) { small = null }
                }
                Text("$name ", fontSize = 10.5.sp, lineHeight = 13.sp, color = c.onSurfaceVariant)
                Text(value, fontSize = 12.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, color = tint)
            }
            number(0, "Starts at", withOutput(startPath, start) { "%.2f".format(it) }, startPath, LIMIT_LOW)
            Spacer(Modifier.weight(1f))
            number(1, endName, endText(start, end), endPath, LIMIT_HIGH)
        }
    }
    typing?.let { n ->
        NumberEntryDialog(if (n == 0) "Starts at" else endName, if (n == 0) start else typedBack(typed, start, end), recommended = 0f..1f, propPath = if (n == 0) startPath else endPath) { v ->
            typing = null
            if (v != null) { set(n, v); commit() }
        }
    }
}

/** The number a person types for the end at [end]: undoes [typed], which only ever adds the start or nothing. */
private fun typedBack(typed: (Float, Float) -> Float, start: Float, end: Float) = end - typed(start, 0f)

/** What a [ClipSlider] moves through the loop: on from [start] to [end], in [parts] equal repeats; [curve]: what happens in it (0..1 over the unmoved loop's time, height 0..1). */
internal class Clip(val start: Float = 0f, val end: Float = 1f, val parts: Int = 1, val curve: (Float) -> Float)

/** Loop time [v] back inside 0..1 (the end is the start again). */
internal fun wrapped(v: Float): Float { val r = Math.round(v * 100f) / 100f; return (r - kotlin.math.floor(r)).let { if (it > 0.995f) 0f else it } }

/**
 * Where on the timeline (0..1) the loop's time is drawn, for a clip as long as [long] that starts at [start]: while it runs out at the end, the time
 * after its start is drawn wider, so that the clip stays large ([KEPT] of it with 9/10 of it gone) and the one that comes in at the front grows slowly.
 */
internal fun clipLane(start: Float, long: Float): (Float) -> Float {
    val gone = (start - (1f - long)) / long
    if (gone <= 0f || start <= 0f || start >= 1f) return { it }
    val kept = long * if (gone < 0.9f) 1f - (1f - KEPT) * gone / 0.9f else KEPT * (1f - gone) / 0.1f
    val before = (1f - kept) / start; val after = kept / (1f - start)
    return { t -> if (t <= start) t * before else 1f - (1f - t) * after }
}

private const val KEPT = 0.6f

/**
 * When in the loop something runs, as a clip on a timeline: dragged sideways, it runs later or earlier. What goes out at one end comes
 * in at the other, as the loop does. The first repeat has the flag. A double tap puts it back, a tap on the number opens its small menu, holding it its property panel.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ClipSlider(label: String, value: Float, clip: Clip, path: String?, onChange: (Float) -> Unit, onCommit: () -> Unit) {
    val c = MaterialTheme.colorScheme; val host = LocalPropHost.current
    val now by rememberUpdatedState(value); val change by rememberUpdatedState(onChange); val commit by rememberUpdatedState(onCommit)
    var held by remember { mutableStateOf(false) }; var typing by remember { mutableStateOf(false) }; var small by remember { mutableStateOf(false) }
    val large = { if (path != null && host != null) host.open(path) else typing = true }
    Column(Modifier.slim(130, 46).fillMaxWidth().padding(horizontal = 2.dp)) {
        Canvas(
            Modifier.fillMaxWidth().height(28.dp).clip(BOX_SHAPE).background(if (held) BoxKind.TIME.color.copy(alpha = 0.1f) else Color.Transparent)
                .semantics { contentDescription = label; stateDescription = "%.2f loop".format(value) }
                .pointerInput(Unit) {
                    var lastTap = -1000L
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        while (true) {
                            val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            if (ch == null || ch.isConsumed) return@awaitEachGesture
                            if (!ch.pressed) {
                                if (ch.uptimeMillis - lastTap < 350) { lastTap = -1000L; ch.consume(); change(0f); commit() } else lastTap = ch.uptimeMillis
                                return@awaitEachGesture
                            }
                            val g = ch.position - down.position
                            if (g.getDistance() < viewConfiguration.touchSlop) continue
                            if (abs(g.y) > abs(g.x)) return@awaitEachGesture
                            ch.consume(); break
                        }
                        held = true; val from = now
                        while (true) {
                            val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            ch.consume()
                            if (!ch.pressed) break
                            change(wrapped(from + (ch.position.x - down.position.x) / size.width))
                        }
                        held = false; commit()
                    }
                },
        ) {
            val top = 8.dp.toPx(); val high = size.height - top - 2.dp.toPx(); val w = size.width
            // the ruler: eighths of the loop, quarters longer
            val long = (clip.end - clip.start) / clip.parts; val lane = clipLane((clip.start + value).let { it - kotlin.math.floor(it) }, long)
            for (i in 1..7) drawLine(c.onSurfaceVariant.copy(alpha = 0.6f), Offset(w * lane(i / 8f), 0f), Offset(w * lane(i / 8f), (if (i % 2 == 0) 6 else 3).dp.toPx()), 1.dp.toPx())
            val gap = minOf(1.5.dp.toPx(), w * long * 0.15f); val round = CornerRadius(5.dp.toPx())
            // the loop before and the one after show at the ends
            for (loop in -2..1) for (i in 0 until clip.parts) {
                val t0 = clip.start + i * long; val at = t0 + value + loop; val x0 = lane(at) * w + gap; val wide = lane(at + long) * w - gap - x0
                if (x0 >= w || x0 + wide <= 0f) continue
                drawRoundRect(BoxKind.TIME.color.copy(alpha = if (i == 0) 0.5f else 0.28f), Offset(x0, top), Size(wide, high), round)
                val line = androidx.compose.ui.graphics.Path()
                val n = maxOf(12, (wide / 3.dp.toPx()).toInt())
                for (q in 0..n) {
                    val x = (lane(at + long * q / n) * w).coerceIn(x0, x0 + wide); val y = top + high - 3.dp.toPx() - (high - 7.dp.toPx()) * clip.curve((t0 + long * (q / n.toFloat()).coerceAtMost(0.999f)).let { if (it >= 1f) it - 1f else it }.coerceIn(0f, 0.9999f)).coerceIn(0f, 1f)
                    if (q == 0) line.moveTo(x, y) else line.lineTo(x, y)
                }
                drawPath(line, c.onSurface.copy(alpha = 0.85f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.4.dp.toPx()))
                drawRoundRect(BoxKind.TIME.color, Offset(x0, top), Size(wide, high), round, style = androidx.compose.ui.graphics.drawscope.Stroke((if (held) 2 else 1).dp.toPx()))
                if (i == 0) {
                    drawLine(LIMIT_LOW, Offset(x0, 2.dp.toPx()), Offset(x0, top + high), 2.dp.toPx())
                    drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(x0, 1.dp.toPx()); lineTo(x0 + 9.dp.toPx(), 5.dp.toPx()); lineTo(x0, 9.dp.toPx()); close() }, LIMIT_LOW)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).combinedClickable(onClickLabel = "Small menu", onLongClickLabel = "Property panel", onLongClick = { large() }) { small = true }
                .semantics(mergeDescendants = true) { contentDescription = "$label, number" }.padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
            if (small) Box { ValuePopup(label, value, 0f..1f, 0f, { "%.2f loop".format(it) }, "%.2f", path, { change(wrapped(it)) }, commit, accent = BoxKind.TIME.color) { small = false } }
            Text(label, fontSize = 10.5.sp, lineHeight = 13.sp, color = c.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(withOutput(path, value) { "%.2f loop".format(it) }, fontSize = 12.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, color = LIMIT_LOW)
        }
    }
    if (typing) NumberEntryDialog(label, value, recommended = 0f..1f, propPath = path) { v -> typing = false; if (v != null) { change(wrapped(v)); commit() } }
}
