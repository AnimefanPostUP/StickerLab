package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** Ports for [GpuRecolors] of the sensor looks and retro palettes of `ext/Filter2Fx.kt` (and the seam warp: [WARPS]). */
object GpuRecolorsExt4 {
    private fun rc(body: String, uniforms: String = "", set: RuntimeShader.(Gx) -> Unit = {}) = Port(body, GpuRecolorsMore.HELP + uniforms, set)

    private val NES_PAL = intArrayOf(
        0x545454, 0x001E74, 0x081090, 0x300088, 0x440064, 0x5C0030, 0x540400, 0x3C1800, 0x202A00, 0x083A00, 0x004000, 0x003C00, 0x00323C, 0x000000,
        0x989698, 0x084CC4, 0x3032EC, 0x5C1EE4, 0x8814B0, 0xA01464, 0x982220, 0x783C00, 0x545A00, 0x287200, 0x087C00, 0x007628, 0x006678,
        0xECEEEC, 0x4C9AEC, 0x787CEC, 0xB062EC, 0xE454EC, 0xEC58B4, 0xEC6A64, 0xD48820, 0xA0AA00, 0x74C400, 0x4CD020, 0x38CC6C, 0x38B4CC, 0x3C3C3C,
        0xA8CCEC, 0xBCBCEC, 0xD4B2EC, 0xECAEEC, 0xECAED4, 0xECB4B0, 0xE4C490, 0xCCD278, 0xB4DE78, 0xA8E290, 0x98E2B4, 0xA0D6E4, 0xA0A2A0,
    )
    private val C64_PAL = intArrayOf(
        0x000000, 0xFFFFFF, 0x68372B, 0x70A4B2, 0x6F3D86, 0x588D43, 0x352879, 0xB8C76F,
        0x6F4F25, 0x433900, 0x9A6759, 0x444444, 0x6C6C6C, 0x9AD284, 0x6C5EB5, 0x959595,
    )

    private fun palette(pal: IntArray) = rc("""
    float d = 0.0;
    if (A.x > 0.0) {
        float bx = mod(floor(x / B.x), 4.0); float by = mod(floor(y / B.x), 4.0);
        float bayer = (4.0 * mod(2.0 * mod(bx, 2.0) + 3.0 * mod(by, 2.0), 4.0) + mod(2.0 * mod(floor(bx / 2.0), 2.0) + 3.0 * mod(floor(by / 2.0), 2.0), 4.0) + 0.5) / 16.0;
        d = (bayer - 0.5) * A.x;
    }
    float3 v0 = floor(c.rgb * 255.0 + 0.5);
    if (B.y != 0.0 || B.z != 1.0) { float l0 = lum(v0); v0 = l0 + (v0 - l0) * B.z + B.y; }
    float3 v = clamp(floor(v0 + d), 0.0, 255.0);
    v = floor((v * 31.0 + 127.0) / 255.0);
    v = floor((v * 255.0 + 15.0) / 31.0);
    float best = 1e9; float3 bc = float3(0.0);
    for (int i = 0; i < ${pal.size}; i++) {
        float3 p = pal[i].rgb - v;
        float dd = 2.0 * p.x * p.x + 4.0 * p.y * p.y + 3.0 * p.z * p.z;
        if (dd < best) { best = dd; bc = pal[i].rgb; }
    }
    return A.y >= 0.999 ? float4(bc / 255.0, c.a) : mixRgb(c, bc / 255.0, A.y);""", "uniform float4 pal[${pal.size}];\n") { g ->
        setFloatUniform("pal", FloatArray(pal.size * 4) { i -> val c = pal[i / 4]; when (i % 4) { 0 -> ((c shr 16) and 0xFF).toFloat(); 1 -> ((c shr 8) and 0xFF).toFloat(); 2 -> (c and 0xFF).toFloat(); else -> 255f } })
        f4("A", g.p("dither") * 56f, g.amt)
        f4("B", (1 + (g.p("size") * 0.02f * g.u).toInt()).toFloat(), g.p("bright") * 90f, g.p("sat"))
    }

    val RECOLORS: Map<EffectType, Port> = mapOf(
        EffectType.LOW_LIGHT_GRAIN to rc("""
    float gx = floor(x / (A.x * B.x)); float gy = floor(y / (A.x * B.y));
    float dk = 1.0 - lum(c.rgb); float wgt = A.w * dk * sqrt(dk) * 0.7;
    wgt += (A.w * 0.7 - wgt) * B.z;
    float nl = ghash(gx, gy, A.y * 7.0 + 1.0) - 0.5;
    float3 nn = float3(ghash(gx, gy, A.y * 7.0 + 2.0), ghash(gx, gy, A.y * 7.0 + 3.0), ghash(gx, gy, A.y * 7.0 + 4.0)) - 0.5;
    return float4(c.rgb + wgt * (nl * (1.0 - A.z) + nn * A.z), c.a);""") { g ->
            f4("A", max(1, ((0.0015f + g.p("size") * 0.008f) * g.u).toInt()).toFloat(), (if (g.sp == 0) 0 else g.step(g.n)).toFloat(), g.p("color"), g.amt)
            f4("B", if (g.i("shape") == 1) 6f else 1f, if (g.i("shape") == 2) 6f else 1f, g.p("bright"))
        },
        EffectType.HOT_PIXEL_FIELD to rc("""
    float gx = floor(x / A.x); float gy = floor(y / A.x);
    float dl = (B.z > 0.0 && ghash(gx, 0.0, 7.0) < B.z) ? A.w * 0.12 : A.w;
    float4 base = float4(c.rgb * dl, c.a);
    if (ghash(gx, gy, 0.0) < A.z) {
        float br = B.x > 0.5 ? 1.0 : 0.3 + 0.7 * ghash(gx, gy, 10.0 + A.y);
        float on = B.x > 0.5 ? 1.0 : (ghash(gx, gy, 20.0 + A.y) > 0.8 ? 0.15 : 1.0);
        float hh = ghash(gx, gy, 5.0);
        float3 hc = B.y < 0.5 ? hotC.rgb : (B.y < 1.5 ? hsv2rgb(min(floor(hh * 3.0), 2.0) / 3.0, 0.95, 1.0) : hsv2rgb(hh, 0.9, 1.0));
        return mixRgb(base, hc, br * on);
    }
    return base;""", "uniform float4 hotC;\n") { g ->
            f4("A", max(1, ((0.002f + g.p("size") * 0.01f) * g.u).toInt()).toFloat(), (if (g.sp == 0) 0 else g.step(g.n)).toFloat(), g.p("density") * 0.012f, 1f - g.amt * 0.7f)
            f4("B", b(g.sp == 0), g.i("colors").toFloat(), g.p("lines") * 0.12f)
            color4("hotC", g.col("hot"))
        },
        EffectType.ROLLING_BANDING to rc("""
    float qy = (y - A.w) / A.y; float qx = (x - B.x) / A.z;
    float v = C.x > 0.5 ? qx * A.x - sp * t + qy * B.z : qy * A.x - sp * t + qx * B.z;
    float bb = 0.5 + 0.5 * cos(T * v);
    float dk = sm(0.5 - B.y, 0.5 + B.y, bb);
    return float4(mix(c.rgb, bandC.rgb, B.w * dk * 0.85), c.a);""", "uniform float4 bandC;\n") { g ->
            f4("A", g.i("bands").toFloat(), max(1f, g.bounds.height()), max(1f, g.bounds.width()), g.bounds.top)
            f4("B", g.bounds.left, 0.02f + g.p("soft") * 0.48f, g.p("tilt"), g.amt)
            f4("C", b(g.i("dir") == 1))
            color4("bandC", g.col("band"))
        },
        EffectType.SENSOR_DUST to rc("""
    float dk = 0.0;
    for (int k = 0; k < 30; k++) {
        if (float(k) >= A.x) break;
        float4 d = dust[k];
        float dx = x - d.x; float dy = y - d.y; float lim = d.z * 1.1;
        if (dx * dx + dy * dy < lim * lim) {
            float2 q = float2(dx, dy);
            if (A.w > 1.5) { float2 cs = dustT[k].xy; q = float2(dx * cs.x + dy * cs.y, (dy * cs.x - dx * cs.y) * 6.0); }
            float dd = length(q) / d.z;
            float v = (1.0 - sm(A.y, 1.05, dd)) * d.w;
            if (A.w > 0.5 && A.w < 1.5) v *= sm(0.3, 0.75, dd) * 1.6;
            if (v > dk) dk = v;
        }
    }
    if (dk <= 0.0) return c;
    return float4(mix(c.rgb, dustC.rgb, A.z * min(dk, 1.0) * (0.25 + 0.75 * lum(c.rgb))), c.a);""", "uniform float4 dust[30];\nuniform float4 dustT[30];\nuniform float4 dustC;\n") { g ->
            val cnt = g.i("count").coerceIn(1, 30)
            val a = FloatArray(120); val at = FloatArray(120)
            for (k in 0 until cnt) {
                a[k * 4] = g.bounds.left + g.hash(k, 1) * g.bounds.width(); a[k * 4 + 1] = g.bounds.top + g.hash(k, 2) * g.bounds.height()
                a[k * 4 + 2] = max(2f, g.u * (0.01f + g.p("size") * 0.05f) * (0.4f + 0.6f * g.hash(k, 3))); a[k * 4 + 3] = 0.4f + 0.6f * g.hash(k, 4)
                at[k * 4] = cos(PIF * g.hash(k, 5)); at[k * 4 + 1] = sin(PIF * g.hash(k, 5))
            }
            setFloatUniform("dust", a); setFloatUniform("dustT", at); color4("dustC", g.col("dust"))
            f4("A", cnt.toFloat(), 1f - g.p("soft") * 0.9f, g.amt, g.i("kind").toFloat())
        },
        EffectType.LENS_CAP_PEEK to rc("""
    if (A.z < 1.0) return c;
    float cover = 1.0 - sm(A.z - A.w, A.z + A.w, length(float2(x - A.x, y - A.y)));
    if (cover <= 0.0) return c;
    return float4(mix(c.rgb, capC.rgb, cover * B.x), c.a);""", "uniform float4 capC;\n") { g ->
            val from = g.capAt(g.i("corner")); val px = from[0]; val py = from[1]
            val diag = sqrt(g.bounds.width() * g.bounds.width() + g.bounds.height() * g.bounds.height())
            val rr = diag * (0.15f + g.p("size") * 0.85f) * (if (g.sp == 0) 1f else g.pulse(g.n))
            f4("A", px, py, rr, max(1f, rr * (0.02f + g.p("soft") * 0.3f)))
            f4("B", g.amt)
            color4("capC", g.col("cap"))
        },
        EffectType.FLASH_FALLOFF to rc("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float fall = exp(-(dx * dx + dy * dy) * A.x * 1.5);
    float gain = mix(1.0 - A.y * A.z * 0.8, 1.0 + 0.5 * A.z, fall);
    float flt = (1.0 - fall) * A.z * 0.5; float l = lum(c.rgb);
    return float4(mix(c.rgb, float3(l), flt) * gain * float3(1.0, 1.0, 1.0 + 0.04 * fall) * (1.0 + (flashC.rgb - 1.0) * fall * A.z), c.a);""", "uniform float4 flashC;\n") { g ->
            val r0 = max(1f, g.rad * (0.4f + g.p("size") * 1.2f))
            f4("A", 1f / (r0 * r0), g.p("bg"), g.amt * (if (g.sp == 0) 1f else if (g.i("timing") == 1) g.flashPop(g.fr(g.n * g.t)) else g.pulse(g.n)))
            color4("flashC", g.col("flash"))
        },
        EffectType.BURST_TINT to rc("""
    return float4(c.rgb * A.xyz, c.a);""") { g ->
            val ph = g.burstShot(); val tk = F2_TINTS[g.i("colors").coerceIn(0, 2)]
            val gain = Math.pow(2.0, (ph * g.p("stops")).toDouble()).toFloat()
            f4("A", gain * (1f + tk[0] * g.p("tint") * ph), gain * (1f + tk[1] * g.p("tint") * ph), gain * (1f + tk[2] * g.p("tint") * ph))
        },
        EffectType.TIMELAPSE_FLICKER to rc("""
    float gg = max(0.0, A.x + A.y * ((B.y > 0.5 ? (x - bnd.x) / max(bnd.z - bnd.x, 1.0) : (y - A.w) / B.x) - 0.5) * 2.0);
    return float4(c.r * gg * (1.0 + A.z), c.g * gg, c.b * gg * (1.0 - A.z), c.a);""") { g ->
            val k = g.step(g.n)
            f4("A", 1f + g.amt * (g.hash(k, 1) - 0.5f) * 1.4f, (g.hash(k, 2) - 0.5f) * 2f * g.p("tilt") * g.amt, (g.hash(k, 3) - 0.5f) * g.p("color") * g.amt, g.bounds.top)
            f4("B", max(1f, g.bounds.height()), b(g.i("dir") == 1))
        },
        EffectType.NES_PALETTE to palette(NES_PAL),
        EffectType.C64_PALETTE to palette(C64_PAL),
    )

    val WARPS: Map<EffectType, Port> = mapOf(
        EffectType.PANORAMA_SEAM to Port("""
    float q = B.y > 0.5 ? y : x;
    if (q > A.x) { o.x = x - A.y; o.y = y - A.z; o.w = A.w * 0.5; } else o.w = -A.w * 0.5;
    if (abs(q - A.x) < B.x) o.w -= B.z;""") { g ->
            val lvl = g.i("dir") == 1
            val k = if (g.sp == 0) 1f else g.pulse(g.n)
            val d1 = g.p("offset") * g.u * 0.01f * k; val d2 = g.p("offset") * g.u * 0.04f * k
            f4("A", if (lvl) g.bounds.top + g.bounds.height() * g.p("seam") else g.bounds.left + g.bounds.width() * g.p("seam"), if (lvl) d2 else d1, if (lvl) d1 else d2, g.p("expo") * 0.25f * k)
            f4("B", max(1f, g.u * 0.0025f), b(lvl), if (g.i("line") != 0) 0.15f else 0f)
        },
    )
}
