package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** God rays with uneven lengths: how much shorter every ray of a group of four is. */
private val RAY_SHORT = floatArrayOf(0f, 0.55f, 0.25f, 0.7f)

fun Effects.godRays(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val ctr = anchorOr(ctx, m, ctx.center)
    val col = m.c("color")
    val len = (0.2f + m.p("length")) * ctx.unit * 0.8f
    val n = m.i("rays").coerceIn(4, 32)
    val vary = m.p("vary"); val other = m.c("color2")
    // how many rays it takes until the pattern comes round again; a turn step moves by that many
    val every = if (vary > 0f) 4 else if (Color.alpha(other) > 0) 2 else 1
    val rot = if (n % every == 0) 360f * m.i("speed") * ctx.t * every / n else 360f * m.i("speed") * ctx.t
    val half = 180f / n * (0.15f + 0.8f * m.p("width"))
    val amt = m.p("amount")
    paint.reset(); paint.isAntiAlias = true
    val first = RadialGradient(ctr.x, ctr.y, len, colorArgb(col, amt), Color.TRANSPARENT, Shader.TileMode.CLAMP)
    val second = if (Color.alpha(other) > 0) RadialGradient(ctr.x, ctr.y, len, colorArgb(other, amt), Color.TRANSPARENT, Shader.TileMode.CLAMP) else first
    val inner = m.p("inner") * len
    val path = Path()
    for (i in 0 until n) {
        val a = 360f * i / n + rot
        val far = if (vary > 0f) len * (1f - vary * RAY_SHORT[i % 4]) else len
        paint.shader = if (i % 2 == 0) first else second
        path.reset()
        if (inner <= 0f) {
            path.moveTo(ctr.x, ctr.y)
            path.arcTo(ctr.x - far, ctr.y - far, ctr.x + far, ctr.y + far, a - half, half * 2, false)
        } else {
            val near = min(inner, far * 0.95f)
            path.arcTo(ctr.x - far, ctr.y - far, ctr.x + far, ctr.y + far, a - half, half * 2, true)
            path.arcTo(ctr.x - near, ctr.y - near, ctr.x + near, ctr.y + near, a + half, -half * 2, false)
        }
        path.close()
        c.drawPath(path, paint)
    }
    paint.shader = null
    if (m.p("fromShape") > 0.5f) {
        // streaks of the shape itself pulled away from the light
        val mask = alphaMask(ctx.layer, 0f)
        val steps = 10
        for (i in steps downTo 1) {
            val k = 1f + 0.25f * m.p("length") * i / steps
            c.save(); c.scale(k, k, ctr.x, ctr.y)
            drawTinted(c, mask, 0f, 0f, col, (60 * amt / i * 2).roundToInt().coerceIn(0, 255))
            c.restore()
        }
    }
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.lightning(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val b = ctx.bounds
    val sp = m.i("speed").coerceAtLeast(1)
    val step = floor(ctx.t * sp).toInt()
    val seed = m.i("seed")
    val col = m.c("color")
    val wd = max(1f, (0.002f + m.p("width") * 0.012f) * ctx.unit)
    val jag = m.p("jag")
    val reach = m.p("reach")
    val rx = b.width() / 2 * (1f + reach * 0.4f); val ry = b.height() / 2 * (1f + reach * 0.4f)
    val path = Path()
    val run = m.i("path"); val glow = m.p("glow"); val core = m.c("core")
    for (k in 0 until m.i("arcs")) {
        val rng = Rng(seed * 7919 + step * 131 + k)
        val a0 = rng.range(0f, TAU); val span = rng.range(0.4f, 1.4f)
        val pts = 12
        path.reset()
        for (i in 0..pts) {
            val a = a0 + span * i / pts
            val out = 1f + (rng.next() - 0.3f) * jag * 0.35f
            val kink = (out - 1f) * min(rx, ry)
            val x: Float; val y: Float
            when (run) {
                1 -> {
                    // a bolt from the middle to the rim
                    val f = i / pts.toFloat()
                    x = ctx.center.x + cos(a0) * rx * f - sin(a0) * kink * (if (i == 0) 0f else 1.5f)
                    y = ctx.center.y + sin(a0) * ry * f + cos(a0) * kink * (if (i == 0) 0f else 1.5f)
                }
                2, 3 -> {
                    val f = i / pts.toFloat() * 2f - 1f; val lane = (a0 / TAU * 2f - 1f)
                    x = ctx.center.x + if (run == 2) lane * rx + kink * 1.5f else f * rx
                    y = ctx.center.y + if (run == 2) f * ry else lane * ry + kink * 1.5f
                }
                else -> { x = ctx.center.x + cos(a) * rx * out; y = ctx.center.y + sin(a) * ry * out }
            }
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        paint.reset(); paint.isAntiAlias = true; paint.style = Paint.Style.STROKE
        paint.strokeJoin = Paint.Join.MITER; paint.strokeCap = Paint.Cap.ROUND
        if (glow > 0f) {
            paint.color = col; paint.alpha = 110; paint.strokeWidth = wd * 5 * glow
            paint.maskFilter = BlurMaskFilter(wd * 3 * glow, BlurMaskFilter.Blur.NORMAL)
            c.drawPath(path, paint)
        }
        paint.maskFilter = null
        paint.color = col; paint.alpha = 255; paint.strokeWidth = wd * 1.8f
        c.drawPath(path, paint)
        paint.color = core; paint.strokeWidth = wd * 0.7f
        c.drawPath(path, paint)
    }
    paint.style = Paint.Style.FILL
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.flameOutline(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val hgt = max(2, (m.p("height") * 0.12f * ctx.unit).roundToInt())
    val inner = m.c("inner"); val outer = m.c("outer")
    val sp = m.i("speed").coerceAtLeast(1)
    val f = (3f + m.p("detail") * 12f) / ctx.unit
    val ph = TAU * sp * ctx.t
    val swing = 2f * m.p("sway"); val mid = m.c("mid")
    if (this is GpuEffects) GpuPorts.flame(hgt, f, ph, w, h, inner, outer, swing, mid)?.let { drawShader(ctx.layer, it, c); return Effects.Out.DRAWN_NO_CLIP }
    return pixelOp(ctx, c, Effects.Out.DRAWN_NO_CLIP) { src, dst ->
        for (x in 0 until w) {
            // walking up the column: how close the shape is below, and how strongly it burns
            var lastShape = -100000
            for (y in h - 1 downTo 0) {
                val i = y * w + x
                val sway = (sin(y * f * 2.3f + ph) * swing).roundToInt()
                val xs = (x + sway).coerceIn(0, w - 1)
                // the unswayed pixel counts too, so the base stays on the shape; a swayed-only hit counts
                // from one row lower, so a clear pixel beside the shape still gets flame (no gap)
                if (Px.a(src[i]) > 100) lastShape = y
                else if (xs != x && Px.a(src[y * w + xs]) > 100) lastShape = y + 1
                val d = lastShape - y
                if (d <= 0 || d > hgt) continue
                val k = d / hgt.toFloat()
                // flickering tongues that rise with time
                val n = 0.5f + 0.5f * sin(x * f * 5f + 2f * sin(y * f * 3f + ph) + ph * 2f)
                val v = (1f - k) * (0.4f + 0.6f * n) - k * 0.3f
                if (v <= 0f) continue
                val col = if (Color.alpha(mid) == 0) Px.lerp(inner, outer, k)
                else if (k < 0.5f) Px.lerp(inner, mid, k * 2f) else Px.lerp(mid, outer, k * 2f - 1f)
                dst[i] = Px.withAlpha(col, (255 * v.coerceIn(0f, 1f)).roundToInt())
            }
        }
    }
}

fun Effects.frost(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val sp = m.i("speed")
    val grow = if (sp == 0) 1f else 0.5f - 0.5f * cos(TAU * sp * ctx.t)
    val reach = max(1f, m.p("reach") * 0.15f * ctx.unit * grow)
    val ice = m.c("color")
    val tint = m.p("tint")
    val amt = m.p("amount")
    val seed = m.i("seed")
    val freq = 0.08f / m.p("size"); val from = m.i("from"); val box = ctx.bounds
    return pixelOp(ctx, c) { src, dst ->
        val d = Px.distance(src, w, h, cap = reach * 1.5f)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val s = src[i]; val al = Px.a(s)
            if (al == 0) continue
            // cold blue over everything
            var v = Px.lerp(s, 0xFF9ED8FF.toInt(), tint * 0.45f * grow)
            // feathery crystals: sharp ridges of noise near the edge
            val n = Px.fbm(x * freq, y * freq, seed)
            val ridge = 1f - abs(n * 2f - 1f)
            val far = when (from) {
                1 -> box.bottom - y
                2 -> y - box.top
                3 -> min(x - box.left, box.right - x)
                else -> d[i]
            }
            val edge = (1f - far / reach).coerceIn(0f, 1f)
            val k = (edge * (0.5f + ridge * ridge * 1.2f)).coerceIn(0f, 1f) * amt
            v = Px.lerp(v, ice, k)
            dst[i] = Px.withAlpha(v, al)
        }
    }
}

fun Effects.slime(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val col = m.c("color")
    val n = m.i("drips").coerceIn(1, 16)
    val len = m.p("amount") * 0.3f * ctx.unit
    val wd = max(2f, (0.008f + m.p("width") * 0.03f) * ctx.unit)
    val sp = m.i("speed").coerceAtLeast(1)
    val seed = m.i("seed")
    val px = readPixels(ctx.layer)
    val b = ctx.bounds
    paint.reset(); paint.isAntiAlias = true
    var any = false
    val top = m.i("from") == 1; val blob = m.p("blob"); val shine = m.c("shine")
    for (k in 0 until n) {
        val x = b.left + b.width() * (0.1f + 0.8f * hash01(k, seed, 3))
        val xi = x.toInt().coerceIn(0, w - 1)
        // the lowest (or highest) visible pixel of that column
        var yb = -1
        for (y in if (top) 0..h - 1 else h - 1 downTo 0) if (Px.a(px[y * w + xi]) > 100) { yb = y; break }
        if (yb < 0) continue
        any = true
        val ph = hash01(k, seed, 7)
        val f = frac(ctx.t * sp + ph)
        // grows, then the drop falls off and a new one starts
        val l = len * (0.4f + 0.6f * hash01(k, seed, 11)) * (f / 0.8f).coerceAtMost(1f)
        val dw = wd * (0.6f + 0.6f * hash01(k, seed, 13))
        val path = Path()
        path.moveTo(x - dw, yb - dw)
        path.cubicTo(x - dw, yb + l * 0.5f, x - dw * 0.45f, yb + l * 0.7f, x - dw * 0.45f, yb + l)
        path.lineTo(x + dw * 0.45f, yb + l)
        path.cubicTo(x + dw * 0.45f, yb + l * 0.7f, x + dw, yb + l * 0.5f, x + dw, yb - dw)
        path.close()
        paint.color = col
        c.drawPath(path, paint)
        c.drawCircle(x, yb + l, dw * 0.75f * blob, paint)
        if (f > 0.8f) {
            // the falling drop
            val fall = (f - 0.8f) / 0.2f
            c.drawCircle(x, yb + l + fall * fall * len * 1.5f, dw * 0.7f * blob, paint)
        }
        paint.color = shine
        c.drawCircle(x - dw * 0.25f, yb + l - dw * 0.2f, dw * 0.2f, paint)
    }
    return if (any) Effects.Out.DRAWN_NO_CLIP else Effects.Out.NONE
}

private val LEAF_COLORS = intArrayOf(0xFFD9822B.toInt(), 0xFFB8461B.toInt(), 0xFFE2B33C.toInt(), 0xFF8C5A2B.toInt())
private val HEART_COLORS = intArrayOf(0xFFFF4D8D.toInt(), 0xFFFF7AA8.toInt(), 0xFFE8305A.toInt())
private val STAR_COLORS = intArrayOf(0xFFFFD23F.toInt(), 0xFFFFE98A.toInt(), 0xFFFFB02E.toInt())
private val PETAL_COLORS = intArrayOf(0xFFFFB7C9.toInt(), 0xFFFFD1DC.toInt(), 0xFFF79AB5.toInt())

fun Effects.weather(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val kind = m.i("kind")
    val area = if (m.i("area") == 1) ctx.bounds else ctx.frame
    val sp = m.i("speed").coerceAtLeast(1)
    val wind = m.p("wind")
    val size = (0.006f + m.p("size") * 0.03f) * ctx.unit
    val col = m.c("color")
    val rng = Rng(m.i("seed") * 4099 + ctx.seed)
    val path = Path()
    paint.reset(); paint.isAntiAlias = true
    c.save(); c.clipRect(area)
    val up = (kind == 3) != (m.i("dir") == 1)
    val swing = m.p("sway"); val turns = m.i("spin"); val own = m.p("own") > 0.5f
    for (i in 0 until m.i("count")) {
        val x0 = rng.next(); val y0 = rng.next(); val ph = rng.next()
        val lane = if (rng.next() < 0.5f) 1 else 2
        val sz = size * rng.range(0.5f, 1.3f)
        val prog = frac(y0 + ctx.t * sp * lane)
        val y = if (up) area.bottom + sz - prog * (area.height() + 2 * sz) else area.top - sz + prog * (area.height() + 2 * sz)
        val sway = sin(TAU * (ctx.t * sp * lane * 2 + ph)) * sz * 1.5f * swing
        val x = area.left + frac(x0 + wind * 0.3f * prog) * area.width() + sway
        val spin = 360f * (ctx.t * sp * lane * turns + ph)
        when (kind) {
            0 -> { paint.color = col; paint.alpha = (200 * (0.5f + 0.5f * ph)).roundToInt(); c.drawCircle(x, y, sz * 0.45f, paint) }
            1, 2 -> {
                paint.color = if (own) col else if (kind == 1) LEAF_COLORS[i % LEAF_COLORS.size] else PETAL_COLORS[i % PETAL_COLORS.size]
                c.save(); c.rotate(spin, x, y); c.scale(1f, 0.55f + 0.45f * abs(cos(TAU * (ctx.t * sp * lane + ph))), x, y)
                path.reset()
                path.moveTo(x, y - sz); path.quadTo(x + sz * 0.8f, y, x, y + sz); path.quadTo(x - sz * 0.8f, y, x, y - sz)
                c.drawPath(path, paint)
                c.restore()
            }
            3 -> {
                paint.style = Paint.Style.STROKE; paint.strokeWidth = max(1f, sz * 0.08f)
                paint.color = col; paint.alpha = 190
                c.drawCircle(x, y, sz * 0.6f, paint)
                paint.style = Paint.Style.FILL; paint.alpha = 160
                c.drawCircle(x - sz * 0.2f, y - sz * 0.2f, sz * 0.12f, paint)
            }
            5, 6, 7 -> {
                // hearts and stars have their own colors, snowflakes take the color setting
                paint.color = if (own) col else when (kind) { 5 -> HEART_COLORS[i % HEART_COLORS.size]; 6 -> STAR_COLORS[i % STAR_COLORS.size]; else -> col }
                c.save(); c.rotate(if (kind == 5) 20f * sin(TAU * (ctx.t * sp * lane + ph)) else spin, x, y)
                MarkShapes.path(path, when (kind) { 5 -> MarkShapes.HEART; 6 -> MarkShapes.STAR; else -> MarkShapes.SNOWFLAKE }, x, y, sz * 0.8f)
                c.drawPath(path, paint)
                c.restore()
            }
            8 -> {
                paint.color = col; paint.alpha = 170; paint.strokeWidth = max(1f, sz * 0.14f); paint.style = Paint.Style.STROKE
                c.drawLine(x, y, x - wind * sz * 0.8f, y - sz * 2.2f * (if (up) -1f else 1f), paint)
                paint.style = Paint.Style.FILL
            }
            9 -> {
                paint.color = if (own) col else if (ph > 0.9f) 0xFFFF9A40.toInt() else Color.rgb(90 + (ph * 80).toInt(), 90 + (ph * 80).toInt(), 90 + (ph * 80).toInt())
                c.save(); c.rotate(spin, x, y)
                c.drawOval(x - sz * 0.45f, y - sz * 0.22f, x + sz * 0.45f, y + sz * 0.22f, paint)
                c.restore()
            }
            else -> {
                paint.color = if (own) col else Color.HSVToColor(floatArrayOf(ph * 360f, 0.75f, 1f))
                c.save(); c.rotate(spin * 2, x, y)
                c.drawRect(x - sz * 0.4f, y - sz * 0.2f * abs(cos(TAU * (ctx.t * sp * 3 + ph))), x + sz * 0.4f, y + sz * 0.2f, paint)
                c.restore()
            }
        }
    }
    c.restore()
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.reflection(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val b = ctx.bounds
    val gap = m.p("gap") * 0.1f * ctx.unit
    val axis = b.bottom + gap / 2
    val fadeLen = max(4f, (0.1f + m.p("fade")) * b.height())
    val rip = m.p("ripple") * 0.02f * ctx.unit
    val sp = m.i("speed")
    val spacing = 0.06f * ctx.unit * m.p("wave")
    if (this is GpuEffects && GpuFast.copies) {
        GpuPorts.make("reflection", MovedCopies.REFLECTION) {
            MovedCopies.setReflection(this, w, h, axis, gap, fadeLen, rip, TAU / spacing, TAU * sp * ctx.t, m.p("amount"), m.c("tint"))
        }?.let { MovedCopies.through(this, ctx.layer, it).draw(c, 0f, 0f, null); return Effects.Out.DRAWN_NO_CLIP }
    }
    val surf = tempSurface()
    val sc = surf.canvas
    // the mirrored copy in strips, each pushed sideways by the ripple
    val strip = 3f
    var y = axis
    val mat = Matrix()
    while (y < min(h.toFloat(), axis + fadeLen)) {
        val dx = if (rip > 0f) rip * sin(TAU * ((y - axis) / spacing) - TAU * sp * ctx.t) * ((y - axis) / fadeLen + 0.2f) else 0f
        sc.save()
        sc.clipRect(0f, y, w.toFloat(), y + strip)
        mat.setScale(1f, -1f, 0f, axis)
        mat.postTranslate(dx, gap)
        ctx.layer.draw(sc, mat, null)
        sc.restore()
        y += strip
    }
    // tint and fade, kept to the copy
    val tint = m.c("tint")
    paint.reset()
    if (Color.alpha(tint) > 0) { paint.color = tint; paint.blendMode = BlendMode.SRC_ATOP; sc.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint) }
    paint.reset()
    paint.shader = LinearGradient(0f, axis, 0f, axis + fadeLen, colorArgb(Color.BLACK, m.p("amount")), Color.TRANSPARENT, Shader.TileMode.CLAMP)
    paint.blendMode = BlendMode.DST_IN
    sc.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    paint.shader = null; paint.blendMode = null
    surf.finish().draw(c, 0f, 0f, null)
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.caustics(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val f = TAU / ((0.04f + m.p("scale") * 0.3f) * ctx.unit)
    val ph = TAU * m.i("speed") * ctx.t
    val col = m.c("color")
    val amt = m.p("amount")
    val tint = m.p("tint")
    val deep = m.c("deep"); val thin = m.p("edge")
    val turn = Math.toRadians(m.p("angle").toDouble()); val ca = cos(turn).toFloat(); val sa = sin(turn).toFloat()
    if (this is GpuEffects) GpuPixelOps.caustics(f, ph, col, amt, tint, w, h, deep, thin, ca, sa)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val al = Px.a(src[i]); if (al == 0) continue
            val rx = x * ca + y * sa; val ry = y * ca - x * sa
            val a = sin(rx * f + sin(ry * f * 1.3f + ph) * 1.6f + ph)
            val bb = sin(ry * f * 0.9f + sin(rx * f * 1.1f - ph) * 1.6f - ph)
            val v = abs(a + bb) / 2f
            val light = ((v - thin) / (1f - thin)).coerceIn(0f, 1f).let { it * it }
            val lc = Px.lerp(deep, col, (light + 0.2f).coerceAtMost(1f))
            dst[i] = Px.withAlpha(lc, (al * (light * amt + tint * 0.35f)).roundToInt().coerceAtMost(255))
        }
    }
}

fun Effects.starfield(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val fr = ctx.frame
    val sky = m.c("sky")
    paint.reset(); paint.isAntiAlias = true
    if (Color.alpha(sky) > 0) { paint.color = sky; c.drawRect(fr, paint) }
    val col = m.c("color")
    val sp = m.i("speed")
    val motion = m.i("motion")
    val size = (0.002f + m.p("size") * 0.008f) * ctx.unit
    val rng = Rng(m.i("seed") * 6151 + ctx.seed)
    val cx = fr.centerX(); val cy = fr.centerY()
    val path = Path()
    val shape = m.i("shape"); val spikes = m.p("spikes"); val colored = m.p("colored") > 0.5f
    val way = if (m.p("reverse") > 0.5f) -1 else 1; val vertical = m.p("vertical") > 0.5f
    for (i in 0 until m.i("count")) {
        val x0 = rng.next(); val y0 = rng.next(); val ph = rng.next(); val br = rng.range(0.3f, 1f)
        var x = fr.left + x0 * fr.width(); var y = fr.top + y0 * fr.height()
        var r = size * (0.5f + br)
        var a = br
        when (motion) {
            1 -> {
                // flying through: each star comes from the middle, a whole number of times per loop
                val z = frac(ph + ctx.t * max(1, sp) * way)
                val ang = TAU * x0; val dist = z * z * fr.width() * 0.75f
                x = cx + cos(ang) * dist; y = cy + sin(ang) * dist
                r = size * (0.3f + 2f * z); a = (z * 3f).coerceAtMost(1f)
            }
            2 -> {
                val moved = ctx.t * max(1, sp) * (0.5f + br).roundToInt().coerceAtLeast(1) * way
                if (vertical) y = fr.top + frac(y0 + moved) * fr.height() else x = fr.left + frac(x0 + moved) * fr.width()
            }
            else -> if (sp > 0) a *= 0.35f + 0.65f * (0.5f + 0.5f * sin(TAU * (sp * ctx.t + ph)))
        }
        paint.color = if (colored) Color.HSVToColor(floatArrayOf(hash01(i, m.i("seed"), 41) * 360f, 0.55f, 1f)) else col
        paint.alpha = (255 * a).roundToInt()
        when (shape) {
            1 -> { starPath(path, x, y, r * 2.2f); c.drawPath(path, paint) }
            2, 3 -> { path.reset(); MarkShapes.path(path, if (shape == 2) MarkShapes.STAR else MarkShapes.HEART, x, y, r * 2f); c.drawPath(path, paint) }
            else -> c.drawCircle(x, y, r, paint)
        }
        if (br > 0.85f && motion != 1 && spikes > 0f) {
            starPath(path, x, y, r * 4f * spikes)
            paint.alpha = (140 * a).roundToInt()
            c.drawPath(path, paint)
        }
    }
    return Effects.Out.DRAWN_NO_CLIP
}
