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

    @Test fun theSpeedupsDrawTheSame() {
        val all = DebugSuite(240).let { it.shortcuts() + it.fastGpu() + it.gpuEffects() }.map { it.name to it.run() }
        all.forEach { println("${it.first}: ${it.second.status} ${it.second.detail}") }
        val bad = all.filter { it.second.status == DebugSuite.Status.FAIL }
        assertEquals(bad.joinToString("\n") { "${it.first}: ${it.second.detail}" }, 0, bad.size)
    }

    /** The ticks name runs by section and name: no two of a section share one. */
    @Test fun everyRunHasItsOwnName() {
        val s = DebugSuite(200)
        for (l in listOf(s.tests(), s.shortcuts() + s.fastGpu(), s.gpuEffects(), s.benchmarks(), s.effects())) assertEquals(l.map { it.name }.groupBy { it }.filter { it.value.size > 1 }.keys, emptySet<String>())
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

    @Test fun theProjectBenchmarksRun() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val sticker = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.RED) }
        val wobble = com.subspace.stickerlab.data.MotionSettings(wobble = com.subspace.stickerlab.data.Fx(true, 0.5f, 3))
        val doc = com.subspace.stickerlab.data.Migration.upgrade(com.subspace.stickerlab.data.AnimDoc()).let { d ->
            d.copy(
                editorSize = 128, output = d.output.copy(frames = 30, size = 160),
                elements = d.elements.map { it.copy(motion = wobble, mods = listOf(com.subspace.stickerlab.data.VisualMod.create(com.subspace.stickerlab.data.ModType.BLUR))) },
            )
        }
        com.subspace.stickerlab.data.LabStore.create(context, sticker, doc, "Mine")
        val results = DebugSuite(200).projectBenchmarks(context).map { it.name to it.run() }
        results.forEach { println("${it.first}: ${it.second.status} ${it.second.detail}") }
        assertEquals(listOf("Mine: speed", "Mine: what costs", "Mine: loop reuse"), results.map { it.first })
        assertEquals(listOf(DebugSuite.Status.INFO, DebugSuite.Status.INFO, DebugSuite.Status.PASS), results.map { it.second.status })
    }

    @Test fun theProjectComparisonListsEveryProjectAtBothSizes() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val sticker = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.RED) }
        com.subspace.stickerlab.data.LabStore.create(context, sticker, com.subspace.stickerlab.data.AnimDoc(), "Compared")
        val cases = projectDifferences(context)
        assertEquals(listOf("Compared: 512px", "Compared: 1024px", "Biggest differences"), cases.map { it.name })
        // (no GPU here: nothing to compare)
        assertEquals(cases.map { DebugSuite.Status.SKIP }, cases.map { it.run().status })
    }
}
