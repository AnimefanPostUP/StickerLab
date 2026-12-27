package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.FrameRenderer
import com.subspace.stickerlab.anim.StickerSource
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementBlend
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import androidx.compose.ui.graphics.asAndroidBitmap
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The blend menu's pictures and the screen show the same scene. */
@RunWith(RobolectricTestRunner::class)
class ScreenBlendPreviewTest : RealEditor() {
    private fun back(id: String, color: Int, blend: ModBlend = ModBlend.BEHIND) = Element(id = id, kind = ElementKind.BACKGROUND, mods = listOf(
        VisualMod.create(ModType.BACKGROUND).copy(id = "m$id", blend = blend, params = mapOf("speed" to 0f), colors = mapOf("c1" to color, "c2" to color, "c3" to color)),
    ))
    private val yellow = 0xFFFFFF00.toInt(); private val cyan = 0xFF00FFFF.toInt()

    /** The pictures show the scene as the screen does: without the camera's effects unless it looks through the camera. */
    @Test fun theyShowWhatTheScreenShows() {
        val doc = AnimDoc(elements = listOf(back("low", yellow)))
        open(doc.copy(camera = doc.camera.copy(mods = listOf(VisualMod.create(ModType.GRADIENT_MAP).copy(id = "inv")))))
        prefs.update { it.copy(blendPreviews = true) }; idle()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        val t = BlendTarget.Scene("low", "mlow")
        fun look(through: Boolean): Int {
            vm.lookThroughCamera(through); idle()
            val old = vm.blendPreviews.value
            vm.requestBlendPreviews(t)
            repeat(200) { val p = vm.blendPreviews.value; if (p === old || (p?.second?.size ?: 0) < ElementBlend.entries.size) idle(5) }
            idle(20)
            val img = androidx.compose.ui.graphics.ImageBitmap(20, 20)
            val p = vm.blendPreviews.value!!.second.getValue(ElementBlend.NORMAL.ordinal)
            androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(
                androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr,
                androidx.compose.ui.graphics.Canvas(img), androidx.compose.ui.geometry.Size(20f, 20f),
            ) { with(p) { draw(size) } }
            return img.asAndroidBitmap().getPixel(10, 10)
        }
        val plain = look(false); val filmed = look(true)
        assertEquals(yellow, plain)
        org.junit.Assert.assertNotEquals(plain, filmed)
    }
}
