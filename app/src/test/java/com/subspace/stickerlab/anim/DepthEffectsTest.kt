package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.EffectSpecs
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLog
import java.io.File
import kotlin.math.abs

/** The depth effects ([DepthFx]): the scene's depth picture, and every effect on the CPU and as its shader. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class DepthEffectsTest {
    private val n = 160
    private val types = EffectType.entries.filter { it in DepthFx.TYPES }

    /** Three layers over an empty (or filled) frame, and their depths. */
    private val picture: Bitmap by lazy {
        val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, 160f, Color.rgb(120, 190, 240), Color.rgb(250, 220, 170), Shader.TileMode.CLAMP)
        c.drawRect(0f, 20f, 160f, 160f, p); p.shader = null
        p.color = Color.rgb(70, 160, 90); c.drawRect(20f, 60f, 95f, 150f, p)
        p.color = Color.WHITE; for (i in 0..4) c.drawCircle(35f + i * 11f, 72f, 3f, p)
        p.color = Color.rgb(230, 80, 60); c.drawCircle(100f, 105f, 32f, p)
        p.color = Color.BLACK; c.drawCircle(90f, 97f, 4f, p); c.drawCircle(110f, 97f, 4f, p)
        b
    }
    private val depth: Bitmap by lazy {
        val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(Color.WHITE)
        p.color = DepthPicture.gray(0.82f); c.drawRect(0f, 20f, 160f, 160f, p)
        p.color = DepthPicture.gray(0.5f); c.drawRect(20f, 60f, 95f, 150f, p)
        p.color = DepthPicture.gray(0.25f); c.drawCircle(100f, 105f, 32f, p)
        b
    }

    private fun ctx(t: Float, scene: Boolean) = EffectContext(
        n, n, t, n.toFloat(), BitmapLayer(picture.copy(Bitmap.Config.ARGB_8888, true)), PointF(80f, 80f), 80f, RectF(0f, 0f, 160f, 160f),
    ).also { if (scene) it.depth = { BitmapLayer(depth) } }

    private fun cpu(type: EffectType, t: Float, scene: Boolean = true): Bitmap {
        ShadowLog.clear()
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        EffectRenderer(n, n).apply(listOf(Effect.create(type).copy(clip = false)), ctx(t, scene)).draw(Canvas(out), 0f, 0f, null)
        ShadowLog.getLogs().firstOrNull { it.msg.startsWith("effect ") && it.msg.endsWith(" failed") }?.let { throw AssertionError(it.msg, it.throwable) }
        return out
    }

    /** The shader run in software over the picture and its depth side by side. */
    private fun shader(type: EffectType, t: Float): Bitmap {
        val pack = Bitmap.createBitmap(2 * n, n, Bitmap.Config.ARGB_8888)
        Canvas(pack).run { drawBitmap(picture, 0f, 0f, null); drawBitmap(depth, n.toFloat(), 0f, null) }
        val g = Gx(EffectRenderer(n, n), Effect.create(type), ctx(t, true))
        val sh = DepthFx.shader(type, g) ?: throw AssertionError("$type: nothing to draw, or it does not compile")
        sh.setInputShader("content", BitmapShader(pack, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        // (Skia runs shaders in software too; only a check in the framework says no)
        val c = Canvas(out)
        Class.forName("android.graphics.BaseCanvas").getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(c, true)
        c.drawRect(0f, 0f, n.toFloat(), n.toFloat(), Paint().apply { shader = sh })
        return out
    }

    /** The mean difference per channel, premultiplied (0..255). */
    private fun diff(a: Bitmap, b: Bitmap): Double {
        val x = IntArray(n * n); val y = IntArray(n * n)
        a.getPixels(x, 0, n, 0, 0, n, n); b.getPixels(y, 0, n, 0, 0, n, n)
        var d = 0.0
        for (i in x.indices) {
            val p = x[i] ushr 24; val q = y[i] ushr 24
            d += abs(p - q)
            for (k in intArrayOf(0, 8, 16)) d += abs(((x[i] ushr k) and 255) * p - ((y[i] ushr k) and 255) * q) / 255.0
        }
        return d / (n * n * 4)
    }

    /** Their patterns come from a noise the shader makes in its own way. */
    private val noisy = setOf(EffectType.DEPTH_FOG_ROLL, EffectType.DEPTH_GROUND_MIST, EffectType.DEPTH_SHAFTS, EffectType.DEPTH_DISSOLVE, EffectType.DEPTH_GLITCH)

    @Test fun theyAreAllThere() {
        assertEquals(41, types.size)
        for (t in types) assertTrue("$t", GenFx.kernel(t) is GenK.Pass)
        assertTrue(GpuPasses.sources().keys.containsAll(types.map { "pass $it" }))
        for (t in types) assertTrue("$t", EffectSpecs.spec(t).label.length <= 26)
    }

    @Test fun eachDrawsLoopsAndLooksTheSameAsItsShader() {
        val bad = ArrayList<String>()
        val cell = 162
        val sheet = Bitmap.createBitmap(cell * 9, cell * 14, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet).apply { drawColor(Color.rgb(110, 110, 125)) }
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.BLACK }
        for ((i, type) in types.withIndex()) try {
            val a = cpu(type, 0.17f); val b = cpu(type, 0.43f)
            if (diff(a, picture) < 0.3 && diff(b, picture) < 0.3) bad += "$type draws nothing"
            val seam = diff(cpu(type, 0f), cpu(type, 1f))
            if (seam > 0.5) bad += "$type: seam $seam"
            val round = cpu(type, 0.43f, scene = false)
            if (diff(round, picture) < 0.2 && diff(cpu(type, 0.17f, scene = false), picture) < 0.2) bad += "$type does nothing on an element"
            val g = shader(type, 0.43f)
            val off = diff(b, g)
            println("DEPTHFX $type ${"%.2f".format(off)}")
            if (off > (if (type in noisy) 25.0 else 1.5)) bad += "$type: the shader differs by $off"
            val x = i % 3 * 3 * cell.toFloat(); val y = i / 3 * cell.toFloat()
            sc.drawBitmap(a, x, y, null); sc.drawBitmap(b, x + cell, y, null); sc.drawBitmap(g, x + 2 * cell, y, null)
            sc.drawText(EffectSpecs.spec(type).label, x + 3, y + 12, label)
        } catch (e: Throwable) { bad += "$type: ${e.stackTraceToString().lines().take(4)}" }
        File("build/render-check").mkdirs()
        File("build/render-check/depth.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    // ---- the Depth node -----------------------------------------------------------------------------------

    private fun node(out: String, params: Map<String, Float> = emptyMap()) = Effect.create(EffectType.NODE_FX).copy(
        graph = NodeGraph(listOf(GNode("d", NodeLib.DEPTH), GNode("o", NodeLib.OUTPUT)), listOf(GLink("d", out, "o", "color"))),
        params = params.mapKeys { "d." + it.key }, colors = emptyMap(), clip = false,
    )

    @Test fun theDepthNodeGivesTheDepth() {
        fun at(m: Effect): List<Int> {
            val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            EffectRenderer(n, n).apply(listOf(m), ctx(0f, true)).draw(Canvas(out), 0f, 0f, null)
            // the disc (0.25), the box (0.5), the back (0.82)
            return listOf(100 to 120, 40 to 120, 10 to 40).map { (x, y) -> Color.red(out.getPixel(x, y)) }
        }
        fun near(what: String, want: List<Float>, got: List<Int>) = assertTrue("$what: $got", want.zip(got).all { (w, g) -> abs(w * 255 - g) < 4 })
        near("depth", listOf(0.25f, 0.5f, 0.82f), at(node("depth")))
        near("image", listOf(0.25f, 0.5f, 0.82f), at(node("image")))
        near("range", listOf(0f, 0.5f, 1f), at(node("depth", mapOf("near" to 0.3f, "far" to 0.7f))))
        near("turned around", listOf(0.75f, 0.5f, 0.18f), at(node("depth", mapOf("near" to 1f, "far" to 0f))))
        near("out of focus", listOf(0.8f, 0f, 1f), at(node("blur")))
    }

    @Test fun theDepthNodeOnTheCameraSeesTheLayers() {
        val els = arrayOf(shape("a", 0.2f), shape("b", 0.5f), shape("c", 0.8f))
        val lens = mapOf("spread" to 0.5f)
        val l = levels(lens, listOf(node("depth")), *els)
        assertTrue("$l", l[0] > l[1] + 30 && l[1] > l[2] + 30)
        // a depth effect inside an Effects node gets it too
        val stack = Effect.create(EffectType.NODE_FX).copy(
            graph = NodeGraph(listOf(GNode("e", "element"), GNode("s", NodeLib.EFFECTS, mods = listOf(view)), GNode("o", NodeLib.OUTPUT)), listOf(GLink("e", "image", "s", "image"), GLink("s", "image", "o", "color"))),
            params = emptyMap(), colors = emptyMap(),
        )
        assertEquals(levels(lens, listOf(view), *els), levels(lens, listOf(stack), *els))
    }

    // ---- the scene's own depth picture ----------------------------------------------------------------

    private fun shape(id: String, x: Float, depth: Float = 0f) = Element(id = id, kind = ElementKind.SHAPE, transform = Transform(x = x, y = 0.5f, size = 0.25f, depth = depth))

    /** Gray level of the depth view at three places: left, middle, right. */
    private fun levels(lens: Map<String, Float>, mods: List<Effect>, vararg e: Element): List<Int> {
        val cam = Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA, lens = lens, mods = mods)
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        FrameRenderer(n).render({ null }, AnimDoc(version = 2, elements = e.toList(), camera = cam), 0f, out, cameraView = true)
        return listOf(0.2f, 0.5f, 0.8f).map { Color.red(out.getPixel((it * n).toInt(), n / 2)) }
    }

    private val view = Effect.create(EffectType.DEPTH_VIEW).let { it.copy(params = it.params + ("amount" to 0f)) }

    @Test fun theDepthPictureFollowsTheLayers() {
        val els = arrayOf(shape("a", 0.2f), shape("b", 0.5f), shape("c", 0.8f))
        // white = near: the last one in the drawing order is in front, without any field of view
        val l = levels(mapOf("spread" to 0.5f), listOf(view), *els)
        assertTrue("$l", l[0] < l[1] - 30 && l[1] < l[2] - 30)
        // the same layer spacing off: only their own depth counts
        val own = levels(mapOf("spread" to 0f), listOf(view), shape("a", 0.2f, -0.5f), shape("b", 0.5f), shape("c", 0.8f, 0.5f))
        assertTrue("$own", own[0] > own[1] + 30 && own[1] > own[2] + 30)
        // an element whose border cuts off what is below it is in the picture too
        val mask = Effect.create(EffectType.entries.first { com.subspace.stickerlab.data.BorderSets.isBorder(it) }).copy(blend = com.subspace.stickerlab.data.ModBlend.MASK)
        val cut = levels(mapOf("spread" to 0.5f), listOf(view), els[0], els[1], els[2].copy(mods = listOf(mask)))
        assertTrue("$cut", cut[2] > 150)
        // a second depth effect after another one
        val two = levels(mapOf("spread" to 0.5f), listOf(view.copy(id = "x", params = view.params + ("mix" to 0f)), view), *els)
        assertEquals(l, two)
    }
}
