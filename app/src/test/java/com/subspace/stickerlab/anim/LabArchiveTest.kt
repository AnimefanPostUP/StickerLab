package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.LabArchive
import com.subspace.stickerlab.data.LabFolders
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.TextSettings
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Project files: a project out and back in, with its folder; foreign / broken files refused. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LabArchiveTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    @Test
    fun editorResolutionPersistsIndependentlyAndDefaultsForOldDocuments() {
        val doc = AnimDoc(output = OutputSettings(size = 1024), editorSize = 256)
        val json = LabStore.json.encodeToString(AnimDoc.serializer(), doc)
        val restored = LabStore.json.decodeFromString(AnimDoc.serializer(), json)

        assertEquals(1024, restored.output.size)
        assertEquals(256, restored.editorSize)

        val old = LabStore.json.decodeFromString(AnimDoc.serializer(), """{"output":{"size":768}}""")
        assertEquals(768, old.output.size)
        assertEquals(400, old.editorSize)
    }

    @Test
    fun roundTripKeepsEverything() {
        val bmp = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF3366CC.toInt()) }
        val doc = AnimDoc.NEW.copy(elements = AnimDoc.NEW.elements + Element("t1", "Hello", kind = ElementKind.TEXT, text = TextSettings(text = "Hi")))
        val id = LabStore.create(ctx, bmp, doc, "Round trip", folder = "Shared")
        LabFolders.create(ctx, "Shared")
        LabFolders.setColor(ctx, "Shared", 0xFF81C784.toInt())
        val src = LabStore.dir(ctx, id)
        File(src, "sticker_2.png").writeBytes(File(src, LabStore.STICKER).readBytes())

        val bytes = ByteArrayOutputStream().also { LabArchive.write(ctx, src, it) }.toByteArray()
        val names = entries(bytes)
        assertTrue(LabArchive.MANIFEST in names)
        assertTrue(LabStore.DOC in names && LabStore.STICKER in names && "sticker_2.png" in names)

        // on another phone: the folder does not exist yet
        LabFolders.delete(ctx, "Shared")
        val nid = LabArchive.read(ctx, ByteArrayInputStream(bytes), null)
        assertNotEquals(id, nid)
        val d = LabStore.dir(ctx, nid)
        assertEquals(listOf(LabStore.STICKER, "sticker_2.png"), LabStore.images(d))
        assertEquals("Round trip", LabStore.meta(d).title)
        assertEquals("Shared", LabStore.meta(d).folder)
        assertEquals(0xFF81C784.toInt(), LabFolders.infos(ctx).single { it.name == "Shared" }.color)
        assertEquals("Hi", LabStore.loadDoc(d).elements.single { it.id == "t1" }.text.text)
        assertTrue(!File(d, LabArchive.MANIFEST).exists())

        // imported into an open folder: goes there instead
        val third = LabArchive.read(ctx, ByteArrayInputStream(bytes), "Elsewhere")
        assertEquals("Elsewhere", LabStore.meta(LabStore.dir(ctx, third)).folder)
        assertTrue(LabStore.root(ctx).listFiles().orEmpty().none { it.name.startsWith(".import_") })
    }

    @Test
    fun refusesOtherFiles() {
        expectFailure(zip("manifest.json" to "{}"), "StickerCreator")
        expectFailure(zip("readme.txt" to "hi"), "not a Sticker Lab")
        expectFailure(zip("../evil.txt" to "x"), "Invalid entry")
        expectFailure("not a zip".toByteArray(), "not a Sticker Lab")
        assertTrue(LabStore.root(ctx).listFiles().orEmpty().none { it.name.startsWith(".import_") })
    }

    @Test
    fun fontReferencesAreRemapped() {
        val doc = LabStore.json.encodeToString(
            AnimDoc.NEW.copy(elements = listOf(Element("t", kind = ElementKind.TEXT, text = TextSettings(fontFile = "sys:/system/fonts/X.ttf")))),
        )
        val tree = LabStore.json.parseToJsonElement(doc)
        val out = LabArchive.remapFonts(tree, mapOf("sys:/system/fonts/X.ttf" to "app:X.ttf"))
        val el = out.jsonObject["elements"]!!.jsonArray.single().jsonObject
        assertEquals("app:X.ttf", el["text"]!!.jsonObject["fontFile"]!!.jsonPrimitive.content)
        assertEquals(tree.jsonObject.keys, out.jsonObject.keys)
    }

    private fun expectFailure(bytes: ByteArray, msg: String) {
        try {
            LabArchive.read(ctx, ByteArrayInputStream(bytes), null)
            fail("expected a failure: $msg")
        } catch (e: Exception) {
            assertTrue("${e.message}", e.message.orEmpty().contains(msg))
        }
    }

    private fun zip(vararg files: Pair<String, String>): ByteArray = ByteArrayOutputStream().also { bos ->
        ZipOutputStream(bos).use { z -> files.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
    }.toByteArray()

    private fun entries(bytes: ByteArray): Set<String> = buildSet {
        ZipInputStream(ByteArrayInputStream(bytes)).use { z -> while (true) add((z.nextEntry ?: break).name) }
    }
}
