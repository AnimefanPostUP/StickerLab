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

    /** A Pattern made of dots or tiles. */
    private fun tiled(k: (String) -> Float) = Math.round(k("pattern")) in listOf(Pattern.DOTS.ordinal, Pattern.CHECKER.ordinal)

    private val params: Map<EffectType, List<ParamSpec>> = mapOf(
        EffectType.ADJUST to listOf(
            f("exposure", "Exposure", -2f, 2f, 0f, TrackHint.EXPOSURE, "%.1f EV"),
            f("temperature", "Temperature", -1f, 1f, 0f),
            f("tint", "Tint (green ↔ magenta)", -1f, 1f, 0f),
            f("vibrance", "Vibrance", -1f, 1f, 0f, TrackHint.SATURATION),
            f("gamma", "Gamma", -1f, 1f, 0f, TrackHint.CONTRAST),
        ),
        EffectType.STROBE to listOf(b("random", "Random rhythm", false), n0("seed", "Rhythm seed"), f("length", "Flash length", 0.2f, 1.8f, 1f, TrackHint.WIDTH, "×%.1f"), ch("flash", "Flash", 0, "Soft", "Hard on / off")),
        EffectType.THRESHOLD to listOf(
            b("dither", "Dither", false), ch("by", "Looks at", 0, "Brightness", "Red", "Green", "Blue"),
            f("band", "Middle band", 0.05f, 0.8f, 0.3f, TrackHint.WIDTH),
        ),
        EffectType.HUE_CYCLE to listOf(
            f("offset", "Start color", -180f, 180f, 0f, TrackHint.HUE, "%.0f°"),
            ch("way", "Goes", 0, "All the way round", "Back and forth"),
            f("range", "How far", 5f, 180f, 60f, TrackHint.HUE, "%.0f°").copy(visible = { k -> Math.round(k("way")) == 1 }),
        ),
        EffectType.INVERT_FLASH to listOf(
            f("share", "Time inverted", 0.05f, 0.95f, 0.5f, TrackHint.STROBE),
            ch("kind", "Inverts", 0, "All colors", "Only light and dark (keeps the hues)"),
        ),
        EffectType.PATTERN to listOf(f("turn", "Turn the pattern", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°"), f("stretch", "Stretch", 0.2f, 5f, 1f, TrackHint.WIDTH, "×%.1f")) + ShapePicks.dots(::tiled) + ShapePicks.size(::tiled) + ShapePicks.grid(where = ::tiled) + ShapePicks.lines { k -> Math.round(k("pattern")) == Pattern.STRIPES.ordinal },
        EffectType.POSTERIZE to listOf(
            f("bias", "Darker ↔ lighter steps", -1f, 1f, 0f, TrackHint.EXPOSURE),
            ch("by", "Steps in", 0, "Every color", "Brightness (keeps the hues)"),
        ),
        EffectType.GRADIENT_MAP to listOf(f("midAt", "Middle color at", 0.05f, 0.95f, 0.5f, TrackHint.EXPOSURE), n("repeats", "Repeats", 1, 8, 1)),
        EffectType.WAVE to listOf(ch("shape", "Wave shape", 0, "Smooth", "Zigzag", "Sharp crests"), ch("fix", "Held at", 0, "Nowhere", "Left (flag)", "Right", "Top", "Bottom")),
        EffectType.DEEP_FRY to listOf(f("warm", "Orange cast", 0f, 3f, 1f, TrackHint.HUE, "×%.1f"), f("steps", "Color steps", 0.3f, 3f, 1f, TrackHint.PLAIN, "×%.1f")),
        EffectType.VAPORWAVE to listOf(ch("palette", "Colors", 0, "Vaporwave", "Sunset", "Mint", "Neon night", "Peach"), n("spacing", "Scanline spacing", 1, 8, 1)),
        EffectType.MIRROR to listOf(
            f("gap", "Gap", 0f, 1f, 0f, TrackHint.WIDTH), f("fade", "Mirrored part's strength", 0f, 1f, 1f, TrackHint.OPACITY),
            f("squash", "Mirrored part's length", 0.2f, 2f, 1f, TrackHint.HEIGHT, "×%.2f"),
        ),
        EffectType.KALEIDOSCOPE to listOf(f("shift", "Move the picture sideways", -1f, 1f, 0f, TrackHint.WIDTH), f("shiftY", "Move the picture up / down", -1f, 1f, 0f, TrackHint.HEIGHT)),
        EffectType.NOISE to listOf(f("stretch", "Stretched grain", 1f, 20f, 1f, TrackHint.WIDTH, "×%.1f"), f("angle", "Stretch angle", -90f, 90f, 0f, TrackHint.ANGLE, "%.0f°").copy(visible = { k -> k("stretch") != 1f })),
        EffectType.GLARE to listOf(n("rays", "Star rays", 1, 9, 4).copy(visible = { k -> Math.round(k("mode")) == 3 }), f("core", "Glow around the lights", 0f, 4f, 1f, TrackHint.SOFTNESS, "×%.1f").copy(visible = { k -> Math.round(k("mode")) != 0 })),
        EffectType.PHOTO_FILTER to listOf(f("contrast", "Contrast", -1f, 1f, 0f, TrackHint.CONTRAST), f("fade", "Faded blacks", 0f, 1f, 0f, TrackHint.EXPOSURE)),
        EffectType.LED to listOf(f("bright", "Brightness", 0.2f, 3f, 1f, TrackHint.EXPOSURE, "×%.1f")) + ShapePicks.grid(),
        EffectType.SCREEN to listOf(
            f("glow", "Glow", 0f, 2.5f, 1f, TrackHint.SOFTNESS, "×%.1f").copy(visible = { k -> Math.round(k("kind")) != 0 }),
            f("corners", "Dark corners", 0f, 1f, 0f, TrackHint.EXPOSURE), f("bar", "Rolling bar", 0f, 4f, 1f, TrackHint.HEIGHT, "×%.1f").copy(visible = { k -> k("speed") != 0f }),
        ),
        EffectType.FUZZ to listOf(f("grain", "Static size", 0.4f, 8f, 1f, TrackHint.WIDTH, "×%.1f").copy(visible = { k -> Math.round(k("mode")) == 2 })),
        EffectType.FISHEYE to listOf(f("least", "Bulge between the pulses", -1f, 1f, 0f, TrackHint.WIDTH, "%+.2f").copy(visible = { k -> k("speed") != 0f })),
        EffectType.TWIRL to listOf(f("base", "Always twisted by", -720f, 720f, 0f, TrackHint.ANGLE, "%.0f°").copy(visible = { k -> k("speed") != 0f })),
        EffectType.RIPPLE to listOf(f("phase", "Rings start at", 0f, 1f, 0f, TrackHint.PLAIN)),
        EffectType.INFINITE_ZOOM to listOf(f("size", "Size", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("dim", "Smaller ones fade", 0f, 1f, 0f, TrackHint.OPACITY)),
        // ---- stylize and the others of the second set
        EffectType.HALFTONE to listOf(f("gain", "Dot size", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), b("flip", "Ink on the light parts", false).copy(visible = { k -> Math.round(k("kind")) != 2 })) + ShapePicks.grid() + ShapePicks.lines { k -> Math.round(k("kind")) in listOf(1, 11, 12) },
        EffectType.DITHER to listOf(f("strength", "Dither strength", 0f, 2f, 1f, TrackHint.NOISE, "×%.1f"), f("bias", "Darker ↔ lighter", -0.5f, 0.5f, 0f, TrackHint.EXPOSURE)),
        EffectType.RETRO_PALETTE to listOf(f("strength", "Dither strength", 0.2f, 4f, 1f, TrackHint.NOISE, "×%.1f").copy(visible = { k -> k("dither") > 0.5f })),
        EffectType.EMBOSS to listOf(ch("profile", "Bevel edge", 0, "Round", "Straight", "Hollow").copy(visible = { k -> Math.round(k("kind")) == 1 })),
        EffectType.SHARPEN to listOf(ch("only", "Edges get", 0, "Lighter and darker", "Only lighter", "Only darker"), b("gray", "Brightness only (no color fringes)", false)),
        EffectType.SKETCH to listOf(f("least", "Only strong edges", 0f, 0.9f, 0f, TrackHint.CONTRAST), f("shade", "Pencil shading", 0f, 2.5f, 1f, TrackHint.EXPOSURE, "×%.1f").copy(visible = { k -> Math.round(k("kind")) == 1 })),
        EffectType.TOON to listOf(f("sat", "Color strength", 0f, 2.5f, 1f, TrackHint.SATURATION, "×%.1f")),
        EffectType.OIL_PAINT to listOf(f("sat", "Color strength", 0f, 2.5f, 1f, TrackHint.SATURATION, "×%.1f"), f("pool", "Dark edges", 0f, 2.5f, 1f, TrackHint.EXPOSURE, "×%.1f").copy(visible = { k -> Math.round(k("kind")) == 1 })),
        EffectType.CROSSHATCH to listOf(n("layers", "Line directions", 1, 4, 4), f("from", "Shades less ↔ more", -0.5f, 0.5f, 0f, TrackHint.EXPOSURE)),
        EffectType.STAINED_GLASS to listOf(f("vary", "Panes differ", 0f, 1f, 0f, TrackHint.EXPOSURE), f("bulge", "Rounded panes", 0f, 1f, 0f, TrackHint.SOFTNESS)),
        EffectType.ASCII_ART to listOf(b("swap", "Dense characters for the dark parts", false), f("letter", "Letter size", 0.5f, 2.5f, 1f, TrackHint.WIDTH, "×%.1f"), b("bold", "Bold", false)),
        EffectType.PERSPECTIVE to listOf(f("taper", "Narrows", 0f, 1.6f, 1f, TrackHint.WIDTH, "×%.1f"), f("flat", "Flattens", 0f, 2.5f, 1f, TrackHint.HEIGHT, "×%.1f")),
        EffectType.DISPLACE to listOf(
            f("turn", "Pattern angle", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°").copy(visible = { k -> Math.round(k("pattern")) != 3 && Math.round(k("pattern")) != 6 }),
            f("stretch", "Pattern stretch", 0.2f, 5f, 1f, TrackHint.WIDTH, "×%.1f").copy(visible = { k -> Math.round(k("pattern")) != 3 && Math.round(k("pattern")) != 6 }),
            n("spokes", "Spokes", 1, 24, 8).copy(visible = { k -> Math.round(k("pattern")) == 6 }),
        ),
        EffectType.CAMERA_MOVE to listOf(ch("ease", "Moves", 0, "Smoothly", "Steadily", "Stops at the ends"), f("tremble", "Held in the hand", 0f, 1f, 0f, TrackHint.NOISE)),
        EffectType.FOCUS_PULL to listOf(ch("dir", "Blurs", 0, "Every way", "Sideways", "Up and down"), f("breathe", "Zoom while out of focus", -0.5f, 0.5f, 0f, TrackHint.WIDTH, "%+.2f")),
        EffectType.LOW_RES to listOf(f("lace", "Interlaced lines", 0f, 1f, 0f, TrackHint.OPACITY), f("sat", "Color strength", 0f, 2.5f, 1f, TrackHint.SATURATION, "×%.1f"), b("smooth", "Smeared pixels", false)),
        EffectType.GLOW to listOf(b("rainbow", "Rainbow cycle", false), f("flicker", "Flicker", 0f, 1f, 0f, TrackHint.STROBE)),
        EffectType.OUTLINE to listOf(
            ch("style", "Style", 0, "Solid", "Marching ants", "Rainbow", "Sketchy"),
            f("dash", "Dash length", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f").copy(visible = { k -> Math.round(k("style")) == 1 }),
        ),
        EffectType.SHADOW to listOf(ch("style", "Shadow", 0, "Drop", "On the ground")),
        EffectType.SCANLINES to listOf(f("band", "Rolling bright band", 0f, 1f, 0f, TrackHint.OPACITY)),
        EffectType.PIXELATE to listOf(ch("shape", "Cells", 0, "Squares", "Hexagons", "Circles", "Diamonds"), f("gap", "Gaps", 0f, 1f, 0f, TrackHint.WIDTH), f("turn", "Turn the cells", -90f, 90f, 0f, TrackHint.ANGLE, "%.0f°"), f("wide", "Cell width", 0.25f, 4f, 1f, TrackHint.WIDTH, "×%.1f")),
        EffectType.RGB_SPLIT to listOf(ch("mode", "Split", 0, "In one direction", "From the center (lens)"), ch("colors", "Colors", 0, "Red / blue", "Red / cyan (3D glasses)", "Green / magenta", "Blue / yellow")),
        EffectType.BLUR to listOf(
            ch("kind", "Kind", 0, "Normal", "Spin", "Tilt-shift band"),
            f("band", "Sharp band width", 0.02f, 0.4f, 0.12f, TrackHint.HEIGHT).copy(visible = { k -> Math.round(k("kind")) == 2 }),
            f("bandTurn", "Band angle", -90f, 90f, 0f, TrackHint.ANGLE, "%.0f°").copy(visible = { k -> Math.round(k("kind")) == 2 }),
        ),
        EffectType.SPARKLES to listOf(
            ch("shape", "Shape", 0, "Star", "Dot", "Heart", "Diamond", "Plus", "Four-point", "Ring", "Flower", "Moon", "Snowflake", "Triangle"),
            b("rainbow", "Rainbow colors", false), f("turn", "Turn", 0f, 1f, 0f, TrackHint.ANGLE),
        ),
        EffectType.HEARTS to listOf(ch("symbol", "Symbol", 0, "Heart", "Star", "Note", "Bubble", "Circle", "Flower", "Diamond", "Snowflake", "Sparkle", "Paw", "Moon"), b("pop", "Pop at the top", false)),
        EffectType.JPEG to listOf(b("worse", "Gets worse over the loop", false), f("grid", "Visible block edges", 0f, 1f, 0f, TrackHint.OPACITY), f("dirt", "Dirt", 0f, 1f, 0f, TrackHint.NOISE)),
        EffectType.TEXT_JUMP to listOf(ORDER),
        EffectType.TEXT_POP to listOf(ORDER),
        EffectType.TEXT_FADE to listOf(
            ORDER, f("rise", "Rises", -1f, 1f, 0f, TrackHint.HEIGHT), f("grow", "Grows", -1f, 1f, 0f, TrackHint.WIDTH), f("soft", "Out of focus", 0f, 1f, 0f, TrackHint.SOFTNESS),
        ),
        EffectType.TEXT_SPIN to listOf(ORDER),
        EffectType.TEXT_DROP to listOf(ORDER),
        EffectType.TEXT_TYPE to listOf(ch("cursorStyle", "Cursor", 0, "Bar", "Underscore", "Block"), b("words", "Word by word", false)),
    )

    private fun n(key: String, label: String, min: Int, max: Int, def: Int) =
        ParamSpec(key, label, min.toFloat(), max.toFloat(), def.toFloat(), ParamKind.INT, format = "%.0f")

    private fun n0(key: String, label: String) = ParamSpec(key, label, 0f, 99f, 0f, ParamKind.INT, format = "%.0f")

    private val colors: Map<EffectType, List<ColorSpec>> = mapOf(
        EffectType.STROBE to listOf(ColorSpec("color", "Flash color (alpha 0 = white)", 0x00FFFFFF)),
        EffectType.THRESHOLD to listOf(ColorSpec("mid", "Middle (see-through = none)", 0x00808080)),
        EffectType.NOISE to listOf(ColorSpec("tint", "Tint (see-through = none)", 0x00FFB060)),
        EffectType.LED to listOf(ColorSpec("on", "One-color LEDs (see-through = the picture's)", 0x00FF3020)),
        EffectType.SCREEN to listOf(ColorSpec("phosphor", "Old monitor's color (see-through = green)", 0x00FFB000)),
        EffectType.FUZZ to listOf(ColorSpec("fuzz", "Fuzz color (see-through = the picture's)", 0x00FFFFFF)),
        EffectType.RETRO_PALETTE to listOf(
            ColorSpec("own1", "Own color 1", 0xFF1B1B3A.toInt()), ColorSpec("own2", "Own color 2", 0xFF693668.toInt()),
            ColorSpec("own3", "Own color 3", 0xFFF08A5D.toInt()), ColorSpec("own4", "Own color 4", 0xFFFFF3B0.toInt()),
        ),
        EffectType.EMBOSS to listOf(ColorSpec("light", "Light", 0xFFFFFFFF.toInt()), ColorSpec("shadow", "Shadow", 0xFF000000.toInt())),
        EffectType.TOON to listOf(ColorSpec("shadow", "Shadow tint (see-through = none)", 0x00402080)),
        EffectType.OIL_PAINT to listOf(ColorSpec("paper", "Watercolor paper", 0xFFFFFFFF.toInt())),
        EffectType.CROSSHATCH to listOf(ColorSpec("paper", "Paper (when the colors are not kept)", 0xFFFFFFFF.toInt())),
    )

    fun extend(s: EffectSpec): EffectSpec {
        val p = params[s.type]; val c = colors[s.type]
        if (p == null && c == null) return s
        return s.copy(params = s.params + (p ?: emptyList()), colors = s.colors + (c ?: emptyList()))
    }
}
