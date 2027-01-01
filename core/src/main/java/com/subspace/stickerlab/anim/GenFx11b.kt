package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// Native (Rust) ports of the passes below: passes_11b.rs (keep the ids in step).
private const val NP_INFLATE = 401
private const val NP_GOOEY = 402
private const val NP_WIGGLEGRAM = 404
private const val NP_LENTICULAR = 405
private const val NP_CRUMBLE_PILE = 406
private const val NP_LENS_DIRT = 407
private const val NP_STEAMY_GLASS = 408

/*
 * The eleventh set, part two (25): fills, shape warps, time effects, staging (the element in a scene
 * prop), transitions and lens overlays. Helpers in GenFx11a.kt. CPU only.
 */

/** Where along a transition the element is (0 = gone, 1 = whole); null when nothing changes. */
private fun Gx.shown(): Float? = rev.first.takeIf { it < 0.999f }

/** [EffectType.MORPH_SHAPE]'s later shapes: triangle, hexagon, flower (both renderers draw them). */
internal fun morphExtra(path: Path, shape: Int, cx: Float, cy: Float, r: Float) {
    val n = when (shape) { 5 -> 3; 6 -> 6; else -> 60 }
    for (k in 0 until n) {
        val a = -PIF / 2f + TAU * k / n
        val rr = r * when (shape) { 5 -> 1.25f; 6 -> 1.05f; else -> 0.9f + 0.25f * cos(TAU * k / n * 6f) }
        val x = cx + cos(a) * rr; val y = cy + (if (shape == 5) r * 0.2f else 0f) + sin(a) * rr
        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
}

/** The signed distance of every pixel to the edge of the shape in [px] (alpha ≥ 128): + inside, − outside. */
private fun Gx.signedDistance(px: IntArray, cap: Float): FloatArray {
    val din = Px.distance(px, w, h, cap = cap)
    val dout = Px.distance(px, w, h, outside = true, cap = cap)
    for (i in din.indices) din[i] = if (din[i] > 0f) din[i] - 0.5f else 0.5f - dout[i]
    return din
}

fun GenReg.eleventhFxB() {
    val M = EffectGroup.MATERIAL
    val D = EffectGroup.DISTORT
    val K = EffectGroup.CAMERA
    val T = EffectGroup.TRANSITION
    val L = EffectGroup.LIGHT
    val E = EffectGroup.MEME
    val F = EffectGroup.FILTER

    // ---- fills -----------------------------------------------------------------------------------------
    fx(
        EffectType.LIQUID_FILL, "Liquid fill", M,
        "Fills up with sloshing liquid and rising bubbles, then drains (Fills: how often; at 0 it stays at its level).",
        listOf(f("level", "Level", 0f, 1f, 0.7f), amount("Tint", 0.7f), f("wave", "Slosh", 0f, 1f, 0.5f), b("empty", "Dim the empty part", true), speed("Fills / loop", 0, 4, 1), n("bubbles", "Bubbles", 0, 14, 14, TrackHint.PLAIN), b("two", "Two colors", false)),
        recolor {
            val lvl = p("level") * (if (sp == 0) 1f else 0.5f - 0.5f * cos(TAU * n * t))
            val bw = max(1f, bounds.width()); val bh = bounds.height()
            val ys = bounds.bottom - lvl * bh; val amp = p("wave") * 0.035f * u
            val tilt = amp * 0.8f * osc(1); val lc = col("color"); val dim = p("empty") > 0.5f
            val nb = i("bubbles").coerceIn(0, 14); val two = p("two") > 0.5f; val deep = col("deep"); val bx = FloatArray(nb); val by = FloatArray(nb); val br = FloatArray(nb)
            for (k in 0 until nb) {
                bx[k] = bounds.left + bw * (0.1f + 0.8f * hash(k, 1))
                by[k] = bounds.bottom - fr(hash(k, 2) + (1 + k % 2) * t) * (bounds.bottom - ys)
                br[k] = u * 0.008f * (0.5f + hash(k, 3))
            }
            val mw = max(1f, u * 0.006f)
            PixFn { c, x, y ->
                val sy = ys + amp * sin(TAU * ((x - bounds.left) / (bw * 0.6f) + 2f * t)) + tilt * (x - bounds.centerX()) / bw
                if (y + 0.5f < sy) return@PixFn if (dim) rgb(A(c), rf(c) * 0.8f, gf(c) * 0.8f, bf(c) * 0.85f) else c
                val depth = cl((y - sy) / max(1f, bh))
                var o = mixRgb(c, if (two) mix(lc, deep, depth) else lc, amt * (0.6f + 0.25f * depth))
                o = rgb(A(o), rf(o) * (1f - depth * 0.25f), gf(o) * (1f - depth * 0.25f), bf(o) * (1f - depth * 0.2f))
                if (y + 0.5f - sy < mw) o = mixRgb(o, -1, 0.45f)
                for (k in 0 until nb) {
                    if (by[k] < sy) continue
                    val d = sqrt((x + 0.5f - bx[k]).let { it * it } + (y + 0.5f - by[k]).let { it * it })
                    if (d < br[k]) { o = mixRgb(o, -1, if (d > br[k] * 0.6f) 0.6f else 0.15f); break }
                }
                o
            }
        },
        colors = listOf(col("color", "Liquid", 0xFF2E9BFF), col("deep", "Deep down", 0xFF6A2BD9)),
    )

    // ---- shape warps -----------------------------------------------------------------------------------
    fx(
        EffectType.BOILING, "Boiling", D,
        "The surface bubbles like a boiling pot: bulges swell up and pop all over it.",
        listOf(n("count", "Bubbles", 3, 40, 14, TrackHint.PLAIN), size("Bubble size", 0.45f), amount("Bulge", 0.8f), speed("Boils / loop", 1, 8, 2), seed(),
            ch("way", "Bubbles", 0, "Swell out", "Sink in"), f("light", "Light", 0f, 2.5f, 1f, TrackHint.EXPOSURE, "×%.2f"), f("rise", "Rise while boiling", 0f, 1f, 0f, TrackHint.HEIGHT)),
        warp {
            if (amt <= 0f) return@warp null
            val sg = if (i("way") == 1) -1f else 1f; val lk = p("light") * sg; val rise = p("rise") * 0.4f * bounds.height()
            val nb = i("count"); val r0 = rad * (0.06f + p("size") * 0.2f)
            val bx = FloatArray(nb); val by = FloatArray(nb); val rr = FloatArray(nb); val st = FloatArray(nb)
            for (k in 0 until nb) {
                val a = TAU * hash(k, 1); val d = sqrt(hash(k, 2)) * 0.45f
                bx[k] = bounds.centerX() + cos(a) * d * bounds.width(); by[k] = bounds.centerY() + sin(a) * d * bounds.height()
                val q = fr(n * t + hash(k, 3))
                if (rise > 0f) by[k] += rise * (0.5f - q)
                rr[k] = r0 * (0.4f + 0.6f * hash(k, 4)) * (0.2f + 0.8f * sm(0f, 0.8f, q))
                st[k] = amt * (if (q < 0.85f) sm(0f, 0.3f, q) else 1f - (q - 0.85f) / 0.15f)
            }
            WarpFn { x, y, o ->
                for (k in 0 until nb) {
                    val dx = x - bx[k]; val dy = y - by[k]; val r = rr[k]
                    if (abs(dx) > r || abs(dy) > r) continue
                    val d = sqrt(dx * dx + dy * dy); if (d >= r) continue
                    val q = 1f - d / r; val push = sqrt(q) * st[k] * 0.75f * sg
                    o[0] = bx[k] + dx * (1f - push); o[1] = by[k] + dy * (1f - push)
                    // a dome: lit on the upper left, shaded on the lower right, a bright rim as it swells
                    val rim = sm(0.0f, 0.12f, q) * (1f - sm(0.12f, 0.3f, q))
                    o[3] = st[k] * (0.35f * q * (-(dx + dy) / r) + 0.25f * rim) * lk
                    break
                }
            }
        },
    )
    fx(
        EffectType.INFLATE, "Inflate", D,
        "Swells from the edges inward as if air were pumped in, rounding everything off (Breaths: it puffs up and lets go).",
        listOf(amount("Air", 0.6f), f("round", "Roundness", 0f, 1f, 0.5f, TrackHint.WIDTH), b("shine", "Shine", true), speed("Breaths", 0, 8, 1),
            ang("light", "Light from", -135f).copy(visible = { k -> k("shine") > 0f }), f("gloss", "Shine strength", 0.2f, 3f, 1f, TrackHint.EXPOSURE, "×%.2f").copy(visible = { k -> k("shine") > 0f })),
        pass {
            val k = amt * pulse(sp); if (k <= 0.001f) return@pass null
            val rb = max(2f, (0.03f + p("round") * 0.1f) * u); val shine = p("shine") > 0.5f; val lv = inflateLight(); val lx = lv[0]; val ly = lv[1]; val gs = p("gloss")
            nativeIf(lx == 1f && ly == 1f && gs == 1f, NP_INFLATE, intArrayOf(if (shine) 1 else 0), floatArrayOf(k, rb)) { src, dst ->
                val b = Px.blur(alphas(src), w, h, max(1, (rb * 0.5f).toInt()))
                val push = k * rb * rb * 1.2f
                for (y in 0 until h) for (x in 0 until w) {
                    val gx = (b[y * w + min(w - 1, x + 1)] - b[y * w + max(0, x - 1)]) * 0.5f
                    val gy = (b[min(h - 1, y + 1) * w + x] - b[max(0, y - 1) * w + x]) * 0.5f
                    var s = sample(src, x + 0.5f + gx * push, y + 0.5f + gy * push)
                    if (A(s) == 0) continue
                    if (shine) {
                        val l = cl((gx * lx + gy * ly) * rb * 1.4f) * 0.35f * k * gs - cl(-(gx * lx + gy * ly) * rb * 1.4f) * 0.2f * k * gs
                        s = rgb(A(s), rf(s) + l, gf(s) + l, bf(s) + l)
                    }
                    dst[y * w + x] = s
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.GOOEY, "Gooey", D,
        "Turned to goo: blobs bud off the edge, stretch out on sticky necks and get pulled back in.",
        listOf(n("count", "Blobs", 2, 16, 6, TrackHint.PLAIN), size("Blob size", 0.35f), f("reach", "Reach", 0f, 1f, 0.5f, TrackHint.WIDTH), b("gloss", "Gloss", true), speed("Drips / loop", 1, 6, 1), seed(),
            ang("aim", "Aim", 90f), f("spread", "Spread", 0.05f, 1f, 1f, TrackHint.ANGLE), b("own", "Own goo color", false)),
        pass {
            val nb = i("count"); val br0 = rad * (0.05f + p("size") * 0.12f); val reach = p("reach") * rad * 0.7f
            val own = i("own") == 1; val oc = withA(col("color"), 255)
            val gloss = p("gloss") > 0.5f; val sr = max(1, (u * 0.012f).toInt())
            nativeIf(!own && p("aim") == 90f && p("spread") >= 1f, NP_GOOEY, intArrayOf(nb, if (gloss) 1 else 0, sr, seed, n), floatArrayOf(br0, reach, rad, cx, cy, t)) { src, dst ->
                val al = alphas(src)
                val ex = FloatArray(nb); val ey = FloatArray(nb); val ec = IntArray(nb); val ux = FloatArray(nb); val uy = FloatArray(nb)
                var ar = 0f; var ag = 0f; var ab = 0f; var an = 0f
                for (i in src.indices) if (A(src[i]) > 128) { ar += rf(src[i]); ag += gf(src[i]); ab += bf(src[i]); an += 1f }
                val avg = if (an > 0f) rgb(255, ar / an, ag / an, ab / an) else 0
                for (k in 0 until nb) {
                    val a = gooWay(k, nb)
                    ux[k] = cos(a); uy[k] = sin(a)
                    var d = 0f; var last = 0f
                    while (d < rad * 2.5f) {
                        val xx = (cx + ux[k] * d).toInt(); val yy = (cy + uy[k] * d).toInt()
                        if (xx !in 0 until w || yy !in 0 until h) break
                        if (al[yy * w + xx] > 0.5f) last = d
                        d += 1f
                    }
                    ex[k] = cx + ux[k] * (last - br0 * 0.3f); ey[k] = cy + uy[k] * (last - br0 * 0.3f)
                    ec[k] = sample(src, cx + ux[k] * max(0f, last - 2f), cy + uy[k] * max(0f, last - 2f)).let { if (A(it) < 100) avg else it }
                }
                val px = FloatArray(nb); val py = FloatArray(nb); val pr = FloatArray(nb)
                for (k in 0 until nb) {
                    val q = sin(PIF * fr(n * t + hash(k, 2)))
                    px[k] = ex[k] + ux[k] * reach * q; py[k] = ey[k] + uy[k] * reach * q
                    pr[k] = br0 * (1f - 0.3f * q)
                }
                val f = Px.blur(al, w, h, sr)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    var v = f[i]; var bk = -1; var bv = 0f
                    for (k in 0 until nb) {
                        val dx = x + 0.5f - px[k]; val dy = y + 0.5f - py[k]
                        val r = pr[k] * 1.6f
                        val g1 = cl(1f - (dx * dx + dy * dy) / (r * r)).let { it * it }
                        // the neck: distance to the segment from the edge to the blob
                        val sx = px[k] - ex[k]; val sy = py[k] - ey[k]; val sl = (sx * sx + sy * sy).coerceAtLeast(1e-3f)
                        val tq = cl(((x + 0.5f - ex[k]) * sx + (y + 0.5f - ey[k]) * sy) / sl)
                        val nx = x + 0.5f - (ex[k] + sx * tq); val ny = y + 0.5f - (ey[k] + sy * tq)
                        val nr = pr[k] * 0.8f
                        val g2 = cl(1f - (nx * nx + ny * ny) / (nr * nr)).let { it * it } * 0.8f
                        val g = max(g1, g2)
                        v += g
                        if (g > bv) { bv = g; bk = k }
                    }
                    val a = sm(0.42f, 0.58f, v)
                    val s = src[i]
                    if (a <= 0f && A(s) == 0) continue
                    var o = if (A(s) > 100) s else if (own) oc else if (bk >= 0) ec[bk] else avg
                    if (gloss && A(s) <= 100) {
                        val l = 0.3f * cl(1f - abs(v - 0.62f) * 8f)
                        o = rgb(255, rf(o) + l, gf(o) + l, bf(o) + l)
                    }
                    dst[i] = withA(o, max(A(s), (a * 255f).toInt()))
                }
            }
        },
        clip = false,
        colors = listOf(col("color", "Goo", 0xFF7BE04B)),
    )
    fx(
        EffectType.MORPH_SHAPE, "Morph to shape", D,
        "Melts into a simple shape and back (Morphs: how often; at 0 it stays between the two by Morph).",
        listOf(ch("shape", "Shape", 0, "Circle", "Heart", "Star", "Square", "Diamond", "Triangle", "Hexagon", "Flower"), amount("Morph", 1f), size("Shape size", 0.5f), b("fill", "Fill with color", false), speed("Morphs / loop", 0, 8, 1)),
        pass {
            val k0 = amt * (if (sp == 0) 1f else pulse(sp)); if (k0 <= 0.001f) return@pass null
            val k = k0 * k0 * (3f - 2f * k0)
            val r = rad * (0.6f + p("size") * 0.8f); val shp = i("shape"); val fillC = col("color"); val useFill = p("fill") > 0.5f
            val target = picture(layers = false) { c, pt ->
                pt.style = Paint.Style.FILL; pt.color = -1
                val path = Path()
                when (shp) {
                    0 -> path.addCircle(cx, cy, r, Path.Direction.CW)
                    1 -> heart(path, cx, cy + r * 0.15f, r * 0.85f)
                    2 -> star(path, cx, cy, r * 1.1f, 5, 0.5f)
                    3 -> path.addRect(cx - r * 0.85f, cy - r * 0.85f, cx + r * 0.85f, cy + r * 0.85f, Path.Direction.CW)
                    4 -> { path.moveTo(cx, cy - r * 1.15f); path.lineTo(cx + r * 0.9f, cy); path.lineTo(cx, cy + r * 1.15f); path.lineTo(cx - r * 0.9f, cy); path.close() }
                    else -> morphExtra(path, shp, cx, cy, r)
                }
                c.drawPath(path, pt)
            }
            PassFn { src, dst ->
                val cap = rad * 2f
                val se = signedDistance(src, cap); val st = signedDistance(target, cap)
                var ar = 0f; var ag = 0f; var ab = 0f; var an = 0f
                for (i in src.indices) if (A(src[i]) > 128) { ar += rf(src[i]); ag += gf(src[i]); ab += bf(src[i]); an += 1f }
                val avg = if (an > 0f) rgb(255, ar / an, ag / an, ab / an) else fillC
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val a = cl(lerp(se[i], st[i], k) + 0.5f); if (a <= 0f) continue
                    var o = src[i]
                    if (A(o) < 128) {
                        var sx = x + 0.5f; var sy = y + 0.5f; o = avg
                        for (kk in 0 until 5) {
                            sx = cx + (sx - cx) * 0.75f; sy = cy + (sy - cy) * 0.75f
                            val v = sample(src, sx, sy); if (A(v) >= 128) { o = v; break }
                        }
                    }
                    if (useFill) o = mix(o, fillC, k)
                    dst[i] = withA(o, (a * 255f).toInt())
                }
            }
        },
        colors = listOf(col("color", "Fill", 0xFFFF5C8A)), anchor = "Center", clip = false,
    )
    fx(
        EffectType.WIGGLEGRAM, "Wigglegram", D,
        "Fake 3D by wiggling between a few viewpoints: near parts move against far ones (Choppy: three views like a stereo camera).",
        listOf(amount("Depth", 0.5f), ch("depth", "Depth from", 0, "Shape", "Brightness"), b("choppy", "Choppy (3 views)", true), speed("Wiggles / loop", 1, 12, 4),
            ang(label = "Direction", def = 0f), f("focus", "Still depth", 0f, 1f, 0.5f)),
        pass {
            if (amt <= 0f) return@pass null
            val v = if (p("choppy") > 0.5f) intArrayOf(-1, 0, 1, 0)[(fr(n * t) * 4f).toInt().coerceIn(0, 3)].toFloat() else sin(TAU * n * t)
            val sh = amt * 0.07f * u * v; if (abs(sh) < 0.01f) return@pass null
            val byLum = i("depth") == 1; val fo = p("focus"); val flat = p("angle") == 0f; val aa = p("angle") * PIF / 180f; val ca = cos(aa); val sa = sin(aa)
            nativeIf(flat && fo == 0.5f, NP_WIGGLEGRAM, intArrayOf(if (byLum) 1 else 0), floatArrayOf(sh, rad)) { src, dst ->
                val dep = if (byLum) FloatArray(src.size) { i -> lum(src[i]) } else heightOf(src, rad * 0.5f)
                for (y in 0 until h) for (x in 0 until w) {
                    if (!flat) {
                        val k1 = sh * (dep[y * w + x] - fo) * 2f
                        val k2 = sh * (bil(dep, x + 0.5f - k1 * ca, y + 0.5f - k1 * sa) - fo) * 2f
                        dst[y * w + x] = sample(src, x + 0.5f - k2 * ca, y + 0.5f - k2 * sa)
                        continue
                    }
                    val x1 = x + 0.5f - sh * (dep[y * w + x] - fo) * 2f
                    val x2 = x + 0.5f - sh * (bil(dep, x1, y + 0.5f) - fo) * 2f
                    dst[y * w + x] = sample(src, x2, y + 0.5f)
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.LENTICULAR, "Lenticular", D,
        "A ridged lenticular print: as it tilts, the stripes switch between the element and another version of it.",
        listOf(ch("other", "Other image", 0, "Mirrored", "Inverted", "Hue flipped", "Color"), size("Stripe width", 0.25f), speed("Tilts / loop", 1, 8, 1),
            ch("dir", "Stripes", 0, "Upright", "Level"), f("ridges", "Ridges", 0f, 3f, 1f, TrackHint.OPACITY, "×%.2f"), ang("hue", "Hue turn", 180f).copy(visible = { k -> Math.round(k("other")) == 2 })),
        pass {
            val s = max(2f, (0.004f + p("size") * 0.02f) * u); val ot = i("other"); val oc = col("color")
            val level = i("dir") == 1; val rd = p("ridges"); val hue = p("hue"); val bt = bounds.top
            val f = 0.5f + 0.5f * sin(TAU * sp * t)
            nativeIf(!level && rd == 1f && hue == 180f, NP_LENTICULAR, intArrayOf(ot, oc), floatArrayOf(s, f, cx, bounds.left)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val a = src[y * w + x]
                    val bimg = when (ot) {
                        0 -> sample(src, 2f * cx - x - 0.5f, y + 0.5f)
                        1 -> if (A(a) == 0) 0 else rgb(A(a), 1f - rf(a), 1f - gf(a), 1f - bf(a))
                        2 -> if (A(a) == 0) 0 else hueRot(a, hue)
                        else -> if (A(a) == 0) 0 else mixRgb(a, oc, 0.75f)
                    }
                    if (A(a) == 0 && A(bimg) == 0) continue
                    val uu = if (level) fr((y - bt) / s) else fr((x - bounds.left) / s)
                    val view = f + (if (level) (y - cy) / h else (x - cx) / w) * 0.4f
                    val bw = sm(0.4f, 0.6f, view + (uu - 0.5f) * 0.12f)
                    val o = if (A(a) == 0) fade(bimg, bw) else if (A(bimg) == 0) fade(a, 1f - bw) else mix(a, bimg, bw)
                    val sh = if (rd == 1f) 0.86f + 0.14f * sin(PIF * uu) else 1f - rd * 0.14f * (1f - sin(PIF * uu))
                    val spc = cl(1f - abs(uu - fr(view)) * 5f).pow(6f) * 0.25f * rd
                    dst[y * w + x] = rgb(A(o), rf(o) * sh + spc, gf(o) * sh + spc, bf(o) * sh + spc)
                }
            }
        },
        colors = listOf(col("color", "Other color", 0xFF2EC4FF)), clip = false,
    )

    // ---- time ------------------------------------------------------------------------------------------
    fx(
        EffectType.ONION_SKIN, "Onion skin", EffectGroup.CAMERA,
        "Shows the frames before (red) and after (green) faintly around the element, like animation software.",
        listOf(n("count", "Frames each way", 1, 6, 2, TrackHint.PLAIN), f("gap", "Frame gap", 0f, 1f, 0.3f), f("opacity", "Opacity", 0f, 1f, 0.5f), b("future", "Show next frames", true), f("spread", "Side offset", 0f, 1f, 0f, TrackHint.WIDTH), ang(def = 0f)),
        draw { c, p ->
            val nc = i("count"); val dt = 0.01f + p("gap") * 0.08f; val op = p("opacity"); val fut = p("future") > 0.5f
            val cp = col("past"); val cn = col("next")
            val away = p("spread") * u * 0.06f; val ar = Math.toRadians(p("angle").toDouble()).toFloat()
            for (k in nc downTo 1) {
                if (!own(k)) continue
                val a = op * (1f - (k - 1f) / nc)
                for (side in 0..1) {
                    if (side == 1 && !fut) continue
                    p.reset(); p.isFilterBitmap = true; p.isAntiAlias = true
                    p.colorFilter = android.graphics.ColorMatrixColorFilter(solidCm(if (side == 0) cp else cn, 0.45f))
                    p.alpha = (a * 255f).toInt()
                    val d = away * k * (if (side == 0) -1f else 1f)
                    c.save(); c.translate(cos(ar) * d, sin(ar) * d)
                    drawAt(c, p, if (side == 0) t - k * dt else t + k * dt)
                    c.restore()
                }
            }
            lay(c, p); true
        },
        colors = listOf(col("past", "Before", 0xFFFF4040), col("next", "After", 0xFF30D060)), clip = false,
    )
    fx(
        EffectType.SPEED_RAMP, "Speed ramp", K,
        "Plays the element's motion at another pace: slow motion, held poses, backwards or there and back (draws the bare element when it cannot move the layer).",
        listOf(ch("mode", "Timing", 0, "Slow in the middle", "Freeze frames", "Reverse", "Boomerang", "Fast in the middle", "Stutter", "Rocks to and fro", "Random poses", "Speeds up"), amount(def = 0.7f), speed("Repeats / loop", 1, 4, 1), n("ghosts", "Ghosts of poses before", 0, 4, 0, TrackHint.PLAIN)),
        draw { c, p ->
            if (ctx.moveTo == null && ctx.drawBase == null) return@draw false
            val tn = TAU * n
            fun at(t: Float): Float = when (i("mode")) {
                0 -> t + amt * sin(tn * t) / tn
                1 -> { val segs = 4 * n; val q = t * segs; (floor(q) + sm(amt.coerceAtMost(0.95f), 1f, fr(q))) / segs }
                2 -> 1f - t
                3 -> 1f - abs(1f - 2f * fr(n * t))
                4 -> t - amt * sin(tn * t) / tn
                // every third step jumps back and plays again
                5 -> { val segs = 12 * n; val k = floor(t * segs); if (k.toInt() % 3 == 2) t - amt / segs else t }
                6 -> t + amt * 0.25f * sin(tn * 2f * t) / n
                7 -> { val segs = 6 * n; val k = Math.floorMod(floor(t * segs).toInt(), segs); if (hash(k, 61) < amt) hash(k, 62) else t }
                // slowly first, the rest of the way at the end
                else -> { val q = fr(n * t); (floor(n * t) + lerp(q, q * q * q, amt)) / n }
            }
            val gh = i("ghosts")
            for (k in gh downTo 0) {
                p.reset(); p.isFilterBitmap = true; p.isAntiAlias = true
                if (k > 0) p.alpha = (255f * 0.6f * (1f - k / (gh + 1f))).toInt()
                drawAt(c, p, at(t - k * 0.035f))
            }
            true
        },
        clip = false,
    )
    fx(
        EffectType.ZOETROPE, "Zoetrope", EffectGroup.CAMERA,
        "Copies of the element at different moments spin around a drum and flicker past its slits, like a Victorian zoetrope.",
        listOf(n("count", "Frames", 6, 24, 12, TrackHint.PLAIN), size("Drum size", 0.5f), b("slits", "Slits", true), speed("Turns / loop", -4, 4, 1), lineW(), lineSoft(), f("view", "Seen from above", 0.05f, 0.8f, 0.28f)),
        draw { c, p ->
            val nc = i("count"); val rx = rad * (0.9f + p("size") * 0.9f); val ry = rx * p("view")
            val sc = (TAU * rx / nc / max(bounds.width(), bounds.height())) * 0.85f
            val dc = col("drum"); val ch0 = bounds.height() * sc
            // back wall of the drum
            fill(p, mix(dc, 0xFF000000.toInt(), 0.35f)); c.drawOval(cx - rx * 1.06f, cy - ry - ch0 * 0.7f, cx + rx * 1.06f, cy + ry + ch0 * 0.2f, p)
            val order = (0 until nc).sortedBy { k -> cos(TAU * (k.toFloat() / nc + sp * t)) }
            val mx = Matrix()
            for (k in order) {
                val a = TAU * (k.toFloat() / nc + sp * t); val z = cos(a)
                val px = cx + rx * sin(a); val py = cy + ry * z
                val ds = sc * (0.8f + 0.2f * (z + 1f) * 0.5f)
                mx.reset(); mx.postTranslate(-bounds.centerX(), -bounds.bottom); mx.postScale(ds * (0.35f + 0.65f * abs(z)), ds); mx.postTranslate(px, py)
                p.reset(); p.isFilterBitmap = true; p.isAntiAlias = true
                if (z < 0f) p.colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setScale(0.55f, 0.55f, 0.55f, 1f) })
                c.save(); c.concat(mx); drawAt(c, p, t + k.toFloat() / nc); c.restore()
                if (p("slits") > 0.5f && z > 0f) {
                    val sa = a + PIF / nc; val sxp = cx + rx * sin(sa); val syp = cy + ry * cos(sa)
                    fill(p, dc); val hw = TAU * rx / nc * 0.22f * abs(cos(sa))
                    c.drawRect(sxp - hw, syp - ch0 * 1.05f, sxp + hw, syp + ch0 * 0.08f, p)
                }
            }
            stroke(p, dc, max(1f, u * 0.008f))
            c.drawOval(cx - rx * 1.06f, cy + ry * 0.85f - ry, cx + rx * 1.06f, cy + ry * 0.85f + ry, p)
            c.drawOval(cx - rx * 1.06f, cy - ch0 - ry * 1.1f, cx + rx * 1.06f, cy - ch0 + ry * 0.9f, p)
            true
        },
        colors = listOf(col("drum", "Drum", 0xFF3A2A20)), anchor = "Center", clip = false,
    )

    // ---- staging ---------------------------------------------------------------------------------------
    fx(
        EffectType.OUT_OF_BOUNDS, "Out of bounds", E,
        "Inside a tilted picture frame, with the top of the element breaking out in front of it.",
        listOf(f("cut", "Frame top", 0f, 1f, 0.45f), size("Frame width", 0.5f), ang("tilt", "Tilt", 8f), speed("Bobs", 0, 4, 1), f("border", "Frame border", 0.3f, 4f, 1f, TrackHint.WIDTH)),
        draw { c, p ->
            val bw = bounds.width(); val bh = bounds.height()
            val fw = bw * (0.6f + p("size") * 0.6f); val top = bounds.top + bh * p("cut"); val bot = bounds.bottom + bh * 0.08f
            val fcx = bounds.centerX(); val fcy = (top + bot) / 2f + (if (sp == 0) 0f else bh * 0.015f * osc(sp))
            val rot = p("tilt") + (if (sp == 0) 0f else 2f * osc(sp, 0.25f))
            val mx = Matrix(); mx.setRotate(rot, fcx, fcy)
            val pts = floatArrayOf(fcx - fw / 2, fcy - (bot - top) / 2, fcx + fw / 2, fcy - (bot - top) / 2, fcx + fw / 2, fcy + (bot - top) / 2, fcx - fw / 2, fcy + (bot - top) / 2)
            mx.mapPoints(pts)
            val outer = Path().apply { moveTo(pts[0], pts[1]); lineTo(pts[2], pts[3]); lineTo(pts[4], pts[5]); lineTo(pts[6], pts[7]); close() }
            val bd = max(2f, u * 0.025f) * p("border")
            val inner = Path(); val im = Matrix(); im.setRotate(rot, fcx, fcy)
            inner.addRect(fcx - fw / 2 + bd, fcy - (bot - top) / 2 + bd, fcx + fw / 2 - bd, fcy + (bot - top) / 2 - bd, Path.Direction.CW); inner.transform(im)
            fill(p, 0x40000000); c.save(); c.translate(bd * 0.6f, bd * 0.8f); c.drawPath(outer, p); c.restore()
            fill(p, col("border")); c.drawPath(outer, p)
            fill(p, col("panel")); c.drawPath(inner, p)
            c.save(); c.clipPath(inner); lay(c, p); c.restore()
            // above the frame's top edge: the element in front
            val dx = pts[2] - pts[0]; val dy = pts[3] - pts[1]; val dl = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
            val ux = dx / dl; val uy = dy / dl; val big = (w + h).toFloat() * 2f
            val above = Path().apply {
                moveTo(pts[0] - ux * big, pts[1] - uy * big); lineTo(pts[2] + ux * big, pts[3] + uy * big)
                lineTo(pts[2] + ux * big + uy * big, pts[3] + uy * big - ux * big); lineTo(pts[0] - ux * big + uy * big, pts[1] - uy * big - ux * big); close()
            }
            c.save(); c.clipPath(above); lay(c, p); c.restore()
            true
        },
        colors = listOf(col("panel", "Picture", 0xFF7FD4FF), col("border", "Frame", 0xFFFFFFFF)), clip = false,
    )
    fx(
        EffectType.SNOW_GLOBE, "Snow globe", E,
        "Inside a snow globe: shaken, the snow swirls up and settles slowly back down.",
        listOf(size("Globe size", 0.5f), n("count", "Snowflakes", 10, 200, 70, TrackHint.PLAIN), speed("Shakes / loop", 1, 4, 1), seed(), lineW(), lineSoft(), ch("flakes", "Inside", 0, "Snow", "Hearts", "Stars", "Confetti")),
        draw { c, p ->
            val gr = rad * (1.05f + p("size") * 0.6f)
            val gx = bounds.centerX(); val gy = bounds.bottom - gr * 0.8f
            val globe = Path().apply { addCircle(gx, gy, gr, Path.Direction.CW) }
            fill(p, 0x2A9FD8FF); c.drawPath(globe, p)
            lay(c, p)
            val q = fr(n * t)
            val lift = if (q < 0.1f) sm(0f, 0.1f, q) else 1f - sm(0.1f, 1f, q).pow(0.7f)
            c.save(); c.clipPath(globe)
            fill(p, col("snow"))
            val floorY = gy + gr * 0.72f
            val kind = i("flakes"); val bit = Path()
            for (k in 0 until i("count")) {
                val rxp = gx + (hash(k, 1) - 0.5f) * gr * 1.3f; val ryp = floorY - hash(k, 2) * gr * 0.08f
                val ax = gx + (hash(k, 3) - 0.5f) * gr * 1.6f + sin(TAU * (2f * q + hash(k, 4))) * gr * 0.18f
                val ay = gy + (hash(k, 5) - 0.6f) * gr * 1.5f
                val fx0 = lerp(rxp, ax, lift); val fy0 = lerp(ryp, ay, lift); val fs = max(0.8f, u * 0.006f * (0.5f + hash(k, 6)))
                when (kind) {
                    1 -> { heart(bit, fx0, fy0, fs * 1.8f); c.drawPath(bit, p) }
                    2 -> { star(bit, fx0, fy0, fs * 2.2f, 5, 0.45f, hash(k, 7) * TAU); c.drawPath(bit, p) }
                    3 -> {
                        fill(p, fromHsv(hash(k, 8), 0.75f, 1f))
                        c.save(); c.rotate(hash(k, 7) * 360f + q * 360f, fx0, fy0)
                        c.drawRect(fx0 - fs * 1.8f, fy0 - fs, fx0 + fs * 1.8f, fy0 + fs, p); c.restore()
                    }
                    else -> c.drawCircle(fx0, fy0, fs, p)
                }
            }
            c.restore()
            stroke(p, 0x70FFFFFF, max(1f, u * 0.006f)); c.drawPath(globe, p)
            stroke(p, 0x90FFFFFF.toInt(), max(1f, u * 0.012f))
            c.drawArc(RectF(gx - gr * 0.8f, gy - gr * 0.8f, gx + gr * 0.8f, gy + gr * 0.8f), 200f, 50f, false, p)
            val bc = col("base"); val by0 = gy + gr * 0.78f; val by1 = by0 + gr * 0.38f
            val base = Path().apply { moveTo(gx - gr * 0.72f, by0); lineTo(gx + gr * 0.72f, by0); lineTo(gx + gr * 0.85f, by1); lineTo(gx - gr * 0.85f, by1); close() }
            fill(p, bc); c.drawPath(base, p)
            fill(p, mix(bc, -1, 0.25f)); c.drawRect(gx - gr * 0.75f, by0, gx + gr * 0.75f, by0 + gr * 0.06f, p)
            true
        },
        colors = listOf(col("base", "Base", 0xFF8B3A2E), col("snow", "Snow", 0xF0FFFFFF)), clip = false,
    )
    fx(
        EffectType.HOLO_PROJECTOR, "Hologram projector", L,
        "Beamed up from a projector: see-through blue light, scan lines, flicker and the odd glitch.",
        listOf(amount("Flicker", 0.5f), f("lines", "Scan lines", 0f, 1f, 0.5f), b("base", "Projector", true), speed("Glitches / loop", 0, 8, 2), lineW(), lineSoft(), f("spacing", "Line spacing", 0.5f, 4f, 1f)),
        draw { c, p ->
            val hc = col("color"); val bw = bounds.width(); val bh = bounds.height()
            val ex = bounds.centerX(); val ey = bounds.bottom + bh * 0.08f; val ew = bw * 0.22f
            if (p("base") > 0.5f) {
                val cone = Path().apply { moveTo(ex - ew, ey); lineTo(ex + ew, ey); lineTo(bounds.right, bounds.top); lineTo(bounds.left, bounds.top); close() }
                p.reset(); p.isAntiAlias = true
                p.shader = LinearGradient(0f, ey, 0f, bounds.top, withA(hc, 0x50), withA(hc, 0), Shader.TileMode.CLAMP)
                c.drawPath(cone, p)
            }
            val fl = 1f - amt * 0.35f * (0.5f + 0.5f * tnoise(6, 0.2f))
            val gl = if (sp != 0 && tnoise(sp, 0.7f) > 0.55f) u * 0.02f * tnoise(sp * 3, 0.1f) else 0f
            val sl = c.saveLayer(null, null)
            val mx = Matrix(); mx.setTranslate(gl, 0f)
            lay(c, p, mx, 0.8f * fl, solidCm(hc, 0.75f))
            val ls = max(2f, u * 0.008f) * p("spacing"); val lh = ls * 0.45f * p("lines")
            if (lh > 0.2f) {
                p.reset(); p.blendMode = BlendMode.DST_OUT; p.color = 0xC0000000.toInt()
                var y = bounds.top - ls + fr(2f * t) * ls
                while (y < bounds.bottom + ls) { c.drawRect(bounds.left - u * 0.05f, y, bounds.right + u * 0.05f, y + lh, p); y += ls }
            }
            p.reset(); p.blendMode = BlendMode.SRC_ATOP; p.color = 0x55FFFFFF
            val by = bounds.top + fr(t) * bh; c.drawRect(bounds.left - u * 0.05f, by, bounds.right + u * 0.05f, by + bh * 0.06f, p)
            c.restoreToCount(sl)
            if (p("base") > 0.5f) {
                fill(p, 0xFF2A2F38.toInt()); c.drawOval(ex - ew * 1.3f, ey - ew * 0.25f, ex + ew * 1.3f, ey + ew * 0.35f, p)
                stroke(p, hc, max(1f, u * 0.006f)); c.drawOval(ex - ew, ey - ew * 0.2f, ex + ew, ey + ew * 0.15f, p)
            }
            true
        },
        colors = listOf(col("color", "Light", 0xFF4FE3FF)), clip = false,
    )
    fx(
        EffectType.TRACTOR_BEAM, "Tractor beam", E,
        "A flying saucer beams the element up, wobbling and stretching, then sets it back down.",
        listOf(f("lift", "Lift height", 0f, 1f, 0.5f, TrackHint.WIDTH), size("Saucer size", 0.4f), speed("Lifts / loop", 1, 4, 1), lineW(), lineSoft(), n("lights", "Saucer lights", 3, 12, 5, TrackHint.PLAIN)),
        draw { c, p ->
            val bw = bounds.width(); val bh = bounds.height(); val q = fr(n * t)
            val up = sm(0.1f, 0.45f, q) * (1f - sm(0.6f, 0.95f, q))
            val power = sm(0.02f, 0.1f, q) * (1f - sm(0.93f, 1f, q))
            val sw = bw * (0.45f + p("size") * 0.5f); val sx = bounds.centerX() + bw * 0.03f * osc(2 * n); val sy = bounds.top - bh * (0.3f + p("lift") * 0.55f)
            val bc = col("beam")
            if (power > 0f) {
                val beam = Path().apply { moveTo(sx - sw * 0.15f, sy); lineTo(sx + sw * 0.15f, sy); lineTo(bounds.right + bw * 0.05f, bounds.bottom); lineTo(bounds.left - bw * 0.05f, bounds.bottom); close() }
                p.reset(); p.isAntiAlias = true
                p.shader = LinearGradient(0f, sy, 0f, bounds.bottom, withA(bc, (0x80 * power).toInt()), withA(bc, (0x30 * power).toInt()), Shader.TileMode.CLAMP)
                c.drawPath(beam, p)
                stroke(p, withA(bc, (0x90 * power).toInt()), max(1f, u * 0.004f))
                for (k in 0 until 3) {
                    val f = fr(k / 3f + 2f * t); val yy = lerp(sy, bounds.bottom, f); val hw = lerp(sw * 0.15f, bw * 0.55f, f)
                    c.drawOval(bounds.centerX() - hw, yy - hw * 0.12f, bounds.centerX() + hw, yy + hw * 0.12f, p)
                }
            }
            val mx = Matrix()
            mx.postScale(1f - 0.05f * up, 1f + 0.1f * up, bounds.centerX(), bounds.bottom)
            mx.postRotate(sin(TAU * 3f * q) * 6f * up, bounds.centerX(), bounds.centerY())
            mx.postTranslate(0f, -up * (bounds.bottom - sy - bh) * 0.7f)
            lay(c, p, mx)
            val shc = col("ship")
            fill(p, mix(shc, -1, 0.5f)); c.drawOval(sx - sw * 0.22f, sy - sw * 0.24f, sx + sw * 0.22f, sy + sw * 0.08f, p)
            fill(p, shc); c.drawOval(sx - sw * 0.5f, sy - sw * 0.08f, sx + sw * 0.5f, sy + sw * 0.1f, p)
            val nl = i("lights")
            for (k in 0 until nl) {
                val on = (step(10) + k) % 2 == 0
                fill(p, if (on) 0xFFFFE14D.toInt() else 0xFF7A6A20.toInt())
                val lx = if (nl == 5) sx + (k - 2) * sw * 0.18f else sx + (k - (nl - 1) / 2f) * sw * 0.72f / (nl - 1)
                c.drawCircle(lx, sy + sw * 0.01f, max(1f, sw * 0.025f), p)
            }
            true
        },
        colors = listOf(col("beam", "Beam", 0xFF9CFF7A), col("ship", "Saucer", 0xFFB8C2CC)), clip = false,
    )

    // ---- transitions -----------------------------------------------------------------------------------
    fx(
        EffectType.PORTAL, "Portal", T,
        "A swirling portal opens underneath, the element rises out of it and it closes, then the other way round.",
        reveal(size("Portal size", 0.5f), ch("side", "Portal", 0, "Below", "Above")),
        draw { c, p ->
            val f = rev.first
            if (f >= 0.999f) { lay(c, p); return@draw true }
            val bh = bounds.height()
            val above = i("side") == 1
            val pcx = bounds.centerX(); val pcy = if (above) bounds.top else bounds.bottom
            // the portal opens, holds while the element rises, and closes as it is out
            val ps = sqrt(sin(PIF * f).coerceAtLeast(0f))
            val prx = bounds.width() * (0.4f + p("size") * 0.4f) * ps
            val pry = prx * 0.28f
            val c1 = col("c1"); val c2 = col("c2")
            if (prx > 0.5f) {
                p.reset(); p.isAntiAlias = true
                val sg = SweepGradient(pcx, pcy, intArrayOf(c1, c2, c1, c2, c1), null)
                val gm = Matrix(); gm.setRotate(720f * t, pcx, pcy); sg.setLocalMatrix(gm)
                p.shader = sg; c.drawOval(pcx - prx, pcy - pry, pcx + prx, pcy + pry, p)
                fill(p, 0xFF0A0418.toInt()); c.drawOval(pcx - prx * 0.72f, pcy - pry * 0.72f, pcx + prx * 0.72f, pcy + pry * 0.72f, p)
            }
            val e = sm(0.12f, 0.9f, f)
            c.save()
            if (above) c.clipRect(-w.toFloat(), pcy, 2f * w, 2f * h) else c.clipRect(-w.toFloat(), -h.toFloat(), 2f * w, pcy)
            val mx = Matrix(); mx.setTranslate(0f, (1f - e) * bh * 1.05f * (if (above) -1f else 1f))
            lay(c, p, mx); c.restore()
            if (prx > 0.5f) {
                stroke(p, c2, max(1.5f, pry * 0.25f))
                c.drawArc(RectF(pcx - prx * 0.86f, pcy - pry * 0.86f, pcx + prx * 0.86f, pcy + pry * 0.86f), if (above) 180f else 0f, 180f, false, p)
            }
            true
        },
        colors = listOf(col("c1", "Swirl 1", 0xFF7B2FFF), col("c2", "Swirl 2", 0xFF2EF5FF)), clip = false,
    )
    fx(
        EffectType.PUNCH_THROUGH, "Punch through", T,
        "Bursts through a paper wall, leaving a torn hole with curled flaps, then goes back behind it.",
        reveal(f("margin", "Paper margin", 0f, 1f, 0.4f, TrackHint.WIDTH), seed(), n("points", "Tear points", 6, 40, 18, TrackHint.PLAIN)),
        draw { c, p ->
            val f = rev.first
            val mg = rad * (0.1f + p("margin") * 0.4f)
            val paper = RectF(bounds.left - mg, bounds.top - mg, bounds.right + mg, bounds.bottom + mg)
            val hr = rad * 1.35f * sm(0f, 0.7f, f); val nv = i("points")
            val hx = FloatArray(nv); val hy = FloatArray(nv)
            for (k in 0 until nv) {
                val a = TAU * k / nv; val r = hr * (0.75f + 0.4f * hash(k, 1))
                hx[k] = cx + cos(a) * r; hy[k] = cy + sin(a) * r
            }
            val hole = Path(); if (hr > 0.5f) { hole.moveTo(hx[0], hy[0]); for (k in 1 until nv) hole.lineTo(hx[k], hy[k]); hole.close() }
            val wall = Path().apply { addRect(paper, Path.Direction.CW); addPath(hole); fillType = Path.FillType.EVEN_ODD }
            val pc = col("paper")
            val es = 0.7f + 0.3f * sm(0.1f, 0.8f, f)
            val mx = Matrix(); mx.setScale(es, es, cx, cy)
            if (f < 0.5f && hr > 0.5f) { c.save(); c.clipPath(hole); lay(c, p, mx); c.restore() }
            fill(p, pc); c.drawPath(wall, p)
            stroke(p, mix(pc, 0xFF000000.toInt(), 0.15f), max(1f, u * 0.004f)); c.drawRect(paper, p)
            if (hr > 0.5f) for (k in 0 until nv) {
                val k2 = (k + 1) % nv; val mxp = (hx[k] + hx[k2]) / 2f; val myp = (hy[k] + hy[k2]) / 2f
                val ox = cx + (mxp - cx) * 1.3f; val oy = cy + (myp - cy) * 1.3f
                val flap = Path().apply { moveTo(hx[k], hy[k]); lineTo(ox, oy); lineTo(hx[k2], hy[k2]); close() }
                fill(p, mix(pc, -1, 0.5f)); c.drawPath(flap, p)
                stroke(p, mix(pc, 0xFF000000.toInt(), 0.25f), max(0.8f, u * 0.003f)); c.drawPath(flap, p)
            }
            if (f >= 0.5f) lay(c, p, mx)
            true
        },
        colors = listOf(col("paper", "Paper", 0xFFF2E6CF)), anchor = "Center", clip = false,
    )
    fx(
        EffectType.RADAR_REVEAL, "Radar sweep", T,
        "Revealed by a sweeping radar arm with a green afterglow, then swept away again.",
        reveal(f("glow", "Afterglow", 0f, 1f, 0.6f), n("arms", "Arms", 1, 6, 1, TrackHint.PLAIN)),
        recolor {
            val f = rev.first; if (f >= 0.999f) return@recolor null
            val gc = col("color"); val gl = p("glow"); val arms = i("arms")
            PixFn { c, x, y ->
                var a = fr(turnsOf(y - cy, x - cx) + 0.25f)
                if (arms > 1) a = fr(a * arms)
                if (a > f) 0 else mixRgb(c, gc, gl * 0.9f * kotlin.math.exp(-(f - a) * 10f))
            }
        },
        colors = listOf(col("color", "Glow", 0xFF39FF7A)), anchor = "Center",
    )
    fx(
        EffectType.EYE_BLINK, "Eye blink", K,
        "The view blinks like an eye: lids close from the top and bottom, then open again.",
        listOf(speed("Blinks / loop", 1, 6, 2), f("length", "Blink length", 0f, 1f, 0.4f), b("double", "Double blink", false), ch("way", "Lids close", 0, "From top and bottom", "From the sides")),
        draw { c, p ->
            val q = fr(n * t); val dur = 0.06f + p("length") * 0.2f
            var cl0 = if (q < dur) sin(PIF * q / dur) else 0f
            if (p("double") > 0.5f && q >= dur && q < 2f * dur) cl0 = sin(PIF * (q - dur) / dur)
            if (cl0 <= 0.001f) return@draw false
            // from the sides: the same lids with x and y swapped
            val sides = i("way") == 1
            val r = view().let { if (sides) RectF(it.top, it.left, it.bottom, it.right) else it }
            val hh = r.height(); val pad = r.width() * 0.1f
            c.save()
            if (sides) c.concat(Matrix().apply { setValues(floatArrayOf(0f, 1f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)) })
            val lc = col("color")
            fill(p, withA(lc, (90 * cl0).toInt())); c.drawRect(r, p)
            for (pass0 in 0..1) {
                val grow = if (pass0 == 0) hh * 0.03f else 0f
                fill(p, if (pass0 == 0) withA(lc, 120) else lc)
                val ye = r.top + hh * 0.5f * cl0 + grow; val cv = hh * 0.14f * (1f - cl0 * 0.6f)
                val topLid = Path().apply {
                    moveTo(r.left - pad, r.top - pad); lineTo(r.right + pad, r.top - pad); lineTo(r.right + pad, ye - cv)
                    quadTo(r.centerX(), ye + cv, r.left - pad, ye - cv); close()
                }
                c.drawPath(topLid, p)
                val yb = r.bottom - hh * 0.5f * cl0 - grow
                val botLid = Path().apply {
                    moveTo(r.left - pad, r.bottom + pad); lineTo(r.right + pad, r.bottom + pad); lineTo(r.right + pad, yb + cv)
                    quadTo(r.centerX(), yb - cv, r.left - pad, yb + cv); close()
                }
                c.drawPath(botLid, p)
            }
            c.restore(); true
        },
        colors = listOf(col("color", "Lids", 0xFF000000)), blend = ModBlend.OVER, clip = false,
    )
    fx(
        EffectType.SHREDDER, "Shredder", T,
        "Fed into a paper shredder: it slides down and comes out in strips, then comes back up whole.",
        reveal(n("strips", "Strips", 4, 40, 14, TrackHint.PLAIN), seed(),
            f("spread", "Strips fan out", 0f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("curl", "Strips curl", 0f, 5f, 1f, TrackHint.NOISE, "×%.2f"), f("cut", "Space between strips", 0f, 0.8f, 0.12f, TrackHint.WIDTH)),
        warp {
            val f = shown() ?: return@warp null
            val g = 1f - f; val hh = bounds.height(); val y0 = bounds.bottom
            val shift = g * hh * 1.15f; val sw = max(2f, bounds.width() / i("strips")); val ns = i("strips"); val fan = 0.3f * p("spread"); val curl = 0.15f * p("curl"); val keep = if (p("cut") == 0.12f) 0.88f else 1f - p("cut")
            WarpFn { x, y, o ->
                o[1] = y - shift
                if (y > y0) {
                    val below = y - y0; val si = floor((x - bounds.left) / sw).toInt()
                    var xs = x - (si + 0.5f - ns / 2f) * sw * fan * cl(below / (hh * 0.5f))
                    xs += sin(below / (sw * 2f) + si) * sw * curl * cl(below / hh)
                    o[0] = xs
                    if (fr((xs - bounds.left) / sw) > keep) o[2] = 0f else o[2] = 1f - cl(below / (hh * 0.45f))
                    o[3] = -0.12f
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.FLIP_TILES, "Flip tiles", T,
        "Appears on a grid of tiles that flip over one after another, then flip away again.",
        reveal(n("tiles", "Tiles across", 2, 16, 6, TrackHint.PLAIN), ch("order", "Order", 0, "Diagonal", "Random", "From the center", "Rows", "Columns"), seed()),
        warp {
            val f = shown() ?: return@warp null
            val nx = i("tiles"); val ts = max(2f, bounds.width() / nx); val ny = max(1, (bounds.height() / ts + 0.999f).toInt())
            val ord = i("order"); val maxd = sqrt((nx * nx + ny * ny).toFloat()) * 0.5f
            WarpFn { x, y, o ->
                val ti = floor((x - bounds.left) / ts).toInt(); val tj = floor((y - bounds.top) / ts).toInt()
                val dl = when (ord) {
                    0 -> (ti + tj) / max(1f, (nx + ny - 2).toFloat())
                    1 -> hash(ti, tj, 3)
                    2 -> cl(sqrt((ti + 0.5f - nx / 2f).let { it * it } + (tj + 0.5f - ny / 2f).let { it * it }) / maxd)
                    3 -> cl(tj / max(1f, ny - 1f))
                    else -> cl(ti / max(1f, nx - 1f))
                }
                val pr = cl((f - dl * 0.5f) / 0.5f)
                val cs = cos((1f - pr) * PIF)
                val tcx = bounds.left + (ti + 0.5f) * ts; val lx = x - tcx
                // a tile still showing its blank back (turned less than halfway) shows nothing
                if (cs < 0.02f || abs(lx) > ts * 0.5f * cs) { o[2] = 0f; return@WarpFn }
                o[0] = tcx + lx / cs
                o[3] = -(1f - cs) * 0.35f
            }
        },
        clip = false,
    )
    fx(
        EffectType.CRUMBLE_PILE, "Crumble", T,
        "Crumbles into grains that fall and pile up at the bottom, then jump back into place.",
        reveal(size("Grain size", 0.2f), seed(),
            f("scatter", "Scatter", 0f, 30f, 3f, TrackHint.WIDTH, "%.1f"), ch("order", "Crumbles", 0, "All over", "From the top", "From the bottom", "From the left")),
        pass {
            val f = shown() ?: return@pass null
            val g = 1f - f; val s = max(1, ((0.004f + p("size") * 0.03f) * u).toInt())
            val floorY = bounds.bottom.toInt(); val sca = p("scatter"); val ord = i("order")
            nativeIf(sca == 3f && ord == 0, NP_CRUMBLE_PILE, intArrayOf(s, floorY, seed), floatArrayOf(g)) { src, dst ->
                val gw = (w + s - 1) / s; val gh = (h + s - 1) / s
                val solid = BooleanArray(gw * gh) { k -> A(src[min(h - 1, (k / gw) * s + s / 2) * w + min(w - 1, (k % gw) * s + s / 2)]) > 128 }
                for (i in 0 until gw) {
                    var stack = 0
                    for (j in gh - 1 downTo 0) {
                        if (!solid[j * gw + i]) continue
                        val ty = floorY - (stack + 1) * s; stack++
                        val y0 = j * s
                        val st = if (ord == 0) hash(i, j, 1) * 0.4f + (1f - j.toFloat() / gh) * 0.1f
                        else hash(i, j, 1) * 0.12f + 0.33f * cl(when (ord) {
                            1 -> (y0 - bounds.top) / bounds.height(); 2 -> 1f - (y0 - bounds.top) / bounds.height(); else -> (i * s - bounds.left) / bounds.width()
                        })
                        val e = cl((g - st) / 0.55f).let { it * it }
                        val ny = lerp(y0.toFloat(), max(ty.toFloat(), y0.toFloat()), e).toInt()
                        val nx = i * s + ((hash(i, j, 2) - 0.5f) * s * sca * e).toInt()
                        for (yy in 0 until s) for (xx in 0 until s) {
                            val sx = i * s + xx; val sy = y0 + yy; val dx = nx + xx; val dy = ny + yy
                            if (sx >= w || sy >= h || dx !in 0 until w || dy !in 0 until h) continue
                            val v = src[sy * w + sx]; if (A(v) != 0) dst[dy * w + dx] = v
                        }
                    }
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.FLOCK_AWAY, "Flock away", T,
        "Breaks up into a flock of birds or butterflies that fly off, then come back and settle into the element.",
        reveal(n("count", "Birds", 5, 80, 30, TrackHint.PLAIN), ch("kind", "Becomes", 0, "Birds", "Butterflies", "Leaves"), seed()),
        draw { c, p ->
            val f = rev.first
            if (f >= 0.999f) { lay(c, p); return@draw true }
            val g = 1f - f
            val px = layerPixels()
            val sc = max(2f, u * 0.04f)
            for (y in 0 until h) for (x in 0 until w) {
                val i = y * w + x; val v = px[i]; if (A(v) == 0) continue
                val th = fbm(x / sc, y / sc) * 1.1f - 0.05f
                px[i] = fade(v, cl((th - g) * 8f + 1f))
            }
            val bmp = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
            c.drawBitmap(bmp, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
            val src = layerPixels()
            val kind = i("kind"); val bfly = kind == 1; val path = Path()
            for (k in 0 until i("count")) {
                var ox = cx; var oy = cy; var oc = 0
                for (tr in 0 until 10) {
                    val xx = bounds.left + bounds.width() * hash(k, tr, 1); val yy = bounds.top + bounds.height() * hash(k, tr, 2)
                    val v = sample(src, xx, yy); if (A(v) > 128) { ox = xx; oy = yy; oc = v; break }
                }
                if (oc == 0) continue
                val st = cl(fbm(ox / sc, oy / sc) * 1.1f - 0.05f)
                val e = cl((g - st + 0.05f) / (1.05f - st).coerceAtLeast(0.05f))
                if (e <= 0f) continue
                val dir = if (hash(k, 3) < 0.5f) -1f else 1f
                val bx = ox + dir * e * rad * 2.2f * (0.6f + 0.4f * hash(k, 4))
                val by = oy - e * rad * 1.8f + sin(e * TAU + hash(k, 5) * 6f) * rad * 0.15f
                val bs = u * 0.02f * (0.6f + 0.6f * hash(k, 6)) * (0.6f + 0.4f * e)
                val wing = sin(TAU * (6f * t + hash(k, 7)))
                val al = (1f - sm(0.8f, 1f, e)) * sm(0f, 0.08f, e)
                if (kind == 2) {
                    fill(p, fade(oc, al))
                    c.save(); c.rotate(360f * (hash(k, 8) + e * 2f) * dir, bx, by)
                    c.drawOval(bx - bs * 0.75f, by - bs * 0.3f * (0.4f + 0.6f * abs(wing)), bx + bs * 0.75f, by + bs * 0.3f * (0.4f + 0.6f * abs(wing)), p)
                    c.restore()
                } else if (!bfly) {
                    stroke(p, fade(oc, al), max(0.8f, bs * 0.22f))
                    path.reset(); path.moveTo(bx - bs, by - bs * 0.5f * wing)
                    path.quadTo(bx - bs * 0.45f, by - bs * 0.35f * wing - bs * 0.15f, bx, by)
                    path.quadTo(bx + bs * 0.45f, by - bs * 0.35f * wing - bs * 0.15f, bx + bs, by - bs * 0.5f * wing)
                    c.drawPath(path, p)
                } else {
                    fill(p, fade(oc, al)); val wx = bs * 0.6f * abs(wing).coerceAtLeast(0.15f)
                    c.drawOval(bx - wx, by - bs * 0.55f, bx, by + bs * 0.05f, p); c.drawOval(bx, by - bs * 0.55f, bx + wx, by + bs * 0.05f, p)
                    c.drawOval(bx - wx * 0.7f, by, bx, by + bs * 0.4f, p); c.drawOval(bx, by, bx + wx * 0.7f, by + bs * 0.4f, p)
                }
            }
            true
        },
        clip = false,
    )
    fx(
        EffectType.TORN_HALF, "Torn in half", T,
        "Ripped in two down a jagged tear; the halves fall apart, then come back together.",
        reveal(f("gap", "Gap", 0f, 1f, 0.5f, TrackHint.WIDTH), ang("angle", "Tear angle", 8f), seed(), f("jag", "Jaggedness", 0f, 3f, 1f), n("teeth", "Teeth", 4, 48, 16, TrackHint.PLAIN)),
        draw { c, p ->
            val f = rev.first
            if (f >= 0.999f) { lay(c, p); return@draw true }
            val s = 1f - f
            val a = Math.toRadians(p("angle").toDouble()).toFloat(); val ta = sin(a); val tc = cos(a)
            val top = bounds.top - rad * 0.2f; val bot = bounds.bottom + rad * 0.2f; val nj = i("teeth")
            val jx = FloatArray(nj + 1); val jy = FloatArray(nj + 1)
            for (k in 0..nj) {
                val yy = lerp(top, bot, k / nj.toFloat()); val jag = (hash(k, 1) - 0.5f) * rad * 0.12f * p("jag")
                jx[k] = cx + (yy - cy) * ta / tc.coerceAtLeast(0.2f) + jag; jy[k] = yy
            }
            val far = (w + h).toFloat()
            val left = Path(); left.moveTo(-far, top); for (k in 0..nj) left.lineTo(jx[k], jy[k]); left.lineTo(-far, bot); left.close()
            val right = Path(); right.moveTo(far, top); for (k in 0..nj) right.lineTo(jx[k], jy[k]); right.lineTo(far, bot); right.close()
            val edge = Path(); edge.moveTo(jx[0], jy[0]); for (k in 1..nj) edge.lineTo(jx[k], jy[k])
            val off = s * rad * (0.15f + p("gap") * 0.8f); val al = 1f - sm(0.75f, 1f, s)
            for (side in 0..1) {
                val sg = if (side == 0) -1f else 1f
                val mx = Matrix(); mx.setRotate(sg * 12f * s, cx, bounds.bottom); mx.postTranslate(sg * off, s * rad * 0.3f)
                val sl = c.saveLayer(null, null)
                c.concat(mx); c.clipPath(if (side == 0) left else right)
                lay(c, p, alpha = al)
                stroke(p, col("edge"), max(1f, u * 0.008f)); p.blendMode = BlendMode.SRC_ATOP; c.drawPath(edge, p)
                c.restoreToCount(sl)
            }
            true
        },
        colors = listOf(col("edge", "Torn edge", 0xFFFFFFFF)), anchor = "Center", clip = false,
    )

    // ---- lens ------------------------------------------------------------------------------------------
    fx(
        EffectType.LENS_DIRT, "Lens dirt", F,
        "Smudges and specks on the lens that light up near bright parts of the picture.",
        listOf(amount(def = 0.7f), size("Smudge size", 0.5f), f("threshold", "Only bright", 0f, 1f, 0.5f), seed(),
            f("specks", "Specks", 0f, 2f, 0.7f, TrackHint.OPACITY), f("scratch", "Fine scratches", 0f, 1f, 0f, TrackHint.OPACITY)),
        pass {
            if (amt <= 0f) return@pass null
            val sc = max(4f, (0.05f + p("size") * 0.25f) * u); val th = p("threshold"); val tc = col("color")
            val cs = max(4, w / 24); val spk = p("specks"); val scr = p("scratch")
            nativeIf(spk == 0.7f && scr == 0f, NP_LENS_DIRT, intArrayOf(cs, tc, seed), floatArrayOf(sc, th, amt)) { src, dst ->
                val g = cellGrid(src, cs)
                val gl = FloatArray(g.c.size) { k -> lum(g.c[k]) * A(g.c[k]) / 255f }
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    val fx0 = ((x + 0.5f) / cs - 0.5f).coerceIn(0f, g.cw - 1f); val fy0 = ((y + 0.5f) / cs - 0.5f).coerceIn(0f, g.ch - 1f)
                    val ix = fx0.toInt(); val iy = fy0.toInt(); val ax = fx0 - ix; val ay = fy0 - iy
                    val ix1 = min(g.cw - 1, ix + 1); val iy1 = min(g.ch - 1, iy + 1)
                    val bl = lerp(lerp(gl[iy * g.cw + ix], gl[iy * g.cw + ix1], ax), lerp(gl[iy1 * g.cw + ix], gl[iy1 * g.cw + ix1], ax), ay)
                    val sm0 = fbm(x / sc, y / sc).let { cl((it - 0.45f) * 2.2f) }.pow(2f)
                    val v = vor(x.toFloat(), y.toFloat(), sc * 0.15f, 3)
                    val speck = if (v[2] < 0.25f) cl(1f - v[0] * 6f) else 0f
                    val sct = if (scr > 0f) cl(1f - abs(fbm((x + y * 0.35f) / (sc * 0.25f), (y - x * 0.35f) / (sc * 3f), 21) - 0.5f) * 45f) * scr else 0f
                    val dirt = cl(sm0 * 0.8f + speck * spk + sct)
                    val k = dirt * sm(th * 0.8f, 1f, bl) * amt
                    if (k <= 0.002f) { dst[i] = s; continue }
                    val a = max(A(s), (k * 255f).toInt())
                    dst[i] = rgb(a, rf(s) * A(s) / a + rf(tc) * k, gf(s) * A(s) / a + gf(tc) * k, bf(s) * A(s) / a + bf(tc) * k)
                }
            }
        },
        colors = listOf(col("color", "Glow", 0xFFFFE7C2)), clip = false,
    )
    fx(
        EffectType.STEAMY_GLASS, "Steamy glass", F,
        "Seen through a fogged-up pane; a hand wipes a clear streak across it and it slowly fogs up again (Wipes: how often).",
        listOf(amount("Fog", 0.75f), f("blur", "Blur", 0f, 1f, 0.6f), f("drops", "Clear drops", 0f, 1f, 0.4f), speed("Wipes / loop", 0, 4, 1), seed(),
            ch("mark", "Wiped clear", 0, "A streak", "Heart", "Star", "Ring").copy(visible = { k -> k("speed") > 0f }), f("band", "Wiped size", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f").copy(visible = { k -> k("speed") > 0f }), f("wipeY", "Wiped at height", 0f, 1f, 0.5f, TrackHint.HEIGHT).copy(visible = { k -> k("speed") > 0f })),
        pass {
            if (amt <= 0f) return@pass null
            val cs = max(2, ((0.01f + p("blur") * 0.04f) * u).toInt()); val fc = col("color"); val dr = p("drops")
            val r = view(); val q = if (sp == 0) -1f else fr(n * t)
            val xw = r.left + sm(0f, 0.15f, q) * r.width() * 1.1f; val clearK = 1f - sm(0.3f, 0.95f, q)
            val bh = r.height() * 0.22f * p("band"); val mark = steamMark(); val wy = steamY(r); val wx = r.centerX(); val ms = bh * 2.6f; val drawn = sm(0f, 0.1f, q) * clearK
            nativeIf(mark == 0, NP_STEAMY_GLASS, intArrayOf(cs, fc, seed), floatArrayOf(amt, dr, q, xw, clearK, bh, r.left, r.width(), wy, u)) { src, dst ->
                val g = cellGrid(src, cs)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    val fx0 = ((x + 0.5f) / cs - 0.5f).coerceIn(0f, g.cw - 1f); val fy0 = ((y + 0.5f) / cs - 0.5f).coerceIn(0f, g.ch - 1f)
                    val ix = fx0.toInt(); val iy = fy0.toInt(); val ax = fx0 - ix; val ay = fy0 - iy
                    val ix1 = min(g.cw - 1, ix + 1); val iy1 = min(g.ch - 1, iy + 1)
                    val bl = mix(mix(g.c[iy * g.cw + ix], g.c[iy * g.cw + ix1], ax), mix(g.c[iy1 * g.cw + ix], g.c[iy1 * g.cw + ix1], ax), ay)
                    val fogA = max(A(bl).toFloat(), 255f * amt * 0.55f)
                    val fogged = withA(mix(withA(bl, 255), fc, 0.35f + 0.4f * amt * (1f - A(bl) / 255f)), fogA.toInt())
                    var clear = 0f
                    if (q >= 0f && mark != 0) clear = sm(0.015f, -0.015f, CellShapes.sd(mark, (x + 0.5f - wx) / ms, (y + 0.5f - wy) / ms, 0.32f)) * drawn
                    else if (q >= 0f && x < xw) {
                        val yc = wy + sin((x - r.left) / r.width() * TAU) * bh * 0.25f
                        clear = (1f - sm(bh * 0.4f, bh * 0.55f, abs(y - yc) + (noise(x / (u * 0.02f), y / (u * 0.02f)) - 0.5f) * bh * 0.2f)) * clearK
                    }
                    if (dr > 0f) {
                        val v = vor(x.toFloat(), y.toFloat(), u * 0.04f, 9)
                        if (v[2] < dr * 0.5f) clear = max(clear, cl((0.18f - v[0]) * 12f))
                    }
                    dst[i] = if (clear <= 0f) fogged else if (clear >= 1f) s else mix(fogged, s, clear)
                }
            }
        },
        colors = listOf(col("color", "Fog", 0xFFDDE6EC)), clip = false,
    )
}

/** Inflate: where its light comes from (times the slope of the alpha, both renderers). */
internal fun Gx.inflateLight(): FloatArray {
    val a = p("light")
    if (a == -135f) return floatArrayOf(1f, 1f)
    val r = a * PIF / 180f
    return floatArrayOf(-1.4142f * cos(r), -1.4142f * sin(r))
}

/** Gooey: the way blob [k] of [nb] buds off (radians, both renderers). */
internal fun Gx.gooWay(k: Int, nb: Int): Float {
    val aim = if (p("aim") == 90f) 0.5f * PIF else p("aim") * PIF / 180f; val spread = p("spread")
    val q = k + hash(k, 1) * 0.7f
    return if (spread >= 1f) TAU * q / nb + aim else TAU * ((q + 0.15f) / nb - 0.5f) * spread + aim
}

/** Steamy glass: the [CellShapes] shape wiped clear (0 = a streak), and at what height of the view [r]. */
internal fun Gx.steamMark(): Int = when (i("mark")) { 1 -> CellShapes.HEART; 2 -> CellShapes.STAR; 3 -> CellShapes.RING; else -> 0 }
internal fun Gx.steamY(r: RectF): Float = if (p("wipeY") == 0.5f) r.centerY() else r.top + r.height() * p("wipeY")

/** What the camera sees of the layer (lens and frame overlays are placed in it). */
private fun Gx.view(): RectF = ctx.view ?: frame
