package com.subspace.stickerlab.art

import android.graphics.RectF
import com.subspace.stickerlab.anim.ShapePictures
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ElementKind
import com.subspace.stickerlab.data.Migration
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** How a drawing sits in its scene element: a Shape becomes a Texture, and changes of the canvas do not move what is seen. */
object ArtElements {
    /** Room around a converted shape, as a share of its size: to draw beside it. */
    private const val ROOM = 0.3f

    /** The old outline is built at ±100, [ArtShapes.fromLegacy] at ±500. */
    private const val UNITS = 5f

    /** [el] as a Texture with a drawing that shows the same shape (as it is when it has one). */
    fun withDrawing(el: Element): Element {
        if (el.art != null) return Migration.drawingToTexture(el)
        val turn = el.shapeValue("rotate")
        // the old picture: cut to its (turned) outline, with its line and a little air
        val line = el.shapeValue("stroke").coerceIn(0f, 1f) * 25f
        val pic = RectF().also { ShapePictures.path(el).computeBounds(it, true); it.inset(-line / 2 - 3f, -line / 2 - 3f) }
        val long = max(pic.width(), pic.height()).coerceAtLeast(1f) * UNITS
        // where the middle of the outline is before turning: the primitive sits around it
        val plain = ArtGeometry.bounds(ArtGeometry.fromAndroid(ShapePictures.path(el.copy(shape = el.shape + ("rotate" to 0f)))))
        val cx = if (plain == null) 0f else (plain[0] + plain[2]) / 2 * UNITS
        val cy = if (plain == null) 0f else (plain[1] + plain[3]) / 2 * UNITS
        val a = Math.toRadians(turn.toDouble()); val cs = cos(a).toFloat(); val sn = sin(a).toFloat()
        val style = ArtStyle(
            fill = ArtPaint(if (el.shapeValue("fill") > 0.5f) ArtPaintKind.SOLID else ArtPaintKind.NONE, el.shapeColor("fill")),
            line = ArtPaint(if (line > 0f) ArtPaintKind.SOLID else ArtPaintKind.NONE, el.shapeColor("stroke")),
            width = if (line > 0f) line * UNITS else ArtStyle().width,
        )
        val node = ArtNode(
            kind = ArtKind.SHAPE, shape = ArtShapes.fromLegacy(el.shape), style = style,
            place = ArtPlace(cx * cs - cy * sn, cx * sn + cy * cs, rotation = turn),
        )
        val side = ceil(long * (1f + ROOM)).toInt().coerceIn(ArtDoc.MIN_SIZE, ArtDoc.MAX_SIZE)
        val doc = ArtDoc(pic.centerX() * UNITS - side / 2f, pic.centerY() * UNITS - side / 2f, side, side, listOf(node))
        return el.copy(kind = ElementKind.TEXTURE, art = doc, transform = el.transform.copy(size = el.transform.size * side / long))
    }

    /** [el] as a Shape again, without its drawing: the shape it was made from, as large as it would be in the drawing. */
    fun plain(el: Element): Element {
        val unit = withDrawing(el.copy(art = null, transform = el.transform.copy(size = 1f)))
        val back = put(el, unit.art ?: return el)
        return back.copy(kind = ElementKind.SHAPE, art = null, transform = back.transform.copy(size = back.transform.size / unit.transform.size))
    }

    /** [el] with the drawing [new]: a cropped or enlarged canvas moves and sizes the element so the parts stay where they were in the scene. */
    fun put(el: Element, new: ArtDoc): Element {
        val from = withDrawing(el)
        val old = from.art ?: return el
        val t = from.transform
        // frame units per art unit
        val k = t.size / old.long
        val dx = (new.x + new.w / 2f - old.x - old.w / 2f) * k * t.scale * t.scaleX * (if (t.flipX) -1f else 1f)
        val dy = (new.y + new.h / 2f - old.y - old.h / 2f) * k * t.scale * t.scaleY * (if (t.flipY) -1f else 1f)
        val a = Math.toRadians(t.rotation.toDouble()); val cs = cos(a).toFloat(); val sn = sin(a).toFloat()
        return from.copy(art = new, transform = t.copy(x = t.x + dx * cs - dy * sn, y = t.y + dx * sn + dy * cs, size = k * new.long))
    }
}
