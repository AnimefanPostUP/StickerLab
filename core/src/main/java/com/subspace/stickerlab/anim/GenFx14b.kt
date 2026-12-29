package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The fourteenth set, part b (25): natural materials, smears, mirror and repeat, blur. Helpers in
 * GenFx14a.kt.
 */

/** [src] blurred by radius [r] px (about Gaussian), premultiplied: alpha, red, green, blue as 0..1. */
fun Gx.blur14(src: IntArray, r: Int): Array<FloatArray> {
    val a = FloatArray(w * h); val cr = FloatArray(w * h); val cg = FloatArray(w * h); val cb = FloatArray(w * h)
    for (i in src.indices) {
        val s = src[i]; val al = (s ushr 24) / 255f
        if (al <= 0f) continue
        a[i] = al; cr[i] = rf(s) * al; cg[i] = gf(s) * al; cb[i] = bf(s) * al
    }
    val rr = max(1, r)
    return arrayOf(Px.blur(a, w, h, rr), Px.blur(cr, w, h, rr), Px.blur(cg, w, h, rr), Px.blur(cb, w, h, rr))
}

/** Pixel [i] of [src] moved toward the blurred [b] by [k] (premultiplied, so edges do not darken). */
fun Gx.towardBlur14(src: IntArray, b: Array<FloatArray>, i: Int, k: Float): Int {
    val s = src[i]; val sa = (s ushr 24) / 255f; val kk = cl(k)
    val a = lerp(sa, b[0][i], kk)
    if (a <= 0.002f) return 0
    val r = lerp(rf(s) * sa, b[1][i], kk) / a; val g = lerp(gf(s) * sa, b[2][i], kk) / a; val bl = lerp(bf(s) * sa, b[3][i], kk) / a
    return rgb((a * 255f + 0.5f).toInt(), r, g, bl)
}

/** The blur radius (px) for an "amount" of 0..1. */
private fun Gx.blurR14(k: Float) = max(1, (k * 0.035f * u + 0.5f).toInt())

/** Shaky blur: the way it goes on jump [st] (radians, both renderers). */
internal fun Gx.jitterWay(st: Int): Float {
    val a = p("angle") * PIF / 180f; val spread = p("spread")
    return if (spread >= 1f) a + TAU * hash(st, 1) else a + PIF * (hash(st, 1) - 0.5f) * spread
}

/** Roaming focus: where its spot is (both renderers). */
internal fun Gx.focusAt(): FloatArray {
    val a = TAU * n * t; val path = i("path")
    return floatArrayOf(
        cx + (if (path == 3) 0f else rad * 0.55f * sin(a)),
        cy + (when (path) { 0 -> rad * 0.4f * sin(TAU * 2f * n * t); 1 -> -rad * 0.55f * cos(a); 2 -> 0f; else -> rad * 0.55f * sin(a) }),
    )
}

fun GenReg.fourteenthFxB() {
    val M = EffectGroup.MATERIAL
    val D = EffectGroup.DISTORT

    // ---- natural & worn (continued) ------------------------------------------------------------------
    fx(
        EffectType.GRANITE, "Granite", M,
        "Polished speckled granite: black, white and pink grains over grey, keeping the picture's shading.",
        listOf(amount(def = 0.85f), size("Grain size", 0.3f), f("tint", "Keep color", 0f, 1f, 0.25f, TrackHint.OPACITY), seed(),
            f("flecks", "Flecks", 0f, 2.5f, 1f, TrackHint.NOISE, "×%.2f"), n("stretch", "Stretched grain", 1, 8, 1, TrackHint.WIDTH)),
        recolor {
            val s = max(1, ((0.003f + p("size") * 0.012f) * u + 0.5f).toInt()); val tint = p("tint"); val base = col("color"); val fk = p("flecks"); val f1 = 0.16f * fk; val f2 = 0.28f * fk; val f3 = 0.36f * fk
            val dc = col("dark"); val wc = col("light"); val tc = col("third"); val sx = s * i("stretch")
            PixFn { c, x, y ->
                val gx = x / sx; val gy = y / s
                val hv = hash(gx, gy, 3)
                val grain = when {
                    hv < f1 -> dc
                    hv < f2 -> wc
                    hv < f3 -> tc
                    else -> shade14(base, 0.85f + 0.3f * hash(gx, gy, 4))
                }
                val l = 0.55f + 0.6f * lum(c)
                val o = mixRgb(shade14(grain, l), c, tint)
                mixRgb(c, o, amt)
            }
        },
        colors = listOf(col("color", "Stone", 0xFF8E8E93), col("dark", "Dark flecks", 0xFF1A1A1C), col("light", "Light flecks", 0xFFF2EEE8), col("third", "Colored flecks", 0xFFC9928A)),
    )
    fx(
        EffectType.CONCRETE, "Concrete", M,
        "Rough grey concrete with stains, small air holes and the picture's shading.",
        listOf(amount(def = 0.85f), size("Pore size", 0.3f), f("stain", "Stains", 0f, 1f, 0.5f, TrackHint.OPACITY), seed(),
            f("holes", "Air holes", 0f, 0.7f, 0.1f, TrackHint.NOISE), ch("seams", "Seams", 0, "None", "Boards", "Slabs"), f("seamSize", "Seam spacing", 0.05f, 0.6f, 0.2f, TrackHint.WIDTH).copy(visible = { k -> k("seams") > 0f })),
        recolor {
            val ps = max(2f, (0.006f + p("size") * 0.02f) * u); val stain = p("stain"); val sc = max(4f, u * 0.15f); val base = col("color"); val ht = if (p("holes") == 0.1f) 0.9f else 1f - p("holes")
            val seams = i("seams"); val sg = max(4f, p("seamSize") * u); val sl = max(0.7f, u * 0.004f)
            PixFn { c, x, y ->
                val gi = floor(x / ps).toInt(); val gj = floor(y / ps).toInt()
                var hole = 0f
                if (hash(gi, gj, 5) > ht) {
                    val hx = (gi + 0.5f) * ps; val hy = (gj + 0.5f) * ps
                    hole = cl(1f - hypot(x - hx, y - hy) / (ps * 0.4f * (0.5f + hash(gi, gj, 6))))
                }
                val st = stain * (fbm(x / sc, y / sc, 7) - 0.5f) * 0.5f
                val l = (0.55f + 0.55f * lum(c)) * (0.92f + 0.12f * hash(x, y, 8) + st) * (1f - 0.5f * hole)
                val sm0 = if (seams == 0) 1f else {
                    val dy = min(fr(y / sg), 1f - fr(y / sg)) * sg; val dx = if (seams == 2) min(fr(x / sg), 1f - fr(x / sg)) * sg else 1e6f
                    1f - 0.55f * cl(sl + 0.5f - min(dx, dy))
                }
                mixRgb(c, shade14(base, if (seams == 0) l else l * sm0), amt)
            }
        },
        colors = listOf(col("color", "Concrete", 0xFFA3A19C)),
    )
    fx(
        EffectType.TREE_BARK, "Tree bark", M,
        "Rough tree bark with deep vertical cracks between ridges, keeping the picture's shading.",
        listOf(amount(def = 0.85f), size("Ridge size", 0.35f), f("deep", "Crack depth", 0f, 1f, 0.6f, TrackHint.CONTRAST), seed(),
            ang(label = "Grain turned", def = 0f), f("long", "Ridge length", 0.2f, 4f, 1f, TrackHint.HEIGHT, "×%.2f"), b("own", "Own crack color", false)),
        recolor {
            val sx = max(2f, (0.01f + p("size") * 0.05f) * u); val deep = p("deep"); val bark = col("color"); val lk = p("long"); val own = i("own") == 1; val cc = col("crack")
            val turned = p("angle") != 0f; val ta = p("angle") * PIF / 180f; val ca = cos(ta); val sa = sin(ta)
            PixFn { c, x0, y0 ->
                val x = if (turned) x0 * ca + y0 * sa else x0.toFloat(); val y = if (turned) y0 * ca - x0 * sa else y0.toFloat()
                val v = noise(x / sx, y / (sx * 7f * lk), 3) * 0.75f + noise(x / (sx * 0.4f), y / (sx * 3f * lk), 4) * 0.25f
                val groove = 1f - cl(abs(v - 0.5f) * 7f)
                val l = (0.5f + 0.65f * lum(c)) * (0.95f + 0.2f * (v - 0.5f)) * (1f - deep * 0.75f * groove)
                mixRgb(c, if (own) mix(shade14(bark, (0.5f + 0.65f * lum(c)) * (0.95f + 0.2f * (v - 0.5f))), shade14(cc, 0.5f + 0.65f * lum(c)), deep * groove) else shade14(bark, l), amt)
            }
        },
        colors = listOf(col("color", "Bark", 0xFF7A5536), col("crack", "Cracks", 0xFF3F5E2A)),
    )
    fx(
        EffectType.SCALES, "Scales", M,
        "Covered in overlapping round scales like a fish or a dragon, a shimmer rolling across them.",
        listOf(amount(def = 0.75f), size("Scale size", 0.35f), f("irid", "Shimmer", 0f, 1f, 0.5f, TrackHint.OPACITY), speed("Shimmers / loop", 0, 6, 1),
            ch("lay", "Scales lie", 0, "Down", "Up"), f("depth", "Depth", 0f, 2f, 1f, TrackHint.CONTRAST, "×%.2f"), b("own", "Own scale color", false)),
        recolor {
            val s = max(3f, (0.012f + p("size") * 0.05f) * u); val irid = p("irid"); val rr = s * 0.78f; val up = i("lay") == 1; val dp = p("depth"); val own = i("own") == 1; val oc = col("color")
            PixFn { c, x, y ->
                val px = x + 0.5f; val py = if (up) -(y + 0.5f) else y + 0.5f
                val j0 = floor(py / s).toInt()
                var best = -1f
                for (j in j0 + 1 downTo j0 - 1) {
                    val off = (j and 1) * 0.5f
                    val i0 = floor(px / s - off).toInt()
                    for (ii in i0..i0 + 1) {
                        val d = hypot(px - (ii + 0.5f + off) * s, py - j * s) / rr
                        if (d < 1f) { best = d; break }
                    }
                    if (best >= 0f) break
                }
                if (best < 0f) return@PixFn c
                val edge = sm(0.7f, 1f, best)
                val sh = (1.15f - 0.45f * best - 0.35f * edge).let { if (dp == 1f) it else max(0f, 1f + (it - 1f) * dp) }
                var o = if (own) shade14(oc, sh * (0.4f + 0.8f * lum(c))) else shade14(c, sh)
                if (irid > 0f) {
                    val ph = if (sp == 0) 0f else n * t
                    o = mixRgb(o, hueRot(o, 360f * fr((px + py) / (s * 12f) - ph)), irid * 0.5f * (1f - best))
                }
                mixRgb(c, o, amt)
            }
        },
        colors = listOf(col("color", "Scales", 0xFF2FA98C)),
    )
    fx(
        EffectType.FUR, "Fur", M,
        "Soft fur grows out all around the edge and over the element, swaying gently.",
        listOf(size("Fur length", 0.4f), f("dense", "Density", 0f, 1f, 0.6f), speed("Sways / loop", 0, 6, 1), seed(),
            f("thick", "Hair width", 0.5f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), f("sway", "Sway", 0f, 5f, 1f, TrackHint.NOISE, "×%.2f").copy(visible = { k -> k("speed") > 0f }), b("two", "Own tip color", false)),
        pass {
            val len = max(2f, (0.01f + p("size") * 0.06f) * u); val dense = 0.3f + 0.6f * p("dense")
            val hw = max(1f, u * 0.004f * p("thick")); val swk = 0.25f * p("sway"); val two = i("two") == 1; val tip = col("tip"); val per = max(8f, floor(TAU * rad / (hw * 2.5f)))
            PassFn { src, dst ->
                val d = outDist14(src, len + 2f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    if ((s ushr 24) > 0) {
                        val a = turn14(x + 0.5f, y + 0.5f)
                        val r = hypot(x - cx, y - cy)
                        val str = noise(a * per * 0.5f, r / (len * 1.5f), 3)
                        dst[i] = withA(shade14(s, 0.85f + 0.3f * str), s ushr 24)
                        continue
                    }
                    val dd = d[i]
                    if (dd <= 0f || dd > len) continue
                    val sway = if (sp == 0) 0f else swk * sin(TAU * n * t + y / (len * 3f)) * (dd / len)
                    val a = turn14(x + 0.5f, y + 0.5f) * per + sway
                    val id = floor(a).toInt(); val fa = a - id
                    if (hash(id, 1) > dense) continue
                    val hl = len * (0.45f + 0.55f * hash(id, 2))
                    if (dd > hl || fa > 0.55f) continue
                    val dx = cx - x; val dy = cy - y; val dl = max(1f, hypot(dx, dy))
                    var col0 = 0
                    var k = 1f
                    while (k <= dd + 2f) {
                        val sx = (x + dx / dl * k).toInt(); val sy = (y + dy / dl * k).toInt()
                        if (solid14(src, sx, sy)) { col0 = src[sy * w + sx]; break }
                        k += 1f
                    }
                    if (col0 == 0) continue
                    val q = dd / hl; if (two) col0 = mix(col0, tip, q)
                    dst[i] = withA(shade14(col0, 1f - 0.35f * q), ink((1f - q * q) * cl(min(fa, 0.55f - fa) * 10f)))
                }
            }
        },
        clip = false,
        colors = listOf(col("tip", "Tips", 0xFFFFFFFF)),
    )

    // ---- smear & fade --------------------------------------------------------------------------------
    fx(
        EffectType.SMUDGE, "Finger smudge", D,
        "A finger swipes across the element and smudges the paint along its path, then it settles back.",
        listOf(ang(def = 0f), size("Finger width", 0.4f), f("length", "Smear length", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Swipes / loop", 1, 4, 1),
            n("fingers", "Fingers", 1, 4, 1, TrackHint.PLAIN), f("wavy", "Wavy path", 0f, 1f, 0f, TrackHint.NOISE)),
        warp {
            val a = Math.toRadians(p("angle").toDouble()); val ux = cos(a).toFloat(); val uy = sin(a).toFloat()
            val half = max(bounds.width(), bounds.height()) * 0.6f + 1f
            val wd = max(2f, (0.04f + p("size") * 0.2f) * u); val ln = max(2f, (0.03f + p("length") * 0.3f) * u)
            val q = fr(n * t); val env = sm(0f, 0.08f, q) * (1f - sm(0.82f, 1f, q)); val pos = lerp(-half, half, sm(0f, 0.75f, q))
            if (env <= 0f) return@warp null
            val nf = i("fingers"); val mid = (nf - 1) / 2f; val gap = wd * 2.2f; val wave = p("wavy") * 0.12f * u; val wl = TAU / (half * 0.9f)
            val bx = bounds.centerX(); val by = bounds.centerY()
            WarpFn { x, y, o ->
                val dx = x - bx; val dy = y - by
                val s = dx * ux + dy * uy; var pp = -dx * uy + dy * ux
                if (wave > 0f) pp -= wave * sin(s * wl)
                if (nf > 1) pp -= (floor(pp / gap + mid + 0.5f).coerceIn(0f, nf - 1f) - mid) * gap
                if (abs(pp) >= wd || s > pos || s < -half) return@WarpFn
                val across = 1f - (pp / wd) * (pp / wd)
                val k = env * across * ln * sm(0f, wd * 0.5f, pos - s) * sm(-half, -half + wd, s)
                o[0] = x - ux * k; o[1] = y - uy * k; o[3] = 0.05f * across * env
            }
        },
        clip = false,
    )
    fx(
        EffectType.BURST_SMEAR, "Burst smear", D,
        "The edges smear outward in streaks from the center, as if the element blasts toward you.",
        listOf(f("length", "Smear length", 0f, 1f, 0.5f, TrackHint.WIDTH), f("spiky", "Spikiness", 0f, 1f, 0.6f, TrackHint.NOISE), speed("Pulses / loop", 0, 8, 1), seed(),
            n("rays", "Streaks", 8, 360, 90, TrackHint.PLAIN), b("own", "Own smear color", false)),
        pass {
            val len = max(2f, (0.03f + p("length") * 0.35f) * u) * (if (sp == 0) 1f else 0.4f + 0.6f * pulse())
            val spiky = p("spiky"); val rays = i("rays").toFloat(); val own = i("own") == 1; val oc = col("color"); val steps = 24; val stp = len / steps
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    if ((src[i] ushr 24) > 200) { dst[i] = src[i]; continue }
                    val dx = x + 0.5f - cx; val dy = y + 0.5f - cy; val dl = hypot(dx, dy)
                    if (dl < 1f) { dst[i] = src[i]; continue }
                    val a = turn14(x + 0.5f, y + 0.5f)
                    val lj = len * (1f - spiky + spiky * hash(floor(a * rays).toInt(), 2))
                    val ux = dx / dl; val uy = dy / dl
                    var o = 0
                    var k = 1
                    while (k <= steps) {
                        val back = k * stp
                        if (back > lj || back > dl) break
                        val sx = (x - ux * back).toInt(); val sy = (y - uy * back).toInt()
                        if (solid14(src, sx, sy)) { o = withA(if (own) oc else src[sy * w + sx], ink(0.85f * (1f - back / lj))); break }
                        k++
                    }
                    dst[i] = if (o == 0) src[i] else overPx(src[i], o)
                }
            }
        },
        clip = false,
        colors = listOf(col("color", "Smear", 0xFFFFC02E)),
    )
    fx(
        EffectType.SWIRL_SMEAR, "Swirl smear", D,
        "The edges smear around in circles behind the element, like it spins fast.",
        listOf(f("length", "Smear angle", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Spin", -6, 6, 1), seed(),
            f("ring", "Streak width", 0.3f, 8f, 1f, TrackHint.WIDTH, "×%.2f"), f("uneven", "Uneven streaks", 0f, 1f, 0.55f, TrackHint.NOISE), b("own", "Own smear color", false)),
        pass {
            val maxA = (0.1f + p("length") * 1.4f) * (if (sp < 0) -1f else 1f) * (0.75f + 0.25f * cos(TAU * n * t))
            val rw = max(2f, u * 0.015f * p("ring")); val un = p("uneven"); val own = i("own") == 1; val oc = col("color"); val steps = 24
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    if ((src[i] ushr 24) > 200) { dst[i] = src[i]; continue }
                    val dx = x + 0.5f - cx; val dy = y + 0.5f - cy; val r = hypot(dx, dy)
                    if (r < 1f) { dst[i] = src[i]; continue }
                    val ring = floor(r / rw).toInt()
                    val aj = maxA * (1f - un + un * hash(ring, 3))
                    var o = 0
                    for (k in 1..steps) {
                        val da = aj * k / steps
                        val ca = cos(-da); val sa = sin(-da)
                        val sx = (cx + dx * ca - dy * sa).toInt(); val sy = (cy + dx * sa + dy * ca).toInt()
                        if (solid14(src, sx, sy)) { o = withA(if (own) oc else src[sy * w + sx], ink(0.8f * (1f - k.toFloat() / steps))); break }
                    }
                    dst[i] = if (o == 0) src[i] else overPx(src[i], o)
                }
            }
        },
        clip = false,
        colors = listOf(col("color", "Smear", 0xFFFFC02E)),
    )
    fx(
        EffectType.FRAYED_EDGES, "Frayed edges", D,
        "Loose threads hang out of the edges sideways and up and down, like frayed fabric, waving a little.",
        listOf(f("length", "Thread length", 0f, 1f, 0.45f, TrackHint.WIDTH), f("dense", "Threads", 0f, 1f, 0.5f), speed("Waves / loop", 0, 6, 1), seed(),
            ch("sides", "Frayed", 0, "All around", "Left and right", "Top and bottom", "Only below"), f("wave", "Waving", 0f, 4f, 1f, TrackHint.NOISE, "×%.2f").copy(visible = { k -> k("speed") > 0f }), b("own", "Own thread color", false)),
        pass {
            val len = max(2f, (0.01f + p("length") * 0.08f) * u); val dense = 0.15f + 0.6f * p("dense"); val amp = max(1f, u * 0.006f) * p("wave"); val sides = i("sides"); val own = i("own") == 1; val oc = col("color")
            PassFn { src, dst ->
                System.arraycopy(src, 0, dst, 0, src.size)
                fun thread(x0: Int, y0: Int, dx: Int, dy: Int, col0: Int, key: Int) {
                    val ln = (len * (0.3f + 0.7f * hash(key, 4))).toInt()
                    val ph = hash(key, 5)
                    for (k in 1..ln) {
                        val q = k.toFloat() / ln
                        val wv = if (sp == 0) 0f else amp * q * q * sin(TAU * (n * t + ph))
                        val x = x0 + dx * k + (if (dx == 0) (wv + 0.5f).toInt() else 0)
                        val y = y0 + dy * k + (if (dy == 0) (wv + 0.5f).toInt() else 0)
                        if (x !in 0 until w || y !in 0 until h) return
                        val i = y * w + x
                        if ((src[i] ushr 24) > 128) return
                        over14(dst, i, withA(shade14(if (own) oc else col0, 0.9f - 0.2f * q), ink(1f - q * 0.6f)))
                    }
                }
                if (sides < 2) for (y in 0 until h) {
                    if (hash(y, 1) > dense) continue
                    for (x in 1 until w - 1) {
                        val s = src[y * w + x]
                        if ((s ushr 24) <= 128) continue
                        if ((src[y * w + x - 1] ushr 24) <= 128) thread(x, y, -1, 0, s, y * 2)
                        if ((src[y * w + x + 1] ushr 24) <= 128) thread(x, y, 1, 0, s, y * 2 + 1)
                    }
                }
                if (sides != 1) for (x in 0 until w) {
                    if (hash(x, 2) > dense) continue
                    for (y in 1 until h - 1) {
                        val s = src[y * w + x]
                        if ((s ushr 24) <= 128) continue
                        if (sides != 3 && (src[(y - 1) * w + x] ushr 24) <= 128) thread(x, y, 0, -1, s, 100003 + x * 2)
                        if ((src[(y + 1) * w + x] ushr 24) <= 128) thread(x, y, 0, 1, s, 100003 + x * 2 + 1)
                    }
                }
            }
        },
        clip = false,
        colors = listOf(col("color", "Threads", 0xFFF4F0E6)),
    )
    fx(
        EffectType.SQUEEGEE, "Squeegee pull", D,
        "A squeegee blade sweeps across and drags the paint along behind it in streaks, again and again.",
        listOf(ang(def = 0f), f("length", "Drag", 0f, 1f, 0.5f, TrackHint.WIDTH), f("streaks", "Streaks", 0f, 1f, 0.5f, TrackHint.NOISE), speed("Pulls / loop", 1, 4, 1), seed(),
            f("grain", "Streak width", 0.4f, 10f, 1f, TrackHint.WIDTH, "×%.2f"), f("bend", "Blade bend", -1f, 1f, 0f, TrackHint.WIDTH)),
        warp {
            val a = Math.toRadians(p("angle").toDouble()); val ux = cos(a).toFloat(); val uy = sin(a).toFloat()
            val half = max(bounds.width(), bounds.height()) * 0.6f + 1f
            val dd = max(2f, (0.03f + p("length") * 0.25f) * u); val stk = p("streaks"); val bx = bounds.centerX(); val by = bounds.centerY()
            val bend = p("bend") / half; val blade = lerp(-half - dd * 0.2f - abs(bend) * half * half, half + dd * 5f + abs(bend) * half * half, fr(n * t)); val sc = max(2f, u * 0.01f * p("grain"))
            WarpFn { x, y, o ->
                val dx = x - bx; val dy = y - by
                val pp = -dx * uy + dy * ux
                val s = dx * ux + dy * uy - bend * pp * pp
                if (s > blade) return@WarpFn
                val row = 1f - stk + stk * noise(0.5f, pp / sc, 3)
                val k = kotlin.math.exp((s - blade) / dd) * row
                val src = lerp(s, blade, k * 0.85f)
                o[0] = x + ux * (src - s); o[1] = y + uy * (src - s); o[3] = 0.06f * k
            }
        },
        clip = false,
    )
    fx(
        EffectType.FEATHER_EDGES, "Feathered edges", D,
        "The edges fade out softly into wisps that drift and breathe.",
        listOf(size("Feather", 0.4f), f("wisps", "Wisps", 0f, 1f, 0.5f, TrackHint.NOISE), speed("Breaths / loop", 0, 6, 1),
            ch("side", "Fades", 0, "All around", "Top", "Bottom", "Left", "Right"), f("grain", "Wisp size", 0.3f, 6f, 1f, TrackHint.WIDTH, "×%.2f").copy(visible = { k -> k("wisps") > 0f })),
        pass {
            val fe = max(2f, (0.01f + p("size") * 0.12f) * u); val wisp = p("wisps"); val sc = max(3f, u * 0.04f * p("grain")); val side = i("side"); val bb = bounds
            PassFn { src, dst ->
                val d = inDist14(src, fe * 1.6f + 2f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    if ((s ushr 24) == 0) continue
                    val nz = if (sp == 0) noise(x / sc, y / sc, 4) else loopNoise(x / sc, y / sc, n, 1.2f, 4)
                    val f = fe * (1f - wisp * 0.6f + wisp * 1.2f * nz)
                    val k = sm(0f, max(1f, f), d[i])
                    dst[i] = fade(s, if (side == 0) k else {
                        val at = when (side) { 1 -> 1f - (y - bb.top) / bb.height(); 2 -> (y - bb.top) / bb.height(); 3 -> 1f - (x - bb.left) / bb.width(); else -> (x - bb.left) / bb.width() }
                        lerp(1f, k, sm(0.35f, 0.75f, at))
                    })
                }
            }
        },
    )
    fx(
        EffectType.RAIN_WASH, "Rain wash", D,
        "Wet colors run down in thin streaks, sliding down and back like rain washing over paint.",
        listOf(f("length", "Run length", 0f, 1f, 0.5f, TrackHint.HEIGHT), f("dense", "Streaks", 0f, 1f, 0.45f), size("Streak width", 0.2f), speed("Runs / loop", 1, 6, 1), seed(),
            ch("dir", "Runs", 0, "Down", "Up", "Right", "Left"), f("wavy", "Wavy streaks", 0f, 1f, 0f, TrackHint.NOISE)),
        warp {
            val len = max(2f, (0.02f + p("length") * 0.2f) * u); val dense = p("dense"); val sw = max(1f, (0.002f + p("size") * 0.02f) * u)
            val dir = i("dir"); val sg = if (dir == 1 || dir == 3) -1f else 1f; val wv = p("wavy") * u * 0.03f; val wl = TAU / (u * 0.25f)
            WarpFn { x, y, o ->
                val col = floor(((if (dir < 2) x else y) + (if (wv > 0f) wv * sin((if (dir < 2) y else x) * wl) else 0f)) / sw).toInt()
                if (hash(col, 1) > dense) return@WarpFn
                val k = hash(col, 2)
                val off = len * k * k * (0.55f + 0.45f * cos(TAU * (n * t + hash(col, 3))))
                if (dir < 2) o[1] -= off * sg else o[0] -= off * sg; o[3] = 0.07f * k
            }
        },
        clip = false,
    )

    // ---- mirror & repeat -----------------------------------------------------------------------------
    fx(
        EffectType.CARD_FAN, "Card fan", D,
        "Copies fan out behind the element like a hand of cards, opening and closing.",
        listOf(n("count", "Copies", 1, 6, 3, TrackHint.PLAIN), f("spread", "Spread", 0f, 1f, 0.5f, TrackHint.ANGLE), speed("Fans / loop", 0, 6, 1), ch("pivot", "Held at", 0, "Bottom", "Top"), f("shade", "Darkening", 0f, 0.16f, 0.12f)),
        draw { c, p ->
            val nk = i("count"); val spread = p("spread") * 50f * (if (sp == 0) 1f else 0.55f + 0.45f * osc(n))
            val px = bounds.centerX(); val py = if (i("pivot") == 1) bounds.top - rad * 0.5f else bounds.bottom + rad * 0.5f
            for (k in nk downTo 1) for (side in intArrayOf(-1, 1)) {
                if (!own(k)) continue
                val dk = 1f - p("shade") * k
                lay(c, p, Matrix().apply { setRotate(side * spread * k / nk, px, py) }, cm = scaleCm(dk, dk, dk))
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.SPIRAL_CLONES, "Spiral copies", D,
        "Smaller and smaller copies curl inward along a spiral that slowly turns.",
        listOf(n("count", "Copies", 2, 12, 6, TrackHint.PLAIN), f("twist", "Twist", 0f, 1f, 0.5f, TrackHint.ANGLE), speed("Turns / loop", -4, 4, 1), f("radius", "Spiral size", 0.5f, 3f, 1.5f, TrackHint.WIDTH), f("shrink", "Shrinking", 0f, 0.9f, 0.65f)),
        draw { c, p ->
            val nk = i("count"); val rot = 360f * sp * t; val tw = 30f + p("twist") * 90f
            for (k in nk downTo 1) {
                val f = k.toFloat() / nk
                if (!own(k)) continue
                val th = Math.toRadians((rot + k * tw).toDouble())
                val dist = rad * p("radius") * f; val s = 1f - p("shrink") * f
                val mx = Matrix(); mx.postScale(s, s, cx, cy); mx.postRotate(rot + k * tw, cx, cy)
                mx.postTranslate(cos(th).toFloat() * dist, sin(th).toFloat() * dist)
                lay(c, p, mx, 1f - 0.55f * f)
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.PARADE, "Parade", D,
        "A line of small copies hops along behind the element, marching across the frame.",
        listOf(size("Copy size", 0.45f), f("gap", "Spacing", 0f, 1f, 0.4f, TrackHint.WIDTH), ch("dir", "Marching", 0, "Right", "Left"), speed("Steps / loop", 1, 6, 1), f("hop", "Hop height", 0f, 4f, 1f, TrackHint.HEIGHT)),
        draw { c, p ->
            val s = 0.3f + p("size") * 0.5f; val sx = bounds.width() * s * (1.05f + p("gap") * 1.2f)
            if (sx < 1f) return@draw false
            val sg = if (i("dir") == 0) 1f else -1f
            val off = fr(n * t) * sx * sg
            val fl = frame
            val k0 = floor((fl.left - cx) / sx).toInt() - 2; val k1 = floor((fl.right - cx) / sx).toInt() + 2
            if (own(1)) for (k in k0..k1) {
                val x = k * sx + off
                val hop = abs(sin(PIF * 2f * (x / sx))) * rad * 0.15f * p("hop")
                val mx = Matrix(); mx.postScale(s, s, cx, bounds.bottom); mx.postTranslate(x, -hop)
                lay(c, p, mx, 0.9f, scaleCm(0.85f, 0.85f, 0.85f))
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.MIRROR_GRID, "Mirror room", D,
        "The element repeated in every direction, each neighbor mirrored, fading into the distance.",
        listOf(f("gap", "Gap", 0f, 1f, 0.1f, TrackHint.WIDTH), f("fade", "Fade", 0f, 1f, 0.4f, TrackHint.OPACITY), speed("Scrolls / loop", -3, 3, 0), b("mirror", "Mirror neighbors", true)),
        draw { c, p ->
            val bw = bounds.width() * (1f + p("gap")); val bh = bounds.height() * (1f + p("gap"))
            if (bw < 2f || bh < 2f) return@draw false
            val ox = fr(sp * t) * 2f * bw; val oy = fr(sp * t) * 2f * bh
            val fl = frame
            val nx = min(6, (fl.width() / bw).toInt() / 2 + 2); val ny = min(6, (fl.height() / bh).toInt() / 2 + 2)
            for (j in -ny - 2..ny) for (ii in -nx - 2..nx) {
                val tx = ii * bw + ox; val ty = j * bh + oy
                val mx = Matrix(); val mirror = p("mirror") > 0.5f
                mx.postScale(if (mirror && ii and 1 == 1) -1f else 1f, if (mirror && j and 1 == 1) -1f else 1f, bounds.centerX(), bounds.centerY())
                mx.postTranslate(tx, ty)
                val dist = abs(tx) / bw + abs(ty) / bh
                lay(c, p, mx, max(0.2f, 1f - p("fade") * 0.25f * dist))
            }
            true
        },
        clip = false,
    )
    fx(
        EffectType.NESTED_COPIES, "Nesting dolls", D,
        "Bigger flat-colored copies nest behind the element in layers, each breathing in turn.",
        listOf(n("count", "Layers", 1, 6, 3, TrackHint.PLAIN), f("gap", "Layer size", 0f, 1f, 0.35f, TrackHint.WIDTH), speed("Breaths / loop", 0, 6, 1), f("detail", "Art showing through", 0f, 1f, 0.15f)),
        draw { c, p ->
            val nk = i("count"); val gp = 0.06f + p("gap") * 0.2f; val c1 = col("a"); val c2 = col("b")
            for (k in nk downTo 1) {
                if (!own(k)) continue
                val br = if (sp == 0) 0f else 0.25f * gp * osc(n, k * 0.15f)
                val s = 1f + k * gp + br
                lay(c, p, Matrix().apply { setScale(s, s, cx, cy) }, cm = solidCm(if (k % 2 == 1) c1 else c2, p("detail")))
            }
            lay(c, p); true
        },
        colors = listOf(col("a", "First", 0xFFFF6FA8), col("b", "Second", 0xFFFFD84A)), clip = false,
    )
    fx(
        EffectType.MANDALA_COPIES, "Mandala", D,
        "Small copies set in a ring around the element, each turned outward like petals, the ring slowly turning.",
        listOf(n("count", "Petals", 3, 16, 8, TrackHint.PLAIN), size("Petal size", 0.45f), f("dist", "Distance", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Turns / loop", -4, 4, 1), ch("facing", "Petals face", 0, "Outward", "Upright", "Inward")),
        draw { c, p ->
            val nk = i("count"); val s = 0.25f + p("size") * 0.5f; val dist = rad * (0.6f + p("dist") * 1.2f)
            val rot = 360f * sp * t / nk
            if (own(1)) for (k in 0 until nk) {
                val mx = Matrix(); mx.postScale(s, s, cx, cy)
                val turn = rot + 360f * k / nk
                when (i("facing")) { 1 -> mx.postRotate(-turn, cx, cy); 2 -> mx.postRotate(180f, cx, cy) }
                mx.postTranslate(0f, -dist); mx.postRotate(turn, cx, cy)
                lay(c, p, mx, 0.9f)
            }
            lay(c, p); true
        },
        clip = false,
    )
    fx(
        EffectType.STICKER_BOMB, "Sticker bomb", D,
        "Copies of the element, each with a white sticker edge, pop up scattered all over the frame behind it.",
        listOf(n("count", "Stickers", 3, 40, 14, TrackHint.PLAIN), size("Sticker size", 0.4f), speed("Pops / loop", 0, 4, 1), seed(), f("edge", "Edge width", 0f, 0.3f, 0.08f, TrackHint.WIDTH), f("tilt", "Tilt", 0f, 360f, 80f, TrackHint.ANGLE)),
        draw { c, p ->
            val fl = frame; val bc = bounds.centerX(); val bcy = bounds.centerY()
            for (k in 0 until i("count")) {
                if (!own(1 + k % CopyDepth.BINS)) continue
                val e = if (sp == 0) 1f else { val q = fr(sp * t + hash(k, 1)); easeOutBack(sm(0f, 0.12f, q)) * (1f - sm(0.88f, 1f, q)) }
                if (e <= 0.01f) continue
                val s = (0.2f + p("size") * 0.4f) * (0.7f + 0.6f * hash(k, 2)) * e
                val x = fl.left + hash(k, 3) * fl.width(); val y = fl.top + hash(k, 4) * fl.height()
                val mx = Matrix(); mx.postScale(s, s, bc, bcy); mx.postRotate((hash(k, 5) - 0.5f) * p("tilt"), bc, bcy); mx.postTranslate(x - bc, y - bcy)
                val edge = Matrix(mx); edge.preScale(1f + p("edge"), 1f + p("edge"), bc, bcy)
                if (p("edge") > 0f) lay(c, p, edge, cm = solidCm(col("edge")))
                lay(c, p, mx)
            }
            lay(c, p); true
        },
        colors = listOf(col("edge", "Sticker edge", 0xFFFFFFFF)), clip = false,
    )

    // ---- blur & echoes -------------------------------------------------------------------------------
    fx(
        EffectType.JITTER_BLUR, "Shaky blur", D,
        "A streaky motion blur whose direction and length jump on every beat, like a long exposure with shaky hands.",
        listOf(amount("Blur", 0.5f), speed("Jumps / loop", 1, 24, 6), seed(),
            ang(label = "Direction", def = 0f), f("spread", "Direction jumps", 0f, 1f, 1f, TrackHint.NOISE), f("vary", "Length jumps", 0f, 1f, 0.7f, TrackHint.NOISE)),
        pass {
            val st = step(n); val a = jitterWay(st); val vr = p("vary"); val len = max(1f, amt * 0.06f * u * (1f - vr + vr * hash(st, 2)))
            val ux = cos(a) * len; val uy = sin(a) * len; val kk = 10
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    var sa = 0f; var sr = 0f; var sg = 0f; var sb = 0f
                    for (k in 0..kk) {
                        val f = k.toFloat() / kk - 0.5f
                        val sx = (x + ux * f).toInt(); val sy = (y + uy * f).toInt()
                        if (sx !in 0 until w || sy !in 0 until h) continue
                        val s = src[sy * w + sx]; val al = (s ushr 24) / 255f
                        sa += al; sr += rf(s) * al; sg += gf(s) * al; sb += bf(s) * al
                    }
                    if (sa <= 0.002f) continue
                    dst[y * w + x] = rgb((sa / (kk + 1) * 255f + 0.5f).toInt(), sr / sa, sg / sa, sb / sa)
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.BOKEH_BLUR, "Bokeh blur", D,
        "Thrown out of focus: the picture softens and its bright spots bloom into glowing round discs.",
        listOf(amount("Blur", 0.55f), size("Disc size", 0.4f), f("thresh", "Bright spots", 0f, 1f, 0.5f), speed("Shimmers / loop", 0, 6, 1),
            ch("shape", "Discs", 0, "Round", "Square", "Diamond", "Hexagon"), f("bright", "Brightness", 0f, 1.5f, 0.35f, TrackHint.EXPOSURE), b("own", "Own disc color", false)),
        pass {
            val r = blurR14(amt); val dr = max(2f, (0.01f + p("size") * 0.05f) * u); val th = 0.85f - p("thresh") * 0.45f
            val shape = i("shape"); val br = p("bright"); val own = i("own") == 1; val oc = col("color")
            val gs = max(2, (dr * 0.9f).toInt())
            PassFn { src, dst ->
                val b = blur14(src, r)
                for (i in src.indices) dst[i] = towardBlur14(src, b, i, 1f)
                for (gy in 0 until h step gs) for (gx in 0 until w step gs) {
                    val sx = min(w - 1, gx + (hash(gx, gy, 1) * gs).toInt()); val sy = min(h - 1, gy + (hash(gx, gy, 2) * gs).toInt())
                    val s = src[sy * w + sx]
                    if ((s ushr 24) < 128) continue
                    val l = lum(s)
                    if (l < th) continue
                    val kk = (l - th) / (1f - th + 0.001f) * (if (sp == 0) 1f else 0.65f + 0.35f * osc(n, hash(gx, gy, 3)))
                    val dc = if (own) oc else s
                    val rr = dr * (0.7f + 0.5f * hash(gx, gy, 4))
                    val x0 = max(0, (sx - rr).toInt()); val x1 = min(w - 1, (sx + rr).toInt()); val y0 = max(0, (sy - rr).toInt()); val y1 = min(h - 1, (sy + rr).toInt())
                    for (y in y0..y1) for (x in x0..x1) {
                        val d = if (shape == 0) hypot(x - sx.toFloat(), y - sy.toFloat()) / rr else shapeLen(x - sx.toFloat(), y - sy.toFloat(), shape) * (if (shape == 2) 1.4142f else 1f) / rr
                        if (d >= 1f) continue
                        val a = kk * br * (0.7f + 0.3f * sm(0.6f, 0.95f, d)) * cl((1f - d) * rr)
                        val i = y * w + x
                        val dd = dst[i]
                        if ((dd ushr 24) == 0) continue
                        dst[i] = rgb(A(dd), rf(dd) + rf(dc) * a, gf(dd) + gf(dc) * a, bf(dd) + bf(dc) * a)
                    }
                }
            }
        },
        clip = false,
        colors = listOf(col("color", "Discs", 0xFFFFC46B)),
    )
    fx(
        EffectType.BLUR_WAVE, "Blur wave", D,
        "Bands of blur roll across the element, sharp and soft in turn.",
        listOf(amount("Blur", 0.55f), ang(def = 30f), size("Band size", 0.4f), speed("Waves / loop", -6, 6, 1),
            ch("shape", "Bands", 0, "Straight", "Rings"), f("hard", "Band edges", 1f, 10f, 1f, TrackHint.SOFTNESS, "×%.1f"), f("bias", "Sharp or blurred", -1f, 1f, 0f, TrackHint.WIDTH)),
        pass {
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val per = max(4f, (0.1f + p("size") * 0.8f) * u); val r = blurR14(amt)
            val rings = i("shape") == 1; val hard = 0.5f * p("hard"); val bias = p("bias")
            PassFn { src, dst ->
                val b = blur14(src, r)
                for (y in 0 until h) for (x in 0 until w) {
                    val k = cl(0.5f + hard * (sin(TAU * ((if (rings) hypot(x - cx, y - cy) else x * ca + y * sa) / per - sp * t)) + bias))
                    dst[y * w + x] = towardBlur14(src, b, y * w + x, k)
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.SCATTER_BLUR, "Scatter blur", D,
        "Every pixel jumps a little at random, like seen through frosted glass, sparkling as it changes.",
        listOf(amount("Scatter", 0.5f), speed("Changes / loop", 0, 24, 8), seed(),
            ch("way", "Jumps", 0, "All ways", "Sideways", "Up and down"), f("grain", "Block size", 0f, 1f, 0f, TrackHint.WIDTH)),
        warp {
            val rr = max(1f, amt * 0.025f * u); val way = i("way"); val rx = if (way == 2) 0f else rr; val ry = if (way == 1) 0f else rr; val gs = max(1, (p("grain") * 0.06f * u).toInt())
            val st = if (sp == 0) 0 else step(n)
            WarpFn { x, y, o ->
                val xi = x.toInt().floorDiv(gs); val yi = y.toInt().floorDiv(gs)
                o[0] = x + (hash(xi, yi, st * 2) - 0.5f) * 2f * rx; o[1] = y + (hash(xi, yi, st * 2 + 1) - 0.5f) * 2f * ry
            }
        },
        clip = false,
    )
    fx(
        EffectType.FOCUS_SPOT, "Roaming focus", D,
        "Everything is blurred except a sharp round spot that wanders around the element.",
        listOf(amount("Blur", 0.6f), size("Spot size", 0.4f), speed("Rounds / loop", 1, 4, 1),
            ch("path", "Spot moves", 0, "Wandering", "In a circle", "Side to side", "Up and down"), ch("shape", "Spot shape", 0, "Round", "Square", "Diamond", "Hexagon"), f("soft", "Soft edge", 0.02f, 1f, 0.3f, TrackHint.SOFTNESS), b("flip", "Blur inside instead", false)),
        pass {
            val r = blurR14(amt); val sr = rad * (0.2f + p("size") * 0.8f)
            val at = focusAt(); val fx0 = at[0]; val fy0 = at[1]; val shape = i("shape"); val e0 = sr * (1f - p("soft")); val e1 = sr * (1f + p("soft")); val flip = i("flip") == 1
            PassFn { src, dst ->
                val b = blur14(src, r)
                for (y in 0 until h) for (x in 0 until w) {
                    val k0 = sm(e0, e1, if (shape == 0) hypot(x - fx0, y - fy0) else shapeLen(x - fx0, y - fy0, shape)); val k = if (flip) 1f - k0 else k0
                    dst[y * w + x] = towardBlur14(src, b, y * w + x, k)
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.CHROMA_BLUR, "Color blur", D,
        "Red, green and blue each blur by a different amount, so soft color fringes breathe around the shapes.",
        listOf(amount("Blur", 0.5f), speed("Breaths / loop", 0, 6, 1),
            f("red", "Red", 0f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("green", "Green", 0f, 8f, 1f, TrackHint.WIDTH, "×%.2f"), f("blue", "Blue", 0f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            val k = if (sp == 0) 1f else 0.6f + 0.4f * osc(n)
            val r1 = max(1, (amt * 0.04f * u * k * p("red")).toInt()); val r2 = max(1, (amt * 0.015f * u * p("green")).toInt()); val r3 = max(1, (amt * 0.03f * u * (1.6f - k) * p("blue")).toInt())
            PassFn { src, dst ->
                val a = FloatArray(w * h); val cr = FloatArray(w * h); val cg = FloatArray(w * h); val cb = FloatArray(w * h)
                for (i in src.indices) {
                    val s = src[i]; val al = (s ushr 24) / 255f
                    a[i] = al; cr[i] = rf(s) * al; cg[i] = gf(s) * al; cb[i] = bf(s) * al
                }
                val ar = Px.blur(a, w, h, r1); val ag = Px.blur(a, w, h, r2); val ab = Px.blur(a, w, h, r3)
                val br = Px.blur(cr, w, h, r1); val bg = Px.blur(cg, w, h, r2); val bb = Px.blur(cb, w, h, r3)
                for (i in src.indices) {
                    val al = max(ar[i], max(ag[i], ab[i]))
                    if (al <= 0.002f) continue
                    dst[i] = rgb((al * 255f + 0.5f).toInt(), br[i] / al, bg[i] / al, bb[i] / al)
                }
            }
        },
        clip = false,
    )
}
