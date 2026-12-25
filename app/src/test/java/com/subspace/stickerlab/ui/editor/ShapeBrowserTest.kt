package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.VisualMod
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** An effect's shape setting opens the particles' shape browser: a tap tries, ✕ puts back, ✓ keeps. */
@RunWith(RobolectricTestRunner::class)
class ShapeBrowserTest : RealEditor() {
    @Test fun picks() {
        open(AnimDoc(elements = listOf(Element(id = "s", kind = ElementKind.STICKER, mods = listOf(VisualMod.create(ModType.SHOOTING_STARS))))))
        prefs.update { it.copy(panelHeightDp = 560, hideFxDescriptions = true) }; idle()
        click("Open the settings")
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
    }
}
