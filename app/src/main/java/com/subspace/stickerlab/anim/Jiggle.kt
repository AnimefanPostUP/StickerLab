package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.TreeBone
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/** The rig of an element at one moment: its bones as a tree and how each one is turned (local pixels). */
class RigPose(
    val tree: List<TreeBone>,
    /** Element local pixels → layer pixels. */
    val world: Matrix,
    /** Per tree bone: its bend (and its parents') in local pixels. */
    val bones: Array<Matrix>,
    /** Frame size in pixels (joint coordinates are relative to it). */
    val s: Float,
)

/**
 * Floppiness: every bone is a damped spring (angle) driven by how its root joint is accelerated
 * by the element's motion (and how the bone is turned). The loop is periodic, so the steady
 * state is solved exactly per harmonic (no warm-up, no seam): the GIF loops seamlessly.
 */
object Jiggle {
    /** Samples per loop. */
    const val N = 48
    /** How much a push along a bone bends it (compared to a push across it). */
    private const val ALONG = 0.45

    /** Natural frequency (radians per loop) and damping ratio of a bone. */
    fun spring(stiffness: Float, spring: Float): Pair<Double, Double> {
        val st = stiffness.coerceIn(0f, 1f).toDouble()
        val sp = spring.coerceIn(0f, 1f).toDouble()
        val cycles = 0.6 + 7.0 * st.pow(1.4)
        return 2 * PI * cycles to (0.8 - 0.75 * sp)
    }

    /**
     * Bend angles (degrees) of every tree bone at the [N] sample times. [worlds] = the element's
     * local → frame matrix at each sample; [s] = frame size in pixels. [stiff] / [spring] shift the
     * painted values of all bones; [amount] scales the result.
     */
    fun solve(tree: List<TreeBone>, worlds: List<Matrix>, s: Float, amount: Float, stiff: Float, spring: Float): Array<FloatArray> {
        val n = worlds.size
        val pts = FloatArray(4)
        return Array(tree.size) { i ->
            val tb = tree[i]
            val fx = tb.from.x * s; val fy = tb.from.y * s
            val dx = (tb.to.x - tb.from.x) * s; val dy = (tb.to.y - tb.from.y) * s
            val len = hypot(dx, dy).coerceAtLeast(1f)
            // root position and bone angle in the frame at every sample
            val px = DoubleArray(n); val py = DoubleArray(n); val ang = DoubleArray(n)
            for (k in 0 until n) {
                pts[0] = fx; pts[1] = fy; pts[2] = fx + dx; pts[3] = fy + dy
                worlds[k].mapPoints(pts)
                px[k] = pts[0].toDouble(); py[k] = pts[1].toDouble()
                ang[k] = atan2((pts[3] - pts[1]).toDouble(), (pts[2] - pts[0]).toDouble())
            }
            // unwrap the angle over the loop (a full spin adds 2π per loop: keep the steps short)
            val step = DoubleArray(n) { k ->
                var d = ang[(k + 1) % n] - ang[k]
                while (d > PI) d -= 2 * PI
                while (d < -PI) d += 2 * PI
                d
            }
            val nn = (n * n).toDouble()
            // a push along the bone bends it too (a bone is never perfectly straight): outward,
            // away from the element's center, so ears / hair flop apart on a bounce
            val side = run {
                val c = (dx * fy - dy * fx).toDouble() // bone × (root − center)
                if (kotlin.math.abs(c) < 1e-3) 1.0 else -kotlin.math.sign(c)
            }
            // drive: the root's acceleration across the bone, and the bone's angular acceleration
            val u = DoubleArray(n) { k ->
                val kp = (k + 1) % n; val km = (k - 1 + n) % n
                val ax = (px[kp] - 2 * px[k] + px[km]) * nn
                val ay = (py[kp] - 2 * py[k] + py[km]) * nn
                val cx = cos(ang[k]); val cy = sin(ang[k])
                val across = cx * ay - cy * ax
                val along = cx * ax + cy * ay
                val alpha = (step[k] - step[km]) * nn
                (-across + ALONG * side * along) / len - alpha
            }
            val (w0, zeta) = spring(tb.bone.stiffness + stiff, tb.bone.spring + spring)
            val out = steadyState(u, w0, zeta)
            val maxRad = Math.toRadians(80.0)
            FloatArray(n) { k -> Math.toDegrees((out[k] * amount).coerceIn(-maxRad, maxRad)).toFloat() }
        }
    }

    /** Periodic solution of θ'' + 2ζω θ' + ω² θ = u (time in loops), per harmonic of the loop. */
    fun steadyState(u: DoubleArray, w0: Double, zeta: Double): DoubleArray {
        val n = u.size
        val re = DoubleArray(n); val im = DoubleArray(n)
        for (m in 0 until n) {
            var a = 0.0; var b = 0.0
            for (k in 0 until n) {
                val ph = -2 * PI * m * k / n
                a += u[k] * cos(ph); b += u[k] * sin(ph)
            }
            // signed harmonic: m and n - m are the same frequency with opposite sign
            val om = 2 * PI * (if (m <= n / 2) m else m - n)
            val hr = w0 * w0 - om * om; val hi = 2 * zeta * w0 * om
            val d = hr * hr + hi * hi
            // (a + ib) / (hr + i hi)
            re[m] = (a * hr + b * hi) / d
            im[m] = (b * hr - a * hi) / d
        }
        return DoubleArray(n) { k ->
            var v = 0.0
            for (m in 0 until n) {
                val ph = 2 * PI * m * k / n
                v += re[m] * cos(ph) - im[m] * sin(ph)
            }
            v / n
        }
    }

    /** The angles at loop time [t] (between samples linearly). */
    fun at(sol: Array<FloatArray>, t: Float): FloatArray {
        val n = sol.firstOrNull()?.size ?: return FloatArray(0)
        val p = frac(t) * n
        val k = p.toInt() % n
        val f = p - p.toInt()
        return FloatArray(sol.size) { i -> sol[i][k] + (sol[i][(k + 1) % n] - sol[i][k]) * f }
    }

    /** Bone matrices (local pixels): each bone turns about its root joint, on top of its parent's turn. */
    fun pose(tree: List<TreeBone>, angles: FloatArray, s: Float): Array<Matrix> {
        val out = Array(tree.size) { Matrix() }
        for (i in tree.indices) {
            val tb = tree[i]
            out[i].setRotate(angles.getOrElse(i) { 0f }, tb.from.x * s, tb.from.y * s)
            if (tb.parent >= 0) out[i].postConcat(out[tb.parent])
        }
        return out
    }

    /**
     * Skin weights of a point (local pixels): per bone (and the unbent body at index [tree].size).
     * Points behind a bone's root belong to its parent (or the body); [smooth] widens the blend.
     */
    fun weights(tree: List<TreeBone>, x: Float, y: Float, s: Float, smooth: Float, out: FloatArray) {
        out.fill(0f)
        val pw = 3f - 2f * smooth.coerceIn(0f, 1f)
        for (i in tree.indices) {
            val tb = tree[i]
            val ax = tb.from.x * s; val ay = tb.from.y * s
            val vx = tb.to.x * s - ax; val vy = tb.to.y * s - ay
            val l2 = (vx * vx + vy * vy).coerceAtLeast(1f)
            val u = ((x - ax) * vx + (y - ay) * vy) / l2
            val cu = u.coerceIn(0f, 1f)
            val d2 = (x - ax - vx * cu).let { it * it } + (y - ay - vy * cu).let { it * it }
            val raw = 1f / (d2 + 0.02f * l2).pow(pw / 2f)
            // behind the root: the parent's (or the body's)
            val g = smoothstep(-0.25f, 0.15f, u)
            out[i] += raw * g
            out[if (tb.parent >= 0) tb.parent else tree.size] += raw * (1f - g)
        }
        val sum = out.sum()
        if (sum <= 0f) { out[tree.size] = 1f; return }
        for (i in out.indices) out[i] /= sum
    }

    private fun smoothstep(a: Float, b: Float, x: Float): Float {
        val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }
}
