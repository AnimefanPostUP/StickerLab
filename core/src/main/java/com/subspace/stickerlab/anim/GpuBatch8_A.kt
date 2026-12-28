package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuBatch8.rec
import com.subspace.stickerlab.anim.GpuBatch8.vals
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.data.EffectType

/** The ports of the materials in `ext/Batch8AFx.kt`. */
internal object GpuBatch8_A {
    val RECOLORS: Map<EffectType, Port> = mapOf(
        EffectType.CHAIN_LINK_WEAVE to rec("""
    float2 q0 = b8turn(b8mid(x, y), C.x); float px = q0.x; float py = q0.y;
    float s = A.x; float el = A.y; float ph = A.z; float open = A.w;
    float wr = max(1.2, s * 0.11 * C.y);
    float a = (px + py) / s * 0.7071; float b = (px - py) / s * 0.7071;
    float ka = a + 0.07 * sin(T * b); float kb = b + 0.07 * sin(T * a);
    float da = (fract(ka + 0.5) - 0.5) * s; float db = (fract(kb + 0.5) - 0.5) * s;
    bool onA = abs(da) < wr; bool onB = abs(db) < wr;
    if (onA || onB) {
        bool first = b8mod(floor(a + 0.5) + floor(b + 0.5), 2.0) < 0.5;
        float d = (onA && (!onB || first)) ? da : db;
        float q = d / wr;
        float hr = sqrt(max(0.0, 1.0 - q * q));
        float hl = max(0.0, 1.0 - abs(q + 0.35) * 2.2);
        float band = max(0.0, 1.0 - abs(fract((px + py) / (el * 1.2) - ph) - 0.5) * 7.0);
        return b8fin(c, mix(float3(0.74, 0.78, 0.84), wire.rgb, C.z) * (0.25 + 0.65 * hr) + (hl * 0.35 + band * hr * 0.55), 1.0);
    }
    float sh = min(abs(da), abs(db)) < wr * 2.2 ? 0.6 : 1.0;
    return b8fin(c, c.rgb * ((1.0 - 0.55 * open) * sh), 1.0 - 0.5 * open * open);""", 0.09f, 0.14f, 8f, "open", listOf("wire" to "color"), more = { b8LinkX() }),

        EffectType.CHAINMAIL to rec("""
    float2 q0 = b8turn(b8mid(x, y), C.x); float px = q0.x; float py = q0.y;
    float s = A.x; float el = A.y; float ph = A.z; float tint = A.w;
    float rh = s * 0.46; float rr = s * 0.46; float th = max(1.3, s * 0.14 * C.y);
    bool found = false; float dxh = 0.0; float dyh = 0.0; float qh = 0.0;
    float j0 = floor(py / rh);
    for (int n = -1; n <= 2; n++) {
        float j = j0 + float(n);
        bool odd = b8mod(j, 2.0) > 0.5;
        float off = odd ? 0.5 * s : 0.0;
        float lean = odd ? 0.5 : -0.5;
        float dy = py - j * rh;
        float col = floor((px - off) / s + 0.5);
        for (int m = -1; m <= 1; m++) {
            float dx = px - ((col + float(m)) * s + off);
            float eu = dx * 0.866 + dy * lean; float ev = dy * 0.866 - dx * lean;
            float q = (sqrt(eu * eu + ev * ev * 1.9) - rr) / (th * 0.5);
            if (abs(q) < 1.0 && (!found || dx + dxh > 0.0)) { found = true; dxh = dx; dyh = dy; qh = q; }
        }
    }
    float band = max(0.0, 1.0 - abs(fract((px + py) / (el * 1.3) - ph) - 0.5) * 5.0);
    if (found) {
        float len = max(1e-3, sqrt(dxh * dxh + dyh * dyh));
        float lit = 0.5 - 0.5 * (dxh + dyh) / (len * 1.4142);
        float hr = sqrt(max(0.0, 1.0 - qh * qh));
        float k = 0.5 + 0.6 * lit * hr + 0.2 * hr;
        float add = lit * lit * lit * lit * hr * 0.45 + band * hr * 0.45;
        return b8fin(c, mix(float3(0.62, 0.64, 0.7), c.rgb, tint) * k + add, 1.0);
    }
    return b8fin(c, c.rgb * float3(0.34, 0.34, 0.37) * C.z, 1.0);""", 0.085f, 0.13f, 7f, "tint", more = { b8MailX() }),

        EffectType.CARBON_FIBER to rec("""
    float2 q0 = b8turn(b8mid(x, y), C.x); float px = q0.x; float py = q0.y;
    float s = A.x; float el = A.y; float ph = A.z; float show = A.w;
    float gx = px / s; float gy = py / s;
    float i = floor(gx); float j = floor(gy);
    float k = b8mod(i + j, 4.0);
    bool plain = C.y > 0.5; bool hz = plain ? b8mod(k, 2.0) < 0.5 : k < 1.5;
    float cr = hz ? gy - j : gx - i;
    float run = hz ? gx - i : gy - j;
    float along = plain ? run : (b8mod(k, 2.0) + run) * 0.5;
    float sheen = sin(PI * cr) * (0.45 + 0.55 * sin(PI * along)) * (0.88 + 0.12 * sin(cr * 22.0));
    float g = max(0.0, 1.0 - abs(fract((px * 0.8 + py) / (el * 1.5) - ph) - 0.5) * 2.6);
    float tone = 0.03 + sheen * (hz ? 0.24 : 0.11) + g * g * sheen * (hz ? 0.6 : 0.32);
    float m = 1.0 + show * (lum(c.rgb) * 2.2 - 0.8);
    return b8fin(c, float3(tone, tone, tone * 1.08) * m * mix(float3(1.0), fiber.rgb * 2.4, C.z) + c.rgb * (show * 0.16), 1.0);""", 0.045f, 0.09f, 4f, "show", listOf("fiber" to "color"), more = { b8CarbonX() }),

        EffectType.SILICON_WAFER to rec("""
    float2 q0 = b8turn(b8mid(x, y), C.x); float px = q0.x; float py = q0.y;
    float s = A.x; float el = A.y; float ph = A.z; float rain = A.w;
    float np = C.z; float scribe = C.y <= 0.0 ? 0.0 : max(0.8, s * 0.045 * C.y);
    float gx = px / s; float gy = py / s;
    float i = floor(gx); float j = floor(gy);
    float lx = gx - i; float ly = gy - j;
    if (min(min(lx, 1.0 - lx), min(ly, 1.0 - ly)) * s < scribe) return b8fin(c, float3(0.05, 0.06, 0.09), 1.0);
    float hv = ghash(i * np + floor(lx * np), j * np + floor(ly * np), 3.0);
    float geom = hv < 0.3 ? 0.62 : (hv < 0.68 ? 1.0 : 1.3);
    if (hv > 0.68 && fract(ly * np * 4.0) < 0.45) geom *= 0.65;
    if (min(fract(lx * np), fract(ly * np)) < 0.12) geom *= 0.72;
    float l = lum(c.rgb);
    float hue = fract((px * 0.5 + py) / (el * 1.1) + ghash(i, j, 9.0) * 0.14 + l * 0.35 - ph);
    return b8fin(c, mix(float3(0.34, 0.37, 0.44), hsv2rgb(hue, 0.7, 1.0), rain) * (geom * (0.4 + 0.75 * l)), 1.0);""", 0.14f, 0.24f, 12f, "rainbow", more = { b8WaferX() }),

        EffectType.LED_STRIP_WRAP to rec("""
    float2 q0 = b8turn(b8mid(x, y), C.x); float px = q0.x; float py = q0.y;
    float s = A.x; float ph = A.z; float glow = A.w;
    float gx = px / s; float gy = py / s;
    float i = floor(gx); float j = floor(gy);
    float lx = gx - i - 0.5; float ly = gy - j - 0.5;
    if (abs(ly) > 0.41) return b8fin(c, float3(0.015, 0.015, 0.02), 1.0);
    float at0 = i * 0.09 + j * 0.21;
    if (C.w > 0.5) at0 = i * 0.12;
    if (C.w > 1.5) at0 = j * 0.2;
    if (C.w > 2.5) at0 = 0.0;
    float wave = 0.55 + 0.45 * sin(T * (at0 - ph));
    float hlf = 0.27 * C.y;
    float3 led = clamp(sat(c.rgb, 1.8) * 1.2 + float3(0.08, 0.08, 0.12), 0.0, 1.0) * wave;
    float d = sqrt(lx * lx + ly * ly);
    if (C.z > 0.5 ? d < hlf * 1.1 : (abs(lx) < hlf && abs(ly) < hlf)) return b8fin(c, led + max(0.0, 1.0 - d / (0.22 * C.y)) * 0.6 * wave, 1.0);
    float gl = max(0.0, 1.0 - d / 0.6) * glow * 1.4;
    return b8fin(c, float3(0.075, 0.08, 0.095) + led * gl, 1.0);""", 0.065f, 0.1f, 5f, "glow", more = { b8LedX() }),

        EffectType.PAPER_BAG to rec("""
    float2 q0 = b8turn(b8mid(x, y), C.x); float px = q0.x; float py = q0.y;
    float s = A.x; float el = A.y; float ph = A.z; float prt = A.w;
    float gr = max(1.5, B.y * 0.012);
    float wx = px + (gnoise(px / s, py / s, 3.0) - 0.5) * s * 0.5;
    float wy = py + (gnoise(px / s, py / s, 4.0) - 0.5) * s * 0.5;
    float3 vv = vor(wx, wy, s, 1.0);
    float sh = (vv.z - 0.5) * 0.3 * (1.0 + 0.45 * sin(T * (ph + vv.z))) * C.y;
    sh += (vv.y < 0.05 ? -0.1 : (vv.y < 0.13 ? 0.09 : 0.0)) * C.y;
    float d1 = py - px * 0.28 - el * 0.13;
    float d2 = px + py * 0.2 + el * 0.17;
    sh += (d1 > 0.0 ? 0.16 : -0.16) * exp(-abs(d1) / (el * 0.05)) * C.z;
    sh += (d2 > 0.0 ? -0.13 : 0.13) * exp(-abs(d2) / (el * 0.045)) * C.z;
    sh += (gnoise(px / gr, py / gr, 7.0) - 0.5) * 0.16;
    float m = mix(1.0, 0.22 + 0.95 * lum(c.rgb), prt) * (1.0 + sh);
    return b8fin(c, mix(kraft.rgb, c.rgb, 0.12 * prt) * m, 1.0);""", 0.13f, 0.24f, 8f, "print", listOf("kraft" to "color"), more = { b8BagX() }),

        EffectType.TISSUE_PAPER to rec("""
    float2 q0 = b8mid(x, y); float px = q0.x; float py = q0.y;
    float s = A.x; float ph = A.z; float thin = A.w;
    float3 o = mix(c.rgb, float3(1.0), 0.3);
    float layers = 0.0;
    for (int k = 0; k < 3; k++) {
        float fk = float(k);
        float drift = 0.22 * sin(T * (ph + fk / 3.0));
        float n = gnoise(px / s + fk * 3.7 + drift, py / s + fk * 1.3, 11.0 + fk);
        if (n > C.y) { layers += 1.0; o = mix(o, k == 1 ? middle.rgb : tissue.rgb, 0.24); }
        if (abs(n - C.y) < 0.012) o += 0.14;
    }
    float q = s * 0.55;
    float n1 = gnoise(px / q + 0.22 * sin(T * ph), py / q, 21.0);
    float n2 = gnoise(px / q, py / q + 0.22 * sin(T * (ph + 1.0 / 3.0)), 33.0);
    if (abs(n1 - 0.5) < 0.03) o += 0.22 * C.x;
    if (abs(n2 - 0.5) < 0.025) o -= 0.13 * C.x;
    return b8fin(c, o, 1.0 - thin * (0.62 - 0.18 * layers));""", 0.18f, 0.3f, 10f, "thin", listOf("tissue" to "color", "middle" to "color2"), more = { b8TissueX() }),

        EffectType.ORIGAMI_FOIL to rec("""
    float2 q0 = b8turn(b8mid(x, y), C.x); float px = q0.x; float py = q0.y;
    float s = A.x; float ph = A.z; float shine = A.w;
    float cw = max(0.8, s * 0.035 * C.y);
    float light = T * ph + 0.8;
    float gx = px / s; float gy = py / s;
    bool half0 = C.z > 0.5 && C.z < 1.5; bool pleat = C.z > 1.5; float i = floor(gx); float j = pleat ? 0.0 : floor(gy);
    float lx = gx - i; float ly = gy - j;
    float tri = abs(lx - 0.5) > abs(ly - 0.5) ? (lx < 0.5 ? 2.0 : 0.0) : (ly < 0.5 ? 3.0 : 1.0);
    if (half0) tri = lx > ly ? 0.0 : 2.0;
    if (pleat) tri = lx < 0.5 ? 2.0 : 0.0;
    float ang = tri * T / 4.0 + (ghash(i * 4.0 + tri, j, 5.0) - 0.5) * 1.4;
    float b = 0.5 + 0.5 * cos(ang - light);
    float b2 = b * b; float b4 = b2 * b2;
    float spec = b4 * b4 * 0.65 * shine;
    float wr = (gnoise(px / (s * 0.3), py / (s * 0.3), 8.0) - 0.5) * 0.14;
    float k = mix(0.75, 0.3 + 1.05 * b, 0.4 + 0.6 * shine) + wr;
    float3 o = sat(c.rgb, 1.25) * k + spec + float3(0.08, 0.08, 0.1) * b;
    float dg = min(abs(lx - ly), abs(lx + ly - 1.0)) * 0.7071 * s;
    float eg = min(min(lx, 1.0 - lx), min(ly, 1.0 - ly)) * s;
    if (half0) dg = abs(lx - ly) * 0.7071 * s;
    if (pleat) { dg = abs(lx - 0.5) * s; eg = min(lx, 1.0 - lx) * s; }
    float m = min(dg, eg);
    o += m < cw ? 0.32 : (m < cw * 2.0 ? -0.14 : 0.0);
    return b8fin(c, o, 1.0);""", 0.17f, 0.3f, 10f, "shine", more = { b8FoilX() }),

        EffectType.WALLPAPER_PEEL to rec("""
    float2 q0 = b8mid(x, y); float px = q0.x; float py = q0.y;
    float cw = A.x; float el = A.y; float ph = A.z; float peel = A.w;
    float mo = max(6.0, cw * 0.42 * C.y);
    float top = (bnd.y - bnd.w) * 0.5; float tall = bnd.w - bnd.y;
    float k = floor(px / cw + 0.5);
    float lx = px / cw + 0.5 - k;
    float depth = -el;
    if (ghash(k, 1.0, 0.0) < C.z) {
        depth = tall * peel * (0.2 + 0.75 * ghash(k, 2.0, 0.0)) * (1.0 + 0.13 * sin(T * (ph + ghash(k, 3.0, 0.0))));
        depth += (gnoise(lx * 6.0, k, 4.0) - 0.5) * cw * 0.3;
    }
    float below = py - (top + depth);
    float flap = min(depth * 0.45, cw * 0.6);
    if (depth > 0.0 && below < 0.0) {
        float n = 0.86 + 0.28 * gnoise(px / max(2.0, cw * 0.08), py / max(2.0, cw * 0.08), 5.0);
        float sh = below > -cw * 0.14 ? 0.72 : 1.0;
        return b8fin(c, float3(0.62, 0.56, 0.48) * (n * sh), 1.0);
    }
    if (depth > 0.0 && below < flap && abs(lx - 0.5) < 0.5 - 0.18 * (below / max(1.0, flap))) {
        float q = below / max(1.0, flap);
        return b8fin(c, float3(0.96, 0.92, 0.82) * (0.5 + 0.55 * sin(PI * (0.15 + 0.8 * q))), 1.0);
    }
    float3 o = mix(mix(float3(lum(c.rgb)), c.rgb, 0.6), paper.rgb, 0.42);
    if (C.x < 1.5 && fract(px / mo) < 0.28) o *= float3(0.74, 0.8, 0.74);
    float row = floor(py / mo);
    float fx0 = (fract(px / mo + 0.5 * b8mod(row, 2.0)) - 0.5) * mo;
    float fy0 = (fract(py / mo) - 0.5) * mo;
    float d = sqrt(fx0 * fx0 + fy0 * fy0);
    float petal = mo * 0.3 * (1.0 + 0.4 * cos(5.0 * atan(fy0, fx0)));
    if (C.x > 0.5) { if (C.x > 1.5 && C.x < 2.5 && d < mo * 0.2) o = mix(o, float3(0.6, 0.2, 0.26), 0.85); } else if (d < mo * 0.09) o = mix(o, float3(0.85, 0.68, 0.3), 0.7);
    else if (d < petal) o = mix(o, float3(0.6, 0.2, 0.26), 0.85);
    float sh = 1.0;
    if (depth > 0.0 && below < flap + cw * 0.22) sh = 0.66;
    if (min(lx, 1.0 - lx) * cw < max(0.7, cw * 0.02)) sh *= 0.75;
    return b8fin(c, o * sh, 1.0);""", 0.24f, 0.22f, 10f, "peel", listOf("paper" to "color"), more = { b8WallX() }),

        EffectType.GRAFFITI_WALL to rec("""
    float2 q0 = b8mid(x, y); float px = q0.x; float py = q0.y;
    float gr = A.x; float el = A.y; float ph = A.z; float paint = A.w;
    float bw = bnd.z - bnd.x; float bh = bnd.w - bnd.y;
    float wd = max(1.0, el * 0.017 * C.x);
    float n = gnoise(px / gr, py / gr, 1.0);
    float gray = 0.56 + (n - 0.5) * 0.3 + (gnoise(px / (gr * 9.0), py / (gr * 9.0), 2.0) - 0.5) * 0.24;
    if (gnoise(px / (gr * 2.0), py / (gr * 2.0), 3.0) > 0.76) gray -= 0.18;
    float cover = paint * clamp(gnoise(px / (el * 0.16), py / (el * 0.16), 4.0) * 2.8 - 0.95 + (n - 0.5) * 0.8, 0.0, 1.0);
    float3 o = mix(float3(gray, gray, gray * 1.02), sat(c.rgb, 1.7), cover);
    for (int i = 0; i < 3; i++) {
        if (float(i) >= C.y) break;
        float k = float(i);
        float ax = (ghash(k, 1.0, 0.0) - 0.5) * bw * 0.3;
        float ay = (k - 1.0) * bh * 0.24 + (ghash(k, 2.0, 0.0) - 0.5) * bh * 0.1;
        float hl = bw * (0.3 + 0.14 * ghash(k, 3.0, 0.0));
        float amp = bh * (0.06 + 0.05 * ghash(k, 4.0, 0.0)) * C.w;
        float pha = ghash(k, 5.0, 0.0) * T;
        float qd = ghash(k, 6.0, 0.0) * 1.4 - 0.7;
        float drip = el * (0.16 + 0.14 * sin(T * (ph + k / 3.0))) * C.z;
        float dx = px - ax;
        float q = dx / hl;
        float d = 1e6;
        if (abs(q) < 1.15) {
            float qc = clamp(q, -1.0, 1.0);
            float cy0 = ay + amp * sin(qc * 7.0 + pha) + amp * 0.6 * sin(qc * 13.0 + pha * 2.0) - qc * amp * 0.5;
            float slope = amp / hl * (7.0 * cos(qc * 7.0 + pha) + 7.8 * cos(qc * 13.0 + pha * 2.0) - 0.5);
            d = length(float2(dx - qc * hl, (py - cy0) / sqrt(1.0 + slope * slope)));
        }
        float drx = dx - qd * hl;
        if (abs(drx) < wd * 1.2) {
            float start = ay + amp * sin(qd * 7.0 + pha) + amp * 0.6 * sin(qd * 13.0 + pha * 2.0) - qd * amp * 0.5;
            float along = py - start;
            if (along > 0.0 && along < drip) d = min(d, abs(drx) * 1.9);
            d = min(d, length(float2(drx, along - drip)) * 1.1);
        }
        float3 cc = i == 0 ? t1.rgb : (i == 1 ? t2.rgb : t3.rgb);
        if (d < wd) o = cc;
        else if (d < wd * 1.7) o = float3(0.06, 0.05, 0.08);
        else if (d < wd * 3.6 && gnoise(px / max(1.0, gr * 0.6), py / max(1.0, gr * 0.6), 5.0 + k) > 0.45 + 0.13 * d / wd) o = mix(o, cc, 0.8);
    }
    return b8fin(c, o, 1.0);""", 0.02f, 0.03f, 2f, "paint", listOf("t1" to "color", "t2" to "color2", "t3" to "color3"), more = { b8TagX() }),

        EffectType.CHALK_PAVEMENT to rec("""
    float2 q0 = b8mid(x, y); float px = q0.x; float py = q0.y;
    float s = A.x; float el = A.y; float bright = A.w;
    float boil = floor(A.z * 4.0);
    float gr = max(1.5, B.y * 0.014);
    float joint = max(10.0, el * 0.55 * C.z);
    float grain = gnoise(px / gr, py / gr, 1.0);
    float gray = C.w + (grain - 0.5) * 0.22 + (gnoise(px / (gr * 8.0), py / (gr * 8.0), 2.0) - 0.5) * 0.14;
    float jx = abs(fract(px / joint) - 0.5) * joint; float jy = abs(fract(py / joint) - 0.5) * joint;
    if (min(jx, jy) < max(0.8, joint * 0.014)) gray -= 0.2;
    float l = lum(c.rgb);
    float ang = (l < 0.35 ? 0.785 : (l < 0.62 ? -0.785 : 0.25)) + C.x;
    float wob = (gnoise(px / s + boil * 7.3, py / s, 3.0) - 0.5) * 0.55;
    float q = fract((px * cos(ang) + py * sin(ang)) / s + wob + boil * 0.23);
    float3 o = gray + c.rgb * float3(0.12, 0.12, 0.13);
    if (abs(q - 0.5) < (0.13 + 0.1 * l) * C.y && gnoise(px / gr + boil * 5.1, py / gr, 4.0) > 0.34)
        o = mix(o, sat(c.rgb, 1.6) * 0.72 + 0.36, bright);
    return b8fin(c, o, 1.0);""", 0.05f, 0.09f, 4f, "bright", more = { b8ChalkX() }),
    )

    val PASS: Map<EffectType, Port> = mapOf(
        EffectType.NEON_ACRYLIC to Port("""
    float4 s = here(p);
    float qx = x + 0.5; float qy = y + 0.5;
    float r = A.x; float fl = A.y; float ph = A.z; float k = A.w; float el = B.x;
    float a = s.a;
    float far = ringA(qx, qy, r);
    if (a <= 0.0 && far <= 0.0) return half4(0);
    float near = ringA(qx, qy, r * 0.4);
    float3 tint = glow.rgb;
    float4 o = float4(tint, clamp(max(far, near) * 1.7, 0.0, 1.0) * 0.75 * fl * B.y);
    if (a > 0.0) {
        float edge = clamp((1.0 - far) * 2.1, 0.0, 1.0) * fl;
        float core = clamp((1.0 - near) * 2.4, 0.0, 1.0);
        float body = 0.2 + 0.85 * lum(s.rgb);
        float sheen = max(0.0, 1.0 - abs(fract((qx - (bnd.x + bnd.z) * 0.5 + qy - (bnd.y + bnd.w) * 0.5) / (el * 1.4) - ph) - 0.5) * 8.0) * 0.3;
        float3 inner = mix(tint * body + sheen, tint, edge);
        inner = mix(inner, tube.rgb, core * 0.85);
        o = mix(o, float4(inner, max(B.z + sheen, edge)), a);
    }
    float4 res = mix(s, clamp(o, 0.0, 1.0), clamp(k, 0.0, 1.0));
    return o4(res.rgb, res.a);""", """
uniform float4 glow;
uniform float4 tube;
float ringA(float x, float y, float r) {
    float s = 0.0;
    for (int i = 0; i < 8; i++) { float a = float(i) * 0.7853982; s += content.eval(float2(x + cos(a) * r, y + sin(a) * r)).a; }
    return s / 8.0;
}
""") { g -> vals(g.b8NeonV()); color4("glow", g.col("color")); color4("tube", g.col("core")) },

        EffectType.EMBOSSED_SEAL to Port("""
    float4 s = here(p);
    if (s.a < 0.5 / 255.0) return half4(0);
    float qx = x + 0.5; float qy = y + 0.5;
    float2 l = A.xy; float r = A.z; float k = A.w;
    float diff = height(qx - l.x * r, qy - l.y * r) - height(qx + l.x * r, qy + l.y * r);
    float gr = max(1.3, C.x * 0.01);
    float tooth = (gnoise((qx - (bnd.x + bnd.z) * 0.5) / gr, (qy - (bnd.y + bnd.w) * 0.5) / gr, 2.0) - 0.5) * 0.09;
    float m = diff * 1.15 * B.w + tooth + (height(qx, qy) - 0.4) * 0.08 - 0.04;
    float3 o = mix(s.rgb, clamp(paper.rgb + m, 0.0, 1.0), clamp(k, 0.0, 1.0));
    return o4(o, s.a);""", """
uniform float4 paper;
float tap(float x, float y) { float4 c = smp(x, y); return c.a * (0.3 + 0.7 * (1.0 - lum(c.rgb))); }
float height(float x, float y) {
    float r = A.z; float ring = B.x; float rw = B.y;
    float s = tap(x, y) * 2.0;
    for (int i = 0; i < 8; i++) { float a = float(i) * 0.7853982; s += tap(x + cos(a) * r, y + sin(a) * r); }
    float v = s / 10.0;
    float dx = x - (bnd.x + bnd.z) * 0.5; float dy = y - (bnd.y + bnd.w) * 0.5;
    float d = sqrt(dx * dx + dy * dy);
    v += 0.6 * clamp(1.0 - abs(d - ring) / (rw * 1.3), 0.0, 1.0);
    if (B.z < 0.5) return v;
    float a = turnsOf(dy, dx) * B.z;
    float ax = (fract(a) - 0.5) * ring * 0.87 * T / B.z;
    float ay = d - ring * 0.87;
    v += 0.5 * clamp(1.0 - sqrt(ax * ax + ay * ay) / (rw * 1.1), 0.0, 1.0);
    return v;
}
""") { g ->
            val v = g.b8SealV()
            vals(floatArrayOf(v[0], v[1], v[2], v[3], v[4], v[5], g.i("beads").toFloat(), g.p("depth"), g.ref1))
            color4("paper", g.col("color"))
        },
    )
}
