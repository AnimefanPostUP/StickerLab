package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType

/** The shaders of `ext/Batch4AFx.kt`'s edge looks, line by line as the Kotlin. */
object GpuBatch4a {
    val DIST: Map<EffectType, DistPort> = mapOf(
        EffectType.CHISEL_BEVEL to edge4("""
    float wd = A.x; float n = A.y; float d = -sd;
    if (s.a <= 0.0 || d < 0.0) return half4(s);
    float v = (turns4(x, y) + B.x) * n;
    float f = fract(v) - 0.5;
    float rr = rr4(x, y);
    float bev = wd * 0.6 + (rr + d) * (1.0 - A.w / cos(f * T / n));
    if (d > bev + 1.5) return half4(s);
    float lit = cos((floor(v) + 0.5) / n * T - B.x * T - A.z);
    float4 o = add4(s, (lit * 0.36 + (d / max(1.0, bev) - 0.5) * 0.14) * amt);
    if (lit > 0.6) o = mixr(o, c1.rgb, (lit - 0.6) / 0.4 * 0.55 * amt);
    o = mix(o, s, sm(bev - 0.5, bev + 0.5, d));
    o = add4(o, line4((0.5 - abs(f)) * T * rr / n, 0.55) * 0.4 * B.y * amt);
    o = add4(o, line4(d - bev, 0.7) * (0.25 + 0.3 * lit) * B.y * amt);
    return half4(add4(o, -line4(d - 0.8, 0.6) * 0.3 * B.y * amt));""") { planChisel() },

        EffectType.STICKER_PEEL_EDGE to edge4("""
    float wd = A.x; float off = A.w; float lift = B.y;
    float q = ((x + 0.5 - ctr.x) * A.y + (y + 0.5 - ctr.y) * A.z) / B.x;
    float w8 = sm(0.1 - C.x, 1.1 - C.x, q);
    float o = off * w8;
    float soft = 1.5 + o * 0.6;
    float sh = sm(wd + soft, wd - soft, sdf(x - o * 0.5, y - o)) * (0.35 + 0.25 * w8) * B.z;
    float4 paper = addc(c1, -0.28 * w8 * lift);
    float hq = (q - 0.78) / 0.09;
    paper = addc(paper, 0.4 * lift * exp(-hq * hq));
    paper.rgb = mix(paper.rgb, float3(0.439, 0.471, 0.533), line4(sd - wd + 1.0, 0.6) * B.w);
    float4 top = ov(s, k4(paper, wd - sd + 0.5));
    return half4(ov(top, float4(0.0, 0.0, 0.0, clamp(sh, 0.0, 1.0))));""") { planPeel() },

        EffectType.TORN_EDGE_SHAPE to edge4("""
    float shf = B.x;
    float n1 = gnoise(x / A.z + shf, y / A.z, 1.0); float n2 = gnoise(x / A.w, y / A.w + shf, 2.0);
    float cut = sd - A.x - A.y * ((n1 - 0.5) * 1.5 + (n2 - 0.5) * 0.7);
    float cov = clamp(0.5 - cut, 0.0, 1.0);
    if (cov <= 0.0) return half4(0);
    float fine = gnoise(x / 2.0, y / 2.0, 3.0);
    float fw = B.y * (0.3 + 1.4 * fine);
    float fib = clamp(1.0 + cut / fw, 0.0, 1.0);
    float4 o = ov(s, k4(addc(c1, (fine - 0.5) * 0.1), 1.0));
    o = mixr(o, addc(c1, 0.2 - 0.3 * gnoise(x / 1.5, y / 1.5, 4.0)).rgb, fib * 1.6);
    return half4(o * cov);""") { planTorn() },

        EffectType.STAMP_PERF to edge4("""
    float wd = A.x; float r = A.y; float n = A.z; float off = B.x;
    float q = fract(turns4(x, y) * n - A.w) - 0.5;
    float arc = q / n * T * rr4(x, y);
    float2 hq = abs(float2(arc, sd - wd));
    float far = B.y > 1.5 ? (hq.x + hq.y) * 0.8 : (B.y > 0.5 ? max(hq.x, hq.y) * 1.1 : length(hq));
    float hole = clamp(far - r + 0.5, 0.0, 1.0);
    float4 paper = c1;
    paper.rgb = mix(paper.rgb, float3(0.353, 0.376, 0.439), line4(sd - wd * 0.38, 0.6) * B.z);
    float4 pp = k4(paper, clamp(wd - sd + 0.5, 0.0, 1.0) * hole);
    float sh = sm(wd + 2.0, wd - 2.0, sdf(x - off, y - off)) * B.w;
    return half4(ov(ov(s, pp), float4(0.0, 0.0, 0.0, sh * clamp(sd + 0.5, 0.0, 1.0))));""") { planStamp() },

        EffectType.INNER_STROKE_PULSE to edge4("""
    float d = -sd; float gap = A.x; float wd = A.y;
    if (s.a <= 0.0 || d < 0.0) return half4(s);
    float mn = clamp(d - gap + 0.5, 0.0, 1.0) * clamp(gap + wd - d + 0.5, 0.0, 1.0);
    float echo = line4(d - gap - wd - A.z * 0.7, 0.6) * B.x;
    float dash = B.y < 0.5 ? 1.0 : clamp((0.3 - abs(fract(turns4(x, y) * B.y - B.z) - 0.5)) * T * rr4(x, y) / max(1.0, B.y) + 0.5, 0.0, 1.0);
    return half4(mixr(s, c1.rgb, max(mn * (1.0 - C.x * clamp((d - gap) / wd, 0.0, 1.0)), echo) * dash * amt));""") { planInner() },

        EffectType.SKETCHY_OUTLINE to edge4("""
    float off = A.x; float amp = A.y; float wd = A.z; float f = B.x; float gr = B.y;
    float rest = 1.0;
    for (int j = 0; j < 5; j++) {
        float fj = float(j);
        if (fj >= B.w) break;
        float shf = A.w + fj * 57.0;
        float nz = gnoise(x / f + shf, y / f, 3.0 + fj) - 0.5;
        float cov = line4(sd - off - nz * amp * 2.4 - fj * wd * 1.5, wd);
        float grain = 1.0 - B.z + B.z * gnoise(x / gr + shf, y / gr, 9.0);
        rest *= 1.0 - cov * grain * (j == 0 ? 1.0 : 0.85);
    }
    return half4(ov(k4(c1, 1.0 - rest), s));""") { planSketch() },

        EffectType.GRADIENT_OUTLINE to edge4("""
    float wd = A.x;
    float d = sd - B.w;
    float along = B.x < 0.5 ? turns4(x, y) : (B.x < 1.5 ? d / wd : (B.x < 2.5 ? (y + 0.5 - ctr.y) / B.y + 0.5 : (x + 0.5 - ctr.x) / B.y + 0.5));
    float q = fract(along * A.y - A.z) * 3.0;
    float4 cc = q < 1.0 ? mix(c1, c2, q) : (q < 2.0 ? mix(c2, c3, q - 1.0) : mix(c3, c1, q - 2.0));
    float a = clamp(wd - d + 0.5, 0.0, 1.0);
    if (d > wd) a = max(a, exp(-(d - wd) / (wd * 0.7)) * B.z * win4(sd));
    if (B.w > 0.0) a *= clamp(d + 0.5, 0.0, 1.0);
    if (C.x > 0.5) a *= clamp((C.z - abs(fract(turns4(x, y) * C.x - C.y) - 0.5)) * T * rr4(x, y) / C.x + 0.5, 0.0, 1.0);
    return half4(ov(s, k4(cc, a * amt)));""") { planGradient() },

        EffectType.OUTLINE_DASH_SPIN to edge4("""
    float wd = A.x; float n = A.z;
    float period = T * rr4(x, y) / n;
    float arc = (fract(turns4(x, y) * n - A.w) - 0.5) * period;
    float dr = abs(sd - A.y);
    if (B.y > 1.5) arc += dr - wd * 0.5;
    float hw = max(0.0, period * B.x - wd * 0.5);
    float d = B.y < 0.5 ? length(float2(max(0.0, abs(arc) - hw), dr)) - wd * 0.5 : max(abs(arc) - hw - wd * 0.5, dr - wd * (B.y > 1.5 ? 1.0 : 0.5));
    return half4(ov(k4(c1, clamp(0.5 - d, 0.0, 1.0) * amt), s));""") { planDashes() },

        EffectType.DUP_OUTLINE to edge4("""
    bool filled = B.y > 0.5;
    float4 o = filled ? float4(0.0) : s;
    for (int i = 5; i >= 1; i--) {
        float j = float(i);
        if (j > B.x) continue;
        float d = sdf(x - A.x * j, y - A.y * j);
        float4 cc = i == 1 ? c1 : mix(c1, c2, (j - 1.0) / max(1.0, B.x - 1.0));
        o = ov(k4(cc, filled ? clamp(A.z - d + 0.5, 0.0, 1.0) : line4(d - A.z * 0.5, A.z * 0.5)), o);
    }
    return half4(filled ? ov(s, o) : o);""") { planDup() },

        EffectType.NOTCH_OUTLINE to edge4("""
    float wd = A.x; float n = A.y;
    float v = turns4(x, y) * n - A.z * n / max(1.0, n);
    float idx = mod(floor(v), max(1.0, n));
    float period = T * rr4(x, y) / n;
    float arc = (fract(v) - 0.5) * period;
    float depth = wd * amt * (0.45 + 0.75 * ghash(idx, 1.0, 0.0));
    float a = clamp(wd - sd + 0.5, 0.0, 1.0) * clamp(wd - depth + abs(arc) * B.x - sd + 0.5, 0.0, 1.0);
    if (ghash(idx, 2.0, 0.0) < B.y) a *= clamp(abs(arc) - period * 0.2 * amt + 0.5, 0.0, 1.0);
    return half4(ov(s, k4(c1, a)));""") { planNotch() },

        EffectType.BARBED_OUTLINE to edge4("""
    float off = A.x; float len = A.y; float wd = A.z; float n = A.w;
    float ph = turns4(x, y) * n - B.x;
    float period = T * rr4(x, y) / n;
    float arc = (fract(ph) - 0.5) * period;
    float dr = sd - off;
    float tw = sin(T * ph * B.y) * wd * 1.8;
    float s1 = line4(dr - tw, wd * 0.8); float s2 = line4(dr + tw, wd * 0.8);
    float barb = 0.0;
    if (abs(dr) < len) barb = max(line4((arc - dr * 0.55) * 0.88, wd * 0.8), line4((arc + dr * 0.55) * 0.88, wd * 0.8));
    barb = max(barb, clamp(wd * 2.4 - length(float2(arc, dr)) + 0.5, 0.0, 1.0));
    float a = max(max(s1, s2), barb) * amt;
    float4 cc = s1 > s2 ? addc(c1, 0.22) : c1;
    if (barb > max(s1, s2)) cc = addc(c1, dr < 0.0 ? -0.15 : 0.3);
    return half4(ov(k4(cc, a), s));""") { planBarbed() },

        EffectType.PILLOW_SHADING to edge4("""
    if (s.a <= 0.0) return half4(s);
    float k = clamp(-sd / A.x, 0.0, 1.0);
    float hh = sqrt(1.0 - (1.0 - k) * (1.0 - k));
    float v = (hh - A.y) * 2.0 + (x + 0.5 - ctr.x) * A.z + (y + 0.5 - ctr.y) * A.w;
    return half4(v < 0.0 ? mixr(s, c2.rgb, min(1.0, -v) * 0.75 * amt) : float4(clamp(s.rgb * (1.0 + 0.45 * v * amt * c1.rgb) + 0.05 * v * amt * s.a, float3(0.0), float3(s.a)), s.a));""") { planPillow() },

        EffectType.CUTOUT_EMBOSS to edge4("""
    float bev = A.x; float off = A.y; float lx = A.z; float ly = A.w; float gr = B.x;
    float4 sheet = addc(c1, (gnoise(x / gr, y / gr, 1.0) - 0.5) * 0.09 * B.z);
    if (sd < bev && sd > -1.0) {
        float2 g = grd(x, y, max(1.0, bev * 0.4));
        float face = -(g.x * lx + g.y * ly) / max(0.001, length(g));
        sheet = addc(sheet, face * 0.55 * amt * sm(bev, bev * 0.2, sd));
    }
    if (sd > 0.0) return half4(ov(s, k4(sheet, 1.0)));
    float soft = max(1.0, off * 0.5);
    float shadow = sm(-soft, soft, sdf(x + lx * off, y + ly * off));
    return half4(ov(add4(s, -0.55 * amt * shadow), k4(addc(sheet, -B.y), 1.0)));""") { planCutout() },

        EffectType.LAYER_SANDWICH to edge4("""
    float st = A.x; float k = A.y; float dy = A.z;
    float4 o = s;
    float above = sd;
    for (int i = 1; i <= 6; i++) {
        float j = float(i);
        if (j > k || o.a >= 0.999) break;
        float d = sdf(x - j * A.w, y - j * dy) - j * st;
        float4 cc = mix(c1, c2, (j - 1.0) / (k - 1.0));
        if (mod(j, 2.0) < 0.5) cc = addc(cc, -B.x);
        cc = addc(cc, -0.45 * amt * exp(-max(0.0, above) / (st * 0.45)));
        o = ov(o, k4(cc, 0.5 - d));
        above = d;
    }
    float drop = exp(-max(0.0, sdf(x - (k + 1.5) * A.w, y - (k + 1.5) * dy) - k * st) / st) * 0.45 * amt;
    return half4(ov(o, float4(0.0, 0.0, 0.0, drop * win4(sd))));""") { planSandwich() },

        EffectType.NEON_TUBE_BEND to edge4("""
    float r = A.x; float br = A.z; float fl = A.w;
    float rr = rr4(x, y);
    float arc = abs(fract(turns4(x, y) * br + B.x) - 0.5) * T * rr / br;
    float dr = sd - A.y;
    float gapH = r * 2.2;
    float glow = exp(-max(0.0, abs(dr) - r) / (r * 2.6)) * amt * 0.75 * fl * win4(sd) * clamp((arc - gapH) / (r * 3.0) + 0.3, 0.0, 1.0);
    float4 o = ov(s, k4(c1, glow));
    float tube = clamp(r - abs(dr) + 0.5, 0.0, 1.0) * clamp(arc - gapH + 0.5, 0.0, 1.0);
    if (tube > 0.0) {
        float q = dr / r;
        float4 cc = c1;
        cc.rgb = mix(cc.rgb, float3(1.0), clamp(1.0 - q * q, 0.0, 1.0) * B.y * fl);
        cc.rgb = mix(cc.rgb, float3(1.0), line4(dr + r * 0.45, r * 0.16) * 0.9);
        cc = addc(cc, (fl - 1.0) * 0.45);
        o = ov(k4(cc, tube), o);
    }
    float cap = clamp(r * 1.35 - abs(dr) + 0.5, 0.0, 1.0) * clamp(arc - gapH + 0.5, 0.0, 1.0) * clamp(gapH + r * 1.9 - arc + 0.5, 0.0, 1.0);
    if (cap > 0.0) {
        float shade = 0.62 - abs(dr + r * 0.4) / r * 0.3;
        o = ov(k4(float4(shade, shade, shade * 1.1, 1.0), cap), o);
    }
    return half4(o);""") { planTube() },

        EffectType.CHALK_OUTLINE to edge4("""
    float wd = A.x; float f = B.x; float gr = B.y; float shf = A.w;
    float d = sd - A.y - (gnoise(x / f, y / f, 1.0) - 0.5) * A.z * 1.6;
    float hw = wd * (0.55 + 0.9 * gnoise(x / f * 2.3, y / f * 2.3, 2.0));
    float core = clamp((hw - abs(d)) / 1.5 + 0.5, 0.0, 1.0);
    float body = core * (0.4 + 0.6 * sm(0.25, 0.65, gnoise(x / gr + shf, y / gr, 4.0)));
    float dust = exp(-abs(d) / (wd * 2.4)) * sm(0.55, 0.82, gnoise(x / gr * 1.6, y / gr * 1.6 + shf, 7.0)) * amt;
    float smear = exp(-abs(d) / (wd * 1.6)) * 0.22 * amt;
    float fil = B.z > 0.0 ? B.z * clamp(0.5 - sd, 0.0, 1.0) * (0.25 + 0.75 * sm(0.35, 0.7, gnoise((x + y) / (gr * 1.5) + shf, (x - y) / (gr * 7.0), 11.0))) : 0.0;
    return half4(ov(k4(c1, max(fil, max(body, max(dust, smear) * win4(sd)))), s));""") { planChalk() },

        EffectType.STITCHED_PATCH to edge4("""
    float wd = A.x; float n = A.y; float gr = B.x; float lw = B.y;
    float nz = gnoise(x / gr, y / gr, 2.0) - 0.5;
    float fuzz = gnoise(x * 0.7, y * 0.7, 5.0) - 0.5;
    float4 felt = addc(c1, (nz * 0.3 + fuzz * 0.12) * (0.3 + amt));
    float turn = turns4(x, y);
    float4 body = ov(add4(s, nz * 0.22 * amt), k4(felt, 1.0));
    float q = fract(turn * n - A.z);
    float dash = clamp((B.w - abs(q - 0.5)) * T * rr4(x, y) / n + 0.5, 0.0, 1.0);
    body = mixr(body, float3(0.125, 0.063, 0.031), line4(sd - wd * B.z - lw, lw) * dash * 0.5);
    body = mixr(body, c2.rgb, line4(sd - wd * B.z, lw) * dash);
    float rim = max(2.0, wd * 0.3);
    if (sd > wd - rim) {
        float th = 0.5 + 0.5 * cos(T * (turn * A.w + (sd - wd) / rim * 0.5));
        body = mixr(body, addc(c2, (th - 0.8) * 0.6).rgb, (0.35 + 0.65 * th) * C.x);
    }
    float cov = clamp(wd - sd + 0.5, 0.0, 1.0);
    float sh = sm(wd + 3.0, wd - 3.0, sdf(x - wd * 0.3, y - wd * 0.45)) * 0.4;
    return half4(ov(body * clamp(max(cov, s.a), 0.0, 1.0), float4(0.0, 0.0, 0.0, sh)));""") { planPatch() },

        EffectType.BUBBLE_WRAP_EDGE to edge4("""
    float rb = A.x; float n = A.z;
    float dr = sd - A.y;
    if (abs(dr) > rb + 1.0) return half4(s);
    float v = turns4(x, y) * n;
    float idx = clamp(floor(v), 0.0, n - 1.0);
    float rr = max(1.0, rr4(x, y));
    float arc = (fract(v) - 0.5) * T * rr / n;
    bool popped = B.x > 0.5 && fract(A.w + ghash(idx, 3.0, 0.0)) < B.y;
    float r = rb * (0.93 + 0.07 * sin(T * (A.w + ghash(idx, 4.0, 0.0))));
    float d = length(float2(arc, dr));
    float cov = clamp(r - d + 0.5, 0.0, 1.0);
    if (cov <= 0.0) return half4(s);
    float ux = (x + 0.5 - ctr.x) / rr; float uy = (y + 0.5 - ctr.y) / rr;
    float hx = (ux * dr - uy * arc) / r; float hy = (uy * dr + ux * arc) / r;
    float q = d / r;
    float4 o = ov(k4(c1, popped ? 0.3 + 0.3 * line4(d - r * 0.55, 0.8) : B.z + 0.6 * q * q * q), s);
    if (!popped) {
        o = mixr(o, float3(0.125, 0.188, 0.282), sm(0.4, 1.0, q) * sm(0.0, 0.8, (hx + hy) * 0.7) * 0.55 * amt);
        float hl = exp(-((hx + 0.34) * (hx + 0.34) + (hy + 0.38) * (hy + 0.38)) * 14.0) * amt;
        o = ov(k4(float4(1.0), hl), o);
        o = ov(k4(float4(1.0), line4(d - r * 0.78, 0.7) * sm(0.2, 0.9, (hx + hy) * 0.7) * 0.8 * amt), o);
    }
    return half4(mix(s, o, cov));""") { planBubble() },

        EffectType.SUNKEN_PRINT to edge4("""
    float off = A.x; float press = A.y; float lx = A.z; float ly = A.w;
    float soft = max(1.0, off * 0.6);
    if (sd <= 0.5) {
        float dark = sm(-soft, soft, sdf(x + lx * off, y + ly * off));
        float light = sm(-soft, soft, sdf(x - lx * off, y - ly * off));
        float l = dot(s.rgb, float3(0.299, 0.587, 0.114));
        float4 o = float4(clamp(l + (s.rgb - l) * (1.0 - 0.25 * press), float3(0.0), float3(s.a)), s.a);
        o = add4(o, -0.08 * press - 0.55 * B.y * press * dark + 0.32 * press * light * (1.0 - dark));
        return half4(ov(o, float4(0.0, 0.0, 0.0, clamp(0.25 * press, 0.0, 1.0))));
    }
    if (sd < off * 2.0) {
        float2 g = grd(x, y, max(1.0, off * 0.5));
        float face = (g.x * lx + g.y * ly) / max(0.001, length(g));
        float a = abs(face) * sm(off * 1.6, 0.0, sd) * press * B.x;
        return half4(ov(s, k4(face < 0.0 ? float4(1.0) : float4(0.0, 0.0, 0.0, 1.0), a)));
    }
    return half4(s);""") { planSunken() },
    )
}
