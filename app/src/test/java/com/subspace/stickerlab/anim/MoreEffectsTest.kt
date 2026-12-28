package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import com.subspace.stickerlab.data.EffectGroup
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

/** Every new effect draws on its own, at several loop times, without throwing; writes a contact sheet. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MoreEffectsTest {
    private val size = 160

    private fun sticker(): Bitmap {
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE; c.drawOval(30f, 40f, 130f, 130f, p)
        p.color = Color.rgb(255, 140, 40); c.drawOval(36f, 46f, 124f, 124f, p)
        p.color = Color.BLACK; c.drawCircle(65f, 78f, 6f, p); c.drawCircle(95f, 78f, 6f, p)
        p.color = Color.rgb(60, 120, 255); c.drawRect(60f, 100f, 100f, 110f, p)
        return b
    }

    private val newTypes = EffectType.entries.filter { it.ordinal >= EffectType.HALFTONE.ordinal }

    @Test
    fun everyNewEffectDraws() {
        val src = sticker()
        val mr = EffectRenderer(size, size)
        val cols = 8
        val sheet = Bitmap.createBitmap(cols * size, ((newTypes.size + cols - 1) / cols) * size, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet)
        val failures = mutableListOf<String>()
        for ((k, type) in newTypes.withIndex()) {
            val m = Effect.create(type)
            for (t in floatArrayOf(0f, 0.13f, 0.37f, 0.5f, 0.71f, 0.99f)) {
                val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val ctx = EffectContext(
                    size, size, t, size.toFloat(), BitmapLayer(src.copy(Bitmap.Config.ARGB_8888, true)), PointF(80f, 85f), 50f, RectF(30f, 40f, 130f, 130f),
                    drawBase = { _, c, p -> c.drawBitmap(src, 0f, 0f, p) },
                )
                try {
                    mr.drawMore(m, ctx, Canvas(Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)))
                    EffectRenderer(size, size).apply(listOf(m), ctx).draw(Canvas(out), 0f, 0f, null)
                    val px = IntArray(size * size); out.getPixels(px, 0, size, 0, 0, size, size)
                    for (v in px) { val a = v ushr 24; if (a > 255 || a < 0) failures += "$type alpha" }
                } catch (e: Throwable) {
                    failures += "$type at $t: $e"
                    break
                }
                if (t == 0.37f) {
                    val bg = Paint(); bg.color = Color.rgb(200, 200, 210)
                    val x = (k % cols) * size.toFloat(); val y = (k / cols) * size.toFloat()
                    sc.drawRect(x, y, x + size, y + size, bg)
                    sc.drawBitmap(out, x, y, null)
                }
            }
        }
        File("build/render-check").mkdirs()
        File("build/render-check/more-effects.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun addedOptionsChangeTheirEffect() {
        val src = sticker()
        val cases = listOf(
            EffectType.ADJUST to mapOf("exposure" to 1f), EffectType.ADJUST to mapOf("temperature" to 1f), EffectType.ADJUST to mapOf("vibrance" to 1f, "gamma" to 0.5f),
            EffectType.THRESHOLD to mapOf("dither" to 1f),
            EffectType.GLOW to mapOf("rainbow" to 1f), EffectType.OUTLINE to mapOf("style" to 1f), EffectType.OUTLINE to mapOf("style" to 2f),
            EffectType.OUTLINE to mapOf("style" to 3f), EffectType.SHADOW to mapOf("style" to 1f), EffectType.SCANLINES to mapOf("band" to 1f),
            EffectType.PIXELATE to mapOf("shape" to 1f), EffectType.PIXELATE to mapOf("shape" to 2f, "gap" to 0.5f), EffectType.PIXELATE to mapOf("shape" to 3f),
            EffectType.RGB_SPLIT to mapOf("mode" to 1f), EffectType.BLUR to mapOf("kind" to 1f), EffectType.BLUR to mapOf("kind" to 2f),
            EffectType.SPARKLES to mapOf("shape" to 2f, "rainbow" to 1f), EffectType.HEARTS to mapOf("symbol" to 2f, "pop" to 1f),
            EffectType.JPEG to mapOf("worse" to 1f), EffectType.PHOTO_FILTER to mapOf("look" to 13f),
        )
        val sheet = Bitmap.createBitmap(cases.size * size, 2 * size, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet)
        sc.drawColor(Color.rgb(200, 200, 210))
        val same = mutableListOf<String>()
        for ((k, case) in cases.withIndex()) {
            val (type, extra) = case
            fun render(m: Effect): IntArray {
                val ctx = EffectContext(size, size, 0.37f, size.toFloat(), BitmapLayer(src.copy(Bitmap.Config.ARGB_8888, true)), PointF(80f, 85f), 50f, RectF(30f, 40f, 130f, 130f))
                val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                EffectRenderer(size, size).apply(listOf(m), ctx).draw(Canvas(out), 0f, 0f, null)
                val px = IntArray(size * size); out.getPixels(px, 0, size, 0, 0, size, size)
                return px
            }
            val base = Effect.create(type)
            val withOpt = base.copy(params = base.params + extra)
            val a = render(base); val b = render(withOpt)
            if (a.contentEquals(b)) same += "$type $extra"
            val ba = Bitmap.createBitmap(a, size, size, Bitmap.Config.ARGB_8888); val bb = Bitmap.createBitmap(b, size, size, Bitmap.Config.ARGB_8888)
            sc.drawBitmap(ba, (k * size).toFloat(), 0f, null); sc.drawBitmap(bb, (k * size).toFloat(), size.toFloat(), null)
        }
        File("build/render-check/added-options.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("no change: " + same.joinToString(), same.isEmpty())
    }

    /** The eleventh set on a sheet of its own, named, at two loop times each (transitions while they come in). */
    @Test
    fun eleventhSetSheet() {
        val src = sticker()
        val types = EffectType.entries.filter { it.ordinal >= EffectType.RISOGRAPH.ordinal && it.ordinal < EffectType.LASER_SHOW.ordinal }
        val cols = 5; val cw = size * 2
        val sheet = Bitmap.createBitmap(cols * cw, ((types.size + cols - 1) / cols) * (size + 14), Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet); sc.drawColor(Color.WHITE)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.BLACK }
        for ((k, type) in types.withIndex()) {
            val m = Effect.create(type)
            val x = (k % cols) * cw.toFloat(); val y = (k / cols) * (size + 14f)
            val spec = EffectSpecs.spec(type)
            val times = when {
                spec.group == EffectGroup.TRANSITION -> floatArrayOf(0.12f, 0.22f)
                type == EffectType.EYE_BLINK -> floatArrayOf(0.02f, 0.04f)
                else -> floatArrayOf(0.3f, 0.6f)
            }
            for ((j, t) in times.withIndex()) {
                val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val ctx = EffectContext(
                    size, size, t, size.toFloat(), BitmapLayer(src.copy(Bitmap.Config.ARGB_8888, true)), PointF(80f, 85f), 50f, RectF(30f, 40f, 130f, 130f),
                    drawBase = { _, c, p -> c.drawBitmap(src, 0f, 0f, p) },
                )
                EffectRenderer(size, size).apply(listOf(m), ctx).draw(Canvas(out), 0f, 0f, null)
                val bg = Paint(); bg.color = Color.rgb(200, 200, 210)
                sc.drawRect(x + j * size, y + 14f, x + (j + 1) * size, y + 14f + size, bg)
                sc.drawBitmap(out, x + j * size, y + 14f, null)
            }
            sc.drawText(EffectSpecs.spec(type).label, x + 3f, y + 11f, tp)
        }
        File("build/render-check").mkdirs()
        File("build/render-check/eleventh-set.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The twelfth set (screen space) on a sheet of its own, at two loop times each, and all on the screen by default. */
    @Test
    fun twelfthSetSheet() {
        val src = sticker()
        val types = EffectType.entries.filter { it.ordinal >= EffectType.LASER_SHOW.ordinal && it.ordinal <= EffectType.PEEPHOLE.ordinal }
        assertEquals(50, types.size)
        assertTrue(types.all { com.subspace.stickerlab.data.ScreenSpace.has(it) })
        assertTrue(types.all { com.subspace.stickerlab.data.FxCategories.of(it).tab == com.subspace.stickerlab.data.FxTab.SCREEN })
        val cols = 5; val cw = size * 2
        val sheet = Bitmap.createBitmap(cols * cw, ((types.size + cols - 1) / cols) * (size + 14), Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet); sc.drawColor(Color.WHITE)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.BLACK }
        val blank = mutableListOf<String>()
        for ((k, type) in types.withIndex()) {
            val m = Effect.create(type)
            val x = (k % cols) * cw.toFloat(); val y = (k / cols) * (size + 14f)
            var changed = false
            for ((j, t) in floatArrayOf(0.1f, 0.42f).withIndex()) {
                val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val ctx = EffectContext(
                    size, size, t, size.toFloat(), BitmapLayer(src.copy(Bitmap.Config.ARGB_8888, true)), PointF(80f, 85f), 50f, RectF(30f, 40f, 130f, 130f),
                    drawBase = { _, c, p -> c.drawBitmap(src, 0f, 0f, p) },
                )
                EffectRenderer(size, size).apply(listOf(m), ctx).draw(Canvas(out), 0f, 0f, null)
                if (!out.sameAs(src)) changed = true
                val bg = Paint(); bg.color = Color.rgb(200, 200, 210)
                sc.drawRect(x + j * size, y + 14f, x + (j + 1) * size, y + 14f + size, bg)
                sc.drawBitmap(out, x + j * size, y + 14f, null)
            }
            if (!changed) blank += type.name
            sc.drawText(EffectSpecs.spec(type).label, x + 3f, y + 11f, tp)
        }
        File("build/render-check").mkdirs()
        File("build/render-check/twelfth-set.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("draws nothing: $blank", blank.isEmpty())
    }

    /** The thirteenth set (100 more screen space) on a sheet of its own, at two loop times each, and all on the screen by default. */
    @Test
    fun thirteenthSetSheet() {
        val src = sticker()
        val types = EffectType.entries.filter { it.ordinal >= EffectType.SHADOW_PUPPET.ordinal && it.ordinal <= EffectType.BABY_MONITOR.ordinal }
        assertEquals(100, types.size)
        assertTrue(types.all { com.subspace.stickerlab.data.ScreenSpace.has(it) })
        assertTrue(types.all { com.subspace.stickerlab.data.FxCategories.of(it).tab == com.subspace.stickerlab.data.FxTab.SCREEN })
        val cols = 5; val cw = size * 2
        val sheet = Bitmap.createBitmap(cols * cw, ((types.size + cols - 1) / cols) * (size + 14), Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet); sc.drawColor(Color.WHITE)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.BLACK }
        val blank = mutableListOf<String>()
        for ((k, type) in types.withIndex()) {
            val m = Effect.create(type)
            val x = (k % cols) * cw.toFloat(); val y = (k / cols) * (size + 14f)
            var changed = false
            for ((j, t) in floatArrayOf(0.1f, 0.42f).withIndex()) {
                val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val ctx = EffectContext(
                    size, size, t, size.toFloat(), BitmapLayer(src.copy(Bitmap.Config.ARGB_8888, true)), PointF(80f, 85f), 50f, RectF(30f, 40f, 130f, 130f),
                    drawBase = { _, c, p -> c.drawBitmap(src, 0f, 0f, p) },
                )
                EffectRenderer(size, size).apply(listOf(m), ctx).draw(Canvas(out), 0f, 0f, null)
                if (!out.sameAs(src)) changed = true
                val bg = Paint(); bg.color = Color.rgb(200, 200, 210)
                sc.drawRect(x + j * size, y + 14f, x + (j + 1) * size, y + 14f + size, bg)
                sc.drawBitmap(out, x + j * size, y + 14f, null)
            }
            if (!changed) blank += type.name
            sc.drawText(EffectSpecs.spec(type).label, x + 3f, y + 11f, tp)
        }
        File("build/render-check").mkdirs()
        File("build/render-check/thirteenth-set.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("draws nothing: $blank", blank.isEmpty())
    }

    @Test
    fun fourteenthSetSheet() {
        val src = sticker()
        val types = EffectType.entries.filter { it.ordinal >= EffectType.ICICLES.ordinal && it.ordinal <= EffectType.WORD_WALLPAPER.ordinal }
        assertEquals(100, types.size)
        // every one is listed in a section of the menu, the screen ones on the Screen tab
        assertTrue(types.all { com.subspace.stickerlab.data.FxCategories.of(it).tab != com.subspace.stickerlab.data.FxTab.BORDERS })
        for (t in types) assertEquals("$t", com.subspace.stickerlab.data.ScreenSpace.has(t), com.subspace.stickerlab.data.FxCategories.of(t).tab == com.subspace.stickerlab.data.FxTab.SCREEN)
        val cols = 5; val cw = size * 2
        val sheet = Bitmap.createBitmap(cols * cw, ((types.size + cols - 1) / cols) * (size + 14), Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet); sc.drawColor(Color.WHITE)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.BLACK }
        val blank = mutableListOf<String>()
        for ((k, type) in types.withIndex()) {
            val m = Effect.create(type)
            val x = (k % cols) * cw.toFloat(); val y = (k / cols) * (size + 14f)
            var changed = false
            for ((j, t) in floatArrayOf(0.1f, 0.42f).withIndex()) {
                val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val ctx = EffectContext(
                    size, size, t, size.toFloat(), BitmapLayer(src.copy(Bitmap.Config.ARGB_8888, true)), PointF(80f, 85f), 50f, RectF(30f, 40f, 130f, 130f),
                    drawBase = { _, c, p -> c.drawBitmap(src, 0f, 0f, p) },
                )
                EffectRenderer(size, size).apply(listOf(m), ctx).draw(Canvas(out), 0f, 0f, null)
                if (!out.sameAs(src)) changed = true
                val bg = Paint(); bg.color = Color.rgb(200, 200, 210)
                sc.drawRect(x + j * size, y + 14f, x + (j + 1) * size, y + 14f + size, bg)
                sc.drawBitmap(out, x + j * size, y + 14f, null)
            }
            if (!changed) blank += type.name
            sc.drawText(EffectSpecs.spec(type).label, x + 3f, y + 11f, tp)
        }
        File("build/render-check").mkdirs()
        File("build/render-check/fourteenth-set.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("draws nothing: $blank", blank.isEmpty())
    }

    /** The fifteenth set (30 screen space lights, GPU-ported passes): on the Lights page of the Screen tab, each draws something. */
    @Test
    fun fifteenthSetSheet() {
        val src = sticker()
        val types = EffectType.entries.filter { it.ordinal >= EffectType.FOLLOW_SPOTS.ordinal && it.ordinal <= EffectType.OVERHEAT.ordinal }
        assertEquals(30, types.size)
        assertTrue(types.all { com.subspace.stickerlab.data.ScreenSpace.has(it) })
        assertTrue(types.all { com.subspace.stickerlab.data.FxCategories.of(it).page == com.subspace.stickerlab.data.FxPage.SC_LIGHTS })
        assertTrue(types.all { GenFx.kernel(it) is GenK.Pass && GpuPasses15.PORTS.containsKey(it) })
        val cols = 5; val cw = size * 2
        val sheet = Bitmap.createBitmap(cols * cw, ((types.size + cols - 1) / cols) * (size + 14), Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet); sc.drawColor(Color.WHITE)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.BLACK }
        val blank = mutableListOf<String>()
        for ((k, type) in types.withIndex()) {
            val m = Effect.create(type)
            val x = (k % cols) * cw.toFloat(); val y = (k / cols) * (size + 14f)
            var changed = false
            for ((j, t) in floatArrayOf(0.1f, 0.42f).withIndex()) {
                val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val ctx = EffectContext(
                    size, size, t, size.toFloat(), BitmapLayer(src.copy(Bitmap.Config.ARGB_8888, true)), PointF(80f, 85f), 50f, RectF(30f, 40f, 130f, 130f),
                    drawBase = { _, c, p -> c.drawBitmap(src, 0f, 0f, p) },
                )
                EffectRenderer(size, size).apply(listOf(m), ctx).draw(Canvas(out), 0f, 0f, null)
                if (!out.sameAs(src)) changed = true
                val bg = Paint(); bg.color = Color.rgb(200, 200, 210)
                sc.drawRect(x + j * size, y + 14f, x + (j + 1) * size, y + 14f + size, bg)
                sc.drawBitmap(out, x + j * size, y + 14f, null)
            }
            if (!changed) blank += type.name
            sc.drawText(EffectSpecs.spec(type).label, x + 3f, y + 11f, tp)
        }
        File("build/render-check").mkdirs()
        File("build/render-check/fifteenth-set.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("draws nothing: $blank", blank.isEmpty())
    }

    @Test
    fun newEffectsHaveSpecs() {
        for (t in newTypes) assertTrue("$t has no spec", EffectSpecs.spec(t).label.isNotBlank())
        assertTrue(EffectGroup.entries.size > 5)
    }
}
