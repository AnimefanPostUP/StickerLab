package com.subspace.stickerlab.anim

import android.graphics.Matrix
import android.graphics.PointF
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.Fx
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The newer motions ([com.subspace.stickerlab.data.MoreMotionSpecs]): each adds its change to the
 * matrix [m] like the motions in [Motion] (element space, origin = its center). Everything
 * repeats a whole number of times per loop, so the loop stays seamless.
 */
internal object MoreMotions {
    private fun smooth(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3 - 2 * k) }

    /** Triangle wave −1..1 (−1 at 0, 1 at 0.5). */
    private fun tri(x: Float): Float { val f = frac(x); return if (f < 0.5f) 4f * f - 1f else 3f - 4f * f }

    /** Scales by [sx] / [sy] along the axis turned by [deg], about [p]. */
    private fun scaleAlong(m: Matrix, sx: Float, sy: Float, deg: Float, p: PointF) {
        if (deg == 0f) { m.postScale(sx, sy, p.x, p.y); return }
        m.postRotate(-deg, p.x, p.y); m.postScale(sx, sy, p.x, p.y); m.postRotate(deg, p.x, p.y)
    }

    private fun dir(deg: Float): PointF { val r = Math.toRadians(deg.toDouble()); return PointF(cos(r).toFloat(), sin(r).toFloat()) }

    /**
     * Applies motion [name] at its own time [t] (0..1 over the loop, already shaped by its speed
     * curve). [s] = frame edge, [hw] / [hh] = half the element's size, [pv] = its pivot (default →
     * the anchor or the default point), [hasAnchor] = an anchor was picked.
     */
    fun apply(name: String, fx: Fx, t: Float, s: Float, hw: Float, hh: Float, m: Matrix, hasAnchor: Boolean, pv: (PointF) -> PointF) {
        val a = fx.amount; val e = fx.extra
        val n = abs(fx.speed).coerceAtLeast(1)
        val center = PointF(0f, 0f)
        val bottom = PointF(0f, hh)
        val ph = TAU * n * t
        val f = frac(t * n)
        when (name) {
            "waddle" -> {
                val p = pv(bottom)
                m.postRotate(a * 18f * sin(ph), p.x, p.y)
                m.postTranslate(0f, -e * 0.06f * s * abs(sin(ph)))
            }
            "nod" -> {
                val k = 0.5f - 0.5f * cos(ph)
                val p = pv(bottom)
                m.postScale(1f, 1f - a * 0.1f * k, p.x, p.y)
                m.postRotate(e * 10f * k, p.x, p.y)
                m.postTranslate(0f, a * 0.03f * s * k)
            }
            "headbang" -> {
                // fast down, slower up
                val v = if (f < 0.2f) (f / 0.2f).let { it * it } else (1f - (f - 0.2f) / 0.8f).let { sqrt(it) * it }
                val p = pv(bottom)
                m.postScale(1f + e * 0.08f * v, 1f - e * 0.2f * v, p.x, p.y)
                m.postRotate(a * 28f * v, p.x, p.y)
            }
            "breathe" -> {
                val k = 0.5f - 0.5f * cos(ph)
                val p = pv(bottom)
                m.postScale(1f + a * 0.025f * k, 1f + a * 0.09f * k, p.x, p.y)
                m.postTranslate(0f, -e * 0.025f * s * k)
            }
            "shiver" -> {
                val env = 1f - e * (0.5f - 0.5f * cos(TAU * t))
                val amp = a * 0.018f * s * env
                val p = pv(center)
                m.postRotate(a * 3f * env * jitter(t, n * 3, 4.4f), p.x, p.y)
                m.postTranslate(amp * jitter(t, n * 3, 1.1f), amp * 0.6f * jitter(t, n * 3, 2.7f))
            }
            "buzz" -> {
                val len = 0.15f + 0.6f * e
                if (f < len) {
                    val env = sin(PIF * f / len)
                    val amp = a * 0.03f * s * env
                    // a whole number of shakes per loop
                    m.postTranslate(amp * sin(TAU * 30f * n * t), 0f)
                    val p = pv(center)
                    m.postRotate(a * 4f * env * sin(TAU * 30f * n * t + 1f), p.x, p.y)
                }
            }
            "peek" -> {
                val shown = 0.15f + 0.6f * e
                val travel = (1f - shown) / 2f
                val v = when {
                    f < travel -> smooth(f / travel)
                    f < travel + shown -> 1f
                    else -> 1f - smooth((f - travel - shown) / travel)
                }
                val hide = (1f - v) * a
                when (fx.v("side").toInt()) {
                    1 -> m.postTranslate(-hide * (s * 0.5f + hw * 2f), 0f)
                    2 -> m.postTranslate(hide * (s * 0.5f + hw * 2f), 0f)
                    3 -> m.postTranslate(0f, -hide * (s * 0.5f + hh * 2f))
                    else -> m.postTranslate(0f, hide * (s * 0.5f + hh * 2f))
                }
            }
            "slideInOut" -> {
                val shown = 0.1f + 0.6f * e
                val travel = (1f - shown) / 2f
                val d = a * (s * 0.6f + max(hw, hh) * 1.2f)
                val off = when {
                    f < travel -> -(1f - (f / travel)).let { it * it }
                    f < travel + shown -> 0f
                    else -> ((f - travel - shown) / travel).let { it * it }
                }
                // comes from the side it points to, leaves through the other one
                val v = dir(fx.v("angle") + 180f)
                m.postTranslate(-v.x * d * off, -v.y * d * off)
            }
            "dropIn" -> {
                val h = a * (s * 0.5f + hh * 2f)
                val p = pv(bottom)
                when {
                    f < 0.3f -> m.postTranslate(0f, -h * (1f - (f / 0.3f).let { it * it }))
                    f < 0.55f -> {
                        val x = (f - 0.3f) / 0.25f
                        val sq = e * 0.35f * exp(-x * 6f) * cos(TAU * x * 1.5f)
                        m.postScale(1f + sq * 0.8f, 1f - sq, p.x, p.y)
                        m.postTranslate(0f, -h * 0.12f * sin(PIF * x) * (1f - x))
                    }
                    f < 0.85f -> {}
                    else -> {
                        // leaves upward, so the next drop starts above again
                        val x = (f - 0.85f) / 0.15f
                        // stretched on the way up, back to normal by the top (where the next drop starts)
                        val st = sin(PIF * x)
                        m.postScale(1f - 0.1f * st, 1f + 0.25f * st, p.x, p.y)
                        m.postTranslate(0f, -h * x * x)
                    }
                }
            }
            "rocket" -> {
                val p = pv(bottom)
                val far = s + hh * 2f
                when {
                    f < 0.4f -> {
                        val k = f / 0.4f
                        val amp = a * 0.025f * s * k
                        m.postTranslate(amp * sin(TAU * 40f * n * t), amp * 0.4f * sin(TAU * 33f * n * t))
                    }
                    f < 0.65f -> {
                        val k = (f - 0.4f) / 0.25f
                        m.postScale(1f - e * 0.2f * k, 1f + e * 0.5f * k, p.x, p.y)
                        m.postTranslate(0f, -far * k * k)
                    }
                    else -> {
                        // back in from below, slowing down
                        val k = (f - 0.65f) / 0.35f
                        m.postTranslate(0f, far * (1f - k).let { it * it })
                    }
                }
            }
            "settle" -> {
                val rings = 2f + e * 5f
                val p = pv(bottom)
                m.postRotate(a * 30f * exp(-f * 5f) * sin(TAU * rings * f), p.x, p.y)
            }
            "boing" -> {
                val st = sin(ph)
                val p = pv(bottom)
                m.postScale(1f - a * 0.15f * st, 1f + a * 0.35f * st, p.x, p.y)
                m.postTranslate(0f, -e * 0.12f * s * max(0f, st))
            }
            "zigzag" -> m.postTranslate(a * 0.35f * s * tri(t * n), e * 0.2f * s * tri(t * n * 2f))
            "sway" -> {
                val p = pv(bottom)
                m.postRotate(-e * 12f * sin(ph - 0.6f), p.x, p.y)
                m.postTranslate(a * 0.12f * s * sin(ph), 0f)
            }
            "danceBeat" -> {
                val beats = 4 * n
                val b = floor(t * beats).toInt().mod(beats)
                val bf = frac(t * beats)
                val p = pv(bottom)
                if (b % 2 == 0) {
                    val k = sin(PIF * bf)
                    m.postScale(1f + a * 0.06f * (1f - k), 1f - a * 0.06f * (1f - k), p.x, p.y)
                    m.postTranslate(0f, -a * 0.07f * s * k)
                } else {
                    val side = if (b % 4 == 1) 1f else -1f
                    m.postRotate(side * e * 14f * sin(PIF * bf), p.x, p.y)
                }
            }
            "hopTurn" -> {
                // an even number of hops: it faces the same way at the end of the loop
                val hops = 2 * n
                val k = floor(t * hops).toInt()
                val hf = frac(t * hops)
                val face = cos(PIF * (k + smooth((hf - 0.3f) / 0.4f)))
                val p = pv(center)
                m.postScale(if (abs(face) < 0.03f) 0.03f * (if (face < 0) -1f else 1f) else face, 1f, p.x, p.y)
                m.postTranslate(0f, -a * 0.2f * s * sin(PIF * hf))
            }
            "tumbleToss" -> {
                val turns = 1 + (e * 3f).toInt()
                val p = pv(center)
                m.postRotate(360f * turns * smooth(f), p.x, p.y)
                m.postTranslate(0f, -a * 0.45f * s * 4f * f * (1f - f))
            }
            "throwArc" -> {
                val c0 = MatrixMath.map(m, 0f, 0f)
                val target = if (hasAnchor) pv(center) else PointF(c0.x + 0.35f * s, c0.y)
                // there (0 → 0.5) and back (0.5 → 1)
                val u = if (f < 0.5f) smooth(f * 2f) else 1f - smooth((f - 0.5f) * 2f)
                val arc = -a * 0.4f * s * 4f * u * (1f - u)
                if (e > 0f) m.postRotate(360f * (e * 2f).let { floor(it + 0.5f) } * u, c0.x, c0.y)
                m.postTranslate((target.x - c0.x) * u, (target.y - c0.y) * u + arc)
            }
            "rubberBand" -> {
                val k = if (f < 0.6f) a * 0.6f * (f / 0.6f).let { it * it } else {
                    val g = (f - 0.6f) / 0.4f
                    a * 0.6f * exp(-g * 6f) * cos(TAU * g * 2.5f)
                }
                val p = pv(center)
                scaleAlong(m, 1f + k, 1f / sqrt(1f + abs(k)), fx.v("angle"), p)
            }
            "windSway" -> {
                val p = pv(bottom)
                val gust = 0.5f + 0.5f * sin(ph)
                val lean = a * 22f * (gust * gust + e * 0.25f * jitter(t, n * 4, 3.3f))
                m.postSkew(-lean / 90f * 0.6f, 0f, p.x, p.y)
                m.postRotate(lean * 0.4f, p.x, p.y)
            }
            "floatWater" -> {
                val p = pv(center)
                m.postRotate(e * 10f * sin(ph - 1.2f), p.x, p.y)
                m.postTranslate(0f, a * 0.05f * s * sin(ph))
            }
            "melt" -> {
                val p = pv(bottom)
                val k = when {
                    f < 0.4f -> smooth(f / 0.4f)
                    f < 0.6f -> 1f
                    f < 0.75f -> {
                        val x = (f - 0.6f) / 0.15f
                        1f - x - e * 0.4f * sin(PIF * x)
                    }
                    else -> {
                        val x = (f - 0.75f) / 0.25f
                        -e * 0.15f * exp(-x * 4f) * sin(TAU * x * 1.5f)
                    }
                }
                m.postScale(1f + a * 0.6f * k, (1f - a * 0.75f * k).coerceAtLeast(0.05f), p.x, p.y)
            }
            "jumpScare" -> {
                val p = pv(center)
                val k = when {
                    f < 0.7f -> 0f
                    f < 0.74f -> (f - 0.7f) / 0.04f
                    f < 0.88f -> 1f
                    else -> 1f - smooth((f - 0.88f) / 0.12f)
                }
                if (k > 0f) {
                    val z = 1f + a * 2.5f * k
                    m.postScale(z, z, p.x, p.y)
                    if (e > 0f && f in 0.74f..0.88f) {
                        val amp = e * 0.03f * s
                        m.postTranslate(amp * sin(TAU * 60f * n * t), amp * sin(TAU * 47f * n * t))
                    }
                }
            }
            "slingshot" -> {
                val d = a * 0.4f * s
                val off = when {
                    f < 0.45f -> -0.3f * smooth(f / 0.45f)
                    f < 0.55f -> -0.3f + 1.3f * ((f - 0.45f) / 0.1f)
                    else -> { val g = (f - 0.55f) / 0.45f; exp(-g * 5f) * cos(TAU * g * 1.25f) }
                }
                val v = dir(fx.v("angle"))
                // squashed while pulled back, stretched while flying
                val st = if (f < 0.45f) 1f - 0.2f * a * smooth(f / 0.45f) else 1f + 0.3f * a * max(0f, off)
                scaleAlong(m, st, 1f / sqrt(st), fx.v("angle"), pv(center))
                m.postTranslate(v.x * d * off, v.y * d * off)
            }
            "tailWag" -> {
                val len = 0.2f + 0.6f * e
                if (f < len) {
                    val env = sin(PIF * f / len)
                    val p = pv(bottom)
                    // fast swings, a whole number per loop
                    m.postRotate(a * 30f * env * sin(TAU * 12f * n * t), p.x, p.y)
                }
            }
            "wander" -> {
                val sd = fx.v("seed", 1f)
                val r = a * 0.3f * s
                m.postTranslate(r * jitter(t, n, sd * 1.37f), r * 0.8f * jitter(t, n, sd * 2.91f + 0.5f))
            }
            "spiral" -> {
                val turns = fx.v("turns", 3f).toInt().coerceAtLeast(1)
                val r = a * 0.35f * s * (0.5f + 0.5f * tri(f))
                val th = TAU * turns * f
                m.postTranslate(r * cos(th), r * sin(th))
            }
            "lissajous" -> {
                val r = a * 0.3f * s
                val fxN = fx.v("fx", 3f).toInt().coerceAtLeast(1); val fyN = fx.v("fy", 2f).toInt().coerceAtLeast(1)
                m.postTranslate(r * sin(fxN * ph + TAU * e), r * sin(fyN * ph))
            }
            "screensaver" -> {
                val rx = max(0f, s * 0.5f - hw) * a; val ry = max(0f, s * 0.5f - hh) * a
                m.postTranslate(rx * tri(t * n + 0.25f), ry * tri(t * (n + 1) + 0.6f))
            }
            "cardTilt" -> {
                val p = pv(center)
                val k = sin(ph)
                m.postScale(cos(Math.toRadians((a * 55f * k).toDouble())).toFloat(), 1f, p.x, p.y)
                m.postSkew(0f, a * 0.18f * k, p.x, p.y)
                if (e > 0f) {
                    val v = sin(ph + PIF / 2f)
                    m.postScale(1f, cos(Math.toRadians((e * 40f * v).toDouble())).toFloat(), p.x, p.y)
                    m.postSkew(e * 0.12f * v, 0f, p.x, p.y)
                }
            }
            "groove" -> {
                val p = pv(bottom)
                m.postSkew(a * 0.4f * sin(ph), 0f, p.x, p.y)
                m.postTranslate(e * 0.06f * s * sin(ph + 0.8f), 0f)
            }
            "stomp" -> {
                val p = pv(bottom)
                val h = a * 0.25f * s
                when {
                    f < 0.5f -> m.postTranslate(0f, -h * smooth(f / 0.5f))
                    f < 0.6f -> m.postTranslate(0f, -h * (1f - ((f - 0.5f) / 0.1f).let { it * it }))
                    else -> {
                        val x = (f - 0.6f) / 0.4f
                        val sq = 0.3f * a * exp(-x * 8f)
                        m.postScale(1f + sq, 1f - sq, p.x, p.y)
                        val amp = e * 0.04f * s * exp(-x * 6f)
                        m.postTranslate(amp * sin(TAU * 25f * n * t), amp * 0.6f * sin(TAU * 19f * n * t))
                    }
                }
            }
            "hiccup" -> {
                // the hiccup comes at a different moment in each part of the loop
                val k = floor(t * n).toInt()
                val at = 0.2f + 0.6f * hash01(k, fx.v("seed", 1f).toInt(), 41)
                val x = (f - at) / 0.1f
                if (x in 0f..1f) {
                    val v = sin(PIF * x)
                    val p = pv(bottom)
                    m.postScale(1f - 0.05f * v, 1f + 0.12f * a * v, p.x, p.y)
                    m.postTranslate(0f, -a * 0.1f * s * v)
                }
            }
            "sneak" -> {
                val steps = n
                // forward in steps, then back: 2·steps steps per loop
                val all = steps * 2
                val k = floor(t * all).toInt().mod(all)
                val sf = frac(t * all)
                val fwd = k < steps
                val pos = if (fwd) (k + smooth(sf)) / steps else 1f - (k - steps + smooth(sf)) / steps
                val d = a * 0.5f * s
                val p = pv(bottom)
                val lean = e * 10f * (if (fwd) 1f else -1f) * sin(PIF * sf)
                m.postRotate(lean, p.x, p.y)
                m.postTranslate(d * (pos - 0.5f), -0.02f * s * sin(PIF * sf))
            }
            "yawn" -> {
                val p = pv(bottom)
                val k = when {
                    f < 0.4f -> smooth(f / 0.4f)
                    f < 0.6f -> 1f
                    else -> 1f - smooth((f - 0.6f) / 0.4f)
                }
                m.postScale(1f - a * 0.1f * k, 1f + a * 0.3f * k, p.x, p.y)
                if (f in 0.4f..0.6f && e > 0f) m.postRotate(e * 3f * sin(TAU * 30f * n * t), p.x, p.y)
            }
            "loopLoop" -> {
                val d = s * 0.5f + max(hw, hh) * 1.2f
                val r = a * 0.2f * s
                // straight runs either side, a full circle in the middle; off the frame at the loop's seam
                val runShare = 0.35f
                val x: Float; val y: Float; var turn = 0f
                when {
                    f < runShare -> { x = -d + (d) * (f / runShare); y = 0f }
                    f < 1f - runShare -> {
                        val th = TAU * (f - runShare) / (1f - 2 * runShare)
                        x = r * sin(th); y = -r * (1f - cos(th))
                        turn = -Math.toDegrees(th.toDouble()).toFloat()
                    }
                    else -> { x = d * ((f - (1f - runShare)) / runShare); y = 0f }
                }
                if (turn != 0f) { val c0 = MatrixMath.map(m, 0f, 0f); m.postRotate(turn, c0.x, c0.y) }
                m.postTranslate(x, y)
            }
            "bubbleRise" -> {
                val d = s * 0.5f + hh * 2f
                val p = pv(center)
                if (e > 0f) {
                    val w = e * 0.08f * sin(TAU * 4f * f)
                    m.postScale(1f + w, 1f - w, p.x, p.y)
                }
                m.postTranslate(a * 0.08f * s * sin(TAU * 3f * f), d * (1f - 2f * f))
            }
            "fallFloor" -> {
                // a drop, then bounces that lose height (restitution r) and a rest
                val r = 0.25f + 0.5f * e
                val durs = ArrayList<Float>()
                durs += 1f
                var hk = 1f
                for (i in 1..6) { hk *= r * r; durs += 2f * sqrt(hk) }
                val total = durs.sum()
                val tt = f / 0.85f * total
                val h = a * (s * 0.45f)
                var y = 0f
                var contact = 1f
                var acc = 0f
                for ((i, du) in durs.withIndex()) {
                    if (tt < acc + du) {
                        val x = tt - acc
                        y = if (i == 0) h * (1f - x * x) else {
                            // bounce i reaches r^(2i) of the first height
                            val half = du / 2f
                            val u = (x - half) / half
                            h * r.pow(2 * i) * (1f - u * u)
                        }
                        contact = if (i == 0) 1f - x else min(x, du - x) / du * 2f
                        break
                    }
                    acc += du
                    y = 0f; contact = 1f
                }
                // lifted back up at the end, so the next fall starts at the top again
                if (f >= 0.85f) { y = h * smooth((f - 0.85f) / 0.15f); contact = 1f }
                val p = pv(bottom)
                val sq = 0.25f * (1f - contact.coerceIn(0f, 1f)).let { it * it * it } * (if (tt < total) 1f else 0f)
                if (sq > 0f) m.postScale(1f + sq * 0.8f, 1f - sq, p.x, p.y)
                m.postTranslate(0f, -y)
            }
            "conveyor" -> {
                val d = s * 0.5f + hw * 1.2f
                val dirSign = sign(fx.speed.toFloat().takeIf { it != 0f } ?: 1f)
                val bobs = fx.v("bobs", 4f).toInt()
                m.postTranslate(dirSign * (-d + 2f * d * f), if (bobs > 0) -a * 0.08f * s * abs(sin(PIF * bobs * f)) else 0f)
            }
            else -> MoreMotions2.apply(name, fx, t, s, hw, hh, m, pv)
        }
    }

    /** True when [name] is one of the newer motions. */
    fun handles(name: String) = name in NAMES

    private val NAMES = com.subspace.stickerlab.data.MoreMotionSpecs.NAMES.toSet()

    internal fun anchored(fx: Fx) = fx.anchor.mode != AnchorMode.DEFAULT
}
