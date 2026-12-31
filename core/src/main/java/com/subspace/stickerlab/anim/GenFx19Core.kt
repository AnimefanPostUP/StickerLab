package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.sqrt

/*
 * Helpers of the nineteenth set (spotlights GenFx19a.kt, lasers GenFx19b.kt): soft light shapes drawn
 * with canvas calls (so the GPU renderer draws them on the GPU as they are). In effects blended ADD
 * they light what is below; [ltAdd] makes a paint add on its own (for REPLACE effects that also darken).
 */

/** [p] adds its light to what is already in the layer. */
fun ltAdd(p: Paint): Paint { p.blendMode = BlendMode.PLUS; return p }

/** A cone narrower at the lamp than this share of its far end counts as coming from a point. */
const val POINTED = 0.25f

/**
 * A soft cone of light from the lamp at ([ox], [oy]) to ([tx], [ty]): half width [w0] at the lamp,
 * [w1] at the far end, brightest at the lamp. Three layers, each wider and fainter, make the soft edge.
 * [back]: the beam comes out of nothing that far behind the lamp; [on]: it goes on that far past the
 * far end. As wide there as at the end it grows from, except a [POINTED] beam's lamp end.
 */
fun ltCone(c: Canvas, p: Paint, ox: Float, oy: Float, tx: Float, ty: Float, w0: Float, w1: Float, col: Int, a: Float, add: Boolean = false, back: Float = 0f, on: Float = 0f) {
    if (a <= 0.004f) return
    val dx = tx - ox; val dy = ty - oy; val len = max(1f, sqrt(dx * dx + dy * dy))
    val nx = -dy / len; val ny = dx / len
    val path = Path()
    LightLook.now?.takeIf { it.beam != 0 }?.let { ltConeLook(it, c, p, path, ox, oy, tx, ty, nx, ny, len, w0, w1, col, a, add, back, on); return }
    for (layer in 0..2) {
        val k = 1f + layer * 0.4f; val al = a * (if (layer == 0) 0.45f else if (layer == 1) 0.22f else 0.1f)
        path.rewind()
        val ux = dx / len; val uy = dy / len
        path.moveTo(ox + nx * w0 * k, oy + ny * w0 * k); path.lineTo(tx + nx * w1 * k, ty + ny * w1 * k)
        if (on > 0f) { path.lineTo(tx + ux * on + nx * w1 * k, ty + uy * on + ny * w1 * k); path.lineTo(tx + ux * on - nx * w1 * k, ty + uy * on - ny * w1 * k) }
        path.lineTo(tx - nx * w1 * k, ty - ny * w1 * k); path.lineTo(ox - nx * w0 * k, oy - ny * w0 * k)
        if (back > 0f) {
            val bw = if (w0 < w1 * POINTED) 0f else w0 * k // a pointed beam comes to its point out there
            path.lineTo(ox - ux * back - nx * bw, oy - uy * back - ny * bw); path.lineTo(ox - ux * back + nx * bw, oy - uy * back + ny * bw)
        }
        path.close()
        if (back > 0f) linGrad(p, ox - ux * back, oy - uy * back, tx, ty, intArrayOf(withA19(col, 0f), withA19(col, al), withA19(col, al * 0.3f)), floatArrayOf(0f, back / (back + len), 1f))
        else linGrad(p, ox, oy, tx, ty, intArrayOf(withA19(col, al), withA19(col, al * 0.3f)))
        if (add) ltAdd(p)
        c.drawPath(path, p)
    }
    p.shader = null
}

/** [ltCone] as a soft, hard, striped or shimmering beam ([LightLook]): made of strips side by side, from -1 to 1 across it. */
private fun ltConeLook(look: LightLook, c: Canvas, p: Paint, path: Path, ox: Float, oy: Float, tx: Float, ty: Float, nx: Float, ny: Float, len: Float, w0: Float, w1: Float, col: Int, a: Float, add: Boolean, back: Float, on: Float) {
    val ux = (tx - ox) / len; val uy = (ty - oy) / len; val far = len + on
    fun strip(from: Float, to: Float, al: Float) {
        if (al <= 0.003f) return
        fun at(d: Float, k: Float): Float { val wd = when { d < 0f -> if (w0 < w1 * POINTED) 0f else w0; d > len -> w1; else -> w0 + (w1 - w0) * d / len }; return k * wd }
        fun x(d: Float, k: Float) = ox + ux * d + nx * at(d, k)
        fun y(d: Float, k: Float) = oy + uy * d + ny * at(d, k)
        path.rewind()
        val ds = if (back > 0f) floatArrayOf(-back, 0f, len, far) else floatArrayOf(0f, len, far)
        ds.forEachIndexed { i, d -> if (i == 0) path.moveTo(x(d, from), y(d, from)) else path.lineTo(x(d, from), y(d, from)) }
        for (d in ds.reversed()) path.lineTo(x(d, to), y(d, to))
        path.close()
        if (back > 0f) linGrad(p, ox - ux * back, oy - uy * back, tx, ty, intArrayOf(withA19(col, 0f), withA19(col, al), withA19(col, al * 0.3f)), floatArrayOf(0f, back / (back + len), 1f))
        else linGrad(p, ox, oy, tx, ty, intArrayOf(withA19(col, al), withA19(col, al * 0.3f)))
        if (add) ltAdd(p)
        c.drawPath(path, p)
    }
    val n = look.stripes
    when (look.beam) {
        // brightest in the middle, fading out past its sides
        1 -> for (k in 1..9) strip(-k * 0.22f, k * 0.22f, a * 0.13f)
        2 -> strip(-1f, 1f, a * 0.8f)
        3 -> for (k in 0 until n) { val s = 2f / n; strip(-1f + s * (k + 0.2f), -1f + s * (k + 0.8f), a * 0.85f) }
        else -> {
            strip(-1f, 1f, a * 0.25f)
            for (k in 0 until n) {
                // every ray swells at its own moment
                val x = 2f * hash01(k, 1, 831) - 1f; val wd = 0.05f + 0.16f * hash01(k, 2, 832)
                val on1 = 0.5f + 0.5f * kotlin.math.sin(TAU * ((1 + k % 3) * look.t + hash01(k, 3, 833)))
                strip((x - wd).coerceAtLeast(-1.1f), (x + wd).coerceAtMost(1.1f), a * 0.6f * on1)
            }
        }
    }
    p.shader = null
}

/** [ltPool] in another shape ([LightLook]): its light through a mask in front of the lamp. */
private fun ltPoolLook(shape: Int, c: Canvas, p: Paint, x: Float, y: Float, rx: Float, ry: Float, col: Int, a: Float, add: Boolean) {
    c.save(); c.scale(1f, ry / rx, x, y)
    if (shape == 1) {
        radGrad(p, x, y, rx, intArrayOf(withA19(col, 0f), withA19(col, a * 0.15f), withA19(col, a), withA19(col, a), withA19(col, 0f)), floatArrayOf(0f, 0.5f, 0.68f, 0.8f, 1f))
        if (add) ltAdd(p)
        c.drawCircle(x, y, rx, p); c.restore(); p.shader = null
        return
    }
    // (a little light around it holds it together)
    radGrad(p, x, y, rx, intArrayOf(withA19(col, a * 0.3f), withA19(col, 0f)), floatArrayOf(0f, 1f))
    if (add) ltAdd(p)
    c.drawCircle(x, y, rx, p)
    radGrad(p, x, y, rx, intArrayOf(withA19(col, a), withA19(col, a), withA19(col, a * 0.45f)), floatArrayOf(0f, 0.5f, 1f))
    if (add) ltAdd(p)
    p.maskFilter = android.graphics.BlurMaskFilter(max(0.6f, rx * 0.035f), android.graphics.BlurMaskFilter.Blur.NORMAL)
    val path = Path()
    when (shape) {
        2 -> for (j in 0..1) for (i in 0..1) { val x0 = x + (i - 1) * rx * 0.68f + rx * 0.04f; val y0 = y + (j - 1) * rx * 0.68f + rx * 0.04f; path.addRect(x0, y0, x0 + rx * 0.6f, y0 + rx * 0.6f, Path.Direction.CW) }
        3 -> for (k in -2..2) { val d = k * 0.36f; val half = sqrt(max(0f, 1f - d * d)) * rx * 0.92f; path.addRect(x - half, y + (d - 0.1f) * rx, x + half, y + (d + 0.1f) * rx, Path.Direction.CW) }
        4 -> { path.addCircle(x, y, rx * 0.2f, Path.Direction.CW); for (k in 0 until 6) { val b = TAU * k / 6f; path.addCircle(x + rx * 0.6f * kotlin.math.cos(b), y + rx * 0.6f * kotlin.math.sin(b), rx * 0.2f, Path.Direction.CW) } }
        // one of the particles' shapes
        else -> OwnShape.path(path, com.subspace.stickerlab.data.ParamPick.of(shape.toFloat()) ?: 0, x, y, rx * 0.95f)
    }
    c.drawPath(path, p); c.restore()
    p.maskFilter = null; p.shader = null
}

/** A soft oval pool of light at ([x], [y]), [rx] wide and [ry] high. */
fun ltPool(c: Canvas, p: Paint, x: Float, y: Float, rx: Float, ry: Float, col: Int, a: Float, add: Boolean = false) {
    if (a <= 0.004f || rx < 0.5f || ry < 0.5f) return
    LightLook.now?.takeIf { it.pool != 0 }?.let { ltPoolLook(it.pool, c, p, x, y, rx, ry, col, a, add); return }
    radGrad(p, x, y, rx, intArrayOf(withA19(col, a), withA19(col, a * 0.6f), withA19(col, 0f)), floatArrayOf(0f, 0.45f, 1f))
    if (add) ltAdd(p)
    c.save(); c.scale(1f, ry / rx, x, y); c.drawCircle(x, y, rx, p); c.restore()
    p.shader = null
}

/** A round glow: white in the middle, [col] around it, gone at [r]. */
fun ltFlare(c: Canvas, p: Paint, x: Float, y: Float, r: Float, col: Int, a: Float, add: Boolean = false) {
    if (a <= 0.004f || r < 0.5f) return
    radGrad(p, x, y, r, intArrayOf(withA19(-1, a), withA19(col, a * 0.7f), withA19(col, 0f)), floatArrayOf(0f, 0.25f, 1f))
    if (add) ltAdd(p)
    c.drawCircle(x, y, r, p)
    p.shader = null
}

/** A laser beam: a wide faint glow, a narrower one and a bright core of [col] toward white, [w] thick. */
fun ltLaser(c: Canvas, p: Paint, x0: Float, y0: Float, x1: Float, y1: Float, col: Int, a: Float, w: Float, add: Boolean = false) {
    if (a <= 0.004f) return
    for ((k, ww) in floatArrayOf(0.12f, 0.3f, 1f).zip(floatArrayOf(w * 7f, w * 2.6f, w))) {
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = max(0.8f, ww); p.color = withA19(if (k >= 1f) mix19(col, -1, 0.55f) else col, a * k)
        if (add) ltAdd(p)
        c.drawLine(x0, y0, x1, y1, p)
    }
}

/** A path drawn as a laser line ([ltLaser] for any shape). */
fun ltLaserPath(c: Canvas, p: Paint, path: Path, col: Int, a: Float, w: Float, add: Boolean = false) {
    if (a <= 0.004f) return
    for ((k, ww) in floatArrayOf(0.12f, 0.3f, 1f).zip(floatArrayOf(w * 7f, w * 2.6f, w))) {
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
        p.strokeWidth = max(0.8f, ww); p.color = withA19(if (k >= 1f) mix19(col, -1, 0.55f) else col, a * k)
        if (add) ltAdd(p)
        c.drawPath(path, p)
    }
}

/** The whole of [r] darkened to [a] (0..1) except a soft hole of radius [hole] around ([x], [y]). */
fun ltDark(c: Canvas, p: Paint, r: RectF, x: Float, y: Float, hole: Float, a: Float, col: Int = 0xFF000000.toInt()) {
    if (a <= 0.004f) return
    if (hole < 1f) { p.reset(); p.color = withA19(col, a); c.drawRect(r, p); return }
    radGrad(p, x, y, hole, intArrayOf(withA19(col, 0f), withA19(col, 0f), withA19(col, a)), floatArrayOf(0f, 0.55f, 1f))
    c.drawRect(r.left - 2f, r.top - 2f, r.right + 2f, r.bottom + 2f, p)
    p.shader = null
}

/** [c] with alpha [a] (0..1). */
fun withA19(c: Int, a: Float): Int = (ink(a) shl 24) or (c and 0xFFFFFF)

/** [a] moved toward [b] by [f]. */
fun mix19(a: Int, b: Int, f: Float): Int = Px.lerp(a, b, f)

/** The rainbow color at [h] (0..1), or [col] when not [rainbow]. */
fun Gx.ltHue(rainbow: Boolean, col: Int, h: Float): Int = if (rainbow) fromHsv(fr(h), 0.85f, 1f) else col
