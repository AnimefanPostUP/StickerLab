package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType

/** Matching AGSL GPU shader ports for the distance-field edge effects in `ext/EdgePassFx.kt`. */
object GpuEdgePassPorts {
    val DIST: Map<EffectType, DistPort> = mapOf(
        EffectType.CHROME_RIM to edge4("""
    float wd = A.x;
    float cov = clamp(wd - sd + 0.5, 0.0, 1.0) * clamp(sd + wd * 0.25 + 0.5, 0.0, 1.0);
    if (cov <= 0.0) return half4(s);
    float u0 = clamp((sd + wd * 0.2) / (wd * 1.2), 0.0, 1.0);
    float arch = sin(u0 * 3.14159);
    float2 gr = grd(x, y, 1.5);
    float gm = max(0.001, length(gr));
    float nx = gr.x / gm; float ny = gr.y / gm;
    float ry = ny * (0.45 + 0.75 * B.z) + (u0 - 0.5) * (1.6 * B.z + 0.4);
    float hz = sm(-0.18, 0.18, ry);
    float4 env = mix(c2, c3, hz);
    float4 rim = mix(env, c1, 0.55 + 0.45 * B.y);
    float band = exp(-(ry / 0.13) * (ry / 0.13));
    rim.rgb = mix(rim.rgb, float3(0.078, 0.094, 0.141), band * 0.65 * B.x);
    float spec = max(0.0, nx * A.y + ny * A.z);
    float sweepD = fract(turns4(x, y) - A.w);
    float wrap = min(sweepD, 1.0 - sweepD);
    float sweep = exp(-(wrap / 0.09) * (wrap / 0.09)) * B.x;
    rim = addc(rim, (arch * 0.28 + spec * spec * 0.55 + sweep * 0.75) * amt);
    rim.rgb = mix(rim.rgb, float3(0.094, 0.11, 0.149), line4(sd - wd + 0.7, 0.65) * 0.55);
    return half4(ov(s, k4(rim, cov * amt)));""") { planChromeRim() },

        EffectType.SCALLOP_OUTLINE to edge4("""
    float wd = A.x; float amp = A.y; float count = A.z;
    float q = abs(fract(turns4(x, y) * count - A.w) - 0.5) * 2.0;
    float wave = B.z > 0.5 ? 1.0 - q : cos(q * 1.5708);
    float edgeD = wd + amp * wave;
    float cov = clamp(edgeD - sd + 0.5, 0.0, 1.0);
    float sh = sm(edgeD + 3.0, edgeD - 2.5, sdf(x - wd * 0.22, y - wd * 0.35)) * 0.4 * B.y;
    float stRing = line4(sd - wd * 0.55, max(0.6, wd * 0.08)) * sm(0.45, 0.5, abs(fract(turns4(x, y) * count * 2.0 - A.w) - 0.5)) * B.x;
    float4 body = float4(mix(c1.rgb, c2.rgb, clamp(stRing, 0.0, 1.0)), c1.a);
    float4 outC = ov(s, k4(body, cov * amt));
    return half4(ov(outC, float4(0.0, 0.0, 0.0, clamp(sh * clamp(sd + 0.5, 0.0, 1.0), 0.0, 1.0))));""") { planScallop() },

        EffectType.BURN_RIM to edge4("""
    float wd = A.x; float jag = A.y; float sc = A.z;
    float n1 = gnoise(x / sc, y / sc, 2.0);
    float n2 = gnoise(x / (sc * 0.42), y / (sc * 0.42), 5.0);
    float wob = ((n1 - 0.5) * 1.4 + (n2 - 0.5) * 0.6) * jag;
    float d = sd + wob;
    float rimEdge = wd * 0.55;
    float charBand = sm(rimEdge + wd * 0.35, rimEdge - wd * 0.65, d) * clamp(d + wd * 0.55, 0.0, 1.0);
    float alphaOut = B.z > 0.5 ? clamp(0.5 - (d - rimEdge), 0.0, 1.0) : 1.0;
    float charAmt = sm(rimEdge - wd * 0.5, rimEdge, d) * B.y * amt;
    float emberDist = abs(d - (rimEdge - wd * 0.18));
    float pulseN = 0.65 + 0.35 * sin(T * (A.w + n1 * 2.0));
    float ew = max(1.2, wd * 0.18);
    float cw = max(0.8, wd * 0.08);
    float ember = exp(-(emberDist / ew) * (emberDist / ew)) * B.x * pulseN * amt;
    float core = exp(-(emberDist / cw) * (emberDist / cw)) * B.x * pulseN * amt;
    float4 o = mixr(s, c1.rgb, charAmt * clamp(charBand * 1.4, 0.0, 1.0));
    o = mixr(o, c2.rgb, clamp(ember, 0.0, 1.0));
    o = mixr(o, c3.rgb, clamp(core * 0.85, 0.0, 1.0));
    if (B.z > 0.5) return half4(o * alphaOut);
    float4 outer = float4(mix(c1.rgb, c2.rgb, clamp(ember, 0.0, 1.0)), 1.0);
    float oc = clamp(rimEdge - d + 0.5, 0.0, 1.0) * clamp(sd + 0.5, 0.0, 1.0) * B.y * amt;
    return half4(ov(o, k4(outer, oc)));""") { planBurnRim() },

        EffectType.HOLO_RIM to edge4("""
    float wd = A.x; float cyc = A.y; float ph = A.z; float glow = A.w;
    float d = sd - B.z;
    float body = clamp(wd - d + 0.5, 0.0, 1.0) * clamp(d + wd * 0.2 + 0.5, 0.0, 1.0);
    float halo = d > wd ? exp(-(d - wd) / max(1.5, wd * 0.55)) * glow * win4(sd) : 0.0;
    float a = max(body, halo) * amt;
    if (a <= 0.0) return half4(s);
    float hue = fract(turns4(x, y) * cyc - ph + d / max(1.0, wd * 1.4) * B.x);
    float3 rainbow = hsv2rgb(hue, 0.35 + 0.65 * B.y, 1.0);
    float3 foil = mix(rainbow, c1.rgb, 0.22);
    float sq = (fract(turns4(x, y) * cyc * 2.0 + ph * 2.0) - 0.5) / 0.08;
    float spark = exp(-(sq * sq)) * B.x * 0.55;
    float4 lit = float4(clamp(foil + spark, float3(0.0), float3(1.0)), 1.0);
    return half4(ov(s, k4(lit, a)));""") { planHoloRim() },

        EffectType.WAX_SEAL_RIM to edge4("""
    float wd = A.x; float lx = A.y; float ly = A.z;
    float ang = turns4(x, y) * T;
    float wob = (sin(ang * 5.0 + 0.4) * 0.45 + sin(ang * 9.0 + 1.8) * 0.25 + sin(ang * 3.0 + 2.6) * 0.3) * wd * 0.38 * B.x;
    float edge = wd + wob;
    float cov = clamp(edge - sd + 0.5, 0.0, 1.0);
    if (cov <= 0.0) {
        float sh = sm(edge + 3.5, edge - 2.0, sdf(x - wd * 0.18, y - wd * 0.26)) * 0.42 * amt;
        return half4(ov(s, float4(0.0, 0.0, 0.0, clamp(sh, 0.0, 1.0))));
    }
    float lipPos = (sd - (edge - wd * 0.36)) / max(1.0, wd * 0.36);
    float lip = exp(-(lipPos * lipPos) * 1.4);
    float2 gr = grd(x, y, 2.0);
    float gm = max(0.001, length(gr));
    float nx = gr.x / gm; float ny = gr.y / gm;
    float diff = nx * lx + ny * ly;
    float innerRing = line4(sd - wd * 0.24, max(0.9, wd * 0.08)) * B.y;
    float3 wax = mix(c1.rgb, c2.rgb, clamp(-diff * 0.45 + (1.0 - lip) * 0.12, 0.0, 1.0));
    wax = clamp(wax + (max(0.0, diff) * 0.24 * (0.4 + 0.6 * lip) + innerRing * 0.25) * amt, float3(0.0), float3(1.0));
    float d4 = max(0.0, diff);
    float gloss = d4 * d4 * d4 * d4 * B.z * lip * 0.65 * amt;
    wax = clamp(wax + gloss, float3(0.0), float3(1.0));
    return half4(ov(s, k4(float4(wax, 1.0), cov * amt)));""") { planWaxSealRim() },
    )
}
