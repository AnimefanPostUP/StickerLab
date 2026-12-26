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
 * the whole loop, drawn on the CPU (frames this small do not pay for the GPU), one project at a
 * time in the background. They outlive the editor, so leaving it right after an edit still ends
 * with an up-to-date preview.
 */
@OptIn(ExperimentalCoroutinesApi::class)
object PreviewGifs {
    const val EDGE = 128
    /** Longer loops keep every n-th frame (with a longer delay), so the file stays small. */
    const val MAX_FRAMES = 48
    private const val TAG = "StickerLab"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    /** Pending or running jobs by project folder (guarded by `this`). */
    private val jobs = HashMap<String, Job>()
    /** Projects whose preview failed, with the document time it failed for: not tried again until it changes (guarded by `this`). */
    private val failed = HashMap<String, Long>()

    private val _paused = MutableStateFlow(false)

    /**
     * While the editor is open no preview is made (it would compete with the editor's own
     * rendering for the CPU at every save); waiting ones go on once it closes.
     */
    fun pause(on: Boolean) { _paused.value = on }

    /** Waits while [pause]d. */
    private suspend fun whilePaused() { if (_paused.value) _paused.first { !it } }

    private val _changed = MutableStateFlow(0)
    /** Counts previews written (the home screen shows the new ones). */
    val changed: StateFlow<Int> = _changed.asStateFlow()

    /** True when [d] has no preview, or one older than its document. */
    fun stale(d: File): Boolean {
        val gif = File(d, LabStore.PREVIEW_GIF)
        return !gif.exists() || gif.lastModified() < File(d, LabStore.DOC).lastModified()
    }

    /**
     * Writes [d]'s preview of [doc] with its pictures [images] after [wait] ms; a newer call for the
     * same project replaces one not done yet. [images] null = loaded from the project folder.
     */
    @Synchronized
    fun schedule(d: File, doc: AnimDoc? = null, images: Map<String, Bitmap>? = null, wait: Long = 1_500L) {
        val key = d.absolutePath
        jobs.remove(key)?.cancel()
        val job = scope.launch {
            delay(wait)
            whilePaused()
            val docTime = File(d, LabStore.DOC).lastModified()
            val ok = runCatching {
                val dc = doc ?: LabStore.loadDoc(d)
                val imgs = images ?: (LabStore.images(d) + dc.elements.map { it.image }.filter { it.isNotEmpty() }).distinct()
                    .mapNotNull { n -> runCatching { n to LabStore.loadImage(d, n) }.getOrNull() }.toMap()
                write(dc, imgs, File(d, LabStore.PREVIEW_GIF))
            }.onFailure { e -> if (e is kotlinx.coroutines.CancellationException) throw e else Log.w(TAG, "preview GIF of ${d.name} failed", e) }.isSuccess
            synchronized(this@PreviewGifs) { if (ok) failed.remove(key) else failed[key] = docTime }
            if (ok) _changed.value++
        }
        jobs[key] = job
        job.invokeOnCompletion { synchronized(this) { if (jobs[key] === job) jobs.remove(key) } }
    }

    /** Previews of the projects in [dirs] that are missing or out of date. */
    fun ensure(dirs: List<File>) {
        for (d in dirs) {
            if (!stale(d)) continue
            val key = d.absolutePath
            val skip = synchronized(this) { key in jobs || failed[key] == File(d, LabStore.DOC).lastModified() }
            if (!skip) schedule(d, wait = 0L)
        }
    }

    /** Renders the loop of [doc0] at [EDGE]² and writes it to [file] (through a temporary file: never half written). */
    suspend fun write(doc0: AnimDoc, images: Map<String, Bitmap>, file: File) {
        val doc = Migration.upgrade(doc0)
        val o = doc.output
        val n = o.frames.coerceAtLeast(1)
        val step = ceil(n / MAX_FRAMES.toFloat()).toInt().coerceAtLeast(1)
        val src = StickerCache({ images }) { el -> ceil(EDGE * el.transform.size * el.transform.maxScale.coerceAtMost(2.5f) * 1.3f).toInt() }
        val renderer = FrameRenderer(EDGE)
        val frame = Bitmap.createBitmap(EDGE, EDGE, Bitmap.Config.ARGB_8888)
        val px = IntArray(EDGE * EDGE)
        val tmp = File(file.parentFile, file.name + ".tmp")
        try {
            tmp.outputStream().buffered(1 shl 15).use { os ->
                val gif = GifEncoder(os, EDGE, EDGE)
                for (i in 0 until n step step) {
                    coroutineContext.ensureActive()
                    whilePaused()
                    renderer.render(src, doc, i / n.toFloat(), frame)
                    frame.getPixels(px, 0, EDGE, 0, 0, EDGE, EDGE)
                    // transparent, so the tile shows through like on the static thumbnail
                    val indexed = Quantizer.quantize(px, EDGE, o.colors, true, o.matteArgb, false)
                    gif.addFrame(indexed, max(2, Math.round(o.actualCs / n.toFloat() * step)))
                }
                gif.finish()
            }
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        } finally {
            tmp.delete()
            frame.recycle()
        }
    }
}
