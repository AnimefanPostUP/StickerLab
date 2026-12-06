package com.subspace.stickerlab.anim

import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory

/**
 * Runs a loop over rows in strips on all cores at once (per-pixel work drawn on the CPU). Only for
 * work whose rows do not depend on each other and that keeps any scratch per thread.
 */
internal object Strips {
    private val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
    private val pool = Executors.newFixedThreadPool(cores, ThreadFactory { r ->
        Thread(r, "strips").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }
    })
    /** Fewer rows than this are not worth handing out. */
    private const val MIN_ROWS = 16

    /** [rows] rows (0 until [rows]) through [band] (rows from, until), in strips; returns when all are done. */
    fun run(rows: Int, band: (Int, Int) -> Unit) {
        val n = minOf(cores, rows / MIN_ROWS)
        if (n <= 1 || Thread.currentThread().name == "strips") { band(0, rows); return }
        // a few more strips than cores, so a slow (little) core does not hold up the rest
        val parts = n * 2
        val tasks = (0 until parts).map { k -> Callable { band(rows * k / parts, rows * (k + 1) / parts) } }
        pool.invokeAll(tasks).forEach { it.get() }
    }
}
