package com.subspace.stickerlab.art

import android.graphics.Bitmap
import com.subspace.stickerlab.anim.FrameRenderer
import com.subspace.stickerlab.anim.PreparedSticker
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.Transform
import com.subspace.stickerlab.data.VisualMod

/** Draws a part's effects. The Shape Builder only knows this; [ArtFx] is the app's. */
interface ArtFxRunner {
    /** [mods] look the same at every moment of the loop. */
    fun still(mods: List<VisualMod>): Boolean

    /**
     * [pic], which sits at [left] / [top] of a [w] × [h] picture, with [mods] on it at loop time
     * [t]: that whole picture. Null = could not be drawn.
     */
    fun apply(pic: Bitmap, left: Int, top: Int, w: Int, h: Int, mods: List<VisualMod>, t: Float, seed: String): Bitmap?
}

/**
 * The one place where the Shape Builder meets the app's effects: the part is put as the only
 * sticker into a little scene of its own, so every effect works on it as on a sticker. Drawn on the
 * CPU: it runs while the frame around it is being recorded for the GPU.
 */
object ArtFx : ArtFxRunner {
    /** Renderers not in use (each is used by one thread at a time), newest last. */
    private val idle = ArrayList<FrameRenderer>()
    private const val MAX_IDLE = 4

    override fun still(mods: List<VisualMod>) = FrameRenderer.still(Element(id = "part"), mods)

    override fun apply(pic: Bitmap, left: Int, top: Int, w: Int, h: Int, mods: List<VisualMod>, t: Float, seed: String): Bitmap? {
        val n = maxOf(w, h, 16)
        val el = Element(
            id = seed, mods = mods,
            transform = Transform(x = (left + pic.width / 2f) / n, y = (top + pic.height / 2f) / n, size = maxOf(pic.width, pic.height) / n.toFloat()),
        )
        val r = borrow(n)
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        // an effect that fails must not take the drawing with it
        val ok = runCatching { r.render(PreparedSticker(pic, null), AnimDoc(version = com.subspace.stickerlab.data.Migration.VERSION, elements = listOf(el)), t, out) }.isSuccess
        if (ok) giveBack(r) else return null
        return if (n == w && n == h) out else Bitmap.createBitmap(out, 0, 0, w, h)
    }

    private fun borrow(n: Int): FrameRenderer = synchronized(idle) {
        idle.indexOfLast { it.size == n }.takeIf { it >= 0 }?.let { idle.removeAt(it) }
    } ?: FrameRenderer(n, allowGpu = false)

    private fun giveBack(r: FrameRenderer) = synchronized(idle) {
        idle += r
        if (idle.size > MAX_IDLE) idle.removeAt(0)
    }
}
