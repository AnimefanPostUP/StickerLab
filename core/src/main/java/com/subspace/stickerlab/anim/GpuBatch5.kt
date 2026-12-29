package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType

/** The GPU ports of `ext/Batch5AFx.kt` and `ext/Batch5BFx.kt` (the CPU kernels are the reference). */
object GpuBatch5 {
    val RECOLORS: Map<EffectType, Port> get() = GpuBatch5_Color.RECOLORS
    val MASKS: Map<EffectType, Port> = emptyMap()
    val WARPS: Map<EffectType, Port> = emptyMap()
    val PASS: Map<EffectType, Port> get() = GpuBatch5_Stylize.PASS + GpuBatch5_Stylize2.PASS
    val DIST: Map<EffectType, DistPort> get() = GpuBatch5_Stylize.DIST + GpuBatch5_Color.DIST
}
