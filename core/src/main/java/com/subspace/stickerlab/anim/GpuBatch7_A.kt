package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuBatch7.EDGE
import com.subspace.stickerlab.anim.GpuBatch7.VOR
import com.subspace.stickerlab.anim.GpuBatch7.dist
import com.subspace.stickerlab.anim.GpuBatch7.flat
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType
import kotlin.math.max
import kotlin.math.sin

/** The ports of `ext/Batch7AFx.kt`. */
internal object GpuBatch7_A {
    val DIST: Map<EffectType, DistPort> = mapOf(
        EffectType.SPIDER_SILK to dist("""
    float lw = max(0.7, S * 0.0024);
    float l = lum(c.rgb);
    o = to(o, float3(l * 0.45 + 0.12, l * 0.45 + 0.15, l * 0.45 + 0.22), 0.55);
    float thr = 0.0; float dew = 0.0; float glint = 0.0; float shine = 0.0;
    for (int j = 0; j < 4; j++) {
        float fj = float(j);
        float an = 0.35 + fj * 0.83 + P5;
        float ca = cos(an); float sa = sin(an);
        float along = qx * ca + qy * sa;
        float nn = P1 * (1.0 - fj * 0.12);
        float u0 = (-qx * sa + qy * ca) * nn + 0.9 * nz2(qx * 2.5, qy * 2.5, fj) + along * along * 1.5 * P3;
        float cell = floor(u0);
        float fu = u0 - cell - 0.5;
        float px0 = abs(fu) / nn * S;
        float wide = lw * (0.6 + 0.8 * ghash(cell, fj, 3.0));
        float a0 = cl(wide - px0 + 0.5) * (0.45 + 0.55 * ghash(cell, fj, 4.0));
        thr = max(thr, a0);
        glint = max(glint, a0 * pow(max(0.0, wave(along * 1.6 - kk * t + ghash(cell, fj, 5.0))), 12.0));
        if (j < 3) {
            float mm = along * P1 * 0.75 + ghash(cell, fj, 6.0);
            float mc = floor(mm);
            if (ghash(cell * 31.0 + mc, fj, 7.0) < P2) {
                float dx = (mm - mc - 0.5) / (P1 * 0.75) * S;
                float dy = fu / nn * S;
                float rr = max(1.6, S * 0.017) * (0.7 + 0.6 * ghash(mc, cell, 8.0));
                float ds = sqrt(dx * dx + dy * dy) / rr;
                if (ds < 1.0) {
                    dew = max(dew, cl((1.0 - ds) * rr));
                    float hx = dx / rr + 0.3; float hy = dy / rr + 0.3;
                    shine = max(shine, cl(1.0 - (hx * hx + hy * hy) * 5.0));
                }
            }
        }
    }
    o = to(o, float3(0.93, 0.95, 1.0), thr * 0.9);
    o = to(o, c_color.rgb, thr * P4);
    o += glint * 0.8;
    float li = lum(c.rgb) * 0.4;
    o = to(o, float3(li + 0.55, li + 0.62, li + 0.72), dew * 0.75);
    o += shine * 0.9 + (1.0 - k) * 0.18;""", listOf("color")) { bkSilkV() },

        EffectType.MATTE_RUBBER to dist("""
    float grain = max(1.6, S * 0.012);
    float4 s = tp(px + P2 * wave(qy * 1.3 + kk * t), py + P2 * wave(qx * 1.4 + kk * t + 0.3));
    float l = lum(s.rgb);
    o = to(float3(l), s.rgb, P5);
    o = to(o, c_color.rgb * (0.5 + l), P4);
    o *= 1.0 - P1 * 0.75;
    o += 0.07;
    o *= 0.55 + 0.6 * difL(n);
    o += (nz2((px - A.y) / grain, (py - A.z) / grain, 3.0) - 0.5) * 0.07 * P3;
    o += (1.0 - k) * (1.0 - k) * 0.05;
    al = s.a;""", listOf("color"), all = true) { bkRubberV() },

        EffectType.SILICONE_SOFT to dist("""
    float br = S * 0.035;
    float wx = P2 * wave(qy * 1.4 - kk * t);
    float wy = P2 * 0.6 * wave(qx * 1.2 - kk * t + 0.25);
    float3 sum = float3(0.0); float sa = 0.0;
    for (int j = 0; j < 9; j++) {
        float an = float(j) * 0.785398;
        float rr = j == 8 ? 0.0 : br;
        float4 s = tp(px + wx + cos(an) * rr, py + wy + sin(an) * rr);
        sum += s.rgb * s.a; sa += s.a;
    }
    float4 mid = tp(px + wx, py + wy);
    if (mid.a <= 0.0) al = 0.0;
    else {
        o = sum / max(sa, 0.001);
        o = to(o, mid.rgb, 0.25);
        o = to(o, c_color.rgb, (0.2 + P1 * 0.4) * P3);
        o *= 0.82 + 0.25 * difL(n);
        float rim = (1.0 - k) * (1.0 - k);
        o = to(o, c_color.rgb * 0.5 + 0.5, rim * 0.7);
        o += specL(n, 9.0) * 0.3 * P4;
        al = mid.a * (1.0 - P1 * 0.4 * k);
    }""", listOf("color"), all = true) { bkSiliconeV() },

        EffectType.LEGO_PLASTIC to dist("""
    float st = P1; float gl = P2;
    float l = lum(c.rgb);
    o = l + (c.rgb - l) * 1.6;
    o = floor(clamp(o, 0.0, 1.0) * st + 0.5) / st;
    o *= 0.88;
    o += 0.04;
    o *= 0.62 + 0.55 * difL(n);
    o += specL(n, 60.0) * gl;
    if (P3 > 0.0) {
        float2 st0 = fract(float2(qx, qy) * P3) - 0.5;
        float sr = length(st0); float lit = st0.x + st0.y;
        o += sr < 0.3 ? 0.05 : -cl(1.0 - (sr - 0.3) * 8.0) * cl(lit * 2.0) * 0.35;
        o += -cl(1.0 - abs(sr - 0.3) * 18.0) * lit * 0.6;
    }
    o += -0.18 * cl(1.5 - abs(d - bv * 1.1)) + 0.1 * cl(1.5 - abs(d - bv * 1.1 - 2.0));
    float sh = 0.05 * wave(kk * t);
    float ux = qx + 0.17 - sh; float uy = qy + 0.2;
    float sl = ux + uy * 0.35;
    float w1 = cl((0.065 - abs(sl)) * S) * cl((0.035 - abs(uy)) * S);
    float w2 = cl((0.018 - abs(sl - 0.11)) * S) * cl((0.035 - abs(uy)) * S);
    o += (w1 + w2) * gl * 0.95;
    float g2 = fract(((qx * cos(P4) + qy * sin(P4)) + (qy * cos(P4) - qx * sin(P4))) * 0.6 - kk * t) - 0.5;
    if (kk != 0.0) o += max(0.0, 1.0 - abs(g2) * 14.0) * 0.25 * gl;""") { bkLegoV() },

        EffectType.FROSTED_ACRYLIC to dist("""
    float br = P1;
    float grain = max(1.5, S * 0.01);
    float3 sum = float3(0.0); float sa = 0.0;
    for (int j = 0; j < 16; j++) {
        float an = float(j) * 2.399963;
        float rr = br * sqrt((float(j) + 0.5) / 16.0);
        float4 s = tp(px + cos(an) * rr, py + sin(an) * rr);
        sum += s.rgb * s.a; sa += s.a;
    }
    o = sum / max(sa, 0.001);
    float l = lum(o);
    o = to(o, c_color.rgb * (0.45 + l * 0.75), P2);
    o += (nz2((px - A.y) / grain, (py - A.z) / grain, 4.0) - 0.5) * 0.12 + 0.05;
    float rim = cl((bv * 0.55 - d) / max(1.0, bv * 0.25));
    o = to(o, c_color.rgb * 0.3 + 0.75, rim * P3);
    float g2 = fract(((qx * cos(P4) + qy * sin(P4)) * 0.8 + (qy * cos(P4) - qx * sin(P4))) * 0.55 - kk * t) - 0.5;
    o += max(0.0, 1.0 - abs(g2) * 7.0) * 0.2;
    al = c.a * (0.82 + 0.18 * rim);""", listOf("color")) { bkAcrylicV() },

        EffectType.STAINED_LEAD to dist("""
    float cell = P1; float lw = P2;
    float xx = (px - A.y) / cell; float yy = (py - A.z) / cell;
    float3 f; float2 at0;
    bkVor(xx, yy, 2.0, f, at0);
    float edge = bkEdge(xx, yy, 2.0) * cell;
    float4 s = tp(A.y + at0.x * cell, A.z + at0.y * cell);
    float3 tc = s.a < 0.4 ? c.rgb : s.rgb;
    float l = lum(tc);
    float ix = floor(at0.x); float iy = floor(at0.y);
    float hue = ghash(ix, iy, 7.0);
    o = l + (tc - l) * 1.8;
    float3 jewel = 0.5 + 0.5 * cos(T * (hue + float3(0.0, 0.33, 0.67)));
    o = to(o, jewel, P3);
    float wavy = nz2(xx * 4.0 + nz2(xx * 2.0, yy * 2.0, 3.0) * 3.0, yy * 4.0, 5.0);
    o *= 0.85 + 0.4 * wavy * P4 + 0.14 * wave(kk * t + hue + (xx + yy) * 0.2);
    float2 h0 = float2(xx, yy) - at0 + 0.18;
    o += cl(1.0 - dot(h0, h0) * 9.0) * 0.22;
    float joint = cl((lw * 2.2 - (f.z - f.x) * cell * 0.8) * 0.7);
    float line = max(cl(lw - edge + 0.5), max(cl(lw * 1.4 - d + 0.5), joint));
    if (line > 0.0) {
        float ed = min(edge, max(0.0, d - lw * 0.4));
        float rnd = cl(1.0 - ed / lw);
        float sheen = 0.55 + 0.55 * rnd + 0.25 * nz2(xx * 9.0, yy * 9.0, 8.0) + joint * 0.25;
        o = to(o, c_color.rgb * sheen, line);
    }""", listOf("color"), VOR + EDGE) { bkLeadV() },

        EffectType.LAVA_GLASS to dist("""
    float xx = (qx - n.x * 0.08) * P1; float yy = (qy - n.y * 0.08) * P1;
    float wx = loopN(xx, yy, 1.0) - 0.5;
    float wy = loopN(xx, yy, 9.0) - 0.5;
    float f0 = nz2(xx + wx * 3.2, yy + wy * 3.2, 4.0);
    float vein = cl(1.0 - abs(f0 - 0.5) * P2);
    float pool = cl((nz2(xx * 0.8 + wy * 2.0, yy * 0.8 - wx * 2.0, 6.0) - P3) * 3.0);
    float l = lum(c.rgb);
    o = float3(0.09 + c.r * 0.22 + l * 0.05, 0.02 + c.g * 0.12, 0.04 + c.b * 0.15);
    o = to(o, c_color.rgb * 0.7, pool * 0.65);
    o = to(o, c_color.rgb, vein * 0.95);
    o = to(o, c_core.rgb, cl(vein * vein * vein * (0.35 + pool)));
    float rim = (1.0 - k) * (1.0 - k);
    o *= 1.0 - rim * 0.4;
    o += specL(n, 40.0) * 0.85 + cl(1.0 - abs(k - 0.25) * 8.0) * max(0.0, -n.y * 0.7 - n.x * 0.5) * 0.45;
    o += c_color.rgb * rim * max(0.0, n.y) * 0.6;""", listOf("color", "core")) { bkLavaV() },

        EffectType.BLOWN_GLASS to dist("""
    float rq = sqrt(qx * qx + qy * qy);
    float an = atan(qy, qx) / T;
    float s1 = wave(an * P2 + rq * (1.0 + P1 * 5.0) - kk * t + 0.15 * wave(rq * 2.0 + an * 2.0));
    float s2 = wave(an * 5.0 - rq * (2.0 + P1 * 3.0) + kk * t);
    float band = cl(0.5 + s1 * 1.6);
    float rim = (1.0 - k) * (1.0 - k);
    o = to(c_color.rgb, c_color2.rgb, band);
    float thread = cl((s2 - 0.75) * 5.0);
    o = to(o, float3(1.0), thread * P3);
    o *= 0.7 + lum(c.rgb) * 0.5;
    o = to(o, c.rgb, 0.25);
    o = to(o, float3(1.0), rim * 0.75);
    float cres = cl(1.0 - abs(k - 0.45) * 6.0) * cl((-n.x * 0.6 - n.y * 0.8 - 0.25) * 3.0);
    float low = cl(1.0 - abs(k - 0.25) * 8.0) * cl((n.x * 0.6 + n.y * 0.8 - 0.45) * 3.0);
    o += cres * 0.9 + low * 0.55 + specL(n, 80.0);
    al = c.a * cl(P4 + rim * 0.6 + band * 0.14 + thread * 0.3 + cres + low);""", listOf("color", "color2")) { bkBlownV() },

        EffectType.SEA_GLASS to dist("""
    float fr0 = P1; float cell = P2;
    float xx = (px - A.y) / cell; float yy = (py - A.z) / cell;
    float4 s = tp(px + (nz2(xx, yy, 1.0) - 0.5) * cell * 2.4 * fr0, py + (nz2(xx, yy, 2.0) - 0.5) * cell * 2.4 * fr0);
    float3 tc = s.a < 0.5 ? c.rgb : s.rgb;
    float l = lum(tc);
    o = c_color.rgb * (0.5 + 0.65 * l);
    o = to(o, tc, P3);
    o = to(o, float3(0.92, 0.96, 0.95), 0.16 + fr0 * 0.14);
    o += (nz2(xx * 2.1, yy * 2.1, 3.0) - 0.5) * 0.3 * fr0;
    o += cl((nz2(xx * 0.9, yy * 0.9, 4.0) - 0.74) * 6.0) * 0.22 * fr0;
    float c0 = wave(qx * 2.2 + 0.3 * wave(qy * 1.7 + kk * t) + kk * t);
    float c1 = wave(qy * 2.6 + 0.3 * wave(qx * 1.9 - kk * t));
    o += max(0.0, 1.0 - abs(c0 + c1) * 1.8) * 0.13 * P4;
    o *= 0.82 + 0.26 * difL(n);
    o += (1.0 - k) * (1.0 - k) * 0.16;
    al = c.a * (0.85 + 0.1 * (1.0 - k));""", listOf("color")) { bkSeaV() },

        EffectType.WATER_DROPLET_SKIN to dist("""
    float cell = P1; float den = P2;
    o *= 0.94;
    float best = 9.0; float shadow = 0.0; float2 dd = float2(0.0); float rad0 = 1.0;
    for (int layer = 0; layer < 2; layer++) {
        float fl = float(layer) * 5.0;
        float cs = cell * (layer == 0 ? 1.0 : 0.45);
        float gx = (px - A.y) / cs; float gy = (py - A.z) / cs;
        float ix = floor(gx); float iy = floor(gy);
        for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
            float ax = ix + float(i); float ay = iy + float(j);
            if (ghash(ax, ay, fl) > den) continue;
            float rr = 0.2 + 0.2 * ghash(ax, ay, fl + 1.0);
            float ox = gx - (ax + 0.2 + 0.6 * ghash(ax, ay, fl + 2.0));
            float oy = gy - (ay + 0.2 + 0.6 * ghash(ax, ay, fl + 3.0));
            if (ghash(ax, ay, fl + 4.0) < 0.35) oy -= 0.1 * P4 * wave(kk * t + ghash(ax, ay, 21.0));
            float ev = sqrt(ox * ox + oy * oy * 0.85) / rr;
            if (ev < 1.0 && ev < best) { best = ev; dd = float2(ox, oy) * cs; rad0 = rr * cs; }
            float sx = ox - rr * 0.25; float sy = oy - rr * 0.35;
            shadow = max(shadow, cl((1.15 - sqrt(sx * sx + sy * sy * 0.85) / rr) * 3.0));
        }
    }
    if (best < 1.0) {
        float pull = 0.55 * (1.0 - best * best) * P3 + 0.1;
        float4 s = tp(px - dd.x * pull, py - dd.y * pull);
        o = s.a > 0.3 ? s.rgb : c.rgb;
        o *= 1.04;
        float ex = dd.x / rad0; float ey = dd.y / rad0;
        o += -cl((best - 0.6) * 2.5) * cl(0.6 - ey) * 0.4;
        o += cl((ey - 0.15) * 1.6) * cl(1.0 - abs(best - 0.65) * 3.0) * 0.4;
        float hx = ex + 0.36; float hy = ey + 0.4;
        o += cl((0.3 - sqrt(hx * hx + hy * hy)) * 7.0) * 0.95;
    } else o *= 1.0 - shadow * P5;
    o += (1.0 - k) * 0.08;""") { bkDropV() },
    )

    val PASS: Map<EffectType, Port> = mapOf(
        EffectType.VINYL_RECORD to flat("""
    float lab = P1 * 0.52;
    float groove = max(3.2, S * 0.022 * P2);
    float rq = sqrt(qx * qx + qy * qy);
    float rr = rq * S;
    float edge = cl((0.62 - rq) * S + 0.5);
    if (edge <= 0.0) al = 0.0;
    else {
        float an = atan(qy, qx);
        o = P4 > 0.5 ? c_disc.rgb : float3(0.055, 0.055, 0.065);
        float gr = wave(rr / groove);
        float spin = PI * kk * t;
        float wedge = pow(max(0.0, cos(2.0 * (an + 0.7 - spin))), 10.0);
        float wedge2 = pow(max(0.0, cos(2.0 * (an - 0.2 - spin))), 40.0);
        float band = (rq > lab * 1.12 && rq < 0.58) ? 1.0 : 0.0;
        o += (0.06 * gr + (wedge * (0.22 + 0.14 * gr) + wedge2 * 0.2) * P3) * band + wedge * 0.06 * P3;
        o += cl(1.5 - abs(rq - 0.605) * S) * 0.18;
        if (rq < lab) {
            float ang = an - T * kk * t;
            float sc = rr / (lab * S) * 0.5 * S;
            float4 s = tp(A.y + cos(ang) * sc, A.z + sin(ang) * sc);
            o = c_color.rgb * (0.8 + 0.2 * cos(2.0 * ang));
            o = to(o, s.rgb, s.a);
        }
        o = to(o, c_color.rgb, cl((lab * S * 0.07 - abs(rr - lab * S)) + 0.5));
        if (rr < max(1.5, S * 0.02)) o = float3(0.85, 0.85, 0.88);
        al = edge;
    }""", listOf("color", "disc")) { bkVinylV() },

        EffectType.JELLY_CUBE to flat("""
    float hs = P1; float wb = P2;
    float dep = hs * P3;
    float bob = wave(kk * t);
    float up = cl((hs - qy) / (2.0 * hs));
    float xx = qx + dep * 0.5 - wb * up * wave(kk * t + 0.25) * 1.6;
    float yy = (qy - dep * 0.5 - hs) / (1.0 + wb * bob * 1.2) + hs;
    float x1 = xx / (1.0 - wb * bob * 0.7);
    float front = box(P4, x1, yy, hs);
    float side = 9.0; float at0 = 1.0;
    for (int j = 1; j <= 6; j++) {
        float f = float(j) / 6.0;
        float bd = box(P4, x1 - dep * f, yy + dep * f, hs);
        if (bd < side) { side = bd; if (bd < 0.0 && at0 == 1.0) at0 = f; }
    }
    float inF = cl(0.5 - front * S);
    float inS = cl(0.5 - min(side, front) * S);
    if (inS <= 0.0) al = 0.0;
    else {
        float4 s = tp(px - qx * S + x1 * 0.6 * S / hs, py - qy * S + yy * 0.6 * S / hs);
        float glow = cl(1.0 - (x1 * x1 + yy * yy) / (hs * hs * 1.3)) * (0.75 + 0.25 * wave(kk * t + 0.5)) * P5;
        float3 tint = c_color.rgb;
        o = tint;
        float av = 0.72;
        if (inF > 0.0) {
            o = to(o, s.rgb, s.a * inF * 0.78);
            o += tint * glow * 0.3 + glow * 0.12;
            av = 0.72 + s.a * 0.2;
            o += cl(1.0 - abs(front + hs * 0.14) / (hs * 0.07)) * cl((-x1 - yy) / hs) * 0.55;
            o += cl(1.0 + front * S / max(1.5, S * 0.018)) * 0.4;
        }
        if (inF < 1.0) {
            bool topF = yy < -hs + dep * 0.2 && x1 - dep * 0.5 < hs;
            float3 face = tint * (topF ? 1.25 : 0.68) + (topF ? 0.12 : 0.0);
            o += (face - o) * (1.0 - inF);
            o += cl(1.0 + side * S / max(1.5, S * 0.018)) * 0.3;
            o += (1.0 - at0) * 0.06;
        }
        al = av * inS;
    }""", listOf("color"), """
float box(float round0, float bx, float by, float hs) {
    float rc = hs * round0;
    float ax = abs(bx) - (hs - rc); float ay = abs(by) - (hs - rc);
    return length(float2(max(ax, 0.0), max(ay, 0.0))) + min(max(ax, ay), 0.0) - rc;
}
""") { bkJellyV() },
    )

    val WARPS: Map<EffectType, Port> = mapOf(
        EffectType.GELATIN_WOBBLE to Port("""
    float bx = A.x; float bot = A.y; float bw = A.z; float bh = A.w;
    float upv = max(0.0, (bot - y) / bh);
    float jig = sin(T * (upv * C.x - sp * t)) * amt * bw * 0.025 * upv;
    float qx = (x - bx - B.x * upv * upv - jig) / B.y + bx;
    float qy = bot - (bot - y) / B.z;
    o.x = qx; o.y = qy;
    float hx = (qx - bx) / bw;
    float hy = (qy - bot) / bh + 1.0;
    float arc = hy - 0.17 - hx * hx * 0.55;
    float light = clamp(1.0 - abs(arc) / 0.065, 0.0, 1.0) * clamp((0.34 - abs(hx)) * 6.0, 0.0, 1.0) * 0.75;
    float gx = (hx + 0.22) / 0.06; float gy = (hy - 0.33) / 0.045;
    light += clamp(1.6 - (gx * gx + gy * gy), 0.0, 1.0) * 0.7;
    light += clamp(1.0 - hy * 2.2, 0.0, 1.0) * 0.22;
    light -= clamp((hy - 0.72) * 2.5, 0.0, 1.0) * 0.18;
    o.w = light * B.w * amt;
    return o;""") { g ->
            val kk = g.sp
            val bw = max(4f, g.bounds.width()); val bh = max(4f, g.bounds.height())
            val sway = if (kk == 0) 0.55f else sin(TAU * kk * g.t)
            val squash = if (kk == 0) 0.4f else sin(TAU * kk * g.t + 1.7f)
            f4("A", g.bounds.centerX(), g.bounds.bottom, bw, bh)
            f4("B", sway * g.amt * bw * 0.14f, 1f - squash * g.amt * 0.08f * g.p("squash"), 1f + squash * g.amt * 0.12f * g.p("squash"), g.p("gloss")); f4("C", g.p("waves"))
        },
    )
}
