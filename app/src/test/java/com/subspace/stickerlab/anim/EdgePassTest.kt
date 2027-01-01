package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import com.subspace.stickerlab.anim.GpuGen.common
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Effect
import com.subspace.stickerlab.data.EffectSpecs
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.data.Transform
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/** Tests for the distance-field edge effects in EdgePassFx.kt and EdgePassFx2.kt and their AGSL ports in GpuEdgePassPorts(2).kt. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class)
class EdgePassTest {
    private val types = listOf(
        EffectType.CHROME_RIM,
        EffectType.SCALLOP_OUTLINE,
        EffectType.BURN_RIM,
        EffectType.HOLO_RIM,
        EffectType.WAX_SEAL_RIM,
        EffectType.VELVET_RIM,
        EffectType.DOUBLE_NEON_RIM,
        EffectType.CRYSTAL_BEVEL_RIM,
        EffectType.WOOD_FRAME_RIM,
        EffectType.FROST_CREEP_RIM,
        EffectType.CARBON_EDGE_RIM,
        EffectType.CONFETTI_RIM,
        EffectType.RADAR_RING_RIM,
        EffectType.INWARD_RIPPLE,
        EffectType.INWARD_GLOW_SWEEP,
        EffectType.INWARD_SCAN_RING,
        EffectType.INWARD_FROST_BITE,
        EffectType.INWARD_SHADOW_CREEP,
        EffectType.INWARD_RAINBOW_BANDS,
        EffectType.INWARD_PLASMA_VEINS,
        EffectType.INWARD_HEAT_BURN,
        EffectType.INWARD_HALFTONE_FADE,
        EffectType.INWARD_GOLD_LEAF,
        EffectType.INWARD_NEON_ECHO,
        EffectType.INWARD_INK_BLEED,
        EffectType.INWARD_PIXEL_DISSOLVE,
        EffectType.INWARD_HOLO_FOIL,
        EffectType.INWARD_ZEBRA_PULSE,
        EffectType.INWARD_ACID_ETCH,
        EffectType.INWARD_VELVET_SHADE,
        EffectType.INWARD_SPARKLE_DUST,
        EffectType.INWARD_SONAR_IMPLODE,
        EffectType.INWARD_CHROME_BEVEL,
    )

    private val pic: Bitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).also { b ->
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF7E57C2.toInt() }
        val path = Path()
        for (k in 0 until 10) {
            val r = if (k % 2 == 0) 68f else 40f
            val a = -PI / 2 + PI * k / 5
            val x = 100f + r * cos(a).toFloat()
            val y = 100f + r * sin(a).toFloat()
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        c.drawPath(path, p)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        c.drawCircle(100f, 102f, 16f, p)
    }

    private fun soft(b: Bitmap) = Canvas(b).also {
        Class.forName("android.graphics.BaseCanvas")
            .getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType)
            .apply { isAccessible = true }
            .invoke(it, true)
    }

    private fun doc(m: Effect) = AnimDoc(
        version = Migration.VERSION,
        elements = listOf(Element(id = "a", kind = ElementKind.IMAGE, transform = Transform(scale = 1.15f), mods = listOf(m))),
    )

    private fun px(m: Effect, t: Float, s: Int = 120): IntArray {
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        FrameRenderer(s, allowGpu = false).render({ PreparedImage(pic, null) }, doc(m), t, out)
        return IntArray(s * s).also { out.getPixels(it, 0, s, 0, 0, s, s) }
    }

    private fun off(a: IntArray, b: IntArray): Float {
        var s = 0L
        for (i in a.indices) for (sh in intArrayOf(0, 8, 16, 24)) {
            s += abs(((a[i] ushr sh) and 255) - ((b[i] ushr sh) and 255))
        }
        return s / (a.size * 4f)
    }

    @Test fun everyOneShowsAndSettingsWork() {
        val bare = px(Effect.create(EffectType.CHROME_RIM).copy(on = false), 0.2f)
        val wrong = ArrayList<String>()
        for (t in types) {
            val base = Effect.create(t)
            if (off(px(base, 0.2f), bare) < 1f) wrong += "$t shows nothing"
            for (s in EffectSpecs.spec(t).params) {
                val v = listOf(s.min, s.max).maxByOrNull { abs(it - base.p(s.key)) }!!
                val changed = base.copy(params = base.params + (s.key to v))
                if (listOf(0.13f, 0.41f, 0.77f).all { off(px(base, it), px(changed, it)) < 0.03f }) {
                    wrong += "$t: ${s.label} (${s.key}) does nothing"
                }
            }
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun loopsCloseSeamlessly() {
        val wrong = ArrayList<String>()
        val eps = 1f / 512f
        for (t in types) {
            val sp = EffectSpecs.spec(t).param("speed") ?: continue
            val m = Effect.create(t).let { it.copy(params = it.params + ("speed" to if (sp.default == 0f) 2f else sp.default)) }
            val seam = off(px(m, 1f - eps), px(m, 0f))
            val steps = listOf(0.05f, 0.25f, 0.55f, 0.75f).maxOf { off(px(m, it), px(m, it + eps)) }
            if (seam > steps * 3f + 0.6f) wrong += "$t: seam=$seam > steps=$steps"
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test fun gpuShadersCompileAndMatchCpu() {
        val s = 200
        val wrong = ArrayList<String>()
        for (t in types) {
            val port = (GpuEdgePassPorts.DIST + GpuEdgePassPorts2.DIST + GpuEdgeInwardPorts.DIST).getValue(t)
            val src = GpuPasses.distSrc(port)
            val rs = runCatching { RuntimeShader(src) }.getOrElse {
                wrong += "$t shader failed to compile: ${it.message}"
                continue
            }
            val m = Effect.create(t)
            val ctx = EffectContext(s, s, 0.3f, s.toFloat(), BitmapLayer(pic), PointF(100f, 100f), 68f, RectF(32f, 32f, 168f, 168f))
            val g = Gx(EffectRenderer(s, s), m, ctx)
            val cpu = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888).also { b ->
                assertTrue(g.fx.draw(g.m, g.ctx, soft(b)) != Effects.Out.NONE)
            }
            val cap = port.cap(g)
            var packed = Bitmap.createBitmap(2 * s, s, Bitmap.Config.ARGB_8888).also { b ->
                val c = soft(b); c.drawBitmap(pic, 0f, 0f, null); c.drawBitmap(pic, s.toFloat(), 0f, null)
            }
            fun run(sh: RuntimeShader, input: Bitmap): Bitmap = Bitmap.createBitmap(input.width, s, Bitmap.Config.ARGB_8888).also { b ->
                sh.setInputShader("content", BitmapShader(input, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
                soft(b).drawPaint(Paint().apply { shader = sh })
            }
            packed = run(RuntimeShader(EdgeClamp.wide(GpuDistance.SEEDS)).apply {
                setFloatUniform("W", s.toFloat()); setFloatUniform("H", s.toFloat()); setFloatUniform("outside", 2f)
            }, packed)
            var st = Integer.highestOneBit(ceil(cap).toInt())
            val steps = ArrayList<Int>()
            while (st >= 1) { steps += st; st /= 2 }
            for (k in steps + 1) packed = run(RuntimeShader(EdgeClamp.wide(GpuDistance.STEP)).apply {
                setFloatUniform("W", s.toFloat()); setFloatUniform("H", s.toFloat()); setFloatUniform("stp", k.toFloat()); setFloatUniform("steps8", 1f)
            }, packed)
            rs.common(g, port.port)
            rs.setFloatUniform("wh", s.toFloat(), s.toFloat())
            rs.setFloatUniform("dfCap", cap)
            rs.setFloatUniform("dfIn", 0f)
            val gpu = Bitmap.createBitmap(run(rs, packed), 0, 0, s, s)
            val cpuPx = IntArray(s * s).also { cpu.getPixels(it, 0, s, 0, 0, s, s) }
            val gpuPx = IntArray(s * s).also { gpu.getPixels(it, 0, s, 0, 0, s, s) }
            val diff = off(cpuPx, gpuPx)
            // (the pictures as a whole: as bright in each channel, wherever the noise lies)
            val whole = intArrayOf(0, 8, 16, 24).maxOf { q -> abs(cpuPx.sumOf { (it ushr q) and 255 } - gpuPx.sumOf { (it ushr q) and 255 }) / cpuPx.size.toFloat() }
            // hash and noise differ between CPU and GPU: what is all patches of noise lies elsewhere, but is as much
            val patches = t == EffectType.BURN_RIM || t == EffectType.INWARD_GOLD_LEAF
            val tol = if (patches) 12f else 5f
            if (patches && whole > 1.5f) wrong += "$t CPU/GPU as a whole $whole > 1.5"
            if (diff > tol) wrong += "$t CPU/GPU mean diff $diff > $tol"
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }
}
