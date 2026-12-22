package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.KeySettings
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.ModSpecs
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** Draws every effect one period apart: the loop optimizer may only reuse what passes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LoopProbeTest {
    private val size = 96
    private val n = 24

    private val source: StickerSource by lazy {
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(230, 90, 60); c.drawCircle(48f, 48f, 38f, p)
        p.color = Color.rgb(60, 180, 90); c.drawRect(22f, 40f, 74f, 60f, p)
        p.color = Color.rgb(50, 90, 220); c.drawCircle(48f, 30f, 13f, p)
        val prep = StickerPrep.prepare(b, 80, KeySettings())
        StickerSource { prep }
    }

    private fun doc(m: VisualMod, motion: MotionSettings) = Migration.upgrade(
        AnimDoc(
            version = Migration.VERSION, output = OutputSettings(frames = n),
            elements = listOf(Element(id = "s", kind = ElementKind.STICKER, mods = listOf(m), motion = motion)),
        ),
    )

    private fun px(d: AnimDoc, i: Int): IntArray {
        LayerCache.clear(); LayerHistory.clear()
        val out = FrameRenderer(size, allowGpu = false).render(source, d, i, n)
        return IntArray(size * size).also { out.getPixels(it, 0, size, 0, 0, size, size) }
    }

    private fun same(a: IntArray, b: IntArray): Boolean {
        var off = 0
        for (k in a.indices) if (a[k] != b[k] && (0..3).any { s -> abs(((a[k] ushr s * 8) and 255) - ((b[k] ushr s * 8) and 255)) > 3 }) off++
        return off <= 2
    }

    private fun repeats(m: VisualMod, motion: MotionSettings, p: Int) = (0 until minOf(p, 12)).all { same(px(doc(m, motion), it), px(doc(m, motion), it + p)) }

    /** The values each setting of [type] can be turned to: its other choices, a switch flipped, a number at its ends. */
    private fun settings(type: ModType): List<Pair<String, List<Float>>> = ModSpecs.spec(type).params.filter { it.key != "speed" }.map { s ->
        s.key to when (s.kind) {
            ParamKind.BOOL -> listOf(1f - s.default)
            ParamKind.CHOICE -> (s.min.toInt()..s.max.toInt()).map { it.toFloat() }.filter { it != s.default }
            ParamKind.FLOAT -> listOf(s.min, s.max).filter { it != s.default }
            else -> emptyList()
        }
    }

    private fun with(m: VisualMod, key: String, v: Float) = m.copy(params = m.params + (key to v))

    private fun added(type: ModType) = VisualMod.create(type).copy(id = "m")

    /** The effect as added, and with each choice and switch turned the other ways. */
    private fun variants(type: ModType): List<VisualMod> {
        val base = added(type)
        return listOf(base) + base.spec.params.filter { it.kind == ParamKind.BOOL || it.kind == ParamKind.CHOICE }.flatMap { s ->
            settings(type).first { it.first == s.key }.second.map { with(base, s.key, it) }
        }
    }

    private val candidates get() = ModType.entries.filter {
        !it.isText && it !in setOf(ModType.NODE_FX, ModType.SHADER_FX, ModType.GRAB_PASS, ModType.BEND, ModType.TRAIL, ModType.MOTION_BLUR, ModType.AFTERIMAGE)
    }

    private val still = MotionSettings()
    private val wobbling = MotionSettings(wobble = Fx(true, 0.5f, 3))

    /** Looks the same again after 1 / speed of the loop, still and in motion. */
    private fun loops(type: ModType): Boolean {
        val spec = ModSpecs.spec(type)
        val s = spec.param("speed") ?: return false
        return variants(type).all { v ->
            listOf(2, 3, 4).filter { it <= s.max && it >= s.min }.ifEmpty { return false }.all { k ->
                val m = v.copy(params = v.params + ("speed" to k.toFloat()))
                // in motion: the element repeats 3 times, so the pair repeats after a period of both
                repeats(m, still, n / k) && repeats(m, wobbling, if (k == 3) n / 3 else n)
            }
        }
    }

    private fun constant(m: VisualMod) = repeats(m, still, 5) && repeats(m, still, 11) && repeats(m, wobbling, n / 3)

    /**
     * Has no speed, or speed 0, and then does not change with time (only the motion, 3 times a loop,
     * moves it): null = it does; else the settings that must stay as added, or it moves after all.
     */
    private fun timeless(type: ModType): List<String>? {
        val s = ModSpecs.spec(type).param("speed")
        if (s != null && (s.min > 0f || s.max < 0f)) return null
        val base = if (s == null) added(type) else with(added(type), "speed", 0f)
        if (!constant(base)) return null
        return settings(type).filter { (key, values) -> !values.all { constant(with(base, key, it)) } }.map { it.first }
    }

    @Test fun theListsHold() {
        val looping = candidates.filter { runCatching { loops(it) }.getOrDefault(false) }
        val timeless = candidates.mapNotNull { t -> runCatching { timeless(t) }.getOrNull()?.let { t to it } }.toMap()
        File("build").mkdirs()
        File("build/loop-probe.txt").writeText(looping.joinToString(" ") { it.name } + "\n" + timeless.entries.joinToString(" ") { (t, keys) -> if (keys.isEmpty()) t.name else "${t.name}:${keys.joinToString(",")}" } + "\n")
        assertEquals("listed as looping but not", emptyList<ModType>(), LoopPeriod.LOOPING.filter { it !in looping })
        assertEquals("listed as timeless but not", emptyList<ModType>(), LoopPeriod.TIMELESS.filter { (t, keys) -> timeless[t]?.let { keys.containsAll(it) } != true }.keys.toList())
    }
}
