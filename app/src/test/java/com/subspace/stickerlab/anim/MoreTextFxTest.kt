package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModSpecs
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.TextSettings
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertTrue
import kotlin.math.abs
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Every new text effect draws at several loop times without throwing, and draws something; writes a sheet. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MoreTextFxTest {
    private val newTypes = ModType.entries.filter { it.ordinal >= ModType.TEXT_SCRAMBLE.ordinal && ModSpecs.spec(it).group == ModGroup.TEXT }
    private val times = floatArrayOf(0.05f, 0.2f, 0.45f, 0.7f, 0.9f)

    @Test
    fun everyNewTextEffectDraws() {
        assertTrue(newTypes.size >= 22)
        val l = TextPictures.layout(TextSettings(text = "Hey 42!\nso cool", colorArgb = Color.rgb(255, 140, 40), outlineArgb = Color.BLACK, outline = 0.3f), 200)
        val cw = l.w + 40; val chh = l.h + 40
        val sheet = Bitmap.createBitmap(cw * times.size, chh * newTypes.size, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet)
        sc.drawColor(Color.rgb(200, 200, 210))
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.BLACK }
        val failures = mutableListOf<String>()
        for ((row, type) in newTypes.withIndex()) {
            val m = VisualMod.create(type)
            for ((col, t) in times.withIndex()) {
                val b = Bitmap.createBitmap(cw, chh, Bitmap.Config.ARGB_8888)
                val c = Canvas(b); c.translate(20f, 20f)
                try {
                    TextFx.draw(c, l, listOf(m), t)
                } catch (e: Throwable) {
                    failures += "$type at $t: $e"; continue
                }
                sc.drawBitmap(b, (col * cw).toFloat(), (row * chh).toFloat(), null)
            }
            sc.drawText(type.name, 2f, row * chh + 12f, label)
        }
        File("build/render-check").mkdirs()
        File("build/render-check/more-text.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    /** Those that change on purpose every few frames (a new random look each step): no smooth seam to check. */
    private val stepped = setOf(
        ModType.TEXT_BOIL, ModType.TEXT_DISCO, ModType.TEXT_MOCKING, ModType.TEXT_LEET, ModType.TEXT_SLOT, ModType.TEXT_MATRIX, ModType.TEXT_ANGRY,
        ModType.TEXT_EXTRAS, // (sparks, by default)
    )

    private fun render(l: TextPictures.TextLayout, m: VisualMod, t: Float): IntArray {
        val b = Bitmap.createBitmap(l.w + 160, l.h + 160, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); c.translate(80f, 80f)
        TextFx.draw(c, l, listOf(m), t)
        return IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
    }

    private fun differing(a: IntArray, b: IntArray): Int = a.indices.count { i ->
        val p = a[i]; val q = b[i]
        abs(Color.alpha(p) - Color.alpha(q)) > 60 || abs(Color.red(p) - Color.red(q)) > 60 || abs(Color.green(p) - Color.green(q)) > 60 || abs(Color.blue(p) - Color.blue(q)) > 60
    }

    @Test
    fun thirdSetMovesAndLoopsSeamlessly() {
        val third = ModType.entries.filter { it.ordinal >= ModType.TEXT_BOUNCE_ROW.ordinal && ModSpecs.spec(it).group == ModGroup.TEXT }
        assertTrue(third.size >= 50)
        val l = TextPictures.layout(TextSettings(text = "Hello 42", colorArgb = Color.rgb(255, 140, 40), outlineArgb = Color.BLACK, outline = 0.2f), 160)
        val problems = mutableListOf<String>()
        for (type in third) {
            val m = VisualMod.create(type)
            val start = render(l, m, 0f)
            if (listOf(0.13f, 0.31f, 0.52f, 0.77f).none { differing(start, render(l, m, it)) > 30 }) problems += "$type does not change"
            if (type !in stepped) {
                val d = differing(start, render(l, m, 0.99995f))
                if (d > start.size / 400) problems += "$type: the loop's end does not meet its start ($d px)"
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}
