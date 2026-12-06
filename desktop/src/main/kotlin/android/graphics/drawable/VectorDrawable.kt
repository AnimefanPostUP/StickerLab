package android.graphics.drawable

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import com.subspace.stickerlab.R
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Android vector drawables (the XML files in res/drawable, read from the classpath): paths in groups with
 * fill / stroke, enough for the app's icons.
 */
class VectorDrawable private constructor(private val root: Element) : Drawable() {
    private val vw = root.attr("viewportWidth")?.toFloatOrNull() ?: 24f
    private val vh = root.attr("viewportHeight")?.toFloatOrNull() ?: 24f
    override val intrinsicWidth: Int get() = root.attr("width")?.removeSuffix("dp")?.toFloatOrNull()?.toInt() ?: vw.toInt()
    override val intrinsicHeight: Int get() = root.attr("height")?.removeSuffix("dp")?.toFloatOrNull()?.toInt() ?: vh.toInt()

    override fun draw(canvas: Canvas) {
        val s = canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width() / vw, bounds.height() / vh)
        drawGroup(canvas, root)
        canvas.restoreToCount(s)
    }

    private fun drawGroup(c: Canvas, g: Element) {
        val kids = g.childNodes
        for (i in 0 until kids.length) {
            val e = kids.item(i) as? Element ?: continue
            when (e.tagName) {
                "group" -> {
                    val s = c.save()
                    val m = Matrix()
                    val px = e.attr("pivotX")?.toFloatOrNull() ?: 0f
                    val py = e.attr("pivotY")?.toFloatOrNull() ?: 0f
                    m.postTranslate(-px, -py)
                    m.postScale(e.attr("scaleX")?.toFloatOrNull() ?: 1f, e.attr("scaleY")?.toFloatOrNull() ?: 1f)
                    m.postRotate(e.attr("rotation")?.toFloatOrNull() ?: 0f)
                    m.postTranslate(px + (e.attr("translateX")?.toFloatOrNull() ?: 0f), py + (e.attr("translateY")?.toFloatOrNull() ?: 0f))
                    c.concat(m)
                    drawGroup(c, e)
                    c.restoreToCount(s)
                }
                "path" -> drawPath(c, e)
            }
        }
    }

    private fun drawPath(c: Canvas, e: Element) {
        val data = e.attr("pathData") ?: return
        val sk = org.jetbrains.skia.Path.makeFromSVGString(data) ?: return
        val p = Path().also { it.builder.addPath(sk, org.jetbrains.skia.PathAddMode.APPEND); it.changed() }
        if (e.attr("fillType") == "evenOdd") p.fillType = Path.FillType.EVEN_ODD
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        color(e.attr("fillColor"))?.let { col ->
            paint.style = Paint.Style.FILL
            paint.color = col
            paint.alpha = (paint.alpha * (e.attr("fillAlpha")?.toFloatOrNull() ?: 1f) * alpha / 255f).toInt()
            c.drawPath(p, paint)
        }
        color(e.attr("strokeColor"))?.let { col ->
            paint.style = Paint.Style.STROKE
            paint.color = col
            paint.alpha = (paint.alpha * (e.attr("strokeAlpha")?.toFloatOrNull() ?: 1f) * alpha / 255f).toInt()
            paint.strokeWidth = e.attr("strokeWidth")?.toFloatOrNull() ?: 0f
            paint.strokeCap = when (e.attr("strokeLineCap")) { "round" -> Paint.Cap.ROUND; "square" -> Paint.Cap.SQUARE; else -> Paint.Cap.BUTT }
            paint.strokeJoin = when (e.attr("strokeLineJoin")) { "round" -> Paint.Join.ROUND; "bevel" -> Paint.Join.BEVEL; else -> Paint.Join.MITER }
            c.drawPath(p, paint)
        }
    }

    companion object {
        private fun Element.attr(name: String): String? =
            getAttributeNS("http://schemas.android.com/apk/res/android", name).ifEmpty { getAttribute("android:$name") }.ifEmpty { null }

        private fun color(s: String?): Int? {
            val h = s?.removePrefix("#") ?: return null
            if (h.startsWith("@")) return null
            return when (h.length) {
                3 -> (0xFF000000 or (h.map { "$it$it" }.joinToString("").toLong(16))).toInt()
                4 -> h.map { "$it$it" }.joinToString("").toLong(16).toInt()
                6 -> (0xFF000000 or h.toLong(16)).toInt()
                8 -> h.toLong(16).toInt()
                else -> null
            }
        }

        /** The drawable of a resource id ([R.drawable]); null if it is not a vector drawable here. */
        fun load(id: Int): VectorDrawable? {
            val name = R.drawable.names[id] ?: return null
            val stream = VectorDrawable::class.java.getResourceAsStream("/drawable/$name.xml") ?: return null
            return stream.use {
                val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
                VectorDrawable(f.newDocumentBuilder().parse(it).documentElement)
            }
        }
    }
}
