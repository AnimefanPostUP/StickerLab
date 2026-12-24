package com.subspace.stickerlab.art

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The math of one pixel. Colors are packed ARGB ints as [android.graphics.Bitmap.getPixels] gives
 * them (straight, not multiplied by alpha) unless a name says "premultiplied". Nothing here makes
 * objects: it runs for every pixel of every stroke.
 */
internal object ArtBlendMath {
    /**
     * The color [src] (its alpha is ignored) with coverage [sa] (0..1) on top of [dst]. [lock]: the
     * alpha of [dst] stays, only its color changes.
     */
    fun over(dst: Int, src: Int, sa: Float, mode: ArtBlend = ArtBlend.NORMAL, lock: Boolean = false): Int {
        if (sa <= 0f) return dst
        val da8 = dst ushr 24
        if (lock && da8 == 0) return dst
        val da = da8 / 255f
        var color = src
        // Where there is nothing below, a blend mode has nothing to blend with: the plain color shows
        if (mode != ArtBlend.NORMAL && da8 > 0) {
            val mixed = blend(mode, dst, src)
            color = if (lock) mixed else lerpRgb(src, mixed, da)
        }
        val oa = if (lock) da else sa + da * (1f - sa)
        // (sc·sa + dc·da·(1−sa)) / oa, written as a step from dc toward sc
        val k = if (lock) sa else sa / oa
        return (byte(oa * 255f) shl 24) or (lerpRgb(dst, color, k) and 0xFFFFFF)
    }

    /** [dst] with [share] (0..1) of its alpha taken away. */
    fun erase(dst: Int, share: Float): Int {
        val a = byte((dst ushr 24) * (1f - share))
        return if (a == 0) 0 else (a shl 24) or (dst and 0xFFFFFF)
    }

    /** From [a] to [b] by [t]; the alpha of the result is 0. */
    fun lerpRgb(a: Int, b: Int, t: Float): Int {
        val r = a shr 16 and 255; val g = a shr 8 and 255; val u = a and 255
        return (byte(r + ((b shr 16 and 255) - r) * t) shl 16) or
            (byte(g + ((b shr 8 and 255) - g) * t) shl 8) or byte(u + ((b and 255) - u) * t)
    }

    /** W3C "mixing" of the opaque colors [back] and [src] (alpha of both ignored, result has none). */
    fun blend(mode: ArtBlend, back: Int, src: Int): Int {
        if (mode == ArtBlend.NORMAL) return src and 0xFFFFFF
        val br = (back shr 16 and 255) / 255f; val bg = (back shr 8 and 255) / 255f; val bb = (back and 255) / 255f
        val sr = (src shr 16 and 255) / 255f; val sg = (src shr 8 and 255) / 255f; val sb = (src and 255) / 255f
        return when (mode) {
            ArtBlend.HUE -> withSaturation(sr, sg, sb, saturation(br, bg, bb), luminance(br, bg, bb))
            ArtBlend.SATURATION -> withSaturation(br, bg, bb, saturation(sr, sg, sb), luminance(br, bg, bb))
            ArtBlend.COLOR -> withLuminance(sr, sg, sb, luminance(br, bg, bb))
            ArtBlend.LUMINOSITY -> withLuminance(br, bg, bb, luminance(sr, sg, sb))
            else -> rgb(channel(mode, br, sr), channel(mode, bg, sg), channel(mode, bb, sb))
        }
    }

    /** One channel of the modes that treat the channels alone: [b] below, [s] on top, 0..1. */
    private fun channel(mode: ArtBlend, b: Float, s: Float): Float = when (mode) {
        ArtBlend.MULTIPLY -> b * s
        ArtBlend.SCREEN -> b + s - b * s
        ArtBlend.OVERLAY -> hardLight(s, b)
        ArtBlend.ADD -> min(1f, b + s)
        ArtBlend.SOFT_LIGHT -> if (s <= 0.5f) b - (1f - 2f * s) * b * (1f - b) else {
            val d = if (b <= 0.25f) ((16f * b - 12f) * b + 4f) * b else sqrt(b)
            b + (2f * s - 1f) * (d - b)
        }
        ArtBlend.HARD_LIGHT -> hardLight(b, s)
        ArtBlend.DARKEN -> min(b, s)
        ArtBlend.LIGHTEN -> max(b, s)
        ArtBlend.COLOR_DODGE -> if (b <= 0f) 0f else if (s >= 1f) 1f else min(1f, b / (1f - s))
        ArtBlend.COLOR_BURN -> if (b >= 1f) 1f else if (s <= 0f) 0f else 1f - min(1f, (1f - b) / s)
        ArtBlend.DIFFERENCE -> abs(b - s)
        ArtBlend.EXCLUSION -> b + s - 2f * b * s
        else -> s
    }

    private fun hardLight(b: Float, s: Float) = if (s <= 0.5f) b * 2f * s else { val k = 2f * s - 1f; b + k - b * k }

    private fun luminance(r: Float, g: Float, b: Float) = 0.3f * r + 0.59f * g + 0.11f * b
    private fun saturation(r: Float, g: Float, b: Float) = max(r, max(g, b)) - min(r, min(g, b))

    /** The color with saturation [s], then with luminance [l]. */
    private fun withSaturation(r: Float, g: Float, b: Float, s: Float, l: Float): Int {
        val low = min(r, min(g, b)); val range = max(r, max(g, b)) - low
        val k = if (range <= 0f) 0f else s / range
        return withLuminance((r - low) * k, (g - low) * k, (b - low) * k, l)
    }

    /** The color moved to luminance [l], pulled toward gray as far as it left 0..1. */
    private fun withLuminance(r: Float, g: Float, b: Float, l: Float): Int {
        val d = l - luminance(r, g, b)
        val low = min(r, min(g, b)) + d; val high = max(r, max(g, b)) + d
        var k = 1f
        if (low < 0f) k = min(k, l / (l - low))
        if (high > 1f) k = min(k, (1f - l) / (high - l))
        return rgb(l + (r + d - l) * k, l + (g + d - l) * k, l + (b + d - l) * k)
    }

    private fun rgb(r: Float, g: Float, b: Float) = (byte(r * 255f) shl 16) or (byte(g * 255f) shl 8) or byte(b * 255f)

    /** Rounded and kept within 0..255. */
    fun byte(v: Float): Int { val i = (v + 0.5f).toInt(); return if (i < 0) 0 else if (i > 255) 255 else i }

    /** Straight → premultiplied, still packed in one int. */
    fun premultiplied(c: Int): Int {
        val a = c ushr 24
        if (a == 255) return c
        if (a == 0) return 0
        return (a shl 24) or (((c shr 16 and 255) * a + 127) / 255 shl 16) or
            (((c shr 8 and 255) * a + 127) / 255 shl 8) or ((c and 255) * a + 127) / 255
    }

    /** Premultiplied channels (0..255) → straight packed color. */
    fun straight(a: Float, r: Float, g: Float, b: Float): Int {
        val ia = byte(a)
        if (ia == 0) return 0
        val k = 255f / a
        return (ia shl 24) or (byte(r * k) shl 16) or (byte(g * k) shl 8) or byte(b * k)
    }

    /** How far two colors are apart, 0..1: the largest difference of a premultiplied channel or alpha. */
    fun distance(a: Int, b: Int): Float {
        if (a == b) return 0f
        val p = premultiplied(a); val q = premultiplied(b)
        return max(
            max(abs((p ushr 24) - (q ushr 24)), abs((p shr 16 and 255) - (q shr 16 and 255))),
            max(abs((p shr 8 and 255) - (q shr 8 and 255)), abs((p and 255) - (q and 255))),
        ) / 255f
    }
}

/** Box blur of premultiplied pixels; three passes look like a Gaussian. Keeps its line buffers between runs. */
internal class ArtBlur {
    private var line = FloatArray(0)
    private var next = FloatArray(0)

    /** Blurs the [w] × [h] pixels of [px] in place by [radius] whole pixels; past the edge the edge goes on. */
    fun run(px: IntArray, w: Int, h: Int, radius: Int, passes: Int = 3) {
        if (radius < 1) return
        val need = max(w, h) * 4
        if (line.size < need) { line = FloatArray(need); next = FloatArray(need) }
        for (y in 0 until h) line(px, y * w, 1, w, radius, passes)
        for (x in 0 until w) line(px, x, w, h, radius, passes)
    }

    private fun line(px: IntArray, start: Int, step: Int, n: Int, radius: Int, passes: Int) {
        var i = start
        for (k in 0 until n) {
            val c = px[i]; i += step
            line[k * 4] = (c ushr 24).toFloat(); line[k * 4 + 1] = (c shr 16 and 255).toFloat()
            line[k * 4 + 2] = (c shr 8 and 255).toFloat(); line[k * 4 + 3] = (c and 255).toFloat()
        }
        repeat(passes) { for (ch in 0 until 4) box(ch, n, radius); val t = line; line = next; next = t }
        i = start
        for (k in 0 until n) {
            px[i] = (ArtBlendMath.byte(line[k * 4]) shl 24) or (ArtBlendMath.byte(line[k * 4 + 1]) shl 16) or
                (ArtBlendMath.byte(line[k * 4 + 2]) shl 8) or ArtBlendMath.byte(line[k * 4 + 3])
            i += step
        }
    }

    private fun box(ch: Int, n: Int, radius: Int) {
        val last = n - 1
        var sum = 0f
        for (k in -radius..radius) sum += line[k.coerceIn(0, last) * 4 + ch]
        val scale = 1f / (2 * radius + 1)
        for (k in 0 until n) {
            next[k * 4 + ch] = sum * scale
            sum += line[min(k + radius + 1, last) * 4 + ch] - line[max(k - radius, 0) * 4 + ch]
        }
    }

    companion object {
        /** The box radius whose three passes are as soft as a Gaussian reaching [radius] pixels. */
        fun boxFor(radius: Float): Int =
            if (radius < 0.5f) 0 else ((sqrt(radius * radius + 1f) - 1f) / 2f).let { max(1, (it + 0.5f).toInt()) }
    }
}
