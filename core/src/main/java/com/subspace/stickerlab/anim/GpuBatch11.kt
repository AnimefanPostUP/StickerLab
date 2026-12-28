package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.EffectType

/** The GPU ports of `ext/Batch11AFx.kt` and `ext/Batch11BFx.kt` (the CPU kernels are the reference). */
object GpuBatch11 {
    val RECOLORS: Map<EffectType, Port> = emptyMap()
    val MASKS: Map<EffectType, Port> = emptyMap()
    val WARPS: Map<EffectType, Port> = emptyMap()
    val PASS: Map<EffectType, Port> = emptyMap()
    val DIST: Map<EffectType, DistPort> = emptyMap()
}
