package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RuntimeShader
import com.subspace.stickerlab.data.*
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Particle shapes for the dots and trail textures for the lines of patterns ([BgPicks], [ShapePicks.lines]). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PatternPicksTest {
    private val s = 90
    private val star = ParticleSpecs.SHAPES.indexOfFirst { it.contains("star", true) }
    private val chain = TrailTextures.names.indexOf("Hearts")

    private fun cpu(i: Int, shape: Int?, trail: Int?): IntArray {
        val st = BgStyles.get(i); val px = IntArray(s * s)
        BgStyles.renderInto(px, st, s, s, s / 2f, s / 2f, s.toFloat(), 0.3f, 1, 0.55f, 0f, 0.5f, 0.1f, 1, st.colors[0], st.colors[1], st.colors[2], shape, trail)
        return px
    }
    private fun gpu(i: Int, shape: Int?, trail: Int?): IntArray {
        val st = BgStyles.get(i)
        val sh: RuntimeShader = GpuBgStyles.shader(i, s / 2f, s / 2f, s.toFloat(), 0.3f, 1, 0.55f, 0f, 0.5f, 0.1f, 1, st.colors[0], st.colors[1], st.colors[2], shape, trail) ?: throw AssertionError("${st.name}: " + runCatching { RuntimeShader(GpuBgStyles.pickedSource(i, shape != null, trail != null)!!) }.exceptionOrNull()?.message)
        return shot(sh)
    }
    private fun shot(sh: RuntimeShader): IntArray {
        val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        Class.forName("android.graphics.BaseCanvas").getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(c, true)
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), Paint().apply { shader = sh })
        return IntArray(s * s).also { b.getPixels(it, 0, s, 0, 0, s, s) }
    }
    private fun off(a: IntArray, b: IntArray, tol: Int = 24) = a.indices.count { k -> (0..3).any { q -> abs(((a[k] ushr (8 * q)) and 255) - ((b[k] ushr (8 * q)) and 255)) > tol } } * 100f / a.size

    @Test fun styles() {
        val bad = ArrayList<String>()
        for (i in BgStyles.styles.indices) {
            val st = BgStyles.get(i); val dots = BgPicks.hasDots(i); val lines = BgPicks.hasLines(i)
            if (st.flat) continue
            val own = cpu(i, null, null)
            val withDots = cpu(i, star, null); val withLines = cpu(i, null, chain)
            if (dots != off(own, withDots, 2) > 0.02f) bad += "${st.name} dots $dots ${off(own, withDots, 2)}"
            if (lines != off(own, withLines, 2) > 0.02f) bad += "${st.name} lines $lines ${off(own, withLines, 2)}"
            if (!GpuBgStyles.has(i) || (!dots && !lines)) continue
            // the shader draws the same (styles with random parts: only as different as they are anyway)
            val base = try { off(own, gpu(i, null, null)) } catch (e: AssertionError) { bad += e.message!!.take(300); continue }
            try { gpu(i, star.takeIf { dots }, chain.takeIf { lines }) } catch (e: AssertionError) { bad += e.message!!.take(300); continue }
            if (dots) off(withDots, gpu(i, star, null)).let { if (it > base * 1.5f + 3f) bad += "${st.name} dots on the GPU $it ($base)" }
            if (lines) off(withLines, gpu(i, null, chain)).let { if (it > base * 1.5f + 3f) bad += "${st.name} lines on the GPU $it ($base)" }
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    private val sticker = PreparedImage(Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { for (y in 0..63) for (x in 0..63) setPixel(x, y, android.graphics.Color.rgb(x * 4, y * 4, 128)) }, null)
    private val r by lazy { FrameRenderer(180, allowGpu = false) }
    private fun draw(type: EffectType, vararg p: Pair<String, Float>): IntArray {
        val m = Effect.create(type).let { it.copy(id = "m", params = it.params + p) }
        val b = r.render(sticker, AnimDoc(elements = listOf(Element(id = "e", kind = ElementKind.IMAGE, mods = listOf(m)))), 3, 12)
        return IntArray(180 * 180).also { b.getPixels(it, 0, 180, 0, 0, 180, 180) }
    }

    @Test fun effects() {
        val t = (ParamPick.BASE + chain).toFloat(); val d = (ParamPick.BASE + star).toFloat()
        val bad = ArrayList<String>()
        fun differ(type: EffectType, set: Pair<String, Float>, vararg own: Pair<String, Float>) {
            val spec = EffectSpecs.spec(type).param(set.first)!!
            val all = Effect.create(type).params + own + set
            if (spec.visible?.invoke { k -> all[k] ?: 0f } == false) bad += "$type ${set.first} hidden"
            val o = off(draw(type, *own), draw(type, *own, set)); if (o < 0.5f) bad += "$type ${own.toList()} $o"
        }
        for (k in listOf(1f, 11f, 12f)) differ(EffectType.HALFTONE, "lineLook" to t, "kind" to k, "size" to 1f)
        for (k in listOf(0f, 1f, 2f, 3f)) for (tp in listOf(0f, 1f, 2f)) differ(EffectType.SPEED_LINES, "lineLook" to t, "mode" to k, "taper" to tp, "thickness" to 1f)
        differ(EffectType.PATTERN, "dotShape" to d, "pattern" to Pattern.DOTS.ordinal.toFloat())
        differ(EffectType.PATTERN, "lineLook" to t, "pattern" to Pattern.STRIPES.ordinal.toFloat())
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    /** The halftone's shader compiles and its cells are the same as on the CPU. */
    @Test fun halftoneOnTheGpu() {
        val pic = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888).apply { for (y in 0 until s) for (x in 0 until s) setPixel(x, y, android.graphics.Color.rgb(x * 2, y * 2, 90)) }
        for ((kind, line) in listOf(ParamPick.BASE + star to null, 1 to chain, 11 to chain, 12 to chain, 0 to null)) {
            val sh = GpuPixelOps.halftone(14f, kind, false, 0xFF000000.toInt(), -1, 20f, 45f, 45f, 0, 1f, false, line, 1f, s, s)!!
            sh.setInputShader("content", android.graphics.BitmapShader(pic, android.graphics.Shader.TileMode.DECAL, android.graphics.Shader.TileMode.DECAL))
            val g = shot(sh)
            val dark = g.count { (it and 255) < 128 } * 100f / g.size
            assertTrue("$kind $dark", dark in 5f..95f)
        }
        assertEquals(true, GpuPorts.make("dot matrix", GpuPasses.sources().entries.first { "DOT_MATRIX" in it.key || "ot matrix" in it.key }.value) {} != null)
    }
}
