package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuBatch2.port
import com.subspace.stickerlab.data.EffectType

/** The shaders of `ext/Batch2AFx.kt` (see [GpuBatch2]). */
internal object GpuBatch2a {
    private const val WORDS = """
float wordAt(float w, float x, float y, float mx, float my, float h) {
    float n = w < 0.5 ? 4.0 : (w < 2.5 ? 6.0 : (w < 3.5 ? 2.0 : (w < 6.5 ? 5.0 : (w < 7.5 ? 7.0 : 6.0))));
    float adv = h * 0.8; float x0 = mx - adv * n / 2.0;
    float i = floor((x - x0) / adv);
    if (i < 0.0 || i >= n) return 0.0;
    float g = 0.0;
    if (w < 0.5) g = i < 0.5 ? 25.0 : (i < 1.5 ? 30.0 : (i < 2.5 ? 21.0 : 25.0));
    else if (w < 1.5) g = i < 0.5 ? 32.0 : (i < 1.5 ? 10.0 : (i < 2.5 ? 23.0 : (i < 3.5 ? 29.0 : (i < 4.5 ? 14.0 : 13.0))));
    else if (w < 2.5) g = i < 0.5 ? 27.0 : (i < 1.5 ? 14.0 : (i < 2.5 ? 32.0 : (i < 3.5 ? 10.0 : (i < 4.5 ? 27.0 : 13.0))));
    else if (w < 3.5) g = i < 0.5 ? 24.0 : 20.0;
    else if (w < 4.5) g = i < 0.5 ? 12.0 : (i < 1.5 ? 27.0 : (i < 2.5 ? 18.0 : (i < 3.5 ? 22.0 : 14.0)));
    else if (w < 5.5) g = i < 0.5 ? 28.0 : (i < 1.5 ? 25.0 : (i < 2.5 ? 10.0 : (i < 3.5 ? 12.0 : 14.0)));
    else if (w < 6.5) g = i < 0.5 ? 28.0 : (i < 1.5 ? 17.0 : (i < 2.5 ? 24.0 : (i < 3.5 ? 12.0 : 20.0)));
    else if (w < 7.5) g = i < 0.5 ? 22.0 : (i < 1.5 ? 18.0 : (i < 2.5 ? 28.0 : (i < 3.5 ? 28.0 : (i < 4.5 ? 18.0 : (i < 5.5 ? 23.0 : 16.0)))));
    else if (w < 8.5) g = i < 0.5 ? 15.0 : (i < 1.5 ? 10.0 : (i < 2.5 ? 22.0 : (i < 3.5 ? 24.0 : (i < 4.5 ? 30.0 : 28.0))));
    else g = i < 0.5 ? 32.0 : (i < 1.5 ? 18.0 : (i < 2.5 ? 23.0 : (i < 3.5 ? 23.0 : (i < 4.5 ? 14.0 : 27.0))));
    return glyph(g, x, y, x0 + i * adv + adv * 0.1, my - h / 2.0, h * 0.6, h);
}
"""

    val PORTS = mapOf(
        port(EffectType.SPIRAL_PORTRAIT, """
    if (none(s)) return float4(0.0);
    float gap = A.y; float ph = A.z;
    float dx = X - ctr.x; float dy = Y - ctr.y;
    float r = D.z > 1.5 ? (abs(dx) + abs(dy)) * 0.7071 : (D.z > 0.5 ? max(abs(dx), abs(dy)) : length(float2(dx, dy)));
    float th0 = turnsOf(dy, dx); float th = th0 * D.x;
    float q = r / gap - th + ph;
    float rs = (floor(q) + 0.5 + th - ph) * gap;
    float2 at0 = D.z < 0.5 ? rs * float2(cos(th0 * T), sin(th0 * T)) : float2(dx, dy) * rs / max(0.5, r);
    float4 pic = tap(ctr.x + at0.x, ctr.y + at0.y);
    float dark = pic.a > 0.5 ? clamp((0.5 - lum(pic.rgb)) * 2.0 + 0.45, 0.0, 1.0) : 0.0;
    float wide = gap * (0.1 + 0.82 * dark) * D.y;
    float ln = cov(abs(fract(q) - 0.5) * gap - wide * 0.5);
    return float4(mix(c2.rgb, c1.rgb, ln), s.a);"""),

        port(EffectType.HALFTONE_TRIANGLES, """
    float cell = A.y; float ph = A.z;
    float i = floor((X - ctr.x) / cell); float j = floor((Y - ctr.y) / cell);
    float4 pic = avg(ctr.x + i * cell, ctr.y + j * cell, cell, cell);
    float4 o = none(s) ? float4(0.0) : float4(c2.rgb, s.a);
    if (pic.a < 0.05) return o;
    float dark = 0.3 + 0.7 * (1.0 - lum(pic.rgb));
    float px = X - ctr.x - (i + 0.5) * cell; float py = Y - ctr.y - (j + 0.5) * cell;
    float tn = ph * T / D.x + (mod(i + j, 2.0) > 0.5 ? 3.1415927 : 0.0) - 1.5707964;
    float d = -1e6;
    for (int k = 0; k < 8; k++) {
        if (float(k) > D.x - 0.5) break;
        float a = tn + T * (float(k) + 0.5) / D.x;
        d = max(d, px * cos(a) + py * sin(a));
    }
    float tri = cov(d - cell * 0.46 * dark * pic.a * D.y);
    float3 c = A.w > 0.5 ? mix(mul3(pic.rgb, 0.92), c1.rgb, 0.12) : c1.rgb;
    return over(float4(c, tri), o);"""),

        port(EffectType.TYPO_PORTRAIT, """
    if (none(s)) return float4(0.0);
    float cw = A.y; float ch = cw * 1.45;
    float i = floor((X - ctr.x) / cw); float j = floor((Y - ctr.y) / ch);
    float x0 = ctr.x + i * cw; float y0 = ctr.y + j * ch;
    float4 pic = avg(x0, y0, cw, ch);
    float4 o = float4(c2.rgb, s.a);
    if (pic.a < 0.2) return o;
    float dark = 1.0 - lum(pic.rgb);
    float pick = ghash(i, j, A.z);
    float gl = D.x > 2.5 ? 36.0 + min(8.0, floor(pick * 9.0)) : (D.x > 1.5 ? (pick < 0.5 ? 0.0 : 1.0) : (D.x > 0.5 ? min(9.0, floor(pick * 10.0)) : 10.0 + min(25.0, floor(pick * 26.0))));
    float bw = cw * 0.86 / 3.0; float bh = ch * 0.86 / 5.0;
    float lx = (X - x0 - cw * 0.07) / bw; float ly = (Y - y0 - ch * 0.07) / bh;
    float ci = floor(lx); float ri = floor(ly);
    float hf = bw * (0.24 + 0.52 * sm(0.15, 0.85, dark)) * D.y;
    float ink = 0.0;
    for (int dj = -1; dj <= 1; dj++) for (int di = -1; di <= 1; di++) {
        float a = ci + float(di); float b = ri + float(dj);
        float d = boxd((lx - (a + 0.5)) * bw, (ly - (b + 0.5)) * bh, hf, hf);
        if (cov(d) > ink && bitAt(gl, a, b) > 0.5) ink = cov(d);
    }
    float3 c = A.w > 0.5 ? mul3(pic.rgb, 0.75) : mix(c1.rgb, mul3(pic.rgb, 0.5), 0.2);
    return over(float4(c, ink * (0.6 + 0.4 * sm(0.05, 0.4, dark))), o);"""),

        port(EffectType.EMOJI_MOSAIC, """
    float cell = A.y; float ph = A.z;
    float i = floor((X - ctr.x) / cell); float j = floor((Y - ctr.y) / cell);
    float4 pic = avg(ctr.x + i * cell, ctr.y + j * cell, cell, cell);
    if (pic.a < 0.3) return float4(0.0);
    float3 h = rgb2hsv(pic.rgb);
    float kind = h.z < 0.28 ? 6.0 : (h.y < 0.22 ? 5.0 : ((h.x < 0.04 || h.x > 0.9) ? 0.0 : (h.x < 0.19 ? 1.0 : (h.x < 0.45 ? 2.0 : (h.x < 0.72 ? 3.0 : 4.0)))));
    if (D.x > 0.5) kind = D.x - 1.0;
    float hf = cell * 0.5;
    float a = D.y * sin(T * (ph + (i + j) * 0.13));
    float dx = (X - ctr.x - (i + 0.5) * cell) / hf; float dy = (Y - ctr.y - (j + 0.5) * cell) / hf;
    float2 q = float2(dx * cos(a) + dy * sin(a), -dx * sin(a) + dy * cos(a));
    float px = q.x; float py = q.y;
    float d = 1.0; float3 bs = float3(1.0); float mark = 0.0; float3 mc = float3(0.165, 0.102, 0.078);
    if (kind < 0.5) {
        d = min(min(circ(q, -0.4, -0.25, 0.5), circ(q, 0.4, -0.25, 0.5)), max((abs(px) * 0.7 + py * 0.714) - 0.62, -py - 0.2));
        bs = float3(0.937, 0.2, 0.333); mark = cov(circ(q, -0.45, -0.4, 0.16) * hf); mc = float3(1.0, 0.753, 0.8);
    } else if (kind < 1.5) {
        d = circ(q, 0.0, 0.0, 0.92); bs = float3(1.0, 0.8, 0.133);
        mark = max(cov(min(circ(q, -0.33, -0.25, 0.15), circ(q, 0.33, -0.25, 0.15)) * hf), cov(max(abs(circ(q, 0.0, 0.02, 0.5)) - 0.1, 0.18 - py) * hf));
    } else if (kind < 2.5) {
        d = min(min(circ(q, 0.0, -0.45, 0.43), circ(q, -0.45, 0.15, 0.43)), min(circ(q, 0.45, 0.15, 0.43), max(abs(px) - 0.12, abs(py - 0.5) - 0.45)));
        bs = float3(0.208, 0.698, 0.337); mark = cov(circ(q, 0.0, 0.0, 0.14) * hf); mc = float3(0.722, 0.941, 0.541);
    } else if (kind < 3.5) {
        d = min(circ(q, 0.0, 0.28, 0.62), max(abs(px) * 0.82 - (py + 0.95) * 0.57, py - 0.3));
        bs = float3(0.18, 0.608, 0.941); mark = cov(circ(q, -0.24, 0.3, 0.16) * hf); mc = float3(0.839, 0.945, 1.0);
    } else if (kind < 4.5) {
        d = min(circ(q, 0.0, 0.12, 0.75), max(abs(abs(px) - 0.55) * 1.6 - (py + 0.95) * 0.6, py + 0.2));
        bs = float3(0.608, 0.294, 0.878);
        mark = max(cov(min(circ(q, -0.28, 0.0, 0.15), circ(q, 0.28, 0.0, 0.15)) * hf), cov(max(circ(q, 0.0, 0.22, 0.4), 0.34 - py) * hf));
        mc = float3(1.0, 0.949, 0.478);
    } else if (kind < 5.5) {
        float bt = 0.78 + 0.14 * sin(px * 10.0 + ph * T);
        d = min(circ(q, 0.0, -0.2, 0.66), max(max(abs(px) - 0.66, -py - 0.2), py - bt));
        bs = float3(0.949, 0.957, 1.0);
        mark = max(cov(min(circ(q, -0.23, -0.22, 0.15), circ(q, 0.23, -0.22, 0.15)) * hf), cov(circ(q, 0.0, 0.18, 0.12) * hf));
    } else {
        d = min(circ(q, -0.08, 0.14, 0.7), max(abs(px - 0.36) - 0.18, abs(py + 0.5) - 0.2));
        bs = float3(0.18, 0.188, 0.267);
        mark = max(cov(circ(q, -0.34, -0.1, 0.17) * hf), cov(circ(q, 0.66, -0.75, 0.2 + 0.08 * sin(3.0 * T * ph + i)) * hf));
        mc = float3(1.0, 0.69, 0.227);
    }
    float4 o = float4(mix(bs, pic.rgb, D.z), cov(d * hf));
    if (mark > 0.0) return over(float4(mc, mark), o);
    return o;""", "float circ(float2 q, float ox, float oy, float r) { return length(q - float2(ox, oy)) - r; }"),

        port(EffectType.COLOR_CHIPS, """
    float cw = A.y; float ch = cw * 1.3;
    float i = floor((X - ctr.x) / cw); float j = floor((Y - ctr.y) / ch);
    float4 pic = avg(ctr.x + i * cw, ctr.y + j * ch, cw, ch);
    if (pic.a < 0.3) return float4(0.0);
    float sq = 1.0;
    float f = fract(A.z + ghash(i, j, 3.0));
    if (A.w > 0.5 && f < 0.22) sq = max(0.06, abs(cos(3.1415927 * f / 0.22)));
    float lx = ((X - ctr.x) / cw - i - 0.5) / (D.z > 0.5 ? 1.0 : sq); float ly = ((Y - ctr.y) / ch - j - 0.5) / (D.z > 0.5 ? sq : 1.0);
    if (abs(lx) > 0.43 || abs(ly) > 0.45) {
        return (abs(lx - 0.07) <= 0.43 && abs(ly - 0.05) <= 0.45) ? float4(0.0, 0.0, 0.0, D.y) : float4(0.0);
    }
    float shade = 0.75 + 0.25 * sq;
    if (ly < 0.17 || D.x < 0.5) return solid(pic.rgb * shade);
    float k = 0.97;
    if ((ly > 0.23 && ly < 0.29 && lx > -0.34 && lx < 0.18) || (ly > 0.34 && ly < 0.39 && lx > -0.34 && lx < -0.04)) k = 0.42;
    return solid(float3(k, k, k - 0.02) * shade);"""),

        port(EffectType.COMIC_PANEL_SPLIT, """
    float e = A.x; float gut = A.y; float ph = A.z;
    float pad = e * 0.07;
    float l = bnd.x - pad; float tp = bnd.y - pad; float r = bnd.z + pad; float bt = bnd.w + pad;
    float pw = r - l; float phh = bt - tp;
    float de = least4(X - l, r - X, Y - tp, bt - Y);
    if (de < 0.0) return float4(0.0);
    float lx = (X - l) / pw; float ly = (Y - tp) / phh;
    float l1 = 0.47 + 0.16 * D.x * (lx - 0.5);
    bool top = ly < l1;
    float l2 = top ? 0.58 + 0.2 * D.x * (ly - 0.25) : 0.4 - 0.22 * D.x * (ly - 0.72);
    float dg = min(abs(ly - l1) * phh, abs(lx - l2) * pw);
    if (de < gut || dg < gut) return solid(c1.rgb);
    if (de < gut * 2.0 || dg < gut * 2.0) return solid(c2.rgb);
    float id = (top ? 0.0 : 2.0) + (lx < l2 ? 0.0 : 1.0);
    float px = l + pw * (id < 0.5 ? 0.3 : (id < 1.5 ? 0.75 : (id < 2.5 ? 0.22 : 0.68)));
    float py = tp + phh * (top ? 0.3 : 0.7);
    float z = 1.0 + A.w * (0.12 + 0.45 * (0.5 - 0.5 * cos(T * (ph + id * 0.25))));
    float4 pic = tap(px + (X - px) / z, py + (Y - py) / z);
    float dx = X - px; float dy = Y - py;
    float3 bg = hsv2rgb(ghash(1.0, 2.0, 3.0) + id * 0.27, 0.55, 0.95);
    if (fract(turnsOf(dy, dx) * D.y) < 0.3 && length(float2(dx, dy)) > e * 0.16) bg = mix(bg, float3(1.0), 0.6);
    return over(pic, solid(bg));"""),

        port(EffectType.MANGA_TONE, """
    float e = A.x; float cell = A.y; float ph = A.z; float st = A.w; float lines = B.x;
    float edge = max(1.0, e * 0.018) * D.y;
    float4 o = float4(0.0);
    float dx = X - ctr.x; float dy = Y - ctr.y;
    float r = length(float2(dx, dy));
    if (lines > 0.0 && s.a < 1.0) {
        float a = turnsOf(dy, dx) * D.x;
        float k = floor(a);
        float start = e * (D.z + 0.4 * ghash(k, st, 1.0));
        if (r > start && ghash(k, st, 2.0) < lines) {
            float wide = min(0.42, (r - start) / e * 0.6);
            if (abs(a - k - 0.5) < wide) o = float4(0.05, 0.05, 0.07, 1.0);
        }
    }
    if (none(s)) return o;
    float lv = lum(s.rgb);
    float rx = (dx + dy) * 0.70710677; float ry = (dy - dx) * 0.70710677;
    float dd = length(float2(fract(rx / cell) - 0.5, fract(ry / cell) - 0.5)) * cell;
    float ink = 1.0;
    if (lv > 0.74) ink = 0.0;
    else if (lv > 0.55) ink = cov(dd - cell * 0.25);
    else if (lv > 0.38) ink = cov(dd - cell * 0.43);
    else if (lv > 0.18) ink = cov((abs(fract((dx + dy) / (cell * 1.6) - ph * 3.0) - 0.5) - 0.26) * cell * 1.1);
    if (tap(X - edge, Y).a < 0.5 || tap(X + edge, Y).a < 0.5 || tap(X, Y - edge).a < 0.5 || tap(X, Y + edge).a < 0.5) ink = 1.0;
    return over(float4(float3(0.98 - 0.93 * ink), s.a), o);"""),

        port(EffectType.PULP_COVER, """
    float e = A.x; float cell = A.y; float off = A.z;
    float l = bnd.x - e * 0.1; float tp = bnd.y - e * 0.26; float r = bnd.z + e * 0.1; float bt = bnd.w + e * 0.13;
    if (least4(X - l, r - X, Y - tp, bt - Y) < 0.0) return float4(0.0);
    float grain = gnoise(X / (e * 0.012), Y / (e * 0.012), 1.0);
    float fox = gnoise((X - ctr.x) / (e * 0.13), (Y - ctr.y) / (e * 0.13), 2.0);
    float3 c = c1.rgb * (0.9 + 0.14 * grain);
    if (fox > 0.62) c -= (fox - 0.62) * 1.2 * float3(0.25, 0.45, 0.5);
    float dx = X - ctr.x; float dy = Y - ctr.y;
    float dd = length(float2(fract((dx + dy) * 0.70710677 / cell) - 0.5, fract((dy - dx) * 0.70710677 / cell) - 0.5));
    if (Y < tp + e * 0.2) {
        if (wordAt(D.x < 0.5 ? 0.0 : D.x + 3.0, X, Y, (l + r) * 0.5, tp + e * 0.1, e * 0.15) > 0.5) return solid(c);
        return solid(c2.rgb * (0.85 + 0.2 * grain));
    }
    float4 pr = tap(X + off, Y); float4 pg = tap(X, Y); float4 pb = tap(X - off, Y + off * 0.5);
    if (pr.a + pg.a + pb.a < 0.05) {
        float k = sm(tp, bt, Y);
        if (dd < 0.55 * k) c *= float3(0.95, 0.55, 0.42);
    } else {
        c.r *= 0.08 + 0.92 * inkOf(pr.r, pr.a, dd); c.g *= 0.08 + 0.92 * inkOf(pg.g, pg.a, dd); c.b *= 0.1 + 0.9 * inkOf(pb.b, pb.a, dd);
    }
    float pd = length(float2(X - (r - e * 0.14), Y - (bt - e * 0.14))) - e * 0.11;
    if (D.y > 0.5 && pd < 0.0) {
        float num = max(glyph(1.0, X, Y, r - e * 0.21, bt - e * 0.2, e * 0.065, e * 0.12), glyph(0.0, X, Y, r - e * 0.13, bt - e * 0.2, e * 0.065, e * 0.12));
        c = (num > 0.5 || pd > -e * 0.012) ? float3(0.1, 0.07, 0.06) : float3(1.0, 0.86, 0.2);
    }
    return solid(c);""", WORDS + """
float inkOf(float ch, float a, float dd) {
    float q = floor(clamp((ch - 0.5) * 1.35 + 0.5, 0.0, 1.0) * 2.0 + 0.5) / 2.0;
    float q2 = (q > 0.25 && q < 0.75) ? (dd < 0.42 ? 0.25 : 0.95) : q;
    return 1.0 - a + a * q2;
}"""),

        port(EffectType.NEWSPAPER_DOTS, """
    if (none(s)) return float4(0.0);
    float cell = A.y; float ph = A.z; float spread = C.x;
    float dx = X - ctr.x; float dy = Y - ctr.y;
    float rx = (dx + dy) * 0.70710677; float ry = (dy - dx) * 0.70710677;
    float wx = rx + (gnoise(rx / (cell * 0.45), ry / (cell * 0.45), 4.0) - 0.5) * cell * 0.7 * spread;
    float wy = ry + (gnoise(rx / (cell * 0.45), ry / (cell * 0.45), 5.0) - 0.5) * cell * 0.7 * spread;
    float i = floor(wx / cell); float j = floor(wy / cell);
    float mx = (i + 0.5) * cell; float my = (j + 0.5) * cell;
    float4 pic = tap(ctr.x + (mx - my) * 0.70710677, ctr.y + (mx + my) * 0.70710677);
    float dark = pic.a > 0.3 ? clamp((0.5 - lum(pic.rgb)) * 1.5 + 0.4, 0.0, 1.0) : 0.05;
    float r1 = cell * 0.66 * D.x * sqrt(dark) * (1.0 + 0.14 * spread * sin(T * (ph + ghash(i, j, 6.0))));
    float ink = cov(D.y > 1.5 ? max(abs(wx - mx), abs(wy - my)) - r1 * 0.85 : (D.y > 0.5 ? abs(wy - my) - r1 * 0.75 : length(float2(wx - mx, wy - my)) - r1));
    float g0 = 0.79 + (gnoise(X / (cell * 0.3), Y / (cell * 0.3), 7.0) - 0.5) * 0.16;
    float k = mix(g0, 0.1, ink);
    return float4(float3(k, k, k * 0.95) * c1.rgb, s.a);"""),

        port(EffectType.RETRO_AD, """
    float e = A.x; float d = A.y; float off = A.z; float ph = A.w;
    float4 o = float4(0.0);
    if (C.x > 0.5) {
        float f = fract(turnsOf(Y - ctr.y, X - ctr.x) * D.x + ph * 2.0 + D.y * length(float2(X, Y) - ctr) / e);
        o = solid(f < 0.5 ? c1.rgb : mix(c1.rgb, float3(1.0), 0.45));
    }
    if (s.a > 0.0) {
        float3 h = rgb2hsv(s.rgb);
        float3 pc = float3(0.161, 0.588, 0.62);
        if (h.z < 0.28) pc = float3(0.122, 0.165, 0.29);
        else if (h.y < 0.22) pc = float3(0.98, 0.929, 0.816);
        else if (h.x < 0.05 || h.x > 0.85) pc = float3(0.91, 0.365, 0.306);
        else if (h.x < 0.2) pc = float3(0.949, 0.714, 0.196);
        else if (h.x < 0.48) pc = float3(0.482, 0.627, 0.357);
        o = over(float4(mix(pc, s.rgb, D.z), s.a), o);
    }
    float ex = X + off; float ey = Y + off * 0.6;
    float g = abs(ldAd(ex + d, ey) - ldAd(ex - d, ey)) + abs(ldAd(ex, ey + d) - ldAd(ex, ey - d));
    if (g > 0.3) o = over(float4(c2.rgb, sm(0.3, 0.5, g)), o);
    return o;""", "float ldAd(float x, float y) { float4 q = tap(x, y); return lum(q.rgb) * q.a + (q.a > 0.5 ? 0.35 : 0.0); }"),

        port(EffectType.WANTED_PRINT, """
    float e = A.x; float light = A.y; float tear = C.x * e * 0.07;
    float l = bnd.x - e * 0.13; float tp = bnd.y - e * 0.27; float r = bnd.z + e * 0.13; float bt = bnd.w + e * 0.27;
    float nx = (X - ctr.x) / (e * 0.05); float ny = (Y - ctr.y) / (e * 0.05);
    float de = least4(X - l, r - X, Y - tp, bt - Y) - tear * (gnoise(nx, ny, 3.0) * 1.4 + gnoise(nx * 3.0, ny * 3.0, 4.0) * 0.6 - 0.55);
    if (de < 0.0) return float4(0.0);
    float grain = pfbm(X / (e * 0.025), Y / (e * 0.025), 5.0);
    float k = (0.82 + 0.36 * grain) * light * (0.55 + 0.45 * sm(0.0, e * 0.09 * D.y, de));
    float3 c = c1.rgb;
    float4 pic = tap(X, Y);
    if (pic.a > 0.0) {
        float q = clamp((lum(pic.rgb) - 0.5) * 1.4 + 0.52, 0.0, 1.0);
        float3 dk = float3(0.2, 0.11, 0.06);
        c = mix(c, dk + (c - dk) * q, pic.a);
    }
    float mx = (l + r) * 0.5;
    float ink = max(wordAt(D.x < 0.5 ? 1.0 : D.x + 6.0, X, Y, mx, tp + e * 0.14, e * 0.17), wordAt(2.0, X, Y, mx, bt - e * 0.13, e * 0.13));
    float rule = min(abs(Y - (bnd.y - e * 0.025)), abs(Y - (bnd.w + e * 0.025)));
    if (rule < max(0.7, e * 0.008) && X > bnd.x && X < bnd.z) ink = 1.0;
    for (int side = 0; side < 2; side++) {
        float ax = X - (side == 0 ? l + e * 0.11 : r - e * 0.11);
        if (length(float2(ax, Y - (tp + e * 0.06))) < max(1.2, e * 0.022)) ink = 1.0;
    }
    if (ink > 0.5 && gnoise(X / (e * 0.012), Y / (e * 0.012), 6.0) > 0.2) c = float3(0.2, 0.1, 0.06);
    return solid(c * max(0.0, k));""", WORDS),

        port(EffectType.PASSPORT_PHOTO, """
    float e = A.x; float flash = A.y; float sr = A.z;
    float sx = D.x > 0.5 && D.x < 2.5 ? bnd.x + e * 0.04 : bnd.z - e * 0.04; float sy = D.x > 1.5 && D.x < 3.5 ? bnd.y + e * 0.06 : bnd.w - e * 0.06;
    float dx = X - ctr.x; float dy = Y - ctr.y;
    float vig = 1.08 - 0.3 * sm(0.0, e * 1.4, length(float2(dx, dy))) + 0.35 * flash;
    float3 c = c1.rgb * vig;
    if (s.a > 0.0) {
        float lv = lum(s.rgb);
        float3 f = (s.rgb * 0.82 + lv * 0.18) * 0.82 + float3(0.17, 0.17, 0.19) + 0.4 * flash;
        c = mix(c, f, s.a);
    }
    float fr0 = abs(boxd(X - (bnd.x + bnd.z) * 0.5, Y - (bnd.y + bnd.w) * 0.5, (bnd.z - bnd.x) * 0.5 + e * 0.09, (bnd.w - bnd.y) * 0.5 + e * 0.09)) - max(1.0, e * 0.022) * D.y;
    c = mix(c, float3(0.99, 0.99, 0.97), cov(fr0));
    float qx = X - sx; float qy = Y - sy;
    float d = length(float2(qx, qy));
    if (d < sr * 1.05) {
        float rx = qx * D.z - qy * D.w; float ry = qx * D.w + qy * D.z;
        float ink = max(cov(abs(d - sr * 0.93) - sr * 0.08), cov(abs(d - sr * 0.66) - sr * 0.04));
        ink = max(ink, wordAt(3.0, rx, ry, 0.0, 0.0, sr * 0.6));
        if (d > sr * 0.7 && d < sr * 0.83 && fract(turnsOf(qy, qx) * 18.0) < 0.5) ink = 1.0;
        ink *= 0.55 + 0.45 * sm(0.2, 0.55, gnoise(X / (e * 0.02), Y / (e * 0.02), 3.0));
        c = mix(c, c2.rgb, ink);
    }
    return solid(c);""", WORDS),

        port(EffectType.MUGSHOT_LINES, """
    float e = A.x; float gap = A.y; float sway = A.z; float num = A.w;
    float up = bnd.w - Y;
    float k = floor(up / gap + 0.5);
    bool major = mod(k, 5.0) < 0.5;
    float spot = 1.12 - 0.45 * sm(e * 0.2, e * 1.3, length(float2(X - ctr.x, Y - ctr.y)));
    float3 c = c1.rgb * spot;
    float ln = cov(abs(up - k * gap) - max(0.55, e * (major ? 0.011 : 0.004)));
    c *= 1.0 - 0.75 * D.y * ln;
    if (mod(k, 2.0) < 0.5 && e * 0.13 >= 6.0) {
        float label = floor(mod(k / 2.0 + 2.0, 10.0));
        float h0 = min(gap * 1.3, e * 0.13);
        float top = bnd.w - k * gap - h0 * 0.5;
        for (int side = 0; side < 2; side++) {
            float x0 = side == 0 ? bnd.x - h0 * 1.5 : bnd.z + h0 * 0.2;
            if (boxd(X - x0 - h0 * 0.625, Y - top - h0 * 0.5, h0 * 0.75, h0 * 0.6) < 0.0) c = c1.rgb * spot;
            if (max(glyph(label, X, Y, x0, top, h0 * 0.55, h0), glyph(0.0, X, Y, x0 + h0 * 0.7, top, h0 * 0.55, h0)) > 0.5) c *= 0.2;
        }
    }
    if (s.a > 0.0) c = mix(c, clamp((s.rgb - 0.5) * 1.15 + 0.54, 0.0, 1.0), s.a);
    float bx = X - (bnd.x + bnd.z) * 0.5 - sway; float by = Y - (bnd.w - e * 0.08);
    float bd = boxd(bx, by, e * 0.34, e * 0.12);
    if (D.x > 0.5 && bd < 0.0) {
        float q = 0.1;
        if (bd > -max(1.0, e * 0.018)) q = 0.9;
        for (int n = 0; n < 4; n++) {
            float dg = mod(floor(num / (n == 0 ? 1000.0 : (n == 1 ? 100.0 : (n == 2 ? 10.0 : 1.0)))), 10.0);
            if (glyph(dg, bx, by, -e * 0.27 + float(n) * e * 0.14, -e * 0.08, e * 0.1, e * 0.16) > 0.5) q = 0.97;
        }
        c = float3(q);
    }
    return solid(c);"""),

        port(EffectType.SUN_PRINT, """
    float e = A.x; float ph = A.y; float leaves = A.z;
    float brush = pfbm((X - ctr.x) / (e * 0.3), (Y - ctr.y) / (e * 0.3), 1.0);
    float speck = gnoise(X / (e * 0.015), Y / (e * 0.015), 2.0);
    float3 c = c1.rgb * (0.75 + 0.45 * brush + (speck - 0.5) * 0.16);
    float jx = (gnoise(X / (e * 0.022), Y / (e * 0.022), 3.0) - 0.5) * e * 0.03;
    float jy = (gnoise(X / (e * 0.022), Y / (e * 0.022), 4.0) - 0.5) * e * 0.03;
    float4 pic = tap(X + jx, Y + jy);
    float white = pic.a * (0.97 - 0.4 * (1.0 - lum(pic.rgb)) * (1.0 - lum(pic.rgb)));
    if (leaves > 0.0) {
        float leaf = 0.0;
        float len = e * 0.55 * (0.5 + 0.5 * leaves) * D.y;
        for (int n = 0; n < 12; n++) {
            if (float(n) > D.x - 0.5) break;
            float a = T * (float(n) / D.x + 0.08);
            float fx0 = (bnd.x + bnd.z) * 0.5 + cos(a) * (bnd.z - bnd.x) * 0.54;
            float fy0 = (bnd.y + bnd.w) * 0.5 + sin(a) * (bnd.w - bnd.y) * 0.54;
            float d = a + 1.75 + D.z * sin(T * (ph + float(n) * 0.37));
            float ux = cos(d); float uy = sin(d);
            float rx = X - fx0; float ry = Y - fy0;
            float al0 = (rx * ux + ry * uy) / len;
            if (al0 < -0.02 || al0 > 1.15) continue;
            float off = abs(ry * ux - rx * uy + len * 0.16 * al0 * al0);
            if (al0 <= 1.0) leaf = max(leaf, cov(off - max(0.55, len * 0.016 * (1.0 - al0))));
            float q = al0 - off / len * 0.55;
            if (q > 0.04 && q < 1.0) {
                float wave = abs(sin(q * 8.0 * 3.1415927));
                leaf = max(leaf, cov(off - len * 0.2 * (1.0 - q * 0.75) * sqrt(wave)));
            }
        }
        white = max(white, leaf * 0.9);
    }
    return solid(mix(c, float3(0.93, 0.96, 0.98), white));"""),

        port(EffectType.XRAY_FILM, """
    if (none(s)) return float4(0.0);
    float ph = A.y; float st = A.z; float d = A.w; float glow = C.x;
    float from = D.z > 0.5 ? bnd.x : bnd.y; float far = D.z > 0.5 ? bnd.z - bnd.x : bnd.w - bnd.y;
    float scan = from - far * 0.2 + ph * far * 1.4;
    float band = max(2.0, far * 0.07);
    float dense = 1.0 - lum(s.rgb);
    float edge = clamp((abs(ldX(X + d, Y) - ldX(X - d, Y)) + abs(ldX(X, Y + d) - ldX(X, Y - d))) * D.x, 0.0, 1.0);
    float nb = 0.0;
    for (int k = 0; k < 8; k++) {
        float a = T * float(k) / 8.0;
        nb += tap(X + cos(a) * d * 6.0, Y + sin(a) * d * 6.0).a;
    }
    float rim = clamp(1.0 - nb / 8.0, 0.0, 1.0) * 1.6;
    float bone = clamp(edge + rim * glow + max(0.0, dense - 0.6) * 1.6, 0.0, 1.0);
    float3 c = mix(c1.rgb * (0.14 + 0.55 * dense), float3(0.92, 0.97, 1.0), bone);
    float lit = max(0.0, 1.0 - abs((D.z > 0.5 ? X : Y) - scan) / band) * 0.28;
    float cs = max(1.0, d * 0.6);
    float grain = (ghash(floor(X / cs), floor(Y / cs), st) - 0.5) * D.y;
    if (D.w > 0.5) c = 1.0 - c;
    return float4(clamp(c + lit + grain, 0.0, 1.0), s.a * clamp(0.72 + 0.28 * bone, 0.0, 1.0));""",
            "float ldX(float x, float y) { float4 q = tap(x, y); return (1.2 - lum(q.rgb)) * q.a; }"),

        port(EffectType.BAYER_DITHER_WAVE, """
    float e = A.x; float px = A.y; float ph = A.z; float wave = A.w;
    float i = floor((X - ctr.x) / px); float j = floor((Y - ctr.y) / px);
    float mx = ctr.x + (i + 0.5) * px; float my = ctr.y + (j + 0.5) * px;
    float4 pic = tap(mx, my);
    if (pic.a < 0.5) return float4(0.0);
    float a0 = mod(2.0 * mod(i, 2.0) + 3.0 * mod(j, 2.0), 4.0);
    float a1 = mod(2.0 * mod(floor(i / 2.0), 2.0) + 3.0 * mod(floor(j / 2.0), 2.0), 4.0);
    float thr = (4.0 * a0 + a1 + 0.5) / 16.0;
    float lv = lum(pic.rgb) + wave * 0.42 * sin(T * (((mx - ctr.x) + (my - ctr.y) * 0.6) / (e * 0.55 * D.y) - ph));
    float q = clamp(floor(lv * (D.x - 1.0) + thr), 0.0, D.x - 1.0);
    return mix(c1, c2, q / (D.x - 1.0));"""),

        port(EffectType.BLUE_NOISE_STIPPLE, """
    if (none(s)) return float4(0.0);
    float cell = A.y; float st = A.z;
    float i = floor((X - ctr.x) / cell); float j = floor((Y - ctr.y) / cell);
    float dt = 0.0; float3 best = float3(0.0);
    for (int dj = -1; dj <= 1; dj++) for (int di = -1; di <= 1; di++) {
        float ci = i + float(di); float cj = j + float(dj);
        float mx = ctr.x + (ci + 0.5) * cell; float my = ctr.y + (cj + 0.5) * cell;
        float4 pic = tap(mx, my);
        if (pic.a < 0.5) continue;
        float n0 = fract(52.982918 * fract(0.06711056 * ci + 0.00583715 * cj) + st * 0.381966);
        if (n0 >= clamp((1.0 - lum(pic.rgb)) * 1.05 * D.z + 0.06, 0.0, 1.0)) continue;
        float ax = abs(X - mx); float ay = abs(Y - my);
        float e0 = length(float2(ax, ay)) - cell * 0.68 * D.x;
        if (D.y > 2.5) e0 = max(min(ax, ay) - cell * 0.18 * D.x, max(ax, ay) - cell * 0.75 * D.x);
        else if (D.y > 1.5) e0 = abs(length(float2(ax, ay)) - cell * 0.6 * D.x) - cell * 0.16;
        else if (D.y > 0.5) e0 = max(ax, ay) - cell * 0.6 * D.x;
        float d = cov(e0);
        if (d > dt) { dt = d; best = pic.rgb; }
    }
    float4 o = float4(c2.rgb, s.a);
    if (dt > 0.0) o = over(float4(A.w > 0.5 ? mul3(best, 0.72) : c1.rgb, dt * s.a), o);
    return o;"""),

        port(EffectType.ONE_BIT_SHADED, """
    float e = A.x; float px = A.y; float light = A.w;
    float i = floor((X - ctr.x) / px); float j = floor((Y - ctr.y) / px);
    float mx = ctr.x + (i + 0.5) * px; float my = ctr.y + (j + 0.5) * px;
    float4 pic = tap(mx, my);
    if (pic.a < 0.5) return float4(0.0);
    if (D.y > 0.5 && (tap(mx - px, my).a < 0.5 || tap(mx + px, my).a < 0.5 || tap(mx, my - px).a < 0.5 || tap(mx, my + px).a < 0.5)) return c1;
    float lv = lum(pic.rgb) + D.z + light * 0.75 * ((mx - ctr.x) * cos(A.z) + (my - ctr.y) * sin(A.z)) / e;
    float m4i = mod(i, 4.0); float m4j = mod(j, 4.0);
    bool black = true;
    if (D.x > 0.5) black = (D.x < 1.5 ? (mod(i + j, 5.0) + 0.5) / 5.0 : (D.x < 2.5 ? ghash(i, j, 5.0) : 0.5)) >= lv;
    else if (lv > 0.8) black = false;
    else if (lv > 0.62) black = (m4i < 0.5 && m4j < 0.5) || (abs(m4i - 2.0) < 0.5 && abs(m4j - 2.0) < 0.5);
    else if (lv > 0.45) black = mod(i + j, 4.0) < 0.5;
    else if (lv > 0.28) black = mod(i + j, 2.0) < 0.5;
    else if (lv > 0.12) black = !(mod(i, 2.0) < 0.5 && mod(j, 2.0) < 0.5);
    return black ? c1 : c2;"""),

        port(EffectType.TWO_BIT_GRAY, """
    float cell = A.y; float ph = A.z;
    float i = floor((X - ctr.x) / cell); float j = floor((Y - ctr.y) / cell);
    float4 pic = avg(ctr.x + i * cell, ctr.y + j * cell, cell, cell);
    if (pic.a < 0.5) return float4(0.0);
    float lv = lum(pic.rgb) + D.z * sin(T * (ph - (i + j) * 0.09));
    float q = floor(clamp(lv, 0.0, 1.0) * (D.x - 0.001));
    float3 c = mix(c1.rgb, c2.rgb, q / (D.x - 1.0));
    if (cell >= 4.0 && ((X - ctr.x) - i * cell < 1.0 || (Y - ctr.y) - j * cell < 1.0)) c *= D.y;
    if (D.w > 0.5) return float4(c, cov(length(float2(X - ctr.x - (i + 0.5) * cell, Y - ctr.y - (j + 0.5) * cell)) - cell * 0.47));
    return solid(c);"""),

        port(EffectType.ATARI_RASTER_BARS, """
    float e = A.x; float cell = A.y; float ph = A.z;
    float i = floor((X - ctr.x) / cell); float j = floor((Y - ctr.y) / cell);
    float4 pic = avg(ctr.x + i * cell, ctr.y + j * cell, cell, cell);
    if (pic.a >= 0.5) return solid(floor(clamp(pic.rgb, 0.0, 1.0) * 3.0 + 0.5) / 3.0);
    float ln = max(1.0, cell * 0.5);
    float ly = (floor((Y - ctr.y) / ln) + 0.5) * ln + ctr.y;
    float f = fract((ly - ctr.y) / (e * 0.22) - ph * 2.0);
    float3 o = mix(c1.rgb, float3(1.0), f < 0.5 ? 0.07 : 0.0);
    for (int k = 0; k < 9; k++) {
        if (float(k) > D.x - 0.5) break;
        float d = abs(ly - (ctr.y + e * D.w * sin(T * (ph + float(k) * D.y)))) / (e * 0.075 * D.z);
        if (d < 1.0) {
            float gl = 1.0 - d;
            float3 bar = hsv2rgb(float(k) * 0.19 + 0.02, 0.95, 1.0);
            o = mix(mul3(bar, 0.25 + 0.75 * gl), float3(1.0), clamp(max(0.0, gl - 0.7) * 2.6, 0.0, 1.0));
        }
    }
    return solid(o);"""),
    )
}
