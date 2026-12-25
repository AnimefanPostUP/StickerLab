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
        ModType.STROBE to listOf(b("random", "Random rhythm", false), n0("seed", "Rhythm seed"), f("length", "Flash length", 0.2f, 1.8f, 1f, TrackHint.WIDTH, "×%.1f"), ch("flash", "Flash", 0, "Soft", "Hard on / off")),
        ModType.THRESHOLD to listOf(
            b("dither", "Dither", false), ch("by", "Looks at", 0, "Brightness", "Red", "Green", "Blue"),
            f("band", "Middle band", 0.05f, 0.8f, 0.3f, TrackHint.WIDTH),
        ),
        ModType.HUE_CYCLE to listOf(
            f("offset", "Start color", -180f, 180f, 0f, TrackHint.HUE, "%.0f°"),
            ch("way", "Goes", 0, "All the way round", "Back and forth"),
            f("range", "How far", 5f, 180f, 60f, TrackHint.HUE, "%.0f°").copy(visible = { k -> Math.round(k("way")) == 1 }),
        ),
        ModType.INVERT_FLASH to listOf(
            f("share", "Time inverted", 0.05f, 0.95f, 0.5f, TrackHint.STROBE),
            ch("kind", "Inverts", 0, "All colors", "Only light and dark (keeps the hues)"),
        ),
        ModType.PATTERN to listOf(f("turn", "Turn the pattern", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°"), f("stretch", "Stretch", 0.2f, 5f, 1f, TrackHint.WIDTH, "×%.1f")) + ShapePicks.dots { k -> Math.round(k("pattern")) == Pattern.DOTS.ordinal } + ShapePicks.lines { k -> Math.round(k("pattern")) == Pattern.STRIPES.ordinal },
        ModType.POSTERIZE to listOf(
            f("bias", "Darker ↔ lighter steps", -1f, 1f, 0f, TrackHint.EXPOSURE),
            ch("by", "Steps in", 0, "Every color", "Brightness (keeps the hues)"),
        ),
        ModType.GRADIENT_MAP to listOf(f("midAt", "Middle color at", 0.05f, 0.95f, 0.5f, TrackHint.EXPOSURE), n("repeats", "Repeats", 1, 8, 1)),
        ModType.WAVE to listOf(ch("shape", "Wave shape", 0, "Smooth", "Zigzag", "Sharp crests"), ch("fix", "Held at", 0, "Nowhere", "Left (flag)", "Right", "Top", "Bottom")),
        ModType.DEEP_FRY to listOf(f("warm", "Orange cast", 0f, 3f, 1f, TrackHint.HUE, "×%.1f"), f("steps", "Color steps", 0.3f, 3f, 1f, TrackHint.PLAIN, "×%.1f")),
        ModType.VAPORWAVE to listOf(ch("palette", "Colors", 0, "Vaporwave", "Sunset", "Mint", "Neon night", "Peach"), n("spacing", "Scanline spacing", 1, 8, 1)),
        ModType.MIRROR to listOf(
            f("gap", "Gap", 0f, 1f, 0f, TrackHint.WIDTH), f("fade", "Mirrored part's strength", 0f, 1f, 1f, TrackHint.OPACITY),
            f("squash", "Mirrored part's length", 0.2f, 2f, 1f, TrackHint.HEIGHT, "×%.2f"),
        ),
        ModType.KALEIDOSCOPE to listOf(f("shift", "Move the picture sideways", -1f, 1f, 0f, TrackHint.WIDTH), f("shiftY", "Move the picture up / down", -1f, 1f, 0f, TrackHint.HEIGHT)),
        ModType.NOISE to listOf(f("stretch", "Stretched grain", 1f, 20f, 1f, TrackHint.WIDTH, "×%.1f"), f("angle", "Stretch angle", -90f, 90f, 0f, TrackHint.ANGLE, "%.0f°").copy(visible = { k -> k("stretch") != 1f })),
        ModType.GLARE to listOf(n("rays", "Star rays", 1, 9, 4).copy(visible = { k -> Math.round(k("mode")) == 3 }), f("core", "Glow around the lights", 0f, 4f, 1f, TrackHint.SOFTNESS, "×%.1f").copy(visible = { k -> Math.round(k("mode")) != 0 })),
        ModType.PHOTO_FILTER to listOf(f("contrast", "Contrast", -1f, 1f, 0f, TrackHint.CONTRAST), f("fade", "Faded blacks", 0f, 1f, 0f, TrackHint.EXPOSURE)),
        ModType.LED to listOf(f("bright", "Brightness", 0.2f, 3f, 1f, TrackHint.EXPOSURE, "×%.1f")),
        ModType.SCREEN to listOf(
            f("glow", "Glow", 0f, 2.5f, 1f, TrackHint.SOFTNESS, "×%.1f").copy(visible = { k -> Math.round(k("kind")) != 0 }),
            f("corners", "Dark corners", 0f, 1f, 0f, TrackHint.EXPOSURE), f("bar", "Rolling bar", 0f, 4f, 1f, TrackHint.HEIGHT, "×%.1f").copy(visible = { k -> k("speed") != 0f }),
        ),
        ModType.FUZZ to listOf(f("grain", "Static size", 0.4f, 8f, 1f, TrackHint.WIDTH, "×%.1f").copy(visible = { k -> Math.round(k("mode")) == 2 })),
        ModType.FISHEYE to listOf(f("least", "Bulge between the pulses", -1f, 1f, 0f, TrackHint.WIDTH, "%+.2f").copy(visible = { k -> k("speed") != 0f })),
        ModType.TWIRL to listOf(f("base", "Always twisted by", -720f, 720f, 0f, TrackHint.ANGLE, "%.0f°").copy(visible = { k -> k("speed") != 0f })),
        ModType.RIPPLE to listOf(f("phase", "Rings start at", 0f, 1f, 0f, TrackHint.PLAIN)),
        ModType.INFINITE_ZOOM to listOf(f("size", "Size", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("dim", "Smaller ones fade", 0f, 1f, 0f, TrackHint.OPACITY)),
        // ---- stylize and the others of the second set
        ModType.HALFTONE to listOf(f("gain", "Dot size", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), b("flip", "Ink on the light parts", false).copy(visible = { k -> Math.round(k("kind")) != 2 })) + ShapePicks.lines { k -> Math.round(k("kind")) in listOf(1, 11, 12) },
        ModType.DITHER to listOf(f("strength", "Dither strength", 0f, 2f, 1f, TrackHint.NOISE, "×%.1f"), f("bias", "Darker ↔ lighter", -0.5f, 0.5f, 0f, TrackHint.EXPOSURE)),
        ModType.RETRO_PALETTE to listOf(f("strength", "Dither strength", 0.2f, 4f, 1f, TrackHint.NOISE, "×%.1f").copy(visible = { k -> k("dither") > 0.5f })),
        ModType.EMBOSS to listOf(ch("profile", "Bevel edge", 0, "Round", "Straight", "Hollow").copy(visible = { k -> Math.round(k("kind")) == 1 })),
        ModType.SHARPEN to listOf(ch("only", "Edges get", 0, "Lighter and darker", "Only lighter", "Only darker"), b("gray", "Brightness only (no color fringes)", false)),
        ModType.SKETCH to listOf(f("least", "Only strong edges", 0f, 0.9f, 0f, TrackHint.CONTRAST), f("shade", "Pencil shading", 0f, 2.5f, 1f, TrackHint.EXPOSURE, "×%.1f").copy(visible = { k -> Math.round(k("kind")) == 1 })),
        ModType.TOON to listOf(f("sat", "Color strength", 0f, 2.5f, 1f, TrackHint.SATURATION, "×%.1f")),
        ModType.OIL_PAINT to listOf(f("sat", "Color strength", 0f, 2.5f, 1f, TrackHint.SATURATION, "×%.1f"), f("pool", "Dark edges", 0f, 2.5f, 1f, TrackHint.EXPOSURE, "×%.1f").copy(visible = { k -> Math.round(k("kind")) == 1 })),
        ModType.CROSSHATCH to listOf(n("layers", "Line directions", 1, 4, 4), f("from", "Shades less ↔ more", -0.5f, 0.5f, 0f, TrackHint.EXPOSURE)),
        ModType.STAINED_GLASS to listOf(f("vary", "Panes differ", 0f, 1f, 0f, TrackHint.EXPOSURE), f("bulge", "Rounded panes", 0f, 1f, 0f, TrackHint.SOFTNESS)),
        ModType.ASCII_ART to listOf(b("swap", "Dense characters for the dark parts", false), f("letter", "Letter size", 0.5f, 2.5f, 1f, TrackHint.WIDTH, "×%.1f"), b("bold", "Bold", false)),
        ModType.PERSPECTIVE to listOf(f("taper", "Narrows", 0f, 1.6f, 1f, TrackHint.WIDTH, "×%.1f"), f("flat", "Flattens", 0f, 2.5f, 1f, TrackHint.HEIGHT, "×%.1f")),
        ModType.DISPLACE to listOf(
            f("turn", "Pattern angle", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°").copy(visible = { k -> Math.round(k("pattern")) != 3 && Math.round(k("pattern")) != 6 }),
            f("stretch", "Pattern stretch", 0.2f, 5f, 1f, TrackHint.WIDTH, "×%.1f").copy(visible = { k -> Math.round(k("pattern")) != 3 && Math.round(k("pattern")) != 6 }),
            n("spokes", "Spokes", 1, 24, 8).copy(visible = { k -> Math.round(k("pattern")) == 6 }),
        ),
        ModType.CAMERA_MOVE to listOf(ch("ease", "Moves", 0, "Smoothly", "Steadily", "Stops at the ends"), f("tremble", "Held in the hand", 0f, 1f, 0f, TrackHint.NOISE)),
        ModType.FOCUS_PULL to listOf(ch("dir", "Blurs", 0, "Every way", "Sideways", "Up and down"), f("breathe", "Zoom while out of focus", -0.5f, 0.5f, 0f, TrackHint.WIDTH, "%+.2f")),
        ModType.LOW_RES to listOf(f("lace", "Interlaced lines", 0f, 1f, 0f, TrackHint.OPACITY), f("sat", "Color strength", 0f, 2.5f, 1f, TrackHint.SATURATION, "×%.1f"), b("smooth", "Smeared pixels", false)),
        ModType.GLOW to listOf(b("rainbow", "Rainbow cycle", false), f("flicker", "Flicker", 0f, 1f, 0f, TrackHint.STROBE)),
        ModType.OUTLINE to listOf(
            ch("style", "Style", 0, "Solid", "Marching ants", "Rainbow", "Sketchy"),
            f("dash", "Dash length", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f").copy(visible = { k -> Math.round(k("style")) == 1 }),
        ),
        ModType.SHADOW to listOf(ch("style", "Shadow", 0, "Drop", "On the ground")),
        ModType.SCANLINES to listOf(f("band", "Rolling bright band", 0f, 1f, 0f, TrackHint.OPACITY)),
        ModType.PIXELATE to listOf(ch("shape", "Cells", 0, "Squares", "Hexagons", "Circles", "Diamonds"), f("gap", "Gaps", 0f, 1f, 0f, TrackHint.WIDTH), f("turn", "Turn the cells", -90f, 90f, 0f, TrackHint.ANGLE, "%.0f°"), f("wide", "Cell width", 0.25f, 4f, 1f, TrackHint.WIDTH, "×%.1f")),
        ModType.RGB_SPLIT to listOf(ch("mode", "Split", 0, "In one direction", "From the center (lens)"), ch("colors", "Colors", 0, "Red / blue", "Red / cyan (3D glasses)", "Green / magenta", "Blue / yellow")),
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
        ModType.JPEG to listOf(b("worse", "Gets worse over the loop", false), f("grid", "Visible block edges", 0f, 1f, 0f, TrackHint.OPACITY), f("dirt", "Dirt", 0f, 1f, 0f, TrackHint.NOISE)),
        ModType.TEXT_JUMP to listOf(ORDER),
        ModType.TEXT_POP to listOf(ORDER),
        ModType.TEXT_FADE to listOf(
            ORDER, f("rise", "Rises", -1f, 1f, 0f, TrackHint.HEIGHT), f("grow", "Grows", -1f, 1f, 0f, TrackHint.WIDTH), f("soft", "Out of focus", 0f, 1f, 0f, TrackHint.SOFTNESS),
        ),
        ModType.TEXT_SPIN to listOf(ORDER),
        ModType.TEXT_DROP to listOf(ORDER),
        ModType.TEXT_TYPE to listOf(ch("cursorStyle", "Cursor", 0, "Bar", "Underscore", "Block"), b("words", "Word by word", false)),
    )

    private fun n(key: String, label: String, min: Int, max: Int, def: Int) =
        ParamSpec(key, label, min.toFloat(), max.toFloat(), def.toFloat(), ParamKind.INT, format = "%.0f")

    private fun n0(key: String, label: String) = ParamSpec(key, label, 0f, 99f, 0f, ParamKind.INT, format = "%.0f")

    private val colors: Map<ModType, List<ColorSpec>> = mapOf(
        ModType.STROBE to listOf(ColorSpec("color", "Flash color (alpha 0 = white)", 0x00FFFFFF)),
        ModType.THRESHOLD to listOf(ColorSpec("mid", "Middle (see-through = none)", 0x00808080)),
        ModType.NOISE to listOf(ColorSpec("tint", "Tint (see-through = none)", 0x00FFB060)),
        ModType.LED to listOf(ColorSpec("on", "One-color LEDs (see-through = the picture's)", 0x00FF3020)),
        ModType.SCREEN to listOf(ColorSpec("phosphor", "Old monitor's color (see-through = green)", 0x00FFB000)),
        ModType.FUZZ to listOf(ColorSpec("fuzz", "Fuzz color (see-through = the picture's)", 0x00FFFFFF)),
        ModType.RETRO_PALETTE to listOf(
            ColorSpec("own1", "Own color 1", 0xFF1B1B3A.toInt()), ColorSpec("own2", "Own color 2", 0xFF693668.toInt()),
            ColorSpec("own3", "Own color 3", 0xFFF08A5D.toInt()), ColorSpec("own4", "Own color 4", 0xFFFFF3B0.toInt()),
        ),
        ModType.EMBOSS to listOf(ColorSpec("light", "Light", 0xFFFFFFFF.toInt()), ColorSpec("shadow", "Shadow", 0xFF000000.toInt())),
        ModType.TOON to listOf(ColorSpec("shadow", "Shadow tint (see-through = none)", 0x00402080)),
        ModType.OIL_PAINT to listOf(ColorSpec("paper", "Watercolor paper", 0xFFFFFFFF.toInt())),
        ModType.CROSSHATCH to listOf(ColorSpec("paper", "Paper (when the colors are not kept)", 0xFFFFFFFF.toInt())),
    )

    fun extend(s: ModSpec): ModSpec {
        val p = params[s.type]; val c = colors[s.type]
        if (p == null && c == null) return s
        return s.copy(params = s.params + (p ?: emptyList()), colors = s.colors + (c ?: emptyList()))
    }
}
