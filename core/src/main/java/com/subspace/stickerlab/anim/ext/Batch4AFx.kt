package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Edge and outline looks. Most are passes over the signed distance to the shape's outline (negative
 * inside). All widths come from the element's own size ([size4]), so they survive a zoomed-out view.
 * Every effect has a plan (the per-frame values, shared with its GPU port in GpuBatch4*) and a
 * per-pixel function that the GPU body mirrors line by line.
 */

/** The per-frame values of one edge look: distances needed outside / inside, uniforms A, B, C and colors. */
internal class Plan4(
    val reach: Float, val depth: Float,
    val a: FloatArray, val b: FloatArray = FloatArray(4), val c: FloatArray = FloatArray(4),
    val c1: Int = 0, val c2: Int = 0, val c3: Int = 0,
)

internal fun v4(x: Float = 0f, y: Float = 0f, z: Float = 0f, w: Float = 0f) = floatArrayOf(x, y, z, w)

/** The distances of the pixels of a pass: [sd] = distance to the outline, negative inside. */
internal class Edge4(private val w: Int, private val h: Int, private val dOut: FloatArray, private val dIn: FloatArray) {
    fun sdi(i: Int) = if (dIn[i] > 0f) 0.5f - dIn[i] else dOut[i] - 0.5f
    fun sd(x: Float, y: Float) = sdi(floor(y).toInt().coerceIn(0, h - 1) * w + floor(x).toInt().coerceIn(0, w - 1))
    /** The slope of the distance over [k] px: points out of the shape. */
    fun gx(x: Int, y: Int, k: Float) = sd(x + k, y.toFloat()) - sd(x - k, y.toFloat())
    fun gy(x: Int, y: Int, k: Float) = sd(x.toFloat(), y + k) - sd(x.toFloat(), y - k)
}

internal fun interface Look4 { fun at(e: Edge4, s: Int, x: Int, y: Int, sd: Float): Int }

/** A pass running [f] on every pixel with its distance to the outline. */
internal fun Gx.edgePass(pl: Plan4, f: Look4) = PassFn { src, dst ->
    val dOut = Px.distance(src, w, h, outside = true, cap = pl.reach)
    val dIn = Px.distance(src, w, h, outside = false, cap = pl.depth)
    val e = Edge4(w, h, dOut, dIn)
    for (y in 0 until h) for (x in 0 until w) {
        val i = y * w + x
        dst[i] = f.at(e, src[i], x, y, e.sdi(i))
    }
}

/** The element's size in pixels: what every width of these looks is a share of. */
internal val Gx.size4: Float get() = min(max(bounds.width(), bounds.height()), u * 1.5f).coerceAtLeast(12f)

/** [color] with its alpha scaled by [a] (0..1). */
internal fun Gx.k4(color: Int, a: Float) = withA(color, ink(cl(a) * A(color) / 255f))
/** 1 near the shape, 0 before the distance cap: long tails end there instead of tinting the whole layer. */
internal fun Gx.win4(pl: Plan4, sd: Float) = sm(pl.reach - 1f, pl.reach * 0.6f, sd)
/** Brightness added to [s]. */
internal fun Gx.add4(s: Int, v: Float) = rgb(A(s), rf(s) + v, gf(s) + v, bf(s) + v)
/** Coverage of a line of half width [hw] at distance [d] from its middle. */
internal fun Gx.line4(d: Float, hw: Float) = cl(hw + 0.5f - abs(d))
internal fun Gx.turns4(x: Int, y: Int) = turnsOf(y + 0.5f - cy, x + 0.5f - cx)
internal fun Gx.rr4(x: Int, y: Int): Float { val dx = x + 0.5f - cx; val dy = y + 0.5f - cy; return sqrt(dx * dx + dy * dy) }
internal fun hyp4(a: Float, b: Float) = sqrt(a * a + b * b)
internal fun rad4(deg: Float) = deg * (TAU / 360f)

// ---- chisel bevel -----------------------------------------------------------------------------------

internal fun Gx.planChisel(): Plan4 {
    val e = size4
    val wd = max(3f, (0.04f + p("size") * 0.13f) * e)
    val n = i("facets").coerceAtLeast(3)
    return Plan4(3f, wd + e * 0.5f + 3f, v4(wd, n.toFloat(), rad4(p("angle")) + TAU * fr(sp * t), cos(3.1416f / n)), v4(p("turn") / 360f, p("crease")), c1 = col("color"))
}

private fun Gx.chisel(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val wd = pl.a[0]; val n = pl.a[1]; val d = -sd
    if (A(s) == 0 || d < 0f) s else {
        val v = (turns4(x, y) + pl.b[0]) * n
        val f = fr(v) - 0.5f
        val rr = rr4(x, y)
        // the flat face is a polygon: the bevel is deeper in the middle of each facet than at its corners
        val bev = wd * 0.6f + (rr + d) * (1f - pl.a[3] / cos(f * TAU / n))
        if (d > bev + 1.5f) s else {
            val lit = cos((floor(v) + 0.5f) / n * TAU - pl.b[0] * TAU - pl.a[2])
            var o = add4(s, (lit * 0.36f + (d / max(1f, bev) - 0.5f) * 0.14f) * amt)
            if (lit > 0.6f) o = mixRgb(o, pl.c1, (lit - 0.6f) / 0.4f * 0.55f * amt)
            o = mix(o, s, sm(bev - 0.5f, bev + 0.5f, d))
            // the hard creases: between facets, round the face and along the outer edge
            o = add4(o, line4((0.5f - abs(f)) * TAU * rr / n, 0.55f) * 0.4f * pl.b[1] * amt)
            o = add4(o, line4(d - bev, 0.7f) * (0.25f + 0.3f * lit) * pl.b[1] * amt)
            add4(o, -line4(d - 0.8f, 0.6f) * 0.3f * pl.b[1] * amt)
        }
    }
}

// ---- sticker peel edge ------------------------------------------------------------------------------

internal fun Gx.planPeel(): Plan4 {
    val e = size4
    val wd = max(2f, (0.02f + p("size") * 0.08f) * e)
    val lift = amt * (0.6f + 0.4f * (if (sp == 0) 1f else pulse(n)))
    val a = rad4(p("angle"))
    val off = lift * 0.14f * e
    return Plan4(wd + off * 2f + 4f, off + 3f, v4(wd, cos(a), sin(a), off), v4(e * 0.5f + wd, lift, p("shadow"), p("line")), v4(p("part")), c1 = col("paper"))
}

private fun Gx.peel(pl: Plan4) = Look4 { e, s, x, y, sd ->
    val wd = pl.a[0]; val off = pl.a[3]; val lift = pl.b[1]
    val q = ((x + 0.5f - cx) * pl.a[1] + (y + 0.5f - cy) * pl.a[2]) / pl.b[0]
    val w8 = sm(0.1f - pl.c[0], 1.1f - pl.c[0], q)
    val o = off * w8
    val soft = 1.5f + o * 0.6f
    val sh = sm(wd + soft, wd - soft, e.sd(x - o * 0.5f, y - o)) * (0.35f + 0.25f * w8) * pl.b[2]
    var paper = add4(pl.c1, -0.28f * w8 * lift)
    paper = add4(paper, 0.4f * lift * exp(-((q - 0.78f) / 0.09f).let { it * it }))
    // a hairline around the die cut so white paper shows on white
    paper = mixRgb(paper, 0xFF707888.toInt(), line4(sd - wd + 1f, 0.6f) * pl.b[3])
    val top = overPx(s, k4(paper, wd - sd + 0.5f))
    overPx(top, k4(0xFF000000.toInt(), sh))
}

// ---- torn edge --------------------------------------------------------------------------------------

internal fun Gx.planTorn(): Plan4 {
    val e = size4
    val wd = (0.015f + p("size") * 0.08f) * e
    val amp = amt * max(3f, 0.12f * e)
    val st = if (sp == 0) 0 else step(n)
    return Plan4(wd + amp + 4f, amp + 4f, v4(wd, amp, max(3f, 0.085f * e * p("scale")), max(2f, 0.025f * e * p("scale"))), v4(st * 17f, max(1.5f, 0.035f * e * p("fibers"))), c1 = col("paper"))
}

private fun Gx.torn(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val sh = pl.b[0]
    val n1 = noise(x / pl.a[2] + sh, y / pl.a[2], 1); val n2 = noise(x / pl.a[3], y / pl.a[3] + sh, 2)
    val cut = sd - pl.a[0] - pl.a[1] * ((n1 - 0.5f) * 1.5f + (n2 - 0.5f) * 0.7f)
    val cov = cl(0.5f - cut)
    if (cov <= 0f) 0 else {
        val fine = noise(x / 2f, y / 2f, 3)
        val fw = pl.b[1] * (0.3f + 1.4f * fine)
        val fib = cl(1f + cut / fw)
        var o = overPx(s, k4(add4(pl.c1, (fine - 0.5f) * 0.1f), 1f))
        o = mixRgb(o, add4(pl.c1, 0.2f - 0.3f * noise(x / 1.5f, y / 1.5f, 4)), cl(fib * 1.6f))
        fade(o, cov)
    }
}

// ---- stamp perforation ------------------------------------------------------------------------------

internal fun Gx.planStamp(): Plan4 {
    val e = size4
    val wd = max(3f, (0.045f + p("size") * 0.1f) * e)
    val count = i("count").coerceAtLeast(4)
    val r = max(1.2f, min(wd * 0.75f, 3.1416f * (e + wd * 2f) / count * 0.34f) * (0.3f + 0.7f * amt))
    val off = max(1.5f, 0.025f * e)
    return Plan4(wd + off * 2f + r + 3f, 4f, v4(wd, r, count.toFloat(), fr(sp * t)), v4(off, i("shape").toFloat(), p("line"), p("shadow")), c1 = col("paper"))
}

private fun Gx.stamp(pl: Plan4) = Look4 { e, s, x, y, sd ->
    val wd = pl.a[0]; val r = pl.a[1]; val n = pl.a[2]; val off = pl.b[0]
    val q = fr(turns4(x, y) * n - pl.a[3]) - 0.5f
    val arc = q / n * TAU * rr4(x, y)
    val far = when (pl.b[1].toInt()) {
        1 -> max(abs(arc), abs(sd - wd)) * 1.1f
        2 -> (abs(arc) + abs(sd - wd)) * 0.8f
        else -> hyp4(arc, sd - wd)
    }
    val hole = cl(far - r + 0.5f)
    var paper = mixRgb(pl.c1, 0xFF5A6070.toInt(), line4(sd - wd * 0.38f, 0.6f) * pl.b[2])
    paper = k4(paper, cl(wd - sd + 0.5f) * hole)
    val sh = sm(wd + 2f, wd - 2f, e.sd(x - off, y - off)) * pl.b[3]
    overPx(overPx(s, paper), k4(0xFF000000.toInt(), sh * cl(sd + 0.5f)))
}

// ---- inner stroke pulse -----------------------------------------------------------------------------

internal fun Gx.planInner(): Plan4 {
    val e = size4
    val gap = max(1f, 0.02f * e * p("gap"))
    val base = max(2f, (0.02f + p("size") * 0.08f) * e)
    val br = if (sp == 0) 0f else sin(TAU * sp * t)
    val wd = max(0.8f, base * (1f + 0.75f * br))
    return Plan4(3f, gap + wd + base * 2f + 4f, v4(gap, wd, base), v4(p("echo"), i("dashes").toFloat(), fr(sp * t)), v4(p("fade")), c1 = col("color"))
}

private fun Gx.inner(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val d = -sd; val gap = pl.a[0]; val wd = pl.a[1]
    if (A(s) == 0 || d < 0f) s else {
        val main = cl(d - gap + 0.5f) * cl(gap + wd - d + 0.5f)
        val echo = line4(d - gap - wd - pl.a[2] * 0.7f, 0.6f) * pl.b[0]
        val n = pl.b[1]
        val dash = if (n < 0.5f) 1f else cl((0.3f - abs(fr(turns4(x, y) * n - pl.b[2]) - 0.5f)) * TAU * rr4(x, y) / n + 0.5f)
        val inward = 1f - pl.c[0] * cl((d - gap) / wd)
        mixRgb(s, pl.c1, max(main * inward, echo) * dash * amt)
    }
}

// ---- sketchy outline --------------------------------------------------------------------------------

internal fun Gx.planSketch(): Plan4 {
    val e = size4
    val off = (0.015f + p("size") * 0.08f) * e
    val amp = amt * max(2f, 0.07f * e)
    val wd = max(0.6f, 0.007f * e * p("lineW"))
    val st = if (sp == 0) 0 else step(abs(sp))
    return Plan4(off + amp * 2f + wd * 4f + 3f + wd * 1.5f * max(0, i("lines") - 2), amp * 2f + wd + 3f, v4(off, amp, wd, st * 31f), v4(max(4f, 0.16f * e * p("scale")), max(1.5f, 0.015f * e), p("grain"), i("lines").toFloat()), c1 = col("color"))
}

private fun Gx.sketch(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val off = pl.a[0]; val amp = pl.a[1]; val wd = pl.a[2]; val f = pl.b[0]; val gr = pl.b[1]
    var rest = 1f
    for (j in 0 until pl.b[3].toInt()) {
        val sh = pl.a[3] + j * 57f
        val nz = noise(x / f + sh, y / f, 3 + j) - 0.5f
        val cov = line4(sd - off - nz * amp * 2.4f - j * wd * 1.5f, wd)
        val grain = 0.6f + (0.4f - pl.b[2]) + pl.b[2] * noise(x / gr + sh, y / gr, 9)
        rest *= 1f - cov * grain * (if (j == 0) 1f else 0.85f)
    }
    overPx(k4(pl.c1, 1f - rest), s)
}

// ---- gradient outline -------------------------------------------------------------------------------

internal fun Gx.planGradient(): Plan4 {
    val wd = max(2f, (0.02f + p("size") * 0.1f) * size4)
    val gap = p("gap") * 0.2f * size4
    return Plan4(wd * 4f + 3f + gap, 3f, v4(wd, i("cycles").toFloat(), fr(sp * t)), v4(i("flow").toFloat(), size4, p("glow"), gap), v4(i("dashes").toFloat(), fr(i("run") * t), p("cover") * 0.5f), c1 = col("a"), c2 = col("b"), c3 = col("c"))
}

private fun Gx.gradientOl(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val wd = pl.a[0]
    val d = sd - pl.b[3]
    val along = when (pl.b[0].toInt()) {
        1 -> d / wd
        2 -> (y + 0.5f - cy) / pl.b[1] + 0.5f
        3 -> (x + 0.5f - cx) / pl.b[1] + 0.5f
        else -> turns4(x, y)
    }
    val q = fr(along * pl.a[1] - pl.a[2]) * 3f
    val cc = if (q < 1f) mix(pl.c1, pl.c2, q) else if (q < 2f) mix(pl.c2, pl.c3, q - 1f) else mix(pl.c3, pl.c1, q - 2f)
    var a = cl(wd - d + 0.5f)
    if (d > wd) a = max(a, exp(-(d - wd) / (wd * 0.7f)) * pl.b[2] * win4(pl, sd))
    if (pl.b[3] > 0f) a *= cl(d + 0.5f)
    if (pl.c[0] > 0.5f) a *= cl((pl.c[2] - abs(fr(turns4(x, y) * pl.c[0] - pl.c[1]) - 0.5f)) * TAU * rr4(x, y) / pl.c[0] + 0.5f)
    overPx(s, k4(cc, a * amt))
}

// ---- outline gap dashes -----------------------------------------------------------------------------

internal fun Gx.planDashes(): Plan4 {
    val e = size4
    val wd = max(1.5f, (0.012f + p("size") * 0.05f) * e)
    val off = wd * 0.5f + max(2f, 0.035f * e) * p("away")
    return Plan4(off + wd * (if (i("ends") == 2) 1.6f else 1f) + 3f, 3f, v4(wd, off, i("count").toFloat(), fr(sp * t)), v4(p("dash") * 0.5f, i("ends").toFloat()), c1 = col("color"))
}

private fun Gx.dashes(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val wd = pl.a[0]; val n = pl.a[2]
    val period = TAU * rr4(x, y) / n
    val ends = pl.b[1].toInt()
    val arc = (fr(turns4(x, y) * n - pl.a[3]) - 0.5f) * period + (if (ends == 2) abs(sd - pl.a[1]) - wd * 0.5f else 0f)
    val half = max(0f, period * pl.b[0] - wd * 0.5f)
    val d = if (ends == 0) hyp4(max(0f, abs(arc) - half), sd - pl.a[1]) - wd * 0.5f
    else max(abs(arc) - half - wd * 0.5f, abs(sd - pl.a[1]) - wd * (if (ends == 2) 1f else 0.5f))
    overPx(k4(pl.c1, cl(0.5f - d) * amt), s)
}

// ---- offset duplicate outline -----------------------------------------------------------------------

internal fun Gx.planDup(): Plan4 {
    val e = size4
    val a = rad4(p("angle")) + TAU * fr(sp * t)
    val dist = amt * 0.18f * e
    val wd = max(1.2f, (0.008f + p("size") * 0.035f) * e)
    val more = dist * (i("copies") - 1)
    return Plan4(dist * 2f + wd + 4f + more, dist + wd + 4f + more, v4(cos(a) * dist, sin(a) * dist, wd), v4(i("copies").toFloat(), i("style").toFloat()), c1 = col("color"), c2 = col("far"))
}

private fun Gx.dup(pl: Plan4) = Look4 { e, s, x, y, _ ->
    val copies = pl.b[0].toInt(); val filled = pl.b[1] > 0.5f
    var out = if (filled) 0 else s
    for (j in copies downTo 1) {
        val d = e.sd(x - pl.a[0] * j, y - pl.a[1] * j)
        val cc = if (j == 1) pl.c1 else mix(pl.c1, pl.c2, (j - 1f) / (copies - 1f))
        out = overPx(k4(cc, if (filled) cl(pl.a[2] - d + 0.5f) else line4(d - pl.a[2] * 0.5f, pl.a[2] * 0.5f)), out)
    }
    if (filled) overPx(s, out) else out
}

// ---- notched outline --------------------------------------------------------------------------------

internal fun Gx.planNotch(): Plan4 {
    val wd = max(3f, (0.035f + p("size") * 0.1f) * size4)
    return Plan4(wd + 4f, 3f, v4(wd, i("count").toFloat(), fr(sp * t), if (sp == 0) 0f else floor(fr(t) * abs(sp))), v4(p("steep"), p("gaps")), c1 = col("color"))
}

private fun Gx.notch(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val wd = pl.a[0]; val n = pl.a[1]
    val v = turns4(x, y) * n - pl.a[2] * n / max(1f, n)
    val idx = Math.floorMod(floor(v).toInt(), n.toInt().coerceAtLeast(1))
    val period = TAU * rr4(x, y) / n
    val arc = (fr(v) - 0.5f) * period
    val depth = wd * amt * (0.45f + 0.75f * hash(idx, 1))
    var a = cl(wd - sd + 0.5f) * cl(wd - depth + abs(arc) * pl.b[0] - sd + 0.5f)
    if (hash(idx, 2) < pl.b[1]) a *= cl(abs(arc) - period * 0.2f * amt + 0.5f)
    overPx(s, k4(pl.c1, a))
}

// ---- barbed outline ---------------------------------------------------------------------------------

internal fun Gx.planBarbed(): Plan4 {
    val e = size4
    val off = max(3f, 0.085f * e * p("away"))
    val len = max(3f, (0.03f + p("size") * 0.08f) * e)
    val wd = max(0.6f, 0.008f * e * p("wire"))
    return Plan4(off + len + 5f + max(0f, wd * 2.4f - len), 4f, v4(off, len, wd, i("count").toFloat()), v4(fr(sp * t / 1f), i("twist").toFloat()), c1 = col("color"))
}

private fun Gx.barbed(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val off = pl.a[0]; val len = pl.a[1]; val wd = pl.a[2]; val n = pl.a[3]
    val ph = turns4(x, y) * n - pl.b[0]
    val period = TAU * rr4(x, y) / n
    val arc = (fr(ph) - 0.5f) * period
    val dr = sd - off
    val tw = sin(TAU * ph * pl.b[1]) * wd * 1.8f
    val s1 = line4(dr - tw, wd * 0.8f); val s2 = line4(dr + tw, wd * 0.8f)
    var barb = 0f
    if (abs(dr) < len) barb = max(line4((arc - dr * 0.55f) * 0.88f, wd * 0.8f), line4((arc + dr * 0.55f) * 0.88f, wd * 0.8f))
    barb = max(barb, cl(wd * 2.4f - hyp4(arc, dr) + 0.5f))
    val a = max(max(s1, s2), barb) * amt
    var cc = if (s1 > s2) add4(pl.c1, 0.22f) else pl.c1
    if (barb > max(s1, s2)) cc = add4(pl.c1, if (dr < 0f) -0.15f else 0.3f)
    overPx(k4(cc, a), s)
}

// ---- pillow shading ---------------------------------------------------------------------------------

internal fun Gx.planPillow(): Plan4 {
    val br = if (sp == 0) 0f else sin(TAU * sp * t)
    val dp = max(4f, (0.1f + p("size") * 0.32f) * size4) * (1f + 0.22f * br)
    val a = rad4(p("angle")); val side = p("side") * 2f / size4
    return Plan4(3f, dp + 3f, v4(dp, p("mid"), cos(a) * side, sin(a) * side), c1 = col("light"), c2 = col("shade"))
}

private fun Gx.pillow(pl: Plan4) = Look4 { _, s, x, y, sd ->
    if (A(s) == 0) s else {
        val k = cl(-sd / pl.a[0])
        val hh = sqrt(1f - (1f - k) * (1f - k))
        val v = (hh - pl.a[1]) * 2f + (x + 0.5f - cx) * pl.a[2] + (y + 0.5f - cy) * pl.a[3]
        if (v < 0f) mixRgb(s, pl.c2, min(1f, -v) * 0.75f * amt) else rgb(A(s), rf(s) * (1f + 0.45f * v * amt * rf(pl.c1)) + 0.05f * v * amt, gf(s) * (1f + 0.45f * v * amt * gf(pl.c1)) + 0.05f * v * amt, bf(s) * (1f + 0.45f * v * amt * bf(pl.c1)) + 0.05f * v * amt)
    }
}

// ---- cutout emboss ----------------------------------------------------------------------------------

internal fun Gx.planCutout(): Plan4 {
    val e = size4
    val bev = max(2f, (0.02f + p("size") * 0.08f) * e)
    val off = amt * max(3f, 0.09f * e)
    val a = rad4(p("angle")) + (if (sp == 0) 0f else 0.6f * p("swing") * sin(TAU * sp * t))
    return Plan4(bev + off + 4f, off + 4f, v4(bev, off, cos(a), sin(a)), v4(max(1.5f, 0.012f * e), p("hole"), p("grain")), c1 = col("sheet"))
}

private fun Gx.cutout(pl: Plan4) = Look4 { e, s, x, y, sd ->
    val bev = pl.a[0]; val off = pl.a[1]; val lx = pl.a[2]; val ly = pl.a[3]; val gr = pl.b[0]
    var sheet = add4(pl.c1, (noise(x / gr, y / gr, 1) - 0.5f) * 0.09f * pl.b[2])
    if (sd < bev && sd > -1f) {
        val k = max(1f, bev * 0.4f)
        val gx = e.gx(x, y, k); val gy = e.gy(x, y, k)
        val face = -(gx * lx + gy * ly) / max(0.001f, hyp4(gx, gy))
        sheet = add4(sheet, face * 0.55f * amt * sm(bev, bev * 0.2f, sd))
    }
    if (sd > 0f) overPx(s, k4(sheet, 1f)) else {
        val soft = max(1f, off * 0.5f)
        val shadow = sm(-soft, soft, e.sd(x + lx * off, y + ly * off))
        overPx(add4(s, -0.55f * amt * shadow), k4(add4(sheet, -pl.b[1]), 1f))
    }
}

// ---- layer sandwich ---------------------------------------------------------------------------------

internal fun Gx.planSandwich(): Plan4 {
    val br = if (sp == 0) 0f else sin(TAU * sp * t)
    val st = max(2f, (0.02f + p("size") * 0.06f) * size4) * (1f + 0.3f * br)
    val k = i("layers").coerceIn(2, 6)
    val dy = st * 0.35f * p("drop"); val dx = st * p("shift")
    val more = (abs(dx) + max(0f, abs(dy) - st * 0.35f)) * (k + 1.5f)
    return Plan4(st * (k + 1) * 1.6f + 4f + more, st * k + 4f + more, v4(st, k.toFloat(), dy, dx), v4(p("stripes")), c1 = col("a"), c2 = col("b"))
}

private fun Gx.sandwich(pl: Plan4) = Look4 { e, s, x, y, sd ->
    val st = pl.a[0]; val k = pl.a[1].toInt(); val dy = pl.a[2]; val dx = pl.a[3]
    var out = s
    var above = sd
    for (j in 1..k) {
        if (out ushr 24 == 255) break
        val d = e.sd(x - j * dx, y - j * dy) - j * st
        var cc = mix(pl.c1, pl.c2, (j - 1f) / (k - 1f))
        if (j % 2 == 0) cc = add4(cc, -pl.b[0])
        cc = add4(cc, -0.45f * amt * exp(-max(0f, above) / (st * 0.45f)))
        out = overPx(out, k4(cc, 0.5f - d))
        above = d
    }
    val drop = exp(-max(0f, e.sd(x - (k + 1.5f) * dx, y - (k + 1.5f) * dy) - k * st) / st) * 0.45f * amt
    overPx(out, k4(0xFF000000.toInt(), drop * win4(pl, sd)))
}

// ---- neon tube bend ---------------------------------------------------------------------------------

internal fun Gx.planTube(): Plan4 {
    val e = size4
    val r = max(1.6f, (0.011f + p("size") * 0.03f) * e)
    val off = r + max(2f, 0.04f * e) * p("away")
    val fl = if (sp != 0 && hash(step(abs(sp) * 4), 7) < 0.22f) 0.4f else 1f
    return Plan4(off + r * 10f + 3f, r + 3f, v4(r, off, i("breaks").toFloat(), fl), v4(p("start"), p("core")), c1 = col("color"))
}

private fun Gx.tube(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val r = pl.a[0]; val br = pl.a[2]; val fl = pl.a[3]
    val rr = rr4(x, y)
    val arc = abs(fr(turns4(x, y) * br + pl.b[0]) - 0.5f) * TAU * rr / br
    val dr = sd - pl.a[1]
    val gapH = r * 2.2f
    val glow = exp(-max(0f, abs(dr) - r) / (r * 2.6f)) * amt * 0.75f * fl * win4(pl, sd) * cl((arc - gapH) / (r * 3f) + 0.3f)
    var out = overPx(s, k4(pl.c1, glow))
    val tube = cl(r - abs(dr) + 0.5f) * cl(arc - gapH + 0.5f)
    if (tube > 0f) {
        val q = dr / r
        var cc = mixRgb(pl.c1, -1, cl(1f - q * q) * pl.b[1] * fl)
        cc = mixRgb(cc, -1, line4(dr + r * 0.45f, r * 0.16f) * 0.9f)
        cc = add4(cc, (fl - 1f) * 0.45f)
        out = overPx(k4(cc, tube), out)
    }
    // the metal end caps
    val cap = cl(r * 1.35f - abs(dr) + 0.5f) * cl(arc - gapH + 0.5f) * cl(gapH + r * 1.9f - arc + 0.5f)
    if (cap > 0f) {
        val shade = 0.62f - abs(dr + r * 0.4f) / r * 0.3f
        out = overPx(k4(rgb(255, shade, shade, shade * 1.1f), cap), out)
    }
    out
}

// ---- chalk outline ----------------------------------------------------------------------------------

internal fun Gx.planChalk(): Plan4 {
    val e = size4
    val wd = max(1.6f, (0.012f + p("size") * 0.04f) * e)
    val off = wd + max(2f, 0.05f * e) * p("away")
    val wob = max(2f, 0.05f * e) * p("wobble")
    val st = if (sp == 0) 0 else step(abs(sp) * 2)
    return Plan4(off + wob + wd * 9f, wob + wd * 3f, v4(wd, off, wob, st * 13f), v4(max(5f, 0.14f * e), max(1.5f, 0.014f * e), p("fill")), c1 = col("color"))
}

private fun Gx.chalk(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val wd = pl.a[0]; val f = pl.b[0]; val gr = pl.b[1]; val sh = pl.a[3]
    val d = sd - pl.a[1] - (noise(x / f, y / f, 1) - 0.5f) * pl.a[2] * 1.6f
    val half = wd * (0.55f + 0.9f * noise(x / f * 2.3f, y / f * 2.3f, 2))
    val core = cl((half - abs(d)) / 1.5f + 0.5f)
    val body = core * (0.4f + 0.6f * sm(0.25f, 0.65f, noise(x / gr + sh, y / gr, 4)))
    val dust = exp(-abs(d) / (wd * 2.4f)) * sm(0.55f, 0.82f, noise(x / gr * 1.6f, y / gr * 1.6f + sh, 7)) * amt
    val smear = exp(-abs(d) / (wd * 1.6f)) * 0.22f * amt
    val fill = if (pl.b[2] > 0f) pl.b[2] * cl(0.5f - sd) * (0.25f + 0.75f * sm(0.35f, 0.7f, noise((x + y) / (gr * 1.5f) + sh, (x - y) / (gr * 7f), 11))) else 0f
    overPx(k4(pl.c1, maxOf(body, max(dust, smear) * win4(pl, sd), fill)), s)
}

// ---- stitched patch ---------------------------------------------------------------------------------

internal fun Gx.planPatch(): Plan4 {
    val e = size4
    val wd = max(3f, (0.04f + p("size") * 0.1f) * e)
    val m = max(12, (3.1416f * (e + 2f * wd) / max(3.5f, 0.035f * e)).roundToInt())
    return Plan4(wd * 2.2f + 4f, 4f, v4(wd, i("count").toFloat(), fr(sp * t), m.toFloat()), v4(max(1.5f, 0.014f * e), max(0.8f, 0.009f * e), p("place"), p("dash")), v4(p("rim")), c1 = col("felt"), c2 = col("thread"))
}

private fun Gx.patch(pl: Plan4) = Look4 { e, s, x, y, sd ->
    val wd = pl.a[0]; val n = pl.a[1]; val gr = pl.b[0]; val lw = pl.b[1]
    val nz = noise(x / gr, y / gr, 2) - 0.5f
    val fuzz = noise(x * 0.7f, y * 0.7f, 5) - 0.5f
    val felt = add4(pl.c1, (nz * 0.3f + fuzz * 0.12f) * (0.3f + amt))
    val turn = turns4(x, y)
    var body = overPx(add4(s, nz * 0.22f * amt), k4(felt, 1f))
    // the running stitch and its shadow
    val q = fr(turn * n - pl.a[2])
    val dash = cl((pl.b[3] - abs(q - 0.5f)) * TAU * rr4(x, y) / n + 0.5f)
    body = mixRgb(body, 0xFF201008.toInt(), line4(sd - wd * pl.b[2] - lw, lw) * dash * 0.5f)
    body = mixRgb(body, pl.c2, line4(sd - wd * pl.b[2], lw) * dash)
    // the oversewn rim: short slanted threads
    val rim = max(2f, wd * 0.3f)
    if (sd > wd - rim) {
        val th = 0.5f + 0.5f * cos(TAU * (turn * pl.a[3] + (sd - wd) / rim * 0.5f))
        body = mixRgb(body, add4(pl.c2, (th - 0.8f) * 0.6f), (0.35f + 0.65f * th) * pl.c[0])
    }
    val cov = cl(wd - sd + 0.5f)
    val sh = sm(wd + 3f, wd - 3f, e.sd(x - wd * 0.3f, y - wd * 0.45f)) * 0.4f
    overPx(fade(body, max(cov, A(s) / 255f)), k4(0xFF000000.toInt(), sh))
}

// ---- bubble wrap edge -------------------------------------------------------------------------------

internal fun Gx.planBubble(): Plan4 {
    val e = size4
    val rb = max(3f, (0.035f + p("size") * 0.07f) * e)
    val off = rb * p("place")
    val count = max(6, (3.1416f * (e + 2f * off) / (2.05f * rb)).roundToInt())
    return Plan4(max(0f, off) + rb + 3f, max(0f, -off) + rb + 3f, v4(rb, off, count.toFloat(), fr(sp * t)), v4(if (sp == 0) 0f else 1f, p("popped"), p("solid")), c1 = col("tint"))
}

private fun Gx.bubble(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val rb = pl.a[0]; val n = pl.a[2]
    val dr = sd - pl.a[1]
    if (abs(dr) > rb + 1f) s else {
        val v = turns4(x, y) * n
        val idx = floor(v).toInt().coerceIn(0, n.toInt() - 1)
        val rr = max(1f, rr4(x, y))
        val arc = (fr(v) - 0.5f) * TAU * rr / n
        val popped = pl.b[0] > 0.5f && fr(pl.a[3] + hash(idx, 3)) < pl.b[1]
        val r = rb * (0.93f + 0.07f * sin(TAU * (pl.a[3] + hash(idx, 4))))
        val d = hyp4(arc, dr)
        val cov = cl(r - d + 0.5f)
        if (cov <= 0f) s else {
            val ux = (x + 0.5f - cx) / rr; val uy = (y + 0.5f - cy) / rr
            val hx = (ux * dr - uy * arc) / r; val hy = (uy * dr + ux * arc) / r
            val q = d / r
            var out = overPx(k4(pl.c1, if (popped) 0.3f + 0.3f * line4(d - r * 0.55f, 0.8f) else pl.b[2] + 0.6f * q * q * q), s)
            if (!popped) {
                out = mixRgb(out, 0xFF203048.toInt(), sm(0.4f, 1f, q) * sm(0f, 0.8f, (hx + hy) * 0.7f) * 0.55f * amt)
                val hl = exp(-((hx + 0.34f) * (hx + 0.34f) + (hy + 0.38f) * (hy + 0.38f)) * 14f) * amt
                out = overPx(k4(-1, hl), out)
                out = overPx(k4(-1, line4(d - r * 0.78f, 0.7f) * sm(0.2f, 0.9f, (hx + hy) * 0.7f) * 0.8f * amt), out)
            }
            mix(s, out, cov)
        }
    }
}

// ---- melted edge ------------------------------------------------------------------------------------

/** Column width and longest drip of the melting edge. */
internal fun Gx.planMelt(): Plan4 {
    val e = size4
    val cw = max(4f, (0.06f + p("size") * 0.12f) * e)
    return Plan4(0f, 0f, v4(cw, amt * 0.36f * e, fr(sp * t), if (sp == 0) 1f else 0f), v4(if (i("way") == 1) -1f else 1f, 1.4f * p("gloss"), p("tint")), c1 = col("color"))
}

/** How far the edge hangs below itself in the column at [x]. */
private fun Gx.meltLen(pl: Plan4, x: Float): Float {
    val cw = pl.a[0]; val mx = pl.a[1]
    val rel = x - cx
    var len = mx * 0.22f * noise(rel / cw * 1.3f + 40f, 0.5f, 1)
    val j0 = floor(rel / cw).toInt()
    for (j in j0 - 1..j0 + 1) {
        val c = (j + 0.5f + (hash(j, 3) - 0.5f) * 0.5f) * cw
        val r = cw * (0.26f + 0.22f * hash(j, 4))
        val dx = abs(rel - c) / r
        if (dx < 1f) {
            val sw = if (pl.a[3] > 0.5f) 0.75f else 0.5f - 0.5f * cos(TAU * (pl.a[2] + hash(j, 2)))
            val l = mx * (0.3f + 0.7f * hash(j, 1)) * sw
            len = max(len, l - (1f - sqrt(1f - dx * dx)) * r)
        }
    }
    return len
}

private fun Gx.melt(pl: Plan4) = PassFn { src, dst ->
    val way = pl.b[0]; val tint = pl.b[2]
    val lens = FloatArray(w) { meltLen(pl, it + 0.5f) }
    for (y in 0 until h) for (x in 0 until w) {
        val i = y * w + x
        val s = src[i]
        val len = lens[x]
        if (A(s) == 255 || len < 0.5f) { dst[i] = s; continue }
        val st = max(1f, len / 32f)
        var out = s
        for (k in 1..32) {
            val f = k * st
            if (f > len + 0.5f) break
            if (A(at(src, x, floor(y + 0.5f - f * way).toInt())) >= 128) {
                val from = sample(src, x + 0.5f, y + 0.5f - f * way - 2f * way)
                var cc = if (A(from) >= 128) from else at(src, x, floor(y + 0.5f - f * way).toInt())
                if (tint > 0f) cc = mixRgb(cc, pl.c1, tint * cl(f / max(1f, pl.a[1]) * 2.5f))
                val gloss = max(0f, noise((x + 0.5f - cx) / (pl.a[0] * 0.22f), 3f, 8) - 0.62f) * pl.b[1]
                out = overPx(s, add4(cc, gloss - 0.1f * f / max(1f, pl.a[1])))
                break
            }
        }
        dst[i] = out
    }
}

// ---- sunken print -----------------------------------------------------------------------------------

internal fun Gx.planSunken(): Plan4 {
    val e = size4
    val press = amt * (if (sp == 0) 1f else 0.72f + 0.28f * sin(TAU * sp * t))
    val off = max(1.5f, (0.02f + p("size") * 0.08f) * e)
    val a = rad4(p("angle") + p("swing") * sin(TAU * sp * t))
    return Plan4(off * 2.5f + 3f, off * 2.5f + 3f, v4(off, press, cos(a), sin(a)), v4(p("wall"), p("dark")))
}

private fun Gx.sunken(pl: Plan4) = Look4 { e, s, x, y, sd ->
    val off = pl.a[0]; val press = pl.a[1]; val lx = pl.a[2]; val ly = pl.a[3]
    val soft = max(1f, off * 0.6f)
    if (sd <= 0.5f) {
        val dark = sm(-soft, soft, e.sd(x + lx * off, y + ly * off))
        val light = sm(-soft, soft, e.sd(x - lx * off, y - ly * off))
        var o = sat(s, 1f - 0.25f * press)
        o = add4(o, -0.08f * press - 0.55f * pl.b[1] * press * dark + 0.32f * press * light * (1f - dark))
        overPx(o, k4(0xFF000000.toInt(), 0.25f * press))
    } else if (sd < off * 2f) {
        val k = max(1f, off * 0.5f)
        val gx = e.gx(x, y, k); val gy = e.gy(x, y, k)
        val face = (gx * lx + gy * ly) / max(0.001f, hyp4(gx, gy))
        val a = abs(face) * sm(off * 1.6f, 0f, sd) * press * pl.b[0]
        overPx(s, k4(if (face < 0f) -1 else 0xFF000000.toInt(), a))
    } else s
}

// ---- registration -----------------------------------------------------------------------------------

internal fun GenReg.batch4AFx() {
    val L = EffectGroup.LIGHT
    val on: Gx.() -> Boolean = { amt > 0f }

    fx(
        EffectType.CHISEL_BEVEL, "Chisel bevel", L, "Sharp angled edge facets with hard highlights.",
        listOf(amount(def = 0.85f), size("Bevel width", 0.5f), n("facets", "Facets", 3, 16, 8, TrackHint.PLAIN), ang("angle", "Light from", -135f), speed("Light turns", -4, 4, 1), ang("turn", "Turn facets", 0f), scaleBy("crease", "Crease lines", 0f, 2f)),
        pass { if (!on()) null else planChisel().let { edgePass(it, chisel(it)) } },
        colors = listOf(col("color", "Highlight", 0xFFFFFFFF)),
    )
    fx(
        EffectType.STICKER_PEEL_EDGE, "Sticker peel edge", L, "A white die-cut border with a lifted corner shading.",
        listOf(amount("Lift", 0.8f), size("Border", 0.45f), ang("angle", "Lifted corner", 45f), speed("Lifts / loop", 0, 4, 1), f("part", "How much is lifted", -0.6f, 1f, 0f), scaleBy("shadow", "Shadow", 0f, 2f), f("line", "Cut line", 0f, 1f, 0.6f)),
        pass { planPeel().let { edgePass(it, peel(it)) } },
        colors = listOf(col("paper", "Paper", 0xFFFFFFFF)), clip = false,
    )
    fx(
        EffectType.TORN_EDGE_SHAPE, "Torn edge", L, "The outline becomes ragged like torn paper (Tears: how often it is torn anew).",
        listOf(amount("Raggedness", 0.75f), size("Paper margin", 0.45f), speed("Tears / loop", 0, 12, 3), seed(), scaleBy("scale", "Tear size", 0.4f, 3f), scaleBy("fibers", "Torn fibers", 0f, 4f)),
        pass { planTorn().let { edgePass(it, torn(it)) } },
        colors = listOf(col("paper", "Paper", 0xFFF3EEE2)), clip = false,
    )
    fx(
        EffectType.STAMP_PERF, "Stamp perforation", L, "Postage-stamp scalloped holes along the edge.",
        listOf(amount("Hole size", 0.85f), size("Margin", 0.45f), n("count", "Holes", 8, 80, 30, TrackHint.PLAIN), speed("Holes moved", -8, 8, 1), ch("shape", "Hole shape", 0, "Round", "Square", "Diamond"), f("line", "Frame line", 0f, 1f, 0.7f), f("shadow", "Shadow", 0f, 1f, 0.4f)),
        pass { planStamp().let { edgePass(it, stamp(it)) } },
        colors = listOf(col("paper", "Paper", 0xFFFDF8EA)), clip = false,
    )
    fx(
        EffectType.INNER_STROKE_PULSE, "Inner stroke pulse", L, "A stroke inside the edge that breathes in thickness.",
        listOf(amount(def = 1f), size("Thickness", 0.45f), speed("Breaths / loop", 0, 8, 2), scaleBy("gap", "Distance from the edge", 0f, 6f), f("echo", "Echo line", 0f, 1f, 0.55f), n("dashes", "Dashes (0 = solid)", 0, 60, 0, TrackHint.PLAIN), f("fade", "Fades inward", 0f, 1f, 0f, TrackHint.SOFTNESS)),
        pass { if (!on()) null else planInner().let { edgePass(it, inner(it)) } },
        colors = listOf(col("color", "Stroke", 0xFF2BF0D0)),
    )
    fx(
        EffectType.SKETCHY_OUTLINE, "Sketchy outline wobble", L, "A hand-drawn double outline that redraws each beat.",
        listOf(amount("Wobble", 0.7f), size("Distance", 0.35f), speed("Redraws / loop", 0, 16, 6), lineW(), seed(), n("lines", "Strokes", 1, 5, 2, TrackHint.PLAIN), scaleBy("scale", "Wobble length", 0.3f, 3f), f("grain", "Pencil grain", 0f, 1f, 0.4f, TrackHint.NOISE)),
        pass { planSketch().let { edgePass(it, sketch(it)) } },
        colors = listOf(col("color", "Ink", 0xFF14141C)), clip = false,
    )
    fx(
        EffectType.GRADIENT_OUTLINE, "Gradient outline", L, "Outline color blends around the shape through a gradient.",
        listOf(amount(def = 1f), size("Width", 0.45f), n("cycles", "Color cycles", 1, 6, 1, TrackHint.PLAIN), speed("Turns", -4, 4, 1), ch("flow", "Colors run", 0, "Around", "Outward", "Top to bottom", "Left to right"), f("gap", "Gap", 0f, 1f, 0f), f("glow", "Glow", 0f, 1f, 0.45f),
            n("dashes", "Dashes (0 = solid)", 0, 60, 0, TrackHint.PLAIN), f("cover", "Dash length", 0.1f, 0.95f, 0.6f, TrackHint.WIDTH).shownWhen { it("dashes") > 0f }, n("run", "Dashes run", -8, 8, 1).shownWhen { it("dashes") > 0f }),
        pass { if (!on()) null else planGradient().let { edgePass(it, gradientOl(it)) } },
        colors = listOf(col("a", "Color 1", 0xFFFF2E88), col("b", "Color 2", 0xFFFFD23A), col("c", "Color 3", 0xFF23C8FF)), clip = false,
    )
    fx(
        EffectType.OUTLINE_DASH_SPIN, "Outline gap dashes", L, "Dashes marching around the contour.",
        listOf(amount(def = 1f), size("Thickness", 0.5f), n("count", "Dashes", 5, 60, 16, TrackHint.PLAIN), speed("Dashes moved", -8, 8, 2), ch("ends", "Dash shape", 0, "Round", "Square", "Arrows"), f("dash", "Dash length", 0.1f, 0.95f, 0.62f), scaleBy("away", "Distance", 0f, 4f)),
        pass { if (!on()) null else planDashes().let { edgePass(it, dashes(it)) } },
        colors = listOf(col("color", "Dashes", 0xFFFFFFFF)), clip = false,
    )
    fx(
        EffectType.DUP_OUTLINE, "Offset duplicate outline", L, "A second outline drawn off to the side in another color.",
        listOf(amount("Offset", 0.65f), size("Thickness", 0.4f), ang("angle", "Toward", 35f), speed("Orbits", -4, 4, 1), n("copies", "Copies", 1, 5, 1, TrackHint.PLAIN), ch("style", "Style", 0, "Line", "Filled shape behind")),
        pass { if (!on()) null else planDup().let { edgePass(it, dup(it)) } },
        colors = listOf(col("color", "Line", 0xFF39FF7A), col("far", "Last copy", 0xFFFF3DB0)), clip = false,
    )
    fx(
        EffectType.NOTCH_OUTLINE, "Notched outline", L, "Bites and gaps cut into the outline.",
        listOf(amount("Bite depth", 0.85f), size("Width", 0.55f), n("count", "Notches", 5, 48, 14, TrackHint.PLAIN), speed("Turns", -4, 4, 1), seed(), f("steep", "Bite steepness", 0.3f, 5f, 1.5f), f("gaps", "Full gaps", 0f, 1f, 0.3f)),
        pass { planNotch().let { edgePass(it, notch(it)) } },
        colors = listOf(col("color", "Outline", 0xFFFFE14A)), clip = false,
    )
    fx(
        EffectType.BARBED_OUTLINE, "Barbed outline", L, "Small spikes along the contour like barbed wire.",
        listOf(amount(def = 1f), size("Barb size", 0.5f), n("count", "Barbs", 6, 40, 15, TrackHint.PLAIN), speed("Crawl", -8, 8, 1), scaleBy("wire", "Wire thickness", 0.6f, 4f), n("twist", "Twists per barb", 0, 6, 2, TrackHint.PLAIN), scaleBy("away", "Distance", 0f, 3f)),
        pass { if (!on()) null else planBarbed().let { edgePass(it, barbed(it)) } },
        colors = listOf(col("color", "Wire", 0xFF5A5F6B)), clip = false,
    )
    fx(
        EffectType.PILLOW_SHADING, "Pillow shading", L, "Brightness rising smoothly toward the shape's center.",
        listOf(amount(def = 0.85f), size("Depth", 0.55f), speed("Breaths / loop", 0, 6, 1), f("mid", "Shade reaches", 0.2f, 1f, 0.6f), f("side", "Light from one side", 0f, 1f, 0f), ang("angle", "Light from", -120f).shownWhen { it("side") > 0f }),
        pass { if (!on()) null else planPillow().let { edgePass(it, pillow(it)) } },
        colors = listOf(col("light", "Center", 0xFFFFF8D8), col("shade", "Edge", 0xFF2A1450)),
    )
    fx(
        EffectType.CUTOUT_EMBOSS, "Cutout emboss", L, "The shape appears punched through a thick sheet.",
        listOf(amount("Depth", 0.8f), size("Bevel", 0.45f), ang("angle", "Light from", -120f), speed("Light swings", 0, 4, 1), scaleBy("swing", "Swing width", 0f, 5f).shownWhen { it("speed") > 0f }, f("hole", "Cut-out darkness", 0f, 0.6f, 0.25f), scaleBy("grain", "Sheet grain", 0f, 6f)),
        pass { if (!on()) null else planCutout().let { edgePass(it, cutout(it)) } },
        colors = listOf(col("sheet", "Sheet", 0xFF8C93A6)), clip = false,
    )
    fx(
        EffectType.LAYER_SANDWICH, "Layer sandwich", L, "Several grown outlines stacked as paper layers.",
        listOf(amount("Shadow", 0.7f), size("Layer step", 0.5f), n("layers", "Layers", 2, 6, 4, TrackHint.PLAIN), speed("Breaths / loop", 0, 4, 1), f("shift", "Shift sideways", -1.5f, 1.5f, 0f), f("drop", "Shift down", -4f, 4f, 1f), f("stripes", "Every other darker", 0f, 0.5f, 0.1f)),
        pass { planSandwich().let { edgePass(it, sandwich(it)) } },
        colors = listOf(col("a", "Top paper", 0xFFFFD66B), col("b", "Bottom paper", 0xFF5B3FA8)), clip = false,
    )
    fx(
        EffectType.NEON_TUBE_BEND, "Neon tube bend", L, "Outline drawn as bent glass tube with end caps (Flickers: how often it stutters).",
        listOf(amount("Glow", 0.85f), size("Thickness", 0.45f), n("breaks", "Breaks", 1, 4, 2, TrackHint.PLAIN), speed("Flickers", 0, 12, 3), f("start", "Where it breaks", 0f, 1f, 0.2f), f("core", "White core", 0f, 1f, 0.75f), scaleBy("away", "Distance", 0f, 5f)),
        pass { planTube().let { edgePass(it, tube(it)) } },
        colors = listOf(col("color", "Gas", 0xFFFF3FD0)), clip = false,
    )
    fx(
        EffectType.CHALK_OUTLINE, "Chalk outline body", L, "Dusty white outline as if drawn on the ground.",
        listOf(amount("Dust", 0.75f), size("Width", 0.45f), speed("Grain changes", 0, 8, 2), seed(), f("fill", "Chalk inside", 0f, 1f, 0f), scaleBy("wobble", "Wobble", 0f, 3f), scaleBy("away", "Distance", 0f, 3f)),
        pass { planChalk().let { edgePass(it, chalk(it)) } },
        colors = listOf(col("color", "Chalk", 0xFFF4F4EC)), clip = false,
    )
    fx(
        EffectType.STITCHED_PATCH, "Stitched patch", L, "A felt-patch look with a stitched border.",
        listOf(amount("Felt texture", 0.6f), size("Border", 0.5f), n("count", "Stitches", 8, 60, 24, TrackHint.PLAIN), speed("Stitches moved", -8, 8, 1), f("place", "Stitch position", 0.1f, 0.65f, 0.4f), f("dash", "Stitch length", 0.1f, 0.5f, 0.34f), f("rim", "Sewn rim", 0f, 1f, 1f)),
        pass { planPatch().let { edgePass(it, patch(it)) } },
        colors = listOf(col("felt", "Felt", 0xFF2E6E62), col("thread", "Thread", 0xFFFFE3A0)), clip = false,
    )
    fx(
        EffectType.BUBBLE_WRAP_EDGE, "Bubble wrap edge", L, "Inflated blisters lined along the edge, popping in turn.",
        listOf(amount("Shine", 0.9f), size("Bubble size", 0.5f), speed("Pops / loop", 0, 6, 1), seed(), f("place", "Position", -1f, 1.5f, 0.55f), f("solid", "Plastic density", 0f, 1f, 0.28f), f("popped", "Popped share", 0f, 1f, 0.16f).shownWhen { it("speed") > 0f }),
        pass { planBubble().let { edgePass(it, bubble(it)) } },
        colors = listOf(col("tint", "Plastic", 0xFFBFE6FF)), clip = false,
    )
    fx(
        EffectType.MELTED_EDGE, "Melted edge", L, "The lower edge sags in drips that retract.",
        listOf(amount("Drip length", 0.75f), size("Drip width", 0.4f), speed("Sags / loop", 0, 6, 1), seed(), ch("way", "Drips", 0, "Down", "Up"), scaleBy("gloss", "Gloss", 0f, 3f), f("tint", "Drip tint", 0f, 1f, 0f)),
        pass { if (!on()) null else melt(planMelt()) }, colors = listOf(col("color", "Drip color", 0xFFFF7A1A)), clip = false,
    )
    fx(
        EffectType.SUNKEN_PRINT, "Sunken print", L, "The image looks pressed into the surface.",
        listOf(amount("Depth", 0.85f), size("Edge", 0.45f), ang("angle", "Light from", -120f), speed("Presses / loop", 0, 4, 1), f("wall", "Lip around it", 0f, 1f, 0.75f), scaleBy("dark", "Inner shadow", 0f, 1.7f), f("swing", "Light swings", 0f, 180f, 0f, TrackHint.ANGLE, "%.0f°").shownWhen { it("speed") > 0f }),
        pass { if (!on()) null else planSunken().let { edgePass(it, sunken(it)) } }, clip = false,
    )
}
