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
    /** The biggest node side, and the most pixels of a node with several layers in it (64 MB). */
    private const val MAX_SIDE = 8192
    private const val MAX_PIXELS = 16L shl 20

    fun fits(w: Int, h: Int) = w <= MAX_SIDE && h <= MAX_SIDE && w.toLong() * h <= MAX_PIXELS

    const val SUM = """
uniform shader atlas;
uniform float2 wh;
uniform float2 mid;
uniform float4 cell[$PARTS];
uniform float4 turn[$PARTS];
half4 main(float2 p) {
    if (p.x < 0.0 || p.y < 0.0 || p.x >= wh.x || p.y >= wh.y) return half4(0.0);
    float4 acc = float4(0.0);
    for (int i = 0; i < $PARTS; i++) {
        float k = cell[i].z;
        if (k > 0.0) {
            float2 d = p - mid;
            float2 q = mid + float2(d.x * turn[i].x + d.y * turn[i].y, d.y * turn[i].x - d.x * turn[i].y);
            if (q.x >= 0.0 && q.y >= 0.0 && q.x <= wh.x && q.y <= wh.y) {
                acc += float4(atlas.eval(clamp(q, float2(0.5), wh - 0.5) + cell[i].xy)) * k;
            }
        }
    }
    return half4(min(acc, float4(1.0)));
}"""

    /** Columns the [n] parts of [w] px lie in. */
    fun columns(n: Int, w: Int) = maxOf(1, minOf(n, MAX_SIDE / w.coerceAtLeast(1)))

    fun set(rs: RuntimeShader, parts: List<LightPart>, w: Int, h: Int, cx: Float, cy: Float) {
        val cols = columns(parts.size, w)
        val cell = FloatArray(4 * PARTS); val turn = FloatArray(4 * PARTS)
        parts.forEachIndexed { i, p ->
            val a = Math.toRadians(p.deg.toDouble())
            cell[4 * i] = (i % cols * w).toFloat(); cell[4 * i + 1] = (i / cols * h).toFloat(); cell[4 * i + 2] = p.strength
            turn[4 * i] = cos(a).toFloat(); turn[4 * i + 1] = sin(a).toFloat()
        }
        rs.setFloatUniform("wh", w.toFloat(), h.toFloat())
        rs.setFloatUniform("mid", cx, cy)
        rs.setFloatUniform("cell", cell)
        rs.setFloatUniform("turn", turn)
    }

    /** The sum of [parts] as a layer of the frame; null = not here (too big, or the shader does not compile). */
    internal fun sum(g: GpuEffects, parts: List<LightPart>, cx: Float, cy: Float): Layer? {
        val w = g.w; val h = g.h
        val cols = columns(parts.size, w); val rows = (parts.size + cols - 1) / cols
        if (parts.isEmpty() || parts.size > PARTS || !fits(cols * w, rows * h)) return null
        val rs = GpuPorts.make("light sum", SUM) { set(this, parts, w, h, cx, cy) } ?: return null
        val s = g.nodeSurface(cols * w, rows * h)
        parts.forEachIndexed { i, p ->
            val x = (i % cols * w).toFloat(); val y = (i / cols * h).toFloat()
            s.canvas.save()
            s.canvas.clipRect(x, y, x + w, y + h)
            p.layer.draw(s.canvas, x, y, null)
            s.canvas.restore()
        }
        return (s.finish() as NodeLayer).also { it.node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(rs, "atlas")) }
    }
}
