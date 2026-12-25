package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Shader
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The new options of effects that already existed ([com.subspace.stickerlab.data.AddedSpecs]):
 * null = none of them is set, the effect draws as it always did.
 */
fun Effects.drawAdded(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out? {
    fun set(key: String) = m.p(key) != 0f
    fun without(vararg keys: String) = m.copy(params = m.params + keys.map { it to 0f })
    return when (m.type) {
        ModType.ADJUST -> if (set("exposure") || set("temperature") || set("tint") || set("vibrance") || set("gamma")) adjustMore(m, ctx, c) else null
        ModType.STROBE -> if (set("random") || Color.alpha(m.c("color")) > 0) strobeMore(m, ctx, c) else null
        ModType.THRESHOLD -> if (set("dither")) thresholdDither(m, ctx, c) else null
        ModType.GLOW -> if (set("rainbow") || set("flicker")) glowMore(m, ctx, c) else null
        ModType.OUTLINE -> if (m.i("style") != 0) outlineStyled(m, ctx, c) else null
        ModType.SHADOW -> if (m.i("style") == 1) groundShadow(m, ctx, c) else null
        ModType.SCANLINES -> if (set("band")) {
            val o = drawEffect(without("band"), ctx, c)
            rollingBand(m, ctx, c)
            o
        } else null
        ModType.PIXELATE -> if (m.i("shape") != 0 || set("gap") || set("turn") || m.p("wide") != 1f) pixelCells(m, ctx, c) else null
        ModType.RGB_SPLIT -> if (m.i("colors") != 0) colorSplit(m, ctx, c) else if (m.i("mode") == 1) radialSplit(m, ctx, c) else null
        ModType.BLUR -> when (m.i("kind")) { 1 -> spinBlur(m, ctx, c); 2 -> tiltShift(m, ctx, c); else -> null }
        ModType.SPARKLES -> if (m.i("shape") != 0 || set("rainbow") || set("turn")) sparklesMore(m, ctx, c) else null
        ModType.HEARTS -> if (m.i("symbol") != 0 || set("pop")) symbolsRising(m, ctx, c) else null
        ModType.JPEG -> if (set("worse")) {
            val k = 0.5f - 0.5f * cos(TAU * ctx.t)
            drawEffect(without("worse").let { it.copy(params = it.params + ("amount" to m.p("amount") * (0.15f + 0.85f * k))) }, ctx, c)
        } else null
        else -> null
    }
}

private fun Effects.adjustMore(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val cm = ColorMatrix()
    if (m.p("saturation") != 0f) cm.postConcat(ColorMatrices.saturation(1f + m.p("saturation")))
    if (m.p("contrast") != 0f || m.p("brightness") != 0f) cm.postConcat(ColorMatrices.contrastBrightness(m.p("contrast"), m.p("brightness")))
    if (m.p("hue") != 0f) cm.postConcat(ColorMatrices.hueRotation(m.p("hue")))
    val ev = 2f.pow(m.p("exposure"))
    val tp = m.p("temperature"); val tn = m.p("tint")
    cm.postConcat(ColorMatrix(floatArrayOf(
        ev * (1f + 0.18f * tp), 0f, 0f, 0f, 0f,
        0f, ev * (1f - 0.12f * tn), 0f, 0f, 0f,
        0f, 0f, ev * (1f - 0.18f * tp), 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )))
    val vib = m.p("vibrance"); val gam = m.p("gamma")
    if (vib == 0f && gam == 0f) return filtered(c, ctx, cm)
    if (this is GpuEffects) GpuPixelOps.adjust(cm, 2f.pow(-gam), vib, w, h)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    val s = tempSurface()
    paint.reset(); paint.isFilterBitmap = true; paint.colorFilter = ColorMatrixColorFilter(cm)
    ctx.layer.draw(s.canvas, 0f, 0f, paint)
    paint.colorFilter = null
    val g = 2f.pow(-gam) // > 0: brighter midtones
    val lut = IntArray(256) { i -> (255f * (i / 255f).pow(g)).roundToInt().coerceIn(0, 255) }
    return pixelOp(ctx.withLayer(s.finish()), c) { src, dst ->
        for (i in src.indices) {
            val v = src[i]
            val a = Px.a(v); if (a == 0) continue
            var r = lut[Px.r(v)]; var gg = lut[Px.g(v)]; var b = lut[Px.b(v)]
            if (vib != 0f) {
                // more color where there is little; skin and strong colors stay
                val mx = max(r, max(gg, b)); val mn = min(r, min(gg, b))
                val sat = if (mx == 0) 0f else (mx - mn) / mx.toFloat()
                val k = 1f + vib * (1f - sat)
                val avg = (r + gg + b) / 3f
                r = (avg + (r - avg) * k).roundToInt(); gg = (avg + (gg - avg) * k).roundToInt(); b = (avg + (b - avg) * k).roundToInt()
            }
            dst[i] = Px.argb(a, r, gg, b)
        }
    }
}

private fun Effects.strobeMore(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val n = m.i("speed").coerceAtLeast(1)
    val slot = floor(ctx.t * n).toInt().mod(n)
    val on = m.p("random") <= 0.5f || hash01(slot, m.i("seed"), 91) < 0.55f
    val f = if (!on) 0f else CoreMore.flash(m, n, ctx.t)
    val a = m.p("amount") * f
    val col = m.c("color")
    val cm = if (Color.alpha(col) == 0) ColorMatrices.scaleOffset(1f + a * 0.8f, a * 130f)
    else ColorMatrices.lerp(ColorMatrix(), ColorMatrices.toward(col or 0xFF000000.toInt(), 1f), a)
    return filtered(c, ctx, cm)
}

private val BAYER4 = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

private fun Effects.thresholdDither(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val lv = m.p("level"); val d = m.c("dark"); val l = m.c("light"); val mid = m.c("mid"); val half = if (Color.alpha(mid) > 0) m.p("band") / 2f else 0f
    val spread = 0.25f + m.p("soft")
    // (three colors: drawn on the CPU)
    if (half == 0f && this is GpuEffects) GpuPixelOps.thresholdDither(lv, spread, d, l, w, h)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            val v = src[y * w + x]
            val a = Px.a(v); if (a == 0) continue
            val o = (BAYER4[(y and 3) * 4 + (x and 3)] + 0.5f) / 16f - 0.5f
            val b = Px.lum(v) + o * spread
            val col = if (half == 0f) (if (b > lv) l else d) else if (b > lv + half) l else if (b > lv - half) mid else d
            dst[y * w + x] = Px.withAlpha(col, a * Color.alpha(col) / 255)
        }
    }
}

private fun Effects.glowMore(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val u = ctx.unit; val t = ctx.t
    val r = 1f + m.p("radius") * 0.08f * u
    val al = alphaMask(ctx.layer, r)
    var strength = m.p("strength") * (if (m.i("speed") == 0) 1f else 0.55f + 0.45f * cos(TAU * m.i("speed") * t))
    if (m.p("flicker") > 0f) strength *= 1f - m.p("flicker") * 0.6f * (0.5f + 0.5f * jitter(t, 7, 1.9f))
    var col = m.c("color")
    if (m.p("rainbow") > 0.5f) col = Color.HSVToColor(Color.alpha(col), floatArrayOf(360f * frac(t * max(1, abs(m.i("speed")))), 0.85f, 1f))
    var s = strength
    while (s > 0f) {
        drawTinted(c, al, 0f, 0f, col, alphaOf(col, min(1f, s)))
        s -= 1f
    }
    return Effects.Out.DRAWN_NO_CLIP
}

private fun Effects.outlineStyled(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val wd = m.p("width") * 0.04f * ctx.unit
    if (wd < 0.3f) return Effects.Out.NONE
    val style = m.i("style")
    val col = m.c("color")
    val sp = m.i("speed")
    val ctr = ctx.center
    val period = max(4f, wd * 3f) * m.p("dash")
    val step = floor(ctx.t * max(1, abs(sp)) * 6f).toInt()
    if (this is GpuEffects) GpuPixelOps.outlineStyled(wd, style, col, sp, ctx.t, ctr.x, ctr.y, period, step, w, h)?.let { drawShader(ctx.layer, it, c); return Effects.Out.DRAWN_NO_CLIP }
    return pixelOp(ctx, c, Effects.Out.DRAWN_NO_CLIP) { src, dst ->
        val dist = Px.distance(src, w, h, outside = true, cap = wd * 2f + 2f)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val dd = dist[i]
            if (dd <= 0f) continue
            var lim = wd
            if (style == 3) lim = wd * (0.55f + 0.9f * Px.fbm(x / (wd * 2f + 4f), y / (wd * 2f + 4f), step))
            val cov = (lim - dd + 0.5f).coerceIn(0f, 1f)
            if (cov <= 0f) continue
            val cc = when (style) {
                1 -> {
                    // dashes marching along: stripes across the ring
                    val s = frac((x + y) / period - sp * ctx.t * 2f)
                    if (s < 0.5f) col else Color.argb(Color.alpha(col), 255 - Color.red(col), 255 - Color.green(col), 255 - Color.blue(col))
                }
                2 -> {
                    val ang = atan2(y - ctr.y, x - ctr.x) / TAU
                    Color.HSVToColor(Color.alpha(col), floatArrayOf(360f * frac(ang + sp * ctx.t), 0.9f, 1f))
                }
                else -> col
            }
            dst[i] = Px.withAlpha(cc, (Color.alpha(cc) * cov).roundToInt())
        }
    }
}

private fun Effects.groundShadow(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val b = ctx.bounds
    val ang = Math.toRadians(m.p("angle").toDouble())
    val col = m.c("color")
    val len = 0.2f + m.p("distance") * 0.8f
    // flat on the ground behind the feet, leaning away from the light
    val mat = Matrix()
    mat.postScale(1f, -len * 0.5f, b.centerX(), b.bottom)
    mat.postSkew(cos(ang).toFloat() * len, 0f, b.centerX(), b.bottom)
    mat.postScale(1f, -1f, b.centerX(), b.bottom)
    val s = tempSurface()
    paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
    paint.colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
        0f, 0f, 0f, 0f, Color.red(col).toFloat(), 0f, 0f, 0f, 0f, Color.green(col).toFloat(), 0f, 0f, 0f, 0f, Color.blue(col).toFloat(),
        0f, 0f, 0f, m.p("strength") * Color.alpha(col) / 255f, 0f,
    )))
    ctx.layer.draw(s.canvas, mat, paint)
    paint.colorFilter = null
    val l = s.finish()
    val r = m.p("blur") * 0.05f * ctx.unit
    if (r < 0.5f) l.draw(c, 0f, 0f, null) else blurred(l, r, true, true).draw(c, 0f, 0f, blurPaint)
    return Effects.Out.DRAWN_NO_CLIP
}

private fun Effects.rollingBand(m: VisualMod, ctx: ModContext, c: Canvas) {
    val fr = ctx.frame
    val bh = fr.height() * 0.18f
    val y = fr.top - bh + frac(ctx.t * max(1, abs(m.i("speed")))) * (fr.height() + 2 * bh)
    val a = (m.p("band") * 90).roundToInt()
    paint.reset()
    paint.shader = LinearGradient(0f, y - bh, 0f, y + bh, intArrayOf(0, Color.argb(a, 255, 255, 255), 0), null, Shader.TileMode.CLAMP)
    paint.blendMode = BlendMode.SRC_ATOP
    c.drawRect(0f, 0f, ctx.w.toFloat(), ctx.h.toFloat(), paint)
    paint.shader = null; paint.blendMode = null
}

private fun Effects.pixelCells(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val amt = m.p("amount") * pulse(m.i("speed"), ctx.t)
    val cell = 2f + amt * 0.08f * ctx.unit
    val shape = m.i("shape")
    val gap = m.p("gap") * 0.45f
    // the cells turned and widened around the middle; as they are: no change at all
    val wide = m.p("wide"); val plain = m.p("turn") == 0f && wide == 1f
    val turn = Math.toRadians(m.p("turn").toDouble()); val ca = if (plain) 2f else cos(turn).toFloat(); val sa = sin(turn).toFloat()
    val mx = ctx.center.x; val my = ctx.center.y
    val sq3 = sqrt(3f)
    if (this is GpuEffects) GpuPixelOps.pixelCells(cell, shape, gap, ca, sa, wide, ctx.center.x, ctx.center.y, w, h)?.let { drawInPlace(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            var px = x + 0.5f; var py = y + 0.5f
            if (!plain) { val dx = px - mx; val dy = py - my; px = (dx * ca + dy * sa) / wide; py = dy * ca - dx * sa }
            var cx: Float; var cy: Float; var inside: Boolean
            when (shape) {
                1 -> {
                    // pointy hexagons: axial coordinates, rounded to the nearest cell
                    val s = cell / sq3
                    val q = (sq3 / 3f * px - py / 3f) / s; val r = (2f / 3f * py) / s
                    var rx = q.roundToInt().toFloat(); var rz = r.roundToInt().toFloat(); val ry0 = -q - r
                    var ry = ry0.roundToInt().toFloat()
                    val dx = abs(rx - q); val dy = abs(ry - ry0); val dz = abs(rz - r)
                    if (dx > dy && dx > dz) rx = -ry - rz else if (dy <= dz) rz = -rx - ry
                    cx = s * (sq3 * rx + sq3 / 2f * rz); cy = s * 1.5f * rz
                    val d = sqrt((px - cx) * (px - cx) + (py - cy) * (py - cy))
                    inside = d <= cell * 0.5f * (1f - gap) + (if (gap > 0f) 0f else cell)
                }
                3 -> {
                    // a square grid turned 45°
                    val u0 = (px + py) / (cell * 1.4142f); val v0 = (px - py) / (cell * 1.4142f)
                    val uc = floor(u0) + 0.5f; val vc = floor(v0) + 0.5f
                    cx = (uc + vc) * cell * 0.7071f; cy = (uc - vc) * cell * 0.7071f
                    inside = max(abs(u0 - uc), abs(v0 - vc)) <= 0.5f * (1f - gap)
                }
                else -> {
                    cx = (floor(px / cell) + 0.5f) * cell; cy = (floor(py / cell) + 0.5f) * cell
                    inside = if (shape == 2) sqrt((px - cx) * (px - cx) + (py - cy) * (py - cy)) <= cell * 0.5f * (1f - gap)
                    else gap == 0f || max(abs(px - cx), abs(py - cy)) <= cell * 0.5f * (1f - gap)
                }
            }
            if (!inside) continue
            if (!plain) { val a = cx * wide; val b = cy; cx = mx + a * ca - b * sa; cy = my + a * sa + b * ca }
            dst[y * w + x] = Px.at(src, w, h, cx.toInt(), cy.toInt(), true)
        }
    }
}

private fun Effects.radialSplit(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    var d = m.p("amount") * 0.04f * ctx.unit
    if (m.i("speed") > 0) d *= 0.6f + 0.6f * abs(jitter(ctx.t, m.i("speed"), 1.7f))
    val ctr = anchorOr(ctx, m, ctx.center)
    val rad = max(1f, ctx.radius)
    if (this is GpuEffects) GpuPixelOps.radialSplit(d, ctr.x, ctr.y, rad, w, h)?.let { drawShader(ctx.layer, it, c); return Effects.Out.DRAWN_NO_CLIP }
    return pixelOp(ctx, c, Effects.Out.DRAWN_NO_CLIP) { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            // pulled apart more toward the edge, outward from the center
            val vx = (x - ctr.x) / rad; val vy = (y - ctr.y) / rad
            val ox = vx * d; val oy = vy * d
            val pr = Px.sample(src, w, h, x + 0.5f - ox, y + 0.5f - oy)
            val pg = src[y * w + x]
            val pb = Px.sample(src, w, h, x + 0.5f + ox, y + 0.5f + oy)
            val a = max(Px.a(pr), max(Px.a(pg), Px.a(pb)))
            if (a == 0) continue
            fun ch(p: Int, v: Int) = v * Px.a(p) / a
            dst[y * w + x] = Px.argb(a, ch(pr, Px.r(pr)), ch(pg, Px.g(pg)), ch(pb, Px.b(pb)))
        }
    }
}

private fun Effects.spinBlur(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val ctr = anchorOr(ctx, m, ctx.center)
    val pl = if (m.i("speed") == 0) 1f else 0.5f - 0.5f * cos(TAU * m.i("speed") * ctx.t)
    val deg = m.p("radius") * 25f * pl
    val n = (4 + deg).toInt().coerceIn(4, 24)
    paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
    // copies turned from -deg to +deg, averaged
    for (i in 0 until n) {
        val a = -deg + 2f * deg * i / (n - 1)
        paint.alpha = (255f / (i + 1)).roundToInt().coerceAtLeast(1)
        c.save(); c.rotate(a, ctr.x, ctr.y)
        ctx.layer.draw(c, 0f, 0f, paint)
        c.restore()
    }
    return Effects.Out.DRAWN_NO_CLIP
}

private fun Effects.tiltShift(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val r = m.p("radius") * 0.06f * ctx.unit
    if (r < 0.5f) { ctx.layer.draw(c, 0f, 0f, null); return Effects.Out.DRAWN_NO_CLIP }
    blurred(ctx.layer, r, true, true).draw(c, 0f, 0f, blurPaint)
    val ctr = anchorOr(ctx, m, ctx.center)
    val fr = ctx.frame
    val band = fr.height() * m.p("band")
    val turn = Math.toRadians(m.p("bandTurn").toDouble()); val bx = -sin(turn).toFloat() * band * 2.5f; val by = cos(turn).toFloat() * band * 2.5f
    val s = tempSurface()
    ctx.layer.draw(s.canvas, 0f, 0f, null)
    paint.reset()
    paint.shader = LinearGradient(
        ctr.x - bx, ctr.y - by, ctr.x + bx, ctr.y + by,
        intArrayOf(0, Color.BLACK, Color.BLACK, 0), floatArrayOf(0f, 0.35f, 0.65f, 1f), Shader.TileMode.CLAMP,
    )
    paint.blendMode = BlendMode.DST_IN
    s.canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    paint.shader = null; paint.blendMode = null
    s.finish().draw(c, 0f, 0f, null)
    return Effects.Out.DRAWN_NO_CLIP
}

private fun symbolPath(path: Path, shape: Int, x: Float, y: Float, r: Float, rot: Float, starPath: (Path, Float, Float, Float) -> Unit) {
    path.reset()
    when (shape) {
        1 -> path.addCircle(x, y, r * 0.55f, Path.Direction.CW)
        2 -> Shapes.heart(path, x, y, r * 0.9f)
        3 -> { path.moveTo(x, y - r); path.lineTo(x + r * 0.6f, y); path.lineTo(x, y + r); path.lineTo(x - r * 0.6f, y); path.close() }
        4 -> {
            val k = r * 0.28f
            path.addRect(x - r, y - k, x + r, y + k, Path.Direction.CW)
            path.addRect(x - k, y - r, x + k, y + r, Path.Direction.CW)
        }
        5 -> {
            path.moveTo(x, y - r); path.quadTo(x, y, x + r, y); path.quadTo(x, y, x, y + r)
            path.quadTo(x, y, x - r, y); path.quadTo(x, y, x, y - r)
        }
        6 -> MarkShapes.path(path, MarkShapes.RING, x, y, r)
        7 -> MarkShapes.path(path, MarkShapes.FLOWER, x, y, r)
        8 -> MarkShapes.path(path, MarkShapes.MOON, x, y, r)
        9 -> MarkShapes.path(path, MarkShapes.SNOWFLAKE, x, y, r)
        10 -> MarkShapes.path(path, MarkShapes.TRIANGLE, x, y, r)
        else -> starPath(path, x, y, r)
    }
    if (rot != 0f) path.transform(Matrix().apply { setRotate(rot, x, y) })
}

private fun Effects.sparklesMore(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val ctr = anchorOr(ctx, m, ctx.center)
    val rng = Rng(m.i("seed") * 1013 + ctx.seed)
    val col = m.c("color")
    val spread = ctx.radius * (0.3f + m.p("spread") * 1.4f)
    val path = Path()
    val shape = m.i("shape")
    paint.reset(); paint.isAntiAlias = true; paint.style = Paint.Style.FILL
    for (i in 0 until m.i("count")) {
        val a = rng.range(0f, TAU); val d = sqrt(rng.next()) * spread
        val ph = rng.next()
        val hueK = rng.next()
        val f = frac(ctx.t * m.i("speed") + ph)
        val v = sin(PIF * f).let { it * it }
        if (v < 0.02f) continue
        val r = (0.01f + m.p("size") * 0.06f) * ctx.unit * v * rng.range(0.6f, 1.3f)
        val x = ctr.x + cos(a) * d; val y = ctr.y + sin(a) * d
        val cc = if (m.p("rainbow") > 0.5f) Color.HSVToColor(Color.alpha(col), floatArrayOf(360f * frac(hueK + ctx.t), 0.75f, 1f)) else col
        paint.color = cc
        paint.alpha = alphaOf(cc, v)
        symbolPath(path, shape, x, y, r, m.p("turn") * 180f * (f - 0.5f) * 2f) { p, px, py, pr -> starPath(p, px, py, pr) }
        c.drawPath(path, paint)
    }
    return Effects.Out.DRAWN_NO_CLIP
}

private fun Effects.symbolsRising(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val start = anchorOr(ctx, m, PointF(ctx.center.x, ctx.center.y))
    val rng = Rng(m.i("seed") * 211 + ctx.seed)
    val col = m.c("color")
    val path = Path()
    val sym = m.i("symbol")
    val pop = m.p("pop") > 0.5f
    paint.reset(); paint.isAntiAlias = true
    val rise = ctx.radius * (0.6f + m.p("spread") * 1.8f)
    for (i in 0 until m.i("count")) {
        val ph = rng.next(); val side = rng.range(-1f, 1f); val wob = rng.range(0f, TAU)
        val f = frac(ctx.t * m.i("speed") + ph)
        val x = start.x + side * ctx.radius * 0.6f + sin(TAU * f * 2 + wob) * ctx.radius * 0.12f
        val y = start.y - f * rise
        var s = (0.02f + m.p("size") * 0.07f) * ctx.unit * (0.6f + 0.6f * f)
        var alpha = min(1f, (1f - f) * 2f) * min(1f, f * 6f)
        if (pop && f > 0.85f) {
            // swells and bursts into a ring
            val k = (f - 0.85f) / 0.15f
            s *= 1f + 0.5f * k
            alpha = 1f - k
            paint.style = Paint.Style.STROKE; paint.strokeWidth = s * 0.15f
            paint.color = col; paint.alpha = alphaOf(col, 1f - k)
            c.drawCircle(x, y, s * (1f + 1.5f * k), paint)
        } else if (pop) alpha = min(1f, f * 6f)
        paint.color = col
        paint.alpha = alphaOf(col, alpha)
        when (sym) {
            1 -> { paint.style = Paint.Style.FILL; path.reset(); Shapes.star(path, x, y, s); c.drawPath(path, paint) }
            2 -> {
                // a quaver: head, stem and flag
                paint.style = Paint.Style.FILL
                c.drawOval(x - s * 0.55f, y + s * 0.2f, x + s * 0.25f, y + s * 0.8f, paint)
                paint.style = Paint.Style.STROKE; paint.strokeWidth = s * 0.16f; paint.strokeCap = Paint.Cap.ROUND
                c.drawLine(x + s * 0.18f, y + s * 0.5f, x + s * 0.18f, y - s * 0.8f, paint)
                c.drawLine(x + s * 0.18f, y - s * 0.8f, x + s * 0.6f, y - s * 0.35f, paint)
            }
            3 -> {
                paint.style = Paint.Style.STROKE; paint.strokeWidth = s * 0.1f
                c.drawCircle(x, y, s * 0.7f, paint)
                paint.style = Paint.Style.FILL; paint.alpha = alphaOf(col, alpha * 0.8f)
                c.drawCircle(x - s * 0.25f, y - s * 0.25f, s * 0.15f, paint)
            }
            4 -> { paint.style = Paint.Style.FILL; c.drawCircle(x, y, s * 0.6f, paint) }
            in 5..10 -> {
                paint.style = Paint.Style.FILL
                val kind = intArrayOf(MarkShapes.FLOWER, MarkShapes.DIAMOND, MarkShapes.SNOWFLAKE, MarkShapes.SPARK, MarkShapes.PAW, MarkShapes.MOON)[sym - 5]
                MarkShapes.path(path, kind, x, y, s); c.drawPath(path, paint)
            }
            else -> { paint.style = Paint.Style.FILL; Shapes.heart(path, x, y, s); c.drawPath(path, paint) }
        }
    }
    return Effects.Out.DRAWN_NO_CLIP
}
