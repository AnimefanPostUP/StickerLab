package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Gem sparkles: how many and in what shape, the same on the CPU and as a shader. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GemSparklesTest {
    private val s = 160; private val i = BgStyles.indexOf("Gem sparkles")
    private fun cpu(sparks: FloatArray?, shape: Int? = null) = IntArray(s * s).also {
        val st = BgStyles.get(i)
        BgStyles.renderInto(it, st, s, s, s / 2f, s / 2f, s.toFloat(), 0.3f, 1, 0.4f, 0f, 0.6f, 0.1f, 0, st.colors[0], st.colors[1], st.colors[2], shape, sparks = sparks)
    }
    private fun gpu(sparks: FloatArray?, shape: Int? = null): IntArray {
        val st = BgStyles.get(i)
        val sh = GpuBgStyles.shader(i, s / 2f, s / 2f, s.toFloat(), 0.3f, 1, 0.4f, 0f, 0.6f, 0.1f, 0, st.colors[0], st.colors[1], st.colors[2], shape, sparks = sparks)!!
        val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        Class.forName("android.graphics.BaseCanvas").getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(c, true)
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), Paint().apply { shader = sh })
        return IntArray(s * s).also { b.getPixels(it, 0, s, 0, 0, s, s) }
    }
    private fun lit(a: IntArray) = a.count { (it and 255) > 90 }
    private fun off(a: IntArray, b: IntArray) = a.indices.count { k -> (0..2).any { q -> abs(((a[k] ushr (8 * q)) and 255) - ((b[k] ushr (8 * q)) and 255)) > 24 } } * 100f / a.size

    @Test fun amountAndShape() {
        assertTrue(cpu(null).contentEquals(cpu(floatArrayOf(1f, 0f))))
        assertEquals(0, lit(cpu(floatArrayOf(0f, 0f))))
        val counts = listOf(0.4f, 1f, 2f, 4f).map { lit(cpu(floatArrayOf(it, 0f))) }
        assertEquals("$counts", counts.sorted().distinct(), counts)
        val sheet = Bitmap.createBitmap(s * 7, s * 2, Bitmap.Config.ARGB_8888)
        val looks = BgPicks.SPARKLES.indices.map { floatArrayOf(2f, it.toFloat()) to null } + (floatArrayOf(2f, 0f) to ParticleSpecs.SHAPES.indexOfFirst { it.contains("heart", true) })
        val all = looks.mapIndexed { k, (sp, shape) ->
            val a = cpu(sp, shape); val b = gpu(sp, shape)
            sheet.setPixels(a, 0, s, k * s, 0, s, s); sheet.setPixels(b, 0, s, k * s, s, s, s)
            a to b
        }
        System.getenv("SHEET_DIR")?.let { dir -> java.io.File(dir, "gems.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        val base = off(all[0].first, all[0].second)
        for ((k, p) in all.withIndex()) {
            off(p.first, p.second).let { assertTrue("shape $k on the GPU: $it ($base)", it < base * 1.5f + 3f) }
            for (o in 0 until k) assertTrue("$k like $o", off(p.first, all[o].first) > 0.5f)
        }
    }

    @Test fun asAnEffect() {
        val m = Effect.create(EffectType.BACKGROUND).copy(params = mapOf("style" to i.toFloat()))
        fun shot(p: Map<String, Float>) = FrameRenderer(96, allowGpu = false).render(ImageSource { null }, AnimDoc(version = 2, elements = listOf(Element(id = "a", kind = ElementKind.SHAPE, mods = listOf(m.copy(params = m.params + p))))), 2, 8)
        assertTrue(!shot(emptyMap()).sameAs(shot(mapOf("sparkAmount" to 3f)))); assertTrue(!shot(emptyMap()).sameAs(shot(mapOf("sparkShape" to 4f))))
        val spec = EffectSpecs.spec(EffectType.BACKGROUND).param("sparkShape")!!
        assertTrue(spec.visible!!({ if (it == "style") i.toFloat() else 0f })); assertTrue(!spec.visible!!({ if (it == "style") 1f else 0f }))
    }
}
