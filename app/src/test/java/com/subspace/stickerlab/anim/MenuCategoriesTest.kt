package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.BgPages
import com.subspace.stickerlab.data.FxCat
import com.subspace.stickerlab.data.FxCategories
import com.subspace.stickerlab.data.FxPage
import com.subspace.stickerlab.data.FxTab
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModSpecs
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.MotionCategories
import com.subspace.stickerlab.data.MotionPage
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

    @Test fun everyMotionPageHasAFewCategories() {
        MotionPage.entries.forEach { p ->
            val cats = MotionCategories.of(p)
            assertTrue("${p.label}: ${cats.size} categories", cats.isNotEmpty() && cats.size <= 4)
            assertTrue("${p.short} is one chip name", p.short.length <= 10)
        }
        // every category sits on a page of its own tab, so no page mixes the tabs
        MotionCategories.all.forEach { assertEquals(it.label, it.page.tab, it.tab) }
        assertEquals(MotionCategories.all.size, MotionPage.entries.sumOf { MotionCategories.of(it).size })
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
        // the Shader effect needs an imported shader: it is not in the menu
        assertEquals(ModType.entries.size - 1, FxCategories.byCat.values.sumOf { it.size })
    }

    /** Every page of the sub navbar shows something, and no tab or page is crowded. */
    @Test fun pagesAreFilledButNotCrowded() {
        val fxTabs = listOf(FxTab.EFFECTS, FxTab.DECALS, FxTab.BACKGROUNDS, FxTab.SCREEN, FxTab.BORDERS, FxTab.TEXT)
        for (tab in fxTabs) {
            val pages = FxPage.of(tab)
            assertTrue("tab $tab: ${pages.size} pages", pages.size in 2..9)
            for (p in pages) {
                val cats = FxCat.entries.filter { it.page == p && !FxCategories.byCat[it].isNullOrEmpty() }
                val sections = cats.size + BgPages.of(p).size + if (p == FxPage.SC_OVER) com.subspace.stickerlab.data.ScreenStyles.GROUPS.size else 0
                assertTrue("$p: $sections sections", sections in 1..7)
            }
        }
        // every category is on a page of its own tab and has effects
        for (c in FxCat.entries) assertTrue("$c is empty", !FxCategories.byCat[c].isNullOrEmpty())
    }

    @Test fun similarEffectsSitTogether() {
        // a few picks from the new sorting
        assertEquals(FxCat.COLOR_SHIFT, FxCategories.of(ModType.HUE_CYCLE))
        assertEquals(FxCat.RETRO, FxCategories.of(ModType.LED))
        assertEquals(FxCat.FIRE, FxCategories.of(ModType.BLAZE))
        assertEquals(FxCat.OUTLINE, FxCategories.of(ModType.OUTLINE))
        assertEquals(FxCat.SCREEN_DEVICE, FxCategories.of(ModType.PHONE_FRAME))
        for (t in listOf(ModType.NODE_FX, ModType.MASK, ModType.GRAB_PASS)) assertEquals(FxCat.SPECIAL, FxCategories.of(t))
        // listed order: Outline comes first in its category
        assertEquals(ModType.OUTLINE, FxCategories.byCat[FxCat.OUTLINE]!!.first().type)
    }
}
