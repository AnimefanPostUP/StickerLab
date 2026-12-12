package com.subspace.stickerlab.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** [OutputSettings.alphaClip]: hard cut at the threshold, soft ramp with less hardness. */
class AlphaClipTest {
    private fun px(a: Int) = (a shl 24) or 0x336699

    @Test fun hardCutsAtTheThreshold() {
        val p = intArrayOf(px(0), px(100), px(127), px(128), px(200), px(255))
        OutputSettings(clipAt = 0.5f, clipHardness = 1f).alphaClip(p)
        assertEquals(listOf(0, 0, 0, 255, 255, 255), p.map { it ushr 24 })
        assertEquals("color kept", 0x336699, p[3] and 0xFFFFFF)
        assertEquals("transparent = 0", 0, p[1])
    }

    @Test fun thresholdMoves() {
        val p = intArrayOf(px(60), px(80))
        OutputSettings(clipAt = 0.25f).alphaClip(p)
        assertEquals(listOf(0, 255), p.map { it ushr 24 })
    }

    @Test fun softRampsAroundTheThreshold() {
        val p = intArrayOf(px(10), px(128), px(250))
        OutputSettings(clipAt = 0.5f, clipHardness = 0f).alphaClip(p)
        assertEquals(0, p[0] ushr 24)
        assertTrue((p[1] ushr 24) in 100..156)
        assertEquals(255, p[2] ushr 24)
    }

    @Test fun defaultsClipOnlyGif() {
        val o = OutputSettings()
        assertTrue(o.clipGif && !o.clipWebp && !o.clipPng && o.clipHardness == 1f)
    }
}
