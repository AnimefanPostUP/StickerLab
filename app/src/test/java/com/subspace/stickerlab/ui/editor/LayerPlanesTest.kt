package com.subspace.stickerlab.ui.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.SceneDepth
import com.subspace.stickerlab.data.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Layers › Depth: the layers as planes seen from the side ([PlaneStage], [PlanesView]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LayerPlanesTest {
    private val sizes = listOf(1080f to 520f, 540f to 1000f, 1400f to 300f, 300f to 300f)

    @Test fun everythingFitsAndPointsGoThereAndBack() {
        for ((w, h) in sizes) for (angle in listOf(12f, 25f, 45f, 70f)) for (range in listOf(1f, 3.5f)) {
            val s = PlaneStage(w, h, range, angle, 40f)
            val at = "$w x $h, $angle°, $range"
            for (d in listOf(-range, 0f, range)) {
                val c = s.corners(d)
                for (i in 0 until 8 step 2) assertTrue("$at: ${c.toList()}", c[i] in 39f..w - 39f && c[i + 1] in 39f..h - 39f)
                // seen from the front, not mirrored
                assertTrue(at, c[2] > c[0])
                val q = s.on(s.at(0.2f, 0.7f, d), d)
                assertEquals(at, 0.2f, q.x, 0.01f); assertEquals(at, 0.7f, q.y, 0.01f)
                assertEquals(at, d, s.depthAt(s.at(0.5f, 0f, d).x), 0.01f)
            }
            // near on the left
            assertTrue(at, s.at(0.5f, 0f, -range).x < s.at(0.5f, 0f, range).x)
        }
    }

    private fun pic(color: Int, full: Boolean = false) = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).also { b ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        Canvas(b).run { if (full) drawPaint(p) else { drawCircle(32f, 36f, 18f, p); p.color = Color.BLACK; drawCircle(26f, 32f, 2.5f, p); drawCircle(38f, 32f, 2.5f, p) } }
    }

    private val doc = AnimDoc(
        version = 2,
        elements = listOf(
            Element(id = "sky", kind = ElementKind.BACKGROUND), Element(id = "a", kind = ElementKind.SHAPE), Element(id = "b", kind = ElementKind.SHAPE),
            Element(id = "c", kind = ElementKind.SHAPE, transform = Transform(depth = -0.2f)),
        ),
        camera = Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA, lens = mapOf("fov" to 0.5f, "spread" to 0.7f)),
    )
    private val pics = mapOf("sky" to pic(Color.rgb(90, 160, 230), true), "a" to pic(Color.rgb(80, 180, 90)), "b" to pic(Color.rgb(240, 180, 40)), "c" to pic(Color.rgb(230, 80, 70)))

    @Test fun aLayerIsPickedByItsPictureOrItsFoot() {
        val planes = layerPlanes(doc, pics)
        assertEquals("far first", "c", planes.last().id)
        val s = PlaneStage(1080f, 520f, depthRange(doc), 25f, 60f)
        fun hit(o: Offset, sel: String? = null, zero: Float? = null) = PlanesView.hit(s, planes, o, sel, zero, 2f)
        for ((p, f) in planes.zip(PlanesView.feet(s, planes, 2f))) assertEquals(p.id, hit(f))
        val c = planes.last()
        assertEquals("c", hit(s.at(0.5f, 0.56f, c.depth)))
        // an empty corner of it: only while it is selected
        assertNull(hit(s.at(0.05f, 0.05f, c.depth)))
        assertEquals("c", hit(s.at(0.05f, 0.05f, c.depth), "c"))
        assertEquals(PlanesView.ZERO, hit(PlanesView.grip(s, 0f, 2f), null, 0f))
        // to look at
        for ((i, z) in sizes.withIndex()) {
            val b = Bitmap.createBitmap(z.first.toInt(), z.second.toInt(), Bitmap.Config.ARGB_8888)
            val cv = Canvas(b); cv.drawColor(0xFF17171B.toInt())
            PlanesView.draw(cv, PlaneStage(z.first, z.second, depthRange(doc), 25f, 26f * 2.5f), planes, "b", 0f, true, { "size 90 %" }, 2.5f)
            File("build/render-check").mkdirs()
            File("build/render-check/planes$i.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun draggingSetsTheDepthWithinItsRange() {
        val before = SceneDepth.all(doc).getValue("c")
        assertEquals(before + 0.4f, SceneDepth.all(movedInDepth(doc, "c", 0.4f)).getValue("c"), 1e-4f)
        assertEquals(2f, movedInDepth(doc, "c", 50f).element("c")!!.transform.depth, 1e-4f)
        assertEquals(0.3f, SceneDepth.zero(movedInDepth(doc, null, 0.3f)), 1e-4f)
    }
}
