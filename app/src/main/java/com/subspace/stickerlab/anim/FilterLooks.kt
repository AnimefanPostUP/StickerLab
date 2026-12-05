package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import com.subspace.stickerlab.data.Filters
import com.subspace.stickerlab.data.Gradients

/**
 * The looks of the Photo filter effect ([Filters.LOOKS], by index): a color matrix, or for the
 * looks that recolor by brightness (night vision, thermal) a color per brightness.
 */
object FilterLooks {
    private fun m(vararg v: Float) = ColorMatrix(v)

    private fun concat(vararg ms: ColorMatrix) = ColorMatrix().apply { ms.forEach { postConcat(it) } }

    private val SEPIA = m(
        0.393f, 0.769f, 0.189f, 0f, 0f,
        0.349f, 0.686f, 0.168f, 0f, 0f,
        0.272f, 0.534f, 0.131f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )

    fun matrix(look: Int): ColorMatrix = when (look) {
        0 -> ColorMatrices.saturation(0f)
        1 -> SEPIA
        2 -> m(1.08f, 0f, 0f, 0f, 12f, 0f, 1.02f, 0f, 0f, 4f, 0f, 0f, 0.86f, 0f, -6f, 0f, 0f, 0f, 1f, 0f)
        3 -> m(0.9f, 0f, 0f, 0f, -4f, 0f, 1.0f, 0f, 0f, 4f, 0f, 0f, 1.12f, 0f, 14f, 0f, 0f, 0f, 1f, 0f)
        // vintage: half sepia, softer contrast, lifted blacks, a little green in the shadows
        4 -> concat(ColorMatrices.lerp(ColorMatrix(), SEPIA, 0.5f), ColorMatrices.contrastBrightness(-0.2f, 0.05f), m(1f, 0f, 0f, 0f, 8f, 0f, 1f, 0f, 0f, 12f, 0f, 0f, 0.92f, 0f, 6f, 0f, 0f, 0f, 1f, 0f))
        5 -> concat(ColorMatrices.saturation(0f), ColorMatrices.contrastBrightness(0.45f, -0.1f))
        8 -> m(
            1.438f, -0.062f, -0.062f, 0f, -8f,
            -0.122f, 1.378f, -0.122f, 0f, 5f,
            -0.016f, -0.016f, 1.483f, 0f, -8f,
            0f, 0f, 0f, 1f, 0f,
        )
        9 -> concat(m(1.12f, 0f, 0f, 0f, -6f, 0f, 1.08f, 0f, 0f, 4f, 0f, 0f, 0.75f, 0f, 38f, 0f, 0f, 0f, 1f, 0f), ColorMatrices.contrastBrightness(0.15f, 0f))
        10 -> concat(ColorMatrices.saturation(0.7f), ColorMatrices.contrastBrightness(-0.35f, 0.12f))
        // infrared: green (plants) turns bright, red / blue swapped a bit
        11 -> m(
            -0.2f, 1.2f, 0.1f, 0f, 10f,
            0.1f, 0.9f, 0.1f, 0f, 0f,
            0.6f, -0.2f, 0.5f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
        else -> ColorMatrix()
    }

    private val NIGHT = ramp(0xFF001200, 0xFF0B5E12, 0xFF46E04A, 0xFFD8FFC8)
    private val THERMAL = ramp(0xFF050020, 0xFF3A0A8A, 0xFFB0127C, 0xFFF0401A, 0xFFFFB000, 0xFFFFFFC8)

    /** A color per brightness for the looks that need one, else null (a [matrix] look). */
    fun lut(look: Int): IntArray? = when (look) {
        6 -> NIGHT
        7 -> THERMAL
        else -> null
    }

    private fun ramp(vararg c: Long): IntArray {
        val stops = Gradients.even(c.map { it.toInt() })
        return IntArray(256) { Gradients.colorAt(stops, it / 255f) }
    }
}

/** Tiles of random grain for the Noise effect (one per seed and gray / colored). */
object Noise {
    const val TILE = 256

    private val tiles = object : LinkedHashMap<Int, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Bitmap>?) = size > 16
    }

    fun tile(seed: Int, mono: Boolean): Bitmap = synchronized(tiles) {
        tiles.getOrPut(seed * 2 + if (mono) 1 else 0) {
            val r = Rng(seed * 7919 + 17)
            val px = IntArray(TILE * TILE) {
                // around middle gray, so Overlay leaves the picture's brightness as it was
                fun v() = (128 + (r.next() + r.next() + r.next() - 1.5f) * 150f).toInt().coerceIn(0, 255)
                if (mono) { val g = v(); (0xFF shl 24) or (g shl 16) or (g shl 8) or g }
                else (0xFF shl 24) or (v() shl 16) or (v() shl 8) or v()
            }
            Bitmap.createBitmap(px, TILE, TILE, Bitmap.Config.ARGB_8888)
        }
    }
}
