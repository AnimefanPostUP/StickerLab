package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.ExtraNodes
import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.anim.NodeWidths
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.NodeGraph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Vectors of 2, 3 and 4 values on the cards. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NodeVecTest {
    private fun prop(g: NodeGraph) = { n: String, k: String -> g.node(n)?.let { NodeLib.of(it)?.prop(k)?.def } ?: 0 }

    private fun rows(g: NodeGraph): List<String> {
        val n = g.node("s")!!
        return NodeLayout.of(n, prop(g), { k -> g.linkInto("s", k) != null }, NodeWidths(g, prop(g)).swizzle("s")).props.map { it.key }
    }

    @Test fun swizzleShowsTwoUnlessMoreGoIn() {
        val s = GNode("s", ExtraNodes.SWIZZLE)
        assertEquals(listOf("size", "x", "y", "centered"), rows(NodeGraph(nodes = listOf(s))))
        fun with(v: GNode, out: String) = NodeGraph(nodes = listOf(v, s), links = listOf(GLink("v", out, "s", "in")))
        assertEquals(listOf("size", "x", "y", "centered"), rows(with(GNode("v", "vector"), "vector")))
        assertEquals(listOf("size", "x", "y", "z", "centered"), rows(with(GNode("v", "vector", ints = mapOf("v3:vector" to true)), "vector")))
        assertEquals(listOf("size", "x", "y", "z", "w", "centered"), rows(with(GNode("v", "vector", ints = mapOf("v4:vector" to true)), "vector")))
        assertEquals(listOf("size", "x", "y", "z", "w", "centered"), rows(with(GNode("v", "rgb"), "color")))
    }

    @Test fun fieldsFollowTheSetting() {
        fun g(vararg ints: String) = NodeGraph(nodes = listOf(GNode("s", "vector", ints = ints.associateWith { true })))
        fun keys(g: NodeGraph) = exposable(g, g.node("s")!!, prop(g)).map { it.first }
        assertEquals(listOf("s.vector.x", "s.vector.y"), keys(g()))
        assertEquals(listOf("s.vector.x", "s.vector.y", "s.vector.z"), keys(g("v3:vector")))
        assertEquals(listOf("s.vector.x", "s.vector.y", "s.vector.z", "s.vector.w"), keys(g("v4:vector")))
        fun w(g: NodeGraph) = NodeLayout.of(g.node("s")!!, prop(g)).w
        assertTrue(w(g()) < w(g("v3:vector")) && w(g("v3:vector")) < w(g("v4:vector")))
    }

    @Test fun theOldNodeIsKeptButNotOffered() {
        assertTrue(NodeLib.def(ExtraNodes.COLOR_TO_VECTOR) != null)
        assertTrue(NodeLib.all.none { it.id == ExtraNodes.COLOR_TO_VECTOR } && NodeLib.all.any { it.id == ExtraNodes.SWIZZLE })
    }
}
