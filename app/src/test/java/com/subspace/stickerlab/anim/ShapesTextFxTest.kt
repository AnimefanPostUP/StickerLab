package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Curves
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Gradients
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.ShapeSpecs
import com.subspace.stickerlab.data.TextSettings
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Shapes, text effects, gradient / curves data and the new effects, rendered on real Skia. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ShapesTextFxTest {
    private val size = 160
    private val blank = PreparedImage(Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888), null)

    private fun shape(kind: Int, mods: List<Effect> = emptyList()) = Element(
        id = "s", name = "Shape", kind = ElementKind.SHAPE, shape = mapOf("shape" to kind.toFloat()),
        transform = Transform(x = 0.5f, y = 0.5f, size = 0.6f), mods = mods,
    )

    private fun text(mods: List<Effect> = emptyList()) = Element(
        id = "t", name = "Text", kind = ElementKind.TEXT, text = TextSettings(text = "Hello"),
        transform = Transform(x = 0.5f, y = 0.5f, size = 0.8f), mods = mods,
    )

    private fun frame(el: Element, t: Float = 0f): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        FrameRenderer(size).render(blank, AnimDoc(version = 2, elements = listOf(el)), t, out)
        return out
    }

    private fun covered(b: Bitmap): Int {
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return px.count { (it ushr 24) > 128 }
    }

    private fun same(a: Bitmap, b: Bitmap): Boolean {
        val pa = IntArray(a.width * a.height); val pb = IntArray(pa.size)
        a.getPixels(pa, 0, a.width, 0, 0, a.width, a.height)
        b.getPixels(pb, 0, b.width, 0, 0, b.width, b.height)
        return pa.contentEquals(pb)
    }

    @Test
    fun everyShapeDrawsSomething() {
        for (k in ShapeSpecs.SHAPES.indices) {
            val f = frame(shape(k))
            assertTrue("${ShapeSpecs.SHAPES[k]} draws", covered(f) > 100)
        }
        // the fill color is used (center of a filled circle)
        val c = frame(shape(ShapeSpecs.CIRCLE)).getPixel(size / 2, size / 2)
        assertEquals(ShapeSpecs.color("fill")!!.default, c or (0xFF shl 24))
    }

    @Test
    fun ringHasAHole() {
        val f = frame(shape(ShapeSpecs.RING))
        assertTrue((f.getPixel(size / 2, size / 2) ushr 24) < 20)
    }

    @Test
    fun shapesWithStillEffectsAreStill() {
        assertTrue(FrameRenderer.still(shape(0), emptyList()))
        val g = Effect("g", EffectType.GRADIENT)
        assertTrue(FrameRenderer.still(shape(0, listOf(g)), listOf(g)))
    }

    @Test
    fun textEffectsMoveTheLetters() {
        val wave = Effect("w", EffectType.TEXT_WAVE, params = mapOf("speed" to 1f))
        val el = text(listOf(wave))
        assertFalse(FrameRenderer.still(el, emptyList()))
        val a = frame(el, 0f)
        val b = frame(el, 0.25f)
        assertFalse("letters move over the loop", same(a, b))
        assertTrue(covered(a) > 50)
        // without text effects the text is drawn as before
        assertTrue(covered(frame(text())) > 50)
    }

    @Test
    fun typewriterShowsMoreLettersLater() {
        val type = Effect("ty", EffectType.TEXT_TYPE, params = mapOf("speed" to 1f, "hold" to 0.2f, "erase" to 0f, "cursor" to 0f))
        val early = covered(frame(text(listOf(type)), 0.1f))
        val late = covered(frame(text(listOf(type)), 0.85f))
        assertTrue("$early < $late", early < late)
    }

    @Test
    fun moreTextEffectsChangeTheLetters() {
        val plain = frame(text(), 0.2f)
        val kinds = listOf(
            EffectType.TEXT_FADE, EffectType.TEXT_SPIN, EffectType.TEXT_SWING, EffectType.TEXT_SCATTER,
            EffectType.TEXT_FLICKER, EffectType.TEXT_GRADIENT, EffectType.TEXT_DROP,
        )
        for (t in kinds) {
            val m = Effect("m", t, params = if (t == EffectType.TEXT_FLICKER) mapOf("amount" to 1f) else emptyMap())
            val el = text(listOf(m))
            // somewhere in the loop the letters look different than plain
            val differs = listOf(0.05f, 0.2f, 0.45f, 0.8f).any { tt -> !same(frame(el, tt), frame(text(), tt)) }
            assertTrue("$t changes the letters", differs)
        }
        // they settle: fade, scatter and drop stand still while holding, with all letters there
        for (t in listOf(EffectType.TEXT_FADE, EffectType.TEXT_SCATTER, EffectType.TEXT_DROP)) {
            val el = text(listOf(Effect("m", t, params = mapOf("hold" to 0.6f))))
            val a = frame(el, 0.35f); val b = frame(el, 0.65f)
            assertTrue("$t holds still", same(a, b))
            assertEquals("$t shows all letters", covered(frame(text(), 0.5f)).toFloat(), covered(a).toFloat(), covered(a) * 0.05f)
        }
        assertTrue(covered(plain) > 50)
    }

    @Test
    fun textEffectsOnOtherElementsDoNothing() {
        val wave = Effect("w", EffectType.TEXT_WAVE, params = mapOf("speed" to 1f))
        assertTrue(same(frame(shape(0, listOf(wave)), 0f), frame(shape(0), 0f)))
    }

    @Test
    fun newEffectsRender() {
        val base = frame(shape(ShapeSpecs.RECT))
        for (t in listOf(EffectType.GRADIENT, EffectType.NOISE, EffectType.GLARE, EffectType.LENS_FLARE, EffectType.PHOTO_FILTER, EffectType.THRESHOLD)) {
            val m = Effect("m", t).let { if (t == EffectType.GLARE) it.copy(params = mapOf("threshold" to 0.3f)) else it }
            val f = frame(shape(ShapeSpecs.RECT, listOf(m)))
            assertFalse("$t changes the picture", same(base, f))
        }
        // a straight curve changes nothing, an inverted one does
        val straight = Effect("c", EffectType.CURVES)
        assertTrue(same(base, frame(shape(ShapeSpecs.RECT, listOf(straight)))))
        val inv = Curves.withPoints(straight, "m", listOf(Curves.Pt(0f, 1f), Curves.Pt(1f, 0f)))
        val f = frame(shape(ShapeSpecs.RECT, listOf(inv)))
        val c = f.getPixel(size / 2, size / 2)
        // yellow fill (255, 212, 59) inverted
        assertTrue(Color.red(c) < 10 && Color.blue(c) > 180)
    }

    @Test
    fun gradientStopsRoundTrip() {
        val m = Effect("g", EffectType.GRADIENT)
        val stops = listOf(Gradients.Stop(0f, Color.RED), Gradients.Stop(0.5f, Color.GREEN), Gradients.Stop(1f, Color.BLUE))
        val m2 = Gradients.withStops(m, stops)
        assertEquals(stops, Gradients.stops(m2))
        assertEquals(Color.GREEN, Gradients.colorAt(Gradients.sorted(m2), 0.5f))
        // fewer stops than before: the old ones are gone
        val m3 = Gradients.withStops(m2, stops.take(2))
        assertEquals(2, Gradients.count(m3))
        assertFalse(m3.colors.containsKey("c2"))
    }

    @Test
    fun curvesAreMonotoneAndHitTheirPoints() {
        val pts = listOf(Curves.Pt(0f, 0f), Curves.Pt(0.25f, 0.1f), Curves.Pt(0.75f, 0.9f), Curves.Pt(1f, 1f))
        val f = Curves.spline(pts)
        for (p in pts) assertEquals(p.y, f(p.x), 1e-4f)
        var last = -1f
        for (i in 0..100) { val y = f(i / 100f); assertTrue(y >= last - 1e-5f); last = y }
        val id = Curves.table(listOf(Curves.Pt(0f, 0f), Curves.Pt(1f, 1f)))
        for (i in 0..255) assertEquals(i, id[i])
    }

    @Test
    fun newMotionsMove() {
        for (n in listOf("swing", "jelly", "figure8", "pop", "teleport")) {
            val el = shape(ShapeSpecs.RECT).copy(motion = MotionSettings().added(n))
            val frames = (0 until 8).map { frame(el, it / 8f) }
            assertTrue("$n moves", frames.drop(1).any { !same(frames[0], it) })
        }
    }

    @Test
    fun textLayoutKeepsEveryLetter() {
        val l = TextPictures.layout(TextSettings(text = "Hi you"), 256)
        assertEquals(5, l.glyphs.size) // the space is not a letter
        assertNotEquals(l.glyphs[0].x, l.glyphs[1].x)
        val b = Bitmap.createBitmap(l.w, l.h, Bitmap.Config.ARGB_8888)
        TextFx.draw(Canvas(b), l, listOf(Effect("r", EffectType.TEXT_RAINBOW, params = mapOf("speed" to 1f))), 0.3f)
        assertTrue(covered(b) > 20)
    }
}
