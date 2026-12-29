package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The art-media looks of `ext/Stylize1Fx.kt` (the CPU kernels are the reference). The edge maps (the CPU
 * blurs the lums and takes [Px.edges]) are [GpuPasses.PLIB]'s `sobel` of the sharp lums, or, where the CPU
 * blurs wide, a central difference of `blurLum`; the noise is the GPU's hash noise (the same kind, not the same pattern).
 */
object GpuPassesExt4 {
    private const val H = """
float3 qc3(float3 c, float lv) { float s = max(lv - 1.0, 1.0); return floor(c * s + 0.5) / s; }
float3 inkMx(float3 pap, float3 ink, float d) { return mix(pap, ink, clamp(d, 0.0, 1.0)); }
float lb(float x, float y, float r) { return blurLum(clamp(x, 0.0, wh.x - 1.0), clamp(y, 0.0, wh.y - 1.0), r, 0.0); }
float lbw(float x, float y, float r) { return blurLum(clamp(x, 0.0, wh.x - 1.0), clamp(y, 0.0, wh.y - 1.0), r, 1.0); }
float cl1(float v) { return clamp(v, 0.0, 1.0); }
"""
    private fun fb(x: String, y: String, s: Int) =
        "(gnoise($x, $y, ${s}.0) * 0.57 + gnoise(($x) * 2.03, ($y) * 2.03, ${s + 7}.0) * 0.29 + gnoise(($x) * 4.1, ($y) * 4.1, ${s + 13}.0) * 0.14)"
    private fun ln(x: String, y: String, k: String, r: String, s: Int) =
        "gnoise(($x) + $r * cos(T * $k * t), ($y) + $r * sin(T * $k * t), ${s}.0)"

    private fun kStep(g: Gx) = if (g.sp == 0) 0 else g.step(g.n)
    private fun rad(g: Gx, deg: Float) = Math.toRadians(deg.toDouble()).toFloat()

    private fun p(body: String, decl: String = "", set: android.graphics.RuntimeShader.(Gx) -> Unit) = Port(body, H + decl, set)

    private const val CP = "uniform float4 ink;\nuniform float4 pap;\n"
    private const val SKIP = """
    float4 s = here(p);
    if (none(s)) return half4(0);"""

    val PORTS: Map<EffectType, Port> = mapOf(
        EffectType.CHARCOAL_SMUDGE to p("""
$SKIP
    float tone = 0.0;
    for (int k = -2; k <= 2; k++) tone += lb(tr(x + A.z * float(k)), tr(y + A.w * float(k)), B.z);
    tone *= 0.2;
    float tx = ${fb("x / B.x", "y / B.x", 5)} + (${ln("x / (B.x * 3.0)", "y / (B.x * 3.0)", "B.y", "1.0", 2)} - 0.5) * 0.25;
    float dens = cl1(((1.0 - tone) * 1.2 + sobel(x, y) * 1.5 * B.w) * A.x - 0.05);
    float cover = cl1(dens - (tx - 0.4) * A.y * 1.3);
    return o4(inkMx(pap.rgb, ink.rgb, cover * 1.1), s.a);""", CP) { g ->
            val a = rad(g, g.p("angle")); val len = (0.01f + g.p("smudge") * 0.05f) * g.u
            f4("A", g.amt, g.p("tooth"), cos(a) * len * 0.5f, sin(a) * len * 0.5f)
            f4("B", max(1f, g.u * 0.005f * g.p("grain")), g.sp.toFloat(), max(1, (g.u * 0.003f).toInt()).toFloat(), g.p("edges"))
            color4("ink", g.col("ink")); color4("pap", g.col("paper"))
        },
        EffectType.PASTEL_CHALK to p("""
$SKIP
    float fine = ghash(floor(x / A.x), floor(y / A.x), B.z);
    float rx = x * A.z + y * A.w; float ry = -x * A.w + y * A.z;
    float streak = gnoise(rx / (A.x * 10.0 * B.x), ry / (A.x * 1.3), 9.0);
    float tooth = fine * 0.55 + streak * 0.45;
    float cover = cl1((A.y * 1.15 - tooth * 0.9 + 0.1) * 3.5);
    float3 pcol = mix(sat(s.rgb, 0.85), float3(1.0), B.y);
    return o4(mix(pap.rgb, pcol, cover), s.a);""", "uniform float4 pap;\n") { g ->
            val a = rad(g, g.p("angle"))
            f4("A", max(1f, g.u * 0.004f * g.p("grain")), g.amt, cos(a), sin(a))
            f4("B", g.p("length"), g.p("dust"), kStep(g).toFloat())
            color4("pap", g.col("paper"))
        },
        EffectType.WATERCOLOR_BLOOM to p("""
    float ox = (${ln("x / A.z", "y / A.z", "A.w", "1.2", 0)} - 0.5) * 2.0 * A.x;
    float oy = (${ln("x / A.z", "y / A.z", "A.w", "1.2", 1)} - 0.5) * 2.0 * A.x;
    float4 s = smp(x + 0.5 + ox, y + 0.5 + oy);
    if (none(s)) return half4(0);
    float edge = cl1(sobel(x, y) * 1.6);
    float3 c = mix(s.rgb, pap.rgb, 0.12 + 0.3 * (1.0 - B.x));
    float bb = ${ln("x / (A.z * 0.8)", "y / (A.z * 0.8)", "A.w", "1.0", 5)};
    float bk = sm(0.45, 0.6, bb) * A.y;
    float rim = cl1(1.0 - abs(bb - 0.55) * 25.0) * A.y;
    float3 cc = mix(c, pap.rgb, bk * 0.35);
    float k = (1.0 - edge * B.x * 0.5) * (1.0 - rim * 0.22 * B.x) * (0.97 + 0.06 * ghash(x, y, 3.0));
    return o4(cc * k, s.a);""", "uniform float4 pap;\n") { g ->
            f4("A", g.p("wobble") * 0.02f * g.u, g.p("bloom"), max(2f, g.u * 0.08f * g.p("size")), g.sp.toFloat())
            f4("B", g.amt)
            color4("pap", g.col("paper"))
        },
        EffectType.GOUACHE_FLAT to p("""
$SKIP
    float rx = x * A.z + y * A.w; float ry = -x * A.w + y * A.z;
    float lt = (gnoise(rx / (A.x * 14.0), ry / (A.x * 0.9), 3.0) - 0.5) * A.y * 0.2;
    float3 c = s.rgb;
    if (B.y != 1.0) c = sat(c, B.y);
    return o4(qc3(c, B.x) + lt, s.a);""") { g ->
            val a = rad(g, g.p("angle"))
            f4("A", max(1f, g.u * 0.005f * g.p("brush")), g.p("ridges"), cos(a), sin(a))
            f4("B", g.i("levels").toFloat(), g.p("satur"))
        },
        EffectType.ACRYLIC_IMPASTO to p("""
$SKIP
    float xl = hAcr(x - 1.0, y); float xr = hAcr(x + 1.0, y); float yu = hAcr(x, y - 1.0); float yd = hAcr(x, y + 1.0);
    float nx = (xl - xr) * A.x * 0.5; float ny = (yu - yd) * A.x * 0.5;
    float l = sqrt(nx * nx + ny * ny + 1.0);
    float3 nv = float3(nx / l, ny / l, 1.0 / l);
    float df = sdiff2(nv, B.x);
    float sp0 = sspec2(nv, B.x, 22.0) * 0.3 * amt * B.z;
    float k = 0.45 + 0.8 * df;
    return o4(s.rgb * k + sp0, s.a);""", GpuPassesExt3.LIGHT + """
float hAcr(float x, float y) {
    float cx2 = clamp(x, 0.0, wh.x - 1.0); float cy2 = clamp(y, 0.0, wh.y - 1.0);
    float rx = x * A.z + y * A.w; float ry = -x * A.w + y * A.z;
    return lb(cx2, cy2, B.y) * 0.35 + gnoise(rx / (A.y * 9.0 * B.w), ry / (A.y * 0.9), 3.0) * 0.45 + gnoise(rx / (A.y * 3.0 * B.w), ry / (A.y * 0.5), 8.0) * 0.2;
}
""") { g ->
            val a = rad(g, g.p("angle"))
            f4("A", 6f + g.amt * 40f, max(1.5f, g.u * (0.004f + 0.012f * g.p("brush"))), cos(a), sin(a))
            f4("B", g.p("light"), max(1, (g.u * 0.002f).toInt()).toFloat(), g.p("gloss"), g.p("length"))
        },
        EffectType.PALETTE_KNIFE to p("""
$SKIP
    float rx = x * A.x + y * A.y; float ry = -x * A.y + y * A.x;
    float band = floor(ry / A.z); float ho = ghash(band, 1.0, 3.0);
    float q = rx / A.w + ho; float seg = floor(q); float fq = q - seg;
    if (B.y > 0.0 && ghash(seg, band, 11.0) < B.y) return o4(s.rgb, s.a);
    float cxr = (seg + 0.5 - ho) * A.w; float cyr = (band + 0.5) * A.z;
    float4 cc = smp(cxr * A.x - cyr * A.y, cxr * A.y + cyr * A.x);
    if (a8(cc) < 128.0) cc = s;
    float v = 1.0 + (ghash(seg, band, 7.0) - 0.5) * 0.18 * B.x;
    float fbd = ry / A.z - band;
    float rg = (1.0 - sm(0.0, 0.06, fq)) * 0.25 * amt - sm(0.94, 1.0, fq) * 0.2 * amt - sm(0.92, 1.0, fbd) * 0.12 * amt;
    return o4(cc.rgb * v + rg, s.a);""") { g ->
            val a = rad(g, g.p("angle"))
            f4("A", cos(a), sin(a), max(3f, g.u * (0.015f + 0.06f * g.p("band"))), max(6f, g.u * (0.05f + 0.25f * g.p("size"))))
            f4("B", g.p("vary"), g.p("bare"))
        },
        EffectType.PEN_INK_STIPPLE to p("""
$SKIP
    float ix = floor(x / A.x); float iy = floor(y / A.x);
    float inkv = 0.0;
    for (int j = -1; j <= 1; j++) for (int m = -1; m <= 1; m++) {
        float ax = ix + float(m); float ay = iy + float(j);
        float px = (ax + 0.5 + (ghash(ax, ay, B.x * 3.0 + 1.0) - 0.5) * 0.6) * A.x;
        float py = (ay + 0.5 + (ghash(ax, ay, B.x * 3.0 + 2.0) - 0.5) * 0.6) * A.x;
        float d = cl1((1.0 - lb(tr(px), tr(py), 1.0)) * A.z);
        float r = A.y * sqrt(d);
        float2 dv = abs(float2(x + 0.5 - px, y + 0.5 - py));
        float away = B.y < 0.5 ? length(dv) : (B.y < 1.5 ? max(dv.x, dv.y) * 1.13 : (dv.x + dv.y) * 0.8);
        inkv = max(inkv, cl1(r - away + 0.5));
    }
    inkv = max(inkv, cl1(sobel(x, y) * 2.0 - 0.3) * A.w);
    return o4(inkMx(pap.rgb, B.z > 0.5 ? s.rgb : ink.rgb, inkv), s.a);""", CP) { g ->
            val cs = max(3f, g.u * (0.007f + 0.016f * g.p("dot")))
            f4("A", cs, cs * 0.62f, g.amt * 1.5f + 0.2f, g.p("lines"))
            f4("B", kStep(g).toFloat(), g.i("shape").toFloat(), b(g.i("own") == 1))
            color4("ink", g.col("ink")); color4("pap", g.col("paper"))
        },
        EffectType.BALLPOINT_SCRIBBLE to p("""
$SKIP
    float dark = cl1((1.0 - lb(x, y, B.z)) * (0.6 + A.w));
    float inkv = 0.0;
    for (int l = 0; l < 3; l++) {
        float thr = 0.15 + 0.28 * float(l);
        if (dark < thr || float(l) >= B.w) break;
        float an = A.z + (l == 1 ? 1.0472 : (l == 2 ? -1.0472 : 0.0));
        float rx = x * cos(an) + y * sin(an); float ry = -x * sin(an) + y * cos(an);
        float off = (gnoise(ry / (u * 0.05), float(l) * 7.3, B.x * 11.0 + float(l)) - 0.5) * A.x * B.y * 1.5;
        float v = abs(fract((rx + off) / A.x) - 0.5) * A.x;
        float wd = A.y * (0.6 + (dark - thr) * 1.5);
        inkv = max(inkv, cl1(wd * 0.5 - v + 0.5));
    }
    inkv = max(inkv, cl1(sobel(x, y) * 1.2 - 0.15) * 0.8);
    inkv *= 0.82 + 0.18 * ghash(floor(x / 3.0), floor(y / 3.0), B.x);
    return o4(inkMx(pap.rgb, C.x > 0.5 ? s.rgb : ink.rgb, inkv), s.a);""", CP) { g ->
            val lp = max(2.5f, g.u * (0.008f + 0.02f * g.p("spacing")))
            f4("A", lp, lp * 0.4f * g.p("thick"), rad(g, g.p("angle")), g.amt)
            f4("B", kStep(g).toFloat(), g.p("wobble"), max(1, (g.u * 0.002f).toInt()).toFloat(), g.i("layers").coerceIn(1, 3).toFloat())
            f4("C", b(g.i("own") == 1))
            color4("ink", g.col("ink")); color4("pap", g.col("paper"))
        },
        EffectType.MARKER_BLEED to p("""
    float ox = (gnoise(x / A.w, y / A.w, 1.0) - 0.5) * 2.0 * A.x;
    float oy = (gnoise(x / A.w + 9.0, y / A.w, 2.0) - 0.5) * 2.0 * A.x;
    float4 s = smp(x + 0.5 + ox, y + 0.5 + oy);
    if (a8(s) < 8.0) return half4(0);
    float3 c0 = qc3(sat(s.rgb, 1.35), B.x);
    float3 c1 = qc3(sat(smp(x + 0.5 + ox + A.y, y + 0.5 + oy).rgb, 1.35), B.x);
    float3 c2 = qc3(sat(smp(x + 0.5 + ox, y + 0.5 + oy + A.y).rgb, 1.35), B.x);
    float rx = x * B.z + y * B.w; float ry = -x * B.w + y * B.z;
    float st = gnoise(rx / (u * 0.2), ry / (u * 0.007 * C.x), 4.0);
    float k = 1.0 - cl1((st - 0.6) * 3.0) * A.z * 0.22;
    if (dot(abs(c0 - c1), float3(1.0)) > 0.001 || dot(abs(c0 - c2), float3(1.0)) > 0.001) k -= 0.18 * B.y;
    return o4(c0 * k, s.a);""") { g ->
            val a = rad(g, g.p("angle"))
            f4("A", g.u * 0.006f * g.p("bleed"), max(1f, g.u * 0.003f), g.p("streak"), max(2f, g.u * 0.02f))
            f4("B", g.i("levels").toFloat(), g.p("edge"), cos(a), sin(a))
            f4("C", g.p("wide"))
        },
        EffectType.CRAYON_WAX to p("""
$SKIP
    float rx = x * A.z + y * A.w; float ry = -x * A.w + y * A.z;
    float tooth = gnoise(rx / (A.x * 12.0 * B.z), ry / A.x, 4.0 + B.x) * 0.55 + ghash(floor(x / A.x), floor(y / A.x), B.x) * 0.45;
    float cover = cl1((A.y - tooth * B.y) * 3.0);
    float3 cc = sat(s.rgb, 1.2) * (0.93 + 0.1 * tooth);
    return o4(mix(pap.rgb, clamp(cc, 0.0, 1.0), cover), s.a);""", "uniform float4 pap;\n") { g ->
            val a = rad(g, g.p("angle"))
            f4("A", max(1f, g.u * 0.004f * g.p("size")), 0.4f + 0.5f * g.amt, cos(a), sin(a))
            f4("B", kStep(g).toFloat(), g.p("grain"), g.p("length"))
            color4("pap", g.col("paper"))
        },
        EffectType.SPRAY_PAINT_FADE to p("""
    float rr = A.x;
    float sa = 0.0; float3 sc = float3(0.0);
    for (int q = 0; q < 9; q++) {
        float ox = q == 0 ? rr : (q == 1 ? -rr : ((q == 4 || q == 6) ? rr * 0.7 : ((q == 5 || q == 7) ? -rr * 0.7 : 0.0)));
        float oy = q == 2 ? rr : (q == 3 ? -rr : ((q == 4 || q == 5) ? rr * 0.7 : ((q == 6 || q == 7) ? -rr * 0.7 : 0.0)));
        float4 s = smp(x + 0.5 + ox, y + 0.5 + oy);
        sa += s.a; sc += s.rgb * s.a;
    }
    float aOut = cl1(sa / 9.0); float3 col = sa > 0.5 / 255.0 ? sc / sa : float3(0.0);
    if (A.y > 1.0) {
        float across = (x * C.x + y * C.y) / A.z; float colI = floor(across); float hd = ghash(colI, 5.0, 1.0);
        if (hd > 0.6) {
            float ln0 = (hd - 0.6) / 0.4 * A.y;
            float inBand = abs(fract(across) - 0.5);
            for (int kk = 1; kk <= 4; kk++) {
                float4 ss = smp(x + 0.5 + ln0 * float(kk) / 4.0 * C.y, y + 0.5 - ln0 * float(kk) / 4.0 * C.x);
                if (a8(ss) >= 128.0 && inBand < 0.2 * (1.0 - float(kk - 1) * 0.2)) {
                    float da = 1.0 - float(kk - 1) * 0.05;
                    if (da > aOut) { aOut = da; col = ss.rgb; }
                    break;
                }
            }
        }
    }
    float sa1 = sa / 9.0;
    if (A.w > 0.0 && sa1 > 0.01 && sa1 < 0.6) {
        if (ghash(floor(x / B.x), floor(y / B.x), 9.0) < A.w * 0.12 * sm(0.01, 0.3, sa1) && 0.7 > aOut) { aOut = 0.7; if (sa > 0.5 / 255.0) col = sc / sa; }
    }
    if (aOut <= 0.004) return half4(0);
    return o4(col, floor(aOut * 255.0 + 0.5) / 255.0);""") { g ->
            f4("A", max(1.5f, g.u * (0.004f + 0.03f * g.p("soft"))), g.u * 0.15f * g.p("drip") * (0.4f + 0.6f * g.pulse()), max(3f, g.u * 0.014f * g.p("wide")), g.p("dots"))
            f4("B", max(1.5f, g.u * 0.004f * g.p("size")))
            val a = rad(g, g.p("angle")); f4("C", cos(a), sin(a))
        },
        EffectType.LINOCUT_PRINT to p("""
$SKIP
    float v = lb(x, y, B.x) + (${fb("x / A.z", "y / A.z", 1)} - 0.5) * A.y * 0.6;
    float d = C.y > 0.5 ? v - A.x : A.x - v;
    float inkv = cl1(d * 30.0);
    if (d > 0.0 && d < 0.3) {
        float line = abs(fract((x * A.w + y * B.y) / B.z) - 0.5) * 2.0;
        if (line < (0.3 - d) / 0.3 * 0.6 * C.x) inkv = 0.0;
    }
    if (ghash(floor(x / (A.z * 0.3)), floor(y / (A.z * 0.3)), 6.0) > 1.0 - B.w * 0.1) inkv = 0.0;
    return o4(inkMx(pap.rgb, ink.rgb, inkv), s.a);""", CP) { g ->
            val a = rad(g, g.p("angle"))
            f4("A", g.p("level"), g.p("rough"), max(2f, g.u * 0.012f), cos(a))
            f4("B", max(1, (g.u * 0.005f).toInt()).toFloat(), sin(a), max(3f, g.u * 0.014f * g.p("spacing")), g.p("wear"))
            f4("C", g.p("carve"), b(g.i("invert") == 1))
            color4("ink", g.col("ink")); color4("pap", g.col("paper"))
        },
        EffectType.ETCHING_PLATE to p("""
$SKIP
    float L = lb(x, y, B.y);
    float tone = cl1((1.0 - L) * (0.7 + A.w * 0.8));
    float inkv = 0.0;
    for (int l = 0; l < 3; l++) {
        float thr = 0.12 + 0.3 * float(l);
        if (tone < thr || float(l) >= B.x) break;
        float an = A.z + (l == 1 ? 1.5708 : (l == 2 ? 0.7854 : 0.0));
        float rx = x * cos(an) + y * sin(an); float ry = -x * sin(an) + y * cos(an);
        float coord = rx + (L - 0.5) * A.x * A.y * 4.0 + sin(ry / (u * 0.04)) * A.x * 0.4 * A.y;
        float v = abs(fract(coord / A.x) - 0.5) * A.x;
        float wd = A.x * (0.15 + 0.5 * cl1((tone - thr) / (1.0 - thr))) * B.z;
        inkv = max(inkv, cl1(wd * 0.5 - v + 0.5));
    }
    inkv = max(inkv, cl1(sobel(x, y) * 1.5 - 0.2));
    return o4(inkMx(pap.rgb, ink.rgb, inkv), s.a);""", CP) { g ->
            f4("A", max(2f, g.u * (0.005f + 0.014f * g.p("spacing"))), g.p("bend"), rad(g, g.p("angle")), g.amt)
            f4("B", g.i("layers").coerceIn(1, 3).toFloat(), max(1, (g.u * 0.002f).toInt()).toFloat(), g.p("thick"))
            color4("ink", g.col("ink")); color4("pap", g.col("paper"))
        },
        EffectType.UKIYOE_PRINT to p("""
    float4 s0 = here(p);
    if (none(s0)) return half4(0);
    float4 s = smp(x + 0.5 - A.w, y + 0.5 + A.w * 0.5);
    float al = max(s0.a, s.a);
    float3 base = qc3(sat((a8(s) > 0.0 ? s : s0).rgb, 1.0 - A.y * 0.35), A.x);
    float grain = (gnoise(x / (u * 0.2), y / (u * 0.004), 2.0) - 0.5) * 0.1 * B.x;
    float3 cc = mix(base, pap.rgb, A.y * 0.3);
    cc = mix(cc, deep.rgb, B.y * (1.0 - sm(0.0, 0.6, (y - bnd.y) / max(bnd.w - bnd.y, 1.0)))) + grain;
    float o = cl1(sobel(x, y) * 3.0 - 0.4) * min(1.0, A.z * 1.4);
    return o4(mix(clamp(cc, 0.0, 1.0), ink.rgb, o), al);""", CP + "uniform float4 deep;\n") { g ->
            f4("A", g.i("levels").toFloat(), g.p("muted"), g.p("outline"), g.p("shift") * g.u * 0.004f)
            f4("B", g.p("grain"), g.p("bokashi"))
            color4("deep", g.col("deep"))
            color4("ink", g.col("outline")); color4("pap", g.col("paper"))
        },
        EffectType.FRESCO_PLASTER to p("""
$SKIP
    float mott = ${fb("x / (u * 0.05)", "y / (u * 0.05)", 2)};
    float3 c = mix(sat(s.rgb, 0.75), pl.rgb, cl1(A.x * 0.55 + (mott - 0.5) * 0.3 * A.x * B.y));
    float wx = x + (gnoise(x / (u * 0.04), y / (u * 0.04), 4.0) - 0.5) * A.z * 0.4;
    float wy = y + (gnoise(x / (u * 0.04) + 5.0, y / (u * 0.04), 5.0) - 0.5) * A.z * 0.4;
    float gap = vor(wx, wy, A.z, 3.0).y * A.z;
    float crack = cl1(1.0 - gap / A.w) * A.y;
    float chipM = sm(0.72 - B.x * 0.25, 0.76 - B.x * 0.25, ${fb("x / (u * 0.09)", "y / (u * 0.09)", 8)}) * (B.x > 0.01 ? 1.0 : 0.0);
    c = mix(c, pl.rgb, chipM * 0.85);
    return o4(c * (1.0 - crack * 0.6), s.a);""", "uniform float4 pl;\n") { g ->
            f4("A", g.amt, g.p("cracks"), max(6f, g.u * (0.05f + 0.2f * g.p("scale"))), max(1.2f, g.u * 0.0025f * g.p("crackW")))
            f4("B", g.p("chips"), g.p("mottle"))
            color4("pl", g.col("plaster"))
        },
        EffectType.MOSAIC_TESSERAE to p("""
$SKIP
    float gx = (x - frameOrg.x) / A.x; float gy = (y - frameOrg.y) / A.x;
    float ix = floor(gx); float iy = floor(gy);
    float f1 = 9.0; float f2 = 9.0; float bpx = 0.0; float bpy = 0.0; float bid = 0.0;
    for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++) {
        float ax = ix + float(k); float ay = iy + float(j);
        float2 hs = 0.7 * float2(ghash(ax, ay, 1.0), ghash(ax, ay, 2.0));
        hs += A.w * (0.35 - hs);
        float px = ax + 0.15 + hs.x; float py = ay + 0.15 + hs.y;
        float d = length(float2(gx - px, gy - py));
        if (d < f1) { f2 = f1; f1 = d; bpx = px; bpy = py; bid = ghash(ax, ay, 5.0); } else if (d < f2) f2 = d;
    }
    float gap = (f2 - f1) * A.x;
    float4 tc = smp(bpx * A.x + frameOrg.x, bpy * A.x + frameOrg.y);
    if (a8(tc) < 128.0) tc = s;
    float tone = 1.0 + (bid - 0.5) * 0.3 * A.z + (1.0 - f1 * 1.2) * 0.08 * B.x;
    return o4(mix(gc.rgb, clamp(tc.rgb * tone, 0.0, 1.0), sm(A.y * 0.5, A.y, gap)), s.a);""", "uniform float4 gc;\n") { g ->
            val ts = max(5f, g.u * (0.015f + 0.07f * g.p("size")))
            f4("A", ts, (0.5f + 3f * g.p("grout")) * max(1f, ts * 0.04f), g.p("vary"), g.p("regular"))
            f4("B", g.p("bulge"))
            color4("gc", g.col("grout"))
        },
        EffectType.PIXEL_STAIN to p("""
$SKIP
    float gx = (x + 0.5) / A.x - 0.5; float gy = (y + 0.5) / A.x - 0.5;
    float ix = floor(gx); float iy = floor(gy);
    float nz = (gnoise(x / (A.x * 0.7), y / (A.x * 0.7), 2.0) - 0.5) * A.y * 1.2;
    float nz2 = (gnoise(x / (A.x * 0.7) + 7.0, y / (A.x * 0.7), 3.0) - 0.5) * A.y * 1.2;
    float fx2 = sm(0.5 - A.w, 0.5 + A.w, cl1(gx - ix + nz)); float fy2 = sm(0.5 - A.w, 0.5 + A.w, cl1(gy - iy + nz2));
    float sa = 0.0; float3 sc = float3(0.0);
    for (int j = 0; j < 2; j++) for (int k = 0; k < 2; k++) {
        float cx0 = clamp(ix + float(k), 0.0, B.x - 1.0); float cy0 = clamp(iy + float(j), 0.0, B.y - 1.0);
        float4 c = blockAvg(cx0 * A.x, cy0 * A.x, A.x);
        float wt = (k == 0 ? 1.0 - fx2 : fx2) * (j == 0 ? 1.0 - fy2 : fy2) * c.a;
        sa += wt; sc += c.rgb * wt;
    }
    float3 rgbc = sa > 1e-4 ? sc / sa : s.rgb;
    rgbc = mix(rgbc, cloth.rgb, B.w);
    float wv = abs(fract(x / B.z) - 0.5) + abs(fract(y / B.z) - 0.5);
    return o4(rgbc * (1.05 - A.z * 0.2 * wv), s.a);""", "uniform float4 cloth;\n") { g ->
            val cs = max(3, (g.u * (0.012f + 0.06f * g.p("size"))).toInt())
            val bleed = g.p("bleed")
            f4("A", cs.toFloat(), bleed, g.p("weave"), 0.05f + 0.45f * bleed)
            f4("B", ceil(g.w / cs.toFloat()).coerceAtLeast(1f), ceil(g.h / cs.toFloat()).coerceAtLeast(1f), max(1f, cs / 3f * g.p("thread")), g.p("wash"))
            color4("cloth", g.col("cloth"))
        },
        EffectType.PAINT_BY_NUMBERS to p("""
$SKIP
    float id0 = rid(x + 0.5, y + 0.5);
    if (id0 < 0.0) return o4(pap.rgb, s.a);
    float lv = A.x; float m = max(lv - 1.0, 1.0);
    float qb = mod(id0, lv); float qg = mod(floor(id0 / lv), lv); float qr = floor(id0 / (lv * lv));
    float3 c = mix(pap.rgb, float3(qr, qg, qb) / m, A.y * 0.85);
    float line = 0.0;
    if (id0 != rid(x + 0.5 + A.w, y + 0.5) || id0 != rid(x + 0.5, y + 0.5 + A.w)) line = 1.0;
    float ccx = (floor(x / A.z) + 0.5) * A.z; float ccy = (floor(y / A.z) + 0.5) * A.z;
    float gx = floor((x - ccx) / B.x + 1.5); float gy = floor((y - ccy) / B.x + 2.5);
    if (line == 0.0 && gx >= 0.0 && gx <= 2.0 && gy >= 0.0 && gy <= 4.0) {
        float dI = mod(id0, 9.0) * 5.0 + gy;
        float bits = 0.0;
        for (int i = 0; i < 45; i++) { if (float(i) == dI) bits = digs[i]; }
        if (mod(floor(bits / exp2(2.0 - gx)), 2.0) > 0.5) {
            float q = A.z * 0.3;
            if (rid(ccx, ccy) == id0 && rid(ccx + q, ccy) == id0 && rid(ccx - q, ccy) == id0 && rid(ccx, ccy + q) == id0 && rid(ccx, ccy - q) == id0) line = 0.85;
        }
    }
    return o4(mix(c, ink.rgb, line), s.a);""", CP + """
uniform float digs[45];
float rid(float x, float y) {
    float4 s = smp(x, y);
    if (a8(s) < 128.0) return -1.0;
    float m = max(A.x - 1.0, 1.0);
    float3 q = floor(s.rgb * m + 0.5);
    return (q.r * A.x + q.g) * A.x + q.b;
}
""") { g ->
            val lv = g.i("levels")
            val cs = max(12f, g.u * (0.1f - 0.06f * g.p("num")))
            f4("A", lv.toFloat(), g.p("fill"), cs, max(1f, g.u * 0.0025f * g.p("thick")))
            f4("B", max(1f, cs * 0.07f * g.p("numSize")))
            setFloatUniform("digs", floatArrayOf(
                2f, 6f, 2f, 2f, 7f, 7f, 1f, 7f, 4f, 7f, 7f, 1f, 7f, 1f, 7f, 5f, 5f, 7f, 1f, 1f, 7f, 4f, 7f, 1f, 7f,
                7f, 4f, 7f, 5f, 7f, 7f, 1f, 2f, 2f, 2f, 7f, 5f, 7f, 5f, 7f, 7f, 5f, 7f, 1f, 7f))
            color4("ink", g.col("ink")); color4("pap", g.col("paper"))
        },
    )

    /** The hard cel shade: the outline outside the shape from the (outside) distance; inside, rings of taps stand for the inside distance. */
    val DIST: Map<EffectType, DistPort> = mapOf(
        EffectType.CEL_SHADE_HARD to DistPort(p("""
    float4 s = float4(content.eval(p));
    if (s.a < 0.5 / 255.0) {
        if (A.z > 0.01 && dist(x, y) < A.y) return o4(ink.rgb, clamp(A.y - dist(x, y) + 0.5, 0.0, 1.0));
        return half4(0);
    }
    float4 c0 = unp(s);
    float l = lum(c0.rgb);
    float sc = clamp(0.62 / max(l, 0.08), 0.3, 4.0);
    float lt = lb(x, y, B.x);
    float dark = 1.0 - B.y * 0.8;
    float k = lt >= A.x ? 1.12 : dark;
    if (B.z > 0.0) k = mix(dark, 1.12, sm(A.x - B.z, A.x + B.z, lt));
    float3 c = clamp(c0.rgb * sc * k, 0.0, 1.0);
    if (B.w > 0.0 && lt >= A.x + (1.0 - A.x) * 0.6) c = mix(c, float3(1.0), B.w);
    float ringR = A.y * 0.8;
    float near = 0.0;
    for (int i = 0; i < 8; i++) {
        float an = float(i) * 0.7853982;
        if (a8(at(tr(x + cos(an) * ringR), tr(y + sin(an) * ringR))) < 128.0 || a8(at(tr(x + cos(an) * ringR * 0.5), tr(y + sin(an) * ringR * 0.5))) < 128.0) near = 1.0;
    }
    float o = max(cl1(sobel(x, y) * 3.0 - 0.6), near) * min(1.0, A.z * 1.5);
    return o4(mix(clamp(c, 0.0, 1.0), ink.rgb, o), c0.a);""", "uniform float4 ink;\n") { g ->
            f4("A", g.p("thresh"), max(1.5f, g.u * (0.004f + 0.014f * g.p("outline"))), g.p("outline"))
            f4("B", max(1, (g.u * 0.002f).toInt()).toFloat(), g.p("shadow"), g.p("soft") * 0.3f, g.p("shine") * 0.7f)
            color4("ink", g.col("ink"))
        }, outside = true) { max(1.5f, u * (0.004f + 0.014f * p("outline"))) * 1.5f + 2f },
    )
}

