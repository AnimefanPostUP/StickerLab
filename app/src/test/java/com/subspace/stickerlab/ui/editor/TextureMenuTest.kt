package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A Shape becomes a Texture with its button, which opens the Texture Editor; the Texture's menu has the way in and back. */
@RunWith(RobolectricTestRunner::class)
class TextureMenuTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        val b = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        root.draw(android.graphics.Canvas(b)); java.io.File(dir, name).outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun shapeToTexture() {
        open(AnimDoc(elements = listOf(Element(id = "s", name = "Star", kind = ElementKind.SHAPE, shape = mapOf("shape" to 3f)))))
        prefs.update { it.copy(panelHeightDp = 600) }
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        fun kind() = vm.ui.value.doc.element("s")!!.kind
        click("Element"); idle(10); click("Shape"); idle(10); drag(500f, 800f, 0f, -500f); find("Turn into"); shot("shape-menu.png")
        click("Turn into a Texture"); idle(20)
        assertEquals(ElementKind.TEXTURE, kind())
        find("Back to the scene"); shot("texture-editor.png"); click("Done"); idle(20)
        find("Texture Editor"); shot("texture-menu.png")
        click("Back to the shape"); assertEquals(ElementKind.SHAPE, kind())
        // the globals' tab
        click("Resources"); click("Globals"); find("Global values"); shot("globals.png")
    }
}
