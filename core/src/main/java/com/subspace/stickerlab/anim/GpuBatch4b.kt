package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType

/** The shaders of `ext/Batch4BFx.kt`, the two plain passes of set A and the blinds' recolor. */
internal object GpuBatch4b {
    val RECOLORS: Map<EffectType, Port> = mapOf(
        EffectType.VENETIAN_LIGHT to Port("""
    float v = ((y + 0.5 - ctr.y) * A.y - (x + 0.5 - ctr.x) * A.z) / A.x - A.w;
    float lit = clamp((0.5 + 0.5 * cos(T * v) - (B.w - B.x)) / (2.0 * B.x), 0.0, 1.0);
    lit = lit * lit * (3.0 - 2.0 * lit);
    float mul = 1.0 - B.y * amt * (1.0 - lit);
    float glow = B.z * amt * lit;
    return float4(clamp(c.rgb * mul + c1.rgb * glow * (0.35 + c.rgb), 0.0, 1.0), c.a);""", LIB4) { g -> plan4(g.planBlinds()) },
    )

    val PASS: Map<EffectType, Port> = mapOf(
        EffectType.MELTED_EDGE to Port("""
    float4 s = float4(content.eval(p));
    if (a8(s) >= 255.0) return half4(s);
    float cw = A.x; float mx = A.y;
    float rel = x + 0.5 - ctr.x;
    float len = mx * 0.22 * gnoise(rel / cw * 1.3 + 40.0, 0.5, 1.0);
    float j0 = floor(rel / cw);
    for (int i = -1; i <= 1; i++) {
        float j = j0 + float(i);
        float c = (j + 0.5 + (ghash(j, 3.0, 0.0) - 0.5) * 0.5) * cw;
        float r = cw * (0.26 + 0.22 * ghash(j, 4.0, 0.0));
        float dx = abs(rel - c) / r;
        if (dx < 1.0) {
            float sw = A.w > 0.5 ? 0.75 : 0.5 - 0.5 * cos(T * (A.z + ghash(j, 2.0, 0.0)));
            float l = mx * (0.3 + 0.7 * ghash(j, 1.0, 0.0)) * sw;
            len = max(len, l - (1.0 - sqrt(1.0 - dx * dx)) * r);
        }
    }
    if (len < 0.5) return half4(s);
    float st = max(1.0, len / 32.0);
    float4 o = s;
    for (int k = 1; k <= 32; k++) {
        float f = float(k) * st;
        if (f > len + 0.5) break;
        float4 hit = at(x, floor(y + 0.5 - f * B.x));
        if (a8(hit) >= 128.0) {
            float4 from = smp(x + 0.5, y + 0.5 - f * B.x - 2.0 * B.x);
            float4 cc = a8(from) >= 128.0 ? from : hit;
            cc.rgb = mix(cc.rgb, c1.rgb, B.z * clamp(f / max(1.0, mx) * 2.5, 0.0, 1.0));
            float gloss = max(0.0, gnoise(rel / (cw * 0.22), 3.0, 8.0) - 0.62) * B.y;
            float4 col = addc(cc, gloss - 0.1 * f / max(1.0, mx));
            o = ov(s, float4(col.rgb * col.a, col.a));
            break;
        }
    }
    return half4(o);""", LIB4) { g -> plan4(g.planMelt()) },

        EffectType.DRIP_LIGHT to Port("""
    float4 s = float4(content.eval(p));
    if (a8(s) >= 255.0) return half4(s);
    float cw = A.x; float len = A.y; float rb = A.z;
    float st = max(1.0, (len + rb) / 32.0);
    float rel = x + 0.5 - ctr.x;
    float j = floor(rel / cw);
    float c = (j + 0.5 + (ghash(j, 1.0, 0.0) - 0.5) * 0.3) * cw;
    float dx = rel - c;
    if (abs(dx) > rb * 2.5) return half4(s);
    float mx = floor(ctr.x + c);
    float hit = -1.0;
    for (int k = 0; k <= 32; k++) {
        float f = float(k) * st;
        if (a8(at(mx, floor(y + 0.5 - f * B.x))) >= 128.0) { hit = f; break; }
    }
    if (hit < 0.0) return half4(s);
    if (hit > 0.0) {
        float lo = hit - st; float hi = hit;
        for (int k = 0; k < 3; k++) {
            float mid = (lo + hi) * 0.5;
            if (a8(at(mx, floor(y + 0.5 - mid * B.x))) >= 128.0) hi = mid; else lo = mid;
        }
        hit = hi;
    }
    float4 o = float4(0.0);
    o = ov(k4(c1, clamp(rb * 0.8 - length(float2(dx * 0.6, hit)) + 0.5, 0.0, 1.0)), o);
    for (int b = 0; b < 5; b++) {
        if (float(b) >= B.y) break;
        float q = fract(A.w + ghash(j, 2.0, 0.0) + float(b) / B.y);
        float at0 = q * len;
        float r = rb * (1.0 - 0.45 * q);
        float fd = sm(1.0, 0.65, q) * sm(0.0, 0.08, q);
        float dy = hit - at0;
        if (dy < 0.0) dy *= 0.55;
        float d = length(float2(dx, dy));
        float glow = exp(-max(0.0, d - r) / (rb * 0.7)) * 0.55;
        float tail = hit < at0 ? line4(dx, r * 0.25) * hit / max(1.0, at0) * 0.7 : 0.0;
        o = ov(k4(c1, max(glow, tail) * fd), o);
        float cov = clamp(r - d + 0.5, 0.0, 1.0);
        if (cov > 0.0) {
            float4 cc = c1;
            cc.rgb = mix(cc.rgb, float3(1.0), sm(r, 0.0, length(float2(dx + r * 0.3, dy + r * 0.3))));
            o = ov(k4(cc, cov * fd), o);
        }
    }
    return half4(ov(s, o));""", LIB4) { g -> plan4(g.planDrip()) },
    )

    val DIST: Map<EffectType, DistPort> = mapOf(
        EffectType.RIMLIT_CUTOUT to edge4("""
    float wd = A.x; float d = -sd;
    float face = 0.0; float face2 = 0.0;
    if (d < wd * 1.5 && sd < wd * 2.5) {
        float2 g = grd(x, y, max(1.0, wd * 0.5));
        float fd = (g.x * A.y + g.y * A.z) / max(0.001, length(g));
        face = sm(-0.25, 0.85, fd);
        face2 = sm(-0.25, 0.85, -fd) * B.z;
    }
    if (sd <= 0.5) {
        float4 body = mixr(s, c1.rgb, amt);
        body = mixr(body, c3.rgb, sm(wd * 1.35, wd * 0.35, d) * face2);
        return half4(mixr(body, c2.rgb, sm(wd * 1.35, wd * 0.35, d) * (B.x + (1.0 - B.x) * face)));
    }
    float4 base = ov(s, k4(c3, exp(-sd / (wd * 0.7)) * face2 * B.y * win4(sd)));
    return half4(ov(base, k4(c2, exp(-sd / (wd * 0.7)) * face * B.y * win4(sd))));""") { planRimlit() },

        EffectType.COIN_RIM to edge4("""
    float wd = A.x; float d = -sd;
    if (s.a <= 0.0 || d < 0.0) return half4(s);
    if (d > wd) return half4(mixr(s, c1.rgb, B.x * amt));
    float2 g = grd(x, y, max(1.0, wd * 0.2));
    float face = (g.x * A.z + g.y * A.w) / max(0.001, length(g));
    float q = d / wd;
    float tooth = sin(T * turns4(x, y) * A.y);
    float v = q < 0.25 ? face * 0.45 : (q < 0.75 ? tooth * B.y + face * 0.12 : -face * 0.4);
    if (abs(q - 0.25) < 0.05 || abs(q - 0.75) < 0.05) v -= 0.25;
    float4 o = mixr(s, addc(c1, v).rgb, amt);
    if (q < 0.2) {
        float arc = abs(fract(turns4(x, y) * A.y) - 0.5) * T * rr4(x, y) / A.y;
        float cut = clamp(max(1.0, wd * 0.09) - arc + 0.5, 0.0, 1.0) * amt * B.z;
        o = mixr(o, float3(0.165, 0.094, 0.0), cut) * (1.0 - 0.6 * cut * (q < 0.12 ? 1.0 : 0.0));
    }
    return half4(o);""") { planCoin() },

        EffectType.INK_BLOT_HALO to edge4("""
    float r = A.x; float cell = A.y; float fs = A.w;
    if (sd > r * 2.4) return half4(s);
    float th = turns4(x, y) * T;
    float n1 = gnoise(cos(th) * B.z + B.x + 7.0, sin(th) * B.z + B.y + 7.0, 1.0);
    float n2 = gnoise(x / fs + B.x, y / fs + B.y, 2.0);
    float reach = r * (0.15 + 1.9 * n1 * n1) + r * 0.9 * (n2 - 0.5);
    float a = clamp(reach - sd + 0.5, 0.0, 1.0) * (0.86 + 0.14 * sm(reach - fs * 0.6, reach, sd));
    float3 v = vor(x + 0.5, y + 0.5, cell, 5.0);
    float id = v.z;
    if (id < A.z * 0.7 && sd < r * 2.2) a = max(a, clamp((0.12 + 0.28 * fract(id * 13.0)) * cell - v.x * cell + 0.5, 0.0, 1.0));
    return half4(ov(s, k4(mix(c1, c2, B.w * clamp(sd / (r * 1.5), 0.0, 1.0)), a)));""") { planBlot() },

        EffectType.LASER_TRACE_EDGE to edge4("""
    float wd = A.x; float dr = abs(sd - A.y);
    if (dr > wd * 13.0) return half4(s);
    float turn = turns4(x, y);
    float lag = fract(fract((A.z - turn) * B.x) * B.y) / B.y;
    float heat = exp(-lag / A.w) * clamp((1.0 / B.y - lag) * 40.0, 0.0, 1.0);
    float4 cc = mix(c2, c1, sm(0.0, 0.45, heat));
    cc = mix(cc, float4(1.0), sm(0.75, 1.0, heat));
    float core = clamp(wd - dr + 0.5, 0.0, 1.0) * (0.3 + 0.7 * sqrt(heat));
    float glow = exp(-dr / (wd * 3.0)) * heat * amt * 0.85 * win4(sd);
    float4 o = ov(k4(cc, max(core, glow)), s);
    float arc = min(lag, 1.0 / B.y - lag) * T * rr4(x, y);
    float spark = exp(-length(float2(arc, dr)) / (wd * 2.6)) * (0.4 + 0.6 * amt) * B.z;
    if (spark > 0.02) o = ov(k4(mix(c1, float4(1.0), clamp(spark * 1.5, 0.0, 1.0)), spark * 1.7), o);
    return half4(o);""") { planLaser() },

        EffectType.PLASMA_CORONA to edge4("""
    float r = A.x; float f = A.y; float gr = B.y;
    if (sd > r * 1.2 || sd < -1.5) return half4(s);
    float q0 = max(0.0, sd) / r;
    float th = turns4(x, y) * T + B.z * sin(T * (q0 * 1.1 - B.x)) * min(1.0, q0 * 2.0);
    float n1 = gnoise(cos(th) * f + A.z + 20.0, sin(th) * f + A.w + 20.0, 1.0);
    float n2 = gnoise(cos(th) * f * 2.3 - A.w + 20.0, sin(th) * f * 2.3 + A.z + 20.0, 2.0);
    float reach = r * (0.1 + 0.85 * sm(0.3, 0.82, n1) + 0.3 * n2);
    float q = max(0.0, sd) / max(1.0, reach);
    if (q >= 1.0) return half4(s);
    float fil = 0.45 + 1.1 * gnoise(x / gr + A.z, y / gr + A.w, 3.0);
    float a = clamp((1.0 - q) * 1.6 * fil, 0.0, 1.0);
    float4 cc = mix(c1, c2, sm(0.15, 0.75, q));
    cc = mix(cc, float4(1.0), sm(0.25, 0.0, q) * B.w);
    return half4(ov(s, k4(cc, a)));""") { planPlasma() },

        EffectType.FROSTED_RIM to edge4("""
    float cell = A.x; float wd = A.y;
    if (abs(sd) > wd * 1.6 + 1.0 || (B.x > 0.5 && B.x < 1.5 && sd < 0.0) || (B.x > 1.5 && sd > 0.0)) return half4(s);
    float3 v = vor(x + 0.5, y + 0.5, cell, 2.0);
    float f1 = v.x; float edge = v.y; float id = v.z;
    float lim = wd * (0.2 + 1.3 * id) * (sd < 0.0 ? 0.8 : 1.0);
    float cov = clamp((lim - abs(sd)) / 1.5 + 0.5, 0.0, 1.0);
    if (cov <= 0.0) return half4(s);
    float facet = fract(id * 17.0);
    float4 cc = mix(c1, float4(1.0), max(sm(0.18, 0.0, edge), facet * facet));
    cc = addc(cc, (facet - 0.55) * 0.25);
    float a = cov * (0.6 + 0.35 * fract(id * 29.0) + (edge < 0.12 ? 0.15 : 0.0));
    float4 o = ov(k4(cc, a), s);
    if (id > 1.0 - B.y) {
        float tw = max(0.0, sin(T * (A.z + id * 9.0)));
        o = ov(k4(float4(1.0), tw * tw * tw * clamp((0.28 - f1) * cell * 0.7 + 0.3, 0.0, 1.0)), o);
    }
    return half4(o);""") { planFrost() },

        EffectType.INTERFERENCE_EDGE to edge4("""
    float per = A.x; float reach = A.y; float ph = A.z;
    if (sd > reach || sd < -per * 0.7) return half4(s);
    float turn = turns4(x, y);
    float wob = per * 0.3 * sin(T * (turn * 5.0 + ph)) * B.x + per * 0.18 * sin(T * (turn * 3.0 - ph)) * B.x;
    float v = (sd + wob) / per;
    float film = v * 0.62 + 0.18 * sin(T * (turn * 2.0 + ph));
    float4 cc = float4(0.55 + 0.45 * cos(T * film), 0.55 + 0.45 * cos(T * (film - 0.333)), 0.55 + 0.45 * cos(T * (film - 0.667)), 1.0);
    float band = sm(0.2, 0.85, 0.5 + 0.5 * cos(T * (v - ph)));
    if (sd <= 0.0) return half4(ov(k4(cc, band * B.y * amt * sm(-per * 0.7, 0.0, sd) * s.a), s));
    return half4(ov(s, k4(cc, band * sm(reach, reach * 0.35, sd) * amt)));""") { planFringe() },

        EffectType.RIBBON_HALO to edge4("""
    float wd = A.x; float tw = A.w; float ph = B.x;
    if (sd > A.y + A.z + wd * 3.0) return half4(s);
    float turn = turns4(x, y);
    float4 back = float4(0.0); float4 front = float4(0.0);
    for (int j = 0; j < 5; j++) {
        float fj = float(j);
        if (fj >= B.y) break;
        float q = T * (turn * tw - ph + fj / B.y);
        float face = cos(q);
        float hw = wd * 0.5 * (0.25 + 0.75 * abs(cos(T * (turn * tw - ph * 0.5 * 2.0) * 0.5 + fj * 1.3)));
        float d = sd - A.y - A.z * sin(q);
        float cov = clamp(hw - abs(d) + 0.5, 0.0, 1.0);
        float4 cc = mod(fj, 2.0) < 0.5 ? c1 : c2;
        cc = mix(cc, float4(1.0), line4(d + hw * 0.35, max(0.5, hw * 0.18)) * 0.8);
        cc = addc(cc, (face - 0.6) * 0.25);
        float a = max(cov, exp(-max(0.0, abs(d) - hw) / wd) * 0.35 * win4(sd)) * amt;
        if (face > 0.0) front = ov(k4(cc, a), front); else back = ov(k4(cc, a), back);
    }
    return half4(ov(front, ov(s, back)));""") { planRibbon() },

        EffectType.GHOST_CONTOURS to edge4("""
    float reach = A.x; float k = A.y; float steps = A.z; float wd = B.x;
    if (sd <= 0.0 || sd > reach + wd + 1.0) return half4(s);
    float a = 0.0;
    for (int i = 0; i < 6; i++) {
        if (float(i) >= k) break;
        float q = fract(A.w + float(i) / k);
        float qs = (floor(q * steps) + 1.0) / steps;
        a = max(a, line4(sd - qs * reach, wd * (1.4 - qs * 0.6)) * (1.0 - qs * B.y));
    }
    return half4(ov(s, k4(mix(c1, c2, B.z * clamp(sd / reach, 0.0, 1.0)), a * amt)));""") { planGhost() },

        EffectType.BULB_STUDS to edge4("""
    float rb = A.x; float n = A.y;
    if (s.a <= 0.0 || sd > 0.5 || -sd > rb * (5.0 + max(0.0, B.x - 1.55))) return half4(s);
    float v = turns4(x, y) * n;
    float idx = clamp(floor(v), 0.0, n - 1.0);
    float arc = (fract(v) - 0.5) * T * rr4(x, y) / n;
    float dr = sd + rb * B.x;
    float d = length(float2(arc, dr));
    bool lit = mod(idx - A.z, B.y) < 0.5;
    float4 o = mixr(s, c2.rgb, rb * 1.45 - d + 0.5);
    if (lit) o = mixr(o, c1.rgb, exp(-max(0.0, d - rb) / rb) * 0.8 * amt);
    float cov = clamp(rb - d + 0.5, 0.0, 1.0);
    if (cov > 0.0) {
        float4 bulb = lit ? mix(c1, float4(1.0), sm(rb, 0.0, d)) : addc(mix(c1, c2, 0.55), 0.25 * sm(rb * 0.5, 0.0, length(float2(arc + rb * 0.3, dr + rb * 0.3))));
        o = mixr(o, bulb.rgb, cov);
    }
    return half4(o);""") { planBulbs() },

        EffectType.GILDED_SWEEP to edge4("""
    float wd = A.x;
    float cov = clamp(wd * 0.5 - sd + 0.5, 0.0, 1.0) * clamp(sd + wd * 0.5 + 0.5, 0.0, 1.0);
    float turn = turns4(x, y);
    float q = fract(fract(turn - A.y) * B.x);
    float dd = min(q, 1.0 - q) / 0.075 / B.x / B.y;
    float dd2 = abs(q - 0.5) / 0.045 / B.x / B.y;
    float hl = exp(-dd * dd) + 0.45 * exp(-dd2 * dd2);
    float4 o = s;
    if (cov > 0.0) {
        float3 v = vor(x + 0.5, y + 0.5, A.z, 1.0);
        float bend = sin(3.1416 * clamp(sd / wd + 0.5, 0.0, 1.0));
        float shade = -0.35 + 0.45 * bend + (v.z - 0.5) * 0.35 * B.z;
        if (v.y < 0.07) shade -= 0.12 * B.z;
        float4 cc = addc(c1, shade);
        cc = mix(cc, float4(1.0), clamp(hl * (0.4 + 0.6 * bend), 0.0, 1.0) * amt);
        cc.rgb = mix(cc.rgb, float3(0.227, 0.141, 0.0), line4(sd + wd * 0.5 - 0.5, 0.6) * 0.7);
        o = ov(k4(cc, cov), s);
    }
    float flare = hl * exp(-abs(sd) / (wd * 0.7)) * amt * 0.5 * win4(sd);
    return half4(ov(k4(mix(c1, float4(1.0), 0.7), flare), o));""") { planGild() },

        EffectType.PINSTRIPE_AURA to edge4("""
    float reach = A.x; float per = A.y;
    if (sd <= 0.0 || sd > reach) return half4(s);
    float v = sd / per - A.z + B.y * sin(T * turns4(x, y) * 6.0);
    float q = (fract(v) - 0.5) * per;
    float4 cc = mod(floor(v), 2.0) < 0.5 ? c1 : c2;
    float a = line4(q, A.w * 0.5) * sm(reach, reach * B.x, sd) * clamp(sd - 0.5, 0.0, 1.0);
    return half4(ov(s, k4(cc, a * amt)));""") { planPin() },

        EffectType.SHARD_HALO to edge4("""
    float mx = A.x; float n = A.z;
    if (s.a >= 0.999 || sd > mx + 2.0) return half4(s);
    float turn = turns4(x, y);
    float period = T * rr4(x, y) / n;
    float4 o = float4(0.0);
    for (int i = 0; i < 2; i++) {
        float j = float(i);
        float v = turn * n + j * 0.5 + B.x * sd / period;
        float idx = mod(floor(v), n);
        float f = fract(v) - 0.5 - (ghash(idx, j, 9.0) - 0.5) * 0.2;
        float len = mx * (0.3 + 0.7 * mix(ghash(idx, j, 0.0), 1.0, B.y)) * (0.86 + 0.14 * sin(T * (A.w + ghash(idx, j, 5.0)))) * (i == 0 ? 1.0 : 0.62);
        float q = sd / max(1.0, len);
        float hw = A.y * (q < 0.22 ? 0.6 + q * 1.8 : max(0.0, 1.0 - q) / 0.78);
        float cov = clamp((hw - abs(f)) * period + 0.5, 0.0, 1.0) * clamp(len - sd + 0.5, 0.0, 1.0);
        if (cov > 0.0) {
            float4 cc = f < 0.0 ? mix(c1, float4(1.0), 0.35) : c2;
            cc = mix(cc, float4(1.0), line4(f * period, 0.5) * 0.8);
            float gl = sin(T * (A.w + ghash(idx, j, 3.0)));
            cc = mix(cc, float4(1.0), max(0.0, 1.0 - abs(q - 0.5 - 0.45 * gl) * 5.0));
            o = ov(o, k4(cc, cov * (0.95 - 0.45 * clamp(q, 0.0, 1.0))));
        }
    }
    return half4(ov(s, o));""") { planShard() },

        EffectType.EDGE_EQUALIZER to edge4("""
    float high = A.y; float seg = A.z; float n = A.w; float ph = B.x;
    float d = sd - A.x;
    if (s.a >= 0.999 || d < -0.5 || d > high + seg * 2.0) return half4(s);
    float v = turns4(x, y) * n;
    float idx = clamp(floor(v), 0.0, n - 1.0);
    float period = T * rr4(x, y) / n;
    float arc = (fract(v) - 0.5) * period;
    float lv = clamp(0.5 + 0.32 * sin(T * (ph + ghash(idx, 1.0, 0.0))) + 0.22 * sin(T * (2.0 * ph + ghash(idx, 2.0, 0.0))) + 0.14 * sin(T * (3.0 * ph + ghash(idx, 3.0, 0.0))), 0.0, 1.0);
    float bar = seg + (high - seg) * lv;
    float wide = clamp(period * B.y - abs(arc) + 0.5, 0.0, 1.0);
    float qs = fract(d / seg) * seg;
    float gap = clamp(seg * B.z - qs + 0.5, 0.0, 1.0) * clamp(qs + 0.5, 0.0, 1.0);
    float a = 0.0;
    if (floor(d / seg) * seg < bar) a = wide * gap;
    else if (floor(d / seg) == floor(bar / seg) + 1.0) a = wide * gap * B.w;
    float4 cc = mix(c1, c2, clamp(floor(d / seg) * seg / high, 0.0, 1.0));
    return half4(ov(s, k4(cc, a)));""") { planEqualizer() },

        EffectType.ATMOS_RIM to edge4("""
    float dp = A.x;
    if (sd < -dp || sd > dp * 1.4) return half4(s);
    float nz = gnoise(x / (dp * B.y) + A.y, y / (dp * B.y) + A.z, 1.0);
    float outer = max(0.0, sd);
    float4 haze = k4(c1, exp(-outer / (dp * 0.4)) * sm(dp * 1.4, dp * 0.8, outer) * (0.3 + 0.8 * nz) * amt * sm(-dp * 0.3, 0.0, sd) * B.z);
    if (sd <= 0.5) {
        float k = clamp((1.0 - sm(0.0, dp, -sd)) * (0.6 + 0.9 * nz), 0.0, 1.0);
        float4 body = mixr(s, c1.rgb, k * amt) * clamp(1.0 - sm(0.55, 1.1, k) * B.x * amt, 0.0, 1.0);
        return half4(ov(body, haze));
    }
    return half4(ov(s, haze));""") { planAtmos() },
    )
}
