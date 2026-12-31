package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import org.robolectric.RuntimeEnvironment
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.FolderInfo
import com.subspace.stickerlab.data.LabFolders
import com.subspace.stickerlab.data.LabStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
        // Library › Media: the first picture removed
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

    @Test
    fun foldersInFolders() {
        val ctx = RuntimeEnvironment.getApplication()
        LabFolders.create(ctx, "A"); LabFolders.create(ctx, "B", "A"); LabFolders.create(ctx, "C", "B")
        fun parents() = LabFolders.parents(LabFolders.infos(ctx))
        val p = LabStore.create(ctx, Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888), AnimDoc.NEW, "P", folder = "B")
        assertEquals(listOf("A", "B", "C"), LabFolders.path(parents(), "C"))
        assertEquals(setOf("A", "B", "C"), LabFolders.under(parents(), "A"))
        // never into itself
        assertFalse(LabFolders.moveFolder(ctx, "A", "C")); assertFalse(LabFolders.moveFolder(ctx, "A", "A"))
        // those inside follow a new name, and move up when it is removed
        assertTrue(LabFolders.rename(ctx, "B", "B2")); assertEquals("B2", parents()["C"])
        LabFolders.delete(ctx, "B2")
        assertEquals("A", parents()["C"]); assertEquals("A", LabStore.meta(LabStore.dir(ctx, p)).folder)
        assertTrue(LabFolders.moveFolder(ctx, "C", null)); assertNull(parents()["C"])
        // a circle or a missing folder in the file: shown at the top level, not lost
        val odd = LabFolders.parents(listOf(FolderInfo("x", parent = "y"), FolderInfo("y", parent = "x"), FolderInfo("z", parent = "gone"), FolderInfo("in", parent = "x")))
        assertEquals(mapOf("x" to null, "y" to null, "z" to null, "in" to null), odd)
    }

    @Test
    fun projectsOntoAProjectMakeAFolder() {
        val ctx = RuntimeEnvironment.getApplication()
        LabFolders.create(ctx, "Pets"); LabFolders.create(ctx, "Cat")
        val red = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.RED) }
        val a = LabStore.create(ctx, red, AnimDoc.NEW, "Cat", folder = "Pets"); val b = LabStore.create(ctx, red, AnimDoc.NEW, "Dog"); val c = LabStore.create(ctx, red, AnimDoc.NEW, "")
        assertEquals("Cat 2", LabFolders.fromProjects(ctx, listOf(b), a) { red }) // "Cat" is taken
        val f = LabFolders.infos(ctx).single { it.name == "Cat 2" }
        assertEquals("Pets", f.parent) // where the project was
        listOf(a, b).forEach { assertEquals("Cat 2", LabStore.meta(LabStore.dir(ctx, it)).folder) }
        assertNotNull(LabFolders.iconFile(ctx, f)); assertNotNull(LabFolders.iconSource(ctx, f))
        assertEquals("New folder", LabFolders.fromProjects(ctx, listOf(a), c) { null }) // no title
    }
}
