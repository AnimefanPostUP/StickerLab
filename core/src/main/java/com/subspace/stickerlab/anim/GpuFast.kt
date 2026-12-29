package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectType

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
    /** The setting of the slightly different ones (textures, mesh, light, passes, fuse, share). */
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
    /** Bones on an image as it is are drawn straight from the image, without stopping the frame ([MeshCells], with [cells]). */
    @Volatile var mesh = false
    /** Other Bones are drawn inside the frame too, moved by a shader ([MeshMap]). In no setting: on a phone it was slower than
     * having the layer drawn first (15.6 ms instead of 13.1, folded over 15.3 instead of 7.8). Settings → Debug compares it. */
    @Volatile var sheets = false
    /** Only the triangles of a mesh (Bones) that show something are drawn ([MeshCells]). */
    @Volatile var cells = false
    /** An effect that is one shader also cuts and blends its result in it ([GpuEnding]).
     * In no setting: on the phone it was slower, if anything (41 → 47 ms at 1024 px). Settings → Debug compares it. */
    @Volatile var ends = false
    /** Glare's streaks are added up by one shader instead of picture by picture ([OnePass]). */
    @Volatile var light = false
    /** The copies of motion blur, trails, afterimages and infinite zoom, and the water reflection's strips, are put together by one shader ([MovedCopies]).
     * In no setting: on the phone it saved nothing that stands out of the noise. Settings → Debug compares it. */
    @Volatile var copies = false
    /** Neon edges, Relight and the effects of [GpuChains] are drawn by shaders instead of on the CPU, and the materials get a finer surface ([GpuPassesEdges]). */
    @Volatile var passes = false
    /** [passes] also where the way before it is the faster one ([older]). Only to compare them (Settings → Debug). */
    @Volatile var always = false

    /**
     * Effects a phone (Adreno 750) drew slower with [passes] in every comparison, or nearly: Gold 31 → 37 ms at 1024 px,
     * Frayed edges 6.7 → 8.4 at 400. At every size, though only Gold was measured at 1024 px: the random parts of two of
     * them fall elsewhere each way, so a preview would not show what an export draws.
     */
    private val OLDER = setOf(EffectType.GOLD, EffectType.GUMMY, EffectType.FRAYED_EDGES, EffectType.STENCIL_SPRAY)

    /** Is [type] drawn the way before [passes] in a picture [px] wide? (Anamorphic streaks, the same picture either way, only in small ones.) */
    fun older(type: EffectType, px: Int) = type in OLDER || type == EffectType.ANAMORPHIC && px < 700

    fun passesFor(type: EffectType, px: Int) = passes && (always || !older(type, px))
    /** Color effects one after the other are drawn by one shader ([GpuFuse]). */
    @Volatile var fuse = false
    /** A distance search is used again by later effects of a stack as long as the outline stays ([GpuDistance.pack]). */
    @Volatile var share = false
    /** The start of an effect stack that looks the same all loop long is drawn once ([FrameRenderer]), and Node stages read kept pictures where they are instead of copying them ([NodeGpu]). */
    @Volatile var still = false
    /** A finished frame and a layer being kept are drawn straight into their buffer, not into a texture that is then copied into it ([GpuFx.flat]); the camera's result is the frame. */
    @Volatile var flat = false
    /** Layers know the part with anything in it ([Layer.area]): effects, blends and kept layers work on that part, not on the whole frame. */
    @Volatile var areas = false
    /** Elements with nothing to see in the frame (faded out, or outside it) are not drawn ([FrameRenderer]). On the CPU too. */
    @Volatile var cull = false
    /** The copies an outline or a strong glow is made of are put together by one shader ([TintedCopies]). */
    @Volatile var rings = false
    /** Any effect known not to change over time ([LoopPeriod.timeless]) counts for [still], not only the common ones. */
    @Volatile var timeless = false
    /** The effects before the one that cuts an element into depth slices or copies are drawn once for all of them ([FrameRenderer]). */
    @Volatile var starts = false
    /** Exported video frames go from the graphics chip straight to the encoder ([GpuVideo], Android 14+). */
    @Volatile var encoder = false
    /** Shadow tendrils are drawn on the GPU. Always on, like most effects'; off only to compare (Settings → Debug). */
    @Volatile var tendrils = true

    fun set(same: Boolean, approximately: Boolean) {
        on = same; approximate = approximately
        frames = same; reads = same; direct = same; still = same; flat = same; areas = same; cull = same
        rings = same; timeless = same; starts = same; encoder = same; cells = same
        textures = approximately; mesh = approximately; light = approximately; passes = approximately
        fuse = approximately; share = approximately
    }

    /** Behind a kept layer's key: a layer drawn one way is not taken for the other. */
    val keyMark get() = (if (textures || mesh || sheets || light || copies || passes || fuse || share || ends) (if (always) "|always" else "|approx") else "") + if (tendrils) "" else "|cpu"
}
