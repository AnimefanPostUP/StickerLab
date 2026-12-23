package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderNode

/**
 * A picture the effects work on: an element's layer, an effect's result, a blurred copy… Either
 * a software [Bitmap] ([BitmapLayer], CPU rendering) or a recorded [RenderNode] ([NodeLayer], GPU
 * rendering: drawn into the frame's display list, rendered on the GPU in one pass).
 */
interface Layer {
    /** Draws the layer with its top left at [x] / [y]. */
    fun draw(c: Canvas, x: Float, y: Float, paint: Paint?)

    /** Draws the layer moved by [m]. */
    fun draw(c: Canvas, m: Matrix, paint: Paint?)

    /** Draws the part [src] of the layer into [dst]. */
    fun draw(c: Canvas, src: Rect, dst: Rect, paint: Paint?)

    /** Draws the part [part] of the layer (null = nothing in it) moved by [m]. */
    fun drawPart(c: Canvas, part: Rect?, m: Matrix, paint: Paint?)
}

/** A layer added to a sum of light: turned by [deg] degrees around the center, [strength] times. */
class LightPart(val layer: Layer, val deg: Float, val strength: Float)

/** Something to draw into, then used as a [Layer] ([finish]: drawing is over). */
interface Surface {
    val canvas: Canvas
    fun finish(): Layer
}

/** A software layer: exactly the bitmap calls the CPU renderer always made. */
class BitmapLayer(val bitmap: Bitmap) : Layer {
    override fun draw(c: Canvas, x: Float, y: Float, paint: Paint?) = c.drawBitmap(bitmap, x, y, paint)

    override fun draw(c: Canvas, m: Matrix, paint: Paint?) = c.drawBitmap(bitmap, m, paint)

    override fun draw(c: Canvas, src: Rect, dst: Rect, paint: Paint?) = c.drawBitmap(bitmap, src, dst, paint)

    override fun drawPart(c: Canvas, part: Rect?, m: Matrix, paint: Paint?) {
        if (part == null) return
        c.save()
        c.concat(m)
        c.drawBitmap(bitmap, part, RectF(part), paint)
        c.restore()
    }
}

/** A software surface on [bitmap] (cleared by whoever hands it out). */
class BitmapSurface(val bitmap: Bitmap) : Surface {
    override val canvas = Canvas(bitmap)
    override fun finish(): Layer = BitmapLayer(bitmap)
}

/**
 * A GPU layer: a recorded [RenderNode] of [w] × [h] with its own compositing layer (rendered once
 * per frame, then drawn as a texture wherever it is used, so copies and blends do not redo the
 * work, and blend modes inside it stay inside it). A paint (alpha, color filter, blend mode) is
 * applied by drawing the node into a layer with that paint, like a bitmap drawn with it.
 */
class NodeLayer(val node: RenderNode, val w: Int, val h: Int) : Layer {
    private inline fun painted(c: Canvas, paint: Paint?, block: () -> Unit) {
        val plain = paint == null || (paint.alpha == 255 && paint.colorFilter == null && paint.shader == null &&
            (paint.blendMode == null || paint.blendMode == BlendMode.SRC_OVER))
        if (plain) { block(); return }
        val lp = Paint().apply {
            alpha = paint!!.alpha
            colorFilter = paint.colorFilter
            blendMode = paint.blendMode ?: BlendMode.SRC_OVER
        }
        val n = c.saveLayer(null, lp)
        block()
        c.restoreToCount(n)
    }

    override fun draw(c: Canvas, x: Float, y: Float, paint: Paint?) {
        val n = c.save()
        c.translate(x, y)
        painted(c, paint) { c.drawRenderNode(node) }
        c.restoreToCount(n)
    }

    override fun draw(c: Canvas, m: Matrix, paint: Paint?) {
        val n = c.save()
        c.concat(m)
        painted(c, paint) { c.drawRenderNode(node) }
        c.restoreToCount(n)
    }

    override fun draw(c: Canvas, src: Rect, dst: Rect, paint: Paint?) {
        val n = c.save()
        c.clipRect(dst)
        c.concat(Matrix().apply { setRectToRect(RectF(src), RectF(dst), Matrix.ScaleToFit.FILL) })
        c.clipRect(src)
        painted(c, paint) { c.drawRenderNode(node) }
        c.restoreToCount(n)
    }

    /** The GPU draws the texture whole (what is empty costs next to nothing there). */
    override fun drawPart(c: Canvas, part: Rect?, m: Matrix, paint: Paint?) {
        if (part == null) return
        draw(c, m, paint)
    }
}

/**
 * The [RenderNode]s of one GPU frame, reused from frame to frame (their GPU textures are freed
 * after every frame, see [GpuFx]). Handed out in order while a frame is recorded; [reset] after the
 * frame is drawn. Not shared between threads.
 */
class NodePool {
    private val nodes = ArrayList<RenderNode>()
    /** Nodes still recording (a frame that failed half way). */
    private val open = ArrayList<Boolean>()
    private var used = 0
    /** Kept layers ([LayerCache]) the frame being recorded draws: freed only after it is drawn. */
    val pins = ArrayList<LayerCache.Entry>()

    /** A new surface of [w] × [h] (a node of its own for this frame, recording). */
    fun surface(w: Int, h: Int): Surface {
        val i = used++
        if (i == nodes.size) { nodes += RenderNode("fx$i"); open += false }
        val node = nodes[i]
        node.setPosition(0, 0, w, h)
        node.setRenderEffect(null)
        node.setAlpha(1f)
        node.setClipToBounds(true)
        node.setUseCompositingLayer(true, null)
        val canvas = node.beginRecording(w, h)
        open[i] = true
        return object : Surface {
            override val canvas: Canvas = canvas
            private var done: Layer? = null
            override fun finish(): Layer = done ?: run {
                node.endRecording()
                open[i] = false
                NodeLayer(node, w, h).also { done = it }
            }
        }
    }

    /**
     * After a frame: nodes used by it drop their display lists (and with them the pictures they
     * reference); their textures go back to the GPU's cache. Big frames (exports) keep no memory.
     */
    fun reset() {
        for (i in 0 until used) {
            if (open[i]) { runCatching { nodes[i].endRecording() }; open[i] = false }
            nodes[i].discardDisplayList()
        }
        used = 0
        if (pins.isNotEmpty()) LayerCache.release(pins)
        for ((bitmap, buffer, done) in held) { runCatching { bitmap.recycle() }; runCatching { done(buffer) } }
        held.clear()
        reads.clear()
        pictures.clear()
        searches.clear()
    }

    /** GPU pictures the frame being recorded draws ([GpuEffects.drawMesh]): freed after it is drawn ([reset]). */
    private val held = ArrayList<Triple<android.graphics.Bitmap, android.hardware.HardwareBuffer, (android.hardware.HardwareBuffer) -> Unit>>()

    /** [done]: what becomes of the buffer then (closed, or back to where it came from). */
    fun hold(bitmap: android.graphics.Bitmap, buffer: android.hardware.HardwareBuffer, done: (android.hardware.HardwareBuffer) -> Unit = { it.close() }) {
        held += Triple(bitmap, buffer, done)
    }

    /** The layers of the frame being recorded that were read back, with their pixels ([GpuEffects.readBitmap]). */
    val reads = java.util.IdentityHashMap<Layer, android.graphics.Bitmap>()

    /** The distance searches of the frame being recorded. */
    internal val searches = GpuDistance.Searches()

    /** The layers of the frame being recorded that were made pictures on the GPU ([GpuEffects.pictures]). */
    val pictures = java.util.IdentityHashMap<Layer, android.graphics.Bitmap>()
}
