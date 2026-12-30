package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuBatch10.HELP
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType

/** The ports of `ext/Batch10AFx.kt`; A, B, C hold the values of each effect's b10... function. */
internal object GpuBatch10_A {
    private fun port(body: String, colors: List<String> = emptyList(), v: Gx.() -> FloatArray): Port =
        GpuBatch1.port(body, colors, HELP, v)

    val PASS: Map<EffectType, Port> = mapOf(
        EffectType.PROMIST_BLOOM to port("""
    float4 s = here(p);
    float4 acc = float4(0.0);
    for (int i = 0; i < 28; i++) {
        float rr = sqrt((float(i) + 0.5) / 28.0) * A.x; float an = float(i) * 2.399963;
        float4 c = smp(x + 0.5 + cos(an) * rr * B.x, y + 0.5 + sin(an) * rr * B.y);
        acc += pm(c) * (0.12 + 0.88 * sm(0.35 + A.w, 0.95 + A.w, lum(c.rgb)));
    }
    float3 g = acc.rgb * (A.y * 0.9 / 28.0) * c_color.rgb;
    float ga = max(g.r, max(g.g, g.b));
    if (s.a <= 0.0 && ga <= 0.002) return half4(0);
    float lf = A.z * 0.32;
    float3 pre = (s.rgb * (1.0 - lf) + lf * c_color.rgb * 0.85) * s.a;
    return out4(pre + g * (1.0 - pre), s.a + ga * (1.0 - s.a));""", listOf("color")) { b10Mist() },

        EffectType.VINTAGE_SWIRL to port("""
    float dx = x + 0.5 - A.x; float dy = y + 0.5 - A.y;
    float r = length(float2(dx, dy)) / A.z;
    float wt = sm(B.x, B.x + 0.6, r);
    float4 acc = float4(0.0);
    float soft = A.z * 0.075 * wt * B.y;
    for (int i = 0; i < 16; i++) {
        float a = A.w * wt * ((float(i) / 15.0 - 0.5) * 0.8 + 0.25 * wt);
        float rr = sqrt((float(i) + 0.5) / 16.0) * soft; float an = float(i) * 2.399963;
        float ca = cos(a); float sa = sin(a);
        acc += pm(cs(A.x + dx * ca - dy * sa + cos(an) * rr, A.y + dx * sa + dy * ca + sin(an) * rr)) / 16.0;
    }
    if (acc.a <= 0.002) return half4(0);
    float vig = 1.0 - 0.4 * B.w * sm(0.45, 1.15, r);
    float3 c = acc.rgb / acc.a;
    c = mix(c, c * float3(1.04, 0.98, 0.84) + float3(0.05, 0.03, 0.03), B.z) * vig;
    return o4(c, acc.a);""") { b10Swirl() },

        EffectType.CHROMA_EDGE_PULL to port("""
    float px = x + 0.5; float py = y + 0.5;
    float2 d = float2(px - A.x, py - A.y);
    float len = max(1e-3, length(d));
    float r = max(0.0, min(1.6, len / A.z) - B.x);
    float2 dir = d / len;
    if (B.z > 2.5) dir = float2(-dir.y, dir.x);
    else if (B.z > 1.5) dir = float2(0.0, 1.0);
    else if (B.z > 0.5) dir = float2(1.0, 0.0);
    float2 o = dir * (A.z * A.w * (B.y + 0.085 * r * r));
    float4 g = here(p);
    float4 r1 = pm(cs(px - o.x, py - o.y)); float4 r2 = pm(cs(px - o.x * 0.6, py - o.y * 0.6));
    float4 b1 = pm(cs(px + o.x, py + o.y)); float4 b2 = pm(cs(px + o.x * 0.6, py + o.y * 0.6));
    float al = max(g.a, max((r1.a + r2.a) * 0.5, (b1.a + b2.a) * 0.5));
    return out4(float3((r1.r + r2.r) * 0.5, g.g * g.a, (b1.b + b2.b) * 0.5), al);""") { b10Chroma() },

        EffectType.FOCUS_HUNTING to port("""
    float bx = A.x + (x + 0.5 - A.x) / A.w; float by = A.y + (y + 0.5 - A.y) / A.w;
    float4 acc = float4(0.0); float ws = 0.0;
    for (int i = 0; i < 24; i++) {
        float rr = mix(sqrt((float(i) + 0.5) / 24.0), 1.0, B.z) * A.z; float an = float(i) * 2.399963;
        float4 c = cs(bx + cos(an) * rr * B.x, by + sin(an) * rr * B.y);
        float wt = 1.0 + 2.5 * sm(0.7, 1.0, lum(c.rgb));
        acc += pm(c) * wt; ws += wt;
    }
    acc /= ws;
    return out4(acc.rgb, acc.a);""") { b10Hunt() },

        EffectType.IRIS_PULSE to port("""
    float dx = x + 0.5 - A.x; float dy = y + 0.5 - A.y;
    float r = length(float2(dx, dy)) / A.z;
    float rb = B.x * (0.2 + 0.8 * sm(0.1, 0.6, r));
    float4 acc = pm(cs(x + 0.5, y + 0.5));
    for (int i = 0; i < 18; i++) {
        float ring = i < 6 ? 1.0 : 2.0;
        float k = i < 6 ? float(i) : float(i - 6);
        float side = floor(k / ring); float f = (k - side * ring) / ring;
        float a0 = T * side / 6.0; float a1 = T * (side + 1.0) / 6.0;
        float2 q = (float2(cos(a0), sin(a0)) * (1.0 - f) + float2(cos(a1), sin(a1)) * f) * ring / 2.0;
        float2 o = float2(q.x * B.y - q.y * B.z, q.x * B.z + q.y * B.y);
        acc += pm(cs(x + 0.5 + o.x * rb, y + 0.5 + o.y * rb));
    }
    acc /= 19.0;
    if (acc.a <= 0.002) return half4(0);
    float qx = (dx * B.y + dy * B.z) / A.z; float qy = (-dx * B.z + dy * B.y) / A.z;
    float hex = max(abs(qx), max(abs(qx * 0.5 + qy * 0.8660254), abs(qx * 0.5 - qy * 0.8660254)));
    if (C.z > 1.5) hex = max(abs(qx), abs(qy));
    else if (C.z > 0.5) hex = r;
    float lit = A.w * (1.0 - C.y * C.x * sm(B.w, B.w + 0.12, hex));
    return out4(min(float3(acc.a), acc.rgb * lit), acc.a);""") { b10Iris() },

        EffectType.SLOW_SHUTTER_DRAG to port("""
    float4 tr = float4(0.0);
    for (int i = 1; i <= 28; i++) {
        float f = float(i) / 28.0;
        float d = B.z > 0.5 && mod(float(i), 2.0) > 0.5 ? -f : f;
        float bend = sin(PI * f) * B.x;
        float4 c = smp(x + 0.5 - A.x * A.z * d + A.y * bend, y + 0.5 - A.y * A.z * d - A.x * bend);
        if (c.a <= 0.0) continue;
        float k = c.a * sm(A.w, A.w + 0.25, lum(c.rgb)) * (1.0 - B.w * f);
        tr = max(tr, float4(c.rgb * k, k));
    }
    float4 s = here(p);
    if (s.a <= 0.0 && tr.a <= 0.002) return half4(0);
    float3 pre = s.rgb * s.a;
    float k = 0.55 + 0.45 * (1.0 - s.a);
    return out4(pre + tr.rgb * k * (1.0 - pre), s.a + tr.a * (1.0 - s.a));""") { b10Drag() },

        EffectType.REAR_CURTAIN to port("""
    float px = x + 0.5; float py = y + 0.5;
    float4 acc = float4(0.0);
    for (int i = 0; i < 24; i++) {
        float f = float(i) / 23.0;
        float2 o = mix(A.xy, A.zw, f);
        acc += pm(smp(px - o.x, py - o.y)) * ((0.4 + 0.6 * f) / 24.0);
    }
    float ta = min(0.8, acc.a * 1.9) * B.y;
    float k = acc.a > 1e-4 ? ta / acc.a : 0.0;
    float3 trail = acc.rgb * k * mix(float3(1.0), c_color.rgb, B.w);
    float4 s = smp(px - A.z, py - A.w);
    float4 o = float4(mix(s.rgb, c_flash.rgb, B.x * 0.8) * s.a + trail * (1.0 - s.a), s.a + ta * (1.0 - s.a));
    if (B.z > 0.0) o = mix(o, pm(smp(px - A.x, py - A.y)), B.z);
    return out4(o.rgb, o.a);""", listOf("color", "flash")) { b10Rear() },

        EffectType.STROBE_PHOTO to Port("""
    float px = x + 0.5; float py = y + 0.5;
    float4 o = float4(0.0);
    for (int j = 0; j < 8; j++) {
        if (j >= count) break;
        float4 g = copies[j];
        if (g.z <= 0.0) continue;
        float2 q = float2(px - g.x, py - g.y);
        if (B.x > 0.5) {
            float2 m = turns[j];
            q = ctr + float2((q.x - ctr.x) * m.x - (q.y - ctr.y) * m.y, (q.x - ctr.x) * m.y + (q.y - ctr.y) * m.x);
        }
        float4 c = smp(q.x, q.y);
        float al = c.a * g.z;
        if (al <= 0.0) continue;
        float3 col = mix(mix(c.rgb, c_color.rgb, B.y), c_flash.rgb, g.w);
        o = float4(col * al + o.rgb * (1.0 - al), al + o.a * (1.0 - al));
    }
    float4 s = here(p);
    s.a *= B.z;
    return out4(s.rgb * s.a + o.rgb * (1.0 - s.a), s.a + o.a * (1.0 - s.a));""", "uniform float4 c_color;\nuniform float4 c_flash;\nuniform float4 copies[8];\nuniform float2 turns[8];\nuniform int count;\n" + HELP) { g ->
            val v = g.b10Strobe()
            setFloatUniform("copies", v.copyOf(32))
            setIntUniform("count", v[32].toInt())
            setFloatUniform("turns", g.b10StrobeTurn(v[32].toInt()))
            f4("B", if (g.p("turn") != 0f || g.p("grow") != 1f) 1f else 0f, g.p("tint"), if (g.itself) 1f else 0f, 0f)
            color4("c_color", g.col("color")); color4("c_flash", g.col("flash"))
        },
    )
}
