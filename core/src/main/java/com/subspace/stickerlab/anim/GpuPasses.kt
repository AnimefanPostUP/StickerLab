package com.subspace.stickerlab.anim

import android.graphics.Canvas
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.common
import com.subspace.stickerlab.data.EffectType

/**
 * The generated passes ([GenK.Pass]) on the GPU: shaders over the layer (see [GpuGen] for the
 * shared uniforms and helpers, [GpuEffects.drawShader] to draw one). The ports live in [GpuPassesPorts].
 *
 * A pass body is the body of `half4 main(float2 p)` with `x`, `y` = the pixel's whole-number position
 * (as the CPU loop's x, y) already declared; it returns the premultiplied result (use `o4(rgb, a)` for
 * a straight color). [PLIB] has the pixel readers: `here(p)`, `at(x, y)` (0 outside, as [Gx.at]),
 * `smp(x, y)` (bilinear, as [Gx.sample]), `blockAvg` (as [Gx.blockAvg]), `sobel` (as [Px.edges] of the
 * alpha-weighted lums) and `blurLum` (a sparse-tap stand-in for [Px.blur] of the lums). `wh` = layer size.
 */
object GpuPasses {
    const val PLIB = """
float sm(float e0, float e1, float v) { float k = clamp((v - e0) / (e1 - e0), 0.0, 1.0); return k * k * (3.0 - 2.0 * k); }
float a8(float4 c) { return floor(c.a * 255.0 + 0.5); }
bool none(float4 c) { return c.a < 0.5 / 255.0; }
float tr(float v) { return v < 0.0 ? ceil(v) : floor(v); }
float4 unp(float4 c) { return c.a > 0.0 ? float4(clamp(c.rgb / c.a, 0.0, 1.0), c.a) : float4(0.0); }
float4 here(float2 p) { return unp(float4(content.eval(p))); }
float4 at(float x, float y) {
    if (x < 0.0 || y < 0.0 || x >= wh.x || y >= wh.y) return float4(0.0);
    return unp(float4(content.eval(float2(x + 0.5, y + 0.5))));
}
float4 atc(float x, float y) { return at(clamp(x, 0.0, wh.x - 1.0), clamp(y, 0.0, wh.y - 1.0)); }
float4 smp(float x, float y) { return unp(float4(content.eval(float2(x, y)))); }
half4 o4(float3 c, float a) { float k = clamp(a, 0.0, 1.0); return half4(clamp(c, 0.0, 1.0) * k, k); }
float pfbm(float x, float y, float s) {
    return gnoise(x, y, s) * 0.57 + gnoise(x * 2.03, y * 2.03, s + 7.0) * 0.29 + gnoise(x * 4.1, y * 4.1, s + 13.0) * 0.14;
}
// average color (alpha weighted, straight) of the s x s block at (x0, y0); alpha = coverage
float4 blockAvg2(float x0, float y0, float sw, float sh) {
    float st = max(1.0, floor(sw / 6.0)); float su = max(1.0, floor(sh / 6.0));
    float xe = min(wh.x, x0 + sw); float ye = min(wh.y, y0 + sh);
    float sa = 0.0; float3 sc = float3(0.0); float cnt = 0.0;
    for (int j = 0; j < 12; j++) {
        float yy = y0 + float(j) * su;
        if (yy >= ye) break;
        for (int i = 0; i < 12; i++) {
            float xx = x0 + float(i) * st;
            if (xx >= xe) break;
            float4 v = float4(content.eval(float2(xx + 0.5, yy + 0.5)));
            if (xx >= 0.0 && yy >= 0.0) { sa += v.a; sc += v.rgb; }
            cnt += 1.0;
        }
    }
    if (sa * 255.0 <= 0.5 || cnt < 0.5) return float4(0.0);
    return float4(clamp(sc / sa, 0.0, 1.0), sa / cnt);
}
float4 blockAvg(float x0, float y0, float s) { return blockAvg2(x0, y0, s, s); }
float lw(float x, float y) { float4 v = atc(x, y); return lum(v.rgb) * v.a; }
float sobel(float x, float y) {
    float gx = lw(x + 1.0, y - 1.0) + 2.0 * lw(x + 1.0, y) + lw(x + 1.0, y + 1.0) - lw(x - 1.0, y - 1.0) - 2.0 * lw(x - 1.0, y) - lw(x - 1.0, y + 1.0);
    float gy = lw(x - 1.0, y + 1.0) + 2.0 * lw(x, y + 1.0) + lw(x + 1.0, y + 1.0) - lw(x - 1.0, y - 1.0) - 2.0 * lw(x, y - 1.0) - lw(x + 1.0, y - 1.0);
    return sqrt(gx * gx + gy * gy);
}
// Px.blur (box radius r, twice = a triangle over -2r..2r) of the lums, with at most 9 x 9 taps
float blurLum(float x, float y, float r, float wtd) {
    float stp = max(1.0, r * 0.5); float n = floor(2.0 * r / stp + 1e-3); float rw = 2.0 * r + 1.0;
    float sum = 0.0; float ws = 0.0;
    for (int j = -4; j <= 4; j++) {
        float oy = float(j) * stp;
        if (abs(float(j)) <= n) {
            for (int i = -4; i <= 4; i++) {
                float ox = float(i) * stp;
                if (abs(float(i)) <= n) {
                    float wt = max(0.0, rw - abs(ox)) * max(0.0, rw - abs(oy));
                    float4 v = atc(x + ox, y + oy);
                    sum += wt * lum(v.rgb) * (wtd > 0.5 ? v.a : 1.0); ws += wt;
                }
            }
        }
    }
    return sum / max(ws, 1e-6);
}
"""

    private fun src(port: Port): String = GpuGen.UNIFORMS + "uniform float2 wh;\n" + GpuGen.LIB + PLIB + port.decl + "\n" +
        "half4 main(float2 p) {\n    float x = floor(p.x); float y = floor(p.y);\n" + port.body + "\n}\n"

    /** A pass reading a [GpuDistance] pack: nothing on the pack's right half (the field). */
    fun distSrc(d: GpuPassesDist.DistPort): String = d.port.let { port -> EdgeClamp.wide(GpuGen.UNIFORMS) + "uniform float2 wh;\n" + GpuGen.LIB + PLIB + GpuDistance.LIB + (if (d.outline) GpuDistance.OUTLINE else "") + port.decl + "\n" +
        "half4 main(float2 p) {\n    if (p.x >= wh.x) return half4(0);\n    float x = floor(p.x); float y = floor(p.y);\n" + port.body + "\n}\n" }

    private val cache = HashMap<EffectType, String>()

    /** Every pass shader source by name (for [GpuGen.selfCheck]). */
    /** Ports added per effect file (each object is one file's ports; see the files). */
    private val EXTRA: Map<EffectType, Port> by lazy {
        GpuPasses11.PORTS + GpuPasses12.PORTS + GpuPasses13.PORTS + GpuPasses14a.PORTS + GpuPasses14bc.PORTS + GpuPasses15.PORTS + GpuPassesExt1.PORTS + GpuPassesExt2.PORTS + GpuPassesExt3.PORTS_PLAIN + GpuPassesExt4.PORTS + GpuExtMisc.PASS + GpuPassesExt5.PORTS + GpuBatch1.PASS + GpuBatch2.PASS + GpuBatch3.PASS + GpuBatch4.PASS + GpuBatch5.PASS + GpuBatch6.PASS + GpuBatch7.PASS + GpuBatch8.PASS + GpuBatch9.PASS + GpuBatch10.PASS + GpuBatch11.PASS + GpuBatch12.PASS + GpuBatch13.PASS + LensShaders.PORTS
    }
    private val EXTRA_DIST: Map<EffectType, GpuPassesDist.DistPort> by lazy { GpuPassesStyle.PORTS + GpuPassesDist2a.PORTS + GpuPassesDist2b.PORTS + GpuPassesDist2c.PORTS + GpuPassesExt2.DIST + GpuPassesExt3.PORTS + GpuPassesExt4.DIST + GpuPassesExt5.DIST + GpuBatch1.DIST + GpuBatch2.DIST + GpuBatch3.DIST + GpuBatch4.DIST + GpuBatch5.DIST + GpuBatch6.DIST + GpuBatch7.DIST + GpuBatch8.DIST + GpuBatch9.DIST + GpuBatch10.DIST + GpuBatch11.DIST + GpuBatch12.DIST + GpuBatch13.DIST + GpuEdgePassPorts.DIST + GpuEdgePassPorts2.DIST + GpuEdgeInwardPorts.DIST }

    fun sources(): Map<String, String> = GpuPassesPorts.PORTS.entries.associate { (k, v) -> "pass $k" to src(v) } +
        EXTRA.entries.associate { (k, v) -> "pass $k" to src(v) } +
        EXTRA_DIST.entries.associate { (k, v) -> "pass $k" to distSrc(v) } +
        GpuFireSmear.PORTS.entries.associate { (k, v) -> "pass $k" to src(v) } +
        GpuPassesDist.PORTS.entries.associate { (k, v) -> "pass $k" to distSrc(v) } + GpuDistance.sources() +
        (GpuPassesEdges.DIST + GpuPassesEdges.OUTLINED).entries.associate { (k, v) -> "pass $k" to distSrc(v) } + GpuPassesEdges.sources() +
        EXTRA_DIST.entries.mapNotNull { (k, v) -> GpuPassesEdges.onRelief(v)?.let { "relief $k" to it } } + GpuChains.sources() + DepthFx.sources()

    /** Draws [type]'s pass of the layer into [c] on the GPU; null = not ported (drawn on the CPU). */
    fun draw(fx: GpuEffects, type: EffectType, g: Gx, c: Canvas): Effects.Out? {
        DepthFx.draw(fx, type, g, c)?.let { return it }
        if (GpuFast.passes) {
            if (type == EffectType.NEON_EDGES) {
                GpuPassesEdges.neonEdges(fx, g)?.draw(c, 0f, 0f, null) ?: return null
                return Effects.Out.DRAWN
            }
            if (type == EffectType.RELIGHT) {
                if (GpuPassesEdges.relightWhole(fx, g, c)) return Effects.Out.DRAWN
                GpuPassesEdges.relight(fx, g)?.draw(c, 0f, 0f, null) ?: return null
                return Effects.Out.DRAWN
            }
            GpuPassesEdges.OUTLINED[type]?.let { return drawDist(fx, type, it, g, c) }
            if (GpuFast.passesFor(type, maxOf(g.w, g.h))) EXTRA_DIST[type]?.let { d -> drawRelief(fx, type, d, g, c)?.let { return it } }
        }
        // (too wide a smoothing for the taps of one pass)
        else EXTRA_DIST[type]?.takeIf { it.soft != null }?.let { d -> drawRelief(fx, type, d, g, c)?.let { return it } }
        if (GpuFast.tendrils) GpuPassesEdges.DIST[type]?.let { return drawDist(fx, type, it, g, c) }
        (GpuPassesDist.PORTS[type] ?: EXTRA_DIST[type])?.let { return drawDist(fx, type, it, g, c) }
        val port = GpuPassesPorts.PORTS[type] ?: GpuFireSmear.PORTS[type] ?: EXTRA[type] ?: return null
        val src = synchronized(cache) { cache.getOrPut(type) { src(port) } }
        val name = "pass ${type.name.lowercase()}"
        val setup: android.graphics.RuntimeShader.() -> Unit = {
            common(g, port)
            setFloatUniform("wh", g.w.toFloat(), g.h.toFloat())
        }
        if (fx.whole(name, src, g.ctx.layer, c, setup = setup)) return Effects.Out.DRAWN
        val sh = GpuPorts.make(name, src, setup) ?: return null
        fx.drawInPlace(g.ctx.layer, sh, c)
        return Effects.Out.DRAWN
    }

    /** A material look on a surface blurred in passes of its own; null = it has no surface, or its shaders do not compile here. */
    private fun drawRelief(fx: GpuEffects, type: EffectType, d: GpuPassesDist.DistPort, g: Gx, c: Canvas): Effects.Out? {
        // Wigglegram's depth is the brightness instead
        if (type == EffectType.WIGGLEGRAM && g.i("depth") == 1) return null
        val src = synchronized(reliefs) { reliefs.getOrPut(type) { GpuPassesEdges.onRelief(d) ?: "" } }
        if (src.isEmpty()) return null
        val cap = d.cap(g)
        val name = "relief ${type.name.lowercase()}"
        val setup: android.graphics.RuntimeShader.() -> Unit = {
            common(g, d.port)
            setFloatUniform("wh", g.w.toFloat(), g.h.toFloat())
        }
        fun packed() = GpuPassesEdges.relief(fx, g, cap, d.soft?.invoke(g) ?: 0.15f)
        if (fx.whole(name, src, g.ctx.layer, c, ::packed, setup)) return Effects.Out.DRAWN
        val sh = GpuPorts.make(name, src, setup) ?: return null
        val pack = packed() ?: return null
        GpuDistance.pass(fx, pack, sh).draw(c, 0f, 0f, null)
        return Effects.Out.DRAWN
    }

    private val reliefs = HashMap<EffectType, String>()

    private fun drawDist(fx: GpuEffects, type: EffectType, d: GpuPassesDist.DistPort, g: Gx, c: Canvas): Effects.Out? {
        val src = synchronized(cache) { cache.getOrPut(type) { distSrc(d) } }
        val cap = d.cap(g)
        val name = "pass ${type.name.lowercase()}"
        val setup: android.graphics.RuntimeShader.() -> Unit = {
            common(g, d.port)
            setFloatUniform("wh", g.w.toFloat(), g.h.toFloat())
            setFloatUniform("dfCap", cap)
            setFloatUniform("dfIn", if (d.outside) 0f else 1f)
        }
        fun packed() = GpuDistance.pack(fx, g.ctx.layer, d.outside, cap, steps8 = d.outline, outline = d.outline)
        if (fx.whole(name, src, g.ctx.layer, c, ::packed, setup)) return Effects.Out.DRAWN
        val sh = GpuPorts.make(name, src, setup) ?: return null
        val pack = packed() ?: return null
        fx.inPlace(c) { GpuDistance.pass(fx, pack, sh).draw(c, 0f, 0f, null) }
        return Effects.Out.DRAWN
    }
}
