package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.BoneSystem
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Weights as a colored picture of [n]² pixels: the bones' colors mixed by their shares, or ([heat]) how much of one channel.
 * Shown where [alpha] (the element's picture there; null = everywhere) is at least [least]. While painting only the cells
 * that changed are worked out again.
 */
class WeightPicture(private val res: Int, channels: List<String>, boneSystem: BoneSystem, private val heat: Int?, private val alpha: ByteArray?, private val least: Int, private val n: Int) {
    private val ch = channels.size
    private val cols = IntArray(res * res)
    private val out = IntArray(n * n)
    // mixed in linear light (blends stay bright instead of going muddy)
    private fun lin(v: Int) = (v / 255f).let { it * it }
    private val red = FloatArray(ch) { lin(Color.red(boneSystem.colorOf(channels[it]))) }
    private val green = FloatArray(ch) { lin(Color.green(boneSystem.colorOf(channels[it]))) }
    private val blue = FloatArray(ch) { lin(Color.blue(boneSystem.colorOf(channels[it]))) }
    private val hsv = FloatArray(3)
    // per pixel: the cell before it, and how far on to the next (0..256): cells blend into each other
    private val cell = IntArray(n) { at(it).toInt().coerceAtMost(max(0, res - 2)) }
    private val part = IntArray(n) { ((at(it) - cell[it]) * 256f).roundToInt() }
    private fun at(p: Int) = ((p + 0.5f) * res / n - 0.5f).coerceIn(0f, res - 1f)

    /** The picture of the shares [f]; only the cells [x0]..[x1] × [y0]..[y1] changed since the last one. */
    @Synchronized
    fun draw(f: FloatArray, x0: Int = 0, y0: Int = 0, x1: Int = res - 1, y1: Int = res - 1): Bitmap {
        for (cy in y0..y1) for (cx in x0..x1) cols[cy * res + cx] = color(f, (cy * res + cx) * ch)
        val pa = ((x0 - 1) * n / res).coerceIn(0, n - 1); val pb = ((x1 + 2) * n / res).coerceIn(0, n - 1)
        val qa = ((y0 - 1) * n / res).coerceIn(0, n - 1); val qb = ((y1 + 2) * n / res).coerceIn(0, n - 1)
        val dx = min(1, res - 1); val dy = dx * res
        for (y in qa..qb) for (x in pa..pb) {
            val a = if (alpha == null) 255 else alpha[y * n + x].toInt() and 255
            if (a < least) continue
            val i = cell[y] * res + cell[x]
            out[y * n + x] = (a shl 24) or lerp(lerp(cols[i], cols[i + dx], part[x]), lerp(cols[i + dy], cols[i + dy + dx], part[x]), part[y])
        }
        return Bitmap.createBitmap(out, n, n, Bitmap.Config.ARGB_8888)
    }

    /** From [a] to [b] by [t] of 256, the three colors at once. */
    private fun lerp(a: Int, b: Int, t: Int): Int {
        val rb = ((a and 0xFF00FF) * (256 - t) + (b and 0xFF00FF) * t) ushr 8 and 0xFF00FF
        val g = ((a and 0xFF00) * (256 - t) + (b and 0xFF00) * t) ushr 8 and 0xFF00
        return rb or g
    }

    /** 0xRRGGBB of the cell whose shares start at [base]. */
    private fun color(f: FloatArray, base: Int): Int {
        if (heat != null) {
            // gray = none, else blue (little) to red (much)
            val w = if (heat in 0 until ch) f[base + heat] else 0f
            if (w < 0.00001f) return 0x808080
            hsv[0] = 240f * (1f - w.coerceIn(0f, 1f)); hsv[1] = 1f; hsv[2] = 1f
            return Color.HSVToColor(hsv) and 0xFFFFFF
        }
        var r = 0f; var g = 0f; var b = 0f; var sum = 0f
        for (j in 0 until ch) {
            val w = f[base + j]
            if (w <= 0f) continue
            r += red[j] * w; g += green[j] * w; b += blue[j] * w; sum += w
        }
        if (sum <= 0f) return 0
        fun c(v: Float) = (sqrt((v / sum).coerceIn(0f, 1f)) * 255f).roundToInt()
        // at full strength; grays, like the body's, stay as they are, and a little color goes over into that without an edge
        Color.RGBToHSV(c(r), c(g), c(b), hsv)
        val t = (hsv[1] / 0.5f).coerceAtMost(1f).let { it * it * (3f - 2f * it) }
        hsv[1] += (1f - hsv[1]) * t; hsv[2] += (1f - hsv[2]) * t
        return Color.HSVToColor(hsv) and 0xFFFFFF
    }
}
