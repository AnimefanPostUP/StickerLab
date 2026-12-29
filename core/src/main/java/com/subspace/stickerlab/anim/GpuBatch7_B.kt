package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuBatch7.EDGE
import com.subspace.stickerlab.anim.GpuBatch7.VOR
import com.subspace.stickerlab.anim.GpuBatch7.dist
import com.subspace.stickerlab.anim.GpuBatch7.flat
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType

/** The ports of `ext/Batch7BFx.kt`. */
internal object GpuBatch7_B {
    val DIST: Map<EffectType, DistPort> = mapOf(
        EffectType.OIL_SLICK to dist("""
    float xx = qx * P2; float yy = qy * P2;
    float wx = loopN(xx, yy, 1.0) - 0.5;
    float wy = loopN(xx, yy, 9.0) - 0.5;
    float f0 = nz2(xx + wx * 2.6, yy + wy * 2.6, 4.0);
    float f1 = nz2(xx * 1.7 - wy * 2.0, yy * 1.7 + wx * 2.0, 6.0);
    float l = lum(c.rgb);
    o = float3(0.015 + l * 0.12, 0.03 + l * 0.16, 0.07 + l * 0.24);
    o = to(o, c.rgb, 1.0 - P1);
    float phase = f0 * P3 + f1 * 0.8 + P5;
    float3 iri = 0.5 + 0.5 * cos(T * (phase + float3(0.0, 0.67, 0.33)));
    float where0 = cl((nz2(xx * 0.9 + wx, yy * 0.9 + wy, 11.0) - P4) * 2.6);
    o = to(o, iri, where0 * 0.85);
    o += cl(1.0 - abs(f1 - 0.5) * 14.0) * 0.16;
    o += specL(n, 30.0) * 0.5 + (1.0 - k) * (1.0 - k) * 0.1;""") { bkOilV() },

        EffectType.MILK_POUR to dist("""
    float fq = P1; float show = P2;
    float2 qr = float2(qx * cos(P3) + qy * sin(P3), qy * cos(P3) - qx * sin(P3)); qx = qr.x; qy = qr.y;
    float wr = nz2(qx * 3.0, qy * 1.6, 1.0) * 2.2;
    float wr2 = nz2(qx * 2.0, qy * 2.5, 5.0) * 2.0;
    float ph1 = T * (qx * fq * 0.9 + wr + 0.3 * wave(qy * 1.3 - kk * t));
    float ph2 = T * (qy * fq * 0.55 - qx * 0.7 + wr2 - kk * t);
    float s1 = sin(ph1); float s2 = sin(ph2);
    float h0 = s1 * 0.65 + s2 * 0.35;
    float slope = cos(ph1) * 0.65 - cos(ph2) * 0.25;
    float light = 0.86 + (slope * 0.15 + h0 * 0.05) * P4;
    o = c_color.rgb * float3(light, light, light + (1.0 - light) * 0.25);
    float crease = cl((-h0 - 0.45) * 2.0);
    o = to(o, c_color.rgb * float3(0.72, 0.64, 0.6), crease * 0.55 * P4);
    o += cl((h0 - 0.55) * 2.5) * cl(slope + 0.5) * 0.16;
    o *= 1.0 - show * (1.0 - c.rgb);
    o *= 0.84 + 0.22 * difL(n);
    o += specL(n, 24.0) * 0.2;""", listOf("color")) { bkMilkV() },

        EffectType.CHOCOLATE_MELT to dist("""
    float gl = P1; float show = P2;
    float wr = nz2(qx * 3.0, qy * 3.0, 1.0) - 0.5;
    float wr2 = loopN(qx * 2.5, qy * 2.5, 3.0) - 0.5;
    float shade = 0.75 + lum(c.rgb) * show * 0.85 + wr2 * 0.35;
    o = c_color.rgb * shade;
    o *= 0.6 + 0.6 * difL(n);
    if (P5 > 0.0) {
        float2 bq = fract(float2(qx, qy) * P5) - 0.5;
        float ev = 0.5 - max(abs(bq.x), abs(bq.y));
        float bev = cl(1.0 - ev * 6.0);
        o *= 1.0 - 0.35 * bev - 0.4 * cl(1.0 - ev * 22.0);
        o += bev * (abs(bq.x) > abs(bq.y) ? -bq.x : -bq.y) * gl * 0.35 * float3(1.0, 0.8, 0.65);
    }
    float2 qr = float2(qx * cos(P3) + qy * sin(P3), qy * cos(P3) - qx * sin(P3)) * P4;
    float p1 = fract(qr.y * 1.25 + qr.x * 0.25 + wr * 0.9 - kk * t) - 0.5;
    float band = max(0.0, 1.0 - abs(p1) * 7.0);
    float thin = max(0.0, 1.0 - abs(p1 - 0.14) * 24.0);
    float across = cl(nz2(qx * 4.0 + wr2 * 2.0, qy * 2.0, 7.0) * 2.2 - 0.6);
    float hi = (band * band * 0.45 + thin * 0.55) * across * gl;
    o += hi * float3(0.95, 0.72, 0.55);
    o += specL(n, 28.0) * gl * 0.7 * float3(1.0, 0.85, 0.72);""", listOf("color")) { bkChocV() },

        EffectType.CARAMEL_DRIP to dist("""
    float cover = P1; float dr = P2; float cw = P3;
    float2 eq = float2(px - A.y, py - A.z);
    float xx = P5 < 1.5 ? eq.x : eq.y; float yy = eq.y;
    if (P5 > 0.5) yy = -eq.y;
    if (P5 > 1.5) yy = eq.x;
    if (P5 > 2.5) yy = -eq.x;
    float base = (-0.5 + cover * 0.7) * S + (nz2(xx / cw * 0.8, 0.5, 3.0) - 0.5) * S * 0.08;
    float sd = yy - base;
    float i0 = floor(xx / cw);
    for (int j = -1; j <= 1; j++) {
        float ci = i0 + float(j);
        float len = S * dr * (0.08 + 0.4 * ghash(ci, 0.0, 1.0)) * (0.8 + 0.2 * wave(kk * t + ghash(ci, 0.0, 2.0)));
        float cx0 = (ci + 0.25 + 0.5 * ghash(ci, 0.0, 4.0)) * cw;
        float rr = cw * (0.2 + 0.14 * ghash(ci, 0.0, 5.0));
        float ty = max(base - rr, min(base + len, yy));
        float dd = length(float2(xx - cx0, yy - ty)) - rr * (1.0 + 0.25 * cl((ty - base) / max(1.0, len) * 3.0 - 2.0));
        float kb = cl(0.5 + 0.5 * (sd - dd) / (cw * 0.3));
        sd = sd + (dd - sd) * kb - cw * 0.3 * kb * (1.0 - kb);
    }
    float inside = cl(0.5 - sd);
    float lip = max(2.0, S * 0.035);
    if (inside < 1.0) o *= 1.0 - cl(1.0 - sd / lip) * 0.35;
    if (inside > 0.0) {
        float edge = cl(1.0 + sd / lip);
        float run = fract(yy / S * 0.8 - kk * t);
        float flow = nz2(xx / S * 9.0, run * 6.0, 6.0) * (1.0 - run) + nz2(xx / S * 9.0, run * 6.0 - 6.0, 6.0) * run;
        float3 amber = c_color.rgb;
        float3 sc = amber * float3(0.82 + 0.35 * flow, 0.75 + 0.5 * flow, 0.8 + 0.3 * flow);
        float thick = 0.78 + edge * 0.17;
        sc = c.rgb * float3(0.9, 0.7, 0.4) * (1.0 - thick) + sc * thick;
        float dark = cl((edge - 0.65) * 3.0);
        sc *= 1.0 - dark * float3(0.35, 0.5, 0.55);
        float shine = cl(1.0 - abs(edge - 0.45) * 5.0) * cl(nz2(xx / cw * 2.0, yy / cw * 1.2, 8.0) * 3.0 - 1.0) * P4;
        float sp0 = specL(n, 20.0) * 0.45 * P4;
        sc += shine * float3(0.6, 0.52, 0.35) + sp0 * float3(1.0, 0.85, 0.5);
        o = to(o, sc, inside);
    }""", listOf("color")) { bkCaramelV() },

        EffectType.WAX_CANDLE to dist("""
    float gl = P1; float br = P2;
    float3 sum = float3(0.0); float sa = 0.0;
    for (int j = 0; j < 8; j++) {
        float an = float(j) * 0.785398;
        float4 s = tp(px + cos(an) * br, py + sin(an) * br);
        sum += s.rgb * s.a; sa += s.a;
    }
    o = sum / max(sa, 0.001);
    float l = 0.55 + 0.55 * lum(o);
    o = to(o, c_color.rgb * l, 0.6);
    o += (nz2(qx * 7.0, qy * 7.0, 2.0) - 0.5) * 0.09;
    o *= 0.66 + 0.3 * difL(n);
    float flick = kk == 0.0 ? 1.0 : 0.86 + 0.1 * wave(kk * t) + 0.06 * wave(kk * 3.0 * t + 0.4);
    float dy = qy + P5;
    float glow = cl(1.0 - sqrt(qx * qx * 1.6 + dy * dy) * 2.0) * gl * flick;
    o += c_core.rgb * glow * 0.8;
    o += glow * glow * 0.35;
    float rim = (1.0 - k) * (1.0 - k) * gl * flick * cl(0.8 - qy);
    o += c_core.rgb * rim * 0.45;
    float col0 = floor(qx * P4);
    float len = -0.42 + 0.34 * ghash(col0, 0.0, 5.0);
    float across = 1.0 - abs(fract(qx * P4) - 0.5) * 2.4;
    float bead = cl((across - cl((qy - len + 0.07) * 14.0)) * 3.0) * cl((len - qy) * S * 0.5 + 1.0);
    o = to(o, c_color.rgb * float3(1.0, 0.96, 0.9), bead * 0.45 * P3);
    o += bead * cl(1.0 - abs(fract(qx * P4) - 0.33) * 9.0) * 0.22 * P3;
    o += specL(n, 14.0) * 0.16;""", listOf("color", "core")) { bkWaxV() },

        EffectType.ICE_CRACKED to dist("""
    float cell = P1; float bub = P2;
    float lw = max(0.8, S * 0.006 * P3);
    float bc = max(5.0, S * 0.1);
    float xx = (px - A.y) / cell; float yy = (py - A.z) / cell;
    float jx = xx + (nz2(xx * 3.0, yy * 3.0, 1.0) - 0.5) * 0.3;
    float jy = yy + (nz2(xx * 3.0, yy * 3.0, 2.0) - 0.5) * 0.3;
    float edge = bkEdge(jx, jy, 4.0) * cell;
    float4 s = tp(px - n.x * S * 0.035 * P4, py - n.y * S * 0.035 * P4);
    float3 tc = s.a < 0.3 ? c.rgb : s.rgb;
    o = tc * float3(0.72, 0.82, 0.82) + float3(0.1, 0.17, 0.27);
    o += (nz2(xx * 2.0, yy * 2.0, 3.0) - 0.5) * 0.14;
    float vis = cl(nz2(xx * 1.3, yy * 1.3, 5.0) * 2.4 - P5);
    float crack = cl(lw - edge + 0.5) * vis;
    o += cl(1.0 - edge / (lw * 5.0)) * vis * 0.18;
    o = to(o, float3(0.96, 0.99, 1.0), crack * 0.95);
    float gx = (px - A.y) / bc; float gy = (py - A.z) / bc;
    float ix = floor(gx); float iy = floor(gy);
    if (ghash(ix, iy, 11.0) < bub * 0.6) {
        float rr = 0.12 + 0.2 * ghash(ix, iy, 12.0);
        float ox = gx - ix - 0.5;
        float oy = gy - iy - 0.5 - 0.08 * wave(kk * t + ghash(ix, iy, 13.0));
        float ev = sqrt(ox * ox + oy * oy) / rr;
        if (ev < 1.0) {
            o += cl((ev - 0.45) * 2.0) * 0.55;
            float hx = ox / rr + 0.35; float hy = oy / rr + 0.35;
            o += cl(1.0 - (hx * hx + hy * hy) * 7.0) * 0.8;
        }
    }
    float rim = (1.0 - k) * (1.0 - k);
    o = to(o, float3(0.82, 0.94, 1.0), rim * 0.6);
    float g2 = fract((qx + qy * 0.6) * 0.55 - kk * t) - 0.5;
    o += specL(n, 50.0) * 0.8 + (kk != 0.0 ? max(0.0, 1.0 - abs(g2) * 9.0) * 0.3 : 0.0);""", decl = EDGE) { bkIceV() },

        EffectType.SNOW_POWDER to dist("""
    float dep = P1; float grain = P2;
    float sky = 0.0; float ledge = 0.0;
    float l0 = lum(c.rgb);
    for (int j = 1; j <= 6; j++) {
        float fj = float(j);
        float4 s = tp(px + dep * fj / 6.0 * sin(P3), py - dep * fj / 6.0 * cos(P3));
        sky = max(sky, (1.0 - s.a) * (1.0 - (fj - 1.0) / 6.0));
        if (j < 4) ledge = max(ledge, s.a * cl((l0 - lum(s.rgb) - 0.18) * 3.0) * (1.0 - (fj - 1.0) / 4.0));
    }
    float gx = (px - A.y) / grain; float gy = (py - A.z) / grain;
    float n1 = nz2(gx, gy, 1.0);
    float clump = nz2(gx * 0.22, gy * 0.22, 2.0);
    o = to(o, float3(0.82, 0.88, 0.97), 0.14);
    float am = max(sky, ledge * 0.8) * 1.7 + (clump - 0.5) * 0.5 + (n1 - 0.5) * 0.6 - P4;
    am = max(cl(am * 1.8), cl((nz2(gx * 0.8, gy * 0.8, 3.0) - 0.78) * 7.0) * 0.6);
    float shade = 0.93 + 0.1 * n1;
    o = to(o, shade * float3(0.97, 0.99, 1.03), am);
    float ix = floor(gx * 0.5); float iy = floor(gy * 0.5);
    if (ghash(ix, iy, 5.0) < P5 && am > 0.3) o += pow(max(0.0, wave(kk * t + ghash(ix, iy, 6.0))), 6.0) * 0.6;""") { bkSnowV() },

        EffectType.CARDBOARD_CORRUGATED to dist("""
    float rw = P1; float torn = P2;
    float2 eq = float2(px - A.y, py - A.z);
    float xx = eq.x * cos(P3) + eq.y * sin(P3); float yy = eq.y * cos(P3) - eq.x * sin(P3);
    float grain = nz2(xx / S * 90.0, yy / S * 30.0, 1.0) - 0.5;
    float3 kraft = c_color.rgb;
    o = kraft * (0.55 + 0.55 * lum(c.rgb));
    o = to(o, c.rgb * kraft, 0.35);
    float sway = 0.22 * wave(kk * t);
    o += grain * 0.14 + wave(xx / rw + sway) * 0.035;
    float f0 = nz2(qx * 2.6, qy * 2.6, 2.0) * 0.82 + nz2(qx * 11.0, qy * 11.0, 3.0) * 0.18;
    float cut = (f0 - (1.0 - torn * 0.72)) * S * 0.28;
    if (cut > 0.0) {
        float ph = xx / rw + sway * 0.3;
        o = kraft * (0.62 + 0.3 * wave(ph) + 0.2 * wave(ph + 0.25));
        o += grain * 0.1;
        o += -cl(1.0 - cut / (rw * 0.45)) * 0.22;
    }
    float fibre = cl(1.0 - abs(cut + 1.0) / max(1.5, S * 0.016));
    o = to(o, float3(0.93, 0.82, 0.62), fibre * (0.6 + grain * 2.0));
    float band = rw * 1.1 * P4;
    if (d < band) {
        float f = d / band;
        float wv = 0.5 + 0.3 * wave((xx + yy) / (rw * 1.1));
        float flute = cl((0.17 - abs(f - wv)) * band * 0.7);
        float liner = (f < 0.18 || f > 0.84) ? 1.0 : 0.0;
        o = to(o, kraft * float3(0.35, 0.3, 0.25), 0.85);
        o = to(o, kraft * float3(1.15, 1.12, 1.05), max(flute, liner));
    }
    o += (difL(n) - 0.6) * 0.2;""", listOf("color")) { bkCardV() },

        EffectType.BRICK_WALL to dist("""
    float bh = P1; float tint = P2;
    float gap = max(1.0, bh * 0.1 * P5);
    float bw = bh * 2.1;
    float2 eq = float2(px - A.y, py - A.z); float tca = cos(P3); float tsa = sin(P3);
    float xx = eq.x * tca + eq.y * tsa; float yy = eq.y * tca - eq.x * tsa;
    float row = floor(yy / bh);
    float shift = mod(row, 2.0) < 0.5 ? 0.0 : 0.5;
    if (P4 > 0.5) shift = 0.0;
    if (P4 > 1.5) shift = mod(row, 3.0) / 3.0;
    float cx0 = floor(xx / bw + shift);
    float fx0 = (xx / bw + shift - cx0) * bw;
    float fy0 = yy - row * bh;
    float rough = (nz2(xx / bh * 6.0, yy / bh * 6.0, 1.0) - 0.5) * gap * 1.2;
    float ev = min(min(fx0, bw - fx0), min(fy0, bh - fy0)) + rough - gap * 0.6;
    float2 mq = float2((cx0 - shift + 0.5) * bw, (row + 0.5) * bh);
    float4 s = tp(A.y + mq.x * tca - mq.y * tsa, A.z + mq.y * tca + mq.x * tsa);
    float3 tc = s.a < 0.4 ? c.rgb : s.rgb;
    float jit = 0.8 + 0.4 * ghash(cx0, row, 3.0);
    float pit = nz2(xx / bh * 9.0, yy / bh * 9.0, 4.0) - 0.5;
    if (ev > 0.0) {
        o = c_color.rgb * jit;
        o = to(o, tc * (0.55 + 0.45 * jit), tint);
        o = to(o, c.rgb, tint * 0.35);
        o += pit * 0.22;
        o += cl(1.0 - fy0 / (gap * 2.0)) * 0.2 - cl(1.0 - (bh - fy0) / (gap * 2.0)) * 0.22;
        o += cl(1.0 - ev / gap) * -0.08;
    } else {
        float grit = nz2(xx / bh * 14.0, yy / bh * 14.0, 5.0) - 0.5;
        o = c_mortar.rgb + grit * 0.25;
        o = to(o, c.rgb, 0.18);
        if (fy0 < gap * 1.5) o += -0.1;
    }
    float g2 = fract((xx + yy) / S * 0.55 - kk * t) - 0.5;
    if (kk != 0.0) o += max(0.0, 1.0 - abs(g2) * 3.5) * 0.14;
    o += (difL(n) - 0.6) * 0.22;""", listOf("color", "mortar")) { bkBrickV() },

        EffectType.TILE_FLOOR to dist("""
    float cell = P1; float chk = P2;
    float gap = max(1.0, cell * 0.055 * P4);
    float2 eq = float2(px - A.y, py - A.z); float tca = cos(P3); float tsa = sin(P3);
    float yy = (eq.y * tca - eq.x * tsa) / cell + 0.5; float iy = floor(yy);
    float slide = (P5 > 0.5 && mod(iy, 2.0) > 0.5) ? 0.5 : 0.0;
    float xx = (eq.x * tca + eq.y * tsa) / cell + 0.5 + slide; float ix = floor(xx);
    float fx0 = xx - ix; float fy0 = yy - iy;
    float ev = min(min(fx0, 1.0 - fx0), min(fy0, 1.0 - fy0)) * cell;
    float2 mq = float2(ix - slide, iy) * cell;
    float4 s = tp(A.y + mq.x * tca - mq.y * tsa, A.z + mq.y * tca + mq.x * tsa);
    float3 tc = s.a < 0.4 ? c.rgb : s.rgb;
    o = to(o, tc, 0.45);
    if (mod(ix + iy, 2.0) < 0.5) o = to(o, float3(0.97, 0.96, 0.92), chk * 0.55); else o *= 1.0 - chk * 0.45;
    o *= 0.93 + 0.14 * ghash(ix, iy, 1.0);
    o += (nz2(xx * 3.5, yy * 3.5, 2.0) - 0.5) * 0.1;
    o += cl(1.0 - abs(fx0 + fy0 - 0.55) * 3.5) * 0.14;
    float bev = max(1.5, cell * 0.1);
    float upv = cl(1.0 - min(fx0, fy0) * cell / bev);
    float down = cl(1.0 - (1.0 - max(fx0, fy0)) * cell / bev);
    o += upv * 0.25 - down * 0.22;
    float g2 = fract((px - A.y - (py - A.z) * 0.6) / S * 0.7 - kk * t) - 0.5;
    if (kk != 0.0) o += max(0.0, 1.0 - abs(g2) * 6.0) * 0.28 + max(0.0, 1.0 - abs(g2 - 0.22) * 16.0) * 0.16;
    float gm = cl(gap - ev + 0.5);
    if (gm > 0.0) o = to(o, c_color.rgb + (nz2(xx * 14.0, yy * 14.0, 3.0) - 0.5) * 0.2, gm);
    o += (difL(n) - 0.6) * 0.2;""", listOf("color")) { bkTileV() },

        EffectType.ASPHALT_ROAD to dist("""
    float gs = P1; float img = P2;
    float xx = (px - A.y) / gs; float yy = (py - A.z) / gs;
    float3 f; float2 at0;
    bkVor(xx, yy, 2.0, f, at0);
    float id = ghash(floor(at0.x), floor(at0.y), 6.0);
    float l = lum(c.rgb);
    float stone = cl(1.0 - f.x * 1.3);
    float base = 0.14 + id * id * 0.26 * stone + (nz2(xx * 2.5, yy * 2.5, 3.0) - 0.5) * 0.1 + (nz2(qx * 3.0, qy * 3.0, 4.0) - 0.5) * 0.09;
    o = float3(base, base * 1.01, base * 1.07);
    o = to(o, c.rgb * (0.3 + base), img);
    o += (l - 0.5) * img * 0.14;
    if (id > 0.9 && stone > 0.45) o += 0.2;
    float jag = (nz2(xx * 0.9, yy * 0.9, 7.0) - 0.5) * 0.016;
    float rx = qx * cos(P3) + qy * sin(P3); float ry = qy * cos(P3) - qx * sin(P3);
    float dash = fract(ry * 2.2 - kk * t);
    float lane = cl((0.04 - abs(rx + jag)) * S) * cl((dash - 0.1) * S * 0.45) * cl((0.65 - dash) * S * 0.45);
    if (P4 < 0.5) lane = max(lane, cl((0.018 - abs(abs(rx + jag) - 0.34)) * S + 0.5));
    if (P4 > 1.5) lane = cl((0.016 - abs(abs(rx + jag) - 0.035)) * S + 0.5);
    if (P4 > 2.5) {
        float zone = fract(ry * 1.1 - kk * t);
        lane = cl((0.27 - abs(fract(rx * 6.0) - 0.5)) * S / 6.0 + 0.5) * cl((zone - 0.2) * S * 0.9) * cl((0.7 - zone) * S * 0.9);
    }
    if (lane > 0.0) {
        float wear = cl(nz2(xx * 0.6, yy * 0.6, 8.0) * 2.6 - 0.35 * P5) * (0.72 + 0.28 * stone);
        o = to(o, c_color.rgb, lane * wear * 0.95);
    }
    o += (difL(n) - 0.6) * 0.2;""", listOf("color"), VOR) { bkRoadV() },
    )

    val PASS: Map<EffectType, Port> = mapOf(
        EffectType.COTTON_CANDY to flat("""
    float fl = P1;
    float fib = max(2.0, S * 0.018 * P2);
    float xx = px - A.y; float yy = py - A.z;
    float wx = nz2(xx / (fl * 1.3), yy / (fl * 1.3), 1.0) - 0.5 + (nz2(xx / fib, yy / fib, 3.0) - 0.5) * 0.7;
    float wy = nz2(xx / (fl * 1.3), yy / (fl * 1.3), 2.0) - 0.5 + (nz2(xx / fib, yy / fib, 4.0) - 0.5) * 0.7;
    float3 sum = float3(0.0); float sa = 0.0;
    for (int j = 0; j < 7; j++) {
        float an = float(j) * 1.0472;
        float rr = j == 6 ? 0.0 : fl * 0.9;
        float4 s = tp(px + wx * fl * 1.8 + cos(an) * rr, py + wy * fl * 1.8 + sin(an) * rr);
        sum += s.rgb * s.a; sa += s.a;
    }
    float cov = sa / 7.0;
    if (cov <= 0.01) al = 0.0;
    else {
        float3 av = sum / max(sa, 0.001);
        float l = lum(av);
        float sw = loopN(qx * P4, qy * P4, 5.0);
        o = to(c_color.rgb, c_color2.rgb, cl((sw - 0.5) * 3.0 + 0.5 + (0.55 - l) * 0.8));
        o = to(o, av, P3);
        float wind = nz2(qx * 4.0, qy * 4.0, 6.0) * 5.0;
        float f1 = nz2((xx * 0.8 + yy * 0.6) / (fib * 6.0) + wind, (-xx * 0.6 + yy * 0.8) / fib + wind * 2.0, 7.0);
        o += (f1 - 0.5) * 0.32;
        o += cl(1.0 - abs(f1 - 0.62) * 12.0) * 0.2;
        o += -qy * 0.14 + (1.0 - cov) * 0.22;
        al = cl(cov * 1.5 + (f1 - 0.55) * 1.5 * (1.0 - cov)) * cl(cov * 4.0);
    }""", listOf("color", "color2")) { bkCottonV() },
    )
}
