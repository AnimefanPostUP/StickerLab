package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.NewElements
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** New elements land on the row under the selected one ([NewElements]). */
class NewElementsTest {
    private fun el(id: String, kind: ElementKind = ElementKind.SHAPE, parent: String? = null) = Element(id = id, name = id, kind = kind, parentId = parent)
    private val new = el("new")
    /** The rows under [parent], top first. */
    private fun AnimDoc.rows(parent: String? = null) = layerOrder(parent).reversed().map { it.id }

    @Test fun rightUnderTheSelected() {
        val d = AnimDoc(elements = listOf(el("c"), el("b"), el("a")))
        assertEquals(listOf("a", "b", "new", "c"), NewElements.under(d, new, "b").rows())
        assertEquals(listOf("new", "a", "b", "c"), NewElements.under(d, new, null).rows())
    }

    @Test fun underASiblingWithAnotherZ() {
        val d = AnimDoc(elements = listOf(el("g", ElementKind.GROUP), el("x", parent = "g"), el("y", parent = "g").withZ(5), el("w", parent = "g").withZ(-2)))
        assertEquals(listOf("y", "new", "x", "w"), NewElements.under(d, new, "y").rows("g"))
        assertEquals(listOf("y", "x", "w", "new"), NewElements.under(d, new, "w").rows("g"))
    }

    @Test fun aFolderTakesItAsItsFirstRow() {
        val d = AnimDoc(elements = listOf(el("f", ElementKind.FOLDER).copy(collapsed = true), el("x", parent = "f"), el("y", parent = "f").withZ(5)))
        val r = NewElements.under(d, new, "f")
        assertEquals(listOf("new", "y", "x"), r.rows("f"))
        assertFalse(r.element("f")!!.collapsed)
    }
}
