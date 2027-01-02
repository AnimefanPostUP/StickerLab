package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.ui.common.SliderLook
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** An effect's free direction on the screen: its arrow is dragged to where it should point, among boxes and among bars. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h1600dp-port-night-xhdpi")
class DirectionDialUiTest : RealEditor() {
    @After fun back() { SliderLook.bubbles = false }

    @Test fun pointed() {
        SliderLook.bubbles = false
        val fx = Effect.create(EffectType.CONFETTI).let { m -> val p = com.subspace.stickerlab.data.EffectSpecs.spec(m.type).param("dir")!!; m.copy(id = "dial", params = m.params + ("dir" to p.max) + ("freeAngle" to 45f)) }
        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = listOf(fx)) } })
        prefs.update { it.copy(panelHeightDp = 1000, bubbleSliders = false) }; idle(20); settings(); click("Motion ·"); idle(10)
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        fun angle() = vm.ui.value.doc.elements.first().mods.first().p("freeAngle")
        for (boxes in listOf(false, true)) {
        SliderLook.bubbles = boxes; prefs.update { it.copy(bubbleSliders = boxes) }; idle(20)
        find("Angle"); System.getenv("SHEET_DIR")?.let { dir ->
            val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888); root.draw(android.graphics.Canvas(b))
            java.io.File(dir, "dial-${if (boxes) "boxes" else "bars"}.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        fun mid() = nodes().first { it.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull() == "Angle" && it.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo) != null && !it.boundsInRoot.isEmpty }.boundsInRoot.center
        // (counted from up: to the right = 90°)
        mid().let { drag(it.x, it.y, 100f, 0f, rest = 250) }; assertEquals(90f, angle(), 0f)
        mid().let { drag(it.x, it.y, 0f, -100f, rest = 250) }; assertEquals(0f, angle(), 0f)
        vm.undo(); idle(); assertEquals("one undo step each", 90f, angle(), 0f)
        }
    }
}
