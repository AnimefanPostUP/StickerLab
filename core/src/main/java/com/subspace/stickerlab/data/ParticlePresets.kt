package com.subspace.stickerlab.data

/** The ready-made particle systems ([ParticleSpecs.PRESETS]) as the add menu lists them: in categories, after one to start from. */
object ParticlePresets {
    /** The system without values of its own. */
    const val EMPTY = "Empty system"

    /** The categories; every ready-made system is in exactly one. */
    val categories: List<Pair<String, List<String>>> = listOf(
        "Basics" to listOf(EMPTY, "Fountain", "Orbit ring"),
        "Weather" to listOf("Rain", "Snow", "Fog"),
        "Nature" to emptyList(),
        "Fire & smoke" to listOf("Fire", "Campfire", "Ember shower", "Smoke", "Smoke column"),
        "Magic & light" to listOf("Sparkle burst"),
        "Party & love" to listOf("Confetti", "Hearts", "Bubbles", "Money rain"),
        "Comic & memes" to emptyList(),
        "Debris & space" to listOf("Explosion debris", "Glass shards", "Asteroid drift"),
    ).map { (c, names) -> c to names + MorePresets.of(c) }

    val names: List<String> = categories.flatMap { it.second }

    /** System [name] of [names] (null or [EMPTY]: the empty one) as a new element, where it looks best in the frame. */
    fun element(name: String?, id: String): Element {
        val values = ParticleSpecs.PRESETS.firstOrNull { it.first == name }?.second ?: emptyMap()
        return Element(
            id = id, name = name?.takeIf { it != EMPTY } ?: "Particles", kind = ElementKind.PARTICLES,
            transform = Transform(x = 0.5f, y = placeY(values)),
            particles = values, particleColors = ParticleSpecs.PRESET_COLORS[name]?.let { (a, b) -> mapOf("a" to a, "b" to b) } ?: emptyMap(),
            forceFields = listOfNotNull(MorePresets.fields[name]?.copy(id = Ids.new("ff"))),
        )
    }

    /**
     * [el] with the look and movement of ready-made system [from] ([element]); its place, name, motion and effects stay.
     * Force fields of its own stay too, one that came with another ready-made system goes.
     */
    fun onto(el: Element, from: Element): Element {
        val given = MorePresets.fields.values.map { it.copy(id = "") }
        return el.copy(
            particles = from.particles, particleColors = from.particleColors.ifEmpty { el.particleColors }, particleLayers = from.particleLayers,
            forceFields = el.forceFields.filter { it.copy(id = "") !in given } + from.forceFields,
        )
    }

    /** From the top edge what falls, from the bottom edge what rises across the frame, in the middle what fills it or goes all ways. */
    private fun placeY(values: Map<String, Float>): Float {
        val dir = values["direction"] ?: -90f
        val emitter = values["emitter"] ?: 0f
        return when {
            emitter == 5f -> 0.5f
            emitter == 1f && dir > 0f -> 0.05f
            emitter == 1f && (values["speed"] ?: 0f) > 1.1f -> 0.97f
            (emitter == 0f || emitter == 2f || emitter == 4f) && ((values["spread"] ?: 0f) >= 360f || (values["speed"] ?: 1f) == 0f || values["dirSpace"] == 2f) -> 0.5f
            dir > 0f && dir < 179f -> 0.05f
            else -> 0.6f
        }
    }
}
