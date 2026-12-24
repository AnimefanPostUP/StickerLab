package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.ModType
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The ported pass bodies (see [GpuPasses] for what a body gets). Each setter computes the per-frame
 * values as the CPU pass's maker does (GenFxStyle, GenFx5, GenFxColor, GenFxLight, GenFxMeme,
 * GenFxTransition) and passes them in A, B, C.
 *
 * Not ported (CPU): the passes that need a distance transform or a bevel height map over the whole
 * picture (GOLD, BRUSHED_METAL, PLASTIC, CLAY, HARD_CANDY, GUMMY, NEON_TUBE, WOOD, MARBLE, FELT,
 * LEATHER, ENAMEL_PIN, PUFFY, WET_GLOSS, SOAP_BUBBLE, DOUBLE_OUTLINE, MARCHING_ANTS, POWER_AURA,
 * RAINBOW_GLOW) and NEON_EDGES (a wide blur of the edge map).
 */
object GpuPassesPorts {
    /** Cell size in pixels from the "size" slider, as GenFxStyle's cellPx. */
    private fun Gx.cellPx(lo: Float, hi: Float, min: Int = 3) = max(min, ((lo + p("size") * (hi - lo)) * u).roundToInt())

    private const val POP_PAL = """
float3 popPal(float i, float j) {
    if (i < 0.5) return j < 0.5 ? float3(255.0, 79.0, 163.0) / 255.0 : j < 1.5 ? float3(27.0, 20.0, 100.0) / 255.0 : float3(255.0, 240.0, 79.0) / 255.0;
    if (i < 1.5) return j < 0.5 ? float3(61.0, 220.0, 255.0) / 255.0 : j < 1.5 ? float3(122.0, 0.0, 96.0) / 255.0 : float3(255.0, 138.0, 0.0) / 255.0;
    if (i < 2.5) return j < 0.5 ? float3(255.0, 210.0, 63.0) / 255.0 : j < 1.5 ? float3(0.0, 63.0, 145.0) / 255.0 : float3(255.0, 61.0, 127.0) / 255.0;
    return j < 0.5 ? float3(124.0, 255.0, 107.0) / 255.0 : j < 1.5 ? float3(91.0, 10.0, 145.0) / 255.0 : float3(1.0);
}"""

    private const val LCD_PAL = """
float3 lcdPal(float i) {
    if (i < 0.5) return float3(15.0, 56.0, 15.0) / 255.0;
    if (i < 1.5) return float3(48.0, 98.0, 48.0) / 255.0;
    if (i < 2.5) return float3(139.0, 172.0, 15.0) / 255.0;
    return float3(155.0, 188.0, 15.0) / 255.0;
}"""

    private const val CMYK = """
bool cmykOn(float x, float y, float ca, float sa, float k) {
    float s = A.x; float off = A.y;
    float rx = x * ca + y * sa + off; float ry = -x * sa + y * ca;
    float gx = (floor(rx / s) + 0.5) * s; float gy = (floor(ry / s) + 0.5) * s;
    float4 v = smp(gx * ca - gy * sa - off * ca, gx * sa + gy * ca - off * sa);
    float kk = 1.0 - max(v.r, max(v.g, v.b));
    float ak = k < 0.5 ? (1.0 - v.r - kk) / (1.0 - kk + 1e-3) : k < 1.5 ? (1.0 - v.g - kk) / (1.0 - kk + 1e-3) : k < 2.5 ? (1.0 - v.b - kk) / (1.0 - kk + 1e-3) : kk;
    float dd = length(float2(rx - gx, ry - gy)) / s;
    return dd < sqrt(clamp(ak, 0.0, 1.0)) * 0.62;
}"""

    private const val OPQ = """
bool opq(float ix, float iy, float s) {
    if (ix < 0.0 || iy < 0.0 || ix * s >= wh.x || iy * s >= wh.y) return false;
    return a8(blockAvg(ix * s, iy * s, s)) >= 128.0;
}"""

    /** [OPQ] for the grid that begins at the frame's corner (Pixel art). */
    private const val OPQ_FRAME = """
float2 start(float s) { float2 m = mod(frameOrg, s); return m - s * step(0.5, m); }
bool opf(float ix, float iy, float s) {
    float2 g = start(s) + float2(ix, iy) * s;
    if (ix < 0.0 || iy < 0.0 || g.x >= wh.x || g.y >= wh.y) return false;
    return a8(blockAvg(g.x, g.y, s)) >= 128.0;
}"""

    val PORTS: Map<ModType, Port> = mapOf(
        // ---- GenFxStyle ----
        ModType.CROSS_STITCH to Port("""
    float s = A.x;
    float ix = floor(x / s); float iy = floor(y / s);
    float4 cc = blockAvg(ix * s, iy * s, s);
    if (a8(cc) < 110.0) return half4(0);
    float lx = (x - ix * s + 0.5) / s; float ly = (y - iy * s + 0.5) / s;
    float d1 = abs(lx - ly); float d2 = abs(lx + ly - 1.0); float d = min(d1, d2);
    if (ghash(ix, iy, 9.0) < A.y && d < 0.17) {
        float q = d / 0.17;
        float k = 0.7 + 0.45 * (1.0 - q * q) - (d1 < d2 ? 0.0 : 0.08);
        return o4(cc.rgb * k, 1.0);
    }
    if ((lx < 0.12 || lx > 0.88) && (ly < 0.12 || ly > 0.88)) return o4(B.rgb * 0.65, B.a);
    return o4(B.rgb * (1.0 - 0.06 * ghash(x, y, 4.0)), B.a);""") { g ->
            f4("A", g.cellPx(0.008f, 0.05f, 4).toFloat(), if (g.sp == 0) 2f else g.rev.first * 1.05f)
            color4("B", g.col("fabric"))
        },
        ModType.TOY_BRICKS to Port("""
    float s = A.x;
    float ix = floor(x / s); float iy = floor(y / s);
    float4 c0 = blockAvg(ix * s, iy * s, s);
    if (a8(c0) < 110.0) return half4(0);
    float3 cc = sat(c0.rgb, 1.0 + amt);
    float lx = (x - ix * s + 0.5) / s - 0.5; float ly = (y - iy * s + 0.5) / s - 0.5;
    float dd = length(float2(lx, ly));
    float k = 1.0;
    if (lx < -0.44 || ly < -0.44) k = 1.18;
    else if (lx > 0.44 || ly > 0.44) k = 0.72;
    else if (dd < 0.3) k = 1.0 + (-(lx + ly) * 0.5) * (dd > 0.25 ? 1.2 : 0.4);
    else if (dd < 0.34) k = lx + ly > 0.0 ? 0.75 : 1.1;
    return o4(cc * k, 1.0);""") { g ->
            f4("A", g.cellPx(0.015f, 0.08f, 6).toFloat())
        },
        ModType.KNIT to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float s = A.x; float sh = A.y;
    float ix = floor(x / s); float iy = floor(y / sh);
    float4 v = at(clamp(ix * s + floor(s / 2.0), 0.0, wh.x - 1.0), clamp(iy * sh + floor(sh / 2.0), 0.0, wh.y - 1.0));
    float3 cc = a8(v) < 40.0 ? c.rgb : v.rgb;
    float lx = (x - ix * s + 0.5) / s; float ly = (y - iy * sh + 0.5) / sh;
    float ex = lx < 0.5 ? ((lx - 0.25) - (ly - 0.5) * 0.35) / 0.24 : ((lx - 0.75) + (ly - 0.5) * 0.35) / 0.24;
    float ey = (ly - 0.5) / 0.58;
    float dd = ex * ex + ey * ey;
    float shade = dd < 1.0 ? 0.62 + 0.55 * (1.0 - dd) - 0.1 * ey : 0.4;
    return o4(cc * mix(1.0, shade, amt), c.a);""") { g ->
            val s = g.cellPx(0.01f, 0.05f, 5)
            f4("A", s.toFloat(), max(4, (s * 0.8f).roundToInt()).toFloat())
        },
        ModType.POINTILLISM to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float s = A.x;
    float gx = x / s; float gy = y / s;
    float ix = floor(gx); float iy = floor(gy);
    float best = 9.0; float4 bc = float4(0.0);
    for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++) {
        float ax = ix + float(k); float ay = iy + float(j);
        float px = ax + 0.2 + 0.6 * ghash(ax, ay, A.y); float py = ay + 0.2 + 0.6 * ghash(ax, ay, A.y + 50.0);
        float d = (gx - px) * (gx - px) + (gy - py) * (gy - py);
        if (d < best) { best = d; bc = smp(px * s, py * s); }
    }
    if (best < 0.36 && !none(bc)) return o4(sat(bc.rgb, 1.2 + amt), c.a);
    return o4(B.rgb, c.a);""") { g ->
            f4("A", g.cellPx(0.006f, 0.035f, 3).toFloat(), if (g.sp == 0) 0f else g.step(g.n).toFloat())
            color4("B", g.col("paper"))
        },
        ModType.BRUSH_STROKES to Port("""
    float4 c0 = float4(content.eval(p));
    if (c0.a < 0.5 / 255.0) return half4(0);
    float th = gnoise(x / A.y, y / A.y, A.z * 13.0) * T * 1.5;
    float dx = cos(th) * A.x / 3.0; float dy = sin(th) * A.x / 3.0;
    float4 acc = float4(0.0);
    for (int k = -3; k <= 3; k++) acc += float4(content.eval(float2(x + 0.5 + dx * float(k), y + 0.5 + dy * float(k))));
    if (acc.a <= 0.0) return half4(c0);
    float grain = 0.9 + 0.2 * gnoise((x * cos(th) + y * sin(th)) / (A.x * 0.3 + 1.0), (-x * sin(th) + y * cos(th)) / 1.5, 5.0);
    return o4(acc.rgb / acc.a * grain, c0.a);""") { g ->
            f4("A", (0.005f + g.p("length") * 0.04f) * g.u, (0.05f + g.p("size") * 0.4f) * g.u, if (g.sp == 0) 0f else g.step(g.n).toFloat())
        },
        ModType.CMYK_HALFTONE to Port("""
    float4 c0 = here(p);
    if (none(c0)) return half4(0);
    float3 o = float3(1.0);
    if (cmykOn(x, y, 0.9659258, 0.2588190, 0.0)) o *= float3(0.05, 0.68, 0.94);
    if (cmykOn(x, y, 0.2588190, 0.9659258, 1.0)) o *= float3(0.93, 0.05, 0.55);
    if (cmykOn(x, y, 1.0, 0.0, 2.0)) o *= float3(1.0, 0.94, 0.05);
    if (cmykOn(x, y, 0.7071068, 0.7071068, 3.0)) o *= float3(0.1);
    return o4(o, c0.a);""", CMYK) { g ->
            val s = g.cellPx(0.006f, 0.04f, 3).toFloat()
            f4("A", s, g.sp * g.t * s)
        },
        ModType.STIPPLE to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float s = A.x;
    float ix = floor(x / s); float iy = floor(y / s);
    float4 cs = at(ix * s + floor(s / 2.0), iy * s + floor(s / 2.0));
    if (none(cs)) cs = c;
    float dark = 1.0 - lum(cs.rgb);
    bool on = ghash(ix, iy, A.y) < dark * (0.4 + amt);
    float px = ix * s + s * (0.25 + 0.5 * ghash(ix, iy, A.y + 3.0)); float py = iy * s + s * (0.25 + 0.5 * ghash(ix, iy, A.y + 7.0));
    float d = length(float2(x + 0.5 - px, y + 0.5 - py));
    return o4(on && d < s * 0.32 ? B.rgb : C.rgb, c.a);""") { g ->
            f4("A", g.cellPx(0.004f, 0.025f, 3).toFloat(), if (g.sp == 0) 0f else g.step(g.n).toFloat())
            color4("B", g.col("ink")); color4("C", g.col("paper"))
        },
        ModType.PIXEL_ART to Port("""
    float s = A.x; float lv = A.y - 1.0;
    float2 g0 = start(s);
    float ix = floor((x - g0.x) / s); float iy = floor((y - g0.y) / s);
    float4 cc = blockAvg(g0.x + ix * s, g0.y + iy * s, s);
    if (a8(cc) >= 128.0) {
        float3 vi = floor(cc.rgb * 255.0 + 0.5);
        float3 q = floor(floor(vi / 255.0 * lv + 0.5) * 255.0 / lv + 1e-3);
        return o4(q / 255.0, 1.0);
    }
    if (A.z > 0.5 && (opf(ix - 1.0, iy, s) || opf(ix + 1.0, iy, s) || opf(ix, iy - 1.0, s) || opf(ix, iy + 1.0, s))) return o4(B.rgb, B.a);
    return half4(0);""", OPQ_FRAME) { g ->
            f4("A", g.cellPx(0.008f, 0.05f, 3).toFloat(), g.i("levels").coerceAtLeast(2).toFloat(), b(g.p("outline") > 0.5f))
            color4("B", g.col("outline"))
        },
        ModType.POP_QUAD to Port("""
    float bl = bnd.x; float bt = bnd.y; float hw = (bnd.z - bnd.x) / 2.0; float hh = (bnd.w - bnd.y) / 2.0;
    float qx = floor((x + 0.5 - bl) / hw); float qy = floor((y + 0.5 - bt) / hh);
    if (qx < 0.0 || qx > 1.0 || qy < 0.0 || qy > 1.0) return half4(0);
    float pk = mod(qx + qy * 2.0 + A.x, 4.0);
    float4 v = smp(bl + ((x + 0.5 - bl) - qx * hw) * 2.0, bt + ((y + 0.5 - bt) - qy * hh) * 2.0);
    if (a8(v) < 100.0) return o4(popPal(pk, 0.0), 1.0);
    float l = lum(v.rgb);
    if (l < amt) return o4(popPal(pk, 1.0), 1.0);
    if (l < amt + 0.3) return o4(popPal(pk, 2.0), 1.0);
    return o4(mix(popPal(pk, 2.0), float3(1.0), 0.6), 1.0);""", POP_PAL) { g ->
            f4("A", if (g.sp == 0) 0f else g.step(g.n * 4).toFloat())
        },
        ModType.LOW_POLY to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float s = A.x;
    float gx = x / s; float gy = y / s; float ix = floor(gx); float iy = floor(gy);
    float lx = gx - ix; float ly = gy - iy;
    bool dg = ghash(ix, iy, 21.0) < 0.5;
    bool up = dg ? lx > ly : lx + ly < 1.0;
    float2 tt = dg ? (up ? float2(0.66, 0.33) : float2(0.33, 0.66)) : (up ? float2(0.33, 0.33) : float2(0.66, 0.66));
    float4 v = smp((ix + tt.x) * s, (iy + tt.y) * s);
    if (none(v)) v = c;
    float k = 1.0 + (ghash(ix * 2.0 + (up ? 1.0 : 0.0), iy, 22.0) - 0.5) * amt * 0.5;
    return o4(v.rgb * k, c.a);""") { g ->
            f4("A", g.cellPx(0.015f, 0.1f, 6).toFloat())
        },
        ModType.RUBBER_STAMP to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float wear = gnoise(x / A.z, y / A.z, A.y * 7.0) * 0.6 + ghash(x, y, A.y) * 0.4;
    float rim = (a8(at(x - 2.0, y)) < 128.0 || a8(at(x + 2.0, y)) < 128.0 || a8(at(x, y - 2.0)) < 128.0 || a8(at(x, y + 2.0)) < 128.0) ? 1.0 : 0.0;
    float a = max(rim, sm(A.x + 0.04, A.x - 0.04, lum(c.rgb))) * sm(amt * 0.75 + 0.2, amt * 0.75 + 0.1, wear);
    if (a <= 0.02) return half4(0);
    return o4(B.rgb, floor(a8(c) * a) / 255.0);""") { g ->
            f4("A", g.p("threshold"), if (g.sp == 0) 0f else g.step(g.n).toFloat(), g.u / 60f)
            color4("B", g.col("ink"))
        },
        ModType.BLUEPRINT to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float grid = (abs(fract(x / A.x) - 0.5) > 0.47 || abs(fract(y / A.x) - 0.5) > 0.47) ? 0.15 : 0.0;
    float v = clamp(sobel(x, y) * 2.5 * amt + grid + (1.0 - lum(c.rgb)) * 0.08, 0.0, 1.0);
    return o4(mix(B.rgb, float3(1.0), v), c.a);""") { g ->
            f4("A", (0.02f + g.p("grid") * 0.1f) * g.u)
            color4("B", g.col("paper"))
        },
        ModType.CHALK to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float grain = 0.55 + 0.45 * gnoise(x / (A.x * 2.0), y / (A.x * 6.0), 3.0) * ghash(x, y, 1.0);
    float v = clamp((lum(c.rgb) * 0.7 + sobel(x, y) * 1.5) * grain * amt * 1.3, 0.0, 1.0);
    float3 chalk = sat(mix(c.rgb, float3(1.0), 0.55), A.y);
    return o4(mix(B.rgb, chalk, v), c.a);""") { g ->
            f4("A", g.u / 300f, g.p("color"))
            color4("B", g.col("board"))
        },
        ModType.CONTOUR_LINES to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float l = blurLum(x, y, A.z, 0.0);
    float ln = sm(1.0 - A.y, 1.0 - A.y * 0.5, abs(fract(l * A.x - A.w) - 0.5) * 2.0);
    float3 pp = mix(sat(c.rgb, 0.35), float3(1.0), 0.7);
    float3 ik = sat(c.rgb * 0.55, 1.3);
    return o4(mix(pp, ik, ln), c.a);""") { g ->
            f4("A", g.i("levels").toFloat(), 0.08f + g.p("width") * 0.3f, max(1, (g.u / 250f).roundToInt()).toFloat(), g.sp * g.t)
        },
        ModType.INK_WASH to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float l = blurLum(x, y, A.x, 0.0);
    float wash = pow(clamp(1.0 - l, 0.0, 1.0), 1.4) * (0.85 + 0.3 * (pfbm(x * 6.0 / u, y * 6.0 / u, 0.0) - 0.5)) * amt * 1.2;
    return o4(mix(C.rgb, B.rgb, clamp(wash + sobel(x, y) * 0.8, 0.0, 1.0)), c.a);""") { g ->
            f4("A", max(1, (g.p("bleed") * 0.01f * g.u).roundToInt()).toFloat())
            color4("B", g.col("ink")); color4("C", g.col("paper"))
        },

        // ---- GenFx5 ----
        ModType.POCKET_LCD to Port("""
    float s = A.x;
    float4 v = blockAvg(floor(x / s) * s, floor(y / s) * s, s);
    if (a8(v) < 60.0) return half4(0);
    float l = clamp((lum(v.rgb) - 0.5) * A.w + 0.5, 0.0, 1.0);
    float3 o = lcdPal(floor(l * 3.999));
    if (A.y > 0.5 && (mod(x, s) < A.z || mod(y, s) < A.z)) o = mix(o, lcdPal(0.0), 0.25);
    return o4(o, 1.0);""", LCD_PAL) { g ->
            val s = (2f + g.p("size") * 0.03f * g.u).toInt().coerceAtLeast(2)
            f4("A", s.toFloat(), b(g.i("grid") == 1), max(1, s / 6).toFloat(), 0.6f + g.amt * 0.8f)
        },
        ModType.TELETEXT to Port("""
    float s = A.x; float i = floor(x / s); float j = floor(y / s);
    float4 v = blockAvg(i * s, j * s, s);
    if (a8(v) < 100.0) return half4(0);
    float3 c8 = floor(v.rgb * 255.0 + 0.5);
    float3 o = float3(c8.r > 120.0 ? 1.0 : 0.0, c8.g > 120.0 ? 1.0 : 0.0, c8.b > 120.0 ? 1.0 : 0.0);
    if (A.y >= 0.0 && ghash(j * A.z + i, A.y, 0.0) < 0.08) o = float3(1.0) - o;
    return o4(o, 1.0);""") { g ->
            val s = (3f + g.p("size") * 0.05f * g.u).toInt().coerceAtLeast(3)
            f4("A", s.toFloat(), if (g.sp == 0) -1f else g.step(g.n * 2).toFloat(), ceil(g.w / s.toFloat()).coerceAtLeast(1f))
        },
        ModType.DOT_MATRIX to Port("""
    float s = A.x;
    float4 v = blockAvg(floor(x / s) * s, floor(y / s) * s, s);
    if (a8(v) < 60.0) return half4(0);
    float lx = (mod(x, s) + 0.5) / s - 0.5; float ly = (mod(y, s) + 0.5) / s - 0.5;
    float rr = 0.08 + 0.42 * sqrt(lum(v.rgb));
    float e = sm(0.06, -0.06, cellSd(A.w, lx, ly, rr));
    float4 dt = A.y > 0.5 ? B : float4(sat(v.rgb, 1.25), 1.0);
    if (A.z > 0.5) return o4(mix(float3(16.0, 16.0, 20.0) / 255.0, dt.rgb, e), mix(1.0, dt.a, e));
    return o4(dt.rgb, floor(dt.a * 255.0 * clamp(e, 0.0, 1.0) + 0.5) / 255.0);""", CellShapes.AGSL) { g ->
            f4("A", (3f + g.p("size") * 0.04f * g.u).toInt().coerceAtLeast(3).toFloat(), b(g.i("look") == 1), b(g.i("dark") == 1), g.i("shape").toFloat())
            color4("B", g.col("color"))
        },
        ModType.SPIN_BLUR to Port("""
    float dx = x + 0.5 - ctr.x; float dy = y + 0.5 - ctr.y;
    float4 acc = float4(0.0);
    for (int k = 0; k < 10; k++) {
        float a = radians(A.x * (float(k) / 9.0 - 0.5)); float ca = cos(a); float sa = sin(a);
        acc += float4(content.eval(ctr + float2(dx * ca - dy * sa, dx * sa + dy * ca)));
    }
    if (acc.a * 255.0 < 1.0) return half4(0);
    return o4(acc.rgb / acc.a, floor(acc.a * 255.0 / 10.0) / 255.0);""") { g ->
            f4("A", g.amt * (if (g.sp == 0) 1f else g.pulse()))
        },
        ModType.SIGNAL_LOSS to Port("""
    float4 bd = float4(-1.0);
    for (int k = 0; k < 8; k++) {
        if (float(k) >= A.x) break;
        float4 bk = bands[k];
        if (y >= bk.x && y < bk.x + bk.y) { bd = bk; break; }
    }
    if (bd.y < 0.0) return content.eval(p);
    float4 s = at(tr(x - bd.z), y);
    if (none(s)) return half4(0);
    if (bd.w > 0.5) { float gg = ghash(x, y, A.y); return o4(float3(gg), s.a); }
    return o4(s.rgb, s.a);""", "uniform float4 bands[8];\n") { g ->
            val st = g.step(g.n); val nb = min(8, 2 + (g.amt * 6).toInt())
            val arr = FloatArray(32)
            for (k in 0 until nb) {
                arr[k * 4] = g.bounds.top + g.hash(st, k, 1) * g.bounds.height()
                arr[k * 4 + 1] = (0.01f + 0.06f * g.hash(st, k, 2)) * g.u
                arr[k * 4 + 2] = (g.hash(st, k, 3) - 0.5f) * 0.12f * g.u * g.amt
                arr[k * 4 + 3] = b(g.hash(st, k, 4) < 0.5f)
            }
            setFloatUniform("bands", arr)
            f4("A", nb.toFloat(), st.toFloat())
        },

        // ---- GenFxColor ----
        ModType.ANAGLYPH to Port("""
    float4 ca = smp(x + 0.5 + A.x, y + 0.5); float4 cb = smp(x + 0.5 - A.x, y + 0.5);
    float al = max(a8(ca), a8(cb));
    if (al < 0.5) return half4(0);
    float la = a8(ca) > 0.5 ? lum(ca.rgb) : 1.0; float lb = a8(cb) > 0.5 ? lum(cb.rgb) : 1.0;
    return o4(float3(la, lb, lb), al / 255.0);""") { g ->
            f4("A", g.amt * 0.02f * g.u * (if (g.sp == 0) 1f else 0.6f + 0.4f * sin(TAU * g.sp * g.t)))
        },

        // ---- GenFxLight ----
        ModType.HALFTONE_SHADOW to Port("""
    if (a8(at(tr(x - A.x), tr(y - A.y))) < 128.0) return half4(0);
    float rx = (x + y) * 0.7071 / A.z; float ry = (x - y) * 0.7071 / A.z;
    if (length(float2(fract(rx) - 0.5, fract(ry) - 0.5)) < 0.33) return o4(B.rgb, B.a);
    return half4(0);""") { g ->
            val d = g.p("distance") * 0.06f * g.u * (if (g.sp == 0) 1f else 0.8f + 0.2f * sin(TAU * g.sp * g.t))
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("A", d * kotlin.math.cos(a).toFloat(), d * sin(a).toFloat(), max(3f, (0.006f + g.p("size") * 0.025f) * g.u))
            color4("B", g.col("color"))
        },

        // ---- GenFxMeme ----
        ModType.PIXEL_CENSOR to Port("""
    float4 c0 = float4(content.eval(p));
    float bs = B.x;
    float bx = A.x + floor((x - A.x) / bs) * bs; float by = A.y + floor((y - A.y) / bs) * bs;
    if (x < A.x || y < A.y || bx >= A.z || by >= A.w || c0.a < 0.5 / 255.0) return half4(c0);
    return o4(blockAvg(bx, by, bs).rgb, c0.a);""") { g ->
            val pc = g.anchorAt(0.5f, 0.35f); val r = g.rad * (0.2f + g.p("size") * 0.8f)
            val bs = max(2, ((0.01f + g.p("block") * 0.05f) * g.u).toInt())
            val x0 = max(0, (pc.x - r).toInt() / bs * bs); val y0 = max(0, (pc.y - r * 0.6f).toInt() / bs * bs)
            val x1 = min(g.w, (pc.x + r).toInt()); val y1 = min(g.h, (pc.y + r * 0.6f).toInt())
            f4("A", x0.toFloat(), y0.toFloat(), x1.toFloat(), y1.toFloat())
            f4("B", bs.toFloat())
        },

        // ---- GenFxTransition ----
        ModType.PIXEL_RESOLVE to Port("""
    if (A.x <= 0.001) return half4(0);
    float bs = A.y;
    float4 c = blockAvg(floor(x / bs) * bs, floor(y / bs) * bs, bs);
    return o4(c.rgb, floor(a8(c) * clamp(A.x * 1.6, 0.0, 1.0) + 0.5) / 255.0);""") { g ->
            val f = g.rev.first
            val big = (0.02f + g.p("size") * 0.12f) * g.u
            f4("A", f, max(1, (big * (1f - f) * (1f - f) + 1f).toInt()).toFloat())
        },
    )
}
