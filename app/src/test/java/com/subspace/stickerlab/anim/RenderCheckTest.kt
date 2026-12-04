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
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.KeySettings
import com.subspace.stickerlab.data.LinkCurve
import com.subspace.stickerlab.data.Links
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.ModSpace
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.PatternPlace
import com.subspace.stickerlab.data.PropLink
import com.subspace.stickerlab.data.Props
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.VisualMod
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
            val prep = StickerPrep.prepare(src, size, doc.elements.first().key)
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
        val p = StickerPrep.prepare(src, 300, com.subspace.stickerlab.data.KeySettings(on = true, contiguous = true))
        // border pixel (white, outside the outline): removed
        assertTrue((p.sticker.getPixel(150, 28) ushr 24) < 30)
        assertTrue((p.keyMask!!.getPixel(150, 28) ushr 24) > 200)
        // eye (white, enclosed by the outline): kept
        assertEquals(255, p.sticker.getPixel(105, 100) ushr 24)
        // body: kept
        assertEquals(255, p.sticker.getPixel(80, 160) ushr 24)
        save(p.sticker, "keyed.png")
    }

    @Test
    fun loopIsSeamless() {
        // frame N (t = 1) must equal frame 0 for every preset
        val src = sticker()
        val r = FrameRenderer(96)
        for (preset in BUILT_IN_PRESETS) {
            val doc = AnimDoc().withLook(preset.doc)
            val prep = StickerPrep.prepare(src, 120, doc.elements.first().key)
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
        val mods = ModType.entries.map { VisualMod.create(it) }
        val particles = ParticleSpecs.PRESETS.map { (name, values) ->
            Element(id = "px_$name", name = name, kind = ElementKind.PARTICLES, particles = values, parentId = st.id)
        }
        val spark = Element(
            id = "px_sprite", name = "Sticker confetti", kind = ElementKind.PARTICLES, particleSprite = st.id,
            particles = mapOf("shape" to ParticleSpecs.SHAPE_STICKER.toFloat(), "count" to 12f),
            motionSpace = ModSpace.PER_PARTICLE,
            motion = MotionSettings(wobble = Fx(true, 0.5f, 2)),
            mods = listOf(VisualMod.create(ModType.HUE_CYCLE).copy(space = ModSpace.PER_PARTICLE)),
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
        val prep = StickerPrep.prepare(src, 120, KeySettings())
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
        assertTrue(el.mods.any { it.type == ModType.HUE_CYCLE })
        assertTrue(el.mods.any { it.type == ModType.PATTERN && it.i("area") == 1 })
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
    fun bundlesReachTheirTargets() {
        val st = Element(id = "s", kind = ElementKind.STICKER, image = "sticker.png")
        val other = Element(id = "o", kind = ElementKind.STICKER, image = "sticker.png")
        val hue = VisualMod.create(ModType.HUE_CYCLE)
        val onParent = Element(id = "b", kind = ElementKind.FX_BUNDLE, parentId = "s", mods = listOf(hue), motion = MotionSettings(spin = Fx(true, 0.5f, 1)))
        val below = Element(id = "c", kind = ElementKind.FX_BUNDLE, mods = listOf(VisualMod.create(ModType.GLOW)), bundle = BundleSettings(target = BundleTarget.BELOW))
        val doc = AnimDoc(version = 2, elements = listOf(st, onParent, other, below))
        val b = Bundles(doc)
        assertEquals(listOf("b"), b.effects["s"]?.map { it.id })
        assertEquals(listOf("b"), b.motion["s"]?.map { it.id })
        assertEquals(setOf("s", "o"), b.effectTargets(below).map { it.id }.toSet())
        assertTrue(b.modsOf(st).any { it.id == hue.id })
        // a hidden bundle does nothing
        assertTrue(Bundles(doc.updateElement("b") { it.copy(visible = false) }).effects["s"]?.none { it.id == "b" } ?: true)
    }

    @Test
    fun everyPrefabWorksAndLoops() {
        val prep = StickerPrep.prepare(sticker(), 120, KeySettings())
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
}
