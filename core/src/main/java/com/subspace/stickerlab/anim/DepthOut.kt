package com.subspace.stickerlab.anim

import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import com.subspace.stickerlab.data.Element
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ModSpace
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.VisualMod

/**
 * The Depth output node ([NodeLib.DEPTH_OUT]): what an element draws into the scene's depth picture
 * besides itself. Only worked out while that picture is drawn ([FrameRenderer]): the element's effects
 * up to the Node effect, then that one giving the node's image (gray = the depth, alpha = its mask).
 */
object DepthOut {
    /** One Depth output: the element with only what makes its image, and whether that is [added] to the layer's own depth. */
    class Drawn(val el: Element, val added: Boolean)

    fun of(el: Element): List<Drawn> {
        if (el.mods.none(::has)) return emptyList()
        return el.mods.flatMapIndexed { i, m ->
            if (!has(m)) emptyList()
            else m.graph!!.nodes.filter { it.type == NodeLib.DEPTH_OUT && !it.muted }.map { n ->
                val only = m.copy(
                    opacity = 1f, clip = false, screen = false, blend = ModBlend.REPLACE,
                    space = if (m.space == ModSpace.PER_PARTICLE) ModSpace.SYSTEM else m.space, graph = m.graph.copy(view = n.id),
                )
                Drawn(el.copy(mods = el.mods.subList(0, i) + only), NodePlans.prop(m, n.id, "add") == 1)
            }
        }
    }

    private fun has(m: VisualMod) = m.on && m.type == ModType.NODE_FX && m.graph?.nodes?.any { it.type == NodeLib.DEPTH_OUT && !it.muted } == true

    /** Moves grays by how far the layer's depth [layer] (0..1) is from the middle. */
    fun addedTo(layer: Float): ColorFilter = ((layer - 0.5f) * 255f).let { d ->
        ColorMatrixColorFilter(ColorMatrix(floatArrayOf(1f, 0f, 0f, 0f, d, 0f, 1f, 0f, 0f, d, 0f, 0f, 1f, 0f, d, 0f, 0f, 0f, 1f, 0f)))
    }
}
