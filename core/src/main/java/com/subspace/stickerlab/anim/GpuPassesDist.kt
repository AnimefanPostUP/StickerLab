package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.max

/**
 * Passes that need the distance to the shape's edge ([Px.distance] on the CPU): drawn from a
 * [GpuDistance] pack. Their bodies are as in [GpuPasses] plus `dist(x, y)` ([GpuDistance.LIB]);
 * `content` at x < wh.x is the layer as usual.
 */
object GpuPassesDist {
    /**
     * A port that needs distances: outside the shape or inside it, reaching [cap] px (as the CPU's cap).
     * With [outline] both, from one search: `distOut` and `distIn` ([GpuDistance.OUTLINE]).
     * [soft]: a material whose surface is smoothed by this share of its bevel ([Gx.heightOf]): always in passes of its own.
     */
    class DistPort(val port: Port, val outside: Boolean, val outline: Boolean = false, val soft: (Gx.() -> Float)? = null, val cap: Gx.() -> Float)

    /** Premultiplied [s] over the straight color [c] faded by [k]. */
    private const val OVER = """
half4 overRing(float4 s, float4 c, float k) {
    float a = c.a * clamp(k, 0.0, 1.0);
    return half4(s + float4(c.rgb * a, a) * (1.0 - s.a));
}
"""

    /** As [dashes14]. */
    internal const val DASHES = "float dashes(float x, float y, float k, float run) { float2 q = float2(x, y) + 0.5 - ctr; return clamp((0.3 - abs(fract(turnsOf(q.y, q.x) * k - run) - 0.5)) * T * length(q) / k + 0.5, 0.0, 1.0); }\n"

    val PORTS: Map<EffectType, DistPort> = mapOf(
        EffectType.DOUBLE_OUTLINE to DistPort(Port("""
    float4 s = float4(content.eval(p));
    float dd = dist(x, y) - C.x;
    float cut = (C.x > 0.0 ? clamp(dd + 1.0, 0.0, 1.0) : 1.0) * (C.y > 0.5 ? dashes(x, y, C.y, C.z) : 1.0);
    float w1 = A.x; float w2 = A.y;
    if (dd <= w1) return overRing(s, c1, cut);
    if (A.z > 0.0 && dd <= w1 + 0.5 * A.z) return overRing(s, c1, clamp(w1 + 1.0 - dd, 0.0, 1.0) * cut);
    float end = w1 + A.z + w2;
    if (dd <= end + 0.5) return overRing(s, c2, clamp((end + 1.0 - dd) / A.w, 0.0, 1.0) * (A.z > 0.0 ? clamp(dd - w1 - A.z + 1.0, 0.0, 1.0) : 1.0) * cut);
    return half4(s);""", "uniform float4 c1;\nuniform float4 c2;\n$OVER$DASHES") { g ->
            val w1 = g.p("width") * 0.03f * g.u; val w2 = g.p("width2") * 0.03f * g.u
            val swap = g.sp != 0 && g.step(g.n * 2) % 2 == 1
            f4("A", w1, w2, g.p("gap") * 0.03f * g.u, 1f + g.p("soft") * w2)
            f4("C", g.p("away") * 0.06f * g.u, g.i("dashes").toFloat(), g.fr(g.i("run") * g.t))
            color4("c1", if (swap) g.col("outer") else g.col("inner"))
            color4("c2", if (swap) g.col("inner") else g.col("outer"))
        }, outside = true) { p("width") * 0.03f * u + p("width2") * 0.03f * u + p("gap") * 0.03f * u + 3f + p("away") * 0.06f * u },
        EffectType.MARCHING_ANTS to DistPort(Port("""
    float4 s = float4(content.eval(p));
    float dd = dist(x, y) - B.x;
    float wd = A.x;
    if (dd > 0.0 && dd <= wd + 0.5) {
        float q = B.y > 0.5 ? fract(turnsOf(y + 0.5 - ctr.y, x + 0.5 - ctr.x) * B.y - A.z) : fract((x + y) / A.y - A.z);
        return overRing(s, q < A.w ? c1 : c2, wd + 1.0 - dd);
    }
    return half4(s);""", "uniform float4 c1;\nuniform float4 c2;\n$OVER") { g ->
            f4("A", max(0.8f, g.p("width") * 0.025f * g.u), (0.02f + g.p("size") * 0.08f) * g.u, g.sp * g.t, g.p("duty"))
            f4("B", g.p("away") * 0.08f * g.u, if (g.i("way") == 1) max(3f, kotlin.math.floor(6.2831855f * g.rad / ((0.02f + g.p("size") * 0.08f) * g.u))) else 0f)
            color4("c1", g.col("a")); color4("c2", g.col("b"))
        }, outside = true) { max(0.8f, p("width") * 0.025f * u) + 3f + p("away") * 0.08f * u },
    )
}
