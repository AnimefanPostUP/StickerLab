package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType
import kotlin.math.max

/** The GPU ports of `ext/Batch4AFx.kt` and `ext/Batch4BFx.kt` (the CPU kernels are the reference). */
object GpuBatch4 {
    val RECOLORS: Map<EffectType, Port> get() = GpuBatch4b.RECOLORS
    val MASKS: Map<EffectType, Port> = emptyMap()
    val WARPS: Map<EffectType, Port> = emptyMap()
    val PASS: Map<EffectType, Port> get() = GpuBatch4b.PASS
    val DIST: Map<EffectType, DistPort> get() = GpuBatch4a.DIST + GpuBatch4b.DIST
}

/** The plan's values as the uniforms A, B, C and c1, c2, c3. */
internal fun RuntimeShader.plan4(pl: Plan4) {
    setFloatUniform("A", pl.a[0], pl.a[1], pl.a[2], pl.a[3])
    setFloatUniform("B", pl.b[0], pl.b[1], pl.b[2], pl.b[3])
    setFloatUniform("C", pl.c[0], pl.c[1], pl.c[2], pl.reach - 1f)
    color4("c1", pl.c1); color4("c2", pl.c2); color4("c3", pl.c3)
}

/** Colors and compositing as the CPU kernels do them (here premultiplied). */
internal const val LIB4 = """
uniform float4 c1;
uniform float4 c2;
uniform float4 c3;
float4 k4(float4 c, float a) { float k = clamp(c.a * clamp(a, 0.0, 1.0), 0.0, 1.0); return float4(c.rgb * k, k); }
float4 ov(float4 top, float4 bot) { return top + bot * (1.0 - top.a); }
float4 add4(float4 s, float v) { return float4(clamp(s.rgb + v * s.a, float3(0.0), float3(s.a)), s.a); }
float4 addc(float4 c, float v) { return float4(clamp(c.rgb + v, 0.0, 1.0), c.a); }
float4 mixr(float4 s, float3 to, float f) { return float4(mix(s.rgb, to * s.a, clamp(f, 0.0, 1.0)), s.a); }
float win4(float sd) { float k = clamp((sd - C.w) / min((C.w + 1.0) * 0.6 - C.w, -0.001), 0.0, 1.0); return k * k * (3.0 - 2.0 * k); }
float line4(float d, float hw) { return clamp(hw + 0.5 - abs(d), 0.0, 1.0); }
float turns4(float x, float y) { return turnsOf(y + 0.5 - ctr.y, x + 0.5 - ctr.x); }
float rr4(float x, float y) { return length(float2(x + 0.5, y + 0.5) - ctr); }
"""

/** The signed distance to the outline as [Edge4.sd]. */
private const val SDF = """
float sdf(float x, float y) {
    float px = clamp(floor(x), 0.0, wh.x - 1.0); float py = clamp(floor(y), 0.0, wh.y - 1.0);
    float di = distIn(px, py);
    return di > 0.0 ? 0.5 - di : distOut(px, py) - 0.5;
}
float2 grd(float x, float y, float k) { return float2(sdf(x + k, y) - sdf(x - k, y), sdf(x, y + k) - sdf(x, y - k)); }
"""

/** A port of an edge look: [body] sees the premultiplied pixel `s` and its signed distance `sd`. */
internal fun edge4(body: String, plan: Gx.() -> Plan4) = DistPort(
    Port("    float4 s = float4(content.eval(p));\n    float sd = sdf(x, y);\n$body", LIB4 + SDF) { g -> plan4(g.plan()) },
    outside = true, outline = true, cap = { plan().let { max(it.reach, it.depth) } },
)
