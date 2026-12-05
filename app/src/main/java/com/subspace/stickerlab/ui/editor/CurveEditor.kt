package com.subspace.stickerlab.ui.editor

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
    onApplyAll: () -> Unit,
    applyAllLabel: String = "Use for all motions",
    /** Copy this curve / paste the last copied one (null = no button). */
    onCopy: (() -> Unit)? = null,
    onPaste: (() -> Unit)? = null,
) {
    val cur by rememberUpdatedState(curve)
    val change by rememberUpdatedState(onChange)
    var editorRoot by remember { mutableStateOf(Offset.Zero) }
    var graphRoot by remember { mutableStateOf(Rect.Zero) }
    var trashRoot by remember { mutableStateOf(Rect.Zero) }
    var trashHot by remember { mutableStateOf(false) }
    var ghost by remember { mutableStateOf<Offset?>(null) }
    val hitPx = with(LocalDensity.current) { 26.dp.toPx() }
    val ghostPx = with(LocalDensity.current) { 10.dp.toPx() }

    fun pointAt(root: Offset): CurvePoint? {
        if (!graphRoot.contains(root)) return null
        return CurvePoint(
            ((root.x - graphRoot.left) / graphRoot.width).coerceIn(0.02f, 0.98f),
            (1f - (root.y - graphRoot.top) / graphRoot.height).coerceIn(0f, 1f),
        )
    }

    Box(Modifier.fillMaxWidth().onGloballyPositioned { editorRoot = it.positionInRoot() }) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // the joint box: drag a joint out of it onto the graph
                var boxPos by remember { mutableStateOf(Offset.Zero) }
                var pos by remember { mutableStateOf(Offset.Zero) }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .onGloballyPositioned { boxPos = it.positionInRoot() }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { o -> pos = boxPos + o; ghost = pos },
                                onDragEnd = {
                                    pointAt(pos)?.let { p -> change(cur.copy(points = (cur.points + p).sortedBy { it.x }), false) }
                                    ghost = null
                                },
                                onDragCancel = { ghost = null },
                            ) { ch, d -> ch.consume(); pos += d; ghost = pos }
                        },
                ) {
                    Box(Modifier.size(18.dp).clip(CircleShape).background(Color.White).border(3.dp, JOINT, CircleShape))
                    Text("Joint", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                // the trash: drop a joint on it
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (trashHot) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.errorContainer)
                        .onGloballyPositioned { trashRoot = it.boundsInRoot() },
                ) {
                    val tint = if (trashHot) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onErrorContainer
                    Icon(Icons.Filled.Delete, "Trash", Modifier.size(20.dp), tint = tint)
                    Text("Trash", fontSize = 10.sp, color = tint)
                }
                Text(
                    "Drag joints from the box onto the graph; they join in order of time. Drag them to shape the timing, " +
                        "onto the trash to delete. Steeper = faster; the duration stays the same.",
                    fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                )
            }

            // the graph: time → right, progress ↑
            val u = if (curve.perCycle) (time * cycles).let { it - floor(it) } else time
            val accent = MaterialTheme.colorScheme.primary
            val grid = MaterialTheme.colorScheme.outlineVariant
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Canvas(
                    Modifier.widthIn(max = 260.dp).fillMaxWidth().aspectRatio(1.25f)
                        .clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .onGloballyPositioned { graphRoot = it.boundsInRoot() }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                down.consume()
                                val w = size.width.toFloat(); val h = size.height.toFloat()
                                fun toPt(o: Offset) = CurvePoint((o.x / w).coerceIn(0.02f, 0.98f), (1f - o.y / h).coerceIn(0f, 1f))
                                var work = cur.points
                                // grab the joint under the finger, or put a new one there
                                var idx = work.indices.minByOrNull { i -> hypot(work[i].x * w - down.position.x, (1f - work[i].y) * h - down.position.y) }
                                    ?.takeIf { i -> hypot(work[i].x * w - down.position.x, (1f - work[i].y) * h - down.position.y) < hitPx } ?: -1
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
                                        work = work.toMutableList().also { it[idx] = toPt(ch.position) }
                                        change(cur.copy(points = work), true)
                                        trashHot = trashRoot.contains(graphRoot.topLeft + ch.position)
                                    }
                                    ch.consume()
                                }
                                if (trashHot && moved) work = work.filterIndexed { i, _ -> i != idx }
                                trashHot = false
                                change(cur.copy(points = work.sortedBy { it.x }), false)
                            }
                        },
                ) { drawCurve(curve, u, accent, grid) }
            }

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

            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                TimeCurve.PRESETS.forEach { (name, p) ->
                    FilterChip(
                        curve.points == p.points, { change(curve.copy(points = p.points), false) },
                        label = { Text(name, fontSize = 10.sp) },
                        leadingIcon = { CurveIcon(p, Modifier.size(16.dp)) },
                        modifier = Modifier.height(28.dp),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(curve.perCycle, { change(curve.copy(perCycle = true), false) }, label = { Text("Each cycle", fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
                FilterChip(!curve.perCycle, { change(curve.copy(perCycle = false), false) }, label = { Text("Whole loop", fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
                Spacer(Modifier.weight(1f))
                onCopy?.let { MiniButton(androidx.compose.material.icons.Icons.Filled.ContentCopy, "Copy this curve") { it() } }
                onPaste?.let { MiniButton(androidx.compose.material.icons.Icons.Filled.ContentPaste, "Paste the copied curve") { it() } }
                TextButton(onClick = onApplyAll) { Text(applyAllLabel, fontSize = 11.sp) }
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

private fun DrawScope.drawCurve(curve: TimeCurve, u: Float, accent: Color, grid: Color) {
    val w = size.width; val h = size.height
    fun pt(x: Float, y: Float) = Offset(x * w, (1f - y) * h)
    for (i in 1..3) {
        drawLine(grid, Offset(w * i / 4, 0f), Offset(w * i / 4, h), 1f)
        drawLine(grid, Offset(0f, h * i / 4), Offset(w, h * i / 4), 1f)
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
    drawLine(accent.copy(alpha = 0.4f), Offset(u * w, 0f), Offset(u * w, h), 2f)
    drawCircle(accent, 5.dp.toPx(), pt(u, curve.eval(u)))
    // the fixed ends and the joints
    for (e in listOf(pt(0f, 0f), pt(1f, 1f))) drawCircle(Color.Gray, 4.dp.toPx(), e)
    for (p in curve.points) {
        val c = pt(p.x, p.y)
        drawCircle(Color.Black.copy(alpha = 0.5f), 8.5f.dp.toPx(), c)
        drawCircle(Color.White, 7.dp.toPx(), c)
        drawCircle(JOINT, 7.dp.toPx(), c, style = Stroke(2.5f.dp.toPx()))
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
fun TimeOffsetRow(value: Float, onChange: (Float) -> Unit, onCommit: () -> Unit, path: String? = null) {
    com.subspace.stickerlab.ui.common.CompactSlider(
        "Time offset", value, 0f..1f, 0f, onChange, onCommit, "%.2f loop",
        icon = Icons.Filled.ShowChart, track = com.subspace.stickerlab.ui.common.Tracks.Plain, propPath = path,
    )
}

/** Motion tab: a row that shows a motion's speed curve and opens the builder. */
@Composable
fun TimingRow(curve: TimeCurve, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onOpen).padding(start = 2.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.ShowChart, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Text("Speed curve", fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(
            (curve.presetName ?: "Own curve") + if (!curve.isLinear && !curve.perCycle) " · whole loop" else "",
            fontSize = 11.sp, color = if (curve.isLinear) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(6.dp))
        CurveIcon(
            curve, Modifier.size(width = 34.dp, height = 22.dp).clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(3.dp),
        )
    }
}
