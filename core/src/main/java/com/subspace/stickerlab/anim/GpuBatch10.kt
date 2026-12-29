package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType

/** The GPU ports of `ext/Batch10AFx.kt` and `ext/Batch10BFx.kt` (the CPU kernels are the reference). */
object GpuBatch10 {
    val RECOLORS: Map<EffectType, Port> = emptyMap()
    val MASKS: Map<EffectType, Port> = emptyMap()
    val WARPS: Map<EffectType, Port> = emptyMap()
    val PASS: Map<EffectType, Port> by lazy { GpuBatch10_A.PASS + GpuBatch10_B.PASS }
    val DIST: Map<EffectType, DistPort> = emptyMap()

    /** Premultiplied sums and the edge-repeating sample of the passes. */
    internal const val HELP = """
float4 pm(float4 c) { return float4(c.rgb * c.a, c.a); }
float4 cs(float x, float y) { return smp(clamp(x, 0.5, wh.x - 0.5), clamp(y, 0.5, wh.y - 0.5)); }
half4 out4(float3 c, float a) {
    if (a <= 0.002) return half4(0);
    float k = clamp(a, 0.0, 1.0);
    return half4(clamp(c / a, 0.0, 1.0) * k, k);
}
"""
}
