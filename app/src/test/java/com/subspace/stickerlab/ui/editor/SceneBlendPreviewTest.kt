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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The blend menu of a Background's first effect (how it goes over the scene) has the previews too. */
@RunWith(RobolectricTestRunner::class)
class SceneBlendPreviewTest : RealEditor() {
    private fun back(id: String, color: Int, blend: ModBlend = ModBlend.BEHIND) = Element(id = id, kind = ElementKind.BACKGROUND, mods = listOf(
        VisualMod.create(ModType.BACKGROUND).copy(id = "m$id", blend = blend, params = mapOf("speed" to 0f), colors = mapOf("c1" to color, "c2" to color, "c3" to color)),
    ))
    private val yellow = 0xFFFFFF00.toInt(); private val cyan = 0xFF00FFFF.toInt()
    private fun mid(d: AnimDoc) = FrameRenderer(40, allowGpu = false).render(StickerSource { null }, d, 0).getPixel(20, 20)

    @Test fun everyModeLooksAsItWillBe() {
        for (own in listOf(ModBlend.BEHIND, ModBlend.MULTIPLY)) {
            val doc = AnimDoc(elements = listOf(back("low", yellow), back("top", cyan, own)))
            val t = BlendTarget.Scene("top", "mtop")
            fun look(b: ElementBlend) = mid(withBlend(doc, t, b.ordinal)!!)
            assertEquals("$own", cyan, look(ElementBlend.NORMAL))
            assertEquals("$own", 0xFF00FF00.toInt(), look(ElementBlend.MULTIPLY))
            assertEquals("$own", -1, look(ElementBlend.SCREEN))
            // what the button says is what is drawn
            val el = doc.element("top")!!
            assertEquals(mid(doc), look(sceneBlendOf(el, el.mods[0])))
        }
    }

    @Test fun theMenuHasThem() {
        open(AnimDoc(elements = listOf(back("low", yellow))))
        prefs.update { it.copy(blendPreviews = true) }; idle()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        click("Scene: ")
        // the open menu asks for the pictures: one per mode
        repeat(100) { if ((vm.blendPreviews.value?.second?.size ?: 0) < ElementBlend.entries.size) { root.draw(android.graphics.Canvas(sheet)); idle(5) } }
        assertEquals(BlendTarget.Scene("low", "mlow"), vm.blendPreviews.value?.first)
        assertEquals(ElementBlend.entries.size, vm.blendPreviews.value!!.second.size)
    }
}
