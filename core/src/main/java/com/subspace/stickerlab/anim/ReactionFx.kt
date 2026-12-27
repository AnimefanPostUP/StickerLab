package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** Pop-in scale for one cycle position [u]: overshoots in, holds, shrinks away at the end. */
internal fun popScale(u: Float): Float = when {
    u < 0.15f -> { val x = u / 0.15f; x * (1f + 0.35f * sin(PIF * x)) }
    u < 0.85f -> 1f
    else -> 1f - (u - 0.85f) / 0.15f
}

internal fun Effects.outlinedText(c: Canvas, s: String, x: Float, y: Float, size: Float, fill: Int, edge: Int, bold: Boolean = true, face: Typeface? = null) {
    paint.reset(); paint.isAntiAlias = true
    paint.textSize = size; paint.textAlign = Paint.Align.CENTER
    paint.typeface = face ?: if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    paint.style = Paint.Style.STROKE; paint.strokeWidth = size * 0.16f; paint.strokeJoin = Paint.Join.ROUND
    paint.color = edge
    c.drawText(s, x, y, paint)
    paint.style = Paint.Style.FILL; paint.color = fill
    c.drawText(s, x, y, paint)
    paint.typeface = null; paint.textAlign = Paint.Align.LEFT
}

fun Effects.emotionMark(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val b = ctx.bounds
    val kind = m.i("kind")
    val col = m.c("color")
    val s = (0.04f + m.p("size") * 0.2f) * ctx.unit
    val pl = if (m.i("speed") == 0) 1f else 0.85f + 0.15f * sin(TAU * m.i("speed") * ctx.t)
    val def = when (kind) {
        0 -> PointF(b.left + b.width() * 0.8f, b.top + b.height() * 0.15f)
        1 -> PointF(b.left + b.width() * 0.82f, b.top + b.height() * 0.2f)
        4 -> PointF(b.centerX(), b.top)
        else -> PointF(b.centerX(), b.top + b.height() * 0.4f)
    }
    val p = if (m.anchor.mode == AnchorMode.DEFAULT) def else ctx.anchor(m.anchor) ?: def
    paint.reset(); paint.isAntiAlias = true
    val tilt = m.p("angle")
    val spread = m.p("spread")
    c.save()
    if (tilt != 0f) c.rotate(tilt, p.x, p.y)
    when (kind) {
        0 -> { // anger vein: four bulging arcs around a cross
            val r = s * pl
            paint.style = Paint.Style.STROKE; paint.strokeWidth = r * 0.22f; paint.strokeCap = Paint.Cap.ROUND; paint.color = col
            for (q in 0 until 4) {
                val a = TAU / 4 * q + PIF / 4
                val cx = p.x + cos(a) * r * 0.75f; val cy = p.y + sin(a) * r * 0.75f
                val start = Math.toDegrees((a + PIF * 0.75f).toDouble()).toFloat()
                c.drawArc(RectF(cx - r * 0.55f, cy - r * 0.55f, cx + r * 0.55f, cy + r * 0.55f), start, 90f, false, paint)
            }
        }
        1 -> { // sweat drop sliding down
            val sp = m.i("speed").coerceAtLeast(1)
            val u = frac(ctx.t * sp)
            val y = p.y + u * s * 1.5f
            val path = Path()
            path.moveTo(p.x, y - s)
            path.cubicTo(p.x + s * 0.2f, y - s * 0.4f, p.x + s * 0.55f, y, p.x + s * 0.55f, y + s * 0.25f)
            path.arcTo(RectF(p.x - s * 0.55f, y - s * 0.3f, p.x + s * 0.55f, y + s * 0.8f), 0f, 180f, false)
            path.cubicTo(p.x - s * 0.55f, y, p.x - s * 0.2f, y - s * 0.4f, p.x, y - s)
            paint.alpha = 255
            paint.color = colorArgb(col, 1f - max(0f, (u - 0.7f) / 0.3f))
            c.drawPath(path, paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = s * 0.08f; paint.color = colorArgb(Color.WHITE, 0.8f)
            c.drawArc(RectF(p.x - s * 0.35f, y - s * 0.1f, p.x + s * 0.35f, y + s * 0.6f), 110f, 60f, false, paint)
        }
        2 -> { // blush: two soft ovals with hatch lines
            val gap = b.width() * 0.22f * spread
            for (side in intArrayOf(-1, 1)) {
                val x = p.x + side * gap
                paint.style = Paint.Style.FILL; paint.color = colorArgb(col, 0.45f * pl)
                c.drawOval(RectF(x - s * 0.9f, p.y - s * 0.4f, x + s * 0.9f, p.y + s * 0.4f), paint)
                paint.style = Paint.Style.STROKE; paint.strokeWidth = s * 0.08f; paint.strokeCap = Paint.Cap.ROUND
                paint.color = colorArgb(col, 0.8f * pl)
                for (k in -1..1) c.drawLine(x + k * s * 0.4f + s * 0.12f, p.y - s * 0.22f, x + k * s * 0.4f - s * 0.12f, p.y + s * 0.22f, paint)
            }
        }
        3 -> { // sparkle eyes: twinkling four-point stars
            val gap = b.width() * 0.15f * spread
            for (side in intArrayOf(-1, 1)) {
                val tw = if (m.i("speed") == 0) 1f else 0.6f + 0.4f * abs(sin(TAU * m.i("speed") * ctx.t + side))
                val r = s * 0.8f * tw
                val x = p.x + side * gap
                val path = Path()
                path.moveTo(x, p.y - r); path.quadTo(x, p.y, x + r, p.y); path.quadTo(x, p.y, x, p.y + r)
                path.quadTo(x, p.y, x - r, p.y); path.quadTo(x, p.y, x, p.y - r)
                paint.style = Paint.Style.FILL; paint.color = col
                c.drawPath(path, paint)
                paint.color = Color.WHITE
                c.drawCircle(x, p.y, r * 0.12f, paint)
            }
        }
        else -> { // shock lines above the head
            paint.style = Paint.Style.STROKE; paint.strokeWidth = s * 0.14f; paint.strokeCap = Paint.Cap.ROUND; paint.color = col
            for (k in -1..1) {
                val a = -PIF / 2 + k * 0.5f
                val r0 = s * 0.4f; val r1 = s * (0.4f + 1.1f * pl)
                c.drawLine(p.x + cos(a) * r0, p.y + sin(a) * r0, p.x + cos(a) * r1, p.y + sin(a) * r1, paint)
            }
        }
    }
    c.restore()
    return Effects.Out.DRAWN_NO_CLIP
}

internal val SYMBOLS = arrayOf("!", "?", "…", "Zzz", "♪", "!?", "♥", "★", "!!!", "??", "\$", "♫", "✓", "✗")

fun Effects.symbolPop(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val p = topAnchor(ctx, m)
    val sp = m.i("speed").coerceAtLeast(1)
    val count = m.i("count").coerceIn(1, 5)
    val sym = SYMBOLS[m.i("symbol").coerceIn(0, SYMBOLS.size - 1)]
    val full = (0.06f + m.p("size") * 0.3f) * ctx.unit
    for (k in 0 until count) {
        val u = frac(ctx.t * sp - k * 0.12f)
        val sc = popScale(u)
        if (sc <= 0.01f) continue
        val size = full * sc
        val off = k - (count - 1) / 2f
        val x = p.x + off * full * 0.8f
        val y = p.y - size * 0.3f - m.p("float") * 0.15f * ctx.unit * u + off * off * full * 0.12f
        c.save()
        c.rotate(m.p("wobble") * sin(TAU * u), x, y)
        outlinedText(c, sym, x, y, size, m.c("color"), m.c("outline"))
        c.restore()
    }
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.dizzy(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val p = topAnchor(ctx, m, 0.05f)
    val n = m.i("count").coerceAtLeast(1)
    val rx = (0.05f + m.p("radius") * 0.4f) * ctx.bounds.width().coerceAtLeast(ctx.unit * 0.2f)
    val ry = rx * m.p("flat")
    val lean = Math.toRadians(m.p("angle").toDouble())
    val lc = cos(lean).toFloat(); val ls = sin(lean).toFloat()
    val two = m.p("two") > 0.5f
    val s = (0.02f + m.p("size") * 0.08f) * ctx.unit
    val kind = m.i("kind")
    val path = Path()
    paint.reset(); paint.isAntiAlias = true
    for (k in 0 until n) {
        val a = TAU * (k.toFloat() / n + m.i("speed") * ctx.t)
        val ex = cos(a) * rx; val ey = sin(a) * ry
        val x = p.x + ex * lc - ey * ls; val y = p.y + ex * ls + ey * lc
        val col = if (two && k % 2 == 1) m.c("color2") else m.c("color")
        val depth = 0.7f + 0.3f * sin(a) // nearer = bigger
        val r = s * depth
        paint.alpha = 255
        when (kind) {
            0 -> {
                path.reset(); starPath(path, x, y, r)
                paint.style = Paint.Style.FILL; paint.color = col; c.drawPath(path, paint)
            }
            1 -> {
                val flap = sin(TAU * (4 * ctx.t * max(1, abs(m.i("speed"))) + k * 0.3f)) * r * 0.5f
                path.reset()
                path.moveTo(x - r, y - flap); path.quadTo(x - r * 0.5f, y - r * 0.4f, x, y)
                path.quadTo(x + r * 0.5f, y - r * 0.4f, x + r, y - flap)
                paint.style = Paint.Style.STROKE; paint.strokeWidth = r * 0.25f; paint.strokeCap = Paint.Cap.ROUND
                paint.color = col; c.drawPath(path, paint)
            }
            3, 4, 5, 6 -> {
                val mark = intArrayOf(MarkShapes.HEART, MarkShapes.SPARK, MarkShapes.FLOWER, MarkShapes.MOON)[kind - 3]
                MarkShapes.path(path, mark, x, y, r)
                paint.style = Paint.Style.FILL; paint.color = col; c.drawPath(path, paint)
            }
            else -> {
                path.reset()
                val turns = 2.5f
                val rot = TAU * 2 * ctx.t * max(1, abs(m.i("speed")))
                for (i in 0..30) {
                    val f = i / 30f
                    val aa = rot + f * TAU * turns
                    val px = x + cos(aa) * r * f; val py = y + sin(aa) * r * f
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                paint.style = Paint.Style.STROKE; paint.strokeWidth = r * 0.18f; paint.strokeCap = Paint.Cap.ROUND
                paint.color = col; c.drawPath(path, paint)
            }
        }
    }
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.steam(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val p = topAnchor(ctx, m, 0.1f)
    val n = m.i("count").coerceAtLeast(1)
    val sp = m.i("speed").coerceAtLeast(1)
    val s = (0.03f + m.p("size") * 0.12f) * ctx.unit
    val base = Math.toRadians(m.p("angle").toDouble()).toFloat()
    val col = m.c("color")
    paint.reset(); paint.isAntiAlias = true; paint.style = Paint.Style.FILL
    for (k in 0 until n) {
        val spread = if (n == 1) 0f else (k / (n - 1f) - 0.5f) * m.p("fan")
        val a = base + spread
        val ox = p.x + spread * ctx.bounds.width() * 0.3f
        for (j in 0..2) { // three puffs at different ages per stream
            val u = frac(ctx.t * sp + j / 3f + k * 0.17f)
            val d = u * s * m.p("reach")
            val r = s * (0.4f + u * 0.9f)
            val x = ox + cos(a) * d; val y = p.y + sin(a) * d
            paint.color = colorArgb(col, (1f - u) * 0.9f)
            c.drawCircle(x, y, r, paint)
            c.drawCircle(x + r * 0.6f, y + r * 0.2f, r * 0.7f, paint)
            c.drawCircle(x - r * 0.6f, y + r * 0.25f, r * 0.65f, paint)
        }
    }
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.impactFrame(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val sp = m.i("speed").coerceAtLeast(1)
    val u = frac(ctx.t * sp)
    val on = u < 0.04f + m.p("length") * 0.5f
    if (!on) { ctx.layer.draw(c, 0f, 0f, null); return Effects.Out.DRAWN_NO_CLIP }
    val fr = ctx.frame
    val p = anchorOr(ctx, m, ctx.center)
    val bw = m.p("invert") > 0.5f
    paint.reset(); paint.isAntiAlias = true
    if (bw) {
        paint.color = Color.WHITE; c.drawRect(fr, paint)
        // hard black silhouette with the brightest parts left white
        val k = 6f
        val cm = ColorMatrix(floatArrayOf(
            -0.299f * k, -0.587f * k, -0.114f * k, 0f, 255f * k * 0.35f,
            -0.299f * k, -0.587f * k, -0.114f * k, 0f, 255f * k * 0.35f,
            -0.299f * k, -0.587f * k, -0.114f * k, 0f, 255f * k * 0.35f,
            0f, 0f, 0f, 1f, 0f,
        ))
        cm.postConcat(ColorMatrix(floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f)))
        p2.reset(); p2.isFilterBitmap = true; p2.colorFilter = ColorMatrixColorFilter(cm)
        ctx.layer.draw(c, 0f, 0f, p2)
        p2.colorFilter = null
    } else ctx.layer.draw(c, 0f, 0f, null)
    // radiating speed lines from the edges toward the focus
    val n = m.i("lines").coerceAtLeast(4)
    val far = max(fr.width(), fr.height())
    val inner = min(ctx.bounds.width(), ctx.bounds.height()) * m.p("clear")
    val thick = m.p("lineW")
    val step = floor(ctx.t * sp * 12).toInt()
    paint.color = if (bw) Color.BLACK else Color.WHITE
    paint.style = Paint.Style.FILL
    val path = Path()
    for (k in 0 until n) {
        val a = TAU * (k + hash01(k, step, 7) * 0.6f) / n
        val r0 = inner * (0.9f + hash01(k, step, 3) * 0.6f)
        val wdt = TAU / n * (0.08f + hash01(k, step, 5) * 0.25f) * thick
        path.reset()
        path.moveTo(p.x + cos(a) * r0, p.y + sin(a) * r0)
        path.lineTo(p.x + cos(a - wdt) * far, p.y + sin(a - wdt) * far)
        path.lineTo(p.x + cos(a + wdt) * far, p.y + sin(a + wdt) * far)
        path.close()
        c.drawPath(path, paint)
    }
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.actionBurst(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val p = anchorOr(ctx, m, PointF(ctx.bounds.right - ctx.bounds.width() * 0.15f, ctx.bounds.top + ctx.bounds.height() * 0.15f))
    val sp = m.i("speed").coerceAtLeast(1)
    val u = frac(ctx.t * sp)
    val sc = popScale(u)
    if (sc <= 0.01f) return Effects.Out.DRAWN_NO_CLIP
    val r = (0.08f + m.p("size") * 0.3f) * ctx.unit * sc
    val pts = m.i("points").coerceAtLeast(3)
    val seed = floor(ctx.t * sp).toInt()
    val shake = if (m.p("shake") > 0.5f) r * 0.04f else 0f
    val x = p.x + shake * jitter(ctx.t, 6 * sp, 1.3f); val y = p.y + shake * jitter(ctx.t, 6 * sp, 4.1f)
    c.save()
    c.rotate(m.p("tilt"), x, y)
    val path = Path()
    for (k in 0 until pts * 2) {
        val a = TAU * k / (pts * 2)
        val rr = if (k % 2 == 0) r * (0.9f + hash01(k, seed, 11) * 0.25f) else r * (m.p("depth") + hash01(k, seed, 13) * 0.1f)
        val px = x + cos(a) * rr * m.p("aspect"); val py = y + sin(a) * rr
        if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    paint.reset(); paint.isAntiAlias = true
    paint.style = Paint.Style.FILL; paint.color = m.c("fill"); c.drawPath(path, paint)
    paint.style = Paint.Style.STROKE; paint.strokeWidth = r * 0.07f; paint.strokeJoin = Paint.Join.MITER; paint.color = m.c("edge")
    c.drawPath(path, paint)
    if (m.text.isNotBlank()) {
        paint.reset(); paint.typeface = Typeface.DEFAULT_BOLD; paint.textSize = r
        val tw = paint.measureText(m.text)
        val size = r * min(1f, r * 1.6f / max(1f, tw)) * 0.75f
        outlinedText(c, m.text, x, y + size * 0.35f, size, m.c("textColor"), Color.WHITE)
    }
    c.restore()
    return Effects.Out.DRAWN_NO_CLIP
}

private val GLASSES = arrayOf(
    "################",
    " WW####  WW#### ",
    " #WW###  #WW### ",
    "  ####    ####  ",
)

fun Effects.sunglasses(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val b = ctx.bounds
    val eyes = anchorOr(ctx, m, PointF(b.centerX(), b.top + b.height() * 0.38f))
    val (v, _) = revealOf(ctx.t, m.i("speed"), m.p("hold"))
    val gw = (0.2f + m.p("size") * 0.6f) * b.width()
    val start = ctx.frame.top - gw * 0.3f
    val from = m.i("from")
    var y = start + (eyes.y - start) * v
    paint.reset()
    c.save()
    if (from == 1 || from == 2) {
        // slide in level from a side
        val edge = if (from == 1) ctx.frame.left - gw else ctx.frame.right + gw
        c.translate((edge - eyes.x) * (1f - v), 0f)
        y = eyes.y
    } else if (from == 3) y = ctx.frame.bottom + gw * 0.3f + (eyes.y - ctx.frame.bottom - gw * 0.3f) * v
    val tilt = m.p("angle")
    if (tilt != 0f) c.rotate(tilt, eyes.x, y)
    val frameColor = m.c("color"); paint.isAntiAlias = m.p("pixel") <= 0.5f
    if (m.p("pixel") > 0.5f) {
        val cell = gw / 16f
        val x0 = eyes.x - gw / 2; val y0 = y - cell * 1.5f
        for ((r, row) in GLASSES.withIndex()) for ((k, ch) in row.withIndex()) {
            if (ch == ' ') continue
            paint.color = if (ch == 'W') Color.WHITE else frameColor
            c.drawRect(x0 + k * cell, y0 + r * cell, x0 + (k + 1) * cell + 0.5f, y0 + (r + 1) * cell + 0.5f, paint)
        }
    } else {
        val lw = gw * 0.42f; val lh = gw * 0.22f
        paint.color = frameColor
        paint.style = Paint.Style.STROKE; paint.strokeWidth = gw * 0.03f
        c.drawLine(eyes.x - gw / 2, y - lh * 0.3f, eyes.x + gw / 2, y - lh * 0.3f, paint)
        paint.style = Paint.Style.FILL
        for (side in intArrayOf(-1, 1)) {
            val cx = eyes.x + side * gw * 0.27f
            val r = RectF(cx - lw / 2, y - lh / 2, cx + lw / 2, y + lh / 2)
            paint.color = frameColor
            c.drawRoundRect(r, lh * 0.5f, lh * 0.5f, paint)
            paint.color = colorArgb(Color.WHITE, 0.5f)
            c.drawOval(RectF(r.left + lw * 0.15f, r.top + lh * 0.18f, r.left + lw * 0.4f, r.top + lh * 0.38f), paint)
        }
    }
    c.restore()
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.laserEyes(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val b = ctx.bounds
    val eyes = anchorOr(ctx, m, PointF(b.centerX(), b.top + b.height() * 0.38f))
    val gap = (0.05f + m.p("spacing") * 0.5f) * b.width() / 2
    val a = Math.toRadians(m.p("angle").toDouble()).toFloat()
    val sp = m.i("speed")
    val fl = if (sp == 0) 1f else 0.8f + 0.2f * jitter(ctx.t, sp, 2.2f)
    val wdt = (0.01f + m.p("width") * 0.05f) * ctx.unit * fl
    val len = ctx.unit * 3f * m.p("length")
    val diverge = Math.toRadians(m.p("diverge").toDouble()).toFloat()
    val core = m.c("core")
    val col = m.c("color")
    paint.reset(); paint.isAntiAlias = true; paint.strokeCap = Paint.Cap.ROUND; paint.style = Paint.Style.STROKE
    for (side in intArrayOf(-1, 1)) {
        val x = eyes.x + side * gap; val y = eyes.y
        // positive spreads them: each beam turns away from the other
        val aim = a - side * diverge * (if (sin(a) >= 0f) 1f else -1f)
        val ex = x + cos(aim) * len; val ey = y + sin(aim) * len
        for ((k, al) in floatArrayOf(0.15f, 0.3f, 0.7f).withIndex()) {
            paint.strokeWidth = wdt * (3f - k)
            paint.color = colorArgb(col, al)
            c.drawLine(x, y, ex, ey, paint)
        }
        paint.strokeWidth = wdt * 0.4f; paint.color = core
        c.drawLine(x, y, ex, ey, paint)
        paint.style = Paint.Style.FILL
        paint.color = colorArgb(col, 0.5f); c.drawCircle(x, y, wdt * 2.2f, paint)
        paint.color = core; c.drawCircle(x, y, wdt * 0.9f, paint)
        paint.style = Paint.Style.STROKE
    }
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.bassBoost(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val a = m.p("amount")
    val sp = m.i("speed").coerceAtLeast(1)
    val beat = (1f - frac(ctx.t * sp)).pow(3)
    // the shake moves the picture as it is fried
    val jolt = m.p("shake") * 0.05f * ctx.unit * beat
    val step = floor(ctx.t * sp * 8).toInt()
    val dx = if (jolt > 0f) (hash01(step, 1, 5) - 0.5f) * 2f * jolt else 0f
    val dy = if (jolt > 0f) (hash01(step, 2, 5) - 0.5f) * 2f * jolt else 0f
    val s = tempSurface()
    paint.reset(); paint.isFilterBitmap = true
    paint.colorFilter = ColorMatrixColorFilter(deepFryMatrix(a))
    ctx.layer.draw(s.canvas, dx, dy, paint)
    paint.colorFilter = null
    val fried = s.finish()
    val e = 1f + 1.5f * a * beat
    if (e <= 1.001f) { fried.draw(c, 0f, 0f, null); return Effects.Out.DRAWN }
    return remap(ctx.withLayer(fried), c, Warp.BULGE, ctx.center.x, ctx.center.y, max(2f, ctx.radius * 1.1f), e, 0f, 0f)
}

fun Effects.thumbShock(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val p = anchorOr(ctx, m, ctx.center)
    val z = 1f + m.p("zoom") * 0.8f
    val mat = Matrix().apply { setScale(z, z, p.x, p.y) }
    paint.reset(); paint.isFilterBitmap = true
    ctx.layer.draw(c, mat, paint)
    val pl = if (m.i("speed") == 0) 1f else 1f + 0.08f * sin(TAU * m.i("speed") * ctx.t)
    val r = (0.05f + m.p("size") * 0.3f) * ctx.unit * pl
    val col = m.c("color")
    paint.reset(); paint.isAntiAlias = true
    paint.style = Paint.Style.STROKE; paint.strokeWidth = r * 0.12f; paint.color = col
    paint.setShadowLayer(r * 0.06f, 0f, 0f, Color.WHITE)
    when (m.i("shape")) {
        1 -> c.drawCircle(p.x, p.y, r * 1.1f, paint)
        2 -> c.drawRoundRect(RectF(p.x - r * 1.15f, p.y - r, p.x + r * 1.15f, p.y + r), r * 0.15f, r * 0.15f, paint)
        else -> c.drawOval(RectF(p.x - r * 1.15f, p.y - r, p.x + r * 1.15f, p.y + r), paint)
    }
    if (m.p("arrow") > 0.5f) {
        val a = PIF * 0.75f + Math.toRadians(m.p("angle").toDouble()).toFloat() // from the lower left
        val tipD = r * 1.25f; val tailD = r * 3.2f
        val tx = p.x + cos(a) * tipD; val ty = p.y + sin(a) * tipD
        val sx = p.x + cos(a) * tailD; val sy = p.y + sin(a) * tailD
        paint.strokeCap = Paint.Cap.ROUND; paint.strokeWidth = r * 0.16f
        c.drawLine(sx, sy, tx, ty, paint)
        val head = r * 0.55f
        for (side in floatArrayOf(-0.5f, 0.5f)) c.drawLine(tx, ty, tx + cos(a + side) * head, ty + sin(a + side) * head, paint)
    }
    paint.clearShadowLayer()
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.cursed(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val a = m.p("amount")
    val s1 = tempSurface()
    val cm = ColorMatrix(deepFryMatrix(a * 0.5f))
    cm.postConcat(ColorMatrices.saturation(1f - a * 0.4f))
    paint.reset(); paint.isFilterBitmap = true; paint.colorFilter = ColorMatrixColorFilter(cm)
    ctx.layer.draw(s1.canvas, 0f, 0f, paint)
    paint.colorFilter = null
    val l1 = s1.finish()
    val s2 = tempSurface()
    blocks(l1, s2.canvas, 1f + a * 0.03f * ctx.unit)
    val l2 = s2.finish()
    val sp = m.i("speed")
    val wob = if (sp == 0) 0f else sin(TAU * sp * ctx.t)
    val cx = ctx.center.x + wob * ctx.radius * 0.25f
    val cy = ctx.center.y - ctx.radius * 0.15f + cos(TAU * sp * ctx.t) * ctx.radius * 0.1f * (if (sp == 0) 0f else 1f)
    val rr = max(2f, ctx.radius * 0.8f)
    return when (m.i("warp")) {
        1 -> remap(ctx.withLayer(l2), c, Warp.BULGE, cx, cy, rr, 1f / (1f + a * 1.2f), 0f, 0f)
        2 -> remap(ctx.withLayer(l2), c, Warp.TWIRL, cx, cy, rr, a * 180f, 0f, 0f)
        else -> remap(ctx.withLayer(l2), c, Warp.BULGE, cx, cy, rr, 1f + a * 1.2f, 0f, 0f)
    }
}

fun Effects.lowRes(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val lines = m.i("lines").coerceAtLeast(8)
    val block = max(1f, ctx.frame.height() / lines)
    val s = tempSurface()
    blocks(ctx.layer, s.canvas, block)
    val l = s.finish().let { if (m.p("smooth") > 0.5f && block * 0.7f >= 0.5f) blurred(it, block * 0.7f, true, true) else it }
    val a = m.p("amount")
    if (a <= 0.01f) { l.draw(c, 0f, 0f, null); return Effects.Out.DRAWN }
    return posterize(ctx.withLayer(l), c, (16 - a * 12).roundToInt().coerceAtLeast(2))
}

fun Effects.bigEyes(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val b = ctx.bounds
    val eyes = anchorOr(ctx, m, PointF(b.centerX(), b.top + b.height() * 0.38f))
    val gap = (0.05f + m.p("spacing") * 0.5f) * b.width() / 2
    val r = max(2f, (0.03f + m.p("size") * 0.25f) * ctx.unit)
    val e = 1f + 1.5f * m.p("amount") * pulse(m.i("speed"), ctx.t)
    if (e <= 1.001f) { ctx.layer.draw(c, 0f, 0f, null); return Effects.Out.DRAWN_NO_CLIP }
    val tilt = Math.toRadians(m.p("angle").toDouble())
    val tx = cos(tilt).toFloat() * gap; val ty = sin(tilt).toFloat() * gap
    val which = m.i("which")
    // one eye only: both centers on it
    val lx = if (which == 2) eyes.x + tx else eyes.x - tx; val rx = if (which == 1) eyes.x - tx else eyes.x + tx
    val ly = if (which == 2) eyes.y + ty else eyes.y - ty; val ry = if (which == 1) eyes.y - ty else eyes.y + ty
    val o = FloatArray(2)
    if (this is GpuEffects) GpuPixelOps.bigEyes(lx, ly, rx, ry, r, e, w, h)?.let { drawShader(ctx.layer, it, c); return Effects.Out.DRAWN_NO_CLIP }
    return pixelOp(ctx, c, Effects.Out.DRAWN_NO_CLIP) { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            val fx = x + 0.5f; val fy = y + 0.5f
            val left = (fx - lx) * (fx - lx) + (fy - ly) * (fy - ly) < (fx - rx) * (fx - rx) + (fy - ry) * (fy - ry)
            val hit = Warp.source(Warp.BULGE, fx, fy, if (left) lx else rx, if (left) ly else ry, r, e, 0f, 0f, o)
            dst[y * w + x] = if (hit) Px.sample(src, w, h, o[0], o[1]) else src[y * w + x]
        }
    }
}

fun Effects.recFrame(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val fr = ctx.frame
    val u = ctx.unit
    val mg = (0.02f + m.p("margin") * 0.12f) * min(fr.width(), fr.height())
    val r = RectF(fr.left + mg, fr.top + mg, fr.right - mg, fr.bottom - mg)
    val arm = min(r.width(), r.height()) * 0.12f
    val col = m.c("color")
    paint.reset(); paint.isAntiAlias = true
    paint.style = Paint.Style.STROKE; paint.strokeWidth = 0.008f * u * m.p("lineW"); paint.color = col; paint.strokeCap = Paint.Cap.SQUARE
    val style = m.i("style")
    if (style == 1) c.drawRect(r, paint)
    for ((x, y, dx, dy) in listOf(
        floatArrayOf(r.left, r.top, 1f, 1f), floatArrayOf(r.right, r.top, -1f, 1f),
        floatArrayOf(r.left, r.bottom, 1f, -1f), floatArrayOf(r.right, r.bottom, -1f, -1f),
    ).map { listOf(it[0], it[1], it[2], it[3]) }) {
        if (style != 1) { c.drawLine(x, y, x + dx * arm, y, paint); c.drawLine(x, y, x, y + dy * arm, paint) }
    }
    if (style == 2) {
        val half = arm * 0.5f
        c.drawLine(r.centerX() - half, r.centerY(), r.centerX() + half, r.centerY(), paint)
        c.drawLine(r.centerX(), r.centerY() - half, r.centerX(), r.centerY() + half, paint)
    }
    val ts = 0.045f * u
    val on = frac(ctx.t * m.i("speed").coerceAtLeast(1)) < 0.5f
    paint.style = Paint.Style.FILL
    val dotX = r.left + arm * 0.4f + ts * 0.4f; val dotY = r.top + arm * 0.4f + ts * 0.5f
    if (on) { paint.color = Color.rgb(235, 30, 30); c.drawCircle(dotX, dotY, ts * 0.35f, paint) }
    paint.color = col; paint.textSize = ts; paint.typeface = Typeface.DEFAULT_BOLD
    if (m.text.isNotBlank()) c.drawText(m.text, dotX + ts * 0.6f, dotY + ts * 0.35f, paint)
    if (m.p("timer") > 0.5f) {
        val frames = floor(ctx.t * 4f * 24f).toInt()
        val secs = frames / 24; val ff = frames % 24
        val txt = "00:00:%02d:%02d".format(secs, ff)
        paint.typeface = Typeface.MONOSPACE; paint.textAlign = Paint.Align.RIGHT
        c.drawText(txt, r.right - arm * 0.4f, r.bottom - arm * 0.4f, paint)
        paint.textAlign = Paint.Align.LEFT
    }
    paint.typeface = null
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.photoFrame(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val b = RectF(ctx.bounds)
    val u = ctx.unit
    val bd = (0.01f + m.p("size") * 0.08f) * u
    val col = m.c("color")
    paint.reset(); paint.isAntiAlias = true
    val tilt = m.p("angle")
    c.save()
    if (tilt != 0f) c.rotate(tilt, b.centerX(), b.centerY())
    when (m.i("kind")) {
        0 -> { // polaroid: thick bottom, caption
            val o = RectF(b.left - bd, b.top - bd, b.right + bd, b.bottom + bd * 3.5f)
            paint.color = col; paint.setShadowLayer(bd * 0.4f, 0f, bd * 0.2f, Color.argb(90, 0, 0, 0))
            c.drawRect(o, paint); paint.clearShadowLayer()
            paint.color = Color.rgb(30, 30, 30); c.drawRect(b, paint)
            ctx.layer.draw(c, 0f, 0f, null)
            if (m.text.isNotBlank()) {
                paint.color = Color.rgb(40, 40, 50); paint.textAlign = Paint.Align.CENTER
                paint.textSize = bd * 1.4f; paint.typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
                c.drawText(m.text, o.centerX(), b.bottom + bd * 2.3f, paint)
                paint.textAlign = Paint.Align.LEFT; paint.typeface = null
            }
        }
        1 -> { // TV set
            val o = RectF(b.left - bd * 2, b.top - bd * 2, b.right + bd * 5, b.bottom + bd * 2)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = bd * 0.4f; paint.color = Color.rgb(40, 40, 40)
            c.drawLine(o.centerX() - bd * 0.5f, o.top, o.centerX() - bd * 4, o.top - bd * 5, paint)
            c.drawLine(o.centerX() + bd * 0.5f, o.top, o.centerX() + bd * 4, o.top - bd * 5, paint)
            paint.style = Paint.Style.FILL; paint.color = col
            c.drawRoundRect(o, bd * 1.5f, bd * 1.5f, paint)
            paint.color = Color.rgb(15, 15, 18); c.drawRoundRect(b, bd, bd, paint)
            ctx.layer.draw(c, 0f, 0f, null)
            paint.color = Color.rgb(60, 60, 60)
            c.drawCircle(b.right + bd * 3f, b.top + bd * 2f, bd * 0.9f, paint)
            c.drawCircle(b.right + bd * 3f, b.top + bd * 5f, bd * 0.9f, paint)
            paint.color = colorArgb(Color.WHITE, 0.12f)
            c.drawOval(RectF(b.left, b.top, b.left + b.width() * 0.6f, b.top + b.height() * 0.35f), paint)
        }
        2 -> { // phone
            val o = RectF(b.left - bd, b.top - bd * 2.5f, b.right + bd, b.bottom + bd * 2.5f)
            paint.color = Color.rgb(20, 20, 22)
            c.drawRoundRect(o, bd * 3f, bd * 3f, paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = bd * 0.25f; paint.color = col
            c.drawRoundRect(o, bd * 3f, bd * 3f, paint)
            paint.style = Paint.Style.FILL; paint.color = Color.BLACK; c.drawRect(b, paint)
            ctx.layer.draw(c, 0f, 0f, null)
            paint.color = Color.rgb(20, 20, 22)
            c.drawRoundRect(RectF(o.centerX() - bd * 2.5f, b.top - bd * 0.2f, o.centerX() + bd * 2.5f, b.top + bd * 0.8f), bd * 0.5f, bd * 0.5f, paint)
            paint.color = Color.rgb(70, 70, 75)
            c.drawRoundRect(RectF(o.centerX() - bd * 3f, b.bottom + bd * 1.1f, o.centerX() + bd * 3f, b.bottom + bd * 1.4f), bd, bd, paint)
        }
        else -> { // postage stamp: perforated edge
            val o = RectF(b.left - bd * 1.5f, b.top - bd * 1.5f, b.right + bd * 1.5f, b.bottom + bd * 1.5f)
            paint.color = col; c.drawRect(o, paint)
            paint.blendMode = BlendMode.CLEAR
            val hr = bd * 0.45f
            val nx = max(3, (o.width() / (hr * 3f)).roundToInt()); val ny = max(3, (o.height() / (hr * 3f)).roundToInt())
            for (k in 0..nx) { val x = o.left + o.width() * k / nx; c.drawCircle(x, o.top, hr, paint); c.drawCircle(x, o.bottom, hr, paint) }
            for (k in 0..ny) { val y = o.top + o.height() * k / ny; c.drawCircle(o.left, y, hr, paint); c.drawCircle(o.right, y, hr, paint) }
            paint.blendMode = null
            paint.style = Paint.Style.STROKE; paint.strokeWidth = bd * 0.12f; paint.color = Color.argb(80, 0, 0, 0)
            c.drawRect(b, paint)
            paint.style = Paint.Style.FILL
            ctx.layer.draw(c, 0f, 0f, null)
            if (m.text.isNotBlank()) {
                paint.color = Color.rgb(50, 40, 40); paint.textAlign = Paint.Align.RIGHT
                paint.textSize = bd * 1.6f; paint.typeface = Typeface.DEFAULT_BOLD
                c.drawText(m.text, b.right - bd * 0.5f, b.bottom - bd * 0.5f, paint)
                paint.textAlign = Paint.Align.LEFT; paint.typeface = null
            }
        }
    }
    c.restore()
    return Effects.Out.DRAWN_NO_CLIP
}
