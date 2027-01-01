package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import com.subspace.stickerlab.data.ElementBlend
import com.subspace.stickerlab.data.ModBlend

/**
 * Multiply add: what is below, plus itself multiplied by what is put onto it (below × (1 + color)). Light in the colors of
 * what it falls on: black below stays black, black put on changes nothing, white doubles the light.
 *
 * Android has no such mode. Color dodge with half the color, below ÷ (1 − color / 2), is the same at black and white and close
 * to it between, in one draw on the CPU and the GPU. Where there is nothing below, it would leave that half color: so the
 * picture is laid under what is there first ([draw]; it gets a little brighter there), or, where the picture below is at hand,
 * only what is on it is added ([onto]).
 */
object MultiplyAdd {
    private val half = ColorMatrixColorFilter(ColorMatrix().apply { setScale(0.5f, 0.5f, 0.5f, 1f) })

    /** Something drawn by [put] with paint [p], its alpha set, in this mode. [p] keeps its own mode and filter. */
    inline fun draw(p: Paint, put: (Paint) -> Unit) {
        val mode = p.blendMode; val filter = p.colorFilter
        p.blendMode = BlendMode.DST_OVER
        put(p)
        begin(p)
        put(p)
        p.blendMode = mode; p.colorFilter = filter
    }

    /** The same onto [c], which holds the picture [below]: exactly the picture put on where that has nothing. */
    inline fun onto(c: Canvas, p: Paint, below: (Paint) -> Unit, put: (Paint) -> Unit) {
        val mode = p.blendMode; val filter = p.colorFilter
        p.blendMode = null; p.colorFilter = null
        val n = c.saveLayer(null, Paint().also(::begin))
        put(p)
        below(Paint(Paint.FILTER_BITMAP_FLAG).apply { blendMode = BlendMode.DST_IN })
        c.restoreToCount(n)
        p.blendMode = BlendMode.DST_OVER
        put(p)
        p.blendMode = mode; p.colorFilter = filter
    }

    /** [p] adds what it draws to what is there already. */
    fun begin(p: Paint) { p.colorFilter = half; p.blendMode = BlendMode.COLOR_DODGE }

    fun on(b: ModBlend) = b == ModBlend.MULTIPLY_ADD
    fun on(b: ElementBlend) = b == ElementBlend.MULTIPLY_ADD
}
