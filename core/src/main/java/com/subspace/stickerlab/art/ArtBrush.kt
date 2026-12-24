package com.subspace.stickerlab.art

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class ArtBrushMode(val label: String) {
    PAINT("Paint"), ERASE("Erase"), SMUDGE("Smudge"), BLUR("Blur"), SHARPEN("Sharpen")
}

enum class ArtTip(val label: String) {
    ROUND("Round"), FLAT("Flat"), SQUARE("Square"), SPLATTER("Splatter"), CHALK("Chalk"), BRISTLE("Bristle")
}

/** How a stroke looks. All values are plain, so a brush can be saved and changed setting by setting. */
@Serializable
data class ArtBrush(
    val name: String = "Brush",
    val mode: ArtBrushMode = ArtBrushMode.PAINT,
    val tip: ArtTip = ArtTip.ROUND,
    /** Diameter in pixels of the layer, 1..400. */
    val size: Float = 24f,
    /** 1 = a crisp edge, 0 = fades from the middle. */
    val hardness: Float = 0.9f,
    /** The most one stroke covers, however often it crosses itself. */
    val opacity: Float = 1f,
    /** How much of that every single dab adds. */
    val flow: Float = 1f,
    /** Distance between dabs as a share of the size. */
    val spacing: Float = 0.08f,
    /** Line smoothing. */
    val stabilize: Float = 0.2f,
    /** How much a light touch makes the line thinner. */
    val pressureSize: Float = 0f,
    /** How much a light touch makes the line paler. */
    val pressureOpacity: Float = 0f,
    /** Dabs land beside the line, by up to this share of the size. */
    val scatter: Float = 0f,
    /** Dabs are smaller at random. */
    val sizeJitter: Float = 0f,
    /** Turn of the tip in degrees, clockwise. */
    val angle: Float = 0f,
    /** The tip turns with the stroke ([angle] on top: 90 = held across it). */
    val angleFollows: Boolean = false,
    val angleJitter: Float = 0f,
    /** Height of the tip as a share of its width. */
    val roundness: Float = 1f,
    /** How much the paper shows through. */
    val grain: Float = 0f,
    /** Thin start (and end, as far as the smoothing still has line to draw when the finger lifts). */
    val taper: Float = 0f,
    /** How much color it picks up from below and carries along. */
    val wetness: Float = 0f,
    /** Smudge, blur, sharpen: how strong. */
    val strength: Float = 0.5f,
    /** Paint: how the finished stroke is combined with the layer. */
    val blend: ArtBlend = ArtBlend.NORMAL,
    /** Off: every pixel is either in or out, for pixel art. */
    val antialias: Boolean = true,
)

/** The brushes to start from. */
object ArtBrushes {
    val presets: List<ArtBrush> = listOf(
        ArtBrush("Pencil", size = 8f, hardness = 0.6f, opacity = 0.9f, flow = 0.6f, spacing = 0.1f, pressureSize = 0.3f, pressureOpacity = 0.6f, grain = 0.7f),
        ArtBrush("Ink pen", size = 10f, hardness = 1f, spacing = 0.05f, stabilize = 0.4f, pressureSize = 0.4f),
        ArtBrush("G-pen", size = 16f, hardness = 1f, spacing = 0.04f, stabilize = 0.45f, pressureSize = 0.9f, taper = 0.7f),
        ArtBrush("Marker", tip = ArtTip.FLAT, size = 36f, hardness = 0.95f, opacity = 0.85f, spacing = 0.02f, angle = -45f, roundness = 1f),
        ArtBrush("Highlighter", tip = ArtTip.SQUARE, size = 44f, hardness = 0.95f, opacity = 0.5f, spacing = 0.02f, roundness = 0.4f, angle = 90f, blend = ArtBlend.MULTIPLY),
        ArtBrush("Round brush", size = 40f, hardness = 0.75f, flow = 0.8f, pressureSize = 0.5f),
        ArtBrush("Soft airbrush", size = 120f, hardness = 0f, flow = 0.12f, stabilize = 0f, pressureOpacity = 0.5f),
        ArtBrush("Watercolor", size = 70f, hardness = 0.35f, opacity = 0.7f, flow = 0.5f, pressureSize = 0.4f, pressureOpacity = 0.3f, grain = 0.25f, wetness = 0.35f),
        ArtBrush("Oil", tip = ArtTip.BRISTLE, size = 56f, hardness = 0.85f, flow = 0.9f, spacing = 0.04f, pressureSize = 0.2f, angle = 90f, angleFollows = true, roundness = 0.35f, wetness = 0.2f),
        ArtBrush("Chalk", tip = ArtTip.CHALK, size = 34f, hardness = 0.7f, opacity = 0.95f, flow = 0.7f, pressureOpacity = 0.4f, angleJitter = 1f),
        ArtBrush("Spray", tip = ArtTip.SPLATTER, size = 130f, hardness = 0.8f, flow = 0.9f, spacing = 0.18f, stabilize = 0f, sizeJitter = 0.3f, angleJitter = 1f),
        ArtBrush("Flat brush", tip = ArtTip.FLAT, size = 48f, hardness = 0.9f, flow = 0.9f, spacing = 0.03f, pressureOpacity = 0.3f, angle = 90f, angleFollows = true),
        ArtBrush("Pixel", tip = ArtTip.SQUARE, size = 1f, hardness = 1f, spacing = 0.02f, stabilize = 0f, antialias = false),
        ArtBrush("Hard eraser", mode = ArtBrushMode.ERASE, size = 36f, hardness = 1f, spacing = 0.05f, stabilize = 0.1f),
        ArtBrush("Soft eraser", mode = ArtBrushMode.ERASE, size = 90f, hardness = 0f, flow = 0.3f, stabilize = 0.1f),
        ArtBrush("Finger smudge", mode = ArtBrushMode.SMUDGE, size = 48f, hardness = 0.5f, spacing = 0.04f, stabilize = 0.1f, strength = 0.88f),
        ArtBrush("Soft blend", mode = ArtBrushMode.SMUDGE, size = 90f, hardness = 0f, spacing = 0.05f, stabilize = 0.1f, strength = 0.6f),
        ArtBrush("Blur", mode = ArtBrushMode.BLUR, size = 70f, hardness = 0.2f, spacing = 0.12f, stabilize = 0f, strength = 0.5f),
        ArtBrush("Sharpen", mode = ArtBrushMode.SHARPEN, size = 70f, hardness = 0.2f, spacing = 0.25f, stabilize = 0f, strength = 0.4f),
    )

    fun byMode(mode: ArtBrushMode): List<ArtBrush> = presets.filter { it.mode == mode }
}

/** Repeatable random numbers without objects. */
internal class ArtRandom(seed: Int) {
    private var s = (seed * -0x61c88647) xor 0x5bd1e995 or 1
    /** 0 until 1. */
    fun next(): Float {
        s = s xor (s shl 13); s = s xor (s ushr 17); s = s xor (s shl 5)
        return (s ushr 8) / 16777216f
    }
}

/** The paper: a small tile of soft and fine noise that repeats, 0..1. It lies still under all strokes. */
internal object ArtPaper {
    private const val SIZE = 128
    private const val MASK = SIZE - 1
    private val grid: FloatArray by lazy { build() }

    fun tile(): FloatArray = grid
    fun index(x: Int, y: Int) = ((y and MASK) shl 7) or (x and MASK)

    private fun hash(x: Int, y: Int, k: Int): Float {
        var h = x * 374761393 + y * 668265263 + k * 1274126177
        h = (h xor (h ushr 13)) * 1103515245
        return ((h xor (h ushr 16)) and 0xFFFF) / 65535f
    }

    private fun soft(x: Int, y: Int, cell: Int): Float {
        val n = SIZE / cell
        val gx = x / cell; val gy = y / cell
        val fx = (x % cell) / cell.toFloat(); val fy = (y % cell) / cell.toFloat()
        val top = hash(gx, gy, cell) * (1 - fx) + hash((gx + 1) % n, gy, cell) * fx
        val low = hash(gx, (gy + 1) % n, cell) * (1 - fx) + hash((gx + 1) % n, (gy + 1) % n, cell) * fx
        return top * (1 - fy) + low * fy
    }

    private fun build() = FloatArray(SIZE * SIZE) { i ->
        val x = i and MASK; val y = i shr 7
        val v = soft(x, y, 4) * 0.45f + soft(x, y, 2) * 0.3f + hash(x, y, 1) * 0.25f
        val t = ((v - 0.25f) / 0.5f).coerceIn(0f, 1f)
        t * t * (3f - 2f * t)
    }
}

/**
 * Draws single dabs of a brush as coverage (0..1) into [cov]: the [w] × [h] pixels from [left] / [top],
 * row by row. Used again for every dab, so a stroke makes no garbage.
 */
internal class ArtDab(private val brush: ArtBrush, private val random: ArtRandom) {
    var cov = FloatArray(0); private set
    var left = 0; private set
    var top = 0; private set
    var w = 0; private set
    var h = 0; private set

    private val hard = brush.hardness.coerceIn(0f, 1f)
    private val round = brush.roundness.coerceIn(0.05f, 1f) * if (brush.tip == ArtTip.FLAT) 0.25f else 1f
    private val boxy = brush.tip == ArtTip.FLAT || brush.tip == ArtTip.SQUARE
    private val grain = brush.grain.coerceIn(0f, 1f)

    /** How strong each hair of a bristle tip paints; the same all along a stroke, which makes the streaks. */
    private val hairs = if (brush.tip != ArtTip.BRISTLE) null else FloatArray(HAIRS + 1) {
        val v = random.next(); if (v < 0.22f) 0.05f + v else 0.45f + 0.55f * random.next()
    }

    /** A dab of [size] pixels around [x] / [y], turned by [angle] (radians), kept to 0 until [maxW] / [maxH]. False = outside. */
    fun draw(x: Float, y: Float, size: Float, angle: Float, maxW: Int, maxH: Int): Boolean {
        var cx = x; var cy = y; var r = size / 2f
        if (!brush.antialias) {
            // On whole pixels, so that a tip of n pixels is n pixels everywhere
            val n = max(1, (size + 0.5f).toInt())
            r = n / 2f
            cx = if (n % 2 == 1) floor(x) + 0.5f else floor(x + 0.5f)
            cy = if (n % 2 == 1) floor(y) + 0.5f else floor(y + 0.5f)
        }
        val cs = cos(angle); val sn = sin(angle)
        val ex = (if (boxy) r * (abs(cs) + abs(sn) * round) else r) + 1f
        val ey = (if (boxy) r * (abs(sn) + abs(cs) * round) else r) + 1f
        left = max(0, floor(cx - ex).toInt()); top = max(0, floor(cy - ey).toInt())
        w = min(maxW, ceil(cx + ex).toInt()) - left; h = min(maxH, ceil(cy + ey).toInt()) - top
        if (w <= 0 || h <= 0) return false
        if (cov.size < w * h) cov = FloatArray(w * h * 5 / 4)
        when {
            brush.tip == ArtTip.SPLATTER -> splatter(cx, cy, r)
            boxy -> box(cx, cy, r, cs, sn)
            else -> ellipse(cx, cy, r, cs, sn)
        }
        if (grain > 0f || brush.tip == ArtTip.CHALK) texture()
        if (!brush.antialias) for (i in 0 until w * h) cov[i] = if (cov[i] >= 0.5f) 1f else 0f
        return true
    }

    /** From the middle (0) to the edge (1): full inside the hard part, then a soft slope. */
    private fun slope(d: Float): Float {
        if (d <= hard) return 1f
        if (d >= 1f) return 0f
        val t = (d - hard) / (1f - hard)
        return 1f - t * t * (3f - 2f * t)
    }

    private fun ellipse(cx: Float, cy: Float, r: Float, cs: Float, sn: Float) {
        val hairs = hairs
        val full = max(0f, r * hard - 1f)
        for (iy in 0 until h) {
            val dy = top + iy + 0.5f - cy
            var i = iy * w
            for (ix in 0 until w) {
                val dx = left + ix + 0.5f - cx
                val u = dx * cs + dy * sn; val v = (dy * cs - dx * sn) / round
                val d = sqrt(u * u + v * v)
                var c = 1f
                // The inside of a round tip needs no edge; a flattened one is closer to it than its units say
                if (d > full || round < 1f) {
                    // The distance to the edge in real pixels: units along the short axis are shorter
                    val edge = if (round == 1f || d == 0f) r - d else (r - d) * d / sqrt(u * u + v * v / (round * round))
                    // One pixel of anti-aliasing around the edge; a soft tip has faded out before it
                    c = if (edge <= -0.5f) 0f else min(1f, edge + 0.5f) * (if (hard < 1f) slope(d / max(r, 0.5f)) else 1f)
                }
                if (hairs != null && c > 0f) {
                    val at = ((u / r * 0.5f + 0.5f) * HAIRS).coerceIn(0f, HAIRS - 0.001f)
                    val k = at.toInt()
                    c *= hairs[k] + (hairs[k + 1] - hairs[k]) * (at - k)
                }
                cov[i++] = c
            }
        }
    }

    private fun box(cx: Float, cy: Float, r: Float, cs: Float, sn: Float) {
        val rv = r * round
        for (iy in 0 until h) {
            val dy = top + iy + 0.5f - cy
            var i = iy * w
            for (ix in 0 until w) {
                val dx = left + ix + 0.5f - cx
                val u = abs(dx * cs + dy * sn); val v = abs(dy * cs - dx * sn)
                val c = min(1f, r - u + 0.5f) * min(1f, max(0f, rv - v + 0.5f))
                cov[i++] = if (c <= 0f) 0f else if (hard < 1f) c * slope(max(u / max(r, 0.5f), v / max(rv, 0.5f))) else c
            }
        }
    }

    /** Drops of different sizes, thrown anew for every dab, more of them near the middle. */
    private fun splatter(cx: Float, cy: Float, r: Float) {
        java.util.Arrays.fill(cov, 0, w * h, 0f)
        repeat(DROPS) {
            val a = random.next() * 6.2831855f; val far = random.next(); val big = random.next()
            val dr = min(r, max(0.6f, r * (0.015f + 0.075f * big * big)))
            val x = cx + cos(a) * far * (r - dr); val y = cy + sin(a) * far * (r - dr)
            for (py in max(top, floor(y - dr - 1f).toInt()) until min(top + h, ceil(y + dr + 1f).toInt())) {
                for (px in max(left, floor(x - dr - 1f).toInt()) until min(left + w, ceil(x + dr + 1f).toInt())) {
                    val dx = px + 0.5f - x; val dy = py + 0.5f - y
                    val d = sqrt(dx * dx + dy * dy)
                    val c = (dr - d + 0.5f).coerceIn(0f, 1f) * if (hard < 1f) slope(d / max(dr + 0.5f, 1f)) else 1f
                    val i = (py - top) * w + px - left
                    if (c > cov[i]) cov[i] = c
                }
            }
        }
    }

    private fun texture() {
        val paper = ArtPaper.tile()
        val chalk = brush.tip == ArtTip.CHALK
        for (iy in 0 until h) {
            var i = iy * w
            for (ix in 0 until w) {
                var c = cov[i]
                if (c > 0f) {
                    val p = paper[ArtPaper.index(left + ix, top + iy)]
                    // Chalk only reaches the high spots of the paper, fewer of them toward its edge
                    if (chalk) c *= ((c * 1.25f - (1f - p)) * 3f).coerceIn(0f, 1f)
                    cov[i] = c * (1f - grain * (1f - p))
                }
                i++
            }
        }
    }

    private companion object {
        const val HAIRS = 40
        const val DROPS = 28
    }
}
