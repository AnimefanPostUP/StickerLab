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

/** The texture generators ([TextureNodes]): every output and type draws something, prints as a shader and closes the loop. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class TextureNodesTest {
    private val size = 72

    private fun fx(def: NodeDef, out: Sock, params: Map<String, Float> = emptyMap(), last: String = "color") = Effect("m", EffectType.NODE_FX, graph = NodeGraph(
        nodes = listOf(GNode("n", def.id), GNode("o", NodeLib.OUTPUT)), links = listOf(GLink("n", out.key, "o", last)),
    ), params = params.mapKeys { "n.${it.key}" })

    private fun render(m: Effect, t: Float, size: Int = this.size): IntArray {
        val src = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply { eraseColor(-1) }
        val s = size.toFloat()
        val ctx = EffectContext(size, size, t, s, BitmapLayer(src), PointF(s / 2, s / 2), s / 2, RectF(0f, 0f, s, s))
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        EffectRenderer(size, size).apply(listOf(m), ctx).draw(Canvas(out), 0f, 0f, null)
        return IntArray(size * size).also { out.getPixels(it, 0, size, 0, 0, size, size) }
    }

    /** Every type of [def], with everything that moves moving. */
    private fun settings(def: NodeDef): List<Map<String, Float>> {
        val moving = def.props.filter { it.key in setOf("loops", "steps", "twinkles") }.associate { it.key to 2f }
        val kinds = def.props.firstOrNull { it.options.size > 1 } ?: return listOf(moving)
        return kinds.options.indices.map { moving + (kinds.key to it.toFloat()) }
    }

    @Test fun twentyMoreThatDrawAndLoop() {
        assertEquals(20, TextureNodes.defs.size)
        val bad = ArrayList<String>()
        for (def in TextureNodes.defs) for (p in settings(def)) for (o in def.outs) {
            val m = fx(def, o, p); val name = "${def.id}.${o.key} $p"
            val plan = NodePlans.of(m.graph!!, m)
            if (plan.errors.isNotEmpty()) bad += "$name: ${plan.errors}"
            val src = NodeAgsl.build(plan, plan.code(plan.out)).src
            if ("NaN" in src || "Infinity" in src) bad += "$name: literal"
            if (src.length > 60_000) bad += "$name: ${src.length} characters"
            val a = render(m, 0f)
            if (a.toSet().size < 2) bad += "$name: one color"
            val b = render(m, 1f)
            val off = a.indices.count { i -> (0..2).any { k -> kotlin.math.abs((a[i] shr k * 8 and 255) - (b[i] shr k * 8 and 255)) > 12 } }
            if (off > a.size / 100) bad += "$name: loop open at $off"
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun everyInputChangesSomething() {
        val dead = ArrayList<String>()
        for (def in TextureNodes.defs) {
            val used = HashSet<String>(); val all = HashSet<String>()
            for (p in settings(def).map { it + mapOf("detail" to 2f, "steps" to 3f) } + def.props.filter { it.options.size > 1 }.flatMap { q -> q.options.indices.map { mapOf(q.key to it.toFloat(), "loops" to 1f, "steps" to 3f) } }) {
                val shown = def.visibleInputs { k -> (p[k] ?: def.prop(k)!!.def.toFloat()).toInt() }.filter { it.type == ST.FLOAT && it.key !in used }
                for (i in shown) {
                    all += i.key
                    if (def.outs.any { o -> !render(fx(def, o, p), 0.3f, 40).contentEquals(render(fx(def, o, p + (i.key to i.def[0] * 0.5f + 0.13f)), 0.3f, 40)) }) used += i.key
                }
            }
            (all - used).forEach { dead += "${def.id}.$it" }
        }
        assertTrue(dead.joinToString(), dead.isEmpty())
    }

    /** Contact sheets to look at, when SHEET_DIR is set: a row per node and type, a picture per output. */
    @Test fun sheets() {
        val dir = System.getenv("SHEET_DIR") ?: return
        val px = 110
        val rows = TextureNodes.defs.flatMap { d -> settings(d).map { d to it } }
        rows.chunked(14).forEachIndexed { n, part ->
            val b = Bitmap.createBitmap(150 + px * 7, px * part.size, Bitmap.Config.ARGB_8888)
            val c = Canvas(b); c.drawColor(0xFF303038.toInt())
            val pt = Paint().apply { color = -1; textSize = 13f }
            part.forEachIndexed { y, (d, p) ->
                val kind = d.props.firstOrNull { it.options.size > 1 }?.let { it.options[p.getValue(it.key).toInt()] }.orEmpty()
                c.drawText(d.label, 4f, y * px + 40f, pt); c.drawText(kind, 4f, y * px + 58f, pt)
                d.outs.forEachIndexed { x, o ->
                    c.drawBitmap(Bitmap.createBitmap(render(fx(d, o, p), 0.2f, px), px, px, Bitmap.Config.ARGB_8888), 150f + x * px, (y * px).toFloat(), null)
                    c.drawText(o.label, 153f + x * px, y * px + 12f, Paint().apply { color = 0xFFFF00AA.toInt(); textSize = 11f })
                }
            }
            File(dir, "textures$n.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
