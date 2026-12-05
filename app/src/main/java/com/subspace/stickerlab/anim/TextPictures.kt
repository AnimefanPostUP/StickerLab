package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.subspace.stickerlab.data.TextAlign
import com.subspace.stickerlab.data.TextFont
import com.subspace.stickerlab.data.TextSettings
import kotlin.math.ceil
import kotlin.math.max

/**
 * The pictures of Text elements: the text drawn into a bitmap whose long edge is [edge] pixels,
 * then used like a sticker's picture (placed by the transform, effects on top). Kept per text,
 * look and size (a few dozen), shared by every renderer.
 */
object TextPictures {
    private const val MAX = 48
    /** Reference text size the layout is measured at (then scaled to the edge). */
    private const val REF = 100f

    private data class Key(val t: TextSettings, val edge: Int)

    private val cache = object : LinkedHashMap<Key, PreparedSticker>(MAX, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, PreparedSticker>?) = size > MAX
    }

    private val faces = HashMap<TextFont, Typeface>()

    @Synchronized
    private fun face(f: TextFont): Typeface = faces.getOrPut(f) {
        runCatching { Typeface.create(f.family, if (f.bold) Typeface.BOLD else Typeface.NORMAL) }.getOrDefault(Typeface.DEFAULT_BOLD)
    }

    /** The picture of [t] with a long edge of [edge] pixels; null = nothing to show (no text). */
    fun get(t: TextSettings, edge: Int): PreparedSticker? {
        if (t.text.isBlank()) return null
        val e = edge.coerceIn(16, 4096)
        val k = Key(t, e)
        synchronized(cache) { cache[k]?.let { return it } }
        val p = PreparedSticker(render(t, e), null)
        synchronized(cache) { cache[k] = p }
        return p
    }

    fun render(t: TextSettings, edge: Int): Bitmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = face(t.font)
            textSize = REF
            letterSpacing = t.letterSpacing
        }
        val lines = t.text.split('\n')
        val fm = paint.fontMetrics
        val glyphH = fm.descent - fm.ascent
        val lineH = glyphH * t.lineSpacing.coerceAtLeast(0.1f)
        val widths = lines.map { paint.measureText(it) }
        val textW = max(1f, widths.max())
        // the outline is drawn centered on the letters' edges: half of it sticks out
        val stroke = t.outline.coerceAtLeast(0f) * 0.3f * REF
        val pad = stroke / 2 + REF * 0.06f
        val w = textW + 2 * pad
        val h = glyphH + lineH * (lines.size - 1) + 2 * pad
        val scale = edge / max(w, h)
        val bmp = Bitmap.createBitmap(max(1, ceil(w * scale).toInt()), max(1, ceil(h * scale).toInt()), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(scale, scale)
        lines.forEachIndexed { i, line ->
            val x = pad + when (t.align) {
                TextAlign.LEFT -> 0f
                TextAlign.CENTER -> (textW - widths[i]) / 2
                TextAlign.RIGHT -> textW - widths[i]
            }
            val y = pad - fm.ascent + i * lineH
            if (stroke > 0f && Color.alpha(t.outlineArgb) > 0) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = stroke
                paint.strokeJoin = Paint.Join.ROUND
                paint.color = t.outlineArgb
                c.drawText(line, x, y, paint)
            }
            paint.style = Paint.Style.FILL
            paint.color = t.colorArgb
            c.drawText(line, x, y, paint)
        }
        return bmp
    }
}
