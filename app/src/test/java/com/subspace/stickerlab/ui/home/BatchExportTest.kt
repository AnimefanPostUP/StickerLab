package com.subspace.stickerlab.ui.home

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.subspace.stickerlab.anim.GifExport
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.ui.editor.ExportFormat
import com.subspace.stickerlab.ui.editor.RealEditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Exporting many projects: the format, and the doubled frame rate. */
@RunWith(RobolectricTestRunner::class)
class BatchExportTest : RealEditor() {
    private fun delays(o: OutputSettings) = (0 until o.frames).map { o.frameCsAt(it) }

    @Test fun twiceTheFramesInTheSameTime() {
        val o = OutputSettings(delayCs = 5, frames = 30)
        for (gif in listOf(true, false)) o.doubled(gif).let { assertEquals(60, it.frames); assertEquals(40f, it.fps, 0.01f); assertEquals(1.5f, it.seconds, 1e-4f) }
        assertEquals(150, delays(o.doubled(true)).sum())
        // 33 fps: a GIF ends at 50, WebP and video take 67
        val fast = OutputSettings(delayCs = 3, frames = 30)
        fast.doubled(true).let { assertEquals(45, it.frames); assertEquals(List(45) { 2 }, delays(it)) }
        fast.doubled(false).let { assertEquals(60, it.frames); assertEquals(900, (0 until 60).sumOf { i -> it.frameMsAt(i) }) }
        // no room: as it is
        OutputSettings(delayCs = 2, frames = 30).let { assertSame(it, it.doubled(true)) }
        OutputSettings(fpsUnlocked = true, freeFps = 120, frames = 60).let { assertSame(it, it.doubled(false)) }
        assertEquals(120f, OutputSettings(fpsUnlocked = true, freeFps = 90, frames = 90).doubled(false).fps, 0.01f)
        // an unlocked rate as a GIF: twice what the GIF plays at
        OutputSettings(fpsUnlocked = true, freeFps = 30, delayCs = 4, frames = 25).doubled(true).let { assertEquals(50, it.frames); assertEquals(List(50) { 2 }, delays(it)) }
        // frames added for a spritesheet: the length stays too
        OutputSettings(delayCs = 5, frames = 32, fitAdd = 2).let { assertEquals(it.seconds, it.doubled(false).seconds, 1e-4f); assertEquals(64, it.doubled(false).frames) }
    }

    @Test fun onlyTheSlowOnes() {
        val slow = OutputSettings(delayCs = 5, frames = 20); val quick = OutputSettings(delayCs = 4, frames = 20)
        val b = BatchOptions(double = true, onlyBelow = true, below = 25)
        assertEquals(40, b.output(slow).frames); assertSame(quick, b.output(quick))
        assertEquals(40, b.copy(onlyBelow = false).output(quick).frames)
        assertSame(slow, b.copy(double = false).output(slow))
    }

    @Test fun theResolution() {
        val o = OutputSettings(size = 512, delayCs = 5, frames = 20)
        assertEquals(o.copy(size = 256), BatchOptions(size = 256).output(o))
        BatchOptions(size = 1024, double = true).output(o).let { assertEquals(1024, it.size); assertEquals(40, it.frames) }
    }

    @Test fun videoLoops() {
        val doc = AnimDoc(output = OutputSettings(delayCs = 5, frames = 20)) // 1 s
        assertEquals(3, BatchOptions().loopsOf(doc)); assertEquals(1, BatchOptions(loops = 1).loopsOf(doc)); assertEquals(8, BatchOptions(loops = 8).loopsOf(doc))
    }

    @Test fun theFilesHaveThem() {
        val doc = com.subspace.stickerlab.data.Migration.upgrade(AnimDoc.NEW).let { it.copy(output = BatchOptions(double = true, size = 64).output(OutputSettings( frames = 6, delayCs = 5))) }
        val pic = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.RED) }
        val imgs = doc.elements.associate { it.image to pic }
        val f = File.createTempFile("batch", "")
        try {
            kotlinx.coroutines.runBlocking { GifExport.write(imgs, doc, f) {} }
            assertEquals(12, com.subspace.stickerlab.gif.GifDecoder.decode(f.readBytes()).frames.size)
            assertEquals(64, android.graphics.BitmapFactory.decodeFile(f.path).width)
            kotlinx.coroutines.runBlocking { GifExport.writeWebp(imgs, doc, f) {} }
            assertEquals(12, String(f.readBytes(), Charsets.ISO_8859_1).split("ANMF").size - 1)
        } finally { f.delete() }
    }

    @Test fun theDialog() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16))
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        var got: BatchOptions? = null
        val scopes = listOf(BatchScope("all", "All", listOf(BatchEntry(File("a"), "a"), BatchEntry(File("b"), "b"))))
        a.setContent { BatchExportDialog(BatchKind.ANIMATIONS, scopes, "all", "Download", {}, {}, BatchOptions.saved(a)) { _, _, o -> got = o } }
        idle(40); root = a.window.decorView
        inMenu {
            find("Export 2 GIFs"); find("Resolution"); find("As set"); click("WebP"); find("Export 2 WebPs"); assertEquals(0, nodes().count { text(it) == "Loops" }); click("MP4"); find("Export 2 videos"); find("Loops"); find("Auto")
            click("Double the frame rate"); click("Only below a frame rate"); find("Animations slower than 30 fps")
            System.getenv("SHEET_DIR")?.let { dir ->
                val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
                root.draw(android.graphics.Canvas(b)); File(dir, "batch.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
            click("Export 2 videos")
        }
        assertEquals(BatchOptions(ExportFormat.VIDEO, double = true, onlyBelow = true, below = 30), got)
        got!!.copy(loops = 4, size = 256).let { it.save(a); assertEquals(it, BatchOptions.saved(a)) }
    }
}
