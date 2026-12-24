package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Transitions, batch 9A. Sizes follow the element ([elem], bounds), never the layer. Each effect's
 * per-frame numbers come from a `bK…V()` function that its GPU port (anim/GpuBatch9.kt) reads too.
 */

/** A premultiplied color (0..1) used as a running register, so passes allocate nothing per pixel. */
internal class BKPm {
    var r = 0f; var g = 0f; var b = 0f; var a = 0f
    fun clear() { r = 0f; g = 0f; b = 0f; a = 0f }
    fun set(c: Int) {
        a = (c ushr 24) / 255f; val k = a / 255f
        r = ((c shr 16) and 255) * k; g = ((c shr 8) and 255) * k; b = (c and 255) * k
    }
    fun add(c: Int, w: Float) {
        val al = (c ushr 24) / 255f * w; val k = al / 255f
        r += ((c shr 16) and 255) * k; g += ((c shr 8) and 255) * k; b += (c and 255) * k; a += al
    }
    fun scale(k: Float) { r *= k; g *= k; b *= k; a *= k }
    /** Puts the straight color [sr], [sg], [sb] at alpha [k] on top. */
    fun over(sr: Float, sg: Float, sb: Float, k: Float) {
        val q = 1f - k
        r = sr * k + r * q; g = sg * k + g * q; b = sb * k + b * q; a = k + a * q
    }
    /** Back to a straight ARGB int. */
    fun argb(): Int {
        if (a <= 0.002f) return 0
        fun ch(v: Float) = (v * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (ch(a) shl 24) or (ch(r / a) shl 16) or (ch(g / a) shl 8) or ch(b / a)
    }
}

/** The pass that runs [f] at every pixel's whole-number position. */
internal inline fun Gx.bKPass(crossinline f: (src: IntArray, x: Int, y: Int) -> Int) = PassFn { src, dst ->
    for (y in 0 until h) for (x in 0 until w) dst[y * w + x] = f(src, x, y)
}

/** Pop-up page: hinge x, hinge y, height factor, lean, eye distance, V fold, alpha, side shade; half width. */
internal fun Gx.bKPopV(): FloatArray {
    val f = rev.first
    val e = easeOutBack(f)
    val a = e * 1.5707964f
    val s = sin(a); val c = cos(a)
    val rest = 1f - cl(f)
    return floatArrayOf(
        bounds.centerX(), bounds.bottom, s + 0.3f * c, c, bounds.height() * 1.6f, rest * (0.25f + amt * 0.6f), sm(0f, 0.12f, f), rest * (0.15f + 0.35f * amt),
        max(1f, bounds.width() * 0.5f),
    )
}

/** Reels: left, top, width, height; reel count, shown, turns, alpha. */
internal fun Gx.bKSlotV(): FloatArray {
    val f = rev.first
    return floatArrayOf(
        bounds.left, bounds.top, max(1f, bounds.width()), max(1f, bounds.height()),
        i("reels").coerceIn(1, 8).toFloat(), f, floor(2f + amt * 4f), sm(0f, 0.1f, f),
    )
}

/** Cube: center x, y, half width, half height; eye distance, element face angle, blank face angle, panel alpha. */
internal fun Gx.bKCubeV(): FloatArray {
    val (f, coming) = rev
    val q = 1.5707964f
    val el = if (coming) (1f - f) * q else -(1f - f) * q
    val other = if (coming) -f * q else f * q
    val hw = max(2f, bounds.width() * 0.52f); val hh = max(2f, bounds.height() * 0.52f)
    return floatArrayOf(bounds.centerX(), bounds.centerY(), hw, hh, max(hw, hh) * (7f - amt * 4.5f), el, other, sm(0f, 0.12f, f) * (1f - sm(0.75f, 1f, f)))
}

/** Scroll: roll top, roll radius, center x, shown. */
internal fun Gx.bKRollV(): FloatArray {
    val f = rev.first
    val r = bounds.height() * (0.05f + amt * 0.13f) * (1f - f * f * f)
    return floatArrayOf(bounds.top - 2f + (bounds.height() + 4f) * f, max(0.5f, r), bounds.centerX(), f)
}

/** Rubber band: left, width, center y, stretched left edge; stretched width, height scale, alpha, sheen. */
internal fun Gx.bKRubberV(): FloatArray {
    val f = rev.first
    val wd = max(1f, bounds.width())
    val far = wd * (0.6f + amt * 1.4f)
    val k = 1f - cl(f / 0.5f)
    val lead = bounds.right - far * k * k * k
    val v = cl((f - 0.45f) / 0.55f)
    val snap = if (v <= 0f) 0f else 1f - exp(-4f * v) * cos(10f * v) * (1f - v)
    val trail = bounds.left - far * (1f - snap)
    val wide = max(wd * 0.45f, lead - trail)
    val stretch = wide / wd
    return floatArrayOf(bounds.left, wd, bounds.centerY(), lead - wide, wide, (1f / sqrt(stretch)).coerceIn(0.55f, 1.3f), sm(0f, 0.1f, f), 0.18f * cl(stretch - 1f))
}

/** Trampoline: center x, floor y, lift, width scale; height scale, alpha. */
internal fun Gx.bKBounceV(): FloatArray {
    val f = rev.first
    val hi = bounds.height()
    val hop = hi * (0.25f + 0.55f * amt)
    var lift: Float; var sq = 0f
    if (f < 0.25f) {
        val k = sin(f / 0.25f * 1.5707964f)
        val low = hi * (0.7f + amt * 0.8f)
        lift = -low + (low + hop) * k
        sq = -0.25f * (1f - k)
    } else {
        val g = (f - 0.25f) / 0.75f
        val c = abs(cos(3f * PIF * g))
        lift = hop * (1f - g) * (1f - g) * c
        sq = max(0f, 1f - c * 2.5f) * (1f - g) * 0.45f
    }
    return floatArrayOf(bounds.centerX(), bounds.bottom, lift, 1f + sq * 0.7f, 1f - sq * 0.7f, sm(0f, 0.08f, f))
}

/** Parachute: pivot x, y, cos, sin; rest pivot x, y, canopy half width, height; string length, chute alpha, alpha. */
internal fun Gx.bKChuteV(): FloatArray {
    val f = rev.first
    val wd = bounds.width(); val hi = bounds.height()
    val left = 1f - f
    val swing = sin(f * 3f * PIF) * left
    val th = 0.55f * amt * swing
    val rx = bounds.centerX(); val ry = bounds.top - hi * 0.28f
    val drop = left * sqrt(left) * hi * (0.7f + amt)
    val rw = max(3f, wd * 0.55f)
    return floatArrayOf(
        rx + wd * 0.22f * amt * swing, ry - drop, cos(th), sin(th), rx, ry, rw, max(2f, rw * 0.55f * (1f - 0.6f * sm(0.75f, 1f, f))),
        bounds.top + hi * 0.08f - ry, sm(0f, 0.08f, f) * (1f - sm(0.82f, 1f, f)), sm(0f, 0.08f, f),
    )
}

/** Magnet pieces: pieces per side, then 4 values per piece (offset x, y, alpha, flash). */
internal fun Gx.bKMagnetV(): FloatArray {
    val f = rev.first
    val n = i("pieces").coerceIn(2, 6)
    val v = FloatArray(1 + 36 * 4)
    v[0] = n.toFloat()
    val far = elem * (0.15f + amt * 0.55f)
    for (j in 0 until n) for (k in 0 until n) {
        val id = j * n + k
        val late = hash(id, 31) * 0.35f
        val q = cl((f - late) / 0.6f)
        val pull = 1f - q * q * q
        var dx = (k + 0.5f) / n - 0.5f; var dy = (j + 0.5f) / n - 0.5f
        dx += (hash(id, 32) - 0.5f) * 0.5f; dy += (hash(id, 33) - 0.5f) * 0.5f
        val l = max(0.05f, sqrt(dx * dx + dy * dy))
        val o = 1 + id * 4
        v[o] = dx / l * far * pull; v[o + 1] = dy / l * far * pull
        v[o + 2] = sm(0f, 0.25f, q + f * 0.3f) * sm(0f, 0.08f, f)
        val d = (f - late - 0.62f) / 0.045f
        v[o + 3] = 0.55f * exp(-d * d)
    }
    return v
}

/** Progressive load: grid x, y, block above the scan line, block below; scan line y, alpha, color steps. */
internal fun Gx.bKJpegV(): FloatArray {
    val f = rev.first
    val big = elem * (0.08f + amt * 0.2f)
    val pos = f * 4f
    val lv = min(3, floor(pos).toInt())
    fun block(l: Int) = if (l >= 4) 1f else max(2f, floor(big / (1 shl l) + 0.5f))
    return floatArrayOf(floor(bounds.left), floor(bounds.top), block(lv + 1), block(lv), floor(bounds.top) + (pos - lv) * (bounds.height() + 2f), sm(0f, 0.06f, f), 5f)
}

/** Channels: offsets of red (x), green (y), blue (x); how far each has arrived. */
internal fun Gx.bKChanV(): FloatArray {
    val f = rev.first
    val kr = sm(0f, 0.45f, f); val kg = sm(0.25f, 0.7f, f); val kb = sm(0.5f, 0.95f, f)
    val d = elem * 0.45f * amt
    return floatArrayOf(-d * (1f - kr), -d * (1f - kg), d * (1f - kb), 0f, kr, kg, kb)
}

/** Wireframe: grid x, y, cell, line width; line front y, shown, line alpha. */
internal fun Gx.bKWireV(): FloatArray {
    val f = rev.first
    return floatArrayOf(
        bounds.left, bounds.top, max(6f, elem * (0.09f + p("size") * 0.2f)), max(1f, elem * 0.009f),
        bounds.bottom + 2f - (bounds.height() + 6f) * cl(f / 0.45f), f, (1f - sm(0.82f, 1f, f)) * (0.4f + 0.6f * amt),
    )
}

/** Hologram: top, row height, slide distance, shown; flicker step, tint amount, center x, floor y; beam alpha, half width. */
internal fun Gx.bKHoloV(): FloatArray {
    val f = rev.first
    return floatArrayOf(
        bounds.top, max(3f, elem * 0.035f), bounds.width() * (0.2f + amt * 0.9f), f,
        step(24).toFloat(), 1f - sm(0.72f, 1f, f), bounds.centerX(), bounds.bottom + elem * 0.03f,
        sm(0f, 0.1f, f) * (1f - sm(0.8f, 1f, f)), max(3f, bounds.width() * 0.55f),
    )
}

/** Pixel sort: column width, streak length, left, top; alpha. */
internal fun Gx.bKSortV(): FloatArray {
    val f = rev.first
    return floatArrayOf(max(1f, floor(elem * 0.012f + 0.5f)), elem * (0.15f + amt * 0.85f) * (1f - f), bounds.left, bounds.top, sm(0f, 0.15f, f))
}

internal fun GenReg.batch9AFx() {
    val T = ModGroup.TRANSITION

    fx(
        ModType.POP_UP_BOOK, "Pop-up book", T, "The element unfolds upright like a pop-up page.",
        reveal(amount("Fold")),
        warp {
            val f = rev.first
            if (f >= 0.999f) return@warp null
            val v = bKPopV()
            WarpFn { x, y, o ->
                val dy = v[1] - y
                val den = v[2] * v[4] - dy * v[3]
                if (f <= 0.001f || dy < -2f || den <= 1f) { o[2] = 0f } else {
                    val hgt = dy * v[4] / den
                    val sx = v[0] + (x - v[0]) * (v[4] + hgt * v[3]) / v[4]
                    val side = abs(sx - v[0])
                    o[0] = sx
                    o[1] = v[1] - (hgt - v[5] * (side - v[8] * 0.5f))
                    o[2] = v[6]
                    o[3] = (if (sx < v[0]) v[7] * 0.4f else -v[7]) - v[7] * max(0f, 1f - side / (v[8] * 0.12f))
                }
            }
        },
        clip = false,
    )

    fx(
        ModType.SLOT_SPIN, "Slot machine spin", T, "Vertical reels spin and stop on the image.",
        reveal(amount("Spins", 0.5f), n("reels", "Reels", 1, 8, 3, TrackHint.PLAIN)),
        warp {
            val f = rev.first
            if (f >= 0.999f) return@warp null
            val v = bKSlotV()
            val nr = v[4]
            val rw = v[2] / nr
            val per = v[3] * 1.12f
            WarpFn { x, y, o ->
                val i = floor((x - v[0]) / rw).coerceIn(0f, nr - 1f)
                val q = cl(f * 1.6f - (if (nr > 1f) i / (nr - 1f) else 0f) * 0.6f)
                if (q < 1f) {
                    val gap = max(1f, rw * 0.04f) * (1f - q)
                    val lx = x - v[0] - i * rw
                    if (f <= 0.001f || x < v[0] || x > v[0] + v[2] || y < v[1] || y > v[1] + v[3] || lx < gap || lx > rw - gap) o[2] = 0f else {
                        val k = 1f - q
                        val bump = sin(PIF * cl((q - 0.75f) / 0.25f)) * 0.07f * per
                        o[1] = v[1] + fr((y - v[1] + k * k * k * v[6] * per - bump) / per) * per
                        val yn = (y - v[1] - v[3] * 0.5f) / (v[3] * 0.5f)
                        o[2] = v[7]
                        o[3] = -0.6f * yn * yn * min(1f, k * 3f) + 0.12f * k * max(0f, 1f - yn * yn * 4f)
                    }
                }
            }
        },
        clip = false,
    )

    fx(
        ModType.CUBE_TURN, "Cube turn", T, "The element appears on the next face of a rotating cube.",
        reveal(amount("Depth", 0.6f)),
        pass {
            val f = rev.first
            if (f >= 0.999f) return@pass null
            val v = bKCubeV()
            val face = col("color")
            val acc = BKPm()
            val cx0 = v[0]; val cy0 = v[1]; val hw = v[2]; val hh = v[3]; val d = v[4]
            val edge = max(1f, hw * 0.06f)
            val si = floatArrayOf(sin(v[5]), sin(v[6])); val co = floatArrayOf(cos(v[5]), cos(v[6]))
            bKPass { src, x, y ->
                val ux = x + 0.5f - cx0; val vy = y + 0.5f - cy0
                var out = 0
                for (k in 0..1) {
                    val s = si[k]; val c = co[k]
                    if (c <= hw / (d + hw)) continue
                    val den1 = ux * s - d * c
                    if (abs(den1) < 1e-3f) continue
                    val fx0 = (d * s * hw - ux * (d + hw * (1f - c))) / den1
                    val den = d + hw * (1f - c) + s * fx0
                    if (den <= 1f || abs(fx0) > hw) continue
                    val fy0 = vy * den / d
                    if (abs(fy0) > hh) continue
                    val border = abs(fx0) > hw - edge || abs(fy0) > hh - edge
                    val dim = if (border) 0.6f else 1f
                    acc.clear()
                    val pa = v[7] * A(face) / 255f
                    acc.over(rf(face) * dim, gf(face) * dim, bf(face) * dim, pa)
                    if (k == 0) {
                        val e = sample(src, cx0 + fx0, cy0 + fy0)
                        acc.over(rf(e), gf(e), bf(e), A(e) / 255f)
                    }
                    val sh = 1f - 0.55f * abs(s)
                    acc.r *= sh; acc.g *= sh; acc.b *= sh
                    out = acc.argb()
                }
                out
            }
        },
        colors = listOf(col("color", "Cube", 0xFF6C7BD8)), clip = false,
    )

    fx(
        ModType.CYL_UNROLL, "Cylinder unroll", T, "The picture unrolls like a scroll.",
        reveal(amount("Roll size", 0.6f)),
        warp {
            val f = rev.first
            if (f >= 0.999f) return@warp null
            val v = bKRollV()
            WarpFn { x, y, o ->
                val d = y - v[0]
                if (f <= 0.001f || d > 2f * v[1]) o[2] = 0f else if (d >= 0f) {
                    val ang = asin((d / v[1] - 1f).coerceIn(-1f, 1f))
                    o[0] = v[2] + (x - v[2]) / 1.06f
                    o[1] = v[0] + v[1] * (ang + 1.5707964f)
                    o[3] = 0.55f * cos(ang + 0.6f) - 0.32f
                }
            }
        },
        clip = false,
    )

    fx(
        ModType.RUBBER_SNAP_IN, "Rubber band snap in", T, "Stretches in from the side and snaps into place.",
        reveal(amount("Stretch", 0.6f)),
        warp {
            val f = rev.first
            if (f >= 0.999f) return@warp null
            val v = bKRubberV()
            WarpFn { x, y, o ->
                if (f <= 0.001f) o[2] = 0f else {
                    o[0] = v[0] + (x - v[3]) / v[4] * v[1]
                    o[1] = v[2] + (y - v[2]) / v[5]
                    o[2] = v[6]
                    o[3] = v[7]
                }
            }
        },
        clip = false,
    )

    fx(
        ModType.TRAMPOLINE_RISE, "Trampoline rise", T, "Bounces up from below with decreasing hops.",
        reveal(amount("Bounce", 0.6f)),
        warp {
            val f = rev.first
            if (f >= 0.999f) return@warp null
            val v = bKBounceV()
            WarpFn { x, y, o ->
                if (f <= 0.001f) o[2] = 0f else {
                    o[0] = v[0] + (x - v[0]) / v[3]
                    o[1] = v[1] - (v[1] - v[2] - y) / v[4]
                    o[2] = v[5]
                }
            }
        },
        clip = false,
    )

    fx(
        ModType.PARACHUTE_DROP, "Parachute drop", T, "Floats down with a sway and settles.",
        reveal(amount("Sway", 0.6f)),
        pass {
            val f = rev.first
            if (f >= 0.999f) return@pass null
            val v = bKChuteV()
            val canopy = col("color")
            val acc = BKPm()
            val rw = v[6]; val rh = v[7]; val len = v[8]
            val line = max(0.7f, rw * 0.018f)
            bKPass { src, x, y ->
                val dx = x + 0.5f - v[0]; val dy = y + 0.5f - v[1]
                val lx = dx * v[2] + dy * v[3]; val ly = -dx * v[3] + dy * v[2]
                acc.clear()
                if (v[9] > 0f) {
                    for (k in 0 until 4) {
                        val ax = rw * (k / 1.5f - 1f) * 0.95f
                        val h0 = cl((ax * ax - lx * ax + ly * len) / (ax * ax + len * len))
                        val px = lx - ax * (1f - h0); val py = ly - len * h0
                        if (px * px + py * py < line * line) acc.over(0.25f, 0.25f, 0.3f, v[9])
                    }
                }
                if (f > 0.001f) {
                    val e = sample(src, v[4] + lx, v[5] + ly)
                    acc.over(rf(e), gf(e), bf(e), A(e) / 255f * v[10])
                }
                val nx = lx / rw; val ny = ly / rh
                if (v[9] > 0f && abs(nx) <= 1f && nx * nx + ny * ny <= 1f && ly <= -rh * 0.16f * abs(sin(nx * PIF * 2f))) {
                    val stripe = floor((nx / sqrt(max(0.05f, 1f - ny * ny)) + 1f) * 2.5f).toInt()
                    val light = if ((stripe and 1) == 0) 0f else 0.75f
                    val sh = 1f - 0.3f * max(0f, nx)
                    acc.over(lerp(rf(canopy), 1f, light) * sh, lerp(gf(canopy), 1f, light) * sh, lerp(bf(canopy), 1f, light) * sh, v[9])
                }
                acc.argb()
            }
        },
        colors = listOf(col("color", "Canopy", 0xFFE8453C)), clip = false,
    )

    fx(
        ModType.MAGNET_SNAP, "Magnet snap", T, "Pieces fly together from all sides.",
        reveal(amount("Distance", 0.6f), n("pieces", "Pieces per side", 2, 6, 4, TrackHint.PLAIN), seed()),
        pass {
            val f = rev.first
            if (f >= 0.999f) return@pass null
            val v = bKMagnetV()
            val n = v[0].toInt()
            val cw = max(1f, bounds.width() / n); val ch = max(1f, bounds.height() / n)
            val acc = BKPm()
            bKPass { src, x, y ->
                acc.clear()
                for (j in 0 until n) for (k in 0 until n) {
                    val o = 1 + (j * n + k) * 4
                    if (v[o + 2] <= 0f) continue
                    val sx = x + 0.5f - v[o]; val sy = y + 0.5f - v[o + 1]
                    val gx = (sx - bounds.left) / cw; val gy = (sy - bounds.top) / ch
                    // the outer pieces reach a little past the bounds, so soft edges are not cut
                    if (gx < (if (k == 0) -0.2f else k.toFloat()) || gx >= (if (k == n - 1) n + 0.2f else k + 1f)) continue
                    if (gy < (if (j == 0) -0.2f else j.toFloat()) || gy >= (if (j == n - 1) n + 0.2f else j + 1f)) continue
                    val e = sample(src, sx, sy)
                    if (A(e) == 0) continue
                    val fl = v[o + 3]
                    acc.over(lerp(rf(e), 1f, fl), lerp(gf(e), 1f, fl), lerp(bf(e), 1f, fl), A(e) / 255f * v[o + 2])
                }
                acc.argb()
            }
        },
        clip = false,
    )

    fx(
        ModType.PROGRESSIVE_JPEG, "Progressive jpeg", T, "The image sharpens from huge blocks to full detail.",
        reveal(amount("Block size", 0.6f)),
        pass {
            val f = rev.first
            if (f >= 0.999f) return@pass null
            val v = bKJpegV()
            val gx = v[0].toInt(); val gy = v[1].toInt()
            var lastKey = Long.MIN_VALUE; var last = 0
            bKPass { src, x, y ->
                val b = (if (y + 0.5f < v[4]) v[2] else v[3]).toInt()
                val c = if (b <= 1) src[y * w + x] else {
                    val x0 = gx + Math.floorDiv(x - gx, b) * b; val y0 = gy + Math.floorDiv(y - gy, b) * b
                    val key = (x0.toLong() shl 40) xor (y0.toLong() shl 16) xor b.toLong()
                    if (key != lastKey) {
                        lastKey = key
                        val m = blockAvg(src, x0, y0, b)
                        val st = v[6]
                        last = rgb(if (A(m) > 24) min(255, A(m) * 2) else 0, floor(rf(m) * st + 0.5f) / st, floor(gf(m) * st + 0.5f) / st, floor(bf(m) * st + 0.5f) / st)
                    }
                    last
                }
                // the scan line that brings the next pass
                val lit = if (abs(y + 0.5f - v[4]) < max(1f, elem * 0.008f) && A(c) > 0) mixRgb(c, -1, 0.7f) else c
                if (f <= 0.001f) 0 else fade(lit, v[5])
            }
        },
        clip = false,
    )

    fx(
        ModType.CHANNEL_STAGGER_IN, "Channel stagger in", T, "Red, green and blue appear at different moments.",
        reveal(amount("Offset", 0.6f)),
        pass {
            val f = rev.first
            if (f >= 0.999f) return@pass null
            val v = bKChanV()
            val acc = BKPm()
            bKPass { src, x, y ->
                val r = sample(src, x + 0.5f - v[0], y + 0.5f)
                val g = sample(src, x + 0.5f, y + 0.5f - v[1])
                val b = sample(src, x + 0.5f - v[2], y + 0.5f)
                val ar = A(r) / 255f * v[4]; val ag = A(g) / 255f * v[5]; val ab = A(b) / 255f * v[6]
                acc.r = rf(r) * ar; acc.g = gf(g) * ag; acc.b = bf(b) * ab; acc.a = max(ar, max(ag, ab))
                acc.argb()
            }
        },
        clip = false,
    )

    fx(
        ModType.WIRE_TO_SOLID, "Wireframe to solid", T, "Outline lines appear first and then fill with color.",
        reveal(amount("Lines", 0.8f), size("Triangle size", 0.3f), seed()),
        pass {
            val f = rev.first
            if (f >= 0.999f) return@pass null
            val v = bKWireV()
            val wire = col("color")
            val acc = BKPm()
            val cell = v[2]; val lw = v[3]
            bKPass { src, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                val e = sample(src, px, py)
                val l = sample(src, px - lw, py); val r = sample(src, px + lw, py)
                val t0 = sample(src, px, py - lw); val d = sample(src, px, py + lw)
                val edge = sm(0.12f, 0.35f, max(
                    max(abs(A(r) - A(l)), abs(A(d) - A(t0))) / 255f,
                    max(abs(lum(r) * A(r) - lum(l) * A(l)), abs(lum(d) * A(d) - lum(t0) * A(t0))) / 255f,
                ))
                val gx = (px - v[0]) / cell; val gy = (py - v[1]) / cell
                val ix = floor(gx); val iy = floor(gy); val ax = gx - ix; val ay = gy - iy
                val up = ax + ay < 1f
                val near = min(min(ax, 1f - ax), min(ay, 1f - ay)).let { min(it, abs(ax + ay - 1f) * 0.7071f) } * cell
                val mesh = cl(lw * 0.5f + 0.5f - near) * (if (A(e) > 40) 0.75f else 0f)
                val at = 0.45f + hash(ix.toInt(), iy.toInt() * 2 + (if (up) 0 else 1)) * 0.35f
                acc.set(e)
                acc.scale(sm(at, at + 0.12f, v[5]))
                val k = if (py >= v[4]) max(edge, mesh) * v[6] else 0f
                acc.over(rf(wire), gf(wire), bf(wire), k)
                if (v[5] <= 0.001f) 0 else acc.argb()
            }
        },
        colors = listOf(col("color", "Lines", 0xFF35F0A0)), clip = false,
    )

    fx(
        ModType.HOLOGRAM_BOOT, "Hologram boot", T, "Flickering cyan lines assemble into the picture.",
        reveal(amount("Slide", 0.6f), seed()),
        pass {
            val f = rev.first
            if (f >= 0.999f) return@pass null
            val v = bKHoloV()
            val tint = col("color")
            val acc = BKPm()
            val rh = v[1]
            val step = v[4].toInt()
            bKPass { src, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                val row = floor((py - v[0]) / rh)
                val k = row.toInt()
                val q = cl((f * 1.5f - hash(k, 1) * 0.6f) / 0.6f)
                val side = if ((k and 1) == 0) 1f else -1f
                val e = sample(src, px - (1f - q) * (1f - q) * v[2] * side, py)
                val thick = fr((py - v[0]) / rh) < 0.45f + 0.55f * sm(0.65f, 0.95f, f)
                val flick = if (hash(k, step, 5) < 0.22f) 1f - 0.7f * v[5] else 1f
                val l = 0.4f + lum(e) * 0.75f
                val m = v[5]
                acc.clear()
                acc.over(
                    lerp(rf(e), cl(rf(tint) * l + 0.1f), m), lerp(gf(e), cl(gf(tint) * l + 0.1f), m), lerp(bf(e), cl(bf(tint) * l + 0.1f), m),
                    if (thick && f > 0.001f) A(e) / 255f * sm(0f, 0.25f, q) * flick else 0f,
                )
                // the light of the projector under it
                val bx = (px - v[6]) / v[9]; val by = (py - v[7]) / rh
                val beam = v[8] * cl(1f - bx * bx - by * by)
                if (beam > 0f) acc.over(rf(tint), gf(tint), bf(tint), beam)
                acc.argb()
            }
        },
        colors = listOf(col("color", "Light", 0xFF35DCFF)), clip = false,
    )

    fx(
        ModType.PIXEL_SORT_RESOLVE, "Pixel sort resolve", T, "Sorted streaks gradually return to the original.",
        reveal(amount("Streak length", 0.6f), seed()),
        pass {
            val f = rev.first
            if (f >= 0.999f) return@pass null
            val v = bKSortV()
            bKPass { src, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                val colm = floor((px - v[2]) / v[0]).toInt()
                val len = v[1] * (0.25f + 0.75f * hash(colm, 3))
                var out = src[y * w + x]
                if (len >= 1.5f) {
                    val off = hash(colm, 4) * len
                    val y0 = v[3] + floor((py - v[3] + off) / len) * len - off
                    var hi = 0; var lo = 0; var lh = -1f; var ll = 2f
                    for (k in 0 until 12) {
                        val s = sample(src, px, y0 + (k + 0.5f) / 12f * len)
                        if (A(s) < 128) continue
                        val l = lum(s)
                        if (l > lh) { lh = l; hi = s }
                        if (l < ll) { ll = l; lo = s }
                    }
                    if (lh >= 0f) out = mix(hi, lo, cl((py - y0) / len))
                }
                if (f <= 0.001f) 0 else fade(out, v[4])
            }
        },
        clip = false,
    )
}
