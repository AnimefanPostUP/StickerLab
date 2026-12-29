package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import com.subspace.stickerlab.data.GLink
import com.subspace.stickerlab.data.GNode
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.NodeGraph
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The color and filter nodes of [EffectNodes] on a small picture, and the two newer vector operations. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class EffectNodesTest {
    private val size = 120

    private val picture by lazy {
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { b ->
            val c = Canvas(b)
            fun p(color: Long) = Paint().apply { this.color = color.toInt() }
            c.drawRect(15f, 15f, 105f, 105f, p(0xFF00FF00))
            c.drawCircle(50f, 55f, 26f, p(0xFFE04030))
            c.drawRect(62f, 62f, 95f, 95f, p(0xFF3060C0))
            c.drawCircle(80f, 35f, 9f, p(0xFFFFFFFF))
        }
    }

    private fun graph(type: String, out: String): NodeGraph {
        val d = NodeLib.def(type)!!
        val into = d.ins.filter { it.type == ST.IMAGE || (it.type == ST.COLOR && it.implicit == Implicit.ELEMENT_COLOR) }
        return NodeGraph(
            nodes = listOf(GNode("e", "element"), GNode("n", type), GNode("o", NodeLib.OUTPUT)),
            links = into.map { GLink("e", if (it.type == ST.IMAGE) "image" else "color", "n", it.key) } + GLink("n", out, "o", "color"),
        )
    }

    private fun render(g: NodeGraph, params: Map<String, Float> = emptyMap(), colors: Map<String, Int> = emptyMap()): IntArray {
        val m = Effect("m", EffectType.NODE_FX, graph = g, params = params.mapKeys { "n.${it.key}" }, colors = colors.mapKeys { "n.${it.key}" })
        val plan = NodePlans.of(g, m)
        assertEquals("$params", emptyMap<String, String>(), plan.errors)
        if (plan.outImg < 0) {
            val src = NodeAgsl.build(plan, plan.code(plan.out)).src
            assertTrue("shader", "NaN" !in src && "Infinity" !in src && src.length < 60_000)
        }
        val ctx = EffectContext(size, size, 0.2f, size.toFloat(), BitmapLayer(picture.copy(Bitmap.Config.ARGB_8888, true)), PointF(60f, 60f), 45f, RectF(15f, 15f, 105f, 105f))
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        EffectRenderer(size, size).apply(listOf(m), ctx).draw(Canvas(out), 0f, 0f, null)
        return IntArray(size * size).also { out.getPixels(it, 0, size, 0, 0, size, size) }
    }

    private fun differs(a: IntArray, b: IntArray) = a.indices.count { i -> (0..3).any { k -> kotlin.math.abs((a[i] shr k * 8 and 255) - (b[i] shr k * 8 and 255)) > 8 } }

    @Test fun everyNodeChangesThePictureAsAsked() {
        val plain = IntArray(size * size).also { picture.getPixels(it, 0, size, 0, 0, size, size) }
        val cases = listOf(
            "color_key" to emptyMap<String, Float>(), "rgb_curves" to mapOf("r_n" to 3f, "r_px2" to 1f, "r_py2" to 1f, "r_px1" to 0.5f, "r_py1" to 0.9f),
            "color_balance" to emptyMap(), "replace_color" to emptyMap(), "dither" to mapOf("levels" to 2f), "dither" to mapOf("type" to 3f),
            "glare" to emptyMap(), "glare" to mapOf("type" to 1f), "glare" to mapOf("type" to 2f),
            "motion_blur" to emptyMap(), "motion_blur" to mapOf("type" to 1f), "motion_blur" to mapOf("type" to 2f),
            "lens" to emptyMap(), "relief" to emptyMap(), "smooth_paint" to mapOf("radius" to 0.08f), "smooth_paint" to mapOf("type" to 0f, "radius" to 0.08f),
        )
        val bad = ArrayList<String>()
        val pictures = ArrayList<Pair<String, IntArray>>()
        for ((type, p) in cases) {
            val colors = when (type) {
                "color_balance" -> mapOf("shadows" to 0xFF4040C0.toInt(), "highs" to 0xFFC0A040.toInt())
                "replace_color" -> mapOf("from" to 0xFFE04030.toInt(), "to" to 0xFF9030D0.toInt())
                else -> emptyMap()
            }
            val d = NodeLib.def(type)!!
            val px = render(graph(type, d.outs.first().key), p, colors)
            pictures += "$type $p" to px
            if (differs(plain, px) < 100) bad += "$type $p: ${differs(plain, px)} pixels changed"
            for (o in d.outs.drop(1)) render(graph(type, o.key), p, colors)
        }
        System.getenv("SHEET_DIR")?.let { dir ->
            val all = listOf("picture" to plain) + pictures
            val sheet = Bitmap.createBitmap(6 * size, ((all.size + 5) / 6) * (size + 14), Bitmap.Config.ARGB_8888)
            val c = Canvas(sheet); c.drawColor(0xFF505058.toInt())
            all.forEachIndexed { i, (name, px) ->
                val x = (i % 6) * size.toFloat(); val y = (i / 6) * (size + 14f)
                c.drawBitmap(Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888), x, y + 14, null)
                c.drawText(name.take(22), x + 2, y + 11, Paint().apply { color = -1; textSize = 10f })
            }
            File(dir, "effects.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun aGreenScreenGoes() {
        val px = render(graph("color_key", "result"))
        assertEquals("the green is cut", 0, px[20 * size + 20] ushr 24)
        assertEquals("the red stays", 255, px[55 * size + 50] ushr 24)
    }

    @Test fun texturesHaveSmallPictures() {
        val textures = NodeLib.all.filter(NodeSwatches::has)
        assertTrue("${textures.size}", textures.size >= 25)
        for (d in textures) assertTrue(d.id, NodeSwatches.of(d) != null && NodeSwatches.cached(d) != null)
    }

    @Test fun refractAndFaceforward() {
        for (op in listOf("Refract", "Faceforward")) {
            val i = NodeLib2.VMATH.indexOf(op).toFloat()
            render(graph("vector_math", "vector"), mapOf("op" to i, "scale" to 0.8f, "b.x" to 0.2f, "b.y" to 1f, "c.x" to 1f, "a.x" to 0.5f, "a.y" to -0.5f))
        }
    }
}
