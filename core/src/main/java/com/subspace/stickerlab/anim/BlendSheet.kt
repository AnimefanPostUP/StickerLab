package com.subspace.stickerlab.anim

import java.util.IdentityHashMap

/**
 * What the cells of one picture sheet share ([FrameRenderer.renderSheet]): the same frame many
 * times, only the blend of effect [modId] on element [elId] differs. All cells are one GPU frame,
 * and a layer recorded once is drawn once however many cells use it: the other elements, the
 * effects before the one that differs and (with [sameResult]) that effect's own result, so a cell
 * costs its blend and what comes after it.
 */
class BlendSheet(
    val elId: String, val modId: String,
    /** Only the effect's own blend mode differs, not what it draws (false: something inside a Node effect does). */
    val sameResult: Boolean,
) {
    /** Finished element layers and their room, by the element's key. */
    val elements = HashMap<String, Pair<Layer, Float>>()
    /** The element's layer before the effect, by key. */
    val prefixes = HashMap<String, Layer>()
    /** The effect's result before it is blended, by the layer it was drawn from. */
    val results = IdentityHashMap<Layer, Layer>()
}
