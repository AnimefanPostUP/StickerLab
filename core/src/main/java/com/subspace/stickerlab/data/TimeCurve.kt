package com.subspace.stickerlab.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlin.math.floor
import kotlin.math.sqrt

/** A joint of a [TimeCurve]: [x] = time, [y] = progress (both 0..1). */
@Serializable
data class CurvePoint(
    val x: Float,
    val y: Float,
    /** [CurveShapes.POINTS] */
    val type: Int = CurveShapes.AUTO,
    /** Falloff of the part from this joint to the next ([CurveShapes.FALLOFFS]); -1 = the curve's own. */
    val fall: Int = -1,
)

/**
 * The speed curve of a motion: how its progress runs over time, with the duration unchanged.
 * The curve always starts at 0 / 0 and ends at 1 / 1 (so the loop stays seamless); [points] are
 * the joints in between, joined in the order of their time (x), whatever order they were added in.
 * Steeper = faster. [perCycle]: the curve shapes every cycle of the motion (each bounce, each
 * turn); off = once over the whole loop.
 */
@Serializable
data class TimeCurve(
    val points: List<CurvePoint> = emptyList(),
    val perCycle: Boolean = true,
    /** [CurveShapes.FALLOFFS] */
    val falloff: Int = CurveShapes.SMOOTH,
    /** The speed at the end runs on into the speed at the start (no jolt where the loop turns over). */
    val loop: Boolean = false,
    /** Falloff of the part from the start to the first joint (as [CurvePoint.fall]). */
    val startFall: Int = -1,
) {
    val isLinear get() = points.isEmpty() && fallAt(startFall).let { it == CurveShapes.LINEAR || it == CurveShapes.SMOOTH }

    private fun fallAt(own: Int) = if (own >= 0) own else falloff

    /** Joints sorted by time with the fixed ends, and the slopes of a monotone cubic through them. */
    @Transient private val xs: FloatArray = nodes().first
    @Transient private val ys: FloatArray = nodes().second
    @Transient private val types: IntArray = nodes().let { (x, _) -> IntArray(x.size) { i -> points.firstOrNull { kotlin.math.abs(it.x.coerceIn(0.001f, 0.999f) - x[i]) < 1e-4f }?.type ?: CurveShapes.AUTO } }
    /** The falloff of each part, from its first joint. */
    @Transient private val falls: IntArray = nodes().let { (x, _) -> IntArray(x.size) { i -> fallAt(if (i == 0) startFall else points.firstOrNull { kotlin.math.abs(it.x.coerceIn(0.001f, 0.999f) - x[i]) < 1e-4f }?.fall ?: -1) } }
    @Transient private val ms: FloatArray = slopes(xs, ys)

    private fun nodes(): Pair<FloatArray, FloatArray> {
        val inner = points.map { CurvePoint(it.x.coerceIn(0.001f, 0.999f), it.y.coerceIn(0f, 1f), it.type, it.fall) }.sortedBy { it.x }
        val all = ArrayList<CurvePoint>(inner.size + 2)
        all += CurvePoint(0f, 0f)
        for (p in inner) if (p.x - all.last().x > 1e-4f) all += p
        if (1f - all.last().x < 1e-4f) all.removeAt(all.lastIndex)
        all += CurvePoint(1f, 1f)
        return FloatArray(all.size) { all[it].x } to FloatArray(all.size) { all[it].y }
    }

    /** Progress at time [x] (0..1). */
    fun eval(x: Float): Float {
        if (isLinear) return x
        val u = x.coerceIn(0f, 1f)
        var i = 0
        while (i < xs.size - 2 && u > xs[i + 1]) i++
        val h = xs[i + 1] - xs[i]
        val s = (u - xs[i]) / h
        if (u >= 1f) return ys.last()
        val fall = falls[i]
        if (types[i] == CurveShapes.STEP || fall == CurveShapes.CONSTANT) return ys[i]
        if (fall != CurveShapes.SMOOTH) return ys[i] + (ys[i + 1] - ys[i]) * CurveShapes.ease(fall, s.coerceIn(0f, 1f))
        // the slopes out of this joint and into the next: a corner's are the straight line, a flat one's level
        val straight = (ys[i + 1] - ys[i]) / h
        val seam = if (loop) (ys[1] / xs[1] + (1f - ys[xs.size - 2]) / (1f - xs[xs.size - 2])) / 2f else null
        fun slope(k: Int): Float = when {
            types[k] == CurveShapes.CORNER -> straight
            types[k] == CurveShapes.FLAT -> 0f
            seam != null && (k == 0 || k == xs.size - 1) -> seam
            else -> ms[k]
        }
        val m0 = slope(i); val m1 = slope(i + 1)
        val s2 = s * s; val s3 = s2 * s
        val v = (2 * s3 - 3 * s2 + 1) * ys[i] + (s3 - 2 * s2 + s) * h * m0 +
            (-2 * s3 + 3 * s2) * ys[i + 1] + (s3 - s2) * h * m1
        return v.coerceIn(0f, 1f)
    }

    /**
     * Loop time [t] with this curve applied: per cycle of a motion that repeats [cycles] times
     * per loop, or once over the loop. Whole cycles stay where they were.
     */
    fun warp(t: Float, cycles: Int): Float {
        if (isLinear) return t
        val n = if (perCycle) cycles.coerceAtLeast(1) else 1
        val p = t * n
        val k = floor(p)
        return (k + eval(p - k)) / n
    }

    /** The preset this curve is (null = own curve). */
    val presetName: String? get() = PRESETS.firstOrNull { it.second.points == points && falloff == CurveShapes.SMOOTH && startFall < 0 }?.first

    companion object {
        val LINEAR = TimeCurve()

        /** Ready-made curves (only the joints; [perCycle] is kept when one is picked). */
        val PRESETS: List<Pair<String, TimeCurve>> = listOf(
            "Linear" to LINEAR,
            "Fast start, slow end" to TimeCurve(listOf(CurvePoint(0.25f, 0.55f), CurvePoint(0.6f, 0.9f))),
            "Slow start, fast end" to TimeCurve(listOf(CurvePoint(0.4f, 0.1f), CurvePoint(0.75f, 0.45f))),
            "Slow start and end" to TimeCurve(listOf(CurvePoint(0.3f, 0.08f), CurvePoint(0.7f, 0.92f))),
            "Slow middle" to TimeCurve(listOf(CurvePoint(0.25f, 0.42f), CurvePoint(0.75f, 0.58f))),
            "Snap" to TimeCurve(listOf(CurvePoint(0.42f, 0.04f), CurvePoint(0.58f, 0.96f))),
        )

        /** Fritsch–Carlson slopes: a smooth curve that never overshoots between two joints. */
        private fun slopes(x: FloatArray, y: FloatArray): FloatArray {
            val n = x.size
            val d = FloatArray(n - 1) { (y[it + 1] - y[it]) / (x[it + 1] - x[it]) }
            val m = FloatArray(n)
            m[0] = d[0]; m[n - 1] = d[n - 2]
            for (k in 1 until n - 1) m[k] = if (d[k - 1] * d[k] <= 0f) 0f else (d[k - 1] + d[k]) / 2
            for (k in 0 until n - 1) {
                if (d[k] == 0f) { m[k] = 0f; m[k + 1] = 0f; continue }
                val a = m[k] / d[k]; val b = m[k + 1] / d[k]
                val r = a * a + b * b
                if (r > 9f) {
                    val tau = 3f / sqrt(r)
                    m[k] = tau * a * d[k]; m[k + 1] = tau * b * d[k]
                }
            }
            return m
        }
    }
}
