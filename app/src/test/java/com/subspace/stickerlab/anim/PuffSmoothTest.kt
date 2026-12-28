package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Puffy and Inflate bevel on an uneven outline: a smooth bulge, no folds running in from its bumps. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PuffSmoothTest {
    private val n = 320
    private fun radius(a: Float) = n * (0.33f + 0.012f * sin(a * 31f) + 0.008f * sin(a * 53f))

    private fun blob() = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).also { b ->
        val p = Path()
        for (k in 0..720) { val a = (k / 720f * 2f * PI).toFloat(); val r = radius(a); if (k == 0) p.moveTo(n / 2f + r * cos(a), n / 2f + r * sin(a)) else p.lineTo(n / 2f + r * cos(a), n / 2f + r * sin(a)) }
        Canvas(b).drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD8A030.toInt() })
    }

    private val prep by lazy { PreparedImage(blob(), null) }

    private fun draw(type: EffectType, smooth: Float): Bitmap {
        val m = Effect.create(type).let { it.copy(params = it.params + ("smooth" to smooth)) }
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val el = Element(id = "a", mods = listOf(m), transform = Transform(size = 1f))
        FrameRenderer(n, allowGpu = false).render({ prep }, AnimDoc(version = 2, elements = listOf(el)), 0f, out)
        return out
    }

    /** How uneven the light is along a ring inside the outline, from one place to the next few. */
    private fun folds(b: Bitmap): Float {
        val r = n * 0.25f
        val l = FloatArray(720) { k -> val a = (k / 720f * 2f * PI).toFloat(); val c = b.getPixel((n / 2f + r * cos(a)).toInt(), (n / 2f + r * sin(a)).toInt()); (Color.red(c) + Color.green(c) + Color.blue(c)) / 3f }
        return l.indices.map { k -> kotlin.math.abs(l[k] - (l[(k + 710) % 720] + l[(k + 10) % 720]) / 2f) }.average().toFloat()
    }

    @Test fun noFoldsFromTheOutline() {
        val sheet = Bitmap.createBitmap(n * 4, n, Bitmap.Config.ARGB_8888); sheet.eraseColor(Color.DKGRAY)
        for ((i, t) in listOf(EffectType.PUFFY, EffectType.INFLATE_BEVEL).withIndex()) {
            val before = draw(t, 0.17f); val now = draw(t, 0.5f)
            Canvas(sheet).drawBitmap(before, n * 2f * i, 0f, null); Canvas(sheet).drawBitmap(now, n * (2f * i + 1), 0f, null)
            println("$t ${folds(before)} ${folds(now)}")
            assertTrue("$t ${folds(before)} ${folds(now)}", folds(now) < folds(before) * 0.6f)
        }
        System.getenv("SHEET_DIR")?.let { d -> java.io.File(d, "puff.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
}
