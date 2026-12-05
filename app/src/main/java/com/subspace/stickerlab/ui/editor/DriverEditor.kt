package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.CurvePoint
import com.subspace.stickerlab.data.CurveShape
import com.subspace.stickerlab.data.DriveMode
import com.subspace.stickerlab.data.Drivers
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.ValueDriver
import com.subspace.stickerlab.ui.common.CompactSlider
import com.subspace.stickerlab.ui.common.CompactToggle
import com.subspace.stickerlab.ui.common.LabTracks
import com.subspace.stickerlab.ui.common.SectionDivider
import com.subspace.stickerlab.ui.common.Tracks
import kotlin.math.floor
import kotlin.math.hypot

private val JOINT = Color(0xFFFFB300)

/**
 * Property popup: a curve that drives the value at [path] over the loop ([ValueDriver]):
 * Multiply (slider value × curve) or Input (the curve across the slider's range).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DriverSection(path: String, doc: AnimDoc, vm: EditorViewModel) {
    if (!Drivers.drivable(doc, path)) return
    val dr = Drivers.of(doc, path)
    SectionDivider()
    CompactToggle("Curve over time ∿", dr != null) { v -> vm.setDriver(path, v) }
    if (dr == null) {
        Hint("Drives this value along the loop with a curve you draw: multiply the slider value by it, or let the curve be the value.")
        return
    }
    val index by vm.index.collectAsState()
    val t = index / doc.output.frames.coerceAtLeast(1).toFloat()
    val set: (Boolean, (ValueDriver) -> ValueDriver) -> Unit = { live, f -> vm.updateDriver(path, live, f) }
    CompactToggle("Curve active", dr.on) { v -> set(false) { it.copy(on = v) } }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        DriveMode.entries.forEach { m ->
            FilterChip(dr.mode == m, { set(false) { it.copy(mode = m) } }, label = { Text(m.label, fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
        }
        Spacer(Modifier.size(6.dp))
        CurveShape.entries.forEach { s ->
            FilterChip(dr.shape == s, { set(false) { it.copy(shape = s) } }, label = { Text(s.label, fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
        }
    }
    if (dr.mode == DriveMode.MULTIPLY) {
        CompactSlider("Gain", dr.gain, 0f..4f, 1f, { v -> set(true) { it.copy(gain = v) } }, vm::commit, "×%.2f", track = LabTracks.Speed)
    }
    CompactSlider("Repeats", dr.repeats.toFloat(), 1f..8f, 1f, { v -> set(true) { it.copy(repeats = Math.round(v)) } }, vm::commit, "%.0f× / loop", track = Tracks.Plain)
    TimeOffsetRow(dr.offset, { v -> set(true) { it.copy(offset = v) } }, vm::commit)

    val spec = Props.spec(doc, path)
    val top = if (dr.mode == DriveMode.MULTIPLY) "×%.2f".format(dr.gain) else spec?.let { (it.format ?: "%.2f").format(it.max) } ?: "1"
    val bottom = if (dr.mode == DriveMode.MULTIPLY) "×0" else spec?.let { (it.format ?: "%.2f").format(it.min) } ?: "0"
    ValueCurveGraph(dr, t, top, bottom) { pts, live -> set(live) { it.copy(points = pts) } }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ValueDriver.PRESETS.forEach { (name, pts) ->
            FilterChip(dr.points == pts, { set(false) { it.copy(points = pts) } }, label = { Text(name, fontSize = 10.sp) }, modifier = Modifier.height(28.dp))
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Now: curve %.2f".format(dr.curve(t)), fontSize = 11.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        TextButton(onClick = { vm.setDriver(path, false) }) {
            Icon(Icons.Filled.Delete, null, Modifier.size(16.dp)); Text(" Remove curve", fontSize = 12.sp)
        }
    }
    Hint(
        "Tap the graph to add a joint, drag joints to shape it; the selected joint can be deleted. Time runs → (one loop, " +
            "or one repeat), the end runs back into the start so the loop stays seamless. The slider keeps its value: " +
            if (dr.mode == DriveMode.MULTIPLY) "the curve multiplies it (top = ×gain)." else "in Input mode it is ignored, the curve is the value.",
    )
}

/** The curve of a [ValueDriver]: time → right, value ↑; tap = new joint, drag = move. */
@Composable
private fun ValueCurveGraph(dr: ValueDriver, t: Float, top: String, bottom: String, onChange: (List<CurvePoint>, Boolean) -> Unit) {
    val cur by rememberUpdatedState(dr)
    val change by rememberUpdatedState(onChange)
    var selected by remember { mutableIntStateOf(-1) }
    val accent = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val u = (t * dr.repeats.coerceAtLeast(1)).let { it - floor(it) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier.widthIn(max = 300.dp).fillMaxWidth().aspectRatio(2f)
                    .clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            val w = size.width.toFloat(); val h = size.height.toFloat()
                            fun toPt(o: Offset) = CurvePoint((o.x / w).coerceIn(0f, 0.995f), (1f - o.y / h).coerceIn(0f, 1f))
                            val hit = 24.dp.toPx()
                            var work = cur.points
                            var idx = work.indices.minByOrNull { i -> hypot(work[i].x * w - down.position.x, (1f - work[i].y) * h - down.position.y) }
                                ?.takeIf { i -> hypot(work[i].x * w - down.position.x, (1f - work[i].y) * h - down.position.y) < hit } ?: -1
                            if (idx < 0) {
                                work = work + toPt(down.position); idx = work.lastIndex
                                change(work, true)
                            }
                            selected = idx
                            while (true) {
                                val e = awaitPointerEvent()
                                val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) { ch.consume(); break }
                                if (ch.position != ch.previousPosition) {
                                    work = work.toMutableList().also { it[idx] = toPt(ch.position) }
                                    change(work, true)
                                }
                                ch.consume()
                            }
                            val moved = work[idx]
                            val sorted = work.sortedBy { it.x }
                            selected = sorted.indexOf(moved)
                            change(sorted, false)
                        }
                    },
            ) {
                val w = size.width; val h = size.height
                fun pt(x: Float, y: Float) = Offset(x * w, (1f - y) * h)
                for (i in 1..3) drawLine(grid, Offset(w * i / 4, 0f), Offset(w * i / 4, h), 1f)
                drawLine(grid, Offset(0f, h / 2), Offset(w, h / 2), 1f)
                val path = Path()
                val steps = 120
                for (i in 0..steps) {
                    val x = i / steps.toFloat()
                    val p = pt(x, ValueDriver.eval(cur.points, cur.shape, x))
                    if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                drawPath(path, accent, style = Stroke(3.dp.toPx()))
                drawLine(accent.copy(alpha = 0.4f), Offset(u * w, 0f), Offset(u * w, h), 2f)
                drawCircle(accent, 5.dp.toPx(), pt(u, ValueDriver.eval(cur.points, cur.shape, u)))
                cur.points.forEachIndexed { i, p ->
                    val c = pt(p.x, p.y)
                    drawCircle(Color.Black.copy(alpha = 0.5f), 8.5f.dp.toPx(), c)
                    drawCircle(if (i == selected) JOINT else Color.White, 7.dp.toPx(), c)
                    drawCircle(JOINT, 7.dp.toPx(), c, style = Stroke(2.5f.dp.toPx()))
                }
            }
        }
        androidx.compose.foundation.layout.Column(Modifier.padding(start = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(top, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            MiniButton(Icons.Filled.Delete, "Delete the selected joint", enabled = selected in dr.points.indices && dr.points.size > 1) {
                onChange(dr.points.filterIndexed { i, _ -> i != selected }, false); selected = -1
            }
            Text(bottom, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
