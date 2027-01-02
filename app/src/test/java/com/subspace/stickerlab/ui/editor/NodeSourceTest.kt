package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.SourceNodes
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Source and Setting value nodes: picked beside the effect's other settings (as Inputs) and on their cards. */
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35], qualifiers = "w411dp-h892dp-port-night-mdpi", application = android.app.Application::class)
class NodeSourceTest : MaskTab() {
    private val graph = NodeGraph(
        listOf(GNode("s", SourceNodes.SOURCE, 20f, 20f), GNode("v", SourceNodes.SETTING, 20f, 260f), GNode("o", NodeLib.OUTPUT, 260f, 20f)),
        listOf(GLink("s", "color", "o", "color")), exposed = listOf(SourceNodes.input("s"), SourceNodes.input("v")),
    )

    @Test fun pickedInTheTabAndInTheEditor() {
        open(AnimDoc(
            elements = listOf(
                Element(id = "a", name = "My star", kind = ElementKind.SHAPE),
                Element(id = "r", name = "Top", kind = ElementKind.SHAPE, mods = listOf(Effect.create(EffectType.NODE_FX).copy(id = "k", graph = graph, params = emptyMap(), colors = emptyMap()))),
            ),
            globals = listOf(GlobalField(path = Props.shape("a", "aspect"), label = "Star width")),
        ))
        val vm = model(); vm.select("r"); prefs.update { it.copy(panelHeightDp = 700) }; idle(20); settings(); idle(20); shot("source-tab.png")
        fun m() = vm.ui.value.doc.element("r")!!.mods.single()
        fun ref(n: String) = m().graph!!.node(n)!!.ref
        // a pinned setting
        click("Star width"); idle(5); assertEquals(Props.shape("a", "aspect"), ref("v"))
        // what the picture is from: a layer
        click("Layer", nodes().filter { text(it).startsWith("Layer") && !it.boundsInRoot.isEmpty }.indexOfFirst { text(it) == "Layer" }); idle(5); click("Mask from: Pick a layer"); idle(5); assertEquals(Masks.FROM_PICKED, m().params["s.from"]!!.toInt())
        click("Pick a layer"); inMenu { click("My star") }; idle(10); assertEquals("a", ref("s")); shot("source-tab2.png")
        // the cards say it, and open the same
        click("Edit nodes"); idle(40); shot("source-nodes.png")
        assertTrue(nodes().any { text(it).startsWith("My star") }); click("Star width ▾"); idle(20); shot("source-panel.png")
        assertTrue(nodes().any { text(it) == "Which setting" })
    }
}
