package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.MathStack
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** An operation of a Math node is dragged by its handle to another place (the canvas under it does not take the finger). */
@RunWith(RobolectricTestRunner::class)
class MathDragTest : RealEditor() {
    @Test fun reorders() {
        val g0 = NodeGraph(listOf(GNode("n", MathStack.TYPE, 0f, 0f), GNode("o", com.subspace.stickerlab.anim.NodeLib.OUTPUT, 260f, 0f)), emptyList())
        val m0 = MathStackEdit.add(VisualMod.create(ModType.NODE_FX).copy(id = "m", graph = g0), g0, g0.node("n")!!, 2)
        assertEquals(2, MathStack.steps(m0.graph!!.node("n")!!).size)
        open(AnimDoc(elements = listOf(Element(id = "s", kind = ElementKind.STICKER, mods = listOf(m0)))))
        click("Open the settings"); click("Edit nodes")
        // the operations by their symbols, from the top
        fun order() = nodes().filter { text(it) == "+" || text(it) == "×" }.sortedBy { it.boundsInRoot.top }.map { text(it) }
        find(HANDLE); idle(20); find(HANDLE)
        val h = find(HANDLE).boundsInRoot; val h2 = find(HANDLE, 1).boundsInRoot
        assertEquals(listOf("+", "×"), order())
        drag(h.center.x, h.center.y, 0f, (h2.top - h.top) * 1.4f)
        find(HANDLE); idle(); find(HANDLE)
        assertEquals("the canvas stays", h.left, find(HANDLE).boundsInRoot.left, 1f)
        assertEquals(listOf("×", "+"), order())
    }
    private companion object { const val HANDLE = "Drag to reorder, or onto another Math" }
}
