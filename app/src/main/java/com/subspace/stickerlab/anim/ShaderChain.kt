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

/**
 * Where an effect is drawn by default: on the screen ([com.subspace.stickerlab.data.ScreenSpace]:
 * after the camera, never moved, zoomed or cut by it) or in the scene. A Background fills the
 * frame, so its effects go on the screen unless they are procedural (computed at any place: its
 * pattern, warps, masks), which zoom with the scene and have no edge. Other elements: the
 * Screen space types and effects that fill the frame anyway ([fillsFrame]: snow, confetti…). [VisualMod.screen] set on the effect overrides both.
 */
internal object ScreenDefault {
    /** Effects computed for any place of the scene: they follow the camera without an edge. */
    fun procedural(t: com.subspace.stickerlab.data.ModType): Boolean {
        val g = com.subspace.stickerlab.data.ModSpecs.spec(t).group
        if (g == com.subspace.stickerlab.data.ModGroup.BACKGROUND || g == com.subspace.stickerlab.data.ModGroup.DISTORT) return true
        val k = GenFx.kernel(t)
        return k is GenK.Warp || k is GenK.Mask
    }

    /**
     * Effects that fill the frame whatever they are on (the Backgrounds tab's weather, particles
     * and frame overlays: snow, confetti…), not the patterns themselves.
     */
    fun fillsFrame(t: com.subspace.stickerlab.data.ModType): Boolean {
        if (procedural(t)) return false
        return com.subspace.stickerlab.data.FxCategories.of(t).tab == com.subspace.stickerlab.data.FxTab.BACKGROUNDS
    }

    /** [m] on an element of [kind] is drawn on the screen by default. */
    fun byDefault(m: com.subspace.stickerlab.data.VisualMod, kind: com.subspace.stickerlab.data.ElementKind): Boolean =
        com.subspace.stickerlab.data.ScreenSpace.has(m.type) || fillsFrame(m.type) ||
            (kind == com.subspace.stickerlab.data.ElementKind.BACKGROUND && !procedural(m.type))

    /** [m] on an element of [kind] is drawn on the screen (as set on it, else [byDefault]). */
    fun on(m: com.subspace.stickerlab.data.VisualMod, kind: com.subspace.stickerlab.data.ElementKind): Boolean = m.screen ?: byDefault(m, kind)

    /**
     * [byDefault] for [m] on [el]. Effects run in their list order, and screen effects run after
     * all the others, so the camera stage follows the order:
     * - a border goes on the screen too when an effect below it is drawn there (snow, confetti…),
     *   so it still comes after that effect and cuts it off;
     * - an effect above a border that is on the screen goes there too, so it still changes the
     *   border (a glow, a color filter over it).
     */
    fun byDefault(m: com.subspace.stickerlab.data.VisualMod, el: com.subspace.stickerlab.data.Element): Boolean {
        if (byDefault(m, el.kind)) return true
        val i = el.mods.indexOfFirst { it.id == m.id }
        if (i < 0) return false
        val below = el.mods.subList(0, i)
        return if (com.subspace.stickerlab.data.BorderSets.isBorder(m.type)) {
            below.any { it.on && !com.subspace.stickerlab.data.BorderSets.isBorder(it.type) && on(it, el.kind) }
        } else {
            below.any { it.on && com.subspace.stickerlab.data.BorderSets.isBorder(it.type) && on(it, el) }
        }
    }

    /** [m] on [el] is drawn on the screen (as set on it, else [byDefault] for [el]). */
    fun on(m: com.subspace.stickerlab.data.VisualMod, el: com.subspace.stickerlab.data.Element): Boolean = m.screen ?: byDefault(m, el)
}
