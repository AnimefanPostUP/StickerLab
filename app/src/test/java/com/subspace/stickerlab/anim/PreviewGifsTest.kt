package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.Fx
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
        // logical screen size: 128 × 128
        assertEquals(PreviewGifs.EDGE, (b[6].toInt() and 0xFF) or ((b[7].toInt() and 0xFF) shl 8))
        assertEquals(PreviewGifs.EDGE, (b[8].toInt() and 0xFF) or ((b[9].toInt() and 0xFF) shl 8))
        // one image descriptor per frame (the loop, at most MAX_FRAMES)
        val frames = (10 until b.size - 1).count { i -> b[i] == 0x21.toByte() && b[i + 1] == 0xF9.toByte() }
        assertTrue("frames: $frames", frames in 2..PreviewGifs.MAX_FRAMES)
        assertTrue(dir.listFiles()!!.none { it.name.endsWith(".tmp") })
        dir.deleteRecursively()
    }
}
