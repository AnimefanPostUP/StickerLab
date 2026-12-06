package android.graphics

import org.jetbrains.skia.PictureRecorder
import org.jetbrains.skia.Rect as SkRect
import org.jetbrains.skia.Picture as SkPicture

/*
 * Android's GPU drawing (render nodes, render effects, runtime shaders) as far as the shared code
 * mentions it. The desktop build draws on the CPU (GpuFx.available is false), so only recording
 * works; effects are kept but not applied.
 */

class Picture internal constructor(internal val sk: SkPicture)

/** android.graphics.RenderNode: records drawing commands as a Skia picture. */
class RenderNode(val name: String?) {
    private var recorder: PictureRecorder? = null
    internal var picture: SkPicture? = null
        private set
    var width = 0
        private set
    var height = 0
        private set
    var alpha = 1f
        private set

    fun setPosition(left: Int, top: Int, right: Int, bottom: Int): Boolean { width = right - left; height = bottom - top; return true }
    fun setPosition(rect: Rect): Boolean = setPosition(rect.left, rect.top, rect.right, rect.bottom)
    fun setAlpha(alpha: Float): Boolean { this.alpha = alpha; return true }
    fun setClipToBounds(clipToBounds: Boolean) = true
    fun setUseCompositingLayer(forceToLayer: Boolean, paint: Paint?) = true
    fun setRenderEffect(renderEffect: RenderEffect?) = true
    fun setHasOverlappingRendering(hasOverlappingRendering: Boolean) = true
    fun setTranslationX(v: Float) = true
    fun setTranslationY(v: Float) = true
    fun hasDisplayList() = picture != null

    fun beginRecording(width: Int, height: Int): RecordingCanvas {
        val r = PictureRecorder()
        recorder = r
        val c = r.beginRecording(SkRect.makeWH(width.toFloat(), height.toFloat()), null)
        return RecordingCanvas(c, width, height)
    }

    fun beginRecording(): RecordingCanvas = beginRecording(width, height)

    fun endRecording() {
        picture = recorder?.finishRecordingAsPicture()
        recorder = null
    }

    fun discardDisplayList() { picture = null }
}

class RecordingCanvas internal constructor(c: org.jetbrains.skia.Canvas, w: Int, h: Int) : Canvas(c, w, h)

/** android.graphics.RenderEffect (not applied on the desktop). */
class RenderEffect private constructor() {
    companion object {
        @JvmStatic fun createBlurEffect(radiusX: Float, radiusY: Float, edgeTreatment: Shader.TileMode) = RenderEffect()
        @JvmStatic fun createBlurEffect(radiusX: Float, radiusY: Float, inputEffect: RenderEffect, edgeTreatment: Shader.TileMode) = RenderEffect()
        @JvmStatic fun createColorFilterEffect(colorFilter: ColorFilter) = RenderEffect()
        @JvmStatic fun createColorFilterEffect(colorFilter: ColorFilter, renderEffect: RenderEffect) = RenderEffect()
        @JvmStatic fun createOffsetEffect(offsetX: Float, offsetY: Float) = RenderEffect()
        @JvmStatic fun createRuntimeShaderEffect(shader: RuntimeShader, uniformShaderName: String) = RenderEffect()
        @JvmStatic fun createChainEffect(outer: RenderEffect, inner: RenderEffect) = RenderEffect()
        @JvmStatic fun createShaderEffect(shader: Shader) = RenderEffect()
        @JvmStatic fun createBlendModeEffect(dst: RenderEffect, src: RenderEffect, blendMode: BlendMode) = RenderEffect()
    }
}

/** android.graphics.RuntimeShader (AGSL; GPU only, never drawn on the desktop). */
class RuntimeShader(val sksl: String) : Shader() {
    fun setFloatUniform(uniformName: String, value: Float) {}
    fun setFloatUniform(uniformName: String, value1: Float, value2: Float) {}
    fun setFloatUniform(uniformName: String, value1: Float, value2: Float, value3: Float) {}
    fun setFloatUniform(uniformName: String, value1: Float, value2: Float, value3: Float, value4: Float) {}
    fun setFloatUniform(uniformName: String, values: FloatArray) {}
    fun setIntUniform(uniformName: String, value: Int) {}
    fun setIntUniform(uniformName: String, value1: Int, value2: Int) {}
    fun setIntUniform(uniformName: String, values: IntArray) {}
    fun setColorUniform(uniformName: String, color: Int) {}
    fun setInputShader(shaderName: String, shader: Shader) {}
    fun setInputBuffer(shaderName: String, shader: BitmapShader) {}
    override fun build(localMatrix: org.jetbrains.skia.Matrix33?): org.jetbrains.skia.Shader =
        throw UnsupportedOperationException("Runtime shaders are GPU only")
}

/** android.graphics.PixelFormat */
object PixelFormat {
    const val UNKNOWN = 0; const val TRANSLUCENT = -3; const val TRANSPARENT = -2; const val OPAQUE = -1; const val RGBA_8888 = 1
}

/** android.graphics.ColorSpace (sRGB only). */
class ColorSpace private constructor(val name: String) {
    enum class Named { SRGB, LINEAR_SRGB, EXTENDED_SRGB, DISPLAY_P3 }
    companion object {
        private val srgb = ColorSpace("sRGB")
        @JvmStatic fun get(name: Named): ColorSpace = srgb
    }
}
