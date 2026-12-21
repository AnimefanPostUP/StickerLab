package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ForceField
import com.subspace.stickerlab.data.ForceFields
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.NodeDefaults
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.TreeBone
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Force fields act on particles and on floppy bones; the Node Output's Depth shift reaches the camera's depth. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ForceFieldTest {
    private fun system(fields: List<ForceField>) = Element(
        id = "p", kind = ElementKind.PARTICLES, forceFields = fields,
        particles = mapOf("count" to 40f, "speed" to 0.2f, "gravity" to 0f, "spread" to 360f, "life" to 0.8f),
    )

    private fun meanX(ps: List<ParticleSystem.P>) = ps.map { it.x }.average()

    @Test fun attractPullsParticlesTowardIt() {
        val s = 200f
        val none = ParticleSystem(s).simulate(system(emptyList()), 0.5f)
        val pulled = ParticleSystem(s).simulate(system(listOf(ForceField(kind = ForceFields.ATTRACT, x = 0.6f, y = 0f, radius = 1.5f, strength = 1f, falloff = 2))), 0.5f)
        assertTrue(none.isNotEmpty() && pulled.isNotEmpty())
        assertTrue("attracted to the right: ${meanX(none)} -> ${meanX(pulled)}", meanX(pulled) > meanX(none) + 5.0)
        val pushed = ParticleSystem(s).simulate(system(listOf(ForceField(kind = ForceFields.PUSH, x = 0.6f, y = 0f, radius = 1.5f, strength = 1f, falloff = 2))), 0.5f)
        assertTrue("pushed away to the left", meanX(pushed) < meanX(none) - 5.0)
    }

    @Test fun particleLoopStaysSeamless() {
        val sys = system(listOf(ForceField(kind = ForceFields.SWIRL, x = 0.1f, y = 0.1f, radius = 1f, strength = 0.8f), ForceField(kind = ForceFields.TURBULENCE, radius = 1f, strength = 0.5f)))
        val a = ParticleSystem(200f).simulate(sys, 0f)
        val b = ParticleSystem(200f).simulate(sys, 1f)
        assertEquals(a.size, b.size)
        a.zip(b).forEach { (p, q) -> assertEquals(p.x, q.x, 1e-3f); assertEquals(p.y, q.y, 1e-3f) }
    }

    @Test fun fieldBendsABone() {
        // a bone from the center to the right; a field below its tip pulls it down (turning it clockwise: positive)
        val tree = listOf(TreeBone(Bone("b", "j1", "j2", stiffness = 0.2f), Joint("j1", 0f, 0f), Joint("j2", 0.3f, 0f), -1))
        val worlds = List(Jiggle.N) { android.graphics.Matrix() }
        val still = Jiggle.solve(tree, worlds, 200f, 1f, 0f, 0f)[0]
        assertTrue(still.all { kotlin.math.abs(it) < 1e-3f })
        val field = ForceField(kind = ForceFields.ATTRACT, x = 0.3f, y = 0.3f, radius = 1f, strength = 1f, falloff = 2)
        val bent = Jiggle.solve(tree, worlds, 200f, 1f, 0f, 0f, null, listOf(field))[0]
        assertTrue("bent toward the field: ${bent[0]}", bent[0] > 1f)
        val away = Jiggle.solve(tree, worlds, 200f, 1f, 0f, 0f, null, listOf(field.copy(kind = ForceFields.PUSH)))[0]
        assertTrue("bent away: ${away[0]}", away[0] < -1f)
    }

    @Test fun outputDepthShiftIsReadWithoutDrawing() {
        val g = NodeDefaults.graph
        val out = g.nodes.first { it.type == "output" }
        val m = VisualMod.create(ModType.NODE_FX).copy(graph = g, params = mapOf(NodeGraph.key(out.id, "depth") to 0.5f))
        val el = Element(id = "e", mods = listOf(m))
        val doc = AnimDoc(elements = listOf(el))
        assertEquals(0.5f, nodeDepthShift(doc, el, 0.3f, 128f), 1e-4f)
        val off = el.copy(mods = listOf(m.copy(on = false)))
        assertEquals(0f, nodeDepthShift(AnimDoc(elements = listOf(off)), off, 0.3f, 128f), 1e-6f)
    }
}
