package com.subspace.stickerlab.data

/** The ready-made particle systems ([ParticleSpecs.PRESETS]) as the add menu lists them: in categories, after one to start from. */
object ParticlePresets {
    /** The system without values of its own. */
    const val EMPTY = "Empty system"

    /** The add menu's pages (as those of the effects: [FxPage]), each with its sections one under the other. Every ready-made system is in exactly one. */
    val pages: List<Pair<String, List<Pair<String, List<String>>>>> = listOf(
        "Basic" to listOf(
            section("Basics", EMPTY, "Fountain", "Orbit ring"),
            section("Rings & swirls"),
        ),
        "Nature" to listOf(
            section("Rain & snow", "Rain", "Snow"),
            section("Sky & wind", "Fog"),
            section("Leaves & flowers"),
            section("Animals & water"),
        ),
        "Fire & magic" to listOf(
            section("Fire", "Fire", "Campfire", "Ember shower"),
            section("Smoke & steam", "Smoke", "Smoke column"),
            section("Magic", "Sparkle burst"),
            section("Light & sparks"),
        ),
        "Fun" to listOf(
            section("Party", "Confetti", "Bubbles"),
            section("Love", "Hearts"),
            section("Money & sweets", "Money rain"),
            section("Comic & memes"),
            section("Spooky"),
        ),
        "Space & debris" to listOf(
            section("Stars & space", "Asteroid drift"),
            section("Bursts & debris", "Explosion debris", "Glass shards"),
        ),
    )

    /** [first], then the ones of [MorePresets]. */
    private fun section(title: String, vararg first: String) = title to first.toList() + MorePresets.of(title)

    /** The sections of all pages. */
    val categories: List<Pair<String, List<String>>> = pages.flatMap { it.second }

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
