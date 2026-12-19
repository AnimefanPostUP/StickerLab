package com.subspace.stickerlab.anim

import android.graphics.Matrix
import android.graphics.PointF
import com.subspace.stickerlab.data.Fx
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * The special motions that react to a target (an anchor, e.g. on another element), like Look at and
 * Constrain: Eyes follow, Lean toward, Stretch to target, Leash, Shy away, Drawn to target, Grow when
 * near, Circle target and Hang from target. Without a target they do nothing.
 *
 * Each one is computed from where the target is at this moment only (no state carried between
 * frames), so it loops whenever the target does; the two with cycles (Circle target, Hang from
 * target) repeat a whole number of times per loop.
 */
internal object TargetMotions {
    val NAMES get() = com.subspace.stickerlab.data.MoreMotionSpecs.TARGET_NAMES

    private fun smooth(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3 - 2 * k) }

    /** Never scale to nothing (the matrix stays invertible). */
    private fun safe(v: Float) = if (abs(v) < 0.02f) (if (v < 0f) -0.02f else 0.02f) else v

    /** Degrees of the direction ([dx], [dy]) (0 = right, 90 = down). */
    private fun deg(dx: Float, dy: Float) = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()

    /** Shortest turn from [from] to [to] in degrees (−180..180). */
    private fun turn(from: Float, to: Float): Float { var d = to - from; d -= 360f * kotlin.math.round(d / 360f); return d }

    /** How near the target is within [range]: 0 at the edge or beyond, 1 on top of it (smooth). */
    private fun nearness(d: Float, range: Float) = if (range <= 0f || d >= range) 0f else smooth(1f - d / range)

    /**
     * Applies target motion [name] at its time [t] (0..1, already shaped by its speed curve) to [m].
     * [target] = the target point in the same space as [m] (null = no target picked: nothing),
     * [s] = frame edge, [hw] / [hh] = half the element's size. True when [name] is one of these.
     */
    fun apply(name: String, fx: Fx, t: Float, s: Float, hw: Float, hh: Float, m: Matrix, target: PointF?): Boolean {
        if (name !in NAMES) return false
        target ?: return true
        val a = fx.amount; val e = fx.extra
        // the element's center as the motions above left it, and the target from there
        val c = MatrixMath.map(m, 0f, 0f)
        val dx = target.x - c.x; val dy = target.y - c.y
        val d = hypot(dx, dy)
        // direction to the target (straight up when it is right on the center)
        val ux = if (d > 0.5f) dx / d else 0f
        val uy = if (d > 0.5f) dy / d else -1f
        when (name) {
            "eyeFollow" -> {
                // moves toward the target but never further than the range: pupils, heads, spotlights
                val range = a * 0.12f * s
                val full = (1.05f - e.coerceIn(0f, 1f)) * 0.5f * s
                val reach = range * (d / full).coerceAtMost(1f)
                when (fx.v("axis").roundToInt()) {
                    1 -> m.postTranslate(reach * ux, 0f)
                    2 -> m.postTranslate(0f, reach * uy)
                    else -> m.postTranslate(reach * ux, reach * uy)
                }
            }
            "leanTo" -> {
                // leans from its base toward the target, like a plant to the sun: a turn, a bend (skew) or both
                val b = MatrixMath.map(m, 0f, hh)
                val bx = target.x - b.x; val by = target.y - b.y
                if (hypot(bx, by) < 0.5f) return true
                val want = turn(-90f, deg(bx, by)).coerceIn(-90f, 90f) * a
                if (e < 1f) m.postRotate(want * (1f - e), b.x, b.y)
                if (e > 0f) {
                    val k = tan(Math.toRadians((want * e).coerceIn(-70f, 70f).toDouble())).toFloat()
                    // skew about the base: the top goes sideways, the base stays (−: the top moves left when k > 0)
                    m.postSkew(-k, 0f, b.x, b.y)
                }
            }
            "stretchTo" -> {
                // its back edge stays, its front reaches toward the target: tongues, beams, rubber arms
                if (d < 0.5f) return true
                val sc = MatrixMath.scale(m)
                val he = (sc * (abs(ux) * hw + abs(uy) * hh)).coerceAtLeast(1f)
                val bx = c.x - ux * he; val by = c.y - uy * he
                val k = (1f + a * ((d + he) / (2f * he) - 1f)).coerceIn(0.3f, 6f)
                val thin = 1f - e * (1f - 1f / sqrt(k))
                Motion.scaleAlong(m, safe(k), safe(thin), deg(ux, uy), PointF(bx, by))
            }
            "leash" -> {
                // rests until the target is further than the leash, then is dragged along at its length
                val len = a * 0.5f * s
                if (d <= len) return true
                val pull = d - len
                if (e > 0f) m.postRotate((ux * pull / s * 180f).coerceIn(-40f, 40f) * e, c.x, c.y)
                m.postTranslate(ux * pull, uy * pull)
            }
            "avoid" -> {
                // pushed away when the target comes near; leans away from it
                val k = nearness(d, (0.1f + 0.5f * e) * s)
                if (k <= 0f) return true
                val push = a * 0.35f * s * k
                val lean = fx.v("lean", 0.3f)
                if (lean > 0f) m.postRotate(-ux * lean * 30f * k, c.x, c.y)
                m.postTranslate(-ux * push, -uy * push)
            }
            "attract" -> {
                // pulled toward the target when it is near (all the way onto it at full strength), stretched toward it
                val k = nearness(d, (0.1f + 0.5f * e) * s)
                if (k <= 0f) return true
                val st = fx.v("stretch", 0.3f) * 0.5f * k * (1f - k)
                if (st > 0f) Motion.scaleAlong(m, 1f + st, 1f / sqrt(1f + st), deg(ux, uy), c)
                m.postTranslate(dx * a * k, dy * a * k)
            }
            "proximity" -> {
                // bigger (or smaller) the nearer the target is
                val k = nearness(d, (0.1f + 0.6f * e) * s)
                if (k <= 0f) return true
                val g = if (fx.v("shrink") > 0.5f) 1f - a * 0.7f * k else 1f + a * 0.8f * k
                m.postScale(safe(g), safe(g), c.x, c.y)
            }
            "orbitTarget" -> {
                // circles the target at a set distance, whole turns per loop
                val r = a * 0.4f * s
                val th = TAU * fx.speed * t
                val px = target.x + r * cos(th)
                val py = target.y + r * sin(th) * (1f - e.coerceIn(0f, 0.95f))
                val face = when (fx.v("face").roundToInt()) {
                    1 -> deg(target.x - px, target.y - py) + 90f // top toward the target
                    2 -> deg(px - target.x, py - target.y) + 90f // top away from it
                    3 -> deg(-sin(th) * fx.speed, cos(th) * (1f - e.coerceIn(0f, 0.95f)) * fx.speed) // along the path
                    else -> null
                }
                if (face != null) m.postRotate(turn(MatrixMath.rotation(m), face), c.x, c.y)
                m.postTranslate(px - c.x, py - c.y)
            }
            "hangFrom" -> {
                // hangs below the target by its top on a string, and swings from it
                val len = e * 0.5f * s
                val top = MatrixMath.map(m, 0f, -hh)
                m.postTranslate(target.x - top.x, target.y + len - top.y)
                val sw = a * 35f * sin(TAU * abs(fx.speed).coerceAtLeast(1) * t)
                m.postRotate(sw, target.x, target.y)
            }
        }
        return true
    }
}
