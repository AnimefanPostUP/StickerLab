package com.subspace.stickerlab.data

import android.graphics.BlendMode
import kotlinx.serialization.Serializable

/**
 * One of the shapes a particle is put together from ([Element.particleLayers], see [ParticleStack]). The one with the
 * empty [id] is the system's own shape: which one that is (its shape, spritesheet or sticker) is in the system's settings.
 */
@Serializable
data class ParticleLayer(
    val id: String = "",
    val on: Boolean = true,
    /** Index in [ParticleSpecs.SHAPES]. */
    val shape: Int = 0,
    /** A ready-made animation in place of the shape (from 1; 0 = none). */
    val anim: Int = 0,
    /** Index in [ParticleStack.BLENDS]: how it is drawn over the shapes under it. */
    val blend: Int = 0,
    /** × the particle's size. */
    val size: Float = 1f,
    val opacity: Float = 1f,
    /** Its place, in radii of the particle from its center. */
    val x: Float = 0f,
    val y: Float = 0f,
    val turn: Float = 0f,
    /** Has a color of its own ([ParticleStack.colorKey]) instead of the particle's. */
    val ownColor: Boolean = false,
)

/** The shapes of a particle, drawn over each other in this order (the first is at the back). */
object ParticleStack {
    const val MOST = 12

    /** How a shape is drawn over those under it. The index is saved: new ones go to the end. */
    val BLENDS: List<Pair<String, BlendMode?>> = listOf(
        "Normal" to null, "Add" to BlendMode.PLUS, "Screen" to BlendMode.SCREEN, "Multiply" to BlendMode.MULTIPLY,
        "Overlay" to BlendMode.OVERLAY, "Lighten" to BlendMode.LIGHTEN, "Darken" to BlendMode.DARKEN, "Difference" to BlendMode.DIFFERENCE,
        "Soft light" to BlendMode.SOFT_LIGHT, "Hard light" to BlendMode.HARD_LIGHT, "Exclusion" to BlendMode.EXCLUSION,
        // these change what is under it: a hole, only on it, only what it covers
        "Cut out" to BlendMode.DST_OUT, "Inside" to BlendMode.SRC_ATOP, "Mask" to BlendMode.DST_IN,
    )

    /** The shapes of [el]; with none set, the system's own alone. */
    fun of(el: Element): List<ParticleLayer> =
        if (el.particleLayers.any { it.id.isEmpty() }) el.particleLayers else listOf(ParticleLayer()) + el.particleLayers

    /** [el] is more than its own shape as it is. */
    fun stacked(el: Element) = el.particleLayers.isNotEmpty() && of(el) != listOf(ParticleLayer())

    /** The key of layer [id]'s own color in [Element.particleColors]. */
    fun colorKey(id: String) = "ly:$id"

    fun set(el: Element, layers: List<ParticleLayer>) = el.copy(particleLayers = if (layers == listOf(ParticleLayer())) emptyList() else layers)
    fun update(el: Element, id: String, f: (ParticleLayer) -> ParticleLayer) = set(el, of(el).map { if (it.id == id) f(it) else it })

    /** [layer] in front of the others. */
    fun add(el: Element, layer: ParticleLayer) = if (of(el).size >= MOST) el else set(el, of(el) + layer)

    /** Moves the layer at [from] to [to] (0 = the back). */
    fun move(el: Element, from: Int, to: Int): Element {
        val l = of(el).toMutableList()
        if (from !in l.indices || to !in l.indices) return el
        l.add(to, l.removeAt(from))
        return set(el, l)
    }

    /** Without layer [id]; when that is the system's own shape, the next one becomes it. The last one stays. */
    fun remove(el: Element, id: String): Element {
        val rest = of(el).filter { it.id != id }
        if (rest.isEmpty() || rest.size == of(el).size) return el
        val clean = el.copy(particleColors = el.particleColors - colorKey(id))
        if (id.isNotEmpty()) return set(clean, rest).let { if (rest.size == 1) alone(it) else it }
        val next = rest.first()
        val color = clean.particleColors[colorKey(next.id)]
        val now = clean.copy(
            particles = clean.particles - "anim" + ("shape" to next.shape.toFloat()) + (if (next.anim > 0) mapOf("anim" to next.anim.toFloat()) else emptyMap()),
            particleSprite = "",
            particleColors = clean.particleColors - colorKey(next.id) + (if (color != null) mapOf(colorKey("") to color) else emptyMap()),
        )
        return set(now, rest.map { if (it.id == next.id) it.copy(id = "", shape = 0, anim = 0) else it }).let { if (rest.size == 1) alone(it) else it }
    }

    /** The only shape left is not hidden, and blends with nothing. */
    private fun alone(el: Element) = set(el, of(el).map { it.copy(on = true, blend = 0) })
}
