package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PointF
import android.graphics.RectF
import com.subspace.stickerlab.data.BorderSets
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A border cuts the element off outside its edge (when "Cut off outside" is on) and keeps what is inside. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BorderCutTest {
    private val n = 120

    private fun render(type: EffectType, params: Map<String, Float> = emptyMap(), blend: ModBlend? = null): Bitmap {
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.RED)
        val ctx = EffectContext(n, n, 0f, n.toFloat(), BitmapLayer(bmp), PointF(n / 2f, n / 2f), n / 2f, RectF(0f, 0f, n.toFloat(), n.toFloat()))
        var m = Effect.create(type).copy(params = params)
        if (blend != null) m = m.copy(blend = blend)
        EffectRenderer(n, n).apply(listOf(m), ctx)
        return bmp
    }

    @Test fun cutsOutsideAndKeepsInside() {
        for (t in listOf(EffectType.BORDER_LINE, EffectType.BORDER_HEARTS, EffectType.BORDER_GLOW, EffectType.BORDER_NEON)) {
            val b = render(t)
            assertEquals(t.name, 0, Color.alpha(b.getPixel(0, 0)))
            assertEquals(t.name, 0, Color.alpha(b.getPixel(n - 1, n / 2)))
            assertEquals(t.name, Color.RED, b.getPixel(n / 2, n / 2))
        }
    }

    /** A Background with a border, through the whole frame renderer: transparent outside the border. */
    @Test fun backgroundIsCutOffOutsideTheBorder() {
        val solid = Effect.create(EffectType.BACKGROUND).copy(params = mapOf("style" to BgStyles.BASICS.toFloat()), colors = mapOf("c1" to 0xFF3366FF.toInt()))
        val fails = mutableListOf<String>()
        for (type in listOf(EffectType.BORDER_LINE, EffectType.BORDER_HEARTS, EffectType.BORDER_FRM_POLAROID, EffectType.BORDER_PAT_TARTAN)) {
            val border = Effect.create(type).copy(params = mapOf("inset" to 1f))
            val doc = com.subspace.stickerlab.data.AnimDoc(
                version = com.subspace.stickerlab.data.Migration.VERSION,
                elements = listOf(com.subspace.stickerlab.data.Element(id = "bg", kind = com.subspace.stickerlab.data.ElementKind.BACKGROUND, mods = listOf(solid, border))),
            )
            val b = FrameRenderer(96, allowGpu = false).render(ImageSource { null }, doc, 0, 12, false)
            if (Color.alpha(b.getPixel(1, 1)) != 0) fails += "$type corner alpha ${Color.alpha(b.getPixel(1, 1))}"
            if (Color.alpha(b.getPixel(1, 48)) != 0) fails += "$type edge alpha ${Color.alpha(b.getPixel(1, 48))}"
            if (Color.alpha(b.getPixel(48, 48)) < 250) fails += "$type middle alpha ${Color.alpha(b.getPixel(48, 48))}"
        }
        assertTrue(fails.joinToString("\n"), fails.isEmpty())
    }

    /**
     * A sticker's border in the Mask blend mode erases the Background element below it outside its
     * edge (other blend modes do not), at its opacity, and the effects above it change the mask.
     */
    @Test fun maskBorderErasesTheBackgroundBelow() {
        val solid = Effect.create(EffectType.BACKGROUND).copy(params = mapOf("style" to BgStyles.BASICS.toFloat()), colors = mapOf("c1" to 0xFF3366FF.toInt()))
        fun render(blend: ModBlend, opacity: Float = 1f, cut: Boolean = true, above: List<Effect> = emptyList()): Bitmap {
            val border = Effect.create(EffectType.BORDER_LINE).copy(
                params = mapOf("inset" to 1f, "cut" to if (cut) 1f else 0f), blend = blend, opacity = opacity,
            )
            val doc = com.subspace.stickerlab.data.AnimDoc(
                version = com.subspace.stickerlab.data.Migration.VERSION,
                elements = listOf(
                    com.subspace.stickerlab.data.Element(id = "bg", kind = com.subspace.stickerlab.data.ElementKind.BACKGROUND, mods = listOf(solid)),
                    com.subspace.stickerlab.data.Element(id = "s", mods = listOf(border) + above),
                ),
            )
            return FrameRenderer(96, allowGpu = false).render(ImageSource { null }, doc, 0, 12, false)
        }
        val b = render(ModBlend.MASK)
        assertEquals("corner", 0, Color.alpha(b.getPixel(1, 1)))
        assertEquals("edge", 0, Color.alpha(b.getPixel(1, 48)))
        assertTrue("middle kept", Color.alpha(b.getPixel(48, 48)) >= 250)
        // the mask always cuts at the border's edge ("Cut off outside" is for the element itself)
        assertEquals("masks with Cut off outside off", 0, Color.alpha(render(ModBlend.MASK, cut = false).getPixel(1, 1)))
        assertEquals("Over does not erase below", 255, Color.alpha(render(ModBlend.OVER).getPixel(1, 1)))
        assertTrue("half opacity erases half", Color.alpha(render(ModBlend.MASK, opacity = 0.5f).getPixel(1, 1)) in 100..156)
        // cinema bars above the border are part of the mask: the top stays, the sides are erased
        val bars = Effect.create(EffectType.LETTERBOX).copy(screen = true)
        val withBars = render(ModBlend.MASK, above = listOf(bars))
        assertEquals("bars above keep the top below unerased", 255, Color.alpha(withBars.getPixel(48, 1)))
        assertEquals("erased there without them", 0, Color.alpha(b.getPixel(48, 1)))
        assertEquals("sides still erased", 0, Color.alpha(withBars.getPixel(1, 48)))
    }

    /** Effects after the border, and frame-filling ones drawn on the screen (letterbox, snow…), are cut off too. */
    @Test fun effectsRunInListOrderAroundABorder() {
        val solid = Effect.create(EffectType.BACKGROUND).copy(params = mapOf("style" to BgStyles.BASICS.toFloat()), colors = mapOf("c1" to 0xFF3366FF.toInt()))
        val border = Effect.create(EffectType.BORDER_LINE).copy(params = mapOf("inset" to 1f))
        // cinema bars after the border, drawn on the screen ("Camera static")
        val bars = Effect.create(EffectType.LETTERBOX).copy(screen = true)
        fun top(vararg mods: Effect): Int {
            val doc = com.subspace.stickerlab.data.AnimDoc(
                version = com.subspace.stickerlab.data.Migration.VERSION,
                elements = listOf(com.subspace.stickerlab.data.Element(id = "bg", kind = com.subspace.stickerlab.data.ElementKind.BACKGROUND, mods = mods.toList())),
            )
            val b = FrameRenderer(96, allowGpu = false).render(ImageSource { null }, doc, 0, 12, false)
            assertTrue(Color.alpha(b.getPixel(48, 48)) >= 250)
            return b.getPixel(48, 1)
        }
        assertEquals("bars cover the top without a border", 0xFF000000.toInt(), top(solid, bars))
        assertEquals("bars above the border cover it", 0xFF000000.toInt(), top(solid, border, bars))
        assertEquals("bars below the border are cut off", 0, Color.alpha(top(solid, bars, border)))
        // on a sticker a border goes on the screen when a screen effect is below it, so it comes after it
        val sticker = com.subspace.stickerlab.data.Element(id = "s", mods = listOf(bars, border))
        assertTrue(ScreenDefault.on(border, sticker))
        assertTrue(!ScreenDefault.on(border, sticker.copy(mods = listOf(border, bars))))
        assertTrue(!ScreenDefault.on(border, sticker.copy(mods = listOf(border))))
        // and an effect above a border on the screen goes there too, so it still changes the border
        val tintFx = Effect.create(EffectType.POSTERIZE)
        assertTrue(ScreenDefault.on(tintFx, sticker.copy(mods = listOf(bars, border, tintFx))))
        assertTrue(!ScreenDefault.on(tintFx, sticker.copy(mods = listOf(tintFx, bars, border))))
    }

    @Test fun cutOffSwitchKeepsTheElement() {
        val b = render(EffectType.BORDER_LINE, mapOf("cut" to 0f))
        assertEquals(255, Color.alpha(b.getPixel(0, 0)))
    }

    @Test fun cutWorksWithABlendMode() {
        val b = render(EffectType.BORDER_LINE, blend = ModBlend.MULTIPLY)
        assertEquals(0, Color.alpha(b.getPixel(0, 0)))
        assertEquals(Color.RED, b.getPixel(n / 2, n / 2))
    }

    /** Every one of the 140 borders draws without throwing (the renderer would only log it) and leaves something visible. */
    @Test fun everyBorderDrawsWithoutErrors() {
        val types = EffectType.entries.filter { BorderSets.isBorder(it) }
        assertEquals(140, types.size)
        val failed = mutableListOf<String>()
        val empty = mutableListOf<String>()
        val fx = EffectRenderer(n, n)
        for (t in types) for (time in floatArrayOf(0f, 0.37f, 0.81f)) {
            val src = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
            val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            val ctx = EffectContext(n, n, time, n.toFloat(), BitmapLayer(src), PointF(n / 2f, n / 2f), n / 2f, RectF(0f, 0f, n.toFloat(), n.toFloat()))
            try {
                val r = fx.drawGen(Effect.create(t), ctx, android.graphics.Canvas(out))
                if (r == Effects.Out.NONE) empty += "${t.name}@$time"
            } catch (e: Throwable) {
                failed += "${t.name}@$time: $e"
            }
            val px = IntArray(n * n); out.getPixels(px, 0, n, 0, 0, n, n)
            if (px.none { it ushr 24 != 0 }) empty += "${t.name}@$time (blank)"
        }
        assertTrue("threw:\n" + failed.joinToString("\n"), failed.isEmpty())
        assertTrue("drew nothing:\n" + empty.joinToString("\n"), empty.isEmpty())
    }

    /** Every border looks the same at the start and the end of the loop. */
    @Test fun everyBorderLoops() {
        val fx = EffectRenderer(n, n)
        fun at(t: EffectType, time: Float): IntArray {
            val src = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
            val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            val ctx = EffectContext(n, n, time, n.toFloat(), BitmapLayer(src), PointF(n / 2f, n / 2f), n / 2f, RectF(0f, 0f, n.toFloat(), n.toFloat()))
            fx.drawGen(Effect.create(t), ctx, android.graphics.Canvas(out))
            return IntArray(n * n).also { out.getPixels(it, 0, n, 0, 0, n, n) }
        }
        val bad = EffectType.entries.filter { BorderSets.isBorder(it) }.mapNotNull { t ->
            val a = at(t, 0f); val b = at(t, 1f)
            var d = 0L
            for (i in a.indices) for (sh in intArrayOf(0, 8, 16, 24)) d += Math.abs(((a[i] shr sh) and 0xFF) - ((b[i] shr sh) and 0xFF))
            val avg = d / (n * n * 4.0)
            if (avg > 0.5) "${t.name}: $avg" else null
        }
        assertTrue("jumps at the loop:\n" + bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun everyBorderKeepsTheMiddle() {
        val bad = BorderSets.PATTERNS.map { EffectType.valueOf(BorderSets.typeName(it)) }.filter {
            Color.alpha(render(it).getPixel(n / 2, n / 2)) < 250
        }
        assertTrue("middle lost: $bad", bad.isEmpty())
    }
}
