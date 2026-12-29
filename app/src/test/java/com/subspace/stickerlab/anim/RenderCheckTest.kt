package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.subspace.stickerlab.data.Anchor
import com.subspace.stickerlab.data.AnchorMode
import com.subspace.stickerlab.data.AnchorRef
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.BUILT_IN_PRESETS
import com.subspace.stickerlab.data.BackdropSettings
import com.subspace.stickerlab.data.BundleSettings
import com.subspace.stickerlab.data.BundleTarget
import com.subspace.stickerlab.data.Bundles
import com.subspace.stickerlab.data.PrefabKind
import com.subspace.stickerlab.data.Prefabs
import com.subspace.stickerlab.data.ColorSettings
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.ElementPivot
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.KeySettings
import com.subspace.stickerlab.data.LinkCurve
import com.subspace.stickerlab.data.Links
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.EffectSpace
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.MotionTarget
import com.subspace.stickerlab.data.PathMotion
import com.subspace.stickerlab.data.PathPoint
import com.subspace.stickerlab.data.Playback
import com.subspace.stickerlab.data.RecordedMotion
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.PatternPlace
import com.subspace.stickerlab.data.PropLink
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Effect
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders every built-in preset with a synthetic StickerCreator-like sticker (white die-cut
 * border, black outline, white eyes) on real Skia (Robolectric native graphics). Writes contact
 * sheets and GIFs to app/build/render-check for looking at, and checks basic invariants.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class RenderCheckTest {
    private val out = File("build/render-check").apply { mkdirs() }

    private fun sticker(): Bitmap {
        val b = Bitmap.createBitmap(300, 240, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val blob = Path().apply { addOval(20f, 20f, 280f, 220f, Path.Direction.CW) }
        p.color = Color.WHITE; c.drawPath(blob, p) // die-cut border
        p.color = Color.rgb(255, 140, 40); c.drawOval(40f, 40f, 260f, 200f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 7f; p.color = Color.BLACK
        c.drawOval(40f, 40f, 260f, 200f, p)
        p.style = Paint.Style.FILL; p.color = Color.WHITE // eyes: white inside, must survive the key
        c.drawCircle(115f, 105f, 22f, p); c.drawCircle(185f, 105f, 22f, p)
        p.color = Color.BLACK
        c.drawCircle(120f, 108f, 9f, p); c.drawCircle(190f, 108f, 9f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 6f
        c.drawArc(110f, 120f, 190f, 175f, 20f, 140f, false, p)
        return b
    }

    private fun save(b: Bitmap, name: String) = File(out, name).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    @Test
    fun presetsContactSheet() {
        val src = sticker()
        val size = 160
        val cols = 8
        val r = FrameRenderer(size)
        val presets = BUILT_IN_PRESETS
        val sheet = Bitmap.createBitmap(cols * size, presets.size * size, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet)
        // gray checker, so transparency is visible
        val cell = Paint()
        for (y in 0 until sheet.height step 16) for (x in 0 until sheet.width step 16) {
            cell.color = if ((x / 16 + y / 16) % 2 == 0) Color.rgb(200, 200, 200) else Color.rgb(150, 150, 150)
            sc.drawRect(x.toFloat(), y.toFloat(), x + 16f, y + 16f, cell)
        }
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLUE; textSize = 14f }
        for ((row, preset) in presets.withIndex()) {
            val doc = AnimDoc(output = OutputSettings(size = size, frames = cols)).withLook(preset.doc)
            val prep = ImagePrep.prepare(src, size, doc.elements.first().key)
            for (i in 0 until cols) {
                val f = r.render(prep, doc, i, cols)
                sc.drawBitmap(f, (i * size).toFloat(), (row * size).toFloat(), null)
            }
            sc.drawText(preset.name, 4f, row * size + 16f, label)
        }
        save(sheet, "presets.png")
    }

    @Test
    fun keyRemovesOnlyTheOuterBorder() {
        val src = sticker()
        val p = ImagePrep.prepare(src, 300, com.subspace.stickerlab.data.KeySettings(on = true, contiguous = true))
        // border pixel (white, outside the outline): removed
        assertTrue((p.bitmap.getPixel(150, 28) ushr 24) < 30)
        assertTrue((p.keyMask!!.getPixel(150, 28) ushr 24) > 200)
        // eye (white, enclosed by the outline): kept
        assertEquals(255, p.bitmap.getPixel(105, 100) ushr 24)
        // body: kept
        assertEquals(255, p.bitmap.getPixel(80, 160) ushr 24)
        save(p.bitmap, "keyed.png")
    }

    @Test
    fun loopIsSeamless() {
        // frame N (t = 1) must equal frame 0 for every preset
        val src = sticker()
        val r = FrameRenderer(96)
        for (preset in BUILT_IN_PRESETS) {
            val doc = AnimDoc().withLook(preset.doc)
            val prep = ImagePrep.prepare(src, 120, doc.elements.first().key)
            val a = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            r.render(prep, doc, 0f, a)
            r.render(prep, doc, 1f, b)
            var diff = 0L
            for (y in 0 until 96) for (x in 0 until 96) {
                val p = a.getPixel(x, y); val q = b.getPixel(x, y)
                for (sh in intArrayOf(0, 8, 16, 24)) diff += Math.abs(((p shr sh) and 0xFF) - ((q shr sh) and 0xFF))
            }
            assertTrue("${preset.name}: loop jumps (diff $diff)", diff / (96 * 96 * 4.0) < 1.5)
        }
    }

    @Test
    fun gifExport() = runBlocking {
        val src = sticker()
        for (name in listOf("Party", "Rainbow border", "Jelly")) {
            val preset = BUILT_IN_PRESETS.first { it.name == name }
            val doc = AnimDoc(output = OutputSettings(size = 256, frames = 24)).withLook(preset.doc)
            val f = File(out, name.replace(' ', '_') + ".gif")
            var last = 0f
            GifExport.write(src, doc, f) { last = it }
            assertEquals(1f, last)
            assertTrue(f.length() > 1000)
            // the platform decoder reads it back
            val first = BitmapFactory.decodeFile(f.path)
            assertEquals(256, first.width)
        }
    }

    private fun diff(a: Bitmap, b: Bitmap): Double {
        var d = 0L
        for (y in 0 until a.height) for (x in 0 until a.width) {
            val p = a.getPixel(x, y); val q = b.getPixel(x, y)
            for (sh in intArrayOf(0, 8, 16, 24)) d += Math.abs(((p shr sh) and 0xFF) - ((q shr sh) and 0xFF))
        }
        return d / (a.width * a.height * 4.0)
    }

    /** A scene with every effect type, a particle system and anchors: loops and renders without errors. */
    private fun bigScene(): AnimDoc {
        val base = Migration.upgrade(AnimDoc.NEW)
        val st = base.elements.first()
        val anchor = Anchor("an_1", "Hand", elementId = st.id, x = 0.2f, y = -0.1f)
        val mods = EffectType.entries.map { Effect.create(it) }
        val particles = ParticleSpecs.PRESETS.map { (name, values) ->
            Element(id = "px_$name", name = name, kind = ElementKind.PARTICLES, particles = values, parentId = st.id)
        }
        val spark = Element(
            id = "px_sprite", name = "Sticker confetti", kind = ElementKind.PARTICLES, particleSprite = st.id,
            particles = mapOf("shape" to ParticleSpecs.SHAPE_IMAGE.toFloat(), "count" to 12f),
            motionSpace = EffectSpace.PER_PARTICLE,
            motion = MotionSettings(wobble = Fx(true, 0.5f, 2)),
            mods = listOf(Effect.create(EffectType.HUE_CYCLE).copy(space = EffectSpace.PER_PARTICLE)),
        )
        return base.copy(
            anchors = listOf(anchor),
            elements = listOf(
                st.copy(
                    mods = mods,
                    motion = st.motion.copy(
                        spin = Fx(true, 0.3f, 1, anchor = AnchorRef(AnchorMode.NAMED, "an_1")),
                        orbit = Fx(true, 0.4f, 1, 1f),
                        punch = Fx(true, 0.4f, 2, 0.5f),
                    ),
                ),
            ) + particles + spark,
        )
    }

    @Test
    fun sceneLoopsAndRendersEveryEffect() {
        val src = sticker()
        val r = FrameRenderer(96)
        val doc = bigScene()
        val prep = ImagePrep.prepare(src, 120, KeySettings())
        val a = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        r.render(prep, doc, 0f, a)
        r.render(prep, doc, 1f, b)
        assertTrue("scene loop jumps (${diff(a, b)})", diff(a, b) < 2.0)
        // a contact sheet of the scene
        val sheet = Bitmap.createBitmap(96 * 8, 96, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        for (i in 0 until 8) c.drawBitmap(r.render(prep, doc, i, 8), i * 96f, 0f, null)
        save(sheet, "scene.png")
    }

    @Test
    fun particlesLoop() {
        val r = FrameRenderer(96)
        for ((name, values) in ParticleSpecs.PRESETS) {
            val doc = AnimDoc(version = 2, elements = listOf(Element(id = "p", kind = ElementKind.PARTICLES, particles = values)))
            val a = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            r.render({ null }, doc, 0f, a)
            r.render({ null }, doc, 1f, b)
            assertTrue("$name: particles jump (${diff(a, b)})", diff(a, b) < 1.0)
        }
    }

    @Test
    fun linksFollowTheirSource() {
        val doc = bigScene()
        val st = doc.elements.first()
        val px = doc.elements[1]
        val src = Props.motion(st.id, "bounce", "amount")
        val dst = Props.particle(px.id, "size")
        val linked = Links.apply(
            Props.setNumber(doc, src, 0.5f).copy(links = listOf(PropLink(source = src, target = dst, factor = 0.2f))),
        )
        assertEquals(0.1f, Props.number(linked, dst)!!, 1e-4f)
        // curve + remap: invert maps 0.5 of 0..1 to the middle of the target range
        val inv = Links.apply(linked.copy(links = listOf(PropLink(source = src, target = dst, curve = LinkCurve.INVERT, remap = true))))
        assertEquals(0.2f, Props.number(inv, dst)!!, 1e-4f)
    }

    @Test
    fun oldProjectsUpgrade() {
        val old = AnimDoc(
            color = ColorSettings(hueCycle = Fx(true, 1f, 1)),
            backdrop = BackdropSettings(on = true, place = PatternPlace.KEYED),
        )
        val up = Migration.upgrade(old)
        assertEquals(1, up.elements.size)
        val el = up.elements.first()
        assertTrue(el.mods.any { it.type == EffectType.HUE_CYCLE })
        assertTrue(el.mods.any { it.type == EffectType.PATTERN && it.i("area") == 1 })
        assertTrue(!up.backdrop.on)
    }

    @Test
    fun childrenLiveInTheirParentsSpace() {
        val empty = Element(id = "e", kind = ElementKind.GROUP, transform = Transform(x = 0.3f, y = 0.3f, rotation = 90f, scale = 2f))
        val child = Element(id = "c", kind = ElementKind.PARTICLES, parentId = "e", transform = Transform(x = 0.6f, y = 0.5f))
        val folder = Element(id = "f", kind = ElementKind.FOLDER, parentId = "e", transform = Transform(x = 0.9f, y = 0.9f, opacity = 0.5f))
        val inFolder = Element(id = "g", kind = ElementKind.PARTICLES, parentId = "f", transform = Transform(x = 0.5f, y = 0.6f))
        val behind = Element(id = "b", kind = ElementKind.PARTICLES, parentId = "c", behindParent = true)
        val doc = AnimDoc(version = 2, elements = listOf(inFolder, behind, child, folder, empty))
        val ev = SceneEval(doc, 0f, 100, { null })
        // 0.1 to the right in the empty's space, turned by 90° and scaled by 2 → 0.2 down
        val c = ev.center("c")!!
        assertEquals(30f, c.x, 1e-3f); assertEquals(50f, c.y, 1e-3f)
        // the folder is skipped: 0.1 down in the empty's space → 0.2 to the left
        val g = ev.center("g")!!
        assertEquals(10f, g.x, 1e-3f); assertEquals(30f, g.y, 1e-3f)
        assertEquals(0.5f, doc.opacityOf(inFolder), 1e-6f)
        assertEquals(listOf("e", "b", "c", "f", "g"), doc.drawOrder().map { it.id })
    }

    @Test
    fun childrenMoveWithTheirParentUnlessOnlyItself() {
        val hop = MotionSettings(hover = Fx(true, 1f, 1))
        val st = Element(id = "s", kind = ElementKind.IMAGE, image = "sticker.png", motion = hop, transform = Transform(x = 0.3f, y = 0.4f))
        val onSticker = Element(id = "c", kind = ElementKind.IMAGE, image = "sticker.png", parentId = "s", transform = Transform(x = 0.6f, y = 0.5f))
        val alone = st.copy(id = "a", motion = hop.copy(target = MotionTarget.SELF))
        val onAlone = onSticker.copy(id = "d", parentId = "a")
        val roller = st.copy(id = "r", motion = MotionSettings(roll = Fx(true, 0f, 1)))
        val onRoller = onSticker.copy(id = "q", parentId = "r")
        val doc = AnimDoc(version = 2, elements = listOf(st, onSticker, alone, onAlone, roller, onRoller))
        val a = SceneEval(doc, 0.25f, 100, { null })
        val b = SceneEval(doc, 0.75f, 100, { null })
        fun dy(id: String) = kotlin.math.abs(a.center(id)!!.y - b.center(id)!!.y)
        // by default the child moves with its parent (like Unity)
        assertTrue(dy("s") > 1f); assertEquals(dy("s"), dy("c"), 1e-3f)
        // "Only itself": the child stays hooked onto the parent's placement
        assertTrue(dy("a") > 1f)
        assertEquals(40f, a.center("d")!!.x, 1e-3f); assertEquals(40f, a.center("d")!!.y, 1e-3f); assertEquals(0f, dy("d"), 1e-3f)
        // a roll across the frame carries the child along
        assertTrue(a.state("r")!!.wrapX != 0f)
        assertEquals(a.state("r")!!.wrapX, a.state("q")!!.wrapX, 1e-3f)
    }

    @Test
    fun childrenFollowTheParentsTransformLikeUnity() {
        val st = Element(id = "s", kind = ElementKind.IMAGE, image = "sticker.png", transform = Transform(rotation = 90f))
        val c = Element(id = "c", kind = ElementKind.PARTICLES, parentId = "s", transform = Transform(x = 0.6f, y = 0.5f))
        val noRot = c.copy(id = "n", transform = c.transform.copy(followRotate = false))
        val ev = SceneEval(AnimDoc(version = 2, elements = listOf(st, c, noRot)), 0f, 100, { null })
        // 0.1 to the right, turned by the parent's 90° → below it
        assertEquals(50f, ev.center("c")!!.x, 1e-3f); assertEquals(60f, ev.center("c")!!.y, 1e-3f)
        // not following the rotation: just to the right
        assertEquals(60f, ev.center("n")!!.x, 1e-3f); assertEquals(50f, ev.center("n")!!.y, 1e-3f)
    }

    @Test
    fun motionTargetPicksWhoMoves() {
        val hop = MotionSettings(hover = Fx(true, 1f, 1))
        val withKids = Element(id = "s", kind = ElementKind.IMAGE, image = "sticker.png", motion = hop.copy(target = MotionTarget.WITH_CHILDREN))
        val kid = Element(id = "k", kind = ElementKind.PARTICLES, parentId = "s")
        val driver = Element(id = "d", kind = ElementKind.IMAGE, image = "sticker.png", motion = hop.copy(target = MotionTarget.OTHER, targetId = "o"))
        val other = Element(id = "o", kind = ElementKind.PARTICLES, transform = Transform(x = 0.2f))
        val doc = AnimDoc(version = 2, elements = listOf(withKids, kid, driver, other))
        val a = SceneEval(doc, 0.25f, 100, { null }); val b = SceneEval(doc, 0.75f, 100, { null })
        fun moved(id: String) = kotlin.math.abs(a.center(id)!!.y - b.center(id)!!.y) > 1f
        assertTrue(moved("s")); assertTrue(moved("k"))
        assertTrue(!moved("d")); assertTrue(moved("o"))
    }

    @Test
    fun linearPathEasesThroughItsPoints() {
        val p0 = PathPoint(easeIn = 0f, easeOut = 0f)
        val p1 = PathPoint(x = 0.2f, rotation = 90f, easeIn = 0f, easeOut = 0f)
        val loop = PathMotion(on = true, points = listOf(p0, p1))
        assertEquals(0f, SpecialMotion.path(loop, 0f)!!.x, 1e-5f)
        assertEquals(0.1f, SpecialMotion.path(loop, 0.25f)!!.x, 1e-5f)
        assertEquals(0.2f, SpecialMotion.path(loop, 0.5f)!!.x, 1e-5f)
        assertEquals(45f, SpecialMotion.path(loop, 0.75f)!!.rotation, 1e-3f)
        val repeat = loop.copy(playback = Playback.REPEAT)
        assertEquals(0.1f, SpecialMotion.path(repeat, 0.5f)!!.x, 1e-5f)
        // falloffs: 1 / 1 = smoothstep, slow at both points
        assertEquals(0.15625f, SpecialMotion.ease(0.25f, 1f, 1f), 1e-5f)
        assertEquals(0.25f, SpecialMotion.ease(0.25f, 0f, 0f), 1e-5f)
        // longer time on the first point: halfway through the cycle is not yet at P1
        val slow = loop.copy(points = listOf(p0.copy(time = 3f), p1))
        assertTrue(SpecialMotion.path(slow, 0.5f)!!.x < 0.2f)
        // offsets are in the parent's space, whatever the element's own rotation and scale
        val el = Element(id = "e", kind = ElementKind.PARTICLES, transform = Transform(rotation = 90f, scale = 2f), motion = MotionSettings(path = loop))
        val ev = SceneEval(AnimDoc(version = 2, elements = listOf(el)), 0.5f, 100, { null })
        assertEquals(70f, ev.center("e")!!.x, 1e-3f); assertEquals(50f, ev.center("e")!!.y, 1e-3f)
    }

    @Test
    fun recordingLoopsBackToTheStart() {
        val xy = listOf(0.1f, 0.1f, 0.2f, 0.1f, 0.3f, 0.2f)
        val loop = RecordedMotion(on = true, xy = xy)
        assertEquals(0f, SpecialMotion.recorded(loop, 0f)!!.x, 1e-5f)
        assertEquals(0f, SpecialMotion.recorded(loop, 0.9999f)!!.x, 1e-3f)
        val pp = loop.copy(playback = Playback.PING_PONG)
        assertEquals(0.2f, SpecialMotion.recorded(pp, 0.5f)!!.x, 1e-5f)
        assertEquals(0.1f, SpecialMotion.recorded(pp, 0.5f)!!.y, 1e-5f)
        val rep = loop.copy(playback = Playback.REPEAT)
        assertEquals(0.1f, SpecialMotion.recorded(rep, 0.5f)!!.x, 1e-5f)
    }

    @Test
    fun elementsTurnAboutTheirOwnAnchor() {
        val pv = ElementPivot(on = true, x = 0.1f, y = 0f)
        // rotation 90° about the anchor 10 px right of the center: the center goes up
        val turned = Element(id = "t", kind = ElementKind.PARTICLES, transform = Transform(rotation = 90f), pivot = pv)
        // a spin with its point on "Default" turns about the anchor too (quarter turn at t = 0.25)
        val spun = Element(id = "s", kind = ElementKind.PARTICLES, pivot = pv, motion = MotionSettings(spin = Fx(true, 0f, 1)))
        val plain = spun.copy(id = "p", pivot = ElementPivot())
        val ev = SceneEval(AnimDoc(version = 2, elements = listOf(turned, spun, plain)), 0.25f, 100, { null })
        assertEquals(60f, ev.center("t")!!.x, 1e-3f); assertEquals(40f, ev.center("t")!!.y, 1e-3f)
        assertEquals(60f, ev.center("s")!!.x, 1e-3f); assertEquals(40f, ev.center("s")!!.y, 1e-3f)
        assertEquals(50f, ev.center("p")!!.x, 1e-3f); assertEquals(50f, ev.center("p")!!.y, 1e-3f)
    }

    @Test
    fun movingTheAnchorKeepsTheElementInPlace() {
        val el = Element(id = "e", kind = ElementKind.PARTICLES, transform = Transform(x = 0.4f, y = 0.6f, rotation = 37f, scale = 1.7f))
        fun world(e: Element): FloatArray {
            val ev = SceneEval(AnimDoc(version = 2, elements = listOf(e)), 0f, 100, { null })
            return floatArrayOf(0f, 0f, 20f, 10f).also { ev.state("e")!!.world.mapPoints(it) }
        }
        val before = world(el)
        val moved = el.withPivot(ElementPivot(on = true, x = 0.2f, y = -0.15f))
        val again = moved.withPivot(ElementPivot(on = true, x = -0.3f, y = 0.05f))
        val off = again.withPivot(ElementPivot())
        for (e in listOf(moved, again, off)) world(e).forEachIndexed { i, v -> assertEquals(before[i], v, 1e-2f) }
        assertEquals(0.4f, off.transform.x, 1e-4f); assertEquals(0.6f, off.transform.y, 1e-4f)
    }

    @Test
    fun effectsDefaultToTheElementAnchor() {
        val mod = Effect.create(EffectType.GLOW)
        val ctx = EffectContext(10, 10, 0f, 10f, BitmapLayer(Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)), android.graphics.PointF(5f, 5f), 3f,
            android.graphics.RectF(0f, 0f, 10f, 10f), pivot = android.graphics.PointF(2f, 8f))
        val p = EffectRenderer(10, 10).anchorOr(ctx, mod, android.graphics.PointF(5f, 5f))
        assertEquals(2f, p.x, 1e-6f); assertEquals(8f, p.y, 1e-6f)
    }

    @Test
    fun jiggleSpringIsPeriodicAndExact() {
        // one harmonic in, the same harmonic out, scaled by the spring's response
        val n = Jiggle.N
        val w0 = 2 * Math.PI * 3; val zeta = 0.3
        val u = DoubleArray(n) { k -> 100 * kotlin.math.cos(2 * Math.PI * k / n) }
        val th = Jiggle.steadyState(u, w0, zeta)
        val om = 2 * Math.PI
        val gain = 100 / kotlin.math.hypot(w0 * w0 - om * om, 2 * zeta * w0 * om)
        assertEquals(gain, th.maxOf { it }, gain * 0.01)
        // it satisfies the equation (finite differences over the loop)
        val dt = 1.0 / n
        for (k in 0 until n) {
            val a = (th[(k + 1) % n] - 2 * th[k] + th[(k - 1 + n) % n]) / (dt * dt)
            val v = (th[(k + 1) % n] - th[(k - 1 + n) % n]) / (2 * dt)
            assertEquals(u[k], a + 2 * zeta * w0 * v + w0 * w0 * th[k], 4.0)
        }
    }

    @Test
    fun boneTreeStartsAtTheFirstJointAndSkipsLoops() {
        val j = listOf(Joint("a", 0f, 0f), Joint("b", 0f, 0.1f), Joint("c", 0f, 0.2f), Joint("d", 0.1f, 0.1f))
        val boneSystem = BoneSystem(j, listOf(Bone("1", "b", "a"), Bone("2", "b", "c"), Bone("3", "b", "d"), Bone("4", "c", "d")))
        val t = boneSystem.tree()
        assertEquals(3, t.size)
        assertEquals("a", t[0].from.id); assertEquals("b", t[0].to.id); assertEquals(-1, t[0].parent)
        assertTrue(t.drop(1).all { it.parent == 0 && it.from.id == "b" })
        assertEquals(1, boneSystem.withoutJoint("b").joints.size - 2)
        assertTrue(boneSystem.withoutJoint("b").bones.map { it.id } == listOf("4"))
    }

    @Test
    fun bendJigglesWithMotionAndLoops() {
        val prep = ImagePrep.prepare(sticker(), 120, KeySettings())
        val boneSystem = BoneSystem(
            listOf(Joint("a", 0f, 0.05f), Joint("b", 0f, -0.1f), Joint("c", 0f, -0.25f)),
            listOf(Bone("1", "a", "b", stiffness = 0.2f, spring = 0.8f), Bone("2", "b", "c", stiffness = 0.2f, spring = 0.8f)),
        )
        val bend = Effect.create(EffectType.BEND)
        val moving = Element(
            id = "s", kind = ElementKind.IMAGE, image = "sticker.png", transform = Transform(size = 0.6f),
            motion = MotionSettings(bounce = Fx(true, 0.6f, 2, 0f)), boneSystem = boneSystem, mods = listOf(bend),
        )
        val r = FrameRenderer(96)
        fun frame(e: Element, t: Float) = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).also { r.render({ prep }, AnimDoc(version = 2, elements = listOf(e)), t, it) }
        val plain = moving.copy(mods = emptyList())
        // floppy: the picture differs from the stiff one, and the loop closes
        val diffs = listOf(0.1f, 0.3f, 0.6f).map { t -> diff(frame(moving, t), frame(plain, t)) }
        save(frame(moving, 0.3f), "bend.png")
        assertTrue("no bending: $diffs", diffs.max() > 1.0)
        assertEquals(0.0, diff(frame(moving, 0f), frame(moving, 1f)), 1e-9)
        // without motion nothing bends
        val still = moving.copy(motion = MotionSettings())
        assertTrue(diff(frame(still, 0.3f), frame(still.copy(mods = emptyList()), 0.3f)) < 0.5)
    }

    @Test
    fun zOffsetOrdersChildrenAroundTheirParent() {
        val p = Element(id = "p", kind = ElementKind.GROUP)
        val a = Element(id = "a", kind = ElementKind.PARTICLES, parentId = "p", zOffset = 2)
        val b = Element(id = "b", kind = ElementKind.PARTICLES, parentId = "p", zOffset = -1)
        val c = Element(id = "c", kind = ElementKind.PARTICLES, parentId = "p", zOffset = -2)
        val d = Element(id = "d", kind = ElementKind.PARTICLES, parentId = "p", zOffset = 1)
        val old = Element(id = "o", kind = ElementKind.PARTICLES, parentId = "p", behindParent = true)
        val doc = AnimDoc(version = 2, elements = listOf(p, a, b, c, d, old))
        // -2, then -1 in list order (b, then the old "behind parent"), the parent, +1, +2
        assertEquals(listOf("c", "b", "o", "p", "d", "a"), doc.drawOrder().map { it.id })
        assertEquals(listOf("c", "b", "o", "d", "a"), doc.layerOrder("p").map { it.id })
        // 0 is no z level
        assertEquals(1, a.withZ(0).z)
        assertEquals(-3, old.withZ(-3).z)
    }

    @Test
    fun bundlesReachTheirTargets() {
        val st = Element(id = "s", kind = ElementKind.IMAGE, image = "sticker.png")
        val other = Element(id = "o", kind = ElementKind.IMAGE, image = "sticker.png")
        val hue = Effect.create(EffectType.HUE_CYCLE)
        val onParent = Element(id = "b", kind = ElementKind.FX_BUNDLE, parentId = "s", mods = listOf(hue), motion = MotionSettings(spin = Fx(true, 0.5f, 1)))
        val below = Element(id = "c", kind = ElementKind.FX_BUNDLE, mods = listOf(Effect.create(EffectType.GLOW)), bundle = BundleSettings(target = BundleTarget.BELOW))
        val doc = AnimDoc(version = 2, elements = listOf(st, onParent, other, below))
        val b = Bundles(doc)
        assertEquals(listOf("b", "c"), b.effects["s"]?.map { it.id })
        assertEquals(listOf("b"), b.motion["s"]?.map { it.id })
        assertEquals(setOf("s", "o"), b.effectTargets(below).map { it.id }.toSet())
        assertTrue(b.modsOf(st).any { it.id == hue.id })
        // a hidden bundle does nothing
        assertTrue(Bundles(doc.updateElement("b") { it.copy(visible = false) }).effects["s"]?.none { it.id == "b" } ?: true)
    }

    @Test
    fun trailStaysBehindARollingSticker() {
        val prep = ImagePrep.prepare(sticker(), 40, KeySettings())
        val trail = Effect.create(EffectType.TRAIL).let { it.copy(params = it.params + ("spacing" to 1f)) }
        val el = Element(
            id = "s", kind = ElementKind.IMAGE, image = "sticker.png", transform = Transform(size = 0.2f),
            motion = MotionSettings(roll = Fx(true, 0f, 1)), mods = listOf(trail),
        )
        val doc = AnimDoc(version = 2, elements = listOf(el))
        val out = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        // halfway: the sticker sits on the right edge (wrapping to the left), its ghosts just left of it
        FrameRenderer(100).render({ prep }, doc, 0.5f, out)
        save(out, "trail_roll.png")
        fun alphaIn(x0: Int, x1: Int) = (x0 until x1).sumOf { x -> (0 until 100).count { y -> Color.alpha(out.getPixel(x, y)) > 20 } }
        assertEquals("ghosts far away from the sticker", 0, alphaIn(15, 55))
        assertTrue("no ghosts behind the sticker", alphaIn(60, 88) > 50)
    }

    @Test
    fun everyPrefabWorksAndLoops() {
        val prep = ImagePrep.prepare(sticker(), 120, KeySettings())
        val base = Migration.upgrade(AnimDoc.NEW)
        val sel = base.elements.first()
        val r = FrameRenderer(64)
        for (p in Prefabs.BUILT_IN) {
            val (doc, id) = Prefabs.instantiate(base, p, sel.id, sel.image)
            assertTrue("${p.name}: nothing selected", id != null && doc.element(id) != null)
            if (p.kind == PrefabKind.FX_BUNDLE) assertEquals(sel.id, doc.element(id)!!.parentId)
            if (p.kind == PrefabKind.SCENE) assertTrue("${p.name}: placeholder not filled", doc.elements.none { it.placeholder })
            // ids are fresh every time
            val (doc2, _) = Prefabs.instantiate(doc, p, sel.id, sel.image)
            assertEquals(doc2.elements.size, doc2.elements.map { it.id }.toSet().size)
            val a = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            val c = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            r.render({ prep }, doc, 0f, a)
            r.render({ prep }, doc, 1f, c)
            assertTrue("${p.name}: loop jumps (${diff(a, c)})", diff(a, c) < 2.0)
        }
        // capture → use again
        val withBundle = Prefabs.instantiate(base, Prefabs.BUILT_IN.first { it.kind == PrefabKind.FX_BUNDLE }, sel.id, sel.image).first
        val captured = Prefabs.captureElement(withBundle, sel.id, "Mine")!!
        assertEquals(PrefabKind.GROUP, captured.kind)
        assertTrue(captured.elements.first { it.id == sel.id }.placeholder)
        val scene = Prefabs.captureScene(withBundle, "Scene")
        assertEquals(withBundle.elements.size, scene.elements.size)
    }

    @Test
    fun colorKeyIsAnEffectAndOldKeysMoveIntoIt() {
        val old = Element(id = "s", kind = ElementKind.IMAGE, image = "sticker.png", key = KeySettings(on = true, tolerance = 0.3f, contiguous = true))
        val up = Migration.upgrade(AnimDoc(version = 2, elements = listOf(old)))
        val el = up.elements.single()
        assertEquals(EffectType.COLOR_KEY, el.mods.first().type)
        assertTrue(!el.key.on)
        assertEquals(old.key, el.effectiveKey)
        // the effect keys the picture like the old setting did
        val cache = ImageCache({ mapOf("sticker.png" to sticker()) }) { 300 }
        val p = cache.get(el)!!
        assertTrue((p.bitmap.getPixel(150, 28) ushr 24) < 30)
        assertEquals(255, p.bitmap.getPixel(105, 100) ushr 24)
        // switched off: nothing keyed
        val off = el.copy(mods = el.mods.map { it.copy(on = false) })
        assertEquals(255, cache.get(off)!!.bitmap.getPixel(150, 28) ushr 24)
    }

    @Test
    fun colorAdjustmentsAndBlendModeChangeTheRender() {
        val prep = ImagePrep.prepare(sticker(), 120, KeySettings())
        val el = Element(id = "s", kind = ElementKind.IMAGE, image = "sticker.png", transform = Transform(size = 0.8f))
        val r = FrameRenderer(64)
        fun frame(e: Element, bd: Boolean = false) = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).also {
            r.render({ prep }, AnimDoc(version = 2, elements = listOf(e), backdrop = BackdropSettings(on = bd, pattern = com.subspace.stickerlab.data.Pattern.SOLID, colorA = 0xFF3366CC.toInt())), 0f, it)
        }
        val plain = frame(el)
        val darker = frame(el.copy(adjust = com.subspace.stickerlab.data.ColorAdjust(brightness = -0.6f)))
        assertTrue(diff(plain, darker) > 1.0)
        assertEquals(0.0, diff(plain, frame(el.copy(adjust = com.subspace.stickerlab.data.ColorAdjust()))), 1e-9)
        // blend mode: multiply over a backdrop differs from normal
        assertTrue(diff(frame(el, true), frame(el.copy(blend = com.subspace.stickerlab.data.ElementBlend.MULTIPLY), true)) > 1.0)
        // the adjustments have property paths (links, inputs)
        val path = Props.adjust("s", "hue")
        val d = Props.setNumber(AnimDoc(version = 2, elements = listOf(el)), path, 90f)
        assertEquals(90f, Props.number(d, path)!!, 1e-6f)
    }

    @Test
    fun picturesLinkAndInputsArePruned() {
        val a = Element(id = "a", kind = ElementKind.IMAGE, image = "one.png")
        val b = Element(id = "b", kind = ElementKind.IMAGE, image = "two.png")
        val link = PropLink(kind = com.subspace.stickerlab.data.LinkKind.IMAGE, source = Props.image("a"), target = Props.image("b"))
        val doc = AnimDoc(
            version = 2, elements = listOf(a, b), links = listOf(link),
            globals = listOf(com.subspace.stickerlab.data.GlobalField(path = Props.image("a")), com.subspace.stickerlab.data.GlobalField(path = Props.adjust("b", "hue"))),
        )
        assertEquals(Props.Type.IMAGE, Props.type(Props.image("a")))
        assertEquals("one.png", Links.apply(doc).element("b")!!.image)
        // changing the source picture (e.g. through its input field) changes the linked one
        val changed = Links.apply(Props.setImage(doc, Props.image("a"), "three.png"))
        assertEquals("three.png", changed.element("b")!!.image)
        // deleting an element drops its input fields and links
        val pruned = Links.prune(doc.copy(elements = listOf(b)))
        assertEquals(listOf(Props.adjust("b", "hue")), pruned.globals.map { it.path })
        assertTrue(pruned.links.isEmpty())
    }

    @Test
    fun backgroundIsAnElementWithEffects() {
        val bd = BackdropSettings(on = true, pattern = com.subspace.stickerlab.data.Pattern.SOLID, colorA = 0xFF3366CC.toInt())
        val link = PropLink(source = "b/angle", target = "b/opacity")
        val up = Migration.upgrade(AnimDoc(version = 2, backdrop = bd, links = listOf(link)))
        val bg = up.elements.first()
        assertEquals(ElementKind.BACKGROUND, bg.kind)
        assertTrue(!up.backdrop.on)
        // its pattern is now its Background effect; links move along
        val fx = bg.mods.single { it.type == com.subspace.stickerlab.data.EffectType.BACKGROUND }
        assertEquals(Props.modParam(bg.id, fx.id, "@opacity"), up.links.single().target)
        assertEquals(bd.colorA, Props.color(up, Props.modColor(bg.id, fx.id, "c1")))
        // it renders like the old backdrop did, and its effects apply
        val r = FrameRenderer(32)
        val prep = ImagePrep.prepare(sticker(), 64, KeySettings())
        fun frame(d: AnimDoc) = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).also { r.render({ prep }, d, 0f, it) }
        assertEquals(0xFF3366CC.toInt(), frame(up).getPixel(2, 2))
        val inverted = up.updateElement(bg.id) { it.copy(adjust = com.subspace.stickerlab.data.ColorAdjust(brightness = 0.8f)) }
        assertTrue(frame(inverted).getPixel(2, 2) != 0xFF3366CC.toInt())
        // a Backgrounds prefab restyles it, or adds one at the bottom
        val pf = Prefabs.BUILT_IN.first { it.kind == PrefabKind.BACKDROP }
        val (restyled, id) = Prefabs.instantiate(up, pf, null, null)
        assertEquals(bg.id, id)
        val restyledFx = restyled.element(bg.id)!!.mods.single { it.type == com.subspace.stickerlab.data.EffectType.BACKGROUND }
        assertEquals(BgStyles.BASICS + pf.backdrop!!.pattern.ordinal, restyledFx.i("style"))
        assertEquals(fx.id, restyledFx.id)
        val (added, newId) = Prefabs.instantiate(AnimDoc(version = 2), pf, null, null)
        assertEquals(newId, added.elements.first().id)
    }

    @Test
    fun speedCurvesChangeTimingNotDuration() {
        fun P(x: Float, y: Float) = com.subspace.stickerlab.data.CurvePoint(x, y)
        val c = com.subspace.stickerlab.data.TimeCurve(listOf(P(0.6f, 0.9f), P(0.25f, 0.55f)))
        // the ends are fixed; joints join in order of time, whatever order they were added in
        assertEquals(0f, c.eval(0f), 1e-6f); assertEquals(1f, c.eval(1f), 1e-6f)
        assertEquals(0.55f, c.eval(0.25f), 1e-4f); assertEquals(0.9f, c.eval(0.6f), 1e-4f)
        assertEquals(c.eval(0.4f), c.copy(points = c.points.reversed()).eval(0.4f), 1e-6f)
        // monotone joints → monotone curve (no overshoot); fast start = ahead of linear
        var last = 0f
        for (i in 0..100) { val v = c.eval(i / 100f); assertTrue(v >= last - 1e-5f); last = v }
        assertTrue(c.eval(0.2f) > 0.3f)
        // whole cycles stay in place, per cycle and per loop
        for (k in 0..3) assertEquals(k / 3f, c.warp(k / 3f, 3), 1e-5f)
        assertEquals(c.eval(0.5f), c.copy(perCycle = false).warp(0.5f, 3), 1e-6f)
        // saved and loaded (the cached nodes are not stored)
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val back = json.decodeFromString(com.subspace.stickerlab.data.TimeCurve.serializer(), json.encodeToString(com.subspace.stickerlab.data.TimeCurve.serializer(), c))
        assertEquals(c, back); assertEquals(c.eval(0.33f), back.eval(0.33f), 1e-6f)
        // a motion with the curve: different in the middle, same at the cycle ends, loops
        val m0 = MotionSettings(spin = Fx(true, 0f, 1))
        val m1 = m0.copy(spin = m0.spin.copy(timing = c))
        fun rot(mo: MotionSettings, t: Float) = android.graphics.Matrix().also { Motion.compute(mo, t, 100f, 20f, 20f, LocalPivots(100f), it) }.let { MatrixMath.rotation(it) }
        assertTrue(kotlin.math.abs(rot(m0, 0.25f) - rot(m1, 0.25f)) > 20f)
        assertEquals(rot(m1, 0f), rot(m1, 1f), 1e-3f)
    }

    @Test
    fun angleLimitsKeepBonesInOrder() {
        // a chain up from the root, and a side branch at the middle joint, 90° clockwise of the chain
        val boneSystem = BoneSystem(
            listOf(Joint("a", 0f, 0.2f), Joint("b", 0f, 0f), Joint("c", 0f, -0.2f), Joint("d", 0.2f, 0f)),
            listOf(Bone("1", "a", "b"), Bone("2", "b", "c"), Bone("3", "b", "d", limit = 1f)),
        )
        val tree = boneSystem.tree()
        val lim = Jiggle.limits(tree, 0.5f)
        val byId = tree.mapIndexed { k, tb -> tb.bone.id to lim[k] }.toMap()
        // root bone, no neighbors: half a turn each way × 50 %
        assertEquals(90f, byId.getValue("1").first, 0.5f); assertEquals(90f, byId.getValue("1").second, 0.5f)
        // bone 2 (up): clockwise the branch (90°, shared) → 45° × 50 %; counter-clockwise the parent comes first (180°) → 90°
        assertEquals(22.5f, byId.getValue("2").second, 0.5f)
        assertEquals(90f, byId.getValue("2").first, 0.5f)
        // bone 3 has its own limit (100 %): to bone 2 (counter-clockwise, shared) 45°, to the parent (clockwise) 90°
        assertEquals(45f, byId.getValue("3").first, 0.5f)
        assertEquals(90f, byId.getValue("3").second, 0.5f)
        // the solved bend stays inside the limits, softly, and still loops
        val worlds = List(Jiggle.N) { k -> android.graphics.Matrix().apply { setTranslate(0f, 40f * kotlin.math.sin(2 * Math.PI * 2 * k / Jiggle.N).toFloat()) } }
        val sol = Jiggle.solve(tree, worlds, 100f, 2f, -0.3f, 0.4f, lim)
        sol.forEachIndexed { k, a -> a.forEach { v -> assertTrue("bone $k: $v", v >= -lim[k].first - 1e-3f && v <= lim[k].second + 1e-3f) } }
        assertEquals(Jiggle.soft(10f, 30f, 30f), -Jiggle.soft(-10f, 30f, 30f), 1e-6f)
    }

    @Test
    fun blurSpreadsWithoutDarkFringes() {
        val r = FrameRenderer(96)
        // a solid red square in the middle of the frame
        val sq = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val prep = ImagePrep.prepare(sq, 200, KeySettings())
        val el = Element(id = "s", kind = ElementKind.IMAGE, image = "sticker.png", transform = Transform(size = 0.4f))
        fun frame(e: Element) = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).also { r.render({ prep }, AnimDoc(version = 2, elements = listOf(e)), 0f, it) }
        fun blur(dir: Int) = el.copy(mods = listOf(Effect.create(EffectType.BLUR).let { it.copy(params = mapOf("radius" to 0.6f, "direction" to dir.toFloat())) }))
        val sharp = frame(el); val soft = frame(blur(0))
        save(soft, "blur.png")
        // the square spans 29..67: just outside it is transparent when sharp, half covered when blurred
        assertEquals(0, Color.alpha(sharp.getPixel(26, 48)))
        val edge = soft.getPixel(26, 48)
        assertTrue("alpha ${Color.alpha(edge)}", Color.alpha(edge) in 20..235)
        // no dark fringe: still red where it is faded
        assertTrue(Color.red(edge) > 200 && Color.green(edge) < 40)
        // the middle stays solid
        assertEquals(255, Color.alpha(soft.getPixel(48, 48)))
        // horizontal only: spreads left / right, not up / down
        val h = frame(blur(1))
        assertTrue(Color.alpha(h.getPixel(26, 48)) > 20)
        assertEquals(0, Color.alpha(h.getPixel(48, 25)))
    }

    @Test
    fun previewZoomKeepsThePointUnderTheFingers() {
        val v0 = com.subspace.stickerlab.ui.editor.PreviewView()
        val r = androidx.compose.ui.geometry.Rect(0f, 0f, 100f, 100f)
        val c = androidx.compose.ui.geometry.Offset(30f, 70f)
        val v1 = v0.transform(2f, c, androidx.compose.ui.geometry.Offset.Zero, 100f, 100f)
        val z = v1.apply(r, 100f, 100f)
        // the frame point that was under the centroid (0.3 / 0.7) still is
        assertEquals(30f, z.left + 0.3f * z.width, 1e-3f)
        assertEquals(70f, z.top + 0.7f * z.height, 1e-3f)
        assertEquals(200f, z.width, 1e-3f)
        // never smaller than fitted
        assertEquals(1f, v0.transform(0.2f, c, androidx.compose.ui.geometry.Offset.Zero, 100f, 100f).zoom, 1e-6f)
    }

    @Test
    fun effectsTakeASpeedCurve() {
        assertTrue(com.subspace.stickerlab.data.EffectSpecs.spec(EffectType.STROBE).timed)
        assertTrue(com.subspace.stickerlab.data.EffectSpecs.spec(EffectType.BLUR).timed)
        listOf(EffectType.TRAIL, EffectType.MOTION_BLUR, EffectType.AFTERIMAGE, EffectType.BEND, EffectType.ADJUST).forEach {
            assertTrue("$it", !com.subspace.stickerlab.data.EffectSpecs.spec(it).timed)
        }
        val prep = ImagePrep.prepare(sticker(), 120, KeySettings())
        val strobe = Effect.create(EffectType.STROBE).copy(params = mapOf("amount" to 1f, "speed" to 1f))
        val curve = com.subspace.stickerlab.data.TimeCurve(listOf(com.subspace.stickerlab.data.CurvePoint(0.25f, 0.6f)))
        val el = Element(id = "s", kind = ElementKind.IMAGE, image = "sticker.png", transform = Transform(size = 0.8f), mods = listOf(strobe))
        val curved = el.copy(mods = listOf(strobe.copy(timing = curve)))
        val r = FrameRenderer(64)
        fun frame(e: Element, t: Float) = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).also { r.render({ prep }, AnimDoc(version = 2, elements = listOf(e)), t, it) }
        // mid-cycle: different; at the loop point: the same, and it loops
        assertTrue(diff(frame(el, 0.1f), frame(curved, 0.1f)) > 1.0)
        assertEquals(0.0, diff(frame(el, 0f), frame(curved, 0f)), 1e-9)
        assertEquals(0.0, diff(frame(curved, 0f), frame(curved, 1f)), 1e-9)
    }

    @Test
    fun directionalEffectsTurnFreely() {
        val r = FrameRenderer(96)
        val sq = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val prep = ImagePrep.prepare(sq, 200, KeySettings())
        val el = Element(id = "s", kind = ElementKind.IMAGE, image = "sticker.png", transform = Transform(size = 0.4f))
        fun frame(e: Element) = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).also { r.render({ prep }, AnimDoc(version = 2, elements = listOf(e)), 0f, it) }
        fun blur(dir: Int, rot: Float = 0f) = el.copy(mods = listOf(Effect.create(EffectType.BLUR).let { it.copy(params = mapOf("radius" to 0.6f, "direction" to dir.toFloat(), "rot" to rot)) }))
        val h = frame(blur(1)); val v = frame(blur(2))
        // free at 0 = horizontal, free at 90 = vertical
        assertTrue("free 0 vs h ${diff(frame(blur(3, 0f)), h)}", diff(frame(blur(3, 0f)), h) < 1.0)
        val turned = frame(blur(3, 90f))
        save(turned, "blur_free90.png")
        assertTrue("free 90 vs v ${diff(turned, v)} vs h ${diff(turned, h)}", diff(turned, v) < diff(turned, h) / 3)
        assertTrue(Color.alpha(turned.getPixel(48, 25)) > 20)
        assertEquals(0, Color.alpha(turned.getPixel(26, 48)))
        // the rotation shows only for "Free"
        val rot = com.subspace.stickerlab.data.EffectSpecs.spec(EffectType.BLUR).param("rot")!!
        assertEquals(false, rot.visible!!.invoke { 1f })
        assertEquals(true, rot.visible!!.invoke { 3f })
        // vertical scanlines are horizontal ones turned by 90
        fun lines(dir: Int, rot: Float = 0f) = el.copy(mods = listOf(Effect.create(EffectType.SCANLINES).let { it.copy(params = it.params + mapOf("amount" to 1f, "dir" to dir.toFloat(), "rot" to rot)) }))
        val lv = frame(lines(1)); val lh = frame(lines(0))
        assertTrue(diff(lv, lh) > 1.0)
        assertTrue(diff(lv, frame(lines(2, 90f))) < 0.5)
    }

    @Test
    fun copiesHaveNoHardEdgesAndKeepEarlierEffects() {
        val b = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(255, 140, 40); cv.drawCircle(150f, 150f, 150f, p)
        val prep = ImagePrep.prepare(b, 300, KeySettings())
        val after = Effect.create(EffectType.AFTERIMAGE).let { it.copy(params = it.params + ("glow" to 1f)) }
        val el = Element(id = "s", kind = ElementKind.IMAGE, image = "x", transform = Transform(size = 0.4f),
            motion = MotionSettings().copy(hover = Fx(true, 0.8f, 1, 0.5f), wobble = Fx(true, 0.5f, 2)), mods = listOf(after))
        val r = FrameRenderer(200)
        fun frame(e: Element) = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).also { r.render({ prep }, AnimDoc(version = 2, elements = listOf(e)), 0.35f, it) }
        // the glow of the copies fades out smoothly: no step from nothing to visible (seen as boxes)
        val f = frame(el)
        save(f, "afterimage_glow.png")
        var step = 0; var at = ""
        for (y in 1 until 199) for (x in 1 until 199) {
            if (Color.alpha(f.getPixel(x, y)) != 0) continue
            for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                // the sticker itself (orange) has a sharp edge; only the copies' glow fades out
                val q = f.getPixel(x + dx, y + dy)
                if (Color.red(q) > 200 && Color.blue(q) < 100) continue
                val v = Color.alpha(q); if (v > step) { step = v; at = "$x,$y" }
            }
        }
        assertTrue("edge step $step at $at", step <= 12)
        // motion blur after the afterimage keeps the copies (it blurs the layer, not the bare sticker)
        fun covered(bm: Bitmap): Int { var n = 0; for (y in 0 until 200) for (x in 0 until 200) if (Color.alpha(bm.getPixel(x, y)) > 40) n++; return n }
        val blurred = frame(el.copy(mods = listOf(after, Effect.create(EffectType.MOTION_BLUR))))
        save(blurred, "afterimage_motionblur.png")
        assertTrue("${covered(blurred)} vs ${covered(f)}", covered(blurred) > covered(f) * 0.85)
        // and keeps the color adjustment
        val warm = el.copy(mods = listOf(Effect.create(EffectType.MOTION_BLUR)), adjust = com.subspace.stickerlab.data.ColorAdjust(saturation = -1f))
        val wf = frame(warm)
        var solid = 0; var tint = 0
        for (y in 0 until 200) for (x in 0 until 200) {
            val q = wf.getPixel(x, y)
            if (Color.alpha(q) > 200) { solid++; tint = maxOf(tint, kotlin.math.abs(Color.red(q) - Color.blue(q))) }
        }
        assertTrue(solid > 500)
        assertTrue("tint $tint", tint < 30)
        // trail and afterimage copies keep the color adjustment too (no orange copies of a gray sticker)
        for (t in listOf(EffectType.TRAIL, EffectType.AFTERIMAGE)) {
            val mod = Effect.create(t).let { if (t == EffectType.AFTERIMAGE) it.copy(params = it.params + ("tint" to 0f)) else it }
            val tf = frame(warm.copy(mods = listOf(mod)))
            var orange = 0; var seen = 0
            for (y in 0 until 200) for (x in 0 until 200) {
                val q = tf.getPixel(x, y)
                if (Color.alpha(q) > 30) { seen++; if (Color.red(q) - Color.blue(q) > 60) orange++ }
            }
            assertTrue("$t seen $seen", seen > 500)
            assertEquals("$t orange copies", 0, orange)
        }
    }

    @Test
    fun copiesFromOutsideTheFrameAreWhole() {
        val b = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE; cv.drawCircle(150f, 150f, 150f, p)
        p.color = Color.rgb(255, 140, 40); cv.drawCircle(150f, 150f, 130f, p)
        val prep = ImagePrep.prepare(b, 300, KeySettings())
        val motion = MotionSettings().copy(hover = Fx(true, 1f, 1, 0.9f), wobble = Fx(true, 0.8f, 1))
        val sz = 180
        // reference: so much room around the frame that nothing can be cut
        val wide = FrameRenderer(sz, fixedPad = sz * 2)
        val normal = FrameRenderer(sz)
        val none = FrameRenderer(sz, fixedPad = 0)
        for (mod in listOf(
            Effect.create(EffectType.TRAIL).let { it.copy(params = it.params + mapOf("count" to 8f, "spacing" to 1f)) },
            Effect.create(EffectType.AFTERIMAGE).let { it.copy(params = it.params + mapOf("count" to 12f, "drift" to 0.6f, "glow" to 0f)) },
            Effect.create(EffectType.MOTION_BLUR).let { it.copy(params = it.params + mapOf("shutter" to 1f)) },
        )) {
            // near the corner, moving in and out of the frame
            val el = Element(id = "s", kind = ElementKind.IMAGE, image = "x", transform = Transform(x = 0.8f, y = 0.3f, size = 0.5f), motion = motion, mods = listOf(mod))
            val doc = AnimDoc(version = 2, elements = listOf(el))
            var cutWithout = 0.0
            for (k in 0 until 5) {
                fun frame(r: FrameRenderer) = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888).also { r.render({ prep }, doc, k / 5f, it) }
                val ref = frame(wide)
                assertEquals("${mod.type} frame $k", 0.0, diff(frame(normal), ref), 0.05)
                cutWithout = maxOf(cutWithout, diff(frame(none), ref))
            }
            // without room, copies coming in from outside the frame are cut (the case this guards)
            assertTrue("${mod.type} without room: $cutWithout", cutWithout > 0.3)
        }
    }

    @Test
    fun motionsAreOrderedComponentsWithBlending() {
        val pv = LocalPivots(100f)
        fun mat(mo: MotionSettings, t: Float) = android.graphics.Matrix().also { Motion.compute(mo, t, 100f, 20f, 20f, pv, it, Transform()) }
        fun same(a: android.graphics.Matrix, b: android.graphics.Matrix): Boolean {
            val x = FloatArray(9); val y = FloatArray(9); a.getValues(x); b.getValues(y)
            return x.indices.all { kotlin.math.abs(x[it] - y[it]) < 1e-3f }
        }
        // older files (no order): the motions that are on, in the old order
        val legacy = MotionSettings(hover = Fx(true, 0.5f, 1), wobble = Fx(true, 0.4f, 2))
        assertEquals(listOf("wobble", "hover"), legacy.components())
        // added components keep the order they were added in; moving swaps
        val mo = MotionSettings().added("hover").added("wobble")
        assertEquals(listOf("hover", "wobble"), mo.components())
        assertEquals(listOf("wobble", "hover"), mo.moved("wobble", up = true).components())
        // switched off: still a component (keeps its place), but does nothing
        val off = mo.copy(hover = mo.hover.copy(on = false))
        assertEquals(listOf("hover", "wobble"), off.components())
        assertTrue(same(mat(off, 0.3f), mat(MotionSettings().added("wobble"), 0.3f)))
        // removed: gone
        assertEquals(listOf("wobble"), mo.removed("hover").components())
        // Overwrite: the motions above are ignored
        val over = mo.copy(blends = mapOf("wobble" to com.subspace.stickerlab.data.MotionBlend.OVERWRITE))
        assertTrue(same(mat(over, 0.3f), mat(MotionSettings().added("wobble"), 0.3f)))
        assertTrue(!same(mat(mo, 0.3f), mat(MotionSettings().added("wobble"), 0.3f)))
        // standard, Linear Path and Recorded work together
        val path = com.subspace.stickerlab.data.PathMotion(true, listOf(PathPoint(-0.2f, 0f), PathPoint(0.2f, 0f)))
        val rec = RecordedMotion(true, listOf(0.5f, 0.5f, 0.5f, 0.3f, 0.5f, 0.5f))
        val all = MotionSettings(path = path, recorded = rec).added("hover")
        assertEquals(listOf("path", "recorded", "hover"), all.components())
        val t = 0.3f
        val each = listOf(MotionSettings(path = path), MotionSettings(recorded = rec), MotionSettings().added("hover")).map { mat(it, t) }
        val sum = each.fold(android.graphics.Matrix()) { acc, m -> acc.apply { postConcat(m) } }
        assertTrue(same(mat(all, t), sum))
        assertEquals("Self + Children", com.subspace.stickerlab.data.MotionTarget.WITH_CHILDREN.label)
    }

    @Test
    fun childrenTakeOnlyTheChosenPartsOfTheParentsMotion() {
        val prep = ImagePrep.prepare(sticker(), 100, KeySettings())
        val spinMove = MotionSettings(spin = Fx(true, 0f, 1), hover = Fx(true, 1f, 1))
        val parent = Element(id = "p", kind = ElementKind.IMAGE, image = "x", motion = spinMove)
        val kid = Element(id = "k", kind = ElementKind.IMAGE, image = "x", parentId = "p", transform = Transform(x = 0.5f, y = 0.5f))
        fun kidAt(p: Element, k: Element, t: Float): android.graphics.Matrix {
            val doc = Migration.upgrade(AnimDoc(version = 2, elements = listOf(p, k)))
            return SceneEval(doc, t, 100, { prep }).state("k")!!.world
        }
        val t = 0.25f
        val pw = SceneEval(Migration.upgrade(AnimDoc(version = 2, elements = listOf(parent, kid))), t, 100, { prep }).state("p")!!.world
        // everything (default): moves and turns with the parent
        val full = kidAt(parent, kid, t)
        assertEquals(MatrixMath.rotation(pw), MatrixMath.rotation(full), 0.5f)
        // the parent passes only its move: the child follows the hover but does not turn
        val onlyMove = kidAt(parent.copy(motion = spinMove.copy(passToChildren = com.subspace.stickerlab.data.MotionParts(rotate = false, scale = false))), kid, t)
        assertEquals(0f, MatrixMath.rotation(onlyMove), 0.5f)
        assertEquals(MatrixMath.map(pw, 0f, 0f).y, MatrixMath.map(onlyMove, 0f, 0f).y, 0.5f)
        // the child takes nothing: it stays where it is placed
        val none = kidAt(parent, kid.copy(motion = MotionSettings(fromParent = com.subspace.stickerlab.data.MotionParts(false, false, false))), t)
        assertEquals(0f, MatrixMath.rotation(none), 0.5f)
        assertEquals(50f, MatrixMath.map(none, 0f, 0f).y, 0.5f)
    }

    @Test
    fun particlesCanBeLeftBehindByAMovingSystem() {
        val prep = ImagePrep.prepare(sticker(), 100, KeySettings())
        val dash = MotionSettings(hover = Fx(true, 1f, 1, 1f))
        val values = mapOf("count" to 40f, "life" to 1f, "speed" to 0f, "noise" to 0f, "emitter" to 0f, "size" to 0.04f, "fadeIn" to 0f, "fadeOut" to 0f)
        val sys = Element(id = "s", kind = ElementKind.PARTICLES, motion = dash, particles = values)
        val r = FrameRenderer(100)
        fun frame(e: Element) = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).also { r.render({ prep }, AnimDoc(version = 2, elements = listOf(e)), 0.3f, it) }
        fun spread(b: Bitmap): Int { var minX = 100; var maxX = 0; var minY = 100; var maxY = 0
            for (y in 0 until 100) for (x in 0 until 100) if (Color.alpha(b.getPixel(x, y)) > 40) { minX = minOf(minX, x); maxX = maxOf(maxX, x); minY = minOf(minY, y); maxY = maxOf(maxY, y) }
            return (maxX - minX) + (maxY - minY) }
        // moving with the system: every particle sits on the (point) emitter; left behind: a trail along the hover path
        val with = spread(frame(sys))
        val behind = spread(frame(sys.copy(particles = values + ("leaveBehind" to 1f))))
        assertTrue("with $with, behind $behind", behind > with + 10)
    }

    @Test
    fun gravityPullsInItsDirection() {
        val prep = ImagePrep.prepare(sticker(), 100, KeySettings())
        val values = mapOf("count" to 40f, "life" to 1f, "speed" to 0f, "noise" to 0f, "emitter" to 0f, "size" to 0.04f,
            "fadeIn" to 0f, "fadeOut" to 0f, "gravity" to 0.5f)
        val r = FrameRenderer(100)
        // the center of mass of what is drawn
        fun center(extra: Map<String, Float>): Pair<Float, Float> {
            val b = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            r.render({ prep }, AnimDoc(version = 2, elements = listOf(Element(id = "s", kind = ElementKind.PARTICLES, particles = values + extra))), 0.3f, b)
            var sx = 0f; var sy = 0f; var n = 0
            for (y in 0 until 100) for (x in 0 until 100) if (Color.alpha(b.getPixel(x, y)) > 40) { sx += x; sy += y; n++ }
            return sx / n to sy / n
        }
        val down = center(emptyMap())          // the default: 90° = down, as before
        val right = center(mapOf("gravityDir" to 0f))
        val left = center(mapOf("gravityDir" to 180f))
        assertTrue("down $down", down.second > 55f && kotlin.math.abs(down.first - 50f) < 5f)
        assertTrue("right $right", right.first > 55f && kotlin.math.abs(right.second - 50f) < 5f)
        assertTrue("left $left", left.first < 45f)
    }

    @Test
    fun cameraMovesTheSceneAndItsEffectsColorEverything() {
        val prep = ImagePrep.prepare(sticker(), 100, KeySettings())
        val bg = Element(id = "bg", kind = ElementKind.BACKGROUND,
            pattern = BackdropSettings(on = true, pattern = com.subspace.stickerlab.data.Pattern.SOLID, colorA = 0xFF3366CC.toInt()))
        val st = Element(id = "a", transform = com.subspace.stickerlab.data.Transform(size = 0.3f))
        val plain = AnimDoc(version = 2, elements = listOf(bg, st))
        val r = FrameRenderer(100)
        fun frame(d: AnimDoc) = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).also { r.render({ prep }, d, 0.25f, it) }
        // where the orange sticker is (center of its orange pixels)
        fun orange(b: Bitmap): Pair<Float, Float> {
            var sx = 0f; var sy = 0f; var n = 0
            for (y in 0 until 100) for (x in 0 until 100) {
                val c = b.getPixel(x, y)
                if (Color.red(c) > 200 && Color.green(c) in 90..190 && Color.blue(c) < 90) { sx += x; sy += y; n++ }
            }
            return sx / n.coerceAtLeast(1) to sy / n.coerceAtLeast(1)
        }
        val a = frame(plain)
        // camera motion: the sticker moves, the background stays
        val moving = plain.copy(camera = plain.camera.copy(motion = MotionSettings(hover = Fx(true, 1f, 1))))
        val b = frame(moving)
        val pa = orange(a); val pb = orange(b)
        assertTrue("plain $pa, camera $pb", kotlin.math.abs(pa.second - pb.second) + kotlin.math.abs(pa.first - pb.first) > 3f)
        assertEquals(a.getPixel(2, 2), b.getPixel(2, 2))
        // camera effects: the whole picture, the background too
        val hue = Effect.create(EffectType.HUE_CYCLE)
        val c = frame(plain.copy(camera = plain.camera.copy(mods = listOf(hue))))
        assertTrue("corner ${Integer.toHexString(a.getPixel(2, 2))} → ${Integer.toHexString(c.getPixel(2, 2))}", a.getPixel(2, 2) != c.getPixel(2, 2))
        // switched off: as without a camera
        val off = frame(moving.copy(camera = moving.camera.copy(visible = false, mods = listOf(hue))))
        assertEquals(orange(a), orange(off))
        assertEquals(a.getPixel(2, 2), off.getPixel(2, 2))
        // the camera is a view: the elements themselves do not move with it
        val t = 0.25f
        assertEquals(
            FrameRenderer.eval(plain, t, 100, { prep }).state("a")!!.world,
            FrameRenderer.eval(moving, t, 100, { prep }).state("a")!!.world,
        )
        // the scene moves the other way than the camera: hover lifts the camera, the picture goes down
        val up = plain.copy(camera = plain.camera.copy(motion = MotionSettings(hover = Fx(true, 1f, 1, 0f))))
        assertTrue("camera up, scene ${orange(frame(up))} vs ${orange(a)}", orange(frame(up)).second > orange(a).second + 3f)
        // the preview without camera view: as without a camera (no motion, no effects)
        val noView = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            .also { r.render({ prep }, moving.copy(camera = moving.camera.copy(mods = listOf(hue))), 0.25f, it, cameraView = false) }
        assertEquals(orange(a), orange(noView))
        assertEquals(a.getPixel(2, 2), noView.getPixel(2, 2))
        // the camera is fixed: found by id, edited in place, never in the element list
        val ed = plain.updateElement(AnimDoc.CAMERA_ID) { it.copy(name = "x", parentId = "a") }
        assertEquals(ElementKind.CAMERA, ed.element(AnimDoc.CAMERA_ID)?.kind)
        assertEquals(null, ed.camera.parentId)
        assertEquals(2, ed.elements.size)
    }

    @Test
    fun videoColorsAreLimitedRangeYuv() {
        assertEquals(16, VideoExport.luma(Color.BLACK))
        assertEquals(235, VideoExport.luma(Color.WHITE))
        assertEquals(128, VideoExport.cb(255, 255, 255)); assertEquals(128, VideoExport.cr(255, 255, 255))
        assertTrue(VideoExport.cr(255, 0, 0) > 200 && VideoExport.cb(0, 0, 255) > 200)
        assertEquals(512, VideoExport.edge(512)); assertEquals(496, VideoExport.edge(500))
        assertEquals(4, VideoExport.autoLoops(AnimDoc(version = 2, output = OutputSettings(frames = 20, delayCs = 4))))
    }
}
