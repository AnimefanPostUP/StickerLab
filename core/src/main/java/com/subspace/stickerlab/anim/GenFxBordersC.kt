package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Border effects, part C: hatching, dirt and grunge (see the ideasheet; registered through [bfx]).
 * All of them are canvas drawing (GenK.Draw): lines, circles, paths, gradients, clips and
 * saveLayer erasing, so they run hardware accelerated. Dirt is still unless a "Boil steps" or
 * "Speed" setting is given; boiling re-seeds in whole steps per loop, so loops stay seamless.
 */

private const val TX_BLACK = -0x1000000

// ---- which sides -------------------------------------------------------------------------------

/** The "Sides" choice of the grunge and pattern borders. */
internal val EDGE_SIDES = arrayOf("All", "Top", "Bottom", "Left", "Right", "Top + bottom", "Left + right", "Corners")

/** The sides of choice [which] as bits: 1 top, 2 bottom, 4 left, 8 right. */
private fun sideBits(which: Int) = when (which) { 1 -> 1; 2 -> 2; 3 -> 4; 4 -> 8; 5 -> 3; 6 -> 12; else -> 15 }

internal fun GenReg.edgeSides() = ch("sides", "Sides", 0, *EDGE_SIDES)

/**
 * Runs [body] so that it only shows on the sides [which] (see [EDGE_SIDES]): a side is the triangle
 * from that edge of the frame to its middle; Corners fades the middle and the edge centers out.
 */
internal fun Gx.onSides(c: Canvas, which: Int, body: () -> Unit) {
    if (which <= 0) { body(); return }
    val r = frame
    val cx = r.centerX(); val cy = r.centerY()
    if (which >= 7) {
        val n = c.saveLayer(null, null)
        body()
        val solid = -0x1000000
        val sh = RadialGradient(0f, 0f, 1.36f, intArrayOf(solid, solid, 0), floatArrayOf(0f, 0.7f, 1f), Shader.TileMode.CLAMP)
        sh.setLocalMatrix(android.graphics.Matrix().apply { setScale(r.width() / 2f, r.height() / 2f); postTranslate(cx, cy) })
        c.drawPaint(Paint().apply { shader = sh; blendMode = BlendMode.DST_OUT })
        c.restoreToCount(n)
        return
    }
    val bits = sideBits(which)
    val clip = Path()
    // far enough out that nothing drawn over the frame's edge is cut off
    val m = max(r.width(), r.height())
    val ex = m * r.width() / min(r.width(), r.height())
    val ey = m * r.height() / min(r.width(), r.height())
    val x0 = cx - ex; val x1 = cx + ex; val y0 = cy - ey; val y1 = cy + ey
    fun tri(ax: Float, ay: Float, bx: Float, by: Float) { clip.moveTo(cx, cy); clip.lineTo(ax, ay); clip.lineTo(bx, by); clip.close() }
    if (bits and 1 != 0) tri(x0, y0, x1, y0)
    if (bits and 2 != 0) tri(x1, y1, x0, y1)
    if (bits and 4 != 0) tri(x0, y1, x0, y0)
    if (bits and 8 != 0) tri(x1, y0, x1, y1)
    val s = c.save()
    c.clipPath(clip)
    body()
    c.restoreToCount(s)
}

/** Runs [body] with the frame turned so that its bottom is the edge [from]: 0 bottom, 1 top, 2 left, 3 right. */
private fun Gx.txFrom(c: Canvas, from: Int, body: (RectF) -> Unit) {
    if (from == 0) { body(frame); return }
    val cx = frame.centerX(); val cy = frame.centerY()
    val s = c.save()
    c.rotate(when (from) { 1 -> 180f; 2 -> 90f; else -> -90f }, cx, cy)
    if (from == 1) body(frame)
    else body(RectF(cx - frame.height() / 2f, cy - frame.width() / 2f, cx + frame.height() / 2f, cy + frame.width() / 2f))
    c.restoreToCount(s)
}

// ---- geometry helpers ----------------------------------------------------------------------------

private fun txLen(r: RectF) = 2f * (r.width() + r.height())

/** The point at arc position [s0] along the sides of [r], [d] in from the edge: o = x, y, inward normal x, y. */
private fun txPt(r: RectF, s0: Float, d: Float, o: FloatArray) {
    val w = r.width(); val h = r.height(); val len = 2f * (w + h)
    var s = s0 % len
    if (s < 0f) s += len
    when {
        s < w -> { o[0] = r.left + s; o[1] = r.top + d; o[2] = 0f; o[3] = 1f }
        s < w + h -> { o[0] = r.right - d; o[1] = r.top + (s - w); o[2] = -1f; o[3] = 0f }
        s < 2f * w + h -> { o[0] = r.right - (s - w - h); o[1] = r.bottom - d; o[2] = 0f; o[3] = -1f }
        else -> { o[0] = r.left + d; o[1] = r.bottom - (s - 2f * w - h); o[2] = 1f; o[3] = 0f }
    }
}

private fun txDepth(r: RectF, x: Float, y: Float) = min(min(x - r.left, r.right - x), min(y - r.top, r.bottom - y))

private fun txInset(r: RectF, d: Float): RectF {
    val dd = d.coerceIn(0f, max(0f, min(r.width(), r.height()) / 2f - 1f))
    return RectF(r.left + dd, r.top + dd, r.right - dd, r.bottom - dd)
}

private fun Gx.txBoil(): Int = if (sp <= 0) 0 else step(sp)

private fun GenReg.txW(def: Float) = f("width", "Width", 0f, 1f, def, TrackHint.WIDTH)

/** The frame with a closed ragged outline [base] px in (wobbling by [amp] with wavelength [wl], plus [fine] detail). */
private fun Gx.txRagged(
    path: Path, base: Float, amp: Float, wl: Float, step: Float, sOff: Int, fine: Float = 0f, fineWl: Float = 1f,
    sides: Int = 15, out: Float = 0f,
) {
    path.reset()
    var ir = txInset(frame, base)
    // sides left whole lie [out] px beyond the frame, without any wobble
    if (sides != 15) ir = RectF(
        if (sides and 4 != 0) ir.left else frame.left - out, if (sides and 1 != 0) ir.top else frame.top - out,
        if (sides and 8 != 0) ir.right else frame.right + out, if (sides and 2 != 0) ir.bottom else frame.bottom + out,
    )
    val len = txLen(ir)
    if (len < 8f) return
    val cnt = (len / max(step, 1f)).toInt().coerceIn(16, 500)
    val o = FloatArray(4)
    val w1 = max(wl, 1f)
    for (k in 0 until cnt) {
        val s = len * k / cnt
        val q = s / len
        var d = (fbm(s / w1, 3.7f, sOff) * (1f - q) + fbm((s - len) / w1, 3.7f, sOff) * q - 0.5f) * 2f * amp
        if (fine > 0f) {
            val fw = max(fineWl, 1f)
            d += (noise(s / fw, 9.1f, sOff + 5) * (1f - q) + noise((s - len) / fw, 9.1f, sOff + 5) * q - 0.5f) * 2f * fine
        }
        if (sides != 15) {
            val w = ir.width(); val h = ir.height()
            val bit = if (s < w) 1 else if (s < w + h) 8 else if (s < 2f * w + h) 2 else 4
            if (sides and bit == 0) d = 0f
        }
        txPt(ir, s, d, o)
        if (k == 0) path.moveTo(o[0], o[1]) else path.lineTo(o[0], o[1])
    }
    path.close()
}

/** The area between the frame and [inner] (an even-odd ring). */
private fun Gx.txOuter(inner: Path): Path = Path().apply {
    fillType = Path.FillType.EVEN_ODD
    addRect(frame, Path.Direction.CW)
    addPath(inner)
}

private fun Gx.txBand(z: Float): Path = Path().apply {
    fillType = Path.FillType.EVEN_ODD
    addRect(frame, Path.Direction.CW)
    val d = min(z, min(frame.width(), frame.height()) / 2f - 1f).coerceAtLeast(0f)
    addRect(frame.left + d, frame.top + d, frame.right - d, frame.bottom - d, Path.Direction.CW)
}

/** A smooth irregular blob around ([x], [y]). */
private fun Gx.txBlob(path: Path, x: Float, y: Float, r: Float, k: Int, rough: Float) {
    val cnt = 10
    val px = FloatArray(cnt); val py = FloatArray(cnt)
    for (j in 0 until cnt) {
        val a = TAU * j / cnt
        val rr = r * (1f - rough * 0.5f + rough * hash(k, j, 77))
        px[j] = x + cos(a) * rr; py[j] = y + sin(a) * rr
    }
    path.reset()
    path.moveTo((px[cnt - 1] + px[0]) / 2f, (py[cnt - 1] + py[0]) / 2f)
    for (j in 0 until cnt) {
        val j2 = (j + 1) % cnt
        path.quadTo(px[j], py[j], (px[j] + px[j2]) / 2f, (py[j] + py[j2]) / 2f)
    }
    path.close()
}

/** A closed wobbly circle (for stains). */
private fun Gx.txRing(path: Path, x: Float, y: Float, r: Float, k: Int, rough: Float, corners: Int = 0) {
    path.reset()
    val cnt = 36
    for (j in 0 until cnt) {
        val a = TAU * j / cnt
        var rr = r * (1f + (noise(cos(a) * 1.6f + k * 3.1f, sin(a) * 1.6f + k * 1.7f, 11) - 0.5f) * 2f * rough)
        if (corners > 2) {
            // a polygon with that many corners, each ring turned its own way
            val step = TAU / corners
            val turned = a + hash(k, 41) * step
            rr *= cos(PIF / corners) / cos((turned - step * kotlin.math.floor(turned / step)) - step / 2f) * 1.1f
        }
        val px = x + cos(a) * rr; val py = y + sin(a) * rr
        if (j == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
}

/** One drawn growing line with branches (cracks, ink tendrils). */
private class TxGrow(
    val g: Gx, val c: Canvas, val p: Paint, val c1: Int, val c2: Int, val seg: Float, val rough: Float,
    val smooth: Boolean, val branchP: Float, val spread: Float, val alpha: Float,
) {
    var cnt = 0
    var max = 40

    fun grow(x0: Float, y0: Float, ang0: Float, len: Float, w: Float, depth: Int, id: Int) {
        var x = x0; var y = y0; var a = ang0; var rem = len; var k = 0
        while (rem > 0f && cnt < max) {
            val sl = seg * (0.6f + 0.8f * g.hash(id, k, 1))
            a = if (smooth) ang0 + (g.noise(k * 0.3f, id * 0.37f, 3) - 0.5f) * rough * 2f
            else a + (g.hash(id, k, 2) - 0.5f) * rough
            val nx = x + cos(a) * sl; val ny = y + sin(a) * sl
            val f = (rem / len).coerceIn(0f, 1f)
            val ww = w * (0.2f + 0.8f * f)
            g.stroke(p, g.fade(if (depth == 0) c1 else c2, alpha * (0.5f + 0.5f * f)), ww)
            c.drawLine(x, y, nx, ny, p)
            cnt++
            if (depth < 3 && g.hash(id, k, 3) < branchP) {
                val sgn = if (g.hash(id, k, 4) < 0.5f) -1f else 1f
                grow(nx, ny, a + sgn * spread * (0.6f + 0.8f * g.hash(id, k, 5)), rem * 0.6f, ww * 0.8f, depth + 1, id * 31 + k * 7 + 11)
            }
            x = nx; y = ny; rem -= sl; k++
        }
    }
}

/** Parallel hatch lines across the frame at [angDeg], drawn through the clip [clip]. */
private fun Gx.txHatch(
    c: Canvas, p: Paint, clip: Path, color: Int, angDeg: Float, pitch: Float, off: Float, thick: Float,
    wob: Float, alpha: Float, sd: Int, style: Int = 0,
) {
    val diag = hypot(frame.width(), frame.height())
    val cnt = (diag / pitch).toInt() + 2
    c.save()
    c.clipPath(clip)
    c.rotate(angDeg, frame.centerX(), frame.centerY())
    val wave = Path()
    val x0 = frame.centerX() - diag / 2f
    val y0 = frame.centerY() - diag / 2f
    for (k in 0..cnt) {
        val x = x0 + (k + off) * pitch + (hash(k, sd) - 0.5f) * wob * pitch
        val dx = (hash(k, sd + 3) - 0.5f) * wob * pitch * 0.8f
        stroke(p, fade(color, alpha * (0.65f + 0.35f * hash(k, sd + 1))), thick * (0.75f + 0.5f * hash(k, sd + 2)))
        when (style) {
            1 -> { p.pathEffect = DashPathEffect(floatArrayOf(pitch * 1.6f, pitch * 0.9f), hash(k, sd + 4) * pitch * 2.5f); c.drawLine(x, y0, x + dx, y0 + diag, p) }
            2 -> {
                p.strokeWidth *= 1.6f
                p.pathEffect = DashPathEffect(floatArrayOf(0.1f, max(pitch * 0.6f, p.strokeWidth * 2f)), hash(k, sd + 4) * pitch)
                c.drawLine(x, y0, x + dx, y0 + diag, p)
            }
            3 -> {
                wave.reset()
                val st = pitch * 0.5f
                val cntY = (diag / st).toInt() + 1
                for (j in 0..cntY) {
                    val y = y0 + diag * j / cntY
                    val wx = x + dx * j / cntY + sin(TAU * y / (pitch * 3f) + k) * pitch * 0.25f
                    if (j == 0) wave.moveTo(wx, y) else wave.lineTo(wx, y)
                }
                c.drawPath(wave, p)
            }
            else -> c.drawLine(x, y0, x + dx, y0 + diag, p)
        }
    }
    c.restore()
}

// ---- the effects ---------------------------------------------------------------------------------

/** Registers one effect: the element is drawn first (unless [raw]), then [body] gets the canvas, a paint and the zone width. */
private fun GenReg.tx(
    key: String, desc: String, params: List<ParamSpec>, raw: Boolean = false, sides: Boolean = !raw, body: Gx.(Canvas, Paint, Float) -> Unit,
) {
    bfx(key, desc, if (sides) params + edgeSides() else params, draw { c, p ->
        val minD = min(frame.width(), frame.height())
        if (minD < 8f) {
            drawElement(c, null, 0f)
        } else {
            val z = (0.04f + p("width") * 0.4f) * minD
            if (!raw) drawElement(c, null, 0f)
            if (sides) onSides(c, i("sides")) { body(this, c, p, z) } else body(this, c, p, z)
        }
        true
    })
}

fun GenReg.borderFxC() {
    // 1. diagonal pen hatching, denser toward the edge (extra lines in between nearer the edge)
    tx(
        "TEX_HATCH_DIAG", "Pen-hatched diagonal lines that get denser toward the edge. Pen wobble roughens the strokes; Boil steps redraws them a few times per loop.",
        listOf(
            amount("Strength", 0.85f), txW(0.3f), f("spacing", "Spacing", 0f, 1f, 0.3f), ang("angle", "Angle", 45f),
            f("thick", "Line width", 0f, 1f, 0.3f), f("wobble", "Pen wobble", 0f, 1f, 0.35f), n("speed", "Boil steps", 0, 12, 0), seed(),
            ch("line", "Stroke", 0, "Solid", "Dashed", "Dotted", "Wavy"), b("two", "Accent at the edge", false),
        ),
    ) { c, p, z ->
        val minD = min(frame.width(), frame.height())
        val diag = hypot(frame.width(), frame.height())
        val pitch = max(minD * (0.012f + p("spacing") * 0.06f), diag / 70f)
        val th = (0.0012f + p("thick") * 0.005f) * u
        val st = txBoil() * 101
        val a = p("amount"); val wob = p("wobble"); val ang = p("angle")
        val c1 = col("main")
        val ls = i("line")
        txHatch(c, p, txBand(z), c1, ang, pitch, 0f, th, wob, a, st, ls)
        txHatch(c, p, txBand(z * 0.66f), c1, ang, pitch, 0.5f, th, wob, a, st + 20, ls)
        txHatch(c, p, txBand(z * 0.33f), if (i("two") > 0) col("accent") else c1, ang, pitch * 0.5f, 0.5f, th * 0.9f, wob, a, st + 40, ls)
    }

    // 2. cross hatching: a second direction that only reaches part way in
    tx(
        "TEX_HATCH_CROSS", "Two layers of hatching: the second, crossing layer only appears nearer the edge (Second layer reach).",
        listOf(
            amount("Strength", 0.85f), txW(0.3f), f("spacing", "Spacing", 0f, 1f, 0.3f), ang("angle", "Angle", 30f),
            f("cross", "Cross angle", 30f, 150f, 90f, TrackHint.ANGLE, "%.0f°"), f("reach", "Second layer reach", 0.1f, 1f, 0.55f, TrackHint.WIDTH),
            f("thick", "Line width", 0f, 1f, 0.25f), n("speed", "Boil steps", 0, 12, 0), seed(),
            ch("line", "Stroke", 0, "Solid", "Dashed", "Dotted", "Wavy"),
        ),
    ) { c, p, z ->
        val minD = min(frame.width(), frame.height())
        val diag = hypot(frame.width(), frame.height())
        val pitch = max(minD * (0.012f + p("spacing") * 0.06f), diag / 70f)
        val th = (0.001f + p("thick") * 0.005f) * u
        val st = txBoil() * 103
        val a = p("amount")
        val ang = p("angle")
        txHatch(c, p, txBand(z), col("main"), ang, pitch, 0f, th, 0.2f, a, st, i("line"))
        txHatch(c, p, txBand(z * p("reach")), col("accent"), ang + p("cross"), pitch * 0.9f, 0.3f, th * 0.9f, 0.2f, a * 0.95f, st + 50, i("line"))
    }

    // 3. contour hatching: wobbly lines parallel to the border, tighter toward the edge
    tx(
        "TEX_HATCH_CONTOUR", "Pen lines running parallel to the border, spaced tighter toward the edge and thinner inward.",
        listOf(
            amount("Strength", 0.85f), txW(0.3f), f("lines", "Lines", 0f, 1f, 0.5f), f("squeeze", "Tighter at edge", 0f, 1f, 0.5f),
            f("thick", "Line width", 0f, 1f, 0.35f), f("wobble", "Pen wobble", 0f, 1f, 0.3f), n("speed", "Boil steps", 0, 12, 0), seed(),
            ch("line", "Stroke", 0, "Solid", "Dashed", "Dotted"), n("every", "Accent every", 1, 6, 3, TrackHint.PLAIN),
        ),
    ) { c, p, z ->
        val cnt = 4 + (p("lines") * 16f).toInt()
        val pw = 1f + p("squeeze") * 2f
        val st = txBoil() * 31
        val a = p("amount")
        val c1 = col("main"); val c2 = col("accent")
        val path = Path()
        for (j in 0 until cnt) {
            val q = (j + 0.5f) / cnt
            val d = z * q.pow(pw)
            val wid = (0.0012f + p("thick") * 0.006f) * u * (1.2f - 0.8f * q)
            txRagged(path, d, p("wobble") * u * 0.01f, u * 0.07f, u * 0.015f, j * 7 + st)
            val every = i("every").coerceAtLeast(1)
            stroke(p, fade(if (j % every == every - 1) c2 else c1, a * (0.95f - 0.5f * q)), wid)
            when (i("line")) {
                1 -> p.pathEffect = DashPathEffect(floatArrayOf(u * 0.035f, u * 0.02f), hash(j, 6) * u * 0.055f)
                2 -> { p.strokeWidth = wid * 1.6f; p.pathEffect = DashPathEffect(floatArrayOf(0.1f, max(u * 0.012f, wid * 3f)), hash(j, 6) * u * 0.012f) }
            }
            c.drawPath(path, p)
        }
    }

    // 4. stipple: ink dots, denser toward the edge
    tx(
        "TEX_STIPPLE", "Random ink dots whose density rises toward the edge, like pen stippling. Boil steps re-scatters them.",
        listOf(
            amount("Strength", 0.9f), txW(0.3f), f("density", "Density", 0f, 1f, 0.6f), f("dot", "Dot size", 0f, 1f, 0.4f),
            f("falloff", "Edge bias", 0f, 1f, 0.5f), n("speed", "Boil steps", 0, 12, 0), seed(),
            ch("shape", "Mark", 0, "Dots", "Squares", "Dashes", "Crosses", "Rings"), f("mix", "Accent share", 0f, 1f, 0.2f),
        ),
    ) { c, p, z ->
        val cnt = (60f + p("density") * 340f).toInt().coerceAtMost(400)
        val perim = txLen(frame)
        val pw = 1.3f + p("falloff") * 2.5f
        val rr = (0.0015f + p("dot") * 0.006f) * u
        val st = txBoil() * 211
        val a = p("amount")
        val c1 = col("main"); val c2 = col("accent")
        val o = FloatArray(4)
        val ownPath = Path()
        for (i in 0 until cnt) {
            txPt(frame, hash(i, 1, st) * perim, z * hash(i, 2, st).pow(pw), o)
            val dot = fade(if (hash(i, 4, st) < p("mix")) c2 else c1, a * (0.6f + 0.4f * hash(i, 5, st)))
            val s = rr * (0.5f + hash(i, 3, st))
            val x = o[0]; val y = o[1]
            val own = com.subspace.stickerlab.data.ParamPick.of(p("shape"))
            if (own != null) { fill(p, dot); OwnShape.path(ownPath, own, x, y, s * 1.4f); c.drawPath(ownPath, p) }
            else when (i("shape")) {
                1 -> { fill(p, dot); c.drawRect(x - s, y - s, x + s, y + s, p) }
                // dashes point into the picture
                2 -> { stroke(p, dot, s * 0.9f); c.drawLine(x - o[2] * s * 2f, y - o[3] * s * 2f, x + o[2] * s * 2f, y + o[3] * s * 2f, p) }
                3 -> { stroke(p, dot, s * 0.6f); c.drawLine(x - s * 1.4f, y - s * 1.4f, x + s * 1.4f, y + s * 1.4f, p); c.drawLine(x - s * 1.4f, y + s * 1.4f, x + s * 1.4f, y - s * 1.4f, p) }
                4 -> { stroke(p, dot, s * 0.5f); c.drawCircle(x, y, s * 1.3f, p) }
                else -> { fill(p, dot); c.drawCircle(x, y, s, p) }
            }
        }
    }

    // 5. halftone: a rotated dot grid whose dots grow toward the edge, over a pale haze
    tx(
        "TEX_HALFTONE", "Comic halftone dots that grow toward the edge, over a soft haze of the accent color (Backing).",
        listOf(
            amount("Strength", 0.9f), txW(0.3f), f("spacing", "Dot spacing", 0f, 1f, 0.35f), f("dot", "Dot size", 0f, 1f, 0.6f),
            ang("angle", "Grid angle", 45f), f("backing", "Backing", 0f, 1f, 0.35f), seed(),
            ch("shape", "Dot shape", 0, "Round", "Squares", "Diamonds", "Line screen", "Rings"), f("fade", "Fade to accent", 0f, 1f, 0f),
            n("speed", "Drift", -8, 8, 0),
        ) + com.subspace.stickerlab.data.ShapePicks.grid(2f),
    ) { c, p, z ->
        val minD = min(frame.width(), frame.height())
        val fw = frame.width(); val fh = frame.height()
        val diag = hypot(fw, fh)
        var pit = max(minD * (0.02f + p("spacing") * 0.06f), diag / 80f)
        pit = max(pit, sqrt(2f * (fw + fh) * z / 380f))
        val a = p("amount")
        val c1 = col("main"); val c2 = col("accent")
        val back = p("backing")
        if (back > 0.02f) {
            for (k in 0 until 8) {
                val q = (k + 0.5f) / 8f
                val dd = z * q
                stroke(p, fade(c2, back * (1f - q).pow(1.5f)), z / 8f + 1f)
                c.drawRect(frame.left + dd, frame.top + dd, frame.right - dd, frame.bottom - dd, p)
            }
        }
        val rad = Math.toRadians(p("angle").toDouble())
        val ca = cos(rad).toFloat(); val sa = sin(rad).toFloat()
        val half = diag / 2f
        val gain = 0.45f + p("dot") * 0.4f
        val shape = i("shape")
        val toAccent = p("fade")
        val own = com.subspace.stickerlab.data.ParamPick.of(p("shape"))
        // drifting moves whole grid pitches per loop, along the grid
        val off = if (sp == 0) 0f else fr(sp * t) * pit * p("gridX")
        val diamond = Path()
        // (the dots keep their size)
        val pa = pit * p("gridX"); val pb = pit * p("gridY")
        var ga = if (off > 0f) -half - pa + off else -half
        while (ga <= half) {
            var gb = -half
            while (gb <= half) {
                val x = frame.centerX() + ga * ca - gb * sa
                val y = frame.centerY() + ga * sa + gb * ca
                val d = txDepth(frame, x, y)
                if (d in 0f..z) {
                    val e = 1f - d / z
                    val r = pit * (0.05f + gain * e.pow(0.9f))
                    if (r > 0.6f) {
                        val dot = fade(if (toAccent > 0f) mix(c1, c2, toAccent * (1f - e)) else c1, a)
                        fill(p, dot)
                        if (own != null) { OwnShape.path(diamond, own, x, y, r * 1.1f); c.drawPath(diamond, p) }
                        else if (shape == 0) c.drawCircle(x, y, r, p)
                        else if (shape == 4) { stroke(p, dot, r * 0.45f); c.drawCircle(x, y, r * 0.8f, p) }
                        else {
                            val s = c.save()
                            c.translate(x, y)
                            c.rotate(p("angle"))
                            when (shape) {
                                1 -> c.drawRect(-r * 0.88f, -r * 0.88f, r * 0.88f, r * 0.88f, p)
                                2 -> { diamond.reset(); diamond.moveTo(0f, -r * 1.25f); diamond.lineTo(r * 1.25f, 0f); diamond.lineTo(0f, r * 1.25f); diamond.lineTo(-r * 1.25f, 0f); diamond.close(); c.drawPath(diamond, p) }
                                else -> { val hw = min(r * 0.75f, pit * 0.48f); c.drawRect(-pa * 0.52f, -hw, pa * 0.52f, hw, p) }
                            }
                            c.restoreToCount(s)
                        }
                    }
                }
                gb += pb
            }
            ga += pa
        }
    }

    // 6. pencil scribble: zigzag strokes that shade the edge, redrawn in steps
    tx(
        "TEX_SCRIBBLE", "Hand-scribbled zigzag strokes shading the edge. Jitter steps redraws the scribble that many times per loop.",
        listOf(
            amount("Strength", 0.85f), txW(0.25f), f("passes", "Passes", 0f, 1f, 0.5f), f("tight", "Stroke length", 0f, 1f, 0.4f),
            f("thick", "Line width", 0f, 1f, 0.3f), n("speed", "Jitter steps", 0, 12, 3), seed(),
            ch("style", "Stroke shape", 0, "Zigzag", "Rounded", "Loops"),
        ),
    ) { c, p, z ->
        val perim = txLen(frame)
        val passes = 1 + (p("passes") * 3f).toInt()
        val stepL = max(u * (0.008f + p("tight") * 0.03f), perim / 360f)
        val st = txBoil() * 71
        val a = p("amount")
        val th = (0.001f + p("thick") * 0.004f) * u
        val o = FloatArray(4)
        val path = Path()
        for (ps in 0 until passes) {
            path.reset()
            var s = 0f; var k = 0
            val style = i("style")
            var lx = 0f; var ly = 0f
            val reach = 1f - ps * 0.2f
            while (s < perim) {
                val hi = hash(k, ps * 7 + 1, st)
                val dd = if (k % 2 == 0) z * (0.03f + 0.15f * hi) else z * reach * (0.45f + 0.55f * hash(k, ps * 7 + 4, st))
                txPt(frame, s + (hash(k, ps * 7 + 2, st) - 0.5f) * stepL * 0.6f, dd, o)
                if (k == 0) path.moveTo(o[0], o[1])
                else when (style) {
                    1 -> path.quadTo(lx, ly, (lx + o[0]) / 2f, (ly + o[1]) / 2f)
                    // the handles run ahead and back along the edge, so each stroke curls over
                    2 -> path.cubicTo(lx + o[3] * stepL * 2.2f, ly - o[2] * stepL * 2.2f, o[0] - o[3] * stepL * 2.2f, o[1] + o[2] * stepL * 2.2f, o[0], o[1])
                    else -> path.lineTo(o[0], o[1])
                }
                lx = o[0]; ly = o[1]
                s += stepL * (0.6f + 0.8f * hash(k, ps * 7 + 3, st))
                k++
            }
            stroke(p, fade(if (ps % 2 == 0) col("main") else col("accent"), a * (0.9f - ps * 0.1f)), th)
            c.drawPath(path, p)
        }
    }

    // 7. dirty smudges: soft elliptical blots with faint fingerprint ridges
    tx(
        "TEX_SMUDGE", "Soft dirty fingerprint smudges at the edges and especially the corners.",
        listOf(
            amount("Strength", 0.7f), txW(0.3f), f("count", "Smudges", 0f, 1f, 0.5f), f("size", "Size", 0f, 1f, 0.5f),
            f("prints", "Fingerprint ridges", 0f, 1f, 0.5f), seed(),
            f("stretch", "Roundness", 0f, 1f, 0.5f), ch("ridges", "Ridge shape", 0, "Arcs", "Rings", "Whorl"),
        ),
    ) { c, p, z ->
        val c1 = col("main"); val c2 = col("accent")
        val a = p("amount")
        val sh = RadialGradient(
            0f, 0f, 1f, intArrayOf(fade(c1, 0.55f), fade(c1, 0.3f), fade(c1, 0f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
        )
        val cnt = 5 + (p("count") * 22f).toInt()
        val perim = txLen(frame)
        val o = FloatArray(4)
        val rc = RectF()
        c.save()
        c.clipRect(frame)
        for (i in 0 until cnt) {
            val corner = i < 4
            val x: Float; val y: Float
            if (corner) {
                val sx = if (i % 2 == 0) 1f else -1f
                val sy = if (i < 2) 1f else -1f
                x = (if (i % 2 == 0) frame.left else frame.right) + sx * z * 0.3f
                y = (if (i < 2) frame.top else frame.bottom) + sy * z * 0.3f
            } else {
                txPt(frame, hash(i, 1) * perim, z * 0.6f * hash(i, 2), o)
                x = o[0]; y = o[1]
            }
            val r = z * (0.5f + 0.9f * hash(i, 3)) * (0.4f + p("size")) * (if (corner) 1.4f else 1f)
            val ratio = (0.45f + 0.45f * hash(i, 4)) * (0.25f + 1.5f * p("stretch"))
            c.save()
            c.translate(x, y)
            c.rotate(hash(i, 5) * 180f)
            c.scale(r, r * ratio)
            p.reset(); p.isAntiAlias = true; p.shader = sh
            p.alpha = (255f * a * (0.55f + 0.45f * hash(i, 6))).toInt().coerceIn(0, 255)
            c.drawCircle(0f, 0f, 1f, p)
            if (p("prints") > 0.05f && hash(i, 7) < 0.35f + 0.65f * p("prints")) {
                stroke(p, fade(c2, 0.28f * a), 0.0014f * u / r)
                p.strokeCap = Paint.Cap.BUTT
                val ridges = i("ridges")
                if (ridges == 2) {
                    val whorl = Path()
                    for (q in 0..80) {
                        val an = q * 0.38f + TAU * hash(i, 10)
                        val rr = 0.04f + 0.6f * q / 80f
                        if (q == 0) whorl.moveTo(cos(an) * rr, sin(an) * rr) else whorl.lineTo(cos(an) * rr, sin(an) * rr)
                    }
                    c.drawPath(whorl, p)
                } else for (q in 1..5) {
                    val rr = 0.12f * q + 0.05f
                    rc.set(-rr, -rr, rr, rr)
                    if (ridges == 1) c.drawCircle(0f, 0f, rr, p)
                    else c.drawArc(rc, 360f * hash(i, 10 + q), 200f + 100f * hash(i, 20 + q), false, p)
                }
            }
            c.restore()
        }
        c.restore()
    }

    // 8. paint splatter: blots with flung droplets, spikes and trails, in two colors
    tx(
        "TEX_SPLATTER", "Random paint blots thrown from the edges: droplets, spikes and drip trails in the main and accent colors.",
        listOf(
            amount("Opacity", 0.9f), txW(0.3f), f("count", "Splats", 0f, 1f, 0.5f), f("size", "Blot size", 0f, 1f, 0.5f),
            f("reach", "Droplet reach", 0f, 1f, 0.5f), seed(),
            f("mix", "Accent share", 0f, 1f, 0.45f), f("drips", "Running drips", 0f, 1f, 0f),
        ),
    ) { c, p, z ->
        val c1 = col("main"); val c2 = col("accent")
        val a = p("amount")
        val cnt = 5 + (p("count") * 20f).toInt()
        val perim = txLen(frame)
        val o = FloatArray(4)
        val path = Path()
        val spike = Path()
        c.save()
        c.clipRect(frame)
        for (i in 0 until cnt) {
            val col = if (hash(i, 5) < 1f - p("mix")) c1 else c2
            txPt(frame, hash(i, 1) * perim, z * 0.8f * hash(i, 2).pow(1.5f), o)
            val x = o[0]; val y = o[1]
            val rr = u * (0.008f + p("size") * 0.03f) * (0.5f + hash(i, 3))
            val base = atan2(o[3], o[2])
            txBlob(path, x, y, rr, i * 13, 0.5f)
            fill(p, fade(col, a)); c.drawPath(path, p)
            // spikes
            spike.reset()
            for (j in 0 until 7) {
                val an = base + (hash(i, 30 + j) - 0.5f) * 3.2f
                val l = rr * (1.4f + 1.8f * hash(i, 40 + j) * (0.5f + p("reach")))
                val px = -sin(an) * rr * 0.2f; val py = cos(an) * rr * 0.2f
                spike.moveTo(x + px, y + py); spike.lineTo(x + cos(an) * l, y + sin(an) * l); spike.lineTo(x - px, y - py); spike.close()
            }
            c.drawPath(spike, p)
            // flung droplets
            for (j in 0 until 6) {
                val an = base + (hash(i, 10 + j) - 0.5f) * 1.8f
                val dist = rr * (1.3f + (1f + 3.5f * p("reach")) * hash(i, 50 + j).pow(1.3f))
                c.drawCircle(x + cos(an) * dist, y + sin(an) * dist, rr * (0.1f + 0.3f * hash(i, 60 + j)), p)
            }
            val drips = p("drips")
            if (drips > 0f && hash(i, 70) < 0.3f + 0.6f * drips) {
                val dx = x + (hash(i, 71) - 0.5f) * rr
                val len = u * 0.16f * drips * (0.25f + hash(i, 72))
                val wd = rr * (0.3f + 0.2f * hash(i, 73))
                stroke(p, fade(col, a), wd); c.drawLine(dx, y, dx, y + len, p)
                fill(p, fade(col, a)); c.drawCircle(dx, y + len, wd * 0.72f, p)
            }
            // a trail
            if (hash(i, 8) < 0.4f) for (q in 1..4) {
                c.drawCircle(x + o[2] * rr * (1f + q * 0.8f), y + o[3] * rr * (1f + q * 0.8f), rr * (0.5f - 0.1f * q), p)
            }
        }
        c.restore()
    }

    // 9. mud: two layers of ragged mud rising from the bottom, creeping up the sides, with blobs and flung drops
    tx(
        "TEX_MUD", "Brown mud creeping up from the bottom and a little up the sides, with blobs and flung drops.",
        listOf(
            amount("Opacity", 0.92f), txW(0.3f), f("climb", "Creep up sides", 0f, 1f, 0.5f), f("blobs", "Blobs & drops", 0f, 1f, 0.5f),
            f("rough", "Roughness", 0f, 1f, 0.5f), seed(), ch("from", "Rises from", 0, "Bottom", "Top", "Left", "Right", "Top + bottom"),
        ),
        sides = false,
    ) { c, p, z ->
        val from = i("from")
        for (side in if (from == 4) intArrayOf(0, 1) else intArrayOf(from)) txFrom(c, side) { fr0 ->
        val c1 = col("main"); val c2 = col("accent")
        val a = p("amount"); val rough = p("rough"); val climb = p("climb")
        val l = fr0.left; val r = fr0.right; val bt = fr0.bottom; val fw = fr0.width()
        fun hgt(x: Float, sd: Int): Float {
            var h = z * (0.45f + (fbm(x / (u * 0.12f), 2.1f, sd) - 0.5f) * 1.6f * (0.3f + rough))
            val e = min(x - l, r - x)
            h += z * 1.3f * climb * max(0f, 1f - e / (z * 1.2f))
            return max(h, z * 0.08f)
        }
        val cnt = (fw / (u * 0.01f)).toInt().coerceIn(30, 300)
        val path = Path()
        for (layer in 0 until 2) {
            path.reset()
            val sc = if (layer == 0) 1f else 0.78f
            val sd = layer + 1
            path.moveTo(l, bt + 2f)
            for (k in 0..cnt) {
                val x = l + fw * k / cnt
                path.lineTo(x, bt - hgt(x, sd) * sc)
            }
            path.lineTo(r, bt + 2f); path.close()
            fill(p, fade(if (layer == 0) c2 else c1, a)); c.drawPath(path, p)
        }
        val nb = 3 + (p("blobs") * 14f).toInt()
        for (i in 0 until nb) {
            val x = l + fw * hash(i, 1)
            val rr = z * (0.08f + 0.2f * hash(i, 2))
            val y = bt - hgt(x, 2) * 0.78f - rr * 0.3f
            txBlob(path, x, y, rr, i * 17, 0.45f)
            fill(p, fade(c1, a)); c.drawPath(path, p)
            fill(p, fade(mix(c1, -1, 0.4f), 0.35f * a)); c.drawCircle(x - rr * 0.3f, y - rr * 0.3f, rr * 0.25f, p)
            fill(p, fade(c1, a))
            for (j in 0 until 3) {
                c.drawCircle(x + (hash(i, 10 + j) - 0.5f) * rr * 5f, y - rr * (1.5f + 3f * hash(i, 20 + j)), rr * (0.12f + 0.15f * hash(i, 30 + j)), p)
            }
        }
        }
    }

    // 10. dusty edge: layered soft fuzz, corner dust puffs and fine specks that drift in little circles
    tx(
        "TEX_DUST", "Fine dust speckle and fuzz settled along the border. Speed makes the specks drift in small loops.",
        listOf(
            amount("Strength", 0.8f), txW(0.3f), f("density", "Speckle", 0f, 1f, 0.6f), f("fuzz", "Fuzz", 0f, 1f, 0.6f),
            n("speed", "Speed", 0, 6, 1), seed(),
            ch("move", "Movement", 0, "Circles", "Falling", "Rising"), ch("speck", "Speck shape", 0, "Dots", "Flakes", "Fibers"),
        ),
    ) { c, p, z ->
        val c1 = col("main"); val c2 = col("accent")
        val a = p("amount")
        val breath = 0.85f + 0.15f * pulse(sp)
        val fz = p("fuzz")
        for (j in 0 until 10) {
            val q = (j + 0.5f) / 10f
            stroke(p, fade(c2, a * fz * 0.55f * (1f - q) * (1f - q) * breath), z / 10f + 1f)
            c.drawRect(frame.left + z * q, frame.top + z * q, frame.right - z * q, frame.bottom - z * q, p)
        }
        val sh = RadialGradient(
            0f, 0f, 1f, intArrayOf(fade(c2, 0.6f), fade(c2, 0.25f), fade(c2, 0f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
        )
        c.save()
        c.clipRect(frame)
        for (i in 0 until 4) {
            val x = if (i % 2 == 0) frame.left else frame.right
            val y = if (i < 2) frame.top else frame.bottom
            val r = z * (1.1f + 0.1f * osc(sp, i / 4f))
            c.save(); c.translate(x, y); c.scale(r, r)
            p.reset(); p.isAntiAlias = true; p.shader = sh; p.alpha = (255f * a * fz).toInt().coerceIn(0, 255)
            c.drawCircle(0f, 0f, 1f, p)
            c.restore()
        }
        val perim = txLen(frame)
        val cnt = (40f + p("density") * 340f).toInt().coerceAtMost(380)
        val o = FloatArray(4)
        for (i in 0 until cnt) {
            txPt(frame, hash(i, 1) * perim, z * hash(i, 2).pow(1.8f), o)
            var x = o[0]; var y = o[1]
            var tw = 1f
            val move = i("move")
            if (move != 0) {
                // down (or up) a short way and in again, faded at both ends
                val q = fr(sp * t + hash(i, 7))
                y += (q - 0.5f) * u * 0.07f * (if (move == 1) 1f else -1f)
                x += u * 0.006f * sin(TAU * (q + hash(i, 8)))
                tw = sin(PIF * q)
            } else if (sp != 0) {
                val ph = hash(i, 7)
                x += u * 0.008f * cos(TAU * (sp * t + ph)); y += u * 0.008f * sin(TAU * (sp * t + ph))
                tw = 0.6f + 0.4f * osc(sp, hash(i, 8))
            }
            val dot = fade(if (hash(i, 9) < 0.6f) c1 else c2, a * tw * (0.5f + 0.5f * hash(i, 4)))
            val s = u * (0.0008f + 0.0022f * hash(i, 3).pow(2f))
            when (i("speck")) {
                1 -> {
                    fill(p, dot)
                    val sv = c.save(); c.translate(x, y); c.rotate(hash(i, 11) * 180f)
                    c.drawRect(-s * 1.8f, -s * 0.9f, s * 1.8f, s * 0.9f, p)
                    c.restoreToCount(sv)
                }
                2 -> {
                    stroke(p, dot, s * 0.7f)
                    val an = TAU * hash(i, 11); val l = s * 5f
                    c.drawLine(x - cos(an) * l, y - sin(an) * l, x + cos(an) * l * 0.4f, y + sin(an) * l * 0.4f, p)
                    c.drawLine(x + cos(an) * l * 0.4f, y + sin(an) * l * 0.4f, x + cos(an + 0.9f) * l, y + sin(an + 0.9f) * l, p)
                }
                else -> { fill(p, dot); c.drawCircle(x, y, s, p) }
            }
        }
        c.restore()
    }

    // 11. scratches: thin light lines mostly along the edge, doubled faintly, plus nicks
    tx(
        "TEX_SCRATCHES", "Light scratch lines and nicks around the edge like worn film or vinyl. Flicker steps redraws them.",
        listOf(
            amount("Strength", 0.85f), txW(0.3f), f("count", "Scratches", 0f, 1f, 0.5f), f("length", "Length", 0f, 1f, 0.5f),
            f("scatter", "Direction scatter", 0f, 1f, 0.3f), f("thick", "Line width", 0f, 1f, 0.4f), n("speed", "Flicker steps", 0, 12, 0), seed(),
            ang("angle", "Turn", 0f), f("curl", "Curl", 0f, 1f, 0f),
        ),
    ) { c, p, z ->
        val c1 = col("main"); val c2 = col("accent")
        val a0 = p("amount")
        val cnt = 8 + (p("count") * 110f).toInt()
        val perim = txLen(frame)
        val st = txBoil() * 53
        val o = FloatArray(4)
        val turn = Math.toRadians(p("angle").toDouble()).toFloat()
        val curl = p("curl")
        val hair = Path()
        for (i in 0 until cnt) {
            val s = hash(i, 1, st) * perim
            txPt(frame, s, z * hash(i, 2, st).pow(1.4f), o)
            val x = o[0]; val y = o[1]
            val an = atan2(-o[2], o[3]) + (hash(i, 3, st) - 0.5f) * 3f * p("scatter") + turn
            val long = i % 9 == 0
            val len = u * (0.015f + 0.07f * hash(i, 4, st).pow(2f)) * (0.5f + p("length") * 1.5f) * (if (long) 3f else 1f)
            val dx = cos(an) * len; val dy = sin(an) * len
            val wd = u * (0.0007f + 0.0014f * hash(i, 5, st)) * (0.6f + p("thick") * 1.2f)
            val al = a0 * (0.35f + 0.65f * hash(i, 6, st))
            stroke(p, fade(c1, al), wd)
            if (curl > 0f) {
                val bend = curl * (hash(i, 8, st) - 0.5f) * 2f
                hair.reset(); hair.moveTo(x, y); hair.quadTo(x + dx * 0.5f - dy * bend, y + dy * 0.5f + dx * bend, x + dx, y + dy)
                c.drawPath(hair, p)
            } else c.drawLine(x, y, x + dx, y + dy, p)
            val off = wd * 2f
            stroke(p, fade(c2, al * 0.6f), wd * 0.8f)
            c.drawLine(x - sin(an) * off, y + cos(an) * off, x - sin(an) * off + dx * 0.6f, y + cos(an) * off + dy * 0.6f, p)
            if (hash(i, 7, st) > 0.75f) {
                txPt(frame, s, 0f, o)
                stroke(p, fade(c1, 0.9f * a0), wd * 3f)
                p.strokeCap = Paint.Cap.BUTT
                c.drawLine(o[0], o[1], o[0] + o[2] * u * 0.008f, o[1] + o[3] * u * 0.008f, p)
            }
        }
    }

    // 12. cracks: jagged, branching lines growing inward
    tx(
        "TEX_CRACKS", "Branching cracks growing inward from the edge: dark trunks with finer branches.",
        listOf(
            amount("Strength", 0.9f), txW(0.3f), f("count", "Cracks", 0f, 1f, 0.5f), f("branch", "Branching", 0f, 1f, 0.5f),
            f("rough", "Jaggedness", 0f, 1f, 0.5f), f("thick", "Line width", 0f, 1f, 0.4f), seed(),
            ch("origin", "Start at", 0, "Edges", "Corners", "Impact point"),
            f("px", "Impact X", 0f, 1f, 0.2f).copy(visible = { k -> Math.round(k("origin")) == 2 }),
            f("py", "Impact Y", 0f, 1f, 0.2f).copy(visible = { k -> Math.round(k("origin")) == 2 }),
        ),
    ) { c, p, z ->
        val cnt = 3 + (p("count") * 11f).toInt()
        val perim = txLen(frame)
        val g = TxGrow(
            this, c, p, col("main"), col("accent"), max(u * 0.01f, z / 20f), 0.4f + p("rough") * 0.9f,
            false, 0.1f + p("branch") * 0.35f, 0.7f, p("amount"),
        )
        g.max = (400 / cnt).coerceIn(20, 80)
        val o = FloatArray(4)
        val w = u * (0.001f + p("thick") * 0.005f)
        val origin = i("origin")
        for (i in 0 until cnt) {
            g.cnt = 0
            val len = z * (0.5f + hash(i, 3))
            when (origin) {
                1 -> {
                    val x = if (i % 2 == 0) frame.left else frame.right
                    val y = if (i % 4 < 2) frame.top else frame.bottom
                    g.grow(x, y, atan2(frame.centerY() - y, frame.centerX() - x) + (hash(i, 2) - 0.5f) * 1.4f, len * 1.3f, w, 0, i * 101 + 5)
                }
                2 -> g.grow(
                    frame.left + p("px") * frame.width(), frame.top + p("py") * frame.height(),
                    TAU * (i + 0.6f * hash(i, 2)) / cnt, len * 1.6f, w, 0, i * 101 + 5,
                )
                else -> {
                    txPt(frame, hash(i, 1) * perim, 0f, o)
                    g.grow(o[0], o[1], atan2(o[3], o[2]) + (hash(i, 2) - 0.5f) * 0.9f, len, w, 0, i * 101 + 5)
                }
            }
        }
    }

    // 13. torn paper: the element is cut by a ragged tear, with a pale fibrous paper rim
    tx(
        "TEX_TORN", "Ragged torn paper edge with fibers. The sticker is cut at the tear; the area beyond it stays empty.",
        listOf(
            txW(0.12f), f("rim", "Paper rim", 0f, 1f, 0.4f), f("rough", "Roughness", 0f, 1f, 0.5f), f("fibers", "Fibers", 0f, 1f, 0.5f), seed(),
            ch("edges", "Torn sides", 0, *EDGE_SIDES.copyOfRange(0, 7)),
        ),
        raw = true,
    ) { c, p, z ->
        val c1 = col("main"); val c2 = col("accent")
        val rough = p("rough")
        val rimW = (0.02f + p("rim") * 0.12f) * min(frame.width(), frame.height())
        val base = z * 0.5f + u * 0.01f
        val pa = Path(); val pb = Path()
        val sides = sideBits(i("edges"))
        val beyond = z + u * 0.03f
        txRagged(pa, base, z * 0.45f * rough + u * 0.002f, u * 0.05f, u * 0.006f, 1, u * 0.004f * rough, u * 0.01f, sides, beyond)
        txRagged(pb, base + rimW, z * 0.2f * rough, u * 0.12f, u * 0.01f, 2, sides = sides, out = beyond)
        val ring = Path().apply { fillType = Path.FillType.EVEN_ODD; addPath(pa); addPath(pb) }
        c.save()
        if (sides != 15) c.clipRect(frame)
        c.clipPath(pa)
        c.save()
        c.clipPath(ring)
        fill(p, c1); c.drawPath(pa, p)
        stroke(p, fade(c2, 0.2f), rimW * 1.6f); c.drawPath(pb, p)
        stroke(p, fade(c2, 0.25f), rimW); c.drawPath(pb, p)
        stroke(p, fade(c2, 0.35f), rimW * 0.4f); c.drawPath(pb, p)
        c.restore()
        c.save()
        c.clipPath(pb)
        drawElement(c, null, 0f)
        c.restore()
        c.restore()
        // fibers sticking out of the torn edge, and dark ones along the inner edge of the rim
        val nf = (20f + p("fibers") * 140f).toInt()
        val pos = FloatArray(2); val tan = FloatArray(2)
        val pm = PathMeasure(pa, false)
        val len = pm.length
        if (len > 1f) for (i in 0 until nf) {
            pm.getPosTan(len * hash(i, 1), pos, tan)
            if (sides != 15 && !frame.contains(pos[0], pos[1])) continue
            val an = atan2(-tan[0], tan[1]) + (hash(i, 2) - 0.5f) * 1.2f
            val l = u * (0.004f + 0.014f * hash(i, 3))
            stroke(p, fade(c1, 0.8f * (0.4f + 0.6f * hash(i, 4))), u * 0.0009f * (0.6f + hash(i, 5)))
            c.drawLine(pos[0] - cos(an) * l * 0.5f, pos[1] - sin(an) * l * 0.5f, pos[0] + cos(an) * l, pos[1] + sin(an) * l, p)
        }
        val pm2 = PathMeasure(pb, false)
        val len2 = pm2.length
        if (len2 > 1f) for (i in 0 until nf / 2) {
            pm2.getPosTan(len2 * hash(i, 11), pos, tan)
            if (sides != 15 && !frame.contains(pos[0], pos[1])) continue
            val an = atan2(tan[0], -tan[1]) + (hash(i, 12) - 0.5f) * 1.4f
            val l = u * (0.003f + 0.008f * hash(i, 13))
            stroke(p, fade(c2, 0.4f * (0.4f + 0.6f * hash(i, 14))), u * 0.0008f)
            c.drawLine(pos[0], pos[1], pos[0] + cos(an) * l, pos[1] + sin(an) * l, p)
        }
    }

    // 14. burnt edge: element cut by a ragged burn, charred scorch, glowing ember line with travelling hot spots
    tx(
        "TEX_BURNT", "Charred ragged edge with a glowing ember line. The sticker is burnt away beyond the edge; Glow speed moves the hot spots.",
        listOf(
            txW(0.12f), f("rough", "Roughness", 0f, 1f, 0.5f), f("char", "Char", 0f, 1f, 0.7f), f("glow", "Ember glow", 0f, 1f, 0.7f),
            n("speed", "Glow speed", 0, 6, 1), seed(),
            ch("edges", "Burnt sides", 0, *EDGE_SIDES.copyOfRange(0, 7)), n("sparks", "Sparks", 0, 80, 24, TrackHint.PLAIN), f("rise", "Sparks rise", 0f, 1f, 0f),
        ),
        raw = true,
    ) { c, p, z ->
        val c1 = col("main"); val cc = col("accent")
        val rough = p("rough"); val chr = p("char"); val glow = p("glow")
        val gap = z * 0.35f
        val base = z * 0.55f + u * 0.01f
        val pa = Path(); val pb = Path()
        val sides = sideBits(i("edges"))
        val beyond = z + u * 0.03f
        txRagged(pa, base, z * 0.4f * rough + u * 0.002f, u * 0.04f, u * 0.006f, 1, u * 0.006f * rough, u * 0.012f, sides, beyond)
        txRagged(pb, base + gap, z * 0.4f * rough + u * 0.002f, u * 0.04f, u * 0.006f, 1, u * 0.006f * rough, u * 0.012f, sides, beyond)
        c.save()
        if (sides != 15) c.clipRect(frame)
        c.clipPath(pa)
        drawElement(c, null, 0f)
        stroke(p, fade(cc, 0.28f * chr), gap * 4f); c.drawPath(pb, p)
        stroke(p, fade(cc, 0.4f * chr), gap * 2.4f); c.drawPath(pb, p)
        stroke(p, fade(cc, 0.6f * chr), gap * 1.6f); c.drawPath(pb, p)
        stroke(p, fade(cc, 0.95f), u * 0.003f); c.drawPath(pa, p)
        val flick = if (sp == 0) 1f else 0.85f + 0.15f * osc(sp, 0.1f)
        val w0 = u * 0.0035f * (0.5f + glow)
        stroke(p, fade(c1, 0.12f * glow * flick), w0 * 6f); c.drawPath(pb, p)
        stroke(p, fade(c1, 0.3f * glow * flick), w0 * 3f); c.drawPath(pb, p)
        stroke(p, fade(c1, 0.85f * flick), w0 * 1.4f); c.drawPath(pb, p)
        // hot spots travelling along the ember
        val on = u * 0.04f; val off = u * 0.07f
        stroke(p, fade(mix(c1, -1, 0.7f), 0.9f * glow * flick), w0 * 0.9f)
        p.pathEffect = DashPathEffect(floatArrayOf(on, off), sp * t * (on + off))
        c.drawPath(pb, p)
        p.pathEffect = null
        // sparks
        val pm = PathMeasure(pb, false)
        val len = pm.length
        val pos = FloatArray(2); val tan = FloatArray(2)
        val rise = p("rise")
        if (len > 1f) for (i in 0 until i("sparks")) {
            pm.getPosTan(len * hash(i, 1), pos, tan)
            var tw = if (sp == 0) 0.7f else 0.5f + 0.5f * osc(max(1, sp), hash(i, 2))
            val off2 = (hash(i, 3) - 0.5f) * gap * 1.5f
            var x = pos[0] - tan[1] * off2; var y = pos[1] + tan[0] * off2
            if (rise > 0f) {
                val q = fr(sp * t + hash(i, 5))
                y -= q * rise * u * 0.12f
                x += sin(TAU * (q + hash(i, 6))) * rise * u * 0.012f
                tw *= 1f - q * q
            }
            fill(p, fade(mix(c1, -1, 0.5f), tw * glow))
            c.drawCircle(x, y, u * (0.0012f + 0.002f * hash(i, 4)), p)
        }
        c.restore()
    }

    // 15. water stains: wobbly rings with darker rims, double cup rings, tiny drops
    tx(
        "TEX_STAIN", "Coffee and water ring stains, with darker rims, mostly near the corners.",
        listOf(
            amount("Strength", 0.8f), txW(0.3f), f("count", "Rings", 0f, 1f, 0.5f), f("size", "Size", 0f, 1f, 0.5f),
            f("rim", "Rim darkness", 0f, 1f, 0.6f), seed(),
            ch("shape", "Ring shape", 0, "Round", "Square", "Hexagon", "Triangle"), f("wobble", "Irregularity", 0f, 1f, 0.25f),
            f("wash", "Inner wash", 0f, 1f, 0.5f), n("drops", "Drops per ring", 0, 12, 4, TrackHint.PLAIN),
        ),
    ) { c, p, z ->
        val c1 = col("main"); val c2 = col("accent")
        val a = p("amount"); val rim = p("rim")
        val cnt = 2 + (p("count") * 6f).toInt()
        val perim = txLen(frame)
        val o = FloatArray(4)
        val path = Path()
        c.save()
        c.clipRect(frame)
        for (i in 0 until cnt) {
            val x: Float; val y: Float
            if (i < 4) {
                x = (if (i % 2 == 0) frame.left else frame.right) + (if (i % 2 == 0) 1f else -1f) * z * 0.35f
                y = (if (i < 2) frame.top else frame.bottom) + (if (i < 2) 1f else -1f) * z * 0.35f
            } else {
                txPt(frame, hash(i, 1) * perim, z * 0.4f * hash(i, 2), o); x = o[0]; y = o[1]
            }
            val r = z * (0.35f + p("size") * 0.9f) * (0.6f + 0.7f * hash(i, 3))
            val corners = when (i("shape")) { 1 -> 4; 2 -> 6; 3 -> 3; else -> 0 }
            val wob = p("wobble")
            txRing(path, x, y, r, i * 5, wob * 0.4f, corners)
            fill(p, fade(c2, 0.4f * p("wash") * a)); c.drawPath(path, p)
            stroke(p, fade(c1, 0.14f * a * rim), u * 0.012f); c.drawPath(path, p)
            stroke(p, fade(c1, 0.55f * a * (0.5f + 0.5f * rim)), u * (0.002f + 0.003f * hash(i, 4))); c.drawPath(path, p)
            if (hash(i, 6) < 0.6f) {
                txRing(path, x + r * 0.08f, y + r * 0.06f, r * 0.86f, i * 5 + 2, wob * 0.32f, corners)
                stroke(p, fade(c1, 0.3f * a * rim), u * 0.0018f); c.drawPath(path, p)
            }
            for (j in 0 until i("drops")) {
                val an = TAU * hash(i, 20 + j)
                fill(p, fade(c1, 0.4f * a))
                c.drawCircle(x + cos(an) * r * 1.15f, y + sin(an) * r * 1.15f, u * (0.002f + 0.004f * hash(i, 30 + j)), p)
            }
        }
        c.restore()
    }

    // 16. rust: a solid ragged rust rim and blooming pitted flecks creeping inward in patches
    tx(
        "TEX_RUST", "Orange-brown rust bloom creeping from the edges in patches, with darker pits.",
        listOf(
            amount("Strength", 0.85f), txW(0.3f), f("spread", "Bloom", 0f, 1f, 0.5f), f("size", "Fleck size", 0f, 1f, 0.5f),
            f("rough", "Roughness", 0f, 1f, 0.5f), seed(), f("streaks", "Run-off streaks", 0f, 1f, 0f),
        ),
    ) { c, p, z ->
        val c1 = col("main"); val c2 = col("accent")
        val a = p("amount"); val rough = p("rough")
        val path = Path()
        txRagged(path, z * 0.14f, z * 0.12f * (0.3f + rough), u * 0.05f, u * 0.01f, 1, u * 0.004f * rough, u * 0.01f)
        val ring = txOuter(path)
        fill(p, fade(c1, 0.55f * a)); c.drawPath(ring, p)
        stroke(p, fade(c2, 0.45f * a), u * 0.003f); c.drawPath(path, p)
        val cnt = 40 + (p("spread") * 110f).toInt()
        val perim = txLen(frame)
        val o = FloatArray(4)
        for (i in 0 until cnt) {
            val s = hash(i, 1) * perim
            val ext = z * (0.25f + 1.0f * sm(0.35f, 0.75f, noise(s / (u * 0.2f), 4.4f)))
            val d = z * 0.1f + ext * hash(i, 2).pow(1.2f)
            txPt(frame, s, d, o)
            val r = u * (0.004f + p("size") * 0.016f) * (0.4f + hash(i, 3)) * (1.1f - 0.6f * d / (ext + z * 0.1f))
            val streaks = p("streaks")
            if (streaks > 0f && hash(i, 8) < 0.15f + 0.4f * streaks) {
                val len = u * 0.2f * streaks * (0.2f + hash(i, 9))
                stroke(p, fade(c1, 0.3f * a), r * 0.7f); c.drawLine(o[0], o[1], o[0], o[1] + len * 0.6f, p)
                stroke(p, fade(c1, 0.3f * a), r * 0.3f); c.drawLine(o[0], o[1], o[0], o[1] + len, p)
            }
            fill(p, fade(c2, 0.3f * a)); c.drawCircle(o[0], o[1], r * 1.4f, p)
            fill(p, fade(c1, 0.5f * a)); c.drawCircle(o[0], o[1], r, p)
            if (hash(i, 5) > 0.7f) { fill(p, fade(mix(c1, -1, 0.3f), 0.6f * a)); c.drawCircle(o[0], o[1], r * 0.35f, p) }
            if (hash(i, 6) > 0.85f) { fill(p, fade(c2, 0.8f * a)); c.drawCircle(o[0] + r * 0.4f, o[1] - r * 0.3f, r * 0.25f, p) }
        }
    }

    // 17. moss: bumpy clumps of circles along the bottom and climbing the corners, with lichen rosettes and stalks
    tx(
        "TEX_MOSS", "Green moss clumps growing along the bottom and up the corners, with lichen rosettes and little stalks.",
        listOf(
            amount("Strength", 0.95f), txW(0.3f), f("count", "Clumps", 0f, 1f, 0.55f), f("size", "Clump size", 0f, 1f, 0.5f),
            f("lichen", "Lichen & stalks", 0f, 1f, 0.5f), seed(),
            ch("from", "Grows from", 0, "Bottom", "Top", "Left", "Right", "Top + bottom"), f("flowers", "Flowers", 0f, 1f, 0f),
        ),
        sides = false,
    ) { c, p, z ->
        val from = i("from")
        for (side in if (from == 4) intArrayOf(0, 1) else intArrayOf(from)) txFrom(c, side) { fr0 ->
        val c1 = col("main"); val c2 = col("accent")
        val a = p("amount")
        val l = fr0.left; val r = fr0.right; val bt = fr0.bottom; val fw = fr0.width()
        val cnt = 20 + (p("count") * 35f).toInt()
        val pale = mix(c1, -1, 0.35f)
        for (i in 0 until cnt) {
            val x: Float; val y: Float
            if (hash(i, 1) < 0.7f) {
                x = l + fw * hash(i, 2)
                if (noise(x / (u * 0.15f), 1.7f) < 0.3f) continue
                y = bt - z * 0.06f * hash(i, 3)
            } else {
                x = if (hash(i, 4) < 0.5f) l + z * 0.08f * hash(i, 5) else r - z * 0.08f * hash(i, 5)
                y = bt - z * 1.6f * hash(i, 6).pow(2f)
            }
            val f = 1f - (bt - y) / (z * 1.8f)
            val rr = z * (0.09f + 0.14f * hash(i, 7)) * (0.5f + p("size")) * (0.5f + 0.5f * f)
            fill(p, fade(c2, 0.85f * a)); c.drawCircle(x, y + rr * 0.15f, rr * 1.05f, p)
            for (j in 0 until 3) {
                val an = TAU * j / 3f + hash(i, 8 + j)
                fill(p, fade(mix(c1, c2, 0.25f * hash(i, 12 + j)), a))
                c.drawCircle(x + cos(an) * rr * 0.7f, y + sin(an) * rr * 0.55f - rr * 0.15f, rr * (0.5f + 0.25f * hash(i, 16 + j)), p)
            }
            fill(p, fade(c1, a)); c.drawCircle(x, y - rr * 0.1f, rr * 0.85f, p)
            fill(p, fade(pale, 0.55f * a)); c.drawCircle(x - rr * 0.25f, y - rr * 0.4f, rr * 0.28f, p)
            if (i % 4 == 0 && p("lichen") > 0.05f) {
                val h = rr * 1.4f * p("lichen")
                val sx = x + (hash(i, 20) - 0.5f) * rr
                stroke(p, fade(c2, 0.9f * a), u * 0.0012f); c.drawLine(sx, y - rr * 0.6f, sx + rr * 0.1f, y - rr * 0.6f - h, p)
                fill(p, fade(pale, a)); c.drawCircle(sx + rr * 0.1f, y - rr * 0.6f - h, rr * 0.13f, p)
            }
            if (hash(i, 40) < 0.7f * p("flowers")) {
                val fx = x + (hash(i, 41) - 0.5f) * rr; val fy = y - rr * (0.5f + 0.5f * hash(i, 42))
                val pr = u * 0.0075f * (0.7f + hash(i, 43))
                fill(p, fade(if (hash(i, 44) < 0.5f) -1 else 0xFFFFB3D1.toInt(), a))
                for (j in 0 until 5) c.drawCircle(fx + cos(TAU * j / 5f) * pr, fy + sin(TAU * j / 5f) * pr, pr * 0.7f, p)
                fill(p, fade(0xFFFFD23F.toInt(), a)); c.drawCircle(fx, fy, pr * 0.6f, p)
            }
        }
        // lichen rosettes
        val nl = (p("lichen") * 8f).toInt()
        for (i in 0 until nl) {
            val x = l + fw * hash(i, 31)
            val y = bt - z * (0.1f + 0.7f * hash(i, 32))
            val rr = u * (0.008f + 0.012f * hash(i, 33))
            stroke(p, fade(mix(pale, c1, 0.3f), 0.8f * a), u * 0.0015f); c.drawCircle(x, y, rr, p)
            fill(p, fade(pale, 0.8f * a)); c.drawCircle(x, y, rr * 0.35f, p)
            for (j in 0 until 5) c.drawCircle(x + cos(TAU * j / 5f) * rr * 0.7f, y + sin(TAU * j / 5f) * rr * 0.7f, rr * 0.12f, p)
        }
        }
    }

    // 18. ink bleed: layered soaked-in rim, feathery tendrils and blots
    tx(
        "TEX_INK", "Ink soaking in from the edges: a dark soaked rim, feathery tendrils and a few blots.",
        listOf(
            amount("Strength", 0.9f), txW(0.3f), f("tend", "Tendrils", 0f, 1f, 0.5f), f("rough", "Feathering", 0f, 1f, 0.5f),
            f("blots", "Blots", 0f, 1f, 0.4f), seed(), n("speed", "Creeping", 0, 6, 0),
        ),
    ) { c, p, z ->
        val c1 = col("main"); val c2 = col("accent")
        val a = p("amount"); val rough = p("rough")
        val path = Path()
        val depths = floatArrayOf(0.6f, 0.42f, 0.26f, 0.12f)
        for (j in 0 until 4) {
            val d = z * depths[j]
            txRagged(path, d, min(d * 0.9f, z * 0.2f * (0.3f + rough)), u * 0.06f, u * 0.01f, j * 5 + 3, u * 0.004f * rough, u * 0.012f)
            fill(p, fade(c1, 0.22f * a)); c.drawPath(txOuter(path), p)
        }
        val cnt = 14 + (p("tend") * 26f).toInt()
        val perim = txLen(frame)
        val g = TxGrow(this, c, p, c1, c2, max(u * 0.008f, z / 10f), 0.4f + rough * 0.8f, true, 0.3f, 0.7f, a * 0.8f)
        g.max = (420 / cnt).coerceIn(8, 40)
        val o = FloatArray(4)
        for (i in 0 until cnt) {
            txPt(frame, hash(i, 1) * perim, z * 0.1f, o)
            g.cnt = 0
            val creep = if (sp == 0) 1f else 0.25f + 0.75f * pulse(sp)
            g.grow(o[0], o[1], atan2(o[3], o[2]) + (hash(i, 2) - 0.5f) * 0.8f, z * (0.6f + 0.9f * hash(i, 3)) * creep, u * 0.0025f * (0.6f + hash(i, 4)), 0, i * 67 + 3)
        }
        val nb = (p("blots") * 8f).toInt()
        for (i in 0 until nb) {
            txPt(frame, hash(i, 41) * perim, z * 0.3f * hash(i, 42), o)
            txBlob(path, o[0], o[1], u * (0.006f + 0.02f * hash(i, 43)), i * 3, 0.5f)
            fill(p, fade(c1, a)); c.drawPath(path, p)
        }
    }

    // 19. watercolor: two translucent washes with ragged outlines, pooled darker rims and blooms
    tx(
        "TEX_WATERCOLOR", "Wet watercolor wash with blooms and a darker pooled rim at the edge of the paint.",
        listOf(
            amount("Wetness", 0.8f), txW(0.3f), f("blooms", "Blooms", 0f, 1f, 0.5f), f("rim", "Pooled rim", 0f, 1f, 0.6f),
            f("rough", "Rough edge", 0f, 1f, 0.5f), seed(), n("washes", "Washes", 1, 4, 2, TrackHint.PLAIN),
        ),
    ) { c, p, z ->
        val c1 = col("main"); val c2 = col("accent")
        val a = p("amount"); val rim = p("rim"); val rough = p("rough")
        val path = Path()
        for (layer in 0 until i("washes").coerceIn(1, 4)) {
            val colr = if (layer % 2 == 0) c1 else c2
            val dark = mix(colr, TX_BLACK, 0.4f)
            val d = z * (when (layer) { 0 -> 0.6f; 1 -> 0.9f; 2 -> 1.25f; else -> 0.3f })
            txRagged(path, d, d * 0.5f * (0.2f + rough), u * 0.15f, u * 0.012f, 10 + layer * 7, u * 0.004f * rough, u * 0.015f)
            fill(p, fade(colr, (when (layer) { 0 -> 0.5f; 1 -> 0.35f; 2 -> 0.22f; else -> 0.4f }) * a)); c.drawPath(txOuter(path), p)
            stroke(p, fade(dark, 0.18f * rim), u * 0.012f); c.drawPath(path, p)
            stroke(p, fade(dark, 0.5f * rim), u * 0.003f); c.drawPath(path, p)
        }
        val nb = 1 + (p("blooms") * 5f).toInt()
        val perim = txLen(frame)
        val o = FloatArray(4)
        for (i in 0 until nb) {
            val colr = if (i % 2 == 0) c2 else c1
            txPt(frame, hash(i, 1) * perim, z * (0.35f + 0.7f * hash(i, 2)), o)
            val r = z * (0.18f + 0.3f * hash(i, 3))
            txBlob(path, o[0], o[1], r, i * 9, 0.35f)
            fill(p, fade(colr, 0.16f * a)); c.drawPath(path, p)
            stroke(p, fade(mix(colr, TX_BLACK, 0.4f), 0.35f * rim), u * 0.002f); c.drawPath(path, p)
            fill(p, fade(mix(colr, -1, 0.6f), 0.18f * a)); c.drawCircle(o[0], o[1], r * 0.45f, p)
        }
    }

    // 20. chalk: wobbly overlapping chalk strokes, scuffed away with dry-brush streaks and powder grain
    tx(
        "TEX_CHALK", "Rough chalk stroke border with a powdery texture: dry streaks and grain are rubbed out of the strokes.",
        listOf(
            amount("Pressure", 0.85f), txW(0.25f), f("grain", "Powdery grain", 0f, 1f, 0.6f), f("rough", "Wobble", 0f, 1f, 0.5f),
            f("dust", "Loose powder", 0f, 1f, 0.5f), seed(),
            n("strokes", "Strokes", 2, 10, 6, TrackHint.PLAIN), ch("style", "Stroke style", 0, "Solid", "Dashed", "Double line"),
        ),
    ) { c, p, z ->
        val c1 = col("main"); val c2 = col("accent")
        val a = p("amount"); val grain = p("grain")
        val layer = c.saveLayer(frame, null)
        val path = Path()
        val passes = i("strokes").coerceIn(2, 10)
        val style = i("style")
        for (k in 0 until passes) {
            val d = if (style != 2) z * (0.15f + 0.7f * k / (passes - 1f))
            else z * ((if (k < passes / 2) 0.1f else 0.85f) + 0.1f * k / passes)
            txRagged(path, d, z * 0.08f * (0.2f + p("rough")), u * 0.08f, u * 0.01f, 40 + k * 13, u * 0.003f * p("rough"), u * 0.01f)
            stroke(p, fade(if (k % 3 == 1) c2 else c1, a * (0.55f + 0.1f * (k % 3))), max(z * (if (style == 2) 0.18f else 0.28f), u * 0.004f))
            if (style == 1) p.pathEffect = DashPathEffect(floatArrayOf(u * 0.09f, u * 0.07f), hash(k, 61) * u * 0.02f)
            c.drawPath(path, p)
        }
        val perim = txLen(frame)
        val o = FloatArray(4)
        val nd = (p("dust") * 150f).toInt()
        for (i in 0 until nd) {
            txPt(frame, hash(i, 1) * perim, z * 1.3f * hash(i, 2), o)
            fill(p, fade(c2, 0.5f * a * hash(i, 3)))
            c.drawCircle(o[0], o[1], u * (0.0008f + 0.0018f * hash(i, 4)), p)
        }
        // rub the grain out: erase dots and dry-brush streaks along the stroke
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.blendMode = BlendMode.DST_OUT
        val ng = (grain * 220f).toInt()
        for (i in 0 until ng) {
            txPt(frame, hash(i, 11) * perim, z * 1.1f * hash(i, 12), o)
            p.alpha = (255f * (0.5f + 0.5f * hash(i, 13))).toInt()
            c.drawCircle(o[0], o[1], u * (0.0012f + 0.0035f * hash(i, 14)), p)
        }
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.blendMode = BlendMode.DST_OUT; p.strokeCap = Paint.Cap.ROUND
        for (i in 0 until (grain * 60f).toInt()) {
            txPt(frame, hash(i, 21) * perim, z * hash(i, 22), o)
            val l = u * (0.03f + 0.09f * hash(i, 23))
            p.strokeWidth = u * (0.0008f + 0.0016f * hash(i, 24))
            p.alpha = (255f * (0.5f + 0.5f * hash(i, 25))).toInt()
            c.drawLine(o[0], o[1], o[0] + o[3] * l, o[1] - o[2] * l, p)
        }
        p.reset()
        c.restoreToCount(layer)
    }
}
