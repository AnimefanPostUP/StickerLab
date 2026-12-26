package com.subspace.stickerlab.anim

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Border effects, part E: simple frames (FRM_*) and playful frames (PLY_*), registered through [bfx].
 * Canvas drawing only (paths, gradients, clips, blurred shadows). Each kernel draws the element itself first
 * (cut to the frame's real outline when "Cut off outside" is on), then the frame over it in the blend mode.
 */

private const val FR_BLACK = -0x1000000
private const val FR_WHITE = -0x1

// ---- shared helpers -----------------------------------------------------------------------------------

private fun GenReg.frP(size: Float, round: Float?, more: List<ParamSpec> = emptyList(), inset: Float = 0.1f): List<ParamSpec> {
    val l = ArrayList<ParamSpec>()
    l += f("size", "Thickness", 0f, 1f, size, TrackHint.WIDTH)
    l += more
    l += f("inset", "Distance from edge", 0f, 1f, inset, TrackHint.WIDTH)
    if (round != null) l += f("round", "Corners", 0f, 1f, round, TrackHint.WIDTH)
    l += b("cut", "Cut off outside", true)
    return l
}

private fun frInset(r: RectF, d: Float) = RectF(r.left + d, r.top + d, r.right - d, r.bottom - d)

private fun frPerimeter(r: RectF, rad: Float) = 2f * (r.width() + r.height()) - 8f * rad + 2f * PIF * rad

/** An oval, or an arch (round top, straight sides), filling [r]. */
private fun frShape(r: RectF, arch: Boolean): Path = Path().apply {
    if (!arch) { addOval(r, Path.Direction.CW); return@apply }
    val h = min(r.width() / 2f, r.height() * 0.6f)
    moveTo(r.left, r.bottom); lineTo(r.left, r.top + h)
    arcTo(r.left, r.top, r.right, r.top + 2f * h, 180f, 180f, false)
    lineTo(r.right, r.bottom); close()
}

private fun frRR(r: RectF, rad: Float): Path = Path().apply {
    val k = rad.coerceIn(0f, max(0f, min(r.width(), r.height()) / 2f))
    addRoundRect(r, k, k, Path.Direction.CW)
}

private fun frPoly(path: Path, vararg v: Float): Path {
    path.reset(); path.moveTo(v[0], v[1])
    var k = 2
    while (k < v.size) { path.lineTo(v[k], v[k + 1]); k += 2 }
    path.close()
    return path
}

private fun frRing(outer: Path, inner: Path): Path = Path().apply {
    fillType = Path.FillType.EVEN_ODD
    addPath(outer); addPath(inner)
}

private fun Gx.frRad(r: RectF) = p("round") * 0.3f * min(r.width(), r.height())

private fun Gx.frTh(): Float = min((0.01f + p("size") * 0.1f) * u, min(frame.width(), frame.height()) * 0.28f)

private fun Gx.frRect(): RectF? {
    val d = (0.004f + p("inset") * 0.08f) * u
    val r = RectF(frame.left + d, frame.top + d, frame.right - d, frame.bottom - d)
    return if (r.width() < 16f || r.height() < 16f) null else r
}

private fun Gx.frPlain(c: Canvas): Boolean { ctx.layer.draw(c, 0f, 0f, null); return true }

/** The element, then a layer for the frame in the effect's blend mode; cut to [cut] after the blend when "Cut off outside" is on (close with [endBlend]). */
private fun Gx.frContent(c: Canvas, cut: Path?): Int = blendContent(c, cut)

/** A shadow of [shape] (moved by dx, dy, blurred by [blur]) drawn only outside the shape. */
private fun Gx.frShadowOut(c: Canvas, pt: Paint, shape: Path, color: Int, blur: Float, dx: Float, dy: Float) {
    val s = c.save()
    c.clipOutPath(shape)
    c.translate(dx, dy)
    fill(pt, color)
    if (blur > 0.5f) pt.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
    c.drawPath(shape, pt)
    pt.maskFilter = null
    c.restoreToCount(s)
}

/** A shadow falling into [shape] from its edges (the hole of the shadow ring is moved by dx, dy). */
private fun Gx.frInnerShadow(c: Canvas, pt: Paint, shape: Path, color: Int, blur: Float, dx: Float, dy: Float) {
    val bl = max(1f, blur)
    val s = c.save()
    c.clipPath(shape)
    val big = Path().apply {
        fillType = Path.FillType.EVEN_ODD
        addRect(RectF(frame).apply { inset(-bl * 4f - 8f, -bl * 4f - 8f) }, Path.Direction.CW)
        addPath(shape, dx, dy)
    }
    fill(pt, color)
    pt.maskFilter = BlurMaskFilter(bl, BlurMaskFilter.Blur.NORMAL)
    c.drawPath(big, pt)
    pt.maskFilter = null
    c.restoreToCount(s)
}

/** A rounded rectangle walked clockwise by arc length: position and unit tangent (inward normal = (-ty, tx)). */
private class FrPer(val x0: Float, val y0: Float, val x1: Float, val y1: Float, r0: Float) {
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
                    val cx: Float; val cy: Float; val a0: Float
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

/** Smooth value noise −1..1 along [x] (knots every 1.0), [k] / [s] pick the sequence. */
private fun Gx.frVn(x: Float, k: Int, s: Int): Float {
    val i = floor(x).toInt()
    val f = x - i
    val a = hash(i, k, s); val b2 = hash(i + 1, k, s)
    val e = f * f * (3f - 2f * f)
    return (a + (b2 - a) * e) * 2f - 1f
}

/** Radial wobble (px) at angle [th]: whole harmonics, whole turns of time per loop, so it loops seamlessly. */
private fun Gx.frWob(th: Float, amp: Float, ph: Float, spd: Int): Float =
    amp * (0.5f * sin(2f * th + TAU * (ph + spd * t)) + 0.35f * sin(3f * th + TAU * (ph * 1.7f - spd * t)) +
        0.25f * sin(5f * th + TAU * (ph * 2.3f + 2 * spd * t)))

/** A closed superellipse-ish blob around ([cx], [cy]) with half sizes [a], [b], squareness [ex] (2 = ellipse) and radial wobble. */
private fun frBlob(path: Path, cx: Float, cy: Float, a: Float, b: Float, ex: Float, wob: (Float) -> Float): Path {
    path.reset()
    val n = 160
    val aa = max(a, 1f); val bb = max(b, 1f)
    for (k in 0 until n) {
        val th = TAU * k / n
        val co = cos(th); val si = sin(th)
        val d = (abs(co / aa).pow(ex) + abs(si / bb).pow(ex)).pow(1f / ex)
        val rr = 1f / max(d, 1e-6f) + wob(th)
        val x = cx + co * rr; val y = cy + si * rr
        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

// ---- E: simple frames ---------------------------------------------------------------------------------

private fun Gx.frThin(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val rad = frRad(r)
    val lw = (0.003f + p("size") * 0.02f) * u
    val bl = frContent(c, frRR(r, rad))
    val main = col("main"); val acc = col("accent")
    val l1 = frInset(r, lw * 1.1f)
    val rl = max(0f, rad - lw * 1.1f)
    val style = i("style")
    // whole dashes around the line; marching moves them one dash at a time
    fun dashes(rect: RectF, rr: Float) {
        if (style == 0) return
        val len = frPerimeter(rect, rr)
        val pr = len / max(4, (len / (lw * (if (style == 1) 8f else 3f))).roundToInt())
        pt.pathEffect = if (style == 1) DashPathEffect(floatArrayOf(pr * 0.6f, pr * 0.4f), -sp * t * pr)
        else DashPathEffect(floatArrayOf(0.1f, pr - 0.1f), -sp * t * pr)
    }
    stroke(pt, fade(acc, 0.3f), lw * 2.2f); dashes(l1, rl); c.drawRoundRect(l1, rl, rl, pt)
    stroke(pt, main, lw); dashes(l1, rl); c.drawRoundRect(l1, rl, rl, pt)
    if (p("inner") > 0.5f) {
        val off = lw * (2f + p("gap") * 6f)
        val l2 = frInset(l1, off)
        if (l2.width() > 4f && l2.height() > 4f) {
            val r2 = max(0f, rl - off)
            stroke(pt, acc, max(1f, lw * 0.45f)); dashes(l2, r2); c.drawRoundRect(l2, r2, r2, pt)
        }
    }
    endBlend(c, bl)
    return true
}

private fun Gx.frThick(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val th = frTh()
    val rad = frRad(r)
    val outer = frRR(r, rad)
    val inR = frInset(r, th)
    val inner = frRR(inR, max(0f, rad - th * 0.8f))
    val bl = frContent(c, outer)
    val main = col("main"); val acc = col("accent")
    fill(pt, main); c.drawPath(frRing(outer, inner), pt)
    val ew = th * 0.14f * p("edge")
    if (ew > 0.4f) {
        stroke(pt, acc, ew); c.drawPath(inner, pt)
        val rr = max(0f, rad - ew * 0.5f)
        c.drawRoundRect(frInset(r, ew * 0.5f), rr, rr, pt)
    }
    frInnerShadow(c, pt, inner, fade(acc, 0.7f * p("shadow")), th * 0.3f, th * 0.1f, th * 0.14f)
    val groove = p("groove")
    if (groove > 0f) {
        val mr = max(0f, rad - th * 0.4f)
        stroke(pt, acc, th * 0.22f * groove); c.drawRoundRect(frInset(r, th * 0.5f), mr, mr, pt)
    }
    val corner = i("corner")
    if (corner != 0) {
        val mid = frInset(r, th * 0.5f)
        val q = th * 0.33f
        val diamond = Path()
        for (k in 0 until 4) {
            val x = if (k == 0 || k == 3) mid.left else mid.right
            val y = if (k < 2) mid.top else mid.bottom
            fill(pt, acc)
            when (corner) {
                1 -> c.drawCircle(x, y, q, pt)
                2 -> c.drawRect(x - q, y - q, x + q, y + q, pt)
                else -> c.drawPath(frPoly(diamond, x, y - q * 1.35f, x + q * 1.35f, y, x, y + q * 1.35f, x - q * 1.35f, y), pt)
            }
            fill(pt, main); c.drawCircle(x, y, q * 0.35f, pt)
        }
    }
    endBlend(c, bl)
    return true
}

private fun Gx.frMat(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val th = min(frTh() * 1.4f, min(r.width(), r.height()) * 0.3f)
    val rad = frRad(r)
    val outer = frRR(r, rad)
    val bl = frContent(c, outer)
    val main = col("main"); val acc = col("accent")
    val iR = frInset(r, th)
    val kind = i("opening")
    val opening = when (kind) {
        1 -> frRR(iR, min(iR.width(), iR.height()) * 0.16f)
        2 -> frShape(iR, false)
        3 -> frShape(iR, true)
        else -> frRR(iR, 0f)
    }
    // the paper
    fill(pt, main); c.drawPath(frRing(outer, opening), pt)
    // the bevelled cut of the opening: a bright slanted edge, lit from the top left
    val bw = th * (0.1f + 0.25f * p("bevel"))
    val o = RectF(iR.left - bw, iR.top - bw, iR.right + bw, iR.bottom + bw)
    if (kind != 0) {
        // a curved cut: one wide line outside the opening, lit at the top left
        val s = c.save()
        c.clipOutPath(opening)
        stroke(pt, -1, bw * 2f)
        pt.shader = LinearGradient(iR.left, iR.top, iR.right, iR.bottom, mix(main, FR_WHITE, 0.9f), mix(main, acc, 0.3f), Shader.TileMode.CLAMP)
        c.drawPath(opening, pt)
        pt.shader = null
        c.restoreToCount(s)
    } else {
    val poly = Path()
    val lite = mix(main, FR_WHITE, 0.9f)
    fill(pt, lite); c.drawPath(frPoly(poly, o.left, o.top, o.right, o.top, iR.right, iR.top, iR.left, iR.top), pt)
    fill(pt, mix(main, FR_WHITE, 0.7f)); c.drawPath(frPoly(poly, o.left, o.top, iR.left, iR.top, iR.left, iR.bottom, o.left, o.bottom), pt)
    fill(pt, mix(main, acc, 0.15f)); c.drawPath(frPoly(poly, o.right, o.top, o.right, o.bottom, iR.right, iR.bottom, iR.right, iR.top), pt)
    fill(pt, mix(main, acc, 0.3f)); c.drawPath(frPoly(poly, o.left, o.bottom, iR.left, iR.bottom, iR.right, iR.bottom, o.right, o.bottom), pt)
    stroke(pt, fade(acc, 0.55f), max(1f, th * 0.012f)); c.drawRect(o, pt)
    }
    val liner = p("liner")
    if (liner > 0f) {
        // a ruled line on the paper, between the cut and the outer edge
        val d = bw + (th - bw) * 0.45f
        val lr = frInset(iR, -d)
        val line = when (kind) {
            1 -> frRR(lr, min(iR.width(), iR.height()) * 0.16f + d)
            2 -> frShape(lr, false)
            3 -> frShape(lr, true)
            else -> frRR(lr, 0f)
        }
        stroke(pt, acc, th * 0.12f * liner); c.drawPath(line, pt)
    }
    frInnerShadow(c, pt, opening, fade(acc, 0.65f), th * 0.12f, th * 0.04f, th * 0.06f)
    stroke(pt, fade(acc, 0.4f), max(1f, th * 0.015f)); c.drawPath(outer, pt)
    endBlend(c, bl)
    return true
}

private fun Gx.frPolaroid(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val th = frTh() * 0.7f
    val sh = p("shadow")
    val sm = sh * th * 0.9f
    val card = RectF(r.left + sm, r.top + sm * 0.4f, r.right - sm, r.bottom - sm * 1.3f)
    val side = min(th, min(card.width(), card.height()) * 0.18f)
    val bot = min(side * (1f + p("bottom") * 3f), card.height() * 0.38f)
    val win = RectF(card.left + side, card.top + side, card.right - side, card.bottom - bot)
    if (win.width() < 4f || win.height() < 4f) return frPlain(c)
    val cardP = frRR(card, frRad(card))
    val winP = frRR(win, u * 0.004f)
    val tilt = p("tilt")
    val turn = android.graphics.Matrix().apply { setRotate(tilt, card.centerX(), card.centerY()) }
    val bl = frContent(c, if (tilt == 0f) cardP else Path(cardP).apply { transform(turn) })
    val main = col("main"); val acc = col("accent")
    val turned = c.save()
    if (tilt != 0f) c.concat(turn)
    if (sh > 0.01f) frShadowOut(c, pt, cardP, fade(FR_BLACK, 0.55f * sh), th * (0.25f + sh * 0.6f), sm * 0.2f, sm * 0.6f)
    fill(pt, main)
    pt.shader = LinearGradient(0f, card.top, 0f, card.bottom, main, mix(main, acc, 0.4f), Shader.TileMode.CLAMP)
    c.drawPath(frRing(cardP, winP), pt)
    pt.shader = null
    frInnerShadow(c, pt, winP, fade(FR_BLACK, 0.45f), side * 0.18f, side * 0.04f, side * 0.07f)
    stroke(pt, fade(acc, 0.7f), max(1f, u * 0.0015f)); c.drawPath(cardP, pt)
    if (p("tape") >= 0.5f) {
        val w2 = card.width() * 0.17f; val h2 = side * 0.85f
        val s = c.save()
        c.translate(card.centerX(), card.top + h2 * 0.35f); c.rotate(-4f)
        fill(pt, fade(mix(acc, 0xFFE8D28A.toInt(), 0.7f), 0.75f)); c.drawRect(-w2, -h2 / 2f, w2, h2 / 2f, pt)
        c.restoreToCount(s)
    }
    c.restoreToCount(turned)
    endBlend(c, bl)
    return true
}

private fun Gx.frPhotoCorners(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val len = min((0.02f + p("size") * 0.22f) * u, min(r.width(), r.height()) * 0.33f)
    val bl = frContent(c, frRR(r, frRad(r)))
    val main = col("main"); val acc = col("accent")
    val sh = p("shadow")
    val tri = Path()
    val shape = i("shape")
    val which = when (i("which")) { 1 -> intArrayOf(0, 2); 2 -> intArrayOf(1, 3); 3 -> intArrayOf(0, 1); 4 -> intArrayOf(2, 3); else -> intArrayOf(0, 1, 2, 3) }
    for (k in which) {
        val x = if (k == 0 || k == 3) r.left else r.right
        val y = if (k < 2) r.top else r.bottom
        val sx = if (k == 0 || k == 3) 1f else -1f
        val sy = if (k < 2) 1f else -1f
        when (shape) {
            1 -> { tri.reset(); tri.moveTo(x, y); tri.lineTo(x + sx * len, y); tri.quadTo(x + sx * len * 0.8f, y + sy * len * 0.8f, x, y + sy * len); tri.close() }
            2 -> frPoly(tri, x, y, x + sx * len, y, x + sx * len, y + sy * len * 0.28f, x + sx * len * 0.28f, y + sy * len * 0.28f, x + sx * len * 0.28f, y + sy * len, x, y + sy * len)
            else -> frPoly(tri, x, y, x + sx * len, y, x, y + sy * len)
        }
        if (sh > 0.02f) {
            val s = c.save(); c.translate(len * 0.03f, len * 0.05f)
            fill(pt, fade(FR_BLACK, 0.4f * sh)); pt.maskFilter = BlurMaskFilter(max(1f, len * 0.06f), BlurMaskFilter.Blur.NORMAL)
            c.drawPath(tri, pt); pt.maskFilter = null
            c.restoreToCount(s)
        }
        fill(pt, main); c.drawPath(tri, pt)
        stroke(pt, main, len * 0.07f); pt.strokeJoin = Paint.Join.ROUND; c.drawPath(tri, pt)
        // the fold edge of the paper pocket, and a darker corner
        stroke(pt, fade(acc, 0.85f), max(1f, len * 0.035f))
        if (shape == 2) {
            c.drawLine(x + sx * len * 0.86f, y + sy * len * 0.14f, x + sx * len * 0.14f, y + sy * len * 0.14f, pt)
            c.drawLine(x + sx * len * 0.14f, y + sy * len * 0.14f, x + sx * len * 0.14f, y + sy * len * 0.86f, pt)
        } else {
            c.drawLine(x + sx * len * 0.72f, y, x, y + sy * len * 0.72f, pt)
            fill(pt, fade(FR_BLACK, 0.18f)); c.drawPath(frPoly(tri, x, y, x + sx * len * 0.5f, y, x, y + sy * len * 0.5f), pt)
        }
    }
    endBlend(c, bl)
    return true
}

private fun Gx.frWoodSide(c: Canvas, pt: Paint, poly: Path, horiz: Boolean, a0: Float, a1: Float, b0: Float, b1: Float, base: Int, dark: Int, grain: Float, side: Int) {
    val s = c.save()
    c.clipPath(poly)
    fill(pt, base)
    if (horiz) c.drawRect(a0, b0, a1, b1, pt) else c.drawRect(b0, a0, b1, a1, pt)
    val wd = b1 - b0
    val lines = 4 + (grain * 8f).toInt()
    val path = Path()
    val segs = 14
    for (k in 0 until lines) {
        val bb = b0 + wd * (k + 0.1f + hash(side, k, 1) * 0.8f) / lines
        val ph = hash(side, k, 2) * TAU
        val fq = 1.5f + hash(side, k, 3) * 3f
        path.reset()
        for (j in 0..segs) {
            val a = a0 + (a1 - a0) * j / segs
            val off = wd * 0.035f * sin(TAU * fq * j / segs + ph)
            val x = if (horiz) a else bb + off
            val y = if (horiz) bb + off else a
            if (j == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        stroke(pt, fade(dark, 0.12f + 0.4f * grain * hash(side, k, 4)), wd * (0.015f + 0.04f * hash(side, k, 5)))
        pt.strokeCap = Paint.Cap.BUTT
        c.drawPath(path, pt)
    }
    if (grain > 0.2f && hash(side, 9, 9) > 0.35f) {
        val ka = a0 + (a1 - a0) * (0.2f + 0.6f * hash(side, 8, 8))
        val kb = b0 + wd * 0.5f
        val ox = if (horiz) ka else kb
        val oy = if (horiz) kb else ka
        val rx = if (horiz) wd * 0.22f else wd * 0.1f
        val ry = if (horiz) wd * 0.1f else wd * 0.22f
        stroke(pt, fade(dark, 0.5f), max(1f, wd * 0.03f)); c.drawOval(RectF(ox - rx, oy - ry, ox + rx, oy + ry), pt)
        stroke(pt, fade(dark, 0.4f), max(1f, wd * 0.025f)); c.drawOval(RectF(ox - rx * 0.5f, oy - ry * 0.5f, ox + rx * 0.5f, oy + ry * 0.5f), pt)
    }
    c.restoreToCount(s)
}

private fun Gx.frWood(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val th = frTh()
    val bl = frContent(c, frRR(r, 0f))
    val main = col("main"); val acc = col("accent")
    val grain = p("grain")
    val l = r.left; val tp = r.top; val rr = r.right; val bt = r.bottom
    val ix0 = l + th; val iy0 = tp + th; val ix1 = rr - th; val iy1 = bt - th
    val poly = Path()
    frPoly(poly, l, tp, rr, tp, ix1, iy0, ix0, iy0)
    frWoodSide(c, pt, poly, true, l, rr, tp, iy0, mix(main, FR_WHITE, 0.14f), acc, grain, 0)
    frPoly(poly, rr, tp, rr, bt, ix1, iy1, ix1, iy0)
    frWoodSide(c, pt, poly, false, tp, bt, ix1, rr, mix(main, FR_BLACK, 0.1f), acc, grain, 1)
    frPoly(poly, l, bt, rr, bt, ix1, iy1, ix0, iy1)
    frWoodSide(c, pt, poly, true, l, rr, iy1, bt, mix(main, FR_BLACK, 0.25f), acc, grain, 2)
    frPoly(poly, l, tp, ix0, iy0, ix0, iy1, l, bt)
    frWoodSide(c, pt, poly, false, tp, bt, l, ix0, mix(main, FR_WHITE, 0.04f), acc, grain, 3)
    // mitred corner seams, rim highlight, inner lip
    stroke(pt, fade(acc, 0.85f), max(1.2f, th * 0.025f)); pt.strokeCap = Paint.Cap.BUTT
    c.drawLine(l, tp, ix0, iy0, pt); c.drawLine(rr, tp, ix1, iy0, pt)
    c.drawLine(rr, bt, ix1, iy1, pt); c.drawLine(l, bt, ix0, iy1, pt)
    stroke(pt, fade(FR_WHITE, 0.25f), th * 0.05f); c.drawRect(frInset(r, th * 0.03f), pt)
    val lip = th * 0.18f * p("lip")
    if (lip > 0f) { stroke(pt, fade(acc, 0.75f), lip); c.drawRect(frInset(r, th - lip * 0.5f), pt) }
    frInnerShadow(c, pt, frRR(RectF(ix0, iy0, ix1, iy1), 0f), fade(FR_BLACK, 0.4f), th * 0.25f, th * 0.08f, th * 0.1f)
    if (p("blocks") >= 0.5f) {
        // square blocks over the corners, with a turned rosette
        for (k in 0 until 4) {
            val x = if (k == 0 || k == 3) l else rr - th
            val y = if (k < 2) tp else bt - th
            fill(pt, mix(main, FR_WHITE, 0.08f)); c.drawRect(x, y, x + th, y + th, pt)
            stroke(pt, fade(acc, 0.85f), max(1f, th * 0.04f)); c.drawRect(x, y, x + th, y + th, pt)
            val cx = x + th / 2f; val cy = y + th / 2f
            stroke(pt, fade(acc, 0.7f), th * 0.06f); c.drawCircle(cx, cy, th * 0.3f, pt)
            fill(pt, mix(main, FR_WHITE, 0.3f)); c.drawCircle(cx, cy, th * 0.15f, pt)
        }
    }
    endBlend(c, bl)
    return true
}

private fun Gx.frGold(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val th = frTh()
    val rad = frRad(r)
    val outer = frRR(r, rad)
    val ri = max(0f, rad - th)
    val inR = frInset(r, th)
    val inner = frRR(inR, ri)
    val bl = frContent(c, outer)
    val main = col("main"); val acc = col("accent")
    val shine = p("shine")
    val lite = mix(main, FR_WHITE, 0.3f + 0.45f * shine)
    val dark = mix(main, acc, 0.65f)
    // gilded body: a diagonal sheen across the whole frame
    fill(pt, main)
    pt.shader = LinearGradient(
        r.left, r.top, r.right, r.bottom, intArrayOf(lite, main, dark, main, lite), floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f), Shader.TileMode.CLAMP,
    )
    c.drawPath(frRing(outer, inner), pt)
    pt.shader = null
    // recessed band that holds the beads
    val mid = frInset(r, th * 0.5f)
    val rm = max(0f, rad - th * 0.5f)
    stroke(pt, fade(acc, 0.55f), th * 0.42f); c.drawRoundRect(mid, rm, rm, pt)
    // groove lines, rim highlights
    val gw = max(1f, th * 0.05f)
    for (f0 in floatArrayOf(0.2f, 0.8f)) {
        val rg = frInset(r, th * f0)
        val rgr = max(0f, rad - th * f0)
        stroke(pt, fade(acc, 0.75f), gw); c.drawRoundRect(rg, rgr, rgr, pt)
    }
    stroke(pt, fade(FR_WHITE, 0.6f * shine), max(1f, th * 0.05f)); c.drawRoundRect(frInset(r, th * 0.06f), max(0f, rad - th * 0.06f), max(0f, rad - th * 0.06f), pt)
    stroke(pt, fade(lite, 0.9f), max(1f, th * 0.05f)); c.drawRoundRect(frInset(r, th * 0.93f), ri, ri, pt)
    // pearl beads along the straight stretches and rosettes in the corners
    val bead = p("bead")
    val corner = th * 0.36f
    if (bead > 0.02f && mid.width() > corner * 4f && mid.height() > corner * 4f) {
        val kind = i("beads")
        val gem = Path()
        val br = th * (0.07f + bead * 0.1f)
        val pitch = max(br * 2.3f, u * 0.004f)
        for (sd in 0 until 4) {
            val horiz = sd % 2 == 0
            val fixed = when (sd) { 0 -> mid.top; 1 -> mid.right; 2 -> mid.bottom else -> mid.left }
            val a0 = (if (horiz) mid.left else mid.top) + corner * 1.4f
            val a1 = (if (horiz) mid.right else mid.bottom) - corner * 1.4f
            val cnt = max(1, ((a1 - a0) / pitch).toInt())
            for (k in 0..cnt) {
                val a = a0 + (a1 - a0) * k / cnt
                val x = if (horiz) a else fixed; val y = if (horiz) fixed else a
                if (kind == 1) {
                    frPoly(gem, x, y - br * 1.2f, x + br * 1.2f, y, x, y + br * 1.2f, x - br * 1.2f, y)
                    fill(pt, lite); c.drawPath(gem, pt)
                    stroke(pt, fade(acc, 0.7f), max(1f, br * 0.2f)); c.drawPath(gem, pt)
                    fill(pt, fade(FR_WHITE, 0.75f * shine)); c.drawCircle(x - br * 0.3f, y - br * 0.3f, br * 0.25f, pt)
                    continue
                }
                if (kind == 2) {
                    // short slanted bars, like a twisted rope
                    stroke(pt, fade(acc, 0.8f), br * 1.1f); c.drawLine(x - br * 0.7f, y - br * 0.7f, x + br * 0.7f, y + br * 0.7f, pt)
                    stroke(pt, lite, br * 0.7f); c.drawLine(x - br * 0.7f, y - br * 0.7f, x + br * 0.7f, y + br * 0.7f, pt)
                    continue
                }
                fill(pt, lite); c.drawCircle(x, y, br, pt)
                stroke(pt, fade(acc, 0.6f), max(1f, br * 0.2f)); c.drawCircle(x, y, br, pt)
                fill(pt, fade(FR_WHITE, 0.75f * shine)); c.drawCircle(x - br * 0.3f, y - br * 0.3f, br * 0.33f, pt)
            }
        }
    }
    for (k in 0 until 4) {
        val x = if (k == 0 || k == 3) mid.left else mid.right
        val y = if (k < 2) mid.top else mid.bottom
        fill(pt, lite); c.drawCircle(x, y, corner, pt)
        stroke(pt, fade(acc, 0.8f), max(1f, th * 0.05f)); c.drawCircle(x, y, corner, pt)
        fill(pt, dark); c.drawCircle(x, y, corner * 0.45f, pt)
        fill(pt, fade(FR_WHITE, 0.7f * shine)); c.drawCircle(x - corner * 0.22f, y - corner * 0.22f, corner * 0.16f, pt)
    }
    frInnerShadow(c, pt, inner, fade(FR_BLACK, 0.4f), th * 0.2f, th * 0.06f, th * 0.09f)
    if (sp != 0) {
        // a band of light wiping across the gilding, |speed| times per loop
        val span = r.width() + r.height()
        val band = span * 0.18f
        val q = fr(sp * t)
        val at = -band + (span + 2f * band) * q
        val x = r.left + at / 2f; val y = r.top + at / 2f
        fill(pt, -1)
        pt.shader = LinearGradient(
            x - band / 2f, y - band / 2f, x + band / 2f, y + band / 2f,
            intArrayOf(0, fade(FR_WHITE, 0.8f), 0), null, Shader.TileMode.CLAMP,
        )
        c.drawPath(frRing(outer, inner), pt)
        pt.shader = null
    }
    endBlend(c, bl)
    return true
}

private fun Gx.frBevel(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val th = frTh()
    val bl = frContent(c, frRR(r, 0f))
    val main = col("main"); val acc = col("accent")
    val k = p("contrast")
    val sunk = p("sunk") > 0.5f
    val hi0 = mix(main, FR_WHITE, 0.25f + 0.65f * k)
    val lo0 = mix(main, acc, 0.3f + 0.7f * k)
    val tl = if (sunk) lo0 else hi0
    val br = if (sunk) hi0 else lo0
    // where the light comes from decides which faces are the bright ones
    val light = i("light")
    val top = if (light == 0 || light == 1) tl else br
    val left = if (light == 0 || light == 3) tl else br
    val right = if (light == 1 || light == 2) tl else br
    val bottom = if (light == 2 || light == 3) tl else br
    val steps = i("steps").coerceIn(1, 3)
    val whole = th
    val poly = Path()
    val tm = Shader.TileMode.CLAMP
    for (step in 0 until steps) {
    // several steps share the thickness, with a flat strip between them
    val q = frInset(r, whole * step / steps)
    val th = if (steps == 1) whole else whole / steps * 0.8f
    val l = q.left; val tp = q.top; val rr = q.right; val bt = q.bottom
    val ix0 = l + th; val iy0 = tp + th; val ix1 = rr - th; val iy1 = bt - th
    fun face(colr: Int, x0: Float, y0: Float, x1: Float, y1: Float) {
        fill(pt, colr)
        pt.shader = LinearGradient(x0, y0, x1, y1, colr, mix(colr, main, 0.6f), tm)
    }
    face(top, 0f, tp, 0f, iy0); c.drawPath(frPoly(poly, l, tp, rr, tp, ix1, iy0, ix0, iy0), pt)
    face(mix(left, main, 0.35f), l, 0f, ix0, 0f); c.drawPath(frPoly(poly, l, tp, ix0, iy0, ix0, iy1, l, bt), pt)
    face(mix(right, main, 0.35f), rr, 0f, ix1, 0f); c.drawPath(frPoly(poly, rr, tp, rr, bt, ix1, iy1, ix1, iy0), pt)
    face(bottom, 0f, bt, 0f, iy1); c.drawPath(frPoly(poly, l, bt, rr, bt, ix1, iy1, ix0, iy1), pt)
    pt.shader = null
    stroke(pt, fade(acc, 0.5f), max(1f, th * 0.03f)); pt.strokeCap = Paint.Cap.BUTT
    c.drawLine(l, tp, ix0, iy0, pt); c.drawLine(rr, tp, ix1, iy0, pt); c.drawLine(rr, bt, ix1, iy1, pt); c.drawLine(l, bt, ix0, iy1, pt)
    stroke(pt, fade(acc, 0.7f), max(1.2f, th * 0.045f)); c.drawRect(frInset(q, th * 0.02f), pt)
    stroke(pt, fade(if (sunk) hi0 else lo0, 0.6f), max(1f, th * 0.03f)); c.drawRect(frInset(q, th * 0.97f), pt)
    }
    endBlend(c, bl)
    return true
}

private fun Gx.frInsetShadow(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val rad = frRad(r)
    val kind = i("shape")
    val shape = if (kind == 0) frRR(r, rad) else frShape(r, kind == 2)
    val bl = frContent(c, shape)
    val main = col("main"); val acc = col("accent")
    val d = (0.01f + p("size") * 0.12f) * u
    val a = Math.toRadians(p("angle").toDouble() + 360.0 * sp * t)
    val lx = cos(a).toFloat(); val ly = sin(a).toFloat()    // toward the light
    val st = p("strength")
    frInnerShadow(c, pt, shape, fade(main, 0.9f * st), d, -lx * d * 0.5f, -ly * d * 0.5f)
    frInnerShadow(c, pt, shape, fade(main, 0.7f * st), d * 0.25f, -lx * d * 0.15f, -ly * d * 0.15f)
    frInnerShadow(c, pt, shape, fade(FR_WHITE, 0.22f * st), d * 0.3f, lx * d * 0.2f, ly * d * 0.2f)
    val rim = frInset(r, d * 0.05f)
    stroke(pt, fade(acc, 0.35f), max(1f, d * 0.1f)); c.drawPath(if (kind == 0) frRR(rim, rad) else frShape(rim, kind == 2), pt)
    endBlend(c, bl)
    return true
}

/**
 * The rectangle [rect] with its four corners cut off by triangles (style 0), circles (1) or squares (2)
 * of [size] around the corners of [centers]; style 3 punches half circles into the left and right sides.
 */
private fun frNotchPath(rect: RectF, centers: RectF, style: Int, size: Float): Path {
    val base = Path().apply { addRect(rect, Path.Direction.CW) }
    if (size < 0.5f) return base
    val cut = Path()
    for (k in 0 until 4) {
        val x = if (k == 0 || k == 3) centers.left else centers.right
        val y = if (k < 2) centers.top else centers.bottom
        val sx = if (k == 0 || k == 3) 1f else -1f
        val sy = if (k < 2) 1f else -1f
        cut.reset()
        if (style == 0) frPoly(cut, x - sx * 0.5f, y - sy * 0.5f, x + sx * size, y - sy * 0.5f, x - sx * 0.5f, y + sy * size)
        else if (style == 2) cut.addRect(min(x - sx * 0.5f, x + sx * size), min(y - sy * 0.5f, y + sy * size), max(x - sx * 0.5f, x + sx * size), max(y - sy * 0.5f, y + sy * size), Path.Direction.CW)
        else if (style == 3) {
            if (k > 1) continue
            cut.addCircle(x, centers.centerY(), size, Path.Direction.CW)
        } else cut.addCircle(x, y, size, Path.Direction.CW)
        base.op(cut, Path.Op.DIFFERENCE)
    }
    return base
}

private fun Gx.frNotch(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val th = frTh() * 0.9f
    val cn = min((0.02f + p("notch") * 0.16f) * u, min(r.width(), r.height()) * 0.3f)
    val style = i("style")
    val outer = frNotchPath(r, r, style, cn)
    val inR = frInset(r, th)
    val inner = if (style == 0) frNotchPath(inR, inR, 0, max(0f, cn - th * 0.586f)) else frNotchPath(inR, r, style, cn + th)
    val bl = frContent(c, outer)
    val main = col("main"); val acc = col("accent")
    fill(pt, main); c.drawPath(frRing(outer, inner), pt)
    stroke(pt, fade(acc, 0.6f), max(1f, th * 0.04f)); c.drawPath(outer, pt)
    if (p("dash") > 0.5f) {
        val mid = frInset(r, th * 0.5f)
        val line = if (style == 0) frNotchPath(mid, mid, 0, max(0f, cn - th * 0.29f)) else frNotchPath(mid, r, style, cn + th * 0.5f)
        stroke(pt, acc, max(1f, th * 0.07f)); pt.strokeCap = Paint.Cap.BUTT
        pt.pathEffect = DashPathEffect(floatArrayOf(th * 0.2f, th * 0.15f), 0f)
        c.drawPath(line, pt)
        pt.pathEffect = null
    }
    endBlend(c, bl)
    return true
}

// ---- F: playful frames --------------------------------------------------------------------------------

private fun Gx.frTape(c: Canvas, pt: Paint): Boolean {
    val r0 = frRect() ?: return frPlain(c)
    val wT = (0.02f + p("size") * 0.08f) * u
    val len = wT * (2.2f + p("length") * 3f)
    val pad = len * 0.22f
    val r = frInset(r0, pad)
    if (r.width() < 16f || r.height() < 16f) return frPlain(c)
    val bl = frContent(c, frRR(r, p("round") * 0.3f * min(r.width(), r.height())))
    val main = col("main"); val acc = col("accent")
    val pat = i("pattern")
    val body = Path()
    val teeth = max(3, (wT / (u * 0.01f)).toInt())
    val za = wT * 0.07f
    val place = i("place")
    for (k in 0 until (if (place == 0) 4 else 2)) {
        val sx = if (k == 0 || k == 3) 1f else -1f
        val sy = if (k < 2) 1f else -1f
        var x = (if (k == 0 || k == 3) r.left else r.right) + sx * wT * 0.2f
        var y = (if (k < 2) r.top else r.bottom) + sy * wT * 0.2f
        var base = if (k % 2 == 0) -45f else 45f
        if (place == 1) { x = r.centerX(); y = if (k == 0) r.top else r.bottom; base = 0f }
        if (place == 2) { x = if (k == 0) r.left else r.right; y = r.centerY(); base = 90f }
        val ang = base + (hash(k, 1) - 0.5f) * 10f + p("sway") * 5f * osc(sp, hash(k, 2))
        val tcol = if (k % 2 == 0) main else acc
        val pcol = if (k % 2 == 0) acc else main
        // the strip with torn (zigzag) ends
        body.reset()
        for (j in 0..teeth) {
            val yy = -wT / 2f + wT * j / teeth
            val xx = -len / 2f + (if (j % 2 == 0) 0f else za)
            if (j == 0) body.moveTo(xx, yy) else body.lineTo(xx, yy)
        }
        for (j in teeth downTo 0) {
            val yy = -wT / 2f + wT * j / teeth
            body.lineTo(len / 2f - (if (j % 2 == 0) 0f else za), yy)
        }
        body.close()
        val s = c.save()
        c.translate(x, y); c.rotate(ang)
        c.save(); c.translate(0f, wT * 0.08f)
        fill(pt, fade(FR_BLACK, 0.28f)); pt.maskFilter = BlurMaskFilter(max(1f, wT * 0.12f), BlurMaskFilter.Blur.NORMAL)
        c.drawPath(body, pt); pt.maskFilter = null
        c.restore()
        fill(pt, fade(tcol, 0.88f)); c.drawPath(body, pt)
        c.save(); c.clipPath(body)
        when (pat) {
            0 -> {
                val stp = wT * 0.4f
                var xx = -len / 2f - wT
                stroke(pt, fade(pcol, 0.6f), wT * 0.15f); pt.strokeCap = Paint.Cap.BUTT
                while (xx < len / 2f + wT) { c.drawLine(xx, -wT / 2f, xx + wT, wT / 2f, pt); xx += stp }
            }
            1 -> {
                val stp = wT * 0.4f
                fill(pt, fade(pcol, 0.7f))
                var yy = -wT / 2f + stp * 0.5f; var row = 0
                while (yy < wT / 2f) {
                    var xx = -len / 2f + stp * (if (row % 2 == 0) 0.5f else 1f)
                    while (xx < len / 2f) { c.drawCircle(xx, yy, wT * 0.09f, pt); xx += stp }
                    yy += stp * 0.8f; row++
                }
            }
            3 -> {
                val stp = wT / 3f
                fill(pt, fade(pcol, 0.65f))
                var xx = -len / 2f - wT * 0.1f; var col0 = 0
                while (xx < len / 2f) {
                    for (row in 0 until 3) if ((row + col0) % 2 == 0) c.drawRect(xx, -wT / 2f + row * stp, xx + stp, -wT / 2f + (row + 1) * stp, pt)
                    xx += stp; col0++
                }
            }
            4 -> {
                stroke(pt, fade(pcol, 0.7f), wT * 0.1f); pt.strokeCap = Paint.Cap.BUTT
                val stp = wT * 0.35f
                var xx = -len / 2f - stp; var up = false
                while (xx < len / 2f + stp) {
                    val y0 = if (up) -wT * 0.2f else wT * 0.2f
                    c.drawLine(xx, y0, xx + stp, -y0, pt)
                    xx += stp; up = !up
                }
            }
            else -> {
                stroke(pt, fade(pcol, 0.7f), wT * 0.08f)
                c.drawLine(-len / 2f, -wT * 0.3f, len / 2f, -wT * 0.3f, pt); c.drawLine(-len / 2f, wT * 0.3f, len / 2f, wT * 0.3f, pt)
            }
        }
        fill(pt, fade(FR_WHITE, 0.18f)); c.drawRect(-len / 2f, -wT / 2f, len / 2f, -wT * 0.18f, pt)
        c.restore()
        c.restoreToCount(s)
    }
    endBlend(c, bl)
    return true
}

/** The "Bumps" of the sticker and blob edges: [lobes] small waves around, turning with the speed. */
private fun Gx.frLobes(th0: Float, lobes: Int, amp: Float): Float = if (lobes == 0) 0f else amp * sin(lobes * th0 + TAU * sp * t)

private fun Gx.frSticker(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val th = frTh()
    val sh = p("shadow")
    val sm = sh * th * 0.3f
    val amp = th * 0.35f * p("wobble")
    val ex = 2f + (1f - p("round")) * 8f
    val cx = r.centerX(); val cy = r.centerY() - sm * 0.3f
    val lobes = i("lobes")
    val bump = if (lobes == 0) 0f else th * 0.22f
    val a = r.width() / 2f - amp - sm - bump; val b2 = r.height() / 2f - amp - sm - bump
    if (a - th < 4f || b2 - th < 4f) return frPlain(c)
    val ph1 = hash(1, 2, 3); val ph2 = hash(4, 5, 6)
    val outer = frBlob(Path(), cx, cy, a, b2, ex) { th0 -> frWob(th0, amp, ph1, sp) + frLobes(th0, lobes, bump) }
    val inner = frBlob(Path(), cx, cy, a - th, b2 - th, ex) { th0 -> frWob(th0, amp * 0.5f, ph2, -sp) + frLobes(th0, lobes, bump * 0.6f) }
    val bl = frContent(c, outer)
    val main = col("main"); val acc = col("accent")
    if (sh > 0.01f) frShadowOut(c, pt, outer, fade(FR_BLACK, 0.45f * sh), max(1f, th * 0.12f), 0f, sm * 0.7f)
    fill(pt, main); c.drawPath(frRing(outer, inner), pt)
    stroke(pt, fade(acc, 0.9f), max(1f, th * 0.045f)); c.drawPath(inner, pt)
    stroke(pt, fade(acc, 0.35f), max(1f, th * 0.025f)); c.drawPath(outer, pt)
    val style = i("style")
    if (style != 0) {
        val mid = frBlob(Path(), cx, cy, a - th / 2f, b2 - th / 2f, ex) { th0 -> frWob(th0, amp * 0.75f, ph1, sp) + frLobes(th0, lobes, bump * 0.8f) }
        stroke(pt, acc, max(1f, th * (if (style == 1) 0.08f else 0.18f)))
        if (style == 1) { pt.strokeCap = Paint.Cap.BUTT; pt.pathEffect = DashPathEffect(floatArrayOf(th * 0.25f, th * 0.18f), 0f) }
        c.drawPath(mid, pt)
        pt.pathEffect = null
    }
    endBlend(c, bl)
    return true
}

private fun Gx.frComic(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val th = frTh() * 0.8f
    val sm = p("shadow") * th * 0.9f
    val steps = if (sp == 0) 1 else abs(sp) * 3
    val ss = if (sp == 0) 0 else step(steps) % steps
    val jit = p("wobble") * th * 0.35f
    val dir = i("dir")
    // which way the drop shadow falls; room for it is left on that side
    val dx = if (dir == 1 || dir == 2) -1f else 1f
    val dy = if (dir >= 2) -1f else 1f
    val bx = RectF(
        r.left + jit + (if (dx < 0f) sm else 0f), r.top + jit + (if (dy < 0f) sm else 0f),
        r.right - (if (dx > 0f) sm else 0f) - jit, r.bottom - (if (dy > 0f) sm else 0f) - jit,
    )
    if (bx.width() < th * 4f || bx.height() < th * 4f) return frPlain(c)
    fun j(k: Int, ax: Int) = (hash(k, ax, ss * 7 + 1) - 0.5f) * 2f * jit
    val ox = floatArrayOf(bx.left + j(0, 0), bx.right + j(1, 0), bx.right + j(2, 0), bx.left + j(3, 0))
    val oy = floatArrayOf(bx.top + j(0, 1), bx.top + j(1, 1), bx.bottom + j(2, 1), bx.bottom + j(3, 1))
    val tT = th * (0.75f + 0.5f * hash(1, 1, ss * 5 + 2)); val tR = th * (0.75f + 0.5f * hash(2, 1, ss * 5 + 2))
    val tB = th * (0.75f + 0.5f * hash(3, 1, ss * 5 + 2)); val tL = th * (0.75f + 0.5f * hash(4, 1, ss * 5 + 2))
    val ix = floatArrayOf(ox[0] + tL, ox[1] - tR, ox[2] - tR, ox[3] + tL)
    val iy = floatArrayOf(oy[0] + tT, oy[1] + tT, oy[2] - tB, oy[3] - tB)
    val outer = frPoly(Path(), ox[0], oy[0], ox[1], oy[1], ox[2], oy[2], ox[3], oy[3])
    val inner = frPoly(Path(), ix[0], iy[0], ix[1], iy[1], ix[2], iy[2], ix[3], iy[3])
    val bl = frContent(c, outer)
    val main = col("main"); val acc = col("accent")
    val style = i("style")
    if (sm > 0.5f) {
        if (style == 2) {
            // the shadow as a screen of dots
            val s = c.save()
            c.clipOutPath(outer)
            c.translate(dx * sm, dy * sm)
            c.clipPath(outer)
            fill(pt, main)
            val cell = max(2f, sm * 0.28f)
            var row = 0
            var y = r.top - sm
            while (y < r.bottom + sm) {
                var x = r.left - sm + (if (row % 2 == 0) 0f else cell / 2f)
                while (x < r.right + sm) {
                    if (x < bx.left + th * 2f || x > bx.right - th * 2f || y < bx.top + th * 2f || y > bx.bottom - th * 2f) c.drawCircle(x, y, cell * 0.38f, pt)
                    x += cell
                }
                y += cell * 0.87f; row++
            }
            c.restoreToCount(s)
        } else frShadowOut(c, pt, outer, main, 0f, dx * sm, dy * sm)
    }
    fill(pt, main); c.drawPath(frRing(outer, inner), pt)
    val g = th * 0.2f
    val gl = frPoly(Path(), ix[0] + g, iy[0] + g, ix[1] - g, iy[1] + g, ix[2] - g, iy[2] - g, ix[3] + g, iy[3] - g)
    stroke(pt, acc, max(1f, th * 0.07f)); pt.strokeJoin = Paint.Join.MITER; c.drawPath(gl, pt)
    if (style == 1) {
        // a second ruled line inside the panel
        val g2 = th * 0.45f
        val l2 = frPoly(Path(), ix[0] + g2, iy[0] + g2, ix[1] - g2, iy[1] + g2, ix[2] - g2, iy[2] - g2, ix[3] + g2, iy[3] - g2)
        stroke(pt, main, max(1f, th * 0.14f)); pt.strokeJoin = Paint.Join.MITER; c.drawPath(l2, pt)
    }
    endBlend(c, bl)
    return true
}

private fun Gx.frCloud(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    // the puff setting is 1× in the middle
    val rb = max(u * 0.015f, frTh() / 2.5f) * (1f + (p("puff") - 0.5f) * 0.9f)
    val burst = i("edge") == 1
    val bx = frInset(r, rb * 1.45f)
    val win = frInset(r, rb * 2.75f)
    if (win.width() < rb * 2f || win.height() < rb * 2f) return frPlain(c)
    val bob = p("bob")
    val cloud = Path()
    cloud.addRoundRect(bx, rb, rb, Path.Direction.CW)
    var idx = 0
    for (sd in 0 until 4) {
        val x0 = if (sd == 0 || sd == 3) bx.left else bx.right
        val y0 = if (sd < 2) bx.top else bx.bottom
        val x1 = if (sd == 0 || sd == 1) bx.right else bx.left
        val y1 = if (sd == 1 || sd == 2) bx.bottom else bx.top
        val nx = when (sd) { 1 -> 1f; 3 -> -1f; else -> 0f }
        val ny = when (sd) { 0 -> -1f; 2 -> 1f; else -> 0f }
        val len = abs(x1 - x0) + abs(y1 - y0)
        val k = max(2, (len / (rb * 1.5f)).roundToInt())
        for (jj in 0 until k) {
            val f = jj.toFloat() / k
            val ph = hash(idx, 7); idx++
            val rr = rb * (1.05f + 0.1f * bob * osc(sp, ph))
            val off = rb * 0.12f * bob * osc(sp, ph + 0.25f)
            val px = x0 + (x1 - x0) * f + nx * off; val py = y0 + (y1 - y0) * f + ny * off
            if (burst) {
                // a spike outwards, its foot one and a half puffs wide
                val tx = (x1 - x0) / len * rb * 0.9f; val ty = (y1 - y0) / len * rb * 0.9f
                val tip = rr * 1.4f
                cloud.moveTo(px - tx, py - ty); cloud.lineTo(px + nx * tip, py + ny * tip); cloud.lineTo(px + tx, py + ty); cloud.close()
            } else cloud.addCircle(px, py, rr, Path.Direction.CW)
        }
    }
    val bl = frContent(c, cloud)
    val main = col("main"); val acc = col("accent")
    val winP = frRR(win, rb * 0.4f)
    val s = c.save()
    c.clipOutPath(winP)
    c.save(); c.translate(0f, rb * 0.22f)
    fill(pt, acc); c.drawPath(cloud, pt)
    c.restore()
    fill(pt, main); c.drawPath(cloud, pt)
    c.restoreToCount(s)
    stroke(pt, fade(acc, 0.9f), max(1f, rb * 0.12f)); c.drawPath(winP, pt)
    endBlend(c, bl)
    return true
}

private fun Gx.frBlobFx(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val th = frTh()
    val amp = th * 0.4f * p("wobble")
    val ex = 2f + (1f - p("round")) * 6f
    val cx = r.centerX(); val cy = r.centerY()
    val lobes = i("lobes")
    val bump = if (lobes == 0) 0f else th * 0.22f
    val a = r.width() / 2f - amp - bump; val b2 = r.height() / 2f - amp - bump
    if (a - th < 4f || b2 - th < 4f) return frPlain(c)
    val ph1 = hash(1, 2, 3); val ph2 = hash(4, 5, 6)
    val outer = frBlob(Path(), cx, cy, a, b2, ex) { th0 -> frWob(th0, amp, ph1, sp) + frLobes(th0, lobes, bump) }
    val inner = frBlob(Path(), cx, cy, a - th, b2 - th, ex) { th0 -> frWob(th0, amp * 0.6f, ph2, -sp) + frLobes(th0, lobes, bump * 0.6f) }
    val bl = frContent(c, outer)
    val main = col("main"); val acc = col("accent")
    fill(pt, main)
    pt.shader = LinearGradient(r.left, r.top, r.right, r.bottom, mix(main, FR_WHITE, 0.25f), mix(main, FR_BLACK, 0.2f), Shader.TileMode.CLAMP)
    c.drawPath(frRing(outer, inner), pt)
    pt.shader = null
    // jelly gloss on the upper left
    val gloss = frBlob(Path(), cx, cy, a - th * 0.3f, b2 - th * 0.3f, ex) { th0 -> frWob(th0, amp * 0.8f, ph1, sp) + frLobes(th0, lobes, bump * 0.8f) }
    val shine = p("gloss") * 2f
    stroke(pt, acc, th * 0.13f * shine)
    pt.shader = LinearGradient(r.left, r.top, cx, cy, fade(acc, 0.9f), fade(acc, 0f), Shader.TileMode.CLAMP)
    if (shine > 0f) c.drawPath(gloss, pt)
    pt.shader = null
    stroke(pt, fade(acc, 0.55f), max(1f, th * 0.04f)); c.drawPath(inner, pt)
    endBlend(c, bl)
    return true
}

private fun Gx.frDoodle(c: Canvas, pt: Paint): Boolean {
    val r0 = frRect() ?: return frPlain(c)
    val lw = (0.003f + p("size") * 0.014f) * u
    val amp = lw * (0.6f + p("wobble") * 2.5f)
    val dsz = lw * 5f
    val r = frInset(r0, amp * 2f + lw + (if (i("count") > 0) dsz * 0.4f else 0f))
    if (r.width() < dsz * 4f || r.height() < dsz * 4f) return frPlain(c)
    val rad = p("round") * 0.3f * min(r.width(), r.height())
    val steps = if (sp == 0) 1 else abs(sp) * 3
    val ss = if (sp == 0) 0 else step(steps) % steps
    val bl = frContent(c, frRR(r, rad))
    val main = col("main"); val acc = col("accent")
    val per = FrPer(r.left, r.top, r.right, r.bottom, rad)
    val o = FloatArray(4)
    val path = Path()
    val pts = 150
    for (pass in 0 until i("passes").coerceIn(1, 4)) {
        path.reset()
        val s0 = hash(pass, 3, ss) * per.len * 0.2f
        val span = per.len * (1.03f + 0.02f * pass)
        for (k in 0..pts) {
            val s = s0 + span * k / pts
            per.at(s, o)
            val off = amp * frVn(k * 0.3f + pass * 11f, pass + 1, ss * 13 + 5)
            val x = o[0] - o[3] * off; val y = o[1] + o[2] * off
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        stroke(pt, if (pass == 0) main else fade(main, 0.75f), if (pass == 0) lw else lw * 0.65f)
        c.drawPath(path, pt)
    }
    // little doodles in the corners, shaking in steps
    val cnt = i("count")
    val sp2 = Path()
    for (k in 0 until min(4, cnt)) {
        val x = if (k == 0 || k == 3) r.left else r.right
        val y = if (k < 2) r.top else r.bottom
        val sx = if (k == 0 || k == 3) 1f else -1f
        val sy = if (k < 2) 1f else -1f
        val s = c.save()
        c.translate(x + sx * dsz * 1.3f + (hash(k, 1, ss) - 0.5f) * lw * 1.5f, y + sy * dsz * 1.3f + (hash(k, 2, ss) - 0.5f) * lw * 1.5f)
        c.rotate((hash(k, 3, ss) - 0.5f) * 14f)
        stroke(pt, acc, lw * 0.8f)
        val only = i("doodle")
        when (if (only == 0) k else only - 1) {
            0 -> { star(sp2, 0f, 0f, dsz, 5, 0.45f); c.drawPath(sp2, pt) }
            1 -> { heart(sp2, 0f, 0f, dsz * 0.85f); c.drawPath(sp2, pt) }
            2 -> { star(sp2, 0f, 0f, dsz, 4, 0.2f); c.drawPath(sp2, pt); c.drawCircle(0f, 0f, dsz * 0.12f, pt) }
            else -> {
                sp2.reset()
                for (q in 0..40) {
                    val an = q * 0.45f; val rr = dsz * 0.05f + dsz * 0.9f * q / 40f
                    val px = rr * cos(an); val py = rr * sin(an)
                    if (q == 0) sp2.moveTo(px, py) else sp2.lineTo(px, py)
                }
                c.drawPath(sp2, pt)
            }
        }
        c.restoreToCount(s)
    }
    endBlend(c, bl)
    return true
}

private fun Gx.frBunting(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val th = frTh() * 0.85f
    val fw = th; val fh = th * 1.25f
    val bl = frContent(c, frRR(r, frRad(r)))
    val main = col("main"); val acc = col("accent")
    val third = mix(main, acc, 0.5f)
    val string = mix(main, FR_BLACK, 0.55f)
    val which = when (i("strings")) { 0 -> intArrayOf(0); 1 -> intArrayOf(0, 2); else -> intArrayOf(0, 1, 2, 3) }
    val all = which.size == 4
    val padS = fh * 0.12f
    val flag = Path(); val cord = Path()
    val shape = i("flag")
    for (sd in which) {
        var x0: Float; var y0: Float; var x1: Float; var y1: Float; val nx: Float; val ny: Float
        when (sd) {
            0 -> { x0 = r.left; y0 = r.top + padS; x1 = r.right; y1 = y0; nx = 0f; ny = 1f }
            1 -> { x0 = r.right - padS; y0 = r.top; x1 = x0; y1 = r.bottom; nx = -1f; ny = 0f }
            2 -> { x0 = r.right; y0 = r.bottom - padS; x1 = r.left; y1 = y0; nx = 0f; ny = -1f }
            else -> { x0 = r.left + padS; y0 = r.bottom; x1 = x0; y1 = r.top; nx = 1f; ny = 0f }
        }
        if (all) {
            val dx = x1 - x0; val dy = y1 - y0
            val l = max(1f, abs(dx) + abs(dy)); val e = fh * 0.8f
            x0 += dx / l * e; y0 += dy / l * e; x1 -= dx / l * e; y1 -= dy / l * e
        }
        val chord = abs(x1 - x0) + abs(y1 - y0)
        val sag = p("sag") * chord * 0.07f
        val qx = (x0 + x1) / 2f + nx * 2f * sag; val qy = (y0 + y1) / 2f + ny * 2f * sag
        cord.reset(); cord.moveTo(x0, y0); cord.quadTo(qx, qy, x1, y1)
        stroke(pt, string, max(1f, u * 0.0028f)); c.drawPath(cord, pt)
        fill(pt, string); c.drawCircle(x0, y0, max(2f, th * 0.1f), pt); c.drawCircle(x1, y1, max(2f, th * 0.1f), pt)
        val cnt = max(3, (chord / (fw * 1.15f)).toInt())
        fun bz(uu: Float, out: FloatArray) {
            val v = 1f - uu
            out[0] = v * v * x0 + 2f * uu * v * qx + uu * uu * x1
            out[1] = v * v * y0 + 2f * uu * v * qy + uu * uu * y1
        }
        val pa = FloatArray(2); val pb = FloatArray(2)
        for (k in 0 until cnt) {
            val u0 = (k + 0.08f) / cnt; val u1 = (k + 0.92f) / cnt
            bz(u0, pa); bz(u1, pb)
            val mx = (pa[0] + pb[0]) / 2f; val my = (pa[1] + pb[1]) / 2f
            val th2 = 0.22f * osc(sp, (u0 + sd * 0.25f) * 0.9f)
            val vx = nx * fh; val vy = ny * fh
            val ax = mx + vx * cos(th2) - vy * sin(th2); val ay = my + vx * sin(th2) + vy * cos(th2)
            // from the middle of the string to the tip, and half the flag's width along it
            val ex = ax - mx; val ey = ay - my
            val wx = (pb[0] - pa[0]) / 2f; val wy = (pb[1] - pa[1]) / 2f
            when (shape) {
                1 -> frPoly(flag, pa[0], pa[1], pb[0], pb[1], pb[0] + ex, pb[1] + ey, mx + ex * 0.6f, my + ey * 0.6f, pa[0] + ex, pa[1] + ey)
                2 -> {
                    flag.reset(); flag.moveTo(pa[0], pa[1]); flag.lineTo(pb[0], pb[1])
                    flag.cubicTo(pb[0] + ex * 1.15f, pb[1] + ey * 1.15f, pa[0] + ex * 1.15f, pa[1] + ey * 1.15f, pa[0], pa[1]); flag.close()
                }
                3 -> frPoly(flag, pa[0], pa[1], pb[0], pb[1], mx + ex * 0.75f + wx, my + ey * 0.75f + wy, mx + ex * 0.75f - wx, my + ey * 0.75f - wy)
                else -> frPoly(flag, pa[0], pa[1], pb[0], pb[1], ax, ay)
            }
            val colr = when (k % 3) { 0 -> main; 1 -> acc; else -> third }
            fill(pt, colr); c.drawPath(flag, pt)
            fill(pt, fade(FR_WHITE, 0.45f))
            c.drawCircle(mx + (ax - mx) * 0.3f, my + (ay - my) * 0.3f, fw * 0.07f, pt)
        }
    }
    endBlend(c, bl)
    return true
}

private fun Gx.frMarquee(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val br = (0.008f + p("size") * 0.03f) * u
    val plateW = br * 2.7f
    val line = frInset(r, plateW / 2f)
    if (line.width() < br * 6f || line.height() < br * 6f) return frPlain(c)
    val rad = p("round") * 0.3f * min(r.width(), r.height())
    val bl = frContent(c, frRR(r, rad))
    val main = col("main"); val acc = col("accent")
    val rl = max(0f, rad - plateW / 2f)
    val per = FrPer(line.left, line.top, line.right, line.bottom, rl)
    if (p("plate") > 0.5f) {
        stroke(pt, mix(acc, FR_BLACK, 0.7f), plateW); c.drawRoundRect(line, rl, rl, pt)
        stroke(pt, fade(acc, 0.8f), max(1f, br * 0.12f))
        c.drawRoundRect(frInset(r, br * 0.06f), rad, rad, pt)
        val ri = max(0f, rl - plateW / 2f)
        c.drawRoundRect(frInset(line, plateW / 2f - br * 0.06f), ri, ri, pt)
    }
    var slots = (per.len / (2f * br * (1.4f + p("spacing") * 1.6f))).roundToInt()
    slots = (slots / 2 * 2).coerceIn(8, 160)
    val cyc = max(1, slots / 4)
    val glow = p("glow")
    val unlit = mix(main, FR_BLACK, 0.65f)
    val o = FloatArray(4)
    val chase = i("chase")
    val shape = i("bulb")
    val bulb = Path()
    fun lamp(x: Float, y: Float) {
        when (shape) {
            0 -> c.drawCircle(x, y, br, pt)
            1 -> c.drawRoundRect(x - br * 0.88f, y - br * 0.88f, x + br * 0.88f, y + br * 0.88f, br * 0.25f, br * 0.25f, pt)
            else -> {
                when (shape) {
                    2 -> frPoly(bulb, x, y - br * 1.25f, x + br * 1.25f, y, x, y + br * 1.25f, x - br * 1.25f, y)
                    3 -> star(bulb, x, y, br * 1.35f, 5, 0.5f)
                    else -> heart(bulb, x, y, br * 1.05f)
                }
                c.drawPath(bulb, pt)
            }
        }
    }
    for (k in 0 until slots) {
        per.at((k + 0.5f) * per.len / slots, o)
        val wv = 0.5f + 0.5f * cos(TAU * (k * cyc.toFloat() / slots - sp * t))
        val b2 = when (chase) {
            1 -> if ((k + floor(fr(sp * t) * 2f).toInt()) % 2 == 0) 1f else 0f
            2 -> pulse(sp)
            3 -> (0.5f + 0.5f * osc(sp, hash(k, 11))).pow(3f)
            else -> wv * wv
        }
        val x = o[0]; val y = o[1]
        if (glow > 0.02f && b2 > 0.05f) {
            fill(pt, main)
            pt.shader = RadialGradient(x, y, br * 2.6f, fade(mix(main, acc, 0.3f), 0.6f * b2 * glow), fade(acc, 0f), Shader.TileMode.CLAMP)
            c.drawCircle(x, y, br * 2.6f, pt)
            pt.shader = null
        }
        fill(pt, mix(unlit, mix(main, FR_WHITE, 0.35f), 0.15f + 0.85f * b2)); lamp(x, y)
        stroke(pt, fade(acc, 0.9f), max(1f, br * 0.18f)); lamp(x, y)
        fill(pt, fade(FR_WHITE, 0.25f + 0.55f * b2)); c.drawCircle(x - br * 0.3f, y - br * 0.3f, br * 0.3f, pt)
    }
    endBlend(c, bl)
    return true
}

private fun Gx.frPinking(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val th = frTh()
    val amp = min(th * 0.22f, 0.3f * th)
    val pitch = (0.012f + p("tooth") * 0.03f) * u
    // zigzag outline: a tooth count per side, tips on the corners
    val zig = Path()
    var first = true
    val edge = i("edge")
    for (sd in 0 until 4) {
        val x0 = if (sd == 0 || sd == 3) r.left else r.right
        val y0 = if (sd < 2) r.top else r.bottom
        val x1 = if (sd == 0 || sd == 1) r.right else r.left
        val y1 = if (sd == 1 || sd == 2) r.bottom else r.top
        val nx = when (sd) { 1 -> -1f; 3 -> 1f; else -> 0f }
        val ny = when (sd) { 0 -> 1f; 2 -> -1f; else -> 0f }
        val len = abs(x1 - x0) + abs(y1 - y0)
        val cnt = max(2, (len / pitch).roundToInt())
        fun px(f: Float, d: Float) = x0 + (x1 - x0) * f + nx * d
        fun py(f: Float, d: Float) = y0 + (y1 - y0) * f + ny * d
        when (edge) {
            // scallops: arches from notch to notch
            1 -> for (j in 0 until cnt) {
                val f0 = j.toFloat() / cnt; val fm = (j + 0.5f) / cnt; val f1 = (j + 1f) / cnt
                if (first) { zig.moveTo(px(f0, amp), py(f0, amp)); first = false } else zig.lineTo(px(f0, amp), py(f0, amp))
                zig.quadTo(px(fm, -amp), py(fm, -amp), px(f1, amp), py(f1, amp))
            }
            // square teeth
            2 -> for (j in 0 until cnt) {
                val f0 = j.toFloat() / cnt; val fm = (j + 0.5f) / cnt; val f1 = (j + 1f) / cnt
                if (first) { zig.moveTo(px(f0, 0f), py(f0, 0f)); first = false } else zig.lineTo(px(f0, 0f), py(f0, 0f))
                zig.lineTo(px(fm, 0f), py(fm, 0f)); zig.lineTo(px(fm, amp), py(fm, amp)); zig.lineTo(px(f1, amp), py(f1, amp))
            }
            else -> for (j in 0 until 2 * cnt) {
                val f = j.toFloat() / (2 * cnt)
                val d = if (j % 2 == 1) amp else 0f
                val x = px(f, d); val y = py(f, d)
                if (first) { zig.moveTo(x, y); first = false } else zig.lineTo(x, y)
            }
        }
    }
    zig.close()
    val inR = frInset(r, th)
    if (inR.width() < 8f || inR.height() < 8f) return frPlain(c)
    val win = frRR(inR, u * 0.004f)
    val bl = frContent(c, zig)
    val main = col("main"); val acc = col("accent")
    fill(pt, main); c.drawPath(frRing(zig, win), pt)
    stroke(pt, fade(acc, 0.35f), max(1f, th * 0.025f)); c.drawPath(zig, pt)
    frInnerShadow(c, pt, win, fade(FR_BLACK, 0.35f), th * 0.2f, th * 0.05f, th * 0.08f)
    // running stitches, marching by whole dashes per loop
    val dl = th * 0.22f; val dg = th * 0.16f
    val line = frInset(r, th * 0.55f)
    val stitch = i("stitch")
    if (stitch == 0) {
        stroke(pt, acc, max(1f, th * 0.07f)); pt.strokeCap = Paint.Cap.BUTT
        pt.pathEffect = DashPathEffect(floatArrayOf(dl, dg), -sp * 4f * t * (dl + dg))
        c.drawRoundRect(line, 0f, 0f, pt)
        pt.pathEffect = null
    } else if (stitch == 1 && line.width() > 0f && line.height() > 0f) {
        // crosses, marching whole stitches per loop
        val per = FrPer(line.left, line.top, line.right, line.bottom, 0f)
        val cnt = max(4, (per.len / (th * 0.5f)).toInt())
        val step = per.len / cnt
        val s = th * 0.13f
        val o = FloatArray(4)
        stroke(pt, acc, max(1f, th * 0.06f))
        for (k in 0 until cnt) {
            per.at((k + 0.5f) * step + sp * 4f * t * step, o)
            c.drawLine(o[0] - s, o[1] - s, o[0] + s, o[1] + s, pt)
            c.drawLine(o[0] - s, o[1] + s, o[0] + s, o[1] - s, pt)
        }
    }
    endBlend(c, bl)
    return true
}

private fun Gx.frCrayon(c: Canvas, pt: Paint): Boolean {
    val r = frRect() ?: return frPlain(c)
    val th = frTh()
    val rad = frRad(r)
    val steps = if (sp == 0) 1 else abs(sp) * 3
    val ss = if (sp == 0) 0 else step(steps) % steps
    val bl = frContent(c, frRR(r, rad))
    val main = col("main"); val acc = col("accent")
    val scr = p("scribble")
    val base = frInset(r, th * 0.62f)
    if (base.width() < th || base.height() < th) { endBlend(c, bl); return true }
    val per = FrPer(base.left, base.top, base.right, base.bottom, max(0f, rad - th * 0.62f))
    val o = FloatArray(4)
    val path = Path()
    val chunks = 8
    val perChunk = 10
    val strokes = i("strokes").coerceIn(2, 9)
    for (ln in 0 until strokes) {
        val colr = if (ln % 2 == 0) main else acc
        val offB = th * (if (strokes == 5) -0.34f + 0.17f * ln else -0.34f + 0.68f * ln / (strokes - 1))
        val wl = th * 0.3f * (0.85f + 0.3f * hash(ln, 1, ss))
        val s0 = hash(ln, 2, ss) * per.len
        for (q in 0 until chunks) {
            path.reset()
            val sa = per.len * q / chunks
            val sb = per.len * (q + 1.06f) / chunks
            for (k in 0..perChunk) {
                val s = sa + (sb - sa) * k / perChunk
                per.at(s0 + s, o)
                val off = offB + th * 0.14f * scr * frVn(s / per.len * 36f + ln * 7f, ln, ss * 31 + 3)
                val x = o[0] - o[3] * off; val y = o[1] + o[2] * off
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            val alpha = 0.5f + 0.45f * hash(q, ln, ss * 3 + 9)
            stroke(pt, fade(colr, alpha), wl * (0.65f + 0.7f * hash(q + 20, ln, ss * 3 + 4)))
            c.drawPath(path, pt)
        }
    }
    endBlend(c, bl)
    return true
}

// ---- registration -------------------------------------------------------------------------------------

/** Border effects, part E (see the ideasheet; registered through [bfx]). */
fun GenReg.borderFxE() {
    bfx(
        "FRM_THIN", "A crisp thin line around the picture with an optional second hairline inside. Thickness sets the line width, Gap the distance of the inner hairline.",
        frP(0.3f, 0.3f, listOf(
            b("inner", "Inner hairline", true), f("gap", "Inner gap", 0f, 1f, 0.4f, TrackHint.WIDTH),
            ch("style", "Line style", 0, "Solid", "Dashed", "Dotted"),
            n("speed", "March", -8, 8, 0).copy(visible = { k -> Math.round(k("style")) != 0 }),
        )),
        draw { c, pt -> frThin(c, pt) },
    )
    bfx(
        "FRM_THICK", "A chunky solid frame with a crisp edge line and a soft shadow falling into the opening.",
        frP(0.5f, 0.2f, listOf(
            f("edge", "Edge line", 0f, 1f, 0.6f), f("shadow", "Inner shadow", 0f, 1f, 0.5f),
            f("groove", "Middle line", 0f, 1f, 0f, TrackHint.WIDTH), ch("corner", "Corner pieces", 0, "None", "Dots", "Squares", "Diamonds"),
        )),
        draw { c, pt -> frThick(c, pt) },
    )
    bfx(
        "FRM_MAT", "A passepartout mat: paper card with a beveled, lit cut around the opening and a soft shadow inside.",
        frP(0.5f, 0f, listOf(
            f("bevel", "Bevel width", 0f, 1f, 0.5f, TrackHint.WIDTH),
            ch("opening", "Opening", 0, "Rectangle", "Rounded", "Oval", "Arch"), f("liner", "Ruled line", 0f, 1f, 0f, TrackHint.WIDTH),
        )),
        draw { c, pt -> frMat(c, pt) },
    )
    bfx(
        "FRM_POLAROID", "An instant photo: white card, thicker at the bottom, with a soft shadow. Shadow sets how far it falls, Bottom how deep the chin is.",
        frP(0.5f, 0.1f, listOf(
            f("bottom", "Bottom edge", 0f, 1f, 0.6f, TrackHint.WIDTH), f("shadow", "Shadow", 0f, 1f, 0.5f),
            f("tilt", "Tilt", -15f, 15f, 0f, TrackHint.ANGLE, "%.0f°"), b("tape", "Tape on top", false),
        )),
        draw { c, pt -> frPolaroid(c, pt) },
    )
    bfx(
        "FRM_PHOTO_CORNERS", "Album photo corners: four triangular paper pockets with a fold edge and a small shadow. Thickness sets their size.",
        frP(0.4f, 0f, listOf(
            f("shadow", "Shadow", 0f, 1f, 0.5f), ch("shape", "Pocket shape", 0, "Triangle", "Rounded", "Bracket"),
            ch("which", "Corners used", 0, "All four", "Top left + bottom right", "Top right + bottom left", "Top", "Bottom"),
        )),
        draw { c, pt -> frPhotoCorners(c, pt) },
    )
    bfx(
        "FRM_WOOD", "A wooden frame with grain, knots, rim light and mitred corner seams. Grain sets how much wood texture is shown.",
        frP(0.5f, null, listOf(
            f("grain", "Grain", 0f, 1f, 0.6f), f("lip", "Inner lip", 0f, 1f, 0.5f, TrackHint.WIDTH), b("blocks", "Corner blocks", false), seed(),
        )),
        draw { c, pt -> frWood(c, pt) },
    )
    bfx(
        "FRM_GOLD", "An ornate gilded gallery frame: diagonal metal sheen, grooves, a row of pearl beads and corner rosettes. Shine sets the highlights, Beads their size (0 = none).",
        frP(0.6f, 0.1f, listOf(
            f("bead", "Beads", 0f, 1f, 0.6f, TrackHint.WIDTH), f("shine", "Shine", 0f, 1f, 0.7f),
            ch("beads", "Bead shape", 0, "Pearls", "Diamonds", "Rope"), n("speed", "Shine sweep", -4, 4, 0),
        )),
        draw { c, pt -> frGold(c, pt) },
    )
    bfx(
        "FRM_BEVEL", "A bevelled 3D frame with lit and shaded edges like a raised button (or a sunken one). Contrast sets how strong the light is.",
        frP(0.4f, null, listOf(
            f("contrast", "Contrast", 0f, 1f, 0.6f), b("sunk", "Sunken", false),
            ch("light", "Light from", 0, "Top left", "Top right", "Bottom right", "Bottom left"), n("steps", "Steps", 1, 3, 1, TrackHint.PLAIN),
        )),
        draw { c, pt -> frBevel(c, pt) },
    )
    bfx(
        "FRM_INSET", "A recessed shadow box: soft shadows falling into the picture from the edges. Thickness is the depth, Light angle the direction of the light.",
        frP(0.4f, 0.1f, listOf(
            f("strength", "Strength", 0f, 1f, 0.7f), f("angle", "Light angle", -180f, 180f, -135f, TrackHint.ANGLE, "%.0f°"),
            ch("shape", "Opening", 0, "Rectangle", "Oval", "Arch"), n("speed", "Light circles", -4, 4, 0),
        )),
        draw { c, pt -> frInsetShadow(c, pt) },
    )
    bfx(
        "FRM_NOTCH", "A ticket-like frame with cut-off corners (chamfered or round notches) and an optional dashed perforation. The picture is cut to that outline.",
        frP(0.35f, null, listOf(
            f("notch", "Notch size", 0f, 1f, 0.5f, TrackHint.WIDTH),
            ch("style", "Corner style", 0, "Chamfer", "Round notch", "Square notch", "Side punches"),
            b("dash", "Perforation line", true),
        )),
        draw { c, pt -> frNotch(c, pt) },
    )
    bfx(
        "PLY_TAPE", "Washi tape strips across the four corners, slightly rotated and swaying. Thickness sets the tape width, Length its length.",
        frP(0.4f, 0f, listOf(
            f("length", "Length", 0f, 1f, 0.5f, TrackHint.WIDTH),
            ch("pattern", "Pattern", 0, "Stripes", "Dots", "Plain", "Checks", "Zigzag"),
            ch("place", "Placed at", 0, "Corners", "Top + bottom", "Sides"),
            f("sway", "Sway", 0f, 1f, 0.5f),
            n("speed", "Speed", -8, 8, 1),
            seed(),
        )),
        draw { c, pt -> frTape(c, pt) },
    )
    bfx(
        "PLY_STICKER", "A thick wobbly white die-cut outline like a sticker, with a tiny shadow. The picture is cut to the wobbly outline.",
        frP(0.4f, 0.3f, listOf(
            f("wobble", "Wobble", 0f, 1f, 0.5f),
            f("shadow", "Shadow", 0f, 1f, 0.5f),
            n("speed", "Speed", -8, 8, 1),
            n("lobes", "Bumps", 0, 24, 0, TrackHint.PLAIN), ch("style", "Inner stitching", 0, "Plain", "Stitched", "Color band"),
            seed(),
        )),
        draw { c, pt -> frSticker(c, pt) },
    )
    bfx(
        "PLY_COMIC", "A bold comic panel border: uneven thickness, slightly skewed corners and a hard drop shadow. Speed redraws it in jittery steps (0 = still).",
        frP(0.4f, null, listOf(
            f("wobble", "Unevenness", 0f, 1f, 0.5f),
            f("shadow", "Drop shadow", 0f, 1f, 0.6f),
            n("speed", "Boil speed", 0, 8, 1),
            ch("dir", "Shadow falls", 0, "Bottom right", "Bottom left", "Top left", "Top right"),
            ch("style", "Panel style", 0, "Bold", "Double line", "Dotted shadow"),
            seed(),
        )),
        draw { c, pt -> frComic(c, pt) },
    )
    bfx(
        "PLY_CLOUD", "A fluffy cartoon cloud edge around the picture, bobbing slowly, with a soft shaded underside. The picture is cut to the cloud shape.",
        frP(0.5f, null, listOf(
            f("bob", "Bobbing", 0f, 1f, 0.6f), f("puff", "Puff size", 0f, 1f, 0.5f, TrackHint.WIDTH),
            ch("edge", "Edge shape", 0, "Cloud", "Burst"),
            n("speed", "Speed", -8, 8, 1),
            seed(),
        )),
        draw { c, pt -> frCloud(c, pt) },
    )
    bfx(
        "PLY_BLOB", "A jelly blob edge with a morphing wobble and a glossy highlight. The picture is cut to the blob shape.",
        frP(0.45f, 0.6f, listOf(
            f("wobble", "Wobble", 0f, 1f, 0.6f),
            n("speed", "Speed", -8, 8, 1),
            n("lobes", "Bumps", 0, 24, 0, TrackHint.PLAIN), f("gloss", "Gloss", 0f, 1f, 0.5f),
            seed(),
        )),
        draw { c, pt -> frBlobFx(c, pt) },
    )
    bfx(
        "PLY_DOODLE", "A hand-drawn wobbly outline redrawn in boiling steps, with little doodles (star, heart, sparkle, spiral) in the corners.",
        frP(0.35f, 0.15f, listOf(
            f("wobble", "Wobble", 0f, 1f, 0.5f),
            n("count", "Doodles", 0, 4, 4, TrackHint.PLAIN),
            ch("doodle", "Doodle kind", 0, "Mixed", "Stars", "Hearts", "Sparkles", "Spirals"), n("passes", "Line passes", 1, 4, 2, TrackHint.PLAIN),
            n("speed", "Boil speed", 0, 8, 1),
            seed(),
        )),
        draw { c, pt -> frDoodle(c, pt) },
    )
    bfx(
        "PLY_BUNTING", "Party bunting: triangle flags on sagging strings that sway in the wind. Strings picks which sides get a string.",
        frP(0.4f, 0f, listOf(
            f("sag", "Sag", 0f, 1f, 0.5f),
            ch("strings", "Strings", 0, "Top", "Top + bottom", "All around"),
            ch("flag", "Flag shape", 0, "Triangle", "Swallowtail", "Round", "Square"),
            n("speed", "Speed", -8, 8, 1),
        )),
        draw { c, pt -> frBunting(c, pt) },
    )
    bfx(
        "PLY_MARQUEE", "Marquee light bulbs chasing around the frame with a warm glow. Thickness is not used: Bulb size and Spacing set the bulbs.",
        listOf(
            f("size", "Bulb size", 0f, 1f, 0.4f, TrackHint.WIDTH),
            f("spacing", "Spacing", 0f, 1f, 0.4f, TrackHint.WIDTH),
            f("glow", "Glow", 0f, 1f, 0.7f),
            b("plate", "Dark plate", true),
            ch("bulb", "Bulb shape", 0, "Round", "Square", "Diamond", "Star", "Heart"),
            ch("chase", "Light pattern", 0, "Chase", "Alternate", "All blink", "Sparkle"),
            n("speed", "Speed", -8, 8, 1),
            f("inset", "Distance from edge", 0f, 1f, 0.1f, TrackHint.WIDTH),
            f("round", "Corners", 0f, 1f, 0.3f, TrackHint.WIDTH),
            b("cut", "Cut off outside", true),
        ),
        draw { c, pt -> frMarquee(c, pt) },
    )
    bfx(
        "PLY_PINKING", "A paper edge cut with pinking shears (zigzag) and a dashed stitch line inside that marches. The picture is cut to the zigzag edge.",
        frP(0.4f, null, listOf(
            f("tooth", "Tooth size", 0f, 1f, 0.4f, TrackHint.WIDTH),
            n("speed", "Stitch speed", -8, 8, 1),
            ch("edge", "Cut shape", 0, "Zigzag", "Scallop", "Square teeth"), ch("stitch", "Stitch", 0, "Running", "Crosses", "None"),
        )),
        draw { c, pt -> frPinking(c, pt) },
    )
    bfx(
        "PLY_CRAYON", "A waxy crayon-scribbled border with uneven pressure, redrawn in steps. Scribble sets how shaky the strokes are.",
        frP(0.4f, 0.15f, listOf(
            f("scribble", "Scribble", 0f, 1f, 0.6f), n("strokes", "Strokes", 2, 9, 5, TrackHint.PLAIN),
            n("speed", "Redraw speed", 0, 8, 1),
            seed(),
        )),
        draw { c, pt -> frCrayon(c, pt) },
    )
}
