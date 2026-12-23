package com.subspace.stickerlab.anim

import android.graphics.RenderEffect
import android.graphics.RuntimeShader

/**
 * The distance to the shape's edge on the GPU (what [Px.distance] gives the CPU effects), by
 * jump flooding: a few passes, each looking 9 ways at a halving step for the nearest seed.
 *
 * A shader effect sees only its own node, so the passes work on a *pack*: a node twice as wide
 * as the layer, the layer as it is on the left (every pass hands it on untouched) and the field
 * on the right: per pixel the offset to its nearest seed, 12 bits per axis in r, g, b (alpha
 * stays 1, so nothing is premultiplied away). The effect's own shader then reads the layer's
 * colors and the distances from the same input ([LIB]'s `dist`).
 */
object GpuDistance {
    /** Offsets ±2047 px in r, g, b: high 8 bits of x in r, of y in g, the low 4 of each in b. */
    private const val CODE = """
float2 dfDec(float4 v) {
    float3 b = floor(v.rgb * 255.0 + 0.5);
    float lx = floor(b.b / 16.0); float ly = b.b - lx * 16.0;
    return float2(b.r * 16.0 + lx, b.g * 16.0 + ly) - 2048.0;
}
half4 dfEnc(float2 o) {
    float2 e = o + 2048.0; float2 hi = floor(e / 16.0); float2 lo = e - hi * 16.0;
    return half4(float4(hi.x / 255.0, hi.y / 255.0, (lo.x * 16.0 + lo.y) / 255.0, 1.0));
}
"""

    /** Seeds: the shape's pixels (alpha ≥ 128, as the CPU) for distances outside it, the others for inside. */
    const val SEEDS = """
uniform shader content;
uniform float W;
uniform float outside;
uniform float H;
""" + CODE + """
half4 main(float2 p) {
    if (p.x < W) return content.eval(p);
    bool ins = float(content.eval(p).a) * 255.0 >= 127.5;
    if (outside > 1.5) {
        // the outline: pixels of the shape next to one that is not
        bool edge = false;
        if (ins) for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
            float2 s = p + float2(float(i), float(j));
            if (s.x > W && s.x < 2.0 * W && s.y > 0.0 && s.y < H && float(content.eval(s).a) * 255.0 < 127.5) edge = true;
        }
        return edge ? dfEnc(float2(0.0)) : dfEnc(float2(-2048.0));
    }
    return ins == (outside > 0.5) ? dfEnc(float2(0.0)) : dfEnc(float2(-2048.0));
}"""

    const val STEP = """
uniform shader content;
uniform float W;
uniform float H;
uniform float stp;
uniform float steps8;
""" + CODE + """
half4 main(float2 p) {
    if (p.x < W) return content.eval(p);
    float2 q = floor(p) + 0.5;
    float best = 1e12; float2 bo = float2(-2048.0);
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            float2 s = q + float2(float(i), float(j)) * stp;
            if (s.x < W || s.x > 2.0 * W || s.y < 0.0 || s.y > H) continue;
            float2 o = dfDec(float4(content.eval(s)));
            if (o.x < -2047.5) continue;
            o += s - q;
            // nearest in a straight line, or going in 8 directions as [Px.distance] does
            float2 b = abs(o);
            float d = steps8 > 0.5 ? max(b.x, b.y) + 0.414 * min(b.x, b.y) : dot(o, o);
            if (d < best && abs(o.x) < 2047.0 && abs(o.y) < 2047.0) { best = d; bo = o; }
        }
    }
    return dfEnc(bo);
}"""

    /**
     * For a pass reading a pack (its `wh` = the layer's size): `dist(x, y)` at a whole pixel = the
     * distance to the nearest seed as [Px.distance] gives it (the frame's edge counts as outside
     * for distances inside), at most `dfCap`.
     */
    const val LIB = """
uniform float dfCap;
uniform float dfIn;
""" + CODE + """
float dist(float x, float y) {
    float2 q = float2(clamp(x, 0.0, wh.x - 1.0) + 0.5 + wh.x, clamp(y, 0.0, wh.y - 1.0) + 0.5);
    float2 o = dfDec(float4(content.eval(q)));
    float d = o.x < -2047.5 ? 1e9 : length(o);
    if (dfIn > 0.5) d = min(d, min(min(x, y), min(wh.x - 1.0 - x, wh.y - 1.0 - y)) + 1.0);
    return min(d, dfCap);
}
"""

    /**
     * On a pack of the outline (`outside` = 2; after [LIB]), both going in 8 directions as
     * [Px.distance] does: `distOut` = how far a pixel is from the shape (0 on it), `distIn` = how
     * far inside it (0 outside; the frame's edge counts as outside), each at most `dfCap`.
     */
    const val OUTLINE = """
float distEdge(float x, float y) {
    float2 o = dfDec(float4(content.eval(float2(x + 0.5 + wh.x, y + 0.5))));
    if (o.x < -2047.5) return dfCap;
    o = abs(o);
    return max(o.x, o.y) + 0.414 * min(o.x, o.y);
}
bool onShape(float x, float y) { return float(content.eval(float2(x + 0.5, y + 0.5)).a) * 255.0 >= 127.5; }
float distOut(float x, float y) { return onShape(x, y) ? 0.0 : min(distEdge(x, y), dfCap); }
float distIn(float x, float y) {
    if (!onShape(x, y)) return 0.0;
    return min(min(distEdge(x, y), min(min(x, y), min(wh.x - 1.0 - x, wh.y - 1.0 - y))) + 1.0, dfCap);
}
"""

    fun sources(): Map<String, String> = mapOf("distance seeds" to SEEDS, "distance step" to STEP)

    /** [src] drawn into a new node of its own size with [shader] over it. */
    fun pass(fx: GpuEffects, src: NodeLayer, shader: RuntimeShader): NodeLayer {
        val s = fx.nodeSurface(src.w, src.h)
        src.draw(s.canvas, 0f, 0f, null)
        val l = s.finish() as NodeLayer
        l.node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"))
        return l
    }

    /**
     * The pack of [src] (see above) with distances to the shape ([outside]) or to what is not the
     * shape, reaching [reach] px (farther: not found), the nearest one by the CPU's 8 directions when [steps8]; [outline]:
     * to the shape's outline, from both sides ([OUTLINE]); null = the shaders do not compile here.
     */
    fun pack(fx: GpuEffects, src: Layer, outside: Boolean, reach: Float, steps8: Boolean = false, outline: Boolean = false): NodeLayer? {
        val w = fx.w; val h = fx.h
        val r = reach.coerceIn(1f, 2046f)
        val seeds = GpuPorts.make("distance seeds", EdgeClamp.wide(SEEDS)) {
            setFloatUniform("W", w.toFloat()); setFloatUniform("H", h.toFloat()); setFloatUniform("outside", if (outline) 2f else if (outside) 1f else 0f)
        } ?: return null
        val s = fx.nodeSurface(w * 2, h)
        for (x in floatArrayOf(0f, w.toFloat())) {
            // a layer may have no edge ([ShaderLayer])
            s.canvas.save(); s.canvas.clipRect(x, 0f, x + w, h.toFloat())
            src.draw(s.canvas, x, 0f, null)
            s.canvas.restore()
        }
        var l = s.finish() as NodeLayer
        l.node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(seeds, "content"))
        // steps: the largest power of two within reach, halving to 1, then 1 again (fixes the few JFA misses)
        var st = Integer.highestOneBit(kotlin.math.ceil(r).toInt()).coerceAtLeast(1)
        val steps = ArrayList<Int>()
        while (st >= 1) { steps += st; st /= 2 }
        steps += 1
        for (k in steps) {
            val sh = GpuPorts.make("distance step", EdgeClamp.wide(STEP)) {
                setFloatUniform("W", w.toFloat()); setFloatUniform("H", h.toFloat()); setFloatUniform("stp", k.toFloat()); setFloatUniform("steps8", if (steps8) 1f else 0f)
            } ?: return null
            l = pass(fx, l, sh)
        }
        return l
    }

    private const val SHOW = """
uniform shader content;
uniform float2 wh;
""" + LIB + """
half4 main(float2 p) {
    if (p.x >= wh.x) return half4(0);
    float v = dist(floor(p.x), floor(p.y)) / dfCap;
    return half4(v, v, v, 1.0);
}"""

    /**
     * Debug builds, at start: the distances of a test shape on the GPU against [Px.distance]
     * (inside and outside), logged (tag GpuPorts). The CPU's chamfer steps are 1 and 1.414, so
     * it is a little longer on slants than the true distance the GPU finds: a few % is right.
     */
    fun selfTest() {
        val w = 300; val h = 200; val cap = 60f
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val bc = android.graphics.Canvas(bmp)
        val pt = android.graphics.Paint().apply { isAntiAlias = false; color = android.graphics.Color.RED }
        bc.drawCircle(90f, 100f, 60f, pt)
        bc.drawRect(150f, 30f, 260f, 90f, pt)
        bc.drawRect(170f, 120f, 280f, 126f, pt)
        val px = IntArray(w * h); bmp.getPixels(px, 0, w, 0, 0, w, h)
        for (outside in listOf(true, false)) {
            val cpu = Px.distance(px, w, h, outside = outside, cap = cap)
            val pool = NodePool()
            val fx = GpuEffects(w, h, pool)
            val s = fx.nodeSurface(w, h)
            s.canvas.drawBitmap(bmp, 0f, 0f, null)
            val t0 = System.nanoTime()
            val pack = pack(fx, s.finish(), outside, cap)
            val show = GpuPorts.make("distance show", SHOW) {
                setFloatUniform("wh", w.toFloat(), h.toFloat()); setFloatUniform("dfCap", cap); setFloatUniform("dfIn", if (outside) 0f else 1f)
            }
            if (pack == null || show == null) { android.util.Log.w("GpuPorts", "distance self test: shaders do not compile"); return }
            val out = pass(fx, pack, show)
            val res = GpuFx.render(w, h) { c -> out.draw(c, 0f, 0f, null) }
            val ms = (System.nanoTime() - t0) / 1e6
            pool.reset()
            if (res == null) { android.util.Log.w("GpuPorts", "distance self test: GPU off"); return }
            val gp = IntArray(w * h); res.getPixels(gp, 0, w, 0, 0, w, h)
            var maxD = 0f; var sum = 0f; var n = 0; var worst = -1
            for (i in gp.indices) {
                val g = ((gp[i] shr 16) and 0xFF) / 255f * cap
                val d = kotlin.math.abs(g - cpu[i])
                if (d > maxD) { maxD = d; worst = i }
                sum += d; n++
            }
            android.util.Log.i("GpuPorts", "distance self test (${if (outside) "outside" else "inside"}, cap $cap): mean diff %.2f px, max %.2f px at (%d,%d) cpu %.2f, %.0f ms"
                .format(sum / n, maxD, worst % w, worst / w, cpu[worst.coerceAtLeast(0)], ms))
        }
    }
}
