package com.subspace.stickerlab.data

/**
 * New options of effects that already existed. Every default leaves the effect as it was, so
 * saved projects look the same; the renderer ([com.subspace.stickerlab.anim.drawAdded]) takes
 * over only when one of them is changed.
 */
object AddedSpecs {
    private fun f(key: String, label: String, min: Float, max: Float, def: Float, track: TrackHint = TrackHint.PLAIN, format: String? = null) =
        ParamSpec(key, label, min, max, def, ParamKind.FLOAT, track = track, format = format)

    private fun ch(key: String, label: String, def: Int, vararg options: String) =
        ParamSpec(key, label, 0f, (options.size - 1).toFloat(), def.toFloat(), ParamKind.CHOICE, options.toList())

    private fun b(key: String, label: String, def: Boolean) = ParamSpec(key, label, 0f, 1f, if (def) 1f else 0f, ParamKind.BOOL)

    /** The letter order choice of the text effects that go letter by letter. */
    val ORDER = ch("order", "Letter order", 0, "Left → right", "Right → left", "Center out", "Random")

    private val params: Map<ModType, List<ParamSpec>> = mapOf(
        ModType.ADJUST to listOf(
            f("exposure", "Exposure", -2f, 2f, 0f, TrackHint.EXPOSURE, "%.1f EV"),
            f("temperature", "Temperature", -1f, 1f, 0f),
            f("tint", "Tint (green ↔ magenta)", -1f, 1f, 0f),
            f("vibrance", "Vibrance", -1f, 1f, 0f, TrackHint.SATURATION),
            f("gamma", "Gamma", -1f, 1f, 0f, TrackHint.CONTRAST),
        ),
        ModType.STROBE to listOf(b("random", "Random rhythm", false), n0("seed", "Rhythm seed")),
        ModType.THRESHOLD to listOf(b("dither", "Dither", false)),
        ModType.GLOW to listOf(b("rainbow", "Rainbow cycle", false), f("flicker", "Flicker", 0f, 1f, 0f, TrackHint.STROBE)),
        ModType.OUTLINE to listOf(
            ch("style", "Style", 0, "Solid", "Marching ants", "Rainbow", "Sketchy"),
            f("dash", "Dash length", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f").copy(visible = { k -> Math.round(k("style")) == 1 }),
        ),
        ModType.SHADOW to listOf(ch("style", "Shadow", 0, "Drop", "On the ground")),
        ModType.SCANLINES to listOf(f("band", "Rolling bright band", 0f, 1f, 0f, TrackHint.OPACITY)),
        ModType.PIXELATE to listOf(ch("shape", "Cells", 0, "Squares", "Hexagons", "Circles", "Diamonds"), f("gap", "Gaps", 0f, 1f, 0f, TrackHint.WIDTH)),
        ModType.RGB_SPLIT to listOf(ch("mode", "Split", 0, "In one direction", "From the center (lens)")),
        ModType.BLUR to listOf(
            ch("kind", "Kind", 0, "Normal", "Spin", "Tilt-shift band"),
            f("band", "Sharp band width", 0.02f, 0.4f, 0.12f, TrackHint.HEIGHT).copy(visible = { k -> Math.round(k("kind")) == 2 }),
            f("bandTurn", "Band angle", -90f, 90f, 0f, TrackHint.ANGLE, "%.0f°").copy(visible = { k -> Math.round(k("kind")) == 2 }),
        ),
        ModType.SPARKLES to listOf(
            ch("shape", "Shape", 0, "Star", "Dot", "Heart", "Diamond", "Plus", "Four-point", "Ring", "Flower", "Moon", "Snowflake", "Triangle"),
            b("rainbow", "Rainbow colors", false), f("turn", "Turn", 0f, 1f, 0f, TrackHint.ANGLE),
        ),
        ModType.HEARTS to listOf(ch("symbol", "Symbol", 0, "Heart", "Star", "Note", "Bubble", "Circle", "Flower", "Diamond", "Snowflake", "Sparkle", "Paw", "Moon"), b("pop", "Pop at the top", false)),
        ModType.JPEG to listOf(b("worse", "Gets worse over the loop", false)),
        ModType.TEXT_JUMP to listOf(ORDER),
        ModType.TEXT_POP to listOf(ORDER),
        ModType.TEXT_FADE to listOf(ORDER),
        ModType.TEXT_SPIN to listOf(ORDER),
        ModType.TEXT_DROP to listOf(ORDER),
        ModType.TEXT_TYPE to listOf(ch("cursorStyle", "Cursor", 0, "Bar", "Underscore", "Block"), b("words", "Word by word", false)),
    )

    private fun n0(key: String, label: String) = ParamSpec(key, label, 0f, 99f, 0f, ParamKind.INT, format = "%.0f")

    private val colors: Map<ModType, List<ColorSpec>> = mapOf(
        ModType.STROBE to listOf(ColorSpec("color", "Flash color (alpha 0 = white)", 0x00FFFFFF)),
    )

    fun extend(s: ModSpec): ModSpec {
        val p = params[s.type]; val c = colors[s.type]
        if (p == null && c == null) return s
        return s.copy(params = s.params + (p ?: emptyList()), colors = s.colors + (c ?: emptyList()))
    }
}
