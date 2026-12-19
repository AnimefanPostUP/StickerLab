package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.ModType
import kotlin.math.floor
import kotlin.math.max

/**
 * GenFx14a pass ports (ICICLES, GOO_BUBBLES, COMET_TAIL, PIXEL_OUTLINE).
 * Not ported (need the distance to the edge: use the distance pack): CRYSTAL_SPIKES SHADOW_TENDRILS SMOLDER
 * PEARL_OUTLINE ZIGZAG_OUTLINE STITCH_OUTLINE BRUSH_OUTLINE RAINBOW_OUTLINE BULB_OUTLINE OUTLINE_RIPPLE.
 * Not ported (search range too large): SNOW_PILE.
 */
internal object GpuPasses14a {
    private const val LIB14 = """
float4 pm(float3 c, float a) { float k = clamp(a, 0.0, 1.0); return float4(clamp(c, 0.0, 1.0) * k, k); }
float4 ovr(float4 top, float4 bot) { return top + bot * (1.0 - top.a); }
bool solid14(float x, float y) {
    if (x < 0.0 || y < 0.0 || x >= wh.x || y >= wh.y) return false;
    return float(content.eval(float2(x + 0.5, y + 0.5)).a) * 255.0 > 128.5;
}
// a shaded ball (premultiplied) at pixel center (px, py), lit from the top left
float4 ballAt(float px, float py, float bx, float by, float r, float4 col, float alpha, float gloss) {
    if (r < 0.5 || alpha <= 0.0) return float4(0.0);
    float dx = (px - bx) / r; float dy = (py - by) / r;
    float d2 = dx * dx + dy * dy;
    if (d2 >= 1.0) return float4(0.0);
    float z = sqrt(1.0 - d2);
    float lit = 0.45 + 0.55 * clamp(-0.45 * dx - 0.55 * dy + 0.7 * z, 0.0, 1.0);
    float sx = dx + 0.35; float sy = dy + 0.4;
    float spec = gloss * clamp(1.0 - (sx * sx + sy * sy) * 9.0, 0.0, 1.0);
    float edge = clamp((1.0 - sqrt(d2)) * r, 0.0, 1.0);
    return pm(col.rgb * lit + spec, alpha * edge * col.a);
}
"""

    private const val ICE_LIB = """
// the nearest solid pixel above (x, y) within li rows: its distance, 0 = none (every row for 24, then every st-th)
float scanUp(float x, float y, float li) {
    float st = max(1.0, ceil((li - 24.0) / 72.0));
    for (int i = 1; i <= 96; i++) {
        float d = i <= 24 ? float(i) : 24.0 + float(i - 24) * st;
        if (d > li) break;
        if (y - d < 0.0) break;
        if (solid14(x, y - d)) {
            if (d > 24.0 && st > 1.0) {
                for (int j = 1; j <= 7; j++) {
                    if (float(j) >= st) break;
                    float kk = d - st + float(j);
                    if (solid14(x, y - kk)) return kk;
                }
            }
            return d;
        }
    }
    return 0.0;
}
"""

    private const val COMET_LIB = """
uniform float4 D;
float fbm2(float x, float y, float s) { return gnoise(x, y, s) * 0.65 + gnoise(x * 2.1, y * 2.1, s + 5.0) * 0.35; }
float flowUp(float x, float y, float q, float s) {
    float a = fbm2(x, y + q * 2.0, s); float b = fbm2(x, y + (q - 1.0) * 2.0, s);
    float v = (1.0 - q) * a + q * b;
    return clamp(0.5 + (v - 0.5) / sqrt((1.0 - q) * (1.0 - q) + q * q), 0.0, 1.0);
}
float3 grad3(float v, float3 a, float3 b, float3 c) { return v < 0.5 ? mix(a, b, v * 2.0) : mix(b, c, v * 2.0 - 1.0); }
// the nearest solid pixel from (x, y) along dir within len: its distance (every px for 16, then every st-th), 1e9 = none
float hit14(float x, float y, float2 dir, float len) {
    float st = max(1.0, ceil((len - 16.0) / 80.0));
    for (int i = 0; i <= 96; i++) {
        float d = i <= 16 ? float(i) : 16.0 + float(i - 16) * st;
        if (d > len) break;
        if (solid14(x + dir.x * d, y + dir.y * d)) {
            if (d > 16.0 && st > 1.0) {
                for (int j = 1; j <= 7; j++) {
                    if (float(j) >= st) break;
                    float kk = d - st + float(j);
                    if (solid14(x + dir.x * kk, y + dir.y * kk)) return kk;
                }
            }
            return d;
        }
    }
    return 1e9;
}
"""

    private const val PIX_LIB = """
bool cellSolid(float ci, float cj, float s) {
    if (ci < 0.0 || cj < 0.0 || ci * s >= wh.x || cj * s >= wh.y) return false;
    return a8(blockAvg(ci * s, cj * s, s)) > 100.0;
}
"""

    val PORTS: Map<ModType, Port> = mapOf(
        ModType.ICICLES to Port("""
    float4 res = float4(content.eval(p));
    float len = A.x; float cw = A.y;
    float cell = floor(x / cw); float fxx = x / cw - cell;
    float prof = 1.0 - abs(fxx * 2.0 - 1.0);
    float ln = len * (0.35 + 0.65 * ghash(cell, 1.0, 0.0)) * prof;
    if (ln >= 1.0 && floor(res.a * 255.0 + 0.5) <= 128.0) {
        float k = scanUp(x, y, floor(ln));
        if (k > 0.0) {
            float q = k / ln;
            float sh = 0.78 + 0.4 * (1.0 - fxx) * prof + 0.12 * (1.0 - q);
            res = ovr(pm(B.rgb * sh, 0.95 - 0.3 * q), res);
        }
    }
    if (A.z > 0.5) {
        float r = max(1.0, cw * 0.16);
        float cell0 = floor(x / cw);
        for (int c = -1; c <= 1; c++) {
            float cl2 = cell0 + float(c);
            float xm = floor(cl2 * cw + cw * 0.5);
            if (xm < 0.0 || xm >= wh.x) continue;
            if (abs(x - xm) > r + 1.0) continue;
            if (ghash(cl2, 2.0, 0.0) >= 0.6) continue;
            float pm0 = 1.0 - abs((xm / cw - cl2) * 2.0 - 1.0);
            if (len * (0.35 + 0.65 * ghash(cl2, 1.0, 0.0)) * pm0 < 1.0) continue;
            float q = fract(A.w + ghash(cl2, 3.0, 0.0));
            float dD = len * pm0 + q * len * 2.5;
            float e0 = floor(y + 0.5 - dD - r);
            for (int j = 0; j <= 40; j++) {
                float ey = e0 + float(j);
                if (ey > y + 0.5 - dD + r + 1.0) break;
                if (ey < 0.0 || ey > wh.y - 2.0) continue;
                if (solid14(xm, ey) && !solid14(xm, ey + 1.0)) {
                    float4 bl = ballAt(x + 0.5, y + 0.5, xm + 0.5, ey + dD, r, B, 1.0 - q, 0.6);
                    res = ovr(bl, res);
                }
            }
        }
    }
    return half4(res);""", LIB14 + ICE_LIB) { g ->
            val len = max(3f, (0.04f + g.p("size") * 0.22f) * g.u); val cw = max(3f, (0.012f + g.p("width") * 0.05f) * g.u)
            f4("A", len, cw, b(g.sp != 0), g.n * g.t)
            color4("B", g.col("ice"))
        },
        ModType.GOO_BUBBLES to Port("""
    float4 s = here(p);
    float cs = A.x; float dens = A.y;
    float4 res = float4(0.0);
    if (s.a > 0.0) {
        float l = 0.45 + 0.75 * lum(s.rgb);
        res = pm(mix(s.rgb, clamp(B.rgb * l, 0.0, 1.0), clamp(amt, 0.0, 1.0)), s.a);
    }
    float cw = floor(wh.x / cs) + 1.0; float chh = floor(wh.y / cs) + 1.0;
    float cx0 = floor(x / cs); float cy0 = floor(y / cs);
    float4 bc = float4(mix(B.rgb, float3(1.0), 0.15), mix(B.a, 1.0, 0.15));
    float4 rc = float4(mix(B.rgb, float3(1.0), 0.5), mix(B.a, 1.0, 0.5));
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            float ci = cx0 + float(i); float cj = cy0 + float(j);
            if (ci < 0.0 || cj < 0.0 || ci >= cw || cj >= chh) continue;
            if (ghash(ci, cj, 1.0) > dens) continue;
            float bx = (ci + 0.2 + 0.6 * ghash(ci, cj, 2.0)) * cs; float by = (cj + 0.2 + 0.6 * ghash(ci, cj, 3.0)) * cs;
            if (!solid14(floor(bx), floor(by))) continue;
            float q = fract(A.z + ghash(ci, cj, 4.0));
            float r = cs * 0.45 * (0.4 + 0.6 * ghash(ci, cj, 5.0));
            float4 layer = float4(0.0);
            if (q < 0.85) {
                layer = ballAt(x + 0.5, y + 0.5, bx, by, r * sm(0.0, 0.85, q), bc, 0.9, 0.8);
            } else {
                float e = (q - 0.85) / 0.15; float rr = r * (1.0 + e * 0.6);
                float dd = abs(length(float2(x + 0.5 - bx, y + 0.5 - by)) - rr);
                if (dd < 1.2) layer = pm(rc.rgb, (1.0 - e) * (1.2 - dd) * rc.a);
            }
            res = ovr(layer, res);
        }
    }
    return half4(res);""", LIB14) { g ->
            val cs = max(4f, (0.04f + g.p("size") * 0.09f) * g.u)
            f4("A", cs, g.p("count"), g.n * g.t)
            color4("B", g.col("color"))
        },
        ModType.COMET_TAIL to Port("""
    float4 srcP = float4(content.eval(p));
    float len = A.x; float sc = A.y; float q = A.z;
    float2 dir = A.w < 0.5 ? float2(1.0, 0.0) : A.w < 1.5 ? float2(-1.0, 0.0) : A.w < 2.5 ? float2(0.0, -1.0) : float2(0.0, 1.0);
    float d = hit14(x, y, dir, len);
    float4 fireC = float4(0.0);
    if (d > 0.0 && d <= len) {
        float across = A.w < 1.5 ? y : x;
        float v = flowUp(across / sc, -d / sc, q, 11.0);
        float k = 1.0 - d / len;
        float fire = k * 1.35 - (1.0 - v) * 0.75;
        if (fire > 0.0) fireC = pm(grad3(clamp(fire, 0.0, 1.0), D.rgb, C.rgb, B.rgb), fire * 2.2);
    }
    return half4(ovr(srcP, fireC));""", LIB14 + COMET_LIB) { g ->
            val len = max(4f, (0.08f + g.p("size") * 0.6f) * g.u)
            val sc = max(3f, g.u * (0.02f + 0.04f * (1f - g.p("rough"))))
            f4("A", len, sc, (g.n * g.t) - floor(g.n * g.t), g.i("dir").toFloat())
            color4("B", g.col("a")); color4("C", g.col("b")); color4("D", g.col("c"))
        },
        ModType.PIXEL_OUTLINE to Port("""
    float4 srcP = float4(content.eval(p));
    float s = A.x;
    float ii = floor(x / s); float j = floor(y / s);
    if (cellSolid(ii, j, s)) return half4(srcP);
    float ring = 0.0;
    for (int dj = -2; dj <= 2; dj++) {
        for (int di = -2; di <= 2; di++) {
            if (di == 0 && dj == 0) continue;
            float r = max(abs(float(di)), abs(float(dj)));
            if (r > 1.5 && A.z < 0.5) continue;
            if (ring > 0.5 && ring < 1.5) continue;
            if (ring > 1.5 && r > 1.5) continue;
            if (cellSolid(ii + float(di), j + float(dj), s)) ring = r;
        }
    }
    if (ring < 0.5) return half4(srcP);
    float4 cc = (ring > 1.5 || (A.w > 0.5 && mod(ii + j + A.y, 2.0) < 0.5)) ? C : B;
    return half4(ovr(srcP, pm(cc.rgb, cc.a)));""", LIB14 + PIX_LIB) { g ->
            val s = max(2, ((0.006f + g.p("size") * 0.025f) * g.u + 0.5f).toInt())
            f4("A", s.toFloat(), (if (g.sp == 0) 0 else g.step(g.n * 2)).toFloat(), b(g.i("double") == 1), b(g.sp != 0))
            color4("B", g.col("a")); color4("C", g.col("b"))
        },
    )
}
