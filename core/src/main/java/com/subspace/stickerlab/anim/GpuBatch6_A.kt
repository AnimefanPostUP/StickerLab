package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuBatch1.port
import com.subspace.stickerlab.anim.GpuBatch6.OUT
import com.subspace.stickerlab.anim.GpuBatch6.RIM
import com.subspace.stickerlab.anim.GpuBatch6.mat
import com.subspace.stickerlab.anim.GpuBatch6.turned
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType
import kotlin.math.max

/** The ports of `ext/Batch6AFx.kt`; A, B, C hold the values of each effect's k6... function. */
internal object GpuBatch6_A {
    val RECOLORS: Map<EffectType, Port> = mapOf(
        EffectType.STAINED_TINT to port("""
    float3 o = c.rgb;
    for (int j = 0; j < 2; j++) {
        float fj = float(j);
        float sc = A.x * (j == 0 ? 1.0 : 0.7); float s = fj * 37.0;
        float q = x / sc + fj * 3.7; float r = y / sc + fj * 1.9;
        float f = fbm6(q + A.z, r + A.w, s) + 0.12 * (gnoise(q * 9.0, r * 9.0, s + 5.0) - 0.5);
        float th = 0.74 - A.y * 0.34;
        float inside = smoothstep(th - B.x, th + B.x, f);
        if (inside <= 0.0) continue;
        float rim = (1.0 - smoothstep(0.0, 0.07, f - th)) * B.y;
        float dens = cl6((0.55 + 0.45 * rim) * inside * amt);
        float3 tint = j == 0 ? c_color.rgb : c_color2.rgb;
        float dk = 1.0 - 0.22 * rim;
        o = clamp(mix(o, o * tint * 0.55 + tint * 0.45 * dk, dens), 0.0, 1.0);
    }
    return float4(o, c.a);""", listOf("color", "color2"), OUT) { k6Stain() },

        EffectType.SATIN to mat("""
    float a = (x * B.x + y * B.y) / A.x; float b = (y * B.x - x * B.y) / A.x;
    float ph = A.z;
    float bend = (0.22 * sin(T * (a * 0.55 + ph)) + 0.11 * sin(T * (a * 1.3 - ph + 0.3))) * A.w;
    float f = T * (b + bend - ph);
    float s = 0.5 + 0.5 * sin(f);
    float s2 = 0.5 + 0.5 * sin(f * 2.0 + 1.3 + a * 2.0);
    float shine = s * s * s * s * s * s;
    return out6(c, c_color.rgb, A.y, 0.6 + 0.45 * s + 0.1 * s2, (shine * 0.5 + s2 * s2 * s2 * s2 * 0.08) * B.z, 1.0);""",
            listOf("color")) { k6Satin() },

        EffectType.CORDUROY to mat("""
    float dy = (y + 0.5 - B.x) / B.y;
    float px = x + 0.5 + sin(dy * 1.4) * A.x * 0.5 * C.y;
    float q = fract(px / A.x) * 2.0 - 1.0;
    float wale = sqrt(max(0.0, 1.0 - (q * q) / C.x));
    float fuzz = gnoise(px / A.w * 2.0, y / A.w, 3.0) - 0.5;
    float d = fract((x + 0.5 - B.z + (y + 0.5 - B.x) * 0.5) / (B.w * 3.0) - A.z);
    float sheen = cl6(1.0 - abs(d - 0.5) * 4.0);
    float k = 0.25 + 0.85 * wale - 0.22 * q * wale + fuzz * 0.35 * wale;
    return out6(c, c_color.rgb, A.y, k, sheen * wale * 0.16, 1.0);""", listOf("color")) { k6Cord() }.turned(),

        EffectType.BURLAP to mat("""
    float px = x + 0.5; float py = y + 0.5; float th = A.x;
    float gx = px / th + (gnoise(px / (th * 5.0), py / (th * 2.0), 1.0) - 0.5) * 0.9;
    float gy = py / th + (gnoise(px / (th * 2.0), py / (th * 5.0), 2.0) - 0.5) * 0.9;
    float ix = floor(gx); float iy = floor(gy);
    gx -= ix; gy -= iy;
    float wx = 0.30 + 0.18 * ghash(ix, 0.0, 3.0); float wy = 0.30 + 0.18 * ghash(0.0, iy, 4.0);
    float ax = abs(gx - 0.5); float ay = abs(gy - 0.5);
    bool inX = ax < wx; bool inY = ay < wy;
    bool overX = mod(ix + iy, 2.0) < 0.5;
    bool onX = inX && (overX || !inY);
    float k = 0.35; float al = 1.0;
    if (inX || inY) {
        float across = onX ? ax / wx : ay / wy;
        float along = onX ? gy : gx;
        float fib = gnoise(onX ? px / th * 6.0 : px / th * 1.2, onX ? py / th * 1.2 : py / th * 6.0, 5.0);
        k = (1.08 - 0.4 * across * across) * (0.82 + 0.36 * fib);
        if (inX && inY) k *= 0.8 + 0.28 * sin(PI * along);
    } else {
        al = 1.0 - A.w;
    }
    float big = th * 7.0;
    float bx = floor(px / big); float by = floor(py / big);
    if (ghash(bx, by, 6.0) < B.x) {
        float ang = ghash(bx, by, 7.0) * PI + A.z;
        float dx = px - (bx + 0.5) * big; float dy = py - (by + 0.5) * big;
        float along = dx * cos(ang) + dy * sin(ang);
        float off = dy * cos(ang) - dx * sin(ang) - sin(along / big * 5.0) * big * 0.07;
        if (abs(along) < big * 0.45 && abs(off) < max(0.8, th * 0.17)) { k = 1.35; al = 1.0; }
    }
    return out6(c, c_color.rgb, A.y, k, 0.0, al);""", listOf("color")) { k6Burlap() }.turned(),

        EffectType.CROCHET to mat("""
    float px = x + 0.5; float py = y + 0.5;
    float sw = A.x; float rh = sw * 0.78;
    float j0 = floor(py / rh);
    float best = 0.0; float tone = 0.0; float row = j0;
    for (int n = -1; n <= 1; n++) {
        float j = j0 + float(n);
        float off = mod(j, 2.0) < 0.5 ? 0.0 : 0.5;
        float i = floor(px / sw - off);
        float lx = px / sw - off - i - 0.5;
        float ly = (py - (j + 0.5) * rh) / sw;
        for (int s = 0; s < 2; s++) {
            float sg = s == 0 ? -1.0 : 1.0;
            float qx = lx - sg * 0.2;
            float rx = qx * 0.82 + ly * sg * 0.57;
            float ry = ly * 0.82 - qx * sg * 0.57;
            float e = sqrt(rx * rx / (0.2 * 0.2) + ry * ry / (0.43 * 0.43));
            float band = 1.0 - abs(e - 0.68) / 0.42;
            if (band > 0.0) {
                float hgt = sqrt(band) * (1.0 + 0.04 * float(s) - 0.25 * ry);
                if (hgt > best) { best = hgt; row = j; tone = ghash(i, j, 3.0) - 0.5 + 0.25 * sin(atan(ry, rx) * 5.0 + e * 9.0); }
            }
        }
    }
    float d = fract(((px - B.x) + (py - B.y)) / (B.z * 3.0) - A.z);
    float sheen = cl6(1.0 - abs(d - 0.5) * 4.0);
    float3 dye = B.w > 0.5 && mod(row, B.w + 1.0) < 0.5 ? c_color2.rgb : c_color.rgb;
    if (best <= 0.0) return out6(c, dye, A.y, 0.3, 0.0, 1.0 - A.w);
    return out6(c, dye, A.y, 0.45 + 0.65 * min(1.0, best) + tone * 0.22, sheen * best * 0.25, 1.0);""",
            listOf("color", "color2")) { k6Crochet() }.turned(),

        EffectType.TERRY_TOWEL to mat("""
    float px = x + 0.5; float py = y + 0.5; float lp = A.x;
    if (abs(py - A.w) < B.x / 2.0) {
        float tw = fract((px + py) / max(3.0, lp * 0.55));
        float e = abs(py - A.w) / B.x;
        float rib = e > 0.34 ? 0.7 : 0.98 + 0.16 * sin(T * tw);
        return out6(c, B.y > 0.5 ? c_color2.rgb : c_color.rgb, A.y, rib, 0.06, 1.0);
    }
    float gx = px / lp; float gy = py / lp;
    float ix = floor(gx); float iy = floor(gy);
    float top = -1.0; float sh = 0.0; float lit = 0.0;
    for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++) {
        float ax = ix + float(k); float ay = iy + float(j);
        float sway = 0.12 * sin(A.z + ghash(ax, ay, 2.0) * T);
        float ox = gx - (ax + 0.2 + 0.6 * ghash(ax, ay, 0.0));
        float oy = gy - (ay + 0.2 + 0.6 * ghash(ax, ay, 1.0));
        float qx = ox - sway * -oy;
        float d = sqrt(qx * qx * 1.5 + oy * oy);
        float band = 1.0 - abs(d - 0.45) / 0.27;
        if (band > 0.0 && oy < 0.3) {
            float pri = ghash(ax, ay, 4.0);
            if (pri > top) { top = pri; sh = sqrt(band); lit = -oy; }
        }
    }
    if (top < 0.0) return out6(c, c_color.rgb, A.y, 0.5 + 0.2 * gnoise(gx * 3.0, gy * 3.0, 5.0), 0.0, 1.0);
    return out6(c, c_color.rgb, A.y, 0.6 + 0.45 * sh + 0.35 * lit, 0.07 * sh, 1.0);""", listOf("color", "color2")) { k6Terry() }.turned(),
    )

    val PASS: Map<EffectType, Port> = mapOf(
        EffectType.COLOR_ECHO to port("""
    float px = x + 0.5; float py = y + 0.5;
    float4 s = here(p);
    float4 r = smp(A.x * px + A.y * py + A.z, A.w * px + B.x * py + B.y);
    float4 bl = smp(B.z * px + B.w * py + C.x, C.y * px + C.z * py + C.w);
    float al = max(r.a, max(s.a, bl.a));
    if (al <= 0.0) return half4(0);
    float4 o = float4(r.r * r.a / al, s.g * s.a / al, bl.b * bl.a / al, al);
    o = mix(s, o, clamp(amt, 0.0, 1.0));
    return o4(o.rgb, o.a);""") { k6Echo() },

        EffectType.SCREEN_DOOR to port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float cell = A.x; float gap = A.y;
    float px = x + 0.5 - frameOrg.x; float py = y + 0.5 - frameOrg.y;
    float ix = floor(px / cell); float iy = floor(py / cell);
    float4 q = smp((ix + 0.5) * cell + A.z * 0.3 + frameOrg.x, (iy + 0.5) * cell + A.w * 0.3 + frameOrg.y);
    if (none(q)) q = s;
    float lx = px - ix * cell; float ly = py - iy * cell;
    float dx = (lx - (cell + gap) / 2.0) / cell; float dy = (ly - (cell + gap) / 2.0) / cell;
    float col0 = clamp(gap - lx + 0.5, 0.0, 1.0); float row0 = clamp(gap - ly + 0.5, 0.0, 1.0);
    float line = max(col0, row0);
    if (B.x > 0.5) line = clamp(length(float2(dx, dy)) * cell - (cell - gap) / 2.0 + 0.5, 0.0, 1.0);
    if (B.x > 1.5) line = col0;
    if (B.x > 2.5) line = row0;
    float b = (1.18 - 0.7 * (dx * dx + dy * dy)) * (1.0 - 0.9 * line);
    float3 o = mix(s.rgb, clamp(q.rgb * b + c_color.rgb * line, 0.0, 1.0), clamp(amt, 0.0, 1.0));
    return o4(o, s.a);""", listOf("color")) { k6Door() },

        EffectType.SUBPIXEL_STRIPES to port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float cell = A.x;
    float px = x + 0.5 - frameOrg.x; float py = y + 0.5 - frameOrg.y;
    float ix = floor(px / cell); float iy = floor(py / cell);
    float4 q = smp((ix + 0.5) * cell + frameOrg.x, (iy + 0.5) * cell + frameOrg.y);
    if (none(q)) q = s;
    float2 lq = float2(px - ix * cell, py - iy * cell) / cell;
    bool lying = B.x > 0.5 && B.x < 1.5;
    float lx = lying ? lq.y : lq.x; float ly = lying ? lq.x : lq.y;
    float band = clamp(floor(lx * 3.0), 0.0, 2.0);
    if (B.x > 1.5) band = mod(band + mod(iy, B.x > 2.5 ? 3.0 : 2.0), 3.0);
    float inStripe = fract(lx * 3.0);
    float edge = clamp((0.5 - abs(inStripe - 0.5)) * cell / 3.0 + 0.25, 0.0, 1.0);
    float row = clamp((0.5 - abs(ly - 0.5) - 0.04) * cell + 0.5, 0.0, 1.0);
    float roll = 0.0;
    if (sp != 0.0) { float d = fract((py - A.z) / A.w - A.y); roll = 0.45 * clamp(1.0 - abs(d - 0.5) * 5.0, 0.0, 1.0); }
    float b = (0.1 + 0.9 * mix(edge * row, 1.0, B.y)) * (1.55 + roll);
    float3 o = float3(band < 0.5 ? q.r * b : 0.03, abs(band - 1.0) < 0.5 ? q.g * b : 0.03, band > 1.5 ? q.b * b : 0.03);
    o = mix(s.rgb, clamp(o, 0.0, 1.0), clamp(amt, 0.0, 1.0));
    return o4(o, s.a);""") { k6Stripes() },

        EffectType.OLED_GHOST to port("""
    float4 s = here(p);
    float4 g = smp(x + 0.5 - A.x, y + 0.5 - A.y);
    float wipe = clamp(1.0 - abs((y + 0.5 - A.z) / A.w), 0.0, 1.0);
    float gl = g.a > 0.0 ? lum(g.rgb) : 0.0;
    float wear = amt * g.a * (0.45 + 0.55 * gl) * (1.0 - 0.8 * wipe);
    if (s.a <= 0.0 && wear <= 0.0) return half4(0);
    if (s.a > 0.0) {
        float r = mix(s.r, s.r * 0.82 + 0.22 * (1.0 - gl), wear);
        float gr = mix(s.g, s.g * 0.45, wear);
        float b = mix(s.b, s.b * 0.6 + 0.2, wear);
        return o4(float3(r, gr, b) + wipe * wipe * 0.3, s.a);
    }
    return o4(c_color.rgb, wear * 150.0 / 255.0);""", listOf("color")) { k6Oled() },

        EffectType.OVERCOMPRESSED to port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float bl = A.x; float lv = max(3.0, A.z);
    float px = x + 0.5 - frameOrg.x; float py = y + 0.5 - frameOrg.y;
    float ix = floor(px / bl); float iy = floor(py / bl);
    bool big = ghash(floor(ix / 2.0), floor(iy / 2.0), A.w) < B.y;
    float bs = big ? bl * 2.0 : bl;
    float bx = floor(px / bs) * bs; float by = floor(py / bs) * bs;
    float4 fl = blockAvg(floor(bx + frameOrg.x), floor(by + frameOrg.y), max(1.0, floor(bs)));
    if (none(fl)) fl = s;
    float4 soft = smp(x + 0.5 + (gnoise(px / bl, py / bl, 0.0) - 0.5) * bl, y + 0.5);
    float4 detail = none(soft) ? s : soft;
    float4 ch = smp(bx + frameOrg.x + bs * 0.5 - A.y, by + frameOrg.y + bs * 0.5 - B.x);
    if (none(ch)) ch = fl;
    float m = big ? 0.95 : 0.65;
    float l0 = mix(lum(detail.rgb), lum(fl.rgb), m);
    l0 = floor(l0 * lv + 0.5) / lv;
    float3 chroma = mix(fl.rgb - lum(fl.rgb), ch.rgb - lum(ch.rgb), 0.7) * 1.15;
    float3 o = floor((l0 + chroma) * lv * 2.0 + 0.5) / (lv * 2.0);
    o = mix(s.rgb, clamp(o, 0.0, 1.0), clamp(amt, 0.0, 1.0));
    return o4(o, s.a);""") { k6Comp() },

        EffectType.VELVET to port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float3 o = rim6(x, y, A.x);
    float rim = cl6((1.0 - o.x) * 2.0);
    float side = 0.35 + 1.3 * cl6(o.y * A.y + o.z * A.z + 0.3);
    float px = x - frameOrg.x; float py = y - frameOrg.y; float sc = A.w;
    float crush = fbm6(px / sc + py / (sc * 3.0), py / sc, 4.0) - 0.5;
    float pile = ghash(px, py, 9.0) - 0.5;
    float glow = rim * rim * side * B.y;
    float4 base = out6(c, c_color.rgb, B.x, 0.75 + crush * 0.75 * B.z + pile * 0.16, 0.0, 1.0);
    float3 lit = B.w > 0.5 ? c_color2.rgb : clamp(c_color.rgb * 0.6 + float3(0.55, 0.42, 0.5), 0.0, 1.0);
    float3 res = mix(base.rgb, lit, cl6(glow * 1.3) * amt);
    return o4(res, c.a);""", listOf("color", "color2"), OUT + RIM) { k6Velvet() },
    )

    val DIST: Map<EffectType, DistPort> = mapOf(
        EffectType.WOOL_YARN to DistPort(port("""
    float4 raw = float4(content.eval(p));
    if (raw.a < 0.5 / 255.0) return half4(0);
    float4 c = float4(clamp(raw.rgb / raw.a, 0.0, 1.0), raw.a);
    float per = A.x;
    float px = x - frameOrg.x; float py = y - frameOrg.y;
    float fz = (gnoise(px / (per * 0.16), py / (per * 0.16), 3.0) - 0.5) * B.x;
    float d = dist(x, y);
    float vv = d / per + (gnoise(px / (per * 2.0), py / (per * 2.0), 1.0) - 0.5) * 0.45 + fz * 0.3;
    float id = floor(vv); float q = (vv - id) * 2.0 - 1.0;
    float a = turnsOf(y + 0.5 - ctr.y, x + 0.5 - ctr.x) * A.w;
    float tw = fract(a + q * 0.55 + ghash(id, 2.0, 0.0) - A.z);
    float ply = sin(PI * tw);
    float rnd = sqrt(max(0.0, 1.0 - q * q * 0.92));
    float sh = (0.3 + 0.75 * rnd) * (0.68 + 0.42 * ply) + fz * 0.45 + (ghash(px, py, 8.0) - 0.5) * 0.2;
    float al = d < per * 0.3 ? cl6(d / (per * 0.3) + fz * 2.0) : 1.0;
    float4 o = out6(c, B.y > 0.5 && mod(id, B.y + 1.0) < 0.5 ? c_color2.rgb : c_color.rgb, A.y, sh, max(0.0, fz) * 0.25, al);
    return o4(o.rgb, o.a);""", listOf("color", "color2"), OUT) { k6Wool() }, outside = false) {
            rad * 1.5f + max(6f, (0.035f + 0.08f * p("size")) * ref1)
        },
    )
}
