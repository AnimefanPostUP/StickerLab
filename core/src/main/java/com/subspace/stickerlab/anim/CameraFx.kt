package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

fun Effects.cameraMove(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val sp = m.i("speed").coerceAtLeast(1)
    val back = m.p("pingPong") > 0.5f
    val p0 = if (back) 0.5f - 0.5f * cos(TAU * sp * ctx.t) else sin(TAU * sp * ctx.t)
    val p = when (m.i("ease")) {
        1 -> CoreMore.crest(1, TAU * sp * ctx.t - if (back) PIF / 2f else 0f).let { if (back) 0.5f + 0.5f * it else it }
        2 -> if (back) ((p0 - 0.5f) * 1.7f + 0.5f).coerceIn(0f, 1f) else (p0 * 1.7f).coerceIn(-1f, 1f)
        else -> p0
    }
    val ctr = anchorOr(ctx, m, android.graphics.PointF(ctx.frame.centerX(), ctx.frame.centerY()))
    val z = 1f + m.p("zoom") * p
    val ang = Math.toRadians(m.p("angle").toDouble())
    val pan = m.p("pan") * 0.3f * ctx.unit * p
    val mat = Matrix()
    mat.postScale(z, z, ctr.x, ctr.y)
    mat.postRotate(m.p("dutch") + m.p("turn") * 30f * p, ctr.x, ctr.y)
    mat.postTranslate(-cos(ang).toFloat() * pan, -sin(ang).toFloat() * pan)
    val tremble = m.p("tremble")
    if (tremble > 0f) {
        // small slow sways of whole turns per loop, never the same way twice in it
        val a = TAU * ctx.t; val k = tremble * 0.012f * ctx.unit
        mat.postRotate(tremble * 1.2f * (sin(2f * a + 0.6f) + 0.6f * sin(5f * a + 2.1f)), ctr.x, ctr.y)
        mat.postTranslate(k * (sin(3f * a) + 0.6f * sin(7f * a + 1.3f)), k * (sin(4f * a + 0.9f) + 0.6f * sin(6f * a + 2.7f)))
    }
    paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
    ctx.layer.draw(c, mat, paint)
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.focusPull(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val (v, _) = revealOf(ctx.t, m.i("speed"), m.p("hold"))
    val blurK = if (m.p("startSharp") > 0.5f) v else 1f - v
    val r = m.p("amount") * 0.05f * ctx.unit * blurK
    val z = 1f + m.p("breathe") * blurK
    if (z != 1f) { c.save(); c.scale(z, z, ctx.frame.centerX(), ctx.frame.centerY()) }
    val dir = m.i("dir")
    if (r < 0.5f) ctx.layer.draw(c, 0f, 0f, if (z != 1f) blurPaint else null)
    else blurred(ctx.layer, r, dir != 2, dir != 1).draw(c, 0f, 0f, blurPaint)
    if (z != 1f) c.restore()
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.screenShake(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val n = m.i("speed").coerceAtLeast(1)
    val t = ctx.t
    val bursts = m.p("bursts")
    val env = if (bursts <= 0f) 1f else 1f - bursts * (1f - max(0f, cos(TAU * t * max(1, n / 4))).let { it * it })
    val amp = m.p("amount") * 0.05f * ctx.unit * env
    val fr = ctx.frame
    val cx = fr.centerX(); val cy = fr.centerY()
    val mat = Matrix()
    mat.postRotate(m.p("twist") * 6f * env * jitter(t, n, 5.3f), cx, cy)
    val axis = m.i("axis")
    mat.postTranslate(if (axis == 2) 0f else amp * jitter(t, n, 0.7f), if (axis == 1) 0f else amp * jitter(t, n, 2.9f))
    // how far the picture has to be enlarged so the strongest shake (|jitter| ≤ 1) leaves no gap:
    // the turn needs cos + sin, the move twice the shake across the frame
    val ampMax = m.p("amount") * 0.05f * ctx.unit
    val turn = Math.toRadians(m.p("twist") * 6.0)
    val cover = (cos(turn) + kotlin.math.abs(sin(turn))).toFloat() *
        (1f + 2f * ampMax / kotlin.math.min(fr.width(), fr.height()).coerceAtLeast(1f))
    val border = m.p("border")
    paint.reset(); paint.isFilterBitmap = true
    if (border > 0f) {
        // the gaps: a blurred copy, enlarged to cover the frame, behind the shaking picture
        val soft = EdgeClamp.around(w, h, true) { blurred(ctx.layer, (0.01f + border * 0.08f) * ctx.unit, true, true) }
        soft.draw(c, Matrix().apply { postScale(cover, cover, cx, cy) }, paint)
    } else {
        // no border: zoomed in just enough (the same all loop long)
        mat.preScale(cover, cover, cx, cy)
    }
    ctx.layer.draw(c, mat, paint)
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.filmDamage(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val sp = m.i("speed").coerceAtLeast(1)
    val step = floor(ctx.t * sp).toInt().mod(sp)
    val seed = m.i("seed")
    val u = ctx.unit
    // gate weave and flicker
    val weave = m.p("weave") * 0.01f * u
    val dx = (hash01(step, seed, 1) - 0.5f) * 2f * weave; val dy = (hash01(step, seed, 2) - 0.5f) * 2f * weave
    val flick = 1f + (hash01(step, seed, 3) - 0.5f) * 0.5f * m.p("flicker")
    val sep = m.p("sepia")
    val cm = ColorMatrix()
    if (sep > 0f) {
        val s = ColorMatrix(floatArrayOf(
            0.393f, 0.769f, 0.189f, 0f, 0f, 0.349f, 0.686f, 0.168f, 0f, 0f, 0.272f, 0.534f, 0.131f, 0f, 0f, 0f, 0f, 0f, 1f, 0f,
        ))
        cm.postConcat(ColorMatrices.lerp(ColorMatrix(), s, sep))
    }
    cm.postConcat(ColorMatrices.scaleOffset(flick, 0f))
    paint.reset(); paint.isFilterBitmap = true
    paint.colorFilter = ColorMatrixColorFilter(cm)
    ctx.layer.draw(c, Matrix().apply { setTranslate(dx, dy) }, paint)
    paint.colorFilter = null
    val b = ctx.bounds
    paint.reset(); paint.isAntiAlias = true
    // scratches: thin vertical lines for a few frames each
    val ns = (m.p("scratches") * 4).roundToInt()
    val level = m.i("lines") == 1; val grain = m.p("grain")
    for (k in 0 until ns) {
        if (hash01(step, k, seed + 9) > 0.6f) continue
        val at = hash01(step, k, seed + 11)
        paint.color = if (hash01(k, step, 5) < 0.5f) Color.argb(150, 20, 15, 10) else Color.argb(130, 255, 250, 235)
        paint.strokeWidth = max(1f, 0.002f * u)
        val slip = (hash01(step, k, 13) - 0.5f) * 0.02f * u
        if (level) (b.top + at * b.height()).let { y -> c.drawLine(b.left, y, b.right, y + slip, paint) }
        else (b.left + at * b.width()).let { x -> c.drawLine(x, b.top, x + slip, b.bottom, paint) }
    }
    // dust: specks and hairs
    val nd = (m.p("dust") * 14).roundToInt()
    for (k in 0 until nd) {
        val x = b.left + hash01(step, k, seed + 21) * b.width(); val y = b.top + hash01(step, k, seed + 23) * b.height()
        paint.color = if (hash01(step, k, 29) < 0.7f) Color.argb(170, 15, 10, 5) else Color.argb(150, 255, 255, 245)
        c.drawCircle(x, y, (0.001f + hash01(step, k, 31) * 0.004f) * u * grain, paint)
    }
    return Effects.Out.DRAWN
}

fun Effects.vhs(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val bleed = (m.p("bleed") * 0.012f * ctx.unit).roundToInt()
    val noise = m.p("noise")
    val track = m.p("tracking")
    val sp = m.i("speed").coerceAtLeast(1)
    val barY = (if (m.i("roll") == 1) 1f - frac(ctx.t * sp) else frac(ctx.t * sp)) * h
    val barH = m.p("barSize") * h
    val step = floor(ctx.t * 24f).toInt()
    if (this !is GpuEffects || GpuPixelOps.vhs(bleed, noise, track, barY, barH, step, w, h)?.also { drawShader(ctx.layer, it, c) } == null)
    pixelOp(ctx, c, Effects.Out.DRAWN_NO_CLIP) { src, dst ->
        for (y in 0 until h) {
            val inBar = track > 0f && y >= barY && y < barY + barH
            val shift = if (inBar) (track * 0.03f * w * (hash01(y, step, 3) + 0.5f)).roundToInt() else 0
            val rowNoise = noise > 0f && hash01(y / 2, step, 7) < noise * 0.04f
            for (x in 0 until w) {
                val sx = x - shift
                val s = Px.at(src, w, h, sx, y)
                val rr = Px.at(src, w, h, sx - bleed, y); val bb = Px.at(src, w, h, sx + bleed, y)
                val al = maxOf(Px.a(s), Px.a(rr), Px.a(bb))
                if (al == 0) continue
                var r = Px.r(rr); var g = Px.g(s); var b = Px.b(bb)
                // washed out: less contrast, a little lifted
                r = (r * 0.85f + 20).roundToInt(); g = (g * 0.85f + 18).roundToInt(); b = (b * 0.85f + 26).roundToInt()
                if (inBar || rowNoise) {
                    val n = (hash01(x, y, step) * 255 * (if (inBar) track else noise)).roundToInt()
                    r += n; g += n; b += n
                }
                dst[y * w + x] = Px.argb(al, r, g, b)
            }
        }
    }
    if (m.p("stamp") > 0.5f && m.text.isNotBlank()) {
        val fr = ctx.frame
        paint.reset(); paint.isAntiAlias = true
        paint.typeface = Typeface.MONOSPACE
        paint.textSize = 0.05f * ctx.unit
        paint.color = Color.WHITE
        paint.setShadowLayer(0.004f * ctx.unit, 0.003f * ctx.unit, 0.003f * ctx.unit, Color.BLACK)
        c.drawText(m.text, fr.left + 0.05f * fr.width(), fr.bottom - 0.06f * fr.height(), paint)
        paint.clearShadowLayer(); paint.typeface = null
    }
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.lightLeak(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val fr = ctx.frame
    val sp = m.i("speed").coerceAtLeast(1)
    val seed = m.i("seed")
    val amt = m.p("amount")
    val size = (0.3f + m.p("size")) * fr.width()
    paint.reset(); paint.isAntiAlias = true
    val beat = m.p("pulse"); val rest = 0.75f - (beat - 0.25f)
    for (k in 0 until m.i("spots")) {
        val col = if (k % 2 == 0) m.c("a") else m.c("b")
        // drifts along the edge and back
        val a0 = TAU * hash01(seed, k, 3)
        val a = a0 + 0.6f * sin(TAU * (sp * ctx.t + k * 0.37f))
        val x = fr.centerX() + cos(a) * fr.width() * 0.55f; val y = fr.centerY() + sin(a) * fr.height() * 0.55f
        val pulse = rest + beat * sin(TAU * (sp * ctx.t * 2 + k * 0.5f))
        paint.shader = RadialGradient(x, y, size * (0.8f + 0.3f * (k % 2)), colorArgb(col, amt * pulse), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRect(fr, paint)
    }
    paint.shader = null
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.kenBurns(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    // in and back out once per loop, slow at the ends
    val p = 0.5f - 0.5f * cos(TAU * ctx.t)
    val fr = ctx.frame
    val z = 1f + m.p("zoom") * 0.5f * p
    val ang = Math.toRadians(m.p("angle").toDouble())
    val pan = m.p("pan") * 0.15f * fr.width() * p
    val mat = Matrix()
    mat.postScale(z, z, fr.centerX(), fr.centerY())
    val turn = m.p("turn") * p
    if (turn != 0f) mat.postRotate(turn, fr.centerX(), fr.centerY())
    mat.postTranslate(cos(ang).toFloat() * pan, sin(ang).toFloat() * pan)
    paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
    ctx.layer.draw(c, mat, paint)
    val vig = m.p("vignette")
    if (vig > 0f) {
        paint.reset()
        val r = max(fr.width(), fr.height()) * 0.75f
        paint.shader = RadialGradient(fr.centerX(), fr.centerY(), r, intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, colorArgb(m.c("edge"), vig)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        paint.blendMode = android.graphics.BlendMode.SRC_ATOP
        c.drawRect(fr, paint)
        paint.shader = null; paint.blendMode = null
    }
    return Effects.Out.DRAWN_NO_CLIP
}
