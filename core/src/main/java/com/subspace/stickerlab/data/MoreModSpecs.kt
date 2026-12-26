package com.subspace.stickerlab.data

/** The effects added after the first set: their sliders, colors and defaults (see [ModSpecs]). */
object MoreModSpecs {
    private fun f(key: String, label: String, min: Float, max: Float, def: Float, track: TrackHint = TrackHint.PLAIN, format: String? = null) =
        ParamSpec(key, label, min, max, def, ParamKind.FLOAT, track = track, format = format)

    private fun n(key: String, label: String, min: Int, max: Int, def: Int, track: TrackHint = TrackHint.SPEED) =
        ParamSpec(key, label, min.toFloat(), max.toFloat(), def.toFloat(), ParamKind.INT, track = track, format = "%.0f")

    private fun ch(key: String, label: String, def: Int, vararg options: String) =
        ParamSpec(key, label, 0f, (options.size - 1).toFloat(), def.toFloat(), ParamKind.CHOICE, options.toList())

    private fun b(key: String, label: String, def: Boolean) = ParamSpec(key, label, 0f, 1f, if (def) 1f else 0f, ParamKind.BOOL)

    private fun col(key: String, label: String, def: Long) = ColorSpec(key, label, def.toInt())

    private fun ang(key: String = "angle", label: String = "Angle", def: Float = 45f) = f(key, label, -180f, 180f, def, TrackHint.ANGLE, "%.0f°")

    /** How many times per loop it plays (0 = stays still). */
    private fun speed(label: String = "Speed", min: Int = 0, max: Int = 8, def: Int = 1) = n("speed", label, min, max, def)

    private fun hold(def: Float = 0.4f) = f("hold", "Hold", 0f, 0.9f, def, TrackHint.WIDTH)

    private fun seed() = n("seed", "Seed", 0, 99, 1, TrackHint.PLAIN)

    val specs: List<ModSpec> = listOf(
        // ---- stylize --------------------------------------------------------------------------
        ModSpec(
            ModType.HALFTONE, "Halftone", ModGroup.STYLIZE,
            listOf(
                ch("kind", "Kind", 0, "Dots", "Lines", "CMYK dots", "Squares", "Diamonds", "Hexagons", "Crosses", "Rings", "Stars", "Hearts", "Triangles", "Wavy lines", "Circles"),
                f("size", "Cell size", 0f, 1f, 0.3f, TrackHint.WIDTH),
                ang("angle", "Angle", 45f), n("speed", "Turns / loop", -2, 2, 0), b("color", "Keep colors", false),
                ch("grid", "Cell layout", 0, "Square grid", "Offset rows").copy(visible = { it("kind").toInt() !in listOf(1, 2, 11, 12) }),
            ),
            listOf(col("ink", "Ink", 0xFF111111), col("paper", "Paper", 0xFFFFFFFF)),
            description = "Printed dots or lines (comic / newspaper look).",
        ),
        ModSpec(
            ModType.DITHER, "Dither", ModGroup.STYLIZE,
            listOf(ch("matrix", "Pattern", 1, "2 × 2", "4 × 4", "8 × 8", "Lines", "Diagonal lines", "Clustered dots", "Grain"), n("levels", "Levels", 2, 8, 2, TrackHint.PLAIN), b("twoColor", "Two colors only", true), f("scale", "Pixel size", 1f, 8f, 1f, TrackHint.WIDTH, "%.0f px")),
            listOf(col("dark", "Dark", 0xFF1B1B2F), col("light", "Light", 0xFFF2F2E8)),
            description = "Ordered dithering: few colors, a fine checker pattern for the shades in between.",
        ),
        ModSpec(
            ModType.RETRO_PALETTE, "Retro palette", ModGroup.STYLIZE,
            listOf(ch("palette", "Palette", 0, "Handheld green (4)", "8-bit console", "16-color PC", "Pastel 16", "Gray (4)", "Sunset (6)", "Black & white (2)", "Neon (6)", "Sepia (5)", "Autumn (6)", "Own colors (4)"), b("dither", "Dither", true), f("scale", "Pixel size", 1f, 8f, 2f, TrackHint.WIDTH, "%.0f px")),
            description = "Snaps every color to a small retro palette.",
        ),
        ModSpec(
            ModType.EMBOSS, "Emboss / bevel", ModGroup.STYLIZE,
            listOf(ch("kind", "Kind", 1, "Emboss (gray)", "Bevel (keeps colors)"), f("amount", "Depth", 0f, 1f, 0.5f), f("size", "Bevel width", 0f, 1f, 0.4f, TrackHint.WIDTH), ang("angle", "Light from", -45f), n("speed", "Light turns / loop", -2, 2, 0)),
            description = "A raised relief lit from one side.",
        ),
        ModSpec(
            ModType.SHARPEN, "Sharpen", ModGroup.STYLIZE,
            listOf(f("amount", "Amount", 0f, 1f, 0.5f, TrackHint.CONTRAST), f("radius", "Radius", 0f, 1f, 0.2f, TrackHint.SOFTNESS)),
            description = "Crisper edges (unsharp mask).",
        ),
        ModSpec(
            ModType.SKETCH, "Sketch / edges", ModGroup.STYLIZE,
            listOf(ch("kind", "Kind", 1, "Edges only", "Pencil sketch", "Ink on color"), f("amount", "Strength", 0f, 1f, 0.6f), f("width", "Line width", 0f, 1f, 0.3f, TrackHint.WIDTH), n("speed", "Wiggles / loop", 0, 8, 0)),
            listOf(col("line", "Line color", 0xFF202020), col("paper", "Paper", 0xFFFAF7F0)),
            description = "Finds the edges and draws them as lines.",
        ),
        ModSpec(
            ModType.TOON, "Toon / cel shade", ModGroup.STYLIZE,
            listOf(n("levels", "Color bands", 2, 8, 4, TrackHint.PLAIN), f("edges", "Inner lines", 0f, 1f, 0.6f), f("width", "Line width", 0f, 1f, 0.3f, TrackHint.WIDTH)),
            listOf(col("line", "Line color", 0xFF151515)),
            description = "Flat color bands with dark inner edge lines.",
        ),
        ModSpec(
            ModType.OIL_PAINT, "Oil paint / watercolor", ModGroup.STYLIZE,
            listOf(ch("kind", "Kind", 0, "Oil paint", "Watercolor"), f("radius", "Brush size", 0f, 1f, 0.4f, TrackHint.WIDTH), f("amount", "Strength", 0f, 1f, 1f)),
            description = "Smooths into brush strokes (Kuwahara filter); watercolor adds soft edges and paper bleed.",
        ),
        ModSpec(
            ModType.CROSSHATCH, "Crosshatch", ModGroup.STYLIZE,
            listOf(f("spacing", "Spacing", 0f, 1f, 0.3f, TrackHint.WIDTH), f("amount", "Darkness", 0f, 1f, 0.7f), b("keep", "Keep colors under the lines", true), n("speed", "Boils / loop", 0, 8, 0), ang("angle", "Angle", 0f), f("weight", "Line weight", 0.05f, 0.6f, 0.22f, TrackHint.WIDTH)),
            listOf(col("line", "Line color", 0xFF1A1A1A)),
            description = "Shading drawn with crossing pen lines.",
        ),
        ModSpec(
            ModType.STAINED_GLASS, "Stained glass / mosaic", ModGroup.STYLIZE,
            listOf(ch("kind", "Kind", 0, "Stained glass", "Square tiles", "Hexagons", "Diamonds", "Bricks", "Triangles"), f("size", "Cell size", 0f, 1f, 0.3f, TrackHint.WIDTH), f("lead", "Seam width", 0f, 1f, 0.3f, TrackHint.WIDTH), seed(), n("speed", "Shimmers / loop", 0, 4, 0)),
            listOf(col("leadColor", "Seam color", 0xFF202020)),
            description = "Cells of flat color with dark seams.",
        ),
        ModSpec(
            ModType.ASCII_ART, "ASCII art", ModGroup.STYLIZE,
            listOf(f("size", "Character size", 0f, 1f, 0.25f, TrackHint.WIDTH), ch("chars", "Characters", 0, " .:-=+*#%@", "Blocks ░▒▓█", "01 (binary)", "Letters", "Dots", "Stars", "Hearts", "Squares", "Digits"), b("color", "Own colors", true), n("speed", "Flickers / loop", 0, 8, 0)),
            listOf(col("ink", "Ink", 0xFF33FF66), col("back", "Background", 0x00000000)),
            description = "The picture rebuilt from text characters by brightness.",
        ),
        ModSpec(
            ModType.SELF_MOSAIC, "Sticker mosaic", ModGroup.STYLIZE,
            listOf(f("size", "Tile size", 0f, 1f, 0.3f, TrackHint.WIDTH), f("amount", "Tint by the picture", 0f, 1f, 0.8f), n("speed", "Spins / loop", -2, 2, 0),
                ch("layout", "Layout", 0, "Square grid", "Offset rows", "Turning against each other"), f("tilt", "Random tilt", 0f, 1f, 0f, TrackHint.ANGLE)),
            description = "The element rebuilt from tiny copies of itself, each tinted like the spot it fills.",
        ),
        ModSpec(
            ModType.VISION, "Vision (thermal / night / X-ray)", ModGroup.STYLIZE,
            listOf(ch("kind", "Kind", 0, "Thermal camera", "Night vision", "X-ray"), f("amount", "Strength", 0f, 1f, 1f), f("noise", "Noise", 0f, 1f, 0.3f, TrackHint.NOISE), n("speed", "Noise changes / loop", 0, 16, 8),
                ch("palette", "Heat colors", 0, "Ironbow", "Rainbow", "White hot", "Black hot", "Deep sea").copy(visible = { it("kind").toInt() == 0 })),
            description = "A camera look: heat colors, green night vision or a glowing X-ray.",
        ),
        // ---- material ---------------------------------------------------------------------------
        ModSpec(
            ModType.HOLO_FOIL, "Holographic foil", ModGroup.MATERIAL,
            listOf(f("amount", "Strength", 0f, 1f, 0.6f, TrackHint.RAINBOW), n("speed", "Sweeps", -4, 4, 1), f("width", "Band width", 0f, 1f, 0.5f, TrackHint.WIDTH), ang("angle", "Angle", 30f), f("sparkle", "Sparkle", 0f, 1f, 0.4f), ch("glint", "Sparkle shape", 0, "Stars", "Dots", "Diamonds", "Hearts")),
            blend = ModBlend.SCREEN, clip = true,
            description = "An iridescent rainbow sheen sweeping across, like a holo sticker.",
        ),
        ModSpec(
            ModType.GLITTER, "Glitter", ModGroup.MATERIAL,
            listOf(f("density", "Density", 0f, 1f, 0.5f), f("size", "Grain size", 0f, 1f, 0.3f, TrackHint.WIDTH), n("speed", "Twinkles", 0, 16, 4), f("amount", "Strength", 0f, 1f, 0.8f), seed(),
                ch("grains", "Grain shape", 0, "Square", "Round"), f("variety", "Color variety", 0f, 1f, 0.4f, TrackHint.RAINBOW)),
            listOf(col("color", "Glitter color", 0xFFFFFFFF)),
            blend = ModBlend.ADD, clip = true,
            description = "Twinkling sequin grains over the element.",
        ),
        ModSpec(
            ModType.CHROME, "Chrome", ModGroup.MATERIAL,
            listOf(f("amount", "Strength", 0f, 1f, 0.8f), n("bands", "Reflections", 1, 6, 3, TrackHint.PLAIN), n("speed", "Shines / loop", -4, 4, 1), ch("finish", "Finish", 0, "Silver sky", "Golden", "Black chrome", "Oil on water")),
            listOf(col("tint", "Tint", 0xFFE0E6F0)),
            description = "Shiny metal: brightness mapped to bands of reflections.",
        ),
        ModSpec(
            ModType.GLASS, "Glass", ModGroup.MATERIAL,
            listOf(f("amount", "Refraction", 0f, 1f, 0.5f), f("frost", "Frosted", 0f, 1f, 0.3f, TrackHint.SOFTNESS), f("clear", "See-through", 0f, 1f, 0.5f, TrackHint.OPACITY), n("speed", "Ripples / loop", 0, 4, 1), f("ripple", "Ripple size", 0.25f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("bevel", "Rounded rim", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
            listOf(col("tint", "Tint", 0x6080C0FF)),
            description = "Turns the element into bent, frosted glass.",
        ),
        ModSpec(
            ModType.INNER_GLOW, "Inner glow / shadow", ModGroup.MATERIAL,
            listOf(ch("kind", "Kind", 0, "Inner glow", "Inner shadow"), f("radius", "Size", 0f, 1f, 0.3f, TrackHint.WIDTH), f("amount", "Strength", 0f, 1f, 0.8f), ang("angle", "Light from", -45f), n("speed", "Pulses", 0, 8, 0),
                b("gradient", "Two colors (glow)", false).copy(visible = { it("kind").toInt() == 0 })),
            listOf(col("color", "Color", 0xFFFFE680), col("color2", "Inner color", 0xFFFF4D8D)),
            clip = true,
            description = "Light or shadow along the inside of the edge.",
            blend = ModBlend.OVER,
        ),
        ModSpec(
            ModType.RIM_LIGHT, "Rim light", ModGroup.MATERIAL,
            listOf(f("width", "Width", 0f, 1f, 0.3f, TrackHint.WIDTH), f("amount", "Strength", 0f, 1f, 0.9f), ang("angle", "Light from", -60f), n("speed", "Light turns / loop", -2, 2, 0), f("back", "Second light (other side)", 0f, 1f, 0f)),
            listOf(col("color", "Light color", 0xFFFFF3C0), col("color2", "Second light", 0xFF40C4FF)),
            clip = true, anchorLabel = "Light source",
            description = "A lit edge on the side facing the light (an anchor can be the light).",
            blend = ModBlend.OVER,
        ),
        ModSpec(
            ModType.EXTRUDE, "3D extrude", ModGroup.MATERIAL,
            listOf(f("depth", "Depth", 0f, 1f, 0.4f, TrackHint.WIDTH), ang("angle", "Direction", 45f), f("shade", "Darker toward the back", 0f, 1f, 0.6f), n("speed", "Turns / loop", -2, 2, 0), f("twist", "Twist", -1f, 1f, 0f, TrackHint.ANGLE), f("taper", "Shrink toward the back", 0f, 1f, 0f, TrackHint.WIDTH)),
            listOf(col("color", "Side color (alpha = how much)", 0x00000000), col("end", "Back color (alpha = how much)", 0x00000000)),
            description = "Stacked copies behind the element: it looks thick.",
            blend = ModBlend.BEHIND,
        ),
        ModSpec(
            ModType.LONG_SHADOW, "Long shadow", ModGroup.MATERIAL,
            listOf(f("length", "Length", 0f, 1f, 0.6f, TrackHint.WIDTH), ang("angle", "Angle", 45f), f("amount", "Darkness", 0f, 1f, 0.35f), b("fade", "Fade out", true)),
            listOf(col("color", "Shadow color", 0xFF000000), col("end", "Color at the end (alpha = how much)", 0x00000000)),
            description = "A flat-design shadow running off at an angle.",
            blend = ModBlend.BEHIND,
        ),
        ModSpec(
            ModType.PAPER_STICKER, "Paper sticker", ModGroup.MATERIAL,
            listOf(f("border", "White border", 0f, 1f, 0.4f, TrackHint.WIDTH), f("grain", "Paper grain", 0f, 1f, 0.3f, TrackHint.NOISE), f("lift", "Lift shadow", 0f, 1f, 0.5f), n("speed", "Flutters / loop", 0, 4, 0), ang("shadowAngle", "Shadow falls", 90f)),
            listOf(col("color", "Border color", 0xFFFFFFFF), col("shadow", "Shadow color", 0xFF000000)),
            description = "A die-cut sticker: white border, paper texture and a soft shadow.",
        ),
        ModSpec(
            ModType.PEEL_CORNER, "Peel corner", ModGroup.MATERIAL,
            listOf(f("amount", "Peel size", 0f, 1f, 0.35f, TrackHint.WIDTH), ch("corner", "Corner", 3, "Top left", "Top right", "Bottom left", "Bottom right"), n("speed", "Peels / loop", 0, 4, 1), f("shade", "Fold shadow", 0f, 3f, 1f, TrackHint.OPACITY, "×%.1f")),
            listOf(col("back", "Back side", 0xFFF2F2F2)),
            description = "A corner that curls back like a sticker being peeled.",
        ),
        // ---- transitions --------------------------------------------------------------------------
        ModSpec(
            ModType.DISSOLVE, "Dissolve / burn", ModGroup.TRANSITION,
            listOf(ch("kind", "Kind", 0, "Dissolve", "Burn away"), n("speed", "Times / loop", 1, 4, 1), hold(), f("grain", "Grain size", 0f, 1f, 0.3f, TrackHint.WIDTH), f("edge", "Glowing edge", 0f, 1f, 0.5f, TrackHint.WIDTH), seed(), ch("order", "Order", 0, "Random", "From the bottom", "From the middle", "Left to right")),
            listOf(col("color", "Edge color", 0xFFFF8A00)),
            description = "Appears and disappears grain by grain (or burns away with an ember edge).",
        ),
        ModSpec(
            ModType.WIPE, "Wipe reveal", ModGroup.TRANSITION,
            listOf(ch("shape", "Shape", 0, "Linear", "Clock", "Iris", "Blinds", "Split from the middle"), ang("angle", "Angle", 0f), f("soft", "Soft edge", 0f, 1f, 0.1f, TrackHint.SOFTNESS), n("speed", "Times / loop", 1, 4, 1), hold(), n("blinds", "Blinds", 2, 32, 6, TrackHint.PLAIN), ch("exit", "Leaves by", 0, "Going back", "Moving on")),
            description = "Reveals the element and hides it again with a wipe.",
        ),
        ModSpec(
            ModType.SHATTER, "Shatter", ModGroup.TRANSITION,
            listOf(n("pieces", "Pieces per side", 2, 12, 5, TrackHint.PLAIN), f("amount", "Distance", 0f, 1f, 0.5f, TrackHint.WIDTH), f("gravity", "Gravity", 0f, 1f, 0.5f), n("speed", "Times / loop", 1, 4, 1), hold(), f("spin", "Spin", 0f, 1f, 0.5f, TrackHint.ANGLE), seed(), ch("shape", "Pieces", 0, "Triangles", "Squares", "Upright strips", "Lying strips")),
            description = "Breaks into pieces that fly out and come back together.",
        ),
        ModSpec(
            ModType.DISINTEGRATE, "Disintegrate to dust", ModGroup.TRANSITION,
            listOf(f("grain", "Grain size", 0f, 1f, 0.2f, TrackHint.WIDTH), ang("angle", "Drift direction", -30f), f("amount", "Drift distance", 0f, 1f, 0.5f, TrackHint.WIDTH), n("speed", "Times / loop", 1, 4, 1), hold(), seed(), f("gravity", "Dust rises / falls", -1f, 1f, -0.25f, TrackHint.HEIGHT), f("tint", "Dust changes color", 0f, 1f, 0f)),
            listOf(col("color", "Dust color", 0xFFD9B26A)),
            description = "Crumbles into dust that blows away from one side, then comes back.",
        ),
        ModSpec(
            ModType.DRAW_ON, "Draw-on", ModGroup.TRANSITION,
            listOf(f("width", "Line width", 0f, 1f, 0.3f, TrackHint.WIDTH), n("speed", "Times / loop", 1, 4, 1), hold(), f("fill", "Fill fades in", 0f, 1f, 1f), ang("start", "Starts at", -90f), ch("way", "Drawn", 0, "Clockwise", "Counter-clockwise", "Both ways")),
            listOf(col("line", "Line color", 0xFF202020)),
            description = "The outline draws itself around the element, then the picture fades in.",
        ),
        ModSpec(
            ModType.SCAN_REVEAL, "Scan reveal", ModGroup.TRANSITION,
            listOf(n("speed", "Times / loop", 1, 4, 1), hold(), f("glow", "Scan line glow", 0f, 1f, 0.6f), f("holo", "Hologram tint", 0f, 1f, 0.5f), b("down", "Top to bottom", true), ch("axis", "Line", 0, "Lying", "Upright (scans sideways)"), f("lines", "Scan stripes", 0f, 1f, 0f)),
            listOf(col("color", "Scan color", 0xFF40E0FF)),
            description = "A glowing scan line builds the element (and wipes it away).",
        ),
        // ---- distort ------------------------------------------------------------------------------
        ModSpec(
            ModType.DRIP, "Melt / drip", ModGroup.DISTORT,
            listOf(f("amount", "Drip length", 0f, 1f, 0.5f, TrackHint.HEIGHT), f("width", "Drip width", 0f, 1f, 0.3f, TrackHint.WIDTH), n("speed", "Drips / loop", 0, 4, 1), seed(), ch("dir", "Runs", 0, "Down", "Up", "Left", "Right")),
            description = "Pixels run down in drips, like melting paint.",
        ),
        ModSpec(
            ModType.HEAT_HAZE, "Heat haze", ModGroup.DISTORT,
            listOf(f("amount", "Strength", 0f, 1f, 0.4f), f("detail", "Detail", 0f, 1f, 0.5f), n("speed", "Shimmers / loop", 1, 8, 2), ch("axis", "Wobbles", 0, "All ways", "Sideways", "Up and down")),
            description = "Wobbling hot-air shimmer.",
        ),
        ModSpec(
            ModType.PIXEL_SORT, "Pixel sort", ModGroup.DISTORT,
            listOf(f("threshold", "Brightness from", 0f, 1f, 0.35f), f("amount", "Run length", 0f, 1f, 0.6f, TrackHint.WIDTH), ch("dir", "Direction", 1, "Sideways", "Downward"), b("reverse", "Dark to light", false), n("speed", "Pulses", 0, 8, 0), ch("by", "Sorted by", 0, "Brightness", "Red", "Green", "Blue", "Saturation")),
            description = "Glitch art: runs of pixels sorted by brightness.",
        ),
        ModSpec(
            ModType.DATAMOSH, "Datamosh", ModGroup.DISTORT,
            listOf(f("amount", "Strength", 0f, 1f, 0.5f), f("block", "Block size", 0f, 1f, 0.3f, TrackHint.WIDTH), n("speed", "Changes / loop", 1, 16, 6), f("smear", "Smear (frames back)", 0f, 1f, 0.3f), seed(), ch("shape", "Blocks", 0, "Squares", "Wide", "Tall")),
            description = "Blocks of earlier frames smeared over the current one (broken video).",
        ),
        ModSpec(
            ModType.SLIT_SCAN, "Slit-scan", ModGroup.DISTORT,
            listOf(n("slices", "Slices", 4, 64, 24, TrackHint.PLAIN), f("amount", "Time spread", 0f, 1f, 0.3f), ch("dir", "Slices", 0, "Rows", "Columns", "Diagonal", "Rings"), ch("profile", "Time runs", 0, "Across", "From the middle", "Shuffled")),
            description = "Every slice shows another moment: moving things smear and bend.",
        ),
        ModSpec(
            ModType.FEEDBACK, "Feedback echo", ModGroup.DISTORT,
            listOf(n("copies", "Copies", 1, 12, 6, TrackHint.PLAIN), f("zoom", "Grow per copy", 0f, 1f, 0.3f, TrackHint.WIDTH), f("turn", "Turn per copy", -1f, 1f, 0.2f, TrackHint.ANGLE), f("fade", "Fade", 0f, 1f, 0.5f), f("hue", "Hue drift", 0f, 1f, 0.3f, TrackHint.HUE), n("speed", "Flows / loop", -4, 4, 1), f("drift", "Step per copy", 0f, 1f, 0f, TrackHint.WIDTH), ang("angle", "Step direction", -90f)),
            blend = ModBlend.BEHIND,
            description = "A video-feedback tunnel of growing copies behind the element.",
        ),
        ModSpec(
            ModType.POLAR, "Tiny planet", ModGroup.DISTORT,
            listOf(ch("kind", "Kind", 0, "Tiny planet", "Unroll (inverse)"), f("zoom", "Size", 0f, 1f, 0.5f, TrackHint.WIDTH), n("speed", "Turns / loop", -4, 4, 0), ang("angle", "Turned by", 0f), n("wraps", "Times around", 1, 6, 1, TrackHint.PLAIN)),
            description = "Bends the picture into a circle (or unrolls a circle into a strip).",
        ),
        ModSpec(
            ModType.PERSPECTIVE, "Perspective tilt", ModGroup.DISTORT,
            listOf(f("amount", "Tilt", -1f, 1f, 0.5f, TrackHint.ANGLE), ch("axis", "Tilt", 0, "Back (floor)", "Sideways"), n("speed", "Swings / loop", 0, 4, 0)),
            description = "Leans the element back into the picture, like a floor or a wall.",
        ),
        ModSpec(
            ModType.ROLLING_SHUTTER, "Rolling shutter", ModGroup.DISTORT,
            listOf(f("amount", "Skew", 0f, 1f, 0.4f), n("speed", "Wobbles / loop", 1, 8, 2), b("jello", "Jello wobble", true), ch("axis", "Skews", 0, "Rows", "Columns"), n("waves", "Jello waves", 1, 8, 3, TrackHint.PLAIN)),
            description = "Phone camera skew and jello wobble.",
        ),
        ModSpec(
            ModType.TILE, "Tile / repeat", ModGroup.DISTORT,
            listOf(n("count", "Copies per side", 2, 16, 3, TrackHint.PLAIN), f("gap", "Gap", 0f, 1f, 0.1f, TrackHint.WIDTH), n("speed", "Scroll / loop", -4, 4, 1), ang("angle", "Scroll direction", 0f), b("mirror", "Mirror every other", false), ch("layout", "Layout", 0, "Grid", "Offset rows", "Offset columns"), ang("tilt", "Tilt each copy", 0f)),
            description = "A grid of copies filling the frame, scrolling seamlessly.",
        ),
        ModSpec(
            ModType.DISPLACE, "Displace by pattern", ModGroup.DISTORT,
            listOf(ch("pattern", "Pattern", 0, "Waves", "Noise", "Stripes", "Rings", "Checker", "Cells", "Spokes"), f("amount", "Strength", 0f, 1f, 0.4f), f("scale", "Pattern size", 0f, 1f, 0.4f, TrackHint.WIDTH), n("speed", "Moves / loop", -4, 4, 1), ang("angle", "Push direction", 0f)),
            description = "A pattern pushes the pixels around.",
        ),
        // ---- light & weather ------------------------------------------------------------------------
        ModSpec(
            ModType.GOD_RAYS, "God rays", ModGroup.LIGHT,
            listOf(n("rays", "Rays", 4, 32, 12, TrackHint.PLAIN), f("length", "Length", 0f, 1f, 0.7f, TrackHint.WIDTH), f("amount", "Strength", 0f, 1f, 0.5f), n("speed", "Turns / loop", -2, 2, 0), f("width", "Ray width", 0f, 1f, 0.4f, TrackHint.WIDTH), b("fromShape", "Rays from the element's shape", true), f("vary", "Uneven lengths", 0f, 1f, 0f), f("inner", "Start away from the light", 0f, 0.9f, 0f, TrackHint.WIDTH)),
            listOf(col("color", "Light color", 0xFFFFF2B0), col("color2", "Every other ray (see-through = same)", 0x00FF7AC8)),
            blend = ModBlend.ADD, anchorLabel = "Light center",
            description = "Shafts of light fanning out behind and around the element.",
        ),
        ModSpec(
            ModType.LIGHTNING, "Lightning arcs", ModGroup.LIGHT,
            listOf(n("arcs", "Arcs", 1, 12, 4, TrackHint.PLAIN), n("speed", "Flickers / loop", 1, 24, 8), f("width", "Thickness", 0f, 1f, 0.3f, TrackHint.WIDTH), f("jag", "Jaggedness", 0f, 1f, 0.5f, TrackHint.NOISE), f("reach", "Reach out", 0f, 1f, 0.3f, TrackHint.WIDTH), seed(),
                ch("path", "Arcs run", 0, "Around it", "Out from the middle", "Top to bottom", "Side to side"), f("glow", "Glow width", 0f, 3f, 1f, TrackHint.WIDTH, "×%.2f")),
            listOf(col("color", "Glow color", 0xFF7FD7FF), col("core", "Core color", 0xFFFFFFFF)),
            description = "Electric arcs crackling around the element.",
            blend = ModBlend.OVER,
        ),
        ModSpec(
            ModType.FLAME_OUTLINE, "Flame outline", ModGroup.LIGHT,
            listOf(
                f("height", "Flame height", 0f, 1f, 0.4f, TrackHint.HEIGHT), n("speed", "Flicker / loop", 1, 12, 4), f("detail", "Detail", 0f, 1f, 0.5f),
                ch("dir", "Direction", 0, "Up", "Down", "Left", "Right", "Free"),
                ParamSpec("rot", "Rotation", -180f, 180f, 0f, ParamKind.FLOAT, track = TrackHint.ANGLE, format = "%.0f°", visible = { k -> Math.round(k("dir")) == 4 }),
                f("sway", "Sway", 0f, 6f, 1f, TrackHint.PLAIN, "×%.2f"),
            ),
            listOf(col("inner", "Core", 0xFFFFE070), col("outer", "Tips", 0xFFFF3000), col("mid", "Middle (see-through = none)", 0x00FF8800)),
            blend = ModBlend.BEHIND,
            description = "Fire licking off the element's edges (up by default; Direction turns it, Free = up turned by the rotation).",
            direction = FLAME_DIR,
        ),
        ModSpec(
            ModType.FROST, "Frost / freeze", ModGroup.LIGHT,
            listOf(f("amount", "Frost", 0f, 1f, 0.6f), f("reach", "Reach in", 0f, 1f, 0.4f, TrackHint.WIDTH), f("tint", "Blue tint", 0f, 1f, 0.5f), n("speed", "Freezes / loop", 0, 4, 0), seed(),
                f("size", "Crystal size", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), ch("from", "Grows from", 0, "All edges", "Bottom", "Top", "Sides")),
            listOf(col("color", "Ice color", 0xFFD8F4FF)),
            description = "Ice crystals growing in from the edges.",
        ),
        ModSpec(
            ModType.SLIME, "Slime drip", ModGroup.LIGHT,
            listOf(n("drips", "Drips", 1, 16, 6, TrackHint.PLAIN), f("amount", "Length", 0f, 1f, 0.5f, TrackHint.HEIGHT), f("width", "Width", 0f, 1f, 0.4f, TrackHint.WIDTH), n("speed", "Drips / loop", 1, 4, 1), seed(),
                ch("from", "Drips from", 0, "Lower edge", "Upper edge"), f("blob", "Drop size", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f")),
            listOf(col("color", "Slime color", 0xFF7CFC3A), col("shine", "Shine", 0x8CFFFFFF)),
            description = "Goo dripping from the element's lower edge.",
            blend = ModBlend.OVER,
        ),
        ModSpec(
            ModType.WEATHER, "Snow / leaves / petals", ModGroup.OVERLAY,
            listOf(
                ch("kind", "Kind", 0, "Snow", "Leaves", "Petals", "Bubbles", "Confetti", "Hearts", "Stars", "Snowflakes", "Rain", "Ash"), n("count", "Amount", 5, 300, 40, TrackHint.PLAIN),
                n("speed", "Falls / loop", 1, 4, 1), f("wind", "Wind", -1f, 1f, 0.2f), f("size", "Size", 0f, 1f, 0.4f, TrackHint.WIDTH), ch("area", "Area", 0, "Whole frame", "On element"), seed(),
                ch("dir", "Direction", 0, "As usual", "Reversed"), f("sway", "Sway", 0f, 4f, 1f, TrackHint.PLAIN, "×%.2f"), n("spin", "Spin", 0, 4, 1), b("own", "My color for every kind", false),
            ),
            listOf(col("color", "Color (snow / bubbles)", 0xFFFFFFFF)),
            description = "Falling snow, leaves, petals or rising bubbles; loops seamlessly.",
            blend = ModBlend.OVER,
        ),
        ModSpec(
            ModType.REFLECTION, "Water reflection", ModGroup.LIGHT,
            listOf(f("gap", "Gap", 0f, 1f, 0f, TrackHint.HEIGHT), f("amount", "Strength", 0f, 1f, 0.5f), f("fade", "Fade length", 0f, 1f, 0.6f, TrackHint.HEIGHT), f("ripple", "Ripples", 0f, 1f, 0.4f), n("speed", "Ripples / loop", 0, 8, 2), f("wave", "Ripple spacing", 0.25f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
            listOf(col("tint", "Water tint (alpha = how much)", 0x404080C0)),
            description = "A mirrored copy below the element, rippling like water.",
            blend = ModBlend.BEHIND,
        ),
        ModSpec(
            ModType.CAUSTICS, "Underwater caustics", ModGroup.LIGHT,
            listOf(f("scale", "Size", 0f, 1f, 0.4f, TrackHint.WIDTH), f("amount", "Strength", 0f, 1f, 0.5f), n("speed", "Flows / loop", 1, 4, 1), f("tint", "Blue tint", 0f, 1f, 0.3f), ang("angle", "Turn", 0f), f("edge", "Line thinness", 0.2f, 0.85f, 0.55f)),
            listOf(col("color", "Light color", 0xFFBFF6FF), col("deep", "Water color", 0xFF0A3A6A)),
            blend = ModBlend.ADD, clip = true,
            description = "Dancing light patterns, as seen under water.",
        ),
        ModSpec(
            ModType.STARFIELD, "Starfield", ModGroup.OVERLAY,
            listOf(n("count", "Stars", 10, 300, 80, TrackHint.PLAIN), f("size", "Size", 0f, 1f, 0.3f, TrackHint.WIDTH), n("speed", "Twinkles / loop", 0, 8, 2), ch("motion", "Motion", 0, "Twinkle", "Fly through", "Drift"), seed(),
                ch("shape", "Shape", 0, "Dots", "Sparkles", "Five-point stars", "Hearts"), f("spikes", "Bright star spikes", 0f, 3f, 1f, TrackHint.PLAIN, "×%.2f"), b("colored", "Colorful", false),
                b("reverse", "Backwards", false).copy(visible = { k -> Math.round(k("motion")) != 0 }),
                b("vertical", "Drifts up and down", false).copy(visible = { k -> Math.round(k("motion")) == 2 })),
            listOf(col("color", "Star color", 0xFFFFFFFF), col("sky", "Sky (alpha = how much)", 0x00000000)),
            blend = ModBlend.BEHIND,
            description = "A night sky of twinkling stars (or flying through them).",
        ),
        // ---- camera ----------------------------------------------------------------------------------
        ModSpec(
            ModType.CAMERA_MOVE, "Camera move", ModGroup.CAMERA,
            listOf(f("zoom", "Zoom", -1f, 1f, 0.3f, TrackHint.WIDTH), f("pan", "Pan", 0f, 1f, 0.2f, TrackHint.WIDTH), ang("angle", "Pan direction", 0f), f("dutch", "Dutch angle", -45f, 45f, 0f, TrackHint.ANGLE, "%.0f°"), f("turn", "Rotate", -1f, 1f, 0f, TrackHint.ANGLE), n("speed", "Moves / loop", 1, 4, 1), b("pingPong", "There and back", true)),
            anchorLabel = "Zoom center",
            description = "Pans, zooms and turns everything it is on (on an FX Bundle at the top: the whole scene).",
        ),
        ModSpec(
            ModType.FOCUS_PULL, "Focus pull", ModGroup.CAMERA,
            listOf(f("amount", "Blur", 0f, 1f, 0.5f, TrackHint.SOFTNESS), n("speed", "Pulls / loop", 1, 4, 1), hold(0.3f), b("startSharp", "Starts sharp", true)),
            description = "Goes out of focus and back in (put it on background layers for depth of field).",
        ),
        ModSpec(
            ModType.SCREEN_SHAKE, "Screen shake", ModGroup.CAMERA,
            listOf(f("amount", "Shake", 0f, 1f, 0.4f, TrackHint.NOISE), n("speed", "Rate", 1, 24, 8), f("twist", "Twist", 0f, 1f, 0.3f, TrackHint.ANGLE), f("bursts", "In bursts", 0f, 1f, 0f, TrackHint.STROBE), f("border", "Blurred border", 0f, 1f, 0f), ch("axis", "Direction", 0, "All ways", "Side to side", "Up and down")),
            description = "Shakes everything it is on (an FX Bundle at the top: the whole frame). Blurred border 0: zoomed in just enough that no gap shows; above 0: the gaps filled with a blurred copy instead.",
        ),
        ModSpec(
            ModType.FILM_DAMAGE, "Old film", ModGroup.CAMERA,
            listOf(f("scratches", "Scratches", 0f, 1f, 0.5f), f("dust", "Dust", 0f, 1f, 0.5f), f("flicker", "Flicker", 0f, 1f, 0.4f, TrackHint.STROBE), f("weave", "Gate weave", 0f, 1f, 0.3f, TrackHint.NOISE), f("sepia", "Sepia", 0f, 1f, 0.6f), n("speed", "Changes / loop", 4, 24, 12), seed(),
                ch("lines", "Scratch direction", 0, "Upright", "Level"), f("grain", "Dust size", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
            description = "Scratches, dust, flicker and a jittery frame.",
        ),
        ModSpec(
            ModType.VHS, "VHS", ModGroup.CAMERA,
            listOf(f("bleed", "Color bleed", 0f, 1f, 0.5f), f("noise", "Tape noise", 0f, 1f, 0.4f, TrackHint.NOISE), f("tracking", "Tracking bar", 0f, 1f, 0.5f), n("speed", "Rolls / loop", 1, 4, 1), b("stamp", "Date stamp", true),
                f("barSize", "Tracking bar height", 0.02f, 0.3f, 0.06f, TrackHint.HEIGHT), ch("roll", "Bar moves", 0, "Down", "Up")),
            text = "PLAY ▶  12:00",
            description = "Washed-out tape look with a rolling tracking bar.",
        ),
        ModSpec(
            ModType.LIGHT_LEAK, "Light leak", ModGroup.CAMERA,
            listOf(f("amount", "Strength", 0f, 1f, 0.6f), f("size", "Size", 0f, 1f, 0.6f, TrackHint.WIDTH), n("speed", "Drifts / loop", 1, 4, 1), seed(), n("spots", "Glows", 1, 6, 2, TrackHint.PLAIN), f("pulse", "Pulsing", 0f, 1f, 0.25f, TrackHint.STROBE)),
            listOf(col("a", "Color 1", 0xFFFF6A00), col("b", "Color 2", 0xFFFF2D7A)),
            blend = ModBlend.SCREEN,
            description = "Warm film burn glowing in from the edge.",
        ),
        // ---- reactions & memes ---------------------------------------------------------------------
        ModSpec(
            ModType.EMOTION_MARK, "Emotion mark", ModGroup.REACTION,
            listOf(ch("kind", "Mark", 0, "Anger vein", "Sweat drop", "Blush", "Sparkle eyes", "Shock lines"), f("size", "Size", 0f, 1f, 0.4f, TrackHint.WIDTH), n("speed", "Pulses", 0, 8, 2), ang("angle", "Tilt", 0f), f("spread", "Gap between the pair", 0.2f, 3f, 1f, TrackHint.WIDTH)),
            listOf(col("color", "Color", 0xFFE0303A)),
            anchorLabel = "Where (for blush / eyes: between the eyes)",
            description = "Anime emotion marks: anger vein, sweat drop, blush, sparkle eyes, shock lines.",
            blend = ModBlend.OVER,
        ),
        ModSpec(
            ModType.SYMBOL_POP, "Symbol pop", ModGroup.REACTION,
            listOf(ch("symbol", "Symbol", 0, "!", "?", "…", "Zzz", "♪", "!?", "♥", "★", "!!!", "??", "\$", "♫", "✓", "✗"), f("size", "Size", 0f, 1f, 0.4f, TrackHint.WIDTH), n("speed", "Pops / loop", 1, 4, 1), f("float", "Float up", 0f, 1f, 0.3f, TrackHint.HEIGHT), f("wobble", "Rocking", 0f, 45f, 8f, TrackHint.ANGLE), n("count", "Symbols", 1, 5, 1, TrackHint.PLAIN)),
            listOf(col("color", "Color", 0xFF202020), col("outline", "Outline", 0xFFFFFFFF)),
            anchorLabel = "Where (default: above the element)",
            description = "A symbol popping up above the head.",
            blend = ModBlend.OVER,
        ),
        ModSpec(
            ModType.DIZZY, "Dizzy", ModGroup.REACTION,
            listOf(ch("kind", "Kind", 0, "Stars", "Birds", "Spirals", "Hearts", "Sparkles", "Flowers", "Moons"), n("count", "Count", 2, 16, 4, TrackHint.PLAIN), f("radius", "Radius", 0f, 1f, 0.4f, TrackHint.WIDTH), n("speed", "Turns / loop", -4, 4, 1), f("size", "Size", 0f, 1f, 0.4f, TrackHint.WIDTH), ang("angle", "Orbit tilt", 0f), f("flat", "Orbit height", 0f, 1f, 0.3f, TrackHint.HEIGHT), b("two", "Every other in a second color", false)),
            listOf(col("color", "Color", 0xFFFFD23F), col("color2", "Second color", 0xFFFF6A8A)),
            anchorLabel = "Center (default: above the element)",
            description = "Stars or birds circling the head.",
            blend = ModBlend.OVER,
        ),
        ModSpec(
            ModType.STEAM, "Steam puffs", ModGroup.REACTION,
            listOf(n("count", "Puffs", 1, 6, 2, TrackHint.PLAIN), f("size", "Size", 0f, 1f, 0.4f, TrackHint.WIDTH), n("speed", "Puffs / loop", 1, 8, 2), ang("angle", "Direction", -90f), f("fan", "Fan width", 0f, 4f, 1.2f, TrackHint.WIDTH), f("reach", "Travel", 1f, 10f, 4f, TrackHint.HEIGHT)),
            listOf(col("color", "Color", 0xFFFFFFFF)),
            anchorLabel = "Where (default: the top)",
            description = "Angry steam puffing out.",
            blend = ModBlend.OVER,
        ),
        ModSpec(
            ModType.IMPACT_FRAME, "Impact frame", ModGroup.REACTION,
            listOf(n("speed", "Hits / loop", 1, 4, 1), f("length", "Flash length", 0f, 1f, 0.3f, TrackHint.WIDTH), n("lines", "Lines", 8, 64, 32, TrackHint.PLAIN), b("invert", "Black & white", true), f("lineW", "Line thickness", 0.2f, 4f, 1f, TrackHint.WIDTH), f("clear", "Clear middle", 0.1f, 1.5f, 0.55f, TrackHint.WIDTH)),
            anchorLabel = "Focus point",
            description = "A manga impact frame: a black and white flash with radiating lines.",
        ),
        ModSpec(
            ModType.ACTION_BURST, "Action burst", ModGroup.REACTION,
            listOf(f("size", "Size", 0f, 1f, 0.5f, TrackHint.WIDTH), n("speed", "Pops / loop", 1, 4, 1), n("points", "Points", 6, 20, 12, TrackHint.PLAIN), ang("tilt", "Tilt", -12f), b("shake", "Shake", true), f("depth", "Inner edge", 0.2f, 0.85f, 0.55f, TrackHint.WIDTH), f("aspect", "Width", 0.5f, 2.5f, 1.25f, TrackHint.WIDTH)),
            listOf(col("fill", "Burst", 0xFFFFE13A), col("edge", "Edge", 0xFFE0301E), col("textColor", "Text", 0xFFE0301E)),
            text = "POW!", anchorLabel = "Where",
            description = "A comic burst with a word on it.",
            blend = ModBlend.OVER,
        ),
        ModSpec(
            ModType.SUNGLASSES, "Sunglasses drop", ModGroup.REACTION,
            listOf(f("size", "Size", 0f, 1f, 0.5f, TrackHint.WIDTH), n("speed", "Drops / loop", 1, 4, 1), hold(0.5f), b("pixel", "Pixel style", true), ang("angle", "Tilt", 0f), ch("from", "Comes from", 0, "Above", "The left", "The right", "Below")),
            listOf(col("color", "Glasses color", 0xFF000000)),
            anchorLabel = "Eyes (center between them)",
            description = "Sunglasses slide down onto the face.",
            blend = ModBlend.OVER,
        ),
        ModSpec(
            ModType.LASER_EYES, "Laser eyes", ModGroup.REACTION,
            listOf(f("spacing", "Eye distance", 0f, 1f, 0.3f, TrackHint.WIDTH), ang("angle", "Aim", 20f), f("width", "Beam width", 0f, 1f, 0.4f, TrackHint.WIDTH), n("speed", "Flickers / loop", 0, 16, 6), f("diverge", "Spread apart", -45f, 45f, 0f, TrackHint.ANGLE), f("length", "Beam length", 0.1f, 1f, 1f, TrackHint.WIDTH)),
            listOf(col("color", "Beam color", 0xFFFF2020), col("core", "Beam core", 0xFFFFFFFF)),
            anchorLabel = "Eyes (center between them)",
            description = "Glowing beams from the eyes.",
            blend = ModBlend.OVER,
        ),
        ModSpec(
            ModType.BASS_BOOST, "Bass boosted", ModGroup.MEME,
            listOf(f("amount", "Boost", 0f, 1f, 0.7f), n("speed", "Beats / loop", 1, 8, 4), f("shake", "Shake on the beat", 0f, 1f, 0f)),
            description = "Blown-out colors and a pulsing bulge on every beat.",
        ),
        ModSpec(
            ModType.THUMB_SHOCK, "Thumbnail shock", ModGroup.MEME,
            listOf(f("size", "Circle size", 0f, 1f, 0.3f, TrackHint.WIDTH), f("zoom", "Zoom in", 0f, 1f, 0.3f, TrackHint.WIDTH), b("arrow", "Arrow", true), n("speed", "Pulses", 0, 8, 2), ch("shape", "Mark", 0, "Oval", "Circle", "Box"), ang("angle", "Arrow turned by", 0f)),
            listOf(col("color", "Color", 0xFFFF1A1A)),
            anchorLabel = "The thing to circle",
            description = "A red circle, an arrow and a zoom on one spot.",
        ),
        ModSpec(
            ModType.CURSED, "Cursed", ModGroup.MEME,
            listOf(f("amount", "Cursedness", 0f, 1f, 0.6f), n("speed", "Wobbles / loop", 0, 8, 1), ch("warp", "Warp", 0, "Bulge", "Pinch", "Twirl")),
            description = "Smeared, bulged and crushed to a low resolution.",
        ),
        ModSpec(
            ModType.LOW_RES, "144p", ModGroup.MEME,
            listOf(n("lines", "Resolution (lines)", 24, 240, 72, TrackHint.PLAIN), f("amount", "Compression", 0f, 1f, 0.5f)),
            description = "Tiny resolution with blocky compression.",
        ),
        ModSpec(
            ModType.BIG_EYES, "Big eyes", ModGroup.MEME,
            listOf(f("spacing", "Eye distance", 0f, 1f, 0.3f, TrackHint.WIDTH), f("size", "Eye size", 0f, 1f, 0.3f, TrackHint.WIDTH), f("amount", "Bulge", 0f, 1f, 0.6f), n("speed", "Pulses", 0, 8, 0), ang("angle", "Head tilt", 0f), ch("which", "Which eyes", 0, "Both", "Left only", "Right only")),
            anchorLabel = "Eyes (center between them)",
            description = "Two bulges that make the eyes huge.",
        ),
        ModSpec(
            ModType.REC_FRAME, "REC viewfinder", ModGroup.MEME,
            listOf(f("margin", "Margin", 0f, 1f, 0.3f, TrackHint.WIDTH), n("speed", "Blinks / loop", 1, 8, 2), b("timer", "Timer", true), ch("style", "Style", 0, "Corners", "Full frame", "Corners and crosshair"), f("lineW", "Line thickness", 0.3f, 4f, 1f, TrackHint.WIDTH)),
            listOf(col("color", "Color", 0xFFFFFFFF)),
            text = "REC",
            description = "Camera corner brackets, a blinking REC dot and a running timer.",
            blend = ModBlend.OVER,
        ),
        ModSpec(
            ModType.PHOTO_FRAME, "Frame", ModGroup.MEME,
            listOf(ch("kind", "Frame", 0, "Polaroid", "TV set", "Phone", "Postage stamp"), f("size", "Border", 0f, 1f, 0.5f, TrackHint.WIDTH), ang("angle", "Tilt", 0f)),
            listOf(col("color", "Frame color", 0xFFF8F6F0)),
            text = "",
            description = "Puts everything in a photo frame, TV set, phone or stamp.",
        ),
        ModSpec(
            ModType.KEN_BURNS, "Ken Burns", ModGroup.CAMERA,
            listOf(f("zoom", "Zoom", 0f, 1f, 0.3f, TrackHint.WIDTH), ang("angle", "Pan direction", 30f), f("pan", "Pan", 0f, 1f, 0.3f, TrackHint.WIDTH), f("vignette", "Vignette", 0f, 1f, 0.4f), f("turn", "Tilts", -20f, 20f, 0f, TrackHint.ANGLE, "%.0f°")),
            listOf(col("edge", "Vignette color", 0xFF000000)),
            description = "A slow documentary zoom and pan with a vignette (zooms out again to loop).",
        ),
    ) + MoreTextSpecs.specs + MoreTextSpecs2.specs + MoreTextSpecs3.specs
}
