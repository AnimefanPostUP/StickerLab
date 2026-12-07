package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader

/**
 * Exact distortions: a run of effects that only read their layer by position (warps, recolors)
 * plugged into each other as shaders ([ShaderLayer]) instead of each drawing a picture the next
 * one reads. A Background's pattern at the bottom of such a run is computed wherever the warps
 * and the camera look, so nothing has an edge and nothing is resampled. Exports always; the
 * editor's preview only with [preview] (it keeps its cached layers otherwise).
 */
internal object ShaderChain {
    /** The editor's preview draws exact distortions too (Settings). */
    @Volatile var preview: Boolean = false

    private val on = ThreadLocal<Boolean>()

    /** True while effects may chain on this thread ([around]). */
    val active: Boolean get() = on.get() == true

    fun <T> around(enable: Boolean, block: () -> T): T {
        val before = on.get()
        on.set(enable)
        try { return block() } finally { on.set(before) }
    }

    /** Nothing anywhere. */
    val clear: Shader by lazy { LinearGradient(0f, 0f, 1f, 0f, 0, 0, Shader.TileMode.CLAMP) }

    private const val SCALE = """
uniform shader a;
uniform float k;
half4 main(float2 p) { return a.eval(p) * k; }"""

    private const val MIX = """
uniform shader a;
uniform shader b;
uniform float k;
half4 main(float2 p) { return mix(a.eval(p), b.eval(p), k); }"""

    /** [s] with its alpha (premultiplied) times [k]. */
    fun scaled(s: Shader, k: Float): Shader = RuntimeShader(SCALE).apply { setInputShader("a", s); setFloatUniform("k", k) }

    /** [a] × (1 − [k]) + [b] × [k]. */
    fun mixed(a: Shader, b: Shader, k: Float): Shader =
        RuntimeShader(MIX).apply { setInputShader("a", a); setInputShader("b", b); setFloatUniform("k", k) }

    /** [src] put onto [dst] with [mode]. */
    fun composed(dst: Shader, src: Shader, mode: BlendMode): Shader = ComposeShader(dst, src, mode)
}

/**
 * A layer that is a shader in layer pixels, with no edge: drawn, it fills whatever it is drawn
 * into ([ShaderChain]). [shader] null = clear everywhere.
 */
class ShaderLayer(val shader: Shader?) : Layer {
    private fun fill(c: Canvas, paint: Paint?) {
        val s = shader ?: return
        val p = if (paint != null) Paint(paint) else Paint()
        p.shader = s
        p.isFilterBitmap = true
        c.drawRect(-BIG, -BIG, BIG, BIG, p)
    }

    override fun draw(c: Canvas, x: Float, y: Float, paint: Paint?) {
        val n = c.save(); c.translate(x, y); fill(c, paint); c.restoreToCount(n)
    }

    override fun draw(c: Canvas, m: Matrix, paint: Paint?) {
        val n = c.save(); c.concat(m); fill(c, paint); c.restoreToCount(n)
    }

    override fun draw(c: Canvas, src: Rect, dst: Rect, paint: Paint?) {
        val n = c.save()
        c.clipRect(dst)
        c.concat(Matrix().apply { setRectToRect(RectF(src), RectF(dst), Matrix.ScaleToFit.FILL) })
        c.clipRect(src)
        fill(c, paint)
        c.restoreToCount(n)
    }

    override fun drawPart(c: Canvas, part: Rect?, m: Matrix, paint: Paint?) {
        if (part == null) return
        draw(c, m, paint)
    }

    private companion object {
        const val BIG = 1e5f
    }
}
