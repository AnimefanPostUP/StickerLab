package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** How far a Node effect moves the element ([NodeReach]): Repeat copies shifted by a Mapping. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NodeReachTest {
    private fun shifted(count: Float, step: Float, repeat: Boolean = true): VisualMod {
        val nodes = listOf(
            GNode("r", ExtraNodes.REPEAT), GNode("mm", "math"), GNode("uv", "texcoord"), GNode("map", "mapping"),
            GNode("el", "element"), GNode("smp", "sample"), GNode("o", NodeLib.OUTPUT, 400f, 0f),
        ).filter { repeat || it.id != "r" }
        val links = listOfNotNull(
            if (repeat) GLink("r", "index", "mm", "a") else null,
            GLink("mm", "value", "map", "loc"), GLink("uv", "uv", "map", "vector"),
            GLink("map", "vector", "smp", "vector"), GLink("el", "image", "smp", "image"), GLink("smp", "color", "o", "color"),
        )
        // a = Index (or its own 1 without Repeat) × step
        return VisualMod.create(ModType.NODE_FX).copy(
            graph = NodeGraph(nodes = nodes, links = links),
            params = mapOf("r.count" to count, "mm.op" to 2f, "mm.a" to 1f, "mm.b" to step),
        )
    }

    @Test fun repeatCopiesReachTheirShift() {
        // box 200 px wide; 3 passes shifted by 0, 0.2, 0.4 of it: the last is 80 px away
        assertEquals(80f, NodeReach.of(shifted(3f, 0.2f), 1000f, 100f), 0.5f)
        assertEquals(160f, NodeReach.of(shifted(5f, 0.2f), 1000f, 100f), 0.5f)
    }

    @Test fun oneShiftWithoutRepeat() {
        // a = 1: one copy shifted by 0.3 of the box
        assertEquals(60f, NodeReach.of(shifted(1f, 0.3f, repeat = false), 1000f, 100f), 0.5f)
    }

    @Test fun inPlaceGraphReachesNothing() {
        val g = NodeGraph(nodes = listOf(GNode("el", "element"), GNode("o", NodeLib.OUTPUT)), links = listOf(GLink("el", "color", "o", "color")))
        assertEquals(0f, NodeReach.of(VisualMod.create(ModType.NODE_FX).copy(graph = g), 1000f, 100f), 0f)
    }
}
