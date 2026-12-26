@file:Suppress("VARIABLE_NEVER_READ", "ASSIGNED_VALUE_IS_NEVER_READ")

package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.BgStyles.GLOW
import com.subspace.stickerlab.anim.BgStyles.CYCLE
import com.subspace.stickerlab.anim.BgStyles.GRAD
import com.subspace.stickerlab.anim.BgStyles.T
import com.subspace.stickerlab.anim.BgStyles.TWO
import com.subspace.stickerlab.anim.BgStyles.ang
import com.subspace.stickerlab.anim.BgStyles.cl
import com.subspace.stickerlab.anim.BgStyles.dotAt
import com.subspace.stickerlab.anim.BgStyles.fr
import com.subspace.stickerlab.anim.BgStyles.len
import com.subspace.stickerlab.anim.BgStyles.s
import com.subspace.stickerlab.anim.BgStyles.sn
import com.subspace.stickerlab.anim.BgStyles.ss
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The fourth set of Background variations (after [extraStyles]): what was left of
 * docs/effect-ideas/08-background.md and no older variation could do with other settings.
 * Every one is the same code, line by line, as its shader in [GpuBgNew], random numbers
 * included, so both renderers draw the same picture: change them together.
 */
internal object BgNew {
    // ---- the shaders' random numbers and noise ([GpuPorts.NOISE]) -----------------------------------
    private fun fract(v: Float) = v - floor(v)
    fun hsh(a: Float, b: Float, s: Float): Float {
        var x = fract(a * 0.1031f); var y = fract(b * 0.1030f); var w = fract(s * 0.0973f)
        val k = x * (y + 33.33f) + y * (w + 33.33f) + w * (x + 33.33f)
        x += k; y += k; w += k
        return fract((x + y) * w)
    }
    fun vnoise(x: Float, y: Float, s: Float): Float {
        val x0 = floor(x); val y0 = floor(y); val fx = x - x0; val fy = y - y0
        val ux = fx * fx * (3f - 2f * fx); val uy = fy * fy * (3f - 2f * fy)
        val a = hsh(x0, y0, s); val b = hsh(x0 + 1f, y0, s); val c = hsh(x0, y0 + 1f, s); val e = hsh(x0 + 1f, y0 + 1f, s)
        return a + (b - a) * ux + (c - a) * uy + (a - b - c + e) * ux * uy
    }
    fun fbm(x: Float, y: Float, s: Float, oct: Int): Float {
        var sum = 0f; var amp = 0.5f; var f = 1f; var tot = 0f
        for (i in 0 until oct) { sum += amp * vnoise(x * f + i * 17.3f, y * f - i * 9.1f, s + i); tot += amp; amp *= 0.5f; f *= 2.03f }
        return sum / tot
    }
    fun flow(x: Float, y: Float, p: Float, dx: Float, dy: Float, s: Float, oct: Int): Float {
        val q = fr(p)
        if (q == 0f) return fbm(x, y, s, oct)
        val v = (1f - q) * fbm(x + q * dx, y + q * dy, s, oct) + q * fbm(x + (q - 1f) * dx, y + (q - 1f) * dy, s, oct)
        return cl(0.5f + (v - 0.5f) / sqrt((1f - q) * (1f - q) + q * q))
    }

    // ---- helpers, as in the shaders -----------------------------------------------------------------
    fun mdd(v: Float, m: Float): Float { return v - floor(v / m) * m }
    fun mxx(a: Float, b: Float, k: Float): Float { return a + (b - a) * cl(k) }
    fun dii(v: Float): Float { return 0.5f - abs(fr(v) - 0.5f) }
    fun fil(sd: Float): Float { return cl(0.5f - sd * 14.0f) }
    fun lin(dist: Float, w: Float): Float { return cl(0.5f + (w - dist) * max(14.0f, 0.6f / max(w, 0.012f))) }
    fun nseg(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        var dx = bx - ax; var dy = by - ay
        var k = cl(((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy + 0.000001f))
        return len(px - ax - dx * k, py - ay - dy * k)
    }
    fun nbox(x: Float, y: Float, bx: Float, by: Float, r: Float): Float {
        var qx = abs(x) - bx + r; var qy = abs(y) - by + r
        return len(max(qx, 0.0f), max(qy, 0.0f)) + min(max(qx, qy), 0.0f) - r
    }
    fun nvor(x: Float, y: Float, p: Float, s: Float, mode: Float, mv: Float): Float {
        var ix = floor(x); var iy = floor(y)
        var f1 = 9.0f; var f2 = 9.0f; var id = 0.0f
        for (j in -1..1) {
            for (i in -1..1) {
                var cx = ix + i.toFloat(); var cy = iy + j.toFloat()
                var h1 = hsh(cx, cy, s); var h2 = hsh(cx, cy, s + 31.0f)
                var px = cx + 0.5f + (h1 - 0.5f) * 0.5f + mv * sin(T * (p + h1))
                var py = cy + 0.5f + (h2 - 0.5f) * 0.5f + mv * cos(T * (p + h2))
                var dd = len(x - px, y - py)
                if (dd < f1) { f2 = f1; f1 = dd; id = hsh(cx, cy, s + 77.0f); } else { if (dd < f2) { f2 = dd; } }
            }
        }
        if (mode < 0.5f) { return f1 }
        if (mode < 1.5f) { return f2 - f1 }
        return id
    }
    fun nheart(x: Float, y: Float): Float {
        var ax = abs(x)
        if (y + ax > 1.0f) { return len(ax - 0.25f, y - 0.75f) - 0.35355f }
        var m = max(ax + y, 0.0f) * 0.5f
        var dd = sqrt(min(ax * ax + (y - 1.0f) * (y - 1.0f), (ax - m) * (ax - m) + (y - m) * (y - m)))
        if (ax < y) { return -dd }
        return dd
    }
    fun step01(a: Float, v: Float): Float { return cl(0.5f + (v - a) * 40.0f) }
    fun rnd(a: Float, b: Float, s: Float): Float { return hsh(a, b, s) }

    fun add() = with(BgStyles) {
        cat = 16
        s("Layered hills", GRAD, 0xFFFFE3B8, 0xFFE07A3A, 0xFF5A1E1A) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var v = 0.04f
            for (i in 0 until 7) {
                var f = i.toFloat()
                var k = 0.55f - 0.05f * f
                var e = -1.25f + f * 0.42f + 0.15f * sin(T * (x * k + f * 0.37f + z * 0.13f + p)) + 0.06f * sin(T * (x * k * 2.0f + f * 0.61f + p))
                e = e + 0.16f * d * abs(fr(x * k * 3.0f + f * 0.29f + p) * 2.0f - 1.0f) * (0.5f + 0.5f * sin(f * 2.4f))
                if (y > e) { v = mxx(v - 0.13f * exp((e - y) * 1.0f), (f + 1.0f) / 7.0f + 0.09f * exp((e - y) * 9.0f), (y - e) * 40.0f); }
                else { v = v + 0.1f * exp((y - e) * 9.0f) * (f + 1.0f) / 7.0f; }
            }
            return@s v
        }
        cat = 17
        s("Waveform ridges", TWO, 0xFF08080C, 0xFFFFFFFF, 0xFFFFFFFF) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var v = 0.0f
            for (i in 0 until 16) {
                var f = i.toFloat()
                var env = exp(-x * x * (2.2f - 1.6f * d))
                var w = 0.5f + 0.25f * sin(T * (x * 0.9f + f * 0.31f + p)) + 0.2f * sin(T * (x * 1.7f - f * 0.23f - p)) + 0.18f * sin(T * (x * 3.1f + f * 0.57f + 2.0f * p)) + 0.1f * sin(T * (x * 5.3f + f * 0.17f - 3.0f * p))
                var e = -1.25f + f * 0.19f - env * max(w, 0.0f) * 0.42f
                if (y > e - 0.02f) { v = cl(1.4f - abs(y - e) * 32.0f); }
            }
            return@s v
        }
        cat = 16
        s("Swaying reeds", GRAD, 0xFF04222B, 0xFF1F7A5A, 0xFFB8F0A0) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var v = 0.12f + 0.3f * sn(x * 0.45f + y * 0.12f + 0.1f * sin(T * p)) * ss(1.6f, -1.6f, y)
            for (i in 0 until 3) {
                var f = i.toFloat()
                var u = x * (2.6f - 0.6f * f) + f * 0.4f + (0.12f + 0.3f * (1.8f - y) * 0.3f) * sin(T * (p + y * 0.22f + f * 0.31f))
                var id = floor(u); var r = rnd(id, f, z)
                var top = -1.9f + 2.2f * r * (1.0f - d * 0.6f)
                var w = (0.1f + 0.1f * r) * ss(top, top + 1.4f, y) + 0.05f * sn(y * 2.0f + r * 7.0f) * ss(top, top + 0.8f, y)
                var lx = fr(u) - 0.5f + (r - 0.5f) * 0.4f
                var on = lin(abs(lx), w - 0.03f) * ss(top, top + 0.1f, y)
                v = mxx(v, 0.3f + 0.2f * f + 0.25f * r - 0.9f * lx * 0.5f, on)
            }
            return@s v
        }
        cat = 16
        s("Birch trunks", GRAD, 0xFF26332C, 0xFF8FA88C, 0xFFFFFFFF) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var v = 0.25f + 0.2f * sn(x * 0.3f + y * 0.1f)
            for (i in 0 until 3) {
                var f = i.toFloat(); var n = 1.0f + f
                var u = x * (2.0f - 0.45f * f) + n * p + f * 0.35f
                var id = mdd(floor(u), n) + f * 7.0f; var r = rnd(id, f, z)
                var lx = fr(u) - 0.5f + (r - 0.5f) * 0.3f + 0.02f * sin(y * 3.0f + r * 9.0f)
                var w = 0.13f + 0.05f * f
                var bark = 0.95f - 0.35f * cl(lx / w) - 0.2f * (2.0f - f) * 0.5f
                var my = y * (4.0f + 3.0f * d); var row = floor(my); var q = rnd(id, row, z + 3.0f)
                var mark = lin(abs(fr(my) - 0.5f), 0.12f) * lin(abs(lx - (rnd(id, row, z + 5.0f) - 0.5f) * w * 2.0f), w * 0.7f * q)
                if (q > 0.45f) { bark = mxx(bark, 0.0f, mark); }
                v = mxx(v, bark, lin(abs(lx), w))
            }
            return@s v
        }
        cat = 16
        s("Field rows", GRAD, 0xFF2E1A47, 0xFF8E5BD0, 0xFFFFE3C0) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var hz = -0.55f + 0.05f * sin(T * x * 0.2f)
            if (y < hz) { return@s 0.72f + 0.28f * ss(hz, hz - 1.0f, y); }
            var q = 1.0f / (y - hz + 0.06f)
            var u = x * q * (0.7f + 0.6f * d)
            var row = sn(u)
            var tuft = sn(q * 1.4f + 2.0f * p + rnd(floor(u + 0.25f), 1.0f, z)) * sn(q * 3.7f + 4.0f * p + 0.3f)
            var v = 0.08f + 0.5f * row * (0.65f + 0.35f * tuft) + 0.1f * vnoise(u * 9.0f, q * 5.0f, z) * row
            return@s mxx(v, 0.72f, ss(3.0f, 14.0f, q))
        }
        cat = 16
        s("Flower meadow", GRAD, 0xFF1E4D2B, 0xFF6FB04E, 0xFFE0242B) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var wind = 0.12f * sin(T * (p + x * 0.25f + y * 0.1f))
            var v = 0.12f + 0.3f * vnoise(x * 11.0f + wind * 6.0f, y * 3.0f, z) + 0.12f * sn(x * 0.4f + y * 0.2f + p)
            for (i in 0 until 2) {
                var f = i.toFloat()
                var gx = (x + wind) * (2.3f - 0.8f * f) + f * 0.5f; var gy = y * (2.3f - 0.8f * f) + f * 0.3f
                var r = rnd(floor(gx), floor(gy), z + f)
                var lx = fr(gx) - 0.5f + (r - 0.5f) * 0.4f; var ly = fr(gy) - 0.5f + (rnd(floor(gx), floor(gy), z + 9.0f + f) - 0.5f) * 0.4f
                var dd = dotAt(lx, ly, 0.13f + 0.12f * d)
                var on = lin(dd, 0.13f + 0.12f * d) * ss(0.25f, 0.3f, r)
                v = mxx(v, 0.86f + 0.14f * r - 0.86f * lin(len(lx, ly), 0.05f), on)
            }
            return@s v
        }
        cat = 16
        s("Tide pool", GRAD, 0xFF2B2A33, 0xFF1FA3B5, 0xFFE8FFF5) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var wob = 0.03f * sin(T * (p + x + y))
            var e = nvor(x * 0.8f, y * 0.8f, 0.0f, z, 1.0f, 0.0f); var id = nvor(x * 0.8f, y * 0.8f, 0.0f, z, 2.0f, 0.0f)
            var ca = 1.0f - nvor(x * 2.2f + wob, y * 2.2f, p, z + 5.0f, 0.0f, 0.3f)
            var water = 0.42f + 0.55f * cl(ca) * cl(ca) * cl(ca) * (0.6f + 0.8f * d)
            var rock = 0.02f + 0.3f * vnoise(x * 5.0f, y * 5.0f, z) * cl(e * 3.0f)
            var isRock = ss(0.5f, 0.52f, id) * ss(0.06f, 0.14f, e)
            var v = mxx(water, rock, isRock)
            for (i in 0 until 4) {
                var f = i.toFloat(); var a = T * (p + f * 0.27f)
                var fx = 1.1f * sin(a) + 0.5f * sin(f * 3.0f); var fy = 0.8f * sin(2.0f * a + f) + 0.4f * cos(f * 2.0f)
                v = mxx(v, 1.0f, lin(len((x - fx) * 0.6f, y - fy), 0.04f) * (1.0f - isRock))
            }
            return@s v
        }
        cat = 16
        s("Beach foam", GRAD, 0xFFE8C992, 0xFF4FB8C9, 0xFFFFFFFF) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var e = 0.1f + 0.4f * sin(T * p) + 0.1f * sin(T * (x * 0.4f + 0.2f)) + 0.05f * sin(T * (x * 1.1f + p))
            var lace = vnoise(x * 7.0f, y * 7.0f, z)
            var v = 0.03f + 0.05f * vnoise(x * 20.0f, y * 20.0f, z) + 0.12f * ss(0.75f, 0.0f, y - e)
            var gx = x * 0.9f; var gy = y * 0.9f; var r = rnd(floor(gx), floor(gy), z)
            var lx = fr(gx) - 0.5f + (r - 0.5f) * 0.4f; var ly = fr(gy) - 0.5f
            if (r > 0.5f) { v = mxx(v, 0.3f - 0.2f * lin(abs(len(lx, ly) - 0.06f), 0.02f), lin(len(lx, ly), 0.13f)); }
            if (y < e) { v = 0.62f - 0.12f * cl(e - y) + 0.08f * sn(y * 2.0f + 0.2f * sin(T * (x * 0.6f)) + p); }
            var foam = max(lin(abs(y - e), 0.05f + 0.08f * lace), lin(abs(y - e + 0.4f + 0.05f * sin(T * x * 0.8f)), 0.09f * lace * (0.5f + d)))
            return@s mxx(v, 1.0f, foam)
        }
        cat = 16
        s("Moonlit snow", GRAD, 0xFF0E1B3D, 0xFF6F9BD8, 0xFFFFFFFF) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var dr = fbm(x * 0.5f, y * 1.2f, z, 3)
            var sh = flow(x * 0.45f, y * 0.7f, p, 1.0f, 0.0f, z + 9.0f, 3)
            var v = 0.35f + 0.45f * dr - 0.32f * ss(0.42f, 0.62f, sh)
            var gx = x * 6.0f; var gy = y * 6.0f; var r = rnd(floor(gx), floor(gy), z)
            var r2 = rnd(floor(gx), floor(gy), z + 3.0f)
            if (r > 0.9f - 0.4f * d) { v = v + exp(-len(fr(gx) - 0.2f - 0.6f * r2, fr(gy) - 0.2f - 0.6f * fr(r2 * 9.0f)) * (10.0f + 14.0f * fr(r * 31.0f))) * sn(2.0f * p + r * 17.0f) * 1.2f; }
            return@s v
        }
        cat = 16
        s("Glowing jellies", GLOW, 0xFF020817, 0xFF1E6FD9, 0xFFD9F7FF) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var v = 0.16f + 0.12f * sn(y * 0.2f + 0.3f)
            for (i in 0 until 2) {
                var f = i.toFloat()
                var gx = x * (0.75f + 0.45f * f) + 0.5f * f; var gy = y * (0.55f + 0.3f * f) + 2.0f * p + 0.5f * mdd(floor(gx), 2.0f) + 0.2f * rnd(floor(gx), 3.0f, z)
                var r = rnd(floor(gx), mdd(floor(gy), 2.0f), z + f)
                var pu = 0.5f + 0.5f * sin(T * (2.0f * p + r))
                var lx = fr(gx) - 0.5f + (r - 0.5f) * 0.3f + 0.03f * sin(T * (p + r)); var ly = fr(gy) - 0.35f
                var bw = 0.21f + 0.05f * pu; var bh = 0.19f - 0.04f * pu
                var bell = len(lx / bw, ly / bh)
                if (ly < 0.03f) { v = max(v, (1.0f - 0.45f * f) * (0.55f + 0.4f * bell * bell) * lin(bell, 1.0f) + 0.4f * exp(-max(bell - 1.0f, 0.0f) * 3.0f)); }
                var ten = 0.0f
                for (k in 0 until 4) { ten = max(ten, lin(abs(lx - (k.toFloat() - 1.5f) * bw * 0.45f - 0.035f * sin(T * (ly * 2.5f - 2.0f * p + k.toFloat() * 0.2f))), 0.014f)); }
                if (ly > 0.0f) { v = max(v, ten * cl(1.15f - ly / (0.3f + 0.25f * d)) * (0.9f - 0.35f * f)); }
            }
            var sx = x * 4.0f; var sy = y * 4.0f + 1.0f * p; var q = rnd(floor(sx), mdd(floor(sy), 1.0f) + 40.0f, z)
            return@s max(v, 0.7f * exp(-len(fr(sx) - 0.2f - 0.6f * q, fr(sy) - 0.5f) * 16.0f) * sn(p + q))
        }
        cat = 23
        s("Storm billows", GRAD, 0xFF17131C, 0xFF6B5563, 0xFFFF9A3D) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var a = flow(x * 0.7f, y * 0.7f, p, 0.0f, 1.0f, z, 4)
            var b = flow(x * 1.6f + a * 1.5f, y * 1.6f, p, 0.0f, 1.0f, z + 7.0f, 3)
            var puff = 1.0f - abs(b * 2.0f - 1.0f)
            var v = 0.02f + 0.62f * a * (0.5f + 0.7f * puff) + 0.12f * ss(1.6f, -1.6f, y)
            var st = floor(fr(p) * 12.0f); var on = ss(0.6f, 0.62f, rnd(st, 3.0f, z)) * cl(d * 3.0f)
            var pth = abs(x - (rnd(st, 5.0f, z) - 0.5f) * 2.4f - 0.5f * (vnoise(y * 2.5f, st, z) - 0.5f) - 0.2f * (vnoise(y * 8.0f, st, z + 2.0f) - 0.5f))
            return@s v + on * (lin(pth, 0.012f) + 0.35f * exp(-pth * 4.0f))
        }
        cat = 16
        s("Palm leaves", GRAD, 0xFF0B2B22, 0xFF2E8B57, 0xFFD8F28A) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var v = 0.05f + 0.1f * sn(x * 0.5f + y * 0.4f)
            for (i in 0 until 4) {
                var f = i.toFloat()
                var gx = x * 0.8f + f * 0.53f; var gy = y * 0.8f + f * 0.37f
                var r = rnd(floor(gx), floor(gy), z + f)
                var lx = fr(gx) - 0.5f; var ly = fr(gy) - 0.5f
                var a0 = r * T + 0.12f * sin(T * (p + r))
                var ca = cos(a0); var sa = sin(a0)
                var ux = lx * ca + ly * sa + 0.18f; var uy = ly * ca - lx * sa
                var a = ang(ux, uy) - 0.5f; var rr = len(ux, uy)
                var fing = abs(sin(a * T * (6.0f + 5.0f * d) + 1.5708f))
                var rim = 0.62f * (0.45f + 0.55f * sqrt(fing)) * ss(0.42f, 0.3f, abs(a))
                var on = lin(rr, rim) * step01(0.02f, rim)
                v = mxx(v, 0.22f + 0.13f * f + 0.4f * rr * fing + 0.12f * sn(x * 0.3f - p), on * step01(rr, 0.49f))
            }
            return@s v
        }
        cat = 22
        s("Sushi conveyor", GRAD, 0xFF3B4252, 0xFFE85D3F, 0xFFFFFFFF) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var gy = y * 1.05f; var row = floor(gy); var way = 1.0f - 2.0f * mdd(row, 2.0f)
            var gx = x * 1.05f + way * 2.0f * p; var id = rnd(mdd(floor(gx), 2.0f), row, z)
            var lx = fr(gx) - 0.5f; var ly = fr(gy) - 0.5f
            var v = 0.03f + 0.08f * lin(dii(gx * 4.0f), 0.06f)
            v = mxx(v, 0.18f, lin(abs(abs(ly) - 0.49f), 0.015f))
            var dd = len(lx, ly)
            v = mxx(v, 0.86f, lin(dd, 0.41f)); v = mxx(v, 0.55f + 0.25f * id, lin(abs(dd - 0.37f), 0.015f)); v = mxx(v, 0.95f, lin(dd, 0.3f))
            if (id < 0.5f) {
                v = mxx(v, 0.8f, fil(nbox(lx, ly + 0.02f, 0.23f, 0.11f, 0.06f)))
                v = mxx(v, 0.5f + 0.3f * lin(dii(lx * 9.0f + ly * 4.0f), 0.12f), fil(nbox(lx, ly - 0.03f, 0.25f, 0.09f, 0.07f)))
            } else {
                for (i in 0 until 2) {
                    var ex = lx - 0.13f + 0.26f * i.toFloat(); var q = len(ex, ly)
                    v = mxx(v, 0.0f, lin(q, 0.13f)); v = mxx(v, 1.0f, lin(q, 0.1f)); v = mxx(v, 0.5f, lin(q, 0.04f + 0.03f * d))
                }
            }
            return@s v
        }
        cat = 22
        s("Wrapped sweets", GRAD, 0xFFFFE3EE, 0xFFFF4F8B, 0xFF5B2A86) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var gx = x * 1.15f; var col = floor(gx); var gy = y * 1.15f - 2.0f * p + 0.5f * mdd(col, 2.0f)
            var r = rnd(col, mdd(floor(gy), 2.0f), z)
            var lx = fr(gx) - 0.5f; var ly = fr(gy) - 0.5f
            var a = r * T + 0.35f * sin(T * (p + r)); var ca = cos(a); var sa = sin(a)
            var ux = lx * ca + ly * sa; var uy = ly * ca - lx * sa
            var v = 0.0f; var ax = abs(ux)
            var wing = min(lin(abs(uy), (ax - 0.15f) * 0.75f), lin(ax, 0.39f + 0.02f * sin(uy * 60.0f)))
            v = mxx(v, 0.45f + 0.35f * sn(uy * 14.0f), wing * step01(0.15f, ax))
            var dd = len(ux, uy)
            var body = 0.5f + 0.5f * lin(dii((ux + uy) * (3.0f + 4.0f * d) + r), 0.24f)
            return@s mxx(v, mxx(body, 0.12f, lin(len(ux + 0.07f, uy + 0.08f), 0.035f)), lin(dd, 0.2f))
        }
        cat = 22
        s("Taco confetti", GRAD, 0xFFFFF3D6, 0xFFE9A23B, 0xFF3C8D3A) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var gx = x * 1.0f; var col = floor(gx); var gy = y * 1.0f - 2.0f * p + 0.5f * mdd(col, 2.0f)
            var r = rnd(col, mdd(floor(gy), 2.0f), z)
            var lx = fr(gx) - 0.5f; var ly = fr(gy) - 0.5f
            var a = (r - 0.5f) * 1.6f + 0.4f * sin(T * (p + r)); var ca = cos(a); var sa = sin(a)
            var ux = lx * ca + ly * sa; var uy = ly * ca - lx * sa + 0.12f
            var v = 0.0f
            var cx = x * 5.0f; var cy = y * 5.0f - 5.0f * p; var q = rnd(floor(cx), mdd(floor(cy), 5.0f), z + 4.0f)
            if (q > 0.86f - 0.2f * d) { v = mxx(v, 0.5f + 0.5f * fr(q * 40.0f), fil(nbox(fr(cx) - 0.5f, fr(cy) - 0.5f, 0.18f, 0.18f, 0.05f))); }
            var rr = len(ux, uy); var up = step01(-0.02f, uy)
            var frill = lin(rr, 0.33f + 0.03f * sin(ang(ux, uy) * T * 14.0f))
            v = mxx(v, 0.95f, frill * up)
            var shell = lin(len(ux, uy - 0.03f), 0.3f) * step01(0.0f, uy)
            return@s mxx(v, 0.45f + 0.13f * vnoise(ux * 30.0f, uy * 30.0f, z), shell)
        }
        cat = 22
        s("Dumpling baskets", GRAD, 0xFF7A3B1E, 0xFFD9A45B, 0xFFFFF8EA) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var gy = y * 0.95f; var row = floor(gy); var gx = x * 0.95f + 0.5f * mdd(row, 2.0f)
            var lx = fr(gx) - 0.5f; var ly = fr(gy) - 0.5f; var r = rnd(floor(gx), row, z)
            var dd = len(lx, ly)
            var v = 0.06f + 0.1f * lin(dii(y * 3.0f), 0.04f)
            v = mxx(v, 0.42f + 0.14f * sn(ang(lx, ly) * 24.0f), lin(dd, 0.47f)); v = mxx(v, 0.2f, lin(abs(dd - 0.4f), 0.012f))
            v = mxx(v, 0.34f + 0.12f * lin(dii(lx * 14.0f), 0.2f), lin(dd, 0.385f))
            for (i in 0 until 3) {
                var a = T * (i.toFloat() / 3.0f + r); var ux = lx - 0.19f * cos(a); var uy = ly - 0.19f * sin(a); var q = len(ux, uy)
                var fold = 0.88f + 0.12f * sn(ang(ux, uy) * 9.0f + q * 3.0f) - 0.3f * lin(q, 0.03f)
                v = mxx(v, fold, lin(q, 0.15f))
            }
            return@s mxx(v, 1.0f, (0.2f + 0.5f * d) * ss(0.5f, 0.75f, flow(x * 1.1f, y * 1.1f, p, 0.0f, 2.0f, z, 3)))
        }
        cat = 22
        s("Popcorn", GRAD, 0xFFC8102E, 0xFFF2B84B, 0xFFFFFBEA) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var v = 0.08f * lin(dii(x * 1.5f), 0.24f) * 2.0f
            for (i in 0 until 2) {
                var f = i.toFloat()
                var gx = x * (1.7f - 0.5f * f) + 0.4f * f; var col = floor(gx)
                var q0 = rnd(col, f, z); var gy = y * (1.3f - 0.4f * f) + 2.0f * p + q0
                var r = rnd(col, mdd(floor(gy), 2.0f), z + 3.0f + f)
                var lx = fr(gx) - 0.5f + 0.06f * sin(T * (p + r)); var ly = fr(gy) - 0.5f + 0.1f * abs(sin(T * (p + r)))
                var a = r * T + T * p; var ca = cos(a); var sa = sin(a); var ux = lx * ca + ly * sa; var uy = ly * ca - lx * sa
                var s = 0.7f + 0.5f * d
                var dd = min(min(len(ux - 0.11f * s, uy) - 0.12f * s, len(ux + 0.1f * s, uy + 0.05f * s) - 0.13f * s), min(len(ux, uy - 0.11f * s) - 0.11f * s, len(ux + 0.02f, uy + 0.13f * s) - 0.1f * s))
                var shade = 0.97f - 0.3f * lin(len(ux, uy), 0.045f) - 0.22f * ss(-0.05f, 0.0f, dd)
                v = mxx(v, shade, fil(dd))
            }
            return@s v
        }
        cat = 22
        s("Pancake flip", GRAD, 0xFF8FC9E8, 0xFFC77B30, 0xFFFFE29A) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var gy = y * 1.0f; var row = floor(gy); var gx = x * 1.0f + 0.5f * mdd(row, 2.0f)
            var r = rnd(floor(gx), row, z); var q = fr(p + r)
            var fl = ss(0.3f, 0.7f, q); var co = cos(T * 0.5f * fl * 2.0f); var up = sin(T * 0.5f * fl)
            var lx = fr(gx) - 0.5f; var ly = fr(gy) - 0.45f + 0.16f * up
            var sq = max(abs(co), 0.12f); var th = 0.05f
            var v = 0.03f + 0.1f * lin(len(lx, (fr(gy) - 0.75f) * 3.0f), 0.3f - 0.1f * up)
            var edge = lin(len(lx, (ly - th) / sq), 0.33f); var face = len(lx, ly / sq)
            v = mxx(v, 0.42f, edge)
            var top = 0.72f + 0.12f * vnoise(lx * 14.0f + r * 30.0f, ly * 14.0f, z) - 0.2f * ss(0.24f, 0.33f, face)
            v = mxx(v, top, lin(face, 0.33f))
            if (co > 0.0f) { v = mxx(v, 1.0f, fil(nbox(lx, ly / sq, 0.05f + 0.06f * d, 0.05f + 0.06f * d, 0.02f))); }
            return@s v
        }
        cat = 22
        s("Latte art", GRAD, 0xFF4A2614, 0xFFB97A45, 0xFFFFF1DC) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var wob = 0.04f * sin(T * (p + y * 0.5f))
            var hd = nheart((x + wob) * 0.62f, -y * 0.62f + 0.5f)
            var ringy = sn(hd * (2.5f + 3.0f * d) + 0.25f - p)
            var v = mxx(0.42f, 1.0f, ss(0.42f, 0.58f, ringy) * ss(0.75f, 0.45f, hd))
            var dd = len(x, y)
            v = v - 0.25f * ss(1.2f, 1.55f, dd)
            v = mxx(v, 1.0f, lin(abs(dd - 1.62f), 0.07f)) 
            if (dd > 1.7f) { v = 0.12f + 0.12f * vnoise(x * 1.5f, y * 12.0f, z); }
            return@s v
        }
        cat = 22
        s("Macaroni", GRAD, 0xFF2A6F97, 0xFFF2A922, 0xFFFFE9A8) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var v = 0.02f
            for (i in 0 until 2) {
                var f = i.toFloat()
                var gx = x * 1.25f + 0.5f * f; var col = floor(gx); var gy = y * 1.25f - 2.0f * p + 0.5f * f + 0.3f * mdd(col, 2.0f)
                var r = rnd(col, mdd(floor(gy), 2.0f), z + f); var a = T * (r + p)
                var lx = fr(gx) - 0.5f; var ly = fr(gy) - 0.5f; var ca = cos(a); var sa = sin(a)
                var ux = lx * ca + ly * sa; var uy = ly * ca - lx * sa + 0.1f
                var w = 0.06f + 0.04f * d; var ring = abs(len(ux, uy) - 0.2f)
                var dd = ring
                if (uy < 0.0f) { dd = len(abs(ux) - 0.2f, uy); }
                var hole = lin(len(ux - 0.2f, uy * 2.0f), w * 0.5f)
                v = mxx(v, mxx(0.55f + 0.45f * cl(1.0f - ring / w), 0.35f, hole), lin(dd, w))
            }
            return@s v
        }
        cat = 22
        s("Pretzels", GRAD, 0xFFF6E3C0, 0xFFA65A22, 0xFFFFFFFF) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var gy = y * 0.95f; var row = floor(gy); var gx = x * 0.95f + 0.5f * mdd(row, 2.0f)
            var r = rnd(floor(gx), row, z); var a = 0.25f * sin(T * (p + r)) + (r - 0.5f) * 0.6f
            var lx = fr(gx) - 0.5f; var ly = fr(gy) - 0.5f; var ca = cos(a); var sa = sin(a)
            var ux = lx * ca + ly * sa; var uy = ly * ca - lx * sa
            var ax = abs(ux); var w = 0.022f + 0.026f * d
            var dd = abs(len((ax - 0.19f) * 0.9f, uy + 0.06f) - 0.17f)
            if (ax < 0.1f) { if (uy < 0.02f) { dd = 9.0f; } }
            dd = min(dd, nseg(ax, uy, 0.0f, -0.02f, 0.12f, -0.17f))
            dd = min(dd, nseg(ux, uy, 0.0f, 0.02f, 0.25f, 0.27f))
            dd = min(dd, nseg(ux, uy, 0.0f, 0.02f, -0.25f, 0.27f))
            if (uy > 0.0f) { dd = min(dd, abs(len(ux * 0.62f, uy) - 0.21f)); }
            var v = 0.02f + 0.1f * vnoise(x * 9.0f, y * 2.0f, z)
            v = mxx(v, 0.42f + 0.2f * cl(1.0f - dd / w), lin(dd, w))
            var sx = ux * 22.0f; var sy = uy * 22.0f; var q = rnd(floor(sx), floor(sy), z + r * 50.0f)
            if (q > 0.72f) { v = mxx(v, 1.0f, lin(dd, w * 0.7f) * lin(len(fr(sx) - 0.5f, fr(sy) - 0.5f), 0.26f)); }
            return@s v
        }
        cat = 22
        s("Jar shelf", GRAD, 0xFF3B2416, 0xFFE0334C, 0xFFFFE9B0) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var gx = x * 1.35f; var gy = y * 0.95f; var r = rnd(floor(gx), floor(gy), z)
            var lx = fr(gx) - 0.5f; var ly = fr(gy) - 0.5f
            var v = 0.03f + 0.07f * vnoise(x * 2.0f, y * 14.0f, z)
            v = mxx(v, 0.22f + 0.08f * vnoise(x * 3.0f, y * 24.0f, z), lin(abs(ly - 0.44f), 0.05f))
            var jar = nbox(lx, ly - 0.09f, 0.34f, 0.29f, 0.1f)
            var level = -0.1f + 0.12f * r + 0.02f * sin(T * (p + r + lx * 1.5f))
            var juice = 0.36f + 0.42f * r + 0.12f * sn(ly * 1.2f + lx - p)
            var gz = lx * 9.0f; var gb = ly * 9.0f + 3.0f * p; var q = rnd(floor(gz), mdd(floor(gb), 3.0f), z + 9.0f * r)
            if (q > 0.6f) { juice = mxx(juice, juice + 0.2f, lin(len(fr(gz) - 0.5f, fr(gb) - 0.5f), 0.1f + 0.25f * d * (q - 0.6f))); }
            var inn = juice
            if (ly < level) { inn = 0.18f; }
            v = mxx(v, inn, fil(jar))
            v = mxx(v, 0.85f, lin(abs(jar), 0.008f))
            v = mxx(v, 1.0f, fil(nbox(lx + 0.22f, ly - 0.08f, 0.025f, 0.16f, 0.025f)) * 0.8f)
            return@s mxx(v, 0.65f + 0.2f * lin(dii(lx * 16.0f), 0.2f), fil(nbox(lx, ly + 0.27f, 0.29f, 0.07f, 0.03f)))
        }
        cat = 15
        s("Yarn tangle", GRAD, 0xFF3A1B4D, 0xFFE85D9A, 0xFFFFD166) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var v = 0.06f
            for (i in 0 until 9) {
                var f = i.toFloat(); var a = f * 1.03f + 0.4f; var ca = cos(a); var sa = sin(a)
                var u = x * ca + y * sa; var w = y * ca - x * sa
                var c = u * 1.1f + f * 0.37f + (0.1f + 0.16f * d) * sin(T * (w * 0.4f + f * 0.3f + p))
                var s = fr(c) - 0.5f; var th = 0.075f
                var ply = 0.75f + 0.25f * sn(w * 7.0f + s * 9.0f)
                v = v - 0.12f * exp(-max(abs(s) - th, 0.0f) * 30.0f) * v
                v = mxx(v, (0.25f + 0.72f * fr(f * 0.382f)) * ply * (1.0f - 0.4f * abs(s) / th), lin(abs(s), th))
            }
            return@s v
        }
        cat = 15
        s("Sewing buttons", GRAD, 0xFF33272A, 0xFF3DA5C4, 0xFFFFE27A) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var v = 0.02f + 0.08f * vnoise(x * 4.0f, y * 4.0f, z)
            for (i in 0 until 2) {
                var f = i.toFloat(); var gx = x * 1.3f + 0.5f * f; var gy = y * 1.3f + 0.5f * f; var r = rnd(floor(gx), floor(gy), z + f)
                var a = r * T + 0.3f * sin(T * (2.0f * p + r)); var jx = 0.02f * sin(T * (3.0f * p + r)); var ca = cos(a); var sa = sin(a)
                var lx = fr(gx) - 0.5f + jx; var ly = fr(gy) - 0.5f; var ux = lx * ca + ly * sa; var uy = ly * ca - lx * sa
                var rr = 0.3f + 0.14f * d * r; var dd = len(lx, ly)
                v = v * (1.0f - 0.6f * exp(-max(dd - rr, 0.0f) * 16.0f))
                var base = 0.3f + 0.62f * r; var face = base - 0.16f * lin(abs(dd - rr * 0.72f), 0.018f) + 0.14f * cl(-(lx + ly) * 2.5f)
                face = mxx(face, 0.0f, lin(len(abs(ux) - 0.075f, abs(uy) - 0.075f), 0.035f))
                v = mxx(v, face, lin(dd, rr))
            }
            return@s v
        }
        cat = 15
        s("Stitched flowers", GRAD, 0xFFF4EBDD, 0xFFD9486E, 0xFF2F7D5B) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var v = 0.03f + 0.04f * sn(x * 14.0f) + 0.04f * sn(y * 14.0f)
            var gx = x * 0.9f; var gy = y * 0.9f; var r = rnd(floor(gx), floor(gy), z)
            var lx = fr(gx) - 0.5f; var ly = fr(gy) - 0.44f
            var stem = abs(lx - 0.05f * sin(ly * 7.0f + r * 6.0f))
            if (ly > 0.0f) { v = mxx(v, 0.95f, lin(stem, 0.016f) * lin(dii(ly * 9.0f), 0.38f)); }
            v = mxx(v, 0.85f + 0.15f * sn((lx + ly) * 16.0f), lin(len((abs(lx) - 0.1f) * 0.8f - (ly - 0.3f) * 0.5f, (ly - 0.3f) + (abs(lx) - 0.1f) * 0.6f), 0.045f))
            var grow = 0.78f + 0.22f * sin(T * (p + r)); var a = ang(lx, ly); var rr = len(lx, ly)
            var pet = grow * (0.14f + 0.13f * abs(cos(a * T * 2.5f + r * 6.0f))) * (0.8f + 0.5f * d)
            v = mxx(v, 0.4f + 0.22f * sn(a * 40.0f) + 0.1f * r, lin(rr, pet))
            return@s mxx(v, 0.12f + 0.2f * sn(lx * 22.0f) * sn(ly * 22.0f), lin(rr, 0.055f))
        }
        cat = 15
        s("Quilled paper", GRAD, 0xFFFFF7EC, 0xFFE8743B, 0xFF3B6FB5) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var v = 0.04f
            for (i in 0 until 2) {
                var f = i.toFloat(); var gx = x * 1.05f + 0.5f * f; var gy = y * 1.05f + 0.5f * f; var r = rnd(floor(gx), floor(gy), z + f)
                var lx = fr(gx) - 0.5f; var ly = fr(gy) - 0.5f; var a = ang(lx, ly); var rr = len(lx, ly)
                var rim = 0.36f + 0.1f * r * cos(a * T * floor(3.0f + 3.0f * r)) * 1.2f
                var turn = p; if (r > 0.5f) { turn = -p; }
                var coil = fr(rr * (9.0f + 9.0f * d) - a + turn)
                var strip = lin(abs(coil - 0.5f), 0.2f)
                v = v + 0.12f * exp(-max(rr - rim, 0.0f) * 18.0f)
                v = mxx(v, mxx(0.12f, 0.42f + 0.56f * fr(r * 7.0f), strip), lin(rr, rim))
                v = mxx(v, 0.42f + 0.56f * fr(r * 7.0f), lin(abs(rr - rim), 0.018f))
            }
            return@s v
        }
        cat = 17
        s("Server racks", GRAD, 0xFF0A0F1A, 0xFF1F6FEB, 0xFF7DFFC2) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var gx = x * 1.1f; var gy = y * 5.0f; var col = floor(gx); var row = floor(gy)
            var lx = fr(gx) - 0.5f; var ly = fr(gy) - 0.5f; var r = rnd(col, row, z)
            if (abs(lx) > 0.45f) { return@s 0.0f; }
            var v = 0.1f + 0.07f * r - 0.1f * lin(abs(abs(ly) - 0.47f), 0.03f)
            if (lx < 0.02f) { v = v - 0.07f * lin(dii(lx * 22.0f), 0.2f) * lin(abs(ly), 0.28f); }
            var sx = lx * 16.0f; var led = floor(sx); var st = floor(fr(p) * 12.0f)
            var b = rnd(col * 31.0f + led, row, z + st + 1.0f); var w = rnd(col * 31.0f + led, row, z + 90.0f)
            if (lx > 0.06f) { if (lx < 0.42f) {
                var dd = len(fr(sx) - 0.5f, ly * 3.1f)
                var on = step01(0.62f - 0.4f * d, b)
                v = v + (0.45f + 0.6f * w) * on * (lin(dd, 0.3f) + 0.5f * exp(-dd * 1.8f))
            } }
            return@s v
        }
        cat = 26
        s("Satellite orbits", GLOW, 0xFF030A1C, 0xFF2C7BE5, 0xFFE8FBFF) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var dd = len(x, y); var v = 0.12f
            if (dd < 0.75f) {
                var zz = sqrt(0.5625f - dd * dd); var lat = y / 0.75f; var lon = ang(zz, x)
                v = 0.35f + 0.12f * cl(-(x + y)) + 0.35f * lin(dii(lat * 3.0f), 0.06f) + 0.35f * lin(dii(lon * 12.0f + p), 0.07f)
                v = v + 0.25f * step01(0.55f, vnoise(lon * 8.0f + 20.0f, lat * 3.0f, z))
            }
            v = max(v, 0.7f * lin(abs(dd - 0.75f), 0.012f) + 0.45f * exp(-abs(dd - 0.75f) * 9.0f))
            for (i in 0 until 4) {
                var f = i.toFloat(); var a = f * 0.8f + 0.3f + z; var ca = cos(a); var sa = sin(a)
                var ux = x * ca + y * sa; var uy = (y * ca - x * sa) / (0.32f + 0.12f * f); var rr = 1.0f + 0.2f * f; var t0 = ang(ux, uy)
                var hid = 1.0f; if (uy < 0.0f) { if (dd < 0.75f) { hid = 0.0f; } }
                var dash = step01(0.45f, fr(t0 * (24.0f + 24.0f * d)))
                v = max(v, 0.62f * dash * hid * lin(abs(len(ux, uy) - rr) * 0.5f, 0.01f))
                var way = 1.0f; if (mdd(f, 2.0f) > 0.5f) { way = -1.0f; }
                var b = T * (way * (1.0f + mdd(f, 3.0f)) * p + f * 0.21f); var sx = rr * cos(b); var sy = rr * sin(b) * (0.32f + 0.12f * f)
                var qx = x - (sx * ca - sy * sa); var qy = y - (sx * sa + sy * ca); var front = 1.0f; if (sin(b) < 0.0f) { if (len(x, y) < 0.75f) { front = 0.0f; } }
                v = max(v, front * (exp(-len(qx, qy) * 14.0f) + lin(len(qx, qy), 0.035f)))
            }
            return@s v
        }
        cat = 17
        s("Neural net", GLOW, 0xFF070B1E, 0xFF7A3BFF, 0xFF9DF6FF) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var gx = x * 1.2f + 0.5f; var col = floor(gx); var lx = fr(gx); var gy = y * 1.5f
            var v = 0.1f
            for (j in -1..1) {
                for (k in -2..2) {
                    var a = floor(gy) + 0.5f + k.toFloat(); var b = a + j.toFloat()
                    var w = rnd(col * 7.0f + j.toFloat(), a, z); var off = 0.16f * sin(col * 2.0f); var off2 = 0.16f * sin((col + 1.0f) * 2.0f)
                    var dist = nseg(lx, gy, 0.0f, a + off, 1.0f, b + off2)
                    var wave = fr(col * 0.25f + lx * 0.25f - p + 0.3f * step01(0.6f, w))
                    v = max(v, (0.35f + 0.2f * w) * lin(dist, 0.012f + 0.01f * d) + 0.95f * exp(-wave * 14.0f) * exp(-dist * 34.0f) * step01(0.35f, w))
                }
            }
            for (i in 0 until 2) {
                var c = col + i.toFloat(); var ny = gy - 0.16f * sin(c * 2.0f); var id = rnd(c, floor(ny), z + 5.0f)
                var dd = len((lx - i.toFloat()) * 1.25f, fr(ny) - 0.5f); var hot = exp(-fr(c * 0.25f - p) * 6.0f)
                v = mxx(v, 0.55f + 0.45f * hot + 0.1f * id, lin(dd, 0.1f + 0.03f * hot)); v = max(v, (0.35f + 0.55f * hot) * exp(-max(dd - 0.1f, 0.0f) * 9.0f))
            }
            return@s v
        }
        cat = 17
        s("DNA ladders", GRAD, 0xFF0B1530, 0xFF2FA8C9, 0xFFFF7AB6) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var gx = x * 0.75f + 0.5f; var col = floor(gx); var lx = (fr(gx) - 0.5f) / 0.75f; var way = 1.0f - 2.0f * mdd(col, 2.0f)
            var a = T * (y * 0.42f + way * p + rnd(col, 1.0f, z)); var s = 0.36f * sin(a); var c = cos(a)
            var v = 0.04f + 0.05f * sn(y * 0.3f + x * 0.2f)
            var gy = y * (4.0f + 3.0f * d); var ry = dii(gy) / (4.0f + 3.0f * d); var id = rnd(col, floor(gy + 0.5f), z)
            var e = abs(s)
            if (abs(lx) < e) { var hue = 0.45f + 0.25f * id; if (lx * s > 0.0f) { hue = 0.9f - 0.2f * id; }; v = mxx(v, hue, lin(ry, 0.02f)); }
            var w = 0.05f; var b1 = 0.5f + 0.12f * c; var b2 = 0.95f - 0.12f * c
            var l1 = lin(abs(lx - s) * 0.8f, w); var l2 = lin(abs(lx + s) * 0.8f, w)
            var h1 = b1 + 0.2f * cl(1.0f - abs(lx - s + 0.02f) * 30.0f); var h2 = b2 - 0.2f * cl(1.0f - abs(lx + s + 0.02f) * 30.0f)
            if (c > 0.0f) { v = mxx(mxx(v, h2, l2), h1, l1); } else { v = mxx(mxx(v, h1, l1), h2, l2); }
            return@s v
        }
        cat = 17
        s("Molecules", GRAD, 0xFF101B2E, 0xFF4C8DFF, 0xFFFFE27A) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var gx = x * 1.25f; var gy = y * 1.25f; var ix = floor(gx); var iy = floor(gy); var v = 0.05f + 0.04f * sn(x * 0.3f + y * 0.3f)
            for (pass in 0 until 2) {
                for (j in -1..1) {
                    for (i in -1..1) {
                        var cx = ix + i.toFloat(); var cy = iy + j.toFloat(); var r = rnd(cx, cy, z)
                        var ax = cx + 0.5f + 0.24f * sin(T * (p + r)); var ay = cy + 0.5f + 0.24f * cos(T * (p + r * 3.0f))
                        if (pass == 0) {
                            var r1 = rnd(cx + 1.0f, cy, z); var bx = cx + 1.5f + 0.24f * sin(T * (p + r1)); var by = cy + 0.5f + 0.24f * cos(T * (p + r1 * 3.0f))
                            var r2 = rnd(cx, cy + 1.0f, z); var ex = cx + 0.5f + 0.24f * sin(T * (p + r2)); var ey = cy + 1.5f + 0.24f * cos(T * (p + r2 * 3.0f))
                            if (r > 0.4f) { var q = nseg(gx, gy, ax, ay, bx, by); v = mxx(v, 0.3f - q * 2.0f, lin(q, 0.04f)); }
                            if (r < 0.65f) { var q = nseg(gx, gy, ax, ay, ex, ey); v = mxx(v, 0.3f - q * 2.0f, lin(q, 0.04f)); }
                        } else {
                            var rr = 0.13f + 0.14f * d * fr(r * 9.0f) + 0.04f; var dd = len(gx - ax, gy - ay)
                            v = mxx(v, 0.4f + 0.45f * fr(r * 5.0f) + 0.3f * exp(-len(gx - ax + rr * 0.35f, gy - ay + rr * 0.35f) * 14.0f) - 0.25f * cl(dd / rr) * cl(dd / rr), lin(dd, rr))
                        }
                    }
                }
            }
            return@s v
        }
        cat = 6
        s("Petri dish", GRAD, 0xFFF1E9D2, 0xFF3FA796, 0xFFB23A6B) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var dd = len(x, y); var v = 0.05f + 0.03f * vnoise(x * 6.0f, y * 6.0f, z)
            for (i in 0 until 2) {
                var f = i.toFloat(); var gx = x * (1.1f + 0.9f * f) + 0.37f * f; var gy = y * (1.1f + 0.9f * f); var r = rnd(floor(gx), floor(gy), z + f)
                var lx = fr(gx) - 0.5f + (r - 0.5f) * 0.3f; var ly = fr(gy) - 0.5f; var a = ang(lx, ly)
                var rr = (0.12f + 0.3f * r) * (0.7f + 0.3f * sin(T * (p + r))) + 0.02f * d * sin(a * T * 9.0f + r * 9.0f); var q = len(lx, ly)
                var tone = 0.35f + 0.6f * fr(r * 13.0f)
                v = mxx(v, tone - 0.18f * sn(q * (5.0f + 12.0f * d)) + 0.12f * ss(rr * 0.6f, rr, q), lin(q, rr) * 0.88f)
            }
            if (dd > 1.55f) { v = 0.0f; }
            return@s max(v, 0.0f) + 0.5f * lin(abs(dd - 1.55f), 0.03f) + 0.12f * lin(abs(dd - 1.47f), 0.012f)
        }
        cat = 26
        s("Alien glyphs", GLOW, 0xFF0A0A14, 0xFF1F8A70, 0xFFCBFFE9) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var gx = x * 1.7f; var gy = y * 1.7f; var cx = floor(gx); var cy = floor(gy); var r = rnd(cx, cy, z)
            var lx = (fr(gx) - 0.5f) * 1.35f; var ly = (fr(gy) - 0.5f) * 1.35f
            var lit = 0.45f + 0.55f * exp(-fr(cx * 0.125f + cy * 0.25f - p + 0.2f * r) * (6.0f - 3.0f * d))
            var v = 0.12f + 0.05f * vnoise(x * 5.0f, y * 5.0f, z)
            var ax = abs(lx); var on = 0.0f
            for (i in 0 until 4) {
                var f = i.toFloat(); var a = rnd(cx + f * 11.0f, cy, z + 1.0f); var b = rnd(cx, cy + f * 11.0f, z + 2.0f)
                var y0 = floor(a * 5.0f) * 0.2f - 0.4f; var y1 = floor(b * 5.0f) * 0.2f - 0.4f
                var x0 = floor(fr(a * 7.0f) * 3.0f) * 0.18f; var x1 = floor(fr(b * 7.0f) * 3.0f) * 0.18f
                on = max(on, lin(nseg(ax, ly, x0, y0, x1, y1), 0.028f))
            }
            on = max(on, lin(abs(len(ax - 0.36f * fr(r * 3.0f), ly - 0.4f + 0.8f * fr(r * 5.0f)) - 0.07f), 0.022f))
            if (max(ax, abs(ly)) > 0.52f) { on = 0.0f; }
            return@s max(v, on * lit) + 0.12f * lit * exp(-len(lx, ly) * 3.0f)
        }
        cat = 2
        s("Terrazzo", GRAD, 0xFFF6EFE4, 0xFFD9775F, 0xFF2F5D62) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var wx = x * 1.5f + 0.35f * vnoise(x * 2.0f, y * 2.0f, z); var wy = y * 1.5f + 0.35f * vnoise(x * 2.0f + 9.0f, y * 2.0f, z)
            var v = 0.03f + 0.04f * vnoise(x * 24.0f, y * 24.0f, z)
            for (i in 0 until 2) {
                var f = i.toFloat(); var k = 2.4f - 1.4f * f
                var e = nvor(wx * k, wy * k, 0.0f, z + f * 13.0f, 1.0f, 0.0f); var id = nvor(wx * k, wy * k, 0.0f, z + f * 13.0f, 2.0f, 0.0f)
                var chip = ss(0.42f - 0.24f * d, 0.46f - 0.24f * d, e) * step01(0.25f, id)
                v = mxx(v, 0.28f + 0.7f * fr(id * 9.0f) + 0.14f * ss(0.8f, 1.0f, sn(p + id * 5.0f + (x + y) * 0.2f)), chip)
            }
            return@s v
        }
        cat = 29
        s("Brush strokes", GRAD, 0xFFFFF6E6, 0xFFFF7A59, 0xFF2B2D6E) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var v = 0.02f + 0.03f * vnoise(x * 12.0f, y * 12.0f, z)
            for (i in 0 until 8) {
                var f = i.toFloat(); var r = rnd(f, 1.0f, z); var tilt = (rnd(f, 2.0f, z) - 0.5f) * 0.5f
                var yy = y - (-1.5f + f * 0.43f) - x * tilt - 0.1f * sin(x * 1.5f + r * 6.0f); var w = 0.2f + 0.1f * r
                var bri = vnoise(x * 0.8f + r * 20.0f, yy * (14.0f + 24.0f * d), z + f)
                var q = fr(p + f * 0.125f); var head = -2.4f + 4.8f * ss(0.0f, 0.35f, q); var tail = -2.4f + 4.8f * ss(0.6f, 0.95f, q)
                var way = x; if (r > 0.5f) { way = -x; }
                var on = lin(abs(yy), w * (0.8f + 0.25f * bri)) * lin(way - head + 0.35f * bri, 0.0f) * lin(tail - way + 0.35f * bri, 0.0f) * ss(0.12f, 0.3f, bri + 0.25f)
                v = mxx(v, 0.3f + 0.68f * fr(f * 0.382f + r * 0.3f) + 0.12f * (bri - 0.5f), on)
            }
            return@s v
        }
        cat = 15
        s("Washi tapes", GRAD, 0xFFFBF3E4, 0xFFF28482, 0xFF3D8B8B) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var v = 0.03f + 0.03f * vnoise(x * 16.0f, y * 16.0f, z)
            for (i in 0 until 8) {
                var f = i.toFloat(); var a = rnd(f, 3.0f, z) * T * 0.5f; var ca = cos(a); var sa = sin(a)
                var s = x * ca + y * sa - (rnd(f, 4.0f, z) - 0.5f) * 2.6f; var l = y * ca - x * sa; var w = 0.17f + 0.1f * rnd(f, 5.0f, z)
                var way = 1.0f; if (mdd(f, 2.0f) > 0.5f) { way = -1.0f; }
                var u = l * 3.0f + way * p; var kind = mdd(f, 4.0f); var base = 0.25f + 0.65f * fr(f * 0.382f); var mark = 0.0f
                if (kind < 0.5f) { mark = lin(dii(u + s * 3.0f) * 0.4f, 0.09f + 0.05f * d); }
                else { if (kind < 1.5f) { mark = lin(len(fr(u) - 0.5f, fr(s * 3.0f + 0.5f) - 0.5f), 0.16f + 0.15f * d); }
                else { if (kind < 2.5f) { mark = lin(abs(s) - w * 0.45f, 0.02f); } else { mark = lin(dii(l * 1.5f + way * p) * 0.5f, 0.08f + 0.06f * d); } } }
                v = v * (1.0f - 0.1f * exp(-max(abs(s) - w, 0.0f) * 30.0f))
                var tone = base - 0.24f; if (base < 0.5f) { tone = 0.06f; }
                v = mxx(v, mxx(base, tone, mark), lin(abs(s), w) * 0.93f)
            }
            return@s v
        }
        cat = 29
        s("Riso overprint", GRAD, 0xFFFFF8EC, 0xFFFF6F61, 0xFF27408B) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var grain = rnd(floor(x * 60.0f), floor(y * 60.0f), z); var v = 0.0f
            for (i in 0 until 7) {
                var f = i.toFloat(); var r = rnd(f, 7.0f, z); var a = T * (p + r)
                var cx = (rnd(f, 8.0f, z) - 0.5f) * 2.4f + 0.25f * cos(a); var cy = (rnd(f, 9.0f, z) - 0.5f) * 2.4f + 0.25f * sin(a); var dd = len(x - cx, y - cy) - 0.45f - 0.35f * r
                if (mdd(f, 3.0f) > 1.5f) { dd = nbox(x - cx, y - cy, 0.45f + 0.2f * r, 0.45f, 0.02f); }
                if (mdd(f, 3.0f) > 0.5f) { if (mdd(f, 3.0f) < 1.5f) { dd = max(abs(dd + 0.12f) - 0.13f, 0.0f - 1.0f); } }
                v = v + 0.33f * fil(dd) * (1.0f - (0.15f + 0.5f * d) * grain * (0.5f + 0.5f * sn(x * 0.4f + y * 0.3f + r)))
            }
            return@s cl(v)
        }
        cat = 15
        s("Pleats", GRAD, 0xFF4A1230, 0xFFC23B6B, 0xFFFFD6DF) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var u = x * (1.6f + 1.6f * d) + 0.1f * sin(T * (y * 0.25f + p)) + 0.05f * sin(T * (y * 0.6f - p + x * 0.3f))
            var q = fr(u); var fold = 0.0f
            if (q < 0.72f) { fold = 0.35f + 0.5f * sin(q / 0.72f * 2.6f); } else { fold = 0.28f * (q - 0.72f) / 0.28f; }
            var lt = sn(x * 0.25f + y * 0.08f - p)
            return@s 0.05f + fold * (0.6f + 0.5f * lt) + 0.03f * vnoise(x * 30.0f, y * 3.0f, z)
        }
        cat = 15
        s("Rope weave", GRAD, 0xFF16324F, 0xFFC9995A, 0xFFFFF0CF) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var k = 1.5f; var u = (x + y) * k; var w = (x - y) * k
            var over = mdd(floor(u) + floor(w), 2.0f); var lu = fr(u) - 0.5f; var lw = fr(w) - 0.5f
            var s = lu; var l = w; var s2 = lw; var l2 = u
            if (over > 0.5f) { s = lw; l = u; s2 = lu; l2 = w; }
            var th = 0.24f + 0.12f * d; var v = 0.05f
            var tw2 = 0.42f + 0.4f * sn(l2 * 3.0f + s2 * 1.6f - p); var tw = 0.5f + 0.45f * sn(l * 3.0f + s * 1.6f - p)
            v = mxx(v, (tw2 - 0.5f * abs(s2) / th * 0.5f) * (0.5f + 0.5f * cl(abs(fr(l2) - 0.5f) * 2.0f)), lin(abs(s2), th))
            v = v * (1.0f - 0.7f * exp(-max(abs(s) - th, 0.0f) * 14.0f))
            return@s mxx(v, tw - 0.5f * abs(s) / th * 0.6f, lin(abs(s), th))
        }
        cat = 0
        s("Pointillist dawn", GRAD, 0xFF3A2B6B, 0xFFFF7E6B, 0xFFFFF0A8) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var v = cl(0.55f - 0.32f * y)
            for (i in 0 until 3) {
                var f = i.toFloat(); var k = 7.0f - 1.6f * f; var gx = x * k + f * 0.37f; var gy = y * k + f * 0.61f; var ix = floor(gx); var iy = floor(gy)
                var r = rnd(ix, iy, z + f); var px = (ix + 0.5f - f * 0.37f) / k; var py = (iy + 0.5f - f * 0.61f) / k
                var sun = len(px, py - 0.35f - 0.25f * sin(T * p))
                var tone = 0.55f - 0.32f * py + 0.45f * exp(-sun * 1.6f) + 0.1f * sn(p + r) - 0.2f * ss(0.5f, 0.52f, py) + (r - 0.5f) * (0.15f + 0.35f * d)
                var dd = len(fr(gx) - 0.5f + (r - 0.5f) * 0.4f, fr(gy) - 0.5f + (fr(r * 9.0f) - 0.5f) * 0.4f)
                v = mxx(v, cl(tone), lin(dd, 0.34f + 0.12f * r + 0.25f * (1.0f - min(f, 1.0f))))
            }
            return@s v
        }
        cat = 27
        s("Zen garden", GRAD, 0xFF6E6457, 0xFFD9C7A3, 0xFFFFF7E3) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var near = 9.0f; var lx = 0.0f; var ly = 0.0f; var size = 0.0f
            for (i in 0 until 4) {
                var f = i.toFloat(); var cx = (rnd(f, 1.0f, z) - 0.5f) * 2.8f; var cy = -1.3f + 0.85f * f + (rnd(f, 2.0f, z) - 0.5f) * 0.3f; var r = 0.12f + 0.12f * rnd(f, 3.0f, z)
                var dd = len((x - cx) * 0.85f, y - cy) - r
                if (dd < near) { near = dd; lx = x - cx; ly = y - cy; size = r; }
            }
            var k = 5.0f + 5.0f * d; var along = y * k; if (near < 0.62f) { along = near * k; }
            var la = T * p; var g = fr(along) - 0.5f
            var v = 0.55f + 0.3f * cos(g * T) * (0.8f + 0.2f * sin(la)) + 0.1f * sin(g * T) * cos(la) + 0.07f * vnoise(x * 26.0f, y * 26.0f, z)
            v = v - 0.3f * exp(-max(len((lx - 0.05f * cos(la)) * 0.85f, ly - 0.07f - 0.02f * sin(la)) - size, 0.0f) * 18.0f)
            return@s mxx(v, 0.08f + 0.35f * cl(-(lx * 1.4f + ly * 1.4f) + 0.2f) + 0.08f * vnoise(x * 12.0f, y * 12.0f, z), fil(near))
        }
        cat = 18
        s("Julia spirals", CYCLE, 0xFF0B0630, 0xFFFF5D8F, 0xFFFFE9A8) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var a = T * p; var cr = -0.79f + 0.035f * cos(a) + z * 0.0f; var ci = 0.156f + 0.035f * sin(a)
            var zx = x * 0.62f; var zy = y * 0.62f; var cnt = 0.0f; var done = 0.0f; var m = 0.0f
            for (i in 0 until 48) {
                if (done < 0.5f) {
                    var nx = zx * zx - zy * zy + cr; zy = 2.0f * zx * zy + ci; zx = nx; m = zx * zx + zy * zy
                    if (m > 36.0f) { done = 1.0f; } else { cnt = cnt + 1.0f; }
                }
            }
            if (done < 0.5f) { return@s 0.0f; }
            return@s fr((cnt - ln(ln(m) * 0.5f) * 1.4427f) * (0.03f + 0.05f * d))
        }
        cat = 22
        s("Layer cake", GRAD, 0xFF6B3A22, 0xFFF6C6D0, 0xFFFFFBF0) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var k = 1.5f; var gy = y * k; var row = floor(gy); var q = fr(gy); var way = 1.0f - 2.0f * mdd(row, 2.0f)
            var u = x * 0.5f + way * p; var r = rnd(row, 1.0f, z)
            var e = 0.36f + 0.05f * sin(T * u) + (0.04f + 0.12f * d) * sn(u * 3.0f + r)
            var sponge = 0.05f + 0.2f * r + 0.22f * vnoise(x * 9.0f + way * 0.0f, y * 14.0f, z) * (0.5f + r)
            var hole = nvor(x * 7.0f, y * 7.0f, 0.0f, z, 0.0f, 0.0f)
            sponge = sponge - 0.07f * lin(hole, 0.2f)
            var cream = 0.55f + 0.42f * fr(r * 5.0f) + 0.1f * cl(1.0f - abs(q - e * 0.5f) * 7.0f)
            return@s mxx(sponge - 0.08f * exp(-max(q - e, 0.0f) * 16.0f), cream, lin(q - e, 0.0f))
        }
        cat = 16
        s("Salt flats", GRAD, 0xFF3B6FB5, 0xFFFFB59E, 0xFFFFFFFF) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var hz = -0.25f; var up = abs(y - hz)
            var cloud = flow(x * 0.5f, up * 1.6f, p, 1.0f, 0.0f, z, 3)
            var v = 0.6f - 0.42f * up + 0.4f * exp(-len(x - 0.4f, up - 0.22f) * 3.0f) + 0.3f * ss(0.52f, 0.72f, cloud)
            if (y > hz) {
                var q = 0.6f / (y - hz + 0.05f)
                var e = nvor(x * q * 1.3f, q * 2.2f, 0.0f, z, 1.0f, 0.0f)
                v = v * 0.93f + 0.03f; v = v + (0.3f + 0.4f * d) * (1.0f - ss(0.02f, 0.1f + 0.02f * q, e)) * ss(7.0f, 1.0f, q)
            }
            return@s mxx(v, 0.2f, lin(up, 0.008f))
        }
        cat = 26
        s("Hazard floor", GRAD, 0xFF12151C, 0xFF59616E, 0xFFFFC21A) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var hz = -0.75f; if (y < hz) { return@s 0.05f + 0.3f * exp((y - hz) * 4.0f) + 0.6f * lin(abs(y - hz + 0.3f), 0.02f) * step01(0.3f, fr(x * 1.5f)); }
            var q = 1.0f / (y - hz + 0.08f); var u = x * q; var w = q * 1.6f + p
            var v = 0.2f + 0.1f * vnoise(u * 6.0f, q * 9.0f, z) - 0.12f * lin(min(dii(u), dii(w)), 0.02f)
            var edge = abs(abs(u) - 1.0f)
            if (edge < 0.22f) { v = 0.95f * step01(0.5f, fr(u * 1.5f + w * (1.0f + floor(d * 3.0f)))) + 0.02f; }
            v = mxx(v, 0.95f, lin(abs(u), 0.03f) * step01(0.45f, fr(w)))
            return@s mxx(v, 0.3f, ss(4.0f, 12.0f, q))
        }
        cat = 17
        s("Cable bundles", GRAD, 0xFF101418, 0xFF2F80ED, 0xFFFFB02E) { x, y, p, d, zi ->
            val z = Math.floorMod(zi, 9973).toFloat()
            var u = y * (3.2f + 2.4f * d) + 0.55f * sin(T * (x * 0.22f + p)) + 0.25f * sin(T * (x * 0.5f - p) + floor(y) * 0.0f)
            var id = floor(u); var s = fr(u) - 0.5f; var r = rnd(id, 1.0f, z)
            var v = (0.22f + 0.75f * r) * (1.05f - 2.6f * s * s) + 0.25f * exp(-abs(s + 0.2f) * 18.0f)
            var tie = lin(dii(x * 0.45f + 0.02f * sin(u * 0.4f)), 0.03f)
            v = mxx(v, 0.04f, max(tie, lin(0.5f - abs(s), 0.035f)))
            var data = fr(x * 0.5f + r * 9.0f - p * (1.0f + floor(r * 2.0f)))
            return@s v + 0.35f * exp(-data * 16.0f) * lin(abs(s), 0.12f)
        }
    }
}
