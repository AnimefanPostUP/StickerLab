package android.graphics

import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.MipmapMode
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil
import kotlin.math.floor
import org.jetbrains.skia.Bitmap as SkBitmap
import org.jetbrains.skia.Canvas as SkCanvas
import org.jetbrains.skia.Image as SkImage
import org.jetbrains.skia.Paint as SkPaint
import org.jetbrains.skia.Rect as SkRect

/**
 * android.graphics.Bitmap on a Skia raster bitmap (premultiplied BGRA, or A8 for [Config.ALPHA_8]).
 * Pixels in and out ([getPixels], [setPixels], [getPixel]) are unpremultiplied ARGB ints, as on
 * Android. [image] is a snapshot for drawing, taken again only after the pixels changed
 * ([version]).
 */
class Bitmap internal constructor(private val skBitmap: SkBitmap, config: Config, mutable: Boolean) {
    enum class Config { ALPHA_8, RGB_565, ARGB_4444, ARGB_8888, RGBA_F16, HARDWARE, RGBA_1010102 }
    enum class CompressFormat(internal val sk: EncodedImageFormat) {
        JPEG(EncodedImageFormat.JPEG), PNG(EncodedImageFormat.PNG), WEBP(EncodedImageFormat.WEBP),
        WEBP_LOSSY(EncodedImageFormat.WEBP), WEBP_LOSSLESS(EncodedImageFormat.WEBP)
    }

    var config: Config = config
        private set
    var isMutable: Boolean = mutable
        private set
    var isRecycled = false
        private set
    var density: Int = 160

    /** Bumped on every change of the pixels. */
    @Volatile internal var version = 0L
        private set

    /** Handed to Compose (asImageBitmap): its pixels must stay alive. */
    @Volatile internal var shared = false

    internal fun touch() { version++ }

    /** For Compose: the pixels stay alive when the bitmap is recycled (Compose may still draw them). */
    fun shareWithCompose() { shared = true }

    /** The Skia pixels (for Compose and the desktop app). */
    val sk get() = skBitmap

    /** Marks the bitmap immutable (decoded images, as on Android). */
    internal fun freeze() { isMutable = false }

    val width: Int get() = sk.width
    val height: Int get() = sk.height
    val rowBytes: Int get() = sk.rowBytes
    val byteCount: Int get() = sk.rowBytes * sk.height
    val allocationByteCount: Int get() = byteCount
    val generationId: Int get() = version.toInt()
    val isPremultiplied: Boolean get() = true

    private var alpha = true
    fun hasAlpha(): Boolean = alpha && config != Config.RGB_565
    fun setHasAlpha(hasAlpha: Boolean) { alpha = hasAlpha }
    fun setPremultiplied(premultiplied: Boolean) {}
    fun hasMipMap() = false
    fun setHasMipMap(hasMipMap: Boolean) {}
    fun prepareToDraw() {}
    fun asShared(): Bitmap = this

    fun recycle() {
        if (isRecycled) return
        isRecycled = true
        synchronized(this) { cached?.close(); cached = null }
        if (!shared) sk.close()
    }

    // ---------------------------------------------------------------- drawing source

    private var cached: SkImage? = null
    private var cachedVersion = -1L

    /** The pixels as an image to draw (cached until they change). */
    @Synchronized
    internal fun image(): SkImage {
        check(!isRecycled) { "Canvas: trying to use a recycled bitmap $this" }
        val c = cached
        if (c != null && cachedVersion == version) return c
        c?.close()
        return SkImage.makeFromBitmap(sk).also { cached = it; cachedVersion = version }
    }

    private var ownCanvas: SkCanvas? = null
    internal fun skCanvas(): SkCanvas = ownCanvas ?: SkCanvas(sk).also { ownCanvas = it }

    // ---------------------------------------------------------------- pixels

    fun getPixel(x: Int, y: Int): Int {
        require(x in 0 until width && y in 0 until height) { "x / y out of range" }
        return if (config == Config.ALPHA_8) (sk.getAlphaf(x, y) * 255f + 0.5f).toInt() shl 24 else sk.getColor(x, y)
    }

    fun getPixels(pixels: IntArray, offset: Int, stride: Int, x: Int, y: Int, width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        require(x >= 0 && y >= 0 && x + width <= this.width && y + height <= this.height) { "region out of bounds" }
        val bytes = sk.readPixels(INFO.withWidthHeight(width, height), width * 4, x, y) ?: return
        val ib = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer()
        if (stride == width) ib.get(pixels, offset, width * height)
        else for (r in 0 until height) { ib.position(r * width); ib.get(pixels, offset + r * stride, width) }
    }

    fun setPixels(pixels: IntArray, offset: Int, stride: Int, x: Int, y: Int, width: Int, height: Int) {
        check(isMutable) { "Bitmap is immutable" }
        if (width <= 0 || height <= 0) return
        require(x >= 0 && y >= 0 && x + width <= this.width && y + height <= this.height) { "region out of bounds" }
        val bb = ByteBuffer.allocate(width * height * 4).order(ByteOrder.LITTLE_ENDIAN)
        val ib = bb.asIntBuffer()
        if (stride == width) ib.put(pixels, offset, width * height)
        else for (r in 0 until height) ib.put(pixels, offset + r * stride, width)
        val src = SkBitmap()
        src.installPixels(INFO.withWidthHeight(width, height), bb.array(), width * 4)
        skCanvas().writePixels(src, x, y)
        src.close()
        touch()
    }

    fun setPixel(x: Int, y: Int, color: Int) = setPixels(intArrayOf(color), 0, 1, x, y, 1, 1)

    fun eraseColor(c: Int) {
        check(isMutable) { "Bitmap is immutable" }
        sk.erase(c)
        touch()
    }

    /** Android's raw layout: RGBA premultiplied bytes, or one alpha byte per pixel for ALPHA_8. */
    private fun rawInfo(): ImageInfo =
        if (config == Config.ALPHA_8) ImageInfo(width, height, ColorType.ALPHA_8, ColorAlphaType.PREMUL)
        else INFO_PREMUL_RGBA.withWidthHeight(width, height)

    private val rawBpp: Int get() = if (config == Config.ALPHA_8) 1 else 4

    fun copyPixelsToBuffer(dst: java.nio.Buffer) {
        val bytes = sk.readPixels(rawInfo(), width * rawBpp, 0, 0) ?: return
        when (dst) {
            is ByteBuffer -> dst.put(bytes)
            is java.nio.IntBuffer -> dst.put(ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder()).asIntBuffer())
            is java.nio.ShortBuffer -> dst.put(ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder()).asShortBuffer())
            else -> throw UnsupportedOperationException()
        }
    }

    fun copyPixelsFromBuffer(src: java.nio.Buffer) {
        check(isMutable) { "Bitmap is immutable" }
        val bytes = ByteArray(width * height * rawBpp)
        when (src) {
            is ByteBuffer -> src.get(bytes)
            is java.nio.IntBuffer -> ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder()).asIntBuffer().put(src)
            is java.nio.ShortBuffer -> ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder()).asShortBuffer().put(src)
            else -> throw UnsupportedOperationException()
        }
        val b = SkBitmap()
        b.installPixels(rawInfo(), bytes, width * rawBpp)
        skCanvas().writePixels(b, 0, 0)
        b.close()
        touch()
    }

    // ---------------------------------------------------------------- copies

    fun copy(config: Config, isMutable: Boolean): Bitmap {
        check(!isRecycled) { "Can't copy a recycled bitmap" }
        val out = blank(width, height, config, isMutable)
        out.skCanvas().writePixels(sk, 0, 0)
        out.alpha = alpha
        out.touch()
        return out
    }

    fun extractAlpha(): Bitmap {
        val out = blank(width, height, Config.ALPHA_8, true)
        out.skCanvas().writePixels(sk, 0, 0)
        out.touch()
        return out
    }

    fun extractAlpha(paint: Paint?, offsetXY: IntArray?): Bitmap {
        offsetXY?.let { it[0] = 0; it[1] = 0 }
        val mf = paint?.maskFilter ?: return extractAlpha()
        // the mask filter widens the alpha: draw it into a padded A8 bitmap
        val pad = 64
        val out = blank(width + 2 * pad, height + 2 * pad, Config.ALPHA_8, true)
        val p = SkPaint().apply { maskFilter = mf.sk; isAntiAlias = true }
        out.skCanvas().drawImage(image(), pad.toFloat(), pad.toFloat(), p)
        offsetXY?.let { it[0] = -pad; it[1] = -pad }
        out.touch()
        return out
    }

    fun sameAs(other: Bitmap?): Boolean {
        if (other == null || other.width != width || other.height != height || other.config != config) return false
        val a = IntArray(width * height); val b = IntArray(width * height)
        getPixels(a, 0, width, 0, 0, width, height); other.getPixels(b, 0, width, 0, 0, width, height)
        return a.contentEquals(b)
    }

    fun compress(format: CompressFormat, quality: Int, stream: OutputStream): Boolean {
        val q = if (format == CompressFormat.WEBP_LOSSLESS) 100 else quality.coerceIn(0, 100)
        val data = image().encodeToData(format.sk, q) ?: return false
        stream.write(data.bytes)
        return true
    }

    override fun toString() = "Bitmap(${width}x$height $config)"

    companion object {
        private val INFO = ImageInfo(1, 1, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL)
        private val INFO_PREMUL_RGBA = ImageInfo(1, 1, ColorType.RGBA_8888, ColorAlphaType.PREMUL)

        internal fun blank(width: Int, height: Int, config: Config, mutable: Boolean): Bitmap {
            require(width > 0 && height > 0) { "width and height must be > 0" }
            val info = if (config == Config.ALPHA_8) ImageInfo(width, height, ColorType.ALPHA_8, ColorAlphaType.PREMUL)
            else ImageInfo(width, height, ColorType.N32, ColorAlphaType.PREMUL)
            val b = SkBitmap()
            check(b.allocPixels(info)) { "Out of memory: bitmap $width x $height" }
            b.erase(0)
            return Bitmap(b, if (config == Config.HARDWARE) Config.ARGB_8888 else config, mutable)
        }

        /** A bitmap around decoded Skia pixels (converted to premultiplied N32). */
        internal fun wrap(src: SkBitmap, mutable: Boolean): Bitmap {
            if (src.colorType == ColorType.N32 && src.alphaType == ColorAlphaType.PREMUL) return Bitmap(src, Config.ARGB_8888, mutable)
            val out = blank(src.width, src.height, Config.ARGB_8888, mutable)
            out.skCanvas().writePixels(src, 0, 0)
            src.close()
            return out
        }

        /** A mutable copy of Skia pixels. */
        @JvmStatic fun fromSkia(src: SkBitmap): Bitmap {
            val out = blank(src.width, src.height, Config.ARGB_8888, true)
            out.skCanvas().writePixels(src, 0, 0)
            out.touch()
            return out
        }

        @JvmStatic fun createBitmap(width: Int, height: Int, config: Config): Bitmap = blank(width, height, config, true)
        @JvmStatic fun createBitmap(width: Int, height: Int, config: Config, hasAlpha: Boolean): Bitmap =
            blank(width, height, config, true).also { it.alpha = hasAlpha }

        @JvmStatic fun createBitmap(colors: IntArray, width: Int, height: Int, config: Config): Bitmap =
            createBitmap(colors, 0, width, width, height, config)

        @JvmStatic fun createBitmap(colors: IntArray, offset: Int, stride: Int, width: Int, height: Int, config: Config): Bitmap {
            val b = blank(width, height, config, true)
            b.setPixels(colors, offset, stride, 0, 0, width, height)
            b.isMutable = false
            return b
        }

        @JvmStatic fun createBitmap(src: Bitmap): Bitmap = createBitmap(src, 0, 0, src.width, src.height)

        @JvmStatic fun createBitmap(source: Bitmap, x: Int, y: Int, width: Int, height: Int): Bitmap =
            createBitmap(source, x, y, width, height, null, false)

        /** As on Android: a region of [source], transformed by [m]; [source] itself when nothing changes. */
        @JvmStatic fun createBitmap(source: Bitmap, x: Int, y: Int, width: Int, height: Int, m: Matrix?, filter: Boolean): Bitmap {
            require(x >= 0 && y >= 0 && x + width <= source.width && y + height <= source.height) { "region out of bounds" }
            require(width > 0 && height > 0) { "width and height must be > 0" }
            if (!source.isMutable && x == 0 && y == 0 && width == source.width && height == source.height && (m == null || m.isIdentity)) return source
            val cfg = if (source.config == Config.ALPHA_8) Config.ALPHA_8 else Config.ARGB_8888
            if (m == null || m.isIdentity) {
                val out = blank(width, height, cfg, true)
                val sub = SkBitmap()
                if (source.sk.extractSubset(sub, org.jetbrains.skia.IRect.makeXYWH(x, y, width, height))) {
                    out.skCanvas().writePixels(sub, 0, 0)
                }
                sub.close()
                out.touch()
                return out
            }
            val srcR = RectF(0f, 0f, width.toFloat(), height.toFloat())
            val dstR = RectF()
            m.mapRect(dstR, srcR)
            val w = ceil(dstR.right).toInt() - floor(dstR.left).toInt()
            val h = ceil(dstR.bottom).toInt() - floor(dstR.top).toInt()
            val out = blank(w.coerceAtLeast(1), h.coerceAtLeast(1), cfg, true)
            val c = out.skCanvas()
            c.save()
            c.translate(-floor(dstR.left), -floor(dstR.top))
            c.concat(m.sk33())
            val p = SkPaint().apply { isAntiAlias = !m.rectStaysRect() }
            val sampling = if (filter) FilterMipmap(FilterMode.LINEAR, MipmapMode.NONE) else FilterMipmap(FilterMode.NEAREST, MipmapMode.NONE)
            c.drawImageRect(source.image(), SkRect.makeXYWH(x.toFloat(), y.toFloat(), width.toFloat(), height.toFloat()),
                SkRect.makeWH(width.toFloat(), height.toFloat()), sampling, p, true)
            c.restore()
            out.touch()
            return out
        }

        @JvmStatic fun createScaledBitmap(src: Bitmap, dstWidth: Int, dstHeight: Int, filter: Boolean): Bitmap {
            if (dstWidth == src.width && dstHeight == src.height && !src.isMutable) return src
            val cfg = if (src.config == Config.ALPHA_8) Config.ALPHA_8 else Config.ARGB_8888
            val out = blank(dstWidth, dstHeight, cfg, true)
            val sampling = if (filter) FilterMipmap(FilterMode.LINEAR, MipmapMode.NONE) else FilterMipmap(FilterMode.NEAREST, MipmapMode.NONE)
            out.skCanvas().drawImageRect(src.image(), SkRect.makeWH(src.width.toFloat(), src.height.toFloat()),
                SkRect.makeWH(dstWidth.toFloat(), dstHeight.toFloat()), sampling, SkPaint(), true)
            out.touch()
            return out
        }
    }
}
