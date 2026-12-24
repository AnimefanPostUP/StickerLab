package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import android.graphics.Shader

/**
 * Edges for layers that fill the whole frame (a Background, the camera's picture of a scene with
 * one): while [around] runs, the AGSL shaders made on this thread read their `content` clamped to
 * the layer instead of transparent past its edge, and blurs clamp too. A distortion pulling
 * pixels in from outside the layer then repeats the edge instead of leaving blank spots.
 */
object EdgeClamp {
    private val size = ThreadLocal<FloatArray?>()

    fun <T> around(w: Int, h: Int, on: Boolean, block: () -> T): T {
        if (!on) return block()
        val before = size.get()
        size.set(floatArrayOf(w.toFloat(), h.toFloat()))
        try { return block() } finally { size.set(before) }
    }

    val on: Boolean get() = size.get() != null

    /** Blur tiling now: clamped while [on], else transparent past the edge. */
    val blurTile: Shader.TileMode get() = if (on) Shader.TileMode.CLAMP else Shader.TileMode.DECAL

    private const val DECL = "uniform shader content;"

    /** [src] as it is even while [on]: for shaders of nodes wider than the layer ([GpuDistance]'s packs), which clamp what they read themselves. */
    fun wide(src: String) = src.replace(DECL, "uniform shader content ;")

    /** What [source] made of each source while [on]: the long texts are rewritten once, and are the same object after (their hash is known, comparing them ends at once). */
    private val rewritten = java.util.concurrent.ConcurrentHashMap<String, String>()
    private const val MOST = 512

    /** [src] reading its content clamped to the layer while [on] (same source otherwise). */
    fun source(src: String): String {
        if (!on || !src.contains(DECL)) return src
        rewritten[src]?.let { return it }
        if (rewritten.size >= MOST) rewritten.clear()
        return clamped(src).also { rewritten[src] = it }
    }

    private fun clamped(src: String): String {
        return src.replace("content.eval(", "edgeEval_(").replace(
            DECL,
            "$DECL\nuniform float2 edgeMax_;\nhalf4 edgeEval_(float2 p) { return content.eval(clamp(p, float2(0.5), edgeMax_)); }\n",
        )
    }

    /** A shader of [src] (see [source]), its edge set. */
    fun shader(src: String): RuntimeShader {
        val s = source(src)
        return ShaderPool.get(s).also { if (s !== src) setEdge(it) }
    }

    fun setEdge(sh: RuntimeShader) {
        val sz = size.get() ?: return
        sh.setFloatUniform("edgeMax_", sz[0] - 0.5f, sz[1] - 0.5f)
    }
}
