package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * The glows, rims and shadows of `ext/Light1Fx.kt` (the CPU kernels are the reference). CANDY_RIM_GLOW and HOT_CORE need both sides of the edge: the inside distance comes from the pack, the
 * outside one from marching rays (approximate). Not ported: the two fields and the two draws.
 * The rim light's slope is read from five distance taps across the blur's width (the CPU blurs the distance map).
 */
object GpuPassesExt2 {
    private fun reachOf(g: Gx, s: Float) = max(2f, (0.02f + s * 0.14f) * g.u)

    /** The glow of a color: premultiplied straight [c] at the alpha [k]. */
    private const val GL = """
half4 glw(float4 c, float k) { float a = clamp(k * c.a, 0.0, 1.0); return half4(float4(c.rgb * a, a)); }
half4 glw3(float3 c, float k) { float a = clamp(k, 0.0, 1.0); return half4(float4(c * a, a)); }
"""
    private const val LIB = GL + """
float rimAtG(float x, float y, float rimW, float lx, float ly, float rr) {
    float d0 = dist(x, y);
    if (d0 <= 0.0 || d0 >= rimW) return 0.0;
    float gx = 0.0; float gy = 0.0;
    for (int i = -2; i <= 2; i++) {
        float o = float(i) * rr * 0.5;
        gx += dist(x + 1.0, y + o) - dist(x - 1.0, y + o);
        gy += dist(x + o, y + 1.0) - dist(x + o, y - 1.0);
    }
    gx /= 5.0; gy /= 5.0;
    float l = sqrt(gx * gx + gy * gy);
    if (l < 1e-3) return 0.0;
    float facing = (-gx * lx - gy * ly) / l;
    float prof = 1.0 - d0 / rimW;
    float k = clamp((facing - 0.1) / 0.7, 0.0, 1.0);
    return prof * prof * k * k * (3.0 - 2.0 * k);
}
float4 mixc(float4 c, float3 to, float f) { return float4(mix(c.rgb, clamp(to, 0.0, 1.0), clamp(f, 0.0, 1.0)), c.a); }
"""

    /**
     * The distance to the shape from a pixel outside it, by marching 16 rays (the pack holds only the inside
     * distance): good to about half a step (maxD / 24). Used by the two looks that need both sides.
     */
    private const val OUTD = """
float outDist(float x, float y, float maxD) {
    float best = 1e9;
    float stp = max(1.0, maxD / 24.0);
    for (int a = 0; a < 16; a++) {
        float an = float(a) * 0.3926991;
        float2 dr = float2(cos(an), sin(an));
        for (int i = 1; i <= 24; i++) {
            float r = float(i) * stp;
            if (r >= best || r > maxD + stp) break;
            if (a8(at(tr(x + dr.x * r), tr(y + dr.y * r))) >= 128.0) { best = min(best, r - stp * 0.5); break; }
        }
    }
    return best;
}
half4 glowUnder(float4 s, float4 c, float k) {
    float a = clamp(k * c.a, 0.0, 1.0);
    return half4(s + float4(c.rgb * a, a) * (1.0 - s.a));
}
"""

    /** The first lines of a glow behind the shape: nothing on the shape, nothing farther than A.y. */
    private const val OUT = """
    float4 s = float4(content.eval(p));
    if (a8(s) >= 128.0) return half4(0);
    float dd = dist(x, y);
    if (dd > A.y) return half4(0);"""

    private fun dist(body: String, decl: String = "", outside: Boolean = true, cap: Gx.() -> Float, set: android.graphics.RuntimeShader.(Gx) -> Unit) =
        DistPort(Port(body, LIB + decl, set), outside, cap = cap)

    /** A rim port: the body of the light (lx, ly in A.x, A.y). */
    val DIST: Map<EffectType, DistPort> = mapOf(
        EffectType.AURA_BREATH to dist("""
$OUT
    float k = exp(-dd / A.x) * amt * (0.45 + 0.55 * A.z);
    if (k < 0.01) return half4(0);
    return glw(mix(cc, c2, A.w * clamp(dd / (A.x * 2.0), 0.0, 1.0)), k);""", "uniform float4 cc;\nuniform float4 c2;\n", cap = { reachOf(this, p("size")) * (0.55f + 0.6f * auraBreath1()) * 4f }) { g ->
            val br = g.auraBreath1()
            val reach = reachOf(g, g.p("size")) * (0.55f + 0.6f * br)
            f4("A", reach, reach * 3.5f, br, g.p("mix"))
            color4("cc", g.col("color")); color4("c2", g.col("far"))
            if (g.amt <= 0f) f4("A", 1f, 0f, 0f)
        },
        EffectType.DOUBLE_HALO to dist("""
    float4 s = float4(content.eval(p));
    if (a8(s) >= 128.0) return half4(0);
    float dd = dist(x, y);
    if (dd > B.x) return half4(0);
    float z1 = (dd - A.x) / A.z; float z2 = (dd - A.y) / A.z;
    float k1 = exp(-z1 * z1) * amt; float k2 = exp(-z2 * z2) * amt;
    if (k1 < 0.01 && k2 < 0.01) return half4(0);
    float a1 = clamp(k1 * c1.a, 0.0, 1.0); float a2 = clamp(k2 * c2.a, 0.0, 1.0);
    return half4(float4(c1.rgb * a1 + c2.rgb * a2 * (1.0 - a1), a1 + a2 * (1.0 - a1)));""", "uniform float4 c1;\nuniform float4 c2;\n",
            cap = { reachOf(this, p("size")) * (1.5f * p("gap") + 0.15f + 0.9f * p("width")) + 2f }) { g ->
            val reach = reachOf(g, g.p("size"))
            val sw = if (g.sp == 0) 0f else sin(TAU * g.sp * g.t)
            val r2 = reach * (1.5f * g.p("gap") - 0.15f * sw); val wd = reach * 0.3f * g.p("width")
            f4("A", reach * (0.55f + 0.12f * sw), r2, wd)
            f4("B", r2 + wd * 3f)
            color4("c1", g.col("inner")); color4("c2", g.col("outer"))
            if (g.amt <= 0f) f4("B", 0f)
        },
        EffectType.GLOW_ECHO to dist("""
$OUT
    float k = 0.0;
    for (int j = 0; j < 8; j++) {
        if (float(j) >= B.x) break;
        float q = fract(A.z * t + float(j) / B.x);
        float pos = (B.z > 0.5 ? 1.0 - q : q) * A.x; float wid = A.x * 0.14 * (0.6 + q) * B.y + 1.0;
        float fad = (1.0 - q) * sm(0.0, 0.08, q) * amt;
        float zz = (dd - pos) / wid;
        k = max(k, exp(-zz * zz) * fad);
    }
    if (k < 0.01) return half4(0);
    return glw(cc, k);""", "uniform float4 cc;\n", cap = { reachOf(this, p("size")) * 2.2f * 1.6f }) { g ->
            val reach = reachOf(g, g.p("size")) * 2.2f
            f4("A", reach, if (g.amt <= 0f) 0f else reach * 1.5f, g.n.toFloat())
            f4("B", g.i("rings").coerceIn(1, 8).toFloat(), g.p("width"), if (g.i("way") == 1) 1f else 0f)
            color4("cc", g.col("color"))
        },
        EffectType.PULSAR_RAYS to dist("""
$OUT
    float tn = turnsOf(y + 0.5 - ctr.y, x + 0.5 - ctr.x) * A.x;
    float idx = clamp(floor(tn), 0.0, A.x - 1.0);
    float f = tn - idx - 0.5;
    float qr = fract(A.z * t + B.z * ghash(idx, 3.0, 0.0));
    float grow = 1.0 - (1.0 - qr) * (1.0 - qr);
    float len = A.w * (0.45 + 0.55 * ghash(idx, 5.0, 0.0)) * grow;
    if (dd >= len) return half4(0);
    float taper = 1.0 - dd / len;
    float wd = (0.05 + 0.28 * taper) * B.x;
    float k = sm(wd, wd * 0.3, abs(f)) * taper * (1.0 - qr) * amt;
    if (k < 0.01) return half4(0);
    return glw3(mix(cc.rgb, float3(1.0), taper * taper * B.y), k);""", "uniform float4 cc;\n", cap = { reachOf(this, p("size")) * 2.6f * 1.05f }) { g ->
            val lenMax = reachOf(g, g.p("size")) * 2.6f
            f4("A", g.i("count").coerceAtLeast(1).toFloat(), if (g.amt <= 0f) 0f else lenMax, g.n.toFloat(), lenMax)
            f4("B", g.p("width"), g.p("core"), g.p("stagger"))
            color4("cc", g.col("color"))
        },
        EffectType.COLD_FIRE_AURA to dist("""
$OUT
    float a = T * A.w * t;
    float nz = gnoise((x - B.x) / A.z + 1.5 * cos(a), (y - B.y) / (A.z * 2.2) + 1.5 * sin(a), 3.0);
    float far = A.x * (0.4 + 1.6 * nz);
    float d2 = dist(clamp(tr(x + far * B.z), 0.0, wh.x - 1.0), clamp(tr(y + far * B.w), 0.0, wh.y - 1.0));
    float k = clamp(exp(-d2 / (A.x * 0.45)) * (0.6 + 0.8 * nz) - 0.12, 0.0, 1.0) * amt;
    if (k < 0.02) return half4(0);
    return glw3(mix(c1.rgb, c2.rgb, clamp(k * 1.4 - 0.3, 0.0, 1.0)), k * 1.2);""", "uniform float4 c1;\nuniform float4 c2;\n", cap = { reachOf(this, p("size")) * 1.4f * 5f }) { g ->
            val reach = reachOf(g, g.p("size")) * 1.4f
            f4("A", reach, if (g.amt <= 0f) 0f else reach * 4f, max(4f, 0.06f * g.u) * g.p("wide"), g.n.toFloat())
            val la = Math.toRadians(g.p("angle").toDouble())
            f4("B", g.frame.left, g.frame.top, -sin(la).toFloat(), cos(la).toFloat())
            color4("c1", g.col("flame")); color4("c2", g.col("core"))
        },
        EffectType.HEAT_SHIMMER_GLOW to dist("""
$OUT
    float xs = clamp(tr(x + A.z * sin(T * (y / A.w - B.x * t))), 0.0, wh.x - 1.0);
    float ys = clamp(tr(y + A.z * 0.4 * sin(T * (x / (A.w * 1.4) + B.x * t))), 0.0, wh.y - 1.0);
    float d2 = dist(xs, ys);
    float k = exp(-d2 / A.x) * amt * (0.75 + 0.25 * sin(T * (y / (A.w * 2.0) - B.x * t)));
    if (k < 0.01) return half4(0);
    return glw(mix(cc, c2, B.y * clamp(d2 / (A.x * 2.0), 0.0, 1.0)), k);""", "uniform float4 cc;\nuniform float4 c2;\n", cap = { reachOf(this, p("size")) * 5f }) { g ->
            val reach = reachOf(g, g.p("size"))
            f4("A", reach, if (g.amt <= 0f) 0f else reach * 4f, reach * (0.1f + g.p("waver") * 0.7f), max(6f, 0.12f * g.u) * g.p("wave"))
            f4("B", g.n.toFloat(), g.p("mix"))
            color4("cc", g.col("color")); color4("c2", g.col("far"))
        },
        EffectType.RADIOACTIVE_GLOW to dist("""
$OUT
    float a = T * A.w * t;
    float e = exp(-dd / A.x);
    float nz = gnoise((x - B.y) / A.z + 1.5 * cos(a), (y - B.z) / A.z + 1.5 * sin(a), 1.0);
    float bub = sm(0.66, 0.8, gnoise((x - B.y) / B.x + 1.5 * cos(a), (y - B.z) / B.x + 1.5 * sin(a), 5.0)) * B.w;
    float k = e * (0.5 + 0.9 * nz + 0.5 * bub) * amt;
    if (k < 0.01) return half4(0);
    return glw3(mix(cc.rgb, c2.rgb, clamp(bub * 0.55, 0.0, 1.0)), k);""", "uniform float4 cc;\nuniform float4 c2;\n", cap = { reachOf(this, p("size")) * 5f }) { g ->
            val reach = reachOf(g, g.p("size"))
            f4("A", reach, if (g.amt <= 0f) 0f else reach * 4f, max(4f, 0.05f * g.u) * g.p("scale"), g.n.toFloat())
            f4("B", max(3f, 0.025f * g.u) * g.p("scale"), g.frame.left, g.frame.top, g.p("bubbles"))
            color4("cc", g.col("color")); color4("c2", g.col("hot"))
        },
        EffectType.SPECTRAL_GLOW to dist("""
$OUT
    float tn = turnsOf(y + 0.5 - ctr.y, x + 0.5 - ctr.x);
    float local = 0.5 + 0.5 * sin(T * (tn * B.x + A.z * t));
    float k = exp(-dd / A.x) * (0.35 + 0.65 * local) * A.w * amt;
    if (k < 0.01) return half4(0);
    return glw(cc, k);""", "uniform float4 cc;\n", cap = { reachOf(this, p("size")) * 5f }) { g ->
            val reach = reachOf(g, g.p("size"))
            val fl = g.cl(0.62f + 0.5f * g.tnoise(g.n, 0.17f))
            val drop = if (g.hash(g.step(g.n * 6), 2) < g.p("drops")) 0.35f else 1f
            f4("A", reach, if (g.amt <= 0f) 0f else reach * 4f, g.n.toFloat(), fl * drop)
            f4("B", g.i("lobes").toFloat())
            color4("cc", g.col("color"))
        },
        EffectType.ENERGY_SHIELD_GLOW to dist("""
$OUT
    float z = (dd - A.z) / A.w;
    float shell = exp(-z * z);
    float fill = exp(-dd / A.x) * 0.22 * B.z;
    float px = x + 0.5; float py = y + 0.5;
    float q = (0.57735 * px - 0.33333 * py) / B.x; float r0 = 0.66667 * py / B.x;
    float rq = floor(q + 0.5); float rr = floor(r0 + 0.5); float rs = floor(-q - r0 + 0.5);
    float dq = abs(rq - q); float dr = abs(rr - r0); float ds = abs(rs + q + r0);
    if (dq > dr && dq > ds) rq = -rr - rs; else if (dr > ds) rr = -rq - rs;
    float hx = B.x * 1.73205 * (rq + rr * 0.5); float hy = B.x * 1.5 * rr;
    float lx = abs(px - hx) / B.x; float ly = abs(py - hy) / B.x;
    float m = max(lx, lx * 0.5 + ly * 0.866);
    float line = sm(0.746, 0.866, m);
    if (B.y > 1.5) { rq = 0.0; rr = 0.0; line = 0.0; }
    else if (B.y > 0.5) {
        float2 sq = float2(px, py) / (B.x * 1.6);
        rq = floor(sq.x); rr = floor(sq.y);
        line = sm(0.746, 0.866, max(abs(sq.x - rq - 0.5), abs(sq.y - rr - 0.5)) * 1.732);
    }
    float fl = 0.5 + 0.5 * sin(T * (sp * t + ghash(rq, rr, 3.0)));
    float k = (fill + shell * (0.25 + 0.75 * fl * (0.4 + 0.6 * line))) * amt;
    if (k < 0.01) return half4(0);
    return glw3(mix(c1.rgb, c2.rgb, line), k);""", "uniform float4 c1;\nuniform float4 c2;\n", cap = { reachOf(this, p("size")) * (0.9f + 1.05f * p("band")) + 2f }) { g ->
            val reach = reachOf(g, g.p("size")); val d0 = reach * 0.9f; val wb = reach * 0.35f * g.p("band")
            f4("A", reach, if (g.amt <= 0f) 0f else d0 + wb * 3f, d0, wb)
            f4("B", max(6f, (0.03f + g.p("cell") * 0.1f) * g.u), g.i("pattern").toFloat(), g.p("haze"))
            color4("c1", g.col("color")); color4("c2", g.col("edge"))
        },

        // ---- both sides of the edge: the inside distance from the pack, the outside one marched ----
        EffectType.CANDY_RIM_GLOW to dist("""
    float4 s = float4(content.eval(p));
    if (amt <= 0.0) return half4(s);
    if (a8(s) >= 128.0) {
        float kr = clamp(1.0 - dist(x, y) / A.x, 0.0, 1.0);
        if (kr <= 0.0) return half4(s);
        bool on = B.x > 0.5 && fract(turnsOf(y + 0.5 - ctr.y, x + 0.5 - ctr.x) * B.x + dist(x, y) / A.x * 0.5 - sp * t) < 0.5;
        float4 o = mixc(unp(s), on ? stripe.rgb : rim.rgb, kr * kr * amt * A.z);
        return o4(o.rgb, o.a);
    }
    float dout = outDist(x, y, A.y * 3.0);
    if (dout > A.y * 3.0) return half4(s);
    float k = exp(-dout / A.y) * A.w * amt * A.z;
    if (k < 0.01) return half4(s);
    return glowUnder(s, glow, k);""", OUTD + "uniform float4 rim;\nuniform float4 glow;\nuniform float4 stripe;\n", outside = false,
            cap = { max(2f, (0.01f + p("size") * 0.07f) * u) * 1.5f }) { g ->
            val rimW = max(2f, (0.01f + g.p("size") * 0.07f) * g.u)
            f4("A", rimW, rimW * 2.2f * g.p("spread"), if (g.sp == 0) 1f else 0.82f + 0.18f * sin(TAU * g.sp * g.t), g.p("outer"))
            f4("B", g.i("stripes").toFloat())
            color4("rim", g.col("rim")); color4("glow", g.col("glow")); color4("stripe", g.col("stripe"))
        },
        EffectType.HOT_CORE to dist("""
    float4 s = float4(content.eval(p));
    if (amt <= 0.0) return half4(s);
    if (a8(s) >= 128.0) {
        float4 u0 = unp(s);
        float k = sm(0.0, 1.0, dist(x, y) / A.x) * (0.35 + 0.65 * lum(u0.rgb)) * amt * A.y;
        if (k <= 0.01) return half4(s);
        float4 o = mixc(u0, core.rgb, k);
        return o4(o.rgb, o.a);
    }
    float dout = outDist(x, y, A.x * 0.9);
    if (dout > A.x * 0.9) return half4(s);
    float k = exp(-dout / (A.x * 0.3)) * A.z * amt * A.y;
    if (k < 0.01) return half4(s);
    return glowUnder(s, glow, k);""", OUTD + "uniform float4 glow;\nuniform float4 core;\n", outside = false,
            cap = { max(3f, (0.04f + p("size") * 0.3f) * u) }) { g ->
            f4("A", max(3f, (0.04f + g.p("size") * 0.3f) * g.u), if (g.sp == 0) 1f else 0.75f + 0.25f * g.pulse(g.n), g.p("halo"))
            color4("glow", g.col("glow")); color4("core", g.col("core"))
        },

        // ---- rim lights: inside the shape (the distance to its edge) ----
        EffectType.GOLDEN_RIM to dist("""
    float4 s = float4(content.eval(p));
    if (a8(s) < 128.0) return half4(s);
    float k = rimAtG(x, y, A.z, A.x, A.y, A.w) * amt;
    if (B.x <= 0.0 || (k <= 0.01 && B.y <= 0.0)) return half4(s);
    float4 u0 = unp(s);
    float4 o = k > 0.01 ? mixc(u0, cc.rgb, k * 1.15) : u0;
    if (B.y > 0.0) o = mixc(o, c2.rgb, rimAtG(x, y, A.z, -A.x, -A.y, A.w) * amt * B.y);
    return o4(o.rgb, o.a);""", "uniform float4 cc;\nuniform float4 c2;\n", outside = false, cap = { max(2f, (0.01f + p("size") * 0.08f) * u) * 1.5f }) { g ->
            val rimW = max(2f, (0.01f + g.p("size") * 0.08f) * g.u)
            val a = Math.toRadians((g.p("angle") + (if (g.sp == 0) 0f else g.p("swing") * sin(TAU * g.sp * g.t))).toDouble())
            f4("A", cos(a).toFloat(), sin(a).toFloat(), rimW, max(1, (rimW * 0.25f).toInt()).toFloat())
            f4("B", if (g.amt <= 0f) 0f else 1f, g.p("shade"))
            color4("cc", g.col("color")); color4("c2", g.col("dark"))
        },
        EffectType.MOON_RIM to dist("""
    float4 s = float4(content.eval(p));
    if (a8(s) < 128.0) return half4(s);
    float4 c0 = mixc(unp(s), c2.rgb, B.y);
    float k = rimAtG(x, y, A.z, A.x, A.y, A.w) * amt * B.x;
    if (k > 0.01) c0 = mixc(c0, cc.rgb, k * 1.1);
    if (B.z > 0.0) c0 = mixc(c0, cc.rgb, rimAtG(x, y, A.z, -A.x, -A.y, A.w) * amt * B.x * B.z);
    return o4(c0.rgb, c0.a);""", "uniform float4 cc;\nuniform float4 c2;\n", outside = false, cap = { max(2f, (0.008f + p("size") * 0.07f) * u) * 1.5f }) { g ->
            val rimW = max(2f, (0.008f + g.p("size") * 0.07f) * g.u)
            val a = Math.toRadians((g.p("angle") + g.p("swing") * sin(TAU * g.sp * g.t)).toDouble())
            f4("A", cos(a).toFloat(), sin(a).toFloat(), rimW, max(1, (rimW * 0.25f).toInt()).toFloat())
            f4("B", if (g.sp == 0) 1f else 0.88f + 0.12f * sin(TAU * g.sp * g.t), if (g.amt <= 0f) 0f else g.p("dim") * g.amt * 0.7f, g.p("back"))
            color4("cc", g.col("color")); color4("c2", g.col("night"))
        },
        EffectType.NEON_DUO_RIM to dist("""
    float4 s = float4(content.eval(p));
    if (a8(s) < 128.0) return half4(s);
    float k1 = rimAtG(x, y, A.z, A.x, A.y, A.w) * amt;
    float k2 = rimAtG(x, y, A.z, B.x, B.y, A.w) * amt;
    if (k1 < 0.01 && k2 < 0.01 && B.z <= 0.0) return half4(s);
    float4 c0 = unp(s);
    if (B.z > 0.0) c0 = mixc(c0, c3.rgb, B.z);
    if (k1 > 0.01) c0 = mixc(c0, c1.rgb, k1 * 1.2);
    if (k2 > 0.01) c0 = mixc(c0, c2.rgb, k2 * 1.2);
    return o4(c0.rgb, c0.a);""", "uniform float4 c1;\nuniform float4 c2;\nuniform float4 c3;\n", outside = false, cap = { max(2f, (0.01f + p("size") * 0.08f) * u) * 1.5f }) { g ->
            val rimW = max(2f, (0.01f + g.p("size") * 0.08f) * g.u)
            val a = Math.toRadians((g.p("angle") + 360f * g.sp * g.t).toDouble())
            f4("A", cos(a).toFloat(), sin(a).toFloat(), rimW, max(1, (rimW * 0.25f).toInt()).toFloat())
            val o = g.secondLight1(a)
            f4("B", o[0], o[1], g.p("dim") * g.amt)
            color4("c1", g.col("a")); color4("c2", g.col("b")); color4("c3", g.col("shade"))
        },
    )

    /** The long shadows (alpha rays through the layer: no distances). */
    val PORTS: Map<EffectType, Port> = mapOf(
        EffectType.SHADOW_SPIN to Port("""
    float4 s = float4(content.eval(p));
    if (a8(s) >= 128.0 || A.z < 0.5) return half4(0);
    for (int i = 1; i <= 24; i++) {
        if (float(i) > A.z) break;
        if (a8(at(tr(x - A.x * float(i)), tr(y - A.y * float(i)))) >= 128.0) return glw(cc, 1.0 - B.x * float(i) / A.z);
    }
    return half4(0);""", GL + "uniform float4 cc;\n") { g ->
            val a = g.spinAngle1()
            val len = g.p("distance") * 0.12f * g.u * g.spinLength1(a)
            val on = g.amt > 0f && len >= 1f
            val steps = (len / 2.5f).toInt().coerceIn(3, 24)
            f4("A", len * cos(a) / steps, len * sin(a) / steps, if (on) steps.toFloat() else 0f)
            f4("B", g.p("fade"))
            val c = g.col("color")
            setFloatUniform("cc", ((c shr 16) and 0xFF) / 255f, ((c shr 8) and 0xFF) / 255f, (c and 0xFF) / 255f, (c ushr 24) / 255f * g.amt)
        },
        EffectType.DUSK_SHADOW to Port("""
    float4 s = float4(content.eval(p));
    if (a8(s) >= 128.0 || A.z < 1.0) return half4(0);
    float k = 0.0;
    for (int i = 1; i <= 24; i++) {
        float fall = 1.0 - float(i) / 24.0;
        if (k >= fall) break;
        float v = at(tr(x - A.x * float(i)), tr(y - A.y * float(i))).a;
        if (v > 0.0) k = max(k, v * fall);
    }
    if (k <= 0.01) return half4(0);
    return glw(float4(mix(cc.rgb, c2.rgb, B.x * (1.0 - k)), cc.a), k * k * (3.0 - 2.0 * k) * A.w);""", GL + "uniform float4 cc;\nuniform float4 c2;\n") { g ->
            val len = (0.05f + g.p("distance") * 0.6f) * g.u * (0.3f + 0.7f * g.pulse(g.n))
            val a = Math.toRadians((g.p("angle") + g.p("swing") * sin(TAU * g.n * g.t)).toDouble())
            f4("A", len * cos(a).toFloat() / 24f, len * sin(a).toFloat() / 24f, if (g.amt <= 0f || len < 2f) 0f else 1f, g.amt)
            f4("B", g.p("mix"))
            color4("cc", g.col("color")); color4("c2", g.col("far"))
        },
    )
}
