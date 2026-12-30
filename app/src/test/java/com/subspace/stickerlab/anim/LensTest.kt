package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.FxVariants
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.Transform
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** The water that bends what lies below its element: flat water changes nothing (nothing is shown twice, see-through stays see-through), waves do. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LensTest {
    private val s = 200
    private val logo = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).also { b ->
        val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = 0xFFFF4060.toInt(); c.drawRoundRect(4f, 4f, 116f, 116f, 24f, 24f, p)
        p.color = Color.WHITE; p.strokeWidth = 5f
        for (k in 1..5) { c.drawLine(20f * k, 4f, 20f * k, 116f, p); c.drawLine(4f, 20f * k, 116f, 20f * k, p) }
    }
    private val disc = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).also { Canvas(it).drawCircle(60f, 60f, 56f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF202020.toInt() }) }
    private val logoPic = PreparedImage(logo, null); private val discPic = PreparedImage(disc, null)
    private val src = ImageSource { if (it.id == "g") discPic else logoPic }
    private val orbit = MotionSettings(orbit = Fx(true, 0.4f, 1, 1f))

    private fun el(id: String, image: String, scale: Float, opacity: Float = 1f, mods: List<Effect> = emptyList(), motion: MotionSettings = MotionSettings()) =
        Element(id = id, image = image, transform = Transform(x = 0.5f, y = 0.5f, scale = scale, opacity = opacity), mods = mods, motion = motion)
    private fun px(d: AnimDoc, f: Int = 5) = FrameRenderer(s, allowGpu = false).render(src, d, f).let { b -> IntArray(s * s).also { b.getPixels(it, 0, s, 0, 0, s, s) } }
    /** Mean difference of a premultiplied channel, alpha too. */
    private fun far(a: IntArray, b: IntArray): Float {
        var n = 0L
        for (i in a.indices) { val p = a[i]; val q = b[i]; val pa = p ushr 24; val qa = q ushr 24
            n += abs(pa - qa); for (k in intArrayOf(0, 8, 16)) n += abs(((p shr k) and 255) * pa / 255 - ((q shr k) and 255) * qa / 255) }
        return n / (a.size * 4f)
    }
    /** Every 4 × 4 pixels as one. */
    private fun coarse(a: IntArray): IntArray {
        val n = s / 4
        return IntArray(n * n) { i -> val p = (0 until 16).map { k -> a[(i / n * 4 + k / 4) * s + i % n * 4 + k % 4] }
            val al = p.sumOf { it ushr 24 }.coerceAtLeast(1)
            fun ch(sh: Int) = p.sumOf { ((it shr sh) and 255) * (it ushr 24) } / al
            (al / 16 shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0) }
    }
    private val flat = mapOf("amount" to 0f, "light" to 0f, "tinted" to 0f)
    private fun fx(t: EffectType, p: Map<String, Float> = emptyMap()) = Effect.create(t).copy(id = "m").let { it.copy(params = it.params + p) }
    private fun over(m: Effect, opacity: Float = 1f) = Element(id = "bg", kind = ElementKind.BACKGROUND, mods = listOf(m), transform = Transform(opacity = opacity))
    private val scene = el("a", "logo.png", 0.5f, motion = orbit)
    /** Scenes with a camera that turns and zooms, and without. */
    private fun views(e: List<Element>) = AnimDoc(elements = e).let { d ->
        listOf("plain" to d, "panned" to d.copy(camera = d.camera.copy(lens = mapOf("panX" to 0.12f))), "depth" to d.copy(camera = d.camera.copy(lens = mapOf("panX" to 0.1f, "fov" to 0.6f))))
    }

    @Test fun flatWaterOverAllChangesNothing() {
        for (o in listOf(1f, 0.5f)) for ((a, b) in views(listOf(scene)).zip(views(listOf(scene, over(fx(EffectType.SIM_LENS_BG, flat), o))))) {
            val d = far(px(a.second), px(b.second))
            println("flat, ${a.first}, seen $o: $d")
            assertTrue("${a.first} at $o: $d", d < 0.8f)
        }
    }

    @Test fun theCamerasOfTheseTestsMoveThePicture() {
        val (plain, panned, deep) = views(listOf(scene, el("g", "disc.png", 0.2f))).map { px(it.second) }
        assertTrue(far(plain, panned) > 3f && far(plain, deep) > 3f && far(panned, deep) > 0.5f)
    }

    @Test fun flatGlassShowsWhatIsBelow() {
        // (the first one: the glass is there, but not seen: how deep the others lie goes by how many there are)
        for (o in listOf(1f, 0.5f)) for ((a, b) in views(listOf(scene, el("g", "disc.png", 0.6f, 0f))).zip(views(listOf(scene, el("g", "disc.png", 0.6f, o, listOf(fx(EffectType.SIM_LENS, flat))))))) {
            val d = far(px(a.second), px(b.second))
            // (in depth the camera draws the glass's picture larger or smaller, a little softer: nothing may be anywhere else)
            val c = if (a.first == "depth") far(coarse(px(a.second)), coarse(px(b.second))) else d
            println("glass, ${a.first}, seen $o: $d, coarse $c")
            assertTrue("${a.first} at $o: $d, $c", if (a.first == "depth") c < 0.4f && d < 1.5f else d < 0.8f)
        }
    }

    /** A Panel as the chosen element: it is bent, wherever it is drawn, and shows only in the water. */
    @Test fun aChosenPanelIsBent() {
        fun panel(id: String, motion: MotionSettings = MotionSettings(), c: Long = 0xFF30A060) = Element(id = id, kind = ElementKind.BACKGROUND, motion = motion,
            mods = listOf(fx(EffectType.BACKGROUND, mapOf("speed" to 0f)).copy(id = "p$id", colors = mapOf("c1" to c.toInt(), "c2" to 0xFFFFFFFF.toInt()))))
        val moved = far(px(AnimDoc(elements = listOf(panel("a")))), px(AnimDoc(elements = listOf(panel("a", orbit)))))
        println("a Panel with a motion: $moved")
        // it stands still: water over it is moved by the others
        assertTrue(moved == 0f)
        val d = AnimDoc(elements = listOf(panel("a"), el("b", "logo.png", 0.4f), over(fx(EffectType.SIM_LENS_BG))))
        assertTrue(Movers.elements(d, "bg", Movers.CHOSEN, "a").map { it.id } == listOf("b"))
        assertTrue(com.subspace.stickerlab.data.Masks.choices(d, "bg").map { it.id } == listOf("a", "b"))
        val glass = el("g", "disc.png", 0.8f, 1f, motion = orbit)
        for (t in listOf(EffectType.SIM_LENS, EffectType.SIM_LENS_BG)) for (first in listOf(true, false)) {
            fun show(set: Map<String, Float>, chosen: String?) = fx(t, set + ("bent" to 1f)).copy(cutElement = chosen).let { m ->
                val water = if (t == EffectType.SIM_LENS) glass.copy(mods = listOf(m)) else over(m)
                px(AnimDoc(elements = if (first) listOf(panel("a"), water) else listOf(water, panel("a"))))
            }
            val plain = px(AnimDoc(elements = listOf(panel("a")))); val calm = show(flat, "a"); val wavy = show(flat + ("amount" to 1f), "a"); val none = show(flat, null)
            println("$t first $first: calm ${far(plain, calm)}, wavy ${far(calm, wavy)}, nothing chosen ${far(calm, none)}")
            // (over the whole frame flat water shows it as it is)
            if (t == EffectType.SIM_LENS_BG) assertTrue(far(plain, calm) < 0.6f)
            assertTrue(far(calm, wavy) > 0.3f)
        }
    }

    /** A chosen element that is drawn after the water is seen in it, and only there; its own picture comes back when it is to be shown too. */
    @Test fun aChosenElementIsBentWhereverItIsDrawn() {
        val m = fx(EffectType.SIM_LENS_BG, flat + ("bent" to 1f)).copy(cutElement = "a")
        val sky = Element(id = "sky", kind = ElementKind.BACKGROUND, mods = listOf(Effect.create(EffectType.BACKGROUND).copy(id = "p")))
        fun shown(m: Effect, e: List<Element> = listOf(over(m), scene)) = px(AnimDoc(elements = listOf(sky) + e))
        val plain = px(AnimDoc(elements = listOf(sky, scene)))
        assertTrue(far(plain, shown(m)) < 0.8f)
        val waves = m.copy(params = m.params + ("amount" to 1f))
        val bent = shown(waves); assertTrue(far(plain, bent) > 0.3f)
        // the same as with it below: what is behind stays as it is
        assertTrue(far(bent, shown(waves, listOf(scene, over(waves)))) < 0.01f)
        // shown as well: on top of its bent picture
        assertTrue(far(shown(waves.copy(params = waves.params + ("bentHide" to 0f))), bent) > 0.2f)
        assertTrue(far(px(AnimDoc(elements = listOf(sky))), shown(m.copy(cutElement = null), listOf(over(m.copy(cutElement = null))))) < 0.01f)
    }

    @Test fun wavesBendIt() {
        for (t in listOf(EffectType.SIM_LENS, EffectType.SIM_LENS_BG)) for (v in FxVariants.of(t, emptyList())) {
            val m = FxVariants.apply(fx(t), v).let { it.copy(id = "m", params = it.params + ("tinted" to 0f) + ("light" to 0f)) }
            val with = AnimDoc(elements = listOf(scene, if (t == EffectType.SIM_LENS) el("g", "disc.png", 0.8f, 1f, listOf(m), orbit) else over(m)))
            val d = far(px(AnimDoc(elements = listOf(scene))), px(with))
            println("%-24s %.2f".format(v.name, d))
            assertTrue("${v.name}: $d", d > 0.7f)
        }
    }

    @Test fun pictures() {
        val dir = System.getenv("SHEET_DIR") ?: return
        val back = Element(id = "sky", kind = ElementKind.BACKGROUND, mods = listOf(Effect.create(EffectType.BACKGROUND).copy(id = "p")))
        val list = listOf(EffectType.SIM_LENS, EffectType.SIM_LENS_BG).flatMap { t -> FxVariants.of(t, emptyList()).map { it.name to FxVariants.apply(fx(t), it).copy(id = "m") } }
        val sheet = Bitmap.createBitmap(5 * s, list.size * s, Bitmap.Config.ARGB_8888); val c = Canvas(sheet)
        c.drawColor(0xFF50545E.toInt())
        val p = Paint().apply { color = Color.YELLOW; textSize = 13f }
        list.forEachIndexed { y, (name, m) ->
            val top = if (m.type == EffectType.SIM_LENS) el("g", "disc.png", 0.8f, 1f, listOf(m)) else over(m)
            for (x in 0 until 5) {
                val d = AnimDoc(elements = if (x < 3) listOf(back, scene, top) else listOf(scene, top))
                c.drawBitmap(FrameRenderer(s, allowGpu = false).render(src, d, x * 5), (x * s).toFloat(), (y * s).toFloat(), null)
            }
            c.drawText(name, 6f, y * s + 16f, p)
        }
        File(dir).mkdirs(); File(dir, "lens.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 90, it) }
    }
}
