package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuPassesDist.DistPort
import com.subspace.stickerlab.data.ModType

/** The GPU ports of `ext/Batch5AFx.kt` and `ext/Batch5BFx.kt` (the CPU kernels are the reference). */
object GpuBatch5 {
    val RECOLORS: Map<ModType, Port> get() = GpuBatch5_Color.RECOLORS
    val MASKS: Map<ModType, Port> = emptyMap()
    val WARPS: Map<ModType, Port> = emptyMap()
    val PASS: Map<ModType, Port> get() = GpuBatch5_Stylize.PASS + GpuBatch5_Stylize2.PASS
    val DIST: Map<ModType, DistPort> get() = GpuBatch5_Stylize.DIST + GpuBatch5_Color.DIST
}
