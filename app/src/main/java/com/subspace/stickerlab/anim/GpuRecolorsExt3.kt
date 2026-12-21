package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.ModType
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Ports for [GpuRecolors] of the film looks of `ext/Filter1Fx.kt`; the CPU kernels are the reference. */
internal object GpuRecolorsExt3 {
    /** `f1Curve`, `f1Fin` and the distance from the center in radii squared (needs `ctr`, `rad`: declared by [GpuGen.UNIFORMS], so they are bodies' helpers here). */
    private const val EXTRA = """
float f1Curve(float v, float k) { float q = clamp(v, 0.0, 1.0); return v + (q * q * (3.0 - 2.0 * q) - q) * k; }
float3 f1Curve3(float3 v, float k) { return float3(f1Curve(v.x, k), f1Curve(v.y, k), f1Curve(v.z, k)); }
float4 f1Fin(float4 c, float3 v, float k) { return float4(c.rgb + (v - c.rgb) * k, c.a); }
float3 satk(float3 c, float l, float k) { return l + (c - l) * k; }
"""

    private fun rc(body: String, uniforms: String = "", set: RuntimeShader.(Gx) -> Unit = {}) =
        Port(body, GpuRecolorsMore.HELP + EXTRA + uniforms, set)

    /** (d2 = squared distance of the pixel's center from the anchor, in radii). */
    private const val D2 = """
    float dx0 = (x + 0.5 - ctr.x) / rad; float dy0 = (y + 0.5 - ctr.y) / rad;
    float d2 = dx0 * dx0 + dy0 * dy0;"""

    private fun RuntimeShader.stops(vararg colors: Int) {
        val a = FloatArray(40)
        for ((i, c) in colors.withIndex()) {
            a[i * 4] = ((c shr 16) and 0xFF) / 255f; a[i * 4 + 1] = ((c shr 8) and 0xFF) / 255f; a[i * 4 + 2] = (c and 0xFF) / 255f; a[i * 4 + 3] = 1f
        }
        setFloatUniform("rp", a)
    }

    /** three stops → `gp0..2` as uniforms */
    private const val G3 = "uniform float4 gp0; uniform float4 gp1; uniform float4 gp2;\n"

    val RECOLORS: Map<ModType, Port> = mapOf(
        ModType.KODA_MEMORY to rc("""
    float l = lum(c.rgb);
    float3 v = satk(c.rgb, l, 1.3);
    v.r += max(0.0, v.r - max(v.g, v.b)) * 0.25;
    v.b -= max(0.0, v.b - max(v.r, v.g)) * 0.12;
    v = f1Curve3(v, 0.5);
    float sh = (1.0 - l) * (1.0 - l) * 0.09 * A.x;
    return f1Fin(c, v + float3(sh, sh * 0.35, -sh * 0.6), amt);""") { g -> f4("A", g.p("warmth")) },
        ModType.POLAROID_FADE to rc("""
    float l = lum(c.rgb);
    float3 v = satk(c.rgb, l, 0.85);
    v = A.x + v * (1.0 - A.x);
    float hi = sm(0.5, 1.0, l);
    v += float3(0.01 + hi * 0.03, 0.03 + hi * 0.04, -(0.02 + hi * 0.09));
    return f1Fin(c, v, amt);""") { g -> f4("A", 0.02f + 0.12f * g.p("lift")) },
        ModType.DAGUERREOTYPE to rc("""
    float v0 = f1Curve(lum(c.rgb), 0.6);
    float sh = ((x + 0.5 - ctr.x) + (y + 0.5 - ctr.y)) / rad * 0.7 - A.x;
    float v = v0 + exp(-sh * sh * 4.0) * 0.12;
    float3 o = float3(v * 0.86 + 0.02, v * 0.89 + 0.02, v * 0.93 + 0.03);
    $D2
    float bruise = clamp(d2 * 1.2 - 0.35, 0.0, 1.0);
    float e = 0.4 + v * 0.6;
    o += (edgeC.rgb * e - o) * bruise;
    return f1Fin(c, o, amt);""", "uniform float4 edgeC;\n") { g ->
            f4("A", if (g.sp == 0) 9f else 2f * g.fr(g.sp * g.t) - 1f)
            color4("edgeC", g.col("edge"))
        },
        ModType.TINTYPE to rc("""
    $D2
    float v = f1Curve(pow(max(lum(c.rgb), 0.0), A.x), 0.7);
    v *= 1.0 - 0.7 * sm(0.3, 1.1, d2);
    v += (ghash(x, y, 1.0) - 0.5) * A.y;
    v *= 0.95;
    return f1Fin(c, float3(v * 0.8, v * 0.82, v * 0.85), amt);""") { g -> f4("A", 1f + g.p("crush") * 0.8f, g.p("grain") * 0.08f) },
        ModType.ALBUMEN_PRINT to rc("""
    float4 t0 = grad3(f1Curve(lum(c.rgb), 0.25) * 0.92 + 0.04, gp0, gp1, gp2);
    return f1Fin(c, t0.rgb, amt);""", G3) { g -> color4("gp0", g.col("shadow")); color4("gp1", g.col("mid")); color4("gp2", g.col("high")) },
        ModType.AUTOCHROME to rc("""
    float gx = floor(x / A.x); float gy = floor(y / A.x);
    float hh = ghash(gx, gy, 3.0);
    float3 d = hh * 3.0 < 1.0 ? float3(1.0, 0.55, 0.35) : (hh * 3.0 < 2.0 ? float3(0.45, 1.0, 0.5) : float3(0.6, 0.5, 1.0));
    float l = lum(c.rgb);
    float v = 0.9 + 0.2 * ghash(gx, gy, 9.0);
    float3 o = (satk(c.rgb, l, 0.7) + 0.05) * (0.75 + 0.5 * d) * v;
    return f1Fin(c, o, amt);""") { g -> f4("A", max(2, ((0.002f + g.p("grain") * 0.01f) * g.u + 0.5f).toInt()).toFloat()) },
        ModType.TECHNICOLOR_3 to rc("""
    float l = lum(c.rgb);
    float3 v = satk(c.rgb, l, A.x);
    v.r += max(0.0, v.r - max(v.g, v.b)) * 0.3;
    float cy = min(v.g, v.b);
    v.g += cy * 0.12; v.b += cy * 0.1;
    v.g += max(0.0, v.g - max(v.r, v.b)) * 0.2;
    return f1Fin(c, f1Curve3(v, 0.35), amt);""") { g -> f4("A", 1f + 0.8f * g.p("punch")) },
        ModType.NEWSREEL_16 to rc("""
    float v = f1Curve(lum(c.rgb) * A.x, 0.7) + 0.08;
    float px = x + 0.5;
    if ((A.w > 0.5 && abs(px - B.x) < B.z) || (A.y > 0.5 && abs(px - B.y) < B.z)) v += 0.45;
    v += (ghash(x, y, B.w) - 0.5) * 0.1;
    return f1Fin(c, float3(v, v * 0.99, v * 0.96), amt);""") { g ->
            val scr = g.p("scratch")
            val st = if (g.sp == 0) 0 else g.step(g.n * 8)
            val ex = 1.15f * (1f + (g.hash(st, 1) - 0.5f) * (if (g.sp == 0) 0f else 0.3f))
            f4("A", ex, b(g.hash(st, 5) < scr * 0.6f), 0f, b(g.hash(st, 3) < scr))
            f4("B", g.bounds.left + g.hash(st, 2) * g.bounds.width(), g.bounds.left + g.hash(st, 4) * g.bounds.width(), max(0.8f, 0.0008f * g.u), st.toFloat())
        },
        ModType.EKTACHROME_BLUE to rc("""
    float l = lum(c.rgb);
    float3 v = c.rgb;
    float bd = max(0.0, v.b - max(v.r, v.g));
    float bs = 1.0 + bd * 2.5;
    v = satk(v, l, bs); v.b += bd * 0.2;
    float sh = (1.0 - l) * (1.0 - l) * A.x;
    v += float3(-0.05 * sh, 0.01 * sh, 0.08 * sh);
    return f1Fin(c, f1Curve3(v, 0.3), amt);""") { g -> f4("A", g.p("cool")) },
        ModType.LOMO_BURN to rc("""
    $D2
    float l = lum(c.rgb);
    float3 v = satk(c.rgb, l, A.x);
    v = f1Curve3(v, 0.6);
    v = max(float3(0.0), (v - 0.06) * 1.07);
    v.r *= 1.0 + 0.06 * l; v.b *= 1.0 - 0.08 * l;
    v *= 1.0 - A.y * sm(0.15, 1.0, d2);
    return f1Fin(c, v, amt);""") { g -> f4("A", 1f + 0.9f * g.p("punch"), g.p("vignette")) },
        ModType.HOLGA_LEAK to rc("""
    float dx = (x + 0.5 - ctr.x) / rad; float dy = (y + 0.5 - ctr.y) / rad;
    float along = dx * A.x + dy * A.y;
    float perp = -dx * A.y + dy * A.x;
    float nv = A.w > 0.5 ? gnoise(perp * 1.6, 0.5, 0.0) : gnoise(perp * 1.6 + 1.5 * cos(T * B.x * t), 0.5 + 1.5 * sin(T * B.x * t), 0.0);
    float e = 0.1 + 0.6 * nv;
    float lk = sm(e, e + 0.9, along) * A.z;
    float l = lum(c.rgb);
    float3 v = satk(c.rgb, l, 0.9);
    v *= 1.0 - B.y * 0.8 * sm(0.2, 1.1, dx * dx + dy * dy);
    v = 1.0 - (1.0 - v) * (1.0 - leakC.rgb * lk);
    return f1Fin(c, v, amt);""", "uniform float4 leakC;\n") { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("A", cos(a).toFloat(), sin(a).toFloat(), if (g.sp == 0) 1f else 0.75f + 0.25f * g.pulse(g.n), b(g.sp == 0))
            f4("B", g.n.toFloat(), g.p("vignette"))
            color4("leakC", g.col("leak"))
        },
        ModType.INSTAX_SNAP to rc("""
    float l = lum(c.rgb);
    float3 v = satk(c.rgb, l, 1.15);
    v = v * 1.08 + float3(0.06, 0.035, 0.06);
    float hi = sm(0.6, 1.0, l) * A.x * 0.3;
    return f1Fin(c, v + float3(hi, hi * 0.95, hi), amt);""") { g -> f4("A", g.p("bloom")) },
        ModType.SEPIA_BURN to rc("""
    float l = lum(c.rgb);
    float3 base = mix(gp0.rgb, gp1.rgb, l);
    float3 o = mix(base, gp2.rgb, sm(0.6, 1.0, l) * A.x * 0.85);
    return f1Fin(c, o, amt);""", G3) { g ->
            color4("gp0", g.col("dark")); color4("gp1", g.col("light")); color4("gp2", g.col("hot"))
            f4("A", g.p("scorch") * (if (g.sp == 0) 1f else 0.35f + 0.65f * g.pulse(g.n)))
        },
        ModType.PLATINUM_PRINT to rc("""
    float v = f1Curve(lum(c.rgb), -0.25) * 0.94 + 0.03;
    return f1Fin(c, grad3(v, gp0, gp1, gp2).rgb, amt);""", G3) { g -> color4("gp0", g.col("shadow")); color4("gp1", g.col("mid")); color4("gp2", g.col("high")) },
        ModType.BLUEPRINT_FADE to rc("""
    float3 t0 = grad3(lum(c.rgb), gp0, gp1, gp2).rgb;
    return f1Fin(c, mix(float3(1.0), t0, A.x), amt);""", G3) { g ->
            color4("gp0", g.col("dark")); color4("gp1", g.col("mid")); color4("gp2", g.col("paper"))
            val ph = g.fr(g.n * g.t)
            f4("A", if (g.sp == 0) 1f else g.sm(0f, 0.55f, ph) * (1f - g.sm(0.85f, 1f, ph)))
        },
        ModType.REDSCALE_FILM to rc("""
    float l = max(lum(c.rgb), 0.0);
    float3 v = float3(pow(l, 0.65) + (c.r - l) * A.x, pow(l, 1.5) * 0.75 + (c.g - l) * A.x * 0.5, pow(l, 3.2) * 0.35);
    return f1Fin(c, v, amt);""") { g -> f4("A", g.p("keep")) },
        ModType.CCD_COMPACT to rc("""
    $D2
    float l = lum(c.rgb);
    float3 v = f1Curve3(satk(c.rgb, l, 1.15), 0.35);
    float fv = exp(-d2 * 2.2) * 0.22 * A.x;
    float bg = 1.0 - 0.3 * A.x * sm(0.2, 1.0, d2);
    v = (v * bg + fv) * A.y;
    float hi = sm(0.6, 1.0, l);
    v += float3(-0.025 * hi, 0.0, 0.04 * hi);
    return f1Fin(c, v, amt);""") { g -> f4("A", g.p("flash"), 1f + 0.25f * g.p("clip")) },
    )
}
