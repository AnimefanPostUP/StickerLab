package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tan

/**
 * Warp ports (same body format as [GpuWarps]) of the drop-in effects of `ext/Distort2Fx.kt`.
 * `bnd` = the layer's bounds (left, top, right, bottom), `ctr` = the anchor.
 */
object GpuWarpsExt2 {
    private fun bw(g: Gx) = g.bounds.width().coerceAtLeast(1f)
    private fun bh(g: Gx) = g.bounds.height().coerceAtLeast(1f)
    private fun rad(g: Gx, k: String) = Math.toRadians(g.p(k).toDouble()).toFloat()

    val PORTS: Map<EffectType, Port> = mapOf(
        EffectType.WATER_REFLECT_RIPPLE to Port("""
    float d = y - A.x - B.x;
    if (d > 0.0) {
        if (d >= A.y) { o.z = 0.0; } else {
            float k = d / A.y;
            float ph = T * (d / A.w - sp * t) + 0.8 * sin(x / (A.w * 2.3));
            float r = A.z * (0.3 + k) * sin(ph);
            o.xy = float2(x + r, A.x - d + 0.4 * r * cos(ph));
            o.z = B.y * (1.0 - k);
            o.w = 0.1 * amt * cos(ph) - 0.08;
        }
    }""") { g ->
            f4("A", g.bounds.bottom, ((0.2f + 0.8f * g.p("size")) * bh(g)).coerceAtLeast(2f), g.amt * 0.04f * g.u, (g.p("wave") * g.u).coerceAtLeast(2f))
            f4("B", g.p("gap") * g.u, g.p("strength"))
        },
        EffectType.PINCH_ROAM to Port("""
    float dx = x - A.x; float dy = y - A.y;
    float r1 = shapeLen(dx, dy, B.x) / A.z; float r2 = r1 * r1;
    if (r2 < 1.0) {
        float f = 1.0 - r2; float s = 1.0 + A.w * f * f;
        o.xy = A.xy + float2(dx, dy) * s;
        o.w = -0.15 * amt * f;
    }""") { g ->
            val pr = g.p("path"); val at = TAU * g.sp * g.t; val route = g.i("route")
            f4("A", g.cx + g.bounds.width() * 0.35f * pr * roamX(route, at), g.cy + g.bounds.height() * 0.3f * pr * roamY(route, at),
                ((0.15f + g.p("size") * 0.8f) * g.rad).coerceAtLeast(2f), g.amt * 1.5f)
            f4("B", g.i("shape").toFloat())
        },
        EffectType.LENS_SWAP to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float rn2 = (dx * dx + dy * dy) / (A.z * A.z);
    float f = max(0.2, 1.0 + A.y * rn2) / A.x;
    o.xy = ctr + float2(dx, dy) * f;
    o.w = -0.25 * max(0.0, A.y) * rn2;""") { g ->
            val zk = d2LensSwap(g)
            f4("A", zk[0], zk[1], g.rad * 1.2f)
        },
        EffectType.ANAMORPHIC_SQUEEZE to Port("""
    float dy = (y - ctr.y) / rad;
    o.x = ctr.x + (x - ctr.x) * A.x * (1.0 + A.z * dy * dy);
    o.y = ctr.y + (y - ctr.y) / A.y;""") { g ->
            val k = g.pulse(); val flip = g.i("flip") == 1
            fun way(v: Float) = if (flip) 1f / v else v
            f4("A", way(1f + g.amt * 0.5f * k), way(1f + g.amt * 0.08f * k), g.p("bend") * 0.3f * g.amt * k)
        },
        EffectType.PANINI_PROJECT to Port("""
    float xx = (x - ctr.x) / A.z; float yy = (y - ctr.y) / A.z; float d = A.y;
    float k = xx * xx / ((d + 1.0) * (d + 1.0));
    float dsc = max(0.0, k * k * d * d - (k + 1.0) * (k * d * d - 1.0));
    float clon = clamp((-k * d + sqrt(dsc)) / (k + 1.0), -1.0, 1.0);
    float s = (d + 1.0) / max(0.01, d + clon);
    float lon = atan(xx, s * clon);
    if (abs(lon) > 1.45) { o.z = 1.0 - A.x; } else {
        float sx = tan(lon); float sy = yy / s / cos(lon);
        o.xy = float2(x + (ctr.x + sx * A.z - x) * A.x, y + (ctr.y + sy * A.z - y) * A.x);
    }""") { g ->
            f4("A", g.amt * g.pulse(), g.p("dist"), (0.35f + 1.2f * (1f - g.p("size"))) * g.rad)
        },
        EffectType.STEREO_PLANET to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float f0 = length(float2(dx, dy)) / A.x;
    if (f0 > 1.0) { o.z = 1.0 - amt; } else {
        float a = atan(dx, -dy) / T;
        float ux = fract((a + 0.5 + A.y) * B.z); if (B.w > 0.5) ux = 1.0 - abs(2.0 * ux - 1.0);
        float v = A.z > 0.5 ? f0 : 1.0 - f0;
        float sx = clamp(bnd.x + ux * B.x, bnd.x + 0.5, bnd.z - 0.5);
        float sy = clamp(bnd.y + v * B.y, bnd.y + 0.5, bnd.w - 0.5);
        o.xy = float2(x + (sx - x) * amt, y + (sy - y) * amt);
        o.w = 0.15 * amt * smoothstep(0.85, 1.0, f0);
    }""") { g ->
            f4("A", ((0.3f + 0.9f * g.p("size")) * g.rad).coerceAtLeast(2f), g.sp * g.t + g.p("angle") / 360f, if (g.p("inv") > 0.5f) 1f else 0f)
            f4("B", g.bounds.width(), g.bounds.height(), g.i("repeat").coerceAtLeast(1).toFloat(), if (g.i("mirror") == 1) 1f else 0f)
        },
        EffectType.MIRRORBALL_WARP to Port("""
    float nx = (x - ctr.x) / A.x; float ny = (y - ctr.y) / A.x; float r2 = nx * nx + ny * ny;
    if (r2 < 1.0) {
        float nz = sqrt(1.0 - r2);
        float lat = asin(clamp(ny, -1.0, 1.0)); float lon = atan(nx, nz) + A.z;
        float fa = lat / A.y; float fo = lon / A.y;
        float ia = floor(fa); float io = floor(fo);
        float ql = (ia + 0.5) * A.y; float qo = (io + 0.5) * A.y - A.z;
        float cq = cos(ql);
        float fx = cq * sin(qo); float fy = sin(ql); float fz = cq * cos(qo);
        o.xy = ctr + float2(2.0 * fz * fx, 2.0 * fz * fy) * A.w;
        float e = min(min(fa - ia, 1.0 - fa + ia), min(fo - io, 1.0 - fo + io));
        float h = ghash(ia, mod(io, B.x), 5.0);
        float sk = max(0.0, sin(T * (2.0 * B.y * t + h)));
        sk = sk * sk; sk = sk * sk; sk = sk * sk;
        o.w = -B.z * (1.0 - smoothstep(0.0, 0.08, e)) + amt * 0.6 * sk + 0.15 * (nz - 0.5);
    }""") { g ->
            val nt = g.i("tiles").coerceAtLeast(2)
            f4("A", ((0.3f + 0.8f * g.p("size")) * g.rad).coerceAtLeast(2f), PIF / nt, TAU * g.sp * g.t, max(g.bounds.width(), g.bounds.height()) * 0.5f)
            f4("B", (2 * nt).toFloat(), g.n.toFloat(), g.p("edge"))
        },
        EffectType.DROPLET_LENS_GRID to Port("""
    float iy = floor((y - A.w) / A.x); float sh = (B.x > 0.5 && mod(iy, 2.0) > 0.5) ? 0.5 : 0.0; float ix = floor((x - A.z) / A.x - sh);
    float2 cc = float2(A.z + (ix + 0.5 + sh) * A.x, A.w + (iy + 0.5) * A.x);
    float h = ghash(ix, iy, 3.0);
    float rr = A.x * 0.45 * B.y * (0.85 + 0.15 * sin(T * (sp * t + h)));
    float dx = x - cc.x; float dy = y - cc.y; float q2 = (dx * dx + dy * dy) / (rr * rr);
    if (q2 < 1.0 && cc.x > bnd.x && cc.x < bnd.z && cc.y > bnd.y && cc.y < bnd.w) {
        o.xy = cc - float2(dx, dy) * A.y;
        float hx = dx / rr + 0.4; float hy = dy / rr + 0.4;
        o.w = -0.3 * q2 * q2 + 0.4 * exp(-(hx * hx + hy * hy) * 25.0);
    }""") { g ->
            val zoom = 1f + 3f * g.amt
            f4("A", ((0.08f + 0.3f * g.p("size")) * g.u).coerceAtLeast(4f), if (g.i("view") == 1) -1f / zoom else zoom, g.bounds.left, g.bounds.top)
            f4("B", g.i("layout").toFloat(), g.p("fill"))
        },
        EffectType.PEEPHOLE_FISH to Port("""
    float dx = x - A.x; float dy = y - A.y; float r = shapeLen(dx, dy, B.z); float rn = r / A.z;
    if (rn < 1.0) {
        if (r > 0.01) { float sr = B.y * tan(rn * A.w) / B.x; o.xy = A.xy + float2(dx, dy) * sr / r; }
        o.w = -0.8 * amt * smoothstep(0.7, 1.0, rn);
    } else { o.w = -0.85 * amt; }""") { g ->
            val hr = ((0.4f + 0.8f * g.p("size")) * g.rad).coerceAtLeast(2f)
            val far = g.p("drift"); val phi = 0.3f + 1.05f * g.amt
            f4("A", g.cx + 0.08f * hr * far * cos(TAU * g.sp * g.t), g.cy + 0.08f * hr * far * sin(TAU * g.sp * g.t), hr, phi)
            f4("B", tan(phi), hr * (1f + 1.6f * g.amt), g.i("shape").toFloat())
        },
        EffectType.WATER_GLASS_BEND to Port("""
    float dx = x - ctr.x; float nx = dx / A.x;
    if (abs(nx) < 1.0) {
        float wl = A.y + A.z * nx; float e = nx * nx; float e4 = e * e; e4 = e4 * e4;
        float hg = (nx + 0.55) / 0.1; float hl = exp(-hg * hg);
        if (y > wl) {
            float xs = ctr.x - dx * (0.6 + 0.6 * e);
            float dm = (y - wl) / B.x;
            o.x = x + (xs - x) * amt;
            o.y = y + 0.01 * u * amt * sin(T * ((y - wl) / A.w - sp * t));
            o.w = -0.3 * e4 + 0.25 * hl - 0.05 + 0.3 * exp(-dm * dm);
        } else {
            o.x = x - dx * 0.08 * e * amt;
            o.w = -0.15 * e4 + 0.2 * hl;
        }
    }""") { g ->
            f4("A", ((0.15f + 0.7f * g.p("size")) * g.rad).coerceAtLeast(2f), g.bounds.top + g.p("level") * g.bounds.height(),
                0.04f * g.u * g.p("slosh") * sin(TAU * g.sp * g.t), (0.08f * g.u).coerceAtLeast(2f))
            f4("B", 0.012f * g.u + 1f)
        },
        EffectType.PRISM_SPLIT_SHIFT to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = length(float2(dx, dy));
    if (r > A.y) {
        float a0 = fract(turnsOf(dy, dx) - A.z);
        float fi = a0 * A.x; float idx = floor(fi); float e = fi - idx;
        float da = T * ((idx + 0.5) / A.x + A.z);
        o.xy = float2(x - A.w * cos(da), y - A.w * sin(da));
        float ed = min(e, 1.0 - e) * T / A.x * r;
        o.w = 0.3 * amt * (1.0 - smoothstep(0.0, B.x, ed)) + 0.06 * amt * cos(da);
    }
    if (A.y > 0.0) o.w += 0.3 * amt * (1.0 - smoothstep(0.0, B.x, abs(r - A.y)));""") { g ->
            val nf = g.i("facets").coerceAtLeast(2); val br = g.p("breath")
            f4("A", nf.toFloat(), g.p("size") * g.rad * 0.8f, g.sp * g.t / nf + g.p("angle") / 360f, g.amt * 0.3f * g.rad * ((1f - br) + br * sin(TAU * g.sp * g.t)))
            f4("B", 0.012f * g.u + 1f)
        },
        EffectType.CYL_LENS_SLIDE to Port("""
    for (int j = 0; j < 5; j++) {
        if (float(j) >= B.y) break;
        float bx = A.x + (j == 0 ? A.w : fract(A.w + float(j) / B.y)) * B.x;
        float dx = x - bx; float nx = dx / A.y;
        if (abs(nx) < 1.0) {
            float c = sqrt(1.0 - nx * nx);
            o.x = bx + dx / (1.0 + A.z * c);
            float hg = (nx + 0.4) / 0.15;
            o.w = 0.25 * amt * exp(-hg * hg) - 0.2 * amt * (1.0 - c);
            break;
        }
    }""") { g ->
            val bwid = ((0.08f + 0.5f * g.p("size")) * g.rad).coerceAtLeast(2f)
            val q = if (g.sp == 0) 0.5f else g.fr(g.sp * g.t)
            f4("A", g.bounds.left - bwid, bwid, g.amt * 1.5f, q)
            f4("B", g.bounds.width() + 2f * bwid, g.i("bars").coerceIn(1, 5).toFloat())
        },
        EffectType.KALEIDO_ZOOM to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = max(0.5, length(float2(dx, dy)));
    float a = atan(dy, dx) + PI * 0.5 - B.y;
    float p2 = 2.0 * A.x; a = a - floor(a / p2) * p2; if (a > A.x) a = p2 - a;
    float lf = fract(log(r / A.z) / A.y - A.w * B.z);
    float rs = A.z * exp(lf * A.y);
    float sa = a - A.x * 0.5 - PI * 0.5 + T * A.w * B.w;
    o.xy = ctr + float2(cos(sa), sin(sa)) * rs;
    o.w = -0.2 * (1.0 - smoothstep(0.0, 0.12, lf));
    o.z = 1.0 - smoothstep(B.x * 0.85, B.x, r);""") { g ->
            f4("A", PIF / g.i("mirrors").coerceAtLeast(1), ln(1.5f + 4f * g.amt), 0.18f * g.rad, g.sp * g.t)
            f4("B", 1.15f * g.rad, rad(g, "angle"), if (g.i("dir") == 1) -1f else 1f, g.i("turns").toFloat())
        },
        EffectType.DOUBLE_TWIRL to Port("""
    float2 pp = float2(x, y);
    float2 d1 = pp - A.xy; float r1 = length(d1) / B.x;
    if (r1 < 1.0) {
        float a = B.y * (1.0 - r1) * (1.0 - r1); float c = cos(a); float s = sin(a);
        pp = A.xy + float2(d1.x * c - d1.y * s, d1.x * s + d1.y * c);
    }
    float2 d2 = pp - A.zw; float r2 = length(d2) / B.x;
    if (r2 < 1.0) {
        float a = B.z * (1.0 - r2) * (1.0 - r2); float c = cos(a); float s = sin(a);
        pp = A.zw + float2(d2.x * c - d2.y * s, d2.x * s + d2.y * c);
    }
    o.xy = pp;""") { g ->
            val ar = rad(g, "angle"); val ex = cos(ar) * g.p("apart") * g.rad; val ey = sin(ar) * g.p("apart") * g.rad
            f4("A", g.cx + ex, g.cy + ey, g.cx - ex, g.cy - ey)
            val th = g.amt * 3f * sin(TAU * g.sp * g.t)
            f4("B", ((0.25f + 0.8f * g.p("size")) * g.rad).coerceAtLeast(2f), th, if (g.i("way") == 1) th else -th)
        },
        EffectType.SPIRAL_ZOOM_OUT to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float f = exp(-length(float2(dx, dy)) / A.x);
    float a = -A.y * f; float s = 1.0 + A.z * f; float c = cos(a); float sn = sin(a);
    o.xy = ctr + float2(dx * c - dy * sn, dx * sn + dy * c) / s;
    o.w = 0.1 * A.w * amt * f;""") { g ->
            val k = g.pulse()
            f4("A", ((0.3f + 1.2f * g.p("size")) * g.rad).coerceAtLeast(2f), k * g.amt * PIF * 1.5f * g.p("twist"), k * g.amt * 1.5f * g.p("zoom"), k)
        },
        EffectType.WHIRLPOOL_DRAIN to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = length(float2(dx, dy)); float rn = r / A.x;
    float a = A.y * 0.25 / (rn + 0.25); float c = cos(a); float sn = sin(a);
    o.xy = ctr + float2(dx * c - dy * sn, dx * sn + dy * c) * A.z;
    if (B.x > 0.0) o.z = smoothstep(A.w * 0.5, A.w + 1.0, r);
    o.w = -0.45 * B.x * exp(-rn * 2.0);""") { g ->
            val k = d2Drain(g); val pr = ((0.4f + g.p("size")) * g.rad).coerceAtLeast(2f)
            f4("A", pr, g.amt * 8f * k * (if (g.i("flip") == 1) -1f else 1f), 1f + 4f * k, k * g.p("hole") * pr)
            f4("B", k)
        },
        EffectType.TORNADO_COLUMN to Port("""
    float yn = clamp((y - bnd.y) / A.w, 0.0, 1.0);
    float cw = A.x * (1.0 - B.x * yn);
    float ph = T * ((y - bnd.y) / A.y + sp * t);
    float cc = ctr.x + 0.25 * A.x * amt * sin(T * ((y - bnd.y) / (A.y * 1.7) + sp * t));
    float dx = x - cc; float nx = dx / cw;
    if (abs(nx) < 1.0) {
        float a = asin(nx) + A.z + amt * 3.0 * sin(ph);
        float sx = cc + cw * sin(a);
        float e = smoothstep(0.75, 1.0, abs(nx));
        o.x = sx + (x - sx) * e;
        o.w = (-0.3 * (1.0 - sqrt(1.0 - nx * nx)) + 0.12 * amt * cos(a)) * (1.0 - e);
    }""") { g ->
            f4("A", ((0.1f + 0.6f * g.p("size")) * g.rad).coerceAtLeast(2f), (0.5f * bh(g)).coerceAtLeast(2f), TAU * g.sp * g.t, bh(g))
            f4("B", g.p("taper"))
        },
        EffectType.TWIST_BANDS to Port("""
    float bf = clamp((y - bnd.y) / A.x, 0.0, 0.9999) * A.y; float b = floor(bf); float fb = bf - b;
    float ph = A.z < 0.5 ? ghash(b, 11.0, 0.0) : (A.z < 1.5 ? b / A.y : mod(b, 2.0) * 0.5);
    float th = amt * 1.4 * sin(T * (sp * t + ph));
    float c = cos(th);
    if (abs(c) < 0.15) c = c < 0.0 ? -0.15 : 0.15;
    o.x = ctr.x + (x - ctr.x) / c;
    o.w = 0.3 * (abs(c) - 1.0) * amt + (c < 0.0 ? -0.12 : 0.0) - 0.15 * amt * (1.0 - smoothstep(0.0, 0.08, min(fb, 1.0 - fb)));""") { g ->
            f4("A", bh(g), g.i("bands").coerceAtLeast(1).toFloat(), g.i("order").toFloat())
        },
        EffectType.PAGE_CURL_LOOP to Port("""
    float pp = (x - B.z) * A.x + (y - B.w) * A.y;
    float d = pp - B.x;
    if (d >= 0.0) {
        if (d <= A.w) {
            float th = asin(clamp(d / A.w, 0.0, 1.0));
            float sb = B.x + (PI - th) * A.w; float sf = B.x + th * A.w;
            if (sb <= A.z) {
                o.xy = float2(x, y) + (sb - pp) * A.xy;
                o.w = C.x - 0.25 * amt * cos(th);
            } else if (sf <= A.z) {
                o.xy = float2(x, y) + (sf - pp) * A.xy;
                o.w = -0.25 * amt * sin(th);
            } else { o.w = -B.y; }
        } else { o.w = -B.y * exp(-(d - A.w) / A.w); }
    }""") { g ->
            val c = d2Curl(g)
            f4("A", c[0], c[1], c[2], c[3])
            f4("B", c[4], c[5], c[6], c[7])
            f4("C", g.p("paper"))
        },
        EffectType.CYL_ROLL to Port("""
    float nx = (x - ctr.x) / A.x;
    if (abs(nx) >= 1.0) { o.z = 0.0; } else {
        float a = asin(nx);
        float sx = bnd.x + fract((a * A.x + A.z * 0.5 + A.y) / A.z) * A.z;
        o.x = clamp(sx, bnd.x + 0.5, bnd.z - 0.5);
        float c = sqrt(1.0 - nx * nx); float hg = (nx - A.w) / 0.2;
        o.w = amt * (0.4 * (c - 1.0) + 0.25 * exp(-hg * hg));
    }""") { g ->
            val w = bw(g)
            f4("A", ((0.25f + 0.75f * g.p("size")) * w * 0.5f).coerceAtLeast(2f), g.sp * g.t * w, w, g.p("shine"))
        },
        EffectType.ORIGAMI_CREASE to Port("""
    float gx = (x - A.z) / A.x; float gy = (y - A.w) / A.x;
    float ix = floor(gx); float iy = floor(gy); float fx = gx - ix; float fy = gy - iy;
    bool ev = (B.y > 0.5 && B.y < 1.5) || mod(ix + iy, 2.0) < 0.5;
    float tri = B.y > 1.5 ? 0.0 : ev ? (fx > fy ? 1.0 : 0.0) : (fx + fy > 1.0 ? 1.0 : 0.0);
    float h = ghash(ix, iy, 20.0 + tri);
    float da = T * ghash(ix, iy, 30.0 + tri);
    float sw = sin(T * (sp * t + h));
    o.xy = float2(x, y) + A.y * sw * float2(cos(da), sin(da));
    float dg = B.y > 1.5 ? 1.0 : (ev ? abs(fx - fy) : abs(fx + fy - 1.0)) * 0.70710677;
    float bd = min(min(fx, 1.0 - fx), min(fy, 1.0 - fy));
    o.w = 0.15 * amt * sw * cos(da - 0.8) - 0.25 * amt * (1.0 - smoothstep(0.0, B.x, min(dg, bd) * A.x));""") { g ->
            val s = ((0.15f + 0.6f * g.p("size")) * g.rad).coerceAtLeast(4f)
            f4("A", s, g.amt * 0.25f * s, g.bounds.left, g.bounds.top)
            f4("B", 0.01f * g.u + 1f, g.i("cut").toFloat())
        },
        EffectType.CUBE_CORNER to Port("""
    float xx = x - ctr.x; float ax = abs(xx);
    float den = A.z * A.x - ax * A.y;
    if (den <= 0.01 * A.z) { o.z = 0.0; } else {
        float sxa = ax * A.z / den;
        float pf = (A.z + sxa * A.y) / A.z;
        o.xy = float2(ctr.x + (xx < 0.0 ? -sxa : sxa), ctr.y + (y - ctr.y) * pf);
        float cg = ax / A.w;
        o.w = (xx < 0.0 ? -0.18 : 0.08) * A.y + 0.2 * A.y * exp(-cg * cg);
    }""") { g ->
            val phi = g.amt * (if (g.sp == 0) 1f else 0.7f + 0.3f * sin(TAU * g.sp * g.t))
            f4("A", cos(phi), if (g.i("inner") == 1) -sin(phi) else sin(phi), (0.8f + 2.5f * (1f - g.p("size"))) * g.rad, 0.01f * g.u + 1f)
        },
        EffectType.FAN_FOLD to Port("""
    float dx = x - A.x; float dy = y - A.y; float r = length(float2(dx, dy));
    float rel = atan(dy, dx) + PI * 0.5;
    rel -= T * floor((rel + PI) / T);
    float wv = T * rel / A.z;
    float sa = rel * A.w - B.x * sin(wv) - PI * 0.5;
    o.xy = A.xy + float2(cos(sa), sin(sa)) * r;
    o.w = 0.25 * amt * cos(wv) * B.y;""") { g ->
            val pv = g.anchorAt(0.5f, 0.95f)
            val pa = PIF / g.i("pleats").coerceAtLeast(1); val cl = g.pulse(); val lk = 0.4f + 0.6f * cl
            f4("A", pv.x, pv.y, pa, 1f + 0.5f * g.amt * cl)
            f4("B", g.amt * 0.15f * pa * lk, lk)
        },
        EffectType.CURTAIN_PLEATS to Port("""
    float xn = (x - bnd.x) / A.x; float yn = clamp((y - bnd.y) / A.y, 0.0, 1.0);
    float ph = T * (xn * A.z + A.w * yn * yn);
    o.x = x - amt * 0.3 * A.x / A.z / T * sin(ph) - A.w * yn * yn * A.x * 0.25;
    o.y = y - amt * 0.02 * u * yn * cos(ph);
    o.w = 0.28 * amt * cos(ph) - 0.05 * amt;""") { g ->
            f4("A", bw(g), bh(g), g.i("pleats").coerceAtLeast(1).toFloat(), g.amt * 0.15f * g.p("sway") * sin(TAU * g.sp * g.t))
        },
        EffectType.SPHERE_SLIDE to Port("""
    float ux = (x - ctr.x) / A.x; float uy = (y - ctr.y) / A.x;
    float nx = ux * A.y + uy * A.z; float ny = -ux * A.z + uy * A.y;
    float r2 = nx * nx + ny * ny;
    if (r2 >= 1.0) { o.z = 0.0; } else {
        float nz = sqrt(1.0 - r2);
        float lat = asin(clamp(ny, -1.0, 1.0)); float lon = atan(nx, nz);
        float su = fract((lon / PI + 0.5) * B.z + A.w); if (B.w > 0.5) su = 1.0 - abs(2.0 * su - 1.0); float sv = lat / PI + 0.5;
        o.xy = float2(clamp(bnd.x + su * B.x, bnd.x + 0.5, bnd.z - 0.5), clamp(bnd.y + sv * B.y, bnd.y + 0.5, bnd.w - 0.5));
        float hx = nx + 0.35; float hy = ny + 0.35;
        o.w = amt * (0.45 * (nz - 1.0) + 0.35 * exp(-(hx * hx + hy * hy) * 12.0));
    }""") { g ->
            val ar = rad(g, "angle")
            f4("A", ((0.3f + 0.8f * g.p("size")) * g.rad).coerceAtLeast(2f), cos(ar), sin(ar), g.sp * g.t)
            f4("B", g.bounds.width(), g.bounds.height(), g.i("repeat").coerceAtLeast(1).toFloat(), if (g.i("mirror") == 1) 1f else 0f)
        },
    )
}
