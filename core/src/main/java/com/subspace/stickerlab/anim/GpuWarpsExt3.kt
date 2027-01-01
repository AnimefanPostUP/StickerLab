package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.sin

/**
 * Warp ports (same body format as [GpuWarps]) of the drop-in effects of `ext/Distort3Fx.kt`.
 * `bnd` = the layer's bounds (left, top, right, bottom), `ctr` = the anchor.
 */
object GpuWarpsExt3 {
    private fun bw(g: Gx) = g.bounds.width().coerceAtLeast(1f)
    private fun bh(g: Gx) = g.bounds.height().coerceAtLeast(1f)
    private fun rad(deg: Float) = Math.toRadians(deg.toDouble()).toFloat()

    /** Smoke warp's stream function at ([xs], [ys]) (AGSL expressions); A.zw = the looping offset, B.x = how strong the small curls are. */
    private fun psi(xs: String, ys: String) =
        "(gnoise(($xs) + A.z, ($ys) + A.w, 81.0) + B.x * gnoise(2.0 * ($xs) - A.w, 2.0 * ($ys) + A.z, 82.0))"

    /** Cathedral glass's lump height at ([xs], [ys]); B.xy = the offset. */
    private fun lump(xs: String, ys: String) =
        "(gnoise(($xs) + B.x, ($ys) + B.y, 121.0) + 0.4 * gnoise(($xs) * 2.3 + 3.1, ($ys) * 2.3 + 7.7, 122.0))"

    val PORTS: Map<EffectType, Port> = mapOf(
        EffectType.RUBBER_SHEET to Port("""
    float qx = x - ctr.x - A.x; float qy = y - ctr.y - A.y;
    float wg = exp(-(qx * qx + qy * qy) * A.z);
    qx = x - A.x * wg - ctr.x; qy = y - A.y * wg - ctr.y;
    wg = exp(-(qx * qx + qy * qy) * A.z);
    o.xy = float2(x - A.x * wg, y - A.y * wg);
    o.w = 0.1 * amt * wg * A.w;""") { g ->
            val e = d3RubberE(g.fr(g.sp * g.t), g.p("grab"), g.p("bounces")); val ar = rad(g.p("angle"))
            val dist = g.amt * 0.45f * g.rad * e
            val sg = ((0.15f + g.p("size") * 0.9f) * g.rad).coerceAtLeast(2f)
            f4("A", cos(ar) * dist, sin(ar) * dist, 1f / (sg * sg), e)
        },
        EffectType.PIN_PUCKER to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = length(float2(dx, dy));
    if (r > 0.01 && r < A.y) {
        float th = atan(dy, dx); float f = 1.0 - r / A.y; float wg = f * f;
        float cr = cos(A.z * (th - A.w));
        float gg = A.x * wg * (1.0 + 0.6 * cr);
        float th2 = th + A.x * wg * 0.15 * sin(A.z * (th - A.w)) + B.x * wg;
        float r2 = r * (1.0 + gg);
        o.xy = ctr + r2 * float2(cos(th2), sin(th2));
        o.w = -0.2 * A.x * wg * (0.5 + 0.5 * cr);
    }""") { g ->
            f4("A", g.amt * 0.7f * g.pulse(g.sp), ((0.3f + g.p("size") * 1.2f) * g.rad).coerceAtLeast(2f), g.i("creases").coerceAtLeast(1).toFloat(), rad(g.p("angle")))
            f4("B", g.p("swirl") * PIF * g.pulse(g.sp))
        },
        EffectType.BOWTIE_PINCH to Port("""
    float dy = (y - ctr.y) / A.y; float gy = exp(-dy * dy);
    o.x = ctr.x + (x - ctr.x) * (1.0 + A.x * gy);
    o.y = y - (y - ctr.y) * 0.15 * A.x * gy;
    o.w = -0.1 * A.x * gy;""") { g ->
            f4("A", g.amt * 0.9f * g.pulse(g.sp) * (if (g.i("flip") == 1) -0.7f else 1f), ((0.1f + g.p("size") * 0.9f) * g.rad).coerceAtLeast(2f))
        },
        EffectType.EGG_BULGE to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float side = clamp(0.5 + (dx * A.x + dy * A.y) / A.z, 0.0, 1.0); side *= side;
    float wg = side * exp(-1.5 * (dx * dx + dy * dy) / (A.z * A.z));
    float s = 1.0 + A.w * wg;
    o.xy = ctr + float2(dx, dy) / s;
    o.w = 0.12 * amt * B.x * wg;""") { g ->
            val egg = d3Egg(g)
            f4("A", egg[0], egg[1], ((0.6f + g.p("size") * 0.8f) * g.rad).coerceAtLeast(2f), g.amt * 0.8f * egg[2])
            f4("B", egg[2])
        },
        EffectType.VENETIAN_SLIDE to Port("""
    float si = floor((y - bnd.y) / A.x);
    float sc = bnd.y + (si + 0.5) * A.x;
    float ly = (y - sc) / A.y;
    if (abs(ly) > A.x * 0.5 + 0.5) { o.z = 0.0; return o; }
    o.y = sc + ly;
    o.x = x + (mod(si, 2.0) < 0.5 ? A.z : -A.z);
    o.w = -0.3 * (1.0 - A.y) + 0.3 * (1.0 - A.y) * ly / A.x;""") { g ->
            f4("A", bh(g) / g.i("slats").coerceAtLeast(1), cos(g.amt * 1.1f * g.pulse(g.sp)), g.amt * 0.12f * g.u * g.p("slide") * sin(TAU * g.sp * g.t))
        },
        EffectType.COLUMN_DROP to Port("""
    float si = floor((x - bnd.x) / A.x * A.y);
    float hi = ghash(si, 11.0, 0.0); float mid = (si + 0.5) / A.y;
    float late = B.x < 0.5 ? ghash(si, 12.0, 0.0) : (B.x < 1.5 ? clamp(mid, 0.0, 1.0) : (B.x < 2.5 ? clamp(abs(mid * 2.0 - 1.0), 0.0, 1.0) : mod(si, 2.0)));
    float lq = clamp((A.z - late * 0.4) / 0.6, 0.0, 1.0);
    float e = sin(PI * lq); float e2 = e * e;
    o.y = y - A.w * (0.3 + 0.7 * hi) * e2;
    o.w = -0.1 * amt * e2 * hi;""") { g ->
            f4("A", bw(g), g.i("strips").coerceAtLeast(1).toFloat(), g.fr(g.sp * g.t), g.amt * 0.5f * g.bounds.height())
            f4("B", g.i("order").toFloat())
        },
        EffectType.STAIRCASE_SHIFT to Port("""
    float rc = floor((y - ctr.y) / A.x + 0.5);
    float q = mod(rc, 4.0);
    if (A.z > 1.5) rc = abs(rc); else if (A.z > 0.5) rc = 2.0 * (q < 1.5 ? q : 2.0 - q);
    o.x = x - A.y * rc;""") { g ->
            val rh = ((0.03f + g.p("size") * 0.25f) * g.u).coerceAtLeast(2f)
            f4("A", rh, g.amt * 0.5f * rh * sin(TAU * g.sp * g.t), g.i("steps").toFloat())
        },
        EffectType.SHATTER_DRIFT to Port("""
    float3 v = vor(x + 0.55 * y, y * 1.2, A.x, 3.0);
    float id = v.z; float edge = v.y;
    float an = B.y > 0.5 ? B.x + (id - 0.5) * 0.8 : id * T * 5.0; float mg = 0.4 + 0.6 * fract(id * 7.3);
    float th = -A.z * (fract(id * 3.7) - 0.5); float ca = cos(th); float sa = sin(th);
    float dx = x - ctr.x; float dy = y - ctr.y;
    o.x = ctr.x + dx * ca - dy * sa - cos(an) * A.y * mg;
    o.y = ctr.y + dx * sa + dy * ca - sin(an) * A.y * mg;
    o.w = (fract(id * 11.3) - 0.5) * 0.16 * amt * A.w - 0.3 * amt * A.w * (1.0 - smoothstep(0.0, B.z, edge));""") { g ->
            val pl = g.pulse(g.sp)
            f4("A", ((0.12f + g.p("size") * 0.6f) * g.rad).coerceAtLeast(4f), g.amt * 0.12f * g.rad * pl, g.amt * 0.15f * pl, pl)
            f4("B", d3Way(g.i("way")), if (g.i("way") != 0) 1f else 0f, 0.06f * g.p("gap"))
        },
        EffectType.VORONOI_SLIDE to Port("""
    float3 v = vor(x, y, A.x, 5.0); float id = v.z;
    float an = A.z < 0.5 ? id * T * 3.0 : (A.z < 1.5 ? 0.0 : PI / 2.0);
    float m = sin(T * (sp * t + fract(id * 17.1)));
    o.xy = float2(x - A.y * m * cos(an), y - A.y * m * sin(an));
    o.w = 0.06 * amt * m * cos(an) - A.w * (1.0 - smoothstep(0.02, 0.08, v.y));""") { g ->
            f4("A", ((0.15f + g.p("size") * 0.8f) * g.rad).coerceAtLeast(4f), g.amt * 0.15f * g.rad, g.i("way").toFloat(), g.p("border") * 0.6f)
        },
        EffectType.TILE_ROTATE to Port("""
    float ix = floor((x - bnd.x) / A.x); float iy = floor((y - bnd.y) / A.x);
    float tcx = bnd.x + (ix + 0.5) * A.x; float tcy = bnd.y + (iy + 0.5) * A.x;
    float late = ix + iy;
    if (A.w > 2.5) late = ghash(ix, iy, 9.0) * 10.0; else if (A.w > 1.5) late = length(float2(tcx, tcy) - (bnd.xy + bnd.zw) * 0.5) / A.x; else if (A.w > 0.5) late = 0.0;
    float th = A.y * sin(T * sp * t - late * 0.6); float ca = cos(th); float sa = sin(th);
    float lx = x - tcx; float ly = y - tcy;
    float rx = lx * ca + ly * sa; float ry = -lx * sa + ly * ca;
    if (abs(rx) > A.z || abs(ry) > A.z) { o.z = 0.0; return o; }
    o.xy = float2(tcx + rx, tcy + ry);
    o.w = -0.12 * amt * abs(sa);""") { g ->
            val ts = ((0.1f + g.p("size") * 0.6f) * g.rad).coerceAtLeast(4f)
            f4("A", ts, g.amt * PIF * 0.5f, ts * 0.5f + 0.5f - g.p("gap") * 0.5f * ts, g.i("order").toFloat())
        },
        EffectType.BRICK_OFFSET to Port("""
    float ry = y - bnd.y; float r = floor(ry / A.x);
    float off = mod(r, 2.0) > 0.5 ? A.z : -A.z * B.y;
    o.x = x - off;
    float ly = ry - r * A.x; float jx = x - bnd.x - off;
    float lx = jx - floor(jx / A.y) * A.y;
    float dd = min(min(ly, A.x - ly), min(lx, A.y - lx));
    o.w = -0.3 * amt * B.x * (1.0 - smoothstep(0.0, A.w, dd));""") { g ->
            val bh = ((0.06f + g.p("size") * 0.35f) * g.u).coerceAtLeast(3f); val bwd = bh * 2.2f
            val e0 = g.pulse(g.sp); val e = e0 * e0 * (3f - 2f * e0)
            f4("A", bh, bwd, g.amt * 0.5f * bwd * e, bh * 0.08f + 0.5f)
            f4("B", e, if (g.i("way") == 1) 1f else 0f)
        },
        EffectType.PIXEL_DRIFT_UP to Port("""
    float ix = floor(x / A.x); float iy = floor(y / A.x);
    float hh = ghash(ix, iy, 21.0);
    if (hh < A.z) {
        float q = fract(sp * t + ghash(ix, iy, 22.0));
        o.y = y + A.y * q * (0.4 + 0.6 * ghash(ix, iy, 23.0));
        o.x = x + sin(q * T + hh * 9.0) * A.w;
        o.z = 1.0 - q;
    }""") { g ->
            val cs = ((0.008f + g.p("size") * 0.05f) * g.u).coerceAtLeast(1f)
            f4("A", cs, g.amt * 0.25f * g.rad, 0.04f + 0.2f * g.amt, cs * 0.5f * g.p("sway"))
        },
        EffectType.EDGE_CRAWL to Port("""
    float ex = (x - A.x) / A.z; float ey = (y - A.y) / A.w;
    float wg = smoothstep(B.x, 0.95, B.w > 0.5 ? max(abs(ex), abs(ey)) : length(float2(ex, ey)));
    if (wg > 0.0) {
        float xx = x / B.y + C.x; float yy = y / B.y + C.y;
        o.x = x + B.z * wg * (gnoise(xx, yy, 31.0) - 0.5);
        o.y = y + B.z * wg * (gnoise(xx + 7.3, yy + 3.1, 32.0) - 0.5);
    }""") { g ->
            f4("A", g.bounds.centerX(), g.bounds.centerY(), (g.bounds.width() * 0.5f).coerceAtLeast(1f), (g.bounds.height() * 0.5f).coerceAtLeast(1f))
            f4("B", 0.9f - 0.6f * g.p("size"), (0.05f * g.u * g.p("grain")).coerceAtLeast(1f), g.amt * 0.06f * g.u, if (g.i("band") == 1) 1f else 0f)
            f4("C", 1.5f * cos(TAU * g.sp * g.t), 1.5f * sin(TAU * g.sp * g.t))
        },
        EffectType.NOISE_SCRUB to Port("""
    float al = (x * A.y + y * A.z) / (A.x * B.y) + A.w; float ac = (-x * A.z + y * A.y) / A.x;
    float n1 = gnoise(al, ac, 41.0) - 0.5; float n2 = gnoise(al + 5.1, ac + 2.7, 42.0) - 0.5;
    o.x = x + B.x * (n1 * A.y - n2 * A.z * 0.5);
    o.y = y + B.x * (n1 * A.z + n2 * A.y * 0.5);
    o.w = 0.08 * amt * n1;""") { g ->
            val ar = rad(g.p("angle"))
            f4("A", ((0.004f + g.p("size") * 0.03f) * g.u).coerceAtLeast(0.8f), cos(ar), sin(ar), g.p("swing") * sin(TAU * g.sp * g.t))
            f4("B", g.amt * 0.05f * g.u, g.p("streak"))
        },
        EffectType.HAND_TREMOR to Port("""
    o.xy = turn(x - ctr.x, y - ctr.y, -A.z) - A.xy;""") { g ->
            val tr = d3Tremor(g)
            f4("A", tr[0], tr[1], tr[2])
        },
        EffectType.BOIL_RADIAL to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = length(float2(dx, dy));
    if (r > 0.01) {
        float nv = gnoise(x / A.x, y / A.x, 61.0 + A.z) - 0.5;
        float dr = A.y * nv * clamp(r / A.w, 0.0, 1.0);
        if (B.x < 0.5 || B.x > 1.5) o.xy = ctr + float2(dx, dy) * (r - dr) / r;
        if (B.x > 0.5) o.xy += float2(-dy, dx) * dr / r;
        o.w = 0.15 * amt * nv;
    }""") { g ->
            f4("A", ((0.15f + (1f - g.p("size")) * 0.6f) * g.rad).coerceAtLeast(2f), g.amt * 0.16f * g.rad,
                (g.step(g.i("boils").coerceAtLeast(1)) * 7).toFloat(), g.rad * g.p("still"))
            f4("B", g.i("way").toFloat())
        },
        EffectType.CRINKLE_WARP to Port("""
    float xx = x / A.x / A.w; float yy = y / A.x;
    float r1 = 1.0 - abs(2.0 * gnoise(xx, yy, 71.0) - 1.0);
    float r2 = 1.0 - abs(2.0 * gnoise(xx * 2.1 + 3.3, yy * 2.1 + 1.7, 72.0) - 1.0);
    float r3 = 1.0 - abs(2.0 * gnoise(xx + 9.1, yy + 4.4, 73.0) - 1.0);
    float r4 = 1.0 - abs(2.0 * gnoise(xx * 2.1 + 6.2, yy * 2.1 + 8.8, 74.0) - 1.0);
    o.x = x + A.y * (r1 * 0.65 + r2 * 0.35 - 0.5);
    o.y = y + A.y * (r3 * 0.65 + r4 * 0.35 - 0.5);
    o.w = 0.3 * amt * A.z * (r1 - 0.6);""") { g ->
            val k = 0.35f + 0.65f * g.pulse(g.sp)
            f4("A", ((0.06f + g.p("size") * 0.4f) * g.rad).coerceAtLeast(2f), g.amt * 0.12f * g.rad * k, k, g.p("long"))
        },
        EffectType.SMOKE_WARP to Port("""
    float xx = x / A.x; float yy = y / A.x;
    float gx = (${psi("xx + 0.35", "yy")} - ${psi("xx - 0.35", "yy")}) / 0.7;
    float gy = (${psi("xx", "yy + 0.35")} - ${psi("xx", "yy - 0.35")}) / 0.7;
    o.xy = float2(x + A.y * gy, y - A.y * gx);
    o.w = 0.05 * amt * (gx + gy);""") { g ->
            val flow = 1.2f * g.p("flow")
            f4("A", ((0.15f + g.p("size") * 0.8f) * g.rad).coerceAtLeast(2f), g.amt * 0.12f * g.rad,
                flow * cos(TAU * g.sp * g.t), flow * sin(TAU * g.sp * g.t))
            f4("B", g.p("fine"))
        },
        EffectType.OIL_SWIRL_WARP to Port("""
    float xx = x / A.x; float yy = y / A.x;
    float n1 = gnoise(xx + B.x, yy + B.y, 91.0) - 0.5; float n2 = gnoise(xx + 5.2 + B.x, yy + 1.3 + B.y, 92.0) - 0.5;
    float x2 = xx + A.z * n1; float y2 = yy + A.z * n2;
    float m1 = gnoise(x2 + B.z, y2 + B.w, 93.0) - 0.5; float m2 = gnoise(x2 + 1.7 + B.z, y2 + 9.2 + B.w, 94.0) - 0.5;
    o.xy = float2(x + A.y * (2.0 * m1 + n1), y + A.y * (2.0 * m2 + n2));
    o.w = 0.1 * amt * (m1 - m2);""") { g ->
            val an = TAU * g.sp * g.t; val fl = 1.3f * g.p("flow")
            f4("A", ((0.2f + g.p("size") * 0.9f) * g.rad).coerceAtLeast(2f), g.amt * 0.12f * g.rad, g.p("fold"))
            f4("B", fl * cos(an), fl * sin(an), fl * cos(1f - an), fl * sin(1f - an))
        },
        EffectType.UNDERWATER_WOBBLE to Port("""
    float k2 = A.x * 1.13; float k3 = A.x * 0.87;
    float p1 = A.x * x + A.y; float p2 = k2 * (-0.5 * x + 0.866 * y) - A.y; float p3 = k3 * (-0.5 * x - 0.866 * y) + 2.0 * A.y;
    float c1 = cos(p1); float c2 = cos(p2); float c3 = cos(p3);
    float gx = A.x * c1 - 0.5 * k2 * c2 - 0.5 * k3 * c3;
    float gy = 0.866 * k2 * c2 - 0.866 * k3 * c3;
    if (A.w < 1.5) o.x = x + A.z * gx / A.x;
    if (A.w < 0.5 || A.w > 1.5) o.y = y + A.z * gy / A.x;
    float hs = sin(p1) + sin(p2) + sin(p3);
    o.w = 0.12 * amt * (max(0.0, hs - 1.0) * 0.8 - 0.15);""") { g ->
            val lam = ((0.3f + g.p("size") * 1.2f) * g.rad).coerceAtLeast(4f)
            f4("A", TAU / lam, TAU * g.sp * g.t, g.amt * 0.035f * g.rad, g.i("axis").toFloat())
        },
        EffectType.FOGGY_GLASS_WARP to Port("""
    float f1 = gnoise(x / A.x, y / A.x, 101.0) - 0.5; float f2 = gnoise(x / A.x + 3.7, y / A.x + 8.1, 102.0) - 0.5;
    float xx = x / A.y + B.x; float yy = y / A.y + B.y;
    float w1 = gnoise(xx, yy, 103.0) - 0.5; float w2 = gnoise(xx + 5.5, yy + 2.2, 104.0) - 0.5;
    o.xy = float2(x + 2.0 * (A.z * f1 + A.w * w1), y + 2.0 * (A.z * f2 + A.w * w2));
    o.w = B.z * amt + 0.05 * amt * f1;""") { g ->
            val sc = ((0.01f + g.p("size") * 0.06f) * g.u).coerceAtLeast(1f)
            f4("A", sc, sc * 6f, g.amt * 0.02f * g.u, g.amt * 0.015f * g.u * g.p("wave"))
            f4("B", 1.2f * cos(TAU * g.sp * g.t), 1.2f * sin(TAU * g.sp * g.t), g.p("milk"))
        },
        EffectType.REEDED_SLIDE to Port("""
    float uu = fract((x - bnd.x) / A.x + A.y) * 2.0 - 1.0;
    o.x = x - amt * 0.7 * A.x * (A.z > 0.5 ? uu : sin(PI * 0.5 * uu));
    o.w = amt * (0.06 - 0.16 * uu * uu + 0.05 * uu);""") { g ->
            f4("A", ((0.04f + g.p("size") * 0.3f) * g.u).coerceAtLeast(3f), g.fr(g.sp * g.t), g.i("profile").toFloat())
        },
        EffectType.PEBBLED_GLASS to Port("""
    float gx = (x + A.z) / A.x; float gy = (y + A.w) / A.x;
    float ix = floor(gx); float iy = floor(gy);
    float best = 9.0; float vx = 0.0; float vy = 0.0; float br = 1.0;
    for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
        float ax = ix + float(i); float ay = iy + float(j);
        float qx = gx - (ax + mix(0.2 + 0.6 * ghash(ax, ay, 111.0), 0.5, B.y)); float qy = gy - (ay + mix(0.2 + 0.6 * ghash(ax, ay, 112.0), 0.5, B.y));
        float pr = mix(0.45 + 0.2 * ghash(ax, ay, 113.0), 0.5, B.y) * B.x;
        float sc = length(float2(qx, qy)) / pr;
        if (sc < best) { best = sc; vx = qx; vy = qy; br = pr; }
    }
    if (best < 1.0) {
        float hg = sqrt(1.0 - best * best);
        o.xy = float2(x - vx * A.x * A.y * hg, y - vy * A.x * A.y * hg);
        float lx = vx / br + 0.35; float ly = vy / br + 0.35;
        o.w = 0.12 * amt * (hg - 0.5) + 0.25 * amt * clamp(1.0 - (lx * lx + ly * ly) * 8.0, 0.0, 1.0);
    } else { o.w = -0.05 * amt; }""") { g ->
            val cs = ((0.06f + g.p("size") * 0.4f) * g.rad).coerceAtLeast(3f)
            f4("A", cs, g.amt * 0.7f, 0.35f * cs * cos(TAU * g.sp * g.t), 0.35f * cs * sin(TAU * g.sp * g.t))
            f4("B", g.p("fill"), g.p("order"))
        },
        EffectType.CATHEDRAL_WARP to Port("""
    float xx = x / A.x; float yy = y / A.x;
    float gx = (${lump("xx + 0.3", "yy")} - ${lump("xx - 0.3", "yy")}) / 0.6;
    float gy = (${lump("xx", "yy + 0.3")} - ${lump("xx", "yy - 0.3")}) / 0.6;
    float tx = gnoise(x / A.z, y / A.z, 123.0) - 0.5; float ty = gnoise(x / A.z + 4.4, y / A.z + 1.9, 124.0) - 0.5;
    o.xy = float2(x - A.y * gx + A.w * tx, y - A.y * gy + A.w * ty);
    o.w = -0.06 * amt * (gx + gy) + 0.03 * amt;""") { g ->
            val sc = ((0.2f + g.p("size") * 0.9f) * g.rad).coerceAtLeast(4f)
            f4("A", sc, g.amt * 0.1f * g.rad, (sc * 0.08f).coerceAtLeast(1f), g.amt * 0.012f * g.rad * g.p("grain"))
            f4("B", 0.8f * cos(TAU * g.sp * g.t), 0.8f * sin(TAU * g.sp * g.t))
        },
        EffectType.SPINNING_STRIPS to Port("""
    float si = floor((x - bnd.x) / A.y);
    float sc = bnd.x + (si + 0.5) * A.y;
    float late = B.x < 0.5 ? si / A.x : (B.x < 1.5 ? abs(2.0 * si + 1.0 - A.x) / A.x : mod(si, 2.0));
    float ph = T * (sp * t - A.z * late);
    float c = cos(ph); float s = sin(ph);
    if (abs(c) < 0.03) { o.z = 0.0; return o; }
    float lx = (x - sc) / c;
    if (abs(lx) > A.w) { o.z = 0.0; return o; }
    o.x = sc + lx;
    o.y = ctr.y + (y - ctr.y) / (1.0 + amt * 0.2 * s * lx / A.w);
    o.w = amt * 0.3 * (abs(c) - 1.0) + (c < 0.0 ? -0.15 * amt : 0.0);""") { g ->
            val ns = g.i("strips").coerceAtLeast(1); val sw = bw(g) / ns
            f4("A", ns.toFloat(), sw, g.p("stagger"), sw * 0.5f)
            f4("B", g.i("order").toFloat())
        },
    )
}
