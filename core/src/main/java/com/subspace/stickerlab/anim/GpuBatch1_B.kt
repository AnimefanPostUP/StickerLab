package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuBatch1.H
import com.subspace.stickerlab.anim.GpuBatch1.SKIP
import com.subspace.stickerlab.anim.GpuBatch1.port
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.data.EffectType

/** The ports of `ext/Batch1BFx.kt`; A, B, C hold the values of each effect's k1... function. */
internal object GpuBatch1_B {
    /** The element's center, the origin of every pattern. */
    private const val O = """
    float ox = (bnd.x + bnd.z) * 0.5; float oy = (bnd.y + bnd.w) * 0.5;
    float px = x + 0.5 - ox; float py = y + 0.5 - oy;
"""

    val RECOLORS: Map<EffectType, Port> = mapOf(
        EffectType.PERLIN_CONTOURS to port("""
    float px = x + 0.5; float py = y + 0.5;
    float q = fld(px, py);
    float gx = fld(px + 1.0, py) - q; float gy = fld(px, py + 1.0) - q;
    float grad = max(0.02, sqrt(gx * gx + gy * gy));
    float level = floor(q + 0.5);
    float cover = clamp(B.x - abs(q - level) / grad + 0.5, 0.0, 1.0);
    float3 o = c.rgb * (mod(floor(q), 2.0) < 0.5 ? B.z : B.w);
    o = mix(o, mix(c_line.rgb, c_line2.rgb, clamp(level / A.y * 1.6 - 0.3, 0.0, 1.0)), cover);
    return mix(c, float4(o, c.a), clamp(B.y, 0.0, 1.0));""", listOf("line", "line2"), """
float fld(float px, float py) {
    float a = (px - (bnd.x + bnd.z) * 0.5) / A.x / C.x; float b = (py - (bnd.y + bnd.w) * 0.5) / A.x;
    return (gnoise(a + A.z, b + A.w, 0.0) * 0.72 + gnoise(a * 2.1 - A.w, b * 2.1 + A.z, 5.0) * 0.28) * A.y;
}
""") { k1Perlin() },
    )

    val PASS: Map<EffectType, Port> = mapOf(
        EffectType.VORONOI_STAINED to port("""
$SKIP
$O
    float sz = A.x;
    float ix = floor(px / sz); float iy = floor(py / sz);
    float2 bs = float2(0.0); float f1 = 1e9; float bk = 0.0;
    for (int k = 0; k < 9; k++) {
        float2 q = seedAt(ix, iy, float(k));
        float d = dot(float2(px, py) - q, float2(px, py) - q);
        if (d < f1) { f1 = d; bs = q; bk = float(k); }
    }
    float edge = 1e9;
    for (int k = 0; k < 9; k++) {
        if (float(k) == bk) continue;
        float2 q = seedAt(ix, iy, float(k));
        float2 e = q - bs; float l = length(e);
        if (l < 1e-3) continue;
        edge = min(edge, dot((q + bs) * 0.5 - float2(px, py), e) / l);
    }
    float4 c = smp(ox + bs.x, oy + bs.y);
    if (c.a < 100.0 / 255.0) c = s;
    float3 col = sat(c.rgb, B.w);
    float dx = (px - bs.x) / sz; float dy = (py - bs.y) / sz;
    float sweep = max(0.0, 1.0 - abs(fract((px + py) / (sz * 9.0) - A.z) - 0.5) * 6.0);
    float3 o = clamp(col * (1.0 + 0.35 * (dx * B.x + dy * B.y)) + sweep * 0.16, 0.0, 1.0);
    o = mix(o, c_lead.rgb, cl1(A.y - edge + 0.5));
    return fin(s, float4(o, s.a), A.w);""", listOf("lead"), H + """
float2 seedAt(float ix, float iy, float k) {
    float ax = ix + mod(k, 3.0) - 1.0; float ay = iy + floor(k / 3.0) - 1.0;
    return float2(ax + 0.5 + (ghash(ax, ay, 1.0) - 0.5) * B.z + 0.12 * sin(T * (A.z + ghash(ax, ay, 3.0))),
        ay + 0.5 + (ghash(ax, ay, 2.0) - 0.5) * B.z + 0.12 * cos(T * (A.z + ghash(ax, ay, 4.0)))) * A.x;
}
""") { k1Voronoi() },

        EffectType.DELAUNAY_SHARDS to port("""
$SKIP
$O
    float sz = A.x;
    float ix = floor(px / sz); float iy = floor(py / sz);
    float2 pt = float2(px, py);
    for (int q = 0; q < 18; q++) {
        float cell = floor(float(q) / 2.0); float tri = mod(float(q), 2.0);
        float cxi = ix + mod(cell, 3.0) - 1.0; float cyi = iy + floor(cell / 3.0) - 1.0;
        bool flip = ghash(cxi, cyi, 6.0) < 0.5;
        float2 a; float2 b; float2 c;
        if (tri < 0.5) {
            a = vert(cxi, cyi); b = vert(cxi + 1.0, cyi);
            c = flip ? vert(cxi, cyi + 1.0) : vert(cxi + 1.0, cyi + 1.0);
        } else {
            a = flip ? vert(cxi + 1.0, cyi) : vert(cxi, cyi);
            b = vert(cxi + 1.0, cyi + 1.0); c = vert(cxi, cyi + 1.0);
        }
        float e1 = (b.x - a.x) * (pt.y - a.y) - (b.y - a.y) * (pt.x - a.x);
        float e2 = (c.x - b.x) * (pt.y - b.y) - (c.y - b.y) * (pt.x - b.x);
        float e3 = (a.x - c.x) * (pt.y - c.y) - (a.y - c.y) * (pt.x - c.x);
        if (!((e1 >= 0.0 && e2 >= 0.0 && e3 >= 0.0) || (e1 <= 0.0 && e2 <= 0.0 && e3 <= 0.0))) continue;
        float4 col = smp(ox + (a.x + b.x + c.x) / 3.0, oy + (a.y + b.y + c.y) / 3.0);
        if (col.a < 100.0 / 255.0) col = s;
        float k = 1.0 + B.y * cos(T * (ghash(cxi, cyi, 7.0 + tri) + A.y));
        float add = abs(e1) / max(1.0, length(b - a)) < 1.0 ? B.z : 0.0;
        return fin(s, float4(clamp(col.rgb * k + add, 0.0, 1.0), s.a), A.w);
    }
    return o4(s.rgb, s.a);""", emptyList(), H + """
float2 vert(float ax, float ay) {
    return float2(ax + (ghash(ax, ay, 1.0) - 0.5) * B.x + 0.16 * A.z * sin(T * (A.y + ghash(ax, ay, 3.0))),
        ay + (ghash(ax, ay, 2.0) - 0.5) * B.x + 0.16 * A.z * cos(T * (A.y + ghash(ax, ay, 4.0)))) * A.x;
}
""") { k1Delaunay() },

        EffectType.HEX_TILE_SHIFT to port("""
$SKIP
$O
    float r = A.x; float cw = r * 1.732; float rh = r * 1.5;
    float j0 = floor(py / rh);
    float best = 1e9; float hx = 0.0; float hy = 0.0;
    for (int n = 0; n < 2; n++) {
        float j = j0 + float(n);
        float shift = mod(j, 2.0) < 0.5 ? 0.0 : 0.5;
        float cxx = (floor(px / cw - shift + 0.5) + shift) * cw;
        float d = (px - cxx) * (px - cxx) + (py - j * rh) * (py - j * rh);
        if (d < best) { best = d; hx = cxx; hy = j * rh; }
    }
    float sa = 0.0; float3 acc = float3(0.0);
    for (int k = 0; k < 7; k++) {
        float a = float(k) * T / 6.0; float rr = k == 6 ? 0.0 : r * 0.55;
        float4 c = smp(ox + hx + cos(a) * rr, oy + hy + sin(a) * rr);
        sa += c.a; acc += c.rgb * c.a;
    }
    float3 col = sa > 0.01 ? acc / sa : s.rgb;
    float wv = (hx + hy * 0.6) / (r * 14.0);
    if (B.y > 2.5) wv = ghash(floor(hx * 2.0 / cw + 0.5), floor(hy / rh + 0.5), 3.0);
    else if (B.y > 1.5) wv = 0.0;
    else if (B.y > 0.5) wv = sqrt(hx * hx + hy * hy) / (r * 14.0);
    float phase = 0.5 - 0.5 * cos(T * (A.y - wv));
    float scale = B.x - A.z * 0.45 * phase;
    float dx = abs(px - hx); float dy = abs(py - hy);
    float cover = cl1(scale * r * 0.866 - max(dx, dx * 0.5 + dy * 0.866) + 0.5);
    float tone = 1.08 - 0.16 * (py - hy) / r * B.z - 0.12 * phase;
    float3 o = mix(c_gap.rgb, clamp(col * tone, 0.0, 1.0), cover);
    return fin(s, float4(o, s.a), A.w);""", listOf("gap"), H) { k1Hex() },

        EffectType.REACTION_DIFFUSION_SKIN to port("""
$SKIP
$O
    float a = px / A.x; float b = py / A.x;
    float qx = a + (gnoise(a * 0.7 + A.z, b * 0.7 + A.w, 4.0) - 0.5) * 2.2 * B.z;
    float qy = b + (gnoise(a * 0.7 - A.w, b * 0.7 + A.z, 9.0) - 0.5) * 2.2 * B.z;
    float worm = 1.0 - abs(gnoise(qx * 0.85, qy * 0.85, 0.0) - 0.5) * 2.0;
    float e = sobel(x, y);
    float acc = e; float rr = A.y;
    for (int k = 0; k < 8; k++) {
        float an = float(k) * T / 8.0; float d = k < 4 ? rr * 0.6 : rr * 1.2;
        acc += sobel(floor(x + cos(an) * d + 0.5), floor(y + sin(an) * d + 0.5));
    }
    float near = cl1(acc / 9.0 * 1.5 + max(e - 0.3, 0.0) + B.w);
    float grow = cl1((near + B.x * 1.1 - 0.72) * 2.4);
    float thr = 1.0 - B.y * grow;
    float cover = sm(thr - 0.05, thr + 0.05, worm) * cl1(grow * 4.0);
    float ridge = cl1((worm - thr) / max(0.05, 1.0 - thr));
    float3 o = mix(s.rgb, c_deep.rgb, cl1(grow * 1.3) * 0.82);
    o = mix(o, mix(c_coral.rgb, float3(1.0, 0.949, 0.863), ridge * ridge * 0.85), cover);
    return fin(s, float4(o, s.a), amt * 2.5);""", listOf("coral", "deep"), H) { k1React() },

        EffectType.TRUCHET_TILES to port("""
$SKIP
$O
    float2 tq = tn1(float2(px, py), B.xy); px = tq.x; py = tq.y;
    float sz = A.x;
    float gx = px / sz; float gy = py / sz;
    float ci = floor(gx); float cj = floor(gy);
    float2 cc = bk1(float2(ci + 0.5, cj + 0.5) * sz, B.xy);
    float4 c = smp(ox + cc.x, oy + cc.y);
    if (c.a < 100.0 / 255.0) c = s;
    bool flip = (lum(c.rgb) > 0.55) != (ghash(ci, cj, 1.0) < 0.5);
    float fx0 = gx - ci; float fy = gy - cj;
    if (flip) fx0 = 1.0 - fx0;
    bool first = fx0 + fy < 1.0;
    float qx = first ? fx0 : fx0 - 1.0; float qy = first ? fy : fy - 1.0;
    bool straight = (A.w > 0.5 && A.w < 1.5) || (A.w > 1.5 && ghash(ci, cj, 8.0) < 0.5);
    float d = (straight ? abs(abs(qx) + abs(qy) - 0.5) * 0.7071 : abs(sqrt(qx * qx + qy * qy) - 0.5)) * sz;
    float wid = max(1.0, sz * (0.08 + 0.24 * (1.0 - lum(c.rgb)))) * B.z;
    float cover = cl1(wid * 0.5 - d + 0.5);
    float along = atan(abs(qy), abs(qx) + 1e-6) / (PI / 2.0);
    float3 ln = mix(s.rgb * 0.25, c_ink.rgb, 0.6);
    float dash = fract(along - A.y);
    if (sp != 0.0 && dash < 0.4) ln = mix(ln, c_glow.rgb, sin(PI * dash / 0.4) * 0.9);
    float3 o = mix(clamp(c.rgb * 0.7 + 0.34, 0.0, 1.0), ln, cover);
    return fin(s, float4(o, s.a), A.z);""", listOf("ink", "glow"), H) { k1Truchet() },

        EffectType.MAZE_RENDER to port("""
$SKIP
$O
    float2 tq = tn1(float2(px, py), B.xy); px = tq.x; py = tq.y;
    float sz = A.x;
    float gx = px / sz; float gy = py / sz;
    float ci = floor(gx); float cj = floor(gy);
    float fx0 = (gx - ci) * sz; float fy = (gy - cj) * sz;
    float2 cc = bk1(float2(ci + 0.5, cj + 0.5) * sz, B.xy);
    float4 c = smp(ox + cc.x, oy + cc.y);
    if (c.a < 100.0 / 255.0) c = s;
    float wt = max(1.0, sz * (0.18 + 0.24 * (1.0 - lum(c.rgb)))) * B.z;
    bool up = ghash(ci, cj, 1.0) < 0.5;
    bool wall = (fy < wt && !up) || (fx0 < wt && up) || (fx0 < wt && fy < wt);
    float3 o;
    if (wall) o = sat(clamp(s.rgb * 0.9 + 0.14, 0.0, 1.0), 1.3);
    else {
        o = mix(c_floor.rgb, c.rgb, 0.18);
        float wave = fract((A.w > 2.5 ? sqrt(ci * ci + cj * cj) : (A.w > 1.5 ? cj : (A.w > 0.5 ? ci : ci + cj))) / 11.0 - A.y);
        if (sp != 0.0 && wave < 0.3) o = mix(o, c_glow.rgb, 1.0 - wave / 0.3);
    }
    return fin(s, float4(o, s.a), A.z);""", listOf("floor", "glow"), H) { k1Maze() },

        EffectType.DOT_GRID_WAVES to port("""
$SKIP
$O
    float pitch = A.x; float amp = A.y;
    float wx = sin(T * (py / A.z + A.w)); float wy = sin(T * (px / A.z - A.w));
    float gx = (px + amp * wx) / pitch; float gy = (py + amp * wy) / pitch;
    float mx = (floor(gx) + 0.5) * pitch - amp * wx; float my = (floor(gy) + 0.5) * pitch - amp * wy;
    float4 c = smp(ox + mx, oy + my);
    if (c.a < 100.0 / 255.0) c = s;
    float dx = (gx - floor(gx) - 0.5) * pitch; float dy = (gy - floor(gy) - 0.5) * pitch;
    float r = pitch * (0.2 + 0.36 * sqrt(lum(c.rgb))) * (1.0 + 0.18 * wx * wy) * B.z;
    float sd = r - sqrt(dx * dx + dy * dy);
    if (B.y > 2.5) sd = r * 0.3 - abs(sqrt(dx * dx + dy * dy) - r * 0.75);
    else if (B.y > 1.5) sd = r * 1.2 - abs(dx) - abs(dy);
    else if (B.y > 0.5) sd = r * 0.9 - max(abs(dx), abs(dy));
    float cover = cl1(sd + 0.5);
    float3 o = mix(mix(c_back.rgb, c.rgb, 0.08), sat(clamp(c.rgb * 1.1 + 0.05, 0.0, 1.0), 1.25), cover);
    return fin(s, float4(o, s.a), B.x);""", listOf("back"), H) { k1Dots() },

        EffectType.LINE_SCAN_PORTRAIT to port("""
$SKIP
$O
    float2 tq = tn1(float2(px, py), B.xy); px = tq.x; py = tq.y;
    float gap = A.x; float amp = A.y;
    float k0 = floor(py / gap);
    float3 o = c_back.rgb;
    for (int n = -1; n <= 4; n++) {
        float k = k0 + float(n);
        float base = (k + 0.5) * gap;
        float2 cc = bk1(float2(px, base), B.xy);
        float4 c = smp(ox + cc.x, oy + cc.y);
        float l = lum(c.rgb) * c.a;
        float ln = base - amp * (l - 0.35) + gap * 0.22 * B.w * sin(T * (px / (gap * 6.0) - A.z + k * 0.17)) * (0.3 + l);
        float cover = cl1(max(0.6, gap * (0.1 + 0.22 * l)) * B.z - abs(py - ln) + 0.5);
        float3 col = c.a < 100.0 / 255.0 ? s.rgb * 0.6 : sat(clamp(c.rgb * 1.1 + 0.18, 0.0, 1.0), 1.2);
        o = mix(o, col, cover);
    }
    return fin(s, float4(o, s.a), A.w);""", listOf("back"), H) { k1Scan() },

        EffectType.CONCENTRIC_PORTRAIT to port("""
$SKIP
    float pitch = A.x;
    float dx = x + 0.5 - ctr.x; float dy = y + 0.5 - ctr.y;
    float r = sqrt(dx * dx + dy * dy);
    if (B.x > 2.5) r = max(abs(dx), abs(dx) * 0.5 + abs(dy) * 0.866);
    else if (B.x > 1.5) r = (abs(dx) + abs(dy)) * 0.7071;
    else if (B.x > 0.5) r = max(abs(dx), abs(dy));
    float q = r / pitch - A.y;
    float f = q - floor(q);
    float mid = (floor(q) + 0.5 + A.y) * pitch;
    float4 c = smp(ctr.x + dx / max(r, 1e-3) * mid, ctr.y + dy / max(r, 1e-3) * mid);
    if (c.a < 100.0 / 255.0) c = s;
    float wid = pitch * (0.1 + 0.82 * cl1((1.0 - lum(c.rgb)) * 1.6 - 0.15)) * B.y;
    float cover = cl1(wid * 0.5 - abs(f - 0.5) * pitch + 0.5);
    float3 o = mix(c_paper.rgb, A.z > 0.5 ? sat(c.rgb * 0.62, 1.6) : c_ink.rgb, cover);
    return fin(s, float4(o, s.a), A.w);""", listOf("ink", "paper"), H) { k1Rings() },

        EffectType.KANTHA_QUILT to port("""
$SKIP
$O
    float2 tq = tn1(float2(px, py), B.xy); px = tq.x; py = tq.y;
    float gap = A.x;
    float wob = gap * A.z * sin(T * (px / (gap * 7.0) + A.y + py / (gap * 23.0)));
    float q = (py + wob) / gap;
    float row = floor(q); float f = q - row;
    float2 cc = bk1(float2(px, py - wob * 0.5), B.xy);
    float4 c = smp(ox + cc.x, oy + cc.y);
    if (c.a < 100.0 / 255.0) c = s;
    float3 col = clamp(floor(c.rgb * 3.0 + 0.5) / 3.0, 0.0, 1.0);
    col = mix(col, c_cloth.rgb, 0.22);
    float patchV = ghash(floor(px / (gap * 4.0)), floor(py / (gap * 3.0)), 3.0);
    float k = 0.86 + 0.22 * sin(PI * f) + (patchV - 0.5) * 0.18 * B.w;
    k += (ghash(floor(x / 2.0), y, 4.0) - 0.5) * 0.1;
    float3 o = clamp(col * k, 0.0, 1.0);
    float period = max(3.0, gap * 1.15) * B.z;
    float along = fract(px / period + row * 0.37 + ghash(row, 7.0, 0.0) * 0.2) * period;
    float len = period * 0.66;
    float dy = abs(f - 0.5) * gap;
    float dxe = max(0.0, abs(along - len * 0.5) - len * 0.5 + gap * 0.08);
    float d = sqrt(dxe * dxe + dy * dy);
    float3 st = lum(col) > 0.62 ? col * 0.35 : c_thread.rgb;
    o = mix(o, o * 0.6, cl1(gap * 0.2 - d + 1.5) * 0.7);
    o = mix(o, clamp(st * (1.12 - dy / gap * 1.2), 0.0, 1.0), cl1(gap * 0.13 - d + 0.5));
    return fin(s, float4(o, s.a), A.w);""", listOf("thread", "cloth"), H) { k1Kantha() },

        EffectType.IKAT_WEAVE to port("""
$O
    bool across = B.x > 0.5;
    if (across) { float sw = px; px = py; py = sw; }
    float tw = A.x;
    float gx = px / tw; float col = floor(gx);
    float bundle = floor(col / B.y);
    float off = A.y * ((ghash(bundle, 1.0, 0.0) - 0.5) * 1.1 + (ghash(col, 2.0, 0.0) - 0.5) * 0.9 + 0.25 * sin(T * (A.z + ghash(col, 3.0, 0.0))));
    float4 c = across ? smp(x + 0.5 + off, y + 0.5) : smp(x + 0.5, y + 0.5 + off);
    if (none(c)) return half4(0);
    float f = gx - col;
    float weft = floor(py / tw);
    float k = 0.82 + 0.3 * sin(PI * f);
    k *= mod(col + weft, 2.0) < 0.5 ? 1.06 : 0.9;
    k = 1.0 + (k - 1.0) * B.z;
    k += (ghash(col, floor((py + off) / (tw * 4.0)), 5.0) - 0.5) * 0.14;
    float3 o = clamp(c.rgb * k + (ghash(col, 9.0, 0.0) - 0.5) * 0.05, 0.0, 1.0);
    return fin(here(p), float4(o, c.a), A.w);""", emptyList(), H) { k1Ikat() },

        EffectType.LATCH_HOOK_RUG to port("""
$SKIP
$O
    float sz = A.x;
    float ci = floor(px / sz); float cj = floor(py / sz);
    bool mesh = abs(fract(px / sz * 2.0) - 0.5) < 0.16 || abs(fract(py / sz * 2.0) - 0.5) < 0.16;
    float3 o = c_backing.rgb * (mesh ? 1.0 : 0.45);
    for (int jj = -1; jj <= 0; jj++) for (int kk = -1; kk <= 1; kk++) {
        float j = cj + float(jj); float k = ci + float(kk);
        float ax = (k + 0.5) * sz; float ay = (j + 0.15) * sz;
        float4 c = smp(ox + ax, oy + (j + 0.5) * sz);
        if (c.a < 100.0 / 255.0) c = s;
        float sway = 0.22 * B.y * sin(T * (A.y + ghash(k, j, 1.0)));
        for (int q = 0; q < 3; q++) {
            float fq = float(q);
            float a = (fq - 1.0) * 0.48 + sway + (ghash(k, j, 2.0 + fq) - 0.5) * 0.35 * B.x;
            float ln = sz * (0.95 + 0.35 * ghash(k, j, 6.0 + fq)) * A.w;
            float r = sz * 0.23;
            float2 b = float2(sin(a), cos(a)) * ln;
            float2 d0 = float2(px - ax, py - ay);
            float al = clamp(dot(d0, b) / max(dot(b, b), 1e-4), 0.0, 1.0);
            float d = length(d0 - b * al);
            if (d >= r + 0.5) continue;
            float across = d / r;
            float twist = sin(T * (al * 3.0 + across * 0.6 + fq * 0.3));
            float tone = 1.18 - across * across * 0.6 + twist * 0.1 + (fq - 1.0) * 0.07 - (1.0 - al) * 0.3;
            o = mix(o, clamp(c.rgb * tone, 0.0, 1.0), cl1(r - d + 0.5));
        }
    }
    return fin(s, float4(o, s.a), A.z);""", listOf("backing"), H) { k1Rug() },

        EffectType.MACRAME_KNOTS to port("""
$SKIP
    float pitch = A.x;
    float ox = (bnd.x + bnd.z) * 0.5; float oy = (bnd.y + bnd.w) * 0.5;
    float py = y + 0.5 - oy;
    float px = x + 0.5 - ox + pitch * 0.12 * B.y * sin(T * (py / (pitch * 6.0) + A.y));
    float a = (px + py) * 0.7071 / pitch; float b = (px - py) * 0.7071 / pitch;
    float na = floor(a + 0.5); float nb = floor(b + 0.5);
    float da = (a - na) * pitch; float db = (b - nb) * pitch;
    float hw = pitch * 0.2 * A.w;
    float3 o = mix(c_wall.rgb, s.rgb * 0.3, 0.4);
    bool over = mod(na + nb, 2.0) < 0.5;
    for (int n = 0; n < 2; n++) {
        bool onA = (n == 1) == over;
        float d = onA ? da : db;
        if (abs(d) >= hw + 1.0) continue;
        float t0 = onA ? b : a;
        float3 c = onA ? dye(na, b, s).rgb : dye(a, nb, s).rgb;
        float across = d / hw;
        float twist = sin(T * (t0 * 3.2 + across * 0.55));
        float3 cord = clamp(c * (1.15 - across * across * 0.55 + twist * 0.14) + 0.05, 0.0, 1.0);
        o = mix(o, o * 0.5, cl1(hw - abs(d) + 1.5));
        o = mix(o, cord, cl1(hw - abs(d) + 0.5));
    }
    float r = sqrt(da * da + db * db); float kr = pitch * 0.31 * B.x;
    if (kr > 0.0 && r < kr + 1.5) {
        float3 c = dye(na, nb, s).rgb;
        float wrap = sin(T * ((da - db) * 0.7071 / (pitch * 0.17)));
        float tone = 1.22 - (r / kr) * (r / kr) * 0.62 + wrap * 0.14;
        o = mix(o, o * 0.45, cl1(kr - r + 1.5));
        o = mix(o, clamp(c * tone + 0.04, 0.0, 1.0), cl1(kr - r + 0.5));
    }
    return fin(s, float4(o, s.a), A.z);""", listOf("wall"), H + """
float4 dye(float p0, float q0, float4 s) {
    float4 c = smp((bnd.x + bnd.z) * 0.5 + (p0 + q0) * 0.7071 * A.x, (bnd.y + bnd.w) * 0.5 + (p0 - q0) * 0.7071 * A.x);
    return c.a < 100.0 / 255.0 ? s : c;
}
""") { k1Macrame() },

        EffectType.SASHIKO_PANEL to port("""
$SKIP
$O
    float m = A.x; float lw0 = A.w;
    float hf = m * 0.5;
    float4 c = smp(ox + (floor(px / hf) + 0.5) * hf, oy + (floor(py / hf) + 0.5) * hf);
    if (c.a < 100.0 / 255.0) c = s;
    float bright = lum(c.rgb);
    float3 o = clamp(c_cloth.rgb * (0.3 + 1.25 * bright + (ghash(x, floor(y / 2.0), 1.0) - 0.5) * 0.18), 0.0, 1.0);
    float cover = 0.0;
    float dash = max(3.0, m * 0.17) * B.y;
    if (bright > 0.42) {
        float off = bright > 0.78 ? 2.0 : 1.0;
        for (int q = 0; q < 2; q++) {
            if (float(q) >= off) break;
            float sx = px - float(q) * hf; float sy = py - float(q) * hf;
            float dx = sx - floor(sx / m + 0.5) * m; float dy = sy - floor(sy / m + 0.5) * m;
            float d = abs(sqrt(dx * dx + dy * dy) - hf * 0.98);
            if (B.x > 1.5) d = abs(max(abs(dx), abs(dy)) - hf * 0.6);
            else if (B.x > 0.5) d = abs(abs(dx) + abs(dy) - hf * 0.98) * 0.7071;
            float ang = atan(dy, dx + 1e-6) * hf / dash;
            if (fract(ang - A.y) < 0.68) cover = max(cover, cl1(lw0 - d + 0.5));
        }
    }
    if (bright > 0.66) {
        float dx = abs(px - floor(px / m + 0.5) * m); float dy = abs(py - floor(py / m + 0.5) * m);
        if (fract(py / dash - A.y) < 0.68) cover = max(cover, cl1(lw0 - dx + 0.5));
        if (fract(px / dash - A.y) < 0.68) cover = max(cover, cl1(lw0 - dy + 0.5));
    }
    if (bright <= 0.42) {
        float dx = abs(px - floor(px / hf + 0.5) * hf); float dy = abs(py - floor(py / hf + 0.5) * hf);
        float arm = m * 0.11;
        if (dx < arm && dy < arm) cover = max(cover, cl1(lw0 * 0.8 - min(dx, dy) + 0.5));
    }
    o = mix(o, c_thread.rgb, cover);
    return fin(s, float4(o, s.a), A.z);""", listOf("cloth", "thread"), H) { k1Sashiko() },
    )
}
