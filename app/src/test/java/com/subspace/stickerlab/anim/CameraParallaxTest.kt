package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The camera's parallax mode and what it takes as zero depth. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class CameraParallaxTest {
    private val n = 200

    /** A far shape filmed by a panned camera: the box of what is drawn (left, width). */
    private fun box(lens: Map<String, Float>, zeroAt: String? = null): Pair<Int, Int> {
        val cam = Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA, lens = mapOf("spread" to 0f) + lens, zeroAt = zeroAt)
        val e = Element(id = "a", kind = ElementKind.BACKGROUND, mods = listOf(Effect.create(EffectType.BACKGROUND)), transform = Transform(depth = 0f))
        val shape = Element(id = "b", kind = ElementKind.SHAPE, transform = Transform(depth = 1f))
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val doc = AnimDoc(version = 2, elements = listOf(shape), camera = cam)
        FrameRenderer(n).render({ null }, doc, 0f, out, cameraView = true)
        val xs = (0 until n).filter { x -> (0 until n).any { y -> Color.alpha(out.getPixel(x, y)) > 100 } }
        assertTrue("the shape is drawn", xs.isNotEmpty())
        return xs.first() to xs.last() - xs.first()
    }

    @Test fun parallaxKeepsTheSizeAndFollowsTheCameraLess() {
        val plain = box(emptyMap())
        val panned = box(mapOf("panX" to 0.2f))
        val depth = box(mapOf("panX" to 0.2f, "fov" to 0.8f))
        val parallax = box(mapOf("panX" to 0.2f, "fov" to 0.8f, "parallax" to 1f))
        assertTrue("depth shrinks", depth.second < plain.second - 4)
        assertEquals("parallax keeps the size", plain.second.toFloat(), parallax.second.toFloat(), 1f)
        assertTrue("moves less than the camera: $plain $parallax $panned", parallax.first < plain.first - 4 && parallax.first > panned.first + 4)
    }

    @Test fun theElementAtZeroMovesWithTheCamera() {
        val panned = box(mapOf("panX" to 0.2f))
        for (mode in listOf(0f, 1f)) {
            val zeroed = box(mapOf("panX" to 0.2f, "fov" to 0.8f, "parallax" to mode), zeroAt = "b")
            assertEquals(panned.first.toFloat(), zeroed.first.toFloat(), 1f)
            assertEquals(panned.second.toFloat(), zeroed.second.toFloat(), 1f)
        }
    }

    @Test fun invertedTheFarMovesMore() {
        val lens = mapOf("panX" to 0.05f, "fov" to 0.8f)
        val plain = box(emptyMap()); val panned = box(lens - "fov")
        val inverted = box(lens + mapOf("parallax" to 1f, "parallaxInvert" to 1f))
        assertTrue("moves more than the camera: $plain $panned $inverted", inverted.first < panned.first - 4)
        assertEquals(plain.second.toFloat(), inverted.second.toFloat(), 1f)
        // it belongs to the parallax: nothing in depth mode
        assertEquals(box(lens), box(lens + ("parallaxInvert" to 1f)))
    }
}
