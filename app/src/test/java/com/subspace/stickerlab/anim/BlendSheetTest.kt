package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.Effect
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The cells of a blend menu's picture share an effect's drawing only where it is the same one. */
@RunWith(RobolectricTestRunner::class)
class BlendSheetTest {
    private fun layer() = BitmapLayer(Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888))
    private val on = layer(); private val res = layer()

    private fun sheet(m: Effect) = BlendSheet("e", m.id, true).also { it.keep(on, m, 0.25f, res) }

    @Test fun modesShareTheDrawing() {
        val m = Effect.create(EffectType.HALFTONE).copy(blend = ModBlend.ADD)
        val s = sheet(m)
        assertSame(res, s.result(on, m.copy(blend = ModBlend.MULTIPLY), 0.25f))
        // another moment (the camera's copies), another pass (copies at depths of their own), another layer
        assertNull(s.result(on, m, 0.5f))
        assertNull(s.result(on, m.copy(params = m.params + (NodeCopies.PASS to 1f)), 0.25f))
        assertNull(s.result(layer(), m, 0.25f))
    }

    @Test fun nodeEffectsDrawByTheirMode() {
        val m = Effect.create(EffectType.NODE_FX).copy(blend = ModBlend.ADD)
        val s = sheet(m)
        assertSame(res, s.result(on, m, 0.25f))
        assertNull(s.result(on, m.copy(blend = ModBlend.MULTIPLY), 0.25f))
    }
}
