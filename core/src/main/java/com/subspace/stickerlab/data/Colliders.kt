package com.subspace.stickerlab.data

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** What a Force field or Collider of the hierarchy acts on ([Element.affects]). */
object Affects {
    const val PARTICLES = 0
    const val BONES = 1
    const val BOTH = 2
    val LABELS = listOf("Particles", "Bones", "Both")
    fun particles(v: Int) = v != BONES
    fun bones(v: Int) = v != PARTICLES
}

/**
 * The shape and feel of a Collider ([ElementKind.COLLIDER]), around the element's center; sizes are
 * shares of the frame, y points down. Particles bounce off it, stick to it or vanish at it; bones
 * bend around it.
 */
@Serializable
data class ColliderSettings(
    /** Index in [SHAPES]. */
    val shape: Int = 0,
    val width: Float = 0.3f,
    /** BOX only. */
    val height: Float = 0.2f,
    /** BOX: how round its corners are (0..1 = as round as it gets). */
    val round: Float = 0f,
    /** Solid outside instead: what is in it stays in it (not the GROUND). */
    val hollow: Boolean = false,
    /** Index in [CONTACTS]: what a particle does at it. */
    val contact: Int = 0,
    val bounce: Float = 0.5f,
    val friction: Float = 0.2f,
    /** Bones are kept this far away from it: a bone is a line, what it carries is thicker. */
    val gap: Float = 0.03f,
) {
    /** How far ([x], [y]) (shares, from its center) is outside (negative: inside) and, into [n], the way out. */
    fun distance(x: Float, y: Float, n: FloatArray): Float {
        val d: Float
        when (shape) {
            GROUND -> { n[0] = 0f; n[1] = -1f; return -y }
            BOX -> {
                val hw = width / 2; val hh = height / 2; val r = min(hw, hh) * round.coerceIn(0f, 1f)
                val qx = abs(x) - (hw - r); val qy = abs(y) - (hh - r)
                val sx = if (x < 0f) -1f else 1f; val sy = if (y < 0f) -1f else 1f
                if (qx > 0f && qy > 0f) { val l = hypot(qx, qy); d = l - r; n[0] = sx * qx / l; n[1] = sy * qy / l }
                else if (qx > qy) { d = qx - r; n[0] = sx; n[1] = 0f } else { d = qy - r; n[0] = 0f; n[1] = sy }
            }
            else -> { val l = hypot(x, y); d = l - width / 2; if (l > 1e-6f) { n[0] = x / l; n[1] = y / l } else { n[0] = 0f; n[1] = -1f } }
        }
        if (!hollow) return d
        n[0] = -n[0]; n[1] = -n[1]
        return -d
    }

    /** Its outline, closed (shares, from its center). */
    fun outline(): List<Pair<Float, Float>> = when (shape) {
        GROUND -> listOf(-2f to 0f, 2f to 0f) + (15 downTo -15).flatMap { val x = it / 10f; listOf(x to 0f, x - 0.04f to 0.05f, x to 0f) }
        BOX -> {
            val hw = width / 2; val hh = height / 2; val r = min(hw, hh) * round.coerceIn(0f, 1f)
            val out = listOf(1f to 1f, -1f to 1f, -1f to -1f, 1f to -1f).flatMapIndexed { q, (sx, sy) ->
                (0..6).map { val a = (q + it / 6f) * Math.PI / 2; sx * (hw - r) + r * kotlin.math.cos(a).toFloat() to sy * (hh - r) + r * kotlin.math.sin(a).toFloat() }
            }
            out + out.first()
        }
        else -> (0..48).map { val a = it * Math.PI / 24; width / 2 * kotlin.math.cos(a).toFloat() to width / 2 * kotlin.math.sin(a).toFloat() }
    }

    companion object {
        const val CIRCLE = 0
        const val BOX = 1
        const val GROUND = 2
        val SHAPES = listOf("Circle", "Box", "Ground")
        const val BOUNCE = 0
        const val STICK = 1
        const val VANISH = 2
        val CONTACTS = listOf("Bounce", "Stick", "Vanish")

        /** Its numbers ([Props.collider]). */
        val SPECS = listOf(
            ParamSpec("width", "Width", 0.02f, 2f, 0.3f, track = TrackHint.WIDTH),
            ParamSpec("height", "Height", 0.02f, 2f, 0.2f, track = TrackHint.HEIGHT),
            ParamSpec("round", "Round corners", 0f, 1f, 0f, track = TrackHint.PLAIN),
            ParamSpec("bounce", "Bounciness", 0f, 1f, 0.5f, track = TrackHint.PLAIN),
            ParamSpec("friction", "Friction", 0f, 1f, 0.2f, track = TrackHint.PLAIN),
            ParamSpec("gap", "Room for thick bones", 0f, 0.2f, 0.03f, track = TrackHint.WIDTH),
        )
    }

    fun value(key: String): Float? = when (key) { "width" -> width; "height" -> height; "round" -> round; "bounce" -> bounce; "friction" -> friction; "gap" -> gap; else -> null }
    fun with(key: String, v: Float): ColliderSettings = when (key) {
        "width" -> copy(width = max(0.001f, v)); "height" -> copy(height = max(0.001f, v)); "round" -> copy(round = v); "bounce" -> copy(bounce = v)
        "friction" -> copy(friction = v); "gap" -> copy(gap = v); else -> this
    }
}
