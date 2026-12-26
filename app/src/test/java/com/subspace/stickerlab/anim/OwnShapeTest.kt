package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Particle shapes and trail textures in effects ([ShapePicks]). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OwnShapeTest {
    private val px = 180
    // (with a bright spot: some effects only draw on those)
    private val sticker = PreparedSticker(Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF3060C0.toInt()); for (x in 24..32) for (y in 24..32) setPixel(x, y, -1) }, null)
    private val r by lazy { FrameRenderer(px, allowGpu = false) }

    private fun draw(m: VisualMod, i: Int): IntArray {
        val el = if (m.type.isText) Element(id = "e", kind = ElementKind.TEXT, text = TextSettings(text = "AB"), mods = listOf(m)) else Element(id = "e", kind = ElementKind.STICKER, transform = Transform(size = 0.5f), mods = listOf(m))
        val b = r.render(sticker, AnimDoc(elements = listOf(el)), i, 12)
        return IntArray(px * px).also { b.getPixels(it, 0, px, 0, 0, px, px) }
    }

    private fun off(a: IntArray, b: IntArray) = a.indices.count { k -> (0..3).any { s -> kotlin.math.abs(((a[k] ushr (8 * s)) and 255) - ((b[k] ushr (8 * s)) and 255)) > 12 } }

    /** The shapes' outlines look like the shapes. */
    @Test fun outlines() {
        val bad = ArrayList<String>()
        val p = android.graphics.Paint(1).apply { color = -1 }
        for (id in ParticleSpecs.SHAPES.indices) {
            if (id == ParticleSpecs.SHAPE_STICKER) continue
            fun pic(d: (Canvas) -> Unit) = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888).also { val c = Canvas(it); c.translate(120f, 120f); d(c) }.let { b -> IntArray(57600).also { b.getPixels(it, 0, 240, 0, 0, 240, 240) } }
            val a = pic { ParticleDrawer(1f).body(it, id, 56f) }; val o = pic { it.drawPath(OwnShape.outline(id).let { q -> android.graphics.Path(q).apply { transform(android.graphics.Matrix().apply { setScale(56f, 56f) }) } }, p) }
            val inO = o.count { (it ushr 24) > 128 }; val top = a.maxOf { it ushr 24 }
            val both = a.indices.count { (a[it] ushr 24) > top * 0.35f && (o[it] ushr 24) > 128 }; val inA = a.count { (it ushr 24) > top * 0.35f }
            if (inO == 0 || both < 0.85f * maxOf(inA, inO)) bad += "${ParticleSpecs.SHAPES[id]} $both of $inA / $inO"
        }
        assertTrue("$bad", bad.size <= 3)
    }

    private fun check(types: List<ModType>, key: (ModType) -> String, two: Pair<Int, Int>) {
        val bad = ArrayList<String>()
        for (t in types) {
            val m = VisualMod.create(t); val k = key(t); val own = m.spec.param(k)!!
            assertTrue("$t", own.pick != null)
            assertEquals(117f, own.clamp(117f))
            val i = intArrayOf(2, 5, 9)
            val with = { v: Float -> i.map { draw(m.copy(id = "m", m.params, v, k), it) } }
            val a = with(own.default); val b = with((ParamPick.BASE + two.first).toFloat()); val c = with((ParamPick.BASE + two.second).toFloat())
            val ab = i.indices.maxOf { off(a[it], b[it]) }; val bc = i.indices.maxOf { off(b[it], c[it]) }
            if (ab < 4 || bc < 4) bad += "$t $ab $bc"
        }
        assertTrue("no difference: $bad", bad.isEmpty())
    }
    private fun VisualMod.copy(id: String, ps: Map<String, Float>, v: Float, k: String) = copy(id = id, params = ps + (k to v))

    private val shapes get() = ModType.entries.filter { ShapePicks.of(it) != null }
    // a square and a ring: neither is like a heart or a star
    private fun part(n: Int) = check(shapes.filterIndexed { i, _ -> i % 2 == n }, { ShapePicks.of(it)!!.key }, 1 to 7)
    @Test fun shapesA() = part(0)
    @Test fun shapesB() = part(1)
    @Test fun trails() = check(ShapePicks.TRAILS.toList(), { ShapePicks.TRAIL_KEY }, 0 to TrailTextures.defs.size - 1)
}
