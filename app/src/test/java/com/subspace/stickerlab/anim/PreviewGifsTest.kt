package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.data.MotionSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PreviewGifsTest {
    @Test
    fun writesASmallAnimatedGif() {
        val pic = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val doc = AnimDoc(elements = listOf(Element(id = "a", image = "a.png", motion = MotionSettings(spin = Fx(true, 0.5f, 1)))))
        val dir = File(System.getProperty("java.io.tmpdir"), "previewgif_" + System.nanoTime()).apply { mkdirs() }
        val f = File(dir, "thumb.gif")
        runBlocking { PreviewGifs.write(doc, mapOf("a.png" to pic), f) }
        val b = f.readBytes()
        assertEquals("GIF89a", String(b, 0, 6))
        // logical screen size
        assertEquals(PreviewGifs.EDGE, (b[6].toInt() and 0xFF) or ((b[7].toInt() and 0xFF) shl 8))
        assertEquals(PreviewGifs.EDGE, (b[8].toInt() and 0xFF) or ((b[9].toInt() and 0xFF) shl 8))
        // one image descriptor per frame (the loop, at most MAX_FRAMES)
        val frames = (10 until b.size - 1).count { i -> b[i] == 0x21.toByte() && b[i + 1] == 0xF9.toByte() }
        assertTrue("frames: $frames", frames in 2..PreviewGifs.MAX_FRAMES)
        assertTrue(dir.listFiles()!!.none { it.name.endsWith(".tmp") })
        dir.deleteRecursively()
    }

    /** As the editor draws it: also what runs on the GPU only, and with pictures the editor had not read yet. */
    @Test fun drawnAsTheEditorDrawsIt() = asDrawn()
    /** On the GPU: larger, then made smaller. */
    @Test fun drawnOnTheGpu() { GpuFx.inTests(true); try { assertTrue(GpuFx.available); asDrawn(); assertTrue(GpuFx.failReason.orEmpty(), GpuFx.available) } finally { GpuFx.inTests(false) } }
    private fun asDrawn() {
        val d = project(System.currentTimeMillis() / 1000 * 1000 - 60_000)
        val doc = com.subspace.stickerlab.data.Migration.upgrade(AnimDoc(elements = listOf(Element(id = "a", image = LabStore.STICKER))))
        LabStore.saveDoc(d, doc)
        PreviewGifs.schedule(d, doc, emptyMap(), wait = 0L); waitFor("drawn") { !PreviewGifs.stale(d) && File(d, LabStore.THUMB).exists() }
        val still = android.graphics.BitmapFactory.decodeFile(File(d, LabStore.THUMB).path)
        assertEquals(PreviewGifs.EDGE, still.width); assertEquals(Color.RED, still.getPixel(still.width / 2, still.height / 2))
        // one of an earlier version of the app (another size): drawn anew
        val gif = File(d, LabStore.PREVIEW_GIF); val at = gif.lastModified(); gif.writeBytes(gif.readBytes().also { it[6] = 128.toByte(); it[7] = 0 }); gif.setLastModified(at)
        assertTrue(PreviewGifs.stale(d)); d.deleteRecursively()
    }

    private fun project(time: Long): File {
        val d = File(System.getProperty("java.io.tmpdir"), "previewproj_" + System.nanoTime()).apply { mkdirs() }
        val pic = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        File(d, LabStore.STICKER).outputStream().use { pic.compress(Bitmap.CompressFormat.PNG, 100, it) }
        File(d, LabStore.STICKER).setLastModified(time - 5000)
        LabStore.saveDoc(d, AnimDoc.NEW); File(d, LabStore.DOC).setLastModified(time)
        return d
    }
    private fun waitFor(what: String, f: () -> Boolean) { repeat(600) { if (f()) return; Thread.sleep(50) }; error("not: $what") }

    @Test fun redrawnWhenTheProjectChanged() {
        val t = System.currentTimeMillis() / 1000 * 1000 - 60_000
        val d = project(t); val gif = File(d, LabStore.PREVIEW_GIF)
        assertTrue(PreviewGifs.stale(d))
        PreviewGifs.ensure(listOf(d)); waitFor("drawn") { !PreviewGifs.stale(d) }
        waitFor("counted") { PreviewGifs.stamp(d) != t * 31 }
        assertEquals(t, gif.lastModified()); val first = PreviewGifs.stamp(d)
        // one drawn of an older state, but finished after the save: not taken for a new one
        File(d, LabStore.DOC).setLastModified(t + 10_000); gif.setLastModified(t + 20_000)
        assertTrue(PreviewGifs.stale(d))
        PreviewGifs.ensure(listOf(d)); waitFor("redrawn") { !PreviewGifs.stale(d) }
        waitFor("another stamp") { PreviewGifs.stamp(d) != first && gif.lastModified() == t + 10_000 }
        // only a picture changed
        File(d, LabStore.STICKER).setLastModified(t + 30_000); assertTrue(PreviewGifs.stale(d))
        d.deleteRecursively()
    }

    @Test fun madeOnTheHomeScreenWithAnEditorOpenBehindIt() {
        val d = project(System.currentTimeMillis() / 1000 * 1000 - 60_000)
        try {
            PreviewGifs.pause(true); PreviewGifs.ensure(listOf(d)); Thread.sleep(700); assertTrue(PreviewGifs.stale(d))
            PreviewGifs.show(true); waitFor("drawn") { !PreviewGifs.stale(d) }
        } finally { PreviewGifs.show(false); PreviewGifs.pause(false); d.deleteRecursively() }
    }

    @Test fun whatTheEditorCannotGiveIsReadFromTheFiles() {
        val d = project(System.currentTimeMillis() / 1000 * 1000 - 60_000)
        val gone = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply { recycle() }
        PreviewGifs.schedule(d, com.subspace.stickerlab.data.Migration.upgrade(AnimDoc.NEW), mapOf(LabStore.STICKER to gone), wait = 0L)
        waitFor("drawn") { !PreviewGifs.stale(d) }
        d.deleteRecursively()
    }
}
