package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.ModType
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/**
 * Ports for [GpuRecolors] of the eleventh set's recolors (GenFx11a / GenFx11b): each computes the
 * per-frame values as the CPU maker does and hands them to the body in A, B and the colors.
 */
internal object GpuRecolorsGen {
    private fun rc(body: String, uniforms: String = "", set: RuntimeShader.(Gx) -> Unit = {}) =
        Port(body, GpuRecolorsMore.HELP + uniforms, set)

    val RECOLORS: Map<ModType, Port> = mapOf(
        ModType.GLOW_IN_DARK to rc("""
    float g = A.x * (0.25 + 0.75 * pow(lum(c.rgb), 1.3));
    return float4(
        c.r * (1.0 - A.y) * 0.95 + glc.r * g,
        c.g * (1.0 - A.y) * 0.97 + glc.g * g,
        c.b * (1.0 - A.y * 0.85) + glc.b * g, c.a);""", "uniform float4 glc;\n") { g ->
            val q = g.fr(g.n * g.t)
            val light = when { q < 0.4f -> 1f; q < 0.48f -> 1f - g.sm(0.4f, 0.48f, q); q < 0.94f -> 0f; else -> g.sm(0.94f, 1f, q) }
            val glow = if (q < 0.44f) 0f else exp(-g.cl((q - 0.44f) / 0.5f) * 1.8f) * (1f - light)
            f4("A", glow * g.amt * 1.5f, g.p("dark") * (1f - light))
            color4("glc", g.col("color"))
        },
        ModType.MOIRE to rc("""
    float dx = x + 0.5 - ctr.x; float dy = y + 0.5 - ctr.y;
    float v1 = 0.5 + 0.5 * cos(T * (dx * A.x + dy * A.y) / B.x);
    float v2 = 0.5 + 0.5 * cos(T * (dx * A.z + dy * A.w) / (B.x * 1.03));
    return mixRgb(c, ink.rgb, amt * 0.85 * max(sm(0.6, 0.9, v1), sm(0.6, 0.9, v2)));""", "uniform float4 ink;\n") { g ->
            val per = max(2f, (0.006f + g.p("lines") * 0.03f) * g.u)
            val a1 = Math.toRadians(g.p("angle").toDouble()).toFloat()
            val a2 = a1 + Math.toRadians((4.0 + (if (g.sp == 0) 0.0 else 3.0 * g.osc(g.sp))).toDouble()).toFloat()
            f4("A", cos(a1), sin(a1), cos(a2), sin(a2)); f4("B", per)
            color4("ink", g.col("color"))
        },
        ModType.ANTIQUE_PHOTO to rc("""
    float d = length(float2(x, y) - ctr) / B.y;
    float vig = 1.0 - amt * 0.65 * sm(0.45, 1.2, d);
    float fl = A.y;
    if (A.x < 0.5) {
        float l = sm(0.03, 0.97, lum(c.rgb)) * vig * fl;
        if (ghash(x, 0.0, 3.0) < 0.004 * amt) l = clamp(l + 0.25, 0.0, 1.0);
        return float4(0.05 + l * 0.86, 0.05 + l * 0.83, 0.04 + l * 0.72, c.a);
    }
    float id = floor(ghash(floor(x / A.z), floor(y / A.z), 9.0) * 3.0);
    float fr0 = id < 0.5 ? 1.0 : 0.4; float fg = (id > 0.5 && id < 1.5) ? 0.95 : 0.45; float fb = id > 1.5 ? 1.0 : 0.4;
    float k = 0.45 + 0.25 * amt;
    return float4(
        (c.r * (1.0 - k + k * fr0) * 1.25 + 0.04) * vig * fl,
        (c.g * (1.0 - k + k * fg) * 1.2 + 0.03) * vig * fl,
        (c.b * (1.0 - k + k * fb) * 1.1) * vig * fl, c.a);""") { g ->
            val fl = if (g.sp == 0) 1f else 1f + 0.06f * g.tnoise(g.sp, 0.3f)
            f4("A", b(g.i("style") == 1), fl, max(1f, g.u * 0.004f)); f4("B", 0f, g.rad * 1.4f)
        },
        ModType.SEQUIN_FLIP to rc("""
    float s = A.x; float rs = A.y;
    float j = floor(y / rs); float xo = mod(j, 2.0) > 0.5 ? s * 0.5 : 0.0;
    float i = floor((x - xo) / s);
    float scx = (i + 0.5) * s + xo; float scy = (j + 0.5) * rs;
    float proj = ((scx - ctr.x) * A.z + (scy - ctr.y) * A.w) / B.x;
    float wv = B.y > 0.5 ? sin(T * (B.z - proj * 0.5)) : 1.0;
    float sq = max(clamp(abs(wv) * 3.0, 0.0, 1.0), 0.15);
    float dx = x + 0.5 - scx; float dy = (y + 0.5 - scy) / sq;
    float rr = s * 0.56;
    if (dx * dx + dy * dy > rr * rr) return float4(c.rgb * 0.4, c.a);
    float3 face = wv >= 0.0 ? sat(c.rgb, 1.25) : other.rgb;
    float gl = 0.8 + 0.4 * ghash(i, j, 3.0);
    float tw = pow(0.5 + 0.5 * cos(T * (2.0 * t + ghash(i, j, 5.0))), 24.0);
    float hl = clamp(1.0 - length(float2(dx + rr * 0.35, dy + rr * 0.35)) / (rr * 0.5), 0.0, 1.0) * tw;
    return float4(face * gl * sq + hl, c.a);""", "uniform float4 other;\n") { g ->
            val s = max(3f, (0.012f + g.p("size") * 0.04f) * g.u)
            val a = Math.toRadians(g.p("angle").toDouble()).toFloat()
            f4("A", s, s * 0.87f, cos(a), sin(a)); f4("B", g.rad * 2f, b(g.sp != 0), g.sp * g.t)
            color4("other", g.col("color"))
        },
        ModType.RADAR_REVEAL to rc("""
    float a = fract(turnsOf(y - ctr.y, x - ctr.x) + 0.25);
    if (a > A.x) return float4(0.0);
    return mixRgb(c, glc.rgb, A.y * 0.9 * exp(-(A.x - a) * 10.0));""", "uniform float4 glc;\n") { g ->
            f4("A", g.rev.first, g.p("glow")); color4("glc", g.col("color"))
        },
    )
}
