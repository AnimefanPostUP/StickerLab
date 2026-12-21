package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Filters, part 3 (docs/effect-ideas/02-filter.md): retro screens (CGA, EGA, amber and green monitors),
 * projection looks, movie grades and moods, and display faults (dead backlight, banding, interlace,
 * pull-down judder, CRT warm-up, gamma mismatch). GPU ports: GpuRecolorsExt6.kt (keep them in step).
 */

/** S-curve contrast: [k] > 0 steepens, [k] < 0 flattens, 0 keeps [v]. */
private fun f3c(v: Float, k: Float): Float {
    val c = if (v < 0f) 0f else if (v > 1f) 1f else v
    return v + (c * c * (3f - 2f * c) - c) * k
}

/** The graded channels mixed into [c] by [k]: alpha stays. */
private fun Gx.f3Fin(c: Int, r: Float, g: Float, b: Float, k: Float): Int =
    rgb(A(c), rf(c) + (r - rf(c)) * k, gf(c) + (g - gf(c)) * k, bf(c) + (b - bf(c)) * k)

private fun f3l(r: Float, g: Float, b: Float) = 0.299f * r + 0.587f * g + 0.114f * b

private val F3_BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

/** Ordered-dither threshold 0..1 of the 4×4 Bayer matrix. */
private fun f3Bayer(x: Int, y: Int) = (F3_BAYER[(y and 3) * 4 + (x and 3)] + 0.5f) / 16f

/** 0xRRGGBB colors as a flat r, g, b (0..1) array. */
private fun f3Pal(vararg c: Int) = FloatArray(c.size * 3) { i -> ((c[i / 3] shr (16 - 8 * (i % 3))) and 0xFF) / 255f }

/** Offset (×3) of the color of [pal] nearest to (r, g, b), weighted 2:4:3. */
private fun f3Near(pal: FloatArray, r: Float, g: Float, b: Float): Int {
    var best = 0; var bd = Float.MAX_VALUE; var k = 0
    while (k < pal.size) {
        val dr = pal[k] - r; val dg = pal[k + 1] - g; val db = pal[k + 2] - b
        val d = 2f * dr * dr + 4f * dg * dg + 3f * db * db
        if (d < bd) { bd = d; best = k }
        k += 3
    }
    return best
}

private val F3_CGA_CMW = f3Pal(0x000000, 0xFF55FF, 0x55FFFF, 0xFFFFFF)
private val F3_CGA_RGY = f3Pal(0x000000, 0xFF5555, 0x55FF55, 0xFFFF55)
private val F3_EGA = f3Pal(
    0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xAA5500, 0xAAAAAA,
    0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF,
)

/** Halftone dot (0..1 coverage) of an ink [ink] on a screen of [cell] px turned by (ca, sa), shifted by (ox, oy). */
private fun f3Dot(x: Float, y: Float, ox: Float, oy: Float, ca: Float, sa: Float, cell: Float, ink: Float): Float {
    if (ink <= 0.002f) return 0f
    val px = x + ox; val py = y + oy
    val u0 = (px * ca + py * sa) / cell; val v0 = (-px * sa + py * ca) / cell
    val fx = u0 - floor(u0) - 0.5f; val fy = v0 - floor(v0) - 0.5f
    val d = sqrt(fx * fx + fy * fy)
    val rr = sqrt(min(ink, 1f)) * 0.72f; val aa = 0.8f / cell
    val k = ((d - (rr - aa)) / (2f * aa)).let { if (it < 0f) 0f else if (it > 1f) 1f else it }
    return 1f - k * k * (3f - 2f * k)
}

internal fun GenReg.filter3Fx() {
    val F = ModGroup.FILTER

    // ---- retro screens -----------------------------------------------------------------------------
    fx(
        ModType.CGA_CYMA, "CGA Cyan Magenta", F, "Black, cyan, magenta and white only, with an ordered dither.",
        listOf(
            amount("Strength", 1f), f("dither", "Dither", 0f, 1f, 0.5f),
            ch("pal", "Palette", 0, "Cyan / magenta", "Red / green / yellow"), f("bright", "Brightness", -1f, 1f, 0f),
        ),
        recolor {
            val pal = if (i("pal") == 1) F3_CGA_RGY else F3_CGA_CMW
            val dA = p("dither") * 0.45f; val br = p("bright") * 0.2f; val k = amt; val hs = FloatArray(3)
            PixFn { c, x, y ->
                hsv(c, hs)
                val l = lum(c) + (f3Bayer(x, y) - 0.5f) * dA + br
                val j = when {
                    l < 0.2f -> 0
                    l > 0.8f && hs[1] < 0.45f -> 9
                    hs[1] < 0.22f -> if (l < 0.55f) 3 else 6
                    hs[0] > 0.11f && hs[0] < 0.2f -> if (l > 0.5f) 9 else 3
                    hs[0] <= 0.11f || hs[0] > 0.72f -> 3
                    else -> 6
                }
                f3Fin(c, pal[j], pal[j + 1], pal[j + 2], k)
            }
        },
    )
    fx(
        ModType.EGA_SIXTEEN, "EGA Sixteen", F, "The 16-color EGA palette with an ordered dither.",
        listOf(amount("Strength", 1f), f("dither", "Dither", 0f, 1f, 0.6f), size("Dither size", 0.1f)),
        recolor {
            val dA = p("dither") * 0.3f; val k = amt
            val cell = max(1, ((0.001f + p("size") * 0.008f) * u).toInt())
            PixFn { c, x, y ->
                val d = (f3Bayer(x / cell, y / cell) - 0.5f) * dA
                val j = f3Near(F3_EGA, rf(c) + d, gf(c) + d, bf(c) + d)
                f3Fin(c, F3_EGA[j], F3_EGA[j + 1], F3_EGA[j + 2], k)
            }
        },
    )
    fx(
        ModType.AMBER_MONITOR, "Amber Monitor", F, "Orange phosphor monochrome with a slight glow and scanlines.",
        listOf(amount("Strength", 1f), f("glow", "Glow", 0f, 1f, 0.5f), f("scan", "Scanlines", 0f, 1f, 0.4f), speed("Flicker / loop", 0, 8, 0)),
        recolor {
            val ph = col("phos"); val pr = rf(ph); val pg = gf(ph); val pb = bf(ph)
            val scan = p("scan") * 0.45f; val per = max(2f, u * 0.006f); val gl = p("glow") * 0.45f; val k = amt
            val gain = if (sp == 0) 1f else 1f - 0.07f * pulse(n * 3)
            PixFn { c, _, y ->
                val v = f3c(lum(c), 0.35f)
                val line = 1f - scan * (0.5f - 0.5f * cos(TAU * (y + 0.5f) / per))
                val hi = v * v * v * gl
                val m = line * gain
                f3Fin(c, (0.03f + v * pr) * m + hi, (0.012f + v * pg) * m + hi * 0.8f, v * pb * m + hi * 0.45f, k)
            }
        },
        colors = listOf(col("phos", "Phosphor", 0xFFFFA020)),
    )
    fx(
        ModType.GREEN_PHOSPHOR, "Green Phosphor", F, "A green screen whose refresh beam leaves a faint glowing trail.",
        listOf(amount("Strength", 1f), f("trail", "Trail length", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Refresh sweeps / loop", 0, 6, 1)),
        recolor {
            val ph = col("phos"); val pr = rf(ph); val pg = gf(ph); val pb = bf(ph)
            val len = 0.04f + p("trail") * 0.45f; val top = bounds.top; val bh = max(1f, bounds.height())
            val beam = fr(sp * t); val k = amt; val still = sp == 0
            PixFn { c, _, y ->
                val v = f3c(lum(c), 0.3f)
                val boost = if (still) 0.15f else exp(-fr(beam - (y + 0.5f - top) / bh) / len) * 0.45f
                val base = v * (0.8f + boost)
                f3Fin(c, pr * base + boost * v * 0.1f, 0.02f + pg * base + boost * v * 0.25f, pb * base + boost * v * 0.1f, k)
            }
        },
        colors = listOf(col("phos", "Phosphor", 0xFF33FF66)),
    )

    // ---- projection --------------------------------------------------------------------------------
    fx(
        ModType.PROJECTOR_HOTSPOT, "Projector Hotspot", F, "A bright center that falls off toward the edges, like an old classroom projector.",
        listOf(amount("Strength", 0.8f), size("Spot size", 0.4f), f("flicker", "Flicker", 0f, 1f, 0.4f), speed("Flicker / loop", 0, 8, 2)),
        recolor {
            val r0 = max(1f, rad * (0.5f + p("size") * 1.3f)); val inv = 1f / (r0 * r0)
            val fl = if (sp == 0) 0f else (hash(step(n * 8), 5) - 0.5f) * p("flicker") * 0.25f; val k = amt
            PixFn { c, x, y ->
                val dx = x + 0.5f - cx; val dy = y + 0.5f - cy
                val fall = exp(-(dx * dx + dy * dy) * inv); val e = 1f - fall
                val gain = (0.55f + 0.75f * fall) * (1f + fl)
                f3Fin(c, (0.06f + rf(c) * 0.9f) * gain + e * 0.04f, (0.06f + gf(c) * 0.9f) * gain + e * 0.01f, (0.06f + bf(c) * 0.9f) * gain - e * 0.05f, k)
            }
        },
    )
    fx(
        ModType.OVERHEAD_SHEET, "Overhead Transparency", F, "Translucent marker colors lit from behind, with faint wipe smudges.",
        listOf(amount("Strength", 0.8f), f("ink", "Ink density", 0f, 1f, 0.5f), f("smudge", "Smudges", 0f, 1f, 0.5f)),
        recolor {
            val ink = 0.45f + p("ink") * 0.5f; val smd = p("smudge") * 0.2f; val sc = max(2f, u * 0.12f); val k = amt
            PixFn { c, x, y ->
                val l = lum(c)
                val r0 = l + (rf(c) - l) * 1.35f; val g0 = l + (gf(c) - l) * 1.35f; val b0 = l + (bf(c) - l) * 1.35f
                val s = (noise(x / (sc * 3f), y / sc, 3) - 0.5f) * smd
                f3Fin(c, 1f - (1f - r0) * ink + s, 1f - (1f - g0) * ink + s, 1f - (1f - b0) * ink + s * 0.8f + 0.03f, k)
            }
        },
    )

    // ---- movie grades ------------------------------------------------------------------------------
    fx(
        ModType.PASTEL_STORYBOOK, "Wes Pastel Symmetry", F, "Soft salmon, mint and mustard palette with flat, even light.",
        listOf(amount("Strength", 0.8f), f("flat", "Flat light", 0f, 1f, 0.6f)),
        recolor {
            val hs = FloatArray(3); val cs = intArrayOf(col("c1"), col("c2"), col("c3"))
            val ph = FloatArray(3) { hsv(cs[it], hs)[0] }
            val pr = FloatArray(3) { rf(cs[it]) }; val pg = FloatArray(3) { gf(cs[it]) }; val pb = FloatArray(3) { bf(cs[it]) }
            val pl = FloatArray(3) { max(0.05f, lum(cs[it])) }
            val flat = p("flat"); val k = amt
            PixFn { c, _, _ ->
                hsv(c, hs); val l = lum(c)
                val fl = 0.6f + (l - 0.5f) * (1f - flat * 0.6f)
                var tr = 0f; var tg = 0f; var tb = 0f; var ws = 0f
                for (j in 0 until 3) {
                    val wj = exp(-hueDist(hs[0], ph[j]) * 18f)
                    val q = fl / pl[j]
                    tr += pr[j] * q * wj; tg += pg[j] * q * wj; tb += pb[j] * q * wj; ws += wj
                }
                tr /= ws; tg /= ws; tb /= ws
                val sc = min(1f, hs[1] * 1.5f) * 0.85f
                f3Fin(c, fl + (tr - fl) * sc, fl + (tg - fl) * sc, fl + (tb - fl) * sc, k)
            }
        },
        colors = listOf(col("c1", "Salmon", 0xFFF2A38C), col("c2", "Mint", 0xFFA8DCC4), col("c3", "Mustard", 0xFFE0B84A)),
    )
    fx(
        ModType.TEAL_ORANGE_BLOCK, "Teal Orange Blockbuster", F, "Teal shadows against orange skin tones, the classic action grade.",
        listOf(amount("Strength", 0.8f), f("split", "Split", 0f, 1f, 0.6f), f("contrast", "Contrast", 0f, 1f, 0.5f)),
        recolor {
            val hs = FloatArray(3); val tc = col("teal"); val oc = col("orange")
            val tr = rf(tc) - 0.5f; val tg = gf(tc) - 0.5f; val tb = bf(tc) - 0.5f
            val orr = rf(oc) - 0.5f; val og = gf(oc) - 0.5f; val ob = bf(oc) - 0.5f
            val split = p("split") * 0.5f; val con = p("contrast") * 0.6f; val k = amt
            PixFn { c, _, _ ->
                hsv(c, hs); val l = lum(c)
                val sh = (1f - sm(0f, 0.6f, l)) * split; val hi = sm(0.4f, 1f, l) * split
                val skin = (1f - sm(0.03f, 0.1f, hueDist(hs[0], 0.07f))) * hs[1]
                var r = f3c(rf(c), con) + tr * sh + orr * hi + skin * 0.08f
                var g = f3c(gf(c), con) + tg * sh + og * hi + skin * 0.02f
                var b = f3c(bf(c), con) + tb * sh + ob * hi - skin * 0.06f
                val l2 = f3l(r, g, b)
                r = l2 + (r - l2) * 1.15f; g = l2 + (g - l2) * 1.15f; b = l2 + (b - l2) * 1.15f
                f3Fin(c, r, g, b, k)
            }
        },
        colors = listOf(col("teal", "Shadows", 0xFF0E6E78), col("orange", "Highlights", 0xFFF08A3C)),
    )
    fx(
        ModType.BLEACH_NOIR, "Bleach Noir", F, "Almost monochrome, with hard shadows and a hint of color.",
        listOf(amount("Strength", 0.9f), f("crush", "Shadow crush", 0f, 1f, 0.5f), f("hint", "Color hint", 0f, 1f, 0.2f)),
        recolor {
            val lo = p("crush") * 0.3f; val hi = 1f - p("crush") * 0.12f; val hint = p("hint"); val k = amt
            PixFn { c, _, _ ->
                val l = lum(c); val v = f3c(sm(lo, hi, l), 0.8f)
                f3Fin(c, (v + (rf(c) - l) * hint) * 0.98f, v + (gf(c) - l) * hint, (v + (bf(c) - l) * hint) * 1.02f, k)
            }
        },
    )
    fx(
        ModType.FADED_POSTCARD, "Faded Postcard", F, "Sun-faded cyan shift, stronger toward the edges, with warm paper highlights.",
        listOf(amount("Strength", 0.8f), f("fade", "Fading", 0f, 1f, 0.6f), f("warm", "Paper warmth", 0f, 1f, 0.5f)),
        recolor {
            val fd = p("fade"); val wm = p("warm") * 0.6f; val pap = col("paper")
            val ppr = rf(pap); val ppg = gf(pap); val ppb = bf(pap); val k = amt
            PixFn { c, x, y ->
                val dx = (x + 0.5f - cx) / rad; val dy = (y + 0.5f - cy) / rad
                val fe = fd * (0.65f + 0.55f * sm(0.1f, 1.5f, dx * dx + dy * dy))
                var r = rf(c) * (1f - 0.32f * fe) + 0.06f * fe
                var g = gf(c) * (1f - 0.12f * fe) + 0.08f * fe
                var b = bf(c) * (1f - 0.05f * fe) + 0.12f * fe
                val l = f3l(r, g, b); val ds = 1f - 0.4f * fe
                r = l + (r - l) * ds; g = l + (g - l) * ds; b = l + (b - l) * ds
                val hw = sm(0.5f, 1f, l) * wm
                f3Fin(c, r + (ppr - r) * hw, g + (ppg - g) * hw, b + (ppb - b) * hw, k)
            }
        },
        colors = listOf(col("paper", "Paper", 0xFFF6E2BE)),
    )
    fx(
        ModType.VINTAGE_MAGAZINE, "Vintage Magazine", F, "Yellowed paper and CMYK halftone dots printed slightly out of register.",
        listOf(amount("Strength", 0.85f), size("Dot size", 0.25f), f("mis", "Misregistration", 0f, 1f, 0.4f), f("yellow", "Yellowing", 0f, 1f, 0.5f)),
        recolor {
            val cell = max(2f, u * (0.004f + p("size") * 0.014f)); val ms = p("mis") * u * 0.006f; val yl = p("yellow")
            val ang = floatArrayOf(15f, 75f, 0f, 45f)
            val ca = FloatArray(4) { cos(Math.toRadians(ang[it].toDouble())).toFloat() }
            val sa = FloatArray(4) { sin(Math.toRadians(ang[it].toDouble())).toFloat() }
            val ppr = 1f - yl * 0.06f; val ppg = 1f - yl * 0.11f; val ppb = 1f - yl * 0.26f; val k = amt
            PixFn { c, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                val ic = 1f - rf(c); val im = 1f - gf(c); val iy = 1f - bf(c)
                val kk = min(ic, min(im, iy)) * 0.85f
                val dC = f3Dot(px, py, ms, 0f, ca[0], sa[0], cell, ic - kk)
                val dM = f3Dot(px, py, 0f, ms * 0.7f, ca[1], sa[1], cell, im - kk)
                val dY = f3Dot(px, py, -ms * 0.6f, -ms * 0.5f, ca[2], sa[2], cell, iy - kk)
                val dK = 1f - f3Dot(px, py, 0f, 0f, ca[3], sa[3], cell, kk) * 0.9f
                f3Fin(c, ppr * (1f - dC * 0.9f) * dK, ppg * (1f - dM * 0.9f) * dK, ppb * (1f - dY * 0.9f) * dK, k)
            }
        },
    )
    fx(
        ModType.GRITTY_STREET, "Gritty Street", F, "Desaturated and contrasty with a green shadow tint and coarse grain.",
        listOf(amount("Strength", 0.8f), f("tint", "Shadow tint", 0f, 1f, 0.6f), f("grit", "Grain", 0f, 1f, 0.5f), speed("Grain flicker", 0, 8, 2)),
        recolor {
            val tint = p("tint"); val grit = p("grit") * 0.14f; val gc = max(1f, u * 0.0018f)
            val frame = if (sp == 0) 0 else step(n * 4); val k = amt
            PixFn { c, x, y ->
                val l = lum(c)
                var r = f3c(l + (rf(c) - l) * 0.55f, 0.85f); var g = f3c(l + (gf(c) - l) * 0.55f, 0.85f); var b = f3c(l + (bf(c) - l) * 0.55f, 0.85f)
                val sh = (1f - l) * (1f - l) * tint; val hi = sm(0.6f, 1f, l) * tint
                val gr = (hash(floor(x / gc).toInt(), floor(y / gc).toInt(), 11 + frame * 7) - 0.5f) * grit * (0.6f + 0.4f * (1f - l))
                r += -0.03f * sh + 0.03f * hi + gr; g += 0.07f * sh + 0.03f * hi + gr; b += -0.01f * sh - 0.02f * hi + gr
                f3Fin(c, r, g, b, k)
            }
        },
    )
    fx(
        ModType.DREAMSCAPE_PASTEL, "Dreamscape Pastel", F, "Milky colors with lilac shadows and peach highlights, gently drifting.",
        listOf(amount("Strength", 0.8f), f("milk", "Milkiness", 0f, 1f, 0.6f), speed("Drift / loop", 0, 4, 1)),
        recolor {
            val sc = col("shadow"); val hc = col("high")
            val sr = rf(sc); val sg = gf(sc); val sb = bf(sc); val hr = rf(hc); val hg = gf(hc); val hb = bf(hc)
            val milk = p("milk"); val ph = sp * t; val k = amt
            PixFn { c, x, y ->
                val wv = 0.5f + 0.5f * sin(TAU * ((x + 0.5f - cx) / rad * 0.35f + (y + 0.5f - cy) / rad * 0.25f - ph))
                val mk = milk * (0.25f + 0.2f * wv)
                val l = lum(c)
                var r = l + (rf(c) - l) * 0.7f; var g = l + (gf(c) - l) * 0.7f; var b = l + (bf(c) - l) * 0.7f
                r += (1f - r) * mk; g += (1f - g) * mk; b += (1f - b) * mk
                val sw = (1f - l) * (1f - l) * 0.6f; val hw = sm(0.45f, 1f, l) * 0.3f
                r += (sr - r) * sw + (hr - r) * hw; g += (sg - g) * sw + (hg - g) * hw; b += (sb - b) * sw + (hb - b) * hw
                f3Fin(c, r, g, b, k)
            }
        },
        colors = listOf(col("shadow", "Shadows", 0xFFB49AD6), col("high", "Highlights", 0xFFFFC9A8)),
    )
    fx(
        ModType.ANIME_SKY_GRADE, "Anime Sky Grade", F, "Crisp, saturated azure blues and bright clean whites.",
        listOf(amount("Strength", 0.85f), f("sky", "Sky boost", 0f, 1f, 0.7f), f("white", "Clean whites", 0f, 1f, 0.6f)),
        recolor {
            val hs = FloatArray(3); val sky = p("sky"); val wh = p("white"); val k = amt
            PixFn { c, _, _ ->
                hsv(c, hs)
                val bw = 1f - sm(0.06f, 0.17f, hueDist(hs[0], 0.6f))
                val h2 = hs[0] + (0.585f - hs[0]) * bw * 0.5f
                val s2 = cl(hs[1] * 1.1f + bw * sky * 0.9f * hs[1] * (1f - hs[1]))
                val o = fromHsv(h2, s2, hs[2] * (1f + 0.04f * bw * sky))
                val ww = sm(0.68f, 0.92f, lum(c)) * (1f - s2) * wh
                val r = rf(o); val g = gf(o); val b = bf(o)
                f3Fin(c, f3c(r + (1f - r) * ww, 0.25f), f3c(g + (1f - g) * ww, 0.25f), f3c(b + (1f - b) * ww, 0.25f), k)
            }
        },
    )
    fx(
        ModType.COZY_LAMP, "Cozy Lamp Grade", F, "Warm yellow light with soft orange shadows, brighter near the lamp.",
        listOf(amount("Strength", 0.8f), f("warm", "Warmth", 0f, 1f, 0.6f), f("glow", "Lamp falloff", 0f, 1f, 0.4f), speed("Flicker / loop", 0, 6, 0)),
        recolor {
            val lc = col("lamp"); val lr = rf(lc) * 1.12f; val lg = gf(lc) * 1.12f; val lb = bf(lc) * 1.12f
            val warm = p("warm"); val glow = p("glow")
            val r0 = max(1f, rad * 1.4f); val inv = 1f / (r0 * r0)
            val flk = if (sp == 0) 0f else tnoise(n, 0.37f) * 0.05f; val k = amt
            PixFn { c, x, y ->
                val dx = x + 0.5f - cx; val dy = y + 0.5f - cy
                val fall = exp(-(dx * dx + dy * dy) * inv)
                val gain = (1f + glow * (0.6f * fall - 0.3f)) * (1f + flk)
                val l = lum(c)
                val hw = sm(0.2f, 1f, l) * warm; val sw = (1f - l) * (1f - l) * warm * 0.6f
                val r = rf(c) * gain * (1f - hw + lr * hw) + sw * 0.16f
                val g = gf(c) * gain * (1f - hw + lg * hw) + sw * 0.06f
                val b = bf(c) * gain * (1f - hw + lb * hw)
                f3Fin(c, r, g, b, k)
            }
        },
        colors = listOf(col("lamp", "Lamp", 0xFFFFC27A)),
    )
    fx(
        ModType.OVERCAST_MOOD, "Overcast Mood", F, "Flat gray-blue light with muted color and slow cloud shade.",
        listOf(amount("Strength", 0.8f), f("clouds", "Cloud shade", 0f, 1f, 0.5f), speed("Drift / loop", 0, 4, 1)),
        recolor {
            val tc = col("tint"); val lt = max(0.05f, lum(tc))
            val mr = 0.65f + 0.35f * rf(tc) / lt; val mg = 0.65f + 0.35f * gf(tc) / lt; val mb = 0.65f + 0.35f * bf(tc) / lt
            val cs = p("clouds") * 0.3f; val sc = max(4f, rad * 0.9f); val still = sp == 0; val k = amt
            PixFn { c, x, y ->
                val l = lum(c)
                val nz = if (still) noise(x / sc, y / sc, 5) else loopNoise(x / sc, y / sc, n, 1.2f, 5)
                val gn = 1f - cs * nz
                val r = (0.5f + (l + (rf(c) - l) * 0.5f - 0.5f) * 0.72f) * mr * gn
                val g = (0.5f + (l + (gf(c) - l) * 0.5f - 0.5f) * 0.72f) * mg * gn
                val b = (0.5f + (l + (bf(c) - l) * 0.5f - 0.5f) * 0.72f) * mb * gn
                f3Fin(c, r, g, b, k)
            }
        },
        colors = listOf(col("tint", "Sky tint", 0xFF8C9AA8)),
    )
    fx(
        ModType.SUMMER_MEADOW_GRADE, "Studio Ghibli Summer", F, "Lush greens, creamy clouds and warm sunlit yellows.",
        listOf(amount("Strength", 0.8f), f("lush", "Lush greens", 0f, 1f, 0.7f), f("cream", "Creamy whites", 0f, 1f, 0.5f)),
        recolor {
            val hs = FloatArray(3); val cc = col("cream"); val cr = rf(cc); val cg = gf(cc); val cb = bf(cc)
            val lush = p("lush"); val cream = p("cream") * 0.5f; val k = amt
            PixFn { c, _, _ ->
                hsv(c, hs)
                val gw = 1f - sm(0.06f, 0.14f, hueDist(hs[0], 0.31f)); val yw = 1f - sm(0.04f, 0.1f, hueDist(hs[0], 0.14f))
                val s2 = cl(hs[1] * (1f + 0.4f * gw * lush + 0.3f * yw))
                val o = fromHsv(hs[0] + (0.3f - hs[0]) * gw * 0.3f, s2, hs[2] * (1f + 0.05f * yw))
                val hw = sm(0.65f, 1f, lum(c)) * (1f - s2) * cream
                val r = rf(o); val g = gf(o); val b = bf(o)
                f3Fin(c, r + (cr - r) * hw + 0.01f, g + (cg - g) * hw + 0.03f, b + (cb - b) * hw + 0.02f, k)
            }
        },
        colors = listOf(col("cream", "Cream", 0xFFFFF4DC)),
    )
    fx(
        ModType.DESERT_MIRAGE, "Desert Mirage", F, "Sandy tones, with a heat shimmer that shifts the color of the highlights.",
        listOf(amount("Strength", 0.8f), f("sand", "Sand tone", 0f, 1f, 0.6f), f("shimmer", "Shimmer", 0f, 1f, 0.6f), speed("Shimmer / loop", 0, 6, 2)),
        recolor {
            val scol = col("sand"); val ls = max(0.05f, lum(scol))
            val sr = rf(scol) / ls; val sg = gf(scol) / ls; val sb = bf(scol) / ls
            val sk = p("sand") * 0.55f; val shim = p("shimmer")
            val scx = max(2f, u * 0.09f); val scy = max(1f, u * 0.018f); val still = sp == 0; val k = amt
            PixFn { c, x, y ->
                val l = lum(c)
                var r = rf(c) + (sr * l - rf(c)) * sk; var g = gf(c) + (sg * l - gf(c)) * sk; var b = bf(c) + (sb * l - bf(c)) * sk
                val wv = if (still) noise(x / scx, y / scy, 9) else loopNoise(x / scx, y / scy, n, 1f, 9)
                val q = (wv - 0.5f) * 2f * sm(0.5f, 0.95f, l) * shim
                val m = 1f + q * 0.08f
                r = (r + q * 0.12f) * m; g = (g + q * 0.03f) * m; b = (b - q * 0.1f) * m
                f3Fin(c, r, g, b, k)
            }
        },
        colors = listOf(col("sand", "Sand", 0xFFD9B47A)),
    )
    fx(
        ModType.ARCTIC_CLEAN, "Arctic Clean", F, "Bright, clean blues and whites with crisp shadows.",
        listOf(amount("Strength", 0.8f), f("cool", "Coolness", 0f, 1f, 0.6f), f("crisp", "Crispness", 0f, 1f, 0.5f)),
        recolor {
            val cool = p("cool"); val crisp = p("crisp"); val k = amt
            PixFn { c, _, _ ->
                var r = rf(c) * (1f - 0.08f * cool) * 1.06f; var g = gf(c) * (1f - 0.01f * cool) * 1.06f; var b = (bf(c) * (1f + 0.08f * cool) + 0.02f * cool) * 1.06f
                val l = f3l(r, g, b)
                r = f3c(l + (r - l) * 0.85f, crisp * 0.7f); g = f3c(l + (g - l) * 0.85f, crisp * 0.7f); b = f3c(l + (b - l) * 0.85f, crisp * 0.7f)
                val sh = (1f - l).let { val q = if (it < 0f) 0f else it; q * q * q } * crisp
                val ww = sm(0.75f, 1f, l) * 0.5f
                r -= 0.04f * sh; g -= 0.01f * sh; b += 0.03f * sh
                f3Fin(c, r + (1f - r) * ww, g + (1f - g) * ww, b + (1f - b) * ww, k)
            }
        },
    )
    fx(
        ModType.MIDNIGHT_WASH, "Midnight Blue Wash", F, "Everything pulled into deep blue, like moonlit film.",
        listOf(amount("Strength", 0.85f), f("dark", "Darkness", 0f, 1f, 0.5f), f("keep", "Keep color", 0f, 1f, 0.3f), speed("Moon breaths / loop", 0, 4, 0)),
        recolor {
            val sc = col("shadow"); val mc = col("moon")
            val sr = rf(sc); val sg = gf(sc); val sb = bf(sc); val dr = rf(mc) - sr; val dg = gf(mc) - sg; val db = bf(mc) - sb
            val ex = 1f + p("dark") * 0.8f; val gain = (1f - p("dark") * 0.3f) * (if (sp == 0) 1f else 0.85f + 0.15f * pulse(n))
            val keep = p("keep") * 0.3f; val k = amt
            PixFn { c, _, _ ->
                val l = lum(c); val v = l.pow(ex) * gain
                f3Fin(c, sr + dr * v + (rf(c) - l) * keep, sg + dg * v + (gf(c) - l) * keep, sb + db * v + (bf(c) - l) * keep, k)
            }
        },
        colors = listOf(col("shadow", "Night", 0xFF060E26), col("moon", "Moonlight", 0xFF9DB6E8)),
    )
    fx(
        ModType.CANDY_SHOP_GRADE, "Candy Shop Grade", F, "Sugary sparkling highlights and lifted pink shadows.",
        listOf(amount("Strength", 0.8f), f("lift", "Pink lift", 0f, 1f, 0.6f), f("sparkle", "Sparkle", 0f, 1f, 0.4f), speed("Twinkles / loop", 0, 6, 2)),
        recolor {
            val pc = col("pink"); val sc = col("sugar")
            val pr = rf(pc); val pg = gf(pc); val pb = bf(pc); val sr = rf(sc); val sg = gf(sc); val sb = bf(sc)
            val lift = p("lift") * 0.6f; val thr = 1f - p("sparkle") * 0.25f; val cs = max(3f, u * 0.012f); val k = amt
            PixFn { c, x, y ->
                val l = lum(c)
                var r = l + (rf(c) - l) * 1.3f; var g = l + (gf(c) - l) * 1.3f; var b = l + (bf(c) - l) * 1.3f
                val sw = (1f - l) * (1f - l) * lift; val hw = sm(0.55f, 1f, l) * 0.5f
                r += (pr - r) * sw; g += (pg - g) * sw; b += (pb - b) * sw
                r += (sr - r) * hw; g += (sg - g) * hw; b += (sb - b) * hw
                if (thr < 1f && l > 0.5f) {
                    val gx = floor(x / cs).toInt(); val gy = floor(y / cs).toInt()
                    if (hash(gx, gy, 21) > thr) {
                        val lx = (x + 0.5f) / cs - gx - (0.2f + 0.6f * hash(gx, gy, 22))
                        val ly = (y + 0.5f) / cs - gy - (0.2f + 0.6f * hash(gx, gy, 23))
                        val d = min(1f, sqrt(lx * lx + ly * ly) * 2.5f)
                        val tw = if (sp == 0) 1f else 0.5f + 0.5f * sin(TAU * (sp * t + hash(gx, gy, 24)))
                        val q = (1f - d) * (1f - d) * (1f - d) * tw * sm(0.5f, 0.8f, l)
                        r += q; g += q; b += q
                    }
                }
                f3Fin(c, r, g, b, k)
            }
        },
        colors = listOf(col("pink", "Shadow pink", 0xFFF27BB5), col("sugar", "Sugar", 0xFFFFE8F4)),
    )
    fx(
        ModType.APOCALYPSE_ORANGE, "Apocalypse Orange", F, "A smoky orange sky cast over gray, ashen shadows.",
        listOf(amount("Strength", 0.85f), f("smoke", "Smoke", 0f, 1f, 0.5f), speed("Smoke drift / loop", 0, 4, 1)),
        recolor {
            val oc = col("sky"); val orr = rf(oc) * 1.3f; val og = gf(oc) * 1.3f; val ob = bf(oc) * 1.3f
            val hr = rf(oc) * 0.75f + 0.12f; val hg = gf(oc) * 0.75f + 0.12f; val hb = bf(oc) * 0.75f + 0.12f
            val smoke = p("smoke"); val top = bounds.top; val bh = max(1f, bounds.height())
            val sc = max(4f, rad * 0.7f); val still = sp == 0; val k = amt
            PixFn { c, x, y ->
                val l = lum(c)
                val hw = sm(0.15f, 0.95f, l) * 0.85f
                var r = l + (rf(c) - l) * 0.35f; var g = l + (gf(c) - l) * 0.35f; var b = l + (bf(c) - l) * 0.35f
                r += (l * orr - r) * hw; g += (l * og - g) * hw; b += (l * ob - b) * hw
                val vy = cl(1f - (y + 0.5f - top) / bh)
                val nz = if (still) noise(x / sc, y / sc, 13) else loopNoise(x / sc, y / sc, n, 1.3f, 13)
                val hz = smoke * (0.15f + 0.4f * vy) * (0.6f + 0.8f * nz)
                f3Fin(c, r + (hr - r) * hz, g + (hg - g) * hz, b + (hb - b) * hz, k)
            }
        },
        colors = listOf(col("sky", "Sky", 0xFFE8742A)),
    )
    fx(
        ModType.NUCLEAR_WINTER, "Nuclear Winter", F, "Cold gray-green ashen tones with falling ash flecks.",
        listOf(amount("Strength", 0.85f), f("ash", "Ash", 0f, 1f, 0.5f), speed("Ash falls / loop", 0, 4, 1)),
        recolor {
            val tc = col("tint"); val lt = max(0.05f, lum(tc))
            val mr = 0.5f + 0.5f * rf(tc) / lt; val mg = 0.5f + 0.5f * gf(tc) / lt; val mb = 0.5f + 0.5f * bf(tc) / lt
            val ash = p("ash") * 0.12f; val cs = max(3f, u * 0.014f)
            val left = bounds.left; val top = bounds.top
            val rows = max(1, (bounds.height() / cs + 0.5f).toInt()); val off = sp * t * rows * cs; val k = amt
            PixFn { c, x, y ->
                val l = lum(c); val v = 0.12f + l * 0.78f
                var r = v * mr + (rf(c) - l) * 0.15f; var g = v * mg + (gf(c) - l) * 0.15f; var b = v * mb + (bf(c) - l) * 0.15f
                if (ash > 0f) {
                    val xx = (x + 0.5f - left) / cs; val yy = (y + 0.5f - top - off) / cs
                    val gx = floor(xx).toInt(); val ry = floor(yy).toInt(); val row = Math.floorMod(ry, rows)
                    if (hash(gx, row, 31) > 1f - ash) {
                        val lx = xx - gx - (0.2f + 0.6f * hash(gx, row, 32)); val ly = yy - ry - (0.2f + 0.6f * hash(gx, row, 33))
                        val sz = 0.12f + 0.18f * hash(gx, row, 34)
                        val f = (1f - sm(sz * 0.5f, sz, sqrt(lx * lx + ly * ly))) * 0.9f
                        r += (0.85f - r) * f; g += (0.86f - g) * f; b += (0.84f - b) * f
                    }
                }
                f3Fin(c, r, g, b, k)
            }
        },
        colors = listOf(col("tint", "Ash tint", 0xFF9CA697)),
    )
    fx(
        ModType.HORROR_GREEN, "Horror Green", F, "Sickly green shadows, cold drained skin and dark corners.",
        listOf(amount("Strength", 0.85f), f("sick", "Sickness", 0f, 1f, 0.6f), f("vig", "Dark corners", 0f, 1f, 0.5f), speed("Breaths / loop", 0, 4, 0)),
        recolor {
            val hs = FloatArray(3); val sick = p("sick") * (if (sp == 0) 1f else 0.75f + 0.25f * pulse(n)); val vig = p("vig") * 0.6f; val k = amt
            PixFn { c, x, y ->
                hsv(c, hs); val l = lum(c)
                val skin = (1f - sm(0.03f, 0.1f, hueDist(hs[0], 0.06f))) * hs[1]
                val ds = 1f - (0.45f + 0.35f * skin)
                var r = l + (rf(c) - l) * ds - skin * 0.08f * sick; var g = l + (gf(c) - l) * ds + skin * 0.03f * sick; var b = l + (bf(c) - l) * ds + skin * 0.03f * sick
                val sh = (1f - l) * (1f - l) * sick
                r -= 0.05f * sh; g = (g + 0.06f * sh) * (1f + 0.06f * sick); b = (b - 0.04f * sh) * (1f - 0.08f * sick)
                val dx = (x + 0.5f - cx) / rad; val dy = (y + 0.5f - cy) / rad
                val vv = 1f - vig * sm(0.4f, 1.6f, dx * dx + dy * dy)
                f3Fin(c, f3c(r, 0.35f) * vv, f3c(g, 0.35f) * vv, f3c(b, 0.35f) * vv, k)
            }
        },
    )
    fx(
        ModType.GIALLO_RED, "Giallo Red", F, "Deep saturated reds with a theatrical blue fill light from the other side.",
        listOf(amount("Strength", 0.85f), f("red", "Red boost", 0f, 1f, 0.7f), f("fill", "Blue fill", 0f, 1f, 0.6f), ang(def = 0f), speed("Light turns / loop", 0, 4, 0)),
        recolor {
            val hs = FloatArray(3); val fc = col("fill"); val fr0 = rf(fc); val fg0 = gf(fc); val fb0 = bf(fc)
            val red = p("red"); val fill = p("fill")
            val a = Math.toRadians(p("angle").toDouble()).toFloat() + TAU * sp * t
            val ldx = cos(a); val ldy = sin(a); val k = amt
            PixFn { c, x, y ->
                hsv(c, hs); val l = lum(c)
                val rw = (1f - sm(0.04f, 0.12f, hueDist(hs[0], 0f))) * hs[1]
                val s2 = cl(hs[1] * (1f + red * 0.6f * rw) * (1f - 0.25f * (1f - rw)))
                val o = fromHsv(hs[0], s2, hs[2] * (1f - 0.15f * red * rw))
                val side = sm(-1.2f, 1.2f, ((x + 0.5f - cx) * ldx + (y + 0.5f - cy) * ldy) / rad)
                val fw = (1f - sm(0f, 0.65f, l)) * fill * (0.5f + 0.5f * (1f - side)) * 0.7f
                val kw = sm(0.3f, 1f, l) * side * fill * 0.25f
                val r = rf(o) + (fr0 - rf(o)) * fw + kw * 0.3f
                val g = gf(o) + (fg0 - gf(o)) * fw - kw * 0.1f
                val b = bf(o) + (fb0 - bf(o)) * fw - kw * 0.1f
                f3Fin(c, f3c(r, 0.5f), f3c(g, 0.5f), f3c(b, 0.5f), k)
            }
        },
        colors = listOf(col("fill", "Fill light", 0xFF2A3CC8)),
    )

    // ---- display faults ----------------------------------------------------------------------------
    fx(
        ModType.DEAD_BACKLIGHT, "Dead Backlight", F, "A very dim screen with faint detail, some edge bleed and failing flickers.",
        listOf(amount("Dimness", 0.8f), f("bleed", "Edge bleed", 0f, 1f, 0.5f), speed("Flickers / loop", 0, 6, 0)),
        recolor {
            val gain = 1f - amt * 0.88f; val ex = 1f + amt * 0.6f; val bleed = p("bleed") * 0.22f
            val fl = if (sp == 0) 0f else exp(-fr(n * t) * 14f) * 0.45f * amt * (0.4f + 0.6f * hash(step(n), 4))
            val l0 = bounds.left; val t0 = bounds.top; val r0 = bounds.right; val b0 = bounds.bottom
            val m = max(2f, 0.12f * min(bounds.width(), bounds.height()))
            PixFn { c, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                val de = max(0f, min(min(px - l0, r0 - px), min(py - t0, b0 - py)))
                val g0 = gain + fl + exp(-de / m) * bleed * (0.6f + 0.8f * noise(px / (m * 2f), py / (m * 2f), 17))
                rgb(A(c), rf(c).pow(ex) * g0 + 0.012f, gf(c).pow(ex) * g0 + 0.014f, bf(c).pow(ex) * g0 + 0.022f)
            }
        },
    )
    fx(
        ModType.COLOR_BANDING, "Color Banding", F, "Smooth gradients break into visible steps, which can crawl.",
        listOf(amount("Strength", 1f), n("levels", "Steps", 2, 32, 8, TrackHint.PLAIN), ch("mode", "Mode", 0, "Per channel", "Brightness only"), speed("Band crawl / loop", 0, 4, 0)),
        recolor {
            val lv = (i("levels") - 1).coerceAtLeast(1).toFloat(); val off = if (sp == 0) 0f else fr(sp * t)
            val luma = i("mode") == 1; val k = amt
            PixFn { c, _, _ ->
                if (luma) {
                    val l = lum(c); val d = (floor(l * lv + 0.5f + off) - off) / lv - l
                    f3Fin(c, rf(c) + d, gf(c) + d, bf(c) + d, k)
                } else {
                    f3Fin(c, (floor(rf(c) * lv + 0.5f + off) - off) / lv, (floor(gf(c) * lv + 0.5f + off) - off) / lv, (floor(bf(c) * lv + 0.5f + off) - off) / lv, k)
                }
            }
        },
    )
    fx(
        ModType.INTERLACE_COMB, "Interlace Combing", F, "Alternate lines shift sideways in opposite directions, as on an interlaced video in motion.",
        listOf(amount("Strength", 0.5f), f("lines", "Line height", 0f, 1f, 0.3f, TrackHint.WIDTH), speed("Swings / loop", 0, 6, 2)),
        warp {
            val lh = max(1f, u * (0.0015f + p("lines") * 0.008f)); val top = bounds.top
            val d = amt * u * 0.04f * (if (sp == 0) 1f else osc(n)) * 0.5f; val lt = -0.04f * amt
            WarpFn { x, y, o ->
                if (Math.floorMod(floor((y - top) / lh).toInt(), 2) == 1) { o[0] = x - d; o[3] = lt } else o[0] = x + d
            }
        },
        clip = false,
    )
    fx(
        ModType.PULLDOWN_JUDDER, "Pull-Down Judder", F, "Pans the element with the uneven 3:2 rhythm of 24 fps film on a 60 Hz screen.",
        listOf(amount("Pan distance", 0.5f), n("frames", "Film frames / loop", 4, 48, 12, TrackHint.PLAIN), speed("Pans / loop", 1, 4, 1), ch("axis", "Direction", 0, "Sideways", "Up and down")),
        warp {
            val groups = (i("frames") / 2).coerceAtLeast(1); val ti = step(groups * 5)
            val fi = 2 * (ti / 5) + (if (ti % 5 < 3) 0 else 1)
            val pos = amt * u * 0.12f * sin(TAU * sp * (fi / (2f * groups)))
            val ox = if (i("axis") == 1) 0f else pos; val oy = if (i("axis") == 1) pos else 0f
            WarpFn { x, y, o -> o[0] = x - ox; o[1] = y - oy }
        },
        clip = false,
    )
    fx(
        ModType.CRT_WARMUP, "Cathode Ray Warm-Up", F, "Starts as a thin horizontal line that opens to the full picture (and collapses back).",
        reveal(f("line", "Line time", 0.1f, 0.8f, 0.4f), soft(0.3f)),
        mask {
            val f = rev.first
            when {
                f <= 0.001f -> MaskFn { _, _ -> 0f }
                f >= 0.999f -> MaskFn { _, _ -> 1f }
                else -> {
                    val s = 0.5f + p("soft") * 0.04f * u; val lp = p("line")
                    val hx = max(cx - bounds.left, bounds.right - cx) + s; val hy = max(cy - bounds.top, bounds.bottom - cy) + s
                    val lineH = max(1f, u * 0.004f)
                    val ww = hx * sm(0f, lp, f); val hh = lineH + (hy - lineH) * sm(lp * 0.8f, 1f, f)
                    MaskFn { x, y -> sm(-s, s, ww - abs(x - cx)) * sm(-s, s, hh - abs(y - cy)) }
                }
            }
        },
    )
    fx(
        ModType.GAMMA_MISMATCH, "Gamma Mismatch", F, "The image looks too dark or too light, as on the wrong display profile.",
        listOf(amount("Strength", 0.5f), ch("mode", "Mode", 0, "Too dark", "Too light", "Swinging"), f("skew", "Channel skew", 0f, 1f, 0.3f), speed("Swings / loop", 0, 4, 1)),
        recolor {
            val e = when (i("mode")) { 0 -> amt; 1 -> -amt; else -> amt * osc(n) }
            val gm = 2f.pow(e * 1.3f); val sk = p("skew") * 0.15f
            val gr = gm * (1f + sk); val gg = gm; val gb = gm * (1f - sk)
            PixFn { c, _, _ -> rgb(A(c), rf(c).pow(gr), gf(c).pow(gg), bf(c).pow(gb)) }
        },
    )
}
