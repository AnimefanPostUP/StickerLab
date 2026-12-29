package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.FLAME_DIR
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/*
 * Smears (eighth set): the element's pixels dragged out and fading away. Drawn going up (each
 * pixel's trail is above it), turned by the Direction setting ([FLAME_DIR]); the element stays on
 * top of its trail. GPU ports with the same formulas: [GpuFireSmear].
 */

/** The farthest grains travel (px): the GPU looks for them pixel by pixel, so this caps its loop. */
const val MAX_DRIFT = 160

// native (Rust) ports of the passes below: app/src/main/rust/src/passes_fire.rs
private const val NP_PIXEL_SMEAR = 213
private const val NP_DRIFT_AWAY = 214
private const val NP_WIND_STREAKS = 215
private const val NP_MELT_SMEAR = 216
private const val NP_ECHO_SMEAR = 217
private const val NP_CHROMA_SMEAR = 218
private const val NP_DITHER_SMEAR = 219
private const val NP_SAND_BLOW = 220
private const val NP_GLITCH_DRAG = 221
private const val NP_INK_BLEED = 222

/** The native pass while the settings it does not know are as they were ([plain]), else [body] itself. */
private fun smearRun(plain: Boolean, id: Int, ints: IntArray, floats: FloatArray, body: PassFn): PassFn =
    if (plain) NativePass(id, ints, floats, body) else body

/** Smear length in px from "length"; [pulse] 0..1 of it when "speed" pulses it. */
fun Gx.smearLen(lo: Float = 0.03f, span: Float = 0.4f) = max(2f, (lo + p("length") * span) * u)

/** A smear length that breathes with "speed" (steady at 0). */
fun Gx.pulsedLen() = smearLen() * (if (sp == 0) 1f else 0.35f + 0.65f * pulse())

/** Drift / sand blow: how far grains go (px, capped for the GPU). */
fun Gx.driftLen() = min(MAX_DRIFT.toFloat(), smearLen(0.03f, 0.35f))

/** The melt's noise circle: offsets that go round once per drip cycle (0, 0 when it stands still). */
fun Gx.meltCircle(): FloatArray {
    if (sp == 0) return floatArrayOf(0f, 0f)
    val a = TAU * n * t
    return floatArrayOf(1.5f * cos(a), 1.5f * sin(a))
}

fun Gx.meltCell() = max(2f, (0.01f + p("size") * 0.08f) * u)
fun Gx.ditherPx() = max(1, ((0.002f + p("size") * 0.02f) * u + 0.5f).toInt())
fun Gx.sandCell() = max(2f, (0.02f + p("size") * 0.12f) * u)
fun Gx.glitchBand() = max(2f, (0.01f + p("size") * 0.08f) * u)
fun Gx.inkSway() = floatArrayOf(p("wobble") * 0.03f * u, TAU * 1.2f / u, if (sp == 0) 0f else TAU * n * t)

/** Sand blow: how far the element has eroded (0..1.08 and back once per cycle). */
fun Gx.erosion() = 1.08f * (0.5f - 0.5f * cos(TAU * fr(n * t)))

/** Bayer 4 × 4 threshold (0..1) of cell ([x], [y]) (the GPU's `bayer4`). */
fun bayer4(x: Int, y: Int): Float {
    fun b2(a: Int, b: Int) = (2 * a + 3 * b) % 4
    return (4 * b2(x and 1, y and 1) + b2((x shr 1) and 1, (y shr 1) and 1) + 0.5f) / 16f
}

/** Smear effects of the eighth set. */
fun GenReg.smearFx() {
    val D = EffectGroup.DISTORT
    fun length(def: Float = 0.5f) = f("length", "Length", 0f, 1f, def, TrackHint.WIDTH)
    fun tint(def: Float = 0f, label: String = "Color along the trail") = f("tint", label, 0f, 1f, def, TrackHint.PLAIN)
    fun tip(def: Long = 0xFFFFFFFF, label: String = "Trail color") = listOf(col("tip", label, def))

    fx(
        EffectType.PIXEL_SMEAR, "Pixel smear", D, "Every edge pixel dragged out into a trail that fades away.",
        listOf(length(0.4f), f("fade", "Fade", 0f, 1f, 0.5f), speed("Pulses", 0, 8, 0), tint()) + dir(3),
        pass {
            val len = pulsedLen(); val fp = 0.3f + p("fade") * 1.7f; val tn = p("tint"); val tc = col("tip")
            smearRun(tn <= 0f, NP_PIXEL_SMEAR, intArrayOf(), floatArrayOf(len, fp)) { src, dst ->
                val b = below(src)
                for (i in src.indices) {
                    val s = src[i]; val d = b.d[i]
                    if (d <= 0f || d > len) { dst[i] = s; continue }
                    val c = mixRgb(src[b.at[i]], tc, tn * d / len)
                    val a = (c ushr 24) / 255f * (1f - d / len).pow(fp)
                    dst[i] = overPx(s, withA(c, (a * 255f + 0.5f).toInt()))
                }
            }
        },
        colors = tip(), clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.DRIFT_AWAY, "Drift away", D, "Grains break off the element and drift away, fading out.",
        listOf(amount("Grains", 0.5f), length(0.5f), speed("Drifts / loop", 1, 8, 1), b("holes", "Leaves holes", true), seed(), tint(label = "Grains change color")) + dir(3),
        pass {
            val len = driftLen(); val dens = amt * 0.6f; val holes = p("holes") > 0.5f; val tq = n * t
            val tn = p("tint"); val tc = col("tip")
            smearRun(tn <= 0f, NP_DRIFT_AWAY, intArrayOf(seed, if (holes) 1 else 0), floatArrayOf(len, dens, tq)) { src, dst ->
                System.arraycopy(src, 0, dst, 0, src.size)
                if (holes) for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    if (s ushr 24 == 0 || hash(x, y, 1) >= dens) continue
                    dst[i] = fade(s, 0.4f + 0.6f * fr(tq + hash(x, y, 2)))
                }
                for (y in 0 until h) for (x in 0 until w) {
                    val s = src[y * w + x]
                    if ((s ushr 24) <= 100 || hash(x, y, 1) >= dens) continue
                    val q = fr(tq + hash(x, y, 2))
                    val off = floor(q * len * (0.3f + 0.7f * hash(x, y, 3)) + 0.5f).toInt()
                    val ty = y - off; if (ty < 0) continue
                    val ti = ty * w + x
                    dst[ti] = overPx(fade(mixRgb(s, tc, tn * q), (1f - q).pow(1.5f)), dst[ti])
                }
            }
        },
        colors = tip(0xFFFFD36B, "Grain color"), clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.WIND_STREAKS, "Wind streaks", D, "Streaks of the element torn off by the wind in dashes, of every length.",
        listOf(length(0.6f), f("streaks", "Streakiness", 0f, 1f, 0.6f), speed("Gusts / loop", 1, 8, 2), seed(), f("dash", "Dash length", 0.2f, 4f, 1f, TrackHint.WIDTH), tint()) + dir(3),
        pass {
            val len = smearLen(0.05f, 0.5f); val st = p("streaks"); val dl = max(3f, 0.05f * u) * p("dash")
            val tn = p("tint"); val tc = col("tip")
            smearRun(tn <= 0f, NP_WIND_STREAKS, intArrayOf(seed, n), floatArrayOf(len, st, dl, t)) { src, dst ->
                val b = below(src)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val d = b.d[i]
                    val hx = hash(x, 0, 1)
                    val lx = len * (1f - st * (1f - hx * hx))
                    if (d <= 0f || d > lx) { dst[i] = s; continue }
                    val dash = fr(y / dl + n * t + hash(x, 0, 3))
                    val da = 1f - st * 0.8f * sm(0.45f, 0.75f, dash)
                    val c = mixRgb(src[b.at[i]], tc, tn * d / lx)
                    val a = (c ushr 24) / 255f * (1f - d / lx).pow(1.1f) * da
                    dst[i] = overPx(s, withA(c, (a * 255f + 0.5f).toInt()))
                }
            }
        },
        colors = tip(), clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.MELT_SMEAR, "Melt smear", D, "The element runs in drips of every length that fade at their ends.",
        listOf(length(0.5f), size("Drip width", 0.4f), speed("Drips / loop", 0, 8, 1), seed(), tint(0.25f, "Color at the drip ends")) + dir(1),
        pass {
            val len = smearLen(0.04f, 0.4f); val sc = meltCell(); val oc = meltCircle()
            val tn = p("tint"); val tc = col("tip")
            smearRun(tn == 0.25f && tc == 0xFF000000.toInt(), NP_MELT_SMEAR, intArrayOf(seed), floatArrayOf(len, sc, oc[0], oc[1], orgX.toFloat(), orgY.toFloat())) { src, dst ->
                val b = below(src)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val d = b.d[i]
                    val lx = len * (0.15f + 0.85f * noise((x - orgX) / sc + oc[0], 0.5f + oc[1], 1).pow(1.6f))
                    if (d <= 0f || d > lx) { dst[i] = s; continue }
                    val k = d / lx
                    val c = src[b.at[i]]
                    val a = (c ushr 24) / 255f * (1f - sm(0.75f, 1f, k))
                    dst[i] = overPx(s, withA(mixRgb(c, tc, k * tn), (a * 255f + 0.5f).toInt()))
                }
            }
        },
        colors = tip(0xFF000000, "Drip end color"), clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.ECHO_SMEAR, "Echo smear", D, "Copies of the element stepping away behind it, each fainter.",
        listOf(n("count", "Copies", 1, 8, 4, TrackHint.PLAIN), length(0.5f), f("fade", "Fade", 0f, 1f, 0.5f), speed("Breaths / loop", 0, 8, 1), f("sway", "Step sideways", -1f, 1f, 0f, TrackHint.WIDTH), tint(label = "Copies change color")) + dir(3),
        pass {
            val nc = i("count").coerceIn(1, 8); val gap = smearLen() / nc * (if (sp == 0) 1f else 0.55f + 0.45f * pulse())
            val fp = 0.5f + p("fade") * 2f; val side = p("sway"); val tn = p("tint"); val tc = col("tip")
            smearRun(side == 0f && tn <= 0f, NP_ECHO_SMEAR, intArrayOf(nc), floatArrayOf(gap, fp)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    var out = src[y * w + x]
                    for (k in 1..nc) {
                        if (out ushr 24 == 255) break
                        val c = at(src, x + floor(k * gap * side + 0.5f).toInt(), y + floor(k * gap + 0.5f).toInt())
                        if (c ushr 24 == 0) continue
                        out = overPx(out, fade(mixRgb(c, tc, tn * k / nc), (1f - k / (nc + 1f)).pow(fp)))
                    }
                    dst[y * w + x] = out
                }
            }
        },
        colors = tip(0xFF3D7BFF, "Copy color"), clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.CHROMA_SMEAR, "Chroma smear", D, "A trail whose red, green and blue fade out at different lengths: rainbow fringes.",
        listOf(length(0.5f), f("spread", "Spread", 0f, 1f, 0.6f), speed("Pulses", 0, 8, 0), ch("order", "Longest trail", 0, "Red, then green", "Green, then blue", "Blue, then red")) + dir(3),
        pass {
            val len = pulsedLen(); val spr = p("spread"); val order = i("order")
            val l = floatArrayOf(len, len * (1f - spr * 0.4f), len * (1f - spr * 0.7f))
            // the lengths of red, green and blue
            val lr = l[(3 - order) % 3]; val lg = l[(4 - order) % 3]; val lb = l[(5 - order) % 3]
            smearRun(order == 0, NP_CHROMA_SMEAR, intArrayOf(), floatArrayOf(lr, lg, lb)) { src, dst ->
                val b = below(src)
                for (i in src.indices) {
                    val s = src[i]; val d = b.d[i]
                    if (d <= 0f || d > len) { dst[i] = s; continue }
                    val c = src[b.at[i]]
                    val fR = cl(1f - d / lr).pow(1.2f); val fG = cl(1f - d / lg).pow(1.2f); val fB = cl(1f - d / lb).pow(1.2f)
                    val fm = max(fR, max(fG, fB))
                    if (fm <= 0f) { dst[i] = s; continue }
                    val tr = rgb(((c ushr 24) * fm + 0.5f).toInt(), rf(c) * fR / fm, gf(c) * fG / fm, bf(c) * fB / fm)
                    dst[i] = overPx(s, tr)
                }
            }
        },
        clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.DITHER_SMEAR, "Dither smear", D, "A trail that breaks up into a crawling dither pattern as it fades.",
        listOf(length(0.5f), size("Pixel size", 0.2f), speed("Crawls / loop", 0, 8, 2), ch("pattern", "Pattern", 0, "Checks", "Lines", "Grain")) + dir(0),
        pass {
            val len = smearLen(); val ps = ditherPx(); val sh = if (sp == 0) 0f else fr(n * t); val pat = i("pattern")
            smearRun(pat == 0, NP_DITHER_SMEAR, intArrayOf(ps), floatArrayOf(len, sh)) { src, dst ->
                val b = below(src)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val d = b.d[i]
                    if (d <= 0f || d > len) { dst[i] = s; continue }
                    val level = when (pat) {
                        1 -> ((y / ps) % 4 + 0.5f) / 4f
                        2 -> hash(x / ps, y / ps, 17)
                        else -> bayer4(x / ps, y / ps)
                    }
                    val thr = fr(level + sh)
                    dst[i] = if (1f - d / len > thr) overPx(s, src[b.at[i]]) else s
                }
            }
        },
        clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.SAND_BLOW, "Sand blow", D, "The element crumbles to sand that blows away, then gathers back.",
        listOf(length(0.6f), size("Clumps", 0.4f), speed("Times / loop", 1, 4, 1), seed(), tint(label = "Sand turns this color")) + dir(3),
        pass {
            val len = driftLen(); val sc = sandCell(); val e = erosion()
            val tn = p("tint"); val tc = col("tip")
            smearRun(tn <= 0f, NP_SAND_BLOW, intArrayOf(seed), floatArrayOf(len, sc, e, orgX.toFloat(), orgY.toFloat())) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    if (s ushr 24 == 0) continue
                    val th = 0.75f * noise((x - orgX) / sc, (y - orgY) / sc, 4) + 0.25f * hash(x - orgX, y - orgY, 5)
                    if (th >= e) dst[i] = overPx(s, dst[i])
                }
                for (y in 0 until h) for (x in 0 until w) {
                    val s = src[y * w + x]
                    if ((s ushr 24) <= 100) continue
                    val th = 0.75f * noise((x - orgX) / sc, (y - orgY) / sc, 4) + 0.25f * hash(x - orgX, y - orgY, 5)
                    val g = (e - th) / 0.35f
                    if (g < 0f || g > 1f) continue
                    val off = floor(g * len * (0.5f + 0.5f * hash(x - orgX, y - orgY, 6)) + 0.5f).toInt()
                    val ty = y - off; if (ty < 0) continue
                    val ti = ty * w + x
                    dst[ti] = overPx(dst[ti], fade(mixRgb(s, tc, tn * min(1f, g * 3f)), 1f - g))
                }
            }
        },
        colors = tip(0xFFD9B26A, "Sand color"), clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.GLITCH_DRAG, "Glitch drag", D, "Random bands of the element dragged out in steps, jumping glitch by glitch.",
        listOf(length(0.6f), f("density", "Bands", 0f, 1f, 0.5f), size("Band width", 0.3f), speed("Glitches / loop", 1, 16, 6), seed(), n("steps", "Fade steps", 1, 8, 4, TrackHint.PLAIN), tint()) + dir(3),
        pass {
            val len = smearLen(0.05f, 0.5f); val bw = glitchBand(); val dens = p("density"); val stp = step(n)
            val steps = i("steps").coerceIn(1, 8).toFloat(); val tn = p("tint"); val tc = col("tip")
            smearRun(steps == 4f && tn <= 0f, NP_GLITCH_DRAG, intArrayOf(seed, stp), floatArrayOf(len, bw, dens, orgX.toFloat(), orgY.toFloat())) { src, dst ->
                val b = below(src)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val d = b.d[i]
                    val j = floor((x - orgX) / bw).toInt()
                    if (d <= 0f || hash(j, stp, 1) >= dens) { dst[i] = s; continue }
                    val lj = len * (0.25f + 0.75f * hash(j, stp, 2))
                    if (d > lj) { dst[i] = s; continue }
                    val c = mixRgb(src[b.at[i]], tc, tn * d / lj)
                    dst[i] = overPx(s, fade(c, 1f - floor(min(d / lj, 0.9999f) * steps) / steps))
                }
            }
        },
        colors = tip(), clip = false, direction = FLAME_DIR,
    )
    fx(
        EffectType.INK_BLEED, "Ink bleed", D, "Wavering watery runs of color that pale and fade like wet ink.",
        listOf(length(0.5f), f("wobble", "Wobble", 0f, 1f, 0.5f), speed("Flows / loop", 0, 8, 1), seed(), tint(0.25f, "Color at the ends")) + dir(1),
        pass {
            val len = smearLen(); val sc = 0.06f * u; val sw = inkSway(); val sway = swayRows(sw[0], sw[1], sw[2])
            val tn = p("tint"); val tc = col("tip")
            smearRun(tn == 0.25f && tc == 0xFFFFFFFF.toInt(), NP_INK_BLEED, intArrayOf(seed), floatArrayOf(len, sc) + sw) { src, dst ->
                val b = below(src, sway)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val d = b.d[i]
                    val lx = len * (0.45f + 0.55f * noise(x / sc, 0.5f, 3))
                    if (d <= 0f || d > lx || b.at[i] < 0) { dst[i] = s; continue }
                    val k = d / lx
                    val c = src[b.at[i]]
                    val grain = 0.7f + 0.3f * noise(x / (sc * 0.3f), y / (sc * 0.3f), 8)
                    val a = (c ushr 24) / 255f * (1f - k) * (1f - k) * grain
                    val col = mixRgb(sat(c, 1f - 0.7f * k), tc, tn * k)
                    dst[i] = overPx(s, withA(col, (a * 255f + 0.5f).toInt()))
                }
            }
        },
        colors = tip(0xFFFFFFFF, "Paling color"), clip = false, direction = FLAME_DIR,
    )
}
