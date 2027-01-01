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
 * The memory it may use follows the free memory of the device (three quarters of what is free
 * above the point where Android starts closing apps, counting what the cache holds, up to
 * [limit], the user's setting), and it lets go when Android asks apps to free memory
 * ([callbacks]). Least recently used layers go first. Layers a frame being drawn still uses are
 * freed after that frame ([Entry.pins]).
 */
object LayerCache {
    private const val TAG = "StickerLabPerf"
    private const val MIN_BYTES = 32L shl 20

    /** The most the cache may hold (Settings → cache memory); the free memory may allow less. */
    @Volatile var limit = 2L shl 30
        private set

    /** Sets [limit] (bytes); a lower limit lets go of layers right away. */
    fun setLimit(bytes: Long) {
        val l = bytes.coerceAtLeast(MIN_BYTES)
        if (l == limit) return
        limit = l
        lastCheck = 0L
        if (budget > l) { budget = l; trimTo(l) }
    }

    /**
     * [protectFor] = an element id: the layer is the start of that element's effect stack (the
     * effects before the one being edited); while it is the element being edited
     * ([LayerHistory.focus]) the layer goes last when room is needed.
     */
    class Entry(
        val key: String, val buffer: HardwareBuffer, val bitmap: Bitmap, val pad: Float, val protectFor: String? = null,
        /** How long the layer took to draw and keep (ns): what keeping it saves each time it is used. */
        val costNs: Long = 0L,
        /** The elements drawn in it: it is freed as soon as one of them is deleted ([dropMissing]). */
        val owners: Set<String> = emptySet(),
        /** Only this part of the layer ([edge]²) is in [bitmap], the rest is clear; null = all of it. [area]: see [Layer.area]. */
        private val part: android.graphics.Rect? = null, private val edge: Int = 0, private val area: android.graphics.Rect? = null,
    ) {
        /** The layer as it was kept. */
        val layer: Layer get() = if (part == null) BitmapLayer(bitmap, area) else PartLayer(bitmap, part.left, part.top, edge, edge, area)
        val bytes = bitmap.width.toLong() * bitmap.height * 4
        /** Frames being drawn with this layer (guarded by [LayerCache]). */
        var pins = 0
        var dropped = false
    }

    /**
     * RAM saver (Settings): layers that were quick to draw are not kept (an element found cheap is
     * drawn every frame instead, see [isCheap]), and when room is needed the layers that save the
     * least drawing time per byte go first instead of the least recently used.
     */
    @Volatile var ramSaver = false
        set(v) { if (field != v) { field = v; synchronized(this) { cheap.clear() } } }

    /** A layer drawn and kept faster than this is not worth its memory (RAM saver). */
    const val CHEAP_NS = 2_000_000L

    /** Elements (their key without the time) found [CHEAP_NS] to draw. Guarded by `this`. */
    private val cheap = object : LinkedHashMap<String, Boolean>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?) = size > 512
    }

    /** RAM saver: [sig] (an element as it is now) was cheap to draw last time: draw it, do not keep it. */
    @Synchronized
    fun isCheap(sig: String): Boolean = ramSaver && cheap[sig] == true

    /** Notes how long [sig] took to draw and keep; a cheap one is not kept again (RAM saver). */
    @Synchronized
    fun noteCost(sig: String, costNs: Long) {
        if (ramSaver) cheap[sig] = costNs < CHEAP_NS
    }

    /** Most recently used last. Guarded by `this`. */
    private val map = LinkedHashMap<String, Entry>(64, 0.75f, true)
    private var used = 0L
    /** What the frames being drawn hold ([pins]), let go of ([drop]) or not: it stays in memory until they are drawn. */
    private var pinned = 0L

    /** A frame's pin on [e] taken or given back. */
    private fun pin(e: Entry, by: Int) {
        val before = e.pins
        e.pins += by
        if (before == 0 && e.pins > 0) pinned += e.bytes else if (before > 0 && e.pins == 0) pinned -= e.bytes
    }

    /**
     * There is room for another [bytes] next to what the frames being drawn hold. A frame of many
     * copies (a depth cut into slices) asks for more than the budget in one go, and nothing of it can
     * be freed before it is drawn: the rest of it is drawn without keeping it.
     */
    @Synchronized
    fun fits(bytes: Long): Boolean = pinned + bytes <= cap

    @Volatile var budget = 256L shl 20
        private set
    /** Off when keeping layers failed (no [android.graphics.HardwareBufferRenderer] before Android 14, or an error). */
    @Volatile var broken = android.os.Build.VERSION.SDK_INT < 34
    private var hits = 0L
    private var misses = 0L
    /** Since the start (for the performance overlay); [hits] / [misses] are per log line. */
    private var allHits = 0L
    private var allMisses = 0L

    /** What the cache holds now, its budget (bytes), its hits and misses so far, and its layer count. */
    class Stats(val used: Long, val budget: Long, val hits: Long, val misses: Long, val layers: Int)

    @Synchronized
    fun stats() = Stats(used, budget, allHits, allMisses, map.size)

    /**
     * While an export renders: the preview's layers are let go (the export needs the memory) and
     * at most [EXPORT_BYTES] are kept, for the export's own layers (elements that look the same in
     * many frames are drawn once).
     */
    @Volatile var paused = false
        set(v) { field = v; if (v) clear() }

    private const val EXPORT_BYTES = 192L shl 20

    /** What may be held now: [budget], or less while an export renders ([paused]). */
    private val cap: Long get() = if (paused) minOf(budget, EXPORT_BYTES) else budget

    val available: Boolean get() = !broken && GpuFx.available

    /** The layer kept for [key], pinned for the frame being drawn ([pins]); null = not kept. */
    @Synchronized
    fun get(key: String, pins: MutableList<Entry>): Entry? {
        val e = map[key]
        if (e == null) { misses++; allMisses++; return null }
        hits++; allHits++
        pin(e, 1)
        pins += e
        return e
    }

    /** Like [get], for looking whether one of several is kept: not finding it is no miss. */
    @Synchronized
    fun find(key: String, pins: MutableList<Entry>): Entry? = if (key in map) get(key, pins) else null

    /** Some layer of element [id] alone is kept (so that it is worth making keys to look for). */
    @Synchronized
    fun holds(id: String): Boolean = map.values.any { it.owners.size == 1 && id in it.owners }

    /**
     * Layer keys asked for once and not kept (most recent last). Guarded by `this`. A layer is
     * only kept when it is asked for again ([admit]): many are drawn once (a moment of an animated
     * element whose finished frame the preview keeps anyway) and keeping them cost a read back
     * every frame and filled the GPU's memory, which slowed every frame down the longer the editor
     * ran.
     */
    private val seen = object : LinkedHashMap<String, Unit>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Unit>?) = size > 4096
    }

    /** True = keep the layer of [key] now (asked for before); false = noted, draw it without keeping it. */
    @Synchronized
    fun admit(key: String): Boolean {
        if (seen.remove(key) != null) return true
        seen[key] = Unit
        return false
    }

    /** Keeps [e] (pinned for the frame being drawn), dropping old layers beyond the budget. */
    @Synchronized
    fun put(e: Entry, pins: MutableList<Entry>) {
        map.remove(e.key)?.let { drop(it) }
        map[e.key] = e
        used += e.bytes
        pin(e, 1)
        pins += e
        trimTo(cap)
        trimCount()
    }

    /**
     * At most [MAX_LAYERS] layers, however small: each is a GPU buffer the process maps (several
     * mappings each), and a process has only about 65 000 mappings; thousands of small kept layers
     * (well within the memory budget) used them up and the app crashed. Least recently used first,
     * those protected for the element being edited last.
     */
    private fun trimCount() {
        if (map.size <= MAX_LAYERS) return
        val focus = LayerHistory.focus
        for (pass in 0..1) {
            val it = map.values.iterator()
            while (map.size > MAX_LAYERS && it.hasNext()) {
                val e = it.next()
                if (pass == 0 && focus != null && e.protectFor == focus) continue
                it.remove()
                drop(e)
            }
        }
    }

    /** The most layers kept at once (see [trimCount]). */
    const val MAX_LAYERS = 600

    /** A frame is drawn: its layers may be freed again. */
    @Synchronized
    fun release(pins: MutableList<Entry>) {
        for (e in pins) {
            pin(e, -1)
            if (e.dropped && e.pins == 0) free(e)
        }
        pins.clear()
    }

    /**
     * Lets go of the least recently used layers until at most [bytes] are held: first those not
     * protected for the element being edited ([Entry.protectFor]), then, if still needed, those.
     */
    @Synchronized
    fun trimTo(bytes: Long) {
        if (used <= bytes) return
        if (ramSaver) { trimCheapest(bytes); return }
        val focus = LayerHistory.focus
        if (focus != null) {
            val it = map.values.iterator()
            while (used > bytes && it.hasNext()) {
                val e = it.next()
                if (e.protectFor == focus) continue
                it.remove()
                drop(e)
            }
        }
        val it = map.values.iterator()
        while (used > bytes && it.hasNext()) {
            val e = it.next()
            it.remove()
            drop(e)
        }
    }

    fun clear() { trimTo(0); seen.clear() }

    /**
     * Frees at once every kept layer drawn from an element that is no longer in the document
     * ([ids]: the elements there are now): a deleted element's layers are never used again.
     * (Hidden elements stay in the document and keep theirs.)
     */
    @Synchronized
    fun dropOwner(id: String) {
        val it = map.values.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (id in e.owners) { it.remove(); drop(e) }
        }
    }

    /** See [dropOwner]; [ids] = the elements in the document now. */
    @Synchronized
    fun dropMissing(ids: Set<String>) {
        val it = map.values.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (e.owners.isNotEmpty() && !ids.containsAll(e.owners)) { it.remove(); drop(e) }
        }
    }

    /**
     * RAM saver: drops the layers that save the least drawing time per byte first (those protected
     * for the element being edited last), until at most [bytes] are held.
     */
    private fun trimCheapest(bytes: Long) {
        val focus = LayerHistory.focus
        val order = map.values.sortedWith(
            compareBy<Entry>({ focus != null && it.protectFor == focus }, { it.costNs.toDouble() / it.bytes }),
        )
        for (e in order) {
            if (used <= bytes) break
            map.remove(e.key)
            drop(e)
        }
    }

    private fun drop(e: Entry) {
        used -= e.bytes
        e.dropped = true
        if (e.pins == 0) free(e)
    }

    private fun free(e: Entry) {
        runCatching { e.bitmap.recycle() }
        runCatching { e.buffer.close() }
    }

    @Volatile private var lastCheck = 0L

    /** Sets the budget from the free memory (at most every 2 s). */
    fun updateBudget(context: Context) {
        val now = System.currentTimeMillis()
        if (now - lastCheck < 2000) return
        lastCheck = now
        val am = context.getSystemService(ActivityManager::class.java) ?: return
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val held = synchronized(this) { used }
        // (the layers a frame draws and does not keep need room too)
        val headroom = mi.availMem - mi.threshold + held - NodePool.PIECE_BYTES
        val b = (headroom / 4 * 3).coerceIn(MIN_BYTES, limit.coerceAtLeast(MIN_BYTES))
        val (h, m) = synchronized(this) { (hits to misses).also { hits = 0; misses = 0 } }
        if (b != budget || h + m > 0) {
            Log.d(TAG, "layer cache %d / %d MB, %d layers (free %d MB), hits %d misses %d".format(held shr 20, b shr 20, map.size, mi.availMem shr 20, h, m))
        }
        budget = b
        if (mi.lowMemory) trimTo(held / 2) else trimTo(cap)
    }

    /** Lets go when Android runs short of memory (register on the application context). */
    val callbacks = object : ComponentCallbacks2 {
        @Suppress("DEPRECATION")
        override fun onTrimMemory(level: Int) {
            if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) ScratchPool.clear()
            when {
                level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> { clear(); com.subspace.stickerlab.art.ArtPictures.clear() }
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> { clear(); com.subspace.stickerlab.art.ArtPictures.clear() }
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> synchronized(this@LayerCache) { trimTo(used / 2) }
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE -> synchronized(this@LayerCache) { trimTo(used * 3 / 4) }
            }
            lastCheck = 0L
        }
        override fun onConfigurationChanged(newConfig: Configuration) {}
        @Deprecated("Deprecated in Java")
        override fun onLowMemory() { ScratchPool.clear(); clear() }
    }

    /** Why keeping layers was switched off this session ([failed]); null = it was not. */
    @Volatile var failReason: String? = null
        private set

    /** Try keeping layers again after a failure (not on Android < 14, which cannot). */
    fun rearm() {
        if (failReason == null) return
        failReason = null; broken = android.os.Build.VERSION.SDK_INT < 34
    }

    fun failed(t: Throwable) {
        if (broken) return
        broken = true
        failReason = "${t.javaClass.simpleName}: ${t.message}".take(80)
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
    /** Changed this recently = being edited right now (a slider dragged): its layer is not worth keeping. */
    const val ACTIVE_MS = 400L

    private class Track(var sig: Long, var changed: Long, var edits: Double, var el: Element?, var hot: String? = null)

    /** Guarded by `this`. */
    private val tracks = HashMap<String, Track>()

    /**
     * The element being edited (the editor's selection): it is never bundled (an edit would redraw
     * its whole bundle), the effect its last edit changed stays split off for as long as it is
     * selected ([hotEffect], no time limit), and the layers of the effects before that one go last
     * when the [LayerCache] needs room.
     */
    @Volatile var focus: String? = null

    /**
     * Settings: while an element is edited, all the others are combined into kept runs below and
     * above it, so a change redraws only it and puts the runs back together.
     */
    @Volatile var combineAround: Boolean = true

    /**
     * An effect added to an element is drawn onto the layer kept from before (its finished layer,
     * or the start of its effect stack); off = the effects below it are drawn again (to compare).
     */
    @Volatile var ontoKept: Boolean = true

    private fun now() = System.nanoTime() / 1_000_000

    /**
     * Notes element [id] as [sig] (what its layer and the way it is put into the frame depend on);
     * true = unchanged long enough to be bundled. An element seen for the first time counts as
     * just changed (a new element is usually edited next). [el] = the element as edited, to find
     * which of its effects an edit changed ([hotEffect]).
     */
    @Synchronized
    fun settled(id: String, sig: Long, at: Long = now(), el: Element? = null): Boolean {
        val tr = tracks[id] ?: Track(sig, at, 1.0, el).also { tracks[id] = it }
        if (tr.sig != sig) {
            tr.edits = tr.edits * Math.pow(0.5, (at - tr.changed) / HALF_LIFE_MS) + 1.0
            tr.sig = sig
            tr.changed = at
            val old = tr.el
            tr.hot = if (old != null && el != null && old !== el) firstChangedEffect(old, el) else null
            tr.el = el
        }
        if (id == focus) return false
        val wait = (SETTLE_MS * tr.edits).toLong().coerceIn(SETTLE_MS, MAX_SETTLE_MS)
        return at - tr.changed >= wait
    }

    /**
     * The effect of [id] its last edit changed (an effect id, "adjust" for the color adjustment),
     * while it is being worked on: as long as it is the [focus], else when changed within
     * [MAX_SETTLE_MS]; null = none, or the edit changed more than one effect's settings (its
     * picture, motion, place…).
     */
    @Synchronized
    fun hotEffect(id: String, at: Long = now()): String? = tracks[id]?.takeIf { id == focus || at - it.changed < MAX_SETTLE_MS }?.hot

    /** True while [id] is being changed right now (within [ACTIVE_MS] of its last change). */
    @Synchronized
    fun active(id: String, at: Long = now()): Boolean = tracks[id]?.let { at - it.changed < ACTIVE_MS } == true

    /**
     * The first effect (in drawing order, the color adjustment first) that differs between [old]
     * and [new], when nothing else about the element differs; null = something else changed.
     */
    fun firstChangedEffect(old: Element, new: Element): String? {
        val none = com.subspace.stickerlab.data.ColorAdjust()
        if (old.copy(mods = emptyList(), adjust = none) != new.copy(mods = emptyList(), adjust = none)) return null
        val a = listOfNotNull(old.adjustMod()) + old.mods
        val b = listOfNotNull(new.adjustMod()) + new.mods
        for (k in b.indices) if (k >= a.size || a[k] != b[k]) return b[k].id
        return null
    }

    @Synchronized
    fun clear() { tracks.clear(); focus = null }
}

/**
 * What an element's finished layer depends on, as text (equal text = equal layer at the same loop
 * time and size): the element (with the FX Bundles that reach it), elements whose motion goes to
 * it, and every element and anchor it refers to (its parents, named anchors, the particle sprite…),
 * with what those depend on, plus its pictures. How the layer is put into the frame
 * (opacity, blend mode, the camera) is not part of it. Built once per document.
 *
 * Only the element itself and the FX Bundles whose effects it gets count with their whole look.
 * The others only lend it where they are (a parent, an anchor's element, a motion source, the
 * sprite's picture): they count without their effects ([placementOf]), so a change to the look
 * of the image that particles follow leaves the particles' kept layers in place.
 */
class ElementKeys(private val doc: AnimDoc) {
    private val bundles = Bundles(doc)
    private val anchorText: Map<String, Text> = lastAnchors?.takeIf { it.first === doc.anchors }?.second ?: doc.anchors.associate { a ->
        val t = json.encodeToString(com.subspace.stickerlab.data.Anchor.serializer(), a)
        a.id to Text(hash(t), literals(t))
    }.also { lastAnchors = doc.anchors to it }
    private val motionFrom: Map<String, List<Element>> = doc.elements
        .filter { it.motionTarget == MotionTarget.OTHER && it.motion.anyOn && it.motion.targetId != it.id && doc.element(it.motion.targetId) != null && doc.shown(it) }
        .groupBy { it.motion.targetId }
    private val allIds = (doc.elements.map { it.id } + doc.camera.id).toHashSet()
    /** (Asked for by several render threads, see [SharedWork].) */
    private val keys = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val global = "${doc.version}|${doc.motion}|${doc.color}|${doc.key}"

    /** The key of [id]'s layer (without time, size and pictures): its id and a [digest] of its text. */
    fun key(id: String): String = keys.getOrPut(id) { digest(id, build(id, null)) }

    /**
     * The key of [id]'s layer after only the effects [prefix] (the first ones of its stack, as
     * drawn: color adjustment and FX Bundle effects included, curves applied), for keeping that
     * part while a later effect is edited. Like [key], but the element's own effects are left out
     * except [prefix], so a change to a later one keeps the key.
     */
    fun prefixKey(id: String, prefix: List<com.subspace.stickerlab.data.Effect>): String {
        prefixes[id]?.let { (of, key) -> if (of == prefix) return key }
        return newPrefixKey(id, prefix).also { prefixes[id] = prefix.toList() to it }
    }

    /** The [prefixKey] made last for each element. */
    private val prefixes = java.util.concurrent.ConcurrentHashMap<String, Pair<List<com.subspace.stickerlab.data.Effect>, String>>()

    private fun newPrefixKey(id: String, prefix: List<com.subspace.stickerlab.data.Effect>): String {
        val el = doc.element(id) ?: return key(id)
        val bare = textOf(el.copy(mods = emptyList(), adjust = com.subspace.stickerlab.data.ColorAdjust()), cache = false)
        val pre = prefix.joinToString("\n") { json.encodeToString(com.subspace.stickerlab.data.Effect.serializer(), it) }
        return digest(id, build(id, Text(bare.text, bare.refs + literals(pre))) + "\nprefix\n" + hash(pre))
    }

    /**
     * The [key] element [id] would have without the effects [later] ("adjust" = the color
     * adjustment): its finished layer from before they were added is what they are drawn onto.
     * Null = not known (one of them is not the element's own but an FX Bundle's).
     */
    fun keyWithout(id: String, later: Set<String>): String? {
        val el = doc.element(id) ?: return null
        val adjust = "adjust" in later
        if (el.mods.count { it.id in later } != later.size - (if (adjust) 1 else 0)) return null
        val before = el.copy(mods = el.mods.filter { it.id !in later }, adjust = if (adjust) com.subspace.stickerlab.data.ColorAdjust() else el.adjust)
        return digest(id, build(id, textOf(before, cache = false)))
    }

    /** [id]'s key, [own] in place of its own text (null = as it is). */
    private fun build(id: String, own: Text?): String {
        val els = sortedSetOf<String>()
        /** Elements whose whole look counts (the element, the FX Bundles drawn onto it); the rest: where they are. */
        val whole = HashSet<String>()
        val anchors = sortedSetOf<String>()
        val fields = sortedSetOf<String>()
        fun text(eid: String, el: Element) = when {
            eid == id && own != null -> own
            eid in whole -> textOf(el)
            else -> placementOf(el)
        }
        fun visit(eid: String, full: Boolean) {
            if (full) { if (!whole.add(eid)) return; els.add(eid) } else if (!els.add(eid)) return
            val el = doc.element(eid) ?: return
            // cut to another element's shape: that one's whole look counts, not only where it is
            if (full) for (m in EffectReach.deep(el.mods)) m.cutElement?.let { cut -> CutShapes.elements(doc, cut, eid).forEach { visit(it.id, true) } }
            if (full) for (m in el.mods) if (com.subspace.stickerlab.data.EffectMask.used(m)) m.maskElement?.let { cut -> CutShapes.elements(doc, cut, eid).forEach { visit(it.id, true) } }
            // moved by other elements: where those are all loop long counts
            if (full) for (m in EffectReach.deep(el.mods)) if (Movers.used(m)) Movers.elements(doc, id, m).forEach { visit(it.id, false) }
            val t = text(eid, el)
            for (o in t.refs) if (o != eid && o in allIds) visit(o, false)
            for (aid in t.refs) {
                val at = anchorText[aid] ?: continue
                if (!anchors.add(aid)) continue
                doc.anchor(aid)?.elementId?.let { if (doc.element(it) != null) visit(it, false) }
                for (o in at.refs) if (o in allIds) visit(o, false)
            }
            // FX Bundle effects drawn onto the element itself count whole; onto the others only as they move pixels
            bundles.effects[eid]?.forEach { visit(it.id, eid == id) }
            bundles.motion[eid]?.forEach { visit(it.id, false) }
            motionFrom[eid]?.forEach { visit(it.id, false) }
            // the force fields and Colliders of the hierarchy that move its particles or bones
            (SceneFields.acting(doc, el) + SceneFields.colliders(doc, el) + if (full && EffectReach.deep(el.mods).any { it.on && it.p(FlowWalls.USE) > 0.5f }) SceneFields.standing(doc, el) else emptyList()).forEach { fields.add(it.id); visit(it.id, false) }
        }
        visit(id, true)
        return buildString {
            append(global).append('|').append(id).append('|')
            append(bundles.effects[id]?.joinToString(",") { it.id }).append('|')
            append(bundles.motion[id]?.joinToString(",") { it.id }).append('|')
            append(motionFrom[id]?.joinToString(",") { it.id }).append('|')
            for (e in els) {
                val t = doc.element(e)?.let { text(e, it) }
                t?.let { append(if (e in whole) 'W' else 'P').append(it.text).append('\n') }
            }
            for (a in anchors) append(anchorText[a]?.text).append('\n')
            // (which ones act, and how strongly: a field fades with its opacity)
            for (f in fields) append('F').append(f).append(doc.element(f)?.let { doc.opacityOf(it) }).append('\n')
        }
    }

    /** An element (or anchor) as text, and the strings in it (ids it refers to are among them). */
    /** An element (or anchor): the [hash] of its JSON text (the text itself is let go at once), and the strings in it. */
    private class Text(val text: String, val refs: Set<String>)

    companion object {
        /** The anchors' texts made last: a document with curves is a new one every frame, its anchors mostly the same list. */
        @Volatile private var lastAnchors: Pair<List<com.subspace.stickerlab.data.Anchor>, Map<String, Text>>? = null
        private val json = Json { encodeDefaults = true }

        private val sha = ThreadLocal.withInitial { java.security.MessageDigest.getInstance("SHA-256") }

        /**
         * A key's text (the element and everything its layer depends on, as JSON: often tens of KB)
         * as [id] and 128 bits of its SHA-256. The caches keep thousands of keys (LayerCache.seen
         * alone 4096), and as whole texts they held a few hundred MB of the Java heap.
         */
        fun digest(id: String, text: String): String = StringBuilder(id.length + 33).append(id).append('#').also { hashInto(text, it) }.toString()

        /** 128 bits of the SHA-256 of [text], as 32 hex digits. */
        fun hash(text: String): String = StringBuilder(32).also { hashInto(text, it) }.toString()

        /** Fed through a buffer kept per thread: no copy of the (often long) text is made. */
        private val feed = ThreadLocal.withInitial { ByteArray(8192) }

        private fun hashInto(text: String, out: StringBuilder) {
            val md = sha.get()!!
            val buf = feed.get()!!
            var n = 0
            for (i in text.indices) {
                val c = text[i].code
                buf[n++] = c.toByte(); buf[n++] = (c shr 8).toByte()
                if (n == buf.size) { md.update(buf, 0, n); n = 0 }
            }
            md.update(buf, 0, n)
            val h = md.digest()
            for (i in 0 until 16) {
                val b = h[i].toInt() and 0xFF
                out.append(HEX[b shr 4]).append(HEX[b and 15])
            }
        }
        private const val HEX = "0123456789abcdef"

        private val serials = WeakHashMap<Any, Long>()
        private var next = 1L

        /** A number for [o] that no other object gets (pictures in a key). */
        @Synchronized
        fun serial(o: Any?): Long = if (o == null) 0L else serials.getOrPut(o) { next++ }

        /** A key that is equal only for the same object (elements are compared by identity, not content: much cheaper). */
        private class Same(val o: Any) {
            override fun equals(other: Any?) = other is Same && other.o === o
            override fun hashCode() = System.identityHashCode(o)
        }

        /**
         * Text of elements seen lately, by object: documents after an edit share every element the
         * edit did not touch (and curves only replace the elements they drive), so only those are
         * turned into text again. Guarded by itself.
         */
        private val texts = object : LinkedHashMap<Same, Text>(256, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Same, Text>?) = size > 1024
        }

        /**
         * [el] as text, without what only matters when its layer is put into the frame (opacity, blend
         * mode, drawing order) or not at all (name). Visibility counts where it matters: hidden FX
         * Bundles and motion sources are left out of the lists in the key.
         */
        private fun textOf(el: Element, cache: Boolean = true): Text {
            if (cache) synchronized(texts) { texts[Same(el)] }?.let { return it }
            val plain = el.copy(
                name = "", visible = true, blend = com.subspace.stickerlab.data.ElementBlend.NORMAL,
                transform = el.transform.copy(opacity = 1f), zOffset = 0, behindParent = false,
                // a drawing can hold megabytes of pixels: named instead of written out
                art = el.art?.let { com.subspace.stickerlab.art.ArtDoc(x = serial(it).toFloat()) },
            )
            val t = json.encodeToString(Element.serializer(), plain)
            val text = Text(hash(t), literals(t))
            if (cache) synchronized(texts) { texts[Same(el)] = text }
            return text
        }

        /** Placement texts of elements seen lately, by object ([placementOf]). Guarded by itself. */
        private val placements = object : LinkedHashMap<Same, Text>(256, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Same, Text>?) = size > 1024
        }

        /**
         * Effects that move pixels, and so where an anchor stuck onto the element ends up
         * ([SceneEval.stick]): the only effects of another element a layer can depend on.
         */
        private val MOVING = setOf(
            com.subspace.stickerlab.data.EffectType.BEND, com.subspace.stickerlab.data.EffectType.FISHEYE,
            com.subspace.stickerlab.data.EffectType.TWIRL, com.subspace.stickerlab.data.EffectType.RIPPLE,
            com.subspace.stickerlab.data.EffectType.WAVE,
        )

        /**
         * [el] as another element's layer sees it: where it is and what its picture is, without
         * its look (effects that do not move pixels, the color adjustment).
         */
        private fun placementOf(el: Element): Text {
            synchronized(placements) { placements[Same(el)] }?.let { return it }
            val text = textOf(
                el.copy(mods = el.mods.filter { it.on && it.type in MOVING }, adjust = com.subspace.stickerlab.data.ColorAdjust()),
                cache = false,
            )
            synchronized(placements) { placements[Same(el)] = text }
            return text
        }

        /**
         * Every string in the JSON text [t] (ids are found among them, as `"id"` in the text), as
         * written (escapes kept). A plain scan: the regex it replaces took ~6 ms per element on a
         * phone, paid for every changed element on every frame of a drag.
         */
        fun literals(t: String): Set<String> {
            val out = HashSet<String>()
            val n = t.length
            var i = 0
            while (i < n) {
                if (t[i] != '"') { i++; continue }
                var j = i + 1
                while (j < n && t[j] != '"') { if (t[j] == '\\') j++; j++ }
                if (j >= n) break
                out += t.substring(i + 1, j)
                i = j + 1
            }
            return out
        }
    }
}
