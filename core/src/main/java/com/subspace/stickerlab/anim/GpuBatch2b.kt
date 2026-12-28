package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuBatch2.port
import com.subspace.stickerlab.data.EffectType

/** The shaders of `ext/Batch2BFx.kt` (see [GpuBatch2]). */
internal object GpuBatch2b {
    private const val BRICKS = """
float3 brickCol(float k) {
    if (k < 0.5) return float3(0.816, 0.063, 0.071);
    if (k < 1.5) return float3(0.969, 0.561, 0.078);
    if (k < 2.5) return float3(0.965, 0.808, 0.11);
    if (k < 3.5) return float3(0.18, 0.62, 0.275);
    if (k < 4.5) return float3(0.106, 0.435, 0.769);
    if (k < 5.5) return float3(0.957, 0.957, 0.941);
    if (k < 6.5) return float3(0.125, 0.125, 0.141);
    if (k < 7.5) return float3(0.851, 0.725, 0.541);
    return float3(0.541, 0.29, 0.165);
}
float brickAt(float i, float j) {
    float4 pic = avg(ctr.x + i * A.y, ctr.y + j * A.y, A.y, A.y);
    if (pic.a < 0.5) return -1.0;
    float best = 0.0; float bd = 1e9;
    for (int k = 0; k < 9; k++) {
        float3 q = pic.rgb - brickCol(float(k));
        float d = dot(q * q, float3(0.3, 0.59, 0.11));
        if (d < bd) { bd = d; best = float(k); }
    }
    return best;
}
"""

    val PORTS = mapOf(
        port(EffectType.SPRITE_FLICKER, """
    float cell = A.y; float flip = A.z; float ph = A.w;
    float i = floor((X - ctr.x) / cell); float j = floor((Y - ctr.y) / cell);
    float mx = ctr.x + (i + 0.5) * cell; float my = ctr.y + (j + 0.5) * cell;
    float4 pic = tap(mx, my);
    float4 o = float4(0.0);
    if (pic.a >= 0.5) o = solid(floor(clamp(pic.rgb, 0.0, 1.0) * D.z + 0.5) / D.z);
    else if (D.y > 0.5 && (tap(mx - cell, my).a >= 0.5 || tap(mx + cell, my).a >= 0.5 || tap(mx, my - cell).a >= 0.5 || tap(mx, my + cell).a >= 0.5)) o = float4(0.04, 0.02, 0.08, 1.0);
    if (o.a == 0.0) return o;
    float row = (my - bnd.y) / max(1.0, bnd.w - bnd.y);
    float away = min(abs(row - (ph * 1.5 - 0.25)), abs(row - (ph * 1.5 - 0.25) - 1.5));
    if (mod(j + flip, 2.0) > 0.5) {
        if (away < D.x) return float4(0.0);
        o.rgb *= 0.82;
    }
    return o;"""),

        port(EffectType.TILE_MAP_STYLE, """
    float cell = A.y; float ph = A.z;
    float i = floor((X - ctr.x) / cell); float j = floor((Y - ctr.y) / cell);
    float4 pic = avg(ctr.x + i * cell, ctr.y + j * cell, cell, cell);
    if (pic.a < 0.3) return float4(0.0);
    float px = min(7.0, floor((X - ctr.x - i * cell) / cell * 8.0)); float py = min(7.0, floor((Y - ctr.y - j * cell) / cell * 8.0));
    float3 h = rgb2hsv(pic.rgb);
    float3 c = floor(pic.rgb * 4.0 + 0.5) / 4.0;
    float k = 1.0;
    float n0 = ghash(px, py, 1.0);
    float kind = h.z < 0.3 ? 1.0 : (h.y < 0.22 ? 2.0 : ((h.x < 0.07 || h.x > 0.86) ? 3.0 : (h.x < 0.2 ? 4.0 : (h.x < 0.45 ? 5.0 : (h.x < 0.74 ? 6.0 : 7.0)))));
    if (D.x > 0.5) kind = D.x;
    if (kind < 1.5) {
        float qx = mod(px + (py >= 4.0 ? 2.0 : 0.0), 4.0); float qy = mod(py, 4.0);
        k = (qx < 0.5 || qy < 0.5) ? 1.9 : ((qx > 2.5 || qy > 2.5) ? 0.6 : 1.1);
        c += float3(0.12, 0.12, 0.14);
    } else if (kind < 2.5) {
        k = (px < 0.5 || py < 0.5) ? 1.12 : ((px > 6.5 || py > 6.5) ? 0.62 : ((abs(px - py) < 0.5 && px < 4.5 && px > 1.5) ? 1.15 : 0.93));
    } else if (kind < 3.5) {
        k = (mod(py, 4.0) > 2.5 || mod(px + (py >= 4.0 ? 4.0 : 0.0), 8.0) > 6.5) ? 1.55 : (n0 < 0.15 ? 0.8 : 1.0);
    } else if (kind < 4.5) {
        k = n0 < 0.18 ? 0.76 : (n0 > 0.85 ? 1.22 : 1.0);
    } else if (kind < 5.5) {
        float blade = ghash(px, floor((py + mod(px, 3.0)) / 3.0), 2.0);
        k = blade < 0.28 ? 1.35 : (blade < 0.55 ? 0.68 : 1.0);
    } else if (kind < 6.5) {
        float crest = mod(py + floor(sin(px * 0.7853982 + ph * T + i * 2.0) * 1.5 + 0.5), 4.0);
        k = crest < 0.5 ? 1.6 : (crest > 2.5 ? 0.82 : 1.0);
    } else {
        float fx0 = abs(px - 3.5); float fy = abs(py - 3.5);
        if (fx0 < 1.0 && fy < 1.0) c = float3(1.0, 0.85, 0.2);
        else if ((fx0 < 1.0 && fy < 3.0) || (fy < 1.0 && fx0 < 3.0)) k = 1.5;
        else k = 0.7;
    }
    k = max(0.0, 1.0 + (k - 1.0) * D.y);
    if (px < 0.5 || py < 0.5) k *= 1.0 - D.z;
    return solid(c * k);"""),

        port(EffectType.MODE7_FLOOR, """
    float e = A.x; float ph = A.y; float scale = A.z;
    float hy = bnd.y + (bnd.w - bnd.y) * C.x;
    float bw = max(2.0, bnd.z - bnd.x); float bh = max(2.0, bnd.w - bnd.y);
    float dy = Y - hy;
    float3 warm = c3.rgb;
    if (dy <= 0.0) {
        float3 o = mix(warm, c1.rgb, sm(0.0, e * 1.1, -dy));
        float sx = X - ctr.x; float sy = Y - hy;
        if (D.x > 0.0 && length(float2(sx, sy)) < e * D.x && fract(sy / (e * 0.055)) > -sy / (e * 0.6) - 0.12) o = mix(float3(1.0, 0.93, 0.5), float3(1.0, 0.4, 0.45), sm(-e * D.x, 0.0, sy));
        return solid(o);
    }
    float d = max(0.75, dy);
    float wx = (X - ctr.x) / d * e * D.w / (bw * scale) + D.z;
    float wz = e * D.w / d / scale + ph;
    float3 o = D.y < 0.5 || mod(floor(wx * 2.0 + 0.5) + floor(wz * 2.0), 2.0) < 0.5 ? c2.rgb : c2.rgb * 0.68;
    float4 pic = tap(bnd.x + fract(wx + 0.5) * bw, bnd.y + (1.0 - fract(wz)) * bh);
    o = mix(o, pic.rgb, pic.a);
    return solid(mix(o, warm, 1.0 - sm(0.0, e * 0.22, dy)));"""),

        port(EffectType.ASCII_COLOR_MATRIX, """
    float cw = A.y; float ch = cw * 1.45; float ph = A.z;
    float i = floor((X - ctr.x) / cw); float j = floor((Y - ctr.y) / ch);
    float x0 = ctr.x + i * cw; float y0 = ctr.y + j * ch;
    float4 pic = avg(x0, y0, cw, ch);
    if (pic.a < 0.3) return float4(0.0);
    float gl = 36.0 + min(8.0, floor(lum(pic.rgb) * 8.99));
    float pick = ghash(i, j, 6.0);
    if (D.x > 2.5) gl = pick < 0.5 ? 0.0 : 1.0; else if (D.x > 1.5) gl = min(9.0, floor(pick * 10.0)); else if (D.x > 0.5) gl = 10.0 + min(25.0, floor(pick * 26.0));
    float on = glyph(gl, X, Y, x0 + cw * 0.08, y0 + ch * 0.08, cw * 0.84, ch * 0.84);
    float run = fract(j * 0.07 - ph + ghash(i, 0.0, 4.0));
    float head = sm(D.z, 1.0, run);
    if (on < 0.5) return float4(pic.r * D.y, pic.g * D.y + head * 0.08, pic.b * D.y, 0.94);
    float3 o = mul3(sat(pic.rgb, 1.5), 1.05 + 0.35 * head);
    return solid(mix(o, float3(0.8, 1.0, 0.85), head * head * 0.6));"""),

        port(EffectType.BRAILLE_DOTS, """
    float cw = A.y; float ch = cw * 2.0; float ph = A.z;
    float hf = cw * 0.5;
    float i = floor((X - ctr.x) / hf); float j = floor((Y - ctr.y) / hf);
    float mx = ctr.x + (i + 0.5) * hf; float my = ctr.y + (j + 0.5) * hf;
    float4 pic = tap(mx, my);
    if (pic.a < 0.5 && s.a < 0.5) return float4(0.0);
    float4 o = float4(c2.rgb, max(s.a, pic.a));
    if (pic.a < 0.5) return o;
    float k = mod(j, 4.0) * 2.0 + mod(i, 2.0);
    float order = k < 0.5 ? 0.0 : (k < 1.5 ? 4.0 : (k < 2.5 ? 6.0 : (k < 3.5 ? 2.0 : (k < 4.5 ? 3.0 : (k < 5.5 ? 7.0 : (k < 6.5 ? 5.0 : 1.0))))));
    float lv = lum(pic.rgb) + D.z * sin(T * (ph - (floor((X - ctr.x) / cw) + floor((Y - ctr.y) / ch)) * 0.11));
    float d = length(float2(X - mx, Y - my));
    bool lit = lv > (order + 0.3) / 9.0;
    if (!lit && D.y < 0.5) return o;
    float cover = cov(d - hf * (lit ? 0.43 : 0.16) * D.x);
    float3 c = lit ? (A.w > 0.5 ? mix(sat(pic.rgb, 1.3), float3(1.0), 0.15) : c1.rgb) : mix(c2.rgb, float3(1.0), 0.25);
    return over(float4(c, cover), o);"""),

        port(EffectType.HEX_DUMP, """
    float e = A.x; float cw = A.y; float ch = cw * 1.6; float shift = A.z;
    float l = bnd.x - cw * 5.5; float tp = bnd.y - e * 0.08; float r = bnd.z + e * 0.08; float bt = bnd.w + e * 0.08;
    if (least4(X - l, r - X, Y - tp, bt - Y) < 0.0) return float4(0.0);
    float i = floor((X - l) / cw); float j = floor((Y - tp) / ch);
    float x0 = l + i * cw; float y0 = tp + j * ch;
    float row = mod(j + shift, 16.0);
    float4 bgc = float4(c2.rgb, 0.95);
    float4 pic = avg(x0, y0, cw, ch);
    bool addr = i < 4.0;
    float4 back = pic.a > 0.5 ? over(float4(pic.rgb, D.x), bgc) : bgc;
    if (!addr && (i < 5.0 || mod(i - 5.0, 3.0) > 1.5)) return back;
    float gl = floor(ghash(i, row, 8.0) * D.z);
    if (addr) gl = i < 2.0 ? 0.0 : (i < 3.0 ? row : 0.0);
    float on = glyph(gl, X, Y, x0 + cw * 0.08, y0 + ch * 0.14, cw * 0.82, ch * 0.72);
    if (on < 0.5) return addr ? bgc : back;
    if (addr) return float4(0.55, 0.6, 0.68, 1.0);
    return solid(pic.a > 0.5 ? mix(sat(pic.rgb, 1.4), float3(1.0), 0.3) : c1.rgb * D.y);"""),

        port(EffectType.BINARY_SKIN, """
    if (none(s)) return float4(0.0);
    float cw = A.y; float ch = cw * 1.3; float move = A.z;
    float i = floor((X - ctr.x) / cw);
    float shift = move + ghash(i, 0.0, 2.0) * 8.0;
    float j = floor((Y - ctr.y) / ch - shift);
    float x0 = ctr.x + i * cw; float y0 = ctr.y + (j + shift) * ch;
    float4 pic = tap(x0 + cw * 0.5, y0 + ch * 0.5);
    if (pic.a < 0.5) pic = s;
    float lv = lum(pic.rgb);
    float row = mod(j, 8.0);
    float pick = ghash(i, row, 5.0);
    float gl = D.x > 1.5 ? 10.0 + min(25.0, floor(pick * 26.0)) : (D.x > 0.5 ? min(9.0, floor(pick * 10.0)) : (pick < 0.5 ? 0.0 : 1.0));
    float sc = 0.5 + 0.5 * lv;
    float gw = cw * 0.92 * sc; float gh = ch * 0.96 * sc;
    float on = glyph(gl, X, Y, x0 + (cw - gw) * 0.5, y0 + (ch - gh) * 0.5, gw, gh);
    if (on < 0.5) return float4(pic.rgb * float3(0.22, 0.22, 0.25), s.a);
    float3 o = mul3(mix(pic.rgb, c1.rgb, D.z), 1.25);
    o = row > 6.5 ? mix(o, float3(1.0), D.y) : mul3(o, 0.65 + row * 0.06);
    return float4(o, s.a);"""),

        port(EffectType.PUNCH_CARD, """
    float e = A.x; float cw = A.y; float ch = cw * 1.6; float ph = A.z;
    float l = bnd.x - e * 0.13; float tp = bnd.y - e * 0.11; float r = bnd.z + e * 0.13; float bt = bnd.w + e * 0.11;
    float over = max(0.0, cw * (D.y - 1.0));
    float read = l - over + ph * (r - l + 2.0 * over);
    if (least4(X - l, r - X, Y - tp, bt - Y) < 0.0 || (X - l) + (Y - tp) < e * D.z) return float4(0.0);
    float i = floor((X - ctr.x) / cw); float j = floor((Y - ctr.y) / ch);
    float x0 = ctr.x + i * cw; float y0 = ctr.y + j * ch;
    float4 pic = avg(x0, y0, cw, ch);
    float dark = (1.0 - lum(pic.rgb)) * pic.a;
    float3 o = c1.rgb;
    if (mod(j, 2.0) < 0.5) o *= 0.96;
    float hx = X - x0 - cw * 0.5; float hy = Y - y0 - ch * 0.5;
    bool punched = pic.a > 0.4 && dark + 0.12 > ghash(i, j, 9.0) * 0.55;
    if (punched) o = mix(o, float3(0.1, 0.07, 0.05), cov(D.x > 1.5 ? (abs(hx) * 1.4 + abs(hy)) * 0.7 - cw * 0.42 : (D.x > 0.5 ? length(float2(hx, hy)) - cw * 0.42 : boxd(hx, hy, cw * 0.33, ch * 0.4))));
    else if (cw >= 5.0) {
        if (glyph(mod(j, 10.0), X, Y, x0 + cw * 0.28, y0 + ch * 0.25, cw * 0.44, ch * 0.5) > 0.5) o *= 0.72;
    }
    if (A.w > 0.5) {
        float d = abs(X - read);
        float bw = cw * D.y;
        if (d < bw) o = mix(o, c2.rgb, (1.0 - d / bw) * ((punched && abs(hx) < cw * 0.33) ? 0.95 : 0.4));
    }
    return solid(o);"""),

        port(EffectType.STITCH_CHART, """
    float e = A.x; float cell = A.y; float ph = A.z;
    float l = bnd.x - e * 0.08; float tp = bnd.y - e * 0.08; float r = bnd.z + e * 0.08; float bt = bnd.w + e * 0.08;
    float hl = D.z > 0.5 ? l + ph * (r - l) : tp + ph * (bt - tp);
    if (least4(X - l, r - X, Y - tp, bt - Y) < 0.0) return float4(0.0);
    float i = floor((X - ctr.x) / cell); float j = floor((Y - ctr.y) / cell);
    float lx = X - ctr.x - i * cell; float ly = Y - ctr.y - j * cell;
    float4 pic = avg(ctr.x + i * cell, ctr.y + j * cell, cell, cell);
    float3 o = c1.rgb;
    if (pic.a > 0.4) {
        float3 q = floor(pic.rgb * 2.0 + 0.5);
        o = mix(q / 2.0, float3(1.0), 0.12);
        float kind = mod(q.r * 9.0 + q.g * 3.0 + q.b, 5.0);
        float px = lx - cell * 0.5; float py = ly - cell * 0.5;
        float ln = max(0.55, cell * 0.075); float reach = cell * 0.3;
        float d = 0.0;
        if (kind < 0.5) d = max(min(abs(px - py), abs(px + py)) * 0.70710677 - ln, max(abs(px), abs(py)) - reach);
        else if (kind < 1.5) d = abs(length(float2(px, py)) - reach * 0.9) - ln;
        else if (kind < 2.5) d = max(min(abs(px), abs(py)) - ln, max(abs(px), abs(py)) - reach);
        else if (kind < 3.5) d = max(abs(px) * 0.866 - py * 0.5 - reach * 0.5, py - reach * 0.6);
        else d = length(float2(px, py)) - reach * 0.55;
        float3 symbol = lum(o) > 0.45 ? float3(0.08, 0.07, 0.1) : float3(0.97, 0.97, 0.95);
        if (D.x > 0.5) o = mix(o, symbol, cov(d));
    }
    bool bold = (mod(i, D.y) < 0.5 && lx < max(1.4, cell * 0.16)) || (mod(j, D.y) < 0.5 && ly < max(1.4, cell * 0.16));
    if (bold) o *= 0.3; else if (lx < 1.0 || ly < 1.0) o *= 0.68;
    if (A.w > 0.5 && abs((D.z > 0.5 ? ctr.x + (i + 0.5) * cell : ctr.y + (j + 0.5) * cell) - hl) < cell * 0.5) o = mix(o, c2.rgb, D.w);
    return solid(o);"""),

        port(EffectType.LEGO_PLATE, """
    float e = A.x; float cell = A.y;
    float lx0 = cos(A.z); float ly0 = sin(A.z);
    float gl = floor((bnd.x - e * 0.08 - ctr.x) / cell) * cell + ctr.x; float gt = floor((bnd.y - e * 0.08 - ctr.y) / cell) * cell + ctr.y;
    float gr = -floor(-(bnd.z + e * 0.08 - ctr.x) / cell) * cell + ctr.x; float gb = -floor(-(bnd.w + e * 0.08 - ctr.y) / cell) * cell + ctr.y;
    if (X < gl || X > gr || Y < gt || Y > gb) return float4(0.0);
    float i = floor((X - ctr.x) / cell); float j = floor((Y - ctr.y) / cell);
    float qx = X - ctr.x - i * cell; float qy = Y - ctr.y - j * cell;
    float kind = brickAt(i, j);
    float3 bs = kind < 0.0 ? c1.rgb : brickCol(kind);
    bool first = mod(i + j, 2.0) < 0.5;
    bool joined = D.y < 0.5 && abs(brickAt(first ? i + 1.0 : i - 1.0, j) - kind) < 0.5;
    float k = 1.0;
    float seam = max(0.7, cell * 0.07) * D.z;
    if (kind >= 0.0) {
        if (qy < seam || (qx < seam && (first || !joined))) k = 1.28;
        if (qy > cell - seam || (qx > cell - seam && (!first || !joined))) k = 0.6;
    }
    float px = qx - cell * 0.5; float py = qy - cell * 0.5;
    float rr = cell * 0.31 * D.w;
    float d = D.x > 1.5 ? cell * 9.0 : (D.x > 0.5 ? max(abs(px), abs(py)) : length(float2(px, py)));
    float2 sh = float2(px + lx0 * cell * 0.13, py + ly0 * cell * 0.13);
    if (D.x < 1.5 && d > rr && (D.x > 0.5 ? max(abs(sh.x), abs(sh.y)) : length(sh)) < rr) k *= 0.66;
    float3 o = mul3(bs, k);
    if (d < rr + 0.5) {
        float side = (px * lx0 + py * ly0) / rr;
        o = mix(o, mul3(bs, 1.08 + 0.4 * side * sm(0.4, 1.0, d / rr)), cov(d - rr));
    }
    return solid(o);""", BRICKS),

        port(EffectType.PERLER_MELT, """
    float cell = A.y; float melt = A.z;
    float i = floor((X - ctr.x) / cell); float j = floor((Y - ctr.y) / cell);
    float d1 = 1e6; float d2 = 1e6; float3 best = float3(0.0); float hole = 1e6;
    for (int dj = -1; dj <= 1; dj++) for (int di = -1; di <= 1; di++) {
        float ci = i + float(di); float cj = j + float(dj);
        float4 pic = tap(ctr.x + (ci + 0.5) * cell, ctr.y + (cj + 0.5) * cell);
        if (pic.a < 0.5) continue;
        float mx = ctr.x + (ci + 0.5 + (ghash(ci, cj, 1.0) - 0.5) * 0.35 * melt) * cell;
        float my = ctr.y + (cj + 0.5 + ghash(ci, cj, 2.0) * 0.38 * melt) * cell;
        float2 q = float2(X - mx, (Y - my) * (1.0 - 0.18 * melt));
        float d = D.y > 0.5 ? max(abs(q.x), abs(q.y)) : length(q);
        if (d < d1) { d2 = d1; d1 = d; best = pic.rgb; hole = d; } else if (d < d2) d2 = d;
    }
    float rr = cell * (0.47 + 0.2 * melt);
    float cover = cov(d1 - rr);
    if (cover <= 0.0) return float4(0.0);
    float inHole = D.x > 0.0 ? cov(hole - cell * (0.23 - 0.17 * melt) * D.x) : 0.0;
    float k = 1.0 + 0.28 * D.z * sm(0.45, 0.0, abs(d1 / rr - 0.62)) - 0.3 * sm(0.72, 1.0, d1 / rr);
    if (d2 < rr) k *= 0.82 + 0.18 * sm(0.0, cell * 0.22, d2 - d1);
    return float4(mul3(sat(best, 1.15), k), cover * (1.0 - inHole));"""),

        port(EffectType.PEGBOARD, """
    float e = A.x; float cell = A.y; float ph = A.z;
    float l = bnd.x - e * 0.1; float tp = bnd.y - e * 0.1; float r = bnd.z + e * 0.1; float bt = bnd.w + e * 0.1;
    if (least4(X - l, r - X, Y - tp, bt - Y) < 0.0) return float4(0.0);
    float i = floor((X - ctr.x) / cell); float j = floor((Y - ctr.y) / cell);
    float mx = ctr.x + (i + 0.5) * cell;
    float rr = cell * 0.37;
    float3 o = mix(c1.rgb, c1.rgb * 0.32, cov(length(float2(X - mx, Y - ctr.y - (j + 0.5) * cell)) - cell * 0.17));
    for (int dj = 0; dj <= 2; dj++) {
        float cj = j + float(dj);
        float my = ctr.y + (cj + 0.5) * cell;
        float4 pic = tap(mx, my);
        if (pic.a < 0.5) continue;
        float high = cell * ((0.15 + 0.85 * lum(pic.rgb)) * D.x + D.y * sin(T * (ph - (i + cj) * 0.09)));
        float px = X - mx;
        float top = my - high;
        if (length(float2(px - rr * 0.5, Y - my - rr * 0.35)) < rr) o *= 0.62;
        float near = Y - min(max(Y, top), my);
        float body = D.z > 0.5 ? max(abs(px), abs(near)) - rr * 0.9 : length(float2(px, near)) - rr;
        float cap = D.z > 0.5 ? max(abs(px), abs(Y - top)) - rr * 0.9 : length(float2(px, Y - top)) - rr;
        o = mix(o, mul3(pic.rgb, 0.6 - 0.2 * px / rr), cov(body));
        float3 lid = mul3(pic.rgb, 1.05);
        if (length(float2(px + rr * 0.3, Y - top + rr * 0.3)) < rr * 0.28) lid = mix(lid, float3(1.0), 0.55);
        o = mix(o, lid, cov(cap));
    }
    return solid(o);"""),

        port(EffectType.LED_CUBE, """
    float e = A.x; float cell = A.y; float s1 = A.z; float k1 = A.w;
    float hw = (bnd.z - bnd.x) * 0.5 + e * 0.1; float hh = (bnd.w - bnd.y) * 0.5 + e * 0.1;
    float bx = (bnd.x + bnd.z) * 0.5; float by = (bnd.y + bnd.w) * 0.5;
    float4 o = boxd(X - bx, Y - by, hw, hh) < 0.0 ? float4(c1.rgb, 0.9) : float4(0.0);
    for (int n = 0; n < 3; n++) {
        float layer = float(n);
        float scale = 1.0 - (2.0 - layer) * 0.09;
        float sx = (layer - 1.0) * cell * 1.1 * s1 * D.x; float sy = (layer - 1.0) * cell * 0.45 * k1 * D.x;
        float qx = ctr.x + (X - ctr.x - sx) / scale; float qy = ctr.y + (Y - ctr.y - sy) / scale;
        float i = floor((qx - ctr.x) / cell); float j = floor((qy - ctr.y) / cell);
        float mx = ctr.x + (i + 0.5) * cell; float my = ctr.y + (j + 0.5) * cell;
        if (abs(mx - bx) > hw || abs(my - by) > hh) continue;
        float d = length(float2(qx - mx, qy - my)) * scale;
        float4 pic = tap(mx, my);
        float need = n == 0 ? 0.0 : (n == 1 ? 0.33 : 0.56);
        float power = n == 0 ? 0.5 : (n == 1 ? 0.72 : 1.0);
        if (pic.a >= 0.5 && lum(pic.rgb) >= need) {
            float3 led = mul3(sat(pic.rgb, 1.5), power * 1.15);
            float halo = max(0.0, 1.0 - d / (cell * 0.75));
            o = over(float4(led, halo * halo * 0.75 * power * D.z), o);
            o = over(float4(mix(led, float3(1.0), 0.35 * power), cov(d - cell * 0.22 * scale * D.y)), o);
        } else if (n == 2) {
            o = over(float4(c2.rgb, 0.28 * cov(d - cell * 0.13 * D.y)), o);
        }
    }
    return o;"""),

        port(EffectType.FLIP_DISC_BOARD, """
    float e = A.x; float cell = A.y; float ph = A.z;
    float l = bnd.x - e * 0.08; float tp = bnd.y - e * 0.08; float r = bnd.z + e * 0.08; float bt = bnd.w + e * 0.08;
    if (least4(X - l, r - X, Y - tp, bt - Y) < 0.0) return float4(0.0);
    float i = floor((X - ctr.x) / cell); float j = floor((Y - ctr.y) / cell);
    float mx = ctr.x + (i + 0.5) * cell; float my = ctr.y + (j + 0.5) * cell;
    float4 pic = tap(mx, my);
    bool lit = pic.a >= 0.5 && lum(pic.rgb) > D.z;
    if (D.w > 0.5 && pic.a >= 0.5) lit = !lit;
    float sq = 1.0;
    if (A.w > 0.5) {
        float f = fract(ph - (D.x > 2.5 ? ghash(i, j, 2.0) : (D.x > 1.5 ? sqrt(i * i + j * j) : (D.x > 0.5 ? j + i * 0.4 : i + j * 0.4)) * 0.028));
        if (f < 0.2) {
            sq = max(0.1, abs(cos(3.1415927 * f / 0.2)));
            if (f < 0.1) lit = !lit;
        }
    }
    float px = X - mx; float py = (Y - my) / sq;
    float d = D.y > 1.5 ? (abs(px) + abs(py)) * 0.7071 - cell * 0.3375 : (D.y > 0.5 ? max(abs(px), abs(py)) - cell * 0.414 : length(float2(px, py)) - cell * 0.45);
    float shade = 1.05 - 0.3 * (px + py) / cell - 0.25 * (1.0 - sq);
    float3 face = lit ? mul3(c1.rgb, shade) : float3(0.16, 0.16, 0.18) * shade;
    return solid(mix(float3(0.07, 0.07, 0.08), face, cov(d)));"""),

        port(EffectType.SPLIT_FLAP_IMAGE, """
    float e = A.x; float cw = A.y; float ch = cw * 1.35; float ph = A.z;
    float l = bnd.x - e * 0.07; float tp = bnd.y - e * 0.07; float r = bnd.z + e * 0.07; float bt = bnd.w + e * 0.07;
    if (least4(X - l, r - X, Y - tp, bt - Y) < 0.0) return float4(0.0);
    float i = floor((X - ctr.x) / cw); float j = floor((Y - ctr.y) / ch);
    float x0 = ctr.x + i * cw; float y0 = ctr.y + j * ch;
    float lx = (X - x0) / cw; float ly = (Y - y0) / ch;
    float gap = max(0.6, cw * 0.05) * D.y;
    if ((X - x0) < gap || (x0 + cw - X) < gap || (Y - y0) < gap || (y0 + ch - Y) < gap) return float4(0.03, 0.03, 0.04, 1.0);
    float4 pic = avg(x0, y0, cw, ch);
    float3 tc = pic.a < 0.3 ? float3(0.15, 0.15, 0.17) : floor(pic.rgb * D.x + 0.5) / D.x;
    float f = fract(ph - (D.z > 1.5 ? ghash(i, j, 9.0) : (D.z > 0.5 ? i * 0.075 + j * 0.008 : j * 0.075 + i * 0.008)));
    float stp = 3.0; float part = 0.0;
    if (A.w > 0.5 && f < 0.3) { stp = floor(f / 0.1); part = fract(f / 0.1); }
    float card = stp; float fold = 1.0;
    if (stp < 3.0) {
        float tn = cos(3.1415927 * part);
        if (ly < 0.5) {
            card = stp + 1.0;
            if (tn > 0.0 && 0.5 - ly < 0.5 * tn) { card = stp; fold = 0.55 + 0.45 * tn; }
        } else {
            card = stp;
            if (tn < 0.0 && ly - 0.5 < -0.5 * tn) { card = stp + 1.0; fold = 0.55 - 0.45 * tn; }
        }
    }
    float other = card >= 2.5 ? 1.0 : 0.25 + 1.3 * ghash(i, j, card + 3.0);
    float k = fold * other * (ly < 0.5 ? 1.08 : 0.9);
    if (abs(Y - y0 - ch * 0.5) < max(0.6, ch * 0.035)) k *= 0.3;
    if (abs(ly - 0.5) < 0.09 && (lx < 0.12 || lx > 0.88)) return float4(0.55, 0.55, 0.58, 1.0);
    return solid(tc * k);"""),

        port(EffectType.SAND_MANDALA, """
    float e = A.x; float ring = A.y; float move = A.z; float petals = A.w; float grain = B.x;
    float big = e * D.w;
    float gx = floor((X - ctr.x) / grain); float gy = floor((Y - ctr.y) / grain);
    float n1 = ghash(gx, gy, 1.0); float n2 = ghash(gx, gy, 2.0);
    float dx = X - ctr.x + (n1 - 0.5) * grain * 2.4; float dy = Y - ctr.y + (n2 - 0.5) * grain * 2.4;
    float r = length(float2(dx, dy));
    float th = turnsOf(dy, dx);
    if (r > big * (1.0 + 0.045 * cos(T * th * petals))) return float4(0.0);
    float k = floor(r / ring);
    float fk = r / ring - k;
    float f = abs(fract(th * petals + (mod(k, 2.0) < 0.5 ? move : -move) + k * D.x) - 0.5) * 2.0;
    float ang = f * 2.6 + k * 1.9;
    float dist = min(0.42 * e, (k + 0.5) * ring * 0.82);
    float4 pic = tap(ctr.x + dist * cos(ang), ctr.y + dist * sin(ang));
    float3 o = pic.a > 0.5 ? sat(pic.rgb, 1.25) : hsv2rgb(0.08 + k * 0.17 + D.y, 0.75, 0.9);
    if (fk > 0.25 + 0.62 * (1.0 - f * f)) o = hsv2rgb(k * 0.29 + 0.55 + D.y, 0.7, 0.62);
    else if (abs(f - 0.5) < 0.16 && abs(fk - 0.3) < 0.16) o = mix(o, float3(1.0, 0.95, 0.75), 0.75);
    if (fk < 0.1) o = float3(0.97, 0.93, 0.8);
    return solid(o * (1.0 + (0.42 * ghash(gx, gy, 3.0) - 0.22) * D.z));"""),

        port(EffectType.SCRATCHBOARD, """
    if (none(s)) return float4(0.0);
    float e = A.x; float gap = A.y; float ph = A.z;
    float dx = X - ctr.x; float dy = Y - ctr.y + e * 0.12;
    float r = length(float2(dx, dy));
    float rays = max(8.0, floor(e * 1.2 / gap + 0.5));
    float wave = gnoise(dx / (e * 0.16), dy / (e * 0.16), 1.0) * e * 0.13 * D.z;
    float q = D.x > 2.5 ? turnsOf(dy, dx) * rays : ((D.x > 1.5 ? dx : (D.x > 0.5 ? dy : r)) + wave) / gap;
    float ln = floor(q);
    float along = D.x < 0.5 ? turnsOf(dy, dx) * max(3.0, floor(ln * gap * T / (e * 0.2 * D.y) + 0.5)) : (D.x > 2.5 ? r + wave : (D.x > 1.5 ? dy : dx)) / (e * 0.2 * D.y);
    along += ghash(ln, 3.0, 2.0);
    float lv = lum(s.rgb);
    if (A.w > 0.5) {
        float d = abs((X - bnd.x + Y - bnd.y) / (bnd.z - bnd.x + bnd.w - bnd.y) - (ph * 1.6 - 0.3));
        lv += max(0.0, 1.0 - d / 0.16) * 0.35;
    }
    float taper = sqrt(max(0.0, sin(3.1415927 * fract(along))));
    float wide = gap * 0.92 * sm(0.05, 0.95, lv) * (0.35 + 0.65 * taper);
    float k = cov(abs(fract(q) - 0.5) * (D.x > 2.5 ? r * T / rays : gap) - wide * 0.5);
    float d0 = max(1.0, e * 0.02);
    if (D.w > 0.5 && (tap(X - d0, Y - d0).a < 0.5 || tap(X + d0, Y + d0).a < 0.5)) k = max(k, fract(q * 2.0) < 0.6 ? 1.0 : 0.0);
    return float4(mix(c1.rgb, c2.rgb, k), s.a);"""),

        port(EffectType.BATIK_CRACKLE, """
    if (none(s)) return float4(0.0);
    float e = A.x; float cell = A.y; float crack = A.z;
    float dx = X - ctr.x; float dy = Y - ctr.y;
    float wx = dx + (gnoise(dx / (cell * 0.4), dy / (cell * 0.4), 1.0) - 0.5) * cell * 0.5;
    float wy = dy + (gnoise(dx / (cell * 0.4), dy / (cell * 0.4), 2.0) - 0.5) * cell * 0.5;
    float lv = lum(s.rgb);
    float3 o = lv < 0.25 ? c1.rgb * 0.6 : (lv < 0.45 ? c1.rgb : (lv < 0.7 ? c2.rgb : c3.rgb));
    o = mul3(o, 1.0 + (0.24 * gnoise(dx / (cell * 0.7), dy / (cell * 0.7), 3.0) - 0.12) * D.y);
    float k = cov(vor(wx, wy, cell, 4.0).y * cell - crack);
    k = max(k, cov(vor(wx, wy, cell * 0.43, 9.0).y * cell * 0.43 - crack * 0.45) * 0.7);
    o = mix(o, c1.rgb * 0.28, k);
    float d = e * 0.055;
    if (D.x > 0.5 && (tap(X - d, Y).a < 0.5 || tap(X + d, Y).a < 0.5 || tap(X, Y - d).a < 0.5 || tap(X, Y + d).a < 0.5)) {
        float stp = max(3.0, e * 0.045);
        float px = dx - (floor(dx / stp) + 0.5) * stp; float py = dy - (floor(dy / stp) + 0.5) * stp;
        o = mix(o, float3(0.98, 0.93, 0.78), cov(length(float2(px, py)) - stp * 0.33));
    }
    return float4(o, s.a);"""),

        port(EffectType.PAPER_QUILLING, """
    float cell = A.y; float ph = A.z;
    float rowH = cell * 0.87;
    float j0 = floor((Y - ctr.y) / rowH);
    float bd = 1e6; float bx = 0.0; float by = 0.0; float bi = 0.0; float bj = 0.0;
    for (int dj = -1; dj <= 1; dj++) {
        float j = j0 + float(dj);
        float shift = mod(j, 2.0) * 0.5;
        float i = floor((X - ctr.x) / cell - shift + 0.5);
        float qx = X - ctr.x - (i + shift) * cell; float qy = Y - ctr.y - (j + 0.5) * rowH;
        float d = D.y > 1.5 ? (abs(qx) + abs(qy)) * 0.9 : (D.y > 0.5 ? max(abs(qx), abs(qy)) * 1.1 : length(float2(qx, qy)));
        if (d < bd) { bd = d; bx = qx; by = qy; bi = i; bj = j; }
    }
    float4 pic = avg(X - bx - cell * 0.4, Y - by - cell * 0.4, cell * 0.8, cell * 0.8);
    float4 o = none(s) ? float4(0.0) : float4(c1.rgb, s.a);
    if (pic.a < 0.25) return o;
    float rr = cell * 0.55;
    if (bd > rr) return o;
    float pitch = max(2.4, cell * 0.17) * D.x;
    float tn = mod(bi + bj, 2.0) < 0.5 ? 1.0 : -1.0;
    float q = bd / pitch - tn * (turnsOf(by, bx) + ph);
    bool rim = bd > rr - pitch * 0.6;
    float band = rim ? (bd - (rr - pitch * 0.3)) / pitch : fract(q) - 0.5;
    float3 light = mix(sat(pic.rgb, 1.25), float3(1.0), 0.1 * ghash(bi, bj, 1.0));
    float wide = cov((abs(band) - D.z) * pitch);
    float edge = 1.12 - 0.55 * sm(-0.1, 0.3, band);
    float3 bs = c1.rgb * 0.9;
    if (band > D.z) bs = c1.rgb * 0.66;
    float3 c = wide > 0.0 ? mix(bs, mul3(light, edge), wide) : bs;
    return over(float4(c, cov(bd - rr) * max(none(s) ? 0.0 : 1.0, wide)), o);"""),

        port(EffectType.MARBLED_PAPER, """
    if (none(s)) return float4(0.0);
    float e = A.x; float band = A.y; float ph = A.z; float swirl = A.w;
    float dx = X - ctr.x; float dy = Y - ctr.y;
    float amp = e * 0.13 * swirl;
    float y1 = dy + amp * sin(T * (dx / (e * 0.52) + ph));
    float x1 = dx + amp * sin(T * (y1 / (e * 0.43) - ph));
    float tooth = abs(fract(x1 / (e * 0.15 * D.x)) - 0.5) * 2.0;
    float y2 = y1 + e * 0.11 * swirl * D.y * tooth * tooth + (gnoise(x1 / (e * 0.2), y1 / (e * 0.2), 1.0) - 0.5) * e * 0.12;
    float q = y2 / band;
    float k = floor(q);
    float kind = mod(k, 4.0);
    float4 pic = tap(ctr.x + x1 * 0.75, ctr.y + y2 * 0.75);
    if (pic.a < 0.5) pic = s;
    float3 o = kind < 0.5 ? sat(pic.rgb, 1.3) : (kind < 1.5 ? c1.rgb : (kind < 2.5 ? mix(sat(pic.rgb, 1.2), float3(1.0), 0.4) : c2.rgb));
    float vein = cov(min(q - k, k + 1.0 - q) * band - max(0.45, band * 0.09) * D.z);
    if (D.z > 0.0) o = mix(o, c3.rgb, vein);
    float speck = gnoise(X / max(1.0, e * 0.012), Y / max(1.0, e * 0.012), 2.0);
    return float4(o * (0.93 + 0.14 * speck), s.a);"""),
    )
}
