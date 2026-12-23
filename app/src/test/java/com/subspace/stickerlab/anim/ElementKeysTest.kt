package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.Anchor
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.AnchorRef
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementBlend
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Kept GPU layers ([LayerCache]) are redrawn exactly when what they show may have changed. */
class ElementKeysTest {
    private val base = AnimDoc(
        elements = listOf(
            Element(id = "a", image = "a.png"),
            Element(id = "b", image = "b.png"),
            // follows a named anchor on A with an effect
            Element(id = "c", image = "c.png", mods = listOf(VisualMod("m1", ModType.GLOW, anchor = AnchorRef(AnchorMode.NAMED, "an_1")))),
            // child of A
            Element(id = "d", image = "d.png", parentId = "a"),
        ),
        anchors = listOf(Anchor("an_1", "Hand", elementId = "a", x = 0.2f)),
    )

    private fun keys(doc: AnimDoc) = ElementKeys(doc).let { k -> doc.elements.associate { it.id to k.key(it.id) } }

    private fun AnimDoc.edit(id: String, f: (Element) -> Element) = updateElement(id, f)

    @Test
    fun editingAnElementRedrawsWhatDependsOnIt() {
        val before = keys(base)
        val after = keys(base.edit("a") { it.copy(motion = MotionSettings(spin = Fx(true, 0.3f, 2))) })
        assertNotEquals(before["a"], after["a"])
        assertNotEquals("child of A", before["d"], after["d"])
        assertNotEquals("anchored to A", before["c"], after["c"])
        assertEquals("unrelated", before["b"], after["b"])
    }

    @Test
    fun editingAChildKeepsItsParent() {
        val before = keys(base)
        val after = keys(base.edit("d") { it.copy(mods = listOf(VisualMod("m2", ModType.OUTLINE))) })
        assertNotEquals(before["d"], after["d"])
        assertEquals(before["a"], after["a"])
        assertEquals(before["b"], after["b"])
        assertEquals(before["c"], after["c"])
    }

    @Test
    fun theLookOfAnElementOthersFollowOnlyRedrawsItself() {
        // C follows an anchor on A, D is A's child: they depend on where A is, not on how it looks
        val before = keys(base)
        val after = keys(base.edit("a") { it.copy(mods = listOf(VisualMod("o", ModType.OUTLINE), VisualMod("g", ModType.GLOW, on = false))) })
        assertNotEquals(before["a"], after["a"])
        assertEquals(before["c"], after["c"])
        assertEquals(before["d"], after["d"])
        val adjusted = keys(base.edit("a") { it.copy(adjust = it.adjust.copy(hue = 40f)) })
        assertEquals(before["c"], adjusted["c"])
    }

    @Test
    fun effectsThatMovePixelsOfAnElementOthersFollowRedrawThem() {
        // an anchor stuck onto A moves with A's warps
        val before = keys(base)
        val after = keys(base.edit("a") { it.copy(mods = listOf(VisualMod("w", ModType.WAVE))) })
        assertNotEquals(before["c"], after["c"])
    }

    @Test
    fun movingAnAnchorRedrawsItsUsers() {
        val before = keys(base)
        val after = keys(base.updateAnchor("an_1") { it.copy(x = 0.5f) })
        assertNotEquals(before["c"], after["c"])
        assertEquals(before["b"], after["b"])
        assertEquals(before["d"], after["d"])
    }

    @Test
    fun opacityBlendAndNameOnlyChangeHowTheLayerIsPutIn() {
        val before = keys(base)
        val after = keys(base.edit("a") { it.copy(name = "x", blend = ElementBlend.SCREEN, transform = it.transform.copy(opacity = 0.4f), zOffset = 3) })
        assertEquals(before, after)
    }

    private val stack = base.edit("b") { it.copy(mods = listOf(VisualMod("g", ModType.GLOW), VisualMod("o", ModType.OUTLINE))) }
    private fun prefix(doc: AnimDoc) = doc.element("b")!!.mods.take(1).let { ElementKeys(doc).prefixKey("b", it) }

    @Test
    fun editingALaterEffectKeepsTheEffectsBeforeIt() {
        val after = stack.edit("b") { it.copy(mods = listOf(it.mods[0], it.mods[1].copy(opacity = 0.3f))) }
        assertEquals(prefix(stack), prefix(after))
    }

    @Test
    fun editingAnEarlierEffectOrTheElementRedrawsThePrefix() {
        val glow = stack.edit("b") { it.copy(mods = listOf(it.mods[0].copy(opacity = 0.3f), it.mods[1])) }
        assertNotEquals(prefix(stack), prefix(glow))
        val moved = stack.edit("b") { it.copy(transform = it.transform.copy(x = 0.1f)) }
        assertNotEquals(prefix(stack), prefix(moved))
    }

    @Test
    fun prefixFollowsAnchorsOfItsEffects() {
        // C's first effect is anchored to A: moving A changes C's prefix
        val pre = { d: AnimDoc -> ElementKeys(d).prefixKey("c", d.element("c")!!.mods.take(1)) }
        assertNotEquals(pre(base), pre(base.edit("a") { it.copy(transform = it.transform.copy(x = 0.9f)) }))
    }

    @Test
    fun theFinishedLayerFromBeforeAnEffectWasAddedIsFound() {
        // B with a glow; then an outline is added on top, or below it
        val glow = base.edit("b") { it.copy(mods = listOf(VisualMod("g", ModType.GLOW))) }
        assertEquals(keys(glow)["b"], ElementKeys(stack).keyWithout("b", setOf("o")))
        assertEquals(keys(base)["b"], ElementKeys(stack).keyWithout("b", setOf("g", "o")))
        assertNotEquals(keys(glow)["b"], ElementKeys(stack).keyWithout("b", setOf("g")))
        // the color adjustment, added after
        val bright = glow.edit("b") { it.copy(adjust = com.subspace.stickerlab.data.ColorAdjust(brightness = 0.4f)) }
        assertEquals(keys(glow)["b"], ElementKeys(bright).keyWithout("b", setOf("adjust")))
        // A, which others follow and hang on, and C, anchored to it
        val a = base.edit("a") { it.copy(mods = listOf(VisualMod("s", ModType.WAVE))) }
        assertEquals(keys(base)["a"], ElementKeys(a).keyWithout("a", setOf("s")))
        // moved as well: another layer
        val moved = stack.edit("b") { it.copy(transform = it.transform.copy(x = 0.1f)) }
        assertNotEquals(keys(glow)["b"], ElementKeys(moved).keyWithout("b", setOf("o")))
        // an effect that is not its own (an FX Bundle's): not known
        assertEquals(null, ElementKeys(stack).keyWithout("b", setOf("o", "other")))
    }
}
