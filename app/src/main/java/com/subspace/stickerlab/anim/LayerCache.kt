package com.subspace.stickerlab.anim

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.hardware.HardwareBuffer
import android.util.Log
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Bundles
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.MotionTarget
import kotlinx.serialization.json.Json
import java.util.WeakHashMap

/**
 * Finished element layers kept on the GPU (one per element, loop time and frame size), so a frame
 * after an edit only redraws the elements the edit touched; the rest is put together from what is
 * kept. Each layer is a [HardwareBuffer] (graphics memory) wrapped in a hardware bitmap.
 *
 * The memory it may use follows the free memory of the device (half of what is free above the
 * point where Android starts closing apps, counting what the cache holds, up to [MAX_BYTES]),
 * and it lets go when Android asks apps to free memory ([callbacks]). Least recently used layers
 * go first. Layers a frame being drawn still uses are freed after that frame ([Entry.pins]).
 */
object LayerCache {
    private const val TAG = "StickerLabPerf"
    const val MAX_BYTES = 2L shl 30
    private const val MIN_BYTES = 32L shl 20

    class Entry(val key: String, val buffer: HardwareBuffer, val bitmap: Bitmap, val pad: Float) {
        val bytes = bitmap.width.toLong() * bitmap.height * 4
        /** Frames being drawn with this layer (guarded by [LayerCache]). */
        internal var pins = 0
        internal var dropped = false
    }

    /** Most recently used last. Guarded by `this`. */
    private val map = LinkedHashMap<String, Entry>(64, 0.75f, true)
    private var used = 0L
    @Volatile var budget = 256L shl 20
        private set
    /** Off when keeping layers failed (no [android.graphics.HardwareBufferRenderer] before Android 14, or an error). */
    @Volatile var broken = android.os.Build.VERSION.SDK_INT < 34
    private var hits = 0L
    private var misses = 0L

    val available: Boolean get() = !broken && GpuFx.available

    /** The layer kept for [key], pinned for the frame being drawn ([pins]); null = not kept. */
    @Synchronized
    fun get(key: String, pins: MutableList<Entry>): Entry? {
        val e = map[key]
        if (e == null) { misses++; return null }
        hits++
        e.pins++
        pins += e
        return e
    }

    /** Keeps [e] (pinned for the frame being drawn), dropping old layers beyond the budget. */
    @Synchronized
    fun put(e: Entry, pins: MutableList<Entry>) {
        map.remove(e.key)?.let { drop(it) }
        map[e.key] = e
        used += e.bytes
        e.pins++
        pins += e
        trimTo(budget)
    }

    /** A frame is drawn: its layers may be freed again. */
    @Synchronized
    fun release(pins: MutableList<Entry>) {
        for (e in pins) {
            e.pins--
            if (e.dropped && e.pins == 0) free(e)
        }
        pins.clear()
    }

    @Synchronized
    fun trimTo(bytes: Long) {
        val it = map.values.iterator()
        while (used > bytes && it.hasNext()) {
            val e = it.next()
            it.remove()
            drop(e)
        }
    }

    fun clear() = trimTo(0)

    private fun drop(e: Entry) {
        used -= e.bytes
        e.dropped = true
        if (e.pins == 0) free(e)
    }

    private fun free(e: Entry) {
        runCatching { e.bitmap.recycle() }
        runCatching { e.buffer.close() }
    }

    private var lastCheck = 0L

    /** Sets the budget from the free memory (at most every 2 s). */
    fun updateBudget(context: Context) {
        val now = System.currentTimeMillis()
        if (now - lastCheck < 2000) return
        lastCheck = now
        val am = context.getSystemService(ActivityManager::class.java) ?: return
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val held = synchronized(this) { used }
        val headroom = mi.availMem - mi.threshold + held
        val b = (headroom / 2).coerceIn(MIN_BYTES, MAX_BYTES)
        val (h, m) = synchronized(this) { (hits to misses).also { hits = 0; misses = 0 } }
        if (b != budget || h + m > 0) {
            Log.d(TAG, "layer cache %d / %d MB (free %d MB), hits %d misses %d".format(held shr 20, b shr 20, mi.availMem shr 20, h, m))
        }
        budget = b
        if (mi.lowMemory) trimTo(held / 2) else trimTo(b)
    }

    /** Lets go when Android runs short of memory (register on the application context). */
    val callbacks = object : ComponentCallbacks2 {
        @Suppress("DEPRECATION")
        override fun onTrimMemory(level: Int) {
            when {
                level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> clear()
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> clear()
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> synchronized(this@LayerCache) { trimTo(used / 2) }
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE -> synchronized(this@LayerCache) { trimTo(used * 3 / 4) }
            }
            lastCheck = 0L
        }
        override fun onConfigurationChanged(newConfig: Configuration) {}
        @Deprecated("Deprecated in Java")
        override fun onLowMemory() = clear()
    }

    fun failed(t: Throwable) {
        if (broken) return
        broken = true
        Log.w(TAG, "keeping layers on the GPU failed, every layer is drawn every frame", t)
        clear()
    }
}

/**
 * How often each element changed lately (edits), so the elements that stay as they are can be
 * put together into one kept layer (bundles, see [FrameRenderer]) while those being edited stay
 * apart (an edit would otherwise redraw everything bundled with them). Only a hint: what a bundle
 * shows is fully decided by its key in the [LayerCache].
 *
 * An element is settled once it has not changed for a while: [SETTLE_MS] after a single edit,
 * longer (up to [MAX_SETTLE_MS]) the more it was edited lately (the count fades by half every
 * [HALF_LIFE_MS]), so an element being worked on does not join a bundle between two edits.
 */
object LayerHistory {
    const val SETTLE_MS = 1_000L
    const val MAX_SETTLE_MS = 6_000L
    const val HALF_LIFE_MS = 10_000.0

    private class Track(var sig: Long, var changed: Long, var edits: Double)

    /** Guarded by `this`. */
    private val tracks = HashMap<String, Track>()

    private fun now() = System.nanoTime() / 1_000_000

    /**
     * Notes element [id] as [sig] (what its layer and the way it is put into the frame depend on);
     * true = unchanged long enough to be bundled. An element seen for the first time counts as
     * just changed (a new element is usually edited next).
     */
    @Synchronized
    fun settled(id: String, sig: Long, at: Long = now()): Boolean {
        val tr = tracks[id] ?: Track(sig, at, 1.0).also { tracks[id] = it }
        if (tr.sig != sig) {
            tr.edits = tr.edits * Math.pow(0.5, (at - tr.changed) / HALF_LIFE_MS) + 1.0
            tr.sig = sig
            tr.changed = at
        }
        val wait = (SETTLE_MS * tr.edits).toLong().coerceIn(SETTLE_MS, MAX_SETTLE_MS)
        return at - tr.changed >= wait
    }

    @Synchronized
    fun clear() = tracks.clear()
}

/**
 * What an element's finished layer depends on, as text (equal text = equal layer at the same loop
 * time and size): the element (with the FX Bundles that reach it), elements whose motion goes to
 * it, and every element and anchor it refers to (its parents, named anchors, the particle sprite…),
 * with what those depend on, plus its sticker pictures. How the layer is put into the frame
 * (opacity, blend mode, the camera) is not part of it. Built once per document.
 */
class ElementKeys(private val doc: AnimDoc) {
    private val json = Json { encodeDefaults = true }
    private val bundles = Bundles(doc)
    private val text = HashMap<String, String>()
    private val anchorText = doc.anchors.associate { it.id to json.encodeToString(com.subspace.stickerlab.data.Anchor.serializer(), it) }
    private val motionFrom: Map<String, List<Element>> = doc.elements
        .filter { it.motionTarget == MotionTarget.OTHER && it.motion.anyOn && it.motion.targetId != it.id && doc.element(it.motion.targetId) != null && doc.shown(it) }
        .groupBy { it.motion.targetId }
    private val allIds = doc.elements.map { it.id } + doc.camera.id
    private val keys = HashMap<String, String>()
    private val global = "${doc.version}|${doc.motion}|${doc.color}|${doc.key}"

    /**
     * [el] as text, without what only matters when its layer is put into the frame (opacity, blend
     * mode, drawing order) or not at all (name). Visibility counts where it matters: hidden FX
     * Bundles and motion sources are left out of the lists in the key.
     */
    private fun textOf(el: Element) = text.getOrPut(el.id) {
        val plain = el.copy(
            name = "", visible = true, blend = com.subspace.stickerlab.data.ElementBlend.NORMAL,
            transform = el.transform.copy(opacity = 1f), zOffset = 0, behindParent = false,
        )
        json.encodeToString(Element.serializer(), plain)
    }

    /** The key of [id]'s layer (without time, size and pictures). */
    fun key(id: String): String = keys.getOrPut(id) {
        val els = sortedSetOf<String>()
        val anchors = sortedSetOf<String>()
        fun visit(eid: String) {
            if (!els.add(eid)) return
            val el = doc.element(eid) ?: return
            val t = textOf(el)
            for (o in allIds) if (o != eid && t.contains("\"$o\"")) visit(o)
            for ((aid, at) in anchorText) if (t.contains("\"$aid\"") && anchors.add(aid)) {
                doc.anchor(aid)?.elementId?.let { if (doc.element(it) != null) visit(it) }
                for (o in allIds) if (at.contains("\"$o\"")) visit(o)
            }
            bundles.effects[eid]?.forEach { visit(it.id) }
            bundles.motion[eid]?.forEach { visit(it.id) }
            motionFrom[eid]?.forEach { visit(it.id) }
        }
        visit(id)
        buildString {
            append(global).append('|').append(id).append('|')
            append(bundles.effects[id]?.joinToString(",") { it.id }).append('|')
            append(bundles.motion[id]?.joinToString(",") { it.id }).append('|')
            append(motionFrom[id]?.joinToString(",") { it.id }).append('|')
            for (e in els) doc.element(e)?.let { append(textOf(it)).append('\n') }
            for (a in anchors) append(anchorText[a]).append('\n')
        }
    }

    companion object {
        private val serials = WeakHashMap<Any, Long>()
        private var next = 1L

        /** A number for [o] that no other object gets (pictures in a key). */
        @Synchronized
        fun serial(o: Any?): Long = if (o == null) 0L else serials.getOrPut(o) { next++ }
    }
}
