package android.graphics

import org.jetbrains.skia.Font
import org.jetbrains.skia.FontEdging
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeCap
import org.jetbrains.skia.PaintStrokeJoin
import org.jetbrains.skia.PathBuilder
import org.jetbrains.skia.PathAddMode
import org.jetbrains.skia.Paint as SkPaint

/**
 * android.graphics.Paint on Skia: Android's one object for shape and text drawing. Kept as plain
 * fields; [sk] and [font] turn them into Skia's paint and font when something is drawn.
 */
open class Paint(flags: Int = 0) {
    enum class Style(internal val sk: PaintMode) { FILL(PaintMode.FILL), STROKE(PaintMode.STROKE), FILL_AND_STROKE(PaintMode.STROKE_AND_FILL) }
    enum class Cap(internal val sk: PaintStrokeCap) { BUTT(PaintStrokeCap.BUTT), ROUND(PaintStrokeCap.ROUND), SQUARE(PaintStrokeCap.SQUARE) }
    enum class Join(internal val sk: PaintStrokeJoin) { MITER(PaintStrokeJoin.MITER), ROUND(PaintStrokeJoin.ROUND), BEVEL(PaintStrokeJoin.BEVEL) }
    enum class Align { LEFT, CENTER, RIGHT }

    /** android.graphics.Paint.FontMetrics */
    open class FontMetrics {
        @JvmField var top = 0f
        @JvmField var ascent = 0f
        @JvmField var descent = 0f
        @JvmField var bottom = 0f
        @JvmField var leading = 0f
    }

    class FontMetricsInt {
        @JvmField var top = 0
        @JvmField var ascent = 0
        @JvmField var descent = 0
        @JvmField var bottom = 0
        @JvmField var leading = 0
    }

    // ---------------------------------------------------------------- state

    var color: Int = 0xFF000000.toInt()
    var isAntiAlias = false
    var isFilterBitmap = true
    var isDither = false
    var isFakeBoldText = false
    var isUnderlineText = false
    var isStrikeThruText = false
    var isSubpixelText = false
    var isLinearText = false
    var style: Style = Style.FILL
    var strokeWidth = 0f
    var strokeMiter = 4f
    var strokeCap: Cap = Cap.BUTT
    var strokeJoin: Join = Join.MITER
    var shader: Shader? = null
    var colorFilter: ColorFilter? = null
    var maskFilter: MaskFilter? = null
    var pathEffect: PathEffect? = null
    var blendMode: BlendMode? = null
    var textSize = 12f
    var textScaleX = 1f
    var textSkewX = 0f
    var letterSpacing = 0f
    var textAlign: Align = Align.LEFT
    var typeface: Typeface? = null
    var fontFeatureSettings: String? = null
    var hinting = 0
    private var shadow: FloatArray? = null
    private var shadowColor = 0

    constructor(paint: Paint) : this(0) { set(paint) }

    var alpha: Int
        get() = color ushr 24
        set(a) { color = (color and 0x00FFFFFF) or ((a and 0xFF) shl 24) }

    fun setARGB(a: Int, r: Int, g: Int, b: Int) { color = Color.argb(a, r, g, b) }

    var flags: Int
        get() = (if (isAntiAlias) ANTI_ALIAS_FLAG else 0) or (if (isFilterBitmap) FILTER_BITMAP_FLAG else 0) or
            (if (isDither) DITHER_FLAG else 0) or (if (isUnderlineText) UNDERLINE_TEXT_FLAG else 0) or
            (if (isStrikeThruText) STRIKE_THRU_TEXT_FLAG else 0) or (if (isFakeBoldText) FAKE_BOLD_TEXT_FLAG else 0) or
            (if (isLinearText) LINEAR_TEXT_FLAG else 0) or (if (isSubpixelText) SUBPIXEL_TEXT_FLAG else 0)
        set(f) {
            isAntiAlias = f and ANTI_ALIAS_FLAG != 0; isFilterBitmap = f and FILTER_BITMAP_FLAG != 0
            isDither = f and DITHER_FLAG != 0; isUnderlineText = f and UNDERLINE_TEXT_FLAG != 0
            isStrikeThruText = f and STRIKE_THRU_TEXT_FLAG != 0; isFakeBoldText = f and FAKE_BOLD_TEXT_FLAG != 0
            isLinearText = f and LINEAR_TEXT_FLAG != 0; isSubpixelText = f and SUBPIXEL_TEXT_FLAG != 0
        }

    init { this.flags = flags or HIDDEN_DEFAULT_PAINT_FLAGS }

    /** Old style blending: kept as a blend mode. */
    var xfermode: Xfermode?
        get() = blendMode?.let { Xfermode(it) }
        set(x) { blendMode = x?.blend }

    fun setXfermode(x: Xfermode?): Xfermode? { xfermode = x; return x }

    fun setShadowLayer(radius: Float, dx: Float, dy: Float, shadowColor: Int) {
        if (radius <= 0f) { clearShadowLayer(); return }
        shadow = floatArrayOf(radius, dx, dy); this.shadowColor = shadowColor
    }

    fun clearShadowLayer() { shadow = null }

    fun reset() {
        color = 0xFF000000.toInt(); flags = HIDDEN_DEFAULT_PAINT_FLAGS
        style = Style.FILL; strokeWidth = 0f; strokeMiter = 4f; strokeCap = Cap.BUTT; strokeJoin = Join.MITER
        shader = null; colorFilter = null; maskFilter = null; pathEffect = null; blendMode = null
        textSize = 12f; textScaleX = 1f; textSkewX = 0f; letterSpacing = 0f; textAlign = Align.LEFT; typeface = null
        fontFeatureSettings = null; hinting = 0; shadow = null; shadowColor = 0
    }

    fun set(src: Paint) {
        if (src === this) return
        color = src.color; flags = src.flags
        style = src.style; strokeWidth = src.strokeWidth; strokeMiter = src.strokeMiter; strokeCap = src.strokeCap; strokeJoin = src.strokeJoin
        shader = src.shader; colorFilter = src.colorFilter; maskFilter = src.maskFilter; pathEffect = src.pathEffect; blendMode = src.blendMode
        textSize = src.textSize; textScaleX = src.textScaleX; textSkewX = src.textSkewX; letterSpacing = src.letterSpacing
        textAlign = src.textAlign; typeface = src.typeface; fontFeatureSettings = src.fontFeatureSettings; hinting = src.hinting
        shadow = src.shadow?.copyOf(); shadowColor = src.shadowColor
    }

    // ---------------------------------------------------------------- Skia

    private val skPaint = SkPaint()

    /** This paint as a Skia paint (one reused object: valid until the next call). */
    internal fun sk(): SkPaint {
        val p = skPaint
        p.color = color
        p.isAntiAlias = isAntiAlias
        p.isDither = isDither
        p.mode = style.sk
        p.strokeWidth = strokeWidth
        p.strokeMiter = strokeMiter
        p.strokeCap = strokeCap.sk
        p.strokeJoin = strokeJoin.sk
        val sh = shader
        if (sh is BitmapShader) sh.filtered(isFilterBitmap)
        p.shader = sh?.sk
        p.colorFilter = colorFilter?.sk
        p.maskFilter = maskFilter?.sk
        p.pathEffect = pathEffect?.sk
        p.blendMode = (blendMode ?: BlendMode.SRC_OVER).sk
        p.imageFilter = shadow?.let { (r, dx, dy) ->
            val sigma = 0.57735f * r + 0.5f
            ImageFilter.makeDropShadow(dx, dy, sigma, sigma, shadowColor, null, null)
        }
        return p
    }

    private var fontCache: Font? = null
    private var fontKey: Any? = null

    /** The Skia font of the text settings. */
    internal fun font(): Font {
        val tf = (typeface ?: Typeface.DEFAULT).sk
        val key = listOf(tf.uniqueId, textSize, textScaleX, textSkewX, isFakeBoldText, isAntiAlias, isSubpixelText)
        fontCache?.let { if (key == fontKey) return it }
        return Font(tf, textSize, textScaleX, textSkewX).apply {
            isEmboldened = isFakeBoldText
            edging = if (isAntiAlias) FontEdging.ANTI_ALIAS else FontEdging.ALIAS
            isSubpixel = true
        }.also { fontCache = it; fontKey = key }
    }

    internal fun runs(text: String): List<TextRuns.Run> = TextRuns.split(text, font().typeface ?: Typeface.DEFAULT.sk)

    /** Width of each run (with letter spacing). */
    internal fun runWidth(run: TextRuns.Run): Float {
        val f = TextRuns.font(font(), run)
        val w = f.measureTextWidth(run.text)
        return if (letterSpacing == 0f) w else w + letterSpacing * textSize * run.text.codePointCount(0, run.text.length)
    }

    // ---------------------------------------------------------------- text

    fun measureText(text: String): Float = runs(text).sumOf { runWidth(it).toDouble() }.toFloat()
    fun measureText(text: CharSequence, start: Int, end: Int): Float = measureText(text.subSequence(start, end).toString())
    fun measureText(text: String, start: Int, end: Int): Float = measureText(text.substring(start, end))
    fun measureText(text: CharArray, index: Int, count: Int): Float = measureText(String(text, index, count))

    fun getTextWidths(text: String, widths: FloatArray): Int {
        var i = 0; var k = 0
        while (i < text.length) {
            val n = Character.charCount(text.codePointAt(i))
            widths[k++] = measureText(text.substring(i, i + n))
            for (j in 1 until n) widths[k++] = 0f
            i += n
        }
        return k
    }

    fun breakText(text: String, measureForwards: Boolean, maxWidth: Float, measuredWidth: FloatArray?): Int {
        val s = if (measureForwards) text else text.reversed()
        var w = 0f
        var i = 0
        while (i < s.length) {
            val n = Character.charCount(s.codePointAt(i))
            val cw = measureText(s.substring(i, i + n))
            if (w + cw > maxWidth) break
            w += cw; i += n
        }
        measuredWidth?.let { it[0] = w }
        return i
    }

    fun getTextBounds(text: String, start: Int, end: Int, bounds: Rect) {
        val r = RectF()
        textBounds(text.substring(start, end), r)
        r.roundOut(bounds)
    }

    fun getTextBounds(text: CharSequence, start: Int, end: Int, bounds: Rect) = getTextBounds(text.toString(), start, end, bounds)
    fun getTextBounds(text: CharArray, index: Int, count: Int, bounds: Rect) = getTextBounds(String(text), index, index + count, bounds)

    private fun textBounds(text: String, out: RectF) {
        out.setEmpty()
        var x = 0f
        for (run in runs(text)) {
            val f = TextRuns.font(font(), run)
            val b = f.measureText(run.text, sk())
            if (!(b.right <= b.left || b.bottom <= b.top)) out.union(b.left + x, b.top, b.right + x, b.bottom)
            x += runWidth(run)
        }
    }

    val fontMetrics: FontMetrics get() = FontMetrics().also { getFontMetrics(it) }

    fun getFontMetrics(metrics: FontMetrics?): Float {
        val m = font().metrics
        metrics?.apply { top = m.top; ascent = m.ascent; descent = m.descent; bottom = m.bottom; leading = m.leading }
        return m.descent - m.ascent + m.leading
    }

    val fontMetricsInt: FontMetricsInt get() = FontMetricsInt().also { getFontMetricsInt(it) }

    fun getFontMetricsInt(fmi: FontMetricsInt?): Int {
        val m = font().metrics
        fmi?.apply {
            top = kotlin.math.floor(m.top).toInt(); ascent = kotlin.math.round(m.ascent).toInt(); descent = kotlin.math.round(m.descent).toInt()
            bottom = kotlin.math.ceil(m.bottom).toInt(); leading = kotlin.math.round(m.leading).toInt()
        }
        return kotlin.math.round(m.descent - m.ascent + m.leading).toInt()
    }

    val fontSpacing: Float get() = getFontMetrics(null)

    fun ascent(): Float = font().metrics.ascent
    fun descent(): Float = font().metrics.descent

    /** Outline of [text] drawn at ([x], [y]) (baseline), with the text alignment. */
    fun getTextPath(text: String, start: Int, end: Int, x: Float, y: Float, path: Path) {
        val s = text.substring(start, end)
        var px = x - alignOffset(s)
        val b = PathBuilder()
        for (run in runs(s)) {
            val f = TextRuns.font(font(), run)
            val glyphs = f.getStringGlyphs(run.text)
            val xs = f.getXPositions(glyphs, 0f)
            val ls = letterSpacing * textSize
            for (g in glyphs.indices) {
                val gp = f.getPath(glyphs[g]) ?: continue
                b.addPath(gp, px + xs[g] + ls * g, y, PathAddMode.APPEND)
            }
            px += runWidth(run)
        }
        path.reset()
        path.addPath(Path().also { p -> p.builder.addPath(b.detach(), PathAddMode.APPEND); p.changed() })
    }

    fun getTextPath(text: CharArray, index: Int, count: Int, x: Float, y: Float, path: Path) =
        getTextPath(String(text, index, count), 0, count, x, y, path)

    internal fun alignOffset(text: String): Float = when (textAlign) {
        Align.LEFT -> 0f
        Align.CENTER -> measureText(text) / 2f
        Align.RIGHT -> measureText(text)
    }

    fun hasGlyph(string: String): Boolean = runs(string).all { r -> TextRuns.font(font(), r).getStringGlyphs(r.text).all { it.toInt() != 0 } }

    companion object {
        const val ANTI_ALIAS_FLAG = 0x01
        const val FILTER_BITMAP_FLAG = 0x02
        const val DITHER_FLAG = 0x04
        const val UNDERLINE_TEXT_FLAG = 0x08
        const val STRIKE_THRU_TEXT_FLAG = 0x10
        const val FAKE_BOLD_TEXT_FLAG = 0x20
        const val LINEAR_TEXT_FLAG = 0x40
        const val SUBPIXEL_TEXT_FLAG = 0x80
        const val EMBEDDED_BITMAP_TEXT_FLAG = 0x400
        const val HINTING_OFF = 0
        const val HINTING_ON = 1

        /** Android sets bitmap filtering on every new paint (since Android 9). */
        private const val HIDDEN_DEFAULT_PAINT_FLAGS = FILTER_BITMAP_FLAG
    }
}
