package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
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

    private const val CMYK = """
bool cmykOn(float x, float y, float ca, float sa, float k) {
    float s = A.x; float off = A.y;
    float rx = x * ca + y * sa + off; float ry = -x * sa + y * ca;
    float gx = (floor(rx / s) + 0.5) * s; float gy = (floor(ry / s) + 0.5) * s;
    float4 v = smp(gx * ca - gy * sa - off * ca, gx * sa + gy * ca - off * sa);
    float kk = 1.0 - max(v.r, max(v.g, v.b));
    float ak = k < 0.5 ? (1.0 - v.r - kk) / (1.0 - kk + 1e-3) : k < 1.5 ? (1.0 - v.g - kk) / (1.0 - kk + 1e-3) : k < 2.5 ? (1.0 - v.b - kk) / (1.0 - kk + 1e-3) : kk;
    float dd = length(float2(rx - gx, ry - gy)) / s;
    if (A.z > 1.5) dd = (abs(rx - gx) + abs(ry - gy)) / s * 0.8;
    else if (A.z > 0.5) dd = max(abs(rx - gx), abs(ry - gy)) / s * 1.13;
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

    val PORTS: Map<EffectType, Port> = mapOf(
        // ---- GenFxStyle ----
        EffectType.CROSS_STITCH to Port("""
    float s = A.x;
    float ix = floor(x / s); float iy = floor(y / s);
    float4 cc = blockAvg(ix * s, iy * s, s);
    if (a8(cc) < 110.0) return half4(0);
    float lx = (x - ix * s + 0.5) / s; float ly = (y - iy * s + 0.5) / s;
    float d1 = abs(lx - ly); float d2 = abs(lx + ly - 1.0); float d = min(d1, d2);
    float kind = A.z; bool second = d1 >= d2;
    if (kind > 2.5) { d = length(float2(lx - 0.5, ly - 0.5)) * 0.5; second = false; }
    else if (kind > 1.5) { d = min(abs(lx - 0.5), abs(ly - 0.5)); second = abs(lx - 0.5) >= abs(ly - 0.5); }
    else if (kind > 0.5) { d = d2; second = false; }
    if (ghash(ix, iy, 9.0) < A.y && d < A.w) {
        float q = d / A.w;
        float k = 0.7 + 0.45 * (1.0 - q * q) - (second ? 0.08 : 0.0);
        return o4(cc.rgb * k, 1.0);
    }
    if ((lx < 0.12 || lx > 0.88) && (ly < 0.12 || ly > 0.88)) return o4(B.rgb * 0.65, B.a);
    return o4(B.rgb * (1.0 - 0.06 * ghash(x, y, 4.0)), B.a);""") { g ->
            f4("A", g.cellPx(0.008f, 0.05f, 4).toFloat(), if (g.sp == 0) 2f else g.rev.first * 1.05f, g.i("stitch").toFloat(), 0.17f * g.p("thread"))
            color4("B", g.col("fabric"))
        },
        EffectType.TOY_BRICKS to Port("""
    float s = A.x;
    float ix = floor(x / s); float iy = floor(y / s);
    float4 c0 = blockAvg(ix * s, iy * s, s);
    if (a8(c0) < 110.0) return half4(0);
    float3 cc = sat(c0.rgb, 1.0 + amt);
    float lx = (x - ix * s + 0.5) / s - 0.5; float ly = (y - iy * s + 0.5) / s - 0.5;
    float dd = A.y > 1.5 ? 9.0 : (A.y > 0.5 ? max(abs(lx), abs(ly)) * 1.1 : length(float2(lx, ly)));
    float k = 1.0;
    if (lx < -0.44 || ly < -0.44) k = 1.18;
    else if (lx > 0.44 || ly > 0.44) k = 0.72;
    else if (dd < 0.3) k = 1.0 + (-(lx + ly) * 0.5) * (dd > 0.25 ? 1.2 : 0.4);
    else if (dd < 0.34) k = lx + ly > 0.0 ? 0.75 : 1.1;
    return o4(cc * k, 1.0);""") { g ->
            f4("A", g.cellPx(0.015f, 0.08f, 6).toFloat(), g.i("studs").toFloat())
        },
        EffectType.KNIT to Port("""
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
    if (A.z > 0.5 && A.z < 1.5 && mod(ix, 3.0) > 1.5) shade *= 0.62;
    if (A.z > 1.5) shade = 0.45 + 0.65 * sin(PI * ly) * (0.8 + 0.2 * sin(T * (lx + (mod(iy, 2.0) < 0.5 ? 0.0 : 0.5))));
    return o4(cc * mix(1.0, shade, amt), c.a);""") { g ->
            val s = g.cellPx(0.01f, 0.05f, 5)
            f4("A", s.toFloat(), max(4, (s * 0.8f).roundToInt()).toFloat(), g.i("pattern").toFloat())
        },
        EffectType.POINTILLISM to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float s = A.x;
    float gx = x / s; float gy = y / s;
    float ix = floor(gx); float iy = floor(gy);
    float best = 9.0; float4 bc = float4(0.0); float2 bq = float2(0.0);
    for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++) {
        float ax = ix + float(k); float ay = iy + float(j);
        float px = ax + 0.2 + 0.6 * ghash(ax, ay, A.y); float py = ay + 0.2 + 0.6 * ghash(ax, ay, A.y + 50.0);
        float d = (gx - px) * (gx - px) + (gy - py) * (gy - py);
        if (d < best) { best = d; bc = smp(px * s, py * s); bq = float2(gx - px, gy - py); }
    }
    float od = best;
    if (A.z > 1.5) { float m = abs(bq.x) + abs(bq.y); od = m * m * 0.65; }
    else if (A.z > 0.5) { float m = max(abs(bq.x), abs(bq.y)); od = m * m * 1.25; }
    if (od < A.w && !none(bc)) return o4(sat(bc.rgb, 1.2 + amt), c.a);
    return o4(B.rgb, c.a);""") { g ->
            f4("A", g.cellPx(0.006f, 0.035f, 3).toFloat(), if (g.sp == 0) 0f else g.step(g.n).toFloat(), g.i("shape").toFloat(), 0.36f * g.p("fill") * g.p("fill"))
            color4("B", g.col("paper"))
        },
        EffectType.BRUSH_STROKES to Port("""
    float4 c0 = float4(content.eval(p));
    if (c0.a < 0.5 / 255.0) return half4(0);
    float nz = gnoise(x / A.y, y / A.y, A.z * 13.0);
    float th = nz * T * 1.5;
    if (A.w > 0.5) {
        float base = A.w < 1.5 ? B.x : atan(y + 0.5 - ctr.y, x + 0.5 - ctr.x) + (A.w < 2.5 ? PI / 2.0 : 0.0);
        th = base + (nz - 0.5) * 0.6;
    }
    float dx = cos(th) * A.x / 3.0; float dy = sin(th) * A.x / 3.0;
    float4 acc = float4(0.0);
    for (int k = -3; k <= 3; k++) acc += float4(content.eval(float2(x + 0.5 + dx * float(k), y + 0.5 + dy * float(k))));
    if (acc.a <= 0.0) return half4(c0);
    float grain = 0.9 + 0.2 * gnoise((x * cos(th) + y * sin(th)) / (A.x * 0.3 + 1.0), (-x * sin(th) + y * cos(th)) / 1.5, 5.0);
    return o4(acc.rgb / acc.a * grain, c0.a);""") { g ->
            f4("A", (0.005f + g.p("length") * 0.04f) * g.u, (0.05f + g.p("size") * 0.4f) * g.u, if (g.sp == 0) 0f else g.step(g.n).toFloat(), g.i("flow").toFloat())
            f4("B", Math.toRadians(g.p("angle").toDouble()).toFloat())
        },
        EffectType.CMYK_HALFTONE to Port("""
    float4 c0 = here(p);
    if (none(c0)) return half4(0);
    float3 o = float3(1.0);
    if (cmykOn(x, y, B.x, C.x, 0.0)) o *= float3(0.05, 0.68, 0.94);
    if (cmykOn(x, y, B.y, C.y, 1.0)) o *= float3(0.93, 0.05, 0.55);
    if (cmykOn(x, y, B.z, C.z, 2.0)) o *= float3(1.0, 0.94, 0.05);
    if (cmykOn(x, y, B.w, C.w, 3.0)) o *= float3(0.1);
    return o4(o, c0.a);""", CMYK) { g ->
            val s = g.cellPx(0.006f, 0.04f, 3).toFloat()
            f4("A", s, g.sp * g.t * s, g.i("shape").toFloat())
            val angs = floatArrayOf(15f, 75f, 0f, 45f).map { Math.toRadians((it + g.p("angle")).toDouble()) }
            f4("B", Math.cos(angs[0]).toFloat(), Math.cos(angs[1]).toFloat(), Math.cos(angs[2]).toFloat(), Math.cos(angs[3]).toFloat())
            f4("C", Math.sin(angs[0]).toFloat(), Math.sin(angs[1]).toFloat(), Math.sin(angs[2]).toFloat(), Math.sin(angs[3]).toFloat())
        },
        EffectType.STIPPLE to Port("""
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
    float3 ink = A.z > 0.5 ? sat(cs.rgb, 1.3) : B.rgb;
    return o4(on && d < s * A.w ? ink : C.rgb, c.a);""") { g ->
            f4("A", g.cellPx(0.004f, 0.025f, 3).toFloat(), if (g.sp == 0) 0f else g.step(g.n).toFloat(), b(g.p("own") > 0.5f), 0.32f * g.p("fill"))
            color4("B", g.col("ink")); color4("C", g.col("paper"))
        },
        EffectType.PIXEL_ART to Port("""
    float s = A.x; float lv = A.y - 1.0;
    float2 g0 = start(s);
    float ix = floor((x - g0.x) / s); float iy = floor((y - g0.y) / s);
    float4 cc = blockAvg(g0.x + ix * s, g0.y + iy * s, s);
    if (a8(cc) >= 128.0) {
        float3 vi = floor(cc.rgb * 255.0 + 0.5);
        float dt = A.w > 0.5 ? (mod(ix + iy, 2.0) < 0.5 ? 0.25 : -0.25) : 0.0;
        float3 q = floor(clamp(floor(vi / 255.0 * lv + dt + 0.5), 0.0, lv) * 255.0 / lv + 1e-3) / 255.0;
        if (C.x > 0.5 && (mod(x - g0.x, s) < C.x || mod(y - g0.y, s) < C.x)) q *= 0.55;
        return o4(q, 1.0);
    }
    if (A.z > 0.5 && (opf(ix - 1.0, iy, s) || opf(ix + 1.0, iy, s) || opf(ix, iy - 1.0, s) || opf(ix, iy + 1.0, s))) return o4(B.rgb, B.a);
    return half4(0);""", OPQ_FRAME) { g ->
            val s = g.cellPx(0.008f, 0.05f, 3)
            f4("A", s.toFloat(), g.i("levels").coerceAtLeast(2).toFloat(), b(g.p("outline") > 0.5f), b(g.p("dither") > 0.5f))
            f4("C", if (g.p("gaps") <= 0f) 0f else max(1, (g.p("gaps") * s * 0.3f).roundToInt()).toFloat())
            color4("B", g.col("outline"))
        },
        EffectType.POP_QUAD to Port("""
    float per = A.y; float row = per > 3.5 ? 1.0 : per;
    float bl = bnd.x; float bt = bnd.y; float hw = (bnd.z - bnd.x) / per; float hh = (bnd.w - bnd.y) / per;
    float qx = floor((x + 0.5 - bl) / hw); float qy = floor((y + 0.5 - bt) / hh);
    if (qx < 0.0 || qx > per - 1.0 || qy < 0.0 || qy > per - 1.0) return half4(0);
    float pk = mod(qx + qy * row + A.x, 4.0);
    float4 v = smp(bl + ((x + 0.5 - bl) - qx * hw) * per, bt + ((y + 0.5 - bt) - qy * hh) * per);
    if (a8(v) < 100.0) return o4(popPal(pk, 0.0), 1.0);
    float l = lum(v.rgb);
    if (l < amt) return o4(popPal(pk, 1.0), 1.0);
    if (l < amt + 0.3) return o4(popPal(pk, 2.0), 1.0);
    return o4(mix(popPal(pk, 2.0), float3(1.0), 0.6), 1.0);""", POP_PAL) { g ->
            f4("A", if (g.sp == 0) 0f else g.step(g.n * 4).toFloat(), g.i("layout").coerceIn(0, 2) + 2f)
        },
        EffectType.LOW_POLY to Port("""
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
    if (A.y > 0.0) {
        float side = min(min(lx, 1.0 - lx), min(ly, 1.0 - ly));
        float cut = abs(dg ? lx - ly : lx + ly - 1.0) * 0.7071;
        if (min(side, cut) < A.y) k *= 0.45;
    }
    return o4(v.rgb * k, c.a);""") { g ->
            f4("A", g.cellPx(0.015f, 0.1f, 6).toFloat(), g.p("edges") * 0.09f)
        },
        EffectType.RUBBER_STAMP to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float wear = gnoise(x / A.z, y / A.z, A.y * 7.0) * 0.6 + ghash(x, y, A.y) * 0.4;
    float rim = (a8(at(x - 2.0, y)) < 128.0 || a8(at(x + 2.0, y)) < 128.0 || a8(at(x, y - 2.0)) < 128.0 || a8(at(x, y + 2.0)) < 128.0) ? 1.0 : 0.0;
    float a = max(rim, sm(A.x + 0.04, A.x - 0.04, lum(c.rgb))) * sm(amt * 0.75 + 0.2, amt * 0.75 + 0.1, wear);
    if (a <= 0.02) return half4(0);
    return o4(B.rgb, floor(a8(c) * a) / 255.0);""") { g ->
            f4("A", g.p("threshold"), if (g.sp == 0) 0f else g.step(g.n).toFloat(), g.u / 60f * g.p("grain"))
            color4("B", g.col("ink"))
        },
        EffectType.BLUEPRINT to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    bool vx = abs(fract(x / A.x) - 0.5) > 0.47; bool vy = abs(fract(y / A.x) - 0.5) > 0.47;
    float grid = (vx || vy) ? 0.15 : 0.0;
    if (A.y > 0.5 && ((vx && mod(floor(x / A.x + 0.5), A.y) < 0.5) || (vy && mod(floor(y / A.x + 0.5), A.y) < 0.5))) grid = 0.45;
    float v = clamp(sobel(x, y) * 2.5 * amt + grid + (1.0 - lum(c.rgb)) * 0.08, 0.0, 1.0);
    return o4(mix(B.rgb, C.rgb, v), c.a);""") { g ->
            f4("A", (0.02f + g.p("grid") * 0.1f) * g.u, g.i("major").toFloat())
            color4("B", g.col("paper")); color4("C", g.col("line"))
        },
        EffectType.CHALK to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float grain = 0.55 + 0.45 * gnoise((x * C.x + y * C.y) / (A.x * 2.0), (y * C.x - x * C.y) / (A.x * 6.0), 3.0 + C.z * 13.0) * ghash(x, y, 1.0 + C.z * 13.0);
    float v = clamp((lum(c.rgb) * 0.7 + sobel(x, y) * 1.5) * grain * amt * 1.3, 0.0, 1.0);
    float3 chalk = sat(mix(c.rgb, float3(1.0), 0.55), A.y);
    return o4(mix(B.rgb, chalk, v), c.a);""") { g ->
            f4("A", g.u / 300f, g.p("color"))
            color4("B", g.col("board"))
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("C", Math.cos(a).toFloat(), Math.sin(a).toFloat(), if (g.sp == 0) 0f else g.step(g.n).toFloat())
        },
        EffectType.CONTOUR_LINES to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float l = blurLum(x, y, A.z, 0.0);
    float ln = sm(1.0 - A.y, 1.0 - A.y * 0.5, abs(fract(l * A.x - A.w) - 0.5) * 2.0);
    float3 pp = mix(sat(c.rgb, 0.35), float3(1.0), 0.7);
    float3 ik = sat(c.rgb * 0.55, 1.3);
    if (B.x > 1.5) pp = hsv2rgb(0.62 * (1.0 - (floor(l * A.x - A.w) + A.w) / A.x), 0.55, 0.95);
    else if (B.x > 0.5) { pp = C.rgb; ik = ic.rgb; }
    return o4(mix(pp, ik, ln), c.a);""", "uniform float4 ic;\n") { g ->
            f4("A", g.i("levels").toFloat(), 0.08f + g.p("width") * 0.3f, max(1, (g.u / 250f).roundToInt()).toFloat(), g.sp * g.t)
            f4("B", g.i("look").toFloat())
            color4("C", g.col("paper")); color4("ic", g.col("ink"))
        },
        EffectType.INK_WASH to Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float l = blurLum(x, y, A.x, 0.0);
    float wash = pow(clamp(1.0 - l, 0.0, 1.0), 1.4) * (0.85 + 0.3 * (pfbm(x * 6.0 / u, y * 6.0 / u, 0.0) - 0.5)) * amt * 1.2;
    if (A.z > 0.5) wash = floor(clamp(wash, 0.0, 1.0) * A.z + 0.5) / A.z;
    return o4(mix(C.rgb, B.rgb, clamp(wash + sobel(x, y) * A.y, 0.0, 1.0)), c.a);""") { g ->
            f4("A", max(1, (g.p("bleed") * 0.01f * g.u).roundToInt()).toFloat(), g.p("lines"), g.i("washes").toFloat())
            color4("B", g.col("ink")); color4("C", g.col("paper"))
        },

        // ---- GenFx5 ----
        EffectType.POCKET_LCD to Port("""
    float s = A.x;
    float4 v = blockAvg(floor(x / s) * s, floor(y / s) * s, s);
    if (a8(v) < 60.0) return half4(0);
    float l = clamp((lum(v.rgb) - 0.5) * A.w + 0.5, 0.0, 1.0);
    float n = floor(l * 3.999);
    float3 o = n < 0.5 ? p0.rgb : n < 1.5 ? p1.rgb : n < 2.5 ? p2.rgb : p3.rgb;
    if (A.y > 0.5 && (mod(x, s) < A.z || mod(y, s) < A.z)) o = mix(o, p0.rgb, 0.25);
    return o4(o, 1.0);""", "uniform float4 p0;\nuniform float4 p1;\nuniform float4 p2;\nuniform float4 p3;\n") { g ->
            lcdPalette(g.i("screen")).forEachIndexed { k, v -> color4("p$k", v) }
            val s = (2f + g.p("size") * 0.03f * g.u).toInt().coerceAtLeast(2)
            f4("A", s.toFloat(), b(g.i("grid") == 1), max(1, s / 6).toFloat(), 0.6f + g.amt * 0.8f)
        },
        EffectType.TELETEXT to Port("""
    float s = A.x; float i = floor(x / s); float j = floor(y / s);
    float4 v = blockAvg(i * s, j * s, s);
    if (a8(v) < 100.0) return half4(0);
    float3 c8 = floor(v.rgb * 255.0 + 0.5);
    float3 o = float3(c8.r > B.x ? 1.0 : 0.0, c8.g > B.x ? 1.0 : 0.0, c8.b > B.x ? 1.0 : 0.0);
    if (A.w > 0.5) o = lum(v.rgb) * 255.0 > B.x ? ink.rgb : paper.rgb;
    if (A.y >= 0.0 && ghash(j * A.z + i, A.y, 0.0) < 0.08) o = float3(1.0) - o;
    if (B.y > 0.5 && (mod(x, s) < B.z || mod(y, s) < B.z)) o = A.w > 0.5 ? paper.rgb : float3(0.0);
    return o4(o, 1.0);""", "uniform float4 ink;\nuniform float4 paper;\n") { g ->
            val s = (3f + g.p("size") * 0.05f * g.u).toInt().coerceAtLeast(3)
            f4("A", s.toFloat(), if (g.sp == 0) -1f else g.step(g.n * 2).toFloat(), ceil(g.w / s.toFloat()).coerceAtLeast(1f), b(g.i("look") == 1))
            f4("B", g.i("level").toFloat(), b(g.i("apart") == 1), max(1, s / 5).toFloat())
            color4("ink", g.col("ink")); color4("paper", g.col("paper"))
        },
        EffectType.DOT_MATRIX to Port("""
    float s = A.x; float2 g = C.zw; if (C.y > 0.5 && mod(floor(y / g.y), 2.0) > 0.5) x = min(wh.x - 1.0, x + floor(g.x / 2.0));
    float4 v = blockAvg2(floor(x / g.x) * g.x, floor(y / g.y) * g.y, g.x, g.y);
    if (a8(v) < 60.0) return half4(0);
    float lx = (mod(x, g.x) + 0.5 - g.x * 0.5) / s; float ly = (mod(y, g.y) + 0.5 - g.y * 0.5) / s;
    float rr = (0.08 + 0.42 * sqrt(lum(v.rgb))) * C.x;
    float e = sm(0.06, -0.06, cellSdOf(A.w, lx, ly, rr));
    float4 dt = A.y > 0.5 ? B : float4(sat(v.rgb, 1.25), 1.0);
    if (A.z > 0.5) return o4(mix(board.rgb, dt.rgb, e), mix(board.a, dt.a, e));
    return o4(dt.rgb, floor(dt.a * 255.0 * clamp(e, 0.0, 1.0) + 0.5) / 255.0);""", CellShapes.AGSL_OF + "uniform float4 board;\n") { g ->
            ShapeField.setShape(this, com.subspace.stickerlab.data.ParamPick.of(g.p("shape")))
            val s = (3f + g.p("size") * 0.04f * g.u).toInt().coerceAtLeast(3)
            f4("A", s.toFloat(), b(g.i("look") == 1), b(g.i("dark") == 1), g.i("shape").toFloat())
            f4("C", g.p("dot"), b(g.i("stagger") == 1), (s * g.p("gridX")).toInt().coerceAtLeast(3).toFloat(), (s * g.p("gridY")).toInt().coerceAtLeast(3).toFloat())
            color4("B", g.col("color")); color4("board", g.col("board"))
        },
        EffectType.SPIN_BLUR to Port("""
    float dx = x + 0.5 - ctr.x; float dy = y + 0.5 - ctr.y;
    float4 acc = float4(0.0);
    for (int k = 0; k < 10; k++) {
        float a = radians(A.x * (float(k) / 9.0 - A.z)); float ca = cos(a); float sa = sin(a);
        acc += float4(content.eval(ctr + float2(dx * ca - dy * sa, dx * sa + dy * ca)));
    }
    if (A.y > 0.0) acc = mix(float4(content.eval(p)) * 10.0, acc, sm(A.y * 0.6, A.y * 1.4, length(float2(dx, dy))));
    if (acc.a * 255.0 < 1.0) return half4(0);
    return o4(acc.rgb / acc.a, floor(acc.a * 255.0 / 10.0) / 255.0);""") { g ->
            f4("A", g.amt * (if (g.sp == 0) 1f else g.pulse()), g.p("inner") * g.rad, when (g.i("side")) { 1 -> 1f; 2 -> 0f; else -> 0.5f })
        },
        EffectType.SIGNAL_LOSS to Port("""
    float4 bd = float4(-1.0); float v = A.z > 0.5 ? x : y;
    for (int k = 0; k < 8; k++) {
        if (float(k) >= A.x) break;
        float4 bk = bands[k];
        if (v >= bk.x && v < bk.x + bk.y) { bd = bk; break; }
    }
    if (bd.y < 0.0) return content.eval(p);
    float4 s = A.z > 0.5 ? at(x, tr(y - bd.z)) : at(tr(x - bd.z), y);
    if (none(s)) return half4(0);
    if (bd.w > 0.5) { float gg = ghash(x, y, A.y); return o4(A.w > 0.5 ? float3(gg, ghash(x, y, A.y + 101.0), ghash(x, y, A.y + 202.0)) : float3(gg), s.a); }
    return o4(s.rgb, s.a);""", "uniform float4 bands[8];\n") { g ->
            val st = g.step(g.n); val nb = min(8, 2 + (g.amt * 6).toInt())
            val arr = FloatArray(32); val up = g.i("dir") == 1; val look = g.i("static")
            for (k in 0 until nb) {
                arr[k * 4] = if (up) g.bounds.left + g.hash(st, k, 1) * g.bounds.width() else g.bounds.top + g.hash(st, k, 1) * g.bounds.height()
                arr[k * 4 + 1] = (0.01f + 0.06f * g.hash(st, k, 2)) * g.u * g.p("thick")
                arr[k * 4 + 2] = (g.hash(st, k, 3) - 0.5f) * 0.12f * g.u * g.amt
                arr[k * 4 + 3] = b(look != 2 && g.hash(st, k, 4) < 0.5f)
            }
            setFloatUniform("bands", arr)
            f4("A", nb.toFloat(), st.toFloat(), b(up), b(look == 1))
        },

        // ---- GenFxColor ----
        EffectType.ANAGLYPH to Port("""
    float4 ca = smp(x + 0.5 + A.x, y + 0.5 + A.y); float4 cb = smp(x + 0.5 - A.x, y + 0.5 - A.y);
    float al = max(a8(ca), a8(cb));
    if (al < 0.5) return half4(0);
    float la = a8(ca) > 0.5 ? lum(ca.rgb) : 1.0; float lb = a8(cb) > 0.5 ? lum(cb.rgb) : 1.0;
    float3 o = A.z > 1.5 ? float3(la, la, lb) : (A.z > 0.5 ? float3(lb, la, lb) : float3(la, lb, lb));
    return o4(o, al / 255.0);""") { g ->
            val d = g.amt * 0.02f * g.u * (if (g.sp == 0) 1f else 0.6f + 0.4f * sin(TAU * g.sp * g.t))
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("A", d * Math.cos(a).toFloat(), d * Math.sin(a).toFloat(), g.i("glasses").toFloat())
        },

        // ---- GenFxLight ----
        EffectType.HALFTONE_SHADOW to Port("""
    if (a8(at(tr(x - A.x), tr(y - A.y))) < 128.0) return half4(0);
    float rx = C.z > 0.5 ? (x + y) * 0.7071 / A.z : (x * C.x + y * C.y) / A.z;
    float ry = C.z > 0.5 ? (x - y) * 0.7071 / A.z : (x * C.y - y * C.x) / A.z;
    float2 q = abs(float2(fract(rx) - 0.5, fract(ry) - 0.5));
    float fl = A.w; float sh = C.w;
    bool ink = sh < 0.5 ? length(q) < fl
        : sh < 1.5 ? max(q.x, q.y) < fl * 0.886
        : sh < 2.5 ? q.x < fl * 0.7
        : sh < 3.5 ? q.x + q.y < fl * 1.25
        : (q.x < fl * 0.35 && q.y < fl * 1.2) || (q.y < fl * 0.35 && q.x < fl * 1.2);
    if (ink) return o4(B.rgb, B.a);
    return half4(0);""") { g ->
            val d = g.p("distance") * 0.06f * g.u * (if (g.sp == 0) 1f else 0.8f + 0.2f * sin(TAU * g.sp * g.t))
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("A", d * kotlin.math.cos(a).toFloat(), d * sin(a).toFloat(), max(3f, (0.006f + g.p("size") * 0.025f) * g.u), g.p("fill"))
            color4("B", g.col("color"))
            val ga = Math.toRadians(g.p("grid").toDouble())
            f4("C", kotlin.math.cos(ga).toFloat(), sin(ga).toFloat(), if (g.p("grid") == 45f) 1f else 0f, g.i("shape").toFloat())
        },

        // ---- GenFxMeme ----
        EffectType.PIXEL_CENSOR to Port("""
    float4 c0 = float4(content.eval(p));
    float bs = B.x;
    float bx = A.x + floor((x - A.x) / bs) * bs; float by = A.y + floor((y - A.y) / bs) * bs;
    if (x < A.x || y < A.y || bx >= A.z || by >= A.w || c0.a < 0.5 / 255.0) return half4(c0);
    if (B.y > 0.5) {
        float ox = (bx + bs * 0.5 - C.x) / C.z; float oy = (by + bs * 0.5 - C.y) / C.w;
        if (ox * ox + oy * oy > 1.0) return half4(c0);
    }
    return o4(blockAvg(bx, by, bs).rgb, c0.a);""") { g ->
            val pc = g.anchorAt(0.5f, 0.35f); val r = g.rad * (0.2f + g.p("size") * 0.8f)
            val bs = max(2, ((0.01f + g.p("block") * 0.05f) * g.u).toInt())
            val rh = r * g.p("tall")
            val x0 = max(0, (pc.x - r).toInt() / bs * bs); val y0 = max(0, (pc.y - rh).toInt() / bs * bs)
            val x1 = min(g.w, (pc.x + r).toInt()); val y1 = min(g.h, (pc.y + rh).toInt())
            f4("A", x0.toFloat(), y0.toFloat(), x1.toFloat(), y1.toFloat())
            f4("B", bs.toFloat(), if (g.i("shape") == 1) 1f else 0f)
            f4("C", pc.x, pc.y, r, rh)
        },

        // ---- GenFxTransition ----
        EffectType.PIXEL_RESOLVE to Port("""
    if (A.x <= 0.001) return half4(0);
    float bs = A.y;
    if (A.z > 0.5) {
        float2 l = abs(fract((float2(x, y) + 0.5) / bs) - 0.5);
        if (A.z < 1.5 ? dot(l, l) > 0.25 : l.x + l.y > 0.501) return half4(0);
    }
    float4 c = blockAvg(floor(x / bs) * bs, floor(y / bs) * bs, bs);
    return o4(c.rgb, floor(a8(c) * clamp(A.x * 1.6, 0.0, 1.0) + 0.5) / 255.0);""") { g ->
            val f = g.rev.first
            val big = (0.02f + g.p("size") * 0.12f) * g.u
            val steps = g.i("steps"); val fs = if (steps <= 0) f else kotlin.math.floor(f * steps) / steps
            f4("A", f, max(1, (big * (1f - fs) * (1f - fs) + 1f).toInt()).toFloat(), g.i("shape").toFloat())
        },
    )
}
