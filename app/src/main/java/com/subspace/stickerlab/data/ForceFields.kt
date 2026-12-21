package com.subspace.stickerlab.data

import kotlinx.serialization.Serializable
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A force field of an element: pulls, pushes or swirls what moves near it. Used by the particles of a
 * Particles element and by the bone physics (Bones › floppiness) of any element, see [ForceFields].
 * [x] / [y] = its place, from the element's center, in shares of the frame (like the element's own anchor);
 * [radius] = how far it reaches (share of the frame); [strength] −1..1 (the sign flips the kind: negative Attract = Push).
 */
@Serializable
data class ForceField(
    val id: String = Ids.new("ff"),
    val on: Boolean = true,
    /** Index in [ForceFields.KINDS]. */
    val kind: Int = 0,
    val x: Float = 0f,
    val y: Float = 0f,
    val radius: Float = 0.4f,
    val strength: Float = 0.5f,
    /** Index in [ForceFields.FALLOFFS]: how the force fades toward the edge of the radius. */
    val falloff: Int = 1,
    /** Wind: the direction (degrees, 0 = right, 90 = down). */
    val angle: Float = 0f,
)

object ForceFields {
    const val ATTRACT = 0
    const val PUSH = 1
    const val SWIRL = 2
    const val WIND = 3
    const val TURBULENCE = 4

    val KINDS = listOf("Attract", "Push away", "Swirl", "Wind", "Turbulence")
    val FALLOFFS = listOf("Linear", "Smooth", "Constant", "Inverse")

    val KIND_HINTS = listOf(
        "Pulls toward its center.", "Pushes away from its center.", "Turns things around its center.",
        "Blows in one direction inside its radius.", "Shoves in random, drifting directions.",
    )

    /** The size of every force: acceleration in shares of the frame per unit of time squared. */
    const val GAIN = 1.6f

    /** Fade 0..1 at distance share [t] (1 = the radius). */
    private fun profile(falloff: Int, t: Float): Float = when (falloff) {
        0 -> if (t >= 1f) 0f else 1f - t
        1 -> if (t >= 1f) 0f else (1f - t).let { it * it * (3f - 2f * it) }
        2 -> if (t >= 1f) 0f else 1f
        else -> 1f / (1f + 4f * t)
    }

    /**
     * The acceleration of [f] at point ([px], [py]) (pixels, the element's space, origin = its center) on a frame of
     * [s] px, in pixels per unit of time squared, added into [out] (x, y). [seed] varies Turbulence.
     * Nothing when it is off, has no strength or the point is out of reach.
     */
    fun addTo(f: ForceField, px: Float, py: Float, s: Float, seed: Int, out: FloatArray) {
        if (!f.on || f.strength == 0f) return
        val r = (f.radius * s).coerceAtLeast(1f)
        val dx = f.x * s - px; val dy = f.y * s - py
        val d = sqrt(dx * dx + dy * dy)
        val t = d / r
        val p = profile(f.falloff, t)
        if (p <= 0f) return
        val a = f.strength * GAIN * s * p
        // toward the center: not a spike at it (the force fades to 0 over its last tenth)
        val soft = if (d < 0.1f * r) d / (0.1f * r) else 1f
        val ux = if (d > 1e-3f) dx / d else 0f; val uy = if (d > 1e-3f) dy / d else 0f
        when (f.kind) {
            ATTRACT -> { out[0] += ux * a * soft; out[1] += uy * a * soft }
            PUSH -> { out[0] -= ux * a * soft; out[1] -= uy * a * soft }
            SWIRL -> { out[0] += -uy * a * soft; out[1] += ux * a * soft }
            WIND -> {
                val g = Math.toRadians(f.angle.toDouble())
                out[0] += cos(g).toFloat() * a; out[1] += sin(g).toFloat() * a
            }
            else -> {
                val k = 1f / (0.25f * r)
                val nx = (com.subspace.stickerlab.anim.Px.noise(px * k + 7.1f, py * k, seed) - 0.5f) * 2f
                val ny = (com.subspace.stickerlab.anim.Px.noise(px * k, py * k + 3.7f, seed + 101) - 0.5f) * 2f
                out[0] += nx * a; out[1] += ny * a
            }
        }
    }

    /** The sum of [fields] at the point (see [addTo]); [out] is cleared first. */
    fun total(fields: List<ForceField>, px: Float, py: Float, s: Float, seed: Int, out: FloatArray) {
        out[0] = 0f; out[1] = 0f
        for (f in fields) addTo(f, px, py, s, seed, out)
    }
}
