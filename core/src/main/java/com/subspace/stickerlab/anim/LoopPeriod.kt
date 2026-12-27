package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeDefaults
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.abs

/**
 * The loop optimizer: what repeats within the loop is drawn once. An element (or the whole scene)
 * has a period of P frames when frame i and frame i + P look the same for every i; then only P of
 * the loop's N frames need drawing. Only what is proven to repeat counts: anything this does not
 * know (particles, moving backdrops, letters, physics, grabs, links…) has the period N.
 */
object LoopPeriod {
    private val byName = ModType.entries.associateBy { it.name }

    /** "NAME:key,key …" as effects and the settings that must stay as added. */
    private fun listed(names: String): Map<ModType, List<String>> = names.split(Regex("\\s+")).mapNotNull { entry ->
        val type = byName[entry.substringBefore(':')] ?: return@mapNotNull null
        type to entry.substringAfter(':', "").split(',').filter { it.isNotEmpty() }
    }.toMap()

    private fun holds(m: VisualMod, list: Map<ModType, List<String>>): Boolean {
        val keys = list[m.type] ?: return false
        return keys.all { k -> m.spec.param(k)?.let { m.p(k) == it.default } ?: true }
    }

    /**
     * Effect [m] draws the same at every moment of the loop with the element in the same place, as far
     * as is known: one of [TIMELESS], and nothing of it that the list was not made with. (A Node effect: [NodePlans.still].)
     */
    fun timeless(m: VisualMod): Boolean =
        !com.subspace.stickerlab.data.SharedFx.used(m) && !com.subspace.stickerlab.data.ExtraSpecs.used(m) &&
            m.anchor.mode == AnchorMode.DEFAULT && m.timing.isLinear && m.cutElement == null &&
            (!BorderFill.on(m) || m.i("flow") == 0) && (m.spec.param("speed") == null || m.i("speed") == 0) && holds(m, TIMELESS)

    /** Off: every frame is drawn (to compare). */
    @Volatile var enabled = true

    /**
     * [scene] = the period of the finished frames (N = they do not repeat); [element] = the period
     * of each drawn element's own layer, only those below N.
     */
    class Info(val frames: Int, val scene: Int, val element: Map<String, Int>)

    /*
     * The two lists are what [LoopProbeTest] finds when it draws every effect one period apart;
     * the test fails when one of them no longer holds. An effect in neither list is never reused.
     */
    /**
     * Effects with a "speed" that look the same again after 1 / speed of the loop, and the settings
     * that must stay as added for that.
     */
    val LOOPING_WITH: Map<ModType, List<String>> = listed(LOOPING_NAMES)
    val LOOPING: Set<ModType> get() = LOOPING_WITH.keys

    /**
     * Effects that do not change over time (those with a "speed": at speed 0), and the settings that
     * must stay as added for that (a rainbow or a flicker moves without a speed).
     */
    val TIMELESS: Map<ModType, List<String>> = listed(TIMELESS_NAMES)


    private class Cached(val doc: AnimDoc, val size: Int, val src: StickerSource, val generation: Int, val info: Info)

    private val cache = ArrayDeque<Cached>()

    /** [of], remembered for the last few documents (asked for every layer of every frame). */
    fun cached(doc: AnimDoc, size: Int, src: StickerSource): Info {
        val gen = (src as? StickerCache)?.generation ?: 0
        synchronized(cache) {
            cache.firstOrNull { it.doc === doc && it.size == size && it.src === src && it.generation == gen }?.let { return it.info }
        }
        val info = of(doc, size, src)
        synchronized(cache) {
            cache.addFirst(Cached(doc, size, src, gen, info))
            while (cache.size > 6) cache.removeLast()
        }
        return info
    }

    fun of(doc: AnimDoc, size: Int, src: StickerSource): Info {
        val n = doc.output.frames
        val none = Info(n, n, emptyMap())
        if (!enabled || n < 2) return none
        return runCatching { compute(doc, n, size, src) }.getOrDefault(none)
    }

    private fun compute(doc: AnimDoc, n: Int, size: Int, src: StickerSource): Info {
        val none = Info(n, n, emptyMap())
        if (doc.livePose != null || doc.links.isNotEmpty()) return none
        if (doc.elements.any { it.kind == ElementKind.FAKE_TIME || it.kind == ElementKind.FAKE_MOTION }) return none
        val divisors = (1 until n).filter { n % it == 0 }
        val evals by lazy { List(n) { SceneEval(doc, it / n.toFloat(), size, src) } }

        fun same(p: Int, frame: (SceneEval, SceneEval) -> Boolean) = (0 until n).all { frame(evals[it], evals[(it + p) % n]) }

        val element = HashMap<String, Int>()
        var scene = 1
        var sceneRepeats = !doc.backdrop.on
        for (el in doc.elements) {
            if (!doc.shown(el)) continue
            if (!el.kind.draws) {
                // containers only place their content (seen in its matrices); anything else is unknown
                if ((el.kind != ElementKind.GROUP && el.kind != ElementKind.FOLDER && el.kind != ElementKind.FORCE_FIELD) || el.mods.any { it.on }) sceneRepeats = false
                continue
            }
            val checks = drawnChecks(el, n, size)
            val p = if (checks == null) null else divisors.firstOrNull { p ->
                checks.all { it(p) } && same(p) { a, b -> sameElement(a, b, el.id) }
            }
            if (p == null) { sceneRepeats = false; continue }
            element[el.id] = p
            scene = lcm(scene, p)
        }
        if (!sceneRepeats || scene >= n) return Info(n, n, element)
        // the whole frame: the camera, and where the camera shows each element
        val cam = modChecks(doc.camera, n, size) ?: return Info(n, n, element)
        val whole = divisors.firstOrNull { p ->
            p % scene == 0 && cam.all { it(p) } && same(p) { a, b ->
                sameMatrix(a.cameraView, b.cameraView) && near(a.cameraFov, b.cameraFov) && a.doc.camera == b.doc.camera &&
                    a.doc.anchors == b.doc.anchors && element.keys.all { sameMatrix(a.filmedView(it), b.filmedView(it)) } &&
                    a.layered().map { it.id } == b.layered().map { it.id }
            }
        } ?: n
        return Info(n, whole, element)
    }

    private fun lcm(a: Int, b: Int): Int {
        var x = a; var y = b
        while (y != 0) { val r = x % y; x = y; y = r }
        return a / x * b
    }

    private fun near(a: Float, b: Float, tol: Float = 1e-4f) = abs(a - b) <= tol

    private fun sameMatrix(a: Matrix?, b: Matrix?): Boolean {
        if (a == null && b == null) return true
        // (none = unmoved: a view passing through rest is the same as one a rounding error away from it)
        val x = FloatArray(9).also { (a ?: Matrix()).getValues(it) }
        val y = FloatArray(9).also { (b ?: Matrix()).getValues(it) }
        // the moves are in pixels, the rest are factors
        return (0 until 9).all { near(x[it], y[it], if (it == Matrix.MTRANS_X || it == Matrix.MTRANS_Y) 0.02f else 1e-4f) }
    }

    /** Element [id] is in the same place, with the same values, in [a] and [b]. */
    private fun sameElement(a: SceneEval, b: SceneEval, id: String): Boolean {
        val x = a.state(id) ?: return b.state(id) == null
        val y = b.state(id) ?: return false
        return x.el == y.el && a.doc.opacityOf(x.el) == b.doc.opacityOf(y.el) && a.doc.anchors == b.doc.anchors &&
            sameMatrix(x.world, y.world) && sameMatrix(x.felt, y.felt) && sameMatrix(x.motion, y.motion) &&
            near(x.wrapX, y.wrapX, 0.02f) && near(x.hw, y.hw, 0.02f) && near(x.hh, y.hh, 0.02f) && x.pan == y.pan &&
            near(x.depth, y.depth) && near(x.fade, y.fade)
    }

    /** What must hold for period p besides the element's place; null = it never repeats. */
    private fun drawnChecks(el: Element, n: Int, size: Int): List<(Int) -> Boolean>? {
        if (el.kind != ElementKind.STICKER && el.kind != ElementKind.TEXT && el.kind != ElementKind.SHAPE) return null
        if (el.parentBone != null || el.sheet.active || el.art?.let { com.subspace.stickerlab.art.ArtPictures.changes(it) } == true || FrameRenderer.textMods(el).isNotEmpty()) return null
        if (el.motion.on && "bones" in el.motion.components() && el.motion.isOn("bones")) return null
        return modChecks(el, n, size)
    }

    private fun modChecks(el: Element, n: Int, size: Int): List<(Int) -> Boolean>? {
        val out = ArrayList<(Int) -> Boolean>()
        for (m in el.mods) {
            if (!m.on || m.opacity <= 0f) continue
            // (a rhythm, a moving gradient, and the later settings: not worked out)
            if (com.subspace.stickerlab.data.SharedFx.used(m) || com.subspace.stickerlab.data.ExtraSpecs.used(m)) return null
            if (m.anchor.mode != AnchorMode.DEFAULT || !m.timing.isLinear || m.cutElement != null) return null
            if (m.type == ModType.NODE_FX) { out += nodeCheck(m, n, size) ?: return null; continue }
            // a flowing gradient fill moves on its own
            val flow = if (BorderFill.on(m)) abs(m.i("flow")) else 0
            if (flow != 0) out += { p -> (flow.toLong() * p) % n == 0L }
            val speed = if (m.spec.param("speed") != null) abs(m.i("speed")) else 0
            if (speed == 0) { if (holds(m, TIMELESS)) continue else return null }
            if (!holds(m, LOOPING_WITH)) return null
            out += { p -> (speed.toLong() * p) % n == 0L }
            if (m.type == ModType.SPARKLES) {
                // their orbit and their color cycle run over the whole loop
                val orbit = abs(m.i("orbit"))
                if (orbit != 0) out += { p -> (orbit.toLong() * p) % n == 0L }
                if (m.p("rainbow") > 0.5f) out += { p -> p % n == 0 }
            }
        }
        return out
    }

    /**
     * A Node effect repeats when the values its graph works out once per frame do: everything that
     * depends on time goes through them. Graphs that read other pictures or live data never count.
     */
    private fun nodeCheck(m: VisualMod, n: Int, size: Int): ((Int) -> Boolean)? {
        val g = m.graph ?: NodeDefaults.graph
        val plan = NodePlans.of(g, m)
        val ir = plan.ir
        if (plan.grabs.isNotEmpty() || plan.stages.any { it is NodeStage.Stack }) return null
        if (ir.inputs.any { it is InSrc.Data } || ir.images.any { it is ImgSrc.Grab || it is ImgSrc.Buffer || (it is ImgSrc.Depth && it.of != ImgSrc.Depth.ROUND) }) return null
        val s = size.toFloat()
        fun inputs(t: Float, iter: Float, iters: Float) = FloatArray(ir.inputs.size) { i ->
            when (val src = ir.inputs[i]) {
                is InSrc.Motion -> motionMatrix(g.node(src.node)?.motion, t, s, s / 2, s / 2, s)[src.i]
                is InSrc.Builtin -> when (src.b) {
                    NodeBuiltin.TIME -> t
                    NodeBuiltin.ITER -> iter
                    NodeBuiltin.ITERS -> iters
                    // the element's place and size: the same when its matrices are
                    else -> s / 2
                }
                is InSrc.Param -> m.params[src.key] ?: src.def
                is InSrc.ColorCh -> src.ch.toFloat() + (m.colors[src.key] ?: src.def)
                else -> 0f
            }
        }
        // only the values the drawing reads: steps on the way (3 × time) need not repeat
        val read = LinkedHashSet<Int>()
        for (i in 0 until ir.size) if (ir.vary[i]) read += ir.args[i].toList()
        fun all(v: V) { for (k in 0 until 4) read += v[k] }
        all(plan.out)
        for (st in plan.stages) when (st) {
            is NodeStage.Field -> all(st.v)
            is NodeStage.Blur -> { read += st.rx; read += st.ry }
            is NodeStage.Shader -> for (u in st.unis) read += u.idx.toList()
            is NodeStage.Stack -> {}
        }
        if (plan.depth >= 0) read += plan.depth
        if (plan.repeat >= 0) read += plan.repeat
        val used = read.filter { !ir.vary[it] }.toIntArray()
        val values = List(n) { f ->
            val t = f / n.toFloat()
            val vals = FloatArray(ir.size)
            val tup = arrayOfNulls<FloatArray>(ir.size)
            plan.uniformPass(inputs(t, 0f, 1f), vals, tup)
            val passes = if (plan.repeat >= 0) Math.round(vals[plan.repeat]).coerceIn(1, NodeEnv.MAX_PASSES) else 1
            List(passes) { k ->
                if (plan.repeat >= 0) plan.uniformPass(inputs(t, k.toFloat(), passes.toFloat()), vals, tup)
                FloatArray(used.size) { vals[used[it]] }
            }
        }
        return { p ->
            (0 until n).all { f ->
                val a = values[f]; val b = values[(f + p) % n]
                a.size == b.size && a.indices.all { k -> a[k].indices.all { i -> abs(a[k][i] - b[k][i]) <= 1e-4f * maxOf(1f, abs(a[k][i])) } }
            }
        }
    }
}
