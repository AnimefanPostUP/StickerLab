package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Several different particles in one system, each with its share ([ParticleStack.kinds]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ParticleKindsTest {
    /** 40 squares standing all over the frame, red. */
    private val one = Element(
        id = "p", kind = ElementKind.PARTICLES, transform = Transform(x = 0.5f, y = 0.5f),
        particles = mapOf(
            "count" to 40f, "life" to 1f, "size" to 0.03f, "sizeRLo" to 1f, "sizeRHi" to 1f, "sizeStart" to 1f, "sizeEnd" to 1f, "speed" to 0f, "noise" to 0f, "fadeIn" to 0f, "fadeOut" to 0f,
            "emitter" to 5f, "shape" to 1f, "colorMode" to 0f, "gravity" to 0f,
        ),
        particleColors = mapOf("a" to Color.RED, ParticleStack.colorKey("b") to Color.BLUE),
    )
    private val two = ParticleStack.addKind(one, ParticleLayer(id = "b", shape = 1, ownColor = true, kind = "k"))

    private fun colors(el: Element, frame: Int = 7): Pair<Int, Int> {
        val b: Bitmap = FrameRenderer(256, allowGpu = false).render(StickerSource { null }, AnimDoc(version = Migration.VERSION, elements = listOf(el)), frame, 30, false)
        val px = IntArray(256 * 256).also { b.getPixels(it, 0, 256, 0, 0, 256, 256) }
        return px.count { Color.red(it) > 200 && Color.alpha(it) > 200 } to px.count { Color.blue(it) > 200 && Color.alpha(it) > 200 }
    }

    @Test fun theSharesAreKept() {
        assertEquals(listOf("", "k"), ParticleStack.kinds(two)); assertEquals(listOf(0.5f, 0.5f), ParticleStack.shares(two))
        val third = ParticleStack.setShare(two, "k", 25f)
        assertEquals(0.2f, ParticleStack.shares(third)[1], 1e-5f)
        for ((share, want) in listOf(100f to 20, 25f to 8, 0f to 0)) {
            val n = ParticleStack.counts(ParticleStack.setShare(two, "k", share))
            assertEquals(40, n.sum()); assertTrue("$share: ${n.toList()}", kotlin.math.abs(n[1] - want) <= 1)
        }
        assertEquals(0, ParticleStack.counts(ParticleStack.setShare(two, "", 0f))[0])
        assertEquals(listOf(0.5f, 0.5f), ParticleStack.shares(ParticleStack.setShare(ParticleStack.setShare(two, "", 0f), "k", 0f)))
    }

    @Test fun bothAreDrawn() {
        val (r0, b0) = colors(one); assertTrue(r0 > 500 && b0 == 0)
        val (r, b) = colors(two); assertTrue("$r $b", b > r0 * 0.25f && r > r0 * 0.25f)
        val (r2, b2) = colors(ParticleStack.setShare(two, "", 0f)); assertTrue("$r2 $b2", r2 == 0 && b2 > r0 * 0.8f)
    }

    @Test fun eachIsPutTogetherOnItsOwn() {
        val more = ParticleStack.add(two, ParticleLayer(id = "c", shape = 0, kind = "k"))
        assertEquals(listOf(""), ParticleStack.ofKind(more, "").map { it.id }); assertEquals(listOf("b", "c"), ParticleStack.ofKind(more, "k").map { it.id })
        assertEquals(listOf("c", "b"), ParticleStack.ofKind(ParticleStack.move(more, 0, 1, "k"), "k").map { it.id })
        // its last shape stays, and so does the last shape of the first one
        val less = ParticleStack.remove(more, "c")
        assertEquals(less, ParticleStack.remove(less, "b")); assertEquals(less, ParticleStack.remove(less, ""))
    }

    @Test fun oneCanBeCopiedAndTakenOut() {
        var i = 0
        val three = ParticleStack.copyKind(two, "", "z") { "n${i++}" }
        assertEquals(3, ParticleStack.kinds(three).size); assertEquals(1, ParticleStack.ofKind(three, "z").single().shape)
        assertEquals(one, ParticleStack.removeKind(two, "k").let { it.copy(particleColors = one.particleColors) })
        // the first taken out: the other one takes its place, with its color and share
        val left = ParticleStack.removeKind(ParticleStack.setShare(two, "k", 40f), "")
        assertEquals(listOf(""), ParticleStack.kinds(left)); assertEquals(40f, ParticleStack.share(left, ""), 0f)
        val (r, b) = colors(left); assertTrue("$r $b", r == 0 && b > 500)
        assertEquals(left, ParticleStack.removeKind(left, ""))
    }

    @Test fun theNoiseIsShown() {
        fun tracks(el: Element) = AnimDoc(version = Migration.VERSION, elements = listOf(el)).let { d -> FrameRenderer.eval(d, 0.3f, 256, StickerSource { null }) }.let { ev -> NoiseView.of(ev, "p", { ev }) }
        assertTrue(tracks(one).isEmpty())
        val noisy = one.copy(particles = one.particles + ("noise" to 0.5f) + ("speed" to 0.5f))
        val l = tracks(noisy); assertTrue("${l.size}", l.size in 10..24)
        fun far(a: List<android.graphics.PointF>, b: List<android.graphics.PointF>) = a.zip(b).maxOf { (p, q) -> kotlin.math.hypot(p.x - q.x, p.y - q.y) }
        for (n in l) { assertTrue(far(n.calm, n.real) > 2f); assertEquals(0f, far(n.calm.take(1), n.real.take(1)), 1e-3f) }
        // the noisy place now is where the particle is drawn
        val drawn = ParticleSystem(256f).simulate(noisy, 0.3f).map { it.x + 128f to it.y + 128f }
        for (n in l) assertTrue(drawn.any { (x, y) -> kotlin.math.hypot(x - n.realNow.x, y - n.realNow.y) < 0.5f })
    }
}
