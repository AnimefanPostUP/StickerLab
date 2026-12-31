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

/** Shape pattern and Line pattern: every option shows, every way to move closes the loop, the variants are all there. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class)
class PatternMakerTest {
    private val n = 100
    private val types = listOf(EffectType.SHAPE_PATTERN, EffectType.LINE_PATTERN)

    private fun shot(m: Effect, t: Float, s: Int = n): Bitmap = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888).also {
        FrameRenderer(s, allowGpu = false).render({ null }, AnimDoc(version = Migration.VERSION, elements = listOf(Element(id = "a", kind = ElementKind.BACKGROUND, mods = listOf(m)))), t, it)
    }
    private fun px(m: Effect, t: Float) = shot(m, t).let { b -> IntArray(n * n).also { b.getPixels(it, 0, n, 0, 0, n, n) } }
    private fun off(a: IntArray, b: IntArray): Float { var s = 0L; for (i in a.indices) for (sh in intArrayOf(0, 8, 16, 24)) s += abs(((a[i] ushr sh) and 255) - ((b[i] ushr sh) and 255)); return s / (4f * a.size) }
    private fun of(type: EffectType, own: Map<String, Float>) = Effect.create(type).let { it.copy(params = it.params + own) }
    private fun options(type: EffectType, key: String) = EffectSpecs.spec(type).param(key)!!.options

    @Test fun everyOptionLooksDifferent() {
        val wrong = ArrayList<String>()
        fun look(type: EffectType, own: Map<String, Float>, vararg keys: String) {
            for (key in keys) {
                // (the second shape beside another one than its own options)
                val with = if (key == "shape2") own + ("shape" to 100f) else own
                val seen = options(type, key).indices.map { o -> listOf(0.13f, 0.34f).map { px(of(type, with + (key to o.toFloat())), it) } }
                for (i in seen.indices) for (j in 0 until i) if (seen[i].indices.all { off(seen[i][it], seen[j][it]) < 0.25f }) wrong += "$type $key: ${options(type, key)[i]} looks as ${options(type, key)[j]}"
            }
        }
        look(EffectType.SHAPE_PATTERN, mapOf("size" to 0.6f, "shapeSize" to 1.2f, "power" to 0.8f, "shape2" to 4f, "growBy" to 0.9f), "shape", "shape2", "mix", "grid", "move", "grow", "spin", "order", "style", "face", "colors", "back")
        look(EffectType.LINE_PATTERN, mapOf("size" to 0.6f, "lineW" to 2f, "power" to 0.8f, "jointSize" to 2.5f), "connect", "form", "lineStyle", "lineMove", "joint", "grid")
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    /** From the last moment to the first one nothing jumps, whatever goes with what. */
    @Test fun everythingLoops() {
        val wrong = ArrayList<String>()
        fun check(m: Effect, what: String) {
            val e = 2e-4f
            val end = off(px(m, 1f - e), px(m, 0f)); val on = maxOf(off(px(m, 0.31f), px(m, 0.31f + e)), off(px(m, 0.62f), px(m, 0.62f + e)))
            if (end > 0.6f + on * 2f) wrong += "$what: $end ($on)"
        }
        val colors = options(EffectType.SHAPE_PATTERN, "colors").size
        for (g in options(EffectType.SHAPE_PATTERN, "grid").indices) for (mv in options(EffectType.SHAPE_PATTERN, "move").indices) for (sp in listOf(1f, -2f)) check(
            of(EffectType.SHAPE_PATTERN, mapOf("grid" to g.toFloat(), "move" to mv.toFloat(), "speed" to sp, "power" to if (sp > 0) 0.2f else 0.9f, "colors" to ((g + mv) % colors).toFloat(), "vary" to 0.5f, "jitter" to 0.4f, "anyTurn" to 1f, "shape2" to 3f,
                "grow" to ((g + mv) % 6).toFloat(), "spin" to ((g + 2 * mv) % 6).toFloat(), "order" to ((mv + sp.toInt() + 6) % 6).toFloat(), "size" to 0.45f)), "shapes grid $g move $mv x$sp")
        for (g in options(EffectType.LINE_PATTERN, "grid").indices) for (j in options(EffectType.LINE_PATTERN, "connect").indices) for (mv in listOf(1 + (g + j) % 4, 5 + (g + j) % 5)) check(
            of(EffectType.LINE_PATTERN, mapOf("grid" to g.toFloat(), "connect" to j.toFloat(), "move" to mv.toFloat(), "form" to (j % 5).toFloat(), "lineStyle" to (g % 5).toFloat(), "lineMove" to ((g + j) % 6).toFloat(), "colors" to 3f, "size" to 0.45f)), "lines grid $g joined $j move $mv")
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    @Test fun variantsAreTheOldOnesAndNew() {
        val wrong = ArrayList<String>()
        for (t in types) {
            val f = FxVariants.families.first { it.head == t }; val all = FxVariants.of(t, emptyList())
            assertEquals(all.size, all.map { it.name }.toSet().size)
            val head = Effect.create(t)
            val seen = f.variants.map { it.name to px(FxVariants.apply(head, it), 0.3f) }
            for (i in seen.indices) for (j in 0 until i) if (off(seen[i].second, seen[j].second) < 0.6f) wrong += "${seen[i].first} looks as ${seen[j].first}"
        }
        // no background of the Cute page is lost: by its name among the variants, and as it was
        val names = FxVariants.of(EffectType.SHAPE_PATTERN, emptyList()).map { it.name }.toSet(); val cute = BgPages.of(FxPage.BG_CUTE)
        for (st in BgStyles.styles) if (st.cat in cute && st.name !in names) wrong += "${st.name} is no variant"
        val old = FxVariants.of(EffectType.SHAPE_PATTERN, emptyList()).first { it.name == "Noodles" }; val made = FxVariants.apply(Effect.create(EffectType.SHAPE_PATTERN), old)
        assertEquals(EffectType.BACKGROUND, made.type); assertEquals(BgStyles.indexOf("Noodles"), made.i("style")); assertTrue(FxVariants.isAt(made, old))
        val st = BgStyles.get(made.i("style"))
        val plain = Effect.create(EffectType.BACKGROUND).copy(params = mapOf("style" to made.p("style")), colors = mapOf("c1" to st.colors[0], "c2" to st.colors[1], "c3" to st.colors[2]))
        assertEquals(0f, off(px(plain, 0.3f), px(made, 0.3f)), 0f)
        // and from there back to the main effect
        val back = FxVariants.of(made, emptyList()); assertEquals(back.size, back.map { it.name }.toSet().size)
        assertEquals(EffectType.SHAPE_PATTERN, FxVariants.apply(made, back.first { it.name == "Shape pattern" }).type); assertTrue(back.any { it.name == "Cat parade" })
        assertTrue(EffectType.BACKGROUND !in FxVariants.merged)
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    /** Fills the frame, or only the element's shape; see-through ground leaves the rest clear. */
    @Test fun whereItIs() {
        for (t in types) {
            assertTrue(px(of(t, emptyMap()), 0.2f).all { it ushr 24 == 255 })
            val clear = px(of(t, mapOf("back" to 1f)), 0.2f); assertTrue("$t", clear.count { it ushr 24 == 0 } > n && clear.count { it ushr 24 > 200 } > n)
            fun on(area: Float) = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888).also { b ->
                val el = Element(id = "a", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()), transform = Transform(size = 0.4f), mods = listOf(of(t, mapOf("area" to area))))
                FrameRenderer(n, allowGpu = false).render({ null }, AnimDoc(version = Migration.VERSION, elements = listOf(el)), 0.2f, b)
            }
            assertEquals(255, on(0f).getPixel(3, 3) ushr 24); assertEquals(0, on(1f).getPixel(3, 3) ushr 24)
        }
    }

    /** Pictures of the variants, only drawn when SHEET_DIR says where to. */
    @Test fun sheet() {
        val dir = System.getenv("SHEET_DIR") ?: return
        val s = 170; val cols = 11
        for (t in types) {
            val l = FxVariants.families.first { it.head == t }.variants
            val out = Bitmap.createBitmap(cols * s, (l.size + cols) / cols * (s + 14), Bitmap.Config.ARGB_8888); val c = Canvas(out); c.drawColor(0xFF22252B.toInt())
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1; textSize = 12f }
            (listOf(FxVariant("Default", t)) + l).forEachIndexed { i, v ->
                val x = i % cols * s.toFloat(); val y = i / cols * (s + 14f)
                c.drawBitmap(shot(FxVariants.apply(Effect.create(t), v), 0.3f, s - 4), x + 2, y, null); c.drawText(v.name, x + 3, y + s + 8, p)
            }
            File(dir, "${t.name.lowercase()}.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
