package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectType
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/*
 * What `Batch2AFx.kt` and `Batch2BFx.kt` share: each effect is one color per pixel of the layer that
 * may read the picture anywhere. Its per-frame numbers come from [b2Values], which the shader ports
 * (`GpuBatch2*.kt`) get too (as A, B, C and D), so both paths work with the same values.
 */

/** 3 x 5 glyphs: 0-9, A-Z (from 10), then . : - = + * # % @ (from 36). Row 0 is the top; bit 2 of a row is its left pixel. */
internal val B2_FONT: IntArray = intArrayOf(
    31599, 11415, 29671, 29647, 23497, 31183, 31215, 29257, 31727, 31695,
    11245, 27566, 14627, 27502, 31143, 31140, 14699, 23533, 29847, 4714,
    23469, 18727, 24557, 27501, 11114, 27556, 11131, 27565, 14478, 29842,
    23407, 23402, 23549, 23213, 23186, 29351,
    2, 1040, 448, 3640, 1488, 2728, 24445, 21157, 31715,
)

/** Letters and digits of [s] as [B2_FONT] indices. */
internal fun b2Word(s: String) = IntArray(s.length) { if (s[it].isDigit()) s[it] - '0' else s[it] - 'A' + 10 }

/**
 * The per-frame numbers of a batch 2 effect: A, B, C, D of its shader (16 floats; A.x is mostly the
 * element's size). C.z and C.w are the cosine and sine of the "turn" setting (see [b2]), D the extra settings.
 */
internal fun b2Values(g: Gx, type: EffectType): FloatArray {
    val v = FloatArray(16)
    val e = max(g.bounds.width(), g.bounds.height())
    val sp = g.sp
    fun has(k: String) = g.m.spec.param(k) != null
    val sk = if (has("size")) 0.5f + g.p("size") else 1f
    val ph = g.fr(sp * g.t)
    fun steps(per: Int) = if (sp == 0) 0f else g.step(g.n * per).toFloat()
    fun put(vararg f: Float) { f.copyInto(v) }
    fun more(a: Float, b: Float = 0f, c: Float = 0f, d: Float = 0f) { v[12] = a; v[13] = b; v[14] = c; v[15] = d }
    fun ip(k: String) = g.i(k).toFloat()
    val tn = Turn1(if (has("turn")) g.p("turn") else 0f)
    v[10] = tn.c; v[11] = tn.s
    fun cell(floorPx: Float, frac: Float) = max(floorPx, e * frac * sk)
    when (type) {
        EffectType.SPIRAL_PORTRAIT -> put(e, cell(3.2f, 0.045f), ph)
        EffectType.HALFTONE_TRIANGLES -> put(e, cell(4f, 0.065f), ph, g.p("colored"))
        EffectType.TYPO_PORTRAIT -> put(e, cell(5.5f, 0.065f), steps(3), g.p("colored"))
        EffectType.EMOJI_MOSAIC -> put(e, cell(7f, 0.11f), ph)
        EffectType.COLOR_CHIPS -> put(e, cell(6f, 0.16f), ph, if (sp == 0) 0f else 1f)
        EffectType.COMIC_PANEL_SPLIT -> put(e, max(1f, e * 0.018f) * g.p("gutter"), ph, g.p("zoom"))
        EffectType.MANGA_TONE -> put(e, cell(3f, 0.032f), ph, steps(6), g.p("lines"))
        EffectType.PULP_COVER -> put(e, cell(3f, 0.032f), e * 0.014f * (1f + 0.5f * g.osc(sp)) * g.p("shift"))
        EffectType.NEWSPAPER_DOTS -> { put(e, cell(3.4f, 0.05f), ph); v[8] = g.p("spread") }
        EffectType.RETRO_AD -> { put(e, max(1f, e * 0.012f) * g.p("outline"), e * 0.022f * (1f + 0.35f * g.osc(sp)), ph); v[8] = g.i("rays").toFloat() }
        EffectType.WANTED_PRINT -> { put(e, 1f + 0.08f * g.tnoise(sp * 2, 0.3f)); v[8] = g.p("tear") }
        EffectType.PASSPORT_PHOTO -> put(e, if (sp == 0) 0f else g.sm(0.2f, 0f, ph), if (g.i("place") == 4) 0f else e * 0.19f * sk * (1f + 0.12f * (if (sp == 0) 0f else g.sm(0.15f, 0f, g.fr(sp * g.t + 0.5f)))))
        EffectType.MUGSHOT_LINES -> put(e, cell(5.5f, 0.1f), g.osc(sp) * e * 0.012f, (if (g.i("number") > 0) g.i("number") else 1234 + g.i("seed") * 977 % 8765).toFloat())
        EffectType.SUN_PRINT -> put(e, ph, g.p("leaves"))
        EffectType.XRAY_FILM -> { put(e, ph, steps(10), max(1f, e * 0.014f)); v[8] = g.p("glow") }
        EffectType.BAYER_DITHER_WAVE -> put(e, cell(2f, 0.018f), ph, g.p("wave"))
        EffectType.BLUE_NOISE_STIPPLE -> put(e, cell(2.2f, 0.022f), steps(4), g.p("colored"))
        EffectType.ONE_BIT_SHADED -> put(e, cell(1.5f, 0.013f), ph * 6.2831855f - 2.3f, g.p("light"))
        EffectType.TWO_BIT_GRAY -> put(e, cell(3f, 0.045f), ph)
        EffectType.ATARI_RASTER_BARS -> put(e, cell(3f, 0.035f), ph)
        EffectType.SPRITE_FLICKER -> put(e, cell(2.5f, 0.03f), if (sp == 0) 0f else (g.step(g.n * 8) % 2).toFloat(), ph)
        EffectType.TILE_MAP_STYLE -> put(e, cell(8f, 0.15f), ph)
        EffectType.MODE7_FLOOR -> { put(e, ph, g.p("size") + 0.5f); v[8] = g.p("horizon") }
        EffectType.ASCII_COLOR_MATRIX -> put(e, cell(5f, 0.058f), ph)
        EffectType.BRAILLE_DOTS -> put(e, cell(6f, 0.07f), ph, g.p("colored"))
        EffectType.HEX_DUMP -> put(e, cell(4.5f, 0.055f), if (sp == 0) 0f else floor(ph * 16f))
        EffectType.BINARY_SKIN -> put(e, cell(5f, 0.07f), sp * g.t * 8f)
        EffectType.PUNCH_CARD -> put(e, cell(3.2f, 0.045f), ph, if (sp == 0) 0f else 1f)
        EffectType.STITCH_CHART -> put(e, cell(4.5f, 0.07f), ph, if (sp == 0) 0f else 1f)
        EffectType.LEGO_PLATE -> put(e, cell(5.5f, 0.09f), ph * 6.2831855f - 2.2f)
        EffectType.PERLER_MELT -> put(e, cell(5f, 0.08f), g.p("melt") * (0.55f + 0.45f * g.pulse()))
        EffectType.PEGBOARD -> put(e, cell(4.5f, 0.08f), ph)
        EffectType.LED_CUBE -> put(e, cell(3.8f, 0.075f), g.osc(sp), g.osc(sp, 0.25f))
        EffectType.FLIP_DISC_BOARD -> put(e, cell(4f, 0.065f), ph, if (sp == 0) 0f else 1f)
        EffectType.SPLIT_FLAP_IMAGE -> put(e, cell(5f, 0.1f), ph, if (sp == 0) 0f else 1f)
        EffectType.SAND_MANDALA -> put(e, cell(3f, 0.085f), sp * g.t, g.i("petals").toFloat(), max(1f, e / 130f))
        EffectType.SCRATCHBOARD -> put(e, cell(2.8f, 0.035f), ph, if (sp == 0) 0f else 1f)
        EffectType.BATIK_CRACKLE -> put(e, cell(6f, 0.14f), max(0.9f, e * 0.011f) * (1f + 0.35f * g.osc(sp)) * g.p("cracks"))
        EffectType.PAPER_QUILLING -> put(e, cell(8f, 0.15f), ph)
        EffectType.MARBLED_PAPER -> put(e, cell(3f, 0.065f), ph, g.p("swirl"))
        else -> put(e)
    }
    // the extra settings
    when (type) {
        EffectType.SPIRAL_PORTRAIT -> more(ip("arms"), g.p("weight"), ip("shape"))
        EffectType.HALFTONE_TRIANGLES -> more(ip("sides"), g.p("big"))
        EffectType.TYPO_PORTRAIT -> more(ip("chars"), g.p("bold"))
        EffectType.EMOJI_MOSAIC -> more(ip("only"), g.p("wiggle"), g.p("tint"))
        EffectType.COLOR_CHIPS -> more(ip("label"), g.p("shadow"), ip("way"))
        EffectType.COMIC_PANEL_SPLIT -> more(g.p("slant"), ip("rays"))
        EffectType.MANGA_TONE -> more(ip("count"), g.p("outline"), g.p("near"))
        EffectType.PULP_COVER -> more(ip("word"), ip("badge"))
        EffectType.NEWSPAPER_DOTS -> more(g.p("heavy"), ip("shape"))
        EffectType.RETRO_AD -> more(ip("count"), g.p("twist"), g.p("keep"))
        EffectType.WANTED_PRINT -> more(ip("word"), g.p("burn"))
        EffectType.PASSPORT_PHOTO -> {
            val a = g.p("stampAngle"); val st = Turn1(a)
            more(ip("place"), g.p("border"), if (a == 20f) 0.9396926f else st.c, if (a == 20f) 0.34202015f else st.s)
        }
        EffectType.MUGSHOT_LINES -> more(ip("board"), g.p("marks"))
        EffectType.SUN_PRINT -> more(ip("count"), g.p("big"), g.p("swing"))
        EffectType.XRAY_FILM -> more(g.p("edges"), g.p("grain"), ip("way"), ip("negative"))
        EffectType.BAYER_DITHER_WAVE -> more(ip("tones"), g.p("length"))
        EffectType.BLUE_NOISE_STIPPLE -> more(g.p("dot"), ip("shape"), g.p("dense"))
        EffectType.ONE_BIT_SHADED -> more(ip("pattern"), ip("outline"), g.p("bright"))
        EffectType.TWO_BIT_GRAY -> more(ip("tones"), if (g.p("grid") == 0.18f) 0.82f else 1f - g.p("grid"), g.p("wave"), ip("shape"))
        EffectType.ATARI_RASTER_BARS -> more(ip("bars"), g.p("apart"), g.p("thick"), g.p("bounce"))
        EffectType.SPRITE_FLICKER -> more(g.p("band"), ip("outline"), ip("levels"))
        EffectType.TILE_MAP_STYLE -> more(ip("only"), g.p("detail"), g.p("border"))
        EffectType.MODE7_FLOOR -> more(g.p("sun"), ip("check"), g.fr(g.i("drift") * g.t), g.p("camera"))
        EffectType.ASCII_COLOR_MATRIX -> more(ip("chars"), g.p("back"), if (g.p("trail") == 0.3f) 0.7f else 1f - g.p("trail"))
        EffectType.BRAILLE_DOTS -> more(g.p("dot"), ip("flat"), g.p("wave"))
        EffectType.HEX_DUMP -> more(g.p("glow"), g.p("idle"), if (g.i("digits") == 1) 1.99f else if (g.i("digits") == 2) 9.99f else 15.99f)
        EffectType.BINARY_SKIN -> more(ip("chars"), g.p("head"), g.p("tint"))
        EffectType.PUNCH_CARD -> more(ip("shape"), g.p("beam"), g.p("corner"))
        EffectType.STITCH_CHART -> more(ip("symbols"), ip("every"), ip("way"), g.p("mark"))
        EffectType.LEGO_PLATE -> more(ip("shape"), ip("single"), g.p("seam"), g.p("big"))
        EffectType.PERLER_MELT -> more(g.p("hole"), ip("shape"), g.p("gloss"))
        EffectType.PEGBOARD -> more(g.p("tall"), g.p("wave"), ip("shape"))
        EffectType.LED_CUBE -> more(g.p("depth"), g.p("led"), g.p("glow"))
        EffectType.FLIP_DISC_BOARD -> more(ip("way"), ip("shape"), g.p("level"), ip("invert"))
        EffectType.SPLIT_FLAP_IMAGE -> more(ip("tones"), g.p("gapW"), ip("way"))
        EffectType.SAND_MANDALA -> more(g.p("offset"), g.p("hue"), g.p("grains"), g.p("big"))
        EffectType.SCRATCHBOARD -> more(ip("way"), g.p("len"), g.p("waver"), ip("border"))
        EffectType.BATIK_CRACKLE -> more(ip("dots"), g.p("blotch"))
        EffectType.PAPER_QUILLING -> more(g.p("tight"), ip("shape"), g.p("strip"))
        EffectType.MARBLED_PAPER -> more(g.p("comb"), g.p("feather"), g.p("vein"))
        else -> {}
    }
    return v
}

/** One pixel of an effect: at its center ([x], [y]), with the picture's own pixel [s] there; straight ARGB. */
internal fun interface B2Px { fun at(x: Float, y: Float, s: Int): Int }

/** The picture and the small tools the batch 2 kernels draw with (the shaders have the same, by the same names). */
internal class B2(val g: Gx, private val src: IntArray) {
    /** How the kernel's grid is turned ("turn" setting): kernels work in the turned grid, [tap] reads the upright picture. */
    val tn = Turn1(if (g.m.spec.param("turn") != null) g.p("turn") else 0f)

    /** The picture's pixel at a point (empty outside the layer). */
    fun tap(x: Float, y: Float): Int {
        if (!tn.on) return g.at(src, floor(x).toInt(), floor(y).toInt())
        val dx = x - g.cx; val dy = y - g.cy
        return g.at(src, floor(g.cx + tn.bx(dx, dy)).toInt(), floor(g.cy + tn.by(dx, dy)).toInt())
    }

    /** Average color of 3 x 3 points of a [cw] x [ch] cell; alpha = how much of it the shape covers. */
    fun avg(x0: Float, y0: Float, cw: Float, ch: Float): Int {
        var sa = 0f; var sr = 0f; var sg = 0f; var sb = 0f
        for (j in 0..2) for (i in 0..2) {
            val c = tap(x0 + cw * (i + 0.5f) / 3f, y0 + ch * (j + 0.5f) / 3f)
            val a = (c ushr 24) / 255f
            sa += a; sr += g.rf(c) * a; sg += g.gf(c) * a; sb += g.bf(c) * a
        }
        if (sa <= 0.001f) return 0
        return c(sr / sa, sg / sa, sb / sa, sa / 9f)
    }

    fun c(r: Float, gr: Float, b: Float, a: Float = 1f): Int = g.rgb((a * 255f + 0.5f).toInt(), r, gr, b)
    fun al(c: Int) = (c ushr 24) / 255f
    fun withAl(c: Int, a: Float) = g.withA(c, (g.cl(a) * 255f + 0.5f).toInt())
    /** [c]'s color times [k] (opaque). */
    fun mul(c: Int, k: Float) = c(g.rf(c) * k, g.gf(c) * k, g.bf(c) * k)
    /** Lightness with transparent counting as white. */
    fun tone(c: Int) = 1f - (1f - g.lum(c)) * al(c)

    /** [top] painted over [bottom] (both straight). */
    fun over(top: Int, bottom: Int): Int {
        val ta = al(top); val ba = al(bottom) * (1f - ta)
        val a = ta + ba
        if (a <= 0.001f) return 0
        return c((g.rf(top) * ta + g.rf(bottom) * ba) / a, (g.gf(top) * ta + g.gf(bottom) * ba) / a, (g.bf(top) * ta + g.bf(bottom) * ba) / a, a)
    }

    /** How much of a pixel a shape [d] px away from its center covers. */
    fun cov(d: Float) = g.cl(0.5f - d)

    /** Whether glyph [gl] has a pixel in column [col] (0..2), row [row] (0..4). */
    fun bit(gl: Int, col: Int, row: Int): Boolean =
        col in 0..2 && row in 0..4 && ((B2_FONT[gl] shr ((4 - row) * 3 + (2 - col))) and 1) == 1

    /** Glyph [gl] stretched over the box at ([x0], [y0]): 1 on a pixel of the glyph. */
    fun glyph(gl: Int, x: Float, y: Float, x0: Float, y0: Float, w: Float, h: Float): Float {
        val lx = (x - x0) / w * 3f; val ly = (y - y0) / h * 5f
        if (lx < 0f || ly < 0f || lx >= 3f || ly >= 5f) return 0f
        return if (bit(gl, lx.toInt(), ly.toInt())) 1f else 0f
    }

    /** A line of glyphs centered at ([mx], [my]), letters [h] high: 1 on a glyph pixel. */
    fun word(word: IntArray, x: Float, y: Float, mx: Float, my: Float, h: Float): Float {
        val adv = h * 0.8f
        val x0 = mx - adv * word.size / 2f
        val i = floor((x - x0) / adv).toInt()
        if (i < 0 || i >= word.size) return 0f
        return glyph(word[i], x, y, x0 + i * adv + adv * 0.1f, my - h / 2f, h * 0.6f, h)
    }

    /** Signed distance (px) to a box of half sizes [hw], [hh] around the origin. */
    fun box(dx: Float, dy: Float, hw: Float, hh: Float) = max(kotlin.math.abs(dx) - hw, kotlin.math.abs(dy) - hh)
    fun mod(a: Float, m: Float) = a - m * floor(a / m)
    fun least(a: Float, b: Float, c: Float, d: Float) = min(min(a, b), min(c, d))
}

/** A batch 2 effect as a pass: [make] once per frame; "Strength" mixes it with the picture as it was, a "turn" setting turns the whole pattern around the center. */
internal fun Gx.b2(make: B2.() -> B2Px): PassFn? {
    if (amt <= 0f) return null
    return PassFn { src, dst ->
        val b = B2(this, src); val tn = b.tn
        val f = make(b)
        val k = cl(amt)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val s = src[i]
            val dx = x + 0.5f - cx; val dy = y + 0.5f - cy
            val o = if (tn.on) f.at(cx + tn.x(dx, dy), cy + tn.y(dx, dy), s) else f.at(x + 0.5f, y + 0.5f, s)
            if (k >= 1f) { dst[i] = o; continue }
            val sa = (s ushr 24) / 255f * (1f - k); val oa = (o ushr 24) / 255f * k
            val a = sa + oa
            if (a <= 0.001f) continue
            dst[i] = rgb((a * 255f + 0.5f).toInt(), (rf(s) * sa + rf(o) * oa) / a, (gf(s) * sa + gf(o) * oa) / a, (bf(s) * sa + bf(o) * oa) / a)
        }
    }
}
