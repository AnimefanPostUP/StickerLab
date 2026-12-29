package com.subspace.stickerlab.bench

import android.content.Context
import android.graphics.Bitmap
import com.subspace.stickerlab.anim.Drawing
import com.subspace.stickerlab.anim.FrameRenderer
import com.subspace.stickerlab.anim.GpuFx
import com.subspace.stickerlab.anim.ImageCache
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.data.EffectType
import java.io.File
import kotlin.math.ceil

/*
 * Settings → Debug → Exact vs fast: every project drawn twice, the exact way and with all the fast
 * paths (the approximate ones too), at sizes the editor and exports use. Projects are only read.
 * Both sides draw with nothing kept, so what differs is the paths alone.
 */

private const val FRAMES = 15
private val SIZES = intArrayOf(512, 1024)

/** One project at one size, for the list of the biggest differences. */
private class Found(val what: String, val largest: Int, val clear: Float, val visible: Float)

private fun pixels(r: FrameRenderer, b: Bitmap): IntArray {
    val soft = if (b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b
    return IntArray(r.size * r.size).also { soft.getPixels(it, 0, r.size, 0, 0, r.size, r.size) }
}

/** [tendrils]: not the fast paths of the settings, but Shadow tendrils on the CPU, as they were, and on the GPU, as they are drawn. */
private fun compare(dir: File, name: String, px: Int, found: MutableList<Found>, tendrils: Boolean = false): DebugSuite.Result {
    if (!GpuFx.available) return DebugSuite.Result(DebugSuite.Status.SKIP, "no GPU here")
    val doc = LabStore.loadDoc(dir)
    val names = (LabStore.images(dir) + doc.elements.map { it.image }.filter { it.isNotEmpty() }).distinct()
    val images = names.mapNotNull { n -> runCatching { n to LabStore.loadImage(dir, n) }.getOrNull() }.toMap()
    val src = ImageCache({ images }) { el -> ceil(px * el.transform.size * el.transform.maxScale.coerceAtMost(2.5f) * 1.25f).toInt() }
    val n = doc.output.frames.coerceAtLeast(1)
    val count = minOf(n, FRAMES)
    val was = Drawing.now()
    try {
        val exact = Drawing(shortcuts = true, tendrils = !tendrils)
        val fast = if (tendrils) exact.copy(tendrils = true) else exact.fast()
        val renderer = FrameRenderer(px)
        fun draw(how: Drawing, i: Int): Pair<IntArray, Double> {
            how.apply()
            val t0 = System.nanoTime()
            val b = renderer.render(src, doc, i, n)
            val ms = (System.nanoTime() - t0) / 1e6
            return pixels(renderer, b) to ms
        }
        draw(exact, 0); draw(fast, 0) // shaders and pictures are prepared
        val seen = if (tendrils) Worst("CPU (before)", "GPU (now)") else Worst("exact", "fast")
        var largest = 0
        var clear = 0f
        var visible = 0f
        var at = 0
        var exactMs = 0.0
        var fastMs = 0.0
        var unsteady = false
        for (k in 0 until count) {
            val i = k * n / count
            // in turns first, so that a phone getting warmer slows both alike
            val one = draw(if (k % 2 == 0) exact else fast, i)
            val two = draw(if (k % 2 == 0) fast else exact, i)
            val (a, b) = if (k % 2 == 0) one to two else two to one
            exactMs += a.second; fastMs += b.second
            var top = 0; var over8 = 0; var over24 = 0
            for (p in a.first.indices) {
                val d = Worst.seen(a.first[p], b.first[p])
                if (d > top) top = d
                if (d > 8) { over8++; if (d > 24) over24++ }
            }
            val share = over8 * 100f / a.first.size
            if (share > visible || (share == visible && top > largest)) {
                at = i
                // the exact way twice: does the frame differ from itself?
                val again = draw(exact, i).first
                unsteady = a.first.indices.count { Worst.seen(a.first[it], again[it]) > 8 } > a.first.size / 1000
            }
            visible = maxOf(visible, share)
            clear = maxOf(clear, over24 * 100f / a.first.size)
            largest = maxOf(largest, top)
            seen.offer(a.first, b.first, px)
        }
        if (!GpuFx.available) return DebugSuite.Result(DebugSuite.Status.FAIL, "the GPU failed: ${GpuFx.failReason}")
        // which path it is: each alone on the worst frame, and the effects there are
        val why = if (clear <= 0.5f || tendrils) "" else {
            val a = draw(exact, at).first
            val alone = listOf(
                "frames" to exact.copy(frames = true), "reads" to exact.copy(reads = true), "direct" to exact.copy(direct = true), "textures" to exact.copy(textures = true),
                "Bones" to exact.copy(mesh = true), "Glare" to exact.copy(light = true), "Neon edges/Relight" to exact.copy(passes = true),
            ).map { (what, how) -> val b = draw(how, at).first; what to a.indices.count { Worst.seen(a[it], b[it]) > 8 } * 100f / a.size }.filter { it.second >= 0.05f }
            val effects = (doc.elements.filter { it.visible }.flatMap { it.mods } + doc.camera.mods).filter { it.on }.groupingBy { it.spec.label }.eachCount()
            " · one path alone (off by more than 8): " + alone.joinToString { "${it.first} %.2f%%".format(it.second) }.ifEmpty { "none, only together" } +
                " · effects: " + effects.entries.joinToString { if (it.value > 1) "${it.value}× ${it.key}" else it.key }
        }
        if (!tendrils) found += Found("$name ${px}px", largest, clear, visible)
        val text = "$count of $n frames: largest step $largest of 255; at worst %.2f%% of a frame off by more than 8, %.2f%% by more than 24 (frame $at)".format(visible, clear) +
            " · exact ${"%.1f".format(exactMs / count)}, fast ${"%.1f".format(fastMs / count)} ms/frame" +
            (if (unsteady) " · NOTE: the exact way differs from itself on that frame, so not all of this is the fast paths" else "") + why
        return DebugSuite.Result(if (clear <= 0.5f) DebugSuite.Status.PASS else DebugSuite.Status.FAIL, text, seen.sheet())
    } finally {
        was.apply()
    }
}

fun projectDifferences(context: Context): List<DebugSuite.Case> {
    val dirs = LabStore.list(context).sortedByDescending { runCatching { LabStore.meta(it).changedAt }.getOrDefault(0L) }
    if (dirs.isEmpty()) return listOf(DebugSuite.Case("Exact vs fast") { DebugSuite.Result(DebugSuite.Status.SKIP, "there are no projects") })
    val found = ArrayList<Found>()
    val seen = HashMap<String, Int>()
    val cases = dirs.flatMap { d ->
        val title = runCatching { LabStore.meta(d).title }.getOrDefault("").ifBlank { "Untitled" }
        val times = seen.merge(title, 1, Int::plus)!!
        val name = if (times > 1) "$title ($times)" else title
        val doc = runCatching { LabStore.loadDoc(d) }.getOrNull()
        val tendrils = doc != null && (doc.elements.filter { it.visible }.flatMap { it.mods } + doc.camera.mods).any { it.on && it.type == EffectType.SHADOW_TENDRILS }
        SIZES.map { px -> DebugSuite.Case("$name: ${px}px") { compare(d, name, px, found) } } +
            // always on the GPU: the same in both of the lines above
            if (tendrils) SIZES.map { px -> DebugSuite.Case("Shadow tendrils, CPU and GPU, $name: ${px}px") { compare(d, name, px, found, tendrils = true) } } else emptyList()
    }
    return cases + DebugSuite.Case("Biggest differences") {
        if (found.isEmpty()) return@Case DebugSuite.Result(DebugSuite.Status.SKIP, "nothing was compared")
        val order = found.sortedWith(compareByDescending<Found> { it.clear }.thenByDescending { it.visible }.thenByDescending { it.largest })
        DebugSuite.Result(
            DebugSuite.Status.INFO,
            "${found.count { it.visible == 0f }} of ${found.size} have no pixel off by more than 8 · most different: " +
                order.take(5).joinToString { "${it.what} (%.2f%% over 24, %.2f%% over 8, largest ${it.largest})".format(it.clear, it.visible) },
        )
    }
}
