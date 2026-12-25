package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Border effects, part A: vignettes and shades. Everything is canvas drawing (gradients, paths,
 * layers with color filters and masks), all hardware-canvas safe. Each kernel draws the element
 * first, then the effect over it.
 */

private fun vaPow(a: Float, b: Float): Float = Math.pow(a.toDouble(), b.toDouble()).toFloat()

private fun GenReg.vaRound(def: Float = 0.3f): ParamSpec = f("round", "Roundness", 0f, 1f, def, TrackHint.WIDTH)

private fun GenReg.vaPos(): Array<ParamSpec> =
    arrayOf(f("posx", "Center X", -1f, 1f, 0f, TrackHint.WIDTH), f("posy", "Center Y", -1f, 1f, 0f, TrackHint.WIDTH))

/** The middle of the effect: the frame's, moved by "Center X" / "Center Y". */
private fun Gx.vaCx() = frame.centerX() + p("posx") * frame.width() / 2f
private fun Gx.vaCy() = frame.centerY() + p("posy") * frame.height() / 2f

/** Colors and stops (normalized to 0..1) of a ramp; [reach] is the radius the 1.0 stop stands for. */
private class VaRamp(val cols: IntArray, val stops: FloatArray, val reach: Float)

/** Alpha of [color] from [aIn] (at the center / start) to [aOut] at [to]; clear of change until [from]. [curve] > 0 = power curve, else smooth. */
private fun Gx.vaRamp(color: Int, aIn: Float, aOut: Float, from: Float, to: Float, steps: Int = 8, curve: Float = 0f): VaRamp {
    val f0 = max(from, 0f)
    val t0 = max(to, f0 + 0.004f)
    val cols = IntArray(steps + 2)
    val st = FloatArray(steps + 2)
    cols[0] = fade(color, aIn); st[0] = 0f
    for (k in 0..steps) {
        val s = k / steps.toFloat()
        val e = if (curve > 0f) 1f - vaPow(1f - s, curve) else s * s * (3f - 2f * s)
        cols[k + 1] = fade(color, lerp(aIn, aOut, e))
        st[k + 1] = (f0 + (t0 - f0) * s) / t0
    }
    return VaRamp(cols, st, t0)
}

/** Fills the frame with an elliptical radial gradient around ([cx0], [cy0]), radii [rx], [ry] (px). */
private fun Gx.vaRadial(c: Canvas, p: Paint, cx0: Float, cy0: Float, rx: Float, ry: Float, r: VaRamp, mode: BlendMode? = null) {
    val g = RadialGradient(0f, 0f, 1f, r.cols, r.stops, Shader.TileMode.CLAMP)
    val m = Matrix()
    m.setScale(max(rx * r.reach, 0.5f), max(ry * r.reach, 0.5f))
    m.postTranslate(cx0, cy0)
    g.setLocalMatrix(m)
    p.reset(); p.isAntiAlias = true; p.shader = g
    if (mode != null) p.blendMode = mode
    c.drawRect(frame, p)
    p.shader = null
}

/** A light of radius [rad] around ([x], [y]), drawn as far as it reaches. */
private fun Gx.vaGlowSpot(c: Canvas, p: Paint, x: Float, y: Float, rad: Float, r: VaRamp) {
    val g = RadialGradient(x, y, max(rad * r.reach, 0.5f), r.cols, r.stops, Shader.TileMode.CLAMP)
    p.reset(); p.isAntiAlias = true; p.shader = g
    c.drawCircle(x, y, max(rad * r.reach, 0.5f), p)
    p.shader = null
}

/** Radii (px) of the vignette ellipse: 1.0 reaches the middle of each edge; roundness 1 = a circle. */
private fun Gx.vaRX(round: Float): Float { val hw = frame.width() / 2f; val hh = frame.height() / 2f; return lerp(hw, max(hw, hh), round) }
private fun Gx.vaRY(round: Float): Float { val hw = frame.width() / 2f; val hh = frame.height() / 2f; return lerp(hh, max(hw, hh), round) }

/** A vignette: [color] at [alpha] growing from [inner] to [outer] (normalized radius, 1 = edge middle). */
private fun Gx.vaVig(
    c: Canvas, p: Paint, color: Int, alpha: Float, inner: Float, outer: Float, round: Float,
    cx0: Float = vaCx(), cy0: Float = vaCy(), mode: BlendMode? = null,
) {
    vaRadial(c, p, cx0, cy0, vaRX(round), vaRY(round), vaRamp(color, 0f, alpha, inner, outer), mode)
}

/** A linear shade over [rect]: alpha [a0] at ([x0], [y0]) fading to 0 at ([x1], [y1]) along a power curve. */
private fun Gx.vaLinear(c: Canvas, p: Paint, rect: RectF, color: Int, x0: Float, y0: Float, x1: Float, y1: Float, a0: Float, curve: Float) {
    val steps = 10
    val cols = IntArray(steps + 1) { k -> fade(color, a0 * vaPow(1f - k / steps.toFloat(), curve)) }
    val st = FloatArray(steps + 1) { it / steps.toFloat() }
    p.reset(); p.isAntiAlias = true
    p.shader = LinearGradient(x0, y0, x1, y1, cols, st, Shader.TileMode.CLAMP)
    c.drawRect(rect, p)
    p.shader = null
}

/** Draws [block] into a layer of the frame, then keeps it only where the radial mask (0 in the middle, [aOut] outside) lets it. */
private fun Gx.vaMasked(c: Canvas, p: Paint, inner: Float, outer: Float, aOut: Float, round: Float, block: () -> Unit) {
    val s = c.saveLayer(frame, null)
    block()
    vaRadial(c, p, vaCx(), vaCy(), vaRX(round), vaRY(round), vaRamp(-1, 0f, aOut, inner, outer), BlendMode.DST_IN)
    c.restoreToCount(s)
}

/** Like [vaMasked], but clear in a straight band through the middle (across, or [upright]). */
private fun Gx.vaBandMasked(c: Canvas, p: Paint, inner: Float, outer: Float, upright: Boolean, block: () -> Unit) {
    val s = c.saveLayer(frame, null)
    block()
    val half = if (upright) frame.width() / 2f else frame.height() / 2f
    val mid = if (upright) vaCx() else vaCy()
    val r = vaRamp(-1, 0f, 1f, inner, outer)
    // from the middle of the band outward, the same to both sides
    val n = r.cols.size
    val cols = IntArray(2 * n) { if (it < n) r.cols[n - 1 - it] else r.cols[it - n] }
    val st = FloatArray(2 * n) { if (it < n) 0.5f - 0.5f * r.stops[n - 1 - it] else 0.5f + 0.5f * r.stops[it - n] }
    val reach = half * r.reach
    p.reset(); p.isAntiAlias = true; p.blendMode = BlendMode.DST_IN
    p.shader = if (upright) LinearGradient(mid - reach, 0f, mid + reach, 0f, cols, st, Shader.TileMode.CLAMP)
    else LinearGradient(0f, mid - reach, 0f, mid + reach, cols, st, Shader.TileMode.CLAMP)
    c.drawRect(frame, p)
    p.reset()
    c.restoreToCount(s)
}

/** The frame dimmed to [amount] of [color] but for [spots] round lights at [at] (x, y), clear up to [from] of [rad]. */
private fun Gx.vaLights(c: Canvas, p: Paint, color: Int, amount: Float, rad: Float, from: Float, spots: Int, at: (Int) -> android.graphics.PointF) {
    val s = c.saveLayer(frame, null)
    fill(p, fade(color, amount)); c.drawRect(frame, p)
    val hole = vaRamp(-1, 1f, 0f, from, 1f)
    for (k in 0 until spots) { val q = at(k); vaRadial(c, p, q.x, q.y, rad, rad, hole, BlendMode.DST_OUT) }
    c.restoreToCount(s)
}

/** The element drawn at [taps] offsets on a spiral of radius [rad]: a cheap blur. */
private fun Gx.vaBlurCopies(c: Canvas, rad: Float, taps: Int) {
    val q = Paint()
    ctx.layer.draw(c, 0f, 0f, null)
    for (k in 1..taps) {
        val a = k * 2.39996f
        val r = rad * sqrt(k.toFloat() / taps)
        q.alpha = (255f / (k + 1)).toInt().coerceIn(1, 255)
        ctx.layer.draw(c, r * cos(a), r * sin(a), q)
    }
}

private fun Gx.vaPaintFilter(m: ColorMatrix): Paint = Paint().apply { colorFilter = ColorMatrixColorFilter(m) }

fun GenReg.borderFxA() {
    bfx(
        "VIG_SOFT", "Smooth darkening toward the edges. Strength, the size of the clear middle and Roundness (0 follows the frame, 1 is a circle).",
        listOf(amount("Strength", 0.7f), size("Clear size", 0.5f), vaRound(0.3f), *vaPos()),
        draw { c, p ->
            drawElement(c, null, 0f)
            vaVig(c, p, col("main"), p("amount"), 0.1f + 0.7f * p("size"), 1.25f, p("round"))
            true
        },
    )

    bfx(
        "VIG_HARD", "A dark ring with a quick falloff close to the edge, almost a mask. Opening sets the size of the view, Soft edge the falloff.",
        listOf(amount("Strength", 0.95f), size("Opening", 0.5f), soft(0.15f), vaRound(0.4f), *vaPos()),
        draw { c, p ->
            drawElement(c, null, 0f)
            val inner = 0.45f + 0.5f * p("size")
            vaVig(c, p, col("main"), p("amount"), inner, inner + 0.02f + 0.3f * p("soft"), p("round"))
            true
        },
    )

    bfx(
        "VIG_SPOTLIGHT", "A round pool of light with everything around it dimmed. The light drifts slowly (Drift) once per loop.",
        listOf(
            amount("Dimming", 0.8f), size("Light size", 0.5f), soft(0.5f),
            f("drift", "Drift", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Speed", 0, 6, 1),
            ch("path", "Drift path", 0, "Circle", "Side to side", "Up and down", "Figure eight"),
            n("lights", "Lights", 1, 3, 1, TrackHint.PLAIN),
            f("oval", "Oval", 0.4f, 2.5f, 1f, TrackHint.WIDTH), ang("angle", "Oval angle", 0f), *vaPos(),
        ),
        draw { c, p ->
            drawElement(c, null, 0f)
            val fw = frame.width(); val fh = frame.height()
            val path = i("path")
            fun dx(ph: Float) = if (path == 2) 0f else p("drift") * 0.18f * fw * osc(sp, ph)
            fun dy(ph: Float) = when (path) {
                1 -> 0f
                3 -> p("drift") * 0.18f * fh * osc(2 * sp, 2f * ph)
                else -> p("drift") * 0.18f * fh * osc(sp, 0.25f + ph)
            }
            val rad0 = (0.15f + 0.6f * p("size")) * max(fw, fh)
            val lights = i("lights")
            val from = (1f - p("soft")) * 0.8f
            fun at(k: Int): android.graphics.PointF {
                val ph = k / lights.toFloat()
                // several lights stand apart around the middle
                val apart = if (lights > 1) 0.24f else 0f
                return android.graphics.PointF(
                    vaCx() + apart * fw * cos(TAU * ph) + dx(ph),
                    vaCy() + apart * fh * sin(TAU * ph) + dy(ph),
                )
            }
            val oval = p("oval")
            /** [block] with the light at [q] stretched and turned about its middle. */
            fun shaped(q: android.graphics.PointF, block: () -> Unit) {
                if (oval == 1f) { block(); return }
                val s = c.save()
                c.rotate(p("angle"), q.x, q.y); c.scale(oval, 1f, q.x, q.y)
                block()
                c.restoreToCount(s)
            }
            if (lights <= 1) {
                val q = at(0)
                if (oval == 1f) vaRadial(c, p, q.x, q.y, rad0, rad0, vaRamp(col("main"), 0f, p("amount"), from, 1f))
                else {
                    // (the same pool as an ellipse, turned; the dark still fills the frame)
                    val g = RadialGradient(0f, 0f, 1f, vaRamp(col("main"), 0f, p("amount"), from, 1f).cols, vaRamp(col("main"), 0f, p("amount"), from, 1f).stops, Shader.TileMode.CLAMP)
                    val mx = Matrix(); mx.setScale(rad0 * oval, rad0); mx.postRotate(p("angle")); mx.postTranslate(q.x, q.y)
                    g.setLocalMatrix(mx)
                    p.reset(); p.isAntiAlias = true; p.shader = g
                    c.drawRect(frame, p)
                    p.shader = null
                }
            } else {
                val layer = c.saveLayer(frame, null)
                fill(p, fade(col("main"), p("amount"))); c.drawRect(frame, p)
                val hole = vaRamp(-1, 1f, 0f, from, 1f)
                for (k in 0 until lights) {
                    val q = at(k)
                    val g = RadialGradient(0f, 0f, 1f, hole.cols, hole.stops, Shader.TileMode.CLAMP)
                    val mx = Matrix(); mx.setScale(rad0 * oval, rad0); if (oval != 1f) mx.postRotate(p("angle")); mx.postTranslate(q.x, q.y)
                    g.setLocalMatrix(mx)
                    p.reset(); p.isAntiAlias = true; p.shader = g; p.blendMode = BlendMode.DST_OUT
                    c.drawRect(frame, p)
                }
                p.reset()
                c.restoreToCount(layer)
            }
            // a little light inside the pool
            for (k in 0 until lights) {
                val q = at(k)
                val glow = vaRamp(-1, 0.16f * p("amount"), 0f, 0f, 0.9f)
                if (oval == 1f) vaRadial(c, p, q.x, q.y, rad0, rad0, glow, BlendMode.SRC_OVER)
                else {
                    c.save(); c.clipRect(frame)
                    shaped(q) { vaGlowSpot(c, p, q.x, q.y, rad0, glow) }
                    c.restore()
                }
            }
            true
        },
    )

    bfx(
        "VIG_SQUARE", "Darkening that follows the rounded rectangle of the frame, equally strong on all four sides.",
        listOf(
            amount("Strength", 0.7f), size("Width", 0.3f), f("curve", "Falloff", 0.5f, 3f, 1.5f),
            f("round", "Corners", 0f, 1f, 0.3f, TrackHint.WIDTH),
            f("tint", "Accent inside", 0f, 1f, 0f, TrackHint.WIDTH),
        ),
        draw { c, p ->
            drawElement(c, null, 0f)
            val fw = frame.width(); val fh = frame.height()
            val minD = min(fw, fh)
            val depth = (0.04f + 0.46f * p("size")) * minD
            val rr = p("round") * 0.3f * minD
            val a = p("amount"); val color = col("main")
            if (rr > 1f) {
                val corner = Path().apply { addRect(frame, Path.Direction.CW) }
                corner.op(Path().apply { addRoundRect(frame, rr, rr, Path.Direction.CW) }, Path.Op.DIFFERENCE)
                fill(p, fade(color, a)); c.drawPath(corner, p)
            }
            val steps = 28
            val step = depth / steps
            val rc = RectF()
            for (k in 0 until steps) {
                val s = (k + 0.5f) / steps
                val inset = step * (k + 0.5f)
                rc.set(frame.left + inset, frame.top + inset, frame.right - inset, frame.bottom - inset)
                if (rc.width() <= 1f || rc.height() <= 1f) break
                val rad1 = max(0f, rr - inset)
                val tint = p("tint")
                val band = if (tint <= 0f) color else mix(color, col("accent"), min(1f, s * 2f * tint))
                stroke(p, fade(band, a * vaPow(1f - s, p("curve"))), step * 1.08f)
                c.drawRoundRect(rc, rad1, rad1, p)
            }
            true
        },
    )

    bfx(
        "VIG_COLOR", "Edges tinted with the main color, fading to the accent color in the corners.",
        listOf(
            amount("Strength", 0.75f), size("Clear size", 0.45f), vaRound(0.3f),
            f("corner", "Corner color", 0f, 1f, 0.8f, TrackHint.WIDTH), *vaPos(),
        ),
        draw { c, p ->
            drawElement(c, null, 0f)
            val inner = 0.1f + 0.65f * p("size")
            vaVig(c, p, col("main"), p("amount"), inner, 1.15f, p("round"))
            vaVig(c, p, col("accent"), p("amount") * p("corner"), inner + 0.45f, 1.5f, p("round"))
            true
        },
    )

    bfx(
        "VIG_DREAMY", "Edges wash out into a soft white haze and the whole picture gets a gentle focus glow.",
        listOf(amount("Haze", 0.7f), size("Clear size", 0.45f), vaRound(0.4f), f("glow", "Soft glow", 0f, 1f, 0.5f, TrackHint.SOFTNESS), *vaPos()),
        draw { c, p ->
            drawElement(c, null, 0f)
            val glow = p("glow")
            if (glow > 0.01f) {
                val lp = Paint().apply { blendMode = BlendMode.SCREEN; alpha = (255f * glow * 0.8f).toInt().coerceIn(0, 255) }
                val s = c.saveLayer(frame, lp)
                vaBlurCopies(c, (0.008f + 0.02f * glow) * u, 8)
                c.restoreToCount(s)
            }
            val inner = 0.1f + 0.65f * p("size")
            vaVig(c, p, col("main"), p("amount") * 0.9f, inner, 1.2f, p("round"))
            vaVig(c, p, col("accent"), p("amount") * 0.6f, inner + 0.4f, 1.5f, p("round"))
            true
        },
    )

    bfx(
        "VIG_EDGE_BLUR", "The picture blurs progressively toward the edge, like a tilt-shift ring. Sharp middle sets the clear area.",
        listOf(amount("Blur amount", 0.6f), size("Sharp middle", 0.45f), vaRound(0.3f), ch("area", "Sharp area", 0, "Oval", "Band across", "Upright band"), *vaPos()),
        draw { c, p ->
            drawElement(c, null, 0f)
            val rad0 = (0.004f + 0.05f * p("amount")) * u
            val inner = 0.2f + 0.6f * p("size")
            val area = i("area")
            if (area == 0) vaMasked(c, p, inner, 1.15f, 1f, p("round")) { vaBlurCopies(c, rad0, 12) }
            else vaBandMasked(c, p, inner * 0.8f, 1f, area == 2) { vaBlurCopies(c, rad0, 12) }
            true
        },
    )

    bfx(
        "VIG_TUNNEL", "Tunnel vision: a strong dark ring (main, bluish toward the opening in accent) whose inner edge wobbles.",
        listOf(
            amount("Strength", 0.9f), size("Opening", 0.45f), soft(0.4f),
            f("wobble", "Wobble", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Speed", 0, 6, 1),
            n("lobes", "Wobble lobes", 1, 8, 3, TrackHint.PLAIN), *vaPos(),
        ),
        draw { c, p ->
            drawElement(c, null, 0f)
            val hw = frame.width() / 2f; val hh = frame.height() / 2f
            val cx0 = vaCx(); val cy0 = vaCy()
            val lobes = i("lobes")
            val layers = 6
            val base = 0.3f + 0.75f * p("size")
            val softA = 0.1f + 0.6f * p("soft")
            val wob = p("wobble") * 0.07f
            val each = 1f - vaPow(1f - p("amount").coerceIn(0f, 0.99f), 1f / layers)
            val c1 = col("main"); val c2 = col("accent")
            val path = Path(); path.fillType = Path.FillType.EVEN_ODD
            val seg = 72
            val save = c.save(); c.clipRect(frame)
            for (k in 0 until layers) {
                val hk = base * (1f + softA * (0.5f - k / (layers - 1f)))
                path.reset(); path.addRect(frame, Path.Direction.CW)
                for (q in 0 until seg) {
                    val th = TAU * q / seg
                    val rr = hk * (1f + wob * (sin(lobes * th + TAU * sp * t + k * 0.3f) + 0.6f * sin((lobes + 2) * th - TAU * 2f * sp * t)))
                    val x = cx0 + hw * 1.1f * rr * cos(th); val y = cy0 + hh * 1.1f * rr * sin(th)
                    if (q == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                fill(p, fade(mix(c1, c2, k / (layers - 1f)), each))
                c.drawPath(path, p)
            }
            c.restoreToCount(save)
            true
        },
    )

    bfx(
        "VIG_IRIS", "A hard circular iris like an old cartoon ending. Breathing makes the opening grow and shrink once per loop.",
        listOf(
            amount("Opacity", 1f), size("Opening", 0.4f), f("breathe", "Breathing", 0f, 1f, 0.2f, TrackHint.WIDTH),
            f("edge", "Edge softness", 0f, 1f, 0.03f, TrackHint.SOFTNESS), speed("Speed", 0, 6, 1),
            ch("shape", "Shape", 0, *IRIS_SHAPES.toTypedArray()),
            ang("angle", "Turn", 0f), *vaPos(),
        ),
        draw { c, p ->
            drawElement(c, null, 0f)
            val hyp = sqrt(frame.width() * frame.width() + frame.height() * frame.height()) / 2f
            val r0 = (0.04f + 0.96f * p("size")) * hyp * (1f + p("breathe") * 0.3f * osc(sp))
            val shape = i("shape")
            if (r0 > 1f && shape > 0) {
                // the soft edge as a few see-through covers with ever smaller openings
                val layers = if (p("edge") < 0.01f) 1 else 8
                val each = if (layers == 1) p("amount") else 1f - vaPow(1f - p("amount").coerceIn(0f, 0.999f), 1f / layers)
                val hole = Path()
                for (k in 0 until layers) {
                    irisHole(hole, shape, vaCx(), vaCy(), r0 * (1f - 0.3f * p("edge") * k / layers))
                    if (p("angle") != 0f) hole.transform(Matrix().apply { setRotate(p("angle"), vaCx(), vaCy()) })
                    val cover = Path().apply { addRect(frame, Path.Direction.CW) }
                    cover.op(hole, Path.Op.DIFFERENCE)
                    fill(p, fade(col("main"), each)); c.drawPath(cover, p)
                }
            } else if (r0 > 1f) {
                vaRadial(c, p, vaCx(), vaCy(), r0, r0, vaRamp(col("main"), 0f, p("amount"), 1f - 0.004f - 0.3f * p("edge"), 1f, 4))
            } else {
                fill(p, fade(col("main"), p("amount"))); c.drawRect(frame, p)
            }
            true
        },
    )

    bfx(
        "VIG_KEYHOLE", "A black screen with a keyhole-shaped opening. It can breathe slightly.",
        listOf(
            amount("Opacity", 1f), size("Size", 0.45f), f("breathe", "Breathing", 0f, 1f, 0.3f, TrackHint.WIDTH), speed("Speed", 0, 6, 1),
            ang("angle", "Turn", 0f), *vaPos(),
        ),
        draw { c, p ->
            drawElement(c, null, 0f)
            val minD = min(frame.width(), frame.height())
            val s = (0.08f + 0.32f * p("size")) * minD * (1f + 0.12f * p("breathe") * osc(sp))
            val cx0 = vaCx(); val cy0 = vaCy()
            val r = s * 0.55f
            val ccy = cy0 - s * 0.5f
            val hole = Path().apply { addCircle(cx0, ccy, r, Path.Direction.CW) }
            val trap = Path().apply {
                moveTo(cx0 - r * 0.5f, ccy + r * 0.4f); lineTo(cx0 + r * 0.5f, ccy + r * 0.4f)
                lineTo(cx0 + r, cy0 + s * 1.15f); lineTo(cx0 - r, cy0 + s * 1.15f); close()
            }
            hole.op(trap, Path.Op.UNION)
            if (p("angle") != 0f) hole.transform(Matrix().apply { setRotate(p("angle"), cx0, cy0) })
            val cover = Path().apply { addRect(frame, Path.Direction.CW) }
            cover.op(hole, Path.Op.DIFFERENCE)
            fill(p, fade(col("main"), p("amount"))); c.drawPath(cover, p)
            true
        },
    )

    bfx(
        "VIG_CORNERS", "Only the four corners darken, each with its own radial shade.",
        listOf(
            amount("Strength", 0.8f), size("Corner size", 0.4f), f("balance", "Round to square", 0f, 1f, 0f, TrackHint.WIDTH),
            ch("corners", "Corners", 0, *CORNER_SETS.toTypedArray()), b("two", "Accent on every other", false),
        ),
        draw { c, p ->
            drawElement(c, null, 0f)
            val rr = (0.15f + 0.8f * p("size")) * min(frame.width(), frame.height())
            val ramp = vaRamp(col("main"), p("amount"), 0f, 0f, 1f, 10)
            val ry = rr * (1f + 0.5f * p("balance"))
            val other = if (p("two") >= 0.5f) vaRamp(col("accent"), p("amount"), 0f, 0f, 1f, 10) else ramp
            val set = i("corners")
            if (cornerOn(set, 0)) vaRadial(c, p, frame.left, frame.top, rr, ry, ramp)
            if (cornerOn(set, 1)) vaRadial(c, p, frame.right, frame.top, rr, ry, other)
            if (cornerOn(set, 2)) vaRadial(c, p, frame.right, frame.bottom, rr, ry, ramp)
            if (cornerOn(set, 3)) vaRadial(c, p, frame.left, frame.bottom, rr, ry, other)
            true
        },
    )

    bfx(
        "VIG_CINEMA", "A shade from the top and bottom like a movie still, with optional black bars.",
        listOf(amount("Strength", 0.8f), size("Shade height", 0.35f), f("bars", "Black bars", 0f, 0.3f, 0.04f, TrackHint.WIDTH), f("curve", "Falloff", 0.5f, 3f, 1.8f), ch("which", "Edges", 0, "Top and bottom", "Top", "Bottom")),
        draw { c, p ->
            drawElement(c, null, 0f)
            val fh = frame.height()
            val bar = p("bars") * fh
            val hh = (0.05f + 0.45f * p("size")) * fh
            val color = col("main"); val a = p("amount")
            val top = RectF(frame.left, frame.top + bar, frame.right, frame.top + bar + hh)
            val bot = RectF(frame.left, frame.bottom - bar - hh, frame.right, frame.bottom - bar)
            val which = i("which")
            if (which != 2) vaLinear(c, p, top, color, 0f, top.top, 0f, top.bottom, a, p("curve"))
            if (which != 1) vaLinear(c, p, bot, color, 0f, bot.bottom, 0f, bot.top, a, p("curve"))
            if (bar > 0.5f) {
                fill(p, fade(color, 1f))
                if (which != 2) c.drawRect(frame.left, frame.top, frame.right, frame.top + bar, p)
                if (which != 1) c.drawRect(frame.left, frame.bottom - bar, frame.right, frame.bottom, p)
            }
            true
        },
    )

    bfx(
        "VIG_SIDES", "A shade from the left and right sides only. Balance shifts the strength to one side.",
        listOf(
            amount("Strength", 0.8f), size("Shade width", 0.3f), f("curve", "Falloff", 0.5f, 3f, 1.5f),
            f("bias", "Balance", -1f, 1f, 0f, TrackHint.WIDTH), b("two", "Accent on the right", false),
        ),
        draw { c, p ->
            drawElement(c, null, 0f)
            val ww = (0.05f + 0.5f * p("size")) * frame.width()
            val color = col("main"); val a = p("amount"); val bias = p("bias")
            val l = RectF(frame.left, frame.top, frame.left + ww, frame.bottom)
            val r = RectF(frame.right - ww, frame.top, frame.right, frame.bottom)
            vaLinear(c, p, l, color, l.left, 0f, l.right, 0f, a * (1f - max(0f, bias)), p("curve"))
            vaLinear(c, p, r, if (p("two") >= 0.5f) col("accent") else color, r.right, 0f, r.left, 0f, a * (1f + min(0f, bias)), p("curve"))
            true
        },
    )

    bfx(
        "VIG_BREATH", "A vignette that breathes: the dark ring closes in and relaxes again, seamless per loop.",
        listOf(
            amount("Strength", 0.7f), size("Clear size", 0.5f), vaRound(0.3f),
            f("depth", "Breath depth", 0f, 1f, 0.5f, TrackHint.WIDTH), speed("Speed", 0, 6, 1), *vaPos(),
        ),
        draw { c, p ->
            drawElement(c, null, 0f)
            val br = pulse(sp)
            val inner = max(0.03f, 0.1f + 0.7f * p("size") - p("depth") * 0.4f * br)
            val a = p("amount") * (1f - 0.35f * p("depth") + 0.35f * p("depth") * br)
            vaVig(c, p, col("main"), a, inner, 1.25f, p("round"))
            true
        },
    )

    bfx(
        "VIG_CANDLE", "A warm flickering vignette: a dark surround with a candle glow whose light dances at the edges.",
        listOf(
            amount("Darkness", 0.8f), size("Light size", 0.5f), f("warm", "Warm glow", 0f, 1f, 0.6f, TrackHint.WIDTH),
            speed("Flicker speed", 1, 6, 2), seed(), *vaPos(),
        ),
        draw { c, p ->
            drawElement(c, null, 0f)
            val fw = frame.width(); val fh = frame.height()
            val k = max(1, sp)
            val fl = 1f + 0.12f * tnoise(k, 0.3f + 0.01f * seed)
            val cx0 = vaCx() + 0.03f * fw * tnoise(k, 0.1f)
            val cy0 = vaCy() + 0.08f * fh + 0.03f * fh * tnoise(k, 0.5f)
            val inner = (0.1f + 0.55f * p("size")) * fl
            vaVig(c, p, col("accent"), p("amount"), inner, 1.3f, 0.5f, cx0, cy0)
            val warm = p("warm")
            val rad0 = (0.25f + 0.6f * p("size")) * max(fw, fh)
            vaRadial(c, p, cx0, cy0, rad0, rad0, vaRamp(col("main"), 0.5f * warm * fl, 0f, 0f, 1f), BlendMode.SCREEN)
            // light dancing along the edges
            val ed = (0.55f + 0.1f * tnoise(k, 0.7f)) * fl
            vaVig(c, p, col("main"), 0.3f * warm * (0.8f + 0.4f * tnoise(k, 0.9f)), ed, 1.3f, 0.5f, cx0, cy0, BlendMode.SCREEN)
            true
        },
    )

    bfx(
        "VIG_SEPIA", "Aged photo edge: the picture turns sepia toward the border and a brown burn creeps in from the edges.",
        listOf(amount("Sepia", 0.85f), size("Clear size", 0.4f), vaRound(0.3f), f("burn", "Edge burn", 0f, 1f, 0.6f, TrackHint.WIDTH), *vaPos()),
        draw { c, p ->
            drawElement(c, null, 0f)
            val inner = 0.1f + 0.6f * p("size")
            val sepia = ColorMatrix(
                floatArrayOf(
                    0.393f, 0.769f, 0.189f, 0f, 0f,
                    0.349f, 0.686f, 0.168f, 0f, 0f,
                    0.272f, 0.534f, 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            val fp = vaPaintFilter(sepia)
            vaMasked(c, p, inner * 0.5f, 1.1f, p("amount"), p("round")) { ctx.layer.draw(c, 0f, 0f, fp) }
            vaVig(c, p, col("main"), 0.75f * p("burn"), inner + 0.15f, 1.2f, p("round"))
            vaVig(c, p, col("accent"), 0.8f * p("burn"), inner + 0.45f, 1.45f, p("round"))
            true
        },
    )

    bfx(
        "VIG_DESAT", "Colors drain to gray toward the edges without any darkening. The main color tints the gray.",
        listOf(amount("Gray amount", 0.9f), size("Color size", 0.4f), vaRound(0.3f), soft(0.5f), *vaPos()),
        draw { c, p ->
            drawElement(c, null, 0f)
            val tint = col("main")
            val l = max(lum(tint), 0.02f)
            val cm = ColorMatrix(); cm.setSaturation(0f)
            cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        (rf(tint) / l).coerceIn(0f, 2f), 0f, 0f, 0f, 0f,
                        0f, (gf(tint) / l).coerceIn(0f, 2f), 0f, 0f, 0f,
                        0f, 0f, (bf(tint) / l).coerceIn(0f, 2f), 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
            val fp = vaPaintFilter(cm)
            val inner = 0.1f + 0.65f * p("size")
            vaMasked(c, p, inner, inner + 0.15f + 0.8f * p("soft"), p("amount"), p("round")) { ctx.layer.draw(c, 0f, 0f, fp) }
            true
        },
    )

    bfx(
        "VIG_FROST", "Icy frost creeping in from the edges with a noisy, ragged boundary; it slowly grows and recedes.",
        listOf(
            amount("Frost", 0.85f), size("Depth", 0.4f), f("rough", "Ragged", 0f, 1f, 0.6f, TrackHint.WIDTH),
            speed("Creep speed", 0, 4, 1), seed(), ch("where", "Sides", 0, *BORDER_WHERE.toTypedArray()),
        ),
        draw { c, p ->
            drawElement(c, null, 0f)
            val fw = frame.width(); val fh = frame.height()
            val minD = min(fw, fh)
            if (minD < 8f) return@draw true
            val depth0 = (0.04f + 0.3f * p("size")) * minD * (1f + 0.1f * osc(sp))
            val rough = p("rough"); val a = p("amount")
            val sx = floatArrayOf(frame.left, frame.right, frame.right, frame.left)
            val sy = floatArrayOf(frame.top, frame.top, frame.bottom, frame.bottom)
            val ddx = floatArrayOf(1f, 0f, -1f, 0f)
            val ddy = floatArrayOf(0f, 1f, 0f, -1f)
            val len = floatArrayOf(fw, fh, fw, fh)
            val nx = floatArrayOf(0f, -1f, 0f, 1f)
            val ny = floatArrayOf(1f, 0f, -1f, 0f)
            val layerA = floatArrayOf(0.32f, 0.4f, 0.5f, 0.6f)
            val path = Path()
            val poly = Path()
            var acc = 0f
            val save = c.save()
            if (i("where") > 0) c.clipPath(sidesPath(frame, i("where")))
            for (k in 0 until 4) {
                val dk = depth0 * (1f - 0.24f * k)
                poly.reset()
                acc = 0f
                var first = true
                for (e in 0 until 4) {
                    val pe = (e + 3) % 4
                    val m = ((len[e] / (u * 0.01f)).toInt()).coerceIn(8, 90)
                    for (j in 0 until m) {
                        val q = j / m.toFloat()
                        val s = acc + len[e] * q
                        val nz = fbm(s / (u * 0.18f), k * 5.7f + 1f)
                        var d = dk * ((1f - rough) * 0.7f + rough * (0.15f + 1.15f * nz)) + dk * 0.2f * rough * hash(e * 131 + j, k)
                        d = d.coerceIn(0f, minD * 0.45f)
                        var px = sx[e] + ddx[e] * len[e] * q + nx[e] * d
                        var py = sy[e] + ddy[e] * len[e] * q + ny[e] * d
                        if (j == 0) { px += nx[pe] * d; py += ny[pe] * d }
                        if (first) { poly.moveTo(px, py); first = false } else poly.lineTo(px, py)
                    }
                    acc += len[e]
                }
                poly.close()
                path.reset(); path.addRect(frame, Path.Direction.CW)
                path.op(poly, Path.Op.DIFFERENCE)
                val color = if (k < 2) mix(col("accent"), col("main"), k * 0.5f) else col("main")
                fill(p, fade(color, a * layerA[k]))
                c.drawPath(path, p)
            }
            c.restoreToCount(save)
            true
        },
    )

    bfx(
        "VIG_GRAIN", "A vignette made of dithered grain dots instead of a smooth gradient; the grain can shimmer.",
        listOf(
            amount("Strength", 0.9f), size("Clear size", 0.45f), vaRound(0.3f),
            f("grain", "Grain size", 0f, 1f, 0.4f, TrackHint.WIDTH), speed("Shimmer", 0, 4, 1), seed(),
            ch("shape", "Grain shape", 0, "Squares", "Dots", "Dashes", "Crosses"),
            f("tint", "Accent grains", 0f, 1f, 0f, TrackHint.WIDTH), *vaPos(),
        ),
        draw { c, p ->
            drawElement(c, null, 0f)
            val fw = frame.width(); val fh = frame.height()
            val cell = max(u * (0.004f + 0.02f * p("grain")), sqrt(fw * fh / 22000f))
            val inner = 0.1f + 0.7f * p("size")
            val cx0 = vaCx(); val cy0 = vaCy()
            val shape = i("shape"); val tint = p("tint")
            val c1 = col("main"); val c2 = col("accent")
            val rx = vaRX(p("round")); val ry = vaRY(p("round"))
            val ph = if (sp == 0) 0 else (fr(t * kotlin.math.abs(sp)) * 6f).toInt()
            val a = p("amount")
            fill(p, col("main"))
            val cols = (fw / cell).toInt() + 1
            val rows = (fh / cell).toInt() + 1
            for (j in 0 until rows) {
                val y = frame.top + (j + 0.5f) * cell
                val dy = (y - cy0) / ry
                for (i in 0 until cols) {
                    val x = frame.left + (i + 0.5f) * cell
                    val dx = (x - cx0) / rx
                    val dn = sqrt(dx * dx + dy * dy)
                    if (dn <= inner) continue
                    val v = sm(inner, 1.25f, dn) * a
                    if (hash(i, j, ph * 977) < v) {
                        val hs = cell * (0.5f + 0.2f * v)
                        if (tint > 0f) p.color = if (hash(i, j, 431) < tint) c2 else c1
                        when (shape) {
                            1 -> c.drawCircle(x, y, hs, p)
                            2 -> c.drawRect(x - hs * 1.4f, y - hs * 0.4f, x + hs * 1.4f, y + hs * 0.4f, p)
                            3 -> {
                                c.drawRect(x - hs * 1.3f, y - hs * 0.4f, x + hs * 1.3f, y + hs * 0.4f, p)
                                c.drawRect(x - hs * 0.4f, y - hs * 1.3f, x + hs * 0.4f, y + hs * 1.3f, p)
                            }
                            else -> c.drawRect(x - hs, y - hs, x + hs, y + hs, p)
                        }
                    }
                }
            }
            true
        },
    )

    bfx(
        "VIG_SWEEP", "A warm spotlight orbiting the frame over a dimmed picture, a full lap per loop (negative speed runs backwards).",
        listOf(
            amount("Dimming", 0.75f), size("Light size", 0.35f), f("orbit", "Orbit radius", 0f, 1f, 0.55f, TrackHint.WIDTH),
            f("glow", "Light glow", 0f, 1f, 0.6f, TrackHint.WIDTH), speed("Laps / loop", -4, 4, 1),
            n("lights", "Lights", 1, 4, 1, TrackHint.PLAIN), ang("angle", "Start angle", 0f),
        ),
        draw { c, p ->
            drawElement(c, null, 0f)
            val fw = frame.width(); val fh = frame.height()
            val start = TAU * p("angle") / 360f
            val lights = i("lights")
            fun at(k: Int): android.graphics.PointF {
                val a = TAU * sp * t + start + TAU * k / lights
                return android.graphics.PointF(frame.centerX() + p("orbit") * 0.5f * fw * cos(a), frame.centerY() + p("orbit") * 0.5f * fh * sin(a))
            }
            val rad0 = (0.15f + 0.5f * p("size")) * max(fw, fh)
            if (lights <= 1) {
                val q = at(0)
                vaRadial(c, p, q.x, q.y, rad0, rad0, vaRamp(col("main"), 0f, p("amount"), 0.2f, 1f))
            } else vaLights(c, p, col("main"), p("amount"), rad0, 0.2f, lights, ::at)
            for (k in 0 until lights) {
                val q = at(k)
                vaRadial(c, p, q.x, q.y, rad0, rad0, vaRamp(col("accent"), 0.7f * p("glow"), 0f, 0f, 0.95f), BlendMode.SCREEN)
            }
            true
        },
    )
}
