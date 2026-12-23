package com.subspace.stickerlab.anim

import android.graphics.ColorMatrix
import android.graphics.Matrix
import android.graphics.RenderEffect
import android.graphics.RuntimeShader

/** A copy of a layer moved by [m] (layer → layer), [alpha] strong (0..1), through [cm]. */
class CopyAt(val m: Matrix, val alpha: Float, val cm: ColorMatrix? = null)

/**
 * Many copies of one layer put together by one shader ([GpuFast.copies]; motion blur, motion trail,
 * afterimages, infinite zoom), and the water reflection. One by one every copy is a blended picture
 * of its own, a reflection one per 3 pixels of its height.
 */
object MovedCopies {
    /** The most copies of one shader. */
    const val MOST = 34
    /** The shaders' sizes: the smallest that holds the copies is taken. */
    private val SIZES = intArrayOf(8, 16, MOST)

    /** Room in the shader for [n] copies; null = too many. */
    fun room(n: Int): Int? = SIZES.firstOrNull { n <= it }

    /** [n] copies, the first at the bottom; [colors]: each through its own color matrix. */
    fun source(n: Int, colors: Boolean) = """
uniform shader atlas;
uniform float2 wh;
uniform float plus;
uniform float4 ra[$n];
uniform float4 rb[$n];
${if (colors) "uniform float4 cr[$n];\nuniform float4 cg[$n];\nuniform float4 cb[$n];\nuniform float4 co[$n];" else ""}
half4 main(float2 p) {
    float4 acc = float4(0.0);
    if (p.x < 0.0 || p.y < 0.0 || p.x >= wh.x || p.y >= wh.y) return half4(0.0);
    for (int i = 0; i < $n; i++) {
        float k = ra[i].w;
        if (k > 0.0) {
            float2 q = float2(dot(ra[i].xyz, float3(p, 1.0)), dot(rb[i].xyz, float3(p, 1.0)));
            if (q.x >= 0.0 && q.y >= 0.0 && q.x <= wh.x && q.y <= wh.y) {
                float4 c = float4(atlas.eval(clamp(q, float2(0.5), wh - 0.5)));
${if (colors) """                if (c.a > 0.0) {
                    float3 s = min(c.rgb / c.a, float3(1.0));
                    c.rgb = clamp(float3(dot(cr[i].rgb, s), dot(cg[i].rgb, s), dot(cb[i].rgb, s)) + co[i].rgb, 0.0, 1.0) * c.a;
                }
""" else ""}                c *= k;
                acc = plus > 0.5 ? min(acc + c, float4(1.0)) : c + acc * (1.0 - c.a);
            }
        }
    }
    return half4(acc);
}"""

    /** The settings of [source]'s shader of [n] copies; false = a copy is not a plain (affine, invertible) move. */
    fun set(rs: RuntimeShader, copies: List<CopyAt>, n: Int, colors: Boolean, plus: Boolean, w: Int, h: Int): Boolean {
        val a = FloatArray(4 * n); val b = FloatArray(4 * n)
        val rows = List(if (colors) 4 else 0) { FloatArray(4 * n) }
        val v = FloatArray(9); val inv = Matrix()
        copies.forEachIndexed { i, c ->
            if (!c.m.invert(inv)) return false
            inv.getValues(v)
            if (v[6] != 0f || v[7] != 0f || v[8] != 1f) return false
            for (k in 0..2) { a[4 * i + k] = v[k]; b[4 * i + k] = v[3 + k] }
            a[4 * i + 3] = c.alpha
            if (colors) {
                val m = (c.cm ?: ColorMatrix()).array
                for (r in 0..2) {
                    for (k in 0..2) rows[r][4 * i + k] = m[5 * r + k]
                    rows[3][4 * i + r] = m[5 * r + 4] / 255f
                }
            }
        }
        rs.setFloatUniform("wh", w.toFloat(), h.toFloat())
        rs.setFloatUniform("plus", if (plus) 1f else 0f)
        rs.setFloatUniform("ra", a); rs.setFloatUniform("rb", b)
        if (colors) listOf("cr", "cg", "cb", "co").forEachIndexed { i, k -> rs.setFloatUniform(k, rows[i]) }
        return true
    }

    /** [layer]'s [copies], the first at the bottom (or added up: [plus]), as a layer; null = not here. */
    internal fun draw(g: GpuEffects, layer: Layer, copies: List<CopyAt>, plus: Boolean): Layer? {
        val n = room(copies.size) ?: return null
        val colors = copies.any { it.cm != null }
        var plain = true
        val rs = GpuPorts.make("moved copies", source(n, colors)) { plain = set(this, copies, n, colors, plus, g.w, g.h) } ?: return null
        return if (plain) through(g, layer, rs) else null
    }

    /** [layer] in a node of its own, seen through [rs] (its `atlas`). */
    internal fun through(g: GpuEffects, layer: Layer, rs: RuntimeShader): Layer {
        val s = g.nodeSurface(g.w, g.h)
        layer.draw(s.canvas, 0f, 0f, null)
        return (s.finish() as NodeLayer).also { it.node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(rs, "atlas")) }
    }

    /** Height in pixels of the reflection's strips: each is pushed sideways as a whole. */
    const val STRIP = 3f

    const val REFLECTION = """
uniform shader atlas;
uniform float2 wh;
uniform float axis;
uniform float gap;
uniform float len;
uniform float rip;
uniform float wave;
uniform float ph;
uniform float amount;
uniform float4 tint;
half4 main(float2 p) {
    if (p.y < axis || p.x < 0.0 || p.x >= wh.x || p.y >= wh.y) return half4(0.0);
    float d = floor((p.y - axis) / $STRIP) * $STRIP;
    if (d >= len) return half4(0.0);
    float2 q = float2(p.x - rip * sin(d * wave - ph) * (d / len + 0.2), 2.0 * axis - p.y + gap);
    if (q.x < 0.0 || q.y < 0.0 || q.x > wh.x || q.y > wh.y) return half4(0.0);
    float4 c = float4(atlas.eval(clamp(q, float2(0.5), wh - 0.5)));
    c.rgb = mix(c.rgb, tint.rgb * c.a, tint.a);
    return half4(c * (amount * (1.0 - clamp((p.y - axis) / len, 0.0, 1.0))));
}"""

    /** [len]: over how many pixels it fades out, [rip]: how far the ripple pushes, [wave]: its turns (radians) per pixel, [ph]: where it is. */
    fun setReflection(rs: RuntimeShader, w: Int, h: Int, axis: Float, gap: Float, len: Float, rip: Float, wave: Float, ph: Float, amount: Float, tint: Int) {
        rs.setFloatUniform("wh", w.toFloat(), h.toFloat())
        rs.setFloatUniform("axis", axis); rs.setFloatUniform("gap", gap); rs.setFloatUniform("len", len)
        rs.setFloatUniform("rip", rip); rs.setFloatUniform("wave", wave); rs.setFloatUniform("ph", ph)
        rs.setFloatUniform("amount", amount)
        rs.setFloatUniform("tint", ((tint shr 16) and 255) / 255f, ((tint shr 8) and 255) / 255f, (tint and 255) / 255f, (tint ushr 24) / 255f)
    }
}
