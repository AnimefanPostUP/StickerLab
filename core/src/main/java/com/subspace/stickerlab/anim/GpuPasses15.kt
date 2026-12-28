package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.data.EffectType

/**
 * GenFx15 pass ports (the fifteenth set: screen space lights). Each reads the same per-frame settings
 * as its CPU pass (`Gx.qXxx()` in GenFx15.kt) from `uniform float4 Q[24]`, and the helpers below are
 * twins of GenFx15's (lmul, lglow, lover, lmix, lsat, wn = wn15, wn2 = wn15b, fire15).
 */
object GpuPasses15 {
    private const val LIB = """
uniform float4 Q[24];
float4 lmul(float4 c, float3 l) { return float4(c.rgb * l, c.a); }
float4 lglow(float4 c, float3 g) {
    float k = min(1.0, max(g.r, max(g.g, g.b)));
    if (k <= 0.002) return c;
    float a = max(c.a, k);
    return float4((c.rgb * c.a + g) / a, a);
}
float4 lover(float4 c, float3 col, float k) {
    if (k <= 0.0) return c;
    float kk = min(1.0, k); float oa = kk + c.a * (1.0 - kk);
    if (oa <= 0.0) return c;
    return float4(mix(c.rgb, col, kk / oa), oa);
}
float4 lmix(float4 c, float3 col, float f) { return float4(mix(c.rgb, col, f), c.a); }
float4 lsat(float4 c, float k) { return float4(sat(c.rgb, k), c.a); }
float wn(float x, float y, float s) {
    return 0.5 + 0.3 * sin(x * 1.13 + sin(y * 0.71 + s) * 1.7 + s * 2.0) * cos(y * 0.93 + sin(x * 0.57 - s) * 1.5)
        + 0.2 * sin((x + y) * 0.61 + s * 3.0 + sin(x * 1.31 - y * 0.87));
}
float wn2(float x, float y, float s) { return 0.65 * wn(x, y, s) + 0.35 * wn(x * 2.07 + 5.3, y * 2.07 - 1.7, s + 11.0); }
float3 fire15(float v) {
    if (v < 0.33) return mix(Q[20].rgb, Q[21].rgb, v / 0.33);
    if (v < 0.66) return mix(Q[21].rgb, Q[22].rgb, (v - 0.33) / 0.33);
    return mix(Q[22].rgb, Q[23].rgb, (v - 0.66) / 0.34);
}
float vig15(float X, float Y, float e0, float e1) {
    return sm(e0, e1, length(float2((X - Q[0].x - Q[0].z * 0.5) / (Q[0].z * 0.5), (Y - Q[0].y - Q[0].w * 0.5) / (Q[0].w * 0.5))));
}
"""

    private const val PRE = """
    float X = x + 0.5; float Y = y + 0.5;
    float4 c = here(p);
    float rl = Q[0].x; float rt = Q[0].y; float rw = Q[0].z; float rh = Q[0].w;
    float mn = Q[1].x; float am = Q[1].y; float sd = Q[1].z;
"""

    private const val POST = "\n    return o4(c.rgb, c.a);"

    private fun port(body: String, q: Gx.() -> FloatArray?) = Port(PRE + body + POST, LIB) { g -> setFloatUniform("Q", g.q() ?: FloatArray(Q15)) }

    val PORTS: Map<EffectType, Port> = mapOf(
        // ---- party & stage ----
        EffectType.FOLLOW_SPOTS to port("""
    float3 l = float3(0.0); float rd = Q[2].y;
    for (int k = 0; k < 4; k++) {
        if (float(k) >= Q[2].x) break;
        float2 v = abs(float2(X - Q[3 + k].x, Y - Q[3 + k].y));
        float d = Q[11].y < 0.5 ? length(v) : (Q[11].y < 1.5 ? max(v.x, v.y) : (v.x + v.y) * 0.75);
        l += Q[7 + k].rgb * (sm(rd, rd * min(Q[11].x, 0.99), d) * (0.85 + 0.15 * sm(rd * 0.5, rd * 0.9, d)));
    }
    c = lmul(c, float3(1.0 - Q[2].z * am) + l * 1.3 * am);
    c = lglow(c, l * 0.1 * am);""") { qFollowSpots() },

        EffectType.CONCERT_HAZE to port("""
    float sc = Q[2].z;
    float fog = 1.0 + (wn2(X / sc + Q[3].x, Y / sc + Q[3].y, sd) * 1.6 - 1.0) * Q[2].y;
    float3 l = float3(0.0);
    for (int k = 0; k < 8; k++) {
        if (float(k) >= Q[2].x) break;
        float dx = X - Q[4 + k].x; float dy = Y - Q[3].z; float ca = Q[4 + k].y; float sa = Q[4 + k].z;
        float al = dx * ca + dy * sa;
        if (al > 0.0) {
            float pp = abs(-dx * sa + dy * ca) / (Q[3].w + al * 0.09);
            l += Q[12 + k].rgb * (exp(-pp * pp) * (1.0 - 0.6 * sm(0.0, Q[2].w, al)));
        }
    }
    c = lmul(c, float3(1.0 - 0.35 * am) + l * 0.9 * am);
    c = lglow(c, l * (fog * 0.35 * am));""") { qConcertHaze() },

        EffectType.COLOR_CHASE to port("""
    float dx = X - Q[3].x; float dy = Y - Q[3].y; float pat = Q[3].z; float cm = Q[3].w;
    float s = pat < 0.5 ? (dx * Q[2].y + dy * Q[2].z) / mn : (pat < 1.5 ? length(float2(dx, dy)) / mn : atan(dy, dx + 0.0001) / T * 2.0);
    float v = 0.5 + 0.5 * cos(T * (s * Q[2].x * 0.5 - Q[2].w)); v = v * v * v;
    float3 l = Q[4].rgb;
    if (cm < 0.5) l = hsv2rgb(fract(s * (pat > 1.5 ? 0.5 : 0.35) + Q[2].w), 0.85, 1.0);
    else if (cm > 1.5) l = mix(Q[4].rgb, Q[5].rgb, sm(0.3, 0.7, 0.5 + 0.5 * sin(PI * (s * Q[2].x * 0.5 - Q[2].w))));
    c = lmul(c, float3(1.0 - 0.45 * am) + l * (v * 1.1 * am));
    c = lglow(c, l * (v * 0.12 * am));""") { qColorChase() },

        EffectType.MOVING_HEADS to port("""
    float3 lt = float3(0.0); float3 air = float3(0.0);
    float srad = Q[2].z; float bw = Q[2].w;
    for (int k = 0; k < 8; k++) {
        if (float(k) >= Q[2].x) break;
        float4 f = Q[3 + k];
        float len = max(1.0, length(float2(f.z - f.x, f.w - f.y))); float ux = (f.z - f.x) / len; float uy = (f.w - f.y) / len;
        float dx = X - f.x; float dy = Y - f.y; float al = dx * ux + dy * uy;
        float beam = 0.0;
        if (al > 0.0 && al < len) { float pp = abs(dx * uy - dy * ux) / (bw + al * 0.03); beam = exp(-pp * pp); }
        float sx = (X - f.z) / srad; float sy = (Y - f.w) / (srad * 0.45); float spot = exp(-(sx * sx + sy * sy));
        lt += Q[11 + k].rgb * (spot * 1.4 + beam * 0.5); air += Q[11 + k].rgb * (beam * 0.45 + spot * 0.2);
    }
    c = lmul(c, float3(1.0 - Q[2].y * am) + lt * am);
    c = lglow(c, air * (0.6 * am));""") { qMovingHeads() },

        EffectType.LED_CURTAIN to port("""
    float cs = Q[2].x; float dr = Q[2].y; float pat = Q[2].z; float ph = Q[2].w;
    float gx = rl + (floor((X - rl) / cs) + 0.5) * cs; float gy = rt + (floor((Y - rt) / cs) + 0.5) * cs;
    float2 e = abs(float2(X - gx, Y - gy));
    float dt = sm(dr, dr * 0.4, Q[5].x < 0.5 ? length(e) : (Q[5].x < 1.5 ? max(e.x, e.y) : (e.x + e.y) * 0.75));
    float uu = (gx - rl) / rw; float vv = (gy - rt) / rh;
    float v = 0.0;
    if (pat < 0.5) v = 0.5 + 0.5 * sin(T * (uu * 1.5 + vv * 0.7 - ph));
    else if (pat < 1.5) v = 0.5 + 0.5 * cos(T * (length(float2(gx - Q[3].y, gy - Q[3].z)) / mn * 2.0 - ph));
    else if (pat < 2.5) { float f = fract(uu + vv * 0.3 - ph); v = f * f * f; }
    else if (pat < 3.5) {
        float column = floor((X - rl) / cs);
        float lvl = 0.5 + 0.3 * sin(T * ph + column * 0.9) + 0.18 * sin(T * 2.0 * ph + column * 2.3);
        v = sm(1.0 - lvl - 0.03, 1.0 - lvl + 0.03, vv);
    } else {
        float ax = gx - Q[3].y; float ay = gy - Q[3].z;
        v = 0.5 + 0.5 * cos(T * (atan(ay, ax + 0.0001) / T * 3.0 + length(float2(ax, ay)) / mn * 2.0 - ph));
    }
    float3 l = Q[3].x > 0.5 ? hsv2rgb(fract(uu * 0.3 + vv * 0.5 + Q[3].w), 0.8, 1.0) : Q[4].rgb;
    float back = 1.0 - c.a;
    c = lglow(c, l * ((dt * v + v * 0.08) * am * back));
    c = lmul(c, float3(1.0 - 0.3 * am) + l * (v * 0.45 * am));""") { qLedCurtain() },

        EffectType.FOOTLIGHTS to port("""
    float br = Q[2].z; float spc = Q[2].w;
    float sum = 0.0; float bulbs = 0.0;
    for (int k = 0; k < 12; k++) {
        if (float(k) >= Q[2].x) break;
        float dx = X - (rl + (float(k) + 0.5) * spc); float dy = max(0.0, (Q[16].y - Y) * Q[16].x); float fk = Q[4 + k].x;
        float sx = dx / (spc * 0.35 + dy * 0.45);
        sum += exp(-sx * sx) * exp(-dy / (rh * 0.55)) * fk;
        bulbs += sm(br, br * 0.3, length(float2(dx, dy - br * 0.6))) * fk;
    }
    float3 l = Q[3].rgb;
    c = lmul(c, float3(1.0 - Q[2].y * am) + l * (min(sum, 1.5) * 1.3 * am));
    c = lglow(c, l * ((sum * 0.12 + bulbs) * am));""") { qFootlights() },

        EffectType.BLINDERS to port("""
    float e = Q[2].y; float ps = Q[2].z;
    float glare = 0.0; float bulbs = 0.0;
    for (int k = 0; k < 4; k++) {
        if (float(k) >= Q[2].x) break;
        float dx = X - Q[4 + k].x; float dy = Y - Q[4 + k].y;
        if (abs(dx) < ps && abs(dy) < ps * 0.5) {
            float gx = fract((dx + ps) / (ps * 0.5)) - 0.5; float gy = fract((dy + ps * 0.5) / (ps * 0.5)) - 0.5;
            bulbs += sm(0.42, 0.25, length(float2(gx, gy)));
        }
        float gd = ps / (length(float2(dx, dy)) + ps); glare += gd * gd;
    }
    float3 l = Q[3].rgb;
    c = lmul(c, float3(1.0) + l * (e * 1.2 * am));
    c = lglow(c, l * ((bulbs * (0.2 + 0.8 * e) + glare * e * 0.9 + e * e * 0.35) * am));""") { qBlinders() },

        EffectType.PYRO_FLAMES to port("""
    float hmax = Q[2].y; float jw = Q[2].z; float sc = Q[2].w; float bot = Q[3].y;
    float vm = 0.0;
    for (int k = 0; k < 6; k++) {
        if (float(k) >= Q[2].x) break;
        float env = Q[4 + k].y;
        if (env <= 0.003) continue;
        float up = (bot - Y) / (hmax * (0.55 + 0.45 * env));
        if (up > 0.0 && up < 1.3) {
            float dx = (X - Q[4 + k].x) / (jw * (1.0 + up * 1.5));
            float f = (1.0 - dx * dx) - up * 0.75 + (wn(X / sc, Y / sc + Q[4 + k].z, sd + float(k)) - 0.5) * 0.9;
            vm = max(vm, clamp(f, 0.0, 1.0) * env);
        }
    }
    float g = Q[3].x * 1.1 * am; float amb = 1.0 - 0.3 * am;
    c = lmul(c, float3(amb + g, amb + 0.55 * g, amb + 0.2 * g));
    c = lover(c, fire15(vm), sm(0.0, 0.3, vm) * am);""") { qPyro() },

        // ---- lamps & glow ----
        EffectType.DESK_LAMP to port("""
    float dx = X - Q[2].x; float dy = Y - Q[2].y; float d = length(float2(dx, dy));
    float chh = Q[3].x; float hr = Q[3].w;
    float cone = sm(chh, chh + 0.025, (dx * Q[2].z + dy * Q[2].w) / max(d, 1.0)); float dd = d / Q[3].z;
    float li = cone / (1.0 + dd * dd);
    float3 l = Q[4].rgb;
    c = lmul(c, float3(1.0 - Q[3].y * am) + l * (li * 1.6 * am));
    c = lglow(c, l * ((li * 0.08 + sm(hr, hr * 0.55, d)) * am));""") { qDeskLamp() },

        EffectType.FRIDGE_LIGHT to port("""
    float o = Q[2].y; float side = Q[2].x;
    float e = side < 0.5 ? (rl + rw - X) / rw : (side < 1.5 ? (X - rl) / rw : (side < 2.5 ? (Y - rt) / rh : (rt + rh - Y) / rh));
    float yy = side < 1.5 ? (Y - rt) / rh : (X - rl) / rw;
    float li = o * exp(-e / (0.12 + 0.45 * o)) * sm(0.0, 0.12, yy) * sm(1.0, 0.85, yy) * Q[2].w;
    float3 l = Q[3].rgb;
    c = lmul(c, float3(1.0 - Q[2].z * am) + l * (li * 1.5 * am));
    c = lglow(c, l * (li * 0.15 * am));""") { qFridge() },

        EffectType.RING_LIGHT to port("""
    float br = Q[4].x; float3 l = Q[3].rgb;
    c = float4(c.rgb + (1.0 - c.rgb) * (0.18 * am * br), c.a);
    c = lmul(c, float3(1.0) + (l * 1.12 - 1.0) * (0.6 * am));
    float2 v = abs(float2(X - Q[2].x, Y - Q[2].y));
    float d = Q[4].y < 0.5 ? length(v) : (Q[4].y < 1.5 ? max(v.x, v.y) * 1.25 : (v.x + v.y) * 0.8);
    float dr = (d - Q[2].z) / Q[2].w;
    c = lglow(c, l * (exp(-dr * dr) * Q[3].w * am * br));""") { qRingLight() },

        EffectType.BUG_ZAPPER to port("""
    float zw = Q[2].z; float zh = Q[2].w; float e = Q[3].y; float3 l = Q[4].rgb;
    float dx = X - Q[2].x; float dy = Y - Q[2].y; float dd = length(float2(dx, dy)) / Q[3].z; float glow = 1.0 / (1.0 + dd * dd);
    float inside = sm(zw * 0.5, zw * 0.5 - 1.5, abs(dx)) * sm(zh * 0.5, zh * 0.5 - 1.5, abs(dy));
    float bars = 0.5 + 0.5 * cos(T * dx / (zw / 8.0)); float b2 = bars * bars; float body = b2 * b2 * 0.9 + 0.1;
    float k1 = glow * (0.8 + e * 1.5); float wk = e * 0.6 * glow;
    c = lmul(c, float3(1.0 - Q[3].x * am) + (l * k1 + wk) * am);
    c = lglow(c, (l * (glow * 0.15 + body * inside) + e * inside) * am);""") { qBugZapper() },

        EffectType.HEAT_LAMP to port("""
    float amp = Q[2].w; float lam = Q[3].x; float ph = Q[3].y; float br = Q[3].w;
    float hy = (Y - Q[2].y) / (rh * 0.5); float hz = 1.0 / (1.0 + hy * hy);
    float dxs = amp * hz * (sin(T * Y / lam + ph) + 0.5 * sin(T * Y / (lam * 0.37) - ph * 2.0));
    c = at(tr(x + dxs), y);
    float d = length(float2(X - Q[2].x, Y - Q[2].y)); float dd = d / Q[2].z; float li = 1.0 / (1.0 + dd * dd);
    float3 l = Q[4].rgb;
    c = lmul(c, float3(1.0 - Q[3].z * am) + l * (li * 1.5 * am));
    c = lglow(c, l * ((li * 0.18 + sm(br, br * 0.5, d)) * am));""") { qHeatLamp() },

        EffectType.STUDIO_LIGHTS to port("""
    if (c.a > 0.0) {
        float kx = Q[2].x; float ky = Q[2].y; float rd = Q[2].z;
        float kf = clamp(0.5 + 0.5 * ((X - Q[5].x) * kx + (Y - Q[5].y) * ky) / Q[5].z, 0.0, 1.0);
        c = lmul(c, float3(1.0) + (Q[5].w + Q[3].rgb * (0.85 * kf) - 1.0) * am);
        float a1 = at(tr(x - Q[6].x * rd), tr(y - Q[6].y * rd)).a;
        float a2 = at(tr(x - Q[6].x * rd * 0.5), tr(y - Q[6].y * rd * 0.5)).a;
        c = lglow(c, Q[4].rgb * (c.a * (1.0 - (a1 + a2) * 0.5) * Q[2].w * 1.2 * am));
    }""") { qStudio() },

        EffectType.FLUORESCENT to port("""
    float hl = Q[2].z; float lvl = Q[2].w; float th = Q[3].y;
    float li = 0.0; float gl = 0.0;
    for (int k = 0; k < 3; k++) {
        if (float(k) >= Q[2].x) break;
        float dx = max(0.0, abs(X - (rl + rw * (float(k) + 0.5) / Q[2].x)) - hl); float d = length(float2(dx, Y - Q[2].y)); float dd = d / (mn * 0.7);
        gl += sm(th, th * 0.3, d) + 0.35 * exp(-d / (mn * 0.05)); li += 1.0 / (1.0 + dd * dd);
    }
    float3 l = Q[4].rgb;
    c = lmul(c, float3(1.0 - Q[3].x * am) + l * (li * lvl * 1.2 * am));
    c = lsat(c, 1.0 - 0.3 * am);
    c = lglow(c, l * (gl * lvl * am));""") { qFluorescent() },

        EffectType.AQUARIUM_GLOW to port("""
    float sc = Q[2].y; float rip = Q[3].x;
    float side = Q[2].x;
    float e = side < 0.5 ? (X - rl) / rw : (side < 1.5 ? (rl + rw - X) / rw : (side < 2.5 ? (Y - rt) / rh : (rt + rh - Y) / rh));
    float li = exp(-e * 2.2);
    float ca = 1.0 - min(1.0, abs(wn(X / sc + Q[2].z, Y / sc + Q[2].w, sd) - 0.5) * 8.0); ca = ca * ca * ca;
    float3 l = Q[4].rgb;
    c = lmul(c, float3(1.0 - Q[3].y * am) + l * (li * (1.0 + rip * (ca * 1.2 - 0.3)) * 1.3 * am));
    c = lglow(c, l * (li * 0.12 * am * (0.6 + ca * rip)));""") { qAquarium() },

        // ---- sky & passing by ----
        EffectType.LEAF_SHADOWS to port("""
    float sc = Q[2].x;
    float sun = sm(0.5, Q[5].x, wn2(X / sc + Q[2].y, Y / sc + Q[2].z, sd));
    float3 sh = float3(1.0) + (Q[4].rgb * 0.6 - 1.0) * am; float3 su = float3(1.0) + (Q[3].rgb * 1.25 - 1.0) * am;
    c = lmul(c, mix(sh, su, sun));
    c = lglow(c, Q[3].rgb * (sun * 0.06 * am));""") { qLeafShadows() },

        EffectType.TREE_FLICKER to port("""
    float s = (X * Q[2].x + Y * Q[2].y) / Q[2].z + Q[2].w; float idx = floor(s); float f = s - idx; float nt = Q[3].y;
    float wid = Q[3].x * (0.6 + 0.3 * sin(T * idx * 3.0 / nt + sd) + 0.1 * sin(T * idx * 7.0 / nt + sd * 2.0));
    float shadow = sm(wid + 0.04 + Q[3].w, wid, f);
    if (Q[3].w > 0.0) shadow *= sm(0.0, Q[3].w, f);
    float3 su = float3(1.0) + (Q[4].rgb * 1.25 - 1.0) * am;
    c = lmul(c, mix(su, float3(1.0 - Q[3].z * am), shadow));
    c = lglow(c, Q[4].rgb * ((1.0 - shadow) * 0.05 * am));""") { qTreeFlicker() },

        EffectType.SUN_ON_WATER to port("""
    float sc = Q[2].x; float tx = Q[2].y; float ty = Q[2].z; float3 l = Q[3].rgb;
    float l1 = 1.0 - min(1.0, abs(wn2(X / sc + tx, Y / sc * 1.3 + ty, sd) - 0.5) * (9.0 / Q[3].w));
    float l2 = 1.0 - min(1.0, abs(wn(X / sc * 1.7 - tx, Y / sc * 2.1 + ty * 1.3, sd + 5.0) - 0.5) * (10.0 / Q[3].w));
    float k = (l1 * l1 * l1 + 0.6 * l2 * l2 * l2) * (0.35 + 0.65 * sm(rt, rt + rh, Y));
    c = lmul(c, float3(1.0) + (l * 0.9 - 1.0) * (0.35 * am) + l * (k * 0.9 * am));
    c = lglow(c, l * (k * 0.08 * am));""") { qSunOnWater() },

        EffectType.CURTAIN_GLOW to port("""
    float bil = Q[2].y; float ph = Q[2].z; float yy = (Y - rt) / rh;
    float fold = 0.5 + 0.5 * sin(T * (X - rl) / Q[2].x + bil * 2.2 * sin(PI * yy + ph) + bil * 0.8 * sin(T * yy * 1.5 - ph * 2.0));
    float f2 = fold * fold; float dw = length(float2(X - Q[3].x, Y - Q[3].y)) / Q[2].w; float win = 1.0 / (1.0 + dw * dw);
    float3 l = Q[4].rgb;
    c = lmul(c, float3(1.0 - 0.3 * am) + l * ((0.25 + 0.55 * f2) * (0.5 + 0.8 * win) * am));
    c = lglow(c, l * ((0.05 + 0.12 * f2) * win * am));""") { qCurtainGlow() },

        EffectType.NEON_WINDOW to port("""
    float bw = Q[3].y; float lvl = Q[3].z;
    float uu = (X - Q[2].x - (Y - Q[2].y) * Q[3].x) / Q[2].z; float vv = (Y - Q[2].y) / Q[2].w;
    float inside = sm(0.0, 0.03, uu) * sm(1.0, 0.97, uu) * sm(0.0, 0.03, vv) * sm(1.0, 0.97, vv);
    float bar = max(1.0 - sm(bw * 0.5, bw, abs(uu - 0.5)), 1.0 - sm(bw * 0.5, bw, abs(vv - 0.45)));
    float li = inside * (1.0 - bar); float3 l = Q[4].rgb;
    c = lmul(c, float3(1.0) + (float3(0.35, 0.4, 0.62) - 1.0) * (0.75 * am) + l * ((li * 1.1 + 0.2) * lvl * am));
    c = lglow(c, l * (li * 0.1 * lvl * am));""") { qNeonWindow() },

        EffectType.MORNING_MIST to port("""
    float sc = Q[2].x;
    float fd = Q[2].w * (0.35 + 0.65 * wn2(X / sc + Q[2].y, Y / (sc * 0.5) + Q[2].z, sd)) * (0.6 + 0.4 * sm(rt, rt + rh, Y));
    float dd = length(float2(X - Q[3].x, Y - Q[3].y)) / Q[3].z; float sun = 1.0 / (1.0 + dd * dd);
    float3 su = Q[4].rgb; float3 fc = Q[5].rgb;
    c = lmix(c, fc, fd * 0.6 * am);
    c = lmul(c, float3(1.0) + su * (sun * 0.5 * am));
    c = lover(c, fc, fd * 0.45 * am);
    c = lglow(c, su * (sun * 0.35 * am));""") { qMorningMist() },

        EffectType.STORM_LIGHT to port("""
    float sc = Q[2].x; float yy = (Y - rt) / rh;
    float cloud = wn2(X / sc + Q[2].y, Y / sc * 1.6 + Q[2].z, sd);
    float cl = sm(0.4, 0.7, cloud) * (1.0 - sm(0.0, 0.55, yy)); float s = 0.75 - (0.25 + 0.3 * cloud) * 0.4;
    c = lmul(c, float3(1.0) + (float3(0.86, 0.95, 0.62) * s - 1.0) * am);
    float dd = length(float2(X - Q[3].x, Y - Q[3].y)) / (mn * 0.45); float fl = Q[2].w / (1.0 + dd * dd);
    c = lmul(c, float3(1.0 + fl * 1.2 * am));
    c = lover(c, float3(0.18, 0.2, 0.22), cl * Q[3].z * am);
    c = lglow(c, float3(0.85, 0.9, 1.0) * (fl * (0.3 + cl) * 0.8 * am));""") { qStormLight() },

        // ---- flashes & alerts ----
        EffectType.FLASHBANG to port("""
    float e = Q[2].x; float e2 = Q[2].y;
    float4 gs = at(tr(x - Q[2].z), tr(y - Q[2].w));
    float gl = lum(gs.rgb) * gs.a;
    c = lsat(c, 1.0 - 0.7 * e2 * am);
    c = lglow(c, float3(0.95, 0.85, 1.0) * (gl * e2 * Q[3].x * 0.45 * am));
    c = lover(c, Q[4].rgb, e * am);""") { qFlashbang() },

        EffectType.ELECTRIC_SHOCK to port("""
    float win = Q[2].x; float flip = Q[2].y; float ns = Q[4].z; float3 l = Q[3].rgb;
    float vig = vig15(X, Y, 0.3, 0.85); float edge = vig15(X, Y, Q[4].w, 1.05);
    float ar = 1.0 - min(1.0, abs(wn(X / ns + Q[2].z, Y / ns + Q[2].w, sd) - 0.5) * 14.0);
    c = float4(mix(c.rgb, 1.0 - c.rgb, flip * am * 0.9), c.a);
    c = lmul(c, float3(1.0) + (l * 1.3 - 1.0) * (0.6 * flip + 0.35 * win * am * (1.0 - flip)));
    c = lglow(c, l * ((vig * 0.45 + ar * ar * edge * 1.2) * win * am) + 0.25 * win * flip * am);""") { qShock() },

        EffectType.POISONED to port("""
    float amp = Q[2].x; float lam = Q[2].y; float ph = Q[2].z; float3 l = Q[3].rgb;
    float ox = amp * sin(T * Y / lam + ph); float oy = amp * 0.6 * cos(T * X / (lam * 1.3) + ph);
    c = at(tr(x + ox), tr(y + oy));
    float vig = vig15(X, Y, Q[4].z, 1.05);
    c = lsat(c, 1.0 - Q[4].w * am);
    c = lmul(c, float3(1.0) + (0.6 + l * 0.6 - 1.0) * (0.6 * am));
    c = lglow(c, l * (vig * (0.35 + 0.5 * Q[2].w) * am));""") { qPoisoned() },

        EffectType.FREEZING to port("""
    float grow = Q[2].x; float reach = Q[2].y; float sc = Q[2].z; float on = sm(0.0, 0.05, reach); float m = grow * am;
    float e = min(min(X - rl, rl + rw - X) / rw, min(Y - rt, rt + rh - Y) / rh);
    float cr = 1.0 - min(1.0, abs(wn(X / (sc * 0.35), Y / (sc * 0.35), sd + 3.0) - 0.5) * 6.0); cr = cr * cr;
    float fv = e + (wn2(X / sc, Y / sc, sd) - 0.5) * 0.12;
    float frost = sm(reach, reach - 0.05, fv) * on;
    c = lsat(c, 1.0 - 0.5 * m);
    c = lmul(c, float3(1.0 - 0.2 * m, 1.0 - 0.08 * m, 1.0 + 0.1 * m));
    c = lover(c, mix(Q[3].rgb, float3(1.0), cr), frost * (0.55 + 0.4 * cr));
    float de = (fv - reach) / 0.015;
    c = lglow(c, float3(0.7, 0.9, 1.0) * (exp(-de * de) * 0.6 * grow * on));""") { qFreezing() },

        EffectType.HEALING to port("""
    float nc = Q[2].x; float sz = Q[2].y; float pu = Q[2].z; float cw = rw / nc; float3 l = Q[3].rgb;
    float ci = floor((X - rl) / cw); float spk = 0.0; float core = 0.0;
    for (int k = 0; k < 16; k++) {
        if (float(k) >= nc) break;
        if (float(k) == ci) {
            float pr = fract(Q[5 + k].x + Q[2].w); float jx = rl + (float(k) + 0.5 + Q[5 + k].y * 0.3) * cw; float yk = rt + rh * 1.1 - pr * rh * 1.2;
            float dx = abs(X - jx); float dy = abs(Y - yk); float fade = sin(PI * pr);
            float co = sm(sz, 0.0, length(float2(dx, dy)));
            float crs = sm(sz * 2.2, 0.0, dx) * sm(sz * 0.35, 0.0, dy) + sm(sz * 0.35, 0.0, dx) * sm(sz * 2.2, 0.0, dy);
            spk = (co + crs * 0.7) * fade; core = co * fade;
        }
    }
    float vig = vig15(X, Y, 0.45, 1.05);
    c = lmul(c, float3(1.0) + l * ((0.2 + 0.25 * pu) * am));
    c = lglow(c, (l * (vig * (0.25 + 0.35 * pu) + spk) + core * 0.5) * am);""") { qHealing() },

        EffectType.WARNING_BEACON to port("""
    float dx = X - Q[2].x; float dy = Y - Q[2].y; float d = length(float2(dx, dy)); float face = Q[2].w; float dr = Q[3].y;
    float turned = cos(atan(dy, dx + 1e-4) - Q[2].z); float cb = Q[3].z > 0.5 ? abs(turned) : max(0.0, turned); float c2 = cb * cb; float dd = d / (mn * 1.2);
    float li = c2 * c2 * c2 / (1.0 + dd * dd);
    float dome = sm(dr, dr * 0.6, d) * (0.5 + 0.5 * max(face, cb));
    float3 l = Q[4].rgb;
    c = lmul(c, float3(1.0 - Q[3].x * am) + l * ((li * 1.6 + face * 0.35) * am));
    c = lglow(c, l * ((li * 0.18 + dome) * am));""") { qBeacon() },

        EffectType.OVERHEAT to port("""
    float heat = Q[2].x; float amp = Q[2].y; float lam = Q[2].z; float ph = Q[2].w; float m = heat * am;
    float dx = amp * sin(T * Y / lam + ph); float dy = amp * 0.5 * sin(T * X / (lam * 1.7) + ph * 0.5);
    c = at(tr(x + dx), tr(y + dy));
    float vig = vig15(X, Y, 0.4, 1.05); float fm = Q[4].w;
    if (fm > 3.5) vig = sm(0.3, 1.05, (X - rl) / rw);
    else if (fm > 2.5) vig = sm(0.3, 1.05, 1.0 - (X - rl) / rw);
    else if (fm > 1.5) vig = sm(0.3, 1.05, 1.0 - (Y - rt) / rh);
    else if (fm > 0.5) vig = sm(0.3, 1.05, (Y - rt) / rh);
    c = lmul(c, float3(1.0 + 0.15 * m, 1.0 - 0.15 * m, 1.0 - 0.3 * m));
    c = lglow(c, Q[3].rgb * (vig * heat * (0.6 + 0.4 * Q[4].z) * am));""") { qOverheat() },
    )
}
