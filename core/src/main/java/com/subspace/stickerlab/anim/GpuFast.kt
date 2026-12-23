package com.subspace.stickerlab.anim

/**
 * Newer, shorter ways through the graphics chip. Off until switched on in Settings; Settings →
 * Debug › Speedups compares each with and without, whatever the settings. Two kinds: those that
 * draw the same picture as the way they replace ([on]), and those a little off it ([approximate]),
 * which only the editor uses: an export never does ([exactly]).
 */
object GpuFast {
    /** The setting of the same-picture paths: what those switches are when nothing is being compared. */
    @Volatile var on = false
        private set
    /** The setting of the slightly different ones (textures, mesh, light). */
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

    fun set(same: Boolean, approximately: Boolean) {
        on = same; approximate = approximately
        frames = same; reads = same; direct = same
        textures = approximately; mesh = approximately; light = approximately
    }

    private val strict = ThreadLocal<Boolean>()

    /** Runs [body] with the approximate paths off on this thread ([exact]; an export's frames). */
    fun <T> exactly(exact: Boolean, body: () -> T): T {
        if (!exact || strict.get() == true) return body()
        strict.set(true)
        try { return body() } finally { strict.set(false) }
    }

    /** [textures], [mesh] and [light] as they apply to the frame this thread is drawing. */
    val texturesNow get() = textures && strict.get() != true
    val meshNow get() = mesh && strict.get() != true
    val lightNow get() = light && strict.get() != true

    /** Behind a kept layer's key: a layer drawn approximately is never handed to an export. */
    val keyMark get() = if (texturesNow || meshNow || lightNow) "|approx" else ""
}
