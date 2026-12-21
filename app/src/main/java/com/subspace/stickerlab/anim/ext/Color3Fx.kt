package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** Color effects, set 3: tone curves, spot colors, split toning and moods (docs/effect-ideas/01-color.md). */
internal fun GenReg.color3Fx() {
    val C = ModGroup.COLOR

    fx(
        ModType.VIBRANCE_BOOST, "Vibrance boost", C, "Raises saturation more for dull colors than for already strong ones.",
        listOf(amount("Strength", 0.8f), f("protect", "Protect skin", 0f, 1f, 0.3f)),
        recolor {
            val hs = FloatArray(3); val pr = p("protect"); val k = amt
            PixFn { c, _, _ ->
                hsv(c, hs)
                val skin = (1f - sm(0.04f, 0.1f, hueDist(hs[0], 0.06f))) * pr
                val ns = hs[1] + (1f - hs[1]) * (1f - hs[1]) * k * 1.2f * (1f - skin)
                fromHsv(hs[0], ns, hs[2], A(c))
            }
        },
    )
    fx(
        ModType.SAT_WAVE_V, "Saturation wave", C, "A band of full saturation travels down while the rest stays muted.",
        listOf(amount("Muted", 0.8f), f("band", "Band width", 0.05f, 1f, 0.3f, TrackHint.WIDTH), speed("Passes / loop", 1, 6, 1)),
        recolor {
            val bh = max(1f, bounds.height()); val top = bounds.top; val bw = p("band"); val k = amt
            PixFn { c, _, y ->
                val v = (y - top) / bh
                val d = abs(fr(v - sp * t + 0.5f) - 0.5f)
                val w = 1f - sm(0f, bw * 0.5f, d)
                sat(c, 1f - k + k * w)
            }
        },
    )
    fx(
        ModType.GRAY_BREATH, "Gray breath", C, "Slowly drains all color to gray and refills it.",
        listOf(amount("Strength", 1f), speed("Breaths / loop", 1, 6, 1)),
        recolor { val k = amt * pulse(sp); PixFn { c, _, _ -> sat(c, 1f - k) } },
    )
    fx(
        ModType.VALUE_QUANTIZE, "Value quantize", C, "Brightness collapses to a few steps but hues stay.",
        listOf(amount("Strength", 1f), n("levels", "Steps", 2, 12, 5, TrackHint.PLAIN)),
        recolor {
            val hs = FloatArray(3); val m = (i("levels") - 1).coerceAtLeast(1).toFloat(); val k = amt
            PixFn { c, _, _ ->
                hsv(c, hs)
                mixRgb(c, fromHsv(hs[0], hs[1], floor(hs[2] * m + 0.5f) / m, A(c)), k)
            }
        },
    )
    fx(
        ModType.SHADOW_LIFT_PULSE, "Shadow lift pulse", C, "Dark areas rise toward gray on a pulse, flattening contrast.",
        listOf(amount("Strength", 0.7f), speed("Pulses / loop", 1, 6, 1)),
        recolor {
            val k = amt * pulse(sp)
            PixFn { c, _, _ ->
                val w = (1f - sm(0f, 0.6f, lum(c))) * k
                rgb(A(c), rf(c) + (0.5f - rf(c)) * w, gf(c) + (0.5f - gf(c)) * w, bf(c) + (0.5f - bf(c)) * w)
            }
        },
    )
    fx(
        ModType.HIGHLIGHT_CRUSH, "Highlight crush", C, "Bright areas flatten toward a ceiling value on a pulse.",
        listOf(amount("Strength", 0.7f), speed("Pulses / loop", 1, 6, 1)),
        recolor {
            val ceil = 1f - 0.5f * amt * pulse(sp)
            PixFn { c, _, _ -> rgb(A(c), min(rf(c), ceil), min(gf(c), ceil), min(bf(c), ceil)) }
        },
    )
    fx(
        ModType.MIDTONE_SQUEEZE, "Midtone squeeze", C, "Midtones are compressed so only darks and lights remain.",
        listOf(amount("Strength", 0.8f), speed("Pulses / loop", 0, 6, 0)),
        recolor {
            val k = amt * (if (sp == 0) 1f else pulse(sp))
            PixFn { c, _, _ ->
                rgb(A(c), lerp(rf(c), sm(0.3f, 0.7f, rf(c)), k), lerp(gf(c), sm(0.3f, 0.7f, gf(c)), k), lerp(bf(c), sm(0.3f, 0.7f, bf(c)), k))
            }
        },
    )
    fx(
        ModType.CONTRAST_BREATH, "Contrast breathing", C, "Contrast rises and falls smoothly around mid gray.",
        listOf(amount("Strength", 0.6f), speed("Breaths / loop", 1, 6, 1)),
        recolor {
            val f = max(0.2f, 1f + amt * 1.5f * osc(sp))
            PixFn { c, _, _ -> rgb(A(c), 0.5f + (rf(c) - 0.5f) * f, 0.5f + (gf(c) - 0.5f) * f, 0.5f + (bf(c) - 0.5f) * f) }
        },
    )
    fx(
        ModType.GAMMA_WOBBLE, "Gamma wobble", C, "Gamma oscillates, making the image sway between murky and washed-out.",
        listOf(amount("Strength", 0.6f), speed("Wobbles / loop", 1, 6, 1)),
        recolor {
            val g = kotlin.math.exp(amt * 0.9f * osc(sp))
            PixFn { c, _, _ -> rgb(A(c), rf(c).pow(g), gf(c).pow(g), bf(c).pow(g)) }
        },
    )
    fx(
        ModType.EXPOSURE_STEPS, "Exposure steps", C, "Brightness climbs in discrete stops, then resets.",
        listOf(f("stops", "Total stops", 0f, 3f, 1.5f, TrackHint.EXPOSURE), n("steps", "Steps", 2, 8, 4, TrackHint.PLAIN)),
        recolor {
            val st = i("steps").coerceAtLeast(2)
            val gain = 2.0.pow((p("stops") * step(st) / (st - 1f)).toDouble()).toFloat()
            PixFn { c, _, _ -> rgb(A(c), rf(c) * gain, gf(c) * gain, bf(c) * gain) }
        },
    )
    fx(
        ModType.BLACK_POINT_SLIDE, "Black point slide", C, "The black level sweeps up and down, revealing or hiding shadow detail.",
        listOf(amount("Strength", 0.6f), speed("Sweeps / loop", 1, 6, 1)),
        recolor {
            val bp = amt * 0.5f * (0.5f + 0.5f * osc(sp)); val inv = 1f / (1f - bp)
            PixFn { c, _, _ -> rgb(A(c), (rf(c) - bp) * inv, (gf(c) - bp) * inv, (bf(c) - bp) * inv) }
        },
    )
    fx(
        ModType.WHITE_POINT_SLIDE, "White point slide", C, "The white level sweeps down and up, burning highlights out.",
        listOf(amount("Strength", 0.6f), speed("Sweeps / loop", 1, 6, 1)),
        recolor {
            val inv = 1f / (1f - amt * 0.6f * (0.5f + 0.5f * osc(sp)))
            PixFn { c, _, _ -> rgb(A(c), rf(c) * inv, gf(c) * inv, bf(c) * inv) }
        },
    )
    fun GenReg.isolate(type: ModType, label: String, desc: String, hue: Float) = fx(
        type, label, C, desc,
        listOf(amount("Gray", 1f, TrackHint.SATURATION), f("tolerance", "Range", 0.01f, 0.15f, 0.06f, TrackHint.WIDTH), soft(0.3f), speed("Blinks / loop", 0, 6, 0)),
        recolor {
            val hs = FloatArray(3); val tol = p("tolerance"); val sf = p("soft") * 0.1f + 0.01f
            val k = amt * (if (sp == 0) 1f else pulse())
            PixFn { c, _, _ ->
                hsv(c, hs)
                val keep = (1f - sm(tol, tol + sf, hueDist(hs[0], hue))) * sm(0.2f, 0.4f, hs[1])
                sat(c, 1f - k * (1f - keep))
            }
        },
    )
    isolate(ModType.ISOLATE_BLUE, "Isolate blue", "Everything goes gray except blues.", 0.6f)
    isolate(ModType.ISOLATE_YELLOW, "Isolate yellow", "Everything goes gray except yellows.", 0.15f)
    fx(
        ModType.SPOT_COLOR_CYCLE, "Spot color cycle", C, "The one preserved hue moves around the wheel over time.",
        listOf(amount("Gray", 1f, TrackHint.SATURATION), f("hue", "Start hue", 0f, 360f, 0f, TrackHint.HUE, "%.0f°"), f("tolerance", "Range", 0.01f, 0.2f, 0.07f, TrackHint.WIDTH), speed("Turns / loop", -4, 4, 1)),
        recolor {
            val hs = FloatArray(3); val target = fr(p("hue") / 360f + sp * t); val tol = p("tolerance"); val k = amt
            PixFn { c, _, _ ->
                hsv(c, hs)
                val keep = (1f - sm(tol, tol + 0.06f, hueDist(hs[0], target))) * sm(0.15f, 0.35f, hs[1])
                sat(c, 1f - k * (1f - keep))
            }
        },
    )
    fx(
        ModType.DARK_ONLY_TINT, "Dark only tint", C, "Only the shadows receive a tint color.",
        listOf(amount("Strength", 0.7f), soft(0.4f), speed("Pulses / loop", 0, 6, 0)),
        recolor {
            val tint = col("tint"); val e = 0.5f + p("soft") * 0.4f
            val k = amt * (if (sp == 0) 1f else 0.4f + 0.6f * pulse())
            PixFn { c, _, _ -> mixRgb(c, tint, (1f - sm(0f, e, lum(c))) * k) }
        },
        colors = listOf(col("tint", "Shadow tint", 0xFF2A5BD7)),
    )
    fx(
        ModType.LIGHT_ONLY_TINT, "Light only tint", C, "Only the highlights receive a tint color.",
        listOf(amount("Strength", 0.7f), soft(0.4f), speed("Pulses / loop", 0, 6, 0)),
        recolor {
            val tint = col("tint"); val e = 0.5f + p("soft") * 0.4f
            val k = amt * (if (sp == 0) 1f else 0.4f + 0.6f * pulse())
            PixFn { c, _, _ -> mixRgb(c, tint, sm(1f - e, 1f, lum(c)) * k) }
        },
        colors = listOf(col("tint", "Highlight tint", 0xFFFFB347)),
    )
    fx(
        ModType.MOOD_SWING, "Mood swing", C, "Slides between a cold blue mood and a warm amber mood.",
        listOf(amount("Strength", 0.7f), speed("Swings / loop", 1, 6, 1)),
        recolor {
            val m = 0.5f + 0.5f * osc(sp); val cc = col("cold"); val wc = col("warm")
            val tr = lerp(rf(cc), rf(wc), m); val tg = lerp(gf(cc), gf(wc), m); val tb = lerp(bf(cc), bf(wc), m); val k = amt * 0.7f
            PixFn { c, _, _ -> mixRgb(c, rgb(A(c), rf(c) * tr * 1.7f, gf(c) * tg * 1.7f, bf(c) * tb * 1.7f), k) }
        },
        colors = listOf(col("cold", "Cold mood", 0xFF5B8DEF), col("warm", "Warm mood", 0xFFFFB347)),
    )
    fx(
        ModType.FEVER_DREAM, "Fever dream", C, "Slow magenta and orange shifts with uneven rhythm.",
        listOf(amount("Strength", 0.7f), speed("Drift / loop", 1, 6, 1), seed()),
        recolor {
            val m = 0.5f + 0.5f * tnoise(n, hash(1, 2) * 3f); val a = col("a"); val b = col("b")
            val tr = lerp(rf(a), rf(b), m); val tg = lerp(gf(a), gf(b), m); val tb = lerp(bf(a), bf(b), m); val k = amt * 0.7f
            PixFn { c, _, _ -> mixRgb(c, rgb(A(c), rf(c) * tr * 1.6f, gf(c) * tg * 1.6f, bf(c) * tb * 1.6f), k) }
        },
        colors = listOf(col("a", "Magenta", 0xFFE0309A), col("b", "Orange", 0xFFFF8A2E)),
    )
    fx(
        ModType.NAUSEA_TINT, "Nausea tint", C, "A sickly green-yellow cast creeps in and recedes.",
        listOf(amount("Strength", 0.7f), speed("Waves / loop", 1, 6, 1)),
        recolor {
            val k = amt * pulse(sp); val tint = col("tint")
            PixFn { c, _, _ ->
                val d = sat(c, 1f - 0.3f * k)
                mixRgb(d, rgb(A(c), rf(tint) * (0.5f + 0.5f * lum(c)), gf(tint) * (0.5f + 0.5f * lum(c)), bf(tint) * (0.5f + 0.5f * lum(c))), k * 0.4f)
            }
        },
        colors = listOf(col("tint", "Cast", 0xFFA6C02A)),
    )
    fx(
        ModType.COLD_OPEN, "Cold open", C, "Blue-teal shadows and a slight orange highlight, as in a film opening.",
        listOf(amount("Strength", 0.8f), speed("Pulses / loop", 0, 6, 0)),
        recolor {
            val sh = col("shadow"); val hi = col("high"); val k = amt * (if (sp == 0) 1f else 0.5f + 0.5f * pulse())
            PixFn { c, _, _ ->
                val l = lum(c); val w = 1f - sm(0.2f, 0.8f, l)
                rgb(A(c), rf(c) + (rf(sh) - 0.5f) * w * k * 0.6f + (rf(hi) - 0.5f) * (1f - w) * k * 0.35f,
                    gf(c) + (gf(sh) - 0.5f) * w * k * 0.6f + (gf(hi) - 0.5f) * (1f - w) * k * 0.35f,
                    bf(c) + (bf(sh) - 0.5f) * w * k * 0.6f + (bf(hi) - 0.5f) * (1f - w) * k * 0.35f)
            }
        },
        colors = listOf(col("shadow", "Shadows", 0xFF0E4A5A), col("high", "Highlights", 0xFFFFB070)),
    )
    fx(
        ModType.WARM_MEMORY, "Warm memory", C, "Soft amber cast with lifted blacks, like a remembered scene.",
        listOf(amount("Strength", 0.8f), f("lift", "Lifted blacks", 0f, 1f, 0.5f), speed("Fades / loop", 0, 4, 0)),
        recolor {
            val am = col("amber"); val lift = 0.02f + 0.1f * p("lift"); val k = amt * (if (sp == 0) 1f else 0.5f + 0.5f * pulse())
            PixFn { c, _, _ ->
                val r = (lift + rf(c) * (1f - lift)) * lerp(1f, 0.6f + 0.6f * rf(am), k)
                val g = (lift + gf(c) * (1f - lift)) * lerp(1f, 0.6f + 0.6f * gf(am), k)
                val b = (lift + bf(c) * (1f - lift)) * lerp(1f, 0.6f + 0.6f * bf(am), k)
                rgb(A(c), r, g, b)
            }
        },
        colors = listOf(col("amber", "Amber", 0xFFFFB86B)),
    )
    fx(
        ModType.NEON_NOIR, "Neon noir", C, "Deep blacks with magenta and cyan only in the highlights.",
        listOf(amount("Strength", 0.8f), f("crush", "Black depth", 0f, 1f, 0.6f), speed("Flickers / loop", 0, 8, 0)),
        recolor {
            val a = col("a"); val b = col("b"); val cr = p("crush"); val k = amt * (if (sp == 0) 1f else 0.7f + 0.3f * pulse(n))
            PixFn { c, _, _ ->
                val l = lum(c); val dk = lerp(1f, sm(0.05f, 0.6f, l), cr)
                val hl = sm(0.55f, 1f, l) * k
                val tn = if (rf(c) >= bf(c)) a else b
                rgb(A(c), rf(c) * dk + rf(tn) * hl * 0.6f, gf(c) * dk + gf(tn) * hl * 0.6f, bf(c) * dk + bf(tn) * hl * 0.6f)
            }
        },
        colors = listOf(col("a", "Warm highlights", 0xFFFF2E9A), col("b", "Cool highlights", 0xFF2EF2FF)),
    )
    fx(
        ModType.DUSK_DIM, "Dusk dim", C, "Slow dimming toward violet, as the day ends.",
        listOf(amount("Strength", 0.8f), speed("Dusks / loop", 1, 4, 1)),
        recolor {
            val k = amt * pulse(sp); val vi = col("violet")
            PixFn { c, _, _ ->
                val d = 1f - 0.6f * k
                rgb(A(c), rf(c) * d + rf(vi) * 0.25f * k, gf(c) * d + gf(vi) * 0.25f * k, bf(c) * d + bf(vi) * 0.25f * k)
            }
        },
        colors = listOf(col("violet", "Dusk", 0xFF5B3FA8)),
    )
    fx(
        ModType.DAWN_BRIGHTEN, "Dawn brighten", C, "Slow rise from dark blue to warm light.",
        listOf(amount("Strength", 0.8f), speed("Dawns / loop", 1, 4, 1)),
        recolor {
            val b = sm(0f, 1f, pulse(sp)); val k = amt
            PixFn { c, _, _ ->
                val dr = rf(c) * 0.25f; val dg = gf(c) * 0.3f; val db = bf(c) * 0.55f
                val lr = rf(c) * 1.1f; val lg = gf(c) * 1.0f; val lb = bf(c) * 0.85f
                mixRgb(c, rgb(A(c), lerp(dr, lr, b), lerp(dg, lg, b), lerp(db, lb, b)), k)
            }
        },
    )
    fx(
        ModType.ECLIPSE_TINT, "Eclipse tint", C, "Brightness falls with a copper rim tone, then recovers.",
        listOf(amount("Strength", 0.8f), speed("Eclipses / loop", 1, 4, 1)),
        recolor {
            val k = amt * pulse(sp); val cp = col("copper"); val inv = 1f / rad
            PixFn { c, x, y ->
                val dx = (x - cx) * inv; val dy = (y - cy) * inv
                val rim = sm(0.4f, 1.1f, sqrt(dx * dx + dy * dy)) * k
                val d = 1f - 0.7f * k
                rgb(A(c), rf(c) * d + rf(cp) * rim * 0.6f, gf(c) * d + gf(cp) * rim * 0.6f, bf(c) * d + bf(cp) * rim * 0.6f)
            }
        },
        colors = listOf(col("copper", "Copper", 0xFFB86A32)), anchor = "Center",
    )
    fx(
        ModType.FLASHBULB_FADE, "Flashbulb fade", C, "A hard white flash that decays into a pale afterimage tint.",
        listOf(amount("Strength", 0.9f), speed("Flashes / loop", 1, 6, 1)),
        recolor {
            val q = fr(sp * t); val fl = kotlin.math.exp(-q * 8f) * amt; val af = (1f - q) * (1f - q) * 0.15f * amt; val tn = col("tint")
            PixFn { c, _, _ ->
                rgb(A(c), lerp(rf(c), 1f, fl) + rf(tn) * af, lerp(gf(c), 1f, fl) + gf(tn) * af, lerp(bf(c), 1f, fl) + bf(tn) * af)
            }
        },
        colors = listOf(col("tint", "Afterimage", 0xFFFFE8F0)),
    )
    fx(
        ModType.LUMA_ONLY_PULSE, "Luma only pulse", C, "Brightness pulses while color information stays untouched.",
        listOf(amount("Strength", 0.7f), speed("Pulses / loop", 1, 8, 2)),
        recolor {
            val dl = amt * 0.4f * osc(sp)
            PixFn { c, _, _ -> rgb(A(c), rf(c) + dl, gf(c) + dl, bf(c) + dl) }
        },
    )
    fx(
        ModType.ALT_FRAME_INVERT, "Alternate frame invert", C, "Colors invert every other beat in a hard stutter.",
        listOf(amount("Strength", 1f), speed("Beats / loop", 1, 12, 4)),
        recolor {
            val on = step(2 * n) % 2 == 1; val k = amt
            if (!on) null else PixFn { c, _, _ -> mixRgb(c, rgb(A(c), 1f - rf(c), 1f - gf(c), 1f - bf(c)), k) }
        },
    )
    fx(
        ModType.PALETTE_FADE_LOCK, "Palette fade lock", C, "Colors lock onto a small palette progressively through the loop.",
        listOf(amount("Strength", 1f), n("levels", "Final steps", 2, 8, 3, TrackHint.PLAIN), speed("Locks / loop", 1, 4, 1)),
        recolor {
            val ease = sm(0.1f, 0.9f, fr(sp * t)); val lv = 16f - (16f - i("levels")) * ease; val m = max(1f, lv - 1f); val k = amt
            PixFn { c, _, _ ->
                mixRgb(c, rgb(A(c), floor(rf(c) * m + 0.5f) / m, floor(gf(c) * m + 0.5f) / m, floor(bf(c) * m + 0.5f) / m), k)
            }
        },
    )
    fx(
        ModType.GEL_FILTERS, "Gel filters", C, "Stage-style colored gels laid over the image in soft regions.",
        listOf(amount("Strength", 0.8f), f("size", "Gel size", 0.1f, 1f, 0.4f, TrackHint.WIDTH), speed("Drifts / loop", 0, 4, 1), seed()),
        recolor {
            val a = col("a"); val b = col("b"); val c0 = col("c"); val sc = max(8f, p("size") * u * 0.8f); val k = amt * 0.8f
            PixFn { c, x, y ->
                val v = if (sp == 0) noise(x / sc, y / sc, 4) else loopNoise(x / sc, y / sc, sp, 1.5f, 4)
                val q = cl((v - 0.25f) * 2f)
                val g = if (q < 0.5f) mix(a, b, q * 2f) else mix(b, c0, q * 2f - 1f)
                mixRgb(c, rgb(A(c), rf(c) * rf(g) * 1.8f, gf(c) * gf(g) * 1.8f, bf(c) * bf(g) * 1.8f), k)
            }
        },
        colors = listOf(col("a", "Gel 1", 0xFFFF3A6A), col("b", "Gel 2", 0xFF3AA0FF), col("c", "Gel 3", 0xFFFFD23A)),
    )
    fx(
        ModType.COLOR_QUAKE, "Color quake", C, "Colors shake by hue jitter in short bursts.",
        listOf(amount("Strength", 0.7f), size("Block size", 0.3f), speed("Bursts / loop", 1, 8, 3), seed()),
        recolor {
            val on = fr(sp * t) < 0.35f; val st = step(n * 12); val bs = max(2f, (0.01f + p("size") * 0.06f) * u); val deg = amt * 120f
            if (!on) null else PixFn { c, x, y -> hueRot(c, (hash((x / bs).toInt(), (y / bs).toInt(), st) - 0.5f) * deg) }
        },
    )
    fx(
        ModType.COLOR_TEMP_DIAL, "Color temperature dial", C, "A visible dial-like sweep from 2000 K to 9000 K and back.",
        listOf(amount("Strength", 0.8f), speed("Sweeps / loop", 1, 4, 1)),
        recolor {
            val k = osc(sp) * amt * 0.35f
            PixFn { c, _, _ -> rgb(A(c), rf(c) * (1f + k), gf(c) * (1f + k * 0.1f), bf(c) * (1f - k)) }
        },
    )
    fx(
        ModType.RAINBOW_POSTERIZE, "Rainbow posterize", C, "Posterize steps each get their own spectral color.",
        listOf(amount("Strength", 0.85f), n("levels", "Steps", 3, 12, 6, TrackHint.PLAIN), speed("Turns / loop", -4, 4, 1)),
        recolor {
            val lv = i("levels").coerceAtLeast(2); val off = sp * t; val k = amt
            PixFn { c, _, _ ->
                val idx = floor(lum(c) * lv).coerceIn(0f, lv - 1f)
                mixRgb(c, fromHsv(idx / lv + off, 0.8f, 0.4f + 0.6f * (idx + 0.5f) / lv, A(c)), k)
            }
        },
    )
    fx(
        ModType.FILM_STOCK_SWAP, "Film stock swap", C, "Cuts between the color biases of several imagined film stocks.",
        listOf(amount("Strength", 0.8f), speed("Cuts / loop", 1, 8, 4)),
        recolor {
            val s = step(n * 4) % 4; val k = amt
            val gains = floatArrayOf(1.08f, 1.0f, 0.88f, 0.92f, 1.05f, 1.06f, 1.1f, 0.9f, 0.9f, 1.04f, 1.08f, 0.94f)
            val sa = floatArrayOf(1.2f, 0.8f, 1.35f, 0.65f)
            val gr = gains[s * 3]; val gg = gains[s * 3 + 1]; val gb = gains[s * 3 + 2]; val sk = sa[s]
            PixFn { c, _, _ ->
                val d = sat(c, sk)
                mixRgb(c, rgb(A(c), rf(d) * gr, gf(d) * gg, bf(d) * gb), k)
            }
        },
    )
}
