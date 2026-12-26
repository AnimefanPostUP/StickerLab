package com.subspace.stickerlab.data

/** The ready-made particle systems ([ParticleSpecs.PRESETS]) as the add menu lists them: in categories, after one to start from. */
object ParticlePresets {
    /** The system without values of its own. */
    const val EMPTY = "Empty system"

    /** The categories; every ready-made system is in exactly one. */
    val categories: List<Pair<String, List<String>>> = listOf(
        "Basics" to listOf(EMPTY, "Fountain", "Orbit ring"),
        "Weather" to listOf("Rain", "Snow", "Fog"),
        "Fire & smoke" to listOf("Fire", "Campfire", "Ember shower", "Smoke", "Smoke column"),
        "Party & love" to listOf("Confetti", "Sparkle burst", "Hearts", "Bubbles", "Money rain"),
        "Debris & space" to listOf("Explosion debris", "Glass shards", "Asteroid drift"),
    )

    val names: List<String> = categories.flatMap { it.second }

    /** System [name] of [names] (null or [EMPTY]: the empty one) as a new element, where it looks best in the frame. */
    fun element(name: String?, id: String): Element {
        val values = ParticleSpecs.PRESETS.firstOrNull { it.first == name }?.second ?: emptyMap()
        return Element(
            id = id, name = name?.takeIf { it != EMPTY } ?: "Particles", kind = ElementKind.PARTICLES,
            transform = Transform(x = 0.5f, y = if (values["direction"]?.let { it > 0 } == true) 0.05f else 0.6f),
            particles = values, particleColors = ParticleSpecs.PRESET_COLORS[name]?.let { (a, b) -> mapOf("a" to a, "b" to b) } ?: emptyMap(),
        )
    }
}
