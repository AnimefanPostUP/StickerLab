package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.FxCategories
import com.subspace.stickerlab.data.FxVariants
import com.subspace.stickerlab.data.VariantPlaces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Add effect: all variants among the effects. */
@RunWith(RobolectricTestRunner::class)
class AllVariantsTest : RealEditor() {
    private fun seen(t: String): Boolean { root.draw(android.graphics.Canvas(sheet)); idle(5); return nodes().any { text(it) == t && !it.boundsInRoot.isEmpty } }

    /** The button that lists all variants among the effects, each in its category. */
    @Test fun allInTheirCategories() {
        open(); prefs.update { it.copy(panelHeightDp = 700, fxAllVariants = false) }
        click("Effects"); click("Add an effect"); click("Category: Backgrounds"); click("Cute"); find("Line pattern"); assertTrue(!seen("Triangles pop"))
        click("List all variants"); assertTrue(prefs.settings.value.fxAllVariants)
        val head = find("Shape & line patterns").boundsInRoot; val hearts = find("Hearts").boundsInRoot
        assertTrue("$head $hearts", hearts.top >= head.bottom - 2f); assertTrue(seen("Shape pattern"))
        click("Stars"); idle(20)
        System.getenv("SHEET_DIR")?.let { dir -> root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "allvariants.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        val lit = nodes().filter { text(it) == "preview" && !it.boundsInRoot.isEmpty }.map { it.boundsInRoot }
        val stars = nodes().filter { text(it) == "Stars" && !it.boundsInRoot.isEmpty }.map { it.boundsInRoot }
        // the variant is lit, the effect it is of is not
        assertTrue("$lit $stars", lit.isNotEmpty() && lit.all { p -> stars.any { kotlin.math.abs(it.center.x - p.center.x) < 20f } })
        click("List only the effects"); idle(20); assertTrue(!prefs.settings.value.fxAllVariants)
        prefs.update { it.copy(fxAllVariants = false) }
    }

    /** None is left out, none is there twice. */
    @Test fun everyVariantHasItsPlace() {
        val all = VariantPlaces.byCat(emptyList())
        val want = FxVariants.families.filter { it.head !in FxVariants.merged }.sumOf { it.variants.size }
        assertEquals(want, all.values.sumOf { it.size })
        for ((c, l) in all) for (p in l) assertEquals(c, FxCategories.of(p.v.type))
        assertEquals(all.values.sumOf { it.size }, all.values.flatten().map { it.head to it.v.name }.toSet().size)
    }

    /** What is another effect is an entry of its own, not a variant; its own variants went with it. */
    @Test fun otherEffectsAreApart() {
        val heads = FxVariants.families.map { it.head }; assertEquals(heads.size, heads.toSet().size)
        for (g in com.subspace.stickerlab.data.variants.variantsApart) {
            assertTrue("${g[0]}", g[0] !in FxVariants.merged)
            for (t in g.drop(1)) assertTrue("$t", FxVariants.familyOf(t)?.head == g[0] && t in FxVariants.merged)
        }
    }
}
