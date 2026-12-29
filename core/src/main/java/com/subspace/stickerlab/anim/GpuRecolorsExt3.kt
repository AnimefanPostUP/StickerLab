package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/** Ports for [GpuRecolors] of the film looks of `ext/Filter1Fx.kt`; the CPU kernels are the reference. */
object GpuRecolorsExt3 {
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

    val RECOLORS: Map<EffectType, Port> = mapOf(
        EffectType.KODA_MEMORY to rc("""
    float l = lum(c.rgb);
    float3 v = satk(c.rgb, l, A.y);
    v.r += max(0.0, v.r - max(v.g, v.b)) * 0.25;
    v.b -= max(0.0, v.b - max(v.r, v.g)) * 0.12;
    v = f1Curve3(v, A.z);
    float sh = (1.0 - l) * (1.0 - l) * 0.09 * A.x;
    return f1Fin(c, v + float3(sh, sh * 0.35, -sh * 0.6), amt);""") { g -> f4("A", g.p("warmth"), g.p("sat"), g.p("contrast")) },
        EffectType.POLAROID_FADE to rc("""
    $D2
    float l = lum(c.rgb);
    float3 v = satk(c.rgb, l, 0.85);
    v = A.x + v * (1.0 - A.x);
    float hi = sm(0.5, 1.0, l);
    v += B.xyz + hi * C.xyz;
    v *= 1.0 - A.y * 0.8 * sm(0.2, 1.1, d2);
    return f1Fin(c, v, amt);""") { g ->
            f4("A", 0.02f + 0.12f * g.p("lift"), g.p("vignette"))
            val cs = F1_CASTS[g.i("cast").coerceIn(0, 3)]
            f4("B", cs[0], cs[1], cs[2]); f4("C", cs[3], cs[4], cs[5])
        },
        EffectType.DAGUERREOTYPE to rc("""
    float v0 = f1Curve(lum(c.rgb), 0.6);
    float sh = ((x + 0.5 - ctr.x) * A.y + (y + 0.5 - ctr.y) * A.z) / rad * 0.7 - A.x;
    float v = v0 + exp(-sh * sh * 4.0 * A.w) * 0.12;
    float3 o = float3(v * 0.86 + 0.02, v * 0.89 + 0.02, v * 0.93 + 0.03);
    $D2
    float bruise = clamp(d2 * 1.2 - 0.35, 0.0, 1.0);
    float e = 0.4 + v * 0.6;
    o += (edgeC.rgb * e - o) * bruise;
    return f1Fin(c, o, amt);""", "uniform float4 edgeC;\n") { g ->
            val wd = g.p("width"); val dir = sheenDir(g.p("angle"))
            f4("A", if (g.sp == 0) 9f * max(1f, wd) else (2f * g.fr(g.sp * g.t) - 1f) * (1f + max(0f, wd - 1f) * 2f), dir[0], dir[1], 1f / (wd * wd))
            color4("edgeC", g.col("edge"))
        },
        EffectType.TINTYPE to rc("""
    $D2
    float v = f1Curve(pow(max(lum(c.rgb), 0.0), A.x), 0.7);
    v *= 1.0 - A.z * sm(0.3, 1.1, d2);
    v += (ghash(x, y, 1.0) - 0.5) * A.y;
    v *= 0.95;
    return f1Fin(c, v * B.xyz, amt);""") { g ->
            f4("A", 1f + g.p("crush") * 0.8f, g.p("grain") * 0.08f, g.p("vignette"))
            val tn = g.toneOf("tone", 0.8f, 0.82f, 0.85f); f4("B", tn[0], tn[1], tn[2])
        },
        EffectType.ALBUMEN_PRINT to rc("""
    $D2
    float v = f1Curve(lum(c.rgb), A.x) * 0.92 + 0.04;
    v += (1.0 - v) * A.y * 0.85 * sm(0.15, 1.0, d2);
    float4 t0 = grad3(v, gp0, gp1, gp2);
    return f1Fin(c, t0.rgb, amt);""", G3) { g -> f4("A", g.p("contrast"), g.p("fade")); color4("gp0", g.col("shadow")); color4("gp1", g.col("mid")); color4("gp2", g.col("high")) },
        EffectType.AUTOCHROME to rc("""
    float gx = floor(x / A.x); float gy = floor(y / A.x);
    float hh = ghash(gx, gy, 3.0);
    float3 d = hh * 3.0 < 1.0 ? dye1.rgb : (hh * 3.0 < 2.0 ? dye2.rgb : dye3.rgb);
    float l = lum(c.rgb);
    float v = 0.9 + 0.2 * ghash(gx, gy, 9.0);
    float3 o = (satk(c.rgb, l, A.z) + 0.05) * (1.0 + (0.75 + 0.5 * d - 1.0) * A.y) * v;
    return f1Fin(c, o, amt);""", "uniform float4 dye1;\nuniform float4 dye2;\nuniform float4 dye3;\n") { g ->
            f4("A", max(2, ((0.002f + g.p("grain") * 0.01f) * g.u + 0.5f).toInt()).toFloat(), g.p("speck"), g.p("sat"))
            val d1 = g.toneOf("dye1", 1f, 0.55f, 0.35f); f4("dye1", d1[0], d1[1], d1[2], 1f)
            val d2 = g.toneOf("dye2", 0.45f, 1f, 0.5f); f4("dye2", d2[0], d2[1], d2[2], 1f)
            val d3 = g.toneOf("dye3", 0.6f, 0.5f, 1f); f4("dye3", d3[0], d3[1], d3[2], 1f)
        },
        EffectType.TECHNICOLOR_3 to rc("""
    float l = lum(c.rgb);
    float3 v = satk(c.rgb, l, A.x);
    if (A.y > 0.5) { float q = v.g * 0.6 + v.b * 0.4; v.g = q; v.b = q * 0.95; }
    v.r += max(0.0, v.r - max(v.g, v.b)) * 0.3;
    float cy = min(v.g, v.b) * A.z;
    v.g += cy * 0.12; v.b += cy * 0.1;
    v.g += max(0.0, v.g - max(v.r, v.b)) * 0.2;
    return f1Fin(c, f1Curve3(v, A.w), amt);""") { g -> f4("A", 1f + 0.8f * g.p("punch"), b(g.i("strips") == 1), g.p("cyan"), g.p("contrast")) },
        EffectType.NEWSREEL_16 to rc("""
    float v = f1Curve(lum(c.rgb) * A.x, 0.7) + 0.08;
    float px = x + 0.5;
    float3 h1 = abs(px - lnA.xyz); float3 h2 = abs(px - lnB.xyz);
    if (min(min(h1.x, min(h1.y, h1.z)), min(h2.x, min(h2.y, h2.z))) < B.z) v += 0.45;
    v += (ghash(x, y, B.w) - 0.5) * 0.1 * A.y;
    return f1Fin(c, v * C.xyz, amt);""", "uniform float4 lnA;\nuniform float4 lnB;\n") { g ->
            val scr = g.p("scratch")
            val st = if (g.sp == 0) 0 else g.step(g.n * 8)
            val ex = 1.15f * (1f + (g.hash(st, 1) - 0.5f) * (if (g.sp == 0) 0f else 0.3f))
            f4("A", ex, g.p("grain"))
            val xs = g.scratchLines(st, scr); val tn = g.toneOf("tone", 1f, 0.99f, 0.96f)
            f4("lnA", xs[0], xs[1], xs[2]); f4("lnB", xs[3], xs[4], xs[5]); f4("C", tn[0], tn[1], tn[2])
            f4("B", 0f, 0f, max(0.8f, 0.0008f * g.u), st.toFloat())
        },
        EffectType.EKTACHROME_BLUE to rc("""
    $D2
    float l = lum(c.rgb);
    float3 v = c.rgb;
    float bd = max(0.0, v.b - max(v.r, v.g));
    float bs = A.y + bd * 2.5;
    v = satk(v, l, bs); v.b += bd * 0.2;
    float sh = (1.0 - l) * (1.0 - l) * A.x;
    v += float3(-0.05 * sh, 0.01 * sh, 0.08 * sh);
    v = f1Curve3(v, A.z);
    v *= 1.0 - A.w * 0.8 * sm(0.2, 1.1, d2);
    return f1Fin(c, v, amt);""") { g -> f4("A", g.p("cool"), g.p("sat"), g.p("contrast"), g.p("vignette")) },
        EffectType.LOMO_BURN to rc("""
    $D2
    float l = lum(c.rgb);
    float3 v = satk(c.rgb, l, A.x);
    v = f1Curve3(v, A.z);
    v = max(float3(0.0), (v - 0.06) * 1.07);
    v *= 1.0 + B.xyz * l;
    float vv = 1.0 - A.y * sm(0.15, 1.0, d2);
    v = v * vv + cornerC.rgb * (1.0 - vv);
    return f1Fin(c, v, amt);""", "uniform float4 cornerC;\n") { g ->
            f4("A", 1f + 0.9f * g.p("punch"), g.p("vignette"), g.p("contrast"))
            val cs = F1_LOMO[g.i("cast").coerceIn(0, 3)]; f4("B", cs[0], cs[1], cs[2])
            color4("cornerC", g.col("corner"))
        },
        EffectType.HOLGA_LEAK to rc("""
    float dx = (x + 0.5 - ctr.x) / rad; float dy = (y + 0.5 - ctr.y) / rad;
    float along = dx * A.x + dy * A.y;
    if (B.w > 0.5) along = abs(along);
    float perp = -dx * A.y + dy * A.x;
    float nv = A.w > 0.5 ? gnoise(perp * 1.6, 0.5, 0.0) : gnoise(perp * 1.6 + 1.5 * cos(T * B.x * t), 0.5 + 1.5 * sin(T * B.x * t), 0.0);
    float e = 0.1 + 0.6 * nv - B.z;
    float lk = sm(e, e + 0.9, along) * A.z;
    float l = lum(c.rgb);
    float3 v = satk(c.rgb, l, 0.9);
    v *= 1.0 - B.y * 0.8 * sm(0.2, 1.1, dx * dx + dy * dy);
    v = 1.0 - (1.0 - v) * (1.0 - mix(leakC.rgb, leakC2.rgb, C.x * sm(0.35, 0.9, along)) * lk);
    return f1Fin(c, v, amt);""", "uniform float4 leakC;\nuniform float4 leakC2;\n") { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("A", cos(a).toFloat(), sin(a).toFloat(), if (g.sp == 0) 1f else 0.75f + 0.25f * g.pulse(g.n), b(g.sp == 0))
            f4("B", g.n.toFloat(), g.p("vignette"), g.p("reach") * 0.8f, b(g.i("both") != 0))
            f4("C", b(g.i("two") != 0))
            color4("leakC2", g.col("leak2"))
            color4("leakC", g.col("leak"))
        },
        EffectType.INSTAX_SNAP to rc("""
    $D2
    float l = lum(c.rgb);
    float3 v = satk(c.rgb, l, A.y);
    v = v * 1.08 + float3(0.06, 0.035, 0.06);
    float hi = sm(0.6, 1.0, l) * A.x * 0.3;
    v += float3(hi + A.z * 0.08, hi * 0.95, hi - A.z * 0.12);
    v *= 1.0 - A.w * 0.8 * sm(0.2, 1.1, d2);
    return f1Fin(c, v, amt);""") { g -> f4("A", g.p("bloom"), g.p("sat"), g.p("warm"), g.p("vignette")) },
        EffectType.SEPIA_BURN to rc("""
    $D2
    float l = f1Curve(lum(c.rgb), A.w);
    float wt = A.y < 0.5 ? sm(0.6, 1.0, l) : (A.y < 1.5 ? sm(0.15, 1.0, d2) : 1.0 - sm(0.05, 0.5, l));
    if (A.z > 0.0) {
        float qx = x / B.x; float qy = y / B.x;
        float nz = gnoise(qx, qy, 6.0) * 0.57 + gnoise(qx * 2.03, qy * 2.03, 13.0) * 0.29 + gnoise(qx * 4.1, qy * 4.1, 19.0) * 0.14;
        wt *= 1.0 - A.z * (1.0 - sm(0.3, 0.7, nz));
    }
    float3 base = mix(gp0.rgb, gp1.rgb, l);
    float3 o = mix(base, gp2.rgb, wt * A.x * 0.85);
    return f1Fin(c, o, amt);""", G3) { g ->
            color4("gp0", g.col("dark")); color4("gp1", g.col("light")); color4("gp2", g.col("hot"))
            f4("A", g.p("scorch") * (if (g.sp == 0) 1f else 0.35f + 0.65f * g.pulse(g.n)), g.i("where").toFloat(), g.p("rough"), g.p("contrast"))
            f4("B", max(2f, g.rad * 0.35f))
        },
        EffectType.PLATINUM_PRINT to rc("""
    $D2
    float v = f1Curve(lum(c.rgb), A.x) * 0.94 + 0.03 + (ghash(x, y, 1.0) - 0.5) * A.y;
    v *= 1.0 - A.z * 0.8 * sm(0.2, 1.1, d2);
    return f1Fin(c, grad3(v, gp0, gp1, gp2).rgb, amt);""", G3) { g -> f4("A", g.p("contrast"), g.p("grain") * 0.18f, g.p("vignette")); color4("gp0", g.col("shadow")); color4("gp1", g.col("mid")); color4("gp2", g.col("high")) },
        EffectType.BLUEPRINT_FADE to rc("""
    $D2
    float kq = A.x;
    if (A.y > 0.5) {
        float q = A.y < 1.5 ? (y + 0.5 - bnd.y) / max(bnd.w - bnd.y, 1.0) : (A.y < 2.5 ? (x + 0.5 - bnd.x) / max(bnd.z - bnd.x, 1.0) : d2);
        q = clamp(q, 0.0, 1.0);
        kq = sm(q * 0.4, q * 0.4 + 0.15, A.z) * B.x;
    }
    float l0 = lum(c.rgb);
    float3 t0 = grad3(A.w > 0.5 ? 1.0 - l0 : l0, gp0, gp1, gp2).rgb;
    return f1Fin(c, mix(float3(1.0), t0, kq), amt);""", G3) { g ->
            color4("gp0", g.col("dark")); color4("gp1", g.col("mid")); color4("gp2", g.col("paper"))
            val ph = g.fr(g.n * g.t)
            f4("A", if (g.sp == 0) 1f else g.sm(0f, 0.55f, ph) * (1f - g.sm(0.85f, 1f, ph)), if (g.sp == 0) 0f else g.i("way").toFloat(), ph, b(g.i("invert") != 0))
            f4("B", 1f - g.sm(0.85f, 1f, ph))
        },
        EffectType.REDSCALE_FILM to rc("""
    float l = max(lum(c.rgb), 0.0);
    float le = l * A.y;
    float3 s3 = float3(pow(le, 0.65), pow(le, 1.5) * 0.75, pow(le, 3.2) * 0.35);
    float3 v = A.z < 0.5 ? s3 : (A.z < 1.5 ? s3.zyx : (A.z < 2.5 ? s3.yxz : s3.yzx));
    v += float3((c.r - l) * A.x, (c.g - l) * A.x * 0.5, 0.0);
    return f1Fin(c, v, amt);""") { g -> f4("A", g.p("keep"), 2f.pow(g.p("expo")), g.i("scale").toFloat()) },
        EffectType.CCD_COMPACT to rc("""
    $D2
    d2 *= A.z;
    float l = lum(c.rgb);
    float3 v = f1Curve3(satk(c.rgb, l, 1.15), 0.35);
    float fv = exp(-d2 * 2.2) * 0.22 * A.x;
    float bg = 1.0 - 0.3 * A.x * sm(0.2, 1.0, d2);
    v = (v * bg + fv) * A.y;
    float hi = sm(0.6, 1.0, l);
    v += float3(-0.025 * hi, 0.0, 0.04 * hi) * A.w;
    v += (float3(ghash(x, y, 1.0), ghash(x, y, 2.0), ghash(x, y, 3.0)) - 0.5) * B.x;
    return f1Fin(c, v, amt);""") { g -> f4("A", g.p("flash"), 1f + 0.25f * g.p("clip"), 1f / (g.p("spot") * g.p("spot")), g.p("cool")); f4("B", g.p("noise") * 0.25f) },
    )
}
