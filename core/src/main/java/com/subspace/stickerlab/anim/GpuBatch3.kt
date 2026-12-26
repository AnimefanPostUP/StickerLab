package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.ModType
import kotlin.math.max

/**
 * The GPU ports of the passes of `ext/Batch3AFx.kt` and `ext/Batch3BFx.kt` (the CPU kernels are the
 * reference; the per-frame numbers come from the same functions). The other kernels there are fields
 * and draws, which need no port.
 */
object GpuBatch3 {
    private const val H = """
float al(float x, float y) { return float(content.eval(float2(x, y)).a); }
float2 tap(int i) {
    float r = sqrt((float(i) + 0.5) / 24.0); float a = float(i) * 2.399963;
    return float2(cos(a), sin(a)) * r;
}
float soft(float x, float y, float r) {
    float s = 0.0;
    for (int i = 0; i < 24; i++) { float2 q = tap(i) * r; s += al(x + q.x, y + q.y); }
    return s / 24.0;
}
half4 tinted(float4 c, float k) { float a = clamp(k * c.a, 0.0, 1.0); return half4(float4(c.rgb * a, a)); }
"""

    private fun p(body: String, decl: String = "", set: RuntimeShader.(Gx) -> Unit) = Port(body, H + decl, set)

    private const val COL = "uniform float4 cc;\n"
    private const val TWO = "uniform float4 c1;\nuniform float4 c2;\n"

    val RECOLORS: Map<ModType, Port> = emptyMap()
    val MASKS: Map<ModType, Port> = emptyMap()
    val WARPS: Map<ModType, Port> = emptyMap()

    val PASS: Map<ModType, Port> = mapOf(
        ModType.STACKED_SHADOWS to p("""
    float3 sum = float3(0.0); float sa = 0.0;
    for (int k = 1; k <= 6; k++) {
        float fk = float(k);
        if (fk > A.z) break;
        float cb = cos(B.x * (fk - 1.0)); float sb = sin(B.x * (fk - 1.0));
        float s = al(x + 0.5 - (A.x * cb - A.y * sb) * fk, y + 0.5 - (A.y * cb + A.x * sb) * fk) * A.w * max(0.0, 1.0 - B.y * (fk - 1.0));
        float m = (1.0 - sa) * s;
        float3 c = mix(c1.rgb, c2.rgb, (fk - 1.0) / max(1.0, A.z - 1.0));
        sum += c * m; sa += m;
    }
    return half4(float4(sum, sa));""", TWO) { g ->
            val v = g.stackedV()
            f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[5])
            color4("c1", g.col("near")); color4("c2", g.col("far"))
        },
        ModType.CUTOUT_SHADOW to p("""
    float2 d0 = float2(x + 0.5, y + 0.5) - A.xy;
    float2 q = abs(float2(d0.x * C.x + d0.y * C.y, d0.y * C.x - d0.x * C.y)) - (A.zw - B.w);
    float sd = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - B.w;
    float cov = clamp(0.5 - sd, 0.0, 1.0);
    if (cov <= 0.0) return half4(0);
    float sh = soft(x + 0.5 - B.x, y + 0.5 - B.y, B.z) * amt;
    return o4(mix(c1.rgb, c2.rgb, sh), c1.a * cov);""", TWO) { g ->
            val v = g.cutoutV()
            f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[5], v[6], v[7]); f4("C", v[8], v[9])
            color4("c1", g.col("panel")); color4("c2", g.col("color"))
        },
        ModType.CONTACT_SHADOW to p("""
    float d = (y + 0.5 - A.x - B.y) / A.w;
    if (abs(d) > 3.5) return half4(0);
    float sum = 0.0; float ws = 0.0;
    for (int k = -4; k <= 4; k++) {
        float wt = 5.0 - abs(float(k));
        float xx = B.x + (x + 0.5 - B.x) / B.z + float(k) * A.z * 0.25;
        float m = 0.0;
        for (int j = 0; j < 8; j++) m = max(m, al(xx, A.x - A.y * float(j) / 7.0) * (1.0 - 0.075 * float(j)));
        sum += m * wt; ws += wt;
    }
    float prof = exp(-d * d * (d < 0.0 ? 0.5 : 1.2));
    return tinted(cc, clamp(sum / ws * prof * 1.5, 0.0, 1.0) * amt);""", COL) { g ->
            val v = g.contactV()
            f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[5], v[6])
            color4("cc", g.col("color"))
        },
        ModType.FLOATING_SHADOW to p("""
    float qx = B.y + (x + 0.5 - B.w - B.y) / A.y;
    float qy = B.z + (y + 0.5 - A.z) / (C.x * A.y);
    float sh = 0.0;
    if (qy > -A.w * 8.0 && qy < wh.y + A.w * 8.0) sh = soft(qx, qy, A.w * 3.0) * B.x;
    float4 e = float4(content.eval(float2(x + 0.5 - B.w, y + 0.5 + A.x)));
    float a = clamp(sh * cc.a, 0.0, 1.0);
    return half4(e + float4(cc.rgb * a, a) * (1.0 - e.a));""", COL) { g ->
            val v = g.floatingV()
            f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[5], v[6], v[7]); f4("C", v[8])
            color4("cc", g.col("color"))
        },
        ModType.COLOR_SHADOW to p("""
    float4 sum = float4(0.0);
    for (int i = 0; i < 24; i++) {
        float2 q = tap(i) * A.z;
        sum += float4(content.eval(float2(x + 0.5 - A.x + q.x, y + 0.5 - A.y + q.y)));
    }
    if (sum.a < 0.05) return half4(0);
    float3 c = sum.rgb / sum.a;
    float l = lum(c);
    return o4(mix(clamp((l + (c - l) * B.x) * B.y, 0.0, 1.0), cc.rgb, B.z), sum.a / 24.0 * A.w * 1.3);""", COL) { g ->
            val v = g.colorShadowV()
            f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[5], v[6])
            color4("cc", g.col("color"))
        },
        ModType.PIXEL_SHADOW to p("""
    float bx = floor((x + 0.5 - A.y) / A.x); float by = floor((y + 0.5 - A.z) / A.x);
    for (int k = 1; k <= 16; k++) {
        float fk = float(k);
        if (fk > B.y) break;
        if (al(A.y + (bx - A.w * fk + 0.5) * A.x, A.z + (by - B.x * fk + 0.5) * A.x) >= 0.5) {
            float q = (fk - 1.0) / max(1.0, B.y - 1.0);
            return tinted(mix(cc, c2, C.y * q), B.z * (1.0 - C.x * q));
        }
    }
    return half4(0);""", COL + "uniform float4 c2;\n") { g ->
            val v = g.pixelShadowV()
            f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[5], v[6]); f4("C", v[7], v[8])
            color4("cc", g.col("color")); color4("c2", g.col("far"))
        },
        ModType.DASHED_SHADOW to p("""
    float qx = x + 0.5 - A.x; float qy = y + 0.5 - A.y; float lw = A.z; float spc = B.x;
    if (al(qx, qy) < 0.5) return half4(0);
    bool edge = al(qx + lw, qy) < 0.5 || al(qx - lw, qy) < 0.5 || al(qx, qy + lw) < 0.5 || al(qx, qy - lw) < 0.5;
    float k = 0.0;
    if (edge) {
        if (fract(turnsOf(qy - (bnd.y + bnd.w) * 0.5, qx - (bnd.x + bnd.z) * 0.5) * A.w - B.y) < C.x) k = 1.0;
    } else if (B.w > 2.5) {
        float2 gd = fract(float2(x, y) / spc) - 0.5;
        if (dot(gd, gd) < 0.06) k = 0.85;
    } else if (B.w > 1.5) {
        k = 0.4;
    } else if (B.w < 0.5) {
        float row = floor(y / spc);
        if (abs(y + 0.5 - (row + 0.5) * spc) < lw * 0.55 && fract(x / (spc * 2.0) + row * 0.5 - B.y) < 0.6) k = 0.85;
    }
    return tinted(cc, k * B.z);""", COL) { g ->
            val v = g.dashedV()
            f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[5], v[6], v[7]); f4("C", v[8])
            color4("cc", g.col("color"))
        },
        ModType.HATCHED_SHADOW to p("""
    float s = al(x + 0.5 - A.x, y + 0.5 - A.y);
    if (s <= 0.0) return half4(0);
    float spc = A.z;
    float hx = x * C.x - y * C.y; float hy = x * C.y + y * C.x;
    float k = clamp(0.5 + (0.21 * B.z - abs(fract((hx + hy + 1.0) * 0.7071 / spc - A.w) - 0.5)) * spc, 0.0, 1.0);
    if (B.x > 0.5) k = max(k, clamp(0.5 + (0.17 * B.z - abs(fract((hx - hy) * 0.7071 / spc + A.w) - 0.5)) * spc, 0.0, 1.0));
    return tinted(cc, max(k, B.w) * s * B.y);""", COL) { g ->
            val v = g.hatchV()
            f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[5], v[6], v[7]); f4("C", v[8], v[9])
            color4("cc", g.col("color"))
        },
        ModType.FAKE_AO to p("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float sa = 0.0; float sl = 0.0;
    for (int i = 0; i < 24; i++) {
        float2 q = tap(i) * A.x;
        float4 v = float4(content.eval(float2(x + 0.5 + A.w + q.x, y + 0.5 + B.x + q.y)));
        sa += v.a; sl += lum(v.rgb);
    }
    float edge = clamp((1.0 - sa / 24.0) * 1.9 * B.y, 0.0, 1.0);
    float crease = sa > 0.01 ? clamp((sl / sa - lum(s.rgb)) * A.z, 0.0, 1.0) : 0.0;
    float occ = clamp(edge + crease, 0.0, 1.0) * A.y;
    return o4(s.rgb * (1.0 - occ * (1.0 - cc.rgb)), s.a);""", COL) { g ->
            val v = g.aoV()
            f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[5])
            color4("cc", g.col("color"))
        },
        ModType.LIGHT_WRAP to p("""
    float4 s = here(p);
    float cov = soft(x + 0.5, y + 0.5, A.x);
    if (none(s) && cov <= 0.01) return half4(0);
    float inv = 1.0 / (B.x * 0.5);
    float side = clamp(0.5 + 0.8 * ((x + 0.5 - (bnd.x + bnd.z) * 0.5) * A.y + (y + 0.5 - (bnd.y + bnd.w) * 0.5) * A.z) * inv, 0.0, 1.0);
    float3 lc = mix(c2.rgb, c1.rgb, side);
    float str = (B.w + (1.0 - B.w) * side) * A.w;
    float edge = clamp((1.0 - cov) * 2.2, 0.0, 1.0) * str * B.z;
    float3 e = 1.0 - (1.0 - s.rgb) * (1.0 - lc * edge);
    float spill = clamp(clamp(cov * 2.2, 0.0, 1.0) * str * B.y, 0.0, 1.0);
    return half4(float4(e * s.a + lc * spill * (1.0 - s.a), s.a + spill * (1.0 - s.a)));""", TWO) { g ->
            val v = g.wrapV()
            f4("A", v[0], v[1], v[2], v[3]); f4("B", g.elem, g.p("spill"), g.p("onto"), g.p("around"))
            color4("c1", g.col("color")); color4("c2", g.col("other"))
        },
        ModType.SOFT_PENUMBRA to p("""
    float px = x + 0.5; float py = y + 0.5; float len = A.y;
    float reach = len * 1.05;
    if (px < bnd.x - reach || px > bnd.z + reach || py < bnd.y - reach || py > bnd.w + reach) return half4(0);
    if (al(px, py) >= 0.99) return half4(0);
    float sum = 0.0;
    for (int r = 0; r < 7; r++) {
        float an = A.x + (float(r) - 3.0) / 3.0 * A.z;
        float2 dr = float2(cos(an), sin(an));
        for (int s = 1; s <= 20; s++) {
            float d = len * float(s) / 20.0;
            if (al(px - dr.x * d, py - dr.y * d) >= 0.5) { sum += 1.0 - B.x * float(s) / 20.0; break; }
        }
    }
    return tinted(cc, sum / 7.0 * A.w);""", COL) { g ->
            val v = g.penumbraV()
            f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4])
            color4("cc", g.col("color"))
        },
        ModType.CAST_WALL to p("""
    float px = x + 0.5; float py = y + 0.5;
    float2 q = (float2(px, py) - C.yz) / B.z;
    float rr = dot(q, q);
    float glow = exp(-rr * rr) * C.x * c1.a;
    float sh = soft(A.x + (px - A.x - A.w) / A.z, A.y + (py - A.y - B.x) / A.z, B.y) * B.w;
    float wall = glow * (1.0 - sh);
    float sa = sh + wall;
    if (sa <= 0.004) return half4(0);
    return o4((c1.rgb * wall + c2.rgb * sh) / sa, sa);""", TWO) { g ->
            val v = g.castV()
            f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[5], v[6], v[7]); f4("C", v[8], v[9], v[10])
            color4("c1", g.col("light")); color4("c2", g.col("color"))
        },
        ModType.FLOOR_REFLECT_BLUR to p("""
    float d = y + 0.5 - B.z;
    if (d < 0.0 || d >= A.y) return half4(0);
    float k = d / A.y;
    float fall = (1.0 - k) * sqrt(1.0 - k) * A.w;
    float br = d * B.w;
    float shift = sin(d / B.x - T * B.y) * A.z * d * 0.14;
    float4 sum = float4(0.0);
    for (int i = 0; i < 24; i++) {
        float2 q = tap(i) * br;
        sum += float4(content.eval(float2(x + 0.5 + shift + q.x, A.x - d + q.y)));
    }
    if (sum.a <= 0.05) return half4(0);
    return o4(mix(sum.rgb / sum.a, cc.rgb, C.x), sum.a / 24.0 * fall);""", COL) { g ->
            val v = g.floorV()
            f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[5], v[6], v[7]); f4("C", v[8])
            color4("cc", g.col("color"))
        },
    )

    val DIST: Map<ModType, DistPort> = mapOf(
        ModType.INFLATE_BEVEL to DistPort(Port("""
    float4 s = here(p);
    if (none(s)) return half4(0);
    float st = max(1.0, A.x * 0.12);
    float gx = 0.0; float gy = 0.0;
    for (int i = -2; i <= 2; i++) {
        float o = float(i) * st * 0.6;
        gx += hgt(x - st, y + o) - hgt(x + st, y + o);
        gy += hgt(x + o, y - st) - hgt(x + o, y + st);
    }
    float2 n = float2(gx, gy) / (5.0 * 2.0 * st) * A.y;
    float3 nv = normalize(float3(n, 1.0));
    float a = radians(A.z); float elev = 0.7; float fl = sqrt(1.0 - elev * elev);
    float3 l = float3(cos(a) * fl, sin(a) * fl, elev);
    float diff = max(0.0, dot(nv, l));
    float3 hv = normalize(l + float3(0.0, 0.0, 1.0));
    float spec = pow(max(0.0, dot(nv, hv)), B.x) * B.y;
    float3 lit = clamp(s.rgb * (0.42 + 0.8 * diff) + spec * cc.rgb, 0.0, 1.0);
    return o4(mix(s.rgb, lit, A.w), s.a);""", COL + """
float hgt(float x, float y) {
    float k = clamp(dist(x, y) / A.x, 0.0, 1.0);
    return sqrt(1.0 - (1.0 - k) * (1.0 - k));
}
""") { g ->
            val v = g.inflateV()
            f4("A", v[0], v[1], v[2], v[3]); f4("B", g.p("tight"), g.p("gloss"))
            color4("cc", g.col("color"))
        }, outside = false) { inflateV()[0] * 1.5f + 2f },
        ModType.BIOLUME_WAKE to DistPort(Port("""
    if (float(content.eval(p).a) >= 0.5) return half4(0);
    float dd = dist(x, y);
    float reach = A.x; float cell = A.y;
    if (dd >= reach * 1.4) return half4(0);
    float q = fract(turnsOf(y + 0.5 - (bnd.y + bnd.w) * 0.5, x + 0.5 - (bnd.x + bnd.z) * 0.5) * B.x - A.z);
    float wake = q * q;
    float gx = floor(x / cell); float gy = floor(y / cell);
    float spark = 0.0;
    if (ghash(gx, gy, 0.0) > 0.4) {
        float ox = x + 0.5 - (gx + 0.3 + 0.4 * ghash(gx, gy, 1.0)) * cell;
        float oy = y + 0.5 - (gy + 0.3 + 0.4 * ghash(gx, gy, 2.0)) * cell;
        spark = sm(cell * 0.46, cell * 0.1, sqrt(ox * ox + oy * oy)) * (1.0 - sm(reach * 0.5, reach * 1.3, dd));
    }
    float glow = exp(-dd / (reach * 0.25)) * (0.2 + 0.8 * wake);
    float k = clamp(glow * 0.85 * B.y + spark * (0.12 + 1.1 * wake), 0.0, 1.0) * A.w;
    float3 c = mix(c1.rgb, c2.rgb, clamp(dd / reach, 0.0, 1.0));
    return o4(mix(c, float3(1.0), clamp(spark * wake * 0.8, 0.0, 1.0)), k);""", "uniform float4 c1;\nuniform float4 c2;\n") { g ->
            val v = g.wakeV()
            f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[5])
            color4("c1", g.col("color")); color4("c2", g.col("other"))
        }, outside = true) { wakeV()[0] * 1.5f },
    )
}
