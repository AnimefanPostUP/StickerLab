package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import com.subspace.stickerlab.data.Anchor
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.AnchorRef
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.MoreMotionSpecs
import com.subspace.stickerlab.data.MotionCategories
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** The motions in depth ([DepthMotions]): elements' and the camera's. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class DepthMotionsTest {
    private val n = 120
    private val none = StickerSource { null }

    private fun mo(name: String, change: (Fx) -> Fx = { it }) = MotionSettings().added(name).let { it.withFx(name, change(it.fx(name))) }
    private fun shape(id: String, motion: MotionSettings = MotionSettings(), x: Float = 0.5f, parent: String? = null, depth: Float = 0f, color: Int = Color.RED) =
        Element(id = id, kind = ElementKind.SHAPE, motion = motion, parentId = parent, shapeColors = mapOf("fill" to color), transform = Transform(x = x, y = 0.5f, depth = depth))
    private fun camera(motion: MotionSettings = MotionSettings(), spread: Float = 0f) =
        Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA, motion = motion, lens = mapOf("fov" to 0.5f, "spread" to spread))
    private fun ev(t: Float, cam: Element, vararg e: Element, anchors: List<Anchor> = emptyList()) =
        SceneEval(AnimDoc(version = 2, elements = e.toList(), camera = cam, anchors = anchors), t, n, none)

    private fun Matrix?.values() = FloatArray(9).also { (this ?: Matrix()).getValues(it) }
    private fun near(a: FloatArray, b: FloatArray, tol: Float) = a.indices.all { abs(a[it] - b[it]) <= tol * (if (it == 2 || it == 5) n else 1) }

    @Test fun theyMoveInDepthAndLoopWithoutASeam() {
        for (name in MoreMotionSpecs.DEPTH_NAMES) {
            fun st(t: Float) = ev(t, camera(), shape("a", mo(name)))
            fun seen(t: Float) = st(t).let { it.filmedView("a").values() to it.state("a")!!.fade }
            val (v0, f0) = seen(0f)
            assertTrue("$name does not move", (1..20).any { !near(seen(it / 21f).first, v0, 0.01f) })
            val (v1, f1) = seen(0.9999f)
            assertEquals("$name: fade at the seam", f0, f1, 0.02f)
            // unseen at the seam = it may jump there
            if (f0 > 0.02f) assertTrue("$name: seam", near(v0, v1, 0.02f))
        }
        for (name in MoreMotionSpecs.SCENE_NAMES + MoreMotionSpecs.CAMERA_DEPTH) {
            fun seen(t: Float) = ev(t, camera(mo(name), 0.5f), shape("a"), shape("b"), shape("c")).let { e -> listOf("a", "b", "c").map { e.filmedView(it).values() } }
            val v0 = seen(0f)
            assertTrue("$name does not move the scene", (1..20).any { i -> seen(i / 21f).zip(v0).any { (a, b) -> !near(a, b, 0.01f) } })
            assertTrue("$name: seam", seen(0.9999f).zip(v0).all { (a, b) -> near(a, b, 0.02f) })
        }
    }

    @Test fun nothingChangesWithoutAFieldOfView() {
        val cam = Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA)
        assertNull(ev(0.25f, cam, shape("a", mo("depthFloat"))).filmedView("a"))
    }

    @Test fun childrenComeAlong() {
        val e = ev(0.25f, camera(), shape("p", mo("depthFloat")), shape("k", parent = "p"), shape("other"))
        assertTrue(abs(e.state("p")!!.depth) > 0.1f)
        assertEquals(e.state("p")!!.depth, e.state("k")!!.depth, 1e-4f)
        assertEquals(0f, e.state("other")!!.depth, 0f)
    }

    /** One circling the other passes behind and in front of it, whichever is on top in Layers; it never leaves the background. */
    @Test fun anOrbitPassesBehindAndInFront() {
        val anchor = Anchor(id = "an", name = "a", elementId = "sun", x = 0f, y = 0f, colorArgb = 0)
        val orbit = mo("depthOrbit") { it.copy(anchor = AnchorRef(AnchorMode.NAMED, "an")) }
        for (els in listOf(
            listOf(shape("sun"), shape("moon", orbit)), listOf(shape("moon", orbit), shape("sun")),
            listOf(shape("sun"), shape("moon", orbit, parent = "sun")),
        )) {
            val all = (listOf(Element(id = "bg", kind = ElementKind.BACKGROUND)) + els).toTypedArray()
            fun order(t: Float) = ev(t, camera(), *all, anchors = listOf(anchor)).layered().map { it.id }
            assertEquals(listOf("bg", "sun", "moon"), order(0f))
            assertEquals(listOf("bg", "moon", "sun"), order(0.5f))
            fun size(t: Float) = ev(t, camera(), *all, anchors = listOf(anchor)).let { MatrixMath.scale(it.filmedView("moon") ?: Matrix()) }
            assertTrue("nearer = bigger", size(0f) > 1.1f && size(0.5f) < 0.9f)
        }
        // both circling each other: no endless loop
        val a2 = Anchor(id = "an2", name = "b", elementId = "moon", x = 0f, y = 0f, colorArgb = 0)
        val back = mo("depthOrbit") { it.copy(anchor = AnchorRef(AnchorMode.NAMED, "an2")) }
        assertEquals(2, ev(0.3f, camera(), shape("sun", back), shape("moon", orbit), anchors = listOf(anchor, a2)).layered().size)
    }

    @Test fun anOrbitsContentGoesWithItAndOthersKeepTheirOrder() {
        val e = ev(0.5f, camera(), shape("a"), shape("b", depth = -0.1f), shape("m", mo("depthOrbit")), shape("k", parent = "m"), shape("c"))
        assertEquals(listOf("m", "k", "a", "b", "c"), e.layered().map { it.id })
        val still = ev(0.5f, camera(), shape("a", mo("depthFloat")), shape("b"))
        assertSame(still.doc.drawOrder(), still.layered())
    }

    @Test fun whatIsDrawnFollows() {
        val anchor = Anchor(id = "an", name = "a", elementId = "sun", x = 0f, y = 0f, colorArgb = 0)
        val orbit = mo("depthOrbit") { it.copy(amount = 0f, anchor = AnchorRef(AnchorMode.NAMED, "an")) }
        fun middle(t: Float, vararg e: Element): Int {
            val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            FrameRenderer(n).render(none, AnimDoc(version = 2, elements = e.toList(), camera = camera(), anchors = listOf(anchor)), t, out, cameraView = true)
            return out.getPixel(n / 2, n / 2)
        }
        val alone = middle(0f, shape("sun")); val moon = middle(0f, shape("moon", mo("depthFloat"), color = Color.BLUE))
        assertTrue(alone != moon)
        val both = arrayOf(shape("sun"), shape("moon", orbit, color = Color.BLUE))
        assertEquals(moon, middle(0f, *both)); assertEquals(alone, middle(0.5f, *both))
        // a flight is not there at the seam
        assertEquals(0, Color.alpha(middle(0f, shape("sun", mo("depthFly")))))
        assertEquals(255, Color.alpha(middle(0.5f, shape("sun", mo("depthFly")))))
    }

    @Test fun theFieldOfViewIsSwitchedOnOnce() {
        val doc = AnimDoc(version = 2, elements = listOf(shape("a", depth = 0f), shape("b")))
        assertSame(doc, DepthMotions.shownBy(doc, "bounce"))
        val on = DepthMotions.shownBy(doc, "depthFloat")
        assertTrue(on.camera.visible && on.camera.lensValue("fov") > 0f)
        // the layers look as before
        for (id in listOf("a", "b")) assertNull(SceneEval(on, 0f, n, none).filmedView(id))
        assertSame(on, DepthMotions.shownBy(on, "parallaxSway"))
    }

    @Test fun shownAsSizeWhereNoCameraIs() {
        fun size(t: Float) = Matrix().also { Motion.compute(mo("depthTunnel"), t, 400f, 50f, 50f, LocalPivots(400f), it, flat = true) }.let { MatrixMath.scale(it) }
        assertTrue(size(0.3f) < size(0.7f))
    }

    @Test fun theLoopPeriodKnowsThem() {
        fun period(m: MotionSettings, cam: Element) = LoopPeriod.of(AnimDoc(version = com.subspace.stickerlab.data.Migration.VERSION, output = OutputSettings(frames = 24), elements = listOf(shape("a", m), shape("b")), camera = cam), n, none).scene
        assertEquals(1, period(MotionSettings(), camera()))
        assertEquals(24, period(mo("depthFloat") { it.copy(extra = 0f) }, camera()))
        assertEquals(12, period(mo("depthFloat") { it.copy(extra = 0f, speed = 2) }, camera()))
        assertEquals(24, period(MotionSettings(), camera(mo("layerWave"))))
    }

    @Test fun theMenusOfferWhatWorks() {
        val names = MotionCategories.standardNames
        assertTrue(names.containsAll(MoreMotionSpecs.DEPTH_NAMES + MoreMotionSpecs.SCENE_NAMES))
        assertFalse("layerWave" in MoreMotionSpecs.useless(camera = true))
        assertTrue("depthOrbit" in MoreMotionSpecs.useless(camera = true) && "layerWave" in MoreMotionSpecs.useless(camera = false))
        for (name in MoreMotionSpecs.DEPTH_NAMES + MoreMotionSpecs.SCENE_NAMES) {
            val doc = DepthMotions.preview(name, shape("a", mo(name)), shape("a"))!!
            fun pic(t: Float) = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).also { FrameRenderer(n).render(none, doc, t, it) }
            assertFalse("$name's preview stands still", pic(0.3f).sameAs(pic(0.6f)))
        }
        assertNotNull(names)
    }
}
