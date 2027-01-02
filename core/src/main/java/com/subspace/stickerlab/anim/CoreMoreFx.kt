package com.subspace.stickerlab.anim

import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** What the later settings of the first effects come down to; every default is the effect as it was. */
object CoreMore {
    /** Hue cycle: degrees around the color wheel at [t]. */
    fun hue(m: Effect, t: Float): Float =
        (if (m.i("way") == 1) m.p("range") * sin(TAU * m.i("speed") * t) else 360f * m.i("speed") * t) + m.p("offset")

    /** Strobe: how much of the flash is on (0..1), [n] flashes per loop. */
    fun flash(m: Effect, n: Int, t: Float): Float {
        val x = max(0f, cos(TAU * n * t)); val len = m.p("length")
        return when {
            m.i("flash") == 1 -> if (cos(TAU * n * t) > cos(PIF * 0.5f * len)) 1f else 0f
            len == 1f -> x * x * x * x
            else -> x.pow(4f / (len * len))
        }
    }

    /** Fisheye: how far it bulges at [t]. */
    fun bulge(m: Effect, t: Float): Float {
        val sp = m.i("speed")
        if (sp == 0) return m.p("amount")
        val p = 0.5f - 0.5f * cos(TAU * sp * t)
        return m.p("amount") * p + m.p("least") * (1f - p)
    }

    /** Twirl: degrees at [t]. */
    fun twist(m: Effect, t: Float): Float {
        val sp = m.i("speed")
        return if (sp == 0) m.p("angle") else m.p("angle") * sin(TAU * sp * t) + m.p("base")
    }

    /** The wave's shape (0 smooth, 1 zigzag, 2 sharp crests) at angle [a], -1..1. */
    fun crest(shape: Int, a: Float): Float = when (shape) {
        1 -> asin(sin(a).coerceIn(-1f, 1f)) * 0.63661977f
        2 -> 1f - 2f * abs(sin(a * 0.5f))
        else -> sin(a)
    }

    /** How free the wave is at (x, y) is `x * [0] + y * [1] + [2]`, 0..1: held at a side of [b], everything free without. */
    fun hold(fix: Int, b: RectF): FloatArray {
        val bw = max(1f, b.width()); val bh = max(1f, b.height())
        return when (fix) {
            1 -> floatArrayOf(1f / bw, 0f, -b.left / bw)
            2 -> floatArrayOf(-1f / bw, 0f, b.right / bw)
            3 -> floatArrayOf(0f, 1f / bh, -b.top / bh)
            4 -> floatArrayOf(0f, -1f / bh, b.bottom / bh)
            else -> floatArrayOf(0f, 0f, 1f)
        }
    }

    fun loose(hold: FloatArray, x: Float, y: Float): Float = (x * hold[0] + y * hold[1] + hold[2]).coerceIn(0f, 1f)

    /** The bands of the Rainbow effect, per "Colors". */
    fun rainbow(palette: Int): IntArray = when (palette) {
        1 -> intArrayOf(0xFFFFB3BA.toInt(), 0xFFFFDFBA.toInt(), 0xFFFFFFBA.toInt(), 0xFFBAFFC9.toInt(), 0xFFBAE1FF.toInt(), 0xFFE0BBFF.toInt(), 0xFFFFB3BA.toInt())
        2 -> intArrayOf(0xFFB80000.toInt(), 0xFFFF5A00.toInt(), 0xFFFFC400.toInt(), 0xFFFFF3A0.toInt(), 0xFFFF8A00.toInt(), 0xFFB80000.toInt())
        3 -> intArrayOf(0xFF001F6B.toInt(), 0xFF0066CC.toInt(), 0xFF00C2D1.toInt(), 0xFFB8FFF2.toInt(), 0xFF0091B5.toInt(), 0xFF001F6B.toInt())
        4 -> intArrayOf(0xFFFF00C8.toInt(), 0xFF00F0FF.toInt(), 0xFF39FF14.toInt(), 0xFFFFF200.toInt(), 0xFFFF00C8.toInt())
        5 -> intArrayOf(0xFFFF2A55.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF2A55.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF2A55.toInt())
        else -> RAINBOW
    }

    /** Vaporwave's other color sets (0, null = its own). */
    fun vapor(palette: Int): IntArray = when (palette) {
        1 -> intArrayOf(0xFF2A0A3C.toInt(), 0xFF8C1C5A.toInt(), 0xFFF0544F.toInt(), 0xFFFF9E44.toInt(), 0xFFFFE27A.toInt())
        2 -> intArrayOf(0xFF07333A.toInt(), 0xFF0F7C76.toInt(), 0xFF3CC9A5.toInt(), 0xFF9DF2C4.toInt(), 0xFFF2FFE6.toInt())
        3 -> intArrayOf(0xFF05051E.toInt(), 0xFF3A0CA3.toInt(), 0xFFF72585.toInt(), 0xFF4CC9F0.toInt(), 0xFFF8FF6B.toInt())
        4 -> intArrayOf(0xFF5B3A66.toInt(), 0xFFC06C84.toInt(), 0xFFF8A07E.toInt(), 0xFFFFD6A5.toInt(), 0xFFFFF5E4.toInt())
        else -> intArrayOf(0xFF2D0B59.toInt(), 0xFFB967FF.toInt(), 0xFFFF71CE.toInt(), 0xFF01CDFE.toInt(), 0xFF05FFA1.toInt())
    }

    /** A channel cut into [n] steps, more of them for the dark ([bias] < 0: darker) or the light parts. */
    fun steps(n: Int, bias: Float): IntArray = IntArray(256) { i ->
        val x = (i / 255f).pow(2f.pow(-bias * 1.5f))
        (Math.round(x * (n - 1)) * 255f / (n - 1)).roundToInt().coerceIn(0, 255)
    }

    /** Multiplies toward [color], as much as its alpha says. */
    fun tinting(color: Int): ColorMatrixColorFilter {
        val a = Color.alpha(color) / 255f
        fun ch(v: Int) = 1f + (v / 255f - 1f) * a
        return ColorMatrixColorFilter(ColorMatrix().apply { setScale(ch(Color.red(color)), ch(Color.green(color)), ch(Color.blue(color)), 1f) })
    }

    /** Brightness only, in [color]. */
    fun oneColor(color: Int): ColorMatrix {
        val r = Color.red(color) / 255f; val g = Color.green(color) / 255f; val b = Color.blue(color) / 255f
        return ColorMatrix(floatArrayOf(
            0.299f * r, 0.587f * r, 0.114f * r, 0f, 0f,
            0.299f * g, 0.587f * g, 0.114f * g, 0f, 0f,
            0.299f * b, 0.587f * b, 0.114f * b, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ))
    }

    /** One color channel (1 red, 2 green, 3 blue) as gray. */
    fun channel(by: Int): ColorMatrix {
        val row = FloatArray(5).also { it[(by - 1).coerceIn(0, 2)] = 1f }
        return ColorMatrix(row + row + row + floatArrayOf(0f, 0f, 0f, 1f, 0f))
    }

    /** More or less contrast, then blacks lifted like an old print. */
    fun faded(contrast: Float, fade: Float): ColorMatrix {
        val cm = ColorMatrices.contrastBrightness(contrast, 0f)
        cm.postConcat(ColorMatrices.scaleOffset(1f - 0.35f * fade, 70f * fade))
        return cm
    }

    /** The colors of [lut] through [cm] (a matrix that leaves the channels apart). */
    fun through(lut: IntArray, cm: ColorMatrix): IntArray {
        val a = cm.array
        fun ch(v: Int, row: Int) = (v * a[row * 6] + a[row * 5 + 4]).roundToInt().coerceIn(0, 255)
        return IntArray(lut.size) { i ->
            val v = lut[i]
            Color.argb(Color.alpha(v), ch(Color.red(v), 0), ch(Color.green(v), 1), ch(Color.blue(v), 2))
        }
    }
}

/** [layer] with its colors through [cm]. */
fun Effects.recolored(layer: Layer, cm: ColorMatrix): Layer {
    val s = tempSurface()
    val p = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(cm) }
    layer.draw(s.canvas, 0f, 0f, p)
    return s.finish()
}

/**
 * Later settings that are the effect as it was on a recolored picture, or with something drawn over
 * it: they hold for every kind of it and on the GPU too. Null = none of them is set.
 */
fun Effects.drawCoreMore(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out? {
    fun with(vararg kv: Pair<String, Float>) = m.copy(params = m.params + kv)
    return when (m.type) {
        EffectType.THRESHOLD -> if (m.i("by") != 0) drawEffect(with("by" to 0f), ctx.withLayer(recolored(ctx.layer, CoreMore.channel(m.i("by")))), c) else null
        EffectType.TOON, EffectType.OIL_PAINT, EffectType.LOW_RES -> when {
            m.p("sat") != 1f -> drawEffect(with("sat" to 1f), ctx.withLayer(recolored(ctx.layer, ColorMatrices.saturation(m.p("sat")))), c)
            m.type == EffectType.LOW_RES && m.p("lace") > 0f -> {
                val o = drawEffect(with("lace" to 0f), ctx, c)
                val row = max(1f, ctx.frame.height() / m.i("lines").coerceAtLeast(8))
                darkLines(c, row * 2f, 0.5f, m.p("lace") * 0.75f, false)
                o
            }
            else -> null
        }
        EffectType.JPEG -> {
            val grid = m.p("grid"); val dirt = m.p("dirt")
            if (grid <= 0f && dirt <= 0f) return null
            val o = drawEffect(with("grid" to 0f, "dirt" to 0f), ctx, c)
            val k = if (m.p("worse") > 0.5f) 0.15f + 0.85f * (0.5f - 0.5f * cos(TAU * ctx.t)) else 1f
            val block = 1.5f + m.p("amount") * k * 0.035f * ctx.unit
            if (dirt > 0f) {
                val p = Paint()
                p.shader = BitmapShader(Noise.tile(7, true), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
                    setLocalMatrix(android.graphics.Matrix().apply { setScale(max(1f, block / 4f), max(1f, block / 4f)) })
                }
                p.alpha = (dirt * 150f).roundToInt().coerceIn(0, 255)
                p.blendMode = BlendMode.SRC_ATOP
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            }
            if (grid > 0f) {
                // where the blocks end (as [Effects.blocks] lays them out)
                val cw = w / max(1, (w / block).roundToInt()).toFloat(); val ch = h / max(1, (h / block).roundToInt()).toFloat()
                darkLines(c, cw, (1f / cw).coerceIn(0.08f, 0.5f), grid * 0.6f, true)
                darkLines(c, ch, (1f / ch).coerceIn(0.08f, 0.5f), grid * 0.6f, false)
            }
            o
        }
        else -> null
    }
}

/** Dark lines over what is drawn already, one every [period] px, [share] of it wide. */
private fun Effects.darkLines(c: Canvas, period: Float, share: Float, a: Float, upright: Boolean) {
    val dark = Color.argb((a * 255f).roundToInt().coerceIn(0, 255), 0, 0, 0)
    val p = Paint()
    p.shader = LinearGradient(0f, 0f, if (upright) period else 0f, if (upright) 0f else period, intArrayOf(dark, dark, 0, 0), floatArrayOf(0f, share, share, 1f), Shader.TileMode.REPEAT)
    p.blendMode = BlendMode.SRC_ATOP
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
}

/** Posterize by brightness: every pixel keeps its hue and gets one of [n] brightnesses (drawn on the CPU). */
fun Effects.posterizeLight(ctx: EffectContext, c: Canvas, n: Int, bias: Float): Effects.Out {
    val tb = CoreMore.steps(n, bias)
    return pixelOp(ctx, c) { src, dst ->
        for (i in src.indices) {
            val v = src[i]; val a = Px.a(v)
            if (a == 0) continue
            val l = Px.lum(v)
            val q = tb[(l * 255f).roundToInt().coerceIn(0, 255)] / 255f
            // darker: all channels down; lighter: up toward white, so nothing is cut off
            dst[i] = if (q <= l) { val k = if (l <= 0f) 0f else q / l; Px.argb(a, (Px.r(v) * k).roundToInt(), (Px.g(v) * k).roundToInt(), (Px.b(v) * k).roundToInt()) }
            else { val k = (q - l) / max(0.001f, 1f - l); Px.argb(a, (Px.r(v) + (255 - Px.r(v)) * k).roundToInt(), (Px.g(v) + (255 - Px.g(v)) * k).roundToInt(), (Px.b(v) + (255 - Px.b(v)) * k).roundToInt()) }
        }
    }
}

/** How each channel moves for the split's other color pairs (red, green, blue). */
private val SPLITS = listOf(floatArrayOf(1f, 0f, -1f), floatArrayOf(1f, -1f, -1f), floatArrayOf(-1f, 1f, -1f), floatArrayOf(-1f, -1f, 1f))

fun Effects.colorSplit(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    var d = m.p("amount") * 0.04f * ctx.unit
    if (m.i("speed") > 0) d *= 0.6f + 0.6f * abs(jitter(ctx.t, m.i("speed"), 1.7f))
    if (d < 0.2f) return Effects.Out.NONE
    val k = SPLITS[m.i("colors").coerceIn(0, SPLITS.size - 1)]
    val lens = m.i("mode") == 1
    val ang = Math.toRadians(m.p("angle").toDouble())
    val dx = (d * cos(ang)).toFloat(); val dy = (d * sin(ang)).toFloat()
    val ctr = if (lens) anchorOr(ctx, m, ctx.center) else ctx.center
    val radial = if (lens) d / max(1f, ctx.radius) else 0f
    if (this is GpuEffects) GpuPixelOps.colorSplit(dx, dy, radial, ctr.x, ctr.y, k, w, h)?.let { drawShader(ctx.layer, it, c); return Effects.Out.DRAWN_NO_CLIP }
    return pixelOp(ctx, c, Effects.Out.DRAWN_NO_CLIP) { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            val ox = if (lens) (x - ctr.x) * radial else dx; val oy = if (lens) (y - ctr.y) * radial else dy
            val pr = Px.sample(src, w, h, x + 0.5f - ox * k[0], y + 0.5f - oy * k[0])
            val pg = Px.sample(src, w, h, x + 0.5f - ox * k[1], y + 0.5f - oy * k[1])
            val pb = Px.sample(src, w, h, x + 0.5f - ox * k[2], y + 0.5f - oy * k[2])
            val a = max(Px.a(pr), max(Px.a(pg), Px.a(pb)))
            if (a == 0) continue
            dst[y * w + x] = Px.argb(a, Px.r(pr) * Px.a(pr) / a, Px.g(pg) * Px.a(pg) / a, Px.b(pb) * Px.a(pb) / a)
        }
    }
}
