package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Border effects, part B: glows and light. Everything is canvas drawing (hardware accelerated):
 * gradients, layered strokes and additive (PLUS) blending. Each kernel first draws the element itself
 * ([content]), then the light over it. Everything that moves repeats a whole number of times per loop.
 */

private const val GL_WHITE = -1
private const val GL_LAYERS = 14

private fun Gx.glStroke(p: Paint, color: Int, w: Float, butt: Boolean = false): Paint {
    stroke(p, color, w); p.blendMode = BlendMode.PLUS
    if (butt) p.strokeCap = Paint.Cap.BUTT
    return p
}

private fun Gx.glFill(p: Paint, color: Int): Paint { fill(p, color); p.blendMode = BlendMode.PLUS; return p }

private fun glRg(x: Float, y: Float, r: Float, colors: IntArray, pos: FloatArray? = null) =
    RadialGradient(x, y, max(r, 1f), colors, pos, Shader.TileMode.CLAMP)

private fun glLg(x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray, pos: FloatArray? = null) =
    LinearGradient(x0, y0, x1, y1, colors, pos, Shader.TileMode.CLAMP)

private fun Gx.glRun(c: Canvas, body: () -> Unit): Boolean {
    if (min(frame.width(), frame.height()) < 8f) { drawElement(c, null, 0f); return true }
    val n0 = content(c, null, 0f)
    try { whereClipped(c, body) } finally { endBlend(c, n0) }
    return true
}

/** The frame moved in by [ins] px (never inverted). */
private fun Gx.glRect(ins: Float): RectF {
    val f = frame
    val k = min(ins, min(f.width(), f.height()) / 2f - 2f).coerceAtLeast(0f)
    return RectF(f.left + k, f.top + k, f.right - k, f.bottom - k)
}

private fun glRad(r: RectF, k: Float = 0.06f) = min(r.width(), r.height()) * k

/** The corner radius of rect [r] as set by "Corners" ([def] where an effect has no such setting). */
private fun Gx.glCorner(r: RectF, def: Float = 0.12f) = glRad(r, (if (m.spec.param("round") != null) p("round") else def) * 0.5f)

/** The sides "Comes from" can turn an effect to. */
private val GL_FROM = arrayOf("Bottom", "Top", "Left", "Right")

/**
 * Draws [body] turned so that what is made for the bottom edge ([fromTop]: for the top) comes from
 * the side "from"; [body] is given the frame as it lies before turning.
 */
private fun Gx.glTurned(c: Canvas, fromTop: Boolean, body: (RectF) -> Unit) {
    val at = when (i("from")) { 1 -> 180; 2 -> 90; 3 -> -90; else -> 0 }
    var deg = if (fromTop) at - 180 else at
    if (deg < -180) deg += 360
    val f = frame
    if (deg == 0) { body(f); return }
    val n0 = c.save()
    c.rotate(deg.toFloat(), f.centerX(), f.centerY())
    val local = if (deg % 180 == 0) f else RectF(
        f.centerX() - f.height() / 2f, f.centerY() - f.width() / 2f, f.centerX() + f.height() / 2f, f.centerY() + f.width() / 2f,
    )
    body(local)
    c.restoreToCount(n0)
}

/** Falloff exponent from the "soft" setting: soft 1 = linear, soft 0 = tight. */
private fun Gx.glG() = 1f + 2f * (1f - p("soft"))

/**
 * Soft light hugging the inside of rounded rect [r]: layered strokes (clipped to the frame), the
 * intensity falls off like (1 - d / [wd]) ^ [g]; [k] = peak alpha factor. A [sh] shader replaces the color.
 */
private fun Gx.glBand(c: Canvas, p: Paint, r: RectF, rad: Float, wd: Float, g: Float, color: Int, k: Float, sh: Shader? = null) {
    if (wd < 1f || k <= 0f) return
    val n0 = c.save()
    c.clipRect(frame)
    val a = (A(color) * k / GL_LAYERS + 0.5f).toInt().coerceIn(0, 255)
    for (j in 1..GL_LAYERS) {
        val d = wd * (1f - Math.pow(((GL_LAYERS - j).toFloat() / GL_LAYERS).toDouble(), (1f / g).toDouble()).toFloat())
        if (d < 0.5f) continue
        glStroke(p, color, d * 2f)
        if (sh != null) p.shader = sh
        p.alpha = a
        c.drawRoundRect(r, rad, rad, p)
    }
    c.restoreToCount(n0)
}

/** A rounded rectangle walked clockwise by arc length: position and unit tangent (inward normal = (-ty, tx)). */
private class GlPer(val x0: Float, val y0: Float, val x1: Float, val y1: Float, r0: Float) {
    val r = r0.coerceIn(0f, max(0f, min(x1 - x0, y1 - y0) / 2f))
    private val sw = x1 - x0 - 2f * r
    private val sh = y1 - y0 - 2f * r
    private val arc = PIF * r / 2f
    val len = 2f * sw + 2f * sh + 4f * arc

    fun at(s0: Float, o: FloatArray) {
        var s = s0 % len
        if (s < 0f) s += len
        for (k in 0 until 8) {
            val straight = k % 2 == 0
            val l = if (straight) (if (k % 4 == 0) sw else sh) else arc
            if (s < l || k == 7) {
                if (straight) {
                    when (k) {
                        0 -> { o[0] = x0 + r + s; o[1] = y0; o[2] = 1f; o[3] = 0f }
                        2 -> { o[0] = x1; o[1] = y0 + r + s; o[2] = 0f; o[3] = 1f }
                        4 -> { o[0] = x1 - r - s; o[1] = y1; o[2] = -1f; o[3] = 0f }
                        else -> { o[0] = x0; o[1] = y1 - r - s; o[2] = 0f; o[3] = -1f }
                    }
                } else {
                    val rr = max(r, 0.0001f)
                    val a = s / rr
                    val cx: Float; val cy: Float; val a0: Float
                    when (k) {
                        1 -> { cx = x1 - r; cy = y0 + r; a0 = -PIF / 2f }
                        3 -> { cx = x1 - r; cy = y1 - r; a0 = 0f }
                        5 -> { cx = x0 + r; cy = y1 - r; a0 = PIF / 2f }
                        else -> { cx = x0 + r; cy = y0 + r; a0 = PIF }
                    }
                    val an = a0 + a
                    o[0] = cx + r * cos(an); o[1] = cy + r * sin(an); o[2] = -sin(an); o[3] = cos(an)
                }
                return
            }
            s -= l
        }
    }
}

private fun glPer(r: RectF, rad: Float) = GlPer(r.left, r.top, r.right, r.bottom, rad)

/** A polyline along the perimeter from [s0] to [s1], moved [off] px inward. */
private fun glTrace(path: Path, per: GlPer, s0: Float, s1: Float, steps: Int, off: Float, o: FloatArray) {
    path.reset()
    for (k in 0..steps) {
        per.at(s0 + (s1 - s0) * k / steps, o)
        val x = o[0] - o[3] * off; val y = o[1] + o[2] * off
        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
}

/** A jagged line along the perimeter (random sideways jitter [amp], keyed by [k1] / [k2]). */
private fun Gx.glBolt(path: Path, per: GlPer, s0: Float, len: Float, steps: Int, amp: Float, off: Float, k1: Int, k2: Int, o: FloatArray) {
    path.reset()
    for (k in 0..steps) {
        per.at(s0 + len * k / steps, o)
        val taper = if (k == 0 || k == steps) 0f else 1f
        val j = off + (hash(k1, k2, k) - 0.5f) * 2f * amp * taper
        val x = o[0] - o[3] * j; val y = o[1] + o[2] * j
        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
}

/** A glowing line: faint wide stroke, brighter middle one and a hot core. */
private fun Gx.glTube(c: Canvas, p: Paint, path: Path, main: Int, core: Int, w: Float, k: Float) {
    glStroke(p, fade(main, 0.16f * k), w * 6f); c.drawPath(path, p)
    glStroke(p, fade(main, 0.45f * k), w * 2.6f); c.drawPath(path, p)
    glStroke(p, fade(core, min(1f, k)), w); c.drawPath(path, p)
}

/** A twinkling cross-shaped glint of radius [r] at ([x], [y]), strength [e] 0..1. */
private fun Gx.glStar(c: Canvas, p: Paint, path: Path, x: Float, y: Float, r: Float, color: Int, e: Float, points: Int = 4, turn: Float = 0f) {
    if (e <= 0.02f || r < 1f) return
    glFill(p, GL_WHITE); p.shader = glRg(x, y, r * 1.2f, intArrayOf(fade(color, 0.6f * e), fade(color, 0f)))
    c.drawCircle(x, y, r * 1.2f, p)
    star(path, x, y, r * (0.5f + 0.5f * e), points, 0.09f, turn)
    glFill(p, fade(mix(color, GL_WHITE, 0.4f), e)); c.drawPath(path, p)
    star(path, x, y, r * 0.5f * e, points, 0.2f, turn + PIF / points)
    glFill(p, fade(color, 0.8f * e)); c.drawPath(path, p)
    glFill(p, fade(GL_WHITE, e)); c.drawCircle(x, y, r * 0.1f, p)
}

// ---- the effects ---------------------------------------------------------------------------------------

private fun Gx.glHalo(c: Canvas, p: Paint) {
    val r = glRect(p("inset") * 0.1f * u); val rad = glCorner(r)
    val wd = (0.02f + p("size") * 0.22f) * u
    val k = p("amount") * (1f - 0.3f * (1f - pulse()))
    val g = glG()
    glBand(c, p, r, rad, wd, g, col("accent"), k * 0.9f)
    glBand(c, p, r, rad, wd * 0.4f, g + 0.6f, col("main"), k)
    glStroke(p, fade(col("main"), 0.55f * k), max(1f, u * 0.003f)); c.drawRoundRect(r, rad, rad, p)
}

private fun Gx.glPulse(c: Canvas, p: Paint) {
    val r = glRect(0.004f * u); val rad = glCorner(r)
    val depth = p("depth")
    val ph = pulse(sp)
    val wd = (0.03f + p("size") * 0.22f) * u * (1f - depth * 0.6f * (1f - ph))
    val k = p("amount") * (1f - depth * 0.5f * (1f - ph))
    glBand(c, p, r, rad, wd, glG(), col("main"), k)
    glBand(c, p, r, rad, wd * 0.45f, glG() + 0.4f, col("accent"), k * (0.5f + 0.5f * (1f - ph)))
    // a ripple that travels inward with every beat
    val way = i("ripple")
    if (way == 2) return
    val count = i("ripples").coerceAtLeast(1)
    for (j in 0 until count) {
        // several ripples follow each other, one beat shared between them
        val at = if (j == 0) ph else fr(ph + j / count.toFloat())
        val go = if (way == 1) 1f - at else at
        val ri = glRect(0.004f * u + go * wd * 1.1f)
        glStroke(p, fade(col("accent"), 0.55f * k * (1f - at)), max(1f, u * 0.004f)); c.drawRoundRect(ri, rad, rad, p)
    }
}

private fun Gx.glRainbow(c: Canvas, p: Paint) {
    val r = glRect(0.004f * u); val rad = glCorner(r)
    val wd = (0.03f + p("size") * 0.2f) * u
    val h0 = hsv(col("main"), FloatArray(3))[0]
    val rg = p("range")
    val reps = i("repeats").coerceIn(1, 6)
    val cols = IntArray(12 * reps + 1) { i0 ->
        val x = if (reps == 1) i0 / 12f else if (i0 == 12 * reps) 1f else (i0 % 12) / 12f
        fromHsv(h0 + (if (rg > 0.98f) x else rg * (1f - abs(2f * x - 1f))), 0.85f, 1f)
    }
    val sh = SweepGradient(r.centerX(), r.centerY(), cols, null)
    val m = Matrix(); m.setRotate(360f * sp * t, r.centerX(), r.centerY()); sh.setLocalMatrix(m)
    val k = p("amount")
    glBand(c, p, r, rad, wd, glG(), GL_WHITE, k * 0.85f, sh)
    glBand(c, p, r, rad, wd * 0.4f, glG() + 0.5f, GL_WHITE, k, sh)
    glStroke(p, fade(mix(col("accent"), GL_WHITE, 0.6f), 0.6f * k), max(1f, u * 0.003f)); c.drawRoundRect(r, rad, rad, p)
}

private fun Gx.glFlames(c: Canvas, p: Paint, path: Path, len: Float, hgt: Float, cnt: Int, salt: Int, k: Float, nn: Int) {
    val seg = 64
    val c1 = col("main"); val c2 = col("accent")
    for (layer in 0..1) {
        val hh = hgt * (if (layer == 0) 1f else 0.5f)
        path.reset(); path.moveTo(0f, 0f)
        for (s in 0..seg) {
            val x = len * s / seg
            val nx = x / len * cnt
            val v = loopNoise(nx * 1.3f, layer * 4.7f + 0.5f, nn, 1.3f, salt)
            val v2 = loopNoise(nx * 3.1f, layer * 2.3f, nn * 2, 0.8f, salt + 5)
            val sh = v * 0.75f + v2 * 0.35f
            val hf = (sh * sh * 1.9f).coerceIn(0.05f, 1f)
            // the wind pushes the tips sideways
            path.lineTo(x + p("wind") * hh * hf, -hh * hf)
        }
        path.lineTo(len, 0f); path.close()
        val cc = if (layer == 0) c1 else c2
        val g = glLg(
            0f, 0f, 0f, -hh,
            intArrayOf(fade(cc, (if (layer == 0) 0.9f else 0.95f) * k), fade(cc, 0.5f * k), fade(cc, 0f)),
            floatArrayOf(0f, 0.45f, 1f),
        )
        glFill(p, GL_WHITE); p.shader = g
        c.drawPath(path, p)
    }
}

private fun Gx.glFire(c: Canvas, p: Paint) {
    val f = frame; val k = p("amount")
    val hgt = (0.05f + p("size") * 0.35f) * u
    val cnt = i("flames")
    val r = glRect(0f)
    glBand(c, p, r, glRad(r), hgt * 0.3f, 2f, col("main"), 0.45f * k)
    val nn = max(1, abs(sp))
    val path = Path()
    val list = when (i("edges")) {
        1 -> intArrayOf(0); 2 -> intArrayOf(0, 2, 3); 3 -> intArrayOf(1); 4 -> intArrayOf(2, 3); else -> intArrayOf(0, 2, 3, 1)
    }
    val longest = max(f.width(), f.height())
    for (e in list) {
        val len = if (e < 2) f.width() else f.height()
        val n0 = c.save()
        c.clipRect(f)
        when (e) {
            0 -> c.translate(f.left, f.bottom)
            1 -> { c.translate(f.right, f.top); c.rotate(180f) }
            2 -> { c.translate(f.left, f.top); c.rotate(90f) }
            else -> { c.translate(f.right, f.bottom); c.rotate(-90f) }
        }
        // the edge flames come from is as tall as the bottom usually is
        val main = e == 0 || (e == 1 && i("edges") == 3)
        glFlames(c, p, path, len, hgt * (if (main) 1f else 0.6f), max(2, (cnt * len / longest).toInt()), 11 * e, k, nn)
        c.restoreToCount(n0)
    }
}

private fun Gx.glIce(c: Canvas, p: Paint) {
    val r = glRect(0.006f * u); val rad = glCorner(r)
    val wd = (0.03f + p("size") * 0.2f) * u; val k = p("amount")
    val c1 = col("main"); val c2 = col("accent")
    glBand(c, p, r, rad, wd, glG(), c2, k * 0.7f)
    glBand(c, p, r, rad, wd * 0.35f, glG() + 0.5f, c1, k * 0.8f)
    val per = glPer(r, rad)
    val cnt = i("shards")
    val o = FloatArray(4); val o2 = FloatArray(4); val o3 = FloatArray(4)
    val path = Path()
    val pitch = per.len / cnt
    val n0 = c.save(); c.clipRect(frame)
    for (j in 0 until cnt) {
        val s = (j + 0.5f + (hash(j, 1, 3) - 0.5f) * 0.6f) * pitch
        val bw = pitch * (0.35f + 0.5f * hash(j, 2, 3))
        val hh = wd * (0.35f + 1.1f * hash(j, 3, 3))
        val br = 0.7f + 0.3f * osc(sp, hash(j, 4, 3))
        per.at(s - bw / 2f, o); per.at(s + bw / 2f, o2); per.at(s, o3)
        val lean = (hash(j, 5, 3) - 0.5f) * bw + p("slant") * hh
        val ax = o3[0] - o3[3] * hh + o3[2] * lean
        val ay = o3[1] + o3[2] * hh + o3[3] * lean
        path.reset(); path.moveTo(o[0], o[1]); path.lineTo(ax, ay); path.lineTo(o2[0], o2[1]); path.close()
        glFill(p, fade(c2, 0.32f * k * br)); c.drawPath(path, p)
        path.reset(); path.moveTo(o[0], o[1]); path.lineTo(ax, ay); path.lineTo(o3[0], o3[1]); path.close()
        glFill(p, fade(c1, 0.38f * k * br)); c.drawPath(path, p)
        path.reset(); path.moveTo(o[0], o[1]); path.lineTo(ax, ay); path.lineTo(o2[0], o2[1])
        glStroke(p, fade(c1, 0.5f * k * br), max(1f, u * 0.0025f)); c.drawPath(path, p)
    }
    c.restoreToCount(n0)
    val m = (max(3, cnt / 2) * p("sparkle")).toInt()
    for (q in 0 until m) {
        per.at(hash(q, 5, 7) * per.len, o)
        val off = hash(q, 6, 7) * wd
        val e = Math.pow((0.5f + 0.5f * osc(sp, hash(q, 8, 7))).toDouble(), 5.0).toFloat()
        glStar(c, p, path, o[0] - o[3] * off, o[1] + o[2] * off, (0.015f + 0.02f * hash(q, 9, 7)) * u, mix(c1, GL_WHITE, 0.5f), e * k)
    }
}

private fun Gx.glElectric(c: Canvas, p: Paint) {
    val k = p("amount")
    val r = glRect(0.012f * u); val rad = glCorner(r)
    val per = glPer(r, rad)
    val c1 = col("main"); val c2 = col("accent")
    val stN = max(1, sp) * 3
    val st = step(stN); val fs = fr(t * stN)
    val env = 1f - 0.55f * fs
    val flash = if (hash(st, 99, 1) > 0.75f) 0.5f else 0f
    glBand(c, p, r, rad, 0.05f * u, 2f, c1, (0.25f + flash) * k * env)
    val w = (0.0025f + p("size") * 0.006f) * u
    val amp = (0.008f + p("jag") * 0.04f) * u
    val o = FloatArray(4); val path = Path()
    for (a in 0 until i("arcs")) {
        if (hash(a, st, 13) < 0.15f) continue
        val s0 = hash(a, st, 11) * per.len
        val alen = per.len * (0.08f + 0.12f * hash(a, st, 12)) * p("length")
        glBolt(path, per, s0, alen, 30, amp, amp * 1.2f, a, st, o)
        glTube(c, p, path, c1, c2, w, k * env)
        // short forks
        for (n in 0 until i("forks")) {
            // (the first fork draws the dice it always did)
            val h = n * 40
            per.at(s0 + alen * (0.3f + 0.4f * hash(a, st, 15 + h)), o)
            val bx = o[0] - o[3] * amp * 1.2f; val by = o[1] + o[2] * amp * 1.2f
            val sg = if (hash(a, st, 14 + h) > 0.5f) 1f else -1f
            val fl = amp * 5f
            path.reset(); path.moveTo(bx, by)
            for (q in 1..6) {
                val d = q / 6f
                val jj = (hash(a, st, 20 + q + h) - 0.5f) * amp
                path.lineTo(
                    bx - o[3] * (d * fl + jj) + o[2] * (sg * d * fl * 0.6f),
                    by + o[2] * (d * fl + jj) + o[3] * (sg * d * fl * 0.6f),
                )
            }
            glTube(c, p, path, c1, c2, w * 0.6f, k * env * 0.8f)
        }
    }
}

private fun Gx.glPlasma(c: Canvas, p: Paint) {
    val wd = (0.025f + p("size") * 0.14f) * u; val k = p("amount")
    val c1 = col("main"); val c2 = col("accent")
    val outer = glRect(0f)
    glBand(c, p, outer, glRad(outer), wd * 1.8f, 2f, c1, 0.25f * k)
    val r = glRect(wd * 0.55f + 0.004f * u); val rad = glCorner(r)
    val per = glPer(r, rad)
    val seg = 120
    val xs = FloatArray(seg + 1); val ys = FloatArray(seg + 1)
    val va = FloatArray(seg + 1); val vb = FloatArray(seg + 1); val vw = FloatArray(seg + 1)
    val o = FloatArray(4)
    val rr = 0.6f + p("swirl") * 2.4f
    for (q in 0..seg) {
        val th = q / seg.toFloat()
        per.at(th * per.len, o)
        xs[q] = o[0]; ys[q] = o[1]
        val a = TAU * th
        val cx0 = rr * cos(a) + 3f; val cy0 = rr * sin(a) + 3f
        va[q] = loopNoise(cx0, cy0, sp, 1.2f, 0)
        vb[q] = loopNoise(cx0 + 7.3f, cy0 + 2.1f, sp, 1.2f, 11)
        vw[q] = loopNoise(cx0 * 1.7f, cy0 * 1.7f, sp, 0.9f, 5)
    }
    val hot = mix(c1, GL_WHITE, 0.6f)
    for (rb in 0 until i("strands")) {
        // further ribbons have their own noise
        val vv = when (rb) {
            0 -> va
            1 -> vb
            else -> FloatArray(seg + 1) { q ->
                val a = TAU * q / seg.toFloat()
                loopNoise(rr * cos(a) + 3f + 5.1f * rb, rr * sin(a) + 3f + 8.7f * rb, sp, 1.2f, 11 + 12 * rb)
            }
        }
        for (q in 0 until seg) {
            val v = (vv[q] + vv[q + 1]) * 0.5f
            val cc = if (rb == 0) grad3(v, c1, c2, hot) else grad3(v, c2, c1, mix(c2, GL_WHITE, 0.6f))
            val w = wd * (0.45f + 0.9f * (vw[q] + vw[q + 1]) * 0.5f) * (if (rb == 0) 1f else 0.6f)
            if (rb == 0) {
                glStroke(p, fade(cc, 0.18f * k), w * 1.7f, true); c.drawLine(xs[q], ys[q], xs[q + 1], ys[q + 1], p)
            }
            glStroke(p, fade(cc, 0.5f * k), w, true); c.drawLine(xs[q], ys[q], xs[q + 1], ys[q + 1], p)
            glStroke(p, fade(mix(cc, GL_WHITE, 0.5f), 0.9f * k), w * 0.35f, true); c.drawLine(xs[q], ys[q], xs[q + 1], ys[q + 1], p)
        }
    }
}

private fun Gx.glSunrise(c: Canvas, p: Paint) = glTurned(c, false) { f ->
    val k = p("amount")
    val hgt = (0.12f + p("size") * 0.7f) * f.height() * (0.92f + 0.08f * osc(sp))
    val c1 = col("main"); val c2 = col("accent")
    val cx0 = f.centerX() + (p("pos") - 0.5f) * f.width()
    val n0 = c.save(); c.clipRect(f)
    glFill(p, GL_WHITE)
    p.shader = glLg(
        0f, f.bottom, 0f, f.bottom - hgt,
        intArrayOf(fade(c2, 0.9f * k), fade(mix(c2, c1, 0.5f), 0.6f * k), fade(c1, 0.22f * k), fade(c1, 0f)),
        floatArrayOf(0f, 0.3f, 0.7f, 1f),
    )
    c.drawRect(f.left, f.bottom - hgt, f.right, f.bottom, p)
    // rays fanning up from the sun
    val r2 = hgt * 1.5f
    val rg = glRg(cx0, f.bottom, r2, intArrayOf(fade(c1, 0.32f * k), fade(c1, 0f)))
    val path = Path(); val sway = 0.05f * osc(sp)
    val rays = i("rays")
    for (j in 0 until rays) {
        val a = -PIF * (0.1f + 0.8f * j / max(1, rays - 1)) + sway
        val wa = 0.05f
        path.reset(); path.moveTo(cx0, f.bottom)
        path.lineTo(cx0 + r2 * cos(a - wa), f.bottom + r2 * sin(a - wa))
        path.lineTo(cx0 + r2 * cos(a + wa), f.bottom + r2 * sin(a + wa))
        path.close()
        glFill(p, GL_WHITE); p.shader = rg; p.alpha = (255 * (0.4f + 0.6f * hash(j, 1, 8))).toInt()
        c.drawPath(path, p)
    }
    // the sun on the edge
    val pf = 0.88f + 0.12f * pulse(sp)
    val rr = f.width() * 0.45f
    c.save(); c.translate(cx0, f.bottom); c.scale(1f, hgt * 0.8f / rr)
    glFill(p, GL_WHITE)
    p.shader = glRg(0f, 0f, rr, intArrayOf(fade(mix(c1, GL_WHITE, 0.6f), 0.85f * k * pf), fade(c1, 0.5f * k * pf), fade(c1, 0f)), floatArrayOf(0f, 0.35f, 1f))
    c.drawCircle(0f, 0f, rr, p)
    c.restore()
    // light creeping up the sides
    val sides = p("sides")
    val rs = max(hgt * 1.2f, f.width() * 0.3f)
    for (q in 0..1) {
        val x = if (q == 0) f.left else f.right
        glFill(p, GL_WHITE); p.shader = glRg(x, f.bottom, rs, intArrayOf(fade(c1, 0.55f * k * sides), fade(c2, 0.2f * k * sides), fade(c2, 0f)), floatArrayOf(0f, 0.5f, 1f))
        c.drawCircle(x, f.bottom, rs, p)
    }
    c.restoreToCount(n0)
}

private fun Gx.glLeak(c: Canvas, p: Paint) {
    val k = p("amount")
    val r = glRect(0f); val per = glPer(r, glRad(r, 0.02f))
    val c1 = col("main"); val c2 = col("accent")
    val o = FloatArray(4)
    val n0 = c.save(); c.clipRect(frame)
    for (j in 0 until i("count")) {
        val u0 = t * sp + hash(j, 0, 5)
        // the spots repeat every loop
        val cyc = Math.floorMod(floor(u0).toInt(), max(1, sp))
        val e0 = sin(PIF * fr(u0)); val e = e0 * e0 * k
        if (e < 0.01f) continue
        per.at(hash(j, cyc, 6) * per.len, o)
        val rr = (0.15f + p("size") * 0.5f) * u * (0.7f + 0.6f * hash(j, cyc, 7))
        val cc = mix(c1, c2, hash(j, cyc, 9))
        c.save()
        c.translate(o[0], o[1])
        c.rotate(Math.toDegrees(atan2(o[3], o[2]).toDouble()).toFloat())
        c.scale(1.7f, 1f)
        glFill(p, GL_WHITE)
        p.shader = glRg(0f, 0f, rr, intArrayOf(fade(c2, 0.9f * e), fade(cc, 0.55f * e), fade(c1, 0f)), floatArrayOf(0f, 0.4f, 1f))
        c.drawCircle(0f, 0f, rr, p)
        // a hot streak along the edge
        c.scale(1f, 0.12f)
        glFill(p, GL_WHITE)
        val sk = p("streak")
        p.shader = glRg(0f, 0f, rr * 1.4f, intArrayOf(fade(mix(c2, GL_WHITE, 0.5f), 0.7f * e * sk), fade(c2, 0f)))
        c.drawCircle(0f, 0f, rr * 1.4f, p)
        c.restore()
    }
    c.restoreToCount(n0)
}

private fun Gx.glLaser(c: Canvas, p: Paint) {
    val k = p("amount"); val w = (0.003f + p("size") * 0.009f) * u
    val r = glRect((0.018f + p("inset") * 0.12f) * u); val rad = glCorner(r, 0.1f)
    val per = glPer(r, rad)
    val c1 = col("main"); val c2 = col("accent")
    glStroke(p, fade(c1, 0.22f * k), w * 0.8f); c.drawRoundRect(r, rad, rad, p)
    val beams = i("beams"); val sg = if (sp >= 0) 1f else -1f
    val trail = per.len * p("trail") / beams
    val o = FloatArray(4); val path = Path(); val seg = 26
    for (b in 0 until beams) {
        // every other beam can run against the rest
        val back = b % 2 == 1 && p("opposed") >= 0.5f
        val head = (fr((if (back) -sp else sp) * t) + b / beams.toFloat()) * per.len
        val dir = if (back) -sg else sg
        for (q in 0 until seg) {
            val a0 = q / seg.toFloat()
            val al = (1f - a0) * (1f - a0)
            glTrace(path, per, head - dir * trail * a0, head - dir * trail * (q + 1) / seg, 3, 0f, o)
            glStroke(p, fade(c1, 0.25f * k * al), w * 6f, true); c.drawPath(path, p)
            glStroke(p, fade(c1, 0.7f * k * al), w * 2.4f, true); c.drawPath(path, p)
            glStroke(p, fade(c2, k * al), w, true); c.drawPath(path, p)
        }
        per.at(head, o)
        glFill(p, GL_WHITE); p.shader = glRg(o[0], o[1], w * 14f, intArrayOf(fade(c1, 0.55f * k), fade(c1, 0f)))
        c.drawCircle(o[0], o[1], w * 14f, p)
        glFill(p, fade(c2, k)); c.drawCircle(o[0], o[1], w * 1.8f, p)
    }
}

private fun Gx.glScanner(c: Canvas, p: Paint) {
    val axis = i("axis")
    if (axis == 2) { glScan(c, p, true); glScan(c, p, false) } else glScan(c, p, axis == 0)
}

private fun Gx.glScan(c: Canvas, p: Paint, horiz: Boolean) {
    val f = frame; val k = p("amount")
    val lo = if (horiz) f.left else f.top
    val span = if (horiz) f.width() else f.height()
    val ph = TAU * sp * t
    val bw = (0.01f + p("bar") * 0.1f) * span
    // one way: in at one side and out at the other, far enough that nothing shows at the jump
    val oneWay = i("mode") == 1
    val far = max(bw, span * max(0.25f, 0.12f + p("size") * 0.3f))
    val bpos = if (oneWay) lo - far + fr(sp * t) * (span + 2f * far) else lo + (0.5f - 0.5f * cos(ph)) * span
    val dirv = if (oneWay) 1f else sin(ph)
    val zone = span * (0.12f + p("size") * 0.3f)
    val r = glRect(0.004f * u); val rad = glRad(r)
    val wd = (0.03f + p("size") * 0.12f) * u
    val c1 = col("main"); val c2 = col("accent")
    fun lg(a: Float, b: Float, cols: IntArray, ps: FloatArray): Shader =
        if (horiz) glLg(a, 0f, b, 0f, cols, ps) else glLg(0f, a, 0f, b, cols, ps)
    glBand(c, p, r, rad, wd * 0.5f, 2f, c1, 0.18f * k)
    val sh = lg(bpos - zone, bpos + zone, intArrayOf(fade(c1, 0f), c1, fade(c1, 0f)), floatArrayOf(0f, 0.5f, 1f))
    glBand(c, p, r, rad, wd, glG(), GL_WHITE, k, sh)
    val sh2 = lg(bpos - zone * 0.5f, bpos + zone * 0.5f, intArrayOf(fade(c2, 0f), c2, fade(c2, 0f)), floatArrayOf(0f, 0.5f, 1f))
    glBand(c, p, r, rad, wd * 0.3f, glG() + 0.5f, GL_WHITE, k * 0.8f, sh2)
    // the trail behind the bar (none when it turns around)
    val tl = span * 0.25f * abs(dirv)
    if (tl > 1f) {
        val a1 = bpos - (if (dirv >= 0f) 1f else -1f) * tl
        glFill(p, GL_WHITE); p.shader = lg(bpos, a1, intArrayOf(fade(c1, 0.3f * k), fade(c1, 0f)), floatArrayOf(0f, 1f))
        if (horiz) c.drawRect(min(bpos, a1), f.top, max(bpos, a1), f.bottom, p)
        else c.drawRect(f.left, min(bpos, a1), f.right, max(bpos, a1), p)
    }
    glFill(p, GL_WHITE)
    p.shader = lg(bpos - bw, bpos + bw, intArrayOf(fade(c1, 0f), fade(c1, 0.5f * k), fade(c2, k), fade(c1, 0.5f * k), fade(c1, 0f)), floatArrayOf(0f, 0.3f, 0.5f, 0.7f, 1f))
    if (horiz) c.drawRect(bpos - bw, f.top, bpos + bw, f.bottom, p)
    else c.drawRect(f.left, bpos - bw, f.right, bpos + bw, p)
}

private fun Gx.glHolo(c: Canvas, p: Paint) {
    val f = frame; val k = p("amount")
    val c1 = col("main"); val c2 = col("accent")
    val st = step(24)
    val fk = p("flicker")
    val fl = if (hash(st, 3, 1) > 0.82f) 1f - 0.55f * fk else 1f - 0.12f * fk * hash(st, 4, 1)
    val kk = k * fl
    val bandW = (0.02f + p("size") * 0.1f) * u
    val r = glRect(0.012f * u); val rad = glCorner(r, 0.06f)
    val w = max(1f, 0.004f * u)
    glBand(c, p, r, rad, bandW, 2f, c1, 0.5f * kk)
    val dx = (0.002f + 0.003f * fk * (if (hash(st, 5, 1) > 0.9f) 3f else 1f)) * u
    glStroke(p, fade(c2, 0.7f * kk), w)
    c.save(); c.translate(dx, 0f); c.drawRoundRect(r, rad, rad, p); c.restore()
    glStroke(p, fade(c1, 0.95f * kk), w * 1.3f)
    c.save(); c.translate(-dx, 0f); c.drawRoundRect(r, rad, rad, p); c.restore()
    // scanlines: faint over everything, stronger in the border zone
    val upright = i("scanDir") == 1
    val whole = c.save()
    if (upright) c.rotate(90f, f.centerX(), f.centerY())
    // the frame as the upright lines see it: on its side
    val g = if (!upright) f else RectF(
        f.centerX() - f.height() / 2f, f.centerY() - f.width() / 2f, f.centerX() + f.height() / 2f, f.centerY() + f.width() / 2f,
    )
    val pitch = max((0.005f + (1f - p("lines")) * 0.02f) * u, g.height() / 260f)
    val count = (g.height() / pitch).toInt() + 3
    val pts = FloatArray(count * 4)
    val sh0 = fr(sp * t) * pitch
    for (q in 0 until count) {
        val y = g.top - pitch + q * pitch + sh0
        pts[q * 4] = g.left; pts[q * 4 + 1] = y; pts[q * 4 + 2] = g.right; pts[q * 4 + 3] = y
    }
    val n0 = c.save(); c.clipRect(g)
    glStroke(p, fade(c1, 0.07f * kk), pitch * 0.35f, true); c.drawLines(pts, p)
    val bz = bandW * 1.4f + 0.012f * u
    val strips = arrayOf(
        RectF(g.left, g.top, g.right, g.top + bz), RectF(g.left, g.bottom - bz, g.right, g.bottom),
        RectF(g.left, g.top, g.left + bz, g.bottom), RectF(g.right - bz, g.top, g.right, g.bottom),
    )
    for (s in strips) {
        val n1 = c.save(); c.clipRect(s)
        glStroke(p, fade(c1, 0.4f * kk), pitch * 0.4f, true); c.drawLines(pts, p)
        c.restoreToCount(n1)
    }
    // a soft beam wandering down the picture
    val bh = g.height() * 0.1f
    val by = g.top + fr(sp * t) * (g.height() + bh) - bh
    glFill(p, GL_WHITE); p.shader = glLg(0f, by, 0f, by + bh, intArrayOf(fade(c2, 0f), fade(c2, 0.3f * kk), fade(c2, 0f)), floatArrayOf(0f, 0.5f, 1f))
    c.drawRect(g.left, by, g.right, by + bh, p)
    c.restoreToCount(n0)
    c.restoreToCount(whole)
    if (p("ticks") > 0.5f) {
        val tl = 0.05f * u
        val xs = floatArrayOf(r.left, r.right, r.right, r.left); val ys = floatArrayOf(r.top, r.top, r.bottom, r.bottom)
        val sx = floatArrayOf(1f, -1f, -1f, 1f); val sy = floatArrayOf(1f, 1f, -1f, -1f)
        val path = Path()
        for (q in 0 until 4) {
            path.reset()
            path.moveTo(xs[q] + sx[q] * tl, ys[q]); path.lineTo(xs[q], ys[q]); path.lineTo(xs[q], ys[q] + sy[q] * tl)
            glStroke(p, fade(mix(c2, GL_WHITE, 0.3f), 0.9f * kk), w * 2f); p.strokeJoin = Paint.Join.MITER
            c.drawPath(path, p)
        }
    }
}

private fun Gx.glDual(c: Canvas, p: Paint) {
    val f = frame; val k = p("amount")
    val r = glRect(0.012f * u); val rad = glCorner(r)
    val c1 = col("main"); val c2 = col("accent")
    val ang = Math.toRadians((p("angle") + 360f * sp * t).toDouble())
    val dx = cos(ang).toFloat(); val dy = sin(ang).toFloat()
    val half = 0.5f * (abs(dx) * f.width() + abs(dy) * f.height())
    val cx0 = f.centerX(); val cy0 = f.centerY()
    val midc = sat(mix(c1, c2, 0.5f), 1.5f)
    fun grad(wh: Float): Shader = LinearGradient(
        cx0 - dx * half, cy0 - dy * half, cx0 + dx * half, cy0 + dy * half,
        intArrayOf(mix(c1, GL_WHITE, wh), mix(midc, GL_WHITE, wh), mix(c2, GL_WHITE, wh)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
    )
    val n0 = c.save(); c.clipRect(f)
    for (q in 0..1) {
        val sg = if (q == 0) -1f else 1f
        val px = cx0 + sg * dx * half * 0.9f; val py = cy0 + sg * dy * half * 0.9f
        val rr = half * 0.6f
        val cc = if (q == 0) c1 else c2
        glFill(p, GL_WHITE); p.shader = glRg(px, py, rr, intArrayOf(fade(cc, 0.28f * k), fade(cc, 0f)))
        c.drawCircle(px, py, rr, p)
    }
    c.restoreToCount(n0)
    val wd = (0.03f + p("size") * 0.12f) * u
    glBand(c, p, r, rad, wd, glG(), GL_WHITE, k * 0.75f, grad(0f))
    val tw = (0.004f + p("tube") * 0.014f) * u
    glStroke(p, GL_WHITE, tw); p.shader = grad(0.2f); p.alpha = (255 * min(1f, k)).toInt()
    c.drawRoundRect(r, rad, rad, p)
    glStroke(p, GL_WHITE, tw * 0.4f); p.shader = grad(0.8f); p.alpha = (255 * min(1f, k)).toInt()
    c.drawRoundRect(r, rad, rad, p)
}

private fun Gx.glBloom(c: Canvas, p: Paint) {
    val f = frame; val k = p("amount")
    val reach = (0.04f + p("size") * 0.22f) * u * (1f + 0.12f * osc(sp))
    val thr = p("thresh")
    val gain = 1.3f / (1f - 0.9f * thr)
    val off = -gain * thr * 255f
    val cf = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
        gain, 0f, 0f, 0f, off,
        0f, gain, 0f, 0f, off,
        0f, 0f, gain, 0f, off,
        0f, 0f, 0f, 1f, 0f,
    )))
    val lp = Paint(Paint.FILTER_BITMAP_FLAG)
    lp.colorFilter = cf; lp.blendMode = BlendMode.SCREEN
    val ring = Path(); val inner = Path()
    val hw = f.width() / 2f; val hh = f.height() / 2f
    val copies = 4
    for (tier in 0 until 3) {
        val zw = reach * (1f - tier * 0.3f)
        ring.reset(); ring.addRect(f, Path.Direction.CW)
        if (zw * 2f < min(f.width(), f.height())) {
            inner.reset(); inner.addRect(f.left + zw, f.top + zw, f.right - zw, f.bottom - zw, Path.Direction.CW)
            ring.op(inner, Path.Op.DIFFERENCE)
        }
        val n0 = c.save(); c.clipPath(ring)
        for (q in 0 until copies) {
            val d = zw * 0.95f * (q + 1) / copies
            val m = Matrix()
            m.setScale(max(0.2f, 1f - d / hw), max(0.2f, 1f - d / hh), f.centerX(), f.centerY())
            lp.alpha = (255f * k * 0.2f * (1f - q * 0.15f)).toInt().coerceIn(0, 255)
            ctx.layer.draw(c, m, lp)
        }
        c.restoreToCount(n0)
    }
    // a warm tint where the light bleeds
    val r = glRect(0f); val rad = glRad(r)
    glBand(c, p, r, rad, reach * 1.2f, 2f, col("accent"), 0.4f * k)
    glBand(c, p, r, rad, reach * 0.5f, 2f, col("main"), 0.35f * k)
}

private fun Gx.glGlints(c: Canvas, p: Paint) {
    val k = p("amount")
    val r = glRect(0.01f * u); val per = glPer(r, glRad(r))
    val c1 = col("main"); val c2 = col("accent")
    val o = FloatArray(4); val path = Path()
    val n0 = c.save(); c.clipRect(frame)
    for (j in 0 until i("count")) {
        val u0 = t * sp + hash(j, 0, 5)
        // the spots repeat every loop
        val cyc = Math.floorMod(floor(u0).toInt(), max(1, sp))
        val e0 = sin(PIF * fr(u0))
        val e = e0 * e0 * e0
        if (e < 0.03f) continue
        per.at(hash(j, cyc, 6) * per.len, o)
        val off = hash(j, cyc, 7) * 0.06f * u * p("zone")
        val rr = (0.02f + p("size") * 0.08f) * u * (0.6f + 0.8f * hash(j, cyc, 8))
        glStar(c, p, path, o[0] - o[3] * off, o[1] + o[2] * off, rr, mix(c1, c2, hash(j, cyc, 9)), e * k, i("points"), p("turn") * PIF / 180f)
    }
    c.restoreToCount(n0)
}

private fun Gx.glFlare(c: Canvas, p: Paint) {
    val f = frame; val k = p("amount"); val mode = i("order")
    val rr = (0.1f + p("size") * 0.4f) * u
    val c1 = col("main"); val c2 = col("accent")
    val gh = p("ghosts"); val sk = p("streak")
    val xs = floatArrayOf(f.left, f.right, f.right, f.left)
    val ys = floatArrayOf(f.top, f.top, f.bottom, f.bottom)
    val path = Path()
    val n0 = c.save(); c.clipRect(f)
    val set = i("corners")
    for (q in 0 until 4) {
        if (!cornerOn(set, q)) continue
        val e0 = when (mode) {
            0 -> 0.5f + 0.5f * cos(TAU * (sp * t - (q % 2) * 0.5f))
            1 -> 0.5f + 0.5f * cos(TAU * (sp * t - q / 4f))
            else -> 0.7f + 0.3f * cos(TAU * sp * t)
        }
        val e = (0.1f + 0.9f * e0 * e0) * k
        val x = xs[q]; val y = ys[q]
        glFill(p, GL_WHITE)
        p.shader = glRg(x, y, rr, intArrayOf(fade(mix(c1, GL_WHITE, 0.5f), 0.9f * e), fade(c1, 0.5f * e), fade(c2, 0.18f * e), fade(c2, 0f)), floatArrayOf(0f, 0.25f, 0.6f, 1f))
        c.drawCircle(x, y, rr, p)
        // the long horizontal streak and a faint vertical one
        for (v in 0..1) {
            c.save(); c.translate(x, y)
            if (v == 0) c.scale(1f, 0.04f) else c.scale(0.04f, 1f)
            glFill(p, GL_WHITE)
            p.shader = glRg(0f, 0f, rr * 3.2f, intArrayOf(fade(c2, (if (v == 0) 0.8f else 0.35f) * e * sk), fade(c2, 0f)))
            c.drawCircle(0f, 0f, rr * 3.2f, p)
            c.restore()
        }
        star(path, x, y, rr * 1.1f, i("rays"), 0.1f, 0.1f)
        glFill(p, fade(c1, 0.3f * e)); c.drawPath(path, p)
        // ghosts toward the middle of the picture
        val fct = floatArrayOf(0.3f, 0.5f, 0.75f, 1.05f)
        for (g in 0 until 4) {
            val gx = x + (f.centerX() - x) * fct[g] * 0.9f
            val gy = y + (f.centerY() - y) * fct[g] * 0.9f
            val gr = rr * (0.18f + 0.12f * g)
            val cc = if (g % 2 == 0) c2 else c1
            glFill(p, fade(cc, 0.12f * e * gh)); c.drawCircle(gx, gy, gr, p)
            glStroke(p, fade(cc, 0.35f * e * gh), gr * 0.2f); c.drawCircle(gx, gy, gr, p)
        }
    }
    c.restoreToCount(n0)
}

private fun Gx.glUnder(c: Canvas, p: Paint) = glTurned(c, false) { f ->
    val k = p("amount")
    val hgt = (0.05f + p("size") * 0.4f) * u
    val period = f.width() / i("bands")
    val c1 = col("main"); val c2 = col("accent")
    val sh = LinearGradient(f.left, 0f, f.left + period, 0f, intArrayOf(c1, c2, c1), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.REPEAT)
    val m = Matrix(); m.setTranslate(fr(sp * t) * period, 0f); sh.setLocalMatrix(m)
    val rect = RectF(f.left, f.bottom - hgt, f.right, f.bottom)
    val lp = Paint(); lp.blendMode = BlendMode.PLUS
    val n0 = c.saveLayer(rect, lp)
    fill(p, GL_WHITE); p.shader = sh
    c.drawRect(rect, p)
    fill(p, GL_WHITE); p.blendMode = BlendMode.DST_IN
    p.shader = glLg(
        0f, rect.bottom, 0f, rect.top,
        intArrayOf(fade(GL_WHITE, min(1f, k)), fade(GL_WHITE, 0.5f * k), fade(GL_WHITE, 0.15f * k), 0),
        floatArrayOf(0f, 0.22f, 0.6f, 1f),
    )
    c.drawRect(rect, p)
    c.restoreToCount(n0)
    // the light strip itself along the bottom edge
    val sw = max(2f, 0.007f * u)
    glFill(p, GL_WHITE); p.shader = sh; p.alpha = (255 * min(1f, k)).toInt()
    c.drawRect(f.left, f.bottom - sw, f.right, f.bottom, p)
    glFill(p, fade(GL_WHITE, 0.5f * k)); c.drawRect(f.left, f.bottom - sw * 0.4f, f.right, f.bottom, p)
}

private fun Gx.glAurora(c: Canvas, p: Paint) = glTurned(c, true) { f ->
    val k = p("amount"); val w0 = f.width()
    val hgt = (0.12f + p("size") * 0.6f) * f.height()
    val cnt = i("rays"); val wave = p("wave")
    val c1 = col("main"); val c2 = col("accent")
    val path = Path()
    val n0 = c.save(); c.clipRect(f)
    glFill(p, GL_WHITE)
    p.shader = glLg(0f, f.top, 0f, f.top + hgt * 0.5f, intArrayOf(fade(c1, 0.3f * k), fade(c1, 0f)))
    c.drawRect(f.left, f.top, f.right, f.top + hgt * 0.5f, p)
    for (l in 0..1) {
        val cc = if (l == 0) c1 else c2
        val sh = glLg(0f, 0f, 0f, 1f, intArrayOf(fade(cc, 0.9f), fade(cc, 0.45f), fade(cc, 0f)), floatArrayOf(0f, 0.4f, 1f))
        for (q in 0 until cnt) {
            val xn = (q + 0.5f) / cnt
            val a1 = sin(TAU * (1.7f * xn - sp * t + 0.31f * l))
            val a2 = sin(TAU * (3.3f * xn + sp * t + 0.17f * l))
            val strand = 0.5f + 0.5f * (0.6f * a1 + 0.4f * a2)
            val hf = ((0.25f + 0.75f * strand) * (0.75f + 0.5f * hash(q, l, 3))).coerceAtMost(1.1f)
            val al = (0.3f + 0.7f * strand) * k
            val sway = wave * sin(TAU * (1.1f * xn - sp * t + 0.5f * l)) * w0 / cnt * 2.5f
            val x = f.left + w0 * xn; val rw = w0 / cnt * 0.9f
            path.reset()
            path.moveTo(x - rw / 2f, 0f); path.lineTo(x + rw / 2f, 0f)
            path.lineTo(x + rw / 2f + sway, 1f); path.lineTo(x - rw / 2f + sway, 1f); path.close()
            c.save(); c.translate(0f, f.top); c.scale(1f, hgt * hf)
            glFill(p, GL_WHITE); p.shader = sh; p.alpha = (255 * al).toInt().coerceIn(0, 255)
            c.drawPath(path, p)
            c.restore()
        }
    }
    c.restoreToCount(n0)
}

private fun Gx.glMoon(c: Canvas, p: Paint) = glTurned(c, true) { f ->
    val k = p("amount"); val w0 = f.width()
    val depth = (0.15f + p("size") * 0.7f) * f.height() * (0.93f + 0.07f * osc(sp))
    val c1 = col("main"); val c2 = col("accent")
    val moonX = f.left + w0 * p("pos")
    val n0 = c.save(); c.clipRect(f)
    glFill(p, GL_WHITE)
    p.shader = glLg(
        0f, f.top, 0f, f.top + depth,
        intArrayOf(fade(c1, 0.65f * k), fade(mix(c1, c2, 0.6f), 0.3f * k), fade(c2, 0.1f * k), fade(c2, 0f)),
        floatArrayOf(0f, 0.3f, 0.7f, 1f),
    )
    c.drawRect(f.left, f.top, f.right, f.top + depth, p)
    glFill(p, GL_WHITE)
    p.shader = glRg(moonX, f.top, depth * 0.8f, intArrayOf(fade(mix(c1, GL_WHITE, 0.6f), 0.75f * k), fade(c1, 0.3f * k), fade(c1, 0f)), floatArrayOf(0f, 0.35f, 1f))
    c.drawCircle(moonX, f.top, depth * 0.8f, p)
    val shafts = i("shafts")
    val sd = depth * 1.4f
    val shSh = glLg(0f, f.top, 0f, f.top + sd, intArrayOf(fade(c1, 0.5f), fade(c1, 0.15f), fade(c1, 0f)), floatArrayOf(0f, 0.5f, 1f))
    val path = Path()
    for (j in 0 until shafts) {
        val xj = f.left + w0 * (j + 0.5f) / shafts
        val lean = (xj - moonX) * 0.35f
        val w1 = w0 * 0.03f * (0.7f + 0.6f * hash(j, 1, 4)); val w2 = w1 * 3.2f
        path.reset()
        path.moveTo(xj - w1 / 2f, f.top); path.lineTo(xj + w1 / 2f, f.top)
        path.lineTo(xj + lean + w2 / 2f, f.top + sd); path.lineTo(xj + lean - w2 / 2f, f.top + sd); path.close()
        val shim = 0.5f + 0.5f * osc(sp, hash(j, 2, 4))
        glFill(p, GL_WHITE); p.shader = shSh; p.alpha = (255 * k * (0.25f + 0.6f * shim)).toInt().coerceIn(0, 255)
        c.drawPath(path, p)
    }
    // shimmering motes in the light
    for (q in 0 until 14) {
        val hy = hash(q, 2, 9)
        val x = f.left + w0 * hash(q, 1, 9); val y = f.top + depth * hy * hy
        val tw = Math.pow((0.5f + 0.5f * osc(sp, hash(q, 3, 9))).toDouble(), 3.0).toFloat()
        val rr = u * 0.004f * (0.6f + hash(q, 4, 9))
        glFill(p, GL_WHITE)
        p.shader = glRg(x, y, rr * 4f, intArrayOf(fade(c1, 0.7f * tw * k), fade(c1, 0f)))
        c.drawCircle(x, y, rr * 4f, p)
        glFill(p, fade(GL_WHITE, 0.9f * tw * k)); c.drawCircle(x, y, rr, p)
    }
    c.restoreToCount(n0)
}

private fun Gx.glRing(c: Canvas, p: Paint) {
    val k = p("amount"); val w = (0.0025f + p("size") * 0.006f) * u
    val gap = (0.015f + p("gap") * 0.07f) * u
    val c1 = col("main"); val c2 = col("accent")
    val rO = glRect(0.02f * u); val rI = glRect(0.02f * u + gap)
    val radO = glCorner(rO); val radI = max(0f, radO - gap)
    val perO = glPer(rO, radO); val perI = glPer(rI, radI)
    glStroke(p, fade(c1, 0.18f * k), w * 5f); c.drawRoundRect(rO, radO, radO, p)
    glStroke(p, fade(c1, 0.6f * k), w * 1.2f); c.drawRoundRect(rO, radO, radO, p)
    glStroke(p, fade(c2, 0.5f * k), w); c.drawRoundRect(rI, radI, radI, p)
    val bolts = i("bolts"); val st = step(12)
    val o = FloatArray(4); val o2 = FloatArray(4); val path = Path()
    for (b in 0 until bolts) {
        // fr(t): the loop's end looks like its start (the bolts re-roll on each step anyway)
        val fp = fr((b + sp * fr(t)) / bolts)
        perO.at(fp * perO.len, o); perI.at(fp * perI.len, o2)
        val x0 = o[0]; val y0 = o[1]; val x1 = o2[0]; val y1 = o2[1]
        val dx = x1 - x0; val dy = y1 - y0
        val l = max(1f, sqrt(dx * dx + dy * dy))
        path.reset(); path.moveTo(x0, y0)
        for (q in 1 until 6) {
            val d = q / 6f
            val jj = (hash(b, st, q) - 0.5f) * gap * 0.9f * p("jag")
            path.lineTo(x0 + dx * d - dy / l * jj, y0 + dy * d + dx / l * jj)
        }
        path.lineTo(x1, y1)
        val br = if (hash(b, st, 40) > 0.2f) 1f else 0.4f
        glTube(c, p, path, c1, c2, w, k * br)
        for (q in 0..1) {
            val nx = if (q == 0) x0 else x1; val ny = if (q == 0) y0 else y1
            glFill(p, GL_WHITE); p.shader = glRg(nx, ny, w * 8f, intArrayOf(fade(c1, 0.6f * k * br), fade(c1, 0f)))
            c.drawCircle(nx, ny, w * 8f, p)
        }
    }
}

/** Glows and light borders (20), registered through [bfx]. */
fun GenReg.borderFxB() {
    val plain = TrackHint.PLAIN
    fun where() = ch("where", "Sides", 0, *BORDER_WHERE.toTypedArray())
    fun corners(def: Float = 0.12f) = f("round", "Corners", 0f, 1f, def, TrackHint.WIDTH)
    fun from(def: Int) = ch("from", "Comes from", def, *GL_FROM)

    bfx("GLO_HALO", "Soft light hugging the inside of the frame: a wide soft halo with a brighter core and a fine rim. Breathe makes it swell gently.",
        listOf(size("Width", 0.5f), amount("Brightness", 0.9f), soft(0.5f), f("inset", "Distance from edge", 0f, 1f, 0f, TrackHint.WIDTH), speed("Breathe", 0, 4, 0), corners(), where()),
        draw { c, p -> glRun(c) { glHalo(c, p) } })

    bfx("GLO_PULSE", "A glow band that breathes in thickness and brightness, with a ripple running inward on every beat.",
        listOf(size("Size", 0.5f), amount("Brightness", 0.9f), soft(0.4f), f("depth", "Pulse depth", 0f, 1f, 0.7f), speed("Beats per loop", 1, 6, 2), ch("ripple", "Ripple", 0, "Inward", "Outward", "None"), n("ripples", "Ripples", 1, 4, 1, plain), corners(), where()),
        draw { c, p -> glRun(c) { glPulse(c, p) } })

    bfx("GLO_RAINBOW", "A glow whose hue travels around the frame; the Main color picks the starting hue.",
        listOf(size("Width", 0.45f), amount("Brightness", 0.9f), soft(0.4f), f("range", "Hue range", 0.2f, 1f, 1f), n("speed", "Rotation", -4, 4, 1), n("repeats", "Color repeats", 1, 6, 1, plain), corners(), where()),
        draw { c, p -> glRun(c) { glRainbow(c, p) } })

    bfx("GLO_FIRE", "Flickering flames rising from the edges, a hot yellow core inside orange tongues.",
        listOf(size("Flame height", 0.5f), amount("Brightness", 0.9f), n("flames", "Flames", 2, 16, 7, plain), speed("Flicker", 1, 6, 2),
            ch("edges", "Edges", 0, "All", "Bottom", "Bottom + sides", "Top", "Sides"), seed(), f("wind", "Wind", -1.5f, 1.5f, 0f, TrackHint.WIDTH)),
        draw { c, p -> glRun(c) { glFire(c, p) } })

    bfx("GLO_ICE", "Cold crystalline rim: a frosty glow with ice shards pointing inward and twinkling sparkles.",
        listOf(size("Size", 0.45f), amount("Brightness", 0.9f), soft(0.4f), n("shards", "Crystals", 4, 40, 18, plain), speed("Twinkle", 1, 6, 2), seed(), f("slant", "Slant", -1f, 1f, 0f, TrackHint.WIDTH), f("sparkle", "Sparkles", 0f, 3f, 1f), corners(), where()),
        draw { c, p -> glRun(c) { glIce(c, p) } })

    bfx("GLO_ELECTRIC", "Jagged crackling arcs along the edge with small forks; they jump to new places in steps.",
        listOf(size("Thickness", 0.4f), amount("Brightness", 0.9f), n("arcs", "Arcs", 1, 8, 3, plain), speed("Crackle rate", 1, 8, 3), f("jag", "Jaggedness", 0f, 1f, 0.6f), seed(), f("length", "Arc length", 0.3f, 3f, 1f, TrackHint.WIDTH), n("forks", "Forks per arc", 0, 3, 1, plain), corners(), where()),
        draw { c, p -> glRun(c) { glElectric(c, p) } })

    bfx("GLO_PLASMA", "Swirling plasma ribbons along the border, colors flowing between Main and Accent.",
        listOf(size("Width", 0.4f), amount("Brightness", 0.9f), f("swirl", "Swirl scale", 0f, 1f, 0.5f), speed("Speed", 0, 4, 1), seed(), n("strands", "Ribbons", 1, 4, 2, plain), corners(), where()),
        draw { c, p -> glRun(c) { glPlasma(c, p) } })

    bfx("GLO_SUNRISE", "Warm dawn light rising from the bottom edge (and creeping up the sides) with a sun and soft rays.",
        listOf(size("Height", 0.5f), amount("Brightness", 0.9f), f("sides", "Side light", 0f, 1f, 0.45f), speed("Sway", 0, 4, 1), from(0), f("pos", "Sun position", 0f, 1f, 0.5f, TrackHint.WIDTH), n("rays", "Rays", 0, 16, 7, plain)),
        draw { c, p -> glRun(c) { glSunrise(c, p) } })

    bfx("GLO_LEAK", "Film-style light leaks: warm blobs of orange and pink bleed in at changing spots of the edge.",
        listOf(size("Size", 0.5f), amount("Brightness", 0.9f), n("count", "Leaks", 1, 6, 3, plain), speed("Leaks per loop", 1, 4, 1), seed(), f("streak", "Hot streak", 0f, 1.4f, 1f), where()),
        draw { c, p -> glRun(c) { glLeak(c, p) } })

    bfx("GLO_LASER", "A thin bright laser running around the frame with a glowing trail. Negative speed runs it backwards.",
        listOf(size("Beam width", 0.4f), amount("Brightness", 0.9f), speed("Speed", -4, 4, 1), n("beams", "Beams", 1, 4, 1, plain), f("trail", "Trail length", 0.05f, 0.9f, 0.4f, TrackHint.WIDTH), f("inset", "Distance from edge", 0f, 1f, 0f, TrackHint.WIDTH), b("opposed", "Every other backwards", false), corners(0.1f), where()),
        draw { c, p -> glRun(c) { glLaser(c, p) } })

    bfx("GLO_SCANNER", "A bright bar sweeping across and back, lighting up the edge zone as it passes.",
        listOf(size("Zone", 0.4f), amount("Brightness", 0.9f), speed("Sweeps", 1, 4, 1), ch("axis", "Direction", 0, "Horizontal", "Vertical", "Both"), f("bar", "Bar width", 0f, 1f, 0.3f, TrackHint.WIDTH), ch("mode", "Sweep", 0, "Back and forth", "One way")),
        draw { c, p -> glRun(c) { glScanner(c, p) } })

    bfx("GLO_HOLO", "Hologram frame: a split-color outline with scanlines, a moving beam, corner marks and flicker.",
        listOf(size("Border width", 0.3f), amount("Brightness", 0.9f), f("lines", "Scanlines", 0f, 1f, 0.5f), speed("Scan speed", 0, 6, 1), f("flicker", "Flicker", 0f, 1f, 0.5f), b("ticks", "Corner marks", true), ch("scanDir", "Scanline direction", 0, "Across", "Upright"), corners(0.06f), where()),
        draw { c, p -> glRun(c) { glHolo(c, p) } })

    bfx("GLO_DUAL", "A two-color neon tube: Main at one end, Accent at the other, blended in between. Rotate spins the gradient.",
        listOf(size("Glow width", 0.4f), amount("Brightness", 0.9f), soft(0.5f), ang("angle", "Angle", 45f), speed("Rotate", -4, 4, 0), f("tube", "Tube thickness", 0f, 1f, 0.4f, TrackHint.WIDTH), corners(), where()),
        draw { c, p -> glRun(c) { glDual(c, p) } })

    bfx("GLO_BLOOM", "Bright parts near the edge bleed light inward (a threshold bloom of the picture's edge), with a warm tint.",
        listOf(size("Reach", 0.5f), amount("Strength", 0.9f), f("thresh", "Threshold", 0f, 1f, 0.45f), speed("Shimmer", 0, 4, 1), where()),
        draw { c, p -> glRun(c) { glBloom(c, p) } })

    bfx("GLO_GLINTS", "Cross-shaped glints twinkling at random positions along the edge.",
        listOf(n("count", "Glints", 1, 16, 6, plain), size("Size", 0.4f), amount("Brightness", 0.9f), speed("Twinkles per loop", 1, 4, 2), f("zone", "Distance from edge", 0f, 1f, 0.3f, TrackHint.WIDTH), seed(), n("points", "Points", 3, 8, 4, plain), ang("turn", "Turn", 0f), where()),
        draw { c, p -> glRun(c) { glGlints(c, p) } })

    bfx("GLO_FLARE", "Lens flare bursts in the four corners (glow, streaks, rays and ghosts) that swell in turns.",
        listOf(size("Flare size", 0.5f), amount("Brightness", 0.9f), ch("order", "Order", 0, "Alternate", "Chase", "Together"), speed("Speed", 1, 4, 1), f("ghosts", "Ghosts", 0f, 1f, 0.6f), f("streak", "Streak", 0f, 1f, 0.6f), ch("corners", "Corners", 0, *CORNER_SETS.toTypedArray()), n("rays", "Rays", 4, 16, 8, plain)),
        draw { c, p -> glRun(c) { glFlare(c, p) } })

    bfx("GLO_UNDER", "Colored glow along the bottom edge like car underglow, with colors flowing sideways.",
        listOf(size("Height", 0.4f), amount("Brightness", 0.9f), n("bands", "Color waves", 1, 4, 2, plain), speed("Flow", -4, 4, 1), from(0)),
        draw { c, p -> glRun(c) { glUnder(c, p) } })

    bfx("GLO_AURORA", "Wavy green and violet curtains hanging from the top edge, drifting sideways.",
        listOf(size("Height", 0.5f), amount("Brightness", 0.9f), n("rays", "Curtain detail", 12, 64, 34, plain), f("wave", "Waviness", 0f, 1f, 0.6f), speed("Drift", 0, 4, 1), seed(), from(1)),
        draw { c, p -> glRun(c) { glAurora(c, p) } })

    bfx("GLO_MOON", "Cool pale moonlight creeping down from the top edge, with soft shafts and shimmering motes.",
        listOf(size("Reach", 0.5f), amount("Brightness", 0.85f), f("pos", "Moon position", 0f, 1f, 0.7f, TrackHint.WIDTH), n("shafts", "Light shafts", 0, 6, 3, plain), speed("Shimmer", 0, 6, 1), seed(), from(1)),
        draw { c, p -> glRun(c) { glMoon(c, p) } })

    bfx("GLO_RING", "An energy ring just inside the edge: short bolts jump between two thin rings and orbit around the frame.",
        listOf(size("Bolt thickness", 0.4f), amount("Brightness", 0.9f), n("bolts", "Bolts", 3, 24, 10, plain), speed("Orbit", -4, 4, 1), f("gap", "Ring gap", 0f, 1f, 0.5f, TrackHint.WIDTH), seed(), f("jag", "Jaggedness", 0f, 2f, 1f), corners(), where()),
        draw { c, p -> glRun(c) { glRing(c, p) } })
}
