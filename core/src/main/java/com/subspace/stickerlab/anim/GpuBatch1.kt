package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType

/** The GPU ports of `ext/Batch1AFx.kt` and `ext/Batch1BFx.kt` (the CPU kernels are the reference). */
object GpuBatch1 {
    val RECOLORS: Map<EffectType, Port> by lazy { GpuBatch1_A.RECOLORS + GpuBatch1_B.RECOLORS }
    val MASKS: Map<EffectType, Port> = emptyMap()
    val WARPS: Map<EffectType, Port> = emptyMap()
    val PASS: Map<EffectType, Port> by lazy { GpuBatch1_A.PASS + GpuBatch1_B.PASS }
    val DIST: Map<EffectType, DistPort> = emptyMap()

    /** Puts a kernel's per-frame values into A, B and C (and D: a port of [portMore]). */
    internal fun RuntimeShader.pk(v: FloatArray) {
        fun at(i: Int) = v.getOrElse(i) { 0f }
        f4("A", at(0), at(1), at(2), at(3))
        if (v.size > 4) f4("B", at(4), at(5), at(6), at(7))
        if (v.size > 8) f4("C", at(8), at(9), at(10), at(11))
        if (v.size > 12) f4("D", at(12), at(13), at(14), at(15))
    }

    /** A port whose uniforms are the values [v] and the colors named [colors] (uniform "c_<key>"). */
    internal fun port(body: String, colors: List<String> = emptyList(), decl: String = "", v: Gx.() -> FloatArray): Port =
        portMore(body, colors, decl, {}, v)

    /** A [port] with up to 16 values (the last four in D) and whatever [extra] sets. */
    internal fun portMore(body: String, colors: List<String>, decl: String, extra: RuntimeShader.(Gx) -> Unit, v: Gx.() -> FloatArray): Port =
        Port(body, (if ("uniform float4 D;" in decl) "" else "uniform float4 D;\n") + colors.joinToString("") { "uniform float4 c_$it;\n" } + decl) { g ->
            pk(g.v()); extra(g)
            for (k in colors) color4("c_$k", g.col(k))
        }

    /** Pass helpers: the pixel, or leave; the strength mix; the size of the layer's digits. */
    internal const val FIN = """
half4 fin(float4 s, float4 look, float k) {
    float4 o = mix(s, look, clamp(k, 0.0, 1.0));
    return o4(o.rgb, o.a);
}
float cl1(float v) { return clamp(v, 0.0, 1.0); }
"""
    /** The 3 × 5 digits (works in any kind of shader). */
    internal const val DIG = """
float dig(float d, float cx, float cy) {
    if (cx < -0.5 || cx > 2.5 || cy < -0.5 || cy > 4.5) return 0.0;
    float code = 31599.0;
    if (d > 0.5) code = 11415.0;
    if (d > 1.5) code = 29671.0;
    if (d > 2.5) code = 29647.0;
    if (d > 3.5) code = 23497.0;
    if (d > 4.5) code = 31183.0;
    if (d > 5.5) code = 31215.0;
    if (d > 6.5) code = 29330.0;
    if (d > 7.5) code = 31727.0;
    if (d > 8.5) code = 31695.0;
    float pw = floor(exp2((4.0 - cy) * 3.0 + (2.0 - cx)) + 0.5);
    return mod(floor(code / pw), 2.0);
}
"""
    /** [Turn1] for a turn cs = (cos, sin): into the turned pattern, and back out of it. */
    internal const val TURN = """
float2 tn1(float2 q, float2 cs) { return float2(q.x * cs.x + q.y * cs.y, q.y * cs.x - q.x * cs.y); }
float2 bk1(float2 q, float2 cs) { return float2(q.x * cs.x - q.y * cs.y, q.x * cs.y + q.y * cs.x); }
"""
    internal const val H = FIN + DIG + TURN
    internal const val SKIP = """
    float4 s = here(p);
    if (none(s)) return half4(0);
"""
}
