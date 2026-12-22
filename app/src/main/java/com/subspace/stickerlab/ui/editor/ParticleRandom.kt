package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.CurvePoint
import com.subspace.stickerlab.data.Curves
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ParticleSpecs
import kotlin.math.hypot

/**
 * One random value of the particles ([ParticleSpecs.Randomizer]): its range (from – to, a slider
 * with two handles) and how the values spread over it: a distribution curve (presets or drawn).
 * The strip under it shows where 40 particles would land.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RandomizerControl(el: Element, rz: ParticleSpecs.Randomizer, vm: EditorViewModel) {
    val (lo0, hi0) = rz.range(el)
    val lo = minOf(lo0, hi0).coerceIn(rz.min, rz.max)
    val hi = maxOf(lo0, hi0).coerceIn(rz.min, rz.max)
    val pts = el.particleDist[rz.key]?.takeIf { it.size >= 2 }
    val preset = ParticleSpecs.DISTRIBUTIONS.firstOrNull { (_, p) -> p == (pts ?: ParticleSpecs.DISTRIBUTIONS[0].second) }?.first
    val customKey = "ps/dist/${rz.key}"
    val custom = preset == null || com.subspace.stickerlab.ui.common.Folds.isOpen(customKey, false)
    fun setPts(p: List<CurvePoint>?, live: Boolean) = vm.editSel(live) {
        it.copy(particleDist = if (p == null) it.particleDist - rz.key else it.particleDist + (rz.key to p))
    }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)).padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Casino, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            Text(" Random: " + rz.label, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1)
            // the ends: tapped, the property popup (link, make an input, curve…)
            val host = com.subspace.stickerlab.ui.common.LocalPropHost.current
            @Composable
            fun end(key: String, v: Float) {
                val path = com.subspace.stickerlab.data.Props.particle(el.id, key)
                val marks = (if (host?.linked(path) == true) "⛓" else "") + (if (host?.input(path) == true) "✎" else "") + (if (host?.driven(path) == true) "∿" else "")
                Text(
                    rz.format.format(v) + marks, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary,
                    textDecoration = if (host != null) androidx.compose.ui.text.style.TextDecoration.Underline else null,
                    modifier = if (host != null) Modifier.clip(RoundedCornerShape(4.dp)).clickable { host.open(path) }.padding(horizontal = 2.dp) else Modifier,
                )
            }
            val loFirst = lo0 <= hi0
            end(if (loFirst) rz.loKey else rz.hiKey, lo)
            Text(" – ", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
            end(if (loFirst) rz.hiKey else rz.loKey, hi)
        }
        RangeSlider(
            value = lo..hi,
            onValueChange = { r -> vm.editSel(live = true) { it.copy(particles = it.particles + (rz.loKey to r.start) + (rz.hiKey to r.endInclusive)) } },
            onValueChangeFinished = vm::commit,
            valueRange = rz.min..rz.max,
            modifier = Modifier.fillMaxWidth().height(30.dp),
        )
        // where the particles land: 40 even steps through the curve, as ticks over the range
        val tick = MaterialTheme.colorScheme.primary
        val track = MaterialTheme.colorScheme.outlineVariant
        Canvas(Modifier.fillMaxWidth().height(10.dp).padding(horizontal = 10.dp)) {
            val f = pts?.let { p -> Curves.spline(p.map { Curves.Pt(it.x, it.y) }) }
            val span = (rz.max - rz.min).takeIf { it > 0f } ?: 1f
            drawLine(track, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1f)
            for (i in 0 until 40) {
                val u = (i + 0.5f) / 40f
                val v = lo + (hi - lo) * (f?.invoke(u) ?: u)
                val x = (v - rz.min) / span * size.width
                drawLine(tick.copy(alpha = 0.7f), Offset(x, 0f), Offset(x, size.height), 2f)
            }
        }
        Text("Distribution", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp, top = 2.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ParticleSpecs.DISTRIBUTIONS.forEachIndexed { i, (name, p) ->
                FilterChip(
                    preset == name && !custom, {
                        com.subspace.stickerlab.ui.common.Folds.set(customKey, false)
                        setPts(if (i == 0) null else p, false)
                    },
                    label = { Text(name, fontSize = 10.sp) }, modifier = Modifier.height(26.dp),
                )
            }
            FilterChip(custom, { com.subspace.stickerlab.ui.common.Folds.set(customKey, !custom || preset == null) }, label = { Text("Curve…", fontSize = 10.sp) }, modifier = Modifier.height(26.dp))
        }
        if (custom) {
            DistributionGraph(pts ?: ParticleSpecs.DISTRIBUTIONS[0].second, { p, live -> setPts(p, live) }, vm::commit)
            Hint("Across: a random number (even); up: where in the range it lands. Flat parts = many particles there, steep parts = few. Tap to add a point, drag to move, double-tap to remove.")
        }
    }
}

/**
 * A distribution curve (0..1 → 0..1, never falling back: points keep their order): tap to add
 * a point, drag to move one, double-tap to remove it (not the two ends, which stay at 0 and 1 across).
 */
@Composable
fun DistributionGraph(points: List<CurvePoint>, onPoints: (List<CurvePoint>, Boolean) -> Unit, commit: () -> Unit) {
    val cur by rememberUpdatedState(points.sortedBy { it.x })
    val hitR = with(LocalDensity.current) { 16.dp.toPx() }
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val dot = MaterialTheme.colorScheme.onSurface
    var drag by remember { mutableIntStateOf(-1) }
    fun near(p: List<CurvePoint>, o: Offset, w: Float, h: Float): Int =
        p.indices.minByOrNull { hypot(p[it].x * w - o.x, (1f - p[it].y) * h - o.y) }?.takeIf { hypot(p[it].x * w - o.x, (1f - p[it].y) * h - o.y) < hitR } ?: -1
    Canvas(
        Modifier.fillMaxWidth().height(120.dp).padding(horizontal = 10.dp, vertical = 6.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { o ->
                        val p = cur
                        val i = near(p, o, size.width.toFloat(), size.height.toFloat())
                        if (i > 0 && i < p.size - 1) onPoints(p.filterIndexed { k, _ -> k != i }, false)
                    },
                    onTap = { o ->
                        val p = cur
                        if (near(p, o, size.width.toFloat(), size.height.toFloat()) >= 0 || p.size >= 8) return@detectTapGestures
                        val x = (o.x / size.width).coerceIn(0.01f, 0.99f)
                        val y = (1f - o.y / size.height).coerceIn(0f, 1f)
                        onPoints((p + CurvePoint(x, y)).sortedBy { it.x }, false)
                    },
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { o -> drag = near(cur, o, size.width.toFloat(), size.height.toFloat()) },
                    onDragEnd = { if (drag >= 0) commit(); drag = -1 },
                    onDragCancel = { if (drag >= 0) commit(); drag = -1 },
                ) { ch, _ ->
                    val p = cur.toMutableList()
                    val i = drag
                    if (i !in p.indices) return@detectDragGestures
                    ch.consume()
                    val y = (1f - ch.position.y / size.height).coerceIn(0f, 1f)
                    // the ends stay at the left and right edge; the others between their neighbors
                    val x = when (i) {
                        0 -> 0f
                        p.lastIndex -> 1f
                        else -> (ch.position.x / size.width).coerceIn(p[i - 1].x + 0.01f, p[i + 1].x - 0.01f)
                    }
                    p[i] = CurvePoint(x, y)
                    onPoints(p, true)
                }
            },
    ) {
        val w = size.width; val h = size.height
        for (k in 0..4) {
            val g = k / 4f
            drawLine(grid, Offset(g * w, 0f), Offset(g * w, h), 1f)
            drawLine(grid, Offset(0f, g * h), Offset(w, g * h), 1f)
        }
        val f = Curves.spline(cur.map { Curves.Pt(it.x, it.y) })
        val path = Path()
        for (s in 0..60) {
            val x = s / 60f
            val px = x * w; val py = (1f - f(x)) * h
            if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(path, line, style = Stroke(3f))
        cur.forEachIndexed { i, p ->
            drawCircle(if (i == drag) line else dot, 7f, Offset(p.x * w, (1f - p.y) * h))
        }
        // the even line, for comparison
        drawLine(grid.copy(alpha = 0.8f), Offset(0f, h), Offset(w, 0f), 1f)
    }
}
