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
 * Frames before the first one shown are run first, from empty buffers ([history]): the last few
 * (Limited), or the whole loop, so it starts with what its end leaves behind. Only what writes is
 * drawn for this (the elements with a Buffer write; the whole scene only for one on the camera).
 * Plain Trail nodes need no nodes run at all once the frames they get are drawn ([TrailStack]).
 *
 * The editor's live preview does not wait for that ([FrameRenderer.draftBuffers]): until the passes
 * are done, each frame it draws reads what the one before it wrote (a first pass while it plays).
 */
object Buffers {
    /** What Buffer read nodes on this thread give now, by name. Null = not a frame with buffers. */
    val reading = ThreadLocal<Map<String, Bitmap>?>()

    /**
     * Who runs the passes: told how far they are until the first frame is ready (0 to 1, then -1), and asked before
     * each frame whether they are still of use. They run round the loop from [first] on, the frame
     * on screen; [ready]: what this frame reads is final.
     */
    class Watch(val wanted: () -> Boolean, val progress: (Float) -> Unit, val first: () -> Int = { 0 }, val ready: (Int) -> Unit = {}, val onlyFirst: Boolean = false)

    /** Settings of the Trail and Buffer write nodes: [LIMITED] to the last [HISTORY] frames, or the whole loop. */
    const val RUN = "run"
    const val HISTORY = "history"
    const val HISTORY_DEF = 16
    const val LIMITED = 0

    /** The most a Trail limited to [frames] keeps per frame: the oldest of them has faded to 2%. */
    fun keepCap(frames: Int): Float = Math.pow(0.02, 1.0 / frames.coerceAtLeast(1)).toFloat()

    /** How many frames are run before the first one shown, for a loop of [n]. */
    internal fun history(doc: AnimDoc, n: Int): Int = (doc.elements + doc.camera).flatMap { el -> el.mods.filter(::writing) }.maxOfOrNull { m ->
        m.graph!!.nodes.filter { !it.muted && (it.type == NodeLib.TRAIL || it.type == NodeLib.BUFFER_WRITE) }.maxOf {
            if (NodePlans.prop(m, it.id, RUN) == LIMITED) NodePlans.prop(m, it.id, HISTORY) else n
        }
    }?.coerceIn(1, n) ?: n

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

    fun reads(mods: List<VisualMod>) = mods.any { m -> has(m, NodeLib.BUFFER_READ) || has(m, NodeLib.TRAIL) || m.on && m.type == ModType.MASK && m.i(com.subspace.stickerlab.data.Masks.SOURCE) == com.subspace.stickerlab.data.Masks.FROM_BUFFER }

    /** What these draw is new every frame, though no setting changes: no layer of it is kept. */
    fun fresh(mods: List<VisualMod>) = reads(mods) || ElementNow.followed(mods)

    fun used(doc: AnimDoc) = (doc.elements + doc.camera).any { el -> el.mods.any(::writing) }

    /** The Buffer write names of the scene, for the read node's pick. */
    fun names(doc: AnimDoc): List<Pair<String, Element>> = (doc.elements + doc.camera).flatMap { el ->
        el.mods.flatMap { m -> m.graph?.nodes.orEmpty().filter { it.type == NodeLib.BUFFER_WRITE && it.ref.isNotBlank() }.map { it.ref to el } }
    }.distinctBy { it.first }

    private data class Key(val doc: AnimDoc, val size: Int, val cameraView: Boolean, val pictures: Int)

    private class Store(val n: Int) {
        /** What each frame reads, as far as the passes are. */
        val read = java.util.concurrent.atomic.AtomicReferenceArray<Map<String, Bitmap>?>(n)
        /** Someone runs the passes now. */
        var running = false
        /** What the live preview's frames wrote meanwhile. */
        val draft = java.util.concurrent.ConcurrentHashMap<Int, Map<String, Bitmap>>()
    }

    private const val KEPT = 4
    private val stores = object : LinkedHashMap<Key, Store>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Store>?) = size > KEPT
    }

    fun clear() { synchronized(stores) { stores.clear() }; TrailStack.clear() }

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
        val read = store.read.get(i) ?: if (renderer.draftBuffers) null else finished(store, i, renderer, src, doc, cameraView)
        val now = read ?: store.draft[Math.floorMod(i - 1, n)].orEmpty()
        drew.set(read == null)
        reading.set(now)
        try {
            val out = block()
            if (read == null) store.draft[i] = now + renderer.bufferPass(src, doc, i / n.toFloat(), cameraView)
            return out
        } finally { reading.set(null) }
    }

    /** What frame [i] reads: waits for who runs the passes, or runs them. */
    private fun finished(store: Store, i: Int, renderer: FrameRenderer, src: StickerSource, doc: AnimDoc, cameraView: Boolean): Map<String, Bitmap> {
        val lock = store as Object
        synchronized(store) {
            while (true) {
                store.read.get(i)?.let { return it }
                if (!store.running) { store.running = true; break }
                if (renderer.buffersWatch?.wanted?.invoke() == false) throw java.util.concurrent.CancellationException("the scene changed")
                lock.wait(100)
            }
        }
        try {
            run(renderer, src, doc, store.n, cameraView) { k, state ->
                store.read.set(k, state)
                synchronized(store) { lock.notifyAll() }
                renderer.buffersWatch?.ready?.invoke(k)
            }
        } finally { synchronized(store) { store.running = false; lock.notifyAll() } }
        // (stopped after the first one, and this is another)
        return store.read.get(i) ?: throw java.util.concurrent.CancellationException("only the frame shown is worked out")
    }

    /** The passes: the frames before the first one ([history]), then round the loop; [publish] gets what each frame reads. */
    private fun run(renderer: FrameRenderer, src: StickerSource, doc: AnimDoc, n: Int, cameraView: Boolean, publish: (Int, Map<String, Bitmap>) -> Unit) {
        val r = renderer.forBuffers()
        val watch = renderer.buffersWatch
        val before = history(doc, n)
        val first = watch?.first?.invoke() ?: 0
        val steps = before + n - 1
        var state = emptyMap<String, Bitmap>()
        try {
            val stack = TrailStack.of(r, src, doc, n, cameraView)
            for (k in 0 until steps) {
                if (watch != null) {
                    if (!watch.wanted()) throw java.util.concurrent.CancellationException("the scene changed")
                    // the bar: what the frame on screen waits for; the rest of the loop follows on its own
                    if (k < before) watch.progress(k / before.toFloat()) else if (k == before) watch.progress(-1f)
                }
                val i = Math.floorMod(first - before + k, n)
                if (k >= before) publish(i, state)
                if (k >= before && watch?.onlyFirst == true) return
                reading.set(state)
                state = stack?.step(state, i) ?: (state + r.bufferPass(src, doc, i / n.toFloat(), cameraView))
            }
            publish(Math.floorMod(first + n - 1, n), state)
        } finally { reading.set(null); watch?.progress(-1f) }
    }
}
