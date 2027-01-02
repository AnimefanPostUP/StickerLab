package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The Node effect (docs/node-effects.md): every node compiles, runs on the CPU and prints as AGSL; the pipeline's cuts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class NodeFxTest {
    private val size = 128

    private fun sticker(): Bitmap {
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(255, 140, 40); c.drawOval(20f, 26f, 108f, 108f, p)
        p.color = Color.BLACK; c.drawCircle(50f, 60f, 6f, p); c.drawCircle(78f, 60f, 6f, p)
        p.color = Color.rgb(60, 120, 255); c.drawRect(44f, 84f, 84f, 92f, p)
        return b
    }

    private fun render(m: Effect, t: Float, src: Bitmap = sticker()): IntArray = render(listOf(m), t, src)

    private fun render(mods: List<Effect>, t: Float, src: Bitmap = sticker()): IntArray {
        val ctx = EffectContext(size, size, t, 88f, BitmapLayer(src.copy(Bitmap.Config.ARGB_8888, true)), PointF(64f, 67f), 44f, RectF(20f, 26f, 108f, 108f))
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        EffectRenderer(size, size).apply(mods, ctx).draw(Canvas(out), 0f, 0f, null)
        return IntArray(size * size).also { out.getPixels(it, 0, size, 0, 0, size, size) }
    }

    /** Element → [type] (every image / color input fed by the element) → Output. */
    private fun single(type: String): Effect {
        val def = NodeLib.def(type)!!
        val links = ArrayList<GLink>()
        for (s in def.ins) when (s.type) {
            ST.IMAGE -> links += GLink("e", "image", "x", s.key)
            ST.COLOR -> if (!s.hidden && s.implicit == Implicit.NONE) links += GLink("e", "color", "x", s.key)
            ST.ANY -> links += GLink("e", "color", "x", s.key)
            else -> {}
        }
        def.outs.firstOrNull()?.let { links += GLink("x", it.key, "o", "color") }
        val g = NodeGraph(listOf(GNode("e", "element"), GNode("x", type), GNode("o", NodeLib.OUTPUT)), links)
        return Effect.create(EffectType.NODE_FX).copy(graph = g, params = emptyMap(), colors = emptyMap())
    }

    @Test
    fun everyNodeRunsOnTheCpuAndPrintsAsAgsl() {
        val all = NodeLib.all
        assertEquals("node ids are unique", all.size, all.map { it.id }.toSet().size)
        val cols = 8
        val sheet = Bitmap.createBitmap(cols * size, ((all.size + cols - 1) / cols) * size, Bitmap.Config.ARGB_8888)
        val sc = Canvas(sheet)
        val failures = ArrayList<String>()
        for ((k, def) in all.withIndex()) {
            if (def.id == NodeLib.OUTPUT) continue
            val m = single(def.id)
            try {
                val plan = NodePlans.of(m.graph!!, m)
                val errs = plan.errors.filterKeys { def.id != NodeLib.PICTURE && def.id != com.subspace.stickerlab.data.Grabs.READ && def.id != NodeGraph.JUMP_OUT && def.id != DataNodes.PSYS && def.id != SourceNodes.SETTING && def.id != DataNodes.PART }
                if (errs.isNotEmpty()) failures += "${def.id}: $errs"
                // the shaders of every stage print and look whole
                val codes = plan.stages.filterIsInstance<NodeStage.Field>().map { plan.code(it.v) } + if (plan.outImg < 0) listOf(plan.code(plan.out)) else emptyList()
                for (code in codes) {
                    val src = NodeAgsl.build(plan, code).src
                    if (src.count { it == '{' } != src.count { it == '}' }) failures += "${def.id}: unbalanced shader"
                    for (im in code.images) if ("float4 smp$im(" !in src) failures += "${def.id}: sampler $im missing"
                    if ("NaN" in src || "Infinity" in src) failures += "${def.id}: bad literal"
                }
                val px = render(m, 0.3f)
                if (px.any { (it ushr 24) !in 0..255 }) failures += "${def.id}: alpha"
                val x = (k % cols) * size.toFloat(); val y = (k / cols) * size.toFloat()
                sc.drawRect(x, y, x + size, y + size, Paint().apply { color = Color.rgb(200, 200, 210) })
                sc.drawBitmap(Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888), x, y, null)
            } catch (e: Throwable) {
                failures += "${def.id}: $e"
            }
        }
        File("build/render-check").mkdirs()
        File("build/render-check/node-fx.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun everyMathOperationRuns() {
        for (op in NodeLib2.MATH.indices) {
            val m = single("math").let { it.copy(params = mapOf("x.op" to op.toFloat())) }
            val px = render(m, 0.2f)
            assertTrue("math $op", px.all { (it ushr 24) in 0..255 })
        }
        for (op in NodeLib2.VMATH.indices) render(single("vector_math").let { it.copy(params = mapOf("x.op" to op.toFloat())) }, 0.2f)
        for (b in NodeLib2.BLENDS.indices) render(single("mix_color").let { it.copy(params = mapOf("x.blend" to b.toFloat())) }, 0.2f)
    }

    @Test
    fun defaultEffectIsVisibleAndSeamless() {
        val m = Effect.create(EffectType.NODE_FX)
        val src = sticker()
        val plain = IntArray(size * size).also { src.getPixels(it, 0, size, 0, 0, size, size) }
        val a = render(m, 0f, src)
        val b = render(m, 1f, src)
        val mid = render(m, 0.5f, src)
        assertTrue("seamless", a.indices.all { kotlin.math.abs(((a[it] shr 8) and 0xFF) - ((b[it] shr 8) and 0xFF)) <= 1 })
        assertTrue("changes the picture", a.indices.count { a[it] != plain[it] } > 500)
        assertTrue("moves", a.indices.count { a[it] != mid[it] } > 200)
        // keeps the element's shape
        assertTrue("shape kept", a.indices.all { (a[it] ushr 24) == 0 || (plain[it] ushr 24) > 0 })
    }

    @Test
    fun valuesAreUniformsAndSettingsAreStructure() {
        val m = Effect.create(EffectType.NODE_FX)
        val p1 = NodePlans.of(m.graph!!, m)
        // a socket value: the same plan (no new shader)
        assertSame(p1, NodePlans.of(m.graph!!, m.copy(params = m.params + ("n4.fac" to 0.2f))))
        // moving a node: the same plan
        assertSame(p1, NodePlans.of(m.graph!!.copy(nodes = m.graph!!.nodes.map { it.copy(x = it.x + 50f) }), m))
        // a setting: a new plan
        assertNotSame(p1, NodePlans.of(m.graph!!, m.copy(params = m.params + ("n4.blend" to 2f))))
        // the whole default graph is one stage, every per-frame value hoisted out of the shader
        assertTrue(p1.stages.isEmpty() && p1.outImg < 0)
        val code = p1.code(p1.out)
        assertTrue(code.list.none { !p1.ir.vary[it] })
        val src = NodeAgsl.build(p1, code).src
        assertTrue("no time in the shader source", "U[" in src)
    }

    @Test
    fun barriersMakeStages() {
        // Element → Blur → Output: one blur, the result drawn as it is
        val g1 = NodeGraph(
            listOf(GNode("e", "element"), GNode("b", "blur"), GNode("o", NodeLib.OUTPUT)),
            listOf(GLink("e", "image", "b", "image"), GLink("b", "image", "o", "color")),
        )
        val m1 = Effect.create(EffectType.NODE_FX).copy(graph = g1)
        val p1 = NodePlans.of(g1, m1)
        assertEquals(1, p1.stages.size)
        assertTrue(p1.stages[0] is NodeStage.Blur && p1.outImg >= 0)
        render(m1, 0f)
        // Noise color → Blur (an implicit bake) → Sample image with a moved vector → Output
        val g2 = NodeGraph(
            listOf(GNode("n", "noise"), GNode("b", "blur"), GNode("m", "mapping"), GNode("s", "sample"), GNode("o", NodeLib.OUTPUT)),
            listOf(GLink("n", "color", "b", "image"), GLink("b", "image", "s", "image"), GLink("m", "vector", "s", "vector"), GLink("s", "color", "o", "color")),
        )
        val m2 = Effect.create(EffectType.NODE_FX).copy(graph = g2)
        val p2 = NodePlans.of(g2, m2)
        assertEquals(listOf("Field", "Blur"), p2.stages.map { it::class.simpleName })
        assertTrue(p2.outImg < 0)
        render(m2, 0.4f)
        // a per-pixel value into the blur's size: an error, the effect still draws
        val g3 = g1.copy(nodes = g1.nodes + GNode("t", "texcoord"), links = g1.links + GLink("t", "uv", "b", "size"))
        val p3 = NodePlans.of(g3, m1.copy(graph = g3))
        assertTrue(p3.errors.containsKey("b"))
    }

    @Test
    fun loopsAreLeftOut() {
        val g = NodeGraph(
            listOf(GNode("a", "math"), GNode("b", "math"), GNode("o", NodeLib.OUTPUT)),
            listOf(GLink("a", "value", "b", "a"), GLink("b", "value", "a", "a"), GLink("b", "value", "o", "color")),
        )
        // the data model refuses to make one
        assertSame(g, g.withLink(GLink("b", "value", "a", "b")))
        val m = Effect.create(EffectType.NODE_FX).copy(graph = g)
        render(m, 0f)
        assertEquals(1, NodeCompiler.loopLinks(g).size)
    }

    @Test
    fun gradientRunsAlongUv() {
        val g = NodeGraph(
            listOf(GNode("g", "gradient"), GNode("o", NodeLib.OUTPUT)),
            listOf(GLink("g", "fac", "o", "color")),
        )
        val m = Effect.create(EffectType.NODE_FX).copy(graph = g)
        val px = render(m, 0f)
        val y = 67
        val left = (px[y * size + 24] shr 8) and 0xFF
        val right = (px[y * size + 104] shr 8) and 0xFF
        assertTrue("dark at the left ($left), bright at the right ($right)", left < 30 && right > 220)
        // and the output covers the element's box, not only its shape
        assertTrue((px[30 * size + 22] ushr 24) == 255)
    }

    @Test
    fun rampStopsWorkInAnyOrder() {
        // Gradient → Color ramp → Output, the stops once in order and once reversed (as the gradient editor may keep them)
        fun ramp(params: Map<String, Float>, colors: Map<String, Int>): IntArray {
            val g = NodeGraph(
                listOf(GNode("g", "gradient"), GNode("r", NodeLib.COLOR_RAMP), GNode("o", NodeLib.OUTPUT)),
                listOf(GLink("g", "fac", "r", "fac"), GLink("r", "color", "o", "color")),
            )
            return render(Effect.create(EffectType.NODE_FX).copy(graph = g, params = params + ("r.n" to 3f), colors = colors), 0f)
        }
        val red = 0xFFFF0000.toInt(); val green = 0xFF00FF00.toInt(); val blue = 0xFF0000FF.toInt()
        // a see-through stop is see-through in the picture
        val half = ramp(mapOf("r.s0" to 0f, "r.s1" to 0.5f, "r.s2" to 1f), mapOf("r.c0" to 0x00FF0000, "r.c1" to 0x0000FF00, "r.c2" to blue)).map { it ushr 24 }
        assertTrue("${half.min()} ${half.max()}", half.min() == 0 && half.max() > 200)
        val a = ramp(mapOf("r.s0" to 0f, "r.s1" to 0.5f, "r.s2" to 1f), mapOf("r.c0" to red, "r.c1" to green, "r.c2" to blue))
        val b = ramp(mapOf("r.s0" to 1f, "r.s1" to 0.5f, "r.s2" to 0f), mapOf("r.c0" to blue, "r.c1" to green, "r.c2" to red))
        val y = 67
        for (x in listOf(24, 44, 64, 84, 104)) assertEquals("x=$x", a[y * size + x], b[y * size + x])
        assertTrue("red at the left", (a[y * size + 22] shr 16 and 0xFF) > 200)
    }

    @Test
    fun builtInNodePresetsCompileAndExposeRealValues() {
        for (p in com.subspace.stickerlab.data.NodeDefaults.presets) {
            val m = p.mod()
            val plan = NodePlans.of(m.graph!!, m)
            assertTrue("${p.name}: ${plan.errors}", plan.errors.isEmpty())
            val fields = com.subspace.stickerlab.ui.editor.exposedFields(m.graph!!)
            assertEquals(p.name, m.graph!!.exposed.size, fields.size)
            val px = render(m, 0.25f)
            assertTrue("${p.name} draws", px.count { (it ushr 24) > 0 } > 1000)
        }
    }

    /** The Preview node shows what is linked into it; a number previewed takes the element's alpha (its shape). */
    @Test
    fun previewNodeShowsItsInputWithTheElementsAlpha() {
        val g = NodeGraph(
            listOf(GNode("v", "value"), GNode("p", NodeLib.VIEWER), GNode("o", NodeLib.OUTPUT)),
            listOf(GLink("v", "value", "p", "in")),
            view = "p",
        )
        val m = Effect.create(EffectType.NODE_FX).copy(graph = g, params = mapOf("v.value" to 1f), colors = emptyMap())
        val plan = NodePlans.of(g, m)
        assertTrue(plan.errors.toString(), plan.errors.isEmpty())
        val px = render(m, 0f)
        // inside the sticker: white, opaque; outside it (still in its box): clear
        val inside = px[67 * size + 64]
        assertEquals(255, inside ushr 24)
        assertTrue("white inside", Color.red(inside) > 240 && Color.blue(inside) > 240)
        assertEquals("clear outside the shape", 0, px[28 * size + 22] ushr 24)
        // the preview off: the Output (the element as it is)
        val off = render(m.copy(graph = g.copy(view = null)), 0f)
        assertEquals(Color.rgb(255, 140, 40), off[100 * size + 64] or 0xFF000000.toInt())
    }

    /** A node's values are ordinary effect values: property paths know their default, range and name (input fields, links, the popup). */
    @Test
    fun nodeValuesWorkAsPropertyPaths() {
        val m = Effect.create(EffectType.NODE_FX).copy(id = "fx", params = emptyMap(), colors = emptyMap())
        val doc = com.subspace.stickerlab.data.AnimDoc(
            version = 2,
            elements = listOf(com.subspace.stickerlab.data.Element(id = "s", name = "Star", kind = com.subspace.stickerlab.data.ElementKind.SHAPE, mods = listOf(m))),
        )
        val Props = com.subspace.stickerlab.data.Props
        // the noise's Scale (n2): its socket default, not 0
        val scale = Props.modParam("s", "fx", "n2.scale")
        val def = NodeLib.def("noise")!!.input("scale")!!.def[0]
        assertEquals(def, Props.number(doc, scale)!!, 1e-6f)
        val spec = Props.spec(doc, scale)!!
        assertEquals(def, spec.default, 1e-6f)
        assertTrue(spec.max > spec.min)
        assertEquals("Star › Node effect › Noise texture: Scale", Props.label(doc, scale))
        // a setting: whole numbers in its range
        val detail = Props.spec(doc, Props.modParam("s", "fx", "n2.detail"))!!
        assertEquals(com.subspace.stickerlab.data.ParamKind.INT, detail.kind)
        // a color: its socket's own default
        val mixB = NodeLib.def("mix_color")!!.input("b")!!.defColor
        assertEquals(mixB, Props.color(doc, Props.modColor("s", "fx", "n4.b")))
    }

    /** Element → Effects node (with [mods]) → Output. */
    private fun stacked(vararg mods: Effect): Effect {
        val g = NodeGraph(
            listOf(GNode("e", "element"), GNode("x", NodeLib.EFFECTS, mods = mods.toList()), GNode("o", NodeLib.OUTPUT)),
            listOf(GLink("e", "image", "x", "image"), GLink("x", "image", "o", "color")),
        )
        return Effect.create(EffectType.NODE_FX).copy(graph = g, params = emptyMap(), colors = emptyMap())
    }

    private fun near(a: IntArray, b: IntArray, tol: Int): Int = a.indices.count { k ->
        val x = a[k]; val y = b[k]
        (0 until 4).any { sh -> kotlin.math.abs(((x ushr (sh * 8)) and 0xFF) - ((y ushr (sh * 8)) and 0xFF)) > tol }
    }

    /** An Effects node runs its effects as an element's stack would; with none the image passes; its effects' values need no new plan. */
    @Test
    fun effectStackNodeRunsItsEffectsOnTheImage() {
        val swap = Effect.create(EffectType.CHANNEL_SWAP).copy(id = "in1")
        val direct = render(swap, 0.3f)
        val viaNode = render(stacked(swap), 0.3f)
        assertTrue("the effect changes the picture", near(direct, render(stacked(), 0.3f), 2) > 100)
        assertEquals("as the effect applied directly", 0, near(direct, viaNode, 2))
        // no effects: the element as it is
        assertEquals(0, near(render(stacked(), 0f), sticker().let { b -> IntArray(size * size).also { b.getPixels(it, 0, size, 0, 0, size, size) } }, 2))
        // an effect switched off does nothing
        assertEquals(0, near(render(stacked(swap.copy(on = false)), 0f), render(stacked(), 0f), 0))
        // the plan does not depend on the stack's effects (their values change per frame)
        val a = stacked(swap); val b = stacked(swap.copy(params = mapOf("mode" to 2f)))
        assertSame(NodePlans.of(a.graph!!, a), NodePlans.of(b.graph!!, b))
        // its reach counts for the room around the element
        val glow = Effect.create(EffectType.GLOW)
        assertEquals(EffectReach.of(glow, 128f), EffectReach.of(stacked(glow), 128f), 1e-4f)
        assertTrue(EffectReach.deep(listOf(stacked(glow))).any { it.type == EffectType.GLOW })
    }

    /** Every blend mode of an effect in an Effects node gives what it gives on the element itself (first, and after another effect). */
    @Test
    fun effectStackNodeKeepsBlendModes() {
        val bad = mutableListOf<String>()
        for (type in listOf(EffectType.CHANNEL_SWAP, EffectType.GLOW)) {
            val fx = Effect.create(type).copy(id = "in1")
            val first = Effect.create(EffectType.CHANNEL_SWAP).copy(id = "in0")
            val looks = HashSet<Int>()
            for (b in com.subspace.stickerlab.data.ModBlend.choices(type)) {
                val m = fx.copy(blend = b)
                val direct = render(m, 0.3f)
                looks += direct.contentHashCode()
                near(direct, render(stacked(m), 0.3f), 3).let { if (it > 0) bad += "$type $b: $it px" }
                val after = render(listOf(first, m), 0.3f)
                near(after, render(stacked(first, m), 0.3f), 3).let { if (it > 0) bad += "$type $b second: $it px" }
            }
            assertTrue("$type: the modes look different ($looks)", looks.size > 3)
        }
        assertEquals(bad.joinToString("\n"), 0, bad.size)
    }

    /** Node effects inside Effects nodes inside Node effects…: they run a few levels deep, then the image passes. */
    @Test
    fun nestedEffectStacksStopAtTheirDepth() {
        var m = stacked(Effect.create(EffectType.CHANNEL_SWAP))
        repeat(5) { m = stacked(m.copy(id = "lvl$it")) }
        val px = render(m, 0f)
        assertTrue("draws something", px.any { (it ushr 24) > 0 })
    }

    /** The stack is saved with the graph. */
    @Test
    fun effectStackIsSavedWithTheGraph() {
        val m = stacked(Effect.create(EffectType.GLOW).copy(id = "g1", params = mapOf("radius" to 0.3f)))
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val back = json.decodeFromString(NodeGraph.serializer(), json.encodeToString(NodeGraph.serializer(), m.graph!!))
        assertEquals(m.graph, back)
        assertEquals(0.3f, back.node("x")!!.mods.single().params["radius"]!!, 0f)
    }

    /** A stack's effects have the usual property paths (by their own id): read, set, colors, opacity. */
    @Test
    fun effectStackValuesHavePropertyPaths() {
        val m = stacked(Effect.create(EffectType.GLOW).copy(id = "g1", params = mapOf("radius" to 0.3f)))
        var doc = com.subspace.stickerlab.data.AnimDoc(elements = listOf(com.subspace.stickerlab.data.Element(id = "a", mods = listOf(m))))
        val path = com.subspace.stickerlab.data.Props.modParam("a", "g1", "radius")
        assertEquals(0.3f, com.subspace.stickerlab.data.Props.number(doc, path)!!, 0f)
        assertNotNull(com.subspace.stickerlab.data.Props.spec(doc, path))
        doc = com.subspace.stickerlab.data.Props.setNumber(doc, path, 0.7f)
        doc = com.subspace.stickerlab.data.Props.setNumber(doc, com.subspace.stickerlab.data.Props.modParam("a", "g1", "@opacity"), 0.5f)
        val inner = doc.element("a")!!.mods.single().graph!!.node("x")!!.mods.single()
        assertEquals(0.7f, inner.params["radius"]!!, 0f)
        assertEquals(0.5f, inner.opacity, 0f)
        // the Node effect itself is otherwise unchanged, and its own id still finds it
        assertEquals(m.id, doc.element("a")!!.mod(m.id)!!.id)
        assertEquals(inner, doc.element("a")!!.mod("g1"))
    }
}
