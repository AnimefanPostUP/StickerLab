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

/** Boxes of heights that are counted from the top. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h2400dp-port-night-xhdpi")
class BoxFromTopTest : RealEditor() {
    @After fun back() { SliderLook.bubbles = false }

    /** What is counted from the top: up is up, whatever the number does. */
    @Test fun waterLevel() {
        SliderLook.bubbles = true
        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = listOf(Effect.create(EffectType.WATERLINE), Effect.create(EffectType.PHOTO_FRAME))) } })
        repeat(100) { if (!editor.ui.value.loaded) { Thread.sleep(30); idle(2) } }
        prefs.update { it.copy(panelHeightDp = 2000) }; idle(20)
        if (nodes().none { text(it) == "Water level" } && nodes().any { text(it).startsWith("Unfold all effects") }) click("Unfold all effects")
        idle(20)
        org.junit.Assert.assertEquals(com.subspace.stickerlab.ui.common.BubblePic.FILL, com.subspace.stickerlab.ui.common.boxPic("Water level", "%.2f", false, false))
        fun level() = editor.ui.value.doc.elements.first().mods.first { it.type == EffectType.WATERLINE }.p("level")
        val was = level(); shot()
        find("Water level").boundsInRoot.center.let { drag(it.x, it.y, 0f, -60f, 150) }
        org.junit.Assert.assertTrue("$was, now ${level()}", level() < was - 0.03f)
    }

    private fun shot() { idle(10); System.getenv("SHEET_DIR")?.let { dir -> root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "fx-Wat.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } } }
}
