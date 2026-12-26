package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Buffer write / read nodes: pictures kept from frame to frame, the loop run once before it is shown (CPU). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BuffersTest {
    private val n = 96
    private val frames = 8

    @Before fun fresh() = Buffers.clear()

    /** The element over a faded copy of what was there the frame before. */
    private val trail = NodeGraph(
        listOf(
            GNode("r", NodeLib.BUFFER_READ, ref = "B"), GNode("f", "math"), GNode("a", "set_alpha"), GNode("e", "element"),
            GNode("m", "alpha_over"), GNode("w", NodeLib.BUFFER_WRITE, ref = "B"), GNode("o", NodeLib.OUTPUT),
        ),
        listOf(
            GLink("r", "alpha", "f", "a"), GLink("r", "color", "a", "color"), GLink("f", "value", "a", "alpha"),
            GLink("a", "color", "m", "bg"), GLink("e", "color", "m", "fg"), GLink("m", "color", "w", "image"), GLink("w", "image", "o", "color"),
        ),
    )

    private fun fx(g: NodeGraph) = VisualMod.create(ModType.NODE_FX).copy(graph = g, blend = ModBlend.REPLACE, clip = false, params = mapOf("f.op" to 2f, "f.b" to 0.7f))

    private fun doc(mods: List<VisualMod>, camera: List<VisualMod> = emptyList()) = AnimDoc(
        version = Migration.VERSION, output = OutputSettings(frames = frames),
        elements = listOf(Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()),
            transform = Transform(x = 0.5f, y = 0.5f, size = 0.2f), mods = mods, motion = MotionSettings().added("orbit"))),
    ).let { d -> d.copy(camera = d.camera.copy(mods = camera)) }

    private fun shot(d: AnimDoc, i: Int, r: FrameRenderer = FrameRenderer(n, allowGpu = false)): Bitmap = r.render(StickerSource { null }, d, i, frames)
    private fun covered(b: Bitmap): Int { var c = 0; for (y in 0 until n) for (x in 0 until n) if (Color.alpha(b.getPixel(x, y)) > 40) c++; return c }
    private fun differ(a: Bitmap, b: Bitmap): Int {
        var c = 0
        for (y in 0 until n) for (x in 0 until n) if (abs(Color.alpha(a.getPixel(x, y)) - Color.alpha(b.getPixel(x, y))) > 8) c++
        return c
    }

    @Test fun aTrailStaysBehind() {
        val plain = covered(shot(doc(emptyList()), 3))
        val with = covered(shot(doc(listOf(fx(trail))), 3))
        assertTrue("$plain < $with", with > plain * 1.5)
        // the first frame starts with what the end of the loop left
        val first = covered(shot(doc(listOf(fx(trail))), 0))
        assertTrue("$plain < $first", first > plain * 1.5)
    }

    @Test fun theSameWhateverTheOrder() {
        val d = doc(listOf(fx(trail)))
        val inOrder = (0 until frames).map { shot(d, it) }
        Buffers.clear()
        for (i in listOf(5, 0, 7, 2)) assertTrue("frame $i", inOrder[i].sameAs(shot(d, i)))
    }

    @Test fun theLivePreviewDoesNotWait() {
        val d = doc(listOf(fx(trail)))
        val live = FrameRenderer(n, allowGpu = false).also { it.draftBuffers = true }
        val first = shot(d, 0, live)
        assertTrue(Buffers.draftDrawn)
        // nothing kept yet: just the element; playing on, the trail builds up
        assertTrue(differ(first, shot(doc(emptyList()), 0)) < 20)
        var last = first
        for (i in 1..3) last = shot(d, i, live)
        assertTrue(covered(last) > covered(first) * 1.5)
        // the passes run elsewhere: the preview takes them
        val done = shot(d, 3)
        assertTrue(done.sameAs(shot(d, 3, live)))
        assertTrue(!Buffers.draftDrawn)
    }

    @Test fun theCameraKeepsTheWholeScene() {
        val d = doc(emptyList(), camera = listOf(fx(trail)))
        val plain = covered(shot(doc(emptyList()), 3))
        val with = covered(shot(d, 3))
        assertTrue("$plain < $with", with > plain * 1.5)
    }

    @Test fun anotherElementReadsIt() {
        val write = NodeGraph(listOf(GNode("e", "element"), GNode("w", NodeLib.BUFFER_WRITE, ref = "B"), GNode("o", NodeLib.OUTPUT)), listOf(GLink("e", "color", "w", "image")))
        val read = NodeGraph(listOf(GNode("r", NodeLib.BUFFER_READ, ref = "B"), GNode("o", NodeLib.OUTPUT)), listOf(GLink("r", "color", "o", "color")))
        val source = doc(listOf(fx(write))).elements[0].copy(visible = false)
        val d = doc(listOf(fx(write))).copy(elements = listOf(source, source.copy(id = "b", visible = true, motion = MotionSettings(), transform = Transform(x = 0.5f, y = 0.5f, size = 0.9f), mods = listOf(fx(read)))))
        // the reader shows where the source was one frame earlier
        val was = shot(doc(emptyList()), 2)
        assertEquals(0, differ(shot(d, 3), was).let { if (it < 40) 0 else it })
    }

    private fun out(g: List<GNode>, l: List<GLink>) = NodeGraph(g + GNode("o", NodeLib.OUTPUT), l)

    @Test fun theTrailNodeDoesItInOne() {
        val g = out(listOf(GNode("t", NodeLib.TRAIL)), listOf(GLink("t", "color", "o", "color")))
        val m = VisualMod.create(ModType.NODE_FX).copy(graph = g, blend = ModBlend.REPLACE, clip = false)
        val plain = covered(shot(doc(emptyList()), 3))
        val with = covered(shot(doc(listOf(m)), 3))
        assertTrue("$plain < $with", with > plain * 1.5)
        // a copy of the element keeps its own: neither shows the other's trail
        val one = doc(listOf(m)).elements[0]
        val still = one.copy(id = "b", motion = MotionSettings(), transform = Transform(x = 0.15f, y = 0.15f, size = 0.1f))
        val both = doc(listOf(m)).copy(elements = listOf(one, still))
        val alone = doc(listOf(m)).copy(elements = listOf(still))
        val a = shot(both, 3); val b = shot(alone, 3)
        for (y in 0 until n / 4) for (x in 0 until n / 4) assertEquals(Color.alpha(b.getPixel(x, y)), Color.alpha(a.getPixel(x, y)))
    }

    @Test fun displacePushesTheImage() {
        // a plain red map: everything moves right by half of Strength
        val g = out(
            listOf(GNode("e", "element"), GNode("c", "rgb"), GNode("b", "bake"), GNode("d", NodeLib.DISPLACE)),
            listOf(GLink("e", "color", "d", "image"), GLink("c", "color", "b", "color"), GLink("b", "image", "d", "map"), GLink("d", "color", "o", "color")),
        )
        val m = VisualMod.create(ModType.NODE_FX).copy(
            graph = g, blend = ModBlend.REPLACE, clip = false, params = mapOf("d.x" to 0.25f, "d.y" to 0f), colors = mapOf("c.color" to 0xFFFF8080.toInt()),
        )
        fun left(bm: Bitmap): Int { for (x in 0 until n) for (y in 0 until n) if (Color.alpha(bm.getPixel(x, y)) > 128) return x; return n }
        val moved = left(shot(doc(listOf(m)), 0)) - left(shot(doc(emptyList()), 0))
        assertTrue("moved $moved", moved in 22..26)
    }

    @Test fun theElementTellsWhereItIsAndHowItMoves() {
        // the color says: red = x in the frame, green = how far it moved
        val g = out(
            listOf(GNode("i", ElementNow.INFO), GNode("mv", ElementNow.MOTION), GNode("sx", "separate_xyz"), GNode("c", "combine_color"), GNode("e", "element"), GNode("a", "set_alpha")),
            listOf(
                GLink("i", "position", "sx", "vector"), GLink("sx", "x", "c", "r"), GLink("mv", "speed", "c", "g"),
                GLink("c", "color", "a", "color"), GLink("e", "alpha", "a", "alpha"), GLink("a", "color", "o", "color"),
            ),
        )
        val m = VisualMod.create(ModType.NODE_FX).copy(graph = g, blend = ModBlend.REPLACE, clip = false)
        fun seen(bm: Bitmap): Pair<Float, Int> {
            var sx = 0L; var c = 0; var col = 0
            for (y in 0 until n) for (x in 0 until n) if (Color.alpha(bm.getPixel(x, y)) > 250) { sx += x; c++; col = bm.getPixel(x, y) }
            return sx / c.toFloat() / n to col
        }
        for (i in listOf(0, 2, 5)) {
            val (x, col) = seen(shot(doc(listOf(m)), i))
            assertEquals("x of frame $i", x, Color.red(col) / 255f, 0.06f)
            assertTrue("speed of frame $i: ${Color.green(col)}", Color.green(col) > 5)
        }
    }

    @Test fun thePassesTellHowFarAndStopWhenNotWanted() {
        val d = doc(listOf(fx(trail)))
        val seen = ArrayList<Float>()
        val stopping = FrameRenderer(n, allowGpu = false).also { it.buffersWatch = Buffers.Watch({ seen.size < 3 }, { p -> seen.add(p) }) }
        assertTrue(runCatching { shot(d, 0, stopping) }.exceptionOrNull() is java.util.concurrent.CancellationException)
        assertEquals(-1f, seen.last(), 0f)
        seen.clear()
        val r = FrameRenderer(n, allowGpu = false).also { it.buffersWatch = Buffers.Watch({ true }, { p -> seen.add(p) }) }
        shot(d, 0, r)
        assertTrue(seen.size > 2)
        assertTrue(seen.takeWhile { it >= 0f }.zipWithNext().all { (a, b) -> b > a })
    }

    @Test fun movingANodeKeepsTheBuffers() {
        val mod = fx(trail)
        shot(doc(listOf(mod)), 0)
        val moved = trail.copy(nodes = trail.nodes.map { it.copy(x = it.x + 40f, collapsed = true) })
        shot(doc(listOf(mod.copy(graph = moved))), 1, FrameRenderer(n, allowGpu = false).also { it.draftBuffers = true })
        assertTrue(!Buffers.draftDrawn)
    }

    private fun trailMod(vararg params: Pair<String, Float>) =
        VisualMod.create(ModType.NODE_FX).copy(id = "tm", graph = out(listOf(GNode("t", NodeLib.TRAIL)), listOf(GLink("t", "color", "o", "color"))), blend = ModBlend.REPLACE, clip = false, params = mapOf(*params))

    @Test fun theStackLooksAsTheNodes() {
        val sets = listOf(
            mapOf("t.keep" to 0.8f), mapOf("t.keep" to 0.9f, "t.run" to 1f), mapOf("t.keep" to 0.95f, "t.history" to 4f),
            mapOf("t.keep" to 0.85f, "t.move.x" to 0.1f, "t.move.y" to -0.15f, "t.turn" to 12f, "t.grow" to 0.06f),
        )
        for (set in sets) {
            val m = trailMod(*set.toList().toTypedArray())
            // a Buffer write beside it: the nodes themselves are run
            val slow = m.copy(graph = m.graph!!.copy(nodes = m.graph!!.nodes + GNode("w", NodeLib.BUFFER_WRITE, ref = "X")), params = m.params + ("w.history" to 1f))
            Buffers.clear()
            for (i in listOf(0, 3)) {
                val a = shot(doc(listOf(m)), i); val b = shot(doc(listOf(slow)), i)
                assertTrue("$set has a trail", covered(a) > covered(shot(doc(emptyList()), i)) * 1.2)
                assertTrue("$set frame $i: ${differ(a, b)} differ", differ(a, b) < n * n / 100)
            }
        }
    }

    @Test fun limitedRunsFewerFramesFromTheOneOnScreen() {
        fun run(vararg p: Pair<String, Float>): Pair<Int, List<Int>> {
            var steps = 0; val ready = ArrayList<Int>()
            val r = FrameRenderer(n, allowGpu = false).also { it.buffersWatch = Buffers.Watch({ true }, { f -> if (f >= 0f) steps++ }, { 5 }, { k -> ready += k }) }
            Buffers.clear(); shot(doc(listOf(trailMod(*p))), 5, r)
            return steps to ready
        }
        val (few, order) = run("t.history" to 3f)
        // the bar covers only what the first frame shown waits for
        assertEquals(3, few)
        assertEquals(listOf(5, 6, 7, 0, 1, 2, 3, 4), order)
        assertEquals(frames, run("t.run" to 1f, "t.history" to 3f).first)
        val one = ArrayList<Int>()
        val r = FrameRenderer(n, allowGpu = false).also { it.buffersWatch = Buffers.Watch({ true }, {}, { 5 }, { k -> one += k }, onlyFirst = true) }
        Buffers.clear(); shot(doc(listOf(trailMod("t.history" to 3f))), 5, r)
        assertEquals(listOf(5), one)
    }

    @Test fun aShortHistoryIsAShortTrail() {
        fun c(h: Float) = covered(shot(doc(listOf(trailMod("t.keep" to 0.95f, "t.history" to h))), 3))
        assertTrue(c(2f) < c(8f))
    }
}
