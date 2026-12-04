package com.subspace.stickerlab.ui.editor

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.subspace.stickerlab.anim.FrameRenderer
import com.subspace.stickerlab.anim.GifExport
import com.subspace.stickerlab.anim.PreparedSticker
import com.subspace.stickerlab.anim.StickerPrep
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.AppPrefs
import com.subspace.stickerlab.data.KeySettings
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.data.Preset
import com.subspace.stickerlab.data.PresetRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.max

data class EditorUi(
    val loaded: Boolean = false,
    val doc: AnimDoc = AnimDoc(),
    val title: String = "",
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val exporting: Boolean = false,
    val progress: Float = 0f,
    /** Last saved GIF (gallery), for the share button. */
    val exportedUri: Uri? = null,
    /** A finished GIF waiting to be handed to the share sheet. */
    val shareUri: Uri? = null,
    val message: String? = null,
)

/**
 * Editor state: the animation document with undo / redo, the live preview (frames rendered on
 * demand on one background thread and cached until the document changes), preset thumbnails
 * and GIF export.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EditorViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    val appPrefs = AppPrefs.get(app)
    val presetRepo = PresetRepository(app)

    private val _ui = MutableStateFlow(EditorUi())
    val ui: StateFlow<EditorUi> = _ui.asStateFlow()

    private val _frame = MutableStateFlow<ImageBitmap?>(null)
    /** The preview frame on screen. */
    val frame: StateFlow<ImageBitmap?> = _frame.asStateFlow()
    private val _index = MutableStateFlow(0)
    val index: StateFlow<Int> = _index.asStateFlow()
    private val _playing = MutableStateFlow(true)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()
    private val _sourceImage = MutableStateFlow<ImageBitmap?>(null)
    /** The sticker as imported (shown while picking a key color). */
    val sourceImage: StateFlow<ImageBitmap?> = _sourceImage.asStateFlow()
    private val _thumbs = MutableStateFlow<Map<Preset, List<ImageBitmap>>>(emptyMap())
    val thumbs: StateFlow<Map<Preset, List<ImageBitmap>>> = _thumbs.asStateFlow()

    private var dir: File? = null
    private var source: Bitmap? = null
    private var previewSource: Bitmap? = null
    private val history = ArrayList<AnimDoc>()
    private var historyPos = -1

    // preview rendering: one thread, so the renderer's bitmaps are never shared
    private val renderThread = Dispatchers.Default.limitedParallelism(1)
    private val renderer = FrameRenderer(PREVIEW)
    private var prepared: Pair<KeySettings, PreparedSticker>? = null
    private var cacheDoc: AnimDoc? = null
    private var cache: Array<ImageBitmap?> = emptyArray()
    private var loop: Job? = null
    private var saveJob: Job? = null
    private var exportJob: Job? = null
    private var thumbJob: Job? = null

    fun load(id: String) {
        if (dir != null) return
        val d = LabStore.dir(ctx, id)
        dir = d
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching { Triple(LabStore.loadSticker(d), LabStore.loadDoc(d), LabStore.meta(d)) }
            }
            r.onSuccess { (bmp, doc, meta) ->
                source = bmp
                val pv = StickerPrep.scaleTo(bmp, (PREVIEW * 1.25f).toInt())
                previewSource = pv
                _sourceImage.value = pv.asImageBitmap()
                history.clear(); history += doc; historyPos = 0
                _ui.update { it.copy(loaded = true, doc = doc, title = meta.title) }
                startLoop()
            }.onFailure { e -> _ui.update { it.copy(message = "Could not open: ${e.message}") } }
        }
    }

    // ---- editing --------------------------------------------------------------------------

    /** Live change (while dragging): no undo step yet. */
    fun update(f: (AnimDoc) -> AnimDoc) {
        _ui.update { it.copy(doc = f(it.doc)) }
    }

    /** Ends a change: one undo step (if anything changed) and an autosave. */
    fun commit() {
        val doc = _ui.value.doc
        if (historyPos >= 0 && history[historyPos] == doc) return
        while (history.size > historyPos + 1) history.removeAt(history.lastIndex)
        history += doc
        if (history.size > MAX_HISTORY) history.removeAt(0)
        historyPos = history.lastIndex
        publishHistory()
        scheduleSave()
    }

    fun edit(f: (AnimDoc) -> AnimDoc) { update(f); commit() }

    fun undo() {
        if (historyPos <= 0) return
        historyPos--
        _ui.update { it.copy(doc = history[historyPos]) }
        publishHistory(); scheduleSave()
    }

    fun redo() {
        if (historyPos >= history.lastIndex) return
        historyPos++
        _ui.update { it.copy(doc = history[historyPos]) }
        publishHistory(); scheduleSave()
    }

    private fun publishHistory() =
        _ui.update { it.copy(canUndo = historyPos > 0, canRedo = historyPos < history.lastIndex) }

    fun applyPreset(p: Preset) = edit { it.withLook(p.doc) }
    fun savePreset(name: String) = presetRepo.save(name, _ui.value.doc)
    fun deletePreset(p: Preset) = presetRepo.delete(p.name)

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(600)
            withContext(Dispatchers.IO) { saveNow() }
        }
    }

    private fun saveNow() {
        val d = dir ?: return
        val doc = _ui.value.doc
        runCatching { LabStore.saveDoc(d, doc) }
        // thumbnail for the home screen: the first frame (own renderer: not on the preview thread)
        val src = previewSource ?: return
        runCatching {
            val r = FrameRenderer(THUMB)
            val p = StickerPrep.prepare(src, THUMB, doc.key)
            LabStore.saveThumb(d, r.render(p, doc, frameForThumb(doc), doc.output.frames))
        }
    }

    /** A frame that shows the effect (frame 0 is often the plain rest position). */
    private fun frameForThumb(doc: AnimDoc) = doc.output.frames / 4

    // ---- playback -------------------------------------------------------------------------

    fun setPlaying(on: Boolean) { _playing.value = on }

    fun seek(i: Int) {
        _playing.value = false
        _index.value = i.coerceIn(0, _ui.value.doc.output.frames - 1)
    }

    /** Ticks at the GIF's frame rate; renders the frame due (cached while the document is unchanged). */
    private fun startLoop() {
        loop?.cancel()
        loop = viewModelScope.launch {
            var shownDoc: AnimDoc? = null
            var shownIndex = -1
            while (isActive) {
                val start = System.nanoTime()
                val doc = _ui.value.doc
                val frames = doc.output.frames.coerceAtLeast(1)
                if (_index.value >= frames) _index.value = 0
                if (_playing.value && shownIndex >= 0 && shownDoc != null) {
                    _index.value = (_index.value + 1) % frames
                }
                val i = _index.value
                if (doc != shownDoc || i != shownIndex) {
                    val img = withContext(renderThread) { frameAt(doc, i) }
                    if (img != null) _frame.value = img
                    shownDoc = doc; shownIndex = i
                }
                val frameMs = if (_playing.value) doc.output.delayCs * 10L else 30L
                val spent = (System.nanoTime() - start) / 1_000_000
                delay(max(4L, frameMs - spent))
            }
        }
    }

    private fun frameAt(doc: AnimDoc, i: Int): ImageBitmap? {
        val src = previewSource ?: return null
        if (doc != cacheDoc) {
            cacheDoc = doc
            // cache only what fits comfortably (~64 MB); long animations render live
            val bytes = doc.output.frames.toLong() * PREVIEW * PREVIEW * 4
            cache = if (bytes <= 64L shl 20) arrayOfNulls(doc.output.frames) else emptyArray()
        }
        cache.getOrNull(i)?.let { return it }
        val p = prepared?.takeIf { it.first == doc.key }?.second
            ?: StickerPrep.prepare(src, (PREVIEW * 1.25f).toInt(), doc.key).also { prepared = doc.key to it }
        val img = renderer.render(p, doc, i, doc.output.frames).asImageBitmap()
        if (i < cache.size) cache[i] = img
        return img
    }

    // ---- preset thumbnails ----------------------------------------------------------------

    /** Animated thumbnails of [presets] with this sticker (built once per preset list). */
    fun requestThumbs(presets: List<Preset>) {
        val src = previewSource ?: return
        if (presets.all { it in _thumbs.value }) return
        if (thumbJob?.isActive == true) return
        thumbJob = viewModelScope.launch(Dispatchers.Default) {
            val r = FrameRenderer(THUMB)
            val have = _thumbs.value.filterKeys { it in presets }.toMutableMap()
            val base = _ui.value.doc
            for (p in presets) {
                if (p in have) continue
                val doc = base.withLook(p.doc)
                val prep = StickerPrep.prepare(src, THUMB, doc.key)
                have[p] = List(THUMB_FRAMES) { i -> r.render(prep, doc, i, THUMB_FRAMES).asImageBitmap() }
                _thumbs.value = have.toMap()
            }
        }
    }

    // ---- export ---------------------------------------------------------------------------

    /** Renders the GIF; [share] = hand it to the share sheet, else save it to the gallery. */
    fun export(share: Boolean) {
        val src = source ?: return
        if (_ui.value.exporting) return
        val doc = _ui.value.doc
        val name = GifExport.fileName(_ui.value.title)
        _ui.update { it.copy(exporting = true, progress = 0f) }
        exportJob = viewModelScope.launch {
            val r = withContext(Dispatchers.Default) {
                runCatching {
                    val f = GifExport.shareFile(ctx, name)
                    GifExport.write(src, doc, f) { p -> _ui.update { it.copy(progress = p) } }
                    if (share) GifExport.shareUri(ctx, f) to f else GifExport.saveToGallery(ctx, f, name) to f
                }
            }
            r.onSuccess { (uri, f) ->
                val kb = f.length() / 1024
                _ui.update {
                    if (share) it.copy(exporting = false, shareUri = uri)
                    else it.copy(exporting = false, exportedUri = uri, message = "GIF saved to Pictures/StickerLab ($kb KB)")
                }
            }.onFailure { e ->
                val msg = if (e is CancellationException) "Cancelled" else "Saving failed: ${e.message}"
                _ui.update { it.copy(exporting = false, message = msg) }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        _ui.update { it.copy(exporting = false) }
    }

    fun clearShare() = _ui.update { it.copy(shareUri = null) }
    fun clearMessage() = _ui.update { it.copy(message = null) }
    fun showMessage(m: String) = _ui.update { it.copy(message = m) }

    /** Color of the imported sticker at normalized ([nx], [ny]). */
    fun sampleColor(nx: Float, ny: Float): Int? = previewSource?.let { StickerPrep.sample(it, nx, ny) }

    override fun onCleared() {
        saveJob?.cancel()
        if (historyPos >= 0) {
            // last changes: written even though the screen is gone
            kotlinx.coroutines.runBlocking(NonCancellable + Dispatchers.IO) { saveNow() }
        }
    }

    companion object {
        /** Preview frame edge (px). */
        const val PREVIEW = 400
        const val THUMB = 128
        const val THUMB_FRAMES = 12
        const val MAX_HISTORY = 100
    }
}
