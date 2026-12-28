package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeGraph

/** A step of a [NodePlan] (docs/node-effects.md §3.3). */
sealed class NodeStage {
    /** The image the stage draws. */
    abstract val out: Int
    /** The field [v] (straight rgba) rendered into image [out]. */
    class Field(override val out: Int, val v: V) : NodeStage()
    /** Image [src] blurred by [rx] / [ry] px (uniform values) into image [out]. */
    class Blur(val src: Int, override val out: Int, val rx: Int, val ry: Int) : NodeStage()
    /**
     * Image [src] through the effect stack of node [node] into image [out]. The effects are read
     * when the frame is drawn ([NodeEnv.stack]), not compiled in: their values change without a
     * new plan, and the renderer runs them as it runs an element's ([Effects.applyNested]).
     * [ov]: driven values set for this run ([EffectDrives.apply]).
     */
    class Stack(
        val src: Int, override val out: Int, val node: String, val ov: List<EffectDrives.Override> = emptyList(),
        /** The node's Zoom and Offset (plan values; -1 = as it is): its result scaled around the anchor and moved. */
        val zoom: Int = -1, val ox: Int = -1, val oy: Int = -1,
        /** Its Time offset (plan value; -1 = none): how much later in the loop all its effects run. */
        val time: Int = -1,
        /** Only the effects up to the one of this id run (null: all). */
        val upTo: String? = null,
    ) : NodeStage()
    /**
     * A Shader node ([ShaderNode]): the pictures [srcs] (iChannel0..3, -1 = none) through the node's
     * shader into image [out]. [unis]: the shader's uniforms as plan values. GPU only (the CPU passes channel 0 on).
     */
    class Shader(val srcs: IntArray, override val out: Int, val def: com.subspace.stickerlab.data.ShaderDef, val unis: List<ShUni>) : NodeStage()
}

/**
 * What a field stage runs: the per-pixel instructions it needs ([list], in order), the per-frame
 * values they read ([uniforms]) and the images they sample ([images]).
 */
class StageCode(
    val v: V, val list: IntArray, val uniforms: IntArray, val images: IntArray,
    /** Every field the code computes, [v] first (more than one only for [NodeViews], on the CPU). */
    val all: List<V> = listOf(v),
)

/**
 * A compiled graph: the IR, the stages to run in order, and the result: the field [out] or, when
 * the result is an image as it is, [outImg] (≥ 0). [errors] by node id.
 */
class NodePlan(
    val ir: Ir,
    val stages: List<NodeStage>,
    val out: V,
    val outImg: Int,
    val errors: Map<String, String>,
    /** The Repeat node's count (an IR value, the same everywhere); -1 = no Repeat node: drawn once. */
    val repeat: Int = -1,
    /** The Repeat node draws its first pass on top (else the last one is on top). */
    val firstOnTop: Boolean = false,
    /** How its passes go over the ones before: 0 by the blend modes set ([passBlend]), 1 over, 2 add, 3 screen, 4 lighten, 5 multiply. */
    val mix: Int = 0,
    /** The Output's Depth shift when it is the same for every pixel (it may differ per pass of a Repeat node); -1 = none. */
    val depth: Int = -1,
    /** The Output's Depth shift when it differs from pixel to pixel: the camera sees the element in slices ([DepthSlices]). */
    val sliced: Sliced? = null,
    /** The image each Grab write node stores, by node id. */
    val grabs: Map<String, Int> = emptyMap(),
    /** The first of the stages only grab writes need (not the result): run only when one of them is read. */
    val grabStages: Int = Int.MAX_VALUE,
    /** Other nodes' results as the preview shows them, by node id: a field, or (≥ 0) an image as it is ([NodeViews]). */
    val views: Map<String, Pair<V, Int>> = emptyMap(),
) {
    /**
     * [depth] = the Depth shift of each pixel; [out] = the result with only the pixels of the slice the
     * effect's values name ([DepthSlices]); [stages] = the first of the stages only they need; how many
     * [layers] at most, whether the nearer pixels also [fill] what lies behind them, and whether the
     * slices go in [among] the other elements by their depth.
     */
    class Sliced(val depth: Int, val out: V, val stages: Int, val layers: Int, val fill: Boolean, val among: Boolean)

    /**
     * The stages whose result differs between the passes of a Repeat node (they read its index,
     * themselves or through what they read); the others are drawn once for all passes. Data nodes
     * count as differing (a particle can be picked by the index).
     */
    val perPass: BooleanArray by lazy {
        val stage = BooleanArray(stages.size)
        val v = BooleanArray(ir.size)
        fun img(i: Int) = i >= 0 && (ir.images[i] as? ImgSrc.Stage)?.let { stage[it.n] } == true
        // stages read only earlier ones, and values only earlier values and stages: this settles
        do {
            var changed = false
            for (i in 0 until ir.size) if (!v[i]) {
                v[i] = when (ir.ops[i]) {
                    Op.IN -> ir.inputs[ir.aux[i]].let { it is InSrc.Data || (it is InSrc.Builtin && it.b == NodeBuiltin.ITER) }
                    Op.SAMPLE -> img(ir.aux[i]) || ir.args[i].any { v[it] }
                    else -> ir.args[i].any { v[it] }
                }
                if (v[i]) changed = true
            }
            stages.forEachIndexed { k, s ->
                if (!stage[k] && when (s) {
                        is NodeStage.Field -> (0 until 4).any { v[s.v[it]] }
                        is NodeStage.Blur -> img(s.src) || v[s.rx] || v[s.ry]
                        is NodeStage.Stack -> img(s.src) || s.ov.any { o -> o.reads.any { v[it] } } || intArrayOf(s.zoom, s.ox, s.oy, s.time).any { it >= 0 && v[it] }
                        is NodeStage.Shader -> s.srcs.any(::img) || s.unis.any { u -> u.idx.any { v[it] } }
                    }
                ) { stage[k] = true; changed = true }
            }
        } while (changed)
        stage
    }

    /** The stages (in order) that images [imgs] and the images fields [fields] read are made by. */
    fun stagesFor(fields: List<V>, imgs: List<Int>): List<NodeStage> {
        val need = BooleanArray(stages.size)
        val todo = ArrayDeque(imgs)
        for (f in fields) todo.addAll(code(f).images.asList())
        while (todo.isNotEmpty()) {
            val n = (ir.images.getOrNull(todo.removeLast()) as? ImgSrc.Stage)?.n ?: continue
            if (need[n]) continue
            need[n] = true
            when (val s = stages[n]) {
                is NodeStage.Field -> todo.addAll(code(s.v).images.asList())
                is NodeStage.Blur -> todo += s.src
                is NodeStage.Stack -> todo += s.src
                is NodeStage.Shader -> todo.addAll(s.srcs.asList())
            }
        }
        return stages.filterIndexed { i, _ -> need[i] }
    }

    /** The stages to run ([withGrabs]: those only grab writes need, too; [slice]: those of the slices' depth). */
    fun run(withGrabs: Boolean, slice: Boolean = false): List<NodeStage> {
        val n = if (withGrabs) stages.size else minOf(stages.size, if (sliced == null || slice) grabStages else sliced.stages)
        return if (n == stages.size) stages else stages.subList(0, n)
    }

    private val codes = HashMap<V, StageCode>()

    /** The stage code of field [v] (made once). */
    fun code(v: V): StageCode = synchronized(codes) { codes.getOrPut(v) { makeCode(v) } }

    /** The code of several fields at once: what they share is computed once ([StageCode.all]). */
    fun code(vs: List<V>): StageCode = makeCode(vs)

    private fun makeCode(v: V): StageCode = makeCode(listOf(v))

    private fun makeCode(vs: List<V>): StageCode {
        val need = BooleanArray(ir.size)
        val uni = LinkedHashSet<Int>()
        val todo = ArrayDeque<Int>()
        for (v in vs) for (i in 0 until 4) todo += v[i]
        while (todo.isNotEmpty()) {
            val x = todo.removeLast()
            if (!ir.vary[x]) { uni += x; continue }
            if (need[x]) continue
            need[x] = true
            for (a in ir.args[x]) todo += a
        }
        val list = (0 until ir.size).filter { need[it] }.toIntArray()
        val images = list.filter { ir.ops[it] == Op.SAMPLE }.map { ir.aux[it] }.distinct().toIntArray()
        return StageCode(vs[0], list, uni.toIntArray(), images, vs)
    }

    /** The per-frame values: every value that does not vary per pixel (see docs §3.2); [tup]: results of multi-result operations. */
    fun uniformPass(inputs: FloatArray, vals: FloatArray, tup: Array<FloatArray?>) {
        val a = FloatArray(4)
        for (i in 0 until ir.size) {
            if (ir.vary[i]) continue
            val o = ir.ops[i]
            val args = ir.args[i]
            when {
                o == Op.CONST -> vals[i] = ir.k[i]
                o == Op.IN -> vals[i] = inputs[ir.aux[i]]
                o == Op.PROJ -> vals[i] = tup[args[0]]?.get(ir.aux[i]) ?: 0f
                o.outs > 1 -> { for (j in args.indices) a[j] = vals[args[j]]; tup[i] = NodeMath.tuple(o, a.copyOf(args.size)) }
                else -> { for (j in args.indices) a[j] = vals[args[j]]; vals[i] = NodeMath.eval(o, a) }
            }
        }
    }
}

/** Compiles a [NodeGraph] into a [NodePlan] (docs/node-effects.md §3.1–3.3). */
object NodeCompiler {
    /** A value an output gives: a field of [type] or an image. */
    private sealed class Out {
        class F(val type: ST, val v: V) : Out()
        class I(val img: Int) : Out()
        /** A matrix (see [NB.mat]). */
        class M(val m: IntArray) : Out()
    }

    /**
     * [prop] = a node setting's value (node id, key) as the effect has it. Never throws: problems
     * are listed in [NodePlan.errors] and the plan draws what it can.
     */
    fun compile(g: NodeGraph, prop: (node: String, key: String) -> Int): NodePlan = Build(g, prop).run()

    /** [g] with the results of nodes [views] too ([NodePlan.views]). */
    fun compile(g: NodeGraph, views: List<String>, prop: (node: String, key: String) -> Int): NodePlan = Build(g, prop).run(views)

    /** The type output [out] of node [id] gives (Reroute: what comes in), for the editor's wires. */
    fun outType(g: NodeGraph, id: String, out: String, depth: Int = 0): ST {
        val n = g.node(id) ?: return ST.FLOAT
        if (n.type == NodeLib.REROUTE || n.type == NodeGraph.JUMP_IN) {
            if (depth > 32) return ST.FLOAT
            val l = g.linkInto(id, "in") ?: return ST.ANY
            return outType(g, l.from, l.out, depth + 1)
        }
        if (n.type == NodeGraph.JUMP_OUT) {
            if (depth > 32) return ST.FLOAT
            val j = g.nodes.firstOrNull { it.type == NodeGraph.JUMP_IN && it.ref == n.ref } ?: return ST.ANY
            return outType(g, j.id, "in", depth + 1)
        }
        return NodeLib.of(n)?.output(out)?.type ?: ST.FLOAT
    }

    /** Links that close a loop (found depth first from every node); they are left out. */
    fun loopLinks(g: NodeGraph): Set<com.subspace.stickerlab.data.GLink> {
        val bad = HashSet<com.subspace.stickerlab.data.GLink>()
        val state = HashMap<String, Int>() // 1 = on the path, 2 = done
        fun visit(id: String) {
            state[id] = 1
            for (l in g.links) if (l.to == id) {
                when (state[l.from]) {
                    1 -> bad += l
                    null -> visit(l.from)
                }
            }
            state[id] = 2
        }
        for (n in g.nodes) if (state[n.id] == null) visit(n.id)
        return bad
    }

    private class Build(val g: NodeGraph, val propOf: (String, String) -> Int) {
        val ir = Ir()
        val errors = LinkedHashMap<String, String>()
        val stages = ArrayList<NodeStage>()
        val built = HashMap<String, NB>()
        val bakes = HashMap<String, Int>()
        val loops = loopLinks(g)
        val widths = NodeWidths(g, propOf)
        val nodes = g.nodes.associateBy { it.id }

        fun err(node: String, msg: String) { if (node !in errors) errors[node] = msg }

        fun link(node: String, input: String) = g.links.lastOrNull { it.to == node && it.input == input && it !in loops && it.from in nodes }

        fun nb(n: GNode): NB? {
            built[n.id]?.let { return it }
            val def = NodeLib.of(n) ?: run { err(n.id, "Unknown node ${n.type}"); return null }
            val b = Impl(n, def)
            built[n.id] = b
            def.build(b)
            return b
        }

        fun outputOf(id: String, key: String, depth: Int = 0): Out? {
            val n = nodes[id] ?: return null
            val def = NodeLib.of(n) ?: return null
            if (n.type == NodeLib.REROUTE) {
                if (depth > 64) return null
                val l = link(id, "in") ?: return null
                return outputOf(l.from, l.out, depth + 1)
            }
            if (n.type == NodeGraph.JUMP_OUT) {
                // a wireless link: what the Jump in of the same name gets
                if (depth > 64) { err(id, "Jumps go round in a loop"); return null }
                val j = g.nodes.firstOrNull { it.type == NodeGraph.JUMP_IN && it.ref == n.ref && !it.muted } ?: run { err(id, "No Jump in named ${n.ref}"); return null }
                val l = link(j.id, "in") ?: return null
                return outputOf(l.from, l.out, depth + 1)
            }
            val sock = def.output(key) ?: return null
            val b = nb(n) ?: return null
            if (n.muted) return muted(b as Impl, sock)
            if (sock.type == ST.MATRIX) return b.matOuts[key]?.value?.let { Out.M(it) }
            return if (sock.type == ST.IMAGE) b.imgOuts[key]?.value?.let { Out.I(it) } else b.outs[key]?.value?.let { Out.F(sock.type, it) }
        }

        /** A muted node: its first input of the output's type passes through (Blender's mute), else nothing. */
        fun muted(b: Impl, out: Sock): Out? {
            if (out.type == ST.MATRIX) return b.def.ins.firstOrNull { it.type == ST.MATRIX }?.let { Out.M(b.mat(it.key)) }
            if (out.type == ST.IMAGE) return b.def.ins.firstOrNull { it.type == ST.IMAGE }?.let { Out.I(b.img(it.key)) }
            val s = b.def.ins.firstOrNull { it.type == out.type && !it.hidden } ?: b.def.ins.firstOrNull { it.type != ST.IMAGE && !it.hidden } ?: return null
            return Out.F(out.type, convert(Out.F(s.type, b.inp(s.key)), out.type, b, s.type == ST.VECTOR && b.width(s.key) == 4))
        }

        /** [four]: a vector's W is its alpha. */
        fun toColor(type: ST, v: V, four: Boolean = false): V = when (type) {
            ST.FLOAT -> V(v.x, v.x, v.x, ir.c(1f))
            ST.VECTOR -> V(v.x, v.y, v.z, if (four) v.w else ir.c(1f))
            else -> v
        }

        /** [four]: into a vector of 4 values, or from one into a color: the fourth goes along (else it is 1). */
        fun convert(o: Out, to: ST, at: NB, four: Boolean = false): V {
            val (type, v) = when (o) {
                is Out.I -> ST.COLOR to at.here(o.img)
                is Out.F -> o.type to o.v
                // a matrix into a number, vector or color: what it does to the point (0, 0), its move
                is Out.M -> ST.VECTOR to V(o.m[2], o.m[5], ir.c(0f), ir.c(1f))
            }
            return when (to) {
                ST.FLOAT -> when (type) {
                    ST.COLOR -> V.all(ir.lum(v))
                    ST.VECTOR -> V.all(ir.div(ir.add(ir.add(v.x, v.y), v.z), ir.c(3f)))
                    else -> V.all(v.x)
                }
                ST.VECTOR -> when (type) {
                    ST.FLOAT -> V(v.x, v.x, v.x, if (four) v.x else ir.c(1f))
                    else -> V(v.x, v.y, v.z, if (four) v.w else ir.c(1f))
                }
                ST.COLOR -> toColor(type, v, four)
                else -> v
            }
        }

        inner class Impl(n: GNode, val def: NodeDef) : NB(ir, n) {
            private val memo = HashMap<String, V>()

            override fun prop(key: String): Int = propOf(node.id, key)

            override fun linked(key: String) = link(node.id, key) != null

            override fun width(key: String) = widths.input(node, key)

            override fun swizzleWidth() = widths.swizzle(node.id)

            override fun inp(key: String): V = memo.getOrPut(key) {
                val s = def.input(key) ?: return@getOrPut V.all(c(0f))
                val l = link(node.id, key)
                if (l != null) {
                    val o = outputOf(l.from, l.out)
                    if (o != null) return@getOrPut convert(
                        o, s.type, this,
                        when {
                            s.type == ST.COLOR -> widths.four(node.id, key)
                            // (a vector of fewer values than the input has no W: 1)
                            s.type == ST.VECTOR && width(key) == 4 -> o !is Out.F || o.type != ST.VECTOR || widths.output(l.from, l.out) == 4
                            else -> false
                        },
                    )
                }
                own(s)
            }

            /** An unlinked input's own (or implicit) value. */
            fun own(s: Sock): V {
                val k = NodeGraph.key(node.id, s.key)
                return when (s.type) {
                    ST.FLOAT -> V.all(ir.input(InSrc.Param(k, s.def[0])))
                    ST.VECTOR -> when (s.implicit) {
                        Implicit.UV -> uv()
                        Implicit.OBJECT -> obj()
                        // set as one number (the card's settings): x, y and z all take it
                        else -> if (node.ints[NodeGraph.SINGLE + s.key] == true) ir.input(InSrc.Param("$k.x", s.def[0])).let { v -> V(v, v, v, if (width(s.key) == 4) v else c(1f)) }
                        else V(
                            ir.input(InSrc.Param("$k.x", s.def[0])), ir.input(InSrc.Param("$k.y", s.def[1])), ir.input(InSrc.Param("$k.z", s.def[2])),
                            if (width(s.key) == 4) ir.input(InSrc.Param("$k.w", s.def.getOrElse(3) { 0f })) else c(1f),
                        )
                    }
                    ST.COLOR -> if (s.implicit == Implicit.ELEMENT_COLOR) here(layerImg()) else
                        V(ir.input(InSrc.ColorCh(k, 0, s.defColor)), ir.input(InSrc.ColorCh(k, 1, s.defColor)), ir.input(InSrc.ColorCh(k, 2, s.defColor)), ir.input(InSrc.ColorCh(k, 3, s.defColor)))
                    else -> V.all(c(0f))
                }
            }

            override fun mat(key: String): IntArray {
                val l = link(node.id, key)
                val o = l?.let { outputOf(it.from, it.out) }
                if (o is Out.M) return o.m
                if (o != null) err(node.id, "${def.input(key)?.label ?: key} takes a matrix (from a Motions node)")
                return intArrayOf(c(1f), c(0f), c(0f), c(0f), c(1f), c(0f))
            }

            override fun img(key: String): Int {
                val l = link(node.id, key) ?: return layerImg()
                return when (val o = outputOf(l.from, l.out)) {
                    is Out.M -> layerImg()
                    is Out.I -> o.img
                    is Out.F -> bakes.getOrPut("${l.from}.${l.out}") { bake(toColor(o.type, o.v, widths.output(l.from, l.out) == 4)) }
                    null -> layerImg()
                }
            }

            override fun uni(key: String): Int {
                val v = f(key)
                if (!ir.vary[v]) return v
                err(node.id, "${def.input(key)?.label ?: key} must be the same everywhere (link a value that does not change per pixel)")
                return own(def.input(key)!!).x
            }

            override fun bake(c: V): Int {
                val out = ir.image(ImgSrc.Stage(stages.size))
                stages += NodeStage.Field(out, c)
                return out
            }

            override fun blur(img: Int, rx: Int, ry: Int): Int {
                val out = ir.image(ImgSrc.Stage(stages.size))
                stages += NodeStage.Blur(img, out, rx, ry)
                return out
            }

            override fun codeSource(key: String): GNode? {
                var l = link(node.id, key) ?: return null
                var n = nodes[l.from]
                var d = 0
                while (n != null && n.type == NodeLib.REROUTE && d++ < 32) { l = link(n.id, "in") ?: return null; n = nodes[l.from] }
                return n?.takeIf { it.type == CodeFn.TYPE && it.shader != null && !it.muted }
            }

            override fun peer(id: String): NB? = nodes[id]?.let { nb(it) }

            override fun shader(srcs: IntArray, def: com.subspace.stickerlab.data.ShaderDef, unis: List<ShUni>): Int {
                val out = ir.image(ImgSrc.Stage(stages.size))
                stages += NodeStage.Shader(srcs, out, def, unis)
                return out
            }

            override fun stack(img: Int, upTo: String?): Int {
                val used = upTo?.let { u -> node.mods.take(node.mods.indexOfFirst { it.id == u } + 1).map { it.id }.toSet() }
                val ds = EffectDrives.active(node, g).filter { used == null || it.d.mod in used }
                val cols = EffectDrives.activeColors(node, g).filter { used == null || it.d.mod in used }.mapNotNull { d ->
                    val v = inp(d.d.sock)
                    if (listOf(v.x, v.y, v.z, v.w).any { ir.vary[it] }) {
                        err(node.id, "${d.fx.title} · ${d.spec.label} must be the same everywhere (a color that does not change per pixel; a color input with nothing linked can stand for the element's own colors: link a Color node there)")
                        null
                    } else EffectDrives.Override(d.d.mod, d.d.key, d.d.to, v.x, intArrayOf(v.y, v.z, v.w))
                }
                if (ds.isEmpty()) return stackRun(img, cols, upTo)
                fun ov(f: EffectDrives.Found, t: Int) = EffectDrives.Override(f.d.mod, f.d.key, f.d.to, t)
                val fac = ds.map { ir.clamp01(f(it.d.sock)) }
                val fixed = ArrayList<EffectDrives.Override>(cols)
                val vary = ArrayList<Int>()
                ds.forEachIndexed { i, d ->
                    when {
                        !ir.vary[fac[i]] -> fixed += ov(d, fac[i])
                        vary.size < EffectDrives.MAX_VARYING -> vary += i
                        else -> { err(node.id, "At most ${EffectDrives.MAX_VARYING} values can change per pixel"); fixed += ov(d, c(0f)) }
                    }
                }
                if (vary.isEmpty()) return stackRun(img, fixed, upTo)
                // per pixel: the stack at a few levels of each varying value, blended between the two around it
                var lv = prop(EffectDrives.LEVELS).coerceIn(2, 8)
                fun runs(l: Int): Int { var r = 1; repeat(vary.size) { r *= l }; return r }
                while (lv > 2 && runs(lv) > EffectDrives.MAX_RUNS) lv--
                val pos = vary.map { ir.mul(fac[it], c(lv - 1f)) }
                var acc = V(c(0f), c(0f), c(0f), c(0f))
                for (r in 0 until runs(lv)) {
                    var rest = r
                    val lvl = IntArray(vary.size) { val j = rest % lv; rest /= lv; j }
                    val im = stackRun(img, fixed + vary.mapIndexed { k, i -> ov(ds[i], c(lvl[k] / (lv - 1f))) }, upTo)
                    // a level's weight: 1 at its level, down to 0 at the next ones (per varying value, multiplied)
                    var w = c(1f)
                    for (k in vary.indices) w = ir.mul(w, ir.max(c(0f), ir.sub(c(1f), ir.abs(ir.sub(pos[k], c(lvl[k].toFloat()))))))
                    val s = here(im)
                    val wa = ir.mul(w, s.w) // blended premultiplied
                    acc = V(ir.add(acc.x, ir.mul(s.x, wa)), ir.add(acc.y, ir.mul(s.y, wa)), ir.add(acc.z, ir.mul(s.z, wa)), ir.add(acc.w, wa))
                }
                return bake(V(ir.div(acc.x, acc.w), ir.div(acc.y, acc.w), ir.div(acc.z, acc.w), ir.clamp01(acc.w)))
            }

            fun stackRun(img: Int, ov: List<EffectDrives.Override>, upTo: String?): Int {
                val out = ir.image(ImgSrc.Stage(stages.size))
                stages += NodeStage.Stack(img, out, node.id, ov, uni("zoom"), uni("offx"), uni("offy"), uni("time"), upTo)
                return out
            }

            override fun error(msg: String) = err(node.id, msg)
        }

        /** What the plan shows with node [view] previewed (null: the Output): a field, or an image as it is (≥ 0). */
        fun shown(view: GNode?, layer: Int): Pair<V, Int> {
            var outImg = -1
            val out: V = run {
                if (view != null && view.type != NodeLib.OUTPUT) {
                    // the Preview node: what is linked into it; any other node: its first output
                    val o = if (view.type == NodeLib.VIEWER) link(view.id, "in")?.let { outputOf(it.from, it.out) }
                    else NodeLib.of(view)?.outs?.firstOrNull()?.let { outputOf(view.id, it.key) }
                    when (o) {
                        is Out.I -> { outImg = o.img; V.all(ir.c(0f)) }
                        is Out.F -> previewed(o, layer)
                        is Out.M, null -> nb0(layer)
                    }
                } else {
                    val outNode = g.nodes.firstOrNull { it.type == NodeLib.OUTPUT }
                    if (outNode == null) nb0(layer) else {
                        val b = nb(outNode) as Impl
                        val cc = b.inp("color")
                        if (b.linked("alpha")) V(cc.x, cc.y, cc.z, b.f("alpha")) else cc
                    }
                }
            }
            // only an image as it is: drawn without a last shader
            if (outImg < 0) identity(out)?.let { outImg = it }
            return out to outImg
        }

        /** A value as it is, not as a picture ([NodeRanges.Want.view]): node "n"'s first output, its output "n>output" (a color too), or what goes into "n<input"; null: it is no number or vector. */
        fun raw(what: String): V? {
            if ('>' in what) {
                val n = nodes[what.substringBefore('>')] ?: return null
                val o = outputOf(n.id, what.substringAfter('>'))
                if (o is Out.F && o.type == ST.FLOAT) return V.all(o.v.x)
                if (o is Out.F && o.type == ST.VECTOR) return o.v
                // (a color, a picture's colors)
                return if (o == null || o is Out.M) null else (nb(n) as? Impl)?.let { convert(o, ST.COLOR, it) }
            }
            val n = nodes[what.substringBefore('<')] ?: return null
            if ('<' in what) return nb(n)?.inp(what.substringAfter('<'))
            val o = NodeLib.of(n)?.outs?.firstOrNull()?.let { outputOf(n.id, it.key) } as? Out.F ?: return null
            return o.v.takeIf { o.type == ST.FLOAT || o.type == ST.VECTOR }?.let { if (o.type == ST.FLOAT) V.all(it.x) else it }
        }

        fun run(viewIds: List<String> = emptyList()): NodePlan {
            val layer = ir.image(ImgSrc.Layer)
            val (out, outImg) = try { shown(g.view?.let { nodes[it] }, layer) } catch (e: RuntimeException) {
                // a node definition failed: show the element unchanged and say so
                errors["graph"] = "Could not build: ${e.message}"
                stages.clear()
                nb0(layer).let { it to (identity(it) ?: -1) }
            }
            // (one that fails is left out: drawn on its own then, which says what is wrong)
            val views = if ("graph" in errors) emptyMap() else viewIds.mapNotNull { id ->
                if (id.startsWith("=")) return@mapNotNull runCatching { raw(id.substring(1))?.let { v -> id to (v to -1) } }.getOrNull()
                nodes[id]?.let { n -> runCatching { id to shown(n, layer) }.getOrNull() }
            }.toMap()
            // a Repeat node: the whole graph drawn Count times, its Index set for each pass
            var repeat = -1; var firstOnTop = false; var mix = 0
            val reps = g.nodes.filter { it.type == ExtraNodes.REPEAT && !it.muted }
            reps.drop(1).forEach { err(it.id, "Only one Repeat node counts") }
            reps.firstOrNull()?.let { rn ->
                runCatching {
                    val b = nb(rn) as Impl
                    val cnt = b.f("count")
                    repeat = if (ir.vary[cnt]) { err(rn.id, "Count must be the same everywhere (not per pixel)"); ir.c(3f) } else cnt
                    firstOnTop = b.prop("order") == 1
                    mix = b.prop("mix")
                }
            }
            // the Output's Depth shift, read by the camera ([nodeDepthShift]): one number for the element (or for
            // each pass of a Repeat node: its Index is the same for every pixel, however it differs between
            // passes), or one per pixel. Which of them follows from what the value is made of, never from its numbers.
            var depth = -1
            var sliced: NodePlan.Sliced? = null
            val beforeDepth = stages.size
            g.nodes.firstOrNull { it.type == NodeLib.OUTPUT }?.let { on ->
                runCatching {
                    val b = nb(on) as Impl
                    val d = b.f("depth")
                    val viewed = g.view?.let { nodes[it] }
                    if (!ir.vary[d]) depth = d
                    // (another node previewed: it is shown whole)
                    else if ("graph" !in errors && (viewed == null || viewed.type == NodeLib.OUTPUT)) {
                        sliced = NodePlan.Sliced(d, DepthSlices.cut(ir, out, d), beforeDepth, b.prop("layers"), b.prop("fill") == 1, b.prop("among") == 1)
                    }
                }
            }
            // the grab writes, so what they store can be copied while the effect is drawn
            val grabStages = stages.size
            val grabs = HashMap<String, Int>()
            for (n in g.nodes) if (n.type == com.subspace.stickerlab.data.Grabs.STORE && !n.muted) (runCatching { outputOf(n.id, "image") }.getOrNull() as? Out.I)?.let { grabs[n.id] = it.img }
            return NodePlan(ir, stages.toList(), out, outImg, errors, repeat, firstOnTop, mix, depth, sliced, grabs, grabStages, views)
        }

        /**
         * A previewed field with the Output's default alpha (the element's): numbers (signed: below
         * 0 in blue) and vectors (-1..1 as a normal map) have none of their own, and a color whose alpha is the same everywhere (an RGB, a
         * checker) takes the element's shape too; a color with its own alpha keeps it.
         */
        fun previewed(o: Out.F, layer: Int): V {
            val ea = nb0(layer).w
            when (o.type) {
                // a number: 0 → black, 1 → white; below 0 in light blue (as far below), so the sign shows
                ST.FLOAT -> {
                    val pos = ir.max(o.v.x, ir.c(0f)); val negv = ir.max(ir.neg(o.v.x), ir.c(0f))
                    return V(ir.add(pos, ir.mul(negv, ir.c(0.25f))), ir.add(pos, ir.mul(negv, ir.c(0.6f))), ir.add(pos, negv), ea)
                }
                // a vector: x, y, z as red, green, blue from -1 → 0 to 1 → 1 (as a normal map), so (0, 0, 0) is mid grey
                ST.VECTOR -> {
                    fun signed(a: Int) = ir.add(ir.mul(a, ir.c(0.5f)), ir.c(0.5f))
                    return V(signed(o.v.x), signed(o.v.y), signed(o.v.z), ea)
                }
                else -> {}
            }
            val c = toColor(o.type, o.v)
            return when {
                o.type != ST.COLOR -> V(c.x, c.y, c.z, ea)
                !ir.vary[c.w] -> V(c.x, c.y, c.z, ir.mul(c.w, ea))
                else -> c
            }
        }

        /** The element as it is (no output). */
        fun nb0(layer: Int): V {
            val t = ir.op(Op.SAMPLE, ir.op(Op.X), ir.op(Op.Y), aux = layer, aux2 = 0)
            return V(ir.proj(t, 0), ir.proj(t, 1), ir.proj(t, 2), ir.proj(t, 3))
        }

        /** The image [out] reads at this very pixel (clip, linear), if that is all it is. */
        fun identity(out: V): Int? {
            val t = (0 until 4).map { out[it] }.map { if (ir.ops[it] == Op.PROJ) ir.args[it][0] else -1 }.distinct().singleOrNull() ?: return null
            if (t < 0 || ir.ops[t] != Op.SAMPLE || ir.aux2[t] != 0) return null
            if ((0 until 4).any { ir.aux[out[it]] != it }) return null
            val a = ir.args[t]
            if (ir.ops[a[0]] != Op.X || ir.ops[a[1]] != Op.Y) return null
            return ir.aux[t].takeIf { ir.images[it].layerLike }
        }
    }
}
