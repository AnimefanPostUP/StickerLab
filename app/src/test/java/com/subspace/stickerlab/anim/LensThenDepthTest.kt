package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/** A depth effect after a camera lens: it finds every thing where the lens shows it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LensThenDepthTest {
    private val s = 200
    private fun square(c: Int) = PreparedImage(Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).also { it.eraseColor(c) }, null)
    private val near = square(0xFFFFFFFF.toInt())
    private val src = ImageSource { near }
    private val sky = Element(id = "sky", kind = ElementKind.BACKGROUND, mods = listOf(Effect.create(EffectType.BACKGROUND).copy(id = "p", params = mapOf("speed" to 0f), colors = mapOf("c1" to 0xFF000000.toInt(), "c2" to 0xFF000000.toInt()))))
    private val a = Element(id = "a", image = "l", transform = Transform(x = 0.62f, y = 0.6f, scale = 0.4f))
    /** The depth itself as the picture: near white, far black (or the other way round). */
    private val view = Effect.create(EffectType.DEPTH_VIEW).copy(id = "v")
    private fun shot(mods: List<Effect>, lens: Map<String, Float>, name: String): IntArray {
        val d = AnimDoc(elements = listOf(sky, a)).let { it.copy(camera = it.camera.copy(mods = mods, lens = lens)) }
        val b = FrameRenderer(s, allowGpu = false).render(src, d, 5)
        System.getenv("SHEET_DIR")?.let { dir -> File(dir, "ltd-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        return IntArray(s * s).also { b.getPixels(it, 0, s, 0, 0, s, s) }
    }
    private fun lum(p: Int) = ((p and 255) + (p shr 8 and 255) + (p shr 16 and 255)) / 3

    @Test fun theDepthIsBentLikeThePicture() {
        val bad = ArrayList<String>(); val moved = HashSet<EffectType>()
        for (l in Lenses.ALL) for ((n, cam) in listOf("plain" to emptyMap(), "depth" to mapOf("fov" to 0.6f))) {
            // no light and color of the lens: white stays the near square, black the sky
            val m = Lenses.forDepth(Effect.create(l.type).copy(id = "m"))
            val seen = shot(listOf(m), cam, "${l.type}-$n-seen"); val deep = shot(listOf(Effect.create(l.type).copy(id = "m"), view), cam, "${l.type}-$n-deep")
            val flat = shot(listOf(view), cam, "$n-flat"); val still = shot(emptyList(), cam, "$n-still")
            // the depth of the square and of the sky, from the picture without a lens
            fun mean(of: IntArray, pic: IntArray, on: Boolean) = of.indices.filter { if (on) lum(pic[it]) > 250 else lum(pic[it]) < 5 }.map { lum(of[it]) }.average()
            val sq = mean(flat, still, true); val far = mean(flat, still, false)
            assertTrue("$sq $far", abs(sq - far) > 40)
            fun wrong(of: IntArray) = seen.indices.count { i -> val on = lum(seen[i]) > 250; (on || lum(seen[i]) < 5) && abs(lum(of[i]) - (if (on) sq else far)) > abs(sq - far) * 0.5 } * 100f / seen.size
            println("BEND ${l.type} $n: ${wrong(deep)} % wrong, unbent ${wrong(flat)} %")
            if (wrong(deep) > 1f) bad += "${l.type} $n: ${wrong(deep)} % of the pixels have another's depth"
            if (wrong(flat) > 1f) moved += l.type
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
        assertTrue("$moved", moved.size >= 7)
    }

    /** The shader of a lens for the depth draws what the CPU does. */
    @Test fun theShaderBendsItTheSame() {
        val pic = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888).also { val c = Canvas(it); c.drawColor(DepthPicture.gray(0.8f)); c.drawCircle(120f, 110f, 45f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DepthPicture.gray(0.2f) }) }
        fun ctx() = EffectContext(s, s, 0.13f, s.toFloat(), BitmapLayer(pic.copy(Bitmap.Config.ARGB_8888, true)), PointF(100f, 100f), 100f, RectF(0f, 0f, 200f, 200f), seed = 5)
        for (l in Lenses.ALL) for (past in listOf(0f, 4f)) {
            val m = Lenses.forDepth(Effect.create(l.type).copy(id = "m")).let { it.copy(params = it.params + ("past" to past)) }
            val sh = RuntimeShader(GpuPasses.sources().getValue("pass ${m.type}"))
            with(GpuGen) { sh.common(Gx(EffectRenderer(s, s), m, ctx()), LensShaders.PORTS.getValue(m.type)) }
            sh.setFloatUniform("wh", s.toFloat(), s.toFloat())
            sh.setInputShader("content", BitmapShader(pic, Shader.TileMode.DECAL, Shader.TileMode.DECAL).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
            val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); val c = Canvas(out)
            Class.forName("android.graphics.BaseCanvas").getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(c, true)
            c.drawPaint(Paint().apply { shader = sh })
            val cpu = (EffectRenderer(s, s).apply(listOf(m), ctx()) as BitmapLayer).bitmap
            var n = 0L; for (y in 0 until s) for (x in 0 until s) n += abs(lum(out.getPixel(x, y)) - lum(cpu.getPixel(x, y)))
            assertTrue("${l.type} past $past: ${n / (s * s).toFloat()}", n / (s * s).toFloat() < 1.6f)
        }
    }
}
