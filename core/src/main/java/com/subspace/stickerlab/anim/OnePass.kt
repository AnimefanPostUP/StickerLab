package com.subspace.stickerlab.anim

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import kotlin.math.cos
import kotlin.math.sin

/**
 * Layers of light added up by one shader ([GpuFast.light]; Glare): they lie in one node, the
 * shader reads each turned back and as strong as it is wanted. One by one each needed a picture
 * to be turned in and, for a strength above 1, another full copy per step of it.
 */
object OnePass {
    /** The most parts of one sum. */
    const val PARTS = 5
    /** The most strength of a part (Glare: 2 × 2.5). */
    const val STEPS = 5
    /** The biggest node side, and the most pixels of a node with several layers in it (64 MB). */
    private const val MAX_SIDE = 8192
    private const val MAX_PIXELS = 16L shl 20

    fun fits(w: Int, h: Int) = w <= MAX_SIDE && h <= MAX_SIDE && w.toLong() * h <= MAX_PIXELS

    const val SUM = """
uniform shader atlas;
uniform float2 wh;
uniform float2 mid;
uniform float pad;
uniform float4 cell[$PARTS];
uniform float4 turn[$PARTS];
float4 r8(float4 v) { return floor(clamp(v, 0.0, 1.0) * 255.0 + 0.5) / 255.0; }
half4 main(float2 p) {
    if (p.x < 0.0 || p.y < 0.0 || p.x >= wh.x || p.y >= wh.y) return half4(0.0);
    float4 acc = float4(0.0);
    for (int i = 0; i < $PARTS; i++) {
        float k = cell[i].z;
        if (k > 0.0) {
            float2 d = p - mid;
            float2 q = mid + float2(d.x * turn[i].x + d.y * turn[i].y, d.y * turn[i].x - d.x * turn[i].y);
            if (q.x >= -pad && q.y >= -0.5 && q.x <= wh.x + pad && q.y <= wh.y + 0.5) {
                // rounded wherever a picture was when they were added one by one: faint light added
                // several times is as much rounding as light, and later effects can blow it up
                float4 v = float4(atlas.eval(clamp(q, float2(0.5 - pad, 0.5), float2(wh.x + pad, wh.y) - 0.5) + cell[i].xy));
                if (turn[i].y != 0.0) v = r8(v * clamp(min(q.y, wh.y - q.y) + 0.5, 0.0, 1.0)); // a turned picture has smooth edges
                for (int n = 0; n < $STEPS; n++) {
                    if (k > 0.0) acc = r8(acc + v * floor(min(k, 1.0) * 255.0 + 0.5) / 255.0);
                    k -= 1.0;
                }
            }
        }
    }
    return half4(min(acc, float4(1.0)));
}"""

    /**
     * How far past the left and right of the frame the turned parts are seen in it: a streak is
     * blurred along its x past the frame's edge, and turned back that comes into the corners.
     */
    fun pad(parts: List<LightPart>, w: Int, h: Int, cx: Float, cy: Float): Int {
        var most = 0.0
        for (p in parts) if (p.deg != 0f) {
            val a = Math.toRadians(p.deg.toDouble())
            for (x in intArrayOf(0, w)) for (y in intArrayOf(0, h)) {
                val q = cx + (x - cx) * cos(a) + (y - cy) * sin(a)
                most = maxOf(most, -q, q - w)
            }
        }
        return kotlin.math.ceil(most).toInt()
    }

    /** Columns the [n] parts of [w] px lie in. */
    fun columns(n: Int, w: Int) = maxOf(1, minOf(n, MAX_SIDE / w.coerceAtLeast(1)))

    fun set(rs: RuntimeShader, parts: List<LightPart>, w: Int, h: Int, cx: Float, cy: Float) {
        val pad = pad(parts, w, h, cx, cy); val cw = w + 2 * pad
        val cols = columns(parts.size, cw)
        val cell = FloatArray(4 * PARTS); val turn = FloatArray(4 * PARTS)
        parts.forEachIndexed { i, p ->
            val a = Math.toRadians(p.deg.toDouble())
            cell[4 * i] = (i % cols * cw + pad).toFloat(); cell[4 * i + 1] = (i / cols * h).toFloat(); cell[4 * i + 2] = p.strength
            turn[4 * i] = cos(a).toFloat(); turn[4 * i + 1] = sin(a).toFloat()
        }
        rs.setFloatUniform("wh", w.toFloat(), h.toFloat())
        rs.setFloatUniform("mid", cx, cy)
        rs.setFloatUniform("pad", pad.toFloat())
        rs.setFloatUniform("cell", cell)
        rs.setFloatUniform("turn", turn)
    }

    /** The [parts] side by side as [SUM] reads them, each with [pad] px of what lies past its sides. */
    fun lay(c: android.graphics.Canvas, parts: List<LightPart>, w: Int, h: Int, pad: Int) {
        val cw = w + 2 * pad; val cols = columns(parts.size, cw)
        parts.forEachIndexed { i, p ->
            val x = (i % cols * cw).toFloat(); val y = (i / cols * h).toFloat()
            c.save()
            c.clipRect(x, y, x + cw, y + h)
            p.layer.draw(c, x + pad, y, null)
            c.restore()
        }
    }

    /** The sum of [parts] as a layer of the frame; null = not here (too big, or the shader does not compile). */
    internal fun sum(g: GpuEffects, parts: List<LightPart>, cx: Float, cy: Float): Layer? {
        val w = g.w; val h = g.h
        val pad = pad(parts, w, h, cx, cy); val cw = w + 2 * pad
        val cols = columns(parts.size, cw); val rows = (parts.size + cols - 1) / cols
        if (parts.isEmpty() || parts.size > PARTS || parts.any { it.strength > STEPS } || !fits(cols * cw, rows * h)) return null
        val rs = GpuPorts.make("light sum", SUM) { set(this, parts, w, h, cx, cy) } ?: return null
        val s = g.nodeSurface(cols * cw, rows * h)
        lay(s.canvas, parts, w, h, pad)
        return (s.finish() as NodeLayer).also { it.node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(rs, "atlas")) }
    }
}
