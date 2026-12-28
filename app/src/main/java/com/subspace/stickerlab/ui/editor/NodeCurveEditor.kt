package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.clickable
import com.subspace.stickerlab.data.CurveShapes
import androidx.compose.foundation.Canvas
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.anim.EffectNodes
import com.subspace.stickerlab.anim.FloatCurve
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.NodePlans
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.Effect

/** The Float curve node: its curve editor under its sliders. */
internal fun hasCurve(n: GNode) = n.type == FloatCurve.TYPE || n.type == EffectNodes.RGB_CURVES

/** Which curve the card of node [id] shows, as the ending of its keys' beginning (RGB curves: "r_", "g_", "b_"; else ""). */
internal fun curvePrefix(m: Effect, type: String, id: String): String =
    if (type != EffectNodes.RGB_CURVES) "" else listOf("", "r_", "g_", "b_")[NodePlans.prop(m, id, "channel").coerceIn(0, 3)]

/** The curve editor's height (card dp), and that of the row over it to pick the curve (RGB curves). */
internal const val CURVE_H = 182f
internal const val CURVE_PICK_H = 32f

/** Of all channels together, red, green and blue: their curves' colors (null: all). */
internal val CHANNEL_COLORS = listOf(null, Color(0xFFFF5A5A), Color(0xFF51CF66), Color(0xFF4DABF7))

/** Which of the four curves is edited, as a row of buttons in their colors; [changed]: not a straight line any more, marked by a dot. */
@Composable
internal fun ChannelButtons(picked: Int, changed: (Int) -> Boolean, modifier: Modifier, onPick: (Int) -> Unit) =
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("All", "Red", "Green", "Blue").forEachIndexed { i, name ->
            val c = CHANNEL_COLORS[i] ?: MaterialTheme.colorScheme.onSurface
            val on = i == picked
            val shape = RoundedCornerShape(6.dp)
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(shape).background(c.copy(alpha = if (on) 0.85f else 0.12f)).border(1.dp, c.copy(alpha = if (on) 1f else 0.5f), shape).clickable { onPick(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    name + if (changed(i)) " •" else "", fontSize = 10.sp, maxLines = 1,
                    color = if (!on) MaterialTheme.colorScheme.onSurface else if (i == 0) MaterialTheme.colorScheme.surface else Color(0xFF16161A),
                )
            }
        }
    }

/** Float curve node [id]'s points (by index) as [m] has them. */
internal fun curvePoints(m: Effect, id: String, prefix: String = ""): List<Offset> {
    val def = NodeLib.def(FloatCurve.TYPE)!!
    // (a node without this setting or these keys yet: the straight line)
    val n = m.params["$id.${prefix}n"]?.toInt()?.coerceIn(2, FloatCurve.MAX) ?: 2
    return (0 until n).map { i ->
        Offset(m.params["$id.${prefix}px$i"] ?: def.input("px$i")!!.def[0], m.params["$id.${prefix}py$i"] ?: def.input("py$i")!!.def[0])
    }
}

/**
 * The joints of [curvePoints], one code each: its handle ([CurveShapes.POINTS], two bits) and above
 * that the falloff of the part to its right + 1 (0 = the node's own).
 */
internal fun curveTypes(m: Effect, id: String, prefix: String = ""): List<Int> {
    val packed = m.params["$id.${prefix}types"]?.toInt() ?: 0
    val falls = m.params["$id.${prefix}falls"]?.toInt() ?: 0
    val falls2 = m.params["$id.${prefix}falls2"]?.toInt() ?: 0
    return curvePoints(m, id, prefix).indices.map { ((packed shr (it * 2)) and 3) or ((FloatCurve.fallOf(it, -1, falls, falls2) + 1) shl 2) }
}

/** [m] with node [id]'s curve points [pts] (2 … [FloatCurve.MAX], each 0..1). */
internal fun withCurve(m: Effect, id: String, pts: List<Offset>, prefix: String = "", types: List<Int>? = null): Effect {
    val s = pts.take(FloatCurve.MAX)
    if (s.size < 2) return m
    val p = m.params.filterKeys { k -> (0 until FloatCurve.MAX).none { k == "$id.${prefix}px$it" || k == "$id.${prefix}py$it" } && k != "$id.${prefix}n" }.toMutableMap()
    p["$id.${prefix}n"] = s.size.toFloat()
    if (types != null) {
        p["$id.${prefix}types"] = types.take(s.size).foldIndexed(0) { i, all, t -> all or ((t and 3) shl (i * 2)) }.toFloat()
        // the parts' falloffs: the last joint has none
        var a = 0; var b = 0
        types.take(s.size - 1).forEachIndexed { i, t -> val f = (t shr 2) and 15; if (i < 4) a = a or (f shl (i * 4)) else b = b or (f shl ((i - 4) * 4)) }
        p["$id.${prefix}falls"] = a.toFloat(); p["$id.${prefix}falls2"] = b.toFloat()
    }
    s.forEachIndexed { i, o -> p["$id.${prefix}px$i"] = o.x.coerceIn(0f, 1f); p["$id.${prefix}py$i"] = o.y.coerceIn(0f, 1f) }
    return m.copy(params = p)
}

/** [m] with node [id]'s curve exactly as [from] has it. */
private fun withCurveOf(m: Effect, id: String, from: Effect): Effect {
    fun mine(k: String) = listOf("", "r_", "g_", "b_").any { k == "$id.${it}types" || k == "$id.${it}falls" || k == "$id.${it}falls2" || k == "$id.${it}n" || k.startsWith("$id.${it}px") || k.startsWith("$id.${it}py") }
    return m.copy(params = m.params.filterKeys { !mine(it) } + from.params.filterKeys { mine(it) })
}

/** What became of a finger put on the curve: held long enough to grab, let go at once, or gone (a swipe or a pinch: the canvas's). */
private enum class Grab { HELD, TAP, GONE }

/** Waits [SOCKET_GRAB] as the sockets do: a quicker swipe pans the canvas, a second finger zooms it. */
private suspend fun AwaitPointerEventScope.grab(down: PointerInputChange): Grab = withTimeoutOrNull(SOCKET_GRAB) {
    var out: Grab? = null
    while (out == null) {
        val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
        out = when {
            ch == null || CanvasFingers.most > 1 -> Grab.GONE
            !ch.pressed -> { ch.consume(); Grab.TAP }
            (ch.position - down.position).getDistance() > viewConfiguration.touchSlop -> { CanvasFingers.claimed = false; Grab.GONE }
            else -> null
        }
    }
    out
} ?: Grab.HELD

/** The grabbed finger's places, until it is let go (true) or a second finger comes (false). */
private suspend fun AwaitPointerEventScope.follow(down: PointerInputChange, onMove: (Offset) -> Unit): Boolean {
    while (true) {
        val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return false
        if (CanvasFingers.most > 1) return false
        if (!ch.pressed) { ch.consume(); return true }
        if (ch.position != ch.previousPosition) onMove(ch.position)
        ch.consume()
    }
}

/** The curve through [pts] at [x], as the node works it out: the falloff, each joint's handle ([types]) and a closed loop. */
internal fun curveAt(pts: List<Offset>, x: Float, falloff: Int, types: List<Int> = emptyList(), loop: Boolean = false): Float {
    val s = pts.sortedBy { it.x }.toMutableList()
    val n = s.size
    if (loop) s[n - 1] = Offset(s[n - 1].x, s[0].y)
    fun type(i: Int) = types.getOrElse(i) { CurveShapes.AUTO } and 3
    fun fall(i: Int) = (((types.getOrElse(i) { 0 } shr 2) and 15) - 1).let { if (it < 0) falloff else it }
    fun div(p: Float, q: Float) = p / (if (kotlin.math.abs(q) > 1e-6f) q else 1e-6f)
    val d = FloatArray(n - 1) { div(s[it + 1].y - s[it].y, s[it + 1].x - s[it].x) }
    val m = FloatArray(n)
    if ((0 until n - 1).any { fall(it) == CurveShapes.SMOOTH }) {
        m[0] = d[0]; m[n - 1] = d[n - 2]
        for (k in 1 until n - 1) m[k] = if (d[k - 1] * d[k] > 0f) (d[k - 1] + d[k]) * 0.5f else 0f
        for (k in 0 until n - 1) {
            if (kotlin.math.abs(d[k]) < 1e-9f) { m[k] = 0f; m[k + 1] = 0f; continue }
            val a = div(m[k], d[k]); val b = div(m[k + 1], d[k]); val r = a * a + b * b
            if (r > 9f) { val tau = 3f / kotlin.math.sqrt(r); m[k] = tau * a * d[k]; m[k + 1] = tau * b * d[k] }
        }
    }
    if (x < s[0].x) return s[0].y
    for (i in 1 until n) if (x < s[i].x || i == n - 1) {
        val a = s[i - 1]; val b = s[i]; val h = b.x - a.x
        val t = if (h > 1e-6f) ((x - a.x) / h).coerceIn(0f, 1f) else if (x < b.x) 0f else 1f
        val part = fall(i - 1)
        if (type(i - 1) == CurveShapes.STEP || part == CurveShapes.CONSTANT) return if (x < b.x) a.y else b.y
        if (part != CurveShapes.SMOOTH) return a.y + (b.y - a.y) * CurveShapes.ease(part, t)
        fun slope(k: Int) = when {
            type(k) == CurveShapes.CORNER -> d[i - 1]
            type(k) == CurveShapes.FLAT -> 0f
            loop && (k == 0 || k == n - 1) -> (d[0] + d[n - 2]) * 0.5f
            else -> m[k]
        }
        val t2 = t * t; val t3 = t2 * t
        return (2 * t3 - 3 * t2 + 1) * a.y + (t3 - 2 * t2 + t) * h * slope(i - 1) + (-2 * t3 + 3 * t2) * b.y + (t3 - t2) * h * slope(i)
    }
    return s.last().y
}

/**
 * The curve builder in the card (as the speed curves' one): drag a joint out of the Joint box onto
 * the graph, drag joints to shape it, onto the trash to delete; a touch on the graph away from the
 * joints puts one there. A joint is grabbed once held a moment ([SOCKET_GRAB]); a second finger
 * undoes what the first did and moves the canvas. The ends stay at (0, 0) and (1, 1). Every position is the card's own (it
 * is zoomed with the canvas).
 */
@Composable
internal fun FloatCurveEditor(n: GNode, ed: NodeEd, m: Effect) {
    val prefix = curvePrefix(m, n.type, n.id)
    val pts = curvePoints(m, n.id, prefix)
    val falloff = ed.prop(n.id, "interp")
    val loop = ed.prop(n.id, "loop") == 1
    val types = curveTypes(m, n.id, prefix)
    val rgb = n.type == EffectNodes.RGB_CURVES
    val prefixes = listOf("", "r_", "g_", "b_")
    val whole = MaterialTheme.colorScheme.onSurface
    val accent = if (rgb) CHANNEL_COLORS[prefixes.indexOf(prefix)] ?: whole else MaterialTheme.colorScheme.primary
    // the other channels' curves, in their colors (the untouched ones are the diagonal)
    val others = if (!rgb) emptyList() else prefixes.indices.filter { prefixes[it] != prefix }.map { Triple(CHANNEL_COLORS[it] ?: whole, curvePoints(m, n.id, prefixes[it]), curveTypes(m, n.id, prefixes[it])) }
    val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    // the joints between the ends, each with its handle
    val joints = pts.zip(types).filter { it.first.x > 0.001f && it.first.x < 0.999f }.sortedBy { it.first.x }
    val inner = joints.map { it.first }
    val cur by rememberUpdatedState(inner)
    val curTypes by rememberUpdatedState(joints.map { it.second })
    val ends by rememberUpdatedState(types.first() to types.last())
    /** The joint picked (in order, the ends too: 0 and the last): whose handle and falloffs can be set. */
    var sel by remember(prefix) { mutableIntStateOf(-1) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val inset = with(density) { 8.dp.toPx() }
    val hit = with(density) { 16.dp.toPx() }
    var root by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var graphC by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var trashC by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var trashHot by remember { mutableStateOf(false) }
    var ghost by remember { mutableStateOf<Offset?>(null) }
    /** The joint held now (drawn bigger). */
    var held by remember { mutableStateOf<Offset?>(null) }
    val haptic = LocalHapticFeedback.current
    val maxInner = FloatCurve.MAX - 2

    fun set(list: List<Offset>, live: Boolean, handles: List<Int> = curTypes) {
        val sorted = list.indices.map { list[it] to handles.getOrElse(it) { CurveShapes.AUTO } }.sortedBy { it.first.x }.take(maxInner)
        val next = listOf(Offset(0f, 0f)) + sorted.map { it.first } + Offset(1f, 1f)
        val t = listOf(ends.first) + sorted.map { it.second } + ends.second
        ed.change(live) { mm, g -> withCurve(mm.copy(graph = g), n.id, next, prefix, t) }
    }
    // the graph's own position of a point of the card (null: off the graph)
    fun inGraph(p: Offset): Offset? {
        val r = root ?: return null; val gc = graphC ?: return null
        val q = gc.localPositionOf(r, p)
        return if (q.x in 0f..gc.size.width.toFloat() && q.y in 0f..gc.size.height.toFloat()) q else null
    }
    fun onTrash(p: Offset): Boolean {
        val r = root ?: return false; val tc = trashC ?: return false
        val q = tc.localPositionOf(r, p)
        return q.x in 0f..tc.size.width.toFloat() && q.y in 0f..tc.size.height.toFloat()
    }
    fun toPt(q: Offset, w: Float, h: Float) = Offset(((q.x - inset) / (w - 2 * inset)).coerceIn(0.02f, 0.98f), (1f - (q.y - inset) / (h - 2 * inset)).coerceIn(0f, 1f))
    fun toPx(p: Offset, w: Float, h: Float) = Offset(inset + p.x * (w - 2 * inset), inset + (1f - p.y) * (h - 2 * inset))

    // all joints' codes, in order: for the falloff row
    val all = listOf(types.first()) + joints.map { it.second } + types.last()
    fun setFall(at: Int, f: Int) {
        val next = all.mapIndexed { i, c -> if (i == at) (c and 3) or ((f + 1) shl 2) else c }
        ed.change(false) { mm, g -> withCurve(mm.copy(graph = g), n.id, listOf(Offset(0f, 0f)) + inner + Offset(1f, 1f), prefix, next) }
    }
    fun fallAt(at: Int) = ((all[at] shr 2) and 15) - 1

    if (rgb) ChannelButtons(
        prefixes.indexOf(prefix), { i -> curvePoints(m, n.id, prefixes[i]).any { kotlin.math.abs(it.x - it.y) > 1e-3f } },
        Modifier.fillMaxWidth().height(CURVE_PICK_H.dp).padding(start = 8.dp, end = 8.dp, top = 6.dp),
    ) { ed.setParam(com.subspace.stickerlab.data.NodeGraph.key(n.id, "channel"), it.toFloat(), false) }
    Box(Modifier.fillMaxWidth().height(CURVE_H.dp).padding(horizontal = 8.dp, vertical = 6.dp).onGloballyPositioned { root = it }.claimsCanvas()) {
      Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // the Joint box: drag one out onto the graph
                var at by remember { mutableStateOf(Offset.Zero) }
                var boxC by remember { mutableStateOf<LayoutCoordinates?>(null) }
                val full = inner.size >= maxInner
                Column(
                    Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (full) 0.4f else 1f))
                        .onGloballyPositioned { boxC = it }
                        .pointerInput(full, prefix) {
                            if (full) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                if (grab(down) != Grab.HELD) return@awaitEachGesture
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val from = root?.localPositionOf(boxC!!, down.position) ?: down.position
                                at = from; ghost = at
                                val dropped = follow(down) { at = from + (it - down.position); ghost = at }
                                ghost = null
                                val gc = graphC
                                if (dropped) inGraph(at)?.let { q -> if (gc != null) set(cur + toPt(q, gc.size.width.toFloat(), gc.size.height.toFloat()), false) }
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(13.dp).clip(CircleShape).background(Color.White).border(2.5.dp, CURVE_JOINT, CircleShape))
                    Text("Joint", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                // the trash: drop a joint on it
                val tint = if (trashHot) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer
                Column(
                    Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                        .background(if (trashHot) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.errorContainer)
                        .onGloballyPositioned { trashC = it }
                        // a tap deletes the picked joint (the ends stay)
                        .clickable(enabled = (sel - 1) in inner.indices) {
                            val at = sel - 1
                            sel = -1
                            set(cur.filterIndexed { i, _ -> i != at }, false, curTypes.filterIndexed { i, _ -> i != at })
                        },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Filled.Delete, "Trash", Modifier.size(16.dp), tint = tint)
                    Text("Trash", fontSize = 9.sp, color = tint)
                }
                // the handle of the joint last touched: tap for the next kind
                val picked = (sel - 1).takeIf { it in inner.indices }
                Text(
                    picked?.let { CurveShapes.POINTS[curTypes[it] and 3] } ?: "Handle", fontSize = 9.sp, maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (picked == null) 0.4f else 1f),
                    modifier = Modifier.width(44.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable(enabled = picked != null) { set(cur, false, curTypes.mapIndexed { i, t -> if (i == picked) (t and 3.inv()) or ((t + 1) and 3) else t }) }
                        .padding(vertical = 4.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
            Spacer(Modifier.width(8.dp))
            val shape = RoundedCornerShape(8.dp)
            Canvas(
                Modifier.weight(1f).fillMaxHeight().clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest).border(1.dp, grid, shape)
                    .onGloballyPositioned { graphC = it }
                    .pointerInput(prefix) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val w = size.width.toFloat(); val h = size.height.toFloat()
                            // the joint under the finger, or a new one there
                            val near = cur.indices.minByOrNull { (toPx(cur[it], w, h) - down.position).getDistance() }
                                ?.takeIf { (toPx(cur[it], w, h) - down.position).getDistance() < hit } ?: -1
                            val how = grab(down)
                            // a tap on a fixed end picks it
                            val end = if (near >= 0) -1 else if ((toPx(Offset(0f, 0f), w, h) - down.position).getDistance() < hit) 0
                                else if ((toPx(Offset(1f, 1f), w, h) - down.position).getDistance() < hit) cur.size + 1 else -1
                            if (how == Grab.TAP && end >= 0) { sel = end; return@awaitEachGesture }
                            if (how == Grab.GONE || (near < 0 && cur.size >= maxInner)) return@awaitEachGesture
                            if (how == Grab.TAP) {
                                if (near >= 0) sel = near + 1 else { val p = toPt(down.position, w, h); sel = (cur + p).sortedBy { it.x }.indexOf(p) + 1; set(cur + p, false) }
                                return@awaitEachGesture
                            }
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val before = ed.mod()
                            var work = cur
                            // (their handles, in the same order as work)
                            val kinds = curTypes.toList() + CurveShapes.AUTO
                            val idx = if (near >= 0) near else { work = work + toPt(down.position, w, h); set(work, true, kinds); work.lastIndex }
                            var moved = false
                            held = work[idx]
                            val done = follow(down) { p ->
                                moved = true
                                work = work.toMutableList().also { it[idx] = toPt(p, w, h) }
                                held = work[idx]
                                set(work, true, kinds)
                                val r = root; val gc = graphC
                                trashHot = r != null && gc != null && onTrash(r.localPositionOf(gc, p))
                            }
                            val trash = trashHot
                            trashHot = false; held = null
                            // a second finger: a pan / zoom after all, the curve is as it was
                            if (!done) { ed.change(true) { mm, g -> withCurveOf(mm.copy(graph = g), n.id, before) }; ed.commit() }
                            else {
                                val gone = trash && moved
                                sel = if (gone) -1 else work.sortedBy { it.x }.indexOf(work[idx]) + 1
                                set(if (gone) work.filterIndexed { i, _ -> i != idx } else work, false, if (gone) kinds.filterIndexed { i, _ -> i != idx } else kinds)
                            }
                        }
                    },
            ) {
                val w = size.width; val h = size.height
                for (k in 1..3) {
                    val x = inset + (w - 2 * inset) * k / 4f; val y = inset + (h - 2 * inset) * k / 4f
                    drawLine(grid, Offset(x, inset), Offset(x, h - inset), 1f)
                    drawLine(grid, Offset(inset, y), Offset(w - inset, y), 1f)
                }
                // the diagonal: the value as it comes in
                drawLine(grid, toPx(Offset(0f, 0f), w, h), toPx(Offset(1f, 1f), w, h), 1.5f)
                fun line(of: List<Offset>, kinds: List<Int>) = Path().also { path ->
                    for (s in 0..64) {
                        val x = s / 64f
                        val p = toPx(Offset(x, curveAt(of, x, falloff, kinds, loop).coerceIn(0f, 1f)), w, h)
                        if (s == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                    }
                }
                for ((c, o, kinds) in others) drawPath(line(o, kinds), c.copy(alpha = 0.6f), style = Stroke(1.2f.dp.toPx()))
                drawPath(line(pts, types), accent, style = Stroke(2.dp.toPx()))
                (listOf(Offset(0f, 0f)) + inner + Offset(1f, 1f)).getOrNull(sel)?.let { drawCircle(accent, 9.dp.toPx(), toPx(it, w, h), style = Stroke(1.5f.dp.toPx())) }
                for (p in pts) {
                    val q = if (loop && p.x >= 0.999f) Offset(p.x, pts.first().y) else p
                    val c = toPx(q, w, h)
                    val end = q.x <= 0.001f || q.x >= 0.999f
                    drawCircle(Color.White, (if (end) 3f else 5f).dp.toPx(), c)
                    if (!end) drawCircle(CURVE_JOINT, (if (q == held) 8f else 5f).dp.toPx(), c, style = Stroke(2f.dp.toPx()))
                }
            }
        }
        FallSides(
            if (sel in 1..all.lastIndex) fallAt(sel - 1) else null, { setFall(sel - 1, it) },
            if (sel in 0 until all.lastIndex) fallAt(sel) else null, { setFall(sel, it) },
            Modifier.padding(top = 4.dp),
        )
      }
        ghost?.let { g ->
            val r = with(density) { 8.dp.toPx() }
            Box(
                Modifier.offset { IntOffset((g.x - r).roundToInt(), (g.y - r).roundToInt()) }
                    .size(16.dp).clip(CircleShape).background(Color.White).border(2.5.dp, CURVE_JOINT, CircleShape),
            )
        }
    }
}
private val CURVE_JOINT = Color(0xFFFFB300)
