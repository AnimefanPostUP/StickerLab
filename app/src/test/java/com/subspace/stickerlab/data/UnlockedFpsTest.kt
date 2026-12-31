package com.subspace.stickerlab.data

import org.junit.Assert.assertEquals
import org.junit.Test

class UnlockedFpsTest {
    @Test
    fun sixtyFpsWebpDelaysKeepTheExactLength() {
        val o = OutputSettings(frames = 60).locked(TimingLock.FRAMES).withUnlocked(true).withFps(60)
        assertEquals(60f, o.fps)
        assertEquals(1000, (0 until o.frames).sumOf { o.frameMsAt(it) })
        assertEquals(2, o.delayCs) // GIF: the nearest it can do (50 fps)
    }

    @Test
    fun lockedLengthMovesFramesWhenTheRateChanges() {
        val o = OutputSettings(frames = 30, delayCs = 5).locked(TimingLock.LENGTH).withUnlocked(true).withFps(60)
        assertEquals(150, o.targetCs)
        assertEquals(90, o.frames)
    }

    @Test
    fun unlockedAllowsMoreFramesAndFps() {
        val o = OutputSettings().locked(TimingLock.RATE).withUnlocked(true).withFps(500).withFrames(5000)
        assertEquals(120f, o.fps)
        assertEquals(1200, o.frames)
        assertEquals(128, o.withUnlocked(false).frames)
        assertEquals(128, OutputSettings().locked(TimingLock.RATE).withFrames(5000).frames)
    }

    @Test
    fun lockingAgainGoesBackToGifDelays() {
        val o = OutputSettings().withUnlocked(true).withFps(25).withUnlocked(false)
        assertEquals(false, o.fpsUnlocked)
        assertEquals(4, o.delayCs)
    }
}
