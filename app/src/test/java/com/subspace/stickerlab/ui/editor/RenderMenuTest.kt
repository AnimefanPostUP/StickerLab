package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.RenderStep
import com.subspace.stickerlab.data.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Element › Rendering: Transform, Order and Blending; what effects work on, and an effect's own render anchor. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class RenderMenuTest : RealEditor() {
    @Test fun orderBlendingAndAnchor() {
        open(Migration.upgrade(AnimDoc.NEW).copy(elements = listOf(
            Element(id = "p", name = "Body", kind = ElementKind.SHAPE, transform = Transform(x = 0.5f, y = 0.5f, size = 0.7f), mods = listOf(Effect.create(EffectType.GLOW).copy(id = "g"))),
            Element(id = "c", name = "Hat", kind = ElementKind.SHAPE, parentId = "p", transform = Transform(x = 0.5f, y = 0.2f, size = 0.3f)),
            Element(id = "f", name = "Box", kind = ElementKind.FOLDER),
        )))
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        fun el(id: String = "p") = vm.ui.value.doc.element(id)!!
        vm.select("p"); prefs.update { it.copy(panelHeightDp = 560) }; idle(20)
        find("Element").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }
        click("Transform"); find("Scale X"); shot("render-transform.png")
        click("Order"); idle(10); shot("render-order.png")
        click("After its children"); assertTrue(el().drawsAfter); click("Before its children"); assertTrue(!el().drawsAfter)
        click("Children"); assertEquals(RenderStep.CHILDREN, el().renderStep); click("Together"); assertEquals(RenderStep.TOGETHER, el().renderStep); shot("render-order2.png")
        click("Blending"); idle(10); find("Opacity"); find("Blend mode"); shot("render-blending.png")
        vm.select("c"); idle(10); click("Order"); idle(10); find("Z offset"); click("Further back"); assertEquals(-1, el("c").z); shot("render-child.png")
        // shown at its row, in the narrow hierarchy and in Layers; gone at 0
        find("z−1"); click("Layers"); idle(10); find("z−1"); shot("render-layers.png")
        vm.setZ("c", 2); idle(10); find("z+2"); vm.setZ("c", 0); idle(10)
        assertTrue(runCatching { find("z+2") }.isFailure)

        // the effect's own
        vm.select("p"); idle(10); click("Effects"); idle(10); settings(); idle(10); click("Mix · Color"); idle(20)
        drag(250f, 800f, 0f, -200f); find("Render anchor"); shot("render-anchor.png")
        click("Children"); assertEquals(RenderStep.CHILDREN, el().mods[0].renderStep); click("Auto"); assertEquals(null, el().mods[0].renderStep)
        click("Writes depth"); assertTrue(!el().mods[0].writesDepth); idle(10); shot("writes-depth.png"); click("Writes depth"); assertTrue(el().mods[0].writesDepth)
        // a folder: effects over what is in it
        vm.select("f"); idle(10); click("Effects over its children"); assertEquals(RenderStep.CHILDREN, el("f").renderStep); idle(10); find("Copy all effects"); shot("render-folder.png")
    }

    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
