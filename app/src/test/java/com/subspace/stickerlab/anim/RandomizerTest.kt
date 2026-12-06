package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.GradientStop
import com.subspace.stickerlab.data.Gradients
import com.subspace.stickerlab.data.InputVariable
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.VarType
import com.subspace.stickerlab.data.Variables
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Particle randomizers (range + distribution), the gradient color modes and Gradient variables. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class RandomizerTest {
    private val frame = 400f

    private fun ps(vararg p: Pair<String, Float>, dist: Map<String, List<com.subspace.stickerlab.data.CurvePoint>> = emptyMap()) = Element(
        id = "ps", kind = ElementKind.PARTICLES,
        particles = mapOf("count" to 200f, "life" to 1f, "sizeStart" to 1f, "sizeEnd" to 1f, "fadeIn" to 0f, "fadeOut" to 0f) + p,
        particleDist = dist,
    )

    private fun sizes(el: Element) = ParticleSystem(frame).simulate(el, 0.3f).map { it.size / (el.particle("size") * frame) }

    @Test
    fun oldRandomValuesBecomeRanges() {
        val r = ParticleSpecs.randomizer("sizeR")!!
        assertEquals(0.3f to 1f, r.range(ps("sizeVar" to 0.7f)))
        assertEquals(0.5f to 1.5f, ParticleSpecs.randomizer("spinR")!!.range(ps("spinVar" to 0.5f)))
        // the new keys win over the old value
        assertEquals(1.2f to 1.8f, r.range(ps("sizeVar" to 0.7f, "sizeRLo" to 1.2f, "sizeRHi" to 1.8f)))
    }

    @Test
    fun sizesStayInTheRange() {
        val s = sizes(ps("sizeRLo" to 1.2f, "sizeRHi" to 1.8f))
        assertTrue(s.all { it in 1.199f..1.801f })
        assertTrue("spread over the range", s.max() - s.min() > 0.4f)
    }

    @Test
    fun distributionShiftsTheValues() {
        val even = sizes(ps("sizeRLo" to 0f, "sizeRHi" to 1f)).average()
        val low = sizes(ps("sizeRLo" to 0f, "sizeRHi" to 1f, dist = mapOf("sizeR" to ParticleSpecs.DISTRIBUTIONS.first { it.first == "Mostly low" }.second))).average()
        val high = sizes(ps("sizeRLo" to 0f, "sizeRHi" to 1f, dist = mapOf("sizeR" to ParticleSpecs.DISTRIBUTIONS.first { it.first == "Mostly high" }.second))).average()
        assertTrue("low $low < even $even < high $high", low < even - 0.1 && high > even + 0.1)
    }

    @Test
    fun gradientColorModesUseTheGradient() {
        val red = 0xFFFF0000.toInt(); val blue = 0xFF0000FF.toInt()
        val g = listOf(Gradients.Stop(0f, red), Gradients.Stop(1f, blue))
        val el = ps("colorMode" to ParticleSpecs.COLOR_GRADIENT_RANDOM.toFloat(), "mixRLo" to 1f, "mixRHi" to 1f)
        assertTrue(ParticleSystem(frame).simulate(el, 0.3f, gradient = g).all { it.color == blue })
        // over life: a young particle is near the start
        val life = ps("colorMode" to ParticleSpecs.COLOR_GRADIENT_LIFE.toFloat())
        val young = ParticleSystem(frame).simulate(life, 0.3f, gradient = g).minBy { it.age }
        assertTrue(android.graphics.Color.red(young.color) > 200)
    }

    @Test
    fun gradientVariableDrivesBoundEffectsBothWays() {
        val v = InputVariable(id = "g", name = "G", type = VarType.GRADIENT, stops = listOf(GradientStop(0f, 0xFF000000.toInt()), GradientStop(1f, -1)))
        val m = VisualMod.create(ModType.GRADIENT).copy(id = "m", gradientVar = "g")
        val doc = AnimDoc(version = 2, elements = listOf(Element(id = "s", kind = ElementKind.STICKER, mods = listOf(m))), variables = listOf(v))
        val applied = Variables.apply(doc)
        assertEquals(v.gradient, Gradients.stops(applied.element("s")!!.mod("m")!!))
        // the effect's stops edited directly: the variable follows
        val edited = applied.updateElement("s") { e -> e.updateMod("m") { Gradients.withStops(it, Gradients.even(listOf(0xFFFF0000.toInt(), 0xFF00FF00.toInt()))) } }
        val synced = Variables.sync(applied, edited)
        assertEquals(0xFF00FF00.toInt(), Variables.of(synced, "g")!!.stops.last().color)
        assertTrue(Variables.usages(synced, "g").isNotEmpty())
        // removed: the effect keeps its stops, unbound
        val gone = Variables.remove(synced, "g")
        assertNull(gone.element("s")!!.mod("m")!!.gradientVar)
        assertEquals(0xFF00FF00.toInt(), Gradients.stops(gone.element("s")!!.mod("m")!!).last().color)
    }
}
