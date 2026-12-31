package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.BgStyles.GLOW
import com.subspace.stickerlab.anim.BgStyles.GRAD
import com.subspace.stickerlab.anim.BgStyles.HUE
import com.subspace.stickerlab.anim.BgStyles.STEPS
import com.subspace.stickerlab.anim.BgStyles.T
import com.subspace.stickerlab.anim.BgStyles.THREE
import com.subspace.stickerlab.anim.BgStyles.TWO
import com.subspace.stickerlab.anim.BgStyles.CYCLE
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The later Background variations (after BgStyles.BASICS): zigzags, geometric tilings, op art,
 * funny and cute ones, textiles, nature, tech, psychedelic, party, and more waves. Same rules as
 * the first ones: a value 0..1 per point (cells as units), every movement in whole periods per
 * loop (whole turns, whole cells, or cells whose random values repeat after as many rows as they
 * move: [ph]), so each loops seamlessly. Only ever add at the end: documents keep the index.
 */

private const val WH = 0xFFFFFFFF
private const val BK = 0xFF000000
private const val PI = 3.1415927f

/** A soft checkerboard (0 / 1, two cells per period each way). */
private fun chk(x: Float, y: Float, k: Float = 5f): Float = BgStyles.cl(0.5f + k * sin(PI * x) * sin(PI * y))

/** A point turned by [a] radians: x, then y. */
private fun rx(x: Float, y: Float, a: Float) = x * cos(a) - y * sin(a)
private fun ry(x: Float, y: Float, a: Float) = x * sin(a) + y * cos(a)

/** A wave 0..1 that is the same turned by half a period around 0 (cos based). */
private fun cs(v: Float) = 0.5f + 0.5f * cos(BgStyles.T * v)

/** Inside a shape with a crisp edge (by the distance outside it). */
private fun sharp(dist: Float) = BgStyles.cl(0.5f - dist * 30f)

/** A cell's random value that repeats every [n] rows (for cells moving [n] rows per loop). */
private fun ph(ix: Int, iy: Int, s: Int, n: Int) = BgStyles.h(ix, Math.floorMod(iy, n), s)

private val hexOut = ThreadLocal.withInitial { FloatArray(2) }

/** The point relative to the middle of its hexagon (the layout of [BgStyles.hexM]); one array per thread. */
private fun hexLocal(x: Float, y: Float): FloatArray {
    fun md(v: Float, m: Float) = v - floor(v / m) * m
    val ax = md(x, 1f) - 0.5f; val ay = md(y, 1.732f) - 0.866f
    val bx = md(x - 0.5f, 1f) - 0.5f; val by = md(y - 0.866f, 1.732f) - 0.866f
    val o = hexOut.get()!!
    if (ax * ax + ay * ay < bx * bx + by * by) { o[0] = ax; o[1] = ay } else { o[0] = bx; o[1] = by }
    return o
}

fun BgStyles.moreStyles() {
    cat = 11; zigzags()
    cat = 12; geometric()
    cat = 13; opArt()
    cat = 14; funny()
    cat = 15; textiles()
    cat = 16; nature()
    cat = 17; tech()
    cat = 18; psychedelic()
    cat = 19; party()
    cat = 4; moreWaves()
}

private fun BgStyles.zigzags() {
    s("Sharp zigzag", TWO, 0xFF22223B, 0xFFF2E9E4, WH) { x, y, p, d, z -> sn(y * 1.5f + (0.5f + d) * tri(x * 1.2f) + p) }
    s("Zigzag rainbow", HUE, WH, WH, WH) { x, y, p, d, z -> fr(y * 0.35f + (0.2f + 0.4f * d) * tri(x) + p) }
    s("Triple zigzag", THREE, 0xFF003049, 0xFFF77F00, 0xFFFCBF49) { x, y, p, d, z -> fr(y * 0.7f + (0.4f + 0.5f * d) * tri(x * 1.5f) + p) }
    s("Zigzag lines", TWO, 0xFFFFF8E7, 0xFF3A86FF, WH) { x, y, p, d, z -> lineC(y * 1.2f + (0.4f + 0.6f * d) * tri(x * 1.5f) + p, 0.05f, x) }
    s("Lightning bolts", GLOW, 0xFF0B0C2A, 0xFF7B2CBF, 0xFFFFF3B0) { x, y, p, d, z ->
        val c = floor(x * 0.6f)
        val hh = h(c.toInt(), 3, z)
        val u = x * 0.6f - c - 0.5f + (tri(y * 1.4f + hh * 3f) - 0.5f) * (0.3f + 0.3f * d)
        exp(-abs(u) * 30f) * (0.35f + 0.65f * sn(2f * p + hh).pow(4))
    }
    s("Arrow chevrons", TWO, 0xFF06D6A0, 0xFF073B4C, WH) { x, y, p, d, z -> sn((x - abs(fr(y * 0.5f) - 0.5f) * (1f + d)) * 1.2f - p) }
    s("Herringbone", TWO, 0xFF6F4E37, 0xFFE6CCB2, WH) { x, y, p, d, z ->
        val c = floor(x * 1.2f).toInt()
        val dir = if ((c and 1) == 0) 1f else -1f
        sn((y + dir * fr(x * 1.2f) * (0.6f + 0.6f * d)) * 2f + p)
    }
    s("Zigzag swell", GRAD, 0xFF0077B6, 0xFF90E0EF, WH) { x, y, p, d, z -> sn(y + (0.3f + 0.4f * d) * tri(x * 2f) + 0.3f * sin(T * (x * 0.3f + p))) }
    s("Saw teeth", TWO, 0xFFE63946, 0xFFF1FAEE, WH) { x, y, p, d, z -> cl((fr(x * 1.5f + p) * (0.5f + 0.5f * d) - fr(y * 0.8f)) * 10f + 0.5f) }
    s("Mountain range", STEPS, 0xFF1D3557, 0xFF457B9D, 0xFFF1FAEE) { x, y, p, d, z ->
        var v = 0f
        for (l in 0..2) {
            val top = l * 0.7f - 0.6f - (0.4f + 0.4f * d) * tri(x * (0.5f + 0.25f * l) + l * 0.31f + p * (l + 1))
            v += ss(-0.03f, 0.03f, y - top) * 0.33f
        }
        1f - v
    }
    s("Zigzag checker", TWO, BK, WH, WH) { x, y, p, d, z -> chke(x * 1.5f, y * 1.5f + (0.5f + d) * tri(x * 0.75f) + 2f * p, chk(x * 1.5f, y * 1.5f + (0.5f + d) * tri(x * 0.75f) + 2f * p)) }
    s("Chevron rainbow", CYCLE, 0xFFFF006E, 0xFFFFBE0B, 0xFF3A86FF) { x, y, p, d, z -> fr(y * 0.4f + abs(fr(x * 0.5f) - 0.5f) * (0.6f + d) + p) }
    s("Stitches", TWO, 0xFFFFE5EC, 0xFFFB6F92, WH) { x, y, p, d, z ->
        lineC(y * 1.2f + 0.5f * tri(x * 2f), 0.03f + 0.04f * d, x * 2f) * ss(0.35f, 0.65f, sn(x * 4f - 4f * p))
    }
    s("Sound zigzag", GLOW, 0xFF10002B, 0xFF9D4EDD, WH) { x, y, p, d, z ->
        val amp = (0.3f + 0.5f * sn(x * 0.25f + p)) * (0.5f + d)
        exp(-abs(y - (tri(x * 3f) - 0.5f) * amp * 2f) * 10f)
    }
    s("Ricrac", TWO, 0xFFFFB703, 0xFF023047, WH) { x, y, p, d, z -> sn(y * 1.3f + (0.3f + 0.5f * d) * abs(sin(T * x * 0.75f)) + p) }
    s("Arrow parade", TWO, 0xFF2B2D42, 0xFFEF233C, WH) { x, y, p, d, z ->
        val lx = fr(x - p) - 0.5f; val ly = fr(y) - 0.5f
        line(abs(lx + abs(ly) * 0.9f - 0.1f), 0.06f + 0.06f * d)
    }
    s("Zigzag fade", GRAD, 0xFF7400B8, 0xFF5390D9, 0xFF80FFDB) { x, y, p, d, z -> tri(y * 0.5f + (0.3f + 0.4f * d) * tri(x * 0.8f) + p) }
    s("Staircase", TWO, 0xFF264653, 0xFFE9C46A, WH) { x, y, p, d, z -> sn(y + floor(x * 1.5f) * (0.15f + 0.3f * d) + p) }
    s("Shark teeth", TWO, 0xFF0D1B2A, 0xFFE0E1DD, WH) { x, y, p, d, z -> cl((abs(fr(y * 0.6f + p) - 0.5f) - (0.3f + 0.2f * d) * tri(x * 2f)) * 12f + 0.5f) }
    s("Electric zigzag", GLOW, 0xFF000814, 0xFF00F5D4, WH) { x, y, p, d, z ->
        val w = y + (0.2f + 0.2f * d) * tri(x * 2f + p) + 0.15f * tri(x * 5f - 2f * p)
        exp(-di(w * 0.7f) * 18f) * (0.6f + 0.4f * sn(3f * p + x * 0.1f))
    }
}

private fun BgStyles.geometric() {
    s("Triangle tiles", TWO, 0xFF3D405B, 0xFFF4F1DE, WH) { x, y, p, d, z ->
        val b = y * 1.1547f; val a = x + y * 0.57735f + p
        cl((fr(a) + fr(b) - 1f) * 12f + 0.5f)
    }
    s("Triangle mosaic", CYCLE, 0xFFEF476F, 0xFFFFD166, 0xFF118AB2) { x, y, p, d, z ->
        val b = y * 1.1547f; val a = x + y * 0.57735f
        val up = if (fr(a) + fr(b) > 1f) 1 else 0
        fr(h(floor(a).toInt() * 2 + up, floor(b).toInt(), z) + p * (if (d > 0.5f) 2f else 1f))
    }
    s("Diamond lattice", TWO, 0xFF14213D, 0xFFFCA311, WH) { x, y, p, d, z ->
        val lx = fr(x + p) - 0.5f; val ly = fr(y) - 0.5f
        inside(diaM(lx, ly, 0.2f + 0.25f * d), 0.2f + 0.25f * d)
    }
    s("Argyle", THREE, 0xFF22333B, 0xFFC6AC8F, 0xFFEAE0D5) { x, y, p, d, z ->
        val u = (x + y) * 0.9f; val w = (x - y) * 0.9f
        val base = chkde(u + 2f * p, w, chk(u + 2f * p, w)) * 0.6f
        max(base, max(lineC(u + 2f * p + 0.5f, 0.015f + 0.02f * d, w + 0.5f), lineC(w + 0.5f, 0.015f + 0.02f * d, u + 2f * p + 0.5f)))
    }
    s("Tumbling blocks", THREE, 0xFF2B2D42, 0xFF8D99AE, 0xFFEDF2F4) { x, y, p, d, z ->
        val o = hexLocal(x * 1.2f, y * 1.2f)
        floor(fr(atan2(o[1], o[0]) / T - 0.25f) * 3f) / 2f
    }
    s("Overlapping circles", TWO, 0xFFFFF1E6, 0xFFB5838D, WH) { x, y, p, d, z ->
        val fx = fr(x + p); val fy = fr(y)
        var v = 0f
        for (j in -1..1) for (i in -1..1) v = max(v, lineS(len(fx - i, fy - j) - (0.7f + 0.3f * d), 0.03f, ang(fx - i, fy - j) * 8f))
        v
    }
    s("Quatrefoil", TWO, 0xFF283618, 0xFFFEFAE0, WH) { x, y, p, d, z ->
        val lx = fr(x + p) - 0.5f; val ly = fr(y) - 0.5f
        val r = len(lx, ly)
        line(abs(r - (0.28f + 0.08f * d) * (0.75f + 0.25f * abs(cos(2f * atan2(ly, lx))))), 0.025f)
    }
    s("Star tiles", TWO, 0xFF03045E, 0xFFFFD60A, WH) { x, y, p, d, z -> starIn(fitX(fr(x + p) - 0.5f), fitY(fr(y) - 0.5f), 5, 0.4f + 0.2f * d, 0.38f) }
    s("Swiss crosses", TWO, 0xFFD90429, WH, WH) { x, y, p, d, z ->
        val ux = fitX(fr(x + p) - 0.5f); val uy = fitY(fr(y + p) - 0.5f); val lx = abs(ux); val ly = abs(uy)
        val w = 0.07f + 0.06f * d
        sharp(shp(ux, uy, 0.13f + w, 0f, min(max(lx - w, ly - 0.25f), max(ly - w, lx - 0.25f))))
    }
    s("Truchet triangles", TWO, 0xFF2EC4B6, 0xFF011627, WH) { x, y, p, d, z ->
        val ix = floor(x).toInt(); val iy = floor(y).toInt()
        val lx = fr(x); val ly = fr(y)
        val hh = h(ix, iy, z + floor(fr(p) * 4f).toInt())
        val e = if (hh < 0.25f) lx - ly else if (hh < 0.5f) ly - lx else if (hh < 0.75f) lx + ly - 1f else 1f - lx - ly
        cl(e * 20f + 0.5f)
    }
    s("Square tunnel", TWO, BK, WH, WH) { x, y, p, d, z -> sn(max(abs(x), abs(y)) * (1f + d) - p) }
    s("Diamond tunnel", CYCLE, 0xFF7209B7, 0xFF3A0CA3, 0xFF4CC9F0) { x, y, p, d, z -> fr((abs(x) + abs(y)) * (0.3f + 0.4f * d) - p) }
    s("Octagons", THREE, 0xFF1B263B, 0xFF778DA9, 0xFFE0E1DD) { x, y, p, d, z ->
        val ux = fitX(fr(x + p) - 0.5f); val uy = fitY(fr(y) - 0.5f); val lx = abs(ux); val ly = abs(uy)
        val r = 0.42f - 0.1f * d
        val oct = shp(ux, uy, r * 0.9f, r, max(max(lx, ly), (lx + ly) * 0.7071f))
        0.5f * sharp(oct - r) + (1f - sharp(oct - r)) * sharp(oct - r - 0.04f)
    }
    s("Fish scales", TWO, 0xFF006D77, 0xFF83C5BE, WH) { x, y, p, d, z ->
        val yy = y * 1.6f + 2f * p
        val row = floor(yy).toInt()
        val lx = fr(x + if ((row and 1) == 0) 0f else 0.5f) - 0.5f
        lineS(len(lx, fr(yy)) - 0.5f, 0.04f + 0.04f * d, ang(lx, fr(yy)) * 8f)
    }
    s("Pyramids", STEPS, 0xFF5F0F40, 0xFFFB8B24, 0xFFFFE5B4) { x, y, p, d, z ->
        val lx = fr(x) - 0.5f; val ly = fr(y) - 0.5f
        val side = if (abs(lx) > abs(ly)) (if (lx > 0f) 0 else 2) else (if (ly > 0f) 1 else 3)
        fr((side + floor(fr(p) * 4f)) / 4f)
    }
    s("Spinning triangles", TWO, 0xFFFFCDB2, 0xFFE5989B, WH) { x, y, p, d, z ->
        val lx = fitX(fr(x) - 0.5f); val ly = fitY(fr(y) - 0.5f)
        val a = T * p / 3f * (if (((floor(x) + floor(y)).toInt() and 1) == 0) 1f else -1f)
        polyIn(rx(lx, ly, a), ry(lx, ly, a), 3, 0.15f + 0.1f * d)
    }
    s("Turning tiles", TWO, 0xFF283D3B, 0xFFEDDDD4, WH) { x, y, p, d, z ->
        val lx = fitX(fr(x) - 0.5f); val ly = fitY(fr(y) - 0.5f)
        val a = T * p / 4f * (if (((floor(x) + floor(y)).toInt() and 1) == 0) 1f else -1f)
        polyIn(rx(lx, ly, a), ry(lx, ly, a), 4, 0.2f + 0.12f * d)
    }
    s("Pulsing rings", TWO, 0xFF22223B, 0xFFC9ADA7, WH) { x, y, p, d, z ->
        line(abs(dotD(x, y, 0.2f) - (0.22f + 0.1f * sin(T * (p + 0.3f * (floor(x) + floor(y)))))), 0.03f + 0.03f * d)
    }
    s("Concentric diamonds", TWO, 0xFFF94144, 0xFFF9C74F, WH) { x, y, p, d, z ->
        sn((abs(fr(x) - 0.5f) + abs(fr(y) - 0.5f)) * (3f + 3f * d) - p)
    }
    s("Bauhaus", THREE, 0xFFF1FAEE, 0xFFE63946, 0xFF1D3557) { x, y, p, d, z ->
        val ix = floor(x).toInt(); val iy = floor(y).toInt()
        val k = (h(ix, iy, z + floor(fr(p) * 2f).toInt()) * 4f).toInt()
        val cx = if ((k and 1) == 0) 0f else 1f; val cy = if (k < 2) 0f else 1f
        inside(len(fr(x) - cx, fr(y) - cy), 0.7f + 0.3f * d) * (0.5f + 0.5f * floor(h(ix, iy, z + 5) * 2f))
    }
}

private fun BgStyles.opArt() {
    s("Moiré pair", TWO, WH, BK, WH) { x, y, p, d, z ->
        val o = 0.4f + 0.3f * sin(T * p); val k = 3f + 3f * d
        cl(sn(len(x - o, y) * k) + sn(len(x + o, y) * k) - 0.5f)
    }
    s("Moiré lines", TWO, WH, 0xFF14213D, WH) { x, y, p, d, z ->
        val a = 0.08f + 0.1f * d + 0.05f * sin(T * p)
        cl(sn(x * 4f) + sn((x * cos(a) + y * sin(a)) * 4f) - 0.5f)
    }
    s("Bulge checker", TWO, BK, WH, WH) { x, y, p, d, z ->
        val r = len(x, y)
        val k = 1f - (0.3f + 0.4f * d) * exp(-r * r * 0.5f) * (0.6f + 0.4f * sin(T * p))
        chke(x * k * 2f, y * k * 2f, chk(x * k * 2f, y * k * 2f))
    }
    s("Pinch grid", GLOW, 0xFF0B090A, 0xFFE5383B, WH) { x, y, p, d, z ->
        val r = len(x, y)
        val k = 1f + (0.5f + 0.8f * d) * exp(-r * r * 0.4f) * (0.5f + 0.5f * sin(T * p))
        exp(-min(di(x * k * 1.5f), di(y * k * 1.5f)) * 25f)
    }
    s("Swaying checker", TWO, 0xFF240046, 0xFFFF9E00, WH) { x, y, p, d, z ->
        val a = sin(T * p) * (1f + 2f * d) * exp(-len(x, y) * 0.5f)
        chke(rx(x, y, a) * 2f, ry(x, y, a) * 2f, chk(rx(x, y, a) * 2f, ry(x, y, a) * 2f))
    }
    s("Infinite tunnel", CYCLE, 0xFF3A0CA3, 0xFFF72585, 0xFF4CC9F0) { x, y, p, d, z -> fr((0.4f + 0.4f * d) / (len(x, y) + 0.05f) + p) }
    s("Checker vortex", TWO, BK, WH, WH) { x, y, p, d, z ->
        chke(2f / (len(x, y) + 0.05f) + 2f * p, ang(x, y) * (8f + 8f * (d * 2f).roundToInt()), chk(2f / (len(x, y) + 0.05f) + 2f * p, ang(x, y) * (8f + 8f * (d * 2f).roundToInt())))
    }
    s("Café wall", THREE, BK, 0xFF808080, WH) { x, y, p, d, z ->
        val yy = y * 2f
        val mortar = line(di(yy), 0.03f + 0.03f * d)
        if (mortar > 0.5f) 0.5f else cl(0.5f + 6f * sin(PI * (x * 2f + tri(floor(yy) * 0.25f + p))))
    }
    s("Log spiral", TWO, BK, WH, WH) { x, y, p, d, z -> sn(ang(x, y) * (4f + 4f * (d * 2f).roundToInt()) + ln(len(x, y) + 1e-3f) * 2f - p) }
    s("Ripple dots", TWO, 0xFF1A1A2E, 0xFFE94560, WH) { x, y, p, d, z ->
        dotIn(x * 2f, y * 2f, 0.08f + (0.15f + 0.1f * d) * sn(len(x, y) * 0.6f - p))
    }
    s("Wave halftone", TWO, WH, 0xFF0B132B, WH) { x, y, p, d, z ->
        dotIn(x * 2.5f, y * 2.5f, 0.05f + 0.4f * sn(x * 0.3f + y * 0.2f + p) * (0.6f + 0.4f * d))
    }
    s("Zebra warp", TWO, WH, BK, WH) { x, y, p, d, z -> sn(x * 2f + (0.5f + d) * sin(T * (y * 0.3f + 0.25f * sin(T * x * 0.2f) + p))) }
    s("Spinning moiré", TWO, WH, BK, WH) { x, y, p, d, z ->
        val a = PI * p
        cl(cs(x * 3f) + cs((x * cos(a) + y * sin(a)) * (3f + d)) - 0.5f)
    }
    s("Kinetic bars", TWO, 0xFF2B2D42, 0xFFEDF2F4, WH) { x, y, p, d, z -> sn(x * 2f + (0.3f + 0.3f * d) * sin(T * (floor(y * 3f) * 0.125f + p))) }
    s("Breathing grid", TWO, WH, BK, WH) { x, y, p, d, z ->
        max(lineC(x * 1.5f, 0.03f + (0.05f + 0.08f * d) * sn(len(x, y) * 0.4f - p), y * 1.5f), lineC(y * 1.5f, 0.03f + (0.05f + 0.08f * d) * sn(len(x, y) * 0.4f - p), x * 1.5f))
    }
    s("Nested squares", TWO, BK, WH, WH) { x, y, p, d, z ->
        val m = max(abs(x), abs(y)) * (1.5f + d)
        sn(m * 2f + 0.25f * sin(T * (p + floor(m) * 0.15f)))
    }
    s("Op circles", TWO, BK, WH, WH) { x, y, p, d, z ->
        val r = len(x, y) * (1.5f + d)
        chk(r * 2f, ang(x, y) * 24f + (if ((floor(r).toInt() and 1) == 0) 2f else -2f) * p)
    }
    s("Dizzy spiral", TWO, 0xFFFF006E, WH, WH) { x, y, p, d, z -> sn(ang(x, y) + len(x, y) * (0.8f + d) - p) }
    s("Hermann grid", THREE, BK, 0xFF8D99AE, WH) { x, y, p, d, z ->
        val gx = di(x * 1.5f); val gy = di(y * 1.5f)
        val l = line(min(gx, gy), 0.06f + 0.04f * d)
        val dot = inside(dotAt(gx, gy, 0.08f), 0.08f) * sn(p + (floor(x * 1.5f + 0.5f) + floor(y * 1.5f + 0.5f)) * 0.1f)
        max(l * 0.5f, dot)
    }
    s("Pulse squares", TWO, BK, WH, WH) { x, y, p, d, z ->
        val k = 2f + (0.5f + d) * sin(T * (p + len(x, y) * 0.2f))
        chke(x * k, y * k, chk(x * k, y * k))
    }
}

private fun BgStyles.funny() {
    s("Happy faces", THREE, 0xFF48CAE4, 0xFFFFD60A, 0xFF212529) { x, y, p, d, z ->
        val hh = cellH(x, y, z)
        val lx = fr(x) - 0.5f; val ly = fr(y) - 0.5f + 0.06f * sin(T * (p + hh))
        val face = inside(len(lx, ly), 0.36f)
        val eye = max(inside(len(lx - 0.12f, ly + 0.09f), 0.05f), inside(len(lx + 0.12f, ly + 0.09f), 0.05f))
        val mouth = if (ly > 0.03f) line(abs(len(lx, ly) - (0.16f + 0.04f * d)), 0.025f) else 0f
        face * (0.5f + 0.5f * max(eye, mouth))
    }
    s("Googly eyes", THREE, 0xFFFF70A6, WH, BK) { x, y, p, d, z ->
        val hh = cellH(x, y, z)
        val lx = fr(x) - 0.5f; val ly = fr(y) - 0.5f
        val a = T * (p * (if (hh > 0.5f) 1f else -1f) + hh)
        val r = 0.1f + 0.05f * d
        inside(len(lx, ly), 0.3f) * (0.5f + 0.5f * inside(len(lx - r * cos(a), ly - r * sin(a)), 0.12f))
    }
    s("Bear faces", THREE, 0xFFFFE8D6, 0xFFA47148, 0xFF3D2B1F) { x, y, p, d, z ->
        val lx = fr(x) - 0.5f; val ly = fr(y) - 0.5f - 0.04f * sin(T * (p + cellH(x, y, z)))
        val head = max(inside(len(lx, ly + 0.02f), 0.28f), max(inside(len(lx - 0.22f, ly + 0.24f), 0.1f), inside(len(lx + 0.22f, ly + 0.24f), 0.1f)))
        val eyes = max(inside(len(lx - 0.1f, ly + 0.05f), 0.035f), inside(len(lx + 0.1f, ly + 0.05f), 0.035f))
        val nose = inside(len(lx, ly - 0.07f), 0.045f + 0.02f * d)
        head * (0.5f + 0.5f * max(eyes, nose))
    }
    s("Kawaii clouds", THREE, 0xFF8ECAE6, WH, 0xFF023047) { x, y, p, d, z ->
        val lx = fr(x * 0.8f - p) - 0.5f; val ly = fr(y * 0.8f) - 0.5f
        val cloud = max(inside(len(lx, ly), 0.18f + 0.04f * d), max(inside(len(lx - 0.17f, ly - 0.05f), 0.14f), inside(len(lx + 0.17f, ly - 0.05f), 0.14f)))
        val eyes = max(inside(len(lx - 0.07f, ly), 0.025f), inside(len(lx + 0.07f, ly), 0.025f))
        cloud * (0.5f + 0.5f * eyes)
    }
    s("Ghosts", THREE, 0xFF240046, 0xFFF8F9FA, 0xFF10002B) { x, y, p, d, z ->
        val hh = cellH(x, y, z)
        val lx = fr(x) - 0.5f; val ly = fr(y) - 0.5f + 0.06f * sin(T * (p + hh))
        val top = inside(len(lx, ly + 0.05f), 0.25f)
        val skirt = if (ly > -0.05f && abs(lx) < 0.25f && ly < 0.25f + (0.03f + 0.03f * d) * sin(T * (lx * 3f + p * 2f))) 1f else 0f
        val eyes = max(inside(len((lx - 0.09f) * 0.7f, ly + 0.07f), 0.035f), inside(len((lx + 0.09f) * 0.7f, ly + 0.07f), 0.035f))
        max(top, skirt) * (0.5f + 0.5f * eyes)
    }
    s("Donuts", THREE, 0xFFFFC8DD, 0xFFDDA15E, 0xFFFF5D8F) { x, y, p, d, z ->
        val lx = fr(x + p) - 0.5f; val ly = fr(y) - 0.5f
        val r = len(lx, ly)
        val dough = inside(r, 0.34f) * (1f - inside(r, 0.11f))
        val icing = inside(r, 0.27f + (0.02f + 0.02f * d) * sin(T * ang(lx, ly) * 8f)) * (1f - inside(r, 0.14f))
        dough * (0.5f + 0.5f * icing)
    }
    s("Fried eggs", THREE, 0xFF90BE6D, WH, 0xFFF9C74F) { x, y, p, d, z ->
        val hh = cellH(x, y, z)
        val lx = fr(x) - 0.5f; val ly = fr(y) - 0.5f
        val a = ang(lx, ly)
        val white = inside(len(lx, ly), 0.3f + 0.05f * sin(T * (a * 3f + hh)) + 0.03f * sin(T * (a * 5f - p)))
        val yolk = inside(len(lx - 0.04f, ly - 0.03f), 0.11f + 0.02f * sin(T * p * 2f) * d)
        white * (0.5f + 0.5f * yolk)
    }
    s("Ice creams", THREE, 0xFFCDB4DB, 0xFFE9C46A, 0xFFFF8FAB) { x, y, p, d, z ->
        val lx = fr(x) - 0.5f; val ly = fr(y - p) - 0.5f
        val cone = if (ly > -0.02f && ly < 0.38f && abs(lx) < 0.16f * (0.38f - ly) / 0.4f) 1f else 0f
        val scoop = inside(len(lx, ly + 0.12f), 0.15f + 0.04f * d)
        max(cone * 0.5f, scoop)
    }
    s("Mustaches", TWO, 0xFFFFF3E0, 0xFF3E2723, WH) { x, y, p, d, z ->
        val hh = cellH(x * 1.2f, y * 1.2f, z)
        val lx = fr(x * 1.2f) - 0.5f; val ly = fr(y * 1.2f) - 0.5f + 0.04f * sin(T * (p + hh))
        val ax = abs(lx)
        val cy = -0.12f * (ax / 0.35f).pow(3) * (1f + d) + 0.02f
        val th = 0.08f * (1f - ax / 0.38f)
        if (ax > 0.38f) 0f else cl(0.5f + (th - abs(ly - cy)) * 30f)
    }
    s("Sprinkles", THREE, 0xFFFFE5EC, 0xFFFF595E, 0xFF1982C4) { x, y, p, d, z ->
        val xx = x * 2.5f; val yy = y * 2.5f - 8f * p
        val ix = floor(xx).toInt(); val iy = floor(yy).toInt()
        val a = T * ph(ix, iy, z, 8)
        val dd = segD(fr(xx) - 0.5f, fr(yy) - 0.5f, -0.22f * cos(a), -0.22f * sin(a), 0.22f * cos(a), 0.22f * sin(a))
        line(dd, 0.05f + 0.03f * d) * (if (ph(ix, iy, z + 3, 8) > 0.5f) 1f else 0.5f)
    }
    s("Jelly beans", THREE, 0xFFFFF8F0, 0xFFFF006E, 0xFF8338EC) { x, y, p, d, z ->
        val xx = x * 1.8f; val yy = y * 1.8f
        val ix = floor(xx).toInt(); val iy = floor(yy).toInt()
        val hh = h(ix, iy, z)
        val a = T * (hh + p * (if (hh > 0.5f) 1f else -1f))
        val lx0 = fr(xx) - 0.5f; val ly0 = fr(yy) - 0.5f
        val bean = line(segD(rx(lx0, ly0, a), ry(lx0, ly0, a), -0.15f, 0f, 0.15f, 0f), 0.12f + 0.04f * d)
        bean * (if (h(ix, iy, z + 2) > 0.5f) 1f else 0.5f)
    }
    s("Bouncing balls", THREE, 0xFFE0FBFC, 0xFFEE6C4D, 0xFF3D5A80) { x, y, p, d, z ->
        val hh = h(floor(x).toInt(), 0, z)
        val lx = fr(x) - 0.5f; val ly = fr(y) - 0.5f
        val hop = abs(sin(PI * (p + hh)))
        val cy = 0.3f - hop * (0.4f + 0.2f * d)
        max(inside(len(lx, ly - cy), 0.15f), if (ly > 0.45f) 0.5f else 0f)
    }
    s("Sleepy Zs", TWO, 0xFF1B263B, 0xFFE0E1DD, WH) { x, y, p, d, z ->
        val xx = x * 1.5f; val yy = y * 1.5f + 2f * p
        val ix = floor(xx).toInt(); val iy = floor(yy).toInt()
        val hh = ph(ix, iy, z, 2)
        val k = 0.6f + 0.6f * hh
        val lx = (fr(xx) - 0.5f + 0.08f * sin(T * (p + hh))) / k; val ly = (fr(yy) - 0.5f) / k
        val dd = min(min(segD(lx, ly, -0.15f, -0.15f, 0.15f, -0.15f), segD(lx, ly, -0.15f, 0.15f, 0.15f, 0.15f)), segD(lx, ly, 0.15f, -0.15f, -0.15f, 0.15f))
        line(dd, 0.03f + 0.02f * d)
    }
    s("Cookies", THREE, 0xFFFFF1E6, 0xFFDDA15E, 0xFF5E3023) { x, y, p, d, z ->
        val hh = cellH(x, y, z); val a = T * (p + hh)
        val lx0 = fr(x) - 0.5f; val ly0 = fr(y) - 0.5f
        val lx = rx(lx0, ly0, a); val ly = ry(lx0, ly0, a)
        val cookie = inside(len(lx, ly), 0.33f + 0.015f * sin(T * ang(lx, ly) * 7f))
        var chip = 0f
        val n = 3 + (d * 4f).roundToInt()
        for (k in 0 until n) {
            val ca = k * T / n + hh * 3f; val cr = 0.08f + 0.15f * h(k, 1, z)
            chip = max(chip, inside(len(lx - cr * cos(ca), ly - cr * sin(ca)), 0.045f))
        }
        cookie * (0.5f + 0.5f * chip)
    }
    s("Rubber ducks", THREE, 0xFF90E0EF, 0xFFFFD60A, 0xFFFB8500) { x, y, p, d, z ->
        val lx = fr(x) - 0.5f; val ly = fr(y) - 0.5f + (0.03f + 0.03f * d) * sin(T * (p + 0.25f * floor(x)))
        val body = inside(len((lx + 0.03f) * 0.8f, ly - 0.1f), 0.17f)
        val head = inside(len(lx - 0.1f, ly + 0.12f), 0.12f)
        val beak = inside(len(lx - 0.24f, (ly + 0.1f) * 2f), 0.06f)
        max(max(body, head) * 0.5f, beak)
    }
    s("Bubble pop", GLOW, 0xFF0081A7, 0xFF00AFB9, WH) { x, y, p, d, z ->
        val xx = x * 1.5f; val yy = y * 1.5f
        val hh = h(floor(xx).toInt(), floor(yy).toInt(), z)
        val t = fr(p + hh)
        val lx = fr(xx) - 0.5f; val ly = fr(yy) - 0.5f
        val r = dotAt(lx, ly, (0.1f + 0.25f * t) * (0.7f + 0.3f * d)); val rad = (0.1f + 0.25f * t) * (0.7f + 0.3f * d)
        if (t < 0.85f) line(abs(r - rad), 0.025f) * 0.9f + inside(len(lx + rad * 0.4f, ly + rad * 0.4f), 0.03f) * 0.6f
        else {
            val k = (t - 0.85f) / 0.15f
            exp(-abs(r - rad - k * 0.1f) * 30f) * (if (di(ang(lx, ly) * 8f) < 0.12f) 1f else 0f) * (1f - k)
        }
    }
    s("Bouncing stars", TWO, 0xFF3A0CA3, 0xFFFFD60A, WH) { x, y, p, d, z ->
        val xx = x * 1.2f
        val hh = h(floor(xx).toInt(), 8, z)
        val hop = abs(sin(PI * (p + hh)))
        val lx = fitX(fr(xx) - 0.5f); val ly = fitY(fr(y * 1.2f) - 0.5f - (0.15f - hop * (0.3f + 0.15f * d)))
        val a = T * p / 5f
        starIn(rx(lx, ly, a), ry(lx, ly, a), 5, 0.45f, 0.18f)
    }
    s("Wiggly worms", THREE, 0xFF6A994E, 0xFFF4ACB7, 0xFF9D8189) { x, y, p, d, z ->
        val yy = y * 2f; val ly = fr(yy) - 0.5f
        val hh = h(floor(yy).toInt(), 2, z)
        val seg = fr(x * 0.8f + p * (if (hh > 0.5f) 1f else -1f) + hh * 3f)
        if (seg > 0.6f) 0f else {
            val wy = (0.08f + 0.08f * d) * sin(T * (seg * 2f - p * 2f))
            val w = 0.09f * (if (seg < 0.05f || seg > 0.55f) 0.6f else 1f)
            cl(0.5f + (w - abs(ly - wy)) * 30f) * (if (fr(seg * 8f) < 0.5f) 0.5f else 1f)
        }
    }
    s("Swiss cheese", TWO, 0xFFFFD166, 0xFFE09F3E, WH) { x, y, p, d, z ->
        val v = vorAll(x * 1.2f, y * 1.2f, p, z, 0.15f)
        inside(v[0], 0.1f + 0.15f * v[2] * (0.5f + d))
    }
    s("Watermelons", THREE, 0xFFFFF1E6, 0xFF2D6A4F, 0xFFEF476F) { x, y, p, d, z ->
        val lx = fr(x) - 0.5f
        val ly = fr(y) - 0.5f + 0.04f * sin(T * (p + 0.25f * floor(x))) + 0.12f
        val r = len(lx, ly)
        if (ly < 0f || r > 0.36f) 0f else if (r > 0.3f - 0.03f * d) 0.5f else {
            val seed = max(max(inside(len(lx - 0.1f, ly - 0.12f), 0.025f), inside(len(lx + 0.1f, ly - 0.12f), 0.025f)), inside(len(lx, ly - 0.2f), 0.025f))
            if (seed > 0.5f) 0.5f else 1f
        }
    }
}

private fun BgStyles.textiles() {
    s("Gingham", THREE, WH, 0xFFF4A6B7, 0xFFE5446D) { x, y, p, d, z ->
        val k = 1f + d
        (cl(0.5f + 6f * sin(T * (x * k + p))) + cl(0.5f + 6f * sin(T * y * k))) * 0.5f
    }
    s("Houndstooth", TWO, 0xFFF5F5F5, 0xFF111111, WH) { x, y, p, d, z ->
        val xx = x * (1.2f + d) + 2f * p; val yy = y * (1.2f + d)
        val q = fr((xx - yy) * 0.5f)
        if (par(xx, yy) > 0.5f) (if (q in 0.5f..0.75f) 0f else 1f) else (if (q < 0.25f) 1f else 0f)
    }
    s("Denim", GRAD, 0xFF0B2545, 0xFF134074, 0xFF8DA9C4) { x, y, p, d, z ->
        val tw = sn((x + y) * 6f) * (0.2f + 0.3f * d) + sn((x - y * 0.2f) * 18f) * 0.1f
        cl(tw + fbm(x * 3f, y * 0.4f, z, 3) * 0.6f - 0.15f + 0.08f * sn(p + x * 0.05f))
    }
    s("Knit", GRAD, 0xFF7F4F24, 0xFFB08968, 0xFFEDE0D4) { x, y, p, d, z ->
        val lx = fr(x * 2.5f) - 0.5f
        sn(y * 2.5f + abs(lx) * (0.8f + 0.8f * d) + p) * (1f - abs(lx) * 0.8f)
    }
    s("Seersucker", TWO, 0xFFF8F9FA, 0xFF4EA8DE, WH) { x, y, p, d, z -> sn(x * 1.5f + (fbm(x * 2f, y * 4f, z, 3) - 0.5f) * (0.3f + 0.4f * d) + p) }
    s("Lace", TWO, 0xFF3C1642, WH, WH) { x, y, p, d, z ->
        val hm = hexM(x * 1.4f, y * 1.4f)
        max(line(abs(hm - 0.32f), 0.025f + 0.02f * d), inside(hm, 0.08f + 0.04f * sin(T * p)))
    }
    s("Crumpled paper", GRAD, 0xFFADB5BD, 0xFFE9ECEF, WH) { x, y, p, d, z -> cl(1f - abs(fbm(x * 1.5f, y * 1.5f, z, 5) * 2f - 1f) * (1.2f + d)) }
    s("Graph paper", THREE, 0xFFFDFDFD, 0xFFA9D6E5, 0xFF2A6F97) { x, y, p, d, z ->
        max(max(lineC(x * 5f, 0.03f, y * 5f), lineC(y * 5f, 0.03f, x * 5f)) * 0.5f, max(lineC(x, 0.012f + 0.01f * d, y), lineC(y, 0.012f + 0.01f * d, x)))
    }
    s("Notebook", THREE, 0xFFFFFDF5, 0xFF90CAF9, 0xFFEF5350) { x, y, p, d, z ->
        max(lineC(y * 2f + p, 0.03f + 0.02f * d, x * 2f) * 0.5f, line(abs(x + 1.1f), 0.015f))
    }
    s("Cardboard", GRAD, 0xFF8B5E34, 0xFFBC8A5F, 0xFFE7BC91) { x, y, p, d, z -> cl(sn(x * 5f) * (0.2f + 0.3f * d) + fbm(x * 4f, y * 4f, z, 4) * 0.7f - 0.05f) }
    s("Wicker", GRAD, 0xFF3D2C2E, 0xFFC9A66B, 0xFFF4E4C1) { x, y, p, d, z ->
        val xx = x * 2f; val yy = y * 2f
        val over = par(xx, yy) > 0.5f
        val th = if (over) sn(yy * (2f + 2f * d)) else sn(xx * (2f + 2f * d))
        (if (over) 0.6f else 0.4f) * th + 0.3f
    }
    s("Burlap", GRAD, 0xFF6B4F2A, 0xFFA68A64, 0xFFD6C6A8) { x, y, p, d, z ->
        val tx = sn(x * 8f + 0.3f * vn(y * 4f, x, z)); val ty = sn(y * 8f + 0.3f * vn(x * 4f, y, z + 1))
        cl((tx + ty) * (0.35f + 0.2f * d) + fbm(x * 6f, y * 6f, z + 2, 2) * 0.3f - 0.1f)
    }
    s("Wrapping paper", THREE, 0xFFC1121F, 0xFFFDF0D5, 0xFFFFD60A) { x, y, p, d, z ->
        val ix = floor(x * 1.5f).toInt(); val iy = floor(y * 1.5f).toInt()
        val lx = fr(x * 1.5f) - 0.5f; val ly = fr(y * 1.5f) - 0.5f
        if (((ix + iy) and 1) == 0) {
            val a = T * p / 5f
            starIn(rx(lx, ly, a), ry(lx, ly, a), 5, 0.45f, 0.3f)
        } else inside(dotAt(lx, ly, 0.1f + 0.05f * d), 0.1f + 0.05f * d) * 0.5f
    }
    s("Madras", STEPS, 0xFF2D6A4F, 0xFFF4A261, 0xFFE76F51) { x, y, p, d, z ->
        val sx = sn(x * 0.7f) * 0.5f + sn(x * 1.9f + 0.3f) * 0.3f + sn(x * 4.3f) * 0.2f * (0.5f + d)
        val sy = sn(y * 0.7f + 0.5f) * 0.5f + sn(y * 1.9f) * 0.3f + sn(y * 4.3f + 0.2f) * 0.2f * (0.5f + d)
        cl((sx + sy) * 0.5f + 0.05f * sin(T * p))
    }
    s("Origami folds", THREE, 0xFFE9EDC9, 0xFFCCD5AE, 0xFFFAEDCD) { x, y, p, d, z ->
        val b = y * 0.92f; val a = x * 0.8f + y * 0.46f
        val up = if (fr(a) + fr(b) > 1f) 1 else 0
        floor(h(floor(a).toInt() * 2 + up, floor(b).toInt(), z) * 3f) / 2f
    }
    s("Kraft paper", GRAD, 0xFF9C6644, 0xFFB08968, 0xFFDDB892) { x, y, p, d, z ->
        cl(fbm(x * 3f, y * 3f, z, 5) * 0.8f + (0.1f + 0.15f * d) * vn(x * 30f, y * 2f, z + 3))
    }
    s("Velvet", GRAD, 0xFF370617, 0xFF9D0208, 0xFFFFBA08) { x, y, p, d, z -> sn(fbm(x * 0.7f, y * 0.7f, z, 4) * (1.5f + d) + x * 0.2f + p) }
    s("Sequins", GLOW, 0xFF240046, 0xFF7B2CBF, 0xFFFFE6FF) { x, y, p, d, z ->
        val yy = y * 3f; val row = floor(yy).toInt()
        val xx = x * 3f + if ((row and 1) == 0) 0f else 0.5f
        val hh = h(floor(xx).toInt(), row, z)
        inside(dotAt(fr(xx) - 0.5f, fr(yy) - 0.5f, 0.42f), 0.42f) * (0.35f + 0.65f * sn(p + hh + x * 0.1f).pow(6 + (d * 10f).toInt()))
    }
}

private fun BgStyles.nature() {
    s("Rolling sea", GRAD, 0xFF03045E, 0xFF0077B6, 0xFFCAF0F8) { x, y, p, d, z ->
        sn(y * 1.5f + 0.3f * sin(T * (x * 0.5f + p)) + 0.15f * sin(T * (x * 1.3f - 2f * p)) * (0.5f + d))
    }
    s("Campfire", GLOW, 0xFF1A0500, 0xFFE85D04, 0xFFFFDD00) { x, y, p, d, z ->
        cl(flow(x * 0.9f, y * 0.9f, p, 0f, 3f, z, 4) * (1f + 0.6f * d) * cl((y + 2f) / 3f) * 1.6f - 0.25f)
    }
    s("Rain on glass", GRAD, 0xFF1D3557, 0xFF457B9D, 0xFFE0FBFC) { x, y, p, d, z ->
        val xx = x * 2f
        val hh = h(floor(xx).toInt(), 5, z)
        val yy = y * 1.2f - p * (1f + floor(hh * 3f)) + hh * 7f
        val lx = fr(xx) - 0.5f; val ly = fr(yy) - 0.5f
        val drop = inside(len(lx * 1.6f, ly), 0.12f + 0.05f * d)
        val trail = if (ly < 0f) line(abs(lx), 0.02f) * (0.5f + ly) else 0f
        cl(0.3f + fbm(x * 0.5f, y * 0.5f, z, 2) * 0.3f + max(drop, trail * 0.6f) * 0.6f)
    }
    s("Blizzard", GLOW, 0xFF1B263B, 0xFF778DA9, WH) { x, y, p, d, z ->
        var v = 0f
        for (l in 0..2) {
            val sc = 1.5f + l; val n = 3 + l
            val xx = x * sc + 0.3f * sin(T * (y * 0.2f + p)); val yy = y * sc - p * n
            val ix = floor(xx).toInt(); val iy = floor(yy).toInt()
            val ox = 0.2f + 0.6f * ph(ix, iy, z + l, n); val oy = 0.2f + 0.6f * ph(ix, iy, z + l + 9, n)
            v = max(v, exp(-dotAt(fr(xx) - ox, fr(yy) - oy, 0.12f) * (30f - 6f * l - 10f * d)) * (0.5f + 0.25f * l))
        }
        v
    }
    s("Grass", GRAD, 0xFF081C15, 0xFF2D6A4F, 0xFF95D5B2) { x, y, p, d, z ->
        val xx = x * 4f
        val top = -0.5f - h(floor(xx).toInt(), 2, z) * (0.8f + d)
        val k = cl((y - top) / 2.5f)
        val lx = fr(xx + 0.25f * sin(T * (p + x * 0.1f)) * (1f - k)) - 0.5f
        if (y > top) line(abs(lx), 0.35f * k + 0.03f) * (0.4f + 0.6f * k) else 0f
    }
    s("Falling leaves", THREE, 0xFFFEFAE0, 0xFFDDA15E, 0xFFBC6C25) { x, y, p, d, z ->
        val xx = x * 1.3f; val yy = y * 1.3f - 3f * p
        val ix = floor(xx).toInt(); val iy = floor(yy).toInt()
        val hh = ph(ix, iy, z, 3)
        val a = T * (hh + p * (if (hh > 0.5f) 1f else -1f))
        val lx0 = fitX(fr(xx) - 0.5f + 0.15f * sin(T * (p + hh))); val ly0 = fitY(fr(yy) - 0.5f)
        inside(shp(rx(lx0, ly0, a), ry(lx0, ly0, a), 0.18f + 0.1f * d, 0.18f + 0.1f * d, len(rx(lx0, ly0, a), ry(lx0, ly0, a) * 2.2f)), 0.18f + 0.1f * d) * (if (hh > 0.5f) 1f else 0.5f)
    }
    s("Daisies", THREE, 0xFF95D5B2, WH, 0xFFFFC300) { x, y, p, d, z ->
        val lx = fitX(fr(x) - 0.5f); val ly = fitY(fr(y) - 0.5f)
        val r = len(lx, ly)
        val n = 6 + (d * 4f).roundToInt()
        val petals = inside(shp(lx, ly, 0.32f, 0.2f + 0.14f * abs(cos(PI * (ang(lx, ly) * n + p))), r), 0.2f + 0.14f * abs(cos(PI * (ang(lx, ly) * n + p))))
        max(petals * 0.5f, bare() * inside(r, 0.09f))
    }
    s("Tree rings", GRAD, 0xFF6F4518, 0xFFA47148, 0xFFE6CCB2) { x, y, p, d, z -> sn(len(x, y) * (1.5f + d) + fbm(x * 0.6f, y * 0.6f, z, 3) * 1.5f - p) }
    s("Swirled marble", GRAD, 0xFF2B2D42, 0xFF8D99AE, 0xFFEDF2F4) { x, y, p, d, z -> sn(x * 0.4f + y * 0.2f + flow(x * 0.5f, y * 0.5f, p, 0.5f, 0.3f, z, 5) * (2f + 2f * d)) }
    s("River stones", THREE, 0xFF495057, 0xFF6C757D, 0xFFADB5BD) { x, y, p, d, z ->
        val v = vorAll(x * 1.2f, y * 1.2f, 0f, z, 0f)
        ss(0.04f, 0.12f + 0.1f * d, v[1]) * (0.5f + 0.5f * v[2] * (0.7f + 0.3f * sn(p + v[2])))
    }
    s("Fluffy sky", GRAD, 0xFF4EA8DE, 0xFF90E0EF, WH) { x, y, p, d, z -> cl(con(flow(x * 0.4f, y * 0.6f, p, 1f, 0f, z, 5), 1.5f + 2f * d) * 1.1f + y * 0.05f) }
    s("Molten lava", GLOW, 0xFF1A0000, 0xFFD00000, 0xFFFFBA08) { x, y, p, d, z ->
        cl(1f - abs(flow(x * 0.7f, y * 0.7f, p, 0.3f, 0.6f, z, 4) * 2f - 1f) * (3f - 1.5f * d))
    }
    s("Ice cracks", GRAD, 0xFF023E8A, 0xFF48CAE4, WH) { x, y, p, d, z ->
        val v = vorAll(x, y, 0f, z, 0f)
        cl(0.35f + 0.25f * fbm(x, y, z + 1, 3) + line(v[1], 0.02f + 0.02f * d) * (0.6f + 0.4f * sn(p + v[2])))
    }
    s("Rising bubbles", GLOW, 0xFF023047, 0xFF219EBC, 0xFFE0FBFC) { x, y, p, d, z ->
        val xx = x * 1.5f; val yy = y * 1.5f + 4f * p
        val hh = ph(floor(xx).toInt(), floor(yy).toInt(), z, 4)
        val lx = fr(xx) - 0.5f + 0.1f * sin(T * (p * 2f + hh)); val ly = fr(yy) - 0.5f
        val r = 0.1f + 0.2f * hh * (0.5f + d)
        line(abs(dotAt(lx, ly, r) - r), 0.03f) * 0.8f + inside(len(lx + r * 0.4f, ly + r * 0.4f), r * 0.2f) * 0.5f
    }
    s("Thunderstorm", GRAD, 0xFF0D1321, 0xFF3E5C76, WH) { x, y, p, d, z ->
        val flash = max(0f, sin(T * p * 2f)).pow(12) + 0.6f * max(0f, sin(T * (p * 2f - 0.1f))).pow(20)
        cl(fbm(x * 0.5f, y * 0.8f, z, 4) * 0.6f + flash * (0.5f + 0.5f * d))
    }
    s("Desert heat", GRAD, 0xFFE76F51, 0xFFF4A261, 0xFFE9C46A) { x, y, p, d, z ->
        sn(y * 0.6f + 0.3f * sin(T * x * 0.3f) + (0.05f + 0.1f * d) * sin(T * (x * 1.5f + 2f * p)) - p)
    }
    s("Raindrop pond", GLOW, 0xFF0B2545, 0xFF13315C, 0xFF8DA9C4) { x, y, p, d, z ->
        val xx = x * 0.9f; val yy = y * 0.9f
        val ix = floor(xx).toInt(); val iy = floor(yy).toInt()
        val hh = h(ix, iy, z)
        val t = fr(p * (1f + floor(hh * 2f)) + hh)
        val r = len(fr(xx) - 0.3f - 0.4f * hh, fr(yy) - 0.3f - 0.4f * h(ix, iy, z + 1))
        var v = 0f
        for (k in 0..1) {
            val rr = (t - k * 0.15f) * (0.5f + 0.2f * d)
            if (rr > 0f) v += line(abs(r - rr), 0.012f) * (1f - t)
        }
        v
    }
    s("Bamboo", THREE, 0xFFE9F5DB, 0xFF718355, 0xFF97A97C) { x, y, p, d, z ->
        val xx = x * 1.5f
        val hh = h(floor(xx).toInt(), 6, z)
        val lx = fr(xx + 0.05f * sin(T * (p + hh)) * (y + 2f) * 0.3f) - 0.5f
        val w = 0.16f + 0.06f * d
        if (abs(lx) > w) 0f else if (line(di(y * 0.8f + hh), 0.03f) > 0.5f || abs(lx) > w - 0.04f) 0.5f else 1f
    }
    s("Cherry blossoms", THREE, 0xFFFFF0F5, 0xFFFFB3C6, 0xFFFB6F92) { x, y, p, d, z ->
        val xx = x * 1.6f; val yy = y * 1.6f - 2f * p
        val hh = ph(floor(xx).toInt(), floor(yy).toInt(), z, 2)
        if (hh < 0.5f - 0.4f * d) 0f else {
            val lx = fitX(fr(xx) - 0.5f + 0.12f * sin(T * (p + hh))); val ly = fitY(fr(yy) - 0.5f)
            val r = len(lx, ly)
            max(inside(shp(lx, ly, 0.22f, 0.12f + 0.12f * abs(cos(PI * (ang(lx, ly) * 5f + p + hh))), r), 0.12f + 0.12f * abs(cos(PI * (ang(lx, ly) * 5f + p + hh)))) * 0.5f, bare() * inside(r, 0.05f))
        }
    }
    s("Waterfall", GRAD, 0xFF023E8A, 0xFF0096C7, WH) { x, y, p, d, z -> cl(con(flow(x * 3f, y * 0.25f, p, 0f, -3f, z, 3), 2f + 2f * d) * 0.9f + 0.1f * sn(x * 2f)) }
}

private fun BgStyles.tech() {
    s("Circuit traces", THREE, 0xFF003B2E, 0xFF1B9C6E, 0xFFB7FFD8) { x, y, p, d, z ->
        val xx = x * 2f; val yy = y * 2f
        val ix = floor(xx).toInt(); val iy = floor(yy).toInt()
        val lx = fr(xx) - 0.5f; val ly = fr(yy) - 0.5f
        val hh = h(ix, iy, z); val w = 0.04f + 0.04f * d
        val tr = if (hh < 0.33f) line(abs(ly), w) else if (hh < 0.66f) line(abs(lx), w)
        else max(line(abs(lx), w) * (if (ly < 0f) 1f else 0f), line(abs(ly), w) * (if (lx > 0f) 1f else 0f))
        val pad = if (h(ix, iy, z + 1) > 0.75f) inside(len(lx, ly), 0.13f) else 0f
        max(tr, pad) * (0.5f + 0.5f * sn((ix + iy) * 0.125f - p * 2f).pow(6))
    }
    s("Code rain", GLOW, BK, 0xFF008F11, 0xFFB6FFB0) { x, y, p, d, z ->
        val xx = x * 4f; val yy = y * 4f
        val ix = floor(xx).toInt(); val iy = floor(yy).toInt()
        val hh = h(ix, 7, z)
        val head = fr(iy * (0.03f + 0.04f * d) - p * (1f + floor(hh * 3f)) + hh)
        val lx = abs(fr(xx) - 0.5f); val ly = abs(fr(yy) - 0.5f)
        val glyph = if (h(ix, iy, z + floor(fr(p) * 6f).toInt()) > 0.5f) (if (lx < 0.12f && ly < 0.32f) 1f else 0f)
        else line(abs(max(lx / 0.7f, ly) - 0.3f), 0.05f)
        glyph * head.pow(3)
    }
    s("Loading bars", THREE, 0xFF212529, 0xFF495057, 0xFF4CC9F0) { x, y, p, d, z ->
        val yy = y * 2f
        if (abs(fr(yy) - 0.5f) > 0.2f + 0.1f * d) 0f
        else if ((x + 2f) / 4f < fr(p + h(floor(yy).toInt(), 3, z))) 1f else 0.5f
    }
    s("Sonar", GLOW, 0xFF001219, 0xFF0A9396, 0xFF94D2BD) { x, y, p, d, z ->
        val r = len(x, y); val sweep = fr(ang(x, y) - p)
        val trail = exp(-sweep * (8f - 4f * d)) * cl(1.8f - r * 0.4f)
        val blip = if (cellH(x * 1.5f, y * 1.5f, z) > 0.93f) dotIn(x * 1.5f, y * 1.5f, 0.1f) * exp(-sweep * 3f) else 0f
        max(max(trail * 0.8f, lineC(r * 1.2f, 0.02f, ang(x, y) * 8f) * 0.4f), blip)
    }
    s("Equalizer", THREE, 0xFF0D0D0D, 0xFF06D6A0, 0xFFFFD166) { x, y, p, d, z ->
        val xx = x * 3f
        val hh = h(floor(xx).toInt(), 4, z)
        val lvl = 0.5f + (0.25f + 0.2f * d) * sin(T * (p * (1f + floor(hh * 3f)) + hh))
        val u = (1.6f - y) / 3.2f
        if (abs(fr(xx) - 0.5f) > 0.38f || u > lvl || line(di(y * 4f), 0.12f) > 0.5f) 0f else if (u > 0.75f) 1f else 0.5f
    }
    s("Oscilloscope", GLOW, 0xFF001B0E, 0xFF2DC653, 0xFFB7EFC5) { x, y, p, d, z ->
        val wv = 0.8f * sin(T * (x * 0.5f + p)) * (0.6f + 0.4f * sin(T * x * 0.13f)) + 0.3f * d * sin(T * (x * 1.5f - 2f * p))
        max(lineG(y - wv, 12f, x), 0.15f * max(lineC(x, 0.01f, y), lineC(y, 0.01f, x)))
    }
    s("Hex network", GLOW, 0xFF03071E, 0xFF4361EE, 0xFFB5E2FA) { x, y, p, d, z ->
        val hm = hexM(x * 1.2f, y * 1.2f)
        exp(-abs(0.5f - hm) * (30f - 15f * d)) * (0.4f + 0.6f * sn(p + hexId(x * 1.2f, y * 1.2f, z)).pow(4))
    }
    s("LED matrix", GLOW, 0xFF0A0A0A, 0xFFFF4D00, 0xFFFFE066) { x, y, p, d, z ->
        dotIn(x * 4f, y * 4f, 0.3f) * (0.15f + 0.85f * sn(x * 0.25f + y * 0.15f - p).pow(2 + (d * 4f).toInt()))
    }
    s("Scan grid", THREE, 0xFF001D3D, 0xFF003566, 0xFFFFC300) { x, y, p, d, z ->
        val g = max(lineC(x * 2f, 0.03f, y * 2f), lineC(y * 2f, 0.03f, x * 2f))
        val band = exp(-abs(fr(y * 0.25f - p) - 0.5f) * (30f - 15f * d))
        max(g * 0.5f, band * (0.5f + g * 0.5f))
    }
    s("Barcode scan", THREE, WH, BK, 0xFFFF0000) { x, y, p, d, z ->
        val bars = if (h(floor(x * (6f + 8f * d)).toInt(), 0, z) > 0.45f) 0.5f else 0f
        if (exp(-abs(y - 1.4f * sin(T * p)) * 30f) > 0.5f) 1f else bars
    }
    s("Data stream", GLOW, 0xFF020024, 0xFF00D4FF, WH) { x, y, p, d, z ->
        val yy = y * 5f
        val hh = h(floor(yy).toInt(), 9, z)
        val u = fr(x * (0.5f + hh) - p * (1f + floor(hh * 4f)) + hh * 3f)
        val l = 0.3f + 0.3f * d
        if (u < l) lineS(fr(yy) - 0.5f, 0.12f, -u) * (0.4f + 0.6f * u / l) else 0f
    }
    s("Pixel shuffle", CYCLE, 0xFF4361EE, 0xFF7209B7, 0xFFF72585) { x, y, p, d, z -> fr(cellH(x * (3f + 3f * d), y * (3f + 3f * d), z) + p) }
    s("Glitch shift", GRAD, BK, 0xFFFF006E, 0xFF00F5D4) { x, y, p, d, z ->
        val q = floor(fr(p) * 8f).toInt()
        val row = floor(y * 6f).toInt()
        val off = if (h(row, q, z) > 0.7f) (h(row, q, z + 1) - 0.5f) * (1f + 2f * d) else 0f
        sn((x + off) * 1.2f) * 0.8f + (if (h(row, q, z + 2) > 0.85f) 0.2f else 0f)
    }
    s("Wi-Fi waves", TWO, 0xFF14213D, 0xFFFCA311, WH) { x, y, p, d, z ->
        val yy = y - 1.5f
        if (abs(x) < -yy * (0.8f + 0.6f * d)) sn(len(x, yy) * 1.5f - p) else 0f
    }
    s("Hologram", HUE, WH, WH, WH) { x, y, p, d, z -> fr(x * 0.15f + y * 0.1f + (0.04f + 0.08f * d) * sin(T * (y * 3f + p)) + p) }
    s("Pixel fire", STEPS, 0xFF370617, 0xFFDC2F02, 0xFFFFBA08) { x, y, p, d, z ->
        val k = 6f + 6f * (1f - d)
        val qx = floor(x * k) / k; val qy = floor(y * k) / k
        cl(flow(qx, qy, p, 0f, 3f, z, 3) * (0.6f + (qy + 1.5f) * 0.3f) - 0.1f)
    }
    s("Static bands", GRAD, 0xFF111111, 0xFF777777, WH) { x, y, p, d, z ->
        val n = h(floor(x * 30f).toInt(), floor(y * (6f + 12f * d)).toInt(), z + floor(fr(p) * 10f).toInt())
        n * (0.5f + 0.5f * sn(y * 0.4f - p))
    }
    s("Progress rings", THREE, 0xFF1B1B1E, 0xFF3A3A40, 0xFF06D6A0) { x, y, p, d, z ->
        val r = len(x, y) * 1.5f; val ring = floor(r)
        if (abs(fr(r) - 0.5f) > 0.15f + 0.15f * d || ring < 1f) 0f
        else if (fr(ang(x, y) + 0.25f) < fr(p + ring * 0.17f)) 1f else 0.5f
    }
    s("Grid pulse", GLOW, 0xFF000814, 0xFF003566, 0xFF00F5FF) { x, y, p, d, z ->
        val gx = x * 1.5f; val gy = y * 1.5f
        val base = exp(-min(di(gx), di(gy)) * 30f) * 0.25f
        val e = 12 - (d * 8f).toInt()
        val h1 = sn(gx * 0.25f - p * 2f + floor(gy + 0.5f) * 0.37f).pow(e) * exp(-di(gy) * 30f)
        val h2 = sn(gy * 0.25f - p * 2f + floor(gx + 0.5f) * 0.61f).pow(e) * exp(-di(gx) * 30f)
        max(base, max(h1, h2))
    }
    s("Pixel rain", GLOW, 0xFF0D0221, 0xFF26408B, 0xFFA6CFD5) { x, y, p, d, z ->
        val xx = x * 6f; val yy = y * 6f
        val hh = h(floor(xx).toInt(), 3, z)
        val head = fr(floor(yy) * (0.03f + 0.03f * d) - p * (1f + floor(hh * 3f)) + hh)
        (if (max(abs(fr(xx) - 0.5f), abs(fr(yy) - 0.5f)) < 0.38f) 1f else 0f) * head.pow(4)
    }
}

private fun BgStyles.psychedelic() {
    s("Acid plasma", HUE, WH, WH, WH) { x, y, p, d, z ->
        val k = 0.6f + 0.6f * d
        fr((sin(x * k * 2f + T * p) + sin(y * k * 1.6f - T * p) + sin((x + y) * k + T * p) + sin(len(x, y) * k * 2f - T * p)) * 0.125f + p)
    }
    s("Hypno rings", HUE, WH, WH, WH) { x, y, p, d, z -> fr(len(x, y) * (0.3f + 0.4f * d) - p) }
    s("Melting rainbow", HUE, WH, WH, WH) { x, y, p, d, z ->
        fr(y * 0.25f + 0.3f * sin(T * (x * 0.3f + p)) + fbm(x * 0.5f, y * 0.5f, z, 3) * (0.3f + 0.4f * d) - p)
    }
    s("Kaleido stars", THREE, 0xFF10002B, 0xFFE0AAFF, 0xFFFFD60A) { x, y, p, d, z ->
        val r = len(x, y)
        val a = abs(fr(ang(x, y) * 6f) - 0.5f) / 6f * T
        val fx = r * cos(a); val fy = r * sin(a)
        cl(sn(fx * (1.2f + d) - p) + sn(fy * 3f + 0.5f * sin(T * p)) - 0.5f)
    }
    s("Trippy spiral", HUE, WH, WH, WH) { x, y, p, d, z -> fr(ang(x, y) * 3f + ln(len(x, y) + 1e-3f) * (0.5f + d) - p) }
    s("Liquid swirl", GRAD, 0xFF7400B8, 0xFF48BFE3, 0xFF80FFDB) { x, y, p, d, z ->
        val a = sin(T * p) * (2f + 3f * d) * exp(-len(x, y) * 0.6f)
        sn(rx(x, y, a) * 1.5f)
    }
    s("Color burst", HUE, WH, WH, WH) { x, y, p, d, z ->
        val n = 8f + 4f * (d * 2f).roundToInt()
        fr(floor(ang(x, y) * n) / n + len(x, y) * 0.2f - p)
    }
    s("Double ripple", GRAD, 0xFF003049, 0xFFFCBF49, 0xFFEAE2B7) { x, y, p, d, z ->
        val o = 0.8f + 0.6f * d
        (sin(len(x - o, y) * 4f - T * p) + sin(len(x + o, y) * 4f - T * p)) * 0.25f + 0.5f
    }
    s("Mandala", THREE, 0xFF3C096C, 0xFFFF6D00, 0xFFFFE8D6) { x, y, p, d, z ->
        val r = len(x, y)
        max(cl(sn(ang(x, y) * 12f + p) * sn(r * (2f + 2f * d)) * 1.5f), lineC(r * 1.5f, 0.06f, ang(x, y) * 12f))
    }
    s("Groovy bands", STEPS, 0xFFD62828, 0xFFF77F00, 0xFFFCBF49) { x, y, p, d, z -> fr(y * 0.3f + (0.2f + 0.3f * d) * sin(T * (x * 0.25f + p))) }
    s("Tie-dye swirl", HUE, WH, WH, WH) { x, y, p, d, z -> fr(ang(x, y) * 2f + len(x, y) * 0.6f + fbm(x, y, z, 3) * (0.4f + 0.6f * d) - p) }
    s("Op flower", TWO, BK, 0xFFFF4D6D, WH) { x, y, p, d, z -> sn(len(x, y) * 2f + sin(T * ang(x, y) * 6f) * (0.2f + 0.3f * d) - p) }
    s("Rainbow tunnel", HUE, WH, WH, WH) { x, y, p, d, z -> fr(0.5f / (len(x, y) + 0.1f) + ang(x, y) * (d * 2f).roundToInt() + p) }
    s("Neon zebra", GLOW, 0xFF0B0014, 0xFFFF00E5, 0xFF00FFF0) { x, y, p, d, z ->
        exp(-di(x * 0.8f + 0.5f * sin(T * (y * 0.25f + p)) + fbm(x * 0.5f, y * 0.5f, z, 2) * d) * 12f)
    }
    s("Hue checker", HUE, WH, WH, WH) { x, y, p, d, z -> fr(par(x, y) * 0.5f + cellH(x, y, z) * d + p) }
    s("Warped grid", GLOW, 0xFF001233, 0xFFFF5400, WH) { x, y, p, d, z ->
        val k = 0.2f + 0.3f * d
        val wx = x + k * sin(T * (y * 0.3f + p)); val wy = y + k * sin(T * (x * 0.3f - p))
        exp(-min(di(wx * 1.5f), di(wy * 1.5f)) * 22f)
    }
    s("Lava rainbow", HUE, WH, WH, WH) { x, y, p, d, z -> fr(flow(x * 0.5f, y * 0.5f, p, 0.4f, 0.2f, z, 4) * (1.5f + d) + p) }
    s("Hypno eye", TWO, BK, WH, WH) { x, y, p, d, z ->
        val r = len(x, y)
        if (r < 0.25f) 0f else sn(r * (2f + 2f * d) - p + 0.15f * sin(T * ang(x, y) * 12f))
    }
}

private fun BgStyles.party() {
    s("Confetti fall", THREE, 0xFF22223B, 0xFFFF006E, 0xFFFFBE0B) { x, y, p, d, z ->
        val xx = x * 3f; val yy = y * 3f - 4f * p
        val ix = floor(xx).toInt(); val iy = floor(yy).toInt()
        val hh = ph(ix, iy, z, 4)
        if (hh < 0.4f - 0.3f * d) 0f else {
            val a = T * (hh * 3f + p * (if (hh > 0.7f) 2f else -1f))
            val lx0 = fr(xx) - 0.5f + 0.15f * sin(T * (p + hh)); val ly0 = fr(yy) - 0.5f
            val box = if (abs(rx(lx0, ly0, a)) < 0.16f && abs(ry(lx0, ly0, a)) < 0.07f) 1f else 0f
            box * (if (ph(ix, iy, z + 1, 4) > 0.5f) 1f else 0.5f)
        }
    }
    s("Streamers", THREE, 0xFFFFF8E7, 0xFFEF476F, 0xFF118AB2) { x, y, p, d, z ->
        val u = (x + y) * 0.7071f; val w = (x - y) * 0.7071f
        val band = fr(u * 0.6f + 0.15f * sin(T * (w * 0.4f + p)))
        if (band < 0.12f + 0.08f * d) 0.5f else if (band in 0.5f..(0.62f + 0.08f * d)) 1f else 0f
    }
    s("Balloons", THREE, 0xFF8ECAE6, 0xFFE63946, WH) { x, y, p, d, z ->
        val xx = x * 1.2f; val yy = y * 1.2f + 2f * p
        val hh = ph(floor(xx).toInt(), floor(yy).toInt(), z, 2)
        val lx = fr(xx) - 0.5f + 0.06f * sin(T * (p + hh)); val ly = fr(yy) - 0.5f
        val ball = inside(len(lx * 1.15f, ly + 0.08f), 0.18f + 0.06f * d)
        val shine = inside(len(lx + 0.07f, ly + 0.16f), 0.04f)
        val string = if (ly > 0.14f) line(abs(lx - 0.03f * sin(T * ly * 3f)), 0.012f) else 0f
        max(ball * (if (shine > 0.5f) 1f else 0.5f), string * 0.5f)
    }
    s("Disco ball", GLOW, 0xFF10002B, 0xFF9D4EDD, WH) { x, y, p, d, z ->
        val r = len(x, y); val big = 1.1f
        if (r < big) {
            val zz = sqrt(big * big - r * r)
            val lon = (atan2(x, zz) / T + p) * 24f; val lat = y / big * 8f
            val hh = h(Math.floorMod(floor(lon).toInt(), 24), floor(lat).toInt(), z)
            val edge = line(min(di(lon), di(lat)), 0.08f)
            (0.25f + (0.5f + 0.3f * d) * hh.pow(6) * sn(p * 3f + hh * 5f) + 0.35f * zz / big) * (1f - edge * 0.6f)
        } else {
            val xx = x * 2f + 4f * p; val yy = y * 2f
            if (h(Math.floorMod(floor(xx).toInt(), 4), floor(yy).toInt(), z + 3) > 0.6f) exp(-len(fr(xx) - 0.5f, fr(yy) - 0.5f) * 12f) * 0.8f else 0f
        }
    }
    s("Disco floor", THREE, 0xFF0B0B0B, 0xFFFF006E, 0xFF3A86FF) { x, y, p, d, z ->
        val xx = x * 1.5f; val yy = y * 1.5f
        val hh = h(floor(xx).toInt(), floor(yy).toInt(), z + floor(fr(p) * 4f).toInt())
        val tile = if (max(abs(fr(xx) - 0.5f), abs(fr(yy) - 0.5f)) < 0.44f) 1f else 0f
        tile * (if (hh < 0.3f + 0.3f * d) 0f else if (hh < 0.65f + 0.15f * d) 0.5f else 1f)
    }
    s("Fireworks", GLOW, 0xFF03045E, 0xFFFF9E00, WH) { x, y, p, d, z ->
        val xx = x * 0.8f; val yy = y * 0.8f
        val t = fr(p + h(floor(xx).toInt(), floor(yy).toInt(), z))
        val lx = fr(xx) - 0.5f; val ly = fr(yy) - 0.5f - t * t * 0.1f
        val r = len(lx, ly); val rr = t * (0.35f + 0.1f * d)
        val da = di(ang(lx, ly) * 12f)
        val spark = exp(-abs(r - rr) * 30f - da * 12f) * (1f - t) * (1f - t)
        val trail = if (r < rr) exp(-da * 20f) * cl(1f - (rr - r) * 6f) * 0.4f * (1f - t) else 0f
        max(spark * 1.5f, trail)
    }
    s("String lights", THREE, 0xFF0B132B, 0xFF5BC0BE, 0xFFFFD166) { x, y, p, d, z ->
        val ly = fr(y * 1.2f) - 0.5f
        val wy = -0.2f + (fr(x * 0.5f) - 0.5f).pow(2) * 1f
        val wire = lineS(ly - wy, 0.012f, x * 2f)
        val idx = floor(x * 2f)
        val bulb = inside(dotAt(fr(x * 2f) - 0.5f, (ly - wy - 0.08f) * 0.8f, 0.07f), 0.07f)
        val lit = sn(p * 2f + idx * (0.25f + 0.25f * d)) > 0.5f
        max(wire * 0.4f, bulb * (if (lit) 1f else 0.5f))
    }
    s("Peppermints", THREE, 0xFFFFF0F3, 0xFFD90429, WH) { x, y, p, d, z ->
        val lx = fr(x) - 0.5f; val ly = fr(y) - 0.5f; val r = len(lx, ly)
        if (r > 0.36f) 0f else if (r > 0.33f) 0.5f
        else if (sn(ang(lx, ly) * 8f + r * (1f + 2f * d) - p) > 0.5f) 0.5f else 1f
    }
    s("Snowflakes", GLOW, 0xFF023E8A, 0xFF90E0EF, WH) { x, y, p, d, z ->
        val xx = x * 1.4f; val yy = y * 1.4f - 2f * p
        val hh = ph(floor(xx).toInt(), floor(yy).toInt(), z, 2)
        val lx = fr(xx) - 0.5f + 0.1f * sin(T * (p + hh)); val ly = fr(yy) - 0.5f
        val r = len(lx, ly) / (0.6f + 0.5f * hh)
        val wedge = T / 6f
        val fa = abs(fr((atan2(ly, lx) + T * (hh + p) / 6f) / wedge) - 0.5f) * wedge
        val fx = r * cos(fa); val fy = r * sin(fa)
        val arm = if (fx < 0.3f) line(fy, 0.02f + 0.01f * d) else 0f
        max(arm, line(segD(fx, fy, 0.16f, 0f, 0.24f, 0.07f), 0.018f))
    }
    s("Pumpkins", THREE, 0xFF1B1B1E, 0xFFF77F00, 0xFF386641) { x, y, p, d, z ->
        val lx = fr(x) - 0.5f; val ly = fr(y) - 0.5f + 0.03f * sin(T * (p + 0.3f * floor(x)))
        val body = inside(len(lx * 0.85f, (ly - 0.05f) * 1.1f), 0.27f)
        val ribs = line(abs(abs(lx) - (0.1f + 0.03f * d)), 0.012f)
        val stem = if (abs(lx) < 0.035f && ly > -0.32f && ly < -0.18f) 1f else 0f
        max(body * (0.5f - 0.5f * ribs), stem)
    }
    s("Spooky eyes", TWO, BK, 0xFFFFD60A, WH) { x, y, p, d, z ->
        val xx = x * 1.2f; val yy = y * 1.2f
        val hh = h(floor(xx).toInt(), floor(yy).toInt(), z)
        if (hh < 0.6f - 0.4f * d) 0f else {
            val lx = fr(xx) - 0.5f; val ly = fr(yy) - 0.5f
            val open = 0.05f + 0.95f * ss(0f, 0.06f, abs(fr(p + hh) - 0.5f))
            var v = 0f
            for (sd in -1..1 step 2) {
                val ex = lx - sd * 0.12f
                v = max(v, inside(len(ex, ly / open * 1.6f), 0.08f) * (1f - line(abs(ex), 0.015f)))
            }
            v
        }
    }
    s("Easter eggs", THREE, 0xFFE9F5DB, 0xFFFFAFCC, 0xFF8ECAE6) { x, y, p, d, z ->
        val lx = fr(x) - 0.5f; val ly = fr(y) - 0.5f + 0.03f * sin(T * (p + 0.2f * (floor(x) + floor(y))))
        val egg = inside(len(lx * (1f + ly * 0.6f) * 1.25f, ly * 0.95f), 0.32f)
        egg * (if (sn(ly * 6f + tri(lx * 4f) * (0.4f + 0.6f * d)) > 0.5f) 0.5f else 1f)
    }
    s("Gift boxes", THREE, 0xFF2B9348, 0xFFD00000, 0xFFFFD60A) { x, y, p, d, z ->
        val lx = fr(x) - 0.5f; val ly = fr(y) - 0.5f + 0.05f * abs(sin(PI * (p + 0.25f * floor(x))))
        val w = 0.05f + 0.03f * d
        val bow = max(inside(len(lx - 0.08f, ly + 0.36f), 0.06f), inside(len(lx + 0.08f, ly + 0.36f), 0.06f))
        if (bow > 0.5f) 1f else if (max(abs(lx), abs(ly)) > 0.3f) 0f else if (abs(lx) < w || abs(ly) < w) 1f else 0.5f
    }
    s("Stage lights", GLOW, 0xFF0B090A, 0xFF7209B7, 0xFFFFD6FF) { x, y, p, d, z ->
        var v = 0f
        for (i in 0..2) {
            val dx = x - (i - 1) * 1.6f; val dy = y + 2.2f
            val aa = atan2(dx, dy) - 0.5f * sin(T * (p + i * 0.33f))
            v += exp(-abs(aa) * (6f + 6f * (1f - d))) * cl(1.2f - dy * 0.2f) * 0.7f
        }
        v
    }
    s("Sparklers", GLOW, 0xFF14213D, 0xFFFCA311, WH) { x, y, p, d, z ->
        val xx = x * 1.2f; val yy = y * 1.2f
        val ix = floor(xx).toInt(); val iy = floor(yy).toInt()
        val lx = fr(xx) - 0.5f; val ly = fr(yy) - 0.5f
        val r = len(lx, ly); val a = ang(lx, ly)
        val ray = h(floor(a * 40f).toInt(), ix * 31 + iy, z + floor(fr(p) * 12f).toInt())
        val l = 0.1f + 0.35f * ray * (0.5f + 0.5f * d)
        max(exp(-r * 18f), if (r < l) exp(-di(a * 40f) * 8f) * (1f - r / l) * 0.8f else 0f)
    }
    s("Bunting", THREE, 0xFFFDF0D5, 0xFFC1121F, 0xFF669BBC) { x, y, p, d, z ->
        val yy = y * 0.9f; val ly = fr(yy) - 0.5f
        val top = -0.3f + 0.08f * cos(T * x * 0.25f) + 0.04f * sin(T * (p + floor(yy) * 0.3f))
        val k = (ly - top) / (0.35f + 0.1f * d)
        val lx = fr(x * 2f) - 0.5f
        if (k in 0f..1f && abs(lx) < 0.42f * (1f - k)) (if ((floor(x * 2f).toInt() and 1) == 0) 0.5f else 1f)
        else line(abs(ly - top), 0.012f) * 0.5f
    }
    s("Heartbeat", TWO, 0xFFFFCCD5, 0xFFC9184A, WH) { x, y, p, d, z ->
        val beat = 1f + 0.15f * max(0f, sin(T * p * 2f)).pow(8) * (1f + d)
        heartIn((fitX(fr(x) - 0.5f)) / beat, (fitY(fr(y) - 0.5f)) / beat, 0.3f)
    }
    s("Lanterns", GLOW, 0xFF0B0C10, 0xFFE85D04, 0xFFFFD166) { x, y, p, d, z ->
        val xx = x * 1.2f; val yy = y * 1.2f + 3f * p
        val hh = ph(floor(xx).toInt(), floor(yy).toInt(), z, 3)
        if (hh < 0.35f) 0f else {
            val lx = fr(xx) - 0.5f + 0.08f * sin(T * (p + hh)); val ly = fr(yy) - 0.5f
            exp(-len(lx * 1.3f, ly) * (8f - 3f * d)) * (0.7f + 0.3f * sn(p * 3f + hh * 4f))
        }
    }
}

private fun BgStyles.moreWaves() {
    s("Sine stack", THREE, 0xFF0B132B, 0xFF3A506B, 0xFF5BC0BE) { x, y, p, d, z -> fr(y * 0.5f + (0.2f + 0.3f * d) * sin(T * (x * 0.4f + p))) }
    s("Square wave", TWO, 0xFF1D3557, 0xFFF1FAEE, WH) { x, y, p, d, z -> sn(y * 1.2f + (0.25f + 0.25f * d) * (if (fr(x * 0.8f + p) < 0.5f) 1f else -1f)) }
    s("Triangle wave", GLOW, 0xFF001219, 0xFFEE9B00, WH) { x, y, p, d, z -> exp(-di(y * 0.8f + (0.5f + 0.5f * d) * tri(x * 0.6f + p)) * 16f) }
    s("Standing wave", GLOW, 0xFF03071E, 0xFF48CAE4, WH) { x, y, p, d, z ->
        var v = 0f
        for (k in 0..2) {
            val yy = y + (k - 1) * 1.1f
            v = max(v, exp(-abs(yy - (0.5f + 0.3f * d) * sin(T * x * 0.5f) * cos(T * (p + k * 0.1f))) * 14f))
        }
        v
    }
    s("Choppy sea", GRAD, 0xFF001845, 0xFF0466C8, 0xFFDDEEFF) { x, y, p, d, z ->
        cl(sn(y * 1.2f + 0.2f * sin(T * (x * 0.5f + p)) + 0.1f * sin(T * (x * 1.7f - 2f * p)) + 0.06f * (1f + 2f * d) * sin(T * (x * 3.1f + 3f * p))) +
            0.2f * (fbm(x * 2f, y * 2f, z, 2) - 0.5f))
    }
    s("Wavy grid", TWO, 0xFF2D00F7, 0xFFF20089, WH) { x, y, p, d, z ->
        val k = 0.1f + 0.2f * d
        max(lineC((x + k * sin(T * (y * 0.5f + p))) * 1.2f, 0.05f, (y + k * sin(T * (x * 0.5f + p))) * 1.2f), lineC((y + k * sin(T * (x * 0.5f + p))) * 1.2f, 0.05f, (x + k * sin(T * (y * 0.5f + p))) * 1.2f))
    }
    s("Surf", GRAD, 0xFF006D77, 0xFF83C5BE, WH) { x, y, p, d, z ->
        val crest = sn(y * 0.8f - p + 0.25f * sin(T * x * 0.3f))
        cl(crest * 0.7f + ss(0.85f - 0.2f * d, 1f, crest) * fbm(x * 3f, y * 3f, z, 3) * 2f)
    }
    s("Breeze lines", GLOW, 0xFFE0FBFC, 0xFF98C1D9, 0xFF3D5A80) { x, y, p, d, z ->
        val yy = y * 2f
        val hh = h(floor(yy).toInt(), 1, z)
        val wv = fr(yy + 0.15f * sin(T * (x * 0.4f + p))) - 0.5f
        exp(-abs(wv) * (20f - 10f * d)) * ss(0.3f, 0.6f, sn(x * 0.3f - p * (1f + floor(hh * 2f)) + hh))
    }
    s("Wave dots", TWO, 0xFF14213D, 0xFFFCA311, WH) { x, y, p, d, z -> dotIn(x * 2f, y * 2f + 0.5f * sin(T * (x * 0.4f + p)), 0.15f + 0.1f * d) }
    s("Ripple pond", GRAD, 0xFF0B3954, 0xFF087E8B, 0xFFBFD7EA) { x, y, p, d, z ->
        var v = 0f
        for (i in 0..2) {
            val r = len(x - (i - 1) * 1.3f, y - ((i % 2) * 0.8f - 0.4f))
            v += sin(T * (r * (1f + d) - p - i * 0.33f)) * exp(-r * 0.6f)
        }
        0.5f + v * 0.3f
    }
    s("Wave weave", THREE, 0xFF3D348B, 0xFF7678ED, 0xFFF7B801) { x, y, p, d, z ->
        val k = 0.2f + 0.2f * d
        (sn(x * 0.6f + k * sin(T * (y * 0.5f + p))) + sn(y * 0.6f + k * sin(T * (x * 0.5f - p)))) * 0.5f
    }
}
