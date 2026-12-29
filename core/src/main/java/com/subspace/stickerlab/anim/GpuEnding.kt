package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModBlend

/**
 * How an effect's result gets onto its layer: cut to its shape ([clip]) and put onto it with [blend] at [opacity].
 * An effect that is one shader over [layer] does that in the same shader ([GpuFast.ends], [GpuEffects.whole]): one by one
 * the result was drawn into a picture, cut by drawing the layer over it, and drawn into another one with the layer.
 */
class GpuEnding(val layer: Layer, val clip: Boolean, val blend: ModBlend, opacity: Float) {
    /** (In steps of a paint's alpha.) */
    val op = Math.round(opacity.coerceIn(0f, 1f) * 255) / 255f

    /** [src] (it reads the layer as `content`) with this at its end; [wide]: its picture is a pack, the layer in its left half ([GpuDistance.pack]). */
    fun source(src: String, wide: Boolean): String {
        val key = Key(src, clip, blend, wide)
        made[key]?.let { return it }
        if (made.size >= MOST) made.clear()
        return with(src, clip, blend, wide).also { made[key] = it }
    }

    private data class Key(val src: String, val clip: Boolean, val blend: ModBlend, val wide: Boolean)

    companion object {
        val BLENDS = setOf(ModBlend.REPLACE, ModBlend.OVER, ModBlend.MULTIPLY, ModBlend.SCREEN)
        private const val MAIN = "half4 main(float2 p)"
        private const val MOST = 512
        /** (The same text is the same object after: comparing it ends at once.) */
        private val made = java.util.concurrent.ConcurrentHashMap<Key, String>()

        fun can(src: String) = src.split(MAIN).size == 2

        fun with(src: String, clip: Boolean, blend: ModBlend, wide: Boolean): String = src.replace(MAIN, "half4 drawn_(float2 p)") + buildString {
            append("\nuniform float endOp_;\n").append(MAIN).append(" {\n")
            if (wide) append("    if (p.x >= wh.x) return half4(0.0);\n")
            append("    half4 c = content.eval(p);\n    half4 r = clamp(drawn_(p), 0.0, 1.0);\n")
            if (clip) append("    r *= c.a;\n")
            append(
                when (blend) {
                    ModBlend.REPLACE -> "    return mix(c, r, half(endOp_));\n"
                    ModBlend.MULTIPLY -> "    r *= half(endOp_); return r * (1.0 - c.a) + c * (1.0 - r.a) + r * c;\n"
                    ModBlend.SCREEN -> "    r *= half(endOp_); return r + c - r * c;\n"
                    else -> "    r *= half(endOp_); return r + c * (1.0 - r.a);\n"
                },
            )
            append("}\n")
        }
    }
}
