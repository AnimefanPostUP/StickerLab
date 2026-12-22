package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.ModType
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

/** Ports for [GpuRecolors] of the camera / reaction / meme recolors of `ext/Mixed1Fx.kt`; the CPU kernels are the reference. */
internal object GpuRecolorsExt7 {
    private fun rc(body: String, uniforms: String = "", set: RuntimeShader.(Gx) -> Unit = {}) =
        Port(body, GpuRecolorsMore.HELP + uniforms, set)

    /** The glyph (0..5, −1 = space) of character [ci] of "YOU DIED". */
    private const val YD = """
uniform float4 tcol;
uniform float gly[42];
float ydChar(float ci) {
    if (ci < 0.5) return 0.0;
    if (ci < 1.5) return 1.0;
    if (ci < 2.5) return 2.0;
    if (ci < 3.5) return -1.0;
    if (ci < 4.5) return 3.0;
    if (ci < 5.5) return 4.0;
    if (ci < 6.5) return 5.0;
    return 3.0;
}
"""
    private val GLYPHS = floatArrayOf(
        17f, 17f, 10f, 4f, 4f, 4f, 4f,
        14f, 17f, 17f, 17f, 17f, 17f, 14f,
        17f, 17f, 17f, 17f, 17f, 17f, 14f,
        30f, 17f, 17f, 17f, 17f, 17f, 30f,
        14f, 4f, 4f, 4f, 4f, 4f, 14f,
        31f, 16f, 16f, 30f, 16f, 16f, 31f,
    )

    val RECOLORS: Map<ModType, Port> = mapOf(
        ModType.FILTER_SPIN to rc("""
    float q = cos(A.x + (x - ctr.x) / rad * A.y * 0.5);
    float pol = A.z * q * q;
    float3 v = c.rgb;
    float mx = max(v.r, max(v.g, v.b)); float mn = min(v.r, min(v.g, v.b)); float l = lum(v);
    float glare = sm(0.6, 0.95, l) * (1.0 - (mx - mn));
    float bl = clamp((v.b - v.r) * 2.5, 0.0, 1.0) * A.w;
    float k1 = 1.0 - glare * pol * 0.35 - bl * pol * 0.3;
    float sk = 1.0 + pol * 0.5 + bl * pol * 0.4;
    return float4(clamp((l + (v - l) * sk) * k1, 0.0, 1.0), c.a);""") { g ->
            f4("A", PIF * g.n * g.t, g.p("spread") * 1.5f, g.amt, g.p("sky"))
        },
        ModType.ND_FADE to rc("""
    float d = ((x - ctr.x) * A.x - (y - ctr.y) * A.y) / rad;
    float cover = sm(A.z - A.w, A.z + A.w, d);
    float gn = exp(-B.x * cover);
    return float4(clamp(c.rgb * gn * float3(1.0 + 0.03 * cover, 1.0, 1.0 - 0.03 * cover), 0.0, 1.0), c.a);""") { g ->
            val a = Math.toRadians(g.p("angle").toDouble()).toFloat()
            f4("A", sin(a), cos(a), if (g.sp == 0) 0f else 0.45f * g.osc(g.n), 0.05f + g.p("soft") * 1.2f)
            f4("B", g.p("stops") * 0.6931472f)
        },
        ModType.TIMELAPSE_RAMP to rc("""
    float li = sm(0.72, 0.95, lum(c.rgb)) * A.w;
    float g2 = mix(A.x, 1.05, li);
    float3 v = c.rgb * g2 * B.xyz + float3(li * 0.1, 0.0, -li * 0.1);
    float ll = lum(v);
    return float4(clamp(ll + (v - ll) * B.w, 0.0, 1.0), c.a);""") { g ->
            val ph = g.fr(g.t * g.n); val d = 0.5f - 0.5f * cos(TAU * ph)
            val warmK = 4f * d * (1f - d) * g.p("warm"); val blue = d * d * g.amt
            f4("A", 1f - d * g.amt * 0.78f, warmK, blue, g.p("lights") * d)
            f4("B", 1f + 0.25f * warmK - 0.3f * blue, 1f + 0.05f * warmK - 0.12f * blue, 1f - 0.35f * warmK + 0.25f * blue, 1f - 0.4f * blue)
        },
        ModType.PHOTO_BURST_FLASH to rc("""
    float yy = B.x < 0.5 ? (y - bnd.y) / max(bnd.w - bnd.y, 1.0) : (x - bnd.x) / max(bnd.z - bnd.x, 1.0);
    float m = A.x < 0.5 ? 0.0 : (A.x < 1.5 ? 1.0 - sm(A.y - 0.02, A.y + 0.02, yy) : sm(A.y - 0.02, A.y + 0.02, yy));
    float3 v = c.rgb * (1.0 - m * A.z * 0.92);
    float l = lum(v);
    v = mix(v, float3(l), A.w * 0.3);
    v = v * (1.0 + A.w * 1.5) + A.w * 0.35;
    return float4(clamp(v, 0.0, 1.0), c.a);""") { g ->
            val f0 = g.fr(g.t * g.n)
            val mode = if (f0 < 0.08f) 1 else if (f0 < 0.16f) 2 else 0
            val e = if (mode == 1) f0 / 0.08f else (f0 - 0.08f) / 0.08f
            val fl = if (f0 >= 0.16f) g.amt * exp(-(f0 - 0.16f) * 14f) else 0f
            f4("A", mode.toFloat(), e, g.p("blade"), fl)
            f4("B", if (g.i("dir") == 1) 1f else 0f)
        },
        ModType.DEAD_INSIDE to rc("""
    float l = lum(c.rgb);
    float3 v = mix(c.rgb, float3(l), A.x * 0.92);
    v = (0.5 + (v - 0.5) * B.w) * 0.94;
    float nx = x / A.z; float ny = y / A.z;
    float nz = A.w < 0.5 ? gnoise(nx, ny, 3.0) : gnoise(nx + cos(T * B.z * t), ny + sin(T * B.z * t), 3.0);
    float low = clamp((y - B.x) / B.y, 0.0, 1.0);
    float fw = A.y * (0.25 + 0.75 * low) * (0.5 + 0.5 * nz) * 0.7;
    return float4(clamp(mix(v, fogc.rgb, fw), 0.0, 1.0), c.a);""", "uniform float4 fogc;\n") { g ->
            val k = if (g.sp == 0) 1f else 0.65f + 0.35f * g.pulse(g.n)
            val drain = g.amt * k
            f4("A", drain, g.p("fog") * k, max(2f, g.u * 0.12f), if (g.sp == 0) 0f else 1f)
            f4("B", g.bounds.top, max(1f, g.bounds.height()), g.n.toFloat(), 1f - 0.35f * drain)
            color4("fogc", g.col("fog"))
        },
        ModType.YOU_DIED to rc("""
    float dx = (x + 0.5 - ctr.x) / (rad * 1.5); float dy = (y + 0.5 - ctr.y) / (rad * 1.5);
    float vd = sm(0.2, 1.3, sqrt(dx * dx + dy * dy));
    float dark = A.x * (0.35 + 0.65 * vd);
    float band = (1.0 - sm(B.y * 0.35, B.y * 0.6, abs(y + 0.5 - ctr.y))) * B.z;
    float l = lum(c.rgb);
    float3 v = mix(c.rgb, float3(l), C.x * 0.5) * ((1.0 - dark) * (1.0 - band));
    if (B.w > 0.5 && A.y > 0.0) {
        float gx = (x + 0.5 - A.w) / A.z; float gy = (y + 0.5 - B.x) / A.z;
        if (gx >= 0.0 && gx < 47.0 && gy >= 0.0 && gy < 7.0) {
            float ci = floor(gx / 6.0); float cc = floor(gx) - ci * 6.0; float row = floor(gy);
            float gi = ydChar(ci);
            if (cc < 4.5 && gi > -0.5) {
                float idx = gi * 7.0 + row;
                float bits = 0.0;
                for (int i = 0; i < 42; i++) { if (float(i) == idx) bits = gly[i]; }
                if (mod(floor(bits / exp2(4.0 - cc)), 2.0) > 0.5) v = mix(v, tcol.rgb, A.y);
            }
        }
    }
    return float4(clamp(v, 0.0, 1.0), c.a);""", YD) { g ->
            val ph = g.fr(g.t * g.n)
            val out = 1f - g.sm(0.88f, 1f, ph)
            val env = g.sm(0f, 0.45f, ph) * out; val envT = g.sm(0.2f, 0.7f, ph) * out
            val show = g.i("showText") != 0
            val textW = max(8f, g.bounds.width() * (0.45f + 0.5f * g.p("size"))); val cell = textW / 47f
            f4("A", env * g.amt, envT, cell, g.cx - textW / 2f)
            f4("B", g.cy - 3.5f * cell, cell * 7f * 1.6f, if (show) env * 0.55f * g.amt else 0f, if (show) 1f else 0f)
            f4("C", env)
            color4("tcol", g.col("color"))
            setFloatUniform("gly", GLYPHS)
        },
        ModType.BACKROOMS_HUM to rc("""
    float fl0 = 0.55 + (lum(c.rgb) - 0.5) * 0.55;
    float m = 0.35 + 0.85 * fl0;
    float fx0 = fract(x / A.y); float fy0 = fract(y / (A.y * 1.5));
    float stripe = 1.0 - sm(0.02, 0.06, min(fx0, 1.0 - fx0));
    float dd = abs(fx0 - 0.5) + abs(fy0 - 0.5);
    float ring = 1.0 - sm(0.02, 0.06, abs(dd - 0.22));
    float q = A.x * (1.0 - A.z * max(stripe * 0.7, ring));
    return float4(clamp(mix(c.rgb, tint.rgb * m, A.w) * q, 0.0, 1.0), c.a);""", "uniform float4 tint;\n") { g ->
            val k = if (g.sp == 0) 0 else g.step(g.n)
            val fl = if (g.sp == 0) 1f else 1f - 0.06f * g.amt * g.hash(k, 1) - (if (g.hash(k, 2) > 0.9f) 0.08f * g.amt else 0f)
            f4("A", fl, max(4f, g.u * (0.03f + 0.08f * g.p("size"))), g.p("wall") * g.amt * 0.14f, g.amt * 0.85f)
            color4("tint", g.col("tint"))
        },
        ModType.LIMINAL_FLUORESCENT to rc("""
    float l = lum(c.rgb);
    float light = (1.08 - 0.25 * clamp((y - C.x) / C.y, 0.0, 1.0) * A.y) * A.x;
    float3 v = A.z + mix(c.rgb, float3(l), 0.35 * A.y) * (1.0 - A.z);
    return float4(clamp(v * B.xyz * light, 0.0, 1.0), c.a);""") { g ->
            val k = if (g.sp == 0) 0 else g.step(g.n); val fk = if (g.sp == 0) 0f else g.p("flicker")
            val fl = (1f - fk * 0.07f * g.hash(k, 1)) * (if (g.hash(k, 3) > 0.93f) 1f - 0.35f * fk else 1f)
            val a0 = g.amt; val tc = g.col("tint")
            f4("A", fl, a0, 0.06f * a0)
            f4("B", g.lerp(1f, g.rf(tc) * 1.1f, a0 * 0.7f), g.lerp(1f, g.gf(tc) * 1.1f, a0 * 0.7f), g.lerp(1f, g.bf(tc) * 1.1f, a0 * 0.7f))
            f4("C", g.bounds.top, max(1f, g.bounds.height()))
        },
    )
}
