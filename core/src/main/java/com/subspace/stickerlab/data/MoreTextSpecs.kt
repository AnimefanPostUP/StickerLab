package com.subspace.stickerlab.data

/** The text effects added after the first set (letters of a Text element, see [EffectType.isText]). */
object MoreTextSpecs {
    private fun f(key: String, label: String, min: Float, max: Float, def: Float, track: TrackHint = TrackHint.PLAIN, format: String? = null) =
        ParamSpec(key, label, min, max, def, ParamKind.FLOAT, track = track, format = format)

    private fun n(key: String, label: String, min: Int, max: Int, def: Int, track: TrackHint = TrackHint.SPEED) =
        ParamSpec(key, label, min.toFloat(), max.toFloat(), def.toFloat(), ParamKind.INT, track = track, format = "%.0f")

    private fun ch(key: String, label: String, def: Int, vararg options: String) =
        ParamSpec(key, label, 0f, (options.size - 1).toFloat(), def.toFloat(), ParamKind.CHOICE, options.toList())

    private fun b(key: String, label: String, def: Boolean) = ParamSpec(key, label, 0f, 1f, if (def) 1f else 0f, ParamKind.BOOL)

    private fun col(key: String, label: String, def: Long) = ColorSpec(key, label, def.toInt())

    private fun repeats(def: Int = 1) = n("speed", "Repeats", 1, 4, def)
    private fun delay(def: Float = 0.5f) = f("spread", "Letter delay", 0f, 1f, def, TrackHint.WIDTH)
    private fun hold(def: Float = 0.4f) = f("hold", "Hold", 0f, 0.9f, def, TrackHint.WIDTH)
    private fun angle(key: String, label: String, def: Float) = f(key, label, -180f, 180f, def, TrackHint.ANGLE, "%.0f°")
    private fun order() = ch("order", "Order", 0, "Left → right", "Right → left", "Center out", "Random")

    val specs: List<EffectSpec> = listOf(
        EffectSpec(
            EffectType.TEXT_SCRAMBLE, "Scramble / decode", EffectGroup.TEXT,
            listOf(repeats(), delay(), hold(), ch("chars", "Random characters", 0, "Letters & digits", "Symbols", "Binary", "Katakana-like"), order()),
            listOf(col("color", "Random characters (alpha 0 = text color)", 0x00000000)),
            description = "Random characters settle into the text, letter by letter.",
        ),
        EffectSpec(
            EffectType.TEXT_GLITCH, "Glitch letters", EffectGroup.TEXT,
            listOf(f("amount", "Glitch", 0f, 1f, 0.5f, TrackHint.NOISE), n("speed", "Rate", 1, 24, 8), f("split", "Color split", 0f, 1f, 0.5f), n("seed", "Seed", 0, 99, 0, TrackHint.PLAIN)),
            listOf(col("a", "Split color 1", 0xFFFF1E3C), col("b", "Split color 2", 0xFF1EE6FF)),
            description = "Letters jump, slice and split into colors.",
        ),
        EffectSpec(
            EffectType.TEXT_NEON, "Neon tube", EffectGroup.TEXT,
            listOf(f("glow", "Glow", 0f, 1f, 0.7f), repeats(), delay(0.6f), f("flicker", "Flicker", 0f, 1f, 0.4f, TrackHint.STROBE), b("tube", "Hollow tube", true), order()),
            listOf(col("color", "Neon color", 0xFFFF3DCB), col("off", "Unlit tube", 0xFF333333)),
            description = "Glowing neon tubes switching on letter by letter, with flicker.",
        ),
        EffectSpec(
            EffectType.TEXT_EXTRUDE, "3D letters", EffectGroup.TEXT,
            listOf(f("depth", "Depth", 0f, 1f, 0.4f, TrackHint.WIDTH), f("angle", "Direction", -180f, 180f, 45f, TrackHint.ANGLE, "%.0f°"), n("speed", "Swings / loop", 0, 4, 0)),
            listOf(col("side", "Side color", 0xFF5A2D82), col("far", "Far end of the side (alpha 0 = shaded)", 0x00000000)),
            description = "Letters with a solid 3D side.",
        ),
        EffectSpec(
            EffectType.TEXT_ARC, "Text on an arc", EffectGroup.TEXT,
            listOf(f("amount", "Bend", -1f, 1f, 0.5f), n("speed", "Turns / loop (circle)", -4, 4, 0), b("circle", "Full circle", false), ParamSpec("phase", "Start position", -180f, 180f, 0f, ParamKind.FLOAT, track = TrackHint.ANGLE, format = "%.0f°", visible = { k -> k("circle") > 0.5f })),
            description = "Letters bent along an arc or a whole circle (which can turn).",
        ),
        EffectSpec(
            EffectType.TEXT_MARQUEE, "Marquee / ticker", EffectGroup.TEXT,
            listOf(n("speed", "Passes / loop", -4, 4, 1), f("gap", "Gap", 0f, 1f, 0.3f, TrackHint.WIDTH), ch("dir", "Scrolls", 0, "Sideways", "Up (credits)")),
            description = "The text scrolls through and comes round again.",
        ),
        EffectSpec(
            EffectType.TEXT_COUNTER, "Counter", EffectGroup.TEXT,
            listOf(f("from", "From", -9999f, 9999f, 0f, TrackHint.PLAIN, "%.0f"), f("to", "To", -9999f, 99999f, 0f, TrackHint.PLAIN, "%.0f"), repeats(), hold(0.3f), b("ease", "Slows down at the end", true), b("zeros", "Leading zeros", false)),
            description = "Every number in the text counts from one value to another (the text's number is the end value if From = To).",
        ),
        EffectSpec(
            EffectType.TEXT_KARAOKE, "Karaoke fill", EffectGroup.TEXT,
            listOf(repeats(), hold(0.2f), b("smooth", "Smooth within a letter", true), f("lift", "Sung letter hops", 0f, 1f, 0f, TrackHint.HEIGHT), order()),
            listOf(col("fill", "Sung color", 0xFF3DD9FF)),
            description = "A color sweeps through the words as they are sung.",
        ),
        EffectSpec(
            EffectType.TEXT_WORDS, "Word by word", EffectGroup.TEXT,
            listOf(repeats(), hold(0.3f), ch("style", "Each word", 0, "Pops in", "Fades in", "Drops in", "Slides in", "Spins in", "Rises"), b("out", "Words leave again", true)),
            description = "The text shows up one word at a time.",
        ),
        EffectSpec(
            EffectType.TEXT_FLY_IN, "Fly in", EffectGroup.TEXT,
            listOf(repeats(), delay(), hold(), f("amount", "Zoom", 0f, 1f, 0.7f, TrackHint.WIDTH), order(), ch("start", "Starts", 0, "Close (big)", "Far (small)"), f("twist", "Spin on the way", -1f, 1f, 0f, TrackHint.ANGLE)),
            description = "Letters zoom in from the camera and land.",
        ),
        EffectSpec(
            EffectType.TEXT_SLIDE_IN, "Slide in", EffectGroup.TEXT,
            listOf(repeats(), delay(), hold(), f("angle", "From", -180f, 180f, 180f, TrackHint.ANGLE, "%.0f°"), f("amount", "Distance", 0f, 1f, 0.6f, TrackHint.WIDTH), order(), f("twist", "Roll on the way", -1f, 1f, 0f, TrackHint.ANGLE)),
            description = "Letters slide in from one side, one after another.",
        ),
        EffectSpec(
            EffectType.TEXT_BLUR_IN, "Blur in", EffectGroup.TEXT,
            listOf(repeats(), delay(), hold(), f("amount", "Blur", 0f, 1f, 0.6f, TrackHint.SOFTNESS), order(), f("drift", "Drifts from below / above", -1f, 1f, 0f, TrackHint.HEIGHT)),
            description = "Letters come into focus one after another.",
        ),
        EffectSpec(
            EffectType.TEXT_MELT, "Melting letters", EffectGroup.TEXT,
            listOf(f("amount", "Melt", 0f, 1f, 0.6f, TrackHint.HEIGHT), n("speed", "Melts / loop", 1, 4, 1), delay(0.3f), f("drips", "Drips", 0f, 1f, 0.5f)),
            listOf(col("drip", "Drip color (alpha 0 = letter color)", 0x00000000)),
            description = "Letters sag and drip down, then pop back.",
        ),
        EffectSpec(
            EffectType.TEXT_JELLY, "Jelly letters", EffectGroup.TEXT,
            listOf(f("amount", "Wobble", 0f, 1f, 0.5f), n("speed", "Wobbles / loop", 1, 8, 2), delay(0.4f), f("tilt", "Tilt", 0f, 3f, 1f, TrackHint.ANGLE)),
            description = "Letters squash and wobble like jelly.",
        ),
        EffectSpec(
            EffectType.TEXT_WRITE, "Handwriting", EffectGroup.TEXT,
            listOf(repeats(), hold(0.4f), f("fill", "Fill after the outline", 0f, 1f, 1f), b("erase", "Erase again", false), f("weight", "Pen width", 0.1f, 1f, 0.5f, TrackHint.WIDTH), order()),
            listOf(col("pen", "Pen color (alpha 0 = text color)", 0x00000000)),
            description = "Each letter's stroke is drawn, as if written, then filled.",
        ),
        EffectSpec(
            EffectType.TEXT_CHASE, "Chase lights", EffectGroup.TEXT,
            listOf(n("speed", "Runs / loop", -8, 8, 2), f("width", "Lit letters", 0f, 1f, 0.2f, TrackHint.WIDTH), f("dim", "Dim letters", 0f, 1f, 0.35f, TrackHint.OPACITY), n("lights", "Lights", 1, 6, 1, TrackHint.PLAIN), order()),
            listOf(col("color", "Light color", 0xFFFFE14D)),
            description = "A flash of color running along the letters, like marquee bulbs.",
        ),
        EffectSpec(
            EffectType.TEXT_DOCK, "Dock magnify", EffectGroup.TEXT,
            listOf(f("amount", "Grow", 0f, 1f, 0.6f, TrackHint.WIDTH), n("speed", "Passes / loop", -4, 4, 1), f("width", "Width", 0f, 1f, 0.3f, TrackHint.WIDTH)),
            listOf(col("color", "Color of the big letters (alpha 0 = none)", 0x00000000)),
            description = "A wave of growing letters passes along the text.",
        ),
        EffectSpec(
            EffectType.TEXT_FLAP, "Split-flap board", EffectGroup.TEXT,
            listOf(repeats(), delay(0.5f), hold(0.4f), n("flips", "Flips per letter", 2, 20, 8, TrackHint.PLAIN), ch("set", "Flips through", 0, "Letters & digits", "Digits", "Binary", "Symbols"), order()),
            description = "Letters flip through characters until each lands on its own.",
        ),
        EffectSpec(
            EffectType.TEXT_RAIN, "Letter rain", EffectGroup.TEXT,
            listOf(repeats(), f("amount", "Fall height", 0f, 1f, 0.7f, TrackHint.HEIGHT), f("pile", "Pile up", 0f, 1f, 0.5f), hold(0.3f), ch("from", "Falls", 0, "Down from above", "Up from below")),
            description = "Letters rain down from above in a random order and land in place, then fall away.",
        ),
        EffectSpec(
            EffectType.TEXT_TRACKING, "Tracking breathe", EffectGroup.TEXT,
            listOf(f("amount", "Spacing", -1f, 1f, 0.5f, TrackHint.WIDTH), n("speed", "Breaths / loop", 1, 8, 1), f("lines", "Line spacing", -1f, 1f, 0f, TrackHint.HEIGHT), ch("align", "Stays put", 0, "The middle", "The left end", "The right end")),
            description = "The space between the letters grows and shrinks.",
        ),
        EffectSpec(
            EffectType.TEXT_RANSOM, "Ransom note", EffectGroup.TEXT,
            listOf(f("tilt", "Tilt", 0f, 1f, 0.5f, TrackHint.ANGLE), f("size", "Size jumble", 0f, 1f, 0.4f, TrackHint.WIDTH), b("backs", "Paper backs", true), n("speed", "Shuffles / loop", 0, 8, 0), n("seed", "Seed", 0, 99, 1, TrackHint.PLAIN), ch("palette", "Paper", 0, "Magazines", "Newsprint", "Candy")),
            description = "Every letter its own color, size, tilt and paper scrap, like cut from magazines.",
        ),
        EffectSpec(
            EffectType.TEXT_SPARKLE, "Sparkling letters", EffectGroup.TEXT,
            listOf(n("count", "Sparkles", 1, 12, 4, TrackHint.PLAIN), n("speed", "Twinkles / loop", 1, 8, 2), f("size", "Size", 0f, 1f, 0.4f, TrackHint.WIDTH), n("seed", "Seed", 0, 99, 1, TrackHint.PLAIN), ch("shape", "Shape", 0, "Glint", "Star", "Dot", "Heart", "Diamond", "Ring"), b("rainbow", "Rainbow colors", false)),
            listOf(col("color", "Sparkle color", 0xFFFFFFFF)),
            description = "Glints twinkling on random letters.",
        ),
    )
}
