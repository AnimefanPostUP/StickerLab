package com.subspace.stickerlab.art

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.anim.FrameRenderer
import com.subspace.stickerlab.anim.ShapePictures
import com.subspace.stickerlab.anim.LoopPeriod
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.VisualMod
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** The drawing of a Shape Builder document, and how it gets into the scene. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ArtRenderTest {
    private val red = Color.RED; private val blue = Color.BLUE
    private fun style(c: Int) = ArtStyle(fill = ArtPaint(color = c))
    private fun rect(x: Float, y: Float, w: Float, h: Float, c: Int, id: String = ArtIds.new()) =
        ArtNode(id = id, kind = ArtKind.SHAPE, shape = ArtShape(ArtShapeKind.RECT, w, h, mapOf("corner" to 0f)), style = style(c), place = ArtPlace(x, y))
    private fun doc(vararg n: ArtNode, p: ArtParallax = ArtParallax()) = ArtDoc(w = 100, h = 100, nodes = n.toList(), parallax = p)
    private fun draw(d: ArtDoc, r: ArtRenderer = ArtRenderer(), t: Float = 0f, live: Set<String> = emptySet(), moves: Boolean = false) = r.render(d, ArtRenderer.Shot(1f, t, live = live, moves = moves))
    private fun near(want: Int, got: Int, by: Int = 4) {
        val ok = listOf(24, 16, 8, 0).all { abs((want ushr it and 255) - (got ushr it and 255)) <= by }
        assertTrue("wanted %08x, got %08x".format(want, got), ok)
    }
    private fun worst(a: Bitmap, b: Bitmap): Int {
        assertEquals(a.width, b.width); assertEquals(a.height, b.height)
        val x = IntArray(a.width * a.height); val y = IntArray(x.size)
        a.getPixels(x, 0, a.width, 0, 0, a.width, a.height); b.getPixels(y, 0, a.width, 0, 0, a.width, a.height)
        return x.indices.maxOf { i -> listOf(24, 16, 8, 0).maxOf { abs((x[i] ushr it and 255) - (y[i] ushr it and 255)) } }
    }
    private fun pixels(c: Int, w: Int, h: Int, x: Float = 0f, y: Float = 0f): ArtPixels {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(c) }
        return ArtPixels(x, y, w, h, png = ArtPixelStore.encode(b))
    }

    @Test fun laterPartsLieInFrontAndBlend() {
        val b = draw(doc(rect(50f, 50f, 100f, 100f, red), rect(75f, 50f, 50f, 100f, blue)))
        near(red, b.getPixel(20, 50)); near(blue, b.getPixel(80, 50))
        val m = draw(doc(rect(50f, 50f, 100f, 100f, Color.YELLOW), rect(75f, 50f, 50f, 100f, Color.CYAN).copy(blend = ArtBlend.MULTIPLY)))
        near(Color.GREEN, m.getPixel(80, 50))
        val half = draw(doc(rect(50f, 50f, 100f, 100f, red).copy(opacity = 0.5f)))
        near(0x80FF0000.toInt(), half.getPixel(50, 50))
        assertEquals(0, draw(doc(rect(50f, 50f, 100f, 100f, red).copy(visible = false))).getPixel(50, 50))
    }

    @Test fun clippedPartsOnlyShowOnThePartBelow() {
        val base = rect(30f, 50f, 60f, 100f, red)
        for (blend in listOf(ArtBlend.NORMAL, ArtBlend.MULTIPLY)) {
            val b = draw(doc(base, rect(50f, 50f, 100f, 40f, blue).copy(clip = true, blend = blend)))
            near(if (blend == ArtBlend.NORMAL) blue else Color.BLACK, b.getPixel(30, 50))
            near(red, b.getPixel(30, 10))
            assertEquals("nothing beside the base", 0, b.getPixel(80, 50))
        }
    }

    @Test fun masksHideAndInvertAndMoveAlong() {
        val mask = ArtMask(pixels(-1, 50, 100), ArtPlace(50f, 50f))
        val n = rect(50f, 50f, 100f, 100f, red).copy(mask = mask)
        val b = draw(doc(n))
        near(red, b.getPixel(20, 50)); assertEquals(0, b.getPixel(80, 50))
        val inv = draw(doc(n.copy(mask = mask.copy(invert = true))))
        assertEquals(0, inv.getPixel(20, 50)); near(red, inv.getPixel(80, 50))
        near(red, draw(doc(n.copy(mask = mask.copy(on = false)))).getPixel(80, 50))
        // the part moved 20 to the right: its mask goes with it
        val moved = draw(doc(n.copy(place = ArtPlace(70f, 50f))))
        assertEquals(0, moved.getPixel(10, 50)); near(red, moved.getPixel(65, 50)); assertEquals(0, moved.getPixel(75, 50))
    }

    @Test fun groupsPlaceFadeAndCombine() {
        val kids = listOf(rect(0f, 0f, 60f, 60f, red), rect(0f, 0f, 20f, 20f, blue))
        val g = ArtNode(kind = ArtKind.GROUP, children = kids, place = ArtPlace(50f, 50f), opacity = 0.5f)
        val b = draw(doc(g))
        // the group fades as one: nothing shines through its front part
        near(0x800000FF.toInt(), b.getPixel(50, 50)); near(0x80FF0000.toInt(), b.getPixel(25, 50))
        val cut = draw(doc(g.copy(opacity = 1f, combine = true, style = style(Color.GREEN), children = listOf(kids[0], kids[1].copy(op = ArtOp.SUBTRACT)))))
        assertEquals("cut out", 0, cut.getPixel(50, 50)); near(Color.GREEN, cut.getPixel(25, 50))
    }

    @Test fun keptPicturesLookTheSameAsDrawnAnew() {
        val fx = VisualMod(id = "f", type = ModType.OUTLINE)
        val a = rect(30f, 40f, 40f, 40f, red, "a"); val b = rect(60f, 60f, 40f, 40f, blue, "b").copy(blend = ArtBlend.SCREEN, opacity = 0.7f)
        val c = rect(50f, 30f, 20f, 20f, Color.GREEN, "c").copy(fx = listOf(fx))
        val d = ArtNode(id = "d", kind = ArtKind.PIXELS, pixels = pixels(0x80FFFFFF.toInt(), 30, 30, 5f, 60f))
        val doc = doc(a, b, c, d)
        val r = ArtRenderer()
        val first = draw(doc, r)
        assertEquals(0, worst(first, draw(doc, r)))
        // one part being painted on: the rest comes from kept pictures (rounding of see-through colors aside)
        assertTrue(worst(first, draw(doc, r, live = setOf("d"))) <= 3)
        // a changed part shows at once
        val moved = doc.copy(nodes = listOf(a.copy(place = ArtPlace(80f, 10f)), b, c, d))
        assertEquals(0, worst(draw(moved), draw(moved, r)))
    }

    @Test fun effectsWorkOnOnePartOnly() {
        val fx = VisualMod(id = "f", type = ModType.OUTLINE)
        val a = rect(30f, 50f, 20f, 20f, red); val b = rect(70f, 50f, 20f, 20f, blue)
        val without = draw(doc(a, b)); val with = draw(doc(a.copy(fx = listOf(fx)), b))
        assertTrue("something around the first part", (15..45).any { x -> without.getPixel(x, 50) != with.getPixel(x, 50) } )
        for (x in 58..99) near(without.getPixel(x, 50), with.getPixel(x, 50))
        assertEquals("switched off", 0, worst(without, draw(doc(a.copy(fx = listOf(fx), fxOn = false), b))))
    }

    @Test fun depthShiftsPartsAgainstEachOther() {
        val far = rect(50f, 25f, 20f, 20f, red).copy(depth = 1f); val near = rect(50f, 75f, 20f, 20f, blue).copy(depth = -1f)
        val level = rect(50f, 50f, 10f, 10f, Color.GREEN)
        val p = ArtParallax(amount = 0.2f, viewX = 1f)
        fun middle(b: Bitmap, y: Int) = (0..99).filter { b.getPixel(it, y) ushr 24 > 128 }.average()
        val rest = draw(doc(far, level, near)); val side = draw(doc(far, level, near, p = p))
        assertEquals(middle(rest, 50), middle(side, 50), 0.5)
        val f = middle(side, 25) - middle(rest, 25); val n = middle(side, 75) - middle(rest, 75)
        assertEquals(20.0, abs(f), 1.0); assertEquals(-f, n, 1.0)
        // the same while it is moving, when each part comes from its own kept picture
        assertTrue(worst(side, draw(doc(far, level, near, p = p), moves = true)) <= 2)
        assertEquals(0, worst(rest, draw(doc(far, level, near, p = p.copy(on = false)))))
    }

    private fun scene(el: Element) = AnimDoc(version = Migration.VERSION, elements = listOf(el))
    private fun frame(el: Element, t: Float = 0f, size: Int = 160): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        FrameRenderer(size, allowGpu = false).render(com.subspace.stickerlab.anim.StickerSource { null }, scene(el), t, out)
        return out
    }

    @Test fun aConvertedShapeLooksAsBefore() {
        for (kind in 0..12) for (extra in listOf(emptyMap<String, Float>(), mapOf("stroke" to 0.4f, "rotate" to 30f, "aspect" to 0.4f))) {
            val el = Element(id = "s", name = "S", kind = ElementKind.SHAPE, shape = mapOf("shape" to kind.toFloat()) + extra, transform = Transform(x = 0.45f, y = 0.55f, size = 0.6f, rotation = 20f))
            val a = frame(el); val b = frame(ArtElements.withDrawing(el))
            var off = 0; var ink = 0
            for (y in 0 until a.height) for (x in 0 until a.width) {
                val p = a.getPixel(x, y) ushr 24; val q = b.getPixel(x, y) ushr 24
                if (p > 128) ink++
                if (abs(p - q) > 128) off++
            }
            assertTrue("shape $kind $extra: something is drawn", ink > 100)
            assertTrue("shape $kind $extra: $off of $ink pixels differ", off < ink * 0.05)
        }
    }

    @Test fun anotherCanvasDoesNotMoveTheParts() {
        val el = Element(id = "s", name = "S", kind = ElementKind.SHAPE, shape = mapOf("shape" to 3f), transform = Transform(x = 0.4f, size = 0.5f, rotation = 35f, flipX = true, scaleX = 1.3f))
        val with = ArtElements.withDrawing(el)
        val d = with.art!!
        val cut = d.copy(x = d.x - 100f, y = d.y + 40f, w = d.w + 60, h = d.h - 80)
        val a = frame(with); val b = frame(ArtElements.put(with, cut))
        var off = 0
        for (y in 0 until a.height) for (x in 0 until a.width) if (abs((a.getPixel(x, y) ushr 24) - (b.getPixel(x, y) ushr 24)) > 160) off++
        assertTrue("$off pixels differ", off < 40)
        // and back to the plain shape
        val plain = ArtElements.plain(ArtElements.put(with, cut))
        assertEquals(null, plain.art)
        assertEquals(el.transform.size, plain.transform.size, 1e-3f); assertEquals(el.transform.x, plain.transform.x, 1e-3f); assertEquals(el.transform.y, plain.transform.y, 1e-3f)
    }

    @Test fun stillDrawingsAreOnePictureMovingOnesOnePerMoment() {
        val still = doc(rect(50f, 50f, 40f, 40f, red))
        assertSame(ArtPictures.get(still, 64, 0f) { null }, ArtPictures.get(still, 64, 0.5f) { null })
        assertFalse(ArtPictures.changes(still))
        val sway = doc(rect(50f, 50f, 40f, 40f, red).copy(depth = 1f), p = ArtParallax(sway = ArtSway.SIDE, amount = 0.3f))
        assertTrue(ArtPictures.changes(sway))
        val a = ArtPictures.get(sway, 100, 0f) { null }!!.sticker; val b = ArtPictures.get(sway, 100, 0.25f) { null }!!.sticker
        assertTrue(worst(a, b) > 100)
        // the loop closes
        assertEquals(0, worst(a, ArtPictures.get(sway, 100, 1f) { null }!!.sticker).coerceAtMost(1) / 2)
        val el = Element(id = "s", kind = ElementKind.SHAPE, art = sway)
        assertTrue("the scene moves with it", worst(frame(el, 0f), frame(el, 0.25f)) > 100)
        assertEquals("the scene stands still", 0, worst(frame(el.copy(art = still), 0f), frame(el.copy(art = still), 0.25f)))
    }

    @Test fun drawingsAreSavedWithTheirElement() {
        val d = doc(rect(50f, 50f, 40f, 40f, red).copy(mask = ArtMask(pixels(-1, 10, 10)), fx = listOf(VisualMod(id = "f", type = ModType.OUTLINE))), ArtNode(kind = ArtKind.PIXELS, pixels = pixels(blue, 20, 20)))
        val el = Element(id = "s", kind = ElementKind.SHAPE, art = d)
        val json = Json { ignoreUnknownKeys = true }
        val back = json.decodeFromString<AnimDoc>(json.encodeToString(scene(el)))
        assertEquals(scene(el), back)
        assertNotNull(back.elements.first().art)
        assertEquals(0, worst(draw(d), draw(back.elements.first().art!!)))
        // projects from before have none
        assertEquals(null, json.decodeFromString<Element>("""{"id":"x"}""").art)
    }

    @Test fun treeEditing() {
        val a = rect(0f, 0f, 1f, 1f, red, "a"); val b = rect(0f, 0f, 1f, 1f, red, "b"); val g = ArtNode(id = "g", children = listOf(b))
        val d = doc(a, g)
        assertEquals(listOf("g", "b", "a"), ArtTree.rows(d).map { it.node.id })
        assertEquals(listOf("g"), ArtTree.move(d, "a", "g", ArtTree.Drop.INTO).nodes.map { it.id })
        assertEquals(d, ArtTree.move(d, "g", "b", ArtTree.Drop.INTO))
        assertEquals(listOf("g", "a"), ArtTree.move(d, "a", "g", ArtTree.Drop.ABOVE).nodes.map { it.id })
        assertEquals(listOf("a", "b"), ArtTree.ungroup(d, "g").nodes.map { it.id })
        val m = ArtMatrix.of(ArtPlace(10f, -4f, 2f, -0.5f, 33f))
        val p = ArtMatrix.place(m); val again = ArtMatrix.of(p)
        assertEquals(m.x(3f, 5f), again.x(3f, 5f), 1e-3f); assertEquals(m.y(3f, 5f), again.y(3f, 5f), 1e-3f)
        val i = m.inverse()!!
        assertEquals(3f, i.x(m.x(3f, 5f), m.y(3f, 5f)), 1e-3f)
    }
}
