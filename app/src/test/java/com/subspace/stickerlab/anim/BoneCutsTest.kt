package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.CutLine
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.LivePose
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Cuts drawn into a picture without gaps: bones, brush and mesh stop there as at a transparent gap. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BoneCutsTest {
    private val s = 200
    /** A block, its left half red, its right half blue, under a white bar. */
    private val pic = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
        val c = Canvas(this); val p = Paint()
        p.color = Color.WHITE; c.drawRect(20f, 10f, 180f, 50f, p)
        p.color = Color.RED; c.drawRect(20f, 50f, 100f, 190f, p)
        p.color = Color.BLUE; c.drawRect(100f, 50f, 180f, 190f, p)
    }
    private val prep = ImagePrep.prepare(pic, 200, com.subspace.stickerlab.data.KeySettings())
    private val boneSystem = BoneSystem(
        joints = listOf(Joint("a", -0.08f, -0.1f), Joint("b", -0.08f, 0.25f), Joint("c", 0.08f, -0.1f), Joint("d", 0.08f, 0.25f)),
        bones = listOf(Bone("L", "a", "b"), Bone("R", "c", "d")),
    )
    /** Between the colors, from the bar to below the picture, a little wavy. */
    private val cut = CutLine("c", (0..20).flatMap { i -> listOf(0.0015f * kotlin.math.sin(i * 0.9f), -0.22f + 0.75f * i / 20) })
    private fun doc(cuts: List<CutLine>, turn: Float = 30f, gaps: Boolean = true, spin: Float = 0f) = AnimDoc(
        elements = listOf(Element(id = "e", kind = ElementKind.IMAGE, image = "i", boneSystem = boneSystem.copy(cuts = cuts), motion = MotionSettings(), transform = com.subspace.stickerlab.data.Transform(rotation = spin),
            mods = listOf(Effect.create(EffectType.BEND).let { it.copy(params = it.params + ("gaps" to if (gaps) 1f else 0f)) }))),
        livePose = LivePose("e", floatArrayOf(turn, 0f), floatArrayOf(0f, 0f)),
    )
    private fun draw(d: AnimDoc, name: String) = FrameRenderer(s, allowGpu = false).render(ImageSource { prep }, d, 0).also { b ->
        System.getenv("SHEET_DIR")?.let { dir -> java.io.File(dir, "cut-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
    private fun blue(p: Int) = Color.blue(p) > 180 && Color.red(p) < 80 && Color.alpha(p) > 180
    private fun blueMoved(a: Bitmap, b: Bitmap): Int = (0 until s * s).count { blue(a.getPixel(it % s, it / s)) != blue(b.getPixel(it % s, it / s)) }

    @Test fun oneSideMovesTheOtherStays() {
        for (gaps in listOf(true, false)) {
            val rest = draw(doc(emptyList(), 0f, gaps), "rest")
            val loose = blueMoved(rest, draw(doc(emptyList(), 30f, gaps), "none-$gaps")); val torn = draw(doc(listOf(cut), 30f, gaps), "on-$gaps")
            val moved = blueMoved(rest, torn)
            println("blue moved: $loose without, $moved with the cut")
            assertTrue("$loose", loose > 400)
            assertTrue("$moved of $loose", moved < loose / 4)
            // they came apart: see-through where the cut was
            assertTrue((0 until s).any { x -> (150 until 180).all { y -> Color.alpha(torn.getPixel(x, y)) == 0 } && (0 until x).any { Color.alpha(torn.getPixel(it, 150)) > 0 } && (x until s).any { Color.alpha(torn.getPixel(it, 150)) > 0 } })
        }
    }

    @Test fun atRestNothingShows() {
        val loop = CutLine("o", (0..24).flatMap { i -> val a = i % 24 / 24f * 6.2832f; listOf(0.05f + 0.13f * kotlin.math.cos(a), 0.05f + 0.13f * kotlin.math.sin(a)) })
        for (spin in listOf(0f, 23f)) {
            val a = draw(doc(emptyList(), 0f, spin = spin), "whole"); val b = draw(doc(listOf(cut, loop), 0f, spin = spin), "still")
            val off = (0 until s * s).maxOf { i -> val p = a.getPixel(i % s, i / s); val q = b.getPixel(i % s, i / s); (0..3).maxOf { k -> kotlin.math.abs((p ushr 8 * k and 255) - (q ushr 8 * k and 255)) } }
            assertTrue("spin $spin: $off", off <= 24)
        }
    }

    private val id = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
    /** Everything left of x = 50 to the first bone, the rest to the second. */
    private fun skin(cuts: List<CutLine>) = object : Skin {
        override val cuts = cuts
        override fun weights(x: Float, y: Float, out: FloatArray) { out.fill(0f); out[if (x < 50f) 0 else 1] = 1f }
    }
    private fun mesh(vararg cuts: CutLine) = TornMesh.of(cuts.toList(), 100f, 20, 0, 0, 100, 100, id, id, skin(cuts.toList()), 2)
    private fun line(vararg p: Float) = CutLine("l", p.toList())
    private fun area(m: TornMesh) = m.idx.toList().chunked(3).sumOf { (a, b, c) ->
        fun x(i: Short) = m.from[2 * i].toDouble()
        fun y(i: Short) = m.from[2 * i + 1].toDouble()
        kotlin.math.abs((x(b) - x(a)) * (y(c) - y(a)) - (y(b) - y(a)) * (x(c) - x(a))) / 2
    }
    /** How many parts the mesh falls into. */
    private fun parts(m: TornMesh): Int {
        val up = IntArray(m.from.size / 2) { it }
        fun top(i: Int): Int { var k = i; while (up[k] != k) k = up[k]; return k }
        m.idx.toList().chunked(3).forEach { (a, b, c) -> up[top(b.toInt())] = top(a.toInt()); up[top(c.toInt())] = top(a.toInt()) }
        return m.idx.map { top(it.toInt()) }.distinct().size
    }

    @Test fun theMeshCoversTheSameAndFallsApartRight() {
        assertNull("beside the mesh", mesh(line(1.2f, 0f, 1.3f, 1f)))
        val cases = listOf(
            2 to listOf(line(0.503f, -0.1f, 0.497f, 1.1f)), 2 to listOf(line(0.5f, -0.1f, 0.5f, 1.1f)), 2 to listOf(line(-0.1f, -0.1f, 1.1f, 1.1f)), 2 to listOf(line(-0.1f, 0.4f, 1.1f, 0.62f)),
            // one that ends inside; one drawn round; two crossing; one back and forth over the same edges
            1 to listOf(line(0.5f, -0.1f, 0.52f, 0.7f)), 2 to listOf(line(0.3f, 0.3f, 0.7f, 0.31f, 0.68f, 0.7f, 0.29f, 0.66f, 0.3f, 0.3f)),
            4 to listOf(line(0.51f, -0.1f, 0.48f, 1.1f), line(-0.1f, 0.47f, 1.1f, 0.52f)),
            2 to listOf(CutLine("w", (0..60).flatMap { i -> listOf(-0.1f + 1.2f * i / 60, 0.5f + 0.004f * kotlin.math.sin(i * 1.7f)) })),
        )
        cases.forEachIndexed { i, (n, cuts) ->
            val m = mesh(*cuts.toTypedArray())!!
            assertEquals("case $i", 10000.0, area(m), 0.5)
            assertEquals("case $i", n, parts(m))
        }
    }

    @Test fun manyRandomLinesKeepTheMeshWhole() {
        val r = java.util.Random(4)
        repeat(60) { k ->
            val cuts = (0..r.nextInt(3)).map { var x = r.nextFloat(); var y = r.nextFloat(); CutLine("$it", (0..30).flatMap { x += (r.nextFloat() - 0.45f) * 0.09f; y += (r.nextFloat() - 0.5f) * 0.09f; listOf(x, y) }) }
            mesh(*cuts.toTypedArray())?.let { assertEquals("$k", 10000.0, area(it), 0.5) }
        }
    }

    @Test fun theBrushAndTheWeightsStopThere() {
        val box = floatArrayOf(-0.3f, -0.3f, 0.3f, 0.3f)
        val map = Weights.fromAuto(boneSystem, -0.3f, -0.3f, 0.3f, 0.3f, 0.5f)
        val mask = Walls.into(null, listOf(CutLine("c", listOf(0f, -0.15f, 0.001f, 0.4f))), box)!!
        fun cell(x: Float, y: Float) = ((y + 0.3f) / 0.6f * map.res).toInt() * map.res + ((x + 0.3f) / 0.6f * map.res).toInt()
        val only = mask.held(map.res, mask.reach(map, -0.04f, 0.1f, 0.1f)!!)
        assertTrue(only[cell(-0.012f, 0.1f)]); assertFalse(only[cell(0.012f, 0.1f)])
        val f = Weights.decode(map).copyOf(); val ch = map.channels.size; val l = map.channels.indexOf("L")
        val before = f[cell(0.02f, 0.2f) * ch + l]
        WeightGaps.cut(map, f, map.channels, boneSystem, mask)
        assertTrue("$before", before > 0.1f); assertTrue(f[cell(0.02f, 0.2f) * ch + l] < 0.02f); assertTrue(f[cell(-0.02f, 0.2f) * ch + l] > 0.9f)
        // no cuts: nothing in the way
        assertNull(Walls.into(null, emptyList(), box))
    }

    @Test fun olderProjectsHaveNone() {
        val j = kotlinx.serialization.json.Json { encodeDefaults = false }
        assertFalse("cuts" in j.encodeToString(BoneSystem.serializer(), boneSystem))
        assertEquals(boneSystem.copy(cuts = listOf(cut)), j.decodeFromString(BoneSystem.serializer(), j.encodeToString(BoneSystem.serializer(), boneSystem.copy(cuts = listOf(cut)))))
        assertNotNull(cut.points)
    }

    @Test fun howLongItTakes() {
        val sk = skin(listOf(cut))
        repeat(5) { TornMesh.of(listOf(cut), 100f, 80, 0, 0, 100, 100, id, id, sk, 2) }
        val t = System.nanoTime(); repeat(10) { TornMesh.of(listOf(cut), 100f, 80, 0, 0, 100, 100, id, id, sk, 2) }
        println("a mesh torn: ${(System.nanoTime() - t) / 10_000_000.0} ms")
    }
}
