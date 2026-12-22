package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.RenderNode
import android.hardware.HardwareBuffer

/*
 * Desktop versions of GpuFx.kt / GpuEffects.kt: the desktop build draws every frame on the CPU
 * (Skia raster, the same code path Android uses without a GPU), so the GPU is never available and
 * the GPU effect pipeline is the CPU one.
 */

object GpuFx {
    /** The setting (kept, though the desktop always draws on the CPU). */
    @Volatile var enabled = false

    val available: Boolean get() = false

    val drawn: ThreadLocal<IntArray> = ThreadLocal.withInitial { IntArray(1) }
    fun render(w: Int, h: Int, effect: RenderEffect? = null, draw: (Canvas) -> Unit): Bitmap? = null

    fun keep(node: RenderNode, w: Int, h: Int): Pair<HardwareBuffer, Bitmap>? = null

    fun fail(t: Throwable) {}
}

/** Never used on the desktop ([GpuFx.available] is false); the CPU effects stand in. */
typealias GpuEffects = ModRenderer

@Suppress("FunctionName", "UNUSED_PARAMETER")
fun GpuEffects(w: Int, h: Int, nodes: NodePool): ModRenderer = ModRenderer(w, h)

// Members of the Android GpuEffects the shared code calls after a `this is GpuEffects` check. The
// desktop never takes those branches' results (the GPU ports return null: no RuntimeShader is
// ever built), so these are never reached; they only keep the shared code compiling.
@Suppress("UNUSED_PARAMETER") internal fun ModRenderer.drawShader(src: Layer, shader: RuntimeShader, c: Canvas) = src.draw(c, 0f, 0f, null)
@Suppress("UNUSED_PARAMETER") internal fun ModRenderer.drawLinked(src: Layer, shader: RuntimeShader, c: Canvas) = src.draw(c, 0f, 0f, null)
@Suppress("UNUSED_PARAMETER") internal fun ModRenderer.startChain(src: Layer, shader: Shader, c: Canvas): Boolean = false
@Suppress("UNUSED_PARAMETER") internal fun ModRenderer.nodeSurface(w: Int, h: Int): Surface = throw UnsupportedOperationException("no GPU on the desktop")
