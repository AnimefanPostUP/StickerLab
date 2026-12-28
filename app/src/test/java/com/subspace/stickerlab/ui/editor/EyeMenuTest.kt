package com.subspace.stickerlab.ui.editor

import androidx.activity.compose.setContent
import com.subspace.stickerlab.data.OverlayPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The preview's eye button: a tap opens the tiles for helper drawings and elements, each kind with "Toggle all". */
@RunWith(RobolectricTestRunner::class)
class EyeMenuTest : RealEditor() {
    @Test fun tilesSwitchPartsAndAll() {
        open()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        fun shown() = OverlayPart.entries.filter { overlayOn(prefs.settings.value, it) }
        prefs.update { it.copy(overlayOff = false, overlayHidden = emptySet(), previewButtonsShown = true) }; idle(20)
        val main = root
        click("Show and hide helper drawings and elements"); idle(20)
        // (the menu is a window of its own)
        root = org.robolectric.shadows.ShadowView::class.java.let {
            val wm = Class.forName("android.view.WindowManagerGlobal"); val g = wm.getMethod("getInstance").invoke(null)
            @Suppress("UNCHECKED_CAST") (wm.getDeclaredField("mViews").apply { isAccessible = true }.get(g) as List<android.view.View>).last { v -> v !== main }
        }
        find("Bones"); find("Motion path")
        click("Bones"); assertEquals(OverlayPart.entries - OverlayPart.BONES, shown())
        click("Toggle all"); assertEquals(emptyList<OverlayPart>(), shown())
        // a tile while all are off: its part alone
        click("Anchors"); assertEquals(listOf(OverlayPart.ANCHORS), shown())
        click("Toggle all"); click("Toggle all"); assertEquals(OverlayPart.entries.toList(), shown())
        assertTrue(vm.ui.value.doc.elements.all { it.visible })
        System.getenv("SHEET_DIR")?.let { dir ->
            prefs.update { flipOverlay(flipOverlay(it, OverlayPart.BONES), OverlayPart.PATH) }
            c.setContent { androidx.compose.material3.MaterialTheme(androidx.compose.material3.darkColorScheme()) { androidx.compose.material3.Surface { VisibilityContent(vm.ui.value, vm, prefs.settings.value) } } }
            idle(20)
            val b = android.graphics.Bitmap.createBitmap(main.width, main.height, android.graphics.Bitmap.Config.ARGB_8888)
            main.draw(android.graphics.Canvas(b)); java.io.File(dir, "eye.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
