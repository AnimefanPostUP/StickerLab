package com.subspace.stickerlab.art

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.graphics.RectF
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.sin

/** Brushes, strokes, selections and fills on real bitmaps. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ArtPaintTest {
    private val red = Color.RED
    private val plain = ArtBrush(size = 20f, hardness = 1f, stabilize = 0f)

    private fun layer(color: Int = 0, w: Int = 200, h: Int = w) =
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { it.eraseColor(color) }

    private fun pixels(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }

    /** A picture with every alpha in many colors. */
    private fun mixed(size: Int = 256): Bitmap = layer(0, size).also { b ->
        b.setPixels(IntArray(size * size) { i ->
            val x = i % size; val y = i / size
            Color.argb(x and 255, (x * 7 + y) and 255, (y * 3) and 255, (x + y * 5) and 255)
        }, 0, size, 0, 0, size, size)
    }

    private fun line(b: Bitmap, brush: ArtBrush, x0: Float, y0: Float, x1: Float, y1: Float, n: Int = 10, color: Int = red,
                     lock: Boolean = false, clip: ArtSelection? = null, seed: Int = 1): ArtStroke {
        val s = ArtStroke(b, brush, color, lock, clip, seed)
        s.moveTo(x0, y0)
        for (i in 1..n) s.lineTo(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n)
        s.finish()
        return s
    }

    @Test fun opacityIsTheMostAStrokeCovers() {
        for (flow in listOf(1f, 0.3f)) {
            val b = layer()
            val s = ArtStroke(b, plain.copy(opacity = 0.5f, flow = flow), red)
            s.moveTo(50f, 100f)
            repeat(12) { s.lineTo(150f, 100f); s.lineTo(50f, 100f) }
            s.finish()
            assertTrue(pixels(b).maxOf { it ushr 24 } <= 128)
            assertEquals(127f, Color.alpha(b.getPixel(100, 100)).toFloat(), 2f)
            // A second stroke does add up
            line(b, plain.copy(opacity = 0.5f), 50f, 100f, 150f, 100f)
            assertEquals(191f, Color.alpha(b.getPixel(100, 100)).toFloat(), 3f)
        }
    }

    @Test fun showsTheStrokeWhileItIsDrawn() {
        val b = layer()
        val s = ArtStroke(b, plain, red)
        assertNotNull(s.moveTo(40f, 100f))
        assertEquals(red, b.getPixel(40, 100))
        val r = s.lineTo(120f, 100f)!!
        assertEquals(red, b.getPixel(70, 100))
        assertTrue(r.contains(70, 100) && s.dirty.contains(r))
        val before = pixels(b)
        val end = s.finish()!!
        assertEquals(red, b.getPixel(120, 100))
        // Nothing outside the reported area changed
        val after = pixels(b)
        for (i in after.indices) if (before[i] != after[i]) assertTrue(end.contains(i % 200, i / 200))
        assertNull(s.lineTo(10f, 10f))
    }

    @Test fun strokeEdgesStayAntialiased() {
        val b = layer()
        line(b, plain.copy(size = 9f, spacing = 0.05f), 20f, 40f, 180f, 90f)
        val soft = pixels(b).count { (it ushr 24) in 40..215 }
        assertTrue("$soft", soft > 150)
    }

    @Test fun eraser() {
        val b = layer(Color.BLUE)
        line(b, plain.copy(mode = ArtBrushMode.ERASE), 50f, 100f, 150f, 100f)
        assertEquals(0, b.getPixel(100, 100))
        assertEquals(Color.BLUE, b.getPixel(100, 130))
        line(b, plain.copy(mode = ArtBrushMode.ERASE, opacity = 0.5f), 50f, 150f, 150f, 150f)
        assertEquals(128f, Color.alpha(b.getPixel(100, 150)).toFloat(), 1f)
        assertEquals(255, Color.blue(b.getPixel(100, 150)))
        assertNull(line(b, plain.copy(mode = ArtBrushMode.ERASE), 20f, 20f, 60f, 20f, lock = true).undoPatch())
    }

    @Test fun alphaLockKeepsTheAlpha() {
        for (brush in listOf(plain, plain.copy(blend = ArtBlend.MULTIPLY), plain.copy(mode = ArtBrushMode.SMUDGE), plain.copy(mode = ArtBrushMode.BLUR))) {
            val b = mixed()
            val before = pixels(b)
            line(b, brush.copy(size = 60f), 0f, 100f, 255f, 100f, lock = true)
            val after = pixels(b)
            assertTrue(before.indices.all { before[it] ushr 24 == after[it] ushr 24 })
            assertTrue(brush.mode.name, !before.contentEquals(after))
        }
    }

    @Test fun staysInsideTheSelection() {
        for (mode in ArtBrushMode.entries) {
            val b = mixed()
            val before = pixels(b)
            val sel = ArtSelection.rect(256, 256, RectF(100f, 60f, 160f, 110f))
            val s = line(b, plain.copy(mode = mode, size = 50f), 0f, 100f, 255f, 100f, clip = sel)
            val after = pixels(b)
            assertTrue(Rect(100, 60, 160, 110).contains(s.dirty))
            for (i in after.indices) if (sel.at(i % 256, i / 256) == 0) assertEquals(before[i], after[i])
            assertTrue(mode.name, !before.contentEquals(after))
        }
    }

    @Test fun undoRedoAndCancelAreExact() {
        for (brush in ArtBrushes.presets) {
            val b = mixed()
            val before = pixels(b)
            val s = line(b, brush.copy(size = maxOf(brush.size, 12f)), 20f, 30f, 240f, 200f)
            val after = pixels(b)
            val patch = s.undoPatch()!!
            patch.undo(b)
            assertArrayEquals(brush.name, before, pixels(b))
            patch.redo(b)
            assertArrayEquals(brush.name, after, pixels(b))
            patch.undo(b)
            line(b, brush, 20f, 30f, 240f, 200f).cancel()
            assertArrayEquals(brush.name, before, pixels(b))
        }
    }

    @Test fun patchOfTwoBitmaps() {
        val a = mixed(); val b = mixed()
        assertNull(ArtPatch.of(a, b))
        b.setPixel(200, 40, red); b.setPixel(210, 90, red)
        val p = ArtPatch.of(a, b)!!
        assertEquals(Rect(200, 40, 211, 91), p.rect)
        assertEquals(11 * 51 * 8, p.bytes)
        p.redo(a)
        assertArrayEquals(pixels(b), pixels(a))
    }

    @Test fun smudgeHasNoDarkFringe() {
        val b = layer()
        ArtFill.fill(b, ArtSelection.rect(200, 200, RectF(0f, 0f, 100f, 200f)), red)
        line(b, ArtBrushes.presets.first { it.name == "Finger smudge" }, 60f, 100f, 150f, 100f)
        line(b, ArtBrushes.presets.first { it.name == "Blur" }, 100f, 20f, 100f, 60f)
        assertTrue("dragged out", Color.alpha(b.getPixel(112, 100)) > 60)
        for (c in pixels(b)) if (c ushr 24 > 8) {
            assertTrue(Integer.toHexString(c), Color.red(c) > 225 && Color.green(c) == 0 && Color.blue(c) == 0)
        }
    }

    @Test fun sharpenWidensTheStep() {
        val b = layer(Color.rgb(100, 100, 100))
        ArtFill.fill(b, ArtSelection.rect(200, 200, RectF(0f, 0f, 100f, 200f)), Color.rgb(150, 150, 150))
        ArtFill.blur(b, 4f)
        fun step() = Color.red(b.getPixel(98, 100)) - Color.red(b.getPixel(101, 100))
        val before = step()
        line(b, ArtBrushes.byMode(ArtBrushMode.SHARPEN).first(), 100f, 60f, 100f, 140f)
        assertTrue("$before -> ${step()}", step() > before)
    }

    @Test fun dabsDoNotDependOnTheNumberOfPoints() {
        val brush = plain.copy(size = 12f, spacing = 1.7f, stabilize = 0.4f, scatter = 0.3f, sizeJitter = 0.4f)
        val few = layer(); val many = layer(); val other = layer()
        line(few, brush, 20f, 30f, 183f, 151f, n = 3)
        line(many, brush, 20f, 30f, 183f, 151f, n = 97)
        line(other, brush, 20f, 30f, 183f, 151f, n = 97, seed = 2)
        val a = pixels(few); val b = pixels(many); val c = pixels(other)
        assertTrue(a.indices.maxOf { abs((a[it] ushr 24) - (b[it] ushr 24)) } <= 3)
        assertTrue(a.indices.any { abs((a[it] ushr 24) - (c[it] ushr 24)) > 100 })
        // Spread dabs leave free pixels along the way
        assertTrue(a.count { it ushr 24 > 128 } in 300..1800)
    }

    @Test fun everyPresetDrawsSomething() {
        assertEquals(ArtBrushes.presets.size, ArtBrushes.presets.map { it.name }.toSet().size)
        for (brush in ArtBrushes.presets) {
            val b = if (brush.mode == ArtBrushMode.PAINT) layer() else mixed()
            assertNotNull(brush.name, line(b, brush, 30f, 100f, 170f, 110f, color = Color.BLACK).undoPatch())
            val tap = if (brush.mode == ArtBrushMode.PAINT) layer() else mixed()
            val s = ArtStroke(tap, brush, Color.BLACK)
            s.moveTo(100f, 100f); s.finish()
            // A finger that does not move has nothing to smudge
            if (brush.mode != ArtBrushMode.SMUDGE) assertNotNull(brush.name, s.undoPatch())
        }
        for (tip in ArtTip.entries) {
            val b = layer()
            line(b, plain.copy(tip = tip, size = 30f), 30f, 100f, 170f, 100f)
            assertTrue(tip.name, pixels(b).count { it ushr 24 > 100 } > 300)
        }
    }

    @Test fun pixelBrushIsCrisp() {
        val pixel = ArtBrushes.presets.first { it.name == "Pixel" }
        for (size in 1..3) {
            val b = layer()
            line(b, pixel.copy(size = size.toFloat()), 10.3f, 50.4f, 100.2f, 50.4f)
            val px = pixels(b)
            assertTrue(px.all { it == 0 || it == red })
            assertEquals(size, (0 until 200).count { b.getPixel(60, it) == red })
        }
    }

    @Test fun wetBrushTakesUpColor() {
        val dry = layer(Color.BLUE); val wet = layer(Color.BLUE)
        line(dry, plain, 40f, 100f, 160f, 100f, color = Color.YELLOW)
        line(wet, plain.copy(wetness = 0.6f), 40f, 100f, 160f, 100f, color = Color.YELLOW)
        assertEquals(Color.YELLOW, dry.getPixel(100, 100))
        assertEquals(153f, Color.blue(wet.getPixel(100, 100)).toFloat(), 6f)
        val empty = layer()
        line(empty, plain.copy(wetness = 0.6f), 40f, 100f, 160f, 100f, color = Color.YELLOW)
        assertEquals(Color.YELLOW, empty.getPixel(100, 100))
    }

    @Test fun taperStartsThin() {
        val b = layer(w = 400, h = 100)
        line(b, plain.copy(taper = 0.8f), 20f, 50f, 380f, 50f)
        fun wide(x: Int) = (0 until 100).count { Color.alpha(b.getPixel(x, it)) > 128 }
        assertTrue(wide(25) < wide(70) && wide(70) < wide(200))
        assertEquals(20, wide(200))
    }

    @Test fun blendModes() {
        val gray = Color.rgb(128, 128, 128)
        fun over(back: Int, src: Int, opacity: Float, mode: ArtBlend): Int =
            layer(back, 4).also { ArtFill.fill(it, ArtSelection.all(4, 4), src, opacity, blend = mode) }.getPixel(1, 1)
        fun mix(mode: ArtBlend, back: Int, src: Int) = over(back, src, 1f, mode)
        assertEquals(Color.BLACK, mix(ArtBlend.MULTIPLY, gray, Color.BLACK))
        assertEquals(gray, mix(ArtBlend.MULTIPLY, gray, Color.WHITE))
        assertEquals(Color.WHITE, mix(ArtBlend.SCREEN, gray, Color.WHITE))
        assertEquals(Color.BLACK, mix(ArtBlend.DIFFERENCE, gray, gray))
        assertEquals(Color.rgb(255, 255, 0), mix(ArtBlend.ADD, red, Color.GREEN))
        assertEquals(gray, mix(ArtBlend.SATURATION, red, gray).let { if (Color.red(it) == Color.green(it)) gray else it })
        for (mode in ArtBlend.entries) {
            assertEquals(mode.name, red, over(0, red, 1f, mode))
            assertEquals(mode.name, 255, mix(mode, Color.rgb(10, 200, 90), Color.rgb(240, 30, 60)) ushr 24)
        }
        // Half covering over half opaque: 0.5 + 0.5 · 0.5
        assertEquals(191f, (over(Color.argb(128, 0, 0, 255), red, 0.5f, ArtBlend.NORMAL) ushr 24).toFloat(), 1f)
    }

    @Test fun wandToleranceAndReach() {
        val b = layer(Color.WHITE)
        ArtFill.fill(b, ArtSelection.rect(200, 200, RectF(50f, 50f, 150f, 150f)), Color.rgb(230, 230, 230))
        ArtFill.fill(b, ArtSelection.rect(200, 200, RectF(80f, 80f, 120f, 120f)), Color.WHITE)
        val inner = ArtFill.wand(b, 100, 100, 0.05f)
        assertEquals(255, inner.at(80, 80))
        assertEquals(0, inner.at(60, 60)); assertEquals(0, inner.at(10, 10))
        val every = ArtFill.wand(b, 100, 100, 0.05f, contiguous = false)
        assertEquals(255, every.at(10, 10)); assertEquals(0, every.at(60, 60))
        assertEquals(255, ArtFill.wand(b, 100, 100, 0.15f).at(60, 60))
        assertEquals(255, ArtFill.wand(b, 100, 100, 0.05f, grow = 4).at(77, 100))
        assertTrue(ArtFill.wand(b, -1, 5, 1f).isEmpty)
    }

    @Test fun wandClosesGaps() {
        val b = layer()
        // A box of lines with an opening of 6 pixels in its right side
        val ink = ArtSelection.rect(200, 200, RectF(40f, 40f, 160f, 160f))
            .combined(ArtSelection.rect(200, 200, RectF(43f, 43f, 157f, 157f)), ArtSelectOp.SUBTRACT)
            .combined(ArtSelection.rect(200, 200, RectF(150f, 97f, 170f, 103f)), ArtSelectOp.SUBTRACT)
        ArtFill.fill(b, ink, Color.BLACK)
        assertEquals(255, ArtFill.wand(b, 100, 100, 0.1f).at(5, 5))
        val held = ArtFill.wand(b, 100, 100, 0.1f, gapClose = 8)
        assertEquals(0, held.at(5, 5)); assertEquals(0, held.at(170, 100))
        for ((x, y) in listOf(43 to 43, 156 to 43, 43 to 156, 100 to 43, 156 to 80)) assertEquals("$x $y", 255, held.at(x, y))
        // Also from a tap right beside the line
        assertEquals(255, ArtFill.wand(b, 44, 100, 0.1f, gapClose = 8).at(100, 100))
    }

    @Test fun fillReachesUnderAntialiasedLines() {
        val b = layer()
        line(b, plain.copy(size = 6f), 100f, -10f, 103f, 210f, color = Color.BLACK)
        val sel = ArtFill.wand(b, 20, 100, 0.1f)
        assertTrue((90 until 105).any { sel.at(it, 100) in 1..254 })
        assertEquals(0, sel.at(180, 100))
    }

    @Test fun selectionOps() {
        val a = ArtSelection.rect(100, 100, RectF(10f, 10f, 50f, 50f))
        val b = ArtSelection.rect(100, 100, RectF(70f, 60f, 30f, 30f))
        assertEquals(Rect(10, 10, 50, 50), a.bounds)
        assertEquals(Rect(10, 10, 70, 60), a.combined(b, ArtSelectOp.ADD).bounds)
        assertEquals(Rect(30, 30, 50, 50), a.combined(b, ArtSelectOp.INTERSECT).bounds)
        assertEquals(0, a.combined(b, ArtSelectOp.SUBTRACT).at(40, 40))
        assertEquals(b, a.combined(b, ArtSelectOp.REPLACE))
        assertEquals(0, a.inverted().at(20, 20)); assertEquals(255, a.inverted().at(0, 0)); assertEquals(0, a.at(-1, 500))
        assertTrue(ArtSelection.all(20, 20).inverted().isEmpty)
        assertEquals(Rect(5, 5, 55, 55), a.grown(5).bounds)
        assertEquals(Rect(15, 15, 45, 45), a.grown(-5).bounds)
        assertTrue(a.grown(5).at(5, 5) == 0)
        val soft = a.feathered(8f)
        assertTrue(soft.at(30, 30) > 240 && soft.at(10, 30) in 90..165 && soft.at(5, 30) in 1..90)
        val e = ArtSelection.ellipse(100, 100, RectF(20f, 20f, 80f, 60f))
        assertEquals(255, e.at(50, 40)); assertEquals(0, e.at(21, 21))
        val l = ArtSelection.lasso(100, 100, floatArrayOf(10f, 10f, 90f, 10f, 10f, 90f))
        assertEquals(255, l.at(20, 20)); assertEquals(0, l.at(80, 80))
        val m = a.mapped(200, 200, ArtMatrix.move(7f, 0f) * ArtMatrix.scale(2f))
        assertEquals(255, m.at(67, 60)); assertEquals(0, m.at(20, 60)); assertEquals(0, m.at(112, 60))
        assertArrayEquals(a.mask, a.mapped(100, 100, ArtMatrix()).mask)
        assertArrayEquals(l.mask, ArtSelection.ofAlpha(l.toBitmap(Color.GREEN)).mask)
    }

    @Test fun outlineIsMerged() {
        val a = ArtSelection.rect(100, 100, RectF(10f, 20f, 50f, 60f))
        val o = a.outline()
        assertEquals(16, o.size)
        assertArrayEquals(floatArrayOf(10f, 20f, 50f, 20f, 10f, 60f, 50f, 60f, 10f, 20f, 10f, 60f, 50f, 20f, 50f, 60f), o, 0f)
        assertEquals(16, ArtSelection.all(30, 30).outline().size)
        assertEquals(0, ArtSelection.all(30, 30).inverted().outline().size)
    }

    @Test fun fillsAndAdjustments() {
        val b = layer()
        ArtFill.gradient(b, 0f, 0f, 200f, 0f, red, Color.BLUE, radial = false)
        assertTrue(Color.red(b.getPixel(2, 9)) > 245 && Color.blue(b.getPixel(197, 9)) > 245)
        ArtFill.gradient(b, 100f, 100f, 150f, 100f, Color.GREEN, Color.TRANSPARENT, radial = true)
        assertTrue(Color.green(b.getPixel(100, 100)) > 245); assertEquals(0, Color.green(b.getPixel(100, 10)))

        val c = mixed()
        val before = pixels(c)
        ArtFill.flip(c, true); ArtFill.flip(c, false); ArtFill.flip(c, true); ArtFill.flip(c, false)
        assertArrayEquals(before, pixels(c))

        val d = layer(red)
        val left = ArtSelection.rect(200, 200, RectF(0f, 0f, 100f, 200f))
        ArtFill.invert(d, left)
        assertEquals(Color.CYAN, ArtFill.pick(d, 50, 50)); assertEquals(red, ArtFill.pick(d, 150, 50)); assertEquals(0, ArtFill.pick(d, 999, 0))
        ArtFill.hsv(d, 120f, 0f, 0f)
        assertEquals(Color.GREEN, ArtFill.pick(d, 150, 50))
        ArtFill.replaceColor(d, Color.GREEN, Color.YELLOW, 0.1f)
        assertEquals(Color.YELLOW, ArtFill.pick(d, 150, 50)); assertEquals(Color.MAGENTA, ArtFill.pick(d, 50, 50))
        ArtFill.hsv(d, 0f, -1f, 0f)
        assertEquals(Color.WHITE, ArtFill.pick(d, 150, 50))
        ArtFill.clear(d, left)
        ArtFill.blur(d, 10f)
        assertTrue(Color.alpha(d.getPixel(100, 50)) in 100..160)
        assertTrue(pixels(d).all { it ushr 24 < 8 || Color.red(it) > 220 })
        ArtFill.fill(d, ArtSelection.all(200, 200), Color.BLACK, alphaLock = true)
        assertEquals(0, d.getPixel(2, 50))
    }

    @Test fun speed() {
        for (name in listOf("Round brush", "Watercolor", "Oil", "Chalk", "Spray", "Finger smudge", "Blur")) {
            val brush = ArtBrushes.presets.first { it.name == name }.copy(size = 60f)
            val b = layer(Color.LTGRAY, 1024)
            var millis = 0f
            repeat(3) {
                val from = System.nanoTime()
                val s = ArtStroke(b, brush, red)
                s.moveTo(100f, 512f)
                for (i in 1..120) s.lineTo(100f + i * 7f, 512f + 350f * sin(i / 8f))
                s.finish()
                millis = (System.nanoTime() - from) / 1e6f
            }
            println("ArtPaint speed: $name %.2f ms per event".format(millis / 120))
        }
        val big = layer(0, 2048)
        val from = System.nanoTime()
        ArtFill.wand(big, 5, 5, 0.1f, gapClose = 6)
        println("ArtPaint speed: wand 2048 %.0f ms".format((System.nanoTime() - from) / 1e6f))
    }
}
