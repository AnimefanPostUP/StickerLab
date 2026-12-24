package com.subspace.stickerlab.art

import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Region
import android.graphics.Shader
import android.graphics.SweepGradient
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** The outlines of vector parts as Android paths, how they are painted, and what lies under a finger. */
object ArtOutlines {
    /** Outlines made lately, by part object: a changed part is a new object. */
    private class Same(val o: Any) {
        override fun equals(other: Any?) = other is Same && other.o === o
        override fun hashCode() = System.identityHashCode(o)
    }

    private val kept = object : LinkedHashMap<Same, Path>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Same, Path>?) = size > 256
    }

    /** [n]'s outline in its own space; null = it has none (pixels, a plain group). Shared: copy it before changing it. */
    fun of(n: ArtNode): Path? {
        val key = Same(n)
        synchronized(kept) { kept[key] }?.let { return it }
        val p = make(n) ?: return null
        synchronized(kept) { kept[key] = p }
        return p
    }

    private fun make(n: ArtNode): Path? = when (n.kind) {
        ArtKind.SHAPE -> n.shape?.let { ArtGeometry.toAndroid(ArtShapes.outline(it)) }
        ArtKind.PATH -> n.path?.let { ArtGeometry.toAndroid(it) }
        ArtKind.PIXELS -> null
        ArtKind.GROUP -> if (!n.combine) null else combined(n.children)
    }

    /** The outlines of [parts] put together from the back to the front as their [ArtNode.op]s say. */
    private fun combined(parts: List<ArtNode>): Path {
        val out = Path()
        var first = true
        for (n in parts) {
            if (!n.visible) continue
            // (a plain group inside a combined one joins with all it holds)
            val own = of(n) ?: (if (n.isGroup) combined(n.children) else continue)
            val p = Path(own).apply { transform(ArtMatrix.of(n.place).android()) }
            if (first) { out.set(p); first = false; continue }
            out.op(p, when (n.op) {
                ArtOp.ADD -> Path.Op.UNION
                ArtOp.SUBTRACT -> Path.Op.DIFFERENCE
                ArtOp.INTERSECT -> Path.Op.INTERSECT
                ArtOp.EXCLUDE -> Path.Op.XOR
            })
        }
        return out
    }

    /** The paint filling with [p] over [box]; null = nothing to paint. */
    fun paint(p: ArtPaint, box: RectF): Paint? {
        if (p.kind == ArtPaintKind.NONE) return null
        val out = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        if (p.kind == ArtPaintKind.SOLID) { out.color = p.color; return out }
        val cx = box.centerX(); val cy = box.centerY()
        val colors = intArrayOf(p.color, p.color2)
        out.shader = when (p.kind) {
            ArtPaintKind.LINEAR -> {
                val a = Math.toRadians(p.angle.toDouble())
                val dx = cos(a).toFloat(); val dy = sin(a).toFloat()
                // as far as the box reaches in that direction, so both colors are seen in full
                val r = max(0.5f, (abs(dx) * box.width() + abs(dy) * box.height()) / 2)
                LinearGradient(cx - dx * r, cy - dy * r, cx + dx * r, cy + dy * r, colors, null, Shader.TileMode.CLAMP)
            }
            ArtPaintKind.RADIAL -> RadialGradient(cx, cy, max(0.5f, max(box.width(), box.height()) / 2), colors, null, Shader.TileMode.CLAMP)
            // back to the first color, so there is no seam
            else -> SweepGradient(cx, cy, intArrayOf(p.color, p.color2, p.color), null).apply { setLocalMatrix(Matrix().apply { setRotate(p.angle, cx, cy) }) }
        }
        return out
    }

    /** The paint of [s]'s line over [box]; null = it has none. */
    fun linePaint(s: ArtStyle, box: RectF): Paint? {
        if (s.width <= 0f) return null
        return paint(s.line, box)?.apply {
            style = Paint.Style.STROKE
            strokeWidth = s.width
            strokeCap = when (s.cap) { ArtCap.ROUND -> Paint.Cap.ROUND; ArtCap.BUTT -> Paint.Cap.BUTT; ArtCap.SQUARE -> Paint.Cap.SQUARE }
            strokeJoin = when (s.join) { ArtJoin.ROUND -> Paint.Join.ROUND; ArtJoin.MITER -> Paint.Join.MITER; ArtJoin.BEVEL -> Paint.Join.BEVEL }
            strokeMiter = 8f
            if (s.dash > 0f) pathEffect = DashPathEffect(floatArrayOf(max(0.5f, s.dash * s.width), max(0.5f, s.gap * s.width)), 0f)
        }
    }

    /** The box around [n] and everything in it in its own space (lines included, masks and effects not); null = empty. */
    fun bounds(n: ArtNode): RectF? {
        when {
            n.kind == ArtKind.PIXELS -> return n.pixels?.let { RectF(it.x, it.y, it.x + it.w, it.y + it.h) }
            n.styled -> {
                val b = RectF()
                (of(n) ?: return null).computeBounds(b, true)
                if (b.isEmpty && b.width() == 0f && b.height() == 0f) return null
                if (n.style.line.kind != ArtPaintKind.NONE) b.inset(-n.style.width / 2, -n.style.width / 2)
                return b
            }
        }
        var out: RectF? = null
        for (k in n.children) {
            if (!k.visible) continue
            val b = bounds(k) ?: continue
            ArtMatrix.of(k.place).android().mapRect(b)
            out = out?.apply { union(b) } ?: b
        }
        return out
    }

    /**
     * The front-most part under canvas point ([x], [y]), [reach] art units around thin lines counted
     * in; null = nothing there. Parts of a group are found on their own; [pixels] looks into pixel layers.
     */
    fun hit(doc: ArtDoc, x: Float, y: Float, reach: Float, pixels: ArtPixelSource): String? {
        fun walk(nodes: List<ArtNode>, m: ArtMatrix): String? {
            for (n in nodes.asReversed()) {
                if (!n.visible || n.locked) continue
                val w = m * ArtMatrix.of(n.place)
                if (n.isGroup && !n.combine) { walk(n.children, w)?.let { return it }; continue }
                val inv = w.inverse() ?: continue
                val px = inv.x(x, y); val py = inv.y(x, y)
                if (n.kind == ArtKind.PIXELS) {
                    val p = n.pixels ?: continue
                    val b = pixels.bitmap(p) ?: continue
                    val bx = ((px - p.x) * b.width / p.w).toInt(); val by = ((py - p.y) * b.height / p.h).toInt()
                    if (px >= p.x && py >= p.y && bx in 0 until b.width && by in 0 until b.height && (b.getPixel(bx, by) ushr 24) > 24) return n.id
                    continue
                }
                if (touches(n, px, py, reach / w.scale.coerceAtLeast(1e-3f))) return n.id
            }
            return null
        }
        return walk(doc.nodes, ArtMatrix())
    }

    /** Point ([x], [y]) (in [n]'s own space) is on its fill or its line. */
    fun touches(n: ArtNode, x: Float, y: Float, reach: Float): Boolean {
        val p = of(n) ?: return false
        if (n.style.fill.kind != ArtPaintKind.NONE && inside(p, x, y)) return true
        val line = Path()
        Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = (if (n.style.line.kind != ArtPaintKind.NONE) n.style.width else 0f) + 2 * reach
            getFillPath(p, line)
        }
        return inside(line, x, y)
    }

    private fun inside(p: Path, x: Float, y: Float): Boolean {
        // (a region works in whole numbers: enlarged, so small shapes keep their form)
        val k = 8f
        val q = Path().also { p.transform(Matrix().apply { setTranslate(-x, -y); postScale(k, k) }, it) }
        return Region().apply { setPath(q, Region(-8, -8, 8, 8)) }.contains(0, 0)
    }
}
