package android.graphics

import android.content.ContentResolver
import android.net.Uri
import android.util.Size
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedOrigin
import java.io.File
import java.io.InputStream
import kotlin.math.max

/** Decoding with Skia (PNG, JPEG, WebP, GIF, BMP, ICO, …). */
internal object Decode {
    class Header(val width: Int, val height: Int, val mime: String, val origin: EncodedOrigin)

    fun header(bytes: ByteArray): Header? = runCatching {
        Codec.makeFromData(Data.makeFromBytes(bytes)).use { c ->
            val swap = c.encodedOrigin.swapsWidthHeight()
            Header(if (swap) c.height else c.width, if (swap) c.width else c.height, "image/" + c.encodedImageFormat.name.lowercase(), c.encodedOrigin)
        }
    }.getOrNull()

    /** The first frame, unpremultiplied as decoded; [orient] = turned as the EXIF data says. */
    fun decode(bytes: ByteArray, mutable: Boolean, orient: Boolean): Bitmap? = runCatching {
        Codec.makeFromData(Data.makeFromBytes(bytes)).use { c ->
            val b = Bitmap.wrap(c.readPixels(), true)
            val o = if (orient) c.encodedOrigin else EncodedOrigin.TOP_LEFT
            val out = if (o == EncodedOrigin.TOP_LEFT) b else oriented(b, o)
            out.touch()
            if (!mutable) out.freeze()
            out
        }
    }.getOrNull()

    private fun EncodedOrigin.swapsWidthHeight() =
        this == EncodedOrigin.LEFT_TOP || this == EncodedOrigin.RIGHT_TOP || this == EncodedOrigin.RIGHT_BOTTOM || this == EncodedOrigin.LEFT_BOTTOM

    private fun oriented(b: Bitmap, o: EncodedOrigin): Bitmap {
        val w = b.width.toFloat(); val h = b.height.toFloat()
        val m = Matrix()
        when (o) {
            EncodedOrigin.TOP_RIGHT -> m.setScale(-1f, 1f, w / 2, h / 2)
            EncodedOrigin.BOTTOM_RIGHT -> m.setRotate(180f, w / 2, h / 2)
            EncodedOrigin.BOTTOM_LEFT -> m.setScale(1f, -1f, w / 2, h / 2)
            EncodedOrigin.LEFT_TOP -> { m.setScale(-1f, 1f); m.postRotate(90f) }
            EncodedOrigin.RIGHT_TOP -> m.setRotate(90f)
            EncodedOrigin.RIGHT_BOTTOM -> { m.setScale(-1f, 1f); m.postRotate(-90f) }
            EncodedOrigin.LEFT_BOTTOM -> m.setRotate(-90f)
            else -> return b
        }
        return Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
    }
}

/** The decoding behind [BitmapFactory] (a Java class, so its results are platform types as on Android). */
object BitmapFactoryImpl {
    @JvmStatic fun decodeByteArray(data: ByteArray, offset: Int, length: Int, opts: BitmapFactory.Options?): Bitmap? {
        val bytes = if (offset == 0 && length == data.size) data else data.copyOfRange(offset, offset + length)
        // BitmapFactory leaves the EXIF orientation alone (as on Android)
        val h = Decode.header(bytes) ?: return null
        val raw = Codec.makeFromData(Data.makeFromBytes(bytes)).use { it.width to it.height }
        opts?.apply { outWidth = raw.first; outHeight = raw.second; outMimeType = h.mime; outConfig = Bitmap.Config.ARGB_8888 }
        if (opts?.inJustDecodeBounds == true) return null
        val bmp = Decode.decode(bytes, true, false) ?: return null
        val s = (opts?.inSampleSize ?: 1).coerceAtLeast(1)
        val out = if (s > 1) Bitmap.createScaledBitmap(bmp, max(1, bmp.width / s), max(1, bmp.height / s), true) else bmp
        opts?.apply { outWidth = out.width; outHeight = out.height }
        if (opts?.inMutable != true) out.freeze()
        return out
    }
}

/** android.graphics.ImageDecoder (turns images as their EXIF data says, as on Android). */
class ImageDecoder private constructor(val info: ImageInfo) {
    class Source internal constructor(internal val read: () -> ByteArray)

    class ImageInfo internal constructor(val size: Size, val mimeType: String) {
        val isAnimated: Boolean get() = mimeType == "image/gif" || mimeType == "image/webp"
    }

    fun interface OnHeaderDecodedListener {
        fun onHeaderDecoded(decoder: ImageDecoder, info: ImageInfo, source: Source)
    }

    class DecodeException(msg: String) : java.io.IOException(msg)

    var allocator: Int = ALLOCATOR_DEFAULT
    var isMutableRequired = false
    var memorySizePolicy = 1
    var isUnpremultipliedRequired = false
    private var target: Size? = null
    private var crop: Rect? = null

    fun setTargetSize(width: Int, height: Int) { target = Size(width, height) }
    fun setTargetSampleSize(sampleSize: Int) { target = Size(max(1, info.size.width / sampleSize), max(1, info.size.height / sampleSize)) }
    fun setCrop(subset: Rect?) { crop = subset }

    companion object {
        const val ALLOCATOR_DEFAULT = 0
        const val ALLOCATOR_SOFTWARE = 1
        const val ALLOCATOR_SHARED_MEMORY = 2
        const val ALLOCATOR_HARDWARE = 3

        @JvmStatic fun createSource(file: File): Source = Source { file.readBytes() }
        @JvmStatic fun createSource(cr: ContentResolver, uri: Uri): Source =
            Source { (cr.fileOf(uri) ?: throw java.io.FileNotFoundException(uri.toString())).readBytes() }
        @JvmStatic fun createSource(buffer: java.nio.ByteBuffer): Source =
            Source { ByteArray(buffer.remaining()).also { buffer.duplicate().get(it) } }
        @JvmStatic fun createSource(data: ByteArray): Source = Source { data }

        @JvmStatic fun decodeBitmap(src: Source): Bitmap = decodeBitmap(src, null)

        @JvmStatic fun decodeBitmap(src: Source, listener: OnHeaderDecodedListener?): Bitmap {
            val bytes = src.read()
            val h = Decode.header(bytes) ?: throw DecodeException("Not an image (or a format this build cannot read)")
            val dec = ImageDecoder(ImageInfo(Size(h.width, h.height), h.mime))
            listener?.onHeaderDecoded(dec, dec.info, src)
            var bmp = Decode.decode(bytes, true, true) ?: throw DecodeException("Decoding failed")
            dec.target?.let { t -> if (t.width != bmp.width || t.height != bmp.height) bmp = Bitmap.createScaledBitmap(bmp, t.width, t.height, true) }
            dec.crop?.let { c -> bmp = Bitmap.createBitmap(bmp, c.left, c.top, c.width(), c.height()) }
            if (!dec.isMutableRequired) bmp.freeze()
            return bmp
        }

        @JvmStatic fun decodeDrawable(src: Source): android.graphics.drawable.Drawable =
            android.graphics.drawable.AnimatedImageDrawable.decode(src.read())

        @JvmStatic fun decodeDrawable(src: Source, listener: OnHeaderDecodedListener?): android.graphics.drawable.Drawable = decodeDrawable(src)

        @JvmStatic fun isMimeTypeSupported(mimeType: String) = mimeType.startsWith("image/")
    }
}
