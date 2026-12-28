package com.subspace.stickerlab.data

/**
 * The Border effects (their own tab of the add-effect menu, drawn by anim/GenFxBorders.kt): 40 border
 * patterns, one effect each; colors, motion and Rainbow are settings. The [EffectType]s are named
 * BORDER_<pattern> (the enum lists them in this order).
 */
object BorderSets {
    /** [spacing]: the "Spacing" setting at first (0 = the units touch); [main] / [accent]: the colors at first. */
    class Pattern(
        val key: String, val label: String, val cat: FxCat, val spacing: Float = 0.3f,
        val main: Long = 0xFFFFFFFF, val accent: Long = 0xFF2B2B33,
    )

    val MOTIONS = listOf("Still", "March", "Pulse", "Twinkle", "Chase")

    val PATTERNS: List<Pattern> = listOf(
        Pattern("LINE", "Line", FxCat.BORDER_LINES, 0f),
        Pattern("DOUBLE", "Double line", FxCat.BORDER_LINES, 0f),
        Pattern("TRIPLE", "Triple line", FxCat.BORDER_LINES, 0f),
        Pattern("DASH", "Dashes", FxCat.BORDER_LINES, 0.3f),
        Pattern("NEON", "Neon tube", FxCat.BORDER_LINES, 0f, main = 0xFF29F2FF, accent = 0xFFFF2BD6),
        Pattern("GLOW", "Soft glow", FxCat.BORDER_LINES, 0f, main = 0xFF29F2FF, accent = 0xFFFF2BD6),

        Pattern("WAVE", "Wave", FxCat.BORDER_WAVES, 0.5f),
        Pattern("ZIGZAG", "Zigzag", FxCat.BORDER_WAVES, 0.4f),
        Pattern("SQUARE_WAVE", "Square wave", FxCat.BORDER_WAVES, 0.4f),
        Pattern("SCALLOP", "Scallops", FxCat.BORDER_WAVES, 0.3f),
        Pattern("ROPE", "Rope", FxCat.BORDER_WAVES, 0.5f),

        Pattern("DOTS", "Dots", FxCat.BORDER_SHAPES),
        Pattern("SQUARES", "Squares", FxCat.BORDER_SHAPES),
        Pattern("DIAMONDS", "Diamonds", FxCat.BORDER_SHAPES),
        Pattern("TRIANGLES", "Triangles", FxCat.BORDER_SHAPES, 0.1f),
        Pattern("HEXAGONS", "Hexagons", FxCat.BORDER_SHAPES, 0.15f),
        Pattern("RINGS", "Rings", FxCat.BORDER_SHAPES),
        Pattern("PIXELS", "Pixels", FxCat.BORDER_SHAPES, 0.15f),
        Pattern("CROSSES", "Crosses", FxCat.BORDER_SHAPES),

        Pattern("CHEVRONS", "Chevrons", FxCat.BORDER_EDGES, 0.1f),
        Pattern("ARROWS", "Arrows", FxCat.BORDER_EDGES, 0.2f),
        Pattern("SPIKES", "Spikes", FxCat.BORDER_EDGES, 0f),
        Pattern("TEETH", "Castle teeth", FxCat.BORDER_EDGES, 0f),
        Pattern("TICKET", "Stamp edge", FxCat.BORDER_EDGES, 0f),
        Pattern("TICKS", "Ruler ticks", FxCat.BORDER_EDGES, 0.1f),

        Pattern("HEARTS", "Hearts", FxCat.BORDER_CUTE, main = 0xFFFF5C8A, accent = 0xFFFFB3C8),
        Pattern("STARS", "Stars", FxCat.BORDER_CUTE, main = 0xFFFFD34D, accent = 0xFFFF9F1C),
        Pattern("SPARKLES", "Sparkles", FxCat.BORDER_CUTE, 0.5f, main = 0xFFFFF4C2, accent = 0xFFFFD34D),
        Pattern("FLOWERS", "Flowers", FxCat.BORDER_CUTE, main = 0xFFFFB3D1, accent = 0xFFFFD34D),
        Pattern("MOONS", "Moons", FxCat.BORDER_CUTE, main = 0xFFFFE9A8, accent = 0xFF8B6CFF),
        Pattern("BUBBLES", "Bubbles", FxCat.BORDER_CUTE, 0.4f, main = 0xFFBFF0FF, accent = 0xFFFFFFFF),

        Pattern("LEAVES", "Leaves", FxCat.BORDER_NATURE, 0.1f, main = 0xFF5CC85C, accent = 0xFF2E7D32),
        Pattern("FLAMES", "Flames", FxCat.BORDER_NATURE, 0.1f, main = 0xFFFF8A1F, accent = 0xFFFFE066),
        Pattern("BOLTS", "Lightning", FxCat.BORDER_NATURE, 0.2f, main = 0xFFFFE14D, accent = 0xFF2B2B33),
        Pattern("GEMS", "Gems", FxCat.BORDER_NATURE, 0.2f, main = 0xFF4DD8FF, accent = 0xFFFFFFFF),
        Pattern("LINKS", "Chain", FxCat.BORDER_NATURE, 0f, main = 0xFFC9CED6, accent = 0xFF8A919C),

        Pattern("FILM", "Film strip", FxCat.BORDER_BANDS, 0.1f, main = 0xFF1E1E24, accent = 0xFFFFFFFF),
        Pattern("CHECKER", "Checkerboard", FxCat.BORDER_BANDS, 0f),
        Pattern("CANDY", "Candy stripes", FxCat.BORDER_BANDS, 0f, main = 0xFFFF4D6D, accent = 0xFFFFFFFF),
        Pattern("BRACKETS", "Corner brackets", FxCat.BORDER_BANDS, 0f),
    )


    /** The second set: 100 more borders, each its own look (not variants of the first 40); drawn by anim/GenFxBorders[A-E].kt. */
    val MORE: List<Pattern> = listOf(
        Pattern("VIG_SOFT", "Soft vignette", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFF000000, accent = 0xFF000000),
        Pattern("VIG_HARD", "Tight vignette", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFF000000, accent = 0xFF000000),
        Pattern("VIG_SPOTLIGHT", "Spotlight", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFF000000, accent = 0xFF000000),
        Pattern("VIG_SQUARE", "Rounded-box vignette", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFF000000, accent = 0xFF000000),
        Pattern("VIG_COLOR", "Colored vignette", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFFFF2E7E, accent = 0xFF3B1E8F),
        Pattern("VIG_DREAMY", "Dreamy white fade", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFFFFFFFF, accent = 0xFFFFE6F2),
        Pattern("VIG_EDGE_BLUR", "Edge blur", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFFFFFFFF, accent = 0xFFFFFFFF),
        Pattern("VIG_TUNNEL", "Tunnel vision", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFF000000, accent = 0xFF1B1B2F),
        Pattern("VIG_IRIS", "Iris pinhole", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFF000000, accent = 0xFF000000),
        Pattern("VIG_KEYHOLE", "Keyhole", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFF000000, accent = 0xFF000000),
        Pattern("VIG_CORNERS", "Dark corners", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFF000000, accent = 0xFF000000),
        Pattern("VIG_CINEMA", "Top & bottom shade", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFF000000, accent = 0xFF000000),
        Pattern("VIG_SIDES", "Side shade", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFF000000, accent = 0xFF000000),
        Pattern("VIG_BREATH", "Breathing vignette", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFF000000, accent = 0xFF000000),
        Pattern("VIG_CANDLE", "Candle flicker", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFFFFB347, accent = 0xFF1A0A00),
        Pattern("VIG_SEPIA", "Aged photo edge", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFF8A5A2B, accent = 0xFF3B2410),
        Pattern("VIG_DESAT", "Fading color", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFF808080, accent = 0xFF808080),
        Pattern("VIG_FROST", "Frosted edge", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFFE6F6FF, accent = 0xFF9BD3F5),
        Pattern("VIG_GRAIN", "Grainy vignette", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFF000000, accent = 0xFF000000),
        Pattern("VIG_SWEEP", "Moving spotlight", FxCat.BORDER_VIGNETTE, 0.3f, main = 0xFF000000, accent = 0xFFFFF2B0),
        Pattern("GLO_HALO", "Soft halo", FxCat.BORDER_GLOWS, 0.3f, main = 0xFFFFFFFF, accent = 0xFFBFE9FF),
        Pattern("GLO_PULSE", "Pulsing aura", FxCat.BORDER_GLOWS, 0.3f, main = 0xFFB388FF, accent = 0xFF29F2FF),
        Pattern("GLO_RAINBOW", "Rainbow glow", FxCat.BORDER_GLOWS, 0.3f, main = 0xFFFF5252, accent = 0xFF5252FF),
        Pattern("GLO_FIRE", "Fire rim", FxCat.BORDER_GLOWS, 0.3f, main = 0xFFFF8A1F, accent = 0xFFFFE066),
        Pattern("GLO_ICE", "Ice rim", FxCat.BORDER_GLOWS, 0.3f, main = 0xFFBFF0FF, accent = 0xFF4DA3FF),
        Pattern("GLO_ELECTRIC", "Electric arcs", FxCat.BORDER_GLOWS, 0.3f, main = 0xFF9BE8FF, accent = 0xFFFFFFFF),
        Pattern("GLO_PLASMA", "Plasma band", FxCat.BORDER_GLOWS, 0.3f, main = 0xFFFF2BD6, accent = 0xFF29F2FF),
        Pattern("GLO_SUNRISE", "Sunrise light", FxCat.BORDER_GLOWS, 0.3f, main = 0xFFFFB347, accent = 0xFFFF4D6D),
        Pattern("GLO_LEAK", "Light leak edge", FxCat.BORDER_GLOWS, 0.3f, main = 0xFFFF6A3D, accent = 0xFFFFD0A0),
        Pattern("GLO_LASER", "Laser line", FxCat.BORDER_GLOWS, 0.3f, main = 0xFFFF2E4D, accent = 0xFFFFFFFF),
        Pattern("GLO_SCANNER", "Scanner bar", FxCat.BORDER_GLOWS, 0.3f, main = 0xFF29F2A8, accent = 0xFFFFFFFF),
        Pattern("GLO_HOLO", "Hologram edge", FxCat.BORDER_GLOWS, 0.3f, main = 0xFF29F2FF, accent = 0xFFB388FF),
        Pattern("GLO_DUAL", "Dual neon", FxCat.BORDER_GLOWS, 0.3f, main = 0xFFFF2BD6, accent = 0xFF29F2FF),
        Pattern("GLO_BLOOM", "Bloom bleed", FxCat.BORDER_GLOWS, 0.3f, main = 0xFFFFFFFF, accent = 0xFFFFE9A8),
        Pattern("GLO_GLINTS", "Edge glints", FxCat.BORDER_GLOWS, 0.3f, main = 0xFFFFFFFF, accent = 0xFFFFE066),
        Pattern("GLO_FLARE", "Corner flares", FxCat.BORDER_GLOWS, 0.3f, main = 0xFFFFE9A8, accent = 0xFFFF8A1F),
        Pattern("GLO_UNDER", "Underglow", FxCat.BORDER_GLOWS, 0.3f, main = 0xFF8B6CFF, accent = 0xFF29F2FF),
        Pattern("GLO_AURORA", "Aurora curtain", FxCat.BORDER_GLOWS, 0.3f, main = 0xFF3DFFA8, accent = 0xFF8B6CFF),
        Pattern("GLO_MOON", "Moonlight", FxCat.BORDER_GLOWS, 0.3f, main = 0xFFDDE8FF, accent = 0xFF6B7FD6),
        Pattern("GLO_RING", "Lightning ring", FxCat.BORDER_GLOWS, 0.3f, main = 0xFFFFE14D, accent = 0xFFFFFFFF),
        Pattern("TEX_HATCH_DIAG", "Diagonal hatching", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFF222222, accent = 0xFF222222),
        Pattern("TEX_HATCH_CROSS", "Cross hatching", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFF222222, accent = 0xFF222222),
        Pattern("TEX_HATCH_CONTOUR", "Contour hatching", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFF222222, accent = 0xFF222222),
        Pattern("TEX_STIPPLE", "Stipple shading", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFF222222, accent = 0xFF222222),
        Pattern("TEX_HALFTONE", "Halftone fade", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFF222222, accent = 0xFFFFFFFF),
        Pattern("TEX_SCRIBBLE", "Pencil scribble", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFF3A3A3A, accent = 0xFF3A3A3A),
        Pattern("TEX_SMUDGE", "Dirty smudges", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFF3B2F2A, accent = 0xFF3B2F2A),
        Pattern("TEX_SPLATTER", "Paint splatter", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFFFF4D6D, accent = 0xFF29B6F6),
        Pattern("TEX_MUD", "Mud splash", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFF5A3E2B, accent = 0xFF3B2A1E),
        Pattern("TEX_DUST", "Dusty edge", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFFD9CBB0, accent = 0xFFB8A888),
        Pattern("TEX_SCRATCHES", "Scratches", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFFFFFFFF, accent = 0xFFCCCCCC),
        Pattern("TEX_CRACKS", "Cracks", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFF1E1E1E, accent = 0xFF1E1E1E),
        Pattern("TEX_TORN", "Torn paper", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFFF5EBD7, accent = 0xFFD9C9A8),
        Pattern("TEX_BURNT", "Burnt edge", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFFFF6A00, accent = 0xFF1A0A00),
        Pattern("TEX_STAIN", "Water stains", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFF9C7A4A, accent = 0xFFC8A872),
        Pattern("TEX_RUST", "Rust", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFFB5532A, accent = 0xFF6B2E14),
        Pattern("TEX_MOSS", "Moss & lichen", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFF5CA85C, accent = 0xFF2E6B3A),
        Pattern("TEX_INK", "Ink bleed", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFF1A1A2E, accent = 0xFF3B3B5E),
        Pattern("TEX_WATERCOLOR", "Watercolor edge", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFF6BC5FF, accent = 0xFFFF9EC7),
        Pattern("TEX_CHALK", "Chalk smear", FxCat.BORDER_GRUNGE, 0.3f, main = 0xFFFFFFFF, accent = 0xFFE0E0E0),
        Pattern("PAT_GREEK", "Greek key", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFFE6C06A, accent = 0xFF3A2E14),
        Pattern("PAT_TARTAN", "Tartan", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFFC8102E, accent = 0xFF0B3D2E),
        Pattern("PAT_HOUNDS", "Houndstooth", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFF222222, accent = 0xFFFFFFFF),
        Pattern("PAT_ARGYLE", "Argyle", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFF2E5AAC, accent = 0xFFE8C547),
        Pattern("PAT_POLKA", "Polka band", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFFFF4D6D, accent = 0xFFFFF4E6),
        Pattern("PAT_GINGHAM", "Gingham", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFFE53935, accent = 0xFFFFFFFF),
        Pattern("PAT_HERRING", "Herringbone", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFF8B5A2B, accent = 0xFFD2A679),
        Pattern("PAT_SCALES", "Fish scales", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFF29B6F6, accent = 0xFF0277BD),
        Pattern("PAT_WEAVE", "Basket weave", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFFC49A5A, accent = 0xFF8B6B3A),
        Pattern("PAT_BRICKS", "Brick wall", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFFB5532A, accent = 0xFFE0D8C8),
        Pattern("PAT_TRIBAL", "Tribal zigzag", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFFFFB347, accent = 0xFF2B1B12),
        Pattern("PAT_MEANDER", "Wave meander", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFF4DA3FF, accent = 0xFFFFFFFF),
        Pattern("PAT_RIBBON", "Woven ribbons", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFFFF6FA8, accent = 0xFFFFFFFF),
        Pattern("PAT_LACE", "Lace", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFFFFFFFF, accent = 0xFFFFE6F2),
        Pattern("PAT_FLEUR", "Fleur ornament", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFFD4AF37, accent = 0xFF3A2E14),
        Pattern("PAT_DECO", "Art deco", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFFD4AF37, accent = 0xFF14102B),
        Pattern("PAT_STRIPES", "Racing stripes", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFFFFFFFF, accent = 0xFFE53935),
        Pattern("PAT_SEIGAIHA", "Seigaiha waves", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFF4DA3FF, accent = 0xFFFFFFFF),
        Pattern("PAT_MOSAIC", "Mosaic tiles", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFF29B6F6, accent = 0xFFFFB347),
        Pattern("PAT_MEMPHIS", "Memphis confetti", FxCat.BORDER_PATTERNS, 0.3f, main = 0xFFFF4D9D, accent = 0xFF29F2FF),
        Pattern("FRM_THIN", "Thin frame", FxCat.BORDER_FRAMES, 0.3f, main = 0xFFFFFFFF, accent = 0xFF2B2B33),
        Pattern("FRM_THICK", "Thick frame", FxCat.BORDER_FRAMES, 0.3f, main = 0xFF2B2B33, accent = 0xFFFFFFFF),
        Pattern("FRM_MAT", "Passepartout mat", FxCat.BORDER_FRAMES, 0.3f, main = 0xFFF5F0E6, accent = 0xFFBDB5A5),
        Pattern("FRM_POLAROID", "Polaroid", FxCat.BORDER_FRAMES, 0.3f, main = 0xFFFFFFFF, accent = 0xFFDDDDDD),
        Pattern("FRM_PHOTO_CORNERS", "Photo corners", FxCat.BORDER_FRAMES, 0.3f, main = 0xFF2B2B33, accent = 0xFFFFFFFF),
        Pattern("FRM_WOOD", "Wooden frame", FxCat.BORDER_FRAMES, 0.3f, main = 0xFF8B5A2B, accent = 0xFF5A3A1A),
        Pattern("FRM_GOLD", "Gallery gold", FxCat.BORDER_FRAMES, 0.3f, main = 0xFFD4AF37, accent = 0xFF7A5A12),
        Pattern("FRM_BEVEL", "Bevel 3D", FxCat.BORDER_FRAMES, 0.3f, main = 0xFFCCCCCC, accent = 0xFF555555),
        Pattern("FRM_INSET", "Inset shadow", FxCat.BORDER_FRAMES, 0.3f, main = 0xFF000000, accent = 0xFF000000),
        Pattern("FRM_NOTCH", "Notched corners", FxCat.BORDER_FRAMES, 0.3f, main = 0xFFFFFFFF, accent = 0xFF2B2B33),
        Pattern("PLY_TAPE", "Scrapbook tape", FxCat.BORDER_PLAYFUL, 0.3f, main = 0xFFFFE066, accent = 0xFFFF9EC7),
        Pattern("PLY_STICKER", "Sticker outline", FxCat.BORDER_PLAYFUL, 0.3f, main = 0xFFFFFFFF, accent = 0xFFDDDDDD),
        Pattern("PLY_COMIC", "Comic panel", FxCat.BORDER_PLAYFUL, 0.3f, main = 0xFF111111, accent = 0xFFFFFFFF),
        Pattern("PLY_CLOUD", "Cloud edge", FxCat.BORDER_PLAYFUL, 0.3f, main = 0xFFFFFFFF, accent = 0xFFBFE9FF),
        Pattern("PLY_BLOB", "Wobbly blob", FxCat.BORDER_PLAYFUL, 0.3f, main = 0xFFFF6FA8, accent = 0xFFFFFFFF),
        Pattern("PLY_DOODLE", "Doodle line", FxCat.BORDER_PLAYFUL, 0.3f, main = 0xFF2B2B33, accent = 0xFFFF4D6D),
        Pattern("PLY_BUNTING", "Party bunting", FxCat.BORDER_PLAYFUL, 0.3f, main = 0xFFFF4D6D, accent = 0xFFFFE066),
        Pattern("PLY_MARQUEE", "Marquee bulbs", FxCat.BORDER_PLAYFUL, 0.3f, main = 0xFFFFE066, accent = 0xFFFF9F1C),
        Pattern("PLY_PINKING", "Pinking shears", FxCat.BORDER_PLAYFUL, 0.3f, main = 0xFFFFFFFF, accent = 0xFF2B2B33),
        Pattern("PLY_CRAYON", "Crayon frame", FxCat.BORDER_PLAYFUL, 0.3f, main = 0xFFFF8A1F, accent = 0xFF29B6F6),
    )

    /** The type name of [p] (what [EffectType] must list, in this order). */
    fun typeName(p: Pattern) = "BORDER_${p.key}"

    private val catByName: Map<String, FxCat> by lazy { (PATTERNS + MORE).associate { typeName(it) to it.cat } }

    fun isBorder(t: EffectType) = t.name.startsWith("BORDER_")

    fun catOf(t: EffectType): FxCat = catByName[t.name] ?: FxCat.BORDER_LINES
}
