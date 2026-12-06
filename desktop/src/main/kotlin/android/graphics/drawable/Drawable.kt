package android.graphics.drawable

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect

/** android.graphics.drawable.Drawable (what the shared code draws). */
abstract class Drawable {
    val bounds = Rect()
    open val intrinsicWidth: Int get() = -1
    open val intrinsicHeight: Int get() = -1
    open var alpha: Int = 255

    fun setBounds(left: Int, top: Int, right: Int, bottom: Int) = bounds.set(left, top, right, bottom)
    fun setBounds(r: Rect) = bounds.set(r)

    abstract fun draw(canvas: Canvas)
}

/** android.graphics.drawable.Animatable */
interface Animatable {
    fun start()
    fun stop()
    val isRunning: Boolean
}

/** A drawable showing a bitmap. */
open class BitmapDrawable(val bitmap: Bitmap?) : Drawable() {
    override val intrinsicWidth: Int get() = bitmap?.width ?: -1
    override val intrinsicHeight: Int get() = bitmap?.height ?: -1
    override fun draw(canvas: Canvas) {
        val b = bitmap ?: return
        canvas.drawBitmap(b, null, android.graphics.RectF(bounds), android.graphics.Paint().also { it.alpha = alpha })
    }
}

/**
 * android.graphics.drawable.AnimatedImageDrawable: the frames of an animated GIF / WebP with their
 * durations ([frames], [durations]); [frameAt] picks the one showing at a time.
 */
class AnimatedImageDrawable internal constructor(val frames: List<Bitmap>, val durations: IntArray, val loops: Int) : Drawable(), Animatable {
    private var startedAt = 0L
    override var isRunning = false
        private set
    var repeatCount: Int = if (loops <= 0) REPEAT_INFINITE else loops

    override val intrinsicWidth: Int get() = frames.firstOrNull()?.width ?: -1
    override val intrinsicHeight: Int get() = frames.firstOrNull()?.height ?: -1
    val totalMs: Int = durations.sum().coerceAtLeast(1)

    override fun start() { if (!isRunning) { isRunning = true; startedAt = System.currentTimeMillis() } }
    override fun stop() { isRunning = false }

    /** The frame showing [ms] into the animation. */
    fun frameAt(ms: Long): Bitmap {
        var t = (ms % totalMs).toInt()
        for (i in frames.indices) { t -= durations[i]; if (t < 0) return frames[i] }
        return frames.last()
    }

    override fun draw(canvas: Canvas) {
        val f = if (isRunning) frameAt(System.currentTimeMillis() - startedAt) else frames.first()
        canvas.drawBitmap(f, null, android.graphics.RectF(bounds), android.graphics.Paint().also { it.alpha = alpha })
    }

    companion object {
        const val REPEAT_INFINITE = -1

        fun decode(bytes: ByteArray): AnimatedImageDrawable {
            val codec = org.jetbrains.skia.Codec.makeFromData(org.jetbrains.skia.Data.makeFromBytes(bytes))
            codec.use { c ->
                val n = c.frameCount.coerceAtLeast(1)
                val info = c.imageInfo
                val frames = ArrayList<Bitmap>(n)
                val durations = IntArray(n)
                val fi = if (n > 1) c.framesInfo else emptyArray()
                for (i in 0 until n) {
                    val sk = org.jetbrains.skia.Bitmap()
                    sk.allocPixels(info)
                    // frames that build on an earlier one start from it
                    val req = fi.getOrNull(i)?.requiredFrame ?: -1
                    if (req >= 0 && req < frames.size) {
                        val prev = frames[req]
                        org.jetbrains.skia.Canvas(sk).writePixels(prev.sk, 0, 0)
                        c.readPixels(sk, i, req)
                    } else c.readPixels(sk, i)
                    frames += Bitmap.wrap(sk, false)
                    durations[i] = (fi.getOrNull(i)?.duration ?: 100).coerceAtLeast(20)
                }
                return AnimatedImageDrawable(frames, durations, c.repetitionCount)
            }
        }
    }
}
