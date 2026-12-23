package com.subspace.stickerlab.bench

import android.graphics.Bitmap
import com.subspace.stickerlab.anim.Drawing
import com.subspace.stickerlab.anim.FrameRenderer
import com.subspace.stickerlab.anim.GpuFx
import com.subspace.stickerlab.anim.LayerCache
import com.subspace.stickerlab.anim.LayerHistory
import com.subspace.stickerlab.anim.MeshMap
import com.subspace.stickerlab.anim.ParallelFrames
import com.subspace.stickerlab.anim.StickerCache
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.DraftPreview
import com.subspace.stickerlab.data.LabStore
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.ceil

/**
 * Settings → Debug › My projects: the loop of real projects drawn with one setting after the other,
 * each against the way everything was drawn before the newer shortcuts. Projects are only read.
 *
 * A round is what the editor does after an edit: nothing kept, its look-ahead workers fill the loop
 * at the project's preview size. Both sides take turns (before, setting, setting, before, …), so a
 * phone that gets warmer slows both alike.
 */
class ProjectBench(private val dirs: List<File>, private val maxFrames: Int = 24, private val rounds: Int = 3) {
    /** One way to draw: [doc] = what the setting makes of the document; [same] = it must look as before. */
    private class Variant(
        val name: String, val how: Drawing, val same: Boolean = true, val export: Boolean = false,
        val doc: (AnimDoc) -> AnimDoc = { it },
    )

    private val variants = run {
        val now = Drawing(shortcuts = true)
        listOf(
            Variant("New shortcuts (always on)", now),
            Variant("+ frames stay on the GPU", now.copy(frames = true)),
            Variant("+ no upload after read back", now.copy(reads = true)),
            Variant("+ no extra layers", now.copy(direct = true)),
            Variant("+ Bones inside the frame", now.copy(mesh = true)),
            Variant("+ Glare in one pass", now.copy(light = true)),
            Variant("+ copies and reflections in one pass", now.copy(copies = true)),
            Variant("+ Neon edges, Relight on the GPU", now.copy(passes = true)),
            Variant("+ all Fast GPU paths", now.fast()),
            Variant("+ all, Draft preview", now.fast(), same = false) { DraftPreview.of(it) },
            Variant("+ all, Performance mode", now.fast(), same = false) { DraftPreview.withoutHeavy(it) },
            Variant("+ all, Exact distortions", now.fast().copy(exact = true), same = false),
            Variant("Export, all Fast GPU paths", now.fast(), export = true),
        )
    }

    private class Project(val doc: AnimDoc, val src: StickerCache, val size: Int, val frames: List<Int>)

    /** The project being measured (its pictures are let go with the next one). */
    private var open: Pair<File, Project>? = null

    private fun load(d: File): Project {
        open?.takeIf { it.first == d }?.let { return it.second }
        open = null
        val doc = LabStore.loadDoc(d)
        val names = (LabStore.images(d) + doc.elements.map { it.image }.filter { it.isNotEmpty() }).distinct()
        val images = names.mapNotNull { n -> runCatching { n to LabStore.loadImage(d, n) }.getOrNull() }.toMap()
        val size = doc.editorSize.coerceIn(LOW, HIGH)
        val src = StickerCache({ images }) { el -> ceil(size * el.transform.size * el.transform.maxScale.coerceAtMost(2.5f) * 1.25f).toInt() }
        val n = doc.output.frames.coerceAtLeast(1)
        val some = minOf(n, maxFrames)
        return Project(doc, src, size, List(some) { it * n / some }).also { open = d to it }
    }

    /** One side of a comparison: its renderers, one per worker as the editor (or an export) has them. */
    private inner class Side(val p: Project, val how: Drawing, val export: Boolean, val doc: AnimDoc) {
        private val workers = List(ParallelFrames.workers(p.size).coerceIn(1, WORKERS)) {
            FrameRenderer(p.size, keepLayers = true, exact = export, onScreen = !export)
        }
        private val total = doc.output.frames.coerceAtLeast(1)

        fun frame(i: Int): IntArray {
            how.apply()
            val b = workers[0].render(p.src, doc, i, total).let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
            return IntArray(p.size * p.size).also { b.getPixels(it, 0, p.size, 0, 0, p.size, p.size) }
        }

        /** The loop filled once from nothing: ms per frame. */
        fun fill(): Double {
            how.apply()
            LayerCache.clear(); LayerHistory.clear()
            // a document object of its own: nothing worked out for it in an earlier round is found again
            val d = doc.copy()
            val next = AtomicInteger(0)
            val failed = AtomicReference<Throwable?>()
            val t0 = System.nanoTime()
            workers.map { r ->
                Thread {
                    try {
                        while (failed.get() == null) {
                            val k = next.getAndIncrement()
                            if (k >= p.frames.size) break
                            r.render(p.src, d, p.frames[k], total)
                        }
                    } catch (e: Throwable) { failed.compareAndSet(null, e) }
                }.apply { start() }
            }.forEach { it.join() }
            failed.get()?.let { throw it }
            return (System.nanoTime() - t0) / 1e6 / p.frames.size
        }
    }

    private fun differ(a: IntArray, b: IntArray): Float {
        var n = 0
        for (k in a.indices) {
            val x = a[k]; val y = b[k]
            if (x == y) continue
            for (s in intArrayOf(0, 8, 16, 24)) if (kotlin.math.abs(((x ushr s) and 255) - ((y ushr s) and 255)) > 2) { n++; break }
        }
        return n * 100f / a.size
    }

    private fun measure(d: File, v: Variant): DebugSuite.Result {
        val was = Drawing.now()
        try {
            val p = load(d)
            val before = Side(p, Drawing(shortcuts = false, tendrils = false), v.export, p.doc)
            val after = Side(p, v.how, v.export, v.doc(p.doc))
            // the first frames prepare shaders and pictures; they also show whether the two look the same
            var off = 0f
            val seen = Worst("before", "now")
            for (i in setOf(p.frames.first(), p.frames[p.frames.size / 2])) {
                val x = before.frame(i); val y = after.frame(i)
                off = maxOf(off, differ(x, y)); seen.offer(x, y, p.size)
            }
            before.fill(); after.fill()
            MeshMap.inFrame.set(0); MeshMap.apart.set(0)
            val olds = ArrayList<Double>(); val news = ArrayList<Double>()
            repeat(rounds) { olds += before.fill(); news += after.fill(); news += after.fill(); olds += before.fill() }
            fun median(l: List<Double>) = l.sorted().let { (it[(it.size - 1) / 2] + it[it.size / 2]) / 2 }
            val a = median(olds); val b = median(news)
            // how much rounds of the same setting differ: a gain below that says nothing
            val spread = maxOf(olds.max() - olds.min(), news.max() - news.min()) * 100 / a
            val broken = GpuFx.enabled && !GpuFx.available && GpuFx.failReason != null
            val gain = (a - b) * 100 / a
            val text = "before %.1f, now %.1f ms/frame (%s %.0f%%, rounds vary by %.0f%%)".format(a, b, if (gain >= 0) "faster by" else "SLOWER by", kotlin.math.abs(gain), spread) +
                (if (v.same) "; %.2f%% of the pixels differ".format(off) else "; looks different in %.2f%% of the pixels (expected)".format(off)) +
                (if (v.how.mesh && MeshMap.inFrame.get() > 0) "; Bones: ${MeshMap.inFrame.get()} of ${MeshMap.inFrame.get() + MeshMap.apart.get()} meshes inside the frame" else "") +
                if (broken) "; the GPU failed: ${GpuFx.failReason}" else ""
            val ok = !broken && (!v.same || off <= 0.05f)
            return DebugSuite.Result(if (ok) DebugSuite.Status.INFO else DebugSuite.Status.FAIL, text + seen.note(), seen.sheet())
        } finally {
            was.apply()
            LayerCache.clear(); LayerHistory.clear()
        }
    }

    fun cases(): List<DebugSuite.Case> = dirs.flatMapIndexed { k, d ->
        val name = "${k + 1}. ${LabStore.meta(d).title.ifBlank { "Project" }}"
        listOf(
            DebugSuite.Case("$name: what it is") {
                val p = load(d)
                val fx = p.doc.elements.flatMap { e -> e.mods.filter { it.on } } + p.doc.camera.mods.filter { it.on }
                DebugSuite.Result(
                    DebugSuite.Status.INFO,
                    "${p.size} px, ${p.doc.elements.size} elements, ${fx.size} effects (${fx.map { it.type.name.lowercase() }.distinct().take(12).joinToString()}), " +
                        "${p.doc.drivers.size} curves, ${p.doc.output.frames} frames (${p.frames.size} drawn), ${ParallelFrames.workers(p.size).coerceIn(1, WORKERS)} workers",
                )
            },
        ) + variants.map { v -> DebugSuite.Case("$name: ${v.name}") { measure(d, v) } }
    }

    private companion object {
        const val LOW = 128
        const val HIGH = 2048
        /** As the editor's look-ahead workers. */
        const val WORKERS = 5
    }
}
