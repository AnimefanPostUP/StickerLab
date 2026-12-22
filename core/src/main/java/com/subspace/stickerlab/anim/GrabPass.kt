package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF

/**
 * A picture stored by a Grab pass node, as it is in the frame being drawn: [layer] with [pad] pixels
 * of room around the frame; [bounds] = where its element is (frame pixels); [wrapX] = the element's
 * roll across the frame; [view] = how the camera sees it (null: as it is).
 */
class Grabbed(val layer: Layer, val pad: Float, val bounds: RectF, val wrapX: Float = 0f, val view: Matrix? = null) {
    /**
     * Drawn as the texture of a Node effect working in [ctx] on the box [box] (layer pixels): fitted
     * to that box, or where it is in the frame ([onScreen]: where the camera shows it).
     */
    fun draw(c: Canvas, ctx: ModContext, box: RectF, fit: Boolean, onScreen: Boolean) {
        val n = c.save()
        if (fit) {
            c.concat(Matrix().apply { setRectToRect(bounds, box, Matrix.ScaleToFit.FILL) })
            layer.draw(c, -pad, -pad, SMOOTH)
        } else {
            c.translate(ctx.frame.left, ctx.frame.top)
            inFrame(c, ctx.frame.width(), onScreen, SMOOTH)
        }
        c.restoreToCount(n)
    }

    /** Drawn where it is in a frame [width] wide ([onScreen]: where the camera shows it). */
    fun inFrame(c: Canvas, width: Float, onScreen: Boolean, paint: Paint) {
        val n = c.save()
        if (onScreen) view?.let { c.concat(it) }
        layer.draw(c, wrapX - pad, -pad, paint)
        if (wrapX != 0f) layer.draw(c, wrapX - kotlin.math.sign(wrapX) * width - pad, -pad, paint)
        c.restoreToCount(n)
    }

    private companion object {
        val SMOOTH = Paint(Paint.FILTER_BITMAP_FLAG)
    }
}

/**
 * Gives Grab texture nodes their pictures while a frame is drawn on this thread. An element drawn
 * before its picture is read hands a copy of it over ([Lookup.copied]): nothing is drawn twice. Else
 * (it comes later, is hidden, or its layer was kept from an earlier frame) the picture is drawn when
 * it is asked for: its element with the effects up to the Grab pass node.
 */
object GrabPass {
    /** [name] as the element with seed [seed] ([ModContext.seed]) reads it. */
    interface Lookup {
        fun grab(name: String, seed: Int): Grabbed?
        /** There is a grab pass [name] for it. */
        fun has(name: String, seed: Int): Boolean
        /** The effects running now work on what the camera shows, not on the scene. */
        val onScreen: Boolean
        /** The pictures are recorded for the GPU: a software canvas cannot draw them. */
        val gpu: Boolean
        /** A copy of what Grab pass [node] of effect [m], running in [ctx], stores is needed. */
        fun wants(ctx: ModContext, m: com.subspace.stickerlab.data.VisualMod, node: String): Boolean
        /** That copy: [layer], as big as [ctx]'s. */
        fun copied(ctx: ModContext, m: com.subspace.stickerlab.data.VisualMod, node: String, layer: Layer)
    }

    val current = ThreadLocal<Lookup?>()

    /** The grab passes being drawn now, to stop one that reads itself. */
    val busy: ThreadLocal<ArrayList<String>> = ThreadLocal.withInitial { ArrayList() }

    inline fun <T> around(l: Lookup, block: () -> T): T {
        val before = current.get()
        current.set(l)
        try { return block() } finally { current.set(before) }
    }

    /** Most grab passes read through one another. */
    const val MAX_DEPTH = 4
}

/**
 * The Grab pass effect ([com.subspace.stickerlab.data.Grabs.spec]). Set never changes the picture: it
 * hands over a copy of the layer when a reader wants it. Get is the Grab texture node; with nothing
 * stored under its name the element stays as it is.
 */
fun Effects.drawGrabPass(m: com.subspace.stickerlab.data.VisualMod, ctx: ModContext, c: Canvas): Effects.Out {
    val l = GrabPass.current.get() ?: return Effects.Out.NONE
    val n = com.subspace.stickerlab.data.Grabs.nodes(m)
    if (com.subspace.stickerlab.data.Grabs.gets(m)) return if (l.has(m.text, ctx.seed)) drawNodeFx(n, ctx, c) else Effects.Out.NONE
    val own = com.subspace.stickerlab.data.Grabs.OWN
    val layer = ctx.layer
    // (a layer that is only a shader so far is drawn for its readers instead)
    if (layer !is ShaderLayer && l.wants(ctx, n, own)) {
        // the CPU's layers are drawn over by the next effect
        val soft = layer is BitmapLayer && layer.bitmap.config != android.graphics.Bitmap.Config.HARDWARE
        l.copied(ctx, n, own, if (soft) BitmapLayer((layer as BitmapLayer).bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false)) else layer)
    }
    return Effects.Out.NONE
}
