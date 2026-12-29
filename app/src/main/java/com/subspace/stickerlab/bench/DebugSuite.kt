package com.subspace.stickerlab.bench

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.subspace.stickerlab.anim.EffectDrives
import com.subspace.stickerlab.anim.FrameRenderer
import com.subspace.stickerlab.anim.GpuFast
import com.subspace.stickerlab.anim.GpuFx
import com.subspace.stickerlab.anim.LayerCache
import com.subspace.stickerlab.anim.LayerHistory
import com.subspace.stickerlab.anim.MeshWeights
import com.subspace.stickerlab.anim.NodeCpu
import com.subspace.stickerlab.anim.NodeGpu
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.NodePlans
import com.subspace.stickerlab.anim.NodeThumbs
import com.subspace.stickerlab.anim.NodeViews
import com.subspace.stickerlab.anim.ShaderChain
import com.subspace.stickerlab.anim.ImagePrep
import com.subspace.stickerlab.anim.ImageSource
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.BoneAnim
import com.subspace.stickerlab.data.DraftPreview
import com.subspace.stickerlab.data.Drivers
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.Grabs
import com.subspace.stickerlab.data.KeySettings
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectSpecs
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.ShapeSpecs
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.ValueDriver
import com.subspace.stickerlab.data.Effect

/**
 * The checks and benchmarks of Settings → Debug: they run on the device, through the graphics chip
 * (which the unit tests do not have), and give lines of text to send back. Scenes are made here;
 * only the project benchmark ([projectBenchmarks]) reads the user's projects.
 */
/** [rounds]: how often a comparison is timed (0 in tests, which only look at the pictures). */
class DebugSuite(internal val size: Int = 400, internal val rounds: Int = 10) {
    /** A step (of 255) that is plainly visible: what an approximate path may only have in a few pixels. */
    private val CLEARLY = 24

    enum class Status { PASS, FAIL, SKIP, INFO }

    /** [picture]: what there is to look at besides the text ([Worst.sheet]). */
    class Result(val status: Status, val detail: String, val picture: Bitmap? = null)

    /** One line of the list: [run] on a background thread. */
    class Case(val name: String, val run: () -> Result)

    internal val frames = 12

    // ---- scenes ----------------------------------------------------------------------------

    internal val image: ImageSource by lazy {
        val b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(230, 90, 60); c.drawCircle(128f, 128f, 100f, p)
        p.color = Color.rgb(60, 180, 90); c.drawRect(60f, 110f, 196f, 160f, p)
        p.color = Color.rgb(50, 90, 220); c.drawCircle(128f, 80f, 34f, p)
        val prep = ImagePrep.prepare(b, (size * 0.9f).toInt(), KeySettings())
        ImageSource { prep }
    }

    /** The same on a dark ground with bright spots, for the effects of what shines. */
    internal val shining: ImageSource by lazy {
        val b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(40, 45, 80); c.drawCircle(128f, 128f, 110f, p)
        p.color = Color.rgb(60, 120, 90); c.drawRect(60f, 110f, 196f, 160f, p)
        p.color = Color.WHITE; c.drawCircle(90f, 75f, 14f, p); c.drawRect(150f, 175f, 175f, 200f, p)
        p.color = Color.rgb(255, 235, 150); c.drawCircle(165f, 90f, 10f, p); c.drawCircle(85f, 185f, 7f, p)
        val prep = ImagePrep.prepare(b, (size * 0.9f).toInt(), KeySettings())
        ImageSource { prep }
    }

    /** [t] as it is compared: Shaped bokeh's shapes large and strong enough to be seen around the spots they come from. */
    internal fun shown(t: EffectType) = Effect.create(t).let { if (t == EffectType.SHAPED_BOKEH) it.copy(params = it.params + ("size" to 1f) + ("amount" to 1f) + ("threshold" to 0.3f)) else it }

    internal fun shape(id: String, x: Float, mods: List<Effect> = emptyList(), visible: Boolean = true, y: Float = 0.5f, sz: Float = 0.3f, motion: MotionSettings = MotionSettings()) = Element(
        id = id, kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()),
        transform = Transform(x = x, y = y, size = sz), mods = mods, visible = visible, motion = motion,
    )

    internal fun doc(vararg els: Element, camera: List<Effect> = emptyList()) = Migration.upgrade(
        AnimDoc(version = Migration.VERSION, elements = els.toList()).let { d -> d.copy(camera = d.camera.copy(mods = camera)) },
    )

    internal fun nodeFx(g: NodeGraph, params: Map<String, Float> = emptyMap()) =
        Effect.create(EffectType.NODE_FX).copy(graph = g, params = params, colors = emptyMap(), blend = ModBlend.REPLACE)

    private fun store(below: Boolean = false, name: String = "G") = nodeFx(
        NodeGraph(listOf(GNode("s", Grabs.STORE, ref = name), GNode("o", NodeLib.OUTPUT))),
        if (below) mapOf("s.below" to 1f) else emptyMap(),
    )

    private fun read(name: String = "G") = nodeFx(
        NodeGraph(listOf(GNode("r", Grabs.READ, ref = name), GNode("o", NodeLib.OUTPUT)), listOf(GLink("r", "color", "o", "color"))),
    )

    private fun setFx(name: String = "G") = Effect.create(EffectType.GRAB_PASS).copy(text = name)

    private fun getFx(name: String = "G") = Effect.create(EffectType.GRAB_PASS).copy(text = name, params = mapOf(Grabs.MODE to 1f))

    internal fun stacked(vararg mods: Effect) = nodeFx(
        NodeGraph(
            listOf(GNode("e", "element"), GNode("x", NodeLib.EFFECTS, mods = mods.toList()), GNode("o", NodeLib.OUTPUT)),
            listOf(GLink("e", "image", "x", "image"), GLink("x", "image", "o", "color")),
        ),
    )

    // ---- drawing and comparing -------------------------------------------------------------

    internal fun fresh() { LayerCache.clear(); LayerHistory.clear() }

    internal fun renderer(gpu: Boolean, keep: Boolean = false, size: Int = this.size) = FrameRenderer(size, allowGpu = gpu, keepLayers = keep)

    private fun pixels(b: Bitmap): IntArray {
        val soft = if (b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b
        return IntArray(size * size).also { soft.getPixels(it, 0, size, 0, 0, size, size) }
    }

    private fun shot(d: AnimDoc, gpu: Boolean, index: Int = 0): IntArray {
        fresh()
        return pixels(renderer(gpu).render(image, d, index, frames))
    }

    /** Share (%) of the pixels that differ by more than [tol] levels in any channel. */
    private fun differ(a: IntArray, b: IntArray, tol: Int = 24): Float {
        var n = 0
        for (k in a.indices) {
            val x = a[k]; val y = b[k]
            if (x == y) continue
            var m = 0
            var s = 0
            while (s <= 24) { m = maxOf(m, kotlin.math.abs(((x ushr s) and 255) - ((y ushr s) and 255))); s += 8 }
            if (m > tol) n++
        }
        return n * 100f / a.size
    }

    private fun alpha(px: IntArray, x: Float, y: Float = 0.5f) = px[(y * size).toInt() * size + (x * size).toInt()] ushr 24

    private fun pct(v: Float) = "%.2f%%".format(v)

    private fun check(ok: Boolean, detail: String, seen: Worst? = null) =
        Result(if (ok) Status.PASS else Status.FAIL, detail + seen?.note().orEmpty(), seen?.sheet())

    /** A check on both paths: the CPU's answer, and the GPU's when there is one. */
    private fun both(body: (gpu: Boolean) -> Pair<Boolean, String>): Result {
        val cpu = body(false)
        if (!GpuFx.available) return Result(if (cpu.first) Status.SKIP else Status.FAIL, "CPU: ${cpu.second}; no GPU here")
        val gpu = body(true)
        // a failure inside switches the GPU off: then what was drawn came from the CPU
        if (!GpuFx.available) return Result(Status.FAIL, "the GPU failed: ${GpuFx.failReason}")
        return check(cpu.first && gpu.first, "GPU: ${gpu.second} | CPU: ${cpu.second}")
    }

    /** The GPU's picture against the CPU's (the two differ a little on edges). */
    private fun paths(d: AnimDoc, limit: Float = 3f): Result {
        if (!GpuFx.available) return Result(Status.SKIP, "no GPU here")
        var worst = 0f
        val seen = Worst("GPU", "CPU")
        for (i in intArrayOf(0, 5)) {
            val a = shot(d, true, i); val b = shot(d, false, i)
            worst = maxOf(worst, differ(a, b, 40)); seen.offer(a, b, size)
        }
        if (!GpuFx.available) return Result(Status.FAIL, "the GPU failed: ${GpuFx.failReason}")
        return check(worst <= limit, "GPU vs CPU differ in ${pct(worst)} of the pixels (allowed ${pct(limit)})", seen)
    }

    /** Where the shape at x = 0.25 must show, and x = 0.75 must be empty. */
    private fun grabShows(d: AnimDoc) = both { gpu ->
        val px = shot(d, gpu)
        val here = alpha(px, 0.25f); val there = alpha(px, 0.75f)
        (here > 200 && there < 20) to "shape $here (>200), elsewhere $there (<20)"
    }

    /** The editor's renderer over several loops: does the grabbed shape ever vanish or change? */
    private fun steady(d: AnimDoc, drag: Boolean = false) = both { gpu ->
        fresh()
        val r = renderer(gpu, keep = true)
        var missing = 0; var worst = 0f; var total = 0
        for (loop in 0 until 4) for (i in 0 until frames) {
            val now = if (!drag) d else d.updateElement("a") { it.copy(transform = it.transform.copy(rotation = (loop * frames + i) * 3f)) }
            val px = pixels(r.render(image, now, i, frames))
            if (alpha(px, 0.25f) <= 200) missing++
            if (i % 4 == 0) worst = maxOf(worst, differ(px, pixels(FrameRenderer(size, allowGpu = false).render(image, now, i, frames)), 40))
            total++
        }
        (missing == 0 && worst <= 3f) to "$missing of $total frames without the shape, worst difference ${pct(worst)}"
    }

    /** Every blend mode of [type] in an Effects node against the same effect on the element. */
    private fun stackBlends(type: EffectType, afterAnother: Boolean) = both { gpu ->
        val fx = Effect.create(type).copy(id = "in1")
        val before = if (afterAnother) listOf(Effect.create(EffectType.CHANNEL_SWAP).copy(id = "in0")) else emptyList()
        val wrong = ArrayList<String>()
        val looks = HashSet<Int>()
        val modes = ModBlend.choices(type)
        for (b in modes) {
            val m = fx.copy(blend = b)
            val direct = shot(doc(shape("a", 0.5f, before + m, sz = 0.6f)), gpu)
            val inStack = shot(doc(shape("a", 0.5f, listOf(stacked(*(before + m).toTypedArray())), sz = 0.6f)), gpu)
            looks += direct.contentHashCode()
            val d = differ(direct, inStack)
            if (d > 1f) wrong += "${b.label} ${pct(d)}"
        }
        (wrong.isEmpty() && looks.size > 2) to
            "${looks.size} different looks of ${modes.size} modes" + if (wrong.isEmpty()) ", stack = element" else ", stack differs: ${wrong.joinToString()}"
    }

    /** One net worked out both ways: how far they are apart, and how long each takes. */
    private fun gridPhysics(): Result {
        val sys = BoneSystem(listOf(Joint("a", 0f, 0.14f), Joint("b", 0f, 0f), Joint("c", 0f, -0.14f)), listOf(Bone("1", "a", "b"), Bone("2", "b", "c")))
        val bones = Effect.create(EffectType.BEND).let { it.copy(params = it.params + ("physics" to 1f)) }
        val d = doc(shape("a", 0.5f, listOf(bones), sz = 0.6f, motion = MotionSettings().added("bounce")).copy(boneSystem = sys))
        val px = size.toFloat()
        fun state(t: Float) = com.subspace.stickerlab.anim.SceneEval(d, t, px.toInt(), image).state("a")!!
        val st = state(0f)
        val net = com.subspace.stickerlab.anim.GridPhysics.model(st, st.el.mods.first { it.type == EffectType.BEND }, com.subspace.stickerlab.anim.BoneSkin.plan(st, px), px) ?: return Result(Status.FAIL, "no net")
        val n = com.subspace.stickerlab.anim.Jiggle.N; val rest = Array(net.nb) { FloatArray(n) }
        val drive = com.subspace.stickerlab.anim.GridPhysics.drive(net, List(n) { state(it / n.toFloat()).felt }, px, 1f, rest, rest)
        val t0 = System.nanoTime(); val slow = com.subspace.stickerlab.anim.GridRun.record(net, drive); val t1 = System.nanoTime()
        com.subspace.stickerlab.anim.GridGpu.record(net, drive)
        val t2 = System.nanoTime(); val fast = com.subspace.stickerlab.anim.GridGpu.record(net, drive); val t3 = System.nanoTime()
        val cpu = "processor %.0f ms".format((t1 - t0) / 1e6)
        if (fast == null) return Result(if (GpuFx.available) Status.FAIL else Status.SKIP, "not on the graphics chip: ${com.subspace.stickerlab.anim.GridGpu.why ?: "off"}; $cpu")
        val off = slow.indices.maxOf { kotlin.math.abs(slow[it] - fast[it]) }
        return Result(if (off < 0.003f) Status.PASS else Status.FAIL, "${net.n} points: graphics chip %.0f ms, $cpu, apart %.5f of the frame".format((t3 - t2) / 1e6, off))
    }

    // ---- the test rows ---------------------------------------------------------------------

    fun tests(): List<Case> {
        val a = 0.25f
        return listOf(
            Case("Graphics chip in use") {
                if (!GpuFx.enabled) Result(Status.SKIP, "GPU rendering is off in Settings")
                else if (!GpuFx.available) Result(Status.SKIP, "not available: ${GpuFx.failReason ?: "no GPU"}")
                else Result(Status.PASS, "kept layers: ${LayerCache.available}")
            },
            Case("Grid physics: graphics chip = processor") { gridPhysics() },
            Case("Plain scene: GPU = CPU") { paths(doc(shape("a", a), shape("b", 0.75f))) },
            Case("Sticker with blur and glow: GPU = CPU") {
                paths(doc(Element(id = "s", kind = ElementKind.IMAGE, mods = listOf(Effect.create(EffectType.BLUR), Effect.create(EffectType.GLOW)))), limit = 8f)
            },
            Case("Grab: camera reads a shown shape") { grabShows(doc(shape("a", a, listOf(store())), shape("b", 0.75f), camera = listOf(read()))) },
            Case("Grab: camera reads a hidden shape") { grabShows(doc(shape("a", a, listOf(store()), visible = false), shape("b", 0.75f), camera = listOf(read()))) },
            Case("Grab effect: Set and Get") { grabShows(doc(shape("a", a, listOf(setFx())), shape("b", 0.75f), camera = listOf(getFx()))) },
            Case("Grab effect to node, node to effect") {
                val one = grabShows(doc(shape("a", a, listOf(setFx())), shape("b", 0.75f), camera = listOf(read())))
                val two = grabShows(doc(shape("a", a, listOf(store())), shape("b", 0.75f), camera = listOf(getFx())))
                Result(if (one.status == Status.FAIL || two.status == Status.FAIL) Status.FAIL else one.status, "${one.detail} || ${two.detail}")
            },
            Case("Grab: with the layers below") {
                val d = doc(shape("u", 0.75f), shape("a", a, listOf(store(below = true))), camera = listOf(read()))
                both { gpu -> val px = shot(d, gpu); (alpha(px, a) > 200 && alpha(px, 0.75f) > 200) to "element ${alpha(px, a)}, layer below ${alpha(px, 0.75f)}" }
            },
            Case("Grab: two readers of one picture") {
                val d = doc(shape("a", a, listOf(store()), visible = false), shape("r1", 0.75f, listOf(read())), shape("r2", 0.5f, listOf(read()), y = 0.2f))
                both { gpu -> val px = shot(d, gpu); (alpha(px, a) > 200) to "the picture where it was: ${alpha(px, a)}" }
            },
            Case("Grab: steady while playing") { steady(doc(shape("a", a, listOf(store())), camera = listOf(read()))) },
            Case("Grab: steady with effects after the reader") {
                steady(doc(shape("a", a, listOf(store())), camera = listOf(read(), Effect.create(EffectType.BLUR).copy(params = mapOf("amount" to 0.1f)))))
            },
            Case("Grab: steady while dragging the shape") { steady(doc(shape("a", a, listOf(store())), camera = listOf(read())), drag = true) },
            Case("Blend modes: channel swap in an Effects node") { stackBlends(EffectType.CHANNEL_SWAP, afterAnother = false) },
            Case("Blend modes: glow in an Effects node") { stackBlends(EffectType.GLOW, afterAnother = false) },
            Case("Blend modes: glow second in the stack") { stackBlends(EffectType.GLOW, afterAnother = true) },
        )
    }

    // ---- benchmarks ------------------------------------------------------------------------

    private fun ms(nanos: Long, n: Int) = nanos / 1e6 / n

    private fun loop(r: FrameRenderer, d: AnimDoc, n: Int = frames): Double {
        val t0 = System.nanoTime()
        for (i in 0 until n) r.render(image, d, i, frames)
        return ms(System.nanoTime() - t0, n)
    }

    /** One scene: ms per frame on the GPU with nothing kept, as the editor plays it, and on the CPU. */
    private fun bench(name: String, d: AnimDoc) = Case(name) {
        fresh()
        val gpu = if (!GpuFx.available) null else {
            val r = renderer(true)
            r.render(image, d, 0, frames) // shaders are prepared on the first frame
            loop(r, d)
        }
        fresh()
        val editor = if (!GpuFx.available) null else {
            val r = renderer(true, keep = true)
            loop(r, d); loop(r, d)
            loop(r, d)
        }
        fresh()
        val cpu = loop(renderer(false), d, 3)
        fun f(v: Double?) = v?.let { "%.1f".format(it) } ?: "–"
        Result(Status.INFO, "GPU ${f(gpu)} · editor ${f(editor)} · CPU ${f(cpu)} ms/frame")
    }

    fun benchmarks(): List<Case> {
        val move = MotionSettings(wobble = Fx(true, 0.5f, 2), spin = Fx(true, 0.3f, 1))
        fun three(mods: List<Effect> = emptyList()) = arrayOf(
            shape("a", 0.25f, mods, motion = move), shape("b", 0.75f, motion = move), shape("c", 0.5f, y = 0.25f, motion = move),
        )
        val st = Element(id = "s", kind = ElementKind.IMAGE, motion = move)
        return listOf(
            bench("3 moving shapes", doc(*three())),
            bench("Sticker, blur + glow + shadow", doc(st.copy(mods = listOf(Effect.create(EffectType.BLUR), Effect.create(EffectType.GLOW), Effect.create(EffectType.SHADOW))))),
            bench("Sticker, default node effect", doc(st.copy(mods = listOf(Effect.create(EffectType.NODE_FX))))),
            bench("Sticker, effect stack of 2 with blend", doc(st.copy(mods = listOf(stacked(Effect.create(EffectType.GLOW).copy(blend = ModBlend.ADD), Effect.create(EffectType.CHANNEL_SWAP)))))),
            bench("No grab (baseline for the next three)", doc(*three())),
            bench("Grab of a shown shape (copied)", doc(*three(listOf(store())), camera = listOf(read()))),
            bench("Grab of a hidden shape (drawn apart)", doc(shape("h", 0.25f, listOf(store()), visible = false, motion = move), *three(), camera = listOf(read()))),
            bench("Grab with layers below", doc(shape("u", 0.5f, sz = 0.8f, motion = move), *three(listOf(store(below = true))), camera = listOf(read()))),
        )
    }

    // ---- the renderer's shortcuts: with and without ----------------------------------------

    /** Nanoseconds as ms with one digit. */
    private fun f1(v: Double) = "%.1f".format(v)

    /**
     * One shortcut of the renderer ([switch] turns it on and off): the frames of [d] must look the
     * same either way; the time per frame of both (the best of ten rounds, taken in turns). [grain]:
     * its random parts fall elsewhere (the GPU's noise is another one), so the average color is compared.
     * [bySight]: judged like an approximate path (a blur of a smaller picture is rounded a few steps differently).
     */
    private fun shortcut(name: String, d: AnimDoc, gpu: Boolean = true, exact: Boolean = false, px: Int = size, limit: Float = 0.05f, tol: Int = 2, onScreen: Boolean = false, rest: Boolean = true, approximate: Boolean = false, bySight: Boolean = false, grain: Boolean = false,
        pic: ImageSource? = null, after: () -> Unit = {}, switch: (Boolean) -> Unit) = Case(name) {
        val image = pic ?: image
        if (gpu && !GpuFx.available) return@Case Result(Status.SKIP, "no GPU here")
        fresh()
        try {
            val rs = listOf(false, true).associateWith { FrameRenderer(px, allowGpu = gpu, exact = exact, onScreen = onScreen) }
            fun draw(on: Boolean, i: Int): IntArray {
                switch(on)
                val b = rs.getValue(on).render(image, d, i, frames).let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
                return IntArray(px * px).also { b.getPixels(it, 0, px, 0, 0, px, px) }
            }
            var worst = 0f; var shown = 0
            val seen = Worst(); var tone = 0f
            for (i in intArrayOf(0, 5, 9)) {
                val a = draw(false, i); val b = draw(true, i)
                if (grain) tone = maxOf(tone, toneOff(a, b))
                worst = maxOf(worst, differ(a, b, tol)); seen.offer(a, b, px); shown = maxOf(shown, b.count { (it ushr 24) > 20 })
            }
            val best = DoubleArray(2) { if (rounds > 0) Double.MAX_VALUE else 0.0 }
            val n = if (gpu) frames else 3
            // in turns, each side first as often as the other: the phone speeds up and gets warm while it draws
            repeat(if (gpu) rounds else minOf(rounds, 4)) { r -> for (on in if (r % 2 == 0) listOf(false, true) else listOf(true, false)) { switch(on); val k = if (on) 1 else 0; best[k] = minOf(best[k], loop(rs.getValue(on), d, n)) } }
            if (gpu && !GpuFx.available) return@Case Result(Status.FAIL, "the GPU failed: ${GpuFx.failReason}")
            // an approximate path is judged by what can be seen: few pixels far off (it is for the editor only)
            val same = if (grain) tone <= 3f else if (approximate || bySight) seen.share(CLEARLY) <= 0.5f else worst <= limit
            check(same && shown > 0, (if (approximate) "approximate: " else "") + "without ${f1(best[0])}, with ${f1(best[1])} ms/frame; ${pct(worst)} of the pixels differ" + (if (grain) " (its random parts fall elsewhere), the average color by ${f1(tone.toDouble())} of 255" else "") + if (shown == 0) "; NOTHING DRAWN" else "", seen)
        } finally { switch(rest); after() }
    }

    /** How far apart the average colors of two frames are (premultiplied, the channel furthest off, 0..255). */
    private fun toneOff(a: IntArray, b: IntArray): Float {
        val sum = LongArray(4)
        for ((px, sign) in listOf(a to 1, b to -1)) for (v in px) {
            val al = v ushr 24; sum[0] += (sign * al).toLong()
            for (k in 1..3) sum[k] += (sign * (((v shr (24 - 8 * k)) and 255) * al / 255)).toLong()
        }
        return sum.maxOf { kotlin.math.abs(it) } / a.size.toFloat()
    }

    /**
     * The newest effects and nodes on the GPU against the CPU: every option of the settings that got
     * new ones (the shapes of dot and screen effects, the wipes), the gradient borders and the
     * buffer / Trail / Displace / element nodes. A row fails when some option's two pictures differ.
     */
    fun newFeatures(): List<Case> {
        fun image(mod: Effect) = doc(Element(id = "s", kind = ElementKind.IMAGE, motion = MotionSettings(wobble = Fx(true, 0.5f, 2)), mods = listOf(mod)))

        /** Each value of the settings [keys] of [type] in turn (a number: its ends), the others as they start. */
        fun options(type: EffectType, vararg keys: String, base: Map<String, Float> = emptyMap(), limit: Float = 6f) = Case("GPU = CPU: " + EffectSpecs.spec(type).label) {
            if (!GpuFx.available) return@Case Result(Status.SKIP, "no GPU here")
            val spec = EffectSpecs.spec(type)
            val tries = keys.mapNotNull(spec::param).flatMap { p ->
                if (p.options.isEmpty()) listOf(p to p.min, p to p.max) else p.options.indices.map { p to it.toFloat() }
            }
            var worst = 0f; var bad: Result? = null
            val wrong = ArrayList<String>()
            for ((p, value) in tries) {
                val r = paths(image(Effect.create(type).let { it.copy(params = it.params + base + (p.key to value)) }), limit = limit)
                if (r.status != Status.FAIL) continue
                wrong += p.label + " " + (p.options.getOrNull(value.toInt()) ?: value.toString())
                val share = Regex("in ([0-9.,]+)%").find(r.detail)?.groupValues?.get(1)?.replace(',', '.')?.toFloatOrNull() ?: 100f
                if (share >= worst) { worst = share; bad = r }
            }
            if (wrong.isEmpty()) Result(Status.PASS, "${tries.size} options the same")
            else Result(Status.FAIL, "${wrong.size} of ${tries.size} differ: ${wrong.joinToString()} || worst: ${bad?.detail}", bad?.picture)
        }

        fun node(name: String, nodes: List<GNode>, links: List<GLink>, params: Map<String, Float> = emptyMap()) = Case("GPU = CPU: $name") {
            val g = NodeGraph(nodes + GNode("o", NodeLib.OUTPUT), links)
            paths(image(nodeFx(g, params).copy(clip = false)), limit = 6f)
        }

        val element = GNode("e", "element")
        // many slices, each with room for the camera: drawn in pieces ([com.subspace.stickerlab.anim.NodePool.PIECE_BYTES])
        val slices = nodeFx(NodeGraph(listOf(element, GNode("g", "gradient"), GNode("o", NodeLib.OUTPUT)), listOf(GLink("e", "color", "o", "color"), GLink("g", "fac", "o", "depth"))), mapOf("o.layers" to 32f)).copy(clip = false)
        val deep = AnimDoc(
            version = 2, camera = Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA, lens = mapOf("fov" to 0.8f, "panX" to 0.12f, "spread" to 0.3f)),
            elements = List(3) { k -> Element(id = "d$k", kind = ElementKind.IMAGE, motion = MotionSettings(wobble = Fx(true, 0.5f, 2)), mods = listOf(slices.copy(id = "sl$k"))) },
        )
        return listOf(
            Case("GPU = CPU: Depth per pixel, 3 elements in slices") { paths(deep, limit = 6f) },
            options(EffectType.HALFTONE, "kind", "grid"),
            options(EffectType.DOT_MATRIX, "shape"),
            options(EffectType.DITHER, "matrix"),
            options(EffectType.CROSSHATCH, "angle", "weight"),
            // (its cells are random, each renderer has its own)
            options(EffectType.STAINED_GLASS, "kind", limit = 25f),
            options(EffectType.CIRCLE_WIPE, "shape"),
            options(EffectType.TILE_POP, "shape", "order"),
            options(EffectType.CLOCK_WIPE, "way", "start"),
            options(EffectType.BLINDS, "dir"),
            options(EffectType.BARN_DOORS, "dir"),
            options(EffectType.DISPLACE, "pattern", "angle"),
            options(EffectType.valueOf("BORDER_LINE"), "fill", base = mapOf("size" to 0.8f, "flow" to 1f)),
            options(EffectType.valueOf("BORDER_DOTS"), "fill", base = mapOf("size" to 0.8f)),
            options(EffectType.valueOf("BORDER_VIG_SOFT"), "fill"),
            node(
                "Trail node", listOf(element, GNode("t", NodeLib.TRAIL)),
                listOf(GLink("e", "image", "t", "image"), GLink("t", "color", "o", "color")), mapOf("t.grow" to 0.05f, "t.blur" to 0.02f),
            ),
            node(
                "Buffer write and read", listOf(element, GNode("r", NodeLib.BUFFER_READ, ref = "B"), GNode("m", "alpha_over"), GNode("w", NodeLib.BUFFER_WRITE, ref = "B")),
                listOf(GLink("r", "color", "m", "bg"), GLink("e", "color", "m", "fg"), GLink("m", "color", "w", "image"), GLink("r", "color", "o", "color")),
            ),
            node("Displace node, color", listOf(element, GNode("d", NodeLib.DISPLACE)), listOf(GLink("e", "image", "d", "image"), GLink("e", "image", "d", "map"), GLink("d", "color", "o", "color"))),
            node("Displace node, slope", listOf(element, GNode("d", NodeLib.DISPLACE)), listOf(GLink("e", "image", "d", "image"), GLink("e", "image", "d", "map"), GLink("d", "color", "o", "color")), mapOf("d.kind" to 1f)),
            // (a map that reads no image is a stage of its own that draws nothing)
            node(
                "Displace node, noise map", listOf(element, GNode("n", "noise"), GNode("d", NodeLib.DISPLACE)),
                listOf(GLink("e", "image", "d", "image"), GLink("n", "color", "d", "map"), GLink("d", "image", "o", "color")), mapOf("d.x" to 0.4f, "d.y" to 0.4f),
            ),
            node("Texture node, blurred", listOf(GNode("n", "noise"), GNode("b", "blur")), listOf(GLink("n", "color", "b", "image"), GLink("b", "image", "o", "color"))),
        )
    }

    /**
     * The effects drawn by chains of shaders with "faster, slightly different" ([GpuChains],
     * [com.subspace.stickerlab.anim.GpuPassesEdges]) against the CPU, and some materials against
     * their surface worked out at each pixel.
     */
    fun gpuEffects(): List<Case> {
        val near = GpuFast.approximate
        val move = MotionSettings(wobble = Fx(true, 0.5f, 2), spin = Fx(true, 0.3f, 1))
        // these have no random parts, or the CPU's own
        val exact = listOf(
            EffectType.INFLATE, EffectType.GOOEY, EffectType.MORPH_SHAPE, EffectType.ANAMORPHIC, EffectType.OSCILLOSCOPE, EffectType.E_INK, EffectType.INTERLACE, EffectType.PIXEL_OUTLINE, EffectType.NEON_TUBE,
        )
        val grainy = listOf(
            EffectType.SMOLDER, EffectType.SNOW_PILE, EffectType.FRAYED_EDGES, EffectType.STENCIL_SPRAY, EffectType.FLOW_LINES, EffectType.PAPER_LAYERS, EffectType.SHAPED_BOKEH,
            EffectType.CIRCLE_PACK, EffectType.DOWNPOUR, EffectType.SKETCH_LAYERS,
        )
        val materials = listOf(EffectType.GOLD, EffectType.GUMMY, EffectType.PUFFY)
        fun row(t: EffectType, px: Int = size) = shortcut(
            EffectSpecs.spec(t).label + (if (px == size) "" else ", $px px") + if (GpuFast.older(t, px)) " (not used, was slower)" else "", doc(Element(id = "s", kind = ElementKind.IMAGE, motion = move, mods = listOf(shown(t)))),
            px = px, tol = 6, rest = near, approximate = true, grain = t !in exact,
            pic = shining.takeIf { t == EffectType.ANAMORPHIC || t == EffectType.SHAPED_BOKEH }, after = { GpuFast.always = false },
        ) { GpuFast.passes = it; GpuFast.always = it }
        val numbers = Case("Numbers kept in colors") {
            if (!GpuFx.available) return@Case Result(Status.SKIP, "no GPU here")
            val now = com.subspace.stickerlab.anim.GpuChains.numbersOff(false); val whole = com.subspace.stickerlab.anim.GpuChains.numbersOff(true)
            Result(if (now != null && now < 0.01f) Status.PASS else Status.FAIL, "byte by byte: at most $now off, as one number of 24 bits (no longer used): $whole")
        }
        return listOf(numbers) + (exact + grainy + materials).map { row(it) } + listOf(EffectType.GOOEY, EffectType.MORPH_SHAPE, EffectType.SNOW_PILE, EffectType.GOLD, EffectType.GUMMY, EffectType.FRAYED_EDGES, EffectType.STENCIL_SPRAY, EffectType.ANAMORPHIC, EffectType.SHAPED_BOKEH).map { row(it, 1024) }
    }

    /** Element → [mid] nodes in a row → Output; a Repeat node (when [passes] > 1) brightens each pass. */
    private fun passes(mid: List<GNode>, passes: Int, size: Float = 0.6f): AnimDoc {
        val g = NodeGraph(
            nodes = listOf(GNode("e", "element"), GNode("p", "repeat")) + mid + listOf(GNode("c", "bright_contrast"), GNode("o", NodeLib.OUTPUT)),
            links = mid.mapIndexed { i, n -> GLink(if (i == 0) "e" else mid[i - 1].id, "image", n.id, "image") } +
                listOf(GLink(mid.last().id, "image", "c", "color"), GLink("p", "fraction", "c", "bright"), GLink("c", "color", "o", "color")),
        )
        return doc(shape("a", 0.5f, listOf(nodeFx(g, mapOf("p.count" to passes.toFloat()))), sz = size))
    }

    private fun texture(type: String) = doc(shape("a", 0.5f, listOf(nodeFx(NodeGraph(
        listOf(GNode("e", "element"), GNode("n", type), GNode("c", "bright_contrast"), GNode("o", NodeLib.OUTPUT)),
        listOf(GLink("e", "color", "c", "color"), GLink("n", "fac", "c", "bright"), GLink("c", "color", "o", "color")),
    ), mapOf("n.detail" to 6f))), sz = 0.8f))

    /**
     * Effects put on top of a selected image with some already ([LayerHistory.ontoKept]): the loop
     * is drawn as the editor does, once before ([kept]: until its layers are kept), then once with
     * each of [added] on top; the time per frame of those.
     */
    private fun adding(name: String, move: MotionSettings, kept: Boolean, vararg added: EffectType) = Case(name) {
        if (!GpuFx.available || !LayerCache.available) return@Case Result(Status.SKIP, "no kept layers here")
        val before = doc(Element(id = "s", kind = ElementKind.IMAGE, motion = move, mods = listOf(EffectType.OUTLINE, EffectType.RELIGHT, EffectType.BLUR, EffectType.SHADOW).map { Effect.create(it) }))
        val after = added.map { t -> val m = Effect.create(t); before.updateElement("s") { it.copy(mods = it.mods + m) } }
        val focus = LayerHistory.focus
        fun run(on: Boolean): Pair<Double, IntArray> {
            LayerHistory.ontoKept = on
            fresh(); LayerHistory.focus = "s"
            val r = renderer(true, keep = true)
            // (nothing is kept of an element changed a moment ago)
            r.render(image, before, 0, frames); Thread.sleep(LayerHistory.ACTIVE_MS + 50)
            repeat(if (kept) 2 else 1) { loop(r, before) }
            val took = after.sumOf { loop(r, it) } / after.size
            return took to pixels(r.render(image, after.last(), 5, frames))
        }
        try {
            run(false) // shaders are prepared the first time
            val best = DoubleArray(2) { Double.MAX_VALUE }
            val seen = Worst(); var worst = 0f; var shown = 0
            repeat(4) { k ->
                val (a, b) = if (k % 2 == 0) run(false).let { it to run(true) } else run(true).let { run(false) to it }
                best[0] = minOf(best[0], a.first); best[1] = minOf(best[1], b.first)
                worst = maxOf(worst, differ(a.second, b.second, 2)); seen.offer(a.second, b.second, size); shown = maxOf(shown, b.second.count { (it ushr 24) > 20 })
            }
            check(seen.share(CLEARLY) <= 0.5f && shown > 0, "without ${f1(best[0])}, with ${f1(best[1])} ms/frame; ${pct(worst)} of the pixels differ" + if (shown == 0) "; NOTHING DRAWN" else "", seen)
        } finally { LayerHistory.ontoKept = true; LayerHistory.focus = focus; fresh() }
    }

    /** The loop drawn once as after an edit, with nothing kept at first but what [switch] lets it keep; the time per frame. */
    private fun oneLoop(name: String, d: AnimDoc, px: Int = size, rest: Boolean, switch: (Boolean) -> Unit) = Case(name) {
        if (!GpuFx.available || !LayerCache.available) return@Case Result(Status.SKIP, "no kept layers here")
        fun run(on: Boolean): Pair<Double, IntArray> {
            switch(on); fresh()
            val r = renderer(true, keep = true, size = px)
            // (nothing is kept of an element changed a moment ago)
            r.render(image, d, 0, frames); Thread.sleep(LayerHistory.ACTIVE_MS + 50)
            val took = loop(r, d)
            val b = r.render(image, d, 5, frames).let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
            return took to IntArray(px * px).also { b.getPixels(it, 0, px, 0, 0, px, px) }
        }
        try {
            run(false); run(true) // shaders are prepared the first time
            val best = DoubleArray(2) { Double.MAX_VALUE }; var worst = 0f; var shown = 0; val seen = Worst()
            repeat(4) { k ->
                val (a, b) = if (k % 2 == 0) run(false).let { it to run(true) } else run(true).let { run(false) to it }
                best[0] = minOf(best[0], a.first); best[1] = minOf(best[1], b.first)
                worst = maxOf(worst, differ(a.second, b.second, 2)); seen.offer(a.second, b.second, px); shown = maxOf(shown, b.second.count { (it ushr 24) > 20 })
            }
            check(seen.share(CLEARLY) <= 0.5f && shown > 0, "without ${f1(best[0])}, with ${f1(best[1])} ms/frame; ${pct(worst)} of the pixels differ" + if (shown == 0) "; NOTHING DRAWN" else "", seen)
        } finally { switch(rest); fresh() }
    }

    /** The node editor's stills of a graph of [n] nodes in a row: each drawn alone, and all from one run. */
    private fun stills(n: Int) = Case("Node pictures, $n nodes") {
        val nodes = (0 until n).map { GNode("r$it", "bright_contrast") }
        val g = NodeGraph(
            nodes = listOf(GNode("e", "element"), GNode("z", "noise")) + nodes + GNode("o", NodeLib.OUTPUT),
            links = listOf(GLink("e", "color", "r0", "color"), GLink("z", "fac", "r0", "bright")) + (1 until n).map { GLink("r${it - 1}", "color", "r$it", "color") } + GLink("r${n - 1}", "color", "o", "color"),
        )
        val m = nodeFx(g).copy(id = "m")
        val d = doc(shape("a", 0.5f, listOf(m), sz = 0.8f))
        val ids = g.nodes.map { it.id }
        val docs = ids.mapNotNull { NodeThumbs.doc(d, "a", "m", it) }
        val r = FrameRenderer(96)
        fun all(one: Boolean): List<IntArray> {
            val v = NodeViews("m", ids)
            return docs.map { x ->
                val b = if (one) NodeViews.around(v) { r.render(image, x, 0, frames) } else r.render(image, x, 0, frames)
                IntArray(96 * 96).also { b.getPixels(it, 0, 96, 0, 0, 96, 96) }
            }
        }
        val a = all(false); val b = all(true)
        val wrong = a.indices.count { !a[it].contentEquals(b[it]) }
        val best = DoubleArray(2) { Double.MAX_VALUE }
        repeat(3) { for (k in 0..1) { val t0 = System.nanoTime(); all(k == 1); best[k] = minOf(best[k], (System.nanoTime() - t0) / 1e6) } }
        check(wrong == 0, "each alone ${f1(best[0])}, one run ${f1(best[1])} ms for all ${ids.size}; $wrong pictures differ")
    }

    /** What the Draft preview setting saves on [d] and how far its picture is from the full one. */
    private fun draft(name: String, d: AnimDoc) = Case("Draft preview: $name") {
        val low = DraftPreview.of(d)
        val gpu = GpuFx.available
        val off = differ(shot(d, gpu, 5), shot(low, gpu, 5))
        fresh()
        val r = renderer(gpu)
        loop(r, d, 2); loop(r, low, 2)
        val best = DoubleArray(2) { Double.MAX_VALUE }
        repeat(3) { best[0] = minOf(best[0], loop(r, d, 4)); best[1] = minOf(best[1], loop(r, low, 4)) }
        Result(if (low === d) Status.FAIL else Status.INFO, "full ${f1(best[0])}, draft ${f1(best[1])} ms/frame; ${pct(off)} of the pixels look different (${if (gpu) "GPU" else "CPU"})")
    }

    /** Two bones up the image, turned by [deg] and back over the loop. */
    private fun boned(deg: Float, first: Boolean = false) = doc(Element(
        id = "s", kind = ElementKind.IMAGE, mods = listOf(Effect.create(EffectType.GLOW), Effect.create(EffectType.BEND)).let { if (first) it.reversed() else it },
        boneSystem = BoneSystem(
            joints = listOf(Joint("a", 0f, 0.15f), Joint("b", 0f, -0.05f), Joint("c", 0f, -0.25f)),
            bones = listOf(Bone("1", "a", "b"), Bone("2", "b", "c")),
            anim = BoneAnim().withKey("1", 0.1f, deg, 0f).withKey("2", 0.5f, -deg, 0f),
        ),
    ))

    /** [d]'s loop drawn by three threads at once, as playback and exports do: made ready in turn / before it ([GpuFx.early]). */
    private fun together(name: String, d: AnimDoc) = Case(name) {
        if (!GpuFx.available) return@Case Result(Status.SKIP, "no GPU here")
        val rs = List(3) { FrameRenderer(size, onScreen = true) }
        val best = DoubleArray(2) { Double.MAX_VALUE }
        fun loop(): Double {
            val next = java.util.concurrent.atomic.AtomicInteger(0)
            val t0 = System.nanoTime()
            rs.map { r -> kotlin.concurrent.thread { while (true) { val i = next.getAndIncrement(); if (i >= frames * 2) break; r.render(image, d, i % frames, frames) } } }.forEach { it.join() }
            return (System.nanoTime() - t0) / 1e6 / (frames * 2)
        }
        try {
            loop()
            repeat(6) { k -> for (on in if (k % 2 == 0) listOf(false, true) else listOf(true, false)) { GpuFx.early = on; val i = if (on) 1 else 0; best[i] = minOf(best[i], loop()) } }
        } finally { GpuFx.early = false }
        if (!GpuFx.available) return@Case Result(Status.FAIL, "the GPU failed: ${GpuFx.failReason}")
        Result(Status.INFO, "without ${f1(best[0])}, with ${f1(best[1])} ms/frame, three threads")
    }

    /**
     * The first frame of effects not seen since the app started: their shaders are compiled then. As it is, and after
     * [com.subspace.stickerlab.anim.ShaderWarm] drew them. Other effects each time; right after installing it is slowest,
     * as Android keeps compiled shaders until the next update.
     */
    private fun firstFrames() = Case("First frame of an effect") {
        if (!GpuFx.available) return@Case Result(Status.SKIP, "no GPU here")
        val not = setOf(EffectType.BEND, EffectType.NODE_FX, EffectType.SHADER_FX, EffectType.GRAB_PASS, EffectType.BACKGROUND)
        val new = EffectType.entries.filter { !it.isText && it !in not }.shuffled().map { Effect.create(it) }.filter { !com.subspace.stickerlab.anim.ShaderWarm.isDone(it) }.take(if (rounds > 0) 32 else 4)
        fun show(m: Effect) = doc(Element(id = "s", kind = ElementKind.IMAGE, mods = listOf(m)))
        val r = FrameRenderer(size)
        r.render(image, doc(Element(id = "s", kind = ElementKind.IMAGE)), 0, frames)
        fun ms(m: Effect, i: Int): Double { val d = show(m); val t0 = System.nanoTime(); r.render(image, d, i, frames); return (System.nanoTime() - t0) / 1e6 }
        val warm = com.subspace.stickerlab.anim.ShaderWarm()
        // (every second one prepared, in turns, so both kinds see the same phone)
        val took = List(4) { ArrayList<Double>() }
        new.forEachIndexed { k, m ->
            val at = if (k % 2 == 0) 0 else 2
            if (at == 2) warm.draw(image, show(m), m)
            took[at] += ms(m, 1); took[at + 1] += ms(m, 2)
        }
        if (!GpuFx.available) return@Case Result(Status.FAIL, "the GPU failed: ${GpuFx.failReason}")
        Result(Status.INFO, "${new.size / 2} effects each: first frame ${f1(took[0].average())} ms (longest ${f1(took[0].maxOrNull() ?: 0.0)}), the next ${f1(took[1].average())}; prepared: first ${f1(took[2].average())} ms (longest ${f1(took[2].maxOrNull() ?: 0.0)}), the next ${f1(took[3].average())}")
    }

    /** The newer shortcuts, each against the way it was drawn before: same picture, and how much time it saves. */
    fun shortcuts(): List<Case> {
        fun fxNode(vararg t: EffectType) = GNode("x", NodeLib.EFFECTS, mods = t.map { Effect.create(it) })
        fun reuse(on: Boolean) { NodePlans.reusePasses = on }
        val blurs = passes(listOf(GNode("b", "blur"), GNode("b2", "blur")), 6)
        // an effect whose value changes every frame, before one that cannot join the chain
        val wave = Effect.create(EffectType.WAVE)
        val broken = listOf(wave, Effect.create(EffectType.GLOW), Effect.create(EffectType.HUE_CYCLE), Effect.create(EffectType.BLUR), Effect.create(EffectType.SHADOW))
        val move = MotionSettings(wobble = Fx(true, 1f, 2), spin = Fx(true, 0.3f, 1))
        val driven = doc(Element(id = "s", kind = ElementKind.IMAGE, mods = broken)).copy(drivers = listOf(ValueDriver(path = Props.transform("s", "size")), ValueDriver(path = Props.modParam("s", wave.id, EffectDrives.OPACITY.key))))
        val stackG = NodeGraph(
            nodes = listOf(GNode("e", "element"), GNode("n", "noise"), GNode("x", NodeLib.EFFECTS, mods = listOf(Effect.create(EffectType.GLOW).copy(id = "g"))), GNode("o", NodeLib.OUTPUT)),
            links = listOf(GLink("e", "image", "x", "image"), GLink("n", "fac", "x", EffectDrives.Drive("g", EffectDrives.OPACITY.key).sock), GLink("x", "image", "o", "color")),
        )
        return listOf(
            shortcut("Repeat: 2 blurs shared by 6 passes", blurs, switch = ::reuse),
            shortcut("Repeat: glow shared by 6 passes", passes(listOf(fxNode(EffectType.GLOW)), 6), switch = ::reuse),
            shortcut("Repeat: glow and blur stack", passes(listOf(fxNode(EffectType.GLOW, EffectType.BLUR), GNode("b", "blur")), 4), switch = ::reuse),
            shortcut("Repeat: effects read back from the GPU", passes(listOf(fxNode(EffectType.SELF_MOSAIC, EffectType.GLOW)), 3), switch = ::reuse),
            shortcut("Repeat on the CPU", blurs, gpu = false, switch = ::reuse),
            shortcut("Noise without distortion", texture("noise")) { NodePlans.trimZeros = it },
            shortcut("Wave without distortion", texture("wave")) { NodePlans.trimZeros = it },
            shortcut("Nodes on the CPU: several cores", texture("noise"), gpu = false, px = 1024, limit = 0f) { NodeCpu.parallel = it },
            shortcut("Nodes on the CPU: element copied", passes(listOf(GNode("r", "bright_contrast")), 1), gpu = false, limit = 0f) { NodeCpu.texels = it },
            shortcut("Bones: weights kept", boned(12f)) { MeshWeights.on = it },
            shortcut("Exact distortions: chain that breaks", driven, exact = true) { ShaderChain.stopEarly = it },
            shortcut("Curves: kept documents", driven.updateElement("s") { it.copy(motion = move, mods = listOf(Effect.create(EffectType.MOTION_BLUR), wave)) }) { Drivers.keep = it },
            adding("Add an effect to a still sticker", MotionSettings(), true, EffectType.GLOW),
            adding("Add an effect to a moving sticker", move, true, EffectType.WAVE),
            adding("Try three effects one after the other", move, false, EffectType.GLOW, EffectType.WAVE, EffectType.HUE_CYCLE),
            stills(5), stills(25),
            draft("motion blur", doc(Element(id = "s", kind = ElementKind.IMAGE, motion = move, mods = listOf(Effect.create(EffectType.MOTION_BLUR).let { it.copy(params = it.params + ("samples" to 16f)) })))),
            draft("per-pixel Effects node", doc(shape("a", 0.5f, listOf(nodeFx(stackG)), sz = 0.7f))),
        )
    }

    /** The experimental GPU paths ([GpuFast]) one by one, whether or not they are switched on in Settings. */
    fun fastGpu(): List<Case> {
        val fast = GpuFast.on
        val near = GpuFast.approximate
        val move = MotionSettings(wobble = Fx(true, 0.5f, 2), spin = Fx(true, 0.3f, 1))
        fun st(vararg t: EffectType) = doc(Element(id = "s", kind = ElementKind.IMAGE, motion = move, mods = t.map { Effect.create(it) }))
        fun nodes(vararg q: Pair<String, Float>): AnimDoc {
            // four pictures in one stage: the element and three blurs of it (one of another)
            val g = NodeGraph(
                nodes = listOf(GNode("e", "element"), GNode("b1", "blur"), GNode("b2", "blur"), GNode("b3", "blur"), GNode("m1", "mix_color"), GNode("m2", "mix_color"), GNode("m3", "mix_color"), GNode("o", NodeLib.OUTPUT)),
                links = listOf(
                    GLink("e", "image", "b1", "image"), GLink("b1", "image", "b2", "image"), GLink("e", "image", "b3", "image"),
                    GLink("e", "color", "m1", "a"), GLink("b1", "image", "m1", "b"), GLink("m1", "color", "m2", "a"), GLink("b2", "image", "m2", "b"),
                    GLink("m2", "color", "m3", "a"), GLink("b3", "image", "m3", "b"), GLink("m3", "color", "o", "color"),
                ),
            )
            return doc(shape("a", 0.5f, listOf(nodeFx(g, mapOf(*q))), sz = 0.6f))
        }
        val four = nodes("b3.size" to 0.15f, "m1.fac" to 0.5f, "m2.fac" to 0.5f, "m3.fac" to 0.5f)
        // too small for four pictures: past it a stage runs on the CPU, or reads textures
        fun small(on: Boolean) { NodeGpu.maxAtlas = if (on) size else NodeGpu.MAX_ATLAS }
        fun glare(mode: Int) = Effect.create(EffectType.GLARE).let { g -> g.copy(params = g.params + mapOf("mode" to mode.toFloat(), "threshold" to 0.2f, "rot" to 20f)) }.let { g ->
            doc(Element(id = "s", kind = ElementKind.IMAGE, motion = move, mods = listOf(g)), camera = listOf(g.copy(id = "cam")))
        }
        val readers = st(EffectType.SELF_MOSAIC, EffectType.GLOW, EffectType.ASCII_ART)
        val outlined = st(EffectType.GOLD, EffectType.HUE_CYCLE, EffectType.PUFFY, EffectType.RELIGHT)
        // the effects that kept a pass each in a real project
        val ends = st(EffectType.EDGE_TINT, EffectType.BEAUTY_SMOOTH, EffectType.RELIGHT, EffectType.DUOTONE)
        val colors = st(EffectType.HUE_CYCLE, EffectType.POSTERIZE, EffectType.TINT_PULSE, EffectType.ADJUST, EffectType.GRADIENT_MAP, EffectType.INVERT_FLASH).updateElement("s") { e ->
            e.copy(mods = e.mods.filter { it.type != EffectType.TINT_PULSE }.map { if (it.type == EffectType.ADJUST) it.copy(params = it.params + ("contrast" to 0.3f)) else if (it.type == EffectType.GRADIENT_MAP) it.copy(opacity = 0.5f) else it })
        }
        // still effects, then one that moves, on an image that stays in place
        val stillStart = doc(Element(id = "s", kind = ElementKind.IMAGE, mods = listOf(EffectType.OUTLINE, EffectType.GLOW, EffectType.SHADOW, EffectType.WAVE).map { Effect.create(it).let { m -> if (it == EffectType.WAVE) m else m.copy(params = m.params + ("speed" to 0f)) } }))
        val stillNode = four.updateElement("a") { it.copy(mods = listOf(Effect.create(EffectType.OUTLINE), Effect.create(EffectType.WAVE)) + it.mods) }
        // small pictures with effects, each on a layer as big as the frame
        val smallFx = listOf(EffectType.OUTLINE, EffectType.HALFTONE, EffectType.HUE_CYCLE, EffectType.GLOW, EffectType.SHADOW).map { Effect.create(it) }
        val smalls = doc(*Array(6) { k -> shape("p$k", 0.2f + 0.3f * (k % 3), smallFx, y = 0.3f + 0.4f * (k / 3), sz = 0.2f, motion = move) })
        // still effects past the common ones, then one that moves
        val stillAny = doc(Element(id = "s", kind = ElementKind.IMAGE, mods = listOf(EffectType.DUOTONE, EffectType.CMYK_HALFTONE, EffectType.EMBOSS, EffectType.GOLD, EffectType.WAVE).map { t ->
            Effect.create(t).let { m -> if (t == EffectType.WAVE || m.spec.param("speed") == null) m else m.copy(params = m.params + ("speed" to 0f)) }
        }))
        val ringed = doc(Element(id = "s", kind = ElementKind.IMAGE, motion = move, mods = listOf(
            Effect.create(EffectType.OUTLINE).let { it.copy(params = it.params + ("width" to 0.6f)) }, Effect.create(EffectType.GLOW).let { it.copy(params = it.params + ("strength" to it.spec.param("strength")!!.max)) },
        )))
        // a few effects, then a depth that differs from pixel to pixel, seen by a moving camera
        val slices = nodeFx(NodeGraph(listOf(GNode("e", "element"), GNode("g", "gradient"), GNode("o", NodeLib.OUTPUT)), listOf(GLink("e", "color", "o", "color"), GLink("g", "fac", "o", "depth"))), mapOf("o.layers" to 16f)).copy(clip = false)
        val sliced = AnimDoc(
            version = 2, camera = Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA, lens = mapOf("fov" to 0.8f, "panX" to 0.12f, "spread" to 0.3f)),
            elements = listOf(Element(id = "s", kind = ElementKind.IMAGE, motion = move, mods = listOf(EffectType.OUTLINE, EffectType.GLOW, EffectType.HUE_CYCLE, EffectType.WAVE).map { Effect.create(it) } + slices)),
        )
        val unseen = doc(shape("a", 0.5f), *Array(4) { k -> shape("f$k", 0.3f, smallFx).let { it.copy(transform = it.transform.copy(opacity = 0f)) } }, *Array(2) { k -> shape("o$k", 1.6f, listOf(Effect.create(EffectType.HUE_CYCLE))) })
        return listOf(
            shortcut("Colors in one shader: 5 effects", colors, limit = 0.5f, tol = 6, rest = near, approximate = true) { GpuFast.fuse = it },
            shortcut("Colors in one shader, 1024 px", colors, px = 1024, limit = 0.5f, tol = 6, rest = near, approximate = true) { GpuFast.fuse = it },
            shortcut("Four Node effects in one shader", nodesInARow(this), limit = 0.5f, tol = 6, rest = near, approximate = true) { GpuFast.fuse = it },
            shortcut("Four Node effects in one shader, 1024 px", nodesInARow(this), px = 1024, limit = 0.5f, tol = 6, rest = near, approximate = true) { GpuFast.fuse = it },
            shortcut("Effects put on by their own shader", ends, limit = 0.5f, tol = 6, rest = false, approximate = true) { GpuFast.ends = it },
            shortcut("Effects put on by their own shader, 1024 px", ends, px = 1024, limit = 0.5f, tol = 6, rest = false, approximate = true) { GpuFast.ends = it },
            together("Next frame prepared while the chip draws", ends),
            firstFrames(),
            shortcut("One outline search for 3 effects", outlined, limit = 0.5f, tol = 6, rest = near, approximate = true) { GpuFast.share = it },
            shortcut("One outline search, 1024 px", outlined, px = 1024, limit = 0.5f, tol = 6, rest = near, approximate = true) { GpuFast.share = it },
            oneLoop("Still effects drawn once", stillStart, rest = fast) { GpuFast.still = it },
            oneLoop("Still effects drawn once, 1024 px", stillStart, px = 1024, rest = fast) { GpuFast.still = it },
            oneLoop("Node effect over kept pictures", stillNode, rest = fast) { GpuFast.still = it },
            // (with the common ones drawn once in both)
            within("Still effects of every kind drawn once", fast, near) { oneLoop("", stillAny, rest = fast) { GpuFast.still = true; GpuFast.timeless = it } },
            within("Still effects of every kind drawn once, 1024 px", fast, near) { oneLoop("", stillAny, px = 1024, rest = fast) { GpuFast.still = true; GpuFast.timeless = it } },
            shortcut("Outline and strong glow in one pass", ringed, rest = fast, bySight = true) { GpuFast.rings = it },
            shortcut("Outline and strong glow in one pass, 1024 px", ringed, px = 1024, rest = fast, bySight = true) { GpuFast.rings = it },
            shortcut("Depth slices: effects before them drawn once", sliced, rest = fast, bySight = true) { GpuFast.starts = it },
            shortcut("Depth slices: effects before them drawn once, 1024 px", sliced, px = 1024, rest = fast, bySight = true) { GpuFast.starts = it },
            video(512, fast), video(1024, fast),
            shortcut("Frames stay on the GPU", st(EffectType.GLOW), onScreen = true, rest = fast) { GpuFast.frames = it },
            shortcut("Frames stay on the GPU, 1024 px", st(EffectType.GLOW), px = 1024, onScreen = true, rest = fast) { GpuFast.frames = it },
            shortcut("Frame drawn straight into its buffer", st(EffectType.GLOW), rest = fast) { GpuFast.flat = it },
            shortcut("Frame drawn straight into its buffer, camera effect, 1024 px", st(EffectType.GLOW).let { d -> d.copy(camera = d.camera.copy(mods = listOf(Effect.create(EffectType.WAVE)))) }, px = 1024, onScreen = true, rest = fast) { GpuFast.flat = it },
            shortcut("Only where the picture is: 6 small stickers", smalls, limit = 0.5f, rest = fast, bySight = true) { GpuFast.areas = it },
            shortcut("Only where the picture is, 1024 px", smalls, px = 1024, limit = 0.5f, rest = fast, bySight = true) { GpuFast.areas = it },
            shortcut("Only where the picture is: one large image, 1024 px", st(EffectType.OUTLINE, EffectType.HALFTONE, EffectType.GLOW, EffectType.SHADOW), px = 1024, limit = 0.5f, rest = fast, bySight = true) { GpuFast.areas = it },
            oneLoop("Only where the picture is: layers kept", smalls, rest = fast) { GpuFast.areas = it },
            shortcut("Elements that cannot be seen left out", unseen, rest = fast) { GpuFast.cull = it },
            shortcut("Replacing effects: no extra layer", st(EffectType.WAVE, EffectType.HUE_CYCLE, EffectType.BLUR, EffectType.POSTERIZE, EffectType.FISHEYE), rest = fast) { GpuFast.direct = it },
            shortcut("Replacing effects with glow after", st(EffectType.WAVE, EffectType.BLUR, EffectType.GLOW, EffectType.PIXELATE), rest = fast) { GpuFast.direct = it },
            shortcut("Effects read back: no upload", readers, rest = fast) { GpuFast.reads = it },
            shortcut("Effects read back, 1024 px", readers, px = 1024, rest = fast) { GpuFast.reads = it },
            shortcut("Four pictures: textures = atlas", four, limit = 0.5f, tol = 3, rest = near, approximate = true) { small(it); GpuFast.textures = it || near },
            shortcut("Bones inside the frame", boned(12f), limit = 0.5f, tol = 6, rest = false, approximate = true) { GpuFast.sheets = it },
            shortcut("Bones inside the frame, 1024 px", boned(12f), px = 1024, limit = 0.5f, tol = 6, rest = false, approximate = true) { GpuFast.sheets = it },
            shortcut("Bones folded over", boned(75f), limit = 0.5f, tol = 6, rest = false, approximate = true) { GpuFast.sheets = it },
            shortcut("Bones first: straight from the picture", boned(12f, first = true), limit = 2f, tol = 12, rest = fast, approximate = true) { GpuFast.cells = it },
            shortcut("Bones first, 1024 px", boned(12f, first = true), px = 1024, limit = 2f, tol = 12, rest = fast, approximate = true) { GpuFast.cells = it },
            shortcut("Bones after a glow: only what shows", boned(12f), limit = 0.5f, tol = 6, rest = fast, approximate = true) { GpuFast.cells = it },
            shortcut("Glare in one pass: bloom", glare(0), limit = 0.5f, tol = 6, rest = near, approximate = true) { GpuFast.light = it },
            shortcut("Glare in one pass: cross", glare(2), limit = 0.5f, tol = 6, rest = near, approximate = true) { GpuFast.light = it },
            shortcut("Glare in one pass: star", glare(3), limit = 0.5f, tol = 6, rest = near, approximate = true) { GpuFast.light = it },
            shortcut("Glare in one pass: star, 1024 px", glare(3), px = 1024, limit = 0.5f, tol = 6, rest = near, approximate = true) { GpuFast.light = it },
            shortcut("Motion blur in one pass", st(EffectType.MOTION_BLUR), limit = 0.5f, tol = 6, rest = false, approximate = true) { GpuFast.copies = it },
            shortcut("Trail in one pass", st(EffectType.TRAIL), limit = 0.5f, tol = 6, rest = false, approximate = true) { GpuFast.copies = it },
            shortcut("Afterimages in one pass", st(EffectType.AFTERIMAGE), limit = 0.5f, tol = 6, rest = false, approximate = true) { GpuFast.copies = it },
            shortcut("Infinite zoom in one pass", st(EffectType.INFINITE_ZOOM), limit = 0.5f, tol = 6, rest = false, approximate = true) { GpuFast.copies = it },
            shortcut("Water reflection in one pass", st(EffectType.REFLECTION), limit = 0.5f, tol = 6, rest = false, approximate = true) { GpuFast.copies = it },
            shortcut("Water reflection, 1024 px", st(EffectType.REFLECTION), px = 1024, limit = 0.5f, tol = 6, rest = false, approximate = true) { GpuFast.copies = it },
            shortcut("Shadow tendrils on the GPU", st(EffectType.SHADOW_TENDRILS), limit = 0.5f, tol = 6, approximate = true) { GpuFast.tendrils = it },
            shortcut("Shadow tendrils, 1024 px", st(EffectType.SHADOW_TENDRILS), px = 1024, limit = 0.5f, tol = 6, approximate = true) { GpuFast.tendrils = it },
            // where projects differed: after flames
            shortcut("Shadow tendrils after Burning up", st(EffectType.BURNING_UP, EffectType.SHADOW_TENDRILS), limit = 0.5f, tol = 6, approximate = true) { GpuFast.tendrils = it },
            shortcut("Neon edges on the GPU", st(EffectType.NEON_EDGES), limit = 0.5f, tol = 6, rest = near, approximate = true) { GpuFast.passes = it },
            shortcut("Relight on the GPU", st(EffectType.RELIGHT), limit = 0.5f, tol = 6, rest = near, approximate = true) { GpuFast.passes = it },
            shortcut("Relight, 1024 px", st(EffectType.RELIGHT), px = 1024, limit = 0.5f, tol = 6, rest = near, approximate = true) { GpuFast.passes = it },
            // later effects that make small differences large
            shortcut("Glare in one pass, then Neon colors", doc(Element(id = "s", kind = ElementKind.IMAGE, motion = move, mods = listOf(glare(3).elements[0].mods[0], Effect.create(EffectType.NEONIZE)))), limit = 0.5f, tol = 6, rest = near, approximate = true) { GpuFast.light = it },
            // how far apart two equal runs come out: differences below that say nothing
            shortcut("Control: the same twice", st(EffectType.GLOW), rest = true) { },
            Case("Four pictures: textures against the CPU") {
                small(true)
                try { shortcut("", four, limit = 3f, tol = 24, rest = near, approximate = true) { GpuFast.textures = it }.run() } finally { small(false) }
            },
            Case("All together") {
                val all = doc(*four.elements.toTypedArray(), readers.elements[0].copy(id = "s2"), st(EffectType.WAVE, EffectType.GLOW).elements[0], camera = listOf(Effect.create(EffectType.WAVE)))
                try {
                    shortcut("", all, onScreen = true, rest = fast, approximate = true) { v -> GpuFast.frames = v; GpuFast.reads = v; GpuFast.direct = v; GpuFast.flat = v; GpuFast.areas = v; GpuFast.cull = v; GpuFast.textures = v; GpuFast.mesh = v; GpuFast.light = v; GpuFast.passes = v }.run()
                } finally { GpuFast.set(fast, near) }
            },
        )
    }

    /** A row whose switches are more than one, all back to the settings ([fast], [near]) after it. */
    private fun within(name: String, fast: Boolean, near: Boolean, row: () -> Case) = Case(name) { try { row().run() } finally { GpuFast.set(fast, near) } }

    /** A video of [px]² written both ways ([com.subspace.stickerlab.anim.GpuVideo]): how long, how much Java heap at most, and whether it looks the same. */
    private fun video(px: Int, rest: Boolean) = Case("Video frames straight to the encoder, $px px") {
        if (!GpuFx.available || android.os.Build.VERSION.SDK_INT < 34) return@Case Result(Status.SKIP, "needs the GPU and Android 14")
        val n = 24
        val d = doc(shape("a", 0.4f, listOf(Effect.create(EffectType.GLOW), Effect.create(EffectType.HUE_CYCLE)), sz = 0.6f), shape("b", 0.7f, listOf(Effect.create(EffectType.WAVE)), y = 0.6f))
            .let { it.copy(output = it.output.copy(size = px, frames = n)) }
        val gpuVideo = com.subspace.stickerlab.anim.GpuVideo
        fun used() = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }
        /** ms, MB of Java heap at the most above what was there, and frames to look at. */
        fun run(on: Boolean): Triple<Double, Double, List<IntArray>> {
            GpuFast.encoder = on; fresh()
            val f = java.io.File.createTempFile("video", ".mp4")
            try {
                System.gc(); Thread.sleep(50)
                val before = used(); var most = before; var going = true
                val watch = Thread { while (going) { most = maxOf(most, used()); Thread.sleep(3) } }.also { it.start() }
                val t0 = System.nanoTime()
                try { kotlinx.coroutines.runBlocking { com.subspace.stickerlab.anim.VideoExport.write(emptyMap(), d, f, 1) {} } } finally { going = false; watch.join() }
                val ms = (System.nanoTime() - t0) / 1e6
                val r = android.media.MediaMetadataRetriever()
                val shots = try { r.setDataSource(f.absolutePath); listOf(0, n / 2, n - 1).mapNotNull { i -> r.getFrameAtIndex(i)?.let { b -> gpuVideo.colors(b).also { b.recycle() } } } } finally { r.release() }
                return Triple(ms, (most - before) / 1048576.0, shots)
            } finally { f.delete() }
        }
        try {
            gpuVideo.rearm()
            run(true) // (the shaders, and the look at the first video)
            gpuVideo.broken?.let { return@Case Result(Status.FAIL, "it does not work here, videos go through the CPU as before: $it") }
            val cpu = ArrayList<Triple<Double, Double, List<IntArray>>>(); val gpu = ArrayList<Triple<Double, Double, List<IntArray>>>()
            repeat(3) { cpu += run(false); gpu += run(true) }
            gpuVideo.broken?.let { return@Case Result(Status.FAIL, "it stopped working, videos go through the CPU as before: $it") }
            val off = cpu[0].third.zip(gpu[0].third).maxOfOrNull { (a, b) -> gpuVideo.apart(a, b) } ?: 255f
            val whole = gpu[0].third.size == 3
            check(whole && off <= gpuVideo.CLOSE, "without ${f1(cpu.minOf { it.first })}, with ${f1(gpu.minOf { it.first })} ms for $n frames; Java heap at most +${f1(cpu.minOf { it.second })} and +${f1(gpu.minOf { it.second })} MB; colors apart by ${"%.1f".format(off)} of 255" + if (whole) "" else "; FRAMES MISSING")
        } finally { GpuFast.encoder = rest; fresh() }
    }

    /** Effects that share their name with another one. */
    private val twins by lazy { EffectType.entries.groupBy { EffectSpecs.spec(it).label }.values.filter { it.size > 1 }.flatten().toSet() }

    /** Every effect alone on the image: minutes; the report sorts them, slowest first. */
    fun effects(): List<Case> = EffectType.entries.filter { it != EffectType.SHADER_FX && it != EffectType.BEND && it != EffectType.GRAB_PASS }.map { type ->
        Case(EffectSpecs.spec(type).label + if (type in twins) " (${type.name.lowercase()})" else "") {
            val m = Effect.create(type).let { if (it.spec.text != null && it.text.isEmpty()) it.copy(text = "HELLO") else it }
            val kind = if (type.isText) ElementKind.TEXT else ElementKind.IMAGE
            val el = Element(id = "s", kind = kind, mods = listOf(m))
            val d = doc(el)
            fresh()
            val gpu = GpuFx.available
            val r = renderer(gpu)
            r.render(image, d, 0, frames)
            Result(Status.INFO, "%.1f ms/frame %s".format(loop(r, d, 4), if (gpu) "GPU" else "CPU"))
        }
    }
}
