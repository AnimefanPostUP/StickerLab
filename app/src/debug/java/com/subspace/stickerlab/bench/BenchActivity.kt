package com.subspace.stickerlab.bench

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.os.PowerManager
import android.util.Log
import android.view.WindowManager
import android.widget.ScrollView
import android.widget.TextView
import com.subspace.stickerlab.anim.FramePerf
import com.subspace.stickerlab.anim.FrameRenderer
import com.subspace.stickerlab.anim.GpuFx
import com.subspace.stickerlab.anim.LayerCache
import com.subspace.stickerlab.anim.LayerHistory
import com.subspace.stickerlab.anim.ParallelFrames
import com.subspace.stickerlab.anim.ScratchPool
import com.subspace.stickerlab.anim.StickerCache
import com.subspace.stickerlab.anim.StickerPrep
import com.subspace.stickerlab.anim.StickerSource
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.BackdropSettings
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.CurvePoint
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementBlend
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.KeySettings
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.ModSpace
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.Rig
import com.subspace.stickerlab.data.TimeCurve
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.VisualMod
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.ceil

/**
 * Debug-only render benchmark on the device: the same scenes as RenderBenchTest (plus every
 * effect alone and the projects saved on the phone) through the real GPU path.
 *
 *   adb shell am start -S -n com.subspace.stickerlab.debug/com.subspace.stickerlab.bench.BenchActivity \
 *       --es mode all --ei size 400 --ei frames 40 [--es filter glow]
 *
 * Modes: scenes, effects, projects, export, all. Results go to logcat (tag StickerLabBench) and
 * to <external files>/bench-<mode>.txt; the last line is "BENCH DONE".
 *
 * Columns (ms per frame unless noted):
 *  cold   first frame of a new renderer (shader compiles show here the first time only)
 *  gpu    GPU, nothing kept between frames (raw cost of a frame)
 *  first  the editor's renderer (kept layers): first loop of a document
 *  edit1-3 after 1.2 s (the others settle): one element edited, the whole loop drawn again (x3)
 *  drag   that element changed every frame (a slider being dragged), the others untouched
 *  cpu    the CPU path (GPU off)
 */
class BenchActivity : Activity() {
    private lateinit var text: TextView
    private val out = StringBuilder()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        text = TextView(this).apply { textSize = 10f; typeface = android.graphics.Typeface.MONOSPACE; setPadding(16, 16, 16, 16) }
        setContentView(ScrollView(this).apply { addView(text) })
        val mode = intent.getStringExtra("mode") ?: "all"
        val size = intent.getIntExtra("size", 400)
        val frames = intent.getIntExtra("frames", 40)
        val filter = intent.getStringExtra("filter")
        // experiments: --ez cpuread false
        if (intent.hasExtra("cpuread")) GpuFx.cpuRead = intent.getBooleanExtra("cpuread", true)
        Thread({ runBench(mode, size, frames, filter) }, "bench").apply { priority = Thread.NORM_PRIORITY }.start()
    }

    private fun line(s: String) {
        Log.i(TAG, s)
        synchronized(out) { out.append(s).append('\n') }
        runOnUiThread { text.append(s + "\n") }
    }

    private fun thermal(): Int = getSystemService(PowerManager::class.java)?.currentThermalStatus ?: -1

    private fun runBench(mode: String, size: Int, frames: Int, filter: String?) {
        try {
            LayerCache.updateBudget(this)
            FramePerf.auto = false
            // --es off f1,f2: features switched off for the whole run (see setFeatures)
            if (intent.hasExtra("gpuslots")) GpuFx.gpuSlots = intent.getIntExtra("gpuslots", 2)
            intent.getStringExtra("off")?.let { setFeatures(it.split(','), false) }
            line("device ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} (${android.os.Build.SOC_MODEL}), Android ${android.os.Build.VERSION.RELEASE}, cores ${Runtime.getRuntime().availableProcessors()}")
            line("cpuRead ${GpuFx.cpuRead}, shader pool ${com.subspace.stickerlab.anim.ShaderPool.enabled}, mesh on gpu ${com.subspace.stickerlab.anim.GpuEffects.meshOnGpu}, native ${com.subspace.stickerlab.anim.NativeCore.available}, parallel gpu ${GpuFx.parallel} (${GpuFx.gpuSlots} slots)")
            line("size $size, frames $frames, gpu ${GpuFx.available}, layer cache ${LayerCache.available} budget ${LayerCache.budget shr 20} MB, thermal ${thermal()}")
            val prep = StickerPrep.prepare(sticker(), (size * 0.9f).toInt(), KeySettings())
            val src = StickerSource { prep }
            if (mode == "scenes" || mode == "all") table("scenes", scenes(frames), src, size, frames, filter, full = true)
            if (mode == "effects" || mode == "all") table("effects (each alone, 3 motions)", effectScenes(frames), src, size, frames, filter, full = false)
            if (mode == "projects" || mode == "all") projects(size, frames, filter)
            if (mode == "export" || mode == "all") export(src, frames)
            if (mode == "hash") hashes(src, size, frames, filter)
            if (mode == "keys") keyCosts(frames)
            if (mode == "workers") workerSweep(size, frames, filter, intent.getStringExtra("counts") ?: "1,2,3,4,5,6,8")
            if (mode == "gif") gifRun(size, frames, filter, (intent.getStringExtra("ab") ?: "none").split(','), intent.getIntExtra("reps", 1))
            if (mode == "keptcheck") keptCheck(src, size, frames, filter, intent.getStringExtra("set") ?: "scenes")
            if (mode == "pixdiff") pixDiff(src, size, frames, filter, (intent.getStringExtra("ab") ?: "none").split(','), intent.getStringExtra("set") ?: "scenes")
            if (mode == "ab") abRun(src, size, frames, filter, intent.getStringExtra("ab") ?: "pool", intent.getStringExtra("set") ?: "scenes", intent.getIntExtra("step", 1), intent.getBooleanExtra("editor", false))
            line("gpu failed: ${GpuFx.failReason}, layer cache failed: ${LayerCache.failReason}, thermal ${thermal()}")
        } catch (t: Throwable) {
            line("BENCH ERROR ${t.javaClass.simpleName}: ${t.message}")
            Log.e(TAG, "bench failed", t)
        } finally {
            runCatching { File(getExternalFilesDir(null), "bench-$mode.txt").writeText(synchronized(out) { out.toString() }) }
            line("BENCH DONE")
        }
    }

    // ---- pixel differences between features off and on ---------------------------------------

    /** The projects on the device as (title, doc, their images prepared for [size]). */
    private fun projectList(size: Int): List<Triple<String, AnimDoc, StickerSource>> = LabStore.list(this).mapNotNull { dir ->
        runCatching {
            val doc = LabStore.loadDoc(dir)
            val names = (LabStore.images(dir) + doc.elements.map { it.image }.filter { it.isNotEmpty() }).distinct()
            val imgs = names.mapNotNull { n -> runCatching { n to StickerPrep.scaleTo(LabStore.loadImage(dir, n), size * 2) }.getOrNull() }.toMap()
            val src: StickerSource = StickerCache({ imgs }) { el -> ceil(size * el.transform.size * el.transform.maxScale.coerceAtMost(2.5f) * 1.25f).toInt() }
            Triple(LabStore.meta(dir).title.ifBlank { dir.name }, doc, src)
        }.getOrNull()
    }

    private fun pixDiff(src: StickerSource, size: Int, frames: Int, filter: String?, features: List<String>, set: String) {
        line("")
        line("== pixel diff $features ($set): max channel diff, pixels differing (>2 levels) per frame avg")
        val list: List<Triple<String, AnimDoc, StickerSource>> = when (set) {
            "projects" -> projectList(size)
            "effects" -> effectScenes(frames).map { Triple(it.first, it.second, src) }
            else -> scenes(frames).map { Triple(it.first, it.second, src) }
        }
        val a = IntArray(size * size); val b = IntArray(size * size)
        for ((name, d0, src) in list) {
            if (filter != null && filter.split(',').none { name.contains(it, true) }) continue
            val d = Migration.upgrade(d0)
            var maxD = 0; var cnt = 0L
            for (i in listOf(0, 7, 13, 22)) {
                setFeatures(features, false); reset()
                FrameRenderer(size, exact = set == "projects").render(src, d, i, frames).also { it.getPixels(a, 0, size, 0, 0, size, size); it.recycle() }
                setFeatures(features, true); reset()
                FrameRenderer(size, exact = set == "projects").render(src, d, i, frames).also { it.getPixels(b, 0, size, 0, 0, size, size); it.recycle() }
                if (i == 7) for ((tag, px) in listOf("a" to a, "b" to b)) {
                    val bmp = Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
                    File(getExternalFilesDir(null), "pd_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_$tag.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
                for (k in a.indices) {
                    if (a[k] == b[k]) continue
                    var m = 0
                    for (sh in 0..24 step 8) m = maxOf(m, kotlin.math.abs(((a[k] ushr sh) and 255) - ((b[k] ushr sh) and 255)))
                    maxD = maxOf(maxD, m)
                    if (m > 2) cnt++
                }
            }
            setFeatures(features, false)
            val nr = com.subspace.stickerlab.anim.NativeCore.passRuns.getAndSet(0); val nm = com.subspace.stickerlab.anim.NativeCore.passMisses.getAndSet(0)
            line("N %-28s native runs %d, handed back %d".format(name, nr, nm))
            line("D %-28s max %3d  differing %7.0f px/frame (%.2f %%)".format(name, maxD, cnt / 4.0, cnt / 4.0 * 100 / (size * size)))
        }
    }

    // ---- kept layers give the same frames as drawing everything (several loops, bundles) --------

    private fun keptCheck(src0: StickerSource, size: Int, frames: Int, filter: String?, set: String) {
        line("")
        line("== kept check ($set): loops through the editor renderer vs raw frames")
        val px = IntArray(size * size)
        fun crc(b: Bitmap): Long {
            b.getPixels(px, 0, size, 0, 0, size, size); b.recycle()
            val c = java.util.zip.CRC32()
            val buf = java.nio.ByteBuffer.allocate(px.size * 4); buf.asIntBuffer().put(px); c.update(buf.array())
            return c.value
        }
        val list: List<Triple<String, AnimDoc, StickerSource>> = if (set == "projects") LabStore.list(this).mapNotNull { dir ->
            runCatching {
                val doc = LabStore.loadDoc(dir)
                val names = (LabStore.images(dir) + doc.elements.map { it.image }.filter { it.isNotEmpty() }).distinct()
                val imgs = names.mapNotNull { n -> runCatching { n to StickerPrep.scaleTo(LabStore.loadImage(dir, n), size * 2) }.getOrNull() }.toMap()
                val src: StickerSource = StickerCache({ imgs }) { el -> ceil(size * el.transform.size * el.transform.maxScale.coerceAtMost(2.5f) * 1.25f).toInt() }
                Triple(LabStore.meta(dir).title.ifBlank { dir.name }, doc, src)
            }.getOrNull()
        } else scenes(frames).map { Triple(it.first, it.second, src0) }
        var bad = 0
        for ((name, d0, src) in list) {
            if (filter != null && filter.split(',').none { name.contains(it, true) }) continue
            val d = Migration.upgrade(d0)
            reset()
            val rawPx = FrameRenderer(size).let { r -> (0 until frames).map { i -> IntArray(size * size).also { a -> r.render(src, d, i, frames).let { b -> b.getPixels(a, 0, size, 0, 0, size, size); b.recycle() } } } }
            val ed = FrameRenderer(size, keepLayers = true)
            val wrong = IntArray(4)
            var maxD = 0; var nPx = 0L
            for (loop in 0 until 4) {
                for (i in 0 until frames) {
                    ed.render(src, d, i, frames).let { b -> b.getPixels(px, 0, size, 0, 0, size, size); b.recycle() }
                    val r = rawPx[i]
                    var diff = false
                    for (k in px.indices) {
                        if (px[k] == r[k]) continue
                        diff = true
                        var m = 0
                        for (sh in 0..24 step 8) m = maxOf(m, kotlin.math.abs(((px[k] ushr sh) and 255) - ((r[k] ushr sh) and 255)))
                        maxD = maxOf(maxD, m); if (m > 2) nPx++
                    }
                    if (diff) wrong[loop]++
                }
                if (loop == 0) Thread.sleep(1200)
            }
            val st = LayerCache.stats()
            if (wrong.any { it > 0 }) bad++
            line("K %-26s wrong frames per loop %s  max diff %d, %d px >2  (cache %d layers)".format(name.take(26), wrong.joinToString("/"), maxD, nPx, st.layers))
        }
        line("K TOTAL ${list.size} scenes, $bad with differences")
        reset()
    }

    // ---- layer key costs (what a drag frame pays per changed element) ---------------------------

    private fun keyCosts(frames: Int) {
        line("")
        line("== layer key costs, us per changed element")
        val json = kotlinx.serialization.json.Json { encodeDefaults = true }
        for ((name, d0) in scenes(frames).take(4) + listOf("glow 3mo" to scenes(frames).first { it.first == "glow 3mo" }.second)) {
            val d = Migration.upgrade(d0)
            val id = editTarget(d) ?: continue
            val n = 60
            fun us(block: (Int) -> Unit): Double {
                for (i in 0 until 10) block(i)
                val t0 = System.nanoTime(); for (i in 0 until n) block(i + 10); return (System.nanoTime() - t0) / 1e3 / n
            }
            var len = 0
            val enc = us { i -> len = json.encodeToString(Element.serializer(), edit(d, id, i).element(id)!!).length }
            val text = json.encodeToString(Element.serializer(), d.element(id)!!)
            val lit = us { _ -> com.subspace.stickerlab.anim.ElementKeys.literals(text).size }
            val keys = us { i -> com.subspace.stickerlab.anim.ElementKeys(edit(d, id, i)).key(id).length }
            line("%-22s json %6.0f (%d chars)  literals %6.0f  ElementKeys+key %6.0f".format(name, enc, len, lit, keys))
        }
    }

    // ---- A/B: the same scenes with features off (A) and on (B), interleaved ---------------------

    /** Switches the experiment features [features] on or off. */
    private fun setFeatures(features: List<String>, on: Boolean) {
        for (f in features) when {
            f == "none" -> {}
            f == "pool" -> com.subspace.stickerlab.anim.ShaderPool.enabled = on
            f == "cpuread" -> GpuFx.cpuRead = on
            else -> extraFeature(f, on)
        }
    }

    /** Hook for further experiments (see [setFeatures]). */
    private fun extraFeature(f: String, on: Boolean) {
        if (f == "meshgpu") { com.subspace.stickerlab.anim.GpuEffects.meshOnGpu = on; return }
        if (f == "parallel") { GpuFx.parallel = on; return }
        if (f == "gated") { ParallelFrames.gated = on; return }
        if (f == "gpu") { GpuFx.enabled = on; return }
        if (f == "passes") { com.subspace.stickerlab.anim.NativeCore.passes = on; return }
        if (f == "nativegif") { com.subspace.stickerlab.anim.NativeCore.gif = on; return }
        if (f == "native") { com.subspace.stickerlab.anim.NativeCore.enabled = on; return }
        throw IllegalArgumentException("unknown feature $f")
    }


    /**
     * Each scene of [set] (scenes, effects, projects; every [step]-th) drawn A, B, A, B, A, B
     * (one loop of [frames] each, the best loop per side counts), so drifting clocks hit both.
     * [editor]: the editor renderer's drag of one element instead of raw GPU frames.
     */
    private fun abRun(src0: StickerSource, size: Int, frames: Int, filter: String?, ab: String, set: String, step: Int, editor: Boolean) {
        val features = ab.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        line("")
        line("== A/B $features on $set (step $step, ${if (editor) "editor drag" else "raw gpu"}), median frame of 3 loops, ms")
        line("%-28s %8s %8s %7s".format("scene", "A", "B", "B/A"))
        val list: List<Triple<String, AnimDoc, StickerSource>> = when (set) {
            "effects" -> effectScenes(frames).map { Triple(it.first, it.second, src0) }
            "projects" -> LabStore.list(this).mapNotNull { dir ->
                runCatching {
                    val doc = LabStore.loadDoc(dir)
                    val names = (LabStore.images(dir) + doc.elements.map { it.image }.filter { it.isNotEmpty() }).distinct()
                    val imgs = names.mapNotNull { n -> runCatching { n to StickerPrep.scaleTo(LabStore.loadImage(dir, n), size * 2) }.getOrNull() }.toMap()
                    val src: StickerSource = StickerCache({ imgs }) { el -> ceil(size * el.transform.size * el.transform.maxScale.coerceAtMost(2.5f) * 1.25f).toInt() }
                    Triple((LabStore.meta(dir).title.ifBlank { dir.name }), doc, src)
                }.getOrNull()
            }
            else -> scenes(frames).map { Triple(it.first, it.second, src0) }
        }.filterIndexed { i, _ -> i % step == 0 }
        var sumA = 0.0; var sumB = 0.0; var n = 0
        val ratios = ArrayList<Double>()
        for ((name, d0, src) in list) {
            if (filter != null && filter.split(',').none { name.contains(it, true) }) continue
            val d = Migration.upgrade(d0)
            try {
                val all = Array(2) { ArrayList<Double>() }
                val rs = Array(2) { FrameRenderer(size, keepLayers = editor) }
                val target = editTarget(d)
                for (rep in 0 until 4) for (side in 0..1) {
                    setFeatures(features, side == 1)
                    reset()
                    if (editor && target != null) LayerHistory.focus = target
                    // the first round only warms up (shaders, JIT, layers)
                    loop(rs[side], src, d, frames, drag = if (editor) target else null, times = if (rep > 0) all[side] else null)
                }
                // the median frame of the measured rounds: robust against a slow clock or GC now and then
                val best = DoubleArray(2) { all[it].sorted()[all[it].size / 2] }
                setFeatures(features, false)
                sumA += best[0]; sumB += best[1]; n++
                ratios += best[1] / best[0]
                line("%-28s %8.2f %8.2f %7.2f".format(name.take(28), best[0], best[1], best[1] / best[0]))
            } catch (t: Throwable) {
                setFeatures(features, false)
                line("%-28s FAILED %s".format(name.take(28), t.message))
            }
        }
        ratios.sort()
        if (n > 0) line("TOTAL %d scenes: A %.1f ms, B %.1f ms, sum B/A %.3f, median B/A %.3f, best %.2f, worst %.2f".format(
            n, sumA, sumB, sumB / sumA, ratios[ratios.size / 2], ratios.first(), ratios.last()))
        reset()
    }

    // ---- pixel hashes (compare renderer versions) ----------------------------------------------

    /**
     * CRC32 of frames 0, 7, 13, 22 of every scene and effect: in order with a raw GPU renderer,
     * then in reverse order on the same renderer (anything left over from the frame before shows
     * as a difference), then with kept layers (editor). One line per scene: "name a b c d | rev | kept".
     */
    private fun hashes(src: StickerSource, size: Int, frames: Int, filter: String?) {
        line("")
        line("== hashes")
        val px = IntArray(size * size)
        fun crc(b: Bitmap): String {
            b.getPixels(px, 0, size, 0, 0, size, size)
            val c = java.util.zip.CRC32()
            val buf = java.nio.ByteBuffer.allocate(px.size * 4)
            buf.asIntBuffer().put(px)
            c.update(buf.array())
            b.recycle()
            return "%08x".format(c.value)
        }
        val at = listOf(0, 7, 13, 22)
        for ((name, d0) in scenes(frames) + effectScenes(frames)) {
            if (filter != null && filter.split(',').none { name.contains(it, true) }) continue
            val d = Migration.upgrade(d0)
            try {
                reset()
                val r = FrameRenderer(size)
                val fwd = at.map { crc(r.render(src, d, it, frames)) }
                val rev = at.reversed().map { crc(r.render(src, d, it, frames)) }.reversed()
                val ed = FrameRenderer(size, keepLayers = true)
                val kept = at.map { crc(ed.render(src, d, it, frames)) }
                val revMark = if (rev == fwd) "=" else rev.joinToString(" ")
                val keptMark = if (kept == fwd) "=" else kept.joinToString(" ")
                line("H %-28s %s | %s | %s".format(name, fwd.joinToString(" "), revMark, keptMark))
            } catch (t: Throwable) {
                line("H %-28s FAILED %s".format(name, t.message))
            }
        }
        reset()
    }

    // ---- measuring -------------------------------------------------------------------------------

    /** ms per frame of one loop ([drag] = that element changed every frame); also the slowest frame. */
    private fun loop(r: FrameRenderer, src: StickerSource, d: AnimDoc, frames: Int, drag: String? = null, times: MutableList<Double>? = null): Pair<Double, Double> {
        var worst = 0L
        val t0 = System.nanoTime()
        for (i in 0 until frames) {
            val cur = if (drag != null) edit(d, drag, 100 + i) else d
            val f0 = System.nanoTime()
            r.render(src, cur, i, frames).recycle()
            val took = System.nanoTime() - f0
            worst = maxOf(worst, took)
            times?.add(took / 1e6)
        }
        return (System.nanoTime() - t0) / 1e6 / frames to worst / 1e6
    }

    private fun reset() { LayerCache.clear(); LayerHistory.clear() }

    /** [d] with element [id] turned a little ([n]-th change): a new element, the others as they were. */
    private fun edit(d: AnimDoc, id: String, n: Int) = d.updateElement(id) { it.copy(transform = it.transform.copy(rotation = it.transform.rotation + 0.25f * n)) }

    /** The element edited in the editor runs: the last one that draws (as if selected). */
    private fun editTarget(d: AnimDoc) = d.elements.lastOrNull { it.kind.draws }?.id

    /**
     * The editor: first loop of [d] (kept layers on), then (the others settled) three edits of one
     * element each followed by the whole loop, then that element dragged. ms per frame.
     */
    private fun editorRun(name: String, src: StickerSource, d: AnimDoc, size: Int, frames: Int): DoubleArray {
        reset()
        val id = editTarget(d) ?: return DoubleArray(5) { Double.NaN }
        val ed = FrameRenderer(size, keepLayers = true)
        LayerHistory.focus = id
        FramePerf.flush("[$name before]")
        val first = loop(ed, src, d, frames).first
        FramePerf.flush("[$name first]")
        Thread.sleep(1200)
        val e = DoubleArray(3)
        for (k in 0 until 3) {
            e[k] = loop(ed, src, edit(d, id, k + 1), frames).first
            FramePerf.flush("[$name edit${k + 1}]")
        }
        val drag = loop(ed, src, d, frames, drag = id).first
        FramePerf.flush("[$name drag]")
        LayerHistory.focus = null
        return doubleArrayOf(first, e[0], e[1], e[2], drag)
    }

    private fun table(title: String, list: List<Pair<String, AnimDoc>>, src: StickerSource, size: Int, frames: Int, filter: String?, full: Boolean) {
        line("")
        line("== $title")
        line(if (full) "%-26s %6s %6s %6s %6s %6s %6s %6s %6s %6s %2s".format("scene", "cold", "gpu", "gpuMax", "first", "edit1", "edit2", "edit3", "drag", "cpu", "th")
        else "%-30s %7s %7s %7s %3s".format("effect", "cold", "gpu", "gpuMax", "th"))
        for ((name, d0) in list) {
            if (filter != null && filter.split(',').none { name.contains(it, true) }) continue
            val d = Migration.upgrade(d0)
            try {
                reset()
                val raw = FrameRenderer(size)
                val c0 = System.nanoTime()
                raw.render(src, d, 0, frames).recycle()
                val cold = (System.nanoTime() - c0) / 1e6
                loop(raw, src, d, frames / 2)
                FramePerf.flush("[$name warm]")
                val (gpu, gpuMax) = loop(raw, src, d, frames)
                FramePerf.flush("[$name gpu]")
                if (!full) {
                    line("%-30s %7.1f %7.2f %7.1f %3d".format(name.take(30), cold, gpu, gpuMax, thermal()))
                    continue
                }
                val (e0, e1, e2, e3, drag) = editorRun(name, src, d, size, frames).toList()
                val cpuR = FrameRenderer(size, allowGpu = false)
                cpuR.render(src, d, 0, frames).recycle()
                val cpu = loop(cpuR, src, d, frames / 2).first
                line("%-26s %6.1f %6.2f %6.1f %6.2f %6.2f %6.2f %6.2f %6.2f %6.2f %2d".format(name.take(26), cold, gpu, gpuMax, e0, e1, e2, e3, drag, cpu, thermal()))
            } catch (t: Throwable) {
                line("%-30s FAILED %s: %s".format(name.take(30), t.javaClass.simpleName, t.message))
            }
            if (!GpuFx.available) { line("GPU switched off: ${GpuFx.failReason}"); GpuFx.rearm(); LayerCache.rearm() }
        }
        reset()
    }

    /** The projects saved on this device, as the editor previews them. */
    private fun projects(size: Int, frames: Int, filter: String?) {
        val dirs = LabStore.list(this)
        line("")
        line("== projects (${dirs.size}), editor preview at $size")
        line("%-24s %3s %6s %6s %6s %6s %6s %6s %6s %6s %6s %2s".format("project", "els", "cold", "gpu", "gpuMax", "first", "edit1", "edit2", "edit3", "drag", "cpu", "th"))
        for (dir in dirs) {
            val name = runCatching { LabStore.meta(dir).title }.getOrNull()?.ifBlank { null } ?: dir.name
            if (filter != null && filter.split(',').none { name.contains(it, true) }) continue
            try {
                val doc = LabStore.loadDoc(dir)
                val names = (LabStore.images(dir) + doc.elements.map { it.image }.filter { it.isNotEmpty() }).distinct()
                val imgs = names.mapNotNull { n -> runCatching { n to StickerPrep.scaleTo(LabStore.loadImage(dir, n), size * 2) }.getOrNull() }.toMap()
                val src = StickerCache({ imgs }) { el -> ceil(size * el.transform.size * el.transform.maxScale.coerceAtMost(2.5f) * 1.25f).toInt() }
                val n = frames
                reset()
                val raw = FrameRenderer(size)
                val c0 = System.nanoTime()
                raw.render(src, doc, 0, n).recycle()
                val cold = (System.nanoTime() - c0) / 1e6
                loop(raw, src, doc, n / 2)
                val (gpu, gpuMax) = loop(raw, src, doc, n)
                val (e0, e1, e2, e3, drag) = editorRun(name, src, doc, size, n).toList()
                val cpuR = FrameRenderer(size, allowGpu = false)
                cpuR.render(src, doc, 0, n).recycle()
                val cpu = loop(cpuR, src, doc, n / 2).first
                line("%-24s %3d %6.1f %6.2f %6.1f %6.2f %6.2f %6.2f %6.2f %6.2f %6.2f %2d".format(name.take(24), doc.elements.size, cold, gpu, gpuMax, e0, e1, e2, e3, drag, cpu, thermal()))
            } catch (t: Throwable) {
                line("%-30s FAILED %s: %s".format(name.take(30), t.javaClass.simpleName, t.message))
            }
        }
        reset()
    }

    /**
     * Export throughput and peak Java heap per worker count, on the projects ([filter]: comma list of
     * name parts) at [size]: each worker its own exact renderer with kept layers, as ParallelFrames.
     */
    private fun workerSweep(size: Int, frames: Int, filter: String?, counts: String) {
        val rt = Runtime.getRuntime()
        line("")
        line("== workers at ${size}px, $frames frames; heap max ${rt.maxMemory() shr 20} MB, auto = ${ParallelFrames.workers(size, export = true)}")
        line("%-24s %2s %9s %9s %8s %s".format("project", "w", "ms/frame", "speedup", "peakMB", "th"))
        val ns = counts.split(',').map { it.trim().toInt() }
        for (dir in LabStore.list(this)) {
            val name = runCatching { LabStore.meta(dir).title }.getOrNull()?.ifBlank { null } ?: dir.name
            if (filter != null && filter.split(',').none { name.contains(it, true) }) continue
            try {
                val doc = Migration.upgrade(LabStore.loadDoc(dir))
                val names = (LabStore.images(dir) + doc.elements.map { it.image }.filter { it.isNotEmpty() }).distinct()
                val imgs = names.mapNotNull { n -> runCatching { n to StickerPrep.scaleTo(LabStore.loadImage(dir, n), size * 2) }.getOrNull() }.toMap()
                val src = StickerCache({ imgs }) { el -> ceil(size * el.transform.size * el.transform.maxScale.coerceAtMost(2.5f) * 1.25f).toInt() }
                var one = 0.0
                for (w in ns) {
                    reset(); ScratchPool.clear(); System.gc(); Thread.sleep(300)
                    val base = rt.totalMemory() - rt.freeMemory()
                    var peak = base
                    val run = java.util.concurrent.atomic.AtomicBoolean(true)
                    val sampler = Thread { while (run.get()) { peak = maxOf(peak, rt.totalMemory() - rt.freeMemory()); Thread.sleep(5) } }.apply { start() }
                    val next = AtomicInteger(0)
                    var err: Throwable? = null
                    val t0 = System.nanoTime()
                    List(w) {
                        Thread {
                            try {
                                val r = FrameRenderer(size, keepLayers = true, exact = true)
                                while (true) {
                                    val i = next.getAndIncrement()
                                    if (i >= frames) break
                                    r.render(src, doc, i, frames).recycle()
                                }
                            } catch (t: Throwable) { err = t }
                        }.apply { start() }
                    }.forEach { it.join() }
                    val ms = (System.nanoTime() - t0) / 1e6 / frames
                    run.set(false); sampler.join()
                    if (one == 0.0) one = ms
                    line("%-24s %2d %9.2f %8.2fx %8d %d%s".format(name.take(24), w, ms, one / ms, (peak - base) shr 20, thermal(), err?.let { "  FAILED ${it.javaClass.simpleName}" } ?: ""))
                }
            } catch (t: Throwable) {
                line("%-24s FAILED %s: %s".format(name.take(24), t.javaClass.simpleName, t.message))
            }
        }
        reset()
    }

    /**
     * The real GIF export (GifExport.write: ParallelFrames, quantizer, encoder) of the projects
     * ([filter]) at [size] with [frames], once with the [ab] features off (A) and once on (B),
     * alternating [reps] times: wall time, peak Java heap, frames drawn again after running out
     * of memory, failures.
     */
    private fun gifRun(size: Int, frames: Int, filter: String?, ab: List<String>, reps: Int) {
        val rt = Runtime.getRuntime()
        line("")
        line("== gif export at ${size}px, $frames frames, A = $ab off, B = on; heap max ${rt.maxMemory() shr 20} MB, cores ${rt.availableProcessors()}")
        line("%-24s %s %9s %8s %6s %s".format("project", "v", "ms/frame", "peakMB", "retry", "workers crc"))
        val out = java.io.File(cacheDir, "bench.gif")
        var sumA = 0.0; var sumB = 0.0
        var crcA = 0L; var differ = 0
        for (dir in LabStore.list(this)) {
            val name = runCatching { LabStore.meta(dir).title }.getOrNull()?.ifBlank { null } ?: dir.name
            if (filter != null && filter.split(',').none { name.contains(it, true) }) continue
            try {
                val d0 = LabStore.loadDoc(dir)
                val doc = d0.copy(output = d0.output.copy(size = size, frames = frames))
                val names = (LabStore.images(dir) + doc.elements.map { it.image }.filter { it.isNotEmpty() }).distinct()
                val imgs = names.mapNotNull { n -> runCatching { n to LabStore.loadImage(dir, n) }.getOrNull() }.toMap()
                repeat(reps) {
                    for (on in listOf(false, true)) {
                        setFeatures(ab, on)
                        reset(); ScratchPool.clear(); System.gc(); Thread.sleep(300)
                        val base = rt.totalMemory() - rt.freeMemory()
                        var peak = base
                        val run = java.util.concurrent.atomic.AtomicBoolean(true)
                        val sampler = Thread { while (run.get()) { peak = maxOf(peak, rt.totalMemory() - rt.freeMemory()); Thread.sleep(5) } }.apply { start() }
                        val retry0 = ParallelFrames.throttled.get()
                        val w = ParallelFrames.workers(size, export = true)
                        val t0 = System.nanoTime()
                        val err = runCatching { kotlinx.coroutines.runBlocking { com.subspace.stickerlab.anim.GifExport.write(imgs, doc, out) {} } }.exceptionOrNull()
                        val ms = (System.nanoTime() - t0) / 1e6 / frames
                        run.set(false); sampler.join()
                        if (err == null) { if (on) sumB += ms else sumA += ms }
                        val crc = if (err == null) java.util.zip.CRC32().also { c -> c.update(out.readBytes()) }.value else -1L
                        val same = if (!on) { crcA = crc; "" } else if (crc == crcA) " same" else " DIFFERENT"
                        if (on && crc != crcA) differ++
                        line("%-24s %s %9.1f %8d %6d %d %08x%s%s".format(name.take(24), if (on) "B" else "A", ms, (peak - base) shr 20,
                            ParallelFrames.throttled.get() - retry0, w, crc, same, err?.let { "  FAILED ${it.javaClass.simpleName}: ${it.message?.take(60)}" } ?: ""))
                    }
                }
            } catch (t: Throwable) {
                line("%-24s FAILED %s: %s".format(name.take(24), t.javaClass.simpleName, t.message))
            }
        }
        setFeatures(ab, true)
        out.delete()
        line("TOTAL ms/frame A %.1f  B %.1f  B/A %.3f, outputs different: %d".format(sumA, sumB, if (sumA > 0) sumB / sumA else 0.0, differ))
        reset()
    }

    /** An export: workers each with their own exact renderer, frames shared out as ParallelFrames does. */
    private fun export(src: StickerSource, frames: Int) {
        line("")
        line("== export (exact, kept layers, parallel workers), wall ms per frame")
        val docs = scenes(frames).filter { it.first in setOf("5 motions", "parent+8 kids x3mo", "glow 3mo", "stack glow+outline+trail", "background+sticker", "camera fx") }
        for (px in listOf(512, 1024)) {
            val auto = ParallelFrames.workers(px, export = true)
            for (workers in listOf(1, 2, auto).distinct()) {
                for ((name, d0) in docs) {
                    val d = Migration.upgrade(d0)
                    reset()
                    val next = AtomicInteger(0)
                    val t0 = System.nanoTime()
                    val threads = List(workers) {
                        Thread {
                            val r = FrameRenderer(px, keepLayers = true, exact = true)
                            while (true) {
                                val i = next.getAndIncrement()
                                if (i >= frames) break
                                r.render(src, d, i, frames).recycle()
                            }
                        }.apply { start() }
                    }
                    threads.forEach { it.join() }
                    line("%-26s %5dpx %d workers %8.2f ms/frame  th %d".format(name, px, workers, (System.nanoTime() - t0) / 1e6 / frames, thermal()))
                }
            }
        }
        reset()
    }

    // ---- scenes (as RenderBenchTest) -------------------------------------------------------------

    private fun sticker(): Bitmap {
        val b = Bitmap.createBitmap(600, 480, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE; c.drawPath(Path().apply { addOval(40f, 40f, 560f, 440f, Path.Direction.CW) }, p)
        p.color = Color.rgb(255, 140, 40); c.drawOval(80f, 80f, 520f, 400f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 14f; p.color = Color.BLACK
        c.drawOval(80f, 80f, 520f, 400f, p)
        return b
    }

    private val curve = TimeCurve(listOf(CurvePoint(0.3f, 0.08f), CurvePoint(0.7f, 0.92f)))

    private fun motions(n: Int, timed: Boolean = false): MotionSettings {
        val t = if (timed) curve else TimeCurve()
        return MotionSettings(
            bounce = Fx(true, 0.45f, 2, 0.5f, timing = t),
            wobble = Fx(n > 1, 0.35f, 2, timing = t),
            hover = Fx(n > 2, 0.4f, 1, 0.3f, timing = t),
            pulse = Fx(n > 3, 0.2f, 2, timing = t),
            spin = Fx(n > 4, 0.2f, 1, timing = t),
        )
    }

    private fun st(id: String, mo: MotionSettings, mods: List<VisualMod> = emptyList(), parent: String? = null, tr: Transform = Transform()) =
        Element(id = id, name = id, kind = ElementKind.STICKER, image = "s", parentId = parent, motion = mo, mods = mods, transform = tr)

    private fun doc(frames: Int, vararg els: Element) = AnimDoc(version = 2, output = OutputSettings(frames = frames), elements = els.toList())

    private val rig = Rig(
        joints = listOf(Joint("j0", 0f, 0.22f), Joint("j1", 0f, 0f), Joint("j2", 0f, -0.22f)),
        bones = listOf(Bone("b0", "j0", "j1", stiffness = 0.35f, spring = 0.6f), Bone("b1", "j1", "j2", stiffness = 0.2f, spring = 0.7f)),
    )

    private fun mod(t: ModType) = VisualMod.create(t).let { if (t == ModType.CAPTION || t == ModType.TRIGGERED) it.copy(text = "HELLO") else it }

    private fun scenes(f: Int): List<Pair<String, AnimDoc>> = listOf(
        "still (no motion)" to doc(f, st("a", MotionSettings())),
        "1 motion" to doc(f, st("a", motions(1))),
        "5 motions" to doc(f, st("a", motions(5))),
        "5 motions+curves" to doc(f, st("a", motions(5, timed = true))),
        "parent+8 kids x3mo" to doc(f,
            st("p", motions(3)),
            *Array(8) { i -> st("k$i", motions(3), parent = "p", tr = Transform(x = 0.2f + 0.08f * i, y = 0.3f, size = 0.2f)) },
        ),
        "12 still stickers" to doc(f, *Array(12) { i -> st("s$i", MotionSettings(), tr = Transform(x = 0.15f + 0.06f * i, y = 0.2f + 0.05f * i, size = 0.25f)) }),
        "12 still + 1 moving" to doc(f,
            *Array(12) { i -> st("s$i", MotionSettings(), tr = Transform(x = 0.15f + 0.06f * i, y = 0.2f + 0.05f * i, size = 0.25f)) },
            st("m", motions(3)),
        ),
        "trail 3mo" to doc(f, st("a", motions(3), listOf(mod(ModType.TRAIL)))),
        "motion blur 3mo" to doc(f, st("a", motions(3), listOf(mod(ModType.MOTION_BLUR)))),
        "afterimage 3mo" to doc(f, st("a", motions(3), listOf(mod(ModType.AFTERIMAGE)))),
        "bend/jiggle 3mo" to doc(f, st("a", motions(3), listOf(mod(ModType.BEND))).copy(rig = rig)),
        "glow 3mo" to doc(f, st("a", motions(3), listOf(mod(ModType.GLOW)))),
        "glow still" to doc(f, st("a", MotionSettings(), listOf(mod(ModType.GLOW)))),
        "stack glow+outline+trail" to doc(f, st("a", motions(3), listOf(ModType.GLOW, ModType.OUTLINE, ModType.TRAIL, ModType.HUE_CYCLE).map { mod(it) })),
        "particles+glow" to doc(f, Element(id = "p", name = "p", kind = ElementKind.PARTICLES, particles = ParticleSpecs.PRESETS.first().second, mods = listOf(mod(ModType.GLOW)))),
        "particles per-particle fx" to doc(f, Element(
            id = "pp", name = "pp", kind = ElementKind.PARTICLES, particles = ParticleSpecs.PRESETS.first().second,
            mods = listOf(mod(ModType.HUE_CYCLE).copy(space = ModSpace.PER_PARTICLE)),
        )),
        "camera fx" to doc(f, st("a", motions(3))).let { d ->
            d.copy(camera = d.camera.copy(motion = motions(1), mods = listOf(mod(ModType.VIGNETTE), mod(ModType.TRAIL), mod(ModType.RGB_SPLIT))))
        },
        "background+sticker" to doc(f,
            Element(id = "bg", name = "bg", kind = ElementKind.BACKGROUND, pattern = BackdropSettings(on = true), mods = listOf(mod(ModType.VIGNETTE))),
            st("a", motions(2), listOf(mod(ModType.SHADOW))).copy(blend = ElementBlend.MULTIPLY),
        ),
    )

    private fun effectScenes(f: Int): List<Pair<String, AnimDoc>> = ModType.entries.map { type ->
        type.name to doc(f, st("a", motions(3), listOf(mod(type))).let { if (type == ModType.BEND) it.copy(rig = rig) else it })
    }

    companion object { private const val TAG = "StickerLabBench" }
}
