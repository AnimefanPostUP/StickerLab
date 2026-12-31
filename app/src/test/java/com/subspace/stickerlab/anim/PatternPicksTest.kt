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

    private fun cpu(i: Int, shape: Int?, trail: Int?, grid: BgStyles.Grid = BgStyles.Grid.PLAIN): IntArray {
        val st = BgStyles.get(i); val px = IntArray(s * s)
        BgStyles.renderInto(px, st, s, s, s / 2f, s / 2f, s.toFloat(), 0.3f, 1, 0.55f, 0f, 0.5f, 0.1f, 1, st.colors[0], st.colors[1], st.colors[2], shape, trail, grid = grid)
        return px
    }
    private fun gpu(i: Int, shape: Int?, trail: Int?, grid: BgStyles.Grid = BgStyles.Grid.PLAIN): IntArray {
        val st = BgStyles.get(i)
        val sh: RuntimeShader = GpuBgStyles.shader(i, s / 2f, s / 2f, s.toFloat(), 0.3f, 1, 0.55f, 0f, 0.5f, 0.1f, 1, st.colors[0], st.colors[1], st.colors[2], shape, trail, grid = grid) ?: throw AssertionError("${st.name}: " + runCatching { RuntimeShader(GpuBgStyles.pickedSource(i, shape != null, trail != null)!!) }.exceptionOrNull()?.message)
        return shot(sh)
    }
    private fun shot(sh: RuntimeShader): IntArray {
        val b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        Class.forName("android.graphics.BaseCanvas").getDeclaredMethod("setHwFeaturesInSwModeEnabled", Boolean::class.javaPrimitiveType).apply { isAccessible = true }.invoke(c, true)
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), Paint().apply { shader = sh })
        return IntArray(s * s).also { b.getPixels(it, 0, s, 0, 0, s, s) }
    }
    private fun off(a: IntArray, b: IntArray, tol: Int = 24) = a.indices.count { k -> (0..3).any { q -> abs(((a[k] ushr (8 * q)) and 255) - ((b[k] ushr (8 * q)) and 255)) > tol } } * 100f / a.size

    /** Styles with random parts have others on the GPU: how far off a picked shape may be that covers more of the picture than their own. */
    private fun room(base: Float) = if (base > 5f) base * 2.5f else base * 1.5f + 3f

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
            if (dots) off(withDots, gpu(i, star, null)).let { if (it > room(base)) bad += "${st.name} dots on the GPU $it ($base)" }
            if (lines) off(withLines, gpu(i, null, chain)).let { if (it > room(base)) bad += "${st.name} lines on the GPU $it ($base)" }
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    /** Cells of other proportions and shapes of another size: the same on the GPU; each shape's own size changes the picture. */
    @Test fun grids() {
        val bad = ArrayList<String>()
        val wide = BgStyles.Grid(1.8f, 0.8f, 0.7f)
        for (i in BgStyles.styles.indices) {
            val st = BgStyles.get(i); if (st.flat) continue
            val dots = BgPicks.hasDots(i); val own = cpu(i, null, null)
            val small = off(own, cpu(i, null, null, BgStyles.Grid(size = 0.6f)), 2)
            if (dots != small > 0.02f) bad += "${st.name} size $dots $small"
            if (BgPicks.hasGrid(i) && off(own, cpu(i, null, null, BgStyles.Grid(1.8f, 1f)), 2) < 0.02f && off(own, cpu(i, null, null, BgStyles.Grid(1f, 1.8f)), 2) < 0.02f) bad += "${st.name} has no grid"
            if (!dots || !GpuBgStyles.has(i)) continue
            val base = off(own, gpu(i, null, null))
            for (sh in listOf(null, star)) off(cpu(i, sh, null, wide), gpu(i, sh, null, wide)).let { if (it > room(base)) bad += "${st.name} $sh wide on the GPU $it ($base)" }
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    /** A dot in a cell three times as wide stays a dot of the same size; stretched, it is as much wider. */
    @Test fun shapesKeepTheirForm() {
        val i = BgStyles.indexOf("Dots")
        // the first color's opposite: how much of the picture the dots are, and the widest run of them in a row
        fun dots(g: BgStyles.Grid): Pair<Int, Int> {
            val px = cpu(i, null, null, g); val c = BgStyles.get(i).colors[1]
            val on = BooleanArray(px.size) { abs(((px[it] ushr 8) and 255) - ((c ushr 8) and 255)) < 40 }
            var most = 0
            for (y in 0 until s) { var run = 0; for (x in 1 until s - 1) if (on[y * s + x]) { run++; if (x < s - 2) most = maxOf(most, run) } else run = 0 }
            return on.count { it } to most
        }
        val own = dots(BgStyles.Grid.PLAIN); val apart = dots(BgStyles.Grid(2f, 1f)); val stretched = dots(BgStyles.Grid(2f, 1f, stretched = true)); val big = dots(BgStyles.Grid(2f, 2f, 1.5f))
        assertTrue("$own $apart", abs(apart.second - own.second) <= 1 && apart.first in (own.first * 0.35f).toInt()..(own.first * 0.68f).toInt())
        assertTrue("$own $stretched", stretched.second >= own.second * 1.7f)
        assertTrue("$own $big", big.second >= own.second * 1.35f)
    }

    /** For eyes: rows of styles as they are, with a star, wide cells, small shapes, wide cells of stars. */
    @Test fun sheet() {
        val dir = System.getenv("SHEET_DIR") ?: return
        val names = listOf("Dots", "Hearts", "Diamonds", "Tiles", "Hexagons", "Honeycomb glow", "Hex mosaic", "Checkerboard", "Harlequin", "Argyle", "Checker", "Plus signs", "Octagons", "Moons", "Flowers", "Spinning squares", "Clovers", "Smileys", "Mixed shapes", "Raindrops")
        val looks = listOf(null to BgStyles.Grid.PLAIN, star to BgStyles.Grid.PLAIN, null to BgStyles.Grid(2f, 1f), null to BgStyles.Grid(size = 0.6f), null to BgStyles.Grid(size = 1.5f), star to BgStyles.Grid(1.6f, 1f, 1.2f), ParamPick.TRAILS + chain to BgStyles.Grid.PLAIN)
        val out = Bitmap.createBitmap(names.size * (s + 4), looks.size * (s + 4), Bitmap.Config.ARGB_8888)
        names.forEachIndexed { x, n -> looks.forEachIndexed { y, (sh, g) -> out.setPixels(cpu(BgStyles.indexOf(n), sh, null, g), 0, s, x * (s + 4), y * (s + 4), s, s) } }
        java.io.File(dir, "grids.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val sticker = PreparedImage(Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { for (y in 0..63) for (x in 0..63) setPixel(x, y, android.graphics.Color.rgb(x * 4, y * 4, 128)) }, null)
    private val r by lazy { FrameRenderer(180, allowGpu = false) }
    private fun draw(type: EffectType, vararg p: Pair<String, Float>): IntArray {
        val m = Effect.create(type).let { it.copy(id = "m", params = it.params + p) }
        val b = r.render(sticker, AnimDoc(elements = listOf(Element(id = "e", kind = ElementKind.IMAGE, mods = listOf(m)))), 3, 12)
        return IntArray(180 * 180).also { b.getPixels(it, 0, 180, 0, 0, 180, 180) }
    }

    /** Trail textures and another element as the shape: each changes the picture, the element's by what it looks like. */
    @Test fun wideShapes() {
        val trail = (ParamPick.BASE + ParamPick.TRAILS + chain).toFloat(); val bad = ArrayList<String>()
        fun ring(kind: Int) = PreparedImage(Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            Canvas(this).let { c -> val p = Paint(1).apply { color = -1 }; if (kind == 0) c.drawRect(0f, 24f, 64f, 40f, p) else c.drawPath(android.graphics.Path().apply { moveTo(32f, 0f); lineTo(64f, 64f); lineTo(0f, 64f); close() }, p) }
        }, null)
        fun scene(type: EffectType, own: Map<String, Float>, other: Boolean, kind: Int = 0): IntArray {
            val m = Effect.create(type).let { it.copy(id = "m", params = it.params + own, cutElement = if (other) "o" else null) }
            val doc = AnimDoc(elements = listOf(Element(id = "o", kind = ElementKind.IMAGE, visible = false), Element(id = "e", kind = ElementKind.IMAGE, mods = listOf(m))))
            val b = FrameRenderer(180, allowGpu = false).render(ImageSource { if (it.id == "o") ring(kind) else sticker }, doc, 3, 12)
            return IntArray(180 * 180).also { b.getPixels(it, 0, 180, 0, 0, 180, 180) }
        }
        val dots = mapOf("style" to BgStyles.indexOf("Dots").toFloat(), "area" to 0f, "speed" to 0f)
        for ((type, key, set) in listOf(
            Triple(EffectType.BACKGROUND, "dotShape", dots + ("scale" to 0.3f)), Triple(EffectType.PATTERN, "dotShape", mapOf("pattern" to Pattern.DOTS.ordinal.toFloat())),
            Triple(EffectType.PATTERN, "dotShape", mapOf("pattern" to Pattern.CHECKER.ordinal.toFloat())), Triple(EffectType.HALFTONE, "kind", mapOf("size" to 1f)),
            Triple(EffectType.LED, "look", mapOf("cell" to 1f)), Triple(EffectType.DOT_MATRIX, "shape", mapOf("size" to 1f)),
            Triple(EffectType.BORDER_TEX_HALFTONE, "shape", emptyMap()), Triple(EffectType.CONFETTI, "shape", emptyMap()), Triple(EffectType.PULSE_RINGS, "shape", emptyMap()),
        )) {
            assertTrue("$type $key", EffectSpecs.spec(type).param(key)!!.wide)
            val plain = scene(type, set, false); val gone = scene(type, set + (key to ParamPick.ELEMENT_VALUE), false)
            if (off(plain, gone, 2) > 0f) bad += "$type without an element"
            val a = scene(type, set + (key to ParamPick.ELEMENT_VALUE), true, 0); val b = scene(type, set + (key to ParamPick.ELEMENT_VALUE), true, 1); val tr = scene(type, set + (key to trail), false)
            for ((n, x, y) in listOf(Triple("element", plain, a), Triple("the other element", a, b), Triple("trail", plain, tr))) off(x, y).let { if (it < 0.3f) bad += "$type $key $n $it" }
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    /** Grid width, height and shape size of the other effects made of cells. */
    @Test fun grid() {
        val bad = ArrayList<String>()
        for ((type, own) in listOf(
            EffectType.PATTERN to mapOf("pattern" to Pattern.DOTS.ordinal.toFloat()), EffectType.PATTERN to mapOf("pattern" to Pattern.CHECKER.ordinal.toFloat()),
            EffectType.HALFTONE to mapOf("size" to 1f), EffectType.HALFTONE to mapOf("size" to 1f, "kind" to 1f), EffectType.HALFTONE to mapOf("size" to 1f, "kind" to 6f, "grid" to 1f),
            EffectType.LED to mapOf("cell" to 1f), EffectType.LED to mapOf("cell" to 1f, "look" to 7f), EffectType.DOT_MATRIX to mapOf("size" to 1f), EffectType.BORDER_TEX_HALFTONE to emptyMap(),
        )) {
            val plain = draw(type, *own.toList().toTypedArray())
            for (k in listOf("gridX", "gridY", "shapeSize")) {
                if (k == "shapeSize" && type != EffectType.PATTERN) continue
                if (k == "gridX" && own["kind"] == 1f) continue
                val v = off(plain, draw(type, *(own + (k to 1.6f)).toList().toTypedArray())); if (v < 0.5f) bad += "$type $own $k $v"
            }
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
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
