package com.subspace.stickerlab.ui.editor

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
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.anim.FloatCurve
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.NodePlans
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.VisualMod

/** The Float curve node: its curve editor under its sliders. */
internal fun hasCurve(n: GNode) = n.type == FloatCurve.TYPE

/** The curve editor's height (card dp). */
internal const val CURVE_H = 150f

/** Float curve node [id]'s points (by index) as [m] has them. */
internal fun curvePoints(m: VisualMod, id: String): List<Offset> {
    val def = NodeLib.def(FloatCurve.TYPE)!!
    val n = NodePlans.prop(m, id, "n").coerceIn(2, FloatCurve.MAX)
    return (0 until n).map { i ->
        Offset(m.params["$id.px$i"] ?: def.input("px$i")!!.def[0], m.params["$id.py$i"] ?: def.input("py$i")!!.def[0])
    }
}

/** [m] with node [id]'s curve points [pts] (2 … [FloatCurve.MAX], each 0..1). */
internal fun withCurve(m: VisualMod, id: String, pts: List<Offset>): VisualMod {
    val s = pts.take(FloatCurve.MAX)
    if (s.size < 2) return m
    val p = m.params.filterKeys { k -> (0 until FloatCurve.MAX).none { k == "$id.px$it" || k == "$id.py$it" } && k != "$id.n" }.toMutableMap()
    p["$id.n"] = s.size.toFloat()
    s.forEachIndexed { i, o -> p["$id.px$i"] = o.x.coerceIn(0f, 1f); p["$id.py$i"] = o.y.coerceIn(0f, 1f) }
    return m.copy(params = p)
}

/** The curve (smooth: monotone cubic, or linear, as the node works it out), sampled at [x]. */
internal fun curveAt(pts: List<Offset>, x: Float, smooth: Boolean): Float {
    val s = pts.sortedBy { it.x }
    val n = s.size
    fun div(p: Float, q: Float) = p / (if (kotlin.math.abs(q) > 1e-6f) q else 1e-6f)
    val d = FloatArray(n - 1) { div(s[it + 1].y - s[it].y, s[it + 1].x - s[it].x) }
    val m = FloatArray(n)
    if (smooth) {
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
        if (!smooth) return a.y + (b.y - a.y) * t
        val t2 = t * t; val t3 = t2 * t
        return (2 * t3 - 3 * t2 + 1) * a.y + (t3 - 2 * t2 + t) * h * m[i - 1] + (-2 * t3 + 3 * t2) * b.y + (t3 - t2) * h * m[i]
    }
    return s.last().y
}

/**
 * The curve builder in the card (as the speed curves' one): drag a joint out of the Joint box onto
 * the graph, drag joints to shape it, onto the trash to delete; a touch on the graph away from the
 * joints puts one there. The ends stay at (0, 0) and (1, 1). Every position is the card's own (it
 * is zoomed with the canvas).
 */
@Composable
internal fun FloatCurveEditor(n: GNode, ed: NodeEd, m: VisualMod) {
    val pts = curvePoints(m, n.id)
    val smooth = ed.prop(n.id, "interp") == 1
    val accent = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val inner = pts.filter { it.x > 0.001f && it.x < 0.999f }.sortedBy { it.x }
    val cur by rememberUpdatedState(inner)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val inset = with(density) { 8.dp.toPx() }
    val hit = with(density) { 16.dp.toPx() }
    var root by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var graphC by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var trashC by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var trashHot by remember { mutableStateOf(false) }
    var ghost by remember { mutableStateOf<Offset?>(null) }
    val maxInner = FloatCurve.MAX - 2

    fun set(list: List<Offset>, live: Boolean) {
        val next = listOf(Offset(0f, 0f)) + list.sortedBy { it.x }.take(maxInner) + Offset(1f, 1f)
        ed.change(live) { mm, g -> withCurve(mm.copy(graph = g), n.id, next) }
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

    Box(Modifier.fillMaxWidth().height(CURVE_H.dp).padding(horizontal = 8.dp, vertical = 6.dp).onGloballyPositioned { root = it }.claimsCanvas()) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // the Joint box: drag one out onto the graph
                var at by remember { mutableStateOf(Offset.Zero) }
                var boxC by remember { mutableStateOf<LayoutCoordinates?>(null) }
                val full = inner.size >= maxInner
                Column(
                    Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (full) 0.4f else 1f))
                        .onGloballyPositioned { boxC = it }
                        .pointerInput(full) {
                            if (full) return@pointerInput
                            detectDragGestures(
                                onDragStart = { o -> at = root?.localPositionOf(boxC!!, o) ?: o; ghost = at },
                                onDragEnd = {
                                    ghost = null
                                    val gc = graphC
                                    inGraph(at)?.let { q -> if (gc != null) set(cur + toPt(q, gc.size.width.toFloat(), gc.size.height.toFloat()), false) }
                                },
                                onDragCancel = { ghost = null },
                            ) { ch, d -> ch.consume(); at += d; ghost = at }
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
                        .onGloballyPositioned { trashC = it },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Filled.Delete, "Trash", Modifier.size(16.dp), tint = tint)
                    Text("Trash", fontSize = 9.sp, color = tint)
                }
            }
            Spacer(Modifier.width(8.dp))
            val shape = RoundedCornerShape(8.dp)
            Canvas(
                Modifier.weight(1f).fillMaxHeight().clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest).border(1.dp, grid, shape)
                    .onGloballyPositioned { graphC = it }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            val w = size.width.toFloat(); val h = size.height.toFloat()
                            var work = cur
                            // grab the joint under the finger, or put a new one there
                            var idx = work.indices.minByOrNull { (toPx(work[it], w, h) - down.position).getDistance() }
                                ?.takeIf { (toPx(work[it], w, h) - down.position).getDistance() < hit } ?: -1
                            if (idx < 0) {
                                if (work.size >= maxInner) return@awaitEachGesture
                                work = work + toPt(down.position, w, h); idx = work.lastIndex
                                set(work, true)
                            }
                            var moved = false
                            while (true) {
                                val e = awaitPointerEvent()
                                val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) { ch.consume(); break }
                                if (ch.position != ch.previousPosition) {
                                    moved = true
                                    work = work.toMutableList().also { it[idx] = toPt(ch.position, w, h) }
                                    set(work, true)
                                    val r = root; val gc = graphC
                                    trashHot = r != null && gc != null && onTrash(r.localPositionOf(gc, ch.position))
                                }
                                ch.consume()
                            }
                            if (trashHot && moved) work = work.filterIndexed { i, _ -> i != idx }
                            trashHot = false
                            set(work, false)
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
                val path = Path()
                for (s in 0..64) {
                    val x = s / 64f
                    val p = toPx(Offset(x, curveAt(pts, x, smooth).coerceIn(0f, 1f)), w, h)
                    if (s == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                drawPath(path, accent, style = Stroke(2.dp.toPx()))
                for (q in pts) {
                    val c = toPx(q, w, h)
                    val end = q.x <= 0.001f || q.x >= 0.999f
                    drawCircle(Color.White, (if (end) 3f else 5f).dp.toPx(), c)
                    if (!end) drawCircle(CURVE_JOINT, 5f.dp.toPx(), c, style = Stroke(2f.dp.toPx()))
                }
            }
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
