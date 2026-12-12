package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.FxCategories
import com.subspace.stickerlab.data.FxTab
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModSpecs
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.MotionCategories
import com.subspace.stickerlab.data.MotionSpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuCategoriesTest {
    @Test fun everyMotionListedOnce() {
        val listed = MotionCategories.standardNames
        val dupes = listed.groupBy { it }.filter { it.value.size > 1 }.keys
        assertTrue("listed twice: $dupes", dupes.isEmpty())
        val known = MotionSpecs.all.map { it.name }.toSet()
        assertEquals("unknown names", emptySet<String>(), listed.toSet() - known)
        assertEquals("not in a category", emptySet<String>(), known - listed.toSet())
        assertTrue(MotionCategories.all.none { it.label == "More" })
    }

    @Test fun textEffectsOnlyInTextTab() {
        ModType.entries.forEach { t ->
            val text = ModSpecs.spec(t).group == ModGroup.TEXT
            assertEquals(t.name, text, FxCategories.of(t).tab == FxTab.TEXT)
        }
    }

    @Test fun decalsHaveTheirOwnTab() {
        val decals = FxCategories.byCat.filterKeys { it.tab == FxTab.DECALS }.values.sumOf { it.size }
        assertTrue("decals: $decals", decals >= 344)
        listOf(ModType.CROWN, ModType.SPEECH_BUBBLE, ModType.HEALTH_BAR, ModType.TOP_HAT, ModType.KISS_MARK, ModType.DAMAGE_NUMBERS)
            .forEach { assertEquals(it.name, FxTab.DECALS, FxCategories.of(it).tab) }
        // frame-filling and look effects stay where they were
        assertEquals(FxTab.BACKGROUNDS, FxCategories.of(ModType.CONFETTI).tab)
        assertEquals(FxTab.EFFECTS, FxCategories.of(ModType.IMPACT_FRAME).tab)
    }

    @Test fun bordersHaveTheirOwnTab() {
        val borders = FxCategories.byCat.filterKeys { it.tab == FxTab.BORDERS }.values.flatten()
        assertEquals(140, borders.size)
        assertTrue(borders.all { it.type.name.startsWith("BORDER_") })
        assertEquals(140, ModType.entries.count { it.name.startsWith("BORDER_") })
    }

    @Test fun everyEffectHasOneCategory() {
        assertEquals(ModType.entries.size, FxCategories.byCat.values.sumOf { it.size })
    }
}
