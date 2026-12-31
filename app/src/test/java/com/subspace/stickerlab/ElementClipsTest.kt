package com.subspace.stickerlab

import com.subspace.stickerlab.data.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Whole elements on the clipboard, also from one project to another. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], application = android.app.Application::class)
class ElementClipsTest {
    private fun el(id: String, parent: String? = null) = Element(id = id, name = id, kind = ElementKind.SHAPE, parentId = parent, transform = Transform(x = 0.3f), mods = listOf(Effect.create(EffectType.GLOW).copy(id = "fx_$id")))

    @Test fun refersToItsOwn() {
        val src = AnimDoc(elements = listOf(
            el("a"), el("b", "a").let { b -> b.copy(mods = b.mods.map { it.copy(cutElement = "a") }) },
            el("c", "a").copy(linkedTo = "b", mods = el("b").mods), el("d").copy(linkedTo = "z", particleSprite = "z"),
        ))
        val clip = ElementClips.copy(src, setOf("a", "b", "d"), "p")!!
        assertEquals("2 elements", clip.label); assertEquals(4, clip.elements.size)
        // kept as text, as the clipboard's file does
        val e = LabStore.json.decodeFromString(ClipEntry.serializer(), LabStore.json.encodeToString(ClipEntry.serializer(), clip))
        val (doc, roots) = ElementClips.paste(AnimDoc(elements = listOf(el("m"))), e, "m")
        val (m, a, b, c, d) = doc.elements
        assertEquals("m", m.id); assertEquals(setOf(a.id, d.id), roots); assertEquals(5, doc.elements.map { it.id }.toSet().size)
        assertEquals(a.id, b.parentId); assertEquals(a.id, b.mods[0].cutElement); assertEquals(b.id, c.linkedTo); assertEquals(b.mods[0].id, c.mods[0].id)
        // what it followed is not here
        assertNull(d.linkedTo); assertEquals("", d.particleSprite); assertEquals(0.3f, a.transform.x, 0f)
        // a link to one that is here stays, with the ids it needs
        val (two, _) = ElementClips.paste(src, ElementClips.copy(src, setOf("c"), "p")!!, "c")
        assertEquals("b", two.elements.first { it.id !in src.elements.map { x -> x.id } }.linkedTo); assertEquals("fx_b", two.elements.first { it.name != "c" && it.linkedTo == "b" }.mods[0].id)
    }

    @Test fun picturesComeAlong() {
        val base = File(org.robolectric.RuntimeEnvironment.getApplication().cacheDir, "clips"); val from = File(base, "from").apply { mkdirs() }; val to = File(base, "to").apply { mkdirs() }
        File(from, "sticker_2.png").writeText("mine"); File(to, "sticker_2.png").writeText("other")
        assertEquals("sticker_3.png", LabStore.copyImage(from, "sticker_2.png", to)); assertEquals("mine", File(to, "sticker_3.png").readText()); assertEquals("other", File(to, "sticker_2.png").readText())
        // once is enough
        assertEquals("sticker_3.png", LabStore.copyImage(from, "sticker_2.png", to)); assertNull(LabStore.copyImage(from, "sticker_9.png", to))
    }
}
