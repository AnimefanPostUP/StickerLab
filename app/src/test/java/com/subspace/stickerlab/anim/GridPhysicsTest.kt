package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AreaLine
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.BoneAnim
import com.subspace.stickerlab.data.BoneKey
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.BoneTrack
import com.subspace.stickerlab.data.CutLine
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.KeySettings
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.StiffPart
import com.subspace.stickerlab.data.Transform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.hypot

/** Grid physics: the net over a picture, what it does to the bones and they to it, and the outer skin of areas. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class GridPhysicsTest {
    private val s = 200
    /** A checkered blob on see-through ground. */
    private val prep = ImagePrep.prepare(Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
        val c = Canvas(this); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(240, 150, 90); c.drawOval(RectF(30f, 10f, 170f, 190f), p)
        p.color = Color.rgb(120, 60, 30); p.strokeWidth = 2f
        for (i in 1..9) { val y = i * 20f; val h = 70f * kotlin.math.sqrt(1 - (y - 100f) * (y - 100f) / 8100f); c.drawLine(100 - h, y, 100 + h, y, p) }
        for (i in 2..8) { val x = i * 20f; val h = 90f * kotlin.math.sqrt((1 - (x - 100f) * (x - 100f) / 4900f).coerceAtLeast(0f)); c.drawLine(x, 100 - h, x, 100 + h, p) }
    }, 200, KeySettings())
    private val source = ImageSource { prep }

    private val chain = BoneSystem(
        joints = listOf(Joint("a", 0f, 0.3f), Joint("b", 0f, 0.05f), Joint("c", 0f, -0.25f)),
        bones = listOf(Bone("1", "a", "b"), Bone("2", "b", "c")),
    )
    private fun doc(sys: BoneSystem, set: Map<String, Float> = emptyMap(), motion: MotionSettings = MotionSettings().added("bounce")) = AnimDoc(
        version = com.subspace.stickerlab.data.Migration.VERSION,
        elements = listOf(Element(id = "e", kind = ElementKind.IMAGE, image = "i", boneSystem = sys, motion = motion, transform = Transform(size = 0.7f),
            mods = listOf(Effect.create(EffectType.BEND).let { it.copy(params = it.params + set) }))),
    )
    private val grid = mapOf("physics" to 1f)
    private fun now(d: AnimDoc, t: Float) = SceneEval(d, t, s, source).boneNow("e")!!
    /** Where local point ([x], [y]) (frame units) is moved to, in frame units. */
    private fun at(d: AnimDoc, t: Float, x: Float, y: Float) = SceneEval(d, t, s, source).onBone("e", x * s, y * s)!!.let { it.x / s to it.y / s }
    private fun keys(id: String, vararg k: Pair<Float, Float>) = BoneAnim(tracks = listOf(BoneTrack(id, k.map { (t, a) -> BoneKey("$t", t, a) })))

    private fun sheet(name: String, vararg docs: AnimDoc) {
        val dir = System.getenv("SHEET_DIR") ?: return
        val out = Bitmap.createBitmap(s * 8, s * docs.size, Bitmap.Config.ARGB_8888); val c = Canvas(out); c.drawColor(Color.WHITE)
        docs.forEachIndexed { r, d -> val f = FrameRenderer(s, allowGpu = false); for (i in 0 until 8) c.drawBitmap(f.render(source, d, i, 8), i * s.toFloat(), r * s.toFloat(), null) }
        java.io.File(dir, "$name.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun offNothingChanges() {
        assertNull(now(doc(chain), 0.3f).grid)
        assertNull("asked for, but nothing moves it", now(doc(chain, grid, MotionSettings()), 0.3f).grid?.d?.firstOrNull { abs(it) > 1e-4f })
    }

    @Test fun itSwaysWithTheMotionAndLoops() {
        val d = doc(chain, grid)
        sheet("grid-bounce", doc(chain), d, doc(chain, grid + ("gridHold" to 0f) + ("gridSkin" to 0f) + ("gridSquish" to 0.9f)), doc(chain, grid + ("gridHold" to 1f)))
        println(GridPhysics.last)
        val way = (0..96).map { now(d, it / 96f % 1f).grid!!.d }
        val most = way.maxOf { f -> f.maxOf { abs(it) } }
        assertTrue("$most", most in 0.004f..GridModel.SHOWN)
        // no jump from one moment to the next, the loop's end included
        val steps = way.zipWithNext { a, b -> a.indices.maxOf { abs(a[it] - b[it]) } }
        assertTrue("${steps.last()} of ${steps.max()}", steps.last() <= steps.dropLast(1).max() * 1.2f)
    }

    @Test fun heldTogetherItKeepsItsShape() {
        // how much longer or shorter the way between two spots gets, over the loop
        val spots = (0 until 6).flatMap { i -> (0 until 7).map { j -> -0.15f + 0.06f * i to -0.21f + 0.06f * j } }
        fun strain(hold: Float) = doc(chain, grid + ("gridHold" to hold) + ("gridSkin" to 0f) + ("gridSquish" to 0.8f)).let { d ->
            (0 until 12).maxOf { k -> spots.maxOf { (x, y) ->
                val p = at(d, k / 12f, x, y); val q = at(d, k / 12f, x, y + 0.03f); abs(hypot(q.first - p.first, q.second - p.second) / 0.03f - 1f)
            } }
        }
        val loose = strain(0.1f); val firm = strain(0.9f)
        println("strain $loose loose, $firm firm")
        assertTrue("$firm of $loose", firm < loose * 0.6f)
    }

    @Test fun aBonesOwnValuesAreAddedToTheNets() {
        val base = grid + ("gridHold" to 0.1f) + ("gridSkin" to 0f) + ("gridPull" to 0f) + ("gridSquish" to 0.8f)
        fun with(f: (Bone) -> Bone) = chain.copy(bones = chain.bones.map { if (it.id == "2") f(it) else it })
        // the picture of the upper bone (y < 0) keeps its shape, that of the lower one goes on as it was
        fun strain(d: AnimDoc, y0: Float) = (0 until 12).maxOf { k -> (0 until 6).maxOf { i -> (0 until 2).maxOf { j ->
            val x = -0.15f + 0.06f * i; val y = y0 + 0.05f * j; val p = at(d, k / 12f, x, y); val q = at(d, k / 12f, x, y + 0.03f); abs(hypot(q.first - p.first, q.second - p.second) / 0.03f - 1f)
        } } }
        val plain = doc(chain, base); val held = doc(with { it.copy(gridHold = 0.8f) }, base)
        println("up ${strain(plain, -0.24f)} -> ${strain(held, -0.24f)}, down ${strain(plain, 0.18f)} -> ${strain(held, 0.18f)}")
        assertTrue(strain(held, -0.24f) < strain(plain, -0.24f) * 0.7f)
        assertTrue(strain(held, 0.18f) > strain(plain, 0.18f) * 0.7f)
        // turned by the net though the others are not
        fun turns(d: AnimDoc) = (0 until 24).maxOf { t -> now(d, t / 24f).bones.maxOf { b -> FloatArray(9).also { b.getValues(it) }.let { abs(Math.toDegrees(kotlin.math.atan2(it[3], it[0]).toDouble()).toFloat()) } } }
        val pulled = doc(with { it.copy(gridPull = 1f) }, base)
        assertTrue("${turns(plain)} ${turns(pulled)}", turns(pulled) != turns(plain))
        // its own swing: further behind than the others
        fun far(d: AnimDoc) = (0 until 24).maxOf { t -> now(d, t / 24f).grid!!.let { g -> (0 until g.model.n / 3).maxOf { hypot(g.d[it * 2], g.d[it * 2 + 1]) } } }
        val calm = base + ("gridSquish" to 0.2f); val soft = doc(with { it.copy(gridSquish = 0.8f, gridBounce = 0.4f) }, calm)
        assertTrue("${far(doc(chain, calm))} ${far(soft)}", far(soft) > far(doc(chain, calm)) * 1.3f)
        // an edge of its own while the net has none; taken off again where the net has one
        assertTrue(now(doc(with { it.copy(gridSkin = 0.8f) }, base), 0.2f).grid!!.model.skin.any { it })
        assertTrue(now(doc(chain.copy(bones = chain.bones.map { it.copy(gridSkin = -1f) }), base + ("gridSkin" to 0.5f)), 0.2f).grid!!.model.let { m -> m.skin.count { it } < m.n / 8 })
    }

    @Test fun theNetMovesTheBonesButNotAnimatedOnes() {
        val still = MotionSettings()
        // the lower bone turns by its keys; the upper one has none
        val sys = chain.copy(anim = keys("1", 0f to 0f, 0.25f to 35f, 0.5f to 0f, 0.75f to -35f))
        fun angle(d: AnimDoc, i: Int, t: Float) = FloatArray(9).also { now(d, t).bones[i].getValues(it) }.let { Math.toDegrees(kotlin.math.atan2(it[3], it[0]).toDouble()).toFloat() }
        val plain = doc(sys, motion = still); val free = doc(sys, grid + ("gridPull" to 0f), still); val pulled = doc(sys, grid + ("gridPull" to 1f), still)
        sheet("grid-keys", plain, free, pulled)
        for (k in 0 until 8) assertEquals(angle(plain, 0, k / 8f), angle(pulled, 0, k / 8f), 1e-2f)
        for (k in 0 until 8) assertEquals(angle(plain, 1, k / 8f), angle(free, 1, k / 8f), 1e-2f)
        val most = (0 until 24).maxOf { abs(angle(plain, 1, it / 24f) - angle(pulled, 1, it / 24f)) }
        assertTrue("$most", most > 2f)
        // and the animated bone moves the net
        assertTrue((0 until 8).maxOf { k -> now(free, k / 8f).grid!!.d.maxOf { abs(it) } } > 0.004f)
    }

    @Test fun anOuterSkinKeepsTheOutline() {
        // the upper bone bends over: the outline dents on the inside of the bend
        val sys = chain.copy(anim = keys("2", 0f to 0f, 0.5f to 70f))
        val round = AreaLine((0 until 24).flatMap { i -> val a = i / 24f * 6.2832f; listOf(0.28f * kotlin.math.cos(a), 0.36f * kotlin.math.sin(a)) })
        fun d(skin: Float) = doc(sys.copy(parts = listOf(StiffPart("p", listOf(round), amount = 0f, skin = skin))), motion = MotionSettings())
        sheet("grid-skin", d(0f), d(0.5f), d(1f))
        assertNull(now(d(0f), 0.5f).grid)
        assertNotNull(now(d(1f), 0.5f).grid)
        // how sharply the outline turns where it dents most
        fun dent(x: AnimDoc): Float {
            val line = (0 until 60).map { i -> val a = i / 60f * 6.2832f; at(x, 0.5f, 0.235f * kotlin.math.cos(a), 0.3f * kotlin.math.sin(a)) }
            return line.indices.maxOf { i ->
                val p = line[(i + 56) % 60]; val q = line[i]; val r = line[(i + 4) % 60]
                val a = kotlin.math.atan2(q.second - p.second, q.first - p.first); val b = kotlin.math.atan2(r.second - q.second, r.first - q.first)
                var t = a - b; while (t > Math.PI) t -= 6.2832f; while (t < -Math.PI) t += 6.2832f
                t
            }
        }
        val soft = dent(d(0f)); val half = dent(d(0.5f)); val firm = dent(d(1f))
        println("dent $soft without, $half half, $firm with skin")
        assertTrue("$firm of $soft", firm < soft * 0.7f && half < soft)
    }

    @Test fun cutsPartTheNet() {
        val cut = CutLine("c", listOf(0.001f, -0.5f, 0.002f, 0.1f))
        val d = doc(chain.copy(cuts = listOf(cut)), grid)
        val m = now(d, 0.2f).grid!!.model
        for (i in 0 until m.n) for (k in 0 until 16) if (m.tie(i, k) > 0f) {
            val x = i % m.nx; val a = m.x0 + x * m.cw; val b = m.x0 + (x + GridModel.DX[k]) * m.cw; val y = m.y0 + i / m.nx * m.ch; val z = y + GridModel.DY[k] * m.ch
            if (maxOf(y, z) < 0.09f) assertTrue(a < 0.0015f == b < 0.0015f)
        }
        sheet("grid-cut", d)
    }

    /** The physics handle's net does what the loop's does: after a push it swings, and comes to rest. */
    @Test fun liveItSwingsAndRests() {
        val ev = SceneEval(doc(chain, grid), 0f, s, source); val st = ev.state("e")!!
        val plan = BoneSkin.plan(st, s.toFloat())
        val live = GridPhysics.Live(GridPhysics.model(st, st.el.mods[0], plan, s.toFloat())!!, st.world, s.toFloat())
        val no = FloatArray(2)
        repeat(6) { live.step(0.01, 60.0 * s, 0.0, 1f, no, no) }
        assertTrue(live.moving && live.now().d.maxOf { abs(it) } > 0.005f)
        repeat(300) { live.step(0.01, 0.0, 0.0, 1f, no, no) }
        assertTrue("${live.now().d.maxOf { abs(it) }}", !live.moving)
    }

    /** As many steps as a net needs come to the same as many more would, whatever it is set to. */
    @Test fun fewStepsComeToTheSame() {
        for (res in listOf(0, 2)) for (hold in listOf(0f, 1f)) for (squish in listOf(0f, 1f)) for (bounce in listOf(0f, 1f)) for (stiff in listOf(-1f, 1f)) {
            // (as loose and bouncy as it gets: it hardly comes to rest, and every number of steps ends elsewhere)
            if (squish == 1f && bounce == 1f && stiff < 0f) continue
            val set = mapOf("gridRes" to res.toFloat(), "gridHold" to hold, "gridSquish" to squish, "gridBounce" to bounce, "gridSkin" to hold, "gridPull" to 1f, "stiffness" to stiff)
            val ev = SceneEval(doc(chain, grid + set), 0f, s, source); val st = ev.state("e")!!
            val m = GridPhysics.model(st, st.el.mods[0], BoneSkin.plan(st, s.toFloat()), s.toFloat())!!
            fun with(steps: Int) = GridModel(m.nx, m.ny, m.x0, m.y0, m.cw, m.ch, m.pts, m.bones, steps, m.still, m.solid, m.skin, m.cuts)
            val worlds = List(Jiggle.N) { SceneEval(ev.base, it / 48f, s, source).state("e")!!.felt }; val rest = Array(m.nb) { FloatArray(Jiggle.N) }
            fun of(g: GridModel) = GridRun.record(g, GridPhysics.drive(g, worlds, s.toFloat(), 1f, rest, rest))
            val a = of(m); val b = of(with(1536)); val row = GridRun.row(m)
            // (on the picture: the points beside it only fill the gaps)
            val off = a.indices.maxOf { val k = it % row; if (k >= m.n * 2 || m.solid[k / 2]) abs(a[it] - b[it]) else 0f }
            assertTrue("$set, ${m.steps} steps: $off", off < 0.0125f)
        }
    }

    /** The finger does not wait for a new net: it gets the last one, and nothing keeps that as the new one's. */
    @Test fun theFingerDoesNotWait() {
        fun at(d: AnimDoc, quick: Boolean) = SceneEval(d, 0.3f, s, source).also { it.quick = quick }.boneNow("e")!!
        val old = at(doc(chain, grid), false).grid!!
        val d = doc(chain, grid + ("gridHold" to 0.9f))
        assertTrue(at(d, true).grid!!.d.contentEquals(old.d))
        val new = at(d, false).grid!!
        assertTrue(!new.d.contentEquals(old.d))
        assertTrue(at(d, true).grid!!.d.contentEquals(new.d))
    }

    /** One net does for the picture at every size it is drawn at, and changing other effects does not work it out again. */
    @Test fun oneNetForAllSizes() {
        val art = prep.bitmap
        fun at(d: AnimDoc, size: Int): GridNow {
            val src = ImageCache({ mapOf("i" to art) }) { kotlin.math.ceil(size * 0.7f * 1.3f).toInt() }
            return SceneEval(d, 0.3f, size, src).boneNow("e")!!.grid!!
        }
        val d = doc(chain, grid + ("gridHold" to 0.35f))
        val first = at(d, 384); val was = GridPhysics.runs
        for (size in listOf(96, 128, 200, 256)) assertTrue("$size", at(d, size).d.contentEquals(first.d))
        val other = d.copy(elements = d.elements.map { it.copy(mods = it.mods + Effect.create(EffectType.HUE_CYCLE)) })
        assertTrue(BoneSolver.moves(other) === BoneSolver.moves(d))
        assertTrue(at(other, 384).d.contentEquals(first.d))
        assertEquals(was, GridPhysics.runs)
        // what the bones do depend on works out a new one
        at(d.copy(elements = d.elements.map { it.copy(motion = MotionSettings().added("shake")) }), 384)
        assertEquals(was + 1, GridPhysics.runs)
        at(doc(chain, grid + ("gridHold" to 0.4f)), 384)
        assertEquals(was + 2, GridPhysics.runs)
    }

    /** A picture's edge may lie a spot off at another size; a hole in it is another picture. */
    @Test fun aHoleIsAnotherPicture() {
        val n = 128
        fun mask(r: Int, hole: Int) = PictureMask(n, ByteArray(n * n) { i -> val x = i % n - 64; val y = i / n - 64; if (x * x + y * y < r * r && x * x + y * y >= hole * hole) -1 else 0 }, 0.5f)
        assertTrue(mask(50, 0).near(mask(51, 0)))
        assertTrue(!mask(50, 0).near(mask(50, 5)) && !mask(50, 5).near(mask(50, 0)))
        assertTrue(!mask(50, 0).near(mask(56, 0)))
        assertEquals(mask(50, 0), mask(50, 0))
    }

    /** With GRID_DUMP set: a net, what drives it and what comes of it, for running the shader against. */
    @Test fun dump() {
        val dir = System.getenv("GRID_DUMP") ?: return
        val sys = chain.copy(anim = keys("1", 0f to 0f, 0.25f to 25f, 0.75f to -25f), joints = chain.joints + Joint("d", 0.2f, -0.1f), bones = chain.bones + Bone("3", "b", "d", stretch = 0.6f))
        val ev = SceneEval(doc(sys, grid), 0f, s, source); val st = ev.state("e")!!
        val m = GridPhysics.model(st, st.el.mods[0], BoneSkin.plan(st, s.toFloat()), s.toFloat())!!
        val worlds = List(Jiggle.N) { SceneEval(ev.base, it / 48f, s, source).state("e")!!.felt }
        val swing = Array(m.nb) { b -> FloatArray(48) { k -> if (b == 0) 25f * kotlin.math.sin(k / 48f * 6.2832f) else 0f } }
        val drive = GridPhysics.drive(m, worlds, s.toFloat(), 1f, swing, Array(m.nb) { b -> FloatArray(48) { if (b == 2) 0.1f * kotlin.math.cos(it / 48f * 6.2832f) else 0f } })
        val t = System.nanoTime(); val out = GridRun.record(m, drive)
        fun put(n: String, f: FloatArray) = java.io.File(dir, n).writeBytes(java.nio.ByteBuffer.allocate(f.size * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).also { b -> f.forEach(b::putFloat) }.array())
        put("pts", m.pts); put("bones", m.bones); put("drive", drive); put("out", out)
        java.io.File(dir, "shader.glsl").writeText(GridGpu.SHADER)
        java.io.File(dir, "size").writeText("${m.nx} ${m.ny} ${m.nb} ${m.steps} ${GridRun.LOOPS} ${GridGpu.room(m)} ${(System.nanoTime() - t) / 1000000}")
    }

    /** An area with every value off is only an outline: net, weights and picture are as without it, also on top of another one. */
    @Test fun anAreaWithNothingSetChangesNothing() {
        val line = listOf(AreaLine(listOf(-0.2f, -0.2f, 0.2f, -0.2f, 0.2f, 0.2f, -0.2f, 0.2f), true))
        val none = StiffPart.NEW.copy(id = "n", lines = line)
        val set = StiffPart("s", line, amount = 0.6f, floppy = 0.4f, hold = 0.3f, skin = 0.5f)
        fun net(sys: BoneSystem, on: Map<String, Float>): GridModel? { val d = doc(sys, on); val st = SceneEval(d, 0f, s, source).state("e")!!
            return GridPhysics.model(st, st.el.mods.single(), BoneSkin.plan(st, s.toFloat()), s.toFloat()) }
        fun picture(sys: BoneSystem, on: Map<String, Float>) = FrameRenderer(s, allowGpu = false).render(source, doc(sys, on), 3, 8).let { b -> IntArray(s * s).also { b.getPixels(it, 0, s, 0, 0, s, s) } }
        assertNull(net(chain.copy(parts = listOf(none)), emptyMap()))
        for (on in listOf(emptyMap(), grid)) for (below in listOf(emptyList(), listOf(set))) {
            val a = chain.copy(parts = below); val b = chain.copy(parts = below + none)
            org.junit.Assert.assertArrayEquals(picture(a, on), picture(b, on))
            val x = net(a, on); val y = net(b, on)
            assertEquals(x == null, y == null)
            if (x != null) org.junit.Assert.assertArrayEquals(x.pts, y!!.pts, 0f)
        }
        // and a new bone's Stiff and Spring are where their buttons say off
        assertEquals(0.5f, Bone("", "", "").stiffness); assertEquals(0.5f, Bone("", "", "").spring)
    }

    /** Jiggle: the inside of an area swings further than without it, the more the deeper in it lies; its edge and the rest stay about as they were. */
    @Test fun anAreasInsideJiggles() {
        val line = listOf(AreaLine(List(24) { k -> val a = k / 24.0 * 2 * Math.PI; listOf((0.2 * kotlin.math.cos(a)).toFloat(), (0.2 * kotlin.math.sin(a)).toFloat()) }.flatten(), true))
        for (res in 0..2) {
            fun d(j: Float) = doc(chain.copy(parts = listOf(StiffPart.NEW.copy(id = "p", lines = line, jiggle = j))), grid + ("gridRes" to res.toFloat()))
            // how far from where the bones put it, at most, by the way from the middle
            fun off(j: Float, r: Float) = d(j).let { doc -> (0 until 48).maxOf { k -> val g = now(doc, k / 48f).grid!!
                (0 until 8).maxOf { a -> FloatArray(2).also { o -> g.shift(r * s * kotlin.math.cos(a * 0.7854f), r * s * kotlin.math.sin(a * 0.7854f), s.toFloat(), o) }.let { hypot(it[0], it[1]) / s } } } }
            val rows = listOf(0f, 0.5f, 1f).map { j -> listOf(0f, 0.1f, 0.19f, 0.27f).map { r -> off(j, r) } }
            // even at its most the picture does not fold over itself: how much of a small spot's area is left
            val left = (0 until 48).minOf { k -> val g = now(d(1f), k / 48f).grid!!; val e = 0.02f
                fun p(x: Float, y: Float) = FloatArray(2).also { g.shift(x * s, y * s, s.toFloat(), it) }.let { x + it[0] / s to y + it[1] / s }
                (0 until 400).minOf { q -> val x = -0.2f + q % 20 * 0.021f; val y = -0.2f + q / 20 * 0.021f; val o = p(x, y); val a = p(x + e, y); val b = p(x, y + e)
                    ((a.first - o.first) * (b.second - o.second) - (a.second - o.second) * (b.first - o.first)) / (e * e) } }
            println("res $res left $left")
            assertTrue("$left", left > 0.1f)
            println("res $res " + rows.joinToString { r -> r.joinToString(" ") { "%.4f".format(it) } })
            assertTrue(rows[1][0] > rows[0][0] * 1.1f && rows[2][0] > rows[1][0] * 1.1f)
            assertTrue("most in the middle", rows[2][0] - rows[0][0] > (rows[2][2] - rows[0][2]) * 2f)
            // it comes round: no jump at the loop's end
            val way = (0..96).map { now(d(1f), it / 96f % 1f).grid!!.d }
            val steps = way.zipWithNext { a, b -> a.indices.maxOf { abs(a[it] - b[it]) } }
            assertTrue("${steps.last()} of ${steps.max()}", steps.last() <= steps.dropLast(1).max() * 1.2f)
            if (res == 1) sheet("grid-jiggle", d(0f), d(0.5f), d(1f))
        }
        val e = GridPhysics.deep(BooleanArray(81) { hypot(it % 9 - 4f, it / 9 - 4f) <= 3.2f }, 9, 9)
        assertEquals(1f, e[40], 1e-5f); assertTrue(e[41] in 0.5f..0.99f && e[43] < 0.2f && e[43] > 0f && e[44] == 0f)
    }
}
