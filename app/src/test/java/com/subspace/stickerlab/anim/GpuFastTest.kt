package com.subspace.stickerlab.anim

import org.junit.Assert.assertEquals
import org.junit.Test

/** The approximate GPU paths are the editor's only. */
class GpuFastTest {
    private fun now() = listOf(GpuFast.texturesNow, GpuFast.meshNow, GpuFast.lightNow)

    @Test fun exportsNeverDrawApproximately() {
        val on = GpuFast.on
        val approximate = GpuFast.approximate
        try {
            GpuFast.set(same = true, approximately = false)
            assertEquals(listOf(false, false, false), now())
            assertEquals("", GpuFast.keyMark)
            GpuFast.set(same = false, approximately = true)
            assertEquals(listOf(true, true, true), now())
            assertEquals("|approx", GpuFast.keyMark)
            GpuFast.exactly(true) {
                GpuFast.exactly(false) { assertEquals(listOf(false, false, false), now()) }
                assertEquals("", GpuFast.keyMark)
            }
            assertEquals(listOf(true, true, true), now())
            // another thread (the editor) is not held back by an export's
            GpuFast.exactly(true) {
                var there = emptyList<Boolean>()
                Thread { there = now() }.apply { start(); join() }
                assertEquals(listOf(true, true, true), there)
            }
        } finally {
            GpuFast.set(on, approximate)
        }
    }
}
