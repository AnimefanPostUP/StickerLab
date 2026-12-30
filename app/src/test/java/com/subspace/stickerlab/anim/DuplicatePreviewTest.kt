package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import org.robolectric.RuntimeEnvironment
import com.subspace.stickerlab.data.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** A duplicated project has a preview of its own: like the first until one of them is changed. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class DuplicatePreviewTest {
    private val ctx = RuntimeEnvironment.getApplication()
    private fun waitFor(what: String, f: () -> Boolean) { repeat(600) { if (f()) return; Thread.sleep(50) }; error("not: $what") }
    private fun made(d: File) { PreviewGifs.ensure(listOf(d)); waitFor("drawn") { !PreviewGifs.stale(d) } }
    private fun middle(d: File) = android.graphics.BitmapFactory.decodeFile(File(d, LabStore.THUMB).path).let { it.getPixel(it.width / 2, it.height / 2) }

    private fun check() {
        val pic = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val a = LabStore.dir(ctx, LabStore.create(ctx, pic, AnimDoc.NEW, "One")); made(a)
        val b = LabStore.dir(ctx, LabStore.duplicate(ctx, a.name))
        assertFalse("drawn again for nothing", PreviewGifs.stale(b))
        assertArrayEquals(File(a, LabStore.PREVIEW_GIF).readBytes(), File(b, LabStore.PREVIEW_GIF).readBytes())
        // an effect on the copy only
        val doc = LabStore.loadDoc(b)
        val el = doc.elements.first { it.kind.pictured }
        LabStore.saveDoc(b, doc.updateElement(el.id) { it.copy(mods = it.mods + Effect.create(EffectType.HUE_CYCLE)) }); File(b, LabStore.DOC).setLastModified(System.currentTimeMillis() + 5000)
        val before = File(a, LabStore.PREVIEW_GIF).readBytes(); val stamp = PreviewGifs.stamp(b)
        assertTrue(PreviewGifs.stale(b)); assertFalse(PreviewGifs.stale(a)); made(b); waitFor("counted") { PreviewGifs.stamp(b) != stamp }
        assertArrayEquals(before, File(a, LabStore.PREVIEW_GIF).readBytes())
        assertEquals(Color.RED, middle(a)); assertNotEquals("the copy looks like the first", Color.RED, middle(b)); assertEquals(File(b, LabStore.PREVIEW_GIF), PreviewGifs.shown(b))
        // another picture under the same name
        File(b, LabStore.STICKER).outputStream().use { pic.copy(Bitmap.Config.ARGB_8888, true).apply { eraseColor(Color.BLUE) }.compress(Bitmap.CompressFormat.PNG, 100, it) }
        File(b, LabStore.STICKER).setLastModified(System.currentTimeMillis() + 9000); val was = middle(b)
        made(b); assertNotEquals(was, middle(b)); assertEquals(Color.RED, middle(a))
    }
    /** The one changed last goes first, and its still picture is there before the animation. */
    @Test fun theOneJustEditedFirst() {
        val pic = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val now = System.currentTimeMillis() / 1000 * 1000
        val all = (0..4).map { k -> LabStore.dir(ctx, LabStore.create(ctx, pic, AnimDoc.NEW, "P$k")).also { File(it, LabStore.DOC).setLastModified(now + 10_000 + k * 1000) } }
        PreviewGifs.pause(true)
        // (queued with the last changed one last, as one coming from the editor is)
        val order = ArrayList<Int>(); var stillFirst = false
        try {
            for (d in all) PreviewGifs.schedule(d, wait = 0L)
            Thread.sleep(300); PreviewGifs.pause(false)
            waitFor("all") {
                if (PreviewGifs.stale(all[4]) && File(all[4], LabStore.THUMB).let { it.exists() && it.lastModified() == now + 14_000 }) { stillFirst = true; assertNull(PreviewGifs.shown(all[4])) }
                for (k in all.indices) if (k !in order && !PreviewGifs.stale(all[k])) order += k
                order.size == 5
            }
        } finally { PreviewGifs.pause(false) }
        assertEquals(4, order.first()); assertTrue(stillFirst); assertTrue(all.none { PreviewGifs.waiting(it) })
    }
    @Test fun ownPreview() = check()
    @Test fun ownPreviewOnTheGpu() { GpuFx.inTests(true); try { check() } finally { GpuFx.inTests(false) } }
}
