package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.RenderNode
import kotlin.math.ceil

/**
 * A picture the effects work on: an element's layer, an effect's result, a blurred copy… Either
 * a software [Bitmap] ([BitmapLayer], CPU rendering) or a recorded [RenderNode] ([NodeLayer], GPU
 * rendering: drawn into the frame's display list, rendered on the GPU in one pass).
 */
interface Layer {
    /**
     * Outside this part (layer pixels; it may reach past the layer) there is nothing: every pixel is
     * clear. Null = not known, anything may be anywhere. Lets the GPU work on that part alone
     * ([GpuFast.areas]).
     */
    val area: Rect? get() = null

    /** The picture that is all there is in the layer; null = there is more, or it is not known. */
    val plain: PlainPicture? get() = null

    /** Draws the layer with its top left at [x] / [y]. */
    fun draw(c: Canvas, x: Float, y: Float, paint: Paint?)

    /** Draws the layer moved by [m]. */
    fun draw(c: Canvas, m: Matrix, paint: Paint?)

    /** Draws the part [src] of the layer into [dst]. */
    fun draw(c: Canvas, src: Rect, dst: Rect, paint: Paint?)

    /** Draws the part [part] of the layer (null = nothing in it) moved by [m]. */
    fun drawPart(c: Canvas, part: Rect?, m: Matrix, paint: Paint?)
}

/** The parts of layers with anything in them ([Layer.area]). */
object Areas {
    /** Room kept around a picture: its smooth edge, and the pixels a scaled down copy rounds to. */
    private const val MARGIN = 4

    /** The area of something drawn within [r]. */
    fun of(r: RectF) = Rect().also { r.roundOut(it); it.inset(-MARGIN, -MARGIN) }

    fun union(a: Rect?, b: Rect?): Rect? = if (a == null || b == null) null else Rect(a).also { it.union(b) }

    fun grown(a: Rect?, dx: Float, dy: Float = dx): Rect? = a?.let { Rect(it).apply { inset(-ceil(dx).toInt(), -ceil(dy).toInt()) } }

    /** How far a GPU blur of [radius] (as [android.graphics.RenderEffect] takes it) carries: Skia stops at 3 sigma; the rest is for large ones, blurred at a smaller size. */
    fun blurReach(radius: Float) = if (radius <= 0f) 0f else 4f * (0.57735f * radius + 0.5f) + 4f

    /** Clear pixels drawn with [p] change nothing, so what lies outside a layer's area may be left out. */
    fun keepsClear(p: Paint?): Boolean = p == null || (p.colorFilter == null && p.blendMode.let { it == null || it in HARMLESS })

    private val HARMLESS = setOf(
        BlendMode.SRC_OVER, BlendMode.DST_OVER, BlendMode.PLUS, BlendMode.MULTIPLY, BlendMode.SCREEN, BlendMode.OVERLAY,
        BlendMode.DARKEN, BlendMode.LIGHTEN, BlendMode.SOFT_LIGHT, BlendMode.DIFFERENCE, BlendMode.HUE, BlendMode.COLOR,
        BlendMode.LUMINOSITY, BlendMode.DST_OUT,
    )

    /** Clears [c] ([w] × [h]) outside [a]: four plain boxes. */
    fun clearAround(c: Canvas, a: Rect, w: Int, h: Int) {
        val l = a.left.coerceIn(0, w); val r = a.right.coerceIn(l, w)
        val t = a.top.coerceIn(0, h); val b = a.bottom.coerceIn(t, h)
        fun box(x0: Int, y0: Int, x1: Int, y1: Int) {
            if (x1 <= x0 || y1 <= y0) return
            val n = c.save(); c.clipRect(x0, y0, x1, y1); c.drawColor(0, BlendMode.CLEAR); c.restoreToCount(n)
        }
        box(0, 0, w, t); box(0, b, w, h); box(0, t, l, b); box(r, t, w, b)
    }

    /** The part of a [w] × [h] layer with area [a] worth keeping instead of all of it (at least a quarter smaller); null = keep it whole. */
    fun crop(a: Rect?, w: Int, h: Int): Rect? {
        val r = Rect(a ?: return null)
        // nothing in the layer at all: a pixel of it
        if (!r.intersect(0, 0, w, h)) r.set(0, 0, 1, 1)
        return r.takeIf { it.width().toLong() * it.height() * 4 < w.toLong() * h * 3 }
    }
}

/** A layer added to a sum of light: turned by [deg] degrees around the center, [strength] times. */
class LightPart(val layer: Layer, val deg: Float, val strength: Float)

/** Something to draw into, then used as a [Layer] ([finish]: drawing is over). */
interface Surface {
    val canvas: Canvas
    fun finish(): Layer
}

/** A software layer: exactly the bitmap calls the CPU renderer always made. */
class BitmapLayer(val bitmap: Bitmap, override val area: Rect? = null) : Layer {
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

/**
 * A [w] × [h] layer of which only the part [bitmap] is there, with its top left at [x] / [y]; the
 * rest is clear ([LayerCache.Entry.layer]).
 */
class PartLayer(val bitmap: Bitmap, private val x: Int, private val y: Int, private val w: Int, private val h: Int, override val area: Rect?) : Layer {
    override fun draw(c: Canvas, x: Float, y: Float, paint: Paint?) {
        if (Areas.keepsClear(paint)) { c.drawBitmap(bitmap, x + this.x, y + this.y, paint); return }
        val n = c.save(); c.translate(x, y); whole(c, paint); c.restoreToCount(n)
    }

    override fun draw(c: Canvas, m: Matrix, paint: Paint?) {
        if (Areas.keepsClear(paint)) { c.drawBitmap(bitmap, Matrix(m).apply { preTranslate(this@PartLayer.x.toFloat(), this@PartLayer.y.toFloat()) }, paint); return }
        val n = c.save(); c.concat(m); whole(c, paint); c.restoreToCount(n)
    }

    override fun draw(c: Canvas, src: Rect, dst: Rect, paint: Paint?) {
        val n = c.save()
        c.clipRect(dst)
        c.concat(Matrix().apply { setRectToRect(RectF(src), RectF(dst), Matrix.ScaleToFit.FILL) })
        c.clipRect(src)
        draw(c, 0f, 0f, paint)
        c.restoreToCount(n)
    }

    override fun drawPart(c: Canvas, part: Rect?, m: Matrix, paint: Paint?) {
        if (part == null) return
        val n = c.save(); c.concat(m); c.clipRect(part); draw(c, 0f, 0f, paint); c.restoreToCount(n)
    }

    /** The clear pixels around the part count too (a mask, a color filter): the whole layer is put together first. */
    private fun whole(c: Canvas, paint: Paint?) {
        val n = c.save()
        c.clipRect(0, 0, w, h) // (a layer's own bounds are only a hint: a color filter would fill all around)
        c.saveLayer(0f, 0f, w.toFloat(), h.toFloat(), paint)
        c.drawBitmap(bitmap, x.toFloat(), y.toFloat(), null)
        c.restoreToCount(n)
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
    /** (Whoever drew the layer sets it; a node's clip also bounds what its shader or blur is worked out for.) */
    override var area: Rect? = null
    override var plain: PlainPicture? = null

    private inline fun painted(c: Canvas, paint: Paint?, block: () -> Unit) {
        if (GpuFast.areas && Areas.keepsClear(paint)) area?.let { c.clipRect(it) }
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
 * The [RenderNode]s of one GPU frame, handed out in order while it is recorded; [reset] after the
 * frame is drawn. Each frame gets new ones: Android keeps what a node's effect gave and did not always
 * notice that a node used again showed something else, so effects of several steps (Snow-covered,
 * Stencil graffiti…) read a picture of an earlier frame. Not shared between threads.
 */
class NodePool {
    private val nodes = ArrayList<RenderNode>()
    /** Nodes still recording (a frame that failed half way). */
    private val open = ArrayList<Boolean>()
    private var used = 0
    /** Bytes of the textures the nodes recorded and not drawn yet will need, all of them at once. */
    var pending = 0L
    /** The scene's depth pictures drawn for the effects of an element that is drawn many times in this frame. */
    val depths = HashMap<String, Layer>()

    companion object {
        /**
         * The most graphics memory the layers of one drawing take before the scene so far is drawn and
         * put aside as a picture ([FrameRenderer]). Android keeps every layer of a drawing until the
         * whole of it is done: with an element in 32 slices, each with room for the camera (up to
         * 64 MB) and some effects, that was several GB, and the phone froze.
         */
        const val PIECE_BYTES = 384L shl 20
    }

    /** Kept layers ([LayerCache]) the frame being recorded draws: freed only after it is drawn. */
    val pins = ArrayList<LayerCache.Entry>()

    /** A new surface of [w] × [h] (a node of its own for this frame, recording). */
    fun surface(w: Int, h: Int): Surface {
        val i = used++
        if (i == nodes.size) { nodes += RenderNode("fx$i"); open += false }
        val node = nodes[i]
        pending += w.toLong() * h * 4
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
        nodes.clear(); open.clear()
        used = 0
        pending = 0L
        depths.clear()
        starts.clear()
        if (pins.isNotEmpty()) LayerCache.release(pins)
        for ((bitmap, buffer, done) in held) { runCatching { bitmap.recycle() }; runCatching { done(buffer) } }
        held.clear()
        reads.clear()
        pictures.clear()
        searches.clear()
    }

    /** What the slices or copies of an element have in common, for the frame being recorded. */
    val starts = SharedStarts(this)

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
