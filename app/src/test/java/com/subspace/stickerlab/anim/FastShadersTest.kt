package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.anim.GpuGen.common
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The shaders of [MovedCopies] and [GpuPassesEdges], run in software against what they replace. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class FastShadersTest {
    private val s = 200
    private fun soft(b: Bitmap) = Canvas(b).also {
        Class.forName("android.graphics.BaseCanvas").getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(it, true)
    }
    private fun bitmap(w: Int = s, draw: (Canvas) -> Unit) = Bitmap.createBitmap(w, s, Bitmap.Config.ARGB_8888).also { draw(soft(it)) }
    /** Thin and slanted parts, a hole, soft and half clear ones, one cut by the frame. */
    private fun limbs() = bitmap { c ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(30f, 20f, 160f, 150f, intArrayOf(Color.RED, Color.CYAN, Color.YELLOW), null, Shader.TileMode.CLAMP)
        c.drawOval(58f, 35f, 140f, 117f, p); c.drawRoundRect(78f, 100f, 121f, 172f, 15f, 15f, p)
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 11f
        c.drawLine(86f, 117f, 43f, 148f, p); c.drawLine(117f, 117f, 164f, 90f, p); p.strokeWidth = 5f; c.drawLine(70f, 47f, 47f, 16f, p)
        p.style = Paint.Style.FILL; p.shader = null
        p.blendMode = BlendMode.CLEAR; c.drawCircle(100f, 94f, 7f, p); p.blendMode = null
        p.color = 0x90FF40FF.toInt(); c.drawCircle(156f, 156f, 18f, p)
        p.color = Color.BLUE; c.drawRect(-10f, 78f, 23f, 129f, p)
        p.maskFilter = BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL); p.color = Color.GREEN; c.drawCircle(43f, 178f, 14f, p)
    }
    private var picture = plain()
    private fun plain(): Bitmap {
        return bitmap { c ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.shader = LinearGradient(30f, 20f, 160f, 150f, intArrayOf(Color.RED, Color.CYAN, Color.YELLOW), null, Shader.TileMode.CLAMP)
            c.drawRoundRect(55f, 45f, 145f, 140f, 20f, 20f, p)
            p.shader = null; p.color = Color.WHITE
            c.drawCircle(90f, 90f, 20f, p)
        }
    }

    /** Share of pixels off by more than [tol] in a premultiplied channel. */
    private fun differ(a: Bitmap, b: Bitmap, tol: Int): Float {
        var n = 0
        for (y in 0 until s) for (x in 0 until s) {
            val p = a.getPixel(x, y); val q = b.getPixel(x, y)
            val pa = p ushr 24; val qa = q ushr 24
            if (abs(pa - qa) > tol || listOf(0, 8, 16).any { abs(((p shr it) and 255) * pa / 255 - ((q shr it) and 255) * qa / 255) > tol }) n++
        }
        return n * 100f / (s * s)
    }

    private fun through(sh: RuntimeShader, src: Bitmap, input: String) = bitmap(src.width) { c ->
        sh.setInputShader(input, BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
        c.drawPaint(Paint().apply { shader = sh })
    }

    private fun check(what: String, old: Bitmap, new: Bitmap, tol: Int, most: Float) {
        val d = differ(old, new, tol)
        println("$what: $d % differ by more than $tol (the picture itself: ${differ(old, picture, tol)} %)")
        assertTrue("$what changes nothing", differ(old, picture, tol) > 3f)
        assertTrue("$what: $d", d <= most)
    }

    // ---- copies -------------------------------------------------------------------------------------

    private fun move(k: Int) = Matrix().apply { setRotate(7f * k, 100f, 100f); postScale(1f - 0.05f * k, 1f - 0.05f * k, 80f, 100f); postTranslate(5.3f * k, -3.7f * k) }

    private fun copies(what: String, list: List<CopyAt>, plus: Boolean) {
        val colors = list.any { it.cm != null }
        // one by one in half floats: in bytes every copy added is rounded, 16 of them up to 8 steps off
        val old = Bitmap.createBitmap(s, s, Bitmap.Config.RGBA_F16).also { b ->
            val c = soft(b)
            val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            if (plus) p.blendMode = BlendMode.PLUS
            for (k in list) { p.alpha = (k.alpha * 255).roundToInt(); p.colorFilter = k.cm?.let { ColorMatrixColorFilter(it) }; c.drawBitmap(picture, k.m, p) }
        }
        val n = MovedCopies.room(list.size)!!
        val rs = RuntimeShader(MovedCopies.source(n, colors))
        assertTrue(MovedCopies.set(rs, list, n, colors, plus, s, s))
        check(what, old, through(rs, picture, "atlas"), 3, 0.1f)
    }

    @Test fun copiesInOneShaderAreTheSame() {
        copies("trail", (6 downTo 1).map { CopyAt(move(it), (0.8f * (1 - it / 8f) * 255).roundToInt() / 255f) }, false)
        copies("motion blur", (0 until 16).map { CopyAt(move(it), 16 / 255f) }, true)
        copies("colored copies", (10 downTo 1).map { k ->
            CopyAt(move(k), 0.6f, ColorMatrices.hueRotation(30f * k).apply { postConcat(ColorMatrices.toward(Color.MAGENTA, 0.4f)) })
        }, false)
        copies("32 copies", (32 downTo 1).map { CopyAt(move(it / 4), 26 / 255f, ColorMatrices.toward(Color.GREEN, 0.3f)) }, true)
        assertEquals(null, MovedCopies.room(MovedCopies.MOST + 1))
        val tilted = Matrix().apply { setValues(floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0.001f, 0f, 1f)) }
        assertTrue(!MovedCopies.set(RuntimeShader(MovedCopies.source(8, false)), listOf(CopyAt(tilted, 1f)), 8, false, false, s, s))
    }

    private fun context(m: VisualMod, t: Float) = ModContext(s, s, t, s.toFloat(), BitmapLayer(picture), PointF(100f, 92f), 65f, RectF(55f, 45f, 145f, 140f))

    @Test fun theReflectionIsTheSame() {
        for (tint in listOf(0, 0x603060FF)) {
            val m = VisualMod.create(ModType.REFLECTION).let { it.copy(params = it.params + mapOf("ripple" to 0.6f, "fade" to 0.5f), colors = it.colors + ("tint" to tint)) }
            val ctx = context(m, 0.3f)
            val old = bitmap { c -> ModRenderer(s, s).reflection(m, ctx, c) }
            val u = s.toFloat(); val gap = m.p("gap") * 0.1f * u
            val rs = RuntimeShader(MovedCopies.REFLECTION)
            MovedCopies.setReflection(rs, s, s, 140f + gap / 2, gap, (0.1f + m.p("fade")) * 95f, m.p("ripple") * 0.02f * u, TAU / (0.06f * u), TAU * m.i("speed") * ctx.t, m.p("amount"), m.c("tint"))
            check("reflection", old, through(rs, picture, "atlas"), 4, 0.5f)
        }
    }

    // ---- passes that were on the CPU ------------------------------------------------------------------

    private fun gx(type: ModType, params: Map<String, Float>, t: Float): Gx {
        val m = VisualMod.create(type).let { it.copy(params = it.params + params) }
        return Gx(ModRenderer(s, s), m, context(m, t))
    }

    private fun onCpu(g: Gx) = bitmap { c -> assertTrue(g.fx.draw(g.m, g.ctx, c) != Effects.Out.NONE) }

    /** [GpuDistance.pack] in software. */
    private fun pack(outside: Boolean, reach: Float, steps8: Boolean = false): Bitmap {
        var b = bitmap(2 * s) { c -> c.drawBitmap(picture, 0f, 0f, null); c.drawBitmap(picture, s.toFloat(), 0f, null) }
        b = through(RuntimeShader(EdgeClamp.wide(GpuDistance.SEEDS)).apply { setFloatUniform("W", s.toFloat()); setFloatUniform("outside", if (outside) 1f else 0f) }, b, "content")
        var st = Integer.highestOneBit(kotlin.math.ceil(reach).toInt())
        val steps = ArrayList<Int>()
        while (st >= 1) { steps += st; st /= 2 }
        for (k in steps + 1) b = through(RuntimeShader(EdgeClamp.wide(GpuDistance.STEP)).apply { setFloatUniform("W", s.toFloat()); setFloatUniform("H", s.toFloat()); setFloatUniform("stp", k.toFloat()); setFloatUniform("steps8", if (steps8) 1f else 0f) }, b, "content")
        return b
    }

    private fun cut(b: Bitmap) = Bitmap.createBitmap(b, 0, 0, s, s)

    private fun onDistances(type: ModType, g: Gx): Bitmap {
        val d = GpuPassesEdges.DIST.getValue(type)
        val cap = d.cap(g); val inner = d.inner?.invoke(g)
        var b = pack(d.outside, cap, steps8 = inner != null)
        if (inner != null) {
            val a = b; val i = pack(false, inner)
            b = bitmap(3 * s) { c -> c.drawBitmap(a, 0f, 0f, null); c.drawBitmap(i, Rect(s, 0, 2 * s, s), Rect(2 * s, 0, 3 * s, s), null) }
        }
        val rs = RuntimeShader(GpuPasses.distSrc(d)).apply {
            common(g, d.port)
            setFloatUniform("wh", s.toFloat(), s.toFloat()); setFloatUniform("dfCap", cap); setFloatUniform("dfIn", if (d.outside) 0f else 1f)
            inner?.let { setFloatUniform("dfCap2", it) }
        }
        return cut(through(rs, b, "content"))
    }

    @Test fun shadowTendrils() {
        for (t in listOf(0f, 0.37f)) {
            val g = gx(ModType.SHADOW_TENDRILS, mapOf("size" to 0.6f, "count" to 14f, "speed" to 2f), t)
            check("tendrils $t", onCpu(g), onDistances(ModType.SHADOW_TENDRILS, g), 24, 0.1f)
        }
    }

    private fun relit(g: Gx): Bitmap {
        var b = pack(false, GpuPassesEdges.reliefReach(g), steps8 = true)
        for (src in listOf(GpuPassesEdges.RELIGHT_ACROSS, GpuPassesEdges.RELIGHT_DOWN, GpuPassesEdges.RELIGHT_LIGHT)) {
            b = through(RuntimeShader(EdgeClamp.wide(src)).apply { GpuPassesEdges.setRelight(this, g, src == GpuPassesEdges.RELIGHT_LIGHT) }, b, "content")
        }
        return cut(b)
    }

    @Test fun relight() {
        for (sticker in listOf(false, true)) {
            if (sticker) picture = limbs()
            for (bevel in listOf(0.1f, 0.5f, 1f)) {
                val g = gx(ModType.RELIGHT, mapOf("bevel" to bevel, "shine" to 0.8f), 0.4f)
                check("relight $bevel $sticker", onCpu(g), relit(g), 6, 0.5f)
            }
        }
    }

    @Test fun tendrilsOfASticker() {
        picture = limbs()
        val g = gx(ModType.SHADOW_TENDRILS, mapOf("size" to 0.8f, "count" to 30f), 0.3f)
        check("tendrils of a sticker", onCpu(g), onDistances(ModType.SHADOW_TENDRILS, g), 24, 0.1f)
    }

    @Test fun neonEdges() {
        for (width in listOf(0f, 0.4f, 1f)) {
            val g = gx(ModType.NEON_EDGES, mapOf("width" to width), 0.3f)
            var b = bitmap(2 * s) { c -> c.drawBitmap(picture, 0f, 0f, null) }
            for (src in listOf(GpuPassesEdges.EDGES, GpuPassesEdges.ACROSS, GpuPassesEdges.NEON)) {
                b = through(RuntimeShader(EdgeClamp.wide(src)).apply { GpuPassesEdges.setNeon(this, g) }, b, "content")
            }
            check("neon edges $width", onCpu(g), cut(b), 6, 0.5f)
        }
    }

    // ---- on the CPU --------------------------------------------------------------------------------------

    /** Weights kept from an earlier frame give the same mesh, and another place or blend other ones. */
    @Test fun keptWeights() {
        val rig = com.subspace.stickerlab.data.Rig(
            joints = listOf(com.subspace.stickerlab.data.Joint("a", 0f, 0.15f), com.subspace.stickerlab.data.Joint("b", 0f, -0.05f), com.subspace.stickerlab.data.Joint("c", 0f, -0.25f)),
            bones = listOf(com.subspace.stickerlab.data.Bone("1", "a", "b"), com.subspace.stickerlab.data.Bone("2", "b", "c")),
        )
        val m = VisualMod.create(ModType.BEND)
        fun frame(deg: Float, dx: Float, smooth: Float): IntArray {
            val tree = rig.tree()
            val pose = RigPose(tree, Matrix().apply { setTranslate(100f + dx, 92f) }, Jiggle.pose(tree, floatArrayOf(deg, -deg), s.toFloat(), FloatArray(2)), s.toFloat())
            val c0 = context(m, 0f)
            val ctx = ModContext(s, s, 0f, c0.unit, c0.layer, c0.center, c0.radius, c0.bounds, rig = { _, _, _, _ -> pose })
            val b = bitmap { c -> ModRenderer(s, s).drawEffect(m.copy(params = m.params + ("smooth" to smooth)), ctx, c) }
            return IntArray(s * s).also { b.getPixels(it, 0, s, 0, 0, s, s) }
        }
        val was = MeshWeights.on
        try {
            for ((deg, dx, smooth) in listOf(Triple(10f, 0f, 0.5f), Triple(25f, 0f, 0.5f), Triple(25f, 6f, 0.5f), Triple(25f, 0f, 1f), Triple(10f, 0f, 0.5f))) {
                MeshWeights.on = false; val a = frame(deg, dx, smooth)
                MeshWeights.on = true; val b = frame(deg, dx, smooth)
                assertArrayEquals("$deg $dx $smooth", a, b)
                assertTrue(a.any { it != 0 })
            }
        } finally { MeshWeights.on = was }
    }
}
