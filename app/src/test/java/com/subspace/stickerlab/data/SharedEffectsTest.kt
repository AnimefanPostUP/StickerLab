package com.subspace.stickerlab.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Effects that several elements share: how they are matched, and edits of one reaching the others. */
@RunWith(RobolectricTestRunner::class)
class SharedEffectsTest {
    private fun fx(id: String, t: EffectType, f: (Effect) -> Effect = { it }) = f(Effect.create(t).copy(id = id))
    private fun el(id: String, vararg m: Effect) = Element(id = id, kind = ElementKind.SHAPE, name = id, mods = m.toList())
    // (lists are bottom first)
    private val doc = AnimDoc(elements = listOf(
        el("a", fx("a1", EffectType.GLOW), fx("a2", EffectType.GLOW), fx("a3", EffectType.PIXELATE)),
        el("b", fx("b1", EffectType.GLOW)),
        el("c", fx("c1", EffectType.GLOW), fx("c2", EffectType.PIXELATE)),
    ))
    private val abc = setOf("a", "b", "c")
    private fun List<SharedEffect>.brief() = map { g -> "${g.kind}${g.nth} ${g.count}: " + g.members.map { it.effect }.sorted().joinToString(" ") }

    @Test fun matched() {
        assertEquals(listOf("GLOW0 3: a2 b1 c1", "PIXELATE0 2: a3 c2", "GLOW1 1: a1"), SharedEffects.of(doc, abc).brief())
        assertEquals("GLOW0 3: a1 b1 c1", SharedEffects.of(doc, abc, SharedRule(fromBottom = true)).brief()[0])
        // most have one Glow: the element with two is left out
        assertEquals(listOf("GLOW0 2: b1 c1", "PIXELATE0 2: a3 c2"), SharedEffects.of(doc, abc, SharedRule(sameCount = true)).brief().sorted())
        assertEquals(listOf(true, false, true), SharedEffects.of(doc, abc, SharedRule(single = true)).map { it.locked })
        assertTrue(SharedEffects.of(doc, setOf("a", "b"), SharedRule(single = true)).first { it.kind == "GLOW" }.locked)
    }

    @Test fun linkedOnesCountWithTheirSource() {
        val linked = doc.copy(links = listOf(PropLink(kind = LinkKind.EFFECT, source = Props.mod("b", "b1"), target = Props.mod("c", "c1"))))
        assertEquals(EffectRef("b", "b1"), SharedEffects.source(linked, EffectRef("c", "c1"))); assertNull(SharedEffects.source(linked, EffectRef("b", "b1")))
        assertEquals("GLOW0 3: a2 b1", SharedEffects.of(linked, abc).brief()[0])
        // its source is not selected: it does not count
        assertEquals(listOf("GLOW0 1: a2"), SharedEffects.of(linked, setOf("a", "c")).filter { it.kind == "GLOW" && it.nth == 0 }.brief())
        // a linked element
        val copy = Links.apply(doc.copy(elements = doc.elements + doc.elements[1].copy(id = "d", linkedTo = "b")))
        assertEquals("GLOW0 4: a2 b1 c1", SharedEffects.of(copy, abc + "d").brief()[0])
    }

    @Test fun anEditReachesTheOthers() {
        val d = doc.updateElement("c") { e -> e.updateMod("c1") { it.copy(params = it.params + ("amount" to 0.1f)) } }
        val edited = d.updateElement("a") { e -> e.updateMod("a2") { it.copy(opacity = 0.3f, params = it.params + ("radius" to 0.7f)) } }
        val got = SharedEffects.spread(d, edited, abc, SharedRule())
        for ((e, m) in listOf("a" to "a2", "b" to "b1", "c" to "c1")) got.element(e)!!.mod(m)!!.let { assertEquals(0.3f, it.opacity, 0f); assertEquals(0.7f, it.params["radius"]!!, 0f) }
        // what was not changed stays each one's own, and so do the other effects
        assertEquals(0.1f, got.element("c")!!.mod("c1")!!.params["amount"]!!, 0f); assertEquals(1f, got.element("a")!!.mod("a1")!!.opacity, 0f)
        // locked ones, elements that are not selected
        assertEquals(edited, SharedEffects.spread(d, edited, abc, SharedRule(single = true)))
        assertEquals(1f, SharedEffects.spread(d, edited, setOf("a", "b"), SharedRule()).element("c")!!.mod("c1")!!.opacity, 0f)
    }

    @Test fun movedTogether() {
        val d = AnimDoc(elements = listOf(
            Element("f", kind = ElementKind.FOLDER), el("a").copy(parentId = "f"), el("b").copy(transform = Transform(x = 0.2f, scale = 2f)), el("kid").copy(parentId = "b"), Element("p", kind = ElementKind.BACKGROUND),
        ))
        // the folder's content for the folder; not what hangs on another one, not a panel
        assertEquals(setOf("a", "b"), SharedEffects.movable(d, setOf("f", "b", "kid", "p")).map { it.id }.toSet())
        val moved = SharedEffects.spreadMove(d, d.updateElement("a") { it.copy(transform = it.transform.copy(x = 0.6f, scale = 1.5f, rotation = 10f)) }, setOf("a", "b", "kid"), "a")
        moved.element("b")!!.transform.let { assertEquals(0.3f, it.x, 1e-5f); assertEquals(3f, it.scale, 1e-5f); assertEquals(10f, it.rotation, 0f) }
        assertEquals(Transform(), moved.element("kid")!!.transform)
    }
}
