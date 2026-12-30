package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Parts of a node's value shown in the effect's settings: it becomes an Input there. */
@RunWith(RobolectricTestRunner::class)
class NodeMenuPartsTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(android.graphics.Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun aNodesValueShowsItsPartsInTheEffect() {
        val g = NodeGraph(nodes = listOf(GNode("n", "noise", 0f, 0f), GNode("o", "output", 400f, 0f)), links = listOf(GLink("n", "color", "o", "color")))
        val (key, what) = exposable(g, g.node("n")!!) { _, _ -> 0 }.first { it.second.first.type == com.subspace.stickerlab.anim.ST.FLOAT }
        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = listOf(Effect.create(EffectType.NODE_FX).copy(id = "fx", graph = g, params = mapOf(key to what.first.def[0])))) } })
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        prefs.update { it.copy(panelHeightDp = 560) }; idle(20)
        fun doc() = vm.ui.value.doc
        val el = doc().elements.first { it.mods.isNotEmpty() }; val path = com.subspace.stickerlab.data.Props.modParam(el.id, "fx", key)
        vm.switchDriver(path, random = true, on = true); idle(10)
        val dr = com.subspace.stickerlab.data.Drivers.random(doc(), path)!!
        assertEquals(dr.random(0.3f), com.subspace.stickerlab.data.Props.number(com.subspace.stickerlab.data.Drivers.apply(doc(), 0.3f), path)!!, 1e-4f)
        vm.setMenuParts(path, com.subspace.stickerlab.data.MenuParts.RANDOM, true); idle(20)
        assertEquals(listOf(key), doc().element(el.id)!!.mod("fx")!!.graph!!.exposed)
        settings(); idle(20); shot("node-parts.png"); find("Random slider"); find("Random values over the loop")
    }
}
