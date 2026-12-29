package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuBatch1.pk
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType

/**
 * The GPU ports of `ext/Batch7AFx.kt` and `ext/Batch7BFx.kt` (the CPU kernels are the reference).
 * The material passes share the shell of `ext/Batch7Shell.kt`: A = (element size, center x, center y,
 * bevel), B = (normal step, strength, speed, P1), C = (P2..P5).
 */
object GpuBatch7 {
    val RECOLORS: Map<EffectType, Port> = emptyMap()
    val MASKS: Map<EffectType, Port> = emptyMap()
    val WARPS: Map<EffectType, Port> by lazy { GpuBatch7_A.WARPS }
    val PASS: Map<EffectType, Port> by lazy { GpuBatch7_A.PASS + GpuBatch7_B.PASS }
    val DIST: Map<EffectType, DistPort> by lazy { GpuBatch7_A.DIST + GpuBatch7_B.DIST }

    private const val DECL = """
float cl(float v) { return clamp(v, 0.0, 1.0); }
float nz2(float x, float y, float s) { return gnoise(x, y, s); }
float wave(float v) { return sin(T * v); }
float3 to(float3 o, float3 c, float f) { return mix(o, c, clamp(f, 0.0, 1.0)); }
float difL(float3 n) { return max(0.0, dot(n, float3(-0.45, -0.6, 0.66))); }
float specL(float3 n, float q) { return pow(max(0.0, dot(n, float3(-0.247, -0.329, 0.911))), q); }
float4 tp(float x, float y) {
    if (x < -0.5 || y < -0.5 || x > wh.x + 0.5 || y > wh.y + 0.5) return float4(0.0);
    return smp(min(x, wh.x - 0.5), min(y, wh.y - 0.5));
}
float loopN(float x, float y, float s) { float a = T * sp * t; return gnoise(x + 0.8 * cos(a), y + 0.8 * sin(a), s); }
float2 site(float ax, float ay, float s) { return float2(ax + 0.15 + 0.7 * ghash(ax, ay, s), ay + 0.15 + 0.7 * ghash(ax, ay, s + 1.0)); }
"""

    /** f1, f2, f3 and the nearest site. */
    const val VOR = """
void bkVor(float x, float y, float s, out float3 f, out float2 at0) {
    float ix = floor(x); float iy = floor(y);
    f = float3(9.0); at0 = float2(0.0);
    for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
        float2 q = site(ix + float(i), iy + float(j), s);
        float d = length(float2(x, y) - q);
        if (d < f.x) { f = float3(d, f.x, f.y); at0 = q; }
        else if (d < f.y) f = float3(f.x, d, f.y);
        else if (d < f.z) f.z = d;
    }
}
"""

    const val EDGE = """
float bkEdge(float x, float y, float s) {
    float ix = floor(x); float iy = floor(y);
    float2 q = float2(x, y); float f1 = 99.0; float2 a = float2(0.0);
    for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
        float2 c = site(ix + float(i), iy + float(j), s);
        float d = dot(q - c, q - c);
        if (d < f1) { f1 = d; a = c; }
    }
    float best = 9.0;
    for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
        float2 c = site(ix + float(i), iy + float(j), s);
        float2 v = c - a; float l = length(v);
        if (l < 1e-4) continue;
        best = min(best, dot((a + c) * 0.5 - q, v) / l);
    }
    return best;
}
"""

    private const val HEAD = """
    float S = A.x; float bv = A.w; float kk = B.z;
    float P1 = B.w; float P2 = C.x; float P3 = C.y; float P4 = C.z; float P5 = C.w;
    float px = x + 0.5; float py = y + 0.5;
    float qx = (px - A.y) / S; float qy = (py - A.z) / S;
    float4 c = here(p);
    float3 o = c.rgb; float al = c.a;
"""
    private const val NORMAL = """
    float d = dist(x, y);
    float k = min(1.0, d / bv);
    float e = B.x;
    float2 grad = float2(dist(x + e, y) - dist(x - e, y), dist(x, y + e) - dist(x, y - e)) / (2.0 * e);
    float m = 1.0 - k;
    float3 n = normalize(float3(-grad * m, sqrt(max(0.0, 1.0 - m * m)) + 0.25));
"""
    private const val TAIL = """
    al = clamp(al, 0.0, 1.0);
    float na = mix(c.a, al, B.y);
    if (na <= 0.002) return half4(0);
    return half4(mix(c.rgb * c.a, clamp(o, 0.0, 1.0) * al, B.y), na);"""

    private fun port(body: String, dist: Boolean, all: Boolean, colors: List<String>, decl: String, v: Gx.() -> FloatArray): Port {
        val skip = if (all) "" else "    if (none(c)) return half4(0);\n"
        return Port(
            HEAD + skip + (if (dist) NORMAL else "") + body + TAIL,
            colors.joinToString("") { "uniform float4 c_$it;\n" } + DECL + decl,
        ) { g ->
            pk(g.v())
            for (key in colors) color4("c_$key", g.col(key))
        }
    }

    /** A material that reads the distance to the shape's edge. */
    internal fun dist(body: String, colors: List<String> = emptyList(), decl: String = "", all: Boolean = false, v: Gx.() -> FloatArray): DistPort =
        DistPort(port(body, true, all, colors, decl, v), outside = false) { val a = v(); a[3] + a[4] * 2f + 2f }

    /** A material that needs no distance and reaches past the shape. */
    internal fun flat(body: String, colors: List<String> = emptyList(), decl: String = "", v: Gx.() -> FloatArray): Port =
        port(body, false, true, colors, decl, v)
}
