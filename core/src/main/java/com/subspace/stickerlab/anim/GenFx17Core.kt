package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The seventeenth set (150): moving scenes (city, landscape, space), smoke & fire, debris & passing
 * objects, and crowds of copies of the element (formations, often smaller further back). All are
 * canvas drawing ([GenK.Draw]), so the CPU and the GPU renderer draw them alike. Files:
 * GenFx17a.kt (copies), GenFx17b.kt (city), GenFx17c.kt (landscape), GenFx17d.kt (space),
 * GenFx17e.kt (smoke & fire, debris & objects). The helpers below are shared by them.
 *
 * Seamless loops: everything that scrolls moves a whole number of its own periods per loop
 * ([shift]) and repeats with that period (items by index modulo their count, ridges made of whole
 * sine waves of the period), so frame N meets frame 0.
 */

// ---- time and scrolling ---------------------------------------------------------------------------

/** How far (pixels, 0 until [period]) a layer that moves [k] periods per "speed" has scrolled now. */
fun Gx.shift(k: Int, period: Float): Float = fr(k * sp * t) * period

/**
 * Items [gap] apart across [left]..[right] (with one more on each side) scrolled by [off] pixels
 * to the left; their ids repeat every [m] items, so an offset of m × gap looks the same as 0.
 */
inline fun strip(left: Float, right: Float, gap: Float, off: Float, m: Int, f: (x: Float, id: Int) -> Unit) {
    if (gap < 0.5f) return
    val k0 = floor((left + off) / gap).toInt() - 1
    val k1 = floor((right + off) / gap).toInt() + 1
    for (k in k0..k1) f(k * gap - off, k.mod(m.coerceAtLeast(1)))
}

/** A height −1..1 at [x] of a ridge that repeats every [period] pixels (whole sine waves only), [s] picks it. */
fun Gx.ridge(x: Float, period: Float, s: Int, rough: Float = 0.5f): Float {
    val u = x / period * TAU
    var v = 0f; var a = 1f; var sum = 0f
    for (i in 1..6) {
        v += a * sin(u * i + TAU * hash(s, i, 41))
        sum += a; a *= rough
    }
    return v / sum
}

/** The ridge [ridge] from [left] to [right] at [base] ± [amp], closed down to [bottom], scrolled by [off]. */
fun Gx.ridgePath(left: Float, right: Float, base: Float, amp: Float, period: Float, off: Float, s: Int, bottom: Float, rough: Float = 0.5f, sharp: Boolean = false): Path {
    val path = Path()
    val st = max(2f, (right - left) / 90f)
    path.moveTo(left - 2f, bottom)
    var x = left - 2f
    while (x <= right + st) {
        var r = ridge(x + off, period, s, rough)
        if (sharp) r = 1f - 2f * abs(r)
        path.lineTo(x, base - amp * r)
        x += st
    }
    path.lineTo(right + 2f, bottom)
    path.close()
    return path
}

// ---- colors ---------------------------------------------------------------------------------------

/** A color matrix fading the picture toward [col] by [k] (atmospheric depth), alpha kept. */
fun fogCm(col: Int, k: Float): ColorMatrix {
    val f = k.coerceIn(0f, 1f); val g = 1f - f
    val r = ((col shr 16) and 0xFF) * f; val gg = ((col shr 8) and 0xFF) * f; val b = (col and 0xFF) * f
    return ColorMatrix(floatArrayOf(g, 0f, 0f, 0f, r, 0f, g, 0f, 0f, gg, 0f, 0f, g, 0f, b, 0f, 0f, 0f, 1f, 0f))
}

/** A color matrix turning the hue by [deg] degrees (luminance about kept, like [Gx.hueRot]). */
fun hueCm(deg: Float): ColorMatrix {
    val a = Math.toRadians(deg.toDouble())
    val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
    return ColorMatrix(floatArrayOf(
        0.213f + ca * 0.787f - sa * 0.213f, 0.715f - ca * 0.715f - sa * 0.715f, 0.072f - ca * 0.072f + sa * 0.928f, 0f, 0f,
        0.213f - ca * 0.213f + sa * 0.143f, 0.715f + ca * 0.285f + sa * 0.140f, 0.072f - ca * 0.072f - sa * 0.283f, 0f, 0f,
        0.213f - ca * 0.213f - sa * 0.787f, 0.715f - ca * 0.715f + sa * 0.715f, 0.072f + ca * 0.928f + sa * 0.072f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    ))
}

/** [c] darker ([k] < 1) or lighter toward white ([k] > 1). */
fun Gx.tone(c: Int, k: Float): Int = if (k <= 1f) shade14(c, k, A(c)) else mix(c, withA(-1, A(c)), cl(k - 1f))

// ---- copies of the element --------------------------------------------------------------------------

/**
 * A copy of the element with its middle at ([x], [y]), scaled [s], turned [rot] degrees, [alpha]
 * strong, through [cm]; [flip] mirrors it. [fromX], [fromY]: the point of the element that goes there
 * (its box's middle by default).
 */
fun Gx.copy(
    c: Canvas, p: Paint, x: Float, y: Float, s: Float, rot: Float = 0f, alpha: Float = 1f, cm: ColorMatrix? = null,
    flip: Boolean = false, sy: Float = 1f, fromX: Float = bounds.centerX(), fromY: Float = bounds.centerY(),
) {
    if (s <= 0.003f || alpha <= 0.003f) return
    val mx = Matrix()
    mx.postTranslate(-fromX, -fromY)
    mx.postScale(if (flip) -s else s, s * sy)
    if (rot != 0f) mx.postRotate(rot)
    mx.postTranslate(x, y)
    lay(c, p, mx, alpha, cm)
}

/** A copy standing with its bottom middle on ([x], [y]) (feet on the ground). */
fun Gx.copyOn(c: Canvas, p: Paint, x: Float, y: Float, s: Float, rot: Float = 0f, alpha: Float = 1f, cm: ColorMatrix? = null, flip: Boolean = false, sy: Float = 1f) =
    copy(c, p, x, y, s, rot, alpha, cm, flip, sy, bounds.centerX(), bounds.bottom)

/** A ground shadow (soft dark oval) [wd] wide at ([x], [y]). */
fun Gx.footShadow(c: Canvas, p: Paint, x: Float, y: Float, wd: Float, a: Float = 0.3f) {
    if (wd < 1f) return
    radGrad(p, x, y, wd / 2f, intArrayOf(withA(0, ink(a)), withA(0, 0)))
    c.save(); c.scale(1f, 0.25f, x, y); c.drawCircle(x, y, wd / 2f, p); c.restore(); p.shader = null
}

/** The depth look of a copy [d] (0 = near .. 1 = far) back: fogged toward [fog] by [k]. */
fun depthCm(fog: Int, d: Float, k: Float): ColorMatrix? = if (k <= 0.001f || d <= 0.001f) null else fogCm(fog, d * k)

// ---- shapes ---------------------------------------------------------------------------------------

/** A soft round puff (smoke, clouds, glows) of [col] at [a] opacity. */
fun Gx.puff(c: Canvas, p: Paint, x: Float, y: Float, r: Float, col: Int, a: Float, core: Float = 0.35f) {
    if (r < 0.5f || a <= 0.003f) return
    p.reset(); p.isAntiAlias = true
    p.shader = RadialGradient(x, y, r, intArrayOf(withA(col, ink(a)), withA(col, ink(a * 0.7f)), withA(col, 0)), floatArrayOf(0f, core, 1f), Shader.TileMode.CLAMP)
    c.drawCircle(x, y, r, p); p.shader = null
}

/** A flame tongue [wd] wide and [ht] tall standing on ([x], [y]), flickering by [ph] (turns), hot inside. */
fun Gx.flame(c: Canvas, p: Paint, x: Float, y: Float, wd: Float, ht: Float, ph: Float, outer: Int = 0xFFFF5A1F.toInt(), inner: Int = 0xFFFFE27A.toInt(), a: Float = 1f) {
    if (ht < 1f || a <= 0.003f) return
    val sw = sin(TAU * ph) * wd * 0.35f; val sw2 = sin(TAU * (ph * 2f + 0.3f)) * wd * 0.2f
    fun tongue(k: Float, col: Int) {
        val w0 = wd * k * 0.5f; val h0 = ht * k
        val path = Path()
        path.moveTo(x - w0, y)
        path.cubicTo(x - w0 * 1.1f, y - h0 * 0.45f, x - w0 * 0.2f + sw2, y - h0 * 0.6f, x + sw, y - h0)
        path.cubicTo(x + w0 * 0.3f + sw2, y - h0 * 0.6f, x + w0 * 1.1f, y - h0 * 0.45f, x + w0, y)
        path.quadTo(x, y + w0 * 0.6f, x - w0, y)
        fill(p, withA(col, ink(a * A(col) / 255f))); c.drawPath(path, p)
    }
    tongue(1f, outer)
    tongue(0.55f, inner)
}

/** A lumpy rock outline of radius [r] at ([x], [y]) turned [rot] radians, shape [s]. */
fun Gx.rockPath(x: Float, y: Float, r: Float, rot: Float, s: Int, corners: Int = 7): Path {
    val path = Path()
    for (j in 0 until corners) {
        val a = rot + TAU * j / corners
        val rr = r * (0.7f + 0.3f * hash(s, j, 53))
        val px = x + cos(a) * rr; val py = y + sin(a) * rr
        if (j == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    return path
}

/** A shaded ball: a planet or moon of [col] lit from [lx], [ly] (−1..1, the light's side). */
fun Gx.ball(c: Canvas, p: Paint, x: Float, y: Float, r: Float, col: Int, lx: Float = -0.5f, ly: Float = -0.5f, dark: Float = 0.25f) {
    if (r < 0.5f) return
    p.reset(); p.isAntiAlias = true
    p.shader = RadialGradient(x + lx * r * 0.5f, y + ly * r * 0.5f, r * 1.5f, intArrayOf(tone(col, 1.25f), col, tone(col, dark)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
    c.drawCircle(x, y, r, p); p.shader = null
}

/** A simple car seen from the side, [s] long, bottom on [y], facing right ([dir] 1) or left (−1). */
fun Gx.car(c: Canvas, p: Paint, x: Float, y: Float, s: Float, col: Int, dir: Float, lights: Boolean = false) {
    if (s < 2f) return
    c.save(); c.scale(dir, 1f, x, y)
    val h = s * 0.28f
    fill(p, col); c.drawRoundRect(x - s / 2f, y - h - s * 0.06f, x + s / 2f, y - s * 0.08f, s * 0.07f, s * 0.07f, p)
    val cab = Path().apply { moveTo(x - s * 0.28f, y - h); lineTo(x - s * 0.16f, y - h - s * 0.2f); lineTo(x + s * 0.14f, y - h - s * 0.2f); lineTo(x + s * 0.28f, y - h); close() }
    c.drawPath(cab, p)
    fill(p, 0xCCBFE3FF.toInt()); c.drawRect(x - s * 0.14f, y - h - s * 0.16f, x - s * 0.01f, y - h - s * 0.01f, p); c.drawRect(x + s * 0.02f, y - h - s * 0.16f, x + s * 0.13f, y - h - s * 0.01f, p)
    fill(p, 0xFF1C1C20.toInt()); c.drawCircle(x - s * 0.3f, y - s * 0.08f, s * 0.09f, p); c.drawCircle(x + s * 0.3f, y - s * 0.08f, s * 0.09f, p)
    fill(p, 0xFF9A9AA2.toInt()); c.drawCircle(x - s * 0.3f, y - s * 0.08f, s * 0.04f, p); c.drawCircle(x + s * 0.3f, y - s * 0.08f, s * 0.04f, p)
    if (lights) {
        radGrad(p, x + s * 0.5f, y - h * 0.7f, s * 0.6f, intArrayOf(0x66FFF2B0, 0x00FFF2B0)); c.drawCircle(x + s * 0.5f, y - h * 0.7f, s * 0.6f, p); p.shader = null
        fill(p, 0xFFFF3B30.toInt()); c.drawCircle(x - s * 0.49f, y - h * 0.75f, s * 0.03f, p)
    }
    c.restore()
}

/** A round-topped tree (or a pine: [pine]) of height [ht] standing on ([x], [y]). */
fun Gx.tree(c: Canvas, p: Paint, x: Float, y: Float, ht: Float, leaf: Int, pine: Boolean = false, sway: Float = 0f) {
    if (ht < 2f) return
    fill(p, tone(0xFF6B4A2E.toInt(), 0.9f)); c.drawRect(x - ht * 0.04f, y - ht * 0.4f, x + ht * 0.04f, y, p)
    fill(p, leaf)
    if (pine) {
        for (k in 0 until 3) {
            val yb = y - ht * (0.2f + k * 0.25f); val wd = ht * (0.36f - k * 0.08f)
            val tip = x + sway * (k + 1) * 0.3f
            c.drawPath(Path().apply { moveTo(x - wd, yb); lineTo(tip, yb - ht * 0.42f); lineTo(x + wd, yb); close() }, p)
        }
    } else {
        val r = ht * 0.3f
        c.drawCircle(x + sway, y - ht * 0.62f, r, p)
        c.drawCircle(x - r * 0.6f + sway * 0.7f, y - ht * 0.5f, r * 0.75f, p)
        c.drawCircle(x + r * 0.6f + sway * 0.7f, y - ht * 0.52f, r * 0.7f, p)
    }
}

/** A few stars that twinkle over [r] ([count] of them, fixed places). */
fun Gx.starsIn(c: Canvas, p: Paint, r: RectF, count: Int, size: Float, col: Int = -1, twinkle: Boolean = true, s: Int = 0) {
    for (k in 0 until count) {
        val x = r.left + r.width() * hash(k, 1, 300 + s); val y = r.top + r.height() * hash(k, 2, 300 + s)
        val tw = if (twinkle) 0.55f + 0.45f * sin(TAU * ((1 + k % 3) * t + hash(k, 3, 300 + s))) else 1f
        fill(p, withA(col, ink(tw * (0.4f + 0.6f * hash(k, 4, 300 + s)))))
        c.drawCircle(x, y, size * (0.4f + 0.8f * hash(k, 5, 300 + s)), p)
    }
}

/** A vertical sky gradient over [r]: [top] to [bottom]. */
fun Gx.sky(c: Canvas, p: Paint, r: RectF, top: Int, bottom: Int, mid: Int? = null) {
    val pass = SceneReach.skyPass.get()
    if (pass == SceneReach.NO_SKY) return
    if (mid != null) linGrad(p, 0f, r.top, 0f, r.bottom, intArrayOf(top, mid, bottom), floatArrayOf(0f, 0.55f, 1f))
    else linGrad(p, 0f, r.top, 0f, r.bottom, intArrayOf(top, bottom))
    // once across all the camera sees, in the same colours as in the frame
    val wide = ctx.view?.takeIf { pass == SceneReach.WIDE_SKY }
    c.drawRect(if (wide == null) r else RectF(wide).apply { union(r) }, p); p.shader = null
}

/** The shorter side of the frame. */
val Gx.fmin: Float get() = min(frame.width(), frame.height())
