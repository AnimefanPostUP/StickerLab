package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.common
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The generated warps (GenFxWarp, GenFx5) as shaders: one template, a body per effect.
 *
 * A body is `float4 warp(float x, float y)` and gives what the CPU's [WarpFn] writes into
 * `o`: where to take the pixel from (xy), how much of it shows (z, ≤ 0 = nothing) and how much
 * brighter it gets (w, added to the straight color). Settings that are the same for every pixel
 * are computed once in Kotlin, as the CPU version computes them, and passed in A, B and C.
 */
object GpuWarps {
    private const val MAIN = """
half4 main(float2 p) {
    float4 o = warp(p.x - frameOrg.x, p.y - frameOrg.y);
    o.xy += frameOrg;
    if (o.z <= 0.0) return half4(0);
    float4 s = float4(content.eval(o.xy));
    if (s.a < 0.5 / 255.0) return half4(0);
    if (o.w != 0.0) s.rgb = clamp(s.rgb / s.a + o.w, 0.0, 1.0) * s.a;
    return half4(o.z < 1.0 ? s * o.z : s);
}"""

    /** What [warpT] adds to a warp: the place turned around `ctr` (cos, sin in spin.xy), its light scaled (spin.z). */
    private const val TURNED = """
float4 warp(float x, float y) {
    float2 d = float2(x, y) - ctr;
    float4 o = plainWarp(ctr.x + d.x * spin.x + d.y * spin.y, ctr.y - d.x * spin.y + d.y * spin.x);
    d = o.xy - ctr;
    o.xy = ctr + float2(d.x * spin.x - d.y * spin.y, d.x * spin.y + d.y * spin.x);
    o.w *= spin.z;
    return o;
}
"""

    private fun src(type: EffectType, port: Port, turned: Boolean = false): String {
        val arrays = if (type == EffectType.BLOCK_GLITCH) "uniform float4 rects[16];\nuniform float4 offs[16];\n" else ""
        return GpuGen.UNIFORMS + arrays + (if (turned) "uniform float4 spin;\n" else "") + GpuGen.LIB + SHAPE_LEN_AGSL + (if ("goalLen(" in port.body) GOAL_LEN_AGSL else "") +
            "float4 " + (if (turned) "plainWarp" else "warp") + "(float x, float y) {\n    float4 o = float4(x, y, 1.0, 0.0);\n" + port.body + "\n    return o;\n}\n" +
            (if (turned) TURNED else "") + MAIN
    }

    private val PORTS: Map<EffectType, Port> by lazy { BASE + GpuWarpsGen.PORTS + GpuWarpsExt1.PORTS + GpuRecolorsExt4.WARPS + GpuWarpsExt2.PORTS + GpuWarpsExt3.PORTS + GpuRecolorsExt6.WARPS + GpuWarpsExt4.PORTS + GpuWarpsExt5.PORTS + GpuWarpsExt6.PORTS + GpuBatch1.WARPS + GpuBatch2.WARPS + GpuBatch3.WARPS + GpuBatch4.WARPS + GpuBatch5.WARPS + GpuBatch6.WARPS + GpuBatch7.WARPS + GpuBatch8.WARPS + GpuBatch9.WARPS + GpuBatch10.WARPS + GpuBatch11.WARPS + GpuBatch12.WARPS + GpuBatch13.WARPS + GpuWarpsGags.PORTS }

    private val BASE: Map<EffectType, Port> = mapOf(
        // ---- GenFxWarp: distort ----
        EffectType.PINCH_PULSE to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = shapeLen(dx, dy, A.z);
    if (r < A.x && r > 0.01) { float sr = A.x * pow(r / A.x, 1.0 + A.y); float e = 1.0 - r / A.x; o.xy = ctr + (turn(dx, dy, A.w * e * e) - ctr) * sr / r; }""") { g ->
            f4("A", max(2f, g.p("radius") * g.rad), g.amt * (if (g.sp == 0) 1f else sin(TAU * g.sp * g.t)) * 0.85f, g.i("shape").toFloat(), g.p("swirl") * 3f * g.amt * (if (g.sp == 0) 1f else sin(TAU * g.sp * g.t)) * 0.85f)
        },
        EffectType.VORTEX_RINGS to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = shapeLen(dx, dy, A.w);
    if (r < A.y) o.xy = turn(dx, dy, -A.z * sin(T * r / A.x - T * B.x) * (1.0 - r / A.y));""") { g ->
            f4("A", g.p("rings") * g.rad, g.rad * 1.3f, Math.toRadians(g.amt.toDouble()).toFloat() * (if (g.sp == 0) 1f else sin(TAU * g.sp * g.t)), g.i("shape").toFloat())
            f4("B", g.fr((g.i("flow") * g.sp) * g.t))
        },
        EffectType.JELLO to Port("""
    bool upright = A.x < 1.5;
    float away = (A.y - (upright ? y : x)) * A.z;
    float k = clamp(away / A.w, 0.0, 1.5);
    float sway = B.x * k * sin(B.y - k * B.w);
    float from = A.y - A.z * (away / B.z);
    if (upright) { o.x = x - sway; o.y = from; } else { o.y = y - sway; o.x = from; }""") { g ->
            val side = g.i("fixed"); val b = g.bounds
            f4("A", side.toFloat(), when (side) { 1 -> b.top; 2 -> b.left; 3 -> b.right; else -> b.bottom },
                if (side == 0 || side == 3) 1f else -1f, (if (side < 2) b.height() else b.width()).coerceAtLeast(1f))
            f4("B", g.amt * 0.12f * g.u, TAU * g.sp * g.t, 1f + g.amt * 0.05f * sin(TAU * 2 * g.sp * g.t), g.p("lag"))
        },
        EffectType.SQUASH_WAVE to Port("""
    float sc = 1.0 + B.x * sin(T * (((B.y > 0.5 ? x : y) - A.x) / A.y * A.z + A.w));
    if (B.y > 0.5) o.y = ctr.y + (y - ctr.y) / sc; else o.x = ctr.x + (x - ctr.x) / sc;""") { g ->
            val lying = g.i("dir") == 1
            f4("A", if (lying) g.bounds.left else g.bounds.top, (if (lying) g.bounds.width() else g.bounds.height()).coerceAtLeast(1f), g.i("waves").toFloat(), g.sp * g.t)
            f4("B", g.amt * 0.35f, b(lying))
        },
        EffectType.SHOCKWAVE to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = shapeLen(dx, dy, A.z);
    if (r > 0.01) {
        float d = 0.0; float light = 0.0;
        for (int i = 0; i < 4; i++) {
            if (float(i) >= A.x) break;
            float qq = fract(A.w + float(i) / A.x);
            float z = (r - qq * B.x) / A.y; float e = exp(-z * z);
            d += B.y * (1.0 - qq) * e; light += B.z * e * (1.0 - qq) * amt;
        }
        o.xy = ctr + float2(dx, dy) * (r - d) / r; o.w = light;
    }""") { g ->
            f4("A", g.i("rings").coerceIn(1, 4).toFloat(), (0.02f + g.p("width") * 0.15f) * g.u, g.i("shape").toFloat(), g.fr(g.sp * g.t))
            f4("B", g.rad * 2.2f, g.amt * 0.06f * g.u, g.p("flash"))
        },
        EffectType.TAFFY to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float along = dx * B.x + dy * B.y; float across = dy * B.x - dx * B.y;
    float q = along / A.z;
    float na = along / A.x; float nb = across * (1.0 + A.y * exp(-q * q)) + B.z * sin(T * (0.4 * q - B.w));
    o.x = ctr.x + na * B.x - nb * B.y;
    o.y = ctr.y + na * B.y + nb * B.x;""") { g ->
            val k = g.amt * g.pulse()
            val ar = Math.toRadians(g.p("angle").toDouble()); val ca = cos(ar).toFloat(); val sa = sin(ar).toFloat()
            f4("A", 1f + k * 0.6f, k * 0.6f, ((abs(ca) * g.bounds.width() + abs(sa) * g.bounds.height()) * g.p("neck")).coerceAtLeast(1f))
            f4("B", ca, sa, g.p("wave") * 0.12f * g.u, g.sp * g.t)
        },
        EffectType.MAGNIFIER to Port("""
    float dx = x - A.x; float dy = y - A.y; float r = shapeLen(dx, dy, B.x);
    if (r < A.z * B.y) {
        if (r < A.z) { o.xy = A.xy + float2(dx, dy) / A.w; o.w = dx + dy < -A.z * 0.9 ? 0.25 : 0.0; } else o.w = -0.6;
    }""") { g ->
            val (lx, ly) = g.magnifierAt(g.i("path"))
            f4("A", lx, ly, (0.1f + g.p("size") * 0.8f) * g.rad, g.p("zoom"))
            f4("B", g.i("shape").toFloat(), 1f + g.p("rim"))
        },
        EffectType.GLASS_BLOCKS to Port("""
    float s = A.x;
    float shx = (B.x > 0.5 && B.x < 1.5) ? 0.5 * mod(floor(y / s), 2.0) : 0.0;
    float shy = B.x > 1.5 ? 0.5 * mod(floor(x / s), 2.0) : 0.0;
    float ix = floor(x / s - shx); float iy = floor(y / s - shy);
    float lx = x / s - shx - ix - 0.5; float ly = y / s - shy - iy - 0.5;
    float wob = A.z * sin(T * (A.w + ghash(ix, iy, 0.0)));
    o.x = (ix + 0.5 + shx) * s + lx * s * (1.0 - amt * 0.6) + wob;
    o.y = (iy + 0.5 + shy) * s + ly * s * (1.0 - amt * 0.6) - wob;
    o.w = -0.18 * amt * (abs(lx) + abs(ly)) + 0.1 * amt * (-lx - ly);
    if (B.y > 0.0 && max(abs(lx), abs(ly)) > 0.5 - B.y) o.w = -0.45;""") { g ->
            val s = (0.03f + g.p("size") * 0.2f) * g.u
            f4("A", s, 0f, if (g.sp == 0) 0f else 0.08f * s, g.sp * g.t)
            f4("B", g.i("layout").toFloat(), g.p("grout") * 0.15f)
        },
        EffectType.RIBBED_GLASS to Port("""
    float2 axis = float2(1.0, 0.0); float v = x;
    if (A.y > 0.5 && A.y < 1.5) { axis = float2(0.0, 1.0); v = y; }
    else if (A.y > 1.5 && A.y < 2.5) { axis = float2(0.70710678, 0.70710678); v = (x + y) * 0.70710678; }
    else if (A.y > 2.5 && A.y < 3.5) { axis = float2(0.70710678, -0.70710678); v = (x - y) * 0.70710678; }
    else if (A.y > 3.5) { float2 q = float2(x, y) - ctr; float r = max(0.01, length(q)); axis = q / r; v = r; }
    float ph = T * (v / A.x - A.z);
    float d = amt * A.x * 0.6 * sin(ph);
    o.xy += d * axis;
    o.w = A.w * amt * cos(ph);""") { g ->
            f4("A", (0.01f + g.p("rib") * 0.08f) * g.u, g.i("dir").toFloat(), g.sp * g.t, 0.24f * g.p("shine"))
        },
        EffectType.FUNHOUSE to Port("""
    bool side = B.x > 0.5;
    float rel = ((side ? x : y) - A.x) / A.y;
    float sc = 1.0 + amt * 0.6 * (0.5 - clamp(rel, 0.0, 1.0)) * A.z + (B.y < 0.5 ? 0.0 : amt * 0.4 * sin(T * (B.y * rel - B.z)));
    bool inside = rel >= 0.0 && rel <= 1.0;
    float along = inside ? A.x + A.y * pow(rel, A.w) : (side ? x : y);
    if (side) { o.y = ctr.y + (y - ctr.y) / sc; o.x = along; } else { o.x = ctr.x + (x - ctr.x) / sc; o.y = along; }""") { g ->
            val k = if (g.sp == 0) 1f else sin(TAU * g.sp * g.t)
            val side = g.i("dir") == 1
            f4("A", if (side) g.bounds.left else g.bounds.top, (if (side) g.bounds.width() else g.bounds.height()).coerceAtLeast(1f), k, max(0.2f, 1f + g.amt * 0.8f * k))
            f4("B", b(side), g.i("bumps").toFloat(), g.sp * g.t)
        },
        EffectType.SPHERE_SPIN to Port("""
    float rr = A.x;
    float ox = x - ctr.x; float oy = y - ctr.y;
    float dx = ox * B.x + oy * B.y; float dy = oy * B.x - ox * B.y; float r2 = ox * ox + oy * oy;
    if (r2 >= rr * rr) { o.z = 0.0; return o; }
    float zz = sqrt(rr * rr - r2);
    float lon = frontAngle((atan(dx, zz) + A.y) * A.z);
    float lat = asin(clamp(dy / rr, -1.0, 1.0));
    if (A.z > 1.5) lat = frontAngle(lat * A.z);
    float qx = rr * lon / (PI / 2.0); float qy = rr * lat / (PI / 2.0);
    o.x = ctr.x + qx * B.x - qy * B.y; o.y = ctr.y + qx * B.y + qy * B.x;
    o.w = -(1.0 - zz / rr) * 0.6 * amt + (ox + oy < -rr * 0.6 && r2 > rr * rr * 0.2 ? 0.15 * amt : 0.0);""") { g ->
            f4("A", min(g.bounds.width(), g.bounds.height()) * 0.5f * (0.6f + g.p("size") * 0.8f), TAU * g.sp * g.t, g.i("wraps").toFloat())
            val ar = Math.toRadians(g.tiltNow().toDouble())
            f4("B", cos(ar).toFloat(), sin(ar).toFloat())
        },
        EffectType.CYLINDER_SPIN to Port("""
    float rr = A.x; bool lying = A.z > 0.5; float dx = lying ? y - ctr.y : x - ctr.x;
    if (abs(dx) >= rr) { o.z = 0.0; return o; }
    float a = asin(dx / rr);
    float to = rr * frontAngle((a + A.y) * A.w) / (PI / 2.0);
    float by = B.x * (1.0 - cos(a));
    if (lying) { o.y = ctr.y + to; o.x = x + by; } else { o.x = ctr.x + to; o.y = y + by; }
    o.w = -(1.0 - cos(a)) * 0.6 * amt;""") { g ->
            val lying = g.i("axis") == 1
            val rr = (if (lying) g.bounds.height() else g.bounds.width()) * 0.5f * (0.7f + g.p("size") * 0.6f)
            f4("A", rr, TAU * g.sp * g.t, b(lying), g.i("wraps").toFloat())
            f4("B", g.p("bow") * 0.4f * rr)
        },
        EffectType.WAVING_FLAG to Port("""
    bool hung = B.z > 0.5;
    float k = clamp(((hung ? y : x) - A.x) / A.y, 0.0, 1.2);
    float ph = T * (k * A.z - A.w);
    float side = B.x * sin(ph) * k; float along = B.y * cos(ph) * k;
    if (hung) { o.x = x - side; o.y = y - along; } else { o.y = y - side; o.x = x - along; }
    o.w = B.w * amt * cos(ph) * k;""") { g ->
            val pole = g.i("pole"); val hung = pole >= 2
            val from = when (pole) { 1 -> g.bounds.right; 2 -> g.bounds.top; 3 -> g.bounds.bottom; else -> g.bounds.left }
            val len = (if (hung) g.bounds.height() else g.bounds.width()).coerceAtLeast(1f) * (if (pole == 1 || pole == 3) -1f else 1f)
            f4("A", from, len, g.i("waves").toFloat(), g.sp * g.t)
            f4("B", g.amt * 0.06f * g.u, g.amt * 0.01f * g.u, b(hung), 0.4f * g.p("shade"))
        },
        EffectType.SLICE_SHIFT to Port("""
    float k = floor((B.x * x + B.y * y - A.y) / A.x);
    float d = A.z * sin(T * (A.w + k * 0.37)) * ((B.z > 0.5 && mod(k, 2.0) > 0.5) ? -1.0 : 1.0);
    o.x = x - d * B.y; o.y = y - d * -B.x;""") { g ->
            val dir = g.i("dir"); val r2 = 0.70710678f
            val ax = when (dir) { 1 -> 1f; 2 -> r2; 3 -> -r2; else -> 0f }
            val ay = when (dir) { 1 -> 0f; 2, 3 -> r2; else -> 1f }
            val bd = g.bounds
            val span = abs(ax) * bd.width() + abs(ay) * bd.height()
            val from = when (dir) { 1 -> bd.left; 2, 3 -> ax * bd.centerX() + ay * bd.centerY() - span / 2f; else -> bd.top }
            f4("A", (span / g.i("slices").coerceAtLeast(1)).coerceAtLeast(0.01f), from, g.amt * 0.12f * g.u, g.sp * g.t)
            f4("B", ax, ay, b(g.p("alt") > 0.5f))
        },
        EffectType.BUBBLE_LENSES to Port("""
    float s = A.x;
    float iy = floor(y / s); float shx = B.x > 0.5 ? 0.5 * mod(iy, 2.0) : 0.0;
    float ix = floor(x / s - shx);
    float2 cc = float2((ix + 0.5 + shx) * s, (iy + 0.5) * s);
    float dx = x - cc.x; float dy = y - cc.y; float r = length(float2(dx, dy)); float rr = s * 0.48;
    if (r < rr && r > 0.01) {
        float ph = B.y < 0.5 ? ghash(ix, iy, 0.0) : (B.y < 1.5 ? -(cc.x + cc.y) / (s * 8.0) : -length(cc - ctr) / (s * 5.0));
        float k = amt * (A.y < 0.5 ? 1.0 : 0.5 + 0.5 * sin(T * (A.z + ph)));
        float sr = rr * pow(r / rr, 1.0 + k);
        o.xy = cc + float2(dx, dy) * sr / r;
        o.w = r > rr * 0.9 ? -0.25 * k : 0.1 * k * (1.0 - r / rr);
    }""") { g ->
            f4("A", (0.04f + g.p("size") * 0.2f) * g.u, b(g.sp != 0), g.sp * g.t)
            f4("B", g.i("layout").toFloat(), g.i("order").toFloat())
        },
        EffectType.SPIRAL_WARP to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = max(length(float2(dx, dy)), rad * 0.05);
    float bend = A.z < 0.5 ? log(r / rad) : (A.z < 1.5 ? (r / rad - 1.0) * 2.0 : sin(T * r / rad) * 0.6);
    o.xy = turn(dx, dy, -(A.x * bend + A.y));""") { g ->
            f4("A", g.amt * PIF, TAU * g.sp * g.t, g.i("curve").toFloat())
        },
        EffectType.WIND_BLOW to Port("""
    bool upright = B.z < 1.5;
    float a = upright ? y : x;
    float k = pow(clamp((A.x - a) / A.y, 0.0, 1.3), 1.5);
    float flutter = B.w * sin(T * (a / B.y + A.w));
    float d = B.x * k * (A.z + flutter * k);
    if (upright) o.x = x - d; else o.y = y - d;""") { g ->
            val side = g.i("fixed")
            val edge = when (side) { 1 -> g.bounds.top; 2 -> g.bounds.left; 3 -> g.bounds.right; else -> g.bounds.bottom }
            val len = (if (side < 2) g.bounds.height() else g.bounds.width()).coerceAtLeast(1f) * (if (side == 1 || side == 2) -1f else 1f)
            f4("A", edge, len, 0.6f + 0.4f * sin(TAU * g.sp * g.t), 3 * g.sp * g.t)
            f4("B", g.amt * 0.12f * g.u, 0.05f * g.u, side.toFloat(), g.p("flutter"))
        },
        EffectType.QUAKE_SPLIT to Port("""
    bool lying = B.x > 0.5;
    float a = lying ? y : x; float bb = lying ? x : y;
    float crack = (lying ? ctr.y : ctr.x) + A.x * (gnoise(bb / A.z, 0.5, 0.0) - 0.5) * 2.0;
    float side = a < crack ? -1.0 : 1.0;
    float na = a - side * A.y; float nb = bb + side * A.y * 0.6;
    o.xy = lying ? float2(nb, na) : float2(na, nb);
    if (abs(a - crack) < A.y * 1.2) o.w = B.y;""") { g ->
            val off = g.amt * 0.035f * g.u * Math.pow(abs(sin(PIF * g.fr(g.sp * g.t))).toDouble(), 0.5).toFloat()
            val lying = g.i("dir") == 1
            f4("A", (if (lying) g.bounds.height() else g.bounds.width()) * 0.12f * g.p("jag"), off, 0.06f * g.u)
            f4("B", b(lying), g.p("light"))
        },
        EffectType.CRACKED_GLASS to Port("""
    float3 v;
    if (B.y < 0.5) v = vor(x, y, A.x, 0.0);
    else if (B.y > 1.5) {
        float2 g = float2(x, y) / A.x; float2 f = fract(g);
        v = float3(0.0, min(min(f.x, 1.0 - f.x), min(f.y, 1.0 - f.y)), ghash(floor(g.x), floor(g.y), 9.0));
    } else {
        float2 d = float2(x, y) - ctr; float r = length(d);
        float a = (atan(d.y, d.x) / T + 0.5) * 13.0; float ia = min(12.0, floor(a)); float fa = a - ia;
        float q = 1.6 * log(1.0 + r / A.x) + 0.9 * ghash(ia, 5.0, 3.0); float iq = floor(q); float fq = q - iq;
        v = float3(0.0, min(min(fa, 1.0 - fa) * T / 13.0 * r / A.x, min(fq, 1.0 - fq) * (1.0 + r / A.x) / 1.6), ghash(ia, iq, 9.0));
    }
    float id = floor(v.z * 4096.0);
    float wob = A.z < 0.5 ? 1.0 : 0.6 + 0.4 * sin(T * (A.w + v.z));
    float k = A.y * wob;
    o.x = x + (ghash(id, 1.0, 0.0) - 0.5) * k; o.y = y + (ghash(id, 2.0, 0.0) - 0.5) * k;
    o.w = (ghash(id, 3.0, 0.0) - 0.5) * 0.2 * amt + (v.y < 0.025 ? B.x * amt : 0.0);""") { g ->
            f4("A", (0.05f + g.p("size") * 0.3f) * g.u, g.amt * 0.025f * g.u, b(g.sp != 0), g.sp * g.t)
            f4("B", g.p("edges"), g.i("pattern").toFloat())
        },
        EffectType.LINE_BOIL to Port("""
    if (B.x < 1.5) o.x = x + A.y * (gnoise(x / A.x, y / A.x, A.z) - 0.5) * 2.0;
    if (B.x < 0.5 || B.x > 1.5) o.y = y + A.y * (gnoise(x / A.x, y / A.x, A.z + 7.0) - 0.5) * 2.0;
    if (A.w > 0.0) {
        if (B.x < 1.5) o.x += A.w * (gnoise(x * 4.0 / A.x, y * 4.0 / A.x, A.z + 11.0) - 0.5) * 2.0;
        if (B.x < 0.5 || B.x > 1.5) o.y += A.w * (gnoise(x * 4.0 / A.x, y * 4.0 / A.x, A.z + 17.0) - 0.5) * 2.0;
    }""") { g ->
            f4("A", (0.01f + g.p("size") * 0.06f) * g.u, g.amt * 0.006f * g.u, (g.step(g.n) * 31 % 9973).toFloat(), g.p("rough") * g.amt * 0.006f * g.u)
            f4("B", g.i("axis").toFloat())
        },
        EffectType.TILE_SHUFFLE to Port("""
    float nt = A.x;
    float ix = floor((x - B.x) / A.y); float iy = floor((y - B.y) / A.z);
    if (ix < 0.0 || ix >= nt || iy < 0.0 || iy >= nt) return o;
    float k = iy * nt + ix;
    float lx = (x - B.x) / A.y - ix; float ly = (y - B.y) / A.z - iy;
    if (B.w > 0.0 && (min(lx, 1.0 - lx) < B.w / 2.0 || min(ly, 1.0 - ly) < B.w / 2.0)) { o.z = 0.0; return o; }
    if (ghash(k, A.w, 0.0) < amt) {
        float j = clamp(floor(ghash(k, A.w, 2.0) * nt * nt), 0.0, nt * nt - 1.0);
        if (B.z < 0.5) { o.x = x - ix * A.y + mod(j, nt) * A.y; o.y = y - iy * A.z + floor(j / nt) * A.z; }
        else {
            if (B.z < 1.5) lx = 1.0 - lx;
            else if (B.z < 2.5) ly = 1.0 - ly;
            else { float tmp = lx; lx = 1.0 - ly; ly = tmp; }
            o.x = B.x + (mod(j, nt) + lx) * A.y; o.y = B.y + (floor(j / nt) + ly) * A.z;
        }
    }""") { g ->
            val nt = g.i("tiles").coerceAtLeast(2)
            f4("A", nt.toFloat(), g.bounds.width() / nt, g.bounds.height() / nt, g.step(g.n).toFloat())
            f4("B", g.bounds.left, g.bounds.top, g.i("flip").toFloat(), g.p("gap") * 0.2f)
        },
        EffectType.RING_ROTATE to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = shapeLen(dx, dy, B.x);
    if (r < A.x) {
        float k = floor(r / A.x * A.y);
        o.xy = turn(dx, dy, A.w * (A.z > 0.5 && mod(k, 2.0) > 0.5 ? -1.0 : 1.0));
    }""") { g ->
            f4("A", g.p("radius") * g.rad, g.i("rings").coerceAtLeast(2).toFloat(), b(g.p("alt") > 0.5f), -TAU * g.sp * g.t)
            f4("B", g.i("shape").toFloat())
        },
        EffectType.BLOCK_GLITCH to Port("""
    for (int k = 0; k < 16; k++) {
        if (float(k) >= A.x) break;
        float4 rc = rects[k];
        if (x >= rc.x && x < rc.x + rc.z && y >= rc.y && y < rc.y + rc.w) {
            o.xy = float2(x, y) + offs[k].xy; o.w = mod(float(k), 2.0) < 0.5 ? A.y : -A.y;
            break;
        }
    }""") { g ->
            val st = g.step(g.n); val nb = g.i("blocks").coerceIn(1, 16)
            val bw = g.bounds.width(); val bh = g.bounds.height()
            val rects = FloatArray(64); val offs = FloatArray(64)
            val down = g.i("dir") == 1
            for (k in 0 until nb) {
                rects[k * 4] = g.bounds.left + g.hash(st, k, 1) * bw
                rects[k * 4 + 1] = g.bounds.top + g.hash(st, k, 2) * bh
                rects[k * 4 + 2] = (if (down) 0.03f + 0.15f * g.hash(st, k, 4) else 0.1f + 0.4f * g.hash(st, k, 3)) * bw
                rects[k * 4 + 3] = (if (down) 0.1f + 0.4f * g.hash(st, k, 3) else 0.03f + 0.15f * g.hash(st, k, 4)) * bh
                offs[k * 4] = (g.hash(st, k, 5) - 0.5f) * g.amt * (if (down) 0.05f else 0.4f) * bw
                offs[k * 4 + 1] = (g.hash(st, k, 6) - 0.5f) * g.amt * (if (down) 0.4f else 0.05f) * bh
            }
            f4("A", nb.toFloat(), 0.2f * g.p("tint"))
            setFloatUniform("rects", rects)
            setFloatUniform("offs", offs)
        },
        EffectType.V_ROLL to Port("""
    bool side = B.y > 0.5;
    float a = side ? x : y;
    if (a < A.x || a > B.x) return o;
    float q = fract((a - A.x) / A.y * B.z + A.w);
    if (side) o.x = A.x + q * A.y; else o.y = A.x + q * A.y;
    if (q < A.z || q > 1.0 - A.z * 0.3) o.w = -1.0;""") { g ->
            val side = g.i("dir") == 1
            f4("A", if (side) g.bounds.left else g.bounds.top, (if (side) g.bounds.width() else g.bounds.height()).coerceAtLeast(1f), g.amt * 0.06f, g.sp * g.t)
            f4("B", if (side) g.bounds.right else g.bounds.bottom, b(side), g.i("copies").toFloat())
        },
        // ---- GenFxWarp: camera ----
        EffectType.DOLLY_ZOOM to Port("""
    float2 d = float2(x, y) - ctr;
    float s = 1.0 + A.x * pow(shapeLen(d.x, d.y, A.z) / rad, A.y);
    o.xy = ctr + d / s;""") { g ->
            f4("A", g.dollyNow(), g.p("falloff"), g.i("shape").toFloat())
        },
        // ---- GenFx5 ----
        EffectType.CRT_CURVE to Port("""
    float nx = (x - A.x) / A.z; float ny = (y - A.y) / A.w;
    float r2 = nx * nx + ny * ny;
    float f = 1.0 + B.x * r2;
    o.xy = A.xy + float2(nx * A.z, ny * A.w) / f;
    float q = (fract((y - C.x) / C.y - B.w + 1.0) - 0.5) * 8.0;
    float bar = C.z <= 0.0 ? 0.0 : C.z * 0.12 * exp(-q * q);
    o.w = -B.y * (0.5 + 0.5 * sin(PI * y / B.z)) - B.x * r2 * 0.6 * C.w + bar;""") { g ->
            val fr0 = g.frame
            f4("A", fr0.centerX(), fr0.centerY(), (fr0.width() / 2f).coerceAtLeast(1f), (fr0.height() / 2f).coerceAtLeast(1f))
            f4("B", g.amt * 0.25f, g.p("lines") * 0.3f, max(2f, g.u * 0.008f) * g.p("spacing"), g.fr(g.sp * g.t))
            f4("C", fr0.top, fr0.height().coerceAtLeast(1f), if (g.sp != 0) g.p("bar") else 0f, g.p("corners"))
        },
        EffectType.HEX_PIXELATE to Port("""
    float x0 = x; float y0 = y;
    x = x0 * B.x + y0 * B.y; y = y0 * B.x - x0 * B.y;
    float dx = A.x; float dy = A.y;
    float2 a = float2(floor(x / dx) * dx + dx / 2.0, floor(y / dy) * dy + dy / 2.0);
    float2 bb = float2(floor((x - dx / 2.0) / dx) * dx + dx, floor((y - dy / 2.0) / dy) * dy + dy);
    float2 q = float2(x, y);
    float2 g = dot(q - a, q - a) < dot(q - bb, q - bb) ? a : bb;
    if (A.z > 0.5) {
        float row = floor(y / A.w); float wd = A.z > 1.5 && A.z < 2.5 ? A.w * 2.0 : A.w;
        float off = A.z > 1.5 && A.z < 2.5 && mod(row, 2.0) > 0.5 ? wd / 2.0 : 0.0;
        g = float2((floor((x - off) / wd) + 0.5) * wd + off, (row + 0.5) * A.w);
    }
    o.xy = float2(g.x * B.x - g.y * B.y, g.x * B.y + g.y * B.x);""") { g ->
            val r = (1.5f + g.p("size") * 0.05f * g.u) * (if (g.sp == 0) 1f else 1f + 0.3f * g.osc(g.sp))
            val shape = g.i("shape"); val turn = g.p("angle") * PIF / 180f + (if (shape == 3) PIF / 4f else 0f)
            f4("A", r * 1.7320508f, r * 3f, shape.toFloat(), r * 1.8f)
            f4("B", cos(turn), sin(turn))
        },
        EffectType.SCREEN_TEAR to Port("""
    bool up = C.x > 0.5; float v = up ? x : y;
    float s = 0.0;
    if (v > A.x) s += B.x;
    if (v > A.y) s += B.y;
    if (v > A.z) s += B.z;
    if (v > A.w) s += B.w;
    if (up) o.y = y - s; else o.x = x - s;
    if (abs(v - A.x) < 1.0 || abs(v - A.y) < 1.0 || abs(v - A.z) < 1.0 || abs(v - A.w) < 1.0) o.w = 0.25;""") { g ->
            val st = g.step(g.n); val nt = g.i("tears").coerceIn(1, 4)
            val up = g.i("dir") == 1
            f4("C", b(up))
            val ty = FloatArray(4) { if (it < nt) (if (up) g.bounds.left else g.bounds.top) + g.hash(st, it, 1) * (if (up) g.bounds.width() else g.bounds.height()) else 1e9f }
            ty.sort(0, nt)
            val off = FloatArray(4) { if (it < nt) (g.hash(st, it, 2) - 0.5f) * 0.25f * g.u * g.amt else 0f }
            f4("A", ty[0], ty[1], ty[2], ty[3])
            f4("B", off[0], off[1], off[2], off[3])
        },
        EffectType.TWIST_3D to Port("""
    bool level = A.z > 0.5;
    float rel = (level ? x - ctr.x : y - ctr.y) / A.x;
    float ca = cos(A.w < 0.5 ? A.y * rel : (A.w < 1.5 ? amt * PI * sin(T * (B.x * rel - B.y)) : amt * T * B.x * rel + T * B.y));
    if (abs(ca) < 0.06) { o.z = 0.0; return o; }
    if (level) o.y = ctr.y + (y - ctr.y) / ca; else o.x = ctr.x + (x - ctr.x) / ca;
    o.w = -(1.0 - abs(ca)) * 0.45;""") { g ->
            val level = g.i("axis") == 1
            f4("A", (if (level) g.bounds.width() else g.bounds.height()).coerceAtLeast(1f), g.amt * PIF * sin(TAU * g.sp * g.t) * g.p("turns"), b(level), g.i("way").toFloat())
            f4("B", g.p("turns"), g.sp * g.t)
        },
        EffectType.BLACK_HOLE to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = length(float2(dx, dy));
    if (r < A.x && r > 0.01) {
        float k = 1.0 - r / A.x;
        float sc = 1.0 + A.y * 2.0 * k;
        o.xy = ctr + (turn(dx, dy, A.y * 4.0 * k * k * A.z) - ctr) * sc;
        float e = r / A.w; float g = (e - 1.8) * 3.0;
        o.w = -A.y * exp(-e * e) + (B.x > 0.0 ? B.x * A.y * exp(-g * g) : 0.0);
    }""") { g ->
            val rr = g.p("radius") * g.rad * 1.3f
            f4("A", rr, g.amt * g.lerp(g.p("open"), 1f, g.pulse()), g.p("swirl"), max(0.001f, rr * 0.18f * g.p("core")))
            f4("B", g.p("rim"))
        },
        EffectType.PAPER_FOLD to Port("""
    bool stacked = B.z > 0.5;
    float lc = ((stacked ? y : x) - A.y) / A.z;
    if (lc < 0.0 || lc >= A.x) { o.z = 0.0; return o; }
    float k = floor(lc);
    if (stacked) o.y = B.x + lc * B.y; else o.x = B.x + lc * B.y;
    o.w = (mod(k, 2.0) < 0.5 ? 0.2 : -0.3) * A.w * B.w;""") { g ->
            val np = g.i("folds").coerceAtLeast(1); val a = g.amt * g.lerp(g.p("least"), 1f, g.pulse()) * 1.35f; val ca = cos(a)
            val stacked = g.i("axis") == 1
            val bw = (if (stacked) g.bounds.height() else g.bounds.width()).coerceAtLeast(1f); val pw = bw / np
            f4("A", np.toFloat(), (if (stacked) g.cy else g.cx) - bw * ca / 2f, pw * ca, sin(a))
            f4("B", if (stacked) g.bounds.top else g.bounds.left, pw, b(stacked), g.p("shade"))
        },
        EffectType.PIXEL_SCATTER to Port("""
    float ix = floor(x / A.y); float iy = floor(y / A.y);
    float a = T * ghash(ix, iy, 1.0); float h2 = ghash(ix, iy, 2.0);
    float2 d = float2(cos(a), sin(a));
    if (A.w > 0.5 && A.w < 1.5) d = float2(0.0, d.y < 0.0 ? -1.0 : 1.0);
    else if (A.w > 1.5 && A.w < 2.5) d = float2(d.x < 0.0 ? -1.0 : 1.0, 0.0);
    else if (A.w > 2.5) { float2 m = ctr - (float2(ix, iy) + 0.5) * A.y; d = m / max(1.0, length(m)); }
    o.xy += d * A.z * h2;
    o.z = smoothstep(0.0, 0.6, A.x + ghash(ix, iy, 3.0) * 0.3);""") { g ->
            val f = g.rev.first
            f4("A", f, 1f + g.p("size") * 0.05f * g.u, (1f - f) * (1f - f) * g.rad * (0.3f + g.p("spread") * 2f), g.i("way").toFloat())
        },
        EffectType.BEAT_ZOOM to Port("""
    float2 q = float2(x, y) - ctr;
    o.xy = ctr + float2(q.x * A.y - q.y * A.z, q.x * A.z + q.y * A.y) / A.x;""") { g ->
            val v = g.beatNow(); f4("A", v[0], v[1], v[2])
        },
    )

    private val sources = HashMap<EffectType, String>()
    private val turnedSources = HashMap<EffectType, String>()

    private fun canTurn(type: EffectType) = (GenFx.kernel(type) as? GenK.Warp)?.turn

    fun has(type: EffectType) = type in PORTS

    /** Every warp's shader source by name (for [GpuGen.selfCheck]). */
    fun sources(): Map<String, String> = PORTS.entries.associate { (k, v) -> "warp $k" to src(k, v) } +
        PORTS.entries.filter { canTurn(it.key) != null }.associate { (k, v) -> "turned warp $k" to src(k, v, turned = true) }

    /** [type]'s warp as a shader over the layer with [g]'s settings; null = not ported or does not compile. */
    fun shader(type: EffectType, g: Gx): RuntimeShader? {
        val port = PORTS[type] ?: return null
        val turn = canTurn(type)?.invoke(g) ?: 0f
        val shade = if (canTurn(type) != null) g.warpShade() else 1f
        if (turn != 0f || shade != 1f) {
            val full = synchronized(turnedSources) { turnedSources.getOrPut(type) { src(type, port, turned = true) } }
            val box = g.turnedBox(turn); val a = Math.toRadians(turn.toDouble()).toFloat()
            return GpuPorts.make("${type.name.lowercase()} turned", full) { common(box, port); f4("spin", cos(a), sin(a), shade) }
        }
        val src = synchronized(sources) { sources.getOrPut(type) { src(type, port) } }
        return GpuPorts.make(type.name.lowercase(), src) { common(g, port) }
    }
}
