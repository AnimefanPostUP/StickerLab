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
        assertEquals(LabStore.DEFAULT_VERSIONS, LabStore.versions(d).size)
        assertEquals("the oldest stays", "v0", name(LabStore.readVersion(LabStore.versions(d).last())))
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

    @Test fun goingBackLosesNothing() {
        val app = RuntimeEnvironment.getApplication()
        save("one", 20); save("two", 10); save("three", 0)
        val one = LabStore.versions(d).last()
        LabStore.goBack(d, one)
        assertEquals("one", name(LabStore.open(d)))
        assertEquals(listOf("one", "three", "two"), LabStore.versions(d).map { name(LabStore.readVersion(it)) }.sorted())
        LabStore.goBack(d, LabStore.versions(d).first { name(LabStore.readVersion(it)) == "three" })
        assertEquals("three", name(LabStore.open(d)))
        val copy = LabStore.dir(app, LabStore.versionCopy(app, "p", one))
        assertEquals("one", name(LabStore.open(copy))); assertEquals("three", name(LabStore.open(d)))
        copy.deleteRecursively()
    }

    /** Days of saves, one every 10 minutes for an hour a day: what is kept reaches from the last ones to the first day. */
    @Test fun aFewVersionsReachFar() {
        val day = 86_400_000L; val start = 1_700_000_000_000L
        var kept = emptyList<Long>(); var now = start
        for (n in 0 until 14) for (k in 0 until 6) {
            now = start + n * day + k * 600_000L
            val all = listOf(now) + kept
            kept = all.filterIndexed { i, _ -> i !in LabStore.spare(all, 6, now) }
        }
        assertEquals(6, kept.size)
        assertEquals(now, kept.first()); assertEquals(start, kept.last())
        assertTrue("$kept", kept.count { now - it < day / 2 } >= 2 && kept.count { now - it >= day } >= 3)
    }

    @Test fun ownSavesAreKeptApart() {
        save("mine", 0); LabStore.keepNow(d)
        for (i in 0 until 30) save("v$i", 300 - i * 5)
        val own = LabStore.versions(d).single(LabStore::isOwn)
        assertEquals("mine", name(LabStore.readVersion(own)))
    }

    @Test fun deletedProjectsGoToTheTrash() {
        val app = RuntimeEnvironment.getApplication()
        save("one", 0)
        LabStore.delete(app, "p")
        assertTrue(LabStore.list(app).none { it.name == "p" })
        LabStore.purgeTrash(app)
        assertEquals("p", LabStore.restore(app, LabStore.trashed(app).single()))
        assertEquals("one", name(LabStore.open(d)))
        LabStore.delete(app, "p")
        LabStore.purgeTrash(app, System.currentTimeMillis() + 31 * 86_400_000L)
        assertEquals(0, LabStore.trashed(app).size)
    }

    @Test fun removedPicturesStayForWhatShowsThem() {
        val late = System.currentTimeMillis() + 31 * 86_400_000L
        for (n in listOf("sticker_2.png", "sticker_3.png")) File(d, n).outputStream().use { android.graphics.Bitmap.createBitmap(8, 8, android.graphics.Bitmap.Config.ARGB_8888).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        LabStore.saveDoc(d, AnimDoc(version = 2, elements = listOf(Element(id = "a", name = "x", kind = ElementKind.STICKER, image = "sticker_2.png"))))
        LabStore.removeImage(d, "sticker_2.png"); LabStore.removeImage(d, "sticker_3.png")
        assertEquals(emptyList<String>(), LabStore.images(d))
        LabStore.loadImage(d, "sticker_2.png")
        LabStore.purgeRemoved(d); assertEquals(2, File(d, LabStore.REMOVED).list()!!.size)
        LabStore.purgeRemoved(d, late); assertEquals(listOf("sticker_2.png"), File(d, LabStore.REMOVED).list()!!.toList())
    }

    @Test fun aListThatCannotBeReadIsSetAside() {
        val f = File(d, "list.json")
        fun parse(t: String): String = if (t.startsWith("[")) t else throw IllegalArgumentException("no list")
        assertNull(SafeFile.read(f, ::parse))
        SafeFile.store(f, "[1]"); SafeFile.store(f, "[1,2]")
        assertEquals("[1,2]", SafeFile.read(f, ::parse))
        f.writeText("{cut")
        assertEquals("the one before", "[1]", SafeFile.read(f, ::parse))
        SafeFile.store(f, "[3]")
        assertEquals("{cut", d.listFiles()!!.single { ".broken-" in it.name }.readText())
        assertEquals("[3]", SafeFile.read(f, ::parse))
    }

    @Test fun undoStepsAndDeletedElementsAreKept() {
        fun el(id: String, parent: String? = null) = Element(id = id, name = id, kind = ElementKind.SHAPE, parentId = parent)
        val a = Migration.upgrade(AnimDoc(version = 2, elements = listOf(el("a"), el("b"), el("c", "b"))))
        val b = a.copy(elements = a.elements.filter { it.id != "b" && it.id != "c" })
        LabStore.saveDoc(d, b)
        EditHistory.save(d, listOf(a, b), 1)
        assertEquals(listOf(a, b) to 1, EditHistory.load(d, LabStore.open(d)))
        // changed since: the steps lead there
        val c = b.copy(elements = b.elements.map { it.copy(name = "new") })
        assertEquals(listOf(a, b, c) to 2, EditHistory.load(d, c))
        val many = (0..200).map { i -> a.copy(elements = a.elements.map { it.copy(name = "$i") }) }
        EditHistory.save(d, many, 100)
        val (steps, pos) = EditHistory.load(d, many[100])
        assertEquals(EditHistory.MOST_STEPS, steps.size); assertEquals(many[100], steps[pos]); assertEquals(many[99], steps[pos - 1])
        File(d, EditHistory.UNDO).writeText("broken"); assertEquals(listOf(c) to 0, EditHistory.load(d, c))

        val x = EditHistory.gone(a, b)!!
        assertNull(EditHistory.gone(b, c))
        EditHistory.saveDeleted(d, listOf(x)); assertEquals(listOf(x), EditHistory.deleted(d))
        assertEquals(a, EditHistory.putBack(b, x))
        assertEquals(a, EditHistory.putBack(a, x))
    }
}
