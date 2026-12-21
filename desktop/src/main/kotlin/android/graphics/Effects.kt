package android.graphics

import org.jetbrains.skia.Color4f
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Gradient
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.ColorSpace as SkColorSpace
import org.jetbrains.skia.BlendMode as SkBlendMode
import org.jetbrains.skia.ColorFilter as SkColorFilter
import org.jetbrains.skia.MaskFilter as SkMaskFilter
import org.jetbrains.skia.PathEffect as SkPathEffect
import org.jetbrains.skia.Shader as SkShader

/** The matrix for Skia. */
internal fun Matrix.sk33(): Matrix33 = values().let { m -> Matrix33(m[0], m[1], m[2], m[3], m[4], m[5], m[6], m[7], m[8]) }

// ---------------------------------------------------------------- blending

/** android.graphics.BlendMode (same names as Skia's). */
enum class BlendMode {
    CLEAR, SRC, DST, SRC_OVER, DST_OVER, SRC_IN, DST_IN, SRC_OUT, DST_OUT, SRC_ATOP, DST_ATOP, XOR, PLUS,
    MODULATE, SCREEN, OVERLAY, DARKEN, LIGHTEN, COLOR_DODGE, COLOR_BURN, HARD_LIGHT, SOFT_LIGHT, DIFFERENCE,
    EXCLUSION, MULTIPLY, HUE, SATURATION, COLOR, LUMINOSITY;

    internal val sk: SkBlendMode = SkBlendMode.valueOf(name)
}

class PorterDuff {
    enum class Mode(internal val blend: BlendMode) {
        CLEAR(BlendMode.CLEAR), SRC(BlendMode.SRC), DST(BlendMode.DST), SRC_OVER(BlendMode.SRC_OVER),
        DST_OVER(BlendMode.DST_OVER), SRC_IN(BlendMode.SRC_IN), DST_IN(BlendMode.DST_IN), SRC_OUT(BlendMode.SRC_OUT),
        DST_OUT(BlendMode.DST_OUT), SRC_ATOP(BlendMode.SRC_ATOP), DST_ATOP(BlendMode.DST_ATOP), XOR(BlendMode.XOR),
        DARKEN(BlendMode.DARKEN), LIGHTEN(BlendMode.LIGHTEN),
        // Android's MULTIPLY is Skia's modulate, ADD is plus
        MULTIPLY(BlendMode.MODULATE), SCREEN(BlendMode.SCREEN), ADD(BlendMode.PLUS), OVERLAY(BlendMode.OVERLAY),
    }
}

open class Xfermode internal constructor(internal val blend: BlendMode)
class PorterDuffXfermode(mode: PorterDuff.Mode) : Xfermode(mode.blend)

// ---------------------------------------------------------------- shaders

/**
 * android.graphics.Shader: built into a Skia shader when first drawn and again after
 * [setLocalMatrix].
 */
abstract class Shader {
    enum class TileMode(internal val sk: FilterTileMode) {
        CLAMP(FilterTileMode.CLAMP), REPEAT(FilterTileMode.REPEAT), MIRROR(FilterTileMode.MIRROR), DECAL(FilterTileMode.DECAL)
    }

    private val local = Matrix()
    private var built: SkShader? = null

    fun setLocalMatrix(localM: Matrix?) {
        if (localM == null) local.reset() else local.set(localM)
        built = null
    }

    fun getLocalMatrix(localM: Matrix): Boolean {
        localM.set(local)
        return !local.isIdentity
    }

    internal open val sk: SkShader
        get() = built ?: build(if (local.isIdentity) null else local.sk33()).also { built = it }

    protected fun invalidate() { built = null }

    protected abstract fun build(localMatrix: Matrix33?): SkShader

    internal companion object {
        fun gradient(colors: IntArray, positions: FloatArray?, tile: TileMode): Gradient =
            Gradient(Gradient.Colors(Array(colors.size) { Color4f(colors[it]) }, positions, tile.sk, SkColorSpace.sRGB), Gradient.Interpolation())
    }
}

class LinearGradient(
    private val x0: Float, private val y0: Float, private val x1: Float, private val y1: Float,
    private val colors: IntArray, private val positions: FloatArray?, private val tile: TileMode,
) : Shader() {
    constructor(x0: Float, y0: Float, x1: Float, y1: Float, color0: Int, color1: Int, tile: TileMode) :
        this(x0, y0, x1, y1, intArrayOf(color0, color1), null, tile)

    override fun build(localMatrix: Matrix33?) = SkShader.makeLinearGradient(x0, y0, x1, y1, gradient(colors, positions, tile), localMatrix)
}

class RadialGradient(
    private val cx: Float, private val cy: Float, private val radius: Float,
    private val colors: IntArray, private val stops: FloatArray?, private val tile: TileMode,
) : Shader() {
    constructor(cx: Float, cy: Float, radius: Float, centerColor: Int, edgeColor: Int, tile: TileMode) :
        this(cx, cy, radius, intArrayOf(centerColor, edgeColor), null, tile)

    init { require(radius > 0f) { "radius must be > 0" } }

    override fun build(localMatrix: Matrix33?) = SkShader.makeRadialGradient(cx, cy, radius, gradient(colors, stops, tile), localMatrix)
}

class SweepGradient(private val cx: Float, private val cy: Float, private val colors: IntArray, private val positions: FloatArray?) : Shader() {
    constructor(cx: Float, cy: Float, color0: Int, color1: Int) : this(cx, cy, intArrayOf(color0, color1), null)

    override fun build(localMatrix: Matrix33?) = SkShader.makeSweepGradient(cx, cy, gradient(colors, positions, TileMode.CLAMP), localMatrix)
}

/** Samples [bitmap] as it is when first drawn (and after [setLocalMatrix] / [setFilterMode]). */
class BitmapShader(private val bitmap: Bitmap, private val tileX: TileMode, private val tileY: TileMode) : Shader() {
    private var filter = true
    private var version = -1L

    companion object { const val FILTER_MODE_DEFAULT = 0; const val FILTER_MODE_NEAREST = 1; const val FILTER_MODE_LINEAR = 2 }

    /** android: FILTER_MODE_DEFAULT 0, NEAREST 1, LINEAR 2. */
    var filterMode: Int = 0
        set(v) { field = v; invalidate() }

    internal fun filtered(on: Boolean) { if (on != filter && filterMode == 0) { filter = on; invalidate() } }

    override val sk: SkShader
        get() {
            if (version != bitmap.version) { version = bitmap.version; invalidate() }
            return super.sk
        }

    override fun build(localMatrix: Matrix33?): SkShader {
        val linear = when (filterMode) { 1 -> false; 2 -> true; else -> filter }
        val sampling: SamplingMode = if (linear) FilterMipmap(FilterMode.LINEAR, MipmapMode.NONE) else FilterMipmap(FilterMode.NEAREST, MipmapMode.NONE)
        return bitmap.image().makeShader(tileX.sk, tileY.sk, sampling, localMatrix)
    }
}

class ComposeShader(private val shaderA: Shader, private val shaderB: Shader, private val mode: BlendMode) : Shader() {
    constructor(shaderA: Shader, shaderB: Shader, mode: PorterDuff.Mode) : this(shaderA, shaderB, mode.blend)

    override fun build(localMatrix: Matrix33?): SkShader {
        val s = SkShader.makeBlend(mode.sk, shaderA.sk, shaderB.sk)
        return if (localMatrix == null) s else s.makeWithLocalMatrix(localMatrix)
    }
}

// ---------------------------------------------------------------- color filters

abstract class ColorFilter {
    internal abstract val sk: SkColorFilter
}

class ColorMatrixColorFilter(matrix: FloatArray) : ColorFilter() {
    constructor(matrix: ColorMatrix) : this(matrix.array)

    // Android takes the translation in 0…255, Skia in 0…1
    override val sk: SkColorFilter = SkColorFilter.makeMatrix(
        FloatArray(20) { i -> if (i % 5 == 4) matrix[i] / 255f else matrix[i] }.let { m ->
            org.jetbrains.skia.ColorMatrix(m[0], m[1], m[2], m[3], m[4], m[5], m[6], m[7], m[8], m[9], m[10], m[11], m[12], m[13], m[14], m[15], m[16], m[17], m[18], m[19])
        }
    )
}

class PorterDuffColorFilter(color: Int, mode: PorterDuff.Mode) : ColorFilter() {
    override val sk: SkColorFilter = SkColorFilter.makeBlend(color, mode.blend.sk)
}

class BlendModeColorFilter(color: Int, mode: BlendMode) : ColorFilter() {
    override val sk: SkColorFilter = SkColorFilter.makeBlend(color, mode.sk)
}

class LightingColorFilter(mul: Int, add: Int) : ColorFilter() {
    override val sk: SkColorFilter = SkColorFilter.makeLighting(mul, add)
}

// ---------------------------------------------------------------- mask filters

abstract class MaskFilter {
    internal abstract val sk: SkMaskFilter
}

class BlurMaskFilter(radius: Float, style: Blur) : MaskFilter() {
    enum class Blur(internal val sk: FilterBlurMode) {
        NORMAL(FilterBlurMode.NORMAL), SOLID(FilterBlurMode.SOLID), OUTER(FilterBlurMode.OUTER), INNER(FilterBlurMode.INNER)
    }

    // same radius → sigma conversion as Android (SkBlurMask::ConvertRadiusToSigma)
    override val sk: SkMaskFilter = SkMaskFilter.makeBlur(style.sk, if (radius > 0f) 0.57735f * radius + 0.5f else 0f, true)
}

// ---------------------------------------------------------------- path effects

abstract class PathEffect {
    internal abstract val sk: SkPathEffect
}

class DashPathEffect(intervals: FloatArray, phase: Float) : PathEffect() {
    override val sk: SkPathEffect = SkPathEffect.makeDash(intervals, phase)
}

class CornerPathEffect(radius: Float) : PathEffect() {
    override val sk: SkPathEffect = SkPathEffect.makeCorner(radius)
}

class DiscretePathEffect(segmentLength: Float, deviation: Float) : PathEffect() {
    override val sk: SkPathEffect = SkPathEffect.makeDiscrete(segmentLength, deviation, 0)
}

class ComposePathEffect(outer: PathEffect, inner: PathEffect) : PathEffect() {
    override val sk: SkPathEffect = outer.sk.makeCompose(inner.sk)
}

class SumPathEffect(first: PathEffect, second: PathEffect) : PathEffect() {
    override val sk: SkPathEffect = first.sk.makeSum(second.sk)
}

class PathDashPathEffect(shape: Path, advance: Float, phase: Float, style: Style) : PathEffect() {
    enum class Style(internal val sk: SkPathEffect.Style) {
        TRANSLATE(SkPathEffect.Style.TRANSLATE), ROTATE(SkPathEffect.Style.ROTATE), MORPH(SkPathEffect.Style.MORPH)
    }

    override val sk: SkPathEffect = SkPathEffect.makePath1D(shape.sk, advance, phase, style.sk)
}
