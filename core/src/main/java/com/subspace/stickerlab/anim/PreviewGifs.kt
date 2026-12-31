package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.util.Log
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.gif.GifEncoder
import com.subspace.stickerlab.gif.Quantizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil
import kotlin.math.max

/**
 * Small animated previews of the projects for the home screen ([LabStore.PREVIEW_GIF], [EDGE]²):
 * the whole loop, drawn as the editor draws it (its size, on the GPU: some effects run only there, or look
 * another way without) and made smaller, one project at a time in the background; with it the still picture
 * ([LabStore.THUMB]). They outlive the editor, so leaving it right after an edit still ends
 * with an up-to-date preview.
 */
@OptIn(ExperimentalCoroutinesApi::class)
object PreviewGifs {
    const val EDGE = 200
    /** What the frames are drawn at (the editor's preview) before they are made smaller; without a GPU at [EDGE]. */
    private const val DRAWN = 400
    /** Longer loops keep every n-th frame (with a longer delay), so the file stays small. */
    const val MAX_FRAMES = 48
    private const val TAG = "StickerLab"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    /** A pending or running job and the time of the document it draws. */
    private class Making(val job: Job, val docTime: Long)
    /** Pending or running jobs by project folder (guarded by `this`). */
    private val jobs = HashMap<String, Making>()
    /** Projects whose preview failed: the time of the document it failed for and how often. Not tried more than [TRIES] times until it changes (guarded by `this`). */
    private val failed = HashMap<String, Pair<Long, Int>>()
    private const val TRIES = 3
    /** How many previews were written, by project folder (guarded by `this`): see [stamp]. */
    private val written = HashMap<String, Int>()

    /** The time of the last changed project whose preview is still to be made: the others let it go first. */
    private val front = MutableStateFlow(0L)
    /** (called while `this` is held) */
    private fun reorder() { front.value = jobs.values.maxOfOrNull { it.docTime } ?: 0L }

    private val _paused = MutableStateFlow(false)

    /**
     * While the editor is open no preview is made (it would compete with the editor's own
     * rendering for the CPU at every save); waiting ones go on once it closes.
     */
    fun pause(on: Boolean) { editing = on; held() }

    /** The home screen is in front: its previews are made, also with an editor open somewhere behind it (another window of the app). */
    fun show(on: Boolean) { shown = on; held() }

    /** An export starts or is done: none is made meanwhile, wherever the app is. */
    @Synchronized
    fun export(on: Boolean) { exports = (exports + if (on) 1 else -1).coerceAtLeast(0); held() }

    private fun held() { _paused.value = exports > 0 || editing && !shown }

    @Volatile private var editing = false
    @Volatile private var shown = false
    @Volatile private var exports = 0

    /** Waits while [pause]d, and while a project changed after [mine] is waiting. */
    private suspend fun myTurn(mine: Long) {
        while (_paused.value || front.value > mine) { _paused.first { !it }; front.first { it <= mine } }
    }

    private val _changed = MutableStateFlow(0)
    /** Counts previews written (the home screen shows the new ones). */
    val changed: StateFlow<Int> = _changed.asStateFlow()

    /** When [d] last changed: its document, or a picture of it. */
    private fun docTime(d: File): Long = maxOf(File(d, LabStore.DOC).lastModified(), LabStore.images(d).maxOfOrNull { File(d, it).lastModified() } ?: 0L)

    /**
     * True when [d] has no preview, or not one of its document as it is now: a preview has the time of the state it was
     * drawn from (one finished after a later save would else look new).
     */
    fun stale(d: File): Boolean {
        val gif = File(d, LabStore.PREVIEW_GIF)
        return !gif.exists() || gif.lastModified() != docTime(d) || edge(gif) != EDGE
    }

    /** The size [gif] was made at: those of earlier versions of the app are made anew. */
    private fun edge(gif: File): Int = runCatching { gif.inputStream().use { s -> val b = ByteArray(8); s.read(b); (b[6].toInt() and 0xFF) or ((b[7].toInt() and 0xFF) shl 8) } }.getOrDefault(0)

    /** Another number for every preview written for [d]; 0 = it has none. */
    @Synchronized
    fun stamp(d: File): Long = File(d, LabStore.PREVIEW_GIF).lastModified() * 31 + (written[d.absolutePath] ?: 0)

    /** The animated preview to show for [d]; null = none, or the still picture is of a later state than it. */
    fun shown(d: File): File? = File(d, LabStore.PREVIEW_GIF).takeIf { it.exists() && !(stale(d) && File(d, LabStore.THUMB).lastModified() == docTime(d)) }

    /** [d]'s preview is not of its latest state, and a new one is on its way. */
    fun waiting(d: File): Boolean = stale(d) && docTime(d).let { time -> synchronized(this) { failed[d.absolutePath].let { it == null || it.first != time || it.second < TRIES } } }

    /** [copy] is a copy of [d] just made: its previews are right as long as [d]'s are, only the times of its files are new. */
    fun copied(d: File, copy: File) {
        if (stale(d)) return
        val time = docTime(copy)
        for (n in listOf(LabStore.PREVIEW_GIF, LabStore.THUMB)) File(copy, n).setLastModified(time)
    }

    private fun shownAnew(key: String) { synchronized(this) { written[key] = (written[key] ?: 0) + 1 }; _changed.value++ }

    /**
     * Writes [d]'s preview of [doc] with its pictures [images] after [wait] ms; a newer call for the
     * same project replaces one not done yet. Pictures not in [images] (or recycled) are loaded from the project folder.
     */
    @Synchronized
    fun schedule(d: File, doc: AnimDoc? = null, images: Map<String, Bitmap>? = null, wait: Long = 1_500L) {
        val key = d.absolutePath
        jobs.remove(key)?.job?.cancel()
        val asked = docTime(d)
        val job = scope.launch {
            delay(wait)
            myTurn(asked)
            var time = asked
            suspend fun attempt(given: AnimDoc?, pictures: Map<String, Bitmap>?): Boolean = runCatching {
                // (before it is read: saved again meanwhile, this preview is out of date)
                if (given == null) time = docTime(d)
                val dc = given ?: LabStore.loadDoc(d)
                // (one let go of meanwhile must not be drawn: it can take the app down)
                val held = pictures.orEmpty().filterValues { !it.isRecycled }
                val imgs = held + (LabStore.images(d) + dc.elements.map { it.image }.filter { it.isNotEmpty() }).distinct().filter { it !in held }
                    .mapNotNull { n -> runCatching { n to LabStore.loadImage(d, n) }.getOrNull() }.toMap()
                write(dc, imgs, File(d, LabStore.PREVIEW_GIF), time, asked) { shownAnew(key) }
            }.onFailure { e -> if (e is kotlinx.coroutines.CancellationException) throw e else Log.w(TAG, "preview GIF of ${d.name} failed", e) }.isSuccess
            // (what the editor handed over does not draw: from the files)
            val ok = attempt(doc, images) || (doc != null && attempt(null, null))
            synchronized(this@PreviewGifs) {
                if (ok) failed.remove(key)
                else failed[key] = time to 1 + (failed[key]?.takeIf { it.first == time }?.second ?: 0)
            }
            shownAnew(key)
        }
        jobs[key] = Making(job, asked); reorder()
        job.invokeOnCompletion { synchronized(this) { if (jobs[key]?.job === job) jobs.remove(key); reorder() } }
    }

    /** Previews of the projects in [dirs] that are missing or out of date, the last changed one first. */
    fun ensure(dirs: List<File>) {
        for (d in dirs.filter(::stale).sortedByDescending(::docTime)) {
            val key = d.absolutePath
            val time = docTime(d)
            // (one being made of an earlier state is made anew)
            val skip = synchronized(this) { jobs[key]?.docTime == time || failed[key].let { it != null && it.first == time && it.second >= TRIES } }
            if (!skip) schedule(d, wait = 0L)
        }
    }

    /**
     * Renders the loop of [doc0] and writes it at [EDGE]² to [file] (through a temporary file: never half written), with the
     * time [docTime] ([stale]). One frame of it is the still picture beside it: written first ([onStill]), so a change is seen at once.
     * [turn]: see [myTurn].
     */
    suspend fun write(doc0: AnimDoc, images: Map<String, Bitmap>, file: File, docTime: Long = 0L, turn: Long = Long.MAX_VALUE, onStill: () -> Unit = {}) {
        val doc = Migration.upgrade(doc0)
        val o = doc.output
        val n = o.frames.coerceAtLeast(1)
        val step = ceil(n / MAX_FRAMES.toFloat()).toInt().coerceAtLeast(1)
        val drawn = if (GpuFx.available) DRAWN else EDGE
        val src = ImageCache({ images }) { el -> ceil(drawn * el.transform.size * el.transform.maxScale.coerceAtMost(2.5f) * 1.3f).toInt() }
        val renderer = FrameRenderer(drawn)
        val full = if (drawn == EDGE) null else Bitmap.createBitmap(drawn, drawn, Bitmap.Config.ARGB_8888)
        val frame = Bitmap.createBitmap(EDGE, EDGE, Bitmap.Config.ARGB_8888)
        val px = IntArray(EDGE * EDGE)
        val tmp = File(file.parentFile, file.name + ".tmp")
        fun draw(i: Int) {
            renderer.render(src, doc, i / n.toFloat(), full ?: frame)
            if (full != null) { frame.eraseColor(0); android.graphics.Canvas(frame).drawBitmap(full, null, android.graphics.Rect(0, 0, EDGE, EDGE), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)) }
        }
        try {
            // (frame 0 is often the plain rest position)
            draw((0 until n step step).let { all -> all.firstOrNull { it >= n / 4 } ?: all.last })
            file.parentFile?.let { d ->
                LabStore.saveThumb(d, frame)
                if (docTime > 0L) File(d, LabStore.THUMB).setLastModified(docTime)
            }
            onStill()
            tmp.outputStream().buffered(1 shl 15).use { os ->
                val gif = GifEncoder(os, EDGE, EDGE)
                for (i in 0 until n step step) {
                    coroutineContext.ensureActive()
                    myTurn(turn)
                    draw(i)
                    frame.getPixels(px, 0, EDGE, 0, 0, EDGE, EDGE)
                    // transparent, so the tile shows through like on the static thumbnail
                    val indexed = Quantizer.quantize(px, EDGE, o.colors, true, o.matteArgb, false)
                    gif.addFrame(indexed, max(2, Math.round(o.actualCs / n.toFloat() * step)))
                }
                gif.finish()
            }
            coroutineContext.ensureActive()
            if (docTime > 0L) tmp.setLastModified(docTime)
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        } finally {
            tmp.delete()
            frame.recycle(); full?.recycle()
        }
    }
}
