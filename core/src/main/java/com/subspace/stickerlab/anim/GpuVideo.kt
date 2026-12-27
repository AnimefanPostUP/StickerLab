package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.hardware.DataSpace
import android.hardware.HardwareBuffer
import android.media.ImageWriter
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.os.Build
import android.util.Log
import android.view.Surface
import androidx.annotation.RequiresApi
import java.io.File
import kotlin.math.abs

/**
 * Video frames from the graphics chip straight to the encoder ([VideoExport], Android 14+): the frames
 * stay hardware bitmaps and each is drawn into one of the encoder's own buffers. Nothing is read back,
 * converted on the CPU or copied into the encoder, and no frame takes room on the Java or native heap.
 * Not a surface to draw on with a renderer: that one stamps its frames with the clock, and
 * encoders share out their bits by those times.
 *
 * Anything that goes wrong (also a first video of a size that does not look like its first frame,
 * [check]) turns it off for the session: the way through the CPU makes the video then.
 */
object GpuVideo {
    /** Why it is off for the session; null = it is not. */
    @Volatile var broken: String? = null
        private set
    /** Sizes whose first video was looked at. */
    private val checked = HashSet<Int>()

    val usable: Boolean get() = Build.VERSION.SDK_INT >= 34 && GpuFast.encoder && broken == null && GpuFx.available

    fun fail(t: Throwable) {
        broken = "${t.javaClass.simpleName}: ${t.message}".take(120)
        Log.w("GpuVideo", "frames go to the encoder through the CPU from now on", t)
    }

    /** Try again (Settings → Debug). */
    fun rearm() { broken = null; synchronized(checked) { checked.clear() } }

    /** What the encoder is told about frames that come as pictures: the colors the way through the CPU gives it ([VideoExport.luma]). */
    fun MediaFormat.forPictures() = apply {
        setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
        setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT601_NTSC)
        setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED)
        setInteger(MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.COLOR_TRANSFER_SDR_VIDEO)
    }

    /** The frames' way into [surface] (the encoder's input), [size]² each. */
    @RequiresApi(34)
    class Feed(surface: Surface, private val size: Int, private val back: Int) : AutoCloseable {
        private val writer = ImageWriter.Builder(surface)
            .setWidthAndHeight(size, size)
            .setHardwareBufferFormat(HardwareBuffer.RGBA_8888)
            .setDataSpace(DataSpace.DATASPACE_SRGB)
            .setUsage(HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_VIDEO_ENCODE)
            .setMaxImages(2)
            .build()

        /** [frame] on the edge color as the picture at [timeUs]; waits while the encoder has no buffer free. */
        fun put(frame: Bitmap, timeUs: Long) {
            val img = writer.dequeueInputImage()
            var sent = false
            try {
                val buffer = requireNotNull(img.hardwareBuffer) { "the encoder's picture has no buffer" }
                GpuFx.into(buffer, size, size) { c ->
                    c.drawColor(back)
                    c.drawBitmap(frame, 0f, 0f, null)
                }
                img.timestamp = timeUs * 1000
                writer.queueInputImage(img)
                sent = true
            } finally { if (!sent) runCatching { img.close() } }
        }

        override fun close() { runCatching { writer.close() } }
    }

    /**
     * Writes what [codec] gives into [muxer] on a thread of its own until the end: the encoder must
     * never wait for its finished frames to be taken while a picture waits for the encoder.
     */
    class Drain(private val codec: MediaCodec, private val muxer: MediaMuxer) {
        @Volatile var written = 0; private set
        @Volatile private var error: Throwable? = null
        @Volatile private var quit = false
        /** Written by the thread, read after it ended. */
        @Volatile var muxing = false; private set
        private val thread = Thread({
            try { run() } catch (t: Throwable) {
                error = t
                // whoever waits for a buffer of the encoder is let go
                if (!quit) runCatching { codec.stop() }
            }
        }, "video-drain").also { it.start() }

        private fun run() {
            val info = MediaCodec.BufferInfo()
            var track = -1; var first = Long.MIN_VALUE
            while (!quit) {
                val i = codec.dequeueOutputBuffer(info, 10_000)
                if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { track = muxer.addTrack(codec.outputFormat); muxer.start(); muxing = true }
                if (i < 0) continue
                val buf = codec.getOutputBuffer(i)
                if (buf != null && info.size > 0 && muxing && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                    if (first == Long.MIN_VALUE) first = info.presentationTimeUs
                    info.presentationTimeUs -= first
                    buf.position(info.offset); buf.limit(info.offset + info.size)
                    muxer.writeSampleData(track, buf, info)
                    written++
                }
                codec.releaseOutputBuffer(i, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
            }
        }

        fun check() { error?.let { throw IllegalStateException("the encoder failed: ${it.message}", it) } }

        /** Waits for the last frames, as long as more come. */
        fun finish() {
            var had = -1
            while (thread.isAlive) {
                thread.join(10_000)
                if (thread.isAlive && written == had) throw IllegalStateException("the encoder does not finish")
                had = written
            }
            check()
        }

        /** Ends the thread wherever it is. */
        fun stop() { quit = true; runCatching { thread.join(2_000) } }
    }

    /** Looks at the first video of a size: it must look like its first frame [want] (16² colors of it). Throws when it does not. */
    fun check(file: File, size: Int, want: IntArray) {
        synchronized(checked) { if (size in checked) return }
        val got = MediaMetadataRetriever().let { r ->
            try { r.setDataSource(file.absolutePath); requireNotNull(r.getFrameAtIndex(0)) { "the video cannot be read" } } finally { r.release() }
        }
        val off = apart(want, colors(got))
        got.recycle()
        check(off <= CLOSE) { "its colors are off by $off" }
        synchronized(checked) { checked += size }
    }

    /** How far apart two of [colors] may be on average (0..255): encoding itself is off by 1 or 2. */
    const val CLOSE = 6f

    /** The average colors of 16 × 16 parts of [b]. */
    fun colors(b: Bitmap): IntArray {
        var cur = if (b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b
        // halved step by step, so every pixel counts
        while (cur.width > 16) {
            val n = maxOf(16, cur.width / 2)
            val next = Bitmap.createScaledBitmap(cur, n, n, true)
            if (cur !== b && next !== cur) cur.recycle()
            cur = next
        }
        return IntArray(256).also { cur.getPixels(it, 0, 16, 0, 0, 16, 16); if (cur !== b) cur.recycle() }
    }

    /** How far apart two [colors] are on average (the channels of all parts). */
    fun apart(a: IntArray, b: IntArray): Float {
        var sum = 0
        for (i in a.indices) for (sh in intArrayOf(0, 8, 16)) sum += abs(((a[i] shr sh) and 255) - ((b[i] shr sh) and 255))
        return sum / (a.size * 3f)
    }
}
