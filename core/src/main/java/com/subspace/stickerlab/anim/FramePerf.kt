package com.subspace.stickerlab.anim

import android.util.Log
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Where the time of drawing frames goes (wall clock), summed over all render threads by label
 * (a step of the frame, an element, an effect type) and logged as "StickerLabPerf" every
 * [EVERY] frames, the largest first. Labels nest (an element's time holds its effects').
 */
object FramePerf {
    private const val EVERY = 40
    private val sums = ConcurrentHashMap<String, AtomicLong>()
    private val counts = ConcurrentHashMap<String, AtomicLong>()
    private val frames = AtomicInteger()

    inline fun <T> time(label: String, block: () -> T): T {
        val t0 = System.nanoTime()
        try { return block() } finally { add(label, System.nanoTime() - t0) }
    }

    fun add(label: String, nanos: Long) {
        sums.getOrPut(label) { AtomicLong() }.addAndGet(nanos)
        counts.getOrPut(label) { AtomicLong() }.incrementAndGet()
    }

    /** Off: frames are only counted, the sums logged by [flush] (the debug benchmark, one log per phase). */
    @Volatile var auto = true

    /** A frame is done: every [EVERY] frames the sums per frame are logged and start again. */
    fun frameDone() {
        if (frames.incrementAndGet() < EVERY || !auto) return
        flush("")
    }

    /** Forgets the sums so far (the benchmark: the next [flush] covers one frame). */
    fun reset() {
        frames.set(0)
        sums.values.forEach { it.set(0) }
        counts.values.forEach { it.set(0) }
    }

    /** The sums so far by label: time (ns) and calls. */
    fun sums(): Map<String, Pair<Long, Long>> = sums.entries.associate { (k, v) -> k to (v.get() to (counts[k]?.get() ?: 0L)) }.filterValues { it.second > 0 }

    /** Logs the sums per frame since the last log ([title] first) and starts again. */
    fun flush(title: String) {
        val n = frames.getAndSet(0).coerceAtLeast(1)
        val rows = sums.entries.map { (k, v) -> Triple(k, v.getAndSet(0), counts[k]?.getAndSet(0) ?: 0L) }
            .filter { it.second > 0 }.sortedByDescending { it.second }
        val text = rows.take(30).joinToString("\n") { (k, ns, c) -> "  %-28s %8.1f ms/frame  (%d calls)".format(k, ns / 1e6 / n, c) }
        Log.d("StickerLabPerf", "$title frame time per label, $n frames:\n$text")
    }
}
