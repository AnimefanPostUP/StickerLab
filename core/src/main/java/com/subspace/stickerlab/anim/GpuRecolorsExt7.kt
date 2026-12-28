package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

/** Ports for [GpuRecolors] of the camera / reaction / meme recolors of `ext/Mixed1Fx.kt`; the CPU kernels are the reference. */
object GpuRecolorsExt7 {
    private fun rc(body: String, uniforms: String = "", set: RuntimeShader.(Gx) -> Unit = {}) =
        Port(body, GpuRecolorsMore.HELP + uniforms, set)

    /** The message's rows (5 bits each), 7 per character, up to 9 characters. */
    private const val YD = "uniform float4 tcol;\nuniform float4 bandC;\nuniform float gly[63];\n"

    val RECOLORS: Map<EffectType, Port> = mapOf(
        EffectType.FILTER_SPIN to rc("""
    float q = cos(A.x + ((x - ctr.x) * B.x + (y - ctr.y) * B.y) / rad * A.y * 0.5);
    float pol = A.z * q * q;
    float3 v = c.rgb;
    float mx = max(v.r, max(v.g, v.b)); float mn = min(v.r, min(v.g, v.b)); float l = lum(v);
    float glare = sm(0.6, 0.95, l) * (1.0 - (mx - mn));
    float bl = clamp((v.b - v.r) * 2.5, 0.0, 1.0) * A.w;
    float k1 = 1.0 - glare * pol * 0.35 - bl * pol * 0.3 - pol * B.z;
    float sk = 1.0 + pol * 0.5 + bl * pol * 0.4;
    return float4(clamp((l + (v - l) * sk) * k1, 0.0, 1.0), c.a);""") { g ->
            val a = Math.toRadians(g.p("angle").toDouble()).toFloat()
            f4("B", cos(a), sin(a), g.p("dark") * 0.6f)
            f4("A", PIF * g.n * g.t, g.p("spread") * 1.5f, g.amt, g.p("sky"))
        },
        EffectType.ND_FADE to rc("""
    float d = ((x - ctr.x) * A.x - (y - ctr.y) * A.y) / rad;
    if (B.y > 1.5) d = length(float2(x - ctr.x, y - ctr.y)) / rad * 2.0 - 1.0; else if (B.y > 0.5) d = abs(d) * 2.0 - 1.0;
    float cover = sm(A.z - A.w, A.z + A.w, d);
    float gn = exp(-B.x * cover);
    return float4(clamp(c.rgb * gn * float3(1.0 + 0.03 * cover, 1.0, 1.0 - 0.03 * cover) + tint.rgb * (1.0 - gn), 0.0, 1.0), c.a);""", "uniform float4 tint;\n") { g ->
            val a = Math.toRadians(g.p("angle").toDouble()).toFloat()
            f4("A", sin(a), cos(a), if (g.sp == 0) 0f else 0.45f * g.osc(g.n), 0.05f + g.p("soft") * 1.2f)
            f4("B", g.p("stops") * 0.6931472f, g.i("shape").toFloat())
            color4("tint", g.col("tint"))
        },
        EffectType.TIMELAPSE_RAMP to rc("""
    float li = sm(0.72, 0.95, lum(c.rgb)) * A.w;
    float g2 = mix(A.x, 1.05, li);
    float3 v = c.rgb * g2 * B.xyz + float3(li * 0.1, 0.0, -li * 0.1);
    float ll = lum(v);
    float st = 0.0;
    if (C.x > 0.0) {
        float gx = floor(x / C.y); float gy = floor(y / C.y); float h1 = ghash(gx, gy, 11.0);
        float dx = x + 0.5 - (gx + 0.2 + 0.6 * ghash(gx, gy, 12.0)) * C.y; float dy = y + 0.5 - (gy + 0.2 + 0.6 * ghash(gx, gy, 13.0)) * C.y;
        if (h1 > 0.45) st = C.x * h1 * (1.0 - sm(0.3, 1.0, length(float2(dx, dy)) / (C.y * 0.2)));
    }
    return float4(clamp(ll + (v - ll) * B.w + st, 0.0, 1.0), c.a);""") { g ->
            val ph = g.fr(g.t * g.n); val d0 = 0.5f - 0.5f * cos(TAU * ph); val d = g.lerp(d0, g.sm(0.2f, 0.8f, d0), g.p("sharp"))
            val q = M1_NIGHTS[g.i("night").coerceIn(0, 2)]
            f4("C", g.p("stars") * d, max(4f, g.u * 0.045f))
            val warmK = 4f * d * (1f - d) * g.p("warm"); val blue = d * d * g.amt
            f4("A", 1f - d * g.amt * 0.78f, warmK, blue, g.p("lights") * d)
            f4("B", 1f + 0.25f * warmK + q[0] * blue, 1f + 0.05f * warmK + q[1] * blue, 1f - 0.35f * warmK + q[2] * blue, 1f - 0.4f * blue)
        },
        EffectType.PHOTO_BURST_FLASH to rc("""
    float qx = (x - bnd.x) / max(bnd.z - bnd.x, 1.0); float qy = (y - bnd.y) / max(bnd.w - bnd.y, 1.0);
    float yy = qy;
    if (B.x > 3.5) { yy = length(float2(2.0 * qx - 1.0, 2.0 * qy - 1.0)) * 0.7071; if (A.x < 1.5) yy = 1.0 - yy; }
    else if (B.x > 2.5) yy = 1.0 - qx;
    else if (B.x > 1.5) yy = 1.0 - qy;
    else if (B.x > 0.5) yy = qx;
    float m = A.x < 0.5 ? 0.0 : (A.x < 1.5 ? 1.0 - sm(A.y - 0.02, A.y + 0.02, yy) : sm(A.y - 0.02, A.y + 0.02, yy));
    float3 v = c.rgb * (1.0 - m * A.z * 0.92);
    float l = lum(v);
    v = mix(v, float3(l), A.w * 0.3);
    v = v * (1.0 + A.w * 1.5 * flashC.rgb) + A.w * 0.35 * flashC.rgb;
    return float4(clamp(v, 0.0, 1.0), c.a);""", "uniform float4 flashC;\n") { g ->
            val f0 = g.fr(g.t * g.n)
            val mode = if (f0 < 0.08f) 1 else if (f0 < 0.16f) 2 else 0
            val e = if (mode == 1) f0 / 0.08f else (f0 - 0.08f) / 0.08f
            val fl = if (f0 >= 0.16f) g.amt * exp(-(f0 - 0.16f) * 14f) else 0f
            f4("A", mode.toFloat(), e, g.p("blade"), fl)
            f4("B", g.i("dir").toFloat())
            color4("flashC", g.col("flash"))
        },
        EffectType.DEAD_INSIDE to rc("""
    float l = lum(c.rgb);
    float3 v = mix(c.rgb, float3(l), A.x * 0.92);
    v = (0.5 + (v - 0.5) * B.w) * 0.94 * C.y;
    float nx = x / A.z; float ny = y / A.z;
    float nz = A.w < 0.5 ? gnoise(nx, ny, 3.0) : gnoise(nx + cos(T * B.z * t), ny + sin(T * B.z * t), 3.0);
    float low = clamp((y - B.x) / B.y, 0.0, 1.0);
    if (C.x > 1.5) low = 0.75; else if (C.x > 0.5) low = 1.0 - low;
    float fw = A.y * (0.25 + 0.75 * low) * (0.5 + 0.5 * nz) * 0.7;
    return float4(clamp(mix(v, fogc.rgb, fw), 0.0, 1.0), c.a);""", "uniform float4 fogc;\n") { g ->
            val k = if (g.sp == 0) 1f else 0.65f + 0.35f * g.pulse(g.n)
            val drain = g.amt * k
            f4("A", drain, g.p("fog") * k, max(2f, g.u * 0.12f * g.p("size")), if (g.sp == 0) 0f else 1f)
            f4("C", g.i("from").toFloat(), 1f - 0.7f * g.p("dark") * k)
            f4("B", g.bounds.top, max(1f, g.bounds.height()), g.n.toFloat(), 1f - 0.35f * drain)
            color4("fogc", g.col("fog"))
        },
        EffectType.YOU_DIED to rc("""
    float dx = (x + 0.5 - ctr.x) / (rad * 1.5); float dy = (y + 0.5 - ctr.y) / (rad * 1.5);
    float vd = sm(0.2, 1.3, sqrt(dx * dx + dy * dy));
    float dark = A.x * (0.35 + 0.65 * vd);
    float band = (1.0 - sm(B.y * 0.35, B.y * 0.6, abs(y + 0.5 - C.z))) * B.z;
    float l = lum(c.rgb);
    float3 v = mix(c.rgb, float3(l), C.x * 0.5) * ((1.0 - dark) * (1.0 - band)) + bandC.rgb * band;
    if (B.w > 0.5 && A.y > 0.0) {
        float gx = (x + 0.5 - A.w) / A.z; float gy = (y + 0.5 - B.x) / A.z;
        if (gx >= 0.0 && gx < C.y && gy >= 0.0 && gy < 7.0) {
            float ci = floor(gx / 6.0); float cc = floor(gx) - ci * 6.0; float row = floor(gy);
            if (cc < 4.5) {
                float idx = ci * 7.0 + row;
                float bits = 0.0;
                for (int i = 0; i < 63; i++) { if (float(i) == idx) bits = gly[i]; }
                if (mod(floor(bits / exp2(4.0 - cc)), 2.0) > 0.5) v = mix(v, tcol.rgb, A.y);
            }
        }
    }
    return float4(clamp(v, 0.0, 1.0), c.a);""", YD) { g ->
            val ph = g.fr(g.t * g.n)
            val out = 1f - g.sm(0.88f, 1f, ph)
            val env = g.sm(0f, 0.45f, ph) * out; val envT = g.sm(0.2f, 0.7f, ph) * out
            val show = g.i("showText") != 0
            val textW = max(8f, g.bounds.width() * (0.45f + 0.5f * g.p("size"))); val text = g.m1Text; val cells = text.size * 6f - 1f; val cell = textW / cells
            val ty = g.cy + g.p("pos") * g.bounds.height() * 0.5f
            f4("A", env * g.amt, envT, cell, g.cx - textW / 2f)
            f4("B", ty - 3.5f * cell, cell * 7f * 1.6f, if (show) env * 0.55f * g.amt else 0f, if (show) 1f else 0f)
            f4("C", env, cells, ty)
            color4("bandC", g.col("band"))
            color4("tcol", g.col("color"))
            setFloatUniform("gly", FloatArray(63) { m1Row(text, it / 7, it % 7).toFloat() })
        },
        EffectType.BACKROOMS_HUM to rc("""
    float fl0 = 0.55 + (lum(c.rgb) - 0.5) * 0.55;
    float m = 0.35 + 0.85 * fl0;
    float fx0 = fract(x / A.y); float fy0 = fract(y / (A.y * 1.5));
    float stripe = 1.0 - sm(0.02, 0.06, min(fx0, 1.0 - fx0));
    float dd = abs(fx0 - 0.5) + abs(fy0 - 0.5);
    float ring = 1.0 - sm(0.02, 0.06, abs(dd - 0.22));
    float vv = fract(fy0 + abs(fx0 - 0.5));
    float pt = B.x < 0.5 ? max(stripe * 0.7, ring) : (B.x < 1.5 ? stripe : (B.x < 2.5 ? ring : 1.0 - sm(0.05, 0.12, min(vv, 1.0 - vv))));
    float dx = (x + 0.5 - ctr.x) / rad; float dy = (y + 0.5 - ctr.y) / rad;
    float q = A.x * (1.0 - A.z * pt) * (1.0 - B.y * sm(0.15, 1.1, dx * dx + dy * dy));
    return float4(clamp(mix(c.rgb, tint.rgb * m, A.w) * q, 0.0, 1.0), c.a);""", "uniform float4 tint;\n") { g ->
            val k = if (g.sp == 0) 0 else g.step(g.n)
            val fl = if (g.sp == 0) 1f else 1f - 0.06f * g.amt * g.hash(k, 1) - (if (g.hash(k, 2) > 0.9f) 0.08f * g.amt else 0f)
            f4("A", fl, max(4f, g.u * (0.03f + 0.08f * g.p("size"))), g.p("wall") * g.amt * 0.14f, g.amt * 0.85f)
            f4("B", g.i("print").toFloat(), g.p("vig") * 0.85f)
            color4("tint", g.col("tint"))
        },
        EffectType.LIMINAL_FLUORESCENT to rc("""
    float l = lum(c.rgb);
    float q = C.z > 1.5 ? clamp((x - bnd.x) / max(bnd.z - bnd.x, 1.0), 0.0, 1.0) : clamp((y - C.x) / C.y, 0.0, 1.0);
    if ((C.z > 0.5 && C.z < 1.5) || C.z > 2.5) q = 1.0 - q;
    float tube = C.w > 0.5 ? (1.0 - sm(0.08, 0.2, abs(fract(q * C.w) - 0.5))) * 0.4 * A.y : 0.0;
    float light = (1.08 - 0.25 * q * A.y + tube) * A.x;
    float3 v = A.z + mix(c.rgb, float3(l), 0.35 * A.y) * (1.0 - A.z);
    return float4(clamp(v * B.xyz * light, 0.0, 1.0), c.a);""") { g ->
            val k = if (g.sp == 0) 0 else g.step(g.n); val fk = if (g.sp == 0) 0f else g.p("flicker")
            val fl = (1f - fk * 0.07f * g.hash(k, 1)) * (if (g.hash(k, 3) > 0.93f) 1f - 0.35f * fk else 1f)
            val a0 = g.amt; val tc = g.col("tint")
            f4("A", fl, a0, 0.06f * a0)
            f4("B", g.lerp(1f, g.rf(tc) * 1.1f, a0 * 0.7f), g.lerp(1f, g.gf(tc) * 1.1f, a0 * 0.7f), g.lerp(1f, g.bf(tc) * 1.1f, a0 * 0.7f))
            f4("C", g.bounds.top, max(1f, g.bounds.height()), g.i("dir").toFloat(), g.i("tubes").toFloat())
        },
    )
}
