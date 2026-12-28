package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * Ports for [GpuRecolors] of the eleventh set's recolors (GenFx11a / GenFx11b): each computes the
 * per-frame values as the CPU maker does and hands them to the body in A, B and the colors.
 */
object GpuRecolorsGen {
    /** GenFx14a's shade14 (a color scaled and clamped), for the bodies below. */
    private const val SH = "float3 sh14(float3 c, float k) { return clamp(c * k, 0.0, 1.0); }\n"

    private fun rc(body: String, uniforms: String = "", set: RuntimeShader.(Gx) -> Unit = {}) =
        Port(body, GpuRecolorsMore.HELP + SH + uniforms, set)

    /** [Px.fbm] (3 octaves) at (x, y) with seed offset s, as an AGSL expression (bodies come after the library). */
    private fun fb(x: String, y: String, s: Int) =
        "(gnoise($x, $y, ${s}.0) * 0.57 + gnoise(($x) * 2.03, ($y) * 2.03, ${s + 7}.0) * 0.29 + gnoise(($x) * 4.1, ($y) * 4.1, ${s + 13}.0) * 0.14)"

    val RECOLORS: Map<EffectType, Port> get() = BASE + MORE

    private val BASE: Map<EffectType, Port> = mapOf(
        EffectType.GLOW_IN_DARK to rc("""
    float g = A.x * (0.25 + 0.75 * pow(A.z > 1.5 ? 1.0 : (A.z > 0.5 ? clamp(1.0 - lum(c.rgb), 0.0, 1.0) : lum(c.rgb)), 1.3));
    return float4(
        c.r * (1.0 - A.y) * 0.95 + glc.r * g,
        c.g * (1.0 - A.y) * 0.97 + glc.g * g,
        c.b * (1.0 - A.y * 0.85) + glc.b * g, c.a);""", "uniform float4 glc;\n") { g ->
            val q = g.fr(g.n * g.t)
            val light = when { q < 0.4f -> 1f; q < 0.48f -> 1f - g.sm(0.4f, 0.48f, q); q < 0.94f -> 0f; else -> g.sm(0.94f, 1f, q) }
            val glow = if (q < 0.44f) 0f else exp(-g.cl((q - 0.44f) / 0.5f) * g.p("fade")) * (1f - light)
            f4("A", glow * g.amt * 1.5f, g.p("dark") * (1f - light), g.i("glows").toFloat())
            color4("glc", g.col("color"))
        },
        EffectType.MOIRE to rc("""
    float dx = x + 0.5 - ctr.x; float dy = y + 0.5 - ctr.y;
    float ex = dx - B.x * 2.0 * A.z; float ey = dy - B.x * 2.0 * A.w;
    float v1 = 0.5 + 0.5 * cos(T * (B.y > 0.5 ? length(float2(dx, dy)) : dx * A.x + dy * A.y) / B.x);
    float v2 = 0.5 + 0.5 * cos(T * (B.y > 0.5 ? length(float2(ex, ey)) : dx * A.z + dy * A.w) / (B.x * 1.03));
    return mixRgb(c, ink.rgb, amt * 0.85 * max(sm(0.6, 0.9, v1), sm(0.6, 0.9, v2)));""", "uniform float4 ink;\n") { g ->
            val per = max(2f, (0.006f + g.p("lines") * 0.03f) * g.u)
            val a1 = Math.toRadians(g.p("angle").toDouble()).toFloat()
            val a2 = a1 + Math.toRadians((4.0 + (if (g.sp == 0) 0.0 else 3.0 * g.osc(g.sp))).toDouble()).toFloat()
            f4("A", cos(a1), sin(a1), cos(a2), sin(a2)); f4("B", per, g.i("pattern").toFloat())
            color4("ink", g.col("color"))
        },
        EffectType.ANTIQUE_PHOTO to rc("""
    float d = length(float2(x, y) - ctr) / B.y;
    float vig = 1.0 - amt * 0.65 * sm(0.45, 1.2, d) * A.w;
    float fl = A.y;
    if (A.x < 0.5) {
        float l = sm(0.03, 0.97, lum(c.rgb)) * vig * fl;
        if (ghash(x, 0.0, 3.0) < 0.004 * amt) l = clamp(l + 0.25, 0.0, 1.0);
        return float4(clamp(float3(0.05 + l * 0.86, 0.05 + l * 0.83, 0.04 + l * 0.72) * C.rgb, 0.0, 1.0), c.a);
    }
    float id = floor(ghash(floor(x / A.z), floor(y / A.z), 9.0) * 3.0);
    float fr0 = id < 0.5 ? 1.0 : 0.4; float fg = (id > 0.5 && id < 1.5) ? 0.95 : 0.45; float fb = id > 1.5 ? 1.0 : 0.4;
    float k = 0.45 + 0.25 * amt;
    return float4(
        (c.r * (1.0 - k + k * fr0) * 1.25 + 0.04) * vig * fl * C.r,
        (c.g * (1.0 - k + k * fg) * 1.2 + 0.03) * vig * fl * C.g,
        (c.b * (1.0 - k + k * fb) * 1.1) * vig * fl * C.b, c.a);""") { g ->
            val fl = if (g.sp == 0) 1f else 1f + 0.06f * g.tnoise(g.sp, 0.3f)
            f4("A", b(g.i("style") == 1), fl, max(1f, g.u * 0.004f), g.p("vignette")); val tn = antiqueTone(g.i("tone")); f4("C", tn[0], tn[1], tn[2]); f4("B", 0f, g.rad * 1.4f)
        },
        EffectType.SEQUIN_FLIP to rc("""
    float s = A.x; float rs = A.y;
    float j = floor(y / rs); float xo = mod(j, 2.0) > 0.5 ? s * 0.5 : 0.0;
    float i = floor((x - xo) / s);
    float scx = (i + 0.5) * s + xo; float scy = (j + 0.5) * rs;
    float proj = ((scx - ctr.x) * A.z + (scy - ctr.y) * A.w) / B.x;
    float wv = B.y > 0.5 ? sin(T * (B.z - proj * 0.5)) : 1.0;
    float sq = max(clamp(abs(wv) * 3.0, 0.0, 1.0), 0.15);
    float dx = x + 0.5 - scx; float dy = (y + 0.5 - scy) / sq;
    float rr = s * 0.56;
    bool outside = dx * dx + dy * dy > rr * rr;
    if (B.w > 0.5 && B.w < 1.5) outside = max(abs(dx), abs(dy)) > s * 0.45;
    else if (B.w > 1.5) outside = abs(dx) + abs(dy) > s * 0.66;
    if (outside) return float4(c.rgb * 0.4, c.a);
    float3 face = wv >= 0.0 ? sat(c.rgb, 1.25) : other.rgb;
    float gl = 0.8 + 0.4 * ghash(i, j, 3.0);
    float tw = pow(0.5 + 0.5 * cos(T * (2.0 * t + ghash(i, j, 5.0))), 24.0);
    float hl = clamp(1.0 - length(float2(dx + rr * 0.35, dy + rr * 0.35)) / (rr * 0.5), 0.0, 1.0) * tw;
    return float4(face * gl * sq + hl, c.a);""", "uniform float4 other;\n") { g ->
            val s = max(3f, (0.012f + g.p("size") * 0.04f) * g.u)
            val a = Math.toRadians(g.p("angle").toDouble()).toFloat()
            f4("A", s, s * 0.87f, cos(a), sin(a)); f4("B", g.rad * 2f, b(g.sp != 0), g.sp * g.t, g.i("shape").toFloat())
            color4("other", g.col("color"))
        },
        EffectType.RADAR_REVEAL to rc("""
    float a = fract(turnsOf(y - ctr.y, x - ctr.x) + 0.25);
    if (A.z > 1.5) a = fract(a * A.z);
    if (a > A.x) return float4(0.0);
    return mixRgb(c, glc.rgb, A.y * 0.9 * exp(-(A.x - a) * 10.0));""", "uniform float4 glc;\n") { g ->
            f4("A", g.rev.first, g.p("glow"), g.i("arms").toFloat()); color4("glc", g.col("color"))
        },
    )

    val MORE: Map<EffectType, Port> = mapOf(
        EffectType.GUILLOCHE to rc("""
    float dx = x + 0.5 - ctr.x; float dy = y + 0.5 - ctr.y;
    float r = shapeLen(dx, dy, B.y); float a = turnsOf(dy, dx); float k = B.x * clamp(r / rad, 0.0, 1.0);
    float v1 = 0.5 + 0.5 * cos(T * (r / A.x + k * sin(T * (a * A.y + A.z))));
    float v2 = 0.5 + 0.5 * cos(T * (r / A.x - k * sin(T * (a * A.y - A.z))));
    float th = 0.12 + 0.8 * (1.0 - lum(c.rgb));
    float line = max(sm(1.0 - th, 1.12 - th, v1), sm(1.0 - th, 1.12 - th, v2)) * amt;
    float3 ink = A.w > 0.5 ? mix(c.rgb, float3(0.0), 0.45) : ink0.rgb;
    float3 pap = A.w > 0.5 ? mix(c.rgb, float3(1.0), 0.7) : pap0.rgb;
    return float4(mix(pap, ink, line), c.a);""", "uniform float4 ink0;\nuniform float4 pap0;\n") { g ->
            f4("A", max(2f, (0.005f + g.p("lines") * 0.025f) * g.u), g.i("petals").toFloat(), g.sp * g.t, b(g.p("own") > 0.5f))
            f4("B", g.p("wave"), g.i("shape").toFloat())
            color4("ink0", g.col("ink")); color4("pap0", g.col("paper"))
        },
        EffectType.TURING_PATTERN to rc("""
    float sc = A.x;
    if (B.y != 1.0) { float x0 = x; x = (x0 * C.x + y * C.y) * B.y; y = (y * C.x - x0 * C.y) / B.y; }
    float wx = x / sc + B.z * ${fb("x / (A.x * 4.0) + A.z", "y / (A.x * 4.0) + A.w", 0)};
    float wy = y / sc + B.z * ${fb("x / (A.x * 4.0) - A.w + 5.0", "y / (A.x * 4.0) + A.z + 5.0", 3)};
    float v = (cos(T * wx * 0.5) + cos(T * wy * 0.5)) * 0.5;
    float pat;
    if (A.y < 0.5) pat = 1.0 - sm(0.12, 0.3, abs(v));
    else if (A.y < 1.5) pat = sm(0.45, 0.6, v);
    else pat = sm(0.55, 0.75, abs(sin(T * (v * 0.8 + ${fb("wx * 0.3", "wy * 0.3", 7)}))));
    return mixRgb(B.w > 0.5 ? mixRgb(c, gc.rgb, amt) : c, B.x > 0.5 ? mix(c.rgb, float3(0.0), 0.65) : pc.rgb, amt * pat);""", "uniform float4 pc;\nuniform float4 gc;\n") { g ->
            val oa = TAU * g.sp * g.t
            f4("A", max(2f, (0.012f + g.p("size") * 0.05f) * g.u), g.i("style").toFloat(), 0.6f * cos(oa), 0.6f * sin(oa))
            val ta = g.p("angle") * PIF / 180f
            f4("B", b(g.p("own") > 0.5f), 2f.pow(g.p("stretch")), g.p("bend"), b(g.i("base") == 1)); f4("C", cos(ta), sin(ta)); color4("gc", g.col("ground")); color4("pc", g.col("color"))
        },
        EffectType.CRAQUELURE to rc("""
    float sc = A.x;
    float jx = x + (gnoise(x / sc, y / sc, 4.0) - 0.5) * sc * 0.6; float jy = y + (gnoise(x / sc, y / sc, 8.0) - 0.5) * sc * 0.6;
    float3 v1 = vor(jx, jy, sc, 0.0); float e1 = 1.0 - sm(0.0, 0.05 * A.y, v1.y);
    float e2 = 1.0 - sm(0.0, 0.04 * A.y, vor(jx, jy, sc * 0.45, 5.0).y);
    float crack = max(e1, e2 * A.z);
    float3 base = mix(c.rgb, vn.rgb, amt * 0.35);
    float k = 0.94 + 0.1 * v1.z;
    return mixRgb(float4(clamp(base * k, 0.0, 1.0), c.a), cc.rgb, crack * (0.4 + 0.6 * amt));""", "uniform float4 cc;\nuniform float4 vn;\n") { g ->
            f4("A", max(3f, (0.02f + g.p("size") * 0.1f) * g.u), g.p("width"), g.p("fine")); color4("vn", g.col("varnish")); color4("cc", g.col("color"))
        },
        EffectType.LIQUID_FILL to rc("""
    float sy = A.x + A.y * sin(T * ((x - B.x) / (A.w * 0.6) + 2.0 * t)) + A.z * (x - B.y) / A.w;
    if (y + 0.5 < sy) return B.w > 0.5 ? float4(c.r * 0.8, c.g * 0.8, c.b * 0.85, c.a) : c;
    float depth = clamp((y - sy) / max(1.0, B.z), 0.0, 1.0);
    float4 o = mixRgb(c, C.y > 0.5 ? mix(lc.rgb, dc.rgb, depth) : lc.rgb, amt * (0.6 + 0.25 * depth));
    o = float4(clamp(o.rgb * float3(1.0 - depth * 0.25, 1.0 - depth * 0.25, 1.0 - depth * 0.2), 0.0, 1.0), o.a);
    if (y + 0.5 - sy < C.x) o = mixRgb(o, float3(1.0), 0.45);
    for (int k = 0; k < 14; k++) {
        if (bub[k].y < sy) continue;
        float d = length(float2(x + 0.5 - bub[k].x, y + 0.5 - bub[k].y));
        if (d < bub[k].z) { o = mixRgb(o, float3(1.0), d > bub[k].z * 0.6 ? 0.6 : 0.15); break; }
    }
    return o;""", "uniform float4 lc;\nuniform float4 dc;\nuniform float4 bub[14];\n") { g ->
            val lvl = g.p("level") * (if (g.sp == 0) 1f else 0.5f - 0.5f * cos(TAU * g.n * g.t))
            val bn = g.bounds
            val bw = max(1f, bn.width()); val bh = bn.height()
            val ys = bn.bottom - lvl * bh; val amp = g.p("wave") * 0.035f * g.u
            val tilt = amp * 0.8f * g.osc(1)
            val bub = FloatArray(56)
            for (k in 0 until g.i("bubbles").coerceIn(0, 14)) {
                bub[k * 4] = bn.left + bw * (0.1f + 0.8f * g.hash(k, 1))
                bub[k * 4 + 1] = bn.bottom - g.fr(g.hash(k, 2) + (1 + k % 2) * g.t) * (bn.bottom - ys)
                bub[k * 4 + 2] = g.u * 0.008f * (0.5f + g.hash(k, 3))
            }
            setFloatUniform("bub", bub)
            f4("A", ys, amp, tilt, bw); f4("B", bn.left, bn.centerX(), bh, b(g.p("empty") > 0.5f)); f4("C", max(1f, g.u * 0.006f), b(g.p("two") > 0.5f))
            color4("lc", g.col("color")); color4("dc", g.col("deep"))
        },
        EffectType.PETRIFY to rc("""
    float sc = A.z; float edge = A.y; float front = A.x;
    float yy = (A.w < 0.5 ? y : (A.w < 1.5 ? bnd.y + bnd.w - y : (A.w < 2.5 ? bnd.x + bnd.z - x : x))) + (gnoise(x / (sc * 3.0), y / (sc * 3.0), 5.0) - 0.5) * edge * 2.0;
    float k = sm(front - edge * 0.5, front + edge * 0.5, yy);
    if (k <= 0.0) return c;
    float3 v = vor(x, y, sc * 4.0, 7.0);
    float crack = 1.0 - sm(0.0, 0.06, v.y);
    float l = (0.35 + 0.55 * lum(c.rgb)) * (0.85 + 0.3 * (${fb("x / sc", "y / sc", 9)} - 0.5)) * max(0.0, 1.0 - B.x * crack);
    float dust = clamp(1.0 - abs(yy - front) / edge, 0.0, 1.0) * 0.35;
    return mixRgb(c, mix(sh14(stone.rgb, l), float3(1.0), dust), k);""", "uniform float4 stone;\n") { g ->
            val q = g.fr(g.n * g.t); val hd = g.p("hold"); val up = (1f - hd) / 2f
            val e = if (q < up) g.sm(0f, 1f, q / up) else if (q < up + hd) 1f else 1f - g.sm(0f, 1f, (q - up - hd) / up)
            val bn = g.bounds; val edge = max(2f, g.u * 0.03f)
            val fv = g.i("from") < 2
            f4("A", (if (fv) bn.bottom else bn.right) + edge - e * ((if (fv) bn.height() else bn.width()) + edge * 3f), edge, max(3f, (0.02f + g.p("size") * 0.06f) * g.u), g.i("from").toFloat())
            f4("B", g.p("cracks"))
            color4("stone", g.col("color"))
        },
        EffectType.PLASMA_SKIN to rc("""
    float fx = (x - A.z) / A.x; float fy = (y - A.w) / A.x;
    float v = sin(fx + A.y) + sin(fy * 0.8 - A.y) + sin((fx + fy) * 0.6 + A.y) + sin(length(float2(x, y) - ctr) / A.x - A.y);
    float k = clamp(0.5 + 0.125 * v, 0.0, 1.0);
    float core = sm(0.88, 1.0, 1.0 - abs(fract(v * B.x) - 0.5) * 2.0);
    float3 pc = mix(mix(ca.rgb, cb.rgb, k), fl.rgb, core * B.y);
    return mixRgb(c, sh14(pc, 0.4 + 0.8 * lum(c.rgb)), amt);""", "uniform float4 ca;\nuniform float4 cb;\nuniform float4 fl;\n") { g ->
            f4("A", max(4f, (0.03f + g.p("size") * 0.12f) * g.u), TAU * g.n * g.t, g.frame.left, g.frame.top)
            f4("B", g.p("lines"), g.p("bright")); color4("fl", g.col("core"))
            color4("ca", g.col("a")); color4("cb", g.col("b"))
        },
        EffectType.MOSS to rc("""
    float v = ${fb("x / A.x", "y / A.x", 3)};
    if (B.x > 0.5) v += (clamp((y - bnd.y) / max(1.0, bnd.w - bnd.y), 0.0, 1.0) - 0.5) * (B.x > 1.5 ? -0.7 : 0.7);
    float k = sm(A.y - A.z, A.y + A.z, v);
    if (k <= 0.0) return c;
    float fz = ghash(x, y, 5.0);
    float3 m0 = mix(g1.rgb, g2.rgb, clamp(${fb("x / (A.x * 0.15)", "y / (A.x * 0.15)", 7)} * 1.2 - 0.1, 0.0, 1.0));
    float l = (0.55 + 0.6 * lum(c.rgb)) * (1.0 - 0.2 * A.w + 0.4 * A.w * fz) * (0.85 + 0.3 * clamp((v - A.y) * 6.0, 0.0, 1.0));
    return mixRgb(c, sh14(m0, l), k);""", "uniform float4 g1;\nuniform float4 g2;\n") { g ->
            val cover = g.amt * (if (g.sp == 0) 1f else 0.6f + 0.4f * g.pulse())
            f4("A", max(4f, (0.04f + g.p("size") * 0.2f) * g.u), 0.72f - cover * 0.5f, g.p("soft"), g.p("fuzz"))
            f4("B", g.i("grow").toFloat())
            color4("g1", g.col("a")); color4("g2", g.col("b"))
        },
        EffectType.DENIM to rc("""
    float tw = 0.5 + 0.5 * sin(T * (B.x < 0.5 || (B.x > 1.5 && mod(floor(x / (A.x * 8.0)), 2.0) < 0.5) ? x - y : x + y) / A.x);
    float fleck = ghash(floor(x / 2.0), y, 3.0) > B.y ? 0.35 : 0.0;
    float worn = A.y * sm(0.45, 0.8, ${fb("x / A.z", "y / (A.z * 0.6)", 9)});
    float l = (0.45 + 0.7 * lum(c.rgb)) * (0.82 + 0.25 * tw);
    float3 o = mix(sh14(indigo.rgb, l), thr.rgb, clamp(worn * 0.8 + fleck, 0.0, 1.0));
    return mixRgb(c, o, amt);""", "uniform float4 indigo;\nuniform float4 thr;\n") { g ->
            f4("A", max(2f, (0.004f + g.p("size") * 0.012f) * g.u), g.p("wear"), max(4f, g.u * 0.12f))
            f4("B", g.i("weave").toFloat(), 1f - g.p("flecks")); color4("thr", g.col("thread"))
            color4("indigo", g.col("color"))
        },
        EffectType.CARDBOARD to rc("""
    float ridge = 0.5 + 0.5 * sin(T * (A.w > 0.5 ? x : y) / A.x);
    float fib = gnoise(x / (A.z * 6.0), y / A.z, 3.0) * 0.6 + ghash(x, y, 4.0) * 0.4;
    float3 base = sh14(kraft.rgb, 0.86 + 0.12 * B.x * ridge + 0.12 * B.y * (fib - 0.5));
    float3 o = mix(base, sh14(c.rgb, 0.8), clamp(A.y * 0.6 * (1.0 - lum(c.rgb) * 0.5), 0.0, 1.0));
    return mixRgb(c, o, amt);""", "uniform float4 kraft;\n") { g ->
            f4("A", max(3f, (0.01f + g.p("size") * 0.04f) * g.u), g.p("print"), max(2f, g.u * 0.01f), b(g.i("dir") == 1)); f4("B", g.p("ridges"), g.p("fibers"))
            color4("kraft", g.col("color"))
        },
        EffectType.GRANITE to rc("""
    float gx = floor(x / (A.x * A.w)); float gy = floor(y / A.x);
    float hv = ghash(gx, gy, 3.0);
    float3 grain;
    if (hv < 0.16 * A.z) grain = fd.rgb;
    else if (hv < 0.28 * A.z) grain = fw.rgb;
    else if (hv < 0.36 * A.z) grain = ft.rgb;
    else grain = sh14(base.rgb, 0.85 + 0.3 * ghash(gx, gy, 4.0));
    float3 o = mix(sh14(grain, 0.55 + 0.6 * lum(c.rgb)), c.rgb, A.y);
    return mixRgb(c, o, amt);""", "uniform float4 base;\nuniform float4 fd;\nuniform float4 fw;\nuniform float4 ft;\n") { g ->
            f4("A", max(1, ((0.003f + g.p("size") * 0.012f) * g.u + 0.5f).toInt()).toFloat(), g.p("tint"), g.p("flecks"), g.i("stretch").toFloat())
            color4("fd", g.col("dark")); color4("fw", g.col("light")); color4("ft", g.col("third"))
            color4("base", g.col("color"))
        },
        EffectType.CONCRETE to rc("""
    float gi = floor(x / A.x); float gj = floor(y / A.x);
    float hole = 0.0;
    if (ghash(gi, gj, 5.0) > B.x) {
        float hx = (gi + 0.5) * A.x; float hy = (gj + 0.5) * A.x;
        hole = clamp(1.0 - length(float2(x - hx, y - hy)) / (A.x * 0.4 * (0.5 + ghash(gi, gj, 6.0))), 0.0, 1.0);
    }
    float st = A.y * (${fb("x / A.z", "y / A.z", 7)} - 0.5) * 0.5;
    float l = (0.55 + 0.55 * lum(c.rgb)) * (0.92 + 0.12 * ghash(x, y, 8.0) + st) * (1.0 - 0.5 * hole);
    if (B.y > 0.5) {
        float sy0 = min(fract(y / B.z), 1.0 - fract(y / B.z)) * B.z; float sx0 = B.y > 1.5 ? min(fract(x / B.z), 1.0 - fract(x / B.z)) * B.z : 1e6;
        l *= 1.0 - 0.55 * clamp(B.w + 0.5 - min(sx0, sy0), 0.0, 1.0);
    }
    return mixRgb(c, sh14(base.rgb, l), amt);""", "uniform float4 base;\n") { g ->
            f4("A", max(2f, (0.006f + g.p("size") * 0.02f) * g.u), g.p("stain"), max(4f, g.u * 0.15f))
            f4("B", 1f - g.p("holes"), g.i("seams").toFloat(), max(4f, g.p("seamSize") * g.u), max(0.7f, g.u * 0.004f))
            color4("base", g.col("color"))
        },
        EffectType.TREE_BARK to rc("""
    float x0 = x; x = x0 * B.x + y * B.y; y = y * B.x - x0 * B.y;
    float v = gnoise(x / A.x, y / (A.x * 7.0 * A.z), 3.0) * 0.75 + gnoise(x / (A.x * 0.4), y / (A.x * 3.0 * A.z), 4.0) * 0.25;
    float groove = 1.0 - clamp(abs(v - 0.5) * 7.0, 0.0, 1.0);
    float l = (0.5 + 0.65 * lum(c.rgb)) * (0.95 + 0.2 * (v - 0.5)) * (1.0 - A.y * 0.75 * groove);
    if (A.w > 0.5) return mixRgb(c, mix(sh14(bark.rgb, (0.5 + 0.65 * lum(c.rgb)) * (0.95 + 0.2 * (v - 0.5))), sh14(crk.rgb, 0.5 + 0.65 * lum(c.rgb)), clamp(A.y * groove, 0.0, 1.0)), amt);
    return mixRgb(c, sh14(bark.rgb, l), amt);""", "uniform float4 bark;\nuniform float4 crk;\n") { g ->
            f4("A", max(2f, (0.01f + g.p("size") * 0.05f) * g.u), g.p("deep"), g.p("long"), b(g.i("own") == 1))
            val ta = g.p("angle") * PIF / 180f; f4("B", cos(ta), sin(ta)); color4("crk", g.col("crack"))
            color4("bark", g.col("color"))
        },
        EffectType.SCALES to rc("""
    float px = x + 0.5; float py = B.x > 0.5 ? -(y + 0.5) : y + 0.5;
    float j0 = floor(py / A.x); float best = -1.0;
    for (int jj = 0; jj < 3; jj++) {
        float j = j0 + 1.0 - float(jj);
        float off = mod(j, 2.0) * 0.5;
        float i0 = floor(px / A.x - off);
        for (int k = 0; k < 2; k++) {
            float ii = i0 + float(k);
            float d = length(float2(px - (ii + 0.5 + off) * A.x, py - j * A.x)) / A.z;
            if (d < 1.0 && best < 0.0) best = d;
        }
    }
    if (best < 0.0) return c;
    float edge = sm(0.7, 1.0, best);
    float3 o = sh14(B.z > 0.5 ? C.rgb * (0.4 + 0.8 * lum(c.rgb)) : c.rgb, max(0.0, 1.0 + (0.15 - 0.45 * best - 0.35 * edge) * B.y));
    if (A.y > 0.0) o = mix(o, hueRot(o, 360.0 * fract((px + py) / (A.x * 12.0) - A.w)), clamp(A.y * 0.5 * (1.0 - best), 0.0, 1.0));
    return mixRgb(c, o, amt);""") { g ->
            val s = max(3f, (0.012f + g.p("size") * 0.05f) * g.u)
            f4("A", s, g.p("irid"), s * 0.78f, if (g.sp == 0) 0f else g.n * g.t)
            f4("B", b(g.i("lay") == 1), g.p("depth"), b(g.i("own") == 1)); color4("C", g.col("color"))
        },
        EffectType.PALETTE_GLITCH to rc("""
    float idx = min(A.x - 1.0, floor(lum(c.rgb) * A.x));
    float3 tgt = pal[0].rgb;
    for (int i = 0; i < 8; i++) { if (float(i) == idx) tgt = pal[i].rgb; }
    return mixRgb(c, tgt, amt);""", "uniform float4 pal[8];\n") { g ->
            val lv = g.i("levels").coerceIn(2, 8); val st = g.step(g.n)
            val pal = FloatArray(32); val own = g.glitchPalette(lv, st)
            for (j in 0 until lv) {
                val col = own[j]
                pal[j * 4] = g.rf(col); pal[j * 4 + 1] = g.gf(col); pal[j * 4 + 2] = g.bf(col); pal[j * 4 + 3] = 1f
            }
            setFloatUniform("pal", pal); f4("A", lv.toFloat())
        },
        EffectType.BASKET_WEAVE to rc("""
    float x0 = x; x = x0 * B.x + y * B.y; y = y * B.x - x0 * B.y;
    float i0 = floor(x / A.x); float j0 = floor(y / A.x);
    float lx = x / A.x - i0; float ly = y / A.x - j0;
    bool horiz = A.w > 0.5 ? mod(i0 + j0, 4.0) < 1.5 : mod(i0 + j0, 2.0) < 0.5;
    float across = horiz ? ly : lx; float along = horiz ? lx : ly;
    float k = 1.0 - amt * 0.4 * (1.0 - sin(PI * across)) - amt * 0.2 * (1.0 - sin(PI * along));
    if (across < A.z || across > 1.0 - A.z) k *= 0.45;
    float3 o = sh14(c.rgb, k);
    if (!horiz) o = mixRgb(float4(o, 1.0), sh14(cc.rgb, k), A.y).rgb;
    return float4(o, c.a);""", "uniform float4 cc;\n") { g ->
            f4("A", max(3f, (0.015f + g.p("size") * 0.06f) * g.u), g.p("tint"), g.p("edge"), g.i("weave").toFloat())
            val ta = g.p("angle") * PIF / 180f; f4("B", kotlin.math.cos(ta), sin(ta)); color4("cc", g.col("color"))
        },
    )
}
