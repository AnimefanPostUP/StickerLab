package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.TreeBone
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Edge distance, Bone data, Particle system and Particle data ([DataNodes]) on the CPU. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class DataNodesTest {
    private val size = 128

    private fun near(want: Int, got: Int, tol: Int) = assertTrue("$got, wanted $want", kotlin.math.abs(want - got) <= tol)

    private fun square(): Bitmap {
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        Canvas(b).drawRect(20f, 20f, 108f, 108f, Paint().apply { color = Color.WHITE })
        return b
    }

    /** [node] (settings [props]) with its output [out] shown as gray, the element feeding its image. */
    private fun mod(node: GNode, out: String, props: Map<String, Float> = emptyMap(), params: Map<String, Float> = emptyMap()): Effect {
        val g = NodeGraph(
            listOf(GNode("e", "element"), node, GNode("o", NodeLib.OUTPUT)),
            listOf(GLink("e", "image", node.id, "image"), GLink(node.id, out, "o", "color")),
        )
        val all = props.mapKeys { NodeGraph.key(node.id, it.key) } + params.mapKeys { NodeGraph.key(node.id, it.key) }
        return Effect.create(EffectType.NODE_FX).copy(graph = g, params = all, colors = emptyMap())
    }

    private fun gray(m: Effect, ctx: (Bitmap) -> EffectContext = { EffectContext(size, size, 0.3f, 88f, BitmapLayer(it), PointF(64f, 64f), 44f, RectF(20f, 20f, 108f, 108f)) }): (Int, Int) -> Int {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        EffectRenderer(size, size).apply(listOf(m), ctx(square())).draw(Canvas(out), 0f, 0f, null)
        return { x, y -> Color.red(out.getPixel(x, y)) }
    }

    @Test fun edgeDistanceGrowsInward() {
        val px = gray(mod(GNode("x", DataNodes.EDGE), "ramp"))
        // range 0.2 × 88 = 17.6 px: the middle is far, 2 px in is near, outside is 0
        near(255, px(64, 64), 2)
        assertTrue("near the edge: ${px(22, 64)}", px(22, 64) in 5..70)
        assertTrue("further in is brighter", px(30, 64) > px(22, 64))
        assertEquals("outside counts as far", 255, px(8, 64))
    }

    @Test fun edgeDistanceOutsideAndSigned() {
        val outside = gray(mod(GNode("x", DataNodes.EDGE), "glow", mapOf("side" to 1f)))
        assertEquals(0, outside(64, 64))
        assertTrue("just outside glows: ${outside(16, 64)}", outside(16, 64) > 100)
        assertTrue(outside(16, 64) > outside(8, 64))
    }

    private fun bonePose(): BonePose {
        // one bone from the middle of the element to 0.25 of the frame to the right (joints are in frame units)
        val tb = TreeBone(Bone("b1", "j1", "j2"), Joint("j1", 0f, 0f), Joint("j2", 0.25f, 0f), -1)
        return BonePose(listOf(tb), Matrix().apply { setTranslate(64f, 64f) }, arrayOf(Matrix()), size.toFloat())
    }

    @Test fun boneDataLocatesTheBone() {
        val pose = bonePose()
        val ctx = { b: Bitmap -> EffectContext(size, size, 0.3f, 88f, BitmapLayer(b), PointF(64f, 64f), 44f, RectF(20f, 20f, 108f, 108f), boneSystem = { _, _, _, _ -> pose }) }
        val reach = gray(mod(GNode("x", DataNodes.BONE, ref = "b1"), "reach"), ctx)
        assertTrue("on the bone: ${reach(80, 64)}", reach(80, 64) > 240)
        assertEquals(0, reach(80, 108))
        val weight = gray(mod(GNode("x", DataNodes.BONE, ref = "b1"), "weight"), ctx)
        assertTrue("the bone carries its own pixels more than the ones behind its root: ${weight(80, 64)} / ${weight(24, 64)}", weight(80, 64) > weight(24, 64))
        // no bone system: everything reads zero
        val none = gray(mod(GNode("x", DataNodes.BONE, ref = "b1"), "reach"))
        assertEquals(0, none(80, 64))
    }

    @Test fun boneBendAndStretch() {
        val tb = TreeBone(Bone("b1", "j1", "j2"), Joint("j1", 0f, 0f), Joint("j2", 0.25f, 0f), -1)
        // turned a quarter round about its root: Bend 90 degrees
        val pose = BonePose(listOf(tb), Matrix().apply { setTranslate(64f, 64f) }, arrayOf(Matrix().apply { setRotate(90f) }), size.toFloat())
        val ctx = { b: Bitmap -> EffectContext(size, size, 0.3f, 88f, BitmapLayer(b), PointF(64f, 64f), 44f, RectF(20f, 20f, 108f, 108f), boneSystem = { _, _, _, _ -> pose }) }
        // Bend / 360 would need a Math node: read Angle 90 (pointing down) through Output's gray, 0..1 clamps, so use Stretch (0 here)
        val stretch = gray(mod(GNode("x", DataNodes.BONE, ref = "b1"), "stretch"), ctx)
        assertEquals(0, stretch(64, 64))
        val reach = gray(mod(GNode("x", DataNodes.BONE, ref = "b1"), "reach"), ctx)
        assertTrue("the turned bone now points down: ${reach(64, 80)}", reach(64, 80) > 240)
        assertEquals(0, reach(80, 64))
    }

    private fun system(vararg p: PlacedParticle) = ParticleView(64f, 64f, 0f, 1f, 10, p.toList())

    @Test fun particleDataReadsOneParticle() {
        val view = system(
            PlacedParticle(3, 80f, 64f, 8.8f, 0f, 0.5f, Color.WHITE, 0.6f, 0.1f, 0f),
            PlacedParticle(7, 40f, 90f, 4.4f, 0f, 1f, Color.WHITE, 0.2f, 0.4f, 0f),
        )
        val ctx = { b: Bitmap -> EffectContext(size, size, 0.3f, 88f, BitmapLayer(b), PointF(64f, 64f), 44f, RectF(20f, 20f, 108f, 108f), particles = { id, _ -> if (id == "ps") view else null }) }
        fun mk(out: String, props: Map<String, Float> = emptyMap()) = gray(mod(GNode("x", DataNodes.PART, ref = "ps"), out, props), ctx)(10, 10)
        near(153, mk("age"), 2)               // the first live particle
        assertEquals(255, mk("valid"))
        near(51, mk("age", mapOf("number" to 1f)), 2)    // the second live one
        assertEquals(0, mk("valid", mapOf("number" to 2f)))     // there is no third
        near(51, mk("age", mapOf("number" to 7f, "alive" to 0f)), 2)   // slot 7
        near(26, mk("size"), 2)               // 8.8 px of 88 = 0.1
    }

    @Test fun particleSystemFindsTheNearest() {
        val view = system(PlacedParticle(0, 64f, 64f, 8.8f, 0f, 1f, Color.WHITE, 0.5f, 0f, 0f))
        val ctx = { b: Bitmap -> EffectContext(size, size, 0.3f, 88f, BitmapLayer(b), PointF(64f, 64f), 44f, RectF(20f, 20f, 108f, 108f), particles = { _, _ -> view }) }
        val glow = gray(mod(GNode("x", DataNodes.PSYS, ref = "ps"), "glow"), ctx)
        near(255, glow(64, 64), 2)
        assertTrue("fades with distance: ${glow(64, 74)} ${glow(64, 100)}", glow(64, 74) > glow(64, 80) && glow(64, 80) > 0 && glow(64, 110) == 0)
        val dist = gray(mod(GNode("x", DataNodes.PSYS, ref = "ps"), "distance"), ctx)
        near(0, dist(64, 64), 3)
        assertTrue(dist(64, 94) > 50)
    }
}
