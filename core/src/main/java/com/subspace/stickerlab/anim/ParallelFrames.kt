package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

/**
 * Exports draw their frames on several renderers at once (as the editor's ahead workers do) and
 * hand them on in order. Each worker has its own [FrameRenderer] (kept layers on, so what looks
 * the same in many frames is drawn once, see [LayerCache]) and also does the per-frame work after
 * drawing ([finish]: quantizing, color conversion), which is just as slow on the CPU.
 */
object ParallelFrames {
    /**
     * Threads for frame workers (exports, the editor's frames ahead of playback): their renders
     * block for the whole frame, so they are kept off [Dispatchers.Default] (one thread per core).
     * There they filled every thread, and whatever else waited for one (the editor's live frame,
     * its marks) waited until they ran out of frames: playback stood still for a second or two
     * after every edit. A view of [Dispatchers.IO] (threads made as needed) that each caller limits
     * to its own count; it also lets more workers than cores run at once.
     */
    fun workerThreads(n: Int) = Dispatchers.IO.limitedParallelism(n.coerceAtLeast(1))

    /**
     * How many frames are drawn at once: cores − 2, 1..5 (as the editor's ahead workers), but only
     * as many as the free Java heap holds at [size]² ([reserved] bytes already promised elsewhere).
     * One worker keeps about [PER_WORKER] full-frame arrays (its effects' reused buffers, the
     * read-back, the quantizer) and briefly needs a few more.
     */
    fun workers(size: Int, reserved: Long = 0L, export: Boolean = false): Int {
        custom.takeIf { it > 0 }?.let { return it }
        val rt = Runtime.getRuntime()
        val free = rt.maxMemory() - (rt.totalMemory() - rt.freeMemory()) - reserved
        val perWorker = size.toLong() * size * 4 * PER_WORKER
        val fit = (free * 3 / 4 / perWorker).toInt()
        // an export has the app to itself (the preview waits): one more core, up to 6
        val cores = if (export) (rt.availableProcessors() - 1).coerceIn(1, 6) else (rt.availableProcessors() - 2).coerceIn(1, 5)
        // exports run through the HeapGate of [run], which thins out heavy frames as they come:
        // the up-front guess only for the editor's ahead workers (no gate there)
        if (export && gated) return cores
        return minOf(cores, fit).coerceAtLeast(1)
    }

    /** Exports size their workers by the cores and let the [HeapGate] watch the heap (debug switch for A/B runs). */
    @Volatile var gated = true

    /** A fixed worker count from the settings (experimental; no memory check), 0 = automatic. */
    @Volatile var custom = 0

    /** Full-frame arrays one worker needs at its peak, since the effects borrow from the [ScratchPool]. */
    private const val PER_WORKER = 6

    /**
     * Lets as many frames be drawn at once as the Java heap holds, measured while drawing instead
     * of guessed up front: a frame only starts while the heap is below [HIGH] of its maximum (or
     * when nothing else is drawn), and a frame that runs out of memory is drawn again once the
     * others are done (alone, with the scratch arrays let go). So exports can start with many
     * workers: light frames (mostly GPU, native read-back) all run at once, heavy CPU effects
     * thin out on their own.
     */
    private class HeapGate {
        private val active = AtomicInteger(0)
        private val rt = Runtime.getRuntime()

        private fun used() = rt.totalMemory() - rt.freeMemory()

        /** Enters when nothing else is drawn, or (unless [alone]) while the heap has room. */
        private fun tryEnter(alone: Boolean): Boolean = synchronized(this) {
            val n = active.get()
            if (n == 0 || (!alone && used() < rt.maxMemory() * HIGH)) { active.incrementAndGet(); true } else false
        }

        suspend fun <T> run(frame: () -> Result<T>): Result<T> {
            while (!tryEnter(alone = false)) kotlinx.coroutines.delay(4)
            try {
                val r = frame()
                if (r.exceptionOrNull() !is OutOfMemoryError) return r
            } finally {
                active.decrementAndGet()
            }
            // out of memory: once the others are done, again alone
            throttled.incrementAndGet()
            ScratchPool.clear()
            System.gc()
            while (!tryEnter(alone = true)) kotlinx.coroutines.delay(4)
            try { return frame() } finally { active.decrementAndGet() }
        }
    }

    /** Frames drawn again after running out of memory (since the app started; for the bench). */
    val throttled = AtomicInteger(0)

    /** Share of the maximum Java heap above which no further frame starts. */
    private const val HIGH = 0.7

    /** Logs the memory (Java heap, native, kept GPU layers) every [LOG_EVERY] frames to StickerLabPerf. */
    private const val LOG_EVERY = 10

    private fun logMemory(i: Int, n: Int, workers: Int) {
        val rt = Runtime.getRuntime()
        val used = rt.totalMemory() - rt.freeMemory()
        val native = android.os.Debug.getNativeHeapAllocatedSize()
        val lc = LayerCache.stats()
        android.util.Log.d(
            "StickerLabPerf", "export frame %d/%d, %d workers: java %d / %d MB, native %d MB, gpu layers %d MB (%d)".format(
                i + 1, n, workers, used shr 20, rt.maxMemory() shr 20, native shr 20, lc.used shr 20, lc.layers,
            ),
        )
    }

    /**
     * Draws frames 0 until [n] ([draw]: renderer, index, the bitmap to draw into) with [workers] renderers of [size]²,
     * turns each into a [T] with [finish] (on the worker) and gives them to [use] in order, on the
     * caller. At most [workers] + 1 frames are drawn or wait at a time.
     */
    suspend fun <S, T> run(
        n: Int, size: Int, workers: Int,
        draw: (FrameRenderer, Int, Bitmap) -> Unit,
        /** Each worker's own buffers for [finish], made once and reused for all its frames. */
        state: () -> S,
        finish: (S, Bitmap) -> T,
        use: suspend (Int, T) -> Unit,
        /** The frames repeat after this many ([LoopPeriod]): only those are drawn, then used again. */
        period: Int = n,
    ) {
        class Worker { val r = FrameRenderer(size, keepLayers = true, exact = true); val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); val st = state() }
        frames(n, workers, { Worker() }, { w, i -> draw(w.r, i, w.out); finish(w.st, w.out) }, use, period)
    }

    /** As [run]: [worker] makes what each worker draws with, [frame] draws frame i with it. */
    suspend fun <W, T> frames(n: Int, workers: Int, worker: () -> W, frame: (W, Int) -> T, use: suspend (Int, T) -> Unit, period: Int = n) = coroutineScope {
        val drawn = period.coerceIn(1, maxOf(n, 1))
        val again = if (drawn < n) ArrayList<T>(drawn) else null
        // let go of each slot once its frame is written (else every frame of the export stays in memory)
        val results = arrayOfNulls<CompletableDeferred<T>>(drawn).also { for (i in 0 until drawn) it[i] = CompletableDeferred() }
        val next = AtomicInteger(0)
        // frames ahead of the one being written: bounds the memory
        val ahead = Semaphore(workers + 1)
        val gate = HeapGate()
        val count = workers.coerceAtMost(drawn)
        val threads = workerThreads(count)
        val jobs = List(count) {
            launch(threads) {
                val w = worker()
                while (true) {
                    ahead.acquire()
                    val i = next.getAndIncrement()
                    if (i >= drawn) { ahead.release(); break }
                    coroutineContext.ensureActive()
                    val res = gate.run { runCatching { frame(w, i) } }
                    val d = results[i] ?: break
                    res.fold({ d.complete(it) }, { d.completeExceptionally(it) })
                }
            }
        }
        for (i in 0 until n) {
            val v = if (i < drawn) {
                results[i]!!.await().also { results[i] = null; ahead.release(); again?.add(it) }
            } else again!![i % drawn]
            use(i, v)
            if (i % LOG_EVERY == 0 || i == n - 1) logMemory(i, n, workers)
        }
        jobs.forEach { it.join() }
    }
}
