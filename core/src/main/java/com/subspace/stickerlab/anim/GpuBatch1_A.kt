package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuBatch1.DIG
import com.subspace.stickerlab.anim.GpuBatch1.H
import com.subspace.stickerlab.anim.GpuBatch1.SKIP
import com.subspace.stickerlab.anim.GpuBatch1.port
import com.subspace.stickerlab.anim.GpuBatch1.portMore
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.data.EffectType

/** The ports of `ext/Batch1AFx.kt`; A, B, C hold the values of each effect's k1... function. */
internal object GpuBatch1_A {
    val RECOLORS: Map<EffectType, Port> = mapOf(
        EffectType.MESH_POSTER to port("""
    float2 q = float2(x + 0.5, y + 0.5);
    float sum = 0.0; float3 acc = float3(0.0);
    for (int j = 0; j < 4; j++) {
        float2 b = j == 0 ? A.xy : (j == 1 ? A.zw : (j == 2 ? B.xy : B.zw));
        float3 col = j == 0 ? c_c1.rgb : (j == 1 ? c_c2.rgb : (j == 2 ? c_c3.rgb : c_c4.rgb));
        float2 d = (q - b) / C.x;
        float n = dot(d, d) + 0.12;
        float wt = 1.0 / (n * n);
        sum += wt; acc += col * wt;
    }
    float stp = min(C.y - 1.0, floor(lum(c.rgb) * C.y)) / (C.y - 1.0);
    float3 o = acc / sum * (0.28 + 0.85 * stp) + max(0.0, stp - 0.75) * 0.5;
    return mix(c, float4(clamp(o, 0.0, 1.0), c.a), clamp(C.z, 0.0, 1.0));""", listOf("c1", "c2", "c3", "c4")) { k1Mesh() },

        EffectType.VAPOR_GRID_SKIN to port("""
    float px = x + 0.5; float py = y + 0.5;
    float line = 0.0; float3 lc = c_cyan.rgb;
    if (py > A.x) {
        float d = (py - A.x) / A.y;
        float z = 1.0 / (d + 0.18);
        float du = z / (A.z * 3.0);
        float distU = abs(fract((px - B.w) * du + 0.5) - 0.5) / du;
        float dv = 2.0 * z * z / A.y;
        float distV = abs(fract(z * 2.0 + B.x + 0.5) - 0.5) / dv;
        float a = clamp(A.w - distU + 0.5, 0.0, 1.0); float b = clamp(A.w - distV + 0.5, 0.0, 1.0);
        line = max(a, b); lc = b > a ? c_pink.rgb : c_cyan.rgb;
    } else {
        float q = fract((A.x - py) / A.z - B.x);
        line = clamp((0.3 - abs(q - 0.5)) * A.z * 0.5, 0.0, 1.0) * 0.55;
        lc = mix(c_pink.rgb, c_cyan.rgb, clamp((A.x - py) / A.y, 0.0, 1.0));
    }
    if (abs(py - A.x) < A.w) { line = 1.0; lc = c_pink.rgb; }
    float e0 = B.z * 0.6;
    float kk = clamp((lum(c.rgb) - e0) / 0.45, 0.0, 1.0);
    float dark = 1.0 - kk * kk * (3.0 - 2.0 * kk);
    float3 bg = mix(c.rgb * 0.55, c_base.rgb, 0.6);
    float3 o = mix(c.rgb, bg, dark);
    o = mix(o, lc, clamp(line * (0.35 + 0.65 * dark), 0.0, 1.0));
    return mix(c, float4(o, c.a), clamp(B.y, 0.0, 1.0));""", listOf("pink", "cyan", "base")) { k1Vapor() },

    )

    val PASS: Map<EffectType, Port> = mapOf(
        EffectType.THERMAL_CAMERA_PAL to portMore("""
    float4 c = here(p);
    // what is written over the picture (the scale, the sight, the readout) is there outside the shape too
    float3 mk = float3(0.0); float ma = 0.0;
    float px = x + 0.5; float py = y + 0.5;
    float3 o = therm(lum(c.rgb) * 1.05 - 0.02 + 0.015 * sin(T * (B.w * 2.0 + py / max(2.0, A.z))));
    float lw1 = A.w;
    float barL = bnd.z - (bnd.z - bnd.x) * 0.13; float barR = bnd.z - (bnd.z - bnd.x) * 0.07;
    float barT = bnd.y + (bnd.w - bnd.y) * 0.24; float barB = bnd.w - (bnd.w - bnd.y) * 0.24;
    if (C.y > 0.5 && px >= barL - lw1 && px <= barR + lw1 && py >= barT - lw1 && py <= barB + lw1) {
        mk = (px < barL || px > barR || py < barT || py > barB) ? float3(1.0) : therm((barB - py) / max(1.0, barB - barT)); ma = 1.0;
    }
    float dx = px - A.x; float dy = py - A.y; float rr = A.z;
    float d = sqrt(dx * dx + dy * dy);
    bool sight = abs(d - rr * 0.62) < lw1;
    if ((abs(dx) < lw1 * 0.7 && abs(dy) > rr * 0.3 && abs(dy) < rr * 1.2) || (abs(dy) < lw1 * 0.7 && abs(dx) > rr * 0.3 && abs(dx) < rr * 1.2)) sight = true;
    float tx = (px - A.x) / B.y + 6.5; float ty = (py - (A.y + rr * 1.4)) / B.y;
    if (C.x > 0.5 && tx >= -1.0 && tx < 14.0 && ty >= -1.0 && ty < 6.0) {
        mk *= 0.35; ma = max(ma, 0.65);
        float col = floor(tx); float row = floor(ty);
        if (col >= 0.0) {
            float on = 0.0; float temp = B.x;
            if (col < 3.0) on = dig(floor(temp / 100.0), col, row);
            else if (col >= 4.0 && col <= 6.0) on = dig(mod(floor(temp / 10.0), 10.0), col - 4.0, row);
            else if (col == 8.0) on = row == 4.0 ? 1.0 : 0.0;
            else if (col >= 10.0 && col <= 12.0) on = dig(mod(temp, 10.0), col - 10.0, row);
            if (on > 0.5) { mk = float3(1.0); ma = 1.0; }
        }
    }
    if (sight && C.x > 0.5) { mk = float3(1.0); ma = 1.0; }
    float4 look = float4(o * c.a, c.a) * (1.0 - ma) + float4(mk * ma, ma);
    return half4(mix(float4(c.rgb * c.a, c.a), look, clamp(B.z, 0.0, 1.0)));""", emptyList(), """
uniform float4 th0;
uniform float4 th1;
uniform float4 th2;
uniform float4 th3;
uniform float4 th4;
uniform float4 th5;
float3 therm(float v) {
    float q = clamp(v, 0.0, 1.0) * 5.0;
    if (q < 1.0) return mix(th0.rgb, th1.rgb, q);
    if (q < 2.0) return mix(th1.rgb, th2.rgb, q - 1.0);
    if (q < 3.0) return mix(th2.rgb, th3.rgb, q - 2.0);
    if (q < 4.0) return mix(th3.rgb, th4.rgb, q - 3.0);
    return mix(th4.rgb, th5.rgb, q - 4.0);
}
""" + DIG, { g -> g.thermal1().forEachIndexed { k, c -> color4("th$k", c) } }) { k1Thermal() },

        EffectType.DUOTONE_OFFSET to port("""
    float4 s1 = here(p); float4 s2 = smp(x + 0.5 - A.x, y + 0.5 - A.y);
    if (s1.a <= 0.0 && s2.a <= 0.0) return half4(0);
    float k1 = s1.a * cl1((A.w - lum(s1.rgb)) * 2.2);
    float k2 = s2.a * cl1(0.95 - lum(s2.rgb) * 0.8);
    float3 o = c_paper.rgb * (1.0 - k1 * (1.0 - c_ink1.rgb)) * (1.0 - k2 * (1.0 - c_ink2.rgb));
    return fin(s1, float4(o, max(s1.a, s2.a)), A.z);""", listOf("ink1", "ink2", "paper"), H) { k1Duo() },

        EffectType.SWISS_GRID to port("""
$SKIP
    float gx = (x + 0.5 - A.x) / A.z; float gy = (y + 0.5 - A.y) / A.w;
    float cols = B.x; float rows = B.y; float m = B.z; float st = B.w;
    float3 o = c_paper.rgb;
    if (gx >= 0.0 && gy >= 0.0 && gx < cols && gy < rows) {
        float ci = floor(gx); float cj = floor(gy);
        bool pair = ghash(floor(ci / 2.0), cj, 4.0) < C.y;
        float left = pair ? floor(ci / 2.0) * 2.0 : ci;
        float wide = pair ? 2.0 : 1.0;
        float gap = max(0.6, A.z * 0.05 * C.z);
        float inX = (gx - left) * A.z; float inY = (gy - cj) * A.w;
        if (inX > gap && inX < wide * A.z - gap && inY > gap && inY < A.w - gap) {
            float4 c = smp(A.x + (left + wide * 0.5) * A.z, A.y + (cj + 0.5) * A.w);
            if (c.a < 100.0 / 255.0) c = s;
            float l = lum(c.rgb);
            o = l < 0.3 ? c_ink.rgb : (l < 0.5 ? c_second.rgb : (l < 0.7 ? c_accent.rgb : (l < 0.86 ? c_warm.rgb : c_paper.rgb)));
            if (st > 0.5 && (C.w > 1.5 ? ci + cj : (C.w > 0.5 ? cj : ci)) + 1.0 == st && ghash(cj, ci, 9.0) < 0.5) o = (l >= 0.86) ? c_accent.rgb : c_paper.rgb;
        }
    } else if (gy >= rows) {
        float below = (y + 0.5 - (A.y + rows * A.w)) / m;
        if (below > 0.3 && below < 0.5 && gx >= 0.0 && gx < cols * 0.62) o = c_ink.rgb;
        else if (below > 0.66 && below < 0.78 && gx >= 0.0 && gx < cols * 0.34) o = c_accent.rgb;
    }
    return fin(s, float4(o, s.a), C.x);""", listOf("paper", "ink", "accent", "second", "warm"), H) { k1Swiss() },

        EffectType.BRUTALIST_BLOCK to port("""
$SKIP
    float px = x + 0.5; float py = y + 0.5;
    float ox = (bnd.x + bnd.z) * 0.5; float oy = (bnd.y + bnd.w) * 0.5;
    float bs = A.x; float bw = A.y; float e = B.y;
    float row = floor((py - oy) / bs);
    float inX = fract((px - ox + ghash(row, 3.0, 0.0) * bw) / bw) * bw;
    float inY = fract((py - oy) / bs) * bs;
    float mine = hAt(px, py);
    float g = 0.34 + 0.46 * mine + (gnoise(px / e, py / e, 0.0) - 0.5) * 0.16 * B.z;
    if (ghash(floor(px / e), floor(py / e), 11.0) > 0.93) g -= 0.13 * B.z;
    if ((A.z > 0.0 && inX < e) || (A.w > 0.0 && inY < e)) g += 0.16;
    if ((A.z > 0.0 && inX > bw - e) || (A.w > 0.0 && inY > bs - e)) g -= 0.2;
    float h1 = hAt(px - A.z * 0.5, py - A.w * 0.5); float h2 = hAt(px - A.z, py - A.w);
    if (h1 > mine + 0.02 || h2 > mine + 0.12) g *= 0.42;
    return fin(s, float4(clamp(c_color.rgb * g * 1.6, 0.0, 1.0), s.a), B.x);""", listOf("color"), H + """
float hAt(float px, float py) {
    float ox = (bnd.x + bnd.z) * 0.5; float oy = (bnd.y + bnd.w) * 0.5;
    float row = floor((py - oy) / A.x);
    float off = ghash(row, 3.0, 0.0) * A.y;
    float c = floor((px - ox + off) / A.y);
    float4 v = smp(ox - off + (c + 0.5) * A.y, oy + (row + 0.5) * A.x);
    if (v.a < 40.0 / 255.0) return 0.0;
    return floor(lum(v.rgb) * 3.99) / 3.0 * 0.8 + ghash(c, row, 7.0) * 0.2;
}
""") { k1Brutal() },

        EffectType.RISO_MISPRINT to port("""
    float3 o = c_paper.rgb; float al = 0.0;
    for (int j = 0; j < 3; j++) {
        float2 off = j == 0 ? A.xy : (j == 1 ? A.zw : B.xy);
        float4 s = smp(x + 0.5 - off.x, y + 0.5 - off.y);
        if (s.a <= 0.0) continue;
        al = max(al, s.a);
        float k = 1.0 - (j == 0 ? s.g : (j == 1 ? s.r : s.b));
        k = cl1((k * 1.1 + 0.06) * C.x) * s.a;
        float hz = ghash(floor((x + 0.5) / B.z), floor((y + 0.5) / B.z), float(j));
        k *= 1.0 - B.w * 0.75 * hz * hz;
        float3 ink = j == 0 ? c_pink.rgb : (j == 1 ? c_blue.rgb : c_yellow.rgb);
        o *= 1.0 - k * (1.0 - ink);
    }
    if (al <= 0.0) return half4(0);
    return fin(here(p), float4(o, al), amt);""", listOf("pink", "blue", "yellow", "paper"), H) { k1Riso() },

        EffectType.ISO_CUBES to port("""
    float r = A.x; float colW = r * 1.732; float rowH = r * 1.5;
    float ox = (bnd.x + bnd.z) * 0.5; float oy = (bnd.y + bnd.w) * 0.5;
    float px = x + 0.5 - ox; float py = y + 0.5 - oy;
    float j0 = floor(py / rowH + 0.5);
    float4 o = float4(0.0); bool got = false;
    for (int n = 0; n < 4; n++) {
        if (got) break;
        float j = j0 + 2.0 - float(n);
        float shift = mod(j, 2.0) < 0.5 ? 0.0 : 0.5;
        float k0 = floor(px / colW - shift + 0.5);
        for (int m = -1; m <= 1; m++) {
            float k = k0 + float(m);
            float hx = (k + shift) * colW; float dx = px - hx;
            if (abs(dx) > colW * 0.5) continue;
            float hy = j * rowH;
            float4 s = smp(ox + hx, oy + hy);
            if (s.a < 100.0 / 255.0) continue;
            float wave = 0.5 + 0.5 * sin(T * (A.z - (B.z < 0.5 ? (k + shift + j) * 0.11 : (B.z < 1.5 ? (k + shift) * 0.16 : (B.z < 2.5 ? -j * 0.16 : sqrt(hx * hx + hy * hy) / colW * 0.16)))));
            float lift = A.y * (lum(s.rgb) * B.x + wave * B.y);
            float dy = py - (hy - lift);
            float hf = r - abs(dx) * 0.577;
            if (dy < -hf || dy > hf + lift) continue;
            bool top = dy < -abs(dx) * 0.577;
            float k1 = top ? 1.18 : (dx < 0.0 ? 0.78 : 0.5);
            float add = top ? 0.07 : 0.0;
            if (dy + hf < 1.0 || (top && -abs(dx) * 0.577 - dy < 0.8)) add += 0.18;
            if (!top && abs(dx) < 0.6) k1 = 0.95;
            o = float4(clamp(s.rgb * k1 + add, 0.0, 1.0), 1.0); got = true;
            break;
        }
    }
    float4 me = here(p);
    if (!got && me.a <= 0.0) return half4(0);
    return fin(me, o, A.w);""", emptyList(), H) { k1Iso() },

        EffectType.PIXEL_ISO to port("""
$SKIP
    float tw = A.x; float px0 = A.y; float th = tw * 0.5;
    float ox = (bnd.x + bnd.z) * 0.5; float oy = (bnd.y + bnd.w) * 0.5;
    float px = (floor((x - ox) / px0) + 0.5) * px0;
    float py = (floor((y - oy) / px0) + 0.5) * px0;
    float a = px / tw + py / th; float b = -px / tw + py / th;
    float i0 = floor(a); float j0 = floor(b);
    float fa = a - i0; float fb = b - j0;
    float4 c = smp(ox + (i0 - j0) * tw * 0.5, oy + (i0 + j0 + 1.0) * th * 0.5);
    if (c.a < 100.0 / 255.0) c = s;
    float3 q = floor(c.rgb * B.y + 0.5) / B.y;
    q = clamp(q, 0.0, 1.0);
    float k = mod(i0 + j0, 2.0) < 0.5 ? 1.04 : 0.94;
    float add = 0.0;
    float wave = B.z > 2.5 ? fract(ghash(i0, j0, 0.0) - A.z) : fract((B.z > 1.5 ? i0 - j0 : (B.z > 0.5 ? -(i0 + j0) : i0 + j0)) * 0.09 - A.z + ghash(i0, j0, 0.0) * 0.12);
    if (wave < 0.14) add += 0.14;
    if (fa > B.x) { k = 0.45; add = 0.0; } else if (fb > B.x) { k = 0.68; add = 0.0; }
    else if (fa < 0.12 || fb < 0.12) add += 0.22;
    return fin(s, float4(clamp(q * k + add, 0.0, 1.0), s.a), A.w);""", emptyList(), H) { k1PixelIso() },

        EffectType.VOXEL_TOWERS to port("""
    float cw = A.x; float rd = A.y; float hm = A.z;
    float ox = (bnd.x + bnd.z) * 0.5; float oy = (bnd.y + bnd.w) * 0.5;
    float px = x + 0.5 - ox; float py = y + 0.5 - oy;
    float ci = floor(px / cw); float fx0 = px / cw - ci;
    float j0 = floor(py / rd);
    float reach = ceil(hm / rd) + 1.0;
    float4 o = float4(0.0);
    for (int n = 0; n < 10; n++) {
        float j = j0 + reach - float(n);
        if (j < j0) break;
        float4 s = smp(ox + (ci + 0.5) * cw, oy + (j + 0.5) * rd);
        if (s.a < 100.0 / 255.0) continue;
        float base = (j + 1.0) * rd;
        float hh = hm * lum(s.rgb) * (B.z + B.y * sin(T * (C.x > 2.5 ? A.w + ghash(ci, j, 21.0) : (C.x > 1.5 ? A.w - j * 0.13 : (C.x > 0.5 ? A.w - ci * 0.13 : A.w - ci * 0.09 - j * 0.13)))));
        float roof = base - hh;
        if (py < base && py >= roof - rd) {
            float3 col;
            if (py < roof) {
                col = clamp(s.rgb * 1.15 + (py - (roof - rd) < 1.0 ? 0.3 : 0.08), 0.0, 1.0);
            } else {
                float k = fx0 > 0.7 ? 0.42 : 0.68; float add = 0.0;
                float wh1 = max(2.0, cw * 0.42);
                float row = floor((py - roof) / wh1); float wy = fract((py - roof) / wh1);
                if (cw >= 5.0 && fx0 > 0.18 && fx0 < 0.55 && wy > 0.35 && wy < 0.75 && base - py > 1.0 && ghash(ci, j, row) < B.w) { k = 1.1; add = 0.25; }
                col = clamp(s.rgb * k + add, 0.0, 1.0);
            }
            if (fx0 * cw < 0.8) col *= 0.6;
            o = float4(col, 1.0);
            break;
        }
    }
    float4 me = here(p);
    if (o.a <= 0.0 && me.a <= 0.0) return half4(0);
    return fin(me, o, B.x);""", emptyList(), H) { k1Voxel() },

        EffectType.BARCODE_ART to port("""
$SKIP
    float pitch = A.x; float2 mid = float2(bnd.x + bnd.z, bnd.y + bnd.w) * 0.5;
    float2 q = tn1(float2(x + 0.5, y + 0.5) - mid, B.xy);
    float gx = q.x / pitch; float ci = floor(gx);
    float2 at0 = mid + bk1(float2((ci + 0.5) * pitch, q.y), B.xy);
    float4 c = smp(at0.x, at0.y);
    if (c.a < 100.0 / 255.0) c = s;
    float dark = cl1((1.0 - lum(c.rgb)) * 1.15);
    float wid = pitch * (0.14 + 0.8 * dark) * (0.65 + 0.35 * ghash(ci, 2.0, 0.0)) * B.z;
    float cover = cl1(wid * 0.5 - abs(gx - ci - 0.5) * pitch + 0.5);
    if (ghash(ci, 8.0, 0.0) < 0.08) cover = cl1(pitch * 0.45 - abs(gx - ci - 0.5) * pitch + 0.5);
    float3 o = mix(c_paper.rgb, c_ink.rgb, cover);
    if (sp != 0.0) {
        float d = abs(q.y + mid.y - A.y) / A.z;
        if (d < 4.0) o = mix(o, c_laser.rgb, d < 0.7 ? 1.0 : (1.0 - d / 4.0) * 0.6);
    }
    return fin(s, float4(o, s.a), A.w);""", listOf("ink", "paper", "laser"), H) { k1Bar() },

        EffectType.QR_MOSAIC to port("""
$SKIP
    float m = A.x; float cols = A.y; float rows = A.z; float st = A.w;
    float half1 = min(cols, rows) >= 24.0 ? 3.0 : (min(cols, rows) >= 15.0 ? 2.0 : 1.0);
    float qx = floor((x + 0.5 - B.x) / m); float qy = floor((y + 0.5 - B.y) / m);
    float4 c = smp(B.x + (qx + 0.5) * m, B.y + (qy + 0.5) * m);
    if (c.a < 100.0 / 255.0) c = s;
    float st1 = ghash(qx, qy, 1.0) < 0.12 ? st : 0.0;
    bool black = lum(c.rgb) + (ghash(qx, qy, 3.0 + st1 * 7.0) - 0.5) * (0.35 + B.z * 1.4) < C.x;
    bool sharp = false;
    for (int k = 0; k < 3; k++) {
        float fx0 = k == 1 ? cols - 1.0 - half1 - 1.0 : half1 + 1.0;
        float fy0 = k == 2 ? rows - 1.0 - half1 - 1.0 : half1 + 1.0;
        float d = max(abs(qx - fx0), abs(qy - fy0));
        if (C.z < 0.5) break;
        if (d <= half1 + 1.0) sharp = true;
        if (d <= half1 + 1.0) black = d == half1 || d <= half1 - 2.0 || (half1 == 1.0 && d == 0.0);
    }
    float3 o = black ? c_ink.rgb : c_paper.rgb;
    if (black && C.y > 0.5 && !sharp) {
        float dx = abs(x + 0.5 - B.x - (qx + 0.5) * m); float dy = abs(y + 0.5 - B.y - (qy + 0.5) * m);
        o = mix(c_paper.rgb, c_ink.rgb, cl1(m * 0.5 - (C.y < 1.5 ? sqrt(dx * dx + dy * dy) : dx + dy) + 0.5));
    }
    return fin(s, float4(o, s.a), B.w);""", listOf("ink", "paper"), H) { k1Qr() },

        EffectType.CIRCUIT_SKIN to port("""
$SKIP
    float pitch = A.x; float tw = A.y;
    float ox = (bnd.x + bnd.z) * 0.5; float oy = (bnd.y + bnd.w) * 0.5;
    float px = x + 0.5 - ox; float py = y + 0.5 - oy;
    float ci = floor(px / pitch); float cj = floor(py / pitch);
    float dx = px - (ci + 0.5) * pitch; float dy = py - (cj + 0.5) * pitch;
    float kind = floor(ghash(ci, cj, 1.0) * 6.0);
    float hor = abs(dy); float ver = abs(dx);
    float d = 1e6;
    if (kind == 0.0) d = hor;
    else if (kind == 1.0) d = ver;
    else if (kind == 2.0) d = min(dx < 0.0 ? hor : 1e6, dy < 0.0 ? ver : 1e6);
    else if (kind == 3.0) d = min(dx >= 0.0 ? hor : 1e6, dy >= 0.0 ? ver : 1e6);
    else if (kind == 4.0) d = abs(dx) + abs(dy) <= pitch * 0.72 ? abs(dx - dy) * 0.707 : 1e6;
    float3 o = mix(c_board.rgb, s.rgb * 0.55, 0.3);
    o = clamp(o * (0.75 + 0.5 * lum(s.rgb)), 0.0, 1.0);
    float phase = fract((px + py) / (pitch * 5.0) - A.z + ghash(ci, cj, 2.0) * 0.15);
    float pulse = (phase < 0.22 && sp != 0.0) ? 1.0 - phase / 0.22 : 0.0;
    float t1 = cl1(tw * 0.5 - d + 0.5);
    o = mix(o, mix(c_copper.rgb * 0.8, c_pulse.rgb, pulse), t1);
    float e = sm(0.45, 0.8, sobel(x, y)) * B.y;
    o = mix(o, mix(c_copper.rgb, c_pulse.rgb, pulse * 0.6), e);
    float4 sc = smp(ox + (ci + 0.5) * pitch, oy + (cj + 0.5) * pitch);
    if (ghash(ci, cj, 5.0) < B.x && sc.a > 100.0 / 255.0) {
        float r = sqrt(dx * dx + dy * dy);
        o = mix(o, mix(float3(0.91, 0.894, 0.784), c_pulse.rgb, pulse), cl1(pitch * 0.27 - r + 0.5));
        o = mix(o, float3(0.063, 0.078, 0.055), cl1(pitch * 0.1 - r + 0.5));
    }
    return fin(s, float4(o, s.a), A.w);""", listOf("board", "copper", "pulse"), H) { k1Circuit() },

        EffectType.TOPO_MAP to port("""
$SKIP
    float px = x + 0.5; float py = y + 0.5;
    float ox = (bnd.x + bnd.z) * 0.5; float oy = (bnd.y + bnd.w) * 0.5;
    float lv = A.y; float lab = B.x; float ds = B.y;
    float e = hAt(px, py);
    float q = e * lv;
    float gx = (hAt(px + 1.0, py) - hAt(px - 1.0, py)) * 0.5 * lv;
    float gy = (hAt(px, py + 1.0) - hAt(px, py - 1.0)) * 0.5 * lv;
    float grad = max(0.04, sqrt(gx * gx + gy * gy));
    float level = floor(q + 0.5);
    bool major = mod(level, C.y) < 0.5;
    float dist = abs(q - level) / grad;
    float g = cl1(floor(q) / lv);
    float3 o = g < 0.5 ? mix(c_low.rgb, c_mid.rgb, g * 2.0) : mix(c_mid.rgb, c_high.rgb, g * 2.0 - 1.0);
    o = mix(o, c_ink.rgb, cl1((major ? 1.2 : 0.55) * C.z - dist + 0.5) * (major ? 0.95 : 0.7));
    float ci = floor((px - ox) / lab); float cj = floor((py - oy) / lab);
    float mx = ox + (ci + 0.5) * lab; float my = oy + (cj + 0.5) * lab;
    float bx = (px - mx) / ds + 5.5; float by = (py - my) / ds + 2.5;
    if (C.w > 0.5 && bx >= -1.0 && bx < 12.0 && by >= -1.0 && by < 6.0) {
        float mq = hAt(mx, my) * lv;
        float near = floor(mq / C.y + 0.5) * C.y;
        if (abs(mq - near) < 1.3 && near > 0.0) {
            o = mix(c_high.rgb, c_mid.rgb, 0.25);
            float value = mod(floor(near * 20.0 + 0.5), 1000.0);
            float col = floor(bx); float row = floor(by);
            if (col >= 0.0 && col < 11.0) {
                float which = floor(col / 4.0);
                float d = which < 0.5 ? floor(value / 100.0) : (which < 1.5 ? mod(floor(value / 10.0), 10.0) : mod(value, 10.0));
                if (dig(d, mod(col, 4.0), row) > 0.5) o = c_ink.rgb;
            }
        }
    }
    return fin(s, float4(o, s.a), B.z);""", listOf("low", "mid", "high", "ink"), H + """
float hAt(float x, float y) {
    float ox = (bnd.x + bnd.z) * 0.5; float oy = (bnd.y + bnd.w) * 0.5;
    float l = blurLum(clamp(floor(x), 0.0, wh.x - 1.0), clamp(floor(y), 0.0, wh.y - 1.0), A.x, 0.0);
    return l * 0.75 + gnoise((x - ox) / B.w + A.z, (y - oy) / B.w + A.w, 3.0) * C.x;
}
""") { k1Topo() },

        EffectType.SHEET_MUSIC to port("""
$SKIP
    float ls = A.x; float sw = A.y; float block = ls * 8.0;
    float ox = (bnd.x + bnd.z) * 0.5; float oy = (bnd.y + bnd.w) * 0.5;
    float px = x + 0.5 - ox; float py = y + 0.5 - oy;
    float k = floor(py / block); float inY = py - k * block;
    float3 o = mix(c_paper.rgb, s.rgb, 0.16);
    float line = 0.0;
    for (int q = 0; q < 5; q++) line = max(line, cl1(max(0.5, ls * 0.11) * B.z - abs(inY - (2.0 + float(q)) * ls) + 0.5));
    o = mix(o, c_ink.rgb, (B.z <= 0.0 ? 0.0 : line) * 0.75);
    float si = floor(px / sw);
    if (mod(si, B.w) < 0.5 && px - si * sw < 1.0 && inY >= 2.0 * ls && inY <= 6.0 * ls) o = mix(o, c_ink.rgb, 0.8);
    float best = -1.0; float bl = A.w;
    float nx = (si + 0.5) * sw;
    for (int q = 0; q < 9; q++) {
        float4 c = smp(ox + nx, oy + k * block + (2.0 + float(q) * 0.5) * ls);
        float l = lum(c.rgb) * c.a + (ghash(si, k, float(q)) - 0.5) * 0.12;
        if (c.a > 100.0 / 255.0 && l > bl) { bl = l; best = float(q); }
    }
    if (best >= 0.0) {
        float near = cl1(1.0 - abs(ox + nx - A.z) / sw);
        float ny = (2.0 + best * 0.5) * ls;
        float grow = 1.0 + near * 0.3;
        float ex = (px - nx) / (ls * 0.78 * grow); float ey = (inY - ny + (px - nx) * 0.25) / (ls * 0.55 * grow);
        float hr = sqrt(ex * ex + ey * ey);
        float hd = 1.0 - hr;
        if (C.x > 2.5) hd = hr > 1.1 ? -1.0 : 0.2 - min(abs(ex - ey), abs(ex + ey)) * 0.7;
        else if (C.x > 1.5) hd = 1.0 - abs(ex) - abs(ey);
        else if (C.x > 0.5) hd = 0.24 - abs(hr - 0.76);
        float cover = cl1(hd * ls * 0.55 + 0.5);
        bool up = best >= 4.0;
        float stemX = nx + (up ? ls * 0.68 : -ls * 0.68);
        if (C.y > 0.5 && abs(px - stemX) < max(0.6, ls * 0.14) && (up ? (inY <= ny && inY >= ny - ls * 3.0) : (inY >= ny && inY <= ny + ls * 3.0))) cover = 1.0;
        o = mix(o, mix(c_ink.rgb, c_play.rgb, near), cover);
    }
    if (abs(x + 0.5 - A.z) < max(0.7, ls * 0.2)) o = mix(o, c_play.rgb, 0.6);
    return fin(s, float4(o, s.a), B.x);""", listOf("paper", "ink", "play"), H) { k1Sheet() },

        EffectType.SEISMOGRAPH to port("""
$SKIP
    float gap = A.x; float sx = A.y;
    float ox = (bnd.x + bnd.z) * 0.5; float oy = (bnd.y + bnd.w) * 0.5;
    float2 q0 = tn1(float2(x + 0.5 - ox, y + 0.5 - oy), B.zw); float px = q0.x; float py = q0.y;
    float q = gap * 0.5;
    float gx = abs(fract(px / q + 0.5) - 0.5) * q; float gy = abs(fract(py / q + 0.5) - 0.5) * q;
    float3 o = mix(c_paper.rgb, c_grid.rgb, max(cl1(1.0 - gx), cl1(1.0 - gy)) * 0.55);
    float k0 = floor(py / gap);
    float cover = 0.0;
    for (int m = -1; m <= 1; m++) {
        float k = k0 + float(m);
        float base = (k + 0.5) * gap;
        float2 b0 = bk1(float2(px, base), B.zw);
        float4 c = smp(ox + b0.x, oy + b0.y);
        float amp = gap * (0.06 + 1.05 * (lum(c.rgb) * c.a)) * B.y;
        float at0 = px / sx + A.z;
        float n0 = floor(at0); float f = at0 - n0;
        float m0 = mod(n0, 32.0);
        float a0 = (ghash(k, m0, 0.0) * 2.0 - 1.0) * (mod(m0, 2.0) < 0.5 ? 1.0 : 0.4);
        float m1 = mod(m0 + 1.0, 32.0);
        float a1 = (ghash(k, m1, 0.0) * 2.0 - 1.0) * (mod(m1, 2.0) < 0.5 ? 1.0 : 0.4);
        float ln = base + amp * mix(a0, a1, f);
        float slope = amp * (a1 - a0) / sx;
        float d = abs(py - ln) / sqrt(1.0 + slope * slope);
        cover = max(cover, cl1(B.x - d + 0.5));
    }
    o = mix(o, c_ink.rgb, cover);
    return fin(s, float4(o, s.a), A.w);""", listOf("paper", "ink", "grid"), H) { k1Seis() },
    )
}
