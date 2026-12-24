package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import com.subspace.stickerlab.data.KeySettings
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The sticker ready for drawing: [sticker] with the color key applied, and [keyMask] (alpha =
 * what the key removed) for patterns shown in the keyed-out area. Both have the same size.
 */
class PreparedSticker private constructor(
    private val made: Lazy<Bitmap>, val width: Int, val height: Int, val keyMask: Bitmap?,
    /** Text pictures: the long edge they were drawn for ([TextPictures.layout]). */ val edge: Int,
    /** A frame cut out of a spritesheet ([SpriteSheets.frame]): the whole prepared sheet (particles pick their own cells). */
    val sheetOf: PreparedSticker?,
    /** The sheet's grid and timing when this is one of its frames. */
    val sheet: com.subspace.stickerlab.data.SpriteSheet?,
) {
    constructor(
        sticker: Bitmap, keyMask: Bitmap?, edge: Int = 0, sheetOf: PreparedSticker? = null,
        sheet: com.subspace.stickerlab.data.SpriteSheet? = null,
    ) : this(lazyOf(sticker), sticker.width, sticker.height, keyMask, edge, sheetOf, sheet)

    /** A picture of a known size that is only drawn ([make]) when it is first used ([com.subspace.stickerlab.art.ArtPictures]). */
    constructor(width: Int, height: Int, edge: Int, make: () -> Bitmap) : this(lazy(make), width, height, null, edge, null, null)

    val sticker: Bitmap get() = made.value
    /** [sticker] exists already. */
    val drawn: Boolean get() = made.isInitialized()
}

object StickerPrep {
    /**
     * Scales [src] so its long edge is at most [edge] (in halving steps: no aliasing on large
     * downscales) and applies the color [key].
     */
    fun prepare(src: Bitmap, edge: Int, key: KeySettings): PreparedSticker {
        val scaled = scaleTo(src, edge)
        if (!key.on) return PreparedSticker(scaled, null)
        return applyKey(scaled, key)
    }

    fun scaleTo(src: Bitmap, edge: Int): Bitmap {
        var b = src
        val long = max(src.width, src.height)
        if (long <= edge) return src
        while (max(b.width, b.height) > edge * 2) {
            b = Bitmap.createScaledBitmap(b, (b.width / 2).coerceAtLeast(1), (b.height / 2).coerceAtLeast(1), true)
        }
        val s = edge.toFloat() / max(b.width, b.height)
        return Bitmap.createScaledBitmap(b, (b.width * s).roundToInt().coerceAtLeast(1), (b.height * s).roundToInt().coerceAtLeast(1), true)
    }

    /** How much of the key a pixel is (0 = keep, 1 = remove), from its color distance. */
    private fun removal(d: Float, tol: Float, soft: Float): Float = when {
        d <= tol -> 1f
        d >= tol + soft -> 0f
        else -> {
            val x = 1f - (d - tol) / soft
            x * x * (3f - 2f * x)
        }
    }

    private fun applyKey(src: Bitmap, key: KeySettings): PreparedSticker {
        val w = src.width; val h = src.height; val n = w * h
        val px = IntArray(n)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val kr = (key.colorArgb shr 16) and 0xFF
        val kg = (key.colorArgb shr 8) and 0xFF
        val kb = key.colorArgb and 0xFF
        val tol = key.tolerance * 0.55f
        val soft = 0.01f + key.softness * 0.3f
        val rem = FloatArray(n)
        val inv = 1f / (255f * sqrt(3f))
        for (i in 0 until n) {
            val c = px[i]
            if ((c ushr 24) == 0) continue
            val dr = ((c shr 16) and 0xFF) - kr
            val dg = ((c shr 8) and 0xFF) - kg
            val db = (c and 0xFF) - kb
            val d = sqrt((dr * dr + dg * dg + db * db).toFloat()) * inv
            val r = removal(d, tol, soft)
            rem[i] = if (key.invert) 1f - r else r
        }
        if (key.contiguous && !key.invert) {
            // keep only the key color that is connected to the outside (transparency or the image edge)
            val reach = BooleanArray(n)
            val queue = IntArray(n)
            var head = 0; var tail = 0
            fun seed(i: Int) {
                if (!reach[i] && rem[i] > 0f) { reach[i] = true; queue[tail++] = i }
            }
            for (i in 0 until n) {
                val x = i % w; val y = i / w
                if ((px[i] ushr 24) < 16) {
                    reach[i] = true; queue[tail++] = i // transparency: the outside
                } else if (x == 0 || y == 0 || x == w - 1 || y == h - 1) {
                    seed(i)
                }
            }
            while (head < tail) {
                val i = queue[head++]
                val x = i % w; val y = i / w
                if (x > 0) seed(i - 1)
                if (x < w - 1) seed(i + 1)
                if (y > 0) seed(i - w)
                if (y < h - 1) seed(i + w)
            }
            for (i in 0 until n) if (!reach[i]) rem[i] = 0f
        }
        val out = IntArray(n)
        val mask = IntArray(n)
        for (i in 0 until n) {
            val c = px[i]
            val a = c ushr 24
            val r = rem[i]
            if (r <= 0f) { out[i] = c; continue }
            val na = (a * (1f - r)).roundToInt()
            mask[i] = (a * r).roundToInt().coerceIn(0, 255) shl 24
            if (na <= 0) continue
            var cr = (c shr 16) and 0xFF; var cg = (c shr 8) and 0xFF; var cb = c and 0xFF
            if (!key.invert && r < 1f) {
                // soft edge = mix of sticker and key color: take the key color back out (no halo)
                val f = 1f / (1f - r)
                cr = ((cr - r * kr) * f).roundToInt().coerceIn(0, 255)
                cg = ((cg - r * kg) * f).roundToInt().coerceIn(0, 255)
                cb = ((cb - r * kb) * f).roundToInt().coerceIn(0, 255)
            }
            out[i] = (na shl 24) or (cr shl 16) or (cg shl 8) or cb
        }
        val sticker = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        sticker.setPixels(out, 0, w, 0, 0, w, h)
        val keyMask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        keyMask.setPixels(mask, 0, w, 0, 0, w, h)
        return PreparedSticker(sticker, keyMask)
    }

    /** Color of [src] at normalized ([nx], [ny]), or null outside / fully transparent. */
    fun sample(src: Bitmap, nx: Float, ny: Float): Int? {
        val x = (nx * src.width).toInt(); val y = (ny * src.height).toInt()
        if (x !in 0 until src.width || y !in 0 until src.height) return null
        val c = src.getPixel(x, y)
        return if ((c ushr 24) < 16) null else c or (0xFF shl 24)
    }
}

/**
 * Prepared pictures of a scene's stickers ([images] by file name), cached per picture, key and
 * size. [edgeFor] = the long edge an element needs (pixels).
 */
class StickerCache(
    private val images: () -> Map<String, Bitmap>,
    private val edgeFor: (com.subspace.stickerlab.data.Element) -> Int,
) : StickerSource {
    private data class K(val image: String, val key: KeySettings, val edge: Int)
    /**
     * Least recently used first: dragging a size or key slider makes new pictures of one sticker;
     * only old ones are let go, the other stickers keep theirs (and so their kept layers, whose
     * keys name the picture, see [ElementKeys.serial]).
     */
    private val cache = object : LinkedHashMap<K, PreparedSticker>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, PreparedSticker>?) = size > MAX_ENTRIES
    }

    /** Counts [clear]s: pictures handed out before may be out of date. */
    @Volatile var generation = 0
        private set

    @Synchronized
    override fun get(el: com.subspace.stickerlab.data.Element): PreparedSticker? {
        val src = images()[el.image] ?: return null
        // sizes in steps, so dragging the size slider does not re-key every frame
        // a spritesheet: each frame needs the edge, so the sheet that many cells more
        val cells = if (el.sheet.active) max(el.sheet.cols, el.sheet.rows).coerceAtLeast(1) else 1
        val want = (edgeFor(el) * cells).coerceAtLeast(16)
        val edge = (Math.ceil(want / 64.0) * 64).toInt().coerceAtMost(max(src.width, src.height))
        val key = el.effectiveKey
        val k = K(el.image, key, edge)
        cache[k]?.let { return it }
        return StickerPrep.prepare(src, edge, key).also { cache[k] = it }
    }

    @Synchronized
    fun clear() { cache.clear(); generation++ }

    private companion object {
        const val MAX_ENTRIES = 24
    }
}
