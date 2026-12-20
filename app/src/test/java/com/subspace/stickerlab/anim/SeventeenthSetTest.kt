package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import com.subspace.stickerlab.data.ModSpecs
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The seventeenth set (copies, city, landscape, space, smoke & fire, debris & objects): every effect moves,
 * its last frame meets its first (a seamless loop), and each theme is written on a contact sheet.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SeventeenthSetTest {
    private val size = 160

    private fun sticker(): Bitmap {
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE; c.drawOval(50f, 55f, 110f, 115f, p)
        p.color = Color.rgb(255, 140, 40); c.drawOval(54f, 59f, 106f, 111f, p)
        p.color = Color.BLACK; c.drawCircle(70f, 78f, 4f, p); c.drawCircle(90f, 78f, 4f, p)
        return b
    }

    private val types = ModType.entries.filter { it.ordinal >= ModType.DEPTH_QUEUE.ordinal && it.ordinal <= ModType.SCRAP_WHIRL.ordinal }
    private val themes = listOf(
        "copies" to (ModType.DEPTH_QUEUE to ModType.TUMBLE_COPIES),
        "city" to (ModType.CITY_SKYLINE to ModType.FLYING_CARS),
        "landscape" to (ModType.ROLLING_HILLS to ModType.CLOUD_SEA),
        "space" to (ModType.RINGED_PLANET to ModType.SPIRAL_GALAXY),
        "smoke-fire" to (ModType.SMOKE_PLUME to ModType.COLOR_SMOKE),
        "debris" to (ModType.FLYING_DEBRIS to ModType.SCRAP_WHIRL),
    )

    /** These only repeat or trail the element's own motion: on a still sticker they hold still too. */
    private val followsElement = setOf(ModType.ECHO_LADDER, ModType.SMOKE_WAKE)

    private fun render(type: ModType, src: Bitmap, t: Float): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val ctx = ModContext(
            size, size, t, size.toFloat(), BitmapLayer(src.copy(Bitmap.Config.ARGB_8888, true)), PointF(80f, 85f), 30f, RectF(50f, 55f, 110f, 115f),
            drawBase = { _, c, p -> c.drawBitmap(src, 0f, 0f, p) },
        )
        ModRenderer(size, size).apply(listOf(VisualMod.create(type)), ctx).draw(Canvas(out), 0f, 0f, null)
        return out
    }

    /** The share of pixels that differ by more than a little in any channel. */
    private fun diff(a: Bitmap, b: Bitmap): Float {
        val pa = IntArray(size * size); val pb = IntArray(size * size)
        a.getPixels(pa, 0, size, 0, 0, size, size); b.getPixels(pb, 0, size, 0, 0, size, size)
        var n = 0
        for (i in pa.indices) {
            val x = pa[i]; val y = pb[i]
            var d = 0
            for (s in intArrayOf(0, 8, 16, 24)) d = maxOf(d, kotlin.math.abs(((x ushr s) and 255) - ((y ushr s) and 255)))
            if (d > 24) n++
        }
        return n / pa.size.toFloat()
    }

    @Test fun hundredFiftyAllListed() {
        assertEquals(150, types.size)
        assertEquals(150, themes.sumOf { (_, r) -> r.second.ordinal - r.first.ordinal + 1 })
        for (t in types) assertTrue("$t has no label", ModSpecs.spec(t).label.isNotBlank())
    }

    @Test fun everyEffectMovesAndLoops() {
        val src = sticker()
        val still = mutableListOf<String>(); val seams = mutableListOf<String>()
        for (type in types) {
            val a = render(type, src, 0f); val z = render(type, src, 1f)
            val m1 = render(type, src, 0.13f); val m2 = render(type, src, 0.41f); val m3 = render(type, src, 0.07f)
            val moved = maxOf(diff(m1, m2), diff(m1, m3))
            if (moved < 0.002f && type !in followsElement) still += "${type.name} (${"%.4f".format(moved)})"
            val seam = diff(a, z)
            if (seam > 0.01f) seams += "${type.name} (${"%.3f".format(seam)})"
        }
        assertTrue("does not move: $still\nloop seam: $seams", still.isEmpty() && seams.isEmpty())
    }

    @Test fun themeSheets() {
        val src = sticker()
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.BLACK }
        val bg = Paint().apply { color = Color.rgb(200, 200, 210) }
        File("build/render-check").mkdirs()
        for ((name, range) in themes) {
            val list = types.filter { it.ordinal in range.first.ordinal..range.second.ordinal }
            val cols = 6; val cw = size * 2
            val sheet = Bitmap.createBitmap(cols * cw, ((list.size + cols - 1) / cols) * (size + 14), Bitmap.Config.ARGB_8888)
            val sc = Canvas(sheet); sc.drawColor(Color.WHITE)
            for ((k, type) in list.withIndex()) {
                val x = (k % cols) * cw.toFloat(); val y = (k / cols) * (size + 14f)
                for ((j, t) in floatArrayOf(0.2f, 0.55f).withIndex()) {
                    sc.drawRect(x + j * size, y + 14f, x + (j + 1) * size, y + 14f + size, bg)
                    sc.drawBitmap(render(type, src, t), x + j * size, y + 14f, null)
                }
                sc.drawText(ModSpecs.spec(type).label, x + 3f, y + 11f, tp)
            }
            File("build/render-check/seventeenth-$name.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
