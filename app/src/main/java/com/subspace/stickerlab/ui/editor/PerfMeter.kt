package com.subspace.stickerlab.ui.editor

import android.os.Debug
import com.subspace.stickerlab.anim.LayerCache

/**
 * What the performance overlay shows (Settings → "Show performance"): memory and frame times of
 * the editor's preview, over the last half second or so. Times in ms, sizes in MB; NaN = nothing
 * measured lately (e.g. every frame came from the cache, so none was drawn).
 */
data class PerfStats(
    /** The app's whole memory (PSS), of it on the graphics chip, and the Java heap. */
    val ramMb: Int,
    val graphicsMb: Int,
    val javaMb: Int,
    /** Kept element layers ([LayerCache]): held / allowed, their number, share of lookups found. */
    val layersMb: Int,
    val layersBudgetMb: Int,
    val layers: Int,
    /** Share of layer lookups found lately; -1 = none looked up (nothing drawn). */
    val layerHitPct: Int,
    /** Finished preview frames kept of the loop's [frames]; [framesMb] with those of earlier documents (undo). */
    val framesCached: Int,
    val frames: Int,
    val framesMb: Int,
    /** Drawing one frame for the screen, and one ahead of playback. */
    val drawMs: Double,
    val aheadMs: Double,
    /** Time between frames put on screen while playing (average, worst) and what the GIF asks for. */
    val frameMs: Double,
    val frameMaxMs: Double,
    val targetMs: Int,
    /** From an edit until a frame showing it is on screen. */
    val editMs: Double,
)

/** Collects the numbers for [PerfStats]. Times are noted from any thread. */
internal class PerfMeter {
    /** Average and worst of the times noted since the last [take]. */
    private class Window {
        private var sum = 0.0
        private var max = 0.0
        private var n = 0
        private var last = Double.NaN
        private var lastMax = Double.NaN

        @Synchronized fun add(ms: Double) { sum += ms; n++; if (ms > max) max = ms }

        /** Average and worst since the last call; the last ones again when nothing was noted (until [STALE] calls). */
        @Synchronized fun take(): Pair<Double, Double> {
            if (n > 0) { last = sum / n; lastMax = max; idle = 0 } else if (++idle > STALE) { last = Double.NaN; lastMax = Double.NaN }
            sum = 0.0; max = 0.0; n = 0
            return last to lastMax
        }
        private var idle = 0
    }

    private val draw = Window()
    private val ahead = Window()
    private val interval = Window()
    private val edit = Window()

    fun drawn(nanos: Long) = draw.add(nanos / 1e6)
    fun drawnAhead(nanos: Long) = ahead.add(nanos / 1e6)

    // main thread (the preview loop)
    private var latestDoc: Any? = null
    private var changedAt = 0L
    private var lastShown = 0L

    /** The preview loop sees document [doc] (an edit when it is a new one). */
    fun seen(doc: Any) {
        if (doc === latestDoc) return
        latestDoc = doc
        // from the first change not on screen yet: what the user waits for
        if (changedAt == 0L) changedAt = System.nanoTime()
    }

    /** A frame of [doc] went on screen ([playing]: counts for the time between frames). */
    fun shown(doc: Any, playing: Boolean) {
        val now = System.nanoTime()
        if (playing && lastShown != 0L) interval.add((now - lastShown) / 1e6)
        lastShown = if (playing) now else 0L
        if (doc === latestDoc && changedAt != 0L) { edit.add((now - changedAt) / 1e6); changedAt = 0L }
    }

    private var mem = Triple(0, 0, 0)
    private var memAt = 0L
    private var hits = 0L
    private var misses = 0L
    private var hitPct = -1
    private var hitIdle = 0

    /**
     * The numbers now (memory read at most once a second: reading it takes a few ms), with
     * [framesHeld] frames of [frameBytes] kept in all. Background thread.
     */
    fun take(framesCached: Int, frames: Int, framesHeld: Int, frameBytes: Long, targetMs: Int): PerfStats {
        val now = System.nanoTime()
        if (now - memAt > 1_000_000_000L) {
            memAt = now
            val mi = Debug.MemoryInfo()
            Debug.getMemoryInfo(mi)
            val gfx = mi.getMemoryStat("summary.graphics")?.toIntOrNull() ?: 0
            val rt = Runtime.getRuntime()
            mem = Triple(mi.totalPss / 1024, gfx / 1024, ((rt.totalMemory() - rt.freeMemory()) shr 20).toInt())
        }
        val ls = LayerCache.stats()
        val dh = ls.hits - hits; val dm = ls.misses - misses
        hits = ls.hits; misses = ls.misses
        if (dh + dm > 0) { hitPct = (dh * 100 / (dh + dm)).toInt(); hitIdle = 0 } else if (++hitIdle > STALE) hitPct = -1
        val (d, _) = draw.take()
        val (a, _) = ahead.take()
        val (f, fMax) = interval.take()
        val (e, _) = edit.take()
        return PerfStats(
            mem.first, mem.second, mem.third,
            (ls.used shr 20).toInt(), (ls.budget shr 20).toInt(), ls.layers, hitPct,
            framesCached, frames, (framesHeld * frameBytes shr 20).toInt(),
            d, a, f, fMax, targetMs, e,
        )
    }

    private companion object {
        /** Calls of [Window.take] without news before a value is shown as not measured. */
        const val STALE = 6
    }
}
