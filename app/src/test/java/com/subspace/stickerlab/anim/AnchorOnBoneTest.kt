package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.Anchor
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bone
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Joint
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.MotionSettings
import com.subspace.stickerlab.data.Rig
import com.subspace.stickerlab.data.ShapeSpecs
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.VisualMod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Anchors that ride on the closest bone of their element's rig. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class AnchorOnBoneTest {
    private val size = 200
    private val blank = PreparedSticker(android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888), null)

    private fun doc(onBone: Boolean, bend: Boolean): AnimDoc {
        val rig = Rig(
            joints = listOf(Joint("j1", 0f, 0f), Joint("j2", 0f, -0.15f), Joint("j3", 0.15f, 0f)),
            bones = listOf(Bone("b1", "j1", "j2", stiffness = 0.2f, spring = 0.6f), Bone("b2", "j1", "j3", stiffness = 0.9f)),
        )
        val el = Element(
            id = "s", name = "Shape", kind = ElementKind.SHAPE, shape = mapOf("shape" to ShapeSpecs.STAR.toFloat()),
            transform = Transform(x = 0.5f, y = 0.5f, size = 0.4f), rig = rig,
            motion = MotionSettings().added("bounce"),
            mods = if (bend) listOf(VisualMod("b", ModType.BEND)) else emptyList(),
        )
        // at the tip of the floppy upright bone
        val a = Anchor("a", "Tip", elementId = "s", x = 0f, y = -0.15f, onBone = onBone)
        return AnimDoc(version = 2, elements = listOf(el), anchors = listOf(a))
    }

    private fun at(d: AnimDoc, t: Float) = SceneEval(d, t, size, { blank }).anchorWorld("a")!!

    @Test
    fun ridesOnTheBoneAsItSwings() {
        val rigid = doc(onBone = false, bend = true)
        val riding = doc(onBone = true, bend = true)
        var most = 0f
        for (k in 0 until 12) {
            val t = k / 12f
            val p = at(rigid, t); val q = at(riding, t)
            most = maxOf(most, abs(p.x - q.x) + abs(p.y - q.y))
        }
        assertTrue("the anchor swings with the bone ($most px)", most > 0.5f)
    }

    @Test
    fun withoutTheEffectItStaysRigid() {
        val rigid = doc(onBone = false, bend = false)
        val riding = doc(onBone = true, bend = false)
        for (t in listOf(0f, 0.3f, 0.7f)) {
            val p = at(rigid, t); val q = at(riding, t)
            assertEquals(p.x, q.x, 1e-4f); assertEquals(p.y, q.y, 1e-4f)
        }
    }

    @Test
    fun offBoneUndoesOnBone() {
        val ev = SceneEval(doc(onBone = true, bend = true), 0.3f, size, { blank })
        val target = android.graphics.PointF(3f, -28f)
        val rest = ev.offBone("s", target.x, target.y)
        val shown = ev.onBone("s", rest.x, rest.y)!!
        assertEquals(target.x, shown.x, 0.5f); assertEquals(target.y, shown.y, 0.5f)
    }

    @Test
    fun closestBoneIsPicked() {
        val tree = doc(true, true).elements[0].rig.tree()
        val up = tree.indexOfFirst { it.bone.id == "b1" }
        val side = tree.indexOfFirst { it.bone.id == "b2" }
        assertEquals(up, RigSolver.closest(tree, 1f, -20f, 200f))
        assertEquals(side, RigSolver.closest(tree, 20f, 1f, 200f))
    }
}
