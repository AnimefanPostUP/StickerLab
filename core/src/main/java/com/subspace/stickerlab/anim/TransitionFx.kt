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
    // a sweeping order is mixed into the grain noise (CPU only)
    val order = m.i("order")
    val b = ctx.bounds
    if (this is GpuEffects && order == 0) GpuPixelOps.dissolve(burn, g, edge, col, seed, th, w, h)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val s = src[i]; val al = Px.a(s)
            if (al == 0) continue
            var n = if (burn) Px.fbm(x / (g * 6f), y / (g * 6f), seed) else hash01((x / g).toInt(), (y / g).toInt(), seed)
            if (order != 0) {
                val bw = max(1f, b.width()); val bh = max(1f, b.height())
                // the part with the lowest number shows first
                val key = when (order) {
                    1 -> (b.bottom - y) / bh
                    2 -> hypot(x - b.centerX(), y - b.centerY()) / (hypot(bw, bh) / 2f)
                    else -> (x - b.left) / bw
                }.coerceIn(0f, 1f)
                n = n * 0.3f + key * 0.7f
            }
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
    val (shown, coming) = revealOf(ctx.t, m.i("speed"), m.p("hold"))
    ctx.layer.draw(c, 0f, 0f, null)
    if (shown >= 0.999f) return Effects.Out.DRAWN
    // "Moving on": the edge sweeps the same way again and takes the element with it
    val onward = m.i("exit") == 1 && !coming
    val v = if (onward) 1f - shown else shown
    if (onward && v <= 0.001f) return Effects.Out.DRAWN
    val b = ctx.bounds
    val soft = m.p("soft").coerceIn(0.001f, 1f)
    val ang = Math.toRadians(m.p("angle").toDouble())
    val dx = cos(ang).toFloat(); val dy = sin(ang).toFloat()
    val cx = b.centerX(); val cy = b.centerY()
    val reach = hypot(b.width(), b.height()) / 2 + 2f
    val clear = if (onward) Color.BLACK else Color.TRANSPARENT; val full = if (onward) Color.TRANSPARENT else Color.BLACK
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
    val shape = m.i("shape")
    val cols = if (shape == 3) 1 else n; val rows = if (shape == 2) 1 else n
    val pw = if (shape == 3) b.width() else if (shape == 2) b.width() / (n * n) else cw
    val ph = if (shape == 2) b.height() else if (shape == 3) b.height() / (n * n) else chh
    val across = if (shape == 2) n * n else cols
    val downs = if (shape == 3) n * n else rows
    paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
    paint.alpha = (255 * (1f - k * k)).roundToInt().coerceAtLeast(40)
    for (j in 0 until downs) for (i in 0 until across) for (half in 0..(if (shape == 0) 1 else 0)) {
        val x0 = b.left + i * pw; val y0 = b.top + j * ph
        path.reset()
        if (shape != 0) path.addRect(x0, y0, x0 + pw, y0 + ph, Path.Direction.CW)
        else if (half == 0) { path.moveTo(x0, y0); path.lineTo(x0 + cw, y0); path.lineTo(x0, y0 + chh) }
        else { path.moveTo(x0 + cw, y0); path.lineTo(x0 + cw, y0 + chh); path.lineTo(x0, y0 + chh) }
        path.close()
        val px = if (shape != 0) x0 + pw * 0.5f else x0 + cw * (if (half == 0) 0.33f else 0.67f)
        val py = if (shape != 0) y0 + ph * 0.5f else y0 + chh * (if (half == 0) 0.33f else 0.67f)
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
    val lift = m.p("gravity"); val tint = m.p("tint"); val dust = m.c("color")
    return pixelOp(ctx, c, Effects.Out.DRAWN_NO_CLIP) { src, dst ->
        val sweep = k * 1.4f
        for (gy in 0 until (h + g - 1) / g) for (gx in 0 until (w + g - 1) / g) {
            val x0 = gx * g; val y0 = gy * g
            // the side the dust blows toward goes first
            val proj = (((x0 - b.left) * dx + (y0 - b.top) * dy) / ext.coerceAtLeast(1f)).let { if (dx + dy < 0) 1f + it else it }
            val order = 1f - proj.coerceIn(0f, 1f) + 0.35f * hash01(gx, gy, seed)
            val gone = ((sweep - order * 0.9f) / 0.5f).coerceIn(0f, 1f)
            val mx = (dx * dist * gone + (hash01(gx, gy, seed + 3) - 0.5f) * dist * 0.4f * gone).roundToInt()
            val my = (dy * dist * gone + dist * lift * gone * gone + (hash01(gx, gy, seed + 5) - 0.5f) * dist * 0.4f * gone).roundToInt()
            val fade = 1f - gone
            if (fade <= 0f) continue
            for (yy in y0 until minOf(y0 + g, h)) for (xx in x0 until minOf(x0 + g, w)) {
                val s = src[yy * w + xx]; val al = Px.a(s)
                if (al == 0) continue
                val tx = xx + mx; val ty = yy + my
                if (tx !in 0 until w || ty !in 0 until h) continue
                val col = if (tint > 0f && gone > 0f) Px.lerp(s, dust, tint * (gone * 3f).coerceAtMost(1f)) else s
                dst[ty * w + tx] = Px.withAlpha(col, (al * fade).roundToInt())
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
            val start = m.p("start"); val way = m.i("way")
            val sweep = 360f * lineK * (if (way == 1) -1f else 1f)
            // both ways: the wedge grows to both sides of the start
            arcTo(ctx.center.x - r, ctx.center.y - r, ctx.center.x + r, ctx.center.y + r, if (way == 2) start - sweep / 2f else start, sweep, false)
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
    val side = m.i("axis") == 1
    // sideways: drawn as if upright, in a canvas turned a quarter around the element's middle
    val y = if (down) (if (side) b.centerY() - b.width() / 2f + b.width() * v else b.top + b.height() * v)
    else (if (side) b.centerY() + b.width() / 2f - b.width() * v else b.bottom - b.height() * v)
    val col = m.c("color")
    val cx = b.centerX(); val cy = b.centerY()
    val len = if (side) b.width() else b.height()
    val far = (w + h).toFloat()
    c.save()
    if (side) { c.rotate(-90f, cx, cy) }
    if (down) c.clipRect(-far, -far, far, y) else c.clipRect(-far, y, far, far)
    if (side) { c.save(); c.rotate(90f, cx, cy) }
    ctx.layer.draw(c, 0f, 0f, null)
    if (side) c.restore()
    // hologram tint near the line
    val holo = m.p("holo")
    if (holo > 0f && v < 0.999f) {
        val band = len * 0.35f
        paint.reset()
        paint.shader = LinearGradient(0f, y, 0f, if (down) y - band else y + band, colorArgb(col, holo * 0.8f), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        paint.blendMode = BlendMode.SRC_ATOP
        c.drawRect(-far, -far, far, far, paint)
        paint.shader = null; paint.blendMode = null
    }
    val lines = m.p("lines")
    if (lines > 0f && v < 0.999f) {
        val gap = max(2f, 0.02f * ctx.unit)
        paint.reset(); paint.color = colorArgb(col, lines * 0.6f); paint.blendMode = BlendMode.SRC_ATOP
        var ly = cy - len
        while (ly < cy + len) { c.drawRect(-far, ly, far, ly + gap * 0.4f, paint); ly += gap }
        paint.blendMode = null
    }
    c.restore()
    val glow = m.p("glow")
    if (glow > 0f && v in 0.001f..0.999f) {
        val gh = 0.03f * ctx.unit * (0.3f + glow)
        val half = (if (side) b.height() else b.width()) / 2f
        val left = if (side) cx - half else b.left; val right = if (side) cx + half else b.right
        c.save()
        if (side) c.rotate(-90f, cx, cy)
        paint.reset(); paint.isAntiAlias = true
        paint.shader = LinearGradient(0f, y - gh, 0f, y + gh, intArrayOf(Color.TRANSPARENT, colorArgb(col, glow), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        c.drawRect(left - gh, y - gh, right + gh, y + gh, paint)
        paint.shader = null
        paint.color = Color.WHITE; paint.alpha = (255 * glow).roundToInt()
        c.drawRect(left, y - 0.6f, right, y + 0.6f, paint)
        c.restore()
    }
    return Effects.Out.DRAWN_NO_CLIP
}
