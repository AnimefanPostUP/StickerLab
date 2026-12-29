package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.LivePose
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.BoneSystem
import com.subspace.stickerlab.data.StiffPart
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Bones without painted weights: they let go of what lies across a transparent gap, and lassoed parts are stiff. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class BoneGapsTest {
    private val s = 200
    /** Trousers: two legs with a gap, red and blue, joined by a white belt. */
    private val pic = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
        val c = Canvas(this); val p = Paint()
        p.color = Color.WHITE; c.drawRect(20f, 10f, 180f, 50f, p)
        p.color = Color.RED; c.drawRect(20f, 50f, 94f, 190f, p)
        p.color = Color.BLUE; c.drawRect(106f, 50f, 180f, 190f, p)
        // a faint shadow over the gap
        p.color = 0x18000000; c.drawRect(94f, 50f, 106f, 190f, p)
    }
    private val boneSystem = BoneSystem(
        joints = listOf(Joint("a", -0.08f, -0.1f), Joint("b", -0.08f, 0.25f), Joint("c", 0.08f, -0.1f), Joint("d", 0.08f, 0.25f)),
        bones = listOf(Bone("L", "a", "b"), Bone("R", "c", "d")),
    )
    private fun doc(gaps: Boolean, parts: List<StiffPart> = emptyList(), turn: Float = 30f) = AnimDoc(
        elements = listOf(Element(id = "e", kind = ElementKind.IMAGE, image = "i", boneSystem = boneSystem.copy(parts = parts), motion = MotionSettings(),
            mods = listOf(Effect.create(EffectType.BEND).let { it.copy(params = it.params + ("gaps" to if (gaps) 1f else 0f)) }))),
        livePose = LivePose("e", floatArrayOf(turn, 0f), floatArrayOf(0f, 0f)),
    )
    private val prep = ImagePrep.prepare(pic, 200, com.subspace.stickerlab.data.KeySettings())
    private fun draw(d: AnimDoc, name: String? = null) = FrameRenderer(s, allowGpu = false).render(ImageSource { prep }, d, 0).also { b ->
        System.getenv("SHEET_DIR")?.let { dir -> if (name != null) java.io.File(dir, "gaps-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
    /** How many blue pixels differ between two pictures. */
    private fun blueMoved(a: Bitmap, b: Bitmap): Int {
        var n = 0
        for (y in 0 until s) for (x in 0 until s) {
            fun blue(p: Int) = Color.blue(p) > 180 && Color.red(p) < 80 && Color.alpha(p) > 180
            if (blue(a.getPixel(x, y)) != blue(b.getPixel(x, y))) n++
        }
        return n
    }

    @Test fun turningOneLegLeavesTheOtherAlone() {
        val rest = draw(doc(true, turn = 0f), "rest")
        val loose = blueMoved(rest, draw(doc(false), "off")); val cut = blueMoved(rest, draw(doc(true), "on"))
        println("blue moved: $loose without, $cut with the cut")
        assertTrue("$loose", loose > 400)
        assertTrue("$cut of $loose", cut < loose / 5)
    }

    private fun shares(d: AnimDoc): BoneSkin.Shares? {
        val ev = SceneEval(d, 0f, s, ImageSource { prep })
        return BoneSkin.shares(ev.state("e")!!, s.toFloat())
    }

    @Test fun aStiffPartHangsOnOneBone() {
        assertNull("off and nothing marked: the plain blend", shares(doc(false)))
        // the lower half of the red leg
        val part = StiffPart("p", listOf(com.subspace.stickerlab.data.AreaLine(listOf(-0.5f, 0.05f, 0f, 0.05f, 0f, 0.5f, -0.5f, 0.5f))), blend = 0f)
        for (gaps in listOf(true, false)) {
            val sh = shares(doc(gaps, listOf(part)))!!
            val res = Weights.RES; val ch = sh.channels.size; val l = sh.channels.indexOf("L")
            fun at(x: Float, y: Float): Float {
                val cx = ((x - sh.box[0]) / (sh.box[2] - sh.box[0]) * res).toInt(); val cy = ((y - sh.box[1]) / (sh.box[3] - sh.box[1]) * res).toInt()
                return sh.f[(cy * res + cx) * ch + l]
            }
            for (x in listOf(-0.25f, -0.1f, -0.05f)) assertEquals("$gaps $x", 1f, at(x, 0.15f), 1e-3f)
            assertTrue(at(-0.2f, -0.2f) < 0.95f)
            // the same scene again: kept, not worked out again
            assertSame(sh, shares(doc(gaps, listOf(part))))
        }
        draw(doc(true, listOf(part)), "part")
    }

    @Test fun howLongItTakes() {
        shares(doc(true))
        var ms = 0L
        repeat(5) { i ->
            val d = doc(true).let { d -> d.copy(elements = d.elements.map { it.copy(boneSystem = it.boneSystem.copy(joints = it.boneSystem.joints.map { j -> if (j.id == "b") j.copy(x = -0.08f + 0.01f * (i + 1)) else j })) }) }
            val t = System.nanoTime(); shares(d); ms += (System.nanoTime() - t) / 1_000_000
        }
        println("a joint dragged: ${ms / 5} ms")
        assertTrue("$ms", ms / 5 < 400)
    }

    @Test fun areasMoveInTheirOwnWay() {
        fun part(x0: Float, y0: Float, x1: Float, y1: Float) = StiffPart("p", listOf(com.subspace.stickerlab.data.AreaLine(listOf(x0, y0, x1, y0, x1, y1, x0, y1))), blend = 0f)
        fun eval(p: StiffPart) = SceneEval(doc(true, listOf(p)).copy(livePose = null).let { d -> d.copy(elements = d.elements.map { it.copy(motion = MotionSettings().added("bounce").added("wiggle")) }) }, 0.3f, s, ImageSource { prep })
        fun moved(p: StiffPart, x: Float, y: Float) = eval(p).onBone("e", x * s, y * s)!!.let { kotlin.math.hypot(it.x - x * s, it.y - y * s) }
        // a patch on the red leg, beside its bone: it stays where the leg swings, the leg goes on as before
        val patch = part(-0.35f, 0.05f, -0.14f, 0.2f)
        val before = moved(patch, -0.22f, 0.12f); val leg = moved(patch, -0.08f, 0.2f)
        assertTrue("$before", before > 1f)
        assertEquals(0f, moved(patch.copy(floppy = 0f), -0.22f, 0.12f), 0.05f)
        assertEquals(leg, moved(patch.copy(floppy = 0f), -0.08f, 0.2f), 0.01f)
        assertTrue(moved(patch.copy(turn = 0.05f), -0.22f, 0.12f) < before)
        assertTrue(kotlin.math.abs(moved(patch.copy(stiff = 0.4f), -0.22f, 0.12f) - before) > 0.2f)
        assertEquals(1, BoneSkin.plan(eval(patch.copy(floppy = 0f)).state("e")!!, s.toFloat()).tree.size - 2)
        // an area around the whole leg: its bone takes the settings over, no bone more; the other leg swings on
        val whole = part(-0.5f, -0.12f, 0f, 0.5f)
        assertEquals(2, BoneSkin.plan(eval(whole.copy(floppy = 0f)).state("e")!!, s.toFloat()).tree.size)
        assertEquals(0f, moved(whole.copy(floppy = 0f), -0.08f, 0.2f), 0.05f)
        assertEquals(moved(whole, 0.08f, 0.2f), moved(whole.copy(floppy = 0f), 0.08f, 0.2f), 0.01f)
    }
}
