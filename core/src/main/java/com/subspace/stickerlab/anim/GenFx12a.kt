package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// Native (Rust) ports of the passes below: passes_11b.rs (keep the ids in step).
private const val NP_LENS_FRINGE = 409
private const val NP_UNDERWATER_VIEW = 410
private const val NP_ANAMORPHIC = 411
private const val NP_LCD_PRESS = 412

/*
 * The twelfth set, part one (29): screen space lights and lens & film effects (the Screen space
 * tab, [com.subspace.stickerlab.data.ScreenSpace]). Placed in what the camera shows ([scr]).
 * Part two (screen bars & frames): GenFx12b.kt. The helpers below are shared by both parts.
 */

// ---- helpers shared by the twelfth set ----------------------------------------------------------------

/** What the camera shows of the layer (layer pixels): screen effects are placed in it. */
fun Gx.scr(): RectF = ctx.view ?: frame

/** 0..1 as an alpha 0..255. */
fun ink(a: Float): Int = (a.coerceIn(0f, 1f) * 255f + 0.5f).toInt()

/** Each channel scaled ([r], [g], [b]) and [off] (0..255) added; alpha kept. */
fun scaleCm(r: Float, g: Float, b: Float, off: Float = 0f) = ColorMatrix(floatArrayOf(
    r, 0f, 0f, 0f, off,
    0f, g, 0f, 0f, off,
    0f, 0f, b, 0f, off,
    0f, 0f, 0f, 1f, 0f,
))

/** The picture moved toward its brightness in [col] by [k] ([gain]: how bright the tint is). */
fun tintMx(col: Int, k: Float, gain: Float = 1.2f): ColorMatrix {
    val ch = floatArrayOf(((col shr 16) and 0xFF) / 255f, ((col shr 8) and 0xFF) / 255f, (col and 0xFF) / 255f)
    val lw = floatArrayOf(0.299f, 0.587f, 0.114f)
    val a = FloatArray(20)
    for (row in 0..2) for (j in 0..2) a[row * 5 + j] = ch[row] * gain * k * lw[j] + (if (row == j) 1f - k else 0f)
    a[18] = 1f
    return ColorMatrix(a)
}

/** [p] reset with a radial gradient. */
fun radGrad(p: Paint, x: Float, y: Float, rad: Float, colors: IntArray, stops: FloatArray? = null): Paint {
    p.reset(); p.isAntiAlias = true
    p.shader = RadialGradient(x, y, max(1f, rad), colors, stops, Shader.TileMode.CLAMP)
    return p
}

/** [p] reset with a linear gradient. */
fun linGrad(p: Paint, x0: Float, y0: Float, x1: Float, y1: Float, colors: IntArray, stops: FloatArray? = null): Paint {
    p.reset(); p.isAntiAlias = true
    p.shader = LinearGradient(x0, y0, x1, y1, colors, stops, Shader.TileMode.CLAMP)
    return p
}

/** Text with its middle at [y], aligned by [align] at [x], with a drop [shadow] (alpha 0 = none); returns its width. */
fun Gx.lbl(
    c: Canvas, p: Paint, s: String, x: Float, y: Float, size: Float, color: Int,
    align: Paint.Align = Paint.Align.LEFT, mono: Boolean = true, bold: Boolean = true, shadow: Int = 0x99000000.toInt(),
): Float {
    if (s.isEmpty() || size < 1f) return 0f
    p.reset(); p.isAntiAlias = true; p.textSize = size; p.textAlign = align
    p.typeface = Typeface.create(if (mono) Typeface.MONOSPACE else Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    val base = y - (p.ascent() + p.descent()) / 2f
    if (A(shadow) > 0) { p.color = shadow; c.drawText(s, x + size * 0.07f, base + size * 0.07f, p) }
    p.color = color; c.drawText(s, x, base, p)
    return p.measureText(s)
}

/** [outer] with a rounded hole [hole] (radius [rad]): a frame to fill. */
fun frameHole(outer: RectF, hole: RectF, rad: Float): Path = Path().apply {
    fillType = Path.FillType.EVEN_ODD
    addRect(outer.left - 2f, outer.top - 2f, outer.right + 2f, outer.bottom + 2f, Path.Direction.CW)
    addRoundRect(hole, rad, rad, Path.Direction.CW)
}

/** A light pool: [p] reset to paint [col] over the element only (lights what is there, not the empty screen). */
private fun Gx.lightOn(c: Canvas, p: Paint, r: RectF, x: Float, y: Float, rad: Float, col: Int, a: Float) {
    if (a <= 0.003f) return
    radGrad(p, x, y, rad, intArrayOf(withA(col, ink(a)), withA(col, 0)))
    p.blendMode = BlendMode.SRC_ATOP
    c.drawRect(r, p)
    p.shader = null
}

fun GenReg.twelfthFxA() {
    val L = EffectGroup.LIGHT
    val F = EffectGroup.FILTER

    // ---- screen lights ----------------------------------------------------------------------------------
    fx(
        EffectType.LASER_SHOW, "Laser show", L,
        "Thin laser beams fan out from the edge of the screen and sweep through the air, flickering to the beat.",
        listOf(
            amount(def = 0.8f), n("count", "Beams", 2, 24, 10, TrackHint.PLAIN), ch("from", "From", 0, "Bottom", "Top", "Corners"),
            b("rainbow", "Rainbow", true), speed("Sweeps / loop", 1, 8, 2), seed(), lineW(), lineSoft(), f("fan", "Fan width", 0.2f, 2f, 1f, TrackHint.WIDTH),
        ),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val r = scr(); val nb = i("count"); val from = i("from"); val lc = col("color"); val rb = p("rainbow") > 0.5f
            val len = hypot(r.width(), r.height()) * 1.3f; val lw = max(1f, u * 0.0035f)
            for (k in 0 until nb) {
                val left = k % 2 == 0
                val ox = if (from == 2) (if (left) r.left else r.right) else r.centerX()
                val oy = if (from == 1) r.top else r.bottom
                val base = when (from) { 0 -> -90f; 1 -> 90f; else -> if (left) -40f else -140f }
                val f = if (from == 2) (k / 2 + 0.5f) / ((nb + 1) / 2) else (k + 0.5f) / nb
                val spread = (if (from == 2) 35f else 65f) * p("fan")
                val deg = base + (f - 0.5f) * 2f * spread * (0.7f + 0.3f * osc(n, 0.25f)) + 14f * osc(n, hash(k, 1))
                val a = deg * PIF / 180f
                val ex = ox + cos(a) * len; val ey = oy + sin(a) * len
                val cc = if (rb) fromHsv(fr(f + t), 0.9f, 1f) else lc
                val fl = amt * (0.75f + 0.25f * osc(n * 4, hash(k, 2)))
                stroke(p, withA(cc, ink(fl * 0.22f)), lw * 7f); c.drawLine(ox, oy, ex, ey, p)
                stroke(p, withA(cc, ink(fl)), lw); c.drawLine(ox, oy, ex, ey, p)
                radGrad(p, ox, oy, lw * 10f, intArrayOf(withA(-1, ink(fl)), withA(cc, ink(fl * 0.6f)), withA(cc, 0)))
                c.drawCircle(ox, oy, lw * 10f, p)
            }
            true
        },
        colors = listOf(col("color", "Laser", 0xFF39FF6A)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.TV_GLOW, "TV glow", L,
        "Watching TV in a dark room: a cool, flickering glow that changes color with every cut.",
        listOf(amount("Darkness", 0.6f), f("flicker", "Flicker", 0f, 1f, 0.5f), speed("Cuts / loop", 1, 16, 6), seed(), f("hue", "Color range", 0f, 1f, 0.5f), ch("from", "Glow from", 0, "Below", "Above", "Left", "Right")),
        draw { c, p ->
            val r = scr(); val st = step(n)
            val lc = fromHsv(0.5f + (hash(st, 1) - 0.5f) * p("hue"), 0.2f + 0.4f * hash(st, 2), 1f)
            val lev = (0.7f + 0.3f * hash(st, 3)) * (1f - p("flicker") * 0.3f * (0.5f + 0.5f * tnoise(24, hash(st, 4))))
            val dark = 1f - amt * 0.8f; val lit = (1f - dark) * lev
            lay(c, p, cm = scaleCm(dark + lit * rf(lc), dark + lit * gf(lc), dark + lit * bf(lc)))
            when (i("from")) {
                1 -> lightOn(c, p, r, r.centerX(), r.top - r.height() * 0.1f, r.height() * 0.9f, lc, 0.35f * amt * lev)
                2 -> lightOn(c, p, r, r.left - r.width() * 0.1f, r.centerY(), r.width() * 0.9f, lc, 0.35f * amt * lev)
                3 -> lightOn(c, p, r, r.right + r.width() * 0.1f, r.centerY(), r.width() * 0.9f, lc, 0.35f * amt * lev)
                else -> lightOn(c, p, r, r.centerX(), r.bottom + r.height() * 0.1f, r.height() * 0.9f, lc, 0.35f * amt * lev)
            }
            true
        },
        clip = false,
    )
    fx(
        EffectType.CAR_HEADLIGHTS, "Passing car", L,
        "Night: a car drives past, its two headlights sweeping across the screen and lighting up the scene.",
        listOf(amount("Darkness", 0.6f), size("Light size", 0.5f), b("glare", "Lens glare", true), speed("Cars / loop", 1, 6, 1), ch("way", "Drives", 0, "Left to right", "Right to left"), f("road", "Light height", 0f, 1f, 0.62f, TrackHint.HEIGHT).down()),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val lc = col("color"); val dark = 1f - amt * 0.8f
            val x = lerp(r.left - r.width() * 0.6f, r.right + r.width() * 0.6f, if (i("way") == 1) 1f - q else q)
            val near = 1f - cl(abs(x - r.centerX()) / (r.width() * 0.9f))
            val lit = (1f - dark) * near * 1.2f
            lay(c, p, cm = scaleCm(dark * 0.8f + lit * rf(lc), dark * 0.85f + lit * gf(lc), dark + lit * bf(lc)))
            val y = r.top + r.height() * p("road"); val s = (0.12f + p("size") * 0.3f) * r.height()
            radGrad(p, x, y, s * 2.4f, intArrayOf(withA(lc, ink(0.45f * near)), withA(lc, 0)))
            p.blendMode = BlendMode.PLUS; c.drawRect(r, p)
            for (j in 0..1) {
                val lx = x + (j - 0.5f) * s * 0.9f
                radGrad(p, lx, y, s * 0.35f, intArrayOf(-1, withA(lc, 170), withA(lc, 0)), floatArrayOf(0f, 0.2f, 1f))
                p.blendMode = BlendMode.PLUS; c.drawCircle(lx, y, s * 0.35f, p)
                if (p("glare") > 0.5f) {
                    linGrad(p, lx - s * 3f, y, lx + s * 3f, y, intArrayOf(withA(lc, 0), withA(lc, ink(0.5f * (0.3f + near))), withA(lc, 0)))
                    p.blendMode = BlendMode.PLUS; c.drawRect(lx - s * 3f, y - s * 0.025f, lx + s * 3f, y + s * 0.025f, p)
                }
            }
            p.shader = null; true
        },
        colors = listOf(col("color", "Headlights", 0xFFFFF1D0)), clip = false,
    )
    fx(
        EffectType.LIGHTHOUSE, "Lighthouse", L,
        "A far lighthouse lamp turns: its beam sweeps across the screen and flashes bright when it faces you.",
        listOf(
            amount(def = 0.8f), size("Beam width", 0.4f), f("x", "Lamp across", 0f, 1f, 0.75f), f("y", "Lamp height", 0f, 1f, 0.35f).down(),
            speed("Turns / loop", 1, 6, 1), n("beams", "Beams", 1, 4, 1, TrackHint.PLAIN),
        ),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val r = scr(); val lc = col("color")
            val lx = r.left + p("x") * r.width(); val ly = r.top + p("y") * r.height()
            val beams = i("beams")
            for (j in 0 until beams) {
                val ph = TAU * sp * t + TAU * j / beams; val face = cos(ph); val side = sin(ph)
                val len = r.width() * 1.6f * max(0.12f, abs(side)); val dir = if (side >= 0f) 1f else -1f
                val hw = (0.05f + p("size") * 0.18f) * r.height()
                val tip = lx + dir * len; val a = amt * (if (face > -0.2f) 1f else 0.45f)
                val wedge = Path().apply {
                    moveTo(lx, ly - hw * 0.08f); lineTo(tip, ly - hw); lineTo(tip, ly + hw); lineTo(lx, ly + hw * 0.08f); close()
                }
                linGrad(p, lx, ly, tip, ly, intArrayOf(withA(lc, ink(a * 0.7f)), withA(lc, 0)))
                c.drawPath(wedge, p)
                radGrad(p, lx, ly, hw * 0.7f, intArrayOf(withA(-1, ink(amt)), withA(lc, ink(amt * 0.6f)), withA(lc, 0)))
                c.drawCircle(lx, ly, hw * 0.7f, p)
                val fl = max(0f, face).pow(30f) * amt
                if (fl > 0.01f) {
                    radGrad(p, lx, ly, r.width() * 1.2f, intArrayOf(withA(-1, ink(fl * 0.9f)), withA(lc, ink(fl * 0.4f)), withA(lc, 0)))
                    c.drawRect(r, p)
                }
            }
            p.shader = null; true
        },
        colors = listOf(col("color", "Light", 0xFFFFF4C8)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.PRISM_LIGHT, "Prism rainbow", L,
        "A band of rainbow light thrown across the screen by a prism, drifting and shimmering.",
        listOf(amount(def = 0.55f), ang(def = -35f), size("Band width", 0.4f), b("second", "Second band", true), speed("Drifts", 0, 4, 1), b("reverse", "Colors reversed", false), f("gap", "Band distance", 0.5f, 5f, 2.2f, TrackHint.WIDTH)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val r = scr(); val bw = (0.08f + p("size") * 0.3f) * min(r.width(), r.height())
            val shift = if (sp == 0) 0f else osc(n) * r.width() * 0.12f
            val d = hypot(r.width(), r.height())
            val spec = intArrayOf(0xFFFF2A2A.toInt(), 0xFFFF9A1F.toInt(), 0xFFFFF03A.toInt(), 0xFF3DFF5A.toInt(), 0xFF2AD9FF.toInt(), 0xFF3A5BFF.toInt(), 0xFFB03AFF.toInt())
            if (p("reverse") > 0.5f) spec.reverse()
            c.save(); c.rotate(p("angle"), r.centerX(), r.centerY()); c.translate(shift, 0f)
            for (j in 0 until (if (p("second") > 0.5f) 2 else 1)) {
                val a = amt * (0.85f + 0.15f * osc(n * 2, 0.3f + j * 0.5f)) * (if (j == 0) 1f else 0.45f)
                val w0 = bw * (if (j == 0) 1f else 0.6f); val x0 = r.centerX() + j * bw * p("gap") - w0 / 2f
                val cols = IntArray(spec.size + 2); cols[0] = 0
                for (k in spec.indices) cols[k + 1] = withA(spec[k], ink(a * 0.6f))
                cols[cols.size - 1] = 0
                linGrad(p, x0, 0f, x0 + w0, 0f, cols)
                c.drawRect(x0, r.centerY() - d, x0 + w0, r.centerY() + d, p)
            }
            c.restore(); p.shader = null; true
        },
        blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.STAGE_WASH, "Stage wash", L,
        "Colored stage lights shine down from above through haze and pool on the floor, changing color with the beat.",
        listOf(
            amount(def = 0.7f), n("count", "Lights", 2, 8, 4, TrackHint.PLAIN), b("haze", "Haze", true), b("pools", "Floor pools", true),
            speed("Color changes", 1, 16, 4), seed(), ch("colors", "Colors", 0, "Changing", "One color"), b("below", "Lit from below", false),
        ),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val r = scr(); val nl = i("count"); val st = step(n); val q = fr(n * t)
            val lev = amt * (1f + 0.4f * (1f - q).pow(4))
            val hz = if (p("haze") > 0.5f) 0.45f else 0.2f
            val one = i("colors") == 1
            c.save()
            if (p("below") > 0.5f) c.scale(1f, -1f, r.centerX(), r.centerY())
            for (k in 0 until nl) {
                val x = r.left + r.width() * (k + 0.5f) / nl
                val tw = r.width() * 0.025f; val bw = r.width() / nl * 0.85f
                val cc = if (one) col("color") else fromHsv(hash(k, st, 1), 0.85f, 1f)
                val cone = Path().apply { moveTo(x - tw, r.top); lineTo(x + tw, r.top); lineTo(x + bw, r.bottom); lineTo(x - bw, r.bottom); close() }
                linGrad(p, 0f, r.top, 0f, r.bottom, intArrayOf(withA(cc, ink(lev * hz)), withA(cc, ink(lev * hz * 0.25f))))
                c.drawPath(cone, p)
                if (p("pools") > 0.5f) {
                    radGrad(p, x, r.bottom, bw, intArrayOf(withA(cc, ink(lev * 0.4f)), withA(cc, 0)))
                    c.drawOval(x - bw, r.bottom - bw * 0.3f, x + bw, r.bottom + bw * 0.3f, p)
                }
                radGrad(p, x, r.top, tw * 3f, intArrayOf(withA(-1, ink(lev)), withA(cc, 0)))
                c.drawCircle(x, r.top, tw * 3f, p)
            }
            c.restore(); p.shader = null; true
        },
        colors = listOf(col("color", "Light", 0xFF4F8CFF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.NIGHT_DRIVE, "Night drive", L,
        "Riding through the city at night: dim blue light, and bands of street light sliding over the scene one after another.",
        listOf(amount("Darkness", 0.6f), ang(def = -20f), size("Band width", 0.4f), speed("Lights / loop", 1, 16, 5), ch("way", "Lights move", 0, "Forward", "Backward")),
        draw { c, p ->
            val r = scr(); val lc = col("color"); val q = fr(n * t).let { if (i("way") == 1) 1f - it else it }; val dark = 1f - amt * 0.75f
            val pass0 = sin(PIF * q).let { it * it }; val lit = (1f - dark) * pass0 * 0.8f
            lay(c, p, cm = scaleCm(dark * 0.7f + lit * rf(lc), dark * 0.82f + lit * gf(lc), dark + lit * bf(lc)))
            val bw = (0.08f + p("size") * 0.4f) * r.width(); val d = hypot(r.width(), r.height())
            c.save(); c.rotate(p("angle"), r.centerX(), r.centerY())
            val x = lerp(r.centerX() - d * 0.5f - bw, r.centerX() + d * 0.5f + bw, q)
            linGrad(p, x - bw, 0f, x + bw, 0f, intArrayOf(withA(lc, 0), withA(lc, ink(0.55f * amt + 0.1f)), withA(lc, 0)))
            p.blendMode = BlendMode.SRC_ATOP
            c.drawRect(x - bw, r.centerY() - d, x + bw, r.centerY() + d, p)
            c.restore(); p.shader = null; true
        },
        colors = listOf(col("color", "Street light", 0xFFFFA640)), clip = false,
    )
    fx(
        EffectType.RED_ALERT, "Red alert", L,
        "Alarm! The scene pulses red under a spinning warning beacon, with hazard stripes along the edges.",
        listOf(amount(def = 0.7f), b("beacon", "Spinning beacon", true), b("stripes", "Hazard stripes", true), speed("Pulses / loop", 1, 8, 2), f("bar", "Stripe height", 0.5f, 3f, 1f, TrackHint.WIDTH)),
        draw { c, p ->
            val r = scr(); val lc = col("color"); val k = amt * (0.35f + 0.65f * pulse(n))
            lay(c, p, cm = tintMx(lc, k * 0.85f))
            if (p("beacon") > 0.5f) {
                c.save(); c.rotate(360f * n * t, r.centerX(), r.top)
                p.reset(); p.isAntiAlias = true
                p.shader = SweepGradient(r.centerX(), r.top, intArrayOf(withA(lc, 0), withA(lc, ink(amt * 0.5f)), withA(lc, 0), withA(lc, 0), withA(lc, ink(amt * 0.5f)), withA(lc, 0)), null)
                p.blendMode = BlendMode.PLUS
                val d = hypot(r.width(), r.height())
                c.drawCircle(r.centerX(), r.top, d, p)
                c.restore(); p.shader = null
            }
            if (p("stripes") > 0.5f) {
                val bh = r.height() * 0.045f * p("bar"); val sw = bh * 1.4f; val off = fr(n * t) * sw * 2f
                for (edge in 0..1) {
                    val y0 = if (edge == 0) r.top else r.bottom - bh
                    c.save(); c.clipRect(r.left, y0, r.right, y0 + bh)
                    fill(p, 0xFF141414.toInt()); c.drawRect(r.left, y0, r.right, y0 + bh, p)
                    fill(p, withA(lc, 230))
                    var x = r.left - sw * 2f + off
                    while (x < r.right + sw) {
                        val path = Path().apply { moveTo(x, y0 + bh); lineTo(x + sw, y0 + bh); lineTo(x + sw * 2f, y0); lineTo(x + sw, y0); close() }
                        c.drawPath(path, p); x += sw * 2f
                    }
                    c.restore()
                }
            }
            true
        },
        colors = listOf(col("color", "Alarm", 0xFFFF2020)), clip = false,
    )
    fx(
        EffectType.MIRROR_BALL, "Mirror ball", L,
        "Hundreds of little light specks from a turning mirror ball glide across the screen.",
        listOf(
            amount(def = 0.8f), n("count", "Specks", 20, 400, 160, TrackHint.PLAIN), size("Speck size", 0.3f), b("rainbow", "Colored", false),
            speed("Turns / loop", 1, 4, 1), seed(), ch("shape", "Specks", 0, "Round", "Square", "Star"),
        ),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val r = scr(); val s0 = (0.002f + p("size") * 0.008f) * u; val lc = col("color"); val rb = p("rainbow") > 0.5f
            val shape = i("shape"); val bit = Path()
            for (k in 0 until i("count")) {
                val lon = hash(k, 1) * TAU + TAU * sp * t; val lat = (hash(k, 2) - 0.5f) * PIF * 0.9f
                val z = cos(lat) * cos(lon); if (z < 0.05f) continue
                val x = r.centerX() + cos(lat) * sin(lon) * r.width() * 0.75f; val y = r.centerY() + sin(lat) * r.height() * 0.75f
                val rr = s0 * (0.6f + 0.8f * hash(k, 3)) * (0.5f + z)
                val a = amt * sm(0.05f, 0.4f, z) * (0.7f + 0.3f * osc(3, hash(k, 5)))
                val cc = if (rb) fromHsv(hash(k, 4), 0.6f, 1f) else lc
                fill(p, withA(cc, ink(a * 0.25f))); c.drawCircle(x, y, rr * 2.5f, p)
                fill(p, withA(cc, ink(a)))
                when (shape) {
                    1 -> c.drawRect(x - rr, y - rr, x + rr, y + rr, p)
                    2 -> { star(bit, x, y, rr * 1.8f, 4, 0.3f); c.drawPath(bit, p) }
                    else -> c.drawCircle(x, y, rr, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFFFFFFFF)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.FIREWORK_GLOW, "Fireworks light", L,
        "Fireworks go off out of sight: the night scene is lit in bursts of colored light that fade away.",
        listOf(amount("Night", 0.6f), f("light", "Flash strength", 0f, 1f, 0.8f), speed("Bursts / loop", 1, 8, 3), seed(), ch("colors", "Colors", 0, "Many", "One color")),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val cyc = floor(n * t).toInt() % n
            val hc = if (i("colors") == 1) col("color") else fromHsv(hash(cyc, 1), 0.75f, 1f); val e = exp(-q * 6f) * p("light") * sm(0f, 0.02f, q)
            val dark = 1f - amt * 0.7f
            lay(c, p, cm = scaleCm(dark * 0.8f + e * rf(hc) * 1.1f, dark * 0.85f + e * gf(hc) * 1.1f, dark + e * bf(hc) * 1.1f))
            val bx = r.left + (0.2f + 0.6f * hash(cyc, 2)) * r.width()
            lightOn(c, p, r, bx, r.top, r.height() * 1.1f, hc, e * 0.5f)
            true
        },
        colors = listOf(col("color", "Burst", 0xFFFF6AD5)), clip = false,
    )
    fx(
        EffectType.SWINGING_LAMP, "Swinging lamp", L,
        "A bare lamp swings on its cord above, its pool of light swaying back and forth in the dark.",
        listOf(amount("Darkness", 0.85f), size("Light pool", 0.5f), f("swing", "Swing", 0f, 1f, 0.5f), b("lamp", "Show the lamp", true), speed("Swings / loop", 1, 6, 1), lineW(), lineSoft(), f("cord", "Cord length", 0.2f, 0.8f, 0.4f, TrackHint.HEIGHT)),
        draw { c, p ->
            val r = scr(); val lc = col("color")
            val ang = p("swing") * 35f * osc(n); val a = ang * PIF / 180f
            val px0 = r.centerX(); val py0 = r.top - r.height() * 0.15f
            val bx = px0 + sin(a) * r.height() * p("cord"); val by = py0 + cos(a) * r.height() * p("cord")
            val poolX = px0 + sin(a) * r.height() * 1.1f; val poolY = r.top + r.height() * 0.62f
            val pr = (0.25f + p("size") * 0.5f) * max(r.width(), r.height())
            radGrad(p, poolX, poolY, pr, intArrayOf(withA(lc, 50), withA(lc, 0), 0, withA(0xFF000000.toInt(), ink(amt))), floatArrayOf(0f, 0.35f, 0.45f, 1f))
            c.drawRect(r, p); p.shader = null
            if (p("lamp") > 0.5f) {
                val s = r.height() * 0.06f
                stroke(p, 0xFF1A1A1A.toInt(), max(1f, u * 0.003f)); c.drawLine(px0, py0, bx, by, p)
                c.save(); c.rotate(-ang, bx, by)
                radGrad(p, bx, by + s * 0.7f, s * 2.5f, intArrayOf(withA(-1, 230), withA(lc, 120), withA(lc, 0)))
                c.drawCircle(bx, by + s * 0.7f, s * 2.5f, p)
                fill(p, 0xFF2A2A2A.toInt())
                c.drawPath(Path().apply { moveTo(bx - s * 0.25f, by); lineTo(bx + s * 0.25f, by); lineTo(bx + s * 1.1f, by + s * 0.65f); lineTo(bx - s * 1.1f, by + s * 0.65f); close() }, p)
                fill(p, 0xFFFFFBEA.toInt()); c.drawCircle(bx, by + s * 0.75f, s * 0.32f, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFFFFD58A)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.FLASHLIGHT, "Flashlight", L,
        "Pitch dark, but for a shaky flashlight beam searching around the screen.",
        listOf(
            amount("Darkness", 0.92f), size("Beam size", 0.4f), f("shake", "Hand shake", 0f, 1f, 0.4f),
            b("follow", "Search around the element", false), speed("Searches / loop", 1, 4, 1), seed(), ch("path", "Moves", 0, "Searching", "In circles", "Side to side"),
        ),
        draw { c, p ->
            val r = scr(); val lc = col("color")
            val ox = if (p("follow") > 0.5f) cx else r.centerX(); val oy = if (p("follow") > 0.5f) cy else r.centerY()
            val sh = p("shake") * u * 0.012f
            val path = i("path")
            val x = ox + r.width() * 0.28f * sin(TAU * (n * t + hash(0, 1))) + sh * tnoise(9, 0.3f)
            val y = oy + r.height() * when (path) {
                1 -> 0.25f * cos(TAU * (n * t + hash(0, 1)))
                2 -> 0f
                else -> 0.2f * sin(TAU * (2 * n * t + hash(0, 2)))
            } + sh * tnoise(11, 0.7f)
            val br = (0.12f + p("size") * 0.3f) * min(r.width(), r.height())
            val dk = ink(amt)
            radGrad(
                p, x, y, br,
                intArrayOf(withA(lc, 60), withA(lc, 20), withA(lc, 35), 0, withA(0xFF000000.toInt(), dk * 3 / 5), withA(0xFF000000.toInt(), dk)),
                floatArrayOf(0f, 0.5f, 0.7f, 0.76f, 0.9f, 1f),
            )
            c.drawRect(r, p); p.shader = null; true
        },
        colors = listOf(col("color", "Beam", 0xFFFFF2C8)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.SUNRISE, "Sunrise", L,
        "Night turns into day: the blue dark warms up as the sun rises from below, then it sets again.",
        listOf(amount(def = 0.8f), b("sun", "Sun glow", true), speed("Days / loop", 1, 4, 1), f("x", "Sun across", 0f, 1f, 0.5f), f("size", "Glow size", 0.2f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("night", "Night stays", 0f, 1f, 0f, TrackHint.OPACITY)),
        draw { c, p ->
            val r = scr(); val d = pulse(n) * (1f - 0.7f * p("night")); val dawn = sin(PIF * d)
            val sr = lerp(1f, lerp(0.25f, 1f, d) + dawn * 0.35f, amt)
            val sg = lerp(1f, lerp(0.3f, 1f, d) + dawn * 0.08f, amt)
            val sb = lerp(1f, lerp(0.55f, 1f, d) - dawn * 0.15f, amt)
            lay(c, p, cm = scaleCm(sr, sg, sb))
            if (p("sun") > 0.5f) {
                val sy = lerp(r.bottom + r.height() * 0.3f, r.top + r.height() * 0.3f, d)
                lightOn(c, p, r, r.centerX() + (p("x") - 0.5f) * r.width(), sy, r.height() * 0.9f * p("size"), col("color"), amt * (0.15f + 0.45f * dawn))
            }
            true
        },
        colors = listOf(col("color", "Sun", 0xFFFFB25A)), clip = false,
    )
    fx(
        EffectType.GOBO_LIGHT, "Gobo light", L,
        "A light pattern projected over the screen like a stage gobo: stars, dots, leaves, a window or waves, slowly turning.",
        listOf(amount(def = 0.6f), ch("shape", "Pattern", 0, "Stars", "Dots", "Leaves", "Window", "Waves", "Hearts", "Rings"), size("Pattern size", 0.4f), speed("Turns / loop", 0, 4, 1), seed(), f("gap", "Distance apart", 0.6f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("soft", "Out of focus", 0f, 1f, 0f, TrackHint.SOFTNESS)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val r = scr(); val lc = col("color"); val s = (0.04f + p("size") * 0.12f) * u
            val rr = hypot(r.width(), r.height()) * 0.6f; val shape = i("shape")
            val ox = r.centerX(); val oy = r.centerY()
            c.save(); c.rotate(360f * sp * t, ox, oy)
            val blur = BlurMaskFilter(max(0.5f, s * (0.1f + 0.5f * p("soft"))), BlurMaskFilter.Blur.NORMAL)
            fun alphaAt(x: Float, y: Float): Int { val d = hypot(x - ox, y - oy) / rr; return ink(amt * 0.55f * (1f - d * d)) }
            when (shape) {
                3 -> {
                    val pw = rr * 0.32f; val gap = pw * 0.08f
                    for (j in -1..0) for (k in -1..0) {
                        val x0 = ox + k * (pw + gap) + gap / 2f; val y0 = oy + j * (pw * 1.3f + gap) + gap / 2f
                        radGrad(p, ox, oy, rr * 0.9f, intArrayOf(withA(lc, ink(amt * 0.55f)), withA(lc, 0))); p.maskFilter = blur
                        c.drawRect(x0, y0, x0 + pw, y0 + pw * 1.3f, p)
                    }
                }
                4 -> {
                    val gapY = s * 1.6f * p("gap"); var y = oy - rr
                    while (y < oy + rr) {
                        stroke(p, withA(lc, alphaAt(ox, y)), s * 0.35f); p.maskFilter = blur
                        val path = Path(); var x = ox - rr; path.moveTo(x, y)
                        while (x < ox + rr) { x += s * 0.5f; path.lineTo(x, y + sin(x / s) * s * 0.3f) }
                        c.drawPath(path, p); y += gapY
                    }
                }
                else -> {
                    val gap = s * 2.6f * p("gap"); val path = Path(); var j = 0
                    var y = oy - rr
                    while (y < oy + rr) {
                        var x = ox - rr + (if (j % 2 == 0) 0f else gap / 2f); var k = 0
                        while (x < ox + rr) {
                            val a = alphaAt(x, y)
                            if (a > 2) {
                                val jx = x + (hash(j, k, 1) - 0.5f) * s * 0.5f; val jy = y + (hash(j, k, 2) - 0.5f) * s * 0.5f
                                fill(p, withA(lc, a)); p.maskFilter = blur
                                when (shape) {
                                    0 -> { star(path, jx, jy, s * 0.6f, 5, 0.45f, hash(j, k, 3) * TAU); c.drawPath(path, p) }
                                    1 -> c.drawCircle(jx, jy, s * (0.3f + 0.25f * hash(j, k, 3)), p)
                                    5 -> { heart(path, jx, jy, s * 0.55f); c.drawPath(path, p) }
                                    6 -> {
                                        stroke(p, withA(lc, a), s * 0.16f); p.maskFilter = blur
                                        c.drawCircle(jx, jy, s * (0.35f + 0.25f * hash(j, k, 3)), p)
                                    }
                                    else -> {
                                        c.save(); c.rotate(hash(j, k, 3) * 360f, jx, jy)
                                        c.drawOval(jx - s * 0.75f, jy - s * 0.28f, jx + s * 0.75f, jy + s * 0.28f, p); c.restore()
                                    }
                                }
                            }
                            x += gap; k++
                        }
                        y += gap * 0.87f; j++
                    }
                }
            }
            c.restore(); p.maskFilter = null; p.shader = null; true
        },
        colors = listOf(col("color", "Light", 0xFFFFE6B0)), blend = ModBlend.ADD, clip = false,
    )
    fx(
        EffectType.POWER_CUT, "Power cut", L,
        "The lights flicker and die, it stays dark for a moment, then they buzz back on.",
        listOf(amount("Darkness", 0.92f), f("out", "Time dark", 0.1f, 0.8f, 0.4f, TrackHint.WIDTH), b("emergency", "Emergency light", true), speed("Cuts / loop", 1, 4, 1), seed(),
            f("flicker", "Flickering", 0f, 1f, 1f), ch("side", "Emergency light at", 0, "Top right", "Top left", "Bottom right", "Bottom left", "Middle").copy(visible = { k -> k("emergency") > 0f }), n("blinks", "Blinks per cut", 0, 12, 6, TrackHint.STROBE).copy(visible = { k -> k("emergency") > 0f })),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val cyc = floor(n * t).toInt() % n; val od = p("out"); val f1 = 0.12f; val fl = p("flicker"); val side = i("side")
            val fk = (q * 60f).toInt()
            val dark = when {
                q < f1 -> if (hash(cyc, fk, 1) < 0.45f) 0.85f * fl else 0.1f * fl
                q < f1 + od -> 1f
                q < f1 + od + 0.08f -> if (hash(cyc, fk, 2) < 0.5f) 0.9f * fl else 0.2f * fl
                else -> 0f
            }
            if (dark <= 0f) return@draw false
            fill(p, withA(col("dark"), ink(dark * amt))); c.drawRect(r, p)
            if (p("emergency") > 0.5f && q >= f1 && q < f1 + od) {
                val ec = col("color"); val bl = 0.6f + 0.4f * osc(n * i("blinks"))
                radGrad(
                    p, if (side == 4) r.centerX() else if (side % 2 == 0) r.right else r.left, if (side == 4) r.centerY() else if (side < 2) r.top else r.bottom,
                    max(r.width(), r.height()) * 0.8f, intArrayOf(withA(ec, ink(0.35f * bl)), withA(ec, 0)),
                )
                c.drawRect(r, p); p.shader = null
            }
            true
        },
        colors = listOf(col("color", "Emergency light", 0xFFFF3030), col("dark", "Darkness", 0xFF000000)), blend = ModBlend.OVER, clip = false,
    )

    // ---- lens & film ------------------------------------------------------------------------------------
    fx(
        EffectType.LENS_FRINGE, "Lens fringe", F,
        "Color fringes that grow toward the edges of the screen, like a cheap wide lens.",
        listOf(amount(def = 0.6f), f("center", "Clear middle", 0f, 1f, 0.3f, TrackHint.WIDTH), speed("Breathes", 0, 4, 0),
            ch("fringe", "Fringes", 0, "Red and blue", "Purple and green"), ch("way", "Spreads", 0, "All around", "Sideways", "Up and down")),
        pass {
            if (amt <= 0f) return@pass null
            val r = scr(); val ox = r.centerX(); val oy = r.centerY(); val rr = hypot(r.width(), r.height()) * 0.5f
            val k0 = amt * 0.045f * (if (sp == 0) 1f else 0.6f + 0.4f * pulse()); val cz = p("center"); val pg = i("fringe") == 1; val way = i("way"); val kx = if (way == 2) 0f else 1f; val ky = if (way == 1) 0f else 1f
            nativeIf(!pg && way == 0, NP_LENS_FRINGE, intArrayOf(), floatArrayOf(ox, oy, rr, k0, cz)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val dx = x + 0.5f - ox; val dy = y + 0.5f - oy
                    val k = k0 * sm(cz * 0.8f, 1f, sqrt(dx * dx + dy * dy) / rr)
                    if (k <= 0.0005f) { dst[i] = src[i]; continue }
                    val sr = sample(src, ox + dx * (1f + k * kx), oy + dy * (1f + k * ky)); val s2 = sample(src, ox + dx * (1f - k * kx), oy + dy * (1f - k * ky))
                    val sb = if (pg) sr else s2; val sg = if (pg) s2 else src[i]
                    val a = max(A(sr), max(A(sg), A(sb)))
                    if (a == 0) { dst[i] = 0; continue }
                    dst[i] = (a shl 24) or ((R(sr) * A(sr) / a) shl 16) or ((G(sg) * A(sg) / a) shl 8) or (B(sb) * A(sb) / a)
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.FILM_BURN, "Film burn", F,
        "The film jams in the projector: a hole melts open with glowing edges until the screen burns white, then the reel restarts.",
        listOf(size("Burn size", 0.6f), f("length", "Burning part", 0.1f, 0.9f, 0.45f, TrackHint.WIDTH), speed("Burns / loop", 1, 4, 1), seed(),
            f("edge", "Glowing edge", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("ragged", "Ragged edge", 0f, 3f, 1f, TrackHint.NOISE, "×%.2f"), b("own", "Own glow color", false)),
        field(320) {
            val r = scr(); val q = fr(n * t); val cyc = floor(n * t).toInt() % n; val ln = p("length")
            if (q >= ln) return@field null
            val g = q / ln; val flash = sm(0.85f, 1f, g)
            val bx = r.left + (0.25f + 0.5f * hash(cyc, 1)) * r.width(); val by = r.top + (0.25f + 0.5f * hash(cyc, 2)) * r.height()
            val r0 = g * g * (0.3f + p("size") * 1.2f) * max(r.width(), r.height())
            val sc = u * 0.08f; val amp = (r0 * 0.35f + u * 0.02f) * p("ragged"); val ew = (u * 0.03f + r0 * 0.08f) * p("edge")
            val own = i("own") == 1; val gc = col("glow"); val lt = col("light")
            FieldFn { x, y ->
                val d = hypot(x - bx, y - by) + (fbm(x / sc, y / sc, cyc) - 0.5f) * amp
                val e = r0 - d
                val base = when {
                    e > ew -> lt
                    e > 0f -> { val k = e / ew; if (own) mix(gc, lt, k * 0.8f) else rgb(255, 1f, lerp(0.45f, 0.95f, k), lerp(0.05f, 0.7f, k)) }
                    e > -ew * 1.5f -> { val k = 1f + e / (ew * 1.5f); rgb((k * 235f).toInt(), 0.22f * (1f - k) + 0.12f, 0.08f, 0.02f) }
                    else -> 0
                }
                if (flash <= 0f) base else {
                    // white light over it
                    val ba = A(base) / 255f; val oa = flash + ba * (1f - flash); val k = flash / oa
                    rgb(ink(oa), lerp(rf(base), 1f, k), lerp(gf(base), 0.98f, k), lerp(bf(base), 0.9f, k))
                }
            }
        },
        blend = ModBlend.OVER, clip = false,
        colors = listOf(col("glow", "Glow", 0xFF39D6FF), col("light", "Light", 0xFFFFF7DC)),
    )
    fx(
        EffectType.CUE_MARKS, "Cue marks", F,
        "The round reel-change dots flash in the top corner of the picture, with a bit of film flicker.",
        listOf(size("Dot size", 0.4f), f("flicker", "Film flicker", 0f, 1f, 0.3f), speed("Reel changes / loop", 1, 4, 1), seed(), ch("corner", "Corner", 0, "Top right", "Top left", "Bottom right", "Bottom left")),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val cyc = floor(n * t).toInt() % n
            val on = q in 0.30f..0.35f || q in 0.80f..0.85f
            val fl = p("flicker") * 0.08f * (0.5f + 0.5f * tnoise(30, 0.2f))
            if (fl > 0.005f) { fill(p, withA(if (tnoise(17, 0.5f) > 0f) -1 else 0xFF000000.toInt(), ink(fl))); c.drawRect(r, p) }
            if (on) {
                val rad = (0.02f + p("size") * 0.05f) * min(r.width(), r.height())
                val corner = i("corner")
                val x = if (corner % 2 == 0) r.right - r.width() * 0.1f else r.left + r.width() * 0.1f
                val y = if (corner < 2) r.top + r.height() * 0.12f else r.bottom - r.height() * 0.12f
                val path = Path()
                for (j in 0 until 24) {
                    val a = TAU * j / 24f; val rr = rad * (0.88f + 0.24f * hash(cyc, j, 3))
                    if (j == 0) path.moveTo(x + cos(a) * rr, y + sin(a) * rr) else path.lineTo(x + cos(a) * rr, y + sin(a) * rr)
                }
                path.close()
                stroke(p, 0x70000000, rad * 0.18f); c.drawPath(path, p)
                fill(p, withA(col("color"), 235)); c.drawPath(path, p)
            }
            fl > 0.005f || on
        },
        colors = listOf(col("color", "Dot", 0xFFF2EDE0)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.WINDSHIELD_WIPER, "Windshield wipers", F,
        "Raindrops gather on the glass, then a wiper blade sweeps them away.",
        listOf(n("count", "Drops", 10, 150, 60, TrackHint.PLAIN), size("Drop size", 0.35f), b("two", "Two wipers", true), speed("Wipes / loop", 1, 4, 1), seed(), lineW(), lineSoft(),
            f("length", "Wiper length", 0.4f, 1.3f, 1f, TrackHint.WIDTH, "×%.2f"), ch("from", "Wipers at", 0, "Bottom", "Top")),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val bc = col("color"); val sw = 0.32f; val half = sw / 2f
            val wa = when { q < half -> sm(0f, half, q); q < sw -> 1f - sm(half, sw, q); else -> 0f }
            val two = p("two") > 0.5f
            val pys = r.bottom + r.height() * 0.04f
            val pxs = if (two) floatArrayOf(r.left + r.width() * 0.22f, r.left + r.width() * 0.68f) else floatArrayOf(r.centerX())
            val bl = (if (two) min(r.height() * 0.9f, r.width() * 0.48f) else min(r.height() * 1.02f, r.width() * 0.55f)) * p("length")
            val top = i("from") == 1; val dc = withA(col("drop"), 0x38)
            val th = (172f - 164f * wa) * PIF / 180f
            val ds = (0.006f + p("size") * 0.02f) * u
            for (k in 0 until i("count")) {
                val x = r.left + hash(k, 1) * r.width(); val y = r.top + hash(k, 2) * r.height()
                val pi = if (two && x > (pxs[0] + pxs[1]) / 2f) 1 else 0
                val dx = x - pxs[pi]; val dy = pys - (if (top) r.top + r.bottom - y else y)
                val reach = sqrt(dx * dx + dy * dy) < bl
                val phi = atan2(dy, dx)
                val ak = sw + hash(k, 3) * (0.97f - sw)
                val grow = when {
                    q >= ak -> sm(ak, ak + 0.03f, q)
                    !reach -> 1f
                    q < half && phi < th -> 1f
                    else -> 0f
                }
                val rr = ds * (0.5f + hash(k, 4)) * grow
                if (rr < 0.4f) continue
                fill(p, dc); c.drawCircle(x, y, rr, p)
                stroke(p, 0x70FFFFFF, max(1f, rr * 0.12f)); c.drawArc(x - rr, y - rr, x + rr, y + rr, 20f, 120f, false, p)
                fill(p, 0xDDFFFFFF.toInt()); c.drawCircle(x - rr * 0.35f, y - rr * 0.35f, rr * 0.18f, p)
            }
            if (top) { c.save(); c.scale(1f, -1f, r.centerX(), r.centerY()) }
            for (px in pxs) {
                val ex = px + cos(th) * bl; val ey = pys - sin(th) * bl
                stroke(p, bc, max(2f, u * 0.011f)); c.drawLine(px, pys, ex, ey, p)
                val nx = -sin(th) * u * 0.008f; val ny = -cos(th) * u * 0.008f
                stroke(p, mix(bc, 0xFF555555.toInt(), 0.35f), max(1.5f, u * 0.006f))
                c.drawLine(px + (ex - px) * 0.25f + nx, pys + (ey - pys) * 0.25f + ny, ex + nx, ey + ny, p)
            }
            if (top) c.restore()
            true
        },
        colors = listOf(col("color", "Wiper", 0xFF161616), col("drop", "Drops", 0xFFA8D8FF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.FROSTY_LENS, "Frozen lens", F,
        "Ice crystals creep in over the glass from the corners of the screen, then thaw again.",
        listOf(amount("Frost reach", 0.6f), b("thaw", "Thaws again", true), speed("Freezes / loop", 0, 4, 1), seed(),
            ch("from", "Comes from", 0, "All around", "Top", "Bottom", "Left", "Right"), f("crystal", "Crystal size", 0.4f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("veins", "Veins", 0f, 2f, 1f, TrackHint.OPACITY, "×%.2f")),
        field(360) {
            val r = scr()
            val k = if (sp == 0) 1f else if (p("thaw") > 0.5f) pulse(n) else sm(0f, 0.8f, fr(n * t))
            val reach = amt * 0.45f * k; if (reach <= 0.003f) return@field null
            val sc = u * 0.1f; val fc = col("color"); val from = i("from"); val c1 = u * 0.05f * p("crystal"); val c2 = u * 0.015f * p("crystal"); val vk = p("veins")
            FieldFn { x, y ->
                val ex = cl(min(x - r.left, r.right - x) / r.width()); val ey = cl(min(y - r.top, r.bottom - y) / r.height())
                val d = when (from) { 0 -> sqrt(ex * ey) * 0.9f + min(ex, ey) * 0.4f; 1 -> (y - r.top) / r.height(); 2 -> (r.bottom - y) / r.height(); 3 -> (x - r.left) / r.width(); else -> (r.right - x) / r.width() } + (fbm(x / sc, y / sc) - 0.5f) * 0.18f
                val e = reach - d
                if (e <= 0f) 0 else {
                    val v = vor(x, y, c1, 5); val vein = cl((1f - v[1] * 8f) * vk)
                    val v2 = vor(x, y, c2, 6); val fine = cl((1f - v2[1] * 6f) * vk)
                    val a = sm(0f, 0.06f, e) * (0.5f + 0.3f * vein + 0.15f * fine)
                    rgb(ink(a), lerp(rf(fc), 1f, vein * 0.7f), lerp(gf(fc), 1f, vein * 0.7f), lerp(bf(fc), 1f, vein * 0.7f))
                }
            }
        },
        colors = listOf(col("color", "Frost", 0xFFD8ECFF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.UNDERWATER_VIEW, "Underwater", F,
        "Seen under water: the picture wobbles, turns blue-green deeper down, and light rays shimmer from above.",
        listOf(amount("Wobble", 0.5f), f("tint", "Tint", 0f, 1f, 0.6f), b("rays", "Light rays", true), speed("Waves / loop", 1, 6, 1),
            f("size", "Wave size", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), n("count", "Rays", 5, 90, 28, TrackHint.PLAIN).copy(visible = { k -> k("rays") > 0f })),
        pass {
            val r = scr(); val wc = col("color"); val tn = p("tint"); val rays = p("rays") > 0.5f
            val ampl = amt * u * 0.012f; val rc = col("ray"); val rq = i("count").toFloat(); val wl = u * 0.18f * p("size"); val ph = TAU * n * t; val sway = sin(ph) * 1.2f
            nativeIf(
                rq == 28f && (rc and 0xFFFFFF) == 0xFFFFFF,
                NP_UNDERWATER_VIEW, intArrayOf(wc, if (rays) 1 else 0),
                floatArrayOf(tn, ampl, wl, ph, sway, r.top, r.height(), r.centerX(), r.width()),
            ) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val sx = x + 0.5f + sin(y / wl * TAU + ph) * ampl + sin((x + y) / wl * TAU * 0.6f - ph) * ampl * 0.5f
                    val sy = y + 0.5f + cos(x / wl * TAU * 0.8f + ph) * ampl * 0.6f
                    val s = if (ampl > 0f) sample(src, sx, sy) else src[i]
                    if (A(s) == 0) { dst[i] = 0; continue }
                    val depth = cl((y - r.top) / r.height())
                    var o = mixRgb(s, wc, tn * (0.35f + 0.4f * depth))
                    if (rays) {
                        val rx = (x - r.centerX()) / r.width() + (y - r.top) / r.height() * 0.35f
                        val rb = max(0f, sin(rx * rq + sway)).pow(4) * (1f - depth) * 0.35f
                        if (rb > 0.002f) o = rgb(A(o), rf(o) + rb * rf(rc), gf(o) + rb * gf(rc), bf(o) + rb * bf(rc))
                    }
                    dst[i] = o
                }
            }
        },
        colors = listOf(col("color", "Water", 0xFF1E7F9C), col("ray", "Rays", 0xFFFFFFFF)), clip = false,
    )
    fx(
        EffectType.GATE_HAIR, "Hair in the gate", F,
        "A hair caught in the projector gate wiggles at the edge of the picture.",
        listOf(size("Hair length", 0.5f), f("thick", "Thickness", 0f, 1f, 0.3f), ch("edge", "Edge", 0, "Bottom", "Top", "Left", "Right"), speed("Wiggles", 1, 12, 4), seed(), n("count", "Hairs", 1, 5, 1, TrackHint.PLAIN)),
        draw { c, p ->
            val r = scr(); val hc = col("color"); val edge = i("edge")
            for (h0 in 0 until i("count")) {
                val pos = 0.2f + 0.6f * hash(h0, 1)
                val (bx, by) = when (edge) {
                    0 -> r.left + pos * r.width() to r.bottom; 1 -> r.left + pos * r.width() to r.top
                    2 -> r.left to r.top + pos * r.height(); else -> r.right to r.top + pos * r.height()
                }
                val ix = when (edge) { 2 -> 1f; 3 -> -1f; else -> 0f }; val iy = when (edge) { 0 -> -1f; 1 -> 1f; else -> 0f }
                val len = (0.08f + p("size") * 0.3f) * min(r.width(), r.height())
                val jx = tnoise(n * 3, 0.1f + h0 * 0.23f) * u * 0.003f; val jy = tnoise(n * 3, 0.6f + h0 * 0.31f) * u * 0.003f
                val path = Path()
                for (j in 0..20) {
                    val f = j / 20f
                    val along = len * 0.6f * sin(f * PIF * 0.9f) + len * 0.15f * f
                    val lat = len * 0.35f * (sin(f * 5f + hash(h0, 2) * 6f) + 0.5f * tnoise(n, f * 0.7f + hash(h0, 3))) * f
                    val x = bx + ix * along - iy * lat + jx; val y = by + iy * along + ix * lat + jy
                    if (j == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                val lw = max(1f, u * (0.002f + p("thick") * 0.006f))
                stroke(p, withA(hc, 225), lw); p.maskFilter = BlurMaskFilter(lw * 0.6f, BlurMaskFilter.Blur.NORMAL)
                c.drawPath(path, p); p.maskFilter = null
            }
            true
        },
        colors = listOf(col("color", "Hair", 0xFF111111)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.ANAMORPHIC, "Anamorphic streaks", F,
        "The bright parts of the picture throw long horizontal flare streaks across the screen, like a movie lens.",
        listOf(amount(def = 0.8f), f("threshold", "Only bright", 0f, 0.95f, 0.65f, TrackHint.EXPOSURE), f("length", "Streak length", 0f, 1f, 0.5f), speed("Pulses", 0, 8, 0),
            ch("dir", "Streaks", 0, "Level", "Upright"), f("gain", "Streak strength", 0.02f, 0.5f, 0.08f, TrackHint.EXPOSURE)),
        pass {
            if (amt <= 0f) return@pass null
            val th = p("threshold"); val lc = col("color"); val len = max(2f, (0.03f + p("length") * 0.5f) * w)
            val kk = amt * (if (sp == 0) 1f else 0.5f + 0.5f * pulse()); val dec = exp(-1f / len); val g = p("gain"); val up = i("dir") == 1
            nativeIf(!up, NP_ANAMORPHIC, intArrayOf(lc), floatArrayOf(th, kk, dec, g)) { src, dst ->
                val e = FloatArray(w * h); val o = FloatArray(w * h)
                val inv = 1f / max(0.02f, 1f - th)
                for (i in src.indices) { val s = src[i]; e[i] = max(0f, lum(s) - th) * inv * A(s) / 255f }
                if (up) for (x in 0 until w) {
                    var acc = 0f
                    for (y in 0 until h) { acc = acc * dec + e[y * w + x]; o[y * w + x] = acc }
                    acc = 0f
                    for (y in h - 1 downTo 0) { acc = acc * dec + e[y * w + x]; o[y * w + x] += acc - e[y * w + x] }
                } else for (y in 0 until h) {
                    val row = y * w; var acc = 0f
                    for (x in 0 until w) { acc = acc * dec + e[row + x]; o[row + x] = acc }
                    acc = 0f
                    for (x in w - 1 downTo 0) { acc = acc * dec + e[row + x]; o[row + x] += acc - e[row + x] }
                }
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    val v = if (up) (o[y * w + max(0, x - 1)] + 2f * o[i] + o[y * w + min(w - 1, x + 1)]) * 0.25f
                    else (o[max(0, y - 1) * w + x] + 2f * o[i] + o[min(h - 1, y + 1) * w + x]) * 0.25f
                    val st = (1f - exp(-v * g)) * kk
                    if (st <= 0.002f) { dst[i] = s; continue }
                    val a = max(A(s), min(255, (st * 255f).toInt())); val sa = A(s) / 255f; val ia = 255f / a
                    dst[i] = rgb(a, (rf(s) * sa + rf(lc) * st) * ia, (gf(s) * sa + gf(lc) * st) * ia, (bf(s) * sa + bf(lc) * st) * ia)
                }
            }
        },
        colors = listOf(col("color", "Streak", 0xFF4FA8FF)), clip = false,
    )
    fx(
        EffectType.FINGER_ON_LENS, "Finger on the lens", F,
        "Oops: a big blurry fingertip creeps into the corner of the picture, then pulls away.",
        listOf(size("Finger size", 0.5f), ch("corner", "From", 0, "Bottom left", "Bottom right", "Top left", "Top right", "Bottom", "Top", "Left", "Right"), f("reach", "Reach", 0f, 1f, 0.5f), speed("Times / loop", 1, 4, 1),
            n("fingers", "Fingers", 1, 4, 1, TrackHint.PLAIN), f("blur", "Out of focus", 0.02f, 0.8f, 0.3f, TrackHint.SOFTNESS)),
        draw { c, p ->
            val r = scr(); val q = fr(n * t)
            val inK = sm(0.05f, 0.3f, q) * (1f - sm(0.7f, 0.95f, q)); if (inK <= 0.001f) return@draw false
            val corner = i("corner"); val sx = if (corner % 2 == 0) -1f else 1f; val sy = if (corner < 2) 1f else -1f
            val kx = when { corner == 4 || corner == 5 -> r.centerX(); sx < 0f -> r.left; else -> r.right }
            val ky = when { corner >= 6 -> r.centerY(); corner == 4 || corner < 2 -> r.bottom; else -> r.top }
            val fw = (0.18f + p("size") * 0.3f) * min(r.width(), r.height()); val fl = fw * 3f
            val dl = sqrt(2f); val dx = when { corner == 4 || corner == 5 -> 0f; corner >= 6 -> -sx; else -> -sx / dl }; val dy = when { corner == 4 -> -1f; corner == 5 -> 1f; corner >= 6 -> 0f; else -> -sy / dl }
            val go = lerp(-fw, fw * (0.3f + 1.3f * p("reach")), inK)
            val tx = kx + dx * go + tnoise(5, 0.2f) * u * 0.004f; val ty = ky + dy * go + tnoise(5, 0.7f) * u * 0.004f
            val ang = atan2(-dy, -dx) * 180f / PIF - 90f
            val skin = col("color")
            c.save(); c.translate(tx, ty); c.rotate(ang)
            val nf = i("fingers"); val blur = max(0.5f, fw * p("blur"))
            for (j in 0 until nf) {
            val off = j - (nf - 1) / 2f; if (nf > 1) { c.save(); c.translate(off * fw * 0.95f, off * off * fw * 0.18f) }
            linGrad(p, -fw / 2f, 0f, fw / 2f, 0f, intArrayOf(mix(skin, 0xFF3A2218.toInt(), 0.45f), mix(skin, -1, 0.15f), mix(skin, 0xFF3A2218.toInt(), 0.45f)))
            p.alpha = 245; p.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
            c.drawRoundRect(-fw / 2f, -fw / 2f, fw / 2f, fl, fw / 2f, fw / 2f, p)
            radGrad(p, 0f, 0f, fw * 0.45f, intArrayOf(withA(mix(skin, 0xFFFF9C8C.toInt(), 0.3f), 120), withA(skin, 0)))
            c.drawCircle(0f, 0f, fw * 0.45f, p)
            p.maskFilter = null; p.shader = null; if (nf > 1) c.restore()
            }
            c.restore(); true
        },
        colors = listOf(col("color", "Skin", 0xFFD9A07F)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.AUTO_EXPOSURE, "Auto exposure", F,
        "The camera hunts for the right brightness: the picture blows out and goes dark a few times before it settles.",
        listOf(amount(def = 0.7f), f("settle", "Settles fast", 0f, 1f, 0.5f), speed("Hunts / loop", 1, 4, 1), f("swings", "Swings", 0.5f, 6f, 2.5f)),
        draw { c, p ->
            val q = fr(n * t); val dmp = 3f + p("settle") * 8f
            val e = amt * 1.6f * exp(-q * dmp) * cos(q * TAU * p("swings"))
            val k = 2f.pow(e)
            lay(c, p, cm = scaleCm(k, k, k, if (e > 0f) e * 40f else 0f))
            true
        },
        clip = false,
    )
    fx(
        EffectType.LENS_BUG, "Bug on the lens", F,
        "A little bug walks across the glass, big and out of focus, stops to look around, then walks on.",
        listOf(size("Bug size", 0.5f), f("blur", "Out of focus", 0f, 1f, 0.5f), speed("Crossings / loop", 1, 4, 1), seed(), lineW(), n("count", "Bugs", 1, 4, 1, TrackHint.PLAIN)),
        draw { c, p ->
            for (j0 in 0 until i("count")) {
                val r = scr(); val at = n * t + j0 / i("count").toFloat()
                val q = fr(at); val cyc = floor(at).toInt() % n + j0 * 17; val bc = col("color")
                val s = (0.04f + p("size") * 0.12f) * min(r.width(), r.height())
                val y0 = r.top + (0.2f + 0.6f * hash(cyc, 1)) * r.height(); val y1 = r.top + (0.2f + 0.6f * hash(cyc, 2)) * r.height()
                val ltr = hash(cyc, 3) < 0.5f
                val g = when { q < 0.4f -> q / 0.4f * 0.5f; q < 0.6f -> 0.5f; else -> 0.5f + (q - 0.6f) / 0.4f * 0.5f }
                fun px(v: Float): Float { val gg = if (ltr) v else 1f - v; return lerp(r.left - s * 2f, r.right + s * 2f, gg) }
                fun py(v: Float): Float { val gg = if (ltr) v else 1f - v; return lerp(y0, y1, gg) + sin(gg * TAU * 1.5f) * r.height() * 0.08f }
                val x = px(g); val y = py(g)
                val head = atan2(py(g + 0.005f) - py(g - 0.005f), px(g + 0.005f) - px(g - 0.005f)) * 180f / PIF
                val walking = q < 0.4f || q >= 0.6f; val legPh = g * 40f
                val blur = BlurMaskFilter(max(0.5f, s * (0.02f + p("blur") * 0.2f)), BlurMaskFilter.Blur.NORMAL)
                c.save(); c.translate(x, y); c.rotate(head)
                for (side in intArrayOf(-1, 1)) for (j in 0..2) {
                    val bx = (j - 1) * s * 0.28f
                    val swing = if (walking) sin(legPh * TAU + j * 2.1f + side * 1.57f) * 0.35f else 0f
                    val fx0 = bx + (j - 1) * s * 0.25f + swing * s * 0.3f; val fy0 = side * s * 0.6f
                    stroke(p, withA(bc, 220), s * 0.06f); p.maskFilter = blur
                    c.drawLine(bx, 0f, (bx + fx0) / 2f, side * s * 0.42f, p); c.drawLine((bx + fx0) / 2f, side * s * 0.42f, fx0, fy0, p)
                }
                for (side in intArrayOf(-1, 1)) {
                    val aa = side * (0.4f + 0.15f * osc(n * 6, side * 0.2f))
                    stroke(p, withA(bc, 200), s * 0.04f); p.maskFilter = blur
                    c.drawLine(s * 0.65f, side * s * 0.06f, s * 0.65f + cos(aa) * s * 0.45f, sin(aa) * s * 0.45f, p)
                }
                fill(p, withA(bc, 235)); p.maskFilter = blur
                c.drawOval(-s * 0.5f, -s * 0.27f, s * 0.45f, s * 0.27f, p); c.drawCircle(s * 0.55f, 0f, s * 0.17f, p)
                fill(p, 0x30FFFFFF); p.maskFilter = blur; c.drawOval(-s * 0.35f, -s * 0.18f, s * 0.2f, s * 0.02f, p)
                c.restore(); p.maskFilter = null
            }
            true
        },
        colors = listOf(col("color", "Bug", 0xFF15120E)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.LENS_SPLAT, "Splat on the lens", F,
        "A blob of paint hits the lens, drips slowly down, then gets wiped off.",
        listOf(size("Splat size", 0.5f), n("drips", "Drips", 0, 10, 5, TrackHint.PLAIN), b("gloss", "Glossy", true), speed("Splats / loop", 1, 4, 1), seed(), lineW(), lineSoft(),
            n("count", "Splats at once", 1, 5, 1, TrackHint.PLAIN), f("length", "Drip length", 0f, 3f, 1f, TrackHint.HEIGHT, "×%.2f")),
        draw { c, p ->
            val r = scr(); val q = fr(n * t); val cyc0 = floor(n * t).toInt() % n
            val hit = sm(0f, 0.04f, q); val fade = 1f - sm(0.82f, 0.97f, q); if (hit * fade <= 0.001f) return@draw false
            val mn = min(r.width(), r.height()); val dl = p("length")
            for (s0 in 0 until i("count")) {
            val cyc = cyc0 + s0 * 37
            val sx = r.left + (0.25f + 0.5f * hash(cyc, 1)) * r.width(); val sy = r.top + (0.2f + 0.45f * hash(cyc, 2)) * r.height()
            val r0 = (0.06f + p("size") * 0.16f) * mn * (0.6f + 0.4f * easeOutBack(hit))
            val sc = if (s0 % 2 == 0) col("color") else col("color2"); fill(p, withA(sc, ink(fade * 0.93f)))
            val np = 28; val xs = FloatArray(np); val ys = FloatArray(np)
            for (j in 0 until np) { val a = TAU * j / np; val rr = r0 * (0.8f + 0.35f * hash(cyc, j, 3)); xs[j] = sx + cos(a) * rr; ys[j] = sy + sin(a) * rr }
            val blob = Path(); blob.moveTo((xs[0] + xs[np - 1]) / 2f, (ys[0] + ys[np - 1]) / 2f)
            for (j in 0 until np) { val k = (j + 1) % np; blob.quadTo(xs[j], ys[j], (xs[j] + xs[k]) / 2f, (ys[j] + ys[k]) / 2f) }
            blob.close(); c.drawPath(blob, p)
            for (j in 0 until 10) {
                val a = hash(cyc, j, 4) * TAU; val d = r0 * (1.2f + hash(cyc, j, 5)) * (0.5f + 0.5f * hit)
                c.drawCircle(sx + cos(a) * d, sy + sin(a) * d, r0 * (0.05f + 0.13f * hash(cyc, j, 6)), p)
            }
            val grow = sm(0.05f, 0.8f, q)
            for (d in 0 until i("drips")) {
                val x = sx + (hash(cyc, d, 7) - 0.5f) * 1.4f * r0; val wd = r0 * (0.1f + 0.1f * hash(cyc, d, 8))
                val top = sy + r0 * 0.4f; val len = dl * r0 * (0.5f + 2.5f * hash(cyc, d, 9)) * grow
                c.drawRoundRect(x - wd / 2f, top, x + wd / 2f, top + len, wd / 2f, wd / 2f, p)
                c.drawCircle(x, top + len, wd * 0.75f, p)
            }
            if (p("gloss") > 0.5f) {
                fill(p, withA(-1, ink(fade * 0.4f))); c.drawOval(sx - r0 * 0.55f, sy - r0 * 0.6f, sx - r0 * 0.05f, sy - r0 * 0.3f, p)
                stroke(p, withA(-1, ink(fade * 0.3f)), r0 * 0.05f); c.drawArc(sx - r0 * 0.7f, sy - r0 * 0.7f, sx + r0 * 0.7f, sy + r0 * 0.7f, 200f, 50f, false, p)
            }
            }
            true
        },
        colors = listOf(col("color", "Paint", 0xFFE0337A), col("color2", "Every other splat", 0xFF2EC4FF)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.DEAD_PIXELS, "Dead pixels", F,
        "A broken screen: stuck pixels, a dead line of color and light bleeding in at the corners.",
        listOf(n("count", "Stuck pixels", 0, 80, 20, TrackHint.PLAIN), n("lines", "Dead lines", 0, 6, 1, TrackHint.PLAIN), amount("Backlight bleed", 0.4f), speed("Flickers", 0, 16, 4), seed(), b("across", "Lines run across", false)),
        draw { c, p ->
            val r = scr(); val ps = max(1.5f, u * 0.006f)
            val pal = intArrayOf(0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0040FF.toInt(), -1, 0xFF000000.toInt())
            for (k in 0 until i("count")) {
                if (sp > 0 && hash(k, 4) < 0.3f && osc(n, hash(k, 5)) < 0f) continue
                val x = r.left + hash(k, 1) * r.width(); val y = r.top + hash(k, 2) * r.height()
                fill(p, pal[(hash(k, 3) * pal.size).toInt().coerceAtMost(pal.size - 1)]); c.drawRect(x, y, x + ps, y + ps, p)
            }
            val lpal = intArrayOf(0xFFFF00FF.toInt(), 0xFF00FF66.toInt(), -1, 0xFF00E5FF.toInt())
            for (j in 0 until i("lines")) {
                val x = r.left + hash(j, 6) * r.width(); val fl = if (sp > 0) 0.7f + 0.3f * osc(n * 2, hash(j, 7)) else 1f
                fill(p, withA(lpal[j % lpal.size], ink(0.8f * fl)))
                if (p("across") > 0.5f) { val y = r.top + hash(j, 6) * r.height(); c.drawRect(r.left, y, r.right, y + ps * 0.7f, p) }
                else c.drawRect(x, r.top, x + ps * 0.7f, r.bottom, p)
            }
            if (amt > 0f) {
                val br = max(r.width(), r.height()) * 0.35f
                for ((x, y) in listOf(r.left to r.top, r.right to r.top, r.left to r.bottom, r.right to r.bottom)) {
                    radGrad(p, x, y, br, intArrayOf(withA(0xFFE8F0FF.toInt(), ink(amt * 0.35f)), 0)); c.drawRect(r, p)
                }
                p.shader = null
            }
            true
        },
        blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.LCD_PRESS, "Pressed screen", F,
        "A finger presses on the screen: the spot goes dark and rainbow ripples spread out from it.",
        listOf(amount(def = 0.7f), size("Press size", 0.4f), b("follow", "Press on the element", false), speed("Presses / loop", 1, 6, 1), seed(),
            f("rings", "Fine rings", 0.3f, 3f, 1f, TrackHint.PLAIN, "×%.2f"), f("dark", "Dark spot", 0f, 1.2f, 1f, TrackHint.OPACITY, "×%.2f"), b("own", "Own ring color", false)),
        pass {
            if (amt <= 0f) return@pass null
            val dn = p("rings"); val dark = p("dark"); val own = i("own") == 1; val oc = col("color")
            val r = scr(); val q = fr(n * t); val cyc = floor(n * t).toInt() % n
            val px = if (p("follow") > 0.5f) cx else r.left + (0.25f + 0.5f * hash(cyc, 1)) * r.width()
            val py = if (p("follow") > 0.5f) cy else r.top + (0.25f + 0.5f * hash(cyc, 2)) * r.height()
            val press = if (q < 0.6f) sin(PIF * q / 0.6f) else 0f
            val rad = (0.05f + p("size") * 0.25f) * min(r.width(), r.height())
            val ring = rad * (0.4f + 1.6f * cl(q / 0.8f)); val ringFade = 1f - sm(0.5f, 0.95f, q)
            nativeIf(dn == 1f && dark == 1f && !own, NP_LCD_PRESS, intArrayOf(), floatArrayOf(amt, px, py, press, rad, ring, ringFade)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val dx = x + 0.5f - px; val dy = y + 0.5f - py; val d = sqrt(dx * dx + dy * dy)
                    val cr = d / (rad * 0.45f); val core = if (cr > 3f) 0f else exp(-cr * cr) * press
                    val br = (d - ring) / (rad * 0.35f); val band = if (abs(br) > 3f) 0f else exp(-br * br) * ringFade
                    if (core + band < 0.003f) { dst[i] = src[i]; continue }
                    val pull = 1f - core * 0.12f * amt
                    val s = sample(src, px + dx * pull, py + dy * pull)
                    val ph = d / (rad * 0.12f) * dn; val bk = band * amt * 0.55f; val dk = core * amt * 0.8f * dark
                    val a = max(A(s), min(255, ((bk * 0.8f + core * amt * 0.7f * dark) * 255f).toInt()))
                    if (a == 0) { dst[i] = 0; continue }
                    val sa = A(s) / 255f; val ia = 255f / a
                    if (own) {
                        val rk = (0.5f + 0.5f * sin(ph)) * bk
                        dst[i] = rgb(a, (rf(s) * sa * (1f - dk) + rf(oc) * rk) * ia, (gf(s) * sa * (1f - dk) + gf(oc) * rk) * ia, (bf(s) * sa * (1f - dk) + bf(oc) * rk) * ia)
                        continue
                    }
                    dst[i] = rgb(
                        a,
                        (rf(s) * sa * (1f - dk) + (0.5f + 0.5f * sin(ph)) * bk) * ia,
                        (gf(s) * sa * (1f - dk) + (0.5f + 0.5f * sin(ph + 2.1f)) * bk) * ia,
                        (bf(s) * sa * (1f - dk) + (0.5f + 0.5f * sin(ph + 4.2f)) * bk) * ia,
                    )
                }
            }
        },
        clip = false,
        colors = listOf(col("color", "Rings", 0xFF39D6FF)),
    )
}
