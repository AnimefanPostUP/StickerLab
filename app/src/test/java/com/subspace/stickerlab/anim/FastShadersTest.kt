package com.subspace.stickerlab.anim

import android.graphics.*
import com.subspace.stickerlab.anim.GpuGen.common
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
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

    private fun check(what: String, old: Bitmap, new: Bitmap, tol: Int, most: Float, changes: Float = 3f) {
        val d = differ(old, new, tol)
        println("$what: $d % differ by more than $tol (the picture itself: ${differ(old, picture, tol)} %)")
        assertTrue("$what changes nothing", differ(old, picture, tol) > changes)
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

    private fun context(m: Effect, t: Float) = EffectContext(s, s, t, s.toFloat(), BitmapLayer(picture), PointF(100f, 92f), 65f, RectF(55f, 45f, 145f, 140f))

    @Test fun theReflectionIsTheSame() {
        for (tint in listOf(0, 0x603060FF)) {
            val m = Effect.create(EffectType.REFLECTION).let { it.copy(params = it.params + mapOf("ripple" to 0.6f, "fade" to 0.5f), colors = it.colors + ("tint" to tint)) }
            val ctx = context(m, 0.3f)
            val old = bitmap { c -> EffectRenderer(s, s).reflection(m, ctx, c) }
            val u = s.toFloat(); val gap = m.p("gap") * 0.1f * u
            val rs = RuntimeShader(MovedCopies.REFLECTION)
            MovedCopies.setReflection(rs, s, s, 140f + gap / 2, gap, (0.1f + m.p("fade")) * 95f, m.p("ripple") * 0.02f * u, TAU / (0.06f * u), TAU * m.i("speed") * ctx.t, m.p("amount"), m.c("tint"))
            check("reflection", old, through(rs, picture, "atlas"), 4, 0.5f)
        }
    }

    // ---- passes that were on the CPU ------------------------------------------------------------------

    private fun gx(type: EffectType, params: Map<String, Float>, t: Float): Gx {
        val m = Effect.create(type).let { it.copy(params = it.params + params) }
        return Gx(EffectRenderer(s, s), m, context(m, t))
    }

    private fun onCpu(g: Gx) = bitmap { c -> assertTrue(g.fx.draw(g.m, g.ctx, c) != Effects.Out.NONE) }

    /** [GpuDistance.pack] in software. */
    private fun pack(outside: Boolean, reach: Float, steps8: Boolean = false, outline: Boolean = false): Bitmap {
        var b = bitmap(2 * s) { c -> c.drawBitmap(picture, 0f, 0f, null); c.drawBitmap(picture, s.toFloat(), 0f, null) }
        b = through(RuntimeShader(EdgeClamp.wide(GpuDistance.SEEDS)).apply { setFloatUniform("W", s.toFloat()); setFloatUniform("H", s.toFloat()); setFloatUniform("outside", if (outline) 2f else if (outside) 1f else 0f) }, b, "content")
        var st = Integer.highestOneBit(kotlin.math.ceil(reach).toInt())
        val steps = ArrayList<Int>()
        while (st >= 1) { steps += st; st /= 2 }
        for (k in steps + 1) b = through(RuntimeShader(EdgeClamp.wide(GpuDistance.STEP)).apply { setFloatUniform("W", s.toFloat()); setFloatUniform("H", s.toFloat()); setFloatUniform("stp", k.toFloat()); setFloatUniform("steps8", if (steps8) 1f else 0f) }, b, "content")
        return b
    }

    private fun cut(b: Bitmap) = Bitmap.createBitmap(b, 0, 0, s, s)

    private fun onDistances(type: EffectType, g: Gx, d: GpuPassesDist.DistPort = GpuPassesEdges.DIST.getValue(type)): Bitmap {
        val cap = d.cap(g)
        val b = pack(d.outside, cap, steps8 = d.outline, outline = d.outline)
        val rs = RuntimeShader(GpuPasses.distSrc(d)).apply {
            common(g, d.port)
            setFloatUniform("wh", s.toFloat(), s.toFloat()); setFloatUniform("dfCap", cap); setFloatUniform("dfIn", if (d.outside) 0f else 1f)
        }
        return cut(through(rs, b, "content"))
    }

    @Test fun shadowTendrils() {
        for (t in listOf(0f, 0.37f)) {
            val g = gx(EffectType.SHADOW_TENDRILS, mapOf("size" to 0.6f, "count" to 14f, "speed" to 2f), t)
            check("tendrils $t", onCpu(g), onDistances(EffectType.SHADOW_TENDRILS, g), 8, 0.2f)
        }
    }

    /** Share of [a]'s pixels that are nowhere in [b] within [r] px (the CPU's distances are up to a pixel off further out; what it did before is up to 0.8 % off itself). */
    private fun misplaced(a: Bitmap, b: Bitmap, r: Int = 2): Float {
        fun px(m: Bitmap) = IntArray(s * s).also { m.getPixels(it, 0, s, 0, 0, s, s) }.map { v -> val o = v ushr 24; intArrayOf(o, ((v shr 16) and 255) * o / 255, ((v shr 8) and 255) * o / 255, (v and 255) * o / 255) }
        val p = px(a); val q = px(b); var n = 0
        for (y in 0 until s) for (x in 0 until s) {
            val v = p[y * s + x]
            if ((-r..r).none { dy -> (-r..r).any { dx -> val xx = x + dx; val yy = y + dy; xx in 0 until s && yy in 0 until s && q[yy * s + xx].let { w -> (0..3).all { abs(w[it] - v[it]) <= 40 } } } }) n++
        }
        return n * 100f / (s * s)
    }

    /** The settings the outlines got later: the shader draws what the CPU does. */
    @Test fun outlines() = bothPictures {
        val wrong = ArrayList<String>()
        fun one(type: EffectType, vararg p: Pair<String, Float>) {
            val g = gx(type, mapOf(*p), 0.3f); val d = GpuPassesDist.PORTS[type] ?: GpuPassesDist2a.PORTS[type] ?: GpuBatch4a.DIST.getValue(type)
            val old = onCpu(g); val new = onDistances(type, g, d); val off = maxOf(misplaced(old, new), misplaced(new, old))
            println("$type ${p.toList()}: $off % misplaced, ${differ(old, new, 24)} % differ, the picture itself ${differ(old, picture, 24)} %")
            if (off > 0.9f) wrong += "$type ${p.toList()}: $off"
            assertTrue("$type changes nothing", differ(old, picture, 24) > 1f)
        }
        one(EffectType.DOUBLE_OUTLINE); one(EffectType.DOUBLE_OUTLINE, "away" to 0.6f, "dashes" to 20f, "gap" to 0.5f)
        one(EffectType.MARCHING_ANTS, "away" to 0.5f, "way" to 1f, "width" to 1f)
        one(EffectType.ZIGZAG_OUTLINE, "mess" to 0.8f, "filled" to 0.8f, "size" to 1f)
        for (k in 0..3) one(EffectType.STITCH_OUTLINE, "kind" to k.toFloat(), "two" to 1f, "groove" to 0.8f, "thick" to 2f)
        one(EffectType.RAINBOW_OUTLINE); for (q in listOf("gap" to 0.5f, "blend" to 1f, "wavy" to 0.7f)) one(EffectType.RAINBOW_OUTLINE, "size" to 1f, "count" to 5f, q)
        one(EffectType.BULB_OUTLINE, "gap" to 0.4f, "dim" to 0.8f)
        one(EffectType.OUTLINE_RIPPLE); one(EffectType.OUTLINE_RIPPLE, "gap" to 0.3f, "wobble" to 1f, "thin" to 0.8f, "width" to 1f)
        one(EffectType.GRADIENT_OUTLINE, "dashes" to 14f, "cover" to 0.7f); one(EffectType.INNER_STROKE_PULSE, "fade" to 1f)
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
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
                val g = gx(EffectType.RELIGHT, mapOf("bevel" to bevel, "shine" to 0.8f), 0.4f)
                check("relight $bevel $sticker", onCpu(g), relit(g), 6, 0.5f)
            }
        }
    }

    // ---- chains of passes ([GpuChains]) and the materials' surface ----------------------------------------

    /** [GpuChains.Stage] in software. */
    private inner class Soft : GpuChains.Stage {
        override fun sheet(w: Int, h: Int, draw: (Canvas) -> Unit): Layer = BitmapLayer(bitmap(w, draw))
        override fun pass(l: Layer, w: Int, h: Int, name: String, src: String, set: RuntimeShader.() -> Unit): Layer =
            BitmapLayer(through(try { RuntimeShader(src) } catch (e: Exception) { throw AssertionError("$name: ${e.message}") }.apply(set), (l as BitmapLayer).bitmap, "content"))
        override fun distances(l: Layer, outside: Boolean, reach: Float, outline: Boolean): Layer {
            val was = picture
            picture = (l as BitmapLayer).bitmap
            try { return BitmapLayer(pack(outside, reach, steps8 = true, outline = outline)) } finally { picture = was }
        }
    }

    /** [type] by its chain against the CPU; [most] % may be off by more than 8 (null: its grain is another one, the average color is compared). */
    private fun chain(type: EffectType, params: Map<String, Float>, t: Float, most: Float?) {
        val g = gx(type, params, t)
        val old = onCpu(g); val new = cut((GpuChains.run(Soft(), type, g) as BitmapLayer).bitmap)
        if (most != null) return check("$type $params $t", old, new, 8, most, changes = 1.5f)
        val a = mean(old); val b = mean(new)
        println("$type: average ${a.joinToString { "%.1f".format(it) }} on the CPU, ${b.joinToString { "%.1f".format(it) }} on the GPU, ${differ(old, new, 8)} % differ")
        assertTrue("$type changes nothing", differ(new, picture, 8) > 1.5f)
        for (i in 0..3) assertEquals("$type channel $i", a[i], b[i], 6f)
    }

    /** Average alpha and premultiplied red, green, blue. */
    private fun mean(b: Bitmap): FloatArray {
        val sum = DoubleArray(4)
        for (y in 0 until s) for (x in 0 until s) { val p = b.getPixel(x, y); val a = p ushr 24; sum[0] += a.toDouble(); for (i in 1..3) sum[i] += ((p shr (24 - 8 * i)) and 255) * a / 255.0 }
        return FloatArray(4) { (sum[it] / (s * s)).toFloat() }
    }

    private fun bothPictures(block: () -> Unit) { block(); picture = limbs(); block() }

    @Test fun chainInflate() = bothPictures { for (round in listOf(0f, 0.5f, 1f)) chain(EffectType.INFLATE, mapOf("round" to round), 0.35f, 2f) }
    @Test fun chainOscilloscope() = bothPictures { for (screen in 0..1) chain(EffectType.OSCILLOSCOPE, mapOf("screen" to screen.toFloat()), 0.3f, 2f) }
    @Test fun chainAnamorphic() = bothPictures { for (len in listOf(0.1f, 0.5f, 1f)) chain(EffectType.ANAMORPHIC, mapOf("length" to len, "threshold" to 0.5f), 0.3f, 1f) }
    @Test fun chainMorph() = bothPictures { for (k in 0..4) chain(EffectType.MORPH_SHAPE, mapOf("shape" to k.toFloat(), "fill" to (k % 2).toFloat()), 0.2f, 2f) }
    @Test fun chainGooey() = bothPictures { for (n in listOf(5f, 16f)) chain(EffectType.GOOEY, mapOf("count" to n, "reach" to 1f), 0.3f, 2f) }
    @Test fun chainEInk() = bothPictures { for (t in listOf(0.01f, 0.03f, 0.3f)) chain(EffectType.E_INK, mapOf("speed" to 2f), t, 2f) }
    @Test fun chainInterlace() = bothPictures { chain(EffectType.INTERLACE, mapOf("lines" to 0.5f), 0.3f, 2f) }
    @Test fun chainPaper() = bothPictures { chain(EffectType.PAPER_LAYERS, mapOf("layers" to 5f), 0.3f, 6f) }
    @Test fun chainFlow() = bothPictures { chain(EffectType.FLOW_LINES, emptyMap(), 0.3f, null) }
    @Test fun chainSnow() = bothPictures { chain(EffectType.SNOW_PILE, mapOf("lumps" to 0f, "speed" to 0f), 0.3f, 1f); chain(EffectType.SNOW_PILE, emptyMap(), 0.3f, null) }
    @Test fun chainFrayed() = bothPictures { for (v in 0..1) chain(EffectType.FRAYED_EDGES, mapOf("speed" to v.toFloat(), "length" to 1f), 0.3f, null) }
    @Test fun chainStencil() = bothPictures { chain(EffectType.STENCIL_SPRAY, mapOf("drips" to 1f), 0.3f, null) }
    @Test fun chainBokeh() = bothPictures { for (k in 0..3) chain(EffectType.SHAPED_BOKEH, mapOf("shape" to k.toFloat(), "threshold" to 0.5f, "speed" to 0f), 0.3f, 5f) }

    @Test fun chainPixelOutline() = bothPictures { for (d in 0..1) chain(EffectType.PIXEL_OUTLINE, mapOf("double" to d.toFloat(), "speed" to 2f, "loose" to 0.3f * d, "size" to 0.3f + 0.7f * d), 0.3f, 0.5f) }
    @Test fun chainCircles() = bothPictures { for (n in listOf(1f, 3f)) chain(EffectType.CIRCLE_PACK, mapOf("levels" to n), 0.3f, null) }
    @Test fun chainDownpour() = bothPictures { chain(EffectType.DOWNPOUR, mapOf("dense" to 1f), 0.05f, null) }
    @Test fun chainSketch() = bothPictures { chain(EffectType.SKETCH_LAYERS, mapOf("rough" to 0f, "speed" to 0f), 0.3f, 2f); chain(EffectType.SKETCH_LAYERS, emptyMap(), 0.4f, null) }

    @Test fun chainNeonSign() = bothPictures { for (w in listOf(0f, 0.3f, 1f)) chain(EffectType.NEON_TUBE, mapOf("width" to w), 0.3f, 0.5f) }

    @Test fun smolder() = bothPictures {
        val g = gx(EffectType.SMOLDER, emptyMap(), 0.3f)
        val a = mean(onCpu(g)); val b = mean(onDistances(EffectType.SMOLDER, g, GpuPassesEdges.OUTLINED.getValue(EffectType.SMOLDER)))
        println("SMOLDER ${a.toList()} ${b.toList()}")
        for (i in 0..3) assertEquals(a[i], b[i], 5f)
    }

    /** The materials on a surface blurred in passes of its own: nearer to the CPU than worked out at each pixel. */
    @Test fun materials() = bothPictures {
        for (type in listOf(EffectType.GOLD, EffectType.PLASTIC, EffectType.HARD_CANDY, EffectType.PUFFY, EffectType.INFLATE_BEVEL)) {
            val g = gx(type, emptyMap(), 0.3f)
            val ports = GpuPassesStyle.PORTS + GpuPassesExt3.PORTS + GpuBatch3.DIST; val d = ports.getValue(type); val cap = d.cap(g)
            var b = pack(false, cap, steps8 = true)
            for (src in listOf(GpuPassesEdges.RELIGHT_ACROSS, GpuPassesEdges.RELIGHT_DOWN)) {
                b = through(RuntimeShader(EdgeClamp.wide(src)).apply { GpuPassesEdges.setRelief(this, g, GpuPassesEdges.bevelOf(cap), cap, d.soft?.invoke(g) ?: 0.15f) }, b, "content")
            }
            val new = cut(through(RuntimeShader(GpuPassesEdges.onRelief(d)!!).apply { common(g, d.port); setFloatUniform("wh", s.toFloat(), s.toFloat()) }, b, "content"))
            val old = onCpu(g)
            println("$type at each pixel: ${differ(old, onDistances(type, g, d), 8)} % off by more than 8")
            check("$type", old, new, 8, 1f)
        }
    }

    @Test fun oilPaint() = bothPictures {
        for (kind in 0..1) for (radius in listOf(0f, 0.4f, 1f)) {
            val m = Effect.create(EffectType.OIL_PAINT).let { it.copy(params = it.params + mapOf("kind" to kind.toFloat(), "radius" to radius)) }
            val old = bitmap { c -> EffectRenderer(s, s).oilPaint(m, context(m, 0f), c) }
            val r = (1 + radius * 0.012f * s).roundToInt()
            val sh = GpuPixelOps.oilPaint(r, kind == 1, m.p("amount"), m.c("paper"), m.p("pool"), s, s)
            assertTrue("oil paint does not compile", sh != null)
            // (watercolor's grain is another one)
            check("oil paint $kind $radius", old, through(sh!!, picture, "content"), if (kind == 1) 24 else 8, 1.5f, changes = -1f)
        }
        val wide = GpuPixelOps.oilPaint(12, true, 1f, -1, 1f, s, s)
        assertTrue("the widest brush", wide != null)
    }

    /** The warps' later settings: the shader takes every pixel from where the CPU does. */
    @Test fun warpSettings() = bothPictures {
        fun one(type: EffectType, most: Float, vararg p: Pair<String, Number>) {
            val g = gx(type, p.associate { it.first to it.second.toFloat() }, 0.3f)
            val sh = when (type) {
                EffectType.FISHEYE -> GpuShaders.warp(Warp.BULGE, 100f, 92f, 60f, 2f, 0f, 0f, g.i("form"))
                EffectType.TWIRL -> GpuShaders.warp(Warp.TWIRL, 100f, 92f, 60f, 200f, 0f, 0f, g.i("form"))
                EffectType.RIPPLE -> GpuShaders.warp(Warp.RIPPLE, 100f, 92f, 60f, 6f, 20f, 0.2f, g.i("form"), g.p("even"))
                else -> checkNotNull(GpuPorts.warp(type, g)) { "$type has no shader" }
            }
            val own = type == EffectType.FISHEYE || type == EffectType.TWIRL || type == EffectType.RIPPLE
            val old = if (!own) onCpu(g) else bitmap { }.also { b ->
                val o = FloatArray(2); val k = if (type == EffectType.FISHEYE) Warp.BULGE else if (type == EffectType.TWIRL) Warp.TWIRL else Warp.RIPPLE
                for (y in 0 until s) for (x in 0 until s) {
                    val hit = Warp.source(k, x + 0.5f, y + 0.5f, 100f, 92f, 60f, if (k == 0) 2f else if (k == 1) 200f else 6f, 20f, 0.2f, o, g.i("form"), if (k == 2) g.p("even") else 0f)
                    b.setPixel(x, y, picture.getPixel((if (hit) o[0].toInt() else x).coerceIn(0, s - 1), (if (hit) o[1].toInt() else y).coerceIn(0, s - 1)))
                }
            }
            // (nothing beyond the picture, as on the CPU)
            val new = bitmap { c ->
                sh.setInputShader("content", BitmapShader(picture, Shader.TileMode.DECAL, Shader.TileMode.DECAL).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
                c.drawPaint(Paint().apply { shader = sh })
            }
            // (nearest and between pixels: only what is misplaced counts)
            val d = misplaced(old, new)
            println("$type ${p.toList()}: $d % misplaced, itself ${misplaced(old, picture)} %")
            assertTrue("$type ${p.toList()}: $d", d <= most)
        }
        for (k in 1..5) { one(EffectType.FISHEYE, 1f, "form" to k); one(EffectType.RIPPLE, 1f, "form" to k, "even" to 0.7) }
        for (k in 1..3) one(EffectType.TWIRL, 1f, "form" to k)
        for (k in 1..2) one(EffectType.CRACKED_GLASS, 3f, "pattern" to k, "edges" to 0)
        one(EffectType.JELLYFISH_PULSE, 1f, "tail" to 0.8, "lift" to 3); one(EffectType.PINCH_PULSE, 1f, "swirl" to 0.8, "speed" to 1); one(EffectType.PEBBLED_GLASS, 2f, "order" to 0.7)
        for (k in 0..5) one(EffectType.SQUARE_CIRCLE_WARP, 1f, "to" to k)
        one(EffectType.MARIONETTE_WARP, 1f, "reach" to 1.6, "aside" to 0.7); one(EffectType.TAFFY, 1f, "wave" to 0.8); one(EffectType.FUNHOUSE, 1f, "bumps" to 3)
        one(EffectType.SPHERE_SPIN, 1f, "wraps" to 2, "wobble" to 30); one(EffectType.CYLINDER_SPIN, 1f, "wraps" to 3, "bow" to 0.6)
        for (k in 0..2) one(EffectType.TWIST_3D, 1f, "way" to k, "turns" to 1.5)
        one(EffectType.PAPER_FOLD, 1f, "least" to 0.5, "shade" to 2); one(EffectType.LINE_BOIL, 1f, "rough" to 1, "amount" to 1); one(EffectType.BLACK_HOLE, 1f, "open" to 0.6, "core" to 1.5, "rim" to 0.7); one(EffectType.V_ROLL, 1f, "copies" to 3)
        for (k in 0..2) one(EffectType.DOLLY_ZOOM, 1f, "way" to k, "shape" to k)
        for (k in 0..3) one(EffectType.BEAT_ZOOM, 1f, "beat" to k, "way" to k % 2, "turns" to 1, "twist" to 20)
    }

    @Test fun everyShaderCompiles() {
        val bad = (TintedCopies.sources() + GpuPasses.sources() + GpuPixelOps.sources() + GpuWarps.sources() + GpuRecolors.sources() + GpuBgStyles.sources()).mapNotNull { (n, src) -> runCatching { RuntimeShader(src) }.exceptionOrNull()?.let { "$n: ${it.message}" } }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun tendrilsOfASticker() {
        picture = limbs()
        val g = gx(EffectType.SHADOW_TENDRILS, mapOf("size" to 0.8f, "count" to 30f), 0.3f)
        check("tendrils of a sticker", onCpu(g), onDistances(EffectType.SHADOW_TENDRILS, g), 8, 0.2f)
    }

    @Test fun neonEdges() {
        for (width in listOf(0f, 0.4f, 1f)) {
            val g = gx(EffectType.NEON_EDGES, mapOf("width" to width), 0.3f)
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
        val boneSystem = com.subspace.stickerlab.data.BoneSystem(
            joints = listOf(com.subspace.stickerlab.data.Joint("a", 0f, 0.15f), com.subspace.stickerlab.data.Joint("b", 0f, -0.05f), com.subspace.stickerlab.data.Joint("c", 0f, -0.25f)),
            bones = listOf(com.subspace.stickerlab.data.Bone("1", "a", "b"), com.subspace.stickerlab.data.Bone("2", "b", "c")),
        )
        val m = Effect.create(EffectType.BEND)
        fun frame(deg: Float, dx: Float, smooth: Float): IntArray {
            val tree = boneSystem.tree()
            val pose = BonePose(tree, Matrix().apply { setTranslate(100f + dx, 92f) }, Jiggle.pose(tree, floatArrayOf(deg, -deg), s.toFloat(), FloatArray(2)), s.toFloat())
            val c0 = context(m, 0f)
            val ctx = EffectContext(s, s, 0f, c0.unit, c0.layer, c0.center, c0.radius, c0.bounds, boneSystem = { _, _, _, _ -> pose })
            val b = bitmap { c -> EffectRenderer(s, s).drawEffect(m.copy(params = m.params + ("smooth" to smooth)), ctx, c) }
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

    private fun steps(vararg mods: Effect): List<GpuFuse.Step> {
        val (steps, end) = GpuEffects(s, s, NodePool()).steps(mods.toList(), 0, context(mods[0], 0.3f))
        assertEquals("all of them", mods.size, end)
        return steps
    }

    /** [steps] each drawn, cut and put on by itself, as [GpuEffects] does. */
    private fun oneByOne(steps: List<GpuFuse.Step>) = steps.fold(picture) { was, st ->
        val r = through(RuntimeShader(st.part.src).apply(st.part.set), was, "content")
        if (st.clip) Canvas(r).drawBitmap(was, 0f, 0f, Paint().apply { blendMode = BlendMode.DST_IN })
        val a = (st.opacity * 255).roundToInt()
        bitmap { c ->
            c.drawBitmap(was, 0f, 0f, null)
            val p = Paint().apply { alpha = a }
            if (st.blend == com.subspace.stickerlab.data.ModBlend.REPLACE) { c.drawColor(Color.argb(255 - a, 0, 0, 0), BlendMode.DST_IN); p.blendMode = BlendMode.PLUS } else p.blendMode = Effects.blendModeOf(st.blend)
            c.drawBitmap(r, 0f, 0f, p)
        }
    }

    @Test fun colorsInOneShader() = bothPictures {
        fun m(t: EffectType, vararg p: Pair<String, Float>) = Effect.create(t).let { it.copy(params = it.params + p) }
        val B = com.subspace.stickerlab.data.ModBlend.OVER
        for (run in listOf(
            listOf(m(EffectType.HUE_CYCLE), m(EffectType.ADJUST, "contrast" to 0.3f, "saturation" to -0.4f)),
            listOf(m(EffectType.GRADIENT_MAP).copy(opacity = 0.6f), m(EffectType.CURVES), m(EffectType.STROBE).copy(blend = B, opacity = 0.7f), m(EffectType.HUE_CYCLE).copy(clip = false)),
            listOf(m(EffectType.ADJUST, "hue" to 40f).copy(blend = com.subspace.stickerlab.data.ModBlend.SCREEN), m(EffectType.THRESHOLD, "soft" to 1f).copy(blend = com.subspace.stickerlab.data.ModBlend.MULTIPLY), m(EffectType.INVERT_FLASH)),
        )) {
            val st = steps(*run.toTypedArray())
            assertTrue(st.size >= 2)
            check("${run.map { it.type }}", oneByOne(st), through(GpuFuse.shader(st)!!, picture, "content"), 6, 0.1f)
        }
    }

    /** Every color effect goes into one shader with another, and looks as on its own. */
    @Test fun everyColorEffectFuses() {
        val hue = Effect.create(EffectType.ADJUST).let { it.copy(params = it.params + ("hue" to 50f)) }
        val alone = ArrayList<EffectType>(); val wrong = ArrayList<String>(); var n = 0
        for (t in EffectType.entries) {
            val m = Effect.create(t)
            if (!GpuFuse.may(m) || t == EffectType.ADJUST) continue
            val (st, _) = GpuEffects(s, s, NodePool()).steps(listOf(hue, m, hue), 0, context(m, 0.3f))
            if (st.size < 3) { alone += t; continue }
            val sh = GpuFuse.shader(st)
            if (sh == null) { wrong += "$t does not compile"; continue }
            n++
            val off = differ(oneByOne(st), through(sh, picture, "content"), 10)
            // (hard steps may fall one level elsewhere)
            if (off > 2f) wrong += "$t $off"
        }
        assertTrue("only $n, not $alone", n > 300)
        assertTrue("$wrong", wrong.isEmpty())
    }
}
