package com.subspace.stickerlab.anim

import android.graphics.PointF
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.MotionCategories
import com.subspace.stickerlab.data.MotionTab
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.ui.editor.hierarchyBones
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Particle physics spaces (Local / Global / Anchor), the motion menu's Special tab, bones in the hierarchy. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ParticleSpaceTest {
    private val frame = 400f

    /** Point emitter, no noise / spread: only gravity (or only the direction) moves the particles. */
    private fun system(vararg p: Pair<String, Float>) = Element(
        id = "ps", kind = ElementKind.PARTICLES,
        particles = mapOf("emitter" to 0f, "spread" to 0f, "noise" to 0f, "speedVar" to 0f, "count" to 12f, "life" to 1f) + p,
    )

    /** Where the particles are in screen terms, with the system turned by [rot] degrees. */
    private fun screen(el: Element, rot: Float, anchor: PointF? = null): List<PointF> =
        ParticleSystem(frame).simulate(el, 0.37f, { rot }, anchor).map { q ->
            val r = Math.toRadians(rot.toDouble())
            PointF((q.x * cos(r) - q.y * sin(r)).toFloat(), (q.x * sin(r) + q.y * cos(r)).toFloat())
        }

    @Test
    fun globalGravityPointsDownHoweverTheSystemTurns() {
        val g = system("speed" to 0f, "gravity" to 0.8f, "gravityDir" to 90f, "gravitySpace" to ParticleSpecs.SPACE_GLOBAL.toFloat())
        for (p in screen(g, 70f)) assertTrue("fell down on screen: $p", p.y > 1f && kotlin.math.abs(p.x) < 0.01f * p.y + 0.01f)
        // local: turns with the system (70° from down)
        val l = system("speed" to 0f, "gravity" to 0.8f, "gravityDir" to 90f)
        assertTrue(screen(l, 70f).any { it.x < -1f })
    }

    @Test
    fun globalDirectionIgnoresTheSystemsTurn() {
        val g = system("speed" to 0.5f, "direction" to -90f, "dirSpace" to ParticleSpecs.SPACE_GLOBAL.toFloat())
        for (p in screen(g, 120f)) assertTrue("went up on screen: $p", p.y < -1f && kotlin.math.abs(p.x) < 0.01f * -p.y + 0.01f)
    }

    @Test
    fun anchorSpacePullsTowardAndSendsAwayFromTheAnchor() {
        val anchor = PointF(100f, 0f)
        // gravity 90° = toward the anchor: particles born at the center drift right
        val pull = system("speed" to 0f, "gravity" to 0.5f, "gravityDir" to 90f, "gravitySpace" to ParticleSpecs.SPACE_ANCHOR.toFloat())
        for (p in screen(pull, 0f, anchor)) assertTrue("pulled toward: $p", p.x > 1f && kotlin.math.abs(p.y) < 0.01f * p.x + 0.01f)
        // direction -90° = away from it: to the left
        val push = system("speed" to 0.5f, "direction" to -90f, "dirSpace" to ParticleSpecs.SPACE_ANCHOR.toFloat())
        for (p in screen(push, 0f, anchor)) assertTrue("sent away: $p", p.x < -1f && kotlin.math.abs(p.y) < 0.01f * -p.x + 0.01f)
        // born on the anchor (none set = the center): a burst every way, never a NaN
        val burst = screen(push, 0f, null)
        assertTrue(burst.all { !it.x.isNaN() && hypot(it.x, it.y) > 1f })
    }

    @Test
    fun specialMotionsHaveTheirOwnTab() {
        val special = MotionCategories.all.filter { it.tab == MotionTab.SPECIAL }.flatMap { it.names }.toSet()
        assertEquals(setOf("lookAt", "constrain", "path", "recorded", "bones") + com.subspace.stickerlab.data.MoreMotionSpecs.TARGET_NAMES, special)
        val normal = MotionCategories.all.filter { it.tab == MotionTab.MOTIONS }.flatMap { it.names }.toSet()
        assertTrue(normal.intersect(special).isEmpty())
    }

    @Test
    fun bonesInTheHierarchyOnlyWhenOnOrInUse() {
        val boneSystem = BoneSystem(
            joints = listOf(Joint("a", 0f, 0f), Joint("b", 0f, 0.2f), Joint("c", 0f, 0.4f), Joint("d", 0f, 0.6f)),
            bones = listOf(Bone("b1", "a", "b"), Bone("b2", "b", "c", inHierarchy = true), Bone("b3", "c", "d")),
        )
        val owner = Element(id = "o", kind = ElementKind.IMAGE, boneSystem = boneSystem)
        val hat = Element(id = "h", kind = ElementKind.IMAGE, parentId = "o", parentBone = "b3")
        val doc = AnimDoc(version = 2, elements = listOf(owner, hat))
        assertEquals(listOf("b2", "b3"), hierarchyBones(doc, owner).map { it.id })
    }
}
