package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuBatch1.port
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType

/** The GPU ports of `ext/Batch6AFx.kt` and `ext/Batch6BFx.kt` (the CPU kernels are the reference). */
object GpuBatch6 {
    val RECOLORS: Map<EffectType, Port> by lazy { GpuBatch6_A.RECOLORS + GpuBatch6_B.RECOLORS }
    val MASKS: Map<EffectType, Port> = emptyMap()
    val WARPS: Map<EffectType, Port> = emptyMap()
    val PASS: Map<EffectType, Port> by lazy { GpuBatch6_A.PASS + GpuBatch6_B.PASS }
    val DIST: Map<EffectType, DistPort> by lazy { GpuBatch6_A.DIST }

    /** [Gx.k6Out] and [Gx.fbm]. */
    internal const val OUT = """
float4 out6(float4 c, float3 m, float keep, float k, float add, float al) {
    float l = 0.5 + 0.65 * lum(c.rgb);
    float3 o = mix(c.rgb, mix(m * l, c.rgb, keep) * k + add, amt);
    return float4(clamp(o, 0.0, 1.0), c.a * mix(1.0, al, amt));
}
float fbm6(float x, float y, float s) {
    return gnoise(x, y, s) * 0.57 + gnoise(x * 2.03, y * 2.03, s + 7.0) * 0.29 + gnoise(x * 4.1, y * 4.1, s + 13.0) * 0.14;
}
float cl6(float v) { return clamp(v, 0.0, 1.0); }
"""

    /** [Gx.k6Rim], for passes. */
    internal const val RIM = """
float3 rim6(float x, float y, float r) {
    float cov = 0.0; float nx = 0.0; float ny = 0.0;
    for (int k = 0; k < 8; k++) {
        float an = float(k) * PI / 4.0; float dx = cos(an); float dy = sin(an);
        for (int j = 0; j < 3; j++) {
            float rr = r * (1.0 - 0.3 * float(j));
            float a = at(floor(x + dx * rr + 0.5), floor(y + dy * rr + 0.5)).a;
            cov += a; nx -= a * dx; ny -= a * dy;
        }
    }
    return float3(cov / 24.0, nx / 7.7, ny / 7.7);
}
"""

    /** This recolor with its pattern turned by the setting [key] ([fxTurn]): its body reads x and y turned. */
    internal fun Port.turned(key: String = "turn"): Port = Port(
        "    float2 tq = float2(x * Q.x + y * Q.y + Q.z, y * Q.x - x * Q.y + Q.w); x = tq.x; y = tq.y;\n" + body, "uniform float4 Q;\n" + decl,
    ) { g -> this@turned.set(this, g); val q = g.fxTurn(key); setFloatUniform("Q", q[0], q[1], q[2], q[3]) }

    /** A material recolor: [out6] with its helpers. */
    internal fun mat(body: String, colors: List<String>, v: Gx.() -> FloatArray) = port(body, colors, OUT, v)
}
