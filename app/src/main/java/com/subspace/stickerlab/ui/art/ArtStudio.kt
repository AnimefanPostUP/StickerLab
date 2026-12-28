package com.subspace.stickerlab.ui.art

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.subspace.stickerlab.art.ArtDoc
import com.subspace.stickerlab.art.ArtKind
import com.subspace.stickerlab.art.ArtNode
import com.subspace.stickerlab.art.ArtPatch
import com.subspace.stickerlab.art.ArtPixelSource
import com.subspace.stickerlab.art.ArtPixelStore
import com.subspace.stickerlab.art.ArtPixels
import com.subspace.stickerlab.art.ArtRenderer
import com.subspace.stickerlab.art.ArtTree
import com.subspace.stickerlab.art.ArtView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * The open drawing of the Texture Editor: its document, tools, undo and the picture on screen. It
 * knows nothing of the scene: [open] hands it a drawing, [save] hands the drawing back.
 *
 * Everything that touches pixels or the undo steps runs on one worker ([work]), in the order it was
 * asked for; the document itself is changed from anywhere ([edit]). What the tools do is in the
 * files beside this one: ArtStudioParts (the hierarchy), ArtStudioPaint (pixels, selections) and
 * ArtStudioVector (moving, shapes, paths).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ArtStudio : ViewModel(), ArtPixelSource {
    internal val state = MutableStateFlow(ArtUi())
    val ui: StateFlow<ArtUi> = state.asStateFlow()
    private val _frame = MutableStateFlow<ImageBitmap?>(null)
    /** The drawing as it looks now. */
    val frame: StateFlow<ImageBitmap?> = _frame.asStateFlow()

    private val worker = Dispatchers.Default.limitedParallelism(1)
    private val renderer = ArtRenderer(pixels = this)
    private val redraw = Channel<Unit>(Channel.CONFLATED)
    private var playJob: Job? = null

    /** Which drawing is open (an element's id); null = none. */
    var openKey: String? = null
        private set
    private var loop = 2f

    /** What the finger is doing right now ([ArtGesture]). */
    internal var gesture: ArtGesture? = null

    init {
        viewModelScope.launch(worker) {
            // three pictures in turn: the one on screen may still be read while the next is drawn
            val buffers = arrayOfNulls<Bitmap>(3)
            var n = 0
            for (x in redraw) {
                val u = state.value
                if (openKey == null) continue
                val live = painting?.let { setOf(it) } ?: emptySet()
                val shot = ArtRenderer.Shot(u.detail, u.time, live = live, maxFx = MAX_FX, moves = u.playing && ArtView.moves(u.doc.parallax))
                n = (n + 1) % buffers.size
                val b = runCatching { renderer.render(u.doc, shot, buffers[n]) }.getOrNull() ?: continue
                buffers[n] = b
                _frame.value = b.asImageBitmap()
            }
        }
    }

    // ---- opening and handing back ------------------------------------------------------------

    /** Opens [doc] under [key] (nothing happens when it is open already: the screen was turned). [seconds] = the loop's length. */
    fun open(key: String, doc: ArtDoc, seconds: Float) {
        loop = seconds.coerceAtLeast(0.2f)
        if (openKey == key) return
        openKey = key
        work {
            undos.clear(); redos.clear(); patchBytes = 0; working.clear(); encoded.clear(); renderer.clear()
            saved = doc
            committed = doc
            state.update { u -> ArtUi(brushes = u.brushes, color = u.color, color2 = u.color2, style = u.style, detail = u.detail, doc = doc, selected = doc.nodes.lastOrNull()?.id) }
            draw()
        }
    }

    /** Gives the drawing as it is now, pixels included, to [onSaved] (on the main thread; null = nothing changed since the last time). */
    fun save(onSaved: (ArtDoc?) -> Unit) {
        endGesture()
        work {
            commitNow()
            val now = state.value.doc
            val out = if (now === saved) null else withPictures(now)
            if (out != null) saved = now
            viewModelScope.launch(Dispatchers.Main.immediate) { onSaved(out) }
        }
    }

    fun close() {
        setPlaying(false)
        openKey = null
        work { undos.clear(); redos.clear(); patchBytes = 0; working.clear(); encoded.clear(); renderer.clear(); _frame.value = null }
    }

    private var saved: ArtDoc? = null
    /** Pictures written as text already, by [ArtPixels.rev] (a large layer takes a moment to write). */
    private val encoded = HashMap<String, String>()

    private fun withPictures(doc: ArtDoc): ArtDoc {
        fun p(p: ArtPixels): ArtPixels {
            if (p.png.isNotEmpty()) return p
            val b = working[p.rev] ?: return p
            return p.copy(png = encoded.getOrPut(p.rev) { ArtPixelStore.encode(b) })
        }
        fun n(n: ArtNode): ArtNode {
            val kids = n.children.map(::n)
            return n.copy(children = kids, pixels = n.pixels?.let(::p), mask = n.mask?.let { it.copy(pixels = p(it.pixels)) })
        }
        return doc.copy(nodes = doc.nodes.map(::n))
    }

    // ---- the worker, the document and its undo steps -----------------------------------------

    internal fun work(f: () -> Unit) { viewModelScope.launch(worker) { f() } }

    /** Asks for a new picture (several asked for in a row become one). */
    fun draw() { redraw.trySend(Unit) }

    internal fun set(f: (ArtUi) -> ArtUi) = state.update(f)
    val doc: ArtDoc get() = state.value.doc
    val selected: ArtNode? get() = state.value.let { ArtTree.find(it.doc, it.selected) }

    /** Changes the document; [live] = more of the same change follows (a slider, a drag): [commit] ends it. */
    fun edit(live: Boolean = false, f: (ArtDoc) -> ArtDoc) {
        state.update { it.copy(doc = f(it.doc)) }
        draw()
        if (!live) commit()
    }

    /** Changes part [id] (default: the selected one). */
    fun editNode(id: String? = state.value.selected, live: Boolean = false, f: (ArtNode) -> ArtNode) {
        if (id != null) edit(live) { ArtTree.update(it, id, f) }
    }

    /** One undo step for everything changed since the last one. */
    fun commit() = work { commitNow() }

    /** A pixel change of an undo step: the picture [rev] became [next]. */
    internal class Painted(val rev: String, val next: String, val patch: ArtPatch)
    private class Step(val before: ArtDoc, val after: ArtDoc, val painted: Painted?) {
        val bytes get() = painted?.patch?.bytes?.toLong() ?: 0L
    }

    private var committed = ArtDoc()
    private val undos = ArrayList<Step>()
    private val redos = ArrayList<Step>()
    private var patchBytes = 0L

    /** (On the worker.) */
    internal fun commitNow(painted: Painted? = null) {
        val now = state.value.doc
        if (now === committed || (painted == null && now == committed)) return
        redos.forEach { patchBytes -= it.bytes }
        redos.clear()
        undos += Step(committed, now, painted).also { patchBytes += it.bytes }
        committed = now
        while (undos.size > MAX_STEPS || (patchBytes > MAX_PATCHES && undos.size > 1)) patchBytes -= undos.removeAt(0).bytes
        forget()
        publish()
    }

    private fun publish() = state.update { it.copy(canUndo = undos.isNotEmpty(), canRedo = redos.isNotEmpty()) }

    fun undo() { endGesture(); work { commitNow(); go(undos, redos, true) } }
    fun redo() { endGesture(); work { commitNow(); go(redos, undos, false) } }

    private fun go(from: ArrayList<Step>, to: ArrayList<Step>, back: Boolean) {
        val s = from.removeLastOrNull() ?: return
        s.painted?.let { p ->
            val (old, new) = if (back) p.next to p.rev else p.rev to p.next
            working.remove(old)?.let { b -> if (back) p.patch.undo(b) else p.patch.redo(b); working[new] = b }
        }
        to += s
        committed = if (back) s.before else s.after
        state.update { u ->
            // a part that is gone again cannot stay selected
            u.copy(doc = committed, selected = u.selected?.takeIf { ArtTree.find(committed, it) != null } ?: committed.nodes.lastOrNull()?.id, onMask = false, point = null, pen = null)
        }
        publish()
        draw()
    }

    // ---- pixels ------------------------------------------------------------------------------

    /** Pictures changed (or made) here, by the [ArtPixels.rev] they hold now. The one place they are drawn into is the worker. */
    internal val working = ConcurrentHashMap<String, Bitmap>()

    /** The part being painted on (its kept pictures are out of date until the stroke ends). */
    @Volatile internal var painting: String? = null

    override fun bitmap(p: ArtPixels): Bitmap? = working[p.rev] ?: ArtPixelStore.bitmap(p)

    /** The picture of [p] to draw into: made or copied when it is first needed. (On the worker.) */
    internal fun writable(p: ArtPixels): Bitmap = working.getOrPut(p.rev) {
        ArtPixelStore.bitmap(p)?.copy(Bitmap.Config.ARGB_8888, true) ?: Bitmap.createBitmap(p.w, p.h, Bitmap.Config.ARGB_8888)
    }

    /** Lets go of pictures no undo step can bring back. */
    private fun forget() {
        if (working.isEmpty()) return
        val used = HashSet<String>()
        fun note(d: ArtDoc) = ArtTree.all(d.nodes).forEach { n -> n.pixels?.let { used += it.rev }; n.mask?.let { used += it.pixels.rev } }
        note(state.value.doc); note(committed)
        for (s in undos + redos) { note(s.before); note(s.after) }
        working.keys.retainAll(used)
        encoded.keys.retainAll(used)
    }

    // ---- what the screen shows ---------------------------------------------------------------

    /** Output pixels per art unit wanted by the view (in steps, so a pinch does not redraw everything for every bit). */
    fun setDetail(scale: Float) {
        val u = state.value
        val most = MAX_EDGE / u.doc.long.toFloat()
        val s = (kotlin.math.ceil(scale * 4f) / 4f).coerceIn(0.5f, 2f).coerceAtMost(most.coerceAtLeast(0.5f))
        if (s != u.detail) { state.update { it.copy(detail = s) }; draw() }
    }

    fun setPlaying(on: Boolean) {
        playJob?.cancel()
        state.update { it.copy(playing = on, time = if (on) it.time else 0f) }
        if (!on) { draw(); return }
        playJob = viewModelScope.launch {
            val start = System.nanoTime()
            while (true) {
                // (whole steps, so the pictures of the first round serve the next ones)
                val steps = (loop * 20).toInt().coerceIn(4, 120)
                val at = ((System.nanoTime() - start) / 1e9 / loop % 1.0 * steps).toInt() / steps.toFloat()
                if (at != state.value.time) { state.update { it.copy(time = at) }; draw() }
                delay(16)
            }
        }
    }

    fun say(text: String) = state.update { it.copy(message = text) }
    fun said() = state.update { it.copy(message = null) }

    fun setTool(t: ArtTool) {
        endGesture()
        state.update {
            it.copy(tool = t, pen = null, point = if (t == ArtTool.POINTS) it.point else null, onMask = it.onMask && t.paints)
        }
    }

    fun select(id: String?) {
        endGesture()
        state.update { if (it.selected == id) it else it.copy(selected = id, onMask = false, point = null, pen = null) }
    }

    /** Ends what the finger is doing (another tool, undo, closing). */
    internal fun endGesture() { gesture?.let { it.cancel(this); gesture = null } }

    companion object {
        private const val MAX_STEPS = 80
        private const val MAX_PATCHES = 96L * 1024 * 1024
        private const val MAX_FX = 720
        private const val MAX_EDGE = 2048
    }
}

/** A new pixel layer covering the canvas of [d]. */
internal fun canvasPixels(d: ArtDoc) = ArtPixels(d.x, d.y, d.w, d.h)

/** The kinds that can be painted on. */
internal val ArtNode.paintable get() = kind == ArtKind.PIXELS
