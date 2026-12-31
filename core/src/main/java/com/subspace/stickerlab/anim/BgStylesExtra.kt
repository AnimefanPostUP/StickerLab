package com.subspace.stickerlab.anim

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The third set of Background variations (after [moreStyles]): kaleidoscopes, fluids, food,
 * weather, crystals, comics, sci-fi, pastels, glitch art and bold graphics; 20 per category. The
 * same rules as before: a value 0..1 per point, every movement in whole periods per loop (whole
 * turns, whole cells, or cells whose random values repeat after as many rows as they move), so each
 * loops seamlessly. Only ever add at the end: documents keep the index.
 */

private const val XW = 0xFFFFFFFF
private const val XB = 0xFF000000

private fun xmd(v: Float, m: Float) = v - floor(v / m) * m

/** The angle [a] (radians) folded into one mirrored wedge of [n] around the circle. */
private fun wedge(a: Float, n: Int): Float {
    val seg = BgStyles.T / n
    val q = xmd(a, seg)
    return min(q, seg - q)
}

/** A cell's random value that repeats every [n] rows (cells that move [n] rows per loop). */
private fun rowH(ix: Int, iy: Int, s: Int, n: Int) = BgStyles.h(ix, Math.floorMod(iy, n), s)

/** The loop split into [n] frames: which one (for things that change frame by frame). */
private fun frameOf(p: Float, n: Int) = (BgStyles.fr(p) * n).toInt()

private val hexLoc = ThreadLocal.withInitial { FloatArray(2) }

/** The point relative to the middle of its hexagon ([BgStyles.hexM]'s layout); one array per thread. */
private fun hexXY(x: Float, y: Float): FloatArray {
    val ax = xmd(x, 1f) - 0.5f; val ay = xmd(y, 1.732f) - 0.866f
    val bx = xmd(x - 0.5f, 1f) - 0.5f; val by = xmd(y - 0.866f, 1.732f) - 0.866f
    val o = hexLoc.get()!!
    if (ax * ax + ay * ay < bx * bx + by * by) { o[0] = ax; o[1] = ay } else { o[0] = bx; o[1] = by }
    return o
}

/** A rounded box (half size [bx] × [by], corner [r]): distance outside it (negative inside). */
private fun boxD(x: Float, y: Float, bx: Float, by: Float, r: Float): Float {
    val qx = abs(x) - bx + r; val qy = abs(y) - by + r
    return sqrt(max(qx, 0f) * max(qx, 0f) + max(qy, 0f) * max(qy, 0f)) + min(max(qx, qy), 0f) - r
}

/** A capsule from −[l] to [l] along x, turned by [a]: distance to its middle line. */
private fun capsD(x: Float, y: Float, a: Float, l: Float): Float {
    val ca = cos(a); val sa = sin(a)
    val u = x * ca + y * sa; val v = -x * sa + y * ca
    val k = u.coerceIn(-l, l)
    return sqrt((u - k) * (u - k) + v * v)
}

/** One sparkle of [BgPicks.SPARKLES] ([look]; −1 = the picked particle shape) at ([x], [y]) from its middle, [tw] = how bright it is now. */
private fun BgStyles.sparkle(look: Int, x0: Float, y0: Float, d: Float, tw: Float): Float {
    // ([dotAt] does this itself)
    val x = if (look < 0) x0 else fitX(x0); val y = if (look < 0) y0 else fitY(y0)
    val ax = abs(x); val ay = abs(y); val k = 4f - 2f * d
    if (look == 0) return (exp(-ax * 30f - ay * k) + exp(-ay * 30f - ax * k)) * tw
    val r = (0.1f + 0.1f * d) * (0.5f + 0.5f * tw)
    fun full(dist: Float) = cl(0.5f + (r - dist) * 20f)
    return tw * when (look) {
        -1 -> full(dotAt(x, y, r))
        1 -> full((sqrt(ax) + sqrt(ay)).let { it * it } * 0.8f)
        2 -> {
            val u = abs(x + y) * 0.7071f; val w = abs(x - y) * 0.7071f
            exp(-ax * 30f - ay * k) + exp(-ay * 30f - ax * k) + 0.6f * (exp(-u * 40f - w * 2f * k) + exp(-w * 40f - u * 2f * k))
        }
        3 -> full(ax * 1.3f + ay)
        4 -> {
            // the table on top, the crown beside it, the pavilion running down to the point
            val q = y / r; val u = ax / r
            val body = if (q < -0.35f) u * 0.75f - (q + 0.35f) * 0.6f else u * 0.75f + (q + 0.35f) * 0.6f
            val edge = max(body, -q - 0.6f)
            val face = if (q < -0.35f) (if (u < 0.55f) 1f else 0.75f) else if (u < 0.4f * (1f - q)) 0.85f else 0.55f
            cl(0.5f + (0.75f - edge) * 20f * r) * face
        }
        else -> full(len(x, y))
    }
}

fun BgStyles.extraStyles() {
    cat = 20; kaleido()
    cat = 21; fluid()
    cat = 22; food()
    cat = 23; weather()
    cat = 24; crystals()
    cat = 25; comic()
    cat = 26; scifi()
    cat = 27; pastel()
    cat = 28; glitchArt()
    cat = 29; bold()
}

// ---- kaleidoscope & mandala ---------------------------------------------------------------------

private fun BgStyles.kaleido() {
    s("Mandala bloom", THREE, 0xFF240046, 0xFFE0AAFF, 0xFFFFD60A) { x, y, p, d, z ->
        val r = len(x, y); val n = 6 + (d * 6f).toInt()
        fr(r * 0.8f - p + (0.5f + 0.5f * cos(n * atan2(y, x))) * 0.25f)
    }
    s("Kaleido shards", CYCLE, 0xFFFF006E, 0xFF8338EC, 0xFF3A86FF) { x, y, p, d, z ->
        val r = len(x, y); val n = 6 + 2 * (d * 3f).toInt()
        val w = wedge(atan2(y, x) + T * p, n)
        val lx = r * cos(w); val ly = r * sin(w)
        fr(floor(lx * 1.5f) * 0.31f + floor(ly * 3f + lx) * 0.17f + p)
    }
    s("Rose window", THREE, 0xFF03045E, 0xFFE63946, 0xFFFFD166) { x, y, p, d, z ->
        val r = len(x, y); val n = 8 + (d * 8f).toInt()
        sn(r - p) * 0.6f + 0.4f * (0.5f + 0.5f * cos(n * atan2(y, x)))
    }
    s("Spinning lotus", GRAD, 0xFF3C096C, 0xFFFF6D00, 0xFFFFF3B0) { x, y, p, d, z ->
        val n = 5 + (d * 5f).toInt()
        fr(len(x, y) * 0.6f / (1f + 0.3f * cos(n * atan2(y, x) - n * T * p)) - p)
    }
    s("Star mandala", STEPS, 0xFF0B132B, 0xFF5BC0BE, 0xFFFFFFFF) { x, y, p, d, z ->
        val n = 5 + (d * 4f).toInt()
        val k = abs(fr((ang(x, y) + p) * n) - 0.5f) * 2f
        fr(len(x, y) * (0.6f + 0.4f * k) - p)
    }
    s("Kaleido dots", TWO, 0xFF1A1A2E, 0xFFF72585, XW) { x, y, p, d, z ->
        val r = len(x, y); val w = wedge(atan2(y, x), 8)
        dotIn(r * cos(w) * 2f - 2f * p, r * sin(w) * 2f, 0.2f + 0.15f * d)
    }
    s("Mirror tiles", GRAD, 0xFF2B2D42, 0xFF8D99AE, 0xFFEDF2F4) { x, y, p, d, z ->
        val fx = abs(fr(x * 0.5f) - 0.5f); val fy = abs(fr(y * 0.5f) - 0.5f)
        sn((fx + fy) * (2f + 3f * d) - p)
    }
    s("Hypno mandala", TWO, XB, XW, XW) { x, y, p, d, z ->
        val n = 6 + (d * 10f).toInt()
        sn(len(x, y) * 2f - 2f * p + 0.3f * cos(n * atan2(y, x)))
    }
    s("Flower of life", GLOW, 0xFF10002B, 0xFFC77DFF, 0xFFFFFFFF) { x, y, p, d, z ->
        var v = lineS(len(x, y) - 1f, 0.03f + 0.03f * d, ang(x, y) * 6f)
        for (k in 0 until 6) {
            val a = T * (k / 6f + p)
            v = max(v, lineS(len(x - cos(a), y - sin(a)) - 1f, 0.03f + 0.03f * d, ang(x - cos(a), y - sin(a)) * 6f))
        }
        v
    }
    s("Dharma wheel", TWO, 0xFF14213D, 0xFFFCA311, XW) { x, y, p, d, z ->
        val r = len(x, y); val n = 8 + 2 * (d * 4f).toInt()
        max(line(abs(sin(n * (atan2(y, x) - T * p) / 2f)) * r, 0.06f), lineC(r * 1.2f, 0.05f, ang(x, y) * 16f))
    }
    s("Snowflake kaleido", GLOW, 0xFF023E8A, 0xFF90E0EF, XW) { x, y, p, d, z ->
        val r = len(x, y); val w = wedge(atan2(y, x), 12)
        val lx = r * cos(w); val ly = r * sin(w)
        max(line(ly, 0.03f), line(abs(ly - 0.5f * abs(fr(lx * 1.5f - p) - 0.5f)), 0.03f + 0.04f * d))
    }
    s("Tunnel mandala", GLOW, 0xFF000000, 0xFF7209B7, 0xFF4CC9F0) { x, y, p, d, z ->
        val r = len(x, y); val n = 6 + (d * 6f).toInt()
        (fr(0.6f / (r + 0.08f) - p) * 0.7f + 0.3f * sn(n * ang(x, y))) * ss(0f, 0.5f, r)
    }
    s("Spirograph", GLOW, 0xFF001219, 0xFF0A9396, 0xFFE9D8A6) { x, y, p, d, z ->
        val r = len(x, y); val a = atan2(y, x); val n = 5 + (d * 6f).toInt()
        var v = 0f
        for (k in 0..2) v = max(v, lineS(r - (0.6f + k * 0.55f) * (1f + 0.3f * cos(n * a + T * p * (if (k == 1) -1 else 1))), 0.03f, a / T * 12f))
        v
    }
    s("Prism wedges", HUE, XW, XW, XW) { x, y, p, d, z ->
        val n = 6 + (d * 6f).toInt(); val seg = T / n
        fr(wedge(atan2(y, x), n) / seg + len(x, y) * 0.3f - p)
    }
    s("Folded waves", THREE, 0xFF001D3D, 0xFF003566, 0xFFFFC300) { x, y, p, d, z ->
        val r = len(x, y); val w = wedge(atan2(y, x) + T * p, 8)
        val lx = r * cos(w); val ly = r * sin(w)
        sn(ly * (2f + 2f * d) + 0.3f * sin(T * lx))
    }
    s("Kaleido checker", TWO, 0xFF0D1321, 0xFFF0EBD8, XW) { x, y, p, d, z ->
        val r = len(x, y); val w = wedge(atan2(y, x), 6 + 2 * (d * 3f).toInt())
        chkr(r * cos(w) * 2f - 2f * p, r * sin(w) * 2f)
    }
    s("Ornament rings", GRAD, 0xFF370617, 0xFFDC2F02, 0xFFFFBA08) { x, y, p, d, z ->
        val n = 8 + (d * 8f).toInt()
        lineC(len(x, y) * 1.5f - p, 0.12f, ang(x, y) * 12f) * (0.6f + 0.4f * cos(n * atan2(y, x)))
    }
    s("Mandala dot rings", TWO, 0xFF22223B, 0xFFF2E9E4, XW) { x, y, p, d, z ->
        val rr = len(x, y) * 1.5f; val k = floor(rr); val m = 6f * (k + 1f)
        val u = fr(ang(x, y) * m + if (k.toInt() % 2 == 0) p else -p) - 0.5f
        inside(dotAt(u * T * max(rr, 0.3f) / m, fr(rr) - 0.5f, 0.2f + 0.15f * d), 0.2f + 0.15f * d)
    }
    s("Pinwheel spin", TWO, 0xFFEF476F, 0xFFFFD166, XW) { x, y, p, d, z ->
        val n = 4 + (d * 8f).toInt()
        sn(ang(x, y) * n + len(x, y) * 0.3f - p)
    }
    s("Mandala glow", GLOW, 0xFF03071E, 0xFFE85D04, 0xFFFFE8D6) { x, y, p, d, z ->
        val n = 6 + (d * 6f).toInt()
        val shape = 0.8f + 0.25f * cos(n * atan2(y, x) + T * p)
        exp(-abs(fr(len(x, y) / shape * 0.8f - p) - 0.5f) * 8f)
    }
}

// ---- fluid & marble -----------------------------------------------------------------------------

private fun BgStyles.fluid() {
    s("Malachite", STEPS, 0xFF081C15, 0xFF1B4332, 0xFF74C69D) { x, y, p, d, z -> fr(vor(x * 0.5f, y * 0.5f, p, z, 0, 0.1f) * (3f + 3f * d) - p) }
    s("Flowing dye", GRAD, 0xFF5A189A, 0xFFFF6D00, 0xFFFFF3B0) { x, y, p, d, z ->
        sn(x * 0.3f + y * 0.2f + flow(x * 0.5f, y * 0.5f, p, 2f, 0f, z, 3) * (1.5f + 2f * d))
    }
    s("Ink in water", GLOW, 0xFFF1FAEE, 0xFF457B9D, 0xFF1D3557) { x, y, p, d, z ->
        val q = flow(x * 0.4f, y * 0.4f, p, 0f, -2f, z)
        ss(0.45f - 0.1f * d, 0.7f, fbm(x * 0.4f + q * 2f, y * 0.4f, z + 5, 3))
    }
    s("Oil slick", HUE, XW, XW, XW) { x, y, p, d, z -> fr(flow(x * 0.35f, y * 0.35f, p, 1f, 1f, z) * 3f * (0.5f + d) + p) }
    s("Blob contours", STEPS, 0xFF240046, 0xFFFF006E, 0xFFFFBE0B) { x, y, p, d, z -> fr(blobs(x, y, p, 5, 0.12f + 0.1f * d) * 0.25f) }
    s("Agate bands", STEPS, 0xFF6F1D1B, 0xFFBB9457, 0xFFFFE6A7) { x, y, p, d, z ->
        fr((len(x, y) * 0.5f + fbm(x * 0.5f, y * 0.5f, z, 3) * (1f + d)) * 2f - p)
    }
    s("Paint swirl", CYCLE, 0xFFEF476F, 0xFF06D6A0, 0xFF118AB2) { x, y, p, d, z ->
        val r = len(x, y)
        fr(atan2(y, x) / T + r * 0.4f + 0.3f * sin(T * (r * 0.3f - p)) + 0.3f * d * fbm(x, y, z, 3))
    }
    s("Wavy marble", THREE, 0xFF2D3142, 0xFFBFC0C0, 0xFFFFFFFF) { x, y, p, d, z ->
        fr(y * 0.3f + 0.6f * sin(T * (x * 0.25f + p)) + 0.4f * fbm(x, y, z, 3) * (1f + d))
    }
    s("Mercury", GRAD, 0xFF212529, 0xFFADB5BD, 0xFFF8F9FA) { x, y, p, d, z -> sn(flow(x * 0.6f, y * 0.6f, p, 1f, -1f, z) * (2f + 3f * d)) }
    s("Lily pads", THREE, 0xFF0B525B, 0xFF2D6A4F, 0xFF95D5B2) { x, y, p, d, z ->
        val bx = x * 0.6f - 3f * p; val by = y * 0.6f
        val ix = floor(bx).toInt(); val iy = floor(by).toInt(); val hh = h(Math.floorMod(ix, 3), iy, z)
        val lx = fr(bx) - 0.5f; val ly = fr(by) - 0.5f
        val a = atan2(ly, lx) - hh * T
        val notch = if (abs(xmd(a + 0.3f, T) - 0.3f) < 0.3f) 0f else 1f
        val pad = inside(len(lx, ly), 0.3f + 0.1f * d) * notch
        if (pad > 0.5f) 0.5f + 0.5f * pad * (0.8f + 0.2f * cos(9f * atan2(ly, lx))) else 0.3f * sn(len(fr(x) - 0.5f, fr(y) - 0.5f) * 3f - p)
    }
    s("Fluid bands", GRAD, 0xFF003049, 0xFFD62828, 0xFFFCBF49) { x, y, p, d, z ->
        sn(y * 0.8f + (0.3f + 0.4f * d) * sin(T * (x * 0.3f + 0.5f * sin(T * (y * 0.2f - p)) + p)))
    }
    s("Incense curls", GLOW, 0xFF0B090A, 0xFF6C757D, 0xFFF8F9FA) { x, y, p, d, z ->
        val c = floor(x * 0.5f).toInt(); val lx = fr(x * 0.5f) - 0.5f
        val sway = (0.1f + 0.2f * d) * sin(T * (y * 0.3f + p + h(c, 0, z))) * ss(2f, -2f, y)
        lineS(lx - sway, 0.015f + 0.02f * ss(2f, -2f, y), y) * ss(-4f, -1f, y)
    }
    s("Satin sheen", GRAD, 0xFF590D22, 0xFFC9184A, 0xFFFFCCD5) { x, y, p, d, z ->
        sn((x + y) * 0.4f + (0.2f + 0.3f * d) * sin(T * ((x - y) * 0.2f + p))).pow(3)
    }
    s("Melted rainbow", HUE, XW, XW, XW) { x, y, p, d, z -> fr(y * 0.25f + (0.3f + 0.5f * d) * flow(x * 0.4f, y * 0.4f, p, 0f, 2f, z)) }
    s("Combed marbling", CYCLE, 0xFF264653, 0xFFE9C46A, 0xFFE76F51) { x, y, p, d, z ->
        sn(y * 0.7f + 0.3f * sin(T * x * 0.8f) * (0.5f + d) + 0.5f * sin(T * (x * 0.15f - p)))
    }
    s("Coffee swirl", GRAD, 0xFF3E1F00, 0xFF8B5E34, 0xFFF3D5B5) { x, y, p, d, z ->
        sn(len(x, y) * 0.8f + atan2(y, x) / T * 2f - p + 0.3f * d * fbm(x, y, z, 3))
    }
    s("Soda fizz", GLOW, 0xFF6A040F, 0xFFD00000, 0xFFFFE5D9) { x, y, p, d, z ->
        val bx = x * 3f; val by = y * 3f + 6f * p
        val ix = floor(bx).toInt(); val iy = floor(by).toInt(); val hh = rowH(ix, iy, z, 6)
        if (hh > 0.3f + 0.5f * d) 0f else inside(dotAt(fr(bx) - 0.5f + 0.15f * sin(T * (by / 3f + hh)), fr(by) - 0.5f, 0.08f + 0.1f * hh), 0.08f + 0.1f * hh)
    }
    s("Honey flow", GRAD, 0xFF7F4F24, 0xFFE09F3E, 0xFFFFF3B0) { x, y, p, d, z ->
        sn(y * 0.5f - p + 0.3f * (1f + d) * fbm(x * 0.8f, y * 0.2f, z, 3))
    }
    s("Liquid chrome", STEPS, 0xFF0D1B2A, 0xFF778DA9, 0xFFE0E1DD) { x, y, p, d, z ->
        sn((y + 0.5f * sin(T * (x * 0.3f + p)) + (0.2f + 0.3f * d) * sin(T * (x * 0.7f - p))) * 1.5f)
    }
    s("Ferrofluid", GRAD, 0xFF000000, 0xFF343A40, 0xFFDEE2E6) { x, y, p, d, z ->
        val n = 10 + (d * 14f).toInt()
        val rr = 1.2f + (0.3f + 0.5f * d) * tri(ang(x, y) * n).pow(4) * (0.6f + 0.4f * sn(p))
        inside(len(x, y), rr) * (0.3f + 0.7f * exp(-len(x + 0.4f, y + 0.4f) * 1.2f))
    }
}

// ---- food & sweets ------------------------------------------------------------------------------

private fun BgStyles.food() {
    s("Spinning sprinkles", THREE, 0xFFFFF0F3, 0xFFFF4D6D, 0xFF4CC9F0) { x, y, p, d, z ->
        val bx = x * 1.5f; val by = y * 1.5f
        val ix = floor(bx).toInt(); val iy = floor(by).toInt()
        val a = h(ix, iy, z) * T + T * p * (if (h(ix, iy, z + 3) < 0.5f) 1 else -1)
        val c = capsD(fitX(fr(bx) - 0.5f), fitY(fr(by) - 0.5f), a, 0.18f + 0.1f * d)
        inside(shp(fitX(fr(bx) - 0.5f) * cos(a) + fitY(fr(by) - 0.5f) * sin(a), fitY(fr(by) - 0.5f) * cos(a) - fitX(fr(bx) - 0.5f) * sin(a), 0.2f + 0.1f * d, 0.07f, c), 0.07f) * (0.4f + 0.6f * h(ix, iy, z + 9))
    }
    s("Licorice swirls", TWO, 0xFF1B1B1B, 0xFFD00000, XW) { x, y, p, d, z ->
        val lx = fr(x * 0.7f) - 0.5f; val ly = fr(y * 0.7f) - 0.5f
        sn(ang(lx, ly) + len(lx, ly) * (3f + 3f * d) - p) * inside(len(lx, ly), 0.45f)
    }
    s("Syrup waffle", GRAD, 0xFF7F5539, 0xFFDDB892, 0xFFFFF3B0) { x, y, p, d, z ->
        val g = min(di(x * 1.5f), di(y * 1.5f))
        0.15f + 0.6f * ss(0.04f, 0.16f, 0.5f - g) + 0.25f * ss(0.6f, 0.9f, flow(x * 0.4f, y * 0.4f, p, 0f, 1f, z, 3)) * d
    }
    s("Pepperoni", THREE, 0xFFFFD166, 0xFFC1121F, 0xFF780000) { x, y, p, d, z ->
        val rx = x * cos(T * p) + y * sin(T * p); val ry = -x * sin(T * p) + y * cos(T * p)
        val ix = floor(rx * 0.7f).toInt(); val iy = floor(ry * 0.7f).toInt()
        val lx = fr(rx * 0.7f) - 0.5f - (h(ix, iy, z) - 0.5f) * 0.3f; val ly = fr(ry * 0.7f) - 0.5f - (h(ix, iy, z + 1) - 0.5f) * 0.3f
        val pep = inside(dotAt(lx, ly, 0.22f + 0.1f * d), 0.22f + 0.1f * d)
        pep * (0.55f + 0.45f * ss(0.6f, 0.7f, vn(rx * 6f, ry * 6f, z)))
    }
    s("Kiwi slices", THREE, 0xFF606C38, 0xFF9EF01A, 0xFF1B1B1B) { x, y, p, d, z ->
        val lx = (fr(x * 0.5f) - 0.5f) * 2f; val ly = (fr(y * 0.5f) - 0.5f) * 2f
        val r = len(lx, ly); val a = atan2(ly, lx) + T * p
        val seeds = inside(len(r - 0.45f, (xmd(a, T / 14f) - T / 28f) * r * 2f), 0.05f + 0.03f * d)
        if (r > 0.85f) 0f else if (seeds > 0.5f) 1f else if (r < 0.2f) 0.2f else 0.5f
    }
    s("Chocolate bar", GRAD, 0xFF2B1105, 0xFF6F3D1E, 0xFFC08552) { x, y, p, d, z ->
        val g = min(di(x * 1.2f), di(y * 0.8f))
        0.2f + 0.45f * ss(0.03f, 0.12f, g) + 0.35f * exp(-abs(fr((x + y) * 0.2f - p) - 0.5f) * (20f - 10f * d))
    }
    s("Cherries", THREE, 0xFFFFF0F3, 0xFF2D6A4F, 0xFFD00000) { x, y, p, d, z ->
        val ix = floor(x * 0.8f).toInt(); val iy = floor(y * 0.8f).toInt()
        val lx = fr(x * 0.8f) - 0.5f; val ly = fr(y * 0.8f) - 0.5f
        val sw = 0.05f * sin(T * (p + h(ix, iy, z)))
        val r = 0.12f + 0.06f * d
        val berry = max(inside(len(lx + 0.15f, ly - 0.15f), r), inside(len(lx - 0.15f, ly - 0.12f), r))
        val stem = max(line(segD(lx, ly, -0.15f, 0.15f - r, sw, -0.3f), 0.02f), line(segD(lx, ly, 0.15f, 0.12f - r, sw, -0.3f), 0.02f))
        if (berry > 0.5f) 1f else stem * 0.5f
    }
    s("Lollipop swirl", CYCLE, 0xFFFF0A54, 0xFFFFFFFF, 0xFF9D4EDD) { x, y, p, d, z -> fr(ang(x, y) * 3f + len(x, y) * (0.5f + 0.6f * d) - p) }
    s("Bubble tea", GLOW, 0xFFF5DEB3, 0xFF6F4518, 0xFF1C0F05) { x, y, p, d, z ->
        val bx = x * 1.5f; val by = y * 1.5f + 3f * p
        val ix = floor(bx).toInt(); val iy = floor(by).toInt()
        val hh = rowH(ix, iy, z, 3)
        val lx = fr(bx) - 0.5f + (hh - 0.5f) * 0.4f + 0.05f * sin(T * (p + hh)); val ly = fr(by) - 0.5f
        inside(dotAt(lx, ly, 0.15f + 0.12f * d), 0.15f + 0.12f * d)
    }
    s("Toast crumb", GRAD, 0xFF6F4518, 0xFFDDA15E, 0xFFFEFAE0) { x, y, p, d, z ->
        val o = vorAll(x * 2f, y * 2f, p, z, 0.05f)
        0.4f + 0.5f * ss(0.02f, 0.1f + 0.1f * d, o[1]) + 0.1f * o[2]
    }
    s("Strawberry seeds", TWO, 0xFFD00000, 0xFFFFE066, XW) { x, y, p, d, z ->
        val row = floor(y * 2f)
        val sx = x * 2f + 0.5f * Math.floorMod(row.toInt(), 2)
        inside(dotAt(fr(sx) - 0.5f, (fr(y * 2f) - 0.5f) * 0.7f, (0.06f + 0.05f * d) * (0.8f + 0.2f * sn(p + h(floor(sx).toInt(), row.toInt(), z)))), (0.06f + 0.05f * d) * (0.8f + 0.2f * sn(p + h(floor(sx).toInt(), row.toInt(), z))))
    }
    s("Choc chip dough", GRAD, 0xFF3D2314, 0xFFC68B59, 0xFFEBC999) { x, y, p, d, z ->
        val o = vorAll(x * 1.2f, y * 1.2f, p, z, 0.05f)
        if (o[2] < 0.25f + 0.2f * d && o[0] < 0.3f) 0.05f else 0.55f + 0.4f * fbm(x * 3f, y * 3f, z + 4, 3)
    }
    s("Gummy rings", CYCLE, 0xFFFF595E, 0xFFFFCA3A, 0xFF8AC926) { x, y, p, d, z ->
        val ix = floor(x).toInt(); val iy = floor(y).toInt()
        val ring = line(abs(dotD(x, y, 0.25f) - 0.25f), 0.07f + 0.05f * d)
        if (ring > 0.5f) fr(h(ix, iy, z) + p + 0.001f) else 0f
    }
    s("Frosting drips", TWO, 0xFFFFB3C6, 0xFF6F4E37, XW) { x, y, p, d, z ->
        val bx = x * 2f; val c = floor(bx).toInt(); val lx = fr(bx) - 0.5f
        val l0 = (0.3f + 0.7f * h(c, 5, z)) * (0.6f + 0.8f * d) * (0.7f + 0.3f * sn(p + h(c, 7, z)))
        val yy = fr(y * 0.3f) * 3.33f
        val edge = 0.3f + l0 * sqrt(max(0f, 1f - lx * lx * 5.8f))
        ss(edge - 0.05f, edge + 0.05f, yy)
    }
    s("Citrus slices", THREE, 0xFFFFF3B0, 0xFFFFB703, 0xFFFB8500) { x, y, p, d, z ->
        val lx = (fr(x * 0.4f) - 0.5f) * 2.5f; val ly = (fr(y * 0.4f) - 0.5f) * 2.5f
        val r = len(lx, ly); val n = 8 + (d * 6f).toInt()
        val seg = line(abs(sin(n * (atan2(ly, lx) - T * p) / 2f)) * r, 0.04f)
        if (r > 1.15f) 0f else if (r > 1f) 1f else max(0.5f, seg)
    }
    s("Macaron stack", STEPS, 0xFFFFC8DD, 0xFFBDE0FE, 0xFFFFFFFF) { x, y, p, d, z -> fr(y * (0.4f + 0.3f * d) - p + 0.03f * sin(T * x * 2f)) }
    s("Gelato scoops", STEPS, 0xFFFFAFCC, 0xFFCDB4DB, 0xFFA2D2FF) { x, y, p, d, z ->
        val sc = abs(fr(x * 1.5f) - 0.5f)
        fr(y * 0.7f - p + (0.2f + 0.3f * d) * sqrt(max(0f, 0.25f - sc * sc)))
    }
    s("Noodles", TWO, 0xFFE76F51, 0xFFF4E3B2, XW) { x, y, p, d, z ->
        lineC(y * 2f + 0.3f * sin(T * (x * 0.6f + p)) + 0.4f * fbm(x * 0.5f, y * 0.2f, z, 2), 0.12f + 0.08f * d, x * 2f)
    }
    s("Candy buttons", THREE, 0xFFFFFDF7, 0xFFFF70A6, 0xFF70D6FF) { x, y, p, d, z ->
        val ix = floor(x * 1.5f).toInt(); val iy = floor(y * 1.5f).toInt()
        val on = dotIn(x * 1.5f, y * 1.5f, (0.25f + 0.1f * d) * (0.85f + 0.15f * sn(p + h(ix, iy, z))))
        on * (if (Math.floorMod(ix + iy, 2) == 0) 0.5f else 1f)
    }
    s("Pie slices", THREE, 0xFF9C6644, 0xFFEDE0D4, 0xFFB5838D) { x, y, p, d, z ->
        val n = 6 + (d * 6f).toInt(); val r = len(x, y)
        val edge = line(abs(sin(n * (atan2(y, x) + T * p) / 2f)) * r, 0.05f)
        val crust = ss(2.3f, 2.4f, r)
        max(edge, crust) * 0.5f + if (r < 2.3f) 0.5f * ss(0.4f, 0.6f, fbm(x * 2f, y * 2f, z, 2)) else 0f
    }
}

// ---- weather & sky ------------------------------------------------------------------------------

private fun BgStyles.weather() {
    s("Rainfall", GLOW, 0xFF14213D, 0xFF4A6FA5, 0xFFE0E1DD) { x, y, p, d, z ->
        val bx = x * 3f; val c = floor(bx).toInt(); val off = h(c, 1, z)
        val u = fr(y * 0.4f - (2f + floor(off * 2f)) * p + off)
        exp(-abs(fr(bx) - 0.5f) * 25f) * ss(0.7f - 0.4f * d, 1f, u)
    }
    s("Snow swirl", GLOW, 0xFF1B263B, 0xFF415A77, XW) { x, y, p, d, z ->
        val rr = len(x, y) * 1.5f; val k = floor(rr); val m = 8f + 4f * k
        val u = ang(x, y) * m + p * m * (if (Math.floorMod(k.toInt(), 2) == 0) 1 else -1)
        val hh = h(Math.floorMod(floor(u).toInt(), m.toInt()), k.toInt(), z)
        inside(dotAt((fr(u) - 0.5f) * T * max(rr, 0.5f) / m, fr(rr) - 0.3f - 0.4f * hh, 0.05f + 0.06f * d), 0.05f + 0.06f * d)
    }
    s("Sun rays", GLOW, 0xFF4CC9F0, 0xFFFFD166, 0xFFFFFFFF) { x, y, p, d, z ->
        val r = len(x, y)
        exp(-r * 0.8f) + 0.5f * sn(ang(x, y) * (8f + floor(d * 8f)) + p) * exp(-r * 0.3f)
    }
    flat("Sky day cycle", GRAD, 0xFF0B132B, 0xFFFF7B00, 0xFF8ECAE6) { x, y, p, d, z -> sn(p - 0.25f) }
    s("Drifting clouds", TWO, 0xFF8ECAE6, 0xFFFFFFFF, XW) { x, y, p, d, z -> ss(0.5f - 0.15f * d, 0.6f, flow(x * 0.4f, y * 0.6f, p, 3f, 0f, z)) }
    s("Storm flashes", GLOW, 0xFF0D1B2A, 0xFF415A77, 0xFFFFFFFF) { x, y, p, d, z ->
        val fl = max(0f, sin(T * 3f * p)).pow(20) * (0.5f + 0.5f * d)
        flow(x * 0.4f, y * 0.5f, p, 2f, 0f, z, 3) * 0.6f + fl * 0.4f
    }
    s("Sunset streaks", STEPS, 0xFF3C096C, 0xFFFF6D00, 0xFFFFD166) { x, y, p, d, z ->
        0.5f + 0.25f * sin(T * y * 0.1f) + (0.2f + 0.2f * d) * (flow(x * 0.25f, y * 1.5f, p, 2f, 0f, z, 3) - 0.5f)
    }
    s("Shooting stars", GLOW, 0xFF03045E, 0xFF7B2CBF, 0xFFFFFFFF) { x, y, p, d, z ->
        val u = (x + y) * 0.707f; val v = (x - y) * 0.707f
        val row = floor(v * 0.8f).toInt(); val hh = h(row, 0, z)
        val head = fr(u * 0.15f - (1f + floor(hh * 2f)) * p + hh)
        exp(-abs(fr(v * 0.8f) - 0.5f) * 40f) * head.pow(12f - 8f * d)
    }
    s("Moon phases", TWO, 0xFF0B132B, 0xFFFFF3B0, XW) { x, y, p, d, z ->
        val cx = floor(x * 0.8f); val lx = (fitX(fr(x * 0.8f) - 0.5f)) * 1.25f; val ly = (fitY(fr(y * 0.8f) - 0.5f)) * 1.25f
        val ph = fr(cx * 0.125f + p)
        val moon = inside(shp(lx, ly, 0.35f + 0.1f * d, 0.35f + 0.1f * d, len(lx, ly)), 0.35f + 0.1f * d)
        val shadow = inside(len(lx - (ph * 2f - 1f) * 0.8f, ly), 0.36f + 0.1f * d)
        moon * (1f - shadow)
    }
    s("Fog banks", GRAD, 0xFF6C757D, 0xFFCED4DA, 0xFFF8F9FA) { x, y, p, d, z -> ss(0.3f, 0.7f + 0.2f * d, flow(x * 0.3f, y * 1.2f, p, 2f, 0f, z)) }
    s("Hailstorm", GLOW, 0xFF2B2D42, 0xFF8D99AE, XW) { x, y, p, d, z ->
        val u = x + y * 0.4f
        val bx = u * 2f; val by = y * 1.5f - 4f * p
        val ix = floor(bx).toInt(); val iy = floor(by).toInt()
        inside(dotAt(fr(bx) - 0.2f - 0.6f * rowH(ix, iy, z, 4), fr(by) - 0.5f, 0.06f + 0.06f * d), 0.06f + 0.06f * d)
    }
    s("Wind gusts", GLOW, 0xFF023047, 0xFF219EBC, XW) { x, y, p, d, z ->
        val row = floor(y * 1.5f).toInt()
        lineC(y * 1.5f + 0.2f * sin(T * x * 0.3f), 0.03f, x - 2f * p) * ss(0.45f - 0.3f * d, 0.6f, sn(x * 0.3f - 2f * p + h(row, 3, z)))
    }
    s("Tornado", GLOW, 0xFF588157, 0xFF6C757D, 0xFFDAD7CD) { x, y, p, d, z ->
        val wdt = 0.3f + (y + 3f).coerceAtLeast(0f) * (0.2f + 0.15f * d)
        ss(1f, 0.7f, abs(x) / wdt) * (0.5f + 0.5f * sn(y * 1.5f + x / wdt * 0.5f - 3f * p))
    }
    flat("Dawn fade", GRAD, 0xFF370617, 0xFFF48C06, 0xFFFFF3B0) { x, y, p, d, z -> tri(p) }
    s("Heat shimmer", GRAD, 0xFFFFBA08, 0xFFF48C06, 0xFFDC2F02) { x, y, p, d, z -> sn(y * 0.15f + (0.05f + 0.1f * d) * sin(T * (x * 2f + 3f * p))) }
    s("Drizzle ripples", GLOW, 0xFF003049, 0xFF669BBC, 0xFFFDF0D5) { x, y, p, d, z ->
        val ix = floor(x).toInt(); val iy = floor(y).toInt(); val hh = h(ix, iy, z)
        val u = fr(p + hh)
        line(abs(dotAt(fr(x) - 0.5f, fr(y) - 0.5f, u * 0.45f) - u * 0.45f), 0.02f + 0.02f * d) * (1f - u)
    }
    s("Snow squall", GLOW, 0xFF415A77, 0xFFE0E1DD, XW) { x, y, p, d, z ->
        val u = x * 0.8f + y * 0.6f; val v = -x * 0.6f + y * 0.8f
        val bx = u * 2f + 5f * p; val by = v * 2f
        val ix = floor(bx).toInt(); val iy = floor(by).toInt()
        val hh = h(Math.floorMod(ix, 5), iy, z)
        exp(-dotAt((fr(bx) - hh) * 0.5f, fr(by) - 0.5f, 0.1f) * (30f - 15f * d))
    }
    s("Cartoon clouds", TWO, 0xFF48CAE4, 0xFFFFFFFF, XW) { x, y, p, d, z ->
        val bx = x * 0.5f - p; val by = y * 0.6f
        val lx = (fr(bx) - 0.5f) * 2f; val ly = (fr(by) - 0.5f) * 1.7f
        val k = 0.8f + 0.4f * d
        max(inside(len(lx, ly - 0.05f), 0.3f * k), max(inside(len(lx - 0.3f * k, ly + 0.05f), 0.22f * k), inside(len(lx + 0.3f * k, ly + 0.05f), 0.22f * k)))
    }
    s("Glass droplets", GLOW, 0xFF1D3557, 0xFF457B9D, 0xFFF1FAEE) { x, y, p, d, z ->
        inside(vor(x * 1.2f, y * 1.2f, p, z, 0, 0.1f), 0.1f + 0.1f * d) * 0.8f + 0.2f * fbm(x, y, z, 2)
    }
    s("Rainbow arcs", STEPS, 0xFFFF595E, 0xFFFFCA3A, 0xFF1982C4) { x, y, p, d, z -> fr(len(x, y + 4f) * (0.3f + 0.3f * d) - p) }
}

// ---- crystals & gems ----------------------------------------------------------------------------

private fun BgStyles.crystals() {
    s("Gem facets", GRAD, 0xFF10002B, 0xFF7B2CBF, 0xFFE0AAFF) { x, y, p, d, z ->
        val o = vorAll(x, y, p, z, 0.15f)
        ss(0f, 0.06f + 0.06f * d, o[1]) * (0.3f + 0.7f * tri(o[2] + p))
    }
    s("Diamond rings", STEPS, 0xFF023E8A, 0xFF48CAE4, 0xFFCAF0F8) { x, y, p, d, z ->
        fr((abs(fr(x * 0.8f) - 0.5f) + abs(fr(y * 0.8f) - 0.5f)) * (1.5f + d) - p)
    }
    s("Prism bands", HUE, XW, XW, XW) { x, y, p, d, z -> fr(x * 0.3f + y * 0.1f + (0.2f + 0.3f * d) * tri(y * 0.5f) - p) }
    s("Amethyst geode", THREE, 0xFF240046, 0xFF9D4EDD, 0xFFF3E8FF) { x, y, p, d, z ->
        fr(len(x, y) * 0.6f + (0.3f + 0.4f * d) * fbm(x * 0.6f, y * 0.6f, z, 3) - p)
    }
    s("Ice crystals", GLOW, 0xFF001233, 0xFF33415C, 0xFFE0FBFC) { x, y, p, d, z ->
        val o = hexXY(x * 0.8f, y * 0.8f)
        val r = len(o[0], o[1]); val w = wedge(atan2(o[1], o[0]) + T * p, 12)
        val lx = r * cos(w); val ly = r * sin(w)
        val arm = line(ly, 0.02f + 0.02f * d) * ss(0.45f, 0.4f, r)
        val br = line(abs(ly - abs(lx - 0.25f) * 0.6f + 0.05f), 0.015f) * ss(0.35f, 0.3f, lx) * ss(0.15f, 0.2f, lx)
        max(arm, br)
    }
    s("Gem sparkles", GLOW, 0xFF0B090A, 0xFF4361EE, 0xFFFFFFFF) { x, y, p, d, z ->
        val set = sparksNow(); val amount = set?.get(0) ?: 1f; val look = if (shaped()) -1 else set?.get(1)?.toInt() ?: 0
        var v = 0f
        // one layer of cells per whole amount, of the last one only that share of its cells
        for (l in 0 until 4) {
            if (amount <= l) break
            val gx = x * 1.2f + l * 7.31f; val gy = y * 1.2f + l * 3.57f
            val ix = floor(gx).toInt(); val iy = floor(gy).toInt(); val hh = h(ix, iy, z + l * 11)
            if (amount < l + 1f && h(ix, iy, z + 5 + l * 11) >= amount - l) continue
            val lx = fr(gx) - 0.2f - 0.6f * hh; val ly = fr(gy) - 0.2f - 0.6f * h(ix, iy, z + 2 + l * 11)
            val tw = sn(p * (1f + floor(hh * 3f)) + hh).pow(3)
            v = max(v, sparkle(look, lx, ly, d, tw))
        }
        v
    }
    s("Triangle facets", GRAD, 0xFF003049, 0xFF669BBC, 0xFFFDF0D5) { x, y, p, d, z ->
        val k = 0.8f + 0.8f * d
        val u = x * k - y * k * 0.577f; val v = y * k * 1.155f
        val up = if (fr(u) + fr(v) > 1f) 1 else 0
        tri(h(floor(u).toInt() * 2 + up, floor(v).toInt(), z) + p)
    }
    s("Crystal lattice", GLOW, 0xFF0D1B2A, 0xFF1B998B, 0xFFE0FBFC) { x, y, p, d, z ->
        val o = hexXY(x, y)
        max(line(0.5f - hexM(x, y), 0.02f + 0.02f * d) * 0.6f, inside(dotAt(o[0], o[1], 0.08f), 0.08f) * sn(len(x, y) * 0.3f - p))
    }
    s("Quartz shards", TWO, 0xFFF8F9FA, 0xFFADB5BD, XW) { x, y, p, d, z ->
        val o = vorAll(x * 0.6f, y * 1.6f, p, z, 0.1f)
        1f - line(o[1], 0.03f + 0.03f * d) * 0.8f - 0.2f * o[2]
    }
    s("Ruby glow", GLOW, 0xFF370617, 0xFFD00000, 0xFFFFCCD5) { x, y, p, d, z ->
        val r = len(x, y); val w = wedge(atan2(y, x) + T * p, 8)
        exp(-r * (0.4f + 0.3f * d)) * (0.6f + 0.4f * sn(r * cos(w) * 2f)) + line(abs(r * sin(w)), 0.02f) * 0.3f
    }
    s("Emerald cut", STEPS, 0xFF081C15, 0xFF2D6A4F, 0xFF95D5B2) { x, y, p, d, z ->
        fr(max(max(abs(x) * 0.8f, abs(y)), (abs(x) * 0.8f + abs(y)) * 0.75f) * (0.6f + 0.6f * d) - p)
    }
    s("Opal fire", HUE, XW, XW, XW) { x, y, p, d, z -> fr(flow(x * 0.6f, y * 0.6f, p, 1f, 0f, z) * 2f + vn(x * 2f, y * 2f, z + 3) * (0.3f + 0.6f * d)) }
    s("Glitter dust", GLOW, 0xFF14213D, 0xFFE5E5E5, 0xFFFFD700) { x, y, p, d, z ->
        val c = cellH(x * 4f, y * 4f, z)
        ss(0.85f - 0.3f * d, 1f, c) * sn(p * (1f + floor(c * 3f)) + c * 7f)
    }
    s("Crystal cave", GRAD, 0xFF03071E, 0xFF6A040F, 0xFFFFBA08) { x, y, p, d, z -> 1f - vor(x * (0.8f + 0.6f * d), y * (0.8f + 0.6f * d), p, z, 0, 0.2f) }
    s("Brilliant cut", CYCLE, 0xFF4CC9F0, 0xFFF72585, 0xFFFFFFFF) { x, y, p, d, z ->
        val r = len(x, y); val w = wedge(atan2(y, x), 16)
        fr(r * cos(w) * (0.6f + 0.4f * d) + r * sin(w) * 1.6f - p)
    }
    s("Salt crystals", TWO, 0xFF495057, 0xFFF8F9FA, XW) { x, y, p, d, z ->
        val ix = floor(x * 1.2f).toInt(); val iy = floor(y * 1.2f).toInt(); val hh = h(ix, iy, z)
        val a = hh * T + T * p * (if (hh < 0.5f) 1 else -1)
        val lx = fitX(fr(x * 1.2f) - 0.5f); val ly = fitY(fr(y * 1.2f) - 0.5f)
        polyIn(lx * cos(a) - ly * sin(a), lx * sin(a) + ly * cos(a), 4, (0.15f + 0.15f * h(ix, iy, z + 4)) * (0.7f + 0.5f * d))
    }
    s("Prism stripes", THREE, 0xFF5E548E, 0xFFE0B1CB, 0xFFFFFFFF) { x, y, p, d, z -> fr(x * 0.5f + floor(y * (1f + d)) * 0.33f - p) }
    s("Sapphire veins", GLOW, 0xFF000814, 0xFF003566, 0xFF90E0EF) { x, y, p, d, z -> exp(-vor(x, y, p, z, 1, 0.25f) * (20f - 12f * d)) }
    s("Shattered glass", TWO, 0xFF212529, 0xFFE9ECEF, XW) { x, y, p, d, z ->
        val r = len(x, y)
        max(line(vor(x * 0.8f, y * 0.8f, p, z, 1, 0.05f), 0.02f + 0.02f * d), line(abs(sin(9f * atan2(y, x) / 2f)) * r, 0.02f) * ss(3f, 0.5f, r))
    }
    s("Pearls", GRAD, 0xFF6C757D, 0xFFE9ECEF, 0xFFFFFFFF) { x, y, p, d, z ->
        val lx = fr(x) - 0.5f; val ly = fr(y) - 0.5f; val r = len(lx, ly)
        val hl = exp(-len(lx + 0.12f * cos(T * p), ly + 0.12f * sin(T * p) + 0.05f) * (12f - 6f * d))
        inside(r, 0.4f) * (0.4f + 0.3f * (1f - r * 2f) + 0.4f * hl)
    }
}

// ---- comic & manga ------------------------------------------------------------------------------

private fun BgStyles.comic() {
    s("Ben-Day dots", TWO, 0xFFFFF3B0, 0xFFE63946, XW) { x, y, p, d, z ->
        dotIn((x + y) * 1.4f, (x - y) * 1.4f, (0.2f + 0.2f * d) * (0.85f + 0.15f * sn(p)))
    }
    s("Halftone ripple", TWO, XW, 0xFF14213D, XW) { x, y, p, d, z -> dotIn(x * 2f, y * 2f, 0.05f + (0.2f + 0.2f * d) * sn(len(x, y) * 0.3f - p)) }
    s("Focus lines", TWO, XW, XB, XW) { x, y, p, d, z ->
        val idx = floor(ang(x, y) * 120f).toInt()
        val k = h(idx, frameOf(p, 6), z)
        val start = 1f + k * (1.5f + 1.5f * d)
        ss(start, start + 0.6f, len(x, y)) * lineS(fr(ang(x, y) * 120f) - 0.5f, 0.25f + 0.2f * k, len(x, y))
    }
    s("Action lines", GLOW, 0xFF1D3557, 0xFFA8DADC, XW) { x, y, p, d, z ->
        val row = floor(y * 6f).toInt(); val hh = h(row, 2, z)
        val ly = fr(y * 6f) - 0.5f
        exp(-abs(ly) * 8f) * ss(0.6f - 0.4f * d, 1f, fr(x * 0.15f - (2f + floor(hh * 2f)) * p + hh))
    }
    s("Impact star", STEPS, 0xFFFFD60A, 0xFFFF5400, 0xFF9E0059) { x, y, p, d, z ->
        fr(len(x, y) * 0.5f / (1f + (0.2f + 0.3f * d) * tri(ang(x, y) * 16f)) - p)
    }
    s("Screentone lines", TWO, XW, 0xFF212529, XW) { x, y, p, d, z -> lineC((x + y) * 3f, (0.05f + 0.3f * d) * sn(y * 0.2f - p) + 0.02f, (x - y) * 3f) }
    s("Shoujo sparkles", GLOW, 0xFFFFC8DD, 0xFFFFAFCC, 0xFFFFFFFF) { x, y, p, d, z ->
        val ix = floor(x).toInt(); val iy = floor(y).toInt(); val hh = h(ix, iy, z)
        val lx = fr(x) - 0.2f - 0.6f * hh; val ly = fr(y) - 0.2f - 0.6f * h(ix, iy, z + 1)
        val tw = sn(p * (1f + floor(hh * 2f)) + hh)
        val star = (exp(-abs(lx) * 25f - abs(ly) * 5f) + exp(-abs(ly) * 25f - abs(lx) * 5f)) * tw
        max(star, line(abs(len(lx + 0.3f, ly + 0.2f) - 0.15f - 0.1f * d), 0.015f) * 0.6f)
    }
    s("Shoujo flowers", THREE, 0xFFFFE5EC, 0xFFFFB3C6, 0xFFFB6F92) { x, y, p, d, z ->
        val ix = floor(x * 0.8f).toInt(); val iy = floor(y * 0.8f).toInt()
        val lx = fr(x * 0.8f) - 0.5f; val ly = fr(y * 0.8f) - 0.5f
        val a = atan2(ly, lx) - T * p * (if (Math.floorMod(ix + iy, 2) == 0) 1 else -1)
        val r = len(lx, ly)
        val petal = inside(r, (0.25f + 0.1f * d) * (0.55f + 0.45f * abs(cos(2.5f * a))))
        petal * (0.55f + 0.45f * inside(r, 0.07f))
    }
    s("Comic panels", GRAD, 0xFF1B263B, 0xFF778DA9, 0xFFFFFFFF) { x, y, p, d, z ->
        val ix = floor(x * 0.5f).toInt(); val iy = floor(y * 0.7f).toInt()
        val gut = min(di(x * 0.5f), di(y * 0.7f)) < 0.03f + 0.04f * d
        if (gut) 1f else tri(h(ix, iy, z) + p) * 0.75f
    }
    s("Crosshatch shade", TWO, XW, 0xFF22223B, XW) { x, y, p, d, z ->
        val shade = flow(x * 0.3f, y * 0.3f, p, 1f, 0f, z, 3)
        val a = lineC((x + y) * 4f, 0.05f + 0.15f * d, (x - y) * 4f) * ss(0.4f, 0.5f, shade)
        val b = lineC((x - y) * 4f, 0.05f + 0.15f * d, (x + y) * 4f) * ss(0.55f, 0.65f, shade)
        max(a, b)
    }
    s("Shock zigzags", TWO, 0xFF240046, 0xFFFFD60A, XW) { x, y, p, d, z -> lineC(x * 1.5f + (0.2f + 0.3f * d) * tri(y * 2f - 2f * p), 0.06f, y) }
    s("Pow bursts", THREE, 0xFF00B4D8, 0xFFFFD60A, 0xFFFF006E) { x, y, p, d, z ->
        val ix = floor(x * 0.7f).toInt(); val iy = floor(y * 0.7f).toInt(); val hh = h(ix, iy, z)
        val lx = fitX(fr(x * 0.7f) - 0.5f); val ly = fitY(fr(y * 0.7f) - 0.5f)
        val sz = (0.3f + 0.1f * d) * (0.8f + 0.2f * sn(2f * p + hh))
        max(starIn(lx, ly, 10, 0.6f, sz) * 0.5f, starIn(lx, ly, 10, 0.6f, sz * 0.6f))
    }
    s("Gloom lines", TWO, XW, 0xFF3C096C, XW) { x, y, p, d, z ->
        val c = floor(x * 4f).toInt()
        val l0 = 1f + h(c, 0, z) * (2f + 2f * d) * (0.8f + 0.2f * sn(p + h(c, 1, z)))
        lineS(fr(x * 4f) - 0.5f, 0.12f, y * 2f) * ss(l0, l0 - 0.6f, y + 3f)
    }
    s("Dramatic spotlight", GLOW, XB, 0xFF5A189A, XW) { x, y, p, d, z ->
        val r = len(x, y)
        exp(-r * (0.5f + 0.5f * d)) + 0.3f * ss(0.6f, 0.8f, h(Math.floorMod(floor(ang(x, y) * 90f + 90f * p).toInt(), 90), 0, z)) * ss(1f, 3f, r)
    }
    s("Two-size dots", TWO, 0xFF06D6A0, 0xFF073B4C, XW) { x, y, p, d, z ->
        max(dotIn(x * 1.2f, y * 1.2f - p, 0.3f), dotIn(x * 1.2f + 0.5f, y * 1.2f + 0.5f + p, 0.1f + 0.1f * d))
    }
    s("Manga rain", GLOW, XW, 0xFF6C757D, 0xFF212529) { x, y, p, d, z ->
        val u = x * 0.3f + y
        lineC(x * 3f - y, 0.04f, y * 1.5f) * ss(0.6f - 0.4f * d, 0.9f, sn(u * 0.5f - 2f * p + h(floor(x * 3f - y).toInt(), 0, z)))
    }
    s("Inked waves", STEPS, 0xFF03045E, 0xFF0077B6, 0xFFFFFFFF) { x, y, p, d, z ->
        lineC(y * 1.2f + 0.35f * sin(T * (x * 0.5f + p)) + 0.15f * sin(T * (x * 1.5f - p)), 0.05f + 0.05f * d, x)
    }
    s("Halftone vignette", TWO, XW, XB, XW) { x, y, p, d, z ->
        dotIn(x * 2f, y * 2f, 0.45f * ss(1f - 0.8f * d, 4f, len(x, y)) * (0.9f + 0.1f * sn(p)))
    }
    s("Rush lines", TWO, 0xFFFFFFFF, 0xFF000000, XW) { x, y, p, d, z ->
        val k = h(Math.floorMod(floor(ang(x, y) * 90f + 90f * p).toInt(), 90), 0, z)
        ss(0.5f + 0.4f * d, 0.6f + 0.4f * d, k) * ss(0.8f, 1.5f, len(x, y))
    }
    s("Pop art split", TWO, 0xFFFFBE0B, 0xFFFB5607, XW) { x, y, p, d, z ->
        val side = sn((x - y) * 0.15f - p)
        if (side > 0.5f) dotIn(x * 2f, y * 2f, 0.2f + 0.15f * d) else lineC((x + y) * 2f, 0.12f + 0.1f * d, (x - y) * 2f)
    }
}

// ---- sci-fi & HUD -------------------------------------------------------------------------------

private fun BgStyles.scifi() {
    s("Phased array", GLOW, 0xFF001219, 0xFF005F73, 0xFF94D2BD) { x, y, p, d, z ->
        val a = T * p
        dotIn(x * 2f, y * 2f, 0.12f + 0.1f * d) * (0.2f + 0.8f * exp(-abs(fr((x * cos(a) + y * sin(a)) * 0.3f - 2f * p) - 0.5f) * 10f))
    }
    s("Hex shield", GLOW, 0xFF03071E, 0xFF0077B6, 0xFF90E0EF) { x, y, p, d, z ->
        exp(-abs(0.5f - hexM(x, y)) * (30f - 15f * d)) * (0.4f + 0.6f * sn(len(x, y) * 0.3f - p))
    }
    s("Circuit pulses", GLOW, 0xFF0B2027, 0xFF40798C, 0xFF70F8BA) { x, y, p, d, z ->
        val ix = floor(x * 1.5f).toInt(); val iy = floor(y * 1.5f).toInt()
        val lx = fr(x * 1.5f) - 0.5f; val ly = fr(y * 1.5f) - 0.5f
        val tr = if (h(ix, iy, z) < 0.5f) lineS(ly, 0.04f + 0.03f * d, lx) else lineS(lx, 0.04f + 0.03f * d, ly)
        val pad = inside(dotAt(lx, ly, 0.12f), 0.12f) * (if (h(ix, iy, z + 1) < 0.4f) 1f else 0f)
        max(tr, pad) * (0.4f + 0.6f * sn((x + y) * 0.3f - p).pow(4))
    }
    s("Holo globe", GLOW, 0xFF000814, 0xFF003566, 0xFF48CAE4) { x, y, p, d, z ->
        val rad = 2.2f; val r = len(x, y)
        if (r > rad) 0f else {
            val zz = sqrt(rad * rad - r * r)
            val lon = atan2(x, zz) / T * (12f + floor(d * 12f)) + 12f * p
            val lat = kotlin.math.asin((y / rad).coerceIn(-1f, 1f)) / T * 12f
            max(lineC(lon, 0.04f, lat), lineC(lat, 0.04f, lon)) * (0.4f + 0.6f * zz / rad) + line(abs(r - rad), 0.03f)
        }
    }
    s("Stargate ring", GLOW, 0xFF000814, 0xFF6C757D, 0xFF90E0EF) { x, y, p, d, z ->
        val r = len(x, y)
        val band = ss(0.3f, 0.25f, abs(r - 1.8f))
        val glyph = ss(0.5f, 0.6f, h(Math.floorMod(floor((ang(x, y) + p) * 39f).toInt(), 39), 0, z)) * ss(0.15f, 0.1f, abs(r - 1.8f))
        val pool = if (r < 1.5f) (0.3f + 0.3f * d) * sn(r * 2f - 2f * p) + 0.2f else 0f
        max(band * 0.5f + glyph * 0.5f, pool)
    }
    s("Holo scanlines", GRAD, 0xFF001219, 0xFF0A9396, 0xFF94D2BD) { x, y, p, d, z ->
        0.5f + 0.35f * sin(T * (y * (3f + 3f * d) - 4f * p)) + 0.15f * (cellH(x * 8f, y * 8f, z + frameOf(p, 8)) - 0.5f)
    }
    s("Targeting rings", GLOW, 0xFF0D0D0D, 0xFFD00000, 0xFFFFBA08) { x, y, p, d, z ->
        val r = len(x, y); var v = 0f
        for (k in 1..3) {
            val dash = ss(0.4f, 0.6f, sn(ang(x, y) * (4f * k) + (if (k % 2 == 0) p else -p) * k))
            v = max(v, lineS(r - k * (0.7f + 0.3f * d), 0.03f, ang(x, y) * 8f) * dash)
        }
        max(v, line(min(abs(x), abs(y)), 0.015f) * ss(3.5f, 0.5f, r) * 0.6f)
    }
    s("Station windows", TWO, 0xFF0B132B, 0xFFFFD166, XW) { x, y, p, d, z ->
        val bx = x * 2f - 4f * p; val by = y * 3f
        val ix = floor(bx).toInt(); val iy = floor(by).toInt()
        val flick = if (h(Math.floorMod(ix, 4), iy, z + 9) < 0.15f) frameOf(p, 4) else 0
        val on = h(Math.floorMod(ix, 4), iy, z + flick * 7) < 0.4f + 0.4f * d
        if (on) inside(boxD(fr(bx) - 0.5f, fr(by) - 0.5f, 0.3f, 0.25f, 0.05f), 0f) else 0f
    }
    s("Laser floor", GLOW, 0xFF10002B, 0xFFFF006E, 0xFFFFD6FF) { x, y, p, d, z ->
        if (y < 0.05f) exp(y * 1.5f) * 0.3f else {
            val dep = 1f / y
            max(lineC(x * dep * 0.5f, 0.04f, dep * (0.5f + 0.5f * d) + p), lineC(dep * (0.5f + 0.5f * d) + p, 0.04f, x * dep * 0.5f)) * ss(0f, 0.8f, y)
        }
    }
    s("Tesla arcs", GLOW, 0xFF03045E, 0xFF7209B7, 0xFFFFFFFF) { x, y, p, d, z ->
        val row = floor(y * 0.8f).toInt(); val ly = fr(y * 0.8f) - 0.5f
        val f = frameOf(p, 12)
        val jag = (vn(x * 3f, row * 7f + f * 13f, z) - 0.5f) * (0.3f + 0.4f * d) + (vn(x * 9f, row * 5f + f * 11f, z + 1) - 0.5f) * 0.1f
        exp(-abs(ly - jag) * 40f) * (if (h(row, f, z + 3) < 0.6f) 1f else 0.15f)
    }
    s("Ring rush", GLOW, 0xFF000000, 0xFF7209B7, 0xFFF72585) { x, y, p, d, z ->
        val r = len(x, y) + 0.05f
        exp(-abs(fr(kotlin.math.ln(r) * (1.5f + 1.5f * d) - p) - 0.5f) * 12f) * ss(0.05f, 0.6f, r) * (0.6f + 0.4f * sn(ang(x, y) * 12f))
    }
    s("Tractor beam", GLOW, 0xFF001233, 0xFF5390D9, 0xFFE0FBFC) { x, y, p, d, z ->
        val wdt = 0.6f + (y + 3f).coerceAtLeast(0f) * (0.1f + 0.15f * d)
        ss(1f, 0.85f, abs(x) / wdt) * (0.4f + 0.6f * sn(y * 1.5f + 2f * p).pow(3))
    }
    s("Wire terrain", GLOW, 0xFF0B0C10, 0xFF1F2833, 0xFF66FCF1) { x, y, p, d, z ->
        max(lineC(y * 1.5f + (0.2f + 0.3f * d) * sin(T * (x * 0.3f + p)) * sin(T * y * 0.2f), 0.03f, x * 1.5f), lineC(x * 1.5f, 0.02f, y * 1.5f) * 0.6f)
    }
    s("Light pillars", GLOW, 0xFF03071E, 0xFF3A0CA3, 0xFFF0F3FF) { x, y, p, d, z ->
        val c = floor(x * 0.8f).toInt(); val hh = h(c, 0, z)
        exp(-abs(fr(x * 0.8f) - 0.5f) * (12f - 6f * d)) * sn(p * (1f + floor(hh * 3f)) + hh) * (0.6f + 0.4f * sn(y * 0.3f - p))
    }
    s("Portal swirl", CYCLE, 0xFF3A0CA3, 0xFF4CC9F0, 0xFFF72585) { x, y, p, d, z ->
        fr(ang(x, y) * 2f + (0.3f + 0.4f * d) / (len(x, y) + 0.2f) - p)
    }
    s("Force field", GLOW, 0xFF001845, 0xFF0466C8, 0xFF97D8FF) { x, y, p, d, z ->
        val wv = 0.15f * (0.5f + d) * sin(T * (len(x, y) * 0.4f - p))
        exp(-abs(0.5f - hexM(x + wv, y + wv)) * 20f)
    }
    s("Binary blocks", TWO, 0xFF0B132B, 0xFF5BC0BE, XW) { x, y, p, d, z ->
        val c = h(floor(x * 3f).toInt(), floor(y * 3f).toInt() + frameOf(p, 8) * 977, z)
        ss(0.6f - 0.3f * d, 0.62f - 0.3f * d, c) * line(max(abs(fr(x * 3f) - 0.5f), abs(fr(y * 3f) - 0.5f)), 0.38f)
    }
    s("HUD brackets", GLOW, 0xFF001219, 0xFF0A9396, 0xFFE9D8A6) { x, y, p, d, z ->
        val ix = floor(x * 0.7f).toInt(); val iy = floor(y * 0.7f).toInt()
        val lx = abs(fr(x * 0.7f) - 0.5f); val ly = abs(fr(y * 0.7f) - 0.5f)
        val br = (line(abs(lx - 0.35f), 0.02f) * ss(0.2f, 0.22f, ly) + line(abs(ly - 0.35f), 0.02f) * ss(0.2f, 0.22f, lx)) * ss(0.37f, 0.36f, max(lx, ly))
        br * (0.4f + 0.6f * ss(0.4f, 0.6f, sn(2f * p + h(ix, iy, z)) * (0.5f + d)))
    }
    s("Plasma orb", GLOW, 0xFF10002B, 0xFF9D4EDD, 0xFFFFFFFF) { x, y, p, d, z ->
        val r = len(x, y)
        exp(-r * 0.7f) + 0.3f * sn(ang(x, y) * (6f + floor(d * 6f)) + r - 2f * p) * exp(-r * 0.5f)
    }
    s("Signal waves", GLOW, 0xFF000000, 0xFF06D6A0, 0xFFFFFFFF) { x, y, p, d, z ->
        val row = floor(y * 0.5f)
        lineS(fr(y * 0.5f) - 0.5f - (0.15f + 0.15f * d) * sin(T * (x * 0.4f + row * 0.3f - p)), 0.02f, x)
    }
}

// ---- soft & pastel ------------------------------------------------------------------------------

private fun BgStyles.pastel() {
    s("Hex bokeh", GLOW, 0xFF2B2D42, 0xFFFFAFCC, 0xFFFFFFFF) { x, y, p, d, z ->
        var v = 0f
        for (l in 0..1) {
            val k = 0.5f + l * 0.4f
            val bx = x * k - 3f * (1 + l) * p; val by = y * k
            val ix = Math.floorMod(floor(bx).toInt(), 3); val iy = floor(by).toInt(); val hh = h(ix, iy, z + l * 11)
            v += polyIn(fitX(fr(bx) - 0.3f - 0.4f * hh), fitY(fr(by) - 0.3f - 0.4f * h(ix, iy, z + l * 11 + 1)), 6, 0.15f + 0.08f * d) * (0.3f + 0.4f * hh)
        }
        v
    }
    s("Pastel blobs", THREE, 0xFFFDE2E4, 0xFFC5DEDD, 0xFFDBE7E4) { x, y, p, d, z -> cl((blobs(x, y, p, 4, 0.2f + 0.1f * d) - 0.5f) * 0.6f) }
    s("Pastel marble", GRAD, 0xFFFFC8DD, 0xFFCDB4DB, 0xFFBDE0FE) { x, y, p, d, z -> sn(x * 0.3f + (1.5f + 2f * d) * flow(x * 0.4f, y * 0.4f, p, 1f, 1f, z)) }
    s("Gentle waves", GRAD, 0xFFA2D2FF, 0xFFCDB4DB, 0xFFFFC8DD) { x, y, p, d, z -> sn(y * 0.4f + (0.1f + 0.2f * d) * sin(T * (x * 0.3f + p))) }
    s("Watercolor wash", GRAD, 0xFFFAEDCD, 0xFFE9EDC9, 0xFFCCD5AE) { x, y, p, d, z ->
        val f = flow(x * 0.4f, y * 0.4f, p, 1f, 0f, z)
        f * 0.8f + 0.2f * ss(0.48f, 0.5f + 0.1f * d, f)
    }
    s("Soft polka", TWO, 0xFFFFF1E6, 0xFFF4ACB7, XW) { x, y, p, d, z -> dotIn(x + p, y, 0.2f + 0.15f * d) }
    s("Pastel plaid", THREE, 0xFFFFE5EC, 0xFFFFC2D1, 0xFFA2D2FF) { x, y, p, d, z ->
        (sn(x * 0.5f - p) + sn(y * 0.5f)) * 0.4f + max(lineC(x * 2f, 0.02f + 0.03f * d, y * 2f), lineC(y * 2f, 0.02f + 0.03f * d, x * 2f)) * 0.2f
    }
    s("Ombre drift", GRAD, 0xFFFFCDB2, 0xFFE5989B, 0xFF6D6875) { x, y, p, d, z -> sn(y * (0.1f + 0.15f * d) - p) }
    s("Dreamy swirl", GRAD, 0xFFE2ECE9, 0xFFFEC5BB, 0xFFD8E2DC) { x, y, p, d, z -> tri(ang(x, y) + len(x, y) * (0.1f + 0.2f * d) - p) }
    s("Heartbeat grid", GRAD, 0xFFFFF0F3, 0xFFFFB3C1, 0xFFFF758F) { x, y, p, d, z ->
        val ix = floor(x).toInt(); val iy = floor(y).toInt()
        val beat = sn(p - (ix + iy) * (0.05f + 0.1f * d))
        heartIn(fitX(fr(x) - 0.5f), fitY(fr(y) - 0.5f), 0.2f + 0.12f * beat) * (0.5f + 0.5f * beat)
    }
    s("Soft stars", GLOW, 0xFFCDB4DB, 0xFFFFC8DD, 0xFFFFFFFF) { x, y, p, d, z ->
        val ix = floor(x).toInt(); val iy = floor(y).toInt(); val hh = h(ix, iy, z)
        starIn(fitX(fr(x) - 0.5f), fitY(fr(y) - 0.5f), 5, 0.45f, (0.2f + 0.1f * d) * (0.7f + 0.3f * sn(p + hh))) * (0.5f + 0.5f * hh)
    }
    s("Bubble float", GLOW, 0xFFE0FBFC, 0xFFC2DFE3, 0xFF9DB4C0) { x, y, p, d, z ->
        val bx = x; val by = y + 2f * p
        val ix = floor(bx).toInt(); val iy = floor(by).toInt(); val hh = rowH(ix, iy, z, 2)
        val r = dotAt(fr(bx) - 0.5f + 0.1f * sin(T * (by * 0.5f + hh)), fr(by) - 0.5f, (0.15f + 0.2f * hh) * (0.7f + 0.5f * d))
        line(abs(r - (0.15f + 0.2f * hh) * (0.7f + 0.5f * d)), 0.02f) + 0.3f * inside(r, 0.05f)
    }
    s("Marshmallow tiles", GRAD, 0xFFFFFFFF, 0xFFFFD6E0, 0xFFC1E1C1) { x, y, p, d, z ->
        val ix = floor(x).toInt(); val iy = floor(y).toInt()
        inside(shp(fitX(fr(x) - 0.5f), fitY(fr(y) - 0.5f), 0.36f, 0f, boxD(fitX(fr(x) - 0.5f), fitY(fr(y) - 0.5f), 0.38f, 0.38f, 0.1f + 0.15f * d)), 0f) * (0.4f + 0.6f * tri(h(ix, iy, z) + p))
    }
    s("Pastel rainbow", CYCLE, 0xFFFFADAD, 0xFFFDFFB6, 0xFFA0C4FF) { x, y, p, d, z -> fr(y * 0.3f + (0.05f + 0.15f * d) * sin(T * (x * 0.3f + p))) }
    flat("Soft sunrise", GRAD, 0xFFFFE5D9, 0xFFFFCAD4, 0xFFF4ACB7) { x, y, p, d, z -> tri(p) }
    s("Cloud pillows", TWO, 0xFFE2ECE9, 0xFFFFFFFF, XW) { x, y, p, d, z ->
        val sc = fr(x) - 0.5f
        sn(y * 0.5f - (0.4f + 0.6f * d) * sqrt(max(0f, 0.25f - sc * sc)) - p)
    }
    s("Pastel argyle", THREE, 0xFFE8E8E4, 0xFFD8E2DC, 0xFFFFE5D9) { x, y, p, d, z ->
        val u = (x + y) * 0.7f; val v = (x - y) * 0.7f - 2f * p
        chkd(u, v) * 0.5f + max(lineC((x + y) * 0.7f, 0.02f + 0.03f * d, (x - y) * 0.7f), lineC((x - y) * 0.7f, 0.02f + 0.03f * d, (x + y) * 0.7f)) * 0.5f
    }
    s("Falling petals", TWO, 0xFFFFF0F3, 0xFFFFB3C6, XW) { x, y, p, d, z ->
        val bx = x * 1.2f; val by = y * 1.2f - 3f * p
        val ix = floor(bx).toInt(); val iy = floor(by).toInt(); val hh = rowH(ix, iy, z, 3)
        val a = hh * T + T * p * (if (hh < 0.5f) 1 else -1)
        val lx = fitX(fr(bx) - 0.5f); val ly = fitY(fr(by) - 0.5f)
        val u = lx * cos(a) + ly * sin(a); val v = -lx * sin(a) + ly * cos(a)
        inside(shp(u, v, 0.18f + 0.08f * d, 0.15f + 0.08f * d, len(u, v * 2f)), 0.15f + 0.08f * d)
    }
    s("Soft halos", GRAD, 0xFFFFF1E6, 0xFFFDE2E4, 0xFFFAD2E1) { x, y, p, d, z -> sn(len(x, y) * (0.3f + 0.4f * d) - p) * exp(-len(x, y) * 0.15f) }
    s("Lavender haze", GLOW, 0xFFE2CFEA, 0xFFA06CD5, 0xFFF3E8FF) { x, y, p, d, z -> flow(x * (0.3f + 0.3f * d), y * 0.3f, p, 1f, -1f, z, 3) }
}

// ---- glitch & noise art -------------------------------------------------------------------------

private fun BgStyles.glitchArt() {
    s("Static roll", GRAD, XB, 0xFF6C757D, XW) { x, y, p, d, z ->
        cellH(x * (10f + 20f * d), y * (10f + 20f * d), z + frameOf(p, 12) * 131) * (0.4f + 0.6f * exp(-abs(fr(y * 0.15f - p) - 0.5f) * 8f))
    }
    s("Signal lost", HUE, XW, XW, XW) { x, y, p, d, z ->
        val f = frameOf(p, 10)
        val sh = if (h(floor(y * 4f).toInt(), f, z) > 0.9f - 0.2f * d) 0.5f else 0f
        floor(x * 0.7f + sh) * 0.143f
    }
    s("Corrupt blocks", CYCLE, 0xFFFF006E, 0xFF00F5D4, 0xFF0B090A) { x, y, p, d, z ->
        val f = frameOf(p, 8)
        val k = if (h(floor(x * 0.5f).toInt(), floor(y * 2f).toInt(), z + f) > 0.6f) 4f else 1f
        h(floor(x * k).toInt(), floor(y * k).toInt(), z + f * 3 + (d * 10f).toInt())
    }
    s("Scan tear", GRAD, 0xFF14213D, 0xFFFCA311, 0xFFE5E5E5) { x, y, p, d, z ->
        val row = floor(y * 3f).toInt()
        val off = (h(row, frameOf(p, 8), z) - 0.5f) * (0.5f + 2f * d)
        sn(x * 0.4f + off - p)
    }
    s("CRT roll", GRAD, 0xFF001219, 0xFF005F73, 0xFFE9D8A6) { x, y, p, d, z ->
        0.3f + 0.2f * sin(T * y * 4f) + 0.5f * exp(-abs(fr(y * (0.1f + 0.1f * d) - p) - 0.5f) * 10f)
    }
    s("Moiré dots", TWO, XW, XB, XW) { x, y, p, d, z ->
        val a = (0.05f + 0.1f * d) * sin(T * p)
        val u = x * cos(a) - y * sin(a); val v = x * sin(a) + y * cos(a)
        val m1 = dotIn(x * 2f, y * 2f, 0.25f); val m2 = dotIn(u * 2f, v * 2f, 0.25f)
        abs(m1 - m2)
    }
    s("Datamosh smear", CYCLE, 0xFF3A0CA3, 0xFFF72585, 0xFF4CC9F0) { x, y, p, d, z ->
        flow(floor(x * (2f + 4f * d)) / (2f + 4f * d) * 3f, y * 0.5f, p, 0f, 2f, z) * 1.5f
    }
    s("Bitcrush", STEPS, 0xFF2B2D42, 0xFFEF233C, 0xFFEDF2F4) { x, y, p, d, z ->
        val q = 0.4f + 1.2f * d
        sn(floor(x * q) / q * 0.3f + floor(y * q) / q * 0.2f - p)
    }
    s("VHS tracking", GRAD, 0xFF003049, 0xFFD62828, 0xFFF77F00) { x, y, p, d, z ->
        val band = exp(-abs(fr(y * 0.1f - p) - 0.5f) * 12f)
        val xx = x + band * (0.5f + d) * (cellH(y * 20f, 0f, z + frameOf(p, 10)) - 0.5f)
        sn(xx * 0.3f) * (1f - band * 0.5f) + band * 0.5f * cellH(x * 15f, y * 15f, z + frameOf(p, 10))
    }
    s("Glitch stripes", HUE, XW, XW, XW) { x, y, p, d, z ->
        val row = floor(y * (2f + 4f * d)).toInt()
        fr(x * 0.05f + h(row, frameOf(p, 6), z) * 0.6f + p)
    }
    s("Sand noise", GLOW, 0xFF3D2C2E, 0xFFB08968, 0xFFEDE0D4) { x, y, p, d, z -> flow(x * (3f + 3f * d), y * (3f + 3f * d), p, 6f, 0f, z, 2) }
    s("Error windows", TWO, 0xFF000080, 0xFFC0C0C0, XW) { x, y, p, d, z ->
        val bx = x * 0.6f + p; val by = y * 0.6f + p
        val ix = floor(bx).toInt(); val iy = floor(by).toInt()
        val dg = ix - iy; val pr = Math.floorMod(ix + iy, 2)
        val hw = 0.25f + 0.2f * h(dg, pr, z); val hh = 0.15f + 0.15f * h(dg, pr, z + 1)
        val win = inside(boxD(fr(bx) - 0.5f, fr(by) - 0.5f, hw, hh, 0.01f), 0f)
        win * (if (h(dg, pr, z + 2) < 0.4f + 0.5f * d) 1f else 0f)
    }
    s("Chroma noise", THREE, 0xFFFF0054, 0xFF00F5D4, 0xFF390099) { x, y, p, d, z -> vn(x * (4f + 8f * d), y * (4f + 8f * d), z + frameOf(p, 8) * 17) }
    s("Ordered dither", TWO, 0xFF081C15, 0xFF95D5B2, XW) { x, y, p, d, z ->
        val ix = Math.floorMod(floor(x * 8f).toInt(), 4); val iy = Math.floorMod(floor(y * 8f).toInt(), 4)
        val bayer = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)[iy * 4 + ix] / 16f
        if (sn(y * (0.1f + 0.2f * d) - p) > bayer + 0.03f) 1f else 0f
    }
    s("Pixel sort", GRAD, 0xFF240046, 0xFFFF6D00, 0xFFFFF3B0) { x, y, p, d, z ->
        flow(floor(x * 6f) / 6f * 3f, y * (0.05f + 0.15f * d), p, 0f, 1f, z, 2)
    }
    s("Broken screen", TWO, 0xFF0B090A, 0xFFF5F3F4, XW) { x, y, p, d, z ->
        val e = vor(x * 0.7f, y * 0.7f, 0f, z, 1, 0f)
        line(e, 0.02f + 0.02f * d) * (0.6f + 0.4f * sn(3f * p + vor(x * 0.7f, y * 0.7f, 0f, z, 2, 0f)))
    }
    s("Line noise", GLOW, 0xFF000000, 0xFF495057, 0xFFFFFFFF) { x, y, p, d, z ->
        h(floor(y * (8f + 16f * d)).toInt(), frameOf(p, 16), z) * ss(0.3f, 0.6f, h(floor(x * 2f).toInt(), floor(y * 8f).toInt(), z + frameOf(p, 16)))
    }
    s("Glitch checker", TWO, 0xFF14213D, 0xFFFCA311, XW) { x, y, p, d, z ->
        val row = floor(y).toInt()
        val off = if (h(row, frameOf(p, 8), z) > 0.7f - 0.4f * d) 0.5f else 0f
        chkr(x + off, y)
    }
    s("Beat pattern", GRAD, 0xFF03045E, 0xFF00B4D8, 0xFFCAF0F8) { x, y, p, d, z ->
        val k = 0.6f + 0.8f * d
        0.5f + 0.25f * sin(T * (x * k - p)) + 0.25f * sin(T * (x * k * 1.125f + y * 0.1f + p))
    }
    s("Corrupt gradient", GRAD, 0xFF390099, 0xFFFF0054, 0xFFFFBD00) { x, y, p, d, z ->
        val blk = h(floor(x * 0.7f).toInt(), floor(y * 2f).toInt(), z + frameOf(p, 6))
        tri(x * 0.1f + y * 0.05f + (if (blk > 0.75f) blk * (0.2f + 0.5f * d) else 0f) + p)
    }
}

// ---- bold & graphic -----------------------------------------------------------------------------

private fun BgStyles.bold() {
    s("Bauhaus quarters", STEPS, 0xFF1D3557, 0xFFE63946, 0xFFF1FAEE) { x, y, p, d, z ->
        val ix = floor(x * 0.8f).toInt(); val iy = floor(y * 0.8f).toInt()
        val lx = fr(x * 0.8f); val ly = fr(y * 0.8f)
        val q = (h(ix, iy, z) * 4f).toInt()
        val cx = if (q == 1 || q == 2) 1f else 0f; val cy = if (q >= 2) 1f else 0f
        inside(len(lx - cx, ly - cy), 0.7f + 0.3f * d) * (0.5f + 0.5f * tri(h(ix, iy, z + 3) + p))
    }
    s("Memphis mix", THREE, 0xFFFFF8E7, 0xFFFF5D8F, 0xFF00B4D8) { x, y, p, d, z ->
        val ix = floor(x * 0.8f).toInt(); val iy = floor(y * 0.8f).toInt(); val hh = h(ix, iy, z)
        val a = hh * T + T * p * (if (hh < 0.5f) 1 else -1)
        val lx = fitX(fr(x * 0.8f) - 0.5f); val ly = fitY(fr(y * 0.8f) - 0.5f)
        val u = lx * cos(a) + ly * sin(a); val v = -lx * sin(a) + ly * cos(a)
        val w = 0.03f + 0.02f * d
        val shape = when ((h(ix, iy, z + 1) * 3f).toInt()) {
            0 -> line(abs(shp(u, v, 0.18f, 0.18f, len(u, v)) - 0.18f), w)
            1 -> polyIn(u, v, 3, 0.16f) * (1f - polyIn(u, v, 3, 0.16f - w * 1.5f))
            else -> line(abs(v - 0.08f * sin(T * u * 3f)), w) * ss(0.3f, 0.26f, abs(u))
        }
        shape * (if (h(ix, iy, z + 2) < 0.5f) 0.5f else 1f)
    }
    s("Bold diagonals", TWO, 0xFF000000, 0xFFFFD60A, XW) { x, y, p, d, z -> sn((x - y) * (0.2f + 0.3f * d) - p) }
    s("Mondrian", STEPS, 0xFF000000, 0xFFFFFFFF, 0xFFD00000) { x, y, p, d, z ->
        val bx = x * 0.35f; val by = y * 0.35f
        val ix = floor(bx).toInt(); val iy = floor(by).toInt()
        val sx = 0.3f + 0.4f * h(ix, iy, z); val sy = 0.3f + 0.4f * h(ix, iy, z + 1)
        val lx = fr(bx); val ly = fr(by)
        val ln = min(min(lx, 1f - lx), min(ly, 1f - ly)) < 0.02f || abs(lx - sx) < 0.02f || abs(ly - sy) < 0.02f
        if (ln) 0f else {
            val q = (if (lx < sx) 0 else 1) + (if (ly < sy) 0 else 2)
            val c = h(ix * 4 + q, iy, z + 5)
            if (c < 0.25f + 0.2f * d) 0.4f + 0.6f * tri(c * 4f + p) else 0.5f
        }
    }
    s("Pop targets", CYCLE, 0xFFFF006E, 0xFFFFBE0B, 0xFF3A86FF) { x, y, p, d, z ->
        val ix = floor(x * 0.6f).toInt(); val iy = floor(y * 0.6f).toInt()
        fr(dotD(x * 0.6f, y * 0.6f, 0.2f) * (2f + 3f * d) + h(ix, iy, z) - p)
    }
    s("Turning split", TWO, 0xFF3A0CA3, 0xFFF72585, XW) { x, y, p, d, z ->
        sn((x * cos(T * p) + y * sin(T * p)) * (0.15f + 0.3f * d))
    }
    s("Concentric hexagons", STEPS, 0xFF264653, 0xFF2A9D8F, 0xFFE9C46A) { x, y, p, d, z ->
        fr(max(abs(x) * 0.866f + abs(y) * 0.5f, abs(y)) * (0.3f + 0.5f * d) - p)
    }
    s("Spinning crosses", TWO, 0xFFD62828, 0xFFFFFFFF, XW) { x, y, p, d, z ->
        val ix = floor(x * 0.8f).toInt(); val iy = floor(y * 0.8f).toInt()
        val a = T * p * (if (Math.floorMod(ix + iy, 2) == 0) 1 else -1)
        val lx = fr(x * 0.8f) - 0.5f; val ly = fr(y * 0.8f) - 0.5f
        val u = abs(lx * cos(a) + ly * sin(a)); val v = abs(-lx * sin(a) + ly * cos(a))
        val arm = 0.3f; val th = 0.07f + 0.05f * d
        if ((u < arm && v < th) || (v < arm && u < th)) 1f else 0f
    }
    s("Truchet tubes", GRAD, 0xFF2B2D42, 0xFF8D99AE, 0xFFEDF2F4) { x, y, p, d, z ->
        val bx = x * 1.2f - 4f * p
        val ix = floor(bx).toInt(); val iy = floor(y * 1.2f).toInt()
        var lx = fr(bx) - 0.5f; val ly = fr(y * 1.2f) - 0.5f
        if (h(Math.floorMod(ix, 4), iy, z) < 0.5f) lx = -lx
        val w = 0.12f + 0.1f * d
        val dd = min(abs(len(lx - 0.5f, ly - 0.5f) - 0.5f), abs(len(lx + 0.5f, ly + 0.5f) - 0.5f))
        if (dd < w) 1f - dd / w * 0.8f else 0f
    }
    s("Thick wave bands", THREE, 0xFF003049, 0xFFF77F00, 0xFFEAE2B7) { x, y, p, d, z -> fr(y * 0.4f + (0.3f + 0.4f * d) * sin(T * (x * 0.25f + p))) }
    s("Off-center targets", TWO, 0xFF0B090A, 0xFFE5383B, XW) { x, y, p, d, z ->
        var m = 99f
        for (k in 0..2) { val a = T * (p + k / 3f); m = min(m, len(x - 1.5f * cos(a), y - 1.5f * sin(a))) }
        sn(m * (0.6f + 0.6f * d) - p)
    }
    s("Half moons", TWO, 0xFF14213D, 0xFFFCA311, XW) { x, y, p, d, z ->
        val ix = floor(x).toInt(); val iy = floor(y).toInt()
        val a = T * (Math.floorMod(ix + iy, 4) / 4f + p)
        val lx = fitX(fr(x) - 0.5f); val ly = fitY(fr(y) - 0.5f)
        inside(shp(lx, ly, 0.35f + 0.1f * d, 0.35f + 0.1f * d, len(lx, ly)), 0.35f + 0.1f * d) * (if (lx * cos(a) + ly * sin(a) > 0f) 1f else 0f)
    }
    s("Polar checker", TWO, XB, XW, XW) { x, y, p, d, z -> par(ang(x, y) * (8f + 4f * floor(d * 3f)) + 2f * p, len(x, y) * 1.2f - 2f * p) }
    s("Dots & stripes", TWO, 0xFF2EC4B6, 0xFFFFFFFF, XW) { x, y, p, d, z ->
        val row = Math.floorMod(floor(y).toInt(), 2)
        if (row == 0) dotIn(x + p, y, 0.25f + 0.1f * d) else lineC(x * 2f - 2f * p, 0.12f + 0.1f * d, y)
    }
    s("Venn circles", STEPS, 0xFF0B132B, 0xFF5BC0BE, 0xFFFFFFFF) { x, y, p, d, z ->
        var c = 0f
        for (k in 0..2) { val a = T * (p + k / 3f); c += inside(len(x - cos(a), y - sin(a)), 1.4f + 0.6f * d) }
        c / 3f
    }
    s("Bold triangles", TWO, 0xFFFF595E, 0xFF1982C4, XW) { x, y, p, d, z ->
        val u = x * (0.6f + 0.6f * d) - 2f * p; val v = y * (0.6f + 0.6f * d)
        val up = fr(u) + fr(v) > 1f
        if (up == (Math.floorMod(floor(u).toInt() + floor(v).toInt(), 2) == 0)) 1f else 0f
    }
    s("Plus grid", THREE, 0xFFFFFFFF, 0xFF06D6A0, 0xFF118AB2) { x, y, p, d, z ->
        val ix = floor(x).toInt(); val iy = floor(y).toInt()
        val lx = abs(fr(x) - 0.5f); val ly = abs(fr(y) - 0.5f)
        val pl = if ((lx < 0.3f && ly < 0.08f + 0.04f * d) || (ly < 0.3f && lx < 0.08f + 0.04f * d)) 1f else 0f
        pl * (0.5f + 0.5f * sn(p + (ix + iy) * 0.25f))
    }
    s("Rainbow arches", STEPS, 0xFFE76F51, 0xFFF4A261, 0xFF2A9D8F) { x, y, p, d, z ->
        val lx = fr(x * 0.6f) - 0.5f; val ly = fr(y * 0.6f) - 1f
        fr(len(lx, ly) * (2f + 2f * d) - p)
    }
    s("Pinwheel tiles", CYCLE, 0xFFEF476F, 0xFFFFD166, 0xFF118AB2) { x, y, p, d, z ->
        val lx = fr(x * 0.8f) - 0.5f; val ly = fr(y * 0.8f) - 0.5f
        fr(floor(ang(lx, ly) * 4f) / 4f * (1f + floor(d * 2f)) + p)
    }
    s("Bold weave", TWO, 0xFF22223B, 0xFFF2E9E4, XW) { x, y, p, d, z ->
        val k = 0.5f + 0.5f * d
        if (par(x * k, y * k) > 0.5f) sn(x * 2f - p) else sn(y * 2f - p)
    }
}
