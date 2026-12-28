package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuBatch10.HELP
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.sin

/** The ports of `ext/Batch10BFx.kt`; the uniforms hold the values of each effect's b10... function. */
internal object GpuBatch10_B {
    private fun port(body: String, colors: List<String> = emptyList(), decl: String = "", v: Gx.() -> FloatArray): Port =
        GpuBatch1.port(body, colors, HELP + decl, v)

    val PASS: Map<EffectType, Port> = mapOf(
        EffectType.SLOWMO_SMEAR to Port("""
    float px = x + 0.5; float py = y + 0.5;
    float4 acc = float4(0.0);
    for (int j = 1; j < 16; j++) acc += pm(smp(px - off[j].x, py - off[j].y)) * ((1.0 - float(j) / 17.0) / 8.0);
    float ta = min(1.0, acc.a * 1.3) * strength * 0.9;
    float k = acc.a > 1e-4 ? ta / acc.a : 0.0;
    float4 s = smp(px - off[0].x, py - off[0].y);
    float al = s.a * (1.0 - 0.12 * strength);
    return out4(s.rgb * al + acc.rgb * k * c_color.rgb * (1.0 - al), al + ta * (1.0 - al));""", "uniform float4 c_color;\nuniform float2 off[16];\nuniform float strength;\n" + HELP) { g ->
            val v = g.b10Slowmo()
            setFloatUniform("off", v.copyOf(32))
            setFloatUniform("strength", v[32])
            color4("c_color", g.col("color"))
        },

        EffectType.BULLET_FREEZE to port("""
    float px = x + 0.5; float py = y + 0.5;
    float al0 = (px - A.x) * A.z + (py - A.y) * A.w;
    float ac = -(px - A.x) * A.w + (py - A.y) * A.z;
    float e = B.y; float wd = C.x;
    float2 o = float2(0.0); float light = 0.0;
    for (int j = 0; j < 5; j++) {
        float fj = float(j);
        if (fj >= C.z) break;
        float ex = (al0 - (B.x - e * (0.11 + 0.17 * fj))) * 3.0;
        float len = max(1e-3, length(float2(ex, ac)));
        float dd = (len - e * (0.15 + 0.085 * fj)) / (wd * 1.8);
        if (abs(dd) > 2.5) continue;
        float band = exp(-dd * dd) * (1.0 - fj / 6.0) * B.z;
        float push = band * B.w * e * 0.06 * (dd < 0.0 ? -1.0 : 1.0);
        o += float2(ex, ac) / len * push;
        light += band;
    }
    float4 s = smp(px - o.x * A.z + o.y * A.w, py - o.x * A.w - o.y * A.z);
    float l = lum(s.rgb); float fz = C.y * B.z;
    float3 c = mix(s.rgb, float3(l * 0.75 + 0.05, l * 0.9 + 0.08, l * 1.1 + 0.14), fz) * s.a;
    float a = s.a;
    float li = clamp(light * 0.6 * B.w, 0.0, 1.0);
    c = c * (1.0 - li) + c_color.rgb * li; a = a + li * (1.0 - a);
    float du = al0 - B.x;
    float hf = e * 0.07 * C.w; float rr = e * 0.038 * C.w;
    float taper = du > 0.0 ? rr * sqrt(max(0.0, 1.0 - du / (hf * 1.4))) : rr;
    float cov = clamp(min(taper - abs(ac), min(du + hf, hf * 1.4 - du)) + 0.5, 0.0, 1.0) * B.z;
    if (cov > 0.0) {
        float shade = 0.75 - ac / rr * 0.35;
        float band = du < -hf * 0.55 ? 0.6 : 1.0;
        c = c * (1.0 - cov) + clamp(float3(0.95, 0.7, 0.28) * shade * band, 0.0, 1.0) * cov;
        a = a + cov * (1.0 - a);
    }
    return out4(c, a);""", listOf("color")) { b10Bullet() },

        EffectType.REVERSE_ECHO to Port("""
    float px = x + 0.5; float py = y + 0.5;
    float stripe = fract(py / A.z + A.w) < 0.3 ? B.x : 1.0;
    float4 o = float4(0.0);
    for (int j = 0; j < 4; j++) {
        float4 g = ghosts[j];
        if (g.w <= 0.0) continue;
        float2 d = float2(px, py) - ctr - A.xy * g.z;
        float4 c = smp(ctr.x + d.x * g.x - d.y * g.y, ctr.y + d.x * g.y + d.y * g.x);
        float al = c.a * g.w * stripe;
        if (al <= 0.0) continue;
        float3 col = mix(clamp(c_color.rgb * (0.45 + 0.75 * lum(c.rgb)), 0.0, 1.0), c.rgb, B.y);
        o = float4(col * al + o.rgb * (1.0 - al), al + o.a * (1.0 - al));
    }
    float4 s = here(p);
    s.a *= B.z;
    return out4(s.rgb * s.a + o.rgb * (1.0 - s.a), s.a + o.a * (1.0 - s.a));""", "uniform float4 c_color;\nuniform float4 ghosts[4];\n" + HELP) { g ->
            val v = g.b10Echo()
            // per ghost: the inverse turn and scale (cos, sin), the shift, the opacity
            val u = FloatArray(16)
            for (j in 0 until 4) {
                u[j * 4] = cos(-v[j * 4 + 1]) / v[j * 4]; u[j * 4 + 1] = sin(-v[j * 4 + 1]) / v[j * 4]
                u[j * 4 + 2] = v[j * 4 + 2]; u[j * 4 + 3] = v[j * 4 + 3]
            }
            setFloatUniform("ghosts", u)
            f4("A", v[16], v[17], v[18], v[19]); f4("B", v[20], v[21], if (g.own(0)) 1f else 0f, 0f)
            color4("c_color", g.col("color"))
        },

        EffectType.DIOPTER_BLUR to port("""
    float px = x + 0.5; float py = y + 0.5;
    float d = (px - A.x) * A.z + (py - A.y) * A.w - B.x;
    if (C.x > 1.5) d = C.y - abs(d);
    else if (C.x > 0.5) d = abs(d) - C.y;
    float wt = sm(-B.y, B.y, d);
    float seam = max(0.0, 1.0 - abs(d) / (B.y * 1.5));
    float rb = B.z * wt;
    float2 gh = A.zw * (B.z * seam * 1.3);
    float4 acc = float4(0.0);
    for (int i = 0; i < 24; i++) {
        float rr = sqrt((float(i) + 0.5) / 24.0) * rb; float an = float(i) * 2.399963;
        float k = mod(float(i), 4.0) < 0.5 ? 1.0 : 0.0;
        acc += pm(cs(px + cos(an) * rr + gh.x * k, py + sin(an) * rr + gh.y * k)) / 24.0;
    }
    if (acc.a <= 0.002) return half4(0);
    float shine = seam * seam * 0.2 * B.w;
    return out4(acc.rgb + shine * (float3(acc.a) - acc.rgb), acc.a);""") { b10Diopter() },

        EffectType.SHOCK_JAW_DROP to Port("""
    float px = x + 0.5; float py = y + 0.5;
    float sx = px - A.y; float sy = py;
    if (py > A.z) {
        sy = A.z + (py - A.z) / (1.0 + A.x);
        float k = clamp((sy - A.z) / (B.w * 0.45), 0.0, 1.0);
        sx = ctr.x + (sx - ctr.x) * (1.0 + 0.3 * A.x * sin(PI * min(1.0, k * 0.8)));
    }
    float4 s = smp(sx, sy);
    float d = 1e9;
    for (int j = 0; j < 12; j++) {
        float2 a = seg[j].xy; float2 b = seg[j].zw - a;
        float k = clamp(dot(float2(px, py) - a, b) / max(1e-3, dot(b, b)), 0.0, 1.0);
        float2 q = float2(px, py) - a - b * k;
        d = min(d, dot(q, q));
    }
    float ln = clamp(B.z - sqrt(d) + 0.5, 0.0, 1.0) * B.x;
    if (s.a <= 0.0 && ln <= 0.0) return half4(0);
    return out4(s.rgb * s.a * (1.0 - ln) + c_color.rgb * ln, s.a + ln * (1.0 - s.a));""", "uniform float4 c_color;\nuniform float4 seg[12];\n" + HELP) { g ->
            val v = g.b10Jaw()
            val e = v[3]
            val seg = FloatArray(48)
            for (j in 0 until 12) {
                val a = g.b10JawAngle(j)
                val jit = g.hash(j, v[5].toInt())
                val r0 = e * (0.6f + 0.06f * jit); val r1 = r0 + e * (0.1f + 0.1f * g.hash(j, 3)) * v[4] * v[8]
                seg[j * 4] = g.cx + cos(a) * r0; seg[j * 4 + 1] = g.cy + sin(a) * r0
                seg[j * 4 + 2] = g.cx + cos(a) * r1; seg[j * 4 + 3] = g.cy + sin(a) * r1
            }
            setFloatUniform("seg", seg)
            f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[5], v[6], v[7])
            color4("c_color", g.col("color"))
        },

        EffectType.RAGE_VEINS to port("""
    float px = x + 0.5; float py = y + 0.5;
    float4 s = here(p);
    float tint = A.w * (1.0 - 0.55 * clamp((py - bnd.y) / B.w, 0.0, 1.0));
    float3 c = mix(s.rgb, c_color.rgb * (0.5 + 0.55 * lum(s.rgb)), tint) * s.a;
    float a = s.a;
    float pr = C.z;
    float pd = 1e9;
    for (int side = 0; side < 2; side++) {
        float sg = side == 0 ? -1.0 : 1.0;
        float2 q = float2(px - (side == 0 ? bnd.x - C.x : bnd.z + C.x), py - C.y);
        float d0 = length(q) - pr;
        float d1 = length(q - float2(sg * pr, -pr * 0.45)) - pr * 0.75;
        float d2 = length(q - float2(sg * pr * 0.8, pr * 0.6)) - pr * 0.6;
        pd = min(pd, min(d0, min(d1, d2)));
    }
    float ln = max(1.0, pr * 0.16);
    float pc = clamp(0.5 - pd + ln, 0.0, 1.0) * C.w;
    if (pc > 0.0) {
        float white = clamp(0.5 - pd, 0.0, 1.0);
        c = c * (1.0 - pc) + mix(float3(0.5, 0.45, 0.5), float3(0.97, 0.95, 0.96), white) * pc;
        a = a + pc * (1.0 - a);
    }
    for (int m = 0; m < 2; m++) {
        float3 v = m == 0 ? A.xyz : B.xyz;
        float d = vein(px, py, v.x, v.y, v.z);
        if (d > v.z) continue;
        float edge = clamp(v.z * 0.29 - d + 0.5, 0.0, 1.0);
        if (edge <= 0.0) continue;
        float core = clamp(v.z * 0.17 - d + 0.5, 0.0, 1.0);
        c = c * (1.0 - edge) + mix(float3(1.0, 0.92, 0.9), float3(0.85, 0.04, 0.08), core) * edge;
        a = a + edge * (1.0 - a);
    }
    return out4(c, a);""", listOf("color"), """
float vein(float px, float py, float x, float y, float s) {
    float qx = abs(px - x) - s; float qy = abs(py - y) - s;
    if (qx > s * 0.2 || qy > s * 0.2) return 1e9;
    float d = abs(length(float2(min(qx, 0.0), min(qy, 0.0))) - s * 0.74);
    float o = max(max(qx, qy), 0.0);
    return sqrt(d * d + o * o);
}
""") { b10Rage() },

        EffectType.LOVESTRUCK_BOUNCE to Port("""
    float px = x + 0.5; float py = y + 0.5;
    float mid = (bnd.x + bnd.z) * 0.5; float foot = bnd.w;
    float4 s = smp(mid + (px - mid) / (1.0 + A.y), foot - (foot - (py + A.x)) / (1.0 - A.y));
    float3 c = s.rgb * s.a; float a = s.a;
    for (int k = 0; k < 7; k++) {
        float4 g = hearts[k];
        if (g.w <= 0.0 || g.z <= 0.0) continue;
        float hx = (px - g.x) / g.z; float hy = (g.y - py) / g.z;
        if (abs(hx) > 0.9 || hy < -0.3 || hy > 1.4) continue;
        float d = heartD(hx, hy) * g.z;
        float ln = max(1.0, g.z * 0.09);
        float cov = clamp(0.5 - d + ln, 0.0, 1.0) * g.w;
        if (cov <= 0.0) continue;
        float inner = clamp(0.5 - d, 0.0, 1.0);
        float2 gl = float2(hx + 0.28, hy - 0.8);
        float glint = dot(gl, gl) < 0.014 ? 0.7 : 0.0;
        c = c * (1.0 - cov) + mix(float3(1.0), mix(c_color.rgb, float3(1.0), glint), inner) * cov;
        a = a + cov * (1.0 - a);
    }
    return out4(c, a);""", "uniform float4 c_color;\nuniform float4 hearts[7];\n" + HELP + """
float heartD(float x0, float y) {
    float x = abs(x0);
    if (x + y > 1.0) return length(float2(x - 0.25, y - 0.75)) - 0.35355;
    float h = 0.5 * max(x + y, 0.0);
    float d = min(x * x + (y - 1.0) * (y - 1.0), (x - h) * (x - h) + (y - h) * (y - h));
    return sqrt(d) * sign(x - y);
}
""") { g ->
            val v = g.b10Love()
            f4("A", v[0], v[1])
            setFloatUniform("hearts", v.copyOfRange(4, 32))
            color4("c_color", g.col("color"))
        },
    )
}
