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

    private fun frame(t: ModType, zoomed: Boolean = true, repeat: Boolean = false): IntArray {
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val e = Element(id = "p", kind = ElementKind.BACKGROUND, mods = listOf(VisualMod.create(t).copy(screen = false, repeat = repeat)), transform = Transform(depth = if (zoomed) 0.35f else 0f))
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

    @Test fun thingsRepeatOnlyWhenAsked() {
        // the old frame, as the camera shows it from further off
        val k = com.subspace.stickerlab.data.LensSpecs.depthScale(0.8f, 0.85f, 0f)
        val lo = (n / 2f - n * k / 2).toInt() - 12; val hi = (n / 2f + n * k / 2).toInt() + 12
        fun outside(px: IntArray) = (0 until n * n).count { (it % n !in lo..hi || it / n !in lo..hi) && px[it] ushr 24 > 40 }
        for (t in listOf(ModType.BALLOONS, ModType.STARFIELD, ModType.LOWPOLY_ROCKS)) {
            assertTrue("$t repeats by itself", outside(frame(t)) < outside(frame(t, repeat = true)) / 2)
        }
        // the sea and the sky of the ships go on without more ships
        assertTrue(frame(ModType.SHIPS_SAILING).all { it ushr 24 == 255 })
        // weather covers everything either way
        assertTrue(outside(frame(ModType.RAIN)) > 0)
    }

    @Test fun wholeViewOverlaysAreNotTiled() {
        // the wallpaper fills what the camera sees
        assertTrue(frame(ModType.WORD_WALLPAPER).all { it ushr 24 == 255 })
        // one blob: nothing of copies in the corners
        val blob = frame(ModType.BLOB_BACKDROP)
        assertTrue(listOf(0, n - 1, n * (n - 1), n * n - 1).all { blob[it] ushr 24 == 0 })
        // one set of focus lines: none cross the free middle
        val lines = frame(ModType.SPEED_LINES)
        assertTrue((n * 9 / 20 until n * 11 / 20).all { y -> (n * 9 / 20 until n * 11 / 20).all { lines[y * n + it] ushr 24 == 0 } })
        assertTrue(lines.any { it ushr 24 > 40 })
    }

    @Test fun slantedRainKeepsItsCopies() {
        val d = VisualMod.create(ModType.RAIN).spec.direction!!
        val m = VisualMod.create(ModType.RAIN).let { it.copy(screen = false, params = it.params + (d.key to d.free.toFloat()) + ("rot" to 30f)) }
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val e = Element(id = "p", kind = ElementKind.BACKGROUND, mods = listOf(m), transform = Transform(depth = 0.35f))
        FrameRenderer(n).render({ null }, AnimDoc(version = 2, elements = listOf(e), camera = cam), 0.3f, out, cameraView = true)
        // drops in every quarter of the picture, not only around the last copy drawn
        for (qx in 0..1) for (qy in 0..1) {
            val wet = (0 until n / 2).sumOf { y -> (0 until n / 2).count { x -> out.getPixel(qx * n / 2 + x, qy * n / 2 + y) ushr 24 > 20 } }
            assertTrue("quarter $qx,$qy has $wet pixels of rain", wet > 20)
        }
    }
}
