package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Light, batch 3A: shadows (passes) and light shafts (fields). Sizes follow [elem], the element's
 * own size, so they keep their proportions when the element is small. Each pass computes its
 * per-frame numbers in an internal function that its GPU port (anim/GpuBatch3.kt) reads too.
 */

/** The element's size in pixels: the longer side of its bounds. */
internal val Gx.elem: Float get() = max(8f, max(bounds.width(), bounds.height()))

/** Golden-spiral disc taps (unit radius), the same ones the shaders compute. */
private val TAPS = FloatArray(48) { k ->
    val i = k / 2; val r = sqrt((i + 0.5f) / 24f); val a = i * 2.399963f
    if (k % 2 == 0) r * cos(a) else r * sin(a)
}

private fun Gx.alphaOf(src: IntArray) = FloatArray(src.size) { (src[it] ushr 24) / 255f }

/** Alpha at a layer point (bilinear, 0 outside). */
private fun Gx.al(a: FloatArray, x: Float, y: Float): Float {
    val px = x - 0.5f; val py = y - 0.5f
    if (px <= -1f || py <= -1f || px >= w || py >= h) return 0f
    val x0 = floor(px).toInt(); val y0 = floor(py).toInt()
    val fx = px - x0; val fy = py - y0
    var v = 0f
    if (y0 >= 0) {
        if (x0 >= 0) v += a[y0 * w + x0] * (1f - fx) * (1f - fy)
        if (x0 + 1 < w) v += a[y0 * w + x0 + 1] * fx * (1f - fy)
    }
    if (y0 + 1 < h) {
        if (x0 >= 0) v += a[(y0 + 1) * w + x0] * (1f - fx) * fy
        if (x0 + 1 < w) v += a[(y0 + 1) * w + x0 + 1] * fx * fy
    }
    return v
}

/** Alpha averaged over a disc of radius [r] (24 taps). */
private fun Gx.soft(a: FloatArray, x: Float, y: Float, r: Float): Float {
    var s = 0f
    for (i in 0 until 24) s += al(a, x + TAPS[i * 2] * r, y + TAPS[i * 2 + 1] * r)
    return s / 24f
}

/** [c] at alpha [k] (0..1) times its own. */
private fun Gx.tint(c: Int, k: Float) = withA(c, ink(k * A(c) / 255f))

private fun rad(deg: Float) = Math.toRadians(deg.toDouble()).toFloat()

/** dx, dy per copy, copies, strength. */
internal fun Gx.stackedV(): FloatArray {
    val step = elem * (0.025f + p("distance") * 0.11f) * (0.72f + 0.28f * cos(TAU * sp * t))
    val a = rad(p("angle"))
    return floatArrayOf(cos(a) * step, sin(a) * step, i("count").toFloat(), amt)
}

/** Panel center x, y, half width, half height; shadow dx, dy, softness, corner radius. */
internal fun Gx.cutoutV(): FloatArray {
    val e = elem
    val half = 0.5f * (1.18f + p("size") * 0.6f)
    val a = rad(p("angle") + 30f * sin(TAU * sp * t))
    val d = e * (0.05f + p("distance") * 0.35f)
    return floatArrayOf(
        bounds.centerX() - e * 0.05f, bounds.centerY() - e * 0.04f, max(3f, bounds.width() * half + e * 0.03f), max(3f, bounds.height() * half),
        cos(a) * d, sin(a) * d, max(1f, e * 0.025f), e * 0.09f,
    )
}

/** Bottom line y, band height sampled, horizontal spread, thickness, center x. */
internal fun Gx.contactV(): FloatArray {
    val e = elem
    val br = 1f + 0.12f * sin(TAU * sp * t)
    return floatArrayOf(bounds.bottom, bounds.height() * 0.3f, max(1f, e * (0.02f + p("size") * 0.14f) * br), max(1.5f, e * (0.02f + p("thick") * 0.09f)), bounds.centerX())
}

/** Rise in px, shadow scale, floor y, softness, strength, center x, center y. */
internal fun Gx.floatingV(): FloatArray {
    val e = elem
    val q = if (sp == 0) 0.5f else 0.5f - 0.5f * cos(TAU * sp * t)
    val rise = q * p("lift") * e * 0.3f
    val k = q * cl(p("lift") * 1.5f)
    return floatArrayOf(rise, 1f - 0.5f * k, bounds.bottom + e * 0.035f, e * (0.015f + 0.07f * k), amt * (0.9f - 0.4f * k), bounds.centerX(), bounds.centerY())
}

/** dx, dy, blur radius, strength, saturation. */
internal fun Gx.colorShadowV(): FloatArray {
    val a = rad(p("angle") + 35f * sin(TAU * sp * t))
    val d = elem * (0.03f + p("distance") * 0.25f)
    return floatArrayOf(cos(a) * d, sin(a) * d, max(1f, elem * (0.01f + p("size") * 0.14f)), amt, 1f + p("vivid") * 1.5f)
}

/** Block size, grid origin x, y, step x, y (in blocks), steps, strength. */
internal fun Gx.pixelShadowV(): FloatArray {
    val px = max(3f, floor(elem * (0.02f + p("size") * 0.08f) + 0.5f))
    val corner = i("corner")
    val most = 1f + floor(elem * (0.04f + p("distance") * 0.3f) / px)
    val len = if (sp == 0) most else max(1f, floor(most * (0.65f + 0.35f * sin(TAU * sp * t)) + 0.5f))
    return floatArrayOf(px, bounds.left, bounds.top, if (corner == 1 || corner == 3) -1f else 1f, if (corner >= 2) -1f else 1f, min(16f, len), amt)
}

/** dx, dy, line width, dash count round the outline, stroke row spacing, march phase, strength. */
internal fun Gx.dashedV(): FloatArray {
    val e = elem
    val a = rad(p("angle"))
    val d = e * (0.04f + p("distance") * 0.3f)
    val dash = max(5f, e * (0.04f + p("size") * 0.1f))
    return floatArrayOf(cos(a) * d, sin(a) * d, max(1.3f, e * 0.016f), max(6f, floor(TAU * e * 0.5f / dash)), max(4f, e * 0.075f), sp * t, amt)
}

/** dx, dy, line spacing, line phase, cross hatch, strength. */
internal fun Gx.hatchV(): FloatArray {
    val e = elem
    val a = rad(p("angle") + 8f * sin(TAU * sp * t))
    val d = e * (0.04f + p("distance") * 0.3f)
    return floatArrayOf(cos(a) * d, sin(a) * d, max(3.5f, e * (0.03f + p("size") * 0.09f)), sp * t, p("cross"), amt)
}

/** Occlusion radius, strength, crease weight. */
internal fun Gx.aoV(): FloatArray = floatArrayOf(max(2f, elem * (0.02f + p("size") * 0.12f)), amt * (0.88f + 0.12f * sin(TAU * sp * t)), p("creases") * 4f)

/** Wrap radius, light direction x, y, strength. */
internal fun Gx.wrapV(): FloatArray {
    val a = rad(p("angle")) + TAU * sp * t
    return floatArrayOf(max(2f, elem * (0.02f + p("size") * 0.12f)), cos(a), sin(a), amt)
}

/** Direction x, y back to the light's side, length, angular spread, strength. */
internal fun Gx.penumbraV(): FloatArray {
    val a = rad(p("angle") + 10f * sin(TAU * sp * t))
    return floatArrayOf(a, elem * (0.1f + p("distance") * 0.55f), rad(4f + p("soft") * 24f), amt)
}

/** Pivot x, y, scale, offset x, y, softness, wall light radius, strength, lamp flicker, wall center x, y. */
internal fun Gx.castV(): FloatArray {
    val e = elem
    val sway = sin(TAU * sp * t)
    val ox = e * (p("shift") - 0.5f) * 0.9f + e * 0.05f * sway
    val oy = -e * 0.02f
    return floatArrayOf(
        bounds.centerX(), bounds.bottom, 1.2f + p("size") * 0.7f + 0.04f * sway, ox, oy, max(1f, e * 0.02f),
        e * 0.95f, amt, 0.93f + 0.07f * tnoise(3 * n, 1.3f) * (if (sp == 0) 0f else 1f), bounds.centerX() + ox * 0.5f, bounds.centerY() - e * 0.1f,
    )
}

/** Mirror line y, reach, ripple, strength, ripple wavelength, phase. */
internal fun Gx.floorV(): FloatArray {
    val e = elem
    return floatArrayOf(bounds.bottom + e * 0.01f, max(4f, bounds.height() * (0.2f + p("size") * 0.8f)), p("ripple"), amt, max(3f, e * 0.04f), sp * t)
}

internal fun GenReg.batch3AFx() {
    val L = ModGroup.LIGHT
    fx(
        ModType.STACKED_SHADOWS, "Stacked shadows", L,
        "Several offset flat shadows in fading colors (Fans: how often they spread out and back per loop).",
        listOf(amount(def = 0.95f), f("distance", "Spacing", 0f, 1f, 0.5f, TrackHint.WIDTH), n("count", "Copies", 2, 6, 4, TrackHint.PLAIN), ang("angle", "Direction", 40f), speed("Fans / loop", 0, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = stackedV(); val c1 = col("near"); val c2 = col("far"); val count = v[2].toInt()
            val cols = IntArray(count) { mix(c1, c2, it / max(1f, count - 1f)) }
            PassFn { src, dst ->
                val a = alphaOf(src)
                for (y in 0 until h) for (x in 0 until w) {
                    var r = 0f; var g = 0f; var b = 0f; var sa = 0f
                    for (k in 1..count) {
                        val s = al(a, x + 0.5f - v[0] * k, y + 0.5f - v[1] * k) * v[3] * (1f - 0.1f * (k - 1))
                        if (s <= 0f) continue
                        val m = (1f - sa) * s; val cc = cols[k - 1]
                        r += rf(cc) * m; g += gf(cc) * m; b += bf(cc) * m; sa += m
                        if (sa > 0.99f) break
                    }
                    if (sa > 0.004f) dst[y * w + x] = rgb(ink(sa), r / sa, g / sa, b / sa)
                }
            }
        },
        colors = listOf(col("near", "Near shadow", 0xFFFF4D8D), col("far", "Far shadow", 0xFF3B1C8C)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.CUTOUT_SHADOW, "Cutout shadow", L,
        "A paper card behind the element catches its shadow; whatever misses the card is cut away.",
        listOf(amount(def = 0.7f), f("distance", "Distance", 0f, 1f, 0.5f, TrackHint.WIDTH), f("size", "Card size", 0f, 1f, 0.35f, TrackHint.WIDTH), ang("angle", "Shadow direction", 40f), speed("Swings / loop", 0, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = cutoutV(); val panel = col("panel"); val sc = col("color")
            PassFn { src, dst ->
                val a = alphaOf(src)
                for (y in 0 until h) for (x in 0 until w) {
                    val qx = abs(x + 0.5f - v[0]) - (v[2] - v[7]); val qy = abs(y + 0.5f - v[1]) - (v[3] - v[7])
                    val mx = max(qx, 0f); val my = max(qy, 0f)
                    val sd = sqrt(mx * mx + my * my) + min(max(qx, qy), 0f) - v[7]
                    val cov = cl(0.5f - sd)
                    if (cov <= 0f) continue
                    val sh = soft(a, x + 0.5f - v[4], y + 0.5f - v[5], v[6]) * amt
                    dst[y * w + x] = fade(mixRgb(panel, sc, sh), cov)
                }
            }
        },
        colors = listOf(col("panel", "Card", 0xFFF3E9D2), col("color", "Shadow", 0xFF3A2A55)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.CONTACT_SHADOW, "Contact shadow", L,
        "A tight dark smudge right under the bottom edge, grounding the element.",
        listOf(amount(def = 0.85f), f("size", "Spread", 0f, 1f, 0.4f, TrackHint.WIDTH), f("thick", "Thickness", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Breaths / loop", 0, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = contactV(); val sc = col("color")
            PassFn { src, dst ->
                val a = alphaOf(src)
                val cov = FloatArray(w) { x ->
                    var sum = 0f; var ws = 0f
                    for (k in -4..4) {
                        val wt = 5f - abs(k)
                        val xx = v[4] + (x + 0.5f - v[4]) / 1.08f + k * v[2] * 0.25f
                        var m = 0f
                        for (j in 0 until 8) m = max(m, al(a, xx, v[0] - v[1] * j / 7f) * (1f - 0.075f * j))
                        sum += m * wt; ws += wt
                    }
                    sum / ws
                }
                val y0 = max(0, (v[0] - v[3] * 3f).toInt()); val y1 = min(h - 1, (v[0] + v[3] * 3f).toInt() + 1)
                for (y in y0..y1) {
                    val d = (y + 0.5f - v[0]) / v[3]
                    val prof = exp(-d * d * (if (d < 0f) 0.5f else 1.2f))
                    for (x in 0 until w) {
                        val k = cl(cov[x] * prof * 1.5f) * amt
                        if (k > 0.004f) dst[y * w + x] = tint(sc, k)
                    }
                }
            }
        },
        colors = listOf(col("color", "Shadow", 0xFF120A1C)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.FLOATING_SHADOW, "Floating shadow", L,
        "The element bobs up and down over a soft floor shadow that shrinks as it rises.",
        listOf(amount(def = 0.8f), f("lift", "Lift", 0f, 1f, 0.55f, TrackHint.WIDTH), speed("Bobs / loop", 0, 6, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = floatingV(); val sc = col("color")
            PassFn { src, dst ->
                val a = alphaOf(src)
                for (y in 0 until h) for (x in 0 until w) {
                    val qx = v[5] + (x + 0.5f - v[5]) / v[1]
                    val qy = v[6] + (y + 0.5f - v[2]) / (0.17f * v[1])
                    var sh = 0f
                    if (qy > -v[3] * 8f && qy < h + v[3] * 8f) sh = soft(a, qx, qy, v[3] * 3f) * v[4]
                    val el = Px.sample(src, w, h, x + 0.5f, y + 0.5f + v[0])
                    if (sh > 0.004f) dst[y * w + x] = overPx(el, tint(sc, sh)) else if (el ushr 24 != 0) dst[y * w + x] = el
                }
            }
        },
        colors = listOf(col("color", "Shadow", 0xFF140C24)), clip = false,
    )

    fx(
        ModType.COLOR_SHADOW, "Color shadow", L,
        "A soft shadow made of the image's own colors instead of black.",
        listOf(amount(def = 0.95f), f("distance", "Distance", 0f, 1f, 0.55f, TrackHint.WIDTH), f("size", "Softness", 0f, 1f, 0.4f, TrackHint.SOFTNESS), f("vivid", "Vivid", 0f, 1f, 0.6f, TrackHint.SATURATION), ang("angle", "Direction", 55f), speed("Swings / loop", 0, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = colorShadowV()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    var r = 0f; var g = 0f; var b = 0f; var sa = 0f
                    for (i in 0 until 24) {
                        val s = Px.sample(src, w, h, x + 0.5f - v[0] + TAPS[i * 2] * v[2], y + 0.5f - v[1] + TAPS[i * 2 + 1] * v[2])
                        val al = (s ushr 24) / 255f
                        if (al <= 0f) continue
                        r += rf(s) * al; g += gf(s) * al; b += bf(s) * al; sa += al
                    }
                    if (sa < 0.05f) continue
                    r /= sa; g /= sa; b /= sa
                    val l = 0.299f * r + 0.587f * g + 0.114f * b
                    dst[y * w + x] = rgb(ink(sa / 24f * v[3] * 1.3f), (l + (r - l) * v[4]) * 0.88f, (l + (g - l) * v[4]) * 0.88f, (l + (b - l) * v[4]) * 0.88f)
                }
            }
        },
        blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.PIXEL_SHADOW, "Hard pixel shadow", L,
        "A crisp stair-step shadow of flat square blocks (Steps: how often it grows and shrinks).",
        listOf(amount(def = 1f), f("distance", "Length", 0f, 1f, 0.45f, TrackHint.WIDTH), f("size", "Block size", 0f, 1f, 0.4f, TrackHint.WIDTH), ch("corner", "Falls to", 0, "Down right", "Down left", "Up right", "Up left"), speed("Steps / loop", 0, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = pixelShadowV(); val sc = col("color")
            val px = v[0]; val len = v[5].toInt()
            PassFn { src, dst ->
                val a = alphaOf(src)
                for (y in 0 until h) for (x in 0 until w) {
                    val bx = floor((x + 0.5f - v[1]) / px); val by = floor((y + 0.5f - v[2]) / px)
                    for (k in 1..len) {
                        if (al(a, v[1] + (bx - v[3] * k + 0.5f) * px, v[2] + (by - v[4] * k + 0.5f) * px) >= 0.5f) {
                            dst[y * w + x] = tint(sc, v[6])
                            break
                        }
                    }
                }
            }
        },
        colors = listOf(col("color", "Shadow", 0xFF2B1B5E)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.DASHED_SHADOW, "Dashed shadow", L,
        "A shadow drawn like a technical drawing: a marching dashed outline filled with short strokes.",
        listOf(amount(def = 1f), f("distance", "Distance", 0f, 1f, 0.45f, TrackHint.WIDTH), f("size", "Dash length", 0f, 1f, 0.4f, TrackHint.WIDTH), ang("angle", "Direction", 40f), speed("March / loop", -6, 6, 2)),
        pass {
            if (amt <= 0f) return@pass null
            val v = dashedV(); val sc = col("color")
            val lw = v[2]; val spc = v[4]
            PassFn { src, dst ->
                val a = alphaOf(src)
                for (y in 0 until h) for (x in 0 until w) {
                    val qx = x + 0.5f - v[0]; val qy = y + 0.5f - v[1]
                    if (al(a, qx, qy) < 0.5f) continue
                    val edge = al(a, qx + lw, qy) < 0.5f || al(a, qx - lw, qy) < 0.5f || al(a, qx, qy + lw) < 0.5f || al(a, qx, qy - lw) < 0.5f
                    var k = 0f
                    if (edge) {
                        if (fr(turnsOf(qy - bounds.centerY(), qx - bounds.centerX()) * v[3] - v[5]) < 0.62f) k = 1f
                    } else {
                        val row = floor(y / spc)
                        val line = abs(y + 0.5f - (row + 0.5f) * spc) < lw * 0.55f
                        if (line && fr(x / (spc * 2f) + row * 0.5f - v[5]) < 0.6f) k = 0.85f
                    }
                    if (k > 0f) dst[y * w + x] = tint(sc, k * v[6])
                }
            }
        },
        colors = listOf(col("color", "Ink", 0xFF10163A)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.HATCHED_SHADOW, "Hatched shadow", L,
        "Sliding diagonal hatch lines fill the shadow area.",
        listOf(amount(def = 1f), f("distance", "Distance", 0f, 1f, 0.5f, TrackHint.WIDTH), f("size", "Line spacing", 0f, 1f, 0.3f, TrackHint.WIDTH), b("cross", "Cross hatch", false), ang("angle", "Direction", 45f), speed("Slide / loop", -6, 6, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = hatchV(); val sc = col("color"); val spc = v[2]
            PassFn { src, dst ->
                val a = alphaOf(src)
                for (y in 0 until h) for (x in 0 until w) {
                    val s = al(a, x + 0.5f - v[0], y + 0.5f - v[1])
                    if (s <= 0f) continue
                    var k = cl(0.5f + (0.21f - abs(fr((x + y + 1f) * 0.7071f / spc - v[3]) - 0.5f)) * spc)
                    if (v[4] > 0.5f) k = max(k, cl(0.5f + (0.17f - abs(fr((x - y) * 0.7071f / spc + v[3]) - 0.5f)) * spc))
                    k = max(k, 0.12f) * s * v[5]
                    if (k > 0.004f) dst[y * w + x] = tint(sc, k)
                }
            }
        },
        colors = listOf(col("color", "Ink", 0xFF17103A)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.FAKE_AO, "Ambient occlusion fake", L,
        "Darkens creases, color seams and the tight rim of the shape for a rounded, grounded look.",
        listOf(amount(def = 0.85f), f("size", "Radius", 0f, 1f, 0.45f, TrackHint.WIDTH), f("creases", "Creases", 0f, 1f, 0.6f), speed("Breaths / loop", 0, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = aoV(); val sc = col("color")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val s = src[i]
                    if (s ushr 24 == 0) continue
                    var sa = 0f; var sl = 0f
                    for (k in 0 until 24) {
                        val q = Px.sample(src, w, h, x + 0.5f + TAPS[k * 2] * v[0], y + 0.5f + TAPS[k * 2 + 1] * v[0])
                        val al = (q ushr 24) / 255f
                        sa += al; sl += lum(q) * al
                    }
                    val edge = cl((1f - sa / 24f) * 1.9f)
                    val crease = if (sa > 0.01f) cl((sl / sa - lum(s)) * v[2]) else 0f
                    val occ = cl(edge + crease) * v[1]
                    dst[i] = if (occ > 0f) rgb(A(s), rf(s) * (1f - occ * (1f - rf(sc))), gf(s) * (1f - occ * (1f - gf(sc))), bf(s) * (1f - occ * (1f - bf(sc)))) else s
                }
            }
        },
        colors = listOf(col("color", "Shade", 0xFF2A1438)),
    )

    fx(
        ModType.LIGHT_WRAP, "Light wrap", L,
        "Colored background light bleeds around the edge and onto the element (Turns: the light circles it).",
        listOf(amount(def = 0.9f), f("size", "Wrap width", 0f, 1f, 0.5f, TrackHint.WIDTH), ang("angle", "Light from", -40f), speed("Turns / loop", -3, 3, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = wrapV(); val c1 = col("color"); val c2 = col("other")
            PassFn { src, dst ->
                val a = alphaOf(src)
                val inv = 1f / (elem * 0.5f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val s = src[i]
                    val cov = soft(a, x + 0.5f, y + 0.5f, v[0])
                    if (s ushr 24 == 0 && cov <= 0.01f) continue
                    val side = cl(0.5f + 0.8f * ((x + 0.5f - bounds.centerX()) * v[1] + (y + 0.5f - bounds.centerY()) * v[2]) * inv)
                    val lc = mix(c2, c1, side)
                    val str = (0.25f + 0.75f * side) * v[3]
                    val edge = cl((1f - cov) * 2.2f) * str
                    val el = if (s ushr 24 == 0) 0 else rgb(A(s), 1f - (1f - rf(s)) * (1f - rf(lc) * edge), 1f - (1f - gf(s)) * (1f - gf(lc) * edge), 1f - (1f - bf(s)) * (1f - bf(lc) * edge))
                    val spill = cl(cov * 2.2f) * str * 0.8f
                    dst[i] = if (spill > 0.004f) overPx(el, withA(lc, ink(spill))) else el
                }
            }
        },
        colors = listOf(col("color", "Light", 0xFFFFF0B0), col("other", "Far side light", 0xFF4FB8FF)), clip = false,
    )

    fx(
        ModType.SOFT_PENUMBRA, "Soft penumbra", L,
        "A cast shadow that is sharp near the element and blurs more the farther it reaches.",
        listOf(amount(def = 0.85f), f("distance", "Length", 0f, 1f, 0.55f, TrackHint.WIDTH), f("soft", "Light size", 0f, 1f, 0.6f, TrackHint.SOFTNESS), ang("angle", "Shadow direction", 35f), speed("Sways / loop", 0, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = penumbraV(); val sc = col("color"); val len = v[1]
            val dx = FloatArray(7) { cos(v[0] + (it - 3) / 3f * v[2]) }; val dy = FloatArray(7) { sin(v[0] + (it - 3) / 3f * v[2]) }
            PassFn { src, dst ->
                val a = alphaOf(src)
                val reach = len * 1.05f
                for (y in 0 until h) for (x in 0 until w) {
                    val px = x + 0.5f; val py = y + 0.5f
                    if (px < bounds.left - reach || px > bounds.right + reach || py < bounds.top - reach || py > bounds.bottom + reach) continue
                    if (a[y * w + x] >= 0.99f) continue
                    var sum = 0f
                    for (r in 0 until 7) {
                        for (s in 1..20) {
                            val d = len * s / 20f
                            val q = al(a, px - dx[r] * d, py - dy[r] * d)
                            if (q >= 0.5f) { sum += 1f - 0.7f * s / 20f; break }
                        }
                    }
                    if (sum > 0f) dst[y * w + x] = tint(sc, sum / 7f * v[3])
                }
            }
        },
        colors = listOf(col("color", "Shadow", 0xFF160C30)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.CAST_WALL, "Cast silhouette wall", L,
        "A lamp throws a large dark silhouette onto a lit patch of wall behind the element.",
        listOf(amount(def = 0.8f), size("Shadow size", 0.45f), f("shift", "Side", 0f, 1f, 0.8f, TrackHint.PLAIN), speed("Sways / loop", 0, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = castV(); val light = col("light"); val sc = col("color")
            PassFn { src, dst ->
                val a = alphaOf(src)
                for (y in 0 until h) for (x in 0 until w) {
                    val px = x + 0.5f; val py = y + 0.5f
                    val gx = (px - v[9]) / v[6]; val gy = (py - v[10]) / v[6]
                    val glow = exp(-(gx * gx + gy * gy) * (gx * gx + gy * gy)) * v[8] * A(light) / 255f
                    val sh = soft(a, v[0] + (px - v[0] - v[3]) / v[2], v[1] + (py - v[1] - v[4]) / v[2], v[5]) * v[7]
                    val wall = glow * (1f - sh)
                    val sa = sh + wall
                    if (sa > 0.004f) dst[y * w + x] = rgb(ink(sa), (rf(light) * wall + rf(sc) * sh) / sa, (gf(light) * wall + gf(sc) * sh) / sa, (bf(light) * wall + bf(sc) * sh) / sa)
                }
            }
        },
        colors = listOf(col("light", "Wall light", 0xFFFFCB7A), col("color", "Silhouette", 0xFF24101C)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.FLOOR_REFLECT_BLUR, "Reflection floor blur", L,
        "A mirrored copy below that ripples, fades and blurs the farther it gets from the floor line.",
        listOf(amount(def = 0.75f), size("Reflection length", 0.6f), f("ripple", "Ripple", 0f, 1f, 0.25f), speed("Ripples / loop", 0, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = floorV()
            PassFn { src, dst ->
                val y0 = max(0, v[0].toInt())
                for (y in y0 until h) {
                    val d = y + 0.5f - v[0]
                    if (d < 0f || d >= v[1]) continue
                    val k = d / v[1]
                    val fall = (1f - k) * sqrt(1f - k) * v[3]
                    val br = d * 0.14f
                    val shift = sin(d / v[4] - TAU * v[5]) * v[2] * d * 0.14f
                    for (x in 0 until w) {
                        var r = 0f; var g = 0f; var b = 0f; var sa = 0f
                        for (i in 0 until 24) {
                            val s = Px.sample(src, w, h, x + 0.5f + shift + TAPS[i * 2] * br, v[0] - d + TAPS[i * 2 + 1] * br)
                            val al = (s ushr 24) / 255f
                            if (al <= 0f) continue
                            r += rf(s) * al; g += gf(s) * al; b += bf(s) * al; sa += al
                        }
                        if (sa > 0.05f) dst[y * w + x] = rgb(ink(sa / 24f * fall), r / sa, g / sa, b / sa)
                    }
                }
            }
        },
        blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        ModType.BEAMS_DUST, "Window beams dust", L,
        "Three slanted shafts from a window pane, with bright specks floating in them.",
        listOf(amount(def = 0.8f), size("Beam width", 0.45f), ang("angle", "Beam angle", 55f), speed("Drift / loop", 0, 3, 1), seed()),
        field(300) {
            if (amt <= 0f) return@field null
            val e = elem; val a = rad(p("angle")); val ca = cos(a); val sa = sin(a)
            val gap = e * (0.18f + p("size") * 0.26f); val half = gap * 0.33f
            val cell = max(6f, e * 0.11f); val dot = max(1.4f, cell * 0.17f)
            val color = col("color")
            val bx = bounds.centerX(); val by = bounds.centerY()
            FieldFn { x, y ->
                val dx = x - bx; val dy = y - by
                val s = dx * ca + dy * sa; val v = -dx * sa + dy * ca
                val k = floor(v / gap + 0.5f)
                if (abs(k) > 1.5f) return@FieldFn 0
                var beam = sm(half, half * 0.55f, abs(v - k * gap))
                if (beam <= 0f) return@FieldFn 0
                val fade = 1f - sm(e * 0.55f, e * 1.3f, s)
                beam *= fade * (0.8f + 0.2f * sin(v / e * 70f) * sin(v / e * 23f + 2f))
                // specks on a grid that slides one cell per turn and wobbles
                val gx = s / cell - sp * t; val gy = v / cell
                val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
                val id = if (sp == 0) ix else Math.floorMod(ix, abs(sp))
                val h1 = hash(id, iy); var spark = 0f
                if (h1 < 0.45f) {
                    val ph = TAU * (sp * t + hash(id, iy, 2))
                    val ox = (gx - ix - 0.5f) * cell - cos(ph) * cell * 0.2f
                    val oy = (gy - iy - 0.5f) * cell - sin(ph) * cell * 0.2f
                    spark = sm(dot * 1.5f, dot * 0.4f, sqrt(ox * ox + oy * oy)) * (0.65f + 0.35f * sin(ph * 2f))
                }
                val al = cl(beam * (0.45f + spark * 1.4f) * amt)
                withA(mix(color, -1, spark), ink(al))
            }
        },
        colors = listOf(col("color", "Light color", 0xFFFFDE96)), blend = ModBlend.SCREEN, clip = false,
    )

    fx(
        ModType.WATER_SHAFTS, "Underwater shafts", L,
        "Wavering shafts of blue-green light falling from the surface above.",
        listOf(amount(def = 0.8f), size("Depth", 0.55f), speed("Waves / loop", 0, 4, 1), seed()),
        field(240) {
            if (amt <= 0f) return@field null
            val e = elem; val color = col("color")
            val ox = bounds.centerX(); val oy = bounds.top - e * 4f
            val deep = bounds.top + e * (0.5f + p("size") * 1.2f)
            val s1 = hash(1) * 6f; val s2 = hash(2) * 6f; val s3 = hash(3) * 6f
            val ph = TAU * sp * t
            FieldFn { x, y ->
                val a = atan2(x - ox, max(1f, y - oy)) + 0.006f * sin((y - oy) / (e * 0.17f) - ph) + 0.0025f * sin((y - oy) / (e * 0.07f) + ph)
                val v = sin(a * 47f + s1 + 1.4f * sin(ph)) + sin(a * 73f + s2 - ph) + sin(a * 29f + s3)
                val beam = cl((v - 0.1f) / 1.9f)
                val fade = 1f - sm(bounds.top - e * 0.1f, deep, y)
                val k = cl((beam * 1.1f + 0.1f) * (0.12f + 0.88f * fade)) * amt
                withA(mix(color, -1, beam * fade * 0.6f), ink(k))
            }
        },
        colors = listOf(col("color", "Water light", 0xFF2FD8D0)), blend = ModBlend.SCREEN, clip = false,
    )

    fx(
        ModType.CANOPY_LIGHT, "Forest canopy light", L,
        "Sunlight broken by leaves: slow shafts and round dapples swaying over everything.",
        listOf(amount(def = 0.8f), size("Leaf gaps", 0.4f), ang("angle", "Sun angle", 65f), speed("Breezes / loop", 0, 3, 1), seed()),
        field(240) {
            if (amt <= 0f) return@field null
            val e = elem; val a = rad(p("angle")); val ca = cos(a); val sa = sin(a)
            val cell = max(6f, e * (0.1f + p("size") * 0.2f))
            val color = col("color"); val leaf = col("leaf")
            val bx = bounds.centerX(); val by = bounds.centerY()
            val wob = cell * 0.22f
            FieldFn { x, y ->
                val dx = x - bx; val dy = y - by
                val v = -dx * sa + dy * ca; val s = dx * ca + dy * sa
                val shaft = sm(0.45f, 0.75f, loopNoise(v / (cell * 0.75f), s / (e * 2.5f), sp, 0.35f, 3))
                val qx = x + wob * sin(TAU * sp * t + y / cell); val qy = y + wob * cos(TAU * sp * t + x / cell)
                val vr = vor(qx, qy, cell, 9)
                val open = sm(0.35f, 0.7f, loopNoise(x / (cell * 2.2f), y / (cell * 2.2f), sp, 0.5f, 11))
                val rr = 0.22f + 0.33f * vr[2]
                val spot = sm(rr, rr * 0.55f, vr[0]) * open
                val light = cl(spot * 0.85f + shaft * 0.5f)
                val shade = sm(0.45f, 0.2f, open) * 0.2f
                if (light > 0.05f) withA(mix(color, -1, spot * 0.35f), ink(light * amt))
                else withA(leaf, ink(shade * amt))
            }
        },
        colors = listOf(col("color", "Sunlight", 0xFFEFFF8A), col("leaf", "Leaf shade", 0xFF0E5A2E)), blend = ModBlend.OVER, clip = false,
    )

    fx(
        ModType.CATHEDRAL_SHAFT, "Cathedral shaft", L,
        "One broad dusty beam from a stained-glass window high up to the side.",
        listOf(amount(def = 0.85f), size("Beam width", 0.45f), speed("Dust drifts / loop", 0, 3, 1), seed()),
        field(320) {
            if (amt <= 0f) return@field null
            val e = elem; val color = col("color")
            val wx = bounds.left - e * 0.02f; val wy = bounds.top - e * 0.08f
            val tx = bounds.centerX() + e * 0.3f - wx; val ty = bounds.bottom - wy
            val len = sqrt(tx * tx + ty * ty).coerceAtLeast(1f); val dx = tx / len; val dy = ty / len
            val hw = e * 0.13f; val hh = e * 0.22f
            val spread = 0.12f + p("size") * 0.3f
            val lead = max(1f, e * 0.012f); val pane = hw * 2f / 3f
            val cell = max(4f, e * 0.06f); val dot = max(1f, cell * 0.14f)
            FieldFn { x, y ->
                // the window: an arched frame of colored panes
                val ux = x - wx; val uy = y - wy
                val arch = if (uy < -hh + hw) sqrt(ux * ux + (uy + hh - hw) * (uy + hh - hw)) - hw else max(abs(ux) - hw, uy - hh)
                if (arch < lead) {
                    if (arch > -lead) return@FieldFn withA(0xFF2A1C22.toInt(), ink(amt * 1.2f * cl(lead - arch)))
                    val cx0 = floor((ux + hw) / pane); val cy0 = floor((uy + hh) / pane)
                    val fx0 = ux + hw - cx0 * pane; val fy0 = uy + hh - cy0 * pane
                    if (fx0 < lead || fy0 < lead) return@FieldFn withA(0xFF2A1C22.toInt(), ink(amt * 1.2f))
                    val glass = fromHsv(hash(cx0.toInt(), cy0.toInt(), 4), 0.55f, 1f)
                    return@FieldFn withA(mix(glass, color, 0.35f), ink(amt * (1f + 0.15f * sin(TAU * (sp * t + hash(cx0.toInt(), cy0.toInt(), 6))))))
                }
                val s = ux * dx + uy * dy; val v = -ux * dy + uy * dx
                if (s <= 0f) return@FieldFn 0
                val wide = hw * 0.8f + s * spread
                var beam = sm(wide, wide * 0.45f, abs(v)) * sm(0f, hh, s) * (1f - sm(len * 0.75f, len * 1.5f, s))
                if (beam <= 0.003f) return@FieldFn 0
                beam *= 0.8f + 0.2f * sin(v / wide * 9f + 1f)
                val gx = s / cell - sp * t; val gy = v / cell
                val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
                val id = if (sp == 0) ix else Math.floorMod(ix, abs(sp))
                var spark = 0f
                if (hash(id, iy, 8) < 0.22f) {
                    val ox = (gx - ix - 0.2f - 0.6f * hash(id, iy, 9)) * cell; val oy = (gy - iy - 0.2f - 0.6f * hash(id, iy, 10)) * cell
                    spark = sm(dot * 1.5f, dot * 0.4f, sqrt(ox * ox + oy * oy))
                }
                withA(mix(color, -1, spark * 0.8f), ink(beam * (0.62f + 0.38f * spark) * amt))
            }
        },
        colors = listOf(col("color", "Light color", 0xFFFFD08A)), blend = ModBlend.SCREEN, clip = false,
    )

    fx(
        ModType.SEARCH_FOG, "Searchlight fog", L,
        "A searchlight below sweeps its cone through a drifting layer of haze.",
        listOf(amount(def = 0.85f), size("Cone width", 0.4f), f("fog", "Haze", 0f, 1f, 0.6f), speed("Sweeps / loop", 0, 3, 1), seed()),
        field(220) {
            if (amt <= 0f) return@field null
            val e = elem; val color = col("color"); val haze = col("haze")
            val ox = bounds.centerX() - e * 0.45f; val oy = bounds.bottom + e * 0.14f
            val a = 0.45f + 0.5f * sin(TAU * sp * t)
            val dx = sin(a); val dy = -cos(a)
            val tan = 0.1f + p("size") * 0.3f
            val fy = bounds.top + bounds.height() * 0.3f; val th = e * 0.24f
            val fog = p("fog"); val sc = max(4f, e * 0.17f)
            val lamp = max(2f, e * 0.055f)
            FieldFn { x, y ->
                val ux = x - ox; val uy = y - oy
                val s = ux * dx + uy * dy; val v = abs(-ux * dy + uy * dx)
                val wide = lamp * 0.7f + max(0f, s) * tan
                val cone = if (s <= 0f) 0f else sm(wide, wide * 0.55f, v) * (1f - sm(e * 1.1f, e * 2.4f, s))
                val d = (y - fy + e * 0.07f * sin(x / (e * 0.3f) + TAU * sp * t)) / th
                val band = exp(-d * d)
                val nz = if (band > 0.02f) loopNoise(x / (sc * 2f), y / sc, 1, 1.2f, 5) * 0.65f + loopNoise(x / (sc * 0.8f), y / (sc * 0.5f), 1, 1.5f, 9) * 0.35f else 0f
                val mist = cl(band * (nz * 2.2f - 0.4f)) * fog
                val lit = cone * (0.34f + mist * 1.1f)
                val dl = sqrt(ux * ux + uy * uy)
                val hot = sm(lamp * 1.3f, lamp * 0.5f, dl)
                val al = cl(max(mist * 0.45f + lit, hot))
                if (al <= 0.004f) 0 else withA(mix(mix(haze, color, cl(lit / al * 1.2f)), -1, hot), ink(al * amt))
            }
        },
        colors = listOf(col("color", "Beam", 0xFFDCEBFF), col("haze", "Haze", 0xFF6677A0)), blend = ModBlend.SCREEN, clip = false,
    )

    fx(
        ModType.LAMP_CONE, "Lamp cone", L,
        "A hanging lamp sways and pours a cone of warm light and a pool below.",
        listOf(amount(def = 0.85f), size("Cone width", 0.5f), f("sway", "Sway", 0f, 1f, 0.45f), speed("Swings / loop", 0, 4, 1)),
        field(320) {
            if (amt <= 0f) return@field null
            val e = elem; val color = col("color"); val shade = col("shade")
            val py = bounds.top - e * 0.8f; val cord = e * 0.6f
            val a = p("sway") * 0.3f * sin(TAU * sp * t)
            val ca = cos(a); val sa = sin(a)
            val px = bounds.centerX()
            val tall = e * 0.1f; val top = e * 0.05f; val mouth = e * 0.15f
            val drop = bounds.bottom - (py + cord + tall)
            val spread = 0.18f + p("size") * 0.45f
            val line = max(0.8f, e * 0.008f)
            val poolX = px - sa * (bounds.bottom - py); val poolW = mouth + drop * spread; val poolH = max(2f, e * 0.08f)
            FieldFn { x, y ->
                val ux = x - px; val uy = y - py
                // the lamp's own frame: s down the cord, v across
                val s = uy * ca - ux * sa; val v = ux * ca + uy * sa
                val q = s - cord
                if (q in 0f..tall) {
                    val half = top + (mouth - top) * sqrt(cl(q / tall))
                    if (abs(v) < half) return@FieldFn mix(shade, -1, cl(0.5f - v / half) * 0.25f)
                }
                if (s < cord && abs(v) < line && s > -e * 3f) return@FieldFn withA(shade, 230)
                val b = q - tall
                var light = 0f
                if (b >= 0f) {
                    val half = mouth * 0.85f + b * spread
                    light = sm(half, half * 0.6f, abs(v)) * (1f - 0.45f * cl(b / max(1f, drop))) * (1f - sm(drop * 0.95f, drop * 1.25f, b)) * 0.62f
                }
                val ex = (x - poolX) / poolW; val ey = (y - bounds.bottom - poolH * 0.3f) / poolH
                light = max(light, sm(1f, 0.3f, ex * ex + ey * ey) * 0.75f)
                val bx0 = v; val by0 = (q - tall) * 2.2f
                val bulb = exp(-(bx0 * bx0 + by0 * by0) / (mouth * mouth * 0.45f))
                val al = cl(max(light, bulb))
                if (al <= 0.004f) 0 else withA(mix(color, -1, bulb), ink(al * amt))
            }
        },
        colors = listOf(col("color", "Lamp light", 0xFFFFC85E), col("shade", "Lamp shade", 0xFF2C4A52)), blend = ModBlend.OVER, clip = false,
    )

    fx(
        ModType.SUN_PILLAR, "Sun pillar", L,
        "A tall shimmering column of light rising above a bright point low behind the element.",
        listOf(amount(def = 0.9f), size("Width", 0.45f), speed("Shimmers / loop", 0, 6, 2), seed()),
        field(240) {
            if (amt <= 0f) return@field null
            val e = elem; val color = col("color"); val high = col("high")
            val o = anchorAt(0.5f, 0.86f)
            val wd = max(2f, e * (0.11f + p("size") * 0.3f))
            val tall = e * 2.2f
            val ph = TAU * sp * t
            val row = max(2.5f, e * 0.04f)
            FieldFn { x, y ->
                val up = o.y - y; val dx = x - o.x
                var k = 0f
                if (up > -e * 0.1f) {
                    val bar = floor(y / row).toInt()
                    val shim = 0.72f + 0.28f * sin(ph + hash(bar, 1) * TAU)
                    val half = wd * (0.8f + 0.5f * cl(up / tall)) * (0.85f + 0.25f * sin(ph + hash(bar, 2) * TAU))
                    val q = dx / half
                    k = exp(-q * q * q * q) * (1f - sm(tall * 0.55f, tall, up)) * shim * sm(-e * 0.1f, 0f, up)
                }
                val rr = dx * dx + up * up
                val core = exp(-rr / (e * e * 0.014f))
                val flare = exp(-(up * up) / (e * e * 0.0008f)) * exp(-abs(dx) / (e * 0.7f))
                val al = cl(k * 1.15f + core + flare)
                if (al <= 0.004f) 0 else withA(mix(mix(color, high, cl(up / (e * 1.1f))), -1, cl(core * 1.2f)), ink(al * amt))
            }
        },
        colors = listOf(col("color", "Pillar base", 0xFFFFB238), col("high", "Pillar top", 0xFFFF4F9A)), blend = ModBlend.BEHIND, clip = false, anchor = "Sun point",
    )
}
