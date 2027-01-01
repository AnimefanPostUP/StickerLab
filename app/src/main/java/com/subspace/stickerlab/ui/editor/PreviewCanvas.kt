package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.graphics.Brush
import com.subspace.stickerlab.ui.common.holdHint
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.data.PreviewBackground
import kotlin.math.min
import kotlin.math.roundToInt

/** The square GIF frame inside a [w] × [h] area (with a margin). */
private fun fitFrame(w: Float, h: Float, margin: Float): Rect {
    val side = min(w, h) - 2 * margin
    return Rect(Offset((w - side) / 2, (h - side) / 2), Size(side, side))
}

/** Zoom and pan of the preview (unlocked view): scaled about the canvas center by [zoom], then moved by [pan]. */
data class PreviewView(val zoom: Float = 1f, val pan: Offset = Offset.Zero) {
    val isDefault get() = zoom == 1f && pan == Offset.Zero

    fun apply(r: Rect, w: Float, h: Float): Rect {
        if (isDefault) return r
        val cx = w / 2; val cy = h / 2
        return Rect(
            cx + (r.left - cx) * zoom + pan.x, cy + (r.top - cy) * zoom + pan.y,
            cx + (r.right - cx) * zoom + pan.x, cy + (r.bottom - cy) * zoom + pan.y,
        )
    }

    /** Zoom by [factor] keeping the point under [centroid] in place, then move by [move]. */
    fun transform(factor: Float, centroid: Offset, move: Offset, w: Float, h: Float, minZoom: Float = 1f): PreviewView {
        val z = (zoom * factor).coerceIn(minZoom, 8f)
        val c = Offset(w / 2, h / 2)
        val k = z / zoom
        val p = centroid - c - (centroid - c - pan) * k + move
        // keep some of the frame on screen
        val lx = w * z / 2; val ly = h * z / 2
        return PreviewView(z, Offset(p.x.coerceIn(-lx, lx), p.y.coerceIn(-ly, ly)))
    }
}

/** Where each project's preview was zoomed and moved to, kept while the app is closed. */
internal class ViewStore(context: android.content.Context) {
    private val store = context.applicationContext.getSharedPreferences("preview_views", android.content.Context.MODE_PRIVATE)

    fun of(project: String): PreviewView {
        val v = store.getString(project, null)?.split(' ')?.mapNotNull { it.toFloatOrNull() }?.takeIf { it.size == 3 && it.all(Float::isFinite) } ?: return PreviewView()
        return PreviewView(v[0].coerceIn(1f, 8f), Offset(v[1], v[2]))
    }

    fun keep(project: String, v: PreviewView) {
        if (v == of(project)) return
        store.edit().apply { if (v.isDefault) remove(project) else putString(project, "${v.zoom} ${v.pan.x} ${v.pan.y}") }.apply()
    }
}

/**
 * The animation preview: the current [frame] on the preview background, inside a dashed
 * outline of the GIF's bounds. While picking a color ([eyedrop]) the imported image is shown
 * instead and a tap reports the normalized position on it ([onPick]); otherwise a tap toggles play.
 */
@Composable
fun PreviewCanvas(
    frame: ImageBitmap?,
    source: ImageBitmap?,
    eyedrop: Boolean,
    background: PreviewBackground,
    custom: Color,
    matte: Color,
    onTap: () -> Unit,
    onPick: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    overlay: Overlay = Overlay(),
    /** Anchor mode: taps and drags place the current target ([onPlace]: normalized frame position, final = gesture ended). */
    placing: Boolean = false,
    onPlace: (Float, Float, Boolean) -> Unit = { _, _, _ -> },
    /** Bone tool: every touch goes to [onBones] (frame 0..1). */
    boneActive: Boolean = false,
    onBones: (BoneEvent, Float, Float) -> Unit = { _, _, _ -> },
    /** Where the frame is on screen (root coordinates), for drops from outside the canvas. */
    onFrameRect: (Rect) -> Unit = {},
    /** Show the bones of the bone system (else hidden, also while editing). */
    showBones: Boolean = true,
    /** How strongly the bones show; null = as the preview's setting has it. */
    boneOpacity: Float? = null,
    /** Unlocked view: pinch to zoom, two fingers (or one, when nothing else uses the touch) to pan. */
    unlocked: Boolean = false,
    view: PreviewView = PreviewView(),
    onView: (PreviewView) -> Unit = {},
    /** Free transform: drags and pinches go to [onFree] (move in frame 0..1, zoom factor, degrees, final). */
    freeTransform: Boolean = false,
    onFree: (Float, Float, Float, Float, Boolean) -> Unit = { _, _, _, _, _ -> },
    /** The picture and its marks drawn moved by this much (frame units): the Bone Editor's physics drag. */
    shift: Pair<Float, Float> = 0f to 0f,
    /** Px of the canvas's bottom covered by a panel over it (the node editor): a locked view fits the frame above it. */
    coverBottom: Float = 0f,
    /** A tap goes to [onBoneTap] (frame 0..1) instead of toggling play: the Bones tab picks bones on the preview. */
    boneTap: Boolean = false,
    onBoneTap: (Float, Float) -> Unit = { _, _ -> },
    /** The transform box ([Overlay.box]) is shown and its drags go to [onBox] (since the drag began, final). */
    boxOn: Boolean = false,
    onBox: (BoxDrag, Boolean) -> Unit = { _, _ -> },
    /** The emitter of the selected particle system ([Overlay.emitter]) shows with these handles; their drags go to [onEmitter] (settings, final). */
    emitter: EmitterEdit = EmitterEdit.NONE,
    onEmitter: (Map<String, Float>, Boolean) -> Unit = { _, _ -> },
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val marks by rememberUpdatedState(overlay)
    val boxOut by rememberUpdatedState(onBox)
    val emitterOut by rememberUpdatedState(onEmitter)
    val boxHeld = remember { booleanArrayOf(false) }
    val boneTapNow by rememberUpdatedState(boneTap)
    val boneTapOut by rememberUpdatedState(onBoneTap)
    val unlockedNow by rememberUpdatedState(unlocked)
    val coverNow by rememberUpdatedState(coverBottom)
    val free by rememberUpdatedState(onFree)
    val viewNow by rememberUpdatedState(view)
    val viewOut by rememberUpdatedState(onView)
    /** The GIF frame on screen: fitted, then zoomed and panned. */
    fun frameRect(w: Float, h: Float, margin: Float): Rect {
        val shown = h - coverNow
        // locked, part of it covered: the frame fitted into what is still seen (at least a quarter of the height)
        if (!unlockedNow && viewNow.isDefault && coverNow > 0f && shown >= h * 0.25f) return fitFrame(w, shown, margin)
        return viewNow.apply(fitFrame(w, h, margin), w, h)
    }
    val sendBones by rememberUpdatedState(onBones)
    val frameOut by rememberUpdatedState(onFrameRect)
    val marginPx = with(androidx.compose.ui.platform.LocalDensity.current) { 12.dp.toPx() }
    val tap by rememberUpdatedState(onTap)
    val pick by rememberUpdatedState(onPick)
    val place by rememberUpdatedState(onPlace)
    val eye by rememberUpdatedState(eyedrop)
    val src by rememberUpdatedState(source)
    val outline = MaterialTheme.colorScheme.outline
    val accent = MaterialTheme.colorScheme.primary
    val measurer = rememberTextMeasurer()
    // the marching dashes around picked areas: only runs while one is picked
    val dashPhase = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val areaPicked = overlay.boneSystem?.parts?.any { it.selected } == true
    androidx.compose.runtime.LaunchedEffect(areaPicked) {
        while (areaPicked) androidx.compose.runtime.withFrameNanos { dashPhase.floatValue = (it / 1_000_000L % 1000L) / 1000f }
    }
    // one finger pans only when nothing else listens to it
    val prefs by com.subspace.stickerlab.data.AppPrefs.get(androidx.compose.ui.platform.LocalContext.current).settings.collectAsState()
    val singlePan = unlocked && !prefs.twoFingerPan && !placing && !boneActive && !eyedrop && !freeTransform
    Canvas(
        modifier.fillMaxSize().clipToBounds()
            .pointerInput(boxOn) {
                if (!boxOn) return@pointerInput
                val fr = { frameRect(size.width.toFloat(), size.height.toFloat(), 12.dp.toPx()) }
                transformBoxGestures(
                    { marks.box?.let { BoxOnScreen(it, fr(), Size(size.width.toFloat(), size.height.toFloat()), this) } }, fr, { boxHeld[0] = it },
                ) { g, final -> boxOut(g, final) }
            }
            .pointerInput(emitter) {
                if (emitter == EmitterEdit.NONE) return@pointerInput
                emitterGestures(
                    { marks.emitter?.let { EmitterOnScreen(it, emitter, frameRect(size.width.toFloat(), size.height.toFloat(), 12.dp.toPx()), this) } }, { boxHeld[0] = it },
                ) { v, final -> emitterOut(v, final) }
            }
            .pointerInput(freeTransform) {
                if (!freeTransform) return@pointerInput
                // one finger moves; two fingers move, turn and scale (about the element)
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val e = awaitPointerEvent()
                        val fr = frameRect(size.width.toFloat(), size.height.toFloat(), 12.dp.toPx())
                        val pan = e.calculatePan()
                        val zoom = e.calculateZoom()
                        val rot = e.calculateRotation()
                        if (pan != Offset.Zero || zoom != 1f || rot != 0f) {
                            free(pan.x / fr.width, pan.y / fr.height, zoom, rot, false)
                            e.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (e.changes.any { it.pressed })
                    free(0f, 0f, 1f, 0f, true)
                }
            }
            .pointerInput(unlocked, singlePan, freeTransform) {
                if (!unlocked || freeTransform) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var moved = 0f
                    var panning = false
                    do {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        // (the transform box has the finger)
                        if (boxHeld[0]) continue
                        val fingers = e.changes.count { it.pressed }
                        val pan = e.calculatePan()
                        moved += pan.getDistance()
                        if (fingers >= 2 || (singlePan && fingers == 1 && (panning || moved > viewConfiguration.touchSlop))) {
                            panning = true
                            val w = size.width.toFloat(); val h = size.height.toFloat()
                            // the bone tool may zoom out past the frame (to reach joints outside it)
                            // zoomed out down to a frame a quarter of the width (the bone tool: further, to reach joints outside it)
                            val quarter = (0.25f * w / fitFrame(w, h, marginPx).width.coerceAtLeast(1f)).coerceAtMost(1f)
                            viewOut(viewNow.transform(e.calculateZoom(), e.calculateCentroid(useCurrent = true), pan, w, h, if (boneActive) min(RIG_MIN_ZOOM, quarter) else quarter))
                            e.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (e.changes.any { it.pressed })
                }
            }
            .onGloballyPositioned { c ->
                val fr = frameRect(c.size.width.toFloat(), c.size.height.toFloat(), marginPx)
                frameOut(fr.translate(c.positionInRoot()))
            }
            .pointerInput(boneActive) {
                if (!boneActive) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val fr = frameRect(size.width.toFloat(), size.height.toFloat(), 12.dp.toPx())
                    fun n(o: Offset) = (o.x - fr.left) / fr.width to (o.y - fr.top) / fr.height
                    down.consume()
                    n(down.position).let { (x, y) -> sendBones(BoneEvent.DOWN, x, y) }
                    var last = down.position
                    var cancelled = false
                    while (true) {
                        val e = awaitPointerEvent()
                        val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) { ch.consume(); break }
                        if (e.changes.count { it.pressed } >= 2) { cancelled = true; break }
                        if (ch.position != last) {
                            last = ch.position
                            n(last).let { (x, y) -> sendBones(BoneEvent.MOVE, x, y) }
                        }
                        ch.consume()
                    }
                    n(last).let { (x, y) -> sendBones(if (cancelled) BoneEvent.CANCEL else BoneEvent.UP, x, y) }
                }
            }
            .pointerInput(placing, boneActive) {
                if (boneActive) return@pointerInput
            detectTapGestures { p ->
                val s = src
                val fr = frameRect(size.width.toFloat(), size.height.toFloat(), 12.dp.toPx())
                if (eye && s != null) {
                    val r = fitRect(fr, s.width, s.height)
                    pick((p.x - r.left) / r.width, (p.y - r.top) / r.height)
                } else if (placing) {
                    place((p.x - fr.left) / fr.width, (p.y - fr.top) / fr.height, true)
                } else if (boneTapNow) boneTapOut((p.x - fr.left) / fr.width, (p.y - fr.top) / fr.height)
                else tap()
            }
        }.pointerInput(placing) {
            if (!placing) return@pointerInput
            var last = Offset.Zero
            detectDragGestures(
                onDragStart = { p ->
                    last = p
                    val fr = frameRect(size.width.toFloat(), size.height.toFloat(), 12.dp.toPx())
                    place((p.x - fr.left) / fr.width, (p.y - fr.top) / fr.height, false)
                },
                onDragEnd = {
                    val fr = frameRect(size.width.toFloat(), size.height.toFloat(), 12.dp.toPx())
                    place((last.x - fr.left) / fr.width, (last.y - fr.top) / fr.height, true)
                },
            ) { ch, _ ->
                last = ch.position
                val fr = frameRect(size.width.toFloat(), size.height.toFloat(), 12.dp.toPx())
                place((last.x - fr.left) / fr.width, (last.y - fr.top) / fr.height, false)
            }
        },
    ) {
        val r0 = frameRect(size.width, size.height, 12.dp.toPx())
        drawPreviewBackground(r0, background, custom, matte)
        // the physics drag moves the picture, not the frame
        val r = if (shift.first == 0f && shift.second == 0f) r0 else r0.translate(shift.first * r0.width, shift.second * r0.height)
        // bone tool: the element's own picture where it reaches past the frame, faint
        if (!eyedrop && showBones) overlay.boneSystem?.ghost?.let { g ->
            val nc = drawContext.canvas.nativeCanvas
            nc.save()
            nc.clipOutRect(r.left, r.top, r.right, r.bottom)
            nc.translate(r.left, r.top)
            nc.scale(r.width, r.height)
            nc.concat(android.graphics.Matrix().apply { setValues(g.matrix) })
            nc.drawBitmap(g.image.asAndroidBitmap(), 0f, 0f, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG).apply { alpha = 110 })
            nc.restore()
        }
        val img = if (eyedrop) source else frame
        if (img != null) {
            val d = if (eyedrop) fitRect(r, img.width, img.height) else r
            drawImage(
                img, IntOffset.Zero, IntSize(img.width, img.height),
                IntOffset(d.left.roundToInt(), d.top.roundToInt()), IntSize(d.width.roundToInt(), d.height.roundToInt()),
                filterQuality = FilterQuality.Medium,
            )
        }
        // Weight mode: the painted weights in the bones' colors over the picture
        if (!eyedrop) overlay.boneSystem?.weights?.let { g ->
            val nc = drawContext.canvas.nativeCanvas
            nc.save()
            nc.translate(r.left, r.top)
            nc.scale(r.width, r.height)
            nc.concat(android.graphics.Matrix().apply { setValues(g.matrix) })
            nc.drawBitmap(g.image.asAndroidBitmap(), 0f, 0f, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG).apply { alpha = 128 })
            nc.restore()
        }
        drawRect(
            outline.copy(alpha = 0.7f), r0.topLeft, r0.size,
            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
        )
        val box = overlay.box?.takeIf { boxOn && !eyedrop }
        // (bones hidden: cuts being drawn still show)
        if (!eyedrop) drawOverlay((if (showBones) overlay else overlay.copy(boneSystem = overlay.boneSystem?.takeIf { it.cutting }?.copy(joints = emptyList(), bones = emptyList(), weights = null))).let { if (box != null) it.copy(selection = emptyList()) else it }, r, accent, measurer, placing, boneOpacity ?: prefs.boneOpacity, prefs.boneOthersOpacity, dashPhase.floatValue)
        if (box != null) drawTransformBox(BoxOnScreen(box, r, size, density), accent)
        if (emitter != EmitterEdit.NONE && !eyedrop) overlay.emitter?.let { drawEmitter(EmitterOnScreen(it, emitter, r, density)) }
    }
}

/** The noise overlay's ways. */
private val NOISE = Color(0xFFB37CFF)

/** Selection outline, named anchors and the selected element's own effect points over the frame [r]. */
private fun DrawScope.drawOverlay(o: Overlay, r: Rect, accent: Color, measurer: TextMeasurer, placing: Boolean, bones: Float, otherBones: Float, dashPhase: Float = 0f) {
    fun pt(x: Float, y: Float) = Offset(r.left + x * r.width, r.top + y * r.height)
    if (o.selection.size == 4) {
        val path = Path()
        o.selection.forEachIndexed { i, (x, y) -> val p = pt(x, y); if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
        path.close()
        drawPath(path, accent.copy(alpha = if (placing) 0.9f else 0.45f), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
    }
    if (o.parentLine.size == 2) {
        val (a, b) = o.parentLine.map { (x, y) -> pt(x, y) }
        drawLine(accent.copy(alpha = 0.5f), a, b, 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx())))
        drawCircle(accent.copy(alpha = 0.6f), 2.5.dp.toPx(), a)
    }
    // the selected element's path (curved or straight) and its curve handles
    if (o.pathLine.size >= 2) {
        val path = Path()
        o.pathLine.forEachIndexed { i, (x, y) -> val p = pt(x, y); if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
        drawPath(path, Color.Black.copy(alpha = 0.35f), style = Stroke(3.dp.toPx()))
        drawPath(path, Color(0xFFFFB300).copy(alpha = 0.85f), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 3.dp.toPx()))))
    }
    o.handleLines.forEach { (a, b) -> drawLine(Color(0xFF00E5FF).copy(alpha = 0.7f), pt(a.first, a.second), pt(b.first, b.second), 1.dp.toPx()) }
    o.fieldLines.forEach { l ->
        val path = androidx.compose.ui.graphics.Path().apply { l.forEachIndexed { i, (x, y) -> pt(x, y).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
        val dash = if (l.size > 10) PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())) else null
        drawPath(path, Color.Black.copy(alpha = 0.35f), style = Stroke(3.dp.toPx(), pathEffect = dash))
        drawPath(path, Color(0xFF26C6DA), style = Stroke(1.5.dp.toPx(), pathEffect = dash))
    }
    if (o.noise.isNotEmpty()) {
        fun way(l: List<Pair<Float, Float>>) = Path().apply { l.forEachIndexed { i, (x, y) -> pt(x, y).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
        val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
        val shade = Color.Black.copy(alpha = 0.35f)
        for (n in o.noise) way(n.calm).let { drawPath(it, shade, style = Stroke(2.dp.toPx(), pathEffect = dash)); drawPath(it, Color.White.copy(alpha = 0.75f), style = Stroke(1.dp.toPx(), pathEffect = dash)) }
        for (n in o.noise) way(n.real).let { drawPath(it, shade, style = Stroke(2.6.dp.toPx())); drawPath(it, NOISE, style = Stroke(1.4.dp.toPx())) }
        for (n in o.noise) {
            val a = pt(n.calmNow.first, n.calmNow.second); val b = pt(n.realNow.first, n.realNow.second)
            drawLine(shade, a, b, 3.6.dp.toPx()); drawLine(Color.White, a, b, 1.8.dp.toPx())
            drawCircle(shade, 3.2.dp.toPx(), a); drawCircle(Color.White, 2.2.dp.toPx(), a)
            drawCircle(shade, 4.4.dp.toPx(), b); drawCircle(NOISE, 3.4.dp.toPx(), b)
        }
    }
    o.empties.forEach { e ->
        val p = pt(e.x, e.y)
        val c = if (e.selected) accent else Color(0xFFFFC107)
        val w = (if (e.selected) 2f else 1.3f).dp.toPx()
        listOf(pt(e.ax, e.ay), pt(e.bx, e.by)).forEachIndexed { i, q ->
            val back = Offset(2 * p.x - q.x, 2 * p.y - q.y)
            drawLine(Color.Black.copy(alpha = 0.45f), back, q, w + 2.dp.toPx())
            drawLine(if (i == 0) c else c.copy(alpha = 0.75f), back, q, w)
        }
        drawCircle(c, 3.dp.toPx(), p, style = Stroke(w))
    }
    o.selectionCenter?.let { (x, y) ->
        val p = pt(x, y)
        drawLine(accent.copy(alpha = 0.6f), p.copy(x = p.x - 5.dp.toPx()), p.copy(x = p.x + 5.dp.toPx()), 1.dp.toPx())
        drawLine(accent.copy(alpha = 0.6f), p.copy(y = p.y - 5.dp.toPx()), p.copy(y = p.y + 5.dp.toPx()), 1.dp.toPx())
    }
    fun mark(m: AnchorMark, diamond: Boolean) {
        val p = pt(m.x, m.y)
        val c = Color(m.color)
        val rad = (if (m.selected) 8 else 6).dp.toPx()
        if (diamond) {
            val path = Path().apply { moveTo(p.x, p.y - rad); lineTo(p.x + rad, p.y); lineTo(p.x, p.y + rad); lineTo(p.x - rad, p.y); close() }
            drawPath(path, Color.Black.copy(alpha = 0.5f), style = Stroke(3.dp.toPx()))
            drawPath(path, c, style = Stroke(1.6.dp.toPx()))
        } else {
            drawCircle(Color.Black.copy(alpha = 0.5f), rad, p, style = Stroke(3.dp.toPx()))
            drawCircle(c, rad, p, style = Stroke(1.6.dp.toPx()))
            drawCircle(c, 1.8.dp.toPx(), p)
        }
        if (m.selected) drawCircle(Color.White, rad + 3.dp.toPx(), p, style = Stroke(1.dp.toPx()))
        val label = measurer.measure(m.name, TextStyle(fontSize = 10.sp, color = Color.White))
        val tl = Offset(p.x + rad + 2.dp.toPx(), p.y - label.size.height / 2f)
        drawRect(Color.Black.copy(alpha = 0.55f), tl, Size(label.size.width.toFloat() + 4.dp.toPx(), label.size.height.toFloat()))
        drawText(label, topLeft = tl.copy(x = tl.x + 2.dp.toPx()))
    }
    o.pivots.forEach { mark(it, diamond = true) }
    o.anchors.forEach { mark(it, diamond = false) }
    o.boneSystem?.let { drawBones(it, ::pt, accent, measurer, bones, otherBones, dashPhase) }
}

/**
 * The net of the Grid physics under the bones, everything it does where it does it, in the colors of the sliders: lines, the firmer the
 * thicker; an outer skin; at every point a dot, larger the further it falls behind, with a ring, wider the longer it swings; a glow
 * around the bones it turns. What is being set stands out ([BoneMarks.netPart]).
 */
private fun DrawScope.drawNet(net: NetMark, marks: BoneMarks, pt: (Float, Float) -> Offset, accent: Color) {
    val only = marks.netPart
    val k = when { only != null || marks.mode == BoneMode.GRID -> 1f; marks.mode == BoneMode.WIRE -> 0.4f; else -> 0.6f }
    fun seen(p: NetPart) = if (only == null) k else if (only == p) 1f else 0.18f
    val black = Color.Black
    // the bones first: the glow lies under the net
    val glow = seen(NetPart.BONES)
    for (b in marks.bones) {
        val v = net.pull[b.id] ?: 0f
        if (v <= 0.01f) continue
        val p = pt(b.x1, b.y1); val q = pt(b.x2, b.y2); val wide = (14f + 26f * v).dp.toPx()
        // (a light edge: it shows on any picture)
        drawLine(Color.White.copy(alpha = 0.6f * glow), p, q, wide + 2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(accent.copy(alpha = 0.6f * glow), p, q, wide, cap = StrokeCap.Round)
    }
    val solid = NetPart.SOLID.color!!; val edge = NetPart.EDGE.color!!
    val pale = androidx.compose.ui.graphics.lerp(solid, Color.White, 0.6f)
    for (i in net.hold.indices) {
        val p = pt(net.lines[i * 4], net.lines[i * 4 + 1]); val q = pt(net.lines[i * 4 + 2], net.lines[i * 4 + 3])
        val skin = net.skin[i]; val h = net.hold[i]
        val a = seen(if (skin > 0f) NetPart.EDGE else NetPart.SOLID)
        val wide = (if (skin > 0f) 1.2f + 3.2f * skin else 0.6f + 2.6f * h * h).dp.toPx()
        drawLine(black.copy(alpha = 0.3f * a), p, q, wide + 1.dp.toPx())
        drawLine((if (skin > 0f) edge else androidx.compose.ui.graphics.lerp(pale, solid, h)).copy(alpha = (if (skin > 0f) 0.95f else 0.5f + 0.5f * h) * a), p, q, wide)
    }
    val cell = net.step * (pt(1f, 0f) - pt(0f, 0f)).getDistance()
    val dot = seen(NetPart.SQUISH); val ring = seen(NetPart.BOUNCE)
    for (i in net.give.indices) {
        val p = pt(net.points[i * 2], net.points[i * 2 + 1])
        val r = net.give[i] * 0.24f * cell; val w = (0.02f + 0.16f * net.swing[i]) * cell
        if (net.swing[i] > 0.02f) drawCircle(NetPart.BOUNCE.color!!.copy(alpha = 0.9f * ring), r + w / 2f, p, style = Stroke(w))
        if (net.give[i] > 0.02f) {
            if (only == NetPart.SQUISH) drawCircle(Color.White, r + 1.dp.toPx(), p)
            drawCircle(NetPart.SQUISH.color!!.copy(alpha = dot), r, p)
        }
    }
}

/**
 * The bones. Bones mode: bones from thin and dotted (floppy) to thick (stiff), wavy the springier they are. Everywhere else
 * triangles from root to tip, outlined so they show on any color; Brush and Tune draw the line on top (it shows what is
 * edited there). Joints as rings (the selected one filled). A bit see-through while the bone tool is closed.
 */
private fun DrawScope.drawBones(
    boneSystem: BoneMarks, pt: (Float, Float) -> Offset, accent: Color, measurer: TextMeasurer,
    /** How strongly the bones show, and (while one is picked) the others ([com.subspace.stickerlab.data.AppSettings.boneOpacity]). */
    opacity: Float, others: Float, dashPhase: Float = 0f,
) {
    val full = (if (boneSystem.editing) 1f else 0.8f) * opacity
    // (what marks the picked ones takes half of it only: it shows on faint bones too)
    val mark = (if (boneSystem.editing) 1f else 0.8f) * (1f + opacity) / 2f
    val faint = full * if (boneSystem.bones.any { it.selected }) others else 1f
    val triangles = !boneSystem.editing || boneSystem.mode != BoneMode.BONES
    val lines = !triangles || boneSystem.mode == BoneMode.BRUSH || boneSystem.mode == BoneMode.WIRE
    boneSystem.net?.let { drawNet(it, boneSystem, pt, accent) }
    val boneColor = Color(0xFFFFB300)
    val stretchGreen = Color(0xFF00E676)
    val squishRed = Color(0xFFFF1744)
    for (b in boneSystem.bones) {
        val a = if (b.selected) full else faint
        val p = pt(b.x1, b.y1); val q = pt(b.x2, b.y2)
        if (b.plain) {
            // it only joins others: a thin line
            if (b.selected) drawLine(if (b.strong) PICKED.copy(alpha = mark) else accent.copy(alpha = 0.7f * mark), p, q, 9.dp.toPx(), cap = StrokeCap.Round)
            drawLine(Color.Black.copy(alpha = 0.55f * a), p, q, 3.5.dp.toPx(), cap = StrokeCap.Round)
            drawLine(Color(0xFFCFD8DC).copy(alpha = a), p, q, 1.5.dp.toPx(), cap = StrokeCap.Round)
            continue
        }
        val w = (1f + 4.5f * b.stiffness).dp.toPx()
        if (triangles) {
            val long = (q - p).getDistance()
            if (long < 1f) continue
            val half = (long * 0.13f).coerceIn(4.dp.toPx(), 11.dp.toPx())
            val side = Offset(-(q.y - p.y) / long * half, (q.x - p.x) / long * half)
            val tri = Path().apply { moveTo(p.x + side.x, p.y + side.y); lineTo(q.x, q.y); lineTo(p.x - side.x, p.y - side.y); close() }
            fun edge(c: Color, dp: Float) = drawPath(tri, c, style = Stroke(dp.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round))
            if (b.selected && b.strong) edge(PICKED.copy(alpha = mark), 12f) else if (b.selected) edge(accent.copy(alpha = 0.7f * mark), 10f)
            edge(Color.Black.copy(alpha = 0.7f * a), 5f)
            drawPath(tri, (b.color?.let { Color(it) } ?: boneColor).copy(alpha = (if (lines) 0.35f else 0.9f) * a))
            edge(Color.White.copy(alpha = a), 1.8f)
            if (!lines) continue
        }
        // Wire mode: the bone being edited, haloed
        if (b.selected && !triangles) drawLine(if (b.strong) PICKED.copy(alpha = mark) else accent.copy(alpha = 0.55f * mark), p, q, w + 9.dp.toPx(), cap = StrokeCap.Round)
        val dash = if (b.stiffness < 0.35f) PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), (2f + 6f * (0.35f - b.stiffness) * 3f).dp.toPx())) else null
        val path = Path()
        val len = (q - p).getDistance()
        if (b.spring > 0.08f && len > 4f) {
            // springiness: a wave along the bone, more and higher waves the springier
            val nx = -(q.y - p.y) / len; val ny = (q.x - p.x) / len
            val waves = 1.5f + 5f * b.spring
            val amp = (1.5f + 5f * b.spring).dp.toPx()
            val steps = 48
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val off = amp * kotlin.math.sin(t * waves * 2 * Math.PI).toFloat() * kotlin.math.sin(t * Math.PI).toFloat()
                val x = p.x + (q.x - p.x) * t + nx * off; val y = p.y + (q.y - p.y) * t + ny * off
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
        } else { path.moveTo(p.x, p.y); path.lineTo(q.x, q.y) }
        drawPath(path, Color.Black.copy(alpha = 0.45f * a), style = Stroke(w + 2.dp.toPx(), pathEffect = dash))
        if (b.color != null) {
            // Weight mode: the bone in its weight color
            drawPath(path, Color(b.color).copy(alpha = a), style = Stroke(w + if (b.selected) 1.dp.toPx() else 0f, pathEffect = dash))
        } else {
            // root yellow; toward the tip green (stretches) and / or red (squishes), the more the stronger
            val st = b.stretch.coerceIn(0f, 1f); val sq = b.squish.coerceIn(0f, 1f)
            val tip = if (st + sq < 0.02f) boneColor else androidx.compose.ui.graphics.lerp(
                boneColor, androidx.compose.ui.graphics.lerp(stretchGreen, squishRed, sq / (st + sq)), 0.45f + 0.55f * maxOf(st, sq),
            )
            val brush = androidx.compose.ui.graphics.Brush.linearGradient(listOf(boneColor.copy(alpha = a), tip.copy(alpha = a)), p, q)
            drawPath(path, brush, style = Stroke(w, pathEffect = dash))
            // and a rail on each side: green = stretch, red = squish, thicker the more
            if (len > 4f) {
                val nx = -(q.y - p.y) / len; val ny = (q.x - p.x) / len
                fun rail(v: Float, side: Float, col: Color) {
                    if (v < 0.03f) return
                    val rw = (1.2f + 3f * v).dp.toPx()
                    val off = side * (w / 2f + 1.5.dp.toPx() + rw / 2f)
                    val rp = Path().apply { addPath(path, Offset(nx * off, ny * off)) }
                    drawPath(rp, Color.Black.copy(alpha = 0.4f * a), style = Stroke(rw + 1.5.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(rp, col.copy(alpha = (0.65f + 0.35f * v) * a), style = Stroke(rw, cap = StrokeCap.Round))
                }
                rail(st, 1f, stretchGreen)
                rail(sq, -1f, squishRed)
            }
        }
    }
    // names of selected bones (when they are set to show them)
    for (b in boneSystem.bones) {
        val name = b.label ?: continue
        val p = pt((b.x1 + b.x2) / 2, (b.y1 + b.y2) / 2)
        val label = measurer.measure(name, TextStyle(fontSize = 11.sp, color = Color.White))
        val tl = Offset(p.x + 8.dp.toPx(), p.y - label.size.height - 4.dp.toPx())
        drawRoundRect(
            Color.Black.copy(alpha = 0.65f), tl.copy(x = tl.x - 4.dp.toPx()),
            Size(label.size.width + 8.dp.toPx(), label.size.height.toFloat()),
            androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
        )
        drawText(label, topLeft = tl)
    }
    // angle limits: how far each bone may swing (strong while painting limits)
    val limitMode = boneSystem.limitsStrong && boneSystem.editing
    for (b in boneSystem.bones) {
        val arc = b.arc?.takeIf { !b.plain || limitMode } ?: continue
        val c = pt(arc.cx, arc.cy)
        val r = arc.r * (pt(1f, 0f).x - pt(0f, 0f).x)
        val a = if (b.selected) full else faint
        if (r < 2f) continue
        val col = if (arc.own) Color(0xFF26C6DA) else Color(0xFF80DEEA)
        val tl = Offset(c.x - r, c.y - r); val sz = androidx.compose.ui.geometry.Size(2 * r, 2 * r)
        drawArc(col.copy(alpha = (if (limitMode) 0.35f else 0.14f) * a), arc.start, arc.sweep, true, tl, sz)
        drawArc(col.copy(alpha = (if (limitMode) 0.9f else 0.35f) * a), arc.start, arc.sweep, true, tl, sz, style = Stroke(1.5.dp.toPx()))
    }
    for (j in boneSystem.joints) {
        val p = pt(j.x, j.y)
        val r = (if (j.selected) 7 else 5.5f).toFloat().dp.toPx()
        val a = if (j.selected) mark else faint
        drawCircle(Color.Black.copy(alpha = 0.5f * a), r + 1.5.dp.toPx(), p)
        drawCircle(if (j.selected) accent.copy(alpha = a) else Color.White.copy(alpha = a), r, p)
        drawCircle(boneColor.copy(alpha = a), r, p, style = Stroke(2.dp.toPx()))
    }
    // Connect: the new bone being pulled from a joint
    boneSystem.link?.let { (a, b) ->
        val p = pt(a.first, a.second); val q = pt(b.first, b.second)
        drawLine(Color.Black.copy(alpha = 0.45f), p, q, 4.dp.toPx(), cap = StrokeCap.Round)
        drawLine(Color(0xFF69F0AE), p, q, 2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
        drawCircle(Color(0xFF69F0AE), 9.dp.toPx(), p, style = Stroke(2.dp.toPx()))
    }
    fun closed(line: List<Pair<Float, Float>>) = Path().apply { line.forEachIndexed { i, (x, y) -> pt(x, y).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }; close() }
    for (area in boneSystem.parts) {
        // its lines put together: one outline around what is left
        var path = Path()
        for ((line, add) in area.lines) if (line.size > 2) path = Path.combine(
            if (add) androidx.compose.ui.graphics.PathOperation.Union else androidx.compose.ui.graphics.PathOperation.Difference, path, closed(line),
        )
        val col = Color(area.color)
        if (area.selected) drawPath(path, col.copy(alpha = if (area.strong) 0.4f else 0.18f))
        if (area.selected && area.strong) drawPath(path, PICKED, style = Stroke(9.dp.toPx()))
        drawPath(path, Color.Black.copy(alpha = 0.55f), style = Stroke((if (area.selected) 5.5f else 4f).dp.toPx()))
        drawPath(path, col, style = Stroke((if (area.selected) 3.5f else 2f).dp.toPx()))
        // picked: a dotted white outline that marches along, so it is easy to tell
        if (area.selected) {
            val on = 6.dp.toPx(); val off = 5.dp.toPx()
            drawPath(path, Color.White, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(on, off), dashPhase * (on + off))))
        }
    }
    // the picked area's outline: its points, the selected one with its two handles
    for (m in boneSystem.curve.sortedBy { it.selected }) {
        val p = pt(m.at.x, m.at.y); val r = (if (m.selected) 6.5f else 5f).dp.toPx()
        if (m.selected) for (h in listOf(pt(m.at.inX, m.at.inY), pt(m.at.outX, m.at.outY))) {
            drawLine(Color.Black.copy(alpha = 0.5f), p, h, 3.dp.toPx())
            drawLine(PICKED, p, h, 1.5.dp.toPx())
            drawCircle(Color.Black.copy(alpha = 0.5f), 6.5.dp.toPx(), h); drawCircle(PICKED, 5.dp.toPx(), h)
        }
        fun box(half: Float, c: Color) = drawRect(c, Offset(p.x - half, p.y - half), Size(2 * half, 2 * half))
        // (a sharp corner is a square, a round one a dot)
        val fill = if (m.selected) PICKED else Color.White
        if (m.at.smooth) { drawCircle(Color.Black.copy(alpha = 0.6f), r + 1.5.dp.toPx(), p); drawCircle(fill, r, p) }
        else { box(r + 1.5.dp.toPx(), Color.Black.copy(alpha = 0.6f)); box(r, fill) }
    }
    fun open(line: List<Pair<Float, Float>>) = Path().apply { line.forEachIndexed { i, (x, y) -> pt(x, y).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
    // the cuts in the picture: strong while they are drawn, else a hint
    val strong = boneSystem.mode == BoneMode.SPLIT
    val dashes = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 4.dp.toPx()))
    fun cut(line: List<Pair<Float, Float>>, picked: Boolean, k: Float = if (strong) 1f else 0.6f) {
        val path = open(line)
        if (picked) drawPath(path, PICKED, style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, Color.Black.copy(alpha = 0.6f * k), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, Color(0xFFFF5252).copy(alpha = k), style = Stroke(2.dp.toPx(), pathEffect = dashes))
    }
    boneSystem.cuts.forEach { (line, picked) -> cut(line, picked) }
    if (boneSystem.cutting) { if (boneSystem.lasso.size > 1) cut(boneSystem.lasso, false, 1f) }
    else if (boneSystem.lasso.size > 1) {
        val path = closed(boneSystem.lasso)
        drawPath(path, (boneSystem.lassoColor?.let { Color(it) } ?: accent).copy(alpha = 0.25f))
        drawPath(path, Color.Black.copy(alpha = 0.5f), style = Stroke(3.5.dp.toPx()))
        drawPath(path, Color.White, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))))
    }
    // the corners set so far: the first closes the line once there are three
    if (boneSystem.lassoCorners) boneSystem.lasso.forEachIndexed { i, (x, y) ->
        val p = pt(x, y); val closes = i == 0 && boneSystem.lasso.size >= 3
        val r = (if (closes) 7.5f else 5f).dp.toPx()
        drawCircle(Color.Black.copy(alpha = 0.6f), r + 1.5.dp.toPx(), p)
        drawCircle(if (closes) Color(0xFF69F0AE) else Color.White, r, p)
    }
    boneSystem.finger?.let { (x, y) ->
        val p = pt(x, y)
        val r = boneSystem.radius * (pt(1f, 0f).x - pt(0f, 0f).x)
        val c = Color.White
        drawCircle(Color.Black.copy(alpha = 0.4f), r, p, style = Stroke(3.dp.toPx()))
        drawCircle(c, r, p, style = Stroke(1.5.dp.toPx()))
    }
}

/** Around what is picked while several bones or areas are. */
private val PICKED = Color(0xFF40C4FF)

/** How far the bone tool may zoom out (to edit joints outside the frame). */
const val RIG_MIN_ZOOM = 0.3f

private fun fitRect(r: Rect, w: Int, h: Int): Rect {
    val s = min(r.width / w, r.height / h)
    val dw = w * s; val dh = h * s
    return Rect(Offset(r.left + (r.width - dw) / 2, r.top + (r.height - dh) / 2), Size(dw, dh))
}

fun DrawScope.drawPreviewBackground(r: Rect, bg: PreviewBackground, custom: Color, matte: Color) {
    clipRect(r.left, r.top, r.right, r.bottom) {
        when (bg) {
            PreviewBackground.WHITE -> drawRect(Color.White, r.topLeft, r.size)
            PreviewBackground.BLACK -> drawRect(Color.Black, r.topLeft, r.size)
            PreviewBackground.GREEN -> drawRect(Color(0xFF00C853), r.topLeft, r.size)
            PreviewBackground.CUSTOM -> drawRect(custom, r.topLeft, r.size)
            PreviewBackground.MATTE -> drawRect(matte, r.topLeft, r.size)
            // typical messenger chat wallpapers
            PreviewBackground.CHAT_LIGHT -> drawRect(Color(0xFFE6DDD4), r.topLeft, r.size)
            PreviewBackground.CHAT_DARK -> drawRect(Color(0xFF0B141A), r.topLeft, r.size)
            PreviewBackground.CHECKER_LIGHT -> checker(r, Color(0xFFF2F2F2), Color(0xFFD4D4D4))
            PreviewBackground.CHECKER_DARK -> checker(r, Color(0xFF2E2E2E), Color(0xFF3F3F3F))
        }
    }
}

private fun DrawScope.checker(r: Rect, a: Color, b: Color) {
    val cell = 12f * density
    drawRect(a, r.topLeft, r.size)
    var y = r.top
    var row = 0
    while (y < r.bottom) {
        var x = r.left + if (row % 2 == 0) 0f else cell
        while (x < r.right) {
            drawRect(b, Offset(x, y), Size(cell, cell))
            x += cell * 2
        }
        y += cell
        row++
    }
}

/** The preview's edge the buttons lie along ([edgeFade] behind them all); null: on their own, each with a soft glow behind it. */
enum class ButtonEdge { LEFT, RIGHT, TOP }

/** How strongly the buttons along the preview's edge show: faint, as they stay on screen all the time (burn-in). */
@Composable
fun edgeButtonAlpha(on: Boolean): Float = if (LocalButtonEdge.current == null) 1f else if (on) 0.6f else 0.4f

val LocalButtonEdge = androidx.compose.runtime.staticCompositionLocalOf<ButtonEdge?> { null }

/** What lies behind the buttons along the preview's [edge]: nothing but the surface color, fading out into the picture. */
@Composable
fun Modifier.edgeFade(edge: ButtonEdge): Modifier {
    val c = MaterialTheme.colorScheme.surface
    return drawBehind { drawRect(fadeFrom(edge, size, c, 0.85f)) }
}

private fun fadeFrom(edge: ButtonEdge, size: Size, c: Color, a: Float): Brush {
    val stops = arrayOf(0f to c.copy(alpha = a), 0.45f to c.copy(alpha = a * 0.6f), 1f to c.copy(alpha = 0f))
    return when (edge) {
        ButtonEdge.LEFT -> Brush.horizontalGradient(*stops, startX = 0f, endX = size.width)
        ButtonEdge.RIGHT -> Brush.horizontalGradient(*stops, startX = size.width, endX = 0f)
        ButtonEdge.TOP -> Brush.verticalGradient(*stops, startY = 0f, endY = size.height)
    }
}

/** Behind one button over the preview: a soft round glow in the accent while it is on, and without an [LocalButtonEdge] one in the surface color. */
@Composable
fun Modifier.buttonFade(on: Boolean): Modifier {
    val edge = LocalButtonEdge.current
    val accent = MaterialTheme.colorScheme.primary
    val back = MaterialTheme.colorScheme.surface
    return drawBehind {
        val r = 22.dp.toPx()
        fun glow(c: Color, a: Float) = drawCircle(Brush.radialGradient(0f to c.copy(alpha = a), 0.55f to c.copy(alpha = a * 0.7f), 1f to c.copy(alpha = 0f), center = center, radius = r), r)
        if (edge == null) glow(back, 0.8f)
        if (on) glow(accent, if (edge == null) 0.35f else 0.15f)
    }
}

/** An icon over the preview with a tap and a long-press action; [onLongClick] null = holding is a tap (no hold mark). */
@Composable
fun ViewButton(icon: ImageVector, label: String, checked: Boolean, onClick: () -> Unit, onLongClick: (() -> Unit)? = null, narrow: Boolean = false) {
    val haptic = LocalHapticFeedback.current
    Box(
        Modifier.size(width = if (narrow) 28.dp else 44.dp, height = 44.dp).buttonFade(checked).alpha(edgeButtonAlpha(checked)).holdHint(onLongClick != null)
            .combinedClickable(
                onClickLabel = label,
                onClick = onClick,
                onLongClick = onLongClick?.let { l -> { haptic.performHapticFeedback(HapticFeedbackType.LongPress); l() } },
            ),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(if (narrow) 16.dp else 20.dp), tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface) }
}

/** 3 × 3 grid of preview backgrounds, and the custom color below it. */
@Composable
fun BackgroundGrid(
    selected: PreviewBackground,
    custom: Color,
    matte: Color,
    onSelect: (PreviewBackground) -> Unit,
    /** Null: no color can be picked here. */
    onEditCustom: (() -> Unit)?,
) {
    Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PreviewBackground.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { b ->
                    val sel = b == selected
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(92.dp)) {
                        Canvas(
                            Modifier.size(width = 92.dp, height = 40.dp).clip(RoundedCornerShape(8.dp))
                                .border(if (sel) 3.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else Color.Gray, RoundedCornerShape(8.dp))
                                .clickable { onSelect(b) },
                        ) { drawPreviewBackground(Rect(Offset.Zero, size), b, custom, matte) }
                        Text(b.label, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
        }
        if (onEditCustom != null) TextButton(onClick = onEditCustom) {
            Box(Modifier.size(18.dp).background(custom, RoundedCornerShape(4.dp)).border(1.dp, Color.Gray, RoundedCornerShape(4.dp)))
            Icon(Icons.Filled.Edit, null, Modifier.padding(start = 6.dp).size(16.dp))
            Text(" Custom color", fontSize = 12.sp)
        }
    }
}
