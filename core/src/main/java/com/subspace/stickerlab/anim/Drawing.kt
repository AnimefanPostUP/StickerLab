package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.Drivers

/**
 * Every switch of the renderer that changes how fast it draws, together, for comparing them on the
 * device (Settings → Debug): [apply] sets them all, [now] is how they are.
 */
data class Drawing(
    /** The shortcuts that are always on in the app ([NodePlans.reusePasses] and so on). */
    val shortcuts: Boolean,
    val frames: Boolean = false,
    val reads: Boolean = false,
    val direct: Boolean = false,
    val textures: Boolean = false,
    val mesh: Boolean = false,
    val light: Boolean = false,
    val copies: Boolean = false,
    val passes: Boolean = false,
    /** Shadow tendrils on the GPU ([GpuFast.tendrils]; always on in the app). */
    val tendrils: Boolean = true,
    /** The editor draws exact distortions ([ShaderChain.preview]). */
    val exact: Boolean = false,
) {
    /** With every [GpuFast] path that is in a setting. */
    fun fast() = copy(frames = true, reads = true, direct = true, textures = true, mesh = true, light = true, passes = true)

    fun apply() {
        NodePlans.reusePasses = shortcuts
        NodePlans.trimZeros = shortcuts
        NodeCpu.parallel = shortcuts
        NodeCpu.texels = shortcuts
        MeshWeights.on = shortcuts
        ShaderChain.stopEarly = shortcuts
        Drivers.keep = shortcuts
        SharedWork.on = shortcuts
        GpuFast.frames = frames
        GpuFast.reads = reads
        GpuFast.direct = direct
        GpuFast.textures = textures
        GpuFast.mesh = mesh
        GpuFast.light = light
        GpuFast.copies = copies
        GpuFast.passes = passes
        GpuFast.tendrils = tendrils
        ShaderChain.preview = exact
    }

    companion object {
        fun now() = Drawing(NodePlans.reusePasses, GpuFast.frames, GpuFast.reads, GpuFast.direct, GpuFast.textures, GpuFast.mesh, GpuFast.light, GpuFast.copies, GpuFast.passes, GpuFast.tendrils, ShaderChain.preview)
    }
}
