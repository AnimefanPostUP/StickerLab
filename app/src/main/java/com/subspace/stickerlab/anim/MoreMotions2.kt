package com.subspace.stickerlab.anim

import android.graphics.Matrix
import android.graphics.PointF
import com.subspace.stickerlab.data.Fx
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sign
import kotlin.math.sin

/**
 * The third set of motions ([com.subspace.stickerlab.data.MoreMotionSpecs], second list), added to
 * the matrix like [MoreMotions]. Each one repeats a whole number of times per loop or comes back
 * to where it started, so the loop stays seamless.
 */
internal object MoreMotions2 {
    private fun smooth(x: Float): Float { val k = x.coerceIn(0f, 1f); return k * k * (3 - 2 * k) }

    /** Triangle wave −1..1 (−1 at 0, 1 at 0.5). */
    private fun tri(x: Float): Float { val f = frac(x); return if (f < 0.5f) 4f * f - 1f else 3f - 4f * f }

    /** A half sine from [lo] to [hi] (0 outside). */
    private fun bump(x: Float, lo: Float, hi: Float): Float = if (x <= lo || x >= hi) 0f else sin(PIF * (x - lo) / (hi - lo))

    /** Up and down once over 0..1 (a jump's height, 0 at both ends, 1 in the middle). */
    private fun arc(u: Float): Float { val k = u.coerceIn(0f, 1f); return 4f * k * (1f - k) }

    private fun hash(a: Int, b: Int): Float {
        var h = a * 374761393 + b * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFFFF) / 16777215f
    }

    private fun dir(deg: Float): PointF { val r = Math.toRadians(deg.toDouble()); return PointF(cos(r).toFloat(), sin(r).toFloat()) }

    /** Scales by [sx] / [sy] about [p], never to nothing (the matrix stays invertible). */
    private fun scale(m: Matrix, sx: Float, sy: Float, p: PointF) {
        fun safe(v: Float) = if (abs(v) < 0.02f) (if (v < 0f) -0.02f else 0.02f) else v
        m.postScale(safe(sx), safe(sy), p.x, p.y)
    }

    /** Applies motion [name] (see [MoreMotions.apply]); false = not one of these. */
    fun apply(name: String, fx: Fx, t: Float, s: Float, hw: Float, hh: Float, m: Matrix, pv: (PointF) -> PointF): Boolean {
        val a = fx.amount; val e = fx.extra
        val n = abs(fx.speed).coerceAtLeast(1)
        val center = PointF(0f, 0f)
        val bottom = PointF(0f, hh)
        val ph = TAU * n * t
        val f = frac(t * n)
        val cycle = floor(t * n).toInt()
        when (name) {
            "pendulum" -> {
                // hangs from a point above it, on a string of length "extra"
                val p = pv(PointF(0f, -hh - (0.1f + e * 0.6f) * s))
                m.postRotate(a * 35f * sin(ph), p.x, p.y)
            }
            "heartbeat" -> {
                val k = bump(f, 0f, 0.14f) + 0.7f * bump(f, 0.2f, 0.34f)
                val p = pv(center)
                scale(m, 1f + a * 0.25f * k, 1f + a * 0.25f * k * (1f - e * 0.4f), p)
            }
            "jackhammer" -> {
                val p = pv(bottom)
                val k = abs(sin(PIF * n * t))
                scale(m, 1f + a * 0.04f * (1f - k), 1f - a * 0.05f * (1f - k), p)
                m.postTranslate(e * 0.012f * s * sin(TAU * 3f * n * t), -a * 0.04f * s * k)
            }
            "coinToss" -> {
                val flips = 1 + (e * 4f).toInt()
                val p = pv(center)
                scale(m, 1f, cos(TAU * flips * f), p)
                m.postTranslate(0f, -a * 0.35f * s * arc(f))
            }
            "earthquake" -> {
                // grows and calms down within each quake
                val env = sin(PIF * f).let { it * it }
                val p = pv(center)
                m.postRotate(e * 5f * env * jitter(t, 7 * n, 3f), p.x, p.y)
                m.postTranslate(a * 0.045f * s * env * jitter(t, 9 * n, 1f), a * 0.03f * s * env * jitter(t, 11 * n, 2f))
            }
            "drunk" -> {
                val p = pv(bottom)
                m.postRotate(a * 12f * jitter(t, n, 1.3f), p.x, p.y)
                m.postTranslate(a * 0.05f * s * jitter(t, n, 4.2f), e * 0.02f * s * jitter(t, 2 * n, 0.7f))
            }
            "rocker" -> {
                // rolls on a curved bottom: turning moves it along
                val deg = a * 18f * sin(ph)
                val p = pv(bottom)
                m.postRotate(deg, p.x, p.y)
                m.postTranslate(-Math.toRadians(deg.toDouble()).toFloat() * hw * (0.4f + e), 0f)
            }
            "pogo" -> {
                val p = pv(bottom)
                val contact = 1f - smooth(minOf(f, 1f - f) / 0.08f)
                val sq = e * 0.25f * contact
                val st = e * 0.1f * (1f - contact)
                scale(m, 1f + sq * 0.8f - st * 0.5f, 1f - sq + st, p)
                m.postTranslate(0f, -a * 0.3f * s * arc(f))
            }
            "puff" -> {
                val k = if (f < 0.15f) smooth(f / 0.15f) else 1f - smooth((f - 0.15f) / 0.85f)
                val w = e * 0.06f * sin(TAU * 6f * f) * k
                scale(m, 1f + a * 0.4f * k + w, 1f + a * 0.4f * k - w, pv(center))
            }
            "springHop" -> {
                val p = pv(bottom)
                val sq = e * 0.3f * (bump(f, 0f, 0.2f) + bump(f, 0.7f, 0.9f))
                val st = e * 0.15f * bump(f, 0.2f, 0.45f)
                scale(m, 1f + sq * 0.7f - st * 0.5f, 1f - sq + st, p)
                m.postTranslate(0f, -a * 0.3f * s * if (f in 0.2f..0.7f) arc((f - 0.2f) / 0.5f) else 0f)
            }
            "twitch" -> {
                val w = bump(f, 0.5f, 0.62f)
                if (w > 0f) {
                    val side = if (hash(cycle, fx.v("seed", 1f).toInt()) < 0.5f) -1f else 1f
                    val p = pv(center)
                    m.postRotate(side * a * 12f * w * sin(TAU * 4f * (f - 0.5f) / 0.12f), p.x, p.y)
                    m.postTranslate(side * e * 0.03f * s * w, 0f)
                }
            }
            "tick" -> {
                val steps = fx.v("steps", 12f).toInt().coerceAtLeast(2)
                val q = t * n * steps
                val k = floor(q)
                val x = (frac(q) / 0.2f).coerceIn(0f, 1f)
                // a snap with a little overshoot (ease-out-back)
                val c1 = a * 2.5f
                val snap = 1f + (c1 + 1f) * (x - 1f) * (x - 1f) * (x - 1f) + c1 * (x - 1f) * (x - 1f)
                val p = pv(center)
                m.postRotate(sign(fx.speed.toFloat().takeIf { it != 0f } ?: 1f) * 360f * (k + snap) / steps, p.x, p.y)
            }
            "metronome" -> {
                val p = pv(bottom)
                m.postRotate(a * 30f * tri(t * n + 0.25f), p.x, p.y)
                if (e > 0f) m.postTranslate(0f, -e * 0.02f * s * abs(tri(t * n + 0.25f)))
            }
            "flutter" -> {
                val p = pv(center)
                scale(m, 1f - a * 0.7f * (0.5f - 0.5f * cos(ph)), 1f, p)
                m.postTranslate(0f, e * 0.05f * s * sin(TAU * t))
            }
            "flagWave" -> {
                // held at its left edge, the free side waves
                val p = pv(PointF(-hw, 0f))
                m.postSkew(0f, a * 0.25f * sin(ph), p.x, p.y)
                scale(m, 1f - e * 0.08f * (0.5f + 0.5f * sin(2f * ph)), 1f, p)
            }
            "hula" -> {
                val p = pv(bottom)
                m.postRotate(-a * 10f * sin(ph), p.x, p.y)
                m.postTranslate(a * 0.08f * s * sin(ph), e * 0.03f * s * sin(2f * ph))
            }
            "skate" -> {
                val p = pv(bottom)
                m.postRotate(e * 14f * cos(ph), p.x, p.y)
                m.postTranslate(a * 0.25f * s * sin(ph), a * 0.02f * s * (1f - cos(2f * ph)) / 2f)
            }
            "pingPong" -> {
                m.postTranslate(a * 0.35f * s * tri(t * n), -e * 0.2f * s * sin(PIF * frac(2f * n * t)))
            }
            "bobble" -> {
                val p = pv(bottom)
                m.postRotate(a * 22f * exp(-4f * f) * sin(TAU * 4f * f), p.x, p.y)
                if (e > 0f) scale(m, 1f, 1f - e * 0.08f * exp(-6f * f) * sin(TAU * 3f * f), p)
            }
            "recoil" -> {
                val k = if (f < 0.06f) smooth(f / 0.06f) else 1f - smooth((f - 0.06f) / 0.6f)
                val p = pv(bottom)
                m.postRotate(-e * 15f * k, p.x, p.y)
                val d = dir(fx.v("angle", 180f))
                m.postTranslate(d.x * a * 0.1f * s * k, d.y * a * 0.1f * s * k)
            }
            "shrug" -> {
                val k = when {
                    f < 0.15f -> smooth(f / 0.15f)
                    f < 0.5f -> 1f
                    else -> 1f - smooth((f - 0.5f) / 0.15f)
                }
                val p = pv(bottom)
                scale(m, 1f + a * 0.05f * k, 1f - a * 0.07f * k, p)
                m.postRotate(e * 6f * k, p.x, p.y)
                m.postTranslate(0f, -a * 0.05f * s * k)
            }
            "doubleTake" -> {
                val p = pv(center)
                m.postTranslate(a * 0.05f * s * bump(f, 0.05f, 0.3f), 0f)
                val w = bump(f, 0.4f, 0.6f)
                if (w > 0f) {
                    scale(m, 1f + a * 0.25f * w, 1f + a * 0.25f * w, p)
                    m.postRotate(e * 12f * w * sin(TAU * 5f * (f - 0.4f) / 0.2f), p.x, p.y)
                }
            }
            "excited" -> {
                val p = pv(bottom)
                m.postRotate(a * 6f * jitter(t, n, 2f), p.x, p.y)
                m.postTranslate(e * 0.02f * s * jitter(t, n, 5f), -a * 0.06f * s * abs(sin(ph)))
            }
            "sleepy" -> {
                val k = if (f < 0.85f) smooth(f / 0.85f) else 1f - smooth((f - 0.85f) / 0.06f)
                val p = pv(bottom)
                var rot = a * 20f * k
                if (f > 0.85f) rot += e * 6f * sin(TAU * (f - 0.85f) * 20f) * bump(f, 0.85f, 1f)
                m.postRotate(rot, p.x, p.y)
                m.postTranslate(0f, a * 0.04f * s * k)
            }
            "laugh" -> {
                val env = sin(PIF * f)
                val p = pv(bottom)
                m.postRotate(-a * 6f * env, p.x, p.y)
                scale(m, 1f + e * 0.04f * env * abs(sin(TAU * 10f * f)), 1f - e * 0.04f * env * abs(sin(TAU * 10f * f)), p)
                m.postTranslate(0f, -a * 0.03f * s * abs(sin(TAU * 10f * f)) * env)
            }
            "woozy" -> {
                val p = pv(center)
                m.postSkew(e * 0.1f * sin(ph), 0f, p.x, p.y)
                m.postRotate(a * 10f * sin(ph + 1f), p.x, p.y)
                m.postTranslate(a * 0.05f * s * (cos(ph) - 1f), a * 0.05f * s * sin(ph))
            }
            "greet" -> {
                val p = pv(bottom)
                m.postRotate(a * 18f * sin(TAU * 3f * f) * sin(PIF * f), p.x, p.y)
                if (e > 0f) m.postTranslate(0f, -e * 0.03f * s * sin(PIF * f))
            }
            "hoverboard" -> {
                val p = pv(center)
                m.postRotate(-e * 8f * cos(TAU * t), p.x, p.y)
                m.postTranslate(e * 0.12f * s * sin(TAU * t), a * 0.05f * s * sin(ph))
            }
            "twister" -> {
                val p = pv(center)
                val k = sin(PIF * f)
                scale(m, 1f - a * 0.4f * k, 1f - a * 0.4f * k, p)
                m.postRotate(360f * f * (if (fx.speed < 0) -1f else 1f), p.x, p.y)
                if (e > 0f) m.postTranslate(0f, -e * 0.1f * s * k)
            }
            "boomerang" -> {
                val p = pv(center)
                m.postRotate(360f * (1 + (e * 4f).toInt()) * f, p.x, p.y)
                m.postTranslate(a * 0.3f * s * sin(ph), -a * 0.15f * s * (1f - cos(ph)))
            }
            "yoyo" -> {
                val p = pv(center)
                m.postRotate(360f * (1 + (e * 3f).toInt()) * f, p.x, p.y)
                m.postTranslate(0f, a * 0.35f * s * (1f - cos(ph)) / 2f)
            }
            "kite" -> {
                val p = pv(center)
                m.postRotate(a * 15f * cos(ph), p.x, p.y)
                m.postTranslate(a * 0.15f * s * sin(ph), -a * 0.08f * s * sin(2f * ph) - e * 0.05f * s * (1f - cos(ph)))
            }
            "leaf" -> {
                val p = pv(center)
                m.postRotate(-a * 25f * sin(ph), p.x, p.y)
                m.postTranslate(a * 0.2f * s * sin(ph), a * 0.06f * s * (1f - cos(2f * ph)) / 2f + e * 0.04f * s * (1f - cos(ph)))
            }
            "swim" -> {
                val p = pv(center)
                m.postSkew(e * 0.15f * sin(2f * ph + 1f), 0f, p.x, p.y)
                m.postRotate(a * 10f * sin(2f * ph), p.x, p.y)
                m.postTranslate(a * 0.1f * s * sin(ph), 0f)
            }
            "bunnyHop" -> {
                val hops = 4 * n
                val u = frac(hops * t)
                val p = pv(bottom)
                val contact = 1f - smooth(minOf(u, 1f - u) / 0.1f)
                scale(m, 1f + 0.12f * a * contact, 1f - 0.15f * a * contact, p)
                m.postTranslate(e * 0.25f * s * sin(TAU * t), -a * 0.15f * s * arc(u))
            }
            "jackInBox" -> {
                // springs up out of a squashed start, then winds back down
                fun spring(x: Float) = 1f - exp(-6f * x) * cos(12f * x)
                val k = if (f < 0.7f) spring(f / 0.7f) else (1f - smooth((f - 0.7f) / 0.3f)) * spring(1f)
                val p = pv(bottom)
                scale(m, 1f + e * 0.15f * (1f - k), 1f - a * 0.85f * (1f - k), p)
            }
            "glitchJump" -> {
                val steps = n
                val idx = Math.floorMod(cycle, steps)
                val seed = fx.v("seed", 1f).toInt()
                // the loop's first and last steps stay in place, so it meets itself
                if (idx != 0 && idx != steps - 1 && hash(idx, seed) < 0.45f) {
                    val p = pv(center)
                    scale(m, 1f + e * 0.3f * (hash(idx, seed + 3) - 0.5f), 1f + e * 0.3f * (hash(idx, seed + 4) - 0.5f), p)
                    m.postTranslate(a * 0.12f * s * (hash(idx, seed + 1) - 0.5f), a * 0.06f * s * (hash(idx, seed + 2) - 0.5f))
                }
            }
            "magnet" -> {
                val k = if (f < 0.1f) smooth(f / 0.1f) else 1f - smooth((f - 0.1f) / 0.9f)
                val wob = 1f + e * 0.15f * sin(TAU * 4f * f) * (1f - f)
                val d = dir(fx.v("angle", 0f))
                m.postTranslate(d.x * a * 0.2f * s * k * wob, d.y * a * 0.2f * s * k * wob)
            }
            "elastic" -> {
                val k = exp(-5f * f) * sin(TAU * 3f * f)
                scale(m, 1f + a * 0.35f * k, 1f + a * 0.35f * k * (1f - 2f * e), pv(center))
            }
            "jiggle" -> {
                scale(m, 1f + a * 0.1f * jitter(t, 3 * n, 1f), 1f + a * 0.1f * jitter(t, 3 * n, 2.5f), pv(bottom))
                if (e > 0f) { val p = pv(bottom); m.postRotate(e * 5f * jitter(t, 2 * n, 4f), p.x, p.y) }
            }
            "shakeNo" -> {
                val env = sin(PIF * f)
                val p = pv(center)
                m.postSkew(0f, e * 0.06f * sin(TAU * 3f * f) * env, p.x, p.y)
                scale(m, 1f - a * 0.06f * abs(sin(TAU * 3f * f)) * env, 1f, p)
                m.postTranslate(a * 0.04f * s * sin(TAU * 3f * f) * env, 0f)
            }
            "sideStep" -> {
                val pos = floatArrayOf(0f, 1f, 0f, -1f, 0f)
                val q = f * 4f
                val k = floor(q).toInt().coerceIn(0, 3)
                val u = smooth(frac(q))
                val x = pos[k] + (pos[k + 1] - pos[k]) * u
                val p = pv(bottom)
                m.postRotate(e * 6f * sin(PIF * frac(q)) * (pos[k + 1] - pos[k]), p.x, p.y)
                m.postTranslate(a * 0.12f * s * x, -e * 0.04f * s * sin(PIF * frac(q)))
            }
            "spinTop" -> {
                val p = pv(bottom)
                scale(m, 1f - e * 0.2f * abs(sin(TAU * 6f * n * t)), 1f, pv(center))
                m.postRotate(a * 12f * sin(ph), p.x, p.y)
                m.postTranslate(a * 0.03f * s * cos(ph) - a * 0.03f * s, 0f)
            }
            "victoryFlip" -> {
                val p = pv(center)
                val u = f / 0.6f
                if (u < 1f) {
                    m.postRotate((if (e >= 0.5f) -1f else 1f) * 360f * smooth(u), p.x, p.y)
                    m.postTranslate(0f, -a * 0.3f * s * arc(u))
                } else {
                    val w = bump(f, 0.6f, 0.78f)
                    scale(m, 1f + 0.15f * w, 1f - 0.18f * w, pv(bottom))
                }
            }
            "dodge" -> {
                val k = when {
                    f < 0.1f -> smooth(f / 0.1f)
                    f < 0.4f -> 1f
                    else -> 1f - smooth((f - 0.4f) / 0.3f)
                }
                val side = if (cycle % 2 == 0) 1f else -1f
                val p = pv(bottom)
                m.postRotate(-side * e * 12f * k, p.x, p.y)
                m.postTranslate(side * a * 0.2f * s * k, 0f)
            }
            "trampoline" -> {
                val p = pv(bottom)
                val u = frac(f * 2f)
                val second = f >= 0.5f
                val contact = 1f - smooth(minOf(u, 1f - u) / 0.08f)
                scale(m, 1f + 0.15f * e * contact, 1f - 0.2f * e * contact, p)
                if (second) { val c0 = pv(center); m.postRotate(360f * smooth((u - 0.1f) / 0.8f), c0.x, c0.y) }
                m.postTranslate(0f, -a * s * (if (second) 0.4f else 0.15f) * arc(u))
            }
            "popcorn" -> {
                val k = floor(f * 3f).toInt()
                val u = frac(f * 3f)
                val seed = fx.v("seed", 1f).toInt()
                val hk = 0.3f + 0.7f * hash(cycle * 3 + k, seed)
                val p = pv(center)
                m.postRotate(e * 40f * (hash(cycle * 3 + k, seed + 9) - 0.5f) * sin(PIF * u), p.x, p.y)
                m.postTranslate(0f, -a * 0.25f * s * hk * arc(u))
            }
            "ghost" -> {
                val p = pv(center)
                scale(m, 1f + e * 0.05f * sin(2f * ph), 1f - e * 0.05f * sin(2f * ph), p)
                m.postRotate(a * 6f * sin(ph + 1f), p.x, p.y)
                m.postTranslate(a * 0.04f * s * sin(2f * ph), a * 0.06f * s * sin(ph))
            }
            "sneeze" -> {
                val build = if (f < 0.6f) smooth(f / 0.6f) else 1f - smooth((f - 0.6f) / 0.05f)
                val snap = bump(f, 0.62f, 0.8f)
                val p = pv(bottom)
                scale(m, 1f + a * 0.06f * build - a * 0.06f * snap, 1f + a * 0.08f * build - a * 0.1f * snap, p)
                var rot = -a * 10f * build + a * 22f * snap
                if (f > 0.75f) rot += e * 4f * sin(TAU * (f - 0.75f) * 24f) * bump(f, 0.75f, 1f)
                m.postRotate(rot, p.x, p.y)
            }
            "hammer" -> {
                // winds up, strikes, rebounds and settles
                val k = when {
                    f < 0.3f -> -0.4f * smooth(f / 0.3f)
                    f < 0.38f -> -0.4f + 1.4f * smooth((f - 0.3f) / 0.08f)
                    else -> exp(-6f * (f - 0.38f)) * cos(TAU * 2.5f * (f - 0.38f) / 0.62f) * (1f - smooth((f - 0.8f) / 0.2f))
                }
                val p = pv(bottom)
                m.postRotate(a * 30f * k, p.x, p.y)
                if (e > 0f && f in 0.38f..0.48f) m.postTranslate(e * 0.01f * s * sin(TAU * 40f * f), 0f)
            }
            else -> return MoreMotions3.apply(name, fx, t, s, hw, hh, m, pv)
        }
        return true
    }
}
