package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.common
import com.subspace.stickerlab.data.EffectType

/**
 * The generated recolors ([GenK.Recolor]) and masks ([GenK.Mask]) as shaders. The ports live in
 * [GpuRecolorsColor] (GenFxColor.kt) and [GpuRecolorsMore] (the other GenFx files).
 *
 * A recolor body is the body of `float4 recolor(float4 c, float x, float y)`: [c] is the
 * pixel's straight color (rgb 0..1, a 0..1), x and y the pixel's whole-number position (as the
 * CPU's [PixFn] gets them); it returns the new straight color (the CPU's rgb() clamps: clamp too).
 * A mask body is the body of `float mask(float x, float y)` at the pixel's center (as [MaskFn]):
 * how much of the pixel stays, 0..1.
 */
object GpuRecolors {
    private const val RECOLOR_MAIN = """
half4 main(float2 p) {
    float4 s = float4(content.eval(p));
    if (s.a < 0.5 / 255.0) return half4(0);
    float4 o = recolor(float4(s.rgb / s.a, s.a), floor(p.x) - frameOrg.x, floor(p.y) - frameOrg.y);
    o = clamp(o, 0.0, 1.0);
    return half4(o.rgb * o.a, o.a);
}"""

    private const val MASK_MAIN = """
half4 main(float2 p) {
    float4 s = float4(content.eval(p));
    if (s.a < 0.5 / 255.0) return half4(0);
    return half4(s * clamp(mask(p.x - frameOrg.x, p.y - frameOrg.y), 0.0, 1.0));
}"""

    private val RECOLORS: Map<EffectType, Port> by lazy { GpuRecolorsColor.RECOLORS + GpuRecolorsMore.RECOLORS + GpuRecolorsGen.RECOLORS + GpuRecolorsCam.RECOLORS + GpuRecolorsExt1.RECOLORS + GpuRecolorsExt2.RECOLORS + GpuRecolorsExt3.RECOLORS + GpuRecolorsExt4.RECOLORS + GpuExtMisc.RECOLOR + GpuRecolorsExt5.RECOLORS + GpuRecolorsExt6.RECOLORS + GpuRecolorsExt7.RECOLORS + GpuBatch1.RECOLORS + GpuBatch2.RECOLORS + GpuBatch3.RECOLORS + GpuBatch4.RECOLORS + GpuBatch5.RECOLORS + GpuBatch6.RECOLORS + GpuBatch7.RECOLORS + GpuBatch8.RECOLORS + GpuBatch9.RECOLORS + GpuBatch10.RECOLORS + GpuBatch11.RECOLORS + GpuBatch12.RECOLORS + GpuBatch13.RECOLORS + BLACK_WHITE_PORT }
    private val MASKS: Map<EffectType, Port> by lazy { GpuRecolorsColor.MASKS + GpuRecolorsMore.MASKS + GpuMasksExt1.MASKS + GpuMasksExt2.MASKS + GpuRecolorsExt6.MASKS + GpuWarpsExt4.MASKS + GpuBatch1.MASKS + GpuBatch2.MASKS + GpuBatch3.MASKS + GpuBatch4.MASKS + GpuBatch5.MASKS + GpuBatch6.MASKS + GpuBatch7.MASKS + GpuBatch8.MASKS + GpuBatch9.MASKS + GpuBatch10.MASKS + GpuBatch11.MASKS + GpuBatch12.MASKS + GpuBatch13.MASKS }

    private fun recolorSrc(p: Port) = GpuGen.UNIFORMS + GpuGen.LIB + p.decl + "\n" +
        "float4 recolor(float4 c, float x, float y) {\n" + p.body + "\n}\n" + RECOLOR_MAIN
    private fun maskSrc(p: Port) = GpuGen.UNIFORMS + GpuGen.LIB + p.decl + "\n" +
        "float mask(float x, float y) {\n" + p.body + "\n}\n" + MASK_MAIN

    private val cache = HashMap<EffectType, String>()

    fun sources(): Map<String, String> =
        RECOLORS.entries.associate { (k, v) -> "recolor $k" to recolorSrc(v) } + MASKS.entries.associate { (k, v) -> "mask $k" to maskSrc(v) }

    /** [type]'s recolor or mask with [g]'s settings, to go into one shader with others ([GpuFuse]); null = not ported. */
    fun part(type: EffectType, g: Gx): GpuFuse.Part? {
        val port = RECOLORS[type]?.takeIf { GenFx.kernel(type) is GenK.Recolor } ?: MASKS[type] ?: return null
        val src = synchronized(cache) { cache.getOrPut(type) { if (GenFx.kernel(type) is GenK.Recolor) recolorSrc(port) else maskSrc(port) } }
        return GpuFuse.Part(src) { common(g, port) }
    }

    /** [type]'s recolor as a shader with [g]'s settings; null = not ported (or does not compile). */
    fun recolor(type: EffectType, g: Gx): RuntimeShader? {
        val port = RECOLORS[type] ?: return null
        val src = synchronized(cache) { cache.getOrPut(type) { recolorSrc(port) } }
        return GpuPorts.make("recolor ${type.name.lowercase()}", src) { common(g, port) }
    }

    /** [type]'s mask as a shader with [g]'s settings; null = not ported (or does not compile). */
    fun mask(type: EffectType, g: Gx): RuntimeShader? {
        val port = MASKS[type] ?: return null
        val src = synchronized(cache) { cache.getOrPut(type) { maskSrc(port) } }
        return GpuPorts.make("mask ${type.name.lowercase()}", src) { common(g, port) }
    }
}
