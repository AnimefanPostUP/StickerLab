package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType

/**
 * GenFxStyle / GenFxLight passes that need distances (see GpuPassesDist). The material looks are lit
 * by a bevel height map built from the inside distance as [Gx.heightOf] does (dome profile, then a
 * small blur: here 3 x 3 taps), its normal from finite differences of that height.
 *
 * NEON_TUBE is in [GpuChains], NEON_EDGES in [GpuPassesEdges].
 */
object GpuPassesStyle {
    /**
     * The height at a pixel, worked out there from 25 distances: with [GpuFast.passes] replaced by
     * one read of a height blurred in passes of its own ([GpuPassesEdges.relief]).
     */
    const val HEIGHT = """
float hraw(float x, float y, float bv) {
    float k = clamp(dist(x, y) / max(bv, 1.0), 0.0, 1.0);
    return sqrt(1.0 - (1.0 - k) * (1.0 - k));
}
// Gx.heightOf: dome of the inside distance, blurred by radius round(0.15 * bevel) (twice) = 5 x 5 taps with triangle weights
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
"""

    /** Height map, normal, light and gradient helpers shared by the material looks (bodies use [dist] inside). */
    const val HELP = HEIGHT + """
float3 nrmAt(float x, float y, float bv, float depth) {
    float xl = hbl(x - 1.0, y, bv); float xr = hbl(x + 1.0, y, bv);
    float yu = hbl(x, y - 1.0, bv); float yd = hbl(x, y + 1.0, bv);
    float nx = (xl - xr) * depth * 0.5; float ny = (yu - yd) * depth * 0.5;
    float l = sqrt(nx * nx + ny * ny + 1.0);
    return float3(nx / l, ny / l, 1.0 / l);
}
float sdiff(float3 n, float deg) {
    float a = radians(deg); float sq = sqrt(1.0 - 0.49);
    return max(0.0, n.x * cos(a) * sq + n.y * sin(a) * sq + n.z * 0.7);
}
float sspec(float3 n, float deg, float power) {
    float a = radians(deg); float sq = sqrt(1.0 - 0.49);
    float3 hv = normalize(float3(cos(a) * sq, sin(a) * sq, 1.7));
    return pow(max(0.0, dot(n, hv)), power);
}
float3 grad3(float v, float3 a, float3 b, float3 c) { return v < 0.5 ? mix(a, b, v * 2.0) : mix(b, c, v * 2.0 - 1.0); }
// Gx.mixRgb with the target clamped as the CPU's rgb() does
float3 mx(float3 c, float3 tg, float f) { return f <= 0.0 ? c : mix(c, clamp(tg, 0.0, 1.0), clamp(f, 0.0, 1.0)); }
"""

    private fun bevelPx(g: Gx, scale: Float = 0.08f) = 2f + g.p("bevel") * scale * g.u
    private fun lightDeg(g: Gx) = g.p("light") + 360f * g.sp * g.t
    private fun capOf(bv: Float) = bv * 1.5f + 2f

    val PORTS: Map<EffectType, DistPort> = mapOf(
        EffectType.GOLD to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float3 nv = nrmAt(x, y, A.x, A.x);
    float d = sdiff(nv, A.y); float s = sspec(nv, A.y, 30.0);
    float tone = clamp(0.15 + 0.6 * d + 0.35 * (lum(c.rgb) - 0.5), 0.0, 1.0);
    float3 gold = grad3(tone, c1.rgb, c2.rgb, c3.rgb);
    return o4(mx(c.rgb, gold + float3(s, s, s * 0.8), amt), c.a);""", HELP + "uniform float4 c1;\nuniform float4 c2;\nuniform float4 c3;\n") { g ->
            f4("A", bevelPx(g), lightDeg(g))
            val tones = METALS[g.i("metal").coerceIn(0, METALS.size - 1)]
            color4("c1", tones[0]); color4("c2", tones[1]); color4("c3", tones[2])
        }, outside = false) { capOf(bevelPx(this)) },

        EffectType.BRUSHED_METAL to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float rx = x - frameOrg.x; float ry = y - frameOrg.y;
    float along = rx * A.y + ry * A.z; float across = -rx * A.z + ry * A.y;
    if (B.x > 0.5) {
        float dc = length(float2(x - ctr.x, y - ctr.y));
        float rnd = abs(turnsOf(y - ctr.y, x - ctr.x) - 0.5) * T * rad;
        if (B.x < 1.5) { along = dc; across = rnd; } else { along = rnd; across = dc; }
    }
    float streak = gnoise(along / u * 3.0, across / u * 160.0, 0.0) * 0.7 + ghash(tr(across), 0.0, 3.0) * 0.3;
    float3 nv = nrmAt(x, y, A.x, A.x);
    float d = sdiff(nv, -120.0);
    float band = 0.0;
    if (sp != 0.0) { float q = (fract(across / A.w - sp * t) - 0.5) * 6.0; band = exp(-q * q); }
    float v = clamp(0.35 + 0.25 * (streak - 0.5) + 0.35 * d + 0.25 * band + 0.15 * (lum(c.rgb) - 0.5), 0.0, 1.0);
    return o4(mx(c.rgb, v * c1.rgb, amt), c.a);""", HELP + "uniform float4 c1;\n") { g ->
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("A", bevelPx(g), Math.cos(a).toFloat(), Math.sin(a).toFloat(), g.bounds.height() + 1f)
            f4("B", g.i("brush").toFloat())
            color4("c1", g.col("tint"))
        }, outside = false) { capOf(bevelPx(this)) },

        EffectType.PLASTIC to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float3 nv = nrmAt(x, y, A.x, A.x);
    float k = 0.55 + 0.6 * sdiff(nv, A.y); float s = sspec(nv, A.y, A.w) * A.z;
    float3 b0 = sat(c.rgb, 1.2);
    return o4(mx(c.rgb, b0 * k + s, amt), c.a);""", HELP) { g ->
            f4("A", bevelPx(g, 0.1f), lightDeg(g), 1.8f * g.p("shine"), 45f * g.p("gloss"))
        }, outside = false) { capOf(bevelPx(this, 0.1f)) },

        EffectType.CLAY to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float3 nv = nrmAt(x, y, A.x, A.x);
    nv.x += (gnoise(x / u * 30.0, y / u * 30.0, 0.0) - 0.5) * A.z;
    nv.y += (gnoise(x / u * 30.0, y / u * 30.0, 9.0) - 0.5) * A.z;
    float d = sdiff(nv, A.y);
    float pr = 0.0;
    for (int q = 0; q < 6; q++) {
        if (float(q) >= A.w) break;
        float fd = length(float2(x, y) - spot[q]);
        pr += 0.05 * sin(fd / (0.005 * u) * T) * exp(-fd / (0.07 * u));
    }
    float k = 0.5 + 0.6 * d + pr;
    float3 b0 = sat(c.rgb, 0.85);
    return o4(mx(c.rgb, float3(b0.r * k + 0.03, b0.g * k + 0.03, b0.b * k), amt), c.a);""", HELP + "uniform float2 spot[6];\n") { g ->
            f4("A", bevelPx(g, 0.1f), lightDeg(g), g.p("bumps") * 0.6f, g.i("prints").toFloat())
            setFloatUniform("spot", g.printSpots())
        }, outside = false) { capOf(bevelPx(this, 0.1f)) },

        EffectType.HARD_CANDY to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float hg = hbl(x, y, A.x);
    float3 nv = nrmAt(x, y, A.x, A.x);
    float s = sspec(nv, -135.0, 70.0) * 1.2 + sspec(nv, 45.0, 20.0) * 0.15;
    float dd = length(float2(x - ctr.x, y - ctr.y));
    float run = turnsOf(y - ctr.y, x - ctr.x) * A.z + dd / (0.15 * u);
    if (A.w > 2.5) run = (x - ctr.x + y - ctr.y) / (0.9 * u) * A.z;
    else if (A.w > 1.5) run = turnsOf(y - ctr.y, x - ctr.x) * A.z;
    else if (A.w > 0.5) run = dd / (0.9 * u) * A.z;
    float stripe = sm(0.4, 0.6, 0.5 + 0.5 * sin(T * (run - sp * t)));
    float3 b0 = sat(c.rgb, 1.35);
    float k = 0.65 + 0.5 * hg;
    float3 body = mix(clamp(b0 * k, 0.0, 1.0), c1.rgb, clamp(stripe * A.y * 0.75, 0.0, 1.0));
    return o4(body + s, c.a);""", HELP + "uniform float4 c1;\n") { g ->
            f4("A", bevelPx(g, 0.12f), g.p("stripes"), g.i("count").toFloat(), g.i("swirl").toFloat())
            color4("c1", g.col("stripe"))
        }, outside = false) { capOf(bevelPx(this, 0.12f)) },

        EffectType.GUMMY to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float hg = hbl(x, y, A.x);
    float3 nv = nrmAt(x, y, A.x, A.x);
    float s = sspec(nv, A.w, 50.0) * 0.8;
    float3 b0 = sat(c.rgb, 1.3); float k = 0.7 + 0.45 * hg;
    float grain = ghash(x, y, 2.0) > 1.0 - A.z * 0.25 ? 0.35 : 0.0;
    float a = c.a * (1.0 - A.y * (0.3 + 0.6 * hg));
    return o4(b0 * k + s + grain, a);""", HELP) { g ->
            f4("A", bevelPx(g, 0.12f), g.p("clear"), g.p("sugar"), lightDeg(g))
        }, outside = false) { capOf(bevelPx(this, 0.12f)) },

        EffectType.WOOD to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float gx = ctr.x + (x - ctr.x) * B.z + (y - ctr.y) * B.w;
    float gy = ctr.y - (x - ctr.x) * B.w + (y - ctr.y) * B.z;
    float dd = sqrt((gx - B.x) * (gx - B.x) * 0.25 + (gy - B.y) * (gy - B.y) * 4.0);
    float v = fract(dd / A.x + 0.8 * gnoise(gx / u * 2.0, gy / u * 8.0, 0.0));
    float fine = gnoise(gx / u * 4.0, gy / u * 120.0, 5.0);
    float3 wood = grad3(clamp(0.3 + 0.45 * v * v + 0.25 * fine, 0.0, 1.0), c1.rgb, c2.rgb, c3.rgb);
    float k = (0.55 + 0.6 * lum(c.rgb)) * (0.8 + 0.3 * sdiff(nrmAt(x, y, A.y, A.y), -135.0));
    return o4(mx(c.rgb, wood * k, amt), c.a);""", HELP + "uniform float4 c1;\nuniform float4 c2;\nuniform float4 c3;\n") { g ->
            val bnd = g.bounds
            f4("A", (0.01f + g.p("size") * 0.06f) * g.u, bevelPx(g))
            val a = Math.toRadians(g.p("angle").toDouble())
            f4("B", bnd.left - bnd.width() * (0.3f + g.hash(3) * 0.5f), bnd.top + bnd.height() * g.hash(4), Math.cos(a).toFloat(), Math.sin(a).toFloat())
            val tones = WOODS[g.i("kind").coerceIn(0, WOODS.size - 1)]
            color4("c1", tones[0]); color4("c2", tones[1]); color4("c3", tones[2])
        }, outside = false) { capOf(bevelPx(this)) },

        EffectType.MARBLE to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float v = abs(sin(T * ((x * B.x + y * B.y) / A.x + 2.0 * pfbm(x / (A.x * 0.6), y / (A.x * 0.6), 0.0))));
    float vein = pow(max(1.0 - v, 0.0), A.z);
    float3 base = mix(c1.rgb, c2.rgb, vein * 0.9);
    float3 nv = nrmAt(x, y, A.y, A.y);
    float k = (0.6 + 0.45 * lum(c.rgb)) * (0.85 + 0.2 * sdiff(nv, -135.0)); float s = sspec(nv, -135.0, 60.0) * 0.5;
    return o4(mx(c.rgb, base * k + s, amt), c.a);""", HELP + "uniform float4 c1;\nuniform float4 c2;\n") { g ->
            f4("A", (0.08f + g.p("size") * 0.4f) * g.u, bevelPx(g), 10f / g.p("veins"))
            val a = Math.toRadians(g.p("angle").toDouble()); val ca = Math.cos(a).toFloat(); val sa = Math.sin(a).toFloat()
            f4("B", 0.7f * ca - 0.3f * sa, 0.3f * ca + 0.7f * sa)
            color4("c1", g.col("tint")); color4("c2", g.col("vein"))
        }, outside = false) { capOf(bevelPx(this)) },

        EffectType.FELT to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float d = dist(x, y);
    float fib = 0.82 + 0.25 * gnoise(x / u * A.y, y / u * A.y, 0.0) + 0.08 * ghash(x, y, 0.0);
    float k = mix(1.0, fib, amt);
    if (A.z > 0.0 && abs(d - A.z) < 0.005 * u && fract((x + y) / (0.03 * u)) < 0.6) return o4(c2.rgb, c.a);
    float3 base = c1.a > 0.0 ? clamp(c1.rgb * (0.5 + 0.65 * lum(c.rgb)), 0.0, 1.0) : c.rgb;
    float3 b0 = sat(mix(base, float3(1.0), 0.06), 0.85);
    float a = d < A.x ? c.a * clamp(d / A.x + (ghash(x, y, 7.0) - 0.5) * 1.2, 0.0, 1.0) : c.a;
    return o4(b0 * k, a);""", HELP + "uniform float4 c1;\nuniform float4 c2;\n") { g ->
            val edge = 1f + g.p("fuzz") * 0.01f * g.u
            f4("A", edge, 220f / g.p("fiber"), if (g.i("stitch") == 1) edge * 0.5f + 0.022f * g.u else 0f)
            color4("c1", g.col("felt")); color4("c2", g.col("thread"))
        }, outside = false) { val edge = 1f + p("fuzz") * 0.01f * u; if (i("stitch") == 1) maxOf(edge * 2f, (edge * 0.5f + 0.022f * u) * 1.5f) else edge * 2f },

        EffectType.LEATHER to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float d = dist(x, y);
    float3 o = vor(x, y, A.x, 0.0);
    float k = mix(1.0, 0.68 + 0.32 * sm(0.0, 0.25, o.y) + 0.1 * (o.z - 0.5), amt);
    bool st = A.z > 0.5 && abs(d - A.y) < 0.004 * u && fract((x + y) / (0.02 * u)) < 0.6;
    if (st) return o4(c1.rgb, c1.a);
    return o4(float3(c.r * k * 0.85, c.g * k * 0.82, c.b * k * 0.8), c.a);""", HELP + "uniform float4 c1;\n") { g ->
            f4("A", (0.006f + g.p("size") * 0.03f) * g.u, 0.025f * g.u * g.p("inset"), b(g.p("stitch") > 0.5f))
            color4("c1", g.col("thread"))
        }, outside = false) { 0.025f * u * p("inset") * 2f },

        EffectType.ENAMEL_PIN to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float d = dist(x, y);
    float3 post = qz(c.rgb);
    float e = pedge(x, y);
    float glint = 0.0;
    if (sp != 0.0) { float q = (fract((x + y - frameOrg.x - frameOrg.y) / A.z - sp * t) - 0.5) * 12.0; glint = exp(-q * q) * 0.5; }
    if (d < A.y || e > A.w) {
        float k = 0.75 + 0.35 * sin(d / A.y * PI);
        return o4(c1.rgb * k + glint * c2.rgb, c.a);
    }
    float gh = B.x > 0.0 ? max(0.0, ghash(floor((x - frameOrg.x) / 2.0), floor((y - frameOrg.y) / 2.0), 11.0) - 0.8) * 3.5 * B.x : 0.0;
    return o4(post + glint * c2.rgb + gh, c.a);""", HELP + """
uniform float4 c1;
uniform float4 c2;
float3 qz(float3 v) { return floor(v * (A.x - 1.0) + 0.5) / (A.x - 1.0); }
float pl(float x, float y) { return lum(qz(atc(x, y).rgb)); }
float pedge(float x, float y) {
    float gx = pl(x + 1.0, y - 1.0) + 2.0 * pl(x + 1.0, y) + pl(x + 1.0, y + 1.0) - pl(x - 1.0, y - 1.0) - 2.0 * pl(x - 1.0, y) - pl(x - 1.0, y + 1.0);
    float gy = pl(x - 1.0, y + 1.0) + 2.0 * pl(x, y + 1.0) + pl(x + 1.0, y + 1.0) - pl(x - 1.0, y - 1.0) - 2.0 * pl(x, y - 1.0) - pl(x + 1.0, y - 1.0);
    return sqrt(gx * gx + gy * gy);
}
""") { g ->
            val bw = 1.5f + g.p("border") * 0.025f * g.u
            f4("A", g.i("levels").coerceAtLeast(2).toFloat(), bw, g.bounds.width() + g.bounds.height(), g.p("fewer"))
            f4("B", g.p("glitter")); color4("c1", g.col("metal")); color4("c2", g.col("glint"))
        }, outside = false) { (1.5f + p("border") * 0.025f * u) * 2f },

        EffectType.PUFFY to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float3 nv = nrmAt(x, y, A.x, A.x * 0.6);
    float k = 0.4 + 0.75 * sdiff(nv, A.y); float s = sspec(nv, A.y, A.w) * A.z;
    return o4(mx(c.rgb, c.rgb * k + s, amt), c.a);""", HELP) { g ->
            f4("A", 3f + g.p("bevel") * 0.4f * g.rad, lightDeg(g), 1.7f * g.p("shine"), 25f * g.p("gloss"))
        }, outside = false, soft = { puffSoft() }) { capOf(3f + p("bevel") * 0.4f * rad) },

        EffectType.WET_GLOSS to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float3 nv = nrmAt(x, y, A.z, A.z);
    float3 v = sat(c.rgb * 0.88, 1.15);
    float gs = sspec(nv, B.x, 40.0) * B.y;
    float s = A.x;
    float ix = floor(x / s); float gy = y / s;
    float off = sp == 0.0 ? 0.0 : fract(sp * t + ghash(ix, 0.0, 5.0));
    if (B.z > 0.5 && sp != 0.0) off = 1.0 - off;
    float yy = gy - off; float iy = floor(yy);
    if (ghash(ix, iy, 6.0) < A.y) {
        float dx = fract(x / s) - 0.3 - 0.4 * ghash(ix, iy, 7.0); float dy = fract(yy) - 0.5;
        float rr = 0.12 + 0.12 * ghash(ix, iy, 8.0);
        float dd = sqrt(dx * dx + dy * dy * 0.8);
        if (dd < rr) {
            float k = dd / rr;
            float hl = (dx + dy < -rr * 0.5 && k > 0.4 && k < 0.8) ? 0.5 : 0.0;
            float rim = k > 0.85 ? -0.25 : 0.12 * (dy / rr);
            v = clamp(v + rim + hl, 0.0, 1.0);
        }
    }
    return o4(v + gs, c.a);""", HELP) { g ->
            f4("A", (0.03f + g.p("size") * 0.1f) * g.u, g.p("drops"), 2f + 0.03f * g.u)
            f4("B", g.p("light"), g.p("shine"), g.i("dir").toFloat())
        }, outside = false) { capOf(2f + 0.03f * u) },

        EffectType.SOAP_BUBBLE to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float hg = hbl(x, y, A.x);
    float rim = 1.0 - hg;
    float3 irid = hsv2rgb(hg * A.z + 0.4 * gnoise(x / u * 4.0, y / u * 4.0, 0.0) - sp * t, 0.55, 1.0);
    float3 nv = nrmAt(x, y, A.x, A.x * 0.5);
    float s = sspec(nv, -130.0, 40.0);
    float3 body = mix(mix(c.rgb, float3(1.0), 0.2), irid, clamp(0.35 + 0.5 * rim, 0.0, 1.0));
    float a = c.a * clamp((1.0 - A.y) + A.y * (0.15 + 0.85 * rim * rim) + s, 0.0, 1.0);
    return o4(body + s, a);""", HELP) { g ->
            f4("A", 2f + 0.5f * g.rad, g.p("clear"), 1.5f * g.p("bands"))
        }, outside = false) { capOf(2f + 0.5f * rad) },

        EffectType.POWER_AURA to DistPort(Port("""
    float4 s = float4(content.eval(p));
    if (s.a * 255.0 >= 127.5) return half4(0);
    float d = dist(x, y);
    if (d > A.x * 2.5) return half4(0);
    float col0 = floor(x / A.y);
    float streak = 0.5 + 0.5 * sin(T * (y / A.z + sp * t + ghash(col0, 0.0, 0.0)));
    float k = exp(-d / A.x) * (B.x + B.y * streak * streak) * amt;
    if (k < 0.02) return half4(0);
    return o4(mix(c1.rgb, c2.rgb, exp(-d / (A.x * 0.2)) * 0.7), k);""", "uniform float4 c1;\nuniform float4 c2;\n") { g ->
            f4("A", 2f + g.p("size") * 0.12f * g.u, 0.012f * g.u * g.p("streak"), 0.12f * g.u * g.p("stretch"))
            f4("B", g.p("fill"), 0.65f - (g.p("fill") - 0.35f))
            color4("c1", g.col("color")); color4("c2", g.col("core"))
        }, outside = true) { (2f + p("size") * 0.12f * u) * 3f },

        EffectType.RAINBOW_GLOW to DistPort(Port("""
    float4 s = float4(content.eval(p));
    if (s.a * 255.0 >= 127.5) return half4(0);
    float d = dist(x, y);
    float k = exp(-d / A.x) * amt;
    if (k < 0.02) return half4(0);
    float hue = turnsOf(y - ctr.y, x - ctr.x) * A.y + sp * t;
    if (A.z > 0.5) return o4(mix(c1.rgb, c2.rgb, 0.5 - 0.5 * cos(T * hue)), k);
    return o4(hsv2rgb(hue, 0.85, 1.0), k);""", "uniform float4 c1;\nuniform float4 c2;\n") { g ->
            f4("A", 1f + g.p("size") * 0.08f * g.u, g.i("bands").toFloat(), if (g.i("mode") == 1) 1f else 0f)
            color4("c1", g.col("a")); color4("c2", g.col("b"))
        }, outside = true) { (1f + p("size") * 0.08f * u) * 4f },
    )
}
