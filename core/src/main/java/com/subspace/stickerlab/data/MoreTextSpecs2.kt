package com.subspace.stickerlab.data

/** The third set of text effects ([com.subspace.stickerlab.anim.TextFxMore2]). */
object MoreTextSpecs2 {
    private fun f(key: String, label: String, min: Float, max: Float, def: Float, track: TrackHint = TrackHint.PLAIN, format: String? = null) =
        ParamSpec(key, label, min, max, def, ParamKind.FLOAT, track = track, format = format)

    private fun n(key: String, label: String, min: Int, max: Int, def: Int, track: TrackHint = TrackHint.SPEED) =
        ParamSpec(key, label, min.toFloat(), max.toFloat(), def.toFloat(), ParamKind.INT, track = track, format = "%.0f")

    private fun ch(key: String, label: String, def: Int, vararg options: String) =
        ParamSpec(key, label, 0f, (options.size - 1).toFloat(), def.toFloat(), ParamKind.CHOICE, options.toList())

    private fun b(key: String, label: String, def: Boolean) = ParamSpec(key, label, 0f, 1f, if (def) 1f else 0f, ParamKind.BOOL)

    private fun col(key: String, label: String, def: Long) = ColorSpec(key, label, def.toInt())

    private fun amt(label: String, def: Float = 0.5f, track: TrackHint = TrackHint.PLAIN) = f("amount", label, 0f, 1f, def, track)
    private fun loops(label: String, def: Int = 1, max: Int = 8) = n("speed", label, 1, max, def)
    private fun repeats(def: Int = 1) = n("speed", "Repeats", 1, 4, def)
    private fun delay(def: Float = 0.5f) = f("spread", "Letter delay", 0f, 1f, def, TrackHint.WIDTH)
    private fun hold(def: Float = 0.4f) = f("hold", "Hold", 0f, 0.9f, def, TrackHint.WIDTH)
    private fun order() = ch("order", "Order", 0, "Left → right", "Right → left", "Center out", "Random")
    private fun length() = f("length", "Wave length", 0f, 1f, 0.3f, TrackHint.WIDTH)
    private fun seed() = n("seed", "Seed", 0, 99, 1, TrackHint.PLAIN)
    private fun seed0() = n("seed", "Seed", 0, 99, 0, TrackHint.PLAIN)
    private fun reverse(label: String = "Runs the other way") = b("reverse", label, false)
    private fun wind() = f("wind", "Wind", -1f, 1f, 0f, TrackHint.WIDTH)
    private fun round() = f("round", "Round corners", 0f, 1f, 0f, TrackHint.WIDTH)
    private fun sat(def: Float) = f("saturation", "Saturation", 0f, 1f, def, TrackHint.SATURATION)

    /** Come in, hold, leave: the settings they share (and [extra] of their own). */
    private fun entry(type: EffectType, label: String, amount: String, description: String, vararg extra: ParamSpec, def: Float = 0.5f) =
        EffectSpec(type, label, EffectGroup.TEXT, listOf(amt(amount, def, TrackHint.WIDTH), repeats(), delay(), hold()) + extra.toList() + order(), description = description)

    private fun spec(type: EffectType, label: String, params: List<ParamSpec>, description: String, colors: List<ColorSpec> = emptyList()) =
        EffectSpec(type, label, EffectGroup.TEXT, params, colors, description = description)

    val specs: List<EffectSpec> = listOf(
        // ---- moving loops ----
        spec(EffectType.TEXT_BOUNCE_ROW, "Bouncing row", listOf(amt("Height", 0.5f, TrackHint.HEIGHT), loops("Bounces / loop", 2), length(), reverse()), "The letters bounce one after another like balls in a row."),
        spec(EffectType.TEXT_TILT_WAVE, "Tilt wave", listOf(amt("Tilt", 0.5f, TrackHint.ANGLE), loops("Waves / loop"), length(), reverse()), "A wave of tilting runs through the letters."),
        spec(EffectType.TEXT_SIZE_WAVE, "Size wave", listOf(amt("Size change", 0.4f, TrackHint.WIDTH), loops("Waves / loop"), length(), reverse(), ch("axis", "Changes", 0, "Both", "Height only", "Width only")), "Letters grow and shrink in a wave."),
        spec(EffectType.TEXT_HANG, "Hanging letters", listOf(amt("Swing", 0.5f, TrackHint.ANGLE), loops("Swings / loop"), delay(0.5f), reverse("Hangs upside down")), "Every letter hangs from its top and swings, like a garland."),
        spec(EffectType.TEXT_BOIL, "Boiling (hand-drawn)", listOf(amt("Wobble", 0.4f, TrackHint.NOISE), n("speed", "Redraws / loop", 2, 24, 12), seed0()), "The letters jitter a little every few frames, like a hand-drawn animation."),
        spec(EffectType.TEXT_SWAY, "Seaweed sway", listOf(amt("Sway", 0.5f, TrackHint.WIDTH), loops("Sways / loop"), f("spread", "Letter delay", 0f, 2f, 0.5f, TrackHint.WIDTH)), "Letters sway side to side under water."),
        spec(EffectType.TEXT_CIRCLE, "Circling letters", listOf(amt("Circle size", 0.5f, TrackHint.WIDTH), loops("Circles / loop"), delay(0.5f), reverse("Circles the other way"), f("flat", "Flatten", 0f, 1f, 0f, TrackHint.HEIGHT)), "Every letter runs around a small circle."),
        spec(EffectType.TEXT_DOMINO, "Dominoes", listOf(amt("Tip over", 0.8f, TrackHint.ANGLE), loops("Falls / loop", 1, 4), order(), reverse("Tip backwards")), "The letters tip over one after another and stand up again."),
        spec(EffectType.TEXT_SPOTLIGHT, "Spotlight", listOf(amt("Dim the rest", 0.7f, TrackHint.OPACITY), loops("Passes / loop", 1, 4), f("width", "Light width", 0f, 1f, 0.3f, TrackHint.WIDTH), order()), "A spotlight runs along the text: the lit letter grows, the others dim.", listOf(col("color", "Light color (alpha 0 = none)", 0x00000000))),
        spec(EffectType.TEXT_FLIPPING, "Flipping letters", listOf(loops("Flips / loop", 1, 4), delay(0.5f), ch("axis", "Turns", 0, "Side to side", "Top over bottom")), "Letters turn around like cards, one after another."),
        spec(EffectType.TEXT_DIZZY, "Dizzy letters", listOf(amt("Dizziness", 0.5f, TrackHint.WIDTH), loops("Circles / loop"), f("spread", "Letter delay", 0f, 2f, 0.8f, TrackHint.WIDTH), reverse("Circles the other way")), "Letters stagger around in little circles."),
        spec(EffectType.TEXT_BUBBLES, "Bubble letters", listOf(amt("Float", 0.5f, TrackHint.HEIGHT), loops("Bobs / loop"), f("glow", "Soap glow", 0f, 1f, 0.3f)), "Letters float and wobble like soap bubbles.", listOf(col("color", "Glow color", 0xFFFFFFFF))),
        spec(EffectType.TEXT_WORM, "Worm", listOf(amt("Wave height", 0.5f, TrackHint.HEIGHT), loops("Crawls / loop"), length(), reverse()), "The text crawls like a worm: the letters follow a moving wave and turn with it."),
        spec(EffectType.TEXT_DANCE, "Dancing letters", listOf(amt("Hop", 0.4f, TrackHint.HEIGHT), loops("Bars (4 beats)", 1, 4), f("tilt", "Tilt", 0f, 1f, 0.5f, TrackHint.ANGLE), f("step", "Side steps", 0f, 1f, 0f, TrackHint.WIDTH), f("squash", "Bends the knees", 0f, 1f, 0f, TrackHint.HEIGHT)), "Every other letter hops on the beat, leaning left and right."),
        spec(EffectType.TEXT_POPCORN, "Popcorn letters", listOf(amt("Pop", 0.5f, TrackHint.HEIGHT), loops("Pops / loop", 1, 6), seed(), f("spin", "Tumble", 0f, 9f, 1f, TrackHint.ANGLE, "×%.1f"), f("grow", "Swells", 0f, 4f, 1f, TrackHint.WIDTH, "×%.1f")), "Each letter pops up at its own random moment."),
        spec(EffectType.TEXT_SHUFFLE, "Shuffle", listOf(amt("Lift", 0.4f, TrackHint.HEIGHT), loops("Shuffles / loop", 1, 4), seed(), n("spin", "Turns on the way", -3, 3, 0, TrackHint.ANGLE), f("shrink", "Smaller on the way", 0f, 0.9f, 0f, TrackHint.WIDTH)), "The letters swap places and go back."),
        spec(EffectType.TEXT_EXPLODE, "Explode & return", listOf(amt("Blast", 0.5f, TrackHint.WIDTH), loops("Blasts / loop", 1, 4), f("spin", "Tumble", 0f, 3f, 1f, TrackHint.ANGLE), seed0()), "The letters burst apart from the middle, hang, and fly back."),
        spec(EffectType.TEXT_TURN, "Turning sign", listOf(loops("Turns / loop", 1, 4), b("back", "Darker back side", true), ch("axis", "Turns", 0, "Side to side", "Top over bottom")), "The whole text turns around like a sign on a pole."),
        spec(
            EffectType.TEXT_PRESS, "Push button", listOf(amt("Depth", 0.5f, TrackHint.WIDTH), loops("Presses / loop", 2), f("angle", "Side direction", -180f, 180f, 60f, TrackHint.ANGLE, "%.0f°"), f("stay", "Stays down", 0f, 1f, 0f, TrackHint.WIDTH)),
            "3D letters pressed down like a button and popping back.", listOf(col("side", "Side color", 0xFF7A2E9E), col("lit", "Color when pressed (alpha 0 = same)", 0x00FFE066)),
        ),
        spec(EffectType.TEXT_TV_OFF, "TV switch-off", listOf(amt("Flash", 0.6f, TrackHint.OPACITY), loops("Switch-offs / loop", 1, 4)), "The text squashes into a line and a dot like an old TV, then comes back.", listOf(col("color", "Flash color", 0xFFFFFFFF))),
        spec(EffectType.TEXT_SCANLINE, "Scan bar", listOf(amt("Glitch", 0.6f, TrackHint.NOISE), loops("Scans / loop", 1, 6), f("width", "Bar width", 0f, 1f, 0.3f, TrackHint.WIDTH), reverse()), "A glitchy bar sweeps over the text, slicing the letters it passes."),
        // ---- colors and looks ----
        EffectSpec(
            EffectType.TEXT_HIGHLIGHT, "Marker highlight", EffectGroup.TEXT,
            listOf(repeats(), delay(0.6f), hold(0.5f), order(), ch("style", "Mark", 0, "Box", "Underline", "Strike through", "Lower half"), round()),
            listOf(col("color", "Marker", 0xC8FFE14D)), description = "A highlighter marks the text letter by letter.",
        ),
        spec(
            EffectType.TEXT_TILES, "Letter tiles", listOf(amt("Tilt", 0.4f, TrackHint.ANGLE), loops("Flips / loop", 1, 4), order(), round()),
            "Every letter on a little game tile; the tiles flip one after another.", listOf(col("color", "Tile", 0xFFF3DDB0), col("ink", "Letters", 0xFF3A2A1A)),
        ),
        spec(EffectType.TEXT_BLOCKS, "Color blocks", listOf(amt("Color steps", 0.4f, TrackHint.HUE), loops("Color cycles / loop", 1, 4), round(), sat(0.75f)), "Each letter on its own colored block, the colors running along.", listOf(col("ink", "Letters", 0xFFFFFFFF))),
        spec(EffectType.TEXT_DISCO, "Disco letters", listOf(amt("Glow", 0.5f), n("speed", "Color changes / loop", 1, 24, 8), sat(0.8f)), "Every letter jumps to a new bright color on the beat."),
        spec(EffectType.TEXT_FIRE, "Fire letters", listOf(amt("Heat", 0.6f), loops("Flicker speed", 1, 4)), "Flickering yellow-to-red letters with an orange glow.", listOf(col("hot", "Bright flame", 0xFFFFE14D), col("cool", "Deep flame", 0xFFE8301A), col("glow", "Glow", 0xFFFF7A1A))),
        spec(
            EffectType.TEXT_ICE, "Frozen letters", listOf(amt("Frost", 0.6f), loops("Glints / loop", 2, 4), f("shiver", "Shiver", 0f, 1f, 0.3f, TrackHint.NOISE)),
            "Icy blue letters with a cold glow, glints and a shiver.", listOf(col("color", "Ice", 0xFFD6F4FF), col("glow", "Cold glow", 0xFF8FE3FF)),
        ),
        spec(EffectType.TEXT_GOLD, "Gold shine", listOf(amt("Depth", 0.5f, TrackHint.WIDTH), loops("Shines / loop", 1, 4), reverse("Shine comes from the right")), "Golden letters with a shine sweeping across.", listOf(col("color", "Gold", 0xFFF2B630))),
        spec(EffectType.TEXT_GLOW_PULSE, "Glow pulse", listOf(amt("Glow", 0.7f), loops("Pulses / loop", 2), delay(0.4f)), "A soft glow breathes through the letters.", listOf(col("color", "Glow", 0xFF4DD2FF), col("color2", "Second glow (alpha 0 = one color)", 0x00000000))),
        spec(EffectType.TEXT_NEON_RAINBOW, "Rainbow neon", listOf(amt("Glow", 0.7f), loops("Color cycles / loop", 1, 4), delay(0.4f), b("tube", "Hollow tube", true), sat(0.85f)), "Neon letters running through all colors."),
        spec(EffectType.TEXT_RAINBOW_WAVE, "Rainbow wave", listOf(amt("Wave height", 0.4f, TrackHint.HEIGHT), loops("Waves / loop"), length(), reverse()), "Rainbow colors riding on a wave through the letters."),
        EffectSpec(
            EffectType.TEXT_MATRIX, "Matrix decode", EffectGroup.TEXT, listOf(amt("Glow", 0.5f), repeats(), delay(0.6f), hold(0.4f), order(), ch("set", "Code characters", 0, "Katakana", "Binary", "Letters")),
            listOf(col("color", "Code color", 0xFF3BFF6B)), description = "Green code characters flicker and settle into the text.",
        ),
        spec(EffectType.TEXT_SLOT, "Slot machine", listOf(amt("Roll", 0.6f, TrackHint.HEIGHT), repeats(), order(), ch("set", "Reels show", 0, "Letters & signs", "Digits", "Cards & sevens")), "The letters roll like slot machine reels and stop one by one."),
        spec(EffectType.TEXT_MOCKING, "mOcKiNg CaSe", listOf(amt("Bounce", 0.4f, TrackHint.NOISE), n("speed", "Changes / loop", 1, 24, 6), ch("pick", "Big letters", 0, "Random", "Every other one"), f("sizes", "Sizes differ", 0f, 1f, 0f, TrackHint.WIDTH)), "Letters jump between upper and lower case."),
        spec(EffectType.TEXT_LEET, "L33t speak", listOf(amt("Swapped letters", 0.6f), n("speed", "Changes / loop", 1, 24, 6), b("color", "Hacker green", false)), "Letters flicker into numbers: E → 3, A → 4, O → 0…", listOf(col("hack", "Hacker color", 0xFF3BFF6B))),
        spec(EffectType.TEXT_ANGRY, "Angry text", listOf(amt("Rage", 0.6f, TrackHint.NOISE), loops("Fits / loop", 1, 4), f("red", "Turns red", 0f, 1f, 0.8f)), "Shaking, swelling text that turns red with anger.", listOf(col("color", "Angry color", 0xFFE8202A))),
        spec(EffectType.TEXT_LOVE, "Love struck", listOf(amt("Heartbeat", 0.5f, TrackHint.WIDTH), loops("Beats / loop", 2), delay(0.4f)), "Pink letters beating like a heart.", listOf(col("color", "Color", 0xFFFF4F8B), col("color2", "Color at the beat (alpha 0 = same)", 0x00000000))),
        spec(EffectType.TEXT_SPOOKY, "Spooky", listOf(amt("Drift", 0.5f, TrackHint.WIDTH), loops("Drifts / loop", 1, 4), f("fade", "Fade in and out", 0f, 1f, 0.5f, TrackHint.OPACITY), f("glow", "Glow", 0f, 1f, 0f, TrackHint.SOFTNESS), f("tall", "Stretches", 0f, 1f, 0f, TrackHint.HEIGHT)), "Ghostly letters drifting and fading.", listOf(col("color", "Color", 0xFFB8FFD0), col("glowColor", "Glow color", 0xFF39FF9E))),
        spec(EffectType.TEXT_SLEEPY, "Sleepy letters", listOf(amt("Droop", 0.5f, TrackHint.ANGLE), loops("Dozes / loop", 1, 4), delay(0.5f), reverse("Droops to the other side")), "The letters slowly droop and snap awake again."),
        // ---- come in, hold, leave ----
        entry(EffectType.TEXT_SPIRAL_IN, "Spiral in", "Spiral size", "Letters spiral in from around, turning and growing.", f("coil", "Turns of the spiral", 0.5f, 4f, 1.5f, TrackHint.ANGLE), reverse("Spins the other way")),
        entry(EffectType.TEXT_SWING_IN, "Swing in", "Overshoot", "Letters swing down into place from their corner.", ch("corner", "Hangs from", 0, "Top left", "Top right", "Top middle")),
        entry(EffectType.TEXT_GROW_IN, "Grow in", "Overshoot", "Letters grow out of nothing with a springy overshoot.", ch("axis", "Grows", 0, "Every way", "Upwards", "Sideways")),
        entry(EffectType.TEXT_FLIP_IN, "Flip in", "Shade", "Letters flip open like cards.", ch("axis", "Flip", 0, "Top to bottom", "Side to side"), ch("hinge", "Hinge", 0, "In the middle", "At the top / left", "At the bottom / right"), f("tilt", "Tilt", -1f, 1f, 0f, TrackHint.ANGLE)),
        entry(EffectType.TEXT_ROLL_IN, "Roll in", "Distance", "Letters roll in like wheels.", ch("from", "From", 0, "Left", "Right", "Above", "Below")),
        entry(EffectType.TEXT_BOUNCE_IN, "Bounce in", "Height", "Letters drop in and bounce to a stop.", ch("from", "From", 0, "Above", "Below")),
        entry(EffectType.TEXT_ELASTIC_IN, "Elastic in", "Distance", "Letters snap in on a rubber band.", ch("from", "From", 0, "Left", "Right", "Both sides", "Above", "Below")),
        entry(EffectType.TEXT_STOMP_IN, "Stomp in", "Height", "Letters fall in and squash as they land.", ch("from", "From", 0, "Above", "Below")),
        entry(EffectType.TEXT_ORBIT, "Orbit & land", "Orbit size", "Letters circle around the text and land in their places.", f("flat", "Orbit height", 0f, 1f, 0.45f, TrackHint.HEIGHT), reverse("Orbits the other way")),
        entry(EffectType.TEXT_FALL_APART, "Fall apart", "Fall", "The text falls to pieces, letters tumbling down, and comes back.", wind()),
        entry(EffectType.TEXT_FLOAT_AWAY, "Float away", "Rise", "Letters float up and fade away like smoke, and return.", wind()),
    )
}
