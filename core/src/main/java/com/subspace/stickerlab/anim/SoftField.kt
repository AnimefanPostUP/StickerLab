package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** What the smooth pictures of [ParticleShapes] and [TrailTextures] are made of: strengths and distances worked out for each pixel. */
internal object SoftField {
    const val TAU2 = (2.0 * PI).toFloat()

    /** 0 below [a], 1 above [b], smooth between (turned around where a > b). */
    fun sm(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3f - 2f * t) }
    /** A soft bump: 1 at 0, nearly nothing from 2 [w] on. */
    fun gl(d: Float, w: Float) = exp(-(d / w) * (d / w))
    /** Light that falls off: a bright core [w] wide with a wide faint halo. */
    fun light(d: Float, w: Float) = 0.75f * gl(d, w) + 0.45f * exp(-abs(d) / (w * 2.6f))
    fun fr(x: Float) = x - floor(x)
    fun ang(x: Float, y: Float) = atan2(y, x)

    private fun hash(x: Int, y: Int): Float { var h = x * 374761393 + y * 668265263; h = (h xor (h ushr 13)) * 1274126177; return ((h xor (h ushr 16)) and 0xFFFF) / 65535f }
    /** Smooth noise 0..1; in x it repeats after [per] units (0 = never). */
    fun noise(x: Float, y: Float, per: Int = 0): Float {
        val i = floor(x).toInt(); val j = floor(y).toInt(); val u = sm(0f, 1f, x - i); val v = sm(0f, 1f, y - j)
        val a = if (per > 0) Math.floorMod(i, per) else i; val b = if (per > 0) Math.floorMod(i + 1, per) else i + 1
        val p = hash(a, j) + (hash(b, j) - hash(a, j)) * u; val q = hash(a, j + 1) + (hash(b, j + 1) - hash(a, j + 1)) * u
        return p + (q - p) * v
    }
    /** Noise with ever finer details, 0..1. */
    fun cloud(x: Float, y: Float, per: Int = 0, parts: Int = 4): Float { var s = 0f; var a = 0.5f; var k = 1; for (o in 0 until parts) { s += a * noise(x * k, y * k + 17.3f * o, per * k); a *= 0.5f; k *= 2 }; return s / (1f - 2f * a) }
    /** Fine bright threads in the noise, 0..1. */
    fun threads(x: Float, y: Float, per: Int = 0) = (1f - abs(2f * cloud(x, y, per) - 1f) * 3.2f).coerceIn(0f, 1f)

    // distances to an outline: below 0 inside, 1 = the radius
    fun box(x: Float, y: Float, w: Float, h: Float, r: Float): Float { val a = abs(x) - w + r; val b = abs(y) - h + r; return hypot(max(a, 0f), max(b, 0f)) + min(max(a, b), 0f) - r }
    private fun fold(x: Float, y: Float, n: Int): Float { val s = TAU2 / n; val a = ang(x, y) + TAU2 / 4f; return abs(a - s * floor(a / s + 0.5f)) }
    fun gon(x: Float, y: Float, n: Int, r: Float): Float { val s = TAU2 / n; return hypot(x, y) * cos(s / 2f - fold(x, y, n)) - r * cos(s / 2f) }
    fun star(x: Float, y: Float, n: Int, ro: Float, ri: Float): Float {
        val f = fold(x, y, n); val l = hypot(x, y); val bx = ri * cos(TAU2 / 2f / n) - ro; val by = ri * sin(TAU2 / 2f / n)
        return ((l * cos(f) - ro) * by - l * sin(f) * bx) / hypot(bx, by)
    }

    /** [f] of -[e]..[e] in both directions as a white picture [px] wide. */
    fun picture(px: Int, e: Float, f: (Float, Float) -> Float): Bitmap {
        val o = IntArray(px * px)
        for (j in 0 until px) for (i in 0 until px) { val x = ((i + 0.5f) / px * 2f - 1f) * e; val y = ((j + 0.5f) / px * 2f - 1f) * e; o[j * px + i] = white(f(x, y) * sm(e, e - 0.07f, max(abs(x), abs(y)))) }
        return Bitmap.createBitmap(o, px, px, Bitmap.Config.ARGB_8888)
    }
    /** [f] along (0..1) and across (-1..1) a line as a white picture. */
    fun strip(w: Int, h: Int, f: (Float, Float) -> Float): Bitmap {
        val o = IntArray(w * h)
        for (j in 0 until h) for (i in 0 until w) { val v = (j + 0.5f) / h * 2f - 1f; o[j * w + i] = white(f((i + 0.5f) / w, v) * sm(1f, 0.86f, abs(v))) }
        return Bitmap.createBitmap(o, w, h, Bitmap.Config.ARGB_8888)
    }
    private fun white(a: Float) = ((a.coerceIn(0f, 1f) * 255f + 0.5f).toInt() shl 24) or 0xFFFFFF
}
