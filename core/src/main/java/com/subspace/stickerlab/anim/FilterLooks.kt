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
        // bleach bypass: half the color, harder contrast
        12 -> concat(ColorMatrices.saturation(0.45f), ColorMatrices.contrastBrightness(0.4f, -0.04f))
        // teal shadows, orange skin
        13 -> concat(m(1.1f, 0.05f, -0.1f, 0f, 6f, -0.05f, 1.02f, 0.05f, 0f, 2f, -0.12f, 0.1f, 1.05f, 0f, 14f, 0f, 0f, 0f, 1f, 0f), ColorMatrices.saturation(1.15f), ColorMatrices.contrastBrightness(0.12f, 0f))
        // lomo: punchy, saturated, a little cross-processed
        14 -> concat(ColorMatrices.saturation(1.45f), ColorMatrices.contrastBrightness(0.35f, 0f), m(1.05f, 0f, 0f, 0f, 4f, 0f, 1.05f, 0f, 0f, 6f, 0f, 0f, 0.92f, 0f, 0f, 0f, 0f, 0f, 1f, 0f))
        // day for night: dark and blue
        15 -> concat(ColorMatrices.saturation(0.5f), m(0.45f, 0f, 0f, 0f, 0f, 0f, 0.55f, 0f, 0f, 4f, 0f, 0f, 0.85f, 0f, 22f, 0f, 0f, 0f, 1f, 0f))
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

/** The pixel moves of the distortion effects (fisheye, twirl, ripple) and the fuzz scatter. */
object Warp {
    const val BULGE = 0
    const val TWIRL = 1
    const val RIPPLE = 2

    /**
     * Where the pixel at ([x], [y]) takes its color from (into [out]); false = from itself
     * (outside the [radius] around ([cx], [cy])). See [Effects.remap] for [a] / [b] / [c]; [form] = one of [com.subspace.stickerlab.data.WARP_FORMS], [even] = how strong ripples still are at the rim.
     */
    fun source(kind: Int, x: Float, y: Float, cx: Float, cy: Float, radius: Float, a: Float, b: Float, c: Float, out: FloatArray, form: Int = 0, even: Float = 0f): Boolean {
        // (a bar works along one axis only)
        val dx = if (form == 5) 0f else x - cx; val dy = if (form == 4) 0f else y - cy
        val r = if (form in 1..3) shapeLen(dx, dy, form) else kotlin.math.hypot(dx, dy)
        if (r >= radius || r < 1e-4f) return false
        val nr = r / radius
        when (kind) {
            BULGE -> {
                val k = radius * Math.pow(nr.toDouble(), a.toDouble()).toFloat() / r
                out[0] = if (form == 5) x else cx + dx * k; out[1] = if (form == 4) y else cy + dy * k
            }
            TWIRL -> {
                val f = 1f - nr
                val th = Math.toRadians(a.toDouble()) * f * f
                val cs = kotlin.math.cos(th).toFloat(); val sn = kotlin.math.sin(th).toFloat()
                out[0] = cx + dx * cs - dy * sn; out[1] = cy + dx * sn + dy * cs
            }
            else -> {
                val off = a * kotlin.math.sin(TAU * (r / b - c)) * (1f - nr * (1f - even))
                out[0] = x + dx / r * off; out[1] = y + dy / r * off
            }
        }
        return true
    }

    /** Fuzz: how far pixel ([x], [y]) takes its color from (into [out]); strands = lined-up hair. */
    fun scatterOffset(x: Int, y: Int, seed: Int, radius: Float, strands: Boolean, out: FloatArray) {
        val ang: Float
        val len: Float
        if (strands) {
            ang = TAU * hash01(x / 6, y / 6, seed) + 0.6f * (hash01(x, y, seed + 3) - 0.5f)
            len = radius * hash01(x, y, seed + 1)
        } else {
            ang = TAU * hash01(x, y, seed)
            len = radius * kotlin.math.sqrt(hash01(x, y, seed + 1))
        }
        out[0] = len * kotlin.math.cos(ang); out[1] = len * kotlin.math.sin(ang)
    }
}

/** Tiles of the LED, Screen and Fog effects (made once, kept). */
object Screens {
    private val tiles = HashMap<String, Bitmap>()

    private fun cached(key: String, make: () -> Bitmap): Bitmap = synchronized(tiles) { if (tiles.size > 200) tiles.clear(); tiles.getOrPut(key, make) }

    /** One LED cell (48 px): a round or square light, or red / green / blue bars; transparent around. */
    fun ledTile(look: Int, dot: Float, gx: Float = 1f, gy: Float = 1f): Bitmap {
        val d = (dot.coerceIn(0.2f, 1f) * 20).toInt() / 20f
        // in cells that are not as wide as high: the light at its own size and proportions, the cell around it
        if (gx != 1f || gy != 1f) return cached("led$look/$d/$gx/$gy") {
            val light = ledTile(look, dot); val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            android.graphics.Canvas(b).drawBitmap(
                light, null, android.graphics.RectF(48f - 48f / gx, 48f - 48f / gy, 48f + 48f / gx, 48f + 48f / gy), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG or android.graphics.Paint.ANTI_ALIAS_FLAG),
            )
            b
        }
        return cached("led$look/$d") {
            val n = 48
            val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(b)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
            val r = n / 2f * d
            when (look) {
                1 -> c.drawRoundRect(n / 2f - r, n / 2f - r, n / 2f + r, n / 2f + r, r * 0.2f, r * 0.2f, p)
                2 -> {
                    val bw = n / 3f
                    listOf(0xFFFF2020.toInt(), 0xFF20FF20.toInt(), 0xFF3030FF.toInt()).forEachIndexed { i, col ->
                        p.color = col
                        val cx = bw * (i + 0.5f)
                        c.drawRoundRect(cx - bw / 2 * d, n / 2f - r, cx + bw / 2 * d, n / 2f + r, bw * 0.2f, bw * 0.2f, p)
                    }
                }
                0 -> c.drawCircle(n / 2f, n / 2f, r, p)
                // the shapes of [CellShapes], smoothed over one tile pixel (looks 3.. are shapes 2..)
                else -> b.setPixels(IntArray(n * n) { i ->
                    val sd = CellShapes.sdOf(if (look >= com.subspace.stickerlab.data.ParamPick.BASE) look else look - 1, (i % n + 0.5f) / n - 0.5f, (i / n + 0.5f) / n - 0.5f, d * 0.6f)
                    android.graphics.Color.argb((255 * (0.5f - sd * n).coerceIn(0f, 1f)).toInt(), 255, 255, 255)
                }, 0, n, 0, 0, n, n)
            }
            b
        }
    }

    /** Screen sub-pixels (30 px): red, green and blue columns and a dark row, mixed toward white by 1 − [amount]. */
    fun subpixels(amount: Float): Bitmap {
        val a = (amount.coerceIn(0f, 1f) * 10).toInt() / 10f
        return cached("sub$a") {
            val n = 30
            fun mix(col: Int) = Gradients.lerpArgb(0xFFFFFFFF.toInt(), col, a)
            val px = IntArray(n * n) { i ->
                val x = i % n; val y = i / n
                when {
                    y >= n - 4 -> mix(0xFF303030.toInt())
                    x < 10 -> mix(0xFFFF3030.toInt())
                    x < 20 -> mix(0xFF30FF30.toInt())
                    else -> mix(0xFF4040FF.toInt())
                }
            }
            Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888)
        }
    }

    /** Seamless cloud noise (256 px, alpha only): several octaves of smooth value noise; [contrast] = wispier. */
    fun fogTile(contrast: Float): Bitmap {
        val k = (contrast.coerceIn(0f, 1f) * 10).toInt()
        return cached("fog$k") {
            val n = 256
            val rng = Rng(4242)
            val octaves = listOf(4, 8, 16, 32, 64)
            val grids = octaves.map { g -> FloatArray(g * g) { rng.next() } }
            val v = FloatArray(n * n)
            for (y in 0 until n) for (x in 0 until n) {
                var sum = 0f; var amp = 0.5f; var norm = 0f
                octaves.forEachIndexed { o, g ->
                    val fx = x * g / n.toFloat(); val fy = y * g / n.toFloat()
                    val x0 = fx.toInt(); val y0 = fy.toInt()
                    val tx = fx - x0; val ty = fy - y0
                    val sx = tx * tx * (3 - 2 * tx); val sy = ty * ty * (3 - 2 * ty)
                    val gr = grids[o]
                    fun at(i: Int, j: Int) = gr[(j % g) * g + (i % g)]
                    val a0 = at(x0, y0) + (at(x0 + 1, y0) - at(x0, y0)) * sx
                    val a1 = at(x0, y0 + 1) + (at(x0 + 1, y0 + 1) - at(x0, y0 + 1)) * sx
                    sum += (a0 + (a1 - a0) * sy) * amp
                    norm += amp
                    amp *= 0.5f
                }
                v[y * n + x] = sum / norm
            }
            val gain = 1.2f + k * 0.35f
            val bytes = ByteArray(n * n) { i ->
                val c = ((v[i] - 0.5f) * gain * 2f + 0.5f).coerceIn(0f, 1f)
                (c * c * (3 - 2 * c) * 255).toInt().toByte()
            }
            Bitmap.createBitmap(n, n, Bitmap.Config.ALPHA_8).apply { copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(bytes)) }
        }
    }
}
