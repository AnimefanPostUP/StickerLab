package com.subspace.stickerlab.anim

import android.graphics.Matrix
import android.graphics.PointF
import com.subspace.stickerlab.data.Fx
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin

/**
 * The fourth set of motions ([com.subspace.stickerlab.data.MoreMotionSpecs], third list), added to
 * the matrix like [MoreMotions2]. Each one repeats a whole number of times per loop and ends where
 * it started, so the loop stays seamless.
 */
internal object MoreMotions3 {
    private fun smooth(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3 - 2 * k) }

    /** A half sine from [lo] to [hi] (0 outside). */
    private fun bump(x: Float, lo: Float, hi: Float): Float = if (x <= lo || x >= hi) 0f else sin(PIF * (x - lo) / (hi - lo))

    /** Up and down once over 0..1 (0 at both ends, 1 in the middle). */
    private fun arc(u: Float): Float { val k = u.coerceIn(0f, 1f); return 4f * k * (1f - k) }

    /** Overshoots a little before settling at 1. */
    private fun back(v: Float): Float { val k = v.coerceIn(0f, 1f) - 1f; return 1f + k * k * (2.7f * k + 1.7f) }

    /**
     * 0 → 1 over [up0]..[up1], held, then 1 → 0 over [dn0]..[dn1] (smoothly), for a pose that is
     * taken and given back within one cycle.
     */
    private fun hold(f: Float, up0: Float, up1: Float, dn0: Float, dn1: Float): Float = when {
        f < up0 -> 0f
        f < up1 -> smooth((f - up0) / (up1 - up0))
        f < dn0 -> 1f
        f < dn1 -> 1f - smooth((f - dn0) / (dn1 - dn0))
        else -> 0f
    }

    private fun hash(a: Int, b: Int): Float {
        var h = a * 374761393 + b * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFFFF) / 16777215f
    }

    /** Scales by [sx] / [sy] about [p], never to nothing (the matrix stays invertible). */
    private fun scale(m: Matrix, sx: Float, sy: Float, p: PointF) {
        fun safe(v: Float) = if (abs(v) < 0.02f) (if (v < 0f) -0.02f else 0.02f) else v
        m.postScale(safe(sx), safe(sy), p.x, p.y)
    }

    /** Applies motion [name] (see [MoreMotions.apply]); false = not one of these. */
    fun apply(name: String, fx: Fx, t: Float, s: Float, hw: Float, hh: Float, m: Matrix, pv: (PointF) -> PointF): Boolean {
        val a = fx.amount; val e = fx.extra
        val n = abs(fx.speed).coerceAtLeast(1)
        val dirSign = if (fx.speed < 0) -1f else 1f
        val center = PointF(0f, 0f)
        val bottom = PointF(0f, hh)
        val top = PointF(0f, -hh)
        val ph = TAU * n * t
        val f = frac(t * n)
        val cycle = floor(t * n).toInt()
        val seed = fx.v("seed", 1f).toInt()
        when (name) {
            "seesaw" -> {
                val p = pv(bottom)
                m.postRotate(a * 20f * sin(ph), p.x, p.y)
                m.postTranslate(0f, -e * 0.05f * s * abs(sin(ph)))
            }
            "gallop" -> {
                val h = if (f < 0.4f) arc(f / 0.4f) else if (f in 0.45f..0.75f) 0.5f * arc((f - 0.45f) / 0.3f) else 0f
                val sq = bump(f, 0.38f, 0.48f) + bump(f, 0.73f, 0.85f)
                val p = pv(bottom)
                scale(m, 1f + e * 0.12f * sq, 1f - e * 0.12f * sq, p)
                m.postRotate(a * 12f * sin(ph), p.x, p.y)
                m.postTranslate(0f, -a * 0.12f * s * h)
            }
            "moonwalk" -> {
                val p = pv(bottom)
                m.postRotate(-e * 10f * sin(ph), p.x, p.y)
                m.postTranslate(-a * 0.3f * s * cos(ph) + a * 0.3f * s, -a * 0.02f * s * abs(sin(4f * ph)))
            }
            "robot" -> {
                val angs = floatArrayOf(0f, a * 18f, 0f, -a * 18f)
                val g = f * 4f; val k = floor(g).toInt().coerceIn(0, 3); val q = g - k
                val rot = angs[(k + 3) % 4] + (angs[k] - angs[(k + 3) % 4]) * smooth(q / 0.15f)
                val p = pv(bottom)
                m.postRotate(rot, p.x, p.y)
                m.postTranslate(0f, -e * 0.025f * s * bump(q, 0f, 0.15f))
            }
            "tiptoe" -> {
                val up = hold(f, 0f, 0.15f, 0.85f, 1f)
                val lift = abs(sin(TAU * 4f * f)) * up
                val p = pv(bottom)
                scale(m, 1f - a * 0.04f * up, 1f + a * 0.12f * up, p)
                m.postRotate(e * 8f * up, p.x, p.y)
                m.postTranslate(0f, -a * 0.04f * s * lift)
            }
            "march" -> {
                val step = sin(TAU * f)
                val lift = abs(step).let { it * it }
                val p = pv(bottom)
                m.postRotate(a * 6f * step, p.x, p.y)
                m.postTranslate(e * 0.04f * s * step, -a * 0.06f * s * lift)
            }
            "zoomies" -> {
                val v = cos(ph)
                val p = pv(bottom)
                scale(m, 1f + a * 0.2f * abs(v), 1f - a * 0.08f * abs(v), p)
                m.postRotate(e * 15f * v, p.x, p.y)
                m.postTranslate(a * 0.4f * s * sin(ph), -a * 0.03f * s * abs(sin(4f * ph)))
            }
            "peekaboo" -> {
                val d = hold(f, 0f, 0.25f, 0.6f, 0.68f)
                val pop = bump(f, 0.66f, 0.85f)
                val p = pv(bottom)
                scale(m, 1f + e * 0.12f * pop, 1f - a * 0.95f * d + e * 0.15f * pop, p)
            }
            "bellySlide" -> {
                val tip = hold(f, 0f, 0.15f, 0.6f, 0.75f)
                val x = when {
                    f < 0.15f -> 0f
                    f < 0.6f -> smooth((f - 0.15f) / 0.45f)
                    f < 0.75f -> 1f
                    else -> 1f - smooth((f - 0.75f) / 0.25f)
                }
                val p = pv(bottom)
                m.postRotate(80f * tip, p.x, p.y)
                m.postTranslate(a * 0.5f * s * x, -0.02f * s * abs(sin(TAU * 4f * f)) * (if (f > 0.75f) 1f else 0f))
            }
            "wiggle" -> {
                val p = pv(bottom)
                m.postRotate(a * 10f * sin(3f * ph), p.x, p.y)
                m.postTranslate(0f, -e * 0.05f * s * abs(sin(3f * ph)))
            }
            "fume" -> {
                val burst = bump(f, 0.05f, 0.6f)
                val puff = bump(f, 0.5f, 0.9f)
                val p = pv(bottom)
                scale(m, 1f + e * 0.1f * puff, 1f + e * 0.12f * puff, p)
                m.postTranslate(a * 0.02f * s * sin(TAU * 30f * f) * burst, -a * 0.01f * s * abs(sin(TAU * 15f * f)) * burst)
            }
            "bow" -> {
                val k = hold(f, 0f, 0.3f, 0.55f, 0.85f)
                val p = pv(bottom)
                scale(m, 1f, 1f - 0.05f * k, p)
                m.postRotate(a * 45f * k - e * 8f * bump(f, 0.85f, 1f), p.x, p.y)
            }
            "curtsy" -> {
                val k = sin(PIF * f).let { it * it }
                val p = pv(bottom)
                scale(m, 1f + e * 0.08f * k, 1f - a * 0.18f * k, p)
                m.postRotate(a * 5f * k, p.x, p.y)
            }
            "swingSeat" -> {
                val th = a * 35f * sin(ph); val rad = Math.toRadians(th.toDouble())
                val len = (0.5f + e * 1.5f) * s
                val p = pv(center)
                m.postRotate(th * 0.4f, p.x, p.y)
                m.postTranslate(len * sin(rad).toFloat(), len * (1f - cos(rad).toFloat()))
            }
            "tumbleDry" -> {
                val an = TAU * f * dirSign; val r = a * 0.25f * s
                val p = pv(center)
                m.postRotate(Math.toDegrees(an.toDouble()).toFloat(), p.x, p.y)
                m.postTranslate(r * sin(an), r * (1f - cos(an)) * -1f)
            }
            "bubblegum" -> {
                val k = if (f < 0.6f) smooth(f / 0.6f)
                else exp(-8f * (f - 0.6f)) * cos(TAU * 3f * (f - 0.6f) / 0.4f) * (1f - smooth((f - 0.85f) / 0.15f))
                val p = pv(bottom)
                scale(m, 1f - a * 0.15f * k, 1f + a * 0.5f * k, p)
                m.postRotate(e * 10f * k, p.x, p.y)
            }
            "accordion" -> {
                val q = sin(ph)
                val p = pv(center)
                scale(m, 1f + a * 0.3f * q, 1f - a * 0.1f * q, p)
                m.postRotate(e * 8f * cos(ph), p.x, p.y)
            }
            "inchworm" -> {
                // 4 inches one way, then 4 back: the front stretches out, then the back catches up
                val g = f * 8f; val step = floor(g).toInt().coerceIn(0, 7); val q = g - step
                val ext = a * 0.3f * 2f * hw
                val goingRight = step < 4
                val base = if (goingRight) step * ext else (8 - step) * ext
                val k1 = smooth(q / 0.5f); val k2 = smooth((q - 0.5f) / 0.5f)
                val left: Float; val right: Float
                if (goingRight) {
                    if (q < 0.5f) { left = base - hw; right = base + hw + ext * k1 } else { left = base - hw + ext * k2; right = base + hw + ext }
                } else {
                    if (q < 0.5f) { right = base + hw; left = base - hw - ext * k1 } else { right = base + hw - ext * k2; left = base - hw - ext }
                }
                val arch = bump(q, 0.3f, 0.8f)
                val p = pv(center)
                scale(m, (right - left) / (2f * hw).coerceAtLeast(1f), 1f + e * 0.08f * arch, p)
                m.postTranslate((right + left) / 2f, -e * 0.03f * s * arch)
            }
            "flop" -> {
                val k = hold(f, 0f, 0.35f, 0.5f, 0.85f)
                val ang = (30f + 60f * a) * k
                val land = bump(f, 0.33f, 0.45f) + bump(f, 0.83f, 0.95f)
                val p = pv(PointF(hw, hh))
                m.postRotate(ang, p.x, p.y)
                m.postTranslate(0f, -e * 0.04f * s * land)
            }
            "gulp" -> {
                val k1 = bump(f, 0f, 0.2f); val k2 = bump(f, 0.2f, 0.45f)
                val p = pv(bottom)
                scale(m, 1f + a * 0.1f * k1 - a * 0.03f * k2, 1f - a * 0.08f * k1 + a * 0.04f * k2, p)
                m.postRotate(e * 4f * sin(TAU * 12f * f) * bump(f, 0.45f, 0.75f), p.x, p.y)
            }
            "headspin" -> {
                val p = pv(center)
                scale(m, 1f + a * (cos(ph) - 1f), 1f, p)
                m.postRotate(180f * e, p.x, p.y)
                m.postTranslate(0f, -a * 0.03f * s * abs(sin(2f * ph)))
            }
            "stadiumWave" -> {
                val k = bump(f, 0.1f, 0.55f)
                val p = pv(bottom)
                scale(m, 1f - a * 0.05f * k, 1f + a * 0.3f * k, p)
                m.postRotate(e * 10f * sin(TAU * (f - 0.1f) / 0.45f) * (if (f in 0.1f..0.55f) 1f else 0f), p.x, p.y)
                m.postTranslate(0f, -a * 0.12f * s * k)
            }
            "balloonTether" -> {
                val p = pv(bottom)
                m.postRotate(-e * 12f * cos(ph + 1f), p.x, p.y)
                m.postTranslate(a * 0.08f * s * sin(ph + 1f), -a * 0.15f * s * (0.5f - 0.5f * cos(ph)))
            }
            "swat" -> {
                val sy = if (f < 0.4f) 1f - a * 0.85f * smooth(f / 0.06f)
                else {
                    val q = (f - 0.4f) / 0.6f
                    1f - a * 0.85f * (1f - smooth(q / 0.1f)) + e * 0.25f * exp(-6f * q) * sin(TAU * 3f * q) * (1f - smooth((q - 0.8f) / 0.2f))
                }
                val p = pv(bottom)
                scale(m, 1f + (1f - sy) * 0.6f, sy, p)
            }
            "slip" -> {
                val fall = hold(f, 0.1f, 0.25f, 0.6f, 0.85f)
                val flail = bump(f, 0f, 0.15f)
                val p = pv(bottom)
                m.postRotate(-a * 85f * fall + 10f * sin(TAU * 10f * f) * flail, p.x, p.y)
                m.postTranslate(a * 0.1f * s * fall, -0.12f * s * bump(f, 0.08f, 0.3f))
            }
            "faint" -> {
                val woozy = if (f < 0.3f) e * 5f * sin(TAU * 4f * f) * bump(f, 0f, 0.3f) else 0f
                val fall = if (f < 0.3f) 0f else if (f < 0.45f) ((f - 0.3f) / 0.15f).let { it * it } else if (f < 0.75f) 1f else 1f - smooth((f - 0.75f) / 0.2f)
                val p = pv(bottom)
                m.postRotate(woozy + a * 90f * fall - 4f * bump(f, 0.45f, 0.55f), p.x, p.y)
            }
            "bellRing" -> {
                val k = exp(-5f * f) * sin(TAU * 4f * f) * (1f - smooth((f - 0.8f) / 0.2f))
                val p = pv(top)
                m.postRotate(a * 30f * k, p.x, p.y)
                if (e > 0f) m.postTranslate(e * 0.004f * s * sin(TAU * 40f * f) * abs(k), 0f)
            }
            "tada" -> {
                val crouch = bump(f, 0f, 0.15f)
                val jump = if (f in 0.15f..0.45f) arc((f - 0.15f) / 0.3f) else 0f
                val pose = hold(f, 0.3f, 0.45f, 0.75f, 0.95f)
                val p = pv(bottom)
                scale(m, 1f + 0.1f * crouch + a * 0.08f * pose, 1f - 0.12f * crouch + a * 0.08f * pose, p)
                m.postRotate(-e * 10f * pose, p.x, p.y)
                m.postTranslate(0f, -a * 0.25f * s * jump)
            }
            "rowing" -> {
                val p = pv(bottom)
                m.postRotate(a * 8f * sin(ph), p.x, p.y)
                m.postTranslate(e * 0.05f * s * (sin(ph - 1f) + 0.3f * sin(2f * ph)), 0f)
            }
            "bumpy" -> {
                val steps = 6 * n; val g = frac(t) * steps; val k = floor(g).toInt().coerceIn(0, steps - 1); val q = g - k
                val hgt = (0.3f + 0.7f * hash(k + seed * 101, 1)) * arc(q)
                val p = pv(bottom)
                m.postRotate((hash(k + seed * 101, 2) - 0.5f) * 2f * e * 10f * arc(q), p.x, p.y)
                m.postTranslate(0f, -a * 0.1f * s * hgt)
            }
            "helicopter" -> {
                val lift = sin(PIF * f).let { it * it }
                val p = pv(center)
                scale(m, 1f + smooth(lift * 2f) * (cos(TAU * 6f * f) - 1f) * 0.9f, 1f, p)
                m.postRotate(e * 10f * sin(TAU * f) * lift, p.x, p.y)
                m.postTranslate(0f, -a * 0.4f * s * lift)
            }
            "parachute" -> {
                val y = if (f < 0.85f) 1f - f / 0.85f else smooth((f - 0.85f) / 0.15f)
                val sw = if (f < 0.85f) 1f else 1f - smooth((f - 0.85f) / 0.15f)
                val land = bump(f, 0.82f, 0.9f)
                val p = pv(top)
                m.postRotate(-8f * e * sin(TAU * 2f * f) * sw, p.x, p.y)
                val pb = pv(bottom)
                scale(m, 1f + 0.08f * land, 1f - 0.08f * land, pb)
                m.postTranslate(e * 0.1f * s * sin(TAU * 2f * f) * sw, -a * 0.5f * s * y)
            }
            "elevator" -> {
                val lev = when {
                    f < 0.3f -> back(f / 0.3f)
                    f < 0.5f -> 1f
                    f < 0.8f -> 1f - back((f - 0.5f) / 0.3f)
                    else -> 0f
                }
                val ding = bump(f, 0.3f, 0.4f) + bump(f, 0.8f, 0.9f)
                val p = pv(center)
                scale(m, 1f + e * 0.06f * ding, 1f + e * 0.06f * ding, p)
                m.postTranslate(0f, -a * 0.3f * s * lev)
            }
            "lasso" -> {
                val r = a * 0.12f * s
                val p = pv(center)
                m.postRotate(e * 10f * sin(ph), p.x, p.y)
                m.postTranslate(r * cos(ph) - r, r * 0.4f * sin(ph))
            }
            "pinball" -> {
                val segs = 6 * n; val g = frac(t) * segs; val k = floor(g).toInt().coerceIn(0, segs - 1); val q = g - k
                fun px(i: Int) = (hash((i % segs) + seed * 131, 1) - 0.5f) * 2f * a * 0.35f * s
                fun py(i: Int) = (hash((i % segs) + seed * 131, 2) - 0.5f) * 2f * a * 0.25f * s
                val hit = bump(q, 0f, 0.15f)
                val p = pv(center)
                scale(m, 1f + e * 0.15f * hit, 1f - e * 0.15f * hit, p)
                m.postTranslate(px(k) + (px(k + 1) - px(k)) * q, py(k) + (py(k + 1) - py(k)) * q)
            }
            "chaseTail" -> {
                val an = TAU * frac(t * n) * dirSign; val r = a * 0.2f * s
                val p = pv(center)
                m.postRotate(Math.toDegrees(an.toDouble()).toFloat(), p.x, p.y)
                m.postTranslate(r * sin(an), r * (1f - cos(an)) - e * 0.04f * s * abs(sin(4f * PIF * f)))
            }
            "skid" -> {
                val d = a * 0.6f * s
                val x = when {
                    f < 0.2f -> -d + d * back(f / 0.2f)
                    f < 0.7f -> 0f
                    else -> -d * smooth((f - 0.7f) / 0.3f)
                }
                val lean = bump(f, 0.15f, 0.45f)
                val p = pv(bottom)
                m.postRotate(-20f * lean + e * 3f * sin(TAU * 30f * f) * bump(f, 0.18f, 0.4f) + 10f * bump(f, 0.7f, 1f), p.x, p.y)
                m.postTranslate(x, 0f)
            }
            "jumpRope" -> {
                val g = frac(f * 2f)
                val h = if (g < 0.6f) arc(g / 0.6f) else 0f
                val sq = bump(g, 0.58f, 0.8f)
                val p = pv(bottom)
                scale(m, 1f + e * 0.1f * sq, 1f - e * 0.12f * sq, p)
                m.postTranslate(0f, -a * 0.1f * s * h)
            }
            "lunge" -> {
                val k = hold(f, 0f, 0.2f, 0.5f, 0.8f)
                val r = Math.toRadians(fx.v("angle").toDouble())
                val dx = cos(r).toFloat(); val dy = sin(r).toFloat()
                val p = pv(bottom)
                scale(m, 1f + e * 0.12f * k * abs(dx), 1f + e * 0.12f * k * abs(dy), p)
                m.postRotate(a * 12f * k * dx, p.x, p.y)
                m.postTranslate(a * 0.25f * s * k * dx, a * 0.25f * s * k * dy)
            }
            "karate" -> {
                val k = when {
                    f < 0.35f -> -0.7f * smooth(f / 0.35f)
                    f < 0.42f -> -0.7f + 1.7f * smooth((f - 0.35f) / 0.07f)
                    else -> exp(-5f * (f - 0.42f)) * cos(TAU * 1.5f * (f - 0.42f) / 0.58f) * (1f - smooth((f - 0.8f) / 0.2f))
                }
                val p = pv(bottom)
                m.postRotate(a * 25f * k, p.x, p.y)
                if (f in 0.42f..0.52f) m.postTranslate(e * 0.015f * s * sin(TAU * 50f * f), e * 0.01f * s * cos(TAU * 43f * f))
            }
            "beg" -> {
                val k = hold(f, 0f, 0.2f, 0.8f, 1f)
                val p = pv(bottom)
                scale(m, 1f - a * 0.04f * k, 1f + a * 0.15f * k, p)
                m.postRotate(-a * 8f * k, p.x, p.y)
                m.postTranslate(0f, -e * 0.03f * s * abs(sin(TAU * 6f * f)) * k)
            }
            "sniff" -> {
                val sniffs = if (f < 0.5f) abs(sin(TAU * 8f * f)) * bump(f, 0f, 0.5f) else 0f
                val p = pv(bottom)
                m.postRotate(a * 8f * sniffs - e * 12f * bump(f, 0.55f, 0.95f), p.x, p.y)
                m.postTranslate(a * 0.05f * s * sin(TAU * f), 0f)
            }
            "scoot" -> {
                val g = f * 8f; val step = floor(g).toInt().coerceIn(0, 7); val q = g - step
                val d = a * 0.1f * s
                val x = if (step < 4) (step + smooth(q)) * d else (8 - step - smooth(q)) * d
                val sq = bump(q, 0.75f, 1f)
                val p = pv(bottom)
                scale(m, 1f + e * 0.1f * sq, 1f - e * 0.1f * sq, p)
                m.postTranslate(x, -a * 0.04f * s * arc(q))
            }
            "ship" -> {
                val p = pv(center)
                m.postRotate(a * 12f * sin(ph) + a * 4f * sin(3f * ph + 1f), p.x, p.y)
                m.postTranslate(0f, e * 0.06f * s * sin(2f * ph + 1f))
            }
            "crowdSurf" -> {
                val p = pv(center)
                m.postRotate(-75f * e + 5f * sin(6f * ph), p.x, p.y)
                m.postTranslate(a * 0.4f * s * sin(ph), -0.03f * s * abs(sin(6f * ph)))
            }
            "zap" -> {
                val burst = f < 0.3f
                if (burst) {
                    val k = floor(f * 80f).toInt() + (cycle % n) * 97 + seed * 31
                    val p = pv(center)
                    val sc = 1f + e * 0.12f * (hash(k, 3) - 0.5f)
                    scale(m, sc, sc, p)
                    m.postTranslate((hash(k, 1) - 0.5f) * a * 0.06f * s, (hash(k, 2) - 0.5f) * a * 0.06f * s)
                }
            }
            "cartwheel" -> {
                val half = f < 0.5f
                val q = if (half) smooth(f / 0.5f) else 1f - smooth((f - 0.5f) / 0.5f)
                val p = pv(center)
                m.postRotate(360f * q, p.x, p.y)
                m.postTranslate(a * 0.5f * s * q, -e * 0.1f * s * abs(sin(TAU * q)))
            }
            "levitate" -> {
                val lift = hold(f, 0f, 0.3f, 0.7f, 1f)
                val p = pv(center)
                scale(m, 1f - 0.05f * lift, 1f - 0.05f * lift, p)
                m.postRotate(3f * sin(TAU * f) * lift, p.x, p.y)
                m.postTranslate(e * 0.006f * s * sin(TAU * 20f * f) * lift, -a * 0.25f * s * lift)
            }
            "suspicious" -> {
                val k = when {
                    f < 0.2f -> -smooth(f / 0.2f)
                    f < 0.4f -> -1f
                    f < 0.6f -> -1f + 2f * smooth((f - 0.4f) / 0.2f)
                    f < 0.8f -> 1f
                    else -> 1f - smooth((f - 0.8f) / 0.2f)
                }
                val p = pv(bottom)
                scale(m, 1f, 1f - 0.03f * abs(k), p)
                m.postRotate(a * 12f * k, p.x, p.y)
                m.postTranslate(e * 0.06f * s * k, 0f)
            }
            "shuffle" -> {
                val p = pv(bottom)
                m.postRotate(e * 6f * sin(2f * ph), p.x, p.y)
                m.postTranslate(a * 0.08f * s * sin(ph), -0.03f * s * abs(sin(2f * ph)))
            }
            else -> return MoreMotions4.apply(name, fx, t, s, hw, hh, m, pv)
        }
        return true
    }
}
