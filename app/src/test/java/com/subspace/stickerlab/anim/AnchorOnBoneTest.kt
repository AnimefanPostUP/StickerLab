package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.Anchor
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.ShapeSpecs
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Anchors that ride on the closest bone of their element's bone system. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class AnchorOnBoneTest {
    private val size = 200
    private val blank = PreparedImage(android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888), null)

    private fun doc(onBone: Boolean, bend: Boolean): AnimDoc {
        val boneSystem = BoneSystem(
            joints = listOf(Joint("j1", 0f, 0f), Joint("j2", 0f, -0.15f), Joint("j3", 0.15f, 0f)),
            bones = listOf(Bone("b1", "j1", "j2", stiffness = 0.2f, spring = 0.6f), Bone("b2", "j1", "j3", stiffness = 0.9f)),
        )
        val el = Element(
            id = "s", name = "Shape", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()),
            transform = Transform(x = 0.5f, y = 0.5f, size = 0.4f), boneSystem = boneSystem,
            motion = MotionSettings().added("bounce"),
            mods = if (bend) listOf(Effect("b", EffectType.BEND)) else emptyList(),
        )
        // at the tip of the floppy upright bone
        val a = Anchor("a", "Tip", elementId = "s", x = 0f, y = -0.15f, onBone = onBone)
        return AnimDoc(version = 2, elements = listOf(el), anchors = listOf(a))
    }

    private fun at(d: AnimDoc, t: Float) = SceneEval(d, t, size, { blank }).anchorWorld("a")!!

    @Test
    fun ridesOnTheBoneAsItSwings() {
        val rigid = doc(onBone = false, bend = true)
        val riding = doc(onBone = true, bend = true)
        var most = 0f
        for (k in 0 until 12) {
            val t = k / 12f
            val p = at(rigid, t); val q = at(riding, t)
            most = maxOf(most, abs(p.x - q.x) + abs(p.y - q.y))
        }
        assertTrue("the anchor swings with the bone ($most px)", most > 0.5f)
    }

    @Test
    fun withoutTheEffectItStaysRigid() {
        val rigid = doc(onBone = false, bend = false)
        val riding = doc(onBone = true, bend = false)
        for (t in listOf(0f, 0.3f, 0.7f)) {
            val p = at(rigid, t); val q = at(riding, t)
            assertEquals(p.x, q.x, 1e-4f); assertEquals(p.y, q.y, 1e-4f)
        }
    }

    @Test
    fun offBoneUndoesOnBone() {
        val ev = SceneEval(doc(onBone = true, bend = true), 0.3f, size, { blank })
        val target = android.graphics.PointF(3f, -28f)
        val rest = ev.offBone("s", target.x, target.y)
        val shown = ev.onBone("s", rest.x, rest.y)!!
        assertEquals(target.x, shown.x, 0.5f); assertEquals(target.y, shown.y, 0.5f)
    }

    @Test
    fun closestBoneIsPicked() {
        val tree = doc(true, true).elements[0].boneSystem.tree()
        val up = tree.indexOfFirst { it.bone.id == "b1" }
        val side = tree.indexOfFirst { it.bone.id == "b2" }
        assertEquals(up, BoneSolver.closest(tree, 1f, -20f, 200f))
        assertEquals(side, BoneSolver.closest(tree, 20f, 1f, 200f))
    }

    @Test
    fun theBonesSwingOverTheLoop() {
        val d = doc(onBone = true, bend = true)
        val tips = (0 until 8).map { k ->
            val pose = SceneEval(d, k / 8f, size, { blank }).boneNow("s")!!
            pose.joint("j2", 0f, -0.15f * size)
        }
        val spread = tips.maxOf { it.x } - tips.minOf { it.x }
        assertTrue("the tip joint swings ($spread px)", spread > 1f)
        // the root joint stays
        assertEquals(0f, SceneEval(d, 0.3f, size, { blank }).boneNow("s")!!.joint("j1", 0f, 0f).x, 1e-4f)
        // no effect: no pose
        assertTrue(SceneEval(doc(onBone = true, bend = false), 0.3f, size, { blank }).boneNow("s") == null)
    }

    private fun warped(onBone: Boolean, mods: List<Effect>): AnimDoc {
        val el = Element(
            id = "s", name = "Shape", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()),
            transform = Transform(x = 0.5f, y = 0.5f, size = 0.6f), mods = mods,
        )
        val a = Anchor("a", "A", elementId = "s", x = 0.1f, y = 0.05f, onBone = onBone)
        return AnimDoc(version = 2, elements = listOf(el), anchors = listOf(a))
    }

    @Test
    fun sticksThroughWarps() {
        for (m in listOf(
            Effect("f", EffectType.FISHEYE), Effect("t", EffectType.TWIRL),
            Effect("r", EffectType.RIPPLE, params = mapOf("amount" to 1f)), Effect("w", EffectType.WAVE, params = mapOf("amount" to 1f)),
        )) {
            val p = at(warped(false, listOf(m)), 0.1f); val q = at(warped(true, listOf(m)), 0.1f)
            assertTrue("${m.type} moves the anchor", abs(p.x - q.x) + abs(p.y - q.y) > 0.5f)
            // and it lands where the warp takes the pixel: the warp maps it back to where it was
            if (m.type == EffectType.FISHEYE) {
                val ev = SceneEval(warped(true, listOf(m)), 0.1f, size, { blank })
                val c = ev.center("s")!!
                val out = FloatArray(2)
                val r = 0.7f * maxOf(ev.bounds(ev.state("s")!!).width(), ev.bounds(ev.state("s")!!).height()) / 2
                Warp.source(Warp.BULGE, q.x, q.y, c.x, c.y, r, 1f + 1.5f * 0.6f, 0f, 0f, out)
                assertEquals(p.x, out[0], 0.3f); assertEquals(p.y, out[1], 0.3f)
            }
        }
        // no warping effect: nothing changes
        val plain = listOf(Effect("b", EffectType.BLUR))
        val p = at(warped(false, plain), 0.2f); val q = at(warped(true, plain), 0.2f)
        assertEquals(p.x, q.x, 1e-4f); assertEquals(p.y, q.y, 1e-4f)
    }

    @Test
    fun unstickUndoesStick() {
        val ev = SceneEval(warped(true, listOf(Effect("t", EffectType.TWIRL), Effect("w", EffectType.WAVE))), 0.3f, size, { blank })
        val target = android.graphics.PointF(110f, 95f)
        val back = ev.stick("s", ev.unstick("s", target))
        assertEquals(target.x, back.x, 0.5f); assertEquals(target.y, back.y, 0.5f)
    }

    @Test
    fun anElementHookedOntoTheBoneWiggles() {
        fun hooked(stick: Boolean, bone: Boolean): AnimDoc {
            val d = doc(onBone = stick, bend = true)
            val a = d.anchors[0].copy(onBone = stick, catchBone = bone)
            val hat = Element(
                id = "h", name = "Hat", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()),
                transform = Transform(x = 0.5f, y = 0.3f, size = 0.1f),
                motion = MotionSettings().added("constrain").let {
                    it.withFx("constrain", it.constrain.copy(anchor = com.subspace.stickerlab.data.AnchorRef(com.subspace.stickerlab.data.AnchorMode.NAMED, "a")))
                },
            )
            return d.copy(elements = d.elements + hat, anchors = listOf(a))
        }
        fun hatAt(d: AnimDoc, t: Float) = SceneEval(d, t, size, { blank }).center("h")!!
        val rigid = hooked(stick = false, bone = false)
        for ((stick, bone) in listOf(false to true, true to false, true to true)) {
            val d = hooked(stick, bone)
            val most = (0 until 12).maxOf { k ->
                val p = hatAt(rigid, k / 12f); val q = hatAt(d, k / 12f)
                abs(p.x - q.x) + abs(p.y - q.y)
            }
            assertTrue("stick=$stick bone=$bone: the hat wiggles with the bone ($most px)", most > 1f)
        }
        // the bone alone follows the whole turn of that bone: at the tip, as far as the joint itself
        val d = hooked(stick = false, bone = true)
        val ev = SceneEval(d, 0.3f, size, { blank })
        val tip = ev.boneNow("s")!!.joint("j2", 0f, -0.15f * size).let { MatrixMath.map(ev.state("s")!!.world, it.x, it.y) }
        val a = ev.anchorWorld("a")!!
        assertEquals(tip.x, a.x, 0.05f); assertEquals(tip.y, a.y, 0.05f)
    }
}
