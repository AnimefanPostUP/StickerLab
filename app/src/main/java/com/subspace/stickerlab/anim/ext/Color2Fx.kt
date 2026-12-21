package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ColorSpec
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Value [v] (0..1) through the gradient [cs] (opaque colors); [cyc] closes the gradient into a loop. */
private fun Gx.rampAt(cs: IntArray, v: Float, cyc: Boolean): Int {
    val k = cs.size
    if (k == 1) return cs[0]
    if (cyc) {
        val pos = fr(v) * k
        val i = min(floor(pos).toInt(), k - 1)
        return mix(cs[i], cs[(i + 1) % k], pos - i)
    }
    val pos = cl(v) * (k - 1)
    val i = min(floor(pos).toInt(), k - 2)
    return mix(cs[i], cs[i + 1], pos - i)
}

private const val RM_PLAIN = 0
private const val RM_SMOOTH = 1
private const val RM_FLICKER = 2
private const val RM_SPARKLE = 3
private const val RM_DEEP = 4
private const val RM_WAVE = 5
private const val RM_DAPPLE = 6
private const val RM_SHIMMER = 7

/** A gradient map with [stops] (dark to light) that user colors can change; [mode] adds a per-ramp behavior. */
private fun GenReg.rampFx(type: ModType, label: String, desc: String, stops: List<Pair<String, Long>>, mode: Int) {
    fx(
        type, label, ModGroup.COLOR, desc,
        listOf(amount("Strength", 1f), f("shift", "Shift", -0.5f, 0.5f, 0f, TrackHint.EXPOSURE), speed("Flow / loop", -4, 4, 0)),
        recolor {
            val cs = IntArray(stops.size) { withA(col("c$it"), 255) }
            val shift = p("shift")
            val cyc = sp != 0
            val white = 0xFFFFFFFF.toInt()
            val cell = max(2f, u * 0.08f)
            val step8 = step(8)
            PixFn { c, x, y ->
                var l = lum(c)
                when (mode) {
                    RM_SMOOTH -> l = l * l * (3f - 2f * l)
                    RM_DEEP -> l = l * l * (1.6f - 0.6f * l)
                    RM_FLICKER -> l += (loopNoise(x / cell, y / cell, 2) - 0.5f) * 0.3f * (0.3f + l)
                    RM_WAVE -> l += 0.1f * sin(TAU * (y / (0.5f * u) - 2f * t))
                    RM_DAPPLE -> l += (fbm(x / (u * 0.25f), y / (u * 0.25f)) - 0.5f) * 0.14f
                    RM_SHIMMER -> l += 0.05f * sin(TAU * (x / (0.3f * u) + t))
                }
                var v = l + shift
                if (cyc) v += sp * t
                var o = rampAt(cs, v, cyc)
                if (mode == RM_SPARKLE && l > 0.65f && hash(x / 3, y / 3, step8) > 0.985f) o = mix(o, white, 0.9f)
                mixRgb(c, o, amt)
            }
        },
        colors = stops.mapIndexed { i, s -> col("c$i", s.first, s.second) },
    )
}

internal fun GenReg.color2Fx() {
    val C = ModGroup.COLOR

    rampFx(
        ModType.HEAT_MAP, "Heat map", "Brightness becomes a thermal-camera ramp from deep blue through red to white.",
        listOf("Cold" to 0xFF0A1A7A, "Cool" to 0xFF7A1FA2, "Warm" to 0xFFE53012, "Hot" to 0xFFFFB020, "White hot" to 0xFFFFFFF0), RM_PLAIN,
    )
    rampFx(
        ModType.SUNSET_RAMP, "Sunset ramp", "Dark to light becomes purple, magenta, orange and pale yellow.",
        listOf("Dark" to 0xFF2A0F55, "Low" to 0xFFC2288F, "Mid" to 0xFFFF7A2E, "Light" to 0xFFFFF0A8), RM_PLAIN,
    )
    rampFx(
        ModType.OCEAN_RAMP, "Ocean ramp", "Dark to light becomes navy, teal, aqua and foam white; light ripples slowly across it.",
        listOf("Deep" to 0xFF04193F, "Teal" to 0xFF0E7490, "Aqua" to 0xFF36D6D0, "Foam" to 0xFFF2FFFC), RM_SHIMMER,
    )
    rampFx(
        ModType.FOREST_RAMP, "Forest ramp", "Dark to light becomes deep green, moss, lime and cream with a dappled leaf-shade texture.",
        listOf("Deep" to 0xFF05220F, "Moss" to 0xFF3E6B22, "Lime" to 0xFF9BD13A, "Cream" to 0xFFFFF6D0), RM_DAPPLE,
    )
    rampFx(
        ModType.CANDY_RAMP, "Candy ramp", "A soft pink, cyan and yellow ramp with silky transitions.",
        listOf("Shadow" to 0xFFFF5FA8, "Mid" to 0xFF54E0F0, "Light" to 0xFFFFF27A), RM_SMOOTH,
    )
    rampFx(
        ModType.EMBER_RAMP, "Ember ramp", "Black, dull red, orange and yellow-white, flickering like a glowing coal.",
        listOf("Ash" to 0xFF0A0504, "Dull red" to 0xFF7A1208, "Orange" to 0xFFFF7A14, "Hot" to 0xFFFFF0B0), RM_FLICKER,
    )
    rampFx(
        ModType.ICE_RAMP, "Ice ramp", "Navy, pale blue and white, with glints sparkling in the highlights.",
        listOf("Deep" to 0xFF0B1B52, "Pale" to 0xFF9CCBF0, "White" to 0xFFF6FBFF), RM_SPARKLE,
    )
    rampFx(
        ModType.TOXIC_RAMP, "Toxic ramp", "Black, acid green and fluorescent yellow with glowing waves running through it.",
        listOf("Black" to 0xFF020802, "Acid" to 0xFF38E01A, "Fluo" to 0xFFF4FF3A), RM_WAVE,
    )
    rampFx(
        ModType.VAMPIRE_RAMP, "Vampire ramp", "Deep blacks, blood red and bone white; high contrast.",
        listOf("Black" to 0xFF050205, "Blood" to 0xFF9A0A1A, "Bone" to 0xFFF2EBDD), RM_DEEP,
    )

    fx(
        ModType.GOLD_SILVER_RAMP, "Gold silver ramp", C, "Shadows turn silver and highlights gold; the split point sweeps back and forth.",
        listOf(amount("Strength", 1f), f("split", "Split point", 0.2f, 0.8f, 0.5f, TrackHint.EXPOSURE), speed("Sweeps / loop", 0, 6, 1)),
        recolor {
            val sd = withA(col("sd"), 255); val sl = withA(col("sl"), 255)
            val gd = withA(col("gd"), 255); val gl = withA(col("gl"), 255)
            val split = (p("split") + (if (sp == 0) 0f else 0.2f * osc(n))).coerceIn(0.08f, 0.92f)
            val sf = 0.04f
            PixFn { c, _, _ ->
                val l = lum(c)
                val silver = mix(sd, sl, cl(l / split))
                val gold = mix(gd, gl, cl((l - split) / (1f - split)))
                mixRgb(c, mix(silver, gold, sm(split - sf, split + sf, l)), amt)
            }
        },
        colors = listOf(col("sd", "Silver dark", 0xFF3A3F4A), col("sl", "Silver light", 0xFFE4E8F0), col("gd", "Gold dark", 0xFF7A5200), col("gl", "Gold light", 0xFFFFD968)),
    )

    fx(
        ModType.ROTATING_RAMP, "Rotating ramp", C, "A gradient map whose stops slide around the ramp in a loop.",
        listOf(amount("Strength", 1f), f("spread", "Spread", 0.25f, 2f, 1f, TrackHint.WIDTH), speed("Rotations / loop", -4, 4, 1)),
        recolor {
            val cs = IntArray(4) { withA(col("c$it"), 255) }
            val sd = p("spread")
            val off = sp * t
            PixFn { c, _, _ -> mixRgb(c, rampAt(cs, lum(c) * sd + off, true), amt) }
        },
        colors = listOf(col("c0", "Stop 1", 0xFF1B1464), col("c1", "Stop 2", 0xFF00B4D8), col("c2", "Stop 3", 0xFFFFD60A), col("c3", "Stop 4", 0xFFF72585)),
    )

    fx(
        ModType.RAMP_BY_POSITION, "Ramp by position", C, "Two gradient maps (warm and cool) are used depending on where the pixel is; the border between them can sweep.",
        listOf(amount("Strength", 1f), ang("angle", "Direction", 90f), f("spread", "Blend width", 0.02f, 0.8f, 0.3f, TrackHint.SOFTNESS), speed("Sweeps / loop", 0, 6, 0)),
        recolor {
            val a = Math.toRadians(p("angle").toDouble())
            val ca = kotlin.math.cos(a).toFloat(); val sa = sin(a).toFloat()
            val ext = max(1f, abs(bounds.width() * ca) + abs(bounds.height() * sa))
            val mx = bounds.centerX(); val my = bounds.centerY()
            val ra = IntArray(3) { withA(col("a$it"), 255) }
            val rb = IntArray(3) { withA(col("b$it"), 255) }
            val spread = p("spread")
            val moveQ = if (sp == 0) 0f else 0.25f * osc(n)
            PixFn { c, x, y ->
                val q = ((x - mx) * ca + (y - my) * sa) / ext + 0.5f + moveQ
                val wb = sm(0.5f - spread * 0.5f, 0.5f + spread * 0.5f, q)
                val l = lum(c)
                mixRgb(c, mix(rampAt(ra, l, false), rampAt(rb, l, false), wb), amt)
            }
        },
        colors = listOf(
            col("a0", "Warm dark", 0xFF3B0D0D), col("a1", "Warm mid", 0xFFFF8A3C), col("a2", "Warm light", 0xFFFFF2B0),
            col("b0", "Cool dark", 0xFF0A1744), col("b1", "Cool mid", 0xFF2E9CCA), col("b2", "Cool light", 0xFFE6FBFF),
        ),
    )

    fx(
        ModType.THREE_TONE_POSTER, "Three tone poster", C, "Exactly three flat colors by brightness (Shifts: the thresholds drift).",
        listOf(
            amount("Strength", 1f), f("low", "Dark / mid split", 0.05f, 0.7f, 0.33f, TrackHint.EXPOSURE),
            f("high", "Mid / light split", 0.3f, 0.95f, 0.66f, TrackHint.EXPOSURE), soft(0.1f), speed("Drifts / loop", 0, 6, 0),
        ),
        recolor {
            val c0 = withA(col("c0"), 255); val c1 = withA(col("c1"), 255); val c2 = withA(col("c2"), 255)
            val dr = if (sp == 0) 0f else 0.12f * osc(n)
            val lo = p("low") + dr; val hi = max(lo + 0.05f, p("high") + dr)
            val s = p("soft") * 0.15f + 0.003f
            PixFn { c, _, _ ->
                val l = lum(c)
                val w1 = sm(lo - s, lo + s, l); val w2 = sm(hi - s, hi + s, l)
                mixRgb(c, mix(mix(c0, c1, w1), c2, w2), amt)
            }
        },
        colors = listOf(col("c0", "Dark", 0xFF1D2B53), col("c1", "Mid", 0xFFE8505B), col("c2", "Light", 0xFFFFEFC2)),
    )

    fx(
        ModType.FIVE_TONE_POSTER, "Five tone poster", C, "Five flat brightness bands, each in a color of your palette.",
        listOf(amount("Strength", 1f), f("bias", "Brightness bias", -0.3f, 0.3f, 0f, TrackHint.EXPOSURE), soft(0.1f), speed("Cycles / loop", -4, 4, 0)),
        recolor {
            val cs = IntArray(5) { withA(col("c$it"), 255) }
            val bias = p("bias"); val sf = p("soft") * 0.4f + 0.02f
            val rot = sp // palette index steps per loop: stays seamless
            val rs = if (rot == 0) 0 else floor(fr(t) * abs(rot) * 5f).toInt() * (if (rot < 0) -1 else 1)
            PixFn { c, _, _ ->
                val pos = cl(lum(c) + bias) * 4.999f
                val i = pos.toInt().coerceIn(0, 4)
                val ff = pos - i
                val ia = ((i + rs) % 5 + 5) % 5
                val ib = (((i + 1).coerceAtMost(4) + rs) % 5 + 5) % 5
                val o = if (i < 4 && ff > 1f - sf) mix(cs[ia], cs[ib], sm(1f - sf, 1f, ff)) else cs[ia]
                mixRgb(c, o, amt)
            }
        },
        colors = listOf(
            col("c0", "Band 1", 0xFF14213D), col("c1", "Band 2", 0xFF5B3A8E), col("c2", "Band 3", 0xFFE0457B),
            col("c3", "Band 4", 0xFFFCA311), col("c4", "Band 5", 0xFFFFF3C4),
        ),
    )

    fx(
        ModType.RAMP_CYCLE_FAST, "Ramp cycle fast", C, "A bright looping gradient map scrolls fast so colors flow through the shapes like liquid.",
        listOf(amount("Strength", 1f), f("bands", "Bands", 1f, 6f, 2f, TrackHint.WIDTH), f("swirl", "Swirl", 0f, 1f, 0.3f), speed("Flow / loop", -8, 8, 3)),
        recolor {
            val cs = IntArray(5) { withA(col("c$it"), 255) }
            val bands = p("bands"); val sw = p("swirl")
            val sc = max(8f, u * 0.4f)
            PixFn { c, x, y ->
                val l = lum(c)
                val warp = sw * 0.35f * sin(TAU * (x / sc + y / (sc * 1.3f) + t))
                mixRgb(c, rampAt(cs, l * bands + warp - sp * t, true), amt)
            }
        },
        colors = listOf(col("c0", "Stop 1", 0xFF12005E), col("c1", "Stop 2", 0xFF0072FF), col("c2", "Stop 3", 0xFF00F5D4), col("c3", "Stop 4", 0xFFFEE440), col("c4", "Stop 5", 0xFFFF2E93)),
    )

    fx(
        ModType.CONTOUR_RAINBOW, "Contour rainbow", C, "Brightness bands are tinted in stacked rainbow stripes with thin contour lines.",
        listOf(amount("Strength", 0.85f), n("bands", "Bands", 3, 14, 7, TrackHint.PLAIN), f("line", "Contour lines", 0f, 1f, 0.5f), speed("Rotations / loop", -4, 4, 1)),
        recolor {
            val bands = i("bands").coerceAtLeast(2)
            val ln = p("line")
            PixFn { c, _, _ ->
                val l = lum(c)
                val pos = l * bands
                val idx = floor(pos)
                val ff = pos - idx
                val rgbc = fromHsv(idx / bands + sp * t, 0.85f, 0.4f + 0.6f * l)
                val edge = 1f - sm(0f, 0.12f, min(ff, 1f - ff)) // 1 on the band border
                mixRgb(c, mix(rgbc, 0xFF000000.toInt(), edge * ln * 0.7f), amt)
            }
        },
    )

    fx(
        ModType.SKIN_WARMTH, "Skin tone warmth", C, "Only orange-pink, skin-like hues get a warm, healthy boost (Pulses: it breathes).",
        listOf(amount("Warmth", 0.6f), f("range", "Hue range", 0.02f, 0.2f, 0.07f, TrackHint.WIDTH), speed("Pulses / loop", 0, 6, 0)),
        recolor {
            val hs = FloatArray(3)
            val rg = p("range")
            val k = amt * (if (sp == 0) 1f else 0.4f + 0.6f * pulse())
            PixFn { c, _, _ ->
                hsv(c, hs)
                val wgt = (1f - sm(rg, rg * 2f, hueDist(hs[0], 0.06f))) * sm(0.1f, 0.25f, hs[1]) * (1f - sm(0.8f, 1f, hs[1])) * sm(0.2f, 0.4f, hs[2])
                if (wgt <= 0f) c else {
                    val kk = wgt * k
                    val nh = hs[0] + (0.065f - hs[0]) * 0.5f * kk
                    val warm = fromHsv(nh, min(1f, hs[1] * (1f + 0.35f * kk)), min(1f, hs[2] * (1f + 0.08f * kk)))
                    rgb(A(c), rf(warm) + 0.04f * kk, gf(warm), bf(warm) - 0.03f * kk)
                }
            }
        },
    )

    fx(
        ModType.SKY_SWAP, "Sky swap", C, "Blue-ish regions shift to a sunset, night or custom hue (Pulses: it fades in and out).",
        listOf(
            ch("target", "Target", 0, "Sunset", "Night", "Custom"), amount("Strength", 0.9f),
            f("range", "Hue range", 0.03f, 0.25f, 0.12f, TrackHint.WIDTH), speed("Pulses / loop", 0, 6, 0),
        ),
        recolor {
            val hs = FloatArray(3)
            val tc = when (i("target")) { 1 -> 0x6A3FC8; 2 -> col("custom") and 0xFFFFFF; else -> 0xFF6A3A }
            val th = hsv(withA(tc, 255), FloatArray(3))[0]
            val rg = p("range")
            val k = amt * (if (sp == 0) 1f else pulse())
            val night = i("target") == 1
            PixFn { c, _, _ ->
                hsv(c, hs)
                val wgt = (1f - sm(rg, rg * 1.8f, hueDist(hs[0], 0.60f))) * sm(0.12f, 0.3f, hs[1]) * k
                if (wgt <= 0f) c else mixRgb(c, fromHsv(th, min(1f, hs[1] * 1.1f), hs[2] * (if (night) 0.65f else 1f)), wgt)
            }
        },
        colors = listOf(col("custom", "Custom hue", 0xFFE8408A)),
    )

    fx(
        ModType.FOLIAGE_SWAP, "Foliage swap", C, "Green regions are re-tinted to autumn orange or winter blue (Pulses: seasons change).",
        listOf(ch("season", "Season", 0, "Autumn", "Winter", "Custom"), amount("Strength", 0.9f), f("range", "Hue range", 0.04f, 0.25f, 0.13f, TrackHint.WIDTH), speed("Pulses / loop", 0, 6, 0)),
        recolor {
            val hs = FloatArray(3)
            val tc = when (i("season")) { 1 -> 0x4A90D9; 2 -> col("custom") and 0xFFFFFF; else -> 0xE0701A }
            val th = hsv(withA(tc, 255), FloatArray(3))[0]
            val rg = p("range")
            val k = amt * (if (sp == 0) 1f else pulse())
            val winter = i("season") == 1
            PixFn { c, _, _ ->
                hsv(c, hs)
                val wgt = (1f - sm(rg, rg * 1.8f, hueDist(hs[0], 0.29f))) * sm(0.12f, 0.3f, hs[1]) * k
                if (wgt <= 0f) c else {
                    val o = fromHsv(th + (hs[0] - 0.29f) * 0.5f, if (winter) hs[1] * 0.7f else min(1f, hs[1] * 1.15f), if (winter) min(1f, hs[2] * 1.1f + 0.05f) else hs[2])
                    mixRgb(c, o, wgt)
                }
            }
        },
        colors = listOf(col("custom", "Custom hue", 0xFFB5338A)),
    )

    fx(
        ModType.ISOLATE_RED, "Isolate red", C, "Everything goes gray except reds, like a classic spot-color photo (Blinks: the gray fades in and out).",
        listOf(amount("Gray", 1f, TrackHint.SATURATION), f("tolerance", "Red range", 0.01f, 0.15f, 0.05f, TrackHint.WIDTH), soft(0.3f), speed("Blinks / loop", 0, 6, 0)),
        recolor {
            val hs = FloatArray(3)
            val tol = p("tolerance"); val sf = p("soft") * 0.1f + 0.01f
            val k = amt * (if (sp == 0) 1f else pulse())
            PixFn { c, _, _ ->
                hsv(c, hs)
                val keep = (1f - sm(tol, tol + sf, hueDist(hs[0], 0f))) * sm(0.2f, 0.4f, hs[1])
                sat(c, 1f - k * (1f - keep))
            }
        },
    )
}
