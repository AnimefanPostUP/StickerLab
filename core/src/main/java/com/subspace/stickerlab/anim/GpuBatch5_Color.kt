package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Batch 5: the ports of the lenticular card and of the lights that act on the element itself. */
object GpuBatch5_Color {
    val RECOLORS: Map<EffectType, Port> = mapOf(
        EffectType.LENTICULAR_CARD to Port("""
    float dx = (x + 0.5 - ctr.x) * B.x + (y + 0.5 - ctr.y) * B.y;
    float q = fract(dx / A.x);
    float tilt = clamp(0.5 + 0.8 * sin(T * (sp * t + dx / (A.y * 2.4))), 0.0, 1.0);
    float bb = clamp((tilt - q) * A.x + 0.5, 0.0, 1.0);
    float3 alt = sat(hueRot(c.rgb, A.z), 1.4);
    float3 v = mix(c.rgb, alt, bb);
    float cyl = 1.0 + (0.48 * sin(PI * q) - 0.38) * A.w;
    float gl = clamp(1.0 - abs(q - (0.2 + 0.6 * tilt)) * 6.0, 0.0, 1.0) * B.z;
    return float4(mix(c.rgb, clamp(v * cyl + gl, 0.0, 1.0), clamp(amt, 0.0, 1.0)), c.a);""") { g ->
            f4("A", g.cell5(3f, 0.02f, 0.05f), g.el5, g.p("shift"), g.p("relief"))
            val tn = Turn1(g.p("turn"))
            f4("B", tn.c, tn.s, g.p("gloss"))
        },
        EffectType.SCANNER_BAR to Port("""
    float along = (x + 0.5 - A.x) * A.z + (y + 0.5 - A.y) * A.w;
    float d = (along - B.x) * B.z;
    float zz = d / B.y;
    float band = exp(-zz * zz * 1.6);
    float trail = d < 0.0 ? exp(d / (B.w)) : 0.0;
    float core = clamp(1.0 - abs(d) / (B.y * 0.22), 0.0, 1.0);
    float scan = fract(along / max(2.0, B.y * 0.55)) < 0.4 ? 1.0 : 0.0;
    float k = clamp(amt, 0.0, 1.0);
    float dim = 1.0 - C.w * k * (1.0 - band) * (1.0 - trail);
    float gg = (band * 0.85 + trail * (0.2 + 0.25 * scan)) * k;
    float3 o = c.rgb * dim + C.rgb * gg * (0.35 + 0.65 * lum(c.rgb)) + core * k * 0.8;
    return float4(clamp(o, 0.0, 1.0), c.a);""") { g ->
            val (pos, bw) = g.scanPos5()
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("A", g.bounds.centerX(), g.bounds.centerY(), cos(a).toFloat(), sin(a).toFloat())
            f4("B", pos, bw, g.scanDir5(), max(0.01f, bw * 3f * g.p("tail")))
            val cc = g.col("color")
            f4("C", ((cc shr 16) and 0xFF) / 255f, ((cc shr 8) and 0xFF) / 255f, (cc and 0xFF) / 255f, g.p("dim"))
        },
        EffectType.RGB_SPOTS to Port("""
    float r = C.x; float edge = max(1.0, r * C.y);
    float2 q = float2(x + 0.5, y + 0.5);
    float3 d = float3(length(q - A.xy), length(q - A.zw), length(q - B.xy));
    float3 v = clamp((r - d) / edge + 0.5, 0.0, 1.0) * (1.0 - 0.25 * clamp(d / r, 0.0, 1.0));
    v = v.x * s1.rgb + v.y * s2.rgb + v.z * s3.rgb;
    float base = 0.25 + 0.75 * lum(c.rgb);
    float3 lit = c.rgb * C.z + v * (0.55 * base + 0.6 * c.rgb);
    return float4(clamp(mix(c.rgb, lit, clamp(amt, 0.0, 1.0)), 0.0, 1.0), c.a);""", "uniform float4 s1;\nuniform float4 s2;\nuniform float4 s3;\n") { g ->
            val s = g.rgbSpots5()
            f4("A", s[0], s[1], s[2], s[3]); f4("B", s[4], s[5]); f4("C", s[6], g.p("edge"), g.p("dark"))
            color4("s1", g.col("first")); color4("s2", g.col("second")); color4("s3", g.col("third"))
        },
    )

    val DIST: Map<EffectType, DistPort> = mapOf(
        EffectType.THREE_POINT_LIGHT to DistPort(Port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float nx = (hgt(x - 1.0, y) - hgt(x + 1.0, y)) * A.x * 0.5;
    float ny = (hgt(x, y - 1.0) - hgt(x, y + 1.0)) * A.x * 0.5;
    float l = sqrt(nx * nx + ny * ny + 1.0);
    nx /= l; ny /= l;
    float nz = 1.0 / l;
    float dk = max(0.0, (nx * B.x + ny * B.y) * 0.8 + nz * 0.6);
    float df = max(0.0, (nx * B.z + ny * B.w) * 0.9 + nz * 0.35) * C.z;
    float dr = clamp(nx * C.x + ny * C.y, 0.0, 1.0) * clamp((1.0 - nz) * 1.6, 0.0, 1.0);
    dr *= sqrt(dr) * C.w;
    float spc = pow(max(0.0, nx * B.x * 0.46 + ny * B.y * 0.46 + nz * 0.89), 16.0) * 0.3;
    float3 o = s.rgb * (A.y + 0.85 * dk * keyc.rgb + 0.5 * df * fil.rgb) + dr * rimc.rgb * 1.4 + spc * keyc.rgb;
    return o4(mix(s.rgb, clamp(o, 0.0, 1.0), clamp(amt, 0.0, 1.0)), s.a);""", """
uniform float4 keyc;
uniform float4 fil;
uniform float4 rimc;
float hgt(float x, float y) {
    float q = clamp(dist(x, y) / A.x, 0.0, 1.0);
    return sqrt(1.0 - (1.0 - q) * (1.0 - q));
}
""") { g ->
            val az = Math.toRadians(g.p("angle").toDouble()).toFloat() + TAU * g.sp * g.t
            f4("A", g.threeBevel5(), g.p("amb"))
            f4("B", cos(az), sin(az), cos(az + 2.2f), sin(az + 2.2f))
            f4("C", cos(az - 2.5f), sin(az - 2.5f), g.p("fillk"), g.p("rimk"))
            color4("keyc", g.col("key")); color4("fil", g.col("fill")); color4("rimc", g.col("rim"))
        }, outside = false) { threeBevel5() + 2f },
    )
}
