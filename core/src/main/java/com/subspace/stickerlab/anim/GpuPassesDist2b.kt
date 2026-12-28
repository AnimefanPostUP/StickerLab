package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/**
 * Distance-based passes of GenFx11a / GenFx11b / GenFx14d: EMBROIDERY, SHRINK_WRAP, SILHOUETTE, WIGGLEGRAM, SHAPE_RIPPLES.
 *
 * STENCIL_SPRAY is in [GpuChains].
 */
object GpuPassesDist2b {
    private const val TAU = 6.2831855f

    /** Gx.heightOf (dome of the inside distance, blurred 5 x 5 taps) for WIGGLEGRAM's "Shape" depth. */
    private const val HEIGHT = GpuPassesStyle.HEIGHT + """
float depthAt(float x, float y) {
    float cx0 = clamp(x, 0.0, wh.x - 1.0); float cy0 = clamp(y, 0.0, wh.y - 1.0);
    if (B.x > 0.5) return lum(atc(cx0, cy0).rgb);
    return hbl(cx0, cy0, A.y);
}
// Px.bil of the depth at a pixel-center coordinate (fx in pixel units: index = fx - 0.5)
float depthBil(float fx, float y) {
    float q = fx - 0.5; float i0 = floor(q); float f = q - i0;
    return mix(depthAt(i0, y), depthAt(i0 + 1.0, y), f);
}
"""

    /** Alpha gradient of the twice-box-blurred (r = 2) alpha: triangle kernel, differenced analytically. */
    private const val SILH = """
uniform float4 c1;
uniform float4 c2;
uniform float4 c3;
float2 alphaGrad(float x, float y) {
    float gx = 0.0; float gy = 0.0;
    for (int j = -4; j <= 4; j++) {
        float wj = 5.0 - abs(float(j));
        for (int m = -5; m <= 5; m++) {
            float dk = max(0.0, 5.0 - abs(float(m) - 1.0)) - max(0.0, 5.0 - abs(float(m) + 1.0));
            gx += wj * dk * atc(x + float(m), y + float(j)).a;
            gy += wj * dk * atc(x + float(j), y + float(m)).a;
        }
    }
    return float2(gx, gy) / 625.0;
}
"""

    val PORTS: Map<EffectType, DistPort> = mapOf(
        EffectType.EMBROIDERY to DistPort(Port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float sw = A.x; float sl = A.y; float bw = A.z; float a0 = A.w;
    float dd = dist(x, y);
    float rx = x - frameOrg.x; float ry = y - frameOrg.y;
    if (dd < bw) {
        float st = fract((rx + ry) / (sw * 1.4));
        float k = 0.65 + 0.4 * sin(PI * st);
        return o4(c1.rgb * k + 0.04, s.a);
    }
    float3 q = floor(s.rgb * B.y + 0.5);
    float rid = q.r * 25.0 + q.g * 5.0 + q.b;
    float a = a0 + (ghash(rid, 0.0, 3.0) - 0.5) * B.z; float ca = cos(a); float sa = sin(a);
    float across = (rx * -sa + ry * ca) / sw; float row = floor(across);
    float along = (rx * ca + ry * sa) / sl + ghash(row, rid, 5.0);
    float k = 0.72 + 0.3 * sin(PI * fract(across));
    if (fract(along) > 0.93) k *= 0.7;
    float shv = 0.0;
    if (sp != 0.0) { float e = (fract((rx * ca + ry * sa) / (rad * 2.5) - B.x) - 0.5) * 5.0; shv = exp(-e * e) * 0.22; }
    return o4(q / B.y * k + shv, s.a);""", "uniform float4 c1;") { g ->
            val sw = max(1.2f, g.u * 0.006f) * g.p("thread"); val sl = max(2f, (0.01f + g.p("size") * 0.04f) * g.u)
            val bw = (0.005f + g.p("border") * 0.03f) * g.u
            val a0 = Math.toRadians(g.p("angle").toDouble()).toFloat()
            f4("A", sw, sl, bw, a0); f4("B", g.sp * g.t, g.i("colors").toFloat(), g.p("spread"))
            color4("c1", g.col("border"))
        }, outside = false) { (0.005f + p("border") * 0.03f) * u + 3f + 3f },

        EffectType.SHRINK_WRAP to DistPort(Port("""
    float4 s = float4(content.eval(p));
    float mg = A.x; float sc = A.y;
    float film = s.a > 0.0 ? 1.0 : clamp(mg - dist(x, y) + 0.5, 0.0, 1.0);
    if (film <= 0.0) return half4(s);
    float3 v = vor(x - frameOrg.x, y - frameOrg.y, sc, 0.0); float fa = T * v.z; float ed = v.y;
    float spec = pow(clamp(cos(fa) * A.z + sin(fa) * A.w, 0.0, 1.0), 14.0) * amt;
    float crease = (1.0 - sm(0.0, 0.06, ed)) * B.x;
    float gl = clamp(spec + crease, 0.0, 1.0);
    float4 base = s.a > 0.0 ? s : float4(fc.rgb * (B.y * film), B.y * film);
    float ta = gl * 230.0 / 255.0 * film;
    return half4(float4(float3(ta), ta) + base * (1.0 - ta));""", "uniform float4 fc;\n") { g ->
            val mg = (0.005f + g.p("margin") * 0.04f) * g.u; val sc = max(3f, (0.03f + g.p("size") * 0.12f) * g.u)
            val la = TAU * (if (g.sp == 0) 0.125f else g.sp * g.t)
            f4("A", mg, sc, cos(la), sin(la)); f4("B", g.p("crease"), g.i("haze") / 255f); color4("fc", g.col("film"))
        }, outside = true) { (0.005f + p("margin") * 0.04f) * u + 2f },

        EffectType.SILHOUETTE to DistPort(Port("""
    float4 s = here(p);
    float rw = A.x; float lx = A.y; float ly = A.z;
    float4 outc = float4(0.0);
    if (!none(s)) {
        float2 gr = alphaGrad(x, y);
        float gl = max(sqrt(dot(gr, gr)), 1e-5);
        float facing = clamp((-gr.x * lx - gr.y * ly) / gl, 0.0, 1.0);
        if (B.w > 0.5) facing = 1.0;
        float rim = pow(1.0 - clamp(dist(x, y) / rw, 0.0, 1.0), 1.5) * facing;
        outc = float4(mix(c1.rgb, c2.rgb, rim) * s.a, s.a);
    }
    if (A.w > 0.5) {
        float dd = length(float2(x - B.x, y - B.y)) / B.z;
        if (dd < 1.0) {
            float3 gc = mix(float3(1.0), c3.rgb, sm(0.0, 0.45, dd));
            float ga = (1.0 - sm(0.55, 1.0, dd)) * 0.95;
            outc = outc + float4(gc * ga, ga) * (1.0 - outc.a);
        }
    }
    return half4(outc);""", SILH) { g ->
            val rw = (0.004f + g.p("rim") * 0.025f) * g.u
            val a = Math.toRadians((g.p("angle") + (if (g.sp == 0) 0f else 25f * g.osc(g.sp))).toDouble()).toFloat()
            val lx = cos(a); val ly = sin(a)
            f4("A", rw, lx, ly, b(g.p("sun") > 0.5f))
            f4("B", g.cx + lx * g.rad * g.p("away"), g.cy + ly * g.rad * g.p("away"), g.rad * 1.2f * g.p("sunSize"), b(g.i("all") == 1))
            color4("c1", g.col("shadow")); color4("c2", g.col("rim")); color4("c3", g.col("sky"))
        }, outside = false) { (0.004f + p("rim") * 0.025f) * u + 2f },

        EffectType.WIGGLEGRAM to DistPort(Port("""
    float sh = A.x;
    if (B.y < 0.99999) {
        float2 way = float2(B.y, B.z);
        float2 q1 = float2(x, y) + 0.5 - way * sh * (depthAt(x, y) - B.w) * 2.0;
        float ya = floor(q1.y - 0.5);
        float de = mix(depthBil(q1.x, ya), depthBil(q1.x, ya + 1.0), q1.y - 0.5 - ya);
        float2 q2 = float2(x, y) + 0.5 - way * sh * (de - B.w) * 2.0;
        if (q2.x < 0.0 || q2.x >= wh.x || q2.y < 0.0 || q2.y >= wh.y) return half4(0);
        return half4(content.eval(q2));
    }
    float x1 = x + 0.5 - sh * (depthAt(x, y) - B.w) * 2.0;
    float x2 = x + 0.5 - sh * (depthBil(x1, y) - B.w) * 2.0;
    if (x2 < 0.0 || x2 >= wh.x) return half4(0);
    return half4(content.eval(float2(x2, y + 0.5)));""", HEIGHT) { g ->
            var sh = 0f
            if (g.amt > 0f) {
                val q = g.n * g.t; val fq = q - floor(q)
                val v = if (g.p("choppy") > 0.5f) intArrayOf(-1, 0, 1, 0)[(fq * 4f).toInt().coerceIn(0, 3)].toFloat()
                else sin(TAU * g.n * g.t)
                sh = g.amt * 0.07f * g.u * v
                if (abs(sh) < 0.01f) sh = 0f
            }
            f4("A", sh, g.rad * 0.5f); val aa = g.p("angle") * PIF / 180f
            f4("B", b(g.i("depth") == 1), if (g.p("angle") == 0f) 1f else kotlin.math.min(0.9999f, cos(aa)), sin(aa), g.p("focus"))
        }, outside = false) { if (i("depth") == 1) 1f else rad * 0.5f * 1.5f + 2f },

        EffectType.SHAPE_RIPPLES to DistPort(Port("""
    float4 s = float4(content.eval(p));
    float per = A.x;
    float d = dist(x, y);
    float v = 0.5 + 0.5 * cos(T * (d / per - sp * t));
    float k = clamp((v - A.y) * A.z + 0.5, 0.0, 1.0);
    float4 m = mix(c1, c2, k); m.a *= 1.0 - A.w * clamp(d / B.x, 0.0, 1.0);
    return half4(s + float4(m.rgb * m.a, m.a) * (1.0 - s.a));""", "uniform float4 c1;\nuniform float4 c2;") { g ->
            val per = max(3f, (0.02f + g.p("size") * 0.12f) * g.u)
            f4("A", per, 0.5f + g.p("share"), g.lerp(per * 0.6f, 1f, g.p("soft")), g.p("fade")); f4("B", (g.w + g.h) * 0.4f)
            color4("c1", g.col("a")); color4("c2", g.col("b"))
        }, outside = true) { (w + h).toFloat() },
    )
}
