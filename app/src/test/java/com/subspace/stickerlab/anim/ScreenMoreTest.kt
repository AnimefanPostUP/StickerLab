package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** The screen effects of ScreenMoreFx.kt: each shows, each setting does something, each loop closes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ScreenMoreTest {
    private val s = 96
    private val types = EffectType.entries.filter { it.name.startsWith("SC_") && it.ordinal >= EffectType.SC_COMIC_HALFTONE.ordinal && it.ordinal <= EffectType.SC_BUBBLE_TEA_HUD.ordinal }
    private val inward = EffectType.entries.filter { it.name.startsWith("INWARD_") }

    private fun frame(mods: List<Effect>, t: Float, n: Int = s): Bitmap = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).also {
        val d = AnimDoc(version = Migration.VERSION, elements = listOf(
            Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(x = 0.5f, y = 0.5f, size = 0.8f), mods = mods)))
        FrameRenderer(n, allowGpu = false).render({ null }, d, t, it)
    }
    private fun px(m: Effect?, t: Float) = IntArray(s * s).also { frame(listOfNotNull(m), t).getPixels(it, 0, s, 0, 0, s, s) }
    private fun off(a: IntArray, b: IntArray): Float {
        var d = 0L
        for (i in a.indices) for (q in 0..3) d += abs(((a[i] ushr (8 * q)) and 255) - ((b[i] ushr (8 * q)) and 255))
        return d / (a.size * 4f)
    }

    @Test fun showsAndLoops() {
        assertEquals(20, types.size); assertEquals(20, inward.size)
        val wrong = ArrayList<String>()
        val bare = px(null, 0.2f); val eps = 1f / 512f
        for (t in types) {
            val m = Effect.create(t)
            if (listOf(0.05f, 0.2f, 0.6f).all { off(px(m, it), bare) < 0.5f }) wrong += "$t shows nothing"
            // (only what is shown: the light's tempo and second color have settings of their own once they are on)
            for (p in EffectSpecs.spec(t).params.filter { p -> p.visible?.invoke { k -> m.p(k) } != false }) {
                val v = listOf(p.min, p.max).maxByOrNull { abs(it - m.p(p.key)) }!!
                val other = m.copy(params = m.params + (p.key to v))
                if (listOf(0.05f, 0.18f, 0.33f, 0.6f, 0.77f).all { off(px(m, it), px(other, it)) < 0.03f }) wrong += "$t: ${p.label} does nothing"
            }
            for (c in EffectSpecs.spec(t).colors.filter { it.label != "Second color" }) {
                val other = m.copy(colors = m.colors + (c.key to (m.c(c.key) xor 0xFFFFFF)))
                if (listOf(0.05f, 0.33f, 0.77f).all { off(px(m, it), px(other, it)) < 0.03f }) wrong += "$t: color ${c.label} does nothing"
            }
            // (what jumps by itself, frame by frame or as a flash, may do so here too)
            if (t in setOf(EffectType.SC_LIGHTNING_STORM, EffectType.SC_GLITCH_BARS, EffectType.SC_POLAROID_SNAP, EffectType.SC_ARCADE_BEZEL)) continue
            val seam = off(px(m, 1f - eps), px(m, 0f)); val steps = listOf(0.05f, 0.25f, 0.55f, 0.75f).maxOf { off(px(m, it), px(m, it + eps)) }
            if (seam > steps * 3f + 0.6f) wrong += "$t: seam=$seam > steps=$steps"
        }
        for (t in inward) for (c in EffectSpecs.spec(t).colors) {
            val m = Effect.create(t); val other = m.copy(colors = m.colors + (c.key to (m.c(c.key) xor 0xFFFFFF)))
            if (listOf(0.13f, 0.41f, 0.77f).all { off(px(m, it), px(other, it)) < 0.03f }) wrong += "$t: color ${c.label} does nothing"
        }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    @Test fun sheet() {
        val all = types + inward; val n = 150; val cols = 8
        val out = Bitmap.createBitmap(cols * n, all.size / cols * (n + 14), Bitmap.Config.ARGB_8888); val c = Canvas(out); c.drawColor(0xFF666677.toInt())
        val p = Paint().apply { color = Color.WHITE; textSize = 10f }
        all.forEachIndexed { k, t ->
            val x = (k % cols * n).toFloat(); val y = (k / cols * (n + 14)).toFloat()
            c.drawBitmap(frame(listOf(Effect.create(t)), 0.3f, n), x, y, null); c.drawText(t.name.lowercase(), x + 2, y + n + 11, p)
        }
        File("build/render-check").mkdirs(); File("build/render-check/screen-more.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
