package com.subspace.stickerlab.bench

import com.subspace.stickerlab.anim.ExtraNodes
import com.subspace.stickerlab.anim.GpuFx
import com.subspace.stickerlab.anim.NodeAgsl
import com.subspace.stickerlab.anim.NodeCompiler
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.NodePlan
import com.subspace.stickerlab.anim.NodePlans
import com.subspace.stickerlab.anim.NodeReach
import com.subspace.stickerlab.anim.NodeStage
import com.subspace.stickerlab.anim.ShaderNode
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Effect
import kotlin.math.roundToInt

/*
 * Settings → Debug → Node effects: the same image under graphs of different shapes (to time what a
 * node, a stage, a pass or a pixel costs) and the pipeline's own work beside the drawing (compile,
 * look-up, per-frame values). The names are the keys of a kept baseline: keep them when changing a row.
 */

private fun link(from: String, out: String, to: String, input: String) = GLink(from, out, to, input)

/** Element (id "e") and Output (id "o") around [nodes]. */
private fun graph(nodes: List<GNode>, links: List<GLink>) =
    NodeGraph(listOf(GNode("e", "element")) + nodes + GNode("o", NodeLib.OUTPUT), links)

private val passThrough = graph(emptyList(), listOf(link("e", "color", "o", "color")))

private val oneColorNode = graph(listOf(GNode("p", "posterize")), listOf(link("p", "color", "o", "color")))

/** [n] Math nodes in a row, each on the last one's result (alternately + and ×): per-pixel arithmetic only. */
private fun mathChain(n: Int): Pair<NodeGraph, Map<String, Float>> {
    val nodes = (1..n).map { GNode("m$it", "math") } + GNode("x", "mix_color")
    val links = (1..n).map { i -> if (i == 1) link("e", "alpha", "m1", "a") else link("m${i - 1}", "value", "m$i", "a") } +
        listOf(link("m$n", "value", "x", "fac"), link("x", "color", "o", "color"))
    return graph(nodes, links) to (1..n).filter { it % 2 == 0 }.associate { "m$it.op" to 2f }
}

private val noise = graph(listOf(GNode("n", "noise")), listOf(link("n", "color", "o", "color"))) to mapOf("n.detail" to 4f, "n.loops" to 1f)

private val voronoi = graph(listOf(GNode("v", "voronoi")), listOf(link("v", "color", "o", "color"))) to emptyMap<String, Float>()

/** The element read four times at shifted places and mixed. */
private val fourReads = run {
    val nodes = ArrayList<GNode>()
    val links = ArrayList<GLink>()
    val params = HashMap<String, Float>()
    nodes += GNode("t", "texcoord")
    for (i in 1..4) {
        nodes += GNode("a$i", "mapping")
        nodes += GNode("s$i", "sample")
        links += link("t", "uv", "a$i", "vector")
        links += link("a$i", "vector", "s$i", "vector")
        links += link("e", "image", "s$i", "image")
        params["a$i.loc.x"] = 0.02f * i
        params["a$i.rot"] = 3f * i
    }
    var last = "s1" to "color"
    for (i in 2..4) {
        nodes += GNode("x$i", "mix_color")
        links += link(last.first, last.second, "x$i", "a")
        links += link("s$i", "color", "x$i", "b")
        last = "x$i" to "color"
    }
    links += link(last.first, last.second, "o", "color")
    graph(nodes, links) to (params as Map<String, Float>)
}

private fun blurs(n: Int): NodeGraph {
    val nodes = (1..n).map { GNode("b$it", "blur") }
    val links = (1..n).map { i -> link(if (i == 1) "e" else "b${i - 1}", "image", "b$i", "image") } + link("b$n", "image", "o", "color")
    return graph(nodes, links)
}

/** A blur of the element (the same in every pass) drawn by a Repeat node. */
private val repeated = graph(
    listOf(GNode("b", "blur"), GNode("r", ExtraNodes.REPEAT)),
    listOf(link("e", "image", "b", "image"), link("b", "image", "o", "color")),
)

private val shaderGraph = graph(
    listOf(GNode("s", ShaderNode.TYPE, shader = ShaderNode.STARTER)),
    listOf(link("e", "image", "s", "ch0"), link("s", "image", "o", "color")),
)

private val move = MotionSettings(wobble = Fx(true, 0.5f, 2), spin = Fx(true, 0.3f, 1))

private fun stickerDoc(suite: DebugSuite, vararg mods: Effect) =
    suite.doc(Element(id = "s", kind = ElementKind.IMAGE, motion = move, mods = mods.toList()))

private fun median(v: DoubleArray): Double = v.sorted().let { if (it.size % 2 == 1) it[it.size / 2] else (it[it.size / 2 - 1] + it[it.size / 2]) / 2 }

/** µs of one call of [body]: the median of [samples] runs of [times] calls, after a warm-up. */
private fun micros(times: Int, samples: Int = 7, body: (Int) -> Unit): Double {
    var k = 0
    repeat(times) { body(k++) }
    return median(DoubleArray(samples) {
        val t0 = System.nanoTime()
        repeat(times) { body(k++) }
        (System.nanoTime() - t0) / 1e3 / times
    })
}

/** Stages and per-pixel operations of [d]'s Node effects (what the drawing has to do). */
private fun shape(d: AnimDoc): String {
    var stages = 0
    var ops = 0
    for (m in d.elements.flatMap { it.mods }.filter { it.type == EffectType.NODE_FX }) {
        val g = m.graph ?: continue
        val p = NodePlans.of(g, m)
        val fields = p.stages.filterIsInstance<NodeStage.Field>().map { it.v } + if (p.outImg < 0) listOf(p.out) else emptyList()
        check(p.errors.isEmpty()) { "graph errors: ${p.errors}" }
        stages += p.stages.size + if (p.outImg < 0) 1 else 0
        ops += fields.sumOf { p.code(it).list.size }
    }
    return "stages $stages, ops/px $ops"
}

/** Median ms per frame: GPU with nothing kept, GPU as the editor plays it, CPU. */
private fun DebugSuite.drawing(name: String, size: Int = this.size, make: () -> AnimDoc) = DebugSuite.Case(name) {
    val d = make()
    fun times(r: com.subspace.stickerlab.anim.FrameRenderer, n: Int) = median(DoubleArray(n) { i ->
        val t0 = System.nanoTime()
        r.render(image, d, i, frames)
        (System.nanoTime() - t0) / 1e6
    })
    var gpu: Double? = null
    var editor: Double? = null
    if (GpuFx.available) {
        fresh()
        val r = renderer(true, size = size)
        r.render(image, d, 0, frames) // shaders are prepared on the first frame
        gpu = times(r, frames)
        fresh()
        val kept = renderer(true, keep = true, size = size)
        // (an element seen for the first time counts as being edited for a moment, and nothing of it is kept)
        times(kept, 1); if (rounds > 0) Thread.sleep(com.subspace.stickerlab.anim.LayerHistory.ACTIVE_MS + 50)
        times(kept, frames); times(kept, frames)
        editor = times(kept, frames)
    }
    fresh()
    val cpuR = renderer(false, size = size)
    cpuR.render(image, d, 0, frames)
    val cpu = times(cpuR, 3)
    fun f(v: Double?) = v?.let { "%.1f".format(it) } ?: "–"
    DebugSuite.Result(DebugSuite.Status.INFO, "GPU ${f(gpu)} · editor ${f(editor)} · CPU ${f(cpu)} ms/frame · ${shape(d)}")
}

private fun DebugSuite.info(name: String, body: () -> String) = DebugSuite.Case(name) { DebugSuite.Result(DebugSuite.Status.INFO, body()) }

/** The pipeline's own work, without drawing (the same on GPU and CPU). */
private fun DebugSuite.overhead(label: String, make: () -> Effect): List<DebugSuite.Case> {
    fun planOf(m: Effect): NodePlan = NodePlans.of(m.graph!!, m)
    fun build(m: Effect) = NodeCompiler.compile(m.graph!!) { n, k -> NodePlans.prop(m, n, k) }
    return listOf(
        info("$label: plan look-up (every frame)") {
            val m = make()
            "%.1f µs".format(micros(200) { planOf(m) })
        },
        info("$label: compile + shader source (after a change)") {
            val m = make()
            val compile = micros(20) { build(m) }
            val plan = build(m)
            val fields = plan.stages.filterIsInstance<NodeStage.Field>().map { it.v } + if (plan.outImg < 0) listOf(plan.out) else emptyList()
            var chars = 0
            val agsl = micros(20) { chars = fields.sumOf { NodeAgsl.build(plan, plan.code(it)).src.length } }
            "compile %.0f µs · source %.0f µs (%d chars)".format(compile, agsl, chars)
        },
        info("$label: per-frame values (every frame)") {
            val plan = planOf(make())
            val inputs = FloatArray(plan.ir.inputs.size) { 0.5f }
            val vals = FloatArray(plan.ir.size)
            val tup = arrayOfNulls<FloatArray>(plan.ir.size)
            "%.1f µs (%d values)".format(micros(500) { plan.uniformPass(inputs, vals, tup) }, plan.ir.size)
        },
        info("$label: reach (every frame while a setting is animated)") {
            val m = make()
            val plan = planOf(m)
            "%.0f µs".format(micros(20) { NodeReach.compute(plan, m, size.toFloat(), size * 0.45f) })
        },
    )
}

/** Four Node effects in a row on a moving sticker, each only recoloring, for "Node effects in one shader". */
internal fun nodesInARow(suite: DebugSuite): AnimDoc {
    fun math(n: Int) = mathChain(n).let { (g, p) -> suite.nodeFx(g, p) }
    return stickerDoc(suite, math(10), suite.nodeFx(oneColorNode), math(6).copy(opacity = 0.6f), math(20))
}

/** The rows of Settings → Debug → Node effects. */
fun DebugSuite.nodeBenchmarks(): List<DebugSuite.Case> {
    fun mod(g: NodeGraph, p: Map<String, Float> = emptyMap()) = nodeFx(g, p)
    fun mod(g: Pair<NodeGraph, Map<String, Float>>) = nodeFx(g.first, g.second)
    fun one(name: String, m: () -> Effect) = drawing(name) { stickerDoc(this, m()) }

    val drawn = listOf(
        drawing("Sticker without nodes (reference)") { stickerDoc(this) },
        one("Element to Output") { mod(passThrough) },
        one("One color node") { mod(oneColorNode) },
        one("Math chain of 10") { mod(mathChain(10)) },
        one("Math chain of 80") { mod(mathChain(80)) },
        one("Noise texture, detail 4") { mod(noise) },
        one("Voronoi texture") { mod(voronoi) },
        one("Four reads of the element") { mod(fourReads) },
        one("One blur") { mod(blurs(1)) },
        one("Three blurs in a row") { mod(blurs(3)) },
        one("Effects node (glow, channel swap)") {
            stacked(Effect.create(EffectType.GLOW).copy(blend = ModBlend.ADD), Effect.create(EffectType.CHANNEL_SWAP))
        },
        one("Shader node (CPU: passes the picture on)") { mod(shaderGraph) },
        one("Repeat 1 × blur") { mod(repeated, mapOf("r.count" to 1f)) },
        one("Repeat 8 × the same blur") { mod(repeated, mapOf("r.count" to 8f)) },
        drawing("Four Node effects on one sticker") { stickerDoc(this, *Array(4) { mod(mathChain(10)) }) },
        drawing("Six shapes with the same graph") {
            val g = mathChain(10)
            doc(*Array(6) { shape("n$it", 0.2f + 0.3f * (it % 3), listOf(mod(g)), y = 0.3f + 0.4f * (it / 3), motion = move) })
        },
    )
    // how the cost grows with the picture (the preview and the exports differ in size)
    val sizes = listOf(0.64f, 1.28f, 2.56f).map { (size * it).roundToInt() }.flatMap { s ->
        listOf(drawing("Math chain of 10 at $s px", s) { stickerDoc(this, mod(mathChain(10))) })
    }
    val cache = info("Plan cache: 20 and 30 different graphs in turn") {
        fun mods(n: Int) = (1..n).map { mod(mathChain(it)) }
        val few = mods(20)
        val many = mods(30)
        val a = micros(60) { val m = few[it % few.size]; NodePlans.of(m.graph!!, m) }
        val b = micros(60) { val m = many[it % many.size]; NodePlans.of(m.graph!!, m) }
        "20 graphs: %.1f µs per look-up · 30 graphs: %.1f µs".format(a, b)
    }
    return drawn + sizes + overhead("Small graph") { mod(oneColorNode) } + overhead("80 nodes") { mod(mathChain(80)) } + cache
}
