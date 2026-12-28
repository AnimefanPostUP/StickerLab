package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.anim.NodeLib
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A setting of a stacked effect can be pinned (shown in the Effects tab). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StackInputTest {
    @Test fun aStackedEffectsSettingCanBePinned() {
        val fx = VisualMod.create(ModType.GLOW)
        val m = VisualMod.create(ModType.NODE_FX).copy(graph = NodeGraph(nodes = listOf(GNode("s", NodeLib.EFFECTS, mods = listOf(fx))), links = emptyList()))
        val doc = AnimDoc(version = 2, elements = listOf(Element(id = "a", kind = ElementKind.SHAPE, mods = listOf(m))))
        val param = fx.spec.params.first().key
        val got = nodeExposable(doc, Props.modParam("a", fx.id, param))!!
        assertEquals(Triple("a", m.id, StackInput.key(fx.id, param, false)), got)
        assertEquals(param, StackInput.parse(got.third)!!.param)
        assertNull(nodeExposable(doc, Props.modAnchor("a", fx.id)))
    }
}
