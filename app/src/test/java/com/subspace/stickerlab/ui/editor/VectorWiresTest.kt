package com.subspace.stickerlab.ui.editor

import androidx.compose.ui.geometry.Offset
import com.subspace.stickerlab.anim.EffectNodes
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The wires of vectors are as many thin lines as they have values; the RGB curves node picks its curve by buttons. */
@RunWith(RobolectricTestRunner::class)
class VectorWiresTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun linesAndButtons() {
        val sizes = listOf(2, 3, 4)
        val g = NodeGraph(
            nodes = listOf(GNode("v", "value", 0f, 0f), GNode("c", EffectNodes.RGB_CURVES, 0f, 300f), GNode("o", "output", 500f, 330f)) +
                sizes.flatMap { listOf(GNode("a$it", "combine_xyz", 0f, -200f * it), GNode("b$it", "separate_xyz", 380f, -200f * it - 60f)) },
            links = sizes.map { GLink("a$it", "vector", "b$it", "vector") } + GLink("c", "result", "o", "color"),
            lineStyle = NodeGraph.WIRE_CURVED,
        )
        var m = Effect.create(EffectType.NODE_FX).copy(graph = g, params = sizes.associate { "a$it.size" to it - 2f })
        m = withCurve(m, "c", listOf(Offset.Zero, Offset(0.5f, 0.8f), Offset(1f, 1f)), "r_")
        m = withCurve(m, "c", listOf(Offset.Zero, Offset(0.5f, 0.2f), Offset(1f, 1f)), "b_")
        val props = { id: String, k: String -> com.subspace.stickerlab.anim.NodePlans.prop(m, id, k) }
        val view = ScopeView(g, null, { NodeLayout.of(it, props, null, 2) }, { Offset.Zero })
        assertEquals(mapOf("a2" to 2, "a3" to 3, "a4" to 4, "c" to 1), Wires(view, null, props).routes.associate { it.l.from to it.strands })
        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = listOf(m)) } })
        prefs.update { it.copy(panelHeightDp = 620) }; idle()
        click("Edit nodes"); idle(30); click("Fit all"); idle(30); shot("vec-all.png")
        click("Green"); idle(20); shot("vec-green.png")
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        assertEquals("g_", curvePrefix(vm.ui.value.doc.elements.first { it.mods.isNotEmpty() }.mods[0], EffectNodes.RGB_CURVES, "c"))
    }
}
