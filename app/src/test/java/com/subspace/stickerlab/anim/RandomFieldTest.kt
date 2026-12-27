package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.CurveShape
import com.subspace.stickerlab.data.DriveMode
import com.subspace.stickerlab.data.Drivers
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.ValueDriver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Random values: a particle setting with another one for every particle, any number with another one over the loop. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class RandomFieldTest {
    private val el = Element(id = "p", kind = ElementKind.PARTICLES, particles = mapOf("count" to 200f, "fadeIn" to 0f, "fadeOut" to 0f, "opacity" to 0.5f, "sizeEnd" to 1f))

    @Test fun everyParticleHasItsOwn() {
        assertTrue(ParticleSystem(100f).simulate(el, 0.3f).all { it.alpha == 0.5f })
        val r = ParticleSpecs.setRandom(el, "opacity", true).let { it.copy(particles = it.particles + ("opacityLo" to 0.2f) + ("opacityHi" to 0.8f)) }
        val a = ParticleSystem(100f).simulate(r, 0.3f).map { it.alpha }
        assertTrue("$a", a.all { it in 0.2f..0.8f } && a.min() < 0.27f && a.max() > 0.73f)
        // the spread's distribution: mostly in the middle = closer to the direction
        fun off(e: Element) = ParticleSystem(100f).simulate(e, 0.9f).map { kotlin.math.abs(it.x) }.average()
        val wide = el.copy(particles = el.particles + ("spread" to 180f) + ("noise" to 0f))
        assertTrue(off(wide.copy(particleDist = mapOf("spread" to ParticleSpecs.DISTRIBUTIONS.first { it.first == "Middle" }.second))) < off(wide) * 0.85)
        // every one of them, and back
        for (k in ParticleSpecs.RANDOM_FIELDS) {
            val on = ParticleSpecs.setRandom(el, k, true)
            assertTrue(k, ParticleSpecs.randomField(on, k) != null)
            assertTrue(k, ParticleSystem(100f).simulate(on, 0.3f).all { it.x.isFinite() && it.y.isFinite() && it.size.isFinite() })
            // (the loop closes)
            assertEquals(k, ParticleSystem(100f).simulate(on, 0f).map { it.x.toInt() }.sorted(), ParticleSystem(100f).simulate(on, 1f).map { it.x.toInt() }.sorted())
            assertEquals(k, el, ParticleSpecs.setRandom(on, k, false))
        }
    }

    @Test fun bySpeedAndLifetime() {
        val e = el.copy(particles = el.particles + mapOf("spread" to 0f, "noise" to 0f, "direction" to 0f, "speed" to 0.6f, "life" to 0.5f, "drag" to 0.4f, "distRLo" to 1f, "distRHi" to 1f))
        fun far(x: Element) = ParticleSystem(100f).simulate(x, 0.3f).maxOf { it.x }
        val by = ParticleSpecs.flyBy(e.copy(particles = e.particles + ("speed" to 0.2f)), 1)
        assertEquals(far(e.copy(particles = e.particles + ("speed" to 0.2f))), far(by), 0.5f)
        // a longer life then gets them farther, and drag takes from it
        assertTrue(far(by.copy(particles = by.particles + ("life" to 1f))) > far(by) * 1.7f)
        assertTrue(far(by.copy(particles = by.particles + ("drag" to 0.9f))) < far(by) * 0.75f)
        assertEquals(0.2f, ParticleSpecs.flyBy(by, 0).particle("speed"), 0.001f)
        // angular drag: they turn less
        val s = e.copy(particles = e.particles + mapOf("spin" to 1f, "spinRLo" to 1f, "spinRHi" to 1f, "angleRLo" to 0f, "angleRHi" to 0f))
        fun turn(x: Element) = ParticleSystem(100f).simulate(x, 0.3f).maxOf { it.rotation }
        assertTrue(turn(s.copy(particles = s.particles + ("spinDrag" to 0.8f))) < turn(s) * 0.4f)
    }

    @Test fun overTheLoop() {
        val path = Props.particle("p", "size")
        val dr = ValueDriver(path = path, mode = DriveMode.RANDOM, lo = 0.1f, hi = 0.3f, values = 6)
        val doc = AnimDoc(elements = listOf(el), drivers = listOf(dr))
        val v = (0 until 60).map { Props.number(Drivers.apply(doc, it / 60f), path)!! }
        assertTrue("$v", v.all { it in 0.0999f..0.3001f } && v.toSet().size > 30)
        assertEquals(v[0], dr.random(0.99999f), 0.002f)
        assertEquals(6, (0 until 60).map { dr.copy(shape = CurveShape.STEPS).random(it / 60f) }.toSet().size)
        assertTrue(v != (0 until 60).map { dr.copy(seed = 2).random(it / 60f) })
    }
}
