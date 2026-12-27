package com.subspace.stickerlab.anim

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Migration
import kotlinx.coroutines.ensureActive
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * MP4 (H.264) export: the loop rendered [loops] times in a row at the output size (rounded to a
 * multiple of 16, which every encoder takes) and frame rate. Video has no transparency: frames
 * are put on the output's edge color (or the scene's own background, if it fills the frame).
 * The loop is rendered and encoded once into a temporary file; for more loops its encoded frames
 * are then copied that many times into the video ([stitch]): nothing is drawn or encoded twice and
 * no frames wait in memory.
 */
object VideoExport {
    /** Loops so the video lasts at least [minSeconds] (short clips are easy to miss in a feed). */
    fun autoLoops(doc: AnimDoc, minSeconds: Float = 3f): Int =
        max(1, ceil(minSeconds / doc.output.seconds.coerceAtLeast(0.05f)).toInt()).coerceAtMost(30)

    /** The H.264 encoder used (the first the system lists; usually the hardware one). */
    private val encoder: MediaCodecInfo? by lazy {
        runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.firstOrNull { info ->
                info.isEncoder && info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) }
            }
        }.getOrNull()
    }

    private val caps: MediaCodecInfo.VideoCapabilities? by lazy {
        runCatching { encoder?.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)?.videoCapabilities }.getOrNull()
    }

    /**
     * The video edge: the output size rounded down to a multiple of 16 (at least 64), and no
     * larger than the phone's encoder takes (big square videos are past some encoders' limits).
     */
    fun edge(size: Int): Int {
        var e = max(64, size / 16 * 16)
        val c = caps ?: return e
        while (e > 64 && !runCatching { c.isSizeSupported(e, e) }.getOrDefault(true)) e -= 16
        return e
    }

    /**
     * How far a video is: [drawn] of [toDraw] frames rendered (the loop, once), [written] of
     * [toWrite] frames put into the video (the loop encoded, then its copies stitched on).
     */
    data class Progress(val drawn: Int, val toDraw: Int, val written: Int, val toWrite: Int)

    suspend fun write(images: Map<String, Bitmap>, doc0: AnimDoc, file: File, loops: Int, progress: (Progress) -> Unit) {
        val frames = Migration.upgrade(doc0).output.frames
        val total = frames * loops.coerceAtLeast(1)
        if (loops <= 1) { encode(images, doc0, file) { d, w -> progress(Progress(d, frames, w, total)) }; return }
        val loopFile = File(file.parentFile, file.name + ".loop.mp4")
        try {
            val loopUs = encode(images, doc0, loopFile) { d, w -> progress(Progress(d, frames, w, total)) }
            // everything of the drawing is let go by now; the copies only move encoded data
            stitch(loopFile, file, loops, loopUs) { w -> progress(Progress(frames, frames, w, total)) }
        } finally {
            loopFile.delete()
        }
    }

    /**
     * Renders and encodes the loop once into [file]; [progress] gets frames drawn and written.
     * Returns the loop's length in µs (where the next copy starts).
     */
    private suspend fun encode(images: Map<String, Bitmap>, doc0: AnimDoc, file: File, progress: (Int, Int) -> Unit): Long {
        if (GpuVideo.usable && android.os.Build.VERSION.SDK_INT >= 34) {
            try { return encodeOnGpu(images, doc0, file, progress) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) {
                coroutineContext.ensureActive()
                GpuVideo.fail(e)
            }
        }
        val doc = Migration.upgrade(doc0)
        val o = doc.output
        val size = edge(o.size)
        val fps = o.fps.roundToInt().coerceIn(1, com.subspace.stickerlab.data.OutputSettings.MAX_FREE_FPS)
        val frameUs = Math.round(1_000_000.0 / o.fps)
        val prepared = StickerCache({ images }) { el -> ceil(size * el.transform.size * el.transform.maxScale * 1.3f).toInt() }

        val format = format(size, fps).apply { setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible) }
        file.parentFile?.mkdirs()
        file.delete()
        val codec = codec()
        val muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var track = -1
        var muxing = false
        val info = MediaCodec.BufferInfo()
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            fun drain(end: Boolean) {
                var waits = 0
                while (true) {
                    val i = codec.dequeueOutputBuffer(info, if (end) 10_000 else 0)
                    when {
                        // at the end: wait for the last frames (not forever)
                        i == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!end || ++waits > 500) return
                        i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            track = muxer.addTrack(codec.outputFormat)
                            muxer.start(); muxing = true
                        }
                        i >= 0 -> {
                            val buf = codec.getOutputBuffer(i)
                            if (buf != null && info.size > 0 && muxing && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                                buf.position(info.offset); buf.limit(info.offset + info.size)
                                muxer.writeSampleData(track, buf, info)
                            }
                            codec.releaseOutputBuffer(i, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                        }
                    }
                }
            }
            val yuvSize = size * size * 3 / 2
            var drawn = 0
            var n = 0
            progress(0, 0)
            fun feed(yuv: ByteBuffer) {
                var idx: Int
                do { idx = codec.dequeueInputBuffer(10_000); if (idx < 0) drain(false) } while (idx < 0)
                val img = requireNotNull(codec.getInputImage(idx)) { "The encoder gave no input image" }
                putI420(yuv, size, size, img)
                codec.queueInputBuffer(idx, 0, yuvSize, n * frameUs, 0)
                drain(false)
                n++
                progress(drawn, n)
            }
            run {
                // several frames drawn and converted at once, encoded in order
                ParallelFrames.run(
                    o.frames, size, ParallelFrames.workers(size, export = true),
                    draw = { r, f, out -> r.render(prepared, doc, f / o.frames.toFloat(), out) },
                    state = { Scratch(size) },
                    finish = { sc, frame ->
                        // no alpha in video: on the edge color
                        sc.canvas.drawColor(o.matteArgb or (0xFF shl 24))
                        sc.canvas.drawBitmap(frame, 0f, 0f, null)
                        // the frame waits outside the Java heap (direct buffer); converted by the
                        // native core from the bitmap's own pixels, else through a Java array
                        ByteBuffer.allocateDirect(yuvSize).also { yuv ->
                            if (!NativeCore.available || !NativeCore.toI420(sc.flat, yuv)) {
                                sc.flat.getPixels(sc.px, 0, size, 0, 0, size, size)
                                toI420(sc.px, size, size, yuv)
                            }
                        }
                    },
                    use = { f, yuv ->
                        coroutineContext.ensureActive()
                        drawn++
                        feed(yuv)
                    },
                )
            }
            var idx: Int
            do { idx = codec.dequeueInputBuffer(10_000); if (idx < 0) drain(false) } while (idx < 0)
            codec.queueInputBuffer(idx, 0, 0, n * frameUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            drain(true)
            return o.frames * frameUs
        } finally {
            runCatching { codec.stop() }
            codec.release()
            if (muxing) runCatching { muxer.stop() }
            muxer.release()
        }
    }

    private fun codec() = encoder?.let { runCatching { MediaCodec.createByCodecName(it.name) }.getOrNull() } ?: MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)

    private fun format(size: Int, fps: Int): MediaFormat {
        // the bitrate grows with the picture; within what the encoder takes
        val want = max(1_500_000L, (size.toLong() * size * fps * 0.35).toLong()).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val bitrate = caps?.bitrateRange?.let { want.coerceIn(it.lower, it.upper) } ?: want
        return MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, size, size).apply {
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
    }

    /** [encode] with the frames drawn into the encoder's own buffers ([GpuVideo]). Throws when any of it does not work here. */
    @androidx.annotation.RequiresApi(34)
    private suspend fun encodeOnGpu(images: Map<String, Bitmap>, doc0: AnimDoc, file: File, progress: (Int, Int) -> Unit): Long {
        val doc = Migration.upgrade(doc0)
        val o = doc.output
        val size = edge(o.size)
        val frameUs = Math.round(1_000_000.0 / o.fps)
        val prepared = StickerCache({ images }) { el -> ceil(size * el.transform.size * el.transform.maxScale * 1.3f).toInt() }
        val fps = o.fps.roundToInt().coerceIn(1, com.subspace.stickerlab.data.OutputSettings.MAX_FREE_FPS)
        val back = o.matteArgb or (0xFF shl 24)
        file.parentFile?.mkdirs()
        file.delete()
        val codec = codec()
        var muxer: MediaMuxer? = null
        var drain: GpuVideo.Drain? = null
        var input: android.view.Surface? = null
        var feed: GpuVideo.Feed? = null
        var first: IntArray? = null
        try {
            codec.configure(with(GpuVideo) { format(size, fps).forPictures() }, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            input = codec.createInputSurface()
            val mux = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4).also { muxer = it }
            codec.start()
            val out = GpuVideo.Drain(codec, mux).also { drain = it }
            val into = GpuVideo.Feed(input, size, back).also { feed = it }
            progress(0, 0)
            ParallelFrames.frames(
                o.frames, ParallelFrames.workers(size, export = true),
                worker = { FrameRenderer(size, keepLayers = true, exact = true) },
                frame = { r, f -> r.picture(prepared, doc, f / o.frames.toFloat()) },
                use = { f, pic ->
                    try {
                        coroutineContext.ensureActive()
                        out.check()
                        if (f == 0) first = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).let { b ->
                            val c = Canvas(b); c.drawColor(back)
                            val soft = if (pic.config == Bitmap.Config.HARDWARE) pic.copy(Bitmap.Config.ARGB_8888, false) else pic
                            c.drawBitmap(soft, 0f, 0f, null)
                            if (soft !== pic) soft.recycle()
                            GpuVideo.colors(b).also { b.recycle() }
                        }
                        into.put(pic, f * frameUs)
                    } finally { pic.recycle() }
                    progress(f + 1, out.written)
                },
            )
            codec.signalEndOfInputStream()
            out.finish()
            check(out.written == o.frames) { "${out.written} of ${o.frames} frames came out" }
            progress(o.frames, o.frames)
        } finally {
            drain?.stop()
            feed?.close()
            runCatching { codec.stop() }
            codec.release()
            input?.release()
            if (drain?.muxing == true) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
        }
        GpuVideo.check(file, size, first!!)
        return o.frames * frameUs
    }

    /**
     * Writes [loop] [loops] times in a row into [out]: its encoded samples copied with their times
     * moved on by [loopUs] per copy (no decoding or encoding; every loop starts on a key frame).
     * [progress] gets the frames written.
     */
    private suspend fun stitch(loop: File, out: File, loops: Int, loopUs: Long, progress: (Int) -> Unit) {
        val ex = android.media.MediaExtractor()
        out.delete()
        val muxer = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var started = false
        try {
            ex.setDataSource(loop.absolutePath)
            val track = (0 until ex.trackCount).first { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true }
            val format = ex.getTrackFormat(track)
            ex.selectTrack(track)
            val dst = muxer.addTrack(format)
            muxer.start(); started = true
            val cap = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 0
            // one encoded frame at a time (a few hundred KB at most)
            var buf = ByteBuffer.allocateDirect(max(cap, 1 shl 20))
            val info = MediaCodec.BufferInfo()
            var written = 0
            for (l in 0 until loops) {
                coroutineContext.ensureActive()
                ex.seekTo(0, android.media.MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                while (true) {
                    if (ex.sampleSize > buf.capacity()) buf = ByteBuffer.allocateDirect(ex.sampleSize.toInt() * 2)
                    val n = ex.readSampleData(buf, 0)
                    if (n < 0) break
                    info.set(0, n, ex.sampleTime + l * loopUs, if (ex.sampleFlags and android.media.MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                    muxer.writeSampleData(dst, buf, info)
                    written++
                    progress(written)
                    ex.advance()
                }
            }
        } finally {
            ex.release()
            if (started) runCatching { muxer.stop() }
            muxer.release()
        }
    }

    /** A worker's own buffers for turning frames into YUV, reused for all its frames. */
    private class Scratch(size: Int) {
        val flat: Bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(flat)
        /** Only without the native core ([NativeCore.toI420]): the frame's pixels on the Java heap. */
        val px by lazy { IntArray(size * size) }
    }

    /**
     * ARGB → planar YUV 4:2:0 (BT.601, limited range) in [out]: the Y plane, then U, then V.
     */
    fun toI420(px: IntArray, w: Int, h: Int, out: ByteBuffer) {
        for (k in 0 until w * h) out.put(k, luma(px[k]).toByte())
        val cw = w / 2
        val uOff = w * h
        val vOff = uOff + cw * (h / 2)
        for (j in 0 until h / 2) {
            val r0 = 2 * j * w; val r1 = r0 + w
            val o = j * cw
            for (i in 0 until cw) {
                // average of the 2 × 2 block
                val a = px[r0 + 2 * i]; val b = px[r0 + 2 * i + 1]
                val c = px[r1 + 2 * i]; val d = px[r1 + 2 * i + 1]
                val r = (ch(a, 16) + ch(b, 16) + ch(c, 16) + ch(d, 16)) / 4
                val g = (ch(a, 8) + ch(b, 8) + ch(c, 8) + ch(d, 8)) / 4
                val bl = (ch(a, 0) + ch(b, 0) + ch(c, 0) + ch(d, 0)) / 4
                out.put(uOff + o + i, cb(r, g, bl).toByte())
                out.put(vOff + o + i, cr(r, g, bl).toByte())
            }
        }
    }

    /** Planar YUV 4:2:0 ([toI420]) → the encoder's image, whatever its plane layout. */
    private fun putI420(src: ByteBuffer, w: Int, h: Int, img: Image) {
        val (yP, uP, vP) = img.planes
        putPlane(src, 0, w, h, yP)
        val cw = w / 2; val chh = h / 2
        putPlane(src, w * h, cw, chh, uP)
        putPlane(src, w * h + cw * chh, cw, chh, vP)
    }

    private fun putPlane(src: ByteBuffer, off: Int, w: Int, h: Int, p: Image.Plane) {
        val buf = p.buffer
        val ps = p.pixelStride; val rs = p.rowStride
        val row = src.duplicate()
        for (j in 0 until h) {
            val s = off + j * w
            // planes may share memory (semi-planar): write only our own samples there
            if (ps == 1) { buf.position(j * rs); row.limit(s + w).position(s); buf.put(row) }
            else for (i in 0 until w) buf.put(j * rs + i * ps, src.get(s + i))
        }
    }

    private fun ch(p: Int, sh: Int) = (p shr sh) and 0xFF

    /** BT.601 limited range: Y 16..235, Cb / Cr 16..240. */
    fun luma(p: Int): Int = ((66 * ch(p, 16) + 129 * ch(p, 8) + 25 * ch(p, 0) + 128) shr 8) + 16
    fun cb(r: Int, g: Int, b: Int): Int = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
    fun cr(r: Int, g: Int, b: Int): Int = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128

    fun fileName(title: String): String = GifExport.fileName(title).removeSuffix(".gif") + ".mp4"

    /** Copies [mp4] to Movies/StickerLab (shows up in the gallery) and returns its Uri. */
    fun saveToGallery(ctx: Context, mp4: File, name: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/StickerLab")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val r = ctx.contentResolver
        val uri = requireNotNull(r.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)) { "Could not create the file" }
        try {
            r.openOutputStream(uri).use { os -> requireNotNull(os); mp4.inputStream().use { it.copyTo(os) } }
            r.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            r.delete(uri, null, null)
            throw e
        }
        return uri
    }
}
