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
import com.subspace.stickerlab.gif.WebpAnimWriter
import kotlinx.coroutines.ensureActive
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.subspace.stickerlab.gif.AlphaDots
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil

object GifExport {
    /** Single-image projects (tests): [src] is every element's picture. */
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
        // a little more than each image's size in the frame (it is scaled up by pulse / bounce)
        val prepared = ImageCache({ images }) { el -> ceil(o.size * el.transform.size * el.transform.maxScale * 1.3f).toInt() }
        val period = LoopPeriod.of(doc, o.size, prepared).scene
        file.parentFile?.mkdirs()
        file.outputStream().buffered(1 shl 16).use { os ->
            val gif = GifEncoder(os, o.size, o.size)
            // half transparency as a pattern of solid and empty pixels, in place of the alpha clip
            val dots = if (o.transparent && o.gifSoft) AlphaDots.tile(o.gifDots, o.gifDotSize) else null
            if (NativeCore.gifAvailable) {
                // the native core quantizes and compresses each frame on its worker, from the
                // bitmap's own pixels: no frame-sized arrays on the Java heap, only the finished
                // (compressed) frames wait to be written
                val clip = if (dots == null && o.transparent && o.clipGif) o.alphaClipMap() else null
                ParallelFrames.run(
                    o.frames, o.size, ParallelFrames.workers(o.size, export = true),
                    draw = { r, i, out -> r.render(prepared, doc, i / o.frames.toFloat(), out) },
                    state = { },
                    finish = { _, frame ->
                        NativeCore.encodeGifFrame(frame, clip, dots, o.colors, o.transparent, o.matteArgb, o.dither, o.delayCs)
                            ?: throw IllegalStateException("native GIF frame failed")
                    },
                    use = { i, bytes ->
                        coroutineContext.ensureActive()
                        gif.addEncoded(if (o.fitAdd == 0) bytes else GifEncoder.withDelay(bytes, o.frameCsAt(i)))
                        progress((i + 1f) / o.frames)
                    },
                    period = period,
                )
                gif.finish()
                return@use
            }
            // several frames drawn and quantized at once, written in order
            ParallelFrames.run(
                o.frames, o.size, ParallelFrames.workers(o.size, export = true),
                draw = { r, i, out -> r.render(prepared, doc, i / o.frames.toFloat(), out) },
                state = { IntArray(o.size * o.size) },
                finish = { px, frame ->
                    frame.getPixels(px, 0, o.size, 0, 0, o.size, o.size)
                    if (dots != null) AlphaDots.apply(px, o.size, dots) else if (o.transparent && o.clipGif) o.alphaClip(px)
                    // px is this worker's own: flattened in place, no second copy
                    Quantizer.quantize(px, o.size, o.colors, o.transparent, o.matteArgb, o.dither, inPlace = true)
                },
                use = { i, indexed ->
                    coroutineContext.ensureActive()
                    gif.addFrame(indexed, o.frameCsAt(i))
                    progress((i + 1f) / o.frames)
                },
                period = period,
            )
            gif.finish()
        }
    }

    /** A frame worker's buffers for the WebP export. */
    private class WebpWork(size: Int, edit: Boolean) {
        val buf = java.io.ByteArrayOutputStream(1 shl 16)
        /** Only without the native core ([NativeCore.webpFrame]): the frame's pixels on the Java heap. */
        val px: IntArray? by lazy { if (edit) IntArray(size * size) else null }
        val flat: Bitmap? = if (edit) Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888) else null
    }

    /**
     * Renders every frame of [doc] and writes an animated WebP to [file]: full colors and soft
     * (8-bit) transparency; not transparent = flattened onto the edge color. [progress] gets 0..1.
     */
    suspend fun writeWebp(images: Map<String, Bitmap>, doc0: AnimDoc, file: File, progress: (Float) -> Unit) {
        val doc = Migration.upgrade(doc0)
        val o = doc.output
        val n = o.size
        val prepared = ImageCache({ images }) { el -> ceil(n * el.transform.size * el.transform.maxScale * 1.3f).toInt() }
        val period = LoopPeriod.of(doc, n, prepared).scene
        val webp = WebpAnimWriter(file, n, n)
        // transparent with Clip edges: the new alpha per alpha value (the native core takes it as a table)
        val clip = if (o.transparent && o.clipWebp) o.alphaClipMap() else null
        var done = false
        try {
            // frames drawn and compressed in parallel, written in order
            ParallelFrames.run(
                o.frames, n, ParallelFrames.workers(n, export = true),
                draw = { r, i, out -> r.render(prepared, doc, i / o.frames.toFloat(), out) },
                state = { WebpWork(n, !o.transparent || o.clipWebp) },
                finish = { w, frame ->
                    val flat = w.flat
                    val src = if (flat == null) frame
                    else if (NativeCore.webpAvailable && NativeCore.webpFrame(frame, flat, clip, !o.transparent, o.matteArgb)) flat
                    else {
                        val px = w.px!!
                        frame.getPixels(px, 0, n, 0, 0, n, n)
                        if (o.transparent) o.alphaClip(px) else flatten(px, o.matteArgb)
                        flat.setPixels(px, 0, n, 0, 0, n, n)
                        flat
                    }
                    WebpAnimWriter.encodeFrame(src, o.webpQuality, w.buf)
                },
                use = { i, f ->
                    coroutineContext.ensureActive()
                    webp.addFrame(f, o.frameMsAt(i))
                    progress((i + 1f) / o.frames)
                },
                period = period,
            )
            webp.finish()
            done = true
        } finally {
            if (!done) { webp.abort(); file.delete() }
        }
    }

    /** [px] (unpremultiplied ARGB) blended over the opaque [matte], in place. */
    fun flatten(px: IntArray, matte: Int) {
        val mr = (matte shr 16) and 0xFF; val mg = (matte shr 8) and 0xFF; val mb = matte and 0xFF
        for (k in px.indices) {
            val c = px[k]
            val a = c ushr 24
            if (a == 255) continue
            val ia = 255 - a
            val r = (((c shr 16) and 0xFF) * a + mr * ia + 127) / 255
            val g = (((c shr 8) and 0xFF) * a + mg * ia + 127) / 255
            val b = ((c and 0xFF) * a + mb * ia + 127) / 255
            px[k] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    fun fileName(title: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val clean = title.replace(Regex("[^A-Za-z0-9_\\- ]"), "").trim().replace(' ', '_').take(40)
        return (if (clean.isEmpty()) "sticker" else clean) + "_" + stamp + ".gif"
    }

    fun webpName(title: String): String = fileName(title).removeSuffix(".gif") + ".webp"

    /** Single frames (the editor's camera button) go to their own folder: Pictures/[FRAMES_FOLDER]. */
    const val FRAMES_FOLDER = "StickerLab/Frames"

    /**
     * Renders frame [index] of [doc0] at the output size (as the exports do) and writes it as a PNG
     * to [file]: soft transparency kept; not transparent = flattened onto the edge color.
     */
    fun writeFramePng(images: Map<String, Bitmap>, doc0: AnimDoc, index: Int, file: File) {
        val doc = Migration.upgrade(doc0)
        val o = doc.output
        val n = o.size
        val prepared = ImageCache({ images }) { el -> ceil(n * el.transform.size * el.transform.maxScale * 1.3f).toInt() }
        val out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        FrameRenderer(n, exact = true).render(prepared, doc, index.coerceIn(0, o.frames - 1) / o.frames.toFloat(), out)
        if (!o.transparent || o.clipPng) {
            val px = IntArray(n * n)
            out.getPixels(px, 0, n, 0, 0, n, n)
            if (o.transparent) o.alphaClip(px) else flatten(px, o.matteArgb)
            out.setPixels(px, 0, n, 0, 0, n, n)
        }
        file.parentFile?.mkdirs()
        file.outputStream().buffered(1 shl 16).use { require(out.compress(Bitmap.CompressFormat.PNG, 100, it)) { "Could not write the PNG" } }
        out.recycle()
    }

    fun frameName(title: String, index: Int): String = fileName(title).removeSuffix(".gif") + "_frame" + (index + 1) + ".png"

    /** Copies [gif] (or a WebP / PNG: [mime]) to Pictures/[folder] (shows up in the gallery) and returns its Uri. */
    fun saveToGallery(ctx: Context, gif: File, name: String, mime: String = "image/gif", folder: String = "StickerLab"): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + folder)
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
