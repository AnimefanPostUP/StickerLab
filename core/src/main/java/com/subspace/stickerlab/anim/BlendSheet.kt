package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ExtraSpecs
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod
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
    /** Effect results before they are blended, by the layer they were drawn from and [drawn]. */
    private val results = IdentityHashMap<Layer, HashMap<Any, Layer>>()

    fun result(on: Layer, m: VisualMod, t: Float): Layer? = results[on]?.get(drawn(m, t))
    fun keep(on: Layer, m: VisualMod, t: Float, res: Layer) { results.getOrPut(on) { HashMap() }[drawn(m, t)] = res }

    /**
     * What [m]'s drawing at [t] depends on besides its layer. Not its blend mode, except where the mode is part of the
     * drawing: a Node effect's repeated passes mix by it, a turned effect covers the frame or only the element by it.
     * The time and the pass: a layer is shared by several moments (the camera's copies) and by an effect's copies at depths of their own.
     */
    private fun drawn(m: VisualMod, t: Float): Any {
        val byMode = m.type == ModType.NODE_FX || ExtraSpecs.used(m)
        return (if (byMode) m else m.copy(blend = ModBlend.REPLACE, opacity = 1f)) to t
    }
}
