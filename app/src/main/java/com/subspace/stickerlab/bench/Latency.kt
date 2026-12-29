package com.subspace.stickerlab.bench

import android.content.Context
import android.os.Debug
import com.subspace.stickerlab.anim.FramePerf
import com.subspace.stickerlab.anim.FrameRenderer
import com.subspace.stickerlab.anim.GpuFx
import com.subspace.stickerlab.anim.GridPhysics
import com.subspace.stickerlab.anim.ImageSource
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.LabStore
import java.io.File

/*
 * Settings → Debug → Latency: frames so small ([TINY] px) that their pixels cost next to nothing. What they still take is
 * what every frame waits for whatever its size: evaluating the scene, recording it, passes and buffers set up, the
 * graphics chip asked and waited for. Projects are only read.
 */

private const val TINY = 64

/** What a frame took on average. */
private class Took(
    val ms: Double, val worst: Double,
    /** Of that handing the finished recording over and waiting for the graphics chip. */
    val gpu: Double,
    /** Of that drawing layers on their own, to keep them. */
    val keep: Double,
    /** How often the frame stopped to have something drawn first. */
    val stops: Double,
    val javaMb: Double, val gcs: Long,
    /** The steps by name: ms and calls. */
    val steps: List<Triple<String, Double, Double>>,
)

private fun ms(v: Double) = "%.1f".format(v)

private fun stat(name: String) = runCatching { Debug.getRuntimeStat(name)?.toLongOrNull() }.getOrNull() ?: 0L

private inline fun timed(body: () -> Unit): Double { val t0 = System.nanoTime(); body(); return (System.nanoTime() - t0) / 1e6 }

private fun median(l: List<Double>) = l.sorted().let { (it[(it.size - 1) / 2] + it[it.size / 2]) / 2 }

/** Up to [count] frame numbers spread over a loop of [n]. */
private fun spread(n: Int, count: Int) = if (n <= count) (0 until n).toList() else (0 until count).map { it * n / count }

/** [body] with the graphics chip allowed at any size, and the steps' times left alone. */
private fun <T> tiny(body: () -> T): T {
    val auto = FramePerf.auto
    FrameRenderer.minGpu = 1; FramePerf.auto = false
    try { return body() } finally { FrameRenderer.minGpu = FrameRenderer.MIN_GPU; FramePerf.auto = auto }
}

private fun drawer(size: Int, keep: Boolean) = FrameRenderer(size, allowGpu = GpuFx.available, keepLayers = keep, onScreen = true)

private fun DebugSuite.took(src: ImageSource, d: AnimDoc, size: Int, keep: Boolean, count: Int): Took {
    val n = d.output.frames.coerceAtLeast(1)
    val at = spread(n, if (GpuFx.available) count else 3)
    fresh()
    val r = drawer(size, keep)
    // (shaders, pictures and nets are made once; kept layers when they are asked for the second time)
    for (i in at.take(3)) r.render(src, d, i, n)
    if (keep) repeat(2) { for (i in at) r.render(src, d, i, n) }
    FramePerf.reset()
    val drawn = GpuFx.drawn.get()!!; val d0 = drawn[0]
    val b0 = stat("art.gc.bytes-allocated"); val g0 = stat("art.gc.gc-count")
    val times = at.map { i -> timed { r.render(src, d, i, n) } }
    val b1 = stat("art.gc.bytes-allocated"); val g1 = stat("art.gc.gc-count")
    val f = at.size.toDouble()
    val steps = FramePerf.sums().map { (k, v) -> Triple(k, v.first / 1e6 / f, v.second / f) }.sortedByDescending { it.second }
    fun sum(vararg names: String) = steps.filter { it.first in names }.sumOf { it.second }
    return Took(
        times.average(), times.max(), sum("gpu submit", "gpu submit + read back"), sum("keep layer"),
        ((drawn[0] - d0) / f - 1).coerceAtLeast(0.0), (b1 - b0) / f / 1e6, g1 - g0, steps,
    )
}

/** "9.1 ms (before the chip 5.0, chip 4.1), 2.0 stops, 1.3 MB Java". */
private fun Took.text() = "${ms(ms)} ms" + (if (gpu > 0) " (before the chip ${ms(ms - gpu)}, chip ${ms(gpu)})" else "") +
    (if (stops > 0.05) ", ${ms(stops)} stops" else "") + ", ${ms(javaMb)} MB Java" + if (gcs > 0) ", $gcs GCs" else ""

/** The steps of a frame, the longest first; elements and effects hold what is inside them. */
private fun Took.stepText(most: Int = 12) = steps.filterNot { it.first.startsWith("frame (") }.filter { it.second >= 0.05 }.take(most)
    .joinToString { (k, t, n) -> "$k ${"%.2f".format(t)}" + if (n >= 1.5) " (${"%.0f".format(n)}×)" else "" }.ifEmpty { "nothing stands out" }

private fun info(text: String) = DebugSuite.Result(DebugSuite.Status.INFO, text)

/** One change made in the editor: [make] = the document after the [Int]th small step of it. */
private class Edit(val name: String, val make: (Int) -> AnimDoc)

/** Small changes to the element with the most effects, one with bones first. */
private fun edits(d: AnimDoc): List<Edit> {
    val el = d.elements.filter { d.shown(it) && it.kind.draws }.maxByOrNull { (if (it.boneSystem.bones.isNotEmpty()) 1000 else 0) + it.mods.count { m -> m.on } } ?: return emptyList()
    fun with(f: (Element) -> Element) = d.updateElement(el.id, f)
    fun mod(m: Effect, f: (Effect) -> Effect) = with { e -> e.copy(mods = e.mods.map { if (it.id == m.id) f(it) else it }) }
    val out = ArrayList<Edit>()
    out += Edit("moving it") { k -> with { it.copy(transform = it.transform.copy(x = it.transform.x + k * 0.002f)) } }
    out += Edit("sizing it") { k -> with { it.copy(transform = it.transform.copy(size = it.transform.size * (1f + k * 0.01f))) } }
    el.mods.lastOrNull { it.on && it.type != EffectType.BEND }?.let { m ->
        out += Edit("changing ${m.label.ifBlank { m.spec.label }}") { k -> mod(m) { it.copy(opacity = it.opacity * (1f - k * 0.01f)) } }
    }
    val bones = el.mods.firstOrNull { it.on && it.type == EffectType.BEND }
    if (bones != null && el.boneSystem.bones.isNotEmpty()) {
        out += Edit("changing the bones' stiffness") { k -> mod(bones) { it.copy(params = it.params + ("stiffness" to it.p("stiffness") + k * 0.01f)) } }
        out += Edit("moving a joint") { k -> with { e -> e.copy(boneSystem = e.boneSystem.copy(joints = e.boneSystem.joints.mapIndexed { i, j -> if (i == 1) j.copy(x = j.x + k * 0.002f) else j })) } }
    }
    return out
}

/** The first frame after an edit, and the one after it. */
private fun DebugSuite.afterEdits(p: CostProject): DebugSuite.Result {
    val n = p.doc.output.frames.coerceAtLeast(1)
    fresh()
    val r = drawer(p.size, keep = true)
    repeat(2) { for (i in 0..3) r.render(p.src, p.doc, i % n, n) }
    val rounds = if (GpuFx.available) 5 else 2
    val plain = median((1..rounds * 2).map { k -> timed { r.render(p.src, p.doc, k % n, n) } })
    val all = edits(p.doc).map { e ->
        val first = ArrayList<Double>(); val next = ArrayList<Double>(); val nets = GridPhysics.runs
        for (k in 1..rounds) {
            val d = e.make(k)
            first += timed { r.render(p.src, d, 1 % n, n) }
            next += timed { r.render(p.src, d, 2 % n, n) }
        }
        val made = GridPhysics.runs - nets
        "${e.name} ${ms(median(first))} ms, worst ${ms(first.max())} (the next frame ${ms(median(next))})" + if (made > 0) ", grid worked out $made of $rounds times" else ""
    }
    return info("$TINY px · nothing changed: ${ms(plain)} ms a frame · first frame after " + all.joinToString(" · ").ifEmpty { "an edit: nothing to change" })
}

private fun DebugSuite.sizes(at: (Int) -> CostProject, full: Int): DebugSuite.Result {
    val sizes = listOf(TINY, 256, full).distinct().sorted()
    val all = sizes.map { px -> px to at(px).let { took(it.src, it.doc, px, keep = false, count = 24) } }
    val kept = listOf(TINY, full).distinct().map { px -> px to at(px).let { took(it.src, it.doc, px, keep = true, count = 24) } }
    val small = all.first().second; val big = all.last().second
    return info(
        all.joinToString(" · ") { (px, t) -> "$px px: ${t.text()}" } + kept.joinToString("") { (px, t) -> " · $px px with kept layers: ${t.text()}, longest steps ${t.stepText(6)}" } +
            " · ${(small.ms * 100 / big.ms).toInt().coerceAtMost(100)}% of a ${all.last().first} px frame does not depend on its size",
    )
}

/** Scenes made here, then the last edited projects. */
fun DebugSuite.latency(context: Context, most: Int = 3): List<DebugSuite.Case> {
    fun scene(name: String, d: AnimDoc) = DebugSuite.Case(name) {
        tiny {
            val plain = took(image, d, TINY, keep = false, count = 24); val kept = took(image, d, TINY, keep = true, count = 24)
            info("$TINY px: ${plain.text()} · kept layers: ${kept.text()} · steps in ms: ${plain.stepText(6)}")
        }
    }
    fun row(n: Int, vararg fx: EffectType) = doc(*Array(n) { i -> shape("s$i", 0.2f + 0.6f * i / n, fx.map { Effect.create(it) }) })
    val own = listOf(
        scene("Empty frame", doc()),
        scene("1 layer", row(1)), scene("8 layers", row(8)), scene("32 layers", row(32)),
        scene("8 layers with Glow", row(8, EffectType.GLOW)),
        scene("1 layer, 4 effects", row(1, EffectType.HUE_CYCLE, EffectType.GLOW, EffectType.WAVE, EffectType.OUTLINE)),
    )
    val dirs = LabStore.list(context).sortedByDescending { File(it, LabStore.DOC).lastModified() }.take(most)
    // only the last one stays in memory
    var loaded: Pair<File, HashMap<Int, CostProject>>? = null
    fun project(d: File, px: Int) = (loaded?.takeIf { it.first == d } ?: (d to HashMap<Int, CostProject>()).also { loaded = it }).second.getOrPut(px) { loadForCosts(d, px) }
    val seen = HashMap<String, Int>()
    return own + dirs.flatMap { d ->
        val title = runCatching { LabStore.meta(d).title }.getOrDefault("").ifBlank { "Untitled" }
        val times = seen.merge(title, 1, Int::plus)!!
        val name = if (times > 1) "$title ($times)" else title
        listOf(
            DebugSuite.Case("$name: small and full size") { tiny { sizes({ project(d, it) }, project(d, TINY).doc.editorSize.coerceIn(128, 2048)) } },
            DebugSuite.Case("$name: steps of a small frame") { tiny { project(d, TINY).let { info("$TINY px, ms a frame, a step holds what is inside it: " + took(it.src, it.doc, TINY, keep = false, count = 24).stepText(20)) } } },
            DebugSuite.Case("$name: what the small frame waits for") { tiny { costs(project(d, TINY)) } },
            DebugSuite.Case("$name: after an edit") { tiny { afterEdits(project(d, TINY)) } },
        )
    }
}
