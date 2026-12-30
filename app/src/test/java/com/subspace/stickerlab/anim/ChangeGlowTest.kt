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
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.FxVariants
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.Transform
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** Pixels that change light up ([Moments]): what stands still stays as it is, what moves or changes its color glows, and the loop closes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ChangeGlowTest {
    private val s = 200
    private val pic = PreparedImage(Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).also { b ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = 0xFF903048.toInt(); Canvas(b).drawRoundRect(5f, 5f, 95f, 95f, 20f, 20f, p)
        p.color = 0xFF30A0C0.toInt(); Canvas(b).drawCircle(50f, 50f, 22f, p)
    }, null)
    private val src = ImageSource { pic }
    private val orbit = MotionSettings(orbit = Fx(true, 0.5f, 1, 1f))
    private fun fx(t: EffectType) = Effect.create(t).copy(id = "m")
    private fun el(motion: MotionSettings = MotionSettings(), mods: List<Effect> = emptyList(), id: String = "a") = Element(id = id, image = "a.png", transform = Transform(x = 0.5f, y = 0.5f, scale = 0.35f), motion = motion, mods = mods)
    private fun over(m: Effect) = Element(id = "bg", kind = ElementKind.BACKGROUND, mods = listOf(m))
    private fun px(d: AnimDoc, f: Int = 7) = FrameRenderer(s, allowGpu = false).render(src, d, f).let { b -> IntArray(s * s).also { b.getPixels(it, 0, s, 0, 0, s, s) } }
    private fun far(a: IntArray, b: IntArray) = a.indices.sumOf { i -> (0..2).sumOf { k -> abs(((a[i] shr 8 * k) and 255) * (a[i] ushr 24) - ((b[i] shr 8 * k) and 255) * (b[i] ushr 24)) }.toLong() } / (a.size * 3f * 255)
    private fun all(t: EffectType) = listOf(fx(t)).plus(FxVariants.of(t, emptyList()).drop(1).map { FxVariants.apply(fx(t), it).copy(id = "m") })

    @Test fun whatStandsStillStaysAsItIs() {
        for (m in all(EffectType.CHANGE_GLOW)) assertArrayEquals(px(AnimDoc(elements = listOf(el()))), px(AnimDoc(elements = listOf(el(mods = listOf(m))))))
        for (m in all(EffectType.CHANGE_GLOW_BG)) assertArrayEquals(px(AnimDoc(elements = listOf(el()))), px(AnimDoc(elements = listOf(el(), over(m)))))
    }

    @Test fun whatMovesOrChangesItsColorGlows() {
        val hue = Effect.create(EffectType.HUE_CYCLE).copy(id = "h")
        for ((name, moved) in listOf("moves" to el(orbit), "changes its color" to el(mods = listOf(hue)))) {
            for (m in all(EffectType.CHANGE_GLOW)) {
                val d = far(px(AnimDoc(elements = listOf(moved))), px(AnimDoc(elements = listOf(moved.copy(mods = moved.mods + m)))))
                println("on it, $name: $d"); assertTrue("$name ${m.params}: $d", d > 0.8f)
            }
            for (m in all(EffectType.CHANGE_GLOW_BG)) {
                val d = far(px(AnimDoc(elements = listOf(moved))), px(AnimDoc(elements = listOf(moved, over(m)))))
                println("over it, $name: $d"); assertTrue("$name ${m.params}: $d", d > 0.8f)
            }
        }
        // only what lies behind it is watched
        val front = el(orbit, id = "f")
        assertArrayEquals(px(AnimDoc(elements = listOf(front))), px(AnimDoc(elements = listOf(over(fx(EffectType.CHANGE_GLOW_BG)), front))))
    }

    /** A chosen element counts wherever it is drawn: after the effect too, and alone. */
    @Test fun aChosenElementIsWatched() {
        val m = fx(EffectType.CHANGE_GLOW_BG).copy(params = mapOf("of" to 3f), cutElement = "f")
        val front = el(orbit, id = "f"); val still = el(id = "a").let { it.copy(transform = it.transform.copy(x = 0.2f, y = 0.2f)) }
        fun lit(m: Effect, vararg e: Element) = far(px(AnimDoc(elements = e.toList())), px(AnimDoc(elements = listOf(over(m)) + e)))
        assertTrue(lit(m, still, front) > 0.8f)
        assertEquals(0f, lit(m, still, el(id = "f")), 0.01f)
        assertEquals(0f, lit(m.copy(cutElement = "a"), still, front), 0.01f)
        assertEquals(0f, lit(m.copy(cutElement = null), still, front), 0.01f)
    }

    @Test fun theLoopCloses() {
        val d = AnimDoc(elements = listOf(el(orbit), over(fx(EffectType.CHANGE_GLOW_BG)))); val n = d.output.frames
        val steps = (-3..2).map { far(px(d, Math.floorMod(it, n)), px(d, Math.floorMod(it + 1, n))) }
        println("glow steps $steps")
        assertTrue("$steps", steps.max() < 1.5f * steps.min() + 0.3f)
    }

    @Test fun thePicturesAreKeptUntilTheirPartChanges() {
        fun key(vararg e: Element) = Moments.keyOf(Moments.part(AnimDoc(elements = e.toList()), "bg", Moments.BELOW)!!, "")
        val o = over(fx(EffectType.CHANGE_GLOW_BG))
        assertEquals(key(el(orbit), o), key(el(orbit), o, el(id = "above")))
        assertNotEquals(key(el(orbit), o), key(el(), o))
        assertNotEquals(key(el(orbit), o), key(el(orbit).let { it.copy(transform = it.transform.copy(opacity = 0.5f)) }, o))
    }

    @Test fun theShaderDrawsTheSame() {
        for (m in all(EffectType.CHANGE_GLOW_BG)) {
            val d = AnimDoc(elements = listOf(el(orbit)))
            val r = FrameRenderer(Moments.N, allowGpu = false)
            val ctx = EffectContext(s, s, 0.3f, s.toFloat(), BitmapLayer(Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)), android.graphics.PointF(100f, 100f), 80f, android.graphics.RectF(0f, 0f, 200f, 200f))
            ctx.moments = { _, _ -> Moments("test") { t -> Bitmap.createBitmap(Moments.N, Moments.N, Bitmap.Config.ARGB_8888).also { r.render(src, d, t, it) } } }
            val g = Gx(EffectRenderer(s, s), m, ctx); val k = GenFx.kernel(m.type) as GenK.Draw
            val out = List(2) { Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888) }
            k.f(g, Canvas(out[0]), Paint())
            val c = Canvas(out[1])
            Class.forName("android.graphics.BaseCanvas").getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(c, true)
            SimPicture.asShader = true
            try { k.f(g, c, Paint()) } finally { SimPicture.asShader = false }
            val (a, b) = out.map { o -> IntArray(s * s).also { o.getPixels(it, 0, s, 0, 0, s, s) } }
            println("shader ${far(a, b)}, drawn ${far(b, IntArray(s * s))}")
            assertTrue(far(a, b) < 2f && far(b, IntArray(s * s)) > 0.8f)
        }
    }

    @Test fun pictures() {
        val dir = System.getenv("SHEET_DIR") ?: return
        val hue = Effect.create(EffectType.HUE_CYCLE).copy(id = "h")
        val list = all(EffectType.CHANGE_GLOW).map { m -> listOf(el(orbit, listOf(m))) } + all(EffectType.CHANGE_GLOW_BG).map { m -> listOf(el(orbit), over(m)) } + listOf(listOf(el(mods = listOf(hue)), over(fx(EffectType.CHANGE_GLOW_BG)))) +
            listOf(EffectType.SIM_WAVES_BG to listOf("Speed waves", "Speed lines"), EffectType.SIM_LENS_BG to listOf("The faster, the stronger")).flatMap { (t, names) -> names.map { n -> listOf(0.15f, 0.6f).map { a -> FxVariants.apply(fx(t), FxVariants.of(t, emptyList()).first { it.name == n }).copy(id = "m") to a } } }.flatten()
                .map { (m, a) -> val e = el(MotionSettings(orbit = Fx(true, a, 1, 1f))); if (m.type == EffectType.SIM_LENS_BG) listOf(Element(id = "sky", kind = ElementKind.BACKGROUND, mods = listOf(Effect.create(EffectType.BACKGROUND).copy(id = "p"))), e, over(m)) else listOf(over(m), e) }
        val sheet = Bitmap.createBitmap(8 * s, (list.size + 1) / 2 * s, Bitmap.Config.ARGB_8888); val c = Canvas(sheet)
        c.drawColor(0xFF20242E.toInt())
        list.forEachIndexed { i, e -> for (x in 0 until 4) c.drawBitmap(FrameRenderer(s, allowGpu = false).render(src, AnimDoc(elements = e), x * 6), (i % 2 * 4 + x) * s.toFloat(), (i / 2 * s).toFloat(), null) }
        File(dir).mkdirs(); File(dir, "changes.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 90, it) }
    }
}
