package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType

/**
 * Ports for [GpuRecolors]: the camera filters of GenFx18.kt. All share one body, [CamLooks.grade]
 * step for step; each sets its own look's values. The grain is a float hash (the CPU's is an int
 * hash): the same kind of grain, not the same pattern.
 */
object GpuRecolorsCam {
    private const val DECL = """
uniform float4 D;  // shadow tint rgb, its strength
uniform float4 E;  // highlight tint rgb, its strength
uniform float4 F;  // frame left, top, width, height
uniform float4 G;  // vignette, grain, grain size
"""

    private const val BODY = """
    float3 v = c.rgb;
    // A: bright, warm, tint, contrast · B: curve, sat, fade, mono · C: gains rgb, strength
    if (B.w > 0.5) v = float3(lum(v));
    v *= A.x;
    v += float3(A.y * 0.08, A.z * 0.05, -A.y * 0.08);
    v *= C.rgb;
    v = clamp((v - 0.5) * A.w + 0.5, 0.0, 1.0);
    v += (v * v * (3.0 - 2.0 * v) - v) * B.x;
    float l = lum(v);
    v = l + (v - l) * B.y;
    l = clamp(l, 0.0, 1.0);
    v += (D.rgb - 0.5) * (D.w * (1.0 - l)) + (E.rgb - 0.5) * (E.w * l);
    v = clamp(v, 0.0, 1.0);
    v = B.z + v * (1.0 - B.z);
    if (G.x > 0.0) {
        float2 d = (float2(x + 0.5, y + 0.5) - F.xy - F.zw * 0.5) / (F.zw * 0.5);
        float q = clamp((length(d) / 1.4142135 - 0.35) / 0.65, 0.0, 1.0);
        v *= 1.0 - G.x * q * q * (3.0 - 2.0 * q);
    }
    if (G.y > 0.0) v += (ghash(floor(x / G.z), floor(y / G.z), 0.0) - 0.5) * G.y * 0.18;
    return float4(mix(c.rgb, clamp(v, 0.0, 1.0), C.w), c.a);"""

    private fun port(look: CamLook) = Port(BODY, DECL) { g ->
        val L = CamLooks.tuned(look, g)
        f4("A", L.bright, L.warm, L.tint, L.contrast)
        f4("B", L.curve, L.sat, L.fade, b(L.mono))
        f4("C", L.gain[0], L.gain[1], L.gain[2], g.amt)
        f4("D", ((L.shadow shr 16) and 0xFF) / 255f, ((L.shadow shr 8) and 0xFF) / 255f, (L.shadow and 0xFF) / 255f, L.shadowK)
        f4("E", ((L.high shr 16) and 0xFF) / 255f, ((L.high shr 8) and 0xFF) / 255f, (L.high and 0xFF) / 255f, L.highK)
        f4("F", g.frame.left, g.frame.top, g.frame.width().coerceAtLeast(1f), g.frame.height().coerceAtLeast(1f))
        f4("G", CamLooks.vignette(g), CamLooks.grain(g), CamLooks.grainSize(g).toFloat())
    }

    val RECOLORS: Map<EffectType, Port> by lazy { CamLooks.LOOKS.mapValues { (_, L) -> port(L) } }
}
