package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuBatch1.port
import com.subspace.stickerlab.anim.GpuBatch6.OUT
import com.subspace.stickerlab.anim.GpuBatch6.RIM
import com.subspace.stickerlab.anim.GpuBatch6.mat
import com.subspace.stickerlab.anim.GpuBatch6.turned
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.data.EffectType

/** The ports of `ext/Batch6BFx.kt`; A, B, C hold the values of each effect's k6... function. */
internal object GpuBatch6_B {
    val RECOLORS: Map<EffectType, Port> = mapOf(
        EffectType.SUEDE to mat("""
    float px = x + 0.5; float py = y + 0.5;
    float sc = A.x; float grain = A.w; float ca = B.x; float sa = B.y;
    float a = px * ca + py * sa; float b = py * ca - px * sa;
    float stroke = smoothstep(0.4, 0.6, fbm6(a / (sc * 1.8), b / (sc * 0.45), 1.0));
    float q = ((px - B.z) * ca + (py - B.w) * sa) / C.x + (gnoise(b / (sc * 0.3), 0.5, 2.0) - 0.5) * 0.3;
    float brushed = smoothstep(-0.04, 0.04, A.z - q) * smoothstep(-0.04, 0.04, q - A.z + 0.7);
    float nap = mix(stroke, 1.0 - stroke, brushed);
    float g = gnoise(px / grain, py / grain, 3.0) - 0.5;
    float fine = gnoise(a / (grain * 4.0), b / grain, 4.0) - 0.5;
    return out6(c, c_color.rgb, A.y, 0.72 + 0.42 * nap * C.y + g * 0.3 * C.z + fine * 0.22 * C.z, 0.0, 1.0);""", listOf("color")) { k6Suede() },

        EffectType.SNAKESKIN to mat("""
    float px = x + 0.5; float py = y + 0.5; float s = A.x; float sh = s * 0.55;
    float j0 = floor(py / sh);
    float d = 2.0; float lx = 0.0; float ly = 0.0; float ci = 0.0; float cj = 0.0;
    for (int n = -1; n <= 1; n++) {
        float j = j0 + float(n);
        float off = mod(j, 2.0) < 0.5 ? 0.0 : 0.5;
        float i = floor(px / s - off);
        float qx = (px / s - off - i - 0.5) / 0.56;
        float qy = (py - (j + 0.5) * sh) / (s * 0.66);
        float e = abs(qx) + abs(qy);
        if (e < 1.0) { d = e; lx = qx; ly = qy; ci = i; cj = j; break; }
    }
    float bx = (ci + 0.5) * s; float by = (cj + 0.5) * sh;
    float blot = 0.0;
    if (B.w < 0.5) blot = smoothstep(0.48, 0.6, fbm6(bx / (s * 2.6), by / (s * 2.6), 2.0));
    else if (B.w < 1.5) blot = smoothstep(0.45, 0.6, 0.5 + 0.5 * sin(T * by / (s * 4.4)));
    else if (B.w < 2.5) blot = smoothstep(0.45, 0.6, abs(fract(bx / (s * 5.0)) - 0.5) + abs(fract(by / (s * 4.4)) - 0.5));
    float3 tone = mix(c_color.rgb, c_color2.rgb, blot);
    float k = 1.12 - 0.35 * cl6(ly + 0.3) - 0.6 * smoothstep(0.72, 1.0, d) + (ghash(ci, cj, 4.0) - 0.5) * 0.22;
    float keel = cl6(1.0 - abs(lx) * 5.0) * cl6(1.0 - d);
    float q = fract(((px - B.x) * 0.7 + (py - B.y) * 0.7) / (B.z * 2.4) - A.z);
    float sheen = cl6(1.0 - abs(q - 0.5) * 4.0);
    if (d > 1.5) k = 0.4;
    return out6(c, tone, A.y, k, keel * 0.14 * C.x + sheen * cl6(0.6 - ly * 0.5) * (1.0 - d * 0.5) * 0.35, 1.0);""",
            listOf("color", "color2")) { k6Snake() }.turned(),

        EffectType.CROC_LEATHER to mat("""
    float s = A.x; float seam = max(1.0, s * 0.07 * A.w);
    float ux = x + 0.5; float uy = y + 0.5;
    float px = ux + (gnoise(ux / s * 1.7, uy / s * 1.7, 1.0) - 0.5) * s * 0.28;
    float py = uy + (gnoise(ux / s * 1.7, uy / s * 1.7, 2.0) - 0.5) * s * 0.28;
    float j = floor(py / s);
    float wid = s * (0.85 + 0.6 * ghash(0.0, j, 3.0));
    float gx = px / wid + ghash(0.0, j, 4.0);
    float i = floor(gx);
    float dx = (gx - i - 0.5) * wid; float dy = py - (j + 0.5) * s;
    float cr = s * 0.28;
    float qx = abs(dx) - (wid / 2.0 - cr); float qy = abs(dy) - (s / 2.0 - cr);
    float sd = length(float2(max(qx, 0.0), max(qy, 0.0))) + min(max(qx, qy), 0.0) - cr + seam;
    float k = 0.28; float add = 0.0;
    if (sd <= 0.0) {
        float dome = smoothstep(0.0, s * 0.26, -sd);
        float slope = (-dx / wid - dy / s) * (1.0 - dome * 0.65);
        k = 0.62 + 0.42 * dome + slope * 0.9 * B.w + (ghash(i, j, 5.0) - 0.5) * 0.18;
        float pit = length(float2(dx / wid - (ghash(i, j, 6.0) - 0.5) * 0.4, dy / s - (ghash(i, j, 7.0) - 0.5) * 0.4));
        if (pit < 0.07) k *= 0.65;
        float q = fract(((ux - B.x) + (uy - B.y)) / (B.z * 3.0) - A.z);
        float gloss = cl6(1.0 - abs(q - 0.5) * 4.0);
        add = dome * cl6(0.3 - dx / wid - dy / s) * (0.1 + gloss * 0.55);
    }
    return out6(c, c_color.rgb, A.y, k, add, 1.0);""", listOf("color")) { k6Croc() }.turned(),

        EffectType.CORK_BOARD to mat("""
    float px = x + 0.5; float py = y + 0.5; float s = A.x;
    float wx = px + (gnoise(px / s, py / s, 1.0) - 0.5) * s * 0.9;
    float wy = py + (gnoise(px / s, py / s, 2.0) - 0.5) * s * 0.9;
    float3 o = vor(wx, wy, s, 3.0);
    float k = 0.72 + 0.6 * o.z + 0.6 * (o.z - 0.5) * C.x;
    k *= 0.82 + 0.18 * smoothstep(0.0, 0.18, o.y);
    k *= 0.9 + 0.2 * gnoise(px / max(1.2, s * 0.22), py / max(1.2, s * 0.22), 4.0);
    if (o.z > 0.9) k += 0.25;
    float3 o2 = vor(px, py, s * 2.6, 9.0);
    float add = 0.0;
    if (o2.z < B.w && o2.x < 0.2) k *= 0.35; else if (o2.z < B.w && o2.x < 0.29) add = 0.07;
    float dx = (px - B.x) / B.z - A.z * 0.6; float dy = (py - B.y) / B.z - A.w * 0.6;
    add += 0.14 * cl6(1.0 - (dx * dx + dy * dy));
    return out6(c, c_color.rgb, A.y, k, add, 1.0);""", listOf("color")) { k6Cork() },

        EffectType.BAMBOO to mat("""
    float px = x + 0.5; float py = y + 0.5; float wd = A.x; float seg = A.w;
    float i = floor(px / wd);
    float q = (px / wd - i) * 2.0 - 1.0;
    float off = ghash(i, 0.0, 1.0) * seg;
    float sy = py + off - q * q * wd * 0.1;
    float m = sy - floor(sy / seg) * seg - seg / 2.0;
    float grain = gnoise(px / max(1.3, wd * 0.07), py / (wd * 1.4), 2.0) - 0.5;
    float k = (0.45 + 0.68 * sqrt(max(0.0, 1.0 - q * q))) * (1.0 + (ghash(i, floor(sy / seg), 3.0) - 0.5) * 0.18) + grain * 0.28;
    float add = 0.3 * cl6(1.0 - abs(q - A.z + 0.15) * 4.0);
    float nw = max(1.0, wd * 0.07);
    if (abs(m) < nw) { k *= 0.5; add = 0.0; } else if (m < -nw && m > -nw * 3.0) add += 0.2;
    if (abs(q) > 0.94) { k = 0.25; add = 0.0; }
    float3 cane = mix(c_color.rgb, c_color2.rgb, B.x * smoothstep(0.35, 0.65, ghash(i, 0.0, 9.0)));
    return out6(c, cane, A.y, k, add, 1.0);""", listOf("color", "color2")) { k6Bamboo() }.turned(),

        EffectType.STRAW_WEAVE to mat("""
    float px = x + 0.5; float py = y + 0.5; float s = A.x;
    float a = (px + py) * 0.7071 / s; float b = (py - px) * 0.7071 / s;
    float ia = floor(a); float ib = floor(b);
    float fa = a - ia; float fb = b - ib;
    float m4 = mod(ia + ib, 4.0);
    bool plain = B.w > 0.5; bool alongA = plain ? mod(ia + ib, 2.0) < 0.5 : m4 < 1.5;
    float across = alongA ? fa : fb;
    float run = alongA ? b : a;
    float lane = alongA ? ia : ib + 57.0;
    float split = fract(across * 2.0);
    float k = 0.62 + 0.5 * sin(PI * across) - 0.14 * cl6(1.0 - min(split, 1.0 - split) * 7.0);
    k += (gnoise(lane * 3.1 + across * 5.0, run * 0.6, 2.0) - 0.5) * 0.4 + (ghash(lane, 0.0, 3.0) - 0.5) * 0.2;
    float pos = plain ? 2.0 * (alongA ? fb : fa) : mod(m4, 2.0) + (alongA ? fb : fa);
    k *= 0.72 + 0.28 * smoothstep(0.0, 0.45, min(pos, 2.0 - pos));
    float al = 1.0;
    float hole = min(min(fa, 1.0 - fa), min(fb, 1.0 - fb));
    if (mod(ia - ib, 2.0) < 0.5 && abs(fa - 0.5) > 0.3 && abs(fb - 0.5) > 0.3) { al = 1.0 - A.w; k = 0.35; }
    else if (hole < 0.05) k *= 0.6;
    float q = fract(((px - B.x) + (py - B.y) * 0.4) / (B.z * 2.5) - A.z);
    float gl = cl6(1.0 - abs(q - 0.5) * 4.0);
    return out6(c, ghash(lane, 0.0, 9.0) < C.x ? c_color2.rgb : c_color.rgb, A.y, k, gl * sin(PI * across) * 0.25, al);""", listOf("color", "color2")) { k6Straw() }.turned(),

        EffectType.CORAL_REEF to mat("""
    float px = x + 0.5; float py = y + 0.5; float s = A.x; float dt = max(3.0, s * 0.17);
    float wx = px / s + (gnoise(px / s * 1.4, py / s * 1.4, 1.0) - 0.5) * 1.1;
    float wy = py / s + (gnoise(px / s * 1.4, py / s * 1.4, 2.0) - 0.5) * 1.1;
    float r1 = 1.0 - abs(gnoise(wx * 1.3, wy * 1.3, 3.0) - 0.5) * 5.0;
    float r2 = 1.0 - abs(gnoise(wx * 2.7, wy * 2.7, 4.0) - 0.5) * 6.0;
    float br = cl6(max(r1, r2 * 0.75));
    float3 hue = mix(c_color.rgb, c_color2.rgb, smoothstep(0.4, 0.62, fbm6(px / (s * 2.2), py / (s * 2.2), 5.0)));
    float3 tone = mix(c_deep.rgb, hue, smoothstep(0.05, 0.6, br));
    float k = 0.75 + 0.5 * br;
    float3 o = vor(px, py, dt, 6.0);
    float add = 0.0;
    if (o.x < 0.22 * B.x) k *= 0.62; else if (o.x < 0.42 * B.x) add = 0.16 * br;
    float caus = 1.0 - abs(gnoise(wx * 1.6 + A.z, wy * 1.6 + A.w, 7.0) - 0.5) * 8.0;
    add += max(0.0, caus) * 0.22 * B.y;
    return out6(c, tone, A.y, k, add, 1.0);""", listOf("color", "color2", "deep")) { k6Coral() },

        EffectType.SEASHELL_RIDGE to mat("""
    float dx = x + 0.5 - A.x; float dy = y + 0.5 - A.y;
    float r = sqrt(dx * dx + dy * dy) / B.y;
    float a = atan(dx, -dy) / PI + r * B.w;
    float q = fract(a * B.x) * 2.0 - 1.0;
    float ridge = sqrt(max(0.0, 1.0 - q * q));
    float growth = fract(r * 9.0 + 0.12 * ridge);
    float line = smoothstep(0.78, 0.9, growth) * (1.0 - smoothstep(0.94, 1.0, growth));
    float ring = smoothstep(0.35, 0.65, 0.5 + 0.5 * sin(T * (r * B.z + 0.1 * sin(a * 9.0))));
    float3 tone = mix(c_color.rgb, c_color2.rgb, ring * 0.7);
    float k = 0.62 + 0.45 * ridge - 0.18 * q - 0.25 * line;
    float hue = T * (a * 1.4 + r * 1.1 - A.w);
    float4 o = out6(c, tone, A.z, k, ridge * ridge * ridge * 0.1, 1.0);
    float kk = amt * 0.16 * ridge * C.x;
    return float4(clamp(o.rgb + kk * float3(sin(hue), sin(hue + T / 3.0), sin(hue + 2.0 * T / 3.0)), 0.0, 1.0), o.a);""",
            listOf("color", "color2")) { k6Shell() },

        EffectType.HONEYCOMB_MAT to mat("""
    float px = x + 0.5; float py = y + 0.5; float s = A.x; float rowH = s * 1.7320508;
    float ax = floor(px / s); float ay = floor(py / rowH);
    float2 ad = float2(px - (ax + 0.5) * s, py - (ay + 0.5) * rowH);
    float bx = floor(px / s - 0.5); float by = floor(py / rowH - 0.5);
    float2 bd = float2(px - (bx + 1.0) * s, py - (by + 1.0) * rowH);
    bool first = dot(ad, ad) < dot(bd, bd);
    float2 d = first ? ad : bd;
    float i = first ? ax * 2.0 : bx * 2.0 + 1.0;
    float j = first ? ay * 2.0 : by * 2.0 + 1.0;
    float e = max(abs(d.x), abs(d.x) * 0.5 + abs(d.y) * 0.8660254) / (s * 0.5);
    float k = 1.0; float add = 0.0; float al = 1.0; float3 tone = c_color.rgb;
    if (e > B.x) {
        k = 1.08 - 0.35 * (e - B.x) / 0.18 - 0.25 * d.y / s;
        add = e < B.x + 0.07 ? 0.16 : 0.0;
    } else if (ghash(i, j, 1.0) < A.w) {
        tone = c_color2.rgb;
        float glow = 0.5 + 0.5 * sin(A.z + ghash(i, j, 2.0) * T);
        k = 1.15 - 0.4 * e * e + 0.25 * glow;
        float hx = d.x / s + 0.14; float hy = d.y / s + 0.14;
        add = 0.12 * glow * (1.0 - e) + 0.55 * cl6(1.0 - sqrt(hx * hx * 1.6 + hy * hy * 4.0) * 7.0);
    } else {
        k = 0.3 + 0.3 * cl6(e) + 0.35 * cl6(d.y / s + 0.3);
        al = 1.0 - B.y;
    }
    return out6(c, tone, A.y, k, add, al);""", listOf("color", "color2")) { k6Comb() }.turned(),
    )

    val PASS: Map<EffectType, Port> = mapOf(
        EffectType.MOSS_FUR to port("""
    float px = x + 0.5 - frameOrg.x; float py = y + 0.5 - frameOrg.y;
    float tf = A.x; float fz = A.w;
    float jx = (gnoise(px / fz * 2.2, py / fz * 2.2, 1.0) - 0.5) * fz * 1.6 * B.w;
    float jy = (gnoise(px / fz * 2.2, py / fz * 2.2, 2.0) - 0.5) * fz * 1.6 * B.w;
    float4 c = smp(x + 0.5 + jx * amt, y + 0.5 + jy * amt);
    if (none(c)) return half4(0);
    float3 v0 = vor(px + jx * 0.8, py + jy * 0.8, tf, 3.0);
    float above = vor(px + jx * 0.8 - A.z, py + jy * 0.8 - tf * 0.28, tf, 3.0).x;
    float dome = cl6(1.0 - v0.x * 1.15);
    float crown = cl6((above - v0.x) * 2.2 + 0.35);
    float3 o = rim6(x, y, B.x);
    float top = cl6((o.y * B.y + o.z * B.z) * 1.6);
    float fleck = ghash(px - 0.5, py - 0.5, 7.0) - 0.5;
    float sh = 0.35 + 0.5 * dome + 0.55 * crown * dome + (v0.z - 0.5) * 0.35 + fleck * 0.3;
    float3 m = mix(c_color.rgb, c_color2.rgb, cl6(crown * dome * 1.2 + top * 0.7 + v0.z - 0.5));
    float bright = sh + top * 0.35; float add = top * top * 0.18;
    if (C.x > 0.0) {
        float3 fl = vor(px, py, tf * 1.8, 12.0);
        if (fl.z < C.x && fl.x < 0.26) { m = fl.x < 0.09 ? c_color2.rgb : c_color3.rgb; bright = 1.2 - fl.x; add = 0.05; }
    }
    float4 res = out6(c, m, A.y, bright, add, 1.0);
    return o4(res.rgb, res.a);""", listOf("color", "color2", "color3"), OUT + RIM) { k6Moss() },

        EffectType.BONE_MATERIAL to port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float pore = A.x;
    float px = x + 0.5 - frameOrg.x; float py = y + 0.5 - frameOrg.y;
    float3 o = rim6(x, y, B.x * (0.82 + 0.36 * ghash(px - 0.5, py - 0.5, 11.0)));
    float rim = cl6((1.0 - o.x) * 2.0);
    float facing = o.y * A.z + o.z * A.w;
    float blot = fbm6(px / (pore * 6.0), py / (pore * 6.0), 2.0);
    float shadow = cl6(rim * (0.75 - facing) + (0.55 - lum(c.rgb)) * 0.9 + (blot - 0.55) * 2.0);
    float wx = px + (gnoise(px / pore, py / pore, 3.0) - 0.5) * pore;
    float3 v0 = vor(wx, py, pore, 4.0);
    float sh = 1.02 - rim * 0.3 + facing * 0.3 + (gnoise(px / (pore * 0.4), py / (pore * 0.4), 5.0) - 0.5) * 0.1;
    float add = 0.0;
    if (v0.z < B.y) {
        float hole = 0.1 + v0.z * 0.35;
        if (v0.x < hole) sh *= 0.62; else if (v0.x < hole + 0.12) add = 0.06;
    }
    float3 tone = mix(c_color.rgb, c_color2.rgb, cl6(shadow * B.z));
    float3 res = mix(c.rgb, clamp(mix(tone, c.rgb, A.y) * sh + add, 0.0, 1.0), amt);
    return o4(res, c.a);""", listOf("color", "color2"), OUT + RIM) { k6Bone() },

        EffectType.EGGSHELL to port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float sp0 = A.x; float cs = B.z;
    float px = x + 0.5 - frameOrg.x; float py = y + 0.5 - frameOrg.y;
    float3 o = rim6(x, y, B.x * (0.82 + 0.36 * ghash(px - 0.5, py - 0.5, 11.0)));
    float nx = o.y; float ny = o.z;
    float nz = sqrt(max(0.0, 1.0 - nx * nx - ny * ny));
    float d = nx * A.z * 0.75 + ny * A.w * 0.75 + nz * 0.66;
    float hx = nx - A.z * 0.42; float hy = ny - A.w * 0.42;
    float hl = cl6(1.0 - (hx * hx + hy * hy) * 7.0);
    float sh = 0.66 + 0.42 * cl6(d) - 0.12 * cl6((1.0 - o.x) * 2.0);
    float3 tone = c_color.rgb;
    float3 vs = vor(px, py, sp0, 3.0);
    if (vs.z < B.w && vs.x < 0.1 + vs.z * 0.5) tone = mix(c_color.rgb, c_color2.rgb, 0.45 + vs.z);
    float wx = px + (gnoise(px / cs * 5.0, py / cs * 5.0, 4.0) - 0.5) * cs * 0.3;
    float wy = py + (gnoise(px / cs * 5.0, py / cs * 5.0, 5.0) - 0.5) * cs * 0.3;
    float add = hl * hl * 0.35 * C.x;
    if (B.y > 0.0) {
        float wh0 = smoothstep(0.66 - 0.5 * B.y, 0.74 - 0.5 * B.y, gnoise(px / (cs * 0.6), py / (cs * 0.6), 6.0));
        if (wh0 > 0.0) {
            float crack = cl6(max(0.45, sp0 * 0.07) - vor(wx, wy, cs, 7.0).y * cs * 0.5 + 0.4) * wh0;
            sh *= 1.0 - 0.65 * crack;
        }
    }
    float4 res = out6(c, tone, A.y, sh, add, 1.0);
    return o4(res.rgb, res.a);""", listOf("color", "color2"), OUT + RIM) { k6Egg() },
    )
}
