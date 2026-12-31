package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.ui.common.SliderLook
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Effects with choices, switches and many values in bubbles too. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h2400dp-port-night-xhdpi")
class BubbleEffectsTest : RealEditor() {
    @After fun back() { SliderLook.bubbles = false }

    @Test fun severalEffects() {
        SliderLook.bubbles = true
        val types = listOf(EffectType.GLOW, EffectType.OUTLINE, EffectType.SHINE, EffectType.LIGHTNING)
        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = types.map { t -> Effect.create(t) }, motion = com.subspace.stickerlab.data.MotionSettings().added("bounce")) } })
        prefs.update { it.copy(panelHeightDp = 2000) }; idle(20)
        if (nodes().none { text(it) == "Look" }) click("Unfold all effects")
        for (tab in listOf("Look", "Mix · Color", "Motion · Place")) {
            nodes().count { text(it) == tab }.let { n -> for (i in 0 until n) click(tab, i) }
            shot(tab)
        }
        find("Motion").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }
        if (nodes().none { (text(it) ?: "").startsWith("Fold all motions") }) click("Unfold all motions"); shot("Set"); click("Timing"); shot("Tim"); click("Pivot · Mix"); shot("Piv")
        // the same in the add menu, where one is tried first
        prefs.update { it.copy(panelHeightDp = 1400, testSplit = true, testInMenu = true, testShareMenu = 0.7f) }; click("Effects"); click("Add an effect"); idle(20)
        editor.tryEffect(EffectType.SHADOW); idle(30); shot("add")
        listOf("Blur", "Distance", "Opacity").forEach { find(it) }
        drag(find("Darkness").boundsInRoot.center.x, find("Darkness").boundsInRoot.center.y, 0f, -60f)
        org.junit.Assert.assertTrue(editor.ui.value.doc.elements.first().mods.last().let { it.type == EffectType.SHADOW && it.p("strength") > 0.55f })
    }

    private fun shot(tab: String) { idle(10); System.getenv("SHEET_DIR")?.let { dir -> root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "fx-${tab.take(3)}.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } } }
}
