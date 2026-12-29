package com.subspace.stickerlab.data

/** The fourth set of text effects ([com.subspace.stickerlab.anim.TextFxMore3]): five effects, each with a choice of kinds (their variants). */
object MoreTextSpecs3 {
    private fun f(key: String, label: String, min: Float, max: Float, def: Float, track: TrackHint = TrackHint.PLAIN) =
        ParamSpec(key, label, min, max, def, ParamKind.FLOAT, track = track)
    private fun n(key: String, label: String, min: Int, max: Int, def: Int, track: TrackHint = TrackHint.SPEED) =
        ParamSpec(key, label, min.toFloat(), max.toFloat(), def.toFloat(), ParamKind.INT, track = track, format = "%.0f")
    private fun ch(key: String, label: String, options: List<String>) =
        ParamSpec(key, label, 0f, (options.size - 1).toFloat(), 0f, ParamKind.CHOICE, options)
    private fun b(key: String, label: String) = ParamSpec(key, label, 0f, 1f, 0f, ParamKind.BOOL)
    private fun ParamSpec.on(vararg kinds: Int) = copy(visible = { k -> Math.round(k("kind")) in kinds })
    private fun order() = ch("order", "Order", listOf("Left → right", "Right → left", "Center out", "Random"))

    /** (Stored by index: new ones only at the end.) */
    val MOVES = listOf(
        "Heartbeat", "Seesaw", "Elevator", "Ripple through", "Spring coil", "Zipper", "Leapfrog", "Ferris wheel", "Pop rocks",
        "Slinky stairs", "Chain reaction", "Pair orbit", "Fish swim", "Case flip", "Font ripple",
    )
    val ENTRIES = listOf("Vacuum", "Trapdoor", "Chant build", "Peel off", "Wind blow", "Blink pop", "Word stack", "Domino in", "Shatter", "Pile up")
    val REVEALS = listOf("Ink spread", "Flash print", "Burn in", "Ice over", "Sand write", "Smoke", "Paint roller", "Curtain", "Laser scribe", "Stencil spray", "Redacted", "Pixel blocks")
    val FILLS = listOf("Candy stripes", "Chrome", "Lava", "Galaxy", "Water", "Hologram", "Rust", "Pastel pulse", "Glass", "Gold foil")
    val EXTRAS = listOf("Lightning", "Shadow chase", "Underlight", "Marquee bulbs", "Bouncing ball", "Mirror word", "Depth tunnel", "Caption words")

    private fun come() = listOf(n("speed", "Repeats", 1, 4, 1), f("spread", "Letter delay", 0f, 1f, 0.5f, TrackHint.WIDTH), f("hold", "Hold", 0f, 0.9f, 0.4f, TrackHint.WIDTH))

    val specs: List<EffectSpec> = listOf(
        EffectSpec(
            EffectType.TEXT_MOVES, "Letter moves", EffectGroup.TEXT,
            listOf(
                ch("kind", "Move", MOVES), f("amount", "Strength", 0f, 1f, 0.5f, TrackHint.HEIGHT), n("speed", "Times / loop", 1, 8, 1),
                f("spread", "Letter delay", 0f, 1f, 0.5f, TrackHint.WIDTH).on(0, 2, 4, 12, 13, 14), n("seed", "Seed", 0, 99, 1, TrackHint.PLAIN).on(2, 8),
                b("reverse", "Runs the other way"),
            ),
            description = "The letters move among themselves: a heartbeat, a zipper, leapfrog, a Ferris wheel and more.",
        ),
        EffectSpec(
            EffectType.TEXT_ENTER, "Letter entrances", EffectGroup.TEXT,
            listOf(ch("kind", "Entrance", ENTRIES), f("amount", "Distance", 0f, 1f, 0.5f, TrackHint.WIDTH)) + come() +
                listOf(ch("to", "Toward", listOf("Middle", "Left", "Right", "Above", "Below")).on(0), b("reverse", "Other side").on(3, 4, 7), order()),
            description = "Letters come in, hold and leave: sucked into a point, through a trapdoor, peeled off, blown away, shattered, onto a heap.",
        ),
        EffectSpec(
            EffectType.TEXT_REVEAL, "Letter reveal", EffectGroup.TEXT,
            listOf(ch("kind", "Reveal", REVEALS)) + come() + listOf(f("grain", "Pattern size", 0f, 1f, 0.4f, TrackHint.WIDTH).on(0, 2, 3, 4, 5, 6, 7, 9, 11), order(), n("seed", "Seed", 0, 99, 1, TrackHint.PLAIN)),
            listOf(ColorSpec("color", "Edge", 0xFF2A3A8C.toInt()), ColorSpec("color2", "Second color", 0xFF7FA8FF.toInt())),
            description = "The letters appear as ink, fire, frost, sand or paint and vanish the same way.",
        ),
        EffectSpec(
            EffectType.TEXT_FILL, "Letter fill", EffectGroup.TEXT,
            listOf(
                ch("kind", "Filled with", FILLS), f("amount", "Strength", 0f, 1f, 0.6f), n("speed", "Speed", 0, 8, 1),
                f("size", "Pattern size", 0f, 1f, 0.4f, TrackHint.WIDTH).on(0, 1, 2, 3, 4, 5, 6, 8, 9), n("seed", "Seed", 0, 99, 1, TrackHint.PLAIN).on(2, 3, 5, 6, 7, 9),
            ),
            listOf(ColorSpec("color", "First color", 0xFFE8202A.toInt()), ColorSpec("color2", "Second color", 0xFFFFFFFF.toInt())),
            description = "A moving material inside the letters: candy stripes, chrome, lava, stars, water, foil.",
        ),
        EffectSpec(
            EffectType.TEXT_EXTRAS, "Letter lights & props", EffectGroup.TEXT,
            listOf(
                ch("kind", "Adds", EXTRAS), f("amount", "Strength", 0f, 1f, 0.6f), n("speed", "Times / loop", 1, 8, 2),
                f("size", "Size", 0f, 1f, 0.4f, TrackHint.WIDTH), n("seed", "Seed", 0, 99, 1, TrackHint.PLAIN).on(0),
            ),
            listOf(ColorSpec("color", "Color", 0xFF7FD8FF.toInt()), ColorSpec("color2", "Second color", 0xFFFFFFFF.toInt())),
            description = "Something added to the letters: sparks between them, a chasing shadow, bulbs, a bouncing ball, a reflection.",
        ),
    )
}
