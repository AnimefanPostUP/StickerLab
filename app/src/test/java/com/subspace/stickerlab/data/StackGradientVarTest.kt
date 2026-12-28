package com.subspace.stickerlab.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A Gradient effect inside an Effect stack node follows its global gradient as one on the element does. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StackGradientVarTest {
    @Test fun aStackedGradientFollowsItsGlobal() {
        val stops = listOf(Gradients.Stop(0f, -65536), Gradients.Stop(1f, -16776961))
        val v = GlobalVariable(name = "G", type = VarType.GRADIENT, stops = GlobalVariable.stopsOf(stops))
        val fx = VisualMod.create(ModType.GRADIENT).copy(gradientVar = v.id)
        val node = VisualMod.create(ModType.NODE_FX).copy(graph = NodeGraph(nodes = listOf(GNode("s", "effects", mods = listOf(fx))), links = emptyList()))
        val el = Element(id = "a", kind = ElementKind.SHAPE, mods = listOf(node))
        val doc = Variables.apply(AnimDoc(version = 2, elements = listOf(el), variables = listOf(v)))
        assertEquals(v.gradient, Gradients.stops(doc.element("a")!!.mod(fx.id)!!))
        assertEquals(1, Variables.usages(doc, v.id).size)
        assertNull(Variables.remove(doc, v.id).element("a")!!.mod(fx.id)!!.gradientVar)
    }
}
