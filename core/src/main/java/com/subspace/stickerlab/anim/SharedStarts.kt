package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.hardware.HardwareBuffer

/**
 * An element cut into depth slices, or drawn once per copy of a Repeat node ([NodeCopies]), is an element
 * of its own each time, but the effects before the one that makes the copies draw the same picture in all
 * of them. That picture is drawn once: as a layer of the frame as long as nothing was drawn on the GPU
 * since (a node is empty then), after that once more as a picture that stays, until the element's
 * last copy is drawn. At most one per element.
 */
class SharedStarts(private val nodes: NodePool) {
    private class Start(val key: String, val layer: Layer, val pad: Int, val drawn: Int, val bitmap: Bitmap?, val buffer: HardwareBuffer?) {
        val bytes = if (bitmap == null) 0L else bitmap.width.toLong() * bitmap.height * 4
        fun free() { runCatching { bitmap?.recycle() }; runCatching { buffer?.close() } }
    }

    private val starts = HashMap<String, Start>()
    /** How often a start was drawn and used again (for tests and the debug report). */
    var made = 0; private set
    var used = 0; private set

    private fun drawn() = GpuFx.drawn.get()!![0]

    /** The start [key] of element [id] as a layer of [edge]² with [pad] room around the frame, [draw]n unless there is one with at least that room. */
    fun of(id: String, key: String, edge: Int, pad: Int, draw: () -> Layer): Layer {
        val had = starts[id]?.takeIf { it.key == key && it.pad >= pad }
        if (had != null && (had.bitmap != null || had.drawn == drawn())) { used++; return fit(had, edge, pad) }
        val l = draw()
        made++
        // it was drawn for this element before and is gone: the frame is drawn in pieces, or an effect is read back
        val part = if (had != null && l is NodeLayer && GpuFast.areas) Areas.crop(l.area, l.w, l.h) else null
        val pic = if (had != null && l is NodeLayer) GpuFx.piece(l.node, l.w, l.h, part) else null
        val layer = when {
            pic == null -> l
            part != null -> PartLayer(pic.second, part.left, part.top, edge, edge, l.area)
            else -> BitmapLayer(pic.second, l.area)
        }
        starts.put(id, Start(key, layer, pad, drawn(), pic?.second, pic?.first))?.let { old -> if (old.bitmap != null) nodes.hold(old.bitmap, old.buffer!!) }
        return layer
    }

    /** The middle of [s] when it has more room than is needed here. */
    private fun fit(s: Start, edge: Int, pad: Int): Layer {
        if (s.pad == pad) return s.layer
        val off = (pad - s.pad).toFloat()
        val sf = nodes.surface(edge, edge)
        s.layer.draw(sf.canvas, off, off, null)
        return sf.finish().also { (it as? NodeLayer)?.area = s.layer.area?.let { a -> android.graphics.Rect(a).apply { offset(pad - s.pad, pad - s.pad) } } }
    }

    /** Scenes being recorded, one inside the other (a mask, a grab write…). */
    var scenes = 0

    /** All that was recorded is drawn: only the starts of elements [ids] are needed on. Returns what is left takes (bytes). */
    fun only(ids: Set<String>): Long {
        // (a scene inside another knows nothing of what that one still draws)
        if (scenes > 1) return starts.values.sumOf { it.bytes }
        val it = starts.entries.iterator()
        while (it.hasNext()) { val e = it.next(); if (e.key !in ids) { e.value.free(); it.remove() } }
        return starts.values.sumOf { it.bytes }
    }

    fun clear() { scenes = 0; starts.values.forEach { it.free() }; starts.clear() }
}
