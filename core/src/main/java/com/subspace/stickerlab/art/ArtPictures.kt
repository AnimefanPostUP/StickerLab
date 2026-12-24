package com.subspace.stickerlab.art

import android.graphics.Bitmap
import com.subspace.stickerlab.anim.PreparedSticker
import kotlin.math.max

/**
 * The one place where the scene meets the Shape Builder: a drawing as the picture of its element.
 * A drawing that stands still is one picture for the whole loop; one with animated effects or
 * moving parallax gets a picture per moment. Pictures are only drawn when they are really used
 * (the renderer also looks at many moments just to know where things are).
 */
object ArtPictures {
    /** Longest edge of a picture that is drawn anew for every moment. */
    private const val MAX_MOVING = 1536
    private const val MAX_STILL = 3072
    private const val MAX_BYTES = 128L * 1024 * 1024
    private const val MAX_ENTRIES = 1024

    private class Same(val o: Any) {
        override fun equals(other: Any?) = other is Same && other.o === o
        override fun hashCode() = System.identityHashCode(o)
    }

    private data class Key(val doc: Same, val edge: Int, val t: Int, val camX: Int, val camY: Int)

    /** What a drawing does over time, worked out once per drawing. */
    private class Traits(val animated: Boolean, val deep: Boolean)

    private val traits = object : LinkedHashMap<Same, Traits>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Same, Traits>?) = size > 64
    }
    private val kept = LinkedHashMap<Key, PreparedSticker>(64, 0.75f, true)
    private val idle = ArrayList<ArtRenderer>()

    /**
     * [doc] as a picture whose long edge is about [edge] pixels at loop time [t]. [camera] = how far
     * the scene's camera has moved what it films, in shares of this picture (asked only when a part
     * sits at a depth).
     */
    fun get(doc: ArtDoc, edge: Int, t: Float, camera: () -> Pair<Float, Float>?): PreparedSticker? {
        if (doc.nodes.isEmpty()) return null
        val tr = traitsOf(doc)
        val cam = if (tr.deep && doc.parallax.camera != 0f) camera() else null
        // (in fine steps, so a camera at rest is exactly at rest)
        val cx = Math.round((cam?.first ?: 0f) * 2048); val cy = Math.round((cam?.second ?: 0f) * 2048)
        val moving = tr.animated || cx != 0 || cy != 0
        val e = edge.coerceIn(16, if (moving) MAX_MOVING else MAX_STILL)
        val k = Key(Same(doc), e, if (tr.animated) t.toRawBits() else 0, cx, cy)
        synchronized(this) {
            kept[k]?.let { return it }
            val scale = e / doc.long.toFloat()
            val shot = ArtRenderer.Shot(scale, if (tr.animated) t else 0f, cx / 2048f, cy / 2048f, moves = tr.animated && ArtView.moves(doc.parallax) || cx != 0 || cy != 0)
            val p = PreparedSticker(max(1, Math.round(doc.w * scale)), max(1, Math.round(doc.h * scale)), e) { draw(doc, shot) }
            kept[k] = p
            trim()
            return p
        }
    }

    /** The drawing may look different at different moments of the loop, by itself or as the camera moves. */
    fun changes(doc: ArtDoc): Boolean = traitsOf(doc).let { it.animated || (it.deep && doc.parallax.camera != 0f) }

    private fun traitsOf(doc: ArtDoc): Traits = synchronized(traits) {
        traits.getOrPut(Same(doc)) {
            val deep = ArtView.deep(doc)
            Traits((deep && ArtView.moves(doc.parallax)) || ArtTree.all(doc.nodes).any { it.visible && it.activeFx.isNotEmpty() && !ArtFx.still(it.activeFx) }, deep)
        }
    }

    private fun draw(doc: ArtDoc, shot: ArtRenderer.Shot): Bitmap {
        val r = synchronized(idle) { idle.removeLastOrNull() } ?: ArtRenderer(maxKept = 32L * 1024 * 1024)
        try {
            return r.render(doc, shot)
        } finally {
            synchronized(idle) { if (idle.size < 3) idle += r }
        }
    }

    /** Lets go of the pictures used longest ago; those never drawn take no room. */
    private fun trim() {
        var bytes = kept.values.sumOf { if (it.drawn) it.width * 4L * it.height else 0L }
        val it = kept.entries.iterator()
        while (it.hasNext() && (bytes > MAX_BYTES || kept.size > MAX_ENTRIES)) {
            val p = it.next().value
            if (p.drawn) bytes -= p.width * 4L * p.height else if (kept.size <= MAX_ENTRIES) continue
            it.remove()
        }
    }

    /** Memory is short: everything can be drawn again. */
    fun clear() {
        synchronized(this) { kept.clear() }
        synchronized(idle) { idle.clear() }
    }
}
