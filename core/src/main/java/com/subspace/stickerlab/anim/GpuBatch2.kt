package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType

/**
 * The GPU ports of `ext/Batch2AFx.kt` and `ext/Batch2BFx.kt` (the CPU kernels are the reference). All
 * are passes made of one `look(X, Y, s)` function, as the CPU's [B2Px]; `A`, `B`, `C`, `D` are [b2Values]
 * and `c1`, `c2`, `c3` the effect's colors. The helpers below are [B2]'s, by the same names.
 */
object GpuBatch2 {
    val RECOLORS: Map<EffectType, Port> = emptyMap()
    val MASKS: Map<EffectType, Port> = emptyMap()
    val WARPS: Map<EffectType, Port> = emptyMap()
    val PASS: Map<EffectType, Port> by lazy { GpuBatch2a.PORTS + GpuBatch2b.PORTS }
    val DIST: Map<EffectType, DistPort> = emptyMap()

    private const val H = """
uniform float4 c1;
uniform float4 c2;
uniform float4 c3;
uniform float4 D;
uniform float font[45];
float4 tap(float x, float y) {
    if (C.w == 0.0 && C.z > 0.0) return at(floor(x), floor(y));
    float2 q = float2(x, y) - ctr;
    return at(floor(ctr.x + q.x * C.z - q.y * C.w), floor(ctr.y + q.x * C.w + q.y * C.z));
}
float4 avg(float x0, float y0, float cw, float ch) {
    float sa = 0.0; float3 sc = float3(0.0);
    for (int j = 0; j < 3; j++) for (int i = 0; i < 3; i++) {
        float4 c = tap(x0 + cw * (float(i) + 0.5) / 3.0, y0 + ch * (float(j) + 0.5) / 3.0);
        sa += c.a; sc += c.rgb * c.a;
    }
    if (sa <= 0.001) return float4(0.0);
    return float4(sc / sa, sa / 9.0);
}
float4 over(float4 top, float4 bot) {
    float ta = clamp(top.a, 0.0, 1.0); float ba = bot.a * (1.0 - ta); float a = ta + ba;
    if (a <= 0.001) return float4(0.0);
    return float4((top.rgb * ta + bot.rgb * ba) / a, a);
}
float cov(float d) { return clamp(0.5 - d, 0.0, 1.0); }
float3 mul3(float3 c, float k) { return clamp(c * k, 0.0, 1.0); }
float4 solid(float3 c) { return float4(clamp(c, 0.0, 1.0), 1.0); }
float boxd(float dx, float dy, float hw, float hh) { return max(abs(dx) - hw, abs(dy) - hh); }
float least4(float a, float b, float c, float d) { return min(min(a, b), min(c, d)); }
float bitAt(float gl, float col, float row) {
    if (col < 0.0 || col > 2.0 || row < 0.0 || row > 4.0) return 0.0;
    float v = 0.0;
    for (int i = 0; i < 45; i++) if (abs(float(i) - gl) < 0.5) v = font[i];
    float n = (4.0 - row) * 3.0 + (2.0 - col);
    return mod(floor(v / floor(exp2(n) + 0.5)), 2.0) > 0.5 ? 1.0 : 0.0;
}
float glyph(float gl, float x, float y, float x0, float y0, float w, float h) {
    float lx = (x - x0) / w * 3.0; float ly = (y - y0) / h * 5.0;
    if (lx < 0.0 || ly < 0.0 || lx >= 3.0 || ly >= 5.0) return 0.0;
    return bitAt(gl, floor(lx), floor(ly));
}
"""

    private const val MAIN = """
    float4 s = here(p);
    float2 q = float2(x + 0.5, y + 0.5);
    if (C.w != 0.0 || C.z < 0.0) { float2 d = q - ctr; q = ctr + float2(d.x * C.z + d.y * C.w, d.y * C.z - d.x * C.w); }
    float4 o = look(q.x, q.y, s);
    float k = clamp(amt, 0.0, 1.0);
    float oa = clamp(o.a, 0.0, 1.0);
    return half4(mix(float4(s.rgb * s.a, s.a), float4(clamp(o.rgb, 0.0, 1.0) * oa, oa), k));"""

    private val FONT = FloatArray(B2_FONT.size) { B2_FONT[it].toFloat() }

    /** A port of [type] whose `look` function has the body [body] (helpers it needs in [decl]). */
    internal fun port(type: EffectType, body: String, decl: String = "") = type to Port(MAIN, H + decl + "\nfloat4 look(float X, float Y, float4 s) {\n" + body + "\n}\n") { g ->
        val v = b2Values(g, type)
        f4("A", v[0], v[1], v[2], v[3])
        f4("B", v[4], v[5], v[6], v[7])
        f4("C", v[8], v[9], v[10], v[11])
        color4("c1", if (g.m.spec.colors.any { it.key == "color" }) g.col("color") else 0)
        color4("c2", if (g.m.spec.colors.any { it.key == "color2" }) g.col("color2") else 0)
        color4("c3", if (g.m.spec.colors.any { it.key == "color3" }) g.col("color3") else 0)
        f4("D", v[12], v[13], v[14], v[15])
        setFloatUniform("font", FONT)
    }
}
