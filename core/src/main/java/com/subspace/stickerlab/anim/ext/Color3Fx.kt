package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** The color shadows rise to; the gray they have as added is exactly the middle. */
internal fun Gx.liftTo(c: Int): FloatArray = if (c == 0xFF808080.toInt()) floatArrayOf(0.5f, 0.5f, 0.5f) else floatArrayOf(rf(c), gf(c), bf(c))

/** The brightness at each step of Exposure steps, one round of them. */
internal fun Gx.exposureGains(): FloatArray {
    val st = i("steps").coerceAtLeast(2); val order = i("order")
    return FloatArray(if (order == 1) 2 * (st - 1) else st) { s ->
        val k = if (order == 1) min(s, 2 * (st - 1) - s) else if (order == 2) st - 1 - s else s
        2.0.pow((p("stops") * k / (st - 1f)).toDouble()).toFloat()
    }
}

/** Dawn brighten: what is left of red, green, blue at night, then in the morning. */
internal fun Gx.dawnFactors(): FloatArray {
    val night = p("night"); val warm = p("warm")
    fun of(full: Float, k: Float) = if (k == 1f) full else max(0f, 1f + (full - 1f) * k)
    return floatArrayOf(of(0.25f, night), of(0.3f, night), of(0.55f, night), of(1.1f, warm), 1f, of(0.85f, warm))
}

/** Alternate frame invert: whether this is the inverted part of a beat (its end). */
internal fun Gx.invertOn(): Boolean = p("share").let { if (it == 0.5f) step(2 * n) % 2 == 1 else fr(n * t) >= 1f - it }

/** Palette fade lock: how far the colors are locked now, 0..1. */
internal fun Gx.lockEase(): Float = when (i("motion")) { 1 -> pulse(sp); 2 -> 1f; else -> sm(0.1f, 0.9f, fr(sp * t)) }

/** The film stocks: red, green and blue gain, saturation. */
internal val FILM_STOCKS = arrayOf(
    floatArrayOf(1.08f, 1.0f, 0.88f, 1.2f), floatArrayOf(0.92f, 1.05f, 1.06f, 0.8f),
    floatArrayOf(1.1f, 0.9f, 0.9f, 1.35f), floatArrayOf(1.04f, 1.08f, 0.94f, 0.65f),
)

/** The stock in the camera now (as [FILM_STOCKS]); with "Cross-fades" on the way to the next. */
internal fun Gx.filmStock(): FloatArray {
    val s = step(n * 4) % 4; val a = FILM_STOCKS[s]; val fade = p("fade")
    if (fade <= 0f) return a
    val b = FILM_STOCKS[(s + 1) % 4]; val q = sm(1f - fade, 1f, fr(fr(t) * (n * 4)))
    return FloatArray(4) { lerp(a[it], b[it], q) }
}

/** Color effects, set 3: tone curves, spot colors, split toning and moods (docs/effect-ideas/01-color.md). */
fun GenReg.color3Fx() {
    val C = EffectGroup.COLOR

    fx(
        EffectType.VIBRANCE_BOOST, "Vibrance boost", C, "Raises saturation more for dull colors than for already strong ones.",
        listOf(amount("Strength", 0.8f), f("protect", "Protect skin", 0f, 1f, 0.3f),
            f("near", "Protected hue", -180f, 180f, 0f, TrackHint.HUE, "%+.0f°"), speed("Pulses / loop", 0, 6, 0)) + across(),
        recolor {
            val hs = FloatArray(3); val pr = p("protect"); val near = 0.06f + p("near") / 360f; val ac = Across(this)
            PixFn { c, x, y ->
                val k = amt * ac.pulse(x, y)
                hsv(c, hs)
                val skin = (1f - sm(0.04f, 0.1f, hueDist(hs[0], near))) * pr
                val ns = hs[1] + (1f - hs[1]) * (1f - hs[1]) * k * 1.2f * (1f - skin)
                fromHsv(hs[0], ns, hs[2], A(c))
            }
        },
    )
    fx(
        EffectType.SAT_WAVE_V, "Saturation wave", C, "A band of full saturation travels down while the rest stays muted.",
        listOf(amount("Muted", 0.8f), f("band", "Band width", 0.05f, 1f, 0.3f, TrackHint.WIDTH), speed("Passes / loop", 1, 6, 1),
            ch("dir", "Travels", 0, "Down", "Up", "Right", "Left", "Outward", "Inward"), n("count", "Bands", 1, 6, 1, TrackHint.PLAIN), b("invert", "Muted bands instead", false)),
        recolor {
            val bh = max(1f, bounds.height()); val top = bounds.top; val bw = p("band"); val k = amt
            val dir = i("dir"); val count = i("count").coerceAtLeast(1); val inv = i("invert") != 0
            val left = bounds.left; val bwd = max(1f, bounds.width())
            PixFn { c, x, y ->
                val v = when (dir) {
                    0 -> (y - top) / bh
                    1 -> -(y - top) / bh
                    2 -> (x - left) / bwd
                    3 -> -(x - left) / bwd
                    else -> sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / rad * (if (dir == 4) 1f else -1f)
                } * count
                val d = abs(fr(v - sp * t + 0.5f) - 0.5f)
                val w = 1f - sm(0f, bw * 0.5f, d)
                sat(c, 1f - k + k * (if (inv) 1f - w else w))
            }
        },
    )
    fx(
        EffectType.GRAY_BREATH, "Gray breath", C, "Slowly drains all color to gray and refills it.",
        listOf(amount("Strength", 1f), speed("Breaths / loop", 1, 6, 1)) + grayRest() + across(),
        recolor { val k = amt; val ac = Across(this); val gray = GrayRest(this); PixFn { c, x, y -> gray.at(c, k * ac.pulse(x, y)) } },
        colors = listOf(grayColor()),
    )
    fx(
        EffectType.VALUE_QUANTIZE, "Value quantize", C, "Brightness collapses to a few steps but hues stay.",
        listOf(amount("Strength", 1f), n("levels", "Steps", 2, 12, 5, TrackHint.PLAIN),
            n("hues", "Hue steps (1 = all hues)", 1, 12, 1, TrackHint.PLAIN), n("sats", "Saturation steps (1 = as it is)", 1, 8, 1, TrackHint.PLAIN)),
        recolor {
            val hs = FloatArray(3); val m = (i("levels") - 1).coerceAtLeast(1).toFloat(); val k = amt
            val hues = i("hues"); val sats = i("sats") - 1
            PixFn { c, _, _ ->
                hsv(c, hs)
                val hh = if (hues > 1) floor(hs[0] * hues + 0.5f) / hues else hs[0]
                val ss = if (sats > 0) floor(hs[1] * sats + 0.5f) / sats else hs[1]
                mixRgb(c, fromHsv(hh, ss, floor(hs[2] * m + 0.5f) / m, A(c)), k)
            }
        },
    )
    fx(
        EffectType.SHADOW_LIFT_PULSE, "Shadow lift pulse", C, "Dark areas rise toward gray on a pulse, flattening contrast.",
        listOf(amount("Strength", 0.7f), speed("Pulses / loop", 1, 6, 1),
            f("reach", "Shadow reach", 0.2f, 1.5f, 0.6f, TrackHint.EXPOSURE)) + across(),
        recolor {
            val k = amt; val reach = p("reach"); val ac = Across(this)
            val to = liftTo(col("to")); val tr = to[0]; val tg = to[1]; val tb = to[2]
            PixFn { c, x, y ->
                val w = (1f - sm(0f, reach, lum(c))) * (k * ac.pulse(x, y))
                rgb(A(c), rf(c) + (tr - rf(c)) * w, gf(c) + (tg - gf(c)) * w, bf(c) + (tb - bf(c)) * w)
            }
        },
        colors = listOf(col("to", "Shadows rise to", 0xFF808080)),
    )
    fx(
        EffectType.HIGHLIGHT_CRUSH, "Highlight crush", C, "Bright areas flatten toward a ceiling value on a pulse.",
        listOf(amount("Strength", 0.7f), speed("Pulses / loop", 1, 6, 1), b("keep", "Keep the hues", false)) + across(),
        recolor {
            val k = 0.5f * amt; val keep = i("keep") != 0; val ac = Across(this)
            PixFn { c, x, y ->
                val ceil = 1f - k * ac.pulse(x, y)
                if (keep) {
                    val f = min(1f, ceil / max(0.01f, max(rf(c), max(gf(c), bf(c)))))
                    rgb(A(c), rf(c) * f, gf(c) * f, bf(c) * f)
                } else rgb(A(c), min(rf(c), ceil), min(gf(c), ceil), min(bf(c), ceil))
            }
        },
    )
    fx(
        EffectType.MIDTONE_SQUEEZE, "Midtone squeeze", C, "Midtones are compressed so only darks and lights remain.",
        listOf(amount("Strength", 0.8f), speed("Pulses / loop", 0, 6, 0),
            f("bias", "Dark or light", -0.3f, 0.3f, 0f, TrackHint.EXPOSURE), f("hard", "Harder", 0f, 1f, 0f, TrackHint.CONTRAST)) + across(),
        recolor {
            val a = amt; val ac = Across(this)
            val lo = 0.3f - p("bias") + 0.19f * p("hard"); val hi = 0.7f - p("bias") - 0.19f * p("hard")
            PixFn { c, x, y ->
                val k = a * ac.pulse(x, y)
                rgb(A(c), lerp(rf(c), sm(lo, hi, rf(c)), k), lerp(gf(c), sm(lo, hi, gf(c)), k), lerp(bf(c), sm(lo, hi, bf(c)), k))
            }
        },
    )
    fx(
        EffectType.CONTRAST_BREATH, "Contrast breathing", C, "Contrast rises and falls smoothly around mid gray.",
        listOf(amount("Strength", 0.6f), speed("Breaths / loop", 1, 6, 1), f("pivot", "Turning point", 0f, 1f, 0.5f, TrackHint.EXPOSURE)) + across(),
        recolor {
            val k = amt * 1.5f; val pv = p("pivot"); val ac = Across(this)
            PixFn { c, x, y ->
                val f = max(0.2f, 1f + k * ac.osc(x, y))
                rgb(A(c), pv + (rf(c) - pv) * f, pv + (gf(c) - pv) * f, pv + (bf(c) - pv) * f)
            }
        },
    )
    fx(
        EffectType.GAMMA_WOBBLE, "Gamma wobble", C, "Gamma oscillates, making the image sway between murky and washed-out.",
        listOf(amount("Strength", 0.6f), speed("Wobbles / loop", 1, 6, 1),
            f("apart", "Red, green, blue one after another", 0f, 1f, 0f, TrackHint.RAINBOW)) + across(),
        recolor {
            val k = amt * 0.9f; val apart = p("apart") / 3f; val ac = Across(this)
            fun gamma(back: Float) = kotlin.math.exp(k * sin(TAU * (sp * t - back)))
            val g0 = kotlin.math.exp(k * osc(sp)); val g1 = if (apart > 0f) gamma(apart) else g0; val g2 = if (apart > 0f) gamma(2f * apart) else g0
            if (!ac.on) PixFn { c, _, _ -> rgb(A(c), rf(c).pow(g0), gf(c).pow(g1), bf(c).pow(g2)) }
            else PixFn { c, x, y -> val q = ac.behind(x, y); rgb(A(c), rf(c).pow(gamma(q)), gf(c).pow(gamma(q + apart)), bf(c).pow(gamma(q + 2f * apart))) }
        },
    )
    fx(
        EffectType.EXPOSURE_STEPS, "Exposure steps", C, "Brightness climbs in discrete stops, then resets.",
        listOf(f("stops", "Total stops", 0f, 3f, 1.5f, TrackHint.EXPOSURE), n("steps", "Steps", 2, 8, 4, TrackHint.PLAIN),
            ch("order", "Order", 0, "Climbs, then resets", "Climbs and falls", "Falls, then resets"), n("times", "Times / loop", 1, 6, 1)) + partsInTurn(),
        recolor {
            val gains = exposureGains(); val now = step(gains.size * i("times").coerceAtLeast(1)); val parts = Parts(this)
            PixFn { c, x, y -> val gain = gains[Math.floorMod(now + parts.at(x, y), gains.size)]; rgb(A(c), rf(c) * gain, gf(c) * gain, bf(c) * gain) }
        },
    )
    fx(
        EffectType.BLACK_POINT_SLIDE, "Black point slide", C, "The black level sweeps up and down, revealing or hiding shadow detail.",
        listOf(amount("Strength", 0.6f), speed("Sweeps / loop", 1, 6, 1)) + across(),
        recolor {
            val k = amt * 0.5f; val ac = Across(this)
            val ink = col("ink"); val ir = rf(ink); val ig = gf(ink); val ib = bf(ink)
            PixFn { c, x, y ->
                val bp = k * (0.5f + 0.5f * ac.osc(x, y)); val inv = 1f / (1f - bp)
                val r = cl((rf(c) - bp) * inv); val g = cl((gf(c) - bp) * inv); val b = cl((bf(c) - bp) * inv)
                rgb(A(c), r + ir * (1f - r), g + ig * (1f - g), b + ib * (1f - b))
            }
        },
        colors = listOf(col("ink", "Color of the blacks", 0xFF000000)),
    )
    fx(
        EffectType.WHITE_POINT_SLIDE, "White point slide", C, "The white level sweeps down and up, burning highlights out.",
        listOf(amount("Strength", 0.6f), speed("Sweeps / loop", 1, 6, 1)) + across(),
        recolor {
            val k = amt * 0.6f; val ac = Across(this)
            val hot = col("hot"); val hr = rf(hot) - 1f; val hg = gf(hot) - 1f; val hb = bf(hot) - 1f
            PixFn { c, x, y ->
                val q = 0.5f + 0.5f * ac.osc(x, y); val inv = 1f / (1f - k * q)
                rgb(A(c), cl(rf(c) * inv) * (1f + hr * q), cl(gf(c) * inv) * (1f + hg * q), cl(bf(c) * inv) * (1f + hb * q))
            }
        },
        colors = listOf(col("hot", "Burns out to", 0xFFFFFFFF)),
    )
    fun GenReg.isolate(type: EffectType, label: String, desc: String, hue: Float) = fx(
        type, label, C, desc,
        listOf(amount("Gray", 1f, TrackHint.SATURATION), f("tolerance", "Range", 0.01f, 0.15f, 0.06f, TrackHint.WIDTH), soft(0.3f), speed("Blinks / loop", 0, 6, 0),
            b("invert", "Gray that color instead", false)) + grayRest(),
        recolor {
            val hs = FloatArray(3); val tol = p("tolerance"); val sf = p("soft") * 0.1f + 0.01f
            val k = amt * (if (sp == 0) 1f else pulse())
            val inv = i("invert") != 0; val gray = GrayRest(this)
            PixFn { c, _, _ ->
                hsv(c, hs)
                val keep = (1f - sm(tol, tol + sf, hueDist(hs[0], hue))) * sm(0.2f, 0.4f, hs[1])
                gray.at(c, k * (if (inv) keep else 1f - keep))
            }
        },
        colors = listOf(grayColor()),
    )
    isolate(EffectType.ISOLATE_BLUE, "Isolate blue", "Everything goes gray except blues.", 0.6f)
    isolate(EffectType.ISOLATE_YELLOW, "Isolate yellow", "Everything goes gray except yellows.", 0.15f)
    fx(
        EffectType.SPOT_COLOR_CYCLE, "Spot color cycle", C, "The one preserved hue moves around the wheel over time.",
        listOf(amount("Gray", 1f, TrackHint.SATURATION), f("hue", "Start hue", 0f, 360f, 0f, TrackHint.HUE, "%.0f°"), f("tolerance", "Range", 0.01f, 0.2f, 0.07f, TrackHint.WIDTH), speed("Turns / loop", -4, 4, 1),
            n("hues", "Hues kept, evenly apart", 1, 4, 1, TrackHint.PLAIN), b("invert", "Gray them instead", false)) + grayRest(),
        recolor {
            val hs = FloatArray(3); val target = fr(p("hue") / 360f + sp * t); val tol = p("tolerance"); val k = amt
            val hues = i("hues").coerceAtLeast(1); val inv = i("invert") != 0; val gray = GrayRest(this)
            PixFn { c, _, _ ->
                hsv(c, hs)
                val far = if (hues == 1) hueDist(hs[0], target) else hueDist(hs[0] * hues, target * hues) / hues
                val keep = (1f - sm(tol, tol + 0.06f, far)) * sm(0.15f, 0.35f, hs[1])
                gray.at(c, k * (if (inv) keep else 1f - keep))
            }
        },
        colors = listOf(grayColor()),
    )
    fx(
        EffectType.DARK_ONLY_TINT, "Dark only tint", C, "Only the shadows receive a tint color.",
        listOf(amount("Strength", 0.7f), soft(0.4f), speed("Pulses / loop", 0, 6, 0),
            f("reach", "Shadow reach", 0.4f, 2f, 1f, TrackHint.EXPOSURE, "×%.1f")) + slope("Fades to a second tint"),
        recolor {
            val tint = col("tint"); val e = (0.5f + p("soft") * 0.4f) * p("reach")
            val tint2 = col("tint2"); val slope = Slope(this)
            val k = amt * (if (sp == 0) 1f else 0.4f + 0.6f * pulse())
            PixFn { c, x, y -> mixRgb(c, if (slope.k > 0f) mix(tint, tint2, cl(slope.at(x, y) + 0.5f * slope.k)) else tint, (1f - sm(0f, e, lum(c))) * k) }
        },
        colors = listOf(col("tint", "Shadow tint", 0xFF2A5BD7), col("tint2", "Second tint", 0xFF9A2AD7)),
    )
    fx(
        EffectType.LIGHT_ONLY_TINT, "Light only tint", C, "Only the highlights receive a tint color.",
        listOf(amount("Strength", 0.7f), soft(0.4f), speed("Pulses / loop", 0, 6, 0),
            f("reach", "Highlight reach", 0.4f, 2f, 1f, TrackHint.EXPOSURE, "×%.1f")) + slope("Fades to a second tint"),
        recolor {
            val tint = col("tint"); val e = (0.5f + p("soft") * 0.4f) * p("reach")
            val tint2 = col("tint2"); val slope = Slope(this)
            val k = amt * (if (sp == 0) 1f else 0.4f + 0.6f * pulse())
            PixFn { c, x, y -> mixRgb(c, if (slope.k > 0f) mix(tint, tint2, cl(slope.at(x, y) + 0.5f * slope.k)) else tint, sm(1f - e, 1f, lum(c)) * k) }
        },
        colors = listOf(col("tint", "Highlight tint", 0xFFFFB347), col("tint2", "Second tint", 0xFFFF5FA8)),
    )
    fx(
        EffectType.MOOD_SWING, "Mood swing", C, "Slides between a cold blue mood and a warm amber mood.",
        listOf(amount("Strength", 0.7f), speed("Swings / loop", 1, 6, 1), f("hold", "Rests in each mood", 0f, 0.9f, 0f, TrackHint.WIDTH)) + across(),
        recolor {
            val cc = col("cold"); val wc = col("warm"); val k = amt * 0.7f; val hold = p("hold") * 0.5f; val ac = Across(this)
            val r0 = rf(cc); val g0 = gf(cc); val b0 = bf(cc); val r1 = rf(wc); val g1 = gf(wc); val b1 = bf(wc)
            PixFn { c, x, y ->
                var m = 0.5f + 0.5f * ac.osc(x, y)
                if (hold > 0f) m = sm(hold, 1f - hold, m)
                mixRgb(c, rgb(A(c), rf(c) * lerp(r0, r1, m) * 1.7f, gf(c) * lerp(g0, g1, m) * 1.7f, bf(c) * lerp(b0, b1, m) * 1.7f), k)
            }
        },
        colors = listOf(col("cold", "Cold mood", 0xFF5B8DEF), col("warm", "Warm mood", 0xFFFFB347)),
    )
    fx(
        EffectType.FEVER_DREAM, "Fever dream", C, "Slow magenta and orange shifts with uneven rhythm.",
        listOf(amount("Strength", 0.7f), speed("Drift / loop", 1, 6, 1), seed(),
            f("patches", "Drifts apart in patches", 0f, 1f, 0f, TrackHint.NOISE), size("Patch size", 0.4f).copy(visible = { it("patches") > 0f })),
        recolor {
            val s0 = hash(1, 2) * 3f; val m0 = 0.5f + 0.5f * tnoise(n, s0); val a = col("a"); val b = col("b"); val k = amt * 0.7f
            val r0 = rf(a); val g0 = gf(a); val b0 = bf(a); val r1 = rf(b); val g1 = gf(b); val b1 = bf(b)
            val patches = p("patches"); val sc = max(4f, (0.05f + p("size") * 0.5f) * u)
            PixFn { c, x, y ->
                val m = if (patches > 0f) 0.5f + 0.5f * tnoise(n, s0 + patches * noise(x / sc, y / sc, 3)) else m0
                mixRgb(c, rgb(A(c), rf(c) * lerp(r0, r1, m) * 1.6f, gf(c) * lerp(g0, g1, m) * 1.6f, bf(c) * lerp(b0, b1, m) * 1.6f), k)
            }
        },
        colors = listOf(col("a", "Magenta", 0xFFE0309A), col("b", "Orange", 0xFFFF8A2E)),
    )
    fx(
        EffectType.NAUSEA_TINT, "Nausea tint", C, "A sickly green-yellow cast creeps in and recedes.",
        listOf(amount("Strength", 0.7f), speed("Waves / loop", 1, 6, 1), f("pale", "Drains the colors", 0f, 1f, 0.3f, TrackHint.SATURATION)) + across(),
        recolor {
            val a = amt; val pale = p("pale"); val ac = Across(this); val tint = col("tint")
            PixFn { c, x, y ->
                val k = a * ac.pulse(x, y)
                val d = sat(c, 1f - pale * k)
                mixRgb(d, rgb(A(c), rf(tint) * (0.5f + 0.5f * lum(c)), gf(tint) * (0.5f + 0.5f * lum(c)), bf(tint) * (0.5f + 0.5f * lum(c))), k * 0.4f)
            }
        },
        colors = listOf(col("tint", "Cast", 0xFFA6C02A)),
    )
    fx(
        EffectType.COLD_OPEN, "Cold open", C, "Blue-teal shadows and a slight orange highlight, as in a film opening.",
        listOf(amount("Strength", 0.8f), speed("Pulses / loop", 0, 6, 0),
            f("balance", "More highlights", -0.4f, 0.4f, 0f, TrackHint.EXPOSURE), f("lights", "Highlight strength", 0f, 3f, 1f, TrackHint.PLAIN, "×%.1f"), f("sat", "Saturation", 0f, 2f, 1f, TrackHint.SATURATION)),
        recolor {
            val sh = col("shadow"); val hi = col("high"); val k = amt * (if (sp == 0) 1f else 0.5f + 0.5f * pulse())
            val bal = p("balance"); val lights = p("lights"); val sk = p("sat")
            PixFn { c0, _, _ ->
                val c = if (sk != 1f) sat(c0, sk) else c0
                val l = lum(c); val w = 1f - sm(0.2f - bal, 0.8f - bal, l)
                rgb(A(c), rf(c) + (rf(sh) - 0.5f) * w * k * 0.6f + (rf(hi) - 0.5f) * (1f - w) * k * 0.35f * lights,
                    gf(c) + (gf(sh) - 0.5f) * w * k * 0.6f + (gf(hi) - 0.5f) * (1f - w) * k * 0.35f * lights,
                    bf(c) + (bf(sh) - 0.5f) * w * k * 0.6f + (bf(hi) - 0.5f) * (1f - w) * k * 0.35f * lights)
            }
        },
        colors = listOf(col("shadow", "Shadows", 0xFF0E4A5A), col("high", "Highlights", 0xFFFFB070)),
    )
    fx(
        EffectType.WARM_MEMORY, "Warm memory", C, "Soft amber cast with lifted blacks, like a remembered scene.",
        listOf(amount("Strength", 0.8f), f("lift", "Lifted blacks", 0f, 1f, 0.5f), speed("Fades / loop", 0, 4, 0),
            f("pale", "Faded colors", 0f, 1f, 0f, TrackHint.SATURATION), f("edges", "Dark edges", 0f, 1f, 0f, TrackHint.EXPOSURE)),
        recolor {
            val am = col("amber"); val lift = 0.02f + 0.1f * p("lift"); val k = amt * (if (sp == 0) 1f else 0.5f + 0.5f * pulse())
            val pale = p("pale"); val edges = p("edges") * 0.8f; val inv = 1f / rad
            PixFn { c0, x, y ->
                val c = if (pale > 0f) sat(c0, 1f - pale) else c0
                val r = (lift + rf(c) * (1f - lift)) * lerp(1f, 0.6f + 0.6f * rf(am), k)
                val g = (lift + gf(c) * (1f - lift)) * lerp(1f, 0.6f + 0.6f * gf(am), k)
                val b = (lift + bf(c) * (1f - lift)) * lerp(1f, 0.6f + 0.6f * bf(am), k)
                if (edges > 0f) {
                    val d = 1f - edges * sm(0.35f, 1.1f, sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) * inv)
                    rgb(A(c), r * d, g * d, b * d)
                } else rgb(A(c), r, g, b)
            }
        },
        colors = listOf(col("amber", "Amber", 0xFFFFB86B)),
    )
    fx(
        EffectType.NEON_NOIR, "Neon noir", C, "Deep blacks with magenta and cyan only in the highlights.",
        listOf(amount("Strength", 0.8f), f("crush", "Black depth", 0f, 1f, 0.6f), speed("Flickers / loop", 0, 8, 0),
            ch("by", "Which neon where", 0, "Warm and cool parts", "Left and right", "Top and bottom", "Middle and edge"), f("cut", "Highlights from", 0.1f, 0.9f, 0.55f, TrackHint.EXPOSURE)),
        recolor {
            val a = col("a"); val b = col("b"); val cr = p("crush"); val k = amt * (if (sp == 0) 1f else 0.7f + 0.3f * pulse(n))
            val by = i("by"); val cut = p("cut"); val inv = 1f / rad
            val left = bounds.left; val ww = max(1f, bounds.width()); val top = bounds.top; val hh = max(1f, bounds.height())
            PixFn { c, x, y ->
                val l = lum(c); val dk = lerp(1f, sm(0.05f, 0.6f, l), cr)
                val hl = sm(cut, 1f, l) * k
                val tn = when (by) {
                    0 -> if (rf(c) >= bf(c)) a else b
                    1 -> mix(a, b, sm(0.35f, 0.65f, (x - left) / ww))
                    2 -> mix(a, b, sm(0.35f, 0.65f, (y - top) / hh))
                    else -> mix(a, b, sm(0.3f, 0.7f, sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) * inv))
                }
                rgb(A(c), rf(c) * dk + rf(tn) * hl * 0.6f, gf(c) * dk + gf(tn) * hl * 0.6f, bf(c) * dk + bf(tn) * hl * 0.6f)
            }
        },
        colors = listOf(col("a", "Warm highlights", 0xFFFF2E9A), col("b", "Cool highlights", 0xFF2EF2FF)),
    )
    fx(
        EffectType.DUSK_DIM, "Dusk dim", C, "Slow dimming toward violet, as the day ends.",
        listOf(amount("Strength", 0.8f), speed("Dusks / loop", 1, 4, 1), f("dark", "Darkness", 0.1f, 1f, 0.6f, TrackHint.EXPOSURE), f("hold", "Night lasts", 0f, 0.9f, 0f, TrackHint.WIDTH)) + across(),
        recolor {
            val a = amt; val vi = col("violet"); val dark = p("dark"); val hold = p("hold"); val ac = Across(this)
            PixFn { c, x, y ->
                var night = ac.pulse(x, y)
                if (hold > 0f) night = cl(night / (1f - hold))
                val k = a * night
                val d = 1f - dark * k
                rgb(A(c), rf(c) * d + rf(vi) * 0.25f * k, gf(c) * d + gf(vi) * 0.25f * k, bf(c) * d + bf(vi) * 0.25f * k)
            }
        },
        colors = listOf(col("violet", "Dusk", 0xFF5B3FA8)),
    )
    fx(
        EffectType.DAWN_BRIGHTEN, "Dawn brighten", C, "Slow rise from dark blue to warm light.",
        listOf(amount("Strength", 0.8f), speed("Dawns / loop", 1, 4, 1),
            f("night", "Night darkness", 0f, 1.3f, 1f, TrackHint.EXPOSURE, "×%.2f"), f("warm", "Morning warmth", 0f, 4f, 1f, TrackHint.PLAIN, "×%.1f")) + across(),
        recolor {
            val k = amt; val ac = Across(this); val f = dawnFactors()
            val nr = f[0]; val ng = f[1]; val nb = f[2]; val mr = f[3]; val mg = f[4]; val mb = f[5]
            PixFn { c, x, y ->
                val b = sm(0f, 1f, ac.pulse(x, y))
                val dr = rf(c) * nr; val dg = gf(c) * ng; val db = bf(c) * nb
                val lr = rf(c) * mr; val lg = gf(c) * mg; val lb = bf(c) * mb
                mixRgb(c, rgb(A(c), lerp(dr, lr, b), lerp(dg, lg, b), lerp(db, lb, b)), k)
            }
        },
    )
    fx(
        EffectType.ECLIPSE_TINT, "Eclipse tint", C, "Brightness falls with a copper rim tone, then recovers.",
        listOf(amount("Strength", 0.8f), speed("Eclipses / loop", 1, 4, 1),
            ch("kind", "Eclipse", 0, "Dims all of it", "The moon crosses"), f("rim", "Rim farther out", -0.4f, 0.4f, 0f, TrackHint.WIDTH), ch("shape", "Shape", 0, *SHAPE_METRICS)),
        recolor {
            val k = amt * pulse(sp); val cp = col("copper"); val inv = 1f / rad
            val moon = i("kind") == 1; val off = p("rim"); val shape = i("shape")
            val at = -3.6f + 7.2f * fr(sp * t); val full = amt
            PixFn { c, x, y ->
                val dx = (x - cx) * inv; val dy = (y - cy) * inv
                val rim: Float; val d: Float
                if (moon) {
                    // a dark disc from left to right with a glow around it
                    val q = shapeLen(dx - at, dy, shape) - off
                    d = 1f - 0.85f * full * (1f - sm(0.75f, 0.85f, q))
                    rim = sm(0.7f, 0.9f, q) * (1f - sm(0.9f, 1.4f, q)) * full
                } else {
                    rim = sm(0.4f + off, 1.1f + off, shapeLen(dx, dy, shape)) * k
                    d = 1f - 0.7f * k
                }
                rgb(A(c), rf(c) * d + rf(cp) * rim * 0.6f, gf(c) * d + gf(cp) * rim * 0.6f, bf(c) * d + bf(cp) * rim * 0.6f)
            }
        },
        colors = listOf(col("copper", "Copper", 0xFFB86A32)), anchor = "Center",
    )
    fx(
        EffectType.FLASHBULB_FADE, "Flashbulb fade", C, "A hard white flash that decays into a pale afterimage tint.",
        listOf(amount("Strength", 0.9f), speed("Flashes / loop", 1, 6, 1),
            f("decay", "Fades faster", 0.2f, 3f, 1f, TrackHint.SPEED, "×%.1f"), f("after", "Afterimage", 0f, 1f, 0.15f, TrackHint.OPACITY)),
        recolor {
            val q = fr(sp * t); val fl = kotlin.math.exp(-q * 8f * p("decay")) * amt; val af = (1f - q) * (1f - q) * p("after") * amt; val tn = col("tint")
            val hot = col("flash"); val hr = rf(hot); val hg = gf(hot); val hb = bf(hot)
            PixFn { c, _, _ ->
                rgb(A(c), lerp(rf(c), hr, fl) + rf(tn) * af, lerp(gf(c), hg, fl) + gf(tn) * af, lerp(bf(c), hb, fl) + bf(tn) * af)
            }
        },
        colors = listOf(col("tint", "Afterimage", 0xFFFFE8F0), col("flash", "Flash", 0xFFFFFFFF)),
    )
    fx(
        EffectType.LUMA_ONLY_PULSE, "Luma only pulse", C, "Brightness pulses while color information stays untouched.",
        listOf(amount("Strength", 0.7f), speed("Pulses / loop", 1, 8, 2), b("scale", "Dims and lights (keeps the contrast)", false)) + across(),
        recolor {
            val k = amt * 0.4f; val scale = i("scale") != 0; val ac = Across(this)
            PixFn { c, x, y ->
                val dl = k * ac.osc(x, y)
                if (scale) { val f = 1f + 1.5f * dl; rgb(A(c), rf(c) * f, gf(c) * f, bf(c) * f) } else rgb(A(c), rf(c) + dl, gf(c) + dl, bf(c) + dl)
            }
        },
    )
    fx(
        EffectType.ALT_FRAME_INVERT, "Alternate frame invert", C, "Colors invert every other beat in a hard stutter.",
        listOf(amount("Strength", 1f), speed("Beats / loop", 1, 12, 4),
            ch("kind", "Inverts", 0, "Everything", "Light and dark", "Only the hues"), f("share", "Share of the beat", 0.1f, 0.9f, 0.5f, TrackHint.WIDTH)) + partsInTurn(),
        recolor {
            val on = invertOn(); val k = amt; val kind = i("kind"); val parts = Parts(this); val hs = FloatArray(3)
            if (!on && parts.split == 0) null else PixFn { c, x, y ->
                if (on != (parts.at(x, y) and 1 == 0)) c else when (kind) {
                    1 -> { val d = 1f - 2f * lum(c); mixRgb(c, rgb(A(c), rf(c) + d, gf(c) + d, bf(c) + d), k) }
                    2 -> { hsv(c, hs); mixRgb(c, fromHsv(hs[0] + 0.5f, hs[1], hs[2], A(c)), k) }
                    else -> mixRgb(c, rgb(A(c), 1f - rf(c), 1f - gf(c), 1f - bf(c)), k)
                }
            }
        },
    )
    fx(
        EffectType.PALETTE_FADE_LOCK, "Palette fade lock", C, "Colors lock onto a small palette progressively through the loop.",
        listOf(amount("Strength", 1f), n("levels", "Final steps", 2, 8, 3, TrackHint.PLAIN), speed("Locks / loop", 1, 4, 1),
            ch("motion", "Motion", 0, "Locks, then lets go at once", "Locks and lets go", "Stays locked"), ch("by", "Steps of", 0, "Each channel", "Brightness")),
        recolor {
            val ease = lockEase(); val light = i("by") == 1; val lv = 16f - (16f - i("levels")) * ease; val m = max(1f, lv - 1f); val k = amt
            PixFn { c, _, _ ->
                if (light) {
                    val l = lum(c); val f = floor(l * m + 0.5f) / m / max(l, 0.01f)
                    mixRgb(c, rgb(A(c), rf(c) * f, gf(c) * f, bf(c) * f), k)
                } else mixRgb(c, rgb(A(c), floor(rf(c) * m + 0.5f) / m, floor(gf(c) * m + 0.5f) / m, floor(bf(c) * m + 0.5f) / m), k)
            }
        },
    )
    fx(
        EffectType.GEL_FILTERS, "Gel filters", C, "Stage-style colored gels laid over the image in soft regions.",
        listOf(amount("Strength", 0.8f), f("size", "Gel size", 0.1f, 1f, 0.4f, TrackHint.WIDTH), speed("Drifts / loop", 0, 4, 1), seed(),
            ch("layout", "Gels lie", 0, "In patches", "In stripes", "In rings"), ang(def = 45f).copy(visible = { it("layout").toInt() == 1 }), f("edge", "Hard edges", 0f, 1f, 0f, TrackHint.SOFTNESS)),
        recolor {
            val a = col("a"); val b = col("b"); val c0 = col("c"); val sc = max(8f, p("size") * u * 0.8f); val k = amt * 0.8f
            val layout = i("layout"); val edge = p("edge"); val an = Math.toRadians(p("angle").toDouble())
            val ca = kotlin.math.cos(an).toFloat(); val sa = sin(an).toFloat()
            PixFn { c, x, y ->
                val v = if (layout == 1) 0.5f + 0.35f * sin(TAU * ((x * ca + y * sa) / sc * 0.5f - sp * t))
                    else if (layout == 2) 0.5f + 0.35f * sin(TAU * (sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / sc * 0.5f - sp * t))
                    else if (sp == 0) noise(x / sc, y / sc, 4) else loopNoise(x / sc, y / sc, sp, 1.5f, 4)
                var q = cl((v - 0.25f) * 2f)
                if (edge > 0f) q = lerp(q, min(floor(q * 3f), 2f) * 0.5f, edge)
                val g = if (q < 0.5f) mix(a, b, q * 2f) else mix(b, c0, q * 2f - 1f)
                mixRgb(c, rgb(A(c), rf(c) * rf(g) * 1.8f, gf(c) * gf(g) * 1.8f, bf(c) * bf(g) * 1.8f), k)
            }
        },
        colors = listOf(col("a", "Gel 1", 0xFFFF3A6A), col("b", "Gel 2", 0xFF3AA0FF), col("c", "Gel 3", 0xFFFFD23A)),
    )
    fx(
        EffectType.COLOR_QUAKE, "Color quake", C, "Colors shake by hue jitter in short bursts.",
        listOf(amount("Strength", 0.7f), size("Block size", 0.3f), speed("Bursts / loop", 1, 8, 3), seed(),
            f("share", "Burst length", 0.05f, 1f, 0.35f, TrackHint.WIDTH), ch("shape", "Shakes in", 0, "Blocks", "Rows", "Columns"), f("flash", "Brightness shakes too", 0f, 1f, 0f, TrackHint.EXPOSURE)),
        recolor {
            val on = fr(sp * t) < p("share"); val st = step(n * 12); val bs = max(2f, (0.01f + p("size") * 0.06f) * u); val deg = amt * 120f
            val shape = i("shape"); val flash = p("flash") * 1.2f
            if (!on) null else PixFn { c, x, y ->
                val bx = if (shape == 1) 0 else (x / bs).toInt(); val by = if (shape == 2) 0 else (y / bs).toInt()
                val o = hueRot(c, (hash(bx, by, st) - 0.5f) * deg)
                if (flash > 0f) { val f = 1f + (hash(bx, by, st + 500) - 0.5f) * flash; rgb(A(o), rf(o) * f, gf(o) * f, bf(o) * f) } else o
            }
        },
    )
    fx(
        EffectType.COLOR_TEMP_DIAL, "Color temperature dial", C, "A visible dial-like sweep from 2000 K to 9000 K and back.",
        listOf(amount("Strength", 0.8f), speed("Sweeps / loop", 1, 4, 1),
            f("bias", "Cooler or warmer", -1f, 1f, 0f), f("tint", "Magenta or green", -1f, 1f, 0f)) + across(),
        recolor {
            val a = amt; val bias = p("bias") * 0.35f; val green = p("tint") * 0.3f; val ac = Across(this)
            PixFn { c, x, y ->
                val k = ac.osc(x, y) * a * 0.35f + bias
                rgb(A(c), rf(c) * (1f + k), gf(c) * (1f + k * 0.1f + green), bf(c) * (1f - k))
            }
        },
    )
    fx(
        EffectType.RAINBOW_POSTERIZE, "Rainbow posterize", C, "Posterize steps each get their own spectral color.",
        listOf(amount("Strength", 0.85f), n("levels", "Steps", 3, 12, 6, TrackHint.PLAIN), speed("Turns / loop", -4, 4, 1),
            f("sat", "Saturation", 0f, 1f, 0.8f, TrackHint.SATURATION)) + hueRange() + slope("Steps slant"),
        recolor {
            val lv = i("levels").coerceAtLeast(2); val off = sp * t; val k = amt; val sk = p("sat"); val hues = HueRange(this); val slope = Slope(this)
            PixFn { c, x, y ->
                val idx = floor((lum(c) + slope.at(x, y)) * lv).coerceIn(0f, lv - 1f)
                mixRgb(c, fromHsv(hues.at(idx / lv + off), sk, 0.4f + 0.6f * (idx + 0.5f) / lv, A(c)), k)
            }
        },
    )
    fx(
        EffectType.FILM_STOCK_SWAP, "Film stock swap", C, "Cuts between the color biases of several imagined film stocks.",
        listOf(amount("Strength", 0.8f), speed("Cuts / loop", 1, 8, 4),
            f("fade", "Cross-fades", 0f, 1f, 0f, TrackHint.SOFTNESS), f("grain", "Grain", 0f, 1f, 0f, TrackHint.NOISE)),
        recolor {
            val k = amt; val s = filmStock()
            val gr = s[0]; val gg = s[1]; val gb = s[2]; val sk = s[3]
            val grain = p("grain") * 0.35f; val gs = max(1f, u / 300f); val gf0 = step(n * 12) % 12
            PixFn { c, x, y ->
                val d = sat(c, sk)
                val nz = if (grain > 0f) (hash((x / gs).toInt(), (y / gs).toInt(), gf0) - 0.5f) * grain else 0f
                mixRgb(c, rgb(A(c), rf(d) * gr + nz, gf(d) * gg + nz, bf(d) * gb + nz), k)
            }
        },
    )
}
