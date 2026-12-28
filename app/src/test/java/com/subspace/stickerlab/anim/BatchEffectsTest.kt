package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLog
import java.io.File
import kotlin.math.abs

/**
 * The effects of `ext/Batch*Fx.kt`: each draws, loops without a jump, works on a
 * small element (a camera zoomed out) and on a layer with room around the frame, and its GPU shader
 * compiles. Contact sheets in build/render-check/batch-N.png. To check only some, list their names
 * (one per line or space separated) in app/build/batch.txt.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BatchEffectsTest {
    private val types: List<EffectType> by lazy {
        val f = File("build/batch.txt")
        if (f.exists()) f.readText().split(Regex("\\s+")).filter { it.isNotBlank() }.map { EffectType.valueOf(it) }
        else EffectType.entries.filter { it.ordinal >= EffectType.DUOTONE_OFFSET.ordinal && it != EffectType.MASK }
    }

    private fun sticker(size: Int, scale: Float): Bitmap {
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.translate(size / 2f, size / 2f); c.scale(scale, scale); c.translate(-80f, -80f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE; c.drawOval(30f, 40f, 130f, 130f, p)
        p.shader = LinearGradient(36f, 46f, 124f, 124f, Color.rgb(255, 190, 40), Color.rgb(220, 40, 90), Shader.TileMode.CLAMP)
        c.drawOval(36f, 46f, 124f, 124f, p); p.shader = null
        p.color = Color.BLACK; c.drawCircle(65f, 78f, 6f, p); c.drawCircle(95f, 78f, 6f, p)
        p.color = Color.rgb(60, 120, 255); c.drawRect(60f, 100f, 100f, 112f, p)
        return b
    }

    private fun render(type: EffectType, src: Bitmap, t: Float, bounds: RectF, frame: RectF? = null): Bitmap {
        val size = src.width
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val fr = frame ?: RectF(0f, 0f, size.toFloat(), size.toFloat())
        val ctx = EffectContext(
            size, size, t, fr.width(), BitmapLayer(src.copy(Bitmap.Config.ARGB_8888, true)),
            PointF(bounds.centerX(), bounds.centerY()), bounds.width() / 2f, bounds,
            drawBase = { _, c, p -> c.drawBitmap(src, 0f, 0f, p) },
            frame = fr, view = if (frame != null) RectF(0f, 0f, size.toFloat(), size.toFloat()) else null,
        )
        ShadowLog.clear()
        EffectRenderer(size, size).apply(listOf(Effect.create(type)), ctx).draw(Canvas(out), 0f, 0f, null)
        ShadowLog.getLogs().firstOrNull { it.msg.startsWith("effect ") && it.msg.endsWith(" failed") }?.let { throw AssertionError(it.msg, it.throwable) }
        return out
    }

    private fun diff(a: Bitmap, b: Bitmap): Double {
        val n = a.width * a.height
        val x = IntArray(n); val y = IntArray(n)
        a.getPixels(x, 0, a.width, 0, 0, a.width, a.height); b.getPixels(y, 0, b.width, 0, 0, b.width, b.height)
        var d = 0L
        for (i in 0 until n) for (sh in intArrayOf(0, 8, 16, 24)) d += abs(((x[i] ushr sh) and 0xFF) - ((y[i] ushr sh) and 0xFF))
        return d / (n * 4.0)
    }

    @Test
    fun batchEffectsWork() {
        val failures = mutableListOf<String>()
        val src = sticker(160, 1f)
        val small = sticker(160, 0.35f)
        val wide = sticker(320, 1f)
        val box = RectF(30f, 40f, 130f, 130f)
        val smallBox = RectF(62.5f, 66f, 97.5f, 97.5f)
        val wideBox = RectF(110f, 120f, 210f, 210f)
        val frame = RectF(80f, 80f, 240f, 240f)
        val gpu = GpuRecolors.sources() + GpuWarps.sources() + GpuPasses.sources()
        val rows = 20
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 11f }
        val bg = Paint().apply { color = Color.rgb(120, 125, 145) }
        for ((page, group) in types.chunked(rows).withIndex()) {
            val sheet = Bitmap.createBitmap(4 * 160, group.size * 160, Bitmap.Config.ARGB_8888)
            val sc = Canvas(sheet)
            sc.drawColor(bg.color)
            for ((row, type) in group.withIndex()) {
                val y = row * 160f
                try {
                    val t0 = System.nanoTime()
                    val a = render(type, src, 0.13f, box)
                    val ms = (System.nanoTime() - t0) / 1_000_000
                    val b = render(type, src, 0.6f, box)
                    if (diff(a, src) < 0.15 && diff(b, src) < 0.15) failures += "$type draws nothing"
                    val jump = diff(render(type, src, 0f, box), render(type, src, 1f, box))
                    if (jump > 1.0) failures += "$type loop jumps ($jump)"
                    val s = render(type, small, 0.13f, smallBox)
                    if (diff(s, small) < 0.02) failures += "$type draws nothing on a small element"
                    val w = render(type, wide, 0.13f, wideBox, frame)
                    sc.drawBitmap(a, 0f, y, null); sc.drawBitmap(b, 160f, y, null); sc.drawBitmap(s, 320f, y, null)
                    sc.drawBitmap(w, null, RectF(480f, y, 640f, y + 160f), Paint(Paint.FILTER_BITMAP_FLAG))
                    println("BATCH $type $ms ms")
                } catch (e: Throwable) {
                    failures += "$type: ${e.stackTraceToString().lines().take(4).joinToString(" | ")}"
                }
                sc.drawText(type.name.lowercase(), 3f, y + 12f, label)
                val k = GenFx.kernel(type)
                if (k is GenK.Recolor || k is GenK.Mask || k is GenK.Warp || k is GenK.Pass) {
                    val key = listOf("recolor $type", "mask $type", "warp $type", "pass $type").firstOrNull { it in gpu }
                    if (key == null) failures += "$type has no GPU port"
                    else runCatching { RuntimeShader(gpu.getValue(key)) }.onFailure { failures += "$type shader: ${it.message}" }
                }
            }
            File("build/render-check").mkdirs()
            File("build/render-check/batch-$page.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
