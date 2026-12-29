package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tan

/**
 * Mask ports for [GpuRecolors] of the transitions of `ext/Trans1Fx.kt`. As the CPU's `twipe`: the body
 * sees f (the reveal) and s (the soft edge in px); 0 hidden, 1 shown. A.x = f, A.y = s.
 */
object GpuMasksExt1 {
    private const val HEX = """
float4 hexAt(float px, float py, float cs) {
    float qf = (0.57735026 * px - py / 3.0) / cs;
    float rf = (2.0 / 3.0 * py) / cs;
    float sf = -qf - rf;
    float rq = floor(qf + 0.5); float rr = floor(rf + 0.5); float rs = floor(sf + 0.5);
    float dq = abs(rq - qf); float dr = abs(rr - rf); float ds = abs(rs - sf);
    if (dq > dr && dq > ds) rq = -rr - rs; else if (dr > ds) rr = -rq - rs;
    return float4(rq, rr, 0.0, 0.0);
}
"""

    private fun wipe(body: String, set: RuntimeShader.(Gx) -> Unit = {}) = Port(WipeViewAgsl.BODY, GpuRecolorsMore.HELP + HEX + WipeViewAgsl.decl(body)) { g ->
        set(this, WipeViewAgsl.set(this, g))
    }

    val MASKS: Map<EffectType, Port> = mapOf(
        EffectType.TRIANGLE_WIPE to wipe("""
    float gx = (x - ctr.x) / B.x; float gy = (y - ctr.y) / B.x;
    float ix = floor(gx); float iy = floor(gy);
    float lx = gx - ix; float ly = gy - iy;
    bool up = lx + ly < 1.0;
    if (!up) { lx = 1.0 - lx; ly = 1.0 - ly; }
    float jd = iy * 2.0 + (up ? 0.0 : 1.0);
    float q = clamp((f - (B.y < 0.5 ? ghash(ix, jd, 0.0) : startAt(B.y, ctr.x + (ix + 0.5) * B.x, ctr.y + (iy + 0.5) * B.x)) * 0.6) / 0.4, 0.0, 1.0);
    float bary = min(lx, min(ly, 1.0 - lx - ly)) * 3.0;
    return sm(-s, s, (bary - (1.0 - q) * 1.05) * B.x * 0.3 + (wo.z > 0.5 ? s * q : 0.0));""") { g -> f4("B", (0.05f + g.p("size") * 0.25f) * g.u, g.i("order").toFloat()) },
        EffectType.HEX_BLOOM_WIPE to wipe("""
    float dx0 = x - ctr.x; float dy0 = y - ctr.y;
    float2 qr = hexAt(dx0, dy0, B.x).xy;
    float hx = B.x * 1.7320508 * (qr.x + qr.y * 0.5); float hy = B.x * 1.5 * qr.y;
    float dx = abs(dx0 - hx); float dy = abs(dy0 - hy);
    float norm = max(dx, dx * 0.5 + dy * 0.8660254) / (B.x * 0.8660254);
    float delay = B.z < 0.5 ? clamp(length(float2(hx, hy)) / B.y, 0.0, 1.0) : (B.z > 1.5 && B.z < 2.5 ? ghash(qr.x, qr.y, 0.0) : startAt(B.z, ctr.x + hx, ctr.y + hy));
    float q = clamp(f * 1.6 - delay * 0.6, 0.0, 1.0);
    return sm(-s, s, (q * 1.05 - norm) * B.x * 0.8);""") { g -> f4("B", (0.06f + g.p("size") * 0.25f) * g.u, g.rad * 2.2f, g.i("order").toFloat()) },
        EffectType.PLUS_WIPE to wipe("""
    float lx = abs(fract((x - ctr.x) / B.x) - 0.5); float ly = abs(fract((y - ctr.y) / B.x) - 0.5);
    float q = B.y < 0.5 ? f : clamp(f * 1.6 - startAt(B.y, ctr.x + (floor((x - ctr.x) / B.x) + 0.5) * B.x, ctr.y + (floor((y - ctr.y) / B.x) + 0.5) * B.x) * 0.6, 0.0, 1.0);
    return sm(-s, s, (q * 0.52 - min(lx, ly)) * B.x);""") { g -> f4("B", (0.06f + g.p("size") * 0.3f) * g.u, g.i("order").toFloat()) },
        EffectType.SLAT_CROSSFADE to wipe("""
    float k = floor((x - ctr.x) / B.x);
    return smoothstep(0.0, 1.0, clamp((f - (B.y < 0.5 ? ghash(k, 0.0, 0.0) : startAt(B.y, ctr.x + (k + 0.5) * B.x, ctr.y)) * (1.0 - B.z)) / B.z, 0.0, 1.0));""") { g -> f4("B", (0.03f + g.p("size") * 0.2f) * g.u, g.i("order").toFloat(), g.p("fade").coerceIn(0.05f, 1f)) },
        EffectType.RADIAL_FAN_WIPE to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float r = max(length(float2(dx, dy)), 1.0);
    float a = (B.z > 0.5 ? 1.0 - turnsOf(dy, dx) : turnsOf(dy, dx)) + B.y + (1.0 - f) * 0.15;
    float lf = fract((a + r * B.w) * B.x);
    return sm(-s, s, (f - lf) / B.x * T * r * 0.5);""") { g -> f4("B", g.i("blades").coerceAtLeast(1).toFloat(), g.p("angle") / 360f, b(g.i("spin") == 1), g.p("curve") * 0.3f / g.rad) },
        EffectType.RING_WIPE to wipe("""
    float rw = rad * 2.2 / B.x;
    float d = shapeLen(x - ctr.x, y - ctr.y, B.y) / rw;
    float k = floor(d);
    float q = clamp(f * 1.6 - (k / B.x) * 0.6, 0.0, 1.0);
    if (q >= 0.999) return 1.0;
    return sm(-s, s, (q - (d - k)) * rw);""") { g -> f4("B", g.i("rings").coerceAtLeast(1).toFloat(), g.i("shape").toFloat()) },
        EffectType.SPIRAL_ARMS_WIPE to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float d = length(float2(dx, dy));
    float dn = clamp(d / B.z, 0.0, 1.0);
    float v = fract((C.x > 0.5 ? 1.0 - turnsOf(dy, dx) : turnsOf(dy, dx)) * B.x + dn * B.y + B.w);
    float q = f * 1.4 - dn * 0.4;
    if (q >= 0.999) return 1.0;
    return sm(-s, s, (q - v) * T * max(d, 0.2 * rad) / B.x * 0.5);""") { g ->
            f4("C", b(g.i("spin") == 1))
            f4("B", g.i("arms").coerceAtLeast(1).toFloat(), g.p("twist"), g.rad * 2.2f, (1f - g.rev.first) * g.p("swirl"))
        },
        EffectType.DIAG_STRIPE_WIPE to wipe("""
    float al = (x - ctr.x) * B.x + (y - ctr.y) * B.y;
    float ac = -(x - ctr.x) * B.y + (y - ctr.y) * B.x;
    float k = floor(ac / B.z);
    float q = C.y <= 0.0 ? f : clamp(f * (1.0 + C.y) - ghash(k, 1.0, 0.0) * C.y, 0.0, 1.0);
    float front = -B.w + q * 2.0 * B.w;
    bool same = C.x < 0.5 ? mod(k, 2.0) < 0.5 : (C.x < 1.5 ? true : ghash(k, 2.0, 0.0) < 0.5);
    if (same) return sm(-s, s, front - al);
    return sm(-s, s, al + front);""") { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("B", cos(a).toFloat(), sin(a).toFloat(), (0.05f + g.p("size") * 0.25f) * g.u, g.rad * 1.25f)
            f4("C", g.i("sides").toFloat(), g.p("stagger") * 1.5f)
        },
        EffectType.BOWTIE_WIPE to wipe("""
    float ax = abs(B.x > 0.5 ? y - ctr.y : x - ctr.x); float ay = abs(B.x > 0.5 ? x - ctr.x : y - ctr.y);
    float r = max(length(float2(ax, ay)), 1.0);
    if (B.y > 2.5) {
        float th = B.x > 0.5 ? atan(x - ctr.x, y - ctr.y) : atan(y - ctr.y, x - ctr.x);
        return sm(-s, s, (f * 0.5 - abs(fract(th * B.y / T + 0.5) - 0.5)) * T / B.y * r);
    }
    return sm(-s, s, (f * T * 0.25 - atan(ay, ax)) * r);""") { g -> f4("B", b(g.i("dir") == 1), g.i("wings").coerceAtLeast(2).toFloat()) },
        EffectType.LENS_IRIS_WIPE to wipe("""
    float sector = T / B.x;
    float rot = B.y + (1.0 - f) * B.z;
    float dx = x - ctr.x; float dy = y - ctr.y;
    float r = length(float2(dx, dy));
    float a = atan(dy, dx) - rot;
    float ang = (fract(a / sector) - 0.5) * sector;
    return sm(-s, s, f * rad * 1.6 - r * cos(ang));""") { g ->
            f4("B", g.i("blades").coerceAtLeast(3).toFloat(), Math.toRadians(g.p("angle").toDouble()).toFloat(), g.p("spin"))
        },
        EffectType.VENETIAN_SPIN to wipe("""
    float iy = floor((y - ctr.y) / B.x);
    float key = ghash(iy, 0.0, 0.0);
    if (B.y > 2.5) key = f;
    else if (B.y > 1.5) key = clamp(abs(iy + 0.5) * B.x / rad, 0.0, 1.0);
    else if (B.y > 0.5) key = clamp((iy + 0.5) * B.x / rad * 0.5 + 0.5, 0.0, 1.0);
    float q = clamp(f * 1.4 - key * 0.4, 0.0, 1.0);
    if (q >= 0.999) return 1.0;
    float vis = sin(q * T * 0.25);
    float ly = abs(fract((y - ctr.y) / B.x) - 0.5) * 2.0;
    return sm(-s, s, (vis - ly) * B.x * 0.5);""") { g -> f4("B", (0.04f + g.p("size") * 0.25f) * g.u, g.i("order").toFloat()) },
        EffectType.STAIRCASE_WIPE to wipe("""
    float gx = (x - bnd.x) / B.x; float gy = (y - bnd.y) / B.x;
    float ix = floor(gx); float iy = floor(gy);
    float key = (ix + (B.y - 1.0 - iy)) / B.z;
    float q = clamp(f * 1.5 - key * 0.5 - key * 0.2, 0.0, 1.0);
    if (q >= 0.999) return 1.0;
    return sm(-s, s, (q - (1.0 - (gy - iy))) * B.x);""") { g ->
            val cs = (0.06f + g.p("size") * 0.25f) * g.u
            val ny = ceil(g.bounds.height() / cs) + 1f; val nx = ceil(g.bounds.width() / cs) + 1f
            f4("B", cs, ny, (nx + ny).coerceAtLeast(1f))
        },
        EffectType.SQUARE_FILL to wipe("""
    float ix = floor((x - ctr.x) / B.x); float iy = floor((y - ctr.y) / B.x);
    float key = ghash(ix, iy, 0.0);
    if (B.y > 0.5) key = startAt(B.y, ctr.x + (ix + 0.5) * B.x, ctr.y + (iy + 0.5) * B.x) * 0.8 + key * 0.2;
    if (B.z > 0.01) return clamp((f * (1.0 + B.z) - key) / B.z, 0.0, 1.0);
    return key < f ? 1.0 : 0.0;""") { g -> f4("B", (0.04f + g.p("size") * 0.25f) * g.u, g.i("order").toFloat(), g.p("fade")) },
        EffectType.DOT_GRID_WIPE to wipe("""
    float lx = (fract((x - ctr.x) / B.x) - 0.5) * B.x; float ly = (fract((y - ctr.y) / B.x) - 0.5) * B.x;
    float q = B.z < 0.5 ? f : clamp(f * 1.6 - startAt(B.z, x - lx, y - ly) * 0.6, 0.0, 1.0);
    return sm(-s, s, q * 0.8 * B.x - shapeLen(lx, ly, B.y));""") { g -> f4("B", (0.05f + g.p("size") * 0.25f) * g.u, g.i("shape").toFloat(), g.i("order").toFloat()) },
        EffectType.BRICK_WIPE to wipe("""
    float rb = floor((bnd.w - y) / B.x);
    float key = clamp(rb / B.z, 0.0, 1.0);
    float q = clamp(f * 1.5 - key * 0.5, 0.0, 1.0);
    if (q >= 0.999) return 1.0;
    bool odd = mod(rb, 2.0) > 0.5;
    float lx = fract((x - bnd.x + (odd ? B.y * 0.5 : 0.0)) / B.y);
    return sm(-s, s, (q - (odd ? 1.0 - lx : lx)) * B.y);""") { g ->
            val rh = (0.04f + g.p("size") * 0.2f) * g.u
            f4("B", rh, rh * g.p("long"), max(g.bounds.height() / rh, 1f))
        },
        EffectType.COMIC_PANEL_WIPE to wipe("""
    float xs = (x - ctr.x) + (y - ctr.y) * B.y + B.z * 0.5;
    float k = clamp(floor(xs / B.w), 0.0, B.x - 1.0);
    float key = k / B.x;
    if (C.z > 2.5) key = f;
    else if (C.z > 1.5) key = abs(k + 0.5 - B.x * 0.5) * 2.0 / B.x;
    else if (C.z > 0.5) key = (B.x - 1.0 - k) / B.x;
    float q = clamp(f * 1.6 - key * 0.6, 0.0, 1.0);
    float e = smoothstep(0.0, 1.0, q);
    float lx = xs - k * B.w;
    float dEdge = min(lx, B.w - lx) - C.y * u * (1.0 - f);
    float hh = bnd.w - bnd.y;
    bool above = C.x < 0.5 ? mod(k, 2.0) < 0.5 : C.x < 1.5;
    float slide = above ? (bnd.y + e * (hh + 2.0)) - y : y - (bnd.w - e * (hh + 2.0));
    return min(sm(-s, s, slide), sm(-s, s, dEdge));""") { g ->
            val np = g.i("panels").coerceAtLeast(1)
            val a = Math.toRadians(g.p("angle").toDouble()).toFloat()
            val tn = tan(a.coerceIn(-1.2f, 1.2f))
            val width = g.bounds.width() + abs(tn) * g.bounds.height() + 2f
            f4("B", np.toFloat(), tn, width, width / np)
            f4("C", g.i("sides").toFloat(), g.p("gap"), g.i("order").toFloat())
        },
        EffectType.CRESCENT_WIPE to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float ex = x - B.z; float ey = y - B.w;
    return sm(-s, s, min(B.x - length(float2(dx, dy)), length(float2(ex, ey)) - B.y));""") { g ->
            val a = Math.toRadians(g.p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val f = g.rev.first
            val ra = f * g.rad * 2.1f; val k = 1f - f; val rb = ra * g.p("bite") * k; val sh = g.p("shift")
            f4("B", ra, rb, g.cx + ca * ra * sh * k * 1.6f, g.cy + sa * ra * sh * k * 1.6f)
        },
        EffectType.SUNRISE_WIPE to wipe("""
    float dx = x - ctr.x; float dy = y - bnd.w;
    float r = B.x * (1.0 + B.y * (1.0 - f) * cos(atan(dy, dx) * B.z));
    return sm(-s, s, r - length(float2(dx, dy)));""") { g -> f4("B", g.rev.first * g.rad * 2.3f, g.p("ray"), g.i("count").toFloat()) },
        EffectType.HEARTBEAT_WIPE to wipe("""
    float r = B.x;
    if (r < 1.0) return 0.0;
    float nx = (x - ctr.x) / r * 1.2; float ny = -(y - ctr.y) / r * 1.2 + 0.15;
    float qq = nx * nx + ny * ny - 1.0;
    float v = qq * qq * qq - nx * nx * ny * ny * ny;
    return sm(-s, s, -v * r * 0.5);""") { g ->
            val f = g.rev.first
            val nb = g.i("beats").coerceAtLeast(1)
            val x0 = f * nb; val k = kotlin.math.floor(x0); val frac = x0 - k
            val rise = g.sm(0f, 0.45f, frac)
            val recoil = 0.05f * sin(TAU * 0.5f * g.cl((frac - 0.45f) / 0.55f)) * (1f - f) * g.p("kick")
            val prog = g.cl((k + rise) / nb - recoil / nb * nb * 0.2f)
            f4("B", prog * g.rad * 2.1f)
        },
        EffectType.WEDGE_FAN_WIPE to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float r = max(length(float2(dx, dy)), 1.0);
    float a = (B.z > 0.5 ? 1.0 - turnsOf(dy, dx) : turnsOf(dy, dx)) + B.y;
    float k = floor(a * B.x);
    float kk = mod(k, B.x);
    float key = kk / B.x;
    if (B.w > 2.5) key = f;
    else if (B.w > 1.5) key = mod(kk, 2.0);
    else if (B.w > 0.5) key = ghash(kk, 0.0, 0.0);
    float q = clamp(f * 1.7 - key * 0.7, 0.0, 1.0);
    if (q >= 0.999) return 1.0;
    float c = abs(a * B.x - k - 0.5) * 2.0;
    return sm(-s, s, (q - c) / B.x * T * r * 0.25);""") { g -> f4("B", g.i("wedges").coerceAtLeast(1).toFloat(), g.p("angle") / 360f, b(g.i("spin") == 1), g.i("order").toFloat()) },
    )
}
