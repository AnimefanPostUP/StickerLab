package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import com.subspace.stickerlab.data.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.random.Random

/** No pixel of a picture is left out: neither by the net of the Grid physics and its areas, nor by the mesh the bones draw it with. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class GridCoverTest {
    private val s = 240
    /** A body with hair thin limbs that end in dots. */
    private val prep = ImagePrep.prepare(Bitmap.createBitmap(500, 500, Bitmap.Config.ARGB_8888).apply {
        val c = Canvas(this); val p = Paint(); p.color = Color.rgb(230, 120, 60)
        c.drawOval(170f, 150f, 330f, 380f, p); p.strokeWidth = 2f
        for (i in 0 until 9) { val a = i * 0.7f; val x = 250 + 235 * kotlin.math.cos(a); val y = 250 + 235 * kotlin.math.sin(a); c.drawLine(250f, 250f, x, y, p); c.drawCircle(x, y, 4f, p) }
    }, 500, KeySettings())
    private val source = ImageSource { prep }
    private val bones = BoneSystem(listOf(Joint("a", 0f, 0.3f), Joint("b", 0f, 0f), Joint("c", 0f, -0.3f)), listOf(Bone("1", "a", "b"), Bone("2", "b", "c")))

    private fun model(sys: BoneSystem, set: Map<String, Float>, turn: Float = 0f): Pair<GridModel, ElementState> {
        val m = Effect.create(EffectType.BEND).let { it.copy(params = it.params + set) }
        val d = AnimDoc(version = Migration.VERSION, elements = listOf(Element(id = "e", kind = ElementKind.IMAGE, image = "i", boneSystem = sys, mods = listOf(m), transform = Transform(size = 0.8f, rotation = turn))))
        val st = SceneEval(d, 0f, s, source).state("e")!!
        return GridPhysics.model(st, m, BoneSkin.plan(st, s.toFloat()), s.toFloat())!! to st
    }

    /** Every pixel of the picture that counts, in the net's units. */
    private fun pixels(st: ElementState): List<Pair<Float, Float>> {
        val v = BoneSkin.toPicture(st, s.toFloat())!!; val back = Matrix().also { assertTrue(Matrix().apply { setValues(v) }.invert(it)) }
        val b = st.picture!!.bitmap; val out = ArrayList<Pair<Float, Float>>(); val p = FloatArray(2)
        for (y in 0 until b.height) for (x in 0 until b.width) if (b.getPixel(x, y) ushr 24 > 100) { p[0] = x + 0.5f; p[1] = y + 0.5f; back.mapPoints(p); out += p[0] to p[1] }
        return out
    }

    @Test fun theNetReachesAroundEveryPixel() {
        for (res in 0..2) for (turn in listOf(0f, 31f)) {
            val (g, st) = model(bones, mapOf("physics" to 1f, "gridRes" to res.toFloat()), turn)
            val ties = HashSet<Pair<Int, Int>>(); g.shown { i, j, _ -> ties += i to j }
            var before = 0; var open = 0; val all = pixels(st)
            for ((x, y) in all) {
                val i = ((y - g.y0) / g.ch).toInt() * g.nx + ((x - g.x0) / g.cw).toInt()
                val four = listOf(i, i + 1, i + g.nx, i + g.nx + 1)
                if (four.any { !g.solid[it] }) before++
                if (!listOf(i to i + 1, i + g.nx to i + g.nx + 1, i to i + g.nx, i + 1 to i + g.nx + 1).all { it in ties }) open++
            }
            println("grid $res turned $turn: $before of ${all.size} pixels were in an open cell, now $open")
            assertTrue(all.size > 1000); assertEquals(0, open)
        }
    }

    @Test fun anAreaHoldsWhatLiesAlongItsEdge() {
        // smaller than a cell, between the points; without Grid physics only the area's net is there
        fun box(x: Float, y: Float, r: Float) = StiffPart("p", listOf(AreaLine(listOf(x - r, y - r, x + r, y - r, x + r, y + r, x - r, y + r), true)), skin = 0.8f)
        val (g0, _) = model(bones.copy(parts = listOf(box(0f, 0f, 0.1f))), emptyMap())
        val i = g0.ny / 2 * g0.nx + g0.nx / 2
        val x = g0.x0 + (i % g0.nx + 0.4f) * g0.cw; val y = g0.y0 + (i / g0.nx + 0.4f) * g0.ch
        val (g, _) = model(bones.copy(parts = listOf(box(x, y, g0.cw * 0.2f))), emptyMap())
        assertTrue(g.still); assertTrue(g.skin.any { it })
        // every pixel of a larger one is in a cell with a point of it
        val area = box(0.02f, 0.03f, 0.083f); val (m, st) = model(bones.copy(parts = listOf(area)), emptyMap())
        val within = BooleanArray(m.n) { p -> (0 until 16).any { m.tie(p, it) > 0f } && m.solid[p] }
        for ((px, py) in pixels(st)) if (area.holds(px, py)) {
            val near = Math.round((py - m.y0) / m.ch) * m.nx + Math.round((px - m.x0) / m.cw)
            assertTrue("$px $py", within[near])
        }
    }

    /** The bones' own mesh, also with cuts through it at random: at rest the picture is as it was. */
    @Test fun theMeshLeavesNothingOut() {
        val r = Random(5); val g = 80; val m = Effect.create(EffectType.BEND)
        for (n in 0 until 12) {
            // (in the box of the picture, of any shape)
            val cuts = List(1 + n % 3) { k -> CutLine("$k", List(12) { r.nextFloat() * 0.8f - 0.4f }) }
            val d = AnimDoc(version = Migration.VERSION, elements = listOf(Element(id = "e", kind = ElementKind.IMAGE, image = "i", boneSystem = bones.copy(cuts = cuts), mods = listOf(m), transform = Transform(size = 0.8f, rotation = n * 11f))))
            val st = SceneEval(d, 0f, s, source).state("e")!!
            val fig = st.picture!!.bitmap; val at = st.content!!
            val layer = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888).also { Canvas(it).drawBitmap(fig, at, Paint(Paint.FILTER_BITMAP_FLAG)) }
            val spots = object : Layer by BitmapLayer(layer) { override val plain = PlainPicture(fig, at) }
            val world = FloatArray(9).also { st.world.getValues(it) }; val inv = FloatArray(9).also { MatrixMath.inverse(st.world).getValues(it) }
            val torn = TornMesh.of(cuts, s.toFloat(), g, 0, 0, s, s, world, inv, BoneSkin.plan(st, s.toFloat()).skin!!, 2)!!
            val idx = MeshCells.shown(torn.from, torn.idx, spots)
            val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            Canvas(out).drawVertices(Canvas.VertexMode.TRIANGLES, torn.from.size, torn.from, 0, torn.from, 0, null, 0, idx, 0, idx.size,
                Paint(Paint.FILTER_BITMAP_FLAG).apply { shader = android.graphics.BitmapShader(layer, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP) })
            val lost = (0 until s * s).count { (layer.getPixel(it % s, it / s) ushr 24) - (out.getPixel(it % s, it / s) ushr 24) > 8 }
            assertEquals("cuts $n", 0, lost)
        }
    }
}
