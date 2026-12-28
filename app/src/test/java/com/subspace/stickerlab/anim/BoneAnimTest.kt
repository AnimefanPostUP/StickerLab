package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.BoneKey
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.KeyEase
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.BoneAnim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.hypot

/** Bone keyframes: blending on both sides of a key, the seamless loop, and grabbing a bone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BoneAnimTest {
    private fun keys(vararg k: Triple<Float, Float, KeyEase>) = k.map { (t, v, e) -> BoneKey(time = t, angle = v, left = e, right = e) }
    private fun at(keys: List<BoneKey>, t: Float, loop: Boolean = true) = BoneAnim.channel(keys, t, loop) { it.angle }

    @Test
    fun linearKeysBlendInAStraightLineAndHitTheirValues() {
        val k = keys(Triple(0.2f, 0f, KeyEase.LINEAR), Triple(0.6f, 40f, KeyEase.LINEAR))
        assertEquals(0f, at(k, 0.2f), 1e-3f)
        assertEquals(20f, at(k, 0.4f), 1e-3f)
        assertEquals(40f, at(k, 0.6f), 1e-3f)
    }

    @Test
    fun constantHoldsTheLeftKeyUntilTheNextOne() {
        val k = keys(Triple(0.2f, 10f, KeyEase.CONSTANT), Triple(0.6f, 50f, KeyEase.CONSTANT))
        assertEquals(10f, at(k, 0.59f), 1e-3f)
        assertEquals(50f, at(k, 0.6f), 1e-3f)
    }

    @Test
    fun bezierEasesIntoAKeyThatIsAnExtreme() {
        // up to 30 and back: the smooth curve has no slope at the top
        val k = keys(Triple(0f, 0f, KeyEase.BEZIER), Triple(0.5f, 30f, KeyEase.BEZIER))
        assertEquals(30f, at(k, 0.5f), 1e-3f)
        assertTrue(abs(at(k, 0.5f) - at(k, 0.49f)) < abs(at(k, 0.26f) - at(k, 0.25f)) * 0.5f)
    }

    @Test
    fun loopBlendsTheLastKeyIntoTheFirstWithoutAJump() {
        val k = keys(Triple(0.1f, 0f, KeyEase.BEZIER), Triple(0.5f, 40f, KeyEase.BEZIER), Triple(0.9f, 10f, KeyEase.BEZIER))
        // the end of the loop and its start are the same moment
        assertEquals(at(k, 0.9999f), at(k, 0f), 0.2f)
        assertEquals(at(k, 0.0001f), at(k, 0.9998f), 0.5f)
        // not looping: holds the first / last key outside them
        assertEquals(0f, at(k, 0.02f, loop = false), 1e-3f)
        assertEquals(10f, at(k, 0.95f, loop = false), 1e-3f)
    }

    @Test
    fun firstKeyBringsARestKeyAtZero() {
        val a = BoneAnim().withKey("b", 0.5f, 30f, 0f)
        assertEquals(2, a.track("b")!!.keys.size)
        assertEquals(0f, a.track("b")!!.keys.first().angle, 0f)
        // a second change at the same time changes that key
        val b = a.withKey("b", 0.5f, 45f, 0.1f)
        assertEquals(2, b.track("b")!!.keys.size)
        assertEquals(45f, b.keyAt("b", 0.5f)!!.angle, 0f)
    }

    private val chain = BoneSystem(
        joints = listOf(Joint("a", 0f, 0f), Joint("b", 0.2f, 0f), Joint("c", 0.4f, 0f)),
        bones = listOf(Bone("1", "a", "b"), Bone("2", "b", "c")),
    )

    @Test
    fun lockedMoveKeepsTheLengthAndPointsAtTheTarget() {
        val tree = chain.tree()
        val (a, s) = BoneDrag.solve(tree, FloatArray(2), FloatArray(2), 0, 0f, 0.5f, BoneMove.LOCKED)
        assertEquals(90f, a[0], 0.5f)
        assertEquals(0f, s[0], 0f)
        val tip = BoneDrag.tip(tree, a, s, 0)
        assertEquals(0.2f, hypot(tip[0], tip[1]), 1e-3f)
    }

    @Test
    fun freeMoveReachesTheTargetByStretching() {
        val tree = chain.tree()
        val (a, s) = BoneDrag.solve(tree, FloatArray(2), FloatArray(2), 0, 0f, 0.3f, BoneMove.FREE)
        val tip = BoneDrag.tip(tree, a, s, 0)
        assertEquals(0f, tip[0], 2e-3f)
        assertEquals(0.3f, tip[1], 2e-3f)
        assertEquals(0.5f, s[0], 2e-3f)
    }

    @Test
    fun spreadMoveSharesTheTurnWithTheParents() {
        val tree = chain.tree()
        val (a, s) = BoneDrag.solve(tree, FloatArray(2), FloatArray(2), 1, 0f, 0.4f, BoneMove.SPREAD)
        assertTrue(a[0] > 1f && a[1] > 1f)
        assertEquals(a[0], a[1], 0.5f)
        // the tip points at the target seen from the root
        val tip = BoneDrag.tip(tree, a, s, 1)
        assertEquals(90f, Math.toDegrees(Math.atan2(tip[1].toDouble(), tip[0].toDouble())).toFloat(), 1f)
    }

    private fun scene(boneSystem: BoneSystem): com.subspace.stickerlab.data.AnimDoc {
        val parent = com.subspace.stickerlab.data.Element(
            id = "p", kind = com.subspace.stickerlab.data.ElementKind.SHAPE, boneSystem = boneSystem,
            transform = com.subspace.stickerlab.data.Transform(x = 0.5f, y = 0.5f, size = 0.4f),
            mods = listOf(com.subspace.stickerlab.data.Effect.create(com.subspace.stickerlab.data.EffectType.BEND)),
        )
        val child = com.subspace.stickerlab.data.Element(
            id = "c", kind = com.subspace.stickerlab.data.ElementKind.SHAPE, parentId = "p", parentBone = "2",
            transform = com.subspace.stickerlab.data.Transform(x = 0.9f, y = 0.5f, size = 0.1f),
        )
        return com.subspace.stickerlab.data.AnimDoc(version = com.subspace.stickerlab.data.Migration.VERSION, elements = listOf(parent, child))
    }

    @Test
    fun keyframesMoveAnElementOnTheBoneAndLoopSeamlessly() {
        val anim = BoneAnim().withKey("2", 0.5f, 90f, 0f)
        val d = scene(chain.copy(anim = anim))
        val src = ImageSource { null }
        fun center(t: Float) = SceneEval(d, t, 200, src).center("c")!!
        val rest = center(0f)
        val bent = center(0.5f)
        assertTrue("moved: $rest vs $bent", abs(rest.x - bent.x) > 10f || abs(rest.y - bent.y) > 10f)
        // the end of the loop runs into the start
        val end = center(0.9999f)
        assertEquals(rest.x, end.x, 1.5f); assertEquals(rest.y, end.y, 1.5f)
        // switched off: no movement
        val off = scene(chain.copy(anim = anim.copy(on = false)))
        val o = SceneEval(off, 0.5f, 200, src).center("c")!!
        assertEquals(rest.x, o.x, 1e-3f); assertEquals(rest.y, o.y, 1e-3f)
    }

    @Test
    fun theAnimationIsSavedAndLoadedAgain() {
        val boneSystem = chain.copy(anim = BoneAnim().withKey("1", 0.3f, 20f, 0.2f).let { a ->
            a.edit("1") { ks -> ks.map { it.copy(left = KeyEase.CONSTANT, right = KeyEase.LINEAR) } }.copy(loop = false)
        })
        val json = kotlinx.serialization.json.Json { encodeDefaults = true }
        val back = json.decodeFromString(com.subspace.stickerlab.data.AnimDoc.serializer(), json.encodeToString(com.subspace.stickerlab.data.AnimDoc.serializer(), scene(boneSystem)))
        assertEquals(boneSystem.anim, back.element("p")!!.boneSystem.anim)
        // projects saved before the rename: the markers were "keyframes"
        val old = json.encodeToString(com.subspace.stickerlab.data.AnimDoc.serializer(), scene(boneSystem).copy(markers = listOf(com.subspace.stickerlab.data.TimeMarker(name = "A"))))
        assertTrue(old.contains("\"keyframes\""))
        assertEquals("A", json.decodeFromString(com.subspace.stickerlab.data.AnimDoc.serializer(), old).markers.single().name)
    }
}
