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
    /** The particle it belongs to, when the system has several different ones ([ParticleStack.kinds]). */
    val kind: String = "",
)

/**
 * The shapes of a particle, drawn over each other in this order (the first is at the back). A system can have several
 * different particles ([kinds]), each with shapes of its own and its share of all that fly ([share]).
 */
object ParticleStack {
    /** The most shapes of one particle, and the most different particles. */
    const val MOST = 12
    const val MOST_KINDS = 16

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

    /** The different particles of [el]; the first (empty) is the one with the system's own shape. */
    fun kinds(el: Element): List<String> = of(el).map { it.kind }.distinct().sortedBy { it.isNotEmpty() }

    /** The shapes of particle [kind] of [el]. */
    fun ofKind(el: Element, kind: String): List<ParticleLayer> = of(el).filter { it.kind == kind }

    private fun shareKey(kind: String) = "share:$kind"
    /** How much of all particles [kind] is (0..100), against what the others are set to ([shares]). */
    fun share(el: Element, kind: String): Float = (el.particles[shareKey(kind)] ?: 100f).coerceIn(0f, 100f)
    fun setShare(el: Element, kind: String, v: Float): Element = el.copy(particles = if (v == 100f) el.particles - shareKey(kind) else el.particles + (shareKey(kind) to v))

    /** What part of all particles (0..1) each of [kinds] really is; all set to 0: all alike. */
    fun shares(el: Element): List<Float> {
        val s = kinds(el).map { share(el, it) }
        val all = s.sum()
        return s.map { if (all > 0f) it / all else 1f / s.size }
    }

    /**
     * Which of [shares] particle [index] is: the same one all its lives, evenly mixed, and as close to the shares
     * as the number of particles allows (golden steps instead of chance).
     */
    fun kindAt(shares: List<Float>, index: Int): Int {
        if (shares.size < 2) return 0
        val u = ((index + 0.5) * 0.6180339887498949) % 1.0
        var sum = 0.0
        for (i in shares.indices) { sum += shares[i]; if (u < sum && shares[i] > 0f) return i }
        return shares.indexOfLast { it > 0f }.coerceAtLeast(0)
    }

    /** How many of [el]'s particles are each of its [kinds]. */
    fun counts(el: Element): IntArray {
        val s = shares(el); val n = IntArray(s.size)
        for (i in 0 until el.particle("count").toInt().coerceIn(0, 1000)) n[kindAt(s, i)]++
        return n
    }

    /** Another particle, made of [layer] (its [ParticleLayer.kind] is the new one's name). */
    fun addKind(el: Element, layer: ParticleLayer) = if (kinds(el).size >= MOST_KINDS) el else set(el, of(el) + layer)

    /** Particle [kind] once more as [to]; [newId]: a name for each of its shapes. */
    fun copyKind(el: Element, kind: String, to: String, newId: () -> String): Element {
        if (kinds(el).size >= MOST_KINDS) return el
        val colors = HashMap<String, Int>()
        val made = ofKind(el, kind).map { l ->
            val id = newId()
            el.particleColors[colorKey(l.id)]?.let { colors[colorKey(id)] = it }
            named(el, l, id).copy(kind = to)
        }
        return setShare(set(el, of(el) + made).copy(particleColors = el.particleColors + colors), to, share(el, kind))
    }

    /** Shape [l] of [el] as one with a name of its own. */
    private fun named(el: Element, l: ParticleLayer, id: String): ParticleLayer {
        // (the system's own shape is in its settings; a sticker's picture there is only one)
        val own = l.id.isEmpty()
        val shape = if (own) el.particle("shape").toInt().let { if (it == ParticleSpecs.SHAPE_STICKER) 0 else it } else l.shape
        return l.copy(id = id, shape = shape, anim = if (own) el.particle("anim").toInt() else l.anim)
    }

    /** Shape [id] once more as [to], right in front of it and a bit beside it. */
    fun copy(el: Element, id: String, to: String): Element {
        val l = of(el).firstOrNull { it.id == id } ?: return el
        if (ofKind(el, l.kind).size >= MOST) return el
        val made = named(el, l, to).let { it.copy(x = (it.x + 0.25f).coerceAtMost(1.5f)) }
        val color = el.particleColors[colorKey(id)]
        return set(if (color == null) el else el.copy(particleColors = el.particleColors + (colorKey(to) to color)), of(el).flatMap { if (it.id == id) listOf(it, made) else listOf(it) })
    }

    /** Without particle [kind]; when that is the one with the system's own shape, the next one becomes it. The last one stays. */
    fun removeKind(el: Element, kind: String): Element {
        val all = kinds(el)
        if (kind !in all || all.size < 2) return el
        val gone = ofKind(el, kind)
        val rest = of(el).filter { it.kind != kind }
        val clean = setShare(el, kind, 100f).let { e -> e.copy(particleColors = e.particleColors - gone.map { colorKey(it.id) }.toSet()) }
        if (kind.isNotEmpty()) return set(clean, rest)
        val next = all[1]
        val first = rest.first { it.kind == next }
        val moved = setShare(setShare(clean, "", share(el, next)), next, 100f)
        return set(own(moved, first), rest.map { if (it.id == first.id) it.copy(id = "", shape = 0, anim = 0, kind = "") else if (it.kind == next) it.copy(kind = "") else it })
    }

    /** [layer] in front of the others of its particle. */
    fun add(el: Element, layer: ParticleLayer) = if (ofKind(el, layer.kind).size >= MOST) el else set(el, of(el) + layer)

    /** Moves the layer at [from] of particle [kind] to [to] (0 = the back). */
    fun move(el: Element, from: Int, to: Int, kind: String = ""): Element {
        val l = ofKind(el, kind).toMutableList()
        if (from !in l.indices || to !in l.indices) return el
        l.add(to, l.removeAt(from))
        val next = l.iterator()
        return set(el, of(el).map { if (it.kind == kind) next.next() else it })
    }

    /** Without layer [id]; when that is the system's own shape, the next one becomes it. The last one stays. */
    fun remove(el: Element, id: String): Element {
        val kind = of(el).firstOrNull { it.id == id }?.kind ?: return el
        val others = of(el).filter { it.kind != kind }
        val rest = ofKind(el, kind).filter { it.id != id }
        if (rest.isEmpty()) return el
        val clean = el.copy(particleColors = el.particleColors - colorKey(id))
        if (id.isNotEmpty()) return set(clean, others + alone(rest))
        val next = rest.first()
        return set(own(clean, next), others + alone(rest.map { if (it.id == next.id) it.copy(id = "", shape = 0, anim = 0) else it }))
    }

    /** [clean] with the shape and color of layer [next] as the system's own. */
    private fun own(clean: Element, next: ParticleLayer): Element {
        val color = clean.particleColors[colorKey(next.id)]
        return clean.copy(
            particles = clean.particles - "anim" + ("shape" to next.shape.toFloat()) + (if (next.anim > 0) mapOf("anim" to next.anim.toFloat()) else emptyMap()),
            particleSprite = "",
            particleColors = clean.particleColors - colorKey(next.id) + (if (color != null) mapOf(colorKey("") to color) else emptyMap()),
        )
    }

    /** The only shape left is not hidden, and blends with nothing. */
    private fun alone(l: List<ParticleLayer>) = if (l.size == 1) l.map { it.copy(on = true, blend = 0) } else l
}
