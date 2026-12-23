package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.KeySettings
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LoopPeriodTest {
    private val size = 96

    private val source: StickerSource by lazy {
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(230, 90, 60); c.drawCircle(48f, 48f, 38f, p)
        p.color = Color.rgb(50, 90, 220); c.drawRect(30f, 20f, 50f, 44f, p)
        val prep = StickerPrep.prepare(b, 60, KeySettings())
        StickerSource { prep }
    }

    private val three = MotionSettings(wobble = Fx(true, 0.5f, 3))

    private fun doc(frames: Int, vararg els: Element) = Migration.upgrade(
        AnimDoc(version = Migration.VERSION, output = OutputSettings(frames = frames), elements = els.toList()),
    )

    private fun el(id: String = "s", motion: MotionSettings = three, vararg mods: VisualMod) =
        Element(id = id, kind = ElementKind.STICKER, motion = motion, mods = mods.toList())

    private fun period(d: AnimDoc) = LoopPeriod.of(d, size, source)

    private fun hue(speed: Int) = VisualMod.create(ModType.HUE_CYCLE).let { it.copy(params = it.params + ("speed" to speed.toFloat())) }

    /** A Node effect whose color follows a Loop wave of [cycles]. */
    private fun wave(cycles: Int) = VisualMod.create(ModType.NODE_FX).copy(
        graph = NodeGraph(
            listOf(GNode("e", "element"), GNode("w", "loop"), GNode("x", "mix_color"), GNode("o", NodeLib.OUTPUT)),
            listOf(GLink("w", "value", "x", "fac"), GLink("x", "color", "o", "color")),
        ),
        params = mapOf("w.cycles" to cycles.toFloat()), colors = emptyMap(),
    )

    @Test fun periodsFollowTheRepeats() {
        assertEquals(10, period(doc(30, el())).scene)
        // the frames do not line up with the repeats
        assertEquals(40, period(doc(40, el())).scene)
        assertEquals(10, period(doc(30, el(mods = arrayOf(hue(3))))).scene)
        // one effect once a loop: the whole element is drawn every frame
        assertEquals(30, period(doc(30, el(mods = arrayOf(hue(1))))).scene)
        // 3 and 2 a loop: together once
        assertEquals(30, period(doc(30, el(mods = arrayOf(hue(2))))).scene)
        assertEquals(10, period(doc(30, el(mods = arrayOf(wave(3))))).scene)
        assertEquals(30, period(doc(30, el(mods = arrayOf(wave(1))))).scene)
    }

    @Test fun oneElementRepeatsWhileAnotherDoesNot() {
        val info = period(doc(30, el("a"), el("b", MotionSettings(spin = Fx(true, 0f, 1)))))
        assertEquals(30, info.scene)
        assertEquals(10, info.element["a"])
        assertEquals(null, info.element["b"])
    }

    @Test fun reusedFramesAreTheDrawnOnes() {
        val d = doc(30, el(mods = arrayOf(hue(3), wave(6), VisualMod.create(ModType.GLOW))))
        val p = period(d).scene
        assertEquals(10, p)
        fun px(i: Int): IntArray {
            LayerCache.clear(); LayerHistory.clear()
            val out = FrameRenderer(size, allowGpu = false).render(source, d, i, 30)
            return IntArray(size * size).also { out.getPixels(it, 0, size, 0, 0, size, size) }
        }
        for (i in 0 until 30) {
            val a = px(i); val b = px(i % p)
            val off = a.indices.count { k -> (0..3).any { s -> abs(((a[k] ushr s * 8) and 255) - ((b[k] ushr s * 8) and 255)) > 3 } }
            assertEquals("frame $i", true, off <= 2)
        }
    }

    @Test fun exportsWithReusedFramesAreTheSame() {
        val d = doc(30, el(mods = arrayOf(hue(3))).copy(image = "sticker.png")).let { it.copy(output = it.output.copy(size = size)) }
        assertEquals(10, period(d).scene)
        val image = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).apply {
            Canvas(this).drawCircle(48f, 48f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(230, 90, 60) })
        }
        fun export(reuse: Boolean): ByteArray {
            val f = java.io.File.createTempFile("loop", ".gif")
            LoopPeriod.enabled = reuse
            try {
                LayerCache.clear(); LayerHistory.clear()
                kotlinx.coroutines.runBlocking {
                    GifExport.write(mapOf("sticker.png" to image), d, f) {}
                }
                return f.readBytes()
            } finally { LoopPeriod.enabled = true; f.delete() }
        }
        run {
            val a = com.subspace.stickerlab.gif.GifDecoder.decode(export(true)).frames
            val b = com.subspace.stickerlab.gif.GifDecoder.decode(export(false)).frames
            assertEquals(30, a.size)
            assertEquals(30, b.size)
            for (f in a.indices) {
                // (the rounding of a later repeat can move a channel by a level)
                val off = a[f].indices.count { k -> (0..3).any { s -> abs(((a[f][k] ushr s * 8) and 255) - ((b[f][k] ushr s * 8) and 255)) > 3 } }
                assertEquals("frame $f", true, off <= 2)
            }
        }
    }
}
