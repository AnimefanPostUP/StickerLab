package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

/**
 * distance-based passes of GenFx14b / GenFx14c (FUR, FEATHER_EDGES, LETTERPRESS, COLORING_BOOK, TORN_PAPER).
 */
object GpuPassesDist2c {
    private const val TAU = 6.2831855f

    val PORTS: Map<EffectType, DistPort> = mapOf(
        EffectType.FEATHER_EDGES to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float nz = gnoise(x / A.z + B.x, y / A.z + B.y, 4.0);
    float f = A.x * (1.0 - A.y * 0.6 + A.y * 1.2 * nz);
    float k = sm(0.0, max(1.0, f), dist(x, y));
    if (A.w > 0.5) {
        float ax = (x - bnd.x) / (bnd.z - bnd.x); float ay = (y - bnd.y) / (bnd.w - bnd.y);
        k = mix(1.0, k, sm(0.35, 0.75, A.w < 1.5 ? 1.0 - ay : (A.w < 2.5 ? ay : (A.w < 3.5 ? 1.0 - ax : ax))));
    }
    return o4(c.rgb, c.a * k);""") { g ->
            val fe = max(2f, (0.01f + g.p("size") * 0.12f) * g.u)
            val a = TAU * g.n * g.t
            f4("A", fe, g.p("wisps"), max(3f, g.u * 0.04f * g.p("grain")), g.i("side").toFloat())
            if (g.sp == 0) f4("B") else f4("B", 1.2f * cos(a), 1.2f * sin(a))
        }, outside = false) { max(2f, (0.01f + p("size") * 0.12f) * u) * 1.6f + 2f },

        EffectType.LETTERPRESS to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    if (x < 1.0 || y < 1.0 || x >= wh.x - 1.0 || y >= wh.y - 1.0) return half4(0);
    float bev = A.x;
    float d0 = dist(x, y);
    float gx = dist(x + 1.0, y) - dist(x - 1.0, y); float gy = dist(x, y + 1.0) - dist(x, y - 1.0);
    float shade = clamp(1.0 - amt * A.z * (gx + gy) * (1.0 - clamp(d0 / bev, 0.0, 1.0)) - amt * 0.08, 0.0, 1.0);
    float speck = ghash(x, y, 3.0) < A.w ? 0.5 : 1.0;
    float inkK = clamp((1.0 - lum(c.rgb)) * 1.4, 0.0, 1.0) * speck;
    float3 ink1 = mix(c1.rgb, c.rgb, A.y);
    float3 base = mix(c2.rgb, ink1, inkK * 0.9);
    float k = shade * (0.97 + 0.06 * ghash(floor(x / 2.0), floor(y / 2.0), 4.0));
    return o4(base * k, c.a);""", "uniform float4 c1;\nuniform float4 c2;\n") { g ->
            f4("A", max(2f, g.u * 0.02f * g.p("rim")), g.p("keep"), (if (g.i("out") == 1) -1f else 1f) * 0.22f, g.p("patchy"))
            color4("c1", g.col("ink")); color4("c2", g.col("paper"))
        }, outside = false) { max(2f, u * 0.02f * p("rim")) * 2f },

        EffectType.COLORING_BOOK to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    if (x < 1.0 || y < 1.0 || x >= wh.x - 1.0 || y >= wh.y - 1.0) return half4(0);
    float e = max(abs(lum(at(x + 1.0, y).rgb) - lum(at(x - 1.0, y).rgb)), abs(lum(at(x, y + 1.0).rgb) - lum(at(x, y - 1.0).rgb)));
    if (dist(x, y) < A.x || e > 0.22) return o4(lc.rgb, c.a);
    float sc = A.w;
    float ox = tr((gnoise(x / sc, y / sc, 3.0 + B.x) - 0.5) * 2.0 * A.y);
    float oy = tr((gnoise(x / sc, y / sc, 9.0 + B.x) - 0.5) * 2.0 * A.y);
    float4 cs = at(x + ox, y + oy);
    bool has = a8(cs) > 128.0 && !(a8(cs) > 254.5 && min(cs.r, min(cs.g, cs.b)) > 254.5 / 255.0);
    bool hatch = B.y > 1.5 || fract((x + y) / A.z + gnoise(x / sc, y / sc, 5.0 + B.x) * 2.0) < (B.y > 0.5 ? 0.4 : 0.7) ||
        (B.y > 0.5 && fract((x - y) / A.z + gnoise(x / sc, y / sc, 6.0 + B.x) * 2.0) < 0.4);
    bool cover = gfbm(x / sc, y / sc, 7.0) < amt * 0.85 + 0.15;
    float3 o = pc.rgb;
    if (hatch && cover && has) o = mix(sat(cs.rgb, 1.2), float3(1.0), 0.15);
    return o4(o, c.a);""", "uniform float4 lc;\nuniform float4 pc;\n") { g ->
            val lw = max(1f, (0.003f + g.p("size") * 0.012f) * g.u)
            val st = if (g.sp == 0) 0 else g.step(g.n)
            f4("A", lw, g.p("sloppy") * g.u * 0.025f, max(2f, g.u * 0.012f * g.p("stroke")), max(4f, g.u * 0.08f))
            f4("B", st.toFloat(), g.i("fill").toFloat()); color4("lc", g.col("line")); color4("pc", g.col("paper"))
        }, outside = false) { max(1f, (0.003f + p("size") * 0.012f) * u) + 2f },

        EffectType.TORN_PAPER to DistPort(Port("""
    float4 c = here(p);
    if (none(c)) return half4(0);
    float tear = A.x * (0.4 + 1.2 * gfbm(x / A.y, y / A.y, 3.0));
    float dd = dist(x, y);
    if (dd < tear * A.z) return half4(0);
    if (dd < tear) return o4(c1.rgb * (1.0 - A.w + A.w * ghash(x, y, 4.0)), c.a);
    float sk = 1.0 - B.x * clamp(1.0 - (dd - tear) / (A.x * 0.4), 0.0, 1.0);
    return half4(c.rgb * c.a * sk, c.a);""", "uniform float4 c1;\n") { g ->
            f4("A", max(2f, (0.008f + g.p("size") * 0.05f) * g.u), max(3f, g.u * (0.015f + 0.05f * (1f - g.p("rough")))), g.p("cut"), 0.08f * g.p("fiber")); f4("B", g.p("shade") * 0.7f)
            color4("c1", g.col("paper"))
        }, outside = false) { max(2f, (0.008f + p("size") * 0.05f) * u) * 2f + 2f },

        EffectType.FUR to DistPort(Port("""
    float4 c = here(p);
    float len = A.x;
    float turns = turnsOf(y + 0.5 - ctr.y, x + 0.5 - ctr.x);
    if (!none(c)) {
        float r = length(float2(x - ctr.x, y - ctr.y));
        float str = gnoise(turns * A.z * 0.5, r / (len * 1.5), 3.0);
        return o4(c.rgb * (0.85 + 0.3 * str), c.a);
    }
    float dd = dist(x, y);
    if (dd <= 0.0 || dd > len) return half4(0);
    float sway = sp == 0.0 ? 0.0 : B.y * sin(B.x + y / (len * 3.0)) * (dd / len);
    float a = turns * A.z + sway;
    float id = floor(a); float fa = a - id;
    if (ghash(id, 1.0, 0.0) > A.y) return half4(0);
    float hl = len * (0.45 + 0.55 * ghash(id, 2.0, 0.0));
    if (dd > hl || fa > 0.55) return half4(0);
    float dx = ctr.x - x; float dy = ctr.y - y; float dl = max(1.0, length(float2(dx, dy)));
    float4 hit = float4(0.0); bool found = false;
    for (int i = 1; i <= 128; i++) {
        float k = float(i);
        if (k > dd + 2.0) break;
        float4 q = at(tr(x + dx / dl * k), tr(y + dy / dl * k));
        if (a8(q) > 128.0) { hit = q; found = true; break; }
    }
    if (!found) return half4(0);
    float q = dd / hl;
    if (B.z > 0.5) hit.rgb = mix(hit.rgb, C.rgb, q);
    return o4(hit.rgb * (1.0 - 0.35 * q), (1.0 - q * q) * clamp(min(fa, 0.55 - fa) * 10.0, 0.0, 1.0));""") { g ->
            val len = max(2f, (0.01f + g.p("size") * 0.06f) * g.u); val dense = 0.3f + 0.6f * g.p("dense")
            val hw = max(1f, g.u * 0.004f * g.p("thick")); val per = max(8f, floor(TAU * g.rad / (hw * 2.5f)))
            f4("A", len, dense, per)
            f4("B", TAU * g.n * g.t, 0.25f * g.p("sway"), if (g.i("two") == 1) 1f else 0f); color4("C", g.col("tip"))
        }, outside = true) { max(2f, (0.01f + p("size") * 0.06f) * u) + 2f },
    )
}
