package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** The camera lenses: every setting does something, the loop closes, the shaders draw what the CPU draws. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LensFxTest {
    private val s = 160
    private val photo = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888).also { b ->
        val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, s.toFloat(), intArrayOf(0xFF3A78C8.toInt(), 0xFFF0B070.toInt(), 0xFF2F6040.toInt()), null, Shader.TileMode.CLAMP); c.drawPaint(p); p.shader = null
        p.color = Color.WHITE; p.strokeWidth = 1.5f
        for (k in 1..7) { c.drawLine(20f * k, 0f, 20f * k, 160f, p); c.drawLine(0f, 20f * k, 160f, 20f * k, p) }
        p.color = 0xFFE03050.toInt(); c.drawCircle(60f, 70f, 22f, p); p.color = 0xFFFFE040.toInt(); c.drawRect(95f, 50f, 130f, 110f, p); p.color = Color.BLACK; p.textSize = 26f; c.drawText("Rg", 46f, 80f, p)
    }
    private fun ctx(t: Float) = EffectContext(s, s, t, s.toFloat(), BitmapLayer(photo.copy(Bitmap.Config.ARGB_8888, true)), PointF(80f, 80f), 80f, RectF(0f, 0f, 160f, 160f), seed = 5)
    private fun draw(m: Effect, t: Float) = (EffectRenderer(s, s).apply(listOf(m), ctx(t)) as BitmapLayer).bitmap
    private fun px(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
    private fun far(a: IntArray, b: IntArray): Float { var n = 0L; for (i in a.indices) for (k in intArrayOf(0, 8, 16, 24)) n += abs((a[i] shr k and 255) - (b[i] shr k and 255)); return n / (a.size * 4f) }
    private val plain = Lenses.ALL.map { Effect.create(it.type).copy(id = "m") }
    private val all = plain.flatMap { m -> listOf(m.spec.label to m) + FxVariants.of(m.type, emptyList()).filter { it.name != m.spec.label }.map { it.name to FxVariants.apply(m, it) } }.distinctBy { it.first }

    @Test fun drawnAndLooping() {
        val bad = ArrayList<String>()
        for ((name, m) in all) {
            val a = px(draw(m, 0.2f))
            if (far(a, px(photo)) < 1.5f) bad += "$name does nothing"
            val e = 0.004f
            val steps = listOf(-2, -1, 0, 1, 2).map { px(draw(m, (it * e + 1f) % 1f)) }.zipWithNext { x, y -> far(x, y) }
            if (max(steps[1], steps[2]) > 2f * max(steps[0], steps[3]) + 0.6f) bad += "$name jumps $steps"
            if (a.any { it ushr 24 < 250 }) bad += "$name has holes"
        }
        System.getenv("SHEET_DIR")?.let { dir ->
            File(dir).mkdirs()
            for ((page, part) in all.chunked(24).withIndex()) {
                val sheet = Bitmap.createBitmap(8 * (s + 4), 3 * (s + 22), Bitmap.Config.ARGB_8888); val c = Canvas(sheet); c.drawColor(0xFF202024.toInt()); val p = Paint().apply { color = Color.WHITE; textSize = 13f }
                part.forEachIndexed { i, (name, m) -> val x = i % 8 * (s + 4f); val y = i / 8 * (s + 22f); c.drawBitmap(draw(m, 0.2f), x, y + 18f, null); c.drawText(name, x + 3, y + 14f, p) }
                File(dir, "lens$page.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 90, it) }
            }
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun shadersDrawTheSame() {
        val bad = ArrayList<String>()
        for ((name, m) in all) for (past in 0..4) {
            val fx = m.withParam("past", past.toFloat())
            val t = 0.13f
            val g = Gx(EffectRenderer(s, s), fx, ctx(t))
            val src = GpuPasses.sources().getValue("pass ${m.type}")
            val sh = RuntimeShader(src)
            with(GpuGen) { sh.common(g, LensShaders.PORTS.getValue(m.type)) }
            sh.setFloatUniform("wh", s.toFloat(), s.toFloat())
            sh.setInputShader("content", BitmapShader(photo, Shader.TileMode.DECAL, Shader.TileMode.DECAL).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
            val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); val c = Canvas(out)
            Class.forName("android.graphics.BaseCanvas").getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(c, true)
            c.drawPaint(Paint().apply { shader = sh })
            val d = far(px(out), px(draw(fx, t)))
            if (d > 1.6f) bad += "$name past $past: $d"
            if (past == 0) println("%-24s gpu/cpu %.2f".format(name, d))
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun everySettingShows() {
        val bad = ArrayList<String>()
        for (m0 in plain) for (sp in m0.spec.params) {
            // a setting that hangs on another is tried with that one on
            val m = sp.visible?.let { v -> (listOf(m0) + m0.spec.params.flatMap { q -> listOf(m0.withParam(q.key, q.max)) }).firstOrNull { c -> v { k -> c.p(k) } } } ?: m0
            val with = if (sp.key == "past") m.withParam("amount", 1f).withParam("x", 0.1f).withParam("shrink", 1f).withParam("hollow", 1f) else if (sp.key == "seed") m.withParam("miss", 1f) else if (sp.key == "colors") m.withParam("fringe", 1f) else m
            // (half a turn of a square is no change)
            val moved = if (sp.max == 180f) with.p(sp.key) + 25f else if (with.p(sp.key) == sp.max) sp.min else sp.max
            val d = listOf(0.07f, 0.31f, 0.6f).maxOf { far(px(draw(with, it)), px(draw(with.withParam(sp.key, moved), it))) }
            if (d < 0.25f) bad += "${m0.type} ${sp.key}: $d"
            println("%-14s %-10s %.2f".format(m0.type, sp.key, d))
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    private fun max(a: Float, b: Float) = kotlin.math.max(a, b)
    private fun Effect.withParam(k: String, v: Float) = copy(params = params + (k to v))
}
