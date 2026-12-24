package com.subspace.stickerlab.art

import kotlin.math.cos
import kotlin.math.sin

/** Where a drawing is looked at from at one moment, and what that does to parts at a depth ([ArtParallax]). */
class ArtView(private val p: ArtParallax, t: Float, private val camX: Float = 0f, private val camY: Float = 0f) {
    /** The view point (−1..1 each way, further with a large sway). */
    val x: Float
    val y: Float

    init {
        val a = 2 * Math.PI * p.cycles.coerceAtLeast(1) * t
        val sx: Double; val sy: Double
        when (p.sway) {
            ArtSway.NONE -> { sx = 0.0; sy = 0.0 }
            ArtSway.SIDE -> { sx = sin(a); sy = 0.0 }
            ArtSway.UPDOWN -> { sx = 0.0; sy = sin(a) }
            ArtSway.CIRCLE -> { sx = cos(a); sy = sin(a) }
            ArtSway.EIGHT -> { sx = sin(a); sy = sin(2 * a) / 2 }
        }
        x = p.viewX + p.swaySize * sx.toFloat()
        y = p.viewY + p.swaySize * sy.toFloat()
    }

    /** Shift of a part at [depth], as a share of the canvas: far parts go along with the view point, near ones against it. */
    fun shiftX(depth: Float) = if (p.on) depth * (x * p.amount + camX * p.camera) else 0f
    fun shiftY(depth: Float) = if (p.on) depth * (y * p.amount + camY * p.camera) else 0f
    fun scale(depth: Float) = if (p.on) (1f - p.zoom * depth).coerceIn(0.2f, 3f) else 1f

    companion object {
        /** The view moves over the loop on its own. */
        fun moves(p: ArtParallax) = p.on && p.sway != ArtSway.NONE && p.swaySize != 0f && p.amount != 0f

        /** Some part sits at a depth, so the view point matters at all. */
        fun deep(doc: ArtDoc) = doc.parallax.on && ArtTree.all(doc.nodes).any { it.depth != 0f && it.visible }
    }
}
