package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** Scenes in the scene, seen by a camera that looks further than the frame ([SceneReach]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SceneReachTest {
    private val n = 200
    private val cam = Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA, lens = mapOf("fov" to 0.8f, "spread" to 0.5f))

    private fun frame(t: ModType, zoomed: Boolean = true): IntArray {
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val e = Element(id = "p", kind = ElementKind.BACKGROUND, mods = listOf(VisualMod.create(t).copy(screen = false)), transform = Transform(depth = if (zoomed) 0.35f else 0f))
        val camera = if (zoomed) cam else Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA)
        FrameRenderer(n).render({ null }, AnimDoc(version = 2, elements = listOf(e), camera = camera), 0.3f, out, cameraView = true)
        // to look at
        File("build/scene-reach").apply { mkdirs() }.let { d -> File(d, "${t.name}${if (zoomed) "" else "-near"}.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        return IntArray(n * n).also { out.getPixels(it, 0, n, 0, 0, n, n) }
    }

    private fun apart(a: Int, b: Int) = maxOf(abs((a shr 16 and 255) - (b shr 16 and 255)), abs((a shr 8 and 255) - (b shr 8 and 255)), abs((a and 255) - (b and 255)))

    @Test fun everyListedSceneFillsWhatTheCameraSees() {
        for (t in ModType.entries) {
            if (SceneReach.of(t) == null || t == ModType.FIRE_WALL) continue // (a see-through overlay: nothing above its flames)
            val zoomed = frame(t)
            // (some are partly see-through by themselves: the harbor's water)
            if (frame(t, zoomed = false).any { it ushr 24 != 255 }) continue
            val holes = zoomed.count { it ushr 24 != 255 }
            assertTrue("$t leaves $holes pixels empty", holes < n * n / 100)
        }
    }

    @Test fun aSkylineGoesOnSidewaysAndItsSkyUpwards() {
        val px = frame(ModType.CITY_SKYLINE)
        // one sky colour across the top, not rows of copies
        assertTrue((0 until n).all { apart(px[n + it], px[n + n / 2]) <= 3 })
        assertTrue((0 until n / 4).all { apart(px[it * n + n / 2], px[n + n / 2]) <= 3 })
    }
}
