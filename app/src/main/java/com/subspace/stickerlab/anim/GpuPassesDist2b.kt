package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.ModType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/**
 * Distance-based passes of GenFx11a / GenFx11b / GenFx14d: EMBROIDERY, SHRINK_WRAP, SILHOUETTE, WIGGLEGRAM, SHAPE_RIPPLES.
 *
 * Not ported: STENCIL_SPRAY (its ink mask is a luminance threshold of the layer, but the distance
 * pack is made from the alpha; and the drips are an unbounded scan down each column).
 */
internal object GpuPassesDist2b {
    private const val TAU = 6.2831855f

    /** Gx.heightOf (dome of the inside distance, blurred 5 x 5 taps) for WIGGLEGRAM's "Shape" depth. */
    private const val HEIGHT = """
float hraw(float x, float y, float bv) {
    float k = clamp(dist(x, y) / max(bv, 1.0), 0.0, 1.0);
    return sqrt(1.0 - (1.0 - k) * (1.0 - k));
}
float hbl(float x, float y, float bv) {
    float r = max(1.0, floor(max(bv, 1.0) * 0.15 + 0.5));
    float s = r > 1.5 ? max(1.0, floor(r * 0.71 + 0.5)) : 1.0;
    float sum = 0.0;
    for (int j = -2; j <= 2; j++) {
        for (int i = -2; i <= 2; i++) {
            float wt = (3.0 - abs(float(i))) * (3.0 - abs(float(j)));
            sum += wt * hraw(x + float(i) * s, y + float(j) * s, bv);
        }
    }
    return sum / 81.0;
}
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

    val PORTS: Map<ModType, DistPort> = mapOf(
        ModType.EMBROIDERY to DistPort(Port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float sw = A.x; float sl = A.y; float bw = A.z; float a0 = A.w;
    float dd = dist(x, y);
    if (dd < bw) {
        float st = fract((x + y) / (sw * 1.4));
        float k = 0.65 + 0.4 * sin(PI * st);
        return o4(c1.rgb * k + 0.04, s.a);
    }
    float3 q = floor(s.rgb * 4.0 + 0.5);
    float rid = q.r * 25.0 + q.g * 5.0 + q.b;
    float a = a0 + (ghash(rid, 0.0, 3.0) - 0.5) * 1.1; float ca = cos(a); float sa = sin(a);
    float across = (x * -sa + y * ca) / sw; float row = floor(across);
    float along = (x * ca + y * sa) / sl + ghash(row, rid, 5.0);
    float k = 0.72 + 0.3 * sin(PI * fract(across));
    if (fract(along) > 0.93) k *= 0.7;
    float shv = 0.0;
    if (sp != 0.0) { float e = (fract((x * ca + y * sa) / (rad * 2.5) - B.x) - 0.5) * 5.0; shv = exp(-e * e) * 0.22; }
    return o4(q / 4.0 * k + shv, s.a);""", "uniform float4 c1;") { g ->
            val sw = max(1.2f, g.u * 0.006f); val sl = max(2f, (0.01f + g.p("size") * 0.04f) * g.u)
            val bw = (0.005f + g.p("border") * 0.03f) * g.u
            val a0 = Math.toRadians(g.p("angle").toDouble()).toFloat()
            f4("A", sw, sl, bw, a0); f4("B", g.sp * g.t)
            color4("c1", g.col("border"))
        }, outside = false) { (0.005f + p("border") * 0.03f) * u + 3f + 3f },

        ModType.SHRINK_WRAP to DistPort(Port("""
    float4 s = float4(content.eval(p));
    float mg = A.x; float sc = A.y;
    float film = s.a > 0.0 ? 1.0 : clamp(mg - dist(x, y) + 0.5, 0.0, 1.0);
    if (film <= 0.0) return half4(s);
    float3 v = vor(x, y, sc, 0.0); float fa = T * v.z; float ed = v.y;
    float spec = pow(clamp(cos(fa) * A.z + sin(fa) * A.w, 0.0, 1.0), 14.0) * amt;
    float crease = (1.0 - sm(0.0, 0.06, ed)) * 0.25;
    float gl = clamp(spec + crease, 0.0, 1.0);
    float4 base = s.a > 0.0 ? s : float4(float3(0xF0, 0xF6, 0xFF) / 255.0 * (46.0 / 255.0 * film), 46.0 / 255.0 * film);
    float ta = gl * 230.0 / 255.0 * film;
    return half4(float4(float3(ta), ta) + base * (1.0 - ta));""") { g ->
            val mg = (0.005f + g.p("margin") * 0.04f) * g.u; val sc = max(3f, (0.03f + g.p("size") * 0.12f) * g.u)
            val la = TAU * (if (g.sp == 0) 0.125f else g.sp * g.t)
            f4("A", mg, sc, cos(la), sin(la))
        }, outside = true) { (0.005f + p("margin") * 0.04f) * u + 2f },

        ModType.SILHOUETTE to DistPort(Port("""
    float4 s = here(p);
    float rw = A.x; float lx = A.y; float ly = A.z;
    float4 outc = float4(0.0);
    if (!none(s)) {
        float2 gr = alphaGrad(x, y);
        float gl = max(sqrt(dot(gr, gr)), 1e-5);
        float facing = clamp((-gr.x * lx - gr.y * ly) / gl, 0.0, 1.0);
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
            f4("B", g.cx + lx * g.rad * 0.25f, g.cy + ly * g.rad * 0.25f, g.rad * 1.2f)
            color4("c1", g.col("shadow")); color4("c2", g.col("rim")); color4("c3", g.col("sky"))
        }, outside = false) { (0.004f + p("rim") * 0.025f) * u + 2f },

        ModType.WIGGLEGRAM to DistPort(Port("""
    float sh = A.x;
    float x1 = x + 0.5 - sh * (depthAt(x, y) - 0.5) * 2.0;
    float x2 = x + 0.5 - sh * (depthBil(x1, y) - 0.5) * 2.0;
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
            f4("A", sh, g.rad * 0.5f); f4("B", b(g.i("depth") == 1))
        }, outside = false) { if (i("depth") == 1) 1f else rad * 0.5f * 1.5f + 2f },

        ModType.SHAPE_RIPPLES to DistPort(Port("""
    float4 s = float4(content.eval(p));
    float per = A.x;
    float d = dist(x, y);
    float v = 0.5 + 0.5 * cos(T * (d / per - sp * t));
    float k = clamp((v - 0.5) * per * 0.6 + 0.5, 0.0, 1.0);
    float4 m = mix(c1, c2, k);
    return half4(s + float4(m.rgb * m.a, m.a) * (1.0 - s.a));""", "uniform float4 c1;\nuniform float4 c2;") { g ->
            f4("A", max(3f, (0.02f + g.p("size") * 0.12f) * g.u))
            color4("c1", g.col("a")); color4("c2", g.col("b"))
        }, outside = true) { (w + h).toFloat() },
    )
}
