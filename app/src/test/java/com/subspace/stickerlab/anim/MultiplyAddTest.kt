package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Multiply add ([MultiplyAdd]): light in the colors of what it falls on, and the picture as it is where there is nothing. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MultiplyAddTest {
    private fun put(below: Int, color: Int, alpha: Int = 255): Int {
        val b = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.drawColor(below)
        val top = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        val p = Paint().apply { this.alpha = alpha; blendMode = BlendMode.SCREEN }
        MultiplyAdd.draw(p) { c.drawBitmap(top, 0f, 0f, it) }
        assertEquals("the paint is as it was", BlendMode.SCREEN, p.blendMode); assertEquals(null, p.colorFilter)
        return b.getPixel(2, 2)
    }
    private fun near(what: String, want: Int, got: Int, by: Int = 3) = assertTrue("$what: ${Integer.toHexString(got)}, wanted ${Integer.toHexString(want)}", (0..24 step 8).all { abs((want ushr it and 255) - (got ushr it and 255)) <= by })

    @Test fun lightInTheColorsBelow() {
        val below = Color.rgb(100, 50, 20)
        near("black changes nothing", below, put(below, Color.BLACK))
        near("white doubles", Color.rgb(200, 100, 40), put(below, Color.WHITE))
        near("half as strong", Color.rgb(150, 75, 30), put(below, Color.WHITE, 128))
        near("black stays", Color.BLACK, put(Color.BLACK, Color.WHITE))
        near("only its red", Color.rgb(200, 50, 20), put(below, Color.RED))
        for (v in 0..255 step 15) near("$v", Color.rgb(80 + 80 * v / 255, 80 + 80 * v / 255, 80 + 80 * v / 255), put(Color.rgb(80, 80, 80), Color.rgb(v, v, v)), 15)
    }

    @Test fun itselfWhereNothingIs() {
        near("white", Color.WHITE, put(0, Color.WHITE)); near("black", Color.BLACK, put(0, Color.BLACK))
        val c = put(0, Color.rgb(160, 80, 40)); assertTrue(Integer.toHexString(c), Color.red(c) in 160..240 && Color.blue(c) in 38..50 && Color.alpha(c) == 255)
    }

    @Test fun ontoAPicture() {
        fun on(below: Int, color: Int): Int {
            val b = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888); val c = Canvas(b); val was = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply { eraseColor(below) }; c.drawColor(below)
            val top = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
            MultiplyAdd.onto(c, Paint(), { c.drawBitmap(was, 0f, 0f, it) }) { c.drawBitmap(top, 0f, 0f, it) }
            return b.getPixel(2, 2)
        }
        near("on it", Color.rgb(200, 100, 40), on(Color.rgb(100, 50, 20), Color.WHITE))
        near("beside it", Color.rgb(160, 80, 40), on(0, Color.rgb(160, 80, 40)))
        near("beside it, half clear", 0x80A05028.toInt(), on(0, 0x80A05028.toInt()))
    }

    @Test fun offeredWhereItWorks() {
        assertTrue(ModBlend.MULTIPLY_ADD in ModBlend.choices(EffectType.WAVE_GRADIENT))
        assertTrue(ModBlend.MULTIPLY_ADD !in ModBlend.choices(EffectType.entries.first { BorderSets.isBorder(it) }))
    }
}

/** The Gradient Editor's stops of the wave gradients. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class WaveStopsTest {
    private val s = 64
    private val m = Effect.create(EffectType.WAVE_GRADIENT_BG).let { it.copy(id = "m", params = it.params + mapOf("height" to 0f, "second" to 0f, "flow" to 0f, "mild" to 0f, "runs" to 1f, "angle" to 0f, "ends" to 3f)) }
    private fun row(m: Effect, shader: Boolean): List<Int> {
        val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        Class.forName("android.graphics.BaseCanvas").getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(c, true)
        val x = EffectContext(s, s, 0f, s.toFloat(), BitmapLayer(Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)), PointF(32f, 32f), 32f, RectF(0f, 0f, 64f, 64f), seed = 1)
        SimPicture.asShader = shader
        try { (GenFx.kernel(m.type) as GenK.Draw).f(Gx(EffectRenderer(s, s), m, x), c, Paint()) } finally { SimPicture.asShader = false }
        return (0 until s).map { b.getPixel(it, 32) }
    }
    private fun off(a: List<Int>, b: List<Int>) = a.indices.maxOf { i -> (0..24 step 8).maxOf { abs((a[i] ushr it and 255) - (b[i] ushr it and 255)) } }

    @Test fun stopsAreDrawnWhereTheyArePut() {
        val stops = listOf(Gradients.Stop(0.75f, Color.GREEN), Gradients.Stop(0.25f, Color.RED), Gradients.Stop(1f, Color.BLUE))
        val n = Gradients.withStops(m, stops)
        assertEquals(stops, Gradients.stops(n))
        for (shader in listOf(false, true)) {
            val r = row(n, shader)
            assertTrue("one color up to the first", r.take(15).all { it == r[0] } && Color.red(r[0]) > 250)
            val want = List(s) { Gradients.colorAt(stops.sortedBy { it.pos }, (it + 0.5f) / s) }
            assertTrue("$shader ${off(r, want)}", off(r, want) <= 6)
        }
        for (ends in 0..3) for (count in 2..8) {
            val w = Gradients.withStops(m, List(count) { Gradients.Stop((it + 0.3f) / count, Color.HSVToColor(floatArrayOf(it * 360f / count, 1f, 1f))) }).let { it.copy(params = it.params + ("ends" to ends.toFloat())) }
            val a = row(w, false); val b = row(w, true)
            assertTrue("$ends $count", a.indices.count { i -> (0..24 step 8).any { abs((a[i] ushr it and 255) - (b[i] ushr it and 255)) > 8 } } <= 2)
        }
    }

    @Test fun evenUntilSet() {
        for (n in 2..8) assertEquals(List(n) { it / (n - 1f) }, Gradients.stops(m.copy(params = m.params + ("count" to n.toFloat()))).map { it.pos })
        // another number of colors: even again
        val set = Gradients.withStops(m, listOf(Gradients.Stop(0f, 1), Gradients.Stop(0.2f, 2), Gradients.Stop(1f, 3)))
        assertEquals(0.2f, Gradients.stops(set)[1].pos)
        assertEquals(1 / 3f, Gradients.stops(set.copy(params = set.params + ("count" to 4f)))[1].pos)
    }

    @Test fun onlyItsColorsAreOffered() {
        fun shown(n: Int) = m.copy(params = m.params + ("count" to n.toFloat())).let { e -> e.spec.colors.filter { it.key.startsWith("c") && it.key.length == 2 && GroupFx.shows(e, it) }.map { it.key } }
        for (n in 2..8) assertEquals((1..n).map { "c$it" }, shown(n))
        val e = Effect.create(EffectType.WAVE_GRADIENT).copy(id = "k")
        val doc = AnimDoc(elements = listOf(Element(id = "e", kind = ElementKind.SHAPE, mods = listOf(e))))
        assertEquals(3, Props.colorGroup(doc, Props.modColor("e", "k", "c1")).count { it.first.substringAfterLast('/').substringAfterLast('.').startsWith("c") })
    }
}
