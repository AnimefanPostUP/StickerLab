package com.subspace.stickerlab.anim

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.LabStore
import com.subspace.stickerlab.data.Migration
import com.subspace.stickerlab.gif.GifEncoder
import com.subspace.stickerlab.gif.Quantizer
import kotlinx.coroutines.ensureActive
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil

object GifExport {
    /** Single-sticker projects (tests): [src] is every element's picture. */
    suspend fun write(src: Bitmap, doc: AnimDoc, file: File, progress: (Float) -> Unit) {
        val up = Migration.upgrade(doc)
        write(up.elements.associate { it.image to src } + (LabStore.STICKER to src), up, file, progress)
    }

    /**
     * Renders every frame of [doc] at the output size and writes the GIF to [file].
     * [progress] gets 0..1. Cancellable between frames.
     */
    suspend fun write(images: Map<String, Bitmap>, doc0: AnimDoc, file: File, progress: (Float) -> Unit) {
        val doc = Migration.upgrade(doc0)
        val o = doc.output
        // a little more than each sticker's size in the frame (it is scaled up by pulse / bounce)
        val prepared = StickerCache({ images }) { el -> ceil(o.size * el.transform.size * el.transform.maxScale * 1.3f).toInt() }
        file.parentFile?.mkdirs()
        file.outputStream().buffered(1 shl 16).use { os ->
            val gif = GifEncoder(os, o.size, o.size)
            // several frames drawn and quantized at once, written in order
            ParallelFrames.run(
                o.frames, o.size, ParallelFrames.workers(o.size, export = true),
                draw = { r, i, out -> r.render(prepared, doc, i / o.frames.toFloat(), out) },
                state = { IntArray(o.size * o.size) },
                finish = { px, frame ->
                    frame.getPixels(px, 0, o.size, 0, 0, o.size, o.size)
                    // px is this worker's own: flattened in place, no second copy
                    Quantizer.quantize(px, o.size, o.colors, o.transparent, o.matteArgb, o.dither, inPlace = true)
                },
                use = { i, indexed ->
                    coroutineContext.ensureActive()
                    gif.addFrame(indexed, o.delayCs)
                    progress((i + 1f) / o.frames)
                },
            )
            gif.finish()
        }
    }

    fun fileName(title: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val clean = title.replace(Regex("[^A-Za-z0-9_\\- ]"), "").trim().replace(' ', '_').take(40)
        return (if (clean.isEmpty()) "sticker" else clean) + "_" + stamp + ".gif"
    }

    /** Copies [gif] to Pictures/StickerLab (shows up in the gallery) and returns its Uri. */
    fun saveToGallery(ctx: Context, gif: File, name: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/gif")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/StickerLab")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val r = ctx.contentResolver
        val uri = requireNotNull(r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)) { "Could not create the file" }
        try {
            r.openOutputStream(uri).use { os -> requireNotNull(os); gif.inputStream().use { it.copyTo(os) } }
            r.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            r.delete(uri, null, null)
            throw e
        }
        return uri
    }

    /** A file in the share cache (served by the FileProvider). */
    fun shareFile(ctx: Context, name: String): File {
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        // keep the cache small: only the latest few
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(4)?.forEach { it.delete() }
        return File(dir, name)
    }

    fun shareUri(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
}
