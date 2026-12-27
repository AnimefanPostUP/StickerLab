package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A Depth shift that differs from pixel to pixel: the element in slices ([DepthSlices]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PixelDepthTest {
    private val n = 200

    /** The element with its depth from [nodes] and [links]; [more] = values. */
    private fun fx(nodes: List<GNode>, links: List<GLink>, more: Map<String, Float> = emptyMap(), blend: ModBlend = ModBlend.REPLACE) = VisualMod.create(ModType.NODE_FX).copy(
        graph = NodeGraph(nodes = listOf(GNode("e", "element"), GNode("o", NodeLib.OUTPUT)) + nodes, links = listOf(GLink("e", "color", "o", "color")) + links),
        params = more, colors = emptyMap(), blend = blend,
    )

    /** The depth going from left to right. */
    private fun slope(more: Map<String, Float> = emptyMap(), blend: ModBlend = ModBlend.REPLACE) =
        fx(listOf(GNode("g", "gradient")), listOf(GLink("g", "fac", "o", "depth")), more, blend)

    private fun shape(id: String, mods: List<VisualMod> = emptyList(), depth: Float = 0f, size: Float = 0.5f) =
        Element(id = id, kind = ElementKind.SHAPE, transform = Transform(depth = depth, size = size), mods = mods)

    private fun draw(els: List<Element>, lens: Map<String, Float>): IntArray {
        val cam = Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA, lens = mapOf("spread" to 0f) + lens)
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        FrameRenderer(n, allowGpu = false).render({ null }, AnimDoc(version = 2, elements = els, camera = cam), 0f, out, cameraView = true)
        return IntArray(n * n).also { out.getPixels(it, 0, n, 0, 0, n, n) }
    }

    private fun off(a: IntArray, b: IntArray, tol: Int = 12) = a.indices.count { i -> intArrayOf(0, 8, 16, 24).any { s -> kotlin.math.abs(((a[i] ushr s) and 255) - ((b[i] ushr s) and 255)) > tol } }
    private fun of(m: VisualMod) = NodeCopies.of(shape("a", listOf(m)), 0f, n.toFloat())

    private val lens = mapOf("fov" to 0.8f, "panX" to 0.12f)

    @Test fun aSlopeIsCutFarToNear() {
        val c = of(slope())!!
        assertTrue("${c.size}", c.size in 8..16)
        assertEquals(c.map { it.shift }.sortedDescending(), c.map { it.shift })
        assertTrue(c.first().shift > 0.8f && c.last().shift < 0.2f)
        assertEquals("a layer each in the cache", c.size, c.map { NodeCopies.mark(it.el.mods) }.toSet().size)
        assertTrue("${of(slope(mapOf("o.layers" to 24f)))!!.size}", of(slope(mapOf("o.layers" to 24f)))!!.size > c.size)
    }

    @Test fun aFrameFullOfSlicesCutsFewer() {
        val all = of(slope(mapOf("o.layers" to 32f)))!!.size
        assertEquals(all, DepthSlices.atMost(DepthSlices.MOST_IN_FRAME) { of(slope(mapOf("o.layers" to 32f))) }!!.size)
        val few = DepthSlices.atMost(-40) { of(slope(mapOf("o.layers" to 32f))) }!!.size
        assertTrue("$few of $all", few in 2..4 && all > 16)
        assertEquals("only there", all, of(slope(mapOf("o.layers" to 32f)))!!.size)
    }

    @Test fun aRepeatNodesDepthsAreNotTakenForPixels() {
        val rep = listOf(GNode("p", "repeat"))
        val c = of(fx(rep, listOf(GLink("p", "index", "o", "depth")), mapOf("p.count" to 5f)))!!
        assertEquals(listOf(4f, 3f, 2f, 1f, 0f), c.map { it.shift })
        assertTrue(c.all { cp -> cp.el.mods.none { m -> DepthSlices.TO in m.params } })
        // through a calculation too
        val math = rep + GNode("x", "math")
        val plan = NodePlans.of(fx(math, listOf(GLink("p", "index", "x", "a"), GLink("x", "value", "o", "depth"))).graph!!, fx(math, emptyList()))
        assertTrue(plan.depth >= 0); assertNull(plan.sliced)
        // both: each pass in slices of its own
        val both = of(fx(rep + GNode("g", "gradient"), listOf(GLink("g", "fac", "o", "depth")), mapOf("p.count" to 3f)))!!
        assertEquals(setOf(0, 1, 2), both.map { NodeCopies.pass(it.el.mods) }.toSet())
        assertTrue(both.size > 6 && both.all { cp -> cp.el.mods.any { m -> DepthSlices.TO in m.params } })
    }

    @Test fun nothingIsMissingOrMovedWhileTheCameraHasNoDepth() {
        val plain = draw(listOf(shape("a")), mapOf("panX" to 0.25f))
        assertEquals(0, off(plain, draw(listOf(shape("a", listOf(slope()))), mapOf("panX" to 0.25f))))
    }

    @Test fun theSlicesPutTogetherAreTheElement() {
        // drawn without the camera, one on the other
        for (fill in listOf(0f, 1f)) {
            val el = shape("a", listOf(slope(mapOf("o.fill" to fill))))
            val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            for (c in NodeCopies.of(el, 0f, n.toFloat())!!) FrameRenderer(n, allowGpu = false).let { r ->
                val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
                r.render({ null }, AnimDoc(version = 2, elements = listOf(c.el)), 0f, b)
                android.graphics.Canvas(out).drawBitmap(b, 0f, 0f, null)
            }
            val px = IntArray(n * n).also { out.getPixels(it, 0, n, 0, 0, n, n) }
            assertTrue("fill $fill: ${off(px, draw(listOf(shape("a")), emptyMap()), 3)}", off(px, draw(listOf(shape("a")), emptyMap()), 3) < 10)
        }
    }

    @Test fun theCameraSeesASlopeAsASlope() {
        val flat = draw(listOf(shape("a")), lens)
        val rel = draw(listOf(shape("a", listOf(slope()))), lens)
        System.getenv("SHEET_DIR")?.let { d ->
            val star = Element(id = "s", kind = ElementKind.SHAPE, shape = mapOf("shape" to com.subspace.stickerlab.data.ShapeSpecs.STAR.toFloat()), transform = Transform(size = 0.6f))
            fun rad(vararg p: Pair<String, Float>) = star.copy(mods = listOf(slope(mapOf("g.type" to 0f) + p)))
            val all = listOf(flat, rel, draw(listOf(star), lens), draw(listOf(rad("o.fill" to 1f)), lens), draw(listOf(rad("o.fill" to 0f)), lens), draw(listOf(rad("o.layers" to 32f)), lens))
            val b = Bitmap.createBitmap(n * all.size, n, Bitmap.Config.ARGB_8888); b.eraseColor(Color.WHITE)
            all.forEachIndexed { i, p -> android.graphics.Canvas(b).drawBitmap(p, 0, n, i * n, 0, n, n, true, null) }
            java.io.File(d, "slices.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        fun span(p: IntArray): IntRange { val x = p.indices.filter { Color.alpha(p[it]) > 100 }.map { it % n }; return x.min()..x.max() }
        assertTrue(off(flat, rel) > n)
        // no gaps: every row (away from the stepped edges) is one run
        for (y in 75..125) {
            val xs = (0 until n).filter { Color.alpha(rel[y * n + it]) > 200 }
            assertTrue("row $y", xs.last() - xs.first() + 1 - xs.size <= 2)
        }
        // as the element is at the depths of its two sides
        val near = span(flat); val far = span(draw(listOf(shape("a", depth = 1f)), lens)); val r = span(rel)
        assertTrue("$near $far $r", kotlin.math.abs(r.first - near.first) <= 5 && r.last <= maxOf(near.last, far.last) + 2 && r.last >= minOf(near.last, far.last) - 2)
    }

    @Test fun layersGoBetweenOtherElementsWhenAsked() {
        val red = Element(id = "r", kind = ElementKind.SHAPE, transform = Transform(depth = 0.5f, size = 0.9f), shapeColors = mapOf("fill" to Color.RED))
        fun reds(among: Float) = draw(listOf(red, shape("a", listOf(slope(mapOf("o.among" to among))))), mapOf("fov" to 0.5f)).count { Color.red(it) > 200 && Color.green(it) < 60 && Color.blue(it) < 60 }
        val whole = reds(0f); val cut = reds(1f)
        assertTrue("$whole $cut", cut > whole + 500)
        val all = draw(listOf(red), mapOf("fov" to 0.5f)).count { Color.red(it) > 200 && Color.green(it) < 60 }
        assertTrue("its near half stays in front ($cut of $all)", cut < all - 500)
    }

    @Test fun thePlanKeepsItsOneValueAndItsPicture() {
        val m = fx(emptyList(), emptyList(), mapOf("o.depth" to 0.5f))
        val p = NodePlans.of(m.graph!!, m)
        assertNull(p.sliced); assertTrue(p.depth >= 0 && p.outImg >= 0)
        assertEquals(0.5f, nodeDepthShift(AnimDoc(version = 2, elements = listOf(shape("a", listOf(m)))), shape("a", listOf(m)), 0f, 200f), 0f)
        assertNotNull(NodePlans.of(slope().graph!!, slope()).sliced)
        assertTrue(NodePlans.of(slope().graph!!, slope()).outImg >= 0)
    }

    @Test fun theCutsAreAtRoundPlaces() {
        assertEquals(listOf(0f, 0.25f, 0.5f, 0.75f, 1f), DepthSlices.cuts(0f, 1f, 4).toList())
        assertEquals(DepthSlices.cuts(0f, 1f, 12).toList(), DepthSlices.cuts(0.001f, 0.998f, 12).toList())
        for (r in listOf(-2f to 2f, 0.3f to 0.34f, -0.7f to 1.1f)) DepthSlices.cuts(r.first, r.second, 12).let {
            assertTrue("$r ${it.toList()}", it.size in 6..13 && it.first() <= r.first + 1e-3f && it.last() >= r.second - 1e-3f)
        }
    }
}
