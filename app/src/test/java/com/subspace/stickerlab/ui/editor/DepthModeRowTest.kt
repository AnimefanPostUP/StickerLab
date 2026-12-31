package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** None / Depth / Parallax beside the strength, and the Bones menu's sliders. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class DepthModeRowTest : RealEditor() {
    private fun model(): EditorViewModel {
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        return androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
    }
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The bar's [t]: the one in the row of its None. */
    private fun clickBeside(t: String) {
        find("None"); val row = nodes().last { text(it) == "Parallax" }.boundsInRoot.center.y
        val at = nodes().first { text(it) == t && kotlin.math.abs(it.boundsInRoot.center.y - row) < 6f }.boundsInRoot.center
        drag(at.x, at.y, 0f, 0f)
    }

    @Test fun modes() {
        open(Migration.upgrade(AnimDoc.NEW).copy(elements = listOf(Element(id = "a", name = "One", kind = ElementKind.SHAPE), Element(id = "b", name = "Two", kind = ElementKind.SHAPE))))
        val vm = model(); prefs.update { it.copy(panelHeightDp = 560) }; idle(10)
        fun lens() = vm.ui.value.doc.camera.lens
        find("Layers").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }; click("Depth"); idle(20)
        shot("depth-none.png")
        clickBeside("Depth"); idle(10); assertEquals(LensSpecs.DepthMode.DEPTH, LensSpecs.mode(lens())); find("45°"); shot("depth-on.png")
        clickBeside("Parallax"); idle(10); assertEquals(LensSpecs.DepthMode.PARALLAX, LensSpecs.mode(lens())); find("Strength"); shot("depth-parallax.png")
        clickBeside("None"); idle(10); assertEquals(LensSpecs.DepthMode.NONE, LensSpecs.mode(lens())); assertEquals(0.5f, lens()["fov"])
    }

    @Test fun boneSliders() {
        val bones = BoneSystem(joints = listOf(Joint("j0", 0f, 0.2f), Joint("j1", 0f, 0f)), bones = listOf(Bone("b0", "j0", "j1")))
        val bend = Effect.create(EffectType.BEND).let { it.copy(id = "bend", params = it.params + mapOf("physics" to 1f, "limits" to 1f)) }
        open(Migration.upgrade(AnimDoc.NEW).copy(elements = listOf(Element(id = "a", name = "One", kind = ElementKind.SHAPE, boneSystem = bones, mods = listOf(bend)))))
        val vm = model(); vm.select("a"); prefs.update { it.copy(panelHeightDp = 700) }; idle(10)
        find("Bones").boundsInRoot.center.let { drag(it.x, it.y, 0f, 0f) }; idle(20)
        find("Floppiness"); shot("bones-1.png"); drag(250f, 800f, 0f, -420f); idle(10); shot("bones-2.png")
    }
}
