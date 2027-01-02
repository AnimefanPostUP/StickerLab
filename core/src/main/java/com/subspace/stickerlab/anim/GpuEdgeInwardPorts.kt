package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType

/** Matching AGSL GPU ports for the 20 inward-moving edge effects in `ext/EdgeInwardFx.kt`. */
object GpuEdgeInwardPorts {
    private fun inw(body: String): DistPort = edge4("""
    float d = -sd;
    if (s.a <= 0.0 || d < 0.0) return half4(s);
    float wd = A.x;
    float band = sm(wd + 2.0, wd * 0.55, d) * clamp(d + 0.5, 0.0, 1.0);
$body""") { planInward() }

    val DIST: Map<EffectType, DistPort> = mapOf(
        EffectType.INWARD_RIPPLE to inw("""
    float q = 0.5 + 0.5 * sin(T * (d / max(2.0, wd / A.w) - A.y));
    if (B.w != 1.0) { q = pow(max(q, 0.0001), 1.0 / B.w); }
    return half4(mixr(s, c1.rgb, q * band * amt));"""),

        EffectType.INWARD_GLOW_SWEEP to inw("""
    float gw = max(2.0, wd * (0.18 + 0.25 * A.z));
    float dist = abs(d - (B.z * (wd + 4.0 * gw) - 2.0 * gw));
    float g = exp(-(dist / gw) * (dist / gw)) * band;
    return half4(mixr(s, mix(c1.rgb, c2.rgb, clamp(d / wd, 0.0, 1.0)), g * amt));"""),

        EffectType.INWARD_SCAN_RING to inw("""
    float hw = max(1.0, wd * 0.08) * B.w;
    float ln = line4(d - (B.z * (wd + 2.0 * hw + 1.0) - hw - 0.5), hw) * sm(wd, wd * 0.7, d);
    return half4(mixr(s, c1.rgb, ln * amt));"""),

        EffectType.INWARD_FROST_BITE to inw("""
    float w2 = wd * (0.55 + 0.45 * sin(T * A.y));
    float sc = max(3.0, 8.0 * B.x);
    float nz = gnoise(x / sc, y / sc, 4.0);
    float edge = w2 * (0.4 + 0.8 * nz);
    float f = sm(edge + 2.0, edge - 3.0, d);
    return half4(mixr(s, mix(c2.rgb, c1.rgb, nz), f * amt));"""),

        EffectType.INWARD_SHADOW_CREEP to inw("""
    float w2 = wd * (0.65 + 0.35 * sin(T * A.y));
    float sh = sm(w2, 0.0, d) * (0.65 + 0.35 * B.y);
    return half4(mixr(s, c1.rgb, sh * amt));"""),

        EffectType.INWARD_RAINBOW_BANDS to inw("""
    float hue = fract(d / max(3.0, wd / A.w) - A.y);
    return half4(mixr(s, hsv2rgb(hue, 0.85, 1.0), band * 0.85 * amt));"""),

        EffectType.INWARD_PLASMA_VEINS to inw("""
    float sc = max(3.0, 10.0 * B.x);
    float ox = 1.5 * cos(T * A.y); float oy = 1.5 * sin(T * A.y);
    float n1 = gnoise(x / sc + ox, y / sc + oy, 3.0);
    float n2 = gnoise(x / sc - oy, y / sc + ox, 7.0);
    float fade = sm(wd, 0.0, d) * clamp(d + 0.5, 0.0, 1.0);
    float v = abs(n1 - n2) / 0.08;
    float vein = exp(-(v * v));
    return half4(mixr(s, mix(c1.rgb, c2.rgb, vein), vein * fade * amt));"""),

        EffectType.INWARD_HEAT_BURN to inw("""
    float sc = max(3.0, 9.0 * B.x);
    float nz = gnoise(x / sc, y / sc, 2.0);
    float front = wd * (0.4 + 0.6 * nz) * (0.7 + 0.3 * sin(T * A.y));
    float ew = max(1.5, wd * 0.14);
    float ember = exp(-((d - front) / ew) * ((d - front) / ew));
    float ch = sm(front + 2.0, front - 2.0, d) * 0.65;
    float4 o = mixr(s, float3(0.102, 0.071, 0.055), ch * amt);
    return half4(mixr(o, mix(c1.rgb, c2.rgb, ember), ember * amt));"""),

        EffectType.INWARD_HALFTONE_FADE to inw("""
    float cell = max(3.0, 7.0 * B.x);
    float cx0 = (floor(x / cell) + 0.5) * cell;
    float cy0 = (floor(y / cell) + 0.5) * cell;
    float dist = length(float2(x + 0.5 - cx0, y + 0.5 - cy0));
    float dens = clamp(1.0 - d / wd, 0.0, 1.0) * (0.75 + 0.25 * sin(T * A.y));
    float dotC = clamp(cell * 0.45 * dens - dist + 0.5, 0.0, 1.0);
    return half4(mixr(s, c1.rgb, dotC * amt));"""),

        EffectType.INWARD_GOLD_LEAF to inw("""
    float sc = max(3.0, 7.0 * B.x);
    float nz = gnoise(x / sc, y / sc, 5.0);
    float cov = sm(wd * nz, wd * nz - 2.0, d) * sm(0.35, 0.55, nz);
    float glint = 0.5 + 0.5 * sin(T * (turns4(x, y) * 2.0 - A.y));
    return half4(mixr(s, mix(c1.rgb, c2.rgb, glint), cov * amt));"""),

        EffectType.INWARD_NEON_ECHO to inw("""
    float q = fract(d / max(3.0, wd / A.w) - A.y);
    float ln = exp(-((q - 0.5) / (0.16 * B.w)) * ((q - 0.5) / (0.16 * B.w)));
    return half4(mixr(s, mix(c1.rgb, c2.rgb, clamp(d / wd, 0.0, 1.0)), ln * band * amt));"""),

        EffectType.INWARD_INK_BLEED to inw("""
    float w2 = wd * (0.6 + 0.4 * sin(T * A.y));
    float sc = max(3.0, 11.0 * B.x);
    float nz = gnoise(x / sc, y / sc, 9.0);
    float ink = sm(w2 * (0.3 + 0.9 * nz), w2 * (0.3 + 0.9 * nz) - 3.0, d);
    return half4(mixr(s, c1.rgb, ink * 0.85 * amt));"""),

        EffectType.INWARD_PIXEL_DISSOLVE to inw("""
    float cell = max(3.0, 6.0 * B.x);
    float ix = floor(x / cell); float iy = floor(y / cell);
    float h = ghash(ix, iy, 1.0);
    float reach = wd * (0.4 + 0.8 * h) * (0.7 + 0.3 * sin(T * (A.y + h)));
    float hit = d < reach ? 1.0 : 0.0;
    return half4(mixr(s, mix(c1.rgb, c2.rgb, h), hit * 0.85 * amt));"""),

        EffectType.INWARD_HOLO_FOIL to inw("""
    float hue = fract(turns4(x, y) * 2.0 + d / max(4.0, wd) - A.y);
    return half4(mixr(s, hsv2rgb(hue, 0.7, 1.0), band * 0.75 * amt));"""),

        EffectType.INWARD_ZEBRA_PULSE to inw("""
    float q = fract(d / max(3.0, wd / A.w) - A.y);
    float st = q < min(0.95, 0.5 * B.w) ? 1.0 : 0.0;
    return half4(mixr(s, st > 0.5 ? c1.rgb : c2.rgb, band * amt));"""),

        EffectType.INWARD_ACID_ETCH to inw("""
    float sc = max(3.0, 8.0 * B.x);
    float nz = gnoise(x / sc, y / sc, 6.0);
    float f = wd * (0.45 + 0.65 * nz) * (0.7 + 0.3 * sin(T * A.y));
    float rw = max(1.5, wd * 0.15);
    float rim = exp(-((d - f) / rw) * ((d - f) / rw));
    float dk = sm(f + 2.0, f - 2.0, d) * 0.6;
    return half4(mixr(mixr(s, c2.rgb, dk * amt), c1.rgb, rim * amt));"""),

        EffectType.INWARD_VELVET_SHADE to inw("""
    float u = clamp(d / wd, 0.0, 1.0);
    float pulse = 0.75 + 0.25 * sin(T * A.y);
    float v = sin(u * 3.14159) * sm(wd, 0.0, d) * pulse;
    return half4(mixr(s, mix(c1.rgb, c2.rgb, 1.0 - u), v * 0.85 * amt));"""),

        EffectType.INWARD_SPARKLE_DUST to inw("""
    float cell = max(3.0, 6.0 * B.x);
    float ix = floor(x / cell); float iy = floor(y / cell);
    float h = ghash(ix, iy, 4.0);
    float tw = h > 0.72 ? (0.5 + 0.5 * sin(T * (A.y + h * 3.0))) : 0.0;
    return half4(mixr(s, mix(c2.rgb, c1.rgb, tw), tw * sm(wd, 0.0, d) * clamp(d + 0.5, 0.0, 1.0) * amt));"""),

        EffectType.INWARD_SONAR_IMPLODE to inw("""
    float q = fract(d / max(3.0, wd / A.w) - A.y);
    float ring = exp(-((q - 0.5) / (0.12 * B.w)) * ((q - 0.5) / (0.12 * B.w)));
    return half4(mixr(s, c1.rgb, ring * band * amt));"""),

        EffectType.INWARD_CHROME_BEVEL to inw("""
    float u = clamp(d / wd, 0.0, 1.0);
    float b = sm(wd, 0.0, d);
    float hz = 0.5 + 0.5 * sin(u * 3.14159 * 2.0 - A.y * T + turns4(x, y) * T);
    return half4(mixr(s, mix(c2.rgb, c1.rgb, hz), b * 0.85 * amt));"""),
    )
}
