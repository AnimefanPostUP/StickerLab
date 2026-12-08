package com.subspace.stickerlab.anim

/**
 * The effect being tried from the add menu (held for a look), drawn on the CPU over the GPU
 * layers below it: only it, so the GPU does not have to compile its shader (a stall on the first
 * frame after an effect is added) while the menu is held. The effects under it still come from
 * the GPU (kept layers), read back once. Settings → "Tried effects on the CPU". The editor's
 * preview only ([FrameRenderer] with kept layers); exports always draw everything on the GPU.
 */
object CpuTry {
    /** Switched on in Settings. */
    @Volatile var enabled = true

    /** Element id and effect id being tried; null = none. Set before the document changes. */
    @Volatile var target: Pair<String, String>? = null

    /** The effect of element [elementId] drawn on the CPU; null = none of its effects. */
    fun modFor(elementId: String): String? = if (enabled) target?.takeIf { it.first == elementId }?.second else null
}
