package com.subspace.stickerlab.ui.editor

import android.graphics.Bitmap
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.LensSpecs
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.SceneDepth
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** How far the depth axis goes to both sides of 0: wide enough for every depth and the zero depth (in steps of 0.5). */
internal fun depthRange(doc: AnimDoc): Float {
    val reach = (SceneDepth.all(doc).values.maxOfOrNull { abs(it) } ?: 0f).coerceAtLeast(abs(SceneDepth.zero(doc))).coerceAtLeast(abs(doc.camera.lensValue("spread")))
    return (ceil((reach + 0.15f) * 2f) / 2f).coerceAtLeast(1f)
}

/**
 * The scene seen from its side: every layer a square plane, standing at its depth on an axis from
 * the left (near, −[range]) to the right (far, +[range]), all turned [angle] degrees to the line of
 * sight. Fitted into [w] × [h] px with [margin] px free around.
 *
 * A point of a plane is (u, v), 0..1 over the frame.
 */
internal class PlaneStage(val w: Float, val h: Float, val range: Float, val angle: Float, margin: Float) {
    private val sa = sin(Math.toRadians(angle.toDouble())).toFloat()
    private val ca = cos(Math.toRadians(angle.toDouble())).toFloat()
    /** The planes' side, and how far a depth of 1 is, in px. */
    val side: Float
    private val unit: Float
    /** The distance of the eye: how strong the perspective is. */
    private val eye: Float

    init {
        val halfW = (w / 2f - margin).coerceAtLeast(20f); val halfH = (h / 2f - margin).coerceAtLeast(20f)
        var p = min(halfH * 2f, halfW * 0.6f / sa)
        var r = 1f; var f = 1f
        repeat(6) {
            // (far enough away to see the outermost planes from the front too)
            f = max(3f * p, w * max(1.5f, ca / sa))
            // the near end's left edge and the far end's right edge at the margins
            val near = (halfW * f + halfW * p / 2f * ca - f * p / 2f * sa) / (f * ca + halfW * sa)
            val far = (halfW * f - halfW * p / 2f * ca - f * p / 2f * sa) / (f * ca - halfW * sa).coerceAtLeast(1f)
            r = min(near, far).coerceAtLeast(p * 0.1f)
            // the nearest corner is the tallest
            val tall = p / 2f * f / (f - p / 2f * ca - r * sa)
            if (tall > halfH) p *= halfH / tall
        }
        side = p; eye = f; unit = r / range
    }

    /** Point ([u], [v]) of the plane at [depth] on the screen. */
    fun at(u: Float, v: Float, depth: Float): Offset {
        val x = (u - 0.5f) * side; val z = depth * unit
        val k = eye / (eye - x * ca + z * sa)
        return Offset(w / 2f + (x * sa + z * ca) * k, h / 2f + (v - 0.5f) * side * k)
    }

    /** Where screen point [o] is on the plane at [depth]. */
    fun on(o: Offset, depth: Float): Offset {
        val sx = o.x - w / 2f; val z = depth * unit
        val x = (sx * (eye + z * sa) - eye * z * ca) / (eye * sa + sx * ca)
        val k = eye / (eye - x * ca + z * sa)
        return Offset(x / side + 0.5f, (o.y - h / 2f) / k / side + 0.5f)
    }

    /** The depth at which the middle of a plane is at screen [x]. */
    fun depthAt(x: Float): Float { val sx = x - w / 2f; return sx * eye / (eye * ca - sx * sa).coerceAtLeast(eye * 0.05f) / unit }

    /** The plane's corners, clockwise from the top left: x, y each. */
    fun corners(depth: Float): FloatArray = listOf(at(0f, 0f, depth), at(1f, 0f, depth), at(1f, 1f, depth), at(0f, 1f, depth)).flatMap { listOf(it.x, it.y) }.toFloatArray()
}

/** A layer in the planes view. */
internal class LayerPlane(val id: String, val name: String, val depth: Float, val color: Int, val picture: Bitmap?)

/** The planes of [doc], the farthest first (as they are drawn); one is drawn over another at the same depth when it is in the scene. */
internal fun layerPlanes(doc: AnimDoc, pictures: Map<String, Bitmap>): List<LayerPlane> {
    val depths = SceneDepth.all(doc)
    // the colors of the list below (Layers › Depth)
    val colors = tree(doc, bones = false).mapIndexed { i, r -> r.el.id to rowColor(i).toArgb() }.toMap()
    return doc.drawOrder().filter { it.kind.draws && doc.shown(it) }
        .map { LayerPlane(it.id, it.name.ifBlank { it.kind.label }, depths[it.id] ?: 0f, colors[it.id] ?: 0xFF888888.toInt(), pictures[it.id]) }
        .sortedByDescending { it.depth }
}

internal object PlanesView {
    const val ANGLE = 25f
    val ANGLES = 12f..70f

    /** The picture plane at zero depth, as something to grab. */
    const val ZERO = "#zero"

    /** Every plane's foot: those at (nearly) the same depth one above the other, each to be grabbed. */
    fun feet(s: PlaneStage, planes: List<LayerPlane>, dp: Float): List<Offset> {
        val out = ArrayList<Offset>()
        for (p in planes) {
            var o = foot(s, p.depth, dp)
            while (out.any { (it - o).getDistance() < 10f * dp }) o -= Offset(0f, 11f * dp)
            out += o
        }
        return out
    }
    /** Where the foot of the plane at [depth] is: below its middle. */
    fun foot(s: PlaneStage, depth: Float, dp: Float) = s.at(0.5f, 1f, depth) + Offset(0f, 9f * dp)
    /** The grip of the zero depth: above its middle. */
    fun grip(s: PlaneStage, depth: Float, dp: Float) = s.at(0.5f, 0f, depth) - Offset(0f, 9f * dp)

    /**
     * What is at [o]: a foot, the zero depth's grip ([zero]: it can be moved), what a layer shows
     * there (the front one), or anywhere on the selected plane; null = nothing.
     */
    fun hit(s: PlaneStage, planes: List<LayerPlane>, o: Offset, selected: String?, zero: Float?, dp: Float): String? {
        if (zero != null && (grip(s, zero, dp) - o).getDistance() < 20f * dp) return ZERO
        planes.zip(feet(s, planes, dp)).map { (p, f) -> p to (f - o).getDistance() }.filter { it.second < 16f * dp }
            .minByOrNull { (p, d) -> d - if (p.id == selected) 3f * dp else 0f }?.let { return it.first.id }
        fun inside(p: LayerPlane) = s.on(o, p.depth).takeIf { it.x in 0f..1f && it.y in 0f..1f }
        planes.lastOrNull { p ->
            val q = inside(p)
            val b = p.picture
            q != null && b != null && (b.getPixel((q.x * (b.width - 1)).toInt(), (q.y * (b.height - 1)).toInt()) ushr 24) > 24
        }?.let { return it.id }
        return planes.firstOrNull { it.id == selected && inside(it) != null }?.id
    }

    /** [zero] = the zero depth, [scale] = what the layer at a depth is scaled / moved by (null = no field of view). */
    fun draw(c: android.graphics.Canvas, s: PlaneStage, planes: List<LayerPlane>, selected: String?, zero: Float, movable: Boolean, scale: ((Float) -> String)?, dp: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val pic = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val m = Matrix()
        // the floor: the axis the planes stand on, with a tick at every half
        p.style = Paint.Style.STROKE; p.strokeWidth = dp; p.color = 0x66FFFFFF
        val a = foot(s, -s.range, dp); val b = foot(s, s.range, dp)
        c.drawLine(a.x, a.y, b.x, b.y, p)
        val n = (s.range * 2f).toInt()
        for (i in -n..n) { val q = foot(s, i / 2f, dp); val t = (if (i == 0) 4f else 2f) * dp; c.drawLine(q.x, q.y - t, q.x, q.y + t, p) }
        fun outline(depth: Float) = s.corners(depth).let { v -> Path().apply { moveTo(v[0], v[1]); lineTo(v[2], v[3]); lineTo(v[4], v[5]); lineTo(v[6], v[7]); close() } }
        fun zeroPlane() {
            if (scale == null) return
            p.style = Paint.Style.STROKE; p.color = 0xFFB69DF8.toInt(); p.strokeWidth = 1.2f * dp
            p.pathEffect = DashPathEffect(floatArrayOf(5f * dp, 4f * dp), 0f)
            c.drawPath(outline(zero), p)
            p.pathEffect = null
            if (movable) { p.style = Paint.Style.FILL; grip(s, zero, dp).let { g -> c.drawCircle(g.x, g.y, 5f * dp, p) } }
        }
        var zeroDone = false
        for (pl in planes) {
            if (!zeroDone && pl.depth <= zero) { zeroPlane(); zeroDone = true }
            val sel = pl.id == selected
            val o = outline(pl.depth)
            p.style = Paint.Style.FILL; p.color = if (sel) 0x2EFFFFFF else 0x14FFFFFF
            c.drawPath(o, p)
            pl.picture?.let { b ->
                val w = b.width.toFloat(); val h = b.height.toFloat()
                m.setPolyToPoly(floatArrayOf(0f, 0f, w, 0f, w, h, 0f, h), 0, s.corners(pl.depth), 0, 4)
                c.drawBitmap(b, m, pic)
            }
            p.style = Paint.Style.STROKE; p.color = pl.color; p.strokeWidth = (if (sel) 2.2f else 1f) * dp
            c.drawPath(o, p)
        }
        if (!zeroDone) zeroPlane()
        // the feet over everything, the selected one on top
        p.style = Paint.Style.FILL
        for ((pl, f) in planes.zip(feet(s, planes, dp)).sortedBy { it.first.id == selected }) {
            p.color = 0xFF202024.toInt(); c.drawCircle(f.x, f.y, (if (pl.id == selected) 7.5f else 5.5f) * dp, p)
            p.color = pl.color; c.drawCircle(f.x, f.y, (if (pl.id == selected) 6f else 4f) * dp, p)
        }
        // near and far, and the selected layer's name and depth
        p.textSize = 9.5f * dp; p.color = 0xCCFFFFFF.toInt()
        p.textAlign = Paint.Align.LEFT; c.drawText("near", 6f * dp, s.h - 5f * dp, p)
        p.textAlign = Paint.Align.RIGHT; c.drawText("far", s.w - 6f * dp, s.h - 5f * dp, p)
        planes.firstOrNull { it.id == selected }?.let { pl ->
            p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD; p.color = pl.color; p.textSize = 10.5f * dp
            val depth = "%+.2f".format(pl.depth)
            val name = if (pl.name.length > 18) pl.name.take(17) + "…" else pl.name
            // the longest that fits between "near" and "far"
            val room = s.w - 68f * dp
            val text = listOfNotNull(scale?.let { "$name  $depth  ${it(pl.depth)}" }, "$name  $depth", depth).let { l -> l.firstOrNull { p.measureText(it) <= room } ?: l.last() }
            val half = min(p.measureText(text), room) / 2f
            c.drawText(text, foot(s, pl.depth, dp).x.coerceIn(half + 34f * dp, max(half + 34f * dp, s.w - half - 34f * dp)), s.h - 5f * dp, p)
        }
    }
}

/**
 * Layers › Depth: the layers as planes seen from the side, in the split upper screen. Drag a layer
 * (or its foot) sideways to set its depth, the dashed zero depth by its grip, empty room to turn the view.
 */
@Composable
internal fun LayerPlanesPane(ui: EditorUi, vm: EditorViewModel, stacked: Boolean, onLayout: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    DisposableEffect(vm) { vm.showPlanes(true); onDispose { vm.showPlanes(false) } }
    val pictures by vm.planePictures.collectAsStateWithLifecycle()
    val doc = ui.doc
    val cam = doc.camera
    val fov = if (cam.visible) cam.lensValue("fov") else 0f
    val planes = remember(doc, pictures) { layerPlanes(doc, pictures) }
    val zero = remember(doc) { SceneDepth.zero(doc) }
    val movable = fov > 0f && cam.zeroAt == null
    var angle by rememberSaveable { mutableFloatStateOf(PlanesView.ANGLE) }
    // the axis stays as it is while something is dragged along it
    var held by remember { mutableStateOf<Float?>(null) }
    val range = held ?: remember(doc) { depthRange(doc) }
    val selected = ui.selected?.id
    val now by rememberUpdatedState(Triple(planes, selected, if (movable) zero else null))
    val rangeNow by rememberUpdatedState(range)
    Box(modifier.background(Color(0xFF17171B))) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(vm) {
                val dp = density
                fun stage() = PlaneStage(size.width.toFloat(), size.height.toFloat(), rangeNow, angle, MARGIN * dp)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val s = stage()
                    val got = PlanesView.hit(s, now.first, down.position, now.second, now.third, dp)
                    var moved = false
                    var last = s.depthAt(down.position.x)
                    try {
                        while (true) {
                            val e = awaitPointerEvent()
                            val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!moved) {
                                val d = ch.position - down.position
                                if (hypot(d.x, d.y) > viewConfiguration.touchSlop) {
                                    moved = true
                                    if (got != null) { held = rangeNow; last = s.depthAt(ch.position.x); if (got != PlanesView.ZERO) vm.select(got) }
                                }
                            } else if (got == null) {
                                angle = (angle + (ch.position.x - ch.previousPosition.x) / dp * 0.2f).coerceIn(PlanesView.ANGLES)
                            } else {
                                val z = s.depthAt(ch.position.x)
                                val by = z - last
                                last = z
                                if (by != 0f) vm.moveInDepth(got.takeIf { it != PlanesView.ZERO }, by)
                            }
                            ch.consume()
                            if (!ch.pressed) break
                        }
                    } finally {
                        held = null
                        if (moved && got != null) vm.commit()
                    }
                    if (!moved && got != null && got != PlanesView.ZERO) vm.select(got)
                }
            },
        ) {
            val s = PlaneStage(size.width, size.height, range, angle, MARGIN * density)
            val parallax = LensSpecs.parallax(cam.lens)
            val scale: ((Float) -> String)? = if (fov <= 0f) null else { d -> (if (parallax) "moves " else "size ") + "%.0f %%".format(LensSpecs.scaleFor(cam.lens, fov, d, zero) * 100f) }
            drawIntoCanvas { PlanesView.draw(it.nativeCanvas, s, planes, selected, zero, movable, scale, density) }
        }
        Surface(Modifier.align(Alignment.TopStart).padding(4.dp), shape = RoundedCornerShape(10.dp), color = Color(0xCC202024)) {
            Row(Modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Icon(Icons.Filled.Layers, null, Modifier.size(14.dp), tint = Color(0xFFB69DF8))
                Text(if (LensSpecs.inverted(cam.lens)) "Parallax, inverted" else if (LensSpecs.parallax(cam.lens)) "Parallax" else "Depth", fontSize = 11.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 100.dp))
                if (abs(angle - PlanesView.ANGLE) > 0.5f) Text(
                    "%.0f° ↺".format(angle), fontSize = 11.sp, color = Color(0xFFB69DF8), maxLines = 1,
                    modifier = Modifier.clickable { angle = PlanesView.ANGLE }.padding(horizontal = 6.dp, vertical = 8.dp),
                )
                SplitLayoutButton(stacked, onLayout, Color.White)
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) { Icon(Icons.Filled.Close, "Close the planes view", Modifier.size(16.dp), tint = Color.White) }
            }
        }
        if (planes.isEmpty()) Text("No layers yet", fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.align(Alignment.Center))
    }
}

private const val MARGIN = 26f

/** An element's own depth (or, [id] null, the camera's zero depth) moved [by], within its slider's range. */
internal fun movedInDepth(doc: AnimDoc, id: String?, by: Float): AnimDoc {
    val path = if (id == null) Props.lens(AnimDoc.CAMERA_ID, "focus") else Props.transform(id, "depth")
    val spec = (if (id == null) LensSpecs.param("focus") else null) ?: LensSpecs.DEPTH
    val own = doc.ranges.lastOrNull { it.path == path }
    val lo = own?.let { min(it.min, it.max) } ?: spec.min
    val hi = own?.let { max(it.max, it.min + 1e-3f) } ?: spec.max
    return Props.setNumber(doc, path, ((Props.number(doc, path) ?: spec.default) + by).coerceIn(lo, hi))
}
