package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** An effect's shape setting opens the particles' shape browser: a tap tries, ✕ puts back, ✓ keeps. */
@RunWith(RobolectricTestRunner::class)
class ShapeBrowserTest : RealEditor() {
    @Test fun picks() {
        open(AnimDoc(elements = listOf(Element(id = "s", kind = ElementKind.STICKER, mods = listOf(VisualMod.create(ModType.SHOOTING_STARS))))))
        prefs.update { it.copy(panelHeightDp = 560, hideFxDescriptions = true) }; idle()
        settings()
        if (nodes().none { text(it).startsWith("Particle shapes") }) click("Look")

        click("Particle shapes")
        val name = ParticleSpecs.SHAPES[1]
        click(name)
        click("Close without keeping")
        find("Particle shapes")
        click("Particle shapes"); click(name); click("Keep")
        find("$name ▾")
        // and its trail
        click("Particle trails"); val trail = com.subspace.stickerlab.anim.TrailTextures.names[0]
        click(trail); click("Keep"); find("$trail ▾")

        // only one category at a time; opened again it is at the category of what is picked
        fun shown(name: String) = nodes().any { text(it).removeSuffix(" ✓") == name }
        click("$name ▾")
        val basic = ParticleSpecs.SHAPES[1]
        assertTrue(shown(basic) && !shown("Pentagon"))
        click("Geometric")
        assertTrue(shown("Pentagon") && !shown(basic))
        click("Pentagon"); click("Keep")
        click("Pentagon ▾")
        assertTrue(shown("Hexagon") && !shown(basic))
        click("Close without keeping")
        click("$trail ▾")
        click("Dashes & dots")
        assertTrue(shown("Dashes") && !shown("Soft line"))
        click("Lines")
        find("All", 1).config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action!!(); idle()
        // all of them, each under its name (tiles far below the screen are made when scrolled to)
        assertTrue(shown("Soft line") && nodes().count { text(it).equals("Dashes & dots", ignoreCase = true) } >= 2)
    }
}
