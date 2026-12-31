package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.Effect
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The effects on the GPU: every layer and result is a recorded [android.graphics.RenderNode]
 * ([NodeLayer], from [nodes]), nothing is drawn until the whole frame is (see [FrameRenderer]).
 * Pixel effects are AGSL shaders ([GpuShaders]) run over a node's content, blurs are the GPU's
 * Gaussian blur. Looks like the CPU effects; not identical to the pixel (rounding, a Gaussian
 * instead of box passes, noise patterns).
 */
class GpuEffects(w: Int, h: Int, private val nodes: NodePool) : Effects(w, h) {
    companion object {
        /** Bones / Jiggle meshes from a picture kept on the GPU (Android 14+), else read back. */
        @Volatile var meshOnGpu = true

        private val logged: MutableSet<com.subspace.stickerlab.data.EffectType> = java.util.Collections.synchronizedSet(HashSet())
    }

    private var result: Surface? = null

    /** The part of the current effect's result that will be left of it ([begins]); null = all of it may be. */
    private var cutTo: Rect? = null
    /** The part of the current result with anything in it, when the effect told ([drewOnly]). */
    private var drewIn: Rect? = null
    /** The current effect may be repeated across a camera's view: there is more than one of it says. */
    private var tiled = false

    override fun begins(layer: Layer, cut: Boolean, tiled: Boolean) { cutTo = if (cut && !tiled && GpuFast.areas) layer.area else null; this.tiled = tiled }

    override fun drewOnly(c: Canvas, ctx: EffectContext, mask: Layer, reach: Float) {
        if (GpuFast.areas && c === result?.canvas) drewIn = Areas.grown(mask.area, reach + 1f)
    }

    /**
     * [block] draws into [c] for an effect that ends with [Out.DRAWN]: when [c] is its result, only
     * where the layer it is cut to has anything. Its shader is then worked out there only.
     */
    fun inPlace(c: Canvas, block: () -> Unit) {
        val a = cutTo?.takeIf { c === result?.canvas } ?: return block()
        val n = c.save()
        c.clipRect(a)
        block()
        c.restoreToCount(n)
    }

    /** What is drawn into [c] now lies where [src] has something. */
    private fun onIt(src: Layer, c: Canvas) { if (GpuFast.areas && c === result?.canvas) drewIn = src.area }

    /** [drawShader] for a [shader] that leaves clear pixels clear, whatever is around them (a recolor): worked out only where [src] has something. */
    fun drawOnIt(src: Layer, shader: RuntimeShader, c: Canvas) {
        val l = shaded(src, shader)
        if (GpuFast.areas) (l as? NodeLayer)?.area = src.area
        l.draw(c, 0f, 0f, null)
        onIt(src, c)
    }

    /** [drawShader] for an effect that ends with [Out.DRAWN] ([inPlace]). */
    fun drawInPlace(src: Layer, shader: RuntimeShader, c: Canvas) = inPlace(c) { drawShader(src, shader, c) }

    /** A failing effect on the GPU (e.g. a shader the driver will not compile) is logged once per type. */
    override fun onError(m: Effect, e: Throwable) {
        if (logged.add(m.type)) android.util.Log.w("GpuEffects", "effect ${m.type} failed on the GPU", e)
    }


    private fun surface() = nodes.surface(w, h)

    /** Same pool: a nested stack's layers are nodes of this frame too. */
    override fun makeChild(): Effects = GpuEffects(w, h, nodes)

    /** A node of this frame of any size (the wide packs of [GpuDistance]). */
    fun nodeSurface(w: Int, h: Int) = nodes.surface(w, h)

    /** [src] drawn into a node of its own with [effect] on it (blur, shader…). */
    private fun withEffect(src: Layer, effect: RenderEffect?, paint: Paint? = null): Layer {
        val s = surface()
        src.draw(s.canvas, 0f, 0f, paint)
        val l = s.finish() as NodeLayer
        if (effect != null) l.node.setRenderEffect(effect)
        return l
    }

    /** [src] through the AGSL [shader] (its `content` = the layer). */
    private fun shaded(src: Layer, shader: RuntimeShader): Layer =
        withEffect(src, RenderEffect.createRuntimeShaderEffect(shader, "content"))

    /** [src] through [shader] (its `content` = the layer) drawn into [c]: a CPU pixel effect ported to the GPU ([GpuPorts]). */
    fun drawShader(src: Layer, shader: RuntimeShader, c: Canvas) = shaded(src, shader).draw(c, 0f, 0f, null)

    /** What [paint] draws, [n] pixels wide and high, through [shader] (its `content`) into [c]. */
    fun drawThrough(n: Int, shader: RuntimeShader, c: Canvas, paint: (Canvas) -> Unit) {
        val s = nodes.surface(n, n)
        paint(s.canvas)
        val l = s.finish() as NodeLayer
        l.node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"))
        l.draw(c, 0f, 0f, null)
    }

    /**
     * [src] through [shader] into [c], or, while [ShaderChain.active] and [src] is a
     * [ShaderLayer], [shader] plugged onto it as this effect's result (no picture drawn). Only
     * for shaders that read `content` by position and nothing else (no layer size inside).
     * [cut]: the effect ends with [Out.DRAWN] ([inPlace]); [onIt]: it leaves clear pixels clear ([drawOnIt]).
     */
    fun drawLinked(src: Layer, shader: RuntimeShader, c: Canvas, cut: Boolean = false, onIt: Boolean = false) {
        val from = (src as? ShaderLayer)?.shader
        if (ShaderChain.active && from != null && c === result?.canvas && chained == null) {
            shader.setInputShader("content", from)
            chained = shader
            return
        }
        if (onIt) drawOnIt(src, shader, c) else if (cut) drawInPlace(src, shader, c) else shaded(src, shader).draw(c, 0f, 0f, null)
    }

    /** This effect's result is [shader] (layer pixels, no edge) when chaining; false = draw it as usual. */
    fun startChain(src: Layer, shader: Shader, c: Canvas): Boolean {
        if (!ShaderChain.active || src !is ShaderLayer || c !== result?.canvas || chained != null) return false
        chained = shader
        return true
    }

    /** The current effect's result as a shader ([drawLinked], [startChain]); null = drawn into [result]. */
    private var chained: Shader? = null

    override fun beginResult(): Canvas = surface().also { result = it; chained = null; cutTo = null; drewIn = null; tiled = false; ending = null; ended = null }.canvas

    /** How the current effect may put its result onto the layer itself; null = that is done for it. */
    private var ending: GpuEnding? = null
    /** The layer with the current effect's result on it ([whole]). */
    private var ended: NodeLayer? = null

    override fun mayEnd(layer: Layer, clip: Boolean, blend: ModBlend, opacity: Float) {
        if (GpuFast.ends && layer is NodeLayer && blend in GpuEnding.BLENDS) ending = GpuEnding(layer, clip, blend, opacity)
    }

    /**
     * The current effect, which ends with [Out.DRAWN] and draws nothing else into [c], is the shader [src] ([name], [setup])
     * over [of], or over a pack of it ([pack]): drawn with its cut and blend in it. False = not here, draw it as usual.
     */
    internal fun whole(name: String, src: String, of: Layer, c: Canvas, pack: (() -> NodeLayer?)? = null, setup: RuntimeShader.() -> Unit): Boolean {
        val e = ending?.takeIf { it.layer === of && c === result?.canvas && ended == null && GpuEnding.can(src) } ?: return false
        val sh = GpuPorts.make("$name, put on", e.source(src, pack != null)) { setup(); setFloatUniform("endOp_", e.op) } ?: return false
        // (a pack's right half stays empty: the layer is the left one)
        val l = if (pack == null) shaded(of, sh) as NodeLayer else NodeLayer(GpuDistance.pass(this, pack() ?: return false, sh).node, w, h)
        if (GpuFast.areas && e.clip) l.area = of.area
        ended = l
        return true
    }

    override fun dropResult() {
        result?.finish()
        result = null
        chained = null
    }

    override fun resultAsPicture() {
        val sh = chained ?: return
        chained = null
        ShaderLayer(sh).draw(result!!.canvas, 0f, 0f, null)
    }

    override fun drewFar() { drewIn = null }

    /** A chained result put onto [layer] as [endResult] would; null = it has to be drawn as a picture. */
    private fun endChained(res: Shader, layer: Layer, clip: Boolean, blend: ModBlend, opacity: Float): Layer? {
        val base = (layer as? ShaderLayer) ?: return null
        val under = base.shader
        if (MultiplyAdd.on(blend) && under != null) return null
        val a = opacity.coerceIn(0f, 1f)
        var top = res
        if (clip) top = if (under == null) return ShaderLayer(null) else ShaderChain.composed(top, under, BlendMode.DST_IN)
        if (blend == ModBlend.REPLACE) {
            if (a >= 1f) return ShaderLayer(top)
            return ShaderLayer(ShaderChain.mixed(under ?: ShaderChain.clear, top, a))
        }
        if (a < 1f) top = ShaderChain.scaled(top, a)
        // every blend mode onto nothing leaves the result as it is
        if (under == null) return ShaderLayer(top)
        return ShaderLayer(ShaderChain.composed(under, top, blendModeOf(blend)))
    }

    override fun endResult(layer: Layer, clip: Boolean, blend: ModBlend, opacity: Float): Layer {
        val r = result!!
        result = null
        ended?.let {
            ended = null; r.finish()
            // (nobody draws it: it never becomes a texture)
            nodes.pending -= w.toLong() * h * 4
            return it
        }
        chained?.let { sh ->
            chained = null
            endChained(sh, layer, clip, blend, opacity)?.let { r.finish(); return it }
            ShaderLayer(sh).draw(r.canvas, 0f, 0f, null)
        }
        return putResult(layer, finished(r, layer, clip), blend, opacity)
    }

    private fun finished(r: Surface, layer: Layer, clip: Boolean): Layer {
        val a = layer.area?.takeIf { clip && GpuFast.areas }
        if (clip) {
            // where the layer has nothing the result is cleared, the rest is cut to its shape
            if (a != null) { Areas.clearAround(r.canvas, a, w, h); r.canvas.clipRect(a) }
            p2.reset(); p2.blendMode = BlendMode.DST_IN
            layer.draw(r.canvas, 0f, 0f, p2)
        }
        val out = r.finish()
        (out as? NodeLayer)?.area = a ?: drewIn.takeIf { !tiled }
        return out
    }

    override fun finishResult(layer: Layer, clip: Boolean): Layer? {
        // a chained result is a shader, not a picture: ended as usual
        if (chained != null) return null
        val r = result ?: return null
        result = null
        return finished(r, layer, clip)
    }

    override fun putResult(layer: Layer, res: Layer, blend: ModBlend, opacity: Float): Layer {
        val a = (opacity.coerceIn(0f, 1f) * 255).roundToInt()
        // layer × 0 + result × 1
        if (GpuFast.direct && blend == ModBlend.REPLACE && a == 255) return res
        val s = surface()
        val lc = s.canvas
        // both have nothing outside this
        val area = if (GpuFast.areas) Areas.union(layer.area, res.area) else null
        area?.let { lc.clipRect(it) }
        layer.draw(lc, 0f, 0f, null)
        p2.reset(); p2.isFilterBitmap = true
        if (blend == ModBlend.REPLACE) {
            // crossfade: layer × (1 − o) + result × o
            lc.drawColor(Color.argb(255 - a, 0, 0, 0), BlendMode.DST_IN)
            p2.alpha = a
            p2.blendMode = BlendMode.PLUS
        } else {
            p2.alpha = a
            p2.blendMode = blendModeOf(blend)
        }
        if (MultiplyAdd.on(blend)) MultiplyAdd.onto(lc, p2, { layer.draw(lc, 0f, 0f, it) }) { res.draw(lc, 0f, 0f, it) } else res.draw(lc, 0f, 0f, p2)
        return s.finish().also { (it as? NodeLayer)?.area = area }
    }

    override fun scratchSurface(): Surface = surface()

    private val rotPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    override fun rotated(m: Effect, ctx: EffectContext, c: Canvas, deg: Float): Out {
        val cx = ctx.center.x; val cy = ctx.center.y
        val back = surface()
        back.canvas.rotate(-deg, cx, cy)
        ctx.layer.draw(back.canvas, 0f, 0f, rotPaint)
        val turned = back.finish()
        val inner = surface()
        val o = drawEffect(m, ctx.withLayer(turned), inner.canvas)
        val drawn = inner.finish()
        if (o == Out.NONE) return o
        c.save(); c.rotate(deg, cx, cy)
        drawn.draw(c, 0f, 0f, rotPaint)
        c.restore()
        return o
    }

    override fun contentRect(layer: Layer): Rect = Rect(0, 0, w, h)

    override fun blurred(src: Layer, radius: Float, horiz: Boolean, vert: Boolean): Layer {
        // a Gaussian about as wide as the CPU's three box passes
        val sigma = radius / 1.7f
        val rx = if (horiz) GpuShaders.blurRadius(sigma) else 0f
        val ry = if (vert) GpuShaders.blurRadius(sigma) else 0f
        if (rx <= 0f && ry <= 0f) return src
        return withEffect(src, GpuShaders.blur(rx, ry)).also { spread(it, src, rx, ry) }
    }

    /** [l] is [src] blurred by the radii [rx], [ry]: its area (none known when the edge is repeated past the layer). */
    private fun spread(l: Layer, src: Layer, rx: Float, ry: Float) {
        if (GpuFast.areas && !EdgeClamp.on) (l as? NodeLayer)?.area = Areas.grown(src.area, Areas.blurReach(rx), Areas.blurReach(ry))
    }

    private val white = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)

    override fun alphaMask(src: Layer, radius: Float): Mask {
        // the shape in white; blurred like a blur mask filter of that radius
        val p = Paint().apply { colorFilter = white }
        val l = withEffect(src, if (radius >= 0.5f) GpuShaders.blur(radius, radius) else null, p)
        spread(l, src, if (radius >= 0.5f) radius else 0f, if (radius >= 0.5f) radius else 0f)
        return Mask(l, 0f, 0f)
    }

    override fun drawTinted(c: Canvas, mask: Mask, dx: Float, dy: Float, color: Int, a: Int) {
        paint.reset()
        paint.colorFilter = PorterDuffColorFilter(color or (0xFF shl 24), PorterDuff.Mode.SRC_IN)
        paint.alpha = a.coerceIn(0, 255)
        // (this filter leaves clear pixels clear)
        val a = mask.layer.area?.takeIf { GpuFast.areas }
        val n = c.save()
        a?.let { c.clipRect(it.left + mask.x + dx, it.top + mask.y + dy, it.right + mask.x + dx, it.bottom + mask.y + dy) }
        mask.layer.draw(c, mask.x + dx, mask.y + dy, paint)
        c.restoreToCount(n)
        paint.colorFilter = null
    }

    override fun drawTintedAll(c: Canvas, mask: Mask, xy: FloatArray, color: Int, alphas: IntArray) {
        // (while the edge is repeated the shader would read it past the layer too, a copy ends there)
        if (!GpuFast.rings || alphas.size < 2 || alphas.size > TintedCopies.MOST || EdgeClamp.on || mask.x != 0f || mask.y != 0f) return super.drawTintedAll(c, mask, xy, color, alphas)
        val rs = GpuPorts.make("tinted copies", TintedCopies.of(alphas.size)) { TintedCopies.set(this, xy, color, alphas) }
            ?: return super.drawTintedAll(c, mask, xy, color, alphas)
        val l = shaded(mask.layer, rs)
        if (GpuFast.areas) (l as? NodeLayer)?.area = Areas.grown(mask.layer.area, xy.maxOf { kotlin.math.abs(it) } + 1f)
        l.draw(c, 0f, 0f, null)
    }

    /** The layer drawn on the GPU on its own and read back (CPU pixel effects; like [drawMesh]). */
    override fun readBitmap(layer: Layer): Bitmap? {
        if (GpuFast.reads) {
            nodes.reads[layer]?.let { return it }
            GpuFx.flat((layer as? NodeLayer)?.node) { GpuFx.read(w, h) { gc -> layer.draw(gc, 0f, 0f, null) } }?.let { r ->
                nodes.hold(r.picture, r.buffer, GpuFx::giveBack)
                refill(layer, r.picture, 0, 0)
                nodes.reads[layer] = r.pixels
                return r.pixels
            }
        }
        val bmp = GpuFx.flat((layer as? NodeLayer)?.node) { GpuFx.render(w, h) { gc -> layer.draw(gc, 0f, 0f, null) } } ?: return null
        refill(layer, bmp, 0, 0)
        if (GpuFast.reads) nodes.reads[layer] = bmp
        return bmp
    }

    override fun readPixels(layer: Layer, out0: IntArray?): IntArray {
        val bmp = readBitmap(layer) ?: throw IllegalStateException("GPU: could not read the layer back")
        val out = out0 ?: IntArray(w * h)
        bmp.getPixels(out, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * The straight pixels of what [draw] draws, [layer] among it (as it is, or the element at another
     * moment): drawn on the GPU, a software canvas takes no nodes. That leaves [layer] empty, so it is
     * recorded again as what it showed.
     */
    fun picture(layer: Layer, draw: (Canvas, Paint) -> Unit): IntArray {
        val shown = readBitmap(layer) ?: throw IllegalStateException("GPU: could not read the layer back")
        val s = surface()
        draw(s.canvas, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return readPixels(s.finish(), null).also { refill(layer, shown, 0, 0) }
    }

    /**
     * Drawing a node on the GPU on its own ([GpuFx.render]) leaves it (and every node it draws)
     * empty afterwards: the renderer is destroyed after each picture, and with it the display
     * lists of the nodes it drew. The layer an effect read back is still needed (most effects draw
     * their result over or behind it: without this the element vanished and only, say, its glow
     * was left), so it is recorded again as the picture just read, which is what it showed.
     */
    private fun refill(layer: Layer, bmp: Bitmap, x: Int, y: Int) {
        val node = (layer as? NodeLayer)?.node ?: return
        node.setRenderEffect(null)
        val c = node.beginRecording(layer.w, layer.h)
        try { c.drawBitmap(bmp, x.toFloat(), y.toFloat(), null) } finally { node.endRecording() }
    }

    /**
     * [layers] as pictures on the GPU (see [GpuFx.keep]), freed after the frame; null = not
     * possible. In the order they were made: a layer may draw those before it, and drawing it on
     * its own leaves them empty, so they are recorded again from their pictures each time. All
     * can be drawn afterwards, and none needs another any more.
     */
    internal fun pictures(layers: List<Layer>): Map<Layer, Bitmap>? {
        val out = java.util.IdentityHashMap<Layer, Bitmap>()
        val made = ArrayList<Layer>()
        fun again() { for (l in made) refill(l, out.getValue(l), 0, 0) }
        var whole = true
        for (l in layers) {
            if (l in out) continue
            var hw = nodes.pictures[l]
            if (hw == null) {
                again()
                val n = l as? NodeLayer ?: (surface().also { l.draw(it.canvas, 0f, 0f, null) }.finish() as NodeLayer)
                val kept = try { GpuFx.keep(n.node, n.w, n.h) } catch (e: Throwable) { null }
                if (kept == null) { whole = false; break }
                nodes.hold(kept.second, kept.first)
                hw = kept.second
                nodes.pictures[l] = hw
            }
            out[l] = hw
            made += l
        }
        again()
        return out.takeIf { whole }
    }

    /** Makes [layers] (in the order they were made) independent of each other, so each can be read back without emptying the others. */
    internal fun detach(layers: List<Layer>) {
        val all = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Layer, Boolean>()).let { s -> layers.filter { s.add(it) } }
        if (all.size < 2 || pictures(all) != null) return
        // no pictures on the GPU here (before Android 14): through memory
        val read = ArrayList<Pair<Layer, Bitmap>>()
        for (l in all) {
            read += l to (readBitmap(l) ?: return)
            for ((d, bmp) in read) refill(d, bmp, 0, 0)
        }
    }

    override fun blocks(src: Layer, c: Canvas, block: Float, high: Float) {
        drawInPlace(src, GpuShaders.blocks(w, h, block, 0, high), c)
    }

    /** This frame's distance searches ([GpuDistance.pack]). */
    internal val searches get() = nodes.searches

    /** Layer [to] has the outline of [from], as far as [n] effects that keep it leave it ([GpuDistance.keepsOutline]). */
    private fun sameOutline(from: Layer, to: Layer, n: Int) { if (GpuFast.share) nodes.searches.same(from, to, n) }

    override fun put(m: Effect, clip: Boolean, from: Layer, to: Layer) { if (GpuFast.share && GpuDistance.keepsOutline(m, clip)) sameOutline(from, to, 1) }

    // ---- color effects in one shader ([GpuFuse]) ---------------------------------------------------

    /** Effects are asked for their [GpuFuse.Part] instead of being drawn. */
    var collecting = false
        private set
    private var part: GpuFuse.Part? = null

    /** The answer of the effect asked ([collecting]). */
    fun gives(p: GpuFuse.Part?): Out { part = p; return Out.DRAWN }

    private val nowhere by lazy { Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)) }

    override fun together(mods: List<Effect>, i: Int, ctx: EffectContext): Pair<Layer, Int>? {
        // (what a camera sees of a background: some are repeated across it, see drawInView)
        if (!GpuFast.fuse || ctx.view != null || (ShaderChain.active && ctx.layer is ShaderLayer) || !GpuFuse.may(mods[i])) return null
        val (steps, end) = steps(mods, i, ctx)
        if (steps.size < 2) return null
        val t0 = System.nanoTime()
        val sh = GpuFuse.shader(steps) ?: return null
        val l = shaded(ctx.layer, sh)
        val run = mods.subList(i, end).filter { it.on && it.opacity > 0f }
        // each only recolors what is there: nothing is added around it (a Node effect not cut to the layer may fill it all)
        if (GpuFast.areas && run.all { it.clip || it.type != com.subspace.stickerlab.data.EffectType.NODE_FX }) (l as? NodeLayer)?.area = ctx.layer.area
        if (run.all { GpuDistance.keepsOutline(it, it.clip) }) sameOutline(ctx.layer, l, run.size)
        FramePerf.add("fx colors in one", System.nanoTime() - t0)
        return l to end
    }

    /** The color effects of [mods] from [i] on that can go into one shader, and the index after them. */
    fun steps(mods: List<Effect>, i: Int, ctx: EffectContext): Pair<List<GpuFuse.Step>, Int> {
        val out = ArrayList<GpuFuse.Step>()
        var end = i
        // (a second one is needed for it to be worth asking the first)
        if ((i + 1 until mods.size).firstOrNull { mods[it].on && mods[it].opacity > 0f }?.let { GpuFuse.may(mods[it]) } != true) return out to i
        val blind = ctx.withLayer(GpuFuse.Unread)
        while (end < mods.size && out.size < GpuFuse.MOST) {
            val m = mods[end]
            if (!m.on || m.opacity <= 0f) { end++; continue }
            if (!GpuFuse.may(m)) break
            part = null; collecting = true
            val o = try { drawEffect(m, ownTime(m, blind), nowhere) } catch (e: Throwable) { null } finally { collecting = false }
            if (o == Out.NONE) { end++; continue }
            val p = part?.takeIf { o != null } ?: break
            out += GpuFuse.Step(p, m.clip && o == Out.DRAWN, m.blend, m.opacity)
            end++
        }
        return out to end
    }

    override fun filtered(c: Canvas, ctx: EffectContext, cm: ColorMatrix): Out = if (collecting) gives(GpuFuse.matrix(cm)) else {
        // (one that leaves alpha alone leaves clear pixels clear; else the whole layer may be filled)
        val a = cm.array
        val clear = GpuFast.areas && a[15] == 0f && a[16] == 0f && a[17] == 0f && a[19] == 0f
        val n = c.save()
        if (clear) ctx.layer.area?.let { c.clipRect(it) }
        super.filtered(c, ctx, cm)
        c.restoreToCount(n)
        if (clear) onIt(ctx.layer, c)
        Out.DRAWN
    }

    override fun posterize(ctx: EffectContext, c: Canvas, n: Int): Out {
        if (collecting) return gives(GpuFuse.levels(n))
        drawLinked(ctx.layer, GpuShaders.blocks(w, h, 0f, n), c, onIt = true)
        return Out.DRAWN
    }

    override fun lutMap(ctx: EffectContext, c: Canvas, lut: IntArray): Out {
        if (collecting) return gives(GpuShaders.lutPart(lut, 1f, 0, 1f))
        drawLinked(ctx.layer, GpuShaders.lut(lut, 1f, 0, 1f), c, onIt = true)
        return Out.DRAWN
    }

    override fun curvesMap(ctx: EffectContext, c: Canvas, tables: Array<IntArray>): Out {
        if (collecting) return gives(GpuShaders.curvesPart(tables))
        drawLinked(ctx.layer, GpuShaders.curves(tables), c, onIt = true)
        return Out.DRAWN
    }

    override fun tempSurface(): Surface = surface()

    override fun remap(ctx: EffectContext, c: Canvas, kind: Int, cx: Float, cy: Float, radius: Float, a: Float, b: Float, cc: Float, form: Int, even: Float): Out {
        drawLinked(ctx.layer, GpuShaders.warp(kind, cx, cy, radius, a, b, cc, form, even), c)
        return Out.DRAWN_NO_CLIP
    }

    override fun scatter(ctx: EffectContext, c: Canvas, radius: Float, seed: Int, strands: Boolean): Out {
        drawLinked(ctx.layer, GpuShaders.scatter(radius, seed, strands), c)
        return Out.DRAWN_NO_CLIP
    }

    override fun rgbSplit(ctx: EffectContext, c: Canvas, dx: Int, dy: Int): Out {
        if (dx == 0 && dy == 0) return Out.NONE
        shaded(ctx.layer, GpuShaders.rgbSplit(w, h, dx.toFloat(), dy.toFloat())).draw(c, 0f, 0f, null)
        return Out.DRAWN_NO_CLIP
    }

    override fun deepFry(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val a = m.p("amount")
        val n = m.i("speed")
        val step = if (n == 0) 0 else floor(ctx.t * n).toInt().mod(n)
        val levels = ((12 - (a * 7).toInt()).coerceAtLeast(3) * m.p("steps")).roundToInt().coerceAtLeast(2)
        drawLinked(ctx.layer, GpuShaders.deepFry(deepFryMatrix(a, m.p("warm")), m.p("noise") * 70f, levels, step), c, onIt = true)
        return Out.DRAWN
    }

    override fun vaporwave(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val lines = m.p("lines")
        val period = max(2, (h / 90f).roundToInt() * 2) * m.i("spacing").coerceAtLeast(1)
        val sh = GpuShaders.lut(vaporLut(m.i("speed") * ctx.t, m.i("palette")), m.p("amount"), if (lines > 0f) period else 0, 1f - lines * 0.6f)
        drawOnIt(ctx.layer, sh, c)
        return Out.DRAWN
    }

    override fun jpeg(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val block = 1.5f + m.p("amount") * 0.035f * ctx.unit
        drawInPlace(ctx.layer, GpuShaders.blocks(w, h, block, m.i("levels").coerceAtLeast(2)), c)
        return Out.DRAWN
    }

    override fun wave(m: Effect, ctx: EffectContext, c: Canvas): Out {
        val amp = m.p("amount") * 0.06f * ctx.unit
        if (amp < 0.2f) return Out.NONE
        val len = (0.08f + m.p("length") * 0.9f) * ctx.unit
        val ph = TAU * m.i("speed") * ctx.t
        // counted from the frame, whatever room the layer has around it (each depth slice has its own)
        shaded(ctx.layer, GpuShaders.wave(w, h, amp, len, ph - TAU * ctx.frame.top / len, ph - TAU * ctx.frame.left / len, m.i("dir"), m.i("shape"), CoreMore.hold(m.i("fix"), ctx.bounds))).draw(c, 0f, 0f, null)
        return Out.DRAWN_NO_CLIP
    }

    override fun addLight(c: Canvas, parts: List<LightPart>, cx: Float, cy: Float): Boolean {
        if (!GpuFast.light) return false
        val sum = OnePass.sum(this, parts, cx, cy) ?: return false
        sum.draw(c, 0f, 0f, Paint().apply { blendMode = BlendMode.PLUS })
        return true
    }

    override fun copies(layer: Layer, copies: List<CopyAt>, plus: Boolean): Layer? =
        if (GpuFast.copies) MovedCopies.draw(this, layer, copies, plus) else null

    /** [verts] textured with [bmp] (a picture of the layer) at [texs], as [idx] joins them. */
    private fun meshFrom(c: Canvas, bmp: Bitmap, verts: FloatArray, texs: FloatArray, idx: ShortArray) {
        paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
        paint.shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        c.drawVertices(Canvas.VertexMode.TRIANGLES, verts.size, verts, 0, texs, 0, null, 0, idx, 0, idx.size, paint)
        paint.shader = null
    }

    /** The layer pixels of the corners of [g]² cells over the area [x0], [y0] – [x1], [y1]. */
    private fun meshPlaces(x0: Int, y0: Int, x1: Int, y1: Int, g: Int): FloatArray {
        val texs = FloatArray((g + 1) * (g + 1) * 2)
        var k = 0
        for (yy in 0..g) for (xx in 0..g) {
            texs[k++] = x0 + (x1 - x0) * xx / g.toFloat()
            texs[k++] = y0 + (y1 - y0) * yy / g.toFloat()
        }
        return texs
    }

    private var meshIdx: ShortArray? = null
    private var meshIdxG = -1
    private fun meshIndices(g: Int): ShortArray = meshIdx?.takeIf { meshIdxG == g } ?: MeshMap.grid(g).also { meshIdx = it; meshIdxG = g }

    /**
     * A mesh needs a bitmap: the part of the layer is drawn on the GPU on its own first and read
     * back (Bend / Jiggle only), then drawn through the mesh in the frame.
     */
    override fun drawMesh(c: Canvas, layer: Layer, x0: Int, y0: Int, x1: Int, y1: Int, g: Int, verts: FloatArray, torn: TornMesh?) {
        val texs = torn?.from ?: meshPlaces(x0, y0, x1, y1, g)
        val idx = (torn?.idx ?: meshIndices(g)).let { if (GpuFast.cells) MeshCells.shown(texs, it, layer) else it }
        if (idx.isEmpty()) return
        // (all of it lies between its corners: the effects after it need not look elsewhere)
        if (GpuFast.cells && GpuFast.areas && c === result?.canvas) drewIn = MeshCells.bounds(verts, idx)
        if (GpuFast.cells && GpuFast.mesh) layer.plain?.let { MeshCells.draw(c, it, verts, texs, idx); MeshMap.inFrame.incrementAndGet(); return }
        val sheets = if (GpuFast.sheets) MeshMap.sheets(verts, idx, MeshMap.SHEETS) else null
        if (sheets != null) {
            val parts = List(sheets.max() + 1) { k -> MeshMap.part(idx, sheets, k).let { if (GpuFast.cells) MeshCells.part(verts, texs, it) else MeshCells.Part(verts, texs, it) } }
            MeshMap.warp(this, layer, parts.size) { mc, i, p -> parts[i].let { mc.drawVertices(Canvas.VertexMode.TRIANGLES, it.verts.size, it.verts, 0, it.texs, 0, null, 0, it.idx, 0, it.idx.size, p) } }?.let {
                it.draw(c, 0f, 0f, null)
                MeshMap.inFrame.incrementAndGet()
                return
            }
        }
        if (GpuFast.mesh) MeshMap.apart.incrementAndGet()
        // the layer drawn into a picture that stays on the GPU (no read back, not under the GPU
        // lock), the mesh drawn from it: the read back below cost Bones ~30 ms a frame
        if (meshOnGpu) {
            val nl = layer as? NodeLayer
            val kept = nl?.let { runCatching { GpuFx.keep(it.node, it.w, it.h) }.getOrNull() }
            if (kept != null) {
                val (buffer, hw) = kept
                nodes.hold(hw, buffer)
                // the layer is recorded again from the picture (its effects are not drawn twice)
                refill(layer, hw, 0, 0)
                meshFrom(c, hw, verts, texs, idx)
                return
            }
        }
        // the whole layer read back (it is recorded again from it, see [refill]), then cut to the crop
        val cw = x1 - x0; val ch = y1 - y0
        val full = GpuFx.render(w, h) { gc -> layer.draw(gc, 0f, 0f, null) }
            ?: throw IllegalStateException("GPU: could not draw the layer for the mesh")
        if (torn != null) {
            refill(layer, full, 0, 0)
            meshFrom(c, full, verts, texs, idx)
            return
        }
        val crop = Bitmap.createBitmap(full, x0, y0, cw, ch)
        refill(layer, full, 0, 0)
        paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
        // the bitmap stays untouched until the frame is drawn (the GPU reads it then)
        c.drawBitmapMesh(crop, g, g, verts, 0, null, 0, paint)
    }
}

/** The AGSL shaders and blurs of [GpuEffects]. Shader sources are compiled once per use (cheap). */
object GpuShaders {
    /** RenderEffect takes a "radius"; Skia turns it into sigma = 0.57735 · radius + 0.5. */
    fun blurRadius(sigma: Float) = if (sigma <= 0f) 0f else ((sigma - 0.5f) / 0.57735f).coerceAtLeast(0.01f)

    fun blur(rx: Float, ry: Float): RenderEffect =
        RenderEffect.createBlurEffect(rx.coerceAtLeast(0.01f), ry.coerceAtLeast(0.01f), EdgeClamp.blurTile)

    /** Blocks of [block] pixels (0 = none, averaged 4 × 4 samples each) and [levels] per channel (0 = all). */
    private const val BLOCKS = """
uniform shader content;
uniform float2 size;
uniform float2 cell;
uniform float levels;
half4 px(float2 p) {
    if (cell.x <= 0.0) return content.eval(p);
    float2 b = floor(p / cell) * cell;
    half4 acc = half4(0.0);
    for (int j = 0; j < 4; j++) {
        for (int i = 0; i < 4; i++) {
            float2 q = b + (float2(float(i), float(j)) + 0.5) * cell * 0.25;
            acc += content.eval(clamp(q, float2(0.5), size - 0.5));
        }
    }
    return acc / 16.0;
}
half4 main(float2 p) {
    half4 c = px(p);
    if (levels < 2.0 || c.a <= 0.0) return c;
    half3 s = c.rgb / c.a;
    s = floor(s * half(levels - 1.0) + 0.5) / half(levels - 1.0);
    return half4(clamp(s, 0.0, 1.0) * c.a, c.a);
}"""

    fun blocks(w: Int, h: Int, block: Float, levels: Int, high: Float = block): RuntimeShader {
        val sw = max(1, (w / block).roundToInt()); val sh = max(1, (h / high).roundToInt())
        return EdgeClamp.shader(BLOCKS).apply {
            setFloatUniform("size", w.toFloat(), h.toFloat())
            if (block > 0f) setFloatUniform("cell", w / sw.toFloat(), h / sh.toFloat()) else setFloatUniform("cell", 0f, 0f)
            setFloatUniform("levels", levels.toFloat())
        }
    }

    /** Gradient map / vaporwave: the color at the pixel's luminance, mixed in by [amount]; every [period]-th row darkened. */
    private const val LUT = """
uniform shader content;
uniform shader lut;
uniform float amount;
uniform float period;
uniform float dark;
half4 main(float2 p) {
    half4 c = content.eval(p);
    if (c.a <= 0.0) return half4(0.0);
    half3 s = c.rgb / c.a;
    float l = dot(float3(s), float3(0.299, 0.587, 0.114));
    half3 m = lut.eval(float2(floor(l * 255.0 + 0.5) + 0.5, 0.5)).rgb;
    half3 o = mix(s, m, half(amount));
    if (period > 0.0 && mod(floor(p.y), period) < 0.5) o *= half(dark);
    return half4(clamp(o, 0.0, 1.0) * c.a, c.a);
}"""

    fun lut(colors: IntArray, amount: Float, period: Int, dark: Float): RuntimeShader = lutPart(colors, amount, period, dark).let { EdgeClamp.shader(it.src).apply(it.set) }

    fun lutPart(colors: IntArray, amount: Float, period: Int, dark: Float): GpuFuse.Part {
        val bmp = Bitmap.createBitmap(IntArray(256) { colors[it] or (0xFF shl 24) }, 256, 1, Bitmap.Config.ARGB_8888)
        val lutShader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_NEAREST }
        return GpuFuse.Part(LUT) {
            setInputShader("lut", lutShader)
            setFloatUniform("amount", amount)
            setFloatUniform("period", period.toFloat())
            setFloatUniform("dark", dark)
        }
    }

    /** Curves: each channel looked up in its own row of a 256 × 1 table (red, green, blue in the table's channels). */
    private const val CURVES = """
uniform shader content;
uniform shader lut;
half4 main(float2 p) {
    half4 c = content.eval(p);
    if (c.a <= 0.0) return half4(0.0);
    half3 s = clamp(c.rgb / c.a, 0.0, 1.0);
    half r = lut.eval(float2(floor(float(s.r) * 255.0 + 0.5) + 0.5, 0.5)).r;
    half g = lut.eval(float2(floor(float(s.g) * 255.0 + 0.5) + 0.5, 0.5)).g;
    half b = lut.eval(float2(floor(float(s.b) * 255.0 + 0.5) + 0.5, 0.5)).b;
    return half4(half3(r, g, b) * c.a, c.a);
}"""

    fun curves(tables: Array<IntArray>): RuntimeShader = curvesPart(tables).let { EdgeClamp.shader(it.src).apply(it.set) }

    fun curvesPart(tables: Array<IntArray>): GpuFuse.Part {
        val px = IntArray(256) { (0xFF shl 24) or (tables[0][it].coerceIn(0, 255) shl 16) or (tables[1][it].coerceIn(0, 255) shl 8) or tables[2][it].coerceIn(0, 255) }
        val bmp = Bitmap.createBitmap(px, 256, 1, Bitmap.Config.ARGB_8888)
        val lutShader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_NEAREST }
        return GpuFuse.Part(CURVES) { setInputShader("lut", lutShader) }
    }

    /** Distortions (see [Warp.source]): fisheye / bulge, twirl, ripple within a radius. */
    private val WARP = """
uniform shader content;
uniform float kind;
uniform float2 center;
uniform float radius;
uniform float3 k;
uniform float2 form;
""" + SHAPE_LEN_AGSL + """
half4 main(float2 p) {
    float2 d = p - center;
    if (form.x > 4.5) d.x = 0.0; else if (form.x > 3.5) d.y = 0.0;
    float r = form.x > 0.5 && form.x < 3.5 ? shapeLen(d.x, d.y, form.x) : length(d);
    if (r >= radius || r < 0.0001) return content.eval(p);
    float nr = r / radius;
    float2 s;
    if (kind < 0.5) {
        s = center + d * (radius * pow(nr, k.x) / r);
        if (form.x > 4.5) s.x = p.x; else if (form.x > 3.5) s.y = p.y;
    } else if (kind < 1.5) {
        float f = 1.0 - nr;
        float th = radians(k.x) * f * f;
        float cs = cos(th); float sn = sin(th);
        s = center + float2(d.x * cs - d.y * sn, d.x * sn + d.y * cs);
    } else {
        float off = k.x * sin(6.2831853 * (r / k.y - k.z)) * (1.0 - nr * (1.0 - form.y));
        s = p + d / r * off;
    }
    return content.eval(s);
}"""

    fun warp(kind: Int, cx: Float, cy: Float, radius: Float, a: Float, b: Float, c: Float, form: Int = 0, even: Float = 0f) = EdgeClamp.shader(WARP).apply {
        setFloatUniform("form", form.toFloat(), even)
        setFloatUniform("kind", kind.toFloat())
        setFloatUniform("center", cx, cy)
        setFloatUniform("radius", radius)
        setFloatUniform("k", a, b, c)
    }

    /** Fuzz: every pixel from a random place up to a radius away (strands: lined up in small cells). */
    private const val SCATTER = """
uniform shader content;
uniform float radius;
uniform float seed;
uniform float strands;
float h(float2 q, float s) { return fract(sin(dot(q, float2(12.9898, 78.233)) + s * 0.731) * 43758.5453); }
half4 main(float2 p) {
    float2 q = floor(p);
    float ang; float len;
    if (strands > 0.5) {
        ang = 6.2831853 * h(floor(q / 6.0), seed) + 0.6 * (h(q, seed + 3.0) - 0.5);
        len = radius * h(q, seed + 1.0);
    } else {
        ang = 6.2831853 * h(q, seed);
        len = radius * sqrt(h(q, seed + 1.0));
    }
    return content.eval(p + float2(cos(ang), sin(ang)) * len);
}"""

    fun scatter(radius: Float, seed: Int, strands: Boolean) = EdgeClamp.shader(SCATTER).apply {
        setFloatUniform("radius", radius)
        setFloatUniform("seed", (seed % 10007).toFloat())
        setFloatUniform("strands", if (strands) 1f else 0f)
    }

    /** Red from one side, blue from the other (premultiplied channels, the most alpha of the three). */
    private const val RGB_SPLIT = """
uniform shader content;
uniform float2 size;
uniform float2 d;
half4 at(float2 p) {
    if (p.x < 0.0 || p.y < 0.0 || p.x >= size.x || p.y >= size.y) return half4(0.0);
    return content.eval(p);
}
half4 main(float2 p) {
    half4 r = at(p - d);
    half4 g = content.eval(p);
    half4 b = at(p + d);
    return half4(r.r, g.g, b.b, max(r.a, max(g.a, b.a)));
}"""

    fun rgbSplit(w: Int, h: Int, dx: Float, dy: Float) = EdgeClamp.shader(RGB_SPLIT).apply {
        setFloatUniform("size", w.toFloat(), h.toFloat())
        setFloatUniform("d", dx, dy)
    }

    /** Deep fry: a color matrix, noise per pixel (changes [step] times per loop), then few levels. */
    private const val DEEP_FRY = """
uniform shader content;
uniform float4x4 cm;
uniform float4 co;
uniform float crunch;
uniform float levels;
uniform float turn;
float hash(float2 p) { return fract(sin(dot(p, float2(12.9898, 78.233)) + turn * 37.719) * 43758.5453); }
half4 main(float2 p) {
    half4 c = content.eval(p);
    if (c.a <= 0.0) return half4(0.0);
    float4 s = float4(float3(c.rgb / c.a), float(c.a));
    float4 f = clamp(cm * s + co, 0.0, 1.0);
    float nz = (hash(floor(p)) - 0.5) * crunch / 255.0;
    float3 q = clamp(f.rgb + nz, 0.0, 1.0);
    q = clamp(floor(q * (levels - 1.0) + 0.5) / (levels - 1.0), 0.0, 1.0);
    return half4(half3(q) * half(f.a), half(f.a));
}"""

    fun deepFry(cm: android.graphics.ColorMatrix, crunch: Float, levels: Int, step: Int): RuntimeShader {
        val a = cm.array
        // Android: rows of (r, g, b, a, offset 0..255); AGSL matrices are column-major
        val m = FloatArray(16) { i -> val col = i / 4; val row = i % 4; a[row * 5 + col] }
        return EdgeClamp.shader(DEEP_FRY).apply {
            setFloatUniform("cm", m)
            setFloatUniform("co", a[4] / 255f, a[9] / 255f, a[14] / 255f, a[19] / 255f)
            setFloatUniform("crunch", crunch)
            setFloatUniform("levels", levels.toFloat())
            setFloatUniform("turn", step.toFloat())
        }
    }

    /** Wave: where each pixel came from (the inverse of the CPU's mesh: exact along one axis). */
    private const val WAVE = """
uniform shader content;
uniform float2 size;
uniform float amp;
uniform float len;
uniform float2 ph;
uniform float dir;
uniform float shape;
uniform float3 hold;
float crest(float a) {
    if (shape < 0.5) return sin(a);
    if (shape < 1.5) return asin(clamp(sin(a), -1.0, 1.0)) * 0.63661977;
    return 1.0 - 2.0 * abs(sin(a * 0.5));
}
float2 disp(float2 p) {
    float dx = (dir < 0.5 || dir > 1.5) ? amp * crest(6.2831853 * p.y / len + ph.x) : 0.0;
    float dy = (dir > 0.5) ? amp * crest(6.2831853 * p.x / len + ph.y + 1.1) : 0.0;
    return float2(dx, dy) * clamp(dot(p, hold.xy) + hold.z, 0.0, 1.0);
}
half4 main(float2 q) {
    float2 p = q - disp(q);
    p = q - disp(p);
    p = q - disp(p);
    if (p.x < 0.0 || p.y < 0.0 || p.x >= size.x || p.y >= size.y) return half4(0.0);
    return content.eval(p);
}"""

    fun wave(w: Int, h: Int, amp: Float, len: Float, down: Float, across: Float, dir: Int, shape: Int, hold: FloatArray) = EdgeClamp.shader(WAVE).apply {
        setFloatUniform("shape", shape.toFloat())
        setFloatUniform("hold", hold[0], hold[1], hold[2])
        setFloatUniform("size", w.toFloat(), h.toFloat())
        setFloatUniform("amp", amp)
        setFloatUniform("len", len)
        setFloatUniform("ph", down, across)
        setFloatUniform("dir", dir.toFloat())
    }
}
