package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** An effect's shape setting opens the particles' shape browser: a tap tries, ✕ puts back, ✓ keeps. */
@RunWith(RobolectricTestRunner::class)
class ShapeBrowserTest : RealEditor() {
    @Test fun picks() {
        open(AnimDoc(elements = listOf(Element(id = "s", kind = ElementKind.IMAGE, mods = listOf(Effect.create(EffectType.SHOOTING_STARS))))))
        prefs.update { it.copy(panelHeightDp = 560, hideFxDescriptions = true) }; idle()
        settings()
        if (nodes().none { text(it).startsWith("Particle shapes") }) click("Look")

        click("Particle shapes")
        val name = ParticleSpecs.SHAPES[1]
        click(name)
        click("Close without keeping")
        find("Particle shapes")
        click("Particle shapes"); click(name); click("Keep")
        find(name)
        // and its trail
        click("Particle trails"); val trail = com.subspace.stickerlab.anim.TrailTextures.names[0]
        click(trail); click("Keep"); find(trail)

        // only one page at a time, its categories one under the other; opened again it is at the category of what is picked
        fun shown(name: String) = nodes().any { text(it).removeSuffix(" ✓") == name }
        click("Particle shapes")
        val basic = ParticleSpecs.SHAPES[1]
        assertTrue(shown(basic)); shot("shape-page.png")
        click("Nature")
        val animal = ParticleSpecs.SHAPES[lookGroups(com.subspace.stickerlab.data.ParamPick.SHAPE).first { it.first == "Animals" }.second.first()]
        assertTrue(shown("Leaf") && shown("Animals") && !shown(basic)); shot("shape-nature.png")
        click("Search"); type(animal); click(animal, nodes().count { it.config.contains(androidx.compose.ui.semantics.SemanticsActions.SetText) && text(it) == animal }); click("Keep")
        click("Particle shapes"); idle(20)
        // (rows are made where the grid is seen to be: a drawing or two later)
        repeat(20) { if (shown("Leaf")) { root.draw(android.graphics.Canvas(sheet)); idle(2) } }
        shot("shape-again.png")
        assertTrue("$animal is there", shown(animal)); assertTrue("Leaf is not", !shown("Leaf")); assertTrue(!shown(basic))
        // the search goes over all categories
        click("Search"); type("hexa"); find("Hexagon"); shot("shape-search.png")
        assertTrue(!shown("Pentagon"))
        type("zzzz"); find("Nothing found")
        click("Close the search"); find(animal); shot("shape-cats.png")
        click("Close without keeping")
        click("Particle trails"); shot("trail-cats.png")
        click("Dashes")
        assertTrue(shown("Dashes & dots") && !shown("Soft line"))
        find("All"); click("All", nodes().filter { text(it).startsWith("All") && !it.boundsInRoot.isEmpty }.indexOfLast { text(it) == "All" })
        // all of them, each category under its name (tiles far below the screen are made when scrolled to)
        assertTrue(shown("Soft line") && nodes().any { text(it) == "Brushes" }); shot("trail-all.png")
    }

    private fun type(t: String) {
        val f = nodes().last { androidx.compose.ui.semantics.SemanticsActions.SetText in it.config }
        f.config[androidx.compose.ui.semantics.SemanticsActions.SetText].action!!(androidx.compose.ui.text.AnnotatedString(t)); idle(20)
    }

    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
