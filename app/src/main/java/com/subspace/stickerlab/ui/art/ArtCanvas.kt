package com.subspace.stickerlab.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.art.ArtDoc
import com.subspace.stickerlab.art.ArtGeometry
import com.subspace.stickerlab.art.ArtKind
import com.subspace.stickerlab.art.ArtMatrix
import com.subspace.stickerlab.art.ArtTree
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/** How the canvas is looked at: [zoom] × fitted, moved by [pan] px. */
data class ArtCanvasView(val zoom: Float = 1f, val pan: Offset = Offset.Zero) {
    val isDefault get() = zoom == 1f && pan == Offset.Zero
}

/** What is behind the drawing (only here, never in the scene). */
enum class ArtBacking(val label: String) { LIGHT("Light"), DARK("Dark"), WHITE("White"), BLACK("Black") }

/** Canvas px ↔ art units. */
private class Mapping(val doc: ArtDoc, size: IntSize, view: ArtCanvasView, margin: Float) {
    val scale = min((size.width - 2 * margin) / doc.w, (size.height - 2 * margin) / doc.h).coerceAtLeast(0.001f) * view.zoom
    val left = size.width / 2f + view.pan.x - doc.w * scale / 2f
    val top = size.height / 2f + view.pan.y - doc.h * scale / 2f
    fun x(px: Float) = (px - left) / scale + doc.x
    fun y(py: Float) = (py - top) / scale + doc.y
    fun at(x: Float, y: Float) = Offset((x - doc.x) * scale + left, (y - doc.y) * scale + top)
    val rect get() = Rect(Offset(left, top), Size(doc.w * scale, doc.h * scale))
}

/**
 * The drawing and everything over it. One finger (or a pen) uses the tool, two move and zoom the
 * view; a tap with two fingers is undo, with three redo. [brushShown]: the brush's size as a circle
 * in the middle (its slider is held).
 */
@Composable
fun ArtCanvas(
    ui: ArtUi, frame: ImageBitmap?, studio: ArtStudio, backing: ArtBacking,
    view: ArtCanvasView, onView: (ArtCanvasView) -> Unit, brushShown: Boolean, modifier: Modifier = Modifier,
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val margin = with(androidx.compose.ui.platform.LocalDensity.current) { 14.dp.toPx() }
    val map = Mapping(ui.doc, size, view, margin)
    val mapNow by rememberUpdatedState(map)
    val viewNow by rememberUpdatedState(view)
    val setView by rememberUpdatedState(onView)
    LaunchedEffect(map.scale, size) { if (size != IntSize.Zero) studio.setDetail(map.scale) }
    // the selected area's border: worked out once per area, not for every picture
    var border by remember { mutableStateOf(FloatArray(0)) }
    LaunchedEffect(ui.area) { border = ui.area?.let { a -> withContext(Dispatchers.Default) { a.outline() } } ?: FloatArray(0) }
    val accent = MaterialTheme.colorScheme.primary
    val mark = MaterialTheme.colorScheme.tertiary
    Canvas(
        modifier.fillMaxSize().clipToBounds().onSizeChanged { size = it }.pointerInput(studio) {
            canvasTouch(studio, { mapNow }, { viewNow }, { setView(it) })
        },
    ) {
        val r = map.rect
        behind(backing, r)
        if (frame != null) drawImage(
            frame, dstOffset = IntOffset(r.left.roundToInt(), r.top.roundToInt()), dstSize = IntSize(r.width.roundToInt(), r.height.roundToInt()),
            // far in: the pixels as they are
            filterQuality = if (map.scale > 3f) FilterQuality.None else FilterQuality.Medium,
        )
        drawRect(Color.Black.copy(alpha = 0.35f), r.topLeft, r.size, style = Stroke(1.dp.toPx()))
        if (border.isNotEmpty()) areaBorder(border, map)
        if (!ui.playing) when (ui.tool) {
            ArtTool.MOVE, ArtTool.SHAPE -> frameOf(ui, map, accent)
            ArtTool.POINTS, ArtTool.PEN -> points(ui, map, accent, mark)
            else -> {}
        }
        trail(ui, map, accent)
        ui.snapX?.let { x -> val p = map.at(x, 0f).x; drawLine(mark, Offset(p, 0f), Offset(p, this.size.height), 1.dp.toPx()) }
        ui.snapY?.let { y -> val p = map.at(0f, y).y; drawLine(mark, Offset(0f, p), Offset(this.size.width, p), 1.dp.toPx()) }
        if (brushShown) ui.brush?.let { b ->
            val rad = b.size * map.scale / 2f
            drawCircle(Color.White.copy(alpha = 0.18f), rad, center)
            drawCircle(Color.Black.copy(alpha = 0.45f), rad, center, style = Stroke(3.dp.toPx()))
            drawCircle(Color.White, rad, center, style = Stroke(1.5.dp.toPx()))
        }
    }
}

/** How long and how far a finger waits before the tool starts: long enough for a second one to make it a pinch. */
private const val WAIT_MS = 70L

private suspend fun PointerInputScope.canvasTouch(studio: ArtStudio, map: () -> Mapping, view: () -> ArtCanvasView, setView: (ArtCanvasView) -> Unit) {
    val near = 3.dp.toPx()
    val fingertip = 22.dp.toPx()
    awaitEachGesture {
        val first = awaitFirstDown()
        first.consume()
        val pen = first.type == PointerType.Stylus || first.type == PointerType.Eraser
        // what the finger did before the tool started
        val early = ArrayList<Pair<Offset, Float>>()
        var started = false
        var most = 1
        var pinched = 0f
        var last = first.position
        fun start() {
            if (started) return
            started = true
            val m = map()
            studio.down(m.x(first.position.x), m.y(first.position.y), first.pressure, fingertip / m.scale)
            early.forEach { (o, p) -> studio.dragTo(m.x(o.x), m.y(o.y), p) }
        }
        if (pen) start()
        while (true) {
            val left = WAIT_MS - (android.os.SystemClock.uptimeMillis() - first.uptimeMillis)
            val e = if (started || most > 1) awaitPointerEvent() else withTimeoutOrNull(left.coerceAtLeast(1L)) { awaitPointerEvent() }
            if (e == null) { start(); continue }
            val down = e.changes.filter { it.pressed }
            if (down.size > most) {
                if (most == 1 && started && !pen) studio.cancelTouch()
                most = down.size
            }
            if (most > 1 && !pen) {
                if (down.size > 1) {
                    val c = e.calculateCentroid(useCurrent = false)
                    val zoom = e.calculateZoom(); val pan = e.calculatePan()
                    pinched += pan.getDistance() + abs(zoom - 1f) * 300f
                    // (the wobble of a two finger tap does not move anything)
                    if (pinched > near * 3 && c != Offset.Unspecified) {
                        val v = view()
                        val next = (v.zoom * zoom).coerceIn(0.3f, 40f)
                        val k = next / v.zoom
                        val from = c - Offset(size.width / 2f, size.height / 2f) - v.pan
                        setView(ArtCanvasView(next, v.pan + pan + from * (1f - k)))
                    }
                }
            } else {
                val ch = e.changes.firstOrNull { it.id == first.id }
                if (ch != null) {
                    for (h in ch.historical) if (h.position != last) { last = h.position; if (started) send(studio, map(), h.position, ch.pressure) else early += h.position to ch.pressure }
                    if (ch.position != last) { last = ch.position; if (started) send(studio, map(), ch.position, ch.pressure) else early += ch.position to ch.pressure }
                    if (!started && (ch.position - first.position).getDistance() > near * 2) start()
                }
            }
            e.changes.forEach { it.consume() }
            if (down.isEmpty()) break
        }
        when {
            most == 1 || pen -> { start(); studio.up() }
            pinched <= near * 3 && most == 2 -> studio.undo()
            pinched <= near * 3 && most == 3 -> studio.redo()
        }
    }
}

private fun send(studio: ArtStudio, m: Mapping, o: Offset, pressure: Float) = studio.dragTo(m.x(o.x), m.y(o.y), pressure)

private fun DrawScope.behind(b: ArtBacking, r: Rect) {
    val (a, c) = when (b) {
        ArtBacking.LIGHT -> Color(0xFFF2F2F2) to Color(0xFFD4D4D4)
        ArtBacking.DARK -> Color(0xFF2E2E2E) to Color(0xFF3F3F3F)
        ArtBacking.WHITE -> Color.White to null
        ArtBacking.BLACK -> Color.Black to null
    }
    drawRect(a, r.topLeft, r.size)
    if (c == null) return
    // only the squares on screen (zoomed in the canvas is far larger)
    val s = 10.dp.toPx()
    clipRect(r.left, r.top, r.right, r.bottom) {
        val i0 = floor((maxOf(r.left, 0f) - r.left) / s).toInt(); val i1 = floor((minOf(r.right, size.width) - r.left) / s).toInt()
        val j0 = floor((maxOf(r.top, 0f) - r.top) / s).toInt(); val j1 = floor((minOf(r.bottom, size.height) - r.top) / s).toInt()
        for (j in j0..j1) for (i in i0..i1) if ((i + j) % 2 != 0) drawRect(c, Offset(r.left + i * s, r.top + j * s), Size(s, s))
    }
}

private fun DrawScope.areaBorder(xy: FloatArray, m: Mapping) {
    val p = Path()
    for (i in xy.indices step 4) {
        val a = m.at(xy[i] + m.doc.x, xy[i + 1] + m.doc.y); val b = m.at(xy[i + 2] + m.doc.x, xy[i + 3] + m.doc.y)
        p.moveTo(a.x, a.y); p.lineTo(b.x, b.y)
    }
    drawPath(p, Color.White, style = Stroke(1.5.dp.toPx()))
    drawPath(p, Color.Black, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))))
}

private fun DrawScope.handle(o: Offset, color: Color, r: Float = 6.dp.toPx(), filled: Boolean = false) {
    drawCircle(Color.Black.copy(alpha = 0.35f), r + 1.dp.toPx(), o)
    drawCircle(if (filled) color else Color.White, r, o)
    drawCircle(color, r, o, style = Stroke(2.dp.toPx()))
}

private fun DrawScope.frameOf(ui: ArtUi, m: Mapping, color: Color) {
    val f = ArtFrame.of(ui) ?: return
    fun at(p: Pair<Float, Float>) = m.at(p.first, p.second)
    val c = ArtFrame.HANDLES.take(4).map { at(f.at(it.first, it.second)) }
    val p = Path().apply { moveTo(c[0].x, c[0].y); c.drop(1).forEach { lineTo(it.x, it.y) }; close() }
    drawPath(p, Color.White.copy(alpha = 0.7f), style = Stroke(2.5.dp.toPx()))
    drawPath(p, color, style = Stroke(1.2.dp.toPx()))
    if (ui.tool != ArtTool.MOVE || f.node.locked) return
    val turn = at(f.turn(22.dp.toPx() / m.scale * TURN_AWAY))
    drawLine(color, at(f.at(0f, -1f)), turn, 1.2.dp.toPx())
    handle(turn, color, filled = true)
    ArtFrame.HANDLES.forEachIndexed { i, h -> handle(at(f.at(h.first, h.second)), color, (if (i < 4) 6 else 4).dp.toPx()) }
}

private fun DrawScope.points(ui: ArtUi, m: Mapping, color: Color, picked: Color) {
    val n = ArtTree.find(ui.doc, ui.selected)?.takeIf { it.kind == ArtKind.PATH } ?: return
    val path = n.path ?: return
    val toScreen = ArtMatrix.move(m.left, m.top) * ArtMatrix.scale(m.scale, m.scale) * ArtMatrix.move(-m.doc.x, -m.doc.y) * ArtMatrix.world(ui.doc, n.id)
    fun at(x: Float, y: Float) = Offset(toScreen.x(x, y), toScreen.y(x, y))
    val line = ArtGeometry.toAndroid(path, toScreen).asComposePath()
    drawPath(line, Color.White.copy(alpha = 0.7f), style = Stroke(2.5.dp.toPx()))
    drawPath(line, color, style = Stroke(1.2.dp.toPx()))
    path.subs.forEachIndexed { i, s ->
        s.points.forEachIndexed { k, p ->
            val o = at(p.x, p.y)
            val sel = ui.point == i to k
            if (sel) {
                for ((has, hx, hy) in listOf(Triple(p.hasIn, p.ix, p.iy), Triple(p.hasOut, p.ox, p.oy))) if (has) {
                    val h = at(p.x + hx, p.y + hy)
                    drawLine(picked, o, h, 1.2.dp.toPx())
                    handle(h, picked, 4.5.dp.toPx())
                }
            }
            handle(o, if (sel) picked else color, 5.dp.toPx(), filled = sel)
        }
    }
}

private fun DrawScope.trail(ui: ArtUi, m: Mapping, color: Color) {
    val t = ui.trail
    if (t.size < 4) return
    val a = m.at(t[0], t[1]); val b = m.at(t[t.size - 2], t[t.size - 1])
    val p = Path()
    when {
        ui.tool == ArtTool.GRADIENT -> { p.moveTo(a.x, a.y); p.lineTo(b.x, b.y) }
        ui.tool == ArtTool.SELECT && ui.areaKind == ArtSelectKind.RECT -> p.addRect(Rect(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y)))
        ui.tool == ArtTool.SELECT && ui.areaKind == ArtSelectKind.ELLIPSE -> p.addOval(Rect(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y)))
        else -> { p.moveTo(a.x, a.y); for (i in 2 until t.size step 2) m.at(t[i], t[i + 1]).let { p.lineTo(it.x, it.y) } }
    }
    drawPath(p, Color.White, style = Stroke(3.dp.toPx()))
    drawPath(p, color, style = Stroke(1.5.dp.toPx()))
    if (ui.tool == ArtTool.GRADIENT) { handle(a, Color(ui.color), filled = true); handle(b, Color(ui.color2), filled = true) }
}
