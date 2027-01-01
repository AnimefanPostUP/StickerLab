package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.LivePose
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.ShapeSpecs
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Bones: stretch, painted weights, live physics, elements on bones and drawing an element alone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BonesTest {
    private val chain = BoneSystem(
        joints = listOf(Joint("a", 0f, 0f), Joint("b", 0.2f, 0f), Joint("c", 0.4f, 0f)),
        bones = listOf(Bone("1", "a", "b", stiffness = 0.2f, spring = 0.6f, stretch = 1f), Bone("2", "b", "c", stiffness = 0.2f, spring = 0.6f)),
    )

    private fun map(m: Matrix, x: Float, y: Float) = FloatArray(2).also { it[0] = x; it[1] = y; m.mapPoints(it) }

    @Test
    fun stretchCarriesChildrenToTheTipWithoutShearing() {
        val tree = chain.tree()
        val s = 100f
        val pose = Jiggle.pose(tree, floatArrayOf(0f, 0f), s, floatArrayOf(0.5f, 0f))
        // the first bone's tip moves out by half its length, the child's root with it
        assertEquals(30f, map(pose[0], 20f, 0f)[0], 1e-3f)
        assertEquals(30f, map(pose[1], 20f, 0f)[0], 1e-3f)
        // the child itself keeps its length (not stretched by its parent)
        val tip = map(pose[1], 40f, 0f)
        assertEquals(50f, tip[0], 1e-3f)
        // turned children stay square: a turn of 90° on the child keeps its length too
        val turned = Jiggle.pose(tree, floatArrayOf(0f, 90f), s, floatArrayOf(0.5f, 0f))
        val q = map(turned[1], 40f, 0f)
        assertEquals(30f, q[0], 1e-3f)
        assertEquals(20f, q[1], 1e-3f)
        // without stretch: as before (each bone turned on top of its parent)
        val plain = Jiggle.pose(tree, floatArrayOf(30f, 0f), s)
        val old = Matrix().apply { setRotate(30f, 0f, 0f) }
        val a = map(plain[1], 40f, 0f); val b = map(old, 40f, 0f)
        assertEquals(b[0], a[0], 1e-3f); assertEquals(b[1], a[1], 1e-3f)
    }

    @Test
    fun solvedStretchOnlyWherePaintedAndLoops() {
        val tree = chain.tree()
        val worlds = List(Jiggle.N) { k -> Matrix().apply { setTranslate(60f * kotlin.math.sin(2 * Math.PI * 2 * k / Jiggle.N).toFloat(), 0f) } }
        val sol = Jiggle.solveFull(tree, worlds, 100f, 1f, 0f, 0f)
        assertTrue("the stretchy bone stretches", sol.stretch[0].any { abs(it) > 0.01f })
        assertTrue("the other one does not", sol.stretch[1].all { it == 0f })
        assertTrue(sol.stretch[0].all { abs(it) <= 0.6f })
        // the angles are the same as before
        val angles = Jiggle.solve(tree, worlds, 100f, 1f, 0f, 0f)
        for (i in angles.indices) for (k in angles[i].indices) assertEquals(angles[i][k], sol.angles[i][k], 1e-5f)
    }

    @Test
    fun livePhysicsSwingsAndSettles() {
        val tree = chain.tree()
        val live = Jiggle.Live(tree, 100f).apply { setWorld(Matrix()) }
        // pushed up hard for a moment: the horizontal chain bends
        repeat(10) { live.step(0.01, 0.0, -2e5, 0f, 0f) }
        assertTrue(live.moving)
        assertTrue(live.angles(1f, null).any { abs(it) > 1f })
        // then left alone: it settles
        repeat(4000) { live.step(0.01, 0.0, 0.0, 0f, 0f) }
        assertFalse(live.moving)
        assertTrue(live.angles(1f, null).all { abs(it) < 0.5f })
    }

    @Test
    fun weightsFromAutoAddUpAndPaintingMovesShares() {
        val m = Weights.fromAuto(chain, -0.1f, -0.2f, 0.5f, 0.2f, 0.5f, res = 16)
        assertEquals(listOf("", "1", "2"), m.channels)
        val f = Weights.decode(m).copyOf()
        for (cell in 0 until 16 * 16) {
            var sum = 0f
            for (c in 0 until 3) sum += f[cell * 3 + c]
            assertEquals(1f, sum, 0.02f)
        }
        // the cell at the end of the chain mostly belongs to bone 2
        fun cellAt(x: Float, y: Float): Int {
            val cx = ((x - m.x0) / (m.x1 - m.x0) * 16).toInt(); val cy = ((y - m.y0) / (m.y1 - m.y0) * 16).toInt()
            return (cy * 16 + cx) * 3
        }
        val tip = cellAt(0.38f, 0f)
        assertTrue(f[tip + 2] > f[tip + 1])
        // painting bone 1 up there: bone 1 gains, the rest gives way, still adding up to 1
        val before1 = f[tip + 1]
        repeat(8) { Weights.dab(m, f, m.channels, chain, 1, WeightOp.ADD, 0.38f, 0f, 0.05f, 1f, true, 0f, 0f, 0f) }
        assertTrue(f[tip + 1] > before1 + 0.3f)
        assertEquals(1f, f[tip] + f[tip + 1] + f[tip + 2], 1e-3f)
        // weakening it all the way: its share goes to the others (here: the nearest bone)
        repeat(60) { Weights.dab(m, f, m.channels, chain, 1, WeightOp.ADD, 0.38f, 0f, 0.05f, 1f, false, 0f, 0f, 0f) }
        assertTrue(f[tip + 1] < 0.05f)
        assertEquals(1f, f[tip] + f[tip + 1] + f[tip + 2], 1e-3f)
        // blur keeps shares that add up to 1
        Weights.dab(m, f, m.channels, chain, 1, WeightOp.BLUR, 0.2f, 0f, 0.15f, 1f, true, 0f, 0f, 0f)
        val mid = cellAt(0.2f, 0f)
        assertEquals(1f, f[mid] + f[mid + 1] + f[mid + 2], 1e-3f)
        // a cell owned by one bone alone, weakened: all of it goes to the nearest other bone
        val g = FloatArray(3).also { it[1] = 1f }
        val one = m.copy(res = 1, x0 = 0.1f, x1 = 0.12f, y0 = -0.01f, y1 = 0.01f)
        Weights.dab(one, g, one.channels, chain, 1, WeightOp.SET, 0.11f, 0f, 0.5f, 1f, true, 0f, 0f, 0f)
        assertEquals(1f, g[0] + g[1] + g[2], 1e-3f)
        assertTrue("goes to bone 2, not the body", g[2] > 0.4f && g[0] == 0f)
        // round trip through the stored bytes
        val again = Weights.decode(Weights.with(m, f))
        for (i in f.indices) assertEquals(f[i], again[i], 1f / 255f + 1e-4f)
    }

    @Test
    fun paintedSkinFollowsTheMap() {
        val m = Weights.fromAuto(chain, -0.1f, -0.2f, 0.5f, 0.2f, 0.5f, res = 16)
        val tree = chain.tree()
        val skin = Weights.skin(m, tree, 100f)
        val out = FloatArray(tree.size + 1)
        skin.weights(38f, 0f, out)
        assertEquals(1f, out.sum(), 1e-3f)
        assertTrue(out[1] > out[0])
    }

    private fun scene(): AnimDoc {
        val parent = Element(
            id = "p", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()),
            transform = Transform(x = 0.5f, y = 0.5f, size = 0.4f), boneSystem = chain,
            motion = MotionSettings().added("bounce"),
            mods = listOf(Effect.create(EffectType.BEND)),
        )
        val child = Element(
            id = "c", kind = ElementKind.SHAPE, parentId = "p", parentBone = "2",
            transform = Transform(x = 0.5f + 0.4f, y = 0.5f, size = 0.1f),
        )
        val other = Element(id = "o", kind = ElementKind.SHAPE, transform = Transform(x = 0.1f, y = 0.1f, size = 0.1f))
        return AnimDoc(version = com.subspace.stickerlab.data.Migration.VERSION, elements = listOf(parent, child, other))
    }

    @Test
    fun anElementOnABoneSwingsWithIt() {
        val src = ImageSource { null }
        val d = scene()
        val tree = d.element("p")!!.boneSystem.tree()
        // a live pose: the second bone turned 90°: the child at its tip goes around its root
        val turned = d.copy(livePose = LivePose("p", floatArrayOf(0f, 90f), floatArrayOf(0f, 0f)))
        val still = d.copy(livePose = LivePose("p", FloatArray(tree.size), FloatArray(tree.size)))
        val a = SceneEval(turned, 0f, 200, src).center("c")!!
        val b = SceneEval(still, 0f, 200, src).center("c")!!
        assertTrue("moved: $a vs $b", abs(a.x - b.x) > 10f || abs(a.y - b.y) > 10f)
        // not on the bone: no swing
        val off = d.updateElement("c") { it.copy(parentBone = null) }
        val c1 = SceneEval(off.copy(livePose = turned.livePose), 0f, 200, src).center("c")!!
        val c2 = SceneEval(off.copy(livePose = still.livePose), 0f, 200, src).center("c")!!
        assertEquals(c1.x, c2.x, 1e-3f); assertEquals(c1.y, c2.y, 1e-3f)
    }

    @Test
    fun soloDrawsOnlyTheChosenElements() {
        val d = scene()
        val r = FrameRenderer(96, allowGpu = false)
        val src = ImageSource { null }
        fun alphaAt(doc: AnimDoc, x: Int, y: Int) = (r.render(src, doc, 0, 1, false).getPixel(x, y) ushr 24)
        // "o" sits at 0.1 / 0.1: drawn in the scene, gone when the star is shown alone
        assertTrue(alphaAt(d, 10, 10) > 0)
        assertEquals(0, alphaAt(d.copy(solo = setOf("p", "c")), 10, 10))
        assertNotNull(d.copy(solo = setOf("p")).solo)
        // never saved
        val json = kotlinx.serialization.json.Json { encodeDefaults = true }.encodeToString(AnimDoc.serializer(), d.copy(solo = setOf("p")))
        assertFalse(json.contains("solo"))
    }

    /** A motion that puts the element somewhere else at once (a dash starting over, a teleport, a mirroring) flings nothing about. */
    @Test
    fun jumpsDoNotShakeTheBones() {
        val s = 200f; val n = Jiggle.N; val tree = chain.tree()
        fun worst(worlds: List<Matrix>) = Jiggle.solve(tree, worlds, s, 1f, 0f, 0f).maxOf { a -> a.maxOf { abs(it) } }
        // the same speed all the way, back to the start at the loop's end
        val run = List(n) { k -> Matrix().apply { setRotate(90f); postTranslate(s * 1.4f * k / n, 0f) } }
        assertEquals(0f, worst(run), 0.01f)
        // two places
        assertEquals(0f, worst(List(n) { k -> Matrix().apply { setRotate(90f); if (k in 10..30) postTranslate(60f, 20f) } }), 0.01f)
        // looks the other way at once
        assertEquals(0f, worst(List(n) { k -> Matrix().apply { if (k > 20) setScale(-1f, 1f) } }), 0.01f)
        // what really moves still does fling them, however fast, and with a jump beside it
        fun sway(k: Int, by: Int) = 40f * kotlin.math.sin(2 * Math.PI * by * k / n).toFloat()
        for (by in listOf(1, 3, 8)) {
            val plain = List(n) { k -> Matrix().apply { setTranslate(0f, sway(k, by)) } }
            assertEquals(null, Jiggle.jumps(plain, s))
            assertTrue(worst(plain) > 1f)
        }
        assertEquals(null, Jiggle.jumps(List(n) { k -> Matrix().apply { setRotate(360f * 5 * k / n) } }, s))
        val only = List(n) { k -> Matrix().apply { setTranslate(0f, sway(k, 2)) } }; val both = List(n) { k -> Matrix().apply { setTranslate(s * k / n, sway(k, 2)) } }
        assertEquals(worst(only), worst(both), worst(only) * 0.1f)
    }

    /** The motions that start over somewhere else, as they are added: the bones hang on calmly. */
    @Test
    fun jumpingMotionsAreCalm() {
        val s = 200f
        for ((name, on) in listOf<Pair<String, MotionSettings>>(
            "dash" to MotionSettings(dash = com.subspace.stickerlab.data.Fx(on = true, amount = 0f, speed = 1, extra = 0f)),
            "teleport" to MotionSettings(teleport = com.subspace.stickerlab.data.Fx(on = true, amount = 1f, speed = 4, extra = 0f)),
        )) {
            val worlds = List(Jiggle.N) { k -> Matrix().also { Motion.compute(on, k / Jiggle.N.toFloat(), s, 40f, 40f, { _, d, _ -> d }, it) } }
            assertNotNull(name, Jiggle.jumps(worlds, s))
            val most = Jiggle.solve(chain.tree(), worlds, s, 1f, 0f, 0f).maxOf { a -> a.maxOf { abs(it) } }
            assertTrue("$name bends them by $most", most < 1f)
        }
    }
}
