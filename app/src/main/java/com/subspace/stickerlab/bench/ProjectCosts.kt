package com.subspace.stickerlab.bench

import android.content.Context
import android.graphics.Bitmap
import com.subspace.stickerlab.anim.FrameRenderer
import com.subspace.stickerlab.anim.GpuFx
import com.subspace.stickerlab.anim.LoopPeriod
import com.subspace.stickerlab.anim.ImageCache
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.data.Effect
import java.io.File
import kotlin.math.ceil

/*
 * Settings → Debug → Project costs: each project drawn as its editor draws it (only read, never
 * saved). How long its frames take, which of them dip, what costs the time, and whether the loop
 * optimizer's reused frames are the drawn ones. Projects are named in the results by their titles.
 */

internal class CostProject(val doc: AnimDoc, val src: ImageCache, val size: Int)

/** The project in [dir] as its editor draws it, or at [px]. */
internal fun loadForCosts(dir: File, px: Int? = null): CostProject {
    val doc = LabStore.loadDoc(dir)
    val names = (LabStore.images(dir) + doc.elements.map { it.image }.filter { it.isNotEmpty() }).distinct()
    val images = names.mapNotNull { n -> runCatching { n to LabStore.loadImage(dir, n) }.getOrNull() }.toMap()
    val size = px ?: doc.editorSize.coerceIn(128, 2048)
    // the editor's picture sizes
    val src = ImageCache({ images }) { el -> ceil(size * el.transform.size * el.transform.maxScale.coerceAtMost(2.5f) * 1.25f).toInt() }
    return CostProject(doc, src, size)
}

private fun ms(v: Double) = "%.1f".format(v)

private fun timed(body: () -> Unit): Double {
    val t0 = System.nanoTime()
    body()
    return (System.nanoTime() - t0) / 1e6
}

/** "mean 12.0, worst 31.0 (frame 7)", and how many frames take over twice the usual time. */
private fun spread(times: List<Pair<Int, Double>>): String {
    val sorted = times.map { it.second }.sorted()
    val median = sorted[sorted.size / 2]
    val worst = times.maxBy { it.second }
    val dips = sorted.count { it > 2 * median && it > median + 4 }
    return "mean ${ms(sorted.average())}, worst ${ms(worst.second)} (frame ${worst.first})" + if (dips > 0) ", $dips dips" else ""
}

/** Up to [count] frame numbers spread over a loop of [n]. */
private fun sample(n: Int, count: Int) = if (n <= count) (0 until n).toList() else (0 until count).map { it * n / count }

private fun DebugSuite.speed(p: CostProject): DebugSuite.Result {
    val gpu = GpuFx.available
    val n = p.doc.output.frames
    val at = sample(n, if (gpu) 120 else 4)
    fun play(r: FrameRenderer) = at.map { i -> i to timed { r.render(p.src, p.doc, i, n) } }
    fresh()
    val first = timed { renderer(gpu, size = p.size).render(p.src, p.doc, 0, n) }
    fresh()
    val plain = play(renderer(gpu, size = p.size))
    fresh()
    val editor = renderer(gpu, keep = true, size = p.size)
    val cold = play(editor)
    val warm = play(editor)
    // what the second loop kept is there now: this is how it goes on playing
    val steady = play(editor)
    val info = LoopPeriod.of(p.doc, p.size, p.src)
    val export = p.doc.output.size
    val exported = if (export == p.size) null else {
        fresh()
        val r = renderer(gpu, size = export)
        r.render(p.src, p.doc, 0, n)
        timed { r.render(p.src, p.doc, n / 2, n) }
    }
    val repeats = if (info.scene < n) "draws ${info.scene} of $n frames" else {
        val some = info.element.size
        if (some > 0) "$some elements repeat within the loop" else "nothing repeats"
    }
    return DebugSuite.Result(
        DebugSuite.Status.INFO,
        "${if (gpu) "GPU" else "CPU"} ${p.size}px, $n frames · nothing kept: ${spread(plain)} ms · editor 1st loop: ${spread(cold)} · " +
            "2nd loop: ${spread(warm)} · 3rd loop: ${spread(steady)} · very first frame ${ms(first)}" +
            (exported?.let { " · export ${export}px: ${ms(it)} ms/frame" } ?: "") + " · $repeats",
    )
}

/** One thing that can be taken out of a project to see what it costs. */
private class Part(val name: String, val without: AnimDoc)

private fun nameOf(el: Element) = el.name.ifBlank { el.kind.label }

private fun nameOf(m: Effect) = m.label.ifBlank { m.spec.label }

private fun parts(d: AnimDoc): List<Part> {
    val out = ArrayList<Part>()
    for (el in d.elements) {
        if (!d.shown(el)) continue
        if (el.kind.draws) out += Part("element \"${nameOf(el)}\"", d.updateElement(el.id) { it.copy(visible = false) })
        for (m in el.mods) if (m.on) {
            out += Part("${nameOf(m)} on \"${nameOf(el)}\"", d.updateElement(el.id) { e -> e.copy(mods = e.mods.map { if (it.id == m.id) it.copy(on = false) else it }) })
        }
    }
    for (m in d.camera.mods) if (m.on) {
        out += Part("camera ${nameOf(m)}", d.copy(camera = d.camera.copy(mods = d.camera.mods.map { if (it.id == m.id) it.copy(on = false) else it })))
    }
    return out
}

internal fun DebugSuite.costs(p: CostProject): DebugSuite.Result {
    val gpu = GpuFx.available
    val n = p.doc.output.frames
    val at = sample(n, if (gpu) 8 else 2)
    /** Each sampled frame's time once, nothing kept. */
    fun once(r: FrameRenderer, d: AnimDoc): List<Double> { fresh(); return at.map { i -> timed { r.render(p.src, d, i, n) } } }
    fun median(l: List<Double>) = l.sorted().let { (it[(it.size - 1) / 2] + it[it.size / 2]) / 2 }
    // the phone speeds up and gets warm meanwhile: every part is timed right between two runs of the
    // whole project, and what it saves is the difference to those
    val fulls = ArrayList<List<Double>>()
    val whole = renderer(gpu, size = p.size)
    whole.render(p.src, p.doc, 0, n)
    /** What each sampled frame saves without [part]. */
    fun saved(part: Part): List<Double> {
        val r = renderer(gpu, size = p.size)
        r.render(p.src, part.without, 0, n)
        val rounds = List(if (gpu) 3 else 1) {
            val a = once(whole, p.doc); val without = once(r, part.without); val b = once(whole, p.doc)
            fulls += a; fulls += b
            at.indices.map { (a[it] + b[it]) / 2 - without[it] }
        }
        return at.indices.map { k -> median(rounds.map { it[k] }) }
    }
    val found = parts(p.doc).take(60).map { part -> part to saved(part) }
    if (fulls.isEmpty()) fulls += once(whole, p.doc)
    val full = at.indices.map { k -> median(fulls.map { it[k] }) }
    val all = full.average()
    val slow = full.indices.maxBy { full[it] }
    // how far apart runs of the same project come out: differences about that big say nothing
    val runs = fulls.map { it.average() }.sorted()
    fun top(cost: (List<Double>) -> Double, whole: Double, count: Int) = found.map { it.first.name to cost(it.second) }
        .filter { it.second > maxOf(0.3, whole * 0.03) }.sortedByDescending { it.second }.take(count)
        .joinToString { "${it.first} ${ms(it.second)} ms (${(it.second * 100 / whole).toInt()}%)" }
        .ifEmpty { "nothing stands out" }
    return DebugSuite.Result(
        DebugSuite.Status.INFO,
        "frame ${ms(all)} ms (equal runs ${ms(runs.first())} to ${ms(runs.last())}) · saved by taking out: ${top({ it.average() }, all, 6)} · " +
            "slowest sampled frame ${at[slow]} (${ms(full[slow])} ms): ${top({ it[slow] }, full[slow], 3)}",
    )
}

private fun pixels(b: Bitmap): IntArray {
    val soft = if (b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b
    return IntArray(soft.width * soft.height).also { soft.getPixels(it, 0, soft.width, 0, 0, soft.width, soft.height) }
}

private fun differ(a: IntArray, b: IntArray): Float {
    var n = 0
    for (k in a.indices) if (a[k] != b[k] && (0..24 step 8).any { s -> kotlin.math.abs(((a[k] ushr s) and 255) - ((b[k] ushr s) and 255)) > 24 }) n++
    return n * 100f / a.size
}

/** What the loop optimizer reuses, against the same frames drawn with nothing kept. */
private fun DebugSuite.reuse(p: CostProject): DebugSuite.Result {
    val n = p.doc.output.frames
    val info = LoopPeriod.of(p.doc, p.size, p.src)
    if (info.scene >= n && info.element.isEmpty()) return DebugSuite.Result(DebugSuite.Status.SKIP, "nothing in it repeats within the loop")
    val gpu = GpuFx.available
    val at = sample(n, if (gpu) 8 else 3)
    fresh()
    val kept = renderer(gpu, keep = true, size = p.size)
    for (i in 0 until n) if (gpu || i < info.scene) kept.render(p.src, p.doc, i, n)
    var worst = 0f
    val seen = Worst("drawn", "reused")
    for (i in at) {
        // the editor shows the first repeat's frame for the later ones
        val shown = pixels(kept.render(p.src, p.doc, i % info.scene, n))
        val drawn = pixels(renderer(gpu, size = p.size).render(p.src, p.doc, i, n))
        worst = maxOf(worst, differ(shown, drawn))
        seen.offer(drawn, shown, p.size)
    }
    val what = if (info.scene < n) "frames repeat every ${info.scene} of $n" else "${info.element.size} elements repeat"
    return DebugSuite.Result(if (worst <= 1f) DebugSuite.Status.PASS else DebugSuite.Status.FAIL, "$what; worst difference %.2f%% of the pixels".format(worst) + seen.note(), seen.sheet())
}

fun DebugSuite.projectBenchmarks(context: Context): List<DebugSuite.Case> {
    val dirs = LabStore.list(context).sortedByDescending { runCatching { LabStore.meta(it).changedAt }.getOrDefault(0L) }
    if (dirs.isEmpty()) return listOf(DebugSuite.Case("Project costs") { DebugSuite.Result(DebugSuite.Status.SKIP, "there are none") })
    // only the last one stays in memory
    var loaded: Pair<File, CostProject>? = null
    fun project(d: File) = loaded?.takeIf { it.first == d }?.second ?: loadForCosts(d).also { loaded = d to it }
    val seen = HashMap<String, Int>()
    return dirs.flatMap { d ->
        val title = runCatching { LabStore.meta(d).title }.getOrDefault("").ifBlank { "Untitled" }
        val times = seen.merge(title, 1, Int::plus)!!
        val name = if (times > 1) "$title ($times)" else title
        listOf(
            DebugSuite.Case("$name: speed") { speed(project(d)) },
            DebugSuite.Case("$name: what costs") { costs(project(d)) },
            DebugSuite.Case("$name: loop reuse") { reuse(project(d)) },
        )
    }
}
