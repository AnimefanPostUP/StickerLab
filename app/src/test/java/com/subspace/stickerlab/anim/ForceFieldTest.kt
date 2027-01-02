package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.ForceField
import com.subspace.stickerlab.data.ForceFields
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.NodeDefaults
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

    // ---- fields standing in the hierarchy ----

    private fun scene(field: Element, vararg set: Pair<String, Float>, place: Transform = Transform(x = 0.5f, y = 0.5f), more: List<Element> = emptyList()): AnimDoc =
        AnimDoc(version = 2, elements = more + listOf(
            system(emptyList()).let { it.copy(transform = place, particles = it.particles + mapOf("speed" to 0.05f, "noise" to 0f) + set) }, field,
        ))

    private fun field(x: Float, y: Float, f: ForceField = ForceField(kind = ForceFields.ATTRACT, radius = 1.5f, strength = 1f, falloff = 2)) =
        Element(id = "f", kind = ElementKind.FORCE_FIELD, forceFields = listOf(f), transform = Transform(x = x, y = y))

    /** The middle of what is drawn, in shares of the frame. */
    private fun middle(d: AnimDoc, t: Float = 0.3f): Pair<Float, Float> {
        val b = android.graphics.Bitmap.createBitmap(200, 200, android.graphics.Bitmap.Config.ARGB_8888)
        FrameRenderer(200).render({ null }, d, t, b)
        var n = 0; var x = 0f; var y = 0f
        for (j in 0 until 200) for (i in 0 until 200) if (android.graphics.Color.alpha(b.getPixel(i, j)) > 60) { n++; x += i; y += j }
        assertTrue("something is drawn", n > 0)
        return x / n / 200f to y / n / 200f
    }

    @Test fun hierarchyFieldMovesSystemsAsMuchAsTheyLetIt() {
        val f = field(0.9f, 0.5f)
        val still = middle(scene(f, "fieldPull" to 0f)).first
        val pulled = middle(scene(f)).first
        assertEquals(0.5f, still, 0.04f)
        assertTrue("$still -> $pulled", pulled > still + 0.05f)
        assertTrue("the other way round", middle(scene(f, "fieldPull" to -1f)).first < still - 0.03f)
        assertEquals("hidden", still, middle(scene(f.copy(visible = false))).first, 1e-3f)
        assertEquals("faded", still, middle(scene(f.copy(transform = f.transform.copy(opacity = 0f)))).first, 1e-3f)
        // however the system is turned and scaled, it is pulled the same way
        val turned = middle(scene(f, place = Transform(x = 0.5f, y = 0.5f, rotation = 120f, scale = 1.5f)))
        assertTrue("$turned", turned.first > 0.53f && kotlin.math.abs(turned.second - 0.5f) < 0.05f)
        // a wind blows where its element is turned to
        val wind = field(0.5f, 0.5f, ForceField(kind = ForceFields.WIND, radius = 1.5f, strength = 0.6f, falloff = 2))
        val down = middle(scene(wind.copy(transform = wind.transform.copy(rotation = 90f)), place = Transform(x = 0.5f, y = 0.5f, rotation = -50f)))
        assertTrue("$down", down.second > 0.53f && kotlin.math.abs(down.first - 0.5f) < 0.05f)
    }

    @Test fun hierarchyFieldStaysWithItsParentIfAsked() {
        val box = Element(id = "g", kind = ElementKind.GROUP)
        val f = field(0.9f, 0.5f).copy(parentId = "g", fieldLocal = true)
        val outside = scene(f, more = listOf(box))
        val inside = outside.copy(elements = outside.elements.map { if (it.id == "p") it.copy(parentId = "g") else it })
        assertTrue(SceneFields.acting(outside, outside.element("p")!!).isEmpty())
        assertEquals(listOf("f"), SceneFields.acting(inside, inside.element("p")!!).map { it.id })
    }

    @Test fun onlyTheFieldsInsideAnElement() {
        val d = scene(field(0.9f, 0.5f).copy(parentId = "g"), more = listOf(Element(id = "g", kind = ElementKind.FOLDER), Element(id = "h", kind = ElementKind.FOLDER), field(0.1f, 0.5f).copy(id = "f2")))
        fun from(id: String) = d.copy(elements = d.elements.map { if (it.id == "p") it.copy(fieldsFrom = id) else it })
        fun acting(doc: AnimDoc) = SceneFields.acting(doc, doc.element("p")!!).map { it.id }.toSet()
        assertEquals(setOf("f", "f2"), acting(d)); assertEquals(setOf("f"), acting(from("g"))); assertEquals(emptySet<String>(), acting(from("h")))
        assertEquals(setOf("f2"), acting(from("f2"))); assertEquals("gone: all", setOf("f", "f2"), acting(from("nothing")))
        assertEquals(setOf("f", "f2", "g", "h"), SceneFields.sources(d, d.element("p")!!).map { it.id }.toSet())
        assertTrue(middle(from("g")).first > 0.55f); assertTrue(middle(from("f2")).first < 0.45f)
    }

    /** A system's own field, and the same one as an element inside it. */
    @Test fun ownFieldsAsAnElement() {
        val own = ForceField(kind = ForceFields.ATTRACT, x = 0.3f, radius = 1.5f, strength = 0.8f, falloff = 2)
        val place = Transform(x = 0.4f, y = 0.5f, rotation = 40f, scale = 1.2f)
        val a = system(listOf(own)).copy(transform = place); val b = a.copy(forceFields = emptyList())
        val child = Element(id = "c", kind = ElementKind.FORCE_FIELD, parentId = "p", fieldLocal = true, forceFields = listOf(own.copy(strength = own.strength * place.scale)))
        val one = middle(AnimDoc(version = 2, elements = listOf(a))); val two = middle(AnimDoc(version = 2, elements = listOf(b, child)))
        assertEquals(one.first, two.first, 4e-3f); assertEquals(one.second, two.second, 4e-3f)
    }

    @Test fun hierarchyFieldCountsInTheKeptLayers() {
        val d = scene(field(0.9f, 0.5f))
        fun key(doc: AnimDoc) = ElementKeys(doc).key("p")
        fun with(g: (Element) -> Element) = d.copy(elements = d.elements.map { if (it.id == "f") g(it) else it })
        val changes = listOf(
            with { it.copy(transform = it.transform.copy(x = 0.2f)) }, with { it.copy(visible = false) },
            with { it.copy(transform = it.transform.copy(opacity = 0.5f)) }, with { e -> e.copy(forceFields = e.forceFields.map { it.copy(strength = 0.3f) }) },
        )
        for (c in changes) assertTrue(key(c) != key(d))
        // a system that ignores the fields is not drawn again for them
        val off = scene(field(0.9f, 0.5f), "fieldPull" to 0f)
        assertEquals(key(off), key(off.copy(elements = off.elements.map { if (it.id == "f") it.copy(transform = it.transform.copy(x = 0.2f)) else it })))
        // moving fields, a system left behind and a trail: the loop closes
        val m = scene(field(0.7f, 0.4f).copy(motion = MotionSettings(orbit = Fx(true, 0.5f, 1))), "leaveBehind" to 1f, "trail" to 1f)
        val a = middle(m, 0f); val b = middle(m, 1f)
        assertEquals(a.first, b.first, 2e-3f); assertEquals(a.second, b.second, 2e-3f)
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
        val m = Effect.create(EffectType.NODE_FX).copy(graph = g, params = mapOf(NodeGraph.key(out.id, "depth") to 0.5f))
        val el = Element(id = "e", mods = listOf(m))
        val doc = AnimDoc(elements = listOf(el))
        assertEquals(0.5f, nodeDepthShift(doc, el, 0.3f, 128f), 1e-4f)
        val off = el.copy(mods = listOf(m.copy(on = false)))
        assertEquals(0f, nodeDepthShift(AnimDoc(elements = listOf(off)), off, 0.3f, 128f), 1e-6f)
    }
}
