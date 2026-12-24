package com.subspace.stickerlab.art

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** A flat transform: x' = a·x + c·y + e, y' = b·x + d·y + f. Plain numbers, so the model needs no Android. */
class ArtMatrix(
    val a: Float = 1f, val b: Float = 0f, val c: Float = 0f, val d: Float = 1f, val e: Float = 0f, val f: Float = 0f,
) {
    fun x(px: Float, py: Float) = a * px + c * py + e
    fun y(px: Float, py: Float) = b * px + d * py + f

    /** First [inner], then this. */
    operator fun times(inner: ArtMatrix) = ArtMatrix(
        a * inner.a + c * inner.b, b * inner.a + d * inner.b,
        a * inner.c + c * inner.d, b * inner.c + d * inner.d,
        a * inner.e + c * inner.f + e, b * inner.e + d * inner.f + f,
    )

    val det get() = a * d - b * c

    /** Back; null = flattened (scale 0), there is no way back. */
    fun inverse(): ArtMatrix? {
        val k = det
        if (k == 0f || !k.isFinite()) return null
        return ArtMatrix(d / k, -b / k, -c / k, a / k, (c * f - d * e) / k, (b * e - a * f) / k)
    }

    /** Roughly how much larger things get. */
    val scale: Float get() = kotlin.math.sqrt(kotlin.math.abs(det))

    fun android() = android.graphics.Matrix().also { it.setValues(floatArrayOf(a, c, e, b, d, f, 0f, 0f, 1f)) }

    companion object {
        fun of(p: ArtPlace): ArtMatrix {
            val r = Math.toRadians(p.rotation.toDouble())
            val cs = cos(r).toFloat(); val sn = sin(r).toFloat()
            return ArtMatrix(cs * p.scaleX, sn * p.scaleX, -sn * p.scaleY, cs * p.scaleY, p.x, p.y)
        }

        fun move(x: Float, y: Float) = ArtMatrix(e = x, f = y)
        fun scale(x: Float, y: Float = x) = ArtMatrix(a = x, d = y)

        /** Space inside the innermost of [groups] (outermost first) → canvas space. */
        fun ofGroups(groups: List<ArtNode>): ArtMatrix = groups.fold(ArtMatrix()) { m, g -> m * of(g.place) }

        /** Part [id]'s own space → canvas space (without parallax). */
        fun world(doc: ArtDoc, id: String): ArtMatrix = ofGroups(ArtTree.trail(doc, id))

        /** The place closest to [m] (a skew, which a place cannot hold, is dropped). */
        fun place(m: ArtMatrix): ArtPlace {
            val sx = hypot(m.a, m.b)
            val sy = if (sx == 0f) hypot(m.c, m.d) else m.det / sx
            return ArtPlace(m.e, m.f, sx, sy, Math.toDegrees(atan2(m.b, m.a).toDouble()).toFloat())
        }

        /** [n] moved from inside [from] to inside [to], staying where it is on the canvas (its mask with it). */
        fun rebase(n: ArtNode, from: ArtMatrix, to: ArtMatrix): ArtNode {
            val change = (to.inverse() ?: return n) * from
            return n.copy(place = place(change * of(n.place)), mask = n.mask?.copy(at = place(change * of(n.mask.at))))
        }
    }
}
