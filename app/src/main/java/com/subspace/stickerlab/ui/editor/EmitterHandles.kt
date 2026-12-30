package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ParticleSpecs
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A particle system's emitter on the preview (frame 0..1): its [kind] ([ParticleSpecs.EMITTERS]) around [center], [w] by [h] frames
 * large along the system's own axes [ax] / [ay] (as they lie in the frame, for a length of one frame); the way the particles
 * fly ([direction], null = not one way for all: it is measured from an anchor), how far ([distance]) and spread over how many degrees.
 */
data class EmitterMark(
    val kind: Int, val center: Pair<Float, Float>, val ax: Pair<Float, Float>, val ay: Pair<Float, Float>,
    val w: Float, val h: Float, val direction: Float?, val spread: Float, val distance: Float,
    /** [direction] is measured on the frame, however the system is turned. */
    val onFrame: Boolean,
    /** [distance] for a speed setting of 1 ([ParticleSpecs.farPerSpeed]). */
    val perSpeed: Float = 1f,
    /** A shape or picture: places of its outer skin where particles are let out, along [ax] / [ay] from the center. */
    val skin: List<Pair<Float, Float>> = emptyList(),
    /** It has a size of its own to drag (a picture where it is in the scene has not). */
    val sized: Boolean = true,
) {
    val mapped get() = kind == ParticleSpecs.EMITTER_SHAPE || kind == ParticleSpecs.EMITTER_PICTURE
    val hasWidth get() = kind in 1..4 || mapped && sized
    val hasHeight get() = kind in 2..4 || mapped && sized

    companion object {
        fun of(el: Element, center: Pair<Float, Float>, ax: Pair<Float, Float>, ay: Pair<Float, Float>, skin: List<Pair<Float, Float>> = emptyList()): EmitterMark {
            val space = el.particle("dirSpace").roundToInt()
            // a random direction: the middle of its range
            val dir = ParticleSpecs.randomField(el, "direction")?.range(el)?.let { (a, b) -> (a + b) / 2f } ?: el.particle("direction")
            val per = ParticleSpecs.farPerSpeed(el)
            return EmitterMark(
                el.particle("emitter").roundToInt(), center, ax, ay, el.particle("emitW"), el.particle("emitH"),
                dir.takeIf { space != ParticleSpecs.SPACE_ANCHOR && space != ParticleSpecs.SPACE_SKIN }, el.particle("spread"), el.particle("speed") * per, space == ParticleSpecs.SPACE_GLOBAL, per,
                skin, el.particle("emitter").roundToInt() != ParticleSpecs.EMITTER_PICTURE || el.particle("emitOn") < 0.5f,
            )
        }

        /** The skin of [el]'s shape or [picture], laid out as its particles are ([com.subspace.stickerlab.anim.ParticleSystem]); [size] = the frame's px. */
        fun skinOf(el: Element, picture: com.subspace.stickerlab.anim.EmitterPicture?, size: Float): List<Pair<Float, Float>> {
            val map = com.subspace.stickerlab.anim.EmitterMap.of(el, picture?.bitmap) ?: return emptyList()
            val all = map.skin(el, 220)
            val isPicture = el.particle("emitter").roundToInt() == ParticleSpecs.EMITTER_PICTURE
            val on = picture?.on
            if (isPicture && on != null) return all.map { (x, y) -> floatArrayOf(x * picture.bitmap.width, y * picture.bitmap.height).also(on::mapPoints).let { it[0] / size to it[1] / size } }
            val w = el.particle("emitW").let { if (isPicture) minOf(it, el.particle("emitH") * map.aspect) else it }
            val h = if (isPicture) w / map.aspect else el.particle("emitH")
            return all.map { (x, y) -> (x - 0.5f) * w to (y - 0.5f) * h }
        }
    }
}

/** Which handles of the emitter show: none, its size, or where the particles fly. */
enum class EmitterEdit { NONE, SIZE, DIRECTION }

enum class EmitterPart { WIDTH, HEIGHT, ARROW, SPREAD }

/** [m] on screen (px) with its handles. */
class EmitterOnScreen(val m: EmitterMark, val edit: EmitterEdit, private val frame: Rect, density: Density) {
    private val dp = density.density
    val center = Offset(frame.left + m.center.first * frame.width, frame.top + m.center.second * frame.height)
    private fun px(v: Pair<Float, Float>) = Offset(v.first * frame.width, v.second * frame.height)
    val ax = px(m.ax); val ay = px(m.ay)
    // the axes angles are measured in: the system's, or the frame's at the system's scale
    private val dx = if (m.onFrame) Offset(ax.getDistance(), 0f) else ax
    private val dy = if (m.onFrame) Offset(0f, ax.getDistance()) else ay
    class Grip(val part: EmitterPart, val at: Offset, val way: Offset = Offset.Zero)

    /** Where a particle flying [deg] at distance [far] (frames) gets. */
    fun fly(deg: Float, far: Float): Offset { val a = Math.toRadians(deg.toDouble()); return center + dx * (cos(a) * far).toFloat() + dy * (sin(a) * far).toFloat() }
    private fun way(deg: Float) = (fly(deg, 1f) - center).let { v -> v.getDistance().let { l -> if (l > 0.01f) v / l else Offset(1f, 0f) } }

    // the arrow is shorter than the way they fly, the more so the farther that is: its handle stays on the preview
    private val room = minOf(frame.width, frame.height)
    private fun shown(far: Float) = room * REACH * far / (far + room * HALF)
    private fun real(shown: Float) = shown.coerceIn(0f, room * REACH * 0.97f).let { room * HALF * it / (room * REACH - it) }

    /** Where they get by the end of their life. */
    val end = m.direction?.let { fly(it, m.distance) }
    /** The arrow's handle and those of the spread. */
    val tip = m.direction?.let { center + way(it) * (shown((end!! - center).getDistance()) + OUT * dp) }
    val wide = m.direction?.let { maxOf(48 * dp, (tip!! - center).getDistance() * 0.62f) } ?: 0f
    fun edge(side: Float): Offset = center + way((m.direction ?: 0f) + side * m.spread / 2f) * wide

    val grips: List<Grip> = when (edit) {
        EmitterEdit.NONE -> emptyList()
        EmitterEdit.SIZE -> buildList {
            fun ends(part: EmitterPart, axis: Offset, size: Float) {
                val l = axis.getDistance(); if (l < 0.5f) return
                val u = axis / l
                for (s in listOf(1f, -1f)) add(Grip(part, center + u * (s * (size / 2f * l + SIDE * dp)), u * s))
            }
            if (m.hasWidth) ends(EmitterPart.WIDTH, ax, m.w)
            if (m.hasHeight) ends(EmitterPart.HEIGHT, ay, m.h)
        }
        EmitterEdit.DIRECTION -> if (tip == null) emptyList() else listOf(Grip(EmitterPart.ARROW, tip), Grip(EmitterPart.SPREAD, edge(-1f)), Grip(EmitterPart.SPREAD, edge(1f)))
    }

    fun hit(p: Offset): Grip? = grips.minByOrNull { (it.at - p).getDistance() }?.takeIf { (it.at - p).getDistance() <= 26 * dp }

    /** The angle (−180..180, in the direction's own axes) from the center to [p]. */
    private fun angle(p: Offset): Float {
        val v = p - center
        val det = dx.x * dy.y - dx.y * dy.x
        if (abs(det) < 1e-3f) return 0f
        val a = (v.x * dy.y - v.y * dy.x) / det; val b = (dx.x * v.y - dx.y * v.x) / det
        return Math.toDegrees(atan2(b.toDouble(), a.toDouble())).toFloat()
    }

    /** The settings with [g] dragged to [p]. */
    fun drag(g: Grip, p: Offset): Map<String, Float> {
        fun size(axis: Offset) = (((p - center).let { it.x * g.way.x + it.y * g.way.y } - SIDE * dp) * 2f / axis.getDistance()).coerceIn(0f, 1.5f)
        return when (g.part) {
            EmitterPart.WIDTH -> mapOf("emitW" to size(ax))
            EmitterPart.HEIGHT -> mapOf("emitH" to size(ay))
            EmitterPart.ARROW -> angle(p).roundToInt().toFloat().let { a ->
                val one = (fly(a, 1f) - center).getDistance().coerceAtLeast(1f)
                mapOf("direction" to a, "speed" to (real((p - center).getDistance() - OUT * dp) / one / m.perSpeed).coerceIn(0f, 1.5f))
            }
            EmitterPart.SPREAD -> {
                val d = ((angle(p) - (m.direction ?: 0f)) % 360f + 540f) % 360f - 180f
                mapOf("spread" to (2f * abs(d)).roundToInt().toFloat().coerceIn(0f, 360f))
            }
        }
    }

    private companion object {
        /** How far (dp) the handles stand off what they drag, so that nothing is under them at 0. */
        const val SIDE = 14f
        const val OUT = 26f
        /** The arrow never gets longer than this share of the frame; it has half of that at [HALF]. */
        const val REACH = 0.36f
        const val HALF = 0.45f
    }
}

/** One finger on the emitter's handles, before the other gestures (as the transform box's, [transformBoxGestures]). */
suspend fun PointerInputScope.emitterGestures(mark: () -> EmitterOnScreen?, held: (Boolean) -> Unit, onDrag: (Map<String, Float>, Boolean) -> Unit) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    val m = mark() ?: return@awaitEachGesture
    val g = m.hit(down.position) ?: return@awaitEachGesture
    var last: Map<String, Float>? = null
    held(true)
    try {
        down.consume()
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            val ch = e.changes.firstOrNull { it.id == down.id } ?: break
            e.changes.forEach { it.consume() }
            if (!ch.pressed) break
            if (last == null && (ch.position - down.position).getDistance() < viewConfiguration.touchSlop / 2f) continue
            // what is dragged keeps its place under the finger
            m.drag(g, g.at + (ch.position - down.position)).let { last = it; onDrag(it, false) }
        }
    } finally {
        held(false)
        last?.let { onDrag(it, true) }
    }
}

private val EMIT = Color(0xFFFF9100)

/** The emitter's outline, and with [EmitterEdit] its handles. */
fun DrawScope.drawEmitter(b: EmitterOnScreen) {
    val m = b.m
    val shade = Color.Black.copy(alpha = 0.45f)
    val outline = Path().apply {
        fun at(x: Float, y: Float) = b.center + b.ax * (x * m.w / 2f) + b.ay * (y * m.h / 2f)
        when (m.kind) {
            1 -> { val a = at(-1f, 0f); val c = at(1f, 0f); moveTo(a.x, a.y); lineTo(c.x, c.y) }
            2, 4 -> for (i in 0..48) { val a = i / 48f * 2f * Math.PI.toFloat(); val p = at(cos(a), sin(a)); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            3 -> { listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f).forEachIndexed { i, (x, y) -> val p = at(x, y); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }; close() }
        }
    }
    if (m.kind == 2 || m.kind == 3) drawPath(outline, EMIT.copy(alpha = 0.14f))
    drawPath(outline, shade, style = Stroke(3.5.dp.toPx())); drawPath(outline, EMIT, style = Stroke(1.8.dp.toPx()))
    if (m.mapped) {
        val at = m.skin.map { (x, y) -> b.center + b.ax * x + b.ay * y }
        drawPoints(at, androidx.compose.ui.graphics.PointMode.Points, shade, 3.6.dp.toPx(), StrokeCap.Round); drawPoints(at, androidx.compose.ui.graphics.PointMode.Points, EMIT, 2.2.dp.toPx(), StrokeCap.Round)
    }
    drawCircle(shade, 4.dp.toPx(), b.center); drawCircle(EMIT, 3.dp.toPx(), b.center)
    val tip = b.tip
    if (b.edit == EmitterEdit.DIRECTION && tip != null) {
        val fan = Path().apply {
            moveTo(b.center.x, b.center.y)
            for (i in 0..32) (b.center + (b.fly((m.direction ?: 0f) + (i / 32f - 0.5f) * m.spread, 1f) - b.center).let { v -> v / v.getDistance().coerceAtLeast(0.01f) * b.wide }).let { lineTo(it.x, it.y) }
            close()
        }
        drawPath(fan, EMIT.copy(alpha = 0.2f)); drawPath(fan, EMIT.copy(alpha = 0.8f), style = Stroke(1.2.dp.toPx()))
        b.end?.let { drawLine(EMIT.copy(alpha = 0.5f), b.center, it, 1.2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))); drawCircle(EMIT.copy(alpha = 0.7f), 2.5.dp.toPx(), it) }
        drawLine(shade, b.center, tip, 4.dp.toPx(), StrokeCap.Round); drawLine(EMIT, b.center, tip, 2.4.dp.toPx(), StrokeCap.Round)
    }
    for (g in b.grips) when (g.part) {
        EmitterPart.WIDTH, EmitterPart.HEIGHT -> {
            val n = Offset(-g.way.y, g.way.x) * 6.dp.toPx()
            for ((c, w) in listOf(shade to 10f, EMIT to 7.5f, Color.White to 4.5f)) drawLine(c, g.at - n, g.at + n, w.dp.toPx(), StrokeCap.Round)
        }
        EmitterPart.ARROW -> {
            val u = (g.at - b.center).let { it / it.getDistance().coerceAtLeast(0.01f) }; val n = Offset(-u.y, u.x); val k = 9.dp.toPx()
            val head = Path().apply { (g.at + u * k).let { moveTo(it.x, it.y) }; (g.at - u * (k * 0.7f) + n * k).let { lineTo(it.x, it.y) }; (g.at - u * (k * 0.7f) - n * k).let { lineTo(it.x, it.y) }; close() }
            drawPath(head, shade, style = Stroke(3.dp.toPx())); drawPath(head, Color.White); drawPath(head, EMIT, style = Stroke(2.dp.toPx()))
        }
        EmitterPart.SPREAD -> { drawCircle(shade, 7.5.dp.toPx(), g.at); drawCircle(Color.White, 6.dp.toPx(), g.at); drawCircle(EMIT, 6.dp.toPx(), g.at, style = Stroke(1.8.dp.toPx())) }
    }
}
