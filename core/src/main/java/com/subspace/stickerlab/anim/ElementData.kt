package com.subspace.stickerlab.anim

import android.graphics.Matrix
import com.subspace.stickerlab.data.VisualMod
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * The element the effects run on, as the Element info and Element motion nodes read it: which one
 * ([id]; [index] of [count] in the scene, 0 = the lowest) and where it is at a loop time ([at]:
 * x, y of its anchor and width, height as shares of the frame, rotation in degrees, scale of its
 * motion (1 = as placed), opacity; null = not known, e.g. on the camera).
 */
class ElementNow(val id: String, val index: Int = 0, val count: Int = 0, val at: (tt: Float) -> FloatArray? = { null }) {
    companion object {
        const val MOTION = "element_motion"
        const val INFO = "info"
        /** Element info outputs that are worked out per frame, in the order of their data values. */
        val INFO_DATA = setOf("position", "rotation", "scale", "size", "opacity", "index", "count")

        /** [at]'s values for an element with [world] / [rest] matrices and half size [hw] × [hh] in a frame of [frame] px. */
        fun values(world: Matrix, rest: Matrix, hw: Float, hh: Float, frame: Float, opacity: Float): FloatArray {
            val m = FloatArray(9).also(world::getValues)
            val r = FloatArray(9).also(rest::getValues)
            val sx = hypot(m[Matrix.MSCALE_X], m[Matrix.MSKEW_Y]); val sy = hypot(m[Matrix.MSKEW_X], m[Matrix.MSCALE_Y])
            val rest0 = hypot(r[Matrix.MSCALE_X], r[Matrix.MSKEW_Y]).coerceAtLeast(1e-6f)
            return floatArrayOf(
                m[Matrix.MTRANS_X] / frame, m[Matrix.MTRANS_Y] / frame,
                Math.toDegrees(atan2(m[Matrix.MSKEW_Y].toDouble(), m[Matrix.MSCALE_X].toDouble())).toFloat(),
                sx / rest0, 2 * hw * sx / frame, 2 * hh * sy / frame, opacity,
            )
        }

        /** Whether these effects draw something that follows the element from frame to frame by these nodes. */
        fun followed(mods: List<VisualMod>) = mods.any { m ->
            val g = m.graph
            m.on && g != null && (g.nodes.any { it.type == MOTION && !it.muted } ||
                g.links.any { l -> l.out in INFO_DATA && g.node(l.from)?.type == INFO })
        }
    }
}
