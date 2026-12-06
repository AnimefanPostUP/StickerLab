package com.subspace.stickerlab.anim

import android.graphics.Matrix
import android.graphics.PointF
import com.subspace.stickerlab.data.Fx
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/**
 * The fifth set of motions ([com.subspace.stickerlab.data.MoreMotionSpecs], fourth list), added to
 * the matrix like [MoreMotions3]. Each one repeats a whole number of times per loop and ends where
 * it started (spins make whole turns, damped ones die out), so the loop stays seamless.
 */
internal object MoreMotions4 {
    private fun smooth(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3 - 2 * k) }

    /** A half sine from [lo] to [hi] (0 outside). */
    private fun bump(x: Float, lo: Float, hi: Float): Float = if (x <= lo || x >= hi) 0f else sin(PIF * (x - lo) / (hi - lo))

    /** Up and down once over 0..1 (0 at both ends, 1 in the middle). */
    private fun arc(u: Float): Float { val k = u.coerceIn(0f, 1f); return 4f * k * (1f - k) }

    /** 0 → 1 over [up0]..[up1], held, then 1 → 0 over [dn0]..[dn1] (smoothly). */
    private fun hold(f: Float, up0: Float, up1: Float, dn0: Float, dn1: Float): Float = when {
        f < up0 -> 0f
        f < up1 -> smooth((f - up0) / (up1 - up0))
        f < dn0 -> 1f
        f < dn1 -> 1f - smooth((f - dn0) / (dn1 - dn0))
        else -> 0f
    }

    /** A jitter of whole-numbered frequencies over the cycle (0 at its start and end). */
    private fun jit(f: Float, k: Int): Float = sin(TAU * k * f) * 0.6f + sin(TAU * (k + 6) * f) * 0.4f

    /** Scales by [sx] / [sy] about [p], never to nothing (the matrix stays invertible). */
    private fun scale(m: Matrix, sx: Float, sy: Float, p: PointF) {
        fun safe(v: Float) = if (abs(v) < 0.02f) (if (v < 0f) -0.02f else 0.02f) else v
        m.postScale(safe(sx), safe(sy), p.x, p.y)
    }

    /** Applies motion [name] (see [MoreMotions.apply]); false = not one of these. */
    fun apply(name: String, fx: Fx, t: Float, s: Float, hw: Float, hh: Float, m: Matrix, pv: (PointF) -> PointF): Boolean {
        val a = fx.amount; val e = fx.extra
        val n = abs(fx.speed).coerceAtLeast(1)
        val dir = if (fx.speed < 0) -1f else 1f
        val center = PointF(0f, 0f)
        val bottom = PointF(0f, hh)
        val top = PointF(0f, -hh)
        val ph = TAU * n * t
        val f = frac(t * n)
        when (name) {
            "shimmy" -> {
                val p = pv(bottom)
                m.postRotate(a * 8f * sin(2f * ph), p.x, p.y)
                m.postTranslate(a * 0.02f * s * sin(4f * ph), e * 0.03f * s * abs(sin(ph)))
            }
            "duck" -> {
                val d = hold(f, 0.1f, 0.22f, 0.6f, 0.85f)
                scale(m, 1f + e * 0.15f * d, 1f - a * 0.4f * d, pv(bottom))
            }
            "limbo" -> {
                val lean = hold(f, 0.05f, 0.25f, 0.65f, 0.85f)
                val x = (2f * smooth((f - 0.25f) / 0.4f) - 1f) * lean
                val p = pv(bottom)
                m.postRotate(-a * 35f * lean, p.x, p.y)
                m.postTranslate(e * 0.3f * s * x, 0f)
            }
            "reachUp" -> {
                val r = hold(f, 0.1f, 0.35f, 0.6f, 0.85f)
                scale(m, 1f - a * 0.08f * r, 1f + a * 0.25f * r, pv(bottom))
                m.postTranslate(0f, -e * 0.08f * s * bump(f, 0.3f, 0.65f))
            }
            "bouncyWalk" -> {
                val step = sin(TAU * 4f * f)
                val p = pv(bottom)
                m.postRotate(a * 5f * step, p.x, p.y)
                m.postTranslate(a * 0.3f * s * sin(TAU * f), -e * 0.05f * s * abs(step))
            }
            "hopscotch" -> {
                val g = f * 4f; val q = g - floor(g)
                val p = pv(bottom)
                val land = bump(q, 0.85f, 1f)
                scale(m, 1f + 0.08f * land, 1f - 0.1f * land, p)
                m.postTranslate(e * 0.08f * s * sin(TAU * f), -a * 0.12f * s * arc(q / 0.85f))
            }
            "tornado" -> {
                val c = pv(center)
                scale(m, 1f - e * 0.3f * arc(f), 1f, c)
                m.postRotate(720f * smooth(f), c.x, c.y)
                m.postTranslate(0f, -a * 0.15f * s * arc(f))
            }
            "skip" -> {
                val p = pv(bottom)
                m.postRotate(e * 10f * sin(TAU * f), p.x, p.y)
                m.postTranslate(0f, -a * 0.1f * s * arc(f))
            }
            "sulk" -> {
                val d = hold(f, 0.1f, 0.3f, 0.7f, 0.9f)
                val p = pv(bottom)
                scale(m, 1f + a * 0.05f * d, 1f - a * 0.15f * d + 0.02f * d * sin(TAU * 3f * f), p)
                m.postRotate(e * 15f * d, p.x, p.y)
            }
            "nervous" -> {
                val glance = hold(f, 0.2f, 0.3f, 0.4f, 0.5f) - hold(f, 0.6f, 0.7f, 0.8f, 0.9f)
                val p = pv(bottom)
                m.postRotate(e * 10f * glance + a * 1.5f * jit(f, 29), p.x, p.y)
                m.postTranslate(a * 0.012f * s * jit(f, 23), 0f)
            }
            "proud" -> {
                val d = hold(f, 0.1f, 0.3f, 0.7f, 0.9f)
                val p = pv(bottom)
                scale(m, 1f + a * 0.12f * d, 1f + a * 0.05f * d, p)
                m.postRotate(-e * 8f * d, p.x, p.y)
            }
            "shy" -> {
                val d = hold(f, 0.1f, 0.3f, 0.7f, 0.9f)
                val p = pv(bottom)
                scale(m, 1f - a * 0.15f * d, 1f - a * 0.1f * d, p)
                m.postRotate(e * 6f * d * sin(TAU * 3f * f), p.x, p.y)
            }
            "fistPump" -> {
                val g = frac(f * 3f)
                val pump = bump(g, 0f, 0.5f)
                val p = pv(bottom)
                m.postRotate(e * 8f * pump, p.x, p.y)
                m.postTranslate(0f, -a * 0.08f * s * pump)
            }
            "facepalm" -> {
                val bow = hold(f, 0.1f, 0.2f, 0.7f, 0.85f)
                val p = pv(bottom)
                m.postRotate(a * 25f * bow + e * 4f * sin(TAU * 8f * f) * bow, p.x, p.y)
            }
            "headTilt" -> {
                val tilt = hold(f, 0.05f, 0.2f, 0.35f, 0.5f) - hold(f, 0.5f, 0.65f, 0.8f, 0.95f)
                val p = pv(bottom)
                scale(m, 1f + e * 0.06f * arc(f), 1f + e * 0.06f * arc(f), p)
                m.postRotate(a * 18f * tilt, p.x, p.y)
            }
            "lookAround" -> {
                val l = hold(f, 0.05f, 0.2f, 0.35f, 0.45f) - hold(f, 0.55f, 0.7f, 0.85f, 0.95f)
                val c = pv(center)
                scale(m, 1f - a * 0.25f * abs(l), 1f, c)
                m.postRotate(e * 6f * l, c.x, c.y)
                m.postTranslate(a * 0.03f * s * l, 0f)
            }
            "tremble" -> {
                val w = 0.3f + 0.7f * arc(f)
                val p = pv(bottom)
                scale(m, 1f - e * 0.08f * arc(f), 1f - e * 0.05f * arc(f), p)
                m.postRotate(a * 2f * jit(f, 31) * w, p.x, p.y)
                m.postTranslate(a * 0.01f * s * jit(f, 27) * w, 0f)
            }
            "rage" -> {
                val sw = hold(f, 0f, 0.6f, 0.7f, 0.95f)
                val p = pv(bottom)
                scale(m, 1f + a * 0.15f * sw, 1f + a * 0.1f * sw, p)
                m.postRotate(e * 3f * jit(f, 33) * sw, p.x, p.y)
                m.postTranslate(e * 0.02f * s * jit(f, 40) * sw, 0f)
            }
            "spinOut" -> {
                val turns = (1 + floor(a * 2f).toInt()).coerceAtLeast(1)
                val g = (f / 0.6f).coerceIn(0f, 1f)
                val spin = 360f * turns * (1f - (1f - g) * (1f - g))
                val w = if (f > 0.6f) { val q = (f - 0.6f) / 0.4f; e * 15f * sin(TAU * 3f * q) * (1f - q) } else 0f
                val c = pv(center)
                m.postRotate(spin + w, c.x, c.y)
            }
            "springStretch" -> {
                val d = 1f - f
                val v = sin(TAU * 4f * f) * d * d
                val p = pv(bottom)
                scale(m, 1f - a * 0.1f * v, 1f + a * 0.3f * v, p)
                m.postTranslate(0f, -e * 0.05f * s * max(v, 0f))
            }
            "squishPop" -> {
                val sq = bump(f, 0f, 0.35f)
                val pop = bump(f, 0.35f, 0.75f)
                scale(m, 1f + a * 0.2f * sq, 1f - a * 0.3f * sq + a * 0.1f * pop, pv(bottom))
                m.postTranslate(0f, -e * 0.15f * s * pop)
            }
            "tightrope" -> {
                val p = pv(bottom)
                m.postRotate(a * 12f * (sin(ph) + 0.4f * sin(3f * ph)), p.x, p.y)
                m.postTranslate(e * 0.06f * s * sin(ph), 0f)
            }
            "surf" -> {
                val p = pv(bottom)
                m.postRotate(-a * 10f * cos(ph), p.x, p.y)
                m.postTranslate(e * 0.08f * s * sin(2f * ph), -a * 0.08f * s * sin(ph))
            }
            "rollerCoaster" -> {
                val c = pv(center)
                m.postRotate(-a * 20f * cos(TAU * 2f * f), c.x, c.y)
                m.postTranslate(e * 0.3f * s * sin(TAU * f), -a * 0.15f * s * sin(TAU * 2f * f))
            }
            "drill" -> {
                val c = pv(center)
                scale(m, 1f, 1f - e * 0.1f * arc(f), c)
                m.postRotate(dir * 360f * f, c.x, c.y)
                m.postTranslate(a * 0.01f * s * jit(f, 17), a * 0.01f * s * jit(f, 19))
            }
            "boxing" -> {
                val p = pv(bottom)
                scale(m, 1f, 1f - e * 0.1f * abs(sin(ph)), p)
                m.postRotate(a * 8f * sin(ph), p.x, p.y)
                m.postTranslate(a * 0.08f * s * sin(ph), 0f)
            }
            "punchBag" -> {
                val d = 1f - f
                val p = pv(top)
                scale(m, 1f - e * 0.15f * bump(f, 0f, 0.12f), 1f, p)
                m.postRotate(a * 25f * sin(TAU * 2f * f) * d * d, p.x, p.y)
            }
            "yoga" -> {
                val bend = hold(f, 0.05f, 0.3f, 0.55f, 0.8f)
                val p = pv(bottom)
                scale(m, 1f, 1f + e * 0.15f * bump(f, 0.8f, 1f), p)
                m.postRotate(a * 40f * bend, p.x, p.y)
            }
            "plane" -> {
                val c = pv(center)
                m.postRotate(e * 20f * cos(TAU * f) - e * 20f, c.x, c.y)
                m.postTranslate(a * 0.3f * s * sin(TAU * f), -a * 0.12f * s * sin(TAU * 2f * f))
            }
            "bee" -> {
                val c = pv(center)
                m.postRotate(e * 5f * jit(f, 37), c.x, c.y)
                m.postTranslate(
                    a * 0.25f * s * sin(TAU * f) + a * 0.08f * s * sin(TAU * 3f * f) + e * 0.01f * s * jit(f, 41),
                    -a * 0.15f * s * sin(TAU * 2f * f),
                )
            }
            "butterfly" -> {
                val c = pv(center)
                scale(m, 1f - a * 0.6f * arc(f), 1f, c)
                m.postTranslate(0f, -e * 0.06f * s * sin(TAU * t))
            }
            "fishFlop" -> {
                val p = pv(bottom)
                m.postRotate(a * 35f * sin(ph), p.x, p.y)
                m.postTranslate(0f, -e * 0.08f * s * abs(sin(ph)))
            }
            "snake" -> {
                val p = pv(bottom)
                m.postSkew(a * 0.3f * sin(ph), 0f, p.x, p.y)
                m.postTranslate(e * 0.1f * s * sin(TAU * t) + a * 0.03f * s * sin(ph), 0f)
            }
            "frogLeap" -> {
                val g = f * 2f; val q = g - floor(g)
                val back = f >= 0.5f
                val x = if (back) 1f - smooth(q) else smooth(q)
                val crouch = bump(q, 0f, 0.15f) + bump(q, 0.85f, 1f)
                val p = pv(bottom)
                scale(m, 1f + 0.08f * crouch, 1f - 0.15f * crouch, p)
                m.postRotate((if (back) 15f else -15f) * arc(q), p.x, p.y)
                m.postTranslate(e * 0.3f * s * x, -a * 0.2f * s * arc(q))
            }
            "kangaroo" -> {
                val g = f * 3f; val q = g - floor(g)
                val p = pv(bottom)
                val land = bump(q, 0.85f, 1f)
                scale(m, 1f + 0.08f * land, 1f - 0.12f * land + 0.06f * bump(q, 0.1f, 0.6f), p)
                m.postRotate(e * 10f * bump(q, 0f, 0.85f), p.x, p.y)
                m.postTranslate(0f, -a * 0.15f * s * arc(q / 0.85f))
            }
            "wreckingBall" -> {
                val imp = sin(ph).let { val k = abs(it); k * k * k * k * k * k * k * k }
                val p = pv(PointF(0f, -hh * 2.5f))
                m.postRotate(a * 30f * sin(ph) + e * 3f * imp * jit(f, 29), p.x, p.y)
            }
            "windUp" -> {
                val c = sin(TAU * 12f * f)
                val p = pv(bottom)
                m.postRotate(e * 6f * c, p.x, p.y)
                m.postTranslate(a * 0.2f * s * sin(TAU * f), -0.02f * s * abs(c))
            }
            "ufo" -> {
                val beam = hold(f, 0.4f, 0.6f, 0.7f, 0.9f)
                val c = pv(center)
                scale(m, 1f - e * 0.3f * beam, 1f - e * 0.3f * beam, c)
                m.postRotate(a * 10f * sin(TAU * 2f * f), c.x, c.y)
                m.postTranslate(0f, -0.05f * s * sin(TAU * f) - e * 0.3f * s * beam)
            }
            "rockingHorse" -> {
                val p = pv(PointF(0f, hh * 1.5f))
                m.postRotate(a * 15f * sin(ph), p.x, p.y)
                m.postTranslate(e * 0.04f * s * sin(ph), 0f)
            }
            "carousel" -> {
                val depth = 0.5f - 0.5f * cos(TAU * f)
                val c = pv(center)
                scale(m, 1f - e * 0.25f * depth, 1f - e * 0.25f * depth, c)
                m.postTranslate(a * 0.3f * s * sin(TAU * f), -0.03f * s * sin(TAU * 3f * f))
            }
            "ferris" -> {
                val p = pv(top)
                m.postRotate(e * 10f * sin(2f * ph), p.x, p.y)
                m.postTranslate(a * 0.25f * s * (cos(ph) - 1f), a * 0.25f * s * sin(dir * ph))
            }
            "seasick" -> {
                val p = pv(bottom)
                scale(m, 1f + e * 0.1f * sin(2f * ph), 1f - e * 0.05f * sin(2f * ph), p)
                m.postRotate(a * 12f * sin(ph), p.x, p.y)
                m.postTranslate(0f, -0.02f * s * sin(2f * ph))
            }
            "micDrop" -> {
                val lift = hold(f, 0.05f, 0.3f, 0.42f, 0.47f)
                val thud = bump(f, 0.46f, 0.58f)
                scale(m, 1f + e * 0.2f * thud, 1f - e * 0.25f * thud, pv(bottom))
                m.postTranslate(0f, -a * 0.15f * s * lift)
            }
            "slamDunk" -> {
                val y = if (f < 0.5f) arc(f / 0.5f) else 0f
                val slam = bump(f, 0.48f, 0.65f)
                val p = pv(bottom)
                scale(m, 1f + e * 0.2f * slam, 1f - e * 0.3f * slam, p)
                m.postRotate(-20f * bump(f, 0.15f, 0.5f), p.x, p.y)
                m.postTranslate(0f, -a * 0.3f * s * y)
            }
            "drift" -> {
                val p = pv(bottom)
                m.postRotate(e * 25f * sin(TAU * 2f * f) * 0.5f + e * 12f * sin(TAU * f), p.x, p.y)
                m.postTranslate(a * 0.3f * s * sin(TAU * f), 0f)
            }
            "sprint" -> {
                val p = pv(bottom)
                m.postRotate(e * 3f * sin(2f * ph) - e * 10f * arc(t), p.x, p.y)
                m.postTranslate(a * 0.01f * s * sin(ph), -a * 0.04f * s * abs(sin(2f * ph)))
            }
            "jumpingJacks" -> {
                val j = abs(sin(ph))
                scale(m, 1f + e * 0.2f * j, 1f - e * 0.05f * j, pv(bottom))
                m.postTranslate(0f, -a * 0.08f * s * j)
            }
            "squats" -> {
                val d = 0.5f - 0.5f * cos(ph)
                scale(m, 1f + e * 0.08f * d, 1f - a * 0.25f * d, pv(bottom))
            }
            "dribble" -> {
                val g = f * 4f; val k = floor(g).toInt().coerceIn(0, 3); val q = g - k
                val amp = 1f - k * 0.22f
                val hit = bump(q, 0f, 0.1f) + bump(q, 0.9f, 1f)
                scale(m, 1f + e * 0.2f * hit, 1f - e * 0.25f * hit, pv(bottom))
                m.postTranslate(0f, -a * 0.25f * s * amp * arc(q))
            }
            "spaceDrift" -> {
                val c = pv(center)
                val b = 1f + e * 0.05f * sin(2f * ph)
                scale(m, b, b, c)
                m.postRotate(dir * 360f * f, c.x, c.y)
                m.postTranslate(a * 0.08f * s * sin(ph), -a * 0.06f * s * sin(2f * ph))
            }
            else -> return false
        }
        return true
    }
}
