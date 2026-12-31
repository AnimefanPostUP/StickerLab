package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.SweepGradient
import com.subspace.stickerlab.data.BackdropSettings
import com.subspace.stickerlab.data.Pattern
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt

/** Rainbow colors around the hue circle (closed: first = last), for repeating gradients. */
val RAINBOW = IntArray(13) { i -> Color.HSVToColor(floatArrayOf((i * 30f) % 360f, 0.9f, 1f)) }

/**
 * Animated backdrop patterns. Every pattern moves by whole periods per loop, so the animation
 * loops seamlessly. [t] = 0..1 position in the loop.
 */
object Patterns {
    /** A paint whose shader draws pattern [b] at loop time [t] over a [size]² frame. */
    fun paint(b: BackdropSettings, size: Int, t: Float, paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG), dotShape: Int? = null, line: Int? = null, wide: Float = 1f, grid: BgStyles.Grid = BgStyles.Grid.PLAIN): Paint {
        paint.reset()
        paint.isAntiAlias = true
        paint.isFilterBitmap = true
        val s = size.toFloat()
        val alpha = (b.opacity * 255).roundToInt().coerceIn(0, 255)
        when (b.pattern) {
            Pattern.SOLID -> paint.color = b.colorA
            Pattern.FLASH -> {
                // eased swap between the two colors, [speed] times per loop
                val v = 0.5f - 0.5f * cos(2 * PI * b.speed * t).toFloat()
                val e = v * v * (3 - 2 * v)
                paint.color = lerpColor(b.colorA, b.colorB, e)
            }
            Pattern.RAINBOW -> {
                val period = s * (0.2f + b.scale * 1.3f)
                paint.shader = stripes(RAINBOW, null, period, b.angle, b.speed * t * period, s)
            }
            Pattern.STRIPES -> {
                val period = s * (0.05f + b.scale * 0.35f)
                paint.shader = if (line != null) trails(line, wide, b, period, b.speed * t * period, s) else stripes(
                    intArrayOf(b.colorA, b.colorA, b.colorB, b.colorB), floatArrayOf(0f, 0.5f, 0.5f, 1f),
                    period, b.angle, b.speed * t * period, s,
                )
            }
            Pattern.RAYS -> {
                val pairs = (3 + (1f - b.scale) * 13).roundToInt().coerceAtLeast(2)
                val colors = IntArray(pairs * 4)
                val pos = FloatArray(pairs * 4)
                for (k in 0 until pairs) {
                    val a = k / pairs.toFloat(); val m = (k + 0.5f) / pairs; val e = (k + 1f) / pairs
                    colors[k * 4] = b.colorA; pos[k * 4] = a
                    colors[k * 4 + 1] = b.colorA; pos[k * 4 + 1] = m
                    colors[k * 4 + 2] = b.colorB; pos[k * 4 + 2] = m
                    colors[k * 4 + 3] = b.colorB; pos[k * 4 + 3] = e
                }
                val sweep = SweepGradient(s / 2, s / 2, colors, pos)
                // rotate by whole ray pairs: ~ a quarter turn per speed step
                val period = 360f / pairs
                val steps = max(1, (90f / period).roundToInt())
                val rot = b.angle + b.speed * steps * period * t
                sweep.setLocalMatrix(Matrix().apply { setRotate(rot, s / 2, s / 2) })
                paint.shader = sweep
            }
            Pattern.CHECKER -> paint.shader = tile(
                if (dotShape == null && grid.size == 1f) cached("c", b) { checkerTile(b.colorA, b.colorB) }
                else cached("c$dotShape/$grid/", b) { dotsTile(b.colorA, b.colorB, dotShape, grid, true) }, s * (0.04f + b.scale * 0.2f) * 2, b, t, grid,
            )
            Pattern.DOTS -> paint.shader = tile(cached("d$dotShape/$grid/", b) { dotsTile(b.colorA, b.colorB, dotShape, grid) }, s * (0.06f + b.scale * 0.3f), b, t, grid)
        }
        paint.alpha = (paint.alpha * alpha / 255f).roundToInt()
        return paint
    }

    fun draw(canvas: Canvas, b: BackdropSettings, size: Int, t: Float, paint: Paint) {
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint(b, size, t, paint))
    }

    /** Repeating linear bands [colors] of width [period], at [angle]°, shifted by [shift] px. */
    fun stripes(colors: IntArray, pos: FloatArray?, period: Float, angle: Float, shift: Float, size: Float, ox: Float = 0f, oy: Float = 0f): Shader {
        val g = LinearGradient(0f, 0f, period, 0f, colors, pos, Shader.TileMode.REPEAT)
        g.setLocalMatrix(Matrix().apply {
            setTranslate(shift, 0f)
            postRotate(angle, size / 2, size / 2)
            // (from the frame's corner, wherever that is in the layer)
            postTranslate(ox, oy)
        })
        return g
    }

    /** [stripes] of the pattern's two colors, the second drawn as trail texture [id] ([wide] times half a period). */
    private fun trails(id: Int, wide: Float, b: BackdropSettings, period: Float, shift: Float, size: Float): Shader {
        val n = 64
        val w = (0.6f * wide).coerceAtMost(1f)
        val tile = cached("t$id/$w/", b) {
            val bmp = Bitmap.createBitmap(TrailTextures.W, n, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp); c.drawColor(b.colorA)
            val p = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = android.graphics.PorterDuffColorFilter(b.colorB, android.graphics.PorterDuff.Mode.SRC_IN) }
            c.drawBitmap(TrailTextures.bitmap(id), null, android.graphics.RectF(0f, n / 2f * (1f - w), TrailTextures.W.toFloat(), n / 2f * (1f + w)), p)
            bmp
        }
        val sh = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        sh.setLocalMatrix(Matrix().apply {
            // the texture runs along the stripes (upright at angle 0), its shape kept
            setScale(period / n, period / n); postRotate(90f); postTranslate(shift, 0f)
            postRotate(b.angle, size / 2, size / 2)
        })
        return sh
    }

    private fun tile(tile: Bitmap, cell: Float, b: BackdropSettings, t: Float, grid: BgStyles.Grid = BgStyles.Grid.PLAIN): Shader {
        val sh = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        val sc = cell / tile.width
        // one whole tile per speed step, along the angle snapped to the nearest of the 8 grid
        // directions: only whole-tile steps land back on the grid, so the loop has no jump
        val d = b.speed * t * cell
        val rad = Math.toRadians(b.angle.toDouble())
        fun step(c: Double) = if (c > 0.38) 1f else if (c < -0.38) -1f else 0f
        sh.setLocalMatrix(Matrix().apply {
            setScale(sc * grid.x, sc * grid.y)
            postTranslate(d * step(cos(rad)) * grid.x, d * step(kotlin.math.sin(rad)) * grid.y)
        })
        return sh
    }

    private val tiles = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()

    /** Tile bitmaps are kept per pattern and colors (built once, not per frame). */
    private fun cached(kind: String, b: BackdropSettings, make: () -> Bitmap): Bitmap {
        if (tiles.size > 16) tiles.clear()
        return tiles.getOrPut("$kind${b.colorA}/${b.colorB}", make)
    }

    private fun checkerTile(a: Int, b: Int): Bitmap {
        val n = 32
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(a)
        val p = Paint().apply { color = b }
        c.drawRect(n / 2f, 0f, n.toFloat(), n / 2f, p)
        c.drawRect(0f, n / 2f, n / 2f, n.toFloat(), p)
        return bmp
    }

    /**
     * Two dots, or shapes [shape], on a tile twice as wide as they are apart; [tiles]: squares as on a checkerboard instead of dots. The
     * tile is stretched to [grid]'s cells: what is drawn on it is as much narrower. What reaches past its edge comes in on the other side.
     */
    private fun dotsTile(a: Int, b: Int, shape: Int?, grid: BgStyles.Grid, tiles: Boolean = false): Bitmap {
        val n = if (shape == null && grid == BgStyles.Grid.PLAIN) 64 else 256
        val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(a)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = b }
        val path = android.graphics.Path()
        if (shape != null) {
            path.addPath(OwnShape.outline(shape)); val bb = android.graphics.RectF().also { path.computeBounds(it, true) }
            val k = n * (if (tiles) 0.23f else 0.2f) * 2f / max(bb.width(), bb.height()).coerceAtLeast(1e-3f)
            path.transform(Matrix().apply { setTranslate(-bb.centerX(), -bb.centerY()); postScale(k, k) })
        } else if (tiles) path.addRect(-n / 4f, -n / 4f, n / 4f, n / 4f, android.graphics.Path.Direction.CW)
        else path.addCircle(0f, 0f, n * 0.16f, android.graphics.Path.Direction.CW)
        // (whole squares fill their cells, whatever those are like)
        if (tiles && shape == null) path.transform(Matrix().apply { setScale(grid.size, grid.size) })
        else path.transform(Matrix().apply { setScale(1f / grid.fitX, 1f / grid.fitY) })
        val at = path.let { android.graphics.RectF().also { r -> it.computeBounds(r, true) } }
        val far = max(max(-at.left, at.right), max(-at.top, at.bottom)).let { ceil((it / n - 0.25f).coerceAtLeast(0f)).toInt() }
        for (j in -far..far) for (i in -far..far) for (q in 0..1) {
            c.save(); c.translate(n * (if (q == 0) 0.25f else 0.75f) + i * n, n * (if ((q == 0) != tiles) 0.25f else 0.75f) + j * n)
            c.drawPath(path, p); c.restore()
        }
        return bmp
    }

    fun lerpColor(a: Int, b: Int, f: Float): Int {
        fun ch(sh: Int) = (((a shr sh) and 0xFF) + (((b shr sh) and 0xFF) - ((a shr sh) and 0xFF)) * f).roundToInt().coerceIn(0, 255)
        return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}
