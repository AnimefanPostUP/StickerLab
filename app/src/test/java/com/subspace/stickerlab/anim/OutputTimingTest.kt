package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.TimingLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Frames, frame rate and length: the locked one stays, the other two follow each other. */
class OutputTimingTest {
    private val base = OutputSettings(frames = 30, delayCs = 5) // 1.5 s at 20 fps

    @Test fun lockedRateKeepsFpsWhenFramesChange() {
        val o = base.locked(TimingLock.RATE).withFrames(60)
        assertEquals(60, o.frames); assertEquals(5, o.delayCs)
    }

    @Test fun lockedRateTurnsLengthIntoFrames() {
        val o = base.locked(TimingLock.RATE).withLength(300)
        assertEquals(60, o.frames); assertEquals(5, o.delayCs)
    }

    @Test fun lockedLengthTurnsFramesIntoFps() {
        val o = base.locked(TimingLock.LENGTH).withFrames(15)
        assertEquals(10, o.delayCs) // 1.5 s with 15 frames = 10 fps
        assertEquals(150, o.frames * o.delayCs)
    }

    @Test fun lockedLengthTurnsFpsIntoFrames() {
        val o = base.locked(TimingLock.LENGTH).withDelay(3)
        assertEquals(50, o.frames)
        assertEquals(150, o.frames * o.delayCs)
    }

    @Test fun lockedLengthDoesNotDriftOverManyChanges() {
        var o = base.locked(TimingLock.LENGTH)
        for (n in listOf(31, 17, 44, 23, 29, 30)) o = o.withFrames(n)
        // close to the length set (GIF delays are whole 1/100 s), and still aiming at it
        assertEquals(150, o.targetCs)
        assertTrue(kotlin.math.abs(o.frames * o.delayCs - 150) <= o.frames / 2 + 1)
        assertEquals(150, o.withFrames(30).frames * o.withFrames(30).delayCs)
    }

    @Test fun lockedFramesTurnsLengthIntoFps() {
        val o = base.locked(TimingLock.FRAMES).withLength(300)
        assertEquals(30, o.frames); assertEquals(10, o.delayCs)
    }

    @Test fun valuesStayInRange() {
        val o = base.locked(TimingLock.LENGTH).withLength(1000).withFrames(6)
        assertEquals(OutputSettings.MAX_DELAY_CS, o.delayCs)
        assertEquals(OutputSettings.MAX_FRAMES, base.locked(TimingLock.RATE).withLength(100_000).frames)
    }
}
