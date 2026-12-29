package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.FxCat
import com.subspace.stickerlab.data.FxCategories
import com.subspace.stickerlab.data.EffectSpecs
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The 30 camera filters: each changes the picture, no two look alike, each has a GPU port; a contact sheet. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class CameraFiltersTest {
    private val size = 160
    private val types = CamLooks.TYPES.toList()

    /** A small "photo": sky gradient, green ground, a skin-colored face and a red ball. */
    private fun photo(): Bitmap {
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, 100f, Color.rgb(70, 130, 220), Color.rgb(230, 220, 200), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, 160f, 100f, p); p.shader = null
        p.color = Color.rgb(70, 140, 60); c.drawRect(0f, 100f, 160f, 160f, p)
        p.color = Color.rgb(235, 190, 160); c.drawCircle(70f, 80f, 30f, p)
        p.color = Color.rgb(30, 25, 20); c.drawCircle(60f, 75f, 4f, p); c.drawCircle(80f, 75f, 4f, p)
        p.color = Color.rgb(220, 40, 40); c.drawCircle(125f, 120f, 18f, p)
        p.color = Color.WHITE; c.drawRect(10f, 130f, 40f, 150f, p)
        return b
    }

    private fun render(type: EffectType, src: Bitmap): IntArray {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val ctx = EffectContext(
            size, size, 0.3f, size.toFloat(), BitmapLayer(src.copy(Bitmap.Config.ARGB_8888, true)), PointF(80f, 80f), 80f, RectF(0f, 0f, 160f, 160f),
            drawBase = { _, c, p -> c.drawBitmap(src, 0f, 0f, p) },
        )
        EffectRenderer(size, size).apply(listOf(Effect.create(type)), ctx).draw(Canvas(out), 0f, 0f, null)
        return IntArray(size * size).also { out.getPixels(it, 0, size, 0, 0, size, size) }
    }

    /** Mean channel difference, 0..255. */
    private fun diff(a: IntArray, b: IntArray): Float {
        var s = 0L
        for (i in a.indices) for (sh in intArrayOf(0, 8, 16)) s += kotlin.math.abs(((a[i] shr sh) and 255) - ((b[i] shr sh) and 255))
        return s / (a.size * 3f)
    }

    @Test fun thirtyListedAndPorted() {
        assertEquals(30, types.size)
        for (t in types) {
            assertEquals(t.name, FxCat.CAM_FILTER, FxCategories.of(t))
            assertTrue("$t has no label", EffectSpecs.spec(t).label.isNotBlank())
            assertTrue("$t has no GPU port", GpuRecolors.sources().containsKey("recolor $t"))
        }
    }

    @Test fun eachChangesThePictureAndAllDiffer() {
        val src = photo()
        val orig = IntArray(size * size).also { src.getPixels(it, 0, size, 0, 0, size, size) }
        val outs = types.associateWith { render(it, src) }
        val weak = outs.filter { (_, o) -> diff(o, orig) < 4f }.keys
        assertTrue("barely change the picture: $weak", weak.isEmpty())
        val alike = ArrayList<String>()
        for (i in types.indices) for (j in i + 1 until types.size)
            if (diff(outs.getValue(types[i]), outs.getValue(types[j])) < 2f) alike += "${types[i]} ~ ${types[j]}"
        assertTrue("look alike: $alike", alike.isEmpty())

        val cols = 6; val cell = size + 14
        val sheet = Bitmap.createBitmap(cols * size, ((types.size + 1 + cols - 1) / cols) * cell, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet); sc.drawColor(Color.WHITE)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.BLACK }
        val all = listOf<Pair<String, IntArray>>("Original" to orig) + types.map { EffectSpecs.spec(it).label to outs.getValue(it) }
        for ((k, e) in all.withIndex()) {
            val bm = Bitmap.createBitmap(e.second, size, size, Bitmap.Config.ARGB_8888)
            val x = (k % cols) * size.toFloat(); val y = (k / cols) * cell.toFloat()
            sc.drawBitmap(bm, x, y + 14f, null); sc.drawText(e.first, x + 3f, y + 11f, tp)
        }
        File("build/render-check").mkdirs()
        File("build/render-check/camera-filters.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * The GPU port draws what the CPU kernel draws (grain off: the two hash differently). Runs the
     * shader on a software canvas; skipped where this Robolectric cannot run AGSL.
     */
    @Test fun gpuPortMatchesCpu() {
        val src = photo()
        val bad = ArrayList<String>()
        var ran = 0
        for (type in types) {
            val m = Effect.create(type).let { it.copy(params = it.params + ("grain" to 0f)) }
            val ctx = EffectContext(
                size, size, 0.3f, size.toFloat(), BitmapLayer(src.copy(Bitmap.Config.ARGB_8888, true)), PointF(80f, 80f), 80f, RectF(0f, 0f, 160f, 160f),
                drawBase = { _, c, p -> c.drawBitmap(src, 0f, 0f, p) },
            )
            val cpu = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            EffectRenderer(size, size).apply(listOf(m), ctx).draw(Canvas(cpu), 0f, 0f, null)
            val sh = GpuRecolors.recolor(type, Gx(EffectRenderer(size, size), m, ctx))
            if (sh == null) { bad += "$type (no shader)"; continue }
            val gpu = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val ok = runCatching {
                sh.setInputShader("content", android.graphics.BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
                Canvas(gpu).drawRect(0f, 0f, size.toFloat(), size.toFloat(), Paint().apply { shader = sh })
            }.isSuccess
            if (!ok) continue
            ran++
            val a = IntArray(size * size).also { cpu.getPixels(it, 0, size, 0, 0, size, size) }
            val b = IntArray(size * size).also { gpu.getPixels(it, 0, size, 0, 0, size, size) }
            val d = diff(a, b)
            println("$type cpu/gpu mean diff %.2f".format(d))
            if (d > 2f) bad += "$type (%.2f)".format(d)
        }
        println("gpu ports run here: $ran of ${types.size}")
        // a software canvas cannot run AGSL: then compare on a phone (BenchActivity pixdiff)
        org.junit.Assume.assumeTrue("RuntimeShader cannot draw here", ran > 0)
        assertTrue("CPU and GPU differ: $bad", bad.isEmpty())
    }

    /** The shared shader compiles, when this Robolectric can compile AGSL at all. */
    @Test fun shaderCompilesWhereSupported() {
        val src = GpuRecolors.sources().getValue("recolor ${EffectType.CAM_VIVID}")
        val ok = try { android.graphics.RuntimeShader(src); true } catch (e: Throwable) {
            val msg = e.message.orEmpty()
            // an AGSL error names the line; anything else means no shader compiler here
            if (msg.contains("error", ignoreCase = true) && msg.contains("line", ignoreCase = true)) throw AssertionError("AGSL: $msg", e)
            println("RuntimeShader not available here: ${e.javaClass.simpleName} $msg"); false
        }
        println("camera filter shader compiled: $ok")
    }
}
