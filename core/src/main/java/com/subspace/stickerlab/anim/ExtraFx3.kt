package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.subspace.stickerlab.data.ExtraSpecs
import com.subspace.stickerlab.data.ParamPick
import com.subspace.stickerlab.data.TextFont
import com.subspace.stickerlab.data.TextSettings
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// The later settings ([ExtraSpecs]) of the effects that draw things on top: see [drawExtra].

private val BLACK = 0xFF000000.toInt()

private fun sparkle(path: Path, shape: Int, x: Float, y: Float, r: Float, star: (Path, Float, Float, Float) -> Unit) {
    path.reset()
    when (shape) {
        1 -> path.addCircle(x, y, r * 0.55f, Path.Direction.CW)
        2 -> Shapes.heart(path, x, y, r * 0.9f)
        3 -> MarkShapes.path(path, MarkShapes.DIAMOND, x, y, r)
        4 -> { val k = r * 0.28f; path.addRect(x - r, y - k, x + r, y + k, Path.Direction.CW); path.addRect(x - k, y - r, x + k, y + r, Path.Direction.CW) }
        5 -> { path.moveTo(x, y - r); path.quadTo(x, y, x + r, y); path.quadTo(x, y, x, y + r); path.quadTo(x, y, x - r, y); path.quadTo(x, y, x, y - r) }
        6 -> MarkShapes.path(path, MarkShapes.RING, x, y, r)
        7 -> MarkShapes.path(path, MarkShapes.FLOWER, x, y, r)
        8 -> MarkShapes.path(path, MarkShapes.MOON, x, y, r)
        9 -> MarkShapes.path(path, MarkShapes.SNOWFLAKE, x, y, r)
        10 -> MarkShapes.path(path, MarkShapes.TRIANGLE, x, y, r)
        else -> if (shape >= ParamPick.BASE) OwnShape.path(path, ParamPick.of(shape.toFloat()) ?: 0, x, y, r) else star(path, x, y, r)
    }
}

internal fun Effects.sparklesExtra(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val ctr = anchorOr(ctx, m, ctx.center); val b = ctx.bounds; val u = ctx.unit
    val rng = Rng(m.i("seed") * 1013 + ctx.seed)
    val col = m.c("color")
    val colors = listOf(col, m.c("color2").let { if (Color.alpha(it) == 0) col else it }) + listOf(m.c("color3")).filter { Color.alpha(it) > 0 }
    val spread = ctx.radius * (0.3f + m.p("spread") * 1.4f); val out = m.p("spread") * 0.12f * u
    val shape = m.i("shape"); val layout = m.i("layout"); val count = m.i("count"); val sp = m.i("speed"); val soft = m.p("soft"); val tail = m.p("tail"); val same = m.p("same")
    val path = Path()
    for (i in 0 until count) {
        val a0 = rng.range(0f, TAU); val d0 = sqrt(rng.next()) * spread; val ph = rng.next(); val hueK = rng.next(); val sz = rng.range(0.6f, 1.3f); val rv = rng.next()
        val share = (i + 0.5f) / count
        val phase = if (layout == 6) -share else ph * (1f - same)
        fun place(f: Float, t: Float): PointF {
            val a = a0 + TAU * m.i("orbit") * t
            return when (layout) {
                1 -> { val aa = TAU * i / count + TAU * m.i("orbit") * t; val d = spread * (0.92f + 0.16f * d0 / spread.coerceAtLeast(1f)); PointF(ctr.x + cos(aa) * d, ctr.y + sin(aa) * d) }
                2 -> { val aa = i * 2.39996f + TAU * m.i("orbit") * t; val d = spread * sqrt(share); PointF(ctr.x + cos(aa) * d, ctr.y + sin(aa) * d) }
                3 -> PointF(ctr.x + cos(a) * d0, ctr.y + sin(a) * d0 + spread * (0.35f - 0.7f * f))
                // along the box, once around
                4 -> {
                    val r = RectF(b).apply { inset(-out, -out) }; var s = frac(share + m.i("orbit") * t) * 2f * (r.width() + r.height())
                    when {
                        s < r.width() -> PointF(r.left + s, r.top)
                        s < r.width() + r.height() -> { s -= r.width(); PointF(r.right, r.top + s) }
                        s < 2 * r.width() + r.height() -> { s -= r.width() + r.height(); PointF(r.right - s, r.bottom) }
                        else -> { s -= 2 * r.width() + r.height(); PointF(r.left, r.bottom - s) }
                    }
                }
                5 -> PointF(ctr.x + cos(a) * d0 + sin(TAU * (f + ph)) * 0.02f * u, ctr.y - spread * 0.7f + abs(sin(a)) * spread * 0.5f + spread * 1.3f * f)
                // left to right, along a gentle wave
                6 -> PointF(b.left - out + (b.width() + 2 * out) * share, ctr.y + sin(a0) * d0 * 0.8f)
                else -> PointF(ctr.x + cos(a) * d0, ctr.y + sin(a) * d0)
            }
        }
        val f = frac(ctx.t * sp + phase)
        val v = sin(PIF * f).let { it * it }
        if (v < 0.02f) continue
        val r = (0.01f + m.p("size") * 0.06f) * u * v * sz * (1f + m.p("vary") * (if (rv > 0.8f) 1.6f else -0.7f * rv))
        val at = place(f, ctx.t)
        var cc = colors[i % colors.size]
        if (m.p("rainbow") > 0.5f) cc = Color.HSVToColor(Color.alpha(cc), floatArrayOf(360f * frac(hueK + ctx.t), 0.75f, 1f))
        if (tail > 0f) for (k in 5 downTo 1) {
            // where it was; one that stands still streaks away from the middle
            val back = k * 0.018f; val q = place((f - back * sp).coerceAtLeast(0f), frac(ctx.t - back)); var qx = q.x; var qy = q.y
            if (hypot(qx - at.x, qy - at.y) < 1f) { val l = hypot(at.x - ctr.x, at.y - ctr.y).coerceAtLeast(1f); qx -= (at.x - ctr.x) / l * r * 0.8f * k; qy -= (at.y - ctr.y) / l * r * 0.8f * k }
            c.drawCircle(qx, qy, r * 0.32f * (1f - k / 7f), colored(cc, v * tail * (1f - k / 6f) * 0.8f))
        }
        if (soft > 0f) c.drawCircle(at.x, at.y, r * (0.6f + soft), colored(cc, 0.6f * v * soft).also { it.maskFilter = BlurMaskFilter(max(0.5f, r * (0.4f + soft)), BlurMaskFilter.Blur.NORMAL) })
        if (shape == 0) c.drawCircle(at.x, at.y, r * 0.55f, colored(cc, 0.35f * v))
        sparkle(path, shape, at.x, at.y, r) { p, x, y, rr -> starPath(p, x, y, rr) }
        c.save(); c.rotate(m.p("turn") * 180f * (f - 0.5f) * 2f, at.x, at.y); c.drawPath(path, colored(cc, v)); c.restore()
    }
    return Effects.Out.DRAWN_NO_CLIP
}

/** The weather's fall ([weather]) with the picture [other] (as large as the element, in its place) instead of a drawn shape. */
private fun Effects.flakes(m: VisualMod, ctx: ModContext, other: Layer, c: Canvas) {
    val area = if (m.i("area") == 1) ctx.bounds else ctx.frame; val sp = m.i("speed").coerceAtLeast(1); val wind = m.p("wind")
    val size = (0.012f + m.p("size") * 0.06f) * ctx.unit; val swing = m.p("sway"); val turns = m.i("spin")
    val up = (m.i("kind") == 3) != (m.i("dir") == 1); val rng = Rng(m.i("seed") * 4099 + ctx.seed)
    val one = max(1f, max(ctx.bounds.width(), ctx.bounds.height())); val mat = Matrix()
    c.save(); c.clipRect(area)
    for (i in 0 until m.i("count")) {
        val x0 = rng.next(); val y0 = rng.next(); val ph = rng.next(); val lane = if (rng.next() < 0.5f) 1 else 2; val sz = size * rng.range(0.5f, 1.3f)
        val prog = frac(y0 + ctx.t * sp * lane)
        val y = if (up) area.bottom + sz - prog * (area.height() + 2 * sz) else area.top - sz + prog * (area.height() + 2 * sz)
        val x = area.left + frac(x0 + wind * 0.3f * prog) * area.width() + sin(TAU * (ctx.t * sp * lane * 2 + ph)) * sz * swing
        mat.reset(); mat.postTranslate(-ctx.center.x, -ctx.center.y); mat.postScale(2f * sz / one, 2f * sz / one)
        mat.postRotate(360f * (ctx.t * sp * lane * turns + ph)); mat.postTranslate(x, y)
        other.draw(c, mat, paintOf())
    }
    c.restore()
}

internal fun Effects.weatherExtra(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val other = otherHere(m, ctx)
    fun falling(part: VisualMod, cc: Canvas) { if (other != null) flakes(part, ctx, other, cc) else drawEffect(part, ctx, cc) }
    val plain = ExtraSpecs.plain(m); val u = ctx.unit; val t = ctx.t; val area = if (m.i("area") == 1) ctx.bounds else ctx.frame
    val gust = m.p("gust"); val wind = m.p("wind") + gust * 1.4f * (0.6f * sin(TAU * t) + 0.4f * sin(TAU * 2f * t + 1f))
    val depth = m.p("depth"); val kind = m.i("kind"); val kind2 = m.i("kind2"); val col2 = m.c("color2"); val count = m.i("count"); val seed = m.i("seed")
    fun fall(part: VisualMod, share: Float, add: Int) {
        val n = max(1, (count * share).roundToInt())
        if (depth <= 0f) { falling(part.with("count" to n, "seed" to seed + add, "wind" to wind), c); return }
        // three distances: small, slow and pale at the back, big and fast in front
        for ((k, layer) in listOf(Triple(1f - 0.75f * depth, 0.5f, 1f - 0.6f * depth), Triple(1f, 0.32f, 1f), Triple(1f + 1.8f * depth, 0.18f, 1f)).withIndex()) {
            val (size, many, a) = layer
            val l = made { falling(part.with("count" to max(1, (n * many).roundToInt()), "seed" to seed + add + k * 211, "wind" to wind * size, "size" to m.p("size") * size, "speed" to m.i("speed") * if (k == 2) 2 else 1), it) }
            l.draw(c, 0f, 0f, paintOf(null, a))
        }
    }
    val two = Color.alpha(col2) > 0; val mixed = kind2 > 0
    val share = 1f / ((if (two) 2 else 1) * if (mixed) 2 else 1)
    fall(plain, share, 0)
    if (two) fall(plain.dyed("color" to col2), share, 1009)
    if (mixed) { fall(plain.with("kind" to kind2 - 1), share, 2003); if (two) fall(plain.with("kind" to kind2 - 1).dyed("color" to col2), share, 3001) }
    val up = (kind == 3) != (m.i("dir") == 1)
    val pile = m.p("pile")
    c.save(); c.clipRect(area)
    if (pile > 0f && !up) {
        // a soft bank along the ground, a paler one behind it
        for (k in 1 downTo 0) {
            val high = pile * 0.14f * u * (if (k == 1) 1.35f else 1f); val path = Path(); val n = 40
            path.moveTo(area.left, area.bottom)
            for (i in 0..n) { val x = i / n.toFloat(); path.lineTo(area.left + x * area.width(), area.bottom - high * (0.55f + 0.25f * sin(x * 7f + seed + k * 2f) + 0.2f * sin(x * 17f + seed * 2f + k))) }
            path.lineTo(area.right, area.bottom); path.close()
            c.drawPath(path, colored(if (k == 1 && two) col2 else m.c("color"), if (k == 1) 0.55f else 0.95f))
        }
    }
    val splash = m.p("splash")
    if (splash > 0f && !up) {
        val rng = Rng(seed * 509 + 7); val sp = m.i("speed").coerceAtLeast(1)
        for (i in 0 until (count / 2).coerceIn(4, 60)) {
            val x = area.left + rng.next() * area.width(); val y = area.bottom - rng.next() * 0.05f * u - 0.01f * u; val ph = rng.next()
            val f = frac(t * sp * 3 + ph)
            if (f > 0.45f) continue
            val k = f / 0.45f; val r = (0.012f + 0.035f * splash) * u * k; val p = colored(m.c("color"), 0.8f * (1f - k), max(1f, 0.0025f * u))
            c.drawOval(x - r, y - r * 0.3f, x + r, y + r * 0.3f, p)
            for (s in -1..1) { val dx = s * r * 0.8f; val dy = r * (1.6f - abs(s) * 0.5f) * 4f * k * (1f - k); c.drawCircle(x + dx, y - dy, max(0.6f, 0.0035f * u), colored(m.c("color"), 1f - k)) }
        }
    }
    c.restore()
    return Effects.Out.DRAWN_NO_CLIP
}

internal fun Effects.linesExtra(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val n = m.i("speed").coerceAtLeast(1); val u = ctx.unit; val t = ctx.t; val step = floor(t * n).toInt().mod(n)
    val seed = 9173 + step * 101 + ctx.seed + m.i("seed") * 7717
    val count = m.i("count"); val col = m.c("color"); val col2 = m.c("color2").let { if (Color.alpha(it) == 0) col else it }
    val runs = if (m.p("reverse") > 0.5f) -n else n
    val v = ctx.view; val box = if (v == null) RectF(0f, 0f, w.toFloat(), h.toFloat()) else ctx.frame; val see = v ?: box
    val thick = (0.002f + m.p("thickness") * 0.03f) * u; val curve = m.p("curve"); val wavy = m.p("wavy"); val bundle = m.p("bundle"); val uneven = m.p("uneven"); val ends = m.i("ends")
    val trail = ParamPick.of(m.p("lineLook"))
    val path = Path()
    /** Along [at] (0..1) as a band [wide] (0..1) thick. */
    fun strip(color: Int, wide: (Float) -> Float, at: (Float) -> PointF) {
        val steps = if (curve == 0f && wavy == 0f) 8 else 20
        val left = ArrayList<PointF>(); val right = ArrayList<PointF>()
        for (i in 0..steps) {
            val f = i / steps.toFloat(); val p = at(f); val q = at(f + 0.01f); val dx = q.x - p.x; val dy = q.y - p.y; val l = hypot(dx, dy).coerceAtLeast(0.0001f); val r = wide(f)
            left += PointF(p.x - dy / l * r, p.y + dx / l * r); right += PointF(p.x + dy / l * r, p.y - dx / l * r)
        }
        if (trail != null) { for (i in 0 until steps) { val a = at(i / steps.toFloat()); val z = at((i + 1) / steps.toFloat()); trailLine(c, trail, a.x, a.y, z.x, z.y, color) { max(0.5f, wide((i + it) / steps)) * m.p("lineWide") * 1.5f } }; return }
        path.rewind(); left.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }; right.asReversed().forEach { path.lineTo(it.x, it.y) }; path.close()
        c.drawPath(path, colored(color))
    }
    /** [x] (0..1) drawn together to a few places. */
    fun bunched(x: Float): Float { if (bundle <= 0f) return x; val g = max(3, count / 9); val k = floor(x * g); return ((k + 0.5f) + (x * g - k - 0.5f) * (1f - 0.85f * bundle)) / g }
    val rng = Rng(seed)
    if (m.i("mode") == 0) {
        val ctr = anchorOr(ctx, m, ctx.center)
        val end = max(hypot(box.width(), box.height()), hypot(max(abs(see.left - ctr.x), abs(see.right - ctr.x)), max(abs(see.top - ctr.y), abs(see.bottom - ctr.y))))
        val inner = m.p("inner") * 0.6f * u
        for (i in 0 until count) {
            val ang = TAU * bunched(frac((i + rng.range(-0.4f, 0.4f)) / count)); val r0 = inner * (1f + (1f - m.p("length")) * rng.range(0f, 1.4f)) + rng.range(0f, 0.05f) * u
            val wd = thick * rng.range(0.4f, 1.6f) * (1f + uneven * (rng.next() * 4f - 1f)).coerceAtLeast(0.15f); val ph = rng.next()
            strip(if (i % 2 == 1) col2 else col, { f -> wd * when (m.i("taper")) { 1 -> 1f - f; 2 -> 1f - abs(2f * f - 1f); else -> f } }) { f ->
                val r = r0 + (end - r0) * f; val a = ang + curve * 1.2f * r / end + wavy * 0.05f * sin(r / (0.09f * u) + TAU * ph) * (0.3f + 0.7f * f)
                PointF(ctr.x + cos(a) * r, ctr.y + sin(a) * r)
            }
        }
        return Effects.Out.DRAWN_NO_CLIP
    }
    val mode = m.i("mode"); val across0 = mode != 2
    var deg = if (mode == 3) m.p("rot") else 0f
    if (mode == 3 && m.p("follow") > 0.5f) ctx.moveTo?.let { mv ->
        // against the way it goes right now
        val a = floatArrayOf(ctx.center.x, ctx.center.y); val z = a.copyOf(); mv(frac(t - 0.012f))?.mapPoints(a); mv(frac(t + 0.012f))?.mapPoints(z)
        if (hypot(z[0] - a[0], z[1] - a[1]) > 0.002f * u) deg = Math.toDegrees(atan2(z[1] - a[1], z[0] - a[0]).toDouble()).toFloat() + 180f
    }
    // (without a camera the picture is turned by the setting already)
    val turn = if (v == null && mode == 3) deg - m.p("rot") else deg
    val seen = RectF(see); if (turn != 0f) Matrix().apply { setRotate(-turn, ctx.center.x, ctx.center.y) }.mapRect(seen)
    c.save(); if (turn != 0f) c.rotate(turn, ctx.center.x, ctx.center.y)
    val lo = if (across0) seen.left else seen.top; val along = (if (across0) seen.width() else seen.height()).coerceAtLeast(1f)
    val qLo = if (across0) seen.top else seen.left; val wide = if (across0) seen.height() else seen.width(); val mid = if (across0) ctx.center.y else ctx.center.x; val cut = m.p("inner") * 0.5f * u
    // steady lines that run on: the same ones all loop long
    val r2 = Rng(9173 + ctx.seed + m.i("seed") * 7717)
    val many = (count * (wide / (if (across0) box.height() else box.width()).coerceAtLeast(1f)).coerceIn(1f, 4f)).roundToInt()
    for (i in 0 until many) {
        val q = qLo + wide * bunched(r2.next()); val len = along * (0.1f + m.p("length") * 0.6f) * r2.range(0.5f, 1.2f); val ph = r2.next(); val pass = along + len
        val s = lo + frac(ph - t * runs) * pass - len
        val wd = thick * r2.range(0.3f, 1.2f) * 0.5f * (1f + uneven * (r2.next() * 4f - 1f)).coerceAtLeast(0.15f)
        if (abs(q - mid) < cut) continue
        strip(if (i % 2 == 1) col2 else col, { f -> val k = if (runs > 0) f else 1f - f; wd * when (ends) { 1 -> (1f - k); 2 -> 1f - abs(2f * k - 1f); else -> 1f } }) { f ->
            val x = s + len * f; val g = (x - lo) / along - 0.5f
            // bent around the free middle
            val y = q + curve * 0.6f * wide * (0.25f - g * g) + wavy * 0.03f * u * sin(TAU * (x / (0.3f * u) + ph))
            if (across0) PointF(x, y) else PointF(y, x)
        }
    }
    c.restore()
    return Effects.Out.DRAWN_NO_CLIP
}

/** The font of choice [k] (0 = none picked). */
private fun fontOf(k: Int): Typeface? = TextFont.entries.getOrNull(k - 1)?.let { Fonts.typeface(TextSettings(font = it)) }

internal fun Effects.symbolExtra(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val p = topAnchor(ctx, m); val sp = m.i("speed").coerceAtLeast(1); val u0 = ctx.unit
    val count = m.i("count").coerceIn(1, 5); val sym0 = m.text.ifBlank { SYMBOLS[m.i("symbol").coerceIn(0, SYMBOLS.size - 1)] }; val sym1 = SYMBOLS.getOrNull(m.i("second") - 1) ?: sym0
    val full0 = (0.06f + m.p("size") * 0.3f) * u0; val shape = ParamPick.of(m.p("drawn")); val badge = m.i("badge"); val face = fontOf(m.i("font"))
    val fill = m.c("color"); val edge = m.c("outline"); val behind = m.c("badgeColor"); val high = m.p("float") * 0.15f * u0
    val measure = Paint().also { it.textSize = 1f; it.typeface = face ?: Typeface.DEFAULT_BOLD }
    val long = if (shape != null) 1f else max(0.6f, max(measure.measureText(sym0), measure.measureText(sym1)))
    // all of them within the frame, however long the text
    val full = min(full0, ctx.frame.width() * 0.92f / ((count - 1) * max(0.8f, long * 0.9f + if (badge > 0) 0.5f else 0f) + long + if (badge > 0) 0.9f else 0.2f))
    val path = Path()
    for (k in 0 until count) {
        val u = frac(ctx.t * sp - k * 0.12f); val off = k - (count - 1) / 2f
        val sym = if ((k + floor(ctx.t * sp - k * 0.12f).toInt().mod(sp)).mod(2) == 0) sym0 else sym1
        val way = m.i("enter"); val come = (u / 0.2f).coerceIn(0f, 1f); val gone = ((1f - u) / 0.15f).coerceIn(0f, 1f)
        val sc = if (way == 0) popScale(u) else gone * when (way) { 2 -> come; 3 -> 1f + 2.2f * (1f - come) * (1f - come); else -> 1f }
        if (sc <= 0.01f || way != 0 && come <= 0.02f) continue
        val a = if (way == 0) 1f else (come * 2f).coerceAtMost(1f)
        val size = full * sc; val step = full * max(0.8f, long * 0.9f + if (badge > 0) 0.5f else 0f)
        var x = p.x + off * step; var y = p.y - size * 0.3f + off * off * full * 0.12f
        when (m.i("path")) {
            1 -> { val dir = if (off < 0f || count == 1 && k == 0) -1f else 1f; x += dir * high * 1.6f * u; y -= high * 4f * u * (1f - u) * 1.3f }
            2 -> { val ang = -PIF / 2 + off * 0.75f; val d = (1f - (1f - u) * (1f - u)) * (high * 2f + full * 0.6f); x = p.x + cos(ang) * d + off * full * 0.2f; y = p.y + sin(ang) * d }
            3 -> { val ang = TAU * (ctx.t * sp + k / count.toFloat()); x = p.x + cos(ang) * (full * 0.9f + high * 1.5f); y = p.y - full * 0.3f + sin(ang) * (full * 0.35f + high * 0.6f) }
            else -> y -= high * u
        }
        if (way == 1) y -= (1f - come) * (1f - come) * 0.35f * u0 + abs(sin(PIF * 2f * ((u - 0.2f) / 0.2f).coerceIn(0f, 1f))) * full * 0.12f
        val l = made { cc ->
            cc.save()
            cc.rotate(m.p("wobble") * sin(TAU * u) + if (way == 2) 360f * (1f - come) * (1f - come) else 0f, x, y)
            // (text stands on its line: the middle of what is drawn)
            val my = y - size * 0.36f; val rx = size * (long * 0.5f + 0.35f); val ry = size * 0.72f
            if (badge > 0) {
                path.reset()
                when (badge) {
                    1 -> path.addCircle(x, my, max(rx, ry), Path.Direction.CW)
                    2 -> { path.addRoundRect(x - rx, my - ry, x + rx, my + ry, ry * 0.6f, ry * 0.6f, Path.Direction.CW); path.moveTo(x - size * 0.3f, my + ry * 0.9f); path.lineTo(x - size * 0.45f, my + ry * 1.6f); path.lineTo(x + size * 0.1f, my + ry * 0.9f); path.close() }
                    3 -> { for (j in 0 until 9) { val q = TAU * j / 9f; path.addCircle(x + cos(q) * rx * 0.75f, my + sin(q) * ry * 0.7f, size * 0.42f, Path.Direction.CW) }; path.addOval(x - rx * 0.8f, my - ry * 0.8f, x + rx * 0.8f, my + ry * 0.8f, Path.Direction.CW)
                        path.addCircle(x - size * 0.5f, my + ry * 1.45f, size * 0.15f, Path.Direction.CW); path.addCircle(x - size * 0.72f, my + ry * 1.8f, size * 0.08f, Path.Direction.CW) }
                    else -> { for (j in 0 until 28) { val q = TAU * j / 28f; val r = if (j % 2 == 0) 1.45f else 1f; val px = x + cos(q) * rx * r; val py = my + sin(q) * max(ry, rx * 0.6f) * r; if (j == 0) path.moveTo(px, py) else path.lineTo(px, py) }; path.close() }
                }
                path.fillType = Path.FillType.WINDING
                cc.drawPath(path, colored(edge or BLACK, 1f, size * 0.1f)); cc.drawPath(path, colored(behind))
            }
            if (m.p("lines") > 0.5f) for (j in 0 until 10) {
                // little strokes around it while it comes
                val q = TAU * (j + 0.5f) / 10f; val r0 = max(rx, ry) * (1.15f + 0.5f * come); val r1 = r0 + size * 0.32f
                cc.drawLine(x + cos(q) * r0, my + sin(q) * r0, x + cos(q) * r1, my + sin(q) * r1, colored(fill, (1f - (u - 0.1f) / 0.35f).coerceIn(0f, 1f), size * 0.06f))
            }
            if (shape != null) {
                OwnShape.path(path, shape, x, my, size * 0.55f)
                cc.drawPath(path, colored(edge, 1f, size * 0.16f)); cc.drawPath(path, colored(fill))
            } else outlinedText(cc, sym, x, y, size, fill, edge, face = face)
            cc.restore()
        }
        l.draw(c, 0f, 0f, paintOf(null, a))
    }
    return Effects.Out.DRAWN_NO_CLIP
}

internal fun Effects.captionExtra(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val all = m.text; if (all.isBlank()) return Effects.Out.NONE
    val n = m.i("speed").coerceAtLeast(1); val fr = ctx.frame; val u = ctx.unit
    // paragraphs one after the other, each with the whole of its animation
    val parts = if (m.p("turns") > 0.5f) all.split(Regex("\n\\s*\n")).filter { it.isNotBlank() } else listOf(all)
    val whole = ctx.t * parts.size; val text = parts[floor(whole).toInt().coerceIn(0, parts.size - 1)].trim('\n')
    val f = frac(ctx.t * parts.size * n)
    val size0 = (0.05f + m.p("size") * 0.16f) * u; val maxW = w * m.p("wide"); val track = m.p("track")
    val pt = Paint(Paint.ANTI_ALIAS_FLAG); pt.typeface = fontOf(m.i("font")) ?: runCatching { Typeface.create("sans-serif-black", Typeface.NORMAL) }.getOrDefault(Typeface.DEFAULT_BOLD); pt.textSize = size0
    fun wide(s: String) = pt.measureText(s) + max(0, s.length - 1) * track * pt.textSize
    // too long: broken between words when a width is set, else made smaller as before
    val lines = ArrayList<String>()
    for (raw in text.split('\n')) {
        if (m.p("wide") >= 0.939f) { lines += raw; continue }
        var now = ""
        for (word in raw.split(' ')) { val next = if (now.isEmpty()) word else "$now $word"; if (now.isNotEmpty() && wide(next) > maxW) { lines += now; now = word } else now = next }
        lines += now
    }
    val widest = lines.maxOf { wide(it) }.coerceAtLeast(1f)
    val ts = if (widest > maxW) size0 * maxW / widest else size0
    pt.textSize = ts
    val fm = pt.fontMetrics; val lineH = (fm.descent - fm.ascent) * 0.95f * m.p("lead"); val blockW = min(widest, maxW); val blockH = lineH * (lines.size - 1) + (fm.descent - fm.ascent)
    val margin = size0 * 0.75f
    var cx = fr.centerX(); var cy = when (m.i("place")) { 0 -> fr.top + margin + (blockH - lineH) / 2f * (if (lines.size > 1) 1f else 0f); 1 -> fr.bottom - margin - (blockH - lineH) / 2f * (if (lines.size > 1) 1f else 0f); else -> ctx.center.y }
    if (m.i("place") == 2) ctx.anchor(m.anchor)?.let { cx = it.x; cy = it.y } ?: run { cx = ctx.center.x }
    val anim = m.i("anim"); var scale = 1f
    if (anim == 1) { cx += size0 * 0.12f * jitter(ctx.t, n * parts.size * 3, 0.5f); cy += size0 * 0.12f * jitter(ctx.t, n * parts.size * 3, 1.9f) }
    if (anim == 2) scale = 1f + 0.35f * exp(-f * 7f)
    val fill = m.c("color"); val sung = m.c("sung"); val stroke = m.c("stroke"); val strokeW = ts * 0.22f * m.p("outline")
    val total = lines.sumOf { it.length }.coerceAtLeast(1); val words = lines.sumOf { l -> l.split(' ').count { it.isNotEmpty() } }.coerceAtLeast(1)
    val left = when (m.i("align")) { 1 -> 0f; 2 -> 1f; else -> 0.5f }
    fun x0(l: String) = cx - blockW / 2f + (blockW - wide(l)) * left
    fun y0(i: Int) = cy - lineH * (lines.size - 1) / 2f - (fm.ascent + fm.descent) / 2f + lineH * i
    c.save(); c.scale(scale, scale, cx, cy)
    if (m.p("tilt") != 0f) c.rotate(m.p("tilt"), cx, cy)
    val pad = ts * 0.35f; val box = RectF(cx - blockW / 2 - pad * 1.4f, y0(0) + fm.ascent * 0.92f - pad * 0.5f, cx + blockW / 2 + pad * 1.4f, y0(lines.size - 1) + fm.descent * 0.8f + pad * 0.5f); val bar = colored(m.c("barColor"))
    when (m.i("box")) {
        1 -> c.drawRoundRect(box, ts * 0.35f, ts * 0.35f, bar)
        2 -> { val path = Path().apply { addRoundRect(box, ts * 0.5f, ts * 0.5f, Path.Direction.CW)
            // its tail toward the element
            val up = ctx.center.y < box.centerY(); val y = if (up) box.top + 1f else box.bottom - 1f; val s = if (up) -1f else 1f; val x = (cx + (ctx.center.x - cx) * 0.4f).coerceIn(box.left + ts, max(box.left + ts, box.right - ts))
            moveTo(x - ts * 0.35f, y); lineTo(x + (ctx.center.x - x).coerceIn(-ts, ts) * 0.6f, y + s * ts * 0.7f); lineTo(x + ts * 0.35f, y); close(); fillType = Path.FillType.WINDING }
            c.drawPath(path, bar) }
        3 -> { val path = Path(); val k = 9; path.moveTo(box.left, box.top); path.lineTo(box.right, box.top); for (i in 0..k) path.lineTo(box.right - (if (i % 2 == 0) 0f else ts * 0.12f), box.top + box.height() * i / k); for (i in k downTo 0) path.lineTo(box.left + (if (i % 2 == 0) 0f else ts * 0.12f), box.top + box.height() * i / k); path.close()
            c.save(); c.rotate(-1.5f, cx, cy); bar.alpha = bar.alpha * 4 / 5; c.drawPath(path, bar); c.restore() }
        4 -> for ((i, l) in lines.withIndex()) if (l.isNotBlank()) { val a = x0(l) - pad * 0.7f; val z = x0(l) + wide(l) + pad * 0.7f; val y = y0(i); val path = Path().apply { moveTo(a, y + fm.ascent * 0.72f); lineTo(z, y + fm.ascent * 0.82f); lineTo(z + ts * 0.08f, y + fm.descent * 0.5f); lineTo(a - ts * 0.06f, y + fm.descent * 0.65f); close() }; c.drawPath(path, bar) }
        else -> if (m.p("bar") > 0.5f) c.drawRect(fr.left, min(box.top, cy - size0 * 0.75f), fr.right, max(box.bottom, cy + size0 * 0.75f), bar)
    }
    val drawn = made { cc ->
        var index = 0; var word = 0
        for ((li, line) in lines.withIndex()) {
            var x = x0(line); val y = y0(li); var inWord = false; val from = x; val lw = wide(line).coerceAtLeast(1f)
            for (ch in line) {
                if (ch == ' ') inWord = false else if (!inWord) { inWord = true; word++ }
                val s = ch.toString(); val cw = pt.measureText(s); var oy = 0f; var a = 1f; var color = fill; var pop = 1f
                when (anim) {
                    3 -> oy = ts * 0.18f * sin(TAU * f + index * 0.6f)
                    4 -> color = Color.HSVToColor(floatArrayOf((index * 30f + 360f * f) % 360f, 0.85f, 1f))
                    5 -> a = if (index < (f * 1.4f * total).toInt()) 1f else 0f
                    6 -> oy = -ts * 0.3f * abs(sin(PIF * (f * 2f - index * 0.15f)))
                    7 -> a = ((f * 1.6f - index.toFloat() / total) * 4f).coerceIn(0f, 1f) * ((1f - f) * 8f).coerceIn(0f, 1f)
                    // one word after another pops in, then all go together
                    8 -> { val q = f * 1.35f * words - (word - 1); a = if (q <= 0f) 0f else ((1f - f) * 8f).coerceIn(0f, 1f); pop = if (q < 0.5f) 1.35f - 0.7f * q.coerceAtLeast(0f) else 1f }
                }
                if (a > 0f) {
                    cc.save(); if (pop != 1f) cc.scale(pop, pop, x + cw / 2, y - ts * 0.35f)
                    if (strokeW > 0f && Color.alpha(stroke) > 0) { pt.style = Paint.Style.STROKE; pt.strokeWidth = strokeW; pt.strokeJoin = Paint.Join.ROUND; pt.color = colorArgb(stroke, a); cc.drawText(s, x, y + oy, pt) }
                    pt.style = Paint.Style.FILL; pt.color = colorArgb(color, a); cc.drawText(s, x, y + oy, pt)
                    if (anim == 9) {
                        // the sung part, letter by letter through all the lines
                        val before = lines.take(li).sumOf { wide(it).toDouble() }.toFloat(); val sum = lines.sumOf { wide(it).toDouble() }.toFloat().coerceAtLeast(1f)
                        val edge = from + (f * 1.12f * sum - before).coerceIn(0f, lw)
                        if (edge > x) { cc.clipRect(x - ts, y - ts * 2, min(edge, x + cw), y + ts); pt.color = sung; cc.drawText(s, x, y, pt) }
                    }
                    cc.restore()
                }
                x += cw + track * ts; index++
            }
        }
    }
    val drop = m.p("drop"); val aura = m.p("aura"); val dc = m.c("dropColor")
    if (aura > 0f) { val g = softened(drawn, aura * 0.6f * ts + 1f); for (k in 0..1) stain(c, g, dc, min(1f, 0.6f + aura)) }
    if (drop > 0f) stain(c, softened(drawn, ts * 0.05f), dc, 0.9f, dx = drop * ts * 0.3f, dy = drop * ts * 0.3f)
    drawn.draw(c, 0f, 0f, null)
    c.restore()
    return Effects.Out.DRAWN_NO_CLIP
}

internal fun Effects.frameExtra(m: VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val whole = RectF(ctx.bounds); val outK = m.p("out"); val u = ctx.unit; val kind = m.i("kind"); val bd = (0.01f + m.p("size") * 0.08f) * u; val col = m.c("color"); val tilt = m.p("angle")
    val round = m.p("round") * min(whole.width(), whole.height()) * 0.3f; val zoom = m.p("zoom"); val up = m.p("shiftY") * 0.5f * whole.height()
    // (one that sticks out of its frame: the frame only starts further down)
    val b = RectF(whole).apply { top += height() * 0.5f * outK }
    // the picture as it lies in the frame
    val place = Matrix().apply { setScale(zoom, zoom, whole.centerX(), whole.centerY()); postTranslate(0f, up) }
    val moved = zoom != 1f || up != 0f
    val inside = if (!moved && round <= 0f && outK <= 0f) ctx.layer else made { cc ->
        // (sticking out: free above the middle of the window)
        cc.clipPath(Path().apply { addRoundRect(b, round, round, Path.Direction.CW); if (outK > 0f) addRect(-w.toFloat(), -h.toFloat(), 2f * w, b.top + b.height() * 0.4f, Path.Direction.CW) }); ctx.layer.draw(cc, place, paintOf())
    }
    val mine = kind == 0 || kind >= 4
    val foot = bd * (if (kind == 0) 2.5f else 0f) + m.p("foot") * 5f * bd
    val o = when (kind) {
        5 -> RectF(b.left - bd * 0.6f, b.top - bd * 2.2f, b.right + bd * 0.6f, b.bottom + bd * 2.2f)
        6 -> RectF(b.left - bd, b.top - bd * 2.6f, b.right + bd, b.bottom + bd * 3.4f + foot)
        else -> RectF(b.left - bd, b.top - bd, b.right + bd, b.bottom + bd + foot)
    }
    val corner = if (kind == 6) bd * 0.9f + round else if (round > 0f) round + bd * 0.7f else 0f
    fun frame(cc: Canvas) {
        if (kind != 5) cc.drawRoundRect(o, corner, corner, colored(col).also { it.setShadowLayer(bd * 0.4f, 0f, bd * 0.2f, Color.argb(90, 0, 0, 0)) })
        val over = made { t ->
            t.drawRoundRect(o, corner, corner, colored(if (kind == 5) 0xFF141416.toInt() else col))
            val look = m.i("look")
            if (look > 0) {
                val across = floatArrayOf(1f, 0f, (if (look == 3) 0.02f else 0.4f) * u, max(1f, (if (look == 1) 0.012f else 0.003f) * u), look * 7f, if (look == 1) 3f else 2f)
                stain(t, fieldLayer(ctx.layer, ExtraKernels.Field.BRUSH, across), if (look == 1) 0xFF3B2008.toInt() else BLACK, if (look == 1) 0.55f else 0.16f, BlendMode.SRC_ATOP)
                if (look != 3) t.drawRect(o, paintOf(BlendMode.SRC_ATOP).also { it.shader = LinearGradient(o.left, o.top, o.right, o.bottom, if (look == 2) intArrayOf(0x66FFFFFF, 0x33000000, 0x88FFFFFF.toInt(), 0x44000000) else intArrayOf(0x33FFFFFF, 0x33000000), null, Shader.TileMode.CLAMP) })
                if (look != 3) { t.drawRoundRect(o, corner, corner, colored(-1, 0.35f, bd * 0.1f).also { it.blendMode = BlendMode.SRC_ATOP }); t.drawRoundRect(b, round, round, colored(BLACK, 0.4f, bd * 0.12f)) }
            }
            if (kind == 5) { val s = bd * 0.9f; val n = max(3, (o.width() / (s * 1.9f)).roundToInt()); for (i in 0 until n) for (y in listOf(o.top + bd * 0.6f, o.bottom - bd * 0.6f - s)) { val x = o.left + o.width() * (i + 0.5f) / n - s / 2; t.drawRoundRect(x, y, x + s, y + s, s * 0.25f, s * 0.25f, paintOf(BlendMode.CLEAR)) } }
            if (kind == 6) { t.drawRoundRect(RectF(b.left, o.top + bd * 0.6f, b.right, b.top - bd * 0.5f), bd * 0.5f, bd * 0.5f, colored(-1, 0.75f)); t.drawRoundRect(RectF(b.left, b.bottom + bd * 0.6f, b.right, o.bottom - bd * 0.7f), bd * 0.5f, bd * 0.5f, colored(-1, 0.75f)); t.drawRoundRect(RectF(o).apply { inset(bd * 0.2f, bd * 0.2f) }, corner, corner, colored(BLACK, 0.35f, bd * 0.12f)) }
        }
        over.draw(cc, 0f, 0f, null)
        cc.drawRoundRect(b, round, round, colored(0xFF1E1E1E.toInt()))
    }
    c.save(); if (tilt != 0f) c.rotate(tilt, b.centerX(), b.centerY())
    for (k in m.i("behind") downTo 1) { c.save(); c.rotate((if (k % 2 == 0) 1f else -1f) * (3f + k * 2.2f), b.centerX(), b.centerY()); c.drawRoundRect(o, corner, corner, colored(lerpColor(col, BLACK, 0.1f * k)).also { it.setShadowLayer(bd * 0.4f, 0f, bd * 0.2f, Color.argb(80, 0, 0, 0)) }); c.restore() }
    if (mine) {
        frame(c)
        inside.draw(c, 0f, 0f, null)
        if (m.text.isNotBlank() && kind != 5) {
            val face = if (kind == 6) Typeface.DEFAULT_BOLD else Typeface.create(Typeface.SERIF, Typeface.ITALIC); val p = colored(0xFF282832.toInt()); p.typeface = face; p.textAlign = Paint.Align.CENTER; p.textSize = bd * (if (kind == 6) 1.2f else 1.4f)
            if (kind == 6) c.drawText(m.text, b.centerX(), (o.top + bd * 0.6f + b.top - bd * 0.5f) / 2 + p.textSize * 0.35f, p) else if (foot > 0f) c.drawText(m.text, o.centerX(), (b.bottom + o.bottom) / 2 + p.textSize * 0.35f, p)
        }
    } else drawEffect(ExtraSpecs.plain(m).with("angle" to 0), ctx.withLayer(inside), c)
    val inner = m.p("inner")
    if (inner > 0f && mine) { val e = bd * 0.45f; c.drawRoundRect(RectF(b).apply { inset(-e, -e) }, round + e, round + e, colored(m.c("lineColor"), 1f, max(1f, bd * 0.3f * inner))) }
    when (m.i("hold")) {
        1 -> for ((x, y, a) in listOf(Triple(o.left + bd, o.top + bd * 0.4f, -38f), Triple(o.right - bd, o.top + bd * 0.4f, 38f))) { c.save(); c.rotate(a, x, y); c.drawRect(x - bd * 2.4f, y - bd * 0.75f, x + bd * 2.4f, y + bd * 0.75f, colored(0xCCF1E6B8.toInt())); c.drawRect(x - bd * 2.4f, y - bd * 0.75f, x + bd * 2.4f, y - bd * 0.3f, colored(0x44FFFFFF)); c.restore() }
        2 -> { val x = o.centerX(); val y = o.top + bd * 0.2f; val r = bd * 0.95f; c.drawCircle(x + r * 0.35f, y + r * 0.55f, r, colored(BLACK, 0.3f)); c.drawCircle(x, y, r, colored(0xFFD8283A.toInt())); c.drawCircle(x, y, r * 0.55f, colored(0xFFB01525.toInt())); c.drawCircle(x - r * 0.35f, y - r * 0.4f, r * 0.24f, colored(-1, 0.8f)) }
        3 -> { val s = bd * 2.6f; for ((x, y, d) in listOf(Triple(o.left, o.top, 1f to 1f), Triple(o.right, o.top, -1f to 1f), Triple(o.right, o.bottom, -1f to -1f), Triple(o.left, o.bottom, 1f to -1f))) { val e = bd * 0.25f; val p = Path().apply { moveTo(x - d.first * e, y - d.second * e); lineTo(x + d.first * s, y - d.second * e); lineTo(x - d.first * e, y + d.second * s); close() }; c.drawPath(p, colored(0xFF22222A.toInt())) } }
    }
    c.restore()
    return Effects.Out.DRAWN_NO_CLIP
}
