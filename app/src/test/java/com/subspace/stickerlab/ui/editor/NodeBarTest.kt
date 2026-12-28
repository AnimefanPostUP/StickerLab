package com.subspace.stickerlab.ui.editor

import android.graphics.*
import com.subspace.stickerlab.anim.*
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The node editor's bar, the wires' actions, the alpha switch at the outputs, the popups beside their buttons, the sliders' fine values. */
@RunWith(RobolectricTestRunner::class)
class NodeBarTest : RealEditor() {
    private fun shot(name: String) = System.getenv("SHEET_DIR")?.let { dir ->
        root.draw(Canvas(sheet)); java.io.File(dir, name).outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun count(t: String) = nodes().count { text(it).startsWith(t) && !it.boundsInRoot.isEmpty }

    @Test fun barAndWires() {
        // dragged values: fine, tidy
        assertEquals(0.123f, slideTidy(0.12345f, 1f), 1e-6f); assertEquals(12.3f, slideTidy(12.345f, 100f), 1e-4f)
        // the color with and without its alpha
        val g = NodeGraph(
            nodes = listOf(GNode("e", "element", 0f, 0f), GNode("m", "gamma", 230f, 0f), GNode("o", "output", 480f, 0f)),
            links = listOf(GLink("e", "color", "m", "color"), GLink("m", NodeLib.def("gamma")!!.outs[0].key, "o", "color")),
        )
        val direct = g.copy(links = listOf(GLink("e", "color", "o", "color")))
        fun corner(carry: Float?): Int {
            val m = Effect.create(EffectType.NODE_FX).copy(graph = direct, params = carry?.let { mapOf("e.${NodeLib.CARRY}" to it) } ?: emptyMap(), colors = emptyMap())
            val b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888); Canvas(b).drawRect(16f, 16f, 48f, 48f, Paint().apply { color = Color.WHITE })
            val out = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            EffectRenderer(64, 64).apply(listOf(m), EffectContext(64, 64, 0.3f, 32f, BitmapLayer(b), PointF(32f, 32f), 16f, RectF(16f, 16f, 48f, 48f))).draw(Canvas(out), 0f, 0f, null)
            return Color.alpha(out.getPixel(4, 4))
        }
        assertEquals(0, corner(null)); assertEquals(0, corner(1f)); assertEquals(255, corner(0f))

        open(Migration.upgrade(AnimDoc.NEW).let { d -> d.updateElement(d.elements.first().id) { it.copy(mods = listOf(Effect.create(EffectType.NODE_FX).copy(graph = g))) } })
        prefs.update { it.copy(panelHeightDp = 620) }; idle()
        var c = root.findViewById<android.view.View>(android.R.id.content).context
        while (c !is androidx.activity.ComponentActivity) c = (c as android.content.ContextWrapper).baseContext
        val vm = androidx.lifecycle.ViewModelProvider(c)[EditorViewModel::class.java]
        fun now() = vm.ui.value.doc.elements.first { it.mods.isNotEmpty() }.mods[0]
        click("Edit nodes"); idle(30); click("Fit all"); idle(30); shot("bar.png")
        // no Preview node: no switch for it in the bar; the effect's own switch is on the Output
        assertEquals(0, count("Preview on (tap") + count("Preview off (tap")); click("Node effect on"); assertEquals(false, now().on); click("Node effect off"); assertEquals(true, now().on)
        // the view options in the bar, the actions on the canvas
        assertTrue(find("View options").boundsInRoot.bottom <= find("Node actions").boundsInRoot.top + 1f)
        // the alpha switch
        val w = { com.subspace.stickerlab.anim.NodeWidths(now().graph!!, { id, k -> NodePlans.prop(now(), id, k) }).carries("e", "color") }
        assertTrue(w()); click("Alpha is in the color too"); assertTrue(!w()); idle(20); shot("bar-opaque.png"); click("The color is opaque"); assertTrue(w())
        // the popup right by its button
        val b = nodes().filter { text(it).startsWith("Node options") && !it.boundsInRoot.isEmpty }[0].boundsInRoot
        click("Node options"); idle(20); shot("bar-popup.png")
        val p = find("Drag to move the window").boundsInRoot
        assertTrue("$b $p", p.top >= b.bottom - 1f && p.top - b.bottom < 60f && kotlin.math.abs(p.center.x - b.center.x) < 260f)
        click("Close the window")
        // a wire picked: its actions make a joint in it, or a jump of it
        fun types() = now().graph!!.nodes.map { it.type }
        fun pick(l: GLink) {
            val gr = now().graph!!
            val v = ScopeView(gr, null, { NodeLayout.of(it, { id, k -> NodePlans.prop(now(), id, k) }, { k -> gr.linkInto(it.id, k) != null }, 2) }, { androidx.compose.ui.geometry.Offset.Zero })
            // canvas dp to the screen: by two cards' menus, whose places are known
            val h = Wires(v, null).let { w -> w.handles[w.routes.indexOfFirst { it.l.same(l) }] }
            val o = nodes().filter { text(it).startsWith("Node options") && !it.boundsInRoot.isEmpty }.map { it.boundsInRoot.center }
            val e = v.boxes().getValue("e"); val oo = v.boxes().getValue("o"); val first = o.minBy { it.x }; val last = o.maxBy { it.x }
            val k = (last.x - first.x) / (oo.right - e.right)
            drag(first.x + (h.x - e.right) * k + 10f * k, first.y + (h.y - e.top - NodeLayout.HEAD / 2) * k, 0f, 0f); idle(20)
        }
        val el = GLink("e", "color", "m", "color")
        pick(el); shot("bar-wire.png"); click("Wire actions"); idle(20); shot("bar-wire-menu.png"); inMenu { click("Make a joint in it") }; idle(20)
        assertEquals(1, types().count { it == NodeLib.REROUTE }); assertTrue(w())
        vm.undo(); idle(20); pick(el); click("Wire shape"); idle(20); inMenu { click("Make a jump") }; idle(20); shot("bar-jump.png")
        assertEquals(1, types().count { it == NodeGraph.JUMP_IN }); assertEquals(1, types().count { it == NodeGraph.JUMP_OUT })
        // with a Preview node: its switch is in the bar
        vm.edit { d: AnimDoc -> d.updateElement(d.elements.first { it.mods.isNotEmpty() }.id) { x -> x.copy(mods = x.mods.map { m -> m.copy(graph = g.copy(nodes = g.nodes + GNode("v", NodeLib.VIEWER, 200f, 200f), links = g.links + GLink("e", "image", "v", "in"))) }) } }
        idle(40); shot("bar-viewer.png"); assertEquals(1, count("Preview on (tap") + count("Preview off (tap"))
    }
}
