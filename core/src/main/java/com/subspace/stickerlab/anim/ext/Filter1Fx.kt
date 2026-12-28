package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** S-curve contrast: [k] > 0 steepens, [k] < 0 flattens, 0 keeps [v]. */
private fun f1Curve(v: Float, k: Float): Float {
    val c = if (v < 0f) 0f else if (v > 1f) 1f else v
    return v + (c * c * (3f - 2f * c) - c) * k
}

/** The graded channels ([r], [g], [b], 0..1) mixed into [c] by [k]: alpha stays. */
private fun Gx.f1Fin(c: Int, r: Float, g: Float, b: Float, k: Float): Int =
    rgb(A(c), rf(c) + (r - rf(c)) * k, gf(c) + (g - gf(c)) * k, bf(c) + (b - bf(c)) * k)

/** Squared distance of a pixel from the center in radii (0 in the middle, about 1 at the radius). */
private fun Gx.f1Dist2(x: Int, y: Int): Float {
    val dx = (x + 0.5f - cx) / rad; val dy = (y + 0.5f - cy) / rad
    return dx * dx + dy * dy
}

/** Alpha-weighted average of five samples (center and four neighbours [o] px away): a cheap soft focus. */
private fun Gx.f1Soft5(src: IntArray, px: Float, py: Float, o: Float): Int {
    var sa = 0f; var sr = 0f; var sg = 0f; var sb = 0f
    for (q in 0 until 5) {
        val ox = when (q) { 1 -> -o; 2 -> o; else -> 0f }
        val oy = when (q) { 3 -> -o; 4 -> o; else -> 0f }
        val v = sample(src, px + ox, py + oy)
        val a = A(v).toFloat()
        sa += a; sr += R(v) * a; sg += G(v) * a; sb += B(v) * a
    }
    if (sa <= 0.5f) return 0
    return Px.argb((sa / 5f + 0.5f).toInt(), (sr / sa + 0.5f).toInt(), (sg / sa + 0.5f).toInt(), (sb / sa + 0.5f).toInt())
}

/** The color setting [key] as r, g, b; as added exactly ([r], [g], [b]), which need not be whole 1/255ths. */
internal fun Gx.toneOf(key: String, r: Float, g: Float, b: Float): FloatArray {
    val c = col(key)
    return if (c == m.spec.color(key)?.default) floatArrayOf(r, g, b) else floatArrayOf(rf(c), gf(c), bf(c))
}

/** A flash's brightness over its time [f] (0..1): up at once, then fading to nothing. */
internal fun Gx.flashPop(f: Float): Float = sm(0f, 0.08f, f) * exp(-max(0f, f - 0.08f) * 6f)

/** The direction [deg] × √2 (so 45° is 1, 1 exactly). */
internal fun sheenDir(deg: Float): FloatArray {
    if (deg == 45f) return floatArrayOf(1f, 1f)
    val a = Math.toRadians(deg.toDouble())
    return floatArrayOf((kotlin.math.cos(a) * 1.4142135623730951).toFloat(), (kotlin.math.sin(a) * 1.4142135623730951).toFloat())
}

/** Where the newsreel's scratches of step [st] are (x); those that are not there far outside. */
internal fun Gx.scratchLines(st: Int, scr: Float): FloatArray {
    val cnt = i("lines")
    return FloatArray(6) { k ->
        val on = k < cnt && hash(st, 3 + 2 * k) < scr * (if (k == 0) 1f else if (k == 1) 0.6f else 0.8f)
        if (on) bounds.left + hash(st, 2 + 2 * k) * bounds.width() else -1e6f
    }
}

/** Polaroid casts: what is added everywhere (r, g, b) and to the highlights (r, g, b). */
internal val F1_CASTS = arrayOf(
    floatArrayOf(0.01f, 0.03f, -0.02f, 0.03f, 0.04f, -0.09f),
    floatArrayOf(-0.03f, 0.01f, 0.05f, -0.05f, 0.01f, 0.04f),
    floatArrayOf(0.04f, -0.02f, 0.02f, 0.03f, -0.03f, 0.01f),
    FloatArray(6),
)

/** Lomo casts: how much more or less of r, g, b the bright parts have. */
internal val F1_LOMO = arrayOf(floatArrayOf(0.06f, 0f, -0.08f), floatArrayOf(-0.08f, 0f, 0.08f), floatArrayOf(-0.08f, 0.06f, -0.08f), FloatArray(3))

/** Which of the strong, middle and weak channel of redscale film goes to r, g, b. */
internal val F1_SCALES = arrayOf(intArrayOf(0, 1, 2), intArrayOf(2, 1, 0), intArrayOf(1, 0, 2), intArrayOf(1, 2, 0))

fun GenReg.filter1Fx() {
    val g = EffectGroup.FILTER

    // 1 -----------------------------------------------------------------------------------------
    fx(
        EffectType.KODA_MEMORY, "Kodachrome Memory", g, "Rich reds and deep blues with warm shadows, like old slide film.",
        listOf(amount("Strength", 0.8f), f("warmth", "Shadow warmth", 0f, 1f, 0.5f), f("sat", "Saturation", 0f, 2f, 1.3f), f("contrast", "Contrast", 0f, 1f, 0.5f)),
        recolor {
            val k = amt; val wm = p("warmth"); val sa = p("sat"); val ct = p("contrast")
            PixFn { c, _, _ ->
                val l = lum(c)
                var r = l + (rf(c) - l) * sa; var gg = l + (gf(c) - l) * sa; var b = l + (bf(c) - l) * sa
                r += max(0f, r - max(gg, b)) * 0.25f
                b -= max(0f, b - max(r, gg)) * 0.12f
                r = f1Curve(r, ct); gg = f1Curve(gg, ct); b = f1Curve(b, ct)
                val sh = (1f - l) * (1f - l) * 0.09f * wm
                f1Fin(c, r + sh, gg + sh * 0.35f, b - sh * 0.6f, k)
            }
        },
    )

    // 2 -----------------------------------------------------------------------------------------
    fx(
        EffectType.POLAROID_FADE, "Polaroid Fade", g, "Lifted blacks, creamy highlights and a green-yellow cast.",
        listOf(amount("Strength", 0.8f), f("lift", "Lifted blacks", 0f, 1f, 0.5f), ch("cast", "Color cast", 0, "Green-yellow", "Blue", "Pink", "None"), f("vignette", "Dark corners", 0f, 1f, 0f)),
        recolor {
            val k = amt; val lift = 0.02f + 0.12f * p("lift"); val cs = F1_CASTS[i("cast").coerceIn(0, 3)]; val vg = p("vignette")
            PixFn { c, x, y ->
                val l = lum(c)
                var r = l + (rf(c) - l) * 0.85f; var gg = l + (gf(c) - l) * 0.85f; var b = l + (bf(c) - l) * 0.85f
                r = lift + r * (1f - lift); gg = lift + gg * (1f - lift); b = lift + b * (1f - lift)
                val hi = sm(0.5f, 1f, l)
                r += cs[0] + hi * cs[3]
                gg += cs[1] + hi * cs[4]
                b += cs[2] + hi * cs[5]
                if (vg > 0f) { val v = 1f - vg * 0.8f * sm(0.2f, 1.1f, f1Dist2(x, y)); r *= v; gg *= v; b *= v }
                f1Fin(c, r, gg, b, k)
            }
        },
    )

    // 3 -----------------------------------------------------------------------------------------
    fx(
        EffectType.DAGUERREOTYPE, "Daguerreotype", g, "Silvery mirror-like monochrome with a bruised edge tone and a sweeping sheen.",
        listOf(amount("Strength", 0.9f), speed("Sheen sweeps / loop", 0, 4, 1), ang("angle", "Sheen direction", 45f), f("width", "Sheen width", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f")),
        recolor {
            val k = amt; val edge = col("edge")
            val er = rf(edge); val eg = gf(edge); val eb = bf(edge)
            val wd = p("width"); val sw = 1f / (wd * wd)
            val off = if (sp == 0) 9f * max(1f, wd) else (2f * fr(sp * t) - 1f) * (1f + max(0f, wd - 1f) * 2f)
            val dir = sheenDir(p("angle")); val ca = dir[0]; val sa = dir[1]
            PixFn { c, x, y ->
                val v0 = f1Curve(lum(c), 0.6f)
                val sh = ((x + 0.5f - cx) * ca + (y + 0.5f - cy) * sa) / rad * 0.7f - off
                val v = v0 + exp(-sh * sh * 4f * sw) * 0.12f
                var r = v * 0.86f + 0.02f; var gg = v * 0.89f + 0.02f; var b = v * 0.93f + 0.03f
                val bruise = (f1Dist2(x, y) * 1.2f - 0.35f).let { if (it < 0f) 0f else if (it > 1f) 1f else it }
                val e = 0.4f + v * 0.6f
                r += (er * e - r) * bruise; gg += (eg * e - gg) * bruise; b += (eb * e - b) * bruise
                f1Fin(c, r, gg, b, k)
            }
        },
        colors = listOf(col("edge", "Edge tone", 0xFF4A2F44)),
    )

    // 4 -----------------------------------------------------------------------------------------
    fx(
        EffectType.TINTYPE, "Tintype", g, "Dark metallic gray plate with harsh contrast and soft corners.",
        listOf(amount("Strength", 0.9f), f("crush", "Crushed shadows", 0f, 1f, 0.6f), f("grain", "Grain", 0f, 1f, 0.5f), f("vignette", "Dark corners", 0f, 1f, 0.7f)),
        recolor {
            val k = amt; val ex = 1f + p("crush") * 0.8f; val gr = p("grain") * 0.08f; val vg = p("vignette"); val tn = toneOf("tone", 0.8f, 0.82f, 0.85f)
            PixFn { c, x, y ->
                var v = f1Curve(lum(c).pow(ex), 0.7f)
                v *= 1f - vg * sm(0.3f, 1.1f, f1Dist2(x, y))
                v += (hash(x, y, 1) - 0.5f) * gr
                v *= 0.95f
                f1Fin(c, v * tn[0], v * tn[1], v * tn[2], k)
            }
        },
        colors = listOf(col("tone", "Plate tone", 0xFFCCD1D9)),
    )

    // 5 -----------------------------------------------------------------------------------------
    fx(
        EffectType.ALBUMEN_PRINT, "Albumen Print", g, "Warm brown-purple tones with gentle highlights.",
        listOf(amount("Strength", 0.9f), f("contrast", "Contrast", -0.5f, 1f, 0.25f), f("fade", "Faded edges", 0f, 1f, 0f)),
        recolor {
            val k = amt; val a = col("shadow"); val b = col("mid"); val hi = col("high"); val ct = p("contrast"); val fd = p("fade")
            PixFn { c, x, y ->
                var v = f1Curve(lum(c), ct) * 0.92f + 0.04f
                if (fd > 0f) v += (1f - v) * fd * 0.85f * sm(0.15f, 1f, f1Dist2(x, y))
                val t0 = grad3(v, a, b, hi)
                f1Fin(c, rf(t0), gf(t0), bf(t0), k)
            }
        },
        colors = listOf(col("shadow", "Shadows", 0xFF2A1520), col("mid", "Midtones", 0xFF8A5A48), col("high", "Highlights", 0xFFF2DFC4)),
    )

    // 6 -----------------------------------------------------------------------------------------
    fx(
        EffectType.AUTOCHROME, "Autochrome", g, "Dyed-grain color, with a speckled pastel look.",
        listOf(amount("Strength", 0.85f), f("grain", "Grain size", 0f, 1f, 0.4f), f("speck", "Speckle strength", 0f, 2f, 1f), f("sat", "Saturation", 0f, 1.5f, 0.7f)),
        pass {
            val k = amt; val cs = max(2, ((0.002f + p("grain") * 0.01f) * u + 0.5f).toInt())
            val sk = p("speck"); val sa = p("sat")
            val d1 = toneOf("dye1", 1f, 0.55f, 0.35f); val d2 = toneOf("dye2", 0.45f, 1f, 0.5f); val d3 = toneOf("dye3", 0.6f, 0.5f, 1f)
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val s = src[y * w + x]; if (A(s) == 0) continue
                    val hh = hash(x / cs, y / cs, 3)
                    val d = when ((hh * 3f).toInt()) { 0 -> d1; 1 -> d2; else -> d3 }
                    val l = lum(s)
                    val v = 0.9f + 0.2f * hash(x / cs, y / cs, 9)
                    val r = (l + (rf(s) - l) * sa + 0.05f) * (1f + (0.75f + 0.5f * d[0] - 1f) * sk) * v
                    val gg = (l + (gf(s) - l) * sa + 0.05f) * (1f + (0.75f + 0.5f * d[1] - 1f) * sk) * v
                    val b = (l + (bf(s) - l) * sa + 0.05f) * (1f + (0.75f + 0.5f * d[2] - 1f) * sk) * v
                    dst[y * w + x] = f1Fin(s, r, gg, b, k)
                }
            }
        },
        colors = listOf(col("dye1", "First dye", 0xFFFF8C59), col("dye2", "Second dye", 0xFF73FF80), col("dye3", "Third dye", 0xFF9980FF)),
    )

    // 7 -----------------------------------------------------------------------------------------
    fx(
        EffectType.TECHNICOLOR_3, "Technicolor Three-Strip", g, "Saturated red, green and cyan, like classic musical films.",
        listOf(amount("Strength", 0.85f), f("punch", "Saturation", 0f, 1f, 0.6f), ch("strips", "Process", 0, "Three strips", "Two strips (red and green)"), f("cyan", "Cyan boost", 0f, 3f, 1f), f("contrast", "Contrast", 0f, 1f, 0.35f)),
        recolor {
            val k = amt; val sa = 1f + 0.8f * p("punch"); val two = i("strips") == 1; val ck = p("cyan"); val ct = p("contrast")
            PixFn { c, _, _ ->
                val l = lum(c)
                var r = l + (rf(c) - l) * sa; var gg = l + (gf(c) - l) * sa; var b = l + (bf(c) - l) * sa
                if (two) { val q = gg * 0.6f + b * 0.4f; gg = q; b = q * 0.95f }
                r += max(0f, r - max(gg, b)) * 0.3f
                val cy = min(gg, b) * ck
                gg += cy * 0.12f; b += cy * 0.1f
                gg += max(0f, gg - max(r, b)) * 0.2f
                f1Fin(c, f1Curve(r, ct), f1Curve(gg, ct), f1Curve(b, ct), k)
            }
        },
    )

    // 8 -----------------------------------------------------------------------------------------
    fx(
        EffectType.SUPER8_HOME, "Super 8 Home Movie", g, "Faded warm cast, soft focus and a gate flicker.",
        listOf(amount("Strength", 0.8f), speed("Flicker / loop", 0, 8, 3), f("blur", "Soft focus", 0f, 1f, 0.4f), f("vignette", "Dark corners", 0f, 1f, 0.3f), f("weave", "Gate weave", 0f, 4f, 1f).copy(visible = { k -> Math.round(k("speed")) != 0 }), f("flick", "Flicker strength", 0f, 2f, 1f).copy(visible = { k -> Math.round(k("speed")) != 0 })),
        pass {
            val k = amt
            val st = if (sp == 0) 0 else step(n * 6)
            val on = if (sp == 0) 0f else 1f
            val ex = 1f + (hash(st, 1) - 0.5f) * 0.35f * on * p("flick"); val wv = on * p("weave"); val vk = p("vignette")
            val jx = (hash(st, 2) - 0.5f) * 0.006f * u * wv
            val jy = (hash(st, 3) - 0.5f) * 0.006f * u * wv
            val o = max(1f, (0.002f + p("blur") * 0.008f) * u)
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    if (A(src[y * w + x]) == 0) continue
                    val s = f1Soft5(src, x + 0.5f - jx, y + 0.5f - jy, o)
                    if (A(s) == 0) continue
                    val l = lum(s)
                    var r = l + (rf(s) - l) * 0.78f; var gg = l + (gf(s) - l) * 0.78f; var b = l + (bf(s) - l) * 0.78f
                    r = (0.05f + r * 0.92f + 0.05f) * ex; gg = (0.04f + gg * 0.92f + 0.01f) * ex; b = (0.05f + b * 0.9f - 0.04f) * ex
                    val vg = 1f - vk * sm(0.3f, 1.2f, f1Dist2(x, y))
                    dst[y * w + x] = f1Fin(s, r * vg, gg * vg, b * vg, k)
                }
            }
        },
    )

    // 9 -----------------------------------------------------------------------------------------
    fx(
        EffectType.NEWSREEL_16, "16mm Newsreel", g, "Contrasty gray with flicker, scratches and slight overexposure.",
        listOf(amount("Strength", 0.85f), speed("Flicker / loop", 0, 8, 4), f("scratch", "Scratches", 0f, 1f, 0.5f), n("lines", "Most scratches at once", 1, 6, 2, TrackHint.PLAIN), f("grain", "Grain", 0f, 3f, 1f, TrackHint.NOISE)),
        recolor {
            val k = amt; val scr = p("scratch")
            val st = if (sp == 0) 0 else step(n * 8)
            val ex = 1.15f * (1f + (hash(st, 1) - 0.5f) * (if (sp == 0) 0f else 0.3f))
            val xs = scratchLines(st, scr); val gr = p("grain"); val tn = toneOf("tone", 1f, 0.99f, 0.96f)
            val sw = max(0.8f, 0.0008f * u)
            PixFn { c, x, y ->
                var v = f1Curve(lum(c) * ex, 0.7f) + 0.08f
                val px = x + 0.5f
                for (q in xs) if (abs(px - q) < sw) { v += 0.45f; break }
                v += (hash(x, y, st) - 0.5f) * 0.1f * gr
                f1Fin(c, v * tn[0], v * tn[1], v * tn[2], k)
            }
        },
        colors = listOf(col("tone", "Tone", 0xFFFFFCF5)),
    )

    // 10 ----------------------------------------------------------------------------------------
    fx(
        EffectType.CINESTILL_HALO, "Cinestill Halo", g, "Red halos around bright lights, tungsten color balance.",
        listOf(amount("Strength", 0.8f), f("thresh", "Highlight threshold", 0.3f, 0.95f, 0.65f), f("radius", "Halo size", 0f, 1f, 0.4f), f("power", "Halo strength", 0f, 3f, 1f), f("cool", "Cool balance", 0f, 4f, 1f)),
        pass {
            val k = amt; val th = p("thresh")
            val rr = max(1, ((0.004f + p("radius") * 0.03f) * u + 0.5f).toInt())
            val hc = col("halo"); val hr = rf(hc); val hg = gf(hc); val hb = bf(hc)
            val inv = 1f / max(0.05f, 1f - th)
            val pw = p("power"); val wb = p("cool")
            PassFn { src, dst ->
                val br = FloatArray(src.size) { i -> val v = src[i]; if (A(v) == 0) 0f else max(0f, (lum(v) - th) * inv) }
                val bl = Px.blur(br, w, h, rr)
                for (i in src.indices) {
                    val s = src[i]; if (A(s) == 0) continue
                    val hl = bl[i] * 2.2f * k * pw
                    val r = rf(s) - 0.02f * k * wb + hr * hl
                    val gg = gf(s) + hg * hl
                    val b = bf(s) + 0.04f * k * wb + hb * hl
                    dst[i] = rgb(A(s), r, gg, b)
                }
            }
        },
        colors = listOf(col("halo", "Halo", 0xFFFF3A2A)),
    )

    // 11 ----------------------------------------------------------------------------------------
    fx(
        EffectType.EKTACHROME_BLUE, "Ektachrome Blue", g, "Cool shadows and clean saturated blues.",
        listOf(amount("Strength", 0.8f), f("cool", "Shadow coolness", 0f, 1f, 0.6f), f("sat", "Saturation of all colors", 0f, 2f, 1f), f("contrast", "Contrast", 0f, 1f, 0.3f), f("vignette", "Dark corners", 0f, 1f, 0f)),
        recolor {
            val k = amt; val cool = p("cool"); val sa = p("sat"); val ct = p("contrast"); val vg = p("vignette")
            PixFn { c, x, y ->
                val l = lum(c)
                var r = rf(c); var gg = gf(c); var b = bf(c)
                val bd = max(0f, b - max(r, gg))
                val bs = sa + bd * 2.5f
                r = l + (r - l) * bs; gg = l + (gg - l) * bs; b = l + (b - l) * bs + bd * 0.2f
                val sh = (1f - l) * (1f - l) * cool
                r -= 0.05f * sh; b += 0.08f * sh; gg += 0.01f * sh
                val v = if (vg > 0f) 1f - vg * 0.8f * sm(0.2f, 1.1f, f1Dist2(x, y)) else 1f
                f1Fin(c, f1Curve(r, ct) * v, f1Curve(gg, ct) * v, f1Curve(b, ct) * v, k)
            }
        },
    )

    // 12 ----------------------------------------------------------------------------------------
    fx(
        EffectType.LOMO_BURN, "Lomo Burn", g, "Heavy saturation, crushed shadows and dark corners.",
        listOf(amount("Strength", 0.85f), f("punch", "Saturation", 0f, 1f, 0.7f), f("vignette", "Vignette", 0f, 1f, 0.7f), f("contrast", "Contrast", 0f, 1f, 0.6f), ch("cast", "Color cast", 0, "Warm", "Cool", "Green", "None")),
        recolor {
            val k = amt; val sa = 1f + 0.9f * p("punch"); val vg = p("vignette"); val ct = p("contrast"); val cs = F1_LOMO[i("cast").coerceIn(0, 3)]
            val cc = col("corner"); val cr = rf(cc); val cg = gf(cc); val cb = bf(cc)
            PixFn { c, x, y ->
                val l = lum(c)
                var r = l + (rf(c) - l) * sa; var gg = l + (gf(c) - l) * sa; var b = l + (bf(c) - l) * sa
                r = f1Curve(r, ct); gg = f1Curve(gg, ct); b = f1Curve(b, ct)
                r = max(0f, (r - 0.06f) * 1.07f); gg = max(0f, (gg - 0.06f) * 1.07f); b = max(0f, (b - 0.06f) * 1.07f)
                r *= 1f + cs[0] * l; gg *= 1f + cs[1] * l; b *= 1f + cs[2] * l
                val v = 1f - vg * sm(0.15f, 1f, f1Dist2(x, y))
                f1Fin(c, r * v + cr * (1f - v), gg * v + cg * (1f - v), b * v + cb * (1f - v), k)
            }
        },
        colors = listOf(col("corner", "Corner color", 0xFF000000)),
    )

    // 13 ----------------------------------------------------------------------------------------
    fx(
        EffectType.HOLGA_LEAK, "Holga Leak", g, "Soft vignette and uneven color bleeding in from one side.",
        listOf(amount("Strength", 0.8f), ang("angle", "Leak side", 0f), f("vignette", "Vignette", 0f, 1f, 0.5f), speed("Flicker / loop", 0, 6, 1), f("reach", "Leak reach", -1f, 1f, 0f), b("both", "From both sides", false), b("two", "Second color at the edge", false)),
        recolor {
            val k = amt; val vg = p("vignette")
            val a = Math.toRadians(p("angle").toDouble())
            val ca = kotlin.math.cos(a).toFloat(); val sa = kotlin.math.sin(a).toFloat()
            val lc = col("leak"); val lr = rf(lc); val lg = gf(lc); val lb = bf(lc)
            val tm = if (sp == 0) 1f else 0.75f + 0.25f * pulse(n)
            val rc = p("reach") * 0.8f; val both = i("both") != 0; val two = i("two") != 0
            val l2 = col("leak2"); val l2r = rf(l2); val l2g = gf(l2); val l2b = bf(l2)
            PixFn { c, x, y ->
                val dx = (x + 0.5f - cx) / rad; val dy = (y + 0.5f - cy) / rad
                val along = (dx * ca + dy * sa).let { if (both) abs(it) else it }
                val perp = -dx * sa + dy * ca
                val nv = if (sp == 0) noise(perp * 1.6f, 0.5f) else loopNoise(perp * 1.6f, 0.5f, n)
                val e = 0.1f + 0.6f * nv - rc
                val lk = sm(e, e + 0.9f, along) * tm
                val l = lum(c)
                var r = l + (rf(c) - l) * 0.9f; var gg = l + (gf(c) - l) * 0.9f; var b = l + (bf(c) - l) * 0.9f
                val v = 1f - vg * 0.8f * sm(0.2f, 1.1f, dx * dx + dy * dy)
                r *= v; gg *= v; b *= v
                var qr = lr; var qg = lg; var qb = lb
                if (two) { val e2 = sm(0.35f, 0.9f, along); qr += (l2r - lr) * e2; qg += (l2g - lg) * e2; qb += (l2b - lb) * e2 }
                r = 1f - (1f - r) * (1f - qr * lk); gg = 1f - (1f - gg) * (1f - qg * lk); b = 1f - (1f - b) * (1f - qb * lk)
                f1Fin(c, r, gg, b, k)
            }
        },
        colors = listOf(col("leak", "Leak color", 0xFFFF5A2A), col("leak2", "Edge color", 0xFFFFE04A)),
    )

    // 14 ----------------------------------------------------------------------------------------
    fx(
        EffectType.INSTAX_SNAP, "Instax Snap", g, "Bright, slightly magenta color and a soft white bloom.",
        listOf(amount("Strength", 0.8f), f("bloom", "Bloom", 0f, 1f, 0.5f), f("sat", "Saturation", 0f, 2f, 1.15f), f("warm", "Cooler ↔ warmer", -1f, 1f, 0f), f("vignette", "Dark corners", 0f, 1f, 0f)),
        recolor {
            val k = amt; val bm = p("bloom"); val sa = p("sat"); val wm = p("warm"); val vg = p("vignette")
            PixFn { c, x, y ->
                val l = lum(c)
                var r = l + (rf(c) - l) * sa; var gg = l + (gf(c) - l) * sa; var b = l + (bf(c) - l) * sa
                r = r * 1.08f + 0.06f; gg = gg * 1.08f + 0.035f; b = b * 1.08f + 0.06f
                val hi = sm(0.6f, 1f, l) * bm * 0.3f
                r += wm * 0.08f; b -= wm * 0.12f
                val v = if (vg > 0f) 1f - vg * 0.8f * sm(0.2f, 1.1f, f1Dist2(x, y)) else 1f
                f1Fin(c, (r + hi) * v, (gg + hi * 0.95f) * v, (b + hi) * v, k)
            }
        },
    )

    // 15 ----------------------------------------------------------------------------------------
    fx(
        EffectType.SEPIA_BURN, "Sepia Burn", g, "Sepia with highlights that scorch toward orange.",
        listOf(amount("Strength", 0.9f), f("scorch", "Scorch", 0f, 1f, 0.6f), speed("Scorch pulses / loop", 0, 6, 1), ch("where", "Scorches", 0, "Highlights", "Edges", "Shadows"), f("rough", "Uneven scorch", 0f, 1f, 0f), f("contrast", "Contrast", -0.5f, 1f, 0f)),
        recolor {
            val k = amt; val dark = col("dark"); val light = col("light"); val hot = col("hot")
            val sco = p("scorch") * (if (sp == 0) 1f else 0.35f + 0.65f * pulse(n))
            val wh = i("where"); val ro = p("rough"); val sc = max(2f, rad * 0.35f); val ct = p("contrast")
            PixFn { c, x, y ->
                val l = f1Curve(lum(c), ct)
                var wt = when (wh) { 1 -> sm(0.15f, 1f, f1Dist2(x, y)); 2 -> 1f - sm(0.05f, 0.5f, l); else -> sm(0.6f, 1f, l) }
                if (ro > 0f) wt *= 1f - ro * (1f - sm(0.3f, 0.7f, fbm(x / sc, y / sc, 6)))
                val base = mix(dark, light, l)
                val out = mix(base, hot, wt * sco * 0.85f)
                f1Fin(c, rf(out), gf(out), bf(out), k)
            }
        },
        colors = listOf(col("dark", "Shadows", 0xFF2B1A10), col("light", "Highlights", 0xFFF0D8B0), col("hot", "Scorch", 0xFFFF7A1A)),
    )

    // 16 ----------------------------------------------------------------------------------------
    fx(
        EffectType.PLATINUM_PRINT, "Platinum Print", g, "Smooth long-scale gray with warm shadows.",
        listOf(amount("Strength", 0.9f), f("contrast", "Contrast", -1f, 1f, -0.25f), f("grain", "Paper grain", 0f, 1f, 0f, TrackHint.NOISE), f("vignette", "Dark corners", 0f, 1f, 0f)),
        recolor {
            val k = amt; val a = col("shadow"); val b = col("mid"); val hi = col("high"); val ct = p("contrast"); val gr = p("grain") * 0.18f; val vg = p("vignette")
            PixFn { c, x, y ->
                var v = f1Curve(lum(c), ct) * 0.94f + 0.03f
                if (gr > 0f) v += (hash(x, y, 1) - 0.5f) * gr
                if (vg > 0f) v *= 1f - vg * 0.8f * sm(0.2f, 1.1f, f1Dist2(x, y))
                val t0 = grad3(v, a, b, hi)
                f1Fin(c, rf(t0), gf(t0), bf(t0), k)
            }
        },
        colors = listOf(col("shadow", "Shadows", 0xFF1F1712), col("mid", "Midtones", 0xFF948E88), col("high", "Highlights", 0xFFF7F4EF)),
    )

    // 17 ----------------------------------------------------------------------------------------
    fx(
        EffectType.BLUEPRINT_FADE, "Blueprint Print Fade", g, "Cyanotype tones fading in from white.",
        listOf(amount("Strength", 0.9f), speed("Fades / loop", 0, 4, 1), ch("way", "Appears", 0, "All at once", "From the top", "From the left", "From the middle").copy(visible = { k -> Math.round(k("speed")) != 0 }), b("invert", "Light and dark swapped", false)),
        recolor {
            val k = amt; val a = col("dark"); val b = col("mid"); val hi = col("paper")
            val ph = fr(n * t)
            val kk = if (sp == 0) 1f else sm(0f, 0.55f, ph) * (1f - sm(0.85f, 1f, ph))
            val way = if (sp == 0) 0 else i("way"); val inv = i("invert") != 0
            val gone = 1f - sm(0.85f, 1f, ph); val bw = max(1f, bounds.width()); val bh = max(1f, bounds.height())
            PixFn { c, x, y ->
                val t0 = grad3(if (inv) 1f - lum(c) else lum(c), a, b, hi)
                val q = when (way) { 1 -> cl((y + 0.5f - bounds.top) / bh); 2 -> cl((x + 0.5f - bounds.left) / bw); 3 -> cl(f1Dist2(x, y)); else -> 0f }
                val kq = if (way == 0) kk else sm(q * 0.4f, q * 0.4f + 0.15f, ph) * gone
                val o = mix(0xFFFFFFFF.toInt(), t0, kq)
                f1Fin(c, rf(o), gf(o), bf(o), k)
            }
        },
        colors = listOf(col("dark", "Deep blue", 0xFF06204A), col("mid", "Cyan blue", 0xFF1F5FA8), col("paper", "Paper", 0xFFEAF3FF)),
    )

    // 18 ----------------------------------------------------------------------------------------
    fx(
        EffectType.REDSCALE_FILM, "Redscale Film", g, "Film loaded backward: reds and oranges everywhere.",
        listOf(amount("Strength", 0.9f), f("keep", "Keep original color", 0f, 1f, 0.15f), ch("scale", "Scale", 0, "Red", "Blue", "Green", "Violet"), f("expo", "Exposure", -1.5f, 1.5f, 0f)),
        recolor {
            val k = amt; val keep = p("keep"); val pm = F1_SCALES[i("scale").coerceIn(0, 3)]; val ex = 2f.pow(p("expo")); val o3 = FloatArray(3)
            PixFn { c, _, _ ->
                val l = lum(c)
                val le = l * ex
                o3[0] = le.pow(0.65f); o3[1] = le.pow(1.5f) * 0.75f; o3[2] = le.pow(3.2f) * 0.35f
                val r = o3[pm[0]] + (rf(c) - l) * keep
                val gg = o3[pm[1]] + (gf(c) - l) * keep * 0.5f
                val b = o3[pm[2]]
                f1Fin(c, r, gg, b, k)
            }
        },
    )

    // 19 ----------------------------------------------------------------------------------------
    fx(
        EffectType.CCD_COMPACT, "CCD Compact 2004", g, "Slightly clipped highlights, cool whites and a harsh flash on the subject.",
        listOf(amount("Strength", 0.85f), f("flash", "Flash", 0f, 1f, 0.6f), f("clip", "Highlight clipping", 0f, 1f, 0.5f), f("spot", "Flash size", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("cool", "Warm ↔ cool whites", -3f, 3f, 1f), f("noise", "Sensor noise", 0f, 1f, 0f, TrackHint.NOISE)),
        recolor {
            val k = amt; val fl = p("flash"); val gain = 1f + 0.25f * p("clip")
            val sz = p("spot"); val sq = 1f / (sz * sz); val wb = p("cool"); val ns = p("noise") * 0.25f
            PixFn { c, x, y ->
                val d2 = f1Dist2(x, y) * sq
                val l = lum(c)
                var r = l + (rf(c) - l) * 1.15f; var gg = l + (gf(c) - l) * 1.15f; var b = l + (bf(c) - l) * 1.15f
                r = f1Curve(r, 0.35f); gg = f1Curve(gg, 0.35f); b = f1Curve(b, 0.35f)
                val fv = exp(-d2 * 2.2f) * 0.22f * fl
                val bg = 1f - 0.3f * fl * sm(0.2f, 1f, d2)
                r = (r * bg + fv) * gain; gg = (gg * bg + fv) * gain; b = (b * bg + fv) * gain
                val hi = sm(0.6f, 1f, l)
                r -= 0.025f * hi * wb; b += 0.04f * hi * wb
                if (ns > 0f) { r += (hash(x, y, 1) - 0.5f) * ns; gg += (hash(x, y, 2) - 0.5f) * ns; b += (hash(x, y, 3) - 0.5f) * ns }
                f1Fin(c, r, gg, b, k)
            }
        },
    )

    // 20 ----------------------------------------------------------------------------------------
    fx(
        EffectType.HDR_OVERCOOK, "Phone HDR Overcook", g, "Crunchy local contrast with haloing around edges.",
        listOf(amount("Strength", 0.8f), f("radius", "Detail radius", 0f, 1f, 0.5f), f("gain", "Crunch", 0f, 1f, 0.7f), f("sat", "Saturation", 0f, 3f, 1.3f), f("bright", "Brightness", -1f, 1f, 0f)),
        pass {
            val k = amt; val rr = max(2, ((0.004f + p("radius") * 0.03f) * u + 0.5f).toInt()); val gn = 1f + p("gain") * 2.2f
            val sa = p("sat"); val ex = 0.9f * 2f.pow(-p("bright"))
            PassFn { src, dst ->
                val lm = Px.lums(src)
                val bl = Px.blur(lm, w, h, rr)
                for (i in src.indices) {
                    val s = src[i]; if (A(s) == 0) continue
                    val l = lm[i]
                    val l2 = l + (l - bl[i]) * gn
                    val r = (l2 + (rf(s) - l) * sa).coerceIn(0f, 1f).pow(ex)
                    val gg = (l2 + (gf(s) - l) * sa).coerceIn(0f, 1f).pow(ex)
                    val b = (l2 + (bf(s) - l) * sa).coerceIn(0f, 1f).pow(ex)
                    dst[i] = f1Fin(s, r, gg, b, k)
                }
            }
        },
    )
}
