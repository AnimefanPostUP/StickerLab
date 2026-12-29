package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Light, set 1 (20): auras, halos, rim lights, backlights, bloom, stars and long shadows.
 * Glows are passes over the distance to the outline; everything loops by whole repeats of t.
 */

/** A multiplier setting: × [min]..[max], 1 = as the effect draws it by default. */
internal fun GenReg.scaleBy(key: String, label: String, min: Float = 0.3f, max: Float = 2.5f) = f(key, label, min, max, 1f, TrackHint.PLAIN, "×%.2f")

/** This setting, shown only while [test] holds for the effect's values. */
internal fun ParamSpec.shownWhen(test: ((String) -> Float) -> Boolean) = copy(visible = test)

/** Glow reach in pixels for a 0..1 "size" setting, relative to the element. */
private fun Gx.reachOf(s: Float) = max(2f, (0.02f + s * 0.14f) * u)

/** [c] with its own alpha scaled by [k] (0..1). */
private fun Gx.gc(c: Int, k: Float) = withA(c, ink(k * A(c) / 255f))

/** Calls [body] for every pixel that is not part of the shape and closer than [maxD] to it. */
private inline fun Gx.outPx(src: IntArray, d: FloatArray, maxD: Float, body: (Int, Int, Int, Float) -> Unit) {
    for (y in 0 until h) for (x in 0 until w) {
        val i = y * w + x
        if (A(src[i]) >= 128) continue
        val dd = d[i]
        if (dd > maxD) continue
        body(i, x, y, dd)
    }
}

/**
 * Rim light (0..1) at an inside pixel: strongest on edges that face the light at ([lx], [ly]) (unit, screen),
 * fading over [rimW] px from the edge. [din] = inside distance, [gd] = a smoothed copy of it for the slope.
 */
private fun Gx.rimAt(din: FloatArray, gd: FloatArray, x: Int, y: Int, rimW: Float, lx: Float, ly: Float): Float {
    val d0 = din[y * w + x]
    if (d0 <= 0f || d0 >= rimW) return 0f
    val gx = gd[y * w + min(w - 1, x + 1)] - gd[y * w + max(0, x - 1)]
    val gy = gd[min(h - 1, y + 1) * w + x] - gd[max(0, y - 1) * w + x]
    val l = sqrt(gx * gx + gy * gy)
    if (l < 1e-3f) return 0f
    val facing = (-gx * lx - gy * ly) / l
    val prof = 1f - d0 / rimW
    return prof * prof * sm(0.1f, 0.8f, facing)
}

/** The other light of the neon pair, "apart" from the one at [a] (opposite at 180°). */
internal fun Gx.secondLight1(a: Double): FloatArray {
    val b = a + Math.toRadians(p("apart").toDouble())
    return if (p("apart") >= 180f) floatArrayOf(-cos(a).toFloat(), -sin(a).toFloat()) else floatArrayOf(cos(b).toFloat(), sin(b).toFloat())
}

/** The orbiting shadow: where it points now (radians), and its length there (1 = as set). */
internal fun Gx.spinAngle1() = TAU * sp * t + Math.toRadians(p("angle").toDouble()).toFloat()
internal fun Gx.spinLength1(a: Float): Float { val o = p("oval"); return (0.75f + (0.25f - o)) + o * cos(2f * a) }

/** The breath of the soft aura (0..1): how far it goes down is "depth". */
internal fun Gx.auraBreath1(): Float { val d = p("depth"); val b = pulse(n); return if (d >= 1f) b else 1f - (1f - b) * d }

/** The layer, then its bright parts (above [th]) blurred by [r] px, tinted [tint] and added [a] strong. */
private fun Gx.bloomLight1(c: Canvas, pt: Paint, th: Float, r: Float, a: Float, tint: Int) {
    ctx.layer.draw(c, 0f, 0f, null)
    val k = 1f / (1f - th).coerceAtLeast(0.05f); val off = -th * k * 255f
    val s = fx.tempSurface()
    pt.reset(); pt.isFilterBitmap = true
    pt.colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
        k * rf(tint), 0f, 0f, 0f, off * rf(tint), 0f, k * gf(tint), 0f, 0f, off * gf(tint), 0f, 0f, k * bf(tint), 0f, off * bf(tint), 0f, 0f, 0f, 1f, 0f,
    )))
    ctx.layer.draw(s.canvas, 0f, 0f, pt)
    val bl = fx.blurred(s.finish(), r, true, true)
    pt.reset(); pt.isFilterBitmap = true; pt.blendMode = BlendMode.PLUS
    pt.alpha = (cl(a) * 255).toInt()
    bl.draw(c, 0f, 0f, pt)
    if (a > 1f) { pt.alpha = (cl(a - 1f) * 255).toInt(); bl.draw(c, 0f, 0f, pt) }
}

fun GenReg.light1Fx() {
    val L = EffectGroup.LIGHT

    fx(
        EffectType.AURA_BREATH, "Soft aura breath", L,
        "A wide faint glow that swells and shrinks with a slow pulse (Breaths: how many per loop).",
        listOf(amount(def = 0.6f), size("Reach", 0.7f), speed("Breaths / loop", 1, 6, 1), f("depth", "Breath depth", 0f, 1f, 1f), f("mix", "Fade to second color", 0f, 1f, 0f)),
        pass {
            if (amt <= 0f) return@pass null
            val br = auraBreath1(); val cc = col("color"); val far = col("far"); val mx = p("mix")
            val reach = reachOf(p("size")) * (0.55f + 0.6f * br)
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = reach * 4f)
                outPx(src, d, reach * 3.5f) { i, _, _, dd ->
                    val k = exp(-dd / reach) * amt * (0.45f + 0.55f * br)
                    if (k >= 0.01f) dst[i] = gc(if (mx > 0f) mix(cc, far, mx * cl(dd / (reach * 2f))) else cc, k)
                }
            }
        },
        colors = listOf(col("color", "Aura color", 0xFFFFE9A8), col("far", "Outer color", 0xFFFF5CA8)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.DOUBLE_HALO, "Double halo", L,
        "Two rings of glow in different colors at different distances from the outline.",
        listOf(amount(def = 0.8f), size("Reach", 0.5f), speed("Breaths / loop", 0, 6, 1), scaleBy("gap", "Outer ring distance", 0.5f, 2.5f), scaleBy("width", "Ring thickness", 0.3f, 2.5f)),
        pass {
            if (amt <= 0f) return@pass null
            val reach = reachOf(p("size")); val c1 = col("inner"); val c2 = col("outer")
            val sw = if (sp == 0) 0f else sin(TAU * sp * t)
            val r1 = reach * (0.55f + 0.12f * sw); val r2 = reach * (1.5f * p("gap") - 0.15f * sw)
            val wd = reach * 0.3f * p("width")
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = (r2 + wd * 3f))
                outPx(src, d, r2 + wd * 3f) { i, _, _, dd ->
                    val z1 = (dd - r1) / wd; val z2 = (dd - r2) / wd
                    val k1 = exp(-z1 * z1) * amt; val k2 = exp(-z2 * z2) * amt
                    if (k1 >= 0.01f || k2 >= 0.01f) dst[i] = overPx(gc(c2, k2), gc(c1, k1))
                }
            }
        },
        colors = listOf(col("inner", "Inner ring", 0xFFFFD36E), col("outer", "Outer ring", 0xFF6EC8FF)),
        blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.GLOW_ECHO, "Glow echo", L,
        "Glow rings spawn at the edge and drift outward, fading as they go.",
        listOf(amount(def = 0.8f), size("Reach", 0.6f), speed("Echoes / loop", 1, 6, 1), n("rings", "Rings", 1, 8, 3, TrackHint.PLAIN), scaleBy("width", "Ring thickness", 0.3f, 2.5f), ch("way", "Rings move", 0, "Outward", "Inward")),
        pass {
            if (amt <= 0f) return@pass null
            val reach = reachOf(p("size")) * 2.2f; val cc = col("color")
            val rings = i("rings").coerceIn(1, 8); val thick = p("width"); val inward = i("way") == 1
            val pos = FloatArray(rings); val wid = FloatArray(rings); val fad = FloatArray(rings)
            for (j in 0 until rings) {
                val q = fr(n * t + j / rings.toFloat())
                pos[j] = (if (inward) 1f - q else q) * reach; wid[j] = reach * 0.14f * (0.6f + q) * thick + 1f
                fad[j] = (1f - q) * sm(0f, 0.08f, q) * amt
            }
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = reach * 1.6f)
                outPx(src, d, reach * 1.5f) { i, _, _, dd ->
                    var k = 0f
                    for (j in 0 until rings) { val z = (dd - pos[j]) / wid[j]; k = max(k, exp(-z * z) * fad[j]) }
                    if (k >= 0.01f) dst[i] = gc(cc, k)
                }
            }
        },
        colors = listOf(col("color", "Echo color", 0xFF7DF9FF)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.PULSAR_RAYS, "Pulsar rays", L,
        "Thin rays burst outward from the outline in short staggered pulses.",
        listOf(amount(def = 0.9f), size("Ray length", 0.6f), n("count", "Rays", 3, 48, 18, TrackHint.PLAIN), speed("Pulses / loop", 1, 6, 2), seed(), scaleBy("width", "Ray thickness", 0.3f, 1.5f), f("core", "White core", 0f, 1f, 0.6f), f("stagger", "Stagger", 0f, 1f, 0.4f)),
        pass {
            if (amt <= 0f) return@pass null
            val rays = i("count").coerceAtLeast(1); val cc = col("color"); val wide = p("width"); val core = p("core"); val stagger = p("stagger")
            val lenMax = reachOf(p("size")) * 2.6f
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = lenMax * 1.05f)
                outPx(src, d, lenMax) { i, x, y, dd ->
                    val tn = turnsOf(y + 0.5f - cy, x + 0.5f - cx) * rays
                    val idx = floor(tn).toInt().coerceIn(0, rays - 1)
                    val f = tn - idx - 0.5f
                    val qr = fr(n * t + stagger * hash(idx, 3))
                    val grow = 1f - (1f - qr) * (1f - qr)
                    val len = lenMax * (0.45f + 0.55f * hash(idx, 5)) * grow
                    if (dd < len) {
                        val taper = 1f - dd / len
                        val wd = (0.05f + 0.28f * taper) * wide
                        val k = sm(wd, wd * 0.3f, abs(f)) * taper * (1f - qr) * amt
                        if (k >= 0.01f) dst[i] = withA(mix(cc, -1, taper * taper * core), ink(k))
                    }
                }
            }
        },
        colors = listOf(col("color", "Ray color", 0xFFFFD84A)), blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )

    fx(
        EffectType.CANDY_RIM_GLOW, "Candy rim glow", L,
        "A bubblegum-pink rim just inside the edge with a soft outer fade.",
        listOf(amount(def = 0.8f), size("Rim width", 0.45f), speed("Pulses / loop", 0, 6, 1), n("stripes", "Candy stripes", 0, 60, 0, TrackHint.PLAIN), f("outer", "Outer glow", 0f, 1f, 0.7f), scaleBy("spread", "Glow reach", 0.3f, 2.5f)),
        pass {
            if (amt <= 0f) return@pass null
            val rimW = max(2f, (0.01f + p("size") * 0.07f) * u); val glowR = rimW * 2.2f * p("spread")
            val rim = col("rim"); val glow = col("glow"); val stripes = i("stripes"); val stripe = col("stripe"); val outer = p("outer")
            val br = if (sp == 0) 1f else 0.82f + 0.18f * sin(TAU * sp * t)
            PassFn { src, dst ->
                System.arraycopy(src, 0, dst, 0, src.size)
                val din = Px.distance(src, w, h, outside = false, cap = rimW * 1.5f)
                val dout = Px.distance(src, w, h, outside = true, cap = glowR * 3.5f)
                for (i in src.indices) {
                    if (A(src[i]) >= 128) {
                        val kr = cl(1f - din[i] / rimW)
                        if (kr > 0f) {
                            val on = stripes > 0 && fr(turnsOf(i / w + 0.5f - cy, i % w + 0.5f - cx) * stripes + din[i] / rimW * 0.5f - sp * t) < 0.5f
                            dst[i] = mixRgb(src[i], if (on) stripe else rim, kr * kr * amt * br)
                        }
                    } else if (dout[i] <= glowR * 3f) {
                        val k = exp(-dout[i] / glowR) * outer * amt * br
                        if (k >= 0.01f) dst[i] = overPx(gc(glow, k), src[i])
                    }
                }
            }
        },
        colors = listOf(col("rim", "Rim", 0xFFFF5FA8), col("glow", "Outer glow", 0xFFFFA6D5), col("stripe", "Stripes", 0xFFFFFFFF)), clip = false,
    )

    fx(
        EffectType.HOT_CORE, "Hot core", L,
        "The brightest, deepest parts bloom toward white while the edges keep their color.",
        listOf(amount(def = 0.8f), size("Core size", 0.5f), speed("Pulses / loop", 0, 6, 1), f("halo", "Outer glow", 0f, 1f, 0.5f)),
        pass {
            if (amt <= 0f) return@pass null
            val coreR = max(3f, (0.04f + p("size") * 0.3f) * u); val glow = col("glow"); val core = col("core"); val halo = p("halo")
            val br = if (sp == 0) 1f else 0.75f + 0.25f * pulse(n)
            PassFn { src, dst ->
                System.arraycopy(src, 0, dst, 0, src.size)
                val din = Px.distance(src, w, h, outside = false, cap = coreR)
                val dout = Px.distance(src, w, h, outside = true, cap = coreR)
                for (i in src.indices) {
                    if (A(src[i]) >= 128) {
                        val k = sm(0f, 1f, din[i] / coreR) * (0.35f + 0.65f * lum(src[i])) * amt * br
                        if (k > 0.01f) dst[i] = mixRgb(src[i], core, k)
                    } else if (dout[i] <= coreR * 0.9f) {
                        val k = exp(-dout[i] / (coreR * 0.3f)) * halo * amt * br
                        if (k >= 0.01f) dst[i] = overPx(gc(glow, k), src[i])
                    }
                }
            }
        },
        colors = listOf(col("glow", "Outer glow", 0xFFFF9A3C), col("core", "Core", 0xFFFFFFFF)), clip = false,
    )

    fx(
        EffectType.COLD_FIRE_AURA, "Cold fire aura", L,
        "Blue flame-shaped glow licking upward off the outline.",
        listOf(amount(def = 0.9f), size("Flame height", 0.6f), speed("Flicker", 1, 6, 2), seed(), ang("angle", "Flames lean", 0f), scaleBy("wide", "Flame width", 0.4f, 3f)),
        pass {
            if (amt <= 0f) return@pass null
            val reach = reachOf(p("size")) * 1.4f; val sc = max(4f, 0.06f * u) * p("wide")
            val fl = col("flame"); val core = col("core")
            val la = Math.toRadians(p("angle").toDouble()); val dx = -sin(la).toFloat(); val dy = cos(la).toFloat()
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = reach * 5f)
                outPx(src, d, reach * 4f) { i, x, y, _ ->
                    val nz = loopNoise((x - frame.left) / sc, (y - frame.top) / (sc * 2.2f), n, 1.5f, 3)
                    val far = reach * (0.4f + 1.6f * nz)
                    val dd = d[(y + far * dy).toInt().coerceIn(0, h - 1) * w + (x + far * dx).toInt().coerceIn(0, w - 1)]
                    val k = cl(exp(-dd / (reach * 0.45f)) * (0.6f + 0.8f * nz) - 0.12f) * amt
                    if (k >= 0.02f) dst[i] = withA(mix(fl, core, cl(k * 1.4f - 0.3f)), ink(k * 1.2f))
                }
            }
        },
        colors = listOf(col("flame", "Flame", 0xFF2E7BFF), col("core", "Hot core", 0xFFB8F4FF)),
        blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.GOLDEN_RIM, "Golden hour rim", L,
        "Warm, low-angle rim light on one side only (Sway: the sun creeps back and forth).",
        listOf(amount(def = 0.9f), size("Rim width", 0.45f), ang("angle", "Light from", 180f), speed("Sway", 0, 4, 0), f("swing", "Sway angle", 0f, 180f, 14f, TrackHint.ANGLE, "%.0f°").shownWhen { it("speed") > 0f }, f("shade", "Shadow side", 0f, 1f, 0f)),
        pass {
            if (amt <= 0f) return@pass null
            val rimW = max(2f, (0.01f + p("size") * 0.08f) * u); val gold = col("color"); val dark = col("dark"); val shade = p("shade")
            val a = Math.toRadians((p("angle") + (if (sp == 0) 0f else p("swing") * sin(TAU * sp * t))).toDouble())
            val lx = cos(a).toFloat(); val ly = sin(a).toFloat()
            PassFn { src, dst ->
                System.arraycopy(src, 0, dst, 0, src.size)
                val din = Px.distance(src, w, h, outside = false, cap = rimW * 1.5f)
                val gd = Px.blur(din, w, h, max(1, (rimW * 0.25f).toInt()))
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    if (A(src[i]) < 128) continue
                    val k = rimAt(din, gd, x, y, rimW, lx, ly) * amt
                    if (k > 0.01f) dst[i] = mixRgb(src[i], gold, cl(k * 1.15f))
                    if (shade > 0f) dst[i] = mixRgb(dst[i], dark, rimAt(din, gd, x, y, rimW, -lx, -ly) * amt * shade)
                }
            }
        },
        colors = listOf(col("color", "Light color", 0xFFFFB347), col("dark", "Shadow side", 0xFF2A1240)), clip = false,
    )

    fx(
        EffectType.MOON_RIM, "Moon rim", L,
        "A pale blue rim on the top edge with a dim, moonlit fill.",
        listOf(amount(def = 0.9f), size("Rim width", 0.4f), f("dim", "Dim fill", 0f, 1f, 0.4f), ang("angle", "Light from", -90f), speed("Shimmer", 0, 4, 1), f("swing", "Light swings", 0f, 180f, 0f, TrackHint.ANGLE, "%.0f°").shownWhen { it("speed") > 0f }, f("back", "Light from behind", 0f, 1f, 0f)),
        pass {
            if (amt <= 0f) return@pass null
            val rimW = max(2f, (0.008f + p("size") * 0.07f) * u); val moon = col("color"); val night = col("night"); val back = p("back")
            val dim = p("dim") * amt * 0.7f
            val a = Math.toRadians((p("angle") + p("swing") * sin(TAU * sp * t)).toDouble()); val lx = cos(a).toFloat(); val ly = sin(a).toFloat()
            val shim = if (sp == 0) 1f else 0.88f + 0.12f * sin(TAU * sp * t)
            PassFn { src, dst ->
                System.arraycopy(src, 0, dst, 0, src.size)
                val din = Px.distance(src, w, h, outside = false, cap = rimW * 1.5f)
                val gd = Px.blur(din, w, h, max(1, (rimW * 0.25f).toInt()))
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    if (A(src[i]) < 128) continue
                    var c0 = mixRgb(src[i], night, dim)
                    val k = rimAt(din, gd, x, y, rimW, lx, ly) * amt * shim
                    if (k > 0.01f) c0 = mixRgb(c0, moon, cl(k * 1.1f))
                    if (back > 0f) c0 = mixRgb(c0, moon, rimAt(din, gd, x, y, rimW, -lx, -ly) * amt * shim * back)
                    dst[i] = c0
                }
            }
        },
        colors = listOf(col("color", "Moonlight", 0xFFC6DCFF), col("night", "Shade", 0xFF0B1238)), clip = false,
    )

    fx(
        EffectType.NEON_DUO_RIM, "Neon duo rim", L,
        "Pink light on one edge and cyan on the opposite one (Turns: the pair rotates around the element).",
        listOf(amount(def = 0.9f), size("Rim width", 0.4f), ang("angle", "Pink from", 180f), speed("Turns", -4, 4, 0), f("apart", "Lights apart", 0f, 180f, 180f, TrackHint.ANGLE, "%.0f°"), f("dim", "Darken the rest", 0f, 1f, 0f)),
        pass {
            if (amt <= 0f) return@pass null
            val rimW = max(2f, (0.01f + p("size") * 0.08f) * u); val ca = col("a"); val cb = col("b")
            val a = Math.toRadians((p("angle") + 360f * sp * t).toDouble())
            val lx = cos(a).toFloat(); val ly = sin(a).toFloat()
            val o = secondLight1(a); val dim = p("dim") * amt; val shade = col("shade")
            PassFn { src, dst ->
                System.arraycopy(src, 0, dst, 0, src.size)
                val din = Px.distance(src, w, h, outside = false, cap = rimW * 1.5f)
                val gd = Px.blur(din, w, h, max(1, (rimW * 0.25f).toInt()))
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    if (A(src[i]) < 128) continue
                    val k1 = rimAt(din, gd, x, y, rimW, lx, ly) * amt
                    val k2 = rimAt(din, gd, x, y, rimW, o[0], o[1]) * amt
                    if (k1 < 0.01f && k2 < 0.01f && dim <= 0f) continue
                    var c0 = if (dim > 0f) mixRgb(src[i], shade, dim) else src[i]
                    if (k1 > 0.01f) c0 = mixRgb(c0, ca, cl(k1 * 1.2f))
                    if (k2 > 0.01f) c0 = mixRgb(c0, cb, cl(k2 * 1.2f))
                    dst[i] = c0
                }
            }
        },
        colors = listOf(col("a", "Edge A", 0xFFFF2E9A), col("b", "Edge B", 0xFF2EF2FF), col("shade", "Dark", 0xFF0A0620)), clip = false,
    )

    fx(
        EffectType.ORB_BACKLIGHT, "Soft orb backlight", L,
        "A big blurred circle of light behind the element (Orbits: it drifts in a small circle).",
        listOf(amount(def = 0.8f), size("Orb size", 0.5f), speed("Orbits / loop", 0, 4, 1), f("orbit", "Orbit size", 0f, 1f, 0.25f, TrackHint.WIDTH).shownWhen { it("speed") > 0f }, f("edge", "Hard edge", 0f, 0.95f, 0f), f("mix", "Fade to second color", 0f, 1f, 0f)),
        field(140) {
            if (amt <= 0f) return@field null
            val rr = (0.25f + p("size") * 1.1f) * rad
            val ox = if (sp == 0) 0f else p("orbit") * rad * cos(TAU * sp * t)
            val oy = if (sp == 0) 0f else p("orbit") * rad * sin(TAU * sp * t)
            val c0 = col("color"); val far = col("far"); val mx = p("mix"); val hard = 1f - p("edge"); val br = if (sp == 0) 1f else 0.88f + 0.12f * sin(TAU * n * t)
            FieldFn { x, y ->
                val dx = x - cx - ox; val dy = y - cy - oy
                val q = sqrt(dx * dx + dy * dy) / rr
                val k = cl((1f - q) / hard)
                gc(if (mx > 0f) mix(c0, far, mx * cl(q)) else c0, k * k * (3f - 2f * k) * amt * br)
            }
        },
        colors = listOf(col("color", "Light color", 0xFFFFC98A), col("far", "Outer color", 0xFFFF3D9A)), blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )

    fx(
        EffectType.WINDOW_GLOW, "Stained window glow", L,
        "Colored panes of light cast behind the element, each one flickering on its own.",
        listOf(amount(def = 0.7f), size("Window size", 0.5f), n("panes", "Panes", 2, 6, 3, TrackHint.PLAIN), ang("angle", "Slant", 15f), speed("Flickers / loop", 0, 4, 1), seed(), ch("shape", "Window", 0, "Square", "Round", "Arched", "Diamond"), f("vivid", "Color strength", 0f, 1f, 0.6f, TrackHint.SATURATION), f("flicker", "Flicker depth", 0f, 0.5f, 0.35f)),
        field(160) {
            if (amt <= 0f) return@field null
            val half = (0.5f + p("size") * 1.0f) * rad; val cnt = i("panes").coerceIn(1, 12)
            val cell = half * 2f / cnt; val a = Math.toRadians(p("angle").toDouble())
            val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val shape = i("shape"); val vivid = p("vivid"); val deep = p("flicker"); val base = 0.65f + (0.35f - deep)
            FieldFn { x, y ->
                val rx = x - cx; val ry = y - cy
                val lx = rx * ca + ry * sa; val ly = -rx * sa + ry * ca
                val edge = when {
                    shape == 1 || (shape == 2 && ly < 0f) -> sqrt(lx * lx + ly * ly)
                    shape == 3 -> abs(lx) + abs(ly)
                    else -> max(abs(lx), abs(ly))
                }
                if (edge >= half) 0 else {
                    val gx = (lx + half) / cell; val gy = (ly + half) / cell
                    val ci = floor(gx).toInt().coerceIn(0, cnt - 1); val cj = floor(gy).toInt().coerceIn(0, cnt - 1)
                    val fx0 = gx - ci; val fy0 = gy - cj
                    val m = min(min(fx0, 1f - fx0), min(fy0, 1f - fy0))
                    val pane = sm(0.04f, 0.14f, m)
                    val fl = base + deep * sin(TAU * (sp * t + hash(ci, cj, 2)))
                    val c0 = fromHsv(hash(ci, cj, 1), vivid, 1f)
                    withA(c0, ink(pane * fl * sm(half, half * 0.8f, edge) * amt))
                }
            }
        },
        blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )

    fx(
        EffectType.BREATHING_BLOOM, "Breathing bloom", L,
        "Bloom strength and spread swell and relax smoothly (Breaths: how many per loop).",
        listOf(f("threshold", "Threshold", 0f, 0.95f, 0.55f, TrackHint.EXPOSURE), f("amount", "Strength", 0f, 2f, 1f), f("radius", "Radius", 0f, 1f, 0.4f, TrackHint.SOFTNESS), speed("Breaths / loop", 1, 6, 1), f("rest", "Lowest strength", 0f, 1f, 0.3f)),
        draw { c, pt ->
            val br = pulse(n)
            val a = amt * (p("rest") + (0.7f + (0.3f - p("rest"))) * br)
            if (a <= 0.005f) return@draw false
            bloomLight1(c, pt, p("threshold"), 1f + p("radius") * 0.06f * u * (0.6f + 0.4f * br), a, col("color")); true
        },
        colors = listOf(col("color", "Bloom tint", 0xFFFFFFFF)), clip = false,
    )

    fx(
        EffectType.STARLIGHT_EDGE, "Starlight edge", L,
        "Tiny four-point stars twinkle along the bright edges.",
        listOf(n("count", "Stars", 1, 40, 12, TrackHint.PLAIN), size("Star size", 0.4f), speed("Twinkles / loop", 1, 8, 2), seed(), ch("shape", "Star", 0, "4 points", "6 points", "8 points", "Dots"), scaleBy("thick", "Ray thickness", 0.3f, 4f), ang("turn", "Turn", 0f).shownWhen { it("shape") < 2.5f }),
        draw { c, pt ->
            val src = fx.readPixels(ctx.layer)
            val cnt = i("count"); val sz = (0.015f + p("size") * 0.08f) * u; val star = col("color")
            val e = max(2, (0.012f * u).toInt())
            val shape = i("shape"); val iw = 0.12f * p("thick"); val turn = p("turn")
            val path = Path(); var found = 0; var k = 0; var drew = false
            while (found < cnt && k < cnt * 60) {
                val x = bounds.left + hash(k, 1) * bounds.width(); val y = bounds.top + hash(k, 2) * bounds.height()
                k++
                val xi = x.toInt(); val yi = y.toInt()
                val v = at(src, xi, yi)
                if (A(v) < 200 || lum(v) < 0.5f) continue
                if (A(at(src, xi - e, yi)) >= 128 && A(at(src, xi + e, yi)) >= 128 && A(at(src, xi, yi - e)) >= 128 && A(at(src, xi, yi + e)) >= 128) continue
                val ph = fr(n * t + hash(k, 3))
                val sn = sin(PIF * ph)
                val s = sz * sn * sn
                if (s > 0.5f) {
                    path.reset()
                    if (shape == 3) path.addCircle(x, y, s * iw * 2f, Path.Direction.CW)
                    else if (shape > 0) star(path, x, y, s, if (shape == 1) 6 else 8, min(0.95f, iw * 1.4f))
                    else {
                    path.moveTo(x, y - s); path.lineTo(x + s * iw, y - s * iw); path.lineTo(x + s, y); path.lineTo(x + s * iw, y + s * iw)
                    path.lineTo(x, y + s); path.lineTo(x - s * iw, y + s * iw); path.lineTo(x - s, y); path.lineTo(x - s * iw, y - s * iw); path.close()
                    }
                    fill(pt, star)
                    if (turn != 0f) { c.save(); c.rotate(turn, x, y); c.drawPath(path, pt); c.restore() } else c.drawPath(path, pt)
                    c.drawCircle(x, y, s * 0.15f, pt)
                    drew = true
                }
                found++
            }
            drew
        },
        colors = listOf(col("color", "Star color", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
    )

    fx(
        EffectType.HEAT_SHIMMER_GLOW, "Heat shimmer glow", L,
        "A warm glow that wavers and rises as if seen above hot air.",
        listOf(amount(def = 0.8f), size("Reach", 0.55f), f("waver", "Waver", 0f, 1f, 0.5f, TrackHint.NOISE), speed("Ripples / loop", 1, 6, 2), scaleBy("wave", "Ripple length", 0.3f, 3f), f("mix", "Fade to second color", 0f, 1f, 0f)),
        pass {
            if (amt <= 0f) return@pass null
            val reach = reachOf(p("size")); val cc = col("color")
            val amp = reach * (0.1f + p("waver") * 0.7f); val lam = max(6f, 0.12f * u) * p("wave"); val far = col("far"); val mx = p("mix")
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = reach * 5f)
                outPx(src, d, reach * 4f) { i, x, y, _ ->
                    val xs = (x + amp * sin(TAU * (y / lam - n * t))).toInt().coerceIn(0, w - 1)
                    val ys = (y + amp * 0.4f * sin(TAU * (x / (lam * 1.4f) + n * t))).toInt().coerceIn(0, h - 1)
                    val dd = d[ys * w + xs]
                    val k = exp(-dd / reach) * amt * (0.75f + 0.25f * sin(TAU * (y / (lam * 2f) - n * t)))
                    if (k >= 0.01f) dst[i] = gc(if (mx > 0f) mix(cc, far, mx * cl(dd / (reach * 2f))) else cc, k)
                }
            }
        },
        colors = listOf(col("color", "Heat color", 0xFFFF8A2E), col("far", "Outer color", 0xFFE01B5A)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.RADIOACTIVE_GLOW, "Radioactive glow", L,
        "A lime glow with slow bubbling patches of brighter and dimmer light.",
        listOf(amount(def = 0.9f), size("Reach", 0.55f), speed("Bubbling", 1, 4, 1), seed(), scaleBy("bubbles", "Bubble strength", 0f, 2.5f), scaleBy("scale", "Patch size", 0.4f, 3f)),
        pass {
            if (amt <= 0f) return@pass null
            val reach = reachOf(p("size")); val cc = col("color")
            val sc = max(4f, 0.05f * u) * p("scale"); val sc2 = max(3f, 0.025f * u) * p("scale"); val bk = p("bubbles"); val hot = col("hot")
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = reach * 5f)
                outPx(src, d, reach * 4f) { i, x, y, dd ->
                    val e = exp(-dd / reach)
                    val fx = x - frame.left; val fy = y - frame.top
                    val nz = loopNoise(fx / sc, fy / sc, n, 1.5f, 1)
                    val bub = sm(0.66f, 0.8f, loopNoise(fx / sc2, fy / sc2, n, 1.5f, 5)) * bk
                    val k = e * (0.5f + 0.9f * nz + 0.5f * bub) * amt
                    if (k >= 0.01f) dst[i] = withA(mix(cc, hot, bub * 0.55f), ink(k))
                }
            }
        },
        colors = listOf(col("color", "Glow", 0xFF8CFF1A), col("hot", "Bubbles", 0xFFFFFFFF)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.SPECTRAL_GLOW, "Spectral glow", L,
        "A pale, ghostly outline glow that flickers unevenly and drops out now and then.",
        listOf(amount(def = 0.8f), size("Reach", 0.55f), speed("Flickers / loop", 1, 8, 3), seed(), n("lobes", "Bright patches", 0, 10, 3, TrackHint.PLAIN), f("drops", "Dropouts", 0f, 1f, 0.2f)),
        pass {
            if (amt <= 0f) return@pass null
            val reach = reachOf(p("size")); val cc = col("color"); val lobes = i("lobes").toFloat()
            val fl = cl(0.62f + 0.5f * tnoise(n, 0.17f))
            val drop = if (hash(step(n * 6), 2) < p("drops")) 0.35f else 1f
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = reach * 5f)
                outPx(src, d, reach * 4f) { i, x, y, dd ->
                    val tn = turnsOf(y + 0.5f - cy, x + 0.5f - cx)
                    val local = 0.5f + 0.5f * sin(TAU * (tn * lobes + n * t))
                    val k = exp(-dd / reach) * (0.35f + 0.65f * local) * fl * drop * amt
                    if (k >= 0.01f) dst[i] = gc(cc, k)
                }
            }
        },
        colors = listOf(col("color", "Ghost color", 0xFFD6F0FF)), blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )

    fx(
        EffectType.ENERGY_SHIELD_GLOW, "Energy shield glow", L,
        "A hexagon-patterned bubble of energy ringing the element, its cells pulsing one by one.",
        listOf(amount(def = 0.9f), size("Shield distance", 0.5f), f("cell", "Cell size", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Pulses / loop", 1, 6, 1), seed(), ch("pattern", "Pattern", 0, "Hexagons", "Squares", "Plain"), scaleBy("band", "Shield thickness", 0.3f, 2.5f), scaleBy("haze", "Inner haze", 0f, 3f)),
        pass {
            if (amt <= 0f) return@pass null
            val reach = reachOf(p("size")); val d0 = reach * 0.9f; val wb = reach * 0.35f * p("band"); val pat = i("pattern"); val haze = p("haze")
            val cs = max(6f, (0.03f + p("cell") * 0.1f) * u)
            val cc = col("color"); val ce = col("edge")
            val maxD = d0 + wb * 3f
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = maxD + 2f)
                outPx(src, d, maxD) { i, x, y, dd ->
                    val z = (dd - d0) / wb
                    val shell = exp(-z * z)
                    val fill = exp(-dd / reach) * 0.22f * haze
                    val px = x + 0.5f; val py = y + 0.5f
                    val q = (0.57735f * px - 0.33333f * py) / cs; val r0 = 0.66667f * py / cs
                    var rq = Math.round(q); var rr = Math.round(r0); val rs = Math.round(-q - r0)
                    val dq = abs(rq - q); val dr = abs(rr - r0); val ds = abs(rs + q + r0)
                    if (dq > dr && dq > ds) rq = -rr - rs else if (dr > ds) rr = -rq - rs
                    val hx = cs * 1.73205f * (rq + rr * 0.5f); val hy = cs * 1.5f * rr
                    val lx = abs(px - hx) / cs; val ly = abs(py - hy) / cs
                    val m = max(lx, lx * 0.5f + ly * 0.866f)
                    var line = sm(0.746f, 0.866f, m)
                    if (pat == 1) {
                        val sx = px / (cs * 1.6f); val sy = py / (cs * 1.6f)
                        rq = floor(sx).toInt(); rr = floor(sy).toInt()
                        line = sm(0.746f, 0.866f, max(abs(sx - rq - 0.5f), abs(sy - rr - 0.5f)) * 1.732f)
                    } else if (pat == 2) { rq = 0; rr = 0; line = 0f }
                    val fl = 0.5f + 0.5f * sin(TAU * (sp * t + hash(rq, rr, 3)))
                    val k = (fill + shell * (0.25f + 0.75f * fl * (0.4f + 0.6f * line))) * amt
                    if (k >= 0.01f) dst[i] = withA(mix(cc, ce, line), ink(k))
                }
            }
        },
        colors = listOf(col("color", "Shield", 0xFF3DB8FF), col("edge", "Cell edges", 0xFFC8F4FF)),
        blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.SHADOW_SPIN, "Shadow spin", L,
        "A hard shadow that orbits the element like a sundial (Turns: laps per loop).",
        listOf(amount(def = 0.85f), f("distance", "Length", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Turns", -4, 4, 1), ang("angle", "Start angle", 0f), f("fade", "Fade out", 0f, 1f, 0f), f("oval", "Longer sideways", 0f, 0.5f, 0.25f)),
        pass {
            if (amt <= 0f) return@pass null
            val a = spinAngle1()
            val len = p("distance") * 0.12f * u * spinLength1(a)
            if (len < 1f) return@pass null
            val steps = (len / 2.5f).toInt().coerceIn(3, 24)
            val sx = len * cos(a) / steps; val sy = len * sin(a) / steps
            val fd = p("fade")
            val sc = withA(col("color"), ink(A(col("color")) / 255f * amt))
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    if (A(src[i]) >= 128) continue
                    for (s in 1..steps) {
                        if (A(at(src, (x - sx * s).toInt(), (y - sy * s).toInt())) >= 128) { dst[i] = if (fd > 0f) fade(sc, 1f - fd * s / steps) else sc; break }
                    }
                }
            }
        },
        colors = listOf(col("color", "Shadow", 0xCC101020)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.DUSK_SHADOW, "Stretched dusk shadow", L,
        "A very long soft shadow that lengthens as the light lowers, then shortens again.",
        listOf(amount(def = 0.7f), f("distance", "Max length", 0f, 1f, 0.6f, TrackHint.WIDTH), ang("angle", "Shadow direction", 20f), speed("Dusks / loop", 1, 4, 1), f("swing", "Swings around", 0f, 120f, 0f, TrackHint.ANGLE, "%.0f°"), f("mix", "Fade to second color", 0f, 1f, 0f)),
        pass {
            if (amt <= 0f) return@pass null
            val len = (0.05f + p("distance") * 0.6f) * u * (0.3f + 0.7f * pulse(n))
            if (len < 2f) return@pass null
            val steps = 24; val invS = 1f / steps
            val a = Math.toRadians((p("angle") + p("swing") * sin(TAU * n * t)).toDouble())
            val sx = len * cos(a).toFloat() * invS; val sy = len * sin(a).toFloat() * invS
            val far = col("far"); val mx = p("mix"); val sc = col("color"); val ka = A(sc) / 255f * amt
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    if (A(src[i]) >= 128) continue
                    var k = 0f
                    for (s in 1..steps) {
                        val fall = 1f - s * invS
                        if (k >= fall) break
                        val v = A(at(src, (x - sx * s).toInt(), (y - sy * s).toInt()))
                        if (v > 0) k = max(k, v / 255f * fall)
                    }
                    if (k > 0.01f) dst[i] = withA(if (mx > 0f) mix(sc, far, mx * (1f - k)) else sc, ink(k * k * (3f - 2f * k) * ka))
                }
            }
        },
        colors = listOf(col("color", "Shadow", 0xFF1A1030), col("far", "Far end", 0xFFFF6A3D)), blend = ModBlend.BEHIND, clip = false,
    )
}
