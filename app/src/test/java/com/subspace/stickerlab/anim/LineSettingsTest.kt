package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import com.subspace.stickerlab.data.EffectSpecs
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** "Line thickness" and "Line softness" (GenReg.lineW / lineSoft): softness never comes without thickness, and each really changes the picture. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LineSettingsTest {
    private val size = 160
    private val withLines = EffectType.entries.filter { EffectSpecs.spec(it).param("lineW") != null }

    private fun sticker(): Bitmap {
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 140, 40) }
        Canvas(b).drawOval(50f, 55f, 110f, 115f, p)
        return b
    }

    private fun render(m: Effect, src: Bitmap, t: Float): IntArray {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val ctx = EffectContext(
            size, size, t, size.toFloat(), BitmapLayer(src.copy(Bitmap.Config.ARGB_8888, true)), PointF(80f, 85f), 30f, RectF(50f, 55f, 110f, 115f),
            drawBase = { _, c, p -> c.drawBitmap(src, 0f, 0f, p) },
        )
        EffectRenderer(size, size).apply(listOf(m), ctx).draw(Canvas(out), 0f, 0f, null)
        return IntArray(size * size).also { out.getPixels(it, 0, size, 0, 0, size, size) }
    }

    private fun changed(a: IntArray, b: IntArray) = a.indices.count { a[it] != b[it] }

    @Test fun comeAsAPair() {
        assertTrue("many effects have them", withLines.size > 300)
        for (t in EffectType.entries) if (EffectSpecs.spec(t).param("lineSoft") != null) assertTrue("$t has lineSoft without lineW", EffectSpecs.spec(t).param("lineW") != null)
    }

    @Test fun eachSettingChangesThePicture() {
        val src = sticker()
        val deadW = mutableListOf<String>(); val deadS = mutableListOf<String>()
        for (t in withLines) {
            val base = Effect.create(t)
            var w = false; var s = false
            for (time in floatArrayOf(0.13f, 0.41f, 0.77f, 0.02f)) {
                val a = render(base, src, time)
                if (!w) w = changed(a, render(base.copy(params = base.params + ("lineW" to 3.5f)), src, time)) > 0
                if (!s && base.spec.param("lineSoft") != null) s = changed(a, render(base.copy(params = base.params + ("lineSoft" to 1f)), src, time)) > 0
            }
            if (!w) deadW += t.name
            if (!s && EffectSpecs.spec(t).param("lineSoft") != null) deadS += t.name
        }
        println("LINE-DEAD-W: $deadW")
        println("LINE-DEAD-S: $deadS")
        assertTrue("thickness changes nothing: $deadW\nsoftness changes nothing: $deadS", deadW.isEmpty() && deadS.isEmpty())
    }
}
