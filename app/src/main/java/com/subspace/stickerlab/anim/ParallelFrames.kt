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
internal object ParallelFrames {
    /**
     * How many frames are drawn at once: cores − 2, 1..5 (as the editor's ahead workers), but only
     * as many as the free Java heap holds at [size]² ([reserved] bytes already promised elsewhere).
     * One worker keeps about [PER_WORKER] full-frame arrays (its effects' reused buffers, the
     * read-back, the quantizer) and briefly needs a few more.
     */
    fun workers(size: Int, reserved: Long = 0L): Int {
        val rt = Runtime.getRuntime()
        val free = rt.maxMemory() - (rt.totalMemory() - rt.freeMemory()) - reserved
        val perWorker = size.toLong() * size * 4 * PER_WORKER
        val fit = (free * 2 / 3 / perWorker).toInt()
        return minOf((rt.availableProcessors() - 2).coerceIn(1, 5), fit).coerceAtLeast(1)
    }

    private const val PER_WORKER = 8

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
    ) = coroutineScope {
        // let go of each slot once its frame is written (else every frame of the export stays in memory)
        val results = arrayOfNulls<CompletableDeferred<T>>(n).also { for (i in 0 until n) it[i] = CompletableDeferred() }
        val next = AtomicInteger(0)
        // frames ahead of the one being written: bounds the memory
        val ahead = Semaphore(workers + 1)
        val jobs = List(workers.coerceAtMost(n.coerceAtLeast(1))) {
            launch(Dispatchers.Default) {
                val r = FrameRenderer(size, keepLayers = true)
                val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val st = state()
                while (true) {
                    ahead.acquire()
                    val i = next.getAndIncrement()
                    if (i >= n) { ahead.release(); break }
                    coroutineContext.ensureActive()
                    val res = runCatching { draw(r, i, out); finish(st, out) }
                    val d = results[i] ?: break
                    res.fold({ d.complete(it) }, { d.completeExceptionally(it) })
                }
            }
        }
        for (i in 0 until n) {
            val v = results[i]!!.await()
            results[i] = null
            ahead.release()
            use(i, v)
            if (i % LOG_EVERY == 0 || i == n - 1) logMemory(i, n, workers)
        }
        jobs.forEach { it.join() }
    }
}
