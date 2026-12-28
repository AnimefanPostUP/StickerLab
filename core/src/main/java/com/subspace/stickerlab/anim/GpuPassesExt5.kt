package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pass ports ([GpuPasses] body format) of the color / filter passes of `ext/Mixed1Fx.kt` (the CPU kernels
 * are the reference). Edge maps are PLIB's `sobel` (= [Px.edges] of the alpha-weighted lums), blurs the
 * sparse-tap triangle (`blurPm`, `blurLum`); GEL_FLASH_RIM reads the inside distance ([DIST]).
 */
object GpuPassesExt5 {
    private const val H = """
float cl1(float v) { return clamp(v, 0.0, 1.0); }
// the alpha-weighted blurred color around (x, y) (straight); alpha < 0: nothing there
float4 blurPm(float x, float y, float r) {
    float stp = max(1.0, r * 0.5); float n = floor(2.0 * r / stp + 1e-3); float rw = 2.0 * r + 1.0;
    float4 sum = float4(0.0); float ws = 0.0;
    for (int j = -4; j <= 4; j++) {
        float oy = float(j) * stp;
        if (abs(float(j)) <= n) {
            for (int i = -4; i <= 4; i++) {
                float ox = float(i) * stp;
                if (abs(float(i)) <= n) {
                    float wt = max(0.0, rw - abs(ox)) * max(0.0, rw - abs(oy));
                    float4 v = atc(x + ox, y + oy);
                    sum += wt * float4(v.rgb * v.a, v.a); ws += wt;
                }
            }
        }
    }
    sum /= max(ws, 1e-6);
    return sum.a > 1e-4 ? float4(sum.rgb / sum.a, sum.a) : float4(0.0, 0.0, 0.0, -1.0);
}
float3 blurOf(float x, float y, float r, float3 own) { float4 b = blurPm(x, y, r); return b.a < 0.0 ? own : b.rgb; }
// the Sobel gradient of the alpha-weighted lums with taps s px apart
float2 sob2(float x, float y, float s) {
    float gx = lw(x + s, y - s) + 2.0 * lw(x + s, y) + lw(x + s, y + s) - lw(x - s, y - s) - 2.0 * lw(x - s, y) - lw(x - s, y + s);
    float gy = lw(x - s, y + s) + 2.0 * lw(x, y + s) + lw(x + s, y + s) - lw(x - s, y - s) - 2.0 * lw(x, y - s) - lw(x + s, y - s);
    return float2(gx, gy);
}
// local detail: the mean edge strength at the pixel and four points r px away
float det5(float x, float y, float r) {
    return (sobel(x, y) + sobel(min(x + r, wh.x - 1.0), y) + sobel(max(x - r, 0.0), y) + sobel(x, min(y + r, wh.y - 1.0)) + sobel(x, max(y - r, 0.0))) * 0.2;
}
float m2b(float a, float b) { return mod(2.0 * a + 3.0 * b, 4.0); }
// the 4 x 4 Bayer matrix (0..15)
float bay4(float x, float y) { return 4.0 * m2b(mod(x, 2.0), mod(y, 2.0)) + m2b(mod(floor(x / 2.0), 2.0), mod(floor(y / 2.0), 2.0)); }
"""
    private const val SKIP = """
    float4 s = here(p);
    if (none(s)) return half4(0);"""

    private fun p(body: String, decl: String = "", set: RuntimeShader.(Gx) -> Unit) = Port(body, H + decl, set)

    private const val TINT = "uniform float4 tint;\n"

    val PORTS: Map<EffectType, Port> = mapOf(
        // ---- color --------------------------------------------------------------------------------------------
        EffectType.EDGE_TINT to p("""
$SKIP
    float e0 = cl1(length(sob2(x, y, A.z)) * A.x - 0.15); float e = e0 * A.y;
    float m = 0.35 + 0.9 * lum(s.rgb);
    return o4(mix(s.rgb, tint.rgb * m, e) * (1.0 - A.w * (1.0 - e0)), s.a);""", TINT) { g ->
            f4("A", 1.5f + g.p("sens") * 8f, g.amt, (if (g.p("width") > 0f) 1 + max(1, (g.p("width") * g.u * 0.02f).roundToInt()) else 1).toFloat(), g.p("dim") * 0.9f)
            color4("tint", if (g.sp == 0) g.col("tint") else g.hueRot(g.col("tint"), 360f * g.sp * g.t))
        },
        EffectType.FLAT_AREA_TINT to p("""
$SKIP
    float dt = sm(A.z * 0.4, A.z, det5(x, y, A.w)); float fl0 = (B.x > 0.5 ? dt : 1.0 - dt) * A.x;
    float m = (0.25 + 0.95 * lum(s.rgb)) * A.y + 0.9 * (1.0 - A.y);
    return o4(mix(s.rgb, tint.rgb * m, fl0), s.a);""", TINT) { g ->
            val k = g.amt * (if (g.sp == 0) 1f else 0.5f + 0.5f * g.pulse(g.n))
            f4("B", if (g.i("where") == 1) 1f else 0f)
            f4("A", k, g.p("keep"), 0.05f + g.p("sens") * 0.5f, max(1, ((0.004f + 0.02f * g.p("size")) * g.u).roundToInt()).toFloat())
            color4("tint", g.col("tint"))
        },
        EffectType.DETAIL_COLOR_POP to p("""
$SKIP
    float mk = sm(A.z * 0.3, A.z, det5(x, y, A.w));
    return o4(sat(s.rgb, 1.0 + A.x * mk - A.y * (1.0 - mk)) * (1.0 + B.x * mk), s.a);""") { g ->
            f4("B", g.p("light") * 0.5f)
            f4("A", g.amt * 2f, g.p("mute") * 0.9f, 0.05f + (1f - g.p("sens")) * 0.5f, max(1, (g.u * 0.006f * g.p("size")).roundToInt()).toFloat())
        },
        EffectType.COLOR_DRIP_DOWN to p("""
$SKIP
    float ci = floor((B.y > 1.5 ? y : x) / A.x);
    float ln = A.y * (1.0 - B.z + B.z * ghash(ci, 1.0, 0.0)) * (A.z < 0.5 ? 1.0 : 0.5 - 0.5 * cos(T * (A.w * t + ghash(ci, 2.0, 0.0))));
    float3 sc = float3(0.0); float sw = 0.0;
    for (int j = 1; j <= 8; j++) {
        float4 v = B.y < 0.5 ? at(x, floor(y - float(j) * ln / 8.0)) : (B.y < 1.5 ? at(x, floor(y + float(j) * ln / 8.0)) : (B.y < 2.5 ? at(floor(x + float(j) * ln / 8.0), y) : at(floor(x - float(j) * ln / 8.0), y)));
        if (v.a > 0.0) {
            float tw = (1.0 - float(j) / 9.0) * (0.15 + max(v.r, max(v.g, v.b)) - min(v.r, min(v.g, v.b))) * v.a;
            sc += v.rgb * tw; sw += tw;
        }
    }
    if (sw <= 1e-4) return half4(content.eval(p));
    float k = B.x * cl1(sw * 0.5);
    return o4(mix(s.rgb, sc / sw, k), s.a);""") { g ->
            f4("A", max(1f, g.u * (0.004f + 0.02f * g.p("size"))), g.u * (0.02f + 0.18f * g.p("len")), if (g.sp == 0) 0f else 1f, g.n.toFloat())
            f4("B", g.amt * 0.85f, g.i("dir").toFloat(), g.p("vary"))
        },
        EffectType.BLEED_RIGHT to p("""
$SKIP
    float3 cs = float3(0.0); float sw = 0.0;
    for (int j = -11; j <= 11; j++) {
        if (B.z < 0.5 && j < 0) continue;
        float4 v = at(floor(x - float(j) * A.x / 11.0 * B.x), floor(y - float(j) * A.x / 11.0 * B.y));
        float wt = exp(-abs(float(j)) * 0.25) * v.a;
        if (wt > 0.0) { cs += (v.rgb - lum(v.rgb)) * wt; sw += wt; }
    }
    if (sw <= 1e-4) return half4(content.eval(p));
    float l0 = lum(s.rgb);
    return o4(l0 + mix(s.rgb - l0, cs * (A.z / sw), A.y), s.a);""") { g ->
            val a = Math.toRadians(g.p("angle").toDouble()).toFloat()
            f4("B", cos(a), sin(a), if (g.i("both") != 0) 1f else 0f)
            f4("A", g.u * (0.01f + 0.1f * g.p("len")) * (if (g.sp == 0) 1f else 0.7f + 0.3f * g.osc(g.n)), g.amt, 1f + g.p("boost"))
        },
        EffectType.BLEED_UP to p("""
$SKIP
    float fx0 = (B.z > 1.5 ? y : x) / A.z;
    float nz = B.x < 0.5 ? gnoise(fx0, 0.5, 5.0) : gnoise(fx0 + cos(T * B.y * t), 0.5 + sin(T * B.y * t), 5.0);
    float ln = A.x * (1.0 - A.w * (1.0 - nz));
    float3 cs = float3(0.0); float sw = 0.0;
    for (int j = 0; j <= 11; j++) {
        float4 v = B.z < 0.5 ? at(x, floor(y + float(j) * ln / 11.0)) : (B.z < 1.5 ? at(x, floor(y - float(j) * ln / 11.0)) : (B.z < 2.5 ? at(floor(x + float(j) * ln / 11.0), y) : at(floor(x - float(j) * ln / 11.0), y)));
        float wt = exp(-float(j) * 0.2) * v.a;
        if (wt > 0.0) { cs += (v.rgb - lum(v.rgb)) * wt; sw += wt; }
    }
    if (sw <= 1e-4) return half4(content.eval(p));
    float l0 = lum(s.rgb);
    return o4(l0 + mix(s.rgb - l0, cs * (B.w / sw), A.y), s.a);""") { g ->
            f4("A", g.u * (0.01f + 0.12f * g.p("len")), g.amt, max(1f, g.u * 0.015f), g.p("fiber") * 0.75f)
            f4("B", if (g.sp == 0) 0f else 1f, g.n.toFloat(), g.i("dir").toFloat(), g.p("boost"))
        },
        EffectType.CHROMA_SUBSAMPLE to p("""
$SKIP
    float x0 = floor(x / A.x) * A.x; float y0 = floor(y / A.y) * A.y;
    float stx = max(1.0, floor(A.x / 6.0)); float sty = max(1.0, floor(A.y / 6.0));
    float xe = min(wh.x, x0 + A.x); float ye = min(wh.y, y0 + A.y);
    float sa = 0.0; float3 sc = float3(0.0);
    for (int j = 0; j < 12; j++) {
        float yy = y0 + float(j) * sty;
        if (yy >= ye) break;
        for (int i = 0; i < 12; i++) {
            float xx = x0 + float(i) * stx;
            if (xx >= xe) break;
            float4 v = at(xx - A.w, yy);
            sa += v.a; sc += v.rgb * v.a;
        }
    }
    if (sa <= 1e-4) return half4(content.eval(p));
    float3 av = sc / sa; float al0 = lum(av); float l0 = lum(s.rgb);
    return o4(l0 + mix(s.rgb - l0, (av - al0) * B.x, A.z), s.a);""") { g ->
            val mul = if (g.sp == 0) 1 else 1 + g.step(g.n) % 3
            val s0 = max(2, ((0.006f + 0.04f * g.p("size")) * g.u).toInt()) * mul
            val mode = g.i("mode")
            val bw = when (mode) { 1 -> s0 * 2; 2 -> max(1, s0 / 2); else -> s0 }
            val bh = when (mode) { 1 -> max(1, s0 / 2); 2 -> s0 * 2; else -> s0 }
            f4("A", bw.toFloat(), bh.toFloat(), g.amt, (g.p("shift") * g.u * 0.06f).toInt().toFloat())
            f4("B", g.p("boost"))
        },
        EffectType.PRISM_RIM_COLORS to p("""
$SKIP
    float2 gd = sob2(x, y, A.x);
    float e = cl1(length(gd) * A.y - 0.15) * A.z;
    if (e <= 0.0) return half4(content.eval(p));
    float hh = turnsOf(gd.y, gd.x) * B.x + A.w;
    float tri = 1.0 - abs(2.0 * fract(hh) - 1.0);
    if (B.y > 1.5) hh = 0.45 + 0.33 * tri; else if (B.y > 0.5) hh = 0.92 + 0.25 * tri;
    float3 sc = hsv2rgb(hh, B.z, 1.0);
    return o4(mix(s.rgb, sc, e), s.a);""") { g ->
            f4("B", g.i("bands").toFloat(), g.i("palette").toFloat(), g.p("sat"))
            f4("A", max(1, (1f + g.p("width") * g.u * 0.006f).roundToInt()).toFloat(), 1.5f + g.p("sens") * 8f, g.amt, g.sp * g.t)
        },

        // ---- filter: displays ----------------------------------------------------------------------------------
        EffectType.VECTOR_DISPLAY to p("""
$SKIP
    float core = cl1(sobel(x, y) * A.x - 0.3);
    float gl = 0.0;
    for (int k = 0; k < 16; k++) {
        float an = k < 8 ? float(k) * 0.7853982 : float(k - 8) * 0.7853982 + 0.3926991;
        float r = k < 8 ? A.y : A.y * 0.5;
        float xx = clamp(tr(x + cos(an) * r), 0.0, wh.x - 1.0); float yy = clamp(tr(y + sin(an) * r), 0.0, wh.y - 1.0);
        gl += cl1(sobel(xx, yy) * A.x - 0.3);
    }
    gl /= 16.0;
    float q = B.w > 1.5 ? (x - bnd.x) / max(bnd.z - bnd.x, 1.0) : (y - bnd.y) / B.z;
    if ((B.w > 0.5 && B.w < 1.5) || B.w > 2.5) q = 1.0 - q;
    float bright = B.x > 0.5 ? 1.0 - 0.35 * fract(B.y - q) : 1.0;
    float k2 = (core + gl * A.z * 0.9) * bright; float wc = core * core * 0.4 * bright;
    return o4(beam.rgb * k2 + wc + s.rgb * A.w, s.a);""", "uniform float4 beam;\n") { g ->
            f4("A", 2f + g.p("sens") * 10f, max(2f, g.u * 0.012f * g.p("size")), g.amt, g.p("ghost") * 0.7f)
            f4("B", if (g.sp == 0) 0f else 1f, g.fr(g.t * g.n), max(1f, g.bounds.height()), g.i("dir").toFloat())
            color4("beam", g.col("beam"))
        },
        EffectType.PLASMA_PANEL to p("""
$SKIP
    float cx0 = floor(x / A.x); float cy0 = floor(y / A.x);
    float4 avg = blockAvg(cx0 * A.x, cy0 * A.x, A.x);
    float v = a8(avg) < 0.5 ? 0.0 : floor(lum(avg.rgb) * A.y + 0.5) / A.y;
    if (B.x > 0.5) v *= 1.0 - 0.15 * ghash(cx0, cy0, B.y);
    float fx0 = (x + 0.5 - cx0 * A.x) / A.x - 0.5; float fy0 = (y + 0.5 - cy0 * A.x) / A.x - 0.5;
    float d = B.z < 0.5 ? sqrt(fx0 * fx0 + fy0 * fy0) * 2.0 : (B.z < 1.5 ? max(abs(fx0), abs(fy0)) * 2.0 : (B.z < 2.5 ? (abs(fx0) + abs(fy0)) * 1.6 : abs(fx0) * 2.0));
    float3 dotc = mix(dc.rgb, avg.rgb / max(0.01, max(avg.r, max(avg.g, avg.b))), B.w);
    float dm = 1.0 - sm(0.55, 0.8, d); float halo = exp(-d * d * 2.5) * A.z * 0.6;
    float q = v * (dm + halo); float wc = v * v * dm * 0.25;
    return o4(bgc.rgb + dotc * q + wc, s.a);""", "uniform float4 dc;\nuniform float4 bgc;\n") { g ->
            f4("A", max(3, ((0.006f + 0.02f * g.p("size")) * g.u).toInt()).toFloat(), (max(2, g.i("levels")) - 1).toFloat(), g.p("glow"))
            f4("B", if (g.sp == 0) 0f else 1f, if (g.sp == 0) 0f else g.step(g.n).toFloat(), g.i("shape").toFloat(), g.p("own"))
            color4("dc", g.col("dot")); color4("bgc", g.col("bg"))
        },
        EffectType.VFD_DISPLAY to p("""
$SKIP
    float ix = floor(x / A.x); float iy = floor(y / A.y);
    float fx0 = (x + 0.5) / A.x - ix; float fy0 = (y + 0.5) / A.y - iy;
    float2 aq = abs(float2(fx0, fy0) - 0.5);
    if (B.w > 1.5) aq = aq.yx;
    float m = (B.w > 0.5 && B.w < 1.5) ? 1.0 - sm(0.34, 0.46, length(aq)) : (1.0 - sm(0.38, 0.44, aq.x)) * (1.0 - sm(0.34, 0.42, aq.y));
    float o0 = vfdOn(ix, iy);
    float nb = vfdOn(ix - 1.0, iy) + vfdOn(ix + 1.0, iy) + vfdOn(ix, iy - 1.0) + vfdOn(ix, iy + 1.0);
    float halo = A.w * 0.3 * (o0 * (1.0 - m) + nb * 0.125);
    float mx = fract(x / B.x); float my = fract(y / B.x);
    float mesh = 1.0 - C.x * max(1.0 - sm(0.06, 0.14, min(mx, 1.0 - mx)), 1.0 - sm(0.06, 0.14, min(my, 1.0 - my)));
    float diag = ((x - bnd.x) / B.y + (y - bnd.y) / B.z) * 0.5;
    float refl = sm(0.25, 0.3, diag) * (1.0 - sm(0.42, 0.5, diag)) * 0.06;
    float q = o0 * m * mesh + halo;
    return o4(gc.rgb + pc.rgb * q + refl, s.a);""", """
uniform float4 pc;
uniform float4 gc;
float vfdOn(float ix, float iy) {
    float4 v = smp((ix + 0.5) * A.x, (iy + 0.5) * A.y);
    return a8(v) < 128.0 ? 0.0 : sm(A.z - 0.03, A.z + 0.03, lum(v.rgb));
}
""") { g ->
            val s0 = max(3, ((0.006f + 0.025f * g.p("size")) * g.u).toInt()); val s1 = max(2, s0 * 2 / 3); val shp = g.i("shape")
            val cw = if (shp == 2) s1 else s0; val chh = if (shp == 0) s1 else s0
            f4("C", g.p("mesh"))
            f4("A", cw.toFloat(), chh.toFloat(), 0.1f + g.p("thresh") * 0.7f, g.p("glow"))
            f4("B", max(2f, s0 / 3f), max(1f, g.bounds.width()), max(1f, g.bounds.height()), shp.toFloat())
            color4("pc", g.col("glow")); color4("gc", g.col("glass"))
        },
        EffectType.NIXIE_GLOW to p("""
$SKIP
    float wire = cl1(sobel(x, y) * A.x - 0.3);
    float hl = blurLum(x, y, A.y, 1.0) * A.z * 1.1 + lum(s.rgb) * s.a * 0.15;
    float d1 = fract((x + y) / A.w); float d2 = fract((x - y) / A.w);
    float mesh = 1.0 - B.y * max(1.0 - sm(0.04, 0.1, min(d1, 1.0 - d1)), 1.0 - sm(0.04, 0.1, min(d2, 1.0 - d2)));
    float3 wc = mix(gc.rgb, float3(1.0, 0.9, 0.6), wire * 0.6);
    float k = B.x * mesh;
    return o4((float3(0.03, 0.01, 0.0) + gc.rgb * hl + wc * wire) * k, s.a);""", "uniform float4 gc;\n") { g ->
            f4("A", 2f + g.p("wire") * 10f, max(1, (g.u * 0.012f * g.p("size")).roundToInt()).toFloat(), g.amt, max(3f, g.u * 0.02f))
            f4("B", if (g.sp == 0) 1f else 0.9f + 0.1f * g.hash(g.step(g.n), 1), g.p("mesh"))
            color4("gc", g.col("glow"))
        },

        // ---- filter: printers ----------------------------------------------------------------------------------
        EffectType.DOT_MATRIX_PRINT to p("""
$SKIP
    float3 pp = pap.rgb;
    if (B.w > 0.5) {
        if (mod(floor((y - bnd.y) / C.x), 2.0) > 0.5) pp = mix(pp, barq.rgb, barq.a);
        float hx = x - bnd.x < (bnd.z - bnd.x) * 0.5 ? bnd.x + C.y : bnd.z - C.y;
        float hy = bnd.y + (floor((y - bnd.y) / C.z) + 0.5) * C.z;
        float ddx = x + 0.5 - hx; float ddy = y + 0.5 - hy;
        if (ddx * ddx + ddy * ddy < C.w * C.w) return half4(0);
    }
    float ix = floor(x / A.x); float iy = floor(y / A.x);
    float ccx = (ix + 0.5) * A.x; float ccy = (iy + 0.5) * A.x;
    float inkv = 0.0;
    if ((iy * A.x - bnd.y) / B.x <= B.y) {
        float4 v = smp(ccx, ccy);
        if (a8(v) >= 128.0) {
            float thr = (bay4(ix, iy) + 0.5) / 16.0;
            if ((1.0 - lum(v.rgb)) * 1.1 > thr) {
                float cov = 1.0 - sm(A.y * 0.7, A.y, length(float2(x + 0.5 - ccx, y + 0.5 - ccy)));
                inkv = cov * A.z * (0.75 + 0.25 * ghash(floor(iy / 8.0), 3.0, 0.0)) * (0.85 + 0.15 * ghash(ix, iy, 5.0));
                inkv *= 1.0 - B.z * (0.3 + 0.7 * gnoise(ix * 0.15, floor(iy / 8.0) * 0.9, 13.0));
            }
        }
    }
    return o4(mix(pp, ink.rgb, inkv), s.a);""", "uniform float4 ink;\nuniform float4 pap;\nuniform float4 barq;\n") { g ->
            val cell = max(2f, (0.004f + 0.012f * g.p("size")) * g.u)
            f4("A", cell, cell * 0.48f, g.amt)
            f4("B", max(1f, g.bounds.height()), if (g.sp == 0) 2f else g.fr(g.t * g.n) * 1.15f, g.p("worn"), if (g.i("tractor") != 0) 1f else 0f)
            f4("C", max(2f, g.u * 0.04f), g.u * 0.03f, max(3f, g.u * 0.06f), g.u * 0.012f)
            val bq = M1_BARS[g.i("bars").coerceIn(0, 2)]; f4("barq", bq[0], bq[1], bq[2], if (g.i("bars") == 3) 0f else 0.3f)
            color4("ink", g.col("ink")); color4("pap", g.col("paper"))
        },
        EffectType.THERMAL_PRINTER to p("""
$SKIP
    if (B.z > 0.5) { float z = abs(fract((x + 0.5 - bnd.x) / B.z) - 0.5) * B.z * 1.4; if (y + 0.5 - bnd.y < z || bnd.w - y - 0.5 < z) return half4(0); }
    float ix = floor(x / A.x); float iy = floor(y / A.x);
    float4 v = smp((ix + 0.5) * A.x, (iy + 0.5) * A.x);
    float bi = floor((y + A.z) / A.y);
    float dark = cl1((1.0 - lum(v.rgb)) * 1.5 - 0.1);
    if (ghash(bi, 9.0, 0.0) > 0.9) dark += A.w * 0.3;
    float thr = (bay4(ix, iy) + 0.5) / 16.0;
    float on = (a8(v) >= 128.0 && dark > thr) ? 1.0 - A.w * 0.45 * ghash(bi, 7.0, 0.0) : 0.0;
    if (ghash(ix, 11.0, 0.0) < B.w) on = 0.0;
    float fb = pfbm(x / B.x, y / B.x, 4.0);
    float fade = cl1(B.y * (0.5 + 0.8 * fb)) * 0.7; float yel = B.y * 0.4 * fb;
    float3 pp = mix(pap.rgb, float3(0.93, 0.88, 0.75), yel);
    return o4(mix(pp, ink.rgb, on * (1.0 - fade)), s.a);""", "uniform float4 ink;\nuniform float4 pap;\n") { g ->
            val bandH = max(2f, g.u * 0.012f)
            f4("A", max(1f, (0.002f + 0.008f * g.p("size")) * g.u), bandH, if (g.sp == 0) 0f else g.t * g.n * 8f * bandH, g.p("band"))
            f4("B", max(2f, g.u * 0.15f), g.amt, if (g.i("tear") != 0) max(2f, g.u * 0.03f) else 0f, g.p("dead"))
            color4("ink", g.col("ink")); color4("pap", g.col("paper"))
        },
        EffectType.FAX_MACHINE to p("""
$SKIP
    float li = floor((y - bnd.y) / A.x);
    float sy = bnd.y + (li + 0.5) * A.x; float sx = x + 0.5;
    float r = ghash(li, B.x, 3.0);
    float blank = 0.0; float black = 0.0;
    if (r < A.z * 0.12) blank = 1.0; else if (r < A.z * 0.22) sy -= A.x;
    if (ghash(li, B.x, 5.0) < A.z * 0.15) sx += (ghash(li, B.x, 6.0) - 0.5) * A.w;
    if (ghash(li, B.x, 9.0) < A.z * 0.03) black = 1.0;
    float v = lum(smp(sx, sy).rgb) + (ghash(floor(x / A.x), li, 8.0) - 0.5) * 0.12 + ((bay4(floor(x / A.x), li) + 0.5) / 16.0 - 0.5) * B.y;
    bool inkb = blank < 0.5 && (black > 0.5 || v < A.y);
    return inkb ? o4(ink.rgb, s.a) : o4(pap.rgb, s.a);""", "uniform float4 ink;\nuniform float4 pap;\n") { g ->
            f4("A", max(1f, (0.002f + 0.01f * g.p("size")) * g.u), 0.25f + 0.5f * g.p("thresh"), g.amt, g.u * 0.05f)
            f4("B", if (g.sp == 0) 0f else g.step(g.n).toFloat(), g.p("tone") * 0.8f)
            val ic = g.toneOf("ink", 0.08f, 0.08f, 0.09f); f4("ink", ic[0], ic[1], ic[2], 1f)
            val pc = g.toneOf("paper", 0.96f, 0.96f, 0.94f); f4("pap", pc[0], pc[1], pc[2], 1f)
        },
        EffectType.TELETEXT_BLOCKS to p("""
$SKIP
    float S = A.x;
    float x0 = floor(x / (2.0 * S)) * 2.0 * S; float y0 = floor(y / (3.0 * S)) * 3.0 * S;
    float qx = clamp(floor((x - x0) / S), 0.0, 1.0); float qy = clamp(floor((y - y0) / S), 0.0, 2.0);
    float3 fsum = float3(0.0); float nOn = 0.0; float myOn = 0.0;
    for (int q = 0; q < 6; q++) {
        float sxq = x0 + mod(float(q), 2.0) * S; float syq = y0 + floor(float(q) / 2.0) * S;
        float sa = 0.0; float3 sc = float3(0.0);
        for (int j = 0; j < 3; j++) {
            for (int k = 0; k < 3; k++) {
                float4 v = at(sxq + floor((float(k) + 0.5) * S / 3.0), syq + floor((float(j) + 0.5) * S / 3.0));
                sa += v.a; sc += v.rgb * v.a;
            }
        }
        float3 cq = sa > 1e-4 ? sc / sa : float3(0.0);
        float onq = (sa / 9.0 > 0.5 && lum(cq) > A.y) ? 1.0 : 0.0;
        fsum += cq * onq; nOn += onq;
        if (float(q) == qy * 2.0 + qx) myOn = onq;
    }
    float3 fg = float3(1.0);
    if (nOn > 0.5) {
        float3 f = fsum / nOn;
        float mx = max(f.r, max(f.g, f.b)); float lim = max(0.5 * mx, 0.25);
        fg = float3(f.r > lim ? 1.0 : 0.0, f.g > lim ? 1.0 : 0.0, f.b > lim ? 1.0 : 0.0);
        if (fg.r + fg.g + fg.b < 0.5) fg = float3(1.0);
    }
    if (B.x > 1.5) fg = float3(0.0, 1.0, 0.0); else if (B.x > 0.5) fg = float3(1.0);
    if (A.z > 0.5 && myOn > 0.5) {
        float lx = (x - x0 - qx * S + 0.5) / S; float ly = (y - y0 - qy * S + 0.5) / S;
        if (lx < 0.2 || ly < 0.2) myOn = 0.0;
    }
    return o4(mix(s.rgb, myOn > 0.5 ? fg : backC.rgb, A.w), s.a);""", "uniform float4 backC;\n") { g ->
            f4("B", g.i("one").toFloat()); color4("backC", g.col("back"))
            f4("A", max(2, ((0.005f + 0.025f * g.p("size")) * g.u).toInt()).toFloat(), 0.05f + g.p("thresh") * 0.8f, if (g.i("sep") != 0) 1f else 0f, g.amt)
        },
        EffectType.TUBE_BLOOM to p("""
    float qx = (x + 0.5 - A.x) / A.z; float qy = (y + 0.5 - A.y) / A.w;
    float f0 = 1.0 + B.x * (qx * qx + qy * qy);
    float ux = qx * f0; float uy = qy * f0;
    if (abs(ux) > 1.02 || abs(uy) > 1.02) return half4(0);
    float sx = A.x + ux * A.z; float sy = A.y + uy * A.w;
    float4 s = smp(sx, sy);
    if (none(s)) return half4(0);
    float bx = clamp(tr(sx), 0.0, wh.x - 1.0); float by = clamp(tr(sy), 0.0, wh.y - 1.0);
    float3 bl = blurOf(bx, by, B.y, s.rgb);
    float vig = 1.0 - B.w * (1.0 - (1.0 - sm(0.8, 1.0, abs(ux))) * (1.0 - sm(0.8, 1.0, abs(uy))));
    vig *= 1.0 - C.x * (0.5 - 0.5 * cos(T * sy / C.y));
    float k = 1.8 * B.z;
    return o4((s.rgb + max(bl - 0.45, float3(0.0)) * k * glowC.rgb) * vig, s.a);""", "uniform float4 glowC;\n") { g ->
            f4("A", g.bounds.centerX(), g.bounds.centerY(), max(1f, g.bounds.width() * 0.5f), max(1f, g.bounds.height() * 0.5f))
            f4("B", g.p("curve") * 0.25f, max(1, ((0.004f + 0.025f * g.p("size")) * g.u).roundToInt()).toFloat(),
                g.amt * (if (g.sp == 0) 1f else 0.85f + 0.15f * g.osc(g.n)), g.p("vig"))
            f4("C", g.p("scan") * 0.7f, max(2f, g.u * 0.012f)); color4("glowC", g.col("glow"))
        },
        EffectType.DREAMY_HAZE to p("""
$SKIP
    float3 bl = blurOf(x, y, A.x, s.rgb);
    float gk = A.y * 0.8;
    float3 v = 1.0 - (1.0 - s.rgb) * (1.0 - bl * gk);
    v = A.z + v * (1.0 - A.z);
    float tk = sm(0.2, 0.8, lum(v));
    float hz = cl1(((x - ctr.x) * B.x + (y - ctr.y) * B.y) / rad * 0.5 + 0.5);
    float ck = 0.5 * tk + 0.5 * hz;
    float3 cc = mix(bu.rgb, pk.rgb, ck) * (A.w * A.y + 0.1);
    return o4(1.0 - (1.0 - v) * (1.0 - cc), s.a);""", "uniform float4 pk;\nuniform float4 bu;\n") { g ->
            val dir = (if (g.sp == 0) 0f else TAU * g.n * g.t) + 0.8f + Math.toRadians(g.p("angle").toDouble()).toFloat()
            f4("A", max(1, ((0.006f + 0.03f * g.p("size")) * g.u).roundToInt()).toFloat(), g.amt, 0.04f + 0.2f * g.p("lift"), g.p("cast"))
            f4("B", cos(dir), sin(dir))
            color4("pk", g.col("pink")); color4("bu", g.col("blue"))
        },
    )

    /** The gel flash: the inside distance to the edge makes the rim. */
    val DIST: Map<EffectType, DistPort> = mapOf(
        EffectType.GEL_FLASH_RIM to DistPort(p("""
$SKIP
    float rim = 1.0 - sm(0.0, A.x, dist(x, y));
    float sd = sm(-0.7, 0.7, A.w * ((x - ctr.x) * B.x + (y - ctr.y) * B.y) / rad);
    float wg = cl1(rim * (0.35 + 0.65 * sd) * A.y + A.y * B.z);
    float w2 = B.w * cl1(rim * (0.35 + 0.65 * (1.0 - sd)) * A.y + A.y * B.z);
    return o4(1.0 - (1.0 - s.rgb) * (1.0 - gel.rgb * wg) * (1.0 - gel2.rgb * w2), s.a);""", "uniform float4 gel;\nuniform float4 gel2;\n") { g ->
            val rimW = max(2f, (0.015f + g.p("size") * 0.1f) * g.u)
            val f0 = g.fr(g.t * g.n); val left = g.step(g.n) % 2 == 0
            val env = exp(-f0 * (3f + (1f - g.p("decay")) * 12f))
            f4("A", rimW, g.amt * env, 0f, if (left) -1f else 1f)
            val a = Math.toRadians(g.p("angle").toDouble()).toFloat()
            f4("B", cos(a), sin(a), g.p("fill"), if (g.i("order") == 1) 1f else 0f)
            color4("gel2", if (left) g.col("gelB") else g.col("gelA"))
            color4("gel", if (left) g.col("gelA") else g.col("gelB"))
        }, outside = false) { max(2f, (0.015f + p("size") * 0.1f) * u) * 1.5f + 2f },
    )
}
