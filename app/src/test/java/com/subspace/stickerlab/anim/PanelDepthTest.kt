package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.BackdropSettings
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.Pattern
import com.subspace.stickerlab.data.SceneDepth
import com.subspace.stickerlab.data.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Panels (ElementKind.BACKGROUND) take their own depth: far ones are filmed smaller, and still fill the frame. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PanelDepthTest {
    private val size = 96
    private val cam = Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA, lens = mapOf("fov" to 0.8f, "spread" to 0.5f))

    private fun panel(depth: Float) = Migration.withPattern(
        Element(id = "p", name = "Panel", kind = ElementKind.BACKGROUND, transform = Transform(depth = depth)),
        BackdropSettings(on = true, pattern = Pattern.STRIPES, colorA = 0xFF2255CC.toInt(), colorB = 0xFFFFCC33.toInt(), speed = 0),
    )

    private fun frame(depth: Float): IntArray {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        FrameRenderer(size).render({ null }, AnimDoc(version = 2, elements = listOf(panel(depth)), camera = cam), 0f, out)
        return IntArray(size * size).also { out.getPixels(it, 0, size, 0, 0, size, size) }
    }

    /** Every depth the slider allows (−2…2) fills the frame, a Background effect or an old pattern of its own. */
    @Test fun everyDepthFillsTheFrame() {
        for (d in floatArrayOf(-2f, -1f, 0f, 0.5f, 1f, 1.5f, 2f)) {
            assertEquals("effect panel at depth $d", 0, frame(d).count { it ushr 24 != 255 })
            val e = Element(id = "p", kind = ElementKind.BACKGROUND, transform = Transform(depth = d), pattern = BackdropSettings(on = true, pattern = Pattern.STRIPES, speed = 0))
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            FrameRenderer(size).render({ null }, AnimDoc(version = 2, elements = listOf(e), camera = cam), 0f, out, cameraView = true)
            val px = IntArray(size * size).also { out.getPixels(it, 0, size, 0, 0, size, size) }
            assertEquals("pattern panel at depth $d", 0, px.count { it ushr 24 != 255 })
        }
    }

    @Test fun panelLabelIsPanel() = assertEquals("Panel", ElementKind.BACKGROUND.label)

    @Test fun ownDepthCounts() {
        val doc = AnimDoc(elements = listOf(panel(1.2f)), camera = cam)
        // at the back (+spread) plus its own depth
        assertEquals(0.5f + 1.2f, SceneDepth.all(doc).getValue("p"), 1e-4f)
    }

    @Test fun farPanelIsFilmedSmallerAndStillFillsTheFrame() {
        val near = frame(0f); val far = frame(2f)
        var changed = 0
        for (i in near.indices) if (near[i] != far[i]) changed++
        assertTrue("depth changed nothing", changed > near.size / 20)
        for ((name, px) in listOf("near" to near, "far" to far)) {
            val holes = px.count { it ushr 24 != 255 }
            assertEquals("$name panel leaves gaps", 0, holes)
        }
    }
}
