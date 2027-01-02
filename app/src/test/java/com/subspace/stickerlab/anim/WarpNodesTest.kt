@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Stretch & speed, and the effects by it: what bones do to the picture, place by place. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class WarpNodesTest {
    private val n = 128
    private val box = RectF(20f, 20f, 108f, 108f)

    /** One bone from the middle to the right that carries the right half: [m] now, [b] a moment ago. */
    private fun ctx(m: Matrix, b: Matrix = m, pic: Bitmap = square()): EffectContext {
        val tb = TreeBone(Bone("b1", "j1", "j2"), Joint("j1", 0f, 0f), Joint("j2", 0.25f, 0f), -1)
        val skin = Skin { x, _, out -> val w = (x / 30f + 0.5f).coerceIn(0f, 1f); out[0] = w; out[1] = 1f - w }
        fun pose(k: Matrix) = BonePose(listOf(tb), Matrix().apply { setTranslate(64f, 64f) }, arrayOf(k), n.toFloat(), skin)
        return EffectContext(n, n, 0.3f, 88f, BitmapLayer(pic), PointF(64f, 64f), 44f, box, boneSystem = { _, _, _, _ -> pose(m) }, boneSystemAt = { _, _, _, _, _ -> pose(b) })
    }
    private fun moved(x: Float, y: Float) = Matrix().apply { setTranslate(x, y) }
    private fun square() = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).also { Canvas(it).drawRect(box, Paint().apply { shader = LinearGradient(20f, 20f, 30f, 30f, Color.RED, Color.CYAN, Shader.TileMode.MIRROR) }) }
    private fun draw(m: Effect, c: EffectContext): IntArray {
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        EffectRenderer(n, n).apply(listOf(m), c).draw(Canvas(out), 0f, 0f, null)
        return IntArray(n * n).also { out.getPixels(it, 0, n, 0, 0, n, n) }
    }
    private fun data(out: String, c: EffectContext, params: Map<String, Float> = emptyMap()): (Int, Int) -> Int {
        val g = NodeGraph(listOf(GNode("x", WarpNodes.DATA), GNode("o", NodeLib.OUTPUT)), listOf(GLink("x", out, "o", "color")))
        val px = draw(Effect.create(EffectType.NODE_FX).copy(graph = g, params = params.mapKeys { "x." + it.key }, colors = emptyMap()), c)
        return { x, y -> Color.red(px[y * n + x]) }
    }

    @Test fun speedIsWhereItMoves() {
        // the right side went up by 22 px of 88 (0.25), the left side stays
        val s = data("speed", ctx(moved(0f, -22f), moved(0f, 0f)))
        assertEquals(0.25f * 255, s(104, 60).toFloat(), 5f); assertTrue("${s(30, 64)}", s(30, 64) < 4)
        assertEquals(s(104, 60), data("topspeed", ctx(moved(0f, -22f), moved(0f, 0f)))(5, 5), )
        // held still: none, however it is bent
        assertEquals(0, data("speed", ctx(moved(0f, -22f)))(104, 60))
        assertEquals(0, data("speed", ctx(moved(0f, -22f), moved(0f, 0f)), mapOf("posed" to 0f))(104, 60))
    }

    @Test fun stretchAndSqueezeAreWhereTheyAre() {
        // pulled to the right, 12 px more over the 30 px in the middle: 0.4 longer there
        val pulled = ctx(moved(12f, 0f))
        assertEquals(0.39f * 255, data("stretch", pulled, mapOf("posed" to 1f))(64, 64).toFloat(), 20f)
        assertTrue(data("stretch", pulled)(28, 64) < 8); assertEquals(0, data("squeeze", pulled)(64, 64))
        val pressed = ctx(moved(-12f, 0f))
        assertEquals(0.39f * 255, data("squeeze", pressed, mapOf("posed" to 1f))(64, 64).toFloat(), 20f)
        assertEquals(0, data("stretch", pressed)(64, 64))
        // turned as a whole nothing is stretched
        val turned = BonePose(listOf(TreeBone(Bone("b", "1", "2"), Joint("1", 0f, 0f), Joint("2", 0.2f, 0f), -1)), moved(64f, 64f), arrayOf(Matrix().apply { setRotate(40f) }), n.toFloat(), { _, _, o -> o[0] = 1f; o[1] = 0f })
        val c = EffectContext(n, n, 0.3f, 88f, BitmapLayer(square()), PointF(64f, 64f), 44f, box, boneSystem = { _, _, _, _ -> turned }, boneSystemAt = { _, _, _, _, _ -> turned })
        assertTrue(data("topstretch", c)(1, 1) < 6); assertTrue(data("topsqueeze", c)(1, 1) < 6)
    }

    @Test fun everyEffectWorksThereAndLeavesTheRest() {
        for (type in WarpFx.TYPES) {
            val m = Effect.create(type)
            val still = draw(m, ctx(moved(0f, 0f))); val plain = IntArray(n * n).also { square().getPixels(it, 0, n, 0, 0, n, n) }
            for (i in still.indices) for (sh in intArrayOf(0, 8, 16, 24)) assertTrue("$type changes a still picture at $i", kotlin.math.abs((still[i] ushr sh and 255) - (plain[i] ushr sh and 255)) <= 3)
            val c = when (type) { EffectType.STRAIN_WRINKLES -> ctx(moved(-25f, 0f)); EffectType.STRAIN_COLORS, EffectType.STRAIN_TEAR -> ctx(moved(25f, 0f)); else -> ctx(moved(8f, -20f), moved(0f, 0f)) }
            val px = draw(m, c)
            assertTrue("$type does nothing", px.indices.count { px[it] != still[it] } > 200)
        }
    }

    @Test fun inAWholeScene() {
        // an effect before the Bones, after them, and without them
        val sys = BoneSystem(listOf(Joint("a", 0f, 0.3f), Joint("b", 0f, -0.3f)), listOf(Bone("1", "a", "b")))
        fun posed(vararg t: EffectType) = SourceNodes.resolve(AnimDoc(elements = listOf(Element(id = "e", kind = ElementKind.SHAPE, boneSystem = sys, mods = t.map { Effect.create(it) })))).elements[0].mods.first { it.type == EffectType.MOVE_GLOW }.params[WarpNodes.POSED]
        assertEquals(1f, posed(EffectType.MOVE_GLOW, EffectType.BEND)); assertEquals(2f, posed(EffectType.BEND, EffectType.MOVE_GLOW)); assertEquals(0f, posed(EffectType.MOVE_GLOW))
        val d = AnimDoc(elements = listOf(Element(id = "e", kind = ElementKind.SHAPE, boneSystem = sys, motion = MotionSettings(on = true, orbit = Fx(true, 0.6f, 2, 1f)), mods = listOf(Effect.create(EffectType.BEND), Effect.create(EffectType.MOVE_GLOW)))))
        fun px(x: AnimDoc): IntArray { val b = FrameRenderer(n, allowGpu = false).render(ImageSource { null }, x, 5); return IntArray(n * n).also { b.getPixels(it, 0, n, 0, 0, n, n) } }
        val a = px(d); val b = px(d.updateElement("e") { it.copy(mods = it.mods.take(1)) })
        assertTrue(a.indices.count { a[it] != b[it] } > 300)
        assertArrayEquals(a, px(d))
    }
}
