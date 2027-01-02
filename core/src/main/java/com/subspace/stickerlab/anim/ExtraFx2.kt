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
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.ExtraSpecs
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamPick
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// The later settings ([ExtraSpecs]) of the effects that distort, come and go, and change the look: see [drawExtra].

private fun dir(deg: Float): PointF { val a = Math.toRadians(deg.toDouble()); return PointF(cos(a).toFloat(), sin(a).toFloat()) }
private val BLACK = 0xFF000000.toInt()
private fun Effects.all(c: Canvas, p: Paint) = c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
private fun fresh(type: EffectType, vararg kv: Pair<String, Number>) = Effect("x", type, params = kv.associate { it.first to it.second.toFloat() })

// ---- distortion -------------------------------------------------------------------------------------------

internal fun Effects.displaceExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val u = ctx.unit
    val amp = m.p("amount") * 0.05f * u
    if (amp < 0.2f) return Effects.Out.NONE
    val push = dir(m.p("angle")); val pat = dir(m.p("turn")); val split = m.p("split")
    fun q(k: Float) = floatArrayOf(
        amp * k, (0.04f + m.p("scale") * 0.4f) * u, TAU * m.i("speed") * ctx.t, m.i("pattern").toFloat(), ctx.center.x, ctx.center.y, ctx.frame.left, ctx.frame.top, push.x, push.y, pat.x, pat.y,
        m.p("stretch"), m.p("spokes"), m.p("push"), m.p("detail"), m.p("light"), if (m.p("band") > 0f) 1f - 0.9f * m.p("band") else 0f, 0.5f + 0.5f * m.p("bandAt"), max(1f, ctx.frame.height()),
    )
    if (split > 0f) apart(c) { cc, k -> warped(ctx.layer, ExtraKernels.Warp.PUSH, q(1f + k * split * 0.7f), cc) } else warped(ctx.layer, ExtraKernels.Warp.PUSH, q(1f), c)
    return Effects.Out.DRAWN_NO_CLIP
}

internal fun Effects.waveExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val amp = m.p("amount") * 0.06f * ctx.unit
    if (amp < 0.2f) return Effects.Out.NONE
    val hold = CoreMore.hold(m.i("fix"), ctx.bounds); val b = ctx.bounds
    warped(ctx.layer, ExtraKernels.Warp.SWELL, floatArrayOf(
        amp, (0.08f + m.p("length") * 0.9f) * ctx.unit, m.i("speed") * ctx.t, m.p("shape"), if (m.i("dir") == 3) 0f else m.p("dir"), m.p("second") * 0.6f, m.p("grow"), 0f, m.p("folds") * 0.4f,
        hold[0], hold[1], hold[2], b.left, max(1f, b.width()),
    ), c)
    return Effects.Out.DRAWN_NO_CLIP
}

internal fun Effects.glitchExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val n = m.i("speed").coerceAtLeast(1); val u = ctx.unit; val fr = ctx.frame
    val step = floor(ctx.t * n).toInt().mod(n)
    val seed = m.i("seed") * 7919 + step * 31 + ctx.seed
    val amt = m.p("amount"); val cols = m.i("dir") == 1; val mix = m.p("mix")
    val coarse = if (m.p("coarse") > 0f) made { blocks(ctx.layer, it, 2f + m.p("coarse") * 0.05f * u) } else null
    val tints = intArrayOf(0xFFFF0040.toInt(), 0xFF00FFFF.toInt(), 0xFF40FF00.toInt())
    val src = Rect(); val dst = Rect(); val p = Paint()
    val cut = made { cc ->
        val rng = Rng(seed); val long = if (cols) w else h; val one = (if (cols) fr.width() else fr.height()) / m.i("slices").coerceAtLeast(2)
        var at = 0
        while (at < long) {
            val wide = max(2, (one * rng.range(0.3f, 1.7f) * 2f.pow((rng.next() - 0.5f) * 5f * mix)).roundToInt()); val to = min(long, at + wide)
            val moved = rng.next() < amt
            val d = if (moved) (rng.range(-1f, 1f) * amt * 0.15f * u).roundToInt() else 0
            if (cols) { src.set(at, 0, to, h); dst.set(at, d, to, h + d) } else { src.set(0, at, w, to); dst.set(d, at, w + d, to) }
            p.colorFilter = if (moved && rng.next() < 0.35f) ColorMatrixColorFilter(ColorMatrices.toward(tints[(rng.next() * 3).toInt().coerceIn(0, 2)], 0.45f)) else null
            (if (moved && coarse != null) coarse else ctx.layer).draw(cc, src, dst, p)
            at = to
        }
        // squares in wrong colors, squares from somewhere else
        val rb = Rng(seed + 5077)
        fun square(): RectF { val bw = fr.width() * rb.range(0.05f, 0.22f); val bh = fr.height() * rb.range(0.02f, 0.1f); val x = rb.range(fr.left, fr.right - bw); val y = rb.range(fr.top, fr.bottom - bh); return RectF(x, y, x + bw, y + bh) }
        for (k in 0 until m.i("blocks")) {
            val r = square(); val how = rb.next()
            cc.save(); cc.clipRect(r)
            ctx.layer.draw(cc, 0f, 0f, Paint().also {
                it.colorFilter = ColorMatrixColorFilter(if (how < 0.35f) ColorMatrix(floatArrayOf(-1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f)) else ColorMatrices.hueRotation(if (how < 0.7f) 120f else 240f))
            })
            cc.restore()
        }
        for (k in 0 until m.i("stuck")) {
            val r = square(); val dx = rb.range(-0.3f, 0.3f) * u; val dy = rb.range(-0.12f, 0.12f) * u
            cc.save(); cc.clipRect(r); cc.drawRect(r, Paint().also { it.blendMode = BlendMode.CLEAR }); ctx.layer.draw(cc, dx, dy, null); cc.restore()
        }
    }
    val split = m.p("split")
    val whole = made { cc ->
        if (split > 0f) { val d = split * 0.04f * u * (0.5f + hash01(step, 7, seed)); apart(cc) { o, k -> cut.draw(o, k * d, 0f, null) } } else cut.draw(cc, 0f, 0f, null)
        if (m.p("lines") > 0f) stain(cc, fieldLayer(ctx.layer, ExtraKernels.Field.NOISELINES, floatArrayOf(max(1f, 0.004f * u), m.p("lines") * 0.4f, (seed.mod(997)).toFloat(), 0.12f * u)), -1, 0.75f, BlendMode.SRC_ATOP)
    }
    val band = m.p("band")
    if (band <= 0f) { whole.draw(c, 0f, 0f, null); return Effects.Out.DRAWN_NO_CLIP }
    // the rest stays calm; the band runs down once per loop
    val high = fr.height() * (1f - 0.88f * band); val y = fr.top - high + (fr.height() + high) * frac(ctx.t)
    c.save(); c.clipRect(0f, y, w.toFloat(), y + high); whole.draw(c, 0f, 0f, null); c.restore()
    c.save(); c.clipOutRect(0f, y, w.toFloat(), y + high); ctx.layer.draw(c, 0f, 0f, null); c.restore()
    return Effects.Out.DRAWN_NO_CLIP
}

internal fun Effects.pixelExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val stairs = m.i("stairs"); val u = ctx.unit; val shape = m.i("shape")
    var k = pulse(m.i("speed"), ctx.t)
    if (stairs > 0) k = (k * stairs).roundToInt() / stairs.toFloat()
    val block = 1f + m.p("amount") * k * 0.08f * u
    if (block < 1.5f) { ctx.layer.draw(c, 0f, 0f, null); return Effects.Out.DRAWN }
    val sw = max(1, (w / block).roundToInt()); val sh = max(1, (h / block).roundToInt()); val cw = w / sw.toFloat(); val ch = h / sh.toFloat()
    val cells: Layer = when (shape) {
        4 -> {
            // each square cut in two: one half takes its color from the lower left, one from the upper right
            fun side(dx: Float, dy: Float): Layer { val moved = made { ctx.layer.draw(it, dx, dy, null) }; return made { blocks(moved, it, block) } }
            val a = side(cw * 0.3f, -ch * 0.3f); val z = side(-cw * 0.3f, ch * 0.3f)
            val path = Path()
            for (j in 0 until sh) for (i in 0 until sw) {
                val x = i * cw; val y = j * ch
                if ((i + j) % 2 == 0) { path.moveTo(x, y); path.lineTo(x + cw, y + ch); path.lineTo(x, y + ch) } else { path.moveTo(x, y); path.lineTo(x + cw, y); path.lineTo(x, y + ch) }
                path.close()
            }
            made { cc -> z.draw(cc, 0f, 0f, null); cc.save(); cc.clipPath(path); cc.drawColor(0, BlendMode.CLEAR); a.draw(cc, 0f, 0f, null); cc.restore() }
        }
        5 -> {
            // twice as wide as high, every other row half a brick on
            fun rows(dx: Float): Layer {
                val thin = made { it.save(); it.scale(0.5f, 1f); ctx.layer.draw(it, dx, 0f, Paint(Paint.FILTER_BITMAP_FLAG)); it.restore() }
                val px = made { blocks(thin, it, block) }
                return made { it.save(); it.translate(-dx, 0f); it.scale(2f, 1f); px.draw(it, 0f, 0f, null); it.restore() }
            }
            val even = rows(0f); val odd = rows(cw)
            val path = Path(); for (j in 1 until sh step 2) path.addRect(0f, j * ch, w.toFloat(), (j + 1) * ch, Path.Direction.CW)
            made { cc -> even.draw(cc, 0f, 0f, null); cc.save(); cc.clipPath(path); cc.drawColor(0, BlendMode.CLEAR); odd.draw(cc, 0f, 0f, null); cc.restore() }
        }
        else -> only(ExtraSpecs.plain(m).with("amount" to m.p("amount") * k, "speed" to 0), ctx)
    }
    val few = m.i("colors")
    val seen = if (few >= 2) only(fresh(EffectType.POSTERIZE, "levels" to few), ctx, cells) else cells
    seen.draw(c, 0f, 0f, null)
    val bevel = m.p("bevel")
    if (bevel > 0f && shape != 1 && shape != 4) {
        val own = shape == 0 && m.p("gap") == 0f && m.p("turn") == 0f && m.p("wide") == 1f || shape == 5
        val d = dir(m.p("turn") + if (shape == 3) 45f else 0f); val free = !own && (m.p("turn") != 0f || m.p("wide") != 1f)
        for (sign in listOf(1f, -1f)) {
            val f = fieldLayer(ctx.layer, ExtraKernels.Field.BEVEL, floatArrayOf(if (own) cw else block + 1f, if (shape == 3) 0f else shape.toFloat(), d.x, d.y, if (own) 1f else m.p("wide"), if (free) ctx.center.x else 0f, if (free) ctx.center.y else 0f, sign, bevel * 0.7f))
            stain(c, f, if (sign > 0f) -1 else BLACK, 1f, BlendMode.SRC_ATOP)
        }
    }
    return Effects.Out.DRAWN
}

internal fun Effects.kaleidoExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val t = ctx.t; val u = ctx.unit
    val ctr = anchorOr(ctx, m, ctx.center)
    val zoom = m.p("zoom").coerceAtLeast(0.05f) * (1f + 0.4f * m.p("breathe") * sin(TAU * t)); val wan = m.p("wander") * 0.35f
    val sx = m.p("shift") + wan * cos(TAU * t); val sy = m.p("shiftY") + wan * sin(TAU * t)
    val spin = 360f * m.i("speed") * t; val tiles = m.i("tiles"); val hue = m.p("hueEach")
    val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    var out: Layer
    if (tiles == 0) {
        val n = m.i("segments").coerceIn(2, 48); val wedge = 360f / n; val base = m.p("angle")
        out = only(ExtraSpecs.plain(m).with("zoom" to zoom, "shift" to sx, "shiftY" to sy), ctx)
        val r = 2f * (w + h); val box = RectF(-r, -r, r, r)
        if (hue > 0f) {
            val o = out
            // two neighbors share a color step, so mirrored halves differ too
            out = made { cc ->
                for (k in 0 until n) {
                    cc.save(); cc.translate(ctr.x, ctr.y)
                    cc.clipPath(Path().apply { moveTo(0f, 0f); arcTo(box, base + k * wedge - 0.35f, wedge + 0.7f, false); close() })
                    cc.translate(-ctr.x, -ctr.y)
                    o.draw(cc, 0f, 0f, Paint(p).also { it.colorFilter = ColorMatrixColorFilter(ColorMatrices.hueRotation(360f * hue * k / n)) }); cc.restore()
                }
            }
        }
        val rings = m.i("rings")
        if (rings > 1) {
            val o = out; val one = max(2f, ctx.radius * 1.4f / rings)
            out = made { cc ->
                for (k in rings - 1 downTo 0) {
                    cc.save(); cc.clipPath(Path().apply { addCircle(ctr.x, ctr.y, if (k == rings - 1) r else one * (k + 1), Path.Direction.CW) })
                    cc.drawColor(0, BlendMode.CLEAR); cc.rotate((if (k % 2 == 0) 360f else -360f) * t + k * wedge / 2f, ctr.x, ctr.y); o.draw(cc, 0f, 0f, p); cc.restore()
                }
            }
        }
    } else {
        // the picture around the middle, turned and moved, mirrored on into every tile
        val s = max(8f, m.p("tile") * u); val turn = m.p("angle")
        val from = made { cc -> cc.translate(ctr.x, ctr.y); cc.rotate(spin); cc.scale(zoom, zoom); cc.translate(-ctr.x - sx * ctx.radius, -ctr.y - sy * ctx.radius); ctx.layer.draw(cc, 0f, 0f, p) }
        val far = hypot(w.toFloat(), h.toFloat())
        out = made { cc ->
            cc.translate(ctr.x, ctr.y); cc.rotate(turn)
            if (tiles == 1) {
                val n = min(24, ceil(far / s).toInt())
                for (j in -n..n) for (i in -n..n) {
                    val x = i * s; val y = j * s
                    if (hypot(x, y) > far) continue
                    cc.save(); cc.translate(x, y); cc.clipRect(-s / 2 - 0.3f, -s / 2 - 0.3f, s / 2 + 0.3f, s / 2 + 0.3f)
                    cc.scale(if (i.mod(2) == 0) 1f else -1f, if (j.mod(2) == 0) 1f else -1f); from.draw(cc, -ctr.x, -ctr.y, p); cc.restore()
                }
            } else {
                // corners in three colors: every triangle takes the picture with its corners on the first one's
                val hi = s * 0.8660254f; val n = min(28, ceil(far / hi).toInt())
                fun vx(i: Int, j: Int) = (i + j * 0.5f) * s
                fun vy(j: Int) = j * hi
                val home = floatArrayOf(-s / 2, hi / 3, s / 2, hi / 3, 0f, -hi * 2 / 3)
                val mat = Matrix(); val src = FloatArray(6); val dst = FloatArray(6); val path = Path()
                for (j in -n..n) for (i in -n - n / 2..n + n / 2) for (up in 0..1) {
                    val c0 = if (up == 0) intArrayOf(i, j, i + 1, j, i, j + 1) else intArrayOf(i + 1, j, i + 1, j + 1, i, j + 1)
                    var mx = 0f; var my = 0f
                    for (k in 0..2) { val x = vx(c0[k * 2], c0[k * 2 + 1]); val y = vy(c0[k * 2 + 1]); dst[k * 2] = x; dst[k * 2 + 1] = y; mx += x / 3; my += y / 3; val col = (c0[k * 2] - c0[k * 2 + 1]).mod(3); src[k * 2] = home[col * 2]; src[k * 2 + 1] = home[col * 2 + 1] }
                    if (hypot(mx, my) > far * 0.75f) continue
                    if (!mat.setPolyToPoly(src, 0, dst, 0, 3)) continue
                    path.rewind()
                    // a little over its edge, against hairlines
                    for (k in 0..2) { val x = mx + (dst[k * 2] - mx) * (1f + 1.2f / s); val y = my + (dst[k * 2 + 1] - my) * (1f + 1.2f / s); if (k == 0) path.moveTo(x, y) else path.lineTo(x, y) }
                    path.close()
                    cc.save(); cc.clipPath(path); cc.concat(mat); from.draw(cc, -ctr.x, -ctr.y, p); cc.restore()
                }
            }
        }
    }
    val twist = m.p("twist")
    if (twist != 0f) out = only(fresh(EffectType.TWIRL, "angle" to twist * 300f, "radius" to 1f, "speed" to 0).copy(anchor = m.anchor), ctx, out)
    out.draw(c, 0f, 0f, null)
    return Effects.Out.DRAWN_NO_CLIP
}

// ---- in and out ---------------------------------------------------------------------------------------------

internal fun Effects.wipeExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val (shown, coming) = revealOf(ctx.t, m.i("speed"), m.p("hold"))
    ctx.layer.draw(c, 0f, 0f, null)
    if (shown >= 0.999f) return Effects.Out.DRAWN
    val onward = m.i("exit") == 1 && !coming
    val v = if (onward) 1f - shown else shown
    if (onward && v <= 0.001f) return Effects.Out.DRAWN
    val b = ctx.bounds; val u = ctx.unit
    val soft = m.p("soft").coerceIn(0.002f, 1f); val reach = hypot(b.width(), b.height()) / 2 + 2f
    val many = m.i("many").coerceIn(1, 8)
    val ctr = if (many > 1) PointF(b.centerX(), b.centerY()) else anchorOr(ctx, m, PointF(b.centerX(), b.centerY()))
    val off = hypot(ctr.x - b.centerX(), ctr.y - b.centerY())
    val open = ParamPick.of(m.p("open"))
    val rim = m.i("rim"); val edge = m.p("rimSize"); val line = m.p("line")
    val d = dir(m.p("angle"))
    var ring: Layer? = null
    var mask: Layer
    if (open != null) {
        // the shape grows until it covers all: small ones go further beyond
        val r = max(0.5f, (reach + off) * 3.2f * v * v.coerceAtLeast(0.2f))
        val path = Path(); OwnShape.path(path, open, ctr.x, ctr.y, r, Math.toRadians(m.p("angle").toDouble()).toFloat())
        val hard = made { cc -> if (v > 0.002f) cc.drawPath(path, colored(-1)); if (v > 0.93f) cc.drawColor(colorArgb(-1, (v - 0.93f) / 0.07f)) }
        val shaped = if (rim == 0) hard else made { warped(hard, ExtraKernels.Warp.BOIL, floatArrayOf(edge * 0.09f * u, max(3f, (if (rim == 3) 0.02f else 0.06f) * u), 4f), it) }
        mask = softened(shaped, soft * 0.25f * u)
        if (line > 0f && v in 0.002f..0.93f) ring = made { val wd = 1f + line * 0.05f * u; stain(it, fieldLayer(shaped, ExtraKernels.Field.RIM, floatArrayOf(wd * 0.4f, wd * 0.3f), wd + 2f), -1) }
    } else {
        val kind = m.i("shape"); val px = max(3f, (0.015f + edge * 0.12f) * u); val amt = if (rim == 0) 0f else (0.02f + 0.12f * edge) * if (kind == 3) 1.6f else 1f
        // all around the ring a whole number of waves
        val round = max(1f, (TAU * reach * 0.5f / px).roundToInt().toFloat()) * px
        fun q(mode: Float, p: Float) = floatArrayOf(p, soft, kind.toFloat(), d.x, d.y, ctr.x, ctr.y, reach + off, m.i("blinds").coerceAtLeast(2).toFloat(), amt, rim.toFloat(), px, 3f, mode, max(0.004f, line * 0.09f), 1f, 1f, frac((m.p("angle") - 90f) / 360f), round, 0f)
        mask = fieldLayer(ctx.layer, ExtraKernels.Field.REVEAL, q(0f, v))
        if (line > 0f) ring = fieldLayer(ctx.layer, ExtraKernels.Field.REVEAL, q(1f, v))
    }
    if (many > 1) {
        // the whole thing small, side by side
        val s = 1f / many
        fun spread(l: Layer) = made { cc -> for (j in 0 until many) for (i in 0 until many) {
            val x = b.left + i * b.width() * s; val y = b.top + j * b.height() * s
            cc.save(); cc.clipRect(x - 0.3f, y - 0.3f, x + b.width() * s + 0.3f, y + b.height() * s + 0.3f)
            l.draw(cc, Matrix().apply { setScale(s, s); postTranslate(x - b.left * s, y - b.top * s) }, paintOf()); cc.restore()
        } }
        mask = spread(mask); ring = ring?.let { spread(it) }
    }
    cutTo(c, mask, out = onward)
    ring?.let { stain(c, it, m.c("lineColor"), 1f, BlendMode.SRC_ATOP) }
    return Effects.Out.DRAWN
}

private class Piece(val path: Path, val x: Float, val y: Float, val id: Int)

private fun pieces(m: Effect, ctx: EffectContext, at: PointF): List<Piece> {
    val b = ctx.bounds; val n = m.i("pieces").coerceIn(2, 12); val seed = m.i("seed"); val out = ArrayList<Piece>()
    fun poly(vararg p: Float): Path = Path().apply { moveTo(p[0], p[1]); for (k in 2 until p.size step 2) lineTo(p[k], p[k + 1]); close() }
    fun add(path: Path, x: Float, y: Float) { out += Piece(path, x, y, out.size) }
    val cw = b.width() / n; val ch = b.height() / n
    when (m.i("shape")) {
        1 -> for (j in 0 until n) for (i in 0 until n) { val x = b.left + i * cw; val y = b.top + j * ch; add(poly(x, y, x + cw, y, x + cw, y + ch, x, y + ch), x + cw / 2, y + ch / 2) }
        2 -> { val s = b.width() / (n * n); for (i in 0 until n * n) { val x = b.left + i * s; add(poly(x, b.top, x + s, b.top, x + s, b.bottom, x, b.bottom), x + s / 2, b.centerY()) } }
        3 -> { val s = b.height() / (n * n); for (i in 0 until n * n) { val y = b.top + i * s; add(poly(b.left, y, b.right, y, b.right, y + s, b.left, y + s), b.centerX(), y + s / 2) } }
        4 -> {
            // cracks running out from the point, with uneven rings across them
            val rays = n + 4; val rings = n / 2 + 2; val far = hypot(b.width(), b.height()) + hypot(at.x - b.centerX(), at.y - b.centerY())
            fun a(s: Int) = TAU * (s.mod(rays) + (hash01(s.mod(rays), 1, seed) - 0.5f) * 0.6f) / rays
            fun p(r: Int, s: Int): PointF {
                val k = if (r == 0) 0f else if (r == rings) 1f else (r / rings.toFloat()).pow(1.9f) * (0.75f + 0.5f * hash01(r, s.mod(rays), seed + 3))
                return PointF(at.x + cos(a(s)) * far * k, at.y + sin(a(s)) * far * k)
            }
            for (r in 0 until rings) for (s in 0 until rays) {
                val p0 = p(r, s); val p1 = p(r, s + 1); val p2 = p(r + 1, s + 1); val p3 = p(r + 1, s)
                val path = if (r == 0) poly(at.x, at.y, p2.x, p2.y, p3.x, p3.y) else poly(p0.x, p0.y, p1.x, p1.y, p2.x, p2.y, p3.x, p3.y)
                // (the outer ones reach far beyond the picture: turned about the part in it)
                val x = ((p0.x + p1.x + p2.x + p3.x) / 4).coerceIn(b.left, b.right); val y = ((p0.y + p1.y + p2.y + p3.y) / 4).coerceIn(b.top, b.bottom)
                add(path, x, y)
            }
        }
        5 -> {
            val r = max(cw, ch) / 1.7320508f; val dx = r * 1.7320508f; val dy = r * 1.5f
            for (j in 0..ceil(b.height() / dy).toInt()) for (i in 0..ceil(b.width() / dx).toInt()) {
                val x = b.left + (i + if (j % 2 == 1) 0.5f else 0f) * dx; val y = b.top + j * dy
                add(Path().apply { for (k in 0..5) { val a = TAU * (k + 0.5f) / 6f; val px = x + cos(a) * r * 1.004f; val py = y + sin(a) * r * 1.004f; if (k == 0) moveTo(px, py) else lineTo(px, py) }; close() }, x, y)
            }
        }
        6 -> for (j in 0 until n) for (i in 0 until n) {
            val x = b.left + i * cw; val y = b.top + j * ch; val k = min(cw, ch) * 0.2f
            val path = Path().apply { moveTo(x, y) }
            // one side with a knob to its left (+) or right (-), none along the rim
            fun side(x0: Float, y0: Float, x1: Float, y1: Float, sign: Float) {
                if (sign != 0f) {
                    val l = hypot(x1 - x0, y1 - y0); val ux = (x1 - x0) / l; val uy = (y1 - y0) / l; val nx = uy * sign; val ny = -ux * sign
                    fun q(a: Float, o: Float) = PointF((x0 + x1) / 2 + ux * a * k + nx * o * k, (y0 + y1) / 2 + uy * a * k + ny * o * k)
                    fun cub(p: PointF, q: PointF, r: PointF) = path.cubicTo(p.x, p.y, q.x, q.y, r.x, r.y)
                    q(-0.45f, 0f).let { path.lineTo(it.x, it.y) }
                    cub(q(-0.3f, 0.45f), q(-0.9f, 0.5f), q(-0.8f, 0.95f)); cub(q(-0.7f, 1.5f), q(0.7f, 1.5f), q(0.8f, 0.95f)); cub(q(0.9f, 0.5f), q(0.3f, 0.45f), q(0.45f, 0f))
                }
                path.lineTo(x1, y1)
            }
            fun s(a: Int, o: Int, up: Int) = if (hash01(a, o, seed + up * 17) < 0.5f) 1f else -1f
            side(x, y, x + cw, y, if (j == 0) 0f else s(i, j, 0)); side(x + cw, y, x + cw, y + ch, if (i == n - 1) 0f else s(i + 1, j, 1))
            side(x + cw, y + ch, x, y + ch, if (j == n - 1) 0f else -s(i, j + 1, 0)); side(x, y + ch, x, y, if (i == 0) 0f else -s(i, j, 1))
            path.close(); add(path, x + cw / 2, y + ch / 2)
        }
        else -> for (j in 0 until n) for (i in 0 until n) {
            val x = b.left + i * cw; val y = b.top + j * ch
            add(poly(x, y, x + cw, y, x, y + ch), x + cw * 0.33f, y + ch * 0.33f); add(poly(x + cw, y, x + cw, y + ch, x, y + ch), x + cw * 0.67f, y + ch * 0.67f)
        }
    }
    return out
}

internal fun Effects.shatterExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val (v, _) = revealOf(ctx.t, m.i("speed"), m.p("hold"))
    val b = ctx.bounds; val u = ctx.unit; val seed = m.i("seed")
    val at = anchorOr(ctx, m, ctx.center)
    val first = m.p("cracks") * 0.4f; val all = 1f - v
    if (all <= 0.001f) { ctx.layer.draw(c, 0f, 0f, null); return Effects.Out.DRAWN_NO_CLIP }
    val list = pieces(m, ctx, at)
    val k0 = ((all - first) / (1f - first)).coerceIn(0f, 1f)
    if (first > 0f && k0 <= 0f || k0 <= 0.001f) {
        ctx.layer.draw(c, 0f, 0f, null)
        // cracks running out from the point
        val run = (all / max(0.01f, first)).coerceIn(0f, 1f); val far = hypot(b.width(), b.height()) * run
        c.save(); c.clipPath(Path().apply { addCircle(at.x, at.y, max(1f, far), Path.Direction.CW) })
        for ((color, wd, d) in listOf(Triple(-1, 0.005f, 0.0025f), Triple(BLACK, 0.004f, 0f))) for (p in list) { c.save(); c.translate(d * u, d * u); c.drawPath(p.path, colored(color, 0.55f, max(1f, wd * u)).also { it.blendMode = BlendMode.SRC_ATOP }); c.restore() }
        c.restore()
        return Effects.Out.DRAWN_NO_CLIP
    }
    val dist = m.p("amount") * 0.6f * u; val grav = m.p("gravity") * 0.5f * u; val spin = m.p("spin") * 360f
    val leave = m.i("leave"); val flip = m.p("flip"); val thick = m.p("thick") * 0.04f * u; val hang = m.p("hang"); val tail = m.i("tail")
    val far = hypot(b.width(), b.height()); val side = m.c("side"); val spread = if (leave == 0) 0f else 1.2f
    val mat = Matrix()
    fun of(p: Piece, back: Float): Float {
        val r = hash01(p.id, 5, seed)
        val late = when (leave) { 1 -> (hypot(p.x - at.x, p.y - at.y) / far).coerceIn(0f, 1f); 2 -> ((p.x - b.left) / max(1f, b.width())).coerceIn(0f, 1f); 3 -> r; else -> 0f }
        val k = (k0 * (1f + spread) - late * spread - back).coerceIn(0f, 1f)
        // slow in the middle of the way
        return if (hang <= 0f) k else { val s = 2f * k - 1f; k + (0.5f + 0.5f * s * s * s - k) * hang }
    }
    for (p in list) for (g in tail downTo 0) {
        val k = of(p, g * 0.045f)
        if (g > 0 && k <= 0f) continue
        val r = hash01(p.id * 2, p.id / 7, seed)
        var ox = p.x - at.x; var oy = p.y - at.y; val ol = hypot(ox, oy).coerceAtLeast(1f); ox /= ol; oy /= ol
        val a = (1f - k * k) * if (g > 0) 0.35f * (1f - g / (tail + 1f)) else 1f
        if (a <= 0.01f) continue
        mat.reset()
        if (flip > 0f && k > 0f) { val turn = cos(TAU * flip * k * (0.6f + r)).let { if (abs(it) < 0.06f) 0.06f else it }; mat.postRotate(360f * r, p.x, p.y); mat.postScale(turn, 1f, p.x, p.y); mat.postRotate(-360f * r, p.x, p.y) }
        mat.postRotate(spin * (r - 0.5f) * 2f * k, p.x, p.y)
        mat.postTranslate(ox * dist * k * (0.6f + r), oy * dist * k * (0.6f + r) + grav * k * k)
        val pt = paintOf(null, a)
        if (thick > 0.5f && g == 0 && k > 0f) {
            // the sides: the piece in one color, a few times on the way down
            val dark = Paint(pt).also { it.colorFilter = ColorMatrixColorFilter(ColorMatrices.toward(side, 1f)) }; val n = max(1, (thick / 1.5f).roundToInt()).coerceAtMost(8)
            for (q in n downTo 1) { c.save(); c.translate(thick * q / n * 0.6f, thick * q / n); c.concat(mat); c.clipPath(p.path); ctx.layer.draw(c, 0f, 0f, dark); c.restore() }
        }
        c.save(); c.concat(mat); c.clipPath(p.path); ctx.layer.draw(c, 0f, 0f, pt); c.restore()
    }
    return Effects.Out.DRAWN_NO_CLIP
}

internal fun Effects.dissolveExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val (v, coming) = revealOf(ctx.t, m.i("speed"), m.p("hold"))
    ctx.layer.draw(c, 0f, 0f, null)
    if (v >= 0.9995f) return Effects.Out.DRAWN_NO_CLIP
    val u = ctx.unit; val b = ctx.bounds; val lead = m.p("lead"); val order = m.i("order"); val burn = m.i("kind") == 1
    val d = when { lead > 0f -> dir(m.p("angle")); order == 1 -> PointF(0f, -1f); else -> PointF(1f, 0f) }
    val way = if (lead > 0f) lead * 0.95f else if (order != 0) 0.7f else 0f
    val grain = max(1f, 1f + m.p("grain") * 0.03f * u); val reach = hypot(b.width(), b.height()) / 2f + 2f
    val edge = m.p("edge") * 0.25f
    fun part(mode: Float, p: Float, soft: Float, wide: Float) = fieldLayer(ctx.layer, ExtraKernels.Field.REVEAL, floatArrayOf(p, soft, if (lead <= 0f && order == 2) 2f else 0f, d.x, d.y, b.centerX(), b.centerY(), reach, 2f, 0f, 0f, 4f, m.i("seed").toFloat(), mode, wide, grain * if (burn) 1f else 0.5f, way, 0f, reach, m.p("look")))
    cutTo(c, part(0f, v, 0.03f, 1f))
    val char = max(m.p("char"), if (burn) 0.35f else 0f)
    if (char > 0f && v > 0.001f) stain(c, part(1f, v, 0.03f, edge + 0.05f + char * 0.25f), 0xFF1C0E07.toInt(), 0.9f, BlendMode.SRC_ATOP)
    val col = m.c("color"); val col2 = m.c("color2")
    if (edge > 0f && v > 0.001f) {
        val rim = made { stain(it, part(1f, v, 0.03f, edge), col); if (Color.alpha(col2) > 0) stain(it, part(1f, v, 0.03f, edge * 0.45f), col2) }
        rim.draw(c, 0f, 0f, paintOf(BlendMode.SRC_ATOP)); rim.draw(c, 0f, 0f, paintOf(BlendMode.SRC_ATOP, 0.7f))
    }
    val busy = sin(PIF * v.coerceIn(0f, 1f))
    val fumes = m.p("fumes")
    if (fumes > 0f && busy > 0.02f) {
        val s = softened(made { stain(it, part(1f, v, 0.03f, 0.14f), 0xFF55505A.toInt()); cutTo(it, ctx.layer) }, 0.05f * u)
        val f = frac(ctx.t * 4f)
        for (k in 0..1) { val g = frac(f + k * 0.5f); s.draw(c, sin(TAU * (g + k * 0.3f)) * 0.02f * u, -(0.02f + 0.2f * g) * u, paintOf(null, fumes * busy * sin(PIF * g))) }
    }
    val rng = Rng(4021 + m.i("seed") * 31 + ctx.seed)
    for (i in 0 until m.i("sparks")) {
        val rx = rng.range(-1f, 1f); val ry = rng.range(-1f, 1f); val ph = rng.next(); val s = rng.range(0.5f, 1.3f); val f = frac(ctx.t * m.i("speed") * 6f + ph)
        // where the edge is now, as far as it follows a direction
        val on = if (way > 0f && !(lead <= 0f && order == 2)) (v * 2f - 1f) * way else 0f; val free = 1f - way * 0.85f
        val x = b.centerX() + (d.x * on + rx * (1f - abs(d.x) * way * 0.85f) * 0.8f) * b.width() / 2f; val y = b.centerY() + (d.y * on + ry * (1f - abs(d.y) * way * 0.85f) * 0.8f) * b.height() / 2f
        val rise = f * (0.12f + 0.08f * free) * u
        c.drawCircle(x + sin(TAU * (ph + f)) * 0.015f * u, y - rise * if (coming) 0.6f else 1f, 0.006f * u * s * (1f - 0.7f * f), colored(if (Color.alpha(col2) > 0 && i % 2 == 0) col2 or BLACK else col or BLACK, busy * (1f - f)))
    }
    return Effects.Out.DRAWN_NO_CLIP
}

// ---- looks ---------------------------------------------------------------------------------------------------

internal fun Effects.extrudeExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val depth = m.p("depth") * 0.1f * ctx.unit * (1f - m.p("bounce") * (0.5f + 0.5f * cos(TAU * m.i("bounces") * ctx.t)))
    if (depth < 1f) return Effects.Out.NONE
    val base = m.p("angle") + 360f * m.i("speed") * ctx.t; val bend = m.p("bend") * 110f
    val n = depth.roundToInt().coerceIn(2, 80); val stripes = m.i("stripes"); val bevel = m.p("bevel"); val far = m.c("end"); val side = m.c("color"); val stripe = m.c("stripe")
    // the way back, bent: each step goes on in a slightly other direction
    val xs = FloatArray(n + 1); val ys = FloatArray(n + 1)
    for (i in 1..n) { val d = dir(base + bend * i / n); xs[i] = xs[i - 1] + d.x * depth / n; ys[i] = ys[i - 1] + d.y * depth / n }
    val mat = Matrix()
    for (i in n downTo 1) {
        val k = i / n.toFloat(); val dk = 1f - m.p("shade") * 0.7f * k
        val cm = ColorMatrices.toward(side or BLACK, Color.alpha(side) / 255f)
        if (Color.alpha(far) > 0) cm.postConcat(ColorMatrices.toward(far or BLACK, k * Color.alpha(far) / 255f))
        if (stripes > 0 && floor(k * stripes * 2f - 0.001f).toInt() % 2 == 1) cm.postConcat(ColorMatrices.toward(stripe or BLACK, Color.alpha(stripe) / 255f))
        cm.postConcat(ColorMatrix().apply { setScale(dk, dk, dk, 1f) })
        // the edge toward the front catches the light
        if (bevel > 0f && i <= max(1, (n * 0.16f).roundToInt())) cm.postConcat(ColorMatrices.toward(-1, bevel * 0.85f))
        mat.reset()
        val s = 1f - m.p("taper") * 0.6f * k
        mat.postScale(s, s, ctx.center.x, ctx.center.y); mat.postRotate(m.p("twist") * 30f * k, ctx.center.x, ctx.center.y); mat.postTranslate(xs[i], ys[i])
        ctx.layer.draw(c, mat, paintOf().also { it.colorFilter = ColorMatrixColorFilter(cm) })
    }
    return Effects.Out.DRAWN_NO_CLIP
}

/** From one side of [ctx]'s element to the other: [a] to [z] in direction [deg]. */
private fun across(ctx: EffectContext, deg: Float, a: Int, z: Int, from: Float = 0f): Paint {
    val b = ctx.bounds; val d = dir(deg); val r = max(1f, (abs(d.x) * b.width() + abs(d.y) * b.height()) / 2f); val s = -r + 2f * r * from
    return paintOf(BlendMode.SRC_ATOP).also { it.shader = LinearGradient(b.centerX() + d.x * s, b.centerY() + d.y * s, b.centerX() + d.x * r, b.centerY() + d.y * r, a, z, Shader.TileMode.CLAMP) }
}

internal fun Effects.halftoneExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val u = ctx.unit; val plain = ExtraSpecs.plain(m); val flip = m.p("flip") > 0.5f; val none = if (flip) BLACK else -1
    val src = made { cc ->
        ctx.layer.draw(cc, 0f, 0f, Paint().also { if (m.p("punch") != 0f) it.colorFilter = ColorMatrixColorFilter(ColorMatrices.contrastBrightness(m.p("punch"), 0f)) })
        val pulse = m.p("pulse")
        if (pulse > 0f) {
            val f = fieldLayer(ctx.layer, ExtraKernels.Field.SHAPEWAVE, floatArrayOf(0.55f * u, m.i("pulses") * ctx.t, ctx.center.x, ctx.center.y, 1f, 0f, 0f, 1f))
            stain(cc, f, if (flip) -1 else BLACK, pulse * 0.6f, BlendMode.SRC_ATOP)
        }
        val fade = m.p("fadeTo")
        if (fade > 0f) all(cc, across(ctx, m.p("fadeAt"), none and 0xFFFFFF, none, 1f - fade))
    }
    only(plain, ctx, src).draw(c, 0f, 0f, null)
    val off = m.p("off")
    if (off > 0f) {
        val d = dir(m.p("offAt")); val by = off * 0.04f * u
        val ink2 = only(plain.with("angle" to m.p("angle") + 30f, "color" to 0).dyed("ink" to m.c("ink2"), "paper" to -1), ctx, src)
        // printed over it, a little beside
        val moved = made { cc -> cc.drawColor(-1); ink2.draw(cc, d.x * by, d.y * by, null); cutTo(cc, ctx.layer) }
        moved.draw(c, 0f, 0f, paintOf(BlendMode.MULTIPLY))
    }
    val grit = m.p("grit")
    if (grit > 0f) {
        val g = max(1.2f, 0.004f * u)
        stain(c, fieldLayer(ctx.layer, ExtraKernels.Field.BRUSH, floatArrayOf(1f, 0f, g * 1.6f, g, 5f, 2.4f)), 0xFF6B5A48.toInt(), grit * 0.45f, BlendMode.SRC_ATOP)
    }
    return Effects.Out.DRAWN
}

internal fun Effects.toonExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val u = ctx.unit; val b = ctx.bounds; val sun = m.p("sun"); val spot = m.p("spot"); val d = dir(m.p("sunAt"))
    val src = if (sun <= 0f && spot <= 0f) ctx.layer else made { cc ->
        ctx.layer.draw(cc, 0f, 0f, null)
        if (sun > 0f) all(cc, across(ctx, m.p("sunAt"), colorArgb(BLACK, sun * 0.7f), colorArgb(-1, sun * 0.45f)))
        if (spot > 0f) { val r = max(2f, ctx.radius * (0.15f + 0.4f * spot)); val x = b.centerX() + d.x * b.width() * 0.24f; val y = b.centerY() + d.y * b.height() * 0.24f
            all(cc, paintOf(BlendMode.SRC_ATOP).also { it.shader = RadialGradient(x, y, r, colorArgb(-1, 0.95f), 0x00FFFFFF, Shader.TileMode.CLAMP) }) }
    }
    var out = only(ExtraSpecs.plain(m), ctx, src)
    val soft = m.p("soft"); val hatch = m.p("hatch"); val line = m.c("line"); val outer = m.p("outer")
    if (soft > 0f) { val o = out; out = made { cc -> o.draw(cc, 0f, 0f, null); src.draw(cc, 0f, 0f, paintOf(BlendMode.SRC_ATOP, soft * 0.75f)) } }
    if (hatch > 0f) { val o = out; out = made { cc -> o.draw(cc, 0f, 0f, null)
        stain(cc, fieldLayer(src, ExtraKernels.Field.HATCH, floatArrayOf(max(3f, 0.018f * u), 0.7f, 0.7071f, 0.7071f, 1f, 1f, 0.25f + hatch * 0.55f)), line, 0.85f, BlendMode.SRC_ATOP) } }
    if (outer > 0f) { val o = out; val wd = outer * 0.03f * u + 0.5f
        out = made { cc -> stain(cc, fieldLayer(ctx.layer, ExtraKernels.Field.RING, floatArrayOf(-1f, wd + 1f, 0f, 1f, 0f, 0f, 10f, 0f, 0f, 0f, 0f, 0f, ctx.center.x, ctx.center.y, ctx.radius), wd + 4f), m.c("outerColor")); o.draw(cc, 0f, 0f, null) } }
    val boil = m.p("boil")
    if (boil > 0f) warped(out, ExtraKernels.Warp.BOIL, floatArrayOf(boil * 0.02f * u, 0.07f * u, floor(ctx.t * m.i("boils")) + 1f), c) else out.draw(c, 0f, 0f, null)
    return Effects.Out.DRAWN_NO_CLIP
}

/** The colors along a foil: once around, ending where they start. */
internal fun foilColors(tones: Int, a: Int, z: Int): IntArray = when (tones) {
    1 -> intArrayOf(0xFFFFC9DE.toInt(), 0xFFFFF3C4.toInt(), 0xFFC9FFDF.toInt(), 0xFFC4E9FF.toInt(), 0xFFDCCBFF.toInt(), 0xFFFFC9DE.toInt())
    2 -> intArrayOf(0xFF6B4300.toInt(), 0xFFE0A82E.toInt(), 0xFFFFF4C0.toInt(), 0xFFC98A1C.toInt(), 0xFF6B4300.toInt())
    3 -> intArrayOf(a, z, a)
    else -> RAINBOW
}

/** [gray] in the colors of [lut] by its brightness, into any canvas (the CPU's own [Effects.lutMap] only fills the result). */
private fun Effects.inColors(ctx: EffectContext, gray: Layer, lut: IntArray, c: Canvas) {
    if (this is GpuEffects) { lutMap(ctx.withLayer(gray), c, lut); return }
    pixelOp(ctx.withLayer(gray), c) { src, dst -> for (i in src.indices) dst[i] = if (src[i] ushr 24 == 0) 0 else Px.withAlpha(lut[src[i] and 255], src[i] ushr 24) }
}

internal fun Effects.holoExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val u = ctx.unit; val foil = m.i("foil"); val parts = m.i("parts"); val amt = m.p("amount")
    var turned = 0f
    if (m.p("tilt") > 0f) ctx.moveTo?.let { mv ->
        // how it is turned and where it is, against the start of the loop
        val back = mv(0f) ?: return@let
        val p = floatArrayOf(ctx.center.x, ctx.center.y, ctx.center.x + u, ctx.center.y); back.mapPoints(p)
        turned = atan2(p[3] - p[1], p[2] - p[0]) / TAU * 3f + (p[0] - ctx.center.x + p[1] - ctx.center.y) / u * 0.8f
    }
    val period = u * (0.2f + m.p("width") * 1.1f); val d = dir(m.p("angle")); val sp = m.i("speed")
    val colors = foilColors(m.i("tones"), m.c("a") or BLACK, m.c("b") or BLACK)
    val lut = IntArray(256) { val x = it / 255f * (colors.size - 1); val k = x.toInt().coerceIn(0, colors.size - 2); Patterns.lerpColor(colors[k], colors[k + 1], x - k) }
    val sheen = made { cc ->
        fun coat(per: Float, dd: PointF, shift: Float, a: Float) {
            val g = fieldLayer(ctx.layer, ExtraKernels.Field.FOIL, floatArrayOf(foil.toFloat(), per, frac(shift), dd.x, dd.y, ctx.center.x, ctx.center.y), gray = true)
            made { inColors(ctx, g, lut, it) }.draw(cc, 0f, 0f, paintOf(null, a))
        }
        coat(period, d, sp * ctx.t + turned * m.p("tilt"), amt * 0.8f)
        if (foil == 0) coat(period * 1.7f, dir(m.p("angle") + 35f), -sp * ctx.t - turned * m.p("tilt"), amt * 0.43f)
        if (parts != 0) cutTo(cc, fieldLayer(ctx.layer, ExtraKernels.Field.BRIGHT, floatArrayOf(0.4f, 0.2f, if (parts == 2) 1f else 0f, 1f)))
    }
    sheen.draw(c, 0f, 0f, null)
    // its sparkles as they were
    if (m.p("sparkle") > 0f) drawEffect(ExtraSpecs.plain(m).with("amount" to 0), ctx, c)
    return Effects.Out.DRAWN
}

internal fun Effects.chromeExtra(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val u = ctx.unit; val warp = m.p("warp"); val blurry = m.p("blurry")
    val src = if (warp == 0f && blurry <= 0f) ctx.layer else made { cc ->
        ctx.layer.draw(cc, 0f, 0f, null)
        val soft = if (blurry > 0f) softened(ctx.layer, blurry * 0.06f * u) else ctx.layer
        val bent = if (warp == 0f) soft else made { warped(soft, ExtraKernels.Warp.PUSH, floatArrayOf(warp * 0.09f * u, 0.22f * u, TAU * ctx.t, 1f, ctx.center.x, ctx.center.y, 0f, 0f, 1f, 0f, 1f, 0f, 1f, 1f), it) }
        for (k in 0..1) bent.draw(cc, 0f, 0f, paintOf(BlendMode.SRC_ATOP))
    }
    // (its own finish may be one of the new ones: that is in [chrome] itself)
    val out = made { only(ExtraSpecs.plain(m), ctx, src).draw(it, 0f, 0f, null) }
    out.draw(c, 0f, 0f, null)
    val brushed = m.p("brushed")
    if (brushed > 0f) {
        val d = dir(m.p("brushAt")); val q = floatArrayOf(d.x, d.y, 0.35f * u, max(1f, 0.0035f * u), 3f, 2.6f)
        stain(c, fieldLayer(ctx.layer, ExtraKernels.Field.BRUSH, q), -1, brushed * 0.35f, BlendMode.SRC_ATOP)
        stain(c, fieldLayer(ctx.layer, ExtraKernels.Field.BRUSH, q.also { it[4] = 11f }), BLACK, brushed * 0.35f, BlendMode.SRC_ATOP)
    }
    val glint = m.p("glint")
    if (glint > 0f) {
        val r = hypot(ctx.bounds.width(), ctx.bounds.height()) / 2f; val wide = r * 0.3f; val at = -r - wide + 2f * (r + wide) * frac(ctx.t); val d = dir(25f); val x = ctx.bounds.centerX() + d.x * at; val y = ctx.bounds.centerY() + d.y * at
        val light = made { cc ->
            all(cc, paintOf().also { it.shader = LinearGradient(x - d.x * wide, y - d.y * wide, x + d.x * wide, y + d.y * wide, intArrayOf(0x00FFFFFF, -1, 0x00FFFFFF), null, Shader.TileMode.CLAMP) })
            cutTo(cc, fieldLayer(out, ExtraKernels.Field.BRIGHT, floatArrayOf(0.35f, 0.4f, 0f, 1f)))
        }
        light.draw(c, 0f, 0f, paintOf(BlendMode.SRC_ATOP, glint))
    }
    return Effects.Out.DRAWN
}
