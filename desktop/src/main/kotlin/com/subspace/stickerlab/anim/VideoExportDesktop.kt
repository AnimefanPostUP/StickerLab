package com.subspace.stickerlab.anim

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.subspace.stickerlab.data.AnimDoc
import com.subspace.stickerlab.data.Migration
import kotlinx.coroutines.ensureActive
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * MP4 (H.264) export on the desktop: the frames are piped into ffmpeg (on the PATH, next to the
 * app, or named by -Dstickerlab.ffmpeg), which Windows does not ship with. Same output as on
 * Android: the loop [write] renders [loops] times, at the output size rounded to a multiple of
 * 16, on the output's edge color.
 */
object VideoExport {
    fun autoLoops(doc: AnimDoc, minSeconds: Float = 3f): Int =
        max(1, ceil(minSeconds / doc.output.seconds.coerceAtLeast(0.05f)).toInt()).coerceAtMost(30)

    fun edge(size: Int): Int = max(64, size / 16 * 16)

    /** The ffmpeg to use; null = none found. */
    val ffmpeg: String? by lazy {
        val exe = if (System.getProperty("os.name").orEmpty().startsWith("Windows")) "ffmpeg.exe" else "ffmpeg"
        sequenceOf(System.getProperty("stickerlab.ffmpeg"))
            .plus(System.getProperty("user.dir")?.let { File(it, exe).path })
            .plus(System.getenv("PATH").orEmpty().split(File.pathSeparatorChar).map { File(it, exe).path })
            .filterNotNull()
            .firstOrNull { File(it).canExecute() }
    }

    val available: Boolean get() = ffmpeg != null

    suspend fun write(images: Map<String, Bitmap>, doc0: AnimDoc, file: File, loops: Int, progress: (Float) -> Unit) {
        val exe = ffmpeg ?: throw IllegalStateException("Video export needs ffmpeg (install it and put it on the PATH, e.g. winget install ffmpeg)")
        val doc = Migration.upgrade(doc0)
        val o = doc.output
        val size = edge(o.size)
        val fps = 100f / o.delayCs.coerceAtLeast(1)
        val prepared = StickerCache({ images }) { el -> ceil(size * el.transform.size * el.transform.maxScale * 1.3f).toInt() }
        val renderer = FrameRenderer(size)
        val frame = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val flat = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val fc = Canvas(flat)
        val px = IntArray(size * size)
        val bytes = ByteBuffer.allocate(size * size * 4).order(ByteOrder.LITTLE_ENDIAN)
        val bitrate = max(1_500_000L, (size.toLong() * size * fps.roundToInt().coerceIn(1, 60) * 0.35).toLong())
        file.parentFile?.mkdirs()
        file.delete()
        val proc = ProcessBuilder(
            exe, "-hide_banner", "-loglevel", "error", "-y",
            "-f", "rawvideo", "-pix_fmt", "bgra", "-s", "${size}x$size", "-framerate", "%.4f".format(java.util.Locale.ROOT, fps), "-i", "-",
            "-c:v", "libx264", "-pix_fmt", "yuv420p", "-b:v", bitrate.toString(), "-g", fps.roundToInt().coerceAtLeast(1).toString(),
            "-movflags", "+faststart", file.absolutePath,
        ).redirectErrorStream(true).start()
        val log = StringBuilder()
        val reader = Thread { runCatching { proc.inputStream.bufferedReader().forEachLine { log.appendLine(it) } } }.apply { isDaemon = true; start() }
        try {
            proc.outputStream.buffered(1 shl 20).use { out ->
                val total = o.frames * loops
                var n = 0
                for (loop in 0 until loops) {
                    for (f in 0 until o.frames) {
                        coroutineContext.ensureActive()
                        renderer.render(prepared, doc, f / o.frames.toFloat(), frame)
                        fc.drawColor(o.matteArgb or (0xFF shl 24))
                        fc.drawBitmap(frame, 0f, 0f, null)
                        flat.getPixels(px, 0, size, 0, 0, size, size)
                        bytes.clear(); bytes.asIntBuffer().put(px)
                        out.write(bytes.array())
                        n++
                        progress(n / total.toFloat())
                    }
                }
            }
            val code = proc.waitFor()
            reader.join(2000)
            check(code == 0) { "ffmpeg failed ($code): ${log.toString().trim().take(400)}" }
        } catch (t: Throwable) {
            proc.destroyForcibly()
            file.delete()
            throw t
        }
    }

    private fun ch(p: Int, sh: Int) = (p shr sh) and 0xFF
    fun luma(p: Int): Int = ((66 * ch(p, 16) + 129 * ch(p, 8) + 25 * ch(p, 0) + 128) shr 8) + 16
    fun cb(r: Int, g: Int, b: Int): Int = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
    fun cr(r: Int, g: Int, b: Int): Int = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128

    fun fileName(title: String): String = GifExport.fileName(title).removeSuffix(".gif") + ".mp4"

    /** Copies [mp4] to Videos/StickerLab and returns its Uri. */
    fun saveToGallery(ctx: Context, mp4: File, name: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/StickerLab")
        }
        val r = ctx.contentResolver
        val uri = requireNotNull(r.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)) { "Could not create the file" }
        requireNotNull(r.openOutputStream(uri)) { "Cannot write the file" }.use { out -> mp4.inputStream().use { it.copyTo(out) } }
        return uri
    }
}
