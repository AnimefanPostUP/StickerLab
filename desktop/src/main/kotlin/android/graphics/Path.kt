package android.graphics

import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.PathAddMode
import org.jetbrains.skia.PathBuilder
import org.jetbrains.skia.PathDirection
import org.jetbrains.skia.PathFillMode
import org.jetbrains.skia.PathOp
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect as SkRect
import org.jetbrains.skia.Path as SkPath
import org.jetbrains.skia.PathMeasure as SkPathMeasure

/**
 * android.graphics.Path on Skia: edits go to a [PathBuilder]; drawing, measuring and combining use
 * a snapshot of it ([sk]), taken again after each edit.
 */
open class Path() {
    enum class Direction(internal val sk: PathDirection) { CW(PathDirection.CLOCKWISE), CCW(PathDirection.COUNTER_CLOCKWISE) }

    enum class FillType(internal val sk: PathFillMode) {
        WINDING(PathFillMode.WINDING), EVEN_ODD(PathFillMode.EVEN_ODD),
        INVERSE_WINDING(PathFillMode.INVERSE_WINDING), INVERSE_EVEN_ODD(PathFillMode.INVERSE_EVEN_ODD)
    }

    enum class Op(internal val sk: PathOp) {
        DIFFERENCE(PathOp.DIFFERENCE), INTERSECT(PathOp.INTERSECT), UNION(PathOp.UNION), XOR(PathOp.XOR),
        REVERSE_DIFFERENCE(PathOp.REVERSE_DIFFERENCE)
    }

    internal var builder = PathBuilder()
        private set
    private var snap: SkPath? = null
    private var fill = FillType.WINDING

    constructor(src: Path?) : this() { if (src != null) set(src) }

    /** The path as it is now (for Skia). */
    internal val sk: SkPath
        get() = snap ?: builder.snapshot().also { it.fillMode = fill.sk; snap = it }

    internal fun changed() { snap = null }

    private inline fun edit(f: PathBuilder.() -> Unit) { builder.f(); snap = null }

    private fun adopt(p: SkPath) {
        builder = PathBuilder(p)
        fill = FillType.entries.first { it.sk == p.fillMode }
        snap = null
    }

    // ---------------------------------------------------------------- state

    fun reset() { builder = PathBuilder(); fill = FillType.WINDING; snap = null }
    fun rewind() = reset()
    fun set(src: Path) { if (src !== this) adopt(src.sk) }
    fun incReserve(extraPtCount: Int) {}

    var fillType: FillType
        get() = fill
        set(v) { fill = v; snap = null }

    val isInverseFillType: Boolean get() = fill == FillType.INVERSE_WINDING || fill == FillType.INVERSE_EVEN_ODD
    fun toggleInverseFillType() {
        fillType = when (fill) {
            FillType.WINDING -> FillType.INVERSE_WINDING
            FillType.EVEN_ODD -> FillType.INVERSE_EVEN_ODD
            FillType.INVERSE_WINDING -> FillType.WINDING
            FillType.INVERSE_EVEN_ODD -> FillType.EVEN_ODD
        }
    }

    val isEmpty: Boolean get() = sk.isEmpty
    val isConvex: Boolean get() = sk.isConvex

    fun isRect(rect: RectF?): Boolean {
        val r = sk.isRect ?: return false
        rect?.set(r.left, r.top, r.right, r.bottom)
        return true
    }

    fun computeBounds(bounds: RectF, exact: Boolean = true) {
        val b = sk.bounds
        bounds.set(b.left, b.top, b.right, b.bottom)
    }

    // ---------------------------------------------------------------- contours

    fun moveTo(x: Float, y: Float) = edit { moveTo(x, y) }
    fun rMoveTo(dx: Float, dy: Float) = edit { rMoveTo(dx, dy) }
    fun lineTo(x: Float, y: Float) = edit { lineTo(x, y) }
    fun rLineTo(dx: Float, dy: Float) = edit { rLineTo(dx, dy) }
    fun quadTo(x1: Float, y1: Float, x2: Float, y2: Float) = edit { quadTo(x1, y1, x2, y2) }
    fun rQuadTo(dx1: Float, dy1: Float, dx2: Float, dy2: Float) = edit { rQuadTo(dx1, dy1, dx2, dy2) }
    fun conicTo(x1: Float, y1: Float, x2: Float, y2: Float, weight: Float) = edit { conicTo(x1, y1, x2, y2, weight) }
    fun rConicTo(dx1: Float, dy1: Float, dx2: Float, dy2: Float, weight: Float) = edit { rConicTo(dx1, dy1, dx2, dy2, weight) }
    fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) = edit { cubicTo(x1, y1, x2, y2, x3, y3) }
    fun rCubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) = edit { rCubicTo(x1, y1, x2, y2, x3, y3) }

    fun arcTo(oval: RectF, startAngle: Float, sweepAngle: Float, forceMoveTo: Boolean) =
        arcTo(oval.left, oval.top, oval.right, oval.bottom, startAngle, sweepAngle, forceMoveTo)
    fun arcTo(oval: RectF, startAngle: Float, sweepAngle: Float) = arcTo(oval, startAngle, sweepAngle, false)
    fun arcTo(left: Float, top: Float, right: Float, bottom: Float, startAngle: Float, sweepAngle: Float, forceMoveTo: Boolean) =
        edit { arcTo(SkRect.makeLTRB(left, top, right, bottom), startAngle, sweepAngle, forceMoveTo) }

    fun close() = edit { closePath() }
    fun setLastPoint(dx: Float, dy: Float) = edit { setLastPt(dx, dy) }

    // ---------------------------------------------------------------- shapes

    fun addRect(rect: RectF, dir: Direction) = addRect(rect.left, rect.top, rect.right, rect.bottom, dir)
    fun addRect(left: Float, top: Float, right: Float, bottom: Float, dir: Direction) =
        edit { addRect(SkRect.makeLTRB(left, top, right, bottom), dir.sk, 0) }

    fun addOval(oval: RectF, dir: Direction) = addOval(oval.left, oval.top, oval.right, oval.bottom, dir)
    fun addOval(left: Float, top: Float, right: Float, bottom: Float, dir: Direction) =
        edit { addOval(SkRect.makeLTRB(left, top, right, bottom), dir.sk, 1) }

    fun addCircle(x: Float, y: Float, radius: Float, dir: Direction) = edit { addCircle(x, y, radius, dir.sk) }

    fun addArc(oval: RectF, startAngle: Float, sweepAngle: Float) = addArc(oval.left, oval.top, oval.right, oval.bottom, startAngle, sweepAngle)
    fun addArc(left: Float, top: Float, right: Float, bottom: Float, startAngle: Float, sweepAngle: Float) =
        edit { addArc(SkRect.makeLTRB(left, top, right, bottom), startAngle, sweepAngle) }

    fun addRoundRect(rect: RectF, rx: Float, ry: Float, dir: Direction) = addRoundRect(rect.left, rect.top, rect.right, rect.bottom, rx, ry, dir)
    fun addRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float, dir: Direction) =
        edit { addRRect(RRect.makeLTRB(left, top, right, bottom, rx, ry), dir.sk, if (dir == Direction.CW) 6 else 7) }
    fun addRoundRect(rect: RectF, radii: FloatArray, dir: Direction) = addRoundRect(rect.left, rect.top, rect.right, rect.bottom, radii, dir)
    fun addRoundRect(left: Float, top: Float, right: Float, bottom: Float, radii: FloatArray, dir: Direction) =
        edit { addRRect(RRect.makeComplexLTRB(left, top, right, bottom, radii.copyOf(8)), dir.sk, if (dir == Direction.CW) 6 else 7) }

    fun addPath(src: Path) = edit { addPath(src.sk, PathAddMode.APPEND) }
    fun addPath(src: Path, dx: Float, dy: Float) = edit { addPath(src.sk, dx, dy, PathAddMode.APPEND) }
    fun addPath(src: Path, matrix: Matrix) = edit { addPath(src.sk, matrix.sk33(), PathAddMode.APPEND) }

    // ---------------------------------------------------------------- transforms

    fun offset(dx: Float, dy: Float) = edit { offset(dx, dy) }
    fun offset(dx: Float, dy: Float, dst: Path?) {
        if (dst == null || dst === this) offset(dx, dy) else { dst.set(this); dst.offset(dx, dy) }
    }

    fun transform(matrix: Matrix) = edit { transform(matrix.sk33()) }
    fun transform(matrix: Matrix, dst: Path?) {
        if (dst == null || dst === this) transform(matrix) else { dst.set(this); dst.transform(matrix) }
    }

    // ---------------------------------------------------------------- boolean ops

    fun op(path: Path, op: Op): Boolean = op(this, path, op)

    fun op(path1: Path, path2: Path, op: Op): Boolean {
        val r = SkPath.makeCombining(path1.sk, path2.sk, op.sk) ?: return false
        adopt(r)
        return true
    }

    /** Points along the path, as Android's approximate(): (fraction, x, y) triples. */
    fun approximate(acceptableError: Float): FloatArray {
        val pm = SkPathMeasure(sk, false, 1f)
        val pts = ArrayList<Float>()
        var total = 0f
        val lengths = ArrayList<Float>()
        do { lengths += pm.length; total += pm.length } while (pm.nextContour())
        val pm2 = SkPathMeasure(sk, false, 1f)
        var done = 0f
        var k = 0
        do {
            val len = lengths.getOrElse(k++) { 0f }
            val n = (len / acceptableError.coerceAtLeast(0.01f)).toInt().coerceIn(1, 4096)
            for (i in 0..n) {
                val d = len * i / n
                val p = pm2.getPosition(d) ?: continue
                pts += if (total > 0f) (done + d) / total else 0f; pts += p.x; pts += p.y
            }
            done += len
        } while (pm2.nextContour())
        return pts.toFloatArray()
    }
}

/** android.graphics.PathMeasure on Skia. */
class PathMeasure() {
    private var pm = SkPathMeasure()
    private var closed = false

    constructor(path: Path?, forceClosed: Boolean) : this() { setPath(path, forceClosed) }

    fun setPath(path: Path?, forceClosed: Boolean) {
        closed = forceClosed
        pm = if (path == null) SkPathMeasure() else SkPathMeasure(path.sk, forceClosed, 1f)
    }

    val length: Float get() = pm.length

    fun getPosTan(distance: Float, pos: FloatArray?, tan: FloatArray?): Boolean {
        val d = distance.coerceIn(0f, pm.length)
        val p = pm.getPosition(d) ?: return false
        val t = pm.getTangent(d) ?: return false
        pos?.let { it[0] = p.x; it[1] = p.y }
        tan?.let { it[0] = t.x; it[1] = t.y }
        return true
    }

    fun getMatrix(distance: Float, matrix: Matrix, flags: Int): Boolean {
        val pos = FloatArray(2); val tan = FloatArray(2)
        if (!getPosTan(distance, pos, tan)) return false
        matrix.reset()
        if (flags and TANGENT_MATRIX_FLAG != 0) matrix.setSinCos(tan[1], tan[0])
        if (flags and POSITION_MATRIX_FLAG != 0) matrix.postTranslate(pos[0], pos[1])
        return true
    }

    fun getSegment(startD: Float, stopD: Float, dst: Path, startWithMoveTo: Boolean): Boolean {
        val len = pm.length
        val a = startD.coerceAtLeast(0f)
        val b = stopD.coerceAtMost(len)
        if (a > b) return false
        val ok = pm.getSegment(a, b, dst.builder, startWithMoveTo)
        dst.changed()
        return ok
    }

    val isClosed: Boolean get() = pm.isClosed
    fun nextContour(): Boolean = pm.nextContour()

    companion object {
        const val POSITION_MATRIX_FLAG = 0x01
        const val TANGENT_MATRIX_FLAG = 0x02
    }
}
