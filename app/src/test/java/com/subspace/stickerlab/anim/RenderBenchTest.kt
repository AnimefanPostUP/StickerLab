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
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.OutputSettings
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.TimeCurve
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Effect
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

    private fun st(id: String, mo: MotionSettings, mods: List<Effect> = emptyList(), parent: String? = null, tr: Transform = Transform()) =
        Element(id = id, name = id, kind = ElementKind.IMAGE, image = "s", parentId = parent, motion = mo, mods = mods, transform = tr)

    private fun doc(vararg els: Element) = AnimDoc(version = 2, output = OutputSettings(frames = frames), elements = els.toList())

    private val boneSystem = BoneSystem(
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
        "trail 3mo" to doc(st("a", motions(3), listOf(Effect.create(EffectType.TRAIL)))),
        "motion blur 3mo" to doc(st("a", motions(3), listOf(Effect.create(EffectType.MOTION_BLUR)))),
        "afterimage 3mo" to doc(st("a", motions(3), listOf(Effect.create(EffectType.AFTERIMAGE)))),
        "bend/jiggle 3mo" to doc(st("a", motions(3), listOf(Effect.create(EffectType.BEND))).copy(boneSystem = boneSystem)),
        "glow 3mo" to doc(st("a", motions(3), listOf(Effect.create(EffectType.GLOW)))),
    )

    /** ms per frame over one loop; [fresh] = a different (equal) document every frame. */
    private fun time(r: FrameRenderer, src: ImageSource, d: AnimDoc, fresh: Boolean): Double {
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
    private fun evalTime(src: ImageSource, d: AnimDoc): Double {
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
        val prep = ImagePrep.prepare(sticker(), 360, KeySettings())
        val src = ImageSource { prep }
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

    /** Every effect type on its own (moving, with a bone system for Bend), particles with effects, and camera effects. */
    private fun effectScenes(): List<Pair<String, AnimDoc>> {
        val one = EffectType.entries.map { type ->
            val mod = Effect.create(type).let { if (type == EffectType.CAPTION || type == EffectType.TRIGGERED) it.copy(text = "HELLO") else it }
            "fx ${type.name}" to doc(st("a", motions(3), listOf(mod)).let { if (type == EffectType.BEND) it.copy(boneSystem = boneSystem) else it })
        }
        // a direction made by turning (effects with a free direction)
        val turned = EffectType.entries.mapNotNull { type ->
            val spec = Effect.create(type).spec.direction ?: return@mapNotNull null
            "turned ${type.name}" to doc(st("a", motions(2), listOf(Effect.create(type).let { it.copy(params = it.params + (spec.key to spec.free.toFloat()) + ("rot" to 33f)) })))
        }
        val stack = "stack glow+outline+trail" to doc(st("a", motions(3), listOf(EffectType.GLOW, EffectType.OUTLINE, EffectType.TRAIL, EffectType.HUE_CYCLE).map { Effect.create(it) }))
        val clipped = "clipped blends" to doc(st("a", motions(2), listOf(
            Effect.create(EffectType.RAINBOW).copy(blend = com.subspace.stickerlab.data.ModBlend.MULTIPLY, opacity = 0.7f),
            Effect.create(EffectType.SHINE).copy(blend = com.subspace.stickerlab.data.ModBlend.REPLACE, opacity = 0.6f),
            Effect.create(EffectType.SPARKLES).copy(clip = true),
        )))
        val parts = com.subspace.stickerlab.data.ParticleSpecs.PRESETS.take(3).map { (n, values) ->
            "particles $n" to doc(Element(id = "p_$n", name = n, kind = ElementKind.PARTICLES, particles = values, mods = listOf(Effect.create(EffectType.GLOW))))
        }
        val perParticle = "particles per-particle fx" to doc(Element(
            id = "pp", name = "pp", kind = ElementKind.PARTICLES, particles = com.subspace.stickerlab.data.ParticleSpecs.PRESETS.first().second,
            mods = listOf(Effect.create(EffectType.HUE_CYCLE).copy(space = com.subspace.stickerlab.data.EffectSpace.PER_PARTICLE)),
        ))
        val cam = "camera fx" to doc(st("a", motions(3))).let { d ->
            d.copy(camera = d.camera.copy(motion = motions(1), mods = listOf(Effect.create(EffectType.VIGNETTE), Effect.create(EffectType.TRAIL), Effect.create(EffectType.RGB_SPLIT))))
        }
        val bg = "background+sticker" to doc(
            Element(id = "bg", name = "bg", kind = ElementKind.BACKGROUND, pattern = com.subspace.stickerlab.data.BackdropSettings(on = true), mods = listOf(Effect.create(EffectType.VIGNETTE))),
            st("a", motions(2), listOf(Effect.create(EffectType.SHADOW))).copy(blend = com.subspace.stickerlab.data.ElementBlend.MULTIPLY),
        )
        return one + turned + listOf(stack, clipped) + parts + listOf(perParticle, cam, bg)
    }

    /** Raw pixels of a few frames of every scene (build/bench-frames), to compare renderer versions byte for byte. */
    @Test
    fun dumpFrames() {
        val prep = ImagePrep.prepare(sticker(), 360, KeySettings())
        val r = FrameRenderer(size)
        val dir = File("build/bench-frames").apply { mkdirs() }
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val px = IntArray(size * size)
        for ((name, d) in scenes() + effectScenes()) for (i in listOf(0, 7, 13, 22)) {
            r.render({ prep }, d, i / frames.toFloat(), out)
            out.getPixels(px, 0, size, 0, 0, size, size)
            val buf = java.nio.ByteBuffer.allocate(px.size * 4).also { it.asIntBuffer().put(px) }
            File(dir, "${name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_$i.bin").writeBytes(buf.array())
        }
    }
}
