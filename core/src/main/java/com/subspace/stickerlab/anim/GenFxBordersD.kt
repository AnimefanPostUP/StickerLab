package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.SweepGradient
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Border effects, part D: patterns and ornaments. Every effect is a band (a rounded-rectangle ring)
 * just inside the frame that is filled with a tile repeated around its perimeter. The tile count is
 * a whole number (and a multiple of the pattern's period), so there is no seam; marching moves the
 * pattern by whole periods per loop. Canvas drawing only (hardware accelerated).
 */

/** The rounded rectangle walked clockwise by arc length (position and unit tangent); the inward normal is (-ty, tx). */
private class PtPer(val x0: Float, val y0: Float, val x1: Float, val y1: Float, r0: Float) {
    val r = r0.coerceIn(0f, max(0f, min(x1 - x0, y1 - y0) / 2f))
    private val sw = x1 - x0 - 2f * r
    private val sh = y1 - y0 - 2f * r
    private val arc = PIF * r / 2f
    val len = 2f * sw + 2f * sh + 4f * arc

    fun at(s0: Float, o: FloatArray) {
        var s = s0 % len
        if (s < 0f) s += len
        for (k in 0 until 8) {
            val straight = k % 2 == 0
            val l = if (straight) (if (k % 4 == 0) sw else sh) else arc
            if (s < l || k == 7) {
                if (straight) {
                    when (k) {
                        0 -> { o[0] = x0 + r + s; o[1] = y0; o[2] = 1f; o[3] = 0f }
                        2 -> { o[0] = x1; o[1] = y0 + r + s; o[2] = 0f; o[3] = 1f }
                        4 -> { o[0] = x1 - r - s; o[1] = y1; o[2] = -1f; o[3] = 0f }
                        else -> { o[0] = x0; o[1] = y1 - r - s; o[2] = 0f; o[3] = -1f }
                    }
                } else {
                    val rr = max(r, 0.0001f)
                    val a = s / rr
                    val a0: Float
                    val cx: Float
                    val cy: Float
                    when (k) {
                        1 -> { cx = x1 - r; cy = y0 + r; a0 = -PIF / 2f }
                        3 -> { cx = x1 - r; cy = y1 - r; a0 = 0f }
                        5 -> { cx = x0 + r; cy = y1 - r; a0 = PIF / 2f }
                        else -> { cx = x0 + r; cy = y0 + r; a0 = PIF }
                    }
                    val an = a0 + a
                    o[0] = cx + r * cos(an); o[1] = cy + r * sin(an); o[2] = -sin(an); o[3] = cos(an)
                }
                return
            }
            s -= l
        }
    }
}

/**
 * What a tile sees. Local coordinates: x along the band (tile spans -hd..hd), y across it (-hw outer edge,
 * +hw inner edge, the picture is toward +y), 0,0 = tile center on the band's middle line.
 */
private class PtC(val d: Float, val bw: Float, val c1: Int, val c2: Int, val v: Float, val slots: Int) {
    val hd = d / 2f
    val hw = bw / 2f
    /** Extended half width (to fill the wedges at outer corners) and half length with a little overlap. */
    val ex = bw * 0.95f
    val hx = hd + 0.8f
    var q = 0
    var pass = 0
    val path = Path()
    val path2 = Path()
    val path3 = Path()
    val path4 = Path()
    fun wrap(k: Int): Int = ((k % slots) + slots) % slots
}

private class PtSpec(
    val aspect: Float,
    val period: Int = 1,
    val scalable: Boolean = true,
    val passes: Int = 1,
    val layer: Boolean = false,
    val bg: (Gx.(Int, Int) -> Int)? = null,
    val tile: (Gx.(Canvas, Paint, PtC) -> Unit)? = null,
    val custom: (Gx.(Canvas, Paint, PtC, RectF, Float) -> Unit)? = null,
    /** Looks different turned over (inner side out), so it takes the "Flip" setting. */
    val flips: Boolean = true,
)

private fun Path.ptPoly(shut: Boolean, vararg v: Float) {
    moveTo(v[0], v[1])
    var j = 2
    while (j + 1 < v.size) { lineTo(v[j], v[j + 1]); j += 2 }
    if (shut) close()
}

private fun Path.ptDiamond(cx: Float, cy: Float, rx: Float, ry: Float) {
    moveTo(cx, cy - ry); lineTo(cx + rx, cy); lineTo(cx, cy + ry); lineTo(cx - rx, cy); close()
}

private fun Path.ptSpiral(cx: Float, cy: Float, r0: Float, a0: Float, turns: Float) {
    val steps = 24
    for (j in 0..steps) {
        val f = j / steps.toFloat()
        val a = a0 + f * turns * TAU
        val r = r0 * (1f - 0.88f * f)
        val x = cx + r * cos(a)
        val y = cy + r * sin(a)
        if (j == 0) moveTo(x, y) else lineTo(x, y)
    }
}

private fun Gx.ptBox(c: Canvas, p: Paint, col: Int, x0: Float, y0: Float, x1: Float, y1: Float) {
    fill(p, col); c.drawRect(x0, y0, x1, y1, p)
}

/** Draws the element, then the band of spec [s] over it. */
private fun Gx.ptBand(c: Canvas, p: Paint, s: PtSpec) {
    val fr0 = frame
    val minD = min(fr0.width(), fr0.height())
    val bw = (0.02f + p("size") * 0.14f) * u
    val ins = (0.004f + p("inset") * 0.08f) * u
    val outer = RectF(fr0.left + ins, fr0.top + ins, fr0.right - ins, fr0.bottom - ins)
    if (minD < 8f || outer.width() < bw * 3f || outer.height() < bw * 3f) { drawElement(c, null, 0f); return }
    val ro = min(max(p("round") * 0.25f * minD, bw * 0.5f), min(outer.width(), outer.height()) / 2f)
    val half = bw / 2f
    val per = PtPer(outer.left + half, outer.top + half, outer.right - half, outer.bottom - half, ro - half)
    val c1 = col("main")
    val c2 = col("accent")

    val wanted = bw * s.aspect * (if (s.scalable) 0.6f + p("scale") * 0.8f else 1f)
    val per0 = max(1, s.period)
    var slots = (per.len / (wanted * per0)).roundToInt().coerceAtLeast(1) * per0
    val maxSlots = 150
    if (slots > maxSlots) slots = max(1, maxSlots / per0) * per0
    if (slots < 2 * per0) slots = 2 * per0
    val d = per.len / slots
    val march = i("motion") == 1
    val shift = when {
        !march -> 0f
        s.period == 0 -> sp.toFloat() * slots * t
        else -> sp.toFloat() * per0 * max(1, slots / (per0 * 6)) * t
    }

    val n0 = content(c, outer, ro)
    try {
        val ring = Path()
        ring.fillType = Path.FillType.EVEN_ODD
        ring.addRoundRect(outer, ro, ro, Path.Direction.CW)
        val rin = max(0f, ro - bw)
        ring.addRoundRect(RectF(outer.left + bw, outer.top + bw, outer.right - bw, outer.bottom - bw), rin, rin, Path.Direction.CW)
        val sv = c.save()
        c.clipPath(ring)
        onSides(c, i("sides")) {
        val bgf = s.bg
        if (bgf != null) {
            val bc = bgf.invoke(this, c1, c2)
            if (A(bc) > 0) { fill(p, bc); c.drawPath(ring, p) }
        }
        val k = PtC(d, bw, c1, c2, p("var"), slots)
        val lay = if (s.layer) c.saveLayer(null, null) else -1
        val cu = s.custom
        val tl = s.tile
        if (cu != null) {
            cu.invoke(this, c, p, k, outer, ro)
        } else if (tl != null) {
            val flip = s.flips && p("flip") >= 0.5f
            val o = FloatArray(4)
            for (ps in 0 until s.passes) {
                for (q in 0 until slots) {
                    per.at((q + 0.5f + shift) * d, o)
                    k.q = q
                    k.pass = ps
                    val sv2 = c.save()
                    c.translate(o[0], o[1])
                    c.rotate(Math.toDegrees(atan2(o[3], o[2]).toDouble()).toFloat())
                    if (flip) c.scale(1f, -1f)
                    tl.invoke(this, c, p, k)
                    c.restoreToCount(sv2)
                }
            }
        }
        if (lay >= 0) c.restoreToCount(lay)
        if (i("motion") == 2) {
            // a soft light running around the band, [speed] laps per loop
            val sh = SweepGradient(
                outer.centerX(), outer.centerY(), intArrayOf(0, 0, 0x99FFFFFF.toInt(), 0, 0, 0x55FFFFFF, 0, 0),
                floatArrayOf(0f, 0.12f, 0.25f, 0.38f, 0.62f, 0.75f, 0.88f, 1f),
            )
            sh.setLocalMatrix(Matrix().apply { setRotate(360f * sp * t, outer.centerX(), outer.centerY()) })
            fill(p, -1); p.shader = sh
            c.drawPath(ring, p)
        }
        val trim = p("trim")
        if (trim > 0f) {
            val wd = bw * 0.3f * trim
            for ((colr, k2) in arrayOf(c2 to 1f, c1 to 0.45f)) {
                // half of each line is clipped away by the ring
                stroke(p, colr, wd * 2f * k2)
                c.drawRoundRect(outer, ro, ro, p)
                stroke(p, colr, wd * 2f * k2)
                c.drawRoundRect(outer.left + bw, outer.top + bw, outer.right - bw, outer.bottom - bw, rin, rin, p)
            }
        }
        }
        c.restoreToCount(sv)
    } finally {
        endBlend(c, n0)
    }
}

private fun GenReg.ptV(label: String, def: Float = 0.5f): List<ParamSpec> = listOf(f("var", label, 0f, 1f, def))

private fun GenReg.ptFx(key: String, desc: String, s: PtSpec, extra: List<ParamSpec>) {
    val head = ArrayList<ParamSpec>()
    head += size("Band width", 0.4f)
    if (s.scalable) head += f("scale", "Pattern scale", 0f, 1f, 0.5f, TrackHint.WIDTH)
    head += extra
    head += f("inset", "Distance from edge", 0f, 1f, 0.1f, TrackHint.WIDTH)
    head += f("round", "Corners", 0f, 1f, 0.3f, TrackHint.WIDTH)
    head += ch("motion", "Motion", 0, "Still", "March", "Shine")
    head += edgeSides()
    head += f("trim", "Edge lines", 0f, 1f, 0f, TrackHint.WIDTH)
    if (s.flips && s.tile != null) head += b("flip", "Flip over", false)
    head += n("speed", "Speed", -8, 8, 1)
    head += b("cut", "Cut off outside", true)
    bfx(key, desc, head, draw { c, p -> ptBand(c, p, s); true })
}

fun GenReg.borderFxD() {
    val black = -16777216
    val white = -1

    ptFx(
        "PAT_GREEK", "Greek key (meander) band: a continuous key line over a dark ground. Motion March runs it around.",
        PtSpec(
            aspect = 1.07f, scalable = false, bg = { _, b -> b },
            tile = { c, p, k ->
                val gx = k.d / 6f
                val gy = k.bw / 5.6f
                val lw = gy * (0.4f + k.v * 0.5f)
                val pts = when (i("style")) {
                    1 -> floatArrayOf(0f, 5f, 0f, 0f, 3f, 0f, 3f, 5f, 6f, 5f)
                    2 -> floatArrayOf(0f, 5f, 1.5f, 5f, 1.5f, 2.5f, 3f, 2.5f, 3f, 0f, 4.5f, 0f, 4.5f, 2.5f, 6f, 2.5f, 6f, 5f)
                    else -> floatArrayOf(6f, 5f, 0f, 5f, 0f, 0f, 5f, 0f, 5f, 4f, 2f, 4f, 2f, 2f, 3f, 2f)
                }
                val ph = k.path; ph.reset()
                var j = 0
                while (j < pts.size) {
                    val x = (pts[j] - 3f) * gx
                    val y = (pts[j + 1] - 2.5f) * gy
                    if (j == 0) ph.moveTo(x, y) else ph.lineTo(x, y)
                    j += 2
                }
                stroke(p, k.c1, lw)
                p.strokeJoin = Paint.Join.MITER
                p.strokeCap = Paint.Cap.SQUARE
                c.drawPath(ph, p)
            },
        ),
        listOf(ch("style", "Key shape", 0, "Meander", "Battlement", "Steps")) + ptV("Line thickness"),
    )

    ptFx(
        "PAT_TARTAN", "Tartan band: crossing stripes of the two colors, a dark thread and a white thread.",
        PtSpec(
            aspect = 1.3f, bg = { a, _ -> a },
            tile = { c, p, k ->
                val g = 0.7f + k.v * 0.6f
                val green = fade(k.c2, 0.75f)
                val blk = fade(black, 0.5f)
                val wht = fade(white, 0.85f)
                val sett = i("sett")
                val a = when (sett) {
                    1 -> floatArrayOf(0.08f, 0.56f)
                    2 -> floatArrayOf(0.02f, 0.22f, 0.34f, 0.52f, 0.66f, 0.80f, 0.92f)
                    else -> floatArrayOf(0.04f, 0.36f, 0.60f, 0.47f, 0.88f)
                }
                val wd = when (sett) {
                    1 -> floatArrayOf(0.34f * g, 0.08f)
                    2 -> floatArrayOf(0.14f * g, 0.03f, 0.1f * g, 0.02f, 0.08f * g, 0.02f, 0.05f)
                    else -> floatArrayOf(0.26f * g, 0.04f, 0.14f * g, 0.016f, 0.02f)
                }
                val cl = when (sett) {
                    1 -> intArrayOf(green, wht)
                    2 -> intArrayOf(green, wht, blk, wht, green, blk, wht)
                    else -> intArrayOf(green, blk, green, wht, wht)
                }
                val e = k.hd + 0.25f
                for (j in a.indices) ptBox(c, p, cl[j], -k.hd + a[j] * k.d, -k.ex, -k.hd + (a[j] + wd[j]) * k.d, k.ex)
                for (j in a.indices) ptBox(c, p, cl[j], -e, -k.hw + a[j] * k.bw, e, -k.hw + (a[j] + wd[j]) * k.bw)
            },
        ),
        listOf(ch("sett", "Sett", 0, "Classic", "Simple", "Busy")) + ptV("Stripe mix"),
    )

    ptFx(
        "PAT_HOUNDS", "Houndstooth band: dark checks with pointed teeth on a light ground.",
        PtSpec(
            aspect = 0.6f, bg = { _, b -> b },
            tile = { c, p, k ->
                val s = k.hd
                val tt = s * (0.55f + 0.45f * k.v)
                val ph = k.path; ph.reset()
                val rows = ceil(k.bw / s).toInt() + 2
                val y0 = -k.hw - s
                for (j in 0 until rows) {
                    val y = y0 + j * s
                    for (a in 0..1) {
                        val x = -k.hd + a * s
                        val kind = i("shape")
                        if ((a + j) % 2 == 0) {
                            ph.addRect(x - 0.4f, y, x + s + 0.4f, y + s, Path.Direction.CW)
                        } else if (kind == 0) {
                            ph.ptPoly(true, x + s + 0.4f, y + s - tt, x + s + 0.4f, y + s, x + s - tt, y + s)
                        } else if (kind == 2) {
                            // small diamonds in the light checks
                            val r = tt * 0.42f
                            ph.ptDiamond(x + s / 2f, y + s / 2f, r, r)
                        }
                    }
                }
                fill(p, k.c1); c.drawPath(ph, p)
            },
        ),
        listOf(ch("shape", "Check shape", 0, "Houndstooth", "Checkerboard", "Diamond check")) + ptV("Tooth size"),
    )

    ptFx(
        "PAT_ARGYLE", "Argyle band: big diamonds with a diamond row between them and thin diagonal threads.",
        PtSpec(
            aspect = 1.0f, bg = { a, _ -> a },
            tile = { c, p, k ->
                val alt = mix(k.c1, black, 0.35f)
                val ph = k.path; ph.reset()
                ph.ptDiamond(-k.hd, -k.hw, k.hd, k.hw)
                ph.ptDiamond(-k.hd, k.hw, k.hd, k.hw)
                fill(p, alt); c.drawPath(ph, p)
                ph.reset(); ph.ptDiamond(0f, 0f, k.hd, k.hw)
                fill(p, k.c2); c.drawPath(ph, p)
                val p2 = k.path2; p2.reset()
                p2.moveTo(-k.hd, -k.hw); p2.lineTo(k.hd, k.hw)
                p2.moveTo(-k.hd, k.hw); p2.lineTo(k.hd, -k.hw)
                stroke(p, mix(k.c2, white, 0.55f), max(1f, k.bw * (0.012f + k.v * 0.03f)))
                p.strokeCap = Paint.Cap.BUTT
                val stitch = i("threads")
                if (stitch == 1) p.pathEffect = DashPathEffect(floatArrayOf(k.bw * 0.09f, k.bw * 0.07f), 0f)
                if (stitch != 2) c.drawPath(p2, p)
                p.pathEffect = null
            },
            flips = false,
        ),
        listOf(ch("threads", "Threads", 0, "Solid", "Stitched", "None")) + ptV("Thread width"),
    )

    ptFx(
        "PAT_POLKA", "Polka dot band: big dots in two offset rows.",
        PtSpec(
            aspect = 0.9f, bg = { _, b -> b },
            tile = { c, p, k ->
                val r = k.bw * (0.12f + k.v * 0.12f)
                val yo = k.bw * 0.21f
                val shape = i("shape")
                val ph = k.path
                fun dot(x: Float, y: Float, rr: Float) {
                    when (shape) {
                        1 -> { heart(ph, x, y, rr); c.drawPath(ph, p) }
                        2 -> { star(ph, x, y, rr * 1.2f, 5, 0.45f); c.drawPath(ph, p) }
                        3 -> c.drawRect(x - rr * 0.82f, y - rr * 0.82f, x + rr * 0.82f, y + rr * 0.82f, p)
                        4 -> { ph.reset(); ph.ptDiamond(x, y, rr * 1.15f, rr * 1.15f); c.drawPath(ph, p) }
                        5 -> { p.style = Paint.Style.STROKE; p.strokeWidth = rr * 0.4f; c.drawCircle(x, y, rr * 0.8f, p); p.style = Paint.Style.FILL }
                        else -> c.drawCircle(x, y, rr, p)
                    }
                }
                fill(p, mix(k.c1, k.c2, 0.55f))
                dot(-k.hd, -yo, r * 0.3f)
                dot(0f, yo, r * 0.3f)
                fill(p, k.c1)
                dot(0f, -yo, r)
                dot(-k.hd, yo, r)
            },
        ),
        listOf(ch("shape", "Dot shape", 0, "Round", "Hearts", "Stars", "Squares", "Diamonds", "Rings")) + ptV("Dot size"),
    )

    ptFx(
        "PAT_GINGHAM", "Gingham band: picnic checks, the crossings are darker.",
        PtSpec(
            aspect = 0.6f, bg = { _, b -> b },
            tile = { c, p, k ->
                val s = k.hd
                val a = fade(k.c1, 0.35f + 0.5f * k.v)
                val e = k.hd + 0.3f
                val style = i("style")
                if (style != 2) ptBox(c, p, a, -k.hd, -k.ex, 0f, k.ex)
                val ph = k.path; ph.reset()
                val rows = ceil(k.bw / s).toInt() + 2
                for (j in 0 until rows) {
                    if (j % 2 == 0 && style != 1) ph.addRect(-e, -k.hw - s + j * s, e, -k.hw - s + (j + 1) * s, Path.Direction.CW)
                }
                fill(p, a); c.drawPath(ph, p)
            },
        ),
        listOf(ch("style", "Weave", 0, "Checks", "Stripes across", "Stripes along")) + ptV("Color strength", 0.6f),
    )

    ptFx(
        "PAT_HERRING", "Herringbone band: V-shaped planks in two tones.",
        PtSpec(
            aspect = 0.8f, bg = { a, _ -> mix(a, black, 0.6f) },
            tile = { c, p, k ->
                val th = k.d * (0.3f + k.v * 0.3f)
                val sk = k.hd * (0.25f + 1.5f * p("slant"))
                val tp = th * 0.9f
                val pa = k.path; val pb = k.path2
                pa.reset(); pb.reset()
                val rows = ceil((k.bw + sk) / th).toInt() + 2
                for (j in 0 until rows) {
                    val y = -k.hw - th + j * th
                    pa.ptPoly(true, -k.hx, y, 0f, y - sk, 0f, y - sk + tp, -k.hx, y + tp)
                    pb.ptPoly(true, 0f, y - sk, k.hx, y, k.hx, y + tp, 0f, y - sk + tp)
                }
                fill(p, k.c1); c.drawPath(pa, p)
                fill(p, k.c2); c.drawPath(pb, p)
            },
        ),
        listOf(f("slant", "Slant", 0f, 1f, 0.5f, TrackHint.WIDTH)) + ptV("Plank width"),
    )

    ptFx(
        "PAT_SCALES", "Fish scale band: rows of overlapping scales.",
        PtSpec(
            aspect = 1.0f, passes = 14, bg = { _, b -> b },
            tile = { c, p, k ->
                val j = k.pass
                val r0 = k.hd
                val sp0 = r0 * (0.6f - k.v * 0.25f)
                val cy = -k.hw + r0 + (j - 1) * sp0
                if (cy - r0 < k.hw && cy + r0 > -k.hw) {
                    val cx = if (j % 2 == 0) 0f else -k.hd
                    val shape = i("shape")
                    val ph = k.path
                    fun scale() {
                        when (shape) {
                            1 -> {
                                ph.reset(); ph.moveTo(cx - r0, cy - r0); ph.lineTo(cx + r0, cy - r0); ph.lineTo(cx + r0, cy)
                                ph.quadTo(cx + r0 * 0.8f, cy + r0 * 0.6f, cx, cy + r0); ph.quadTo(cx - r0 * 0.8f, cy + r0 * 0.6f, cx - r0, cy); ph.close()
                                c.drawPath(ph, p)
                            }
                            2 -> c.drawRoundRect(cx - r0, cy - r0, cx + r0, cy + r0 * 0.85f, r0 * 0.3f, r0 * 0.3f, p)
                            else -> c.drawCircle(cx, cy, r0, p)
                        }
                    }
                    fill(p, if (j % 2 == 0) k.c1 else mix(k.c1, k.c2, 0.3f))
                    scale()
                    stroke(p, k.c2, max(1.2f, r0 * 0.09f))
                    scale()
                }
            },
        ),
        listOf(ch("shape", "Scale shape", 0, "Round", "Pointed", "Shingles")) + ptV("Overlap"),
    )

    ptFx(
        "PAT_WEAVE", "Basket weave band: blocks of three strips, over and under.",
        PtSpec(
            aspect = 0.9f, bg = { a, _ -> mix(a, black, 0.65f) },
            tile = { c, p, k ->
                val s = k.hd
                val gp = s * (0.05f + k.v * 0.1f)
                val pa = k.path; val pb = k.path2
                pa.reset(); pb.reset()
                val rows = ceil((k.bw + s) / s).toInt() + 1
                val strips = i("strips").coerceIn(1, 5)
                val st = s / strips
                val rr = st * 0.3f
                for (j in 0 until rows) {
                    val y0 = -k.hw - s * 0.5f + j * s
                    for (a in 0..1) {
                        val x0 = -k.hd + a * s
                        for (m in 0 until strips) {
                            if ((a + j) % 2 == 0) {
                                pa.addRoundRect(x0 + gp, y0 + m * st + gp * 0.5f, x0 + s - gp, y0 + (m + 1) * st - gp * 0.5f, rr, rr, Path.Direction.CW)
                            } else {
                                pb.addRoundRect(x0 + m * st + gp * 0.5f, y0 + gp, x0 + (m + 1) * st - gp * 0.5f, y0 + s - gp, rr, rr, Path.Direction.CW)
                            }
                        }
                    }
                }
                fill(p, k.c1); c.drawPath(pa, p)
                fill(p, k.c2); c.drawPath(pb, p)
            },
        ),
        listOf(n("strips", "Strips per block", 1, 5, 3, TrackHint.PLAIN)) + ptV("Gap"),
    )

    ptFx(
        "PAT_BRICKS", "Brick wall band: running-bond bricks in a few shades with mortar.",
        PtSpec(
            aspect = 1.0f, period = 0, bg = { _, b -> b },
            tile = { c, p, k ->
                val th = k.d * 0.42f
                val gp = th * (0.03f + k.v * 0.1f)
                val rows = ceil(k.bw / th).toInt() + 2
                val pa = k.path; val pb = k.path2; val pc = k.path3
                pa.reset(); pb.reset(); pc.reset()
                for (j in 0 until rows) {
                    val y = -k.hw - th * 0.5f + j * th
                    val xs = when (i("bond")) {
                        1 -> -k.hd
                        2 -> -k.hd - k.d * Math.floorMod(j, 3) / 3f
                        else -> if (j % 2 == 0) -k.hd else -k.d
                    }
                    val hv = hash(k.q, j, 3)
                    val pth = if (hv < 0.34f) pa else if (hv < 0.67f) pb else pc
                    pth.addRoundRect(xs + gp, y + gp, xs + k.d - gp, y + th - gp, th * 0.08f, th * 0.08f, Path.Direction.CW)
                }
                fill(p, k.c1); c.drawPath(pa, p)
                fill(p, mix(k.c1, black, 0.18f)); c.drawPath(pb, p)
                fill(p, mix(k.c1, white, 0.15f)); c.drawPath(pc, p)
            },
        ),
        listOf(ch("bond", "Bond", 0, "Running", "Stacked", "Thirds")) + ptV("Mortar"),
    )

    ptFx(
        "PAT_TRIBAL", "Tribal band: zigzag lines on both edges and a row of interlocking triangles.",
        PtSpec(
            aspect = 0.9f, bg = { _, b -> b },
            tile = { c, p, k ->
                val am = k.bw * (0.04f + k.v * 0.1f)
                val lw = k.bw * 0.07f
                val hd = k.hd
                val ph = k.path; ph.reset()
                val yo = -k.hw * 0.8f
                val yi = k.hw * 0.8f
                ph.ptPoly(false, -hd, yo + am, -hd / 2f, yo - am, 0f, yo + am, hd / 2f, yo - am, hd, yo + am)
                ph.ptPoly(false, -hd, yi - am, -hd / 2f, yi + am, 0f, yi - am, hd / 2f, yi + am, hd, yi - am)
                stroke(p, k.c1, lw)
                p.strokeJoin = Paint.Join.MITER; p.strokeCap = Paint.Cap.BUTT
                c.drawPath(ph, p)
                val ty0 = -k.hw * 0.5f
                val ty1 = k.hw * 0.5f
                ph.reset()
                val motif = i("motif")
                if (motif == 1) {
                    ph.ptDiamond(-hd / 2f, 0f, hd * 0.46f, ty1)
                    ph.ptDiamond(hd / 2f, 0f, hd * 0.46f, ty1)
                } else if (motif == 2) {
                    ph.addCircle(-hd / 2f, 0f, min(ty1, hd * 0.44f), Path.Direction.CW)
                    ph.addCircle(hd / 2f, 0f, min(ty1, hd * 0.44f), Path.Direction.CW)
                } else {
                    ph.ptPoly(true, -hd, ty0, 0f, ty0, -hd / 2f, ty1)
                    ph.ptPoly(true, 0f, ty1, hd, ty1, hd / 2f, ty0)
                }
                fill(p, k.c1); c.drawPath(ph, p)
                val q2 = k.path2; q2.reset()
                if (motif == 1) {
                    q2.ptDiamond(-hd / 2f, 0f, hd * 0.2f, ty1 * 0.44f)
                    q2.ptDiamond(hd / 2f, 0f, hd * 0.2f, ty1 * 0.44f)
                } else if (motif == 2) {
                    q2.addCircle(-hd / 2f, 0f, min(ty1, hd * 0.44f) * 0.42f, Path.Direction.CW)
                    q2.addCircle(hd / 2f, 0f, min(ty1, hd * 0.44f) * 0.42f, Path.Direction.CW)
                }
                val sh = 0.42f
                val ca = -hd / 2f; val cb = ty0 + (ty1 - ty0) / 3f
                if (motif == 0) q2.ptPoly(
                    true, ca + (-hd - ca) * sh, cb + (ty0 - cb) * sh, ca + (0f - ca) * sh, cb + (ty0 - cb) * sh,
                    ca, cb + (ty1 - cb) * sh,
                )
                val cc = hd / 2f; val cd = ty1 + (ty0 - ty1) / 3f
                if (motif == 0) q2.ptPoly(
                    true, cc + (0f - cc) * sh, cd + (ty1 - cd) * sh, cc + (hd - cc) * sh, cd + (ty1 - cd) * sh,
                    cc, cd + (ty0 - cd) * sh,
                )
                fill(p, k.c2); c.drawPath(q2, p)
            },
        ),
        listOf(ch("motif", "Middle row", 0, "Triangles", "Diamonds", "Circles")) + ptV("Zigzag height"),
    )

    ptFx(
        "PAT_MEANDER", "Wave meander band: a running wave that curls into spirals, like a classic scroll border.",
        PtSpec(
            aspect = 1.4f, bg = { a, _ -> mix(a, black, 0.5f) },
            tile = { c, p, k ->
                val amp = k.hw * 0.8f
                val rs = amp * 0.62f
                val ph = k.path; ph.reset()
                val steps = 16
                for (j in 0..steps) {
                    val x = -k.hx + (k.hx * 2f) * j / steps
                    val y = -amp * sin(TAU * x / k.d)
                    if (j == 0) ph.moveTo(x, y) else ph.lineTo(x, y)
                }
                val style = i("style")
                if (style == 0) {
                    ph.ptSpiral(k.d / 4f, -amp + rs, rs, -PIF / 2f, p("curl"))
                    ph.ptSpiral(-k.d / 4f, amp - rs, rs, PIF / 2f, p("curl"))
                } else if (style == 2) {
                    // a second wave, mirrored
                    for (j in 0..steps) {
                        val x = -k.hx + (k.hx * 2f) * j / steps
                        val y = amp * sin(TAU * x / k.d)
                        if (j == 0) ph.moveTo(x, y) else ph.lineTo(x, y)
                    }
                }
                stroke(p, k.c2, max(1.5f, k.bw * (0.05f + k.v * 0.05f)))
                c.drawPath(ph, p)
            },
        ),
        listOf(
            ch("style", "Wave style", 0, "Scrolls", "Plain wave", "Double wave"),
            f("curl", "Curl turns", 0.5f, 2.5f, 1.3f).copy(visible = { k -> Math.round(k("style")) == 0 }),
        ) + ptV("Line thickness"),
    )

    ptFx(
        "PAT_RIBBON", "Woven ribbons band: two ribbons weave over and under each other.",
        PtSpec(
            aspect = 1.8f, passes = 2, bg = { a, _ -> mix(a, black, 0.6f) },
            tile = { c, p, k ->
                val amp = k.hw * p("waves")
                val rw = k.bw * (0.2f + k.v * 0.14f)
                val edge = max(1.2f, rw * 0.14f)
                val dk1 = mix(k.c1, black, 0.45f)
                val dk2 = mix(k.c2, black, 0.45f)
                val ph = k.path
                fun sine(x0: Float, x1: Float, sg: Float) {
                    ph.reset()
                    val st = 12
                    for (j in 0..st) {
                        val x = x0 + (x1 - x0) * j / st
                        val y = sg * amp * sin(TAU * x / k.d)
                        if (j == 0) ph.moveTo(x, y) else ph.lineTo(x, y)
                    }
                }
                fun ribbon(x0: Float, x1: Float, sg: Float, col: Int, dk: Int) {
                    sine(x0, x1, sg)
                    stroke(p, dk, rw + 2f * edge); p.strokeCap = Paint.Cap.BUTT; c.drawPath(ph, p)
                    stroke(p, col, rw); p.strokeCap = Paint.Cap.BUTT; c.drawPath(ph, p)
                }
                if (k.pass == 0) {
                    ribbon(-k.hx, k.hx, 1f, k.c1, dk1)
                    ribbon(-k.hx, k.hx, -1f, k.c2, dk2)
                } else {
                    val dl = min(rw * 1.5f, k.hd * 0.9f)
                    ribbon(-k.hx, -k.hd + dl, 1f, k.c1, dk1)
                    ribbon(k.hd - dl, k.hx, 1f, k.c1, dk1)
                }
            },
        ),
        listOf(f("waves", "Wave height", 0f, 1f, 0.5f)) + ptV("Ribbon width"),
    )

    ptFx(
        "PAT_LACE", "Lace band: scalloped doily with holes that show the picture through.",
        PtSpec(
            aspect = 0.62f, layer = true,
            tile = { c, p, k ->
                val sc = k.d * 0.46f
                val yb = k.hw - sc
                fill(p, k.c1)
                c.drawRect(-k.hx, -k.ex, k.hx, yb, p)
                when (i("edge")) {
                    1 -> { val ph = k.path; ph.reset(); ph.ptPoly(true, -sc, yb - 0.5f, sc, yb - 0.5f, 0f, yb + sc * 1.15f); c.drawPath(ph, p) }
                    2 -> c.drawRect(-sc * 0.78f, yb - 0.5f, sc * 0.78f, yb + sc * 0.9f, p)
                    else -> c.drawCircle(0f, yb, sc, p)
                }
                val hr = k.d * (0.1f + k.v * 0.14f)
                val y1 = -k.hw + (yb + k.hw) * 0.45f
                fun hole(x: Float, y: Float, r: Float) {
                    fill(p, black); p.blendMode = BlendMode.CLEAR
                    c.drawCircle(x, y, r, p)
                }
                hole(0f, y1, hr)
                hole(-k.hd, y1, hr * 0.5f)
                hole(0f, -k.hw + k.d * 0.1f, k.d * 0.045f)
                hole(-k.hd, -k.hw + k.d * 0.1f, k.d * 0.045f)
                hole(0f, yb, sc * 0.38f)
                fill(p, k.c2)
                c.drawCircle(0f, y1, hr * 0.38f, p)
                c.drawCircle(0f, yb, sc * 0.14f, p)
            },
        ),
        listOf(ch("edge", "Edge shape", 0, "Scallops", "Points", "Squares")) + ptV("Hole size"),
    )

    ptFx(
        "PAT_FLEUR", "Fleur ornament band: a fleur-de-lis repeated along a connecting line.",
        PtSpec(
            aspect = 1.2f, bg = { _, b -> b },
            tile = fleur@{ c, p, k ->
                val hw = k.hw
                val ly = 0.28f * hw
                stroke(p, k.c1, max(1.2f, k.bw * (0.025f + k.v * 0.05f)))
                p.strokeCap = Paint.Cap.BUTT
                c.drawLine(-k.hx, ly, k.hx, ly, p)
                val ph = k.path; ph.reset()
                ph.ptDiamond(-k.hd, ly, k.bw * 0.07f, k.bw * 0.07f)
                fill(p, k.c1); c.drawPath(ph, p)
                val motif = i("motif")
                if (motif != 0) {
                    val sv = c.save()
                    c.scale(hw, hw)
                    fill(p, k.c1)
                    when (motif) {
                        1 -> star(ph, 0f, -0.08f, 0.92f, 5, 0.45f)
                        2 -> heart(ph, 0f, -0.05f, 0.72f)
                        else -> { ph.reset(); ph.ptDiamond(0f, 0f, 0.55f, 0.92f) }
                    }
                    c.drawPath(ph, p)
                    fill(p, k.c2); c.drawCircle(0f, -0.05f, 0.16f, p)
                    c.restoreToCount(sv)
                    return@fleur
                }
                ph.reset()
                ph.moveTo(0f, -0.92f); ph.cubicTo(0.38f, -0.5f, 0.34f, -0.05f, 0f, 0.18f)
                ph.cubicTo(-0.34f, -0.05f, -0.38f, -0.5f, 0f, -0.92f); ph.close()
                for (sg in floatArrayOf(-1f, 1f)) {
                    ph.moveTo(-0.08f * sg, 0.2f)
                    ph.cubicTo(-0.52f * sg, 0.34f, -0.9f * sg, 0.06f, -0.74f * sg, -0.52f)
                    ph.cubicTo(-0.62f * sg, -0.2f, -0.4f * sg, -0.05f, -0.14f * sg, -0.02f)
                    ph.close()
                }
                ph.addRect(-0.36f, 0.16f, 0.36f, 0.34f, Path.Direction.CW)
                ph.moveTo(0f, 0.4f); ph.cubicTo(0.2f, 0.55f, 0.18f, 0.8f, 0f, 0.95f)
                ph.cubicTo(-0.18f, 0.8f, -0.2f, 0.55f, 0f, 0.4f); ph.close()
                val sv = c.save()
                c.scale(hw, hw)
                fill(p, k.c1)
                c.drawPath(ph, p)
                c.restoreToCount(sv)
            },
        ),
        listOf(ch("motif", "Ornament", 0, "Fleur-de-lis", "Star", "Heart", "Diamond")) + ptV("Line thickness"),
    )

    ptFx(
        "PAT_DECO", "Art deco band: repeated fans with rays, concentric arcs and stepped diamonds.",
        PtSpec(
            aspect = 1.1f, bg = { _, b -> b },
            tile = { c, p, k ->
                val rx = k.hd * 0.98f
                val ry = k.bw * 0.98f
                val cy = k.hw
                val lw = max(1.2f, k.bw * 0.03f)
                val rays = 3 + (k.v * 5f).roundToInt()
                fill(p, fade(k.c1, 0.2f))
                c.drawArc(RectF(-rx, cy - ry, rx, cy + ry), 180f, 180f, true, p)
                stroke(p, k.c1, lw)
                p.strokeCap = Paint.Cap.BUTT
                val arcs = when (i("arcs")) {
                    1 -> floatArrayOf(1f)
                    2 -> floatArrayOf(1f, 0.6f)
                    4 -> floatArrayOf(1f, 0.8f, 0.6f, 0.4f)
                    5 -> floatArrayOf(1f, 0.84f, 0.68f, 0.52f, 0.36f)
                    else -> floatArrayOf(1f, 0.72f, 0.45f)
                }
                for (fc in arcs) {
                    c.drawArc(RectF(-rx * fc, cy - ry * fc, rx * fc, cy + ry * fc), 180f, 180f, false, p)
                }
                val ph = k.path; ph.reset()
                for (j in 0..rays) {
                    val a = PIF + PIF * j / rays
                    ph.moveTo(cos(a) * rx * 0.2f, cy + sin(a) * ry * 0.2f)
                    ph.lineTo(cos(a) * rx * 0.95f, cy + sin(a) * ry * 0.95f)
                }
                stroke(p, k.c1, lw * 0.7f); p.strokeCap = Paint.Cap.BUTT
                c.drawPath(ph, p)
                fill(p, k.c1)
                c.drawArc(RectF(-rx * 0.2f, cy - ry * 0.2f, rx * 0.2f, cy + ry * 0.2f), 180f, 180f, true, p)
                ph.reset(); ph.ptDiamond(-k.hd, -k.hw * 0.45f, k.hd * 0.2f, k.bw * 0.14f)
                c.drawPath(ph, p)
                fill(p, k.c2)
                ph.reset(); ph.ptDiamond(-k.hd, -k.hw * 0.45f, k.hd * 0.09f, k.bw * 0.06f)
                c.drawPath(ph, p)
                stroke(p, k.c1, lw)
                p.strokeCap = Paint.Cap.BUTT
                c.drawLine(-k.hx, -k.hw + lw * 1.2f, k.hx, -k.hw + lw * 1.2f, p)
            },
        ),
        listOf(n("arcs", "Arcs", 1, 5, 3, TrackHint.PLAIN)) + ptV("Rays"),
    )

    ptFx(
        "PAT_STRIPES", "Racing stripes: wide and thin stripes running along the edge. Motion March turns the thin stripe into running dashes.",
        PtSpec(
            aspect = 1.0f, scalable = false,
            custom = { c, p, k, outer, ro ->
                val style = i("style")
                val m = 0.6f + k.v * 0.8f
                val a = when (style) {
                    1 -> floatArrayOf(0f, 0.22f, 0.30f, 0.52f, 0.60f, 0.82f)
                    2 -> floatArrayOf(0f, 0.5f, 0.58f, 0.64f, 0.72f, 0.78f, 0.86f, 1f)
                    3 -> floatArrayOf(0.12f, 0.72f)
                    4 -> floatArrayOf(0f, 0.08f, 0.2f, 0.28f, 0.4f, 0.48f, 0.6f, 0.68f, 0.8f, 0.88f)
                    else -> floatArrayOf(0f, 0.34f, 0.42f, 0.54f, 0.62f, 0.70f)
                }
                val cs = when (style) {
                    1 -> intArrayOf(1, 0, 1)
                    2 -> intArrayOf(0, 1, 1, 0)
                    3 -> intArrayOf(0)
                    4 -> intArrayOf(0, 1, 0, 1, 0)
                    else -> intArrayOf(0, 1, 0)
                }
                val march = i("motion") == 1
                for (j in cs.indices) {
                    val s0 = a[2 * j]
                    val s1 = a[2 * j + 1]
                    val wdt = max(1f, (s1 - s0) * m * k.bw)
                    val off = (s0 + s1) / 2f * k.bw
                    val rect = RectF(outer.left + off, outer.top + off, outer.right - off, outer.bottom - off)
                    if (rect.width() <= 1f || rect.height() <= 1f) continue
                    val rr = max(0f, ro - off)
                    stroke(p, if (cs[j] == 0) k.c1 else k.c2, wdt)
                    p.strokeCap = Paint.Cap.BUTT
                    val dashed = p("dashes")
                    if ((march && (j == 1 || cs.size == 1)) || dashed > 0f) {
                        val len = 2f * (rect.width() + rect.height()) - 8f * rr + 2f * PIF * rr
                        val cnt = max(4, (len / (k.bw * 1.3f)).roundToInt())
                        val pr = len / cnt
                        val duty = if (march && (j == 1 || cs.size == 1)) 0.62f else 0.92f - 0.6f * dashed
                        // every other stripe starts half a dash later, when all of them are dashed
                        val lag = if (dashed > 0f && j % 2 == 1) pr * 0.5f else 0f
                        val run = if (march) sp * max(1, cnt / 8) * t * pr else 0f
                        p.pathEffect = DashPathEffect(floatArrayOf(pr * duty, pr * (1f - duty)), run + lag)
                    }
                    c.drawRoundRect(rect, rr, rr, p)
                }
            },
        ),
        listOf(ch("style", "Style", 0, "Racing", "Triple", "Rally", "Single", "Pinstripes"), f("dashes", "Dashed", 0f, 1f, 0f)) + ptV("Stripe width"),
    )

    ptFx(
        "PAT_SEIGAIHA", "Seigaiha band: Japanese waves made of concentric arcs in overlapping rows.",
        PtSpec(
            aspect = 1.1f, passes = 14, bg = { a, _ -> mix(a, black, 0.35f) },
            tile = { c, p, k ->
                val j = k.pass
                val r0 = k.hd
                val sp0 = r0 * p("overlap")
                val cy = -k.hw + r0 + (j - 1) * sp0
                if (cy - r0 < k.hw && cy + r0 > -k.hw) {
                    val cx = if (j % 2 == 0) 0f else -k.hd
                    val rings = 2 + (k.v * 3f).roundToInt()
                    fill(p, if (j % 2 == 0) k.c1 else mix(k.c1, black, 0.12f))
                    c.drawCircle(cx, cy, r0, p)
                    val ph = k.path; ph.reset()
                    for (m in 0 until rings) ph.addCircle(cx, cy, r0 * (1f - m / rings.toFloat()), Path.Direction.CW)
                    stroke(p, k.c2, max(1f, r0 * 0.07f))
                    c.drawPath(ph, p)
                }
            },
        ),
        listOf(f("overlap", "Row spacing", 0.35f, 0.8f, 0.5f)) + ptV("Rings"),
    )

    ptFx(
        "PAT_MOSAIC", "Mosaic band: irregular small colored tiles with grout lines.",
        PtSpec(
            aspect = 0.34f, period = 0, bg = { _, _ -> 0xFFE8E2D6.toInt() },
            tile = { c, p, k ->
                val s = k.d
                val gr = 0.05f + k.v * 0.2f
                val rows = ceil(k.bw / s).toInt() + 2
                val pal = intArrayOf(k.c1, k.c2, mix(k.c1, white, 0.4f), mix(k.c2, black, 0.2f))
                val ps = arrayOf(k.path, k.path2, k.path3, k.path4)
                for (pp in ps) pp.reset()
                val ca = k.wrap(k.q)
                val cb = k.wrap(k.q + 1)
                fun jx(cc: Int, r: Int) = (hash(cc, r, 31) - 0.5f) * s * 0.5f
                fun jy(cc: Int, r: Int) = (hash(cc, r, 32) - 0.5f) * s * 0.5f
                fun sh(v: Float, mid: Float) = mid + (v - mid) * (1f - gr)
                for (j in 0 until rows) {
                    val y0 = -k.hw - s * 0.5f + j * s
                    val y1 = y0 + s
                    val ax = -k.hd + jx(ca, j); val ay = y0 + jy(ca, j)
                    val bx = k.hd + jx(cb, j); val byy = y0 + jy(cb, j)
                    val ex2 = k.hd + jx(cb, j + 1); val ey2 = y1 + jy(cb, j + 1)
                    val dx = -k.hd + jx(ca, j + 1); val dy = y1 + jy(ca, j + 1)
                    val mx = (ax + bx + ex2 + dx) / 4f
                    val my = (ay + byy + ey2 + dy) / 4f
                    val idx = (hash(ca, j, 33) * 4f).toInt().coerceIn(0, 3)
                    when (i("shape")) {
                        1 -> ps[idx].addCircle(mx, my, s * 0.56f * (1f - gr), Path.Direction.CW)
                        2 -> ps[idx].ptDiamond(mx, my, s * 0.7f * (1f - gr), s * 0.7f * (1f - gr))
                        else -> ps[idx].ptPoly(true, sh(ax, mx), sh(ay, my), sh(bx, mx), sh(byy, my), sh(ex2, mx), sh(ey2, my), sh(dx, mx), sh(dy, my))
                    }
                }
                for (m in 0..3) { fill(p, pal[m]); c.drawPath(ps[m], p) }
            },
        ),
        listOf(ch("shape", "Tile shape", 0, "Stones", "Pebbles", "Diamonds")) + ptV("Grout") + listOf(seed()),
    )

    ptFx(
        "PAT_MEMPHIS", "Memphis confetti band: 80s squiggles, triangles, rings and dots scattered along the edge.",
        PtSpec(
            aspect = 1.0f, period = 0, bg = { _, _ -> 0xFF1B1035.toInt() },
            tile = { c, p, k ->
                val wq = k.wrap(k.q)
                val cnt = 2 + (k.v * 2f).roundToInt()
                val pal = intArrayOf(k.c1, k.c2, 0xFFFFD23F.toInt(), white)
                val ph = k.path
                for (e in 0 until cnt) {
                    val x = (hash(wq, e, 22) - 0.5f) * k.d * 0.8f
                    val y = (hash(wq, e, 23) - 0.5f) * k.bw * 0.6f
                    val sz = k.bw * (0.1f + 0.08f * hash(wq, e, 24))
                    val col = pal[(hash(wq, e, 25) * 4f).toInt().coerceIn(0, 3)]
                    val kind = when (i("shapes")) {
                        1 -> if (hash(wq, e, 26) < 0.5f) 0 else 1
                        2 -> if (hash(wq, e, 26) < 0.5f) 2 else 3
                        3 -> 4
                        4 -> 5
                        else -> (hash(wq, e, 26) * 6f).toInt().coerceIn(0, 5)
                    }
                    val lw = max(1.5f, sz * 0.32f)
                    val sv = c.save()
                    c.translate(x, y)
                    c.rotate(hash(wq, e, 27) * 360f)
                    ph.reset()
                    when (kind) {
                        0 -> { fill(p, col); c.drawCircle(0f, 0f, sz * 0.8f, p) }
                        1 -> { stroke(p, col, lw); c.drawCircle(0f, 0f, sz * 0.8f, p) }
                        2 -> {
                            ph.ptPoly(true, -sz, sz * 0.8f, sz, sz * 0.8f, 0f, -sz)
                            stroke(p, col, lw); p.strokeJoin = Paint.Join.MITER; c.drawPath(ph, p)
                        }
                        3 -> {
                            ph.ptPoly(true, -sz, sz * 0.8f, sz, sz * 0.8f, 0f, -sz)
                            fill(p, col); c.drawPath(ph, p)
                        }
                        4 -> {
                            ph.moveTo(-sz * 1.6f, 0f)
                            ph.quadTo(-sz * 1.2f, -sz, -sz * 0.8f, 0f)
                            ph.quadTo(-sz * 0.4f, sz, 0f, 0f)
                            ph.quadTo(sz * 0.4f, -sz, sz * 0.8f, 0f)
                            ph.quadTo(sz * 1.2f, sz, sz * 1.6f, 0f)
                            stroke(p, col, lw); c.drawPath(ph, p)
                        }
                        else -> {
                            ph.moveTo(-sz, 0f); ph.lineTo(sz, 0f)
                            ph.moveTo(0f, -sz); ph.lineTo(0f, sz)
                            stroke(p, col, lw); c.drawPath(ph, p)
                        }
                    }
                    c.restoreToCount(sv)
                }
            },
        ),
        listOf(ch("shapes", "Shapes", 0, "Mix", "Dots & rings", "Triangles", "Squiggles", "Crosses")) + ptV("Density") + listOf(seed()),
    )
}
