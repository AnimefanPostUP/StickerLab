package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The fifteenth set (30): screen space lights (the Screen space tab, Lights page), all per-pixel passes
 * with a GPU port each ([GpuPasses15]).
 *
 * Each effect's per-frame settings are made once by its `Gx.qXxx()` (null = does nothing) into one
 * array of [Q15] floats, read by the CPU pass below and set as the port's `uniform float4 Q[24]`, so the
 * two run on the same numbers. Slot s of the array = floats 4s..4s+3 (Q[s].xyzw on the GPU); slots 0
 * and 1 are common ([q15]): the screen rect (left, top, width, height), then (shorter side, amount,
 * noise seed). Noise is [wn15] (sines only): the same pattern on the CPU and the GPU.
 */

private const val LEAF_SHADE = 0xFF8CA6D9.toInt()
private const val FROST = 0xFFC7E6FF.toInt()

/** Floats in a fifteenth-set settings array (24 float4 slots). */
const val Q15 = 96

private fun FloatArray.qx(s: Int) = this[s * 4]
private fun FloatArray.qy(s: Int) = this[s * 4 + 1]
private fun FloatArray.qz(s: Int) = this[s * 4 + 2]
private fun FloatArray.qw(s: Int) = this[s * 4 + 3]

private fun FloatArray.put(s: Int, a: Float, b: Float = 0f, c: Float = 0f, d: Float = 0f) {
    val i = s * 4; this[i] = a; this[i + 1] = b; this[i + 2] = c; this[i + 3] = d
}

/** An ARGB color as 0..1 r, g, b in slot [s] (and [d] in w). */
private fun FloatArray.putC(s: Int, col: Int, d: Float = 0f) =
    put(s, ((col shr 16) and 0xFF) / 255f, ((col shr 8) and 0xFF) / 255f, (col and 0xFF) / 255f, d)

/** [l] += the color in slot [s] times [k]. */
private fun FloatArray.acc(l: FloatArray, s: Int, k: Float) {
    l[0] += this[s * 4] * k; l[1] += this[s * 4 + 1] * k; l[2] += this[s * 4 + 2] * k
}

/** The common slots: the screen rect, the shorter side, the amount and the noise seed. */
private fun Gx.q15(): FloatArray {
    val r = scr(); val q = FloatArray(Q15)
    val rw = max(1f, r.width()); val rh = max(1f, r.height())
    q.put(0, r.left, r.top, rw, rh)
    q.put(1, min(rw, rh), amt, hash(0, 0, 977) * 40f)
    return q
}

// ---- per-pixel helpers (each has an AGSL twin in GpuPasses15.LIB) --------------------------------------

/** The straight color (0..1) of an ARGB pixel into [c]; all 0 where it is empty (as the GPU's `here`). */
private fun ld15(c: FloatArray, s: Int) {
    val a = s ushr 24
    if (a == 0) { c[0] = 0f; c[1] = 0f; c[2] = 0f; c[3] = 0f; return }
    c[0] = ((s shr 16) and 0xFF) / 255f; c[1] = ((s shr 8) and 0xFF) / 255f; c[2] = (s and 0xFF) / 255f; c[3] = a / 255f
}

private fun Gx.pk15(c: FloatArray): Int { val a = ink(c[3]); return if (a == 0) 0 else rgb(a, c[0], c[1], c[2]) }

/** A pass over every pixel: [f] changes the straight color c (r, g, b, a 0..1) of pixel (x, y). */
private inline fun Gx.px15(crossinline f: (c: FloatArray, x: Int, y: Int, src: IntArray) -> Unit) = PassFn { src, dst ->
    val c = FloatArray(4)
    for (i in src.indices) {
        val x = i % w; val y = i / w
        ld15(c, src[i]); f(c, x, y, src); dst[i] = pk15(c)
    }
}

/** Light on the picture: rgb times [r], [g], [b]. */
private fun lmul(c: FloatArray, r: Float, g: Float, b: Float) { c[0] *= r; c[1] *= g; c[2] *= b }

/** rgb times ([amb] + [l] × [k]). */
private fun lit15(c: FloatArray, amb: Float, l: FloatArray, k: Float) = lmul(c, amb + l[0] * k, amb + l[1] * k, amb + l[2] * k)

/** Light [r], [g], [b] added, also where it is empty (glow in the air). */
private fun lglow(c: FloatArray, r: Float, g: Float, b: Float) {
    val k = min(1f, max(r, max(g, b))); if (k <= 0.002f) return
    val a = max(c[3], k)
    c[0] = (c[0] * c[3] + r) / a; c[1] = (c[1] * c[3] + g) / a; c[2] = (c[2] * c[3] + b) / a; c[3] = a
}

private fun glow15(c: FloatArray, l: FloatArray, k: Float) = lglow(c, l[0] * k, l[1] * k, l[2] * k)

/** Color [r], [g], [b] painted over at opacity [k]. */
private fun lover(c: FloatArray, r: Float, g: Float, b: Float, k: Float) {
    if (k <= 0f) return
    val kk = min(1f, k); val oa = kk + c[3] * (1f - kk); if (oa <= 0f) return
    val f = kk / oa
    c[0] += (r - c[0]) * f; c[1] += (g - c[1]) * f; c[2] += (b - c[2]) * f; c[3] = oa
}

/** rgb moved toward [r], [g], [b] by [f], alpha kept. */
private fun lmix(c: FloatArray, r: Float, g: Float, b: Float, f: Float) { c[0] += (r - c[0]) * f; c[1] += (g - c[1]) * f; c[2] += (b - c[2]) * f }

/** Saturation times [k] (clamped, as the GPU's `sat`). */
private fun lsat(c: FloatArray, k: Float) {
    val l = 0.299f * c[0] + 0.587f * c[1] + 0.114f * c[2]
    for (j in 0..2) c[j] = (l + (c[j] - l) * k).coerceIn(0f, 1f)
}

/** Smooth noise 0..1 made of sines only (the same pattern on the GPU). */
private fun wn15(x: Float, y: Float, s: Float): Float =
    0.5f + 0.3f * sin(x * 1.13f + sin(y * 0.71f + s) * 1.7f + s * 2f) * cos(y * 0.93f + sin(x * 0.57f - s) * 1.5f) +
        0.2f * sin((x + y) * 0.61f + s * 3f + sin(x * 1.31f - y * 0.87f))

/** [wn15] with a finer octave. */
private fun wn15b(x: Float, y: Float, s: Float): Float = 0.65f * wn15(x, y, s) + 0.35f * wn15(x * 2.07f + 5.3f, y * 2.07f - 1.7f, s + 11f)

private fun hk15(v: Float): Float { val f = v - floor(v); return (abs(f * 6f - 3f) - 1f).coerceIn(0f, 1f) }

/** Hue, saturation, value to r, g, b in [o] (the GPU's `hsv2rgb`). */
private fun hsv15(hh: Float, s: Float, v: Float, o: FloatArray) {
    val vv = v.coerceIn(0f, 1f); val ss = s.coerceIn(0f, 1f)
    o[0] = vv * (1f + (hk15(hh + 1f) - 1f) * ss); o[1] = vv * (1f + (hk15(hh + 2f / 3f) - 1f) * ss); o[2] = vv * (1f + (hk15(hh + 1f / 3f) - 1f) * ss)
}

private val FIRE15 = arrayOf(floatArrayOf(0.6f, 0.05f, 0f), floatArrayOf(1f, 0.45f, 0.05f), floatArrayOf(1f, 0.85f, 0.3f), floatArrayOf(1f, 1f, 0.85f))

/** Stage pyro's "Flame color": the ramps in the order of the choice (fire, blue, green, purple). */
internal val FLAMES15 = arrayOf(
    FIRE15,
    arrayOf(floatArrayOf(0.02f, 0.05f, 0.55f), floatArrayOf(0.05f, 0.4f, 1f), floatArrayOf(0.35f, 0.8f, 1f), floatArrayOf(0.9f, 1f, 1f)),
    arrayOf(floatArrayOf(0f, 0.35f, 0.05f), floatArrayOf(0.15f, 0.85f, 0.1f), floatArrayOf(0.6f, 1f, 0.3f), floatArrayOf(0.93f, 1f, 0.85f)),
    arrayOf(floatArrayOf(0.3f, 0f, 0.45f), floatArrayOf(0.75f, 0.1f, 0.95f), floatArrayOf(1f, 0.5f, 0.95f), floatArrayOf(1f, 0.9f, 1f)),
)

/** A flame color for heat [v] 0..1 out of the four steps of the ramp in slots 20..23 of [q]. */
private fun fire15(v: Float, o: FloatArray, q: FloatArray) {
    val k: Int; val f: Float
    when { v < 0.33f -> { k = 0; f = v / 0.33f } v < 0.66f -> { k = 1; f = (v - 0.33f) / 0.33f } else -> { k = 2; f = (v - 0.66f) / 0.34f } }
    for (j in 0..2) o[j] = q[(20 + k) * 4 + j] + (q[(21 + k) * 4 + j] - q[(20 + k) * 4 + j]) * f
}

// ---- per-frame settings (shared with the GPU ports) -----------------------------------------------------

fun Gx.qFollowSpots(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val rl = q[0]; val rt = q[1]; val rw = q[2]; val rh = q[3]
    val nk = i("count").coerceIn(1, 4); val cc = col("color")
    q.put(2, nk.toFloat(), q[4] * (0.12f + 0.3f * p("size")), p("dark"))
    q.put(11, 1f - p("soft"), i("shape").toFloat())
    val rb = p("rainbow") > 0.5f
    for (k in 0 until nk) {
        q.put(3 + k, rl + rw * (0.5f + 0.38f * sin(TAU * (n * t + hash(k, 1)))), rt + rh * (0.55f + 0.25f * sin(TAU * (2 * n * t + hash(k, 2)))))
        q.putC(7 + k, if (rb) fromHsv(k / nk.toFloat() + hash(0, 3), 0.75f, 1f) else if (k % 2 == 0) cc else mixRgb(cc, 0xFFBFD8FF.toInt(), 0.5f))
    }
    return q
}

fun Gx.qConcertHaze(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val rl = q[0]; val rt = q[1]; val rw = q[2]; val rh = q[3]; val mn = q[4]
    val nb = i("count").coerceIn(1, 8); val rb = p("rainbow") > 0.5f
    q.put(2, nb.toFloat(), p("haze"), mn * 0.1f, hypot(rw, rh))
    val up = i("from") == 1
    q.put(3, 1.6f * cos(TAU * n * t), 1.6f * sin(TAU * n * t), if (up) rt + rh + mn * 0.05f else rt - mn * 0.05f, mn * 0.012f * (0.25f + 1.5f * p("width")))
    for (k in 0 until nb) {
        val a = PIF / 2f + 0.55f * sin(TAU * (n * t + hash(k, 1)))
        q.put(4 + k, rl + rw * (k + 0.5f) / nb, cos(a), if (up) -sin(a) else sin(a))
        q.putC(12 + k, if (rb) fromHsv(k / nb.toFloat() + hash(0, 3), 0.7f, 1f) else col("color"))
    }
    return q
}

fun Gx.qColorChase(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val a = Math.toRadians(p("angle").toDouble()).toFloat()
    q.put(2, i("bands").coerceAtLeast(1).toFloat(), cos(a), sin(a), n * t)
    q.put(3, q[0] + q[2] / 2f, q[1] + q[3] / 2f, i("pattern").toFloat(), i("colors").toFloat())
    q.putC(4, col("color")); q.putC(5, col("color2"))
    return q
}

fun Gx.qMovingHeads(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val rl = q[0]; val rt = q[1]; val rw = q[2]; val rh = q[3]; val mn = q[4]
    val nf = i("count").coerceIn(1, 8); val rb = p("rainbow") > 0.5f
    val floorUp = i("mount") == 1
    q.put(2, nf.toFloat(), p("dark"), mn * 0.09f * (0.25f + 1.5f * p("spot")), mn * 0.006f * (0.25f + 1.5f * p("width")))
    for (k in 0 until nf) {
        val ty = rt + rh * (0.78f + 0.14f * sin(TAU * (2 * n * t + hash(k, 2))))
        q.put(
            3 + k, rl + rw * (k + 0.5f) / nf, if (floorUp) rt + rh else rt,
            rl + rw * (0.5f + 0.45f * sin(TAU * (n * t + hash(k, 1)))), if (floorUp) rt + rt + rh - ty else ty,
        )
        q.putC(11 + k, if (rb) fromHsv(k / nf.toFloat() + hash(0, 3), 0.75f, 1f) else col("color"))
    }
    return q
}

fun Gx.qLedCurtain(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val cs = max(4f, q[4] * (0.025f + 0.04f * p("size")))
    q.put(2, cs, cs * 0.32f * (0.5f + p("dot")), i("pattern").toFloat(), n * t)
    q.put(5, i("shape").toFloat())
    q.put(3, p("rainbow"), q[0] + q[2] / 2f, q[1] + q[3] / 2f, fr(t))
    q.putC(4, col("color"))
    return q
}

fun Gx.qFootlights(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val nl = i("count").coerceIn(1, 12); val fl = p("flicker")
    q.put(2, nl.toFloat(), p("dark"), q[4] * 0.018f, q[2] / nl)
    q.putC(3, col("color"))
    val top = i("side") == 1
    q.put(16, if (top) -1f else 1f, if (top) q[1] else q[1] + q[3])
    for (k in 0 until nl) q.put(4 + k, if (sp == 0) 1f else 1f - fl * 0.5f * (0.5f + 0.5f * sin(TAU * (n * t * 3f + hash(k, 1)))))
    return q
}

fun Gx.qBlinders(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val nf = i("count").coerceIn(1, 4); val qq = fr(n * t)
    q.put(2, nf.toFloat(), exp(-qq * 5f) * (1f - sm(0.9f, 1f, qq)), q[4] * 0.11f * (0.5f + p("size")))
    q.putC(3, col("color"))
    val place = i("place")
    for (k in 0 until nf) {
        val along = q[0] + q[2] * (k + 0.5f) / nf
        when (place) {
            1 -> q.put(4 + k, along, q[1] + q[3] * 0.88f)
            // on both sides, taking turns
            2 -> q.put(4 + k, q[0] + q[2] * (if (k % 2 == 0) 0.1f else 0.9f), q[1] + q[3] * ((k / 2 + 0.5f) / ((nf + 1) / 2)))
            else -> q.put(4 + k, along, q[1] + q[3] * 0.12f)
        }
    }
    return q
}

fun Gx.qPyro(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val nj = i("count").coerceIn(1, 6); var glow = 0f
    for (k in 0 until nj) {
        val qk = fr(n * t + hash(k, 1)); val env = sm(0f, 0.04f, qk) * (1f - sm(0.18f, 0.4f, qk))
        glow += env
        q.put(4 + k, q[0] + q[2] * (k + 0.5f) / nj, env, qk * 12f)
    }
    q.put(2, nj.toFloat(), q[3] * (0.2f + 0.5f * p("size")), q[4] * 0.035f * (0.25f + 1.5f * p("width")), q[4] * 0.05f)
    val ramp = FLAMES15[i("flame").coerceIn(0, FLAMES15.size - 1)]
    for (j in 0..3) q.put(20 + j, ramp[j][0], ramp[j][1], ramp[j][2])
    q.put(3, min(1.5f, glow / max(1f, nj * 0.5f)), q[1] + q[3])
    return q
}

fun Gx.qDeskLamp(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val mn = q[4]
    val lx = q[0] + q[2] * (when (i("side")) { 0 -> 0.12f; 1 -> 0.88f; else -> 0.5f }); val ly = q[1] + q[3] * p("height")
    val a = atan2(cy - ly, cx - lx) + (if (sp == 0) 0f else 0.08f * sin(TAU * n * t))
    q.put(2, lx, ly, cos(a), sin(a))
    q.put(3, cos(0.25f + 0.35f * p("size")), p("dark"), mn * 0.6f, mn * 0.035f)
    q.putC(4, col("color"))
    return q
}

fun Gx.qFridge(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val qq = fr(n * t)
    val fl = if (p("hum") > 0.5f) 1f - 0.08f * (0.5f + 0.5f * sin(TAU * 40f * t)) else 1f
    q.put(2, i("side").toFloat(), sm(0f, 0.15f, qq) * (1f - sm(0.75f, 0.95f, qq)), p("dark"), fl)
    q.putC(3, col("color"))
    return q
}

fun Gx.qRingLight(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val tp = p("temp")
    q.put(2, q[0] + q[2] / 2f, q[1] + q[3] / 2f, hypot(q[2], q[3]) * 0.46f * (0.5f + p("radius")), q[4] * 0.07f * (0.25f + 1.5f * p("thick")))
    q.put(3, lerp(0.85f, 1f, tp), lerp(0.92f, 0.9f, tp), lerp(1f, 0.76f, tp), p("ring"))
    q.put(4, if (sp == 0) 1f else 0.8f + 0.2f * cos(TAU * n * t), i("shape").toFloat())
    return q
}

fun Gx.qBugZapper(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val mn = q[4]; var e = 0f
    for (k in 0 until i("zaps")) e = max(e, exp(-fr(t - hash(k, 1)) * 40f) * (0.6f + 0.4f * hash(k, 2)))
    q.put(2, q[0] + q[2] * p("x"), q[1] + q[3] * p("y"), mn * 0.16f, mn * 0.1f)
    q.put(3, p("dark"), e, mn * 0.35f)
    q.putC(4, col("color"))
    return q
}

fun Gx.qHeatLamp(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val mn = q[4]
    q.put(2, q[0] + q[2] * p("x"), q[1] + q[3] * 0.02f, mn * 0.55f * (0.5f + p("size")), p("shimmer") * mn * 0.008f)
    q.put(3, mn * 0.12f, TAU * n * t, p("dark"), mn * 0.05f)
    q.putC(4, col("color"))
    return q
}

fun Gx.qStudio(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val a = Math.toRadians(p("angle").toDouble()).toFloat() + (if (sp == 0) 0f else TAU * n * t)
    q.put(2, cos(a), sin(a), max(1.5f, u * (0.004f + 0.025f * p("size"))), p("rim"))
    q.putC(3, col("key")); q.putC(4, col("rimc"))
    q.put(5, bounds.centerX(), bounds.centerY(), max(1f, max(bounds.width(), bounds.height()) / 2f), p("fill"))
    val ra = a + Math.toRadians(p("rimTurn").toDouble()).toFloat()
    q.put(6, cos(ra), sin(ra))
    return q
}

fun Gx.qFluorescent(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val nt = i("count").coerceIn(1, 3); val fl = p("flicker"); val st = step(n * 6)
    val lvl = if (hash(st, 3) < fl * 0.6f) 0.12f + 0.35f * hash(st, 4) else 1f - 0.05f * fl * hash(st, 5)
    q.put(2, nt.toFloat(), q[1] + q[3] * p("height"), q[2] / nt * 0.32f * (0.25f + 1.5f * p("length")), lvl)
    q.put(3, p("dark"), max(1.5f, q[4] * 0.008f))
    q.putC(4, col("color"))
    return q
}

fun Gx.qAquarium(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15()
    q.put(2, i("side").toFloat(), q[4] * 0.09f, 1.4f * cos(TAU * n * t), 1.4f * sin(TAU * n * t))
    q.put(3, p("ripple"), p("dark"))
    q.putC(4, col("color"))
    return q
}

fun Gx.qLeafShadows(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val sw = p("sway")
    q.put(2, q[4] * (0.05f + 0.12f * p("size")), sw * 0.6f * cos(TAU * n * t), sw * 0.35f * sin(TAU * 2 * n * t))
    q.putC(3, col("color"))
    // the shade color as added is kept in exact parts
    if (col("shade") == LEAF_SHADE) q.put(4, 0.55f, 0.65f, 0.85f) else q.putC(4, col("shade"))
    q.put(5, if (p("soft") == 0.25f) 0.58f else 0.5f + 0.32f * p("soft"))
    return q
}

fun Gx.qTreeFlicker(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val a = Math.toRadians(p("angle").toDouble()).toFloat(); val nt = i("count").coerceAtLeast(1)
    q.put(2, cos(a), sin(a), hypot(q[2], q[3]) / 6f, nt * t)
    q.put(3, 0.2f + 0.5f * p("size"), nt.toFloat(), p("dark"), 0.22f * p("soft"))
    q.putC(4, col("color"))
    return q
}

fun Gx.qSunOnWater(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15()
    q.put(2, q[4] * (0.06f + 0.14f * p("size")), 1.3f * cos(TAU * n * t), 1.3f * sin(TAU * n * t))
    q.putC(3, col("color"), 0.5f + p("width"))
    return q
}

fun Gx.qCurtainGlow(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15()
    q.put(2, q[2] * (0.06f + 0.16f * p("size")), p("billow"), TAU * n * t, q[4] * 0.8f)
    q.put(3, q[0] + q[2] * p("x"), q[1] + q[3] * p("y"))
    q.putC(4, col("color"))
    return q
}

fun Gx.qNeonWindow(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val bz = step(n * 16)
    val lvl = if (hash(bz, 5) < p("flicker") * 0.35f) 0.25f + 0.3f * hash(bz, 6) else 1f
    q.put(2, q[0] + q[2] * p("x"), q[1] + q[3] * 0.18f, q[2] * 0.42f * (0.5f + p("size")), q[3] * 0.6f * (0.5f + p("size")))
    q.put(3, p("lean"), 0.03f, lvl)
    q.putC(4, if (step(n) % 2 == 0) col("color") else col("color2"))
    return q
}

fun Gx.qMorningMist(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val mn = q[4]
    q.put(2, mn * 0.18f, 2f * cos(TAU * n * t), sin(TAU * n * t), p("fog"))
    q.put(3, q[0] + q[2] * p("x"), q[1] + q[3] * p("y"), mn * 0.45f)
    q.putC(4, col("color")); q.putC(5, col("fogc"))
    return q
}

fun Gx.qStormLight(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); var e = 0f; var fx = q[0] + q[2] * 0.5f
    for (k in 0 until i("flashes")) {
        val ek = exp(-fr(t - hash(k, 1)) * 25f) * (0.7f + 0.3f * hash(k, 2))
        if (ek > e) { e = ek; fx = q[0] + q[2] * (0.15f + 0.7f * hash(k, 3)) }
    }
    q.put(2, q[4] * 0.14f, 1.8f * cos(TAU * n * t), 1.2f * sin(TAU * n * t), e)
    q.put(3, fx, q[1] + q[3] * 0.12f, p("clouds"))
    return q
}

fun Gx.qFlashbang(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val qq = fr(n * t)
    val e = (if (qq < 0.02f) 1f else exp(-(qq - 0.02f) * 4f)) * (1f - sm(0.85f, 1f, qq))
    q.put(2, e, sm(0.05f, 0.15f, qq) * (1f - sm(0.5f, 0.95f, qq)), q[4] * 0.035f, -q[4] * 0.02f)
    q.put(3, p("ghost"))
    q.putC(4, col("color"))
    return q
}

fun Gx.qShock(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val qq = fr(n * t); val ln = p("length") - 0.5f; val win = sm(0f, 0.03f, qq) * (1f - sm(0.45f + ln, 0.55f + ln, qq))
    val st = step(i("rate").coerceAtLeast(1) * n)
    q.put(2, win, if (st % 2 == 1 && win > 0.5f) 1f else 0f, hash(st, 7) * 20f, hash(st, 8) * 20f)
    q.putC(3, col("color"))
    q.put(4, q[0] + q[2] / 2f, q[1] + q[3] / 2f, q[4] * 0.04f * p("size"), 0.6f - 0.9f * p("reach"))
    return q
}

fun Gx.qPoisoned(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val pu = pulse(n)
    q.put(2, p("wobble") * q[4] * 0.012f * (0.7f + 0.3f * pu), q[4] * 0.25f * p("size"), TAU * n * t, pu)
    q.putC(3, col("color"))
    q.put(4, q[0] + q[2] / 2f, q[1] + q[3] / 2f, 0.45f - 0.8f * p("reach"), 1f - p("sat"))
    return q
}

fun Gx.qFreezing(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val qq = fr(n * t); val grow = sm(0f, 0.45f, qq) * (1f - sm(0.8f, 1f, qq))
    q.put(2, grow, grow * amt * 0.5f, q[4] * 0.08f)
    // the frost color as added is kept in exact parts
    if (col("color") == FROST) { q.put(3, 0.78f, 0.9f, 1f); q.put(5, 0.22f, 0.1f, 0f) } else {
        q.putC(3, col("color")); q.put(5, 1f - q.qx(3), 1f - q.qy(3), 1f - q.qz(3))
    }
    return q
}

fun Gx.qHealing(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val nc = i("count").coerceIn(1, 16)
    q.put(2, nc.toFloat(), q[4] * 0.012f * (0.25f + 1.5f * p("size")), pulse(n), n * t)
    q.putC(3, col("color"))
    q.put(4, q[0] + q[2] / 2f, q[1] + q[3] / 2f)
    for (k in 0 until nc) q.put(5 + k, hash(k, 1), hash(k, 2) - 0.5f)
    return q
}

fun Gx.qBeacon(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val rot = TAU * n * t; val s = max(0f, sin(rot)); val s2 = s * s
    q.put(2, q[0] + q[2] * p("x"), q[1] + q[3] * p("y"), rot, s2 * s2 * s2)
    q.put(3, p("dark"), q[4] * 0.035f, i("beams").toFloat())
    q.putC(4, col("color"))
    return q
}

fun Gx.qOverheat(): FloatArray? {
    if (amt <= 0f) return null
    val q = q15(); val qq = fr(n * t); val heat = sm(0f, 0.75f, qq) * (1f - sm(0.85f, 1f, qq))
    q.put(2, heat, p("shimmer") * q[4] * 0.01f * heat, q[4] * 0.18f * p("size"), TAU * n * t * 4f)
    q.putC(3, col("color"))
    q.put(4, q[0] + q[2] / 2f, q[1] + q[3] / 2f, if (heat > 0.6f && i("blinks") > 0) 0.5f + 0.5f * cos(TAU * n * t * i("blinks").toFloat()) else 0f, i("from").toFloat())
    return q
}

// ---- the effects ----------------------------------------------------------------------------------------

fun GenReg.fifteenthFx() {
    val L = EffectGroup.LIGHT

    // ---- party & stage ----
    fx(
        EffectType.FOLLOW_SPOTS, "Follow spots", L,
        "The stage goes dark and round follow spots chase each other across it, lighting up whatever they pass.",
        listOf(amount(def = 0.7f), n("count", "Spots", 1, 4, 2, TrackHint.PLAIN), size("Spot size", 0.4f), f("dark", "Darkness", 0f, 1f, 0.6f), speed("Sweeps / loop", 1, 4, 1), seed(), ch("shape", "Spot shape", 0, "Round", "Square", "Diamond"), f("soft", "Edge softness", 0f, 1f, 0.2f, TrackHint.SOFTNESS), b("rainbow", "Rainbow", false)),
        pass {
            val q = qFollowSpots() ?: return@pass null
            val nk = q.qx(2).toInt(); val rd = q.qy(2); val am = q.qy(1); val amb = 1f - q.qz(2) * am; val l = FloatArray(3)
            val inner = q.qx(11); val shape = q.qy(11).toInt()
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                l.fill(0f)
                for (k in 0 until nk) {
                    val dx = X - q.qx(3 + k); val dy = Y - q.qy(3 + k)
                    val d = when (shape) { 1 -> max(abs(dx), abs(dy)); 2 -> (abs(dx) + abs(dy)) * 0.75f; else -> hypot(dx, dy) }
                    q.acc(l, 7 + k, sm(rd, rd * min(inner, 0.99f), d) * (0.85f + 0.15f * sm(rd * 0.5f, rd * 0.9f, d)))
                }
                lit15(c, amb, l, 1.3f * am)
                glow15(c, l, 0.1f * am)
            }
        },
        colors = listOf(col("color", "Light", 0xFFFFF1DC)), clip = false,
    )
    fx(
        EffectType.CONCERT_HAZE, "Concert haze", L,
        "Beams of light shine down from the rig through drifting stage haze, swaying slowly over the crowd.",
        listOf(amount(def = 0.7f), n("count", "Beams", 2, 8, 5, TrackHint.PLAIN), f("haze", "Haze", 0f, 1f, 0.6f), b("rainbow", "Rainbow", false), speed("Sweeps / loop", 1, 4, 1), seed(), ch("from", "Shines from", 0, "The rig above", "The floor"), f("width", "Beam width", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        pass {
            val q = qConcertHaze() ?: return@pass null
            val nb = q.qx(2).toInt(); val hz = q.qy(2); val sc = q.qz(2); val len = q.qw(2)
            val tx = q.qx(3); val ty = q.qy(3); val oy = q.qz(3); val wd0 = q.qw(3); val am = q.qy(1); val sd = q.qz(1); val l = FloatArray(3)
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                val fog = 1f + (wn15b(X / sc + tx, Y / sc + ty, sd) * 1.6f - 1f) * hz
                l.fill(0f)
                for (k in 0 until nb) {
                    val dx = X - q.qx(4 + k); val dy = Y - oy; val ca = q.qy(4 + k); val sa = q.qz(4 + k)
                    val al = dx * ca + dy * sa
                    if (al > 0f) {
                        val pp = abs(-dx * sa + dy * ca) / (wd0 + al * 0.09f)
                        q.acc(l, 12 + k, exp(-pp * pp) * (1f - 0.6f * sm(0f, len, al)))
                    }
                }
                lit15(c, 1f - 0.35f * am, l, 0.9f * am)
                glow15(c, l, fog * 0.35f * am)
            }
        },
        colors = listOf(col("color", "Light", 0xFFB9D7FF)), clip = false,
    )
    fx(
        EffectType.COLOR_CHASE, "Color chase", L,
        "Bands of colored light chase across the scene one after another, like a lighting rig running a chase.",
        listOf(amount(def = 0.7f), n("bands", "Bands", 1, 8, 3, TrackHint.PLAIN), ang(def = 0f), speed("Chases / loop", 1, 8, 2), ch("pattern", "Pattern", 0, "Bands", "Rings", "Fan"), ch("colors", "Colors", 0, "Rainbow", "One color", "Two colors")),
        pass {
            val q = qColorChase() ?: return@pass null
            val bands = q.qx(2); val ca = q.qy(2); val sa = q.qz(2); val ph = q.qw(2); val ox = q.qx(3); val oy = q.qy(3)
            val mn = q.qx(1); val am = q.qy(1); val l = FloatArray(3)
            val pat = q.qz(3).toInt(); val cm = q.qw(3).toInt()
            px15 { c, x, y, _ ->
                val dx = x + 0.5f - ox; val dy = y + 0.5f - oy
                val s = when (pat) { 1 -> hypot(dx, dy) / mn; 2 -> atan2(dy, dx + 0.0001f) / TAU * 2f; else -> (dx * ca + dy * sa) / mn }
                val wave = 0.5f + 0.5f * cos(TAU * (s * bands * 0.5f - ph))
                val v = wave * wave * wave
                when (cm) {
                    // a fan goes all around: its colors must meet after one turn
                    0 -> hsv15(fr(s * (if (pat == 2) 0.5f else 0.35f) + ph), 0.85f, 1f, l)
                    1 -> for (j in 0..2) l[j] = q[16 + j]
                    else -> {
                        // the two colors take turns, band by band
                        val m = 0.5f + 0.5f * sin(PIF * (s * bands * 0.5f - ph))
                        val k = sm(0.3f, 0.7f, m)
                        for (j in 0..2) l[j] = q[16 + j] + (q[20 + j] - q[16 + j]) * k
                    }
                }
                lit15(c, 1f - 0.45f * am, l, v * 1.1f * am)
                glow15(c, l, v * 0.12f * am)
            }
        },
        colors = listOf(col("color", "Color 1", 0xFF35D0FF), col("color2", "Color 2", 0xFFFF3FA4)), clip = false,
    )
    fx(
        EffectType.MOVING_HEADS, "Moving heads", L,
        "Moving-head fixtures on the truss pan their narrow beams around, each ending in a bright spot.",
        listOf(amount(def = 0.7f), n("count", "Fixtures", 2, 8, 4, TrackHint.PLAIN), b("rainbow", "Rainbow", true), f("dark", "Darkness", 0f, 1f, 0.5f), speed("Sweeps / loop", 1, 4, 1), seed(), ch("mount", "Fixtures", 0, "On the truss", "On the floor"), f("width", "Beam width", 0f, 1f, 0.5f, TrackHint.WIDTH), f("spot", "Spot size", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        pass {
            val q = qMovingHeads() ?: return@pass null
            val nf = q.qx(2).toInt(); val dark = q.qy(2); val srad = q.qz(2); val bw = q.qw(2); val am = q.qy(1)
            val lt = FloatArray(3); val air = FloatArray(3)
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                lt.fill(0f); air.fill(0f)
                for (k in 0 until nf) {
                    val ox = q.qx(3 + k); val oy = q.qy(3 + k); val tx = q.qz(3 + k); val ty = q.qw(3 + k)
                    val len = max(1f, hypot(tx - ox, ty - oy)); val ux = (tx - ox) / len; val uy = (ty - oy) / len
                    val dx = X - ox; val dy = Y - oy; val al = dx * ux + dy * uy
                    var beam = 0f
                    if (al > 0f && al < len) { val pp = abs(dx * uy - dy * ux) / (bw + al * 0.03f); beam = exp(-pp * pp) }
                    val sx = (X - tx) / srad; val sy = (Y - ty) / (srad * 0.45f); val spot = exp(-(sx * sx + sy * sy))
                    q.acc(lt, 11 + k, spot * 1.4f + beam * 0.5f); q.acc(air, 11 + k, beam * 0.45f + spot * 0.2f)
                }
                lit15(c, 1f - dark * am, lt, am)
                glow15(c, air, 0.6f * am)
            }
        },
        colors = listOf(col("color", "Light", 0xFFE8F0FF)), clip = false,
    )
    fx(
        EffectType.LED_CURTAIN, "LED curtain", L,
        "A wall of LED dots glows behind the element, running waves of color that tint it from behind.",
        listOf(amount(def = 0.8f), size("Dot size", 0.3f), ch("pattern", "Pattern", 0, "Wave", "Ripple", "Sweep", "Equalizer", "Spiral"), b("rainbow", "Rainbow", true), speed("Waves / loop", 1, 6, 1), ch("shape", "Dot shape", 0, "Round", "Square", "Diamond"), f("dot", "Dot fill", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        pass {
            val q = qLedCurtain() ?: return@pass null
            val rl = q.qx(0); val rt = q.qy(0); val rw = q.qz(0); val rh = q.qw(0); val mn = q.qx(1); val am = q.qy(1)
            val cs = q.qx(2); val dr = q.qy(2); val pat = q.qz(2); val ph = q.qw(2); val rb = q.qx(3) > 0.5f; val scx = q.qy(3); val scy = q.qz(3); val tt = q.qw(3)
            val shape = q.qx(5).toInt()
            val l = FloatArray(3)
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                val gx = rl + (floor((X - rl) / cs) + 0.5f) * cs; val gy = rt + (floor((Y - rt) / cs) + 0.5f) * cs
                val ex = X - gx; val ey = Y - gy
                val dd = when (shape) { 1 -> max(abs(ex), abs(ey)); 2 -> (abs(ex) + abs(ey)) * 0.75f; else -> hypot(ex, ey) }
                val dot = sm(dr, dr * 0.4f, dd)
                val uu = (gx - rl) / rw; val vv = (gy - rt) / rh
                val v = if (pat < 0.5f) 0.5f + 0.5f * sin(TAU * (uu * 1.5f + vv * 0.7f - ph))
                else if (pat < 1.5f) 0.5f + 0.5f * cos(TAU * (hypot(gx - scx, gy - scy) / mn * 2f - ph))
                else if (pat < 2.5f) { val f = fr(uu + vv * 0.3f - ph); f * f * f }
                else if (pat < 3.5f) {
                    // columns of lights jumping like a level meter
                    val col = floor((X - rl) / cs)
                    val lvl = 0.5f + 0.3f * sin(TAU * ph + col * 0.9f) + 0.18f * sin(TAU * 2f * ph + col * 2.3f)
                    sm(1f - lvl - 0.03f, 1f - lvl + 0.03f, vv)
                } else {
                    val ax = gx - scx; val ay = gy - scy
                    0.5f + 0.5f * cos(TAU * (atan2(ay, ax + 0.0001f) / TAU * 3f + hypot(ax, ay) / mn * 2f - ph))
                }
                if (rb) hsv15(fr(uu * 0.3f + vv * 0.5f + tt), 0.8f, 1f, l) else { l[0] = q.qx(4); l[1] = q.qy(4); l[2] = q.qz(4) }
                val back = 1f - c[3]
                glow15(c, l, (dot * v + v * 0.08f) * am * back)
                lit15(c, 1f - 0.3f * am, l, v * 0.45f * am)
            }
        },
        colors = listOf(col("color", "LEDs", 0xFF5CE1FF)), clip = false,
    )
    fx(
        EffectType.FOOTLIGHTS, "Footlights", L,
        "A row of warm footlights along the bottom edge of the stage lights the element from below in soft pools.",
        listOf(amount(def = 0.8f), n("count", "Lamps", 3, 12, 6, TrackHint.PLAIN), f("dark", "Darkness", 0f, 1f, 0.55f), f("flicker", "Flicker", 0f, 1f, 0.3f), speed("Flickers / loop", 0, 8, 2), seed(), ch("side", "Lamps at", 0, "The bottom", "The top")),
        pass {
            val q = qFootlights() ?: return@pass null
            val rl = q.qx(0); val rh = q.qw(0); val am = q.qy(1)
            val nl = q.qx(2).toInt(); val dark = q.qy(2); val br = q.qz(2); val spc = q.qw(2); val l = FloatArray(3)
            val way = q.qx(16); val edge = q.qy(16)
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                var sum = 0f; var bulbs = 0f
                for (k in 0 until nl) {
                    val dx = X - (rl + (k + 0.5f) * spc); val dy = max(0f, (edge - Y) * way); val fk = q.qx(4 + k)
                    val sx = dx / (spc * 0.35f + dy * 0.45f)
                    sum += exp(-sx * sx) * exp(-dy / (rh * 0.55f)) * fk
                    bulbs += sm(br, br * 0.3f, hypot(dx, dy - br * 0.6f)) * fk
                }
                l[0] = q.qx(3); l[1] = q.qy(3); l[2] = q.qz(3)
                lit15(c, 1f - dark * am, l, min(sum, 1.5f) * 1.3f * am)
                glow15(c, l, (sum * 0.12f + bulbs) * am)
            }
        },
        colors = listOf(col("color", "Light", 0xFFFFC870)), clip = false,
    )
    fx(
        EffectType.BLINDERS, "Audience blinders", L,
        "Banks of big warm stage lamps blast at the audience on every hit, flaring over the view and fading out.",
        listOf(amount(def = 0.8f), n("count", "Fixtures", 1, 4, 2, TrackHint.PLAIN), speed("Hits / loop", 1, 8, 2), ch("place", "Lamps at", 0, "The top", "The bottom", "The sides"), size("Fixture size", 0.5f)),
        pass {
            val q = qBlinders() ?: return@pass null
            val nf = q.qx(2).toInt(); val e = q.qy(2); val ps = q.qz(2); val am = q.qy(1); val l = FloatArray(3)
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                var glare = 0f; var bulbs = 0f
                for (k in 0 until nf) {
                    val dx = X - q.qx(4 + k); val dy = Y - q.qy(4 + k)
                    if (abs(dx) < ps && abs(dy) < ps * 0.5f) {
                        val gx = fr((dx + ps) / (ps * 0.5f)) - 0.5f; val gy = fr((dy + ps * 0.5f) / (ps * 0.5f)) - 0.5f
                        bulbs += sm(0.42f, 0.25f, hypot(gx, gy))
                    }
                    val gd = ps / (hypot(dx, dy) + ps); glare += gd * gd
                }
                l[0] = q.qx(3); l[1] = q.qy(3); l[2] = q.qz(3)
                lit15(c, 1f, l, e * 1.2f * am)
                glow15(c, l, (bulbs * (0.2f + 0.8f * e) + glare * e * 0.9f + e * e * 0.35f) * am)
            }
        },
        colors = listOf(col("color", "Light", 0xFFFFD79A)), clip = false,
    )
    fx(
        EffectType.PYRO_FLAMES, "Stage pyro", L,
        "Flame jets burst up from the front of the stage in turn, throwing hot orange light over everything.",
        listOf(amount(def = 0.8f), n("count", "Jets", 1, 6, 4, TrackHint.PLAIN), size("Flame height", 0.5f), speed("Bursts / loop", 1, 6, 2), seed(), ch("flame", "Flame color", 0, "Fire", "Blue", "Green", "Purple"), f("width", "Jet width", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        pass {
            val q = qPyro() ?: return@pass null
            val nj = q.qx(2).toInt(); val hmax = q.qy(2); val jw = q.qz(2); val sc = q.qw(2); val glow = q.qx(3); val bot = q.qy(3)
            val am = q.qy(1); val sd = q.qz(1); val fc = FloatArray(3)
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                var vm = 0f
                for (k in 0 until nj) {
                    val env = q.qy(4 + k)
                    if (env <= 0.003f) continue
                    val up = (bot - Y) / (hmax * (0.55f + 0.45f * env))
                    if (up > 0f && up < 1.3f) {
                        val dx = (X - q.qx(4 + k)) / (jw * (1f + up * 1.5f))
                        val f = (1f - dx * dx) - up * 0.75f + (wn15(X / sc, Y / sc + q.qz(4 + k), sd + k) - 0.5f) * 0.9f
                        vm = max(vm, f.coerceIn(0f, 1f) * env)
                    }
                }
                val g = glow * 1.1f * am; val amb = 1f - 0.3f * am
                lmul(c, amb + g, amb + 0.55f * g, amb + 0.2f * g)
                fire15(vm, fc, q)
                lover(c, fc[0], fc[1], fc[2], sm(0f, 0.3f, vm) * am)
            }
        },
        clip = false,
    )

    // ---- lamps & glow ----
    fx(
        EffectType.DESK_LAMP, "Desk lamp", L,
        "A desk lamp in a dark room throws a hard-edged cone of warm light onto the element.",
        listOf(amount(def = 0.8f), ch("side", "Lamp", 0, "Left", "Right", "Above"), size("Cone width", 0.4f), f("dark", "Darkness", 0f, 1f, 0.6f), speed("Wobbles / loop", 0, 4, 0), f("height", "Lamp height", 0f, 0.5f, 0.08f, TrackHint.HEIGHT)),
        pass {
            val q = qDeskLamp() ?: return@pass null
            val lx = q.qx(2); val ly = q.qy(2); val dc = q.qz(2); val ds = q.qw(2); val chh = q.qx(3); val dark = q.qy(3); val r0 = q.qz(3); val hr = q.qw(3)
            val am = q.qy(1); val l = FloatArray(3)
            l[0] = q.qx(4); l[1] = q.qy(4); l[2] = q.qz(4)
            px15 { c, x, y, _ ->
                val dx = x + 0.5f - lx; val dy = y + 0.5f - ly; val d = hypot(dx, dy)
                val cone = sm(chh, chh + 0.025f, (dx * dc + dy * ds) / max(d, 1f)); val dd = d / r0
                val li = cone / (1f + dd * dd)
                lit15(c, 1f - dark * am, l, li * 1.6f * am)
                glow15(c, l, (li * 0.08f + sm(hr, hr * 0.55f, d)) * am)
            }
        },
        colors = listOf(col("color", "Light", 0xFFFFD9A0)), clip = false,
    )
    fx(
        EffectType.FRIDGE_LIGHT, "Open fridge", L,
        "A midnight snack: the fridge door swings open and cold white light spills from the side, then it closes again.",
        listOf(amount(def = 0.8f), ch("side", "Fridge", 0, "Right", "Left", "Top", "Bottom"), f("dark", "Darkness", 0f, 1f, 0.7f), b("hum", "Flicker", true), speed("Opens / loop", 1, 4, 1)),
        pass {
            val q = qFridge() ?: return@pass null
            val rl = q.qx(0); val rt = q.qy(0); val rw = q.qz(0); val rh = q.qw(0); val am = q.qy(1)
            val side = q.qx(2).toInt(); val o = q.qy(2); val dark = q.qz(2); val fl = q.qw(2); val l = FloatArray(3)
            l[0] = q.qx(3); l[1] = q.qy(3); l[2] = q.qz(3)
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                // e = how far from the door, yy = where along it
                val e = when (side) { 0 -> (rl + rw - X) / rw; 1 -> (X - rl) / rw; 2 -> (Y - rt) / rh; else -> (rt + rh - Y) / rh }
                val yy = if (side < 2) (Y - rt) / rh else (X - rl) / rw
                val li = o * exp(-e / (0.12f + 0.45f * o)) * sm(0f, 0.12f, yy) * sm(1f, 0.85f, yy) * fl
                lit15(c, 1f - dark * am, l, li * 1.5f * am)
                glow15(c, l, li * 0.15f * am)
            }
        },
        colors = listOf(col("color", "Light", 0xFFDDEEFF)), clip = false,
    )
    fx(
        EffectType.RING_LIGHT, "Ring light", L,
        "A creator's ring light: soft, even front light that lifts the shadows, with the big glowing ring around the view.",
        listOf(amount(def = 0.7f), f("ring", "Ring glow", 0f, 1f, 0.5f), f("temp", "Warmth", 0f, 1f, 0.4f), speed("Breaths / loop", 0, 4, 0), ch("shape", "Shape", 0, "Ring", "Square", "Diamond"), f("radius", "Ring size", 0f, 1f, 0.5f, TrackHint.WIDTH), f("thick", "Ring thickness", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        pass {
            val q = qRingLight() ?: return@pass null
            val scx = q.qx(2); val scy = q.qy(2); val r0 = q.qz(2); val rgw = q.qw(2); val ringK = q.qw(3); val br = q.qx(4); val am = q.qy(1)
            val l = FloatArray(3); l[0] = q.qx(3); l[1] = q.qy(3); l[2] = q.qz(3)
            val k = 0.18f * am * br; val m = 0.6f * am
            val shape = q.qy(4).toInt()
            px15 { c, x, y, _ ->
                for (j in 0..2) c[j] += (1f - c[j]) * k
                lmul(c, 1f + (l[0] * 1.12f - 1f) * m, 1f + (l[1] * 1.12f - 1f) * m, 1f + (l[2] * 1.12f - 1f) * m)
                val dx = x + 0.5f - scx; val dy = y + 0.5f - scy
                val d = when (shape) { 1 -> max(abs(dx), abs(dy)) * 1.25f; 2 -> (abs(dx) + abs(dy)) * 0.8f; else -> hypot(dx, dy) }
                val dr = (d - r0) / rgw
                glow15(c, l, exp(-dr * dr) * ringK * am * br)
            }
        },
        clip = false,
    )
    fx(
        EffectType.BUG_ZAPPER, "Bug zapper", L,
        "The violet glow of a bug zapper in the dark, flaring blue-white each time something gets zapped.",
        listOf(amount(def = 0.8f), n("zaps", "Zaps / loop", 0, 8, 3, TrackHint.PLAIN), f("dark", "Darkness", 0f, 1f, 0.65f), seed(), f("x", "Across", 0f, 1f, 0.5f, TrackHint.WIDTH), f("y", "Height", 0f, 1f, 0.1f, TrackHint.HEIGHT)),
        pass {
            val q = qBugZapper() ?: return@pass null
            val zx = q.qx(2); val zy = q.qy(2); val zw = q.qz(2); val zh = q.qw(2); val dark = q.qx(3); val e = q.qy(3); val r0 = q.qz(3); val am = q.qy(1)
            val cr = q.qx(4); val cg = q.qy(4); val cb = q.qz(4)
            px15 { c, x, y, _ ->
                val dx = x + 0.5f - zx; val dy = y + 0.5f - zy; val dd = hypot(dx, dy) / r0; val glow = 1f / (1f + dd * dd)
                val inside = sm(zw * 0.5f, zw * 0.5f - 1.5f, abs(dx)) * sm(zh * 0.5f, zh * 0.5f - 1.5f, abs(dy))
                val bars = 0.5f + 0.5f * cos(TAU * dx / (zw / 8f)); val b2 = bars * bars; val body = b2 * b2 * 0.9f + 0.1f
                val k1 = glow * (0.8f + e * 1.5f); val wk = e * 0.6f * glow; val amb = 1f - dark * am
                lmul(c, amb + (cr * k1 + wk) * am, amb + (cg * k1 + wk) * am, amb + (cb * k1 + wk) * am)
                val k2 = glow * 0.15f + body * inside; val wi = e * inside
                lglow(c, (cr * k2 + wi) * am, (cg * k2 + wi) * am, (cb * k2 + wi) * am)
            }
        },
        colors = listOf(col("color", "Glow", 0xFF8A5CFF)), clip = false,
    )
    fx(
        EffectType.HEAT_LAMP, "Heat lamp", L,
        "A red heat lamp glows overhead, bathing the scene in deep orange light while the warm air shimmers.",
        listOf(amount(def = 0.8f), f("shimmer", "Shimmer", 0f, 1f, 0.5f), f("dark", "Darkness", 0f, 1f, 0.45f), speed("Waves / loop", 1, 8, 3), f("x", "Across", 0f, 1f, 0.5f, TrackHint.WIDTH), size("Glow size", 0.5f)),
        pass {
            val q = qHeatLamp() ?: return@pass null
            val rh = q.qw(0); val am = q.qy(1)
            val lx = q.qx(2); val ly = q.qy(2); val r0 = q.qz(2); val amp = q.qw(2); val lam = q.qx(3); val ph = q.qy(3); val dark = q.qz(3); val br = q.qw(3)
            val l = FloatArray(3); l[0] = q.qx(4); l[1] = q.qy(4); l[2] = q.qz(4)
            px15 { c, x, y, src ->
                val X = x + 0.5f; val Y = y + 0.5f
                val hy = (Y - ly) / (rh * 0.5f); val hz = 1f / (1f + hy * hy)
                val dxs = amp * hz * (sin(TAU * Y / lam + ph) + 0.5f * sin(TAU * Y / (lam * 0.37f) - ph * 2f))
                ld15(c, at(src, (x + dxs).toInt(), y))
                val d = hypot(X - lx, Y - ly); val dd = d / r0; val li = 1f / (1f + dd * dd)
                lit15(c, 1f - dark * am, l, li * 1.5f * am)
                glow15(c, l, (li * 0.18f + sm(br, br * 0.5f, d)) * am)
            }
        },
        colors = listOf(col("color", "Light", 0xFFFF5A2A)), clip = false,
    )
    fx(
        EffectType.STUDIO_LIGHTS, "Studio lighting", L,
        "Photo studio lighting: a warm key light shapes one side of the element and a colored rim light outlines the other.",
        listOf(amount(def = 0.8f), ang(def = -35f), f("rim", "Rim light", 0f, 1f, 0.7f), size("Rim width", 0.3f), speed("Orbits / loop", 0, 4, 0), f("fill", "Fill light", 0f, 1f, 0.45f, TrackHint.EXPOSURE), f("rimTurn", "Rim turned from key", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°")),
        pass {
            val q = qStudio() ?: return@pass null
            val kx = q.qx(2); val ky = q.qy(2); val rd = q.qz(2); val rimK = q.qw(2); val ex = q.qx(5); val ey = q.qy(5); val er = q.qz(5); val am = q.qy(1); val fl = q.qw(5); val gx = q.qx(6); val gy = q.qy(6)
            px15 { c, x, y, src ->
                if (c[3] <= 0f) return@px15
                val kf = (0.5f + 0.5f * ((x + 0.5f - ex) * kx + (y + 0.5f - ey) * ky) / er).coerceIn(0f, 1f)
                lmul(c, 1f + (fl + q.qx(3) * 0.85f * kf - 1f) * am, 1f + (fl + q.qy(3) * 0.85f * kf - 1f) * am, 1f + (fl + q.qz(3) * 0.85f * kf - 1f) * am)
                val a1 = A(at(src, (x - gx * rd).toInt(), (y - gy * rd).toInt())) / 255f
                val a2 = A(at(src, (x - gx * rd * 0.5f).toInt(), (y - gy * rd * 0.5f).toInt())) / 255f
                val rim = c[3] * (1f - (a1 + a2) * 0.5f) * rimK * 1.2f * am
                lglow(c, q.qx(4) * rim, q.qy(4) * rim, q.qz(4) * rim)
            }
        },
        colors = listOf(col("key", "Key", 0xFFFFE2C2), col("rimc", "Rim", 0xFF6FD6FF)), clip = false,
    )
    fx(
        EffectType.FLUORESCENT, "Fluorescent tube", L,
        "Flat, cold light from buzzing fluorescent tubes overhead that flicker and stutter now and then.",
        listOf(amount(def = 0.8f), n("count", "Tubes", 1, 3, 1, TrackHint.PLAIN), f("flicker", "Flicker", 0f, 1f, 0.5f), f("dark", "Darkness", 0f, 1f, 0.4f), speed("Flickers / loop", 1, 8, 4), seed(), f("height", "Tube height", 0f, 1f, 0.06f, TrackHint.HEIGHT), f("length", "Tube length", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        pass {
            val q = qFluorescent() ?: return@pass null
            val rl = q.qx(0); val rw = q.qz(0); val mn = q.qx(1); val am = q.qy(1)
            val nt = q.qx(2).toInt(); val ty = q.qy(2); val hl = q.qz(2); val lvl = q.qw(2); val dark = q.qx(3); val th = q.qy(3)
            val l = FloatArray(3); l[0] = q.qx(4); l[1] = q.qy(4); l[2] = q.qz(4)
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                var li = 0f; var gl = 0f
                for (k in 0 until nt) {
                    val dx = max(0f, abs(X - (rl + rw * (k + 0.5f) / nt)) - hl); val d = hypot(dx, Y - ty); val dd = d / (mn * 0.7f)
                    gl += sm(th, th * 0.3f, d) + 0.35f * exp(-d / (mn * 0.05f)); li += 1f / (1f + dd * dd)
                }
                lit15(c, 1f - dark * am, l, li * lvl * 1.2f * am)
                lsat(c, 1f - 0.3f * am)
                glow15(c, l, gl * lvl * am)
            }
        },
        colors = listOf(col("color", "Light", 0xFFE4FFF0)), clip = false,
    )
    fx(
        EffectType.AQUARIUM_GLOW, "Aquarium glow", L,
        "Blue-green light from a fish tank beside the element, rippling as the water moves.",
        listOf(amount(def = 0.8f), ch("side", "Tank", 0, "Left", "Right", "Top", "Bottom"), f("ripple", "Ripples", 0f, 1f, 0.6f), f("dark", "Darkness", 0f, 1f, 0.5f), speed("Ripples / loop", 1, 6, 2), seed()),
        pass {
            val q = qAquarium() ?: return@pass null
            val rl = q.qx(0); val rt = q.qy(0); val rw = q.qz(0); val rh = q.qw(0); val am = q.qy(1); val sd = q.qz(1)
            val side = q.qx(2).toInt(); val sc = q.qy(2); val tx = q.qz(2); val ty = q.qw(2); val rip = q.qx(3); val dark = q.qy(3)
            val l = FloatArray(3); l[0] = q.qx(4); l[1] = q.qy(4); l[2] = q.qz(4)
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                val e = when (side) { 0 -> (X - rl) / rw; 1 -> (rl + rw - X) / rw; 2 -> (Y - rt) / rh; else -> (rt + rh - Y) / rh }
                val li = exp(-e * 2.2f)
                var ca = 1f - min(1f, abs(wn15(X / sc + tx, Y / sc + ty, sd) - 0.5f) * 8f); ca *= ca * ca
                lit15(c, 1f - dark * am, l, li * (1f + rip * (ca * 1.2f - 0.3f)) * 1.3f * am)
                glow15(c, l, li * 0.12f * am * (0.6f + ca * rip))
            }
        },
        colors = listOf(col("color", "Water", 0xFF2EC8E6)), clip = false,
    )

    // ---- sky & passing by ----
    fx(
        EffectType.LEAF_SHADOWS, "Leaf shadows", L,
        "Dappled sunlight through the leaves of a tree: warm patches of sun in cool shade, swaying in the breeze.",
        listOf(amount(def = 0.7f), size("Leaf size", 0.4f), f("sway", "Sway", 0f, 1f, 0.5f), speed("Sways / loop", 1, 4, 1), seed(), f("soft", "Patch softness", 0f, 1f, 0.25f, TrackHint.SOFTNESS)),
        pass {
            val q = qLeafShadows() ?: return@pass null
            val sc = q.qx(2); val tx = q.qy(2); val ty = q.qz(2); val am = q.qy(1); val sd = q.qz(1); val hi = q.qx(5)
            val sh = FloatArray(3) { 1f + (q[16 + it] * 0.6f - 1f) * am }; val su = FloatArray(3) { 1f + (q[12 + it] * 1.25f - 1f) * am }
            px15 { c, x, y, _ ->
                val sun = sm(0.5f, hi, wn15b((x + 0.5f) / sc + tx, (y + 0.5f) / sc + ty, sd))
                lmul(c, sh[0] + (su[0] - sh[0]) * sun, sh[1] + (su[1] - sh[1]) * sun, sh[2] + (su[2] - sh[2]) * sun)
                val k = sun * 0.06f * am
                lglow(c, q.qx(3) * k, q.qy(3) * k, q.qz(3) * k)
            }
        },
        colors = listOf(col("color", "Sun", 0xFFFFE7B0), col("shade", "Shade", 0xFF8CA6D9)), clip = false,
    )
    fx(
        EffectType.TREE_FLICKER, "Tree-lined road", L,
        "Driving down a road lined with trees: sun and the shadows of trunks flick across the view in quick succession.",
        listOf(amount(def = 0.7f), n("count", "Trees / loop", 4, 40, 16, TrackHint.PLAIN), size("Shadow width", 0.4f), ang(def = 70f), seed(), f("dark", "Shadow darkness", 0f, 1f, 0.55f), f("soft", "Soft shadows", 0f, 1f, 0f, TrackHint.SOFTNESS)),
        pass {
            val q = qTreeFlicker() ?: return@pass null
            val ca = q.qx(2); val sa = q.qy(2); val per = q.qz(2); val ph = q.qw(2); val wd = q.qx(3); val nt = q.qy(3); val am = q.qy(1); val sd = q.qz(1)
            val su = FloatArray(3) { 1f + (q[16 + it] * 1.25f - 1f) * am }; val shd = 1f - q.qz(3) * am; val e = q.qw(3)
            px15 { c, x, y, _ ->
                val s = ((x + 0.5f) * ca + (y + 0.5f) * sa) / per + ph; val idx = floor(s); val f = s - idx
                val wid = wd * (0.6f + 0.3f * sin(TAU * idx * 3f / nt + sd) + 0.1f * sin(TAU * idx * 7f / nt + sd * 2f))
                var shadow = sm(wid + 0.04f + e, wid, f)
                if (e > 0f) shadow *= sm(0f, e, f)
                lmul(c, su[0] + (shd - su[0]) * shadow, su[1] + (shd - su[1]) * shadow, su[2] + (shd - su[2]) * shadow)
                val k = (1f - shadow) * 0.05f * am
                lglow(c, q.qx(4) * k, q.qy(4) * k, q.qz(4) * k)
            }
        },
        colors = listOf(col("color", "Sun", 0xFFFFE2A8)), clip = false,
    )
    fx(
        EffectType.SUN_ON_WATER, "Sun on water", L,
        "Sunlight bouncing off rippling water nearby dances over everything in a moving net of bright lines.",
        listOf(amount(def = 0.7f), size("Ripple size", 0.4f), speed("Ripples / loop", 1, 6, 2), seed(), f("width", "Line width", 0f, 1f, 0.5f, TrackHint.WIDTH)),
        pass {
            val q = qSunOnWater() ?: return@pass null
            val rt = q.qy(0); val rh = q.qw(0); val am = q.qy(1); val sd = q.qz(1); val sc = q.qx(2); val tx = q.qy(2); val ty = q.qz(2)
            val l = FloatArray(3); l[0] = q.qx(3); l[1] = q.qy(3); l[2] = q.qz(3); val wd = q.qw(3)
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                val l1 = 1f - min(1f, abs(wn15b(X / sc + tx, Y / sc * 1.3f + ty, sd) - 0.5f) * (9f / wd))
                val l2 = 1f - min(1f, abs(wn15(X / sc * 1.7f - tx, Y / sc * 2.1f + ty * 1.3f, sd + 5f) - 0.5f) * (10f / wd))
                val k = (l1 * l1 * l1 + 0.6f * l2 * l2 * l2) * (0.35f + 0.65f * sm(rt, rt + rh, Y))
                val m = 0.35f * am; val g = k * 0.9f * am
                lmul(c, 1f + (l[0] * 0.9f - 1f) * m + l[0] * g, 1f + (l[1] * 0.9f - 1f) * m + l[1] * g, 1f + (l[2] * 0.9f - 1f) * m + l[2] * g)
                glow15(c, l, k * 0.08f * am)
            }
        },
        colors = listOf(col("color", "Light", 0xFFE6FBFF)), clip = false,
    )
    fx(
        EffectType.CURTAIN_GLOW, "Sheer curtains", L,
        "Soft daylight through billowing sheer curtains: gentle bright and dim folds drift over the scene.",
        listOf(amount(def = 0.7f), size("Fold width", 0.4f), f("billow", "Billow", 0f, 1f, 0.5f), speed("Billows / loop", 1, 4, 1), f("x", "Window across", 0f, 1f, 0.2f, TrackHint.WIDTH), f("y", "Window height", 0f, 1f, 0.15f, TrackHint.HEIGHT)),
        pass {
            val q = qCurtainGlow() ?: return@pass null
            val rl = q.qx(0); val rt = q.qy(0); val rh = q.qw(0); val am = q.qy(1)
            val lam = q.qx(2); val bil = q.qy(2); val ph = q.qz(2); val r0 = q.qw(2); val wx = q.qx(3); val wy = q.qy(3)
            val l = FloatArray(3); l[0] = q.qx(4); l[1] = q.qy(4); l[2] = q.qz(4)
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f; val yy = (Y - rt) / rh
                val fold = 0.5f + 0.5f * sin(TAU * (X - rl) / lam + bil * 2.2f * sin(PIF * yy + ph) + bil * 0.8f * sin(TAU * yy * 1.5f - ph * 2f))
                val f2 = fold * fold; val dw = hypot(X - wx, Y - wy) / r0; val win = 1f / (1f + dw * dw)
                lit15(c, 1f - 0.3f * am, l, (0.25f + 0.55f * f2) * (0.5f + 0.8f * win) * am)
                glow15(c, l, (0.05f + 0.12f * f2) * win * am)
            }
        },
        colors = listOf(col("color", "Daylight", 0xFFFFE6C4)), clip = false,
    )
    fx(
        EffectType.NEON_WINDOW, "Neon outside", L,
        "Night, and a buzzing neon sign outside the window switches colors, throwing the window's shape across the room.",
        listOf(amount(def = 0.8f), f("flicker", "Buzz", 0f, 1f, 0.4f), speed("Switches / loop", 1, 8, 4), seed(), f("x", "Window across", 0f, 1f, 0.1f, TrackHint.WIDTH), size("Window size", 0.5f), f("lean", "Lean", -1f, 1f, 0.35f, TrackHint.ANGLE)),
        pass {
            val q = qNeonWindow() ?: return@pass null
            val wx = q.qx(2); val wy = q.qy(2); val ww = q.qz(2); val wh = q.qw(2); val skew = q.qx(3); val bw = q.qy(3); val lvl = q.qz(3); val am = q.qy(1)
            val l = FloatArray(3); l[0] = q.qx(4); l[1] = q.qy(4); l[2] = q.qz(4)
            val m = 0.75f * am; val nr = 1f + (0.35f - 1f) * m; val ng = 1f + (0.4f - 1f) * m; val nb = 1f + (0.62f - 1f) * m
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                val uu = (X - wx - (Y - wy) * skew) / ww; val vv = (Y - wy) / wh
                val inside = sm(0f, 0.03f, uu) * sm(1f, 0.97f, uu) * sm(0f, 0.03f, vv) * sm(1f, 0.97f, vv)
                val bar = max(1f - sm(bw * 0.5f, bw, abs(uu - 0.5f)), 1f - sm(bw * 0.5f, bw, abs(vv - 0.45f)))
                val li = inside * (1f - bar); val k = (li * 1.1f + 0.2f) * lvl * am
                lmul(c, nr + l[0] * k, ng + l[1] * k, nb + l[2] * k)
                glow15(c, l, li * 0.1f * lvl * am)
            }
        },
        colors = listOf(col("color", "Sign", 0xFFFF3EA5), col("color2", "Sign (2nd)", 0xFF33E1FF)), clip = false,
    )
    fx(
        EffectType.MORNING_MIST, "Morning mist", L,
        "An early morning: low golden sun glowing through drifting banks of mist that soften everything.",
        listOf(amount(def = 0.7f), f("fog", "Mist", 0f, 1f, 0.6f), speed("Drifts / loop", 1, 4, 1), seed(), f("x", "Sun across", 0f, 1f, 0.15f, TrackHint.WIDTH), f("y", "Sun height", 0f, 1f, 0.12f, TrackHint.HEIGHT)),
        pass {
            val q = qMorningMist() ?: return@pass null
            val rt = q.qy(0); val rh = q.qw(0); val am = q.qy(1); val sd = q.qz(1)
            val sc = q.qx(2); val tx = q.qy(2); val ty = q.qz(2); val fog = q.qw(2); val sx = q.qx(3); val sy = q.qy(3); val r0 = q.qz(3)
            val su = FloatArray(3); su[0] = q.qx(4); su[1] = q.qy(4); su[2] = q.qz(4)
            val fr0 = q.qx(5); val fg0 = q.qy(5); val fb0 = q.qz(5)
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                val fd = fog * (0.35f + 0.65f * wn15b(X / sc + tx, Y / (sc * 0.5f) + ty, sd)) * (0.6f + 0.4f * sm(rt, rt + rh, Y))
                val dd = hypot(X - sx, Y - sy) / r0; val sun = 1f / (1f + dd * dd)
                lmix(c, fr0, fg0, fb0, fd * 0.6f * am)
                lit15(c, 1f, su, sun * 0.5f * am)
                lover(c, fr0, fg0, fb0, fd * 0.45f * am)
                glow15(c, su, sun * 0.35f * am)
            }
        },
        colors = listOf(col("color", "Sun", 0xFFFFD9A6), col("fogc", "Mist", 0xFFE8EEF4)), clip = false,
    )
    fx(
        EffectType.STORM_LIGHT, "Storm light", L,
        "The eerie yellow-green light before a storm: dark clouds roll over the top and flicker with distant lightning.",
        listOf(amount(def = 0.7f), n("flashes", "Flashes / loop", 0, 6, 2, TrackHint.PLAIN), speed("Clouds / loop", 1, 4, 1), seed(), f("clouds", "Cloud cover", 0f, 1f, 0.75f, TrackHint.OPACITY)),
        pass {
            val q = qStormLight() ?: return@pass null
            val rt = q.qy(0); val rh = q.qw(0); val mn = q.qx(1); val am = q.qy(1); val sd = q.qz(1)
            val sc = q.qx(2); val tx = q.qy(2); val ty = q.qz(2); val e = q.qw(2); val fx0 = q.qx(3); val fy0 = q.qy(3); val cover = q.qz(3)
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f; val yy = (Y - rt) / rh
                val cloud = wn15b(X / sc + tx, Y / sc * 1.6f + ty, sd)
                val cl = sm(0.4f, 0.7f, cloud) * (1f - sm(0f, 0.55f, yy)); val s = 0.75f - (0.25f + 0.3f * cloud) * 0.4f
                lmul(c, 1f + (0.86f * s - 1f) * am, 1f + (0.95f * s - 1f) * am, 1f + (0.62f * s - 1f) * am)
                val dd = hypot(X - fx0, Y - fy0) / (mn * 0.45f); val fl = e / (1f + dd * dd)
                val b = 1f + fl * 1.2f * am
                lmul(c, b, b, b)
                lover(c, 0.18f, 0.2f, 0.22f, cl * cover * am)
                val k = fl * (0.3f + cl) * 0.8f * am
                lglow(c, 0.85f * k, 0.9f * k, k)
            }
        },
        clip = false,
    )

    // ---- flashes & alerts ----
    fx(
        EffectType.FLASHBANG, "Flashbang", L,
        "A blinding white flash, then the view slowly comes back washed out, with a ghostly afterimage burned in.",
        listOf(amount(def = 1f), f("ghost", "Afterimage", 0f, 1f, 0.6f), speed("Bangs / loop", 1, 4, 1)),
        pass {
            val q = qFlashbang() ?: return@pass null
            val e = q.qx(2); val e2 = q.qy(2); val gx = q.qz(2); val gy = q.qw(2); val gh = q.qx(3); val am = q.qy(1)
            val fr0 = q.qx(4); val fg0 = q.qy(4); val fb0 = q.qz(4)
            px15 { c, x, y, src ->
                val gs = at(src, (x - gx).toInt(), (y - gy).toInt())
                val gl = if (A(gs) == 0) 0f else lum(gs) * A(gs) / 255f
                lsat(c, 1f - 0.7f * e2 * am)
                val k = gl * e2 * gh * 0.45f * am
                lglow(c, 0.95f * k, 0.85f * k, k)
                lover(c, fr0, fg0, fb0, e * am)
            }
        },
        colors = listOf(col("color", "Flash", 0xFFFFFFFF)), clip = false,
    )
    fx(
        EffectType.ELECTRIC_SHOCK, "Electric shock", L,
        "A cartoon electrocution: the view flickers between normal and negative while blue sparks crackle around the edges.",
        listOf(amount(def = 0.8f), n("rate", "Flicker rate", 4, 24, 12, TrackHint.PLAIN), speed("Shocks / loop", 1, 4, 1), seed(), f("length", "Shock length", 0.15f, 0.9f, 0.5f, TrackHint.WIDTH), f("size", "Spark size", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.1f"), f("reach", "Sparks reach inward", 0f, 1f, 0f, TrackHint.WIDTH)),
        pass {
            val q = qShock() ?: return@pass null
            val rw = q.qz(0); val rh = q.qw(0); val am = q.qy(1); val sd = q.qz(1)
            val win = q.qx(2); val flip = q.qy(2); val tx = q.qz(2); val ty = q.qw(2); val scx = q.qx(4); val scy = q.qy(4)
            val l = FloatArray(3); l[0] = q.qx(3); l[1] = q.qy(3); l[2] = q.qz(3)
            val inv = flip * am * 0.9f; val tm = 0.6f * flip + 0.35f * win * am * (1f - flip); val ns = q.qz(4); val e0 = q.qw(4)
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                val vd = hypot((X - scx) / (rw * 0.5f), (Y - scy) / (rh * 0.5f)); val vig = sm(0.3f, 0.85f, vd); val edge = sm(e0, 1.05f, vd)
                val ar = 1f - min(1f, abs(wn15(X / ns + tx, Y / ns + ty, sd) - 0.5f) * 14f)
                for (j in 0..2) c[j] += (1f - 2f * c[j]) * inv
                lmul(c, 1f + (l[0] * 1.3f - 1f) * tm, 1f + (l[1] * 1.3f - 1f) * tm, 1f + (l[2] * 1.3f - 1f) * tm)
                val k = (vig * 0.45f + ar * ar * edge * 1.2f) * win * am; val wk = 0.25f * win * flip * am
                lglow(c, l[0] * k + wk, l[1] * k + wk, l[2] * k + wk)
            }
        },
        colors = listOf(col("color", "Spark", 0xFF7FD8FF)), clip = false,
    )
    fx(
        EffectType.POISONED, "Poisoned", L,
        "A game's poisoned status: the view turns sickly green, wobbles queasily and the edges pulse with a toxic glow.",
        listOf(amount(def = 0.7f), f("wobble", "Wobble", 0f, 1f, 0.5f), speed("Pulses / loop", 1, 6, 2), f("size", "Wave size", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.1f"), f("reach", "Edge glow reach", 0f, 1f, 0f, TrackHint.WIDTH), f("sat", "Color left", 0f, 1f, 0.5f, TrackHint.SATURATION)),
        pass {
            val q = qPoisoned() ?: return@pass null
            val rw = q.qz(0); val rh = q.qw(0); val am = q.qy(1)
            val amp = q.qx(2); val lam = q.qy(2); val ph = q.qz(2); val pu = q.qw(2); val scx = q.qx(4); val scy = q.qy(4)
            val l = FloatArray(3); l[0] = q.qx(3); l[1] = q.qy(3); l[2] = q.qz(3); val m = 0.6f * am; val e0 = q.qz(4); val gray = q.qw(4)
            px15 { c, x, y, src ->
                val X = x + 0.5f; val Y = y + 0.5f
                val ox = amp * sin(TAU * Y / lam + ph); val oy = amp * 0.6f * cos(TAU * X / (lam * 1.3f) + ph)
                ld15(c, at(src, (x + ox).toInt(), (y + oy).toInt()))
                val vig = sm(e0, 1.05f, hypot((X - scx) / (rw * 0.5f), (Y - scy) / (rh * 0.5f)))
                lsat(c, 1f - gray * am)
                lmul(c, 1f + (0.6f + l[0] * 0.6f - 1f) * m, 1f + (0.6f + l[1] * 0.6f - 1f) * m, 1f + (0.6f + l[2] * 0.6f - 1f) * m)
                glow15(c, l, vig * (0.35f + 0.5f * pu) * am)
            }
        },
        colors = listOf(col("color", "Poison", 0xFF59E03A)), clip = false,
    )
    fx(
        EffectType.FREEZING, "Freezing", L,
        "Freezing cold: icy frost crystals creep in from the edges of the screen while everything turns pale blue, then thaws.",
        listOf(amount("Frost reach", 0.6f), speed("Freezes / loop", 1, 4, 1), seed()),
        pass {
            val q = qFreezing() ?: return@pass null
            val rl = q.qx(0); val rt = q.qy(0); val rw = q.qz(0); val rh = q.qw(0); val am = q.qy(1); val sd = q.qz(1)
            val kr = q.qx(3); val kg = q.qy(3); val kb = q.qz(3); val wr = q.qx(5); val wg = q.qy(5); val wb = q.qz(5); val grow = q.qx(2); val reach = q.qy(2); val sc = q.qz(2); val on = sm(0f, 0.05f, reach); val m = grow * am
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                val e = min(min(X - rl, rl + rw - X) / rw, min(Y - rt, rt + rh - Y) / rh)
                var cr = 1f - min(1f, abs(wn15(X / (sc * 0.35f), Y / (sc * 0.35f), sd + 3f) - 0.5f) * 6f); cr *= cr
                val fv = e + (wn15b(X / sc, Y / sc, sd) - 0.5f) * 0.12f
                val frost = sm(reach, reach - 0.05f, fv) * on
                lsat(c, 1f - 0.5f * m)
                lmul(c, 1f - 0.2f * m, 1f - 0.08f * m, 1f + 0.1f * m)
                lover(c, kr + wr * cr, kg + wg * cr, kb + wb * cr, frost * (0.55f + 0.4f * cr))
                val de = (fv - reach) / 0.015f; val k = exp(-de * de) * 0.6f * grow * on
                lglow(c, 0.7f * k, 0.9f * k, k)
            }
        },
        colors = listOf(col("color", "Frost", 0xFFC7E6FF)), clip = false,
    )
    fx(
        EffectType.HEALING, "Healing", L,
        "A game's healing effect: soft green light pulses at the edges as sparkles rise up through the view.",
        listOf(amount(def = 0.7f), n("count", "Sparkles", 4, 16, 12, TrackHint.PLAIN), speed("Rises / loop", 1, 4, 1), seed(), size("Sparkle size", 0.5f)),
        pass {
            val q = qHealing() ?: return@pass null
            val rl = q.qx(0); val rt = q.qy(0); val rw = q.qz(0); val rh = q.qw(0); val am = q.qy(1)
            val nc = q.qx(2).toInt(); val sz = q.qy(2); val pu = q.qz(2); val nt = q.qw(2); val scx = q.qx(4); val scy = q.qy(4)
            val cw = rw / nc; val cr = q.qx(3); val cg = q.qy(3); val cb = q.qz(3); val m = (0.2f + 0.25f * pu) * am
            px15 { c, x, y, _ ->
                val X = x + 0.5f; val Y = y + 0.5f
                val ci = floor((X - rl) / cw).toInt(); var spk = 0f; var core = 0f
                if (ci in 0 until nc) {
                    val pr = fr(q.qx(5 + ci) + nt); val jx = rl + (ci + 0.5f + q.qy(5 + ci) * 0.3f) * cw; val yk = rt + rh * 1.1f - pr * rh * 1.2f
                    val dx = abs(X - jx); val dy = abs(Y - yk); val fade = sin(PIF * pr)
                    val co = sm(sz, 0f, hypot(dx, dy))
                    val crs = sm(sz * 2.2f, 0f, dx) * sm(sz * 0.35f, 0f, dy) + sm(sz * 0.35f, 0f, dx) * sm(sz * 2.2f, 0f, dy)
                    spk = (co + crs * 0.7f) * fade; core = co * fade
                }
                val vig = sm(0.45f, 1.05f, hypot((X - scx) / (rw * 0.5f), (Y - scy) / (rh * 0.5f)))
                lmul(c, 1f + cr * m, 1f + cg * m, 1f + cb * m)
                val k = vig * (0.25f + 0.35f * pu) + spk; val wk = core * 0.5f
                lglow(c, (cr * k + wk) * am, (cg * k + wk) * am, (cb * k + wk) * am)
            }
        },
        colors = listOf(col("color", "Light", 0xFF6CFF8E)), clip = false,
    )
    fx(
        EffectType.WARNING_BEACON, "Warning beacon", L,
        "A rotating amber warning beacon at the top of the view sweeps its beam around the dark room.",
        listOf(amount(def = 0.8f), f("dark", "Darkness", 0f, 1f, 0.5f), speed("Turns / loop", 1, 8, 3), ch("beams", "Beams", 0, "One", "Two"), f("x", "Across", 0f, 1f, 0.5f, TrackHint.WIDTH), f("y", "Height", 0f, 1f, 0.06f, TrackHint.HEIGHT)),
        pass {
            val q = qBeacon() ?: return@pass null
            val mn = q.qx(1); val am = q.qy(1)
            val bx = q.qx(2); val by = q.qy(2); val rot = q.qz(2); val face = q.qw(2); val dark = q.qx(3); val dr = q.qy(3); val two = q.qz(3) > 0.5f
            val l = FloatArray(3); l[0] = q.qx(4); l[1] = q.qy(4); l[2] = q.qz(4)
            px15 { c, x, y, _ ->
                val dx = x + 0.5f - bx; val dy = y + 0.5f - by; val d = hypot(dx, dy)
                val turned = cos(atan2(dy, dx + 1e-4f) - rot); val cb = if (two) abs(turned) else max(0f, turned); val c2 = cb * cb; val dd = d / (mn * 1.2f)
                val li = c2 * c2 * c2 / (1f + dd * dd)
                val dome = sm(dr, dr * 0.6f, d) * (0.5f + 0.5f * max(face, cb))
                lit15(c, 1f - dark * am, l, (li * 1.6f + face * 0.35f) * am)
                glow15(c, l, (li * 0.18f + dome) * am)
            }
        },
        colors = listOf(col("color", "Light", 0xFFFFA200)), clip = false,
    )
    fx(
        EffectType.OVERHEAT, "Overheat", L,
        "Overheating: the edges glow red-hot and the air shimmers as the heat builds, blinking a warning before it cools.",
        listOf(amount(def = 0.8f), f("shimmer", "Shimmer", 0f, 1f, 0.5f), speed("Heat-ups / loop", 1, 4, 1), ch("from", "Heat from", 0, "All edges", "Below", "Above", "Left", "Right"), n("blinks", "Warning blinks", 0, 24, 12), f("size", "Shimmer size", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.1f")),
        pass {
            val q = qOverheat() ?: return@pass null
            val rw = q.qz(0); val rh = q.qw(0); val am = q.qy(1)
            val heat = q.qx(2); val amp = q.qy(2); val lam = q.qz(2); val ph = q.qw(2); val scx = q.qx(4); val scy = q.qy(4); val blink = q.qz(4)
            val l = FloatArray(3); l[0] = q.qx(3); l[1] = q.qy(3); l[2] = q.qz(3); val m = heat * am; val from = q.qw(4).toInt(); val rl = q.qx(0); val rt = q.qy(0)
            px15 { c, x, y, src ->
                val X = x + 0.5f; val Y = y + 0.5f
                val dx = amp * sin(TAU * Y / lam + ph); val dy = amp * 0.5f * sin(TAU * X / (lam * 1.7f) + ph * 0.5f)
                ld15(c, at(src, (x + dx).toInt(), (y + dy).toInt()))
                val vig = when (from) {
                    0 -> sm(0.4f, 1.05f, hypot((X - scx) / (rw * 0.5f), (Y - scy) / (rh * 0.5f)))
                    1 -> sm(0.3f, 1.05f, (Y - rt) / rh)
                    2 -> sm(0.3f, 1.05f, 1f - (Y - rt) / rh)
                    3 -> sm(0.3f, 1.05f, 1f - (X - rl) / rw)
                    else -> sm(0.3f, 1.05f, (X - rl) / rw)
                }
                lmul(c, 1f + 0.15f * m, 1f - 0.15f * m, 1f - 0.3f * m)
                glow15(c, l, vig * heat * (0.6f + 0.4f * blink) * am)
            }
        },
        colors = listOf(col("color", "Heat", 0xFFFF4A1A)), clip = false,
    )
}
