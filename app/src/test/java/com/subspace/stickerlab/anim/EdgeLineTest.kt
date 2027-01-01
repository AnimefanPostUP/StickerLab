package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** The outlines along the element's real edge: where they lie, every choice shows, every way to move closes the loop. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class)
class EdgeLineTest {
    private val types = EffectType.entries.filter { it.name.startsWith("EDGE_") && FxCategories.of(it) == FxCat.EDGE_LINES }

    /** A picture with corners, bays and a hole. */
    private val pic: Bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).also { b ->
        val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF7E57C2.toInt() }; val path = Path()
        for (k in 0 until 10) { val r = if (k % 2 == 0) 120f else 66f; val a = -PI / 2 + PI * k / 5; val x = 128 + r * cos(a).toFloat(); val y = 136 + r * sin(a).toFloat(); if (k == 0) path.moveTo(x, y) else path.lineTo(x, y) }
        path.close(); c.drawPath(path, p); p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR); c.drawCircle(128f, 138f, 36f, p)
    }
    private fun doc(m: Effect) = AnimDoc(version = Migration.VERSION, elements = listOf(Element(id = "a", kind = ElementKind.IMAGE, transform = Transform(scale = 1.15f), mods = listOf(m))))
    private fun shot(m: Effect, t: Float, s: Int): Bitmap = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888).also { FrameRenderer(s, allowGpu = false).render({ PreparedImage(pic, null) }, doc(m), t, it) }
    private fun px(m: Effect, t: Float, s: Int = 110) = shot(m, t, s).let { b -> IntArray(s * s).also { b.getPixels(it, 0, s, 0, 0, s, s) } }
    private fun off(a: IntArray, b: IntArray): Float { var s = 0L; for (i in a.indices) for (sh in intArrayOf(0, 8, 16, 24)) s += abs(((a[i] ushr sh) and 255) - ((b[i] ushr sh) and 255)); return s / (a.size * 4f) }
    private fun of(t: EffectType, vararg p: Pair<String, Float>) = Effect.create(t).let { it.copy(params = it.params + p) }

    @Test fun theLineKeepsItsDistanceAndGoesRoundHolesTheOtherWay() {
        val n = 200; val a = IntArray(n * n) { val d = hypot(it % n - 100f, it / n - 100f); if (d < 60 && d > 20) -1 else 0 }
        for (out in listOf(-6f, 0f, 12f)) {
            val l = Contours.of(a, n, n, out, 0f, true); assertEquals(2, l.size); assertEquals(listOf(false, true), l.map { it.hole }); val o = FloatArray(4)
            for (q in 0 until 40) {
                l[0].at(l[0].len * q / 40, o); assertEquals(60f + out, hypot(o[0] - 100f, o[1] - 100f), 1.4f)
                // (the way in: to the middle; round the hole: away from it)
                assertTrue(-o[3] * (100 - o[0]) + o[2] * (100 - o[1]) > 0f)
                l[1].at(l[1].len * q / 40, o); assertEquals(20f - out, hypot(o[0] - 100f, o[1] - 100f), 1.4f); assertTrue(-o[3] * (100 - o[0]) + o[2] * (100 - o[1]) < 0f)
            }
            assertEquals(1, Contours.of(a, n, n, out, 0f, false).size)
        }
        assertTrue(Contours.of(IntArray(n * n), n, n, 3f, 0f, true).isEmpty())
    }

    @Test fun everyOneShowsAndEveryChoiceLooksDifferent() {
        assertEquals(47, types.size)
        val wrong = ArrayList<String>(); val bare = px(Effect.create(EffectType.EDGE_SHAPES).copy(on = false), 0.2f)
        for (t in types) {
            if (off(px(Effect.create(t), 0.2f), bare) < 1f) wrong += "$t shows nothing"
            for (s in EffectSpecs.spec(t).params.filter { it.kind == ParamKind.CHOICE }) {
                val seen = s.options.indices.map { px(of(t, s.key to it.toFloat(), "away" to (if (s.key == "layer") -0.1f else EffectSpecs.spec(t).param("away")!!.default), *(if (t == EffectType.EDGE_COMETS) arrayOf("count" to 5f) else emptyArray()), "speed" to EffectSpecs.spec(t).param("speed")!!.let { p -> if (p.default == 0f) 2f else p.default }), 0.37f) }
                for (i in seen.indices) for (j in 0 until i) if (off(seen[i], seen[j]) < 0.15f) wrong += "$t ${s.key}: ${s.options[i]} looks as ${s.options[j]}"
            }
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun everySettingDoesSomething() {
        val wrong = ArrayList<String>()
        for (t in types) {
            val spec = EffectSpecs.spec(t); val on = spec.params.filter { it.kind == ParamKind.BOOL && it.key != "holes" && it.key != "cut" }.map { it.key to 1f } +
                listOf("spin" to 0f, "taper" to 0.4f, "trail" to 0.5f, "way" to 2f, "side" to 0.6f, "sway" to 1f, "mixed" to 0.5f, "flowers" to 0.5f, "wave" to 0.3f).filter { (k, _) -> spec.param(k)?.let { it.kind != ParamKind.CHOICE || k == "way" } == true }
            val base = of(t, *on.toTypedArray())
            for (s in spec.params) {
                if (s.key.startsWith("@") || s.key == "hue") continue
                val b = base; val v = listOf(s.min, s.max).maxByOrNull { abs(it - b.p(s.key)) }!!
                val changed = b.copy(params = b.params + (s.key to v))
                if (listOf(0.13f, 0.41f, 0.77f).all { off(px(b, it), px(changed, it)) < 0.03f }) wrong += "$t: ${s.label} (${s.key}) does nothing"
            }
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun theLoopCloses() {
        val wrong = ArrayList<String>()
        for (t in types) {
            val sp = EffectSpecs.spec(t).param("speed")!!
            for (v in listOf(1f, 3f, sp.min).filter { it in sp.min..sp.max && it != 0f }) {
                // from the last moment to the first it changes about as much as between any two others
                val e = 1f / 1024; val a = px(of(t, "speed" to v), 1f - e); val b = px(of(t, "speed" to v), 0f); val seam = off(a, b)
                val steps = listOf(0.03f, 0.21f, 0.47f, 0.7f).maxOf { off(px(of(t, "speed" to v), it), px(of(t, "speed" to v), it + e)) }
                if (seam > steps * 3f + 0.6f && t !in JUMPS) wrong += "$t at $v: $seam, else $steps"
            }
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    /** (new ones at every step anyway; one that starts over) */
    private val JUMPS = setOf(EffectType.EDGE_ARCS, EffectType.EDGE_BURST, EffectType.EDGE_TICKS, EffectType.EDGE_HATCH, EffectType.EDGE_NUMBERS, EffectType.EDGE_CHALK_DASH)

    @Test fun bordersFollowTheOutline() {
        val wrong = ArrayList<String>()
        for (t in EffectType.entries.filter { BorderSets.isBorder(it) && EffectSpecs.spec(it).param("follow") != null }) {
            val fr = px(of(t), 0.3f); val own = px(of(t, "follow" to 1f), 0.3f); val holes = px(of(t, "follow" to 1f, "holes" to 0f), 0.3f); val fill = px(of(t, "follow" to 1f, "fill" to 1f), 0.3f)
            if (off(fr, own) < 1f) wrong += "$t is the same"; if (off(own, holes) < 0.02f) wrong += "$t holes"; if (off(own, fill) < 0.05f) wrong += "$t fill"
            // the frame's corner stays empty now
            if ((0 until 6).any { own[it * 110 + it] ushr 24 != 0 }) wrong += "$t still in the corner"
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    /** Pictures of all of them, only drawn when SHEET_DIR says where to. */
    @Test fun sheet() {
        val dir = System.getenv("SHEET_DIR") ?: return
        val s = 300; val cols = 5; val out = Bitmap.createBitmap(cols * s, (types.size + cols - 1) / cols * (s + 18), Bitmap.Config.ARGB_8888); val c = Canvas(out); c.drawColor(0xFF3A3F4A.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1; textSize = 15f }
        types.forEachIndexed { i, t -> val x = i % cols * s.toFloat(); val y = i / cols * (s + 18f); c.drawBitmap(shot(Effect.create(t), 0.3f, s - 4), x + 2, y, null); c.drawText(EffectSpecs.spec(t).label, x + 6, y + s + 10, p) }
        File(dir, "edges.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // the older outlines with the settings they got later
        val old = listOf(
            of(EffectType.DOUBLE_OUTLINE, "away" to 0.6f, "dashes" to 30f), of(EffectType.MARCHING_ANTS, "away" to 0.6f, "way" to 1f), of(EffectType.OFFSET_OUTLINE, "copies" to 4f, "fade" to 1f),
            of(EffectType.ZIGZAG_OUTLINE, "mess" to 0.8f, "filled" to 1f, "size" to 1f), of(EffectType.STITCH_OUTLINE, "kind" to 2f, "thick" to 2f, "size" to 1f), of(EffectType.STITCH_OUTLINE, "kind" to 3f, "thick" to 2f, "size" to 1f),
            of(EffectType.RAINBOW_OUTLINE, "blend" to 1f, "gap" to 0.3f, "wavy" to 0.8f, "size" to 0.8f), of(EffectType.PIXEL_OUTLINE, "loose" to 0.4f, "size" to 1f, "double" to 1f), of(EffectType.BULB_OUTLINE, "gap" to 0.4f, "dim" to 0.2f),
            of(EffectType.OUTLINE_RIPPLE, "gap" to 0.2f, "wobble" to 1f, "thin" to 0.8f, "width" to 0.8f), of(EffectType.GRADIENT_OUTLINE, "dashes" to 20f, "gap" to 0.2f), of(EffectType.INNER_STROKE_PULSE, "fade" to 1f, "size" to 1f), of(EffectType.EDGE_COMETS), of(EffectType.OUTLINE, "pulse" to 0.7f, "width" to 1f),
        )
        val o3 = Bitmap.createBitmap(5 * s, 3 * (s + 18), Bitmap.Config.ARGB_8888); val c3 = Canvas(o3); c3.drawColor(0xFF3A3F4A.toInt())
        old.forEachIndexed { i, m -> val x = i % 5 * s.toFloat(); val y = i / 5 * (s + 18f); c3.drawBitmap(shot(m, 0.3f, s - 4), x + 2, y, null); c3.drawText(EffectSpecs.spec(m.type).label, x + 6, y + s + 10, p) }
        File(dir, "older.png").outputStream().use { o3.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val bs = EffectType.entries.filter { BorderSets.isBorder(it) && EffectSpecs.spec(it).param("follow") != null }; val z = 190; val o2 = Bitmap.createBitmap(8 * z, (bs.size + 7) / 8 * (z + 14), Bitmap.Config.ARGB_8888); val c2 = Canvas(o2); c2.drawColor(0xFF3A3F4A.toInt()); p.textSize = 11f
        bs.forEachIndexed { i, t -> val x = i % 8 * z.toFloat(); val y = i / 8 * (z + 14f); c2.drawBitmap(shot(of(t, "follow" to 1f), 0.3f, z - 4), x + 2, y, null); c2.drawText(EffectSpecs.spec(t).label, x + 4, y + z + 8, p) }
        File(dir, "follow.png").outputStream().use { o2.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
