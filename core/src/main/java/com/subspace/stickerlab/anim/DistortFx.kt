package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

fun Effects.drip(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val len = m.p("amount") * 0.35f * ctx.unit
    if (len < 1f) return Effects.Out.NONE
    val dw = max(2f, (0.01f + m.p("width") * 0.06f) * ctx.unit)
    val sp = m.i("speed")
    val seed = m.i("seed")
    val dir = m.i("dir")
    return pixelOp(ctx, c, Effects.Out.DRAWN_NO_CLIP) { src, dst ->
        // a column = the line of pixels along the drip direction, k counting the way it runs
        val cols = if (dir >= 2) h else w
        val len0 = if (dir >= 2) w else h
        fun idx(x: Int, k: Int) = when (dir) {
            1 -> (h - 1 - k) * w + x
            2 -> x * w + (w - 1 - k)
            3 -> x * w + k
            else -> k * w + x
        }
        // every column's top (first visible pixel) and how far it runs down
        for (x in 0 until cols) {
            var top = -1
            for (y in 0 until len0) if (Px.a(src[idx(x, y)]) > 20) { top = y; break }
            if (top < 0) continue
            var bot = top
            for (y in len0 - 1 downTo top) if (Px.a(src[idx(x, y)]) > 20) { bot = y; break }
            val colH = (bot - top + 1).toFloat()
            // drips: smooth random bumps along x, each growing and shrinking at its own moment
            val n = Px.noise(x / dw, 0.5f, seed)
            val ph = Px.noise(x / dw, 7.5f, seed + 1)
            val grow = if (sp == 0) 1f else 0.5f - 0.5f * cos(TAU * (sp * ctx.t + ph))
            val extra = len * (n * n) * grow
            val stretch = 1f + extra / colH
            for (y in top until len0) {
                val sy = top + (y - top) / stretch
                if (sy > bot + 1) break
                dst[idx(x, y)] = when (dir) {
                    1 -> Px.sample(src, w, h, x + 0.5f, h - (sy + 0.5f))
                    2 -> Px.sample(src, w, h, w - (sy + 0.5f), x + 0.5f)
                    3 -> Px.sample(src, w, h, sy + 0.5f, x + 0.5f)
                    else -> Px.sample(src, w, h, x + 0.5f, sy + 0.5f)
                }
            }
        }
    }
}

fun Effects.heatHaze(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val amp = m.p("amount") * 0.015f * ctx.unit
    if (amp < 0.1f) return Effects.Out.NONE
    val f = (2f + m.p("detail") * 18f) / ctx.unit * TAU
    val ph = TAU * m.i("speed") * ctx.t
    val axis = m.i("axis")
    val ax = if (axis == 2) 0f else amp; val ay = if (axis == 1) 0f else amp
    if (this is GpuEffects) GpuPixelOps.heatHaze(ax, ay, f, ph, w, h, ctx.frame.left, ctx.frame.top)?.let { drawShader(ctx.layer, it, c); return Effects.Out.DRAWN_NO_CLIP }
    return pixelOp(ctx, c, Effects.Out.DRAWN_NO_CLIP) { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            val u = x - ctx.frame.left; val v = y - ctx.frame.top
            val dx = ax * sin(v * f + ph + 1.7f * sin(u * f * 0.37f - ph))
            val dy = ay * 0.6f * sin(u * f * 0.8f - ph + 0.9f * sin(v * f * 0.53f + ph))
            dst[y * w + x] = Px.sample(src, w, h, x + 0.5f + dx, y + 0.5f + dy)
        }
    }
}

fun Effects.pixelSort(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val sp = m.i("speed")
    val th = (m.p("threshold") + (if (sp == 0) 0f else 0.15f * sin(TAU * sp * ctx.t))).coerceIn(0f, 1f)
    val maxRun = max(2, (m.p("amount") * ctx.unit * 0.6f).roundToInt())
    val down = m.i("dir") == 1
    val rev = m.p("reverse") > 0.5f
    val by = m.i("by")
    fun key(c: Int): Float = when (by) {
        1 -> ((c shr 16) and 0xFF) / 255f
        2 -> ((c shr 8) and 0xFF) / 255f
        3 -> (c and 0xFF) / 255f
        4 -> {
            val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
            val hi = max(r, max(g, b)); if (hi == 0) 0f else (hi - min(r, min(g, b))) / hi.toFloat()
        }
        else -> Px.lum(c)
    }
    return pixelOp(ctx, c) { src, dst ->
        System.arraycopy(src, 0, dst, 0, src.size)
        val lines = if (down) w else h
        val n = if (down) h else w
        fun idx(l: Int, k: Int) = if (down) k * w + l else l * w + k
        val buf = IntArray(n)
        for (l in 0 until lines) {
            var k = 0
            while (k < n) {
                if (Px.a(src[idx(l, k)]) < 128 || Px.lum(src[idx(l, k)]) < th) { k++; continue }
                var e = k
                while (e < n && e - k < maxRun && Px.a(src[idx(l, e)]) >= 128 && Px.lum(src[idx(l, e)]) >= th) e++
                val cnt = e - k
                for (q in 0 until cnt) buf[q] = src[idx(l, k + q)]
                val sorted = buf.copyOf(cnt).sortedBy { if (rev) -key(it) else key(it) }
                for (q in 0 until cnt) dst[idx(l, k + q)] = sorted[q]
                k = e
            }
        }
    }
}

fun Effects.datamosh(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val base = ctx.drawBase ?: return Effects.Out.NONE
    ctx.layer.draw(c, 0f, 0f, null)
    val bs = max(4f, (0.02f + m.p("block") * 0.1f) * ctx.unit)
    val sp = m.i("speed").coerceAtLeast(1)
    val step = floor(ctx.t * sp).toInt()
    val back = 0.02f + m.p("smear") * 0.25f
    val seed = m.i("seed")
    val amt = m.p("amount")
    val b = ctx.bounds
    val shape = m.i("shape")
    val bw = if (shape == 1) bs * 4f else if (shape == 2) bs * 0.5f else bs
    val bh = if (shape == 2) bs * 4f else if (shape == 1) bs * 0.5f else bs
    paint.reset(); paint.isFilterBitmap = true
    var y = b.top - bh
    var j = 0
    while (y < b.bottom + bh) {
        var x = b.left - bw
        var i = 0
        while (x < b.right + bw) {
            if (hash01(i, j, step * 31 + seed) < amt * 0.6f) {
                // a block of an earlier frame, slid a little: the motion "smears" into it
                val ox = (hash01(i, j, step + 5) - 0.5f) * bw; val oy = (hash01(i, j, step + 9) - 0.5f) * bh
                c.save()
                c.clipRect(x, y, x + bw, y + bh)
                c.translate(ox, oy)
                base(frac(ctx.t - back * (1f + hash01(i, j, step))), c, paint)
                c.restore()
            }
            x += bw; i++
        }
        y += bh; j++
    }
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.slitScan(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val base = ctx.drawBase ?: return Effects.Out.NONE
    val n = m.i("slices").coerceIn(2, 64)
    val spread = m.p("amount") * 0.5f
    val dir = m.i("dir"); val profile = m.i("profile")
    paint.reset(); paint.isFilterBitmap = true
    val diag = hypot(w.toFloat(), h.toFloat())
    for (k in 0 until n) {
        c.save()
        when (dir) {
            0 -> c.clipRect(0f, h * k / n.toFloat(), w.toFloat(), h * (k + 1) / n.toFloat())
            1 -> c.clipRect(w * k / n.toFloat(), 0f, w * (k + 1) / n.toFloat(), h.toFloat())
            2 -> {
                // turned 45 degrees around the middle for the cut, then back for the picture
                c.rotate(45f, w / 2f, h / 2f)
                c.clipRect(w / 2f - diag, h / 2f - diag / 2f + diag * k / n, w / 2f + diag, h / 2f - diag / 2f + diag * (k + 1) / n)
                c.rotate(-45f, w / 2f, h / 2f)
            }
            else -> {
                val mid = ctx.center
                val outer = Path().apply { addCircle(mid.x, mid.y, diag * (k + 1) / n, Path.Direction.CW) }
                c.clipPath(outer)
                if (k > 0) c.clipOutPath(Path().apply { addCircle(mid.x, mid.y, diag * k / n, Path.Direction.CW) })
            }
        }
        val at = when (profile) {
            1 -> abs(2f * (k + 0.5f) / n - 1f)
            2 -> hash01(k, 7, 3)
            else -> k / n.toFloat()
        }
        base(frac(ctx.t - if (profile == 0) spread * k / n else spread * at), c, paint)
        c.restore()
    }
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.feedback(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val n = m.i("copies").coerceIn(1, 12)
    val zoom = m.p("zoom") * 0.3f
    val turn = m.p("turn") * 25f
    val fade = m.p("fade")
    val hue = m.p("hue") * 60f
    val sp = m.i("speed")
    // the copies flow outward: a whole step per loop · speed keeps it seamless
    val flow = frac(ctx.t * abs(sp)) * sign(sp.toFloat())
    val ctr = anchorOr(ctx, m, ctx.center)
    val mat = Matrix()
    val drift = m.p("drift") * 0.08f * ctx.unit
    val way = Math.toRadians(m.p("angle").toDouble())
    val stepX = cos(way).toFloat() * drift; val stepY = sin(way).toFloat() * drift
    val only = m.params[NodeCopies.PASS]?.toInt()
    for (i in n downTo 1) {
        val k = i - flow
        if (k <= 0f || (only != null && only != i)) continue
        val s = 1f + zoom * k
        paint.reset(); paint.isFilterBitmap = true
        val a = (1f - fade * k / (n + 1f)).coerceIn(0f, 1f) * (if (k > n - 1) (n - k).coerceIn(0f, 1f) else 1f) * (k.coerceAtMost(1f))
        paint.alpha = (255 * a).roundToInt()
        if (hue != 0f) paint.colorFilter = ColorMatrixColorFilter(ColorMatrices.hueRotation(hue * k))
        mat.reset(); mat.postScale(s, s, ctr.x, ctr.y); mat.postRotate(turn * k, ctr.x, ctr.y)
        if (drift > 0f) mat.postTranslate(stepX * k, stepY * k)
        ctx.layer.draw(c, mat, paint)
    }
    paint.colorFilter = null
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.polar(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val b = ctx.bounds
    val inverse = m.i("kind") == 1
    val rad = max(4f, (0.2f + m.p("zoom") * 0.8f) * max(b.width(), b.height()) * 0.6f)
    val rot = TAU * m.i("speed") * ctx.t + Math.toRadians(m.p("angle").toDouble()).toFloat()
    val wraps = m.i("wraps").coerceIn(1, 6)
    val cx = ctx.center.x; val cy = ctx.center.y
    val bw = max(1f, b.width()); val bh = max(1f, b.height())
    if (this is GpuEffects) GpuPixelOps.polar(inverse, b, rad, rot, cx, cy, wraps, w, h)?.let { drawShader(ctx.layer, it, c); return Effects.Out.DRAWN_NO_CLIP }
    return pixelOp(ctx, c, Effects.Out.DRAWN_NO_CLIP) { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            val sx: Float; val sy: Float
            if (!inverse) {
                val dx = x + 0.5f - cx; val dy = y + 0.5f - cy
                val r = hypot(dx, dy) / rad
                if (r > 1f) continue
                var th = frac((atan2(dy, dx) + rot) / TAU + 0.25f)
                if (wraps > 1) th = frac(th * wraps)
                // the bottom of the picture becomes the center: the ground of a tiny planet
                sx = b.left + th * bw; sy = b.bottom - r * bh
            } else {
                if (x < b.left || x > b.right || y < b.top || y > b.bottom) continue
                val th = (x - b.left) / bw * TAU / wraps - rot
                val r = (b.bottom - y) / bh * rad
                sx = cx + r * cos(th); sy = cy + r * sin(th)
            }
            dst[y * w + x] = Px.sample(src, w, h, sx, sy)
        }
    }
}

fun Effects.perspective(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val sp = m.i("speed")
    val k = m.p("amount") * (if (sp == 0) 1f else sin(TAU * sp * ctx.t))
    val b = ctx.bounds
    val l = b.left; val t = b.top; val r = b.right; val bt = b.bottom
    val src = floatArrayOf(l, t, r, t, r, bt, l, bt)
    val taper = m.p("taper"); val flat = m.p("flat")
    val dst = if (m.i("axis") == 0) {
        // the top recedes: narrower and lower
        val inset = b.width() * 0.3f * k * taper; val drop = b.height() * 0.25f * abs(k) * flat
        if (k >= 0) floatArrayOf(l + inset, t + drop, r - inset, t + drop, r, bt, l, bt)
        else floatArrayOf(l, t, r, t, r + inset, bt - drop, l - inset, bt - drop)
    } else {
        val inset = b.height() * 0.3f * k * taper; val shift = b.width() * 0.2f * abs(k) * flat
        if (k >= 0) floatArrayOf(l, t, r - shift, t + inset, r - shift, bt - inset, l, bt)
        else floatArrayOf(l + shift, t - inset, r, t, r, bt, l + shift, bt + inset)
    }
    val mat = Matrix()
    if (!mat.setPolyToPoly(src, 0, dst, 0, 4)) return Effects.Out.NONE
    paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
    ctx.layer.draw(c, mat, paint)
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.rollingShutter(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val a = m.p("amount") * 0.12f * ctx.unit
    if (a < 0.2f) return Effects.Out.NONE
    val ph = TAU * m.i("speed") * ctx.t
    val jello = m.p("jello") > 0.5f
    val cols = m.i("axis") == 1
    val waves = m.i("waves").toFloat()
    val cy = if (cols) ctx.center.x else ctx.center.y
    val from = if (cols) ctx.frame.left else ctx.frame.top; val long = max(1f, if (cols) ctx.frame.width() else ctx.frame.height())
    if (this is GpuEffects) GpuPixelOps.rollingShutter(a, ph, jello, cy, cols, waves, w, h, from, long)?.let { drawShader(ctx.layer, it, c); return Effects.Out.DRAWN_NO_CLIP }
    return pixelOp(ctx, c, Effects.Out.DRAWN_NO_CLIP) { src, dst ->
        val lines = if (cols) w else h
        for (l in 0 until lines) {
            val rel = (l - cy) / long
            var d = a * rel * sin(ph)
            if (jello) d += a * 0.25f * sin(TAU * waves * (l - from) / long + 2f * ph)
            if (cols) for (y in 0 until h) dst[y * w + l] = Px.sample(src, w, h, l + 0.5f, y + 0.5f - d)
            else for (x in 0 until w) dst[l * w + x] = Px.sample(src, w, h, x + 0.5f - d, l + 0.5f)
        }
    }
}

fun Effects.tile(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val n = m.i("count").coerceIn(2, 16)
    val fr = ctx.frame
    val cell = max(fr.width(), fr.height()) / n
    val b = ctx.bounds
    val k = cell / max(1f, max(b.width(), b.height())) * (1f - m.p("gap") * 0.6f)
    val ang = Math.toRadians(m.p("angle").toDouble())
    val shift = frac(ctx.t * abs(m.i("speed"))) * sign(m.i("speed").toFloat()) * cell
    val mirror = m.p("mirror") > 0.5f
    val layout = m.i("layout"); val tilt = m.p("tilt")
    // only whole cells land back on the grid: the angle snaps to the nearest of its 8 directions
    fun step(v: Double) = if (v > 0.38) 1 else if (v < -0.38) -1 else 0
    // offset layouts repeat every two rows (columns): scroll twice as far that way to stay seamless
    var stepX = step(cos(ang)) * (if (layout == 2) 2 else 1); var stepY = step(sin(ang)) * (if (layout == 1) 2 else 1)
    // so do mirrored copies when an odd number of cells would swap the mirrored ones
    if (mirror && (stepX + stepY) % 2 != 0) { stepX *= 2; stepY *= 2 }
    val mx = stepX * shift; val my = stepY * shift
    val extra = max(0, max(abs(stepX), abs(stepY)) - 1) + (if (layout == 0) 0 else 1)
    val mat = Matrix()
    paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
    for (j in -1 - extra..n + extra) for (i in -1 - extra..n + extra) {
        val ox = if (layout == 1 && j and 1 != 0) 0.5f else 0f; val oy = if (layout == 2 && i and 1 != 0) 0.5f else 0f
        val cx = fr.left + (i + 0.5f + ox) * cell + mx; val cy = fr.top + (j + 0.5f + oy) * cell + my
        mat.reset()
        mat.postTranslate(-ctx.center.x, -ctx.center.y)
        val flip = if (mirror && (i + j) % 2 != 0) -1f else 1f
        mat.postScale(k * flip, k)
        if (tilt != 0f) mat.postRotate(tilt)
        mat.postTranslate(cx, cy)
        ctx.layer.draw(c, mat, paint)
    }
    return Effects.Out.DRAWN_NO_CLIP
}

fun Effects.displace(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val amp = m.p("amount") * 0.05f * ctx.unit
    if (amp < 0.2f) return Effects.Out.NONE
    val sc = (0.04f + m.p("scale") * 0.4f) * ctx.unit
    val sp = m.i("speed")
    val ph = TAU * sp * ctx.t
    val kind = m.i("pattern")
    val cx = ctx.center.x; val cy = ctx.center.y
    val turn = Math.toRadians(m.p("angle").toDouble())
    val tc = cos(turn).toFloat(); val ts = sin(turn).toFloat()
    // the pattern itself, turned and stretched
    val pt = Math.toRadians(m.p("turn").toDouble())
    val pc = cos(pt).toFloat(); val ps = sin(pt).toFloat(); val wide = m.p("stretch"); val spokes = m.i("spokes").toFloat()
    if (this is GpuEffects) GpuPixelOps.displace(amp, sc, ph, kind, cx, cy, w, h, ctx.frame.left, ctx.frame.top, tc, ts, pc, ps, wide, spokes)?.let { drawShader(ctx.layer, it, c); return Effects.Out.DRAWN_NO_CLIP }
    return pixelOp(ctx, c, Effects.Out.DRAWN_NO_CLIP) { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            val lx = x - ctx.frame.left; val ly = y - ctx.frame.top
            val u = (lx * pc + ly * ps) / sc / wide; val v = (ly * pc - lx * ps) / sc
            val (px, py) = when (kind) {
                1 -> {
                    // looping noise: moved around a circle in noise space
                    val ox = cos(ph) * 1.5f; val oy = sin(ph) * 1.5f
                    (Px.fbm(u + ox, v + oy, 3) * 2f - 1f) to (Px.fbm(u + 11f + ox, v - 7f + oy, 9) * 2f - 1f)
                }
                2 -> sign(sin(TAU * v + ph)) to 0f
                3 -> {
                    val d = hypot(x - cx, y - cy) / sc
                    val s = sin(TAU * d - ph)
                    val l = max(1f, hypot(x - cx, y - cy))
                    s * (x - cx) / l to s * (y - cy) / l
                }
                4 -> (if ((floor(u + ph / TAU).toInt() + floor(v).toInt()) % 2 == 0) 1f else -1f) to 0f
                // cells: each square of the grid swells and shrinks like a little lens
                5 -> sin(ph + TAU * 0.25f).let { s -> (u - floor(u) - 0.5f) * 2f * s to (v - floor(v) - 0.5f) * 2f * s }
                // spokes: turned one way and the other in wedges around the middle
                6 -> {
                    val l = max(1f, hypot(x - cx, y - cy))
                    val s = sin(atan2(y - cy, x - cx) * spokes + ph)
                    -s * (y - cy) / l to s * (x - cx) / l
                }
                else -> sin(TAU * v + ph) to cos(TAU * u + ph)
            }
            dst[y * w + x] = Px.sample(src, w, h, x + 0.5f + (px * tc - py * ts) * amp, y + 0.5f + (px * ts + py * tc) * amp)
        }
    }
}
