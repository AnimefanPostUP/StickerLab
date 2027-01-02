package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectSpecs
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Migration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** The thickness and the patterns of the effects made of lines ([linePattern]), and the previews of palettes ([PalettePreviews]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class)
class LinePatternTest {
    private val specs = EffectSpecs.types.map { EffectSpecs.spec(it) }
    private val patterned = specs.filter { s -> s.param("pattern")?.options?.lastOrNull() == "Own" && s.param("line1") != null }.map { it.type }
    /** Also the ones with a thickness only. */
    private val types = (patterned + specs.filter { s ->
        s.param("lineW") != null && (s.type.name.startsWith("BG_") || s.type.name.startsWith("BG2_") || s.type.name.startsWith("SHAPE_OV_") || s.type.name.startsWith("INWARD_"))
    }.map { it.type }).distinct()

    private val pic: Bitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).also { b ->
        Canvas(b).drawRoundRect(RectF(14f, 30f, 186f, 170f), 50f, 50f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2A2440.toInt() })
    }

    private fun px(m: Effect, t: Float, s: Int = 120): IntArray {
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val doc = AnimDoc(version = Migration.VERSION, elements = listOf(Element(id = "a", kind = ElementKind.IMAGE, mods = listOf(m))))
        FrameRenderer(s, allowGpu = false).render({ PreparedImage(pic, null) }, doc, t, out)
        return IntArray(s * s).also { out.getPixels(it, 0, s, 0, 0, s, s) }
    }

    private fun off(a: IntArray, b: IntArray): Float {
        var s = 0L
        for (i in a.indices) for (sh in intArrayOf(0, 8, 16, 24)) s += abs(((a[i] ushr sh) and 255) - ((b[i] ushr sh) and 255))
        return s / (a.size * 4f)
    }

    private fun Effect.with(vararg v: Pair<String, Float>) = copy(params = params + v)

    @Test fun thicknessAndEveryPatternShow() {
        assertTrue("only ${patterned.size} / ${types.size}", patterned.size >= 45 && types.size >= 75)
        val wrong = ArrayList<String>()
        for (t in types) {
            val m = Effect.create(t); val base = px(m, 0.3f)
            if (off(base, px(m.with("lineW" to 2f), 0.3f)) < 0.2f) wrong += "$t: thicker looks the same"
            if (off(base, px(m.with("lineW" to 0.4f), 0.3f)) < 0.1f) wrong += "$t: thinner looks the same"
        }
        for (t in patterned) {
            val m = Effect.create(t); val seen = (0..8).map { px(m.with("pattern" to it.toFloat(), "bend" to 0.5f, "gaps" to 0.4f, "size" to 0.9f), 0.3f) }
            for (a in seen.indices) for (b in 0 until a) if (off(seen[a], seen[b]) < 0.05f) wrong += "$t: pattern $a looks like $b"
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun theyStillLoop() {
        val wrong = ArrayList<String>(); val eps = 1f / 512f
        for (t in (types + EffectType.entries.filter { it.name.startsWith("SHAPE_OV_") }).distinct()) for (p in if (t in patterned) listOf(0f, 1f, 4f, 5f, 6f) else listOf(0f)) {
            val m = Effect.create(t).with("pattern" to p)
            val seam = off(px(m, 1f - eps), px(m, 0f))
            val steps = listOf(0.05f, 0.25f, 0.55f, 0.75f).maxOf { off(px(m, it), px(m, it + eps)) }
            if (seam > steps * 3f + 0.6f) wrong += "$t pattern $p: seam=$seam > steps=$steps"
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun contourSettingsWork() {
        val wrong = ArrayList<String>()
        for (t in EffectType.entries.filter { it.name.startsWith("SHAPE_OV_") }) {
            val m = Effect.create(t); val spec = EffectSpecs.spec(t)
            for (s in spec.params.filter { it.visible == null }) {
                val v = listOf(s.min, s.max).maxByOrNull { abs(it - m.p(s.key)) }!!
                if (listOf(0.13f, 0.41f, 0.77f).all { off(px(m, it), px(m.with(s.key to v), it)) < 0.03f }) wrong += "$t: ${s.label} does nothing"
            }
            for (c in spec.colors) if (listOf(0.13f, 0.41f, 0.77f).all { off(px(m, it), px(m.copy(colors = m.colors + (c.key to 0xFF00FF00.toInt())), it)) < 0.03f }) wrong += "$t: ${c.label} does nothing"
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun palettesShowTheirColors() {
        val found = specs.flatMap { s -> s.params.filter { PalettePreviews.has(s.type, it.key) }.map { s to it } }
        assertEquals(20, found.size)
        for ((s, p) in found) {
            val cols = p.options.indices.map { PalettePreviews.of(s.type, p.key, it)?.toList() }
            // (only what the user colors has none, and that comes last)
            assertTrue("${s.type} ${cols.map { it?.size }}", cols.dropLast(1).all { it != null && it.size >= 2 } && cols.filterNotNull().distinct().size == cols.count { it != null })
            assertTrue("${s.type}", cols.filterNotNull().flatten().all { it ushr 24 == 255 })
        }
    }

    @Test fun sheet() {
        fun sheet(name: String, cells: List<Pair<String, Effect>>, cols: Int) {
            val s = 120; val b = Bitmap.createBitmap(cols * (s + 4), (cells.size + cols - 1) / cols * (s + 16), Bitmap.Config.ARGB_8888); val c = Canvas(b); c.drawColor(Color.WHITE)
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f }
            cells.forEachIndexed { k, (n, m) ->
                val x = k % cols * (s + 4f); val y = k / cols * (s + 16f)
                c.drawBitmap(Bitmap.createBitmap(px(m, 0.3f, s), s, s, Bitmap.Config.ARGB_8888), x, y, null); c.drawText(n, x + 2, y + s + 11, text)
            }
            File("build/render-check").apply { mkdirs() }.resolve("$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        sheet("lines-all", types.map { EffectSpecs.spec(it).label to Effect.create(it) }, 10)
        val few = listOf(EffectType.BG2_GRID_SYNTH, EffectType.BG2_STRIPE_CANDY, EffectType.BG2_RING_SONAR, EffectType.BG2_SPIRAL_CANDY, EffectType.SHAPE_OV_CONTOUR_GRID, EffectType.SHAPE_OV_CONTOUR_STRIPES, EffectType.SHAPE_OV_TOPO_MAP, EffectType.SHAPE_OV_SCAN_CONTOUR)
        sheet("lines-patterns", few.flatMap { t -> val m = Effect.create(t); EffectSpecs.spec(t).param("pattern")!!.options.mapIndexed { i, o -> o to m.with("pattern" to i.toFloat(), "bend" to 0.3f) } + ("×2.5" to m.with("lineW" to 2.5f)) }, 10)
    }
}
