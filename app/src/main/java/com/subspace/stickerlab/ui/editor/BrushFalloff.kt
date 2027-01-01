package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.Touch
import com.subspace.stickerlab.ui.common.dragOn
import com.subspace.stickerlab.ui.common.restFirst
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.BrushFalloff
import com.subspace.stickerlab.data.CurvePoint
import com.subspace.stickerlab.data.CurveShapes
import com.subspace.stickerlab.data.TimeCurve

/** A brush cut through its middle: how strong it is from rim to rim ([curve]: rim 0, center 1). */
@Composable
internal fun FalloffIcon(curve: TimeCurve, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) = Canvas(modifier) {
    val line = Path()
    for (i in 0..40) {
        val x = i / 40f
        val y = curve.eval(1f - kotlin.math.abs(2f * x - 1f))
        if (i == 0) line.moveTo(0f, size.height * (1f - y)) else line.lineTo(x * size.width, size.height * (1f - y))
    }
    drawPath(line, color.copy(alpha = 0.25f))
    drawPath(line, color, style = Stroke(1.5.dp.toPx()))
}

/**
 * The weight brush's falloff: ready-made ones, or its curve (rim left, center right; up = stronger) shaped by joints. Tap the
 * graph for a joint, drag it, drag it off the graph to delete it. Beside it the brush as it paints.
 */
@Composable
internal fun FalloffEditor(curve: TimeCurve, onChange: (TimeCurve) -> Unit) {
    val cur by rememberUpdatedState(curve)
    val change by rememberUpdatedState(onChange)
    var sel by remember { mutableIntStateOf(-1) }
    val accent = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        com.subspace.stickerlab.ui.common.SegmentedCells(
            BrushFalloff.PRESETS.size, { curve == BrushFalloff.PRESETS[it].second }, height = 44.dp,
            onClick = { sel = -1; change(BrushFalloff.PRESETS[it].second) },
        ) { i, on ->
            val ink = if (on) MaterialTheme.colorScheme.onPrimary else accent
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FalloffIcon(BrushFalloff.PRESETS[i].second, Modifier.size(32.dp, 16.dp), ink)
                Text(BrushFalloff.PRESETS[i].first, fontSize = 9.sp, maxLines = 1, color = ink)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f, fill = false).widthIn(max = 260.dp)) {
                Canvas(
                    Modifier.fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .semantics { contentDescription = "Falloff graph" }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false); val touch = restFirst(down); if (touch == Touch.LEFT) return@awaitEachGesture
                                val before = cur
                                val m = GraphMap(size.width.toFloat(), size.height.toFloat(), GRAPH_INSET.toPx())
                                fun toPt(o: Offset) = CurvePoint(m.u(o.x).coerceIn(0.02f, 0.98f), m.v(o.y).coerceIn(0f, 1f))
                                var base = cur
                                var work = cur.points
                                var at = m.nearest(work, down.position, 28.dp.toPx())
                                if (at < 0) {
                                    val p = toPt(down.position)
                                    // a ready-made one without joints: some along it first, so it keeps its shape
                                    if (work.isEmpty()) work = listOf(0.25f, 0.5f, 0.75f).filter { kotlin.math.abs(it - p.x) > 0.15f }.map { CurvePoint(it, cur.eval(it)) }
                                    base = cur.copy(falloff = CurveShapes.SMOOTH)
                                    work = work + p; at = work.lastIndex
                                    change(base.copy(points = work))
                                }
                                val off = 24.dp.toPx()
                                fun gone(o: Offset) = o.x < -off || o.y < -off || o.x > size.width + off || o.y > size.height + off
                                var out = false
                                val swiped = touch == Touch.DRAG && dragOn(down) { p ->
                                    out = gone(p)
                                    work = work.toMutableList().also { it[at] = toPt(p).copy(type = it[at].type, fall = it[at].fall) }
                                    change(base.copy(points = if (out) work.filterIndexed { i, _ -> i != at } else work))
                                }
                                // a quick short swipe was meant for the list: as it was
                                if (swiped && !out) { change(before); return@awaitEachGesture }
                                val touched = work[at]
                                val next = (if (out) work - touched else work).sortedBy { it.x }
                                sel = if (out) -1 else next.indexOf(touched)
                                change(base.copy(points = next))
                            }
                        },
                ) {
                    drawCurve(curve, 1f, accent, grid, GRAPH_INSET.toPx())
                    curve.points.getOrNull(sel)?.let { p -> drawCircle(accent, 12.dp.toPx(), GraphMap(size.width, size.height, GRAPH_INSET.toPx()).at(p.x, p.y), style = Stroke(2.dp.toPx())) }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    for (t in listOf("Rim", "Center")) Text(t, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(84.dp)) {
                    val stops = Array(33) { i -> i / 32f to accent.copy(alpha = curve.eval(1f - i / 32f).coerceIn(0f, 1f)) }
                    drawCircle(Brush.radialGradient(*stops))
                    drawCircle(grid, style = Stroke(1.dp.toPx()))
                }
                TextButton(enabled = sel in curve.points.indices, onClick = { val i = sel; sel = -1; change(curve.copy(points = curve.points.filterIndexed { k, _ -> k != i })) }) { Text("Delete joint", fontSize = 11.sp) }
            }
        }
        Text(
            "Tap the graph for a joint and drag it; drag it off the graph to delete it.",
            fontSize = 10.sp, lineHeight = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp),
        )
    }
}
