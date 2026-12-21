package android.graphics

import org.jetbrains.skia.ClipMode
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.RRect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.VertexMode
import org.jetbrains.skia.Canvas as SkCanvas
import org.jetbrains.skia.Paint as SkPaint
import org.jetbrains.skia.Rect as SkRect

/**
 * android.graphics.Canvas on a Skia canvas: one drawing into a [Bitmap], or one around a canvas
 * Skia hands out (Compose's native canvas, a picture recorder). Every draw marks the target
 * bitmap as changed.
 */
open class Canvas() {
    private var target: Bitmap? = null
    private var skc: SkCanvas? = null
    private var w = 0
    private var h = 0

    constructor(bitmap: Bitmap) : this() { setBitmap(bitmap) }

    /** A canvas around [canvas] (of [width] × [height]); nothing to mark. */
    constructor(canvas: SkCanvas, width: Int, height: Int) : this() { skc = canvas; w = width; h = height }

    fun setBitmap(bitmap: Bitmap?) {
        target = bitmap
        skc = bitmap?.let { SkCanvas(it.sk) }
        w = bitmap?.width ?: 0
        h = bitmap?.height ?: 0
    }

    /** The Skia canvas (draws go here). */
    val nativeSkia: SkCanvas get() = skc ?: error("Canvas has no bitmap")

    private inline fun draw(f: SkCanvas.() -> Unit) {
        nativeSkia.f()
        target?.touch()
    }

    open val width: Int get() = w
    open val height: Int get() = h
    open val isHardwareAccelerated: Boolean get() = false
    var density: Int = 160
    val maximumBitmapWidth: Int get() = 32766
    val maximumBitmapHeight: Int get() = 32766

    // ---------------------------------------------------------------- state

    fun save(): Int = nativeSkia.save()
    fun saveLayer(bounds: RectF?, paint: Paint?): Int =
        nativeSkia.saveLayer(bounds?.let { SkRect.makeLTRB(it.left, it.top, it.right, it.bottom) }, paint?.sk())
    fun saveLayer(bounds: RectF?, paint: Paint?, saveFlags: Int): Int = saveLayer(bounds, paint)
    fun saveLayer(left: Float, top: Float, right: Float, bottom: Float, paint: Paint?): Int = saveLayer(RectF(left, top, right, bottom), paint)
    fun saveLayerAlpha(bounds: RectF?, alpha: Int): Int = saveLayer(bounds, Paint().also { it.alpha = alpha })
    fun saveLayerAlpha(left: Float, top: Float, right: Float, bottom: Float, alpha: Int): Int = saveLayerAlpha(RectF(left, top, right, bottom), alpha)
    fun restore() { nativeSkia.restore() }
    fun restoreToCount(saveCount: Int) { nativeSkia.restoreToCount(saveCount) }
    val saveCount: Int get() = nativeSkia.saveCount

    fun translate(dx: Float, dy: Float) { if (dx != 0f || dy != 0f) nativeSkia.translate(dx, dy) }
    fun scale(sx: Float, sy: Float) { if (sx != 1f || sy != 1f) nativeSkia.scale(sx, sy) }
    fun scale(sx: Float, sy: Float, px: Float, py: Float) {
        if (sx == 1f && sy == 1f) return
        translate(px, py); scale(sx, sy); translate(-px, -py)
    }
    fun rotate(degrees: Float) { if (degrees != 0f) nativeSkia.rotate(degrees) }
    fun rotate(degrees: Float, px: Float, py: Float) { if (degrees != 0f) nativeSkia.rotate(degrees, px, py) }
    fun skew(sx: Float, sy: Float) { nativeSkia.skew(sx, sy) }
    fun concat(matrix: Matrix?) { if (matrix != null && !matrix.isIdentity) nativeSkia.concat(matrix.sk33()) }
    fun setMatrix(matrix: Matrix?) {
        nativeSkia.resetMatrix()
        concat(matrix)
    }
    fun getMatrix(ctm: Matrix) { ctm.setValues(nativeSkia.localToDeviceAsMatrix33.mat) }
    val matrix: Matrix get() = Matrix().also { getMatrix(it) }

    // ---------------------------------------------------------------- clips

    fun clipRect(rect: RectF): Boolean = clipRect(rect.left, rect.top, rect.right, rect.bottom)
    fun clipRect(rect: Rect): Boolean = clipRect(rect.left.toFloat(), rect.top.toFloat(), rect.right.toFloat(), rect.bottom.toFloat())
    fun clipRect(left: Int, top: Int, right: Int, bottom: Int): Boolean = clipRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
    fun clipRect(left: Float, top: Float, right: Float, bottom: Float): Boolean {
        nativeSkia.clipRect(SkRect.makeLTRB(left, top, right, bottom), ClipMode.INTERSECT, false)
        return right > left && bottom > top
    }
    fun clipOutRect(rect: RectF): Boolean = clipOutRect(rect.left, rect.top, rect.right, rect.bottom)
    fun clipOutRect(rect: Rect): Boolean = clipOutRect(rect.left.toFloat(), rect.top.toFloat(), rect.right.toFloat(), rect.bottom.toFloat())
    fun clipOutRect(left: Int, top: Int, right: Int, bottom: Int): Boolean = clipOutRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
    fun clipOutRect(left: Float, top: Float, right: Float, bottom: Float): Boolean {
        nativeSkia.clipRect(SkRect.makeLTRB(left, top, right, bottom), ClipMode.DIFFERENCE, false)
        return true
    }
    fun clipPath(path: Path): Boolean { nativeSkia.clipPath(path.sk, ClipMode.INTERSECT, true); return true }
    fun clipOutPath(path: Path): Boolean { nativeSkia.clipPath(path.sk, ClipMode.DIFFERENCE, true); return true }

    fun getClipBounds(bounds: Rect): Boolean {
        bounds.set(0, 0, w, h)
        return w > 0 && h > 0
    }
    val clipBounds: Rect get() = Rect().also { getClipBounds(it) }
    fun quickReject(rect: RectF): Boolean = false
    fun quickReject(left: Float, top: Float, right: Float, bottom: Float): Boolean = false
    fun quickReject(path: Path): Boolean = false

    // ---------------------------------------------------------------- fills

    fun drawColor(color: Int) = drawColor(color, BlendMode.SRC_OVER)
    fun drawColor(color: Int, mode: PorterDuff.Mode) = drawColor(color, mode.blend)
    fun drawColor(color: Int, mode: BlendMode) = draw { drawPaint(SkPaint().also { it.color = color; it.blendMode = mode.sk }) }
    fun drawARGB(a: Int, r: Int, g: Int, b: Int) = drawColor(Color.argb(a, r, g, b))
    fun drawRGB(r: Int, g: Int, b: Int) = drawColor(Color.rgb(r, g, b))
    fun drawPaint(paint: Paint) = draw { drawPaint(paint.sk()) }

    // ---------------------------------------------------------------- shapes

    fun drawPoint(x: Float, y: Float, paint: Paint) = draw { drawPoint(x, y, paint.sk()) }
    fun drawPoints(pts: FloatArray, paint: Paint) = draw { drawPoints(pts, paint.sk()) }
    fun drawPoints(pts: FloatArray, offset: Int, count: Int, paint: Paint) = drawPoints(pts.copyOfRange(offset, offset + count), paint)

    fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, paint: Paint) = draw { drawLine(startX, startY, stopX, stopY, paint.sk()) }
    fun drawLines(pts: FloatArray, paint: Paint) = draw { drawLines(pts.copyOf(pts.size / 4 * 4), paint.sk()) }
    fun drawLines(pts: FloatArray, offset: Int, count: Int, paint: Paint) = drawLines(pts.copyOfRange(offset, offset + count), paint)

    fun drawRect(rect: RectF, paint: Paint) = drawRect(rect.left, rect.top, rect.right, rect.bottom, paint)
    fun drawRect(r: Rect, paint: Paint) = drawRect(r.left.toFloat(), r.top.toFloat(), r.right.toFloat(), r.bottom.toFloat(), paint)
    fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) = draw { drawRect(SkRect.makeLTRB(left, top, right, bottom), paint.sk()) }

    fun drawOval(oval: RectF, paint: Paint) = drawOval(oval.left, oval.top, oval.right, oval.bottom, paint)
    fun drawOval(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) = draw { drawOval(SkRect.makeLTRB(left, top, right, bottom), paint.sk()) }

    fun drawCircle(cx: Float, cy: Float, radius: Float, paint: Paint) { if (radius > 0f) draw { drawCircle(cx, cy, radius, paint.sk()) } }

    fun drawArc(oval: RectF, startAngle: Float, sweepAngle: Float, useCenter: Boolean, paint: Paint) =
        drawArc(oval.left, oval.top, oval.right, oval.bottom, startAngle, sweepAngle, useCenter, paint)
    fun drawArc(left: Float, top: Float, right: Float, bottom: Float, startAngle: Float, sweepAngle: Float, useCenter: Boolean, paint: Paint) =
        draw { drawArc(left, top, right, bottom, startAngle, sweepAngle, useCenter, paint.sk()) }

    fun drawRoundRect(rect: RectF, rx: Float, ry: Float, paint: Paint) = drawRoundRect(rect.left, rect.top, rect.right, rect.bottom, rx, ry, paint)
    fun drawRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float, paint: Paint) =
        draw { drawRRect(RRect.makeLTRB(left, top, right, bottom, rx.coerceAtLeast(0f), ry.coerceAtLeast(0f)), paint.sk()) }
    fun drawDoubleRoundRect(outer: RectF, outerRx: Float, outerRy: Float, inner: RectF, innerRx: Float, innerRy: Float, paint: Paint) =
        draw {
            drawDRRect(RRect.makeLTRB(outer.left, outer.top, outer.right, outer.bottom, outerRx, outerRy),
                RRect.makeLTRB(inner.left, inner.top, inner.right, inner.bottom, innerRx, innerRy), paint.sk())
        }

    fun drawPath(path: Path, paint: Paint) = draw { drawPath(path.sk, paint.sk()) }

    // ---------------------------------------------------------------- bitmaps

    private fun sampling(paint: Paint?): SamplingMode =
        if (paint?.isFilterBitmap != false) FilterMipmap(FilterMode.LINEAR, MipmapMode.NONE) else FilterMipmap(FilterMode.NEAREST, MipmapMode.NONE)

    private fun bitmapPaint(paint: Paint?): SkPaint = paint?.sk() ?: DEFAULT_BITMAP_PAINT

    fun drawBitmap(bitmap: Bitmap, left: Float, top: Float, paint: Paint?) = draw {
        val img = bitmap.image()
        drawImageRect(img, SkRect.makeWH(img.width.toFloat(), img.height.toFloat()),
            SkRect.makeXYWH(left, top, img.width.toFloat(), img.height.toFloat()), sampling(paint), bitmapPaint(paint), true)
    }

    fun drawBitmap(bitmap: Bitmap, src: Rect?, dst: RectF, paint: Paint?) = draw {
        val img = bitmap.image()
        val s = src?.let { SkRect.makeLTRB(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) }
            ?: SkRect.makeWH(img.width.toFloat(), img.height.toFloat())
        drawImageRect(img, s, SkRect.makeLTRB(dst.left, dst.top, dst.right, dst.bottom), sampling(paint), bitmapPaint(paint), false)
    }

    fun drawBitmap(bitmap: Bitmap, src: Rect?, dst: Rect, paint: Paint?) = drawBitmap(bitmap, src, RectF(dst), paint)

    fun drawBitmap(bitmap: Bitmap, matrix: Matrix, paint: Paint?) {
        val c = nativeSkia
        c.save()
        concat(matrix)
        drawBitmap(bitmap, 0f, 0f, paint)
        c.restore()
    }

    /** As Android: [bitmap] stretched over a (meshWidth + 1) × (meshHeight + 1) grid of [verts]. */
    fun drawBitmapMesh(bitmap: Bitmap, meshWidth: Int, meshHeight: Int, verts: FloatArray, vertOffset: Int, colors: IntArray?, colorOffset: Int, paint: Paint?) {
        if (meshWidth <= 0 || meshHeight <= 0) return
        val cols = meshWidth + 1
        val rows = meshHeight + 1
        val n = cols * rows
        val pos = verts.copyOfRange(vertOffset, vertOffset + n * 2)
        val tex = FloatArray(n * 2)
        val bw = bitmap.width.toFloat(); val bh = bitmap.height.toFloat()
        for (y in 0 until rows) for (x in 0 until cols) {
            val i = (y * cols + x) * 2
            tex[i] = bw * x / meshWidth; tex[i + 1] = bh * y / meshHeight
        }
        val idx = ShortArray(meshWidth * meshHeight * 6)
        var k = 0
        for (y in 0 until meshHeight) for (x in 0 until meshWidth) {
            val a = y * cols + x; val b = a + 1; val c = a + cols; val d = c + 1
            idx[k++] = a.toShort(); idx[k++] = b.toShort(); idx[k++] = c.toShort()
            idx[k++] = b.toShort(); idx[k++] = d.toShort(); idx[k++] = c.toShort()
        }
        val cols32 = colors?.copyOfRange(colorOffset, colorOffset + n)
        val sp = (paint?.sk() ?: SkPaint()).makeClone()
        sp.shader = bitmap.image().makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, sampling(paint), null)
        draw { drawVertices(org.jetbrains.skia.VertexMode.TRIANGLES, pos, cols32, tex, idx, org.jetbrains.skia.BlendMode.MODULATE, sp) }
        sp.close()
    }

    enum class VertexMode { TRIANGLES, TRIANGLE_STRIP, TRIANGLE_FAN }

    /** As Android: textured / colored triangles ([verts] and [texs] as x, y pairs; the paint's shader is the texture). */
    fun drawVertices(
        mode: VertexMode, vertexCount: Int, verts: FloatArray, vertOffset: Int, texs: FloatArray?, texOffset: Int,
        colors: IntArray?, colorOffset: Int, indices: ShortArray?, indexOffset: Int, indexCount: Int, paint: Paint,
    ) {
        val n = vertexCount / 2
        if (n <= 0) return
        val pos = verts.copyOfRange(vertOffset, vertOffset + n * 2)
        val tex = texs?.copyOfRange(texOffset, texOffset + n * 2)
        val cols = colors?.copyOfRange(colorOffset, colorOffset + n)
        val idx = indices?.copyOfRange(indexOffset, indexOffset + indexCount)
        val sk = when (mode) { VertexMode.TRIANGLES -> org.jetbrains.skia.VertexMode.TRIANGLES; VertexMode.TRIANGLE_STRIP -> org.jetbrains.skia.VertexMode.TRIANGLE_STRIP; VertexMode.TRIANGLE_FAN -> org.jetbrains.skia.VertexMode.TRIANGLE_FAN }
        val sp = paint.sk()
        draw { drawVertices(sk, pos, cols, tex, idx, org.jetbrains.skia.BlendMode.MODULATE, sp) }
    }

    // ---------------------------------------------------------------- text

    fun drawText(text: String, x: Float, y: Float, paint: Paint) {
        if (text.isEmpty()) return
        var px = x - paint.alignOffset(text)
        val sp = paint.sk()
        val base = paint.font()
        val ls = paint.letterSpacing * paint.textSize
        draw {
            for (run in paint.runs(text)) {
                val f = TextRuns.font(base, run)
                if (ls == 0f) drawString(run.text, px, y, f, sp)
                else {
                    var cx = px
                    var i = 0
                    while (i < run.text.length) {
                        val n = Character.charCount(run.text.codePointAt(i))
                        val s = run.text.substring(i, i + n)
                        drawString(s, cx + ls / 2f, y, f, sp)
                        cx += f.measureTextWidth(s) + ls
                        i += n
                    }
                }
                px += paint.runWidth(run)
            }
        }
    }

    fun drawText(text: String, start: Int, end: Int, x: Float, y: Float, paint: Paint) = drawText(text.substring(start, end), x, y, paint)
    fun drawText(text: CharSequence, start: Int, end: Int, x: Float, y: Float, paint: Paint) = drawText(text.subSequence(start, end).toString(), x, y, paint)
    fun drawText(text: CharArray, index: Int, count: Int, x: Float, y: Float, paint: Paint) = drawText(String(text, index, count), x, y, paint)

    fun drawTextOnPath(text: String, path: Path, hOffset: Float, vOffset: Float, paint: Paint) {
        val pm = PathMeasure(path, false)
        val pos = FloatArray(2); val tan = FloatArray(2)
        var d = hOffset - paint.alignOffset(text)
        val single = Paint(paint).also { it.textAlign = Paint.Align.LEFT }
        var i = 0
        while (i < text.length) {
            val n = Character.charCount(text.codePointAt(i))
            val s = text.substring(i, i + n)
            val cw = single.measureText(s)
            if (pm.getPosTan(d + cw / 2f, pos, tan)) {
                val c = nativeSkia
                c.save()
                c.translate(pos[0], pos[1])
                c.rotate(Math.toDegrees(kotlin.math.atan2(tan[1], tan[0]).toDouble()).toFloat())
                drawText(s, -cw / 2f, vOffset, single)
                c.restore()
            }
            d += cw
            i += n
        }
    }

    // ---------------------------------------------------------------- GPU only

    fun drawRenderNode(renderNode: RenderNode) {
        renderNode.picture?.let { p -> draw { drawPicture(p, null, null) } }
    }

    fun drawPicture(picture: Picture) = draw { drawPicture(picture.sk, null, null) }

    private companion object {
        val DEFAULT_BITMAP_PAINT = SkPaint()
    }
}
