package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** [GpuDistance.REPAINT]: these effects leave the outline where it is, whatever their settings. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class OutlineKeptTest {
    private val s = 64
    private val shape = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888).also { b ->
        val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 10f, 60f, 60f, intArrayOf(Color.BLACK, Color.RED, Color.CYAN, Color.WHITE), null, Shader.TileMode.CLAMP)
        c.drawOval(8f, 6f, 50f, 40f, p); c.drawRect(30f, 30f, 46f, 60f, p)
    }
    private val solid = shape.outline()
    private fun Bitmap.outline() = BooleanArray(s * s) { (getPixel(it % s, it / s) ushr 24) >= 128 }

    /** The most pixels that change sides with one setting at its least or most, at a few moments. */
    private fun moved(t: EffectType): Int {
        val m = Effect.create(t)
        val sets = listOf(m) + m.spec.params.flatMap { p ->
            val v = if (p.kind == ParamKind.CHOICE || p.kind == ParamKind.BOOL) (p.min.toInt()..minOf(p.max.toInt(), p.min.toInt() + 11)).map { it.toFloat() } else listOf(p.min, p.max)
            v.map { m.copy(params = m.params + (p.key to it)) }
        }
        var worst = 0
        for (k in sets.distinct()) for (at in floatArrayOf(0.1f, 0.6f)) {
            val r = EffectRenderer(s, s)
            val ctx = EffectContext(s, s, at, s.toFloat(), BitmapLayer(shape.copy(Bitmap.Config.ARGB_8888, true)), PointF(29f, 33f), 27f, RectF(8f, 6f, 50f, 60f))
            val out = (r.apply(listOf(k), ctx) as BitmapLayer).bitmap.outline()
            worst = maxOf(worst, out.indices.count { out[it] != solid[it] })
            if (worst > MOST) return worst
        }
        return worst
    }

    @Test fun theyKeepIt() {
        val bad = GpuDistance.REPAINT.associateWith { moved(it) }.filter { it.value > MOST }
        assertEquals(emptyMap<EffectType, Int>(), bad)
        assertTrue(EffectType.GOLD in GpuDistance.REPAINT && EffectType.BLUR !in GpuDistance.REPAINT)
    }

    /** Pixels at the slanted edges (a quarter clear and more is cut again by the layer). */
    private companion object { const val MOST = 40 }
}
