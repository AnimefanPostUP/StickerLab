package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Rect
import com.subspace.stickerlab.data.SpriteSheet
import java.util.WeakHashMap
import kotlin.math.floor
import kotlin.math.max

/**
 * Spritesheets ([SpriteSheet]): a sticker picture holding a grid of animation frames. The frame
 * shown at a loop time is cut out where the sticker is prepared ([SceneEval.state]), so effects,
 * motions, previews and exports all see one frame like a still picture. Particles that use such a
 * sticker as their sprite take the whole sheet ([PreparedSticker.sheetOf]) and pick a cell each
 * ([particleFrame]).
 */
object SpriteSheets {
    /** How particles pick their frame of a sprite's sheet (the particle value "sheetMode"). */
    val PARTICLE_MODES = listOf("Sticker's timing", "Over its life", "Random frame", "Loop (own start)")
    const val MODE_STICKER = 0
    const val MODE_LIFE = 1
    const val MODE_RANDOM = 2
    const val MODE_LOOP = 3

    /** Frames of a sheet are cut out at most this big on the long side (memory of the cut frames). */
    private const val MAX_CUT = 1024

    /** The frame (0 until [SpriteSheet.count]) at loop time [t]; [seconds] = the loop's length. */
    fun index(s: SpriteSheet, t: Float, seconds: Float): Int {
        val n = s.count
        if (n <= 1) return 0
        // a ping-pong run goes 0 .. n-1 .. 1: 2n-2 steps
        val steps = if (s.pingPong && n > 2) 2 * n - 2 else n
        val pos = if (s.fps > 0f) t * seconds.coerceAtLeast(0.01f) * s.fps else t * s.plays.coerceAtLeast(1) * steps
        val k = floor(pos + s.offset.coerceIn(0f, 1f) * steps).toInt().mod(steps)
        return if (k < n) k else steps - k
    }

    /** Cell [i]'s rectangle in a [w] × [h] sheet (whole cells only: the remainder on the right / bottom is left out). */
    fun cell(s: SpriteSheet, w: Int, h: Int, i: Int): Rect {
        val cols = s.cols.coerceAtLeast(1); val rows = s.rows.coerceAtLeast(1)
        val cw = max(1, w / cols); val ch = max(1, h / rows)
        val k = i.coerceIn(0, cols * rows - 1)
        val x = (k % cols) * cw; val y = (k / cols) * ch
        return Rect(x, y, x + cw, y + ch)
    }

    /** The frame of particle with age [age] (0..1), a random [r] (0..1) at loop time [t]. */
    fun particleFrame(s: SpriteSheet, mode: Int, t: Float, seconds: Float, age: Float, r: Float): Int {
        val n = s.count
        if (n <= 1) return 0
        return when (mode) {
            MODE_LIFE -> (age.coerceIn(0f, 0.9999f) * n).toInt()
            MODE_RANDOM -> (r.coerceIn(0f, 0.9999f) * n).toInt()
            MODE_LOOP -> index(s.copy(offset = r), t, seconds)
            else -> index(s, t, seconds)
        }
    }

    /** Cut frames by prepared sheet: kept as long as the prepared sheet is (its cache lets it go). */
    private class Cuts(val sheet: SpriteSheet, val frames: Array<PreparedSticker?>)
    private val cuts = WeakHashMap<PreparedSticker, Cuts>()

    /** [p] (a whole prepared sheet) as frame [i] of [s]: cut once, kept. */
    @Synchronized
    fun frame(p: PreparedSticker, s: SpriteSheet, i: Int): PreparedSticker {
        val grid = s.copy(on = true, frames = 0, plays = 1, fps = 0f, pingPong = false, offset = 0f)
        val c = cuts[p]?.takeIf { it.sheet == grid } ?: Cuts(grid, arrayOfNulls(grid.cells)).also { cuts[p] = it }
        val k = i.coerceIn(0, c.frames.size - 1)
        c.frames[k]?.let { return it }
        val r = cell(s, p.sticker.width, p.sticker.height, k)
        val img = cut(p.sticker, r)
        val mask = p.keyMask?.let { m ->
            // the key mask is the sheet's size (or scaled with it)
            val sx = m.width.toFloat() / p.sticker.width; val sy = m.height.toFloat() / p.sticker.height
            cut(m, Rect((r.left * sx).toInt(), (r.top * sy).toInt(), max((r.left * sx).toInt() + 1, (r.right * sx).toInt()), max((r.top * sy).toInt() + 1, (r.bottom * sy).toInt())))
        }
        return PreparedSticker(img, mask, p.edge, sheetOf = p, sheet = s).also { c.frames[k] = it }
    }

    private fun cut(b: Bitmap, r: Rect): Bitmap {
        val x = r.left.coerceIn(0, b.width - 1); val y = r.top.coerceIn(0, b.height - 1)
        val w = r.width().coerceIn(1, b.width - x); val h = r.height().coerceIn(1, b.height - y)
        val f = Bitmap.createBitmap(b, x, y, w, h)
        val long = max(w, h)
        return if (long > MAX_CUT) StickerPrep.scaleTo(f, MAX_CUT) else f
    }

    /**
     * A grid for [n] frames of [fw] × [fh] that keeps the sheet about square and within [maxEdge]:
     * columns, rows and the cell size it can have (scaled down to fit).
     */
    fun layout(n: Int, fw: Int, fh: Int, maxEdge: Int): Triple<Int, Int, Float> {
        val cnt = n.coerceAtLeast(1)
        var best = 1; var bestScore = Float.MAX_VALUE
        for (cols in 1..cnt) {
            val rows = (cnt + cols - 1) / cols
            val w = cols.toFloat() * fw; val h = rows.toFloat() * fh
            // squarest sheet, few empty cells
            val score = max(w, h) / kotlin.math.min(w, h) + (cols * rows - cnt) * 0.15f
            if (score < bestScore) { bestScore = score; best = cols }
        }
        val rows = (cnt + best - 1) / best
        val scale = kotlin.math.min(1f, kotlin.math.min(maxEdge.toFloat() / (best * fw), maxEdge.toFloat() / (rows * fh)))
        return Triple(best, rows, scale)
    }
}
