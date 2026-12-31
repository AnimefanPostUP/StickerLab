package com.subspace.stickerlab.data

import com.subspace.stickerlab.anim.SpriteSheets
import com.subspace.stickerlab.gif.GifEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The frame count fitted to spritesheets: the own count and the length stay, every picture gets the same time. */
class FrameFitTest {
    private fun doc(o: OutputSettings, vararg sheets: SpriteSheet) =
        AnimDoc(version = Migration.VERSION, output = o, elements = sheets.mapIndexed { i, s -> Element(id = "e$i", sheet = s) })
    private val eight = SpriteSheet(on = true, cols = 4, rows = 2)

    @Test fun eightPicturesInThirtyFrames() {
        val d = FrameFit.apply(doc(OutputSettings(frames = 30, delayCs = 5), eight)); val o = d.output
        assertEquals(32, o.frames); assertEquals(30, o.ownFrames); assertEquals(2, o.fitAdd)
        assertEquals(1.5f, o.seconds, 1e-4f); assertEquals(150, o.actualCs)
        assertEquals(150, (0 until o.frames).sumOf { o.frameCsAt(it) }); assertEquals(1500, (0 until o.frames).sumOf { o.frameMsAt(it) })
        val shown = (0 until o.frames).groupingBy { SpriteSheets.index(eight, it / o.frames.toFloat(), o.seconds) }.eachCount()
        assertEquals(setOf(4), shown.values.toSet()); assertEquals(8, shown.size)
        // worked out again from the own count: it does not creep
        assertSame(d, FrameFit.apply(d))
        assertEquals(30, FrameFit.apply(d.copy(elements = emptyList())).output.frames)
        assertEquals(30, FrameFit.apply(d.copy(output = o.copy(fitSheets = false))).output.frames)
    }

    @Test fun aChangeStartsFromTheOwnCount() {
        val d = FrameFit.apply(doc(OutputSettings(frames = 30, delayCs = 5), eight))
        val o = FrameFit.apply(d.copy(output = d.output.locked(TimingLock.RATE).withFrames(20))).output
        assertEquals(20, o.ownFrames); assertEquals(0, o.frames % 8); assertEquals(1f, o.seconds, 1e-4f)
        val l = d.output.locked(TimingLock.LENGTH)
        assertEquals(150, l.lengthCs); assertEquals(150, l.withFrames(25).actualCs)
    }

    @Test fun stepsAndLimits() {
        assertEquals(2, FrameFit.add(30, emptyList(), 4, 15, 60))
        assertEquals(0, FrameFit.add(30, emptyList(), 1, 15, 60))
        // both sheets, when there is a count for both
        assertEquals(0, (30 + FrameFit.add(30, listOf(8, 12), 1, 15, 60)) % 24)
        // a sheet with more pictures than frames: every second one is even, too
        assertEquals(0, FrameFit.add(24, listOf(48), 1, 12, 48))
        // 50 fps already: a GIF cannot get more frames in the same time
        val o = FrameFit.apply(doc(OutputSettings(frames = 30, delayCs = 2), eight)).output
        assertTrue(o.frames <= 30 && o.frames % 8 == 0); assertEquals(60, (0 until o.frames).sumOf { o.frameCsAt(it) })
        // without sheets nothing changes at all
        val plain = doc(OutputSettings(frames = 30)); assertSame(plain, FrameFit.apply(plain))
    }

    @Test fun anEncodedFrameTakesAnotherDelay() {
        val b = byteArrayOf(0x21, 0xF9.toByte(), 4, 9, 5, 0, 0, 0, 0x2C)
        val c = GifEncoder.withDelay(b, 300)
        assertEquals(300, (c[4].toInt() and 255) or ((c[5].toInt() and 255) shl 8)); assertEquals(5, b[4].toInt())
    }
}
