@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.subspace.stickerlab.anim

import android.graphics.Color
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Source and Setting value: nodes that take another effect, layer, shape or setting by reference. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SourceNodesTest {
    private val n = 96
    private fun px(d: AnimDoc, x: Int, y: Int): Int = FrameRenderer(n, allowGpu = false).render(ImageSource { null }, d, 0).getPixel(x, y)

    /** A Node effect that shows output [out] of a Source from [from]. */
    private fun show(from: Int, ref: String = "", out: String = "color", vararg more: Pair<String, Float>) = Effect.create(EffectType.NODE_FX).copy(
        id = "nodes", graph = NodeGraph(listOf(GNode("s", SourceNodes.SOURCE, ref = ref), GNode("o", NodeLib.OUTPUT)), listOf(GLink("s", out, "o", "color"))),
        params = mapOf("s.from" to from.toFloat()) + more.associate { "s." + it.first to it.second }, colors = emptyMap(),
    )
    private fun box(id: String, color: Int, x: Float = 0.5f, mods: List<Effect> = emptyList()) =
        Element(id = id, kind = ElementKind.SHAPE, transform = Transform(x = x, size = 0.5f), mods = mods, shape = mapOf("corner" to 0f), shapeColors = mapOf("fill" to color))

    @Test fun layersAndTheElementItself() {
        val red = Color.RED; val blue = Color.BLUE
        assertEquals(red, px(AnimDoc(elements = listOf(box("a", red), box("b", blue, mods = listOf(show(Masks.FROM_BEHIND))))), 48, 48))
        assertEquals(red, px(AnimDoc(elements = listOf(box("a", red), box("b", blue, mods = listOf(show(Masks.FROM_PICKED, "a"))))), 48, 48))
        assertEquals(blue, px(AnimDoc(elements = listOf(box("b", blue, mods = listOf(show(Masks.FROM_SELF))))), 48, 48))
        // hidden while it is only there for this
        val d = AnimDoc(elements = listOf(box("a", red, 0.2f), box("b", blue, 0.7f, listOf(show(Masks.FROM_PICKED, "a", "color", Masks.HIDE to 1f)))))
        assertTrue("a" in Masks.hidden(d)); assertTrue(Grabs.read(d.elements[1].mods) == setOf(Masks.PICKED + "a"))
    }

    @Test fun otherEffects() {
        val neg = Effect.create(EffectType.ADJUST).copy(id = "neg", params = mapOf("brightness" to -1f))
        val red = Color.RED
        val dark = px(AnimDoc(elements = listOf(box("b", red, mods = listOf(neg)))), 48, 48)
        assertTrue("$dark", dark != red)
        // without any effect, what the effect before draws, a picked one, one after it that is hidden then
        fun of(vararg m: Effect) = px(AnimDoc(elements = listOf(box("b", red, mods = m.toList()))), 48, 48)
        assertEquals(red, of(neg, show(Masks.FROM_ALONE)))
        assertTrue(of(show(Masks.FROM_EFFECT, Props.mod("b", "neg"), "color", Masks.HIDE to 1f), neg).let { it == dark })
        val two = of(neg, show(Masks.FROM_EFFECT_BEFORE)); assertTrue(two != red)
        // itself and one that is gone: nothing
        assertEquals(0, Color.alpha(of(show(Masks.FROM_EFFECT, Props.mod("b", "nodes"))))); assertEquals(0, Color.alpha(of(show(Masks.FROM_EFFECT, "e/b/x/gone"))))
    }

    @Test fun shapesAndAsAMask() {
        val m = show(Masks.FROM_SHAPE, "", "shape", "shape" to 0f, "size" to 0.5f)
        val mid = px(AnimDoc(elements = listOf(box("b", Color.BLUE, mods = listOf(m)))), 48, 48); assertTrue(Color.red(mid) > 200)
        // there and back through the Mask's selector
        val k = SourceNodes.asMask(m, m.graph!!.nodes[0]); assertEquals(Masks.FROM_SHAPE, k.i(Masks.SOURCE))
        val p = SourceNodes.withMask(m, "s", k.copy(cutElement = "a", params = k.params + (Masks.SOURCE to Masks.FROM_PICKED.toFloat())))
        assertEquals("a", p.graph!!.node("s")!!.ref); assertEquals(Masks.FROM_PICKED, p.params["s.from"]!!.toInt())
        assertEquals("a", SourceNodes.asMask(p, p.graph!!.nodes[0]).cutElement)
    }

    @Test fun theValueOfAnotherSetting() {
        val path = Props.shape("a", "aspect")
        val m = Effect.create(EffectType.NODE_FX).copy(graph = NodeGraph(listOf(GNode("v", SourceNodes.SETTING, ref = path), GNode("o", NodeLib.OUTPUT)), listOf(GLink("v", "part", "o", "color"))), params = emptyMap(), colors = emptyMap())
        fun d(v: Float) = Props.setNumber(AnimDoc(elements = listOf(box("a", Color.RED, 0.1f), box("b", Color.BLUE, 0.7f, listOf(m)))), path, v)
        for ((v, want) in listOf(-1f to 0, 0f to 128, 1f to 255)) assertEquals(want.toFloat(), Color.red(px(d(v), 67, 48)).toFloat(), 3f)
        // the same document is worked out once; one without such nodes stays itself
        val x = d(0f); assertTrue(SourceNodes.resolve(x) === SourceNodes.resolve(x)); val y = AnimDoc(elements = listOf(box("a", Color.RED))); assertTrue(SourceNodes.resolve(y) === y)
        assertTrue(SceneLinks.of(x).any { it.kind == "Setting value" })
    }
}
