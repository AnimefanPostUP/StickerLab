package com.subspace.stickerlab.anim

/**
 * Newer, shorter ways through the graphics chip, each drawing the same picture as the way it
 * replaces. Off until they are proven on real phones: one switch in Settings ([set]); Settings →
 * Debug › Speedups compares each with and without, whatever the setting.
 */
object GpuFast {
    /** The setting: what the switches are when nothing is being compared. */
    @Volatile var on = false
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

    fun set(v: Boolean) { on = v; frames = v; reads = v; direct = v; textures = v; mesh = v; light = v }
}
