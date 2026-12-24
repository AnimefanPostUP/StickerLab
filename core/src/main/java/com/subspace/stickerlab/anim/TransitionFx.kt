package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

fun Effects.dissolve(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val (v, _) = revealOf(ctx.t, m.i("speed"), m.p("hold"))
    val g = 1f + m.p("grain") * 0.03f * ctx.unit
    val burn = m.i("kind") == 1
    val edge = m.p("edge") * 0.25f
    val col = m.c("color")
    val seed = m.i("seed")
    // the threshold runs a bit past both ends so the edge also clears
    val th = v * (1f + edge) - edge * 0.5f
    if (this is GpuEffects) GpuPixelOps.dissolve(burn, g, edge, col, seed, th, w, h)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val s = src[i]; val al = Px.a(s)
            if (al == 0) continue
            val n = if (burn) Px.fbm(x / (g * 6f), y / (g * 6f), seed) else hash01((x / g).toInt(), (y / g).toInt(), seed)
            when {
                n < th - edge -> dst[i] = s
                n < th -> {
                    val k = (th - n) / edge.coerceAtLeast(1e-4f)
                    dst[i] = if (burn) {
                        // charred just inside the burning edge, glowing at the edge itself
                        val glow = Px.lerp(col, 0xFFFFF0A0.toInt(), (1f - k) * 0.6f)
                        Px.withAlpha(Px.lerp(glow, Px.lerp(s, 0xFF201008.toInt(), 0.7f), k), al)
                    } else Px.withAlpha(Px.lerp(col, s, k), al)
                }
                else -> {}
            }
        }
    }
}

fun Effects.wipe(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val (v, _) = revealOf(ctx.t, m.i("speed"), m.p("hold"))
    ctx.layer.draw(c, 0f, 0f, null)
    if (v >= 0.999f) return Effects.Out.DRAWN
    val b = ctx.bounds
    val soft = m.p("soft").coerceIn(0.001f, 1f)
    val ang = Math.toRadians(m.p("angle").toDouble())
    val dx = cos(ang).toFloat(); val dy = sin(ang).toFloat()
    val cx = b.centerX(); val cy = b.centerY()
    val reach = hypot(b.width(), b.height()) / 2 + 2f
    val clear = Color.TRANSPARENT; val full = Color.BLACK
    paint.reset(); paint.isAntiAlias = true
    paint.shader = when (m.i("shape")) {
        1 -> {
            val e = (v * (1f + soft)).coerceIn(0f, 1f); val s0 = (e - soft).coerceIn(0f, 1f)
            SweepGradient(cx, cy, intArrayOf(full, full, clear, clear), floatArrayOf(0f, s0, e.coerceAtLeast(s0 + 0.0001f).coerceAtMost(1f), 1f)).also {
                it.setLocalMatrix(Matrix().apply { setRotate(m.p("angle") - 90f, cx, cy) })
            }
        }
        2 -> {
            val r = max(1f, reach * v * (1f + soft))
            RadialGradient(cx, cy, r, intArrayOf(full, full, clear), floatArrayOf(0f, (1f - soft).coerceIn(0f, 0.999f), 1f), Shader.TileMode.CLAMP)
        }
        3 -> {
            val n = m.i("blinds").coerceAtLeast(2)
            val period = reach * 2 / n
            val e = v * (1f + soft)
            LinearGradient(
                cx - dx * reach, cy - dy * reach, cx - dx * reach + dx * period, cy - dy * reach + dy * period,
                intArrayOf(full, full, clear, clear), floatArrayOf(0f, (e - soft).coerceIn(0f, 1f), e.coerceIn(0.0001f, 1f), 1f), Shader.TileMode.REPEAT,
            )
        }
        4 -> {
            // mirrored about the middle line: opens to both sides
            val e = v * (1f + soft)
            LinearGradient(
                cx, cy, cx + dx * reach, cy + dy * reach,
                intArrayOf(full, full, clear, clear), floatArrayOf(0f, (e - soft).coerceIn(0f, 1f), e.coerceIn(0.0001f, 1f), 1f), Shader.TileMode.MIRROR,
            )
        }
        else -> {
            val e = v * (1f + soft)
            LinearGradient(
                cx - dx * reach, cy - dy * reach, cx + dx * reach, cy + dy * reach,
                intArrayOf(full, full, clear, clear), floatArrayOf(0f, (e - soft).coerceIn(0f, 1f), e.coerceIn(0.0001f, 1f), 1f), Shader.TileMode.CLAMP,
            )
        }
    }
    paint.blendMode = BlendMode.DST_IN
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    paint.shader = null; paint.blendMode = null
    return Effects.Out.DRAWN
}

fun Effects.shatter(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val (v, _) = revealOf(ctx.t, m.i("speed"), m.p("hold"))
    val k = 1f - v
    if (k <= 0.001f) { ctx.layer.draw(c, 0f, 0f, null); return Effects.Out.DRAWN_NO_CLIP }
    val n = m.i("pieces").coerceIn(2, 12)
    val b = ctx.bounds
    val cw = b.width() / n; val chh = b.height() / n
    val seed = m.i("seed")
    val dist = m.p("amount") * 0.6f * ctx.unit
    val grav = m.p("gravity") * 0.5f * ctx.unit
    val spin = m.p("spin") * 360f
    val path = Path(); val mat = Matrix()
    paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
    paint.alpha = (255 * (1f - k * k)).roundToInt().coerceAtLeast(40)
    for (j in 0 until n) for (i in 0 until n) for (half in 0..1) {
        val x0 = b.left + i * cw; val y0 = b.top + j * chh
        path.reset()
        if (half == 0) { path.moveTo(x0, y0); path.lineTo(x0 + cw, y0); path.lineTo(x0, y0 + chh) }
        else { path.moveTo(x0 + cw, y0); path.lineTo(x0 + cw, y0 + chh); path.lineTo(x0, y0 + chh) }
        path.close()
        val px = x0 + cw * (if (half == 0) 0.33f else 0.67f); val py = y0 + chh * (if (half == 0) 0.33f else 0.67f)
        var ox = px - ctx.center.x; var oy = py - ctx.center.y
        val ol = hypot(ox, oy).coerceAtLeast(1f); ox /= ol; oy /= ol
        val r = hash01(i * 2 + half, j, seed)
        mat.reset()
        mat.postRotate(spin * (r - 0.5f) * 2f * k, px, py)
        mat.postTranslate(ox * dist * k * (0.6f + r), oy * dist * k * (0.6f + r) + grav * k * k)
        c.save()
        c.concat(mat)
        c.clipPath(path)
        ctx.layer.draw(c, 0f, 0f, paint)
        c.restore()
    }
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.disintegrate(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val (v, _) = revealOf(ctx.t, m.i("speed"), m.p("hold"))
    val k = 1f - v
    if (k <= 0.001f) { ctx.layer.draw(c, 0f, 0f, null); return Effects.Out.DRAWN_NO_CLIP }
    val g = max(1, (1f + m.p("grain") * 0.015f * ctx.unit).roundToInt())
    val ang = Math.toRadians(m.p("angle").toDouble())
    val dx = cos(ang).toFloat(); val dy = sin(ang).toFloat()
    val dist = m.p("amount") * 0.5f * ctx.unit
    val seed = m.i("seed")
    val b = ctx.bounds
    val ext = abs(dx) * b.width() + abs(dy) * b.height()
    return pixelOp(ctx, c, Effects.Out.DRAWN_NO_CLIP) { src, dst ->
        val sweep = k * 1.4f
        for (gy in 0 until (h + g - 1) / g) for (gx in 0 until (w + g - 1) / g) {
            val x0 = gx * g; val y0 = gy * g
            // the side the dust blows toward goes first
            val proj = (((x0 - b.left) * dx + (y0 - b.top) * dy) / ext.coerceAtLeast(1f)).let { if (dx + dy < 0) 1f + it else it }
            val order = 1f - proj.coerceIn(0f, 1f) + 0.35f * hash01(gx, gy, seed)
            val gone = ((sweep - order * 0.9f) / 0.5f).coerceIn(0f, 1f)
            val mx = (dx * dist * gone + (hash01(gx, gy, seed + 3) - 0.5f) * dist * 0.4f * gone).roundToInt()
            val my = (dy * dist * gone - dist * 0.25f * gone * gone + (hash01(gx, gy, seed + 5) - 0.5f) * dist * 0.4f * gone).roundToInt()
            val fade = 1f - gone
            if (fade <= 0f) continue
            for (yy in y0 until minOf(y0 + g, h)) for (xx in x0 until minOf(x0 + g, w)) {
                val s = src[yy * w + xx]; val al = Px.a(s)
                if (al == 0) continue
                val tx = xx + mx; val ty = yy + my
                if (tx !in 0 until w || ty !in 0 until h) continue
                dst[ty * w + tx] = Px.withAlpha(s, (al * fade).roundToInt())
            }
        }
    }
}

fun Effects.drawOn(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val (v, coming) = revealOf(ctx.t, m.i("speed"), m.p("hold"))
    // the outline takes the first 60 %, then the fill fades in
    val lineK = (v / 0.6f).coerceIn(0f, 1f)
    val fillK = ((v - 0.6f) / 0.4f).coerceIn(0f, 1f) * m.p("fill")
    val wd = max(1f, m.p("width") * 0.02f * ctx.unit)
    val mask = alphaMask(ctx.layer, 0f)
    val line = m.c("line")
    if (lineK > 0f) {
        c.save()
        // the part of the outline drawn so far: a growing wedge around the center
        val r = hypot(w.toFloat(), h.toFloat())
        val wedge = Path().apply {
            moveTo(ctx.center.x, ctx.center.y)
            arcTo(ctx.center.x - r, ctx.center.y - r, ctx.center.x + r, ctx.center.y + r, -90f, 360f * lineK * (if (coming) 1f else 1f), false)
            close()
        }
        if (lineK < 1f) c.clipPath(wedge)
        val steps = 16
        for (k in 0 until steps) {
            val a = TAU * k / steps
            drawTinted(c, mask, wd * cos(a), wd * sin(a), line, Color.alpha(line))
        }
        // only the ring: the inside is cut out again
        paint.reset(); paint.blendMode = BlendMode.DST_OUT
        ctx.layer.draw(c, 0f, 0f, paint)
        paint.blendMode = null
        c.restore()
    }
    if (fillK > 0f) {
        paint.reset(); paint.isFilterBitmap = true
        paint.alpha = (255 * fillK).roundToInt()
        ctx.layer.draw(c, 0f, 0f, paint)
    }
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.scanReveal(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val (v, _) = revealOf(ctx.t, m.i("speed"), m.p("hold"))
    val b = ctx.bounds
    val down = m.p("down") > 0.5f
    val y = if (down) b.top + b.height() * v else b.bottom - b.height() * v
    val col = m.c("color")
    c.save()
    if (down) c.clipRect(0f, 0f, w.toFloat(), y) else c.clipRect(0f, y, w.toFloat(), h.toFloat())
    ctx.layer.draw(c, 0f, 0f, null)
    // hologram tint near the line
    val holo = m.p("holo")
    if (holo > 0f && v < 0.999f) {
        val band = b.height() * 0.35f
        paint.reset()
        paint.shader = LinearGradient(0f, y, 0f, if (down) y - band else y + band, colorArgb(col, holo * 0.8f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        paint.blendMode = BlendMode.SRC_ATOP
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null; paint.blendMode = null
    }
    c.restore()
    val glow = m.p("glow")
    if (glow > 0f && v in 0.001f..0.999f) {
        val gh = 0.03f * ctx.unit * (0.3f + glow)
        paint.reset(); paint.isAntiAlias = true
        paint.shader = LinearGradient(0f, y - gh, 0f, y + gh, intArrayOf(Color.TRANSPARENT, colorArgb(col, glow), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        c.drawRect(b.left - gh, y - gh, b.right + gh, y + gh, paint)
        paint.shader = null
        paint.color = Color.WHITE; paint.alpha = (255 * glow).roundToInt()
        c.drawRect(b.left, y - 0.6f, b.right, y + 0.6f, paint)
    }
    return Effects.Out.DRAWN_NO_CLIP
}
