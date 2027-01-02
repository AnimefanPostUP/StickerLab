package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.subspace.stickerlab.data.SpriteSheet
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The built-in animated spritesheets for particles (the particle value "anim": 0 = none, else
 * number + 1 here): [FRAMES] frames each, drawn once in code and kept. Each loops. Projects keep
 * the number: only ever add at the end of [defs].
 */
object AnimSheets {
    const val COLS = 4
    const val FRAMES = COLS * COLS
    private const val CELL = 96

    /** The grid of every one of them. */
    val SHEET = SpriteSheet(on = true, cols = COLS, rows = COLS)

    class Def(
        val name: String, val category: String,
        /** Computed pixel by pixel instead of drawn: the color at x, y (-1..1, up negative) at phase p. */
        val pixel: ((x: Float, y: Float, p: Float) -> Int)? = null,
        val draw: Pen.(Float) -> Unit = {},
    )

    private val made = java.util.concurrent.ConcurrentHashMap<Int, Bitmap>()

    /** Sheet [id] (0 until [defs].size) as one picture, frames left to right, top to bottom. */
    fun bitmap(id: Int): Bitmap = made.getOrPut(id.coerceIn(0, defs.size - 1)) {
        val d = defs[id.coerceIn(0, defs.size - 1)]
        val bmp = Bitmap.createBitmap(CELL * COLS, CELL * COLS, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pen = Pen(c)
        d.pixel?.let { at ->
            val px = IntArray(CELL * CELL)
            for (f in 0 until FRAMES) {
                val p = f / FRAMES.toFloat()
                for (j in 0 until CELL) for (i in 0 until CELL) px[j * CELL + i] = at((i + 0.5f) / CELL * 2f - 1f, (j + 0.5f) / CELL * 2f - 1f, p)
                bmp.setPixels(px, 0, CELL, (f % COLS) * CELL, (f / COLS) * CELL, CELL, CELL)
            }
            return@getOrPut bmp
        }
        for (f in 0 until FRAMES) {
            val save = c.save()
            val x = (f % COLS) * CELL.toFloat(); val y = (f / COLS) * CELL.toFloat()
            c.clipRect(x, y, x + CELL, y + CELL)
            c.translate(x + CELL / 2f, y + CELL / 2f)
            // the drawings' unit: 1 = from the middle to near the edge
            c.scale(CELL * 0.46f, CELL * 0.46f)
            d.draw.invoke(pen, f / FRAMES.toFloat())
            c.restoreToCount(save)
        }
        bmp
    }

    /** What the drawings are made with: the middle is 0, 0; up is negative. */
    class Pen(private val c: Canvas) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val path = Path()
        private val rect = RectF()
        private val tau = (2 * PI).toFloat()

        /** A full turn's sine / cosine: [x] = 1 is once around. */
        fun s(x: Float) = sin(x * tau)
        fun k(x: Float) = cos(x * tau)
        fun frac(x: Float) = x - floor(x)
        /** A fixed scatter 0..1 for piece [i]. */
        fun rnd(i: Int, salt: Int = 0) = frac(sin((i * 127.1f + salt * 311.7f + 3.3f)) * 43758.547f)

        fun a(color: Long, alpha: Float = 1f): Int {
            val c0 = color.toInt()
            return (c0 and 0x00FFFFFF) or ((((c0 ushr 24) * alpha.coerceIn(0f, 1f)).toInt()) shl 24)
        }
        private fun fill(color: Int) = paint.apply { style = Paint.Style.FILL; this.color = color }
        private fun stroke(color: Int, w: Float) = paint.apply { style = Paint.Style.STROKE; strokeWidth = w; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; this.color = color }

        fun dot(x: Float, y: Float, r: Float, color: Int) { if (r > 0f) c.drawCircle(x, y, r, fill(color)) }
        /** A soft glow: rings fading outwards. */
        fun glow(x: Float, y: Float, r: Float, color: Int) {
            val alpha = color ushr 24
            for (i in 5 downTo 1) dot(x, y, r * i / 5f, (color and 0x00FFFFFF) or ((alpha * (6 - i) / 14) shl 24))
        }
        fun ring(x: Float, y: Float, r: Float, w: Float, color: Int) { if (r > 0f) c.drawCircle(x, y, r, stroke(color, w)) }
        fun line(x0: Float, y0: Float, x1: Float, y1: Float, w: Float, color: Int) = c.drawLine(x0, y0, x1, y1, stroke(color, w))
        fun arc(x: Float, y: Float, r: Float, from: Float, sweep: Float, w: Float, color: Int) {
            rect.set(x - r, y - r, x + r, y + r); c.drawArc(rect, from * 360f, sweep * 360f, false, stroke(color, w))
        }
        fun oval(x: Float, y: Float, rx: Float, ry: Float, color: Int) { rect.set(x - rx, y - ry, x + rx, y + ry); c.drawOval(rect, fill(color)) }
        fun box(x: Float, y: Float, rx: Float, ry: Float, color: Int) = c.drawRect(x - rx, y - ry, x + rx, y + ry, fill(color))
        /** A star of [n] points, [inner] = its waist, turned by [turn] (1 = once around). */
        fun star(x: Float, y: Float, r: Float, n: Int, inner: Float, turn: Float, color: Int) {
            path.reset()
            for (i in 0 until n * 2) {
                val a = turn + i / (n * 2f) - 0.25f; val rr = if (i % 2 == 0) r else r * inner
                if (i == 0) path.moveTo(x + rr * k(a), y + rr * s(a)) else path.lineTo(x + rr * k(a), y + rr * s(a))
            }
            path.close(); c.drawPath(path, fill(color))
        }
        fun poly(color: Int, vararg p: Float) {
            path.reset(); path.moveTo(p[0], p[1])
            for (i in 2 until p.size step 2) path.lineTo(p[i], p[i + 1])
            path.close(); c.drawPath(path, fill(color))
        }
        /** A drop with its point up, [sway] bends the point sideways. */
        fun flame(x: Float, y: Float, w: Float, h: Float, sway: Float, color: Int) {
            path.reset()
            path.moveTo(x + sway, y - h)
            path.cubicTo(x + sway * 0.3f + w * 0.3f, y - h * 0.55f, x + w, y - h * 0.3f, x + w, y)
            path.cubicTo(x + w, y + w * 1.2f, x - w, y + w * 1.2f, x - w, y)
            path.cubicTo(x - w, y - h * 0.3f, x + sway * 0.3f - w * 0.3f, y - h * 0.55f, x + sway, y - h)
            path.close(); c.drawPath(path, fill(color))
        }
        fun heart(x: Float, y: Float, r: Float, color: Int) {
            path.reset()
            path.moveTo(x, y + r * 0.9f)
            path.cubicTo(x - r * 1.5f, y - r * 0.1f, x - r * 0.8f, y - r * 1.1f, x, y - r * 0.35f)
            path.cubicTo(x + r * 0.8f, y - r * 1.1f, x + r * 1.5f, y - r * 0.1f, x, y + r * 0.9f)
            path.close(); c.drawPath(path, fill(color))
        }
        fun turned(turn: Float, x: Float = 0f, y: Float = 0f, what: Pen.() -> Unit) {
            val save = c.save(); c.translate(x, y); c.rotate(turn * 360f); what(); c.restoreToCount(save)
        }
        fun squeezed(sx: Float, sy: Float, what: Pen.() -> Unit) { val save = c.save(); c.scale(sx, sy); what(); c.restoreToCount(save) }

        /** A flickering flame in three colors. */
        fun fire(p: Float, outer: Long, mid: Long, inner: Long) {
            flame(0f, 0.45f, 0.55f, 1.3f + 0.12f * s(p * 2), 0.2f * s(p), a(outer))
            flame(0f, 0.55f, 0.38f, 0.9f + 0.12f * s(p * 3 + 0.3f), 0.15f * s(p * 2 + 0.4f), a(mid))
            flame(0f, 0.62f, 0.2f, 0.5f + 0.08f * s(p * 4), 0.08f * s(p * 3), a(inner))
            for (i in 0 until 4) { val q = frac(p + rnd(i)); dot((rnd(i, 1) - 0.5f) * 0.9f + 0.1f * s(q * 2), 0.2f - q * 1.1f, 0.06f * (1f - q), a(mid, 1f - q)) }
        }
    }

    private const val FIRE = "Fire & smoke"
    private const val MAGIC = "Magic"
    private const val NATURE = "Nature"
    private const val SIGNS = "Symbols"
    private const val FUN = "Fun & tech"

    val defs: List<Def> = listOf(
        // ---- fire & smoke
        Def("Flame", FIRE) { p -> fire(p, 0xFFFF5A1F, 0xFFFFA51F, 0xFFFFF2A8) },
        Def("Blue flame", FIRE) { p -> fire(p, 0xFF2456E8, 0xFF2FB4FF, 0xFFE4FBFF) },
        Def("Green flame", FIRE) { p -> fire(p, 0xFF1E8C3A, 0xFF5BE04F, 0xFFF0FFC0) },
        Def("Candle", FIRE) { p ->
            box(0f, 0.65f, 0.22f, 0.3f, a(0xFFF1E6D0)); line(0f, 0.35f, 0f, 0.22f, 0.06f, a(0xFF3A2A20))
            glow(0f, -0.1f, 0.75f, a(0xFFFFC040, 0.8f + 0.2f * s(p * 3)))
            flame(0f, 0.08f, 0.16f, 0.6f + 0.05f * s(p * 4), 0.06f * s(p * 2), a(0xFFFFA51F)); flame(0f, 0.12f, 0.08f, 0.3f, 0.03f * s(p * 2), a(0xFFFFF6C8))
        },
        Def("Explosion", FIRE) { p ->
            val r = 0.25f + 0.7f * sqrt(p)
            if (p < 0.3f) glow(0f, 0f, 1f, a(0xFFFFF0B0, 1f - p * 3f))
            for (i in 0 until 9) { val an = i / 9f + rnd(i) * 0.1f; val d = r * (0.5f + 0.4f * rnd(i, 1)); dot(k(an) * d, s(an) * d, 0.3f * (1f - p) + 0.06f, a(if (p < 0.45f) 0xFFFF8A1F else 0xFF6A5A55, 1f - p * p)) }
            dot(0f, 0f, 0.45f * (1f - p), a(0xFFFFD23C))
        },
        Def("Smoke puff", FIRE) { p ->
            for (i in 0 until 7) { val q = frac(p + i / 7f); dot((rnd(i) - 0.5f) * 0.5f + 0.2f * s(q + rnd(i, 1)) * q, 0.65f - q * 1.3f, 0.14f + 0.3f * q, a(0xFFB8B8C0, 0.75f * (1f - q))) }
        },
        Def("Steam", FIRE) { p ->
            for (j in -1..1) for (i in 0 until 8) {
                val t = i / 8f; val y = 0.8f - t * 1.6f
                dot(j * 0.4f + 0.14f * s(t * 1.5f - p + j * 0.3f), y, 0.07f + 0.03f * t, a(0xFFF0F4FF, s(t * 0.5f) * (0.6f + 0.4f * s(t * 2f - p * 2f))))
            }
        },
        Def("Embers", FIRE) { p ->
            for (i in 0 until 12) { val q = frac(p + rnd(i)); val x = (rnd(i, 1) - 0.5f) * 1.5f + 0.15f * s(q * 2 + rnd(i, 2)); glow(x, 0.85f - q * 1.7f, 0.18f * (1f - q) + 0.04f, a(0xFFFF9A2A)); dot(x, 0.85f - q * 1.7f, 0.05f * (1f - q), a(0xFFFFF0B0)) }
        },
        Def("Fireball", FIRE) { p ->
            for (i in 9 downTo 1) { val t = i / 9f; dot(0.25f - t * 0.95f, -0.25f + t * 0.95f + 0.1f * s(p * 2 + t), 0.34f * (1f - t * 0.75f), a(if (i > 5) 0xFFE8401A else 0xFFFF8A1F, 1f - t * 0.6f)) }
            glow(0.3f, -0.3f, 0.65f, a(0xFFFFA020)); dot(0.3f, -0.3f, 0.3f + 0.03f * s(p * 3), a(0xFFFFC83C)); dot(0.35f, -0.35f, 0.15f, a(0xFFFFF4C0))
        },
        Def("Spark burst", FIRE) { p ->
            for (i in 0 until 14) { val an = i / 14f + rnd(i) * 0.05f; val d = (0.3f + 0.65f * rnd(i, 1)) * sqrt(p); val tail = d * 0.65f; line(k(an) * tail, s(an) * tail + p * p * 0.3f, k(an) * d, s(an) * d + p * p * 0.3f, 0.07f * (1f - p) + 0.01f, a(if (i % 2 == 0) 0xFFFFE070 else 0xFFFF8A1F, 1f - p * p)) }
        },
        // ---- magic
        Def("Twinkle", MAGIC) { p ->
            val g = 0.5f - 0.5f * k(p); glow(0f, 0f, 0.4f + 0.55f * g, a(0xFFFFE890)); star(0f, 0f, 0.25f + 0.7f * g, 4, 0.18f, p * 0.25f, a(0xFFFFF4B0)); star(0f, 0f, 0.18f + 0.3f * (1f - g), 4, 0.2f, 0.125f, a(0xFFFFFFFF))
        },
        Def("Star burst", MAGIC) { p ->
            for (i in 0 until 6) { val q = frac(p + i % 2 * 0.5f); val an = i / 6f; star(k(an) * q * 0.75f, s(an) * q * 0.75f, 0.24f * (1f - q) + 0.05f, 5, 0.45f, q, a(0xFFFFD23C, 1f - q * q)) }
            star(0f, 0f, 0.3f + 0.08f * s(p * 2), 5, 0.45f, 0f, a(0xFFFFE860))
        },
        Def("Magic orb", MAGIC) { p ->
            glow(0f, 0f, 0.95f, a(0xFF9B5CFF)); dot(0f, 0f, 0.42f + 0.04f * s(p), a(0xFFB888FF)); dot(-0.13f, -0.14f, 0.14f, a(0xFFF2E6FF))
            for (i in 0 until 3) { val an = p + i / 3f; dot(k(an) * 0.68f, s(an) * 0.3f * (if (i == 1) -1 else 1) + (i - 1) * 0.1f, 0.09f, a(0xFF7FF0FF)) }
        },
        Def("Portal", MAGIC) { p ->
            for (i in 0 until 5) { val r = 0.95f - i * 0.17f; arc(0f, 0f, r, p * (if (i % 2 == 0) 1 else -1) + i * 0.21f, 0.6f, 0.11f, a(if (i % 2 == 0) 0xFF4FC8FF else 0xFF9B5CFF)) }
            glow(0f, 0f, 0.4f, a(0xFFFFFFFF, 0.6f + 0.4f * s(p * 2)))
        },
        Def("Fairy dust", MAGIC) { p ->
            for (i in 0 until 16) { val q = frac(p + rnd(i)); star((rnd(i, 1) - 0.5f) * 1.7f, (rnd(i, 2) - 0.5f) * 1.5f + q * 0.2f, 0.2f * s(q * 0.5f), 4, 0.22f, 0f, a(if (i % 3 == 0) 0xFF9AF0FF else if (i % 3 == 1) 0xFFFFB8F0 else 0xFFFFF0A0, s(q * 0.5f))) }
        },
        Def("Energy ring", MAGIC) { p ->
            for (i in 0 until 3) { val q = frac(p + i / 3f); ring(0f, 0f, 0.1f + q * 0.85f, 0.14f * (1f - q) + 0.02f, a(0xFF40E8FF, 1f - q)) }
            glow(0f, 0f, 0.35f, a(0xFFC0FFFF))
        },
        Def("Lightning", MAGIC) { p ->
            val f = floor(p * 8).toInt()
            glow(0f, 0f, 0.95f, a(0xFF6090FF, if (f % 2 == 0) 0.8f else 0.3f))
            var x = 0f; var y = -0.95f
            for (i in 1..6) { val nx = if (i == 6) 0f else (rnd(i, f) - 0.5f) * 0.75f; val ny = -0.95f + i * 1.9f / 6f; line(x, y, nx, ny, 0.14f, a(0xFF80B0FF)); line(x, y, nx, ny, 0.05f, a(0xFFFFFFFF)); if (i == 3) line(nx, ny, nx + (if (f % 2 == 0) 0.5f else -0.5f), ny + 0.3f, 0.06f, a(0xFFB0CCFF)); x = nx; y = ny }
        },
        Def("Rune circle", MAGIC) { p ->
            ring(0f, 0f, 0.9f, 0.06f, a(0xFFFFC050)); ring(0f, 0f, 0.6f, 0.04f, a(0xFFFFC050, 0.8f))
            turned(p / 6f) { for (i in 0 until 6) turned(i / 6f) { poly(a(0xFFFFE090, 0.5f + 0.5f * s(p + i / 6f)), 0f, -0.84f, 0.09f, -0.66f, -0.09f, -0.66f) } }
            turned(-p / 3f) { star(0f, 0f, 0.56f, 3, 0.5f, 0f, a(0xFFFFC050, 0.45f)); star(0f, 0f, 0.56f, 3, 0.5f, 0.5f, a(0xFFFFC050, 0.45f)) }
            glow(0f, 0f, 0.3f, a(0xFFFFF0C0, 0.6f + 0.4f * s(p)))
        },
        Def("Aura", MAGIC) { p ->
            glow(0f, 0f, 0.8f + 0.18f * s(p), a(0xFFFF60C8)); for (i in 0 until 8) { val an = i / 8f + p / 8f; line(k(an) * 0.35f, s(an) * 0.35f, k(an) * (0.6f + 0.25f * s(p * 2 + i * 0.25f)), s(an) * (0.6f + 0.25f * s(p * 2 + i * 0.25f)), 0.08f, a(0xFFFFB0E8)) }; dot(0f, 0f, 0.24f, a(0xFFFFFFFF))
        },
        Def("Shooting star", MAGIC) { p ->
            val x = -0.8f + p * 1.7f; val y = -0.6f + p * 1.1f
            for (i in 10 downTo 1) dot(x - i * 0.09f, y - i * 0.058f, 0.13f * (1f - i / 11f), a(0xFFFFE890, s(min(1f, p * 1.2f) * 0.5f) * (1f - i / 11f)))
            star(x, y, 0.26f * s(p * 0.5f) + 0.04f, 5, 0.45f, p, a(0xFFFFF6C0))
        },
        // ---- nature
        Def("Ripple", NATURE) { p ->
            for (i in 0 until 3) { val q = frac(p + i / 3f); squeezed(1f, 0.45f) { ring(0f, 0.6f, q * 0.92f, 0.1f * (1f - q) + 0.02f, a(0xFF60C0FF, 1f - q)) } }
            if (p < 0.4f) flame(0f, -0.75f + p * 2.4f, 0.11f, 0.3f, 0f, a(0xFF80D0FF))
        },
        Def("Bubble pop", NATURE) { p ->
            if (p < 0.7f) { val r = 0.35f + 0.55f * p; dot(0f, 0f, r, a(0xFF9FE8FF, 0.25f)); ring(0f, 0f, r, 0.06f, a(0xFFCFF4FF)); arc(0f, 0f, r * 0.7f, 0.55f, 0.18f, 0.09f, a(0xFFFFFFFF)) }
            else { val q = (p - 0.7f) / 0.3f; for (i in 0 until 9) { val an = i / 9f; dot(k(an) * (0.75f + q * 0.2f), s(an) * (0.75f + q * 0.2f), 0.09f * (1f - q) + 0.02f, a(0xFFCFF4FF, 1f - q * 0.7f)) } }
        },
        Def("Snowflake", NATURE) { p ->
            turned(p / 6f) { for (i in 0 until 6) turned(i / 6f) { line(0f, 0f, 0f, -0.85f, 0.1f, a(0xFFE8F8FF)); line(0f, -0.45f, 0.22f, -0.66f, 0.08f, a(0xFFCFEFFF)); line(0f, -0.45f, -0.22f, -0.66f, 0.08f, a(0xFFCFEFFF)) } }
            glow(0f, 0f, 0.3f, a(0xFFFFFFFF, 0.6f + 0.4f * s(p)))
        },
        Def("Falling leaf", NATURE) { p ->
            turned(0.12f * s(p), 0.35f * s(p), 0.12f * s(p * 2)) { squeezed(0.45f + 0.55f * abs(k(p)), 1f) { poly(a(0xFF66B832), 0f, -0.8f, 0.42f, -0.3f, 0.45f, 0.2f, 0f, 0.65f, -0.45f, 0.2f, -0.42f, -0.3f); line(0f, -0.7f, 0f, 0.85f, 0.07f, a(0xFF3C7A1C)) } }
        },
        Def("Bloom", NATURE) { p ->
            val o = 0.5f - 0.5f * k(p)
            for (i in 0 until 7) turned(i / 7f + o * 0.08f) { oval(0f, -0.15f - 0.4f * o, 0.14f + 0.12f * o, 0.2f + 0.24f * o, a(0xFFFF7FB0)) }
            dot(0f, 0f, 0.18f + 0.06f * o, a(0xFFFFD23C))
        },
        Def("Butterfly", NATURE) { p ->
            val flap = 0.2f + 0.8f * abs(k(p))
            squeezed(flap, 1f) { for (side in listOf(-1f, 1f)) { oval(side * 0.46f, -0.24f, 0.45f, 0.4f, a(0xFFFF8A2A)); oval(side * 0.34f, 0.36f, 0.32f, 0.28f, a(0xFFFFB040)); dot(side * 0.56f, -0.28f, 0.13f, a(0xFF3A2418)) } }
            oval(0f, 0.06f, 0.07f, 0.48f, a(0xFF3A2418)); line(0f, -0.4f, -0.2f, -0.72f, 0.04f, a(0xFF3A2418)); line(0f, -0.4f, 0.2f, -0.72f, 0.04f, a(0xFF3A2418))
        },
        Def("Splash", NATURE) { p ->
            if (p < 0.3f) flame(0f, -0.7f + p * 4f, 0.14f, 0.42f, 0f, a(0xFF50B8FF))
            else { val q = (p - 0.3f) / 0.7f; for (i in 0 until 7) { val vx = (i - 3) * 0.24f; dot(vx * q * 1.2f, 0.55f - (1.3f - abs(i - 3) * 0.2f) * 4f * q * (1f - q) * 0.75f, 0.1f * (1f - q) + 0.03f, a(0xFF80D0FF)) }; squeezed(1f, 0.35f) { ring(0f, 1.6f, 0.2f + q * 0.7f, 0.12f * (1f - q) + 0.02f, a(0xFF50B8FF, 1f - q)) } }
        },
        Def("Sun", NATURE) { p ->
            glow(0f, 0f, 0.95f, a(0xFFFFC030, 0.7f)); turned(p / 8f) { for (i in 0 until 8) turned(i / 8f) { line(0f, -0.58f, 0f, -0.78f - 0.14f * s(p * 2 + i % 2 * 0.5f), 0.12f, a(0xFFFFB020)) } }
            dot(0f, 0f, 0.45f, a(0xFFFFD83C)); dot(-0.12f, -0.12f, 0.16f, a(0xFFFFF0A0))
        },
        Def("Cloud", NATURE) { p ->
            val y = 0.08f * s(p)
            dot(-0.42f, 0.12f + y, 0.3f, a(0xFFEAF2FF)); dot(0f, -0.1f + y, 0.44f + 0.02f * s(p * 2), a(0xFFFFFFFF)); dot(0.44f, 0.1f + y, 0.32f, a(0xFFF2F7FF)); box(0f, 0.28f + y, 0.44f, 0.14f, a(0xFFF2F7FF))
        },
        Def("Moon phases", NATURE) { p ->
            glow(0f, 0f, 0.95f, a(0xFFB0C0FF, 0.6f)); dot(0f, 0f, 0.6f, a(0xFF3A3F66))
            val w = k(p) * 0.6f; squeezed(1f, 1f) { for (i in -12..12) { val y = i / 12f * 0.59f; val hw = sqrt(max(0f, 0.36f - y * y)); val edge = w / 0.6f * hw; if (p < 0.5f) line(edge, y, hw, y, 0.06f, a(0xFFFFF4C0)) else line(-hw, y, -edge, y, 0.06f, a(0xFFFFF4C0)) } }
        },
        // ---- symbols
        Def("Heartbeat", SIGNS) { p ->
            val beat = if (p < 0.6f) abs(s(p * 2.5f)) else 0f
            glow(0f, 0f, 0.95f, a(0xFFFF4060, beat)); heart(0f, 0f, 0.56f + 0.18f * beat, a(0xFFF03050)); dot(-0.28f, -0.22f, 0.1f, a(0xFFFFB0C0))
        },
        Def("Coin spin", SIGNS) { p ->
            val w = max(0.08f, abs(k(p * 0.5f)))
            squeezed(w, 1f) { dot(0f, 0f, 0.78f, a(0xFFC88A10)); dot(0f, 0f, 0.66f, a(0xFFFFCC30)); star(0f, 0f, 0.4f, 5, 0.45f, 0f, a(0xFFC88A10)) }
            if (p in 0.4f..0.6f) line(-0.1f, -0.7f, -0.1f, 0.7f, 0.08f, a(0xFFFFF4B0))
        },
        Def("Diamond", SIGNS) { p ->
            poly(a(0xFF46C8F0), -0.75f, -0.2f, -0.4f, -0.6f, 0.4f, -0.6f, 0.75f, -0.2f, 0f, 0.7f)
            poly(a(0xFFA8ECFF), -0.4f, -0.6f, 0.4f, -0.6f, 0.2f, -0.2f, -0.2f, -0.2f); poly(a(0xFF7ADCFA), -0.2f, -0.2f, 0.2f, -0.2f, 0f, 0.7f)
            val g = max(0f, s(p * 1.5f)); star(-0.35f + p * 0.8f, -0.45f, 0.35f * g, 4, 0.16f, 0f, a(0xFFFFFFFF, g))
        },
        Def("Music note", SIGNS) { p ->
            val y = -0.25f * abs(s(p))
            turned(0.05f * s(p), 0f, y) { oval(-0.28f, 0.52f, 0.25f, 0.18f, a(0xFF8A5CFF)); oval(0.42f, 0.38f, 0.25f, 0.18f, a(0xFF8A5CFF)); line(-0.07f, 0.5f, -0.07f, -0.5f, 0.11f, a(0xFF8A5CFF)); line(0.63f, 0.36f, 0.63f, -0.66f, 0.11f, a(0xFF8A5CFF)); line(-0.07f, -0.48f, 0.63f, -0.66f, 0.2f, a(0xFF8A5CFF)) }
        },
        Def("Exclaim", SIGNS) { p ->
            val g = if (p < 0.3f) 0.5f + p * 2f else 1.1f - min(0.1f, (p - 0.3f))
            squeezed(g, g) { turned(if (p > 0.3f) 0.03f * s(p * 4) else 0f) { poly(a(0xFFFF3B30), -0.2f, -0.85f, 0.2f, -0.85f, 0.11f, 0.28f, -0.11f, 0.28f); dot(0f, 0.65f, 0.18f, a(0xFFFF3B30)) } }
        },
        Def("Question", SIGNS) { p ->
            turned(0.05f * s(p), 0f, 0.05f * s(p * 2)) { arc(0f, -0.35f, 0.36f, 0.5f, 0.75f, 0.2f, a(0xFF3C9BFF)); line(0f, 0.01f, 0f, 0.28f, 0.2f, a(0xFF3C9BFF)); dot(0f, 0.66f, 0.14f, a(0xFF3C9BFF)) }
        },
        Def("Zzz", SIGNS) { p ->
            for (i in 0 until 3) { val q = frac(p + i / 3f); val x = -0.5f + q * 0.9f; val y = 0.6f - q * 1.3f; val r = 0.1f + q * 0.2f; val col = a(0xFF9AB4FF, s(q * 0.5f)); line(x - r, y - r, x + r, y - r, 0.09f, col); line(x + r, y - r, x - r, y + r, 0.09f, col); line(x - r, y + r, x + r, y + r, 0.09f, col) }
        },
        Def("Check", SIGNS) { p ->
            val q = min(1f, p * 1.8f); ring(0f, 0f, 0.82f, 0.12f, a(0xFF2FC464)); if (p > 0.55f) dot(0f, 0f, 0.76f, a(0xFF2FC464, 0.25f))
            line(-0.42f, 0.02f, -0.42f + 0.3f * min(1f, q * 2.5f), 0.02f + 0.3f * min(1f, q * 2.5f), 0.18f, a(0xFF2FC464))
            if (q > 0.4f) { val t = (q - 0.4f) / 0.6f; line(-0.12f, 0.32f, -0.12f + 0.58f * t, 0.32f - 0.62f * t, 0.18f, a(0xFF2FC464)) }
        },
        Def("Cross", SIGNS) { p ->
            val x = 0.14f * s(p * 4) * (1f - p)
            turned(0f, x) { line(-0.55f, -0.55f, 0.55f, 0.55f, 0.28f, a(0xFFF04438)); line(0.55f, -0.55f, -0.55f, 0.55f, 0.28f, a(0xFFF04438)) }
        },
        Def("Arrow", SIGNS) { p ->
            val y = 0.22f * s(p)
            poly(a(0xFFFF9F1C), -0.24f, -0.75f + y, 0.24f, -0.75f + y, 0.24f, 0f + y, 0.62f, 0f + y, 0f, 0.7f + y, -0.62f, 0f + y, -0.24f, 0f + y)
        },
        // ---- fun & tech
        Def("Loading", FUN) { p -> for (i in 0 until 10) { val q = frac(i / 10f - p); dot(k(i / 10f) * 0.68f, s(i / 10f) * 0.68f, 0.08f + 0.1f * q, a(0xFF7C8CFF, 0.2f + 0.8f * q)) } },
        Def("Radar", FUN) { p ->
            for (r in listOf(0.3f, 0.6f, 0.9f)) ring(0f, 0f, r, 0.04f, a(0xFF34D058, 0.7f))
            for (i in 0 until 12) line(0f, 0f, k(p - i * 0.018f) * 0.9f, s(p - i * 0.018f) * 0.9f, 0.06f, a(0xFF50FF70, 1f - i / 12f))
            val b = frac(p - 0.13f); dot(k(0.13f) * 0.55f, s(0.13f) * 0.55f, 0.11f, a(0xFFC0FFC8, 1f - b))
        },
        Def("Glitch", FUN) { p ->
            val f = floor(p * 16).toInt()
            box(0f, 0f, 0.5f, 0.5f, a(0xFFFFFFFF, 0.85f))
            for (i in 0 until 7) box((rnd(i, f) - 0.5f) * 0.9f, (rnd(i, f + 1) - 0.5f) * 1.5f, 0.1f + rnd(i, f + 2) * 0.45f, 0.04f + rnd(i, f + 3) * 0.08f, a(if (i % 3 == 0) 0xFF00F0FF else if (i % 3 == 1) 0xFFFF00A8 else 0xFF101018))
        },
        Def("Pixel burst", FUN) { p ->
            for (i in 0 until 20) { val an = i / 20f + rnd(i) * 0.06f; val d = (0.2f + 0.7f * rnd(i, 1)) * sqrt(p); val x = floor(k(an) * d * 10f) / 10f; val y = floor(s(an) * d * 10f) / 10f; box(x, y, 0.08f, 0.08f, a(if (i % 3 == 0) 0xFFFF4060 else if (i % 3 == 1) 0xFFFFD030 else 0xFF40D0FF, 1f - p * p * p)) }
        },
        Def("Equalizer", FUN) { p -> for (i in 0 until 5) { val h = 0.2f + 0.65f * abs(s(p * (if (i % 2 == 0) 1f else 0.5f) + rnd(i))); box(-0.68f + i * 0.34f, 0.8f - h, 0.12f, h, a(if (h > 0.65f) 0xFFFF5070 else if (h > 0.42f) 0xFFFFC030 else 0xFF40E080)) } },
        Def("Gear", FUN) { p ->
            turned(p / 8f) { for (i in 0 until 8) turned(i / 8f) { box(0f, -0.66f, 0.15f, 0.18f, a(0xFF98A4B8)) }; ring(0f, 0f, 0.42f, 0.34f, a(0xFF98A4B8)); ring(0f, 0f, 0.26f, 0.06f, a(0xFF5C677A)) }
        },
        Def("Ghost", FUN) { p ->
            val y = 0.1f * s(p); val w = a(0xFFF4F6FF)
            dot(0f, -0.2f + y, 0.55f, w); box(0f, 0.12f + y, 0.55f, 0.32f, w)
            for (i in 0 until 3) dot(-0.37f + i * 0.37f, 0.44f + y + 0.07f * s(p * 2 + i / 3f), 0.19f, w)
            val blink = if (p in 0.45f..0.55f) 0.03f else 0.14f
            oval(-0.2f, -0.24f + y, 0.1f, blink, a(0xFF26263A)); oval(0.2f, -0.24f + y, 0.1f, blink, a(0xFF26263A)); oval(0f, 0.05f + y, 0.1f, 0.08f + 0.04f * s(p), a(0xFF26263A))
        },
        Def("Slime", FUN) { p ->
            val j = abs(s(p * 0.5f)); val up = 0.65f * j
            val sq = if (j < 0.25f) 1f - j * 4f else 0f
            oval(0f, 0.55f - up + 0.12f * sq, 0.45f + 0.28f * sq, 0.42f - 0.14f * sq + 0.06f * j, a(0xFF5ED04A))
            dot(-0.16f, 0.45f - up, 0.09f, a(0xFF17300F)); dot(0.16f, 0.45f - up, 0.09f, a(0xFF17300F)); dot(-0.22f, 0.27f - up, 0.08f, a(0xFFD8FFC8))
        },
        Def("Confetti pop", FUN) { p ->
            val cols = longArrayOf(0xFFFF4060, 0xFFFFD030, 0xFF40D0FF, 0xFF60E070, 0xFFB070FF)
            for (i in 0 until 22) { val an = -0.25f + (rnd(i) - 0.5f) * 0.45f; val v = 0.9f + 1.1f * rnd(i, 1); val x = k(an) * v * p; val y = 0.8f + s(an) * v * p * 1.6f + 1.4f * p * p; turned(p * 2f + rnd(i, 2), x, y) { box(0f, 0f, 0.09f, 0.045f, a(cols[i % 5], 1f - p * p * p)) } }
        },
        Def("Eye blink", FUN) { p ->
            val open = if (p < 0.75f) 1f else abs(k((p - 0.75f) * 2f))
            squeezed(1f, max(0.06f, open)) { oval(0f, 0f, 0.85f, 0.55f, a(0xFFFFFFFF)); dot(0.2f * s(min(p, 0.75f) / 0.75f), 0f, 0.34f, a(0xFF3C86E0)); dot(0.2f * s(min(p, 0.75f) / 0.75f), 0f, 0.17f, a(0xFF101018)); dot(0.2f * s(min(p, 0.75f) / 0.75f) - 0.09f, -0.1f, 0.07f, a(0xFFFFFFFF)) }
            arc(0f, 0.42f * max(0.06f, open), 0.95f, 0.66f, 0.18f, 0.07f, a(0xFF4A3A34))
        },
    ) + RealisticSheets.defs + AnimSheetsMore.defs

    /** The sheets by category, as numbers into [defs]. */
    val categories: List<Pair<String, List<Int>>> by lazy { defs.indices.groupBy { defs[it].category }.toList() }
}
