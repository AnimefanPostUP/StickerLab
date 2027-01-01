package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF

/**
 * A picture stored by a Grab write node, as it is in the frame being drawn: [layer] with [pad] pixels
 * of room around the frame; [bounds] = where its element is (frame pixels), [rest] = where it is
 * without any motion; [wrapX] = the element's roll across the frame; [view] = how the camera sees it
 * (null: as it is); [deep] = the part of that which its motions in depth make; [alpha] = how much
 * its motions leave to see.
 */
class Grabbed(
    val layer: Layer, val pad: Float, val bounds: RectF, val rest: RectF = bounds, val wrapX: Float = 0f, val view: Matrix? = null,
    val deep: Matrix? = null, val alpha: Float = 1f,
) {
    fun with(l: Layer) = Grabbed(l, pad, bounds, rest, wrapX, view, deep, alpha)

    /**
     * Drawn as the texture of a Node effect working in [ctx] on the box [box] (layer pixels). [place]
     * ([com.subspace.stickerlab.data.Grabs.PLACES]) 0 = where it is in the frame ([onScreen]: where the camera shows it; else so
     * that it is seen there, [reader] being the way back from the camera's picture to the scene as the
     * reading element is in it), 1 = its place at rest fitted to that box, 2 = its place now.
     */
    fun draw(c: Canvas, ctx: EffectContext, box: RectF, place: Int, onScreen: Boolean, reader: Matrix?) {
        val n = c.save()
        val p = if (alpha >= 1f) SMOOTH else Paint(SMOOTH).also { it.alpha = (alpha * 255).toInt() }
        if (place > 0) {
            c.concat(Matrix().apply { setRectToRect(if (place == 2) bounds else rest, box, Matrix.ScaleToFit.FILL) })
            inScene(c, ctx.frame.width(), place == 1, p)
        } else {
            c.translate(ctx.frame.left, ctx.frame.top)
            if (onScreen) inFrame(c, ctx.frame.width(), true, p)
            else {
                // (at the same depth as the reader nothing is left of the two: drawn sharp)
                val m = Matrix(view ?: Matrix()).apply { if (reader != null) postConcat(reader) }
                if (!still(m)) c.concat(m)
                inFrame(c, ctx.frame.width(), false, p)
            }
        }
        c.restoreToCount(n)
    }

    /** Drawn in the scene (not through the camera) in a frame [width] wide, moved in depth too if [moved]. */
    fun inScene(c: Canvas, width: Float, moved: Boolean, paint: Paint) {
        val n = c.save()
        if (moved) deep?.let { c.concat(it) }
        inFrame(c, width, false, paint)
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

        fun still(m: Matrix): Boolean {
            val v = FloatArray(9).also { m.getValues(it) }
            val id = FloatArray(9).also { Matrix().getValues(it) }
            return (0 until 9).all { kotlin.math.abs(v[it] - id[it]) < if (it == 2 || it == 5) 0.01f else 1e-5f }
        }
    }
}

/**
 * Gives Grab read nodes their pictures while a frame is drawn on this thread. An element drawn
 * before its picture is read hands a copy of it over ([Lookup.copied]): nothing is drawn twice. Else
 * (it comes later, is hidden, or its layer was kept from an earlier frame) the picture is drawn when
 * it is asked for: its element with the effects up to the Grab write node.
 */
object GrabPass {
    /** [name] as the element with seed [seed] ([EffectContext.seed]) reads it. */
    interface Lookup {
        /** ([fit]: to be fitted to a box, not shown where it is in the frame.) */
        fun grab(name: String, seed: Int, fit: Boolean): Grabbed?
        /** From the camera's picture back to the scene as the camera sees that element; null = they are the same. */
        fun readerView(seed: Int): Matrix?
        /** There is a grab write [name] for it. */
        fun has(name: String, seed: Int): Boolean
        /** The effects running now work on what the camera shows, not on the scene. */
        val onScreen: Boolean
        /** The pictures are recorded for the GPU: a software canvas cannot draw them. */
        val gpu: Boolean
        /** A copy of what Grab write [node] of effect [m], running in [ctx], stores is needed. */
        fun wants(ctx: EffectContext, m: com.subspace.stickerlab.data.Effect, node: String): Boolean
        /** That copy: [layer], as big as [ctx]'s. */
        fun copied(ctx: EffectContext, m: com.subspace.stickerlab.data.Effect, node: String, layer: Layer)
    }

    val current = ThreadLocal<Lookup?>()

    /** The grab writes being drawn now, to stop one that reads itself. */
    val busy: ThreadLocal<ArrayList<String>> = ThreadLocal.withInitial { ArrayList() }

    inline fun <T> around(l: Lookup, block: () -> T): T {
        val before = current.get()
        current.set(l)
        try { return block() } finally { current.set(before) }
    }

    /** Most grab writes read through one another. */
    const val MAX_DEPTH = 4

    /** In [busy]: an earlier frame is being drawn for a grab write; [PAST_ALL]: one of all of them. */
    const val PAST = "past|"
    const val PAST_ALL = "past|all|"

    /** Most earlier frames put together for one picture: an element's; a whole scene's. A longer loop leaves some out. */
    const val MAX_PAST = 120
    const val MAX_PAST_SCENES = 24
}

/**
 * The Grab write effect ([com.subspace.stickerlab.data.Grabs.spec]). Set never changes the picture: it
 * hands over a copy of the layer when a reader wants it. Get is the Grab read node; with nothing
 * stored under its name the element stays as it is.
 */
fun Effects.drawGrabPass(m: com.subspace.stickerlab.data.Effect, ctx: EffectContext, c: Canvas): Effects.Out {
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

/** The Mask effect ([com.subspace.stickerlab.data.Masks]): its Node effect; the element stays as it is while there is nothing to cut it to. */
fun Effects.drawMask(m: com.subspace.stickerlab.data.Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val masks = com.subspace.stickerlab.data.Masks
    val there = if (m.i(masks.SOURCE) == masks.FROM_SHAPE || m.i(masks.SOURCE) == masks.FROM_TRAIL || m.i(masks.SOURCE) == masks.FROM_SELF) true
    else if (m.i(masks.SOURCE) == masks.FROM_EFFECT) m.graph != null
    else if (m.i(masks.SOURCE) == masks.FROM_BUFFER) m.text.isNotEmpty() && Buffers.reading.get() != null
    else masks.ref(m).let { it.isNotEmpty() && GrabPass.current.get()?.has(it, ctx.seed) == true }
    // (one there is nothing for cuts nothing: shown by itself it is all white)
    return if (there) drawNodeFx(masks.nodes(m), ctx, c) else masks.whole(m)?.let { drawNodeFx(masks.nodes(it), ctx, c) } ?: Effects.Out.NONE
}
