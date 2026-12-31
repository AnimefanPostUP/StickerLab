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

    @Test fun lengthAndRateAreLockedAtFirst() {
        assertEquals(listOf(TimingLock.LENGTH, TimingLock.RATE), base.held)
        // each of them stays when the other is changed, the frames follow
        base.withLength(300).let { assertEquals(60, it.frames); assertEquals(5, it.delayCs); assertEquals(300, it.targetCs) }
        base.withDelay(3).let { assertEquals(50, it.frames); assertEquals(150, it.actualCs) }
        assertTrue(base.follows(TimingLock.FRAMES)); assertEquals(base, base.withFrames(60))
        // a project where something else was locked keeps that alone
        assertEquals(listOf(TimingLock.FRAMES), OutputSettings(lock = TimingLock.FRAMES).held)
    }

    @Test fun twoLocksAtMost() {
        val o = base.toggled(TimingLock.FRAMES)
        assertEquals(listOf(TimingLock.RATE, TimingLock.FRAMES), o.held)
        o.withDelay(10).let { assertEquals(30, it.frames); assertEquals(300, it.actualCs) }
        o.withFrames(60).let { assertEquals(5, it.delayCs); assertEquals(300, it.actualCs) }
        assertEquals(o, o.withLength(300))
        assertEquals(emptyList<TimingLock>(), o.toggled(TimingLock.RATE).toggled(TimingLock.FRAMES).held)
    }

    @Test fun theOtherTwoShareAChange() {
        val u = OutputSettings(frames = 40, delayCs = 5).withUnlocked(true) // 2 s at 20 fps
        // four times as long: twice the frames at half the rate
        u.locked(TimingLock.LENGTH).withLength(800).let { assertEquals(80, it.frames); assertEquals(10, it.freeFps); assertEquals(800, it.targetCs) }
        // four times the frames: twice the rate, twice as long
        u.locked(TimingLock.FRAMES).withFrames(160).let { assertEquals(40, it.freeFps); assertEquals(400, it.actualCs) }
        // four times the rate: twice the frames, half as long
        u.locked(TimingLock.RATE).withFps(80).let { assertEquals(80, it.frames); assertEquals(100, it.actualCs) }
        // on a GIF's delays, too; and with none locked
        base.locked(TimingLock.LENGTH).withLength(600).let { assertEquals(10, it.delayCs); assertEquals(60, it.frames) }
        base.locked().withLength(600).let { assertEquals(10, it.delayCs); assertEquals(60, it.frames) }
    }

    @Test fun valuesStayInRange() {
        val o = base.locked(TimingLock.LENGTH).withLength(1000).withFrames(6)
        assertEquals(OutputSettings.MAX_DELAY_CS, o.delayCs)
        assertEquals(OutputSettings.MAX_FRAMES, base.locked(TimingLock.RATE).withLength(100_000).frames)
    }
}
