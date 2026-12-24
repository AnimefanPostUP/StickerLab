package com.subspace.stickerlab.art

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.CornerPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.subspace.stickerlab.anim.ShapePictures
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ShapeSpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/** The primitives and outline tools of the Shape Builder, on real Skia. Contact sheet: build/render-check/art-shapes.png. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ArtGeometryTest {
    private val size = 300

    /** [path] filled, with the box of ±[half] on the whole picture. */
    private fun raster(path: Path, half: Float, corner: Float = 0f, cx: Float = 0f, cy: Float = 0f, least: Int = 127): BooleanArray {
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.translate(size / 2f, size / 2f)
        c.scale(size / 2f / half, size / 2f / half)
        c.translate(-cx, -cy)
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; if (corner > 0f) pathEffect = CornerPathEffect(corner) })
        val px = IntArray(size * size)
        b.getPixels(px, 0, size, 0, 0, size, size)
        return BooleanArray(px.size) { (px[it] ushr 24) > least }
    }

    private fun raster(p: ArtPath, half: Float, least: Int = 127) = raster(ArtGeometry.toAndroid(p), half, least = least)

    /** Pixels that differ, as a share of those covered. */
    private fun differ(a: BooleanArray, b: BooleanArray): Float = a.indices.count { a[it] != b[it] } / max(1, a.count { it }).toFloat()

    private fun points(p: ArtPath) = p.subs.sumOf { it.points.size }

    private fun shape(kind: ArtShapeKind, w: Float = 400f, h: Float = 400f, vararg v: Pair<String, Float>) = ArtShapes.outline(ArtShape(kind, w, h, mapOf(*v)))

    private fun check(name: String, s: ArtShape) {
        val p = ArtShapes.outline(s)
        assertFalse("$name is empty", p.isEmpty)
        for (sub in p.subs) for (q in sub.points) assertTrue("$name has a broken number", listOf(q.x, q.y, q.ix, q.iy, q.ox, q.oy).all { it.isFinite() })
        val b = ArtGeometry.bounds(p)!!
        val slack = 0.02f * max(s.w, s.h) + 0.02f
        assertTrue("$name leaves its box: ${b.toList()}", b[0] >= -s.w / 2 - slack && b[2] <= s.w / 2 + slack && b[1] >= -s.h / 2 - slack && b[3] <= s.h / 2 + slack)
        if (s.w > 100 && s.h > 20) assertTrue("$name covers nothing", raster(p, max(s.w, s.h) * 0.52f, 10).any { it })
    }

    @Test
    fun everyPrimitiveStaysInItsBox() {
        for (k in ArtShapeKind.entries) {
            val specs = ArtShapes.params(k)
            for ((w, h) in listOf(400f to 400f, 700f to 90f, 60f to 500f, 0f to 0f, 0f to 300f)) {
                check("$k $w x $h", ArtShape(k, w, h))
                for (extreme in listOf(false, true)) check("$k all ${if (extreme) "max" else "min"}", ArtShape(k, w, h, specs.associate { it.key to if (extreme) it.max else it.min }))
            }
            for (p in specs) for (v in listOf(p.min, p.max, -999f, 999f, Float.NaN)) {
                check("$k ${p.key} = $v", ArtShape(k, 400f, 300f, mapOf(p.key to v)))
                // every setting together with everything else turned on, too
                check("$k ${p.key} = $v, rest max", ArtShape(k, 400f, 300f, specs.associate { it.key to it.max } + (p.key to v)))
            }
        }
    }

    @Test
    fun primitivesFillTheirBox() {
        val open = setOf(ArtShapeKind.LINE)
        for (k in ArtShapeKind.entries - open) {
            val b = ArtGeometry.bounds(shape(k, 300f, 200f))!!
            listOf(-150f, -100f, 150f, 100f).forEachIndexed { i, e -> assertEquals("$k side $i", e, b[i], 0.5f) }
        }
    }

    @Test
    fun rectangleCorners() {
        val one = ArtShape(ArtShapeKind.RECT, 400f, 400f, mapOf("corner" to 0.5f, "each" to 1f, "cornerTL" to 0f, "cornerBR" to -1f))
        assertEquals(0f, ArtShapes.value(one, "cornerTL"), 0f)
        assertEquals("not set = like the others", 0.5f, ArtShapes.value(one, "cornerTR"), 0f)
        assertEquals(0.5f, ArtShapes.value(one, "cornerBR"), 0f)
        val pts = ArtShapes.outline(one).subs[0].points
        assertEquals(7, pts.size)
        assertTrue(pts.any { it.x == -200f && it.y == -200f })
        // a fully rounded square is the circle of four points
        assertTrue(differ(raster(shape(ArtShapeKind.RECT, 400f, 400f, "corner" to 1f), 210f), raster(shape(ArtShapeKind.ELLIPSE), 210f)) < 0.003f)
        assertEquals(4, points(shape(ArtShapeKind.RECT, 400f, 400f, "corner" to 1f)))
    }

    @Test
    fun insertingAPointKeepsTheOutline() {
        for (k in listOf(ArtShapeKind.HEART, ArtShapeKind.RECT, ArtShapeKind.FLOWER)) {
            val p = shape(k)
            val was = raster(p, 220f)
            for (i in p.subs[0].points.indices) {
                val q = ArtGeometry.insertPoint(p, 0, i, 0.37f)
                assertEquals(points(p) + 1, points(q))
                assertTrue("$k piece $i", differ(was, raster(q, 220f)) < 0.001f)
                val back = ArtGeometry.removePoint(q, 0, i + 1)
                assertEquals(points(p), points(back))
                assertTrue("$k piece $i taken out again", differ(was, raster(back, 220f)) < 0.01f)
            }
        }
    }

    @Test
    fun editingPoints() {
        val p = ArtPath(listOf(ArtSub(listOf(ArtPoint(0f, 0f), ArtPoint(100f, 0f), ArtPoint(100f, 100f), ArtPoint(0f, 100f)))))
        assertEquals(110f, ArtGeometry.movePoint(p, 0, 1, 10f, 5f).subs[0].points[1].x, 0f)
        assertEquals(p, ArtGeometry.movePoint(p, 3, 9, 1f, 1f))
        // all four made smooth: a circle
        var round = p
        for (i in 0..3) round = ArtGeometry.toggleSmooth(round, 0, i)
        assertTrue(round.subs[0].points.all { it.smooth })
        val r = hypot(50f, 50f)
        for (i in 0..3) ArtGeometry.insertPoint(round, 0, i, 0.5f).subs[0].points[i + 1].let { assertEquals(r, hypot(it.x - 50f, it.y - 50f), 0.1f) }
        assertFalse(ArtGeometry.toggleSmooth(round, 0, 2).subs[0].points[2].let { it.smooth || it.hasIn || it.hasOut })
        // pulled out: both sides alike; then a single one longer: the other only turns
        var h = ArtGeometry.setHandle(p, 0, 0, true, 5f, 0f, true)
        h = ArtGeometry.setHandle(h, 0, 0, true, 0f, 30f, true)
        assertEquals(-30f, h.subs[0].points[0].iy, 0.01f)
        h = ArtGeometry.setHandle(h, 0, 0, false, 0f, -10f, false)
        assertFalse(h.subs[0].points[0].smooth)
        h = ArtGeometry.setHandle(h, 0, 0, false, -10f, 0f, true)
        assertEquals(30f, h.subs[0].points[0].ox, 0.01f)
        assertTrue(ArtGeometry.removePoint(ArtPath(listOf(ArtSub(p.subs[0].points.take(2)))), 0, 0).subs.isEmpty())
        // the closest place, on a straight side and on a curve
        val hit = ArtGeometry.closest(p, 30f, -7f)!!
        assertEquals(0, hit.segment); assertEquals(0.3f, hit.t, 0.001f); assertEquals(7f, hit.distance, 0.01f)
        val c = ArtGeometry.closest(shape(ArtShapeKind.ELLIPSE), 300f, 300f)!!
        assertEquals(hypot(300f, 300f) - 200f, c.distance, 0.2f)
        assertNull(ArtGeometry.closest(ArtPath(), 0f, 0f))
        assertEquals(p, ArtGeometry.run { ArtPath(listOf(reverse(reverse(p.subs[0])))) })
    }

    @Test
    fun roundingAndBounds() {
        val square = shape(ArtShapeKind.RECT, 200f, 200f, "corner" to 0f)
        val b = Path().apply { addRoundRect(-100f, -100f, 100f, 100f, 40f, 40f, Path.Direction.CW) }
        assertTrue(differ(raster(b, 110f), raster(ArtGeometry.roundCorners(square, 40f), 110f)) < 0.002f)
        // far too large: the circle, no broken numbers
        val all = ArtGeometry.roundCorners(square, 9999f)
        assertEquals(4, points(all))
        // a circle's own points are no corners
        assertEquals(shape(ArtShapeKind.ELLIPSE), ArtGeometry.roundCorners(shape(ArtShapeKind.ELLIPSE), 50f))
        // the bow of a curve counts, its handles do not
        val bow = ArtPath(listOf(ArtSub(listOf(ArtPoint(0f, 0f, ox = 0f, oy = -100f), ArtPoint(100f, 0f, ix = 0f, iy = -100f)), false)))
        assertEquals(-75f, ArtGeometry.bounds(bow)!![1], 0.01f)
        assertNull(ArtGeometry.bounds(ArtPath()))
        assertNotNull(ArtGeometry.bounds(ArtPath(listOf(ArtSub(listOf(ArtPoint(1f, 2f)))))))
        val moved = ArtGeometry.bounds(ArtGeometry.transform(square, ArtMatrix.of(ArtPlace(10f, 20f, 2f, 1f, 90f))))!!
        listOf(-90f, -180f, 110f, 220f).forEachIndexed { i, v -> assertEquals(v, moved[i], 0.01f) }
    }

    @Test
    fun combining() {
        val a = shape(ArtShapeKind.RECT, 200f, 200f, "corner" to 0f)
        fun area(op: ArtOp): Int = raster(ArtGeometry.combine(listOf(Triple(a, ArtMatrix.move(-50f, 0f), ArtOp.SUBTRACT), Triple(a, ArtMatrix.move(50f, 0f), op))), 200f).count { it }
        val whole = size * size / 4f
        assertEquals(1.5f, area(ArtOp.ADD) / whole, 0.02f)
        assertEquals(0.5f, area(ArtOp.SUBTRACT) / whole, 0.02f)
        assertEquals(0.5f, area(ArtOp.INTERSECT) / whole, 0.02f)
        assertEquals(1f, area(ArtOp.EXCLUDE) / whole, 0.02f)
        assertTrue(ArtGeometry.combine(emptyList()).isEmpty)
    }

    @Test
    fun androidAndBack() {
        for (k in ArtShapeKind.entries) {
            val p = shape(k)
            val q = ArtGeometry.fromAndroid(ArtGeometry.toAndroid(p))
            val d = differ(raster(p, 210f), raster(q, 210f))
            println("back $k: ${points(p)} -> ${points(q)} points, $d")
            assertTrue("$k differs by $d", d < 0.012f)
            assertEquals("$k lines", p.subs.size, q.subs.size)
            assertTrue("$k: ${points(p)} became ${points(q)} points", points(q) <= points(p) * 1.7f + 6)
        }
        // straight outlines come back exactly
        assertEquals(10, points(ArtGeometry.fromAndroid(ArtGeometry.toAndroid(shape(ArtShapeKind.STAR)))))
        val joined = ArtGeometry.combine(listOf(Triple(shape(ArtShapeKind.ELLIPSE), ArtMatrix(), ArtOp.ADD), Triple(shape(ArtShapeKind.RECT), ArtMatrix.move(120f, 120f), ArtOp.SUBTRACT)))
        assertTrue(differ(raster(joined, 210f), raster(ArtGeometry.fromAndroid(joined), 210f)) < 0.01f)
        assertTrue(ArtGeometry.fromAndroid(Path()).isEmpty)
    }

    /** How far [xy] is from [s] at most. */
    private fun off(xy: FloatArray, s: ArtSub): Float = (0 until xy.size / 2).maxOf { ArtGeometry.closest(ArtPath(listOf(s)), xy[it * 2], xy[it * 2 + 1])!!.distance }

    @Test
    fun fingerLines() {
        val wave = FloatArray(400) { val x = (it / 2) * 4f; if (it % 2 == 0) x else 80f * sin(x / 90f) + sin(it * 12.9898f) * 1.2f }
        val s = ArtGeometry.fit(wave, 4f, false)
        assertTrue("${s.points.size} points", s.points.size in 3..14)
        assertTrue(off(wave, s) < 5f)
        // corners stay corners
        val square = ArrayList<Float>()
        for ((ax, ay, bx, by) in listOf(listOf(0f, 0f, 200f, 0f), listOf(200f, 0f, 200f, 200f), listOf(200f, 200f, 0f, 200f), listOf(0f, 200f, 0f, 0f)))
            for (i in 0 until 40) { square += ax + (bx - ax) * i / 40; square += ay + (by - ay) * i / 40 }
        val sq = ArtGeometry.fit(square.toFloatArray(), 3f, true)
        assertEquals(4, sq.points.size)
        assertTrue(sq.points.none { it.smooth } && off(square.toFloatArray(), sq) < 0.5f)
        val circle = FloatArray(240) { val a = it / 2 * 2 * PI.toFloat() / 120; if (it % 2 == 0) 150 * cos(a) else 150 * sin(a) }
        val c = ArtGeometry.fit(circle, 2f, true)
        assertTrue("circle: ${c.points}", c.points.size <= 8 && c.closed && c.points.all { it.smooth } && off(circle, c) < 2.1f)
        // nothing much to go by
        assertEquals(0, ArtGeometry.fit(FloatArray(0), 2f, false).points.size)
        assertEquals(1, ArtGeometry.fit(floatArrayOf(5f, 5f, 5f, 5f), 2f, true).points.size)
        assertEquals(2, ArtGeometry.fit(floatArrayOf(5f, 5f, Float.NaN, 1f, 9f, 5f), 2f, false).points.size)
        assertEquals(2, ArtGeometry.fit(floatArrayOf(0f, 0f, 10f, 0f, 20f, 0f, 90f, 0f), 2f, false).points.size)
    }

    @Test
    fun simplerAndSmoother() {
        val many = ArtPath(listOf(ArtSub(List(200) { val a = it * 2 * PI.toFloat() / 200; ArtPoint(150 * cos(a), 150 * sin(a)) })))
        val few = ArtGeometry.simplify(many, 2f)
        assertTrue("${points(few)}", points(few) in 3..8)
        assertTrue(differ(raster(many, 160f), raster(few, 160f)) < 0.03f)
        assertEquals(many, ArtGeometry.simplify(many, 0f))
        assertEquals(many, ArtGeometry.smooth(many, 0f))
        // a circle keeps its size, a star loses its tips
        val round = ArtGeometry.smooth(shape(ArtShapeKind.ELLIPSE), 1f)
        assertTrue(differ(raster(shape(ArtShapeKind.ELLIPSE), 210f), raster(round, 210f)) < 0.03f)
        val star = shape(ArtShapeKind.STAR)
        val soft = ArtGeometry.bounds(ArtGeometry.smooth(star, 0.5f))!!
        assertTrue("star ${soft.toList()}", soft[3] - soft[1] < 392f && soft[3] - soft[1] > 200f)
        val open = ArtSub(List(20) { ArtPoint(it * 10f, if (it % 2 == 0) 0f else 20f) }, false)
        val even = ArtGeometry.smooth(ArtPath(listOf(open)), 1f).subs[0]
        assertEquals(0f, even.points.first().x, 0.5f); assertEquals(190f, even.points.last().x, 0.5f)
        assertTrue("${even.points}", even.points.size < 10)
    }

    @Test
    fun svg() {
        for (k in ArtShapeKind.entries) {
            val p = shape(k)
            val q = ArtGeometry.fromSvg(ArtGeometry.toSvg(p))!!.copy(evenOdd = p.evenOdd)
            assertEquals("$k points", points(p), points(q))
            assertTrue("$k", differ(raster(p, 210f), raster(q, 210f)) < 0.004f)
        }
        val box = ArtGeometry.fromSvg("m10-10h20v.5e2 l-20,0z l5 5")!!
        assertEquals(2, box.subs.size)
        assertEquals(listOf(10f to -10f, 30f to -10f, 30f to 40f, 10f to 40f), box.subs[0].points.map { it.x to it.y })
        assertTrue(box.subs[0].closed && !box.subs[1].closed)
        // arcs, with their flags written together; and the mirrored commands
        val disc = ArtGeometry.fromSvg("M-100 0A100 100 0 01100 0 100 100 0 0 1-100 0Z")!!
        assertTrue(differ(raster(shape(ArtShapeKind.ELLIPSE, 200f, 200f), 110f), raster(disc, 110f)) < 0.002f)
        val b = ArtGeometry.bounds(ArtGeometry.fromSvg("M0 0Q50 100 100 0T200 0C200 50 300 50 300 0S400-50 400 0")!!)!!
        assertEquals(400f, b[2], 0.1f); assertEquals(50f, b[3], 0.1f); assertEquals(-50f, b[1], 0.1f)
        for (bad in listOf("", "hello", "10 10", "M 10", "M 0 0 L 5", "M0 0 L 5 5 X 3", "M0 0 L NaN 3", "M5 5")) assertNull(bad, ArtGeometry.fromSvg(bad))
    }

    @Test
    fun oldShapesLookTheSame() {
        val cornered = setOf(ShapeSpecs.TRIANGLE, ShapeSpecs.STAR, ShapeSpecs.POLYGON, ShapeSpecs.DIAMOND, ShapeSpecs.ARROW, ShapeSpecs.CROSS)
        val looks = listOf(
            emptyMap(), mapOf("corner" to 0f, "aspect" to 0.5f), mapOf("corner" to 1f, "points" to 3f, "inner" to 0.2f),
            mapOf("corner" to 0.6f, "aspect" to -0.8f, "points" to 7f, "inner" to 0.8f), mapOf("corner" to 0.4f, "aspect" to 0.9f, "points" to 16f, "inner" to 0.85f),
        )
        val off = ArrayList<String>()
        for (k in ShapeSpecs.SHAPES.indices) for (look in looks) {
            val el = Element(id = "s", name = "Shape", kind = ElementKind.SHAPE, shape = look + ("shape" to k.toFloat()))
            val old = ShapePictures.path(el)
            // the outline itself: computeBounds counts a curve's handles
            val on = old.approximate(0.05f)
            val xs = on.indices.filter { it % 3 == 1 }.map { on[it] }; val ys = on.indices.filter { it % 3 == 2 }.map { on[it] }
            val box = RectF(xs.min(), ys.min(), xs.max(), ys.max())
            val s = ArtShapes.fromLegacy(el.shape)
            assertEquals("${ShapeSpecs.SHAPES[k]} width", box.width() * 5, s.w, 1.5f)
            assertEquals("${ShapeSpecs.SHAPES[k]} height", box.height() * 5, s.h, 1.5f)
            val a = raster(old, 104f, if (k in cornered) el.shapeValue("corner") * 60f else 0f, box.centerX(), box.centerY())
            val d = differ(a, raster(ArtShapes.outline(s), 520f))
            if (d >= 0.025f) off += "${ShapeSpecs.SHAPES[k]} $look differs by $d"
        }
        assertEquals("", off.joinToString("\n"))
    }

    @Test
    fun contactSheet() {
        val looks = ArtShapeKind.entries.map { it to emptyMap<String, Float>() } + listOf(
            ArtShapeKind.RECT to mapOf("corner" to 0.4f, "style" to 1f), ArtShapeKind.RECT to mapOf("corner" to 0.4f, "style" to 2f),
            ArtShapeKind.RECT to mapOf("each" to 1f, "corner" to 0.8f, "cornerTL" to 0f, "cornerBR" to 0f),
            ArtShapeKind.TRIANGLE to mapOf("corner" to 0.3f, "tip" to -1f), ArtShapeKind.POLYGON to mapOf("points" to 5f, "corner" to 0.25f),
            ArtShapeKind.POLYGON to mapOf("points" to 5f, "curve" to 0.6f, "corner" to 0.1f), ArtShapeKind.POLYGON to mapOf("points" to 6f, "curve" to -1f),
            ArtShapeKind.STAR to mapOf("corner" to 0.2f, "innerCorner" to 0.2f), ArtShapeKind.STAR to mapOf("twist" to 0.8f, "points" to 8f),
            ArtShapeKind.HEART to mapOf("point" to 0f, "notch" to 0f), ArtShapeKind.HEART to mapOf("point" to 1f, "notch" to 1f),
            ArtShapeKind.RING to mapOf("sweep" to 250f, "start" to -125f), ArtShapeKind.PIE to mapOf("sweep" to 90f, "inner" to 0.4f),
            ArtShapeKind.ARROW to mapOf("double" to 1f, "corner" to 0.1f), ArtShapeKind.CROSS to mapOf("corner" to 0.3f),
            ArtShapeKind.BURST to mapOf("round" to 1f), ArtShapeKind.GEAR to mapOf("teeth" to 24f, "depth" to 0.1f), ArtShapeKind.GEAR to mapOf("teeth" to 4f, "hole" to 0f, "depth" to 0.6f),
            ArtShapeKind.FLOWER to mapOf("petals" to 12f, "depth" to 0.15f, "hole" to 0.5f), ArtShapeKind.FLOWER to mapOf("petals" to 4f, "depth" to 0.9f),
            ArtShapeKind.CLOUD to mapOf("bumps" to 3f, "puff" to 1f), ArtShapeKind.CLOUD to mapOf("bumps" to 10f, "puff" to 0.3f),
            ArtShapeKind.DROP to mapOf("point" to 0f), ArtShapeKind.DROP to mapOf("point" to 1f), ArtShapeKind.MOON to mapOf("phase" to 0.1f), ArtShapeKind.MOON to mapOf("phase" to 0.8f),
            ArtShapeKind.BUBBLE to mapOf("style" to 1f, "tailPos" to 0.5f, "lean" to 0.3f), ArtShapeKind.BUBBLE to mapOf("style" to 2f), ArtShapeKind.BUBBLE to mapOf("corner" to 1f, "tailPos" to -1f, "tailWidth" to 0.3f),
            ArtShapeKind.LINE to mapOf("heads" to 1f), ArtShapeKind.LINE to mapOf("heads" to 3f, "ends" to 0f), ArtShapeKind.LINE to mapOf("ends" to 0f),
            ArtShapeKind.WAVE to mapOf("height" to 0.3f, "ends" to 0f), ArtShapeKind.WAVE to mapOf("waves" to 12f), ArtShapeKind.WAVE to mapOf("waves" to 1f, "thickness" to 0.9f),
            ArtShapeKind.SPIRAL to mapOf("turns" to 1f), ArtShapeKind.SPIRAL to mapOf("turns" to 6f, "inner" to 0.4f, "ends" to 0f, "thickness" to 0.7f), ArtShapeKind.SPIRAL to mapOf("thickness" to 0.95f),
        )
        val cell = 150; val across = 9
        val sheet = Bitmap.createBitmap(cell * across, (cell + 16) * ((looks.size + across - 1) / across), Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawColor(Color.WHITE)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD43B.toInt() }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1B1B1F.toInt(); style = Paint.Style.STROKE; strokeWidth = 1.5f }
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD6336C.toInt() }
        looks.forEachIndexed { i, (k, v) ->
            c.save()
            c.translate((i % across + 0.5f) * cell, (i / across) * (cell + 16f) + cell / 2f)
            val a = ArtShapes.aspect(k)
            val p = ArtShapes.outline(ArtShape(k, if (a >= 1f) 130f else 130f * a, if (a >= 1f) 130f / a else 130f, v))
            val path = ArtGeometry.toAndroid(p)
            c.drawPath(path, fill); c.drawPath(path, line)
            for (s in p.subs) for (q in s.points) c.drawCircle(q.x, q.y, 1.8f, dot)
            c.drawText(k.label + if (v.isEmpty()) "" else " *", -cell / 2f + 6f, cell / 2f + 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f })
            c.restore()
        }
        File("build/render-check").mkdirs()
        File("build/render-check/art-shapes.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
