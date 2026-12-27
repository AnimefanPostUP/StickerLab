package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.tan

/**
 * A Node effect on the CPU (docs/node-effects.md §3.5), the reference the GPU follows: field stages
 * run as a small VM over tiles of [TILE] pixels (one FloatArray per live value, reused once a value
 * is no longer read), blur stages with the renderer's own blur.
 */
object NodeCpu {
    const val TILE = 1024

    /** A texture: straight ARGB pixels of [w] × [h]; [layerLike] = in layer pixels (the edge setting applies). */
    class Tex(val px: IntArray, val w: Int, val h: Int, val layerLike: Boolean)

    /** Where each instruction of a stage writes ([reg] per list entry; multi-result ones: [tuple] regs). */
    private class Alloc(val reg: IntArray, val tuple: HashMap<Int, IntArray>, val count: Int)

    private val allocs = java.util.WeakHashMap<StageCode, Alloc>()

    private fun alloc(ir: Ir, code: StageCode): Alloc = synchronized(allocs) { allocs.getOrPut(code) { makeAlloc(ir, code) } }

    private fun makeAlloc(ir: Ir, code: StageCode): Alloc {
        val list = code.list
        val pos = HashMap<Int, Int>(list.size * 2).apply { list.forEachIndexed { i, id -> put(id, i) } }
        val last = IntArray(list.size) { -1 }
        for ((i, id) in list.withIndex()) for (a in ir.args[id]) pos[a]?.let { last[it] = maxOf(last[it], i) }
        for (v in code.all) for (k in 0 until 4) pos[v[k]]?.let { last[it] = Int.MAX_VALUE }
        // a projection keeps its operation's registers
        for (i in list.indices.reversed()) {
            val id = list[i]
            if (ir.ops[id] == Op.PROJ) pos[ir.args[id][0]]?.let { last[it] = maxOf(last[it], last[i]) }
        }
        val reg = IntArray(list.size) { -1 }
        val tuple = HashMap<Int, IntArray>()
        val free = ArrayDeque<Int>()
        var count = 0
        fun take() = free.removeFirstOrNull() ?: count++
        val dying = HashMap<Int, ArrayList<Int>>()
        for ((i, id) in list.withIndex()) {
            val o = ir.ops[id]
            when {
                o == Op.PROJ -> reg[i] = tuple[ir.args[id][0]]?.get(ir.aux[id]) ?: take()
                o.outs > 1 -> tuple[id] = IntArray(4) { take() }
                else -> reg[i] = take()
            }
            if (last[i] != Int.MAX_VALUE && last[i] >= 0) dying.getOrPut(last[i]) { ArrayList() } += i
            // values read for the last time here go back (their registers are reused from the next one)
            dying.remove(i)?.forEach { j ->
                val jd = list[j]
                when {
                    ir.ops[jd] == Op.PROJ -> {}
                    ir.ops[jd].outs > 1 -> tuple[jd]?.forEach { free += it }
                    else -> free += reg[j]
                }
            }
        }
        return Alloc(reg, tuple, count)
    }

    /**
     * Field stage [code] over [w] × [h] pixels: straight ARGB. [vals] = the per-frame values,
     * [tex] = the images by index (null = transparent), [edge] = layer images clamp at their edge.
     */
    fun field(ir: Ir, code: StageCode, vals: FloatArray, tex: Array<Tex?>, w: Int, h: Int, edge: Boolean): IntArray =
        fields(ir, code, vals, tex, w, h, edge)[0]

    /** Pixels a thread gets at least: smaller pictures (the node cards' stills) are not worth handing out. */
    private const val MIN_PART = 8 * TILE

    /** Big pictures on several cores ([fields]). Debug switch (tests compare both). */
    @Volatile var parallel = true
    /** The element read at the pixel's own place is copied, not sampled. Debug switch for A/B runs. */
    @Volatile var texels = true

    /** [field] for every field of [code] ([StageCode.all]), the picture shared out over the cores. */
    fun fields(ir: Ir, code: StageCode, vals: FloatArray, tex: Array<Tex?>, w: Int, h: Int, edge: Boolean): List<IntArray> {
        val al = alloc(ir, code)
        val res = code.all.map { IntArray(w * h) }
        val total = w * h
        val parts = minOf(total / MIN_PART, Runtime.getRuntime().availableProcessors())
        if (parts < 2 || !parallel) part(ir, code, al, vals, tex, w, edge, res, 0, total)
        else {
            // whole tiles each; the shared pool: frames drawn at the same time do not add threads
            val tiles = (total + TILE - 1) / TILE
            java.util.stream.IntStream.range(0, parts).parallel().forEach { k ->
                part(ir, code, al, vals, tex, w, edge, res, tiles * k / parts * TILE, minOf(tiles * (k + 1) / parts * TILE, total))
            }
        }
        return res
    }

    /** Takes a field's values as they are: field [j]'s x, y, z, w for [n] pixels from pixel [start] on. */
    fun interface Sink { fun take(j: Int, o: Array<FloatArray>, start: Int, n: Int) }

    /** The values (not colors) of [fields], a field of [plan] each, over the picture ([NodeRanges]). */
    fun scan(fx: Effects, plan: NodePlan, env: NodeEnv, vals: FloatArray, fields: List<V>, sink: Sink) {
        val tex = arrayOfNulls<Tex>(plan.ir.images.size)
        stages(fx, plan, env, vals, tex, plan.stagesFor(fields, emptyList()))
        val code = plan.code(fields)
        part(plan.ir, code, alloc(plan.ir, code), vals, tex, fx.w, env.edge, emptyList(), 0, fx.w * fx.h, sink)
    }

    /**
     * The value [v] of [plan] at [n] × [n] points, [vals] being those of a picture [n] px wide, with [pic]
     * standing in for every image (nothing is drawn): what it can come to ([DepthSlices]).
     */
    fun probe(plan: NodePlan, v: Int, vals: FloatArray, n: Int, pic: Tex): FloatArray {
        val res = FloatArray(n * n)
        val code = plan.code(V.all(v))
        part(plan.ir, code, alloc(plan.ir, code), vals, Array(plan.ir.images.size) { pic }, n, false, emptyList(), 0, n * n) { _, o, start, c -> o[0].copyInto(res, start, 0, c) }
        return res
    }

    /** The pixels [from] until [until] of [fields], on this thread; [sink]: takes the values, no colors are made. */
    private fun part(ir: Ir, code: StageCode, al: Alloc, vals: FloatArray, tex: Array<Tex?>, w: Int, edge: Boolean, res: List<IntArray>, from: Int, until: Int, sink: Sink? = null) {
        val regs = Array(al.count) { FloatArray(TILE) }
        val bc = HashMap<Int, FloatArray>()
        fun uni(id: Int) = bc.getOrPut(id) { FloatArray(TILE).also { it.fill(vals[id]) } }
        val pos = HashMap<Int, Int>().apply { code.list.forEachIndexed { i, id -> put(id, i) } }
        fun arr(id: Int): FloatArray = pos[id]?.let { regs[al.reg[it]] } ?: uni(id)
        val n = code.list.size
        val argArr = Array(n) { i ->
            val id = code.list[i]
            if (ir.ops[id] == Op.PROJ) emptyArray() else Array(ir.args[id].size) { j -> arr(ir.args[id][j]) }
        }
        val outArr = Array(n) { i ->
            val id = code.list[i]
            when {
                ir.ops[id] == Op.PROJ -> emptyArray()
                ir.ops[id].outs > 1 -> Array(4) { regs[al.tuple[id]!![it]] }
                else -> arrayOf(regs[al.reg[i]])
            }
        }
        val outs = code.all.map { v -> Array(4) { arr(v[it]) } }
        val tmp = FloatArray(4)
        var start = from
        while (start < until) {
            val cnt = minOf(TILE, until - start)
            for (i in 0 until n) {
                val id = code.list[i]
                val o = ir.ops[id]
                if (o == Op.PROJ) continue
                val a = argArr[i]
                val out = outArr[i]
                run(o, id, ir, a, out, cnt, start, w, tex, edge, tmp)
            }
            if (sink != null) for ((j, o) in outs.withIndex()) sink.take(j, o, start, cnt)
            else for ((j, o) in outs.withIndex()) {
                val px = res[j]
                val r = o[0]; val g = o[1]; val b = o[2]; val aa = o[3]
                for (k in 0 until cnt) {
                    val alpha = clamp01(aa[k])
                    if (alpha <= 0f) { px[start + k] = 0; continue }
                    px[start + k] = (ch(alpha) shl 24) or (ch(clamp01(r[k])) shl 16) or (ch(clamp01(g[k])) shl 8) or ch(clamp01(b[k]))
                }
            }
            start += cnt
        }
    }

    private fun clamp01(v: Float) = if (v.isNaN() || v < 0f) 0f else if (v > 1f) 1f else v
    private fun ch(v: Float) = (v * 255f + 0.5f).toInt().coerceIn(0, 255)

    @Suppress("NOTHING_TO_INLINE")
    private inline fun loop1(n: Int, o: FloatArray, a: FloatArray, f: (Float) -> Float) { for (i in 0 until n) o[i] = f(a[i]) }

    @Suppress("NOTHING_TO_INLINE")
    private inline fun loop2(n: Int, o: FloatArray, a: FloatArray, b: FloatArray, f: (Float, Float) -> Float) { for (i in 0 until n) o[i] = f(a[i], b[i]) }

    private fun run(o: Op, id: Int, ir: Ir, a: Array<FloatArray>, out: Array<FloatArray>, n: Int, start: Int, w: Int, tex: Array<Tex?>, edge: Boolean, tmp: FloatArray) {
        val r = if (out.isNotEmpty()) out[0] else FloatArray(0)
        when (o) {
            Op.X -> for (i in 0 until n) r[i] = ((start + i) % w) + 0.5f
            Op.Y -> for (i in 0 until n) r[i] = ((start + i) / w) + 0.5f
            Op.ADD -> loop2(n, r, a[0], a[1]) { x, y -> x + y }
            Op.SUB -> loop2(n, r, a[0], a[1]) { x, y -> x - y }
            Op.MUL -> loop2(n, r, a[0], a[1]) { x, y -> x * y }
            Op.DIV -> loop2(n, r, a[0], a[1]) { x, y -> NodeMath.sdiv(x, y) }
            Op.MIN -> loop2(n, r, a[0], a[1]) { x, y -> if (x < y) x else y }
            Op.MAX -> loop2(n, r, a[0], a[1]) { x, y -> if (x > y) x else y }
            Op.POW -> loop2(n, r, a[0], a[1]) { x, y -> NodeMath.spow(x, y) }
            Op.ATAN2 -> loop2(n, r, a[0], a[1]) { x, y -> kotlin.math.atan2(x, y) }
            Op.MOD -> loop2(n, r, a[0], a[1]) { x, y -> NodeMath.fmodF(x, y) }
            Op.FMOD -> loop2(n, r, a[0], a[1]) { x, y -> NodeMath.fmodT(x, y) }
            Op.LT -> loop2(n, r, a[0], a[1]) { x, y -> if (x < y) 1f else 0f }
            Op.GT -> loop2(n, r, a[0], a[1]) { x, y -> if (x > y) 1f else 0f }
            Op.NEG -> loop1(n, r, a[0]) { -it }
            Op.ABS -> loop1(n, r, a[0]) { abs(it) }
            Op.FLOOR -> loop1(n, r, a[0]) { floor(it) }
            Op.CEIL -> loop1(n, r, a[0]) { kotlin.math.ceil(it) }
            Op.FRACT -> loop1(n, r, a[0]) { it - floor(it) }
            Op.SQRT -> loop1(n, r, a[0]) { NodeMath.ssqrt(it) }
            Op.EXP -> loop1(n, r, a[0]) { exp(it) }
            Op.LOG -> loop1(n, r, a[0]) { NodeMath.slog(it) }
            Op.SIN -> loop1(n, r, a[0]) { sin(it) }
            Op.COS -> loop1(n, r, a[0]) { cos(it) }
            Op.TAN -> loop1(n, r, a[0]) { tan(it) }
            Op.ASIN -> loop1(n, r, a[0]) { asin(it.coerceIn(-1f, 1f)) }
            Op.ACOS -> loop1(n, r, a[0]) { acos(it.coerceIn(-1f, 1f)) }
            Op.ATAN -> loop1(n, r, a[0]) { atan(it) }
            Op.SIGN -> loop1(n, r, a[0]) { sign(it) }
            Op.TRUNC -> loop1(n, r, a[0]) { NodeMath.trunc(it) }
            Op.SEL -> { val c = a[0]; val x = a[1]; val y = a[2]; for (i in 0 until n) r[i] = if (c[i] > 0.5f) x[i] else y[i] }
            Op.HASH -> { val x = a[0]; val y = a[1]; val s = a[2]; for (i in 0 until n) r[i] = NodeMath.hsh(x[i], y[i], s[i]) }
            Op.VNOISE -> { val x = a[0]; val y = a[1]; val s = a[2]; for (i in 0 until n) r[i] = NodeMath.vnoise(x[i], y[i], s[i]) }
            Op.VORPOS -> for (i in 0 until n) { NodeMath.vorpos(a[0][i], a[1][i], a[2][i], a[3][i], tmp); for (k in 0 until 4) out[k][i] = tmp[k] }
            Op.VORONOI -> for (i in 0 until n) { NodeMath.voronoi(a[0][i], a[1][i], a[2][i], a[3][i], tmp); for (k in 0 until 4) out[k][i] = tmp[k] }
            Op.RGB2HSV -> for (i in 0 until n) { NodeMath.rgb2hsv(a[0][i], a[1][i], a[2][i], tmp); for (k in 0 until 4) out[k][i] = tmp[k] }
            Op.HSV2RGB -> for (i in 0 until n) { NodeMath.hsv2rgb(a[0][i], a[1][i], a[2][i], tmp); for (k in 0 until 4) out[k][i] = tmp[k] }
            Op.SAMPLE -> {
                val t = tex.getOrNull(ir.aux[id])
                val mode = ir.aux2[id]
                // the pixel's own place in a picture of the frame's size: read as it is ([sample] gives just that there)
                if (texels && t != null && t.w == w && start + n <= t.px.size && ir.ops[ir.args[id][0]] == Op.X && ir.ops[ir.args[id][1]] == Op.Y) {
                    val o0 = out[0]; val o1 = out[1]; val o2 = out[2]; val o3 = out[3]
                    for (i in 0 until n) {
                        val c = t.px[start + i]
                        if ((c ushr 24) == 0) { o0[i] = 0f; o1[i] = 0f; o2[i] = 0f; o3[i] = 0f; continue }
                        val al = (c ushr 24) / 255f
                        o0[i] = ((c shr 16) and 0xFF) / 255f * al / al; o1[i] = ((c shr 8) and 0xFF) / 255f * al / al; o2[i] = (c and 0xFF) / 255f * al / al; o3[i] = al
                    }
                    return
                }
                for (i in 0 until n) {
                    if (t == null) { for (k in 0 until 4) out[k][i] = 0f; continue }
                    sample(t, a[0][i], a[1][i], mode shr 1, (mode and 1) == 1, edge && t.layerLike, tmp)
                    for (k in 0 until 4) out[k][i] = tmp[k]
                }
            }
            Op.CONST, Op.IN, Op.PROJ -> {}
        }
    }

    /** As the shaders' sampler: extension [ext] (0 clip, 1 extend, 2 repeat, 3 mirror), clamped into the picture, bilinear on premultiplied colors. */
    fun sample(t: Tex, x0: Float, y0: Float, ext: Int, near: Boolean, edge: Boolean, o: FloatArray) {
        val w = t.w.toFloat(); val h = t.h.toFloat()
        var x = x0; var y = y0
        when (ext) {
            0 -> if ((x < 0f || y < 0f || x >= w || y >= h) && !edge) { o.fill(0f); return }
            2 -> { x -= w * floor(x / w); y -= h * floor(y / h) }
            3 -> { val mx = x - 2f * w * floor(x / (2f * w)); val my = y - 2f * h * floor(y / (2f * h)); x = w - abs(mx - w); y = h - abs(my - h) }
        }
        if (near) { x = floor(x) + 0.5f; y = floor(y) + 0.5f }
        x = x.coerceIn(0.5f, w - 0.5f); y = y.coerceIn(0.5f, h - 0.5f)
        val fx = x - 0.5f; val fy = y - 0.5f
        val ix = floor(fx).toInt(); val iy = floor(fy).toInt()
        val tx = fx - ix; val ty = fy - iy
        var sa = 0f; var sr = 0f; var sg = 0f; var sb = 0f
        for (k in 0 until 4) {
            val xx = (ix + (k and 1)).coerceIn(0, t.w - 1); val yy = (iy + (k shr 1)).coerceIn(0, t.h - 1)
            val wt = (if (k and 1 == 1) tx else 1f - tx) * (if (k shr 1 == 1) ty else 1f - ty)
            if (wt == 0f) continue
            val c = t.px[yy * t.w + xx]
            val a = (c ushr 24) / 255f * wt
            sa += a
            sr += ((c shr 16) and 0xFF) / 255f * a; sg += ((c shr 8) and 0xFF) / 255f * a; sb += (c and 0xFF) / 255f * a
        }
        if (sa <= 1e-6f) { o.fill(0f); return }
        o[0] = sr / sa; o[1] = sg / sa; o[2] = sb / sa; o[3] = sa
    }

    // ---- the whole plan ---------------------------------------------------------------------------

    /** [plan] on the CPU into [c]. */
    fun run(fx: Effects, plan: NodePlan, env: NodeEnv, vals: FloatArray, c: Canvas) {
        val w = fx.w; val h = fx.h
        val tex = env.cpuTex ?: arrayOfNulls<Tex>(plan.ir.images.size).also { env.cpuTex = it }
        stages(fx, plan, env, vals, tex, plan.run(env.copies.isNotEmpty(), env.sliced != null))
        val px = if (plan.outImg >= 0 && env.sliced == null) tex[plan.outImg]?.let { t -> if (t.layerLike) t.px else layerOf(env, t).px } else
            field(plan.ir, plan.code(env.sliced ?: plan.out), vals, tex, w, h, env.edge)
        if (px != null) c.drawBitmap(Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888), 0f, 0f, null)
        for ((node, i) in env.copies) tex[i]?.let { t ->
            env.copied(node, BitmapLayer(Bitmap.createBitmap((if (t.layerLike) t else layerOf(env, t)).px, w, h, Bitmap.Config.ARGB_8888)))
        }
    }

    /** The results of [plan]'s [NodePlan.views] as pixels, by node id: every stage once, the fields in one go. */
    fun views(fx: Effects, plan: NodePlan, env: NodeEnv, vals: FloatArray): Map<String, IntArray> {
        val w = fx.w; val h = fx.h
        val tex = arrayOfNulls<Tex>(plan.ir.images.size)
        val (images, fields) = plan.views.entries.partition { it.value.second >= 0 }
        stages(fx, plan, env, vals, tex, plan.stagesFor(fields.map { it.value.first }, images.map { it.value.second }))
        val out = HashMap<String, IntArray>()
        for ((id, v) in images) out[id] = tex[v.second]?.let { t -> if (t.layerLike) t.px else layerOf(env, t).px } ?: IntArray(w * h)
        if (fields.isNotEmpty()) {
            val px = fields(plan.ir, plan.code(fields.map { it.value.first }), vals, tex, w, h, env.edge)
            fields.forEachIndexed { i, (id, _) -> out[id] = px[i] }
        }
        return out
    }

    /**
     * The images of [plan] read and its stages [run] drawn into [tex]. What [tex] holds from an
     * earlier pass of a Repeat node stays, unless it differs per pass ([NodePlan.perPass]).
     */
    private fun stages(fx: Effects, plan: NodePlan, env: NodeEnv, vals: FloatArray, tex: Array<Tex?>, run: List<NodeStage>) {
        val w = fx.w; val h = fx.h
        fun texOf(i: Int): Tex? {
            tex[i]?.let { return it }
            val t = when (val s = plan.ir.images[i]) {
                ImgSrc.Layer -> Tex(fx.readPixels(env.ctx.layer), w, h, true)
                is ImgSrc.Picture -> env.picture(s.element)?.let { pictureTex(it) }
                is ImgSrc.Grab -> {
                    // an effect run on the CPU inside a GPU frame ([CpuTry]): the picture drawn there and read back
                    val bmp = (if (GrabPass.current.get()?.gpu == true) GpuFx.render(w, h) { gc -> env.drawGrab(gc, s) } else null)
                        ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b -> if (GrabPass.current.get()?.gpu != true) env.drawGrab(Canvas(b), s) }
                    Tex(IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }, w, h, true)
                }
                is ImgSrc.Buffer -> {
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { env.drawBuffer(Canvas(it), s.name) }
                    Tex(IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }, w, h, true)
                }
                is ImgSrc.Depth -> Tex(DepthPicture.pixels(fx, env.ctx, s.of), w, h, true)
                is ImgSrc.Stage -> null
            }
            tex[i] = t
            return t
        }
        for (i in plan.ir.images.indices) if (plan.ir.images[i] !is ImgSrc.Stage) texOf(i)
        for (st in run) if (tex[st.out] == null || !NodePlans.reusePasses || plan.perPass[(plan.ir.images[st.out] as ImgSrc.Stage).n]) when (st) {
            is NodeStage.Field -> tex[st.out] = Tex(field(plan.ir, plan.code(st.v), vals, tex, w, h, env.edge), w, h, true)
            is NodeStage.Blur -> tex[st.out] = blur(fx, env, texOf(st.src), plan.ir.images[st.src], vals[st.rx], vals[st.ry])
            is NodeStage.Stack -> tex[st.out] = placed(env, st, vals, stack(fx, env, if (env.bare) null else texOf(st.src), plan.ir.images[st.src], env.stack(st, vals), env.at(st, vals)))
            // a shader runs on the GPU only: here its first picture passes
            is NodeStage.Shader -> tex[st.out] = texOf(st.srcs[0])
        }
    }

    private val pictures = java.util.WeakHashMap<Bitmap, Tex>()

    /** A picture's pixels (kept while the bitmap is). */
    fun pictureTex(b: Bitmap): Tex = synchronized(pictures) {
        pictures.getOrPut(b) {
            val sw = if (b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b
            val px = IntArray(sw.width * sw.height)
            sw.getPixels(px, 0, sw.width, 0, 0, sw.width, sw.height)
            Tex(px, sw.width, sw.height, false)
        }
    }

    /** A picture laid over the element's box, in layer pixels (as the shaders read it). */
    private fun layerOf(env: NodeEnv, t: Tex): Tex {
        val w = env.fx.w; val h = env.fx.h
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawBitmap(Bitmap.createBitmap(t.px, t.w, t.h, Bitmap.Config.ARGB_8888), null, RectF(env.bounds), Paint(Paint.FILTER_BITMAP_FLAG))
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        return Tex(px, w, h, true)
    }

    /** [t] zoomed and moved as stack stage [st] says (an element's picture first laid over its box). */
    private fun placed(env: NodeEnv, st: NodeStage.Stack, vals: FloatArray, t: Tex?): Tex? {
        val at = env.placed(st, vals) ?: return t
        if (t == null) return null
        val w = env.fx.w; val h = env.fx.h
        val from = Bitmap.createBitmap(t.px, t.w, t.h, Bitmap.Config.ARGB_8888)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawBitmap(from, at, Paint(Paint.FILTER_BITMAP_FLAG))
        return Tex(env.fx.readPixels(BitmapLayer(bmp)), w, h, true)
    }

    /** [src] through an Effect stack node's effects [mods] (a copy: the CPU renderer changes its layer in place). */
    private fun stack(fx: Effects, env: NodeEnv, src: Tex?, kind: ImgSrc, mods: List<com.subspace.stickerlab.data.VisualMod>, ctx: ModContext): Tex? {
        val t = src?.let { if (kind.layerLike) it else layerOf(env, it) }
        if (mods.isEmpty()) return t
        val w = fx.w; val h = fx.h
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        // nothing coming in: the stack runs on a clear layer (effects that draw on their own still show)
        if (t != null) bmp.setPixels(t.px, 0, w, 0, 0, w, h)
        val out = fx.applyNested(mods, ctx.withLayer(BitmapLayer(bmp))) ?: return t
        return Tex(fx.readPixels(out), w, h, true)
    }

    private fun blur(fx: Effects, env: NodeEnv, src: Tex?, kind: ImgSrc, rx: Float, ry: Float): Tex? {
        val t0 = src ?: return null
        val t = if (kind.layerLike) t0 else layerOf(env, t0)
        var l: Layer = BitmapLayer(Bitmap.createBitmap(t.px, t.w, t.h, Bitmap.Config.ARGB_8888))
        if (rx >= 0.5f) l = fx.blurred(l, rx, true, false)
        if (ry >= 0.5f) l = fx.blurred(l, ry, false, true)
        return Tex(fx.readPixels(l), fx.w, fx.h, true)
    }
}
