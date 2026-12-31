package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Effects that draw copies, each at a depth of its own ([CopyDepth]). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class CopyDepthTest {
    private val n = 160

    private fun el(type: EffectType, vararg p: Pair<String, Float>, edit: (Effect) -> Effect = { it }) = Element(
        id = "a", kind = ElementKind.SHAPE, transform = Transform(size = 0.3f),
        motion = MotionSettings(hover = Fx(true, 0.8f, 1, 0.5f)),
        mods = listOf(edit(Effect.create(type).let { it.copy(params = it.params + p) })),
    )

    private fun draw(e: Element, t: Float, gpu: Boolean = false, lens: Map<String, Float> = mapOf("fov" to 0.8f)): IntArray {
        val cam = Element(id = AnimDoc.CAMERA_ID, kind = ElementKind.CAMERA, lens = mapOf("spread" to 0f) + lens)
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        FrameRenderer(n, allowGpu = gpu).render({ null }, AnimDoc(version = 2, elements = listOf(e), camera = cam), t, out, cameraView = true)
        return IntArray(n * n).also { out.getPixels(it, 0, n, 0, 0, n, n) }
    }

    /** Average difference per color channel (0..255, premultiplied). */
    private fun off(a: IntArray, b: IntArray): Float {
        var s = 0L
        for (i in a.indices) {
            val x = a[i] ushr 24; val y = b[i] ushr 24
            s += abs(x - y)
            for (sh in intArrayOf(0, 8, 16)) s += abs(((a[i] shr sh) and 0xFF) * x / 255 - ((b[i] shr sh) and 0xFF) * y / 255)
        }
        return s / (4f * a.size)
    }

    /** Drawn one layer after the other with (as good as) no depth: the same picture as all at once. */
    private fun same(gpu: Boolean, types: Collection<EffectType>): List<String> = types.flatMap { type ->
        listOf(0.13f, 0.62f).mapNotNull { t ->
            // (a glow lies under its own copy then, not under all of them)
            val d = off(draw(el(type, "glow" to 0f), t, gpu), draw(el(type, "glow" to 0f, CopyDepth.KEY to 1e-5f), t, gpu))
            if (d > 0.6f) "$type at $t: $d" else null
        }
    }

    @Test fun `the layers together are the whole effect`() = assertEquals(emptyList<String>(), same(false, CopyDepth.types))

    @Test fun `also with the GPU's ways`() = assertEquals(
        emptyList<String>(),
        same(true, listOf(EffectType.TRAIL, EffectType.AFTERIMAGE, EffectType.FEEDBACK, EffectType.INFINITE_ZOOM, EffectType.STROBE_PHOTO, EffectType.REVERSE_ECHO, EffectType.ONION_SKIN, EffectType.ORBIT_COPIES)),
    )

    @Test fun `a depth changes every effect's picture, only through a camera with a field of view`() {
        val dull = CopyDepth.types.filter { type -> listOf(0.13f, 0.62f).all { off(draw(el(type), it), draw(el(type, CopyDepth.KEY to 0.4f), it)) < 0.05f } }
        assertEquals(emptyList<EffectType>(), dull)
        val flat = mapOf("fov" to 0f)
        assertEquals(0f, off(draw(el(EffectType.CARD_FAN), 0.1f, lens = flat), draw(el(EffectType.CARD_FAN, CopyDepth.KEY to 0.4f), 0.1f, lens = flat)), 0f)
    }

    @Test fun `no depth is no work, and the copies lie far to near`() {
        for (type in CopyDepth.types) assertNull("$type", NodeCopies.of(el(type), 0.3f, n.toFloat()))
        val c = NodeCopies.of(el(EffectType.CARD_FAN, "count" to 3f, CopyDepth.KEY to 0.2f), 0f, n.toFloat())!!
        assertEquals(listOf(3, 2, 1, 0), c.map { NodeCopies.pass(it.el.mods) })
        assertEquals(0.6f, c[0].shift, 1e-4f)
        // nearer than the element: over it
        assertEquals(listOf(0, 1, 2, 3), NodeCopies.of(el(EffectType.CARD_FAN, "count" to 3f, CopyDepth.KEY to -0.2f), 0f, n.toFloat())!!.map { NodeCopies.pass(it.el.mods) })
        // a ring goes around the element
        val ring = NodeCopies.of(el(EffectType.ORBIT_COPIES, "count" to 4f, CopyDepth.KEY to 1f), 0.1f, n.toFloat())!!
        assertTrue(ring.first().shift > 0.5f && ring.last().shift < -0.5f)
        assertNotNull(NodeCopies.of(el(EffectType.STICKER_BOMB, CopyDepth.RANDOM to 0.5f), 0f, n.toFloat()))
    }

    @Test fun `an effect's strength and blend stay with its copies`() {
        val faint: (Effect) -> Effect = { it.copy(opacity = 0.4f) }
        assertEquals(0f, off(draw(el(EffectType.CARD_FAN, edit = faint), 0.1f), draw(el(EffectType.CARD_FAN, CopyDepth.KEY to 1e-5f, edit = faint), 0.1f)), 2f)
        val add = NodeCopies.of(el(EffectType.CARD_FAN, CopyDepth.KEY to 0.2f) { it.copy(blend = ModBlend.ADD) }, 0f, n.toFloat())!!
        assertEquals(ElementBlend.ADD, add.first().blend)
        assertNull(add.last().blend)
    }

    private val hide = CopyDepth.HIDE to 1f

    /** [e] without its effects. */
    private fun bare(e: Element) = e.copy(mods = emptyList())

    @Test fun `hiding the original leaves only the copies`() {
        val times = listOf(0.13f, 0.62f); val wrong = ArrayList<String>()
        for (type in CopyDepth.hideable) {
            for (gpu in listOf(false, true)) {
                // the element's layer alone: with it there, without it gone
                val shown = times.map { draw(el(type, "glow" to 0f, NodeCopies.PASS to 0f), it, gpu) }
                val gone = times.map { draw(el(type, "glow" to 0f, NodeCopies.PASS to 0f, hide), it, gpu) }
                if (times.indices.all { off(shown[it], gone[it]) < 2f } && type in CopyDepth.types) wrong += "$type gpu $gpu: the original stays"
                val all = times.map { draw(el(type, "glow" to 0f), it, gpu) }; val only = times.map { draw(el(type, "glow" to 0f, hide), it, gpu) }
                if (times.indices.all { off(all[it], only[it]) < 0.3f }) wrong += "$type gpu $gpu: nothing changed"
                if (only.all { px -> px.none { it ushr 24 > 20 } }) wrong += "$type gpu $gpu: no copies left"
            }
            if (type in CopyDepth.types) for (t in times) {
                val d = off(draw(el(type, "glow" to 0f, hide), t), draw(el(type, "glow" to 0f, hide, CopyDepth.KEY to 1e-5f), t))
                if (d > 0.6f) wrong += "$type at $t: with a depth $d"
            }
        }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    @Test fun `what goes behind the element shows whole when that is hidden`() {
        // copies in the very place of the element: hidden behind it before
        val still = { type: EffectType -> el(type).copy(motion = MotionSettings()) }
        for (type in listOf(EffectType.TRAIL, EffectType.AFTERIMAGE)) {
            val e = still(type); val only = draw(e.copy(mods = e.mods.map { it.copy(params = it.params + hide) }), 0.3f)
            assertTrue("$type", off(only, draw(bare(e), 0.3f)) > 0.5f)
        }
    }
}
