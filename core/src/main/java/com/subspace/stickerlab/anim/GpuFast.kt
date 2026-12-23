package com.subspace.stickerlab.anim

/**
 * Newer, shorter ways through the graphics chip. Off until switched on in Settings; Settings →
 * Debug › Speedups compares each with and without, whatever the settings. Two settings,
 * both for the editor and exports alike: the paths that draw the same picture as the way they
 * replace ([on]), and those a little off it ([approximate]).
 */
object GpuFast {
    /** The setting of the same-picture paths: what those switches are when nothing is being compared. */
    @Volatile var on = false
        private set
    /** The setting of the slightly different ones (textures, mesh, light, passes). */
    @Volatile var approximate = false
        private set

    /** The editor's frames stay on the GPU as hardware bitmaps instead of being read back and uploaded again to be shown ([FrameRenderer], Android 14+). */
    @Volatile var frames = false
    /** A layer read back is read once per frame, and goes on as the GPU's own picture instead of an uploaded copy ([GpuEffects.readBitmap]). */
    @Volatile var reads = false
    /** The result of an effect that replaces its layer whole is the next layer as it is, not copied into another one ([GpuEffects.putResult]). */
    @Volatile var direct = false
    /** Node stages with more pictures than fit one atlas read them as textures of their own instead of running on the CPU ([NodeGpu], Android 14+). */
    @Volatile var textures = false
    /** Bones are drawn inside the frame instead of stopping it to have the layer drawn first ([MeshMap]). */
    @Volatile var mesh = false
    /** Glare's streaks are added up by one shader instead of picture by picture ([OnePass]). */
    @Volatile var light = false
    /** The copies of motion blur, trails, afterimages and infinite zoom, and the water reflection's strips, are put together by one shader ([MovedCopies]).
     * In no setting: on the phone it saved nothing that stands out of the noise. Settings → Debug compares it. */
    @Volatile var copies = false
    /** Neon edges and Relight are drawn by shaders instead of on the CPU ([GpuPassesEdges]). */
    @Volatile var passes = false
    /** Shadow tendrils too. In no setting: in real projects they came out visibly different on the
     * phone (up to 4% of a frame; the shader agrees with the CPU in the tests) and no faster at 1024 px. */
    @Volatile var tendrils = false

    fun set(same: Boolean, approximately: Boolean) {
        on = same; approximate = approximately
        frames = same; reads = same; direct = same
        textures = approximately; mesh = approximately; light = approximately; passes = approximately
    }

    /** Behind a kept layer's key: a layer drawn one way is not taken for the other. */
    val keyMark get() = if (textures || mesh || light || copies || passes || tendrils) "|approx" else ""
}
