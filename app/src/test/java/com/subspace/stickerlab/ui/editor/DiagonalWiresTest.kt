package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Diagonal wires in the node editor. */
@RunWith(RobolectricTestRunner::class)
class DiagonalWiresTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun straightOrRound() {
        val g = NodeGraph(
            nodes = listOf(GNode("e", "element", 0f, 0f), GNode("m", "mix_color", 260f, 60f), GNode("o", "output", 760f, 40f), GNode("x", "mix_color", 500f, 0f), GNode("n", "noise", 0f, 420f)),
            links = listOf(GLink("e", "color", "m", "a"), GLink("m", "color", "o", "color"), GLink("n", "color", "m", "b"), GLink("n", "color", "x", "b")),
            lineStyle = NodeGraph.WIRE_DIAGONAL,
        )
        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = listOf(Effect.create(EffectType.NODE_FX).copy(graph = g))) } })
        click("Edit nodes"); idle(30); click("Fit all"); idle(30); shot("wires-diagonal.png")
        // the rounded ones: a tenth of the way level at each end
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        vm.edit { d: AnimDoc -> d.updateElement(d.elements.first { it.mods.isNotEmpty() }.id) { e -> e.copy(mods = e.mods.map { it.copy(graph = g.copy(lineStyle = NodeGraph.WIRE_ROUNDED)) }) } }
        idle(30); shot("wires-rounded.png")
    }
}
