package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType

/**
 * Matching AGSL GPU shader ports for the 8 distance-field edge effects in `ext/EdgePassFx2.kt`
 * (NOT YET WIRED into GpuPasses.EXTRA_DIST).
 */
object GpuEdgePassPorts2 {
    val DIST: Map<EffectType, DistPort> = mapOf(
        EffectType.VELVET_RIM to edge4("""
    float wd = A.x;
    float cov = clamp(wd - sd + 0.5, 0.0, 1.0) * clamp(sd + wd * 0.2 + 0.5, 0.0, 1.0);
    if (cov <= 0.0) return half4(s);
    float u0 = clamp((sd + wd * 0.15) / (wd * 1.15), 0.0, 1.0);
    float2 gr = grd(x, y, 1.5);
    float gm = max(0.001, length(gr));
    float f = (gr.x * A.y + gr.y * A.z) / gm;
    float af = 1.0 - abs(f);
    float rimLit = af * af * B.x;
    float nap = (gnoise(x / 3.2, y / 3.2, 2.0) - 0.5) * 0.18 * B.y;
    float pulse = sp == 0.0 ? 1.0 : 0.85 + 0.15 * sin(T * A.w);
    float4 v = mix(c1, c2, clamp(rimLit * pulse + (1.0 - u0) * 0.15, 0.0, 1.0));
    v = addc(v, nap * amt);
    v.rgb = mix(v.rgb, float3(0.078, 0.047, 0.078), line4(sd - wd + 0.8, 0.7) * 0.45 * B.z);
    return half4(ov(s, k4(v, cov * amt)));""") { planVelvetRim() },

        EffectType.DOUBLE_NEON_RIM to edge4("""
    float gap = A.x; float lw = A.y; float glow = A.z;
    float d1 = abs(sd - lw * 0.7);
    float d2 = abs(sd - (gap + lw * 1.4));
    float cw = max(0.7, lw * 0.48);
    float hw = max(1.4, lw * 1.85);
    float core1 = exp(-(d1 / cw) * (d1 / cw));
    float core2 = exp(-(d2 / cw) * (d2 / cw));
    float halo1 = exp(-(d1 / hw) * (d1 / hw)) * glow * win4(sd);
    float halo2 = exp(-(d2 / hw) * (d2 / hw)) * glow * win4(sd);
    float ang = turns4(x, y);
    float ch1 = 1.0 - B.x * 0.55 * (0.5 + 0.5 * sin(T * (ang * 2.0 - A.w)));
    float ch2 = 1.0 - B.x * 0.55 * (0.5 + 0.5 * sin(T * (ang * 2.0 + A.w)));
    float a1 = clamp((core1 + halo1 * 0.55) * ch1, 0.0, 1.0) * amt;
    float a2 = clamp((core2 + halo2 * 0.55) * ch2, 0.0, 1.0) * amt;
    float4 t1 = addc(c1, core1 * 0.65);
    float4 t2 = addc(c2, core2 * 0.65);
    return half4(ov(ov(s, k4(t1, a1)), k4(t2, a2)));""") { planDoubleNeonRim() },

        EffectType.CRYSTAL_BEVEL_RIM to edge4("""
    float wd = A.x; float n = A.y;
    float cov = clamp(wd - sd + 0.5, 0.0, 1.0) * clamp(sd + wd * 0.2 + 0.5, 0.0, 1.0);
    if (cov <= 0.0) return half4(s);
    float v = turns4(x, y) * n;
    float f = fract(v) - 0.5;
    float idx = floor(v) / n;
    float lit = cos(T * (idx - A.z));
    float hue = fract(idx * 2.0 + A.z);
    float3 prismCol = hsv2rgb(hue, 0.55 * A.w, 1.0);
    float4 crys = float4(mix(c1.rgb, prismCol, 0.55 * A.w), 1.0);
    crys = addc(crys, (lit * 0.3 + (0.5 - abs(f)) * 0.38 * B.x) * amt);
    crys = addc(crys, line4(sd - wd * 0.5, 0.65) * 0.38 * B.x * amt);
    crys = addc(crys, line4((0.5 - abs(f)) * 12.0, 0.5) * 0.25 * B.x * amt);
    return half4(ov(s, k4(crys, cov * amt)));""") { planCrystalBevelRim() },

        EffectType.WOOD_FRAME_RIM to edge4("""
    float wd = A.x; float sc = A.y;
    float cov = clamp(wd - sd + 0.5, 0.0, 1.0) * clamp(sd + wd * 0.15 + 0.5, 0.0, 1.0);
    if (cov <= 0.0) return half4(s);
    float u0 = clamp((sd + wd * 0.1) / (wd * 1.1), 0.0, 1.0);
    float ring = 0.5 + 0.5 * sin((sd / max(1.0, wd * 0.22) + gnoise(x / sc, y / sc, 3.0) * 3.5) * T * 0.35);
    float4 wdCol = mix(c1, c2, ring * (0.45 + 0.55 * B.y));
    float2 gr = grd(x, y, 1.5);
    float diff = (gr.x * A.z + gr.y * A.w) / max(0.001, length(gr));
    wdCol = addc(wdCol, (diff * 0.26 * B.x - (1.0 - sin(u0 * 3.14159)) * 0.18 * B.x) * amt);
    wdCol.rgb = mix(wdCol.rgb, c2.rgb, line4(sd - wd + 0.8, 0.7) * 0.65);
    return half4(ov(s, k4(wdCol, cov * amt)));""") { planWoodFrameRim() },

        EffectType.FROST_CREEP_RIM to edge4("""
    float d = -sd; float sc = A.y;
    float n1 = gnoise(x / sc, y / sc, 4.0);
    float n2 = gnoise(x / (sc * 0.45), y / (sc * 0.45), 8.0);
    float edge = A.x * (0.45 + 0.85 * n1 + 0.3 * n2);
    float frost = sm(edge + 2.5, edge - 3.5, d) * clamp(sd + edge + 0.5, 0.0, 1.0);
    if (d < -A.x * 0.25) return half4(s);
    float outer = clamp(B.x * 4.0 - sd + 0.5, 0.0, 1.0) * clamp(sd + 0.5, 0.0, 1.0);
    float4 col = mix(c2, c1, clamp(n1 * 0.7 + 0.3, 0.0, 1.0));
    float spk = n2 > 0.79 ? (n2 - 0.79) / 0.21 * A.w * (0.5 + 0.5 * sin(T * (A.z * 2.0 + n1 * 5.0))) : 0.0;
    float4 iceCol = addc(col, spk * 0.9);
    if (sd > 0.0) return half4(ov(s, k4(iceCol, outer * 0.7 * amt)));
    return half4(mixr(s, iceCol.rgb, clamp(frost * 0.85, 0.0, 1.0) * amt));""") { planFrostCreepRim() },

        EffectType.CARBON_EDGE_RIM to edge4("""
    float wd = A.x; float cell = A.y;
    float cov = clamp(wd - sd + 0.5, 0.0, 1.0) * clamp(sd + wd * 0.15 + 0.5, 0.0, 1.0);
    if (cov <= 0.0) return half4(s);
    float gx = floor(x / cell); float gy = floor(y / cell);
    float tw = mod(gx + gy, 4.0);
    float f = tw < 2.0 ? fract(x / cell) : fract(y / cell);
    float wv = sin(f * 3.14159);
    float4 cb = mix(c1, c2, wv * (0.45 + 0.4 * (tw < 2.0 ? 1.0 : 0.5)));
    float swD = fract(turns4(x, y) - A.z);
    float wrap = min(swD, 1.0 - swD);
    float glint = exp(-(wrap / 0.1) * (wrap / 0.1)) * A.w;
    cb = addc(cb, glint * 0.55 * amt);
    cb.rgb = mix(cb.rgb, c3.rgb, line4(sd - wd + 0.8, 0.7) * B.x);
    return half4(ov(s, k4(cb, cov * amt)));""") { planCarbonEdgeRim() },

        EffectType.CONFETTI_RIM to edge4("""
    float wd = A.x; float cell = A.y;
    float cov = clamp(wd - sd + 0.5, 0.0, 1.0);
    if (cov <= 0.0) return half4(s);
    float ix = floor(x / cell); float iy = floor(y / cell);
    float h1 = ghash(ix, iy, 1.0); float h2 = ghash(ix, iy, 2.0);
    float d = length(float2(x + 0.5 - (ix + 0.5) * cell, y + 0.5 - (iy + 0.5) * cell));
    float hit = h1 < A.w ? clamp(cell * 0.36 - d + 0.5, 0.0, 1.0) : 0.0;
    float3 confCol = hsv2rgb(fract(h2 + A.z), 0.85, 1.0);
    float4 body = float4(mix(c1.rgb, confCol, hit), 1.0);
    body.rgb = mix(body.rgb, float3(0.133, 0.133, 0.165), line4(sd - wd + 0.7, 0.65) * B.x);
    return half4(ov(s, k4(body, cov * amt)));""") { planConfettiRim() },

        EffectType.RADAR_RING_RIM to edge4("""
    float wd = A.x; float ph = A.y; float tail = A.z; float rings = A.w;
    float inBand = clamp(wd - sd + 0.5, 0.0, 1.0) * clamp(sd + 0.5, 0.0, 1.0);
    if (inBand <= 0.0) return half4(s);
    float back = fract(ph - turns4(x, y));
    float sweep = exp(-(back / tail) * 2.4);
    float edge = line4(sd - wd + 0.8, 0.8);
    float inner = line4(sd - wd * 0.5, 0.6) * rings * 0.75;
    float alpha = clamp(max(edge * 0.85, max(inner, sweep * 0.78)) * inBand, 0.0, 1.0) * amt;
    float4 lit = addc(c1, exp(-(back / 0.03) * (back / 0.03)) * 0.55);
    return half4(ov(s, k4(lit, alpha)));""") { planRadarRingRim() },
    )
}
