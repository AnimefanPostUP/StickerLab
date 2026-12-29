package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.Shader

/**
 * A Node effect's plan dispatched to the GPU as a whole (docs/node-effects.md §3.4): every stage is
 * a node of the frame's display list (a field stage: its atlas with one fused shader on it; a blur
 * stage: the GPU's blur), so the frame draws the whole graph in one go, nothing read back. A
 * stage whose shader the driver refuses runs on the CPU instead (logged by [GpuPorts.make]).
 * Android only (the desktop build has a stand-in that says no).
 */
object NodeGpu {
    /** Widest / tallest atlas (every GPU since GLES 3 takes 8192). */
    const val MAX_ATLAS = 8192
    /** The biggest atlas side used: [MAX_ATLAS], less only to try what happens past it (Settings → Debug). */
    @Volatile var maxAtlas = MAX_ATLAS

    private val shaders = java.util.WeakHashMap<StageCode, NodeShader>()
    /** Those with their images as textures ([split]). */
    private val splitShaders = java.util.WeakHashMap<StageCode, NodeShader>()

    /** Those with some images as textures: by which ([kept]). */
    private val ownShaders = java.util.WeakHashMap<StageCode, HashMap<Set<Int>, NodeShader>>()

    private val empty: Bitmap by lazy { Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888) }

    private val pixelShaders = java.util.WeakHashMap<StageCode, NodeShader>()

    /** A graph with more to work out than this keeps a shader of its own: those of several in one grow, and are compiled anew with every edit. */
    private const val PIXEL_OPS = 160

    /** [plan]'s result when it is one field that reads nothing but the element's own pixel (color and math nodes); null = it is more than that. */
    fun pixelCode(plan: NodePlan): StageCode? {
        if (plan.repeat >= 0 || plan.outImg >= 0 || plan.sliced != null || plan.grabs.isNotEmpty() || plan.run(false).isNotEmpty()) return null
        val code = plan.code(plan.out); val ir = plan.ir
        return code.takeIf {
            it.list.size <= PIXEL_OPS && it.images.all { i -> ir.images[i] == ImgSrc.Layer } &&
                it.list.all { id -> ir.ops[id] != Op.SAMPLE || (ir.ops[ir.args[id][0]] == Op.X && ir.ops[ir.args[id][1]] == Op.Y) }
        }
    }

    /** Node effect [m] may go into one shader with the effects beside it ([GpuFuse]). */
    fun pixelOnly(m: com.subspace.stickerlab.data.Effect): Boolean = NodeViews.current.get() == null && NodeRanges.current.get() == null && !NodeCopies.marked(m) &&
        pixelCode(NodePlans.of(m.graph ?: com.subspace.stickerlab.data.NodeDefaults.graph, m)) != null

    private fun part(plan: NodePlan, env: NodeEnv, vals: FloatArray): GpuFuse.Part? {
        val code = pixelCode(plan) ?: return null
        val ns = synchronized(pixelShaders) { pixelShaders.getOrPut(code) { NodeAgsl.pixel(plan, code) } }
        val u = FloatArray(ns.vec4s * 4)
        for (k in ns.uniforms.indices) u[k] = vals[ns.uniforms[k]]
        return GpuFuse.Part(ns.src) { setFloatUniform("U", u) }
    }

    /** Draws [plan] into [c]; false = not on the GPU here (draw it on the CPU). */
    fun run(fx: Effects, plan: NodePlan, env: NodeEnv, vals: FloatArray, c: Canvas): Boolean {
        val g = fx as? GpuEffects ?: return false
        if (g.collecting) { g.gives(part(plan, env, vals)); return true }
        // the layers of a Repeat node's earlier passes, but not once this thread drew on the GPU on its
        // own (an effect read back): that leaves the recorded layers empty ([GpuFx.drawn])
        val drawn = GpuFx.drawn.get()!![0]
        val tex = env.gpuTex?.takeIf { env.gpuTexAt == drawn } ?: arrayOfNulls<Layer>(plan.ir.images.size).also { env.gpuTex = it }
        env.gpuTexAt = drawn
        plan.ir.images.forEachIndexed { i, s -> if (s == ImgSrc.Layer) tex[i] = env.ctx.layer }
        for (st in plan.run(env.copies.isNotEmpty(), env.sliced != null)) if (tex[st.out] == null || !NodePlans.reusePasses || plan.perPass[(plan.ir.images[st.out] as ImgSrc.Stage).n]) when (st) {
            is NodeStage.Field -> tex[st.out] = field(g, plan, plan.code(st.v), env, vals, tex)
            is NodeStage.Blur -> {
                var l = layerOf(g, plan, st.src, env, tex)
                val rx = vals[st.rx]; val ry = vals[st.ry]
                if (rx >= 0.5f) l = g.blurred(l, rx, true, false)
                if (ry >= 0.5f) l = g.blurred(l, ry, false, true)
                tex[st.out] = l
            }
            is NodeStage.Shader -> tex[st.out] = shader(g, plan, st, env, vals, tex)
            is NodeStage.Stack -> {
                val l = if (env.bare) g.nodeSurface(g.w, g.h).finish() else layerOf(g, plan, st.src, env, tex)
                val mods = env.stack(st, vals)
                val done = if (mods.isEmpty()) l else g.applyNested(mods, env.at(st, vals).withLayer(l)) ?: l
                tex[st.out] = env.placed(st, vals)?.let { at ->
                    val s = g.nodeSurface(g.w, g.h)
                    s.canvas.save(); s.canvas.concat(at); done.draw(s.canvas, 0f, 0f, null); s.canvas.restore()
                    s.finish()
                } ?: done
            }
        }
        val res = if (plan.outImg >= 0 && env.sliced == null) layerOf(g, plan, plan.outImg, env, tex) else field(g, plan, plan.code(env.sliced ?: plan.out), env, vals, tex)
        res.draw(c, 0f, 0f, null)
        if (GpuFx.drawn.get()!![0] != drawn) env.gpuTex = null
        for ((node, i) in env.copies) env.copied(node, layerOf(g, plan, i, env, tex))
        return true
    }

    /** Image [i] as a layer in layer pixels (a picture laid over the element's box). */
    private fun layerOf(g: GpuEffects, plan: NodePlan, i: Int, env: NodeEnv, tex: Array<Layer?>): Layer {
        tex[i]?.let { return it }
        val s = g.nodeSurface(g.w, g.h)
        val src = plan.ir.images[i]
        if (src is ImgSrc.Picture) env.picture(src.element)?.let { s.canvas.drawBitmap(it, null, env.bounds, Paint(Paint.FILTER_BITMAP_FLAG)) }
        if (src is ImgSrc.Grab) env.drawGrab(s.canvas, src)
        if (src is ImgSrc.Buffer) env.drawBuffer(s.canvas, src.name)
        if (src is ImgSrc.Depth) DepthPicture.draw(env.ctx, s.canvas, src.of)
        return s.finish().also { if (src is ImgSrc.Picture || src is ImgSrc.Grab || src is ImgSrc.Buffer || src is ImgSrc.Depth) tex[i] = it }
    }

    /** The images of [plan] made so far, each after those it draws: what comes from outside, then the stages as they ran. */
    private fun made(plan: NodePlan, tex: Array<Layer?>): List<Layer> =
        tex.indices.filter { plan.ir.images[it] !is ImgSrc.Stage }.mapNotNull { tex[it] } + plan.run(true).mapNotNull { tex[it.out] }

    private fun shader(plan: NodePlan, code: StageCode) = synchronized(shaders) { shaders.getOrPut(code) { NodeAgsl.build(plan, code) } }

    /** What every version of a field's shader reads, but where its layer images are. */
    private fun set(rs: android.graphics.RuntimeShader, plan: NodePlan, ns: NodeShader, env: NodeEnv, vals: FloatArray, w: Int, h: Int) {
        rs.setFloatUniform("wh", w.toFloat(), h.toFloat())
        rs.setFloatUniform("edge", if (env.edge) 1f else 0f)
        val u = FloatArray(ns.vec4s * 4)
        for (k in ns.uniforms.indices) u[k] = vals[ns.uniforms[k]]
        rs.setFloatUniform("U", u)
        for (j in ns.pictures.indices) {
            val bmp = (plan.ir.images[ns.pictures[j]] as? ImgSrc.Picture)?.let { env.picture(it.element) }
            rs.setInputShader("pic$j", BitmapShader(bmp ?: empty, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
            rs.setFloatUniform("picSz$j", bmp?.width?.toFloat() ?: 0f, bmp?.height?.toFloat() ?: 0f)
        }
    }

    /**
     * A field whose layer images do not fit one atlas: each drawn into a texture of its own first.
     * That empties the nodes they draw, so every image made so far (the element's layer and the
     * earlier stages) becomes such a picture. Null = not possible here.
     */
    private fun split(g: GpuEffects, plan: NodePlan, code: StageCode, env: NodeEnv, vals: FloatArray, tex: Array<Layer?>): Layer? {
        val ns = synchronized(splitShaders) { splitShaders.getOrPut(code) { NodeAgsl.build(plan, code, split = true) } }
        val cells = ns.cells.map { layerOf(g, plan, it, env, tex) }
        val hw = g.pictures(made(plan, tex) + cells) ?: return null
        val rs = GpuPorts.make("nodes split", ns.src) {
            set(this, plan, ns, env, vals, g.w, g.h)
            cells.forEachIndexed { k, l ->
                setFloatUniform("cell$k", 0f, 0f, g.w.toFloat(), g.h.toFloat())
                if (k > 0) setInputShader("img$k", BitmapShader(hw.getValue(l), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
            }
        } ?: return null
        val s = g.nodeSurface(g.w, g.h)
        s.canvas.drawBitmap(hw.getValue(cells[0]), 0f, 0f, null)
        val l = s.finish() as NodeLayer
        l.node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(rs, "atlas"))
        return l
    }

    /** [l] as the picture on the GPU it is, when it is one of the layer's size; else null. */
    private fun kept(l: Layer, w: Int, h: Int): Bitmap? = (l as? BitmapLayer)?.bitmap?.takeIf { it.config == Bitmap.Config.HARDWARE && it.width == w && it.height == h }

    /** A field whose images [own] (numbers of its cells) are read where they are; null = not here. */
    private fun mixed(g: GpuEffects, plan: NodePlan, code: StageCode, own: Set<Int>, env: NodeEnv, vals: FloatArray, tex: Array<Layer?>): Layer? {
        val ns = synchronized(ownShaders) { ownShaders.getOrPut(code) { HashMap() }.getOrPut(own) { NodeAgsl.build(plan, code, own = own) } }
        val w = g.w; val h = g.h
        val rest = ns.cells.indices.filter { it !in own }
        val cols = maxOf(1, minOf(rest.size, maxAtlas / w.coerceAtLeast(1)))
        val rows = (rest.size + cols - 1) / cols
        if (rows * h > maxAtlas) return null
        val rs = GpuPorts.make("nodes own", ns.src) {
            set(this, plan, ns, env, vals, w, h)
            for (k in ns.cells.indices) {
                val at = rest.indexOf(k)
                setFloatUniform("cell$k", if (at < 0) 0f else (at % cols * w).toFloat(), if (at < 0) 0f else (at / cols * h).toFloat(), w.toFloat(), h.toFloat())
                if (at < 0) setInputShader("img$k", BitmapShader(kept(layerOf(g, plan, ns.cells[k], env, tex), w, h)!!, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
            }
        } ?: return null
        val s = g.nodeSurface(cols * w, rows * h)
        rest.forEachIndexed { at, k ->
            val ox = (at % cols * w).toFloat(); val oy = (at / cols * h).toFloat()
            s.canvas.save()
            s.canvas.clipRect(ox, oy, ox + w, oy + h)
            layerOf(g, plan, ns.cells[k], env, tex).draw(s.canvas, ox, oy, null)
            s.canvas.restore()
        }
        val l = s.finish() as NodeLayer
        l.node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(rs, "atlas"))
        return l
    }

    private fun field(g: GpuEffects, plan: NodePlan, code: StageCode, env: NodeEnv, vals: FloatArray, tex: Array<Layer?>): Layer {
        val all = shader(plan, code)
        val w = g.w; val h = g.h
        // images that are pictures on the GPU already (kept layers) are read where they are; the
        // others side by side in the atlas, which needs at least one
        val own = if (!GpuFast.still || all.cells.size < 2) emptySet() else all.cells.indices.filterTo(LinkedHashSet()) { kept(layerOf(g, plan, all.cells[it], env, tex), w, h) != null }
            .also { if (it.size == all.cells.size) it.remove(0) }
        if (own.isNotEmpty()) mixed(g, plan, code, own, env, vals, tex)?.let { return it }
        val ns = all
        val n = ns.cells.size
        val cols = maxOf(1, minOf(n, maxAtlas / w.coerceAtLeast(1)))
        val rows = maxOf(1, (n + cols - 1) / cols)
        if (rows * h > maxAtlas) return (if (GpuFast.textures) split(g, plan, code, env, vals, tex) else null) ?: onCpu(g, plan, code, env, vals, tex)
        val rs = GpuPorts.make("nodes", ns.src) {
            set(this, plan, ns, env, vals, w, h)
            for (k in 0 until n) setFloatUniform("cell$k", (k % cols * w).toFloat(), (k / cols * h).toFloat(), w.toFloat(), h.toFloat())
        } ?: return onCpu(g, plan, code, env, vals, tex)
        val s = g.nodeSurface(if (n <= 1) w else cols * w, if (n <= 1) h else rows * h)
        // a field that reads no image (a texture node as a map, blurred, baked…): Android leaves out a node
        // that draws nothing, and its shader with it, so it draws something for the shader to be on
        if (n == 0) s.canvas.drawColor(android.graphics.Color.BLACK)
        for (k in 0 until n) {
            val l = layerOf(g, plan, ns.cells[k], env, tex)
            val ox = (k % cols * w).toFloat(); val oy = (k / cols * h).toFloat()
            s.canvas.save()
            s.canvas.clipRect(ox, oy, ox + w, oy + h)
            l.draw(s.canvas, ox, oy, null)
            s.canvas.restore()
        }
        val l = s.finish() as NodeLayer
        l.node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(rs, "atlas"))
        return l
    }

    /**
     * A Shader node's stage: its pictures side by side in one atlas (as a field stage's), the node's
     * AGSL ([ShaderNode.translated]) on it. A shader this phone refuses, or one that does not translate, passes its first picture on.
     */
    private fun shader(g: GpuEffects, plan: NodePlan, st: NodeStage.Shader, env: NodeEnv, vals: FloatArray, tex: Array<Layer?>): Layer {
        val first = layerOf(g, plan, st.srcs[0], env, tex)
        val tr = ShaderNode.translated(st.def)
        if (tr.error != null) return first
        val w = g.w; val h = g.h
        val bound = (0..3).filter { st.srcs[it] >= 0 }
        val n = bound.size
        val cols = maxOf(1, minOf(n, maxAtlas / w.coerceAtLeast(1)))
        val rows = maxOf(1, (n + cols - 1) / cols)
        if (rows * h > maxAtlas) return first
        val rs = GpuPorts.make("shader node", tr.agsl) {
            setFloatUniform("iResolution", w.toFloat(), h.toFloat(), 1f)
            setFloatUniform("iMouse", 0f, 0f, 0f, 0f)
            setFloatUniform("iDate", 2025f, 5f, 15f, 43200f)
            for (k in 0..3) {
                val i = bound.indexOf(k)
                if (i < 0) setFloatUniform("sh_c$k", 0f, 0f, 0f, 0f)
                else setFloatUniform("sh_c$k", (i % cols * w).toFloat(), (i / cols * h).toFloat(), w.toFloat(), h.toFloat())
            }
            ShaderNode.apply(this, st.unis, vals)
        } ?: return first
        val s = g.nodeSurface(if (n <= 1) w else cols * w, if (n <= 1) h else rows * h)
        bound.forEachIndexed { i, k ->
            val l = layerOf(g, plan, st.srcs[k], env, tex)
            val ox = (i % cols * w).toFloat(); val oy = (i / cols * h).toFloat()
            s.canvas.save()
            s.canvas.clipRect(ox, oy, ox + w, oy + h)
            l.draw(s.canvas, ox, oy, null)
            s.canvas.restore()
        }
        val l = s.finish() as NodeLayer
        l.node.setRenderEffect(RenderEffect.createRuntimeShaderEffect(rs, "sh_atlas"))
        return l
    }

    /** A stage the GPU cannot run: its images read back, run on the CPU, drawn into the frame as a picture. */
    private fun onCpu(g: GpuEffects, plan: NodePlan, code: StageCode, env: NodeEnv, vals: FloatArray, tex: Array<Layer?>): Layer {
        val t = arrayOfNulls<NodeCpu.Tex>(plan.ir.images.size)
        // reading one back empties those it draws (the element, an earlier blur), which this stage or a later one still needs
        for (i in code.images) if (plan.ir.images[i] !is ImgSrc.Picture) layerOf(g, plan, i, env, tex)
        g.detach(made(plan, tex))
        for (i in code.images) {
            val src = plan.ir.images[i]
            t[i] = if (src is ImgSrc.Picture) env.picture(src.element)?.let { NodeCpu.pictureTex(it) }
            else NodeCpu.Tex(g.readPixels(layerOf(g, plan, i, env, tex)), g.w, g.h, true)
        }
        val px = NodeCpu.field(plan.ir, code, vals, t, g.w, g.h, env.edge)
        val s = g.nodeSurface(g.w, g.h)
        s.canvas.drawBitmap(Bitmap.createBitmap(px, g.w, g.h, Bitmap.Config.ARGB_8888), 0f, 0f, null)
        return s.finish()
    }
}
