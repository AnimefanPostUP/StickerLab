package com.subspace.stickerlab.anim

import android.graphics.Canvas

/** Desktop version of NodeGpu.kt: the desktop draws on the CPU, so Node effects run on [NodeCpu]. */
internal object NodeGpu {
    @Suppress("UNUSED_PARAMETER")
    fun run(fx: Effects, plan: NodePlan, env: NodeEnv, vals: FloatArray, c: Canvas): Boolean = false
}
