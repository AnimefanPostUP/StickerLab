package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.*
import com.subspace.stickerlab.ui.common.withHue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Grab writes with motion and of earlier frames; Depth nodes on elements and the Depth output (CPU). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class GrabTimeDepthTest {
    private val n = 96
    private val frames = 12

    private fun fx(g: NodeGraph, params: Map<String, Float> = emptyMap(), colors: Map<String, Int> = emptyMap()) =
        Effect.create(EffectType.NODE_FX).copy(graph = g, params = params, colors = colors, blend = ModBlend.REPLACE, clip = false)

    private fun store(vararg p: Pair<String, Float>) =
        fx(NodeGraph(listOf(GNode("s", Grabs.STORE, ref = "G"), GNode("o", NodeLib.OUTPUT))), p.associate { "s." + it.first to it.second })

    private fun read(place: Int = 0) = fx(
        NodeGraph(listOf(GNode("r", Grabs.READ, ref = "G"), GNode("o", NodeLib.OUTPUT)), listOf(GLink("r", "color", "o", "color"))), mapOf("r.place" to place.toFloat()),
    )

    /** The Depth node as a gray picture over the whole layer. */
    private fun showDepth(of: Int) = fx(
        NodeGraph(listOf(GNode("d", NodeLib.DEPTH), GNode("o", NodeLib.OUTPUT)), listOf(GLink("d", "depth", "o", "color"))), mapOf("d.of" to of.toFloat()),
    )

    private fun el(id: String, x: Float = 0.4f, size: Float = 0.3f, mods: List<Effect> = emptyList(), motion: MotionSettings = MotionSettings(), visible: Boolean = true, depth: Float = 0f) = Element(
        id = id, kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()),
        transform = Transform(x = x, y = 0.5f, size = size, depth = depth), mods = mods, visible = visible, motion = motion,
    )

    private fun doc(vararg els: Element, camera: List<Effect> = emptyList(), fov: Float = 0f) =
        AnimDoc(version = Migration.VERSION, elements = els.toList(), output = OutputSettings(frames = frames))
            .let { d -> d.copy(camera = d.camera.copy(mods = camera, lens = if (fov > 0f) mapOf("fov" to fov) else emptyMap())) }

    private fun shot(d: AnimDoc, i: Int): Bitmap = FrameRenderer(n, allowGpu = false).render(ImageSource { null }, d, i, frames)
    private fun move(name: String) = MotionSettings().added(name)

    private fun box(b: Bitmap): List<Int> {
        var x0 = 999; var x1 = -1; var y0 = 999; var y1 = -1
        for (y in 0 until n) for (x in 0 until n) if (Color.alpha(b.getPixel(x, y)) > 100) { x0 = minOf(x0, x); x1 = maxOf(x1, x); y0 = minOf(y0, y); y1 = maxOf(y1, y) }
        return listOf(x0, x1, y0, y1)
    }

    private fun near(what: String, a: Bitmap, b: Bitmap, tol: Int = 1) {
        val p = box(a); val q = box(b)
        assertTrue("$what drawn $p", p[1] > 0)
        assertTrue("$what: $p, expected $q", p.indices.all { abs(p[it] - q[it]) <= tol })
    }

    @Test fun fittingKeepsTheMotion() {
        for (name in listOf("hover", "bounce")) {
            val src = el("a", mods = listOf(store()), motion = move(name), visible = false)
            fun tops(place: Int) = (0 until frames).map { box(shot(doc(src, el("r", 0.5f, 0.4f, listOf(read(place)))), it))[2] }.let { it.max() - it.min() }
            assertTrue("$name moves in the box: ${tops(1)}", tops(1) >= 5)
            assertTrue("$name held still: ${tops(2)}", tops(2) <= 2)
        }
        // at rest both are the same
        val still = el("a", mods = listOf(store()), visible = false)
        near("at rest", shot(doc(still, el("r", 0.5f, 0.4f, listOf(read(1)))), 0), shot(doc(still, el("r", 0.5f, 0.4f, listOf(read(2)))), 0))
    }

    @Test fun motionInDepthReachesAnotherElement() {
        val m = move("depthFloat").let { it.withFx("depthFloat", it.fx("depthFloat").copy(amount = 1f)) }
        val sizes = HashSet<Int>()
        for (i in listOf(0, 3, 6, 9)) {
            val real = shot(doc(el("a", motion = m, depth = 0.5f), el("r", 0.5f, 0.6f, listOf(fx(NodeGraph(listOf(GNode("c", "rgb"), GNode("o", NodeLib.OUTPUT)), listOf(GLink("c", "color", "o", "color"))), colors = mapOf("c.color" to 0)))), fov = 0.5f), i)
            for (below in listOf(0f, 1f)) near("frame $i below $below", shot(doc(el("a", mods = listOf(store("below" to below)), motion = m, visible = below == 1f, depth = 0.5f), el("r", 0.5f, 0.6f, listOf(read())), fov = 0.5f), i), real, 2)
            sizes += box(real).let { it[1] - it[0] }
        }
        assertTrue("it grows and shrinks: $sizes", sizes.max() - sizes.min() >= 3)
    }

    @Test fun theLastFrameIsTheOneBefore() {
        for (below in listOf(0f, 1f)) for (who in listOf("camera", "element")) {
            fun d(vararg p: Pair<String, Float>) = el("a", mods = listOf(store(*p, "below" to below)), motion = move("hover"), visible = false).let { a ->
                if (who == "camera") doc(a, camera = listOf(read())) else doc(a, el("r", 0.5f, 0.9f, listOf(read())))
            }
            for (i in listOf(0, 4)) for (back in listOf(1, 3)) {
                val a = shot(d("when" to 1f, "apart" to back.toFloat()), i); val b = shot(d(), Math.floorMod(i - back, frames))
                assertTrue("$who below $below frame $i, $back back", a.sameAs(b))
            }
        }
        // the camera's own picture, stored and read among its effects
        fun cam(on: Boolean) = doc(el("a", motion = move("hover")), camera = if (on) listOf(store("when" to 1f), read()) else emptyList())
        near("camera", shot(cam(true), 4), shot(cam(false), 3))
    }

    @Test fun allPreviousFramesAddUpAndFade() {
        fun d(vararg p: Pair<String, Float>) = doc(el("a", size = 0.2f, mods = listOf(store(*p)), motion = move("orbit"), visible = false), camera = listOf(read()))
        fun sum(b: Bitmap): Long { var s = 0L; for (y in 0 until n) for (x in 0 until n) s += Color.alpha(b.getPixel(x, y)); return s }
        val one = sum(shot(d(), 0)); val all = sum(shot(d("when" to 2f), 0))
        val some = sum(shot(d("when" to 2f, "apart" to 4f), 0)); val faded = sum(shot(d("when" to 2f, "fade" to 10f), 0))
        assertTrue("$one < $some < $all", one * 1.3 < some && some < all)
        assertTrue("$faded < $all", faded < all * 0.9)
    }

    /** An element that draws its own last frame under itself leaves echoes. */
    @Test fun theLastFrameEchoesItself() {
        val g = NodeGraph(
            listOf(GNode("r", Grabs.READ, ref = "G"), GNode("e", "element"), GNode("m", "alpha_over"), GNode("s", Grabs.STORE, ref = "G"), GNode("o", NodeLib.OUTPUT)),
            listOf(GLink("r", "color", "m", "bg"), GLink("e", "color", "m", "fg"), GLink("m", "color", "s", "image"), GLink("s", "image", "o", "color")),
        )
        fun count(p: Map<String, Float>): Int { val b = shot(doc(el("a", size = 0.2f, mods = listOf(fx(g, p)), motion = move("orbit"))), 5); var c = 0; for (y in 0 until n) for (x in 0 until n) if (Color.alpha(b.getPixel(x, y)) > 60) c++; return c }
        val alone = count(emptyMap()); val echo = count(mapOf("s.when" to 1f)); val all = count(mapOf("s.when" to 2f))
        assertTrue("$alone < $echo", echo > alone * 1.5); assertTrue("$alone < $all", all > alone * 1.5)
    }

    @Test fun anElementReadsTheScenesDepth() {
        val near = el("n", 0.25f, depth = -0.6f); val far = el("f", 0.75f, depth = 0.6f)
        fun at(of: Int, vararg order: Element) = shot(doc(*order), 0).let { b -> listOf(24, 72, 48).map { Color.red(b.getPixel(it, 48)) } }
        val eye = el("e", 0.5f, 0.1f, listOf(showDepth(0)))
        val (a, b, _) = at(0, near, far, eye)
        assertTrue("near $a < far $b < nothing", a < b - 30 && b < 250)
        // only what is below it: the far one lies above
        val e2 = el("e", 0.5f, 0.1f, listOf(showDepth(1)))
        val s = shot(doc(near, e2, far.copy(visible = true, mods = listOf(fx(NodeGraph(listOf(GNode("c", "rgb"), GNode("o", NodeLib.OUTPUT)), listOf(GLink("c", "color", "o", "color"))), colors = mapOf("c.color" to 0))))), 0)
        assertTrue(Color.red(s.getPixel(24, 48)) < 200); assertEquals(255, Color.red(s.getPixel(72, 48)))
        // the camera's view of the scene does not move what it sees
        val away = eye.copy(transform = eye.transform.copy(depth = 0.8f))
        val v = shot(doc(near, far, away, fov = 0.5f), 0)
        val real = shot(doc(near, far, away.copy(mods = emptyList()), fov = 0.5f), 0)
        var off = 0; var seen = 0
        for (y in 12 until 84) for (x in 12 until 84) { val on = Color.alpha(real.getPixel(x, y)) > 200; if (on) seen++; if (on && Color.red(v.getPixel(x, y)) > 250) off++ }
        assertTrue("$off of $seen off", seen > 100 && off < seen / 20)
    }

    @Test fun depthIsDrawnWithoutPixels() {
        // nothing visible: the Output is transparent; a wall of depth 0.2 over the whole frame, or the element's shape
        fun ghost(mask: Boolean, add: Boolean = false) = el("a", 0.3f, 0.3f, listOf(fx(
            NodeGraph(
                listOf(GNode("c", "rgb"), GNode("v", "value"), GNode("k", "value"), GNode("d", NodeLib.DEPTH_OUT), GNode("o", NodeLib.OUTPUT)),
                listOf(GLink("c", "color", "o", "color"), GLink("v", "value", "d", "depth")) + if (mask) listOf(GLink("k", "value", "d", "mask")) else emptyList(),
            ), mapOf("v.value" to 0.2f, "k.value" to 1f, "d.add" to if (add) 1f else 0f), mapOf("c.color" to 0),
        )))
        assertEquals("no pixels", -1, box(shot(doc(ghost(true)), 0))[1])
        fun depth(e: Element) = shot(doc(e, camera = listOf(showDepth(0))), 0)
        val wall = depth(ghost(true)); val shape = depth(ghost(false))
        assertEquals(51f, Color.red(wall.getPixel(80, 10)).toFloat(), 2f)
        assertEquals(51f, Color.red(shape.getPixel(29, 48)).toFloat(), 2f); assertEquals(255, Color.red(shape.getPixel(80, 10)))
        val plain = Color.red(depth(el("a", 0.3f, 0.3f)).getPixel(29, 48))
        assertEquals(plain - 0.3f * 255, Color.red(depth(ghost(false, add = true)).getPixel(29, 48)).toFloat(), 3f)
        // another element reads it too
        assertEquals(51f, Color.red(shot(doc(ghost(true), el("e", 0.5f, 0.1f, listOf(showDepth(0)))), 0).getPixel(80, 10)).toFloat(), 2f)
    }

    @Test fun theHueSliderKeepsTheShade() {
        fun hsv(c: Int) = FloatArray(3).also { Color.colorToHSV(c, it) }
        val c = withHue(0x80804040.toInt(), 120f)
        assertEquals(0x80, c ushr 24); assertEquals(120f, hsv(c)[0], 2f); assertEquals(hsv(0xFF804040.toInt())[1], hsv(c)[1], 0.02f)
        assertEquals(hsv(0xFF804040.toInt())[2], hsv(c)[2], 0.01f)
        // no color to turn
        assertEquals(Color.WHITE, withHue(Color.WHITE, 120f)); assertEquals(Color.BLACK, withHue(Color.BLACK, 120f)); assertEquals(Color.GRAY, withHue(Color.GRAY, 200f))
    }

    /** An effect that does not write depth is seen, but the depth picture shows its element without it; alone and over children. */
    @Test fun effectsThatWriteNoDepth() {
        val back = Element(id = "bg", kind = ElementKind.BACKGROUND, transform = Transform(depth = 1f), mods = listOf(Effect.create(EffectType.BACKGROUND)))
        val glow = Effect.create(EffectType.OUTLINE).copy(params = mapOf("width" to 0.6f))
        fun of(step: RenderStep, writes: Boolean?, camera: List<Effect>): Bitmap {
            val star = el("s", 0.5f, 0.4f, listOfNotNull(writes?.let { glow.copy(writesDepth = it, renderStep = step) }))
            return shot(doc(back, star, el("c", 0.5f, 0.15f).copy(parentId = "s"), camera = camera), 0)
        }
        val depth = listOf(showDepth(0))
        for (step in listOf(RenderStep.OWN, RenderStep.TOGETHER)) {
            assertTrue("$step: seen as before", of(step, true, emptyList()).sameAs(of(step, false, emptyList())))
            assertTrue("$step: it writes depth", !of(step, true, depth).sameAs(of(step, null, depth)))
            val a = of(step, false, depth); val b = of(step, null, depth)
            val off = (0 until n * n).filter { a.getPixel(it % n, it / n) != b.getPixel(it % n, it / n) }
            assertTrue("$step: not when off: ${off.size} px: " + off.take(6).map { "${it % n},${it / n} " + Integer.toHexString(a.getPixel(it % n, it / n)) + " for " + Integer.toHexString(b.getPixel(it % n, it / n)) }, off.isEmpty())
        }
    }
}
