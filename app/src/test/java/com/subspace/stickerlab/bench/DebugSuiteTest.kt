package com.subspace.stickerlab.bench

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Settings → Debug on the CPU: its checks hold here, so a failure on a phone is the GPU's. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class DebugSuiteTest {
    @Test fun noCheckFailsOnTheCpu() {
        val bad = DebugSuite(240).tests().map { it.name to it.run() }.filter { it.second.status == DebugSuite.Status.FAIL }
        assertEquals(bad.joinToString("\n") { "${it.first}: ${it.second.detail}" }, 0, bad.size)
    }

    @Test fun theBenchmarksRun() {
        val s = DebugSuite(200)
        (s.benchmarks() + s.effects().take(3)).forEach { assertEquals(it.name, DebugSuite.Status.INFO, it.run().status) }
    }

    @Test fun theNodeBenchmarksRun() {
        val rows = DebugSuite(200).nodeBenchmarks()
        assertEquals("names are the baseline's keys", rows.size, rows.map { it.name }.toSet().size)
        rows.forEach { val r = it.run(); println("${it.name}: ${r.detail}"); assertEquals(it.name, DebugSuite.Status.INFO, r.status) }
    }
}
