package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.CurvePoint
import com.subspace.stickerlab.data.CurveShapes
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.TimeCurve
import com.subspace.stickerlab.data.WeightMap
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Ready-made falloffs of a brush, from its rim (0) to its center (1). */
object BrushFalloff {
    val SMOOTH = TimeCurve(falloff = 4)
    val PRESETS: List<Pair<String, TimeCurve>> = listOf(
        "Smooth" to SMOOTH,
        "Linear" to TimeCurve(falloff = CurveShapes.LINEAR),
        "Round" to TimeCurve(falloff = 6),
        "Pointed" to TimeCurve(falloff = 2),
        "Flat" to TimeCurve(listOf(CurvePoint(0.35f, 1f)), falloff = 4),
        "Hard" to TimeCurve(listOf(CurvePoint(0.04f, 1f)), falloff = CurveShapes.LINEAR),
    )
}

/**
 * A stroke of the weight brush over [start]: the finger's way made round, with dabs evenly spaced along it, so it paints the
 * same however fast it goes. With a [mask] it stays on the part of the picture it began on: neither what the brush covers
 * across a transparent gap nor what the finger passes over there is painted.
 */
class WeightStroke(start: WeightMap, private val boneSystem: BoneSystem, private val mask: PictureMask?) {
    /** The map painted (finer than an older one), its channels and shares. */
    val map: WeightMap
    val channels: List<String>
    val f: FloatArray
    private var dirty: IntArray? = null
    /** The cells changed since this was asked last (left, top, right, bottom); null = none. */
    @Synchronized fun changed(): IntArray? = dirty.also { dirty = null }

    init {
        val (g, c) = Weights.withAllBones(Weights.decode(start), start.res, start.channels, boneSystem)
        channels = c
        val res = max(start.res, Weights.PAINT_RES)
        f = if (res == start.res) g.copyOf() else Weights.resized(g, start.res, c.size, res)
        map = start.copy(res = res, channels = c)
    }

    private var scratch: FloatArray? = null
    /** The points the brush reached last: it goes on from there. */
    private var on: BooleanArray? = null
    private var lx = 0f; private var ly = 0f
    // the middle between the last two points of the finger: the way goes through these, bent toward the points
    private var mx = 0f; private var my = 0f
    /** How far the way went since the last dab. */
    private var since = 0f
    private var began = false

    /** What a dab does ([Weights.dab]). */
    class Brush(
        val channel: Int, val op: WeightOp, val radius: Float, val strength: Float, val more: Boolean, val target: Float,
        /** From the rim (0) to the center (1): how strong it is there. */
        curve: TimeCurve = BrushFalloff.SMOOTH,
    ) {
        internal val falloff: FloatArray? = if (curve == BrushFalloff.SMOOTH) null else FloatArray(65) { curve.eval(it / 64f) }
    }

    /** The finger is at ([x], [y]) (local units) now. */
    fun to(x: Float, y: Float, b: Brush) {
        if (!began) { began = true; lx = x; ly = y; mx = x; my = y; since = 0f; dab(x, y, 0f, 0f, b); return }
        val nx = (lx + x) / 2; val ny = (ly + y) / 2
        curve(nx, ny, b)
        lx = x; ly = y
    }

    /** The finger was let go: the rest of the way, to where it was last. */
    fun end(b: Brush) { if (began) curve(lx, ly, b) }

    /** From the last middle to ([ex], [ey]), bent toward the finger's last point, with a dab every [SPACING] of the radius. */
    private fun curve(ex: Float, ey: Float, b: Brush) {
        val gap = max(b.radius * SPACING, 1e-4f)
        val long = hypot(lx - mx, ly - my) + hypot(ex - lx, ey - ly)
        val n = max(1, (long / gap * 4f).toInt()).coerceAtMost(2000)
        var px = mx; var py = my
        for (i in 1..n) {
            val t = i / n.toFloat(); val u = 1 - t
            val x = u * u * mx + 2 * u * t * lx + t * t * ex; val y = u * u * my + 2 * u * t * ly + t * t * ey
            val dx = x - px; val dy = y - py
            val step = hypot(dx, dy)
            since += step
            if (since >= gap && step > 0f) { dab(x, y, dx / step * since, dy / step * since, b); since = 0f }
            px = x; py = y
        }
        mx = ex; my = ey
    }

    private fun dab(x: Float, y: Float, dx: Float, dy: Float, b: Brush) {
        val only = if (mask == null) null else {
            val got = mask.reach(map, x, y, b.radius, on) ?: return
            on = got
            mask.held(map.res, got)
        }
        val res = map.res
        val cw = (map.x1 - map.x0) / res; val ch = (map.y1 - map.y0) / res
        val s = scratch ?: FloatArray(f.size).also { scratch = it }
        Weights.dab(map, f, channels, boneSystem, b.channel, b.op, x, y, b.radius, b.strength, b.more, b.target, dx, dy, only, SPACING * 3f, s, b.falloff)
        fun cx(v: Float) = ((v - map.x0) / cw).toInt().coerceIn(0, res - 1)
        fun cy(v: Float) = ((v - map.y0) / ch).toInt().coerceIn(0, res - 1)
        val l = cx(x - b.radius); val t = cy(y - b.radius); val r = cx(x + b.radius); val o = cy(y + b.radius)
        synchronized(this) { val d = dirty; dirty = if (d == null) intArrayOf(l, t, r, o) else intArrayOf(min(d[0], l), min(d[1], t), max(d[2], r), max(d[3], o)) }
    }

    /** The map as painted so far. */
    fun painted(): WeightMap {
        if (mask != null) WeightGaps.fill(map, f, channels.size, mask)
        return Weights.with(map, f, channels)
    }

    companion object {
        /** From dab to dab (share of the radius). */
        const val SPACING = 1f / 6f
    }
}
