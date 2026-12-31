package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.FxVariants
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** Water, waves, smoke and self-made stripes: the loop closes, any order of the frames gives the same ones, and the shaders draw what the CPU draws. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SimFxTest {
    private val s = 240
    private val types = listOf(EffectType.SIM_WATER, EffectType.SIM_LENS, EffectType.SIM_LENS_BG, EffectType.SIM_WAVES, EffectType.SIM_SMOKE, EffectType.SIM_INK, EffectType.SIM_WAVES_BG, EffectType.SIM_SMOKE_BG, EffectType.SIM_INK_BG)
    private val shape = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888).also { b ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val c = Canvas(b)
        p.shader = LinearGradient(50f, 50f, 190f, 190f, intArrayOf(0xFF2255CC.toInt(), 0xFF44BBAA.toInt(), 0xFFEEAA44.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(40f, 40f, 200f, 200f, 30f, 30f, p)
        p.shader = null; p.color = Color.WHITE; p.strokeWidth = 3f
        for (k in 1..7) { c.drawLine(40f + 20 * k, 40f, 40f + 20 * k, 200f, p); c.drawLine(40f, 40f + 20 * k, 200f, 40f + 20 * k, p) }
    }

    private fun ctx(t: Float) = EffectContext(s, s, t, s.toFloat(), BitmapLayer(shape.copy(Bitmap.Config.ARGB_8888, true)), PointF(120f, 120f), 80f, RectF(40f, 40f, 200f, 200f), seed = 5).also { it.movers = { _, _ -> round } }
    /** Something round that circles. */
    private val round = Movers.of(listOf(Mover(
        Array(Mover.POSES) { val a = TAU * it / Mover.POSES; floatArrayOf(0.12f, 0f, 0.5f + 0.27f * kotlin.math.cos(a), 0f, 0.12f, 0.5f + 0.27f * kotlin.math.sin(a)) },
        FloatArray(Mover.M * Mover.M) { val x = it % Mover.M - 11.5f; val y = it / Mover.M - 11.5f; if (x * x + y * y < 132f) 1f else 0f },
    )))
    private fun draw(m: Effect, t: Float) = (EffectRenderer(s, s).apply(listOf(m), ctx(t)) as BitmapLayer).bitmap
    private fun px(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
    /** How much two pictures differ (mean of a channel, 0..255). */
    private fun far(a: IntArray, b: IntArray): Float {
        var n = 0L
        for (i in a.indices) { val p = a[i]; val q = b[i]; val pa = p ushr 24; val qa = q ushr 24
            for (k in intArrayOf(0, 8, 16)) n += abs(((p shr k) and 255) * pa / 255 - ((q shr k) and 255) * qa / 255) }
        return n / (a.size * 3f)
    }

    private fun all(): List<Pair<String, Effect>> = types.flatMap { t ->
        // (with no scene here it bends the element: seen instead of it, not behind it)
        val m = Effect.create(t).copy(id = "m").let { if (t == EffectType.SIM_LENS_BG) it.copy(blend = com.subspace.stickerlab.data.ModBlend.REPLACE) else it }
        listOf(m.spec.label to m) + FxVariants.of(t, emptyList()).drop(1).map { it.name to FxVariants.apply(m, it) }
    }

    @Test fun theyLoopAndMove() {
        val list = all().distinctBy { it.first }
        val bad = ArrayList<String>()
        for ((name, m) in list) {
            LoopSim.clear()
            val t0 = System.nanoTime(); draw(m, 0f); val ms = (System.nanoTime() - t0) / 1e6
            val t1 = System.nanoTime(); draw(m, 0.1f); val each = (System.nanoTime() - t1) / 1e6
            val d = 1f / 48
            // the step over the seam against the ones beside it
            val a = (-3..3).map { px(draw(m, (it * d + 1f) % 1f)) }
            val steps = a.zipWithNext { x, y -> far(x, y) }
            val half = maxOf(far(px(draw(m, 0f)), px(draw(m, 0.5f))), far(px(draw(m, 0f)), px(draw(m, 0.17f))))
            println("%-22s run %6.0f ms, a frame %4.0f ms, steps at the seam %s, half a loop %.1f".format(name, ms, each, steps.joinToString { "%.2f".format(it) }, half))
            if (steps[2] > 1.5f * maxOf(steps[0], steps[5]) + 0.3f || steps[3] > 1.5f * maxOf(steps[0], steps[5]) + 0.3f) bad += "$name jumps"
            if (half < 0.4f) bad += "$name does not move"
        }
        System.getenv("SHEET_DIR")?.let { dir ->
            val cols = 5
            for ((page, part) in list.chunked(7).withIndex()) {
                val sheet = Bitmap.createBitmap(cols * s, part.size * s, Bitmap.Config.ARGB_8888); val c = Canvas(sheet)
                c.drawColor(0xFF50545E.toInt())
                val p = Paint().apply { color = Color.WHITE; textSize = 13f }
                part.forEachIndexed { y, (name, m) ->
                    for (x in 0 until cols) c.drawBitmap(draw(m, x / cols.toFloat()), (x * s).toFloat(), (y * s).toFloat(), null)
                    c.drawText(name, 6f, y * s + 16f, p)
                }
                File(dir).mkdirs(); File(dir, "sims$page.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 90, it) }
            }
        }
        assertTrue("$bad", bad.isEmpty())
    }

    @Test fun anyOrderIsTheSame() {
        for (t in types) {
            val m = Effect.create(t).copy(id = "m")
            val times = listOf(0.7f, 0.1f, 0.95f, 0.4f)
            LoopSim.clear(); val a = times.map { px(draw(m, it)) }
            LoopSim.clear(); val b = times.reversed().map { px(draw(m, it)) }.reversed()
            for (i in times.indices) assertArrayEquals("$t at ${times[i]}", a[i], b[i])
        }
    }

    /** Those that bend can split the colors, and do not unless asked to. */
    private val split = listOf(EffectType.SIM_WATER, EffectType.SIM_LENS, EffectType.SIM_LENS_BG).map { t ->
        "$t split" to Effect.create(t).copy(id = "m").let { it.copy(params = it.params + mapOf("fringe" to 2f, "amount" to 1f)) }
    }

    @Test fun theColorsAreSplit() {
        for ((name, m) in split) {
            val by = far(px(draw(m, 0.3f)), px(draw(m.copy(params = m.params - "fringe"), 0.3f)))
            println("$name: $by")
            assertTrue("$name: $by", by > 0.3f)
        }
    }

    @Test fun theShadersDrawTheSame() {
        for ((name, m) in all().distinctBy { it.first } + split) {
            val t = 0.3f
            val g = Gx(EffectRenderer(s, s), m, ctx(t))
            val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            Class.forName("android.graphics.BaseCanvas").getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(c, true)
            val cpu: Bitmap
            if (m.type == EffectType.SIM_WATER) {
                val sh = SimShaders.water(g)!!
                sh.setInputShader("content", BitmapShader(shape, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
                c.drawPaint(Paint().apply { shader = sh })
                cpu = draw(m, t)
            } else {
                val k = GenFx.kernel(m.type) as GenK.Draw
                cpu = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
                k.f(g, Canvas(cpu), Paint())
                SimPicture.asShader = true
                try { k.f(g, c, Paint()) } finally { SimPicture.asShader = false }
            }
            val d = far(px(cpu), px(out)); val blank = far(px(out), IntArray(s * s))
            println("%-22s shader and CPU differ by %.2f of 255 (drawn: %.1f)".format(name, d, blank))
            assertTrue("$name: $d", d < 2f && blank > 1f)
        }
    }
}
