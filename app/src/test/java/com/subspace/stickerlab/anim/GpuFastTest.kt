package com.subspace.stickerlab.anim

import org.junit.Assert.assertEquals
import org.junit.Test

/** The two fast-path settings are apart, and hold on every thread (the editor's and an export's). */
class GpuFastTest {
    private fun now() = listOf(GpuFast.textures, GpuFast.mesh, GpuFast.light, GpuFast.copies, GpuFast.passes)

    @Test fun eachSettingSwitchesItsOwnPaths() {
        val on = GpuFast.on
        val approximate = GpuFast.approximate
        try {
            GpuFast.set(same = true, approximately = false)
            assertEquals(List(5) { false }, now())
            assertEquals("", GpuFast.keyMark)
            GpuFast.set(same = false, approximately = true)
            assertEquals(false, GpuFast.direct)
            assertEquals("|approx", GpuFast.keyMark)
            var there = emptyList<Boolean>()
            Thread { there = now() }.apply { start(); join() }
            assertEquals(List(5) { true }, there)
        } finally {
            GpuFast.set(on, approximate)
        }
    }
}
