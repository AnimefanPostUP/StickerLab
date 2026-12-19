package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Transform
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Batched particles (one draw call per system) look like particles drawn one by one: the same
 * coverage and nearly the same pixels, for hard and soft dots, shapes, stretched and confetti.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ParticleBatchTest {
    @After fun on() { ParticleDrawer.batching = true }

    private fun doc(vararg p: Pair<String, Float>) = AnimDoc(
        version = com.subspace.stickerlab.data.Migration.VERSION,
        elements = listOf(
            Element(id = "p", kind = ElementKind.PARTICLES, transform = Transform(x = 0.5f, y = 0.5f), particles = mapOf("count" to 60f, "size" to 0.05f) + p),
        ),
    )

    private fun render(d: AnimDoc, batched: Boolean): Bitmap {
        ParticleDrawer.batching = batched
        return FrameRenderer(128, allowGpu = false).render(StickerSource { null }, d, 7, 30, false)
    }

    @Test
    fun batchedLooksLikeOneByOne() {
        val cases = mapOf(
            "dots" to doc("shape" to 0f, "softness" to 0f),
            "soft dots" to doc("shape" to 0f, "softness" to 0.6f),
            "squares" to doc("shape" to 1f),
            "stars" to doc("shape" to 2f),
            "bars" to doc("shape" to 5f),
            "confetti" to doc("shape" to 9f),
            "stretched" to doc("shape" to 0f, "stretch" to 1f, "alignToMotion" to 1f),
        )
        for ((name, d) in cases) {
            val a = render(d, batched = false)
            val b = render(d, batched = true)
            var covA = 0L; var covB = 0L; var diff = 0L
            for (y in 0 until a.height) for (x in 0 until a.width) {
                val pa = a.getPixel(x, y); val pb = b.getPixel(x, y)
                covA += pa ushr 24; covB += pb ushr 24
                for (sh in intArrayOf(0, 8, 16, 24)) diff += kotlin.math.abs(((pa shr sh) and 0xFF) - ((pb shr sh) and 0xFF))
            }
            assertTrue("$name: drawn at all", covA > 0)
            val cov = covB.toDouble() / covA
            assertTrue("$name: coverage batched / one by one = $cov", cov in 0.85..1.15)
            // mean difference per channel and pixel, of 255
            val mean = diff.toDouble() / (a.width * a.height * 4)
            assertTrue("$name: mean difference $mean", mean < 4.0)
        }
    }
}
