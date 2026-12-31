package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.checker
import com.subspace.stickerlab.ui.common.drawChecker
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.ui.common.propTap
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.Curves
import com.subspace.stickerlab.data.Gradients
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs

private fun gradientBrush(stops: List<Gradients.Stop>): Brush {
    val s = stops.sortedBy { it.pos }
    return if (s.size < 2) Brush.horizontalGradient(listOf(Color(s.firstOrNull()?.color ?: 0), Color(s.firstOrNull()?.color ?: 0)))
    else Brush.horizontalGradient(*s.map { it.pos to Color(it.color) }.toTypedArray())
}

/**
 * The color stops of a Gradient or a Wave gradient (see [GradientStopsEditor]); the stop colors open the color
 * picker on the effect's own color values.
 */
@Composable
fun GradientEditor(m: Effect, elId: String, set: (Effect, Boolean) -> Unit, commit: () -> Unit, onColor: ColorOpener) {
    val cur by rememberUpdatedState(m)
    GradientStopsEditor(
        m.id, Gradients.stops(m), { st, live -> set(Gradients.withStops(cur, st), live) }, commit,
        colorPath = { i -> Props.modColor(elId, m.id, Gradients.colorKey(m, i)) }, title = { i -> "${m.title}: stop ${i + 1}" }, onColor = onColor,
        placePath = { i -> Props.modParam(elId, m.id, Gradients.placeKey(m, i)) },
    )
}

/**
 * Color stops as a bar with a handle per stop. Tap the bar to add a stop there (in the color it
 * has there), drag handles to move them, tap a handle to select it; the selected stop's color
 * ([colorPath] opens the picker on it), delete, reverse, even spacing and presets below.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GradientStopsEditor(
    key: String,
    stops: List<Gradients.Stop>,
    onStops: (List<Gradients.Stop>, Boolean) -> Unit,
    commit: () -> Unit,
    colorPath: (Int) -> String,
    title: (Int) -> String,
    onColor: ColorOpener,
    /** The property path of stop i's place (copy / link from the popup); null = none. */
    placePath: ((Int) -> String)? = null,
) {
    var sel by rememberSaveable(key) { mutableIntStateOf(0) }
    if (sel >= stops.size) sel = stops.size - 1
    val cur by rememberUpdatedState(stops)
    // (how near a finger has to be, and how wide the grip is drawn)
    val handleR = with(LocalDensity.current) { 9.dp.toPx() }
    val gripR = with(LocalDensity.current) { 5.5.dp.toPx() }
    val outline = MaterialTheme.colorScheme.outline
    val accent = MaterialTheme.colorScheme.primary
    fun with(st: List<Gradients.Stop>) = st.take(Gradients.MAX_STOPS)
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text("Color stops", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(GRADIENT_H)) {
            Canvas(
                Modifier.fillMaxWidth().height(GRADIENT_H)
                    .pointerInput(key) {
                        detectTapGestures { o ->
                            val st = cur
                            val x = (o.x / size.width).coerceIn(0f, 1f)
                            val near = st.indices.minByOrNull { abs(st[it].pos - x) }
                            if (near != null && abs(st[near].pos - x) * size.width < handleR * 1.6f) { sel = near; return@detectTapGestures }
                            if (st.size >= Gradients.MAX_STOPS) return@detectTapGestures
                            val col = Gradients.colorAt(st.sortedBy { it.pos }, x)
                            onStops(with(st + Gradients.Stop(x, col)), false)
                            sel = st.size
                        }
                    }
                    .pointerInput(key) {
                        var drag = -1
                        detectDragGestures(
                            onDragStart = { o ->
                                val st = cur
                                val x = o.x / size.width
                                drag = st.indices.minByOrNull { abs(st[it].pos - x) }?.takeIf { abs(st[it].pos - x) * size.width < handleR * 2.5f } ?: -1
                                if (drag >= 0) sel = drag
                            },
                            onDragEnd = { if (drag >= 0) commit(); drag = -1 },
                            onDragCancel = { if (drag >= 0) commit(); drag = -1 },
                        ) { ch, _ ->
                            if (drag < 0) return@detectDragGestures
                            ch.consume()
                            val st = cur.toMutableList()
                            if (drag !in st.indices) return@detectDragGestures
                            val x = (ch.position.x / size.width).coerceIn(0f, 1f)
                            st[drag] = st[drag].copy(pos = x)
                            onStops(st, true)
                        }
                    },
            ) {
                val barH = GRADIENT_BAR.toPx()
                // checker behind, for see-through colors
                val cell = barH / 3
                var cx = 0f
                var k = 0
                while (cx < size.width) {
                    for (r in 0 until 3) {
                        drawRect(if ((k + r) % 2 == 0) Color(0xFF3A3A44) else Color(0xFF55555F), Offset(cx, r * cell), Size(cell, cell))
                    }
                    cx += cell; k++
                }
                drawRect(gradientBrush(stops), Offset.Zero, Size(size.width, barH))
                drawRect(outline, Offset.Zero, Size(size.width, barH), style = Stroke(1f))
                stops.forEachIndexed { i, s ->
                    val x = s.pos * size.width
                    // a tall handle: a stem from the bar down to a long grip with the stop's color
                    val top = barH + 4.dp.toPx()
                    val tall = size.height - top - 1.dp.toPx()
                    val color = if (i == sel) accent else Color.White
                    drawLine(color, Offset(x, barH - 4.dp.toPx()), Offset(x, top), 2.dp.toPx())
                    drawRoundRect(color, Offset(x - gripR, top), Size(gripR * 2, tall), androidx.compose.ui.geometry.CornerRadius(gripR))
                    drawRoundRect(Color(s.color).copy(alpha = 1f), Offset(x - gripR * 0.68f, top + gripR * 0.32f), Size(gripR * 1.36f, tall - gripR * 0.64f), androidx.compose.ui.geometry.CornerRadius(gripR * 0.68f))
                }
            }
        }
        val s = stops.getOrNull(sel)
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (s != null) {
                Box(
                    Modifier.size(30.dp).clip(CircleShape).checker(s.color).background(Color(s.color)).border(2.dp, accent, CircleShape)
                        .clickable { onColor(title(sel), colorPath(sel), PATTERN_COLORS) },
                )
                Text("Stop ${sel + 1} · ${Math.round(s.pos * 100)} %", fontSize = 12.sp)
                // copy / paste / link / global value for the stop's color and place
                if (com.subspace.stickerlab.ui.common.LocalPropHost.current != null) {
                    @Composable
                    fun more(icon: androidx.compose.ui.graphics.vector.ImageVector, says: String, path: String) = Box(Modifier.size(30.dp).clip(CircleShape).propTap(path), contentAlignment = Alignment.Center) {
                        Icon(icon, says, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    more(Icons.Filled.Palette, "Stop color: copy, link or pin", colorPath(sel))
                    if (placePath != null) more(Icons.Filled.MoreVert, "Stop place: copy, link or pin", placePath(sel))
                }
            }
            Spacer(Modifier.weight(1f))
            MiniButton(Icons.Filled.Delete, "Remove stop", enabled = stops.size > 2) {
                onStops(stops.filterIndexed { i, _ -> i != sel }, false); sel = (sel - 1).coerceAtLeast(0)
            }
            MiniButton(Icons.Filled.SwapHoriz, "Reverse") { onStops(stops.map { it.copy(pos = 1f - it.pos) }, false) }
            MiniButton(Icons.Filled.ViewWeek, "Space evenly") { onStops(Gradients.even(stops.sortedBy { it.pos }.map { it.color }), false) }
        }
        // how see-through the selected stop is
        if (s != null) {
            val full = Color(s.color).copy(alpha = 1f)
            com.subspace.stickerlab.ui.common.CompactSlider(
                "Alpha", (s.color ushr 24) / 2.55f, 0f..100f, 100f,
                { v -> onStops(cur.mapIndexed { i, st -> if (i == sel) st.copy(color = (st.color and 0xFFFFFF) or (Math.round(v * 2.55f).coerceIn(0, 255) shl 24)) else st }, true) },
                commit, format = "%.0f %%",
                track = com.subspace.stickerlab.ui.common.SliderTrack(dim = false) { sz, _, _, _ ->
                    drawChecker(7.dp.toPx())
                    drawRect(Brush.horizontalGradient(listOf(full.copy(alpha = 0f), full), 0f, sz.width), size = sz)
                },
            )
        }
        // quick colors for the selected stop (its alpha stays)
        if (s != null) {
            Row(Modifier.padding(start = 4.dp, top = 2.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                PATTERN_COLORS.forEach { c ->
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(c).border(1.dp, outline, CircleShape).clickable {
                            val argb = (c.toArgb() and 0xFFFFFF) or (s.color and 0xFF000000.toInt())
                            onStops(cur.mapIndexed { i, st -> if (i == sel) st.copy(color = argb) else st }, false)
                        },
                    )
                }
            }
        }
        Text("Presets", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Gradients.PRESETS.forEach { (name, colors) ->
                Column(
                    Modifier.clip(RoundedCornerShape(8.dp)).clickable { onStops(Gradients.even(colors), false); sel = 0 }.padding(2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.widthIn(min = 52.dp).height(16.dp).clip(RoundedCornerShape(5.dp)).background(gradientBrush(Gradients.even(colors))))
                    Text(name, fontSize = 10.sp)
                }
            }
        }
    }
}

/** The stop editor's gradient bar, and its whole height with the handles below. */
private val GRADIENT_BAR = 24.dp
private val GRADIENT_H = GRADIENT_BAR + 23.dp

/** A small strip of [stops] (lists, chips). */
@Composable
fun GradientSwatch(stops: List<Gradients.Stop>, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(4.dp)).background(gradientBrush(stops)))
}

/**
 * The gradation curve of a Curves effect: a square plot (input → output) for all channels or
 * one. Tap to add a point, drag points, double-tap a point to remove it; presets below.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CurvesEditor(m: Effect, set: (Effect, Boolean) -> Unit, commit: () -> Unit) {
    var chIndex by rememberSaveable(m.id) { mutableIntStateOf(0) }
    val ch = Curves.CHANNELS[chIndex]
    val pts = Curves.points(m, ch)
    val cur by rememberUpdatedState(m)
    var sel by remember(m.id, ch) { mutableIntStateOf(-1) }
    val pointR = with(LocalDensity.current) { 7.dp.toPx() }
    val curveColor = CHANNEL_COLORS[chIndex] ?: Color.White
    val grid = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        ChannelButtons(chIndex, { !Curves.isIdentity(Curves.points(m, Curves.CHANNELS[it])) }, Modifier.fillMaxWidth().height(36.dp).padding(horizontal = 8.dp, vertical = 4.dp)) { chIndex = it }
        fun nearest(st: List<Curves.Pt>, o: Offset, w: Float, h: Float, reach: Float): Int =
            st.indices.minByOrNull { val dx = st[it].x * w - o.x; val dy = (1 - st[it].y) * h - o.y; dx * dx + dy * dy }
                ?.takeIf { val dx = st[it].x * w - o.x; val dy = (1 - st[it].y) * h - o.y; dx * dx + dy * dy < reach * reach } ?: -1
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier.widthIn(max = 280.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(6.dp)).background(Color(0xFF1C1C22))
                    .pointerInput(m.id, ch) {
                        detectTapGestures(
                            onDoubleTap = { o ->
                                val st = Curves.points(cur, ch)
                                val i = nearest(st, o, size.width.toFloat(), size.height.toFloat(), pointR * 3)
                                if (i >= 0 && st.size > 2) { set(Curves.withPoints(cur, ch, st.filterIndexed { k, _ -> k != i }), false); sel = -1 }
                            },
                            onTap = { o ->
                                val st = Curves.points(cur, ch)
                                val i = nearest(st, o, size.width.toFloat(), size.height.toFloat(), pointR * 3)
                                if (i >= 0) { sel = i; return@detectTapGestures }
                                if (st.size >= Curves.MAX_POINTS) return@detectTapGestures
                                val x = (o.x / size.width).coerceIn(0f, 1f)
                                // on the curve where tapped (only its height follows the finger when dragged)
                                val y = (1f - o.y / size.height).coerceIn(0f, 1f)
                                set(Curves.withPoints(cur, ch, st + Curves.Pt(x, y)), false)
                                sel = st.size
                            },
                        )
                    }
                    .pointerInput(m.id, ch) {
                        var drag = -1
                        detectDragGestures(
                            onDragStart = { o ->
                                drag = nearest(Curves.points(cur, ch), o, size.width.toFloat(), size.height.toFloat(), pointR * 3.5f)
                                if (drag >= 0) sel = drag
                            },
                            onDragEnd = { if (drag >= 0) commit(); drag = -1 },
                            onDragCancel = { if (drag >= 0) commit(); drag = -1 },
                        ) { c, _ ->
                            if (drag < 0) return@detectDragGestures
                            c.consume()
                            val st = Curves.points(cur, ch).toMutableList()
                            st[drag] = Curves.Pt((c.position.x / size.width).coerceIn(0f, 1f), (1f - c.position.y / size.height).coerceIn(0f, 1f))
                            set(Curves.withPoints(cur, ch, st), true)
                        }
                    },
            ) {
                val w = size.width; val h = size.height
                for (k in 1..3) {
                    drawLine(grid, Offset(w * k / 4, 0f), Offset(w * k / 4, h), 1f)
                    drawLine(grid, Offset(0f, h * k / 4), Offset(w, h * k / 4), 1f)
                }
                drawLine(grid, Offset(0f, h), Offset(w, 0f), 1.5f)
                // the other channels in their colors, for reference
                Curves.CHANNELS.forEach { other ->
                    if (other == ch) return@forEach
                    val op = Curves.points(m, other)
                    if (Curves.isIdentity(op)) return@forEach
                    val f = Curves.spline(op)
                    val c = (CHANNEL_COLORS[Curves.CHANNELS.indexOf(other)] ?: Color.White).copy(alpha = 0.6f)
                    val p = Path()
                    for (i in 0..64) { val x = i / 64f; val px = x * w; val py = (1 - f(x)) * h; if (i == 0) p.moveTo(px, py) else p.lineTo(px, py) }
                    drawPath(p, c, style = Stroke(1.2f.dp.toPx()))
                }
                val f = Curves.spline(pts)
                val p = Path()
                for (i in 0..96) { val x = i / 96f; val px = x * w; val py = (1 - f(x)) * h; if (i == 0) p.moveTo(px, py) else p.lineTo(px, py) }
                drawPath(p, curveColor, style = Stroke(2.dp.toPx()))
                pts.forEachIndexed { i, q ->
                    val o = Offset(q.x * w, (1 - q.y) * h)
                    drawCircle(if (i == sel) accent else Color.White, pointR, o)
                    drawCircle(Color(0xFF1C1C22), pointR * 0.55f, o)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val s = pts.getOrNull(sel)
            Text(
                if (s != null) "Point ${sel + 1}: in ${Math.round(s.x * 255)} → out ${Math.round(s.y * 255)}" else "Tap to add · drag · double-tap removes",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            MiniButton(Icons.Filled.Delete, "Remove point", enabled = s != null && pts.size > 2) {
                set(Curves.withPoints(m, ch, pts.filterIndexed { k, _ -> k != sel }), false); sel = -1
            }
        }
        Text("Presets (${Curves.CHANNEL_LABELS[chIndex]})", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Curves.PRESETS.forEach { (name, p) ->
                FilterChip(false, { set(Curves.withPoints(m, ch, p), false); sel = -1 }, label = { Text(name, fontSize = 11.sp) }, modifier = Modifier.height(28.dp))
            }
        }
    }
}
