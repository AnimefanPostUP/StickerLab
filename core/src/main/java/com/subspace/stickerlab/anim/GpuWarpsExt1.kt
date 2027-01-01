package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * Warp ports (same body format as [GpuWarps]) of the drop-in effects of `ext/Distort1Fx.kt`.
 * `bnd` = the layer's bounds (left, top, right, bottom), `ctr` = the anchor.
 */
object GpuWarpsExt1 {
    private fun bw(g: Gx) = g.bounds.width().coerceAtLeast(1f)
    private fun bh(g: Gx) = g.bounds.height().coerceAtLeast(1f)
    private fun dist1Bump(q: Float, c: Float, wd: Float): Float {
        val d = kotlin.math.abs(q - c)
        if (d >= wd) return 0f
        val k = cos(PIF * 0.5f * d / wd)
        return k * k
    }

    val PORTS: Map<EffectType, Port> = mapOf(
        EffectType.STANDING_WAVE to Port("""
    float s = sin(PI * A.z * (x - bnd.x) / A.x);
    o.y = y - A.w * s * B.x;
    o.w = 0.12 * amt * s * B.x;""") { g ->
            f4("A", bw(g), g.bounds.left, g.i("nodes").coerceAtLeast(1).toFloat(), g.amt * 0.12f * g.u)
            f4("B", sin(TAU * g.sp * g.t))
        },
        EffectType.CROSS_RIPPLE to Port("""
    o.x = x + A.y * sin(T * (y / A.x + sp * t));
    o.y = y + A.z * sin(T * (x / A.x - sp * t));""") { g ->
            val a = g.amt * 0.05f * g.u; val bal = g.p("balance")
            f4("A", ((0.15f + g.p("size") * 1.2f) * g.u).coerceAtLeast(2f), a * min(1f, 1f - bal), a * min(1f, 1f + bal))
        },
        EffectType.DIAGONAL_SWELL to Port("""
    float d = ((x - bnd.x) / A.x + (y - bnd.y) / A.y) * 0.5;
    float s = sin(T * (A.z * d - sp * t));
    o.xy = float2(x + A.w * s, y + A.w * s);
    o.w = 0.15 * amt * cos(T * (A.z * d - sp * t));""") { g ->
            f4("A", bw(g), bh(g), g.i("waves").coerceAtLeast(1).toFloat(), g.amt * 0.08f * g.u)
        },
        EffectType.CONCENTRIC_PULSE to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = shapeLen(dx, dy, A.z);
    if (r > 0.01) { float d = A.y * (1.0 - A.w * clamp(r / B.y, 0.0, 1.0)) * sin(T * (r / A.x - B.x * sp * t)); o.xy = ctr + float2(dx, dy) * (r + d) / r; }""") { g ->
            f4("A", ((0.1f + g.p("size")) * g.rad * 0.8f).coerceAtLeast(2f), g.amt * 0.06f * g.u, g.i("shape").toFloat(), g.p("fade"))
            f4("B", if (g.i("dir") == 1) -1f else 1f, g.rad * 1.3f)
        },
        EffectType.DROPLET_IMPACT to Port("""
    float dx = x - B.x; float dy = y - B.y; float r = shapeLen(dx, dy, B.w);
    if (r > 0.01) {
        float d = 0.0; float light = 0.0; float less = 1.0;
        for (int k = 0; k < 4; k++) {
            if (float(k) >= B.z) break;
            float e = (r - A.y + float(k) * 2.6 * A.z) / A.z;
            float env = exp(-e * e);
            d += A.w * env * cos(e * 2.2) * less;
            light += 0.2 * amt * env * (1.0 - A.x) * sin(e * 2.2) * less;
            less *= 0.7;
        }
        o.xy = B.xy + float2(dx, dy) * (r + d) / r;
        o.w = light;
    }""") { g ->
            val q = g.fr(g.sp * g.t)
            val hit = g.anchorAt(0.35f, 0.4f)
            f4("A", q, q * g.rad * 2f, ((0.08f + g.p("size") * 0.4f) * g.rad).coerceAtLeast(2f), g.amt * 0.1f * g.u * (1f - q) * (1f - q))
            f4("B", hit.x, hit.y, g.i("rings").coerceIn(1, 4).toFloat(), g.i("shape").toFloat())
        },
        EffectType.RAIN_DIMPLES to Port("""
    float ix = floor(x / A.x); float iy = floor(y / A.x);
    if (A.z < 1.0 && ghash(ix, iy, 4.0) > A.z) return o;
    float px = ghash(ix, iy, 1.0); float py = ghash(ix, iy, 2.0); float ph = ghash(ix, iy, 3.0);
    float q = fract(sp * t + ph);
    float dx = x - (ix + 0.2 + 0.6 * px) * A.x; float dy = y - (iy + 0.2 + 0.6 * py) * A.x;
    float r = shapeLen(dx, dy, A.w);
    float rr = q * A.x * 0.55;
    if (r > 0.01 && r < A.x * 0.6) {
        float e = (r - rr) / (A.x * 0.12);
        float env = exp(-e * e) * (1.0 - q);
        float d = A.y * env * cos(e * 2.0);
        o.xy = float2(x + dx / r * d, y + dy / r * d);
        o.w = 0.18 * amt * env * sin(e * 2.0);
    }""") { g ->
            f4("A", ((0.12f + g.p("size") * 0.5f) * g.rad).coerceAtLeast(4f), g.amt * 0.06f * g.u, g.p("density"), g.i("shape").toFloat())
        },
        EffectType.HEATWAVE_V to Port("""
    float k = clamp((y - bnd.y) / A.z, 0.0, 1.0);
    float low = B.x < 0.5 ? 0.5 + 0.5 * k : (B.x < 1.5 ? 1.0 - 0.5 * k : 1.0);
    float s = sin(T * (y / A.x + sp * t)) + 0.5 * sin(T * (y * 1.7 / A.x + 2.0 * sp * t) + A.w + x * 0.01);
    o.x = x + A.y * low * s;""") { g ->
            f4("A", ((0.06f + (1f - g.p("size")) * 0.4f) * g.u).coerceAtLeast(2f), g.amt * 0.03f * g.u, bh(g), g.hash(3, 5) * TAU)
            f4("B", g.i("from").toFloat())
        },
        EffectType.SEASICK_SWAY to Port("""
    float dx = (x - ctr.x) / A.z; float dy = (y - ctr.y) / (2.0 - A.z);
    o.xy = ctr + float2(dx * A.x - dy * A.y, dx * A.y + dy * A.x - A.w);""") { g ->
            val ang = g.amt * 0.18f * sin(TAU * g.sp * g.t)
            f4("A", cos(-ang), sin(-ang), 1f + g.amt * 0.08f * g.p("stretch") * cos(TAU * 2 * g.sp * g.t), g.p("bob") * 0.12f * g.u * cos(TAU * g.sp * g.t))
        },
        EffectType.JELLYFISH_PULSE to Port("""
    float k = clamp((y - bnd.y) / A.x, 0.0, 1.0);
    float sx = 1.0 + amt * 0.3 * (1.0 - 0.5 * k) * sin(T * (sp * t - k * A.y));
    o.x = ctr.x + (x - ctr.x) / sx;
    o.x += A.z * 0.15 * u * k * k * sin(T * (sp * t - 0.5 * k));
    o.y = y - A.w * amt * 0.05 * u * sin(T * (sp * t - k * A.y));""") { g -> f4("A", bh(g), g.i("waves").toFloat(), g.p("tail"), g.p("lift")) },
        EffectType.TIDAL_PULL to Port("""
    float proj = ((x - ctr.x) * A.x + (y - ctr.y) * A.y) / rad;
    float wgt = mix(clamp(0.5 + 0.5 * proj, 0.1, 1.2), 1.0, A.w);
    o.xy = float2(x - A.x * A.z * wgt, y - A.y * A.z * wgt);""") { g ->
            val ar = Math.toRadians(g.p("angle").toDouble()).toFloat()
            f4("A", cos(ar), sin(ar), g.amt * 0.35f * g.rad * d1Tide(g), g.p("even"))
        },
        EffectType.CORNER_FLUTTER to Port("""
    float xn = clamp((x - bnd.x) / A.x, 0.0, 1.0); float yn = clamp((y - bnd.y) / A.y, 0.0, 1.0);
    float wgt = xn * xn * (0.4 + 0.6 * abs(2.0 * yn - 1.0));
    float ph = T * (sp * t - A.z * xn);
    o.y = y - amt * 0.14 * u * wgt * sin(ph);
    o.x = x - amt * 0.05 * u * wgt * sin(2.0 * ph + yn * 2.0);
    o.w = 0.2 * amt * wgt * cos(ph);""") { g -> f4("A", bw(g), bh(g), g.p("waves")) },
        EffectType.RIBBON_TWIST to Port("""
    float xn = (x - bnd.x) / A.x;
    float th = amt * 1.3 * sin(T * (A.y * xn * 0.5 + sp * t));
    float c = cos(th);
    if (abs(c) < 0.2) c = c < 0.0 ? -0.2 : 0.2;
    o.y = ctr.y + (y - ctr.y) / c;
    o.w = 0.3 * (abs(c) - 1.0) * amt + (c < 0.0 ? -0.15 : 0.0);""") { g ->
            f4("A", bw(g), g.i("twists").coerceAtLeast(1).toFloat())
        },
        EffectType.SINE_SHEAR_STACK to Port("""
    float b = floor(clamp((y - bnd.y) / A.x, 0.0, 0.9999) * A.y);
    float ph = A.w < 0.5 ? ghash(b, 7.0, 0.0) : (A.w < 1.5 ? b / A.y : mod(b, 2.0) * 0.5);
    o.x = x + A.z * sin(T * (sp * t + ph));""") { g ->
            f4("A", bh(g), g.i("bands").coerceAtLeast(1).toFloat(), g.amt * 0.15f * g.u, g.i("order").toFloat())
        },
        EffectType.ZIPPER_WAVE to Port("""
    float r = floor((y - bnd.y) / A.x);
    o.x = x + (mod(r, 2.0) < 0.5 ? A.y : -A.y) * A.z * (1.0 - A.w * (1.0 - clamp((y - bnd.y) / B.x, 0.0, 1.0)));""") { g ->
            f4("A", ((0.04f + g.p("size") * 0.3f) * g.u).coerceAtLeast(2f), g.amt * 0.15f * g.u, sin(TAU * g.sp * g.t), g.p("grow"))
            f4("B", bh(g))
        },
        EffectType.ACCORDION_FOLD to Port("""
    float xn = (x - bnd.x) / A.x;
    float s = sin(T * xn * A.y);
    o.x = x + amt * 0.35 * A.x / A.y / T * s * A.z;
    o.w = 0.2 * amt * cos(T * xn * A.y) * A.z;""") { g ->
            f4("A", bw(g), g.i("folds").coerceAtLeast(1).toFloat(), sin(TAU * g.sp * g.t))
        },
        EffectType.HEARTBEAT_THROB to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float r1 = shapeLen(dx, dy, A.z) / (rad * A.y); float r2 = r1 * r1;
    float s = 1.0 + A.x * exp(-r2);
    o.xy = ctr + float2(dx, dy) / s;""") { g ->
            val q = g.fr(g.sp * g.t)
            val env = dist1Bump(q, 0.15f, 0.12f) + g.p("second") * dist1Bump(q, 0.38f, 0.12f)
            f4("A", g.amt * 0.25f * env, g.p("reach"), g.i("shape").toFloat())
        },
        EffectType.PINCUSHION_PULSE to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float r1 = shapeLen(dx, dy, A.w) / A.y; float rn2 = r1 * r1;
    float f = max(0.2, 1.0 + A.x * rn2);
    if (A.z < 1.5) o.x = ctr.x + dx * f;
    if (A.z < 0.5 || A.z > 1.5) o.y = ctr.y + dy * f;""") { g ->
            f4("A", g.amt * 0.5f * sin(TAU * g.sp * g.t), g.rad * 1.2f, g.i("axis").toFloat(), g.i("shape").toFloat())
        },
        EffectType.MOUSTACHE_DISTORT to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float rn2 = (dx * dx + dy * dy) / (A.z * A.z);
    float f = max(0.2, 1.0 + A.x * 0.5 * rn2 + A.y * 0.5 * rn2 * rn2 * 2.0);
    if (A.w < 1.5) o.x = ctr.x + dx * f;
    if (A.w < 0.5 || A.w > 1.5) o.y = ctr.y + dy * f;""") { g ->
            val k1 = -g.amt * (0.7f + 0.3f * sin(TAU * g.sp * g.t))
            f4("A", k1, -k1 * 0.9f * (0.8f + 0.2f * cos(TAU * g.sp * g.t)) * g.p("back"), g.rad * 1.2f, g.i("axis").toFloat())
        },
        EffectType.TILTSHIFT_SQUASH to Port("""
    float dy = y - ctr.y;
    float w = 1.0 - smoothstep(A.x * 0.7, A.x * 1.3, abs(dy));
    o.y = y - dy * A.y * w;
    o.w = -0.1 * A.y * w;""") { g ->
            f4("A", ((0.1f + g.p("size") * 0.7f) * g.rad).coerceAtLeast(2f), g.amt * 0.5f * g.pulse() * (if (g.i("flip") == 1) -1f else 1f))
        },
        EffectType.FISHEYE_ROAM to Port("""
    float dx = x - A.x; float dy = y - A.y;
    float r1 = shapeLen(dx, dy, B.x) / A.z; float r2 = r1 * r1;
    if (r2 < 1.0) {
        float s = 1.0 + A.w * (1.0 - r2);
        o.xy = float2(A.x + dx / s, A.y + dy / s);
        o.w = 0.15 * amt * (1.0 - r2) - 0.1 * amt * r2 * r2;
    }""") { g ->
            val at = TAU * g.sp * g.t; val route = g.i("route"); val pk = g.p("path")
            f4("A", g.cx + g.bounds.width() * 0.3f * pk * roamX(route, at), g.cy + g.bounds.height() * 0.25f * pk * roamY(route, at),
                ((0.15f + g.p("size") * 0.8f) * g.rad).coerceAtLeast(2f), g.amt * 1.2f)
            f4("B", g.i("shape").toFloat())
        },
    )
}
