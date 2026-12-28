package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType

/** The GPU ports of `ext/Batch8AFx.kt` and `ext/Batch8BFx.kt` (the CPU kernels are the reference). */
object GpuBatch8 {
    val RECOLORS: Map<EffectType, Port> by lazy { GpuBatch8_A.RECOLORS + GpuBatch8_B.RECOLORS }
    val MASKS: Map<EffectType, Port> = emptyMap()
    val WARPS: Map<EffectType, Port> by lazy { GpuBatch8_B.WARPS }
    val PASS: Map<EffectType, Port> by lazy { GpuBatch8_A.PASS + GpuBatch8_B.PASS }
    val DIST: Map<EffectType, DistPort> = emptyMap()

    /** Shared by the recolors: position from the element's middle and the strength mix (as b8Fin). */
    const val MID = """
float2 b8mid(float x, float y) { return float2(x + 0.5 - (bnd.x + bnd.z) * 0.5, y + 0.5 - (bnd.y + bnd.w) * 0.5); }
float4 b8fin(float4 c, float3 o, float am) { return mix(c, float4(clamp(o, 0.0, 1.0), clamp(c.a * am, 0.0, 1.0)), clamp(amt, 0.0, 1.0)); }
float2 b8turn(float2 q, float a) { float ca = cos(a); float sa = sin(a); return float2(q.x * ca + q.y * sa, q.y * ca - q.x * sa); }
float b8mod(float a, float n) { return a - n * floor((a + 0.5) / n); }
"""

    /** A recolor: A = (cell, element size, speed phase, extra), B = (extra 2, ref size), C = [more]. */
    fun rec(body: String, lo: Float, span: Float, floorPx: Float, extra: String, colors: List<Pair<String, String>> = emptyList(), decl: String = "", more: (Gx.() -> FloatArray)? = null): Port =
        Port(body, MID + colors.joinToString("") { "uniform float4 ${it.first};\n" } + decl) { g ->
            val v = g.b8V(lo, span, floorPx, g.p(extra))
            f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[6])
            more?.invoke(g)?.let { e -> f4("C", e[0], e.getOrElse(1) { 0f }, e.getOrElse(2) { 0f }, e.getOrElse(3) { 0f }) }
            colors.forEach { color4(it.first, g.col(it.second)) }
        }

    fun RuntimeShader.vals(v: FloatArray) {
        fun at(i: Int) = v.getOrElse(i) { 0f }
        f4("A", at(0), at(1), at(2), at(3)); f4("B", at(4), at(5), at(6), at(7)); f4("C", at(8), at(9), at(10), at(11))
    }
}
