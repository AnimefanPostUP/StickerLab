package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.ModType

/** The GPU ports of `ext/Batch11AFx.kt` and `ext/Batch11BFx.kt` (the CPU kernels are the reference). */
object GpuBatch11 {
    val RECOLORS: Map<ModType, Port> = emptyMap()
    val MASKS: Map<ModType, Port> = emptyMap()
    val WARPS: Map<ModType, Port> = emptyMap()
    val PASS: Map<ModType, Port> = emptyMap()
    val DIST: Map<ModType, DistPort> = emptyMap()
}
