package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Stylize set 1: twenty art-media looks (charcoal, chalk, watercolor, ... cel shading). All are free
 * pixel passes on the CPU. Motion is either a re-seed per step (whole steps per loop) or a looping noise.
 */

private const val WHITE = -1

private fun Gx.kStep(): Int = if (sp == 0) 0 else step(n)
private fun Gx.degRad(deg: Float): Float = Math.toRadians(deg.toDouble()).toFloat()
private fun Gx.lAt(l: FloatArray, x: Int, y: Int): Float = l[y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)]
private fun Gx.q1(v: Float, lv: Int): Float { val s = (lv - 1).coerceAtLeast(1).toFloat(); return floor(v * s + 0.5f) / s }
private fun Gx.quantC(c: Int, lv: Int): Int = rgb(255, q1(rf(c), lv), q1(gf(c), lv), q1(bf(c), lv))

/** Paper color [pap] moved toward [ink] by [d], with alpha [a]. */
private fun Gx.inkMix(pap: Int, ink: Int, d: Float, a: Int): Int {
    val k = cl(d)
    return rgb(a, lerp(rf(pap), rf(ink), k), lerp(gf(pap), gf(ink), k), lerp(bf(pap), bf(ink), k))
}

/** The id of the quantized color region at a point (-1 when empty). */
private fun Gx.regionId(src: IntArray, x: Float, y: Float, lv: Int): Int {
    val s = sample(src, x, y)
    if (A(s) < 128) return -1
    val m = (lv - 1).coerceAtLeast(1).toFloat()
    val qr = (rf(s) * m + 0.5f).toInt(); val qg = (gf(s) * m + 0.5f).toInt(); val qb = (bf(s) * m + 0.5f).toInt()
    return (qr * lv + qg) * lv + qb
}

// 3 x 5 digits 1..9, one row per int (3 bits)
private val DIGITS = intArrayOf(
    2, 6, 2, 2, 7,  7, 1, 7, 4, 7,  7, 1, 7, 1, 7,  5, 5, 7, 1, 1,  7, 4, 7, 1, 7,
    7, 4, 7, 5, 7,  7, 1, 2, 2, 2,  7, 5, 7, 5, 7,  7, 5, 7, 1, 7,
)

fun GenReg.stylize1Fx() {
    val S = EffectGroup.STYLIZE
    /** How much of something a look has (×1 = as made). */
    fun of(key: String, label: String, max: Float = 4f, min: Float = 0f) = f(key, label, min, max, 1f, TrackHint.PLAIN, "×%.2f")
    fun own() = b("own", "Element's colors", false)

    // 1 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.CHARCOAL_SMUDGE, "Charcoal smudge", S,
        "Soft black charcoal strokes with smudged edges and paper tooth (Drift: the grain shimmers).",
        listOf(amount("Darkness", 0.7f), f("smudge", "Smudge", 0f, 1f, 0.5f), f("tooth", "Paper tooth", 0f, 1f, 0.5f), ang(def = 30f), speed("Drift / loop", 0, 6, 1), of("edges", "Outlines"), of("grain", "Grain size", 6f, 0.3f), seed()),
        pass {
            val dk = amt; val tooth = p("tooth"); val a = degRad(p("angle")); val dx = cos(a); val dy = sin(a)
            val len = (0.01f + p("smudge") * 0.05f) * u; val gs = max(1f, u * 0.005f * p("grain")); val ed = p("edges"); val spd = sp
            val ink = col("ink"); val pap = col("paper")
            PassFn { src, dst ->
                val L = Px.blur(Px.lums(src), w, h, max(1, (u * 0.003f).toInt()))
                val E = Px.edges(L, w, h)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val al = A(src[i]); if (al == 0) continue
                    var tone = 0f
                    for (k in -2..2) tone += lAt(L, (x + dx * len * k * 0.5f).toInt(), (y + dy * len * k * 0.5f).toInt())
                    tone *= 0.2f
                    val tx = fbm(x / gs, y / gs, 5) + (loopNoise(x / (gs * 3f), y / (gs * 3f), spd, 1f, 2) - 0.5f) * 0.25f
                    val dens = cl(((1f - tone) * 1.2f + E[i] * 1.5f * ed) * dk - 0.05f)
                    val cover = cl(dens - (tx - 0.4f) * tooth * 1.3f)
                    dst[i] = inkMix(pap, ink, cover * 1.1f, al)
                }
            }
        },
        colors = listOf(col("ink", "Charcoal", 0xFF18181C), col("paper", "Paper", 0xFFEDE8DC)),
    )

    // 2 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.PASTEL_CHALK, "Pastel chalk", S,
        "Dusty powder strokes with a grainy paper texture, the paper showing through the color.",
        listOf(amount("Chalk", 0.65f), f("grain", "Grain", 0.2f, 3f, 1f), ang(def = 35f), of("length", "Stroke length", 5f, 0.2f), f("dust", "Dustiness", 0f, 1f, 0.22f), speed("Redraws / loop", 0, 12, 0), seed()),
        pass {
            val chalk = amt; val gs = max(1f, u * 0.004f * p("grain")); val a = degRad(p("angle")); val ca = cos(a); val sa = sin(a)
            val len = p("length"); val dust = p("dust"); val k = kStep(); val pap = col("paper")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val fine = hash((x / gs).toInt(), (y / gs).toInt(), k)
                    val rx = x * ca + y * sa; val ry = -x * sa + y * ca
                    val streak = noise(rx / (gs * 10f * len), ry / (gs * 1.3f), 9)
                    val tooth = fine * 0.55f + streak * 0.45f
                    val cover = cl((chalk * 1.15f - tooth * 0.9f + 0.1f) * 3.5f)
                    val pc = mixRgb(sat(s, 0.85f), WHITE, dust)
                    dst[i] = mixRgb(withA(pap, al), pc, cover)
                }
            }
        },
        colors = listOf(col("paper", "Paper", 0xFF4A4458)),
    )

    // 3 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.WATERCOLOR_BLOOM, "Watercolor bloom", S,
        "Pigment pools at the edges of color regions, with wet blooms spreading inside (Flow: the wash drifts).",
        listOf(amount("Pigment", 0.7f), f("bloom", "Wet blooms", 0f, 1f, 0.5f), f("wobble", "Edge wobble", 0f, 1f, 0.4f), of("size", "Bloom size", 4f, 0.3f), speed("Flow / loop", 0, 4, 1), seed()),
        pass {
            val wob = p("wobble") * 0.02f * u; val bl = p("bloom"); val gs = max(2f, u * 0.08f * p("size")); val pap = col("paper"); val spd = sp; val pig = amt
            PassFn { src, dst ->
                val L = Px.blur(Px.lums(src), w, h, max(1, (u * 0.004f).toInt()))
                val E = Px.edges(L, w, h)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val ox = (loopNoise(x / gs, y / gs, spd, 1.2f, 0) - 0.5f) * 2f * wob
                    val oy = (loopNoise(x / gs, y / gs, spd, 1.2f, 1) - 0.5f) * 2f * wob
                    val s = sample(src, x + 0.5f + ox, y + 0.5f + oy); val al = A(s); if (al == 0) continue
                    val edge = cl(E[i] * 1.6f)
                    val c = mixRgb(s, pap, 0.12f + 0.3f * (1f - pig))
                    val b = loopNoise(x / (gs * 0.8f), y / (gs * 0.8f), spd, 1f, 5)
                    val bk = sm(0.45f, 0.6f, b) * bl
                    val rim = cl(1f - abs(b - 0.55f) * 25f) * bl
                    val cc = mixRgb(c, pap, bk * 0.35f)
                    val k = (1f - edge * pig * 0.5f) * (1f - rim * 0.22f * pig) * (0.97f + 0.06f * hash(x, y, 3))
                    dst[i] = rgb(al, rf(cc) * k, gf(cc) * k, bf(cc) * k)
                }
            }
        },
        colors = listOf(col("paper", "Paper", 0xFFFFFFFF)),
    )

    // 4 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.GOUACHE_FLAT, "Gouache flat", S,
        "Opaque flat color fields with slight brush ridges.",
        listOf(n("levels", "Color steps", 2, 10, 5, TrackHint.PLAIN), f("ridges", "Brush ridges", 0f, 1f, 0.4f), ang(def = 20f), of("brush", "Brush size", 6f, 0.3f), of("satur", "Color strength", 2f), seed()),
        pass {
            val lv = i("levels"); val ridge = p("ridges"); val a = degRad(p("angle")); val ca = cos(a); val sa = sin(a); val gs = max(1f, u * 0.005f * p("brush")); val st = p("satur")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s0 = src[i]; val al = A(s0); if (al == 0) continue
                    val s = if (st == 1f) s0 else sat(s0, st)
                    val rx = x * ca + y * sa; val ry = -x * sa + y * ca
                    val lt = (noise(rx / (gs * 14f), ry / (gs * 0.9f), 3) - 0.5f) * ridge * 0.2f
                    dst[i] = rgb(al, q1(rf(s), lv) + lt, q1(gf(s), lv) + lt, q1(bf(s), lv) + lt)
                }
            }
        },
    )

    // 5 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.ACRYLIC_IMPASTO, "Acrylic impasto", S,
        "Thick directional paint with visible ridge highlights.",
        listOf(amount("Thickness", 0.6f), f("brush", "Brush size", 0.1f, 1f, 0.4f), ang("angle", "Brush angle", 25f), ang("light", "Light angle", -60f), of("length", "Stroke length", 4f, 0.2f), of("gloss", "Gloss", 5f), seed()),
        pass {
            val depth = 6f + amt * 40f; val bs = max(1.5f, u * (0.004f + 0.012f * p("brush"))); val lightDeg = p("light")
            val a = degRad(p("angle")); val ca = cos(a); val sa = sin(a); val len = p("length"); val gloss = p("gloss")
            PassFn { src, dst ->
                val L = Px.blur(Px.lums(src), w, h, max(1, (u * 0.002f).toInt()))
                val H = FloatArray(w * h)
                for (y in 0 until h) for (x in 0 until w) {
                    val rx = x * ca + y * sa; val ry = -x * sa + y * ca
                    H[y * w + x] = L[y * w + x] * 0.35f + noise(rx / (bs * 9f * len), ry / (bs * 0.9f), 3) * 0.45f + noise(rx / (bs * 3f * len), ry / (bs * 0.5f), 8) * 0.2f
                }
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val nv = normal(H, x, y, depth)
                    val df = diffuse(nv, lightDeg)
                    val sp0 = specular(nv, lightDeg, 22f) * 0.3f * amt * gloss
                    val k = 0.45f + 0.8f * df
                    dst[i] = rgb(al, rf(s) * k + sp0, gf(s) * k + sp0, bf(s) * k + sp0)
                }
            }
        },
    )

    // 6 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.PALETTE_KNIFE, "Palette knife", S,
        "Broad flat smears of color with sharp scraped edges.",
        listOf(amount("Scrape", 0.6f), f("size", "Smear length", 0f, 1f, 0.5f), f("band", "Stroke width", 0f, 1f, 0.5f), ang(def = -20f), of("vary", "Color variation", 6f), f("bare", "Bare patches", 0f, 1f, 0f), seed()),
        pass {
            val a = degRad(p("angle")); val ca = cos(a); val sa = sin(a)
            val bw = max(3f, u * (0.015f + 0.06f * p("band"))); val sl = max(6f, u * (0.05f + 0.25f * p("size"))); val sc = amt; val vary = p("vary"); val bare = p("bare")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s0 = src[i]; val al = A(s0); if (al == 0) continue
                    val rx = x * ca + y * sa; val ry = -x * sa + y * ca
                    val band = floor(ry / bw).toInt(); val ho = hash(band, 1, 3)
                    val q = rx / sl + ho; val seg = floor(q).toInt(); val fq = q - seg
                    if (bare > 0f && hash(seg, band, 11) < bare) { dst[i] = s0; continue }
                    val cxr = (seg + 0.5f - ho) * sl; val cyr = (band + 0.5f) * bw
                    val sx = cxr * ca - cyr * sa; val sy = cxr * sa + cyr * ca
                    var cc = sample(src, sx, sy); if (A(cc) < 128) cc = s0
                    val v = 1f + (hash(seg, band, 7) - 0.5f) * 0.18f * vary
                    val fb = ry / bw - band
                    val rg = (1f - sm(0f, 0.06f, fq)) * 0.25f * sc - sm(0.94f, 1f, fq) * 0.2f * sc - sm(0.92f, 1f, fb) * 0.12f * sc
                    dst[i] = rgb(al, rf(cc) * v + rg, gf(cc) * v + rg, bf(cc) * v + rg)
                }
            }
        },
    )

    // 7 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.PEN_INK_STIPPLE, "Pen and ink stipple", S,
        "Dense black dots building up tone, with fine linework (Redraws: the dots are placed again).",
        listOf(amount("Density", 0.7f), f("dot", "Dot size", 0f, 1f, 0.5f), f("lines", "Linework", 0f, 1f, 0.5f), ch("shape", "Dots", 0, "Round", "Square", "Diamond"), own(), speed("Redraws / loop", 0, 12, 0), seed()),
        pass {
            val cs = max(3f, u * (0.007f + 0.016f * p("dot"))); val maxR = cs * 0.62f
            val dens = amt * 1.5f + 0.2f; val lines = p("lines"); val k = kStep()
            val ink = col("ink"); val pap = col("paper"); val shape = i("shape"); val own = i("own") == 1
            PassFn { src, dst ->
                val L = Px.blur(Px.lums(src), w, h, 1)
                val E = Px.edges(L, w, h)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val al = A(src[i]); if (al == 0) continue
                    val ix = floor(x / cs).toInt(); val iy = floor(y / cs).toInt()
                    var inkv = 0f
                    for (j in -1..1) for (mx in -1..1) {
                        val ax = ix + mx; val ay = iy + j
                        val px = (ax + 0.5f + (hash(ax, ay, k * 3 + 1) - 0.5f) * 0.6f) * cs
                        val py = (ay + 0.5f + (hash(ax, ay, k * 3 + 2) - 0.5f) * 0.6f) * cs
                        val d = cl((1f - lAt(L, px.toInt(), py.toInt())) * dens)
                        val r = maxR * sqrt(d)
                        val dx = x + 0.5f - px; val dy = y + 0.5f - py
                        val away = when (shape) { 1 -> max(abs(dx), abs(dy)) * 1.13f; 2 -> (abs(dx) + abs(dy)) * 0.8f; else -> sqrt(dx * dx + dy * dy) }
                        inkv = max(inkv, cl(r - away + 0.5f))
                    }
                    inkv = max(inkv, cl(E[i] * 2f - 0.3f) * lines)
                    dst[i] = inkMix(pap, if (own) src[i] else ink, inkv, al)
                }
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF0E0E12), col("paper", "Paper", 0xFFF6F2E6)),
    )

    // 8 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.BALLPOINT_SCRIBBLE, "Ballpoint scribble", S,
        "Blue ballpoint hatching that follows the brightness, darker areas getting more crossing layers.",
        listOf(amount("Density", 0.6f), f("spacing", "Line spacing", 0f, 1f, 0.4f), ang(def = 40f), f("wobble", "Wobble", 0f, 1f, 0.5f), of("thick", "Pen width", 3f, 0.3f), n("layers", "Crossing layers", 1, 3, 3, TrackHint.PLAIN), own(), speed("Redraws / loop", 0, 12, 0), seed()),
        pass {
            val lp = max(2.5f, u * (0.008f + 0.02f * p("spacing"))); val lw = lp * 0.4f * p("thick"); val wob = p("wobble"); val k = kStep()
            val a0 = degRad(p("angle"))
            val cA = floatArrayOf(cos(a0), cos(a0 + 1.0472f), cos(a0 - 1.0472f)); val sA = floatArrayOf(sin(a0), sin(a0 + 1.0472f), sin(a0 - 1.0472f))
            val pen = col("ink"); val pap = col("paper"); val dn = amt; val layers = i("layers").coerceIn(1, 3); val own = i("own") == 1
            PassFn { src, dst ->
                val L = Px.blur(Px.lums(src), w, h, max(1, (u * 0.002f).toInt()))
                val E = Px.edges(L, w, h)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val al = A(src[i]); if (al == 0) continue
                    val dark = cl((1f - L[i]) * (0.6f + dn))
                    var ink = 0f
                    for (l in 0 until layers) {
                        val thr = 0.15f + 0.28f * l
                        if (dark < thr) break
                        val rx = x * cA[l] + y * sA[l]; val ry = -x * sA[l] + y * cA[l]
                        val off = (noise(ry / (u * 0.05f), l * 7.3f, k * 11 + l) - 0.5f) * lp * wob * 1.5f
                        val v = abs(fr((rx + off) / lp) - 0.5f) * lp
                        val wd = lw * (0.6f + (dark - thr) * 1.5f)
                        ink = max(ink, cl(wd * 0.5f - v + 0.5f))
                    }
                    ink = max(ink, cl(E[i] * 1.2f - 0.15f) * 0.8f)
                    ink *= 0.82f + 0.18f * hash(x / 3, y / 3, k)
                    dst[i] = inkMix(pap, if (own) src[i] else pen, ink, al)
                }
            }
        },
        colors = listOf(col("ink", "Ballpoint", 0xFF1B3FAE), col("paper", "Paper", 0xFFF8F6EE)),
    )

    // 9 ------------------------------------------------------------------------------------------------
    fx(
        EffectType.MARKER_BLEED, "Marker bleed", S,
        "Fat marker fills with overlap streaks and edges that soak darker.",
        listOf(n("levels", "Color steps", 2, 8, 4, TrackHint.PLAIN), f("bleed", "Bleed", 0f, 1f, 0.5f), f("streak", "Overlap streaks", 0f, 1f, 0.5f), ang(def = 0f), of("wide", "Streak width", 6f, 0.3f), of("edge", "Dark edges"), seed()),
        pass {
            val lv = i("levels"); val bo = u * 0.006f * p("bleed"); val ro = max(1f, u * 0.003f)
            val stk = p("streak"); val a = degRad(p("angle")); val ca = cos(a); val sa = sin(a); val ns = max(2f, u * 0.02f); val wide = u * 0.007f * p("wide"); val edge = 0.18f * p("edge")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val ox = (noise(x / ns, y / ns, 1) - 0.5f) * 2f * bo; val oy = (noise(x / ns + 9f, y / ns, 2) - 0.5f) * 2f * bo
                    val s = sample(src, x + 0.5f + ox, y + 0.5f + oy); val al = A(s); if (al < 8) continue
                    val c0 = quantC(sat(s, 1.35f), lv)
                    val c1 = quantC(sat(sample(src, x + 0.5f + ox + ro, y + 0.5f + oy), 1.35f), lv)
                    val c2 = quantC(sat(sample(src, x + 0.5f + ox, y + 0.5f + oy + ro), 1.35f), lv)
                    val rx = x * ca + y * sa; val ry = -x * sa + y * ca
                    val st = noise(rx / (u * 0.2f), ry / wide, 4)
                    var k = 1f - cl((st - 0.6f) * 3f) * stk * 0.22f
                    if (c0 != c1 || c0 != c2) k -= edge
                    dst[i] = rgb(al, rf(c0) * k, gf(c0) * k, bf(c0) * k)
                }
            }
        },
    )

    // 10 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.CRAYON_WAX, "Crayon wax", S,
        "Waxy rough color with the paper showing through (Redraws: the grain is laid again).",
        listOf(amount("Wax", 0.7f), f("grain", "Paper grain", 0f, 1f, 0.6f), ang(def = 35f), of("size", "Grain size", 6f, 0.3f), of("length", "Stroke length", 5f, 0.2f), speed("Redraws / loop", 0, 12, 0), seed()),
        pass {
            val d0 = 0.4f + 0.5f * amt; val gr = p("grain"); val a = degRad(p("angle")); val ca = cos(a); val sa = sin(a)
            val gs = max(1f, u * 0.004f * p("size")); val len = p("length"); val k = kStep(); val pap = col("paper")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val rx = x * ca + y * sa; val ry = -x * sa + y * ca
                    val tooth = noise(rx / (gs * 12f * len), ry / (gs * 1f), 4 + k) * 0.55f + hash((x / gs).toInt(), (y / gs).toInt(), k) * 0.45f
                    val cover = cl((d0 - tooth * gr) * 3f)
                    val cc = sat(s, 1.2f)
                    val v = 0.93f + 0.1f * tooth
                    val col0 = rgb(al, rf(cc) * v, gf(cc) * v, bf(cc) * v)
                    dst[i] = mixRgb(withA(pap, al), col0, cover)
                }
            }
        },
        colors = listOf(col("paper", "Paper", 0xFFF3EEE0)),
    )

    // 11 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.SPRAY_PAINT_FADE, "Spray paint fade", S,
        "Soft-edged spray color with drips and overspray dots (Drips: the drips run and retract).",
        listOf(f("soft", "Spray softness", 0f, 1f, 0.5f), f("drip", "Drips", 0f, 1f, 0.4f), f("dots", "Overspray", 0f, 1f, 0.5f), speed("Drips / loop", 0, 4, 1), ang("angle", "Drips run", 0f), of("wide", "Drip width", 6f, 0.4f), of("size", "Dot size", 8f, 0.5f), seed()),
        pass {
            val rr = max(1.5f, u * (0.004f + 0.03f * p("soft")))
            val dl = u * 0.15f * p("drip") * (0.4f + 0.6f * pulse()); val dots = p("dots")
            val dw = max(3f, u * 0.014f * p("wide")); val ds = max(1.5f, u * 0.004f * p("size"))
            // the way the drips run: (−dsa, dca), down at 0°
            val da0 = degRad(p("angle")); val dca = cos(da0); val dsa = sin(da0)
            val ox = floatArrayOf(rr, -rr, 0f, 0f, rr * 0.7f, -rr * 0.7f, rr * 0.7f, -rr * 0.7f, 0f)
            val oy = floatArrayOf(0f, 0f, rr, -rr, rr * 0.7f, rr * 0.7f, -rr * 0.7f, -rr * 0.7f, 0f)
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    var sa = 0f; var sr = 0f; var sg = 0f; var sb = 0f
                    for (q in 0 until 9) {
                        val s = sample(src, x + 0.5f + ox[q], y + 0.5f + oy[q]); val al = A(s).toFloat()
                        sa += al; sr += R(s) * al; sg += G(s) * al; sb += B(s) * al
                    }
                    var aOut = cl(sa / (9f * 255f)); var cr = 0f; var cg = 0f; var cb = 0f
                    if (sa > 0.5f) { cr = sr / sa; cg = sg / sa; cb = sb / sa }
                    // drips running out of the shape, in a few columns
                    if (dl > 1f) {
                        val across = (x * dca + y * dsa) / dw; val colI = floor(across).toInt(); val hd = hash(colI, 5, 1)
                        if (hd > 0.6f) {
                            val ln = (hd - 0.6f) / 0.4f * dl
                            val inBand = abs(fr(across) - 0.5f)
                            for (kk in 1..4) {
                                val ss = sample(src, x + 0.5f + ln * kk / 4f * dsa, y + 0.5f - ln * kk / 4f * dca)
                                if (A(ss) >= 128 && inBand < 0.2f * (1f - (kk - 1) * 0.2f)) {
                                    val da = 1f - (kk - 1) * 0.05f
                                    if (da > aOut) { aOut = da; cr = R(ss).toFloat(); cg = G(ss).toFloat(); cb = B(ss).toFloat() }
                                    break
                                }
                            }
                        }
                    }
                    // overspray speckles around the soft edge
                    val sa1 = sa / (9f * 255f)
                    if (dots > 0f && sa1 > 0.01f && sa1 < 0.6f) {
                        if (hash((x / ds).toInt(), (y / ds).toInt(), 9) < dots * 0.12f * sm(0.01f, 0.3f, sa1) && 0.7f > aOut) {
                            aOut = 0.7f; if (sa > 0.5f) { cr = sr / sa; cg = sg / sa; cb = sb / sa }
                        }
                    }
                    if (aOut <= 0.004f) continue
                    dst[i] = rgb((aOut * 255f + 0.5f).toInt(), cr / 255f, cg / 255f, cb / 255f)
                }
            }
        },
    )

    // 12 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.LINOCUT_PRINT, "Linocut print", S,
        "Two-tone carved relief shapes with rough edges, gouge lines and worn ink.",
        listOf(f("level", "Carve level", 0f, 1f, 0.5f), f("rough", "Roughness", 0f, 1f, 0.5f), f("wear", "Ink wear", 0f, 1f, 0.3f), ang(def = 30f), of("carve", "Gouge lines", 2f), of("spacing", "Gouge spacing", 5f, 0.4f), b("invert", "Swap ink and paper", false), seed()),
        pass {
            val lev = p("level"); val rough = p("rough"); val wear = p("wear"); val gs = max(2f, u * 0.012f)
            val a = degRad(p("angle")); val ca = cos(a); val sa = sin(a); val lp = max(3f, u * 0.014f * p("spacing")); val carve = 0.6f * p("carve"); val inv = i("invert") == 1
            val ink = col("ink"); val pap = col("paper")
            PassFn { src, dst ->
                val L = Px.blur(Px.lums(src), w, h, max(1, (u * 0.005f).toInt()))
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val al = A(src[i]); if (al == 0) continue
                    val v = L[i] + (fbm(x / gs, y / gs, 1) - 0.5f) * rough * 0.6f
                    val d = if (inv) v - lev else lev - v
                    var inkv = cl(d * 30f)
                    if (d > 0f && d < 0.3f) {
                        val rx = x * ca + y * sa
                        val line = abs(fr(rx / lp) - 0.5f) * 2f
                        if (line < (0.3f - d) / 0.3f * carve) inkv = 0f
                    }
                    if (hash((x / (gs * 0.3f)).toInt(), (y / (gs * 0.3f)).toInt(), 6) > 1f - wear * 0.1f) inkv = 0f
                    dst[i] = inkMix(pap, ink, inkv, al)
                }
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF0B0B0E), col("paper", "Paper", 0xFFF2EBDA)),
    )

    // 13 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.ETCHING_PLATE, "Etching plate", S,
        "Fine cross-hatched engraved lines in dark ink on cream, bending with the tones.",
        listOf(amount("Ink", 0.7f), f("spacing", "Line spacing", 0f, 1f, 0.3f), f("bend", "Line bend", 0f, 1f, 0.5f), ang(def = 35f), of("thick", "Line thickness", 3f, 0.3f), n("layers", "Crossing layers", 1, 3, 3, TrackHint.PLAIN), seed()),
        pass {
            val lp = max(2f, u * (0.005f + 0.014f * p("spacing"))); val bend = p("bend"); val a0 = degRad(p("angle")); val dn = amt; val thick = p("thick"); val layers = i("layers").coerceIn(1, 3)
            val cA = floatArrayOf(cos(a0), cos(a0 + 1.5708f), cos(a0 + 0.7854f)); val sA = floatArrayOf(sin(a0), sin(a0 + 1.5708f), sin(a0 + 0.7854f))
            val ink = col("ink"); val pap = col("paper")
            PassFn { src, dst ->
                val L = Px.blur(Px.lums(src), w, h, max(1, (u * 0.002f).toInt()))
                val E = Px.edges(L, w, h)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val al = A(src[i]); if (al == 0) continue
                    val tone = cl((1f - L[i]) * (0.7f + dn * 0.8f))
                    var inkv = 0f
                    for (l in 0 until layers) {
                        val thr = 0.12f + 0.3f * l
                        if (tone < thr) break
                        val rx = x * cA[l] + y * sA[l]; val ry = -x * sA[l] + y * cA[l]
                        val coord = rx + (L[i] - 0.5f) * lp * bend * 4f + sin(ry / (u * 0.04f)) * lp * 0.4f * bend
                        val v = abs(fr(coord / lp) - 0.5f) * lp
                        val wd = lp * (0.15f + 0.5f * cl((tone - thr) / (1f - thr))) * thick
                        inkv = max(inkv, cl(wd * 0.5f - v + 0.5f))
                    }
                    inkv = max(inkv, cl(E[i] * 1.5f - 0.2f))
                    dst[i] = inkMix(pap, ink, inkv, al)
                }
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF1E1812), col("paper", "Paper", 0xFFF1E8D2)),
    )

    // 14 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.UKIYOE_PRINT, "Ukiyo-e print", S,
        "Flat color areas, bold outlines and a muted woodblock palette with wood grain and a slight misprint.",
        listOf(n("levels", "Color steps", 2, 7, 4, TrackHint.PLAIN), f("outline", "Outline", 0f, 1f, 0.6f), f("muted", "Muted palette", 0f, 1f, 0.6f), f("shift", "Misregistration", 0f, 1f, 0.3f), of("grain", "Wood grain", 6f), f("bokashi", "Shade from the top", 0f, 1f, 0f), seed()),
        pass {
            val lv = i("levels"); val outl = p("outline"); val mu = p("muted"); val sh = p("shift") * u * 0.004f
            val ink = col("outline"); val pap = col("paper"); val rr = max(1, (u * (0.001f + 0.003f * outl)).toInt())
            val gr = p("grain"); val bok = p("bokashi"); val deep = col("deep")
            val bt = bounds.top; val bh = bounds.height().coerceAtLeast(1f)
            PassFn { src, dst ->
                val L = Px.blur(Px.lums(src), w, h, rr)
                val E = Px.edges(L, w, h)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s0 = src[i]; if (A(s0) == 0) continue
                    val s = sample(src, x + 0.5f - sh, y + 0.5f + sh * 0.5f); val al = max(A(s0), A(s))
                    val base = quantC(sat(if (A(s) > 0) s else s0, 1f - mu * 0.35f), lv)
                    val grain = (noise(x / (u * 0.2f), y / (u * 0.004f), 2) - 0.5f) * 0.1f * gr
                    var c = mixRgb(base, pap, mu * 0.3f)
                    if (bok > 0f) c = mixRgb(c, deep, bok * (1f - sm(0f, 0.6f, (y - bt) / bh)))
                    val cc = rgb(al, rf(c) + grain, gf(c) + grain, bf(c) + grain)
                    val o = cl(E[i] * 3f - 0.4f) * min(1f, outl * 1.4f)
                    dst[i] = mixRgb(cc, ink, o)
                }
            }
        },
        colors = listOf(col("outline", "Outline", 0xFF1D2433), col("paper", "Paper", 0xFFEFE2C4), col("deep", "Top shade", 0xFF24477A)),
    )

    // 15 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.FRESCO_PLASTER, "Fresco plaster", S,
        "Faded pigments on cracked, mottled plaster with chipped patches.",
        listOf(amount("Fade", 0.6f), f("cracks", "Cracks", 0f, 1f, 0.5f), f("scale", "Crack scale", 0f, 1f, 0.4f), f("chips", "Chips", 0f, 1f, 0.3f), of("crackW", "Crack width", 10f), of("mottle", "Mottling", 5f), seed()),
        pass {
            val fd = amt; val cr = p("cracks"); val cs = max(6f, u * (0.05f + 0.2f * p("scale"))); val chips = p("chips")
            val pl = col("plaster"); val cw = max(1.2f, u * 0.0025f * p("crackW")); val mo = p("mottle")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val mott = fbm(x / (u * 0.05f), y / (u * 0.05f), 2)
                    var c = mixRgb(sat(s, 0.75f), pl, cl(fd * 0.55f + (mott - 0.5f) * 0.3f * fd * mo))
                    val wx = x + (noise(x / (u * 0.04f), y / (u * 0.04f), 4) - 0.5f) * cs * 0.4f
                    val wy = y + (noise(x / (u * 0.04f) + 5f, y / (u * 0.04f), 5) - 0.5f) * cs * 0.4f
                    val gap = vor(wx, wy, cs, 3)[1] * cs
                    val crack = cl(1f - gap / cw) * cr
                    val chipM = sm(0.72f - chips * 0.25f, 0.76f - chips * 0.25f, fbm(x / (u * 0.09f), y / (u * 0.09f), 8)) * (if (chips > 0.01f) 1f else 0f)
                    c = mixRgb(c, pl, chipM * 0.85f)
                    val k = 1f - crack * 0.6f
                    dst[i] = rgb(al, rf(c) * k, gf(c) * k, bf(c) * k)
                }
            }
        },
        colors = listOf(col("plaster", "Plaster", 0xFFD8C7A8)),
    )

    // 16 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.MOSAIC_TESSERAE, "Mosaic tesserae", S,
        "Irregular colored stone tiles with gaps and grout.",
        listOf(f("size", "Tile size", 0f, 1f, 0.4f), f("grout", "Grout", 0f, 1f, 0.4f), f("vary", "Tile variation", 0f, 1f, 0.5f), f("regular", "In rows", 0f, 1f, 0f), of("bulge", "Bulge", 6f), seed()),
        pass {
            val ts = max(5f, u * (0.015f + 0.07f * p("size"))); val gw = (0.5f + 3f * p("grout")) * max(1f, ts * 0.04f); val vary = p("vary")
            val gc = col("grout"); val reg = p("regular"); val bulge = p("bulge")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s0 = src[i]; val al = A(s0); if (al == 0) continue
                    val gx = (x - orgX) / ts; val gy = (y - orgY) / ts; val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
                    var f1 = 9f; var f2 = 9f; var bpx = 0f; var bpy = 0f; var bid = 0f
                    for (j in -1..1) for (k in -1..1) {
                        val ax = ix + k; val ay = iy + j
                        val h1 = 0.7f * hash(ax, ay, 1); val h2 = 0.7f * hash(ax, ay, 2)
                        val px = ax + 0.15f + h1 + reg * (0.35f - h1); val py = ay + 0.15f + h2 + reg * (0.35f - h2)
                        val d = sqrt((gx - px) * (gx - px) + (gy - py) * (gy - py))
                        if (d < f1) { f2 = f1; f1 = d; bpx = px; bpy = py; bid = hash(ax, ay, 5) } else if (d < f2) f2 = d
                    }
                    val gap = (f2 - f1) * ts
                    var tc = sample(src, bpx * ts + orgX, bpy * ts + orgY); if (A(tc) < 128) tc = s0
                    val tone = 1f + (bid - 0.5f) * 0.3f * vary + (1f - f1 * 1.2f) * 0.08f * bulge
                    val tile = rgb(al, rf(tc) * tone, gf(tc) * tone, bf(tc) * tone)
                    dst[i] = mixRgb(withA(gc, al), tile, sm(gw * 0.5f, gw, gap))
                }
            }
        },
        colors = listOf(col("grout", "Grout", 0xFF3B3630)),
    )

    // 17 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.PIXEL_STAIN, "Pixel stain", S,
        "Color soaks into a coarse pixel grid like dye in cloth, over a faint weave.",
        listOf(f("size", "Cell size", 0f, 1f, 0.4f), f("bleed", "Dye bleed", 0f, 1f, 0.5f), f("weave", "Cloth weave", 0f, 1f, 0.5f), of("thread", "Weave size", 6f, 0.5f), f("wash", "Washed out", 0f, 1f, 0f), seed()),
        pass {
            val csI = max(3, (u * (0.012f + 0.06f * p("size"))).toInt()); val bleed = p("bleed"); val weave = p("weave")
            val bw = 0.05f + 0.45f * bleed; val th = max(1f, csI / 3f * p("thread")); val wash = p("wash"); val cloth = col("cloth")
            PassFn { src, dst ->
                val cw = ceil(w / csI.toFloat()).toInt().coerceAtLeast(1); val ch = ceil(h / csI.toFloat()).toInt().coerceAtLeast(1)
                val cells = IntArray(cw * ch) { blockAvg(src, (it % cw) * csI, (it / cw) * csI, csI) }
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val gx = (x + 0.5f) / csI - 0.5f; val gy = (y + 0.5f) / csI - 0.5f
                    val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
                    val nz = (noise(x / (csI * 0.7f), y / (csI * 0.7f), 2) - 0.5f) * bleed * 1.2f
                    val nz2 = (noise(x / (csI * 0.7f) + 7f, y / (csI * 0.7f), 3) - 0.5f) * bleed * 1.2f
                    val fx2 = sm(0.5f - bw, 0.5f + bw, cl(gx - ix + nz)); val fy2 = sm(0.5f - bw, 0.5f + bw, cl(gy - iy + nz2))
                    var sa = 0f; var sr = 0f; var sg = 0f; var sb = 0f
                    for (j in 0..1) for (k in 0..1) {
                        val cx0 = (ix + k).coerceIn(0, cw - 1); val cy0 = (iy + j).coerceIn(0, ch - 1)
                        val c = cells[cy0 * cw + cx0]
                        val wt = (if (k == 0) 1f - fx2 else fx2) * (if (j == 0) 1f - fy2 else fy2) * (A(c) / 255f)
                        sa += wt; sr += R(c) * wt; sg += G(c) * wt; sb += B(c) * wt
                    }
                    var rr = R(s).toFloat(); var gg = G(s).toFloat(); var bb = B(s).toFloat()
                    if (sa > 1e-4f) { rr = sr / sa; gg = sg / sa; bb = sb / sa }
                    if (wash > 0f) { rr = lerp(rr, R(cloth).toFloat(), wash); gg = lerp(gg, G(cloth).toFloat(), wash); bb = lerp(bb, B(cloth).toFloat(), wash) }
                    val wv = abs(fr(x / th) - 0.5f) + abs(fr(y / th) - 0.5f)
                    val k = 1.05f - weave * 0.2f * wv
                    dst[i] = rgb(al, rr / 255f * k, gg / 255f * k, bb / 255f * k)
                }
            }
        },
        colors = listOf(col("cloth", "Cloth", 0xFFF1EADA)),
    )

    // 18 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.PAINT_BY_NUMBERS, "Paint by numbers", S,
        "Flat color regions outlined, with small numerals printed in them.",
        listOf(n("levels", "Colors", 2, 6, 3, TrackHint.PLAIN), f("fill", "Painted", 0f, 1f, 0.7f), f("num", "Numerals", 0f, 1f, 0.6f), of("numSize", "Numeral size", 2f, 0.5f), of("thick", "Line thickness", 8f), seed()),
        pass {
            val lv = i("levels"); val fill = p("fill"); val cs = max(12f, u * (0.1f - 0.06f * p("num"))); val gp = max(1f, cs * 0.07f * p("numSize"))
            val o = max(1f, u * 0.0025f * p("thick")); val ink = col("ink"); val pap = col("paper"); val m = (lv - 1).coerceAtLeast(1).toFloat()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val al = A(src[i]); if (al == 0) continue
                    val id0 = regionId(src, x + 0.5f, y + 0.5f, lv)
                    if (id0 < 0) { dst[i] = withA(pap, al); continue }
                    val qb = id0 % lv; val qg = (id0 / lv) % lv; val qr = id0 / (lv * lv)
                    val qc = rgb(255, qr / m, qg / m, qb / m)
                    var c = mixRgb(withA(pap, al), withA(qc, al), fill * 0.85f)
                    var line = 0f
                    if (id0 != regionId(src, x + 0.5f + o, y + 0.5f, lv) || id0 != regionId(src, x + 0.5f, y + 0.5f + o, lv)) line = 1f
                    // a numeral at the middle of every cell
                    val ccx = (floor(x / cs) + 0.5f) * cs; val ccy = (floor(y / cs) + 0.5f) * cs
                    val gx = floor((x - ccx) / gp + 1.5f).toInt(); val gy = floor((y - ccy) / gp + 2.5f).toInt()
                    if (line == 0f && gx in 0..2 && gy in 0..4) {
                        val d = (id0 % 9) * 5 + gy
                        if (((DIGITS[d] shr (2 - gx)) and 1) == 1) {
                            val q = cs * 0.3f
                            if (regionId(src, ccx, ccy, lv) == id0 && regionId(src, ccx + q, ccy, lv) == id0 && regionId(src, ccx - q, ccy, lv) == id0 &&
                                regionId(src, ccx, ccy + q, lv) == id0 && regionId(src, ccx, ccy - q, lv) == id0) line = 0.85f
                        }
                    }
                    c = mixRgb(c, withA(ink, al), line)
                    dst[i] = c
                }
            }
        },
        colors = listOf(col("ink", "Line", 0xFF4A4A55), col("paper", "Paper", 0xFFFAF7EE)),
    )

    // 19 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.SKETCH_LAYERS, "Blueprint sketch layers", S,
        "Rough doubled construction lines first, then clean lines drawn on top, on blueprint paper (Redraws: sketched again).",
        listOf(f("rough", "Roughness", 0f, 1f, 0.5f), f("construct", "Construction lines", 0f, 1f, 0.7f), of("wave", "Wobble size", 5f, 0.3f), f("grid", "Blueprint grid", 0f, 1f, 0f), speed("Redraws / loop", 0, 8, 1), seed()),
        pass {
            val rough = p("rough"); val cons = p("construct"); val spd = sp; val ns = max(2f, u * 0.05f * p("wave")); val grid = p("grid"); val cell = max(6f, u * 0.06f)
            val bg = col("paper"); val rc = col("rough"); val cc = col("clean")
            val cleanAmt = if (spd == 0) 1f else sm(0.2f, 0.7f, pulse(spd))
            PassFn { src, dst ->
                val La = Px.lums(src, true)
                val L = Px.blur(La, w, h, max(1, (u * 0.003f).toInt()))
                val E = Px.edges(L, w, h)
                val Eb = Px.edges(Px.blur(La, w, h, max(2, (u * 0.012f).toInt())), w, h)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val al = A(src[i])
                    val dx = (loopNoise(x / ns, y / ns, spd, 1f, 1) - 0.5f) * u * 0.03f * rough
                    val dy = (loopNoise(x / ns, y / ns, spd, 1f, 2) - 0.5f) * u * 0.03f * rough
                    val v1 = lAt(Eb, (x + dx).toInt(), (y + dy).toInt()); val v2 = lAt(Eb, (x - dy).toInt(), (y + dx).toInt())
                    val rl = max(cl(v1 * 2.5f - 0.35f), cl(v2 * 2.5f - 0.35f)) * cons
                    val cl0 = cl(E[i] * 3f - 0.4f) * cleanAmt
                    val line = max(rl * 0.7f, cl0)
                    val a = if (al > 0) al else (line * 255f).toInt()
                    if (a == 0) continue
                    var c = withA(bg, a)
                    if (grid > 0f && (fr((x - orgX) / cell) * cell < 1f || fr((y - orgY) / cell) * cell < 1f)) c = mixRgb(c, rc, grid * 0.6f)
                    c = mixRgb(c, rc, rl * 0.7f)
                    c = mixRgb(c, cc, cl0)
                    dst[i] = c
                }
            }
        },
        colors = listOf(col("paper", "Paper", 0xFF1B4C9C), col("rough", "Rough lines", 0xFF7FB8F0), col("clean", "Clean lines", 0xFFFFFFFF)),
    )

    // 20 -----------------------------------------------------------------------------------------------
    fx(
        EffectType.CEL_SHADE_HARD, "Hard cel shade", S,
        "Exactly two tone steps with a thick ink outline.",
        listOf(f("thresh", "Shadow level", 0f, 1f, 0.5f), f("shadow", "Shadow depth", 0f, 1f, 0.4f), f("outline", "Outline", 0f, 1f, 0.6f), f("soft", "Soft step", 0f, 1f, 0f, TrackHint.SOFTNESS), f("shine", "Highlight", 0f, 1f, 0f), seed()),
        pass {
            val thr = p("thresh"); val sd = p("shadow"); val outl = p("outline"); val th = max(1.5f, u * (0.004f + 0.014f * outl)); val ink = col("ink")
            val soft = p("soft") * 0.3f; val shine = p("shine") * 0.7f; val high = thr + (1f - thr) * 0.6f
            PassFn { src, dst ->
                val L = Px.blur(Px.lums(src), w, h, max(1, (u * 0.002f).toInt()))
                val E = Px.edges(Px.blur(Px.lums(src, true), w, h, 1), w, h)
                val Dout = Px.distance(src, w, h, true, th * 1.5f + 2f)
                val Din = Px.distance(src, w, h, false, th * 1.5f + 2f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s)
                    if (al == 0) {
                        if (outl > 0.01f && Dout[i] < th) dst[i] = withA(ink, (255f * cl(th - Dout[i] + 0.5f)).toInt())
                        continue
                    }
                    val l = lum(s)
                    val sc = clampF(0.62f / max(l, 0.08f), 0.3f, 4f)
                    val k = if (soft > 0f) lerp(1f - sd * 0.8f, 1.12f, sm(thr - soft, thr + soft, L[i])) else if (L[i] >= thr) 1.12f else 1f - sd * 0.8f
                    var c = rgb(al, rf(s) * sc * k, gf(s) * sc * k, bf(s) * sc * k)
                    if (shine > 0f && L[i] >= high) c = mixRgb(c, WHITE, shine)
                    val o = max(cl(E[i] * 3f - 0.6f), if (Din[i] <= th * 0.8f) 1f else 0f) * min(1f, outl * 1.5f)
                    c = mixRgb(c, ink, o)
                    dst[i] = c
                }
            }
        },
        colors = listOf(col("ink", "Outline", 0xFF0B0B10)),
    )
}

private fun clampF(v: Float, lo: Float, hi: Float): Float = if (v < lo) lo else if (v > hi) hi else v
