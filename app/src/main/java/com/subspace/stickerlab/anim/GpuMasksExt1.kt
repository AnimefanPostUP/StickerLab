package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.ModType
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
internal object GpuMasksExt1 {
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

    private fun wipe(body: String, set: RuntimeShader.(Gx) -> Unit = {}) = Port("""
    float f = A.x; float s = A.y;
    if (f <= 0.001) return 0.0;
    if (f >= 0.999) return 1.0;
$body""", GpuRecolorsMore.HELP + HEX) { g ->
        f4("A", g.rev.first, 0.5f + g.p("soft") * 0.04f * g.u)
        set(this, g)
    }

    val MASKS: Map<ModType, Port> = mapOf(
        ModType.TRIANGLE_WIPE to wipe("""
    float gx = (x - ctr.x) / B.x; float gy = (y - ctr.y) / B.x;
    float ix = floor(gx); float iy = floor(gy);
    float lx = gx - ix; float ly = gy - iy;
    bool up = lx + ly < 1.0;
    if (!up) { lx = 1.0 - lx; ly = 1.0 - ly; }
    float jd = iy * 2.0 + (up ? 0.0 : 1.0);
    float q = clamp((f - ghash(ix, jd, 0.0) * 0.6) / 0.4, 0.0, 1.0);
    float bary = min(lx, min(ly, 1.0 - lx - ly)) * 3.0;
    return sm(-s, s, (bary - (1.0 - q) * 1.05) * B.x * 0.3);""") { g -> f4("B", (0.05f + g.p("size") * 0.25f) * g.u) },
        ModType.HEX_BLOOM_WIPE to wipe("""
    float dx0 = x - ctr.x; float dy0 = y - ctr.y;
    float2 qr = hexAt(dx0, dy0, B.x).xy;
    float hx = B.x * 1.7320508 * (qr.x + qr.y * 0.5); float hy = B.x * 1.5 * qr.y;
    float dx = abs(dx0 - hx); float dy = abs(dy0 - hy);
    float norm = max(dx, dx * 0.5 + dy * 0.8660254) / (B.x * 0.8660254);
    float delay = clamp(length(float2(hx, hy)) / B.y, 0.0, 1.0);
    float q = clamp(f * 1.6 - delay * 0.6, 0.0, 1.0);
    return sm(-s, s, (q * 1.05 - norm) * B.x * 0.8);""") { g -> f4("B", (0.06f + g.p("size") * 0.25f) * g.u, g.rad * 2.2f) },
        ModType.PLUS_WIPE to wipe("""
    float lx = abs(fract((x - ctr.x) / B.x) - 0.5); float ly = abs(fract((y - ctr.y) / B.x) - 0.5);
    return sm(-s, s, (f * 0.52 - min(lx, ly)) * B.x);""") { g -> f4("B", (0.06f + g.p("size") * 0.3f) * g.u) },
        ModType.SLAT_CROSSFADE to wipe("""
    float k = floor((x - ctr.x) / B.x);
    return smoothstep(0.0, 1.0, clamp((f - ghash(k, 0.0, 0.0) * 0.55) / 0.45, 0.0, 1.0));""") { g -> f4("B", (0.03f + g.p("size") * 0.2f) * g.u) },
        ModType.RADIAL_FAN_WIPE to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float r = max(length(float2(dx, dy)), 1.0);
    float a = turnsOf(dy, dx) + B.y + (1.0 - f) * 0.15;
    float lf = fract(a * B.x);
    return sm(-s, s, (f - lf) / B.x * T * r * 0.5);""") { g -> f4("B", g.i("blades").coerceAtLeast(1).toFloat(), g.p("angle") / 360f) },
        ModType.RING_WIPE to wipe("""
    float rw = rad * 2.2 / B.x;
    float d = length(float2(x - ctr.x, y - ctr.y)) / rw;
    float k = floor(d);
    float q = clamp(f * 1.6 - (k / B.x) * 0.6, 0.0, 1.0);
    if (q >= 0.999) return 1.0;
    return sm(-s, s, (q - (d - k)) * rw);""") { g -> f4("B", g.i("rings").coerceAtLeast(1).toFloat()) },
        ModType.SPIRAL_ARMS_WIPE to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float d = length(float2(dx, dy));
    float dn = clamp(d / B.z, 0.0, 1.0);
    float v = fract(turnsOf(dy, dx) * B.x + dn * B.y);
    float q = f * 1.4 - dn * 0.4;
    if (q >= 0.999) return 1.0;
    return sm(-s, s, (q - v) * T * max(d, 0.2 * rad) / B.x * 0.5);""") { g -> f4("B", g.i("arms").coerceAtLeast(1).toFloat(), g.p("twist"), g.rad * 2.2f) },
        ModType.DIAG_STRIPE_WIPE to wipe("""
    float al = (x - ctr.x) * B.x + (y - ctr.y) * B.y;
    float ac = -(x - ctr.x) * B.y + (y - ctr.y) * B.x;
    float k = floor(ac / B.z);
    float front = -B.w + f * 2.0 * B.w;
    if (mod(k, 2.0) < 0.5) return sm(-s, s, front - al);
    return sm(-s, s, al + front);""") { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("B", cos(a).toFloat(), sin(a).toFloat(), (0.05f + g.p("size") * 0.25f) * g.u, g.rad * 1.25f)
        },
        ModType.BOWTIE_WIPE to wipe("""
    float ax = abs(B.x > 0.5 ? y - ctr.y : x - ctr.x); float ay = abs(B.x > 0.5 ? x - ctr.x : y - ctr.y);
    float r = max(length(float2(ax, ay)), 1.0);
    return sm(-s, s, (f * T * 0.25 - atan(ay, ax)) * r);""") { g -> f4("B", b(g.i("dir") == 1)) },
        ModType.LENS_IRIS_WIPE to wipe("""
    float sector = T / B.x;
    float rot = B.y + (1.0 - f) * 0.8;
    float dx = x - ctr.x; float dy = y - ctr.y;
    float r = length(float2(dx, dy));
    float a = atan(dy, dx) - rot;
    float ang = (fract(a / sector) - 0.5) * sector;
    return sm(-s, s, f * rad * 1.6 - r * cos(ang));""") { g ->
            f4("B", g.i("blades").coerceAtLeast(3).toFloat(), Math.toRadians(g.p("angle").toDouble()).toFloat())
        },
        ModType.VENETIAN_SPIN to wipe("""
    float iy = floor((y - ctr.y) / B.x);
    float q = clamp(f * 1.4 - ghash(iy, 0.0, 0.0) * 0.4, 0.0, 1.0);
    if (q >= 0.999) return 1.0;
    float vis = sin(q * T * 0.25);
    float ly = abs(fract((y - ctr.y) / B.x) - 0.5) * 2.0;
    return sm(-s, s, (vis - ly) * B.x * 0.5);""") { g -> f4("B", (0.04f + g.p("size") * 0.25f) * g.u) },
        ModType.STAIRCASE_WIPE to wipe("""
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
        ModType.SQUARE_FILL to wipe("""
    float ix = floor((x - ctr.x) / B.x); float iy = floor((y - ctr.y) / B.x);
    return ghash(ix, iy, 0.0) < f ? 1.0 : 0.0;""") { g -> f4("B", (0.04f + g.p("size") * 0.25f) * g.u) },
        ModType.DOT_GRID_WIPE to wipe("""
    float lx = (fract((x - ctr.x) / B.x) - 0.5) * B.x; float ly = (fract((y - ctr.y) / B.x) - 0.5) * B.x;
    return sm(-s, s, f * 0.8 * B.x - length(float2(lx, ly)));""") { g -> f4("B", (0.05f + g.p("size") * 0.25f) * g.u) },
        ModType.BRICK_WIPE to wipe("""
    float rb = floor((bnd.w - y) / B.x);
    float key = clamp(rb / B.z, 0.0, 1.0);
    float q = clamp(f * 1.5 - key * 0.5, 0.0, 1.0);
    if (q >= 0.999) return 1.0;
    bool odd = mod(rb, 2.0) > 0.5;
    float lx = fract((x - bnd.x + (odd ? B.y * 0.5 : 0.0)) / B.y);
    return sm(-s, s, (q - (odd ? 1.0 - lx : lx)) * B.y);""") { g ->
            val rh = (0.04f + g.p("size") * 0.2f) * g.u
            f4("B", rh, rh * 2.5f, max(g.bounds.height() / rh, 1f))
        },
        ModType.COMIC_PANEL_WIPE to wipe("""
    float xs = (x - ctr.x) + (y - ctr.y) * B.y + B.z * 0.5;
    float k = clamp(floor(xs / B.w), 0.0, B.x - 1.0);
    float q = clamp(f * 1.6 - (k / B.x) * 0.6, 0.0, 1.0);
    float e = smoothstep(0.0, 1.0, q);
    float lx = xs - k * B.w;
    float dEdge = min(lx, B.w - lx) - 0.03 * u * (1.0 - f);
    float hh = bnd.w - bnd.y;
    float slide = mod(k, 2.0) < 0.5 ? (bnd.y + e * (hh + 2.0)) - y : y - (bnd.w - e * (hh + 2.0));
    return min(sm(-s, s, slide), sm(-s, s, dEdge));""") { g ->
            val np = g.i("panels").coerceAtLeast(1)
            val a = Math.toRadians(g.p("angle").toDouble()).toFloat()
            val tn = tan(a.coerceIn(-1.2f, 1.2f))
            val width = g.bounds.width() + abs(tn) * g.bounds.height() + 2f
            f4("B", np.toFloat(), tn, width, width / np)
        },
        ModType.CRESCENT_WIPE to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float ex = x - B.z; float ey = y - B.w;
    return sm(-s, s, min(B.x - length(float2(dx, dy)), length(float2(ex, ey)) - B.y));""") { g ->
            val a = Math.toRadians(g.p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val f = g.rev.first
            val ra = f * g.rad * 2.1f; val k = 1f - f; val rb = ra * 0.95f * k
            f4("B", ra, rb, g.cx + ca * ra * 0.5f * k * 1.6f, g.cy + sa * ra * 0.5f * k * 1.6f)
        },
        ModType.SUNRISE_WIPE to wipe("""
    float dx = x - ctr.x; float dy = y - bnd.w;
    float r = B.x * (1.0 + 0.04 * (1.0 - f) * cos(atan(dy, dx) * 12.0));
    return sm(-s, s, r - length(float2(dx, dy)));""") { g -> f4("B", g.rev.first * g.rad * 2.3f) },
        ModType.HEARTBEAT_WIPE to wipe("""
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
            val recoil = 0.05f * sin(TAU * 0.5f * g.cl((frac - 0.45f) / 0.55f)) * (1f - f)
            val prog = g.cl((k + rise) / nb - recoil / nb * nb * 0.2f)
            f4("B", prog * g.rad * 2.1f)
        },
        ModType.WEDGE_FAN_WIPE to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float r = max(length(float2(dx, dy)), 1.0);
    float a = turnsOf(dy, dx) + B.y;
    float k = floor(a * B.x);
    float kk = mod(k, B.x);
    float q = clamp(f * 1.7 - (kk / B.x) * 0.7, 0.0, 1.0);
    if (q >= 0.999) return 1.0;
    float c = abs(a * B.x - k - 0.5) * 2.0;
    return sm(-s, s, (q - c) / B.x * T * r * 0.25);""") { g -> f4("B", g.i("wedges").coerceAtLeast(1).toFloat(), g.p("angle") / 360f) },
    )
}
