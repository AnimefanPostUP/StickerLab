package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** The phase of a wave at a pixel in waves: 0 stripes along (ca, sa), 1 rings, 2 spokes around the anchor ([len] px). */
private fun Gx.wavePhase(shape: Int, x: Int, y: Int, ca: Float, sa: Float, len: Float, spokes: Int): Float = when (shape) {
    1 -> sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / len
    2 -> turnsOf(y - cy, x - cx) * spokes
    else -> (x * ca + y * sa) / len
}

/** How many spokes go around for a wave length of [length]. */
internal fun waveSpokes(length: Float) = (1f / length.coerceAtLeast(0.05f)).roundToInt().coerceIn(1, 20)

/** The distance of (dx, dy) as the Color focus shapes measure it. */
private fun focusDist(shape: Int, dx: Float, dy: Float): Float = when (shape) {
    1 -> max(abs(dx), abs(dy))
    2 -> (abs(dx) + abs(dy)) * 0.7071f
    3 -> abs(dy)
    4 -> abs(dx)
    else -> sqrt(dx * dx + dy * dy)
}

/** What a swing of the Warm / cool sweep adds to red, green and blue. */
internal val TEMP_AXES = arrayOf(floatArrayOf(1f, 0.15f, -1f), floatArrayOf(0.7f, -1f, 0.7f), floatArrayOf(0.8f, 0.45f, -0.8f))

/** The six candy hues of each set of Candy colors. */
internal val CANDY_SETS = arrayOf(
    floatArrayOf(0.95f, 0.13f, 0.42f, 0.55f, 0.77f, 0.07f),
    floatArrayOf(0.02f, 0.11f, 0.13f, 0.25f, 0.55f, 0.92f),
    floatArrayOf(0.16f, 0.25f, 0.33f, 0.5f, 0.85f, 0.11f),
    floatArrayOf(0.58f, 0.66f, 0.74f, 0.83f, 0.91f, 0.5f),
)

/** Red, green, blue factors of the black and white film tones. */
internal val BW_TONES = arrayOf(floatArrayOf(1f, 1f, 1f), floatArrayOf(1.08f, 0.94f, 0.74f), floatArrayOf(1.04f, 0.94f, 0.98f), floatArrayOf(0.86f, 0.96f, 1.12f), floatArrayOf(0.88f, 1.06f, 0.88f))

/** Light added by the Golden hour sun (r, g, b) and the color cast's factors, per "Light". */
internal val SUN_TONES = arrayOf(
    floatArrayOf(0.2f, 0.1f, 0f, 0.15f, 0.02f, -0.22f),
    floatArrayOf(0.22f, 0.05f, 0.12f, 0.1f, -0.06f, -0.04f),
    floatArrayOf(0f, 0.08f, 0.22f, -0.18f, 0f, 0.14f),
    floatArrayOf(0.24f, 0.02f, 0f, 0.18f, -0.12f, -0.26f),
)

/** The random palettes of Palette shuffle: (first hue, hue range, saturation, saturation range, lowest value). */
internal val SHUFFLE_KINDS = arrayOf(
    floatArrayOf(0f, 1f, 0.55f, 0.4f, 0.25f), floatArrayOf(-0.04f, 0.2f, 0.6f, 0.35f, 0.3f), floatArrayOf(0.45f, 0.3f, 0.5f, 0.4f, 0.25f),
    floatArrayOf(0f, 1f, 0.2f, 0.2f, 0.65f), floatArrayOf(0f, 0f, 0.45f, 0.3f, 0.15f),
)

/** The palette color [j] of [k] for draw [st] and palette kind [kind]. */
internal fun Gx.shuffleColor(kind: Int, st: Int, j: Int, k: Int): Int {
    val s = SHUFFLE_KINDS[kind.coerceIn(0, SHUFFLE_KINDS.size - 1)]
    // "one hue": the same hue for every color of a draw
    val hue = if (kind == 4) hash(st, 0, 3) else s[0] + s[1] * hash(st, j, 3)
    return fromHsv(hue, s[2] + s[3] * hash(st, j, 5), s[4] + (1f - s[4]) * j / (k - 1f))
}

/** Two-strip color: how each film reads red, green and blue off the picture (3 × 3), per "Strips". The first is written out. */
internal val STRIP_PAIRS = arrayOf(
    floatArrayOf(1.05f, 0f, 0f, 0f, 0.475f, 0.475f, 0f, 0.525f, 0.525f),
    floatArrayOf(0.75f, 0.33f, 0f, 0.36f, 0.16f, 0.48f, 0f, 0f, 1.05f),
    floatArrayOf(0.515f, 0f, 0.515f, 0f, 1f, 0f, 0.51f, 0f, 0.51f),
    floatArrayOf(0.53f, 0.53f, 0f, 0.42f, 0.42f, 0.08f, 0.12f, 0f, 0.95f),
)

/** Night city: the darkest and the lightest color (r, g, b each), per "City lights". */
internal val CITY_LIGHTS = arrayOf(
    floatArrayOf(0.05f, 0.05f, 0.25f, 1f, 0.55f, 0.9f), floatArrayOf(0.02f, 0.06f, 0.2f, 0.3f, 1f, 0.95f),
    floatArrayOf(0.07f, 0.04f, 0.18f, 1f, 0.75f, 0.3f), floatArrayOf(0.02f, 0.08f, 0.12f, 0.6f, 1f, 0.35f),
)

/** Sun bleached: light added and what is left, for red, green, blue, per "Fades to". */
internal val BLEACH_TONES = arrayOf(
    floatArrayOf(0.2f, 0.82f, 0.18f, 0.78f, 0.12f, 0.7f), floatArrayOf(0.12f, 0.72f, 0.18f, 0.78f, 0.22f, 0.78f),
    floatArrayOf(0.24f, 0.76f, 0.13f, 0.72f, 0.18f, 0.74f), floatArrayOf(0.22f, 0.78f, 0.2f, 0.78f, 0.04f, 0.6f),
)

/** Underwater: red swallowed, green kept, green swallowed, green added, blue kept, blue added, per "Water". */
internal val WATERS = arrayOf(
    floatArrayOf(0.8f, 0.95f, 0.2f, 0.05f, 0.9f, 0.15f), floatArrayOf(0.55f, 1.05f, 0.05f, 0.1f, 1f, 0.22f),
    floatArrayOf(0.95f, 0.7f, 0.45f, 0.02f, 0.85f, 0.12f), floatArrayOf(0.6f, 1f, 0.15f, 0.1f, 0.55f, 0.02f),
)

/** Moonlight: factor and light added for red, green, blue, per "Moon". */
internal val MOONS = arrayOf(
    floatArrayOf(0.55f, 0f, 0.65f, 0.03f, 0.8f, 0.1f), floatArrayOf(0.85f, 0.1f, 0.4f, 0f, 0.35f, 0f),
    floatArrayOf(0.85f, 0.06f, 0.68f, 0.03f, 0.42f, 0f), floatArrayOf(0.45f, 0f, 0.78f, 0.08f, 0.62f, 0.04f),
)

/** Lo-fi: light added and what is left, for red, green, blue, per "Cast". */
internal val LOFI_CASTS = arrayOf(
    floatArrayOf(0.12f, 0.85f, 0.08f, 0.8f, 0.1f, 0.7f), floatArrayOf(0.08f, 0.7f, 0.1f, 0.8f, 0.14f, 0.85f),
    floatArrayOf(0.08f, 0.72f, 0.14f, 0.85f, 0.08f, 0.68f), floatArrayOf(0.1f, 0.8f, 0.1f, 0.8f, 0.1f, 0.8f),
)

/** Film negative: factor and light added for red, green, blue, per "Film base". */
internal val FILM_BASES = arrayOf(
    floatArrayOf(0.95f, 0.05f, 0.7f, 0.05f, 0.5f, 0.04f), floatArrayOf(1f, 0f, 1f, 0f, 1f, 0f),
    floatArrayOf(0.55f, 0.04f, 0.75f, 0.05f, 0.95f, 0.05f), floatArrayOf(0.95f, 0.05f, 0.55f, 0.04f, 0.75f, 0.05f),
)

/** Color effects of the fourth set: per-pixel recoloring. */
fun GenReg.colorFx() {
    val C = EffectGroup.COLOR
    fx(
        EffectType.CHANNEL_SWAP, "Channel swap", C, "Swaps the red, green and blue channels (Changes: cycles through the swaps).",
        listOf(ch("order", "Swap", 0, "Red ↔ green", "Red ↔ blue", "Green ↔ blue", "Rotate (RGB → GBR)", "Rotate (RGB → BRG)"), amount(def = 1f), speed("Changes / loop", 0, 12, 0),
            b("keep", "Keep the brightness", false)) + partsInTurn(),
        recolor {
            val first = if (sp == 0) i("order") else (i("order") + step(n * 5)) % 5
            val keep = i("keep") != 0; val parts = Parts(this)
            val k = amt
            PixFn { c, x, y ->
                val ord = if (parts.split == 0) first else Math.floorMod(first + parts.at(x, y), 5)
                val r = R(c); val g = G(c); val b = B(c)
                val o = when (ord) {
                    0 -> (g shl 16) or (r shl 8) or b
                    1 -> (b shl 16) or (g shl 8) or r
                    2 -> (r shl 16) or (b shl 8) or g
                    3 -> (g shl 16) or (b shl 8) or r
                    else -> (b shl 16) or (r shl 8) or g
                }
                val f = if (keep) lum(c) / max(0.02f, lum(o)) else 1f
                mixRgb(c, if (keep) rgb(255, rf(o) * f, gf(o) * f, bf(o) * f) else o or (0xFF shl 24), k)
            }
        },
    )
    fx(
        EffectType.COLOR_POP, "Color pop", C, "Keeps one color and turns everything else gray (Turns: the kept color goes around the wheel).",
        listOf(f("tolerance", "Tolerance", 0f, 0.5f, 0.1f, TrackHint.SOFTNESS), soft(0.1f), amount("Gray", 1f, TrackHint.SATURATION), speed("Turns", -4, 4, 0), b("two", "Keep a second color", false)),
        recolor {
            val hs = FloatArray(3)
            val target = fr(hsv(col("color"), FloatArray(3))[0] + sp * t)
            val two = p("two") > 0.5f
            val target2 = fr(hsv(col("color2"), FloatArray(3))[0] + sp * t)
            val tol = p("tolerance"); val sf = p("soft") * 0.3f + 0.01f
            PixFn { c, _, _ ->
                hsv(c, hs)
                var near = 1f - sm(tol, tol + sf, hueDist(hs[0], target))
                if (two) near = max(near, 1f - sm(tol, tol + sf, hueDist(hs[0], target2)))
                val keep = near * sm(0.08f, 0.2f, hs[1])
                sat(c, 1f - amt * (1f - keep))
            }
        },
        colors = listOf(col("color", "Kept color", 0xFFE53935), col("color2", "Second color", 0xFF1E88E5)),
    )
    fx(
        EffectType.HUE_WAVE, "Hue wave", C, "Waves of hue shift rolling across the element.",
        listOf(f("amount", "Shift", 0f, 180f, 70f, TrackHint.HUE, "%.0f°"), f("length", "Wave length", 0.05f, 1f, 0.35f, TrackHint.WIDTH), ang(def = 0f).copy(visible = { it("shape").toInt() == 0 }), speed("Waves", -6, 6, 1), ch("shape", "Wave shape", 0, "Stripes", "Rings", "Spokes")),
        anchor = "Center", k = recolor {
            val a = Math.toRadians(p("angle").toDouble())
            val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val len = p("length") * u
            val shape = i("shape"); val spokes = waveSpokes(p("length"))
            PixFn { c, x, y -> hueRot(c, amt * sin(TAU * (wavePhase(shape, x, y, ca, sa, len, spokes) - sp * t))) }
        },
    )
    fx(
        EffectType.SAT_PULSE, "Saturation pulse", C, "Saturation breathes between two levels.",
        listOf(f("from", "From", 0f, 2f, 0f, TrackHint.SATURATION), f("to", "To", 0f, 2.5f, 1.8f, TrackHint.SATURATION), speed("Pulses", 1, 8, 2), f("spread", "Runs across as a wave", 0f, 1f, 0f, TrackHint.WIDTH), ang(def = 0f).copy(visible = { it("spread") > 0f })),
        recolor {
            val from = p("from"); val to = p("to"); val spread = p("spread")
            val k = lerp(from, to, pulse())
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            // waves per pixel: up to four of them over the frame
            val per = spread * 4f / u
            PixFn { c, x, y -> sat(c, if (spread <= 0f) k else lerp(from, to, 0.5f - 0.5f * cos(TAU * (sp * t - (x * ca + y * sa) * per)))) }
        },
    )
    fx(
        EffectType.SOLARIZE, "Solarize", C, "The darkroom effect: tones above a threshold turn negative (Sweeps: the threshold moves).",
        listOf(f("threshold", "Threshold", 0f, 1f, 0.5f, TrackHint.EXPOSURE), amount(def = 1f), speed("Sweeps", 0, 8, 0),
            b("flip", "Turn the dark tones instead", false), ch("by", "Works on", 0, "Each channel", "Brightness")),
        recolor {
            val th = if (sp == 0) p("threshold") else (p("threshold") + 0.35f * sin(TAU * sp * t)).coerceIn(0.02f, 0.98f)
            val flip = i("flip") != 0; val light = i("by") == 1
            fun s(v: Float) = if (flip) (if (v < th) 1f - v * (1f - th) / th.coerceAtLeast(0.02f) else v)
                else if (v > th) (1f - v) * th / (1f - th).coerceAtLeast(0.02f) else v
            PixFn { c, _, _ ->
                if (light) { val l = lum(c); val d = s(l) - l; mixRgb(c, rgb(255, rf(c) + d, gf(c) + d, bf(c) + d), amt) }
                else mixRgb(c, rgb(255, s(rf(c)), s(gf(c)), s(bf(c))), amt)
            }
        },
    )
    fx(
        EffectType.SPLIT_TONE, "Split toning", C, "One color in the shadows, another in the highlights.",
        listOf(amount(def = 0.6f), f("balance", "Balance", -1f, 1f, 0f), speed("Swaps", 0, 4, 0),
            f("mids", "Midtone color", 0f, 1f, 0f, TrackHint.EXPOSURE), f("sat", "Saturation", 0f, 2f, 1f, TrackHint.SATURATION)),
        recolor {
            val swap = sp != 0 && step(n * 2) % 2 == 1
            val sc = if (swap) col("high") else col("shadow"); val hc = if (swap) col("shadow") else col("high")
            val bal = p("balance") * 0.5f
            val mids = p("mids"); val mc = col("mid"); val sk = p("sat")
            PixFn { c0, _, _ ->
                val c = if (sk != 1f) sat(c0, sk) else c0
                val l = lum(c)
                val ws = cl(1f - l * 2f + bal) * amt; val wh = cl(l * 2f - 1f + bal) * amt
                val wm = if (mids > 0f) cl(1.2f - abs(l * 2f - 1f)) * mids else 0f
                rgb(A(c), rf(c) + (rf(sc) - 0.5f) * ws + (rf(hc) - 0.5f) * wh + (rf(mc) - 0.5f) * wm, gf(c) + (gf(sc) - 0.5f) * ws + (gf(hc) - 0.5f) * wh + (gf(mc) - 0.5f) * wm, bf(c) + (bf(sc) - 0.5f) * ws + (bf(hc) - 0.5f) * wh + (bf(mc) - 0.5f) * wm)
            }
        },
        colors = listOf(col("shadow", "Shadows", 0xFF1E6091), col("high", "Highlights", 0xFFFFB347), col("mid", "Midtones", 0xFFC2437A)),
    )
    fx(
        EffectType.TEMP_SWEEP, "Warm / cool sweep", C, "The color temperature swings between warm and cool (0 = stays warm).",
        listOf(amount(def = 0.6f), speed("Swings", 0, 8, 1), ch("axis", "Swings between", 0, "Warm and cool", "Magenta and green", "Gold and violet")),
        recolor {
            val k = amt * (if (sp == 0) 1f else sin(TAU * sp * t)) * 0.22f
            val f = TEMP_AXES[i("axis").coerceIn(0, TEMP_AXES.size - 1)]
            PixFn { c, _, _ -> rgb(A(c), rf(c) + k * f[0], gf(c) + k * f[1], bf(c) + k * f[2]) }
        },
    )
    fx(
        EffectType.NEONIZE, "Neon colors", C, "Pushes every color to full, glowing saturation (Turns: the hues go around).",
        listOf(amount(def = 0.8f), speed("Turns", -4, 4, 0),
            n("hues", "Neon tubes (1 = every hue)", 1, 12, 1, TrackHint.PLAIN)) + slope("Hues change along it"),
        recolor {
            val hs = FloatArray(3); val hues = i("hues"); val slope = Slope(this)
            PixFn { c, x, y ->
                hsv(c, hs)
                if (hs[1] < 0.06f) c else {
                    val hh = if (hues > 1) floor(hs[0] * hues + 0.5f) / hues else hs[0]
                    mixRgb(c, fromHsv(hh + sp * t + slope.at(x, y), 1f, max(hs[2], 0.9f)), amt)
                }
            }
        },
    )
    fx(
        EffectType.PASTELIZE, "Pastel", C, "Soft, light, milky colors.",
        listOf(amount(def = 0.7f), f("light", "Lightness", 0f, 1f, 0.6f, TrackHint.EXPOSURE),
            f("sat", "Color left", 0f, 1f, 0.45f, TrackHint.SATURATION), f("wash", "Tint", 0f, 1f, 0f)),
        recolor {
            val hs = FloatArray(3); val lt = p("light"); val sk = p("sat"); val wash = p("wash") * 0.8f; val tint = col("tint")
            PixFn { c, _, _ ->
                hsv(c, hs)
                val o = fromHsv(hs[0], hs[1] * sk, lerp(hs[2], 0.75f + 0.25f * hs[2], lt))
                mixRgb(c, if (wash > 0f) mixRgb(o, tint, wash) else o, amt)
            }
        },
        colors = listOf(col("tint", "Tint", 0xFFFFD1E3)),
    )
    fx(
        EffectType.HUE_STEPS, "Hue posterize", C, "Snaps every hue to a few steps around the wheel (Turns: the steps go around).",
        listOf(n("steps", "Steps", 2, 12, 6, TrackHint.PLAIN), amount(def = 1f), speed("Turns", -4, 4, 0),
            f("start", "First hue", 0f, 360f, 0f, TrackHint.HUE, "%.0f°"), n("sats", "Saturation steps (1 = as it is)", 1, 8, 1, TrackHint.PLAIN)),
        recolor {
            val hs = FloatArray(3); val st = i("steps").coerceAtLeast(2); val from = p("start") / 360f; val sats = i("sats") - 1
            PixFn { c, _, _ ->
                hsv(c, hs)
                if (hs[1] < 0.05f) c else mixRgb(c, fromHsv(floor((hs[0] - from) * st + 0.5f) / st + sp * t + from, if (sats > 0) floor(hs[1] * sats + 0.5f) / sats else hs[1], hs[2]), amt)
            }
        },
    )
    fx(
        EffectType.LUMA_RAINBOW, "Brightness rainbow", C, "Recolors by brightness into rainbow bands that flow.",
        listOf(amount(def = 0.8f), n("bands", "Bands", 1, 6, 1, TrackHint.PLAIN), speed("Flows", -4, 4, 1),
            f("start", "First hue", 0f, 360f, 0f, TrackHint.HUE, "%.0f°"), f("spread", "Hue range", 0.05f, 1f, 1f, TrackHint.RAINBOW)),
        recolor {
            val bands = i("bands").coerceAtLeast(1)
            val from = p("start") / 360f; val spread = p("spread")
            // a narrowed range goes there and back, so that the flow stays seamless
            val narrow = spread < 0.999f
            PixFn { c, _, _ ->
                val l = lum(c)
                val q = l * bands - sp * t
                val hue = if (narrow) from + spread * (1f - abs(fr(q) * 2f - 1f)) else from + q
                mixRgb(c, fromHsv(hue, 0.85f, 0.35f + 0.65f * l), amt)
            }
        },
    )
    fx(
        EffectType.LIGHT_INVERT, "Lightness invert", C, "Dark turns light and light turns dark, the colors stay (Flips: on and off).",
        listOf(amount(def = 1f), speed("Flips", 0, 8, 0),
            ch("where", "Turns", 0, "Everything", "Only the dark", "Only the light"), f("soft", "Soft flips", 0f, 1f, 0f, TrackHint.SOFTNESS).copy(visible = { it("speed") > 0f || it("spread") > 0f })) + across(),
        recolor {
            val where = i("where"); val soft = p("soft") * 0.5f; val ac = Across(this); val a = amt
            fun on(q: Float) = if (soft > 0f) sm(0.5f - soft, 0.5f + soft, q) else if (q > 0.5f) 1f else 0f
            val on0 = if (sp == 0) 1f else on(0.5f - 0.5f * cos(TAU * sp * t))
            if (!ac.on && a * on0 <= 0f) null else PixFn { c, x, y ->
                val l = lum(c)
                val k = if (where == 1 && l > 0.5f || where == 2 && l < 0.5f) 0f else a * (if (ac.on) on(ac.pulse(x, y)) else on0)
                val d = (1f - 2f * l) * k; rgb(A(c), rf(c) + d, gf(c) + d, bf(c) + d)
            }
        },
    )
    fx(
        EffectType.PALETTE_SHUFFLE, "Palette shuffle", C, "Repaints the element with a few random colors, a new palette each time.",
        listOf(n("colors", "Colors", 2, 8, 4, TrackHint.PLAIN), amount(def = 1f), speed("Palettes / loop", 1, 12, 4), seed(), ch("set", "Colors from", 0, "Any hue", "Warm", "Cool", "Pastel", "One hue")),
        recolor {
            val k = i("colors").coerceAtLeast(2); val st = step(n)
            val kind = i("set")
            val pal = IntArray(k) { j -> shuffleColor(kind, st, j, k) }
            PixFn { c, _, _ -> mixRgb(c, pal[(lum(c) * k).toInt().coerceIn(0, k - 1)], amt) }
        },
    )
    fx(
        EffectType.DAY_NIGHT, "Day–night cycle", C, "Grades the colors through day, dusk, night and dawn.",
        listOf(amount(def = 0.8f), speed("Days / loop", 1, 4, 1), f("start", "Time of day at the start", 0f, 1f, 0f)),
        recolor {
            // keyframes: day, dusk, night, dawn (channel factors)
            val keys = arrayOf(floatArrayOf(1f, 1f, 1f), floatArrayOf(1.12f, 0.8f, 0.6f), floatArrayOf(0.35f, 0.45f, 0.78f), floatArrayOf(1.02f, 0.82f, 0.88f))
            val q = fr(sp * t + p("start")) * 4f; val a = floor(q).toInt() % 4; val f0 = sm(0f, 1f, q - floor(q))
            val kr = lerp(keys[a][0], keys[(a + 1) % 4][0], f0); val kg = lerp(keys[a][1], keys[(a + 1) % 4][1], f0); val kb = lerp(keys[a][2], keys[(a + 1) % 4][2], f0)
            PixFn { c, _, _ -> mixRgb(c, rgb(255, rf(c) * kr, gf(c) * kg, bf(c) * kb), amt) }
        },
    )
    fx(
        EffectType.CANDY_COLORS, "Candy colors", C, "Snaps colors to a sweet candy palette (Shifts: the candy colors trade places).",
        listOf(amount(def = 0.8f), speed("Shifts / loop", 0, 4, 0), ch("set", "Sweets", 0, "Candy", "Ice cream", "Sour", "Berries")),
        recolor {
            val pal = CANDY_SETS[i("set").coerceIn(0, CANDY_SETS.size - 1)]
            val shift = if (sp == 0) 0 else step(n * 6)
            val hs = FloatArray(3)
            PixFn { c, _, _ ->
                hsv(c, hs)
                val idx = ((hs[0] * 6f + 0.5f).toInt() + shift) % 6
                mixRgb(c, fromHsv(pal[idx], if (hs[1] < 0.1f) 0.15f else 0.6f, 0.55f + 0.45f * hs[2]), amt)
            }
        },
    )
    fx(
        EffectType.HUE_AROUND, "Hue around center", C, "A color wheel around the anchor: the hue turns with the angle.",
        listOf(amount(def = 0.6f), speed("Turns", -4, 4, 1), n("arms", "Wheels around", 1, 8, 1, TrackHint.PLAIN)),
        anchor = "Center", k = recolor { val arms = i("arms").coerceAtLeast(1).toFloat(); PixFn { c, x, y -> hueRot(c, amt * 360f * turnsOf(y - cy, x - cx) * arms + 360f * sp * t) } },
    )
    fx(
        EffectType.HUE_CHECKER, "Hue checker", C, "Every other square has its hue turned (Swaps: they trade).",
        listOf(size("Squares", 0.3f), f("amount", "Shift", 0f, 180f, 120f, TrackHint.HUE, "%.0f°"), speed("Swaps", 0, 8, 2),
            ch("shape", "Pattern", 0, "Squares", "Stripes", "Diamonds", "Rings"), ang(def = 0f).copy(visible = { it("shape").toInt() == 1 })),
        anchor = "Center", k = recolor {
            val s = (0.03f + p("size") * 0.3f) * u
            val flip = step(n * 2) % 2 * (if (sp == 0) 0 else 1)
            val shape = i("shape")
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            PixFn { c, x, y ->
                val cell = when (shape) {
                    1 -> floor((x * ca + y * sa) / s).toInt()
                    2 -> floor((x + y) * 0.7071f / s).toInt() + floor((x - y) * 0.7071f / s).toInt()
                    3 -> floor(sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / s).toInt()
                    else -> floor(x / s).toInt() + floor(y / s).toInt()
                }
                if (((cell + flip) and 1) == 0) c else hueRot(c, amt)
            }
        },
    )
    fx(
        EffectType.COLOR_FOCUS, "Color focus", C, "Full color around the anchor, gray farther away (Breaths: the circle grows and shrinks).",
        listOf(f("radius", "Radius", 0f, 1f, 0.35f, TrackHint.WIDTH), soft(0.4f), amount("Gray", 1f, TrackHint.SATURATION), speed("Breaths", 0, 8, 0),
            ch("shape", "Shape", 0, "Circle", "Square", "Diamond", "Horizontal band", "Vertical band"), b("invert", "Gray inside", false)),
        anchor = "Center", k = recolor {
            val r0 = (0.05f + p("radius")) * rad * (if (sp == 0) 1f else 0.75f + 0.25f * cos(TAU * sp * t))
            val sf = r0 * (0.05f + p("soft") * 1.5f)
            val shape = i("shape"); val inv = p("invert") > 0.5f
            PixFn { c, x, y ->
                val k = sm(r0, r0 + sf, focusDist(shape, x - cx, y - cy))
                sat(c, 1f - amt * (if (inv) 1f - k else k))
            }
        },
    )
    fx(
        EffectType.HUE_CELLS, "Hue cells", C, "Patches whose hues drift apart and back.",
        listOf(size("Patch size", 0.4f), f("amount", "Shift", 0f, 180f, 60f, TrackHint.HUE, "%.0f°"), speed("Drifts", 1, 8, 1), seed(), f("border", "Patch borders", 0f, 1f, 0f, TrackHint.WIDTH)),
        recolor {
            val s = (0.04f + p("size") * 0.4f) * u
            val border = p("border") * 0.15f
            PixFn { c, x, y ->
                val o = vor(x.toFloat(), y.toFloat(), s)
                val v = hueRot(c, amt * sin(TAU * (o[2] + sp * t)))
                if (border > 0f && o[1] < border) rgb(A(v), rf(v) * 0.35f, gf(v) * 0.35f, bf(v) * 0.35f) else v
            }
        },
    )
    fx(
        EffectType.BRIGHT_WAVE, "Brightness wave", C, "Bands of light rolling across the element.",
        listOf(amount(def = 0.4f), f("length", "Wave length", 0.05f, 1f, 0.4f, TrackHint.WIDTH), ang(def = 90f).copy(visible = { it("shape").toInt() == 0 }), speed("Waves", -6, 6, 1), ch("shape", "Wave shape", 0, "Stripes", "Rings", "Spokes")),
        anchor = "Center", k = recolor {
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val len = p("length") * u
            val shape = i("shape"); val spokes = waveSpokes(p("length"))
            val tint = col("tint"); val tr = rf(tint); val tg = gf(tint); val tb = bf(tint)
            PixFn { c, x, y -> val d = amt * 0.45f * sin(TAU * (wavePhase(shape, x, y, ca, sa, len, spokes) - sp * t)); rgb(A(c), rf(c) + d * tr, gf(c) + d * tg, bf(c) + d * tb) }
        },
        colors = listOf(col("tint", "Light color", 0xFFFFFFFF)),
    )
}

/** Filter looks of the fourth set. */
fun GenReg.filterFx() {
    val F = EffectGroup.FILTER
    fx(
        EffectType.DUOTONE, "Duotone", F, "Two colors only: dark tones to one, light tones to the other.",
        listOf(f("contrast", "Contrast", -1f, 1f, 0.2f, TrackHint.CONTRAST), amount(def = 1f), speed("Swaps", 0, 4, 0), f("balance", "Balance", -0.5f, 0.5f, 0f, TrackHint.EXPOSURE)),
        recolor {
            val bal = p("balance")
            val swap = sp != 0 && step(n * 2) % 2 == 1
            val d = if (swap) col("light") else col("dark"); val l0 = if (swap) col("dark") else col("light")
            val k = 1f + p("contrast")
            PixFn { c, _, _ -> mixRgb(c, mix(d, l0, cl((lum(c) - 0.5f) * k + 0.5f + bal)), amt) }
        },
        colors = listOf(col("dark", "Dark", 0xFF1A1A6E), col("light", "Light", 0xFFFF6F91)),
    )
    fx(
        EffectType.CYANOTYPE, "Cyanotype", F, "The blue of an old sun print, with a little paper grain.",
        listOf(amount(def = 1f), f("grain", "Grain", 0f, 1f, 0.3f, TrackHint.NOISE)),
        recolor {
            val gr = p("grain") * 0.12f
            val dk = col("dark"); val lt = col("light")
            PixFn { c, x, y -> mixRgb(c, mix(dk, lt, cl(lum(c).pow(0.9f) + (hash(x / 2, y / 2) - 0.5f) * gr)), amt) }
        },
        colors = listOf(col("dark", "Print color", 0xFF0B2A5B), col("light", "Paper", 0xFFE8F1F8)),
    )
    fx(
        EffectType.TWO_STRIP, "Two-strip color", F, "The look of the earliest color film: only two colors, red and cyan.",
        listOf(amount(def = 1f), ch("pair", "Strips", 0, "Red and cyan", "Orange and blue", "Green and magenta", "Gold and violet"), f("sat", "Strength of the colors", 0f, 2f, 1f, TrackHint.SATURATION)),
        recolor {
            val pair = i("pair").coerceIn(0, STRIP_PAIRS.size - 1); val m = STRIP_PAIRS[pair]; val sk = p("sat")
            PixFn { c, _, _ ->
                val r = rf(c); val g = gf(c); val b = bf(c); val gb = (g + b) * 0.5f
                val o = if (pair == 0) rgb(255, r * 1.05f, gb * 0.95f, gb * 1.05f)
                    else rgb(255, r * m[0] + g * m[1] + b * m[2], r * m[3] + g * m[4] + b * m[5], r * m[6] + g * m[7] + b * m[8])
                mixRgb(c, if (sk != 1f) sat(o, sk) else o, amt)
            }
        },
    )
    fx(
        EffectType.EXPIRED_FILM, "Expired film", F, "Faded, drifting color casts and grain of old film stock.",
        listOf(amount(def = 0.8f), speed("Drifts", 0, 8, 1), seed(), f("cast", "Cast hue", 0f, 360f, 0f, TrackHint.HUE, "%.0f°")),
        recolor {
            val cast = fromHsv(hash(1, 2) + 0.08f * sin(TAU * sp * t) + p("cast") / 360f, 0.5f, 1f)
            val fr0 = step(12)
            PixFn { c, x, y ->
                val g0 = (hash(x / 2, y / 2, fr0) - 0.5f) * 0.12f
                val l = lum(c)
                val base = rgb(255, 0.1f + 0.75f * lerp(l, rf(c), 0.7f) + g0, 0.1f + 0.75f * lerp(l, gf(c), 0.7f) + g0, 0.12f + 0.7f * lerp(l, bf(c), 0.7f) + g0)
                mixRgb(c, mixRgb(base, cast, 0.18f), amt)
            }
        },
    )
    fx(
        EffectType.NIGHT_CITY, "Night city", F, "Deep blue shadows and highlights in the color of the city lights.",
        listOf(amount(def = 0.9f), ch("city", "City lights", 0, "Magenta", "Cyan", "Amber", "Acid green"), f("contrast", "Contrast", 0.3f, 3f, 1.3f, TrackHint.CONTRAST, "×%.1f")),
        recolor {
            val q = CITY_LIGHTS[i("city").coerceIn(0, CITY_LIGHTS.size - 1)]; val con = p("contrast")
            val r0 = q[0]; val g0 = q[1]; val b0 = q[2]; val r1 = q[3]; val g1 = q[4]; val b1 = q[5]
            PixFn { c, _, _ ->
                val l = cl((lum(c) - 0.5f) * con + 0.5f)
                mixRgb(c, rgb(255, lerp(r0, r1, l * l) + rf(c) * 0.2f, lerp(g0, g1, l) + gf(c) * 0.15f, lerp(b0, b1, l) + bf(c) * 0.1f), amt)
            }
        },
    )
    fx(
        EffectType.BW_FILM, "Grainy black & white", F, "Black and white film with contrast and moving grain.",
        listOf(f("contrast", "Contrast", 0f, 1f, 0.5f, TrackHint.CONTRAST), f("grain", "Grain", 0f, 1f, 0.4f, TrackHint.NOISE), speed("Grain changes / loop", 0, 24, 12), ch("tone", "Tone", 0, "Neutral", "Sepia", "Selenium", "Cold blue", "Green")),
        recolor {
            val k = 1f + p("contrast") * 1.5f; val gr = p("grain") * 0.3f; val fr0 = if (sp == 0) 0 else step(n)
            val gs = (u / 300f).coerceAtLeast(1f)
            val tn = BW_TONES[i("tone").coerceIn(0, BW_TONES.size - 1)]
            PixFn { c, x, y -> val v = cl((lum(c) - 0.5f) * k + 0.5f + (hash((x / gs).toInt(), (y / gs).toInt(), fr0) - 0.5f) * gr); rgb(A(c), v * tn[0], v * tn[1], v * tn[2]) }
        },
    )
    fx(
        EffectType.MATTE_FADE, "Matte fade", F, "Lifted blacks and softened whites for a flat, filmic look.",
        listOf(f("lift", "Lift blacks", 0f, 1f, 0.5f, TrackHint.EXPOSURE), amount(def = 1f),
            f("white", "Whites", 0.5f, 1f, 0.94f, TrackHint.EXPOSURE), f("sat", "Color left", 0f, 1.5f, 0.85f, TrackHint.SATURATION)),
        recolor {
            val lo = p("lift") * 0.25f; val sc = p("white") - lo; val sk = p("sat")
            val tint = col("tint"); val lr = lo * rf(tint); val lg = lo * gf(tint); val lb = lo * bf(tint)
            PixFn { c, _, _ -> mixRgb(c, sat(rgb(255, lr + rf(c) * sc, lg + gf(c) * sc, lb + bf(c) * sc), sk), amt) }
        },
        colors = listOf(col("tint", "Color of the blacks", 0xFFFFFFFF)),
    )
    fx(
        EffectType.SUN_BLEACHED, "Sun bleached", F, "Washed out by the sun: pale, warm and soft.",
        listOf(amount(def = 0.8f), ch("tone", "Fades to", 0, "Warm", "Cool", "Pink", "Yellow"),
            f("sat", "Color left", 0f, 1f, 0.55f, TrackHint.SATURATION)) + slope("Bleached from one side"),
        recolor {
            val q = BLEACH_TONES[i("tone").coerceIn(0, BLEACH_TONES.size - 1)]; val sk = p("sat"); val slope = Slope(this)
            val ar = q[0]; val kr = q[1]; val ag = q[2]; val kg = q[3]; val ab = q[4]; val kb = q[5]
            PixFn { c, x, y ->
                val s = sat(c, sk)
                val k = if (slope.k > 0f) amt * cl(1f - 0.5f * slope.k - slope.at(x, y)) else amt
                mixRgb(c, rgb(255, ar + rf(s) * kr, ag + gf(s) * kg, ab + bf(s) * kb), k)
            }
        },
    )
    fx(
        EffectType.UNDERWATER_TINT, "Underwater", F, "Blue-green water that swallows the reds deeper down, with flickering light.",
        listOf(f("depth", "Depth", 0f, 1f, 0.5f), speed("Ripples", 0, 4, 1),
            ch("water", "Water", 0, "Sea", "Lagoon", "Deep sea", "Pond"), f("light", "Light ripples", 0f, 4f, 1f, TrackHint.EXPOSURE, "×%.1f").copy(visible = { it("speed") > 0f }),
            f("scale", "Ripple size", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.1f").copy(visible = { it("speed") > 0f })),
        recolor {
            val top = bounds.top; val bh = bounds.height().coerceAtLeast(1f); val dp = p("depth")
            val q = WATERS[i("water").coerceIn(0, WATERS.size - 1)]; val lt = p("light"); val sc = p("scale")
            val rs = q[0]; val gk = q[1]; val gs = q[2]; val ga = q[3]; val bk = q[4]; val ba = q[5]
            PixFn { c, x, y ->
                val dd = cl((y - top) / bh) * dp
                val caus = if (sp == 0) 0f else 0.08f * dp * sin(TAU * (x / u * 6f / sc + sp * t)) * sin(TAU * (y / u * 5f / sc - sp * t)) * lt
                rgb(A(c), rf(c) * (1f - rs * (0.3f + dd)) + caus, gf(c) * (gk - gs * dd) + ga + caus, bf(c) * bk + ba * (0.5f + dd) + caus)
            }
        },
    )
    fx(
        EffectType.GOLDEN_HOUR, "Golden hour", F, "Warm, low sunlight from one side.",
        listOf(amount(def = 0.8f), ang("angle", "Sun from", -150f), ch("tone", "Light", 0, "Golden", "Rosy dawn", "Blue hour", "Red sunset"), speed("Orbits", -4, 4, 0)),
        recolor {
            val a = Math.toRadians((p("angle") + 360f * sp * t).toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val tn = SUN_TONES[i("tone").coerceIn(0, SUN_TONES.size - 1)]
            PixFn { c, x, y ->
                val k = cl(0.5f + ((x - cx) * ca + (y - cy) * sa) / (rad * 2.5f)) * amt
                rgb(A(c), rf(c) * (1f + tn[3] * amt) + tn[0] * k, gf(c) * (1f + tn[4] * amt) + tn[1] * k, bf(c) * (1f + tn[5] * amt) + tn[2] * k)
            }
        },
    )
    fx(
        EffectType.MOONLIGHT, "Moonlight", F, "Cool, dim, silvery night light.",
        listOf(amount(def = 0.9f), ch("moon", "Moon", 0, "Silver", "Blood moon", "Harvest moon", "Green"),
            f("sat", "Color left", 0f, 1f, 0.3f, TrackHint.SATURATION)) + slope("Shines from one side"),
        recolor {
            val q = MOONS[i("moon").coerceIn(0, MOONS.size - 1)]; val sk = p("sat"); val slope = Slope(this)
            val kr = q[0]; val ar = q[1]; val kg = q[2]; val ag = q[3]; val kb = q[4]; val ab = q[5]
            PixFn { c, x, y ->
                val s = sat(c, sk)
                val f = if (slope.k > 0f) 1f - 1.4f * slope.at(x, y) else 1f
                mixRgb(c, rgb(255, (rf(s) * kr + ar) * f, (gf(s) * kg + ag) * f, (bf(s) * kb + ab) * f), amt)
            }
        },
    )
    fx(
        EffectType.TERMINAL_GREEN, "Terminal green", F, "Green monochrome of an old monitor, with scanlines.",
        listOf(amount(def = 1f), f("lines", "Scanlines", 0f, 1f, 0.5f, TrackHint.OPACITY), ch("dir", "Lines run", 0, "Across", "Down", "Diagonal"),
            f("gap", "Line spacing", 0.5f, 4f, 1f, TrackHint.WIDTH, "×%.1f"), speed("Line rolls", -8, 8, 0)),
        recolor {
            val sl = p("lines") * 0.5f; val per = (u / 160f).coerceAtLeast(2f) * p("gap")
            val dir = i("dir"); val roll = 2f * sp * t
            PixFn { c, x, y ->
                val along = when (dir) { 1 -> x; 2 -> x + y; else -> y }
                val l = lum(c) * (1f - sl * (if ((floor(along / per - roll).toInt() and 1) == 0) 1f else 0f))
                mixRgb(c, rgb(255, l * 0.2f, 0.1f + l, l * 0.35f), amt)
            }
        },
    )
    fx(
        EffectType.ANAGLYPH, "Anaglyph 3D", F, "Red / cyan 3D glasses look (Wobbles: the depth breathes).",
        listOf(f("amount", "Depth", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Wobbles", 0, 8, 0), ang(def = 0f), ch("glasses", "Glasses", 0, "Red / cyan", "Green / magenta", "Amber / blue")),
        pass {
            val d = amt * 0.02f * u * (if (sp == 0) 1f else 0.6f + 0.4f * sin(TAU * sp * t))
            val a0 = Math.toRadians(p("angle").toDouble())
            val dx = d * cos(a0).toFloat(); val dy = d * sin(a0).toFloat()
            val glasses = i("glasses")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val a = sample(src, x + 0.5f + dx, y + 0.5f + dy); val b = sample(src, x + 0.5f - dx, y + 0.5f - dy)
                    val al = max(A(a), A(b)); if (al == 0) continue
                    val la = if (A(a) > 0) lum(a) else 1f; val lb = if (A(b) > 0) lum(b) else 1f
                    dst[y * w + x] = when (glasses) { 1 -> rgb(al, lb, la, lb); 2 -> rgb(al, la, la, lb); else -> rgb(al, la, lb, lb) }
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.SOFT_FOCUS, "Soft focus", F, "A dreamy glow: a blurred copy laid over in screen mode.",
        listOf(amount(def = 0.6f), f("radius", "Blur", 0f, 1f, 0.4f, TrackHint.SOFTNESS), speed("Breaths", 0, 8, 0),
            ch("glow", "Glow", 0, "Screen", "Lighten", "Overlay", "Soft light")),
        draw { c, p ->
            val r = (1f + p("radius") * 0.04f * u)
            ctx.layer.draw(c, 0f, 0f, null)
            val bl = fx.blurred(ctx.layer, r, true, true)
            p.reset(); p.isFilterBitmap = true; p.blendMode = when (i("glow")) { 1 -> BlendMode.LIGHTEN; 2 -> BlendMode.OVERLAY; 3 -> BlendMode.SOFT_LIGHT; else -> BlendMode.SCREEN }
            val tint = col("tint") or (0xFF shl 24)
            if (tint != -1) p.colorFilter = android.graphics.PorterDuffColorFilter(tint, android.graphics.PorterDuff.Mode.MULTIPLY)
            p.alpha = (255 * amt * pulse().let { if (sp == 0) 1f else 0.5f + 0.5f * it }).toInt().coerceIn(0, 255)
            bl.draw(c, 0f, 0f, p)
            true
        },
        colors = listOf(col("tint", "Glow color", 0xFFFFFFFF)),
    )
    fx(
        EffectType.LOFI, "Lo-fi", F, "Flat contrast, warm cast, fewer color steps and color noise.",
        listOf(amount(def = 0.8f), speed("Noise changes / loop", 0, 24, 8),
            n("steps", "Color steps", 2, 24, 12, TrackHint.PLAIN), f("grain", "Color noise", 0f, 4f, 1f, TrackHint.NOISE, "×%.1f"), ch("cast", "Cast", 0, "Warm", "Cool", "Green", "None")),
        recolor {
            val fr0 = if (sp == 0) 0 else step(n)
            val steps = i("steps").coerceAtLeast(2).toFloat(); val grain = p("grain"); val cast = i("cast").coerceIn(0, LOFI_CASTS.size - 1)
            val m = LOFI_CASTS[cast]; val ar = m[0]; val kr = m[1]; val ag = m[2]; val kg = m[3]; val ab = m[4]; val kb = m[5]
            PixFn { c, x, y ->
                fun q(v: Float) = floor(v * steps) / steps
                val nz = (hash(x / 2, y / 2, fr0) - 0.5f) * 0.1f * grain
                mixRgb(c, rgb(255, q(if (cast == 0) 0.08f + rf(c) * 0.85f + 0.04f else ar + rf(c) * kr) + nz, q(ag + gf(c) * kg) + nz, q(ab + bf(c) * kb) - nz), amt)
            }
        },
    )
    fx(
        EffectType.LOW_KEY, "Low key", F, "Dark and dramatic: deep shadows, bright highlights only near the light.",
        listOf(amount(def = 0.8f), f("size", "Light size", 0.2f, 3f, 1f, TrackHint.WIDTH, "×%.1f"), f("floor", "Light outside", 0f, 1f, 0.3f, TrackHint.EXPOSURE)),
        anchor = "Light", k = recolor {
            val sz = p("size"); val drop = 1f - p("floor")
            PixFn { c, x, y ->
                val l = lum(c); val k = cl((l - 0.5f) * 1.8f + 0.35f)
                val fall = 1f - drop * sm(0.2f * rad * sz, 1.4f * rad * sz, sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)))
                val f = k * fall / (l + 0.02f)
                mixRgb(c, rgb(255, rf(c) * f, gf(c) * f, bf(c) * f), amt)
            }
        },
    )
    fx(
        EffectType.NEGATIVE_FILM, "Film negative", F, "The orange-cast negative of color film (Flips: negative and back).",
        listOf(amount(def = 1f), speed("Flips", 0, 8, 0),
            ch("base", "Film base", 0, "Orange", "Clear", "Blue", "Rose"), f("contrast", "Contrast", 0.3f, 2.5f, 1f, TrackHint.CONTRAST, "×%.1f")) + across(),
        recolor {
            val on = if (sp == 0) 1f else if (sin(TAU * sp * t) > 0f) 1f else 0f
            val ac = Across(this); val con = p("contrast")
            val q = FILM_BASES[i("base").coerceIn(0, FILM_BASES.size - 1)]
            val kr = q[0]; val ar = q[1]; val kg = q[2]; val ag = q[3]; val kb = q[4]; val ab = q[5]
            fun neg(v: Float) = if (con == 1f) 1f - v else cl(0.5f + (0.5f - v) * con)
            if (!ac.on && on == 0f) null else PixFn { c, x, y ->
                if (ac.on && ac.osc(x, y) <= 0f) c
                else mixRgb(c, rgb(255, neg(rf(c)) * kr + ar, neg(gf(c)) * kg + ag, neg(bf(c)) * kb + ab), amt)
            }
        },
    )
}

/** A color matrix filter from its 20 values (the canvas kernels). */
fun cmFilter(vararg v: Float) = ColorMatrixColorFilter(ColorMatrix(v))
