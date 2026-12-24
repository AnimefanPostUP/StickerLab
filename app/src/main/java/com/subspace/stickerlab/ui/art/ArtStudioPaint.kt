package com.subspace.stickerlab.ui.art

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import com.subspace.stickerlab.art.ArtBrushMode
import com.subspace.stickerlab.art.ArtDoc
import com.subspace.stickerlab.art.ArtFill
import com.subspace.stickerlab.art.ArtMatrix
import com.subspace.stickerlab.art.ArtNode
import com.subspace.stickerlab.art.ArtPatch
import com.subspace.stickerlab.art.ArtPixels
import com.subspace.stickerlab.art.ArtSelection
import com.subspace.stickerlab.art.ArtStroke
import com.subspace.stickerlab.art.ArtTree
import com.subspace.stickerlab.art.ArtIds
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot

/* Painting: strokes, the bucket, gradients, selected areas and what they do to a layer or a mask. */

/** Where painting goes: [pixels] of part [id] (its mask with [mask]); [m] = its pixels → canvas space. */
internal class PaintTarget(val id: String, val mask: Boolean, val pixels: ArtPixels, val m: ArtMatrix, val alphaLock: Boolean)

private fun ArtNode.painted(mask: Boolean, p: ArtPixels) = if (mask) copy(mask = this.mask?.copy(pixels = p)) else copy(pixels = p)

/**
 * The selected layer (or mask) to paint on. Something that has no pixels selected: a new layer in
 * front of it. Null = it cannot be painted on now (the reason is shown).
 */
internal fun ArtStudio.paintTarget(): PaintTarget? {
    val u = state.value
    val sel = selected
    if (sel != null && ArtTree.trail(u.doc, sel.id).any { it.locked }) { say("${sel.title} is locked"); return null }
    val onMask = u.onMask && sel?.mask != null
    var id = sel?.id
    if (!onMask && sel?.paintable != true) { id = addPixels(); say("Painting on a new layer") }
    val trail = ArtTree.trail(doc, id)
    if (trail.any { !it.visible }) { say("${trail.last().title} is hidden"); return null }
    return targetOf(id ?: return null, onMask)
}

/** The picture of part [id] (its mask with [onMask]) as it is in the document now. */
private fun ArtStudio.targetOf(id: String, onMask: Boolean): PaintTarget? {
    val trail = ArtTree.trail(doc, id)
    val n = trail.lastOrNull() ?: return null
    val own = ArtMatrix.ofGroups(trail)
    val mask = n.mask
    if (onMask) {
        mask ?: return null
        val m = own * (ArtMatrix.of(mask.at).inverse() ?: return null)
        return PaintTarget(n.id, true, mask.pixels, m * ArtMatrix.move(mask.pixels.x, mask.pixels.y), false)
    }
    val p = n.pixels ?: return null
    return PaintTarget(n.id, false, p, own * ArtMatrix.move(p.x, p.y), n.alphaLock)
}

/**
 * [asked] as it is once everything asked for before is done: a stroke that ended a moment ago may have
 * given the picture its new name only after the finger came down again. Its picture is enlarged where
 * the canvas is larger, so all of it can be painted on. Null = it is gone. (On the worker.)
 */
private fun ArtStudio.ready(asked: PaintTarget): PaintTarget? {
    val t = targetOf(asked.id, asked.mask) ?: return null
    val inv = t.m.inverse() ?: return t
    val d = doc
    val xs = listOf(d.x, d.x + d.w); val ys = listOf(d.y, d.y + d.h)
    val pts = xs.flatMap { x -> ys.map { y -> inv.x(x, y) to inv.y(x, y) } }
    val p = t.pixels
    val l = floor(minOf(0f, pts.minOf { it.first } + 1f)).toInt(); val top = floor(minOf(0f, pts.minOf { it.second } + 1f)).toInt()
    val r = ceil(maxOf(p.w.toFloat(), pts.maxOf { it.first } - 1f)).toInt(); val b = ceil(maxOf(p.h.toFloat(), pts.maxOf { it.second } - 1f)).toInt()
    if ((l == 0 && top == 0 && r == p.w && b == p.h) || r - l > ArtDoc.MAX_SIZE || b - top > ArtDoc.MAX_SIZE) return t
    val big = Bitmap.createBitmap(r - l, b - top, Bitmap.Config.ARGB_8888)
    bitmap(p)?.let { Canvas(big).drawBitmap(it, -l.toFloat(), -top.toFloat(), null) }
    val next = ArtPixels(p.x + l, p.y + top, r - l, b - top)
    working[next.rev] = big
    set { it.copy(doc = ArtTree.update(it.doc, t.id) { n -> n.painted(t.mask, next) }) }
    commitNow()
    return PaintTarget(t.id, t.mask, next, t.m * ArtMatrix.move(l.toFloat(), top.toFloat()), t.alphaLock)
}

/** The selected area as the pixels of [t] see it; null = everything. */
private fun ArtStudio.areaIn(t: PaintTarget, area: ArtSelection? = state.value.area): ArtSelection? =
    area?.let { it.mapped(t.pixels.w, t.pixels.h, (t.m.inverse() ?: ArtMatrix()) * ArtMatrix.move(doc.x, doc.y)) }

/** [patch] has been painted onto [t]: its picture gets a new name and the undo step is made. (On the worker.) */
private fun ArtStudio.painted(t: PaintTarget, patch: ArtPatch?) {
    if (patch == null) { draw(); return }
    val next = ArtIds.new()
    working.remove(t.pixels.rev)?.let { working[next] = it }
    set { u ->
        u.copy(doc = ArtTree.update(u.doc, t.id) { n -> n.painted(t.mask, t.pixels.copy(rev = next, png = "")) })
    }
    commitNow(ArtStudio.Painted(t.pixels.rev, next, patch))
    draw()
}

/** Changes the picture of the selected layer (or mask) in one go: [f] gets it and the selected area as it sees it. */
internal fun ArtStudio.paintOnce(target: PaintTarget? = paintTarget(), f: (b: Bitmap, area: ArtSelection?, t: PaintTarget) -> Unit) {
    target ?: return
    work {
        val t = ready(target) ?: return@work
        val b = writable(t.pixels)
        val before = b.copy(Bitmap.Config.ARGB_8888, false)
        f(b, areaIn(t), t)
        painted(t, ArtPatch.of(before, b))
    }
}

/** What a tool does from finger down to up; canvas coordinates. */
internal interface ArtGesture {
    fun move(s: ArtStudio, x: Float, y: Float, pressure: Float)
    fun up(s: ArtStudio)
    /** As if it had not happened (a second finger came down, another tool). */
    fun cancel(s: ArtStudio)
}

/** A brush stroke. The points are taken to the worker, which paints them as fast as it can. */
internal class StrokeGesture(s: ArtStudio, target: PaintTarget, x: Float, y: Float, pressure: Float) : ArtGesture {
    private val points = ConcurrentLinkedQueue<FloatArray>()
    private var stroke: ArtStroke? = null
    private lateinit var t: PaintTarget
    private var inv = ArtMatrix()

    init {
        val u = s.state.value
        s.work {
            t = s.ready(target) ?: return@work
            inv = t.m.inverse() ?: ArtMatrix()
            val brush = (u.brush ?: return@work).let { it.copy(size = (it.size * inv.scale).coerceAtLeast(1f)) }
            // a mask only knows more or less: the brush shows, the eraser hides
            val color = if (t.mask) 0xFFFFFFFF.toInt() else u.color
            s.painting = t.id
            stroke = ArtStroke(s.writable(t.pixels), brush, color, t.alphaLock && brush.mode != ArtBrushMode.ERASE, s.areaIn(t), seed = t.pixels.rev.hashCode())
                .also { it.moveTo(inv.x(x, y), inv.y(x, y), pressure) }
            s.draw()
        }
    }

    override fun move(s: ArtStudio, x: Float, y: Float, pressure: Float) {
        points += floatArrayOf(x, y, pressure)
        s.work { paint(s) }
    }

    private fun paint(s: ArtStudio) {
        val st = stroke ?: return
        var any = false
        while (true) {
            val p = points.poll() ?: break
            st.lineTo(inv.x(p[0], p[1]), inv.y(p[0], p[1]), p[2])
            any = true
        }
        if (any) s.draw()
    }

    override fun up(s: ArtStudio) = s.work {
        paint(s)
        val st = stroke ?: return@work
        st.finish()
        s.painting = null
        s.painted(t, st.undoPatch())
    }

    override fun cancel(s: ArtStudio) = s.work {
        points.clear()
        stroke?.cancel()
        s.painting = null
        s.draw()
    }
}

/** The bucket: fills the area around ([x], [y]) that looks alike with the color. */
internal fun ArtStudio.fillAt(x: Float, y: Float) {
    val u = state.value
    val target = paintTarget() ?: return
    paintOnce(target) { b, _, t ->
        val sel = wandAt(x, y, t.id) ?: return@paintOnce
        val area = u.area?.let { sel.combined(it, com.subspace.stickerlab.art.ArtSelectOp.INTERSECT) } ?: sel
        ArtFill.fill(b, areaIn(t, area) ?: return@paintOnce, if (t.mask) 0xFFFFFFFF.toInt() else u.color, alphaLock = t.alphaLock)
    }
}

/** What looks like ([x], [y]) around it, in canvas pixels; null = outside the canvas. (On the worker.) */
private fun ArtStudio.wandAt(x: Float, y: Float, layer: String): ArtSelection? {
    val u = state.value
    val px = floor(x - u.doc.x).toInt(); val py = floor(y - u.doc.y).toInt()
    if (px !in 0 until u.doc.w || py !in 0 until u.doc.h) return null
    val b = (if (u.lookAt == ArtLookAt.LAYER) pictureOf(layer) else picture(u.doc)) ?: return null
    return ArtFill.wand(b, px, py, u.tolerance, contiguous = true, gapClose = u.gapClose, grow = 1)
}

internal fun ArtStudio.gradient(x0: Float, y0: Float, x1: Float, y1: Float) {
    if (hypot(x1 - x0, y1 - y0) < 2f) return
    val u = state.value
    paintOnce { b, area, t ->
        val inv = t.m.inverse() ?: return@paintOnce
        val c1 = if (t.mask) 0xFFFFFFFF.toInt() else u.color
        val c2 = if (t.mask) 0x00FFFFFF else u.color2
        if (t.mask && area == null) b.eraseColor(0)
        ArtFill.gradient(b, inv.x(x0, y0), inv.y(x0, y0), inv.x(x1, y1), inv.y(x1, y1), c1, c2, u.radial, sel = area, alphaLock = t.alphaLock)
    }
}

/** Takes the color the drawing has at ([x], [y]). */
internal fun ArtStudio.pickAt(x: Float, y: Float) = work {
    val u = state.value
    val px = floor(x - u.doc.x).toInt(); val py = floor(y - u.doc.y).toInt()
    if (px !in 0 until u.doc.w || py !in 0 until u.doc.h) return@work
    val c = ArtFill.pick(picture(u.doc), px, py)
    if (c ushr 24 > 8) setColor(c or 0xFF000000.toInt())
}

// ---- the selected area ------------------------------------------------------------------------

private fun ArtStudio.setArea(new: ArtSelection) {
    set { u ->
        val a = u.area?.takeIf { it.w == new.w && it.h == new.h }?.combined(new, u.areaOp) ?: new
        u.copy(area = a.takeIf { !it.isEmpty })
    }
}

internal fun ArtStudio.selectWand(x: Float, y: Float) = work { wandAt(x, y, state.value.selected ?: return@work)?.let { setArea(it) } }

/** The area inside the finger's [trail] (canvas x, y pairs): a box or oval between its ends, or the lasso itself. */
internal fun ArtStudio.selectTrail(trail: List<Float>, kind: ArtSelectKind) {
    if (trail.size < 4) return
    val d = doc
    val xy = FloatArray(trail.size) { trail[it] - if (it % 2 == 0) d.x else d.y }
    val n = xy.size
    val box = RectF(minOf(xy[0], xy[n - 2]), minOf(xy[1], xy[n - 1]), maxOf(xy[0], xy[n - 2]), maxOf(xy[1], xy[n - 1]))
    work {
        when (kind) {
            ArtSelectKind.RECT -> setArea(ArtSelection.rect(d.w, d.h, box))
            ArtSelectKind.ELLIPSE -> setArea(ArtSelection.ellipse(d.w, d.h, box))
            ArtSelectKind.LASSO -> if (n >= 6) setArea(ArtSelection.lasso(d.w, d.h, xy))
            ArtSelectKind.WAND -> {}
        }
    }
}

fun ArtStudio.clearArea() = set { it.copy(area = null) }
fun ArtStudio.changeArea(f: (ArtSelection) -> ArtSelection) = work {
    set { u -> u.copy(area = f(u.area ?: ArtSelection.all(u.doc.w, u.doc.h)).takeIf { !it.isEmpty }) }
}

/** Everything (or the selected area) of the layer painted with the color. */
fun ArtStudio.fillArea() {
    val c = state.value.color
    paintOnce { b, area, t -> ArtFill.fill(b, area ?: ArtSelection.all(b.width, b.height), if (t.mask) 0xFFFFFFFF.toInt() else c, alphaLock = t.alphaLock) }
}

/** The layer (or the selected area of it) emptied. */
fun ArtStudio.clearPixels() {
    if (selected?.paintable != true && !state.value.onMask) return say("Only pixel layers can be cleared")
    paintOnce { b, area, _ -> ArtFill.clear(b, area ?: ArtSelection.all(b.width, b.height)) }
}

/** The selected area of the part as a pixel layer of its own in front of it; [cut] = taken out of a pixel layer. */
fun ArtStudio.liftArea(cut: Boolean) {
    val n = selected ?: return
    val area = state.value.area ?: return say("Select an area first")
    val asked = if (cut && n.paintable) paintTarget() else null
    work {
        val b = pictureOf(n.id)?.let { if (it.isMutable) it else it.copy(Bitmap.Config.ARGB_8888, true) } ?: return@work
        ArtFill.clear(b, area.inverted())
        // (each is an undo step of its own)
        val from = asked?.let { targetOf(it.id, it.mask) }
        if (from != null) {
            val w = writable(from.pixels)
            val before = w.copy(Bitmap.Config.ARGB_8888, false)
            areaIn(from, area)?.let { ArtFill.clear(w, it) }
            painted(from, ArtPatch.of(before, w))
        }
        addLayerWith(b, n.id)
        set { it.copy(area = null) }
    }
}

private fun ArtStudio.addLayerWith(b: Bitmap, above: String) {
    val px = canvasPixels(doc)
    working[px.rev] = b
    val inv = ArtMatrix.ofGroups(ArtTree.trail(doc, above).dropLast(1)).inverse() ?: ArtMatrix()
    val l = ArtNode(name = "Cutout", kind = com.subspace.stickerlab.art.ArtKind.PIXELS, pixels = px, place = ArtMatrix.place(inv))
    set { it.copy(doc = ArtTree.insert(it.doc, l, above, into = false), selected = l.id) }
    commitNow(); draw()
}

// ---- colors and brushes -----------------------------------------------------------------------

fun ArtStudio.setColor(c: Int) = set { it.copy(color = c) }
fun ArtStudio.swapColors() = set { it.copy(color = it.color2, color2 = it.color) }

/** Changes the brush of the tool in hand. */
fun ArtStudio.editBrush(f: (com.subspace.stickerlab.art.ArtBrush) -> com.subspace.stickerlab.art.ArtBrush) =
    set { u -> u.brush?.let { b -> u.copy(brushes = u.brushes + (u.tool to f(b))) } ?: u }
