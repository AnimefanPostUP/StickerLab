package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.CurvePoint
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Fx
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.KeySettings
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.Rig
import com.subspace.stickerlab.data.TimeCurve
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.VisualMod
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Preview render timings (preview size, 30 frames) for typical scenes, written to
 * app/build/render-bench.txt. "cycle" = one loop with the same document (as after a change);
 * "drag" = a new document every frame (as while a slider is dragged: per-document caches miss).
 * Robolectric's Skia is slower than a phone; compare rows, not absolute numbers.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class RenderBenchTest {
    private val size = 400
    private val frames = 30

    private fun sticker(): Bitmap {
        val b = Bitmap.createBitmap(600, 480, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE; c.drawPath(Path().apply { addOval(40f, 40f, 560f, 440f, Path.Direction.CW) }, p)
        p.color = Color.rgb(255, 140, 40); c.drawOval(80f, 80f, 520f, 400f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 14f; p.color = Color.BLACK
        c.drawOval(80f, 80f, 520f, 400f, p)
        return b
    }

    private val curve = TimeCurve(listOf(CurvePoint(0.3f, 0.08f), CurvePoint(0.7f, 0.92f)))

    private fun motions(n: Int, timed: Boolean = false): MotionSettings {
        val t = if (timed) curve else TimeCurve()
        val all = MotionSettings(
            bounce = Fx(true, 0.45f, 2, 0.5f, timing = t),
            wobble = Fx(n > 1, 0.35f, 2, timing = t),
            hover = Fx(n > 2, 0.4f, 1, 0.3f, timing = t),
            pulse = Fx(n > 3, 0.2f, 2, timing = t),
            spin = Fx(n > 4, 0.2f, 1, timing = t),
        )
        return all
    }

    private fun st(id: String, mo: MotionSettings, mods: List<VisualMod> = emptyList(), parent: String? = null, tr: Transform = Transform()) =
        Element(id = id, name = id, kind = ElementKind.STICKER, image = "s", parentId = parent, motion = mo, mods = mods, transform = tr)

    private fun doc(vararg els: Element) = AnimDoc(version = 2, output = OutputSettings(frames = frames), elements = els.toList())

    private val rig = Rig(
        joints = listOf(Joint("j0", 0f, 0.22f), Joint("j1", 0f, 0f), Joint("j2", 0f, -0.22f)),
        bones = listOf(Bone("b0", "j0", "j1", stiffness = 0.35f, spring = 0.6f), Bone("b1", "j1", "j2", stiffness = 0.2f, spring = 0.7f)),
    )

    private fun scenes(): List<Pair<String, AnimDoc>> = listOf(
        "1 motion" to doc(st("a", motions(1))),
        "5 motions" to doc(st("a", motions(5))),
        "5 motions+curves" to doc(st("a", motions(5, timed = true))),
        "parent+8 kids x3mo" to doc(
            st("p", motions(3)),
            *Array(8) { i -> st("k$i", motions(3), parent = "p", tr = Transform(x = 0.2f + 0.08f * i, y = 0.3f, size = 0.2f)) },
        ),
        "trail 3mo" to doc(st("a", motions(3), listOf(VisualMod.create(ModType.TRAIL)))),
        "motion blur 3mo" to doc(st("a", motions(3), listOf(VisualMod.create(ModType.MOTION_BLUR)))),
        "afterimage 3mo" to doc(st("a", motions(3), listOf(VisualMod.create(ModType.AFTERIMAGE)))),
        "bend/jiggle 3mo" to doc(st("a", motions(3), listOf(VisualMod.create(ModType.BEND))).copy(rig = rig)),
        "glow 3mo" to doc(st("a", motions(3), listOf(VisualMod.create(ModType.GLOW)))),
    )

    /** ms per frame over one loop; [fresh] = a different (equal) document every frame. */
    private fun time(r: FrameRenderer, src: StickerSource, d: AnimDoc, fresh: Boolean): Double {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        var cur = d
        val t0 = System.nanoTime()
        for (i in 0 until frames) {
            // a slider drag: every frame sees a new document (equal content, new identity)
            if (fresh) cur = d.copy(elements = d.elements.map { it.copy(name = it.name) })
            r.render(src, cur, i / frames.toFloat(), out)
        }
        return (System.nanoTime() - t0) / 1e6 / frames
    }

    /** ms per frame for the scene evaluation alone (no drawing). */
    private fun evalTime(src: StickerSource, d: AnimDoc): Double {
        val n = 400
        val t0 = System.nanoTime()
        for (i in 0 until n) {
            val ev = FrameRenderer.eval(d, (i % frames) / frames.toFloat(), size, src)
            for (e in d.elements) ev.state(e.id)
        }
        return (System.nanoTime() - t0) / 1e6 / n
    }

    @Test
    fun bench() {
        val prep = StickerPrep.prepare(sticker(), 360, KeySettings())
        val src = StickerSource { prep }
        val r = FrameRenderer(size)
        val lines = ArrayList<String>()
        lines += String.format("%-22s %10s %10s %10s", "scene", "cycle ms", "drag ms", "eval ms")
        for ((name, d) in scenes()) {
            // warm up (JIT, lazy layers)
            time(r, src, d, false); time(r, src, d, true)
            val cyc = (0 until 3).minOf { time(r, src, d, false) }
            val drag = (0 until 3).minOf { time(r, src, d, true) }
            val ev = (0 until 3).minOf { evalTime(src, d) }
            lines += String.format("%-22s %10.2f %10.2f %10.3f", name, cyc, drag, ev)
        }
        val text = lines.joinToString("\n")
        println(text)
        File("build/render-bench.txt").writeText(text + "\n")
    }

    /** Raw pixels of a few frames of every scene (build/bench-frames), to compare renderer versions byte for byte. */
    @Test
    fun dumpFrames() {
        val prep = StickerPrep.prepare(sticker(), 360, KeySettings())
        val r = FrameRenderer(size)
        val dir = File("build/bench-frames").apply { mkdirs() }
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val px = IntArray(size * size)
        for ((name, d) in scenes()) for (i in listOf(0, 7, 13, 22)) {
            r.render({ prep }, d, i / frames.toFloat(), out)
            out.getPixels(px, 0, size, 0, 0, size, size)
            val buf = java.nio.ByteBuffer.allocate(px.size * 4).also { it.asIntBuffer().put(px) }
            File(dir, "${name.replace(Regex("[^a-z0-9]+"), "_")}_$i.bin").writeBytes(buf.array())
        }
    }
}
