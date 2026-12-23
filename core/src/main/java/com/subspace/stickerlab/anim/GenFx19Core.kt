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

/** A soft oval pool of light at ([x], [y]), [rx] wide and [ry] high. */
fun ltPool(c: Canvas, p: Paint, x: Float, y: Float, rx: Float, ry: Float, col: Int, a: Float, add: Boolean = false) {
    if (a <= 0.004f || rx < 0.5f || ry < 0.5f) return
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
