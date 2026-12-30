package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.data.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot

/** Colliders and the hierarchy's force fields on particles and on bones. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ColliderTest {
    private val s = 240
    private val strand = PreparedImage(Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).also { b ->
        Canvas(b).drawRoundRect(85f, 5f, 115f, 195f, 15f, 15f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF40A0FF.toInt() })
    }, null)
    private val src = ImageSource { strand }

    private fun rain(vararg set: Pair<String, Float>) = Element(
        id = "p", kind = ElementKind.PARTICLES, transform = Transform(x = 0.5f, y = 0.1f),
        particles = mapOf("count" to 60f, "speed" to 0.05f, "gravity" to 1.4f, "spread" to 20f, "direction" to 90f, "life" to 0.9f, "emitter" to 1f, "emitW" to 0.5f, "emitH" to 0f, "size" to 0.02f, "noise" to 0f) + set,
    )
    private fun wall(c: ColliderSettings, x: Float = 0.5f, y: Float = 0.6f, affects: Int = Affects.BOTH, motion: MotionSettings = MotionSettings()) =
        Element(id = "w", kind = ElementKind.COLLIDER, collider = c, affects = affects, transform = Transform(x = x, y = y), motion = motion)

    /** A strand hanging from its top, on three bones. */
    private fun hair(motion: MotionSettings = MotionSettings(), grid: Boolean = false) = Element(
        id = "h", image = "h.png", transform = Transform(x = 0.5f, y = 0.45f, scale = 0.8f), motion = motion,
        boneSystem = BoneSystem(
            joints = (0..3).map { Joint("j$it", 0f, -0.3f + it * 0.2f) }, bones = (0..2).map { Bone("b$it", "j$it", "j${it + 1}", stiffness = 0.3f) },
        ),
        mods = listOf(Effect.create(EffectType.BEND).copy(id = "bend", params = if (grid) mapOf("physics" to 1f) else emptyMap())),
    )

    private fun draw(d: AnimDoc, t: Float) = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888).also { FrameRenderer(s, allowGpu = false).render(src, d, t, it) }
    private fun solid(b: Bitmap, x0: Float, y0: Float, x1: Float, y1: Float): Int {
        var n = 0
        for (y in (y0 * s).toInt() until (y1 * s).toInt()) for (x in (x0 * s).toInt() until (x1 * s).toInt()) if (Color.alpha(b.getPixel(x, y)) > 100) n++
        return n
    }

    @Test fun shapesKnowInsideAndOutside() {
        val n = FloatArray(2)
        assertEquals(0.1f, ColliderSettings(width = 0.4f).distance(0.3f, 0f, n), 1e-5f); assertEquals(1f, n[0], 1e-5f)
        assertEquals(-0.1f, ColliderSettings(width = 0.4f, hollow = true).distance(0.3f, 0f, n), 1e-5f); assertEquals(-1f, n[0], 1e-5f)
        val box = ColliderSettings(shape = 1, width = 0.4f, height = 0.2f, round = 0.5f)
        assertTrue(box.distance(0f, 0.05f, n) < 0f); assertEquals(1f, n[1], 1e-5f)
        assertTrue("its corner is cut off", box.distance(0.199f, 0.099f, n) > 0f)
        for (c in listOf(box, box.copy(round = 0f), ColliderSettings())) for ((x, y) in c.outline()) assertEquals(0f, c.distance(x, y, n), 1e-3f)
        assertTrue(ColliderSettings(shape = 2).distance(5f, 0.1f, n) < 0f)
    }

    @Test fun particlesStayOnTheGround() {
        val ground = ColliderSettings(shape = ColliderSettings.GROUND)
        for (t in listOf(0f, 0.37f, 0.8f)) {
            assertTrue(solid(draw(AnimDoc(elements = listOf(rain())), t), 0f, 0.64f, 1f, 1f) > 30)
            for (c in ColliderSettings.CONTACTS.indices) {
                val b = draw(AnimDoc(elements = listOf(rain(), wall(ground.copy(contact = c)))), t)
                assertEquals("$t ${ColliderSettings.CONTACTS[c]}", 0, solid(b, 0f, 0.62f, 1f, 1f))
                assertTrue(solid(b, 0f, 0f, 1f, 0.62f) > 30)
            }
            // only for bones: they fall through
            assertTrue(solid(draw(AnimDoc(elements = listOf(rain(), wall(ground, affects = Affects.BONES))), t), 0f, 0.64f, 1f, 1f) > 30)
        }
    }

    /** One system followed closely: bouncing off, no jump from frame to frame, the same at the end of the loop as at its start. */
    @Test fun theyFlySteadilyAndBounce() {
        fun ways(c: ColliderSettings, motion: MotionSettings = MotionSettings(), vararg set: Pair<String, Float>): Pair<Float, Int> {
            val d = AnimDoc(elements = listOf(rain(*set), wall(c, motion = motion)))
            val n = 120
            fun at(t: Float): List<ParticleSystem.P> {
                val ev = SceneEval(d, t, s, src)
                val el = d.element("p")!!; val st = ev.state("p")!!
                val behind = el.particle("leaveBehind") > 0.5f
                return ParticleSystem(s.toFloat()).simulate(el, t, walls = SceneFields.walls(ev, st, if (behind) { tb -> SceneEval(d, tb, s, src).state("p")!!.world } else null) { SceneEval(d, it, s, src) })
            }
            var most = 0f; var up = 0; var before = at(0f)
            val first = before
            for (k in 1..n) {
                val now = at(k / n.toFloat())
                for (p in now) before.firstOrNull { it.index == p.index && it.age < p.age }?.let { q ->
                    most = maxOf(most, hypot(p.x - q.x, p.y - q.y) / s); if (p.y < q.y - 0.3f) up++
                }
                before = now
            }
            first.zip(before).forEach { (p, q) -> assertEquals(p.x, q.x, 0.02f); assertEquals(p.y, q.y, 0.02f) }
            return most to up
        }
        for ((name, r) in listOf(
            "circle" to ways(ColliderSettings(bounce = 0.8f)),
            "flat" to ways(ColliderSettings(shape = 1, width = 0.8f, bounce = 0f)),
            "ground" to ways(ColliderSettings(shape = 2, bounce = 0.7f)),
            "moving" to ways(ColliderSettings(bounce = 0.6f), MotionSettings(orbit = Fx(true, 0.5f, 1, 1f))),
            "behind" to ways(ColliderSettings(bounce = 0.6f), MotionSettings(), "leaveBehind" to 1f),
        )) {
            println("$name: farthest in a frame ${r.first}, moving up ${r.second}")
            assertTrue("$name jumps: ${r.first}", r.first < 0.06f)
            if (name == "flat") assertTrue("it does not bounce: ${r.second}", r.second < 10) else assertTrue("$name bounces", r.second > 40)
        }
    }

    @Test fun aContainerKeepsThemIn() {
        val box = wall(ColliderSettings(shape = 1, width = 0.6f, height = 0.6f, hollow = true), y = 0.5f)
        val b = draw(AnimDoc(elements = listOf(rain("emitW" to 0.2f, "spread" to 360f, "speed" to 0.8f).copy(transform = Transform(x = 0.5f, y = 0.5f)), box)), 0.4f)
        assertEquals(0, solid(b, 0f, 0f, 0.18f, 1f) + solid(b, 0.82f, 0f, 1f, 1f) + solid(b, 0f, 0.82f, 1f, 1f))
        assertTrue(solid(b, 0.2f, 0.2f, 0.8f, 0.8f) > 30)
    }

    private fun tips(d: AnimDoc, n: Int = 48): List<List<PointF>> = List(n) { k ->
        val ev = SceneEval(d, k / n.toFloat(), s, src)
        val st = ev.state("h")!!; val now = ev.boneNow("h")!!
        now.tree.mapIndexed { i, tb -> MatrixMath.map(now.bones[i], tb.to.x * s, tb.to.y * s).let { MatrixMath.map(st.world, it.x, it.y) } }.map { PointF(it.x / s, it.y / s) }
    }

    @Test fun bonesBendAroundIt() {
        val swing = MotionSettings(orbit = Fx(true, 0.5f, 1, 1f))
        for (grid in listOf(false, true)) {
            // a ball that goes through where the strand hangs
            val ball = wall(ColliderSettings(width = 0.2f), x = 0.5f, y = 0.6f, motion = swing)
            val d = AnimDoc(elements = listOf(hair(grid = grid), ball))
            val still = tips(AnimDoc(elements = listOf(hair(grid = grid))))
            val t = tips(d)
            var hit = 0
            for (k in t.indices) {
                val c = SceneEval(d, k / 48f, s, src).state("w")!!.world.let { MatrixMath.map(it, 0f, 0f) }
                for ((i, p) in t[k].withIndex()) {
                    val far = hypot(p.x - c.x / s, p.y - c.y / s)
                    if (hypot(still[k][i].x - c.x / s, still[k][i].y - c.y / s) < 0.09f) hit++
                    assertTrue("grid $grid, moment $k: joint $i is $far from the middle", far > 0.124f)
                }
            }
            assertTrue("the ball meets the strand: $hit", hit > 3)
            val steps = t.indices.map { k -> t[k].indices.maxOf { hypot(t[k][it].x - t[(k + 1) % 48][it].x, t[k][it].y - t[(k + 1) % 48][it].y) } }
            println("grid $grid: met $hit times, steps ${steps.map { "%.3f".format(it) }}")
            assertTrue("no jump at the seam", steps.last() < 0.12f)
            // not for bones: nothing happens
            assertEquals(still.map { l -> l.map { it.x } }, tips(AnimDoc(elements = listOf(hair(grid = grid), ball.copy(affects = Affects.PARTICLES)))).map { l -> l.map { it.x } })
        }
    }

    @Test fun fieldsBlowBones() {
        fun wind(affects: Int, strength: Float = 0.6f) = Element(id = "f", kind = ElementKind.FORCE_FIELD, affects = affects, forceFields = listOf(ForceField(id = "x", kind = ForceFields.WIND, radius = 1.5f, falloff = 2, strength = strength)))
        fun tip(vararg e: Element) = tips(AnimDoc(elements = listOf(hair()) + e), 4)[1].last().x
        val still = tip(); val blown = tip(wind(Affects.BONES)); val both = tip(wind(Affects.BOTH))
        println("tip: still $still, blown $blown")
        assertTrue(blown > still + 0.03f); assertEquals(blown, both, 1e-5f)
        assertTrue(tip(wind(Affects.BONES, -0.6f)) < still - 0.03f)
        assertEquals("as projects had it: particles only", still, tip(wind(Affects.PARTICLES)), 1e-6f)
        assertEquals(Affects.PARTICLES, Element(id = "x", kind = ElementKind.FORCE_FIELD).affects)
        // and particles only fly in those for them
        val p = rain()
        assertTrue(SceneFields.acting(AnimDoc(elements = listOf(p, wind(Affects.BONES))), p).isEmpty())
        assertEquals(1, SceneFields.acting(AnimDoc(elements = listOf(p, wind(Affects.BOTH))), p).size)
        // a field that passes by moves them only then
        val gust = wind(Affects.BONES).copy(motion = MotionSettings(orbit = Fx(true, 1f, 1, 1f)), forceFields = listOf(ForceField(id = "x", kind = ForceFields.PUSH, radius = 0.35f, strength = 1f)))
        val xs = tips(AnimDoc(elements = listOf(hair(), gust))).map { it.last().x }
        assertTrue("${xs.min()} .. ${xs.max()}", xs.max() - xs.min() > 0.02f)
        // a system that ignores fields
        val deaf = hair().let { h -> h.copy(mods = h.mods.map { it.copy(params = mapOf("fieldPull" to 0f)) }) }
        assertTrue(SceneFields.acting(AnimDoc(elements = listOf(deaf, wind(Affects.BONES))), deaf).isEmpty())
    }

    @Test fun keptLayersKnow() {
        val w = wall(ColliderSettings())
        fun keys(e: Element) = ElementKeys(AnimDoc(elements = listOf(rain(), hair(), e))).let { it.key("p") to it.key("h") }
        val k = keys(w)
        for (c in listOf(w.copy(transform = w.transform.copy(x = 0.2f)), w.copy(collider = w.collider.copy(width = 0.5f)), w.copy(visible = false)))
            keys(c).let { assertNotEquals(k.first, it.first); assertNotEquals(k.second, it.second) }
        keys(w.copy(affects = Affects.PARTICLES)).let { assertNotEquals(k.second, it.second) }
        val r = Props.collider("w", "width")
        val d = AnimDoc(elements = listOf(w))
        assertTrue(Props.exists(d, r)); assertEquals("Width", Props.spec(d, r)!!.label)
    }

    @Test fun pictures() {
        val dir = System.getenv("SHEET_DIR") ?: return
        val orbit = MotionSettings(orbit = Fx(true, 0.5f, 1, 1f))
        val rows = listOf(
            AnimDoc(elements = listOf(rain(), wall(ColliderSettings(bounce = 0.7f)))), AnimDoc(elements = listOf(rain(), wall(ColliderSettings(shape = 2, bounce = 0.6f), y = 0.8f))),
            AnimDoc(elements = listOf(rain("trail" to 1f), wall(ColliderSettings(shape = 1, width = 0.4f, height = 0.05f, contact = 1)).let { it.copy(transform = it.transform.copy(rotation = 25f)) })),
            AnimDoc(elements = listOf(hair(), wall(ColliderSettings(width = 0.2f), motion = orbit))), AnimDoc(elements = listOf(hair(grid = true), wall(ColliderSettings(width = 0.2f), motion = orbit))),
        )
        val n = 8
        val sheet = Bitmap.createBitmap(n * s, rows.size * s, Bitmap.Config.ARGB_8888); val c = Canvas(sheet); c.drawColor(0xFF50545E.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.WHITE }
        rows.forEachIndexed { y, d -> for (x in 0 until n) {
            c.save(); c.translate((x * s).toFloat(), (y * s).toFloat()); c.clipRect(0, 0, s, s)
            c.drawBitmap(draw(d, x / n.toFloat()), 0f, 0f, null)
            val w = SceneEval(d, x / n.toFloat(), s, src).state("w")!!.world
            val o = d.element("w")!!.collider.outline().map { MatrixMath.map(w, it.first * s, it.second * s) }
            o.zipWithNext { a, b -> c.drawLine(a.x, a.y, b.x, b.y, p) }
            c.restore()
        } }
        File(dir, "colliders.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 90, it) }
    }
}
