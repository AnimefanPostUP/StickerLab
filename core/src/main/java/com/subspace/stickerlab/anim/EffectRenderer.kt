package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import com.subspace.stickerlab.data.ParamPick
import com.subspace.stickerlab.data.ShapePicks
import com.subspace.stickerlab.data.Curves
import com.subspace.stickerlab.data.Gradients
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.AnchorRef
import com.subspace.stickerlab.data.BackdropSettings
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Pattern
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * What an effect works on: the element's [layer] ([w] × [h]) at loop time [t]. [unit] is the
 * reference length effect sizes are relative to (the frame edge; a particle's size for
 * per-particle effects). [center] / [radius] / [bounds] describe where the element is.
 */
class EffectContext(
    val w: Int,
    val h: Int,
    val t: Float,
    val unit: Float,
    val layer: Layer,
    val center: PointF,
    val radius: Float,
    val bounds: RectF,
    /** Alpha = what the color key removed, placed by [keyMatrix] (null = no key). */
    val keyMask: Bitmap? = null,
    val keyMatrix: Matrix? = null,
    /** Point of a named / own anchor in layer pixels (null = use the effect's default). */
    val anchor: (AnchorRef) -> PointF? = { null },
    /** Draws the element without effects at another loop time (motion trail). */
    val drawBase: ((tt: Float, c: Canvas, p: Paint) -> Unit)? = null,
    /** Varies random effects per element / particle. */
    val seed: Int = 0,
    /** The element's own anchor in layer pixels: the default point of effects (null = each effect's own). */
    val pivot: PointF? = null,
    /** Bend / Jiggle: the bone system's pose now for (floppiness, stiffness shift, springiness shift, angle limit 0..1 or < 0 = off); null = no bone system. */
    val boneSystem: ((amount: Float, stiff: Float, spring: Float, limit: Float) -> BonePose?)? = null,
    /**
     * Where the element's pixels now are at loop time tt (layer → layer, its motion between now
     * and then); null = not one rigid motion (particles). Lets motion blur move the finished layer,
     * with what earlier effects added (afterimages, glow, color), instead of the bare element.
     */
    val moveTo: ((tt: Float) -> Matrix?)? = null,
    /** Where the frame is in the layer (the layer can be larger: room for copies from outside the frame). */
    val frame: RectF = RectF(0f, 0f, w.toFloat(), h.toFloat()),
    /**
     * What the camera sees of the layer (layer pixels), when it moves or zooms; null = the frame.
     * Lens effects are placed in it and overlays repeat across it ([Effects.apply]).
     */
    val view: RectF? = null,
    /** Node effects: the particle system element [id] at loop time [tt] (layer pixels); null = none. */
    val particles: ((id: String, tt: Float) -> ParticleView?)? = null,
    /** Node effects: the bone system's pose at loop time [tt] (as [boneSystem] gives it for now); null = no bone system. */
    val boneSystemAt: ((tt: Float, amount: Float, stiff: Float, spring: Float, limit: Float) -> BonePose?)? = null,
    /** The element's Bones effect (floppiness, stiffness shift, springiness shift, limit 0..1 or < 0 = off); the Bone data node follows it. */
    val boneSettings: FloatArray = floatArrayOf(1f, 0f, 0f, -1f),
) {
    /** The depth picture of what the layer shows (gray, 0 near .. 1 far; see [DepthPicture]), as big as the layer: the camera's effects; null = none. */
    var depth: (() -> Layer?)? = null

    /** The same for an element's effects: of the whole scene, or ([below]) of the layers below the element, placed in the element's layer. */
    var sceneDepth: ((below: Boolean) -> Layer?)? = null

    /** The element (or camera) the effects run on: the Element info / motion and Trail nodes; null = not known. */
    var element: ElementNow? = null

    /** Draws the plain picture of the element with this id (a group: of all in it) where it is now, in layer pixels; false = there is none. */
    var drawOther: ((id: String, c: Canvas) -> Boolean)? = null

    /** The box of what [drawOther] draws, in layer pixels; null = there is none. */
    var otherBox: ((id: String) -> RectF?)? = null

    /** How the elements move over the loop (as [Movers.REACT] says which), for effects moved by them; null = not known. */
    var movers: ((react: Int, chosen: String?) -> Movers?)? = null

    /** The Colliders of the hierarchy, for effects that flow around them; null = there are none. */
    var walls: (() -> FlowWalls?)? = null

    /** Small pictures of the scene at other moments, for effects that light up what changes; null = not known. */
    var moments: ((of: Int, chosen: String?) -> Moments?)? = null

    /** How far past the frame (shares of it) the result of the effects has to reach for what comes after them ([SampleReach]). */
    var need = 0f

    private fun deep(from: EffectContext): EffectContext { depth = from.depth; sceneDepth = from.sceneDepth; need = from.need; element = from.element; drawOther = from.drawOther; otherBox = from.otherBox; movers = from.movers; walls = from.walls; moments = from.moments; return this }

    /** The same context for effects whose result has to reach [margin] past the frame: they see at least that much, as far as the layer goes. */
    fun seeing(margin: Float): EffectContext {
        if (margin <= 0f) return this
        val f = frame
        val r = RectF(f).apply { inset(-margin * f.width(), -margin * f.height()) }
        view?.let(r::union)
        if (!r.intersect(0f, 0f, w.toFloat(), h.toFloat()) || f.contains(r)) return this
        return EffectContext(w, h, t, unit, layer, center, radius, bounds, keyMask, keyMatrix, anchor, drawBase, seed, pivot, boneSystem, moveTo, frame, r, particles, boneSystemAt, boneSettings).deep(this)
    }

    /** The same context at loop time [tt] (an effect's speed curve). */
    fun withTime(tt: Float) = EffectContext(w, h, tt, unit, layer, center, radius, bounds, keyMask, keyMatrix, anchor, drawBase, seed, pivot, boneSystem, moveTo, frame, view, particles, boneSystemAt, boneSettings).deep(this)

    /**
     * The same context in coordinates where the frame starts at 0,0 (the room around it is at
     * negative places), for kernels that are asked place by place: their patterns then stay put
     * whatever the room. Only places are moved, not the layer.
     */
    fun atFrame(): EffectContext {
        val dx = frame.left; val dy = frame.top
        fun pt(p: PointF) = PointF(p.x - dx, p.y - dy)
        fun rect(r: RectF) = RectF(r.left - dx, r.top - dy, r.right - dx, r.bottom - dy)
        return EffectContext(
            w, h, t, unit, layer, pt(center), radius, rect(bounds), keyMask, keyMatrix?.let { Matrix(it).apply { postTranslate(-dx, -dy) } },
            { ref -> anchor(ref)?.let(::pt) }, drawBase, seed, pivot?.let(::pt), boneSystem, moveTo, rect(frame), view?.let(::rect), particles, boneSystemAt, boneSettings,
        ).deep(this)
    }

    /** The same context working on another [l]ayer (an effect turned to a free direction). */
    fun withLayer(l: Layer) = EffectContext(w, h, t, unit, l, center, radius, bounds, keyMask, keyMatrix, anchor, drawBase, seed, pivot, boneSystem, moveTo, frame, view, particles, boneSystemAt, boneSettings).deep(this)

    /** The same context with the layer moved by [go] (layer → layer, [by] times as large): [l] is the picture there. */
    fun moved(go: Matrix, by: Float, l: Layer, box: RectF, area: RectF): EffectContext {
        val back = Matrix().also { go.invert(it) }
        fun pt(p: PointF): PointF { val f = floatArrayOf(p.x, p.y); go.mapPoints(f); return PointF(f[0], f[1]) }
        return EffectContext(
            w, h, t, unit * by, l, pt(center), radius * by, box, keyMask, keyMatrix?.let { Matrix(it).apply { postConcat(go) } }, { ref -> anchor(ref)?.let(::pt) },
            drawBase?.let { d -> { tt, c, p -> c.save(); c.concat(go); d(tt, c, p); c.restore() } }, seed, pivot?.let(::pt), boneSystem,
            moveTo?.let { f -> { tt -> f(tt)?.let { Matrix(back).apply { postConcat(it); postConcat(go) } } } }, area, null, particles, boneSystemAt, boneSettings,
        ).deep(this)
    }

    /** The same context with [box], [radius] and [unit] as the element's and every point (its middle, its anchors) moved by [pt]; the picture stays. */
    fun placed(box: RectF, radius: Float, unit: Float, pt: (PointF) -> PointF) = EffectContext(
        w, h, t, unit, layer, pt(center), radius, box, keyMask, keyMatrix, { ref -> anchor(ref)?.let(pt) }, drawBase, seed, pivot?.let(pt), boneSystem, moveTo, frame, view, particles, boneSystemAt, boneSettings,
    ).deep(this)

    /** The same context with [b] as the element's box (a warp turned around its point, [warpT]). */
    fun withBounds(b: RectF) = EffectContext(w, h, t, unit, layer, center, radius, b, keyMask, keyMatrix, anchor, drawBase, seed, pivot, boneSystem, moveTo, frame, view, particles, boneSystemAt, boneSettings).deep(this)

    /** The same context with [f] as its frame (a lens effect placed in what the camera sees). */
    fun withFrame(f: RectF) = EffectContext(w, h, t, unit, layer, center, radius, bounds, keyMask, keyMatrix, anchor, drawBase, seed, pivot, boneSystem, moveTo, f, view, particles, boneSystemAt, boneSettings).deep(this)
}

/** One particle of a system in a frame, placed in the layer (pixels; [size] = its radius, [rotation] in degrees, [age] 0..1 of its life, [born] = loop time). */
class PlacedParticle(
    val index: Int, val x: Float, val y: Float, val size: Float, val rotation: Float,
    val alpha: Float, val color: Int, val age: Float, val born: Float, val phase: Float,
)

/** A particle system in a frame: where its origin is (layer pixels), how it is turned and scaled, how many particles it has, and the live ones. */
class ParticleView(val x: Float, val y: Float, val rotation: Float, val scale: Float, val total: Int, val list: List<PlacedParticle>)

/** Color matrices shared by the effects. */
object ColorMatrices {
    fun scaleOffset(k: Float, off: Float) = ColorMatrix(
        floatArrayOf(
            k, 0f, 0f, 0f, off,
            0f, k, 0f, 0f, off,
            0f, 0f, k, 0f, off,
            0f, 0f, 0f, 1f, 0f,
        ),
    )

    /** Luminance-preserving hue rotation (the classic SVG feColorMatrix hueRotate). */
    fun hueRotation(deg: Float): ColorMatrix {
        val r = Math.toRadians(deg.toDouble())
        val c = cos(r).toFloat(); val s = sin(r).toFloat()
        return ColorMatrix(
            floatArrayOf(
                0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f, 0f, 0f,
                0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f, 0f, 0f,
                0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
    }

    fun lerp(a: ColorMatrix, b: ColorMatrix, f: Float): ColorMatrix {
        val x = a.array; val y = b.array
        return ColorMatrix(FloatArray(20) { x[it] + (y[it] - x[it]) * f })
    }

    fun contrastBrightness(contrast: Float, brightness: Float): ColorMatrix {
        val k = if (contrast >= 0) 1f + contrast * 1.5f else 1f + contrast * 0.9f
        return scaleOffset(k, 128f * (1f - k) + brightness * 110f)
    }

    fun saturation(s: Float) = ColorMatrix().apply { setSaturation(s) }

    /** Moves every color toward [color] by [f] (keeps alpha). */
    fun toward(color: Int, f: Float): ColorMatrix {
        val r = Color.red(color).toFloat(); val g = Color.green(color).toFloat(); val b = Color.blue(color).toFloat()
        val k = 1f - f
        return ColorMatrix(
            floatArrayOf(
                k, 0f, 0f, 0f, r * f,
                0f, k, 0f, 0f, g * f,
                0f, 0f, k, 0f, b * f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
    }
}

/** Small deterministic random numbers (the same every frame, so animations loop). */
class Rng(seed: Int) {
    private var s = (seed.toLong() * 0x5DEECE66DL + 0xBL) xor 0x2545F4914F6CDD1DL
    fun next(): Float {
        s = s xor (s shl 13); s = s xor (s ushr 7); s = s xor (s shl 17)
        return ((s ushr 11) and 0xFFFFFF).toFloat() / 0x1000000.toFloat()
    }
    fun range(a: Float, b: Float) = a + (b - a) * next()
}

fun hash01(a: Int, b: Int = 0, c: Int = 0): Float {
    var h = a * 374761393 + b * 668265263 + c * 1274126177
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0xFFFFFF) / 16777216f
}

/**
 * Applies visual effects (modifiers) to a layer, one after the other: each effect draws its
 * result into a surface of its own, which is optionally clipped to the layer's shape and then
 * combined with the layer by its blend mode and opacity. The effects themselves are drawing code
 * shared by both backends; what works on single pixels is done by the backend: [EffectRenderer]
 * (software bitmaps, CPU) or [GpuEffects] (render nodes and shaders, GPU). One instance per
 * layer size and thread.
 */
abstract class Effects(val w: Int, val h: Int) {
    companion object {
        /** Bend / Jiggle: mesh cells per side. */
        const val MESH = 28
        /** With painted weights: fine enough for a narrow gap between two parts to keep them apart. */
        const val MESH_FINE = 80

        /** Effects nodes inside effects ([applyNested]) go this many levels deep (a Node effect in an Effects node in a Node effect…). */
        const val MAX_NEST = 3

        /** The frame debugger's per-effect times: told each effect applied on this thread and its time (ns), when set. */
        val debugFx = ThreadLocal<((Effect, Long) -> Unit)?>()

        fun blendModeOf(blend: ModBlend): BlendMode = when (blend) {
            ModBlend.OVER -> BlendMode.SRC_OVER
            ModBlend.BEHIND -> BlendMode.DST_OVER
            ModBlend.MULTIPLY -> BlendMode.MULTIPLY
            ModBlend.SCREEN -> BlendMode.SCREEN
            ModBlend.OVERLAY -> BlendMode.OVERLAY
            ModBlend.ADD -> BlendMode.PLUS
            // (what can only take a mode: the closest there is; else MultiplyAdd)
            ModBlend.MULTIPLY_ADD -> BlendMode.PLUS
            ModBlend.SOFT_LIGHT -> BlendMode.SOFT_LIGHT
            ModBlend.DIFFERENCE -> BlendMode.DIFFERENCE
            ModBlend.COLOR -> BlendMode.COLOR
            ModBlend.HUE -> BlendMode.HUE
            ModBlend.LUMINOSITY -> BlendMode.LUMINOSITY
            ModBlend.REPLACE, ModBlend.MASK -> BlendMode.SRC_OVER
        }
    }

    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val p2 = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    enum class Out { NONE, DRAWN, DRAWN_NO_CLIP }

    /** An alpha mask of a layer (glow, outline, shadow) and where it lies in layer pixels. */
    class Mask(val layer: Layer, val x: Float, val y: Float)

    // ---- the backend ------------------------------------------------------------------------------

    /** Starts the result of the next effect: a cleared canvas of the layer's size. */
    abstract fun beginResult(): Canvas

    /**
     * The effect about to be drawn into the result works on [layer]; [cut]: what it draws outside
     * [layer]'s shape is taken away again, if it says so ([Out.DRAWN]); [tiled]: it may be repeated across a camera's view.
     */
    protected open fun begins(layer: Layer, cut: Boolean, tiled: Boolean) {}

    /** All the effect drew into [c] is [mask], moved by [reach] pixels at most. */
    protected open fun drewOnly(c: Canvas, ctx: EffectContext, mask: Layer, reach: Float) {}

    /** The effect drew more than a drawing inside it said with [drewOnly]. */
    open fun drewFar() {}

    /** The effect just begun may put its result onto [layer] itself ([GpuEffects.whole]). */
    protected open fun mayEnd(layer: Layer, clip: Boolean, blend: ModBlend, opacity: Float) {}

    /** The effect drew nothing: its result is dropped. */
    abstract fun dropResult()

    /**
     * The effect is drawn: its result, clipped to [layer]'s shape ([clip]), combined with [layer]
     * by [blend] and [opacity]. Returns the layer as it is now.
     */
    abstract fun endResult(layer: Layer, clip: Boolean, blend: ModBlend, opacity: Float): Layer

    /** A second cleared surface of the layer's size (afterimage copies). */
    abstract fun scratchSurface(): Surface

    /** [m] in its native direction, turned by [deg] about the element (see [draw]). */
    abstract fun rotated(m: Effect, ctx: EffectContext, c: Canvas, deg: Float): Out

    /** The part of [layer] with anything in it (null = empty); copies draw only that. */
    abstract fun contentRect(layer: Layer): Rect?

    /** [src] blurred by [radius] pixels along x ([horiz]) and / or y ([vert]). */
    abstract fun blurred(src: Layer, radius: Float, horiz: Boolean, vert: Boolean): Layer

    /** The alpha of [src], blurred by [radius] (0 = sharp), as a mask for [drawTinted]. */
    abstract fun alphaMask(src: Layer, radius: Float): Mask

    /** [mask] filled with [color] at alpha [a], moved by [dx] / [dy]. */
    abstract fun drawTinted(c: Canvas, mask: Mask, dx: Float, dy: Float, color: Int, a: Int)

    /** [drawTinted] for each of [alphas], [xy] = where (dx, dy of each), one over the other ([TintedCopies]). */
    open fun drawTintedAll(c: Canvas, mask: Mask, xy: FloatArray, color: Int, alphas: IntArray) {
        for (k in alphas.indices) drawTinted(c, mask, xy[2 * k], xy[2 * k + 1], color, alphas[k])
    }

    /** [src] in square blocks of [block] pixels (pixelate). */
    abstract fun blocks(src: Layer, c: Canvas, block: Float, high: Float = block)

    /** Posterize: [n] levels per channel. */
    abstract fun posterize(ctx: EffectContext, c: Canvas, n: Int): Out

    /** Every pixel's color replaced by [lut] at its luminance (gradient map); alpha kept. */
    abstract fun lutMap(ctx: EffectContext, c: Canvas, lut: IntArray): Out

    /** Curves: every channel through its table ([0] red, [1] green, [2] blue; 256 values 0..255); alpha kept. */
    abstract fun curvesMap(ctx: EffectContext, c: Canvas, tables: Array<IntArray>): Out

    /** A new cleared surface of the layer's size (several at once: glare streaks). */
    abstract fun tempSurface(): Surface

    /**
     * Every pixel taken from another place ([Warp]): within [radius] of ([cx], [cy]) a lens
     * ([Warp.BULGE], [a] = exponent), a twist ([Warp.TWIRL], [a] = degrees in the middle) or rings
     * ([Warp.RIPPLE], [a] = strength px, [b] = wave length px, [cc] = phase); outside unchanged.
     */
    abstract fun remap(ctx: EffectContext, c: Canvas, kind: Int, cx: Float, cy: Float, radius: Float, a: Float, b: Float, cc: Float, form: Int = 0, even: Float = 0f): Out

    /**
     * Fuzz: every pixel taken from a random place up to [radius] px away ([seed] = which);
     * [strands] = in directions that line up locally (hair) instead of every pixel its own.
     */
    abstract fun scatter(ctx: EffectContext, c: Canvas, radius: Float, seed: Int, strands: Boolean): Out

    abstract fun rgbSplit(ctx: EffectContext, c: Canvas, dx: Int, dy: Int): Out
    abstract fun deepFry(m: Effect, ctx: EffectContext, c: Canvas): Out
    abstract fun vaporwave(m: Effect, ctx: EffectContext, c: Canvas): Out
    abstract fun jpeg(m: Effect, ctx: EffectContext, c: Canvas): Out
    abstract fun wave(m: Effect, ctx: EffectContext, c: Canvas): Out

    /** The part [x0]..[x1] × [y0]..[y1] of [layer] drawn on a [g] × [g] mesh through [verts] (Bend). */
    abstract fun drawMesh(c: Canvas, layer: Layer, x0: Int, y0: Int, x1: Int, y1: Int, g: Int, verts: FloatArray, torn: TornMesh? = null)

    /**
     * [layer]'s pixels (straight ARGB, [w] × [h], row by row); the GPU backend reads it back first.
     * [out] = an array of w × h to fill instead of a new one.
     */
    abstract fun readPixels(layer: Layer, out: IntArray? = null): IntArray

    /** The layer as a w × h ARGB_8888 bitmap, as [readPixels] reads it (not to be recycled); null = not possible. */
    open fun readBitmap(layer: Layer): Bitmap? = null

    /** An effect failed (it is left out of the frame): logged once per effect type. */
    protected open fun onError(m: Effect, e: Throwable) {
        if (failedTypes.add(m.type)) runCatching { android.util.Log.w("StickerLab", "effect ${m.type} failed", e) }
    }

    // ---- the stack -----------------------------------------------------------------------------------

    /** How deep in effect stacks inside effects this renderer runs (0 = an element's own effects). */
    var depth = 0
        private set

    /**
     * A new renderer of this size and kind for a stack run inside an effect ([applyNested]); null
     * = not offered here. Its own result surface: the effect running the stack is still drawing
     * into this one's.
     */
    protected open fun makeChild(): Effects? = null

    private val child: Effects? by lazy { if (depth + 1 >= MAX_NEST) null else makeChild()?.also { it.depth = depth + 1 } }

    /**
     * [mods] applied to [ctx]'s layer by a renderer one level deeper (an Effects node of a
     * Node effect): the finished layer, or null when they cannot run here (too deep, no renderer).
     * On the CPU the layer is changed in place: pass a copy.
     */
    fun applyNested(mods: List<Effect>, ctx: EffectContext): Layer? = child?.also { it.lastOut = null }?.apply(mods, ctx)

    /** What the last effect applied gave. */
    private var lastOut: Out? = null
    /** The effect of the last [applyNested] drew nothing: what it returned is only its layer. */
    val drewNothing: Boolean get() = child?.lastOut == Out.NONE
    /** What the effect of the last [applyNested] gave; null = not known. */
    val nestedOut: Out? get() = child?.lastOut

    /** Draws the depth pictures seen through a lens ([bendDepth]): of its own, since an effect of the [child] may ask for one. */
    private val bender: Effects? by lazy { makeChild()?.also { it.depth = depth + 1 } }

    /** After the lens [m] (at [i] of [mods]) the effects behind it that read the scene's depth find it bent like the picture. */
    private fun bendDepth(m: Effect, mods: List<Effect>, i: Int, cur: EffectContext): EffectContext {
        if (m.type !in Lenses.BY_TYPE || !DepthFx.readsAny(mods.subList(i + 1, mods.size))) return cur
        // (the depth is not one of the pictures the debugger shows as steps of the frame)
        fun bent(l: Layer): Layer? {
            val trace = FrameTrace.now.get()
            FrameTrace.now.set(null)
            try {
                // on the CPU a layer is changed in place, and this one is kept for others
                val own = if (l is BitmapLayer && l.bitmap.config != Bitmap.Config.HARDWARE) BitmapLayer(Bitmap.createBitmap(cur.w, cur.h, Bitmap.Config.ARGB_8888).also { l.draw(Canvas(it), 0f, 0f, null) }) else l
                return bender?.apply(listOf(Lenses.forDepth(m)), cur.withLayer(own))
            } finally { FrameTrace.now.set(trace) }
        }
        return cur.withLayer(cur.layer).also { c ->
            cur.depth?.let { was -> c.depth = { was()?.let(::bent) } }
            cur.sceneDepth?.let { was -> c.sceneDepth = { below -> was(below)?.let(::bent) } }
        }
    }

    /** The sheet being drawn (one effect in many blend modes); null = a frame as usual. */
    var sheet: BlendSheet? = null

    /** The result begun, finished on its own (cut to [layer] when [clip]) to be put onto layers with [putResult]; null = not here (use [endResult]). */
    protected open fun finishResult(layer: Layer, clip: Boolean): Layer? = null

    /** The result begun is a picture from here on (the GPU may keep it as a shader), to be drawn over. */
    protected open fun resultAsPicture() {}

    /** [new] as what [layer] is now: the CPU's layer is changed in place, since others hold on to it. */
    protected open fun laid(layer: Layer, new: Layer): Layer = new

    /** [layer] with the finished result [res] put onto it. */
    protected open fun putResult(layer: Layer, res: Layer, blend: ModBlend, opacity: Float): Layer = layer

    /** [parts] added into [c] at once ([OnePass]); false = not here (add them one by one). */
    protected open fun addLight(c: Canvas, parts: List<LightPart>, cx: Float, cy: Float): Boolean = false

    /** [copies] of [layer], the first at the bottom or added up ([plus]), at once ([MovedCopies]); null = not here (draw them one by one). */
    protected open fun copies(layer: Layer, copies: List<CopyAt>, plus: Boolean): Layer? = null

    /** The effects of [mods] from [i] on drawn as one: the layer after them and the index of the next one; null = not here. */
    protected open fun together(mods: List<Effect>, i: Int, ctx: EffectContext): Pair<Layer, Int>? = null

    /** Effect [m] turned layer [from] into [to]. */
    protected open fun put(m: Effect, clip: Boolean, from: Layer, to: Layer) {}

    /** [ctx] at the time effect [m] is at: its speed curve and time offset. */
    protected fun ownTime(m: Effect, ctx: EffectContext): EffectContext = if (m.spec.timed && (!m.timing.isLinear || m.offset != 0f)) {
        ctx.withTime(m.timing.warp(shifted(ctx.t, m.offset), kotlin.math.abs(m.i("speed")).coerceAtLeast(1)))
    } else ctx

    /** Applies [mods] to [ctx]'s layer, in order; returns the finished layer. */
    fun apply(mods0: List<Effect>, ctx: EffectContext): Layer {
        val mods = OwnShape.ready(with(OwnShape) { withElements(mods0, ctx) })
        var cur = ctx
        var next0 = 0
        val trace = FrameTrace.now.get()
        trace?.base(ctx.layer, ctx.frame)
        // what an effect reads past the frame, the ones before it draw ([SampleReach]); only where
        // the layer has room for it
        val margins = if (depth == 0 && (ctx.frame.left > 0f || ctx.need > 0f)) SampleReach.margins(mods, { SampleReach.Area.of(ctx) }, ctx.need) else null
        for ((i, m) in mods.withIndex()) {
            if (i < next0 || !m.on || m.opacity <= 0f) continue
            if (margins != null) cur = ctx.seeing(margins[i]).withLayer(cur.layer).also { it.depth = cur.depth; it.sceneDepth = cur.sceneDepth }
            // several at once (not while each is timed or kept for other cells)
            if (sheet == null && debugFx.get() == null) together(mods, i, cur)?.let { (l, end) -> cur = cur.withLayer(l); next0 = end }
            if (i < next0) continue
            // a sheet's effect drawn for an earlier cell: only blended here (a border's blend is part of its drawing)
            val shared = com.subspace.stickerlab.data.SharedFx.used(m)
            val sh = sheet?.takeIf { !shared && it.sameResult && it.modId == m.id && !com.subspace.stickerlab.data.BorderSets.isBorder(m.type) }
            val drawn = sh?.result(cur.layer, m, cur.t)
            if (drawn != null) { cur = cur.withLayer(putResult(cur.layer, drawn, blendFor(m), m.opacity)); cur = bendDepth(m, mods, i, cur); continue }
            val beat = if (shared) com.subspace.stickerlab.data.SharedFx.strength(m, shifted(cur.t, m.offset)) else 1f
            if (beat <= 0.002f) continue
            // where it applies, and the picture as it was for everywhere else (the CPU changes the layer in place)
            val area = if (shared) SharedDraw.area(this, m, cur, cur.layer) else null
            val before = if (area != null) made { cur.layer.draw(it, 0f, 0f, null) } else null
            val rc = beginResult()
            begins(cur.layer, m.clip, cur.view != null)
            // nothing but the effect's own drawing, put onto the layer as it is: it may do that itself
            if (!shared && sh == null && cur.view == null && !com.subspace.stickerlab.data.ExtraSpecs.used(m) && !com.subspace.stickerlab.data.BorderSets.isBorder(m.type)) mayEnd(cur.layer, m.clip, blendFor(m), m.opacity)
            // the effect's speed curve: its own time, per cycle (speed) or over the loop
            // and its time offset (later in the loop)
            val mc = ownTime(m, cur)
            val t0 = System.nanoTime()
            val traced = trace?.beginFx(m)
            val o = runCatching { OwnShape.during(m) { drawInView(m, mc, rc) } }.onFailure { onError(m, it) }.getOrDefault(Out.NONE)
                // (one layer of copies that draws nothing now: not the element instead, [CopyDepth])
                .let { if (it == Out.NONE && m.type != EffectType.NODE_FX && (m.params[NodeCopies.PASS] ?: 0f) > 0f) Out.DRAWN_NO_CLIP else it }
            lastOut = o
            if (o == Out.NONE) { dropResult(); FramePerf.add("fx ${m.type}", System.nanoTime() - t0); debugFx.get()?.invoke(m, System.nanoTime() - t0); traced?.let { trace.endFx(it, null, cur.frame, "", 0f) }; continue }
            if (shared && com.subspace.stickerlab.data.SharedFx.gradient(m) != 0) { resultAsPicture(); SharedDraw.recolor(this, m, mc, rc) }
            // a border draws the element itself (cut to its edge) and applies its blend to the border alone
            val blend = if (com.subspace.stickerlab.data.BorderSets.isBorder(m.type)) ModBlend.REPLACE else blendFor(m)
            val clip = m.clip && o == Out.DRAWN
            val res = if (sh != null) finishResult(cur.layer, clip) else null
            if (res != null) sh?.keep(cur.layer, m, cur.t, res)
            var next = if (res != null) putResult(cur.layer, res, blend, m.opacity) else endResult(cur.layer, clip, blend, m.opacity * beat)
            if (area != null && before != null) next = laid(cur.layer, SharedDraw.mixed(this, m, before, next, area))
            FramePerf.add("fx ${m.type}", System.nanoTime() - t0)
            debugFx.get()?.invoke(m, System.nanoTime() - t0)
            traced?.let { trace.endFx(it, next, cur.frame, blendFor(m).label, m.opacity * beat) }
            // an effect that cannot join the chain: the element is drawn again as a picture, whatever
            // comes after it ([FrameRenderer]); those effects need not be recorded for nothing (not in an
            // Effects node's effects: a grab write may keep their result)
            if (ShaderChain.stopEarly && depth == 0 && ShaderChain.active && cur.layer is ShaderLayer && next !is ShaderLayer) return next
            if (next !== cur.layer) { put(m, clip, cur.layer, next); cur = cur.withLayer(next) }
            // (on the CPU the layer is still the same one, changed)
            cur = bendDepth(m, mods, i, cur)
        }
        return cur.layer
    }

    /**
     * [m] drawn for what the camera sees ([EffectContext.view]) (lens effects are screen space,
     * [com.subspace.stickerlab.data.ScreenSpace], drawn after the camera): an overlay
     * that adds to the layer (not Replace) repeated in frame-sized tiles across the view, so it
     * covers all of it (its things already wrap around the frame); scenes with a ground, a sky or
     * one subject grow their own way ([SceneReach]); anything else as it is.
     */
    private fun drawInView(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val v = ctx.view ?: return draw(m, ctx, c)
        // turned, it is drawn across all of it at once
        if (com.subspace.stickerlab.data.FreeDirection.on(m)) return draw(m, ctx, c)
        if (!m.repeat && SceneReach.hasElements(m.type)) {
            // its things once; a sky of its own still goes on as far as the camera sees
            // (Sailing ships carries its sky and sea on itself)
            try {
                SceneReach.skyPass.set(SceneReach.WIDE_SKY)
                return draw(m, ctx, c)
            } finally { SceneReach.skyPass.set(0) }
        }
        SceneReach.of(m.type)?.let { return drawScene(m, ctx, c, v, it) }
        // these draw across all the camera sees themselves (tiles would cross, overlap or show their edges)
        if (SceneReach.drawsWholeView(m.type)) return draw(m, ctx, c)
        if (m.spec.group != EffectGroup.OVERLAY || m.spec.blend == ModBlend.REPLACE) return draw(m, ctx, c)
        // borders frame the frame once (they also draw the element: repeating them would repeat it)
        if (com.subspace.stickerlab.data.BorderSets.isBorder(m.type)) return draw(m, ctx, c)
        val f = ctx.frame
        val fw = f.width().coerceAtLeast(1f); val fh = f.height().coerceAtLeast(1f)
        val x0 = kotlin.math.floor((v.left - f.left) / fw).toInt(); val x1 = kotlin.math.floor((v.right - f.left - 0.01f) / fw).toInt()
        val y0 = kotlin.math.floor((v.top - f.top) / fh).toInt(); val y1 = kotlin.math.floor((v.bottom - f.top - 0.01f) / fh).toInt()
        // at most 7 × 7 tiles (a very far zoom shows the middle ones)
        val out = draw(m, ctx, c)
        if (out == Out.NONE) return out
        for (j in y0.coerceAtLeast(-3)..y1.coerceAtMost(3)) for (i in x0.coerceAtLeast(-3)..x1.coerceAtMost(3)) {
            if (i == 0 && j == 0) continue
            c.save(); c.translate(i * fw, j * fh)
            runCatching { draw(m, ctx, c) }.onFailure { onError(m, it) }
            c.restore()
        }
        return out
    }

    /** A scene grown to what the camera sees ([v]) as its [reach] says. */
    private fun drawScene(m: Effect, ctx: EffectContext, c: Canvas, v: RectF, reach: SceneReach): Out {
        val f = ctx.frame
        val fw = f.width().coerceAtLeast(1f); val fh = f.height().coerceAtLeast(1f)
        // one subject: not cut to the frame (a big planet is there whole); its sky helper goes on by itself
        if (reach == SceneReach.ONCE) return draw(m, ctx, c)
        if (reach == SceneReach.BACKDROP) {
            // the backdrop's colour from the frame's top row, then the picture itself over it
            val around = SceneReach.rowColor(f.left, f.right, f.bottom - 1f) { draw(m, ctx, it) }
            paint.reset()
            paint.color = around
            c.drawRect(v, paint)
            return draw(m, ctx, c)
        }
        val scattered = reach == SceneReach.SCATTERED
        val down = reach == SceneReach.ALL_ROUND || scattered
        // the sky at the top of the frame goes on upward, the ground at its bottom downward
        // (a see-through scene has nothing to go on)
        val top = if (down) 0 else SceneReach.rowColor(f.left, f.right, f.top) { draw(m, ctx, it) }
        if (android.graphics.Color.alpha(top) > 200) {
            val bottom = SceneReach.rowColor(f.left, f.right, f.bottom - 1f) { draw(m, ctx, it) }
            paint.reset()
            paint.color = top
            if (v.top < f.top) c.drawRect(v.left, v.top, v.right, f.top, paint)
            paint.color = bottom
            if (v.bottom > f.bottom) c.drawRect(v.left, f.bottom, v.right, v.bottom, paint)
        }
        // at most 7 across (and down)
        val x0 = kotlin.math.floor((v.left - f.left) / fw).toInt().coerceIn(-3, 0)
        val x1 = kotlin.math.floor((v.right - f.left - 0.01f) / fw).toInt().coerceIn(0, 3)
        val y0 = if (down) kotlin.math.floor((v.top - f.top) / fh).toInt().coerceIn(-3, 0) else 0
        val y1 = if (down) kotlin.math.floor((v.bottom - f.top - 0.01f) / fh).toInt().coerceIn(0, 3) else 0
        // see-through above and below: nothing is cut off there (only the sides are joined)
        val open = !down && android.graphics.Color.alpha(top) <= 200
        var out = Out.NONE
        fun copy(i: Int, j: Int) {
            c.save()
            c.translate(i * fw, j * fh)
            // scattered things are not cut at all (only one copy paints a sky, so none hides another)
            if (!scattered) if (open) c.clipRect(f.left, v.top, f.right, v.bottom) else c.clipRect(f)
            // every second copy mirrored: its edge is the neighbour's edge
            if (!scattered) c.scale(if (i % 2 == 0) 1f else -1f, if (j % 2 == 0) 1f else -1f, f.centerX(), f.centerY())
            val o = runCatching { draw(m, ctx, c) }.onFailure { onError(m, it) }.getOrDefault(Out.NONE)
            if (o != Out.NONE) out = o
            c.restore()
        }
        if (scattered) {
            // the middle one first, with the sky across everything; then the things around it
            try {
                SceneReach.skyPass.set(SceneReach.WIDE_SKY)
                copy(0, 0)
                SceneReach.skyPass.set(SceneReach.NO_SKY)
                for (j in y0..y1) for (i in x0..x1) if (i != 0 || j != 0) copy(i, j)
            } finally { SceneReach.skyPass.set(0) }
        } else for (j in y0..y1) for (i in x0..x1) copy(i, j)
        return out
    }

    // ---- helpers ---------------------------------------------------------------------------------

    open fun filtered(c: Canvas, ctx: EffectContext, cm: ColorMatrix): Out {
        paint.reset(); paint.isFilterBitmap = true
        paint.colorFilter = ColorMatrixColorFilter(cm)
        ctx.layer.draw(c, 0f, 0f, paint)
        paint.colorFilter = null
        return Out.DRAWN
    }

    fun pulse(speed: Int, t: Float): Float = if (speed == 0) 1f else 0.5f - 0.5f * cos(TAU * speed * t)

    fun anchorOr(ctx: EffectContext, m: Effect, def: PointF): PointF =
        if (m.anchor.mode == AnchorMode.DEFAULT) ctx.pivot ?: def else ctx.anchor(m.anchor) ?: def

    private fun shiftShader(p: Paint, dx: Float, dy: Float) {
        val sh = p.shader ?: return
        val lm = Matrix()
        sh.getLocalMatrix(lm)
        lm.postTranslate(dx, dy)
        sh.setLocalMatrix(lm)
    }

    fun hueShift(color: Int, deg: Float): Int {
        if (deg == 0f) return color
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[0] = ((hsv[0] + deg) % 360f + 360f) % 360f
        return Color.HSVToColor(Color.alpha(color), hsv)
    }

    fun alphaOf(c: Int, f: Float) = (Color.alpha(c) * f.coerceIn(0f, 1f)).roundToInt()

    val blurPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
    fun post(v: Int, n: Int): Int = (Math.round(v / 255f * (n - 1)) * 255f / (n - 1)).roundToInt()
    fun lum(r: Int, g: Int, b: Int) = (0.299f * r + 0.587f * g + 0.114f * b) / 255f

    /** The vaporwave palette at every luminance, shifted along by [shift]. */
    fun vaporLut(shift: Float, palette: Int = 0): IntArray {
        val pal = CoreMore.vapor(palette) ?: intArrayOf(0xFF2D0B59.toInt(), 0xFFB967FF.toInt(), 0xFFFF71CE.toInt(), 0xFF01CDFE.toInt(), 0xFF05FFA1.toInt())
        return IntArray(256) { i ->
            val x = 0.5f - 0.5f * cos(PIF * (i / 255f) + TAU * shift)
            val f = x * (pal.size - 1)
            val k = floor(f).toInt().coerceIn(0, pal.size - 2)
            Patterns.lerpColor(pal[k], pal[k + 1], f - k)
        }
    }

    /** The deep fry color matrix for strength [a]. */
    fun deepFryMatrix(a: Float, warm: Float = 1f): ColorMatrix {
        val cm = ColorMatrix()
        cm.postConcat(ColorMatrices.saturation(1f + a * 2.5f))
        cm.postConcat(ColorMatrices.contrastBrightness(a * 0.6f, a * 0.1f))
        cm.postConcat(ColorMatrix(floatArrayOf(1f + a * 0.25f * warm, 0f, 0f, 0f, a * 30f * warm, 0f, 1f, 0f, 0f, a * 8f * warm, 0f, 0f, 1f - a * 0.4f * warm.coerceAtMost(2.4f), 0f, -a * 20f * warm, 0f, 0f, 0f, 1f, 0f)))
        return cm
    }

    /** Draws the part [r] of [layer] moved by [m] (see [contentRect]). */
    fun drawMoved(c: Canvas, layer: Layer, m: Matrix, r: Rect?, p: Paint) = layer.drawPart(c, r, m, p)

    // ---- the effects -------------------------------------------------------------------------------

    /** An effect, turned when its direction is free (or a direction made by turning). */
    fun draw(m: Effect, ctx: EffectContext, c: Canvas): Out {
        if (com.subspace.stickerlab.data.GroupFx.used(m)) return drawGrouped(m, ctx, c)
        com.subspace.stickerlab.data.FreeDirection.parts(m)?.let { (own, deg) -> return drawFree(own, deg, ctx, c) }
        val d = m.spec.direction ?: return drawEffect(m, ctx, c)
        // seen by a camera, speed lines turn themselves: a turned picture would end at the layer's edges
        if (m.type == EffectType.SPEED_LINES && ctx.view != null) return drawEffect(m, ctx, c)
        val i = m.i(d.key)
        val deg = if (i == d.free) m.p("rot") else d.fixed[i] ?: return drawEffect(m, ctx, c)
        return rotated(m.copy(params = m.params + (d.key to d.native.toFloat())), ctx, c, deg)
    }

    /**
     * The added settings that are built from the effect drawn without them (a second glow or
     * outline, an offset, a scale), so they hold for every style and on the GPU too; null = none set.
     */
    private fun drawWrapped(m: Effect, ctx: EffectContext, c: Canvas): Out? {
        val u = ctx.unit
        when (m.type) {
            EffectType.GLOW -> {
                val offset = m.p("offset") * 0.1f * u
                val outer = m.c("color2")
                if (offset == 0f && Color.alpha(outer) == 0) return null
                val plain = m.copy(params = m.params + ("offset" to 0f), colors = m.colors + ("color2" to 0))
                val wide = m.p("radius") * 2.2f + 0.3f
                val ang = Math.toRadians(m.p("angle").toDouble())
                c.save()
                c.translate((cos(ang) * offset).toFloat(), (sin(ang) * offset).toFloat())
                if (Color.alpha(outer) > 0) drawEffect(plain.copy(params = plain.params + ("radius" to wide), colors = plain.colors + ("color" to outer)), ctx, c)
                drawEffect(plain, ctx, c)
                c.restore()
                drewOnly(c, ctx, ctx.layer, offset + 2f * (1f + (if (Color.alpha(outer) > 0) wide else m.p("radius")) * 0.08f * u))
                return Out.DRAWN_NO_CLIP
            }
            EffectType.OUTLINE -> {
                val second = m.p("second")
                if (second <= 0f) return null
                val plain = m.copy(params = m.params + ("second" to 0f))
                val behind = plain.copy(
                    params = plain.params + mapOf("width" to m.p("width") + second, "style" to 0f, "speed" to 0f),
                    colors = plain.colors + ("color" to m.c("color2")),
                )
                drawEffect(behind, ctx, c)
                drawEffect(plain, ctx, c)
                drewOnly(c, ctx, ctx.layer, (m.p("width") + second) * 0.04f * u * 1.5f)
                return Out.DRAWN_NO_CLIP
            }
            EffectType.SHADOW -> {
                val size = m.p("size")
                val turns = m.i("speed")
                // the drop shadow turns by itself (it may follow an anchor); the ground one through its angle
                val ground = m.i("style") == 1
                if (size == 1f && !(ground && turns != 0)) return null
                var plain = m.copy(params = m.params + ("size" to 1f))
                if (ground && turns != 0) plain = plain.copy(params = plain.params + mapOf("angle" to m.p("angle") + 360f * frac(turns * ctx.t), "speed" to 0f))
                c.save()
                if (size != 1f) c.scale(size, size, ctx.center.x, ctx.center.y)
                val out = drawEffect(plain, ctx, c)
                c.restore()
                if (!ground) drewOnly(c, ctx, ctx.layer, (m.p("distance") * 0.1f * u + 2f * m.p("blur") * 0.05f * u) * max(1f, size) + max(0f, size - 1f) * max(ctx.bounds.width(), ctx.bounds.height()))
                return out
            }
            EffectType.SPARKLES -> {
                if (m.i("layout") == 0 && m.i("orbit") == 0 && Color.alpha(m.c("color2")) == 0) return null
                return placedSparkles(m, ctx, c)
            }
            EffectType.HEARTS -> {
                if (m.p("angle") == -90f && m.p("sway") == 1f && Color.alpha(m.c("color2")) == 0) return null
                return driftingSymbols(m, ctx, c)
            }
            else -> return null
        }
    }

    /** Sparkles in a layout of their own, orbiting, or in two colors (all of the plain ones' settings hold). */
    private fun placedSparkles(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val ctr = anchorOr(ctx, m, ctx.center)
        val rng = Rng(m.i("seed") * 1013 + ctx.seed)
        val col = m.c("color")
        val col2 = m.c("color2").let { if (Color.alpha(it) == 0) col else it }
        val spread = ctx.radius * (0.3f + m.p("spread") * 1.4f)
        val shape = m.i("shape")
        val layout = m.i("layout")
        val count = m.i("count")
        val orbit = TAU * m.i("orbit") * ctx.t
        val path = Path()
        paint.reset(); paint.isAntiAlias = true; paint.style = Paint.Style.FILL
        for (i in 0 until count) {
            var a = rng.range(0f, TAU); var d = sqrt(rng.next()) * spread
            val ph = rng.next()
            val hueK = rng.next()
            val f = frac(ctx.t * m.i("speed") + ph)
            val v = sin(PIF * f).let { it * it }
            if (v < 0.02f) continue
            val r = (0.01f + m.p("size") * 0.06f) * ctx.unit * v * rng.range(0.6f, 1.3f)
            when (layout) {
                1 -> { d = spread * (0.92f + 0.16f * d / spread.coerceAtLeast(1f)); a = TAU * i / count }
                2 -> { d = spread * sqrt((i + 0.5f) / count); a = i * 2.39996f }
            }
            var x = ctr.x + cos(a + orbit) * d
            var y = ctr.y + sin(a + orbit) * d
            if (layout == 3) {
                // each one rises while it twinkles
                y += spread * (0.35f - 0.7f * f)
            }
            var cc = if (i % 2 == 1) col2 else col
            if (m.p("rainbow") > 0.5f) cc = Color.HSVToColor(Color.alpha(cc), floatArrayOf(360f * frac(hueK + ctx.t), 0.75f, 1f))
            paint.color = cc
            val turn = m.p("turn") * 180f * (f - 0.5f) * 2f
            if (shape == 0) {
                paint.alpha = alphaOf(cc, 0.35f * v)
                c.drawCircle(x, y, r * 0.55f, paint)
            }
            paint.alpha = alphaOf(cc, v)
            path.reset()
            when (shape) {
                1 -> path.addCircle(x, y, r * 0.55f, Path.Direction.CW)
                2 -> Shapes.heart(path, x, y, r * 0.9f)
                3 -> MarkShapes.path(path, MarkShapes.DIAMOND, x, y, r)
                4 -> {
                    val k = r * 0.28f
                    path.addRect(x - r, y - k, x + r, y + k, Path.Direction.CW)
                    path.addRect(x - k, y - r, x + k, y + r, Path.Direction.CW)
                }
                5 -> {
                    path.moveTo(x, y - r); path.quadTo(x, y, x + r, y); path.quadTo(x, y, x, y + r)
                    path.quadTo(x, y, x - r, y); path.quadTo(x, y, x, y - r)
                }
                6 -> MarkShapes.path(path, MarkShapes.RING, x, y, r)
                7 -> MarkShapes.path(path, MarkShapes.FLOWER, x, y, r)
                8 -> MarkShapes.path(path, MarkShapes.MOON, x, y, r)
                9 -> MarkShapes.path(path, MarkShapes.SNOWFLAKE, x, y, r)
                10 -> MarkShapes.path(path, MarkShapes.TRIANGLE, x, y, r)
                else -> starPath(path, x, y, r)
            }
            if (turn != 0f) path.transform(Matrix().apply { setRotate(turn, x, y) })
            c.drawPath(path, paint)
        }
        return Out.DRAWN_NO_CLIP
    }

    /** Floating hearts (or other symbols) drifting any way, swaying more or less, in two colors. */
    private fun driftingSymbols(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val start = anchorOr(ctx, m, PointF(ctx.center.x, ctx.center.y))
        val rng = Rng(m.i("seed") * 211 + ctx.seed)
        val col = m.c("color")
        val col2 = m.c("color2").let { if (Color.alpha(it) == 0) col else it }
        val way = Math.toRadians(m.p("angle").toDouble())
        val dx = cos(way).toFloat(); val dy = sin(way).toFloat()
        val sway = m.p("sway")
        val sym = m.i("symbol")
        val pop = m.p("pop") > 0.5f
        val path = Path()
        paint.reset(); paint.isAntiAlias = true
        val rise = ctx.radius * (0.6f + m.p("spread") * 1.8f)
        for (i in 0 until m.i("count")) {
            val ph = rng.next(); val side = rng.range(-1f, 1f); val wob = rng.range(0f, TAU)
            val f = frac(ctx.t * m.i("speed") + ph)
            // across the way they go
            val aside = side * ctx.radius * 0.6f + sin(TAU * f * 2 + wob) * ctx.radius * 0.12f * sway
            val x = start.x - dy * aside + dx * f * rise
            val y = start.y + dx * aside + dy * f * rise
            var s = (0.02f + m.p("size") * 0.07f) * ctx.unit * (0.6f + 0.6f * f)
            var alpha = min(1f, (1f - f) * 2f) * min(1f, f * 6f)
            val cc = if (i % 2 == 1) col2 else col
            if (pop && f > 0.85f) {
                val k = (f - 0.85f) / 0.15f
                s *= 1f + 0.5f * k
                alpha = 1f - k
                paint.style = Paint.Style.STROKE; paint.strokeWidth = s * 0.15f
                paint.color = cc; paint.alpha = alphaOf(cc, 1f - k)
                c.drawCircle(x, y, s * (1f + 1.5f * k), paint)
            } else if (pop) alpha = min(1f, f * 6f)
            paint.color = cc
            paint.alpha = alphaOf(cc, alpha)
            paint.style = Paint.Style.FILL
            path.reset()
            when (sym) {
                1 -> { Shapes.star(path, x, y, s); c.drawPath(path, paint) }
                2 -> {
                    c.drawOval(x - s * 0.55f, y + s * 0.2f, x + s * 0.25f, y + s * 0.8f, paint)
                    paint.style = Paint.Style.STROKE; paint.strokeWidth = s * 0.16f; paint.strokeCap = Paint.Cap.ROUND
                    c.drawLine(x + s * 0.18f, y + s * 0.5f, x + s * 0.18f, y - s * 0.8f, paint)
                    c.drawLine(x + s * 0.18f, y - s * 0.8f, x + s * 0.6f, y - s * 0.35f, paint)
                }
                3 -> {
                    paint.style = Paint.Style.STROKE; paint.strokeWidth = s * 0.1f
                    c.drawCircle(x, y, s * 0.7f, paint)
                    paint.style = Paint.Style.FILL; paint.alpha = alphaOf(cc, alpha * 0.8f)
                    c.drawCircle(x - s * 0.25f, y - s * 0.25f, s * 0.15f, paint)
                }
                4 -> c.drawCircle(x, y, s * 0.6f, paint)
                in 5..10 -> {
                    val kind = intArrayOf(MarkShapes.FLOWER, MarkShapes.DIAMOND, MarkShapes.SNOWFLAKE, MarkShapes.SPARK, MarkShapes.PAW, MarkShapes.MOON)[sym - 5]
                    MarkShapes.path(path, kind, x, y, s); c.drawPath(path, paint)
                }
                else -> { Shapes.heart(path, x, y, s); c.drawPath(path, paint) }
            }
        }
        return Out.DRAWN_NO_CLIP
    }

    private fun rainbowColors(palette: Int): IntArray = when (palette) {
        1 -> intArrayOf(0xFFFFB3BA.toInt(), 0xFFFFDFBA.toInt(), 0xFFFFFFBA.toInt(), 0xFFBAFFC9.toInt(), 0xFFBAE1FF.toInt(), 0xFFE0BBFF.toInt(), 0xFFFFB3BA.toInt())
        2 -> intArrayOf(0xFFB80000.toInt(), 0xFFFF5A00.toInt(), 0xFFFFC400.toInt(), 0xFFFFF3A0.toInt(), 0xFFFF8A00.toInt(), 0xFFB80000.toInt())
        3 -> intArrayOf(0xFF001F6B.toInt(), 0xFF0066CC.toInt(), 0xFF00C2D1.toInt(), 0xFFB8FFF2.toInt(), 0xFF0091B5.toInt(), 0xFF001F6B.toInt())
        4 -> intArrayOf(0xFFFF00C8.toInt(), 0xFF00F0FF.toInt(), 0xFF39FF14.toInt(), 0xFFFFF200.toInt(), 0xFFFF00C8.toInt())
        5 -> intArrayOf(0xFFFF2A55.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF2A55.toInt(), 0xFFFFFFFF.toInt(), 0xFFFF2A55.toInt())
        else -> RAINBOW
    }

    fun drawEffect(m: Effect, ctx: EffectContext, c: Canvas): Out {
        drawExtra(m, ctx, c)?.let { return it }
        drawCoreMore(m, ctx, c)?.let { return it }
        drawWrapped(m, ctx, c)?.let { return it }
        drawAdded(m, ctx, c)?.let { return it }
        val t = ctx.t
        val u = ctx.unit
        return when (m.type) {
            EffectType.ADJUST -> {
                val cm = ColorMatrix()
                if (m.p("saturation") != 0f) cm.postConcat(ColorMatrices.saturation(1f + m.p("saturation")))
                if (m.p("contrast") != 0f || m.p("brightness") != 0f) cm.postConcat(ColorMatrices.contrastBrightness(m.p("contrast"), m.p("brightness")))
                if (m.p("hue") != 0f) cm.postConcat(ColorMatrices.hueRotation(m.p("hue")))
                filtered(c, ctx, cm)
            }
            EffectType.COLOR_KEY -> Out.NONE // applied to the picture (Element.effectiveKey)
            EffectType.HUE_CYCLE -> filtered(c, ctx, ColorMatrices.lerp(ColorMatrix(), ColorMatrices.hueRotation(CoreMore.hue(m, t)), m.p("amount")))
            EffectType.STROBE -> {
                val f = CoreMore.flash(m, m.i("speed"), t)
                val a = m.p("amount") * f
                filtered(c, ctx, ColorMatrices.scaleOffset(1f + a * 0.8f, a * 130f))
            }
            EffectType.INVERT_FLASH -> {
                val v = 0.5f - 0.5f * cos(TAU * m.i("speed") * t)
                // a hard flip: a crossfade would pass through flat gray (50 % invert)
                val share = m.p("share")
                val e = if (v > (if (share == 0.5f) 0.5f else 0.5f + 0.5f * cos(PIF * share))) 1f else 0f
                val inverse = ColorMatrices.scaleOffset(-1f, 255f)
                // turned half around the color wheel: the hues come back, light and dark stay swapped
                if (m.i("kind") == 1) inverse.postConcat(ColorMatrices.hueRotation(180f))
                filtered(c, ctx, ColorMatrices.lerp(ColorMatrix(), inverse, m.p("amount") * e))
            }
            EffectType.TINT_PULSE -> {
                var col = m.c("color")
                var a = m.p("amount") * pulse(m.i("speed"), t)
                val other = m.c("color2")
                // with a second color the tint stays and swings between the two
                if (Color.alpha(other) > 0) { col = lerpColor(other, col, pulse(m.i("speed"), t)); a = m.p("amount") }
                c.drawColor(Color.argb(alphaOf(col, a), Color.red(col), Color.green(col), Color.blue(col)))
                Out.DRAWN
            }
            EffectType.RAINBOW -> {
                val period = u * (0.15f + m.p("width") * 1.2f)
                paint.reset(); paint.isAntiAlias = true
                paint.shader = Patterns.stripes(rainbowColors(m.i("palette")), null, period, m.p("angle"), m.i("speed") * t * period, u, ctx.frame.left, ctx.frame.top)
                paint.alpha = (m.p("amount") * 255).roundToInt().coerceIn(0, 255)
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                paint.shader = null
                Out.DRAWN
            }
            EffectType.PATTERN -> pattern(m, ctx, c)
            EffectType.BACKGROUND -> backgroundFx(m, ctx, c)
            EffectType.POSTERIZE -> {
                val n = m.i("levels").coerceAtLeast(2); val bias = m.p("bias")
                if (m.i("by") == 1) posterizeLight(ctx, c, n, bias)
                else if (bias == 0f) posterize(ctx, c, n)
                else { val tb = CoreMore.steps(n, bias); curvesMap(ctx, c, arrayOf(tb, tb, tb)) }
            }
            EffectType.GRADIENT_MAP -> gradientMap(m, ctx, c)
            EffectType.GLOW -> {
                val r = 1f + m.p("radius") * 0.08f * u
                val al = alphaMask(ctx.layer, r)
                val strength = m.p("strength") * (if (m.i("speed") == 0) 1f else 0.55f + 0.45f * cos(TAU * m.i("speed") * t))
                val col = m.c("color")
                drawTintedTimes(c, al, col, strength) { alphaOf(col, it) }
                drewOnly(c, ctx, al.layer, 0f)
                Out.DRAWN_NO_CLIP
            }
            EffectType.OUTLINE -> {
                val wd = m.p("width") * 0.04f * u
                if (wd < 0.3f) return Out.NONE
                val al = alphaMask(ctx.layer, 0f)
                val col = hueShift(m.c("color"), 360f * m.i("speed") * t)
                drawTintedRings(c, al, col, wd)
                drewOnly(c, ctx, al.layer, wd)
                Out.DRAWN_NO_CLIP
            }
            EffectType.SHADOW -> {
                val dist = m.p("distance") * 0.1f * u
                var ang = Math.toRadians(m.p("angle").toDouble()).toFloat()
                if (m.anchor.mode != AnchorMode.DEFAULT) {
                    ctx.anchor(m.anchor)?.let { light -> ang = atan2(ctx.center.y - light.y, ctx.center.x - light.x) }
                }
                if (m.i("speed") != 0) ang += TAU * m.i("speed") * t
                val al = alphaMask(ctx.layer, m.p("blur") * 0.05f * u)
                val col = m.c("color")
                drawTinted(c, al, dist * cos(ang), dist * sin(ang), col, alphaOf(col, m.p("strength")))
                drewOnly(c, ctx, al.layer, dist)
                Out.DRAWN_NO_CLIP
            }
            EffectType.SHINE -> shine(m, ctx, c)
            EffectType.SCANLINES -> {
                val period = ((2f + m.p("spacing") * 14f) * u / 400f).coerceAtLeast(1.5f)
                val ink = m.c("color")
                val dark = Color.argb(alphaOf(ink, m.p("amount")), Color.red(ink), Color.green(ink), Color.blue(ink))
                val clear = ink and 0xFFFFFF
                val line = m.p("line")
                val stops = if (line == 0.5f) floatArrayOf(0f, 0.45f, 0.55f, 1f) else floatArrayOf(0f, (line - 0.05f).coerceAtLeast(0f), (line + 0.05f).coerceAtMost(1f), 1f)
                // scrolls by whole periods per loop
                val steps = max(1f, floor(u / period / 8f))
                val lines = Patterns.stripes(
                    intArrayOf(dark, dark, clear, clear), stops, period, 90f, -m.i("speed") * t * period * steps, u, ctx.frame.left, ctx.frame.top,
                )
                paint.reset(); paint.shader = lines
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                paint.shader = null
                Out.DRAWN
            }
            EffectType.VIGNETTE -> {
                val ctr = anchorOr(ctx, m, ctx.center)
                val r = max(4f, (0.1f + m.p("radius") * 0.9f) * ctx.radius * 1.6f * (if (m.i("speed") == 0) 1f else 0.85f + 0.15f * cos(TAU * m.i("speed") * t)))
                val soft = m.p("softness").coerceIn(0.02f, 1f)
                val col = m.c("color")
                val edge = Color.argb(alphaOf(col, m.p("amount")), Color.red(col), Color.green(col), Color.blue(col))
                paint.reset(); paint.isAntiAlias = true
                paint.shader = RadialGradient(
                    ctr.x, ctr.y, r * (1f + soft), intArrayOf(0, 0, edge), floatArrayOf(0f, 1f / (1f + soft), 1f), Shader.TileMode.CLAMP,
                )
                val stretch = m.p("stretch")
                if (stretch != 0f) paint.shader.setLocalMatrix(Matrix().apply {
                    setScale(1f - 0.55f * stretch, 1f + 0.55f * stretch, ctr.x, ctr.y)
                    postRotate(m.p("tilt"), ctr.x, ctr.y)
                })
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                paint.shader = null
                Out.DRAWN
            }
            EffectType.PIXELATE -> {
                val amt = m.p("amount") * pulse(m.i("speed"), t)
                val block = 1f + amt * 0.08f * u
                if (block < 1.5f) return Out.NONE
                blocks(ctx.layer, c, block)
                Out.DRAWN
            }
            EffectType.WAVE -> wave(m, ctx, c)
            EffectType.RGB_SPLIT -> {
                var d = m.p("amount") * 0.04f * u
                if (m.i("speed") > 0) d *= 0.6f + 0.6f * abs(jitter(t, m.i("speed"), 1.7f))
                val ang = Math.toRadians(m.p("angle").toDouble())
                rgbSplit(ctx, c, (d * cos(ang)).roundToInt(), (d * sin(ang)).roundToInt())
            }
            EffectType.GLITCH -> glitch(m, ctx, c)
            EffectType.BLUR -> {
                val pulse = if (m.i("speed") == 0) 1f else 0.5f - 0.5f * cos(TAU * m.i("speed") * t)
                val r = m.p("radius") * 0.06f * u * pulse
                val dir = m.i("direction")
                val soft = if (r < 0.5f) ctx.layer else blurred(ctx.layer, r, dir != 2, dir != 1)
                soft.draw(c, 0f, 0f, if (r < 0.5f) null else blurPaint)
                drewOnly(c, ctx, soft, 0f)
                Out.DRAWN_NO_CLIP
            }
            EffectType.ZOOM_BLUR -> {
                val ctr = anchorOr(ctx, m, ctx.center)
                val amt = m.p("amount") * pulse(m.i("speed"), t) * 0.25f
                val n = m.i("steps").coerceIn(2, 16)
                paint.reset(); paint.isFilterBitmap = true
                for (i in n downTo 1) {
                    val k = 1f + amt * i / n
                    paint.alpha = (255f / (i + 1)).roundToInt()
                    c.save(); c.scale(k, k, ctr.x, ctr.y)
                    if (m.p("twist") != 0f) c.rotate(m.p("twist") * 30f * pulse(m.i("speed"), t) * i / n, ctr.x, ctr.y)
                    ctx.layer.draw(c, 0f, 0f, paint)
                    c.restore()
                }
                paint.alpha = 255
                ctx.layer.draw(c, 0f, 0f, paint)
                Out.DRAWN_NO_CLIP
            }
            EffectType.SPEED_LINES -> speedLines(m, ctx, c)
            EffectType.RAIN -> rain(m, ctx, c)
            EffectType.SPARKLES -> sparkles(m, ctx, c)
            EffectType.HEARTS -> hearts(m, ctx, c)
            EffectType.TRAIL -> trail(m, ctx, c)
            EffectType.MOTION_BLUR -> motionBlur(m, ctx, c)
            EffectType.AFTERIMAGE -> afterimage(m, ctx, c)
            EffectType.BEND -> bend(m, ctx, c)
            EffectType.MIRROR -> mirror(m, ctx, c)
            EffectType.INFINITE_ZOOM -> infiniteZoom(m, ctx, c)
            EffectType.KALEIDOSCOPE -> kaleidoscope(m, ctx, c)
            EffectType.CAPTION -> { Captions.draw(c, m, ctx, w, h, m.text, paint); Out.DRAWN_NO_CLIP }
            EffectType.DEEP_FRY -> deepFry(m, ctx, c)
            EffectType.VAPORWAVE -> vaporwave(m, ctx, c)
            EffectType.TRIGGERED -> triggered(m, ctx, c)
            EffectType.JPEG -> jpeg(m, ctx, c)
            EffectType.GRADIENT -> gradient(m, ctx, c)
            EffectType.CURVES -> {
                val tables = Curves.tables(m)
                if (tables.withIndex().all { (_, tb) -> tb.withIndex().all { (i, v) -> v == i } }) Out.NONE else curvesMap(ctx, c, tables)
            }
            EffectType.NOISE -> noise(m, ctx, c)
            EffectType.GLARE -> glare(m, ctx, c)
            EffectType.LENS_FLARE -> lensFlare(m, ctx, c)
            EffectType.PHOTO_FILTER -> photoFilter(m, ctx, c)
            EffectType.THRESHOLD -> {
                val lv = m.p("level"); val soft = m.p("soft").coerceAtLeast(0.002f) * 0.5f
                val d = m.c("dark"); val l = m.c("light")
                val mid = m.c("mid")
                fun edge(i: Int, at: Float): Float { val x = ((i / 255f - (at - soft)) / (2 * soft)).coerceIn(0f, 1f); return x * x * (3 - 2 * x) }
                lutMap(ctx, c, if (Color.alpha(mid) == 0) IntArray(256) { i -> Gradients.lerpArgb(d, l, edge(i, lv)) } else {
                    val half = m.p("band") / 2f
                    IntArray(256) { i -> Gradients.lerpArgb(Gradients.lerpArgb(d, mid, edge(i, lv - half)), l, edge(i, lv + half)) }
                })
            }
            EffectType.LED -> led(m, ctx, c)
            EffectType.SCREEN -> screen(m, ctx, c)
            EffectType.FUZZ -> fuzz(m, ctx, c)
            EffectType.FOG -> fog(m, ctx, c)
            EffectType.FISHEYE -> {
                val ctr = anchorOr(ctx, m, ctx.center)
                val k = CoreMore.bulge(m, t)
                if (abs(k) < 0.01f) return Out.NONE
                val e = if (k >= 0f) 1f + 1.5f * k else 1f / (1f + 1.5f * -k)
                remap(ctx, c, Warp.BULGE, ctr.x, ctr.y, max(2f, m.p("radius") * ctx.radius), e, 0f, 0f, m.i("form"))
            }
            EffectType.TWIRL -> {
                val ctr = anchorOr(ctx, m, ctx.center)
                val deg = CoreMore.twist(m, t)
                if (abs(deg) < 0.5f) return Out.NONE
                remap(ctx, c, Warp.TWIRL, ctr.x, ctr.y, max(2f, m.p("radius") * ctx.radius), deg, 0f, 0f, m.i("form"))
            }
            EffectType.RIPPLE -> {
                val ctr = anchorOr(ctx, m, ctx.center)
                val amp = m.p("amount") * 0.03f * u
                if (amp < 0.2f) return Out.NONE
                remap(ctx, c, Warp.RIPPLE, ctr.x, ctr.y, max(2f, m.p("radius") * ctx.radius), amp, max(2f, m.p("length") * u), m.i("speed") * t + m.p("phase"), m.i("form"), m.p("even"))
            }
            // text effects move the letters themselves (TextFx), not the picture
            EffectType.TEXT_WAVE, EffectType.TEXT_JUMP, EffectType.TEXT_TYPE, EffectType.TEXT_SHAKE, EffectType.TEXT_RAINBOW, EffectType.TEXT_POP,
            EffectType.TEXT_FADE, EffectType.TEXT_SPIN, EffectType.TEXT_SWING, EffectType.TEXT_SCATTER, EffectType.TEXT_FLICKER, EffectType.TEXT_GRADIENT, EffectType.TEXT_DROP -> Out.NONE
            // the effects added later (MoreEffects.kt and the files next to it)
            else -> drawMore(m, ctx, c)
        }
    }

    // ---- gradient, filters, light ------------------------------------------------------------------

    private fun gradient(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val sorted = Gradients.sorted(m)
        if (sorted.size < 2) return Out.NONE
        val rect = if (m.i("area") == 1) ctx.frame else ctx.bounds
        val ctr = anchorOr(ctx, m, PointF(rect.centerX(), rect.centerY()))
        val sp = m.i("speed")
        val colors: IntArray
        val pos: FloatArray?
        if (sp == 0) {
            colors = IntArray(sorted.size) { sorted[it].color }
            pos = FloatArray(sorted.size) { sorted[it].pos }
        } else {
            // scrolls through the colors: sampled along, shifted by the loop time (wraps around)
            val shift = frac(sp * ctx.t)
            colors = IntArray(64) { Gradients.colorAt(sorted, frac(it / 63f - shift)) }
            pos = null
        }
        val scale = m.p("scale").coerceAtLeast(0.05f)
        val deg = m.p("angle")
        val a = Math.toRadians(deg.toDouble())
        val dx = cos(a).toFloat(); val dy = sin(a).toFloat()
        val ext = max(2f, abs(dx) * rect.width() / 2 + abs(dy) * rect.height() / 2) * scale
        val tile = when (m.i("tile")) { 1 -> Shader.TileMode.REPEAT; 2 -> Shader.TileMode.MIRROR; else -> Shader.TileMode.CLAMP }
        val sh: Shader = when (m.i("kind")) {
            1 -> RadialGradient(ctr.x, ctr.y, max(2f, hypot(rect.width(), rect.height()) / 2 * scale), colors, pos, tile)
            2 -> SweepGradient(ctr.x, ctr.y, colors, pos).apply { setLocalMatrix(Matrix().apply { setRotate(deg, ctr.x, ctr.y) }) }
            3 -> LinearGradient(ctr.x, ctr.y, ctr.x + dx * ext, ctr.y + dy * ext, colors, pos, Shader.TileMode.MIRROR)
            else -> LinearGradient(ctr.x - dx * ext, ctr.y - dy * ext, ctr.x + dx * ext, ctr.y + dy * ext, colors, pos, tile)
        }
        paint.reset(); paint.isAntiAlias = true; paint.isDither = true
        paint.shader = sh
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null
        return Out.DRAWN
    }

    private fun noise(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val amt = m.p("amount")
        if (amt <= 0f) return Out.NONE
        val seed = m.i("seed") + ctx.seed * 31
        val tile = Noise.tile(seed, m.p("mono") > 0.5f)
        val sp = m.i("speed")
        val step = if (sp == 0) 0 else floor(ctx.t * sp).toInt().mod(sp)
        val sc = max(1f, (0.6f + m.p("size") * 5f) * ctx.unit / 400f)
        val lm = Matrix()
        lm.setScale(sc * m.p("stretch"), sc)
        if (m.p("stretch") != 1f && m.p("angle") != 0f) lm.postRotate(m.p("angle"))
        // another part of the tile, turned, for every change
        lm.postRotate((if (m.p("stretch") != 1f) 180f else 90f) * (step % 4))
        lm.postTranslate(hash01(step, seed, 1) * Noise.TILE * sc, hash01(step, seed, 2) * Noise.TILE * sc)
        val shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        shader.setLocalMatrix(lm)
        paint.reset(); paint.isFilterBitmap = sc > 2.5f
        paint.shader = shader
        if (Color.alpha(m.c("tint")) > 0) paint.colorFilter = CoreMore.tinting(m.c("tint"))
        paint.alpha = (amt.coerceIn(0f, 1f) * 255).roundToInt()
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null; paint.colorFilter = null
        return Out.DRAWN
    }

    private fun glare(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val sp = m.i("speed")
        val s = m.p("strength") * (if (sp == 0) 1f else 0.55f + 0.45f * cos(TAU * sp * ctx.t))
        if (s <= 0f) return Out.NONE
        // the bright parts only: everything darker than the threshold black (adds nothing)
        val thr = m.p("threshold").coerceIn(0f, 0.95f)
        val k = 1f / (1f - thr)
        val o = -thr * 255f * k
        val cm = ColorMatrix(floatArrayOf(k, 0f, 0f, 0f, o, 0f, k, 0f, 0f, o, 0f, 0f, k, 0f, o, 0f, 0f, 0f, 1f, 0f))
        val tint = m.c("tint")
        val ta = Color.alpha(tint) / 255f
        if (ta > 0f) {
            fun ch(v: Int) = 1f + (v / 255f - 1f) * ta
            cm.postConcat(ColorMatrix().apply { setScale(ch(Color.red(tint)), ch(Color.green(tint)), ch(Color.blue(tint)), 1f) })
        }
        val bs = tempSurface()
        paint.reset(); paint.isFilterBitmap = true
        paint.colorFilter = ColorMatrixColorFilter(cm)
        ctx.layer.draw(bs.canvas, 0f, 0f, paint)
        paint.colorFilter = null
        val bright = bs.finish()
        val len = (0.02f + m.p("length") * 0.3f) * ctx.unit
        val mode = m.i("mode")
        val cx = ctx.center.x; val cy = ctx.center.y
        val rp = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val parts = if (mode == 0) listOf(
            LightPart(blurred(bright, len * 0.5f, true, true), 0f, s * 1.5f),
            LightPart(blurred(bright, len * 0.12f, true, true), 0f, s * 0.6f),
        ) else {
            val rot = m.p("rot")
            val angles = when (mode) {
                1 -> listOf(rot)
                2 -> listOf(rot, rot + 90f)
                else -> { val rays = m.i("rays").coerceAtLeast(1); List(rays) { rot + 180f / rays * it } }
            }
            angles.map { deg ->
                // turned so the streak runs along x, blurred along x only (turned back when it is added)
                val ts = tempSurface()
                ts.canvas.save(); ts.canvas.rotate(-deg, cx, cy)
                bright.draw(ts.canvas, 0f, 0f, rp)
                ts.canvas.restore()
                LightPart(blurred(ts.finish(), len, true, false), deg, s * 2.5f)
            } + LightPart(blurred(bright, len * 0.08f, true, true), 0f, s * 0.5f * m.p("core")) // a small soft core where the light is
        }
        if (addLight(c, parts, cx, cy)) return Out.DRAWN_NO_CLIP
        val add = Paint(Paint.FILTER_BITMAP_FLAG).apply { blendMode = BlendMode.PLUS }
        for (p in parts) {
            val l = if (p.deg == 0f) p.layer else {
                val ss = tempSurface()
                ss.canvas.save(); ss.canvas.rotate(p.deg, cx, cy)
                p.layer.draw(ss.canvas, 0f, 0f, rp)
                ss.canvas.restore()
                ss.finish()
            }
            var left = p.strength
            while (left > 0f) {
                add.alpha = (min(1f, left) * 255).roundToInt()
                l.draw(c, 0f, 0f, add)
                left -= 1f
            }
        }
        return Out.DRAWN_NO_CLIP
    }

    private fun lensFlare(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val b = ctx.bounds
        val light = anchorOr(ctx, m, PointF(b.left + b.width() * 0.25f, b.top + b.height() * 0.2f))
        val center = PointF(ctx.frame.centerX(), ctx.frame.centerY())
        val sp = m.i("speed")
        val shimmer = if (sp == 0) 1f else 0.8f + 0.2f * sin(TAU * sp * ctx.t) + 0.08f * jitter(ctx.t, sp * 3, 2.3f)
        val str = (m.p("strength") * shimmer).coerceIn(0f, 1.2f)
        if (str <= 0f) return Out.NONE
        val size = (0.05f + m.p("size") * 0.4f) * ctx.unit
        val col = m.c("color")
        fun withA(cc: Int, f: Float) = Color.argb((Color.alpha(cc) * f).roundToInt().coerceIn(0, 255), Color.red(cc), Color.green(cc), Color.blue(cc))
        paint.reset(); paint.isAntiAlias = true; paint.isDither = true
        // the glow around the light: a hot core and a wide halo
        paint.shader = RadialGradient(light.x, light.y, size, intArrayOf(withA(Color.WHITE, str), withA(col, str * 0.7f), withA(col, str * 0.15f), 0), floatArrayOf(0f, 0.12f, 0.45f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(light.x, light.y, size, paint)
        // the streak: a thin, wide glow through the light
        val st = m.p("streak")
        // the flare's direction (0° = across, clockwise): turns the streak, and the reflections when they follow it
        val angle = m.p("angle")
        if (st > 0f) {
            val len = size * (1f + st * 5f)
            val g = RadialGradient(0f, 0f, 1f, intArrayOf(withA(col, str * 0.9f), withA(col, str * 0.25f), 0), floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP)
            g.setLocalMatrix(Matrix().apply { setScale(len, size * 0.06f) })
            paint.shader = g
            val k = c.save()
            c.translate(light.x, light.y)
            c.rotate(angle)
            c.drawRect(-len, -size * 0.06f, len, size * 0.06f, paint)
            c.restoreToCount(k)
        }
        // where the reflections run to: through the center, or along the direction (as far away as the center is, at least half the frame)
        val target = if (m.i("aim") == 1) {
            val d = max(hypot(center.x - light.x, center.y - light.y), ctx.unit * 0.5f)
            val r = Math.toRadians(angle.toDouble())
            PointF(light.x + d * cos(r).toFloat(), light.y + d * sin(r).toFloat())
        } else center
        // the reflections: circles along the line from the light through the center
        val n = m.i("ghosts")
        val gc = m.c("ghost")
        val hsv = FloatArray(3)
        for (i in 0 until n) {
            val f = 0.4f + 1.9f * hash01(i, 7, ctx.seed)
            val x = light.x + (target.x - light.x) * f
            val y = light.y + (target.y - light.y) * f
            val r = size * (0.08f + 0.35f * hash01(i, 13, ctx.seed))
            Color.colorToHSV(gc, hsv)
            hsv[0] = (hsv[0] + 50f * (hash01(i, 19, ctx.seed) - 0.5f) + 360f) % 360f
            val gcol = Color.HSVToColor(Color.alpha(gc), hsv)
            val ring = hash01(i, 23, ctx.seed) > 0.6f
            val a = str * (0.18f + 0.25f * hash01(i, 29, ctx.seed))
            paint.shader = if (ring) RadialGradient(x, y, r, intArrayOf(0, withA(gcol, a * 0.3f), withA(gcol, a), 0), floatArrayOf(0f, 0.7f, 0.9f, 1f), Shader.TileMode.CLAMP)
            else RadialGradient(x, y, r, intArrayOf(withA(gcol, a), withA(gcol, a * 0.8f), 0), floatArrayOf(0f, 0.8f, 1f), Shader.TileMode.CLAMP)
            val shape = m.i("shape")
            if (shape == 0) c.drawCircle(x, y, r, paint)
            else {
                val path = Path()
                if (shape == 2) Shapes.star(path, x, y, r)
                else {
                    for (q in 0 until 6) {
                        val a6 = TAU * q / 6f
                        val px = x + cos(a6) * r; val py = y + sin(a6) * r
                        if (q == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                }
                c.drawPath(path, paint)
            }
        }
        paint.shader = null
        return Out.DRAWN_NO_CLIP
    }

    /** Cells of [block] px as the [blocks] backend draws them: (cell width, cell height). */
    private fun cellOf(block: Float, high: Float = block): Pair<Float, Float> {
        val sw = max(1, (w / block).roundToInt()); val sh = max(1, (h / high).roundToInt())
        return w / sw.toFloat() to h / sh.toFloat()
    }

    private fun tiled(tile: Bitmap, cw: Float, ch: Float): BitmapShader =
        BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            setLocalMatrix(Matrix().apply { setScale(cw / tile.width, ch / tile.height) })
        }

    private fun led(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val block = max(3f, (2f + m.p("cell") * 0.06f * ctx.unit))
        val gx = m.p(ShapePicks.GRID_X); val gy = m.p(ShapePicks.GRID_Y)
        val (cw, ch) = cellOf(max(3f, block * gx), max(3f, block * gy))
        val sp = m.i("speed")
        val bright = (if (sp == 0) 1f else 0.82f + 0.18f * jitter(ctx.t, sp, 3.1f)) * m.p("bright")
        // the panel
        paint.reset(); paint.color = m.c("off")
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        // one light per cell, shaped by the dot tile
        val ls = tempSurface()
        blocks(if (Color.alpha(m.c("on")) == 0) ctx.layer else recolored(ctx.layer, CoreMore.oneColor(m.c("on"))), ls.canvas, max(3f, block * gx), max(3f, block * gy))
        p2.reset(); p2.isFilterBitmap = true
        p2.shader = tiled(Screens.ledTile(m.i("look"), m.p("dot"), gx, gy), cw, ch)
        p2.blendMode = BlendMode.MODULATE
        ls.canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p2)
        p2.shader = null
        val lights = ls.finish()
        val glow = m.p("glow")
        if (glow > 0f) {
            val add = Paint(Paint.FILTER_BITMAP_FLAG).apply { blendMode = BlendMode.PLUS; alpha = (glow * bright * 255).roundToInt().coerceIn(0, 255) }
            blurred(lights, max(cw, ch) * 0.9f, true, true).draw(c, 0f, 0f, add)
        }
        paint.reset(); paint.isFilterBitmap = true
        if (bright != 1f) paint.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setScale(bright, bright, bright, 1f) })
        lights.draw(c, 0f, 0f, paint)
        paint.colorFilter = null
        return Out.DRAWN
    }

    private fun screen(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val kind = m.i("kind")
        val amt = m.p("amount")
        val sp = m.i("speed")
        val block = max(3f, 3f + m.p("cell") * 0.04f * ctx.unit)
        val base = tempSurface()
        paint.reset(); paint.isFilterBitmap = true
        if (kind == 2) {
            // green phosphor: brightness only, in green
            paint.colorFilter = ColorMatrixColorFilter(
                if (Color.alpha(m.c("phosphor")) > 0) CoreMore.oneColor(m.c("phosphor")) else ColorMatrix(floatArrayOf(0.06f, 0.12f, 0.02f, 0f, 0f, 0.3f, 0.59f, 0.11f, 0f, 20f, 0.06f, 0.12f, 0.02f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)),
            )
        }
        if (kind == 0) blocks(ctx.layer, base.canvas, block) else ctx.layer.draw(base.canvas, 0f, 0f, paint)
        paint.colorFilter = null
        // sub-pixels: red / green / blue columns (mixed toward white by the strength)
        val (cw, ch) = if (kind == 0) cellOf(block) else (block * 0.6f to block * 0.6f)
        if (kind != 2) {
            p2.reset(); p2.isFilterBitmap = true
            p2.shader = tiled(Screens.subpixels(amt), cw, ch)
            p2.blendMode = BlendMode.MODULATE
            base.canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p2)
            p2.shader = null
        }
        // scanlines (dark rows, only where there is picture)
        val lines = m.p("lines") * amt
        if (lines > 0f) {
            val period = max(2f, if (kind == 0) ch else block * 0.5f)
            val dark = Color.argb((lines * 200).roundToInt().coerceIn(0, 255), 0, 0, 0)
            p2.reset()
            p2.shader = LinearGradient(0f, 0f, 0f, period, intArrayOf(0, 0, dark, dark), floatArrayOf(0f, 0.55f, 0.55f, 1f), Shader.TileMode.REPEAT)
            p2.blendMode = BlendMode.SRC_ATOP
            base.canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p2)
            p2.shader = null
        }
        // a rolling bright bar
        if (sp != 0) {
            val y = frac(sp * ctx.t) * h * 1.4f - h * 0.2f
            val band = h * 0.12f * m.p("bar").coerceAtLeast(0.01f)
            p2.reset()
            p2.shader = LinearGradient(0f, y - band, 0f, y + band, intArrayOf(0, Color.argb(if (m.p("bar") <= 0f) 0 else 40, 255, 255, 255), 0), null, Shader.TileMode.CLAMP)
            p2.blendMode = BlendMode.SRC_ATOP
            base.canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p2)
            p2.shader = null
        }
        if (m.p("corners") > 0f) {
            val fr = ctx.frame
            p2.reset()
            p2.shader = RadialGradient(fr.centerX(), fr.centerY(), fr.width() * 0.6f, intArrayOf(0, 0, Color.argb((m.p("corners") * 235).roundToInt().coerceIn(0, 255), 0, 0, 0)), floatArrayOf(0f, 0.25f, 1f), Shader.TileMode.CLAMP)
            p2.blendMode = BlendMode.SRC_ATOP
            base.canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p2)
            p2.shader = null
        }
        val pic = base.finish()
        // the sub-pixels darken, so it is brightened back; a little glow, as a screen shines
        val boost = 1f + 0.55f * amt * (if (kind == 2) 0.3f else 1f)
        val flick = if (sp == 0) 1f else 0.93f + 0.07f * jitter(ctx.t, sp * 3, 1.3f)
        val k = boost * flick
        if (kind != 0) {
            val add = Paint(Paint.FILTER_BITMAP_FLAG).apply { blendMode = BlendMode.PLUS; alpha = (amt * 90 * m.p("glow")).roundToInt().coerceIn(0, 255) }
            blurred(pic, block * 1.5f, true, true).draw(c, 0f, 0f, add)
        }
        paint.reset(); paint.isFilterBitmap = true
        paint.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setScale(k, k, k, 1f) })
        pic.draw(c, 0f, 0f, paint)
        paint.colorFilter = null
        return Out.DRAWN
    }

    private fun fuzz(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val amt = m.p("amount")
        if (amt <= 0f) return Out.NONE
        val sp = m.i("speed")
        val step = if (sp == 0) 0 else floor(ctx.t * sp).toInt().mod(sp)
        val seed = m.i("seed") * 977 + step * 131 + ctx.seed
        val mode = m.i("mode")
        if (mode == 2) {
            // TV static over the picture
            ctx.layer.draw(c, 0f, 0f, null)
            val sc = max(1f, ctx.unit / 300f) * m.p("grain")
            val lm = Matrix().apply { setScale(sc, sc); postTranslate(hash01(step, seed, 5) * Noise.TILE * sc, hash01(step, seed, 9) * Noise.TILE * sc) }
            paint.reset()
            paint.shader = BitmapShader(Noise.tile(m.i("seed"), true), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply { setLocalMatrix(lm) }
            paint.alpha = (amt * 255).roundToInt().coerceIn(0, 255)
            if (Color.alpha(m.c("fuzz")) > 0) paint.colorFilter = CoreMore.tinting(m.c("fuzz"))
            paint.blendMode = BlendMode.SRC_ATOP
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            paint.shader = null; paint.colorFilter = null
            paint.blendMode = null
            return Out.DRAWN
        }
        // scattered pixels: all of them, or a frayed rim / hair around the crisp picture
        val r = amt * (if (mode == 3) 0.06f else 0.03f) * ctx.unit
        if (r < 0.7f) return Out.NONE
        val own = m.c("fuzz")
        val o = scatter(if (Color.alpha(own) == 0) ctx else ctx.withLayer(recolored(ctx.layer, ColorMatrices.toward(own or 0xFF000000.toInt(), Color.alpha(own) / 255f))), c, r, seed, strands = mode == 3)
        if (o == Out.NONE) return o
        if (mode != 0) ctx.layer.draw(c, 0f, 0f, null)
        return Out.DRAWN_NO_CLIP
    }

    private data class FogLayer(val size: Float, val drift: Int, val strength: Float, val turn: Float)

    private fun fog(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val dens = m.p("amount")
        if (dens <= 0f) return Out.NONE
        val rect = if (m.i("area") == 0) ctx.bounds else ctx.frame
        val tilePx = (0.25f + m.p("scale") * 1.2f) * ctx.unit
        val tile = Screens.fogTile(m.p("contrast"))
        val sp = m.i("speed")
        val fs = tempSurface()
        paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
        paint.color = m.c("color")
        // the clouds go on over all the camera sees (placed and shaded by the frame / element as before)
        val area = ctx.view?.let { RectF(rect).apply { union(it) } } ?: rect
        // two layers of clouds: the small one drifts twice as fast (both whole tiles per loop: seamless).
        // Past the frame one tile would show as a grid, so there the big one is split in two and each
        // layer turned (with its drift) its own way: their repeats never line up.
        val layers = if (ctx.view == null) listOf(FogLayer(1f, 1, 0.85f, 0f), FogLayer(0.47f, 2, 0.6f, 0f))
            else listOf(FogLayer(1f, 1, 0.6f, -11f), FogLayer(0.73f, 1, 0.55f, 27f), FogLayer(0.47f, 2, 0.45f, -37f))
        for ((k, mul, strength, turn) in layers) {
            val size = tilePx * k
            val lm = Matrix()
            lm.setScale(size / tile.width, size / tile.height)
            lm.postTranslate(sp * mul * ctx.t * size + (if (k < 1f) size * 0.37f else 0f), if (k < 1f) size * 0.61f else 0f)
            lm.postRotate(m.p("angle") + turn, rect.centerX(), rect.centerY())
            paint.shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply { setLocalMatrix(lm) }
            // the smaller clouds in their own color (the tile is white: the paint's color is the fog's)
            val own = m.c("color2")
            paint.color = if (k < 1f && Color.alpha(own) > 0) own else m.c("color")
            paint.alpha = (dens * strength * 255).roundToInt().coerceIn(0, 255)
            fs.canvas.drawRect(area, paint)
        }
        paint.shader = null
        // thicker toward the bottom
        val g = m.p("ground")
        if (g > 0f) {
            p2.reset()
            p2.shader = LinearGradient(0f, rect.top, 0f, rect.bottom, intArrayOf(Color.argb(((1f - g) * 255).roundToInt(), 0, 0, 0), Color.BLACK), null, Shader.TileMode.CLAMP)
            p2.blendMode = BlendMode.DST_IN
            fs.canvas.drawRect(area, p2)
            p2.shader = null
        }
        fs.finish().draw(c, 0f, 0f, null)
        return Out.DRAWN
    }

    private fun photoFilter(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val amt = m.p("amount").coerceIn(0f, 1f)
        if (amt <= 0f) return Out.NONE
        val look = m.i("look")
        val lut = FilterLooks.lut(look)
        val con = m.p("contrast"); val fade = m.p("fade")
        val after = if (con == 0f && fade == 0f) null else CoreMore.faded(con, fade)
        if (lut != null) {
            // a color map by brightness; the original over it for less than full strength
            val o = lutMap(ctx, c, if (after == null) lut else CoreMore.through(lut, after))
            if (amt < 1f) {
                paint.reset(); paint.isFilterBitmap = true; paint.alpha = ((1f - amt) * 255).roundToInt()
                ctx.layer.draw(c, 0f, 0f, paint)
            }
            return o
        }
        return filtered(c, ctx, ColorMatrices.lerp(ColorMatrix(), if (after == null) FilterLooks.matrix(look) else ColorMatrix(FilterLooks.matrix(look)).apply { postConcat(after) }, amt))
    }

    private fun pattern(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val pat = Pattern.entries.getOrElse(m.i("pattern")) { Pattern.RAINBOW }
        val bd = BackdropSettings(
            on = true, pattern = pat, colorA = m.c("a"), colorB = m.c("b"),
            speed = m.i("speed"), scale = m.p("scale"), angle = m.p("angle"), opacity = 1f,
        )
        Patterns.paint(bd, ctx.unit.roundToInt().coerceAtLeast(1), ctx.t, paint, ParamPick.of(m.p("dotShape")), ParamPick.of(m.p("lineLook")), m.p("lineWide"),
            BgStyles.Grid(m.p(ShapePicks.GRID_X).coerceAtLeast(0.05f), m.p(ShapePicks.GRID_Y).coerceAtLeast(0.05f), m.p(ShapePicks.SHAPE_SIZE).coerceAtLeast(0.05f)))
        val ctr = anchorOr(ctx, m, PointF(w / 2f, h / 2f))
        shiftShader(paint, ctr.x - w / 2f, ctr.y - h / 2f)
        val turn = m.p("turn"); val stretch = m.p("stretch")
        if (turn != 0f || stretch != 1f) paint.shader?.let { sh ->
            val lm = Matrix(); sh.getLocalMatrix(lm)
            lm.postScale(stretch, 1f, ctr.x, ctr.y); lm.postRotate(turn, ctr.x, ctr.y)
            sh.setLocalMatrix(lm)
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null
        return when (m.i("area")) {
            1 -> {
                val km = ctx.keyMask ?: return Out.NONE
                val sh = BitmapShader(km, Shader.TileMode.DECAL, Shader.TileMode.DECAL)
                sh.setLocalMatrix(ctx.keyMatrix ?: Matrix())
                p2.reset(); p2.isFilterBitmap = true; p2.shader = sh; p2.blendMode = BlendMode.DST_IN
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p2)
                p2.shader = null
                Out.DRAWN_NO_CLIP
            }
            2 -> Out.DRAWN_NO_CLIP
            else -> Out.DRAWN
        }
    }

    private fun gradientMap(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val d = m.c("dark"); val mid = m.c("mid"); val l = m.c("light")
        val repeats = m.i("repeats").coerceAtLeast(1); val at = m.p("midAt").coerceIn(0.02f, 0.98f)
        val lut = IntArray(256) { i ->
            var x = i / 255f
            if (m.i("speed") != 0 || repeats > 1) x = 0.5f - 0.5f * cos(PIF * x * repeats + TAU * m.i("speed") * ctx.t)
            if (at != 0.5f) x = if (x < at) x / at * 0.5f else 0.5f + (x - at) / (1f - at) * 0.5f
            if (x < 0.5f) Patterns.lerpColor(d, mid, x * 2f) else Patterns.lerpColor(mid, l, (x - 0.5f) * 2f)
        }
        return lutMap(ctx, c, lut)
    }

    private fun shine(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val n = m.i("speed").coerceAtLeast(1)
        val f = frac(ctx.t * n)
        val active = 1f - m.p("pause").coerceIn(0f, 0.95f)
        if (f > active) return Out.NONE
        val pos = f / active
        val b = ctx.bounds
        val diag = hypot(b.width(), b.height()).coerceAtLeast(4f)
        val ang = Math.toRadians(m.p("angle").toDouble())
        val dx = cos(ang).toFloat(); val dy = sin(ang).toFloat()
        val bandW = diag * (0.05f + m.p("width") * 0.35f)
        val bands = m.i("bands").coerceIn(1, 8)
        // further bands follow the first, so the way is that much longer
        val gap = bandW * 1.2f
        val travel = diag + bandW * 2 + gap * (bands - 1)
        val way = if (m.p("reverse") > 0.5f) 1f - pos else pos
        val col = m.c("color")
        val on = Color.argb(alphaOf(col, m.p("amount")), Color.red(col), Color.green(col), Color.blue(col))
        val col2 = m.c("color2")
        val on2 = Color.argb(alphaOf(col2, m.p("amount")), Color.red(col2), Color.green(col2), Color.blue(col2))
        val colors = if (Color.alpha(col2) == 0) intArrayOf(0, on, 0) else intArrayOf(0, on, on2, 0)
        val stops = if (Color.alpha(col2) == 0) floatArrayOf(0f, 0.5f, 1f) else floatArrayOf(0f, 0.33f, 0.66f, 1f)
        for (k in 0 until bands) {
            val at = way * travel - travel / 2 + gap * ((bands - 1) / 2f - k)
            val cx = b.centerX() + dx * at
            val cy = b.centerY() + dy * at
            paint.reset(); paint.isAntiAlias = true
            paint.shader = LinearGradient(
                cx - dx * bandW / 2, cy - dy * bandW / 2, cx + dx * bandW / 2, cy + dy * bandW / 2,
                colors, stops, Shader.TileMode.CLAMP,
            )
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        }
        paint.shader = null
        return Out.DRAWN
    }

    /**
     * Mirror: one half (or the top left quarter) of the layer kept, the rest drawn as its mirror
     * image. The line runs through the anchor at "angle", turned "speed" whole turns per loop.
     */
    /**
     * Infinite zoom: copies of the element nested inside each other, each [zoom] times smaller than
     * the next, all growing by one level per round. A copy fades in as the smallest and out as it
     * grows past the full size, so after a round the picture is the same again (seamless loop).
     */
    private fun infiniteZoom(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val ctr = anchorOr(ctx, m, ctx.center)
        val z = m.p("zoom").coerceAtLeast(1.05f)
        val n = m.i("copies").coerceAtLeast(1)
        val sp = m.i("speed")
        val u = when {
            sp == 0 -> 0f
            sp > 0 -> frac(ctx.t * sp)
            else -> 1f - frac(ctx.t * -sp)
        }
        paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
        // biggest first, the smaller ones on top (each nested inside the one before)
        val all = ArrayList<CopyAt>()
        for (i in -1..n) {
            // level position on the log scale: 0 = full size, 1 = one level bigger, -n = the smallest
            val v = u - i
            val alpha = when {
                v > 0f -> 1f - v
                v < -(n - 1) -> (v + n).coerceIn(0f, 1f)
                else -> 1f
            } * (1f - m.p("dim") * max(0f, -v) / n)
            if (alpha <= 0.003f || !own(m, i + 2)) continue
            val k = z.toDouble().pow(v.toDouble()).toFloat() * m.p("size")
            all += CopyAt(Matrix().apply { setTranslate(-ctr.x, -ctr.y); postScale(k, k); postRotate(m.p("turn") * v); postTranslate(ctr.x, ctr.y) }, (alpha * 255).roundToInt() / 255f)
        }
        val keep = m.p("keep") > 0.5f && own(m, 0)
        if (all.isEmpty() && !keep) return Out.DRAWN_NO_CLIP
        val at = copies(ctx.layer, if (keep) all + CopyAt(Matrix(), 1f) else all, false)
        if (at != null) { at.draw(c, 0f, 0f, null); return Out.DRAWN_NO_CLIP }
        for (k in all) {
            paint.alpha = (k.alpha * 255).roundToInt()
            c.save()
            c.concat(k.m)
            ctx.layer.draw(c, 0f, 0f, paint)
            c.restore()
        }
        if (keep) { paint.alpha = 255; ctx.layer.draw(c, 0f, 0f, paint) }
        return Out.DRAWN_NO_CLIP
    }

    private fun mirror(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val ctr = anchorOr(ctx, m, ctx.center)
        val side = m.i("side")
        val big = 2f * (w + h)
        // top / bottom halves: the left / right case turned a quarter
        val ang = m.p("angle") + 360f * m.i("speed") * ctx.t + if (side == 2 || side == 3) 90f else 0f
        // (scale x, scale y, clip in the turned frame); the kept part last, a hair wider (no seam)
        val copies: List<Triple<Float, Float, RectF>> = when (side) {
            0, 2 -> listOf(Triple(-1f, 1f, RectF(0f, -big, big, big)), Triple(1f, 1f, RectF(-big, -big, 0.5f, big)))
            1, 3 -> listOf(Triple(-1f, 1f, RectF(-big, -big, 0f, big)), Triple(1f, 1f, RectF(-0.5f, -big, big, big)))
            else -> listOf(
                Triple(-1f, 1f, RectF(0f, -big, big, 0.5f)), Triple(1f, -1f, RectF(-big, 0f, 0.5f, big)),
                Triple(-1f, -1f, RectF(0f, 0f, big, big)), Triple(1f, 1f, RectF(-big, -big, 0.5f, 0.5f)),
            )
        }
        paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
        val gap = m.p("gap") * 0.25f * ctx.unit; val long = m.p("squash")
        for ((sx, sy, r) in copies) {
            // how strong the mirrored parts are (the kept one stays)
            paint.alpha = if (sx > 0f && sy > 0f) 255 else (m.p("fade") * 255).roundToInt().coerceIn(0, 255)
            c.save()
            c.translate(ctr.x, ctr.y); c.rotate(ang)
            if (gap > 0f) c.translate(if (r.left > -1f) gap else if (r.right < 1f) -gap else 0f, if (r.top > -1f) gap else if (r.bottom < 1f) -gap else 0f)
            c.clipRect(r)
            c.scale(if (sx < 0f) sx * long else sx, if (sy < 0f) sy * long else sy)
            c.rotate(-ang); c.translate(-ctr.x, -ctr.y)
            ctx.layer.draw(c, 0f, 0f, paint)
            c.restore()
        }
        return Out.DRAWN_NO_CLIP
    }

    /**
     * Kaleidoscope: the wedge from "angle" (360° / segments wide) repeated around the anchor, every
     * other copy mirrored so neighbors meet seamlessly. The picture turns "speed" whole turns per
     * loop under the wedges and is scaled by "zoom".
     */
    private fun kaleidoscope(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val ctr = anchorOr(ctx, m, ctx.center)
        val n = m.i("segments").coerceIn(2, 48)
        val wedge = 360f / n
        val base = m.p("angle")
        val spin = 360f * m.i("speed") * ctx.t
        val zoom = m.p("zoom").coerceAtLeast(0.05f)
        val mirrored = m.p("mirror") > 0.5f
        val r = 2f * (w + h)
        val box = RectF(-r, -r, r, r)
        // a little overlap between wedges, so their edges leave no hairline gap
        val ov = 0.35f
        paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
        for (k in 0 until n) {
            c.save()
            c.translate(ctr.x, ctr.y)
            c.clipPath(Path().apply { moveTo(0f, 0f); arcTo(box, base + k * wedge - ov, wedge + 2 * ov, false); close() })
            c.rotate(k * wedge)
            if (mirrored && k % 2 == 1) {
                // mirrored across the source wedge's middle line
                val mid = base + wedge / 2
                c.rotate(mid); c.scale(1f, -1f); c.rotate(-mid)
            }
            c.rotate(spin)
            c.scale(zoom, zoom)
            c.translate(-ctr.x - m.p("shift") * ctx.radius, -ctr.y - m.p("shiftY") * ctx.radius)
            ctx.layer.draw(c, 0f, 0f, paint)
            c.restore()
        }
        return Out.DRAWN_NO_CLIP
    }

    private fun glitch(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val n = m.i("speed").coerceAtLeast(1)
        val step = floor(ctx.t * n).toInt().mod(n)
        val seed = m.i("seed") * 7919 + step * 31 + ctx.seed
        val slices = m.i("slices").coerceAtLeast(2)
        val amt = m.p("amount")
        paint.reset(); paint.isFilterBitmap = false
        val src = Rect(); val dst = Rect()
        val tints = intArrayOf(0xFFFF0040.toInt(), 0xFF00FFFF.toInt(), 0xFF40FF00.toInt())
        val top = ctx.frame.top.roundToInt().coerceIn(0, h)
        val bottom = ctx.frame.bottom.roundToInt().coerceIn(top, h)
        val high = ctx.frame.height()
        // [from]..[to] of the layer in slices; [up]: cut from the bottom, so they start at the frame
        fun cut(rng: Rng, from: Int, to: Int, up: Boolean) {
            var done = 0
            while (done < to - from) {
                val hh = max(2, (high / slices * rng.range(0.3f, 1.7f)).roundToInt())
                val shifted = rng.next() < amt
                val dx = if (shifted) (rng.range(-1f, 1f) * amt * 0.15f * ctx.unit).roundToInt() else 0
                val y0 = if (up) max(from, to - done - hh) else from + done
                val y1 = if (up) to - done else min(to, from + done + hh)
                src.set(0, y0, w, y1)
                dst.set(dx, y0, w + dx, y1)
                paint.colorFilter = if (shifted && rng.next() < 0.35f) {
                    ColorMatrixColorFilter(ColorMatrices.toward(tints[(rng.next() * 3).toInt().coerceIn(0, 2)], 0.45f))
                } else null
                ctx.layer.draw(c, src, dst, paint)
                done += hh
            }
        }
        if (m.i("dir") == 1) {
            // columns across the whole layer, pushed up or down
            val wide = ctx.frame.width()
            val rng = Rng(seed)
            var x = 0
            while (x < w) {
                val ww = max(2, (wide / slices * rng.range(0.3f, 1.7f)).roundToInt())
                val shifted = rng.next() < amt
                val dy = if (shifted) (rng.range(-1f, 1f) * amt * 0.15f * ctx.unit).roundToInt() else 0
                val x1 = min(w, x + ww)
                src.set(x, 0, x1, h)
                dst.set(x, dy, x1, h + dy)
                paint.colorFilter = if (shifted && rng.next() < 0.35f) {
                    ColorMatrixColorFilter(ColorMatrices.toward(tints[(rng.next() * 3).toInt().coerceIn(0, 2)], 0.45f))
                } else null
                ctx.layer.draw(c, src, dst, paint)
                x += ww
            }
            paint.colorFilter = null
            return Out.DRAWN_NO_CLIP
        }
        cut(Rng(seed), top, bottom, false)
        if (top > 0) cut(Rng(seed + 7907), 0, top, true)
        if (bottom < h) cut(Rng(seed + 15803), bottom, h, false)
        paint.colorFilter = null
        return Out.DRAWN_NO_CLIP
    }

    /**
     * Seen by a camera ([EffectContext.view]) the lines are still one set, sized by the frame: focus
     * lines go on (widening as they do) to what it sees furthest off; straight lines come again
     * after each pass along, and further lines of the same density fill what is beside the frame.
     */
    private fun speedLines(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val n = m.i("speed").coerceAtLeast(1)
        val step = floor(ctx.t * n).toInt().mod(n)
        val seed = 9173 + step * 101 + ctx.seed + m.i("seed") * 7717
        val count = m.i("count")
        val col2 = m.c("color2").let { if (Color.alpha(it) == 0) m.c("color") else it }
        val taper = m.i("taper")
        val runs = if (m.p("reverse") > 0.5f) -n else n
        val col = m.c("color")
        paint.reset(); paint.isAntiAlias = true; paint.color = col; paint.style = Paint.Style.FILL
        val thick = (0.002f + m.p("thickness") * 0.03f) * ctx.unit
        val v = ctx.view
        // the lines are laid out in the frame (without a camera: in the whole layer)
        val box = if (v == null) RectF(0f, 0f, w.toFloat(), h.toFloat()) else ctx.frame
        val path = Path()
        // a trail texture in place of the plain lines
        val trail = ParamPick.of(m.p("lineLook")); val wide = m.p("lineWide") * 1.5f
        when (val mode = m.i("mode")) {
            0 -> {
                val rng = Rng(seed)
                val ctr = anchorOr(ctx, m, ctx.center)
                val outer = hypot(box.width(), box.height())
                // the furthest point the camera sees: the lines end there or beyond
                val far = if (v == null) 0f else hypot(max(abs(v.left - ctr.x), abs(v.right - ctr.x)), max(abs(v.top - ctr.y), abs(v.bottom - ctr.y)))
                val inner = m.p("inner") * 0.6f * ctx.unit
                for (i in 0 until count) {
                    val ang = TAU * (i + rng.range(-0.4f, 0.4f)) / count
                    val r0 = inner * (1f + (1f - m.p("length")) * rng.range(0f, 1.4f)) + rng.range(0f, 0.05f) * ctx.unit
                    var wd = thick * rng.range(0.4f, 1.6f)
                    var end = outer
                    if (far > outer) { wd *= (far - r0) / (outer - r0).coerceAtLeast(1f); end = far }
                    val ca = cos(ang); val sa = sin(ang)
                    if (trail != null) {
                        val c1 = if (i % 2 == 1) col2 else col
                        fun x(r: Float) = ctr.x + ca * r
                        fun y(r: Float) = ctr.y + sa * r
                        // its head at the wide end
                        when (taper) {
                            1 -> trailLine(c, trail, x(r0), y(r0), x(end), y(end), c1) { wd * wide * (1f - it) }
                            2 -> { val mid = r0 + (min(end, box.width()) - r0) * 0.45f; val k = ((mid - r0) / (end - r0).coerceAtLeast(1f)).coerceIn(0.01f, 0.99f); trailLine(c, trail, x(r0), y(r0), x(end), y(end), c1) { wd * wide * (if (it < k) it / k else (1f - it) / (1f - k)) } }
                            else -> trailLine(c, trail, x(end), y(end), x(r0), y(r0), c1) { wd * wide * (1f - it) }
                        }
                        continue
                    }
                    path.reset()
                    fun move(r: Float, side: Float) = path.moveTo(ctr.x + ca * r - sa * side, ctr.y + sa * r + ca * side)
                    fun line(r: Float, side: Float) = path.lineTo(ctr.x + ca * r - sa * side, ctr.y + sa * r + ca * side)
                    when (taper) {
                        1 -> { move(r0, wd); line(end, 0f); line(r0, -wd) }
                        2 -> { val mid = r0 + (min(end, box.width()) - r0) * 0.45f; move(r0, 0f); line(mid, wd); line(end, 0f); line(mid, -wd) }
                        else -> { move(r0, 0f); line(end, wd); line(end, -wd) }
                    }
                    path.close()
                    paint.color = if (i % 2 == 1) col2 else col
                    c.drawPath(path, paint)
                }
            }
            else -> {
                val horizontal = mode != 2
                // free: horizontal lines turned (without a camera the renderer turns the picture)
                val deg = if (mode == 3) m.p("rot") else 0f
                var seen = v
                if (v != null && deg != 0f) {
                    seen = RectF(v)
                    Matrix().apply { setRotate(-deg, ctx.center.x, ctx.center.y) }.mapRect(seen)
                    c.save(); c.rotate(deg, ctx.center.x, ctx.center.y)
                }
                val along = if (horizontal) box.width() else box.height()
                val across = if (horizontal) box.height() else box.width()
                val a0 = if (horizontal) box.left else box.top
                val q0 = if (horizontal) box.top else box.left
                // what is seen along and across the lines, from the box's corner
                val aLo = if (seen == null) 0f else (if (horizontal) seen.left else seen.top) - a0
                val aHi = if (seen == null) along else (if (horizontal) seen.right else seen.bottom) - a0
                val qLo = if (seen == null) 0f else (if (horizontal) seen.top else seen.left) - q0
                val qHi = if (seen == null) across else (if (horizontal) seen.bottom else seen.right) - q0
                val cut = m.p("inner") * 0.5f * ctx.unit
                // keep the area around the element free
                val mid = if (horizontal) ctx.center.y else ctx.center.x
                // bands as wide as the box across the lines: 0 is the box's own, at most 3 each side
                val first = floor(qLo / across).toInt().coerceIn(-3, 0)
                val last = (kotlin.math.ceil(qHi / across).toInt() - 1).coerceIn(0, 3)
                for (band in first..last) {
                    val rng = Rng(seed + band * 7919)
                    for (i in 0 until count) {
                        val q = q0 + band * across + rng.range(0f, across)
                        val len = along * (0.1f + m.p("length") * 0.6f) * rng.range(0.5f, 1.2f)
                        // lines run through the whole loop: whole frame lengths per loop
                        val pass = along + len
                        val start = frac(rng.next() - ctx.t * runs) * pass - len
                        val wd = thick * rng.range(0.3f, 1.2f)
                        if (abs(q - mid) < cut) continue
                        paint.color = if (i % 2 == 1) col2 else col
                        // the line once, and again every pass where the camera sees further
                        val k0 = if (seen == null) 0 else kotlin.math.ceil((aLo - len - start) / pass).toInt()
                        val k1 = if (seen == null) 0 else floor((aHi - start) / pass).toInt()
                        for (k in k0..k1) {
                            val s = a0 + start + k * pass
                            if (trail != null) {
                                // its head in front, the way the line runs
                                val h = if (runs > 0) s else s + len; val e = if (runs > 0) s + len else s
                                if (horizontal) trailLine(c, trail, h, q, e, q, paint.color) { wd * wide } else trailLine(c, trail, q, h, q, e, paint.color) { wd * wide }
                            } else if (horizontal) c.drawRect(s, q - wd / 2, s + len, q + wd / 2, paint)
                            else c.drawRect(q - wd / 2, s, q + wd / 2, s + len, paint)
                        }
                    }
                }
                if (v != null && deg != 0f) c.restore()
            }
        }
        return Out.DRAWN_NO_CLIP
    }

    private fun rain(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val count = m.i("count")
        val n = m.i("speed").coerceAtLeast(1)
        val area = if (m.i("place") == 1) RectF(ctx.bounds) else RectF(0f, 0f, w.toFloat(), h.toFloat())
        val col = m.c("color")
        val wind = Math.toRadians(m.p("angle").toDouble()).toFloat()
        val len = (0.02f + m.p("length") * 0.12f) * ctx.unit
        paint.reset(); paint.isAntiAlias = true; paint.color = col; paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = (0.002f + m.p("thickness") * 0.008f) * ctx.unit
        val rng = Rng(4242 + ctx.seed + m.i("seed") * 7919)
        val shape = m.i("shape")
        val col2 = m.c("color2")
        val stroke = paint.strokeWidth
        val path = Path()
        val ah = area.height() + len
        val slant = kotlin.math.tan(wind)
        c.save(); c.clipRect(area)
        for (i in 0 until count) {
            val x0 = rng.next(); val ph = rng.next(); val sp = rng.range(0.85f, 1.15f)
            // each drop falls a whole number of times per loop (speed varies by whole steps)
            val falls = if (sp > 1.05f) n + 1 else n
            val f = frac(ph + ctx.t * falls)
            val y = area.top - len + f * ah
            val x = area.left + frac(x0 + (y - area.top) * slant / area.width().coerceAtLeast(1f)) * area.width()
            val cc = if (Color.alpha(col2) > 0 && i % 2 == 1) col2 else col
            paint.color = cc
            when (shape) {
                1 -> { paint.style = Paint.Style.FILL; c.drawCircle(x, y, stroke * 1.2f, paint) }
                2 -> {
                    // a drop: round below, pointed along the way it came
                    paint.style = Paint.Style.FILL
                    val r = stroke * 1.3f
                    val tail = len * 0.6f
                    path.reset()
                    path.moveTo(x - slant * tail, y - tail)
                    path.lineTo(x - r, y)
                    path.quadTo(x - r, y + r * 1.3f, x, y + r * 1.3f)
                    path.quadTo(x + r, y + r * 1.3f, x + r, y)
                    path.close()
                    c.drawPath(path, paint)
                }
                3 -> { paint.style = Paint.Style.FILL; MarkShapes.path(path, MarkShapes.SNOWFLAKE, x, y, stroke * 2.5f); c.drawPath(path, paint) }
                else -> c.drawLine(x, y, x - slant * len, y - len, paint)
            }
            paint.style = Paint.Style.STROKE
            if (m.p("splash") > 0f && f > 0.9f) {
                val sf = (f - 0.9f) / 0.1f
                val sr = (0.004f + 0.02f * m.p("splash")) * ctx.unit * sf
                val sa = paint.alpha
                paint.alpha = (Color.alpha(cc) * (1f - sf)).roundToInt()
                c.drawOval(x - sr, area.bottom - sr * 0.35f - 2f, x + sr, area.bottom + sr * 0.35f - 2f, paint)
                paint.alpha = sa
            }
        }
        c.restore()
        return Out.DRAWN_NO_CLIP
    }

    fun starPath(path: Path, x: Float, y: Float, r: Float) {
        val k = r * 0.22f
        path.reset()
        path.moveTo(x, y - r); path.quadTo(x + k * 0.3f, y - k * 0.3f, x + r, y)
        path.quadTo(x + k * 0.3f, y + k * 0.3f, x, y + r)
        path.quadTo(x - k * 0.3f, y + k * 0.3f, x - r, y)
        path.quadTo(x - k * 0.3f, y - k * 0.3f, x, y - r)
        path.close()
    }

    private fun sparkles(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val ctr = anchorOr(ctx, m, ctx.center)
        val rng = Rng(m.i("seed") * 1013 + ctx.seed)
        val col = m.c("color")
        val spread = ctx.radius * (0.3f + m.p("spread") * 1.4f)
        val path = Path()
        paint.reset(); paint.isAntiAlias = true; paint.style = Paint.Style.FILL
        for (i in 0 until m.i("count")) {
            val a = rng.range(0f, TAU); val d = sqrt(rng.next()) * spread
            val ph = rng.next()
            val v = sin(PIF * frac(ctx.t * m.i("speed") + ph)).let { it * it }
            if (v < 0.02f) continue
            val r = (0.01f + m.p("size") * 0.06f) * ctx.unit * v * rng.range(0.6f, 1.3f)
            val x = ctr.x + cos(a) * d; val y = ctr.y + sin(a) * d
            paint.color = col
            paint.alpha = alphaOf(col, 0.35f * v)
            c.drawCircle(x, y, r * 0.55f, paint)
            paint.alpha = alphaOf(col, v)
            starPath(path, x, y, r)
            c.drawPath(path, paint)
        }
        return Out.DRAWN_NO_CLIP
    }

    private fun hearts(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val start = anchorOr(ctx, m, PointF(ctx.center.x, ctx.center.y))
        val rng = Rng(m.i("seed") * 211 + ctx.seed)
        val col = m.c("color")
        val path = Path()
        paint.reset(); paint.isAntiAlias = true; paint.style = Paint.Style.FILL
        val rise = ctx.radius * (0.6f + m.p("spread") * 1.8f)
        for (i in 0 until m.i("count")) {
            val ph = rng.next(); val side = rng.range(-1f, 1f); val wob = rng.range(0f, TAU)
            val f = frac(ctx.t * m.i("speed") + ph)
            val x = start.x + side * ctx.radius * 0.6f + sin(TAU * f * 2 + wob) * ctx.radius * 0.12f
            val y = start.y - f * rise
            val s = (0.02f + m.p("size") * 0.07f) * ctx.unit * (0.6f + 0.6f * f)
            paint.color = col
            paint.alpha = alphaOf(col, min(1f, (1f - f) * 2f) * min(1f, f * 6f))
            Shapes.heart(path, x, y, s)
            c.drawPath(path, paint)
        }
        return Out.DRAWN_NO_CLIP
    }

    /** Whether copy [k] of [m] is drawn now: all are, or only one ([CopyDepth]). */
    private fun own(m: Effect, k: Int) = m.params[NodeCopies.PASS]?.let { it.toInt() == k } ?: true

    /** The copies [of] gives for [list] put together at once ([copies]); null = not here, or one of them is not the moved layer. */
    private fun moved(ctx: EffectContext, list: List<Int>, plus: Boolean, of: (Int) -> CopyAt?): Layer? {
        if (this !is GpuEffects || !GpuFast.copies || ctx.moveTo == null || list.isEmpty()) return null
        return copies(ctx.layer, list.map { of(it) ?: return null }, plus)
    }

    private fun trail(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val base = ctx.drawBase ?: return Out.NONE
        val n = m.i("count")
        val dt = 0.01f + m.p("spacing") * 0.06f
        val col = m.c("color")
        val oldest = m.c("color2")
        val hue = m.p("hue")
        val ang = Math.toRadians(m.p("angle").toDouble())
        val step = m.p("drift") * 0.12f * ctx.unit
        val dx = (cos(ang) * step).toFloat(); val dy = (sin(ang) * step).toFloat()
        val grow = m.p("grow") * 0.08f
        val placed = step != 0f || grow != 0f
        fun size(k: Int) = (1f + grow * k).coerceAtLeast(0.05f)
        fun strength(k: Int) = (255 * (1f - m.p("fade") * k / (n + 0.5f)).coerceIn(0.05f, 1f) * 0.8f).roundToInt()
        val plain = if (Color.alpha(col) > 0) ColorMatrices.toward(col, Color.alpha(col) / 255f) else null
        // each ghost its own tint: toward the oldest color, around the color wheel
        fun colors(k: Int): ColorMatrix? {
            if (hue == 0f && Color.alpha(oldest) == 0) return plain
            val tint = if (Color.alpha(oldest) == 0) col else lerpColor(if (Color.alpha(col) == 0) oldest and 0xFFFFFF else col, oldest, if (n <= 1) 1f else (k - 1) / (n - 1f))
            return ColorMatrices.hueRotation(hue * k / n).apply { if (Color.alpha(tint) > 0) postConcat(ColorMatrices.toward(tint, Color.alpha(tint) / 255f)) }
        }
        // where a moved copy goes: grown about the middle, then pushed aside
        fun at(mm: Matrix, k: Int) = if (!placed) mm else Matrix(mm).apply { postScale(size(k), size(k), ctx.center.x, ctx.center.y); postTranslate(dx * k, dy * k) }
        val move = ctx.moveTo
        val which = (n downTo 1).filter { own(m, it) }
        moved(ctx, which, false) { k -> move?.invoke(frac(ctx.t - k * dt))?.let { CopyAt(at(it, k), strength(k) / 255f, colors(k)) } }
            ?.let { it.draw(c, 0f, 0f, null); return Out.DRAWN_NO_CLIP }
        paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
        val area = if (move != null) contentRect(ctx.layer) else null
        for (k in which) {
            paint.alpha = strength(k)
            paint.colorFilter = colors(k)?.let { ColorMatrixColorFilter(it) }
            val tt = frac(ctx.t - k * dt)
            // the layer as it is now (color, glow, afterimages…) where the element was; else the bare element
            val mm = move?.invoke(tt)
            if (mm != null) drawMoved(c, ctx.layer, at(mm, k), area, paint)
            else if (!placed) base(tt, c, paint)
            else {
                c.save()
                c.translate(dx * k, dy * k)
                c.scale(size(k), size(k), ctx.center.x, ctx.center.y)
                base(tt, c, paint)
                c.restore()
            }
        }
        paint.colorFilter = null
        return Out.DRAWN_NO_CLIP
    }

    /**
     * Motion blur: the element (without effects) averaged over [samples] moments in a short window
     * before (or around) now. Loop safe: the window wraps around the loop like the motion does.
     */
    private fun motionBlur(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val base = ctx.drawBase ?: return Out.NONE
        val n = m.i("samples").coerceIn(2, 32)
        val win = m.p("shutter") * 0.08f
        if (win <= 0f) return Out.NONE
        val align = m.i("align")
        val move = ctx.moveTo
        val each = (255f / n).roundToInt().coerceAtLeast(1)
        fun time(k: Int): Float { val f = k / (n - 1f); return frac(ctx.t + when (align) { 1 -> (f - 0.5f) * win; 2 -> f * win; else -> -f * win }) }
        moved(ctx, (0 until n).toList(), true) { k -> move?.invoke(time(k))?.let { CopyAt(it, each / 255f) } }
            ?.let { it.draw(c, 0f, 0f, null); return Out.DRAWN_NO_CLIP }
        paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
        paint.blendMode = BlendMode.PLUS
        paint.alpha = each
        val area = if (move != null) contentRect(ctx.layer) else null
        for (k in 0 until n) {
            val tt = time(k)
            // the layer as it is now (with earlier effects) moved along the motion; else the bare element
            val mm = move?.invoke(tt)
            if (mm != null) drawMoved(c, ctx.layer, mm, area, paint) else base(tt, c, paint)
        }
        paint.reset()
        return Out.DRAWN_NO_CLIP
    }

    /**
     * Afterimage chain: [count] copies of the element at earlier moments, colored from the newest
     * to the oldest color, fading out, with optional glow, offset and size change per copy.
     * Frozen copies are snapshots taken [rate] times per loop (held, like stuttering ghosts);
     * smooth copies follow the motion. Both loop: snapshot times repeat with the loop.
     */
    private fun afterimage(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val base = ctx.drawBase ?: return Out.NONE
        val n = m.i("count").coerceIn(1, 32)
        val rate = m.i("rate").coerceAtLeast(1)
        val gap = m.i("gap").coerceAtLeast(1)
        val frozen = m.i("timing") == 0
        val ca = m.c("a"); val cb = m.c("b")
        val tint = m.p("tint")
        val fade = m.p("fade")
        val hue = m.p("hue")
        val ang = Math.toRadians(m.p("angle").toDouble())
        val step = m.p("drift") * 0.12f * ctx.unit
        val dx = (cos(ang) * step).toFloat(); val dy = (sin(ang) * step).toFloat()
        val grow = m.p("grow") * 0.08f
        val additive = m.p("additive") > 0.5f
        val spin = m.p("spin")
        val snap = floor(ctx.t * rate)
        fun time(k: Int) = if (frozen) frac((snap - k * gap) / rate) else frac(ctx.t - k * gap / rate.toFloat())
        fun size(k: Int) = (1f + grow * k).coerceAtLeast(0.05f)
        fun color(k: Int) = lerpColor(ca, cb, if (n == 1) 0f else (k - 1) / (n - 1f))
        fun strength(k: Int) = (255 * (1f - fade * k / (n + 1f)).coerceIn(0f, 1f) * Color.alpha(color(k)) / 255f).roundToInt()
        fun colors(k: Int) = ColorMatrices.hueRotation(hue * k / n).apply { postConcat(ColorMatrices.toward(color(k), tint)) }
        val which = (n downTo 1).filter { own(m, it) }
        val once = moved(ctx, which, additive) { k ->
            ctx.moveTo?.invoke(time(k))?.let { mm ->
                CopyAt(Matrix(mm).apply {
                    if (spin != 0f) postRotate(spin * k, ctx.center.x, ctx.center.y)
                    postScale(size(k), size(k), ctx.center.x, ctx.center.y); postTranslate(dx * k, dy * k)
                }, strength(k) / 255f, colors(k))
            }
        }
        val sl = once ?: scratchSurface().also { ss ->
            val sc = ss.canvas
            paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
            if (additive) paint.blendMode = BlendMode.PLUS
            val area = if (ctx.moveTo != null) contentRect(ctx.layer) else null
            for (k in which) {
                paint.colorFilter = ColorMatrixColorFilter(colors(k))
                paint.alpha = strength(k)
                val tt = time(k)
                sc.save()
                sc.translate(dx * k, dy * k)
                sc.scale(size(k), size(k), ctx.center.x, ctx.center.y)
                if (spin != 0f) sc.rotate(spin * k, ctx.center.x, ctx.center.y)
                // the layer as it is now (color, glow, earlier effects) where the element was; else the bare element
                val mm = ctx.moveTo?.invoke(tt)
                if (mm != null) drawMoved(sc, ctx.layer, mm, area, paint) else base(tt, sc, paint)
                sc.restore()
            }
            paint.reset()
        }.finish()
        val glow = m.p("glow")
        if (glow > 0f) {
            // colored glow: the copies blurred smoothly, a tight and a wide halo. (Not by scaling down
            // and up: that leaves blocky, hard-edged halos that show as boxes around the copies and
            // get outlined by later effects.)
            p2.reset(); p2.isFilterBitmap = true
            for ((r, a) in listOf(0.02f to 0.9f, 0.045f to 0.7f)) {
                p2.alpha = (255 * glow * a).roundToInt().coerceIn(0, 255)
                blurred(sl, max(1.5f, r * ctx.unit), true, true).draw(c, 0f, 0f, p2)
            }
            p2.reset()
        }
        sl.draw(c, 0f, 0f, null)
        return Out.DRAWN_NO_CLIP
    }

    /**
     * Bones: the layer warped by the bone system's bones (a mesh over the element, every point
     * moved by its bones' turns, blended by distance; see [Jiggle.weights]).
     */
    private fun bend(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val pose = ctx.boneSystem?.invoke(m.p("amount"), m.p("stiffness"), m.p("spring"), if (m.p("limits") > 0.5f) m.p("limit") / 100f else -1f) ?: return Out.NONE
        if (pose.tree.isEmpty()) return Out.NONE
        // the element's box, with room for what bends out of it
        val r = RectF(ctx.bounds)
        r.inset(-r.width() * 0.35f - 4f, -r.height() * 0.35f - 4f)
        if (!r.intersect(0f, 0f, w.toFloat(), h.toFloat())) return Out.NONE
        val x0 = floor(r.left).toInt(); val y0 = floor(r.top).toInt()
        val x1 = min(w, kotlin.math.ceil(r.right).toInt()); val y1 = min(h, kotlin.math.ceil(r.bottom).toInt())
        if (x1 - x0 < 2 || y1 - y0 < 2) return Out.NONE
        val g = if (pose.skin != null || pose.grid != null) MESH_FINE else MESH
        val inv = Matrix().also { if (!pose.world.invert(it)) return Out.NONE }
        val nb = pose.tree.size + 1
        val wt = FloatArray(nb)
        val p = FloatArray(2); val q = FloatArray(2)
        val smooth = m.p("smooth")
        // affine matrices (always, unless a lens bends the view): mapped here instead of one JNI
        // call per point and bone (thousands a frame)
        val iv = FloatArray(9).also { inv.getValues(it) }
        val wv = FloatArray(9).also { pose.world.getValues(it) }
        val bv = Array(pose.tree.size) { FloatArray(9).also { v -> pose.bones[it].getValues(v) } }
        val area = floatArrayOf(x0.toFloat(), y0.toFloat(), x1.toFloat(), y1.toFloat())
        // cuts in the picture: the mesh comes apart there
        val torn = pose.skin?.takeIf { it.cuts.isNotEmpty() }?.let { sk ->
            MeshWeights.of(pose, -1f, floatArrayOf(*area, *iv)) { listOf(TornMesh.of(sk.cuts, pose.s, g, x0, y0, x1, y1, wv, iv, sk, nb - 1)) }[0]
        }
        // Grid physics: what the net adds, on its own side of a cut
        val net = pose.grid
        val places = if (net != null && torn != null) GridNow.places(net.model, torn, nb + 2, pose.s) else null
        fun shift(i: Int, x: Float, y: Float) = if (places != null) net!!.shift(places, i, pose.s, q) else net!!.shift(x, y, pose.s, q)
        val corners = torn?.let { it.from.size / 2 } ?: ((g + 1) * (g + 1))
        val verts = FloatArray(corners * 2)
        fun affine(v: FloatArray) = v[6] == 0f && v[7] == 0f && v[8] == 1f
        if (affine(iv) && affine(wv) && bv.all { affine(it) }) {
            // the points and their weights: the same in every frame while the element stays where it is
            val at = torn?.at ?: MeshWeights.of(pose, smooth, floatArrayOf(*area, *iv, g.toFloat())) { FloatArray((g + 1) * (g + 1) * (nb + 2)).also { all ->
                var i = 0
                for (yy in 0..g) for (xx in 0..g) {
                    val gx = x0 + (x1 - x0) * xx / g.toFloat(); val gy = y0 + (y1 - y0) * yy / g.toFloat()
                    val px = iv[0] * gx + iv[1] * gy + iv[2]; val py = iv[3] * gx + iv[4] * gy + iv[5]
                    if (pose.skin != null) pose.skin.weights(px, py, wt) else Jiggle.weights(pose.tree, px, py, pose.s, smooth, wt)
                    all[i++] = px; all[i++] = py
                    for (v in wt) all[i++] = v
                }
            } }
            var k = 0; var o = 0
            repeat(corners) { n ->
                val px = at[o]; val py = at[o + 1]
                var dx = 0f; var dy = 0f
                for (b in bv.indices) {
                    val wb = at[o + 2 + b]
                    if (wb <= 0f) continue
                    val v = bv[b]
                    dx += (v[0] * px + v[1] * py + v[2] - px) * wb
                    dy += (v[3] * px + v[4] * py + v[5] - py) * wb
                }
                o += nb + 2
                if (net != null) { shift(n, px, py); dx += q[0]; dy += q[1] }
                val qx = px + dx; val qy = py + dy
                verts[k++] = wv[0] * qx + wv[1] * qy + wv[2]; verts[k++] = wv[3] * qx + wv[4] * qy + wv[5]
            }
            drawMesh(c, ctx.layer, x0, y0, x1, y1, g, verts, torn)
            return Out.DRAWN_NO_CLIP
        }
        var i = 0
        for (n in 0 until corners) {
            val xx = n % (g + 1); val yy = n / (g + 1)
            p[0] = x0 + (x1 - x0) * xx / g.toFloat(); p[1] = y0 + (y1 - y0) * yy / g.toFloat()
            inv.mapPoints(p)
            if (torn != null) { val o = n * (nb + 2); p[0] = torn.at[o]; p[1] = torn.at[o + 1]; torn.at.copyInto(wt, 0, o + 2, o + 2 + nb) }
            else if (pose.skin != null) pose.skin.weights(p[0], p[1], wt) else Jiggle.weights(pose.tree, p[0], p[1], pose.s, smooth, wt)
            // the body (last weight) stays; every bone moves the point by its turn
            var dx = 0f; var dy = 0f
            for (b in pose.tree.indices) {
                if (wt[b] <= 0f) continue
                q[0] = p[0]; q[1] = p[1]
                pose.bones[b].mapPoints(q)
                dx += (q[0] - p[0]) * wt[b]; dy += (q[1] - p[1]) * wt[b]
            }
            if (net != null) { shift(n, p[0], p[1]); dx += q[0]; dy += q[1] }
            p[0] += dx; p[1] += dy
            pose.world.mapPoints(p)
            verts[i++] = p[0]; verts[i++] = p[1]
        }
        drawMesh(c, ctx.layer, x0, y0, x1, y1, g, verts, torn)
        return Out.DRAWN_NO_CLIP
    }

    fun lerpColor(a: Int, b: Int, f: Float): Int {
        fun l(x: Int, y: Int) = (x + (y - x) * f).roundToInt()
        return Color.argb(l(Color.alpha(a), Color.alpha(b)), l(Color.red(a), Color.red(b)), l(Color.green(a), Color.green(b)), l(Color.blue(a), Color.blue(b)))
    }

    private fun triggered(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val n = m.i("speed").coerceAtLeast(1)
        val amp = m.p("shake") * 0.04f * ctx.unit
        val jx = amp * jitter(ctx.t, n, 0.3f); val jy = amp * jitter(ctx.t, n, 2.1f)
        val a = m.p("amount")
        paint.reset(); paint.isFilterBitmap = true
        paint.colorFilter = ColorMatrixColorFilter(
            ColorMatrix(floatArrayOf(1f + a * 0.3f, 0f, 0f, 0f, a * 40f, 0f, 1f - a * 0.55f, 0f, 0f, 0f, 0f, 0f, 1f - a * 0.55f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)),
        )
        ctx.layer.draw(c, jx, jy, paint)
        paint.colorFilter = null
        if (m.text.isNotBlank()) {
            val b = ctx.bounds
            val barH = max(b.height() * 0.2f, ctx.unit * 0.08f)
            val top = min(ctx.frame.bottom - barH, b.bottom - barH * 0.6f) + jy * 0.5f
            paint.reset(); paint.isAntiAlias = true
            paint.color = m.c("color")
            c.drawRect(b.left + jx, top, b.right + jx, top + barH, paint)
            Captions.fitText(c, m.text, b.centerX() + jx, top + barH * 0.5f, b.width() * 0.92f, barH * 0.8f, 0xFFFFFFFF.toInt(), 0, 0f, paint)
        }
        return Out.DRAWN_NO_CLIP
    }
}

/**
 * The effects on the CPU: the layer is a software bitmap ([BitmapLayer]) changed in place; each
 * effect draws into [result], pixel effects work on int arrays. The reference renderer (unit tests
 * check it frame by frame) and the fallback when there is no GPU.
 */
class EffectRenderer(w: Int, h: Int) : Effects(w, h) {
    private val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    private val scratch by lazy { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }
    private val px by lazy { IntArray(w * h) }
    private val px2 by lazy { IntArray(w * h) }
    private var rc: Canvas? = null

    private val Layer.bitmap: Bitmap get() = (this as BitmapLayer).bitmap

    override fun makeChild(): Effects = EffectRenderer(w, h)

    override fun beginResult(): Canvas {
        val c = Canvas(result)
        c.drawColor(0, PorterDuff.Mode.CLEAR)
        rc = c
        return c
    }

    override fun dropResult() { rc = null }

    override fun laid(layer: Layer, new: Layer): Layer {
        val c = Canvas(layer.bitmap)
        c.drawColor(0, PorterDuff.Mode.CLEAR)
        new.draw(c, 0f, 0f, null)
        return layer
    }

    override fun endResult(layer: Layer, clip: Boolean, blend: ModBlend, opacity: Float): Layer {
        if (clip) clipTo(rc!!, layer.bitmap)
        composite(layer.bitmap, blend, opacity)
        rc = null
        return layer
    }

    private fun clipTo(c: Canvas, shape: Bitmap) {
        p2.reset(); p2.blendMode = BlendMode.DST_IN
        c.drawBitmap(shape, 0f, 0f, p2)
    }

    private fun composite(layer: Bitmap, blend: ModBlend, opacity: Float) {
        val lc = Canvas(layer)
        val a = (opacity.coerceIn(0f, 1f) * 255).roundToInt()
        p2.reset(); p2.isFilterBitmap = true
        if (blend == ModBlend.REPLACE) {
            // crossfade: layer × (1 − o) + result × o
            lc.drawColor(Color.argb(255 - a, 0, 0, 0), BlendMode.DST_IN)
            p2.alpha = a
            p2.blendMode = BlendMode.PLUS
            lc.drawBitmap(result, 0f, 0f, p2)
            return
        }
        p2.alpha = a
        if (MultiplyAdd.on(blend)) { 
            val below = layer.copy(Bitmap.Config.ARGB_8888, false)
            MultiplyAdd.onto(lc, p2, { lc.drawBitmap(below, 0f, 0f, it) }) { lc.drawBitmap(result, 0f, 0f, it) }
            return
        }
        p2.blendMode = blendModeOf(blend)
        lc.drawBitmap(result, 0f, 0f, p2)
    }

    override fun scratchSurface(): Surface {
        val s = BitmapSurface(scratch)
        s.canvas.drawColor(0, PorterDuff.Mode.CLEAR)
        return s
    }

    private val rotLayer by lazy { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }
    private val rotOut by lazy { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) }
    private val rotPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    /**
     * The layer is turned back by [deg], the effect drawn (into [result], like every effect), and
     * its result turned forward again. Content beyond the frame's corners while turned is lost.
     */
    override fun rotated(m: Effect, ctx: EffectContext, c: Canvas, deg: Float): Out {
        val cx = ctx.center.x; val cy = ctx.center.y
        val lc = Canvas(rotLayer)
        lc.drawColor(0, PorterDuff.Mode.CLEAR)
        lc.save(); lc.rotate(-deg, cx, cy); lc.drawBitmap(ctx.layer.bitmap, 0f, 0f, rotPaint); lc.restore()
        val o = drawEffect(m, ctx.withLayer(BitmapLayer(rotLayer)), c)
        if (o == Out.NONE) return o
        val oc = Canvas(rotOut)
        oc.drawColor(0, PorterDuff.Mode.CLEAR)
        oc.drawBitmap(result, 0f, 0f, null)
        c.drawColor(0, PorterDuff.Mode.CLEAR)
        c.save(); c.rotate(deg, cx, cy); c.drawBitmap(rotOut, 0f, 0f, rotPaint); c.restore()
        return o
    }

    /**
     * The part of the layer with any visible pixels, grown by 2 px (so filtered edges sample only
     * transparency), or null when it is empty. Copies (trail, motion blur, afterimage) draw only
     * this part: the layer has room around the frame and is mostly empty, and drawing all of it
     * once per copy made those effects several times slower.
     */
    override fun contentRect(layer: Layer): Rect? {
        val b = layer.bitmap
        val bw = b.width; val bh = b.height
        val a = if (bw == w && bh == h) px else IntArray(bw * bh)
        b.getPixels(a, 0, bw, 0, 0, bw, bh)
        var x0 = bw; var x1 = -1; var y0 = -1; var y1 = -1
        for (y in 0 until bh) {
            val row = y * bw
            var l = 0
            while (l < bw && (a[row + l] ushr 24) == 0) l++
            if (l == bw) continue
            var r = bw - 1
            while ((a[row + r] ushr 24) == 0) r--
            if (y0 < 0) y0 = y
            y1 = y
            if (l < x0) x0 = l
            if (r > x1) x1 = r
        }
        if (y0 < 0) return null
        return Rect((x0 - 2).coerceAtLeast(0), (y0 - 2).coerceAtLeast(0), (x1 + 3).coerceAtMost(bw), (y1 + 3).coerceAtMost(bh))
    }

    /**
     * A color blur of [src] ([radius] pixels, along x and / or y): three box passes (≈ Gaussian) on
     * premultiplied colors (no dark fringes at transparent edges), on a copy scaled down by about a
     * third of the radius, then scaled back up.
     */
    override fun blurred(src: Layer, radius: Float, horiz: Boolean, vert: Boolean): Layer = BitmapLayer(blurredBitmap(src.bitmap, radius, horiz, vert))

    private fun blurredBitmap(src: Bitmap, radius: Float, horiz: Boolean, vert: Boolean): Bitmap {
        val f = max(1f, radius / 3f)
        val w = if (horiz) max(1, (src.width / f).roundToInt()) else src.width
        val h = if (vert) max(1, (src.height / f).roundToInt()) else src.height
        val small = Bitmap.createScaledBitmap(src, w, h, true)
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        val a = IntArray(px.size); val rr = IntArray(px.size); val g = IntArray(px.size); val b = IntArray(px.size)
        for (i in px.indices) {
            val p = px[i]; val al = p ushr 24
            a[i] = al
            rr[i] = ((p shr 16) and 255) * al / 255
            g[i] = ((p shr 8) and 255) * al / 255
            b[i] = (p and 255) * al / 255
        }
        val rx = max(1, (radius / (if (horiz) f else 1f) / 1.7f).roundToInt())
        val ry = max(1, (radius / (if (vert) f else 1f) / 1.7f).roundToInt())
        val tmp = IntArray(max(w, h))
        for (ch in arrayOf(a, rr, g, b)) repeat(3) {
            if (horiz) boxPass(ch, w, h, rx, true, tmp)
            if (vert) boxPass(ch, w, h, ry, false, tmp)
        }
        for (i in px.indices) {
            val al = a[i].coerceIn(0, 255)
            px[i] = if (al == 0) 0 else (al shl 24) or
                ((rr[i] * 255 / al).coerceIn(0, 255) shl 16) or ((g[i] * 255 / al).coerceIn(0, 255) shl 8) or (b[i] * 255 / al).coerceIn(0, 255)
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(px, 0, w, 0, 0, w, h)
        return if (w == src.width && h == src.height) out else Bitmap.createScaledBitmap(out, src.width, src.height, true)
    }

    /** One box blur pass of radius [r] along rows ([alongX]) or columns; outside the picture = transparent. */
    private fun boxPass(ch: IntArray, w: Int, h: Int, r: Int, alongX: Boolean, tmp: IntArray) {
        val n = if (alongX) w else h
        val lines = if (alongX) h else w
        val win = 2 * r + 1
        for (l in 0 until lines) {
            fun idx(k: Int) = if (alongX) l * w + k else k * w + l
            var sum = 0
            for (k in 0..min(r, n - 1)) sum += ch[idx(k)]
            for (k in 0 until n) {
                tmp[k] = sum / win
                val add = k + r + 1; val sub = k - r
                if (add < n) sum += ch[idx(add)]
                if (sub >= 0) sum -= ch[idx(sub)]
            }
            for (k in 0 until n) ch[idx(k)] = tmp[k]
        }
    }

    override fun alphaMask(src: Layer, radius: Float): Mask {
        val bp = Paint()
        if (radius >= 0.5f) bp.maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL)
        val off = IntArray(2)
        val al = src.bitmap.extractAlpha(bp, off)
        return Mask(BitmapLayer(al), off[0].toFloat(), off[1].toFloat())
    }

    override fun drawTinted(c: Canvas, mask: Mask, dx: Float, dy: Float, color: Int, a: Int) {
        paint.reset(); paint.isAntiAlias = true; paint.isFilterBitmap = true
        paint.color = color
        paint.alpha = a.coerceIn(0, 255)
        mask.layer.draw(c, mask.x + dx, mask.y + dy, paint)
    }

    /** Per pixel (unpremultiplied ARGB) from the layer into the result. */
    private inline fun pixels(ctx: EffectContext, c: Canvas, f: (a: Int, r: Int, g: Int, b: Int) -> Int): Out {
        ctx.layer.bitmap.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val v = px[i]; val a = v ushr 24
            if (a == 0) { px[i] = 0; continue }
            px[i] = f(a, (v shr 16) and 0xFF, (v shr 8) and 0xFF, v and 0xFF)
        }
        result.setPixels(px, 0, w, 0, 0, w, h)
        return Out.DRAWN
    }

    override fun readBitmap(layer: Layer): Bitmap? {
        val b = layer.bitmap
        return if (b.width == w && b.height == h && b.config == Bitmap.Config.ARGB_8888) b else null
    }

    override fun readPixels(layer: Layer, out0: IntArray?): IntArray {
        val b = layer.bitmap
        val out = out0 ?: IntArray(w * h)
        if (b.width == w && b.height == h) b.getPixels(out, 0, w, 0, 0, w, h)
        else Bitmap.createScaledBitmap(b, w, h, true).getPixels(out, 0, w, 0, 0, w, h)
        return out
    }

    override fun blocks(src: Layer, c: Canvas, block: Float, high: Float) {
        val sw = max(1, (w / block).roundToInt()); val sh = max(1, (h / high).roundToInt())
        val small = Bitmap.createScaledBitmap(src.bitmap, sw, sh, true)
        paint.reset(); paint.isFilterBitmap = false; paint.isAntiAlias = false
        c.drawBitmap(small, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), paint)
    }

    override fun posterize(ctx: EffectContext, c: Canvas, n: Int): Out =
        pixels(ctx, c) { a, r, g, b -> argb(a, post(r, n), post(g, n), post(b, n)) }

    override fun lutMap(ctx: EffectContext, c: Canvas, lut: IntArray): Out = pixels(ctx, c) { a, r, g, b ->
        val v = lut[(lum(r, g, b) * 255).roundToInt().coerceIn(0, 255)]
        (a shl 24) or (v and 0xFFFFFF)
    }

    override fun curvesMap(ctx: EffectContext, c: Canvas, tables: Array<IntArray>): Out {
        val tr = tables[0]; val tg = tables[1]; val tb = tables[2]
        return pixels(ctx, c) { a, r, g, b -> argb(a, tr[r], tg[g], tb[b]) }
    }

    override fun tempSurface(): Surface = BitmapSurface(Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888))

    override fun remap(ctx: EffectContext, c: Canvas, kind: Int, cx: Float, cy: Float, radius: Float, a: Float, b: Float, cc: Float, form: Int, even: Float): Out {
        ctx.layer.bitmap.getPixels(px, 0, w, 0, 0, w, h)
        val out = FloatArray(2)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (!Warp.source(kind, x + 0.5f, y + 0.5f, cx, cy, radius, a, b, cc, out, form, even)) { px2[i] = px[i]; continue }
            val sx = floor(out[0]).toInt(); val sy = floor(out[1]).toInt()
            px2[i] = if (sx < 0 || sy < 0 || sx >= w || sy >= h) 0 else px[sy * w + sx]
        }
        result.setPixels(px2, 0, w, 0, 0, w, h)
        return Out.DRAWN_NO_CLIP
    }

    override fun scatter(ctx: EffectContext, c: Canvas, radius: Float, seed: Int, strands: Boolean): Out {
        ctx.layer.bitmap.getPixels(px, 0, w, 0, 0, w, h)
        val out = FloatArray(2)
        for (y in 0 until h) for (x in 0 until w) {
            Warp.scatterOffset(x, y, seed, radius, strands, out)
            val sx = (x + out[0]).roundToInt(); val sy = (y + out[1]).roundToInt()
            px2[y * w + x] = if (sx < 0 || sy < 0 || sx >= w || sy >= h) 0 else px[sy * w + sx]
        }
        result.setPixels(px2, 0, w, 0, 0, w, h)
        return Out.DRAWN_NO_CLIP
    }

    override fun rgbSplit(ctx: EffectContext, c: Canvas, dx: Int, dy: Int): Out {
        if (dx == 0 && dy == 0) return Out.NONE
        ctx.layer.bitmap.getPixels(px, 0, w, 0, 0, w, h)
        fun at(x: Int, y: Int): Int = if (x < 0 || y < 0 || x >= w || y >= h) 0 else px[y * w + x]
        for (y in 0 until h) for (x in 0 until w) {
            val pr = at(x - dx, y - dy); val pg = px[y * w + x]; val pb = at(x + dx, y + dy)
            val ar = pr ushr 24; val ag = pg ushr 24; val ab = pb ushr 24
            val a = max(ar, max(ag, ab))
            if (a == 0) { px2[y * w + x] = 0; continue }
            // premultiplied channels, then back to straight color
            val r = ((pr shr 16) and 0xFF) * ar / a
            val g = ((pg shr 8) and 0xFF) * ag / a
            val b = (pb and 0xFF) * ab / a
            px2[y * w + x] = argb(a, r, g, b)
        }
        result.setPixels(px2, 0, w, 0, 0, w, h)
        return Out.DRAWN_NO_CLIP
    }

    override fun deepFry(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val a = m.p("amount")
        filtered(c, ctx, deepFryMatrix(a, m.p("warm")))
        val n = m.i("speed")
        val step = if (n == 0) 0 else floor(ctx.t * n).toInt().mod(n)
        val crunch = m.p("noise") * 70f
        val levels = ((12 - (a * 7).toInt()).coerceAtLeast(3) * m.p("steps")).roundToInt().coerceAtLeast(2)
        result.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val v = px[i]; val al = v ushr 24
            if (al == 0) continue
            val nz = (hash01(i, step, 77) - 0.5f) * crunch
            px[i] = argb(
                al,
                post(((v shr 16) and 0xFF) + nz.toInt(), levels).coerceIn(0, 255),
                post(((v shr 8) and 0xFF) + nz.toInt(), levels).coerceIn(0, 255),
                post((v and 0xFF) + nz.toInt(), levels).coerceIn(0, 255),
            )
        }
        result.setPixels(px, 0, w, 0, 0, w, h)
        return Out.DRAWN
    }

    override fun vaporwave(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val lut = vaporLut(m.i("speed") * ctx.t, m.i("palette"))
        val amt = m.p("amount")
        val lines = m.p("lines")
        val period = max(2, (h / 90f).roundToInt() * 2) * m.i("spacing").coerceAtLeast(1)
        ctx.layer.bitmap.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val v = px[i]; val a = v ushr 24
            if (a == 0) continue
            val r = (v shr 16) and 0xFF; val g = (v shr 8) and 0xFF; val b = v and 0xFF
            val mp = lut[(lum(r, g, b) * 255).roundToInt().coerceIn(0, 255)]
            val dark = if (lines > 0f && (i / w) % period == 0) 1f - lines * 0.6f else 1f
            px[i] = argb(
                a,
                ((r + (((mp shr 16) and 0xFF) - r) * amt) * dark).roundToInt(),
                ((g + (((mp shr 8) and 0xFF) - g) * amt) * dark).roundToInt(),
                ((b + ((mp and 0xFF) - b) * amt) * dark).roundToInt(),
            )
        }
        result.setPixels(px, 0, w, 0, 0, w, h)
        return Out.DRAWN
    }

    override fun jpeg(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val block = 1.5f + m.p("amount") * 0.035f * ctx.unit
        blocks(ctx.layer, c, block)
        val n = m.i("levels").coerceAtLeast(2)
        result.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val v = px[i]; val a = v ushr 24
            if (a == 0) continue
            px[i] = argb(a, post((v shr 16) and 0xFF, n), post((v shr 8) and 0xFF, n), post(v and 0xFF, n))
        }
        result.setPixels(px, 0, w, 0, 0, w, h)
        return Out.DRAWN
    }

    override fun wave(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val amp = m.p("amount") * 0.06f * ctx.unit
        if (amp < 0.2f) return Out.NONE
        val len = (0.08f + m.p("length") * 0.9f) * ctx.unit
        val ph = TAU * m.i("speed") * ctx.t
        val dir = m.i("dir")
        val shape = m.i("shape"); val hold = CoreMore.hold(m.i("fix"), ctx.bounds)
        val mw = 32; val mh = 32
        val verts = FloatArray((mw + 1) * (mh + 1) * 2)
        var k = 0
        for (j in 0..mh) {
            val y = h * j / mh.toFloat()
            for (i in 0..mw) {
                val x = w * i / mw.toFloat()
                val k0 = CoreMore.loose(hold, x, y)
                val dx = if (dir == 0 || dir == 2) amp * CoreMore.crest(shape, TAU * (y - ctx.frame.top) / len + ph) * k0 else 0f
                val dy = if (dir == 1 || dir == 2) amp * CoreMore.crest(shape, TAU * (x - ctx.frame.left) / len + ph + 1.1f) * k0 else 0f
                verts[k++] = x + dx; verts[k++] = y + dy
            }
        }
        paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
        c.drawBitmapMesh(ctx.layer.bitmap, mw, mh, verts, 0, null, 0, paint)
        return Out.DRAWN_NO_CLIP
    }

    override fun drawMesh(c: Canvas, layer: Layer, x0: Int, y0: Int, x1: Int, y1: Int, g: Int, verts: FloatArray, torn: TornMesh?) {
        if (torn != null) {
            paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
            paint.shader = android.graphics.BitmapShader(layer.bitmap, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
            c.drawVertices(Canvas.VertexMode.TRIANGLES, verts.size, verts, 0, torn.from, 0, null, 0, torn.idx, 0, torn.idx.size, paint)
            paint.shader = null
            return
        }
        val crop = Bitmap.createBitmap(layer.bitmap, x0, y0, x1 - x0, y1 - y0)
        paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
        c.drawBitmapMesh(crop, g, g, verts, 0, null, 0, paint)
        crop.recycle()
    }
}

/** Shapes for particles and overlays. */
object Shapes {
    fun heart(path: Path, x: Float, y: Float, s: Float) {
        if (OwnShape.instead("heart", path, x, y, s)) return
        path.reset()
        path.moveTo(x, y + s * 0.9f)
        path.cubicTo(x - s * 1.3f, y + s * 0.1f, x - s * 0.9f, y - s * 1.0f, x, y - s * 0.35f)
        path.cubicTo(x + s * 0.9f, y - s * 1.0f, x + s * 1.3f, y + s * 0.1f, x, y + s * 0.9f)
        path.close()
    }

    fun star(path: Path, x: Float, y: Float, r: Float, points: Int = 5, inner: Float = 0.45f) {
        if (OwnShape.instead("star", path, x, y, r)) return
        path.reset()
        for (i in 0 until points * 2) {
            val rr = if (i % 2 == 0) r else r * inner
            val a = -PIF / 2 + PIF * i / points
            val px = x + rr * cos(a); val py = y + rr * sin(a)
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }
}

/** Meme captions: bold text with an outline, fitted to the width. */
object Captions {
    private val typeface: Typeface by lazy {
        runCatching { Typeface.create("sans-serif-black", Typeface.NORMAL) }.getOrDefault(Typeface.DEFAULT_BOLD)
    }

    /** One line (or several, split at \n) centered at [cx] / [cy], scaled down to fit [maxW]. */
    fun fitText(
        c: Canvas, text: String, cx: Float, cy: Float, maxW: Float, size: Float,
        fill: Int, stroke: Int, strokeW: Float, paint: Paint,
        perChar: ((index: Int, x: Float, y: Float) -> Triple<Float, Float, Int>)? = null,
    ) {
        val lines = text.split('\n')
        paint.reset(); paint.isAntiAlias = true; paint.typeface = typeface; paint.textAlign = Paint.Align.LEFT
        paint.textSize = size
        val widest = lines.maxOf { paint.measureText(it) }.coerceAtLeast(1f)
        val ts = if (widest > maxW) size * maxW / widest else size
        paint.textSize = ts
        val fm = paint.fontMetrics
        val lineH = (fm.descent - fm.ascent) * 0.95f
        var y = cy - lineH * (lines.size - 1) / 2f - (fm.ascent + fm.descent) / 2f
        var index = 0
        for (line in lines) {
            val lw = paint.measureText(line)
            var x = cx - lw / 2
            for (ch in line) {
                val s = ch.toString()
                val cw = paint.measureText(s)
                val (ox, oy, col) = perChar?.invoke(index, x, y) ?: Triple(0f, 0f, fill)
                if (col != 0) {
                    if (strokeW > 0f && Color.alpha(stroke) > 0) {
                        paint.style = Paint.Style.STROKE; paint.strokeWidth = strokeW; paint.strokeJoin = Paint.Join.ROUND
                        paint.color = stroke
                        c.drawText(s, x + ox, y + oy, paint)
                    }
                    paint.style = Paint.Style.FILL; paint.color = col
                    c.drawText(s, x + ox, y + oy, paint)
                }
                x += cw
                index++
            }
            y += lineH
        }
    }

    fun draw(c: Canvas, m: Effect, ctx: EffectContext, w: Int, h: Int, text: String, paint: Paint) {
        if (text.isBlank()) return
        val size = (0.05f + m.p("size") * 0.16f) * ctx.unit
        val margin = size * 0.75f
        val n = m.i("speed").coerceAtLeast(1)
        val f = frac(ctx.t * n)
        val fr = ctx.frame
        var cx = fr.centerX()
        var cy = when (m.i("place")) {
            0 -> fr.top + margin
            1 -> fr.bottom - margin
            else -> ctx.center.y
        }
        if (m.i("place") == 2) ctx.anchor(m.anchor)?.let { cx = it.x; cy = it.y } ?: run { cx = ctx.center.x }
        val anim = m.i("anim")
        var scale = 1f
        if (anim == 1) { cx += size * 0.12f * jitter(ctx.t, n * 3, 0.5f); cy += size * 0.12f * jitter(ctx.t, n * 3, 1.9f) }
        if (anim == 2) scale = 1f + 0.35f * exp(-f * 7f)
        val total = text.count { it != '\n' }
        val visible = if (anim == 5) (f * 1.4f * total).toInt() else Int.MAX_VALUE
        if (m.p("bar") > 0.5f) {
            paint.reset(); paint.color = m.c("barColor")
            c.drawRect(fr.left, cy - size * 0.75f * scale, fr.right, cy + size * 0.75f * scale, paint)
        }
        val fill = m.c("color")
        val perChar: ((Int, Float, Float) -> Triple<Float, Float, Int>)? = when (anim) {
            3 -> { i, _, _ -> Triple(0f, size * 0.18f * sin(TAU * f + i * 0.6f), fill) }
            4 -> { i, _, _ -> Triple(0f, 0f, Color.HSVToColor(floatArrayOf(((i * 30f + 360f * f) % 360f), 0.85f, 1f))) }
            5 -> { i, _, _ -> Triple(0f, 0f, if (i < visible) fill else 0) }
            6 -> { i, _, _ -> Triple(0f, -size * 0.3f * kotlin.math.abs(sin(PIF * (f * 2f - i * 0.15f))), fill) }
            7 -> { i, _, _ ->
                // one after another, then all away together
                val v = ((f * 1.6f - i.toFloat() / total.coerceAtLeast(1)) * 4f).coerceIn(0f, 1f) * ((1f - f) * 8f).coerceIn(0f, 1f)
                Triple(0f, 0f, if (v <= 0f) 0 else Color.argb((Color.alpha(fill) * v).toInt(), Color.red(fill), Color.green(fill), Color.blue(fill)))
            }
            else -> null
        }
        c.save()
        c.scale(scale, scale, cx, cy)
        if (m.p("tilt") != 0f) c.rotate(m.p("tilt"), cx, cy)
        fitText(c, text, cx, cy, w * 0.94f, size, fill, m.c("stroke"), size * 0.22f * m.p("outline"), paint, perChar)
        c.restore()
    }
}

/** Effect types that failed this session (each logged once). */
private val failedTypes: MutableSet<com.subspace.stickerlab.data.EffectType> = java.util.Collections.synchronizedSet(HashSet())
