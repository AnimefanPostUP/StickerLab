package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.CornerPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ShapeSpecs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The pictures of Shape elements: the shape drawn into a bitmap whose long edge is [edge]
 * pixels, then used like a sticker's picture. Kept per look and size, shared by every renderer.
 */
object ShapePictures {
    private const val MAX = 48
    /** Reference size the outline is built at (a unit box of ±R). */
    private const val R = 100f

    private data class Key(val values: List<Float>, val fill: Int, val stroke: Int, val edge: Int)

    private val cache = object : LinkedHashMap<Key, PreparedSticker>(MAX, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, PreparedSticker>?) = size > MAX
    }

    fun get(el: Element, edge: Int): PreparedSticker? {
        val e = edge.coerceIn(16, 4096)
        val values = ShapeSpecs.params.map { el.shapeValue(it.key) }
        val k = Key(values, el.shapeColor("fill"), el.shapeColor("stroke"), e)
        synchronized(cache) { cache[k]?.let { return it } }
        val b = render(el, e) ?: return null
        val p = PreparedSticker(b, null, e)
        synchronized(cache) { cache[k] = p }
        return p
    }

    /** The outline of [el]'s shape around (0, 0), before turning, in reference units. */
    fun path(el: Element): Path {
        val kind = Math.round(el.shapeValue("shape"))
        val aspect = el.shapeValue("aspect").coerceIn(-1f, 1f)
        // aspect > 0 = wider, < 0 = taller
        val hw = if (aspect >= 0f) R else R * (1f + aspect * 0.85f)
        val hh = if (aspect <= 0f) R else R * (1f - aspect * 0.85f)
        val corner = el.shapeValue("corner").coerceIn(0f, 1f)
        val n = el.shapeValue("points").roundToInt().coerceIn(3, 16)
        val inner = el.shapeValue("inner").coerceIn(0.05f, 0.95f)
        val p = Path()
        fun poly(pts: List<Pair<Float, Float>>) {
            pts.forEachIndexed { i, (x, y) -> if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }
            p.close()
        }
        fun radial(count: Int, rOut: Float, rIn: Float?, start: Double = -Math.PI / 2): List<Pair<Float, Float>> {
            val pts = ArrayList<Pair<Float, Float>>()
            val steps = if (rIn != null) count * 2 else count
            for (i in 0 until steps) {
                val a = start + i * 2 * Math.PI / steps
                val r = if (rIn != null && i % 2 == 1) rIn else rOut
                pts += (r * cos(a)).toFloat() * hw / R to (r * sin(a)).toFloat() * hh / R
            }
            return pts
        }
        when (kind) {
            ShapeSpecs.RECT -> {
                val rr = corner * min(hw, hh)
                p.addRoundRect(-hw, -hh, hw, hh, rr, rr, Path.Direction.CW)
            }
            ShapeSpecs.CIRCLE -> p.addOval(-hw, -hh, hw, hh, Path.Direction.CW)
            ShapeSpecs.TRIANGLE -> poly(listOf(0f to -hh, hw to hh, -hw to hh))
            ShapeSpecs.STAR -> poly(radial(n, R, R * inner))
            ShapeSpecs.POLYGON -> poly(radial(n, R, null))
            ShapeSpecs.HEART -> {
                p.moveTo(0f, hh)
                p.cubicTo(-hw * 0.55f, hh * 0.55f, -hw * 1.05f, hh * 0.05f, -hw * 0.98f, -hh * 0.38f)
                p.cubicTo(-hw * 0.92f, -hh * 0.95f, -hw * 0.18f, -hh * 1.05f, 0f, -hh * 0.5f)
                p.cubicTo(hw * 0.18f, -hh * 1.05f, hw * 0.92f, -hh * 0.95f, hw * 0.98f, -hh * 0.38f)
                p.cubicTo(hw * 1.05f, hh * 0.05f, hw * 0.55f, hh * 0.55f, 0f, hh)
                p.close()
            }
            ShapeSpecs.RING -> {
                p.fillType = Path.FillType.EVEN_ODD
                p.addOval(-hw, -hh, hw, hh, Path.Direction.CW)
                p.addOval(-hw * inner, -hh * inner, hw * inner, hh * inner, Path.Direction.CW)
            }
            ShapeSpecs.DIAMOND -> poly(listOf(0f to -hh, hw to 0f, 0f to hh, -hw to 0f))
            ShapeSpecs.ARROW -> {
                val shaft = hh * inner
                val head = -hw + 2 * hw * 0.55f
                poly(listOf(-hw to -shaft, head to -shaft, head to -hh, hw to 0f, head to hh, head to shaft, -hw to shaft))
            }
            ShapeSpecs.CROSS -> {
                val a = hw * inner * 0.7f; val b = hh * inner * 0.7f
                poly(listOf(-a to -hh, a to -hh, a to -b, hw to -b, hw to b, a to b, a to hh, -a to hh, -a to b, -hw to b, -hw to -b, -a to -b))
            }
            ShapeSpecs.BURST -> poly(radial(n * 2, R, R * (0.55f + 0.4f * inner)))
            ShapeSpecs.BUBBLE -> {
                val bh = hh * 0.72f
                val top = -hh
                val bottom = top + 2 * bh
                val rr = max(corner, 0.25f) * min(hw, bh)
                p.addRoundRect(-hw, top, hw, bottom, rr, rr, Path.Direction.CW)
                val tail = Path().apply {
                    moveTo(-hw * 0.45f, bottom - 1f)
                    lineTo(-hw * 0.6f, hh)
                    lineTo(-hw * 0.05f, bottom - 1f)
                    close()
                }
                p.op(tail, Path.Op.UNION)
            }
            ShapeSpecs.LINE -> {
                val t = max(2f, hh * 0.12f)
                val rr = corner * t
                p.addRoundRect(-hw, -t, hw, t, rr, rr, Path.Direction.CW)
            }
            else -> p.addRect(-hw, -hh, hw, hh, Path.Direction.CW)
        }
        val rot = el.shapeValue("rotate")
        if (rot != 0f) p.transform(Matrix().apply { setRotate(rot) })
        return p
    }

    /** Shapes drawn with straight lines: their corners are rounded by [CornerPathEffect]. */
    private fun cornered(kind: Int) = kind in setOf(ShapeSpecs.TRIANGLE, ShapeSpecs.STAR, ShapeSpecs.POLYGON, ShapeSpecs.DIAMOND, ShapeSpecs.ARROW, ShapeSpecs.CROSS)

    fun render(el: Element, edge: Int): Bitmap? {
        val kind = Math.round(el.shapeValue("shape"))
        val path = path(el)
        val strokeW = el.shapeValue("stroke").coerceIn(0f, 1f) * 0.25f * R
        val fill = el.shapeValue("fill") > 0.5f
        val fillC = el.shapeColor("fill")
        val strokeC = el.shapeColor("stroke")
        if (!fill && (strokeW <= 0f || Color.alpha(strokeC) == 0)) return null
        val b = RectF()
        path.computeBounds(b, true)
        val pad = strokeW / 2 + R * 0.03f
        b.inset(-pad, -pad)
        val scale = edge / max(b.width(), b.height()).coerceAtLeast(1f)
        val bmp = Bitmap.createBitmap(max(1, ceil(b.width() * scale).toInt()), max(1, ceil(b.height() * scale).toInt()), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(scale, scale)
        c.translate(-b.left, -b.top)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val corner = el.shapeValue("corner").coerceIn(0f, 1f)
        if (cornered(kind) && corner > 0f) paint.pathEffect = CornerPathEffect(corner * R * 0.6f)
        if (fill) {
            paint.style = Paint.Style.FILL
            paint.color = fillC
            c.drawPath(path, paint)
        }
        if (strokeW > 0f && Color.alpha(strokeC) > 0) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = strokeW
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = strokeC
            c.drawPath(path, paint)
        }
        return bmp
    }
}
