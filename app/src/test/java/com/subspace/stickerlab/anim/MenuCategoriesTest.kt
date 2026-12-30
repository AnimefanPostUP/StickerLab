package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.BgPages
import com.subspace.stickerlab.data.FxCat
import com.subspace.stickerlab.data.FxCategories
import com.subspace.stickerlab.data.FxPage
import com.subspace.stickerlab.data.FxTab
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectSpecs
import com.subspace.stickerlab.data.EffectType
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
        EffectType.entries.forEach { t ->
            val text = EffectSpecs.spec(t).group == EffectGroup.TEXT
            assertEquals(t.name, text, FxCategories.of(t).tab == FxTab.TEXT)
        }
    }

    @Test fun decalsHaveTheirOwnTab() {
        val decals = FxCategories.byCat.filterKeys { it.tab == FxTab.DECALS }.values.sumOf { it.size }
        assertTrue("decals: $decals", decals >= 344)
        listOf(EffectType.CROWN, EffectType.SPEECH_BUBBLE, EffectType.HEALTH_BAR, EffectType.TOP_HAT, EffectType.KISS_MARK, EffectType.DAMAGE_NUMBERS)
            .forEach { assertEquals(it.name, FxTab.DECALS, FxCategories.of(it).tab) }
        // frame-filling and look effects stay where they were
        assertEquals(FxTab.BACKGROUNDS, FxCategories.of(EffectType.CONFETTI).tab)
        assertEquals(FxTab.EFFECTS, FxCategories.of(EffectType.IMPACT_FRAME).tab)
    }

    @Test fun bordersHaveTheirOwnTab() {
        val borders = FxCategories.byCat.filterKeys { it.tab == FxTab.BORDERS }.values.flatten()
        assertEquals(140, borders.size)
        assertTrue(borders.all { it.type.name.startsWith("BORDER_") })
        assertEquals(140, EffectType.entries.count { it.name.startsWith("BORDER_") })
    }

    @Test fun everyEffectHasOneCategory() {
        // the Shader effect needs an imported shader: it is not in the menu
        assertEquals(EffectType.entries.size - 1, FxCategories.byCat.values.sumOf { it.size })
    }

    /** Every page of the sub navbar shows something, and no tab or page is crowded. */
    @Test fun pagesAreFilledButNotCrowded() {
        val fxTabs = listOf(FxTab.EFFECTS, FxTab.DECALS, FxTab.BACKGROUNDS, FxTab.SCREEN, FxTab.BORDERS, FxTab.TEXT)
        for (tab in fxTabs) {
            val pages = FxPage.of(tab)
            assertTrue("tab $tab: ${pages.size} pages", pages.size in 2..10)
            for (p in pages) {
                val cats = FxCat.entries.filter { it.page == p && !FxCategories.byCat[it].isNullOrEmpty() }
                val sections = cats.size + BgPages.of(p).size + if (p == FxPage.SC_OVER) com.subspace.stickerlab.data.ScreenStyles.GROUPS.size else 0
                assertTrue("$p: $sections sections", sections in 1..7)
            }
        }
        // every category is on a page of its own tab and has effects
        for (c in FxCat.entries) assertTrue("$c is empty", !FxCategories.byCat[c].isNullOrEmpty())
    }

    /** Every simulated effect is on a Fluid page, in the tab it was in, and nothing else is. */
    @Test fun simulatedOnesAreOnTheFluidPages() {
        val sims = EffectType.entries.filter { it.name.startsWith("SIM_") || it.name.startsWith("CHANGE_GLOW") }
        assertEquals(11, sims.size)
        for (t in sims) assertEquals(t.name, if (t.name.endsWith("_BG")) FxPage.BG_FLUID else FxPage.FX_FLUID, FxCategories.of(t).page)
        assertEquals(sims.toSet(), FxCategories.byCat.filterKeys { it.page == FxPage.BG_FLUID || it.page == FxPage.FX_FLUID }.values.flatten().map { it.type }.toSet())
    }

    @Test fun similarEffectsSitTogether() {
        // a few picks from the new sorting
        assertEquals(FxCat.COLOR_SHIFT, FxCategories.of(EffectType.HUE_CYCLE))
        assertEquals(FxCat.RETRO, FxCategories.of(EffectType.LED))
        assertEquals(FxCat.FIRE, FxCategories.of(EffectType.BLAZE))
        assertEquals(FxCat.OUTLINE, FxCategories.of(EffectType.OUTLINE))
        assertEquals(FxCat.SCREEN_DEVICE, FxCategories.of(EffectType.PHONE_FRAME))
        for (t in listOf(EffectType.NODE_FX, EffectType.MASK, EffectType.GRAB_PASS)) assertEquals(FxCat.SPECIAL, FxCategories.of(t))
        // listed order: Outline comes first in its category
        assertEquals(EffectType.OUTLINE, FxCategories.byCat[FxCat.OUTLINE]!!.first().type)
    }
}
