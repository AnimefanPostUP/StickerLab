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
import com.subspace.stickerlab.data.EffectSpecs
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/**
 * Draws every effect the loop optimizer reuses one period apart: only what passes may be listed.
 * (In three parts, to run beside each other. With LOOP_PROBE_ALL set it draws the unlisted ones too,
 * to find more of them: that takes long.)
 */
abstract class LoopProbe(private val part: Int) {
    private val size = 96
    private val n = 24

    private val source: ImageSource by lazy {
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(230, 90, 60); c.drawCircle(48f, 48f, 38f, p)
        p.color = Color.rgb(60, 180, 90); c.drawRect(22f, 40f, 74f, 60f, p)
        p.color = Color.rgb(50, 90, 220); c.drawCircle(48f, 30f, 13f, p)
        val prep = ImagePrep.prepare(b, 80, KeySettings())
        ImageSource { prep }
    }

    private fun doc(m: Effect, motion: MotionSettings) = Migration.upgrade(
        AnimDoc(
            version = Migration.VERSION, output = OutputSettings(frames = n),
            elements = listOf(Element(id = "s", kind = ElementKind.IMAGE, mods = listOf(m), motion = motion)),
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

    private fun repeats(m: Effect, motion: MotionSettings, p: Int) = (0 until minOf(p, 12)).all { same(px(doc(m, motion), it), px(doc(m, motion), it + p)) }

    /** The values each setting of [type] can be turned to: its other choices, a switch flipped, a number at its ends. */
    private fun settings(type: EffectType): List<Pair<String, List<Float>>> = EffectSpecs.spec(type).params.filter { it.key != "speed" }.map { s ->
        s.key to when (s.kind) {
            ParamKind.BOOL -> listOf(1f - s.default)
            ParamKind.CHOICE -> (s.min.toInt()..s.max.toInt()).map { it.toFloat() }.filter { it != s.default }
            ParamKind.FLOAT, ParamKind.INT -> listOf(s.min, s.max).filter { it != s.default }
            else -> emptyList()
        // (with the later settings LoopPeriod does not count on it repeating)
        }.filterNot { v -> com.subspace.stickerlab.data.ExtraSpecs.used(Effect.create(type).let { it.copy(params = it.params + (s.key to v)) }) }
    }

    private fun with(m: Effect, key: String, v: Float) = m.copy(params = m.params + (key to v))

    private fun added(type: EffectType) = Effect.create(type).copy(id = "m")

    private val all = System.getenv("LOOP_PROBE_ALL") != null

    private val candidates get() = EffectType.entries.filter {
        it.name.hashCode().mod(3) == part && (all || it in LoopPeriod.LOOPING || it in LoopPeriod.TIMELESS) &&
        !it.isText && it !in setOf(EffectType.NODE_FX, EffectType.SHADER_FX, EffectType.GRAB_PASS, EffectType.MASK, EffectType.BEND, EffectType.TRAIL, EffectType.MOTION_BLUR, EffectType.AFTERIMAGE)
    }

    private val still = MotionSettings()
    private val wobbling = MotionSettings(wobble = Fx(true, 0.5f, 3))

    /** Like [same], but for rounding: soft edges may land a pixel over. */
    private fun close(a: IntArray, b: IntArray) =
        a.indices.count { k -> (0..3).any { s -> abs(((a[k] ushr s * 8) and 255) - ((b[k] ushr s * 8) and 255)) > 12 } } <= 12

    /**
     * Looks the same again after 1 / speed of the loop, still and in motion: null = it does not; else
     * the settings that must stay as added, or it does not after all.
     */
    private fun loops(type: EffectType): List<String>? {
        val s = EffectSpecs.spec(type).param("speed") ?: return null
        val speeds = listOf(2, 3, 4).filter { it <= s.max && it >= s.min }.ifEmpty { return null }
        val base = added(type)
        val ok = speeds.all { k ->
            val m = with(base, "speed", k.toFloat())
            // in motion: the element repeats 3 times, so the pair repeats after a period of both
            repeats(m, still, n / k) && repeats(m, wobbling, if (k == 3) n / 3 else n)
        }
        if (!ok) return null
        val k = speeds.first(); val p = n / k
        return settings(type).filter { (key, values) ->
            !values.all { v ->
                val d = doc(with(with(base, "speed", k.toFloat()), key, v), still)
                (0 until p).all { close(px(d, it), px(d, it + p)) }
            }
        }.map { it.first }
    }

    private fun constant(m: Effect) = repeats(m, still, 5) && repeats(m, still, 11) && repeats(m, wobbling, n / 3)

    /**
     * Has no speed, or speed 0, and then does not change with time (only the motion, 3 times a loop,
     * moves it): null = it does; else the settings that must stay as added, or it moves after all.
     */
    private fun timeless(type: EffectType): List<String>? {
        val s = EffectSpecs.spec(type).param("speed")
        if (s != null && (s.min > 0f || s.max < 0f)) return null
        val base = if (s == null) added(type) else with(added(type), "speed", 0f)
        if (!constant(base)) return null
        return settings(type).filter { (key, values) -> !values.all { constant(with(base, key, it)) } }.map { it.first }
    }

    @Test fun theListsHold() {
        fun found(probe: (EffectType) -> List<String>?, listed: Set<EffectType>) =
            candidates.filter { all || it in listed }.mapNotNull { t -> runCatching { probe(t) }.getOrNull()?.let { t to it } }.toMap()
        val looping = found(::loops, LoopPeriod.LOOPING); val timeless = found(::timeless, LoopPeriod.TIMELESS.keys)
        fun line(m: Map<EffectType, List<String>>) = m.entries.joinToString(" ") { (t, keys) -> if (keys.isEmpty()) t.name else "${t.name}:${keys.joinToString(",")}" }
        File("build").mkdirs()
        File("build/loop-probe-$part.txt").writeText(line(looping) + "\n" + line(timeless) + "\n")
        fun wrong(list: Map<EffectType, List<String>>, now: Map<EffectType, List<String>>) = list.filter { (t, keys) -> t in candidates && now[t]?.let { keys.containsAll(it) } != true }
            .map { (t, _) -> "$t:${now[t]}" }
        assertEquals("listed as looping but not", emptyList<String>(), wrong(LoopPeriod.LOOPING_WITH, looping))
        assertEquals("listed as timeless but not", emptyList<String>(), wrong(LoopPeriod.TIMELESS, timeless))
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LoopProbeTest : LoopProbe(0)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LoopProbe2Test : LoopProbe(1)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LoopProbe3Test : LoopProbe(2)
