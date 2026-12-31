package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.hypot

/** Particles born on a shape or on a picture (#49). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class)
class ShapeEmitterTest {
    private val frame = 200f
    /** A disc: red on the left, blue on the right, with a hole in the middle. */
    private val disc = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).apply {
        for (y in 0 until 120) for (x in 0 until 120) { val d = hypot(x - 59.5f, y - 59.5f); if (d < 55f && d > 20f) setPixel(x, y, if (x < 60) Color.RED else Color.BLUE) }
    }
    private fun system(emitter: Int, vararg p: Pair<String, Float>) = Element(
        id = "p", kind = ElementKind.PARTICLES,
        particles = mapOf("emitter" to emitter.toFloat(), "count" to 200f, "speed" to 0f, "gravity" to 0f, "noise" to 0f, "emitW" to 1f, "emitH" to 1f, "spread" to 0f, "drag" to 0f) + p,
    )
    private fun ps(el: Element, pic: EmitterPicture? = EmitterPicture(disc)) = ParticleSystem(frame).simulate(el, 0.5f, picture = pic)
    /** How far from the middle, as a share of the picture's half. */
    private fun far(q: ParticleSystem.P) = hypot(q.x, q.y) / (frame / 2f)

    @Test fun onlyWhereThePictureIs() {
        val l = ps(system(ParticleSpecs.EMITTER_PICTURE)); assertTrue(l.size > 100)
        l.forEach { assertTrue("${it.x} ${it.y}", far(it) in 0.28f..0.97f) }
        assertTrue(l.count { it.x > 0f } in l.size / 4..l.size * 3 / 4)
        // no picture (yet): as from a point, never a crash
        ps(system(ParticleSpecs.EMITTER_PICTURE), null)
    }

    @Test fun itsOuterSkin() {
        // (the hole has no outer skin)
        ps(system(ParticleSpecs.EMITTER_PICTURE, "emitFrom" to 1f)).forEach { assertTrue("${far(it)}", far(it) in 0.85f..0.97f) }
        val top = ps(system(ParticleSpecs.EMITTER_PICTURE, "emitFrom" to 1f, "skinAngle" to -90f, "skinWidth" to 60f))
        assertTrue(top.size > 100); top.forEach { assertTrue("${it.x} ${it.y}", it.y < 0f && abs(it.x) < 0.65f * -it.y) }
        assertTrue("nothing faces up for 0 degrees around an odd angle, or it does: no crash", ps(system(ParticleSpecs.EMITTER_PICTURE, "skinWidth" to 0f)).size >= 0)
    }

    /** The outline is a line, not the steps of the small copy's pixels, and as many are born everywhere along it. */
    @Test fun noStepsOnTheSkin() {
        // (without steps of its own)
        val smooth = Bitmap.createBitmap(480, 480, Bitmap.Config.ARGB_8888).also { android.graphics.Canvas(it).drawCircle(240f, 240f, 220f, android.graphics.Paint(1).apply { color = Color.RED }) }
        val l = ps(system(ParticleSpecs.EMITTER_PICTURE, "emitFrom" to 1f, "count" to 3000f), EmitterPicture(smooth)); val r = l.map(::far)
        assertTrue("${r.min()} ${r.max()}", r.max() - r.min() < 0.012f)
        assertEquals(55f / 60f, r.average().toFloat(), 0.012f)
        val eighth = IntArray(16); l.forEach { eighth[((kotlin.math.atan2(it.y, it.x) / 6.2831855f + 1f) * 16f + 0.5f).toInt() % 16]++ }
        assertTrue(eighth.joinToString(), eighth.min() > l.size / 16 * 0.75f && eighth.max() < l.size / 16 * 1.25f)
    }

    @Test fun straightOffTheSkin() {
        for (kind in listOf(ParticleSpecs.EMITTER_PICTURE, 2, 4)) {
            val at = ps(system(kind, "emitFrom" to 1f)).associateBy { it.index }
            val fly = ps(system(kind, "emitFrom" to 1f, "speed" to 0.5f, "dirSpace" to ParticleSpecs.SPACE_SKIN.toFloat(), "direction" to -90f))
            fly.forEach { q -> val a = at.getValue(q.index); if (far(a) > 0.2f) { val dx = q.x - a.x; val dy = q.y - a.y
                assertTrue("$kind", hypot(dx, dy) < 1f || (dx * a.x + dy * a.y) / (hypot(dx, dy) * hypot(a.x, a.y)) > 0.93f) } }
            assertTrue(fly.any { far(it) > 1.1f })
        }
    }

    @Test fun itsPixels() {
        val l = ps(system(ParticleSpecs.EMITTER_PICTURE, "emitColor" to 1f))
        l.filter { abs(it.x) > 4f }.forEach { val c = it.color; assertTrue(Integer.toHexString(c), if (it.x < 0) Color.red(c) > 200 && Color.blue(c) < 60 else Color.blue(c) > 200 && Color.red(c) < 60) }
        // red is brighter than blue: more of them there
        val bright = ps(system(ParticleSpecs.EMITTER_PICTURE, "emitBy" to 1f)); assertTrue(bright.count { it.x < 0 } > bright.size * 0.7f)
        val dark = ps(system(ParticleSpecs.EMITTER_PICTURE, "emitBy" to 2f)); assertTrue(dark.count { it.x > 0 } > dark.size * 0.55f)
    }

    @Test fun whereThePictureIsInTheScene() {
        val on = Matrix().apply { setTranslate(100f, -30f) }
        ps(system(ParticleSpecs.EMITTER_PICTURE, "emitOn" to 1f, "emitW" to 0.1f), EmitterPicture(disc, on)).forEach { assertTrue("${it.x} ${it.y}", hypot(it.x - 160f, it.y - 30f) in 18f..57f) }
    }

    @Test fun aShape() {
        val circle = ParticleSpecs.SHAPES.indexOf("Star").coerceAtLeast(0)
        val el = system(ParticleSpecs.EMITTER_SHAPE, "emitShape" to (ParamPick.BASE + circle).toFloat())
        val l = ps(el, null); assertTrue(l.size > 100); l.forEach { assertTrue(abs(it.x) <= frame / 2 && abs(it.y) <= frame / 2) }
        // (a star's corners of its box are empty)
        assertTrue(l.none { it.x > 0.35f * frame && it.y > 0.44f * frame })
        val map = EmitterMap.of(el, null)!!; assertTrue(map.skin(el, 100).size in 50..100)
    }

    /** For eyes: where they are born and which way they fly, everywhere on the shape and on its skin. */
    @Test fun sheet() {
        val dir = System.getenv("SHEET_DIR") ?: return
        val names = listOf("Circle", "Star", "Heart", "Ring", "Triangle", "Snowflake", "Smoke puff", "Square")
        val n = 300; val out = Bitmap.createBitmap(names.size * n, 3 * n, Bitmap.Config.ARGB_8888); val c = android.graphics.Canvas(out); c.drawColor(Color.BLACK)
        val p = android.graphics.Paint(1).apply { color = Color.WHITE }
        names.forEachIndexed { x, nm -> for (row in 0..2) {
            val set = listOf("count" to 1500f, "emitW" to 0.7f, "emitH" to 0.7f, "emitShape" to (ParamPick.BASE + ParticleSpecs.SHAPES.indexOf(nm)).toFloat()) + (if (row > 0) listOf("emitFrom" to 1f) else emptyList()) +
                if (row == 2) listOf("speed" to 0.12f, "speedVar" to 0f, "dirSpace" to ParticleSpecs.SPACE_SKIN.toFloat()) else emptyList()
            ParticleSystem(n.toFloat()).simulate(system(ParticleSpecs.EMITTER_SHAPE, *set.toTypedArray()), 0.5f).forEach { c.drawCircle(x * n + n / 2f + it.x, row * n + n / 2f + it.y, 0.8f, p) }
        } }
        java.io.File(dir, "emit.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun oldSystemsStay() {
        // the emitters there were do not look at the new settings
        for (k in 0..5) assertEquals(ps(system(k)).map { it.x to it.y }, ps(system(k, "emitFrom" to 1f, "skinWidth" to 20f, "emitColor" to 1f)).map { it.x to it.y })
        assertEquals("", Element(id = "p", kind = ElementKind.PARTICLES).particleEmitter)
    }

    @Test fun renderedOnTheElement() {
        val src = ImageSource { PreparedImage(disc, null) }
        fun doc(x: Float) = AnimDoc(version = 2, elements = listOf(
            Element(id = "s", name = "pic", kind = ElementKind.IMAGE, image = "a.png", visible = false, transform = Transform(x = x, size = 0.4f)),
            system(ParticleSpecs.EMITTER_PICTURE, "emitOn" to 1f, "size" to 0.03f).copy(particleEmitter = "s"),
        ))
        fun middle(x: Float): Float { val b = FrameRenderer(160, allowGpu = false).render(src, doc(x), 3, 12); var s = 0f; var n = 0; for (yy in 0 until 160) for (xx in 0 until 160) if (Color.alpha(b.getPixel(xx, yy)) > 60) { s += xx; n++ }; assertTrue("$n", n > 50); return s / n / 160f }
        assertEquals(0.3f, middle(0.3f), 0.05f); assertEquals(0.7f, middle(0.7f), 0.05f)
    }
}
