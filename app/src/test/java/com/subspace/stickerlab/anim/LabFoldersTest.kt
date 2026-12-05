package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import org.robolectric.RuntimeEnvironment
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.LabFolders
import com.subspace.stickerlab.data.LabStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Home screen folders: create, move projects in, rename, remove (projects stay). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LabFoldersTest {
    @Test
    fun projectStaysListedWithoutItsFirstPicture() {
        val ctx = RuntimeEnvironment.getApplication()
        val id = LabStore.create(ctx, Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888), AnimDoc.NEW, "No first picture")
        // Resources › Media: the first picture removed
        assertTrue(java.io.File(LabStore.dir(ctx, id), LabStore.STICKER).delete())
        assertTrue(LabStore.list(ctx).any { it.name == id })
        assertEquals("No first picture", LabStore.meta(LabStore.dir(ctx, id)).title)
        LabStore.loadDoc(LabStore.dir(ctx, id))
    }

    @Test
    fun foldersHoldProjects() {
        val ctx = RuntimeEnvironment.getApplication()
        val bmp = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        val a = LabStore.create(ctx, bmp, AnimDoc.NEW, "A", folder = "Cats")
        val b = LabStore.create(ctx, bmp, AnimDoc.NEW, "B")
        assertTrue(LabFolders.create(ctx, "Cats"))
        assertFalse(LabFolders.create(ctx, "cats")) // taken (case ignored)
        assertEquals("Cats", LabStore.meta(LabStore.dir(ctx, a)).folder)

        LabFolders.move(ctx, b, "Cats")
        assertTrue(LabFolders.rename(ctx, "Cats", "Pets"))
        assertEquals(listOf("Pets"), LabFolders.names(ctx))
        assertEquals("Pets", LabStore.meta(LabStore.dir(ctx, a)).folder)
        assertEquals("Pets", LabStore.meta(LabStore.dir(ctx, b)).folder)

        // a duplicate stays in the folder
        val c = LabStore.duplicate(ctx, a)
        assertEquals("Pets", LabStore.meta(LabStore.dir(ctx, c)).folder)

        LabFolders.setColor(ctx, "Pets", 0xFFE57373.toInt())
        assertEquals(0xFFE57373.toInt(), LabFolders.infos(ctx).single().color)

        LabFolders.delete(ctx, "Pets")
        assertTrue(LabFolders.names(ctx).isEmpty())
        assertNull(LabStore.meta(LabStore.dir(ctx, a)).folder)
        assertTrue(LabStore.dir(ctx, b).exists())
    }
}
