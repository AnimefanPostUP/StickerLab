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

/** The thermal camera's crosshair, number and scale are whole where they reach past the shape. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ThermalReadoutTest {
    private val n = 400
    private fun draw(gpu: Boolean, clip: Boolean, amount: Float = 1f): Bitmap {
        val m = VisualMod.create(ModType.THERMAL_CAMERA_PAL).let { it.copy(clip = clip, params = it.params + mapOf("amount" to amount)) }
        val e = Element(id = "a", kind = ElementKind.TEXT, text = TextSettings("I I"), transform = Transform(size = 0.7f), mods = listOf(m))
        val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        FrameRenderer(n, allowGpu = gpu).render({ null }, AnimDoc(version = 2, elements = listOf(e)), 0.1f, b, cameraView = true)
        return b
    }
    private fun px(b: Bitmap) = IntArray(n * n).also { b.getPixels(it, 0, n, 0, 0, n, n) }

    @Test fun theReadoutIsWholeOutsideTheShape() {
        assertTrue("not cut to the shape at first", !VisualMod.create(ModType.THERMAL_CAMERA_PAL).clip)
        for (gpu in listOf(false, true)) {
            val open = px(draw(gpu, false)); val cut = px(draw(gpu, true))
            val shape = cut.count { Color.alpha(it) > 0 }
            val white = open.indices.count { Color.alpha(cut[it]) == 0 && open[it] == -1 }
            val tag = open.indices.count { Color.alpha(cut[it]) == 0 && Color.alpha(open[it]) in 160..172 && Color.red(open[it]) < 3 }
            assertTrue("gpu $gpu shape $shape white $white tag $tag", shape > 500 && white > 100 && tag > 30)
            // half the strength: half as opaque there, still white
            val half = px(draw(gpu, false, 0.5f)); val i = open.indices.first { Color.alpha(cut[it]) == 0 && open[it] == -1 }
            assertEquals(128f, Color.alpha(half[i]).toFloat(), 3f); assertTrue(Color.red(half[i]) > 250)
        }
    }
}
