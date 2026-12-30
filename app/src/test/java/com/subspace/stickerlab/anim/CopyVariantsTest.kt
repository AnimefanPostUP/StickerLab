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
import java.io.File
import kotlin.math.abs

/** Copy formation and its variants: every shape and movement is one of its own, and the loop closes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class CopyVariantsTest {
    private val n = 128

    private fun shot(m: Effect, t: Float, s: Int = n, letter: Boolean = false): Bitmap {
        // (an R looks different mirrored and turned)
        val e = if (letter) Element(id = "a", kind = ElementKind.TEXT, text = TextSettings(text = "R", colorArgb = 0xFFFFB020.toInt()), transform = Transform(size = 0.3f), mods = listOf(m)) else Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(size = 0.3f), mods = listOf(m))
        return Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888).also { FrameRenderer(s, allowGpu = false).render({ null }, AnimDoc(version = Migration.VERSION, elements = listOf(e)), t, it) }
    }
    private fun px(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
    private fun off(a: IntArray, b: IntArray): Float {
        var s = 0L
        for (i in a.indices) {
            val x = a[i] ushr 24; val y = b[i] ushr 24
            s += abs(x - y)
            for (sh in intArrayOf(0, 8, 16)) s += abs(((a[i] shr sh) and 0xFF) * x / 255 - ((b[i] shr sh) and 0xFF) * y / 255)
        }
        return s / (4f * a.size)
    }
    private fun with(vararg p: Pair<String, Float>) = Effect.create(EffectType.COPY_FORMATION).let { it.copy(params = it.params + p) }
    private val family get() = FxVariants.families.first { it.head == EffectType.COPY_FORMATION }

    @Test fun everyOptionLooksDifferent() {
        val wrong = ArrayList<String>()
        for (key in listOf("shape", "move", "order", "sizes", "face", "mirror", "look", "layer")) {
            val options = EffectSpecs.spec(EffectType.COPY_FORMATION).param(key)!!.options
            // (a turned grid of many overlapping ones: sizes, facings and layers all show)
            val seen = options.indices.map { o -> listOf(0.1f, 0.37f).map { px(shot(with("count" to 24f, "shape" to 4f, "size" to 0.4f, "look" to 2f, "spread" to if (key == "layer") 0.4f else 0.8f, key to o.toFloat()), it, letter = true)) } }
            for (i in seen.indices) for (j in 0 until i) if (seen[i].indices.all { off(seen[i][it], seen[j][it]) < 0.4f }) wrong += "$key: ${options[i]} looks as ${options[j]}"
        }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    @Test fun everyVariantLoopsAndIsOneOfItsOwn() {
        assertEquals(60, family.variants.size)
        val head = Effect.create(EffectType.COPY_FORMATION); val wrong = ArrayList<String>()
        val seen = family.variants.map { v ->
            val m = FxVariants.apply(head, v)
            val a = px(shot(m, 0f)); val near = px(shot(m, 1f - 1e-4f)); val step = off(px(shot(m, 0.5f)), px(shot(m, 0.5f + 1e-4f)))
            val d = off(a, near); if (d > 1.5f + step * 2f) wrong += "${v.name}: jumps at the end of the loop ($d)"
            v.name to listOf(a, px(shot(m, 0.3f)))
        }
        for (i in seen.indices) for (j in 0 until i) if (seen[i].second.indices.all { off(seen[i].second[it], seen[j].second[it]) < 1f }) wrong += "${seen[i].first} looks as ${seen[j].first}"
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    /** Pictures of all of them, only drawn when SHEET_DIR says where to. */
    @Test fun sheet() {
        val dir = System.getenv("SHEET_DIR") ?: return
        val s = 150; val cols = 10
        val copies = FxVariants.families.filter { it.head in setOf(EffectType.COPY_FORMATION, EffectType.ORBIT_COPIES, EffectType.CHORUS_LINE, EffectType.CROWD_SEA, EffectType.FLOATING_COPIES, EffectType.STACK_COPIES) }
            .flatMap { f -> f.variants.map { FxVariants.apply(Effect.create(f.head), it) to it.name } }
        val hidden = CopyDepth.hideable.map { t -> Effect.create(t).let { it.copy(params = it.params + (CopyDepth.HIDE to 1f)) } to t.name }
        for ((name, list) in listOf("copies" to copies, "hidden" to hidden)) list.chunked(60).forEachIndexed { k, part ->
            val out = Bitmap.createBitmap(cols * s, (part.size + cols - 1) / cols * (s + 14), Bitmap.Config.ARGB_8888); val c = Canvas(out); c.drawColor(0xFF22252B.toInt())
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1; textSize = 11f }
            part.forEachIndexed { i, (m, label) ->
                val x = i % cols * s.toFloat(); val y = i / cols * (s + 14f)
                c.drawBitmap(shot(m, 0.2f, s - 4), x + 2, y, null); c.drawText(label, x + 3, y + s + 8, p)
            }
            File(dir, "$name$k.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        assertTrue(copies.isNotEmpty())
    }
}
