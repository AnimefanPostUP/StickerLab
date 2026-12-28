package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.FLAME_DIR
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Fire & glow (eighth set, with the smears of GenFxSmear.kt): passes drawn going up from the
 * element; the Direction setting turns them ([FLAME_DIR], done by the renderer). Every one has a
 * GPU port with the same formulas in [GpuFireSmear]; the per-frame values both read come from the
 * helpers here, so the two stay in step.
 */

/** "Nothing within reach" in a [Below] distance. */
const val FAR = 1e9f

/** Per pixel: how far below (px) the first wanted pixel is ([FAR] = none) and its index in the source (−1 = the frame's bottom edge). */
class Below(val d: FloatArray, val at: IntArray)

/** A pixel counts as part of the shape above this alpha (as Flame outline). */
private const val SOLID = 100

// native (Rust) ports of the passes below: app/src/main/rust/src/passes_fire.rs
private const val NP_BLAZE = 201
private const val NP_SPIRIT_FLAME = 202
private const val NP_CARTOON_FIRE = 203
private const val NP_PIXEL_FIRE = 204
private const val NP_BURNING_UP = 205
private const val NP_RED_HOT = 206
private const val NP_RISING_GLOW = 207
private const val NP_LIGHT_BEAMS = 208
private const val NP_FIRE_SPARKS = 209
private const val NP_SMOKY_FLAME = 210

/**
 * For every pixel, the nearest row at or below it whose pixel (moved sideways by [sway] of that
 * row) is solid ([solid]) or clear (not [solid]; below the frame counts as clear). One walk up each
 * column (the GPU walks down from each pixel: `hitBelow`).
 */
fun Gx.below(src: IntArray, sway: IntArray? = null, solid: Boolean = true): Below {
    // borrowed from the [ScratchPool], given back when the pass is done ([Gx.giveBack])
    val d = ScratchPool.floats(w * h).also { lent += it }
    val at = ScratchPool.ints(w * h).also { lent += it }
    d.fill(FAR); at.fill(-1)
    for (x in 0 until w) {
        var last = if (solid) -1 else h
        var lastI = -1
        for (y in h - 1 downTo 0) {
            // the unswayed pixel counts too, so the base stays on the shape (only the tips sway)
            val i0 = y * w + x
            val xs = if (sway == null) x else (x + sway[y]).coerceIn(0, w - 1)
            val i = y * w + xs
            if (((src[i0] ushr 24) > SOLID) == solid) { last = y; lastI = i0 }
            // a hit only through the swayed pixel counts from one row lower, so the pixel itself (clear,
            // beside the shape) still gets a distance > 0 and the flame meets the shape with no gap
            else if (i != i0 && ((src[i] ushr 24) > SOLID) == solid) { last = if (solid) y + 1 else y; lastI = i }
            if (last >= 0) { d[y * w + x] = (last - y).toFloat(); at[y * w + x] = lastI }
        }
    }
    return Below(d, at)
}

/** Each row's sideways sway in whole px (the GPU's `swayOf`); null = none. */
fun Gx.swayRows(amp: Float, freq: Float, ph: Float): IntArray? =
    if (amp <= 0f) null else IntArray(h) { y -> floor(amp * sin(y * freq + ph) + 0.5f).toInt() }

/** Two octaves of noise (the GPU's `fbm2`). */
fun Gx.fbm2(x: Float, y: Float, s: Int) = noise(x, y, s) * 0.65f + noise(x * 2.1f, y * 2.1f, s + 5) * 0.35f

/**
 * Noise flowing up by 2 cells over a cycle ([q] 0..1) that joins up seamlessly: two copies a
 * cycle apart crossfaded, contrast kept (as the backgrounds' flow). The GPU's `flowUp`.
 */
fun Gx.flowUp(x: Float, y: Float, q: Float, s: Int = 0): Float {
    val a = fbm2(x, y + q * 2f, s); val b = fbm2(x, y + (q - 1f) * 2f, s)
    val v = (1f - q) * a + q * b
    return cl(0.5f + (v - 0.5f) / sqrt((1f - q) * (1f - q) + q * q))
}

/** Straight [top] over straight [bot]. */
fun overPx(top: Int, bot: Int): Int {
    val ta = top ushr 24; val ba = bot ushr 24
    if (ta == 255 || ba == 0) return top
    if (ta == 0) return bot
    val a = ta / 255f; val b = ba / 255f * (1f - a); val o = a + b
    fun ch(sh: Int) = ((((top shr sh) and 0xFF) * a + ((bot shr sh) and 0xFF) * b) / o + 0.5f).toInt().coerceIn(0, 255)
    return ((o * 255f + 0.5f).toInt().coerceIn(0, 255) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
}

// ---- per-frame values (shared with the GPU ports) ---------------------------------------------------

/** Flame length in px from "height". */
fun Gx.flameLen() = max(3f, (0.03f + p("height") * 0.22f) * u)

/** Noise cell in px from "size". */
fun Gx.flameCell() = max(2f, (0.03f + p("size") * 0.12f) * u)

/** Where the flowing noise is in its cycle ("speed" cycles per loop). */
fun Gx.flowQ() = fr(n * t)

/** The gentle sway of the big flames: amplitude, frequency, phase (the GPU's S). */
fun Gx.blazeSway() = floatArrayOf(0.008f * u * p("sway"), TAU * 2f / u, TAU * n * t)
fun Gx.spiritSway() = floatArrayOf(0.03f * u * p("sway"), TAU * 1.5f / u, TAU * n * t)
fun Gx.glowSway() = floatArrayOf(0.006f * u * p("sway"), TAU * 3f / u, TAU * n * t)

/** Tongue width (px) of the cartoon fire, the pixel fire's block size, the spark cell. */
fun Gx.tongueW() = max(4f, (0.04f + p("size") * 0.12f) * u)
fun Gx.fireBlock() = max(2, ((0.008f + p("size") * 0.03f) * u + 0.5f).toInt())
fun Gx.sparkCell() = max(4f, (0.015f + p("size") * 0.035f) * u)

/** The pixel fire's flow: in "frames" (8) steps per cycle (choppy, like sprite frames). */
fun Gx.pixelQ(): Float { val f = p("frames"); return floor(fr(n * t) * f) / f }

/** Cartoon fire: the ink outline's width in px (0 = none). */
fun Gx.cartoonOutline() = if (p("outline") > 0.5f) max(1.5f, 0.006f * u) * p("inkW") else 0f

/** Red hot: how far up the heat reaches (px) and its pulse. */
fun Gx.heatReach() = max(2f, (0.02f + p("reach") * 0.3f) * u)
fun Gx.heatPulse(): Float {
    if (sp == 0) return 1f
    val d = p("depth")
    return 0.85f - (d - 0.15f) + d * sin(TAU * sp * t)
}

/** The smoky flame's whole reach: the flame and the smoke above it. */
fun Gx.smokeLen() = flameLen() * (1f + p("smoke") * 1.5f)

private fun Gx.sw(a: FloatArray) = swayRows(a[0], a[1], a[2])

/** The big flames' shape and heat at [k] (0 at the edge .. 1 at the reach) with noise [nz] (Blaze, Burning up, Smoky flame). */
private fun Gx.blazeAt(k: Float, nz: Float, fierce: Float, c1: Int, c2: Int, c3: Int): Int {
    val v = (1f - k) * (0.6f + 0.5f * fierce + 0.9f * nz) - 0.15f
    val a = sm(0f, 0.25f, v)
    if (a <= 0.004f) return 0
    val heat = cl(1.1f - k * 1.2f + (nz - 0.5f) * 0.5f)
    return withA(grad3(1f - heat, c1, c2, c3), (a * 255f + 0.5f).toInt())
}

/** Fire & glow effects of the eighth set. */
fun GenReg.fireFx() {
    val L = EffectGroup.LIGHT
    fun fireColors(core: Long = 0xFFFFF6C0, mid: Long = 0xFFFF9A1F, tips: Long = 0xFFC81E00) =
        listOf(col("c1", "Core", core), col("c2", "Flame", mid), col("c3", "Tips", tips))
    fun height(def: Float = 0.5f) = f("height", "Flame height", 0f, 1f, def, TrackHint.HEIGHT)
    fun times(key: String, label: String, min: Float = 0f, max: Float = 4f) = f(key, label, min, max, 1f, TrackHint.PLAIN, "×%.2f")

    fx(
        EffectType.BLAZE, "Blaze", L, "Big rolling flames rising off the element's outline.",
        listOf(height(), size("Tongue size", 0.4f), amount("Fierceness", 0.6f), speed("Rolls / loop", 1, 8, 2), seed(), times("sway", "Sway")) + dir(),
        pass {
            val len = flameLen(); val sc = flameCell(); val q = flowQ(); val sway = sw(blazeSway())
            val c1 = col("c1"); val c2 = col("c2"); val c3 = col("c3")
            NativePass(NP_BLAZE, intArrayOf(seed, c1, c2, c3), floatArrayOf(len, sc, q, amt) + blazeSway()) { src, dst ->
                val b = below(src, sway)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val d = b.d[i]
                    if (d <= 0f || d > len) continue
                    dst[i] = blazeAt(d / len, flowUp(x / sc, y / sc, q), amt, c1, c2, c3)
                }
            }
        },
        colors = fireColors(), blend = ModBlend.BEHIND, clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.SPIRIT_FLAME, "Spirit flame", L, "Wispy, see-through ghost fire swirling off the element.",
        listOf(height(0.45f), amount("Brightness", 0.8f), speed("Swirls / loop", 1, 8, 2), times("sway", "Sway"), times("waves", "Wisps", 0.3f)) + dir(),
        pass {
            val len = flameLen(); val ph = TAU * n * t; val sway = sw(spiritSway())
            val c1 = col("c1"); val c2 = col("c2")
            // the wisps' size: the unit the waves are measured in
            val wu = u / p("waves")
            NativePass(NP_SPIRIT_FLAME, intArrayOf(c1, c2), floatArrayOf(len, ph, wu, amt) + spiritSway()) { src, dst ->
                val b = below(src, sway)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val d = b.d[i]
                    if (d <= 0f || d > len) continue
                    val k = d / len
                    val wv = 0.5f + 0.5f * sin(x / wu * TAU * 7f + 3f * sin(y / wu * TAU * 2.5f - ph) + ph)
                    val v = (1f - k) * (0.4f + 0.6f * wv) * amt
                    if (v < 0.004f) continue
                    dst[i] = withA(mix(c1, c2, sqrt(k)), (cl(v) * 255f + 0.5f).toInt())
                }
            }
        },
        colors = listOf(col("c1", "Core", 0xFFE8FFFF), col("c2", "Tips", 0xFF8A4DFF)), blend = ModBlend.BEHIND, clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.CARTOON_FIRE, "Cartoon fire", L, "Flat cel-shaded flame tongues in hard color bands, with an ink outline.",
        listOf(height(), size("Tongue width", 0.4f), speed("Wobbles / loop", 1, 8, 3), b("outline", "Ink outline", true), seed(),
            f("inkW", "Outline width", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f").copy(visible = { k -> k("outline") > 0.5f }),
            times("point", "Tongue point", 0.2f)) + dir(),
        pass {
            val len = flameLen(); val tw = tongueW(); val ph = TAU * n * t
            val ol = cartoonOutline(); val point = p("point")
            val c1 = col("c1"); val c2 = col("c2"); val c3 = col("c3"); val line = col("line")
            val plain = PassFn { src, dst ->
                val b = below(src)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val d = b.d[i]
                    if (d <= 0f || d > len) continue
                    val jf = floor(x / tw); val f = x / tw - jf; val j = jf.toInt()
                    val tri = 1f - abs(2f * f - 1f)
                    val prof = len * (0.3f + 0.7f * tri.pow(0.7f * point) * (0.55f + 0.45f * hash(j)) * (0.85f + 0.15f * sin(ph + j * 1.7f)))
                    if (d > prof) continue
                    val k = d / prof
                    dst[i] = if (ol > 0f && d > prof - ol) withA(line, 255)
                    else withA(if (k < 0.4f) c1 else if (k < 0.72f) c2 else c3, 255)
                }
            }
            // the native pass knows only the usual tongue shape
            if (point == 1f) NativePass(NP_CARTOON_FIRE, intArrayOf(seed, c1, c2, c3, line), floatArrayOf(len, tw, ph, ol), plain) else plain
        },
        colors = fireColors(0xFFFFF27A, 0xFFFF9500, 0xFFE8290B) + col("line", "Outline", 0xFF3A0A00),
        blend = ModBlend.BEHIND, clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.PIXEL_FIRE, "Pixel fire", L, "Chunky 8-bit flames in four shades, flickering frame by frame.",
        listOf(height(), size("Pixel size", 0.35f), speed("Rolls / loop", 1, 8, 2), seed(), n("frames", "Frames per roll", 2, 24, 8, TrackHint.PLAIN)) + dir(),
        pass {
            val len = flameLen(); val bs = fireBlock(); val q = pixelQ(); val sc = max(2f, len * 0.35f)
            val c1 = col("c1"); val c2 = col("c2"); val c3 = col("c3"); val hot = mix(c1, 0xFFFFFFFF.toInt(), 0.6f)
            NativePass(NP_PIXEL_FIRE, intArrayOf(seed, bs, c1, c2, c3, hot), floatArrayOf(len, q, sc)) { src, dst ->
                val b = below(src)
                for (y in 0 until h) for (x in 0 until w) {
                    val bx = (x / bs * bs + bs / 2).coerceAtMost(w - 1); val by = (y / bs * bs + bs / 2).coerceAtMost(h - 1)
                    val d = b.d[by * w + bx]
                    if (d <= 0f || d > len) continue
                    val k = d / len
                    val v = (1f - k) * (0.5f + 0.9f * flowUp(bx / sc, by / sc, q)) - 0.3f
                    if (v <= 0.08f) continue
                    val lv = floor(cl(v) * 4f).toInt()
                    dst[y * w + x] = withA(when (lv) { 0 -> c3; 1 -> c2; 2 -> c1; else -> hot }, 255)
                }
            }
        },
        colors = fireColors(0xFFFFF4A0, 0xFFFF8A00, 0xFFB01800), blend = ModBlend.BEHIND, clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.BURNING_UP, "Burning up", L, "The element chars and glows through cracks while flames lick over and off it.",
        listOf(amount("Char", 0.6f), height(0.35f), size("Flame size", 0.4f), speed("Flickers / loop", 1, 8, 2), seed(), times("cracks", "Crack width")) + dir(),
        pass {
            val len = flameLen(); val sc = flameCell(); val q = flowQ(); val char = col("charColor"); val wide = 0.06f * p("cracks")
            val c1 = col("c1"); val c2 = col("c2"); val c3 = col("c3"); val lick = grad3(0.3f, c1, c2, c3)
            val plain = PassFn { src, dst ->
                val b = below(src)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val d = b.d[i]
                    val fire = if (d > 0f && d <= len) blazeAt(d / len, flowUp(x / sc, y / sc, q), 0.5f, c1, c2, c3) else 0
                    if (s ushr 24 == 0) { dst[i] = fire; continue }
                    var v = mixRgb(s, char, amt * 0.8f)
                    val crack = if (wide <= 0f) 0f else 1f - sm(0f, wide, abs(flowUp(x / (sc * 0.6f), y / (sc * 0.6f), q, 7) - 0.5f))
                    v = mixRgb(v, c2, crack * amt)
                    v = mixRgb(v, lick, sm(0.55f, 0.85f, flowUp(x / sc, y / sc, q)) * 0.85f)
                    dst[i] = overPx(v, fire)
                }
            }
            // the native pass knows only the usual char color and cracks
            if (char == 0xFF1A0E08.toInt() && wide == 0.06f) NativePass(NP_BURNING_UP, intArrayOf(seed, c1, c2, c3, lick), floatArrayOf(len, sc, q, amt), plain) else plain
        },
        colors = fireColors() + col("charColor", "Char", 0xFF1A0E08), clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.RED_HOT, "Red hot", L, "Heated from below: glowing white, orange and red rising into the element.",
        listOf(amount(def = 0.8f), f("reach", "Heat reach", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Pulses", 0, 8, 1), f("depth", "Pulse strength", 0f, 0.5f, 0.15f)) + dir(),
        pass {
            val hr = heatReach(); val pul = heatPulse(); val c1 = col("c1"); val c2 = col("c2"); val c3 = col("c3")
            NativePass(NP_RED_HOT, intArrayOf(c1, c2, c3), floatArrayOf(hr, pul, amt)) { src, dst ->
                val b = below(src, solid = false)
                for (i in src.indices) {
                    val s = src[i]; if (s ushr 24 == 0) continue
                    val heat = exp(-b.d[i] / hr) * pul
                    val hc = if (heat > 0.5f) mix(c2, c1, (heat - 0.5f) * 2f) else mix(c3, c2, heat * 2f)
                    dst[i] = withA(mixRgb(s, hc, cl(heat * 1.4f) * amt), s ushr 24)
                }
            }
        },
        colors = listOf(col("c1", "Hottest", 0xFFFFF8D0), col("c2", "Hot", 0xFFFF8A1A), col("c3", "Warm", 0xFFB3140A)), direction = FLAME_DIR,
    )
    fx(
        EffectType.RISING_GLOW, "Rising glow", L, "Soft light streaming off the element in waves, like heat.",
        listOf(amount(def = 0.8f), height(0.5f), b("own", "Element's colors", false), speed("Waves / loop", 0, 8, 2),
            times("wavelen", "Wave spacing", 0.25f), times("sway", "Sway")) + dir(),
        pass {
            val len = flameLen(); val sway = sw(glowSway()); val own = p("own") > 0.5f; val cc = col("color"); val wl = 0.08f * u * p("wavelen")
            NativePass(NP_RISING_GLOW, intArrayOf(if (own) 1 else 0, cc, sp), floatArrayOf(len, wl, t, amt) + glowSway()) { src, dst ->
                val b = below(src, sway)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val d = b.d[i]
                    if (d <= 0f || d > len) continue
                    val k = d / len
                    val wave = if (sp == 0) 1f else 0.75f + 0.25f * sin(TAU * (y / wl + sp * t))
                    val a = amt * exp(-k * 2f) * (1f - k) * wave
                    if (a < 0.004f) continue
                    val c = if (own && b.at[i] >= 0) src[b.at[i]] else cc
                    dst[i] = withA(c, (cl(a) * 255f + 0.5f).toInt())
                }
            }
        },
        colors = listOf(col("color", "Glow color", 0xFFFFD36B)), blend = ModBlend.BEHIND, clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.LIGHT_BEAMS, "Light beams", L, "Thin glowing beams shooting off the element, flickering one by one.",
        listOf(amount(def = 0.9f), height(0.7f), size("Beam width", 0.3f), f("density", "Beams", 0f, 1f, 0.5f), speed("Flickers / loop", 1, 8, 2), seed(), f("vary", "Length variation", 0f, 1f, 0.65f)) + dir(),
        pass {
            val len = flameLen(); val bw = max(3f, (0.01f + p("size") * 0.05f) * u); val dens = p("density"); val cc = col("color")
            val core = col("core"); val vary = p("vary"); val short = 0.35f - (vary - 0.65f)
            val plain = PassFn { src, dst ->
                val b = below(src)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val d = b.d[i]
                    if (d <= 0f) continue
                    val jf = floor(x / bw); val j = jf.toInt()
                    if (hash(j, 0, 1) >= dens) continue
                    val lj = len * (short + vary * hash(j, 0, 2))
                    if (d > lj) continue
                    val prof = 1f - abs(2f * (x / bw - jf) - 1f)
                    val fl = 0.6f + 0.4f * sin(TAU * (n * t + hash(j, 0, 3)))
                    val a = amt * prof * (1f - d / lj).pow(1.3f) * fl
                    if (a < 0.004f) continue
                    dst[i] = withA(mix(cc, core, prof * prof * prof * 0.7f), (cl(a) * 255f + 0.5f).toInt())
                }
            }
            // the native pass knows only the white core and the usual lengths
            if (core == -1 && vary == 0.65f) NativePass(NP_LIGHT_BEAMS, intArrayOf(seed, cc, n), floatArrayOf(len, bw, dens, t, amt), plain) else plain
        },
        colors = listOf(col("color", "Beam color", 0xFFBFF4FF), col("core", "Core color", 0xFFFFFFFF)), blend = ModBlend.BEHIND, clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.FIRE_SPARKS, "Fire sparks", L, "Glowing sparks rising off the element and cooling as they go.",
        listOf(amount(def = 0.9f), height(0.6f), size("Spark size", 0.35f), f("density", "Sparks", 0f, 1f, 0.4f), speed("Rises / loop", 1, 8, 1), seed(),
            f("trail", "Streak length", 1f, 6f, 1f, TrackHint.HEIGHT, "×%.2f"), f("wobble", "Wobble", 0f, 1f, 0f)) + dir(),
        pass {
            val len = flameLen(); val cs = sparkCell(); val nc = max(2, (len * 1.2f / cs).toInt() + 1)
            val shift = n * t * nc * cs; val dens = p("density"); val r = cs * 0.22f + 0.8f
            val c1 = col("c1"); val c2 = col("c2"); val c3 = col("c3")
            val trail = p("trail"); val wob = p("wobble") * 0.25f * cs; val ph = TAU * n * t
            val plain = PassFn { src, dst ->
                val b = below(src)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val d = b.d[i]
                    if (d <= 0f || d > len) continue
                    val j = floor(x / cs).toInt(); val ci = floor((y + shift) / cs).toInt(); val im = Math.floorMod(ci, nc)
                    if (hash(j, im, 5) >= dens) continue
                    var sx = (j + 0.25f + 0.5f * hash(j, im, 6)) * cs; val sy = (ci + 0.25f + 0.5f * hash(j, im, 7)) * cs - shift
                    if (wob > 0f) sx += wob * sin(ph + TAU * hash(j, im, 8))
                    val dx = (x + 0.5f - sx) / r; var dy = (y + 0.5f - sy) / r
                    // a streak hangs below its spark
                    if (dy > 0f) dy /= trail
                    val glow = exp(-(dx * dx + dy * dy))
                    val k = d / len; val a = amt * glow * (1f - k)
                    if (a < 0.004f) continue
                    dst[i] = withA(grad3(k, c1, c2, c3), (cl(a) * 255f + 0.5f).toInt())
                }
            }
            // the native pass draws round sparks going straight up
            if (trail == 1f && wob <= 0f) NativePass(NP_FIRE_SPARKS, intArrayOf(seed, nc, c1, c2, c3), floatArrayOf(len, cs, shift, dens, r, amt), plain) else plain
        },
        colors = fireColors(0xFFFFFDE0, 0xFFFFB02E, 0xFFFF3A00), blend = ModBlend.BEHIND, clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.SMOKY_FLAME, "Smoky flame", L, "Flames whose tips turn into dark smoke curling away.",
        listOf(height(0.45f), f("smoke", "Smoke", 0f, 1f, 0.6f, TrackHint.HEIGHT), size("Tongue size", 0.4f), speed("Rolls / loop", 1, 8, 2), seed(), times("sway", "Sway")) + dir(),
        pass {
            val len = flameLen(); val tot = smokeLen(); val sc = flameCell(); val q = flowQ(); val sway = sw(blazeSway())
            val c1 = col("c1"); val c2 = col("c2"); val c3 = col("c3"); val smoke = col("smokeColor"); val s0 = len * 0.6f
            NativePass(NP_SMOKY_FLAME, intArrayOf(seed, c1, c2, c3, smoke), floatArrayOf(len, tot, sc, q, s0) + blazeSway()) { src, dst ->
                val b = below(src, sway)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val d = b.d[i]
                    if (d <= 0f || d > tot) continue
                    val fire = if (d <= len) blazeAt(d / len, flowUp(x / sc, y / sc, q), 0.6f, c1, c2, c3) else 0
                    var out = fire
                    if (d > s0 && tot > len) {
                        val ks = cl((d - s0) / (tot - s0))
                        val sa = sm(0.35f, 0.75f, flowUp(x / (sc * 1.6f), y / (sc * 1.6f), q, 11)) * (1f - ks) * sm(0f, 0.15f, ks) * 0.85f
                        if (sa > 0.004f) out = overPx(fire, withA(smoke, (sa * 255f + 0.5f).toInt()))
                    }
                    dst[i] = out
                }
            }
        },
        colors = fireColors() + col("smokeColor", "Smoke", 0xFF4A4A4A), blend = ModBlend.BEHIND, clip = false, direction = FLAME_DIR,
    )
}
