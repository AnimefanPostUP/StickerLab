package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.FxSwitch
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** The FX master switch hides an element's effects without touching each effect's own on / off. */
class FxSwitchTest {
    private val mods = listOf(
        VisualMod.create(ModType.GLOW),
        VisualMod.create(ModType.BLUR).copy(on = false),
        VisualMod.create(ModType.BEND),
    )

    @Test
    fun offHidesTheEffectsButKeepsTheirOwnSwitches() {
        val doc = AnimDoc(elements = listOf(Element(id = "a", mods = mods, fxOn = false), Element(id = "b", mods = mods)))
        val drawn = FxSwitch.apply(doc)
        // drawn: none of a's effects but its Bones; b untouched
        assertEquals(listOf(false, false, true), drawn.element("a")!!.mods.map { it.on })
        assertEquals(listOf(true, false, true), drawn.element("b")!!.mods.map { it.on })
        // the document keeps each effect's own switch: on again, the same ones are on
        assertEquals(listOf(true, false, true), doc.element("a")!!.mods.map { it.on })
        val again = doc.updateElement("a") { it.copy(fxOn = true) }
        assertEquals(listOf(true, false, true), FxSwitch.apply(again).element("a")!!.mods.map { it.on })
    }

    @Test
    fun allOnIsTheSameDocument() {
        val doc = AnimDoc(elements = listOf(Element(id = "a", mods = mods)))
        assertSame(doc, FxSwitch.apply(doc))
    }
}
