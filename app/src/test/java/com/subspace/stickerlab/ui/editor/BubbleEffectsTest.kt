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
        val types = listOf(EffectType.GLOW, EffectType.OUTLINE, EffectType.SHINE, EffectType.LIGHTNING, EffectType.WAVE, EffectType.PHOTO_FRAME)
        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = types.map { t -> Effect.create(t).let { m -> if (t == EffectType.SHINE) m.copy(offset = 0.2f, params = m.params + ("speed" to 3f)) else if (t == EffectType.OUTLINE) m.copy(params = m.params + (com.subspace.stickerlab.data.SharedFx.BEAT to 1f) + ("@from" to 0.8f)) else m } }, motion = com.subspace.stickerlab.data.MotionSettings().added("bounce")) } })
        prefs.update { it.copy(panelHeightDp = 2000) }; idle(20)
        if (nodes().none { text(it) == "Look" }) click("Unfold all effects")
        for (tab in listOf("Look", "Mix · Color", "Motion · Place")) {
            tabs(tab)
            shot(tab)
        }
        // the kinds of frame as pictures in a menu that stays open while trying
        fun kind() = editor.ui.value.doc.elements.first().mods.first { it.type == EffectType.PHOTO_FRAME }.i("kind")
        tabs("Look"); idle(30)
        click("Frame: Polaroid"); idle(10); root.draw(android.graphics.Canvas(sheet)); idle(60)
        inMenu { strip("pop"); click("Phone"); idle(5); org.junit.Assert.assertEquals(2, kind()); click("Close") }; idle(20); find("Frame: Phone"); shot("Frame")
        find("Motion").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }
        if (nodes().none { (text(it) ?: "").startsWith("Fold all motions") }) click("Unfold all motions"); shot("Set"); click("Timing"); shot("Tim")
        // start and end of a motion on one slider, with the poses and the fade in its picture
        val strip = find("Part of the loop").boundsInRoot
        fun fx() = editor.ui.value.doc.elements.first().motion.fx("bounce")
        drag(strip.left + 20f, strip.center.y, strip.width * 0.2f, 0f); near(0.2f, fx().v("win0", 0f), 0.05f); org.junit.Assert.assertEquals(1f, fx().v("win1", 1f), 0f)
        drag(strip.right - 20f, strip.center.y, -strip.width * 0.2f, 0f); near(0.8f, fx().v("win1", 1f), 0.05f); shot("wa")
        drag(strip.center.x, strip.center.y, strip.width * 0.1f, 0f); near(0.3f, fx().v("win0", 0f), 0.05f); near(0.9f, fx().v("win1", 1f), 0.05f)
        editor.update { d -> d.updateElement(d.elements.first().id) { it.copy(motion = it.motion.withFx("bounce", fx().withP("poses", 14f).withP("fade", 0.9f))) } }; shot("wb")
        // the time offset: its clip dragged along the timeline
        val clip = find("Time offset").boundsInRoot
        drag(clip.center.x, clip.center.y, clip.width * 0.25f, 0f); near(0.25f, fx().offset, 0.06f); shot("wc")
        drag(clip.center.x, clip.center.y, -clip.width * 0.35f, 0f); near(0.9f, fx().offset, 0.09f)
        // over the whole loop: the clip with the flag stays large while the next one comes in
        for ((i, o) in listOf(0f, 0.1f, 0.5f, 0.9f, 0.97f).withIndex()) {
            editor.update { d -> d.updateElement(d.elements.first().id) { it.copy(motion = it.motion.withFx("bounce", fx().withP("win0", 0f).withP("win1", 1f).copy(offset = o))) } }; idle(10); shot("o$i")
        }
        // its number: held the large property panel, tapped the small menu, which also types it and leads on to the panel
        find("Time offset, number").config[androidx.compose.ui.semantics.SemanticsActions.OnLongClick].action!!(); idle(20); find("Link to the last copied"); shot("pro")
        close(); org.junit.Assert.assertTrue(nodes().none { text(it) == "Link to the last copied" })
        click("Time offset, number"); idle(20); root.draw(android.graphics.Canvas(sheet)); idle(10)
        inMenu { find("Copy this value"); strip("small"); click("Type a number") }; idle(20)
        inMenu { find("Copy this value"); strip("typed"); click("Properties") }; idle(20); find("Link to the last copied"); close()
        click("Starts at"); idle(20); root.draw(android.graphics.Canvas(sheet)); idle(10); inMenu { click("One step more") }; near(0.01f, fx().v("win0", 0f), 0.001f)
        inMenu { find("Starts at, whole range").boundsInRoot.let { drag(it.left + 40f, it.center.y, it.width * 0.3f, 0f) } }; near(0.31f, fx().v("win0", 0f), 0.06f); inMenu { click("Property panel") }; idle(20); find("Link to the last copied"); close()
        click("Pivot · Mix"); shot("Piv")
        // the same in the add menu, where one is tried first
        prefs.update { it.copy(panelHeightDp = 1400, testSplit = true, testInMenu = true, testShareMenu = 0.7f) }; click("Effects"); click("Add an effect"); idle(20)
        editor.tryEffect(EffectType.SHADOW); idle(30); shot("add")
        listOf("Blur", "Distance", "Opacity").forEach { find(it) }
        drag(find("Darkness").boundsInRoot.center.x, find("Darkness").boundsInRoot.center.y, 0f, -60f, 150)
        org.junit.Assert.assertTrue(editor.ui.value.doc.elements.first().mods.last().let { it.type == EffectType.SHADOW && it.p("strength") > 0.55f })
    }

    private fun close() {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        c.onBackPressedDispatcher.onBackPressed(); idle(20)
    }
    private fun shot(tab: String) { idle(10); System.getenv("SHEET_DIR")?.let { dir -> root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "fx-${tab.take(3)}.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } } }

    /** Every card's tab [name] (a group's title may be called the same). */
    private fun tabs(name: String) {
        val tap = androidx.compose.ui.semantics.SemanticsActions.OnClick
        nodes().filter { text(it) == name }.mapNotNull { n -> listOfNotNull(n, n.parent).firstOrNull { it.config.contains(tap) }?.config?.get(tap)?.action }.forEach { it(); idle() }
    }

    private fun strip(name: String) { System.getenv("SHEET_DIR")?.let { dir ->
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(b)); java.io.File(dir, "$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    } }
}
