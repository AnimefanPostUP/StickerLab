package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Which nodes and elements the output ranges ([NodeRanges.outputs]) are there for. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class OutRangeCoverageTest {
    private fun outputs(kind: ElementKind, type: String): Map<String, String> {
        val g = NodeGraph(listOf(GNode("n", type), GNode("o", NodeLib.OUTPUT)), emptyList())
        val e = Element(id = "a", kind = kind, mods = listOf(VisualMod.create(ModType.NODE_FX).copy(id = "m", graph = g)))
        return NodeRanges.outputs({ null }, AnimDoc(version = 2, elements = listOf(e)), "a", "m", "n")
    }

    @Test fun everyNodeWithValues() {
        // (a reroute or a jump with nothing in it has no value, a motion is no number)
        val none = NodeLib.all.filter { d -> d.outs.any { it.type != ST.ANY && it.type != ST.MATRIX } }.filter { d -> outputs(ElementKind.SHAPE, d.id).let { r -> d.outs.any { it.type != ST.MATRIX && it.key !in r } } }
        assertEquals(emptyList<String>(), none.map { it.id })
    }

    @Test fun alsoWithoutAPicture() {
        val none = ElementKind.entries.filter { outputs(it, "texcoord").size != 3 }
        assertEquals(emptyList<ElementKind>(), none)
    }

    @Test fun aReroutesTypeIsWhatComesIn() {
        val g = NodeGraph(listOf(GNode("v", "value"), GNode("n", NodeLib.REROUTE), GNode("o", NodeLib.OUTPUT)), listOf(GLink("v", "value", "n", "in")))
        val e = Element(id = "a", kind = ElementKind.SHAPE, mods = listOf(VisualMod.create(ModType.NODE_FX).copy(id = "m", graph = g)))
        assertEquals(mapOf("out" to "0.5"), NodeRanges.outputs({ null }, AnimDoc(version = 2, elements = listOf(e)), "a", "m", "n"))
    }
}
