package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.slim
import com.subspace.stickerlab.data.CurveShapes
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.CurvePoint
import com.subspace.stickerlab.data.TimeCurve
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

private val JOINT = Color(0xFFFFB300)

/**
 * The speed curve builder, like the bone tool: drag joints out of the Joint box onto the graph
 * (time → right, progress ↑), drag them around, drop them on the trash to delete them. Joints are
 * joined in the order of their time, so a joint dropped between two others goes in between.
 * [time] = the current loop time (shown as a moving dot), [cycles] = cycles per loop of the motion.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CurveEditor(
    curve: TimeCurve,
    cycles: Int,
    time: Float,
    onChange: (TimeCurve, live: Boolean) -> Unit,
    /** Null = no "use for all" button. */
    onApplyAll: (() -> Unit)?,
    applyAllLabel: String = "Use for all motions",
    /** Copy this curve / paste the last copied one (null = no button). */
    onCopy: (() -> Unit)? = null,
    onPaste: (() -> Unit)? = null,
    /** Linear Path: where each point is reached (label, progress 0..1), marked on the graph. */
    markers: List<Pair<String, Float>> = emptyList(),
    /** Linear Path: the path itself, drawn small with where the element is on it now. */
    path: com.subspace.stickerlab.data.PathMotion? = null,
    /** The scene's keys, drawn on the graph (those switched on) and listed below it with a switch each. */
    keys: List<com.subspace.stickerlab.data.TimeMarker> = emptyList(),
    /** Where on the graph's time axis (0..1) a key at loop time t is: per cycle or over the whole loop. */
    keyTime: ((Float) -> Float)? = null,
    /** A new key at the frame shown (null = no button). */
    onAddMarker: (() -> Unit)? = null,
    /** A key switched on / off on the graphs. */
    onMarker: ((String, Boolean) -> Unit)? = null,
) {
    val cur by rememberUpdatedState(curve)
    val change by rememberUpdatedState(onChange)
    var editorRoot by remember { mutableStateOf(Offset.Zero) }
    var graphRoot by remember { mutableStateOf(Rect.Zero) }
    var trashRoot by remember { mutableStateOf(Rect.Zero) }
    var trashHot by remember { mutableStateOf(false) }
    var ghost by remember { mutableStateOf<Offset?>(null) }
    // the joint last touched: whose handle the chips below set
    var sel by remember { mutableIntStateOf(-1) }
    val hitPx = with(LocalDensity.current) { 28.dp.toPx() }
    val insetPx = with(LocalDensity.current) { GRAPH_INSET.toPx() }
    val ghostPx = with(LocalDensity.current) { 10.dp.toPx() }

    fun pointAt(root: Offset): CurvePoint? {
        if (!graphRoot.contains(root)) return null
        val m = GraphMap(graphRoot.width, graphRoot.height, insetPx)
        return CurvePoint(m.u(root.x - graphRoot.left).coerceIn(0.02f, 0.98f), m.v(root.y - graphRoot.top).coerceIn(0f, 1f))
    }

    Box(Modifier.fillMaxWidth().onGloballyPositioned { editorRoot = it.positionInRoot() }) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // the graph: time → right, progress ↑; the Joint box and the trash beside it
            val u = if (curve.perCycle) (time * cycles).let { it - floor(it) } else time
            val accent = MaterialTheme.colorScheme.primary
            val grid = MaterialTheme.colorScheme.outlineVariant
            Row(verticalAlignment = Alignment.CenterVertically) {
                JointTrashColumn(
                    trashHot,
                    onTrashBounds = { trashRoot = it },
                    onGhost = { ghost = it },
                    onDrop = { pos -> pointAt(pos)?.let { p -> val next = (cur.points + p).sortedBy { it.x }; sel = next.indexOf(p); change(cur.copy(points = next), false) } },
                    onDelete = if (sel !in curve.points.indices) null else ({ val at = sel; sel = -1; change(cur.copy(points = cur.points.filterIndexed { i, _ -> i != at }), false) }),
                )
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Canvas(
                        Modifier.widthIn(max = 280.dp).fillMaxWidth().aspectRatio(1.25f)
                            .clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .onGloballyPositioned { graphRoot = it.boundsInRoot() }
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    down.consume()
                                    val m = GraphMap(size.width.toFloat(), size.height.toFloat(), insetPx)
                                    fun toPt(o: Offset) = CurvePoint(m.u(o.x).coerceIn(0.02f, 0.98f), m.v(o.y).coerceIn(0f, 1f))
                                    var work = cur.points
                                    // grab the joint under the finger, or put a new one there
                                    var idx = m.nearest(work, down.position, hitPx)
                                    // (a fixed end: only picked)
                                    val end = if (idx >= 0) 0 else if ((m.at(0f, 0f) - down.position).getDistance() < hitPx) -2 else if ((m.at(1f, 1f) - down.position).getDistance() < hitPx) -3 else 0
                                    if (end != 0) { sel = end; return@awaitEachGesture }
                                    if (idx < 0) {
                                        work = work + toPt(down.position); idx = work.lastIndex
                                        change(cur.copy(points = work), true)
                                    }
                                    var moved = false
                                    while (true) {
                                        val e = awaitPointerEvent()
                                        val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!ch.pressed) { ch.consume(); break }
                                        if (ch.position != ch.previousPosition) {
                                            moved = true
                                            work = work.toMutableList().also { it[idx] = toPt(ch.position).copy(type = it[idx].type, fall = it[idx].fall) }
                                            change(cur.copy(points = work), true)
                                            trashHot = trashRoot.contains(graphRoot.topLeft + ch.position)
                                        }
                                        ch.consume()
                                    }
                                    val touched = if (trashHot && moved) null else work[idx]
                                    if (trashHot && moved) work = work.filterIndexed { i, _ -> i != idx }
                                    trashHot = false
                                    val next = work.sortedBy { it.x }
                                    sel = next.indexOf(touched)
                                    change(cur.copy(points = next), false)
                                }
                            },
                    ) {
                        drawCurve(curve, u, accent, grid, insetPx, markers)
                        (if (sel == -2) CurvePoint(0f, 0f) else if (sel == -3) CurvePoint(1f, 1f) else curve.points.getOrNull(sel))
                            ?.let { p -> drawCircle(accent, 12.dp.toPx(), GraphMap(size.width, size.height, insetPx).at(p.x, p.y), style = Stroke(2.dp.toPx())) }
                        // the keys: a line where each is, its name up it, the curve's value there
                        val kx = keyTime ?: { k: Float -> if (curve.perCycle) (k * cycles).let { it - floor(it) } else k }
                        drawMarkers(GraphMap(size.width, size.height, insetPx), keys, kx, { x -> curve.eval(x) }) { x -> "%.0f%%".format(curve.eval(x) * 100f) }
                    }
                }
            }
            if (onAddMarker != null || keys.isNotEmpty()) MarkerBar(keys, onAddMarker, onMarker)
            if (path != null && path.points.size >= 2) PathMiniMap(path, curve.eval(u), markers)
            Text(
                "Drag joints from the box onto the graph; they join in order of time. Drag them to shape the timing, " +
                    "onto the trash to delete. Steeper = faster; the duration stays the same.",
                fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp),
            )

            CurveOptions(
                curve.points.getOrNull(sel)?.type, { t -> change(curve.copy(points = curve.points.mapIndexed { i, p -> if (i == sel) p.copy(type = t) else p }), false) },
                curve.falloff, CurveShapes.FALLOFFS.indices.toList(), { change(curve.copy(falloff = it), false) },
                curve.loop, { change(curve.copy(loop = it), false) },
                // left of a joint: the part the one before it starts (the first: from the start)
                left = when {
                    sel == -3 -> curve.points.lastOrNull()?.fall ?: curve.startFall
                    sel in curve.points.indices -> if (sel == 0) curve.startFall else curve.points[sel - 1].fall
                    else -> null
                },
                onLeft = { f ->
                    val before = if (sel == -3) curve.points.lastIndex else sel - 1
                    change(if (before < 0) curve.copy(startFall = f) else curve.copy(points = curve.points.mapIndexed { i, p -> if (i == before) p.copy(fall = f) else p }), false)
                },
                right = if (sel == -2) curve.startFall else curve.points.getOrNull(sel)?.fall,
                onRight = { f -> change(if (sel == -2) curve.copy(startFall = f) else curve.copy(points = curve.points.mapIndexed { i, p -> if (i == sel) p.copy(fall = f) else p }), false) },
            )

            // where the motion is now: linear (gray) vs. with the curve (accent)
            Box(
                Modifier.fillMaxWidth().height(14.dp).padding(horizontal = 4.dp)
                    .clip(RoundedCornerShape(7.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Canvas(Modifier.fillMaxWidth().height(14.dp)) {
                    val r = size.height / 2 - 1
                    fun x(v: Float) = r + v * (size.width - 2 * r)
                    drawCircle(Color.Gray.copy(alpha = 0.5f), r * 0.6f, Offset(x(u), size.height / 2))
                    drawCircle(accent, r, Offset(x(curve.eval(u)), size.height / 2))
                }
            }
            Text(
                "Dot = progress of the motion now (gray = without the curve)" + if (curve.perCycle && cycles > 1) ", in each of its $cycles cycles." else ".",
                fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp),
            )

            // the presets as their curves, in one bar
            com.subspace.stickerlab.ui.common.SegmentedCells(
                TimeCurve.PRESETS.size, { curve.points == TimeCurve.PRESETS[it].second.points }, height = 34.dp,
                onClick = { change(curve.copy(points = TimeCurve.PRESETS[it].second.points), false) },
            ) { i, sel ->
                CurveIcon(
                    TimeCurve.PRESETS[i].second, Modifier.fillMaxWidth().height(22.dp).padding(horizontal = 2.dp),
                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                com.subspace.stickerlab.ui.common.ChoiceBar(listOf(true, false), { it == curve.perCycle }, { if (it) "Each cycle" else "Whole loop" }, Modifier.weight(1f)) { change(curve.copy(perCycle = it), false) }
                onCopy?.let { MiniButton(androidx.compose.material.icons.Icons.Filled.ContentCopy, "Copy this curve") { it() } }
                onPaste?.let { MiniButton(androidx.compose.material.icons.Icons.Filled.ContentPaste, "Paste the copied curve") { it() } }
                onApplyAll?.let { TextButton(onClick = it) { Text(applyAllLabel, fontSize = 11.sp) } }
            }
        }
        ghost?.let { g ->
            Box(
                Modifier.offset { IntOffset((g.x - editorRoot.x - ghostPx).roundToInt(), (g.y - editorRoot.y - ghostPx).roundToInt()) }
                    .size(20.dp).clip(CircleShape).background(Color.White).border(3.dp, JOINT, CircleShape),
            )
        }
    }
}

/**
 * What a curve editor offers below its graph: the handle of the joint last touched ([type], null =
 * none), the falloff between joints (one of [falloffs], indices of [CurveShapes.FALLOFFS]) and
 * whether the loop is closed.
 */
@Composable
internal fun CurveOptions(
    type: Int?, onType: (Int) -> Unit, falloff: Int, falloffs: List<Int>, onFalloff: (Int) -> Unit, loop: Boolean, onLoop: (Boolean) -> Unit,
    /** The falloff left and right of the picked joint (-1 = the curve's; null = no part on that side, or none picked). */
    left: Int? = null, onLeft: (Int) -> Unit = {}, right: Int? = null, onRight: (Int) -> Unit = {},
) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Joint", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, end = 2.dp))
        CurveShapes.POINTS.forEachIndexed { i, label ->
            CurveChip(label, on = type == i, enabled = type != null) { onType(i) }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Falloff", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
        Box {
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable { open = true }.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FallIcon(falloff)
                Text(CurveShapes.FALLOFFS.getOrElse(falloff) { "?" } + " ▾", fontSize = 11.sp, maxLines = 1)
            }
            DropdownMenu(open, { open = false }) {
                for (i in falloffs) DropdownMenuItem(
                    text = { Text(CurveShapes.FALLOFFS[i], fontSize = 13.sp) }, leadingIcon = { FallIcon(i, Modifier.size(36.dp, 26.dp)) },
                    onClick = { open = false; onFalloff(i) },
                )
            }
        }
        Spacer(Modifier.weight(1f))
        CurveChip(if (loop) "Loop closed ✓" else "Close the loop", on = loop) { onLoop(!loop) }
    }
    FallSides(left, onLeft, right, onRight)
}

/** One row: the falloff of the part left of the picked joint and of the one right of it. */
@Composable
internal fun FallSides(left: Int?, onLeft: (Int) -> Unit, right: Int?, onRight: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FallSide("◀ Left", left, onLeft, Modifier.weight(1f))
        FallSide("Right ▶", right, onRight, Modifier.weight(1f))
    }
}

@Composable
private fun FallSide(title: String, fall: Int?, onFall: (Int) -> Unit, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable(enabled = fall != null) { open = true }.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            if (fall != null && fall >= 0) FallIcon(fall, Modifier.padding(end = 4.dp).size(20.dp, 14.dp))
            Text(
                title + if (fall == null) "" else ": " + CurveShapes.FALLOFFS.getOrElse(fall) { "as curve" } + " ▾", fontSize = 11.sp, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (fall == null) 0.35f else 1f),
            )
        }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem(text = { Text("As curve", fontSize = 13.sp) }, onClick = { open = false; onFall(-1) })
            CurveShapes.FALLOFFS.forEachIndexed { i, l ->
                DropdownMenuItem(text = { Text(l, fontSize = 13.sp) }, leadingIcon = { FallIcon(i, Modifier.size(36.dp, 26.dp)) }, onClick = { open = false; onFall(i) })
            }
        }
    }
}

@Composable
private fun CurveChip(label: String, on: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        label, fontSize = 11.sp, maxLines = 1,
        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.4f),
        modifier = Modifier.clip(RoundedCornerShape(12.dp))
            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** Linear Path in small: its line, its points (labels) and where the element is at progress [progress] of a cycle. */
@Composable
private fun PathMiniMap(path: com.subspace.stickerlab.data.PathMotion, progress: Float, markers: List<Pair<String, Float>>) {
    val line = remember(path) { com.subspace.stickerlab.anim.SpecialMotion.outline(path) }
    val accent = MaterialTheme.colorScheme.primary
    val bg = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(10.dp)).background(bg)) {
        val xs = line.map { it.first }; val ys = line.map { it.second }
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val pad = 14.dp.toPx()
        val k = minOf((size.width - 2 * pad) / (maxX - minX).coerceAtLeast(1e-3f), (size.height - 2 * pad) / (maxY - minY).coerceAtLeast(1e-3f))
        val ox = (size.width - (maxX - minX) * k) / 2 - minX * k
        val oy = (size.height - (maxY - minY) * k) / 2 - minY * k
        fun at(x: Float, y: Float) = Offset(ox + x * k, oy + y * k)
        val p = Path()
        line.forEachIndexed { i, (x, y) -> val o = at(x, y); if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y) }
        drawPath(p, JOINT.copy(alpha = 0.7f), style = Stroke(2.dp.toPx()))
        val label = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = 10.dp.toPx() }
        path.points.forEachIndexed { i, pt ->
            val o = at(pt.x, pt.y)
            drawCircle(JOINT, 4.dp.toPx(), o)
            drawContext.canvas.nativeCanvas.drawText("P${i + 1}", o.x + 5.dp.toPx(), o.y - 4.dp.toPx(), label)
        }
        // where the element is now (the speed curve applied)
        com.subspace.stickerlab.anim.SpecialMotion.path(path.copy(on = true, repeats = 1, timing = TimeCurve()), progress.coerceIn(0f, 0.9999f))?.let { pose ->
            drawCircle(Color.White, 6.dp.toPx(), at(pose.x, pose.y))
            drawCircle(accent, 4.5.dp.toPx(), at(pose.x, pose.y))
        }
    }
}

internal fun DrawScope.drawCurve(curve: TimeCurve, u: Float, accent: Color, grid: Color, inset: Float = 0f, markers: List<Pair<String, Float>> = emptyList()) {
    val m = GraphMap(size.width, size.height, inset)
    fun pt(x: Float, y: Float) = m.at(x, y)
    m.drawFrame(this, grid, rows = 4)
    // path points: at which progress each is reached, and when (where the curve gets there)
    if (markers.isNotEmpty()) {
        val label = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFB300.toInt(); textSize = 9.dp.toPx() }
        for ((name, y) in markers) {
            drawLine(JOINT.copy(alpha = 0.3f), pt(0f, y), pt(1f, y), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f)))
            var x = y
            for (i in 0..200) { val xx = i / 200f; if (curve.eval(xx) >= y - 1e-4f) { x = xx; break } }
            drawCircle(JOINT.copy(alpha = 0.8f), 3.dp.toPx(), pt(x, y))
            drawContext.canvas.nativeCanvas.drawText(name, m.x(0f) + 2.dp.toPx(), m.y(y) - 2.dp.toPx(), label)
        }
    }
    // linear reference
    drawLine(Color.Gray.copy(alpha = 0.6f), pt(0f, 0f), pt(1f, 1f), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
    // connections in order of time (the "bones" between the joints)
    val nodes = listOf(CurvePoint(0f, 0f)) + curve.points.sortedBy { it.x } + CurvePoint(1f, 1f)
    for (i in 0 until nodes.lastIndex) drawLine(JOINT.copy(alpha = 0.35f), pt(nodes[i].x, nodes[i].y), pt(nodes[i + 1].x, nodes[i + 1].y), 3f)
    // the curve
    val path = Path()
    val steps = 80
    for (i in 0..steps) {
        val x = i / steps.toFloat()
        val p = pt(x, curve.eval(x))
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    drawPath(path, accent, style = Stroke(3.dp.toPx()))
    // now
    drawLine(accent.copy(alpha = 0.4f), Offset(m.x(u), 0f), Offset(m.x(u), size.height), 2f)
    drawCircle(accent, 5.dp.toPx(), pt(u, curve.eval(u)))
    // the fixed ends and the joints
    for (e in listOf(pt(0f, 0f), pt(1f, 1f))) drawCircle(Color.Gray, 4.dp.toPx(), e)
    for (p in curve.points) drawJoint(pt(p.x, p.y))
}

/** Space around the graph's area inside its box, so joints at the edges stay whole and easy to grab. */
internal val GRAPH_INSET = 14.dp

/**
 * Maps a curve graph (x, y in 0..1, y up) into a box of [w] × [h] pixels with [inset] pixels of
 * room on every side, and back.
 */
internal class GraphMap(val w: Float, val h: Float, val inset: Float) {
    private val iw = (w - 2 * inset).coerceAtLeast(1f)
    private val ih = (h - 2 * inset).coerceAtLeast(1f)
    fun x(u: Float) = inset + u * iw
    fun y(v: Float) = inset + (1f - v) * ih
    fun at(u: Float, v: Float) = Offset(x(u), y(v))
    fun u(px: Float) = (px - inset) / iw
    fun v(py: Float) = 1f - (py - inset) / ih

    /** The joint of [pts] closest to [o] within [hit] pixels; -1 = none. */
    fun nearest(pts: List<CurvePoint>, o: Offset, hit: Float): Int {
        val i = pts.indices.minByOrNull { (at(pts[it].x, pts[it].y) - o).getDistance() } ?: return -1
        return if ((at(pts[i].x, pts[i].y) - o).getDistance() < hit) i else -1
    }

    /** The grid (quarters across, [rows] rows) and the graph area's outline. */
    fun drawFrame(d: DrawScope, grid: Color, rows: Int) {
        for (i in 1..3) d.drawLine(grid, Offset(x(i / 4f), y(0f)), Offset(x(i / 4f), y(1f)), 1f)
        for (i in 1 until rows) d.drawLine(grid, Offset(x(0f), y(i / rows.toFloat())), Offset(x(1f), y(i / rows.toFloat())), 1f)
        d.drawRect(grid, Offset(x(0f), y(1f)), androidx.compose.ui.geometry.Size(iw, ih), style = Stroke(1.5f))
    }
}

/** A joint: white dot with an amber ring and a soft shadow. */
internal fun DrawScope.drawJoint(c: Offset) {
    drawCircle(Color.Black.copy(alpha = 0.45f), 9.5f.dp.toPx(), c)
    drawCircle(Color.White, 8.dp.toPx(), c)
    drawCircle(JOINT, 8.dp.toPx(), c, style = Stroke(2.5f.dp.toPx()))
}

/**
 * The Joint box (drag a joint out of it onto a graph) above the trash (drop a joint on it), side
 * by side with the graph. Positions are in root coordinates.
 */
@Composable
internal fun JointTrashColumn(
    trashHot: Boolean,
    onTrashBounds: (Rect) -> Unit,
    onGhost: (Offset?) -> Unit,
    onDrop: (Offset) -> Unit,
    /** Set = a joint is picked: tapping the trash deletes it. */
    onDelete: (() -> Unit)? = null,
) {
    val ghost by rememberUpdatedState(onGhost)
    val drop by rememberUpdatedState(onDrop)
    var boxPos by remember { mutableStateOf(Offset.Zero) }
    var pos by remember { mutableStateOf(Offset.Zero) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .onGloballyPositioned { boxPos = it.positionInRoot() }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { o -> pos = boxPos + o; ghost(pos) },
                        onDragEnd = { drop(pos); ghost(null) },
                        onDragCancel = { ghost(null) },
                    ) { ch, d -> ch.consume(); pos += d; ghost(pos) }
                },
        ) {
            Box(Modifier.size(18.dp).clip(CircleShape).background(Color.White).border(3.dp, JOINT, CircleShape))
            Text("Joint", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                .background(if (trashHot) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.errorContainer)
                .onGloballyPositioned { onTrashBounds(it.boundsInRoot()) }
                .clickable(enabled = onDelete != null) { onDelete?.invoke() },
        ) {
            val tint = if (trashHot) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer
            Icon(Icons.Filled.Delete, "Trash", Modifier.size(20.dp), tint = tint)
            Text("Trash", fontSize = 10.sp, color = tint)
        }
    }
}

/** A tiny picture of falloff [f] ([CurveShapes.FALLOFFS]): the way from one joint (left, low) to the next. */
@Composable
internal fun FallIcon(f: Int, modifier: Modifier = Modifier.size(22.dp, 16.dp), color: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier) {
        val pad = 2.dp.toPx()
        fun at(x: Float, y: Float) = Offset(pad + x * (size.width - 2 * pad), pad + (1f - y) * (size.height - 2 * pad))
        // Smooth runs through its neighbors: shown with a joint in the middle
        val smooth = if (f == CurveShapes.SMOOTH) TimeCurve(listOf(CurvePoint(0.35f, 0.72f))) else null
        val path = Path()
        for (i in 0..24) {
            val x = i / 24f
            val y = smooth?.eval(x) ?: if (f == CurveShapes.CONSTANT) (if (i == 24) 1f else 0f) else CurveShapes.ease(f, x)
            val p = at(x, y)
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(path, color, style = Stroke(1.5.dp.toPx()))
        for (o in listOfNotNull(at(0f, 0f), at(1f, 1f), if (smooth != null) at(0.35f, 0.72f) else null)) drawCircle(color, 1.8.dp.toPx(), o)
    }
}

/** A tiny picture of a speed curve. */
@Composable
fun CurveIcon(curve: TimeCurve, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier) {
        val path = Path()
        for (i in 0..24) {
            val x = i / 24f
            val p = Offset(x * size.width, (1f - curve.eval(x)) * size.height)
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(path, color, style = Stroke(1.5.dp.toPx()))
    }
}

/**
 * "Time offset": how much later in the loop something runs (share of the loop; it wraps around,
 * so the loop stays seamless). [path] = its property path (copy / paste / link / curve), if any.
 */
@Composable
internal fun TimeOffsetRow(value: Float, onChange: (Float) -> Unit, onCommit: () -> Unit, path: String? = null, clip: com.subspace.stickerlab.ui.common.Clip? = null) {
    // as a clip on a timeline that is dragged to its place
    if (clip != null && com.subspace.stickerlab.ui.common.LocalBubbles.current) { com.subspace.stickerlab.ui.common.ClipSlider("Time offset", value, clip, path, onChange, onCommit); return }
    com.subspace.stickerlab.ui.common.CompactSlider(
        "Time offset", value, 0f..1f, 0f, onChange, onCommit, "%.2f loop",
        icon = Icons.Filled.ShowChart, track = com.subspace.stickerlab.ui.common.Tracks.Plain, propPath = path,
    )
}

/** Motion tab: a row that shows a motion's speed curve and opens the builder. */
@Composable
fun TimingRow(curve: TimeCurve, onOpen: () -> Unit) {
    Row(
        Modifier.slim(150, 34).fillMaxWidth().height(34.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onOpen).padding(start = 2.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // (the curve itself is at its end)
        if (!com.subspace.stickerlab.ui.common.LocalBubbles.current) { Icon(Icons.Filled.ShowChart, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.width(6.dp)) }
        Text("Speed curve", fontSize = 12.sp, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f))
        Text(
            (curve.presetName ?: "Own curve") + if (!curve.isLinear && !curve.perCycle) " · whole loop" else "",
            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp), fontSize = 11.sp, color = if (curve.isLinear) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(6.dp))
        CurveIcon(
            curve, Modifier.size(width = 34.dp, height = 22.dp).clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(3.dp),
        )
    }
}

/**
 * The keys on a curve graph [m]: for each switched on, a line at its time ([keyX]: loop time → the
 * graph's time axis), its name written up the line at the top, and at the curve ([valueY]: graph
 * height 0..1 at a time) a dot with [valueText] of what the curve reaches there.
 */
internal fun DrawScope.drawMarkers(
    m: GraphMap,
    keys: List<com.subspace.stickerlab.data.TimeMarker>,
    keyX: (Float) -> Float,
    valueY: (Float) -> Float,
    valueText: (Float) -> String,
) {
    if (keys.none { it.on }) return
    val name = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 9.dp.toPx(); isFakeBoldText = true }
    val value = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = 9.dp.toPx(); color = android.graphics.Color.WHITE }
    val shade = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xAA000000.toInt() }
    val nc = drawContext.canvas.nativeCanvas
    for (k in keys) {
        if (!k.on) continue
        val col = Color(k.color)
        val x = keyX(k.time).coerceIn(0f, 1f)
        val px = m.x(x)
        drawLine(col.copy(alpha = 0.85f), Offset(px, m.y(1f)), Offset(px, m.y(0f)), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
        // the name, written upwards along the line at the top
        name.color = k.color
        nc.save()
        nc.rotate(-90f, px - 2.dp.toPx(), m.y(1f))
        nc.drawText(k.name, px - 2.dp.toPx() - name.measureText(k.name), m.y(1f), name)
        nc.restore()
        // the value the curve reaches there
        val y = valueY(x)
        val at = m.at(x, y)
        drawCircle(Color.White, 4.dp.toPx(), at)
        drawCircle(col, 3.dp.toPx(), at)
        val txt = valueText(x)
        val tw = value.measureText(txt)
        val tx = (at.x + 5.dp.toPx()).coerceAtMost(size.width - tw - 2.dp.toPx())
        val ty = at.y - 5.dp.toPx()
        nc.drawRoundRect(tx - 2.dp.toPx(), ty - value.textSize, tx + tw + 2.dp.toPx(), ty + 3.dp.toPx(), 4.dp.toPx(), 4.dp.toPx(), shade)
        nc.drawText(txt, tx, ty, value)
    }
}

/** The scene's markers under a curve graph: each with its color, tap = shown on the graphs or not; + Marker at the frame shown. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MarkerBar(
    keys: List<com.subspace.stickerlab.data.TimeMarker>,
    onAddMarker: (() -> Unit)?,
    onMarker: ((String, Boolean) -> Unit)?,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
        Text("Markers", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterVertically))
        keys.sortedBy { it.time }.forEach { k ->
            FilterChip(
                k.on, { onMarker?.invoke(k.id, !k.on) },
                label = { Text(k.name + "  " + "%.0f%%".format(k.time * 100f), fontSize = 11.sp, maxLines = 1) },
                leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(Color(k.color).copy(alpha = if (k.on) 1f else 0.35f))) },
                modifier = Modifier.height(28.dp),
            )
        }
        onAddMarker?.let { add -> TextButton(onClick = add, modifier = Modifier.height(30.dp)) { Text("+ Marker here", fontSize = 11.sp) } }
    }
}
