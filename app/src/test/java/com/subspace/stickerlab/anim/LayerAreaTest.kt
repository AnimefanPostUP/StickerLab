package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.data.*
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The parts of layers with anything in them ([Layer.area]) and the elements left out of a frame ([GpuFast.cull]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LayerAreaTest {
    private val n = 160
    private val on = GpuFast.on
    private val approximate = GpuFast.approximate

    @Before fun fastPaths() = GpuFast.set(same = true, approximately = false)
    @After fun asBefore() = GpuFast.set(on, approximate)

    private fun bitmap(draw: (Canvas) -> Unit) = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }
    private fun pixels(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
    private val box = RectF(50f, 60f, 100f, 110f)
    private fun small() = bitmap { it.drawOval(box, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xC0E05A3C.toInt() }) }
    private fun back(c: Canvas) = c.drawRect(20f, 20f, 140f, 140f, Paint().apply { shader = LinearGradient(0f, 0f, 160f, 160f, Color.RED, Color.CYAN, Shader.TileMode.CLAMP) })

    @Test fun theKeptPartDrawsAsTheWholeLayerDoes() {
        val whole = small()
        val area = Areas.of(box)
        val p = Areas.crop(area, n, n)!!
        val part = PartLayer(Bitmap.createBitmap(whole, p.left, p.top, p.width(), p.height()), p.left, p.top, n, n, area)
        val paints = listOf<Paint?>(null, Paint().apply { alpha = 120 }) +
            listOf(BlendMode.MULTIPLY, BlendMode.PLUS, BlendMode.DIFFERENCE, BlendMode.LUMINOSITY, BlendMode.DST_IN, BlendMode.SRC).map { b -> Paint().apply { blendMode = b } } +
            Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { array[19] = 90f }) }
        for (paint in paints) for (how in 0..3) {
            fun draw(l: Layer) = pixels(bitmap { c ->
                back(c)
                when (how) {
                    0 -> l.draw(c, 7f, -5f, paint)
                    1 -> l.draw(c, Matrix().apply { setTranslate(-12f, 9f) }, paint)
                    2 -> l.draw(c, Rect(0, 0, n, n), Rect(0, 0, n, n), paint)
                    else -> l.drawPart(c, Rect(40, 40, 120, 90), Matrix(), paint)
                }
            })
            // (a bitmap's own [Layer.drawPart] only draws the part, the clip cuts the same)
            if (how == 3 && !Areas.keepsClear(paint)) continue
            val a = draw(BitmapLayer(whole)); val b = draw(part)
            // (Skia rounds a bitmap's part drawn into a rectangle its own way: one level)
            for (i in a.indices) for (k in 0..24 step 8) assertEquals("paint ${paint?.blendMode} ${paint?.colorFilter} way $how, pixel $i", ((a[i] ushr k) and 255).toFloat(), ((b[i] ushr k) and 255).toFloat(), if (how == 3) 2f else 0f)
        }
    }

    @Test fun whatIsHarmlessLeavesTheFrameAlone() {
        val before = pixels(bitmap(::back))
        val clear = bitmap { }
        for (b in BlendMode.entries) {
            val paint = Paint().apply { blendMode = b }
            if (Areas.keepsClear(paint)) assertArrayEquals("$b", before, pixels(bitmap { back(it); it.drawBitmap(clear, 0f, 0f, paint) }))
        }
        for (b in ElementBlend.entries) assertTrue("$b", b == ElementBlend.NORMAL || Areas.keepsClear(Paint().apply { blendMode = BlendMode.valueOf(when (b) { ElementBlend.ADD -> "PLUS"; else -> b.name }) }))
    }

    @Test fun clearedAroundAndCutInsideIsCut() {
        val shape = small(); val area = Areas.of(box); val cut = Paint().apply { blendMode = BlendMode.DST_IN }
        val old = pixels(bitmap { back(it); it.drawBitmap(shape, 0f, 0f, cut) })
        assertArrayEquals(old, pixels(bitmap { back(it); Areas.clearAround(it, area, n, n); it.clipRect(area); it.drawBitmap(shape, 0f, 0f, cut) }))
    }

    @Test fun cropsOnlyWhatIsWorthIt() {
        assertNull(Areas.crop(null, n, n))
        assertNull(Areas.crop(Rect(-10, -10, n, n), n, n))
        assertEquals(Rect(0, 0, 40, 50), Areas.crop(Rect(-10, -10, 40, 50), n, n))
        assertEquals(Rect(0, 0, 1, 1), Areas.crop(Rect(-90, 0, -10, 50), n, n))
    }

    /** What the effects say they draw in holds everything the CPU draws, at their widest too. */
    @Test fun effectsStayInTheirArea() {
        fun fx(t: ModType, vararg p: Pair<String, Float>) = VisualMod.create(t).let { it.copy(params = it.params + p.toMap()) }
        val stacks = listOf(
            listOf(fx(ModType.GLOW)), listOf(fx(ModType.GLOW, "radius" to 1f, "strength" to 3f)), listOf(fx(ModType.GLOW, "rainbow" to 1f)),
            listOf(fx(ModType.OUTLINE)), listOf(fx(ModType.OUTLINE, "width" to 1f)), listOf(fx(ModType.SHADOW, "distance" to 1f, "blur" to 1f)),
            listOf(fx(ModType.BLUR, "radius" to 1f)), listOf(fx(ModType.HUE_CYCLE).copy(blend = ModBlend.MULTIPLY)), listOf(fx(ModType.POSTERIZE), fx(ModType.OUTLINE), fx(ModType.SHADOW)),
            listOf(fx(ModType.SHARPEN), fx(ModType.HALFTONE), fx(ModType.GLOW).copy(opacity = 0.5f), fx(ModType.HUE_CYCLE)),
            listOf(fx(ModType.ADJUST, "contrast" to 0.6f)), listOf(fx(ModType.ADJUST, "exposure" to 0.6f)), listOf(fx(ModType.GRADIENT_MAP), fx(ModType.DEEP_FRY)), listOf(fx(ModType.VAPORWAVE), fx(ModType.EMBOSS)),
        )
        for (mods in stacks) {
            val name = mods.joinToString { it.type.name }
            fun ctx(l: Layer) = ModContext(n, n, 0.3f, n.toFloat(), l, PointF(75f, 85f), 25f, box, seed = 3)
            val px = pixels((ModRenderer(n, n).apply(mods, ctx(BitmapLayer(small()))) as BitmapLayer).bitmap)
            val pool = NodePool()
            val s = pool.surface(n, n); s.canvas.drawBitmap(small(), 0f, 0f, null)
            val base = (s.finish() as NodeLayer).also { it.area = Areas.of(box) }
            val area = GpuEffects(n, n, pool).apply(mods, ctx(base)).area
            // (with settings of their own these are drawn elsewhere: not known, so the whole layer)
            if (mods[0].p("rainbow") > 0f) { assertNull(name, area); continue }
            assertNotNull(name, area)
            for (i in px.indices) if (px[i] ushr 24 > 0) assertTrue("$name: ${i % n}, ${i / n} is outside $area", area!!.contains(i % n, i / n))
            pool.reset()
        }
    }

    @Test fun nothingIsKnownOfAnEffectThatDrawsAnywhere() {
        val pool = NodePool()
        val s = pool.surface(n, n); s.canvas.drawBitmap(small(), 0f, 0f, null)
        val base = (s.finish() as NodeLayer).also { it.area = Areas.of(box) }
        val c = ModContext(n, n, 0.3f, n.toFloat(), base, PointF(75f, 85f), 25f, box)
        assertNull(GpuEffects(n, n, pool).apply(listOf(VisualMod.create(ModType.WAVE)), c).area)
        pool.reset()
    }

    /** Frames without the elements that cannot be seen are the frames with them. */
    @Test fun leftOutElementsWereNotSeen() {
        val src = StickerSource { null }
        fun shape(id: String, x: Float, mods: List<VisualMod> = emptyList(), op: Float = 1f, blend: ElementBlend = ElementBlend.NORMAL) = Element(
            id = id, kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = x, y = 0.5f, size = 0.3f, opacity = op), mods = mods, blend = blend,
        )
        val hue = VisualMod.create(ModType.HUE_CYCLE)
        var left = 0
        for (x in listOf(-0.4f, -0.16f, -0.14f, 0.3f, 1.13f, 1.17f, 1.5f)) for (mods in listOf(emptyList(), listOf(hue), listOf(VisualMod.create(ModType.GLOW)), listOf(VisualMod.create(ModType.SHADOW)))) for (op in listOf(0f, 0.7f)) for (zoom in listOf(1f, 0.6f)) {
            val d = Migration.upgrade(AnimDoc(version = Migration.VERSION, elements = listOf(shape("a", 0.5f), shape("b", x, mods, op, ElementBlend.MULTIPLY)))).let { d ->
                d.copy(camera = d.camera.copy(lens = d.camera.lens + ("zoom" to zoom)))
            }
            fun draw(cull: Boolean): IntArray { GpuFast.cull = cull; return pixels(FrameRenderer(n, allowGpu = false).render(src, d, 1, 8)) }
            assertArrayEquals("x $x, ${mods.map { it.type }}, opacity $op, zoom $zoom", draw(false), draw(true))
            left++
        }
        assertTrue(left > 0)
    }

    @Test fun clampedSourcesAreMadeOnce() {
        val src = "uniform shader content;\nhalf4 main(float2 p) { return content.eval(p); }"
        EdgeClamp.around(n, n, true) {
            val a = EdgeClamp.source(src)
            assertTrue("edgeEval_(p)" in a)
            assertTrue(a === EdgeClamp.source(src))
        }
        assertTrue(EdgeClamp.source(src) === src)
    }
}
