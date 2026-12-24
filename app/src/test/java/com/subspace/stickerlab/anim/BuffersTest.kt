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
}
