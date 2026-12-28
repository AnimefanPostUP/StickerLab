package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Batch 1, set B: tiles, line art and textile looks. As in set A, the k1... functions hold each
 * effect's per-frame values for both the CPU kernel and the GPU port.
 */

// ---- per-frame values ------------------------------------------------------------------------------

internal fun Gx.k1Voronoi(): FloatArray {
    val s = cell1(0.05f, 0.13f, 5f)
    val a = TAU * sp * t
    return floatArrayOf(s, max(0.8f, s * 0.07f) * p("leadW"), fr(sp * t), amt, cos(a - 2.2f), sin(a - 2.2f), p("uneven"), p("vivid"))
}

internal fun Gx.k1Delaunay(): FloatArray = floatArrayOf(cell1(0.07f, 0.13f, 7f), fr(sp * t), p("shift"), amt, p("uneven"), p("facet"), p("edges"))

internal fun Gx.k1Hex(): FloatArray {
    val gap = p("gapW")
    return floatArrayOf(cell1(0.028f, 0.075f, 4f), fr(sp * t), p("breathe"), amt, if (gap == 0.06f) 0.94f else 1f - gap, i("way").toFloat(), p("shade"))
}

internal fun Gx.k1Perlin(): FloatArray {
    val a = TAU * sp * t
    return floatArrayOf(cell1(0.14f, 0.3f, 10f), i("levels").toFloat(), cos(a) * 0.45f, sin(a) * 0.45f, max(0.55f, ref1 * 0.006f) * p("thick"), amt,
        if (p("dim") == 1f) 0.62f else 1f - 0.38f * p("dim"), if (p("dim") == 1f) 0.5f else 1f - 0.5f * p("dim"), p("stretch"))
}

internal fun Gx.k1React(): FloatArray {
    val pitch = cell1(0.03f, 0.05f, 4f)
    val a = TAU * sp * t
    return floatArrayOf(pitch, max(2f, pitch * 1.3f), cos(a) * 0.3f, sin(a) * 0.3f, amt + (if (sp == 0) 0f else 0.12f * sin(a)), p("thick"), p("twist"), p("spread"))
}

internal fun Gx.k1Truchet(): FloatArray {
    val tn = Turn1(p("angle"))
    return floatArrayOf(cell1(0.08f, 0.11f, 6f), fr(sp * t), amt, i("tile").toFloat(), tn.c, tn.s, p("wide"))
}

internal fun Gx.k1Maze(): FloatArray {
    val tn = Turn1(p("angle"))
    return floatArrayOf(cell1(0.03f, 0.065f, 4f), fr(sp * t), amt, i("run").toFloat(), tn.c, tn.s, p("walls"))
}

internal fun Gx.k1Dots(): FloatArray {
    val pitch = cell1(0.032f, 0.065f, 4f)
    return floatArrayOf(pitch, pitch * 1.1f * p("wave"), pitch * 7f * p("length"), fr(sp * t), amt, i("shape").toFloat(), p("dot"))
}

internal fun Gx.k1Scan(): FloatArray {
    val gap = cell1(0.026f, 0.05f, 3f)
    val tn = Turn1(p("angle"))
    return floatArrayOf(gap, gap * 2.4f * p("height"), fr(sp * t), amt, tn.c, tn.s, p("thick"), p("waver"))
}

internal fun Gx.k1Rings(): FloatArray = floatArrayOf(cell1(0.025f, 0.055f, 3.2f), fr(sp * t), i("tint").toFloat(), amt, i("shape").toFloat(), p("wide"))

internal fun Gx.k1Kantha(): FloatArray {
    val gap = cell1(0.04f, 0.055f, 4.5f)
    val tn = Turn1(p("angle"))
    return floatArrayOf(gap, fr(sp * t), p("ripple"), amt, tn.c, tn.s, p("stitch"), p("patch"))
}

internal fun Gx.k1Ikat(): FloatArray =
    floatArrayOf(max(1.5f, ref1 * (0.008f + 0.022f * p("size"))), ref1 * (0.015f + 0.1f * p("slip")), fr(sp * t), amt,
        i("way").toFloat(), i("bundle").toFloat(), p("weave"))

internal fun Gx.k1Rug(): FloatArray = floatArrayOf(cell1(0.04f, 0.055f, 4.5f), fr(sp * t), amt, p("yarn"), p("messy"), p("sway"))

internal fun Gx.k1Macrame(): FloatArray = floatArrayOf(cell1(0.06f, 0.09f, 6f), fr(sp * t), amt, p("thick"), p("knot"), p("sway"))

internal fun Gx.k1Sashiko(): FloatArray = floatArrayOf(cell1(0.1f, 0.13f, 9f), fr(sp * t), amt, max(0.6f, ref1 * 0.006f) * p("thick"), i("motif").toFloat(), p("dash"))

// ---- shared shapes ---------------------------------------------------------------------------------

/** The layer darkened (by strength [k]) under curves drawn in its own colors. */
private fun under1(k: Float) = android.graphics.PorterDuffColorFilter(
    ((k * 215f).toInt().coerceIn(0, 255) shl 24) or 0x0C0A18, android.graphics.PorterDuff.Mode.SRC_ATOP,
)

/** Distance from ([px], [py]) to the segment from ([ax], [ay]) along ([bx], [by]), and how far along (into [o]). */
private fun seg1(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float, o: FloatArray) {
    val qx = px - ax; val qy = py - ay
    val k = ((qx * bx + qy * by) / (bx * bx + by * by).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
    val dx = qx - bx * k; val dy = qy - by * k
    o[0] = sqrt(dx * dx + dy * dy); o[1] = k
}

internal fun GenReg.batch1BFx() {
    val S = EffectGroup.STYLIZE

    fx(
        EffectType.VORONOI_STAINED, "Voronoi stained", S,
        "Irregular cells filled with the average color, black borders.",
        listOf(amount(def = 1f), size("Cell size", 0.4f), speed("Shifts / loop", 0, 4, 1), seed(),
            f("leadW", "Lead thickness", 0f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), f("uneven", "Irregular cells", 0f, 1f, 0.7f, TrackHint.NOISE), f("vivid", "Color strength", 0f, 3f, 1.3f, TrackHint.SATURATION)),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Voronoi(); val lead = col("lead")
            val sz = v[0]; val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                val xs = FloatArray(9); val ys = FloatArray(9)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val px = x + 0.5f - ox; val py = y + 0.5f - oy
                    val ix = floor(px / sz).toInt(); val iy = floor(py / sz).toInt()
                    var best = 0; var f1 = 1e9f
                    for (k in 0 until 9) {
                        val ax = ix + k % 3 - 1; val ay = iy + k / 3 - 1
                        xs[k] = (ax + 0.5f + (hash(ax, ay, 1) - 0.5f) * v[6] + 0.12f * sin(TAU * (v[2] + hash(ax, ay, 3)))) * sz
                        ys[k] = (ay + 0.5f + (hash(ax, ay, 2) - 0.5f) * v[6] + 0.12f * cos(TAU * (v[2] + hash(ax, ay, 4)))) * sz
                        val d = (px - xs[k]) * (px - xs[k]) + (py - ys[k]) * (py - ys[k])
                        if (d < f1) { f1 = d; best = k }
                    }
                    var edge = 1e9f
                    for (k in 0 until 9) {
                        if (k == best) continue
                        val ex = xs[k] - xs[best]; val ey = ys[k] - ys[best]
                        val l = sqrt(ex * ex + ey * ey); if (l < 1e-3f) continue
                        edge = min(edge, (((xs[k] + xs[best]) * 0.5f - px) * ex + ((ys[k] + ys[best]) * 0.5f - py) * ey) / l)
                    }
                    var c = sample(src, ox + xs[best], oy + ys[best]); if (A(c) < 100) c = s
                    c = sat(c, v[7])
                    val dx = (px - xs[best]) / sz; val dy = (py - ys[best]) / sz
                    val sweep = max(0f, 1f - abs(fr((px + py) / (sz * 9f) - v[2]) - 0.5f) * 6f)
                    var out = shade1(c, 1f + 0.35f * (dx * v[4] + dy * v[5]), sweep * 0.16f)
                    out = mixRgb(out, lead, cl(v[1] - edge + 0.5f))
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("lead", "Lead", 0xFF0B0A10)),
    )

    fx(
        EffectType.DELAUNAY_SHARDS, "Delaunay shards", S,
        "Triangulated facets shaded by color, slightly shifting.",
        listOf(amount(def = 1f), size("Facet size", 0.4f), f("shift", "Movement", 0f, 1f, 0.6f), speed("Shifts / loop", 0, 4, 1), seed(),
            f("uneven", "Irregular facets", 0f, 0.8f, 0.5f, TrackHint.NOISE), f("facet", "Facet shading", 0f, 1f, 0.32f, TrackHint.CONTRAST), f("edges", "Bright edges", 0f, 1f, 0.22f)),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Delaunay()
            val sz = v[0]; val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                val gx0 = floor(-ox / sz).toInt() - 2; val gy0 = floor(-oy / sz).toInt() - 2
                val gw = floor((w - ox) / sz).toInt() + 4 - gx0; val gh = floor((h - oy) / sz).toInt() + 4 - gy0
                val vx = FloatArray(gw * gh); val vy = FloatArray(gw * gh)
                for (j in 0 until gh) for (k in 0 until gw) {
                    val ax = k + gx0; val ay = j + gy0
                    vx[j * gw + k] = (ax + (hash(ax, ay, 1) - 0.5f) * v[4] + 0.16f * v[2] * sin(TAU * (v[1] + hash(ax, ay, 3)))) * sz
                    vy[j * gw + k] = (ay + (hash(ax, ay, 2) - 0.5f) * v[4] + 0.16f * v[2] * cos(TAU * (v[1] + hash(ax, ay, 4)))) * sz
                }
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val px = x + 0.5f - ox; val py = y + 0.5f - oy
                    val ix = floor(px / sz).toInt(); val iy = floor(py / sz).toInt()
                    var found = false
                    var q = 0
                    while (q < 18 && !found) {
                        val cxi = ix + (q / 2) % 3 - 1; val cyi = iy + (q / 2) / 3 - 1
                        val tri = q % 2
                        q++
                        val p00 = (cyi - gy0) * gw + cxi - gx0
                        if (p00 < 0 || p00 + gw + 1 >= vx.size) continue
                        val flip = hash(cxi, cyi, 6) < 0.5f
                        val a = if (tri == 0) p00 else if (flip) p00 + 1 else p00
                        val b = if (tri == 0) p00 + 1 else p00 + gw + 1
                        val c = if (tri == 0) (if (flip) p00 + gw else p00 + gw + 1) else p00 + gw
                        val e1 = (vx[b] - vx[a]) * (py - vy[a]) - (vy[b] - vy[a]) * (px - vx[a])
                        val e2 = (vx[c] - vx[b]) * (py - vy[b]) - (vy[c] - vy[b]) * (px - vx[b])
                        val e3 = (vx[a] - vx[c]) * (py - vy[c]) - (vy[a] - vy[c]) * (px - vx[c])
                        if (!((e1 >= 0f && e2 >= 0f && e3 >= 0f) || (e1 <= 0f && e2 <= 0f && e3 <= 0f))) continue
                        found = true
                        var col = sample(src, ox + (vx[a] + vx[b] + vx[c]) / 3f, oy + (vy[a] + vy[b] + vy[c]) / 3f)
                        if (A(col) < 100) col = s
                        val facet = cos(TAU * (hash(cxi, cyi, 7 + tri) + v[1]))
                        var k = 1f + v[5] * facet
                        val l1 = sqrt((vx[b] - vx[a]) * (vx[b] - vx[a]) + (vy[b] - vy[a]) * (vy[b] - vy[a]))
                        val edge = abs(e1) / max(1f, l1)
                        var add = 0f
                        if (edge < 1f) add = v[6]
                        dst[i] = fin1(s, withA(shade1(col, k, add), al))
                    }
                    if (!found) dst[i] = s
                }
            }
        },
    )

    fx(
        EffectType.HEX_TILE_SHIFT, "Hex tile shift", S,
        "Hex cells each take the average color and breathe in size.",
        listOf(amount(def = 1f), size("Hex size", 0.45f), f("breathe", "Breathing", 0f, 1f, 0.7f), speed("Breaths / loop", 0, 4, 1),
            ch("way", "Breaths run", 0, "Diagonally", "Out from the middle", "All together", "At random"), f("gapW", "Gap between tiles", 0f, 0.5f, 0.06f, TrackHint.WIDTH), f("shade", "Tile shading", 0f, 4f, 1f, TrackHint.CONTRAST, "×%.1f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Hex(); val gapC = col("gap")
            val way = v[5].toInt(); val r = v[0]; val cw = r * 1.732f; val rh = r * 1.5f
            val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val px = x + 0.5f - ox; val py = y + 0.5f - oy
                    val j0 = floor(py / rh).toInt()
                    var best = 1e9f; var hx = 0f; var hy = 0f
                    for (j in j0..j0 + 1) {
                        val shift = if (j and 1 == 0) 0f else 0.5f
                        val cxx = (floor(px / cw - shift + 0.5f) + shift) * cw
                        val d = (px - cxx) * (px - cxx) + (py - j * rh) * (py - j * rh)
                        if (d < best) { best = d; hx = cxx; hy = j * rh }
                    }
                    var sa = 0f; var sr = 0f; var sg = 0f; var sb = 0f
                    for (k in 0 until 7) {
                        val a = k * TAU / 6f
                        val rr = if (k == 6) 0f else r * 0.55f
                        val c = sample(src, ox + hx + cos(a) * rr, oy + hy + sin(a) * rr)
                        val q = A(c) / 255f
                        sa += q; sr += rf(c) * q; sg += gf(c) * q; sb += bf(c) * q
                    }
                    val c = if (sa > 0.01f) rgb(255, sr / sa, sg / sa, sb / sa) else s
                    val phase = 0.5f - 0.5f * cos(TAU * (v[1] - when (way) {
                        1 -> sqrt(hx * hx + hy * hy) / (r * 14f)
                        2 -> 0f
                        3 -> hash((hx * 2f / cw).roundToInt(), (hy / rh).roundToInt(), 3)
                        else -> (hx + hy * 0.6f) / (r * 14f)
                    }))
                    val scale = v[4] - v[2] * 0.45f * phase
                    val dx = abs(px - hx); val dy = abs(py - hy)
                    val hd = max(dx, dx * 0.5f + dy * 0.866f)
                    val cover = cl(scale * r * 0.866f - hd + 0.5f)
                    val tone = 1.08f - 0.16f * (py - hy) / r * v[6] - 0.12f * phase
                    val out = mixRgb(gapC, shade1(c, tone), cover)
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("gap", "Grout", 0xFF12121C)),
    )

    fx(
        EffectType.SPIROGRAPH_LINES, "Spirograph lines", S,
        "Overlapping looping curves colored by the image.",
        listOf(amount(def = 1f), size("Figure size", 0.5f), n("count", "Figures", 1, 5, 3, TrackHint.PLAIN), speed("Turns / loop", 0, 3, 1), lineW(), seed(),
            f("pen", "Loop size", 0.2f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("dim", "Darken the picture", 0f, 1f, 1f), ch("paint", "Lines colored", 0, "By the picture", "In one color")),
        draw { c, pt ->
            if (amt <= 0f) return@draw false
            val src = fx.readPixels(ctx.layer)
            // the picture, faded under the curves
            pt.reset(); pt.colorFilter = under1(amt * p("dim"))
            ctx.layer.draw(c, 0f, 0f, pt)
            val R = rad * (0.8f + 0.55f * p("size"))
            val inner = intArrayOf(9, 14, 8, 13, 11, 17, 10, 17, 7, 12)
            val width = max(0.8f, ref1 * 0.0075f)
            val tint = col("color"); val one = i("paint") == 1
            for (k in 0 until i("count")) {
                val q = (k + (hash(1, 1) * 5f).toInt()) % 5
                val num = inner[q * 2]; val den = inner[q * 2 + 1]
                val r = num / den.toFloat()
                // a pen near the wheel's middle keeps the loops round, not spiky
                val d = (1f - r) * (0.55f + 0.5f * hash(k, 2)) * p("pen")
                val scale = R / (1f - r + d) * (1f - 0.17f * k)
                val total = TAU * num
                val rot = TAU * (sp * t * (if (k % 2 == 0) 1f else -1f) / den + k * 0.13f)
                // a multiple of den: turned by its symmetry, the segments fall on themselves
                val steps = den * ((72 * num + den - 1) / den)
                var lx = 0f; var ly = 0f
                for (s in 0..steps) {
                    val a = total * s / steps
                    val b = (1f - r) / r * a
                    val hx = (1f - r) * cos(a) + d * cos(b); val hy = (1f - r) * sin(a) - d * sin(b)
                    val x = cx + (hx * cos(rot) - hy * sin(rot)) * scale
                    val y = cy + (hx * sin(rot) + hy * cos(rot)) * scale
                    if (s > 0) {
                        var col = at(src, ((x + lx) / 2f).toInt(), ((y + ly) / 2f).toInt())
                        col = if (one || A(col) < 100) tint else sat(shade1(col, 1.15f, 0.08f), 1.4f)
                        stroke(pt, withA(col, (amt * 255).toInt()), width)
                        c.drawLine(lx, ly, x, y, pt)
                    }
                    lx = x; ly = y
                }
            }
            true
        },
        colors = listOf(col("color", "Outside color", 0xFFE8DCFF)), clip = false,
    )

    fx(
        EffectType.WIRE_SPHERE, "Wire sphere", S,
        "A rotating wireframe globe sampling the image's colors.",
        listOf(amount(def = 1f), size("Globe size", 0.55f), n("lines", "Meridians", 6, 24, 12, TrackHint.PLAIN), ang("tilt", "Tilt", 22f), speed("Turns / loop", -3, 3, 1), lineW(),
            n("rings", "Parallels (0 = as fits)", 0, 24, 0, TrackHint.PLAIN), b("back", "Show the back side", true), f("dim", "Darken the picture", 0f, 1f, 1f), ch("paint", "Lines colored", 0, "By the picture", "In one color")),
        draw { c, pt ->
            if (amt <= 0f) return@draw false
            val src = fx.readPixels(ctx.layer)
            pt.reset(); pt.colorFilter = under1(amt * p("dim"))
            ctx.layer.draw(c, 0f, 0f, pt)
            val R = rad * (0.75f + 0.55f * p("size"))
            val mer = i("lines").coerceAtLeast(3)
            val tl = Math.toRadians(p("tilt").toDouble()).toFloat()
            val ct = cos(tl); val st = sin(tl)
            // a few meridian spacings per turn: the globe looks the same again at the loop's end
            val rot = TAU * sp * t * max(1, mer / 4) / mer
            val tint = col("color"); val one = i("paint") == 1
            val width = max(0.8f, ref1 * 0.01f)
            val par = if (i("rings") > 0) i("rings") + 1 else max(4, mer * 2 / 3)
            fun arc(lat0: Float, lon0: Float, lat1: Float, lon1: Float, front: Boolean) {
                val cl0 = cos(lat0); val cl1 = cos(lat1)
                val x0 = cl0 * sin(lon0); val y0 = sin(lat0); val z0 = cl0 * cos(lon0)
                val x1 = cl1 * sin(lon1); val y1 = sin(lat1); val z1 = cl1 * cos(lon1)
                val zz = (y0 + y1) / 2f * st + (z0 + z1) / 2f * ct
                if ((zz >= 0f) != front) return
                val ax = cx + x0 * R; val ay = cy + (y0 * ct - z0 * st) * R
                val bx = cx + x1 * R; val by = cy + (y1 * ct - z1 * st) * R
                var col = at(src, ((ax + bx) / 2f).toInt(), ((ay + by) / 2f).toInt())
                col = if (one || A(col) < 100) tint else sat(col, 1.35f)
                val strength = if (front) 0.75f + 0.25f * zz else 0.3f
                stroke(pt, withA(col, (amt * strength * 255).toInt()), width * (if (front) 1f else 0.7f))
                c.drawLine(ax, ay, bx, by, pt)
            }
            for (side in (if (i("back") == 1) 0 else 1)..1) {
                val front = side == 1
                for (m in 0 until mer) {
                    val lon = TAU * m / mer + rot
                    for (s in 0 until 24) arc(-PIF / 2f + PIF * s / 24f, lon, -PIF / 2f + PIF * (s + 1) / 24f, lon, front)
                }
                for (j in 1 until par) {
                    val lat = -PIF / 2f + PIF * j / par
                    for (s in 0 until 36) arc(lat, TAU * s / 36f, lat, TAU * (s + 1) / 36f, front)
                }
            }
            stroke(pt, withA(tint, (amt * 200).toInt()), width * 1.3f)
            c.drawCircle(cx, cy, R, pt)
            true
        },
        colors = listOf(col("color", "Outline", 0xFF9FE8FF)), clip = false, anchor = "Center",
    )

    fx(
        EffectType.LISSAJOUS_SCRIBBLE, "Lissajous scribble", S,
        "A tangle of curves drawn in the image's colors.",
        listOf(amount(def = 1f), n("count", "Curves", 2, 24, 10, TrackHint.PLAIN), f("wobble", "Jitter", 0f, 1f, 0.35f, TrackHint.NOISE), speed("Phase turns / loop", 0, 3, 1), lineW(), seed(),
            f("wide", "Curve size", 0.3f, 1.6f, 1f, TrackHint.WIDTH, "×%.2f"), f("dim", "Darken the picture", 0f, 1f, 1f), ch("paint", "Lines colored", 0, "By the picture", "In one color")),
        draw { c, pt ->
            if (amt <= 0f) return@draw false
            val src = fx.readPixels(ctx.layer)
            pt.reset(); pt.colorFilter = under1(amt * p("dim"))
            ctx.layer.draw(c, 0f, 0f, pt)
            val hw = bounds.width() / 2f * p("wide"); val hh = bounds.height() / 2f * p("wide")
            val width = max(0.8f, ref1 * 0.008f)
            val jit = p("wobble") * ref1 * 0.018f
            val path = Path()
            val tint = col("color"); val one = i("paint") == 1
            for (k in 0 until i("count")) {
                val fa = 2 + (hash(k, 1) * 5f).toInt(); var fb = 2 + (hash(k, 2) * 5f).toInt()
                if (fb == fa) fb++
                val ph = hash(k, 3) * TAU + TAU * sp * t * (if (k % 2 == 0) 1f else -1f)
                val ax = hw * (0.55f + 0.5f * hash(k, 4)); val ay = hh * (0.55f + 0.5f * hash(k, 5))
                val mx = bounds.centerX() + (hash(k, 6) - 0.5f) * hw * 0.3f; val my = bounds.centerY() + (hash(k, 7) - 0.5f) * hh * 0.3f
                val steps = 160
                var lx = 0f; var ly = 0f
                var run = 0
                for (s in 0..steps) {
                    val a = TAU * s / steps
                    val x = mx + ax * sin(fa * a + ph) + jit * sin(a * 41f + k)
                    val y = my + ay * sin(fb * a) + jit * cos(a * 37f + k * 2)
                    if (s == 0) { path.reset(); path.moveTo(x, y); run = 0 } else { path.lineTo(x, y); run++ }
                    if (run == 4 || s == steps) {
                        var col = at(src, ((x + lx) / 2f).toInt(), ((y + ly) / 2f).toInt())
                        col = if (one || A(col) < 100) tint else sat(col, 1.45f)
                        stroke(pt, withA(col, (amt * 235).toInt()), width * (0.6f + hash(k, 8)))
                        c.drawPath(path, pt)
                        path.reset(); path.moveTo(x, y); run = 0
                    }
                    if (run == 2) { lx = x; ly = y }
                }
            }
            true
        },
        colors = listOf(col("color", "Outside color", 0xFF54506A)), clip = false,
    )

    fx(
        EffectType.PERLIN_CONTOURS, "Perlin contours", S,
        "Wobbling topographic lines over smooth noise.",
        listOf(amount(def = 0.9f), size("Scale", 0.35f), n("levels", "Lines", 3, 24, 10, TrackHint.PLAIN), speed("Wobbles / loop", 0, 4, 1), seed(),
            f("thick", "Line thickness", 0.3f, 6f, 1f, TrackHint.WIDTH, "×%.2f"), f("stretch", "Stretched sideways", 0.25f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), f("dim", "Darken the picture", 0f, 1f, 1f)),
        recolor {
            if (amt <= 0f) return@recolor null
            val v = k1Perlin(); val line = col("line"); val line2 = col("line2")
            val sc = v[0]; val lv = v[1]; val ox = bounds.centerX(); val oy = bounds.centerY()
            fun field(px: Float, py: Float): Float {
                val a = (px - ox) / sc / v[8]; val b = (py - oy) / sc
                return (noise(a + v[2], b + v[3]) * 0.72f + noise(a * 2.1f - v[3], b * 2.1f + v[2], 5) * 0.28f) * lv
            }
            PixFn { c, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                val q = field(px, py)
                val gx = field(px + 1f, py) - q; val gy = field(px, py + 1f) - q
                val grad = max(0.02f, sqrt(gx * gx + gy * gy))
                val level = floor(q + 0.5f)
                val cover = cl(v[4] - abs(q - level) / grad + 0.5f)
                val band = floor(q).toInt() % 2
                var out = shade1(c, if (band == 0) v[6] else v[7])
                out = mixRgb(out, mix(line, line2, cl(level / lv * 1.6f - 0.3f)), cover)
                mix(c, out, v[5])
            }
        },
        colors = listOf(col("line", "Low lines", 0xFF4FFFD0), col("line2", "High lines", 0xFFFFD166)),
    )

    fx(
        EffectType.REACTION_DIFFUSION_SKIN, "Reaction diffusion skin", S,
        "Coral-like patterns grown from the image's edges.",
        listOf(amount("Growth", 0.7f), size("Coral size", 0.4f), speed("Breaths / loop", 0, 4, 1), seed(),
            f("spread", "Grows everywhere", 0f, 1f, 0f), f("thick", "Coral thickness", 0.1f, 0.9f, 0.42f, TrackHint.WIDTH), f("twist", "Twisted", 0f, 3f, 1f, TrackHint.NOISE, "×%.2f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1React(); val coral = col("coral"); val deep = col("deep")
            val pitch = v[0]; val rr = v[1]; val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                val E = Px.edges(Px.lums(src, true), w, h)
                val B = Px.blur(E, w, h, max(1, (rr * 0.9f).toInt()))
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val a = (x + 0.5f - ox) / pitch; val b = (y + 0.5f - oy) / pitch
                    val qx = a + (noise(a * 0.7f + v[2], b * 0.7f + v[3], 4) - 0.5f) * 2.2f * v[6]
                    val qy = b + (noise(a * 0.7f - v[3], b * 0.7f + v[2], 9) - 0.5f) * 2.2f * v[6]
                    // worms: the lines where noise crosses its middle
                    val n0 = noise(qx * 0.85f, qy * 0.85f)
                    val worm = 1f - abs(n0 - 0.5f) * 2f
                    val near = cl(B[i] * 1.5f + max(E[i] - 0.3f, 0f) + v[7])
                    val grow = cl((near + v[4] * 1.1f - 0.72f) * 2.4f)
                    val thr = 1f - v[5] * grow
                    val cover = sm(thr - 0.05f, thr + 0.05f, worm) * cl(grow * 4f)
                    val ridge = cl((worm - thr) / max(0.05f, 1f - thr))
                    var out = mixRgb(s, deep, cl(grow * 1.3f) * 0.82f)
                    out = mixRgb(out, mix(coral, 0xFFFFF2DC.toInt(), ridge * ridge * 0.85f), cover)
                    dst[i] = mix(s, withA(out, al), cl(amt * 2.5f))
                }
            }
        },
        colors = listOf(col("coral", "Coral", 0xFFFF6B5E), col("deep", "Water", 0xFF10243F)),
    )

    fx(
        EffectType.CELLULAR_AUTOMATA, "Cellular automata", S,
        "A rule-based evolving grid seeded by the image.",
        listOf(amount(def = 1f), n("cells", "Cells across", 16, 80, 36, TrackHint.PLAIN), speed("Runs / loop", -4, 4, 1), seed(),
            ch("rule", "Rule", 0, "Brian's brain", "Game of life", "Seeds", "Growing maze"), ch("shape", "Cells", 0, "Squares", "Round"), f("gapW", "Gap between cells", 0f, 0.4f, 0.07f, TrackHint.WIDTH)),
        draw { c, pt ->
            if (amt <= 0f) return@draw false
            val src = fx.readPixels(ctx.layer)
            val dim = max(bounds.width(), bounds.height())
            val cs = max(2f, dim / i("cells"))
            val ox = bounds.centerX(); val oy = bounds.centerY()
            val half = ceil(dim / 2f / cs).toInt() + 1
            val gw = half * 2
            val base = IntArray(gw * gw)
            var now = IntArray(gw * gw)
            var next = IntArray(gw * gw)
            for (j in 0 until gw) for (k in 0 until gw) {
                val i = j * gw + k
                val col = sample(src, ox + (k - half + 0.5f) * cs, oy + (j - half + 0.5f) * cs)
                base[i] = col
                val seeded = A(col) > 100 && ((lum(col) > 0.6f && hash(k, j, 1) < 0.45f) || hash(k, j, 2) < 0.14f)
                now[i] = if (seeded) 1 else 0
            }
            // Brian's brain: a cell wakes with exactly two live neighbours, then rests a step
            val gens = 16
            var q = if (sp == 0) 4 else (fr(t) * gens * n).toInt() % gens
            if (sp < 0) q = (gens - q) % gens
            val rule = i("rule")
            for (step in 0 until q) {
                for (j in 0 until gw) for (k in 0 until gw) {
                    val i = j * gw + k
                    if (rule != 0) {
                        var live = 0
                        for (b in -1..1) for (a in -1..1) if ((a != 0 || b != 0) && now[((j + b + gw) % gw) * gw + (k + a + gw) % gw] == 1) live++
                        val on = now[i] == 1
                        next[i] = when (rule) {
                            1 -> if (live == 3 || (on && live == 2)) 1 else if (on) 2 else 0
                            2 -> if (!on && live == 2) 1 else if (on) 2 else 0
                            else -> if (live == 3 || (on && live in 1..5)) 1 else if (on) 2 else 0
                        }
                        continue
                    }
                    next[i] = when (now[i]) {
                        1 -> 2
                        2 -> 0
                        else -> {
                            var live = 0
                            for (b in -1..1) for (a in -1..1) if (now[((j + b + gw) % gw) * gw + (k + a + gw) % gw] == 1) live++
                            if (live == 2) 1 else 0
                        }
                    }
                }
                val swap = now; now = next; next = swap
            }
            val on = col("live"); val dying = col("dying")
            pt.reset()
            val cell = RectF()
            val gapW = p("gapW"); val round = i("shape") == 1
            val gap = if (gapW != 0.07f) cs * gapW else if (cs >= 4f) max(0.5f, cs * 0.07f) else 0f
            // the picture dimmed behind the grid
            pt.colorFilter = android.graphics.PorterDuffColorFilter(withA(0xFF06080F.toInt(), (amt * 225).toInt()), android.graphics.PorterDuff.Mode.SRC_ATOP)
            ctx.layer.draw(c, 0f, 0f, pt)
            pt.reset()
            if (round) pt.isAntiAlias = true
            for (j in 0 until gw) for (k in 0 until gw) {
                val i = j * gw + k
                val state = now[i]
                val bc = base[i]
                if (A(bc) < 20) continue
                val col = when (state) {
                    1 -> mix(sat(shade1(bc, 1.2f), 1.3f), on, 0.55f)
                    2 -> mix(bc, dying, 0.65f)
                    else -> shade1(bc, 0.72f)
                }
                pt.color = withA(col, (amt * A(bc)).toInt())
                val x = ox + (k - half) * cs; val y = oy + (j - half) * cs
                cell.set(x + gap, y + gap, x + cs - gap, y + cs - gap)
                if (round) c.drawOval(cell, pt) else c.drawRect(cell, pt)
            }
            true
        },
        colors = listOf(col("live", "Live cells", 0xFFB8FF5A), col("dying", "Fading cells", 0xFFFF4FD8)),
    )

    fx(
        EffectType.LSYSTEM_BRANCHES, "L-system branches", S,
        "Fractal branches growing from bright points.",
        listOf(amount(def = 1f), size("Branch length", 0.45f), n("count", "Trees", 2, 16, 7, TrackHint.PLAIN), n("depth", "Forks", 2, 6, 4, TrackHint.PLAIN), ang("angle", "Fork angle", 28f), speed("Growths / loop", 0, 4, 1), seed(),
            f("thick", "Branch thickness", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("sway", "Sway", 0f, 6f, 1f, TrackHint.NOISE, "×%.1f"), ch("ends", "Ends", 0, "Buds", "Leaves", "Flowers", "Nothing")),
        draw { c, pt ->
            if (amt <= 0f) return@draw false
            val src = fx.readPixels(ctx.layer)
            val count = i("count"); val depth = i("depth")
            val len = max(3f, (0.06f + 0.12f * p("size")) * ref1)
            val fork = Math.toRadians(p("angle").toDouble()).toFloat()
            val xs = FloatArray(count); val ys = FloatArray(count)
            var found = 0; var k = 0
            while (found < count && k < 600) {
                val x = bounds.left + hash(k, 1) * bounds.width(); val y = bounds.top + hash(k, 2) * bounds.height()
                k++
                val col = at(src, x.toInt(), y.toInt())
                if (A(col) < 200 || lum(col) < (if (k < 300) 0.55f else 0.2f)) continue
                var close = false
                for (j in 0 until found) if (abs(xs[j] - x) + abs(ys[j] - y) < len * (if (k < 300) 1.3f else 0.6f)) close = true
                if (close) continue
                xs[found] = x; ys[found] = y; found++
            }
            if (found == 0) return@draw false
            val bark = col("color"); val tip = col("tips")
            val al = (amt * 255).toInt()
            val thick = p("thick"); val swayK = p("sway"); val ends = i("ends")
            for (q in 0 until found) {
                val g = if (sp == 0) 1f else 0.3f + 0.7f * (0.5f - 0.5f * cos(TAU * (sp * t + hash(q, 5) * 0.35f)))
                val grown = g * (depth + 1)
                val sway = sin(TAU * (sp * t + hash(q, 6))) * 0.1f * swayK
                fun branch(x: Float, y: Float, a: Float, l: Float, level: Int) {
                    val part = (grown - level).coerceIn(0f, 1f)
                    if (part <= 0f) return
                    val ex = x + cos(a) * l * part; val ey = y + sin(a) * l * part
                    val wd = max(0.7f, len * 0.16f * (1f - level / (depth + 1f)) * thick)
                    stroke(pt, withA(0xFF10100C.toInt(), al * 3 / 4), wd + max(1f, ref1 * 0.008f)); c.drawLine(x, y, ex, ey, pt)
                    stroke(pt, withA(mix(bark, tip, level / depth.toFloat()), al), wd); c.drawLine(x, y, ex, ey, pt)
                    if (level >= depth - 1) {
                        if (level == depth - 1 || part > 0.3f) { fill(pt, withA(tip, al)); 
                            val r = max(0.8f, len * 0.09f) * part
                            when (ends) {
                                0 -> c.drawCircle(ex, ey, r, pt)
                                1 -> { c.save(); c.translate(ex, ey); c.rotate(Math.toDegrees(a.toDouble()).toFloat()); c.drawOval(-r * 0.5f, -r * 0.9f, r * 3f, r * 0.9f, pt); c.restore() }
                                2 -> {
                                    for (m in 0 until 5) c.drawCircle(ex + cos(a + m * TAU / 5f) * r * 1.3f, ey + sin(a + m * TAU / 5f) * r * 1.3f, r, pt)
                                    fill(pt, withA(bark, al)); c.drawCircle(ex, ey, r * 0.7f, pt)
                                }
                            }
                        }
                        if (level >= depth - 1 && level + 1 >= depth) return
                    }
                    branch(ex, ey, a - fork + sway, l * 0.74f, level + 1)
                    branch(ex, ey, a + fork * 0.8f + sway, l * 0.68f, level + 1)
                }
                val out = atan2(ys[q] - cy, xs[q] - cx)
                branch(xs[q], ys[q], out * 0.6f - PIF / 2f * 0.4f * (if (out > -PIF / 2f && out < PIF / 2f) 1f else -1f) + (hash(q, 7) - 0.5f) * 0.6f, len, 0)
            }
            true
        },
        colors = listOf(col("color", "Branches", 0xFF2F7D4A), col("tips", "Buds", 0xFFB6FF7A)),
        blend = ModBlend.OVER, clip = false,
    )

    fx(
        EffectType.TRUCHET_TILES, "Truchet tiles", S,
        "Quarter-circle tiles flipped by brightness, forming flowing curves.",
        listOf(amount(def = 1f), size("Tile size", 0.4f), speed("Flows / loop", -4, 4, 1), seed(),
            ch("tile", "Lines", 0, "Curves", "Straight", "Both"), f("wide", "Line thickness", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), ang("angle", "Tile angle", 0f)),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Truchet(); val ink = col("ink"); val glow = col("glow")
            val tile = v[3].toInt(); val tn = Turn1(p("angle"))
            val sz = v[0]; val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val gx = tn.x(x + 0.5f - ox, y + 0.5f - oy) / sz; val gy = tn.y(x + 0.5f - ox, y + 0.5f - oy) / sz
                    val ci = floor(gx).toInt(); val cj = floor(gy).toInt()
                    var c = sample(src, ox + tn.bx((ci + 0.5f) * sz, (cj + 0.5f) * sz), oy + tn.by((ci + 0.5f) * sz, (cj + 0.5f) * sz)); if (A(c) < 100) c = s
                    val flip = (lum(c) > 0.55f) != (hash(ci, cj, 1) < 0.5f)
                    var fx0 = gx - ci; val fy = gy - cj
                    if (flip) fx0 = 1f - fx0
                    val first = fx0 + fy < 1f
                    val qx = if (first) fx0 else fx0 - 1f; val qy = if (first) fy else fy - 1f
                    val straight = tile == 1 || (tile == 2 && hash(ci, cj, 8) < 0.5f)
                    val d = (if (straight) abs(abs(qx) + abs(qy) - 0.5f) * 0.7071f else abs(sqrt(qx * qx + qy * qy) - 0.5f)) * sz
                    val wid = max(1f, sz * (0.08f + 0.24f * (1f - lum(c)))) * v[6]
                    val cover = cl(wid * 0.5f - d + 0.5f)
                    val along = atan2(abs(qy), abs(qx)) / (PIF / 2f)
                    var line = mixRgb(shade1(s, 0.25f), ink, 0.6f)
                    val dash = fr(along - v[1])
                    if (sp != 0 && dash < 0.4f) line = mixRgb(line, glow, sin(PIF * dash / 0.4f) * 0.9f)
                    val out = mixRgb(shade1(c, 0.7f, 0.34f), line, cover)
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("ink", "Curves", 0xFF231942), col("glow", "Flow light", 0xFFFFE45E)),
    )

    fx(
        EffectType.MAZE_RENDER, "Maze render", S,
        "The image as the walls of a generated maze.",
        listOf(amount(def = 1f), size("Corridor size", 0.4f), speed("Explorations / loop", -4, 4, 1), seed(),
            f("walls", "Wall thickness", 0.3f, 2.2f, 1f, TrackHint.WIDTH, "×%.2f"), ang("angle", "Maze angle", 0f), ch("run", "Explorer runs", 0, "Diagonally", "Sideways", "Down", "Out from the middle")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Maze(); val floorC = col("floor"); val glow = col("glow")
            val run = v[3].toInt(); val tn = Turn1(p("angle"))
            val sz = v[0]; val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                /** Whether cell ([a], [b]) has opened its way up (else to the left). */
                fun up(a: Int, b: Int) = hash(a, b, 1) < 0.5f
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val gx = tn.x(x + 0.5f - ox, y + 0.5f - oy) / sz; val gy = tn.y(x + 0.5f - ox, y + 0.5f - oy) / sz
                    val ci = floor(gx).toInt(); val cj = floor(gy).toInt()
                    val fx0 = (gx - ci) * sz; val fy = (gy - cj) * sz
                    var c = sample(src, ox + tn.bx((ci + 0.5f) * sz, (cj + 0.5f) * sz), oy + tn.by((ci + 0.5f) * sz, (cj + 0.5f) * sz)); if (A(c) < 100) c = s
                    val wt = max(1f, sz * (0.18f + 0.24f * (1f - lum(c)))) * v[6]
                    val wall = (fy < wt && !up(ci, cj)) || (fx0 < wt && up(ci, cj)) || (fx0 < wt && fy < wt)
                    var out: Int
                    if (wall) out = sat(shade1(s, 0.9f, 0.14f), 1.3f)
                    else {
                        out = mixRgb(floorC, c, 0.18f)
                        val wave = fr(when (run) { 1 -> ci / 11f; 2 -> cj / 11f; 3 -> sqrt((ci * ci + cj * cj).toFloat()) / 11f; else -> (ci + cj) / 11f } - v[1])
                        if (sp != 0 && wave < 0.3f) out = mixRgb(out, glow, 1f - wave / 0.3f)
                    }
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("floor", "Floor", 0xFF100E18), col("glow", "Explorer", 0xFF2AF5C8)),
    )

    fx(
        EffectType.DOT_GRID_WAVES, "Dot grid waves", S,
        "Dots of varying size laid on a wave-distorted grid.",
        listOf(amount(def = 1f), size("Dot spacing", 0.45f), f("wave", "Wave", 0f, 1f, 0.6f), speed("Waves / loop", -4, 4, 1),
            ch("shape", "Dots", 0, "Round", "Squares", "Diamonds", "Rings"), f("dot", "Dot size", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("length", "Wave length", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Dots(); val back = col("back")
            val shape = v[5].toInt(); val pitch = v[0]; val amp = v[1]; val len = v[2]; val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val px = x + 0.5f - ox; val py = y + 0.5f - oy
                    val wx = sin(TAU * (py / len + v[3])); val wy = sin(TAU * (px / len - v[3]))
                    val gx = (px + amp * wx) / pitch; val gy = (py + amp * wy) / pitch
                    val mx = (floor(gx) + 0.5f) * pitch - amp * wx; val my = (floor(gy) + 0.5f) * pitch - amp * wy
                    var c = sample(src, ox + mx, oy + my); if (A(c) < 100) c = s
                    val dx = (gx - floor(gx) - 0.5f) * pitch; val dy = (gy - floor(gy) - 0.5f) * pitch
                    // the dots swell on the crests
                    val r = pitch * (0.2f + 0.36f * sqrt(lum(c))) * (1f + 0.18f * wx * wy) * v[6]
                    val cover = cl(when (shape) {
                        1 -> r * 0.9f - max(abs(dx), abs(dy))
                        2 -> r * 1.2f - abs(dx) - abs(dy)
                        3 -> r * 0.3f - abs(sqrt(dx * dx + dy * dy) - r * 0.75f)
                        else -> r - sqrt(dx * dx + dy * dy)
                    } + 0.5f)
                    val out = mixRgb(mixRgb(back, c, 0.08f), sat(shade1(c, 1.1f, 0.05f), 1.25f), cover)
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("back", "Background", 0xFF0D0F1E)),
    )

    fx(
        EffectType.LINE_SCAN_PORTRAIT, "Line scan portrait", S,
        "Wavering horizontal lines whose amplitude follows brightness.",
        listOf(amount(def = 1f), size("Line spacing", 0.4f), f("height", "Relief", 0f, 1f, 0.6f), speed("Wavers / loop", -4, 4, 1),
            ang("angle", "Line angle", 0f), f("thick", "Line thickness", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("waver", "Waver", 0f, 5f, 1f, TrackHint.HEIGHT, "×%.2f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Scan(); val back = col("back")
            val tn = Turn1(p("angle"))
            val gap = v[0]; val amp = v[1]; val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val px = tn.x(x + 0.5f - ox, y + 0.5f - oy); val py = tn.y(x + 0.5f - ox, y + 0.5f - oy)
                    val k0 = floor(py / gap).toInt()
                    var out = back
                    for (k in k0 - 1..k0 + 4) {
                        val base = (k + 0.5f) * gap
                        val c = if (tn.on) sample(src, ox + tn.bx(px, base), oy + tn.by(px, base)) else sample(src, x + 0.5f, oy + base)
                        val l = lum(c) * A(c) / 255f
                        val line = base - amp * (l - 0.35f) + gap * 0.22f * v[7] * sin(TAU * (px / (gap * 6f) - v[2] + k * 0.17f)) * (0.3f + l)
                        val cover = cl(max(0.6f, gap * (0.1f + 0.22f * l)) * v[6] - abs(py - line) + 0.5f)
                        if (cover > 0f) out = mixRgb(out, if (A(c) < 100) shade1(s, 0.6f) else sat(shade1(c, 1.1f, 0.18f), 1.2f), cover)
                    }
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("back", "Background", 0xFF07080C)),
    )

    fx(
        EffectType.CONCENTRIC_PORTRAIT, "Concentric circles portrait", S,
        "Rings with thickness from brightness, centered on the image.",
        listOf(amount(def = 1f), size("Ring spacing", 0.35f), ch("tint", "Ring color", 1, "Ink", "Picture"), speed("Rings / loop", -4, 4, 1),
            ch("shape", "Ring shape", 0, "Circles", "Squares", "Diamonds", "Hexagons"), f("wide", "Line thickness", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Rings(); val ink = col("ink"); val pap = col("paper")
            val shape = v[4].toInt(); val pitch = v[0]; val tint = v[2] > 0.5f
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val dx = x + 0.5f - cx; val dy = y + 0.5f - cy
                    val r = when (shape) {
                        1 -> max(abs(dx), abs(dy))
                        2 -> (abs(dx) + abs(dy)) * 0.7071f
                        3 -> max(abs(dx), abs(dx) * 0.5f + abs(dy) * 0.866f)
                        else -> sqrt(dx * dx + dy * dy)
                    }
                    val q = r / pitch - v[1]
                    val f = q - floor(q)
                    // the ring's middle, the same way out: one thickness across the ring
                    val mid = (floor(q) + 0.5f + v[1]) * pitch
                    var c = sample(src, cx + dx / max(r, 1e-3f) * mid, cy + dy / max(r, 1e-3f) * mid); if (A(c) < 100) c = s
                    val dark = cl((1f - lum(c)) * 1.6f - 0.15f)
                    val wid = pitch * (0.1f + 0.82f * dark) * v[5]
                    val cover = cl(wid * 0.5f - abs(f - 0.5f) * pitch + 0.5f)
                    val out = mixRgb(pap, if (tint) sat(shade1(c, 0.62f), 1.6f) else ink, cover)
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF15121E), col("paper", "Paper", 0xFFF7F0E0)), anchor = "Center",
    )

    fx(
        EffectType.KANTHA_QUILT, "Kantha quilting", S,
        "Rows of running stitches ripple across layered cloth in the picture's colors.",
        listOf(amount(def = 1f), size("Row spacing", 0.4f), f("ripple", "Ripple", 0f, 1f, 0.55f), speed("Ripples / loop", -4, 4, 1), seed(),
            ang("angle", "Row angle", 0f), f("stitch", "Stitch length", 0.4f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("patch", "Patches", 0f, 5f, 1f, TrackHint.CONTRAST, "×%.1f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Kantha(); val thread = col("thread"); val cloth = col("cloth")
            val tn = Turn1(p("angle"))
            val gap = v[0]; val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val px = tn.x(x + 0.5f - ox, y + 0.5f - oy); val py = tn.y(x + 0.5f - ox, y + 0.5f - oy)
                    val wob = gap * v[2] * sin(TAU * (px / (gap * 7f) + v[1] + py / (gap * 23f)))
                    val q = (py + wob) / gap
                    val row = floor(q).toInt(); val f = q - row
                    var c = if (tn.on) sample(src, ox + tn.bx(px, py - wob * 0.5f), oy + tn.by(px, py - wob * 0.5f)) else sample(src, x + 0.5f, y + 0.5f - wob * 0.5f); if (A(c) < 100) c = s
                    c = rgb(255, floor(rf(c) * 3f + 0.5f) / 3f, floor(gf(c) * 3f + 0.5f) / 3f, floor(bf(c) * 3f + 0.5f) / 3f)
                    c = mixRgb(c, cloth, 0.22f)
                    // patches of old cloth and its weave
                    val patch = hash(floor(px / (gap * 4f)).toInt(), floor(py / (gap * 3f)).toInt(), 3)
                    var k = 0.86f + 0.22f * sin(PIF * f) + (patch - 0.5f) * 0.18f * v[7]
                    k += (hash(x / 2, y, 4) - 0.5f) * 0.1f
                    var out = shade1(c, k)
                    val period = max(3f, gap * 1.15f) * v[6]
                    val along = fr(px / period + row * 0.37f + hash(row, 7) * 0.2f) * period
                    val len = period * 0.66f
                    val dy = abs(f - 0.5f) * gap
                    val dxe = max(0f, abs(along - len * 0.5f) - len * 0.5f + gap * 0.08f)
                    val d = sqrt(dxe * dxe + dy * dy)
                    val st = if (lum(c) > 0.62f) shade1(c, 0.35f) else thread
                    out = mixRgb(out, shade1(out, 0.6f), cl(gap * 0.2f - d + 1.5f) * 0.7f)
                    out = mixRgb(out, shade1(st, 1.12f - dy / gap * 1.2f), cl(gap * 0.13f - d + 0.5f))
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("thread", "Thread", 0xFFFFF4DC), col("cloth", "Old cloth", 0xFFC9A27A)),
    )

    fx(
        EffectType.IKAT_WEAVE, "Ikat blur weave", S,
        "Dyed threads slip sideways, giving every color edge a feathered ikat fringe.",
        listOf(amount(def = 1f), size("Thread width", 0.4f), f("slip", "Slip", 0f, 1f, 0.55f), speed("Slides / loop", 0, 4, 1), seed(),
            ch("way", "Threads run", 0, "Up and down", "Sideways"), n("bundle", "Threads in a bundle", 1, 12, 3, TrackHint.PLAIN), f("weave", "Weave relief", 0f, 3f, 1f, TrackHint.CONTRAST, "×%.2f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Ikat()
            val across = v[4] > 0.5f; val per = v[5]; val weave = v[6]
            val tw = v[0]; val slip = v[1]; val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val qx = if (across) y + 0.5f - oy else x + 0.5f - ox; val qy = if (across) x + 0.5f - ox else y + 0.5f - oy
                    val gx = qx / tw
                    val col = floor(gx).toInt()
                    // threads tied and dyed in bundles, each slipping a little on its own
                    val bundle = floor(col / per).toInt()
                    val off = slip * ((hash(bundle, 1) - 0.5f) * 1.1f + (hash(col, 2) - 0.5f) * 0.9f +
                        0.25f * sin(TAU * (v[2] + hash(col, 3))))
                    var c = if (across) sample(src, x + 0.5f + off, y + 0.5f) else sample(src, x + 0.5f, y + 0.5f + off)
                    val al = A(c); if (al == 0) continue
                    val f = gx - col
                    val weft = floor(qy / tw).toInt()
                    var k = 0.82f + 0.3f * sin(PIF * f)
                    k *= if ((col + weft) and 1 == 0) 1.06f else 0.9f
                    if (weave != 1f) k = 1f + (k - 1f) * weave
                    k += (hash(col, floor((qy + off) / (tw * 4f)).toInt(), 5) - 0.5f) * 0.14f
                    c = shade1(c, k, (hash(col, 9) - 0.5f) * 0.05f)
                    dst[i] = fin1(src[i], c)
                }
            }
        },
        clip = false,
    )

    fx(
        EffectType.LATCH_HOOK_RUG, "Latch hook rug", S,
        "Short looped yarn tufts in a knotted grid that sway a little.",
        listOf(amount(def = 1f), size("Tuft size", 0.4f), speed("Sways / loop", 0, 4, 1), seed(),
            f("yarn", "Yarn length", 0.4f, 1.2f, 1f, TrackHint.WIDTH, "×%.2f"), f("messy", "Messy", 0f, 3f, 1f, TrackHint.NOISE, "×%.1f"), f("sway", "Sway strength", 0f, 3f, 1f, TrackHint.PLAIN, "×%.1f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Rug(); val backing = col("backing")
            val sz = v[0]; val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                val o = FloatArray(2)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val px = x + 0.5f - ox; val py = y + 0.5f - oy
                    val ci = floor(px / sz).toInt(); val cj = floor(py / sz).toInt()
                    val mesh = abs(fr(px / sz * 2f) - 0.5f) < 0.16f || abs(fr(py / sz * 2f) - 0.5f) < 0.16f
                    var out = shade1(backing, if (mesh) 1f else 0.45f)
                    // rows above first: each lower row of tufts hangs over the one before it
                    for (j in cj - 1..cj) for (k in ci - 1..ci + 1) {
                        val ax = (k + 0.5f) * sz; val ay = (j + 0.15f) * sz
                        var c = sample(src, ox + ax, oy + (j + 0.5f) * sz); if (A(c) < 100) c = s
                        val sway = 0.22f * v[5] * sin(TAU * (v[1] + hash(k, j, 1)))
                        for (q in 0 until 3) {
                            val a = (q - 1) * 0.48f + sway + (hash(k, j, 2 + q) - 0.5f) * 0.35f * v[4]
                            val ln = sz * (0.95f + 0.35f * hash(k, j, 6 + q)) * v[3]
                            val r = sz * 0.23f
                            seg1(px, py, ax, ay, sin(a) * ln, cos(a) * ln, o)
                            if (o[0] >= r + 0.5f) continue
                            val across = o[0] / r
                            val twist = sin(TAU * (o[1] * 3f + across * 0.6f + q * 0.3f))
                            val tone = 1.18f - across * across * 0.6f + twist * 0.1f + (q - 1) * 0.07f - (1f - o[1]) * 0.3f
                            out = mixRgb(out, shade1(c, tone), cl(r - o[0] + 0.5f))
                        }
                    }
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("backing", "Mesh", 0xFFB89B6E)),
    )

    fx(
        EffectType.MACRAME_KNOTS, "Macrame knots", S,
        "The picture tied out of diagonal cords with a knot at every crossing.",
        listOf(amount(def = 1f), size("Cord spacing", 0.4f), speed("Sways / loop", 0, 4, 1), seed(),
            f("thick", "Cord thickness", 0.4f, 1.9f, 1f, TrackHint.WIDTH, "×%.2f"), f("knot", "Knot size", 0f, 1.6f, 1f, TrackHint.WIDTH, "×%.2f"), f("sway", "Sway strength", 0f, 5f, 1f, TrackHint.PLAIN, "×%.1f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Macrame(); val wall = col("wall")
            val pitch = v[0]; val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val py = y + 0.5f - oy
                    val px = x + 0.5f - ox + pitch * 0.12f * v[5] * sin(TAU * (py / (pitch * 6f) + v[1]))
                    val a = (px + py) * 0.7071f / pitch; val b = (px - py) * 0.7071f / pitch
                    val na = floor(a + 0.5f); val nb = floor(b + 0.5f)
                    val da = (a - na) * pitch; val db = (b - nb) * pitch
                    val half = pitch * 0.2f * v[3]
                    var out = mixRgb(wall, shade1(s, 0.3f), 0.4f)
                    /** The picture's color at cord coordinates ([p0], [q0]). */
                    fun dye(p0: Float, q0: Float): Int {
                        val c = sample(src, ox + (p0 + q0) * 0.7071f * pitch, oy + (p0 - q0) * 0.7071f * pitch)
                        return if (A(c) < 100) s else c
                    }
                    val over = (na.toInt() + nb.toInt()) and 1 == 0
                    for (pass0 in 0..1) {
                        val onA = (pass0 == 1) == over
                        val d = if (onA) da else db
                        if (abs(d) >= half + 1f) continue
                        val t0 = if (onA) b else a
                        val c = if (onA) dye(na, b) else dye(a, nb)
                        val across = d / half
                        val twist = sin(TAU * (t0 * 3.2f + across * 0.55f))
                        val cord = shade1(c, 1.15f - across * across * 0.55f + twist * 0.14f, 0.05f)
                        out = mixRgb(out, shade1(out, 0.5f), cl(half - abs(d) + 1.5f))
                        out = mixRgb(out, cord, cl(half - abs(d) + 0.5f))
                    }
                    // the knot: a wrapped bead where two cords cross
                    val r = sqrt(da * da + db * db)
                    val kr = pitch * 0.31f * v[4]
                    if (kr > 0f && r < kr + 1.5f) {
                        val c = dye(na, nb)
                        val wrap = sin(TAU * ((da - db) * 0.7071f / (pitch * 0.17f)))
                        val tone = 1.22f - (r / kr) * (r / kr) * 0.62f + wrap * 0.14f
                        out = mixRgb(out, shade1(out, 0.45f), cl(kr - r + 1.5f))
                        out = mixRgb(out, shade1(c, tone, 0.04f), cl(kr - r + 0.5f))
                    }
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("wall", "Behind", 0xFF2A2019)),
    )

    fx(
        EffectType.SASHIKO_PANEL, "Sashiko panel", S,
        "White geometric running stitches on indigo cloth, denser where the picture is bright.",
        listOf(amount(def = 1f), size("Pattern size", 0.4f), speed("Stitch runs / loop", -4, 4, 1), seed(),
            ch("motif", "Pattern", 0, "Circles", "Diamonds", "Squares"), f("thick", "Thread thickness", 0.5f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), f("dash", "Stitch length", 0.5f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Sashiko(); val cloth = col("cloth"); val thread = col("thread")
            val motif = v[4].toInt(); val m = v[0]; val lw0 = v[3]; val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val px = x + 0.5f - ox; val py = y + 0.5f - oy
                    val half = m * 0.5f
                    var c = sample(src, ox + (floor(px / half) + 0.5f) * half, oy + (floor(py / half) + 0.5f) * half); if (A(c) < 100) c = s
                    val bright = lum(c)
                    var out = shade1(cloth, 0.3f + 1.25f * bright + (hash(x, y / 2, 1) - 0.5f) * 0.18f)
                    var cover = 0f
                    /** A dash at arc position [a] of a line [d] away. */
                    fun stitch(d: Float, a: Float) {
                        val f = fr(a - v[1])
                        if (f < 0.68f) cover = max(cover, cl(lw0 - d + 0.5f))
                    }
                    val dash = max(3f, m * 0.17f) * v[5]
                    // circles that overlap: the seven treasures
                    if (bright > 0.42f) {
                        val rr = half * 1.0f
                        val off = if (bright > 0.78f) 2 else 1
                        for (q in 0 until off) {
                            val sx = px - q * half; val sy = py - q * half
                            val dx = sx - floor(sx / m + 0.5f) * m; val dy = sy - floor(sy / m + 0.5f) * m
                            val d = when (motif) {
                                1 -> abs(abs(dx) + abs(dy) - rr * 0.98f) * 0.7071f
                                2 -> abs(max(abs(dx), abs(dy)) - rr * 0.6f)
                                else -> abs(sqrt(dx * dx + dy * dy) - rr * 0.98f)
                            }
                            stitch(d, atan2(dy, dx) * rr / dash)
                        }
                    }
                    if (bright > 0.66f) {
                        val dx = abs(px - floor(px / m + 0.5f) * m); val dy = abs(py - floor(py / m + 0.5f) * m)
                        stitch(dx, py / dash); stitch(dy, px / dash)
                    }
                    if (bright <= 0.42f) {
                        // sparse crosses in the shadows
                        val dx = abs(px - floor(px / half + 0.5f) * half); val dy = abs(py - floor(py / half + 0.5f) * half)
                        val arm = m * 0.11f
                        if (dx < arm && dy < arm) cover = max(cover, cl(lw0 * 0.8f - min(dx, dy) + 0.5f))
                    }
                    out = mixRgb(out, thread, cover)
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("cloth", "Indigo", 0xFF203A78), col("thread", "Thread", 0xFFF2F0E6)),
    )
}
