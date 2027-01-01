package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AppSettings
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.ui.common.BubblePic
import com.subspace.stickerlab.ui.common.SliderLook
import com.subspace.stickerlab.ui.common.bubbleFine
import com.subspace.stickerlab.ui.common.bubblePicOf
import com.subspace.stickerlab.ui.common.drawBubble
import androidx.compose.ui.graphics.asImageBitmap
import com.subspace.stickerlab.ui.common.bubbleSplit
import com.subspace.stickerlab.ui.common.bubbleStep
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What a gradient's choices show. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h2400dp-port-night-xhdpi")
class GradientPreviewTest : RealEditor() {
    @After fun back() { SliderLook.bubbles = false }

    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, "$name.png").outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun effect(type: EffectType) {
        SliderLook.bubbles = true
        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = listOf(Effect.create(type))) } })
        prefs.update { it.copy(panelHeightDp = 1200) }; idle(20)
        settings()
        click("Look"); idle(10)
    }

    /** The Gradient effect's choices are in its own colors, as it is turned. */
    @Test fun aGradientShowsItsColors() {
        effect(EffectType.GRADIENT)
        shot("gradient"); find("Radial"); click("Motion · Place"); idle(10); shot("gradient2"); find("Mirror")
        val m = Effect.create(EffectType.GRADIENT).let { com.subspace.stickerlab.data.Gradients.withStops(it, listOf(com.subspace.stickerlab.data.Gradients.Stop(0f, 0xFFFF0000.toInt()), com.subspace.stickerlab.data.Gradients.Stop(1f, 0xFF0000FF.toInt()))) }.let { it.copy(params = it.params + ("angle" to 0f)) }
        val kinds = gradientPictures(m)(com.subspace.stickerlab.data.EffectSpecs.spec(EffectType.GRADIENT).param("kind")!!)!!
        fun at(k: Int, x: Float): Int {
            val b = android.graphics.Bitmap.createBitmap(40, 40, android.graphics.Bitmap.Config.ARGB_8888); val z = androidx.compose.ui.geometry.Size(40f, 40f)
            androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(b.asImageBitmap()), z) { drawRect(kinds[k]!!.fill!!(z, androidx.compose.ui.graphics.Color.White)) }
            return b.getPixel(x.toInt(), 20)
        }
        fun red(c: Int) = android.graphics.Color.red(c) > 200
        fun blue(c: Int) = android.graphics.Color.blue(c) > 200
        assertTrue(red(at(0, 1f)) && blue(at(0, 38f))); assertTrue(red(at(1, 20f)) && blue(at(1, 38f))); assertTrue(blue(at(3, 1f)) && red(at(3, 20f)) && blue(at(3, 38f)))
    }
}
