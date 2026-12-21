package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.ModType
import kotlin.math.max

/** Two glitches of GenFx14c: the broken zipper (a row shift) and the bit flip (an integer xor, done bit by bit in floats). */
internal object GpuExtMisc {
    val PASS: Map<ModType, Port> = mapOf(
        ModType.ZIPPER_GLITCH to Port("""
    float b = floor(y / A.x);
    if (ghash(b, A.w, 1.0) > A.z) return half4(content.eval(p));
    float sh = tr((mod(y, 2.0) < 0.5 ? 1.0 : -1.0) * A.y * (0.3 + 0.7 * ghash(b, A.w, 2.0)));
    float sx = x - sh;
    if (sx < 0.0 || sx >= wh.x) return half4(0);
    return half4(content.eval(float2(sx + 0.5, y + 0.5)));""") { g ->
            f4("A", max(2f, (0.01f + g.p("size") * 0.08f) * g.u), max(1f, g.amt * 0.08f * g.u), g.p("dense"), g.step(g.n).toFloat())
        },
    )

    private const val BITS = """
float xor8(float a, float b) {
    float r = 0.0; float m = 1.0;
    for (int i = 0; i < 8; i++) { float ba = mod(floor(a / m), 2.0); float bb = mod(floor(b / m), 2.0); r += abs(ba - bb) * m; m *= 2.0; }
    return r;
}
float xor12(float a, float b) {
    float r = 0.0; float m = 1.0;
    for (int i = 0; i < 13; i++) { float ba = mod(floor(a / m), 2.0); float bb = mod(floor(b / m), 2.0); r += abs(ba - bb) * m; m *= 2.0; }
    return r;
}
"""

    val RECOLOR: Map<ModType, Port> = mapOf(
        ModType.XOR_GLITCH to Port("""
    float ci = floor(x / A.x); float cj = floor(y / (A.x * 0.4));
    if (ghash(ci, cj, A.y) > A.z) return c;
    float v = xor12(x, y);
    float lo = mod(v * 243.0, 16777216.0);
    float hi = mod(mod(v * 753.0, 65536.0) * 256.0, 16777216.0);
    float pat = mod(mod(lo + hi, 16777216.0) + A.y * 370085.0, 16777216.0);
    float3 pb = float3(floor(pat / 65536.0), mod(floor(pat / 256.0), 256.0), mod(pat, 256.0));
    float3 cb = floor(c.rgb * 255.0 + 0.5);
    return float4(float3(xor8(cb.r, pb.x), xor8(cb.g, pb.y), xor8(cb.b, pb.z)) / 255.0, c.a);""", BITS) { g ->
            f4("A", max(3f, (0.03f + g.p("size") * 0.12f) * g.u), g.step(g.n).toFloat(), g.amt * 0.5f)
        },
    )
}
