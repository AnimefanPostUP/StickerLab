package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mask ports for [GpuRecolors] of the transitions of `ext/Trans2Fx.kt`. As the CPU's `twipe`: the body
 * sees f (the reveal) and s (the soft edge in px); 0 hidden, 1 shown. A.x = f, A.y = s.
 */
object GpuMasksExt2 {
    /** The CPU's 3-octave fbm (Px.fbm). */
    private const val CF = """
float cfbm(float x, float y, float s) {
    return gnoise(x, y, s) * 0.57 + gnoise(x * 2.03, y * 2.03, s + 7.0) * 0.29 + gnoise(x * 4.1, y * 4.1, s + 13.0) * 0.14;
}
"""

    private fun wipe(body: String, set: RuntimeShader.(Gx) -> Unit = {}) = Port(WipeViewAgsl.BODY, GpuRecolorsMore.HELP + CF + WipeViewAgsl.decl(body)) { g ->
        set(this, WipeViewAgsl.set(this, g))
    }

    private fun Gx.soft() = 0.5f + p("soft") * 0.04f * u
    private fun Gx.dirCs(): Pair<Float, Float> {
        val a = Math.toRadians(p("angle").toDouble()); return cos(a).toFloat() to sin(a).toFloat()
    }

    val MASKS: Map<EffectType, Port> = mapOf(
        EffectType.INK_DROPS_REVEAL to wipe("""
    float best = -1.0e9;
    for (int i = 0; i < 16; i++) {
        float k = float(i);
        if (k >= B.x) break;
        float px = bnd.x + (bnd.z - bnd.x) * (0.1 + 0.8 * ghash(k, 1.0, 0.0));
        float py = bnd.y + (bnd.w - bnd.y) * (0.1 + 0.8 * ghash(k, 2.0, 0.0));
        float dl = ghash(k, 3.0, 0.0) * C.x;
        best = max(best, clamp((f - dl) / (1.0 - dl), 0.0, 1.0) * B.y - length(float2(x - px, y - py)));
    }
    return sm(-s, s, best + (gnoise(x / B.w, y / B.w, 5.0) - 0.5) * 2.0 * B.z);""") { g ->
            val bw = g.bounds.width(); val bh = g.bounds.height()
            f4("C", g.p("late"))
            f4("B", g.i("drops").coerceIn(1, 16).toFloat(), sqrt(bw * bw + bh * bh) * 1.05f, g.p("size") * 0.12f * g.u * (1f - g.rev.first), 0.07f * g.u)
        },
        EffectType.COFFEE_STAIN_REVEAL to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float dw = length(float2(dx, dy)) + (cfbm(dx / B.z, dy / B.z, 3.0) - 0.5) * 2.0 * B.y;
    float ro = f * B.w; float ri = clamp((f - 0.3) / 0.7, 0.0, 1.0) * B.w;
    float ring = sm(-s, s, B.x - abs(dw - ro));
    float at = 1.0; float thick = 1.0;
    for (int i = 1; i < 6; i++) {
        if (float(i) >= C.x) break;
        at *= 0.62; thick *= 0.6;
        ring = max(ring, sm(-s, s, B.x * thick - abs(dw - ro * at)));
    }
    return max(ring, sm(-s, s, ri - dw));""") { g ->
            val rw = (0.01f + g.p("size") * 0.05f) * g.u; val wb = g.p("wobble") * 0.25f * g.rad
            f4("C", g.i("rings").toFloat())
            f4("B", rw, wb, 0.6f * g.rad, g.t2Far() * 1.1f + wb + rw)
        },
        EffectType.FROST_GROWTH_REVEAL to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float dn = clamp(length(float2(dx, dy)) / B.y, 0.0, 1.0);
    if (B.z > 0.5) dn = B.z > 1.5 ? 0.5 : 1.0 - dn;
    float e1 = vor(dx, dy, B.x, 0.0).y;
    float e2 = vor(dx, dy, B.x * B.w, 5.0).y;
    float l = min(e1, e2 * 1.4);
    float a = dn * 0.55 + sm(0.0, 0.5, l) * 0.4;
    return sm(-s, s, (f * 1.1 - 0.05 - a) * B.x * 2.0);""") { g -> f4("B", (0.06f + g.p("size") * 0.25f) * g.u, g.t2Far(), g.i("grow").toFloat(), g.p("fine")) },
        EffectType.VINE_GROWTH_REVEAL to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float d = length(float2(dx, dy));
    float a = turnsOf(dy, dx) * B.x + sin(d / C.x) * B.w;
    float kk = mod(floor(a), B.x);
    float tip = f * (0.75 + 0.25 * ghash(kk, 4.0, 0.0)) * B.y * 1.3;
    float lat = abs(fract(a) - 0.5) / B.x * T * d;
    float vine = min(sm(-s, s, B.z - lat), sm(-s, s, tip - d));
    float fill = sm(-s, s, C.y + (gnoise(dx / C.x, dy / C.x, 9.0) - 0.5) * 0.2 * rad * C.z - d);
    return max(vine, fill);""") { g ->
            val f = g.rev.first; val far = g.t2Far()
            val ff = g.cl((f - 0.25f) / 0.75f)
            f4("B", g.i("vines").coerceAtLeast(1).toFloat(), far, 0.025f * g.u * (0.6f + f) * g.p("thick"), g.p("curl") * 0.35f)
            f4("C", 0.12f * g.rad * g.p("wave"), ff * (far * 1.1f + 0.1f * g.rad), ff)
        },
        EffectType.CRACK_OPEN_REVEAL to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float dn = clamp(length(float2(dx, dy)) / B.y, 0.0, 1.0);
    if (B.w > 0.5) dn = B.w > 1.5 ? 0.5 : 1.0 - dn;
    float3 v = vor(dx, dy, B.x, 0.0);
    float crack = min(sm(-0.75, 0.75, B.z - v.y * B.x * 0.5), sm(-s, s, (f * 2.5 - 0.05 - dn) * rad * 0.5));
    float q = clamp((f - 0.4 - v.z * 0.3 - dn * 0.2) / 0.1, 0.0, 1.0);
    if (q >= 0.999) return 1.0;
    if (q <= 0.0) return crack;
    return max(crack, sm(-s, s, q * B.x * 0.8 - v.y * B.x * 0.5));""") { g ->
            f4("B", (0.08f + g.p("size") * 0.3f) * g.u, g.t2Far(), 0.6f + 0.012f * g.u * g.p("crack"), g.i("grow").toFloat())
        },
        EffectType.BURN_EDGE_REVEAL to wipe("""
    float pn = clamp(((x - ctr.x) * B.x + (y - ctr.y) * B.y) / B.z * 0.5 + 0.5, 0.0, 1.0);
    float n1 = cfbm(x / C.x, y / C.x, 2.0);
    float n2 = gnoise(x / (C.x * 0.15), y / (C.x * 0.15), 11.0);
    float key = pn * (1.0 - B.w) + (n1 * (1.0 - C.y) + n2 * C.y) * B.w;
    return sm(-s, s, (f * 1.1 - 0.05 - key) * rad * 1.5);""") { g ->
            val (ca, sa) = g.dirCs()
            f4("B", ca, sa, g.t2Ext(ca, sa), 0.1f + g.p("size") * 0.35f)
            f4("C", 0.25f * g.rad * g.p("patch"), g.p("fine"))
        },
        EffectType.WATER_FILL_REVEAL to wipe("""
    float lx = (x - bnd.x) / B.y;
    float wave = B.x * (sin(T * (lx + B.z)) * (1.0 - C.x) + sin(T * (lx * 1.7 - B.z * 2.0) + 1.3) * C.x);
    return sm(-s, s, y - B.w - wave);""") { g ->
            val amp = (0.01f + g.p("size") * 0.08f) * g.u; val s = g.soft()
            f4("C", g.p("chop"))
            f4("B", amp, g.bounds.width() / g.i("waves").coerceAtLeast(1), g.t * g.i("slosh"),
                g.bounds.bottom + amp + s - g.rev.first * (g.bounds.height() + 2f * amp + 2f * s))
        },
        EffectType.SAND_POUR_REVEAL to wipe("""
    float surf = bnd.w - (B.z - B.y * abs(x - C.y));
    float gr = (ghash(floor(x / B.x), floor(y / B.x), 3.0) - 0.5) * B.x * 3.0;
    float pile = sm(-s, s, y - surf + gr);
    float stream = B.w <= 0.0 ? 0.0 : min(sm(-s, s, B.w - abs(x - C.y) + gr * 0.5), sm(-s, s, C.x - y));
    return max(pile, stream);""") { g ->
            val f = g.rev.first; val s = g.soft()
            val gs = (0.004f + g.p("size") * 0.02f) * g.u; val sl = g.p("slope")
            val px = g.cx + g.p("side") * g.bounds.width() * 0.5f
            val hx = max(px - g.bounds.left, g.bounds.right - px)
            f4("B", gs, sl, f * (g.bounds.height() + sl * hx + 4f * gs + 2f * s) - 2f * gs - s,
                0.03f * g.u * g.sm(0f, 0.04f, f) * (1f - g.sm(0.8f, 0.97f, f)) * g.p("stream"))
            f4("C", g.bounds.top + g.cl(f / 0.08f) * g.bounds.height(), px)
        },
        EffectType.MOLD_SPREAD_REVEAL to wipe("""
    float3 v = vor(x - ctr.x, y - ctr.y, B.x, 0.0);
    if (B.w > 0.5) v.z = startAt(B.w, x, y) * 0.7 + v.z * 0.3;
    float r = clamp((f - v.z * 0.55) / 0.45, 0.0, 1.0) * 1.7;
    float fuzz = (gnoise(x / B.z, y / B.z, 4.0) * 0.6 + gnoise(x / (B.z * 0.4), y / (B.z * 0.4), 8.0) * 0.4 - 0.5) * 2.0 * B.y;
    return sm(-s, s, (r * (1.0 + fuzz) - v.x) * B.x);""") { g ->
            val cs = (0.08f + g.p("size") * 0.3f) * g.u
            f4("B", cs, g.p("fuzz") * 0.35f, cs * 0.08f, g.i("order").toFloat())
        },
        EffectType.SMOKE_CLEAR_REVEAL to wipe("""
    float dn = cfbm(x / B.x - B.y, y / B.x - B.z, 6.0) * 0.8 + gnoise(x / (B.x * 0.3) - B.y * 2.0, y / (B.x * 0.3) - B.z * 2.0, 12.0) * 0.2;
    return sm(-B.w, B.w, C.x - dn);""") { g ->
            val f = g.rev.first; val (ca, sa) = g.dirCs()
            val w = 0.03f + g.p("soft") * 0.2f
            f4("B", (0.15f + g.p("size") * 0.6f) * g.rad, ca * f * 2.5f, sa * f * 2.5f - f * g.p("rise"), w)
            f4("C", f * (1.2f + 2f * w) - w)
        },
        EffectType.CLOUD_PART_REVEAL to wipe("""
    float ax = B.x > 0.5 ? y - ctr.y : x - ctr.x; float ay = B.x > 0.5 ? x - ctr.x : y - ctr.y;
    float side = ax < 0.0 ? 0.0 : 17.0;
    float bump = abs(sin(ay / B.y * 1.5707964)) * 0.6 + gnoise(ay / B.y, side + f * 2.0, 3.0) * 0.4;
    return sm(-s, s, B.w - abs(ax) + B.z * (bump - 0.5) * 2.0);""") { g ->
            val vert = g.i("dir") == 1; val s = g.soft()
            val ps = (0.05f + g.p("size") * 0.2f) * g.u; val amp = ps * 0.8f
            val half = if (g.p("turn") != 0f) g.t2Far() else if (vert) max(g.cy - g.bounds.top, g.bounds.bottom - g.cy) else max(g.cx - g.bounds.left, g.bounds.right - g.cx)
            f4("B", b(vert), ps, amp, -amp - s + g.rev.first * (half + 2f * amp + 2f * s))
        },
        EffectType.WET_PAINT_REVEAL to wipe("""
    float gx = (x - bnd.x) / B.x;
    float k = floor(gx);
    float lx = (fract(gx) - 0.5) * B.x;
    float tip = B.z + B.y * (0.25 + 0.75 * ghash(k, 1.0, 0.0));
    float dw = B.x * (0.18 + 0.17 * ghash(k, 2.0, 0.0)) * B.w;
    float dist = y <= tip ? abs(lx) : length(float2(lx, y - tip));
    return max(sm(-s, s, B.z - y), sm(-s, s, dw - dist));""") { g ->
            val f = g.rev.first; val s = g.soft(); val bh = g.bounds.height()
            f4("B", (0.04f + g.p("size") * 0.15f) * g.u, g.p("drip") * 0.4f * bh * g.sm(0f, 0.3f, f),
                g.bounds.top - s + f * (bh + 2f * s), g.sm(0f, 0.1f, f) * g.p("thick"))
        },
        EffectType.LEAF_FALL_REVEAL to wipe("""
    float gx = (x - bnd.x) / B.x; float gy = (y - bnd.y) / B.x;
    float ix = floor(gx); float iy = floor(gy);
    float ground = sm(-s, s, (f - clamp((x - bnd.x) / B.y, 0.0, 1.0) * 0.75 - 0.1) * B.y * 0.5);
    if (ground <= 0.0) return 0.0;
    float cover = 0.0;
    for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++) {
        float ax = ix + float(k); float ay = iy + float(j);
        float lcx = ax + 0.5 + (ghash(ax, ay, 1.0) - 0.5) * 0.6; float lcy = ay + 0.5 + (ghash(ax, ay, 2.0) - 0.5) * 0.6;
        float key = clamp(lcx * B.x / B.y, 0.0, 1.0) * 0.6 + ghash(ax, ay, 3.0) * 0.4;
        float q = clamp((f - key * 0.75) / 0.25, 0.0, 1.0);
        if (q < 1.0) {
            float sc = 1.0 - q;
            float th = ghash(ax, ay, 4.0) * PI + q * B.w;
            float c = cos(th); float sn = sin(th);
            float qx = gx - (lcx + q * 0.8); float qy = gy - (lcy - q * 0.4);
            float lx = (qx * c + qy * sn) / (1.05 * sc); float ly = (-qx * sn + qy * c) / (B.z * sc);
            cover = max(cover, sm(-s, s, (1.0 - length(float2(lx, ly))) * B.z * sc * B.x));
        }
    }
    return min(ground, 1.0 - cover);""") { g -> f4("B", (0.05f + g.p("size") * 0.2f) * g.u, g.bounds.width(), g.p("leaf"), g.p("spin")) },
        EffectType.SNOW_MELT_REVEAL to wipe("""
    float ed = min(min(x - bnd.x, bnd.z - x), min(y - bnd.y, bnd.w - y));
    float edge = 1.0 - clamp(ed / B.y, 0.0, 1.0);
    float nv = cfbm(x / B.x, y / B.x, 1.0) * 0.75 + gnoise(x / (B.x * 0.25), y / (B.x * 0.25), 9.0) * 0.25 - edge * B.w;
    return sm(-s, s, (B.z - nv) * B.x * 0.6);""") { g ->
            val sc = (0.1f + g.p("size") * 0.5f) * g.rad
            val ed0 = g.p("edge")
            val m = g.soft() / (0.6f * sc)
            f4("B", sc, 0.3f * g.rad, -0.15f * ed0 - m + g.rev.first * (1.2f + 0.15f * (ed0 - 1f) + 2f * m), 0.15f * ed0)
        },
        EffectType.BUBBLE_BURST_REVEAL to wipe("""
    float3 v = vor(x - ctr.x, y - ctr.y, B.x, 0.0);
    if (B.y > 0.5) v.z = startAt(B.y, x, y) * 0.7 + v.z * 0.3;
    float q = clamp((f - v.z * (1.0 - B.z)) / B.z, 0.0, 1.0);
    if (q <= 0.0) return 0.0;
    if (q >= 0.999) return 1.0;
    float k = 1.0 - q;
    return sm(-s, s, ((1.0 - k * k * k) * 1.6 - v.x) * B.x);""") { g -> f4("B", (0.04f + g.p("size") * 0.2f) * g.u, g.i("order").toFloat(), 0.15f * g.p("pop")) },
        EffectType.OIL_SPILL_REVEAL to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float th = atan(dy, dx);
    float lob = 1.0 + 0.22 * C.y * sin(th * B.x + B.y + C.x) + 0.12 * C.y * sin(th * (B.x + 2.0) - B.z - C.x * 1.7);
    return sm(-s, s, length(float2(dx, dy)) - B.w * lob);""") { g ->
            val f = g.rev.first; val deep = g.p("deep").coerceIn(0f, 2f)
            f4("B", g.i("lobes").coerceAtLeast(1).toFloat(), g.hash(1, 0) * TAU, g.hash(2, 0) * TAU, g.t2Far() * 1.6f * (1f - f) * (if (deep > 1f) 0.66f / (1f - 0.34f * deep) else 1f))
            f4("C", f * g.p("spin"), deep)
        },
        EffectType.MOSS_CREEP_REVEAL to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float pn = clamp((dx * B.x + dy * B.y) / B.z * 0.5 + 0.5, 0.0, 1.0);
    float f1 = vor(dx, dy, B.w, 3.0).x;
    float key = pn * C.x + clamp(f1 / 1.2, 0.0, 1.0) * 0.64 * (1.0 - C.x) + gnoise(x / (B.w * 0.5), y / (B.w * 0.5), 6.0) * 0.36 * (1.0 - C.x);
    return sm(-s, s, (f * 1.1 - 0.05 - key) * rad * 1.5);""") { g ->
            val (ca, sa) = g.dirCs()
            f4("B", ca, sa, g.t2Ext(ca, sa), (0.05f + g.p("size") * 0.2f) * g.u)
            f4("C", g.p("lead"))
        },
        EffectType.LAVA_FLOW_REVEAL to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float al = dx * B.x + dy * B.y; float ac = -dx * B.y + dy * B.x;
    float tg = (gnoise(ac / B.z, f * 1.5, 2.0) * 0.75 + gnoise(ac / (B.z * 0.35), f * 2.0, 5.0) * 0.25 - 0.5) * 2.0 * B.w;
    return sm(-s, s, C.x + tg - al);""") { g ->
            val (ca, sa) = g.dirCs(); val s = g.soft()
            val ext = g.t2Ext(ca, sa); val amp = ext * g.p("tongue")
            f4("B", ca, sa, (0.08f + g.p("size") * 0.35f) * g.u, amp)
            f4("C", -ext - amp - s + g.rev.first * (2f * ext + 2f * amp + 2f * s))
        },
        EffectType.RIPPLE_DISSOLVE to wipe("""
    float d = shapeLen(x - ctr.x, y - ctr.y, C.x);
    float v = (f * 1.6 - clamp(d / B.x, 0.0, 1.0) * 0.6) * 1.3 - 0.15 + B.z * sin(d / B.y * T - f * T * C.y);
    return sm(0.0, 1.0, v);""") { g ->
            val far = g.t2Far()
            f4("C", g.i("shape").toFloat(), g.i("run").toFloat())
            f4("B", far, far / g.i("rings").coerceAtLeast(1), g.p("wob") * sin(g.rev.first * 3.1415927f))
        },
        EffectType.GRAIN_FADE to wipe("""
    float h = ghash(floor(x / B.x), floor(y / B.x), B.y);
    if (B.z > 0.5) h = startAt(B.z, x, y) * 0.75 + h * 0.25;
    return clamp((f - h * 0.8) / 0.2, 0.0, 1.0);""") { g ->
            f4("B", max(1f, (0.003f + g.p("size") * 0.015f) * g.u), (g.step(g.i("flick")) * 31).toFloat(), g.i("order").toFloat())
        },
        EffectType.TETRIS_DROP to wipe("""
    float col = floor((x - bnd.x) / B.x); float row = floor((bnd.w - y) / B.x);
    float rr = floor(row / 2.0); float rowB = row - rr * 2.0;
    float c2 = col + (mod(rr, 2.0) > 0.5 ? 2.0 : 0.0);
    float rx = floor(c2 / 4.0); float lc = c2 - rx * 4.0;
    float hr = ghash(rx, rr, 5.0);
    float pc = 0.0;
    if (hr < 0.33) pc = rowB;
    else if (hr < 0.66) pc = lc < 1.5 ? 0.0 : 1.0;
    else if (rowB > 0.5) pc = lc < 2.5 ? 0.0 : 1.0;
    else pc = lc < 0.5 ? 0.0 : 1.0;
    float key = clamp(rr / B.y, 0.0, 1.0) * B.z + ghash(rx, rr * 2.0 + pc, 6.0) * (1.0 - B.z);
    float q = clamp((f - key * 0.85) / 0.15, 0.0, 1.0);
    if (q >= 0.999) return 1.0;
    float ly = y - (bnd.w - (rr * 2.0 + 2.0) * B.x);
    return sm(-s, s, q * q * (2.0 * B.x + 2.0 * s) - s - ly);""") { g ->
            val cs = (0.03f + g.p("size") * 0.12f) * g.u
            f4("B", cs, max(1f, ceil(g.bounds.height() / (2f * cs))), g.p("row"))
        },
        EffectType.DOMINO_CASCADE to wipe("""
    float k = floor((x - bnd.x) / B.x); float r = floor((y - bnd.y) / B.y);
    float q = clamp((f - (clamp(k / B.z, 0.0, 1.0) * 0.8 + clamp(r / B.w, 0.0, 1.0) * 0.2) * 0.75) / 0.25, 0.0, 1.0);
    if (q <= 0.0) return 0.0;
    if (q >= 0.999) return 1.0;
    float th = q * q * 1.5707964; float c = cos(th); float sn = sin(th);
    float px = x - (bnd.x + (k + 1.0) * B.x); float py = y - (bnd.y + (r + 1.0) * B.y);
    float a = px * c + py * sn; float bb = -px * sn + py * c;
    float d = min(min(-a, a + B.x), min(-bb, bb + B.y)) + s;
    return 1.0 - sm(-s, s, d);""") { g ->
            val cw = (0.03f + g.p("size") * 0.12f) * g.u; val rh = cw * g.p("tall")
            f4("B", cw, rh, max(1f, g.bounds.width() / cw), max(1f, g.bounds.height() / rh))
        },
        EffectType.ZIPPER_OPEN to wipe("""
    float ax = x - ctr.x;
    float sq = clamp(sin(T * (y / B.y + (ax < 0.0 ? 0.0 : 0.5))) * 4.0, -1.0, 1.0);
    return sm(-s, s, (B.z - y) * B.w + B.x * (sq - 1.0) - abs(ax));""") { g ->
            val s = g.soft(); val spr = g.p("open"); val ta = (0.008f + g.p("size") * 0.03f) * g.u
            val halfW = max(g.cx - g.bounds.left, g.bounds.right - g.cx)
            f4("B", ta, ta * 2.5f, g.bounds.top - s / spr + g.rev.first * (g.bounds.height() + (halfW + 2f * ta + 2f * s) / spr), spr)
        },
        EffectType.DATA_STREAM_IN to wipe("""
    float k = floor((x - bnd.x) / B.x); float row = floor((y - bnd.y) / B.y);
    float dk = ghash(k, 0.0, 1.0) * 0.4;
    float head = bnd.y + clamp((f - dk) / 0.6, 0.0, 1.0) * ((bnd.w - bnd.y) + B.z + B.y);
    float v = head - (bnd.y + (row + 0.5) * B.y);
    if (v >= B.z) return 1.0;
    if (v <= 0.0) return 0.0;
    float lx = fract((x - bnd.x) / B.x); float ly = fract((y - bnd.y) / B.y);
    if (lx < 0.15 || lx > 0.85 || ly < 0.1 || ly > 0.9) return 0.0;
    float bx = floor((lx - 0.15) / 0.7 * 3.0); float by = floor((ly - 0.1) / 0.8 * 5.0);
    return ghash(k, row * 16.0 + by * 3.0 + bx, B.w) < 0.55 ? 1.0 : 0.0;""") { g ->
            val cw = (0.02f + g.p("size") * 0.08f) * g.u; val chh = cw * 1.4f
            f4("B", cw, chh, g.p("trail") * g.bounds.height() + chh, g.step(g.i("flick")).toFloat())
        },
        EffectType.SCANLINE_FILL to wipe("""
    float fl = clamp(B.y - floor((y - bnd.y) / B.x), 0.0, 1.0);
    float along = x - bnd.x;
    if (B.z > 1.5) along = abs(along - (bnd.z - bnd.x) * 0.5) * 2.0;
    else if (B.z > 0.5 && mod(floor((y - bnd.y) / B.x), 2.0) > 0.5) along = bnd.z - x;
    return sm(-s, s, fl * ((bnd.z - bnd.x) + 2.0 * s) - s - along);""") { g ->
            val lh = max(1f, (0.006f + g.p("size") * 0.04f) * g.u)
            f4("B", lh, g.rev.first * max(1f, ceil(g.bounds.height() / lh)), g.i("run").toFloat())
        },
        EffectType.PIXEL_RAIN_REVEAL to wipe("""
    float k = floor((x - bnd.x) / B.x); float j = floor((bnd.w - y) / B.x);
    float rk = ghash(k, 0.0, 3.0);
    float ck = clamp(k / B.y, 0.0, 1.0);
    if (B.w > 2.5) ck = rk;
    else if (B.w > 1.5) ck = clamp(abs(k + 0.5 - B.y * 0.5) * 2.0 / B.y, 0.0, 1.0);
    else if (B.w > 0.5) ck = 1.0 - clamp((k + 1.0) / B.y, 0.0, 1.0);
    ck = ck * 0.7 + rk * 0.1;
    float cnt = clamp((f - ck * 0.6) / 0.52, 0.0, 1.0) * B.z;
    float m = floor(cnt);
    if (j < m) return 1.0;
    if (m >= B.z) return 0.0;
    float ph = cnt - m;
    float y0 = bnd.y - B.x; float slot = bnd.w - (m + 1.0) * B.x;
    float yt = y0 + ph * ph * (slot - y0);
    return (y >= yt && y < yt + B.x) ? 1.0 : 0.0;""") { g ->
            val cs = (0.02f + g.p("size") * 0.1f) * g.u
            f4("B", cs, max(1f, ceil(g.bounds.width() / cs)), max(1f, ceil(g.bounds.height() / cs)), g.i("order").toFloat())
        },
        EffectType.BINARY_RESOLVE to wipe("""
    float ix = floor((x - bnd.x) / B.x); float iy = floor((y - bnd.y) / B.y);
    float key = ghash(ix, iy, 1.0);
    if (B.w > 0.5) key = startAt(B.w, bnd.x + (ix + 0.5) * B.x, bnd.y + (iy + 0.5) * B.y) * 0.75 + key * 0.25;
    float q = clamp((f - key * 0.75) / 0.25, 0.0, 1.0);
    if (q <= 0.0) return 0.0;
    if (q >= 0.999) return 1.0;
    float lx = (fract((x - bnd.x) / B.x) - 0.5) * B.x; float ly = (fract((y - bnd.y) / B.y) - 0.5) * B.y;
    float d = 0.0;
    bool first = ghash(ix, iy, 2.0 + B.z) < 0.5;
    if (C.x > 1.5) d = min(B.x * 0.42 - abs(lx), B.y * 0.42 - (first ? abs(ly) : abs(ly - B.y * 0.2) + B.y * 0.2));
    else if (C.x > 0.5) {
        d = min(B.x * 0.34 - abs(lx), B.x * 0.09 - abs(ly));
        if (!first) d = max(d, min(B.x * 0.09 - abs(lx), B.x * 0.34 - abs(ly)));
    }
    else if (first) d = min(B.x * 0.09 - abs(lx), B.y * 0.36 - abs(ly));
    else d = (0.28 - abs(length(float2(lx / (B.x * 0.28), ly / (B.y * 0.36))) - 0.8)) * B.x * 0.3;
    return max(sm(-0.75, 0.75, d), sm(0.6, 1.0, q));""") { g ->
            val cw = (0.02f + g.p("size") * 0.08f) * g.u
            f4("B", cw, cw * 1.4f, (g.step(g.i("flick")) * 17).toFloat(), g.i("order").toFloat())
            f4("C", g.i("glyph").toFloat())
        },
        EffectType.BUFFERING_REVEAL to wipe("""
    float dx = C.y > 0.5 ? ctr.x - x : x - ctr.x; float dy = y - ctr.y;
    float kk = floor(turnsOf(dy, dx) * B.x - B.w * B.x + 0.5);
    float ang = (kk / B.x + B.w) * T;
    float ex = dx - B.y * cos(ang); float ey = dy - B.y * sin(ang);
    float idx = mod(kk, B.x) / B.x;
    float dots = sm(-s, s, B.z * (0.3 + 0.7 * idx) - length(float2(ex, ey)));
    return max(dots * (1.0 - C.x), C.x);""") { g ->
            val f = g.rev.first; val k = 1f - g.cl(f / 0.8f)
            f4("B", g.i("dots").coerceAtLeast(1).toFloat(), 0.35f * g.rad * g.p("ring"), 0.07f * g.rad * g.sm(0f, 0.1f, f) * g.p("dot"), g.i("turns") * (1f - k * k))
            f4("C", g.sm(0.8f, 0.86f, f), b(g.i("spin") == 1))
        },
        EffectType.INTERLACED_LOAD to wipe("""
    float r = floor((y - bnd.y) / B.x);
    float m8 = mod(r, 8.0);
    float ps = m8 < 0.5 ? 0.0 : (abs(m8 - 4.0) < 0.5 ? 1.0 : (abs(mod(r, 4.0) - 2.0) < 0.5 ? 2.0 : 3.0));
    return (r + 0.5) * B.x < clamp(f * 4.0 - ps, 0.0, 1.0) * B.y ? 1.0 : 0.0;""") { g ->
            val lh = max(1f, (0.004f + g.p("size") * 0.025f) * g.u)
            f4("B", lh, g.bounds.height() + lh)
        },
        EffectType.STATIC_RESOLVE to wipe("""
    float h = ghash(floor(x / (B.x * 2.0)), floor(y / B.x), B.y);
    float bp = fract((y - bnd.y) / (bnd.w - bnd.y) - B.z);
    float band = sm(0.75, 0.9, bp) - sm(0.9, 1.0, bp);
    return h < C.x + band * B.w ? 1.0 : 0.0;""") { g ->
            val f = g.rev.first
            f4("B", max(1f, (0.004f + g.p("size") * 0.02f) * g.u), (g.step(g.i("fps")) * 13 + 5).toFloat(), g.t * g.i("roll"), 0.35f * sin(f * 3.1415927f) * g.p("band"))
            f4("C", f * 1.3f - 0.15f)
        },
        EffectType.TELEPORT_BEAM to wipe("""
    float dyf = C.x - y;
    float beam = min(sm(-s, s, B.x - abs(dyf)), sm(-s, s, C.y - abs(x - ctr.x)));
    float mt = 0.0;
    if (dyf >= B.y) mt = 1.0;
    else if (dyf <= 0.0) mt = 0.0;
    else mt = sm(-0.1, 0.1, dyf / B.y * 1.2 - 0.1 - ghash(floor(x / B.z), floor(y / B.z), B.w));
    return max(beam, mt);""") { g ->
            val f = g.rev.first; val s = g.soft()
            val bt = (0.004f + g.p("size") * 0.02f) * g.u; val zh = g.p("zone") * g.bounds.height()
            f4("B", bt, zh, max(1f, 0.008f * g.u * g.p("grain")), (g.step(g.i("fps")) * 7 + 3).toFloat())
            f4("C", g.bounds.top - bt - s + f * (g.bounds.height() + zh + 2f * bt + 2f * s),
                max(g.cx - g.bounds.left, g.bounds.right - g.cx) * (0.3f + 0.7f * g.sm(0f, 0.15f, f)) + s)
        },
        EffectType.DEMATERIALIZE to wipe("""
    float gx = (x - ctr.x) / B.x; float gy = (y - ctr.y) / B.x;
    float fx0 = floor(gx); float fy0 = floor(gy);
    float h3 = ghash(fx0, fy0, 3.0);
    float key = gnoise(fx0 * B.x / B.z, fy0 * B.x / B.z, 4.0) * 0.5 + h3 * 0.5;
    if (C.x > 0.5) key = startAt(C.x, ctr.x + (fx0 + 0.5) * B.x, ctr.y + (fy0 + 0.5) * B.x) * 0.7 + h3 * 0.3;
    float q = clamp((f - key * 0.7) / 0.3, 0.0, 1.0);
    if (q <= 0.0) return 0.0;
    if (q >= 0.999) return 1.0;
    float ex = gx - (fx0 + 0.5 + (ghash(fx0, fy0, 1.0) - 0.5) * 0.3);
    float ey = gy - (fy0 + 0.5 + (ghash(fx0, fy0, 2.0) - 0.5) * 0.3);
    float r = q * (0.95 + 0.25 * (1.0 - q) * sin(T * (B.y * t + h3)));
    return sm(-s, s, (r - shapeLen(ex, ey, B.w)) * B.x);""") { g ->
            f4("B", (0.015f + g.p("size") * 0.06f) * g.u, g.i("twinkle").toFloat(), 0.3f * g.rad, g.i("shape").toFloat())
            f4("C", g.i("order").toFloat())
        },
        EffectType.TYPEWRITER_STAMP_IN to wipe("""
    float gx = (x - bnd.x) / B.x; float gy = (y - bnd.y) / B.y;
    float ix = clamp(floor(gx), 0.0, B.z - 1.0); float iy = clamp(floor(gy), 0.0, B.w - 1.0);
    float at = iy * B.z + ix;
    if (C.y > 2.5) at = ghash(ix, iy, 3.0) * (B.z * B.w - 1.0);
    else if (C.y > 1.5) at = iy * B.z + (mod(iy, 2.0) < 0.5 ? ix : B.z - 1.0 - ix);
    else if (C.y > 0.5) at = ix * B.w + iy;
    float ph = clamp(C.x - at, 0.0, 1.0);
    if (ph <= 0.0) return 0.0;
    if (ph >= 0.34) return 1.0;
    float sz = 0.7 + 0.3 * sm(0.0, 1.0, ph * 3.0);
    float jx = (ghash(ix, iy, 1.0) - 0.5) * 0.08 * B.x * C.z;
    float jy = (ghash(ix, iy, 2.0) - 0.5) * 0.08 * B.y * C.z;
    float lx = (gx - ix - 0.5) * B.x - jx; float ly = (gy - iy - 0.5) * B.y - jy;
    return sm(-s, s, min(B.x * 0.5 * sz - abs(lx), B.y * 0.5 * sz - abs(ly)));""") { g ->
            val cw = (0.04f + g.p("size") * 0.2f) * g.u; val chh = cw * 1.25f
            val nc = max(1f, ceil(g.bounds.width() / cw)); val nr = max(1f, ceil(g.bounds.height() / chh))
            f4("B", cw, chh, nc, nr)
            f4("C", g.rev.first * nc * nr, g.i("order").toFloat(), g.p("jit"))
        },
        EffectType.FLASHBANG_IN to wipe("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float c = abs(cos(atan(dy, dx) * B.x * 0.5)); float c2 = c * c; float c4 = c2 * c2;
    return sm(-s, s, B.y * (1.0 + B.z * (c4 * c4 - 0.4)) - length(float2(dx, dy)));""") { g ->
            val k = 1f - g.rev.first; val e = 1f - k * k * k * k
            f4("B", g.i("rays").coerceAtLeast(1).toFloat(), e * g.t2Far() * 1.25f, g.p("spike") * (1f - e))
        },
        EffectType.LENS_WIPE_SMEAR to wipe("""
    float bw = bnd.z - bnd.x; float hb = B.y * 0.65;
    float k0 = floor((y - bnd.y) / B.y);
    float best = 0.0;
    for (int j = -1; j <= 1; j++) {
        float k = k0 + float(j);
        if (k >= 0.0 && k < B.x) {
            float pk = clamp(B.z - k, 0.0, 1.0);
            if (pk > 0.0) {
                float dyb = y - (bnd.y + (k + 0.5) * B.y);
                float wav = (gnoise(x / B.w, k * 7.0, 3.0) - 0.5) * 0.2 * B.y;
                float inBand = sm(-s, s, hb + wav - abs(dyb));
                float xx = mod(k, 2.0) < 0.5 ? x - bnd.x : bnd.z - x;
                float rel = dyb / hb;
                float xe = -0.2 * bw + pk * bw * 1.4 - C.x * bw * rel * rel + pk * max(0.0, C.x - 0.15) * bw;
                best = max(best, min(inBand, sm(-s, s, xe - xx)));
            }
        }
    }
    return best;""") { g ->
            val ns = g.i("strokes").coerceAtLeast(1)
            f4("B", ns.toFloat(), g.bounds.height() / ns, g.rev.first * ns, 0.1f * g.rad)
            f4("C", g.p("bow"))
        },
    )
}
