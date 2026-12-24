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

    @Test fun aTakenNameGetsTheNextNumber() {
        fun free(n: String, vararg taken: String) = NewElements.freeName(n, taken.toList())
        assertEquals("Shape", free("Shape", "Text"))
        assertEquals("Shape_2", free("Shape", "Shape"))
        assertEquals("Shape_4", free("Shape", "Shape", "Shape_3"))
        // a copy of a numbered one goes on counting
        assertEquals("Shape_3", free("Shape_2", "Shape", "Shape_2"))
        assertEquals("photo_2", free("photo_1", "photo_1"))
        assertEquals("", free("", ""))
        val d = AnimDoc(elements = listOf(el("a"), el("b")))
        assertEquals(listOf("a_2", "a_3", "c"), NewElements.named(d, listOf(el("a"), el("a"), el("c"))).map { it.name })
        assertEquals(listOf("a", "a_2", "b"), NewElements.under(d, el("x").copy(name = "a"), "b").elements.map { it.name }.sorted())
    }
}
