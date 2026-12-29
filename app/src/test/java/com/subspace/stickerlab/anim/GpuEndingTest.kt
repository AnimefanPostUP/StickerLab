package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Effects that put their result onto the layer in their own shader ([GpuEnding]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class GpuEndingTest {
    private val s = 160
    @After fun off() { GpuFast.set(false, false) }

    private fun bitmap(w: Int = s, draw: (Canvas) -> Unit) = Bitmap.createBitmap(w, s, Bitmap.Config.ARGB_8888).also {
        draw(Canvas(it).also { c -> Class.forName("android.graphics.BaseCanvas").getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(c, true) })
    }
    private val picture by lazy { bitmap { c ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(20f, 20f, 140f, 140f, intArrayOf(Color.RED, Color.CYAN, Color.YELLOW), null, Shader.TileMode.CLAMP)
        c.drawOval(25f, 30f, 120f, 130f, p); p.shader = null
        p.color = 0x90FF40FF.toInt(); c.drawCircle(120f, 40f, 22f, p)
    } }
    private fun through(src: String, input: Bitmap, set: RuntimeShader.() -> Unit) = bitmap(input.width) { c ->
        val sh = RuntimeShader(src).apply(set)
        sh.setInputShader("content", BitmapShader(input, Shader.TileMode.DECAL, Shader.TileMode.DECAL).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
        c.drawPaint(Paint().apply { shader = sh })
    }
    private fun off(a: Bitmap, b: Bitmap): Int {
        var most = 0
        for (y in 0 until s) for (x in 0 until s) {
            val p = a.getPixel(x, y); val q = b.getPixel(x, y); val pa = p ushr 24; val qa = q ushr 24
            most = maxOf(most, abs(pa - qa))
            for (k in intArrayOf(0, 8, 16)) most = maxOf(most, abs(((p shr k) and 255) * pa / 255 - ((q shr k) and 255) * qa / 255))
        }
        return most
    }

    /** Reads its surroundings, turns colors, is half clear in places and reaches past the picture. */
    private val effect = """
uniform shader content;
uniform float2 wh;
half4 main(float2 p) {
    half4 a = content.eval(p + float2(6.0, 3.0));
    return half4(a.b, a.r * 0.5, a.g, a.a) * half(0.4 + 0.6 * step(80.0, p.y)) + half4(0.1, 0.0, 0.05, 0.1);
}"""

    @Test fun inOneShaderIsTheSame() {
        val res = through(effect, picture) { setFloatUniform("wh", s.toFloat(), s.toFloat()) }
        val pack = bitmap(2 * s) { c -> c.drawBitmap(picture, 0f, 0f, null); c.drawColor(0); c.drawRect(s.toFloat(), 0f, 2f * s, s.toFloat(), Paint().apply { color = Color.GREEN }) }
        val blends = mapOf(ModBlend.REPLACE to BlendMode.SRC, ModBlend.OVER to BlendMode.SRC_OVER, ModBlend.MULTIPLY to BlendMode.MULTIPLY, ModBlend.SCREEN to BlendMode.SCREEN)
        assertEquals(GpuEnding.BLENDS, blends.keys)
        for ((blend, mode) in blends) for (clip in listOf(true, false)) for (op in listOf(1f, 0.4f)) {
            val a = Math.round(op * 255)
            // as [GpuEffects.endResult] does it
            val cut = bitmap { c -> c.drawBitmap(res, 0f, 0f, null); if (clip) c.drawBitmap(picture, 0f, 0f, Paint().apply { blendMode = BlendMode.DST_IN }) }
            val old = bitmap { c ->
                c.drawBitmap(picture, 0f, 0f, null)
                if (blend == ModBlend.REPLACE) { c.drawColor(Color.argb(255 - a, 0, 0, 0), BlendMode.DST_IN); c.drawBitmap(cut, 0f, 0f, Paint().apply { alpha = a; blendMode = BlendMode.PLUS }) }
                else c.drawBitmap(cut, 0f, 0f, Paint().apply { alpha = a; blendMode = mode })
            }
            run {
                val e = GpuEnding(BitmapLayer(picture), clip, blend, op)
                val new = through(e.source(effect, false), picture) { setFloatUniform("wh", s.toFloat(), s.toFloat()); setFloatUniform("endOp_", e.op) }
                assertTrue("$blend, cut $clip, at $op: ${off(old, new)}", off(old, new) <= 3)
            }
            // a pack: the same on the left, nothing on the right
            if (clip) {
                val e = GpuEnding(BitmapLayer(picture), true, blend, op)
                val new = through(e.source(effect.replace("p + float2(6.0, 3.0)", "p"), true), pack) { setFloatUniform("wh", s.toFloat(), s.toFloat()); setFloatUniform("endOp_", e.op) }
                for (y in 0 until s step 7) for (x in s until 2 * s step 7) assertEquals(0, new.getPixel(x, y))
            }
        }
    }

    @Test fun everyShaderTakesIt() {
        val all = GpuPasses.sources().filterKeys { it.startsWith("pass ") || it.startsWith("relief ") || it == "relight" }
        assertTrue(all.size > 100)
        val bad = ArrayList<String>(); var no = 0
        for ((name, src) in all) {
            if (!GpuEnding.can(src)) { no++; continue }
            try { RuntimeShader(GpuEnding.with(src, true, ModBlend.OVER, "uniform float2 wh;" in src)) } catch (e: RuntimeException) { if (runCatching { RuntimeShader(src) }.isSuccess) bad += "$name: ${e.message?.take(120)}" }
        }
        println("ENDS ${all.size} shaders, $no without")
        assertTrue(bad.take(5).toString(), bad.isEmpty())
    }

    /** The memory of the pictures recorded for [m], in frames, and what came of it. */
    private fun recorded(m: Effect, ends: Boolean): Pair<Float, Layer> {
        GpuFast.set(true, true); GpuFast.ends = ends
        val nodes = NodePool()
        val base = nodes.surface(s, s).let { it.canvas.drawBitmap(picture, 0f, 0f, null); it.finish() }
        val before = nodes.pending
        val fx = GpuEffects(s, s, nodes)
        val out = fx.apply(listOf(m), EffectContext(s, s, 0.3f, s.toFloat(), base, PointF(80f, 80f), 50f, RectF(25f, 30f, 142f, 130f)))
        return ((nodes.pending - before) / (4f * s * s)) to out
    }

    @Test fun fewerPictures() {
        for (t in listOf(EffectType.EDGE_TINT, EffectType.BEAUTY_SMOOTH, EffectType.RELIGHT, EffectType.DUOTONE)) for (op in listOf(1f, 0.6f)) {
            val m = Effect.create(t).copy(opacity = op)
            val (old, a) = recorded(m, false); val (new, b) = recorded(m, true)
            println("PICTURES $t at $op (${m.blend}): $old -> $new")
            assertTrue("$t", a is NodeLayer && b is NodeLayer && b.w == s && b.h == s)
            assertTrue("$t: $old, $new", new < old)
        }
    }
}
