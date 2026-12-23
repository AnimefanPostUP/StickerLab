package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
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

/** The layer, then its bright parts (above [th]) blurred by [r] px and added [a] strong. */
private fun Gx.bloomLight1(c: Canvas, pt: Paint, th: Float, r: Float, a: Float) {
    ctx.layer.draw(c, 0f, 0f, null)
    val k = 1f / (1f - th).coerceAtLeast(0.05f); val off = -th * k * 255f
    val s = fx.tempSurface()
    pt.reset(); pt.isFilterBitmap = true
    pt.colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(k, 0f, 0f, 0f, off, 0f, k, 0f, 0f, off, 0f, 0f, k, 0f, off, 0f, 0f, 0f, 1f, 0f)))
    ctx.layer.draw(s.canvas, 0f, 0f, pt)
    val bl = fx.blurred(s.finish(), r, true, true)
    pt.reset(); pt.isFilterBitmap = true; pt.blendMode = BlendMode.PLUS
    pt.alpha = (cl(a) * 255).toInt()
    bl.draw(c, 0f, 0f, pt)
    if (a > 1f) { pt.alpha = (cl(a - 1f) * 255).toInt(); bl.draw(c, 0f, 0f, pt) }
}

fun GenReg.light1Fx() {
    val L = ModGroup.LIGHT

    fx(
        ModType.AURA_BREATH, "Soft aura breath", L,
        "A wide faint glow that swells and shrinks with a slow pulse (Breaths: how many per loop).",
        listOf(amount(def = 0.6f), size("Reach", 0.7f), speed("Breaths / loop", 1, 6, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val br = pulse(n); val cc = col("color")
            val reach = reachOf(p("size")) * (0.55f + 0.6f * br)
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = reach * 4f)
                outPx(src, d, reach * 3.5f) { i, _, _, dd ->
                    val k = exp(-dd / reach) * amt * (0.45f + 0.55f * br)
                    if (k >= 0.01f) dst[i] = gc(cc, k)
                }
            }
        },
        colors = listOf(col("color", "Aura color", 0xFFFFE9A8)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.DOUBLE_HALO, "Double halo", L,
        "Two rings of glow in different colors at different distances from the outline.",
        listOf(amount(def = 0.8f), size("Reach", 0.5f), speed("Breaths / loop", 0, 6, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val reach = reachOf(p("size")); val c1 = col("inner"); val c2 = col("outer")
            val sw = if (sp == 0) 0f else sin(TAU * sp * t)
            val r1 = reach * (0.55f + 0.12f * sw); val r2 = reach * (1.5f - 0.15f * sw)
            val wd = reach * 0.3f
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
        ModType.GLOW_ECHO, "Glow echo", L,
        "Glow rings spawn at the edge and drift outward, fading as they go.",
        listOf(amount(def = 0.8f), size("Reach", 0.6f), speed("Echoes / loop", 1, 6, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val reach = reachOf(p("size")) * 2.2f; val cc = col("color")
            val pos = FloatArray(3); val wid = FloatArray(3); val fad = FloatArray(3)
            for (j in 0 until 3) {
                val q = fr(n * t + j / 3f)
                pos[j] = q * reach; wid[j] = reach * 0.14f * (0.6f + q) + 1f
                fad[j] = (1f - q) * sm(0f, 0.08f, q) * amt
            }
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = reach * 1.6f)
                outPx(src, d, reach * 1.5f) { i, _, _, dd ->
                    var k = 0f
                    for (j in 0 until 3) { val z = (dd - pos[j]) / wid[j]; k = max(k, exp(-z * z) * fad[j]) }
                    if (k >= 0.01f) dst[i] = gc(cc, k)
                }
            }
        },
        colors = listOf(col("color", "Echo color", 0xFF7DF9FF)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.PULSAR_RAYS, "Pulsar rays", L,
        "Thin rays burst outward from the outline in short staggered pulses.",
        listOf(amount(def = 0.9f), size("Ray length", 0.6f), n("count", "Rays", 3, 48, 18, TrackHint.PLAIN), speed("Pulses / loop", 1, 6, 2), seed()),
        pass {
            if (amt <= 0f) return@pass null
            val rays = i("count").coerceAtLeast(1); val cc = col("color")
            val lenMax = reachOf(p("size")) * 2.6f
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = lenMax * 1.05f)
                outPx(src, d, lenMax) { i, x, y, dd ->
                    val tn = turnsOf(y + 0.5f - cy, x + 0.5f - cx) * rays
                    val idx = floor(tn).toInt().coerceIn(0, rays - 1)
                    val f = tn - idx - 0.5f
                    val qr = fr(n * t + 0.4f * hash(idx, 3))
                    val grow = 1f - (1f - qr) * (1f - qr)
                    val len = lenMax * (0.45f + 0.55f * hash(idx, 5)) * grow
                    if (dd < len) {
                        val taper = 1f - dd / len
                        val wd = 0.05f + 0.28f * taper
                        val k = sm(wd, wd * 0.3f, abs(f)) * taper * (1f - qr) * amt
                        if (k >= 0.01f) dst[i] = withA(mix(cc, -1, taper * taper * 0.6f), ink(k))
                    }
                }
            }
        },
        colors = listOf(col("color", "Ray color", 0xFFFFD84A)), blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )

    fx(
        ModType.CANDY_RIM_GLOW, "Candy rim glow", L,
        "A bubblegum-pink rim just inside the edge with a soft outer fade.",
        listOf(amount(def = 0.8f), size("Rim width", 0.45f), speed("Pulses / loop", 0, 6, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val rimW = max(2f, (0.01f + p("size") * 0.07f) * u); val glowR = rimW * 2.2f
            val rim = col("rim"); val glow = col("glow")
            val br = if (sp == 0) 1f else 0.82f + 0.18f * sin(TAU * sp * t)
            PassFn { src, dst ->
                System.arraycopy(src, 0, dst, 0, src.size)
                val din = Px.distance(src, w, h, outside = false, cap = rimW * 1.5f)
                val dout = Px.distance(src, w, h, outside = true, cap = glowR * 3.5f)
                for (i in src.indices) {
                    if (A(src[i]) >= 128) {
                        val kr = cl(1f - din[i] / rimW)
                        if (kr > 0f) dst[i] = mixRgb(src[i], rim, kr * kr * amt * br)
                    } else if (dout[i] <= glowR * 3f) {
                        val k = exp(-dout[i] / glowR) * 0.7f * amt * br
                        if (k >= 0.01f) dst[i] = overPx(gc(glow, k), src[i])
                    }
                }
            }
        },
        colors = listOf(col("rim", "Rim", 0xFFFF5FA8), col("glow", "Outer glow", 0xFFFFA6D5)), clip = false,
    )

    fx(
        ModType.HOT_CORE, "Hot core", L,
        "The brightest, deepest parts bloom toward white while the edges keep their color.",
        listOf(amount(def = 0.8f), size("Core size", 0.5f), speed("Pulses / loop", 0, 6, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val coreR = max(3f, (0.04f + p("size") * 0.3f) * u); val glow = col("glow")
            val br = if (sp == 0) 1f else 0.75f + 0.25f * pulse(n)
            PassFn { src, dst ->
                System.arraycopy(src, 0, dst, 0, src.size)
                val din = Px.distance(src, w, h, outside = false, cap = coreR)
                val dout = Px.distance(src, w, h, outside = true, cap = coreR)
                for (i in src.indices) {
                    if (A(src[i]) >= 128) {
                        val k = sm(0f, 1f, din[i] / coreR) * (0.35f + 0.65f * lum(src[i])) * amt * br
                        if (k > 0.01f) dst[i] = mixRgb(src[i], -1, k)
                    } else if (dout[i] <= coreR * 0.9f) {
                        val k = exp(-dout[i] / (coreR * 0.3f)) * 0.5f * amt * br
                        if (k >= 0.01f) dst[i] = overPx(gc(glow, k), src[i])
                    }
                }
            }
        },
        colors = listOf(col("glow", "Outer glow", 0xFFFF9A3C)), clip = false,
    )

    fx(
        ModType.COLD_FIRE_AURA, "Cold fire aura", L,
        "Blue flame-shaped glow licking upward off the outline.",
        listOf(amount(def = 0.9f), size("Flame height", 0.6f), speed("Flicker", 1, 6, 2), seed()),
        pass {
            if (amt <= 0f) return@pass null
            val reach = reachOf(p("size")) * 1.4f; val sc = max(4f, 0.06f * u)
            val fl = col("flame"); val core = col("core")
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = reach * 5f)
                outPx(src, d, reach * 4f) { i, x, y, _ ->
                    val nz = loopNoise((x - frame.left) / sc, (y - frame.top) / (sc * 2.2f), n, 1.5f, 3)
                    val yy = min(h - 1, (y + reach * (0.4f + 1.6f * nz)).toInt())
                    val dd = d[yy * w + x]
                    val k = cl(exp(-dd / (reach * 0.45f)) * (0.6f + 0.8f * nz) - 0.12f) * amt
                    if (k >= 0.02f) dst[i] = withA(mix(fl, core, cl(k * 1.4f - 0.3f)), ink(k * 1.2f))
                }
            }
        },
        colors = listOf(col("flame", "Flame", 0xFF2E7BFF), col("core", "Hot core", 0xFFB8F4FF)),
        blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.GOLDEN_RIM, "Golden hour rim", L,
        "Warm, low-angle rim light on one side only (Sway: the sun creeps back and forth).",
        listOf(amount(def = 0.9f), size("Rim width", 0.45f), ang("angle", "Light from", 180f), speed("Sway", 0, 4, 0)),
        pass {
            if (amt <= 0f) return@pass null
            val rimW = max(2f, (0.01f + p("size") * 0.08f) * u); val gold = col("color")
            val a = Math.toRadians((p("angle") + (if (sp == 0) 0f else 14f * sin(TAU * sp * t))).toDouble())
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
                }
            }
        },
        colors = listOf(col("color", "Light color", 0xFFFFB347)), clip = false,
    )

    fx(
        ModType.MOON_RIM, "Moon rim", L,
        "A pale blue rim on the top edge with a dim, moonlit fill.",
        listOf(amount(def = 0.9f), size("Rim width", 0.4f), f("dim", "Dim fill", 0f, 1f, 0.4f), ang("angle", "Light from", -90f), speed("Shimmer", 0, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val rimW = max(2f, (0.008f + p("size") * 0.07f) * u); val moon = col("color"); val night = col("night")
            val dim = p("dim") * amt * 0.7f
            val a = Math.toRadians(p("angle").toDouble()); val lx = cos(a).toFloat(); val ly = sin(a).toFloat()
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
                    dst[i] = c0
                }
            }
        },
        colors = listOf(col("color", "Moonlight", 0xFFC6DCFF), col("night", "Shade", 0xFF0B1238)), clip = false,
    )

    fx(
        ModType.NEON_DUO_RIM, "Neon duo rim", L,
        "Pink light on one edge and cyan on the opposite one (Turns: the pair rotates around the element).",
        listOf(amount(def = 0.9f), size("Rim width", 0.4f), ang("angle", "Pink from", 180f), speed("Turns", -4, 4, 0)),
        pass {
            if (amt <= 0f) return@pass null
            val rimW = max(2f, (0.01f + p("size") * 0.08f) * u); val ca = col("a"); val cb = col("b")
            val a = Math.toRadians((p("angle") + 360f * sp * t).toDouble())
            val lx = cos(a).toFloat(); val ly = sin(a).toFloat()
            PassFn { src, dst ->
                System.arraycopy(src, 0, dst, 0, src.size)
                val din = Px.distance(src, w, h, outside = false, cap = rimW * 1.5f)
                val gd = Px.blur(din, w, h, max(1, (rimW * 0.25f).toInt()))
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    if (A(src[i]) < 128) continue
                    val k1 = rimAt(din, gd, x, y, rimW, lx, ly) * amt
                    val k2 = rimAt(din, gd, x, y, rimW, -lx, -ly) * amt
                    if (k1 < 0.01f && k2 < 0.01f) continue
                    var c0 = src[i]
                    if (k1 > 0.01f) c0 = mixRgb(c0, ca, cl(k1 * 1.2f))
                    if (k2 > 0.01f) c0 = mixRgb(c0, cb, cl(k2 * 1.2f))
                    dst[i] = c0
                }
            }
        },
        colors = listOf(col("a", "Edge A", 0xFFFF2E9A), col("b", "Edge B", 0xFF2EF2FF)), clip = false,
    )

    fx(
        ModType.ORB_BACKLIGHT, "Soft orb backlight", L,
        "A big blurred circle of light behind the element (Orbits: it drifts in a small circle).",
        listOf(amount(def = 0.8f), size("Orb size", 0.5f), speed("Orbits / loop", 0, 4, 1)),
        field(140) {
            if (amt <= 0f) return@field null
            val rr = (0.25f + p("size") * 1.1f) * rad
            val ox = if (sp == 0) 0f else 0.25f * rad * cos(TAU * sp * t)
            val oy = if (sp == 0) 0f else 0.25f * rad * sin(TAU * sp * t)
            val c0 = col("color"); val br = if (sp == 0) 1f else 0.88f + 0.12f * sin(TAU * n * t)
            FieldFn { x, y ->
                val dx = x - cx - ox; val dy = y - cy - oy
                val k = cl(1f - sqrt(dx * dx + dy * dy) / rr)
                gc(c0, k * k * (3f - 2f * k) * amt * br)
            }
        },
        colors = listOf(col("color", "Light color", 0xFFFFC98A)), blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )

    fx(
        ModType.WINDOW_GLOW, "Stained window glow", L,
        "Colored panes of light cast behind the element, each one flickering on its own.",
        listOf(amount(def = 0.7f), size("Window size", 0.5f), n("panes", "Panes", 2, 6, 3, TrackHint.PLAIN), ang("angle", "Slant", 15f), speed("Flickers / loop", 0, 4, 1), seed()),
        field(160) {
            if (amt <= 0f) return@field null
            val half = (0.5f + p("size") * 1.0f) * rad; val cnt = i("panes").coerceIn(1, 12)
            val cell = half * 2f / cnt; val a = Math.toRadians(p("angle").toDouble())
            val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            FieldFn { x, y ->
                val rx = x - cx; val ry = y - cy
                val lx = rx * ca + ry * sa; val ly = -rx * sa + ry * ca
                val edge = max(abs(lx), abs(ly))
                if (edge >= half) 0 else {
                    val gx = (lx + half) / cell; val gy = (ly + half) / cell
                    val ci = floor(gx).toInt().coerceIn(0, cnt - 1); val cj = floor(gy).toInt().coerceIn(0, cnt - 1)
                    val fx0 = gx - ci; val fy0 = gy - cj
                    val m = min(min(fx0, 1f - fx0), min(fy0, 1f - fy0))
                    val pane = sm(0.04f, 0.14f, m)
                    val fl = 0.65f + 0.35f * sin(TAU * (sp * t + hash(ci, cj, 2)))
                    val c0 = fromHsv(hash(ci, cj, 1), 0.6f, 1f)
                    withA(c0, ink(pane * fl * sm(half, half * 0.8f, edge) * amt))
                }
            }
        },
        blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )

    fx(
        ModType.BREATHING_BLOOM, "Breathing bloom", L,
        "Bloom strength and spread swell and relax smoothly (Breaths: how many per loop).",
        listOf(f("threshold", "Threshold", 0f, 0.95f, 0.55f, TrackHint.EXPOSURE), f("amount", "Strength", 0f, 2f, 1f), f("radius", "Radius", 0f, 1f, 0.4f, TrackHint.SOFTNESS), speed("Breaths / loop", 1, 6, 1)),
        draw { c, pt ->
            val br = pulse(n)
            val a = amt * (0.3f + 0.7f * br)
            if (a <= 0.005f) return@draw false
            bloomLight1(c, pt, p("threshold"), 1f + p("radius") * 0.06f * u * (0.6f + 0.4f * br), a); true
        },
        clip = false,
    )

    fx(
        ModType.STARLIGHT_EDGE, "Starlight edge", L,
        "Tiny four-point stars twinkle along the bright edges.",
        listOf(n("count", "Stars", 1, 40, 12, TrackHint.PLAIN), size("Star size", 0.4f), speed("Twinkles / loop", 1, 8, 2), seed()),
        draw { c, pt ->
            val src = fx.readPixels(ctx.layer)
            val cnt = i("count"); val sz = (0.015f + p("size") * 0.08f) * u; val star = col("color")
            val e = max(2, (0.012f * u).toInt())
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
                    path.moveTo(x, y - s); path.lineTo(x + s * 0.12f, y - s * 0.12f); path.lineTo(x + s, y); path.lineTo(x + s * 0.12f, y + s * 0.12f)
                    path.lineTo(x, y + s); path.lineTo(x - s * 0.12f, y + s * 0.12f); path.lineTo(x - s, y); path.lineTo(x - s * 0.12f, y - s * 0.12f); path.close()
                    fill(pt, star); c.drawPath(path, pt)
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
        ModType.HEAT_SHIMMER_GLOW, "Heat shimmer glow", L,
        "A warm glow that wavers and rises as if seen above hot air.",
        listOf(amount(def = 0.8f), size("Reach", 0.55f), f("waver", "Waver", 0f, 1f, 0.5f, TrackHint.NOISE), speed("Ripples / loop", 1, 6, 2)),
        pass {
            if (amt <= 0f) return@pass null
            val reach = reachOf(p("size")); val cc = col("color")
            val amp = reach * (0.1f + p("waver") * 0.7f); val lam = max(6f, 0.12f * u)
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = reach * 5f)
                outPx(src, d, reach * 4f) { i, x, y, _ ->
                    val xs = (x + amp * sin(TAU * (y / lam - n * t))).toInt().coerceIn(0, w - 1)
                    val ys = (y + amp * 0.4f * sin(TAU * (x / (lam * 1.4f) + n * t))).toInt().coerceIn(0, h - 1)
                    val dd = d[ys * w + xs]
                    val k = exp(-dd / reach) * amt * (0.75f + 0.25f * sin(TAU * (y / (lam * 2f) - n * t)))
                    if (k >= 0.01f) dst[i] = gc(cc, k)
                }
            }
        },
        colors = listOf(col("color", "Heat color", 0xFFFF8A2E)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.RADIOACTIVE_GLOW, "Radioactive glow", L,
        "A lime glow with slow bubbling patches of brighter and dimmer light.",
        listOf(amount(def = 0.9f), size("Reach", 0.55f), speed("Bubbling", 1, 4, 1), seed()),
        pass {
            if (amt <= 0f) return@pass null
            val reach = reachOf(p("size")); val cc = col("color")
            val sc = max(4f, 0.05f * u); val sc2 = max(3f, 0.025f * u)
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = reach * 5f)
                outPx(src, d, reach * 4f) { i, x, y, dd ->
                    val e = exp(-dd / reach)
                    val fx = x - frame.left; val fy = y - frame.top
                    val nz = loopNoise(fx / sc, fy / sc, n, 1.5f, 1)
                    val bub = sm(0.66f, 0.8f, loopNoise(fx / sc2, fy / sc2, n, 1.5f, 5))
                    val k = e * (0.5f + 0.9f * nz + 0.5f * bub) * amt
                    if (k >= 0.01f) dst[i] = withA(mix(cc, -1, bub * 0.55f), ink(k))
                }
            }
        },
        colors = listOf(col("color", "Glow", 0xFF8CFF1A)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.SPECTRAL_GLOW, "Spectral glow", L,
        "A pale, ghostly outline glow that flickers unevenly and drops out now and then.",
        listOf(amount(def = 0.8f), size("Reach", 0.55f), speed("Flickers / loop", 1, 8, 3), seed()),
        pass {
            if (amt <= 0f) return@pass null
            val reach = reachOf(p("size")); val cc = col("color")
            val fl = cl(0.62f + 0.5f * tnoise(n, 0.17f))
            val drop = if (hash(step(n * 6), 2) < 0.2f) 0.35f else 1f
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = reach * 5f)
                outPx(src, d, reach * 4f) { i, x, y, dd ->
                    val tn = turnsOf(y + 0.5f - cy, x + 0.5f - cx)
                    val local = 0.5f + 0.5f * sin(TAU * (tn * 3f + n * t))
                    val k = exp(-dd / reach) * (0.35f + 0.65f * local) * fl * drop * amt
                    if (k >= 0.01f) dst[i] = gc(cc, k)
                }
            }
        },
        colors = listOf(col("color", "Ghost color", 0xFFD6F0FF)), blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )

    fx(
        ModType.ENERGY_SHIELD_GLOW, "Energy shield glow", L,
        "A hexagon-patterned bubble of energy ringing the element, its cells pulsing one by one.",
        listOf(amount(def = 0.9f), size("Shield distance", 0.5f), f("cell", "Cell size", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Pulses / loop", 1, 6, 1), seed()),
        pass {
            if (amt <= 0f) return@pass null
            val reach = reachOf(p("size")); val d0 = reach * 0.9f; val wb = reach * 0.35f
            val cs = max(6f, (0.03f + p("cell") * 0.1f) * u)
            val cc = col("color"); val ce = col("edge")
            val maxD = d0 + wb * 3f
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, outside = true, cap = maxD + 2f)
                outPx(src, d, maxD) { i, x, y, dd ->
                    val z = (dd - d0) / wb
                    val shell = exp(-z * z)
                    val fill = exp(-dd / reach) * 0.22f
                    val px = x + 0.5f; val py = y + 0.5f
                    val q = (0.57735f * px - 0.33333f * py) / cs; val r0 = 0.66667f * py / cs
                    var rq = Math.round(q); var rr = Math.round(r0); val rs = Math.round(-q - r0)
                    val dq = abs(rq - q); val dr = abs(rr - r0); val ds = abs(rs + q + r0)
                    if (dq > dr && dq > ds) rq = -rr - rs else if (dr > ds) rr = -rq - rs
                    val hx = cs * 1.73205f * (rq + rr * 0.5f); val hy = cs * 1.5f * rr
                    val lx = abs(px - hx) / cs; val ly = abs(py - hy) / cs
                    val m = max(lx, lx * 0.5f + ly * 0.866f)
                    val line = sm(0.746f, 0.866f, m)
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
        ModType.SHADOW_SPIN, "Shadow spin", L,
        "A hard shadow that orbits the element like a sundial (Turns: laps per loop).",
        listOf(amount(def = 0.85f), f("distance", "Length", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Turns", -4, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val a = TAU * sp * t
            val len = p("distance") * 0.12f * u * (0.75f + 0.25f * cos(2f * a))
            if (len < 1f) return@pass null
            val steps = (len / 2.5f).toInt().coerceIn(3, 24)
            val sx = len * cos(a) / steps; val sy = len * sin(a) / steps
            val sc = withA(col("color"), ink(A(col("color")) / 255f * amt))
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    if (A(src[i]) >= 128) continue
                    for (s in 1..steps) {
                        if (A(at(src, (x - sx * s).toInt(), (y - sy * s).toInt())) >= 128) { dst[i] = sc; break }
                    }
                }
            }
        },
        colors = listOf(col("color", "Shadow", 0xCC101020)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.DUSK_SHADOW, "Stretched dusk shadow", L,
        "A very long soft shadow that lengthens as the light lowers, then shortens again.",
        listOf(amount(def = 0.7f), f("distance", "Max length", 0f, 1f, 0.6f, TrackHint.WIDTH), ang("angle", "Shadow direction", 20f), speed("Dusks / loop", 1, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val len = (0.05f + p("distance") * 0.6f) * u * (0.3f + 0.7f * pulse(n))
            if (len < 2f) return@pass null
            val steps = 24; val invS = 1f / steps
            val a = Math.toRadians(p("angle").toDouble())
            val sx = len * cos(a).toFloat() * invS; val sy = len * sin(a).toFloat() * invS
            val sc = col("color"); val ka = A(sc) / 255f * amt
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
                    if (k > 0.01f) dst[i] = withA(sc, ink(k * k * (3f - 2f * k) * ka))
                }
            }
        },
        colors = listOf(col("color", "Shadow", 0xFF1A1030)), blend = ModBlend.BEHIND, clip = false,
    )
}
