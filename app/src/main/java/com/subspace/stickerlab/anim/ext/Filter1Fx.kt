package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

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

internal fun GenReg.filter1Fx() {
    val g = ModGroup.FILTER

    // 1 -----------------------------------------------------------------------------------------
    fx(
        ModType.KODA_MEMORY, "Kodachrome Memory", g, "Rich reds and deep blues with warm shadows, like old slide film.",
        listOf(amount("Strength", 0.8f), f("warmth", "Shadow warmth", 0f, 1f, 0.5f)),
        recolor {
            val k = amt; val wm = p("warmth")
            PixFn { c, _, _ ->
                val l = lum(c)
                var r = l + (rf(c) - l) * 1.3f; var gg = l + (gf(c) - l) * 1.3f; var b = l + (bf(c) - l) * 1.3f
                r += max(0f, r - max(gg, b)) * 0.25f
                b -= max(0f, b - max(r, gg)) * 0.12f
                r = f1Curve(r, 0.5f); gg = f1Curve(gg, 0.5f); b = f1Curve(b, 0.5f)
                val sh = (1f - l) * (1f - l) * 0.09f * wm
                f1Fin(c, r + sh, gg + sh * 0.35f, b - sh * 0.6f, k)
            }
        },
    )

    // 2 -----------------------------------------------------------------------------------------
    fx(
        ModType.POLAROID_FADE, "Polaroid Fade", g, "Lifted blacks, creamy highlights and a green-yellow cast.",
        listOf(amount("Strength", 0.8f), f("lift", "Lifted blacks", 0f, 1f, 0.5f)),
        recolor {
            val k = amt; val lift = 0.02f + 0.12f * p("lift")
            PixFn { c, _, _ ->
                val l = lum(c)
                var r = l + (rf(c) - l) * 0.85f; var gg = l + (gf(c) - l) * 0.85f; var b = l + (bf(c) - l) * 0.85f
                r = lift + r * (1f - lift); gg = lift + gg * (1f - lift); b = lift + b * (1f - lift)
                val hi = sm(0.5f, 1f, l)
                r += 0.01f + hi * 0.03f
                gg += 0.03f + hi * 0.04f
                b -= 0.02f + hi * 0.09f
                f1Fin(c, r, gg, b, k)
            }
        },
    )

    // 3 -----------------------------------------------------------------------------------------
    fx(
        ModType.DAGUERREOTYPE, "Daguerreotype", g, "Silvery mirror-like monochrome with a bruised edge tone and a sweeping sheen.",
        listOf(amount("Strength", 0.9f), speed("Sheen sweeps / loop", 0, 4, 1)),
        recolor {
            val k = amt; val edge = col("edge")
            val er = rf(edge); val eg = gf(edge); val eb = bf(edge)
            val off = if (sp == 0) 9f else 2f * fr(sp * t) - 1f
            PixFn { c, x, y ->
                val v0 = f1Curve(lum(c), 0.6f)
                val sh = ((x + 0.5f - cx) + (y + 0.5f - cy)) / rad * 0.7f - off
                val v = v0 + exp(-sh * sh * 4f) * 0.12f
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
        ModType.TINTYPE, "Tintype", g, "Dark metallic gray plate with harsh contrast and soft corners.",
        listOf(amount("Strength", 0.9f), f("crush", "Crushed shadows", 0f, 1f, 0.6f), f("grain", "Grain", 0f, 1f, 0.5f)),
        recolor {
            val k = amt; val ex = 1f + p("crush") * 0.8f; val gr = p("grain") * 0.08f
            PixFn { c, x, y ->
                var v = f1Curve(lum(c).pow(ex), 0.7f)
                v *= 1f - 0.7f * sm(0.3f, 1.1f, f1Dist2(x, y))
                v += (hash(x, y, 1) - 0.5f) * gr
                v *= 0.95f
                f1Fin(c, v * 0.8f, v * 0.82f, v * 0.85f, k)
            }
        },
    )

    // 5 -----------------------------------------------------------------------------------------
    fx(
        ModType.ALBUMEN_PRINT, "Albumen Print", g, "Warm brown-purple tones with gentle highlights.",
        listOf(amount("Strength", 0.9f)),
        recolor {
            val k = amt; val a = col("shadow"); val b = col("mid"); val hi = col("high")
            PixFn { c, _, _ ->
                val t0 = grad3(f1Curve(lum(c), 0.25f) * 0.92f + 0.04f, a, b, hi)
                f1Fin(c, rf(t0), gf(t0), bf(t0), k)
            }
        },
        colors = listOf(col("shadow", "Shadows", 0xFF2A1520), col("mid", "Midtones", 0xFF8A5A48), col("high", "Highlights", 0xFFF2DFC4)),
    )

    // 6 -----------------------------------------------------------------------------------------
    fx(
        ModType.AUTOCHROME, "Autochrome", g, "Dyed-grain color, with a speckled pastel look.",
        listOf(amount("Strength", 0.85f), f("grain", "Grain size", 0f, 1f, 0.4f)),
        pass {
            val k = amt; val cs = max(2, ((0.002f + p("grain") * 0.01f) * u + 0.5f).toInt())
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val s = src[y * w + x]; if (A(s) == 0) continue
                    val hh = hash(x / cs, y / cs, 3)
                    val dr: Float; val dg: Float; val db: Float
                    when ((hh * 3f).toInt()) {
                        0 -> { dr = 1f; dg = 0.55f; db = 0.35f }
                        1 -> { dr = 0.45f; dg = 1f; db = 0.5f }
                        else -> { dr = 0.6f; dg = 0.5f; db = 1f }
                    }
                    val l = lum(s)
                    val v = 0.9f + 0.2f * hash(x / cs, y / cs, 9)
                    val r = (l + (rf(s) - l) * 0.7f + 0.05f) * (0.75f + 0.5f * dr) * v
                    val gg = (l + (gf(s) - l) * 0.7f + 0.05f) * (0.75f + 0.5f * dg) * v
                    val b = (l + (bf(s) - l) * 0.7f + 0.05f) * (0.75f + 0.5f * db) * v
                    dst[y * w + x] = f1Fin(s, r, gg, b, k)
                }
            }
        },
    )

    // 7 -----------------------------------------------------------------------------------------
    fx(
        ModType.TECHNICOLOR_3, "Technicolor Three-Strip", g, "Saturated red, green and cyan, like classic musical films.",
        listOf(amount("Strength", 0.85f), f("punch", "Saturation", 0f, 1f, 0.6f)),
        recolor {
            val k = amt; val sa = 1f + 0.8f * p("punch")
            PixFn { c, _, _ ->
                val l = lum(c)
                var r = l + (rf(c) - l) * sa; var gg = l + (gf(c) - l) * sa; var b = l + (bf(c) - l) * sa
                r += max(0f, r - max(gg, b)) * 0.3f
                val cy = min(gg, b)
                gg += cy * 0.12f; b += cy * 0.1f
                gg += max(0f, gg - max(r, b)) * 0.2f
                f1Fin(c, f1Curve(r, 0.35f), f1Curve(gg, 0.35f), f1Curve(b, 0.35f), k)
            }
        },
    )

    // 8 -----------------------------------------------------------------------------------------
    fx(
        ModType.SUPER8_HOME, "Super 8 Home Movie", g, "Faded warm cast, soft focus and a gate flicker.",
        listOf(amount("Strength", 0.8f), speed("Flicker / loop", 0, 8, 3), f("blur", "Soft focus", 0f, 1f, 0.4f)),
        pass {
            val k = amt
            val st = if (sp == 0) 0 else step(n * 6)
            val on = if (sp == 0) 0f else 1f
            val ex = 1f + (hash(st, 1) - 0.5f) * 0.35f * on
            val jx = (hash(st, 2) - 0.5f) * 0.006f * u * on
            val jy = (hash(st, 3) - 0.5f) * 0.006f * u * on
            val o = max(1f, (0.002f + p("blur") * 0.008f) * u)
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    if (A(src[y * w + x]) == 0) continue
                    val s = f1Soft5(src, x + 0.5f - jx, y + 0.5f - jy, o)
                    if (A(s) == 0) continue
                    val l = lum(s)
                    var r = l + (rf(s) - l) * 0.78f; var gg = l + (gf(s) - l) * 0.78f; var b = l + (bf(s) - l) * 0.78f
                    r = (0.05f + r * 0.92f + 0.05f) * ex; gg = (0.04f + gg * 0.92f + 0.01f) * ex; b = (0.05f + b * 0.9f - 0.04f) * ex
                    val vg = 1f - 0.3f * sm(0.3f, 1.2f, f1Dist2(x, y))
                    dst[y * w + x] = f1Fin(s, r * vg, gg * vg, b * vg, k)
                }
            }
        },
    )

    // 9 -----------------------------------------------------------------------------------------
    fx(
        ModType.NEWSREEL_16, "16mm Newsreel", g, "Contrasty gray with flicker, scratches and slight overexposure.",
        listOf(amount("Strength", 0.85f), speed("Flicker / loop", 0, 8, 4), f("scratch", "Scratches", 0f, 1f, 0.5f)),
        recolor {
            val k = amt; val scr = p("scratch")
            val st = if (sp == 0) 0 else step(n * 8)
            val ex = 1.15f * (1f + (hash(st, 1) - 0.5f) * (if (sp == 0) 0f else 0.3f))
            val xs1 = bounds.left + hash(st, 2) * bounds.width(); val on1 = hash(st, 3) < scr
            val xs2 = bounds.left + hash(st, 4) * bounds.width(); val on2 = hash(st, 5) < scr * 0.6f
            val sw = max(0.8f, 0.0008f * u)
            PixFn { c, x, y ->
                var v = f1Curve(lum(c) * ex, 0.7f) + 0.08f
                val px = x + 0.5f
                if ((on1 && abs(px - xs1) < sw) || (on2 && abs(px - xs2) < sw)) v += 0.45f
                v += (hash(x, y, st) - 0.5f) * 0.1f
                f1Fin(c, v, v * 0.99f, v * 0.96f, k)
            }
        },
    )

    // 10 ----------------------------------------------------------------------------------------
    fx(
        ModType.CINESTILL_HALO, "Cinestill Halo", g, "Red halos around bright lights, tungsten color balance.",
        listOf(amount("Strength", 0.8f), f("thresh", "Highlight threshold", 0.3f, 0.95f, 0.65f), f("radius", "Halo size", 0f, 1f, 0.4f)),
        pass {
            val k = amt; val th = p("thresh")
            val rr = max(1, ((0.004f + p("radius") * 0.03f) * u + 0.5f).toInt())
            val hc = col("halo"); val hr = rf(hc); val hg = gf(hc); val hb = bf(hc)
            val inv = 1f / max(0.05f, 1f - th)
            PassFn { src, dst ->
                val br = FloatArray(src.size) { i -> val v = src[i]; if (A(v) == 0) 0f else max(0f, (lum(v) - th) * inv) }
                val bl = Px.blur(br, w, h, rr)
                for (i in src.indices) {
                    val s = src[i]; if (A(s) == 0) continue
                    val hl = bl[i] * 2.2f * k
                    val r = rf(s) - 0.02f * k + hr * hl
                    val gg = gf(s) + hg * hl
                    val b = bf(s) + 0.04f * k + hb * hl
                    dst[i] = rgb(A(s), r, gg, b)
                }
            }
        },
        colors = listOf(col("halo", "Halo", 0xFFFF3A2A)),
    )

    // 11 ----------------------------------------------------------------------------------------
    fx(
        ModType.EKTACHROME_BLUE, "Ektachrome Blue", g, "Cool shadows and clean saturated blues.",
        listOf(amount("Strength", 0.8f), f("cool", "Shadow coolness", 0f, 1f, 0.6f)),
        recolor {
            val k = amt; val cool = p("cool")
            PixFn { c, _, _ ->
                val l = lum(c)
                var r = rf(c); var gg = gf(c); var b = bf(c)
                val bd = max(0f, b - max(r, gg))
                val bs = 1f + bd * 2.5f
                r = l + (r - l) * bs; gg = l + (gg - l) * bs; b = l + (b - l) * bs + bd * 0.2f
                val sh = (1f - l) * (1f - l) * cool
                r -= 0.05f * sh; b += 0.08f * sh; gg += 0.01f * sh
                f1Fin(c, f1Curve(r, 0.3f), f1Curve(gg, 0.3f), f1Curve(b, 0.3f), k)
            }
        },
    )

    // 12 ----------------------------------------------------------------------------------------
    fx(
        ModType.LOMO_BURN, "Lomo Burn", g, "Heavy saturation, crushed shadows and dark corners.",
        listOf(amount("Strength", 0.85f), f("punch", "Saturation", 0f, 1f, 0.7f), f("vignette", "Vignette", 0f, 1f, 0.7f)),
        recolor {
            val k = amt; val sa = 1f + 0.9f * p("punch"); val vg = p("vignette")
            PixFn { c, x, y ->
                val l = lum(c)
                var r = l + (rf(c) - l) * sa; var gg = l + (gf(c) - l) * sa; var b = l + (bf(c) - l) * sa
                r = f1Curve(r, 0.6f); gg = f1Curve(gg, 0.6f); b = f1Curve(b, 0.6f)
                r = max(0f, (r - 0.06f) * 1.07f); gg = max(0f, (gg - 0.06f) * 1.07f); b = max(0f, (b - 0.06f) * 1.07f)
                r *= 1f + 0.06f * l; b *= 1f - 0.08f * l
                val v = 1f - vg * sm(0.15f, 1f, f1Dist2(x, y))
                f1Fin(c, r * v, gg * v, b * v, k)
            }
        },
    )

    // 13 ----------------------------------------------------------------------------------------
    fx(
        ModType.HOLGA_LEAK, "Holga Leak", g, "Soft vignette and uneven color bleeding in from one side.",
        listOf(amount("Strength", 0.8f), ang("angle", "Leak side", 0f), f("vignette", "Vignette", 0f, 1f, 0.5f), speed("Flicker / loop", 0, 6, 1)),
        recolor {
            val k = amt; val vg = p("vignette")
            val a = Math.toRadians(p("angle").toDouble())
            val ca = kotlin.math.cos(a).toFloat(); val sa = kotlin.math.sin(a).toFloat()
            val lc = col("leak"); val lr = rf(lc); val lg = gf(lc); val lb = bf(lc)
            val tm = if (sp == 0) 1f else 0.75f + 0.25f * pulse(n)
            PixFn { c, x, y ->
                val dx = (x + 0.5f - cx) / rad; val dy = (y + 0.5f - cy) / rad
                val along = dx * ca + dy * sa
                val perp = -dx * sa + dy * ca
                val nv = if (sp == 0) noise(perp * 1.6f, 0.5f) else loopNoise(perp * 1.6f, 0.5f, n)
                val e = 0.1f + 0.6f * nv
                val lk = sm(e, e + 0.9f, along) * tm
                val l = lum(c)
                var r = l + (rf(c) - l) * 0.9f; var gg = l + (gf(c) - l) * 0.9f; var b = l + (bf(c) - l) * 0.9f
                val v = 1f - vg * 0.8f * sm(0.2f, 1.1f, dx * dx + dy * dy)
                r *= v; gg *= v; b *= v
                r = 1f - (1f - r) * (1f - lr * lk); gg = 1f - (1f - gg) * (1f - lg * lk); b = 1f - (1f - b) * (1f - lb * lk)
                f1Fin(c, r, gg, b, k)
            }
        },
        colors = listOf(col("leak", "Leak color", 0xFFFF5A2A)),
    )

    // 14 ----------------------------------------------------------------------------------------
    fx(
        ModType.INSTAX_SNAP, "Instax Snap", g, "Bright, slightly magenta color and a soft white bloom.",
        listOf(amount("Strength", 0.8f), f("bloom", "Bloom", 0f, 1f, 0.5f)),
        recolor {
            val k = amt; val bm = p("bloom")
            PixFn { c, _, _ ->
                val l = lum(c)
                var r = l + (rf(c) - l) * 1.15f; var gg = l + (gf(c) - l) * 1.15f; var b = l + (bf(c) - l) * 1.15f
                r = r * 1.08f + 0.06f; gg = gg * 1.08f + 0.035f; b = b * 1.08f + 0.06f
                val hi = sm(0.6f, 1f, l) * bm * 0.3f
                f1Fin(c, r + hi, gg + hi * 0.95f, b + hi, k)
            }
        },
    )

    // 15 ----------------------------------------------------------------------------------------
    fx(
        ModType.SEPIA_BURN, "Sepia Burn", g, "Sepia with highlights that scorch toward orange.",
        listOf(amount("Strength", 0.9f), f("scorch", "Scorch", 0f, 1f, 0.6f), speed("Scorch pulses / loop", 0, 6, 1)),
        recolor {
            val k = amt; val dark = col("dark"); val light = col("light"); val hot = col("hot")
            val sco = p("scorch") * (if (sp == 0) 1f else 0.35f + 0.65f * pulse(n))
            PixFn { c, _, _ ->
                val l = lum(c)
                val base = mix(dark, light, l)
                val out = mix(base, hot, sm(0.6f, 1f, l) * sco * 0.85f)
                f1Fin(c, rf(out), gf(out), bf(out), k)
            }
        },
        colors = listOf(col("dark", "Shadows", 0xFF2B1A10), col("light", "Highlights", 0xFFF0D8B0), col("hot", "Scorch", 0xFFFF7A1A)),
    )

    // 16 ----------------------------------------------------------------------------------------
    fx(
        ModType.PLATINUM_PRINT, "Platinum Print", g, "Smooth long-scale gray with warm shadows.",
        listOf(amount("Strength", 0.9f)),
        recolor {
            val k = amt; val a = col("shadow"); val b = col("mid"); val hi = col("high")
            PixFn { c, _, _ ->
                val v = f1Curve(lum(c), -0.25f) * 0.94f + 0.03f
                val t0 = grad3(v, a, b, hi)
                f1Fin(c, rf(t0), gf(t0), bf(t0), k)
            }
        },
        colors = listOf(col("shadow", "Shadows", 0xFF1F1712), col("mid", "Midtones", 0xFF948E88), col("high", "Highlights", 0xFFF7F4EF)),
    )

    // 17 ----------------------------------------------------------------------------------------
    fx(
        ModType.BLUEPRINT_FADE, "Blueprint Print Fade", g, "Cyanotype tones fading in from white.",
        listOf(amount("Strength", 0.9f), speed("Fades / loop", 0, 4, 1)),
        recolor {
            val k = amt; val a = col("dark"); val b = col("mid"); val hi = col("paper")
            val ph = fr(n * t)
            val kk = if (sp == 0) 1f else sm(0f, 0.55f, ph) * (1f - sm(0.85f, 1f, ph))
            PixFn { c, _, _ ->
                val t0 = grad3(lum(c), a, b, hi)
                val o = mix(0xFFFFFFFF.toInt(), t0, kk)
                f1Fin(c, rf(o), gf(o), bf(o), k)
            }
        },
        colors = listOf(col("dark", "Deep blue", 0xFF06204A), col("mid", "Cyan blue", 0xFF1F5FA8), col("paper", "Paper", 0xFFEAF3FF)),
    )

    // 18 ----------------------------------------------------------------------------------------
    fx(
        ModType.REDSCALE_FILM, "Redscale Film", g, "Film loaded backward: reds and oranges everywhere.",
        listOf(amount("Strength", 0.9f), f("keep", "Keep original color", 0f, 1f, 0.15f)),
        recolor {
            val k = amt; val keep = p("keep")
            PixFn { c, _, _ ->
                val l = lum(c)
                val r = l.pow(0.65f) + (rf(c) - l) * keep
                val gg = l.pow(1.5f) * 0.75f + (gf(c) - l) * keep * 0.5f
                val b = l.pow(3.2f) * 0.35f
                f1Fin(c, r, gg, b, k)
            }
        },
    )

    // 19 ----------------------------------------------------------------------------------------
    fx(
        ModType.CCD_COMPACT, "CCD Compact 2004", g, "Slightly clipped highlights, cool whites and a harsh flash on the subject.",
        listOf(amount("Strength", 0.85f), f("flash", "Flash", 0f, 1f, 0.6f), f("clip", "Highlight clipping", 0f, 1f, 0.5f)),
        recolor {
            val k = amt; val fl = p("flash"); val gain = 1f + 0.25f * p("clip")
            PixFn { c, x, y ->
                val d2 = f1Dist2(x, y)
                val l = lum(c)
                var r = l + (rf(c) - l) * 1.15f; var gg = l + (gf(c) - l) * 1.15f; var b = l + (bf(c) - l) * 1.15f
                r = f1Curve(r, 0.35f); gg = f1Curve(gg, 0.35f); b = f1Curve(b, 0.35f)
                val fv = exp(-d2 * 2.2f) * 0.22f * fl
                val bg = 1f - 0.3f * fl * sm(0.2f, 1f, d2)
                r = (r * bg + fv) * gain; gg = (gg * bg + fv) * gain; b = (b * bg + fv) * gain
                val hi = sm(0.6f, 1f, l)
                r -= 0.025f * hi; b += 0.04f * hi
                f1Fin(c, r, gg, b, k)
            }
        },
    )

    // 20 ----------------------------------------------------------------------------------------
    fx(
        ModType.HDR_OVERCOOK, "Phone HDR Overcook", g, "Crunchy local contrast with haloing around edges.",
        listOf(amount("Strength", 0.8f), f("radius", "Detail radius", 0f, 1f, 0.5f), f("gain", "Crunch", 0f, 1f, 0.7f)),
        pass {
            val k = amt; val rr = max(2, ((0.004f + p("radius") * 0.03f) * u + 0.5f).toInt()); val gn = 1f + p("gain") * 2.2f
            PassFn { src, dst ->
                val lm = Px.lums(src)
                val bl = Px.blur(lm, w, h, rr)
                for (i in src.indices) {
                    val s = src[i]; if (A(s) == 0) continue
                    val l = lm[i]
                    val l2 = l + (l - bl[i]) * gn
                    val r = (l2 + (rf(s) - l) * 1.3f).coerceIn(0f, 1f).pow(0.9f)
                    val gg = (l2 + (gf(s) - l) * 1.3f).coerceIn(0f, 1f).pow(0.9f)
                    val b = (l2 + (bf(s) - l) * 1.3f).coerceIn(0f, 1f).pow(0.9f)
                    dst[i] = f1Fin(s, r, gg, b, k)
                }
            }
        },
    )
}
