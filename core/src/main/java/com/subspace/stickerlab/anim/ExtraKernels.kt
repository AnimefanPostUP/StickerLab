@file:Suppress("VARIABLE_NEVER_READ", "ASSIGNED_VALUE_IS_NEVER_READ", "CanBeVal")

package com.subspace.stickerlab.anim

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The per-pixel patterns of the added settings ([drawExtra], [SharedFx]): fields give one number 0..1 for a place, warps
 * the way to the place a pixel comes from ([ox], [oy]) and how much lighter it gets ([li]). [q] holds the settings, `d` is the
 * distance to the shape's edge (below 0 inside it) for those in [DIST]. Each is the same code, line by line, as its shader
 * in [GpuExtraKernels], random numbers included, so both renderers draw the same picture: change them together.
 */
class ExtraKernels(private val q: FloatArray, private val src: IntArray, private val w: Int, private val h: Int) {
    enum class Field { RING, HALO, BRIGHT, ONECOLOR, RIM, REVEAL, FOIL, BRUSH, HATCH, BEVEL, EDGERUN, CRACKLE, NOISELINES, SHAPEWAVE }
    enum class Warp { SWELL, PUSH, RIPPLE, BOIL }

    companion object {
        /** Fields that go by the distance to the edge. */
        val DIST = setOf(Field.RING, Field.HALO, Field.RIM, Field.EDGERUN, Field.CRACKLE)
        /** How many settings a kernel takes. */
        const val ROOM = 20
    }

    var ox = 0f; var oy = 0f; var li = 0f

    private fun at(x: Float, y: Float): Int { val i = floor(x).toInt(); val j = floor(y).toInt(); return if (i < 0 || j < 0 || i >= w || j >= h) 0 else src[j * w + i] }
    private fun lum(x: Float, y: Float) = Px.lum(at(x, y))
    private fun alp(x: Float, y: Float) = Px.a(at(x, y)) / 255f
    private fun red(x: Float, y: Float) = Px.r(at(x, y)) / 255f
    private fun grn(x: Float, y: Float) = Px.g(at(x, y)) / 255f
    private fun blu(x: Float, y: Float) = Px.b(at(x, y)) / 255f
    private fun hsh(a: Float, b: Float, s: Float) = BgNew.hsh(a, b, s)
    private fun vnoise(x: Float, y: Float, s: Float) = BgNew.vnoise(x, y, s)
    private fun pw(a: Float, b: Float) = Math.pow(a.toDouble(), b.toDouble()).toFloat()

    private fun cl(v: Float): Float { return min(1.0f, max(0.0f, v)) }
    private fun fr(v: Float): Float { return v - floor(v) }
    private fun ss(v: Float): Float { var k = cl(v); return k * k * (3.0f - 2.0f * k) }
    private fun mx(a: Float, b: Float, k: Float): Float { return a + (b - a) * k }
    private fun len(a: Float, b: Float): Float { return sqrt(a * a + b * b) }
    private fun ang(a: Float, b: Float): Float { if (abs(a) + abs(b) < 0.0001f) return 0.0f; return atan2(a, b) / 6.2831855f }
    private fun fbm(x: Float, y: Float, s: Float): Float { return vnoise(x, y, s) * 0.57f + vnoise(x * 2.03f, y * 2.03f, s + 7.0f) * 0.29f + vnoise(x * 4.1f, y * 4.1f, s + 13.0f) * 0.14f }
    private fun cellId(x: Float, y: Float, s: Float): Float {
        var gx = floor(x); var gy = floor(y); var best = 99.0f; var id = 0.0f
        for (j in -1..1) {
            for (i in -1..1) {
                var a = gx + i.toFloat(); var b = gy + j.toFloat()
                var k = len(a + hsh(a, b, s) - x, b + hsh(a, b, s + 5.0f) - y)
                if (k < best) { best = k; id = hsh(a, b, s + 11.0f) }
            }
        }
        return id
    }
    private fun cellAt(x: Float, y: Float, s: Float): Float {
        var gx = floor(x); var gy = floor(y); var best = 99.0f
        for (j in -1..1) {
            for (i in -1..1) {
                var a = gx + i.toFloat(); var b = gy + j.toFloat()
                best = min(best, len(a + hsh(a, b, s) - x, b + hsh(a, b, s + 5.0f) - y))
            }
        }
        return best
    }
    private fun crest(kind: Float, t: Float): Float {
        var f = fr(t)
        if (kind > 4.5f) {
            if (f < 0.3f) return 0.0f
            if (f < 0.4f) return -0.25f * sin((f - 0.3f) * 31.415926f)
            if (f < 0.48f) return sin((f - 0.4f) * 39.26990f)
            if (f < 0.56f) return -0.6f * sin((f - 0.48f) * 39.26990f)
            if (f < 0.72f) return 0.0f
            if (f < 0.9f) return 0.3f * sin((f - 0.72f) * 17.453292f)
            return 0.0f
        }
        if (kind > 3.5f) return 2.0f * f - 1.0f
        if (kind > 2.5f) return min(1.0f, max(-1.0f, sin(f * 6.2831855f) * 12.0f))
        if (kind > 1.5f) return 1.0f - 2.0f * abs(sin(f * 3.1415927f))
        if (kind > 0.5f) return 1.0f - 4.0f * abs(fr(f + 0.25f) - 0.5f)
        return sin(f * 6.2831855f)
    }

    fun field(k: Field, x: Float, y: Float, d: Float): Float = when (k) {
        Field.RING -> ring(x, y, d)
        Field.HALO -> halo(x, y, d)
        Field.BRIGHT -> bright(x, y, d)
        Field.ONECOLOR -> onecolor(x, y, d)
        Field.RIM -> rim(x, y, d)
        Field.REVEAL -> reveal(x, y, d)
        Field.FOIL -> foil(x, y, d)
        Field.BRUSH -> brush(x, y, d)
        Field.HATCH -> hatch(x, y, d)
        Field.BEVEL -> bevel(x, y, d)
        Field.EDGERUN -> edgerun(x, y, d)
        Field.CRACKLE -> crackle(x, y, d)
        Field.NOISELINES -> noiselines(x, y, d)
        Field.SHAPEWAVE -> shapewave(x, y, d)
    }

    fun warp(k: Warp, x: Float, y: Float) {
        ox = 0f; oy = 0f; li = 0f
        when (k) {
            Warp.SWELL -> swell(x, y)
            Warp.PUSH -> push(x, y)
            Warp.RIPPLE -> ripple(x, y)
            Warp.BOIL -> boil(x, y)
        }
    }

    private fun ring(x: Float, y: Float, d: Float): Float {
        var a = ang(y - q[13], x - q[12])
        var c = cos(a * 6.2831855f) * q[3] + sin(a * 6.2831855f) * q[4]
        var wd = q[1] * mx(1.0f, 0.12f + 1.1f * c * c, q[2])
        var e = d - (vnoise(x / q[6], y / q[6], q[7]) - 0.5f) * 2.0f * q[5]
        var v = cl(e - q[0] + 0.5f) * cl(q[0] + wd - e + 0.5f)
        if (q[8] > 0.5f) {
            var k = fr(a * q[8] + q[10] * (e - q[0]) / max(q[1], 1.0f) + q[11])
            var px = q[14] * 6.2831855f / q[8]
            v = v * cl(min(k, 1.0f - q[9] - k) * px + 0.5f)
        }
        return v
    }

    private fun halo(x: Float, y: Float, d: Float): Float {
        if (q[2] < 0.5f && d < 0.0f) return 1.0f
        if (q[2] > 0.5f && q[2] < 1.5f && d > 0.0f) return 0.0f
        var a = ang(y - q[14], x - q[13])
        var r = q[0]
        if (q[7] > 0.5f) { var k = 0.5f + 0.5f * cos(6.2831855f * (a * q[7] + q[9])); r = r * (1.0f - q[8] * (1.0f - k * k)) }
        r = r * (1.0f - q[10] * (0.5f - 0.5f * (cos(a * 6.2831855f) * q[11] + sin(a * 6.2831855f) * q[12])))
        var v = pw(cl(1.0f - abs(d) / max(r, 1.0f)), q[1])
        if (q[3] > 0.0f) v = v * mx(1.0f, cl(fbm(x / q[6] + q[4], y / q[6] + q[5], 3.0f) * 3.0f - 1.0f), q[3])
        return v
    }

    private fun bright(x: Float, y: Float, d: Float): Float {
        var v = ss((lum(x, y) - q[0]) / max(q[1], 0.004f))
        if (q[2] > 0.5f) v = 1.0f - v
        return v * mx(1.0f, alp(x, y), q[3])
    }

    private fun onecolor(x: Float, y: Float, d: Float): Float {
        var k = len(len(red(x, y) - q[0], grn(x, y) - q[1]), blu(x, y) - q[2]) / 1.7320508f
        return (1.0f - ss((k - q[3]) / max(q[4], 0.004f))) * alp(x, y)
    }

    private fun rim(x: Float, y: Float, d: Float): Float {
        return 1.0f - ss((abs(d) - q[0]) / max(q[1], 1.0f))
    }

    private fun reveal(x: Float, y: Float, d: Float): Float {
        var gx = x; var gy = y
        if (q[10] > 4.5f) { gx = (floor(x / q[11]) + 0.5f) * q[11]; gy = (floor(y / q[11]) + 0.5f) * q[11] }
        var dx = gx - q[5]; var dy = gy - q[6]
        var along = (dx * q[3] + dy * q[4]) / q[7] * 0.5f + 0.5f
        var across = dy * q[3] - dx * q[4]
        var r = len(dx, dy); var a = fr(ang(dy, dx) - q[17])
        var t = along
        if (q[2] > 0.5f && q[2] < 1.5f) { t = a; across = r }
        if (q[2] > 1.5f && q[2] < 2.5f) { t = r / q[7]; across = a * q[18] }
        if (q[2] > 2.5f && q[2] < 3.5f) t = fr(along * q[8])
        if (q[2] > 3.5f && q[2] < 4.5f) t = abs(along * 2.0f - 1.0f)
        if (q[2] > 4.5f && q[2] < 5.5f) { t = fr(r / q[7] * 3.0f - a) }
        if (q[2] > 5.5f) t = max(abs(dx), abs(dy)) / q[7] * 1.4142135f
        var k = 0.0f
        if (q[10] > 0.5f && q[10] < 1.5f) k = sin(across / q[11] * 6.2831855f)
        if (q[10] > 1.5f && q[10] < 2.5f) k = 1.0f - 4.0f * abs(fr(across / q[11]) - 0.5f)
        if (q[10] > 2.5f && q[10] < 3.5f) k = (fbm(x / q[11] * 1.6f, y / q[11] * 1.6f, q[12]) - 0.5f) * 2.6f + (vnoise(x / 1.7f, y / 1.7f, q[12]) - 0.5f) * 0.35f
        if (q[10] > 3.5f && q[10] < 4.5f) k = (vnoise(across / q[11] * 7.0f, along * 3.0f, q[12]) - 0.5f) * 1.6f + (vnoise(across / q[11], 3.0f, q[12]) - 0.5f) * 0.9f
        k = min(1.0f, max(-1.0f, k))
        if (q[16] < 1.0f) {
            var g = 0.0f; var u = x / q[15]; var w = y / q[15]
            if (q[19] < 0.5f) g = cl(fbm(u / 6.0f, w / 6.0f, q[12]) * 1.7f - 0.35f)
            if (q[19] > 0.5f && q[19] < 1.5f) g = len(fr(u / 6.0f) - 0.5f, fr(w / 6.0f) - 0.5f) * 1.4142135f
            if (q[19] > 1.5f && q[19] < 2.5f) g = hsh(floor(u / 5.0f), floor(w / 5.0f), q[12])
            if (q[19] > 2.5f && q[19] < 3.5f) g = cellId(u / 9.0f, w / 9.0f, q[12]) * 0.8f + 0.2f * cl(cellAt(u / 9.0f, w / 9.0f, q[12]))
            if (q[19] > 3.5f) g = vnoise((x * q[4] - y * q[3]) / q[15] / 1.5f, (x * q[3] + y * q[4]) / q[15] / 26.0f, q[12])
            t = mx(g, t, q[16])
        }
        t = q[9] + t * (1.0f - 2.0f * q[9]) + k * q[9]
        var e = q[0] * (1.0f + q[1])
        if (q[13] > 0.5f) return cl(1.0f - abs(t - e + q[1] * 0.5f) / max(q[14], 0.001f)) * cl(q[0] * 30.0f) * cl((1.0f - q[0]) * 30.0f)
        return cl((e - t) / q[1])
    }

    private fun foil(x: Float, y: Float, d: Float): Float {
        var dx = x - q[5]; var dy = y - q[6]
        var al = (dx * q[3] + dy * q[4]) / q[1]; var ac = (dy * q[3] - dx * q[4]) / q[1]
        if (q[0] < 0.5f) return fr(al - q[2])
        if (q[0] < 1.5f) return fr(len(dx, dy) / q[1] - q[2])
        if (q[0] < 2.5f) {
            var s = 6.0f; var row = floor(ac * s); var best = 0.0f
            for (i in 0..1) {
                var rr = row + i.toFloat(); var off = 0.5f * fr(rr * 0.5f) * 2.0f
                var cx = floor(al * s * 0.5f + off) + 0.5f - off
                var k = len((al * s * 0.5f - cx) * 2.0f, ac * s - rr)
                if (k < 1.0f) best = fr(k * 0.45f + hsh(cx, rr, 3.0f) * 0.35f + al * 0.4f - q[2])
            }
            return best
        }
        if (q[0] < 3.5f) {
            var id = cellId(al * 4.0f + 31.0f, ac * 4.0f + 17.0f, 5.0f)
            var t = id * 6.2831855f
            return fr(id * 2.0f + (al * cos(t) + ac * sin(t)) * 1.3f - q[2])
        }
        return fr(ang(dy, dx) * 6.0f + len(dx, dy) / q[1] - q[2])
    }

    private fun brush(x: Float, y: Float, d: Float): Float {
        var al = (x * q[0] + y * q[1]) / q[2]; var ac = (y * q[0] - x * q[1]) / q[3]
        return cl(0.5f + (vnoise(al, ac, q[4]) * 0.6f + vnoise(al * 2.3f, ac * 2.1f, q[4] + 3.0f) * 0.4f - 0.5f) * q[5])
    }

    private fun hatch(x: Float, y: Float, d: Float): Float {
        var al = (x * q[2] + y * q[3]) / q[0]; var ac = (y * q[2] - x * q[3]) / q[0]
        var k = q[1]
        if (q[5] > 0.5f) k = k * cl((q[6] - lum(x, y)) / max(q[6], 0.05f) * 1.6f)
        if (k <= 0.01f) return 0.0f
        if (q[4] > 1.5f) return cl((sqrt(k) * 0.62f - len(fr(al) - 0.5f, fr(ac) - 0.5f)) * q[0] + 0.5f)
        var v = cl((k * 0.5f - abs(fr(ac) - 0.5f)) * q[0] + 0.5f)
        if (q[4] > 0.5f) v = max(v, cl(((k - 0.35f) * 0.7f - abs(fr(al) - 0.5f)) * q[0] + 0.5f))
        return v
    }

    private fun bevel(x: Float, y: Float, d: Float): Float {
        var dx = x - q[5]; var dy = y - q[6]
        var u = (dx * q[2] + dy * q[3]) / q[4] / q[0]; var w = (dy * q[2] - dx * q[3]) / q[0]
        if (q[1] > 4.5f) { u = u * 0.5f; u = u + 0.5f * floor(fr(floor(w) * 0.5f) * 2.0f + 0.1f) }
        var a = fr(u) - 0.5f; var b = fr(w) - 0.5f; var v = 0.0f
        if (q[1] < 0.5f || q[1] > 4.5f) {
            var ea = 0.5f - abs(a); if (q[1] > 4.5f) ea = ea * 2.0f
            var eb = 0.5f - abs(b)
            var s = 1.0f; if (ea < eb) { if (a > 0.0f) s = -1.0f; } else { if (b > 0.0f) s = -1.0f }
            v = s * cl(1.0f - min(ea, eb) / 0.16f) * 0.8f
        } else {
            var r = len(a, b) * 2.0f
            v = -(a + b) * 1.5f * cl(1.6f - r) * cl(r * 1.4f)
        }
        return cl(v * q[7]) * q[8]
    }

    private fun edgerun(x: Float, y: Float, d: Float): Float {
        var a = ang(y - q[6], x - q[5])
        var k = fr((q[1] - a) * q[3])
        return cl(1.3f - abs(d) / q[0]) * pw(cl(1.0f - k / q[2]), 1.5f)
    }

    private fun crackle(x: Float, y: Float, d: Float): Float {
        var a = ang(y - q[6], x - q[5]) * 6.2831855f
        var n = (vnoise(x / q[3], y / q[3], q[2]) - 0.5f) * 2.0f + (vnoise(x / q[3] * 2.7f, y / q[3] * 2.7f, q[2] + 9.0f) - 0.5f) * 0.9f
        var k = vnoise(cos(a) * q[4] + 20.0f, sin(a) * q[4] + 20.0f, q[2] + 5.0f)
        return cl(1.4f - abs(d - q[1] * 0.4f - n * q[1]) / q[0]) * ss((k - q[7]) * 9.0f)
    }

    private fun noiselines(x: Float, y: Float, d: Float): Float {
        var row = floor(y / q[0]); var seg = floor(x / q[3] + hsh(row, 1.0f, q[2]) * 9.0f)
        var on = 0.0f; if (hsh(row, 7.0f, q[2]) < q[1]) on = 1.0f
        return on * ss(hsh(seg, row, q[2] + 3.0f) * 1.6f - 0.4f)
    }

    private fun shapewave(x: Float, y: Float, d: Float): Float {
        var dx = x - q[2]; var dy = y - q[3]
        if (q[7] > 0.5f) return 0.5f + 0.5f * sin((len(dx, dy) / q[0] - q[1]) * 6.2831855f)
        return 0.5f + 0.5f * sin(((dx * q[4] + dy * q[5]) / q[0] - q[1]) * 6.2831855f)
    }

    private fun swell(x: Float, y: Float) {
        var k0 = cl(x * q[9] + y * q[10] + q[11])
        var g = 1.0f
        if (q[6] > 0.0f) g = mx(1.0f, cl((x - q[12]) / q[13]), q[6])
        if (q[6] < 0.0f) g = mx(1.0f, 1.0f - cl((x - q[12]) / q[13]), -q[6])
        var k = q[0] * k0 * g
        if (q[4] < 0.5f || q[4] > 1.5f) {
            ox = -k * (crest(q[3], y / q[1] + q[2]) + q[5] * crest(0.0f, y / q[1] * 2.3f - q[2] + 0.2f))
            li = li + k0 * g * crest(q[3], y / q[1] + q[2] + 0.25f)
        }
        if (q[4] > 0.5f) {
            oy = -k * (crest(q[3], x / q[1] + q[2] + 0.175f) + q[5] * crest(0.0f, x / q[1] * 2.3f - q[2] + 0.4f))
            li = li + k0 * g * crest(q[3], x / q[1] + q[2] + 0.425f)
        }
        li = li * q[8]
    }

    private fun push(x: Float, y: Float) {
        var lx = x - q[6]; var ly = y - q[7]
        var u = (lx * q[10] + ly * q[11]) / q[1] / q[12]; var v = (ly * q[10] - lx * q[11]) / q[1]
        var dx = x - q[4]; var dy = y - q[5]; var l = max(1.0f, len(dx, dy))
        var px = 0.0f; var py = 0.0f; var ph = q[2]
        if (q[3] < 0.5f) { px = sin(6.2831855f * v + ph); py = cos(6.2831855f * u + ph) }
        else if (q[3] < 1.5f) {
            var ca = cos(ph) * 1.5f; var sa = sin(ph) * 1.5f
            px = fbm(u + ca, v + sa, 3.0f) * 2.0f - 1.0f; py = fbm(u + 11.0f + ca, v - 7.0f + sa, 9.0f) * 2.0f - 1.0f
        }
        else if (q[3] < 2.5f) { px = 1.0f; if (sin(6.2831855f * v + ph) < 0.0f) px = -1.0f }
        else if (q[3] < 3.5f) { px = sin(6.2831855f * l / q[1] - ph); if (q[14] < 0.5f) { py = px * dy / l; px = px * dx / l; } }
        else if (q[3] < 4.5f) { px = -1.0f; if (fr((floor(u + ph / 6.2831855f) + floor(v)) * 0.5f) < 0.25f) px = 1.0f }
        else if (q[3] < 5.5f) { var s = cos(ph); px = (fr(u) - 0.5f) * 2.0f * s; py = (fr(v) - 0.5f) * 2.0f * s }
        else { px = sin(ang(dy, dx) * 6.2831855f * q[13] + ph); if (q[14] < 0.5f) { py = px * dx / l; px = -px * dy / l; } }
        if (q[15] > 0.0f) {
            var cc = cos(ph) * 0.6f; var cs = sin(ph) * 0.6f
            px = px + q[15] * (fbm(u * 4.0f + cc, v * 4.0f + cs, 21.0f) * 2.0f - 1.0f); py = py + q[15] * (fbm(u * 4.0f + 5.0f + cc, v * 4.0f + cs, 27.0f) * 2.0f - 1.0f)
        }
        var b = 1.0f
        if (q[17] > 0.0f) b = 1.0f - ss((abs(ly / q[19] - q[18]) - q[17] * 0.5f) / 0.06f)
        if (q[14] < 0.5f) { ox = (px * q[8] - py * q[9]) * q[0] * b; oy = (px * q[9] + py * q[8]) * q[0] * b }
        else if (q[14] < 1.5f) { ox = -dy / l * px * q[0] * b; oy = dx / l * px * q[0] * b }
        else { ox = dx / l * px * q[0] * b; oy = dy / l * px * q[0] * b }
        li = q[16] * b * (px * 0.6f + py * 0.4f)
    }

    private fun ripple(x: Float, y: Float) {
        var far = max(0.0f, (x - q[5]) * q[3] + (y - q[6]) * q[4])
        var k = q[0] * cl(far / q[7] + 0.15f) * sin((far / q[1] - q[2]) * 6.2831855f + 0.6f * sin((far / q[1] * 0.37f + q[2]) * 6.2831855f))
        ox = -q[4] * k; oy = q[3] * k
        li = k / max(q[0], 0.01f) * q[8]
    }

    private fun boil(x: Float, y: Float) {
        ox = (vnoise(x / q[1], y / q[1], q[2]) - 0.5f) * 2.0f * q[0]
        oy = (vnoise(x / q[1], y / q[1], q[2] + 31.0f) - 0.5f) * 2.0f * q[0]
    }
}
