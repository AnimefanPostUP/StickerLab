package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ModSpace
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod

/**
 * The Buffer write / Buffer read nodes: pictures kept from one frame of the loop to the next, under
 * a name. A read gives what was written in the frame before (frame 0: in the last frame).
 *
 * The loop is run twice: a first pass from empty buffers, then the pass that is shown, so it starts
 * with what the loop's end leaves behind and, with something that fades, has no seam. Only what
 * writes is drawn for this (the elements with a Buffer write; the whole scene only for one on the
 * camera). The result is the same whatever order frames are asked for, so it is kept per document.
 *
 * The editor's live preview does not wait for that ([FrameRenderer.draftBuffers]): until the passes
 * are done, each frame it draws reads what the one before it wrote (a first pass while it plays).
 */
object Buffers {
    /** What Buffer read nodes on this thread give now, by name. Null = not a frame with buffers. */
    val reading = ThreadLocal<Map<String, Bitmap>?>()

    /**
     * Who runs the passes: told how far they are (0 to 1, then -1 when it stops), and asked before
     * each frame whether they are still of use.
     */
    class Watch(val wanted: () -> Boolean, val progress: (Float) -> Unit)

    /** [doc] without what moving its nodes about changes: buffers of the same one are the same. */
    fun picture(doc: AnimDoc): AnimDoc {
        fun plain(el: Element) = if (el.mods.all { it.graph == null }) el else el.copy(
            mods = el.mods.map { m -> m.graph?.let { g -> m.copy(graph = g.copy(nodes = g.nodes.map { it.copy(x = 0f, y = 0f, collapsed = false) })) } ?: m },
        )
        return doc.copy(elements = doc.elements.map(::plain), camera = plain(doc.camera))
    }

    /** One element (or the camera) with only what makes the image of one Buffer write of it. */
    class Write(val name: String, val el: Element)

    fun writes(el: Element): List<Write> {
        if (el.mods.none(::writing)) return emptyList()
        // (in the scene: screen space effects are drawn apart, and what is stored is the element's own picture)
        val mods = el.mods.map { it.copy(screen = false) }
        return mods.flatMapIndexed { i, m ->
            if (!writing(m)) emptyList()
            else m.graph!!.nodes.filter { !it.muted && (it.type == NodeLib.TRAIL || it.type == NodeLib.BUFFER_WRITE && it.ref.isNotBlank()) }.map { n ->
                val only = m.copy(
                    opacity = 1f, clip = false, blend = ModBlend.REPLACE,
                    space = if (m.space == ModSpace.PER_PARTICLE) ModSpace.SYSTEM else m.space, graph = m.graph.copy(view = n.id),
                )
                Write(if (n.type == NodeLib.TRAIL) trail(el.id, m.id, n.id) else n.ref, el.copy(mods = mods.subList(0, i) + only))
            }
        }
    }

    private fun has(m: VisualMod, type: String) = m.on && m.type == ModType.NODE_FX && m.graph?.nodes?.any { it.type == type && !it.muted } == true

    private fun writing(m: VisualMod) = has(m, NodeLib.BUFFER_WRITE) || has(m, NodeLib.TRAIL)

    /** The buffer a Trail node keeps for itself (its own per element, so a copied element has its own). */
    fun trail(element: String, mod: String, node: String) = "$TRAIL$element/$mod/$node"
    const val TRAIL = "\u0001trail:"

    fun reads(mods: List<VisualMod>) = mods.any { has(it, NodeLib.BUFFER_READ) || has(it, NodeLib.TRAIL) }

    /** What these draw is new every frame, though no setting changes: no layer of it is kept. */
    fun fresh(mods: List<VisualMod>) = reads(mods) || ElementNow.followed(mods)

    fun used(doc: AnimDoc) = (doc.elements + doc.camera).any { el -> el.mods.any(::writing) }

    /** The Buffer write names of the scene, for the read node's pick. */
    fun names(doc: AnimDoc): List<Pair<String, Element>> = (doc.elements + doc.camera).flatMap { el ->
        el.mods.flatMap { m -> m.graph?.nodes.orEmpty().filter { it.type == NodeLib.BUFFER_WRITE && it.ref.isNotBlank() }.map { it.ref to el } }
    }.distinctBy { it.first }

    private data class Key(val doc: AnimDoc, val size: Int, val cameraView: Boolean, val pictures: Int)

    private class Store(val n: Int) {
        /** What each frame reads, once both passes are run. */
        @Volatile var read: Array<Map<String, Bitmap>>? = null
        /** What the live preview's frames wrote meanwhile. */
        val draft = java.util.concurrent.ConcurrentHashMap<Int, Map<String, Bitmap>>()
    }

    private const val KEPT = 4
    private val stores = object : LinkedHashMap<Key, Store>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Store>?) = size > KEPT
    }

    fun clear() = synchronized(stores) { stores.clear() }

    private val drew = ThreadLocal<Boolean>()

    /** The last frame drawn on this thread read buffers that were not finished: not one to keep. */
    val draftDrawn: Boolean get() = drew.get() == true

    /** [block] draws the frame at [t] of [doc] with its buffers as they are then. */
    fun <T> during(renderer: FrameRenderer, src: StickerSource, doc: AnimDoc, t: Float, cameraView: Boolean, block: () -> T): T {
        // (inside another frame: that one's)
        if (reading.get() != null) return block()
        drew.set(false)
        if (!used(doc)) return block()
        val n = doc.output.frames.coerceAtLeast(1)
        val i = Math.floorMod(Math.round(t * n), n)
        val store = synchronized(stores) { stores.getOrPut(Key(picture(doc), renderer.size, cameraView, (src as? StickerCache)?.generation ?: 0)) { Store(n) } }
        var read = store.read
        if (read == null && !renderer.draftBuffers) read = synchronized(store) { store.read ?: run(renderer, src, doc, n, cameraView).also { store.read = it } }
        val now = read?.get(i) ?: store.draft[Math.floorMod(i - 1, n)].orEmpty()
        drew.set(read == null)
        reading.set(now)
        try {
            val out = block()
            if (read == null) store.draft[i] = now + renderer.bufferPass(src, doc, i / n.toFloat(), cameraView)
            return out
        } finally { reading.set(null) }
    }

    /** The two passes: what each frame reads in the second. */
    private fun run(renderer: FrameRenderer, src: StickerSource, doc: AnimDoc, n: Int, cameraView: Boolean): Array<Map<String, Bitmap>> {
        val r = renderer.forBuffers()
        var state = emptyMap<String, Bitmap>()
        val read = arrayOfNulls<Map<String, Bitmap>>(n)
        val watch = renderer.buffersWatch
        try {
            for (k in 0 until 2 * n - 1) {
                if (watch != null) {
                    if (!watch.wanted()) throw java.util.concurrent.CancellationException("the scene changed")
                    watch.progress(k / (2f * n - 1))
                }
                if (k >= n) read[k - n] = state
                reading.set(state)
                state = state + r.bufferPass(src, doc, (k % n) / n.toFloat(), cameraView)
            }
        } finally { reading.set(null); watch?.progress(-1f) }
        read[n - 1] = state
        @Suppress("UNCHECKED_CAST")
        return read as Array<Map<String, Bitmap>>
    }
}
