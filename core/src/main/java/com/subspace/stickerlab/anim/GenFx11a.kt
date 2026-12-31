package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The eleventh set, part one (25): print and retro media, generated art styles, materials and light.
 * Kernels for the shared engine of GenFxCore.kt; CPU only (the GPU renderer reads the layer back
 * and runs them). Part two: GenFx11b.kt. The helpers below are shared by both parts.
 */

// native (Rust) pass ids: keep in step with app/src/main/rust/src/passes_11a.rs
private const val NP_RISOGRAPH = 301
private const val NP_PHOTOCOPY = 302
private const val NP_RECEIPT_PRINT = 303
private const val NP_E_INK = 304
private const val NP_OSCILLOSCOPE = 305
private const val NP_CIRCLE_PACK = 306
private const val NP_RIDGELINES = 307
private const val NP_FLOW_LINES = 308
private const val NP_FUSE_BEADS = 309
private const val NP_EMBROIDERY = 310
private const val NP_STENCIL_SPRAY = 311
private const val NP_PAPER_LAYERS = 312
private const val NP_SHRINK_WRAP = 313
private const val NP_RELIGHT = 314
private const val NP_SILHOUETTE = 315

// ---- helpers shared by the eleventh set ---------------------------------------------------------------

/** The layer's own straight ARGB pixels (w × h), in a new array (nothing where [lay] draws nothing). */
fun Gx.layerPixels(): IntArray = if (itself) fx.readPixels(ctx.layer, null) else IntArray(w * h)

/**
 * The straight ARGB pixels (w × h) of a picture drawn by [draw]; allocated once per frame, in a maker.
 * [layers]: it draws the element, which on the GPU only a GPU canvas takes ([GpuEffects.picture]).
 */
fun Gx.picture(layers: Boolean = true, draw: (Canvas, Paint) -> Unit): IntArray {
    if (layers && fx is GpuEffects) return fx.picture(ctx.layer, draw)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    draw(Canvas(bmp), p)
    val px = IntArray(w * h)
    bmp.getPixels(px, 0, w, 0, 0, w, h)
    bmp.recycle()
    return px
}

/** The layer drawn with [p] reset: moved by [mx] (null = in place), [alpha] strong, through [cm] (null = as is). */
fun Gx.lay(c: Canvas, p: Paint, mx: Matrix? = null, alpha: Float = 1f, cm: ColorMatrix? = null) {
    // (the element itself: not among its copies, [CopyDepth])
    if (mx == null && cm == null && !itself) return
    p.reset(); p.isFilterBitmap = true; p.isAntiAlias = true
    p.alpha = (cl(alpha) * 255f + 0.5f).toInt()
    if (cm != null) p.colorFilter = ColorMatrixColorFilter(cm)
    if (mx != null) ctx.layer.draw(c, mx, p) else ctx.layer.draw(c, 0f, 0f, p)
}

/**
 * The element as it is at loop time [tt], drawn with [p] as set: the finished layer moved to where
 * the element is then (keeps earlier effects), else the bare element then, else the layer as it is.
 * False when the element cannot be drawn at another time (it is drawn as it is now).
 */
fun Gx.drawAt(c: Canvas, p: Paint, tt: Float): Boolean {
    val q = fr(tt)
    val mm = ctx.moveTo?.invoke(q)
    if (mm != null) { ctx.layer.draw(c, mm, p); return true }
    val db = ctx.drawBase
    if (db != null) { db(q, c, p); return true }
    ctx.layer.draw(c, 0f, 0f, p)
    return false
}

/** A color matrix painting every pixel [col] (alpha kept); [shade] 0..1 keeps that much of the light and dark. */
fun solidCm(col: Int, shade: Float = 0f): ColorMatrix {
    val r = ((col shr 16) and 0xFF) / 255f; val g = ((col shr 8) and 0xFF) / 255f; val b = (col and 0xFF) / 255f
    val s = shade.coerceIn(0f, 1f) * 1.25f; val k = 1f - shade.coerceIn(0f, 1f)
    return ColorMatrix(floatArrayOf(
        r * s * 0.299f, r * s * 0.587f, r * s * 0.114f, 0f, r * k * 255f,
        g * s * 0.299f, g * s * 0.587f, g * s * 0.114f, 0f, g * k * 255f,
        b * s * 0.299f, b * s * 0.587f, b * s * 0.114f, 0f, b * k * 255f,
        0f, 0f, 0f, 1f, 0f,
    ))
}

/** The average colors of the [s] px cells of [src]: [c] row by row, [cw] across, [ch] down. */
class Cells(val c: IntArray, val cw: Int, val ch: Int, val s: Int) {
    fun at(i: Int, j: Int) = if (i in 0 until cw && j in 0 until ch) c[j * cw + i] else 0
}

fun Gx.cellGrid(src: IntArray, s: Int, x0: Int = 0, y0: Int = 0): Cells {
    val ss = s.coerceAtLeast(1)
    val cw = (w - x0 + ss - 1) / ss; val chh = (h - y0 + ss - 1) / ss
    val out = IntArray(cw * chh)
    for (j in 0 until chh) for (i in 0 until cw) out[j * cw + i] = blockAvg(src, x0 + i * ss, y0 + j * ss, ss)
    return Cells(out, cw, chh, ss)
}

/** The least length every one of [sizes] (px) divides, their halves included. */
fun packPeriod(sizes: IntArray): Int {
    fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
    var p = 1
    for (s in sizes) for (k in intArrayOf(s, max(1, s / 2))) p = p / gcd(p, k) * k
    return p
}

/** The alpha of [src] as 0..1 floats. */
fun alphas(src: IntArray) = FloatArray(src.size) { i -> (src[i] ushr 24) / 255f }

/** [v] sampled bilinearly at ([x], [y]) (pixel centers at +0.5; clamped at the edges). */
fun Gx.bil(v: FloatArray, x: Float, y: Float): Float {
    val fx = (x - 0.5f).coerceIn(0f, w - 1f); val fy = (y - 0.5f).coerceIn(0f, h - 1f)
    val x0 = fx.toInt(); val y0 = fy.toInt(); val x1 = min(w - 1, x0 + 1); val y1 = min(h - 1, y0 + 1)
    val ax = fx - x0; val ay = fy - y0
    val a = v[y0 * w + x0] + (v[y0 * w + x1] - v[y0 * w + x0]) * ax
    val b = v[y1 * w + x0] + (v[y1 * w + x1] - v[y1 * w + x0]) * ax
    return a + (b - a) * ay
}

/** A few fuse-bead colors: the art is snapped to the nearest. */
private val BEADS = intArrayOf(
    0xFFFFFFFF.toInt(), 0xFF1C1C1C.toInt(), 0xFF8A8D91.toInt(), 0xFFD3D5D6.toInt(), 0xFFE5262B.toInt(), 0xFFB01E33.toInt(),
    0xFFFF7E1F.toInt(), 0xFFFFD41F.toInt(), 0xFFF9EAA0.toInt(), 0xFF6CC24A.toInt(), 0xFF1E7B3A.toInt(), 0xFF39B6E8.toInt(),
    0xFF1F4FB5.toInt(), 0xFF0F2A63.toInt(), 0xFF8E4DBF.toInt(), 0xFFF58FC0.toInt(), 0xFFE8457E.toInt(), 0xFF8A5A33.toInt(),
    0xFFC99665.toInt(), 0xFFF2C9A0.toInt(), 0xFF57D5C2.toInt(), 0xFFB9E25A.toInt(), 0xFF5C3A1E.toInt(), 0xFFF0A3A3.toInt(),
)

/** What Antique photo's colors are multiplied with for each tone (both renderers). */
internal fun antiqueTone(k: Int): FloatArray = when (k) {
    1 -> floatArrayOf(0.84f, 0.96f, 1.2f)
    2 -> floatArrayOf(1.12f, 0.93f, 0.68f)
    3 -> floatArrayOf(0.88f, 1.05f, 0.84f)
    else -> floatArrayOf(1f, 1f, 1f)
}

fun GenReg.eleventhFxA() {
    val S = EffectGroup.STYLIZE
    val F = EffectGroup.FILTER
    val M = EffectGroup.MATERIAL
    val L = EffectGroup.LIGHT

    // ---- print and retro media -----------------------------------------------------------------------
    fx(
        EffectType.RISOGRAPH, "Risograph", S,
        "Printed in two bright spot inks that never quite line up, with grainy ink and paper showing through (Shifts: the inks jump on each print).",
        listOf(f("offset", "Misregistration", 0f, 1f, 0.4f, TrackHint.WIDTH), f("grain", "Grain", 0f, 1f, 0.5f), speed("Shifts / loop", 0, 12, 4), seed(),
            f("ink", "Ink amount", 0.3f, 2f, 1f, TrackHint.OPACITY, "×%.2f"), f("grainSize", "Grain size", 0.5f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), b("dots", "Halftone dots", false)),
        pass {
            val off = (0.003f + p("offset") * 0.02f) * u
            val k = if (sp == 0) 0 else step(n)
            val a1 = TAU * hash(k, 1); val a2 = TAU * hash(k, 2)
            val dx1 = cos(a1) * off; val dy1 = sin(a1) * off; val dx2 = cos(a2) * off; val dy2 = sin(a2) * off
            val gr = p("grain"); val c1 = col("ink1"); val c2 = col("ink2"); val pap = col("paper")
            val gs = max(1f, u * 0.004f * p("grainSize")); val inkK = p("ink"); val dots = i("dots") == 1; val per = gs * 5f
            // the grain of ink [k] at a pixel: random, or a dot screen (each ink at its own angle)
            fun grain(x: Int, y: Int, gx: Int, gy: Int, s: Int): Float = when {
                !dots -> (hash(gx, gy, s) - 0.5f) * gr
                s < 20 + k -> (cos(TAU * (x + y) * 0.7f / per) + cos(TAU * (x - y) * 0.7f / per)) * 0.35f * (0.4f + gr)
                else -> (cos(TAU * x / per) + cos(TAU * y / per)) * 0.35f * (0.4f + gr)
            }
            nativeIf(inkK == 1f && !dots, NP_RISOGRAPH, intArrayOf(k, seed, c1, c2, pap), floatArrayOf(dx1, dy1, dx2, dy2, gr, gs)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val s1 = sample(src, x + 0.5f - dx1, y + 0.5f - dy1); val s2 = sample(src, x + 0.5f - dx2, y + 0.5f - dy2)
                    val al = max(A(s1), A(s2)); if (al == 0) continue
                    val w1 = cl(0.5f + (rf(s1) - bf(s1)) * 0.9f); val w2 = cl(0.5f + (rf(s2) - bf(s2)) * 0.9f)
                    val ch1 = max(rf(s1), max(gf(s1), bf(s1))) - min(rf(s1), min(gf(s1), bf(s1)))
                    val ch2 = max(rf(s2), max(gf(s2), bf(s2))) - min(rf(s2), min(gf(s2), bf(s2)))
                    val d1 = A(s1) / 255f * cl((1f - lum(s1)) * (0.3f + 0.7f * w1) + ch1 * w1 * 0.6f)
                    val d2 = A(s2) / 255f * cl((1f - lum(s2)) * (0.3f + 0.7f * (1f - w2)) + ch2 * (1f - w2) * 0.6f)
                    val gx = (x / gs).toInt(); val gy = (y / gs).toInt()
                    val k1 = cl((d1 * 1.2f * inkK + grain(x, y, gx, gy, 11 + k) * 0.7f - 0.05f) * 2.5f)
                    val k2 = cl((d2 * 1.2f * inkK + grain(x, y, gx, gy, 23 + k) * 0.7f - 0.05f) * 2.5f)
                    dst[y * w + x] = rgb(
                        al,
                        rf(pap) * (1f - k1 * (1f - rf(c1))) * (1f - k2 * (1f - rf(c2))),
                        gf(pap) * (1f - k1 * (1f - gf(c1))) * (1f - k2 * (1f - gf(c2))),
                        bf(pap) * (1f - k1 * (1f - bf(c1))) * (1f - k2 * (1f - bf(c2))),
                    )
                }
            }
        },
        colors = listOf(col("ink1", "Warm ink", 0xFFFF48B0), col("ink2", "Cool ink", 0xFF0078BF), col("paper", "Paper", 0xFFF7F1E3)),
    )
    fx(
        EffectType.PHOTOCOPY, "Photocopy", F,
        "A copy of a copy: crushed blacks, toner specks, dark edges and a little skew (Copies: a new copy each time).",
        listOf(amount("Generations", 0.5f), f("toner", "Toner specks", 0f, 1f, 0.4f), speed("Copies / loop", 0, 12, 4), seed(),
            f("skew", "Skew", 0f, 6f, 1f, TrackHint.ANGLE, "×%.2f"), f("bright", "Exposure", -0.4f, 0.4f, 0f, TrackHint.EXPOSURE), b("own", "Own colors", false)),
        pass {
            val k = if (sp == 0) 0 else step(n)
            val ang = (hash(k, 1) - 0.5f) * 0.025f * (0.3f + amt) * p("skew"); val ca = cos(ang); val sa = sin(ang)
            val shx = (hash(k, 2) - 0.5f) * u * 0.01f * amt; val shy = (hash(k, 3) - 0.5f) * u * 0.01f * amt
            val e = 1.6f + amt * 6f; val ton = p("toner"); val br = p("bright"); val own = i("own") == 1; val ink = col("ink"); val pap = col("paper"); val gs = max(1f, u * 0.003f)
            val bx0 = bounds.left; val by0 = bounds.top; val bx1 = bounds.right; val by1 = bounds.bottom
            val edge = max(1f, min(bounds.width(), bounds.height()) * 0.18f)
            nativeIf(br == 0f && !own, NP_PHOTOCOPY, intArrayOf(k, seed), floatArrayOf(ca, sa, shx, shy, e, ton, gs, bx0, by0, bx1, by1, edge, cx, cy)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val dx = x + 0.5f - cx; val dy = y + 0.5f - cy
                    val s = sample(src, cx + dx * ca - dy * sa - shx, cy + dx * sa + dy * ca - shy)
                    if (A(s) == 0) continue
                    var v = cl(0.5f + (lum(s) - 0.55f) * e + br * 2f)
                    val ed = min(min(x - bx0, bx1 - x), min(y - by0, by1 - y)) / edge
                    v *= 0.7f + 0.3f * cl(ed)
                    val gx = (x / gs).toInt(); val gy = (y / gs).toInt()
                    if (hash(gx, gy, 31 + k) < ton * 0.035f) v *= 0.1f
                    if (hash(gx, 0, 41 + k) < ton * 0.03f) v *= 0.75f
                    dst[y * w + x] = if (own) withA(mix(ink, pap, v), A(s)) else rgb(A(s), v, v, v * 0.97f)
                }
            }
        },
        colors = listOf(col("ink", "Toner", 0xFF1B2A6B), col("paper", "Paper", 0xFFFFF3C9)),
    )
    fx(
        EffectType.RECEIPT_PRINT, "Receipt print", F,
        "Printed on a thermal receipt: dithered dots in faded ink on curling paper (Prints: the receipt prints out line by line).",
        listOf(size("Dot size", 0.3f), f("fade", "Faded", 0f, 1f, 0.35f), speed("Prints / loop", 0, 4, 0), seed(),
            ch("dither", "Dots", 0, "Ordered", "Lines", "Random"), f("bright", "Brightness", -0.5f, 0.5f, 0f, TrackHint.EXPOSURE)),
        pass {
            val cs = max(1, ((0.003f + p("size") * 0.012f) * u + 0.5f).toInt())
            val fd = p("fade"); val how = i("dither"); val br = p("bright"); val ink = col("ink"); val pap = col("paper")
            val yp = if (sp == 0) Float.MAX_VALUE else bounds.top + cl(fr(n * t) * 1.35f) * bounds.height()
            val hw = max(1f, bounds.width() / 2f)
            nativeIf(how == 0 && br == 0f, NP_RECEIPT_PRINT, intArrayOf(cs, ink, pap, seed), floatArrayOf(fd, yp, hw, cx)) { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val s = src[y * w + x]; if (A(s) == 0) continue
                    val i = x / cs; val j = y / cs
                    val sc = sample(src, (i + 0.5f) * cs, (j + 0.5f) * cs)
                    val l = if (A(sc) < 20) 1f else lum(sc) + br
                    val shade = 1f - 0.08f * ((x - cx) / hw).let { it * it }
                    var col = mix(pap, 0xFFE8E4DA.toInt(), 1f - shade)
                    if (y < yp && l < (when (how) { 1 -> ((j and 3) + 0.5f) / 4f; 2 -> hash(i, j, 9); else -> bayer4(i and 3, j and 3) })) {
                        val head = 1f - fd * 0.7f * hash(i, 0, 5).pow(3f)
                        col = mix(pap, ink, (1f - fd * 0.45f) * head)
                    }
                    dst[y * w + x] = withA(col, A(s))
                }
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF2B2B2E), col("paper", "Paper", 0xFFFBFAF6)),
    )
    fx(
        EffectType.E_INK, "E-ink screen", F,
        "Shown on an e-reader: a few dithered grays, ghosts of the last picture, and a black flash at each full refresh.",
        listOf(n("levels", "Grays", 2, 16, 4, TrackHint.PLAIN), amount("Ghosting", 0.4f), speed("Refreshes / loop", 0, 8, 2),
            ch("flash", "Refresh", 0, "Black flash", "White flash", "No flash"), n("dots", "Dither size", 1, 8, 1, TrackHint.WIDTH)),
        pass {
            val lv = (i("levels") - 1).coerceAtLeast(1).toFloat()
            val q = if (sp == 0) 0.5f else fr(n * t)
            val ghost = if (sp != 0 && amt > 0f) picture { c, p -> p.isFilterBitmap = true; drawAt(c, p, floor(n * t) / n) } else null
            val ink = col("ink"); val pap = col("paper")
            val flash = i("flash"); val ds = i("dots")
            val black = flash != 2 && sp != 0 && q < 0.05f; val inv = flash != 2 && sp != 0 && q >= 0.05f && q < 0.1f
            val body = PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val idx = y * w + x
                    val s = src[idx]; val g = if (ghost != null) ghost[idx] else 0
                    val ga = A(g) * amt * 0.35f
                    val al = max(A(s).toFloat(), ga).toInt(); if (al == 0) continue
                    var v = if (A(s) > 0) floor(lum(s) * lv + bayer4((x / ds) and 3, (y / ds) and 3)) / lv else 1f
                    if (A(g) > 0) v = lerp(v, lum(g), amt * 0.3f)
                    if (inv) v = 1f - v
                    dst[idx] = withA(if (black) (if (flash == 1) pap else ink) else mix(ink, pap, cl(v)), al)
                }
            }
            // native only without the ghost picture (a frame-sized array it cannot be handed)
            if (ghost != null || ds != 1 || flash == 1) body
            else NativePass(NP_E_INK, intArrayOf(ink, pap, if (black) 1 else 0, if (inv) 1 else 0), floatArrayOf(lv), body)
        },
        colors = listOf(col("ink", "Ink", 0xFF262624), col("paper", "Screen", 0xFFDCDAD2)),
    )
    fx(
        EffectType.OSCILLOSCOPE, "Oscilloscope", F,
        "Redrawn as a glowing beam trace, like a vector display, fading behind the sweeping beam.",
        listOf(amount("Brightness", 0.85f), f("width", "Glow", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Sweeps / loop", 0, 8, 2), b("screen", "Dark screen", false),
            ch("beam", "Beam sweeps", 0, "Around", "Left to right", "Top to bottom").copy(visible = { k -> k("speed") > 0f }), f("decay", "Beam fades", 1f, 15f, 4f, TrackHint.SOFTNESS, "%.1f").copy(visible = { k -> k("speed") > 0f })),
        pass {
            val gr = max(1, ((0.004f + p("width") * 0.02f) * u).toInt()); val cc = col("color"); val scr = p("screen") > 0.5f
            val sweep = n * t; val beam = i("beam"); val dk = p("decay"); val back = col("back")
            val bl = bounds.left; val bt = bounds.top; val bw = max(1f, bounds.width()); val bh = max(1f, bounds.height())
            nativeIf(
                beam == 0 && dk == 4f && back == 0xFF06140A.toInt(), NP_OSCILLOSCOPE, intArrayOf(gr, cc, if (scr) 1 else 0, sp),
                floatArrayOf(sweep, amt, cx, cy, bounds.left - gr * 3, bounds.right + gr * 3, bounds.top - gr * 3, bounds.bottom + gr * 3),
            ) { src, dst ->
                val al = alphas(src)
                val la = FloatArray(src.size) { i -> al[i] * lum(src[i]) }
                val e1 = Px.edges(al, w, h); val e2 = Px.edges(la, w, h)
                val tr = FloatArray(src.size) { i -> sm(0.25f, 0.7f, e1[i] + e2[i] * 0.6f) }
                val gl = Px.blur(tr, w, h, gr)
                val bx0 = bounds.left - gr * 3; val bx1 = bounds.right + gr * 3; val by0 = bounds.top - gr * 3; val by1 = bounds.bottom + gr * 3
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val dec = if (sp == 0) 1f else 0.2f + 0.8f * exp(-fr(sweep - (when (beam) { 1 -> (x - bl) / bw; 2 -> (y - bt) / bh; else -> turnsOf(y - cy, x - cx) })) * dk)
                    val v = (tr[i] + gl[i] * 1.8f) * dec * amt
                    var out = if (v > 0.003f) withA(mix(cc, -1, cl(tr[i] * dec - 0.45f)), (cl(v) * 255f).toInt()) else 0
                    if (scr && x >= bx0 && x <= bx1 && y >= by0 && y <= by1) out = overPx(out, back)
                    dst[i] = out
                }
            }
        },
        colors = listOf(col("color", "Beam", 0xFF6CFF8A), col("back", "Screen", 0xFF06140A)), clip = false,
    )
    fx(
        EffectType.INTERLACE, "Interlace", F,
        "Old interlaced video: every other line is from a moment earlier, so moving parts look combed.",
        listOf(f("lines", "Line height", 0f, 1f, 0.2f, TrackHint.WIDTH), f("lag", "Field lag", 0f, 1f, 0.4f), amount("Comb", 0.5f),
            ch("dir", "Lines", 0, "Level", "Upright"), f("shade", "Other lines", 0.2f, 1.2f, 0.92f, TrackHint.EXPOSURE)),
        pass {
            val lh = max(1, ((0.002f + p("lines") * 0.012f) * u).toInt())
            var moved = false; val up = i("dir") == 1; val sk = p("shade")
            val lag = 0.005f + p("lag") * 0.06f
            val other = picture { c, pt -> pt.isFilterBitmap = true; moved = drawAt(c, pt, t - lag) }
            val comb = amt * 0.012f * u + (if (moved) 0f else amt * 0.01f * u)
            PassFn { src, dst ->
                for (y in 0 until h) {
                    var odd = (y / lh) % 2 == 1
                    for (x in 0 until w) {
                        val i = y * w + x
                        if (up) odd = (x / lh) % 2 == 1
                        dst[i] = if (!odd) src[i] else if (up) {
                            val ys = y + 0.5f - comb
                            if (ys < 0f || ys >= h) 0 else Px.sample(other, w, h, x + 0.5f, ys)
                        } else {
                            val xs = x + 0.5f - comb
                            if (xs < 0f || xs >= w) 0 else Px.sample(other, w, h, xs, y + 0.5f)
                        }
                        if (!odd && dst[i] != 0) dst[i] = rgb(A(dst[i]), rf(dst[i]) * sk, gf(dst[i]) * sk, bf(dst[i]) * sk)
                    }
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.MOIRE, "Moiré", S,
        "Two fine line screens over the element, one turning a little, so their interference shimmers.",
        listOf(f("lines", "Line spacing", 0f, 1f, 0.3f, TrackHint.WIDTH), amount(def = 0.6f), ang(def = 20f), speed("Turns", -6, 6, 1), ch("pattern", "Screens", 0, "Lines", "Rings")),
        recolor {
            if (amt <= 0f) return@recolor null
            val per = max(2f, (0.006f + p("lines") * 0.03f) * u)
            val a1 = Math.toRadians(p("angle").toDouble()).toFloat()
            val a2 = a1 + Math.toRadians((4.0 + (if (sp == 0) 0.0 else 3.0 * osc(sp))).toDouble()).toFloat()
            val c1 = cos(a1); val s1 = sin(a1); val c2 = cos(a2); val s2 = sin(a2); val ink = col("color")
            val rings = i("pattern") == 1
            PixFn { c, x, y ->
                val dx = x + 0.5f - cx; val dy = y + 0.5f - cy
                // rings: a second set, its middle a few lines off and going round as the angle turns
                val ex = dx - per * 2f * c2; val ey = dy - per * 2f * s2
                val v1 = 0.5f + 0.5f * cos(TAU * (if (rings) sqrt(dx * dx + dy * dy) else dx * c1 + dy * s1) / per)
                val v2 = 0.5f + 0.5f * cos(TAU * (if (rings) sqrt(ex * ex + ey * ey) else dx * c2 + dy * s2) / (per * 1.03f))
                mixRgb(c, ink, amt * 0.85f * max(sm(0.6f, 0.9f, v1), sm(0.6f, 0.9f, v2)))
            }
        },
        colors = listOf(col("color", "Lines", 0xFF101018)),
    )
    fx(
        EffectType.ANTIQUE_PHOTO, "Antique photo", F,
        "A very old photo process: a silvery tintype with dark edges, or an autochrome made of colored starch grains.",
        listOf(ch("style", "Process", 0, "Tintype", "Autochrome"), amount("Age", 0.6f), speed("Flicker", 0, 8, 2), seed(),
            ch("tone", "Tone", 0, "As made", "Cold blue", "Sepia", "Green"), f("vignette", "Dark edges", 0f, 1.5f, 1f, TrackHint.OPACITY, "×%.2f")),
        recolor {
            val auto = i("style") == 1
            val fl = if (sp == 0) 1f else 1f + 0.06f * tnoise(sp, 0.3f)
            val tn = antiqueTone(i("tone")); val kr = tn[0]; val kg = tn[1]; val kb = tn[2]; val vk = p("vignette")
            val gs = max(1f, u * 0.004f); val vr = rad * 1.4f
            PixFn { c, x, y ->
                val d = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / vr
                val vig = 1f - amt * 0.65f * sm(0.45f, 1.2f, d) * vk
                if (!auto) {
                    var l = sm(0.03f, 0.97f, lum(c)) * vig * fl
                    if (hash(x, 0, 3) < 0.004f * amt) l = cl(l + 0.25f)
                    rgb(A(c), (0.05f + l * 0.86f) * kr, (0.05f + l * 0.83f) * kg, (0.04f + l * 0.72f) * kb)
                } else {
                    val id = (hash((x / gs).toInt(), (y / gs).toInt(), 9) * 3f).toInt()
                    val fr0 = if (id == 0) 1f else 0.4f; val fg = if (id == 1) 0.95f else 0.45f; val fb = if (id == 2) 1f else 0.4f
                    val k = 0.45f + 0.25f * amt
                    rgb(
                        A(c),
                        (rf(c) * (1f - k + k * fr0) * 1.25f + 0.04f) * vig * fl * kr,
                        (gf(c) * (1f - k + k * fg) * 1.2f + 0.03f) * vig * fl * kg,
                        (bf(c) * (1f - k + k * fb) * 1.1f) * vig * fl * kb,
                    )
                }
            }
        },
    )

    // ---- generated art styles --------------------------------------------------------------------------
    fx(
        EffectType.CIRCLE_PACK, "Circle packing", S,
        "Rebuilt from packed circles: big ones where the color is even, smaller ones for the details (Breathes: they swell a little).",
        listOf(size("Biggest circle", 0.4f), n("levels", "Sizes", 1, 4, 3, TrackHint.PLAIN), f("gap", "Gap", 0f, 1f, 0.25f), speed("Breathes", 0, 8, 1), seed(),
            ch("shape", "Shape", 0, "Circles", "Squares", "Diamonds", "Hexagons"), f("hollow", "Hollow", 0f, 0.9f, 0f, TrackHint.WIDTH), f("jitter", "Unevenness", 0f, 0.5f, 0.12f, TrackHint.NOISE)),
        pass {
            val s0 = max(4, ((0.03f + p("size") * 0.12f) * u).toInt())
            val lv = i("levels").coerceIn(1, 4); val gap = p("gap"); val shape = i("shape"); val hol = p("hollow"); val jt = p("jitter")
            nativeIf(shape == 0 && hol == 0f && jt == 0.12f, NP_CIRCLE_PACK, intArrayOf(s0, lv, sp, seed), floatArrayOf(gap, t, orgX.toFloat(), orgY.toFloat())) { src, dst ->
                val sizes = IntArray(lv) { l -> max(2, s0 shr l) }
                val period = packPeriod(sizes)
                val x0 = gridStart(orgX, period); val y0 = gridStart(orgY, period)
                val grids = Array(lv) { l -> cellGrid(src, sizes[l], x0, y0) }
                // a cell is one circle when it is covered and its four quarters look alike (the smallest: when covered)
                val even = Array(lv) { l ->
                    val g = grids[l]
                    if (l == lv - 1) BooleanArray(g.cw * g.ch) { idx -> A(g.c[idx]) >= 128 }
                    else {
                        val q = cellGrid(src, max(1, sizes[l] / 2), x0, y0)
                        BooleanArray(g.cw * g.ch) { idx ->
                            if (A(g.c[idx]) < 235) false else {
                                val i0 = (idx % g.cw) * 2; val j0 = (idx / g.cw) * 2
                                var mn = 9f; var mx = -9f; var ok = true
                                for (jj in 0..1) for (ii in 0..1) {
                                    val v = q.at(i0 + ii, j0 + jj)
                                    if (A(v) < 200) ok = false else { mn = min(mn, lum(v)); mx = max(mx, lum(v)) }
                                }
                                ok && mx - mn < 0.1f
                            }
                        }
                    }
                }
                for (y in 0 until h) for (x in 0 until w) {
                    for (l in 0 until lv) {
                        val g = grids[l]; val s = sizes[l]
                        val i = (x - x0) / s; val j = (y - y0) / s
                        if (i >= g.cw || j >= g.ch) break
                        val idx = j * g.cw + i
                        if (!even[l][idx]) { if (l == lv - 1) break else continue }
                            // the cell's number counted from the frame
                            val fi = i - (orgX - x0) / s; val fj = j - (orgY - y0) / s
                        val br = if (sp == 0) 1f else 0.92f + 0.08f * osc(sp, hash(fi, fj, l))
                        val ccx = x0 + (i + 0.5f) * s + (hash(fi, fj, l + 7) - 0.5f) * s * jt
                        val ccy = y0 + (j + 0.5f) * s + (hash(fi, fj, l + 9) - 0.5f) * s * jt
                        val r = s * 0.5f * (1f - gap * 0.6f) * br
                        val d = if (shape == 0) sqrt((x + 0.5f - ccx) * (x + 0.5f - ccx) + (y + 0.5f - ccy) * (y + 0.5f - ccy))
                        else shapeLen(x + 0.5f - ccx, y + 0.5f - ccy, shape) * (if (shape == 2) 1.4142f else 1f)
                        if (d < r + 0.5f) {
                            val c0 = g.c[idx]
                            val sh = 1.05f - 0.15f * ((x + 0.5f - ccx + y + 0.5f - ccy) / max(1f, r) + 1f) * 0.5f
                            dst[y * w + x] = rgb((255 * cl(r + 0.5f - d) * (if (hol > 0f) cl(d - r * hol + 0.5f) else 1f)).toInt(), rf(c0) * sh, gf(c0) * sh, bf(c0) * sh)
                        }
                        break
                    }
                }
            }
        },
    )
    fx(
        EffectType.STRING_ART, "String art", S,
        "Thread wound between nails around the element, denser where it is dark (Weaves: the threads go on one by one, then come off).",
        listOf(
            n("nails", "Nails", 24, 240, 120, TrackHint.PLAIN), n("threads", "Threads", 50, 1500, 600, TrackHint.PLAIN),
            f("width", "Thread width", 0f, 1f, 0.3f, TrackHint.WIDTH), b("board", "Board", true), speed("Weaves / loop", 0, 4, 0), seed(), ch("frame", "Nails on", 0, "Oval", "Square", "Diamond"),
        ),
        draw { c, p ->
            val px = layerPixels()
            val gw = 96; val gx0 = bounds.left; val gy0 = bounds.top
            val cw = max(1f, bounds.width() / gw); val chh = max(1f, bounds.height() / gw)
            val dark = FloatArray(gw * gw) { k ->
                val v = sample(px, gx0 + (k % gw + 0.5f) * cw, gy0 + (k / gw + 0.5f) * chh)
                A(v) / 255f * (1f - lum(v))
            }
            val nn = i("nails"); val rx = bounds.width() * 0.53f; val ry = bounds.height() * 0.53f; val bcx = bounds.centerX(); val bcy = bounds.centerY()
            // how far out the nail at each angle sits, for a square or diamond frame
            val shape = i("frame")
            val far = FloatArray(nn) { k ->
                val ac = abs(cos(TAU * k / nn)); val asn = abs(sin(TAU * k / nn))
                when (shape) { 1 -> 1f / max(ac, asn); 2 -> 1.25f / (ac + asn); else -> 1f }
            }
            val nx = FloatArray(nn) { k -> bcx + rx * cos(TAU * k / nn) * far[k] }; val ny = FloatArray(nn) { k -> bcy + ry * sin(TAU * k / nn) * far[k] }
            if (p("board") > 0.5f) {
                fill(p, col("board"))
                if (shape == 2) {
                    val d = Path().apply { moveTo(bcx, bcy - ry * 1.35f); lineTo(bcx + rx * 1.35f, bcy); lineTo(bcx, bcy + ry * 1.35f); lineTo(bcx - rx * 1.35f, bcy); close() }
                    c.drawPath(d, p)
                } else c.drawRoundRect(bcx - rx * 1.08f, bcy - ry * 1.08f, bcx + rx * 1.08f, bcy + ry * 1.08f, u * 0.02f, u * 0.02f, p)
            }
            val total = i("threads")
            val shown = if (sp == 0) total else (total * (0.5f - 0.5f * cos(TAU * n * t))).toInt()
            stroke(p, withA(col("thread"), 70), max(0.5f, (0.0008f + p("width") * 0.003f) * u)); p.strokeCap = Paint.Cap.BUTT
            var cur = 0
            for (k in 0 until shown) {
                var best = -1; var bestV = -1f
                for (tr in 0 until 20) {
                    val j = (cur + 1 + (hash(k, tr, 5) * (nn - 2)).toInt()) % nn
                    var sum = 0f
                    for (q in 1..23) {
                        val f = q / 24f
                        val gx = ((lerp(nx[cur], nx[j], f) - gx0) / cw).toInt().coerceIn(0, gw - 1)
                        val gy = ((lerp(ny[cur], ny[j], f) - gy0) / chh).toInt().coerceIn(0, gw - 1)
                        sum += dark[gy * gw + gx]
                    }
                    if (sum > bestV) { bestV = sum; best = j }
                }
                if (best < 0) break
                for (q in 1..23) {
                    val f = q / 24f
                    val gx = ((lerp(nx[cur], nx[best], f) - gx0) / cw).toInt().coerceIn(0, gw - 1)
                    val gy = ((lerp(ny[cur], ny[best], f) - gy0) / chh).toInt().coerceIn(0, gw - 1)
                    dark[gy * gw + gx] = max(0f, dark[gy * gw + gx] - 0.12f)
                }
                c.drawLine(nx[cur], ny[cur], nx[best], ny[best], p)
                cur = best
            }
            fill(p, col("nails"))
            for (k in 0 until nn) c.drawCircle(nx[k], ny[k], max(0.8f, u * 0.0035f), p)
            true
        },
        colors = listOf(col("thread", "Thread", 0xFF1A1A22), col("nails", "Nails", 0xFFB08D57), col("board", "Board", 0xFFF3EBDD)), clip = false,
    )
    fx(
        EffectType.RIDGELINES, "Ridgelines", S,
        "Stacked lines pushed up where the element is bright, like a mountain-ridge plot (Scroll: the lines move down through it).",
        listOf(
            n("lines", "Lines", 8, 80, 30, TrackHint.PLAIN), amount("Height", 0.6f), f("width", "Line width", 0f, 1f, 0.3f, TrackHint.WIDTH),
            b("panel", "Dark panel", true), speed("Scroll", -4, 4, 1),
            b("own", "Lines in the element's colors", false), b("only", "Only over the element", false)),
        pass {
            val nl = i("lines"); val sp0 = bounds.height() / nl; val hh = amt * sp0 * 4f
            val lw = max(0.6f, (0.0015f + p("width") * 0.006f) * u)
            val off = if (sp == 0) 0f else fr(sp * t)
            val lc = col("line"); val pc = col("panel"); val panel = p("panel") > 0.5f; val own = i("own") == 1; val only = i("only") == 1
            val x0 = max(0, bounds.left.toInt()); val x1 = min(w, bounds.right.toInt() + 1)
            val top = max(0, (bounds.top - hh).toInt()); val bot = min(h, bounds.bottom.toInt() + 1)
            nativeIf(
                !own && !only, NP_RIDGELINES, intArrayOf(nl, lc, pc, if (panel) 1 else 0, x0, x1, top, bot),
                floatArrayOf(sp0, hh, lw, off, bounds.top, bounds.bottom),
            ) { src, dst ->
                fun v(x: Float, yb: Float): Float {
                    var s = 0f
                    for (k in -1..1) { val c = sample(src, x + k * lw * 2f, yb); s += A(c) / 255f * (0.3f + 0.7f * lum(c)) }
                    return s / 3f
                }
                if (panel) for (y in top until bot) for (x in x0 until x1) dst[y * w + x] = pc
                for (x in x0 until x1) {
                    for (j in -1..nl) {
                        val yb = bounds.top + (j + off) * sp0
                        if (yb > bounds.bottom + 0.5f) break
                        val vv = v(x + 0.5f, yb)
                        if (only && vv < 0.03f) continue
                        val yc = yb - hh * vv
                        val at = if (own) sample(src, x + 0.5f, yb) else 0; val lcc = if (own && A(at) > 40) at else lc
                        val yn = yb - hh * v(x + 1.5f, yb)
                        val half = lw * 0.5f + abs(yn - yc) * 0.5f
                        val ya = max(top, floor(yc - half - 1f).toInt()); val yz = min(bot - 1, yb.toInt())
                        for (y in ya..yz) {
                            val i = y * w + x
                            val d = abs(y + 0.5f - yc)
                            val a = cl(half + 0.5f - d)
                            val under = if (y + 0.5f > yc) (if (panel) pc else 0) else dst[i]
                            dst[i] = if (a > 0f) overPx(withA(lcc, (a * 255f).toInt()), under) else under
                        }
                    }
                }
            }
        },
        colors = listOf(col("line", "Lines", 0xFFF5F5F0), col("panel", "Panel", 0xFF0E0E12)), clip = false,
    )
    fx(
        EffectType.GUILLOCHE, "Guilloche", S,
        "Engraved like a banknote: woven rosette lines that get thicker where the element is dark (Turns: the rosette turns).",
        listOf(
            n("petals", "Petals", 3, 24, 9, TrackHint.PLAIN), f("lines", "Line spacing", 0f, 1f, 0.35f, TrackHint.WIDTH),
            amount("Ink", 0.85f), b("own", "Element colors", false), speed("Turns", -4, 4, 1),
            f("wave", "Weave depth", 0f, 3f, 0.8f, TrackHint.WIDTH), ch("shape", "Rosette", 0, "Round", "Square", "Diamond", "Hexagon")),
        recolor {
            val per = max(2f, (0.005f + p("lines") * 0.025f) * u); val pt = i("petals").toFloat(); val ph = sp * t
            val wave = p("wave"); val shape = i("shape"); val own = p("own") > 0.5f; val ink0 = col("ink"); val pap0 = col("paper")
            PixFn { c, x, y ->
                val dx = x + 0.5f - cx; val dy = y + 0.5f - cy
                val r = shapeLen(dx, dy, shape); val a = turnsOf(dy, dx); val k = wave * cl(r / rad)
                val v1 = 0.5f + 0.5f * cos(TAU * (r / per + k * sin(TAU * (a * pt + ph))))
                val v2 = 0.5f + 0.5f * cos(TAU * (r / per - k * sin(TAU * (a * pt - ph))))
                val th = 0.12f + 0.8f * (1f - lum(c))
                val line = max(sm(1f - th, 1.12f - th, v1), sm(1f - th, 1.12f - th, v2)) * amt
                val ink = if (own) mix(c, 0xFF000000.toInt(), 0.45f) else ink0
                val pap = if (own) mix(c, -1, 0.7f) else pap0
                withA(mix(pap, ink, line), A(c))
            }
        },
        colors = listOf(col("ink", "Ink", 0xFF1E4D3A), col("paper", "Paper", 0xFFF1EEDC)),
    )
    fx(
        EffectType.FLOW_LINES, "Flow lines", S,
        "Brushed into strokes that follow the shapes' contours, flowing along them (Flows: how often they run along).",
        listOf(f("length", "Stroke length", 0f, 1f, 0.5f, TrackHint.WIDTH), size("Stroke width", 0.3f), amount("Contrast", 0.6f), speed("Flows / loop", -6, 6, 1), ang(def = 30f), seed(),
            f("follow", "Follows the shapes", 0f, 3f, 1f, TrackHint.PLAIN, "×%.2f"), b("own", "Own stroke color", false)),
        pass {
            val ltot = (0.015f + p("length") * 0.08f) * u; val steps = 10; val ds = ltot / steps
            val ws = max(1f, (0.002f + p("size") * 0.008f) * u)
            val a0 = Math.toRadians(p("angle").toDouble()).toFloat(); val ca = cos(a0); val sa = sin(a0)
            val ph = sp * t; val con = 1f + amt * 4f; val fo = p("follow"); val own = i("own") == 1; val cc = col("color")
            nativeIf(fo == 1f && !own, NP_FLOW_LINES, intArrayOf(steps, sp, seed, max(1, (u * 0.01f).toInt())), floatArrayOf(ltot, ds, ws, ca, sa, ph, con)) { src, dst ->
                val lm = FloatArray(src.size) { i -> lum(src[i]) * 0.7f + (src[i] ushr 24) / 255f * 0.3f }
                val bl = Px.blur(lm, w, h, max(1, (u * 0.01f).toInt()))
                val tx = FloatArray(src.size); val ty = FloatArray(src.size)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val gx = bl[y * w + min(w - 1, x + 1)] - bl[y * w + max(0, x - 1)]
                    val gy = bl[min(h - 1, y + 1) * w + x] - bl[max(0, y - 1) * w + x]
                    var vx = -gy * 40f * fo + ca * 0.02f; var vy = gx * 40f * fo + sa * 0.02f
                    val l = sqrt(vx * vx + vy * vy).coerceAtLeast(1e-6f); vx /= l; vy /= l
                    tx[i] = vx; ty[i] = vy
                }
                for (y in 0 until h) for (x in 0 until w) {
                    val s = src[y * w + x]; if (A(s) == 0) continue
                    var sum = 0f; var wsum = 0f
                    for (dir in 0..1) {
                        var px = x + 0.5f; var py = y + 0.5f; val sg = if (dir == 0) 1f else -1f
                        for (k in 0 until steps) {
                            val ii = (py.toInt().coerceIn(0, h - 1)) * w + px.toInt().coerceIn(0, w - 1)
                            val sarc = sg * k * ds
                            val wt = if (sp == 0) 1f else 0.55f + 0.45f * cos(TAU * (sarc / ltot - ph))
                            sum += hash((px / ws).toInt(), (py / ws).toInt(), 3) * wt; wsum += wt
                            px += tx[ii] * ds * sg; py += ty[ii] * ds * sg
                        }
                    }
                    val v = 0.5f + (sum / wsum.coerceAtLeast(1e-6f) - 0.5f) * con
                    val k = 0.6f + 0.6f * cl(v)
                    dst[y * w + x] = if (own) mixRgb(s, cc, cl(v)) else rgb(A(s), rf(s) * k, gf(s) * k, bf(s) * k)
                }
            }
        },
        colors = listOf(col("color", "Strokes", 0xFF2A3BFF)),
    )
    fx(
        EffectType.TURING_PATTERN, "Turing pattern", S,
        "Grown like a living pattern: a maze, spots or coral, as on animal skins (Flows: the pattern creeps along).",
        listOf(ch("style", "Pattern", 0, "Maze", "Spots", "Coral"), size("Pattern size", 0.35f), amount(def = 0.75f), b("own", "Element colors", true), speed("Flows / loop", -4, 4, 1), seed(),
            f("bend", "Wildness", 0f, 5f, 2.2f, TrackHint.NOISE), f("stretch", "Stretch", -1f, 1f, 0f, TrackHint.WIDTH), ang(def = 0f).copy(visible = { k -> k("stretch") != 0f }), b("base", "Colored ground", false)),
        recolor {
            val sc = max(2f, (0.012f + p("size") * 0.05f) * u); val st = i("style")
            val oa = TAU * sp * t; val ox = 0.6f * cos(oa); val oy = 0.6f * sin(oa)
            val own = p("own") > 0.5f; val pc = col("color"); val bend = p("bend"); val base = i("base") == 1; val gc = col("ground")
            val kx = 2f.pow(p("stretch")); val ta = p("angle") * PIF / 180f; val ca = cos(ta); val sa = sin(ta); val turned = kx != 1f
            PixFn { c, x0, y0 ->
                val x = if (turned) (x0 * ca + y0 * sa) * kx else x0.toFloat(); val y = if (turned) (y0 * ca - x0 * sa) / kx else y0.toFloat()
                val wx = x / sc + bend * fbm(x / (sc * 4f) + ox, y / (sc * 4f) + oy)
                val wy = y / sc + bend * fbm(x / (sc * 4f) - oy + 5f, y / (sc * 4f) + ox + 5f, 3)
                val v = (cos(TAU * wx * 0.5f) + cos(TAU * wy * 0.5f)) * 0.5f
                val pat = when (st) {
                    0 -> 1f - sm(0.12f, 0.3f, abs(v))
                    1 -> sm(0.45f, 0.6f, v)
                    else -> sm(0.55f, 0.75f, abs(sin(TAU * (v * 0.8f + fbm(wx * 0.3f, wy * 0.3f, 7)))))
                }
                mixRgb(if (base) mixRgb(c, gc, amt) else c, if (own) mix(c, 0xFF000000.toInt(), 0.65f) else pc, amt * pat)
            }
        },
        colors = listOf(col("color", "Pattern", 0xFF1A1033), col("ground", "Ground", 0xFFFFC857)),
    )
    fx(
        EffectType.WORD_FILL, "Word fill", S,
        "The element rebuilt from your words, written over and over in its colors, heavier where it is dark (Scroll: the rows slide).",
        listOf(size("Text size", 0.25f), f("weight", "Weight by darkness", 0f, 1f, 0.6f), b("own", "Element colors", true), speed("Scroll", -4, 4, 1), ang("angle", "Row angle", 0f), f("spacing", "Row spacing", 0.8f, 2f, 1.05f)),
        draw { c, p ->
            val px = layerPixels()
            val ts = max(4f, (0.02f + p("size") * 0.06f) * u)
            val word = m.text.ifBlank { "STICKER" } + " "
            p.reset(); p.isAntiAlias = true; p.textSize = ts; p.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            val adv = FloatArray(word.length); var wd = 0f
            for (k in word.indices) { adv[k] = p.measureText(word[k].toString()); wd += adv[k] }
            if (wd < 1f) return@draw false
            val own = p("own") > 0.5f; val tc = col("color"); val wt = p("weight")
            val gap = p("spacing"); val tilt = p("angle")
            // tilted rows cover a square that holds the element at any angle
            val half = if (tilt == 0f) 0f else sqrt(bounds.width() * bounds.width() + bounds.height() * bounds.height()) / 2f
            val bl = if (tilt == 0f) bounds.left else bounds.centerX() - half
            val br = if (tilt == 0f) bounds.right else bounds.centerX() + half
            val bt = if (tilt == 0f) bounds.top else bounds.centerY() - half
            val bh = if (tilt == 0f) bounds.height() else half * 2f
            val tr = Math.toRadians(tilt.toDouble()).toFloat(); val tc0 = cos(tr); val ts0 = sin(tr)
            val rows = (bh / (ts * gap)).toInt() + 1
            var drew = false
            c.save(); c.rotate(tilt, bounds.centerX(), bounds.centerY())
            for (r in 0..rows) {
                val by = bt + r * ts * gap + ts * 0.8f
                val dir = if (r % 2 == 0) 1f else -1f
                var x = bl - wd + (if (sp == 0) 0f else fr(sp * t) * wd * dir) - fr(r * 0.37f) * wd
                var k = 0
                while (x < br) {
                    val ch = word[k % word.length]; val a = adv[k % word.length]
                    if (ch != ' ') {
                        var sx = x + a * 0.5f; var sy = by - ts * 0.35f
                        if (tilt != 0f) {
                            val dx = sx - bounds.centerX(); val dy = sy - bounds.centerY()
                            sx = bounds.centerX() + dx * tc0 - dy * ts0; sy = bounds.centerY() + dx * ts0 + dy * tc0
                        }
                        val v = sample(px, sx, sy)
                        if (A(v) > 40) {
                            val dk = 1f - lum(v)
                            p.style = Paint.Style.FILL_AND_STROKE; p.strokeWidth = ts * 0.09f * dk * wt
                            p.color = withA(if (own) v else tc, (255f * (1f - wt * 0.6f * (1f - dk))).toInt())
                            c.drawText(ch.toString(), x, by, p); drew = true
                        }
                    }
                    x += a; k++
                }
            }
            c.restore()
            drew
        },
        colors = listOf(col("color", "Text", 0xFF111111)), text = "STICKER",
    )
    fx(
        EffectType.FUSE_BEADS, "Fuse beads", S,
        "Made of little plastic fuse beads in a grid, snapped to bead colors (Ironed: the beads melt together).",
        listOf(size("Bead size", 0.3f), amount("Ironed", 0.25f), b("palette", "Bead colors", true),
            b("stagger", "Staggered rows", false), b("peg", "Board in the gaps", false)),
        pass {
            val s = max(3, ((0.015f + p("size") * 0.05f) * u).toInt()); val pal = p("palette") > 0.5f; val stag = i("stagger") == 1; val peg = i("peg") == 1; val board = withA(col("board"), 255)
            val pw = 2f + amt * 5f; val ro = 0.47f + amt * 0.06f; val ri = 0.18f * (1f - amt * 0.7f)
            nativeIf(!stag && !peg, NP_FUSE_BEADS, intArrayOf(s, if (pal) 1 else 0), floatArrayOf(pw, ro, ri)) { src, dst ->
                val g = cellGrid(src, s)
                val snapped = IntArray(g.c.size) { k ->
                    val v = g.c[k]
                    if (!pal || A(v) < 128) v else {
                        var best = v; var bd = 9f
                        for (b0 in BEADS) {
                            val d = (rf(v) - rf(b0)).let { it * it } * 0.3f + (gf(v) - gf(b0)).let { it * it } * 0.59f + (bf(v) - bf(b0)).let { it * it } * 0.11f
                            if (d < bd) { bd = d; best = b0 }
                        }
                        best
                    }
                }
                for (y in 0 until h) for (x in 0 until w) {
                    val j = y / s; val x1 = if (stag && j % 2 == 1) min(w - 1, x + s / 2) else x; val i = x1 / s
                    val v = snapped.getOrElse(j * g.cw + i) { 0 }
                    if (A(v) < 128 || i >= g.cw) continue
                    val dx = (x1 + 0.5f) / s - i - 0.5f; val dy = (y + 0.5f) / s - j - 0.5f
                    val d = (abs(dx).pow(pw) + abs(dy).pow(pw)).pow(1f / pw)
                    val dr = sqrt(dx * dx + dy * dy)
                    if (d > ro || dr < ri) { if (peg) dst[y * w + x] = board; continue }
                    val q = cl((dr - ri) / (ro - ri).coerceAtLeast(1e-3f))
                    val bump = sin(PIF * q)
                    val hl = cl(bump * 0.3f + (-dx - dy) * 0.9f * bump)
                    val k = 0.78f + 0.3f * bump
                    val edge = cl((ro - d) * s + 0.5f)
                    val o = rgb((255 * edge).toInt(), rf(v) * k + hl * 0.5f, gf(v) * k + hl * 0.5f, bf(v) * k + hl * 0.5f)
                    dst[y * w + x] = if (peg) overPx(o, board) else o
                }
            }
        },
        colors = listOf(col("board", "Board", 0xFFEDE8DE)),
    )
    fx(
        EffectType.EMBROIDERY, "Embroidered patch", S,
        "Stitched like an embroidered patch: satin stitches in a few thread colors and a thick overlocked border (Sheen: light runs over the thread).",
        listOf(size("Stitch length", 0.3f), f("border", "Border width", 0f, 1f, 0.4f, TrackHint.WIDTH), ang(def = 45f), speed("Sheen", 0, 4, 1),
            f("thread", "Thread width", 0.5f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), n("colors", "Color steps", 1, 10, 4, TrackHint.PLAIN), f("spread", "Direction spread", 0f, 3.1f, 1.1f, TrackHint.ANGLE)),
        pass {
            val sw = max(1.2f, u * 0.006f) * p("thread"); val lv = i("colors").toFloat(); val spr = p("spread"); val sl = max(2f, (0.01f + p("size") * 0.04f) * u)
            val bw = (0.005f + p("border") * 0.03f) * u; val a0 = Math.toRadians(p("angle").toDouble()).toFloat()
            val bc = col("border"); val shp = sp * t
            nativeIf(lv == 4f && spr == 1.1f, NP_EMBROIDERY, intArrayOf(sp, seed, bc), floatArrayOf(sw, sl, bw, a0, shp, rad, orgX.toFloat(), orgY.toFloat())) { src, dst ->
                val d = Px.distance(src, w, h, cap = bw + 3f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; if (A(s) == 0) continue
                    val px = x - orgX; val py = y - orgY
                    if (d[i] < bw) {
                        val st = fr((px + py) / (sw * 1.4f))
                        val k = 0.65f + 0.4f * sin(PIF * st)
                        dst[i] = rgb(A(s), rf(bc) * k + 0.04f, gf(bc) * k + 0.04f, bf(bc) * k + 0.04f)
                        continue
                    }
                    val qr = (rf(s) * lv + 0.5f).toInt(); val qg = (gf(s) * lv + 0.5f).toInt(); val qb = (bf(s) * lv + 0.5f).toInt()
                    val rid = qr * 25 + qg * 5 + qb
                    val a = a0 + (hash(rid, 0, 3) - 0.5f) * spr; val ca = cos(a); val sa = sin(a)
                    val across = (px * -sa + py * ca) / sw; val row = floor(across)
                    val along = (px * ca + py * sa) / sl + hash(row.toInt(), rid, 5)
                    var k = 0.72f + 0.3f * sin(PIF * fr(across))
                    if (fr(along) > 0.93f) k *= 0.7f
                    val shv = if (sp == 0) 0f else exp(-((fr((px * ca + py * sa) / (rad * 2.5f) - shp) - 0.5f) * 5f).let { it * it }) * 0.22f
                    dst[i] = rgb(A(s), qr / lv * k + shv, qg / lv * k + shv, qb / lv * k + shv)
                }
            }
        },
        colors = listOf(col("border", "Border thread", 0xFF22305A)),
    )
    fx(
        EffectType.STENCIL_SPRAY, "Stencil graffiti", S,
        "Sprayed through a cut stencil: hard paint edges, a halo of overspray and drips running down (Drips: they run and dry).",
        listOf(
            f("level", "Cut level", 0f, 1f, 0.5f), f("spray", "Overspray", 0f, 1f, 0.5f, TrackHint.WIDTH), f("drips", "Drips", 0f, 1f, 0.5f),
            b("two", "Second color", true), speed("Drips run", 0, 4, 1), seed(),
            b("invert", "Paint the light parts", false), f("dripW", "Drip width", 0.5f, 4f, 1f, TrackHint.WIDTH, "×%.2f").copy(visible = { k -> k("drips") > 0f })),
        pass {
            val lv = p("level"); val sr = (0.004f + p("spray") * 0.03f) * u; val dr = p("drips")
            val c1 = col("paint"); val c2 = col("paint2"); val two = p("two") > 0.5f
            val dw = max(2, (u * 0.012f * p("dripW")).toInt()); val inv = i("invert") == 1; val dmax = (0.05f + dr * 0.25f) * u
            val grow = if (sp == 0) 1f else 0.25f + 0.75f * (0.5f - 0.5f * cos(TAU * n * t))
            nativeIf(!inv, NP_STENCIL_SPRAY, intArrayOf(c1, c2, if (two) 1 else 0, dw, seed), floatArrayOf(lv, sr, dr, dmax, grow)) { src, dst ->
                val ink = IntArray(src.size) { i ->
                    val s = src[i]
                    if (A(s) < 128) 0 else { val l = if (inv) 1f - lum(s) else lum(s); if (l < lv) 1 else if (two && l < lv + 0.25f) 2 else 0 }
                }
                val mask = IntArray(src.size) { i -> if (ink[i] != 0) -0x1000000 else 0 }
                val dOut = Px.distance(mask, w, h, outside = true, cap = sr + 2f)
                for (x in 0 until w) {
                    val gi = x / dw; val on = hash(gi, 0, 17) < dr * 0.35f
                    val loc = (x % dw) / dw.toFloat(); val wd = 0.5f - abs(loc - 0.5f)
                    var last = -1; var lastC = 0
                    for (y in 0 until h) {
                        val i = y * w + x
                        val k = ink[i]
                        if (k != 0) {
                            last = y; lastC = k
                            val gr = 0.85f + 0.15f * hash(x, y, 3)
                            dst[i] = withA(if (k == 1) c1 else c2, (255 * gr).toInt())
                            continue
                        }
                        if (on && last >= 0 && wd > 0.2f) {
                            val ln = dmax * (0.3f + 0.7f * hash(gi, 1, 19)) * grow
                            val dd = y - last
                            if (dd < ln * (wd * 2f)) { dst[i] = if (lastC == 1) c1 else c2; continue }
                        }
                        if (dOut[i] < sr) {
                            val pr = (1f - dOut[i] / sr).let { it * it } * 0.55f
                            if (hash(x, y, 7) < pr) dst[i] = withA(c1, 200)
                        }
                    }
                }
            }
        },
        colors = listOf(col("paint", "Paint", 0xFF111111), col("paint2", "Second paint", 0xFFE8344E)), clip = false,
    )
    fx(
        EffectType.PAPER_LAYERS, "Paper layers", S,
        "Cut from stacked sheets of paper, one per shade, each casting a soft shadow on the one below (Tilts: the light swings).",
        listOf(n("layers", "Layers", 2, 8, 5, TrackHint.PLAIN), f("depth", "Shadow depth", 0f, 1f, 0.5f, TrackHint.WIDTH), ang(def = 135f), speed("Tilts", 0, 4, 1),
            b("own", "Own paper colors", false), f("shade", "Shadow strength", 0f, 1f, 0.4f, TrackHint.OPACITY)),
        pass {
            val nl = i("layers")
            val a = Math.toRadians((p("angle") + (if (sp == 0) 0f else 25f * osc(sp))).toDouble()).toFloat()
            val dp = (0.003f + p("depth") * 0.012f) * u
            val own = i("own") == 1; val lo = col("low"); val hi = col("high"); val shK = p("shade")
            val sx = -cos(a) * dp; val sy = -sin(a) * dp
            nativeIf(!own && shK == 0.4f, NP_PAPER_LAYERS, intArrayOf(nl, max(1, (u * 0.005f).toInt()), seed), floatArrayOf(sx, sy)) { src, dst ->
                val lm = Px.blur(FloatArray(src.size) { i -> lum(src[i]) }, w, h, max(1, (u * 0.005f).toInt()))
                val lvl = IntArray(src.size) { i -> if (A(src[i]) < 100) -1 else (lm[i] * nl).toInt().coerceIn(0, nl - 1) }
                val sr = FloatArray(nl); val sg = FloatArray(nl); val sb = FloatArray(nl); val cnt = FloatArray(nl)
                for (i in src.indices) { val l = lvl[i]; if (l < 0) continue; val s = src[i]; sr[l] += rf(s); sg[l] += gf(s); sb[l] += bf(s); cnt[l] += 1f }
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val l = lvl[i]; if (l < 0) continue
                    var sh = 0f
                    for (k in 1..3) {
                        val xx = (x + sx * k).toInt(); val yy = (y + sy * k).toInt()
                        if (xx in 0 until w && yy in 0 until h && lvl[yy * w + xx] > l) sh += 1f
                    }
                    val n0 = cnt[l].coerceAtLeast(1f)
                    val k = (1f - sh / 3f * shK) * (0.97f + 0.06f * hash(x, y, 2))
                    if (own) { val pc = mix(lo, hi, l / (nl - 1f)); dst[i] = rgb(A(src[i]), rf(pc) * k, gf(pc) * k, bf(pc) * k); continue }
                    dst[i] = rgb(A(src[i]), sr[l] / n0 * k, sg[l] / n0 * k, sb[l] / n0 * k)
                }
            }
        },
        colors = listOf(col("low", "Lowest sheet", 0xFF1E3A5F), col("high", "Top sheet", 0xFFFFE9C7)),
    )

    // ---- materials -------------------------------------------------------------------------------------
    fx(
        EffectType.SEQUIN_FLIP, "Sequin flip", M,
        "Covered in two-sided sequins; a wave brushes over them and flips them to the other color, then back.",
        listOf(size("Sequin size", 0.3f), ang(def = 0f), speed("Flips / loop", 0, 6, 1), ch("shape", "Sequins", 0, "Round", "Square", "Diamond")),
        recolor {
            val s = max(3f, (0.012f + p("size") * 0.04f) * u); val rs = s * 0.87f
            val a = Math.toRadians(p("angle").toDouble()).toFloat(); val ca = cos(a); val sa = sin(a)
            val other = col("color"); val tq = sp * t; val shape = i("shape")
            PixFn { c, x, y ->
                val j = floor(y / rs).toInt(); val xo = if (j and 1 == 1) s * 0.5f else 0f
                val i = floor((x - xo) / s).toInt()
                val scx = (i + 0.5f) * s + xo; val scy = (j + 0.5f) * rs
                val proj = ((scx - cx) * ca + (scy - cy) * sa) / (rad * 2f)
                val wv = if (sp == 0) 1f else sin(TAU * (tq - proj * 0.5f))
                val sq = cl(abs(wv) * 3f).coerceAtLeast(0.15f)
                val dx = x + 0.5f - scx; val dy = (y + 0.5f - scy) / sq
                val rr = s * 0.56f
                val out = when (shape) {
                    1 -> max(abs(dx), abs(dy)) > s * 0.45f
                    2 -> abs(dx) + abs(dy) > s * 0.66f
                    else -> dx * dx + dy * dy > rr * rr
                }
                if (out) return@PixFn rgb(A(c), rf(c) * 0.4f, gf(c) * 0.4f, bf(c) * 0.4f)
                val face = if (wv >= 0f) sat(c, 1.25f) else other
                val gl = 0.8f + 0.4f * hash(i, j, 3)
                val tw = (0.5f + 0.5f * cos(TAU * (2f * t + hash(i, j, 5)))).pow(24f)
                val hl = cl(1f - sqrt((dx + rr * 0.35f).let { it * it } + (dy + rr * 0.35f).let { it * it }) / (rr * 0.5f)) * tw
                rgb(A(c), rf(face) * gl * sq + hl, gf(face) * gl * sq + hl, bf(face) * gl * sq + hl)
            }
        },
        colors = listOf(col("color", "Other side", 0xFFFFD23F)),
    )
    fx(
        EffectType.CRAQUELURE, "Craquelure", M,
        "Old varnished paint, yellowed and cracked into a fine web, like an aged oil painting.",
        listOf(size("Crack size", 0.35f), amount("Age", 0.6f), seed(),
            f("width", "Crack width", 0.3f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), f("fine", "Fine cracks", 0f, 1f, 0.55f, TrackHint.OPACITY)),
        recolor {
            val sc = max(3f, (0.02f + p("size") * 0.1f) * u); val cc = col("color"); val vn = col("varnish"); val cw = p("width"); val fine = p("fine")
            PixFn { c, x, y ->
                val jx = x + (noise(x / sc, y / sc, 4) - 0.5f) * sc * 0.6f; val jy = y + (noise(x / sc, y / sc, 8) - 0.5f) * sc * 0.6f
                val v1 = vor(jx, jy, sc); val e1 = 1f - sm(0f, 0.05f * cw, v1[1]); val id = v1[2]
                val e2 = 1f - sm(0f, 0.04f * cw, vor(jx, jy, sc * 0.45f, 5)[1])
                val crack = max(e1, e2 * fine)
                val base = mixRgb(c, vn, amt * 0.35f)
                val k = 0.94f + 0.1f * id
                mixRgb(rgb(A(c), rf(base) * k, gf(base) * k, bf(base) * k), cc, crack * (0.4f + 0.6f * amt))
            }
        },
        colors = listOf(col("color", "Cracks", 0xFF2A1E12), col("varnish", "Varnish", 0xFFC8A04A)),
    )
    fx(
        EffectType.SHRINK_WRAP, "Shrink wrap", M,
        "Sealed in crinkly clear plastic film, with highlights sliding over its creases (Passes: the light moves over).",
        listOf(f("margin", "Film margin", 0f, 1f, 0.3f, TrackHint.WIDTH), size("Crinkle size", 0.4f), amount("Shine", 0.7f), speed("Passes / loop", 0, 6, 1), seed(),
            f("crease", "Creases", 0f, 1f, 0.25f, TrackHint.OPACITY), n("haze", "Film shows", 0, 200, 46, TrackHint.OPACITY)),
        pass {
            val mg = (0.005f + p("margin") * 0.04f) * u; val sc = max(3f, (0.03f + p("size") * 0.12f) * u)
            val cr = p("crease"); val hz = i("haze"); val film0 = col("film")
            val la = TAU * (if (sp == 0) 0.125f else sp * t); val lx = cos(la); val ly = sin(la)
            nativeIf(cr == 0.25f && hz == 46 && film0 == 0xFFF0F6FF.toInt(), NP_SHRINK_WRAP, intArrayOf(seed), floatArrayOf(mg, sc, lx, ly, amt, orgX.toFloat(), orgY.toFloat())) { src, dst ->
                val dOut = Px.distance(src, w, h, outside = true, cap = mg + 2f)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    val film = if (A(s) > 0) 1f else cl(mg - dOut[i] + 0.5f)
                    if (film <= 0f) continue
                    val v = vor((x - orgX).toFloat(), (y - orgY).toFloat(), sc); val fa = TAU * v[2]; val ed = v[1]
                    val spec = cl(cos(fa) * lx + sin(fa) * ly).pow(14f) * amt
                    val crease = (1f - sm(0f, 0.06f, ed)) * cr
                    val gl = cl(spec + crease)
                    val base = if (A(s) > 0) s else withA(film0, (hz * film).toInt())
                    dst[i] = overPx(withA(-1, (gl * 230f * film).toInt()), base)
                }
            }
        },
        clip = false,
        colors = listOf(col("film", "Film", 0xFFF0F6FF)),
    )

    // ---- light -----------------------------------------------------------------------------------------
    fx(
        EffectType.GLOW_IN_DARK, "Glow in the dark", L,
        "The lights go out and the bright parts glow green, fading slowly until the lights come back on.",
        listOf(amount("Glow", 0.8f), f("dark", "Darkness", 0f, 1f, 0.85f), speed("Light cycles", 1, 6, 1),
            ch("glows", "What glows", 0, "Bright parts", "Dark parts", "Everything"), f("fade", "Glow fades", 0f, 6f, 1.8f, TrackHint.SOFTNESS)),
        recolor {
            val q = fr(n * t)
            val light = when { q < 0.4f -> 1f; q < 0.48f -> 1f - sm(0.4f, 0.48f, q); q < 0.94f -> 0f; else -> sm(0.94f, 1f, q) }
            val glow = if (q < 0.44f) 0f else exp(-cl((q - 0.44f) / 0.5f) * p("fade")) * (1f - light)
            val gc = col("color"); val which = i("glows"); val dk = p("dark") * (1f - light)
            PixFn { c, _, _ ->
                val g = glow * amt * 1.5f * (0.25f + 0.75f * (when (which) { 1 -> cl(1f - lum(c)); 2 -> 1f; else -> lum(c) }).pow(1.3f))
                rgb(
                    A(c),
                    rf(c) * (1f - dk) * 0.95f + rf(gc) * g,
                    gf(c) * (1f - dk) * 0.97f + gf(gc) * g,
                    bf(c) * (1f - dk * 0.85f) + bf(gc) * g,
                )
            }
        },
        colors = listOf(col("color", "Glow", 0xFF7CFF6B)),
    )
    fx(
        EffectType.RELIGHT, "Relight", L,
        "Lit as a rounded 3D shape by a colored lamp that circles around it (Orbits: how often the lamp goes round).",
        listOf(
            f("bevel", "Roundness", 0f, 1f, 0.5f, TrackHint.WIDTH), amount("Light", 0.8f), f("ambient", "Ambient", 0f, 1f, 0.35f),
            f("shine", "Shine", 0f, 1f, 0.5f), ang(def = -45f), speed("Orbits / loop", -4, 4, 1),
            f("height", "Lamp height", 0.1f, 0.95f, 0.55f, TrackHint.HEIGHT), b("two", "Second lamp opposite", false)),
        pass {
            val bv = (0.02f + p("bevel") * 0.12f) * u; val deg = p("angle") + 360f * sp * t
            val amb = p("ambient"); val sh = p("shine"); val lc = col("color"); val el = p("height"); val two = i("two") == 1; val lc2 = col("color2")
            nativeIf(el == 0.55f && !two, NP_RELIGHT, intArrayOf(lc), floatArrayOf(bv, deg, amb, sh, amt)) { src, dst ->
                val hg = heightOf(src, bv)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; if (A(s) == 0) continue
                    val nv = normal(hg, x, y, bv * 0.7f)
                    val di = diffuse(nv, deg, el) * amt
                    val spv = specular(nv, deg, 10f + sh * 40f, el) * sh * amt
                    if (two) {
                        val d2 = diffuse(nv, deg + 180f, el) * amt; val s2 = specular(nv, deg + 180f, 10f + sh * 40f, el) * sh * amt
                        dst[i] = rgb(
                            A(s),
                            rf(s) * (amb + (di * rf(lc) + d2 * rf(lc2)) * 1.2f) + spv * rf(lc) + s2 * rf(lc2),
                            gf(s) * (amb + (di * gf(lc) + d2 * gf(lc2)) * 1.2f) + spv * gf(lc) + s2 * gf(lc2),
                            bf(s) * (amb + (di * bf(lc) + d2 * bf(lc2)) * 1.2f) + spv * bf(lc) + s2 * bf(lc2),
                        )
                        continue
                    }
                    dst[i] = rgb(
                        A(s),
                        rf(s) * (amb + di * rf(lc) * 1.2f) + spv * rf(lc),
                        gf(s) * (amb + di * gf(lc) * 1.2f) + spv * gf(lc),
                        bf(s) * (amb + di * bf(lc) * 1.2f) + spv * bf(lc),
                    )
                }
            }
        },
        colors = listOf(col("color", "Lamp", 0xFFFFE9C4), col("color2", "Second lamp", 0xFF5A8CFF)),
    )
    fx(
        EffectType.SILHOUETTE, "Backlit silhouette", L,
        "A dark silhouette against a low sun, with a thin bright rim where the light catches the edge (Swings: the sun moves a little).",
        listOf(f("rim", "Rim width", 0f, 1f, 0.4f, TrackHint.WIDTH), ang(def = -60f), b("sun", "Sun behind", true), speed("Swings", 0, 4, 0),
            b("all", "Rim all around", false), f("sunSize", "Sun size", 0.2f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f").copy(visible = { k -> k("sun") > 0f }), f("away", "Sun distance", 0f, 1.5f, 0.25f, TrackHint.WIDTH).copy(visible = { k -> k("sun") > 0f })),
        pass {
            val rw = (0.004f + p("rim") * 0.025f) * u
            val a = Math.toRadians((p("angle") + (if (sp == 0) 0f else 25f * osc(sp))).toDouble()).toFloat()
            val lx = cos(a); val ly = sin(a)
            val shc = col("shadow"); val rc = col("rim"); val s1 = col("sky"); val sun = p("sun") > 0.5f
            val all = i("all") == 1; val away = p("away")
            val scx = cx + lx * rad * away; val scy = cy + ly * rad * away; val sr = rad * 1.2f * p("sunSize")
            nativeIf(!all, NP_SILHOUETTE, intArrayOf(shc, rc, s1, if (sun) 1 else 0), floatArrayOf(rw, lx, ly, scx, scy, sr)) { src, dst ->
                val al = alphas(src)
                val d = Px.distance(src, w, h, cap = rw + 2f)
                val b = Px.blur(al, w, h, 2)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]
                    var out = 0
                    if (A(s) > 0) {
                        val gx = b[y * w + min(w - 1, x + 1)] - b[y * w + max(0, x - 1)]
                        val gy = b[min(h - 1, y + 1) * w + x] - b[max(0, y - 1) * w + x]
                        val gl = sqrt(gx * gx + gy * gy).coerceAtLeast(1e-5f)
                        val facing = if (all) 1f else cl((-gx * lx - gy * ly) / gl)
                        val rim = (1f - cl(d[i] / rw)).pow(1.5f) * facing
                        out = withA(mix(shc, rc, rim), A(s))
                    }
                    if (sun) {
                        val dd = sqrt((x - scx) * (x - scx) + (y - scy) * (y - scy)) / sr
                        if (dd < 1f) {
                            val gcol = mix(-1, s1, sm(0f, 0.45f, dd))
                            out = overPx(out, withA(gcol, (255 * (1f - sm(0.55f, 1f, dd)) * 0.95f).toInt()))
                        }
                    }
                    dst[i] = out
                }
            }
        },
        colors = listOf(col("shadow", "Silhouette", 0xFF120A1A), col("rim", "Rim light", 0xFFFFC46B), col("sky", "Sun glow", 0xFFFF7A3D)), clip = false,
    )
}
