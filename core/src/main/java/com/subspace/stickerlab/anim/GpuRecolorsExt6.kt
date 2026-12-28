package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Ports of `ext/Filter3Fx.kt`: the recolors for [GpuRecolors] ([RECOLORS]), the interlace and pull-down
 * warps for [GpuWarps] ([WARPS]) and the CRT warm-up mask ([MASKS]). Per-frame values are computed here
 * from [Gx] exactly as the CPU kernels compute them.
 */
object GpuRecolorsExt6 {
    private const val F3 = """
float f3c(float v, float k) { float c = clamp(v, 0.0, 1.0); return v + (c * c * (3.0 - 2.0 * c) - c) * k; }
float3 f3c3(float3 v, float k) { return float3(f3c(v.r, k), f3c(v.g, k), f3c(v.b, k)); }
float4 fin(float4 c, float3 o, float k) { return float4(c.rgb + (o - c.rgb) * k, c.a); }
float f3d2(float x, float y) { float dx = (x + 0.5 - ctr.x) / rad; float dy = (y + 0.5 - ctr.y) / rad; return dx * dx + dy * dy; }
float bayer4(float x, float y) {
    float bx = mod(x, 4.0); float by = mod(y, 4.0);
    return (4.0 * mod(2.0 * mod(bx, 2.0) + 3.0 * mod(by, 2.0), 4.0) + mod(2.0 * mod(floor(bx / 2.0), 2.0) + 3.0 * mod(floor(by / 2.0), 2.0), 4.0) + 0.5) / 16.0;
}
float f3dot(float x, float y, float ox, float oy, float ca, float sa, float cell, float ink) {
    if (ink <= 0.002) return 0.0;
    float px = x + ox; float py = y + oy;
    float u0 = (px * ca + py * sa) / cell; float v0 = (-px * sa + py * ca) / cell;
    float fx = fract(u0) - 0.5; float fy = fract(v0) - 0.5;
    float d = length(float2(fx, fy));
    float rr = sqrt(min(ink, 1.0)) * 0.72; float aa = 0.8 / cell;
    float k = clamp((d - (rr - aa)) / (2.0 * aa), 0.0, 1.0);
    return 1.0 - k * k * (3.0 - 2.0 * k);
}
"""

    private fun rc(body: String, uniforms: String = "", set: RuntimeShader.(Gx) -> Unit = {}) = Port(body, GpuRecolorsMore.HELP + F3 + uniforms, set)

    private val CGA_CMW = intArrayOf(0x000000, 0xFF55FF, 0x55FFFF, 0xFFFFFF)
    private val CGA_RGY = intArrayOf(0x000000, 0xFF5555, 0x55FF55, 0xFFFF55)
    private val CGA_CMW_LOW = intArrayOf(0x000000, 0xAA00AA, 0x00AAAA, 0xAAAAAA)
    private val CGA_RGY_LOW = intArrayOf(0x000000, 0xAA0000, 0x00AA00, 0xAA5500)
    private val CGA_RCW = intArrayOf(0x000000, 0xFF5555, 0x55FFFF, 0xFFFFFF)
    private val EGA = intArrayOf(
        0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xAA5500, 0xAAAAAA,
        0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF,
    )

    private fun rf(c: Int) = ((c shr 16) and 0xFF) / 255f
    private fun gf(c: Int) = ((c shr 8) and 0xFF) / 255f
    private fun bf(c: Int) = (c and 0xFF) / 255f
    private fun lumOf(c: Int) = 0.299f * rf(c) + 0.587f * gf(c) + 0.114f * bf(c)

    val RECOLORS: Map<EffectType, Port> = mapOf(
        EffectType.CGA_CYMA to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float l = lum(c.rgb) + (bayer4(floor(x / A.z), floor(y / A.z)) - 0.5) * A.x + A.y;
    float3 o = cga2.rgb;
    if (l < 0.2) o = cga0.rgb;
    else if (l > 0.8 && hs.y < 0.45) o = cga3.rgb;
    else if (hs.y < 0.22) o = l < 0.55 ? cga1.rgb : cga2.rgb;
    else if (hs.x > 0.11 && hs.x < 0.2) o = l > 0.5 ? cga3.rgb : cga1.rgb;
    else if (hs.x <= 0.11 || hs.x > 0.72) o = cga1.rgb;

    return fin(c, o, amt);""", "uniform float4 cga0;\nuniform float4 cga1;\nuniform float4 cga2;\nuniform float4 cga3;\n") { g ->
            val pal = when (g.i("pal")) { 1 -> CGA_RGY; 2 -> CGA_CMW_LOW; 3 -> CGA_RGY_LOW; 4 -> CGA_RCW; else -> CGA_CMW }
            color4("cga0", 0xFF000000.toInt() or pal[0]); color4("cga1", 0xFF000000.toInt() or pal[1])
            color4("cga2", 0xFF000000.toInt() or pal[2]); color4("cga3", 0xFF000000.toInt() or pal[3])
            f4("A", g.p("dither") * 0.45f, g.p("bright") * 0.2f, (1 + (g.p("size") * 0.02f * g.u).toInt()).toFloat())
        },
        EffectType.EGA_SIXTEEN to rc("""
    float d = (bayer4(floor(x / A.y), floor(y / A.y)) - 0.5) * A.x + B.x;
    float3 v = c.rgb + d;
    float best = 1e9; float3 bc = float3(0.0);
    for (int i = 0; i < 16; i++) {
        float3 p = pal[i].rgb - v;
        float dd = 2.0 * p.x * p.x + 4.0 * p.y * p.y + 3.0 * p.z * p.z;
        if (dd < best && float(i) >= A.z && float(i) < A.w) { best = dd; bc = pal[i].rgb; }
    }
    return fin(c, bc, amt);""", "uniform float4 pal[16];\n") { g ->
            setFloatUniform("pal", FloatArray(64) { i -> val c = EGA[i / 4]; when (i % 4) { 0 -> rf(c); 1 -> gf(c); 2 -> bf(c); else -> 1f } })
            f4("A", g.p("dither") * 0.3f, max(1, ((0.001f + g.p("size") * 0.008f) * g.u).toInt()).toFloat(), if (g.i("pal") == 2) 8f else 0f, if (g.i("pal") == 1) 8f else 16f)
            f4("B", g.p("bright") * 0.35f)
        },
        EffectType.AMBER_MONITOR to rc("""
    float v = f3c(lum(c.rgb), 0.35);
    float line = 1.0 - A.x * (0.5 - 0.5 * cos(T * ((B.x > 0.5 ? x : y) + 0.5) / A.y));
    float hi = v * v * v * A.z;
    float m = line * A.w;
    return fin(c, float3((0.03 + v * phos.r) * m + hi, (0.012 + v * phos.g) * m + hi * 0.8, v * phos.b * m + hi * 0.45) + backC.rgb * max(0.0, 1.0 - v), amt);""", "uniform float4 phos;\nuniform float4 backC;\n") { g ->
            color4("phos", g.col("phos"))
            color4("backC", g.col("back")); f4("B", b(g.i("lines") == 1))
            f4("A", g.p("scan") * 0.45f, max(2f, g.u * 0.006f * g.p("pitch")), g.p("glow") * 0.45f, if (g.sp == 0) 1f else 1f - 0.07f * g.pulse(g.n * 3))
        },
        EffectType.GREEN_PHOSPHOR to rc("""
    float v = f3c(lum(c.rgb), 0.3);
    float qx = (x + 0.5 - bnd.x) / max(bnd.z - bnd.x, 1.0); float qy = (y + 0.5 - A.x) / A.y;
    float q = B.y < 0.5 ? qy : (B.y < 1.5 ? 1.0 - qy : (B.y < 2.5 ? qx : 1.0 - qx));
    float boost = B.x > 0.5 ? 0.15 : exp(-fract(A.z - q) / A.w) * 0.45;
    float base = v * (0.8 + boost) * (1.0 - B.z * (0.5 - 0.5 * cos(T * ((B.y > 1.5 ? x : y) + 0.5) / B.w)));
    return fin(c, float3(phos.r * base + boost * v * 0.1, 0.02 + phos.g * base + boost * v * 0.25, phos.b * base + boost * v * 0.1), amt);""", "uniform float4 phos;\n") { g ->
            color4("phos", g.col("phos"))
            f4("A", g.bounds.top, max(1f, g.bounds.height()), g.fr(g.sp * g.t), 0.04f + g.p("trail") * 0.45f)
            f4("B", b(g.sp == 0), g.i("dir").toFloat(), g.p("scan") * 0.6f, max(2f, g.u * 0.008f))
        },
        EffectType.PROJECTOR_HOTSPOT to rc("""
    float dx = x + 0.5 - ctr.x; float dy = y + 0.5 - ctr.y;
    float fall = exp(-(A.z > 0.5 ? max(dx * dx, dy * dy) : dx * dx + dy * dy) * A.x); float e = 1.0 - fall;
    float gain = (A.w + 0.75 * fall) * (1.0 + A.y);
    return fin(c, ((0.06 + c.rgb * 0.9) * gain + float3(e * 0.04, e * 0.01, -e * 0.05)) * lampC.rgb, amt);""", "uniform float4 lampC;\n") { g ->
            val r0 = max(1f, g.rad * (0.5f + g.p("size") * 1.3f))
            f4("A", 1f / (r0 * r0), if (g.sp == 0) 0f else (g.hash(g.step(g.n * 8), 5) - 0.5f) * g.p("flicker") * 0.25f, b(g.i("shape") == 1), g.p("edge"))
            color4("lampC", g.col("lamp"))
        },
        EffectType.OVERHEAD_SHEET to rc("""
    float l = lum(c.rgb);
    float3 q = l + (c.rgb - l) * 1.35;
    float s = (gnoise((x * B.x + y * B.y) / (A.z * 3.0), (y * B.x - x * B.y) / A.z, 3.0) - 0.5) * A.y;
    return fin(c, (1.0 - (1.0 - q) * A.x + float3(s, s, s * 0.8 + 0.03)) * lampC.rgb, amt);""", "uniform float4 lampC;\n") { g ->
            val a = Math.toRadians(g.p("angle").toDouble()).toFloat()
            f4("B", cos(a), sin(a)); color4("lampC", g.col("light"))
            f4("A", 0.45f + g.p("ink") * 0.5f, g.p("smudge") * 0.2f, max(2f, g.u * 0.12f))
        },
        EffectType.PASTEL_STORYBOOK to rc("""
    float3 hs = rgb2hsv(c.rgb); float l = lum(c.rgb);
    float fl = 0.6 + (l - 0.5) * (1.0 - A.x * 0.6) + A.z;
    float w1 = exp(-hueDist(hs.x, pc1.w) * 18.0); float w2 = exp(-hueDist(hs.x, pc2.w) * 18.0); float w3 = exp(-hueDist(hs.x, pc3.w) * 18.0);
    float3 tc = (pc1.rgb * (fl / B.x) * w1 + pc2.rgb * (fl / B.y) * w2 + pc3.rgb * (fl / B.z) * w3) / (w1 + w2 + w3);
    float sc = min(1.0, hs.y * 1.5) * A.y;
    return fin(c, fl + (tc - fl) * sc, amt);""", "uniform float4 pc1;\nuniform float4 pc2;\nuniform float4 pc3;\n") { g ->
            val hs = FloatArray(3); val ks = arrayOf("c1", "c2", "c3"); val pl = FloatArray(3)
            for (j in 0 until 3) {
                val c = g.col(ks[j])
                setFloatUniform("pc${j + 1}", rf(c), gf(c), bf(c), g.hsv(c, hs)[0])
                pl[j] = max(0.05f, lumOf(c))
            }
            f4("A", g.p("flat"), g.p("sat"), g.p("bright") * 0.25f)
            f4("B", pl[0], pl[1], pl[2])
        },
        EffectType.TEAL_ORANGE_BLOCK to rc("""
    float3 hs = rgb2hsv(c.rgb); float l = lum(c.rgb);
    float sh = (1.0 - sm(0.0, 0.6, l)) * A.w; float hi = sm(0.4, 1.0, l) * A.w;
    float skin = (1.0 - sm(0.03, 0.1, hueDist(hs.x, 0.07))) * hs.y * C.y;
    float3 o = f3c3(c.rgb, B.w) + A.xyz * sh + B.xyz * hi + float3(0.08, 0.02, -0.06) * skin;
    float l2 = lum(o);
    return fin(c, l2 + (o - l2) * C.x, amt);""") { g ->
            val tc = g.col("teal"); val oc = g.col("orange")
            f4("C", g.p("sat"), g.p("skin"))
            f4("A", rf(tc) - 0.5f, gf(tc) - 0.5f, bf(tc) - 0.5f, g.p("split") * 0.5f)
            f4("B", rf(oc) - 0.5f, gf(oc) - 0.5f, bf(oc) - 0.5f, g.p("contrast") * 0.6f)
        },
        EffectType.BLEACH_NOIR to rc("""
    float l = lum(c.rgb); float v = f3c(sm(A.x, A.y, l), 0.8) + (ghash(x, y, 1.0) - 0.5) * B.x;
    float vv = 1.0 - B.y * sm(0.15, 1.1, f3d2(x, y));
    float3 o = v + (c.rgb - l) * A.z;
    return fin(c, float3(o.r * B.z, o.g, o.b * B.w) * vv, amt);""") { g ->
            f4("B", g.p("grain") * 0.25f, g.p("vig") * 0.85f, 0.98f + 0.12f * g.p("temp"), 1.02f - 0.12f * g.p("temp"))
            f4("A", g.p("crush") * 0.3f, 1f - g.p("crush") * 0.12f, g.p("hint"))
        },
        EffectType.FADED_POSTCARD to rc("""
    float dx = (x + 0.5 - ctr.x) / rad; float dy = (y + 0.5 - ctr.y) / rad;
    float fe = A.x * (0.65 + A.z * sm(0.1, 1.5, dx * dx + dy * dy));
    float3 o = c.rgb * (1.0 - B.xyz * fe) + C.xyz * fe;
    float l = lum(o);
    o = l + (o - l) * (1.0 - 0.4 * fe);
    float hw = sm(0.5, 1.0, l) * A.y;
    return fin(c, o + (paper.rgb - o) * hw, amt);""", "uniform float4 paper;\n") { g ->
            color4("paper", g.col("paper"))
            f4("A", g.p("fade"), g.p("warm") * 0.6f, g.p("edges"))
            val q = F3_FADES[g.i("cast").coerceIn(0, 2)]
            f4("B", q[0], q[1], q[2]); f4("C", q[3], q[4], q[5])
        },
        EffectType.VINTAGE_MAGAZINE to rc("""
    float px = x + 0.5; float py = y + 0.5;
    float3 ink = 1.0 - c.rgb;
    float kk = min(ink.x, min(ink.y, ink.z)) * 0.85;
    if (B.y > 1.5) {
        kk = 1.0 - max(c.r, max(c.g, c.b));
        float red = clamp(c.r - (c.g + c.b) * 0.5, 0.0, 1.0);
        ink = float3(kk, kk + red, kk + red);
    } else if (B.y > 0.5) { kk = 1.0 - lum(c.rgb); ink = float3(kk); }
    float4 yq = B.y > 1.5 ? float4(0.0, A.y * 0.7, scrC.y, scrS.y) : float4(-A.y * 0.6, -A.y * 0.5, scrC.z, scrS.z);
    float dC = f3dot(px, py, A.y, 0.0, scrC.x, scrS.x, A.x, ink.x - kk);
    float dM = f3dot(px, py, 0.0, A.y * 0.7, scrC.y, scrS.y, A.x, ink.y - kk);
    float dY = f3dot(px, py, yq.x, yq.y, yq.z, yq.w, A.x, ink.z - kk);
    float dK = 1.0 - f3dot(px, py, 0.0, 0.0, scrC.w, scrS.w, A.x, kk) * 0.9;
    return fin(c, float3(A.z * (1.0 - dC * 0.9), A.w * (1.0 - dM * 0.9), B.x * (1.0 - dY * 0.9)) * dK * papC.rgb, amt);""", "uniform float4 scrC;\nuniform float4 scrS;\nuniform float4 papC;\n") { g ->
            val yl = g.p("yellow")
            f4("A", max(2f, g.u * (0.004f + g.p("size") * 0.014f)), g.p("mis") * g.u * 0.006f, 1f - yl * 0.06f, 1f - yl * 0.11f)
            f4("B", 1f - yl * 0.26f, g.i("inks").toFloat())
            val an = FloatArray(4) { Math.toRadians(((when (it) { 0 -> 15f; 1 -> 75f; 2 -> 0f; else -> 45f }) + g.p("angle")).toDouble()).toFloat() }
            f4("scrC", cos(an[0]), cos(an[1]), cos(an[2]), cos(an[3])); f4("scrS", sin(an[0]), sin(an[1]), sin(an[2]), sin(an[3]))
            color4("papC", g.col("paper"))
        },
        EffectType.GRITTY_STREET to rc("""
    float l = lum(c.rgb);
    float3 o = f3c3(l + (c.rgb - l) * 0.55, 0.85);
    float sh = (1.0 - l) * (1.0 - l) * A.x; float hi = sm(0.6, 1.0, l) * A.x;
    float gr = (ghash(floor(x / A.z), floor(y / A.z), 11.0 + A.w * 7.0) - 0.5) * A.y * (0.6 + 0.4 * (1.0 - l));
    o += B.xyz * sh + C.xyz * hi + gr;
    o *= 1.0 - B.w * sm(0.15, 1.1, f3d2(x, y));
    return fin(c, o, amt);""") { g ->
            val q = F3_GRIT[g.i("cast").coerceIn(0, 3)]
            f4("B", q[0], q[1], q[2], g.p("vig") * 0.85f); f4("C", q[3], q[4], q[5])
            f4("A", g.p("tint"), g.p("grit") * 0.14f, max(1f, g.u * 0.0018f * g.p("coarse")), (if (g.sp == 0) 0 else g.step(g.n * 4)).toFloat())
        },
        EffectType.DREAMSCAPE_PASTEL to rc("""
    float wv = 0.5 + 0.5 * sin(T * ((x + 0.5 - ctr.x) / rad * A.z + (y + 0.5 - ctr.y) / rad * A.w - A.y));
    float mk = A.x * (0.25 + 0.2 * wv);
    float l = lum(c.rgb);
    float3 o = l + (c.rgb - l) * 0.7;
    o += (1.0 - o) * mk;
    float sw = (1.0 - l) * (1.0 - l) * 0.6; float hw = sm(0.45, 1.0, l) * 0.3;
    o += (shC.rgb - o) * sw + (hiC.rgb - o) * hw;
    return fin(c, o, amt);""", "uniform float4 shC;\nuniform float4 hiC;\n") { g ->
            color4("shC", g.col("shadow")); color4("hiC", g.col("high"))
            val a = Math.toRadians(g.p("angle").toDouble()).toFloat(); val wf = g.p("waves")
            f4("A", g.p("milk"), g.sp * g.t, (0.35f * cos(a) - 0.25f * sin(a)) * wf, (0.35f * sin(a) + 0.25f * cos(a)) * wf)
        },
        EffectType.ANIME_SKY_GRADE to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float bw = 1.0 - sm(0.06, 0.17, hueDist(hs.x, 0.6));
    float h2 = hs.x + (A.z - hs.x) * bw * 0.5;
    float s2 = clamp(hs.y * B.x + bw * A.x * 0.9 * hs.y * (1.0 - hs.y), 0.0, 1.0);
    float3 o = hsv2rgb(h2, s2, hs.z * (1.0 + 0.04 * bw * A.x));
    float ww = sm(0.68, 0.92, lum(c.rgb)) * (1.0 - s2) * A.y;
    return fin(c, f3c3(o + (1.0 - o) * ww, A.w), amt);""") { g ->
            f4("A", g.p("sky"), g.p("white"), g.p("hue"), g.p("contrast"))
            f4("B", g.p("sat"))
        },
        EffectType.COZY_LAMP to rc("""
    float dx = x + 0.5 - ctr.x; float dy = y + 0.5 - ctr.y;
    float fall = exp(-(dx * dx + dy * dy) * A.y);
    float gain = (1.0 + A.x * (0.6 * fall - 0.3)) * (1.0 + A.z);
    float l = lum(c.rgb);
    float hw = sm(0.2, 1.0, l) * A.w; float sw = (1.0 - l) * (1.0 - l) * A.w * 0.6;
    return fin(c, c.rgb * gain * (1.0 - hw + B.xyz * hw) + C.xyz * sw, amt);""") { g ->
            val r0 = max(1f, g.rad * 1.4f * g.p("reach")); val lc = g.col("lamp")
            f4("A", g.p("glow"), 1f / (r0 * r0), if (g.sp == 0) 0f else g.tnoise(g.n, 0.37f) * 0.05f, g.p("warm"))
            val sc = g.toneOf("shade", 0.16f, 0.06f, 0f); f4("C", sc[0], sc[1], sc[2])
            f4("B", rf(lc) * 1.12f, gf(lc) * 1.12f, bf(lc) * 1.12f)
        },
        EffectType.OVERCAST_MOOD to rc("""
    float l = lum(c.rgb);
    float nz;
    if (B.y > 0.5) nz = gnoise(x / B.x, y / B.x, 5.0);
    else { float a = T * B.z * t; nz = gnoise(x / B.x + 1.2 * cos(a), y / B.x + 1.2 * sin(a), 5.0); }
    float gn = 1.0 - A.w * nz;
    return fin(c, (0.5 + (l + (c.rgb - l) * C.x - 0.5) * C.y) * A.xyz * gn, amt);""") { g ->
            val tc = g.col("tint"); val lt = max(0.05f, lumOf(tc))
            f4("A", 0.65f + 0.35f * rf(tc) / lt, 0.65f + 0.35f * gf(tc) / lt, 0.65f + 0.35f * bf(tc) / lt, g.p("clouds") * 0.3f)
            f4("C", g.p("sat"), g.p("contrast"))
            f4("B", max(4f, g.rad * 0.9f * g.p("size")), b(g.sp == 0), g.n.toFloat())
        },
        EffectType.SUMMER_MEADOW_GRADE to rc("""
    float3 hs = rgb2hsv(c.rgb);
    float gw = 1.0 - sm(0.06, 0.14, hueDist(hs.x, 0.31)); float yw = 1.0 - sm(0.04, 0.1, hueDist(hs.x, 0.14));
    float s2 = clamp(hs.y * (1.0 + 0.4 * gw * A.x + 0.3 * yw), 0.0, 1.0);
    float3 o = hsv2rgb(hs.x + (A.z - hs.x) * gw * 0.3, s2, hs.z * (1.0 + 0.05 * yw));
    o += float3(0.24, 0.17, 0.04) * (A.w * sm(-0.5, 1.0, ((x + 0.5 - ctr.x) * B.x + (y + 0.5 - ctr.y) * B.y) / rad));
    float hw = sm(0.65, 1.0, lum(c.rgb)) * (1.0 - s2) * A.y;
    return fin(c, o + (creamC.rgb - o) * hw + float3(0.01, 0.03, 0.02), amt);""", "uniform float4 creamC;\n") { g ->
            color4("creamC", g.col("cream"))
            f4("A", g.p("lush"), g.p("cream") * 0.5f, g.p("green"), g.p("sun"))
            val a = Math.toRadians(g.p("angle").toDouble()).toFloat(); f4("B", cos(a), sin(a))
        },
        EffectType.DESERT_MIRAGE to rc("""
    float l = lum(c.rgb);
    float3 o = c.rgb + (A.xyz * l - c.rgb) * A.w;
    float wv;
    if (B.w > 0.5) wv = gnoise(x / B.y, y / B.z, 9.0);
    else { float a = T * C.x * t; wv = gnoise(x / B.y + cos(a), y / B.z + sin(a), 9.0); }
    float q = (wv - 0.5) * 2.0 * sm(0.5, 0.95, l) * B.x;
    o = (o + float3(0.12, 0.03, -0.1) * q) * (1.0 + q * 0.08);
    o += (sandC.rgb - o) * (C.y * (0.15 + 0.75 * clamp((y + 0.5 - bnd.y) / max(bnd.w - bnd.y, 1.0), 0.0, 1.0)));
    return fin(c, o, amt);""", "uniform float4 sandC;\n") { g ->
            val sc = g.col("sand"); val ls = max(0.05f, lumOf(sc))
            f4("A", rf(sc) / ls, gf(sc) / ls, bf(sc) / ls, g.p("sand") * 0.55f)
            f4("B", g.p("shimmer"), max(2f, g.u * 0.09f * g.p("size")), max(1f, g.u * 0.018f * g.p("size")), b(g.sp == 0))
            f4("C", g.n.toFloat(), g.p("haze")); color4("sandC", sc)
        },
        EffectType.ARCTIC_CLEAN to rc("""
    float3 o = float3(c.r * (1.0 - 0.08 * A.x), c.g * (1.0 - 0.01 * A.x), c.b * (1.0 + 0.08 * A.x) + 0.02 * A.x) * 1.06;
    float l = lum(o);
    o = f3c3(l + (o - l) * A.z, A.y * 0.7);
    float q = max(1.0 - l, 0.0); float sh = q * q * q * A.y;
    float ww = sm(0.75, 1.0, l) * 0.5;
    o += float3(-0.04, -0.01, 0.03) * sh;
    o += (1.0 - o) * ww;
    o += (float3(0.9, 0.97, 1.0) - o) * (A.w * sm(0.2, 1.0, f3d2(x, y) + (gnoise(x / B.x, y / B.x, 3.0) - 0.5) * 0.6));
    return fin(c, o, amt);""") { g ->
            f4("A", g.p("cool"), g.p("crisp"), g.p("sat"), g.p("frost"))
            f4("B", max(2f, g.rad * 0.12f))
        },
        EffectType.MIDNIGHT_WASH to rc("""
    float l = lum(c.rgb); float v = pow(l, A.x) * A.y;
    v *= 1.0 - A.w * (1.0 - sm(-0.8, 0.8, ((x + 0.5 - ctr.x) * C.x + (y + 0.5 - ctr.y) * C.y) / rad));
    float vv = 1.0 - C.z * sm(0.15, 1.1, f3d2(x, y));
    return fin(c, (nightC.rgb + B.xyz * v + (c.rgb - l) * A.z) * vv, amt);""", "uniform float4 nightC;\n") { g ->
            val sc = g.col("shadow"); val mc = g.col("moon")
            color4("nightC", sc)
            f4("A", 1f + g.p("dark") * 0.8f, (1f - g.p("dark") * 0.3f) * (if (g.sp == 0) 1f else 0.85f + 0.15f * g.pulse(g.n)), g.p("keep") * 0.3f, g.p("side") * 0.8f)
            val a = Math.toRadians(g.p("angle").toDouble()).toFloat(); f4("C", cos(a), sin(a), g.p("vig") * 0.85f)
            f4("B", rf(mc) - rf(sc), gf(mc) - gf(sc), bf(mc) - bf(sc))
        },
        EffectType.CANDY_SHOP_GRADE to rc("""
    float l = lum(c.rgb);
    float3 o = l + (c.rgb - l) * 1.3;
    float sw = (1.0 - l) * (1.0 - l) * A.x; float hw = sm(0.55, 1.0, l) * 0.5;
    o += (pinkC.rgb - o) * sw;
    o += (sugarC.rgb - o) * hw;
    if (A.y < 1.0 && l > 0.5) {
        float gx = floor(x / A.z); float gy = floor(y / A.z);
        if (ghash(gx, gy, 21.0) > A.y) {
            float lx = (x + 0.5) / A.z - gx - (0.2 + 0.6 * ghash(gx, gy, 22.0));
            float ly = (y + 0.5) / A.z - gy - (0.2 + 0.6 * ghash(gx, gy, 23.0));
            float qs = sqrt(abs(lx)) + sqrt(abs(ly));
            float d = min(1.0, B.x > 0.5 ? qs * qs * 2.0 : length(float2(lx, ly)) * 2.5);
            float tw = A.w > 0.5 ? 1.0 : 0.5 + 0.5 * sin(T * (sp * t + ghash(gx, gy, 24.0)));
            o += sparkC.rgb * (1.0 - d) * (1.0 - d) * (1.0 - d) * tw * sm(0.5, 0.8, l);
        }
    }
    return fin(c, o, amt);""", "uniform float4 pinkC;\nuniform float4 sugarC;\nuniform float4 sparkC;\n") { g ->
            color4("pinkC", g.col("pink")); color4("sugarC", g.col("sugar"))
            color4("sparkC", g.col("spark")); f4("B", b(g.i("shape") == 1))
            f4("A", g.p("lift") * 0.6f, 1f - g.p("sparkle") * 0.25f, max(3f, g.u * 0.012f * g.p("size")), b(g.sp == 0))
        },
        EffectType.APOCALYPSE_ORANGE to rc("""
    float l = lum(c.rgb);
    float hw = sm(0.15, 0.95, l) * 0.85;
    float3 o = l + (c.rgb - l) * D.y;
    o += (l * A.xyz - o) * hw;
    float vy = clamp(1.0 - (y + 0.5 - C.x) / C.y, 0.0, 1.0);
    if (D.x > 1.5) vy = 0.75; else if (D.x > 0.5) vy = 1.0 - vy;
    float nz;
    if (B.w > 0.5) nz = gnoise(x / C.z, y / C.z, 13.0);
    else { float a = T * C.w * t; nz = gnoise(x / C.z + 1.3 * cos(a), y / C.z + 1.3 * sin(a), 13.0); }
    float hz = A.w * (0.15 + 0.4 * vy) * (0.6 + 0.8 * nz);
    return fin(c, o + (B.xyz - o) * hz, amt);""", "uniform float4 D;\n") { g ->
            val oc = g.col("sky")
            f4("A", rf(oc) * 1.3f, gf(oc) * 1.3f, bf(oc) * 1.3f, g.p("smoke"))
            f4("B", rf(oc) * 0.75f + 0.12f, gf(oc) * 0.75f + 0.12f, bf(oc) * 0.75f + 0.12f, b(g.sp == 0))
            f4("D", g.i("from").toFloat(), g.p("sat"))
            f4("C", g.bounds.top, max(1f, g.bounds.height()), max(4f, g.rad * 0.7f * g.p("size")), g.n.toFloat())
        },
        EffectType.NUCLEAR_WINTER to rc("""
    float l = lum(c.rgb); float v = 0.12 + l * 0.78;
    float3 o = v * A.xyz + (c.rgb - l) * 0.15;
    if (A.w > 0.0) {
        float xx = (x + 0.5 - B.y - C.y * (y + 0.5 - B.z)) / B.x; float yy = (y + 0.5 - B.z - C.x) / B.x;
        float gx = floor(xx); float ry = floor(yy); float row = mod(ry, B.w);
        if (ghash(gx, row, 31.0) > 1.0 - A.w) {
            float lx = xx - gx - (0.2 + 0.6 * ghash(gx, row, 32.0)); float ly = yy - ry - (0.2 + 0.6 * ghash(gx, row, 33.0));
            float sz = 0.12 + 0.18 * ghash(gx, row, 34.0);
            float f = (1.0 - sm(sz * 0.5, sz, length(float2(lx, ly)))) * 0.9;
            o += (flakeC.rgb - o) * f;
        }
    }
    return fin(c, o, amt);""", "uniform float4 flakeC;\n") { g ->
            val tc = g.col("tint"); val lt = max(0.05f, lumOf(tc)); val cs = max(3f, g.u * 0.014f * g.p("size"))
            val rows = max(1, (g.bounds.height() / cs + 0.5f).toInt())
            f4("A", 0.5f + 0.5f * rf(tc) / lt, 0.5f + 0.5f * gf(tc) / lt, 0.5f + 0.5f * bf(tc) / lt, g.p("ash") * 0.12f)
            f4("B", cs, g.bounds.left, g.bounds.top, rows.toFloat())
            f4("C", g.sp * g.t * rows * cs, g.p("wind"))
            val fc = g.toneOf("flake", 0.85f, 0.86f, 0.84f); f4("flakeC", fc[0], fc[1], fc[2], 1f)
        },
        EffectType.HORROR_GREEN to rc("""
    float3 hs = rgb2hsv(c.rgb); float l = lum(c.rgb);
    float skin = (1.0 - sm(0.03, 0.1, hueDist(hs.x, 0.06))) * hs.y;
    float ds = 1.0 - (0.45 + 0.35 * skin);
    float3 o = l + (c.rgb - l) * ds + float3(-0.08, 0.03, 0.03) * skin * A.x;
    float sh = (1.0 - l) * (1.0 - l) * A.x;
    o = (o + B.xyz * sh) * (1.0 + C.xyz * A.x) + (ghash(x, y, 1.0) - 0.5) * B.w;
    float dx = (x + 0.5 - ctr.x) / rad; float dy = (y + 0.5 - ctr.y) / rad;
    float vv = 1.0 - A.y * sm(0.4, 1.6, dx * dx + dy * dy);
    return fin(c, f3c3(o, A.z) * vv, amt);""") { g ->
            f4("A", g.p("sick") * (if (g.sp == 0) 1f else 0.75f + 0.25f * g.pulse(g.n)), g.p("vig") * 0.6f, g.p("contrast"))
            val q = F3_SICK[g.i("hue").coerceIn(0, 3)]
            f4("B", q[0], q[1], q[2], g.p("grain") * 0.2f); f4("C", q[3], q[4], q[5])
        },
        EffectType.GIALLO_RED to rc("""
    float3 hs = rgb2hsv(c.rgb); float l = lum(c.rgb);
    float rw = (1.0 - sm(0.04, 0.12, hueDist(hs.x, 0.0))) * hs.y;
    float s2 = clamp(hs.y * (1.0 + A.x * 0.6 * rw) * (1.0 - 0.25 * (1.0 - rw)), 0.0, 1.0);
    float3 o = hsv2rgb(hs.x, s2, hs.z * (1.0 - 0.15 * A.x * rw));
    float side = sm(-B.x, B.x, ((x + 0.5 - ctr.x) * A.z + (y + 0.5 - ctr.y) * A.w) / rad);
    float fw = (1.0 - sm(0.0, 0.65, l)) * A.y * (0.5 + 0.5 * (1.0 - side)) * 0.7;
    float kw = sm(0.3, 1.0, l) * side * A.y * 0.25;
    o = o + (fillC.rgb - o) * fw + C.xyz * kw;
    return fin(c, f3c3(o, B.y), amt);""", "uniform float4 fillC;\n") { g ->
            color4("fillC", g.col("fill"))
            val kc = g.col("key"); val kq = if (kc == g.m.spec.color("key")?.default) floatArrayOf(0.3f, -0.1f, -0.1f) else floatArrayOf(rf(kc) * 0.4f - 0.1f, gf(kc) * 0.4f - 0.1f, bf(kc) * 0.4f - 0.1f)
            f4("C", kq[0], kq[1], kq[2]); f4("B", 0.05f * (1f - g.p("soft")) + 1.2f * g.p("soft"), g.p("contrast"))
            val a = Math.toRadians(g.p("angle").toDouble()).toFloat() + TAU * g.sp * g.t
            f4("A", g.p("red"), g.p("fill"), cos(a), sin(a))
        },
        EffectType.DEAD_BACKLIGHT to rc("""
    float px = x + 0.5; float py = y + 0.5;
    float ex0 = min(px - bnd.x, bnd.z - px); float ey0 = min(py - bnd.y, bnd.w - py);
    float de = max(0.0, B.y < 0.5 ? min(ex0, ey0) : (B.y < 1.5 ? ey0 : (B.y < 2.5 ? ex0 : bnd.w - py)));
    float3 g0 = float3(A.x + A.w) + glowC.rgb * exp(-de / B.x) * A.z * (0.6 + 0.8 * gnoise(px / (B.x * 2.0), py / (B.x * 2.0), 17.0));
    return float4(pow(c.rgb, float3(A.y)) * g0 + float3(0.012, 0.014, 0.022), c.a);""", "uniform float4 glowC;\n") { g ->
            val fl = if (g.sp == 0) 0f else exp(-g.fr(g.n * g.t) * 14f) * 0.45f * g.amt * (0.4f + 0.6f * g.hash(g.step(g.n), 4))
            f4("A", 1f - g.amt * 0.88f, 1f + g.amt * 0.6f, g.p("bleed") * 0.22f, fl)
            f4("B", max(2f, 0.12f * min(g.bounds.width(), g.bounds.height())), g.i("side").toFloat())
            color4("glowC", g.col("glow"))
        },
        EffectType.COLOR_BANDING to rc("""
    float d0 = (bayer4(x, y) - 0.5) * A.w;
    if (A.z > 1.5) {
        float3 hs = rgb2hsv(c.rgb); float hn = A.x + 1.0;
        return fin(c, hsv2rgb((floor(hs.x * hn + 0.5 + A.y + d0) - A.y) / hn, hs.y, hs.z), amt);
    }
    if (A.z > 0.5) {
        float l = lum(c.rgb); float d = (floor(l * A.x + 0.5 + A.y + d0) - A.y) / A.x - l;
        return fin(c, c.rgb + d, amt);
    }
    return fin(c, (floor(c.rgb * A.x + 0.5 + A.y + d0) - A.y) / A.x, amt);""") { g ->
            f4("A", (g.i("levels") - 1).coerceAtLeast(1).toFloat(), if (g.sp == 0) 0f else g.fr(g.sp * g.t), g.i("mode").toFloat(), g.p("dither"))
        },
        EffectType.GAMMA_MISMATCH to rc("""
    return float4(pow(c.rgb, A.xyz) * (1.0 - A.w) + A.w, c.a);""") { g ->
            val e = when (g.i("mode")) { 0 -> g.amt; 1 -> -g.amt; else -> g.amt * g.osc(g.n) }
            val gm = 2f.pow(e * 1.3f); val sk = g.p("skew") * 0.15f
            val q = F3_SKEWS[g.i("cast").coerceIn(0, 3)]
            f4("A", gm * (1f + sk * q[0]), gm * (1f + sk * q[1]), gm * (1f + sk * q[2]), g.p("lift") * 0.4f)
        },
    )

    val WARPS: Map<EffectType, Port> = mapOf(
        EffectType.INTERLACE_COMB to Port("""
    if (B.x > 0.5) {
        if (mod(floor((x - bnd.x) / A.x), 2.0) > 0.5) { o.y = y - A.z; o.w = A.w; } else o.y = y + A.z;
    } else if (mod(floor((y - A.y) / A.x), 2.0) > 0.5) { o.x = x - A.z; o.w = A.w; } else o.x = x + A.z;""") { g ->
            f4("A", max(1f, g.u * (0.0015f + g.p("lines") * 0.008f)), g.bounds.top,
                g.amt * g.u * 0.04f * (if (g.sp == 0) 1f else g.osc(g.n)) * 0.5f, if (g.i("dark") != 0) -0.04f * g.amt else 0f)
            f4("B", b(g.i("dir") == 1))
        },
        EffectType.PULLDOWN_JUDDER to Port("""
    o.xy = float2(x - A.x, y - A.y);""") { g ->
            val pan = g.judderAt()
            f4("A", pan[0], pan[1])
        },
    )

    val MASKS: Map<EffectType, Port> = mapOf(
        EffectType.CRT_WARMUP to Port("""
    if (A.x <= 0.001) return 0.0;
    if (A.x >= 0.999) return 1.0;
    return sm(-A.y, A.y, A.z - abs(x - ctr.x)) * sm(-A.y, A.y, A.w - abs(y - ctr.y));""", GpuRecolorsMore.HELP) { g ->
            val f = g.rev.first
            val s = 0.5f + g.p("soft") * 0.04f * g.u; val lp = g.p("line")
            val hx = max(g.cx - g.bounds.left, g.bounds.right - g.cx) + s; val hy = max(g.cy - g.bounds.top, g.bounds.bottom - g.cy) + s
            val lineH = max(1f, g.u * 0.004f * g.p("thick")); val open = g.sm(lp * 0.8f, 1f, f); val run = g.sm(0f, lp, f)
            if (g.i("axis") == 1) f4("A", f, s, lineH + (hx - lineH) * open, hy * run) else f4("A", f, s, hx * run, lineH + (hy - lineH) * open)
        },
    )
}
