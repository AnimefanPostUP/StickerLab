package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.FxVariants
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Black & white with all its variants: no color where none is meant to stay, no two the same, the loop closes, and the shader draws what the CPU draws. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BlackWhiteFxTest {
    private val s = 200
    private val pic = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888).also { b ->
        val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = SweepGradient(100f, 100f, intArrayOf(-0x10000, -0x100, -0xff0100, -0xff0001, -0xffff01, -0xff01, -0x10000), null); c.drawCircle(100f, 100f, 92f, p)
        p.shader = LinearGradient(40f, 0f, 160f, 0f, Color.BLACK, Color.WHITE, Shader.TileMode.CLAMP); c.drawRect(40f, 80f, 160f, 120f, p)
    }
    private fun ctx(t: Float) = EffectContext(s, s, t, s.toFloat(), BitmapLayer(pic.copy(Bitmap.Config.ARGB_8888, true)), PointF(100f, 100f), 100f, RectF(8f, 8f, 192f, 192f), seed = 5)
    private fun draw(m: Effect, t: Float) = (EffectRenderer(s, s).apply(listOf(m), ctx(t)) as BitmapLayer).bitmap
    private fun px(b: Bitmap) = IntArray(s * s).also { b.getPixels(it, 0, s, 0, 0, s, s) }
    private fun far(a: IntArray, b: IntArray) = a.indices.sumOf { i -> intArrayOf(0, 8, 16).sumOf { k -> abs((a[i] shr k and 255) - (b[i] shr k and 255)) } } / (a.size * 3f)
    private val all = FxVariants.of(EffectType.BLACK_WHITE, emptyList()).map { it.name to FxVariants.apply(Effect.create(EffectType.BLACK_WHITE).copy(id = "m"), it) }

    @Test fun variants() {
        assertTrue("${all.size}", all.size >= 50)
        val bad = ArrayList<String>()
        val first = all.map { (n, m) -> n to px(draw(m, 0.15f)) }
        for ((i, a) in first.withIndex()) {
            val m = all[i].second
            for (j in 0 until i) if (far(a.second, first[j].second) < 0.6f) bad += "${a.first} = ${first[j].first}"
            // (toned ones have a dark and a light color of their own)
            if (m.colors.isEmpty() && m.p("left") == 0f && m.i("back") == 0 && m.p("keep") == 0f && a.second.any { c -> maxOf(abs((c shr 16 and 255) - (c shr 8 and 255)), abs((c shr 8 and 255) - (c and 255))) > 40 }) bad += "${a.first} has color"
            if (far(px(draw(m, 0f)), px(draw(m, 1f))) > 0.1f) bad += "${a.first} does not close"
            if (LoopPeriod.timeless(m) != (far(px(draw(m, 0.15f)), px(draw(m, 0.42f))) < 0.05f)) bad += "${a.first} timeless ${LoopPeriod.timeless(m)}"
        }
        System.getenv("SHEET_DIR")?.let { dir ->
            val cols = 8; val sheet = Bitmap.createBitmap(cols * s, (all.size + cols - 1) / cols * (s + 18), Bitmap.Config.ARGB_8888); val c = Canvas(sheet); c.drawColor(0xFF50545E.toInt())
            val p = Paint().apply { color = Color.WHITE; textSize = 14f }
            first.forEachIndexed { i, (n, a) -> val x = i % cols * s; val y = i / cols * (s + 18); c.drawBitmap(Bitmap.createBitmap(a, s, s, Bitmap.Config.ARGB_8888), x.toFloat(), y + 18f, null); c.drawText(n, x + 6f, y + 14f, p) }
            java.io.File(dir, "bw.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 90, it) }
        }
        assertTrue("$bad", bad.isEmpty())
    }

    @Test fun shaderDrawsTheSame() {
        val bad = ArrayList<String>()
        for ((n, m) in all) {
            val g = Gx(EffectRenderer(s, s), m, ctx(0.3f))
            val sh = GpuRecolors.recolor(m.type, g) ?: error("no shader")
            sh.setInputShader("content", BitmapShader(pic, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
            val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); val c = Canvas(out)
            Class.forName("android.graphics.BaseCanvas").getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(c, true)
            c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), Paint().apply { shader = sh })
            val d = far(px(draw(m, 0.3f)), px(out))
            // (its noise is another one of the same kind)
            if (m.p("grain") == 0f && m.i("drawn") != 6 && d > 2.5f) bad += "$n %.2f".format(d)
        }
        assertTrue("$bad", bad.isEmpty())
    }
}
