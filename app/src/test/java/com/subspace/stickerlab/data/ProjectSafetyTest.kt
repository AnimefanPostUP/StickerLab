package com.subspace.stickerlab.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

/** A project whose file was cut off by a crash is not taken for an empty one, and comes back from its last version. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProjectSafetyTest {
    private lateinit var d: File
    private val doc get() = File(d, LabStore.DOC)
    private fun named(n: String) = AnimDoc(version = 2, elements = listOf(Element(id = "a", name = n, kind = ElementKind.SHAPE)))
    private fun name(a: AnimDoc) = a.elements.single().name

    @Before fun project() { d = File(RuntimeEnvironment.getApplication().filesDir, "projects/p").apply { deleteRecursively(); mkdirs() } }

    /** [n] saved [minutes] ago. */
    private fun save(n: String, minutes: Int) { LabStore.saveDoc(d, named(n)); doc.setLastModified(System.currentTimeMillis() - minutes * 60_000L) }

    @Test fun aBrokenProjectIsOnlyCopied() {
        val app = RuntimeEnvironment.getApplication()
        save("one", 20); save("two", 10); save("three", 0)
        for (broken in listOf("", doc.readText().take(60), "null")) {
            doc.writeText(broken)
            val files = d.walkTopDown().filter { it.isFile }.associate { it.path to it.readText() }
            val b = try { LabStore.open(d); null } catch (e: LabStore.Broken) { e }
            assertTrue("${b?.version}", System.currentTimeMillis() - b!!.version!! in 9 * 60_000L..11 * 60_000L)
            try { LabStore.saveDoc(d, named("new")); fail("a broken project was written to") } catch (_: LabStore.Broken) { }
            val copy = LabStore.dir(app, LabStore.repairedCopy(app, "p"))
            assertEquals("two", name(LabStore.open(copy)))
            assertTrue(LabStore.meta(copy).title.endsWith("(repaired)"))
            LabStore.saveDoc(copy, named("four")); assertEquals("four", name(LabStore.open(copy)))
            assertEquals("the broken one is as it was", files, d.walkTopDown().filter { it.isFile }.associate { it.path to it.readText() })
            copy.deleteRecursively()
        }
        assertEquals("no halves left behind", emptyList<String>(), LabStore.root(app).list()!!.filter { it.startsWith(".repair") })
    }

    @Test fun withoutAVersionThePicturesAreLeft() {
        val app = RuntimeEnvironment.getApplication()
        doc.writeText("{\"version\":2,\"elem"); File(d, LabStore.STICKER).writeText("picture")
        try { LabStore.open(d); fail("opened as an empty project") } catch (e: LabStore.Broken) { assertNull(e.version) }
        val copy = LabStore.dir(app, LabStore.repairedCopy(app, "p"))
        assertEquals("picture", File(copy, LabStore.STICKER).readText())
        LabStore.open(copy)
        // a backup still takes it along
        assertTrue(ByteArrayOutputStream().also { LabArchive.write(app, d, it) }.size() > 0)
    }

    @Test fun aValueThatIsNoNumberIsSavedToo() {
        val a = named("nan").let { it.copy(elements = it.elements.map { e -> e.copy(transform = e.transform.copy(depth = Float.NaN, x = Float.POSITIVE_INFINITY)) }) }
        LabStore.saveDoc(d, a)
        assertEquals("nan", name(LabStore.open(d)))
    }

    @Test fun fewVersionsAndNoLitter() {
        for (i in 0 until 30) save("v$i", 300 - i * 5)
        assertEquals(10, LabStore.versions(d).size)
        // saves close together make one version, not one each
        val n = LabStore.versions(d).first().name
        LabStore.saveDoc(d, named("x")); LabStore.saveDoc(d, named("y")); LabStore.saveDoc(d, named("z"))
        assertTrue(LabStore.versions(d).indexOfFirst { it.name == n } <= 2)
        assertEquals(emptyList<String>(), d.list()!!.filter { it.endsWith(".tmp") })
    }

    @Test fun aFailedWriteLeavesTheOldFile() {
        save("one", 0)
        runCatching { SafeFile.write(doc) { it.write(1); throw java.io.IOException("full") } }
        assertEquals("one", name(LabStore.loadDoc(d)))
    }
}
