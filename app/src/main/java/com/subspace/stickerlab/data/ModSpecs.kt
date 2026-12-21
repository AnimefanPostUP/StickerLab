package com.subspace.stickerlab.data

import kotlinx.serialization.Serializable

/** How a slider's track looks (mapped to the UI's slider tracks). */
enum class TrackHint { PLAIN, SPEED, ANGLE, HUE, WIDTH, HEIGHT, NOISE, RAINBOW, STROBE, INVERT, SATURATION, EXPOSURE, CONTRAST, SOFTNESS, OPACITY }

enum class ParamKind { FLOAT, INT, CHOICE, BOOL }

/** One number of an effect / particle system: range, default and how it is edited. */
data class ParamSpec(
    val key: String,
    val label: String,
    val min: Float,
    val max: Float,
    val default: Float,
    val kind: ParamKind = ParamKind.FLOAT,
    val options: List<String> = emptyList(),
    val track: TrackHint = TrackHint.PLAIN,
    /** Shown only when this returns true for the current values. */
    val visible: ((key: (String) -> Float) -> Boolean)? = null,
    val format: String? = null,
) {
    val span get() = (max - min).takeIf { it != 0f } ?: 1f
    fun clamp(v: Float): Float {
        val c = v.coerceIn(min, max)
        return if (kind == ParamKind.FLOAT) c else Math.round(c).toFloat()
    }
}

/** [hidden] = edited by an effect's own editor (gradient stops), not as a color row. */
data class ColorSpec(val key: String, val label: String, val default: Int, val hidden: Boolean = false)

enum class ModGroup(val label: String) {
    COLOR("Color"), FILTER("Filters"), STYLIZE("Stylize"), MATERIAL("Material"), LIGHT("Light & shape"), DISTORT("Distort"),
    TRANSITION("Transitions"), OVERLAY("Overlay"), CAMERA("Camera"), REACTION("Reactions"), MEME("Meme"),
    /** Only for Text elements: they change the letters themselves (see [ModType.isText]). */
    TEXT("Text"),
    /** Patterns over the frame (their own tab of the add menu: Pattern and the Background variations). */
    BACKGROUND("Backgrounds"),
}

/**
 * A direction choice of an effect ([key]) that the renderer draws natively at option [native]
 * (the horizontal one); option [free] = turned by the "rot" value, [fixed] = options drawn by
 * turning the native one by that many degrees.
 */
data class DirSpec(val key: String, val native: Int, val free: Int, val fixed: Map<Int, Float> = emptyMap())

/**
 * The direction of the fire, glow and smear effects: a "dir" choice of Up, Down, Left, Right, Free
 * (+ "rot"). They are drawn going up; the others are that turned (Free: up turned by "rot").
 */
val FLAME_DIR = DirSpec("dir", native = 0, free = 4, fixed = mapOf(1 to 180f, 2 to -90f, 3 to 90f))

/** Everything the editor and the renderer need to know about one effect type. */
data class ModSpec(
    val type: ModType,
    val label: String,
    val group: ModGroup,
    val params: List<ParamSpec> = emptyList(),
    val colors: List<ColorSpec> = emptyList(),
    /** Default text (null = no text). */
    val text: String? = null,
    val blend: ModBlend = ModBlend.REPLACE,
    val clip: Boolean = false,
    /** What the anchor means for this effect (null = no anchor). */
    val anchorLabel: String? = null,
    val description: String = "",
    /** Its direction can be turned freely (see [DirSpec]). */
    val direction: DirSpec? = null,
) {
    fun param(key: String) = params.firstOrNull { it.key == key }
    fun color(key: String) = colors.firstOrNull { it.key == key }

    /**
     * The effect animates "speed" times per loop, so a speed curve can shape it. Not the ones that
     * follow the element's motion (trail, motion blur, afterimage, bend): warping their time would
     * pull them away from the motion.
     */
    val timed: Boolean
        get() = type !in UNTIMED && params.any { it.key == "speed" }

    private companion object {
        val UNTIMED = setOf(ModType.TRAIL, ModType.MOTION_BLUR, ModType.AFTERIMAGE, ModType.BEND, ModType.COLOR_KEY)
    }
}

private fun f(key: String, label: String, min: Float, max: Float, def: Float, track: TrackHint = TrackHint.PLAIN, format: String? = null) =
    ParamSpec(key, label, min, max, def, ParamKind.FLOAT, track = track, format = format)

private fun n(key: String, label: String, min: Int, max: Int, def: Int, track: TrackHint = TrackHint.SPEED) =
    ParamSpec(key, label, min.toFloat(), max.toFloat(), def.toFloat(), ParamKind.INT, track = track, format = "%.0f")

/** The particles' blend choices (label, mode), in the order of the "blend" value. */
val PARTICLE_BLENDS: List<Pair<String, android.graphics.BlendMode?>> = listOf(
    "Normal" to null,
    "Add (light)" to android.graphics.BlendMode.PLUS,
    "Screen" to android.graphics.BlendMode.SCREEN,
    "Multiply" to android.graphics.BlendMode.MULTIPLY,
    "Overlay" to android.graphics.BlendMode.OVERLAY,
    "Lighten" to android.graphics.BlendMode.LIGHTEN,
    "Darken" to android.graphics.BlendMode.DARKEN,
    "Difference" to android.graphics.BlendMode.DIFFERENCE,
)

/** The particles' blend as chosen: the "blend" value, or Add when only the old "additive" switch is on. */
fun particleBlendIndex(el: Element): Int {
    val i = Math.round(el.particle("blend")).coerceIn(0, PARTICLE_BLENDS.size - 1)
    return if (i == 0 && el.particle("additive") > 0.5f) 1 else i
}

private fun ch(key: String, label: String, def: Int, vararg options: String) =
    ParamSpec(key, label, 0f, (options.size - 1).toFloat(), def.toFloat(), ParamKind.CHOICE, options.toList())

private fun b(key: String, label: String, def: Boolean) =
    ParamSpec(key, label, 0f, 1f, if (def) 1f else 0f, ParamKind.BOOL)

private fun col(key: String, label: String, def: Long) = ColorSpec(key, label, def.toInt())

/** A value edited by an effect's own editor (gradient stops, curve points), not as a slider. */
private fun hidden(key: String, min: Float, max: Float, def: Float, kind: ParamKind = ParamKind.FLOAT) =
    ParamSpec(key, key, min, max, def, kind, visible = { false })

/** Gradient stops: [Gradients.MAX_STOPS] positions "s<i>" and colors "c<i>", "n" of them used. */
private val GRADIENT_DEFAULT_COLORS = longArrayOf(0xFFFF3D7F, 0xFFFFC23D, 0xFF3DD9FF, 0xFF7C4DFF, 0xFF00E676, 0xFFFFFFFF, 0xFF000000, 0xFFFF6D00)
private fun gradientStops(): Pair<List<ParamSpec>, List<ColorSpec>> {
    val n = Gradients.MAX_STOPS
    val params = listOf(hidden("n", 2f, n.toFloat(), 3f, ParamKind.INT)) +
        (0 until n).map { i -> hidden("s$i", 0f, 1f, if (i < 3) i / 2f else i / (n - 1f)) }
    val colors = (0 until n).map { i -> ColorSpec("c$i", "Stop ${i + 1}", GRADIENT_DEFAULT_COLORS[i].toInt(), hidden = true) }
    return params to colors
}

/** Curve points: per channel ("m" all, "r", "g", "b") "<ch>n" points "<ch>x<i>" / "<ch>y<i>" (see [Curves]). */
private fun curvePoints(): List<ParamSpec> = Curves.CHANNELS.flatMap { ch ->
    listOf(hidden("${ch}n", 2f, Curves.MAX_POINTS.toFloat(), 2f, ParamKind.INT)) +
        (0 until Curves.MAX_POINTS).flatMap { i ->
            val d = when (i) { 0 -> 0f; 1 -> 1f; else -> 0.5f }
            listOf(hidden("${ch}x$i", 0f, 1f, d), hidden("${ch}y$i", 0f, 1f, d))
        }
}

@Serializable
enum class ModType {
    ADJUST, COLOR_KEY, HUE_CYCLE, STROBE, INVERT_FLASH, TINT_PULSE, RAINBOW, PATTERN, POSTERIZE, GRADIENT_MAP,
    GLOW, OUTLINE, SHADOW, SHINE, SCANLINES, VIGNETTE,
    PIXELATE, WAVE, RGB_SPLIT, GLITCH, ZOOM_BLUR, BLUR,
    SPEED_LINES, RAIN, SPARKLES, TRAIL, CAPTION, HEARTS,
    DEEP_FRY, VAPORWAVE, TRIGGERED, JPEG,
    MOTION_BLUR, AFTERIMAGE,
    BEND,
    MIRROR, KALEIDOSCOPE,
    GRADIENT, CURVES, NOISE, GLARE, LENS_FLARE, PHOTO_FILTER, THRESHOLD,
    LED, SCREEN, FUZZ, FOG, FISHEYE, TWIRL, RIPPLE, INFINITE_ZOOM,
    TEXT_WAVE, TEXT_JUMP, TEXT_TYPE, TEXT_SHAKE, TEXT_RAINBOW, TEXT_POP,
    TEXT_FADE, TEXT_SPIN, TEXT_SWING, TEXT_SCATTER, TEXT_FLICKER, TEXT_GRADIENT, TEXT_DROP,
    // ---- added later (MoreModSpecs) ----
    HALFTONE, DITHER, RETRO_PALETTE, EMBOSS, SHARPEN, SKETCH, TOON, OIL_PAINT, CROSSHATCH, STAINED_GLASS, ASCII_ART, SELF_MOSAIC, VISION,
    HOLO_FOIL, GLITTER, CHROME, GLASS, INNER_GLOW, RIM_LIGHT, EXTRUDE, LONG_SHADOW, PAPER_STICKER, PEEL_CORNER,
    DISSOLVE, WIPE, SHATTER, DISINTEGRATE, DRAW_ON, SCAN_REVEAL,
    DRIP, HEAT_HAZE, PIXEL_SORT, DATAMOSH, SLIT_SCAN, FEEDBACK, POLAR, PERSPECTIVE, ROLLING_SHUTTER, TILE, DISPLACE,
    GOD_RAYS, LIGHTNING, FLAME_OUTLINE, FROST, SLIME, WEATHER, REFLECTION, CAUSTICS, STARFIELD,
    CAMERA_MOVE, FOCUS_PULL, SCREEN_SHAKE, FILM_DAMAGE, VHS, LIGHT_LEAK,
    EMOTION_MARK, SYMBOL_POP, DIZZY, STEAM, IMPACT_FRAME, ACTION_BURST, SUNGLASSES, LASER_EYES,
    BASS_BOOST, THUMB_SHOCK, CURSED, LOW_RES, BIG_EYES, REC_FRAME, PHOTO_FRAME, KEN_BURNS,
    TEXT_SCRAMBLE, TEXT_GLITCH, TEXT_NEON, TEXT_EXTRUDE, TEXT_ARC, TEXT_MARQUEE, TEXT_COUNTER, TEXT_KARAOKE, TEXT_WORDS,
    TEXT_FLY_IN, TEXT_SLIDE_IN, TEXT_BLUR_IN, TEXT_MELT, TEXT_JELLY, TEXT_WRITE, TEXT_CHASE, TEXT_DOCK, TEXT_FLAP,
    TEXT_RAIN, TEXT_TRACKING, TEXT_RANSOM, TEXT_SPARKLE,
    // ---- third set of text effects (MoreTextSpecs2) ----
    TEXT_BOUNCE_ROW, TEXT_TILT_WAVE, TEXT_SIZE_WAVE, TEXT_HANG, TEXT_BOIL, TEXT_SWAY, TEXT_CIRCLE, TEXT_DOMINO, TEXT_SPOTLIGHT,
    TEXT_FLIPPING, TEXT_DIZZY, TEXT_BUBBLES, TEXT_WORM, TEXT_DANCE, TEXT_POPCORN, TEXT_SHUFFLE, TEXT_EXPLODE, TEXT_TURN, TEXT_PRESS,
    TEXT_TV_OFF, TEXT_SCANLINE, TEXT_HIGHLIGHT, TEXT_TILES, TEXT_BLOCKS, TEXT_DISCO, TEXT_FIRE, TEXT_ICE, TEXT_GOLD, TEXT_GLOW_PULSE,
    TEXT_NEON_RAINBOW, TEXT_RAINBOW_WAVE, TEXT_MATRIX, TEXT_SLOT, TEXT_MOCKING, TEXT_LEET, TEXT_ANGRY, TEXT_LOVE, TEXT_SPOOKY, TEXT_SLEEPY,
    TEXT_SPIRAL_IN, TEXT_SWING_IN, TEXT_GROW_IN, TEXT_FLIP_IN, TEXT_ROLL_IN, TEXT_BOUNCE_IN, TEXT_ELASTIC_IN, TEXT_STOMP_IN, TEXT_ORBIT,
    TEXT_FALL_APART, TEXT_FLOAT_AWAY,
    /** One of the background variations ([com.subspace.stickerlab.anim.BgStyles], by its "style"). */
    BACKGROUND,
    // ---- fourth set: generated effects (anim/GenFx*.kt) ----
    CHANNEL_SWAP, COLOR_POP, HUE_WAVE, SAT_PULSE, SOLARIZE, SPLIT_TONE, TEMP_SWEEP, NEONIZE, PASTELIZE, HUE_STEPS, LUMA_RAINBOW, LIGHT_INVERT, PALETTE_SHUFFLE, DAY_NIGHT, CANDY_COLORS, HUE_AROUND, HUE_CHECKER, COLOR_FOCUS, HUE_CELLS, BRIGHT_WAVE,
    DUOTONE, CYANOTYPE, TWO_STRIP, EXPIRED_FILM, NIGHT_CITY, BW_FILM, MATTE_FADE, SUN_BLEACHED, UNDERWATER_TINT, GOLDEN_HOUR, MOONLIGHT, TERMINAL_GREEN, ANAGLYPH, SOFT_FOCUS, LOFI, LOW_KEY, NEGATIVE_FILM,
    CROSS_STITCH, TOY_BRICKS, KNIT, POINTILLISM, BRUSH_STROKES, COLORED_PENCIL, NEON_EDGES, WOODCUT, ENGRAVING, CMYK_HALFTONE, STIPPLE, PIXEL_ART, POP_QUAD, LOW_POLY, RUBBER_STAMP, BLUEPRINT, CHALK, CONTOUR_LINES, INK_WASH, JIGSAW,
    GOLD, BRUSHED_METAL, PLASTIC, CLAY, HARD_CANDY, GUMMY, NEON_TUBE, WOOD, MARBLE, FABRIC, FELT, LEATHER, ENAMEL_PIN, PUFFY, WET_GLOSS, CRUMPLED, RUST, SOAP_BUBBLE, LAVA_ROCK, CRYSTAL,
    BLOOM, HALATION, DISCO_LIGHTS, POLICE_LIGHTS, NEON_FLICKER, CANDLELIGHT, GLINTS, WINDOW_LIGHT, FIRELIGHT, AURA, POWER_AURA, RAINBOW_GLOW, SWING_SHADOW, PRISM_EDGES, DAPPLED_LIGHT, CAMERA_FLASH, UNDERLIGHT, HALFTONE_SHADOW,
    PINCH_PULSE, VORTEX_RINGS, JELLO, SQUASH_WAVE, SHOCKWAVE, TAFFY, MAGNIFIER, GLASS_BLOCKS, RIBBED_GLASS, FUNHOUSE, SPHERE_SPIN, CYLINDER_SPIN, WAVING_FLAG, LIQUID_WOBBLE, STRETCH_SMEAR, SLICE_SHIFT, BUBBLE_LENSES, SPIRAL_WARP, WIND_BLOW, QUAKE_SPLIT, CRACKED_GLASS, LINE_BOIL, TILE_SHUFFLE, RING_ROTATE, BLOCK_GLITCH, V_ROLL,
    HANDHELD, DOLLY_ZOOM, WHIP_PAN, CRASH_ZOOM, BARREL_ROLL, SURVEILLANCE_PAN, DUTCH_SWING, SPIN_ZOOM, STUTTER, WALKING_CAM,
    HEART_WIPE, STAR_WIPE, DIAMOND_WIPE, CHECKER_WIPE, TILE_POP, SPIRAL_WIPE, BARN_DOORS, ZIGZAG_WIPE, WAVE_WIPE, PINWHEEL_WIPE, INK_REVEAL, BRUSH_REVEAL, MELT_AWAY, PIXEL_RESOLVE, ZOOM_POP, SPIN_IN, UNFOLD, BUBBLE_REVEAL, GLITCH_IN, CAMERA_SHUTTER, CURTAINS, TV_ON_OFF,
    CONFETTI, BUBBLES, FIREFLIES, EMBERS, DUST_MOTES, LENS_DROPS, BOKEH_LIGHTS, LETTERBOX, GLITTER_RAIN, BALLOONS, FIREWORKS, THUNDER_FLASH, DRIFTING_CLOUDS, PAPER_PLANES, BUTTERFLIES, CODE_RAIN, RAINBOW_ARC, PULSE_RINGS, ATOM_ORBITS, SHOOTING_STARS,
    ANGEL_HALO, DEVIL_HORNS, CROWN, STINK_LINES, BUZZING_FLIES, TEAR_STREAMS, IDEA_BULB, RAIN_CLOUD, HEAD_FIRE, MIND_BLOWN, HYPNO_EYES, THOUGHT_BUBBLE, ELECTROCUTED, DUST_PUFFS,
    WANTED, BREAKING_NEWS, LOADING_SPINNER, CENSOR_BAR, PIXEL_CENSOR, STARBURST_BADGE, SECURITY_CAM, SAD_MODE, PARTY_MODE, NUKED, ERROR_POPUP, ACHIEVEMENT, CHART_UP,
    // ---- fifth set (anim/GenFx5.kt) ----
    INFRARED, GRADIENT_SWEEP, BLACKLIGHT, PHOTO_DEVELOP, CROSS_PROCESS, BLEACH_BYPASS, POCKET_LCD, TELETEXT, CRT_CURVE,
    HEX_PIXELATE, PAPER_CUTOUT, DOT_MATRIX, DOUBLE_OUTLINE, MARCHING_ANTS, OFFSET_OUTLINE, SEARCHLIGHTS, SUNBURST,
    ICE_CUBE, SMOKE_WISPS, SPARK_SHOWER, SPIN_BLUR, DOUBLE_VISION, SIGNAL_LOSS, BIT_CRUSH, SCREEN_TEAR,
    TWIST_3D, BLACK_HOLE, PAPER_FOLD, CLONE_RING, STACK_COPIES, CLOCK_WIPE, BLINDS, CIRCLE_WIPE, PIXEL_SCATTER,
    BEAT_ZOOM, BINOCULARS, SPEECH_BUBBLE, HEART_EYES, SLEEPY_ZZZ, MUSIC_NOTES, PARTY_HAT, CAT_EARS, TYPING_DOTS, LIKE_POPS,
    SUBTITLES, HEALTH_BAR, AURORA_SKY, MONEY_RAIN, STREAMERS, FILM_STRIP,
    // ---- sixth set: decals (anim/GenFxDecals*.kt, the Decals tab) ----
    BLUSH, SWEAT_DROP, GOOGLY_EYES, STAR_EYES, DOLLAR_EYES, X_EYES, SINGLE_TEAR, DROOL, SNOT_BUBBLE, GLOOM_LINES, TONGUE_OUT, VAMPIRE_FANGS, FRECKLES,
    TOP_HAT, COWBOY_HAT, WIZARD_HAT, SANTA_HAT, BASEBALL_CAP, BEANIE, CHEF_HAT, PROPELLER_CAP, BUNNY_EARS, BEAR_EARS, FLOWER_CROWN, HEADPHONES, UNICORN_HORN, ANTENNAE, GRAD_CAP,
    MUSTACHE, MONOCLE, NERD_GLASSES, HEART_GLASSES, GLASSES_3D, BOW_TIE, CLOWN_NOSE, BUBBLE_PIPE, GOLD_CHAIN, EYE_PATCH, FACE_MASK, PACIFIER,
    ORBIT_PLANETS, FAIRY_DUST, FLOWER_POPS, MOTION_LINES, IMPACT_STARS, SWEAT_SPLASH, QUESTION_MARKS, LOVE_LETTERS, LEAF_SWIRL, SNOWFLAKE_RING, LIGHT_ORBS, LUCKY_CLOVERS, SPOOKY_BATS, MINI_GHOSTS,
    SHOUT_BUBBLE, WHISPER_BUBBLE, HEART_BUBBLE, NAME_TAG, PRICE_TAG, WARNING_SIGN, NEON_SIGN, RIBBON_BANNER, PLACARD, CALLOUT_ARROW, BOUNCING_ARROW, STICKY_NOTE,
    STAMP_SLAM, VERIFIED_CHECK, WAX_SEAL, ROSETTE, STAR_RATING, TROPHY, GOLD_STAR, CORNER_RIBBON, HEART_STICKER, SMILEY_STICKER, PIN_BUTTON, HUNDRED_POINTS,
    XP_POPUP, LEVEL_UP, COMBO_COUNTER, MANA_BAR, TARGET_LOCK, COIN_POP, MOUSE_CLICK, NOTIF_BADGE, LOW_BATTERY, QUEST_MARKER, DAMAGE_NUMBERS,
    SCRIBBLE_CIRCLE, DOODLE_ARROW, UNDERLINE_SWOOSH, CHALK_STARS, DOODLE_CROWN, EMPHASIS_LINES, BANDAID, WASHI_TAPE, PAPER_CLIP, PUSH_PIN, KISS_MARK,
    // ---- seventh set: more decals (anim/GenFxDecals3..6.kt) ----
    ANGRY_BROWS, WORRIED_BROWS, WHISKERS, ANIMAL_NOSE, SWIRL_CHEEKS, ANIME_SHINE, SHIFTY_EYES, SLEEPY_LIDS, EYELASHES, FACE_GEMS,
    NOSEBLEED, BEARD, BUCK_TEETH, SHOCK_MOUTH, CAT_MOUTH,
    PIRATE_HAT, VIKING_HELMET, TIARA, HAIR_BOW, JESTER_HAT, BERET, FEZ, STRAW_HAT, HARD_HAT, NINJA_HEADBAND, SPACE_HELMET,
    FOX_EARS, DINO_SPIKES, HEAD_SPROUT, ELF_EARS,
    ROUND_GLASSES, STAR_GLASSES, SKI_GOGGLES, HERO_MASK, VR_HEADSET, PEARL_NECKLACE, SCARF, NECKTIE, NECK_BANDANA, HOOP_EARRINGS,
    LOLLIPOP, SNORKEL, MEDAL, CHOKER, EAR_FLOWER,
    HEART_ORBIT, STAR_ORBIT, FIRE_RING, ELECTRIC_RING, RAINBOW_RING, COMET_ORBIT, SAKURA_PETALS, FEATHERS, RISING_BUBBLES,
    CONFETTI_BURST, GEM_ORBIT, MAGIC_CIRCLE, GROUND_SHADOW, CUPID_ARROW, STAR_SHOWER, ZAP_SPARKS, FLOWER_RING, WIND_SWIRLS,
    SOUND_WAVES, SPOTLIGHT_BEAM,
    CHAT_MESSAGE, SCROLL_BANNER, WOODEN_SIGN, ROAD_SIGN, STOP_SIGN, DIRECTION_SIGN, CHALKBOARD, LOWER_THIRD, RPG_DIALOG,
    REACTION_PILL, THOUGHT_DOTS, MARQUEE_TICKER, POP_BUBBLE, TAPE_LABEL, LETTER_TILES,
    CIRCLE_STAMP, REJECTED_X, DISCOUNT_TAG, SHIELD_BADGE, RANK_CHEVRONS, LAUREL_WREATH, CROWN_BADGE, NUMBER_STAR, HEX_BADGE,
    THUMBS_UP, FIRE_STREAK, PAW_STAMP, CERT_SEAL, GREEN_CHECK, RARE_GEM_BADGE,
    PIXEL_HEARTS, PROGRESS_RING, LOADING_BAR, CHECKPOINT_FLAG, POWER_ORB, TREASURE_CHEST, GAME_OVER, PAUSE_ICON, PLAY_ICON,
    EQUALIZER_BARS, WIFI_BARS, TYPING_CURSOR, COUNTDOWN, ROBOT_CHECK, DOWNLOAD_ICON, LIKE_COUNTER, SUBSCRIBE_BUTTON, FORCE_FIELD,
    KEY_PICKUP, STAR_COLLECT,
    DOODLE_HEARTS, SQUIGGLES, DOODLE_SPIRAL, DOODLE_FLOWERS, DOODLE_SUN, DOODLE_BOLT, HIGHLIGHTER, CROSS_OUT, EXCLAIM_MARKS,
    CUT_LINE, TALLY_MARKS, PAINT_SPLAT, X_MARKS_SPOT, DOODLE_CLOUD, CORNER_BRACKETS,
    TINY_BIRD, LANDING_BUTTERFLY, SNAIL, LADYBUG, HONEYBEES, SPIDER_DROP, GOLDFISH, FROG_PEEK, CAT_PAWS, DUCKLINGS, MUSHROOMS,
    GRASS_TUFT, SUNFLOWER, VINES, CLOUD_SEAT, MOON_STARS, PAW_PRINTS, SUN_BUDDY,
    BALLOON_STRING, COFFEE_CUP, ICE_CREAM, PIZZA_SLICE, DONUT, MICROPHONE, PHOTO_CAMERA, BOOK_STACK, MAGIC_WAND, GIFT_BOX,
    UMBRELLA, BOBA_TEA, CARTOON_BOMB, DUMBBELL, MAGNIFIER_GLASS, BOUQUET, GLOW_STICKS, ALARM_CLOCK,
    PEACE_SIGN, YIN_YANG, INFINITY_SIGN, MAP_PIN, HASHTAG, BIG_NOTE, BOLT_ICON, SKULL_ICON, DIAMOND_ICON, MOON_ICON, FLAME_ICON,
    ANCHOR_ICON, LOCK_ICON, BROKEN_HEART, HAZARD_SIGN, EYE_ICON, BULLSEYE,
    JACK_O_LANTERN, WITCH_HAT, SPIDER_WEB, REINDEER_ANTLERS, XMAS_LIGHTS, HOLLY, ORNAMENT, EASTER_EGG, HEART_GARLAND,
    BIRTHDAY_CAKE, PARTY_BLOWER, FLAG_BUNTING, FIREWORK_POP, LEPRECHAUN_HAT, NEW_YEAR_GLASSES, SNOW_CAP, PAPER_LANTERN,
    // ---- eighth set: fire & glow, smears (anim/GenFxFire.kt, anim/GenFxSmear.kt; GPU: anim/GpuFireSmear.kt) ----
    BLAZE, SPIRIT_FLAME, CARTOON_FIRE, PIXEL_FIRE, BURNING_UP, RED_HOT, RISING_GLOW, LIGHT_BEAMS, FIRE_SPARKS, SMOKY_FLAME,
    PIXEL_SMEAR, DRIFT_AWAY, WIND_STREAKS, MELT_SMEAR, ECHO_SMEAR, CHROMA_SMEAR, DITHER_SMEAR, SAND_BLOW, GLITCH_DRAG, INK_BLEED,
    // ---- ninth set: borders, one per pattern (BorderSets, anim/GenFxBorders.kt; the Borders tab) ----
    BORDER_LINE, BORDER_DOUBLE, BORDER_TRIPLE, BORDER_DASH, BORDER_NEON, BORDER_GLOW, BORDER_WAVE, BORDER_ZIGZAG,
    BORDER_SQUARE_WAVE, BORDER_SCALLOP, BORDER_ROPE, BORDER_DOTS, BORDER_SQUARES, BORDER_DIAMONDS, BORDER_TRIANGLES, BORDER_HEXAGONS,
    BORDER_RINGS, BORDER_PIXELS, BORDER_CROSSES, BORDER_CHEVRONS, BORDER_ARROWS, BORDER_SPIKES, BORDER_TEETH, BORDER_TICKET,
    BORDER_TICKS, BORDER_HEARTS, BORDER_STARS, BORDER_SPARKLES, BORDER_FLOWERS, BORDER_MOONS, BORDER_BUBBLES, BORDER_LEAVES,
    BORDER_FLAMES, BORDER_BOLTS, BORDER_GEMS, BORDER_LINKS, BORDER_FILM, BORDER_CHECKER, BORDER_CANDY, BORDER_BRACKETS,
    // ---- tenth set: 100 more borders (BorderSets.MORE; GenFxBorders[A-E].kt) ----
    BORDER_VIG_SOFT, BORDER_VIG_HARD, BORDER_VIG_SPOTLIGHT, BORDER_VIG_SQUARE, BORDER_VIG_COLOR, BORDER_VIG_DREAMY, BORDER_VIG_EDGE_BLUR, BORDER_VIG_TUNNEL,
    BORDER_VIG_IRIS, BORDER_VIG_KEYHOLE, BORDER_VIG_CORNERS, BORDER_VIG_CINEMA, BORDER_VIG_SIDES, BORDER_VIG_BREATH, BORDER_VIG_CANDLE, BORDER_VIG_SEPIA,
    BORDER_VIG_DESAT, BORDER_VIG_FROST, BORDER_VIG_GRAIN, BORDER_VIG_SWEEP, BORDER_GLO_HALO, BORDER_GLO_PULSE, BORDER_GLO_RAINBOW, BORDER_GLO_FIRE,
    BORDER_GLO_ICE, BORDER_GLO_ELECTRIC, BORDER_GLO_PLASMA, BORDER_GLO_SUNRISE, BORDER_GLO_LEAK, BORDER_GLO_LASER, BORDER_GLO_SCANNER, BORDER_GLO_HOLO,
    BORDER_GLO_DUAL, BORDER_GLO_BLOOM, BORDER_GLO_GLINTS, BORDER_GLO_FLARE, BORDER_GLO_UNDER, BORDER_GLO_AURORA, BORDER_GLO_MOON, BORDER_GLO_RING,
    BORDER_TEX_HATCH_DIAG, BORDER_TEX_HATCH_CROSS, BORDER_TEX_HATCH_CONTOUR, BORDER_TEX_STIPPLE, BORDER_TEX_HALFTONE, BORDER_TEX_SCRIBBLE, BORDER_TEX_SMUDGE, BORDER_TEX_SPLATTER,
    BORDER_TEX_MUD, BORDER_TEX_DUST, BORDER_TEX_SCRATCHES, BORDER_TEX_CRACKS, BORDER_TEX_TORN, BORDER_TEX_BURNT, BORDER_TEX_STAIN, BORDER_TEX_RUST,
    BORDER_TEX_MOSS, BORDER_TEX_INK, BORDER_TEX_WATERCOLOR, BORDER_TEX_CHALK, BORDER_PAT_GREEK, BORDER_PAT_TARTAN, BORDER_PAT_HOUNDS, BORDER_PAT_ARGYLE,
    BORDER_PAT_POLKA, BORDER_PAT_GINGHAM, BORDER_PAT_HERRING, BORDER_PAT_SCALES, BORDER_PAT_WEAVE, BORDER_PAT_BRICKS, BORDER_PAT_TRIBAL, BORDER_PAT_MEANDER,
    BORDER_PAT_RIBBON, BORDER_PAT_LACE, BORDER_PAT_FLEUR, BORDER_PAT_DECO, BORDER_PAT_STRIPES, BORDER_PAT_SEIGAIHA, BORDER_PAT_MOSAIC, BORDER_PAT_MEMPHIS,
    BORDER_FRM_THIN, BORDER_FRM_THICK, BORDER_FRM_MAT, BORDER_FRM_POLAROID, BORDER_FRM_PHOTO_CORNERS, BORDER_FRM_WOOD, BORDER_FRM_GOLD, BORDER_FRM_BEVEL,
    BORDER_FRM_INSET, BORDER_FRM_NOTCH, BORDER_PLY_TAPE, BORDER_PLY_STICKER, BORDER_PLY_COMIC, BORDER_PLY_CLOUD, BORDER_PLY_BLOB, BORDER_PLY_DOODLE,
    BORDER_PLY_BUNTING, BORDER_PLY_MARQUEE, BORDER_PLY_PINKING, BORDER_PLY_CRAYON,
    // ---- eleventh set: print, generated art, materials, fills, time, staging, transitions, lens (anim/GenFx11a.kt, GenFx11b.kt) ----
    RISOGRAPH, PHOTOCOPY, RECEIPT_PRINT, E_INK, OSCILLOSCOPE, INTERLACE, MOIRE, ANTIQUE_PHOTO,
    CIRCLE_PACK, STRING_ART, RIDGELINES, GUILLOCHE, FLOW_LINES, TURING_PATTERN, WORD_FILL, FUSE_BEADS, EMBROIDERY, STENCIL_SPRAY, PAPER_LAYERS,
    SEQUIN_FLIP, CRAQUELURE, SHRINK_WRAP, GLOW_IN_DARK, RELIGHT, SILHOUETTE,
    LIQUID_FILL, BOILING, INFLATE, GOOEY, MORPH_SHAPE, WIGGLEGRAM, LENTICULAR, ONION_SKIN, SPEED_RAMP, ZOETROPE,
    OUT_OF_BOUNDS, SNOW_GLOBE, HOLO_PROJECTOR, TRACTOR_BEAM, PORTAL, PUNCH_THROUGH, RADAR_REVEAL, EYE_BLINK, SHREDDER, FLIP_TILES,
    CRUMBLE_PILE, FLOCK_AWAY, TORN_HALF, LENS_DIRT, STEAMY_GLASS,
    // ---- twelfth set: screen space lights, lens & film, bars & frames (anim/GenFx12a.kt, GenFx12b.kt) ----
    LASER_SHOW, TV_GLOW, CAR_HEADLIGHTS, LIGHTHOUSE, PRISM_LIGHT, STAGE_WASH, NIGHT_DRIVE, RED_ALERT, MIRROR_BALL, FIREWORK_GLOW,
    SWINGING_LAMP, FLASHLIGHT, SUNRISE, GOBO_LIGHT, POWER_CUT,
    LENS_FRINGE, FILM_BURN, CUE_MARKS, WINDSHIELD_WIPER, FROSTY_LENS, UNDERWATER_VIEW, GATE_HAIR, ANAMORPHIC, FINGER_ON_LENS,
    AUTO_EXPOSURE, LENS_BUG, LENS_SPLAT, DEAD_PIXELS, LCD_PRESS,
    FILM_LEADER, VIEWFINDER, VIDEO_CALL, STORY_BARS, LIVE_STREAM, GAME_HUD, TELESCOPE, OLD_TV, PHONE_FRAME, APP_WINDOW,
    SLIDE_PROJECTOR, PILLARBOX_BLUR, PICTURE_IN_PICTURE, INSTANT_REPLAY, VCR_OSD, VIDEO_PLAYER, ARCADE_SCREEN, AUDIENCE,
    PLANE_WINDOW, REARVIEW_MIRROR, PEEPHOLE,
    // ---- thirteenth set: 100 more screen space effects (anim/GenFx13a.kt .. GenFx13d.kt) ----
    SHADOW_PUPPET, COPIER_SCAN, TRAFFIC_LIGHT, TRAIN_SHADOWS, CLOUD_SHADOWS, RAINY_WINDOW, LOW_HEALTH, LAVA_LAMP, DANCE_FLOOR,
    CROWD_LIGHTS, LIGHT_PAINTING, LASER_GRID, ECLIPSE, MATCH_LIGHT, STREETLAMP, PROJECTOR_BEAM, PASSING_SHADOW, RGB_GLOW,
    SONAR_PING, WELDING, CHURCH_WINDOW, WHITEOUT, TUNNEL_LIGHTS, AMBIENT_GLOW, DARKROOM, STADIUM_LIGHTS, STAR_TRAILS,
    SHAPED_BOKEH, WATERLINE, SNOW_ON_LENS, FILM_SPLICE, THROUGH_GLASS, FLY_EYE, ZEBRA_STRIPES, SPLIT_PRISM, HIGH_ISO,
    FILMED_SCREEN, DIGITAL_ZOOM, NEARSIGHTED, TEARY_EYES, COLOR_BLIND, MIGRAINE_AURA, EYE_FLOATERS, SUN_SPOT, VR_VIEW,
    CRYSTAL_BALL, FLY_SCREEN, SPLIT_DIOPTER, POLARIZER, SCREEN_GLARE, SMUDGED_SCREEN, BURN_IN,
    DASHCAM, DRONE_HUD, HISTOGRAM, PEEK_FINGERS, CHAIN_FENCE, SCORE_BUG, NOW_PLAYING, LOCK_SCREEN, NOTIFICATION, PAUSE_MENU,
    VERSUS_HUD, RACING_HUD, BATTLE_MENU, HANDHELD_CONSOLE, LAPTOP, GROUND_GLASS, COCKPIT, CAR_DASHBOARD, STORYBOARD,
    TRADING_CARD, MAGAZINE_COVER, MOVIE_POSTER, EDIT_TIMELINE, SPLIT_SCREEN,
    MULTICAM, TEST_CARD, CHANNEL_SURF, STREAM_ALERT, SELFIE_CAMERA, CODE_SCANNER, CROP_TOOL, SCREENSHOT, HEART_MONITOR,
    HELMET_HUD, END_CREDITS, SILENT_CARD, INCOMING_CALL, NAVIGATION, RETRO_COMPUTER, TAPE_LOADING, PHOTO_CAROUSEL, FEED_POST,
    SHORT_VIDEO, SWIPE_CARD, KISS_CAM, TRAIL_CAMERA, DOORBELL_CAM, BABY_MONITOR,
    // ---- fourteenth set: 100 effects for the thin sections (anim/GenFx14a.kt .. GenFx14d.kt) ----
    ICICLES, SNOW_PILE, CRYSTAL_SPIKES, SHADOW_TENDRILS, GOO_BUBBLES, PETRIFY, MAGNET_FIELD, PUDDLE_RIPPLES, CHARGE_UP,
    PLASMA_SKIN, SMOLDER, COMET_TAIL, SMOKE_RINGS, SPARKLER, PEARL_OUTLINE, ZIGZAG_OUTLINE, STITCH_OUTLINE, BRUSH_OUTLINE,
    RAINBOW_OUTLINE, PIXEL_OUTLINE, BULB_OUTLINE, OUTLINE_RIPPLE, MOSS, DENIM, CARDBOARD,
    GRANITE, CONCRETE, TREE_BARK, SCALES, FUR, SMUDGE, BURST_SMEAR, SWIRL_SMEAR, FRAYED_EDGES, SQUEEGEE, FEATHER_EDGES,
    RAIN_WASH, CARD_FAN, SPIRAL_CLONES, PARADE, MIRROR_GRID, NESTED_COPIES, MANDALA_COPIES, STICKER_BOMB, JITTER_BLUR,
    BOKEH_BLUR, BLUR_WAVE, SCATTER_BLUR, FOCUS_SPOT, CHROMA_BLUR,
    ZIPPER_GLITCH, XOR_GLITCH, PALETTE_GLITCH, SCAN_GLITCH, MIRROR_GLITCH, STUCK_BLOCKS, QUILT, TILE_MOSAIC, BASKET_WEAVE,
    PEG_LIGHTS, BUTTON_ART, PIN_ART, MIMEOGRAPH, FAX_PRINT, LETTERPRESS, COLORING_BOOK, TORN_PAPER, TIPSY, HYPNOTIZED,
    FAINTING, SEEING_STARS, ROSE_GLASSES, ASTIGMATISM,
    DAMAGE_FLASH, DIP_TO_BLACK, PAPARAZZI, MAGIC_BURST, HAZARD_ALERT, SPOTTED, SANDSTORM, ASH_FALL, RAIN_SOAKED,
    METEOR_STRIKE, WINDY_DAY, TUMBLEWEED, DOWNPOUR, SUN_SHOWER, DANDELION_SEEDS, PARTY_POPPERS, CANDY_RAIN, JELLYFISH,
    BIRDS_FLYING, FISH_SCHOOL, POPCORN, SILHOUETTE_WALLPAPER, SHAPE_RIPPLES, BLOB_BACKDROP, COLOR_BACKDROP, STUDIO_BACKDROP,
    WORD_WALLPAPER,
    // ---- fifteenth set: 30 screen space lights, per-pixel passes with GPU ports (anim/GenFx15.kt, GpuPasses15.kt) ----
    FOLLOW_SPOTS, CONCERT_HAZE, COLOR_CHASE, MOVING_HEADS, LED_CURTAIN, FOOTLIGHTS, BLINDERS, PYRO_FLAMES,
    DESK_LAMP, FRIDGE_LIGHT, RING_LIGHT, BUG_ZAPPER, HEAT_LAMP, STUDIO_LIGHTS, FLUORESCENT, AQUARIUM_GLOW,
    LEAF_SHADOWS, TREE_FLICKER, SUN_ON_WATER, CURTAIN_GLOW, NEON_WINDOW, MORNING_MIST, STORM_LIGHT,
    FLASHBANG, ELECTRIC_SHOCK, POISONED, FREEZING, HEALING, WARNING_BEACON, OVERHEAT,
    // ---- sixteenth set: the Node effect, a graph of nodes (anim/Node*.kt, docs/node-effects.md) ----
    NODE_FX,
    // ---- seventeenth set: 150 moving scenes, smoke & fire, debris & objects, crowds of copies (anim/GenFx17*.kt) ----
    DEPTH_QUEUE, PYRAMID_STACK, ARMY_RANKS, CHORUS_LINE, CROWD_SEA, ORBIT_COPIES, CAROUSEL_COPIES, TUNNEL_COPIES, STAIRWAY_COPIES, DOMINO_ROW,
    FLOCK_COPIES, GALAXY_COPIES, WAVE_GRID, STADIUM_WAVE, HELIX_COPIES, COPY_RAIN, FLOATING_COPIES, CONGA_LINE, TOTEM_STACK, SIZE_LINEUP,
    INFINITE_MIRRORS, CLONE_BURST, FERRIS_WHEEL, STARBURST_COPIES, HEX_COPIES, CHECKER_COPIES, DEPTH_SCATTER, HYPER_FLYBY, FORMATION_MORPH, ECHO_LADDER,
    TIME_RING, SHADOW_CLONES, RAINBOW_COPIES, SNAKE_CHAIN, COPY_FLOOR, COPY_WALL, BOUNCE_HOUSE, CIRCLE_DANCE, ESCALATOR, TUMBLE_COPIES,
    CITY_SKYLINE, CITY_NIGHTS, NEON_STREET, HIGHWAY, STREET_CROSSING, ELEVATED_TRAIN, ROOFTOPS, RAINY_DOWNTOWN, SUBWAY_RIDE, CITY_FLYOVER, SKYSCRAPER_CLIMB,
    CYBER_CITY, SUBURB, HARBOR, CONSTRUCTION_SITE, SUNSET_CITY, BILLBOARDS, BRIDGE_CROSSING, OLD_TOWN, OFFICE_WINDOWS, TAXI_RIDE, FLYING_CARS,
    ROLLING_HILLS, MOUNTAIN_RANGE, PINE_FOREST, DESERT_DUNES, OCEAN_WAVES, BEACH_SHORE, MEADOW, SNOWY_PEAKS, VOLCANO, WATERFALL, RIVER_FLOW, FARM_FIELDS,
    ISLAND, CANYON, JUNGLE, AUTUMN_PARK, NIGHT_LAKE, ICEBERGS, SAVANNA, WIND_FARM, TRAIN_WINDOW, CLOUD_SEA,
    RINGED_PLANET, SOLAR_SYSTEM, MOON_SURFACE, ASTEROID_BELT, SPACE_DEBRIS, GAS_GIANT, PLANET_RISE, NEBULA, SPACE_STATION, WARP_SPEED, COMET_FLYBY,
    ACCRETION_DISK, BINARY_STARS, MOON_ORBITS, SATELLITES, ROCKET_FLYBY, UFO_FLYBY, ALIEN_PLANET, PULSAR, SPIRAL_GALAXY,
    SMOKE_PLUME, CAMPFIRE, CHIMNEY_SMOKE, SMOKE_SCREEN, EXHAUST_PUFFS, FIRE_WALL, FIREBALL_ORBIT, GROUND_FIRES, WELD_SPARKS, EMBER_STORM, STEAM_VENTS,
    TORCHES, INFERNO, FIRE_TORNADO, SMOKE_WAKE, FOG_BANK, FLAME_CIRCLE, CANDLES, EXPLOSION, COLOR_SMOKE,
    FLYING_DEBRIS, RUBBLE_FALL, GLASS_BURST, PAPER_STORM, LEAF_STORM, FLOATING_CRATES, FLYING_BOOKS, TORNADO, CARS_PASSING, PLANES_FLYBY, HOT_AIR_BALLOONS,
    SHIPS_SAILING, FREIGHT_TRAIN, HELICOPTERS, KITES, FLOATING_ISLANDS, GEARS, SKY_LANTERNS, FLOATING_SHAPES, LOWPOLY_ROCKS, TOY_BLOCKS, SPINNING_COINS,
    BOUNCING_BALLS, FALLING_FEATHERS, METEOR_SHOWER, SCRAP_WHIRL,
    // eighteenth set: simple camera filters (GenFx18.kt, GPU: GpuRecolorsCam)
    CAM_VIVID, CAM_VIVID_WARM, CAM_VIVID_COOL, CAM_DRAMATIC, CAM_DRAMATIC_WARM, CAM_DRAMATIC_COOL, CAM_MONO, CAM_SILVERTONE,
    CAM_CHARCOAL, CAM_SUNNY, CAM_CHILLY, CAM_PASTEL, CAM_ROSY, CAM_PEACHY, CAM_MINT, CAM_LAVENDER, CAM_CRISP, CAM_MOODY,
    CAM_PORTRAIT_FILM, CAM_SLIDE_FILM, CAM_INSTANT, CAM_SEVENTIES, CAM_DESERT, CAM_FOREST, CAM_OCEAN, CAM_TASTY,
    CAM_SOFT_GLOW, CAM_NIGHT_OUT, CAM_MUTED, CAM_ESPRESSO,
    // nineteenth set: spotlights (GenFx19a.kt) and lasers (GenFx19b.kt)
    SPOT_STAGE, SPOT_CROSS, SPOT_RGB, SPOT_CHASE, SPOT_SEARCH, SPOT_SNAP, SPOT_IRIS, SPOT_WATCHTOWER,
    SPOT_HELICOPTER, SPOT_SHADOW, SPOT_UPLIGHTS, SPOT_BACK, SPOT_COLOR_WASH, SPOT_PIN, SPOT_DUSTY,
    SPOT_BALLROOM, SPOT_CASCADE, SPOT_HEARTBEAT, SPOT_FAILING, SPOT_GELS, SPOT_RING, SPOT_SPIRAL, SPOT_SIDE,
    SPOT_MOONBEAM, SPOT_SWEEP, SPOT_STAR_ENTRANCE, SPOT_BOUNCE, SPOT_CURTAIN, SPOT_BEAM_FAN, SPOT_ZOOM,
    LASER_FAN, LASER_TUNNEL, LASER_SHEET, LASER_CONE, LASER_WAVES, LASER_SPIRAL, LASER_STARBURST,
    LASER_CROSSFIRE, LASER_HEIST, LASER_SCISSORS, LASER_BODY_SCAN, LASER_SIGHT, LASER_SIGHTS, LASER_RAIN,
    LASER_RINGS, LASER_CAGE, LASER_PYRAMID, LASER_HARP, LASER_BOUNCE, LASER_FIGURE, LASER_HALO, LASER_BLAST,
    LASER_CUTTER, LASER_FLOOR, LASER_STARS, LASER_LIQUID_SKY, LASER_STROBE, LASER_WEB, LASER_CROWN,
    LASER_TRACER,
    // ---- ext: effects added by agents/contributors (anim/ext/, docs/adding-effects.md). Append new names here. ----
    SHADER_FX,
    HUE_PINGPONG,
    HUE_FREEZE_BAND,
    HUE_RIPPLE,
    HUE_SCAN_BAR,
    CHANNEL_ROLL,
    RED_ONLY_PULSE,
    BLUE_DRAIN,
    GREEN_SCREEN_WASH,
    COMPLEMENT_FLIP,
    TRIAD_ROTATE,
    TETRAD_POP,
    ANALOGOUS_DRIFT,
    HUE_BY_ROW,
    HUE_BY_DISTANCE,
    HUE_QUANTIZE,
    HUE_MIRROR,
    WARM_COOL_SPLIT,
    HUE_STROBE_SYNC,
    SAT_GATE,
    MUTED_POP,
    HEAT_MAP,
    SUNSET_RAMP,
    OCEAN_RAMP,
    FOREST_RAMP,
    CANDY_RAMP,
    EMBER_RAMP,
    ICE_RAMP,
    TOXIC_RAMP,
    VAMPIRE_RAMP,
    GOLD_SILVER_RAMP,
    ROTATING_RAMP,
    RAMP_BY_POSITION,
    THREE_TONE_POSTER,
    FIVE_TONE_POSTER,
    RAMP_CYCLE_FAST,
    CONTOUR_RAINBOW,
    SKIN_WARMTH,
    SKY_SWAP,
    FOLIAGE_SWAP,
    ISOLATE_RED,
    KODA_MEMORY,
    POLAROID_FADE,
    DAGUERREOTYPE,
    TINTYPE,
    ALBUMEN_PRINT,
    AUTOCHROME,
    TECHNICOLOR_3,
    SUPER8_HOME,
    NEWSREEL_16,
    CINESTILL_HALO,
    EKTACHROME_BLUE,
    LOMO_BURN,
    HOLGA_LEAK,
    INSTAX_SNAP,
    SEPIA_BURN,
    PLATINUM_PRINT,
    BLUEPRINT_FADE,
    REDSCALE_FILM,
    CCD_COMPACT,
    HDR_OVERCOOK,
    NIGHT_MODE_MUSH,
    PORTRAIT_MODE_FAKE,
    BEAUTY_SMOOTH,
    AUTO_SHARPEN_CRUNCH,
    DIGITAL_MUSH,
    LOW_LIGHT_GRAIN,
    HOT_PIXEL_FIELD,
    ROLLING_BANDING,
    SENSOR_DUST,
    LENS_CAP_PEEK,
    FLASH_FALLOFF,
    RED_EYE_FLASH,
    BURST_TINT,
    PANORAMA_SEAM,
    TIMELAPSE_FLICKER,
    GB_GREEN,
    GB_POCKET,
    NES_PALETTE,
    C64_PALETTE,
    ZX_CLASH,
    CHARCOAL_SMUDGE,
    PASTEL_CHALK,
    WATERCOLOR_BLOOM,
    GOUACHE_FLAT,
    ACRYLIC_IMPASTO,
    PALETTE_KNIFE,
    PEN_INK_STIPPLE,
    BALLPOINT_SCRIBBLE,
    MARKER_BLEED,
    CRAYON_WAX,
    SPRAY_PAINT_FADE,
    LINOCUT_PRINT,
    ETCHING_PLATE,
    UKIYOE_PRINT,
    FRESCO_PLASTER,
    MOSAIC_TESSERAE,
    PIXEL_STAIN,
    PAINT_BY_NUMBERS,
    SKETCH_LAYERS,
    CEL_SHADE_HARD,
    COPPER_PATINA,
    BRASS_POLISH,
    CHROME_LIQUID,
    GUNMETAL,
    TITANIUM_ANODIZED,
    ROSE_GOLD,
    HAMMERED_METAL,
    WROUGHT_IRON,
    RUSTED_SHEET,
    MOLTEN_METAL,
    MERCURY_POOL,
    OPAL,
    OBSIDIAN,
    AMETHYST_CLUSTER,
    EMERALD_CUT,
    LAPIS_LAZULI,
    JADE_CARVED,
    PEARL_NACRE,
    AMBER_FOSSIL,
    METEORITE,
    AURA_BREATH,
    DOUBLE_HALO,
    GLOW_ECHO,
    PULSAR_RAYS,
    CANDY_RIM_GLOW,
    HOT_CORE,
    COLD_FIRE_AURA,
    GOLDEN_RIM,
    MOON_RIM,
    NEON_DUO_RIM,
    ORB_BACKLIGHT,
    WINDOW_GLOW,
    BREATHING_BLOOM,
    STARLIGHT_EDGE,
    HEAT_SHIMMER_GLOW,
    RADIOACTIVE_GLOW,
    SPECTRAL_GLOW,
    ENERGY_SHIELD_GLOW,
    SHADOW_SPIN,
    DUSK_SHADOW,
    STANDING_WAVE,
    CROSS_RIPPLE,
    DIAGONAL_SWELL,
    CONCENTRIC_PULSE,
    DROPLET_IMPACT,
    RAIN_DIMPLES,
    HEATWAVE_V,
    SEASICK_SWAY,
    JELLYFISH_PULSE,
    TIDAL_PULL,
    CORNER_FLUTTER,
    RIBBON_TWIST,
    SINE_SHEAR_STACK,
    ZIPPER_WAVE,
    ACCORDION_FOLD,
    HEARTBEAT_THROB,
    PINCUSHION_PULSE,
    MOUSTACHE_DISTORT,
    TILTSHIFT_SQUASH,
    FISHEYE_ROAM,
    TRIANGLE_WIPE,
    HEX_BLOOM_WIPE,
    PLUS_WIPE,
    SLAT_CROSSFADE,
    RADIAL_FAN_WIPE,
    RING_WIPE,
    SPIRAL_ARMS_WIPE,
    DIAG_STRIPE_WIPE,
    BOWTIE_WIPE,
    LENS_IRIS_WIPE,
    VENETIAN_SPIN,
    STAIRCASE_WIPE,
    SQUARE_FILL,
    DOT_GRID_WIPE,
    BRICK_WIPE,
    COMIC_PANEL_WIPE,
    CRESCENT_WIPE,
    SUNRISE_WIPE,
    HEARTBEAT_WIPE,
    WEDGE_FAN_WIPE,
    SLEET,
    HAILSTORM,
    BLIZZARD,
    FORK_SKY,
    RAINBOW_AFTER,
    FOG_ROLLING,
    DUST_DEVIL,
    MONSOON_STREAKS,
    BLOSSOM_FALL,
    AUTUMN_DRIFT,
    POLLEN_HAZE,
    FROST_CRYSTALS,
    AURORA_CURTAINS,
    STARRY_SWIRL,
    ECLIPSE_CORONA,
    SOLAR_FLARE_ARC,
    TWIN_MOONS,
    WISH_STARS,
    RUNES_FLOAT,
    SOUL_WISPS,
    ;

    /** Only for Text elements: drawn into the letters themselves, before the other effects ([ModGroup.TEXT]). */
    val isText: Boolean get() = ModSpecs.spec(this).group == ModGroup.TEXT
}

object ModSpecs {
    /**
     * Effects that cost the most to draw (blurs and glows, pixel-by-pixel filters, frame history):
     * Performance mode skips them in the editor preview unless they are open in the Effects tab.
     * Bones are never skipped (they move the picture).
     */
    val HEAVY: Set<ModType> = setOf(
        ModType.BLUR, ModType.ZOOM_BLUR, ModType.MOTION_BLUR, ModType.AFTERIMAGE, ModType.TRAIL, ModType.FOCUS_PULL,
        ModType.GLOW, ModType.SHADOW, ModType.INNER_GLOW, ModType.RIM_LIGHT, ModType.GLARE, ModType.GOD_RAYS, ModType.LENS_FLARE,
        ModType.FOG, ModType.LIGHT_LEAK, ModType.EXTRUDE, ModType.LONG_SHADOW,
        ModType.OIL_PAINT, ModType.TOON, ModType.SKETCH, ModType.CROSSHATCH, ModType.STAINED_GLASS, ModType.ASCII_ART,
        ModType.SELF_MOSAIC, ModType.EMBOSS, ModType.SHARPEN, ModType.PIXEL_SORT, ModType.DATAMOSH, ModType.SLIT_SCAN,
        ModType.FEEDBACK, ModType.HEAT_HAZE, ModType.FROST, ModType.GLASS, ModType.CHROME, ModType.CAUSTICS, ModType.DISPLACE,
        ModType.DISINTEGRATE, ModType.SHATTER, ModType.DRIP, ModType.INFINITE_ZOOM, ModType.LED, ModType.SCREEN,
        ModType.JPEG, ModType.DEEP_FRY, ModType.NODE_FX, ModType.SHADER_FX,
    ) + com.subspace.stickerlab.anim.GenFx.heavy
    private val all: Map<ModType, ModSpec> = listOf(
        // ---- color -------------------------------------------------------------------------
        ModSpec(
            ModType.ADJUST, "Adjust", ModGroup.COLOR,
            listOf(
                f("brightness", "Brightness", -1f, 1f, 0f, TrackHint.EXPOSURE),
                f("contrast", "Contrast", -1f, 1f, 0f, TrackHint.CONTRAST),
                f("saturation", "Saturation", -1f, 1f, 0f, TrackHint.SATURATION),
                f("hue", "Hue", -180f, 180f, 0f, TrackHint.HUE, "%.0f°"),
            ),
            description = "Static brightness, contrast, saturation and hue.",
        ),
        ModSpec(
            ModType.COLOR_KEY, "Color key", ModGroup.COLOR,
            listOf(
                f("tolerance", "Tolerance", 0f, 1f, 0.25f, TrackHint.SOFTNESS),
                f("softness", "Softness", 0f, 1f, 0.3f, TrackHint.SOFTNESS),
                b("contiguous", "Only connected to the outside (keeps white eyes etc.)", true),
                b("invert", "Invert: keep only the key color", false),
            ),
            listOf(col("color", "Key color", 0xFFFFFFFF)),
            description = "Removes a color: StickerCreator's white border, a green screen, a paper background. Works on the " +
                "picture itself, so it always comes first. A Pattern effect with the area \"Keyed area\" fills the removed part.",
        ),
        ModSpec(
            ModType.HUE_CYCLE, "Hue cycle", ModGroup.COLOR,
            listOf(f("amount", "Strength", 0f, 1f, 1f, TrackHint.HUE), n("speed", "Turns", -4, 4, 1)),
            description = "Turns all colors around the color wheel.",
        ),
        ModSpec(
            ModType.STROBE, "Strobe", ModGroup.COLOR,
            listOf(f("amount", "Flash", 0f, 1f, 0.6f, TrackHint.STROBE), n("speed", "Flashes", 1, 16, 4)),
        ),
        ModSpec(
            ModType.INVERT_FLASH, "Invert flash", ModGroup.COLOR,
            listOf(f("amount", "Strength", 0f, 1f, 1f, TrackHint.INVERT), n("speed", "Flashes", 1, 8, 2)),
        ),
        ModSpec(
            ModType.TINT_PULSE, "Tint pulse", ModGroup.COLOR,
            listOf(f("amount", "Strength", 0f, 1f, 0.7f, TrackHint.SATURATION), n("speed", "Pulses", 0, 8, 2)),
            listOf(col("color", "Tint color", 0xFFFF3B6B)),
            blend = ModBlend.COLOR, clip = true,
            description = "Colors the element, pulsing (0 pulses = steady).",
        ),
        ModSpec(
            ModType.RAINBOW, "Rainbow", ModGroup.COLOR,
            listOf(
                f("amount", "Strength", 0f, 1f, 0.7f, TrackHint.RAINBOW),
                n("speed", "Passes", -4, 4, 1),
                f("width", "Band width", 0f, 1f, 0.4f, TrackHint.WIDTH),
                f("angle", "Angle", 0f, 180f, 45f, TrackHint.ANGLE, "%.0f°"),
            ),
            blend = ModBlend.COLOR, clip = true,
            description = "Moving rainbow bands over the colors (black lines stay black).",
        ),
        ModSpec(
            ModType.PATTERN, "Pattern", ModGroup.BACKGROUND,
            listOf(
                ch("pattern", "Pattern", 1, *Pattern.entries.map { it.label }.toTypedArray()),
                ch("area", "Area", 0, "Element", "Keyed area", "Whole frame"),
                n("speed", "Speed", -4, 4, 1),
                f("scale", "Size", 0f, 1f, 0.5f, TrackHint.WIDTH),
                f("angle", "Angle", 0f, 180f, 30f, TrackHint.ANGLE, "%.0f°"),
            ),
            listOf(col("a", "Color 1", 0xFFFFD43B), col("b", "Color 2", 0xFFFF4D8D)),
            blend = ModBlend.MULTIPLY, clip = true, anchorLabel = "Center",
            description = "Animated pattern on the element, in the keyed-out area (e.g. a rainbow border) or over the frame.",
        ),
        ModSpec(
            ModType.BACKGROUND, "Background", ModGroup.BACKGROUND,
            listOf(
                hidden("style", 0f, 999f, 0f, ParamKind.INT),
                ch("area", "Area", 0, "Whole frame", "Element shape", "Keyed area"),
                n("speed", "Speed", -4, 4, 1),
                f("scale", "Size", 0f, 1f, 0.5f, TrackHint.WIDTH),
                f("angle", "Angle", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°"),
                f("detail", "Detail", 0f, 1f, 0.5f),
                f("soft", "Softness", 0f, 1f, 0.1f, TrackHint.SOFTNESS),
                n("seed", "Seed", 0, 99, 0, TrackHint.PLAIN),
            ),
            listOf(col("c1", "Color 1", 0xFF1B1B3A), col("c2", "Color 2", 0xFFFF4D8D), col("c3", "Color 3", 0xFFFFFFFF)),
            blend = ModBlend.BEHIND, clip = true, anchorLabel = "Center",
            description = "An animated background over the whole frame, behind the element (Blend: Over to lay it on top). " +
                "Area: the whole frame, only the element's shape or the keyed-out area. Detail changes each variation's own " +
                "feature (line width, number of rays, how wavy…); Seed picks other random shapes.",
        ),
        ModSpec(
            ModType.POSTERIZE, "Posterize", ModGroup.COLOR,
            listOf(n("levels", "Levels", 2, 12, 4, TrackHint.PLAIN)),
            description = "Fewer color steps (poster / cel look).",
        ),
        ModSpec(
            ModType.GRADIENT_MAP, "Gradient map", ModGroup.COLOR,
            listOf(n("speed", "Shift", -4, 4, 0)),
            listOf(col("dark", "Dark", 0xFF2B1055), col("mid", "Middle", 0xFFFF3D7F), col("light", "Light", 0xFFFFE66D)),
            description = "Maps brightness to three colors (duotone / tritone).",
        ),
        ModSpec(
            ModType.GRADIENT, "Gradient", ModGroup.COLOR,
            listOf(
                ch("kind", "Shape", 0, "Linear", "Radial", "Angle", "Reflected"),
                f("angle", "Angle", 0f, 360f, 90f, TrackHint.ANGLE, "%.0f°"),
                f("scale", "Size", 0.1f, 2f, 1f, TrackHint.WIDTH),
                ch("tile", "Beyond the ends", 0, "End colors", "Repeat", "Mirror"),
                n("speed", "Shift", -4, 4, 0),
                ch("area", "Fits", 0, "Element", "Whole frame"),
            ) + gradientStops().first,
            gradientStops().second,
            blend = ModBlend.OVER, clip = true, anchorLabel = "Center",
            description = "A color gradient with your own color stops: tap the bar to add a stop, drag stops to move them. " +
                "Blend Color / Multiply / Overlay tints the element; Shift scrolls it over the loop (Repeat / Mirror loop seamlessly).",
        ),
        // ---- filters -----------------------------------------------------------------------
        ModSpec(
            ModType.CURVES, "Curves", ModGroup.FILTER,
            listOf(f("amount", "Strength", 0f, 1f, 1f, TrackHint.OPACITY)) + curvePoints(),
            description = "Gradation curve: brightness in → out, for all channels or red / green / blue alone. " +
                "Tap the curve to add a point, drag points, double-tap one to remove it.",
        ),
        ModSpec(
            ModType.PHOTO_FILTER, "Photo filter", ModGroup.FILTER,
            listOf(
                ch("look", "Look", 1, *Filters.LOOKS.toTypedArray()),
                f("amount", "Strength", 0f, 1f, 1f, TrackHint.OPACITY),
            ),
            description = "Ready-made looks: black & white, sepia, warm, cool, vintage, noir, night vision, thermal and more.",
        ),
        ModSpec(
            ModType.NOISE, "Noise / grain", ModGroup.FILTER,
            listOf(
                f("amount", "Amount", 0f, 1f, 0.35f, TrackHint.NOISE),
                f("size", "Grain size", 0f, 1f, 0.2f, TrackHint.WIDTH),
                b("mono", "Gray grain (off = colored)", true),
                n("speed", "Changes / loop", 0, 24, 12),
                n("seed", "Seed", 0, 99, 1, TrackHint.PLAIN),
            ),
            blend = ModBlend.OVERLAY, clip = true,
            description = "Film grain. Changes / loop: how often the grain changes (0 = still). Blend Overlay = grain, Add / Screen = sparkly dust.",
        ),
        ModSpec(
            ModType.THRESHOLD, "Threshold", ModGroup.FILTER,
            listOf(f("level", "Level", 0f, 1f, 0.5f, TrackHint.EXPOSURE), f("soft", "Softness", 0f, 1f, 0.05f, TrackHint.SOFTNESS)),
            listOf(col("dark", "Dark", 0xFF000000), col("light", "Light", 0xFFFFFFFF)),
            description = "Two colors only: everything darker than the level becomes Dark, the rest Light (ink / stamp look).",
        ),
        ModSpec(
            ModType.LED, "LED panel", ModGroup.FILTER,
            listOf(
                f("cell", "LED size", 0f, 1f, 0.3f, TrackHint.WIDTH),
                f("dot", "Dot size", 0.2f, 1f, 0.75f, TrackHint.WIDTH),
                ch("look", "LEDs", 0, "Round", "Square", "RGB triples"),
                f("glow", "Glow", 0f, 1f, 0.35f, TrackHint.SOFTNESS),
                n("speed", "Flicker", 0, 12, 0),
            ),
            listOf(col("off", "Panel (off LEDs)", 0xFF101014)),
            blend = ModBlend.REPLACE, clip = true,
            description = "The picture as a board of LEDs: one light per cell, the panel between them. Flicker: the lights waver over the loop.",
        ),
        ModSpec(
            ModType.SCREEN, "Screen", ModGroup.FILTER,
            listOf(
                ch("kind", "Screen", 0, "LCD", "CRT", "Old green monitor"),
                f("cell", "Pixel size", 0f, 1f, 0.2f, TrackHint.WIDTH),
                f("lines", "Scanlines", 0f, 1f, 0.4f, TrackHint.OPACITY),
                f("amount", "Strength", 0f, 1f, 0.8f, TrackHint.OPACITY),
                n("speed", "Flicker / roll", 0, 8, 0),
            ),
            blend = ModBlend.REPLACE, clip = true,
            description = "Shown on a display: red / green / blue sub-pixels, scanlines and a slight glow. Flicker / roll: brightness flicker and a rolling bar.",
        ),
        ModSpec(
            ModType.FUZZ, "Fuzz", ModGroup.FILTER,
            listOf(
                ch("mode", "Kind", 0, "Diffuse", "Fuzzy edge", "TV static", "Fur"),
                f("amount", "Amount", 0f, 1f, 0.4f, TrackHint.NOISE),
                n("speed", "Changes / loop", 0, 24, 8),
                n("seed", "Seed", 0, 99, 1, TrackHint.PLAIN),
            ),
            blend = ModBlend.REPLACE,
            description = "Diffuse scatters the pixels, Fuzzy edge frays only the outline, TV static covers it with flickering snow, Fur grows fine hairs out of the edge.",
        ),
        ModSpec(
            ModType.FOG, "Fog / smoke", ModGroup.OVERLAY,
            listOf(
                f("amount", "Density", 0f, 1f, 0.6f, TrackHint.OPACITY),
                f("scale", "Cloud size", 0f, 1f, 0.5f, TrackHint.WIDTH),
                n("speed", "Drift / loop", -4, 4, 1),
                f("angle", "Drift direction", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°"),
                f("ground", "Thicker at the bottom", 0f, 1f, 0.4f, TrackHint.HEIGHT),
                f("contrast", "Wisps", 0f, 1f, 0.4f, TrackHint.EXPOSURE),
                ch("area", "Fits", 1, "Element", "Whole frame"),
            ),
            listOf(col("color", "Color", 0xFFE8EEF4)),
            blend = ModBlend.OVER, clip = false,
            description = "Drifting fog or smoke clouds that loop seamlessly. On the Camera it covers the whole picture; switch Only on the shape on to keep it on the element.",
        ),
        // ---- light & shape -----------------------------------------------------------------
        ModSpec(
            ModType.GLARE, "Glare", ModGroup.LIGHT,
            listOf(
                ch("mode", "Kind", 2, "Bloom", "Streak", "Cross", "Star"),
                f("threshold", "Brightest only", 0f, 0.95f, 0.6f, TrackHint.EXPOSURE),
                f("length", "Length", 0f, 1f, 0.4f, TrackHint.WIDTH),
                f("strength", "Strength", 0f, 2f, 1f, TrackHint.OPACITY),
                f("rot", "Rotation", -90f, 90f, 0f, TrackHint.ANGLE, "%.0f°"),
                n("speed", "Twinkles", 0, 8, 0),
            ),
            listOf(col("tint", "Tint (alpha = how much)", 0x00FFFFFF)),
            blend = ModBlend.ADD,
            description = "Light bleeding out of the bright parts: a soft bloom or streaks (cross / star filter).",
        ),
        ModSpec(
            ModType.LENS_FLARE, "Lens flare", ModGroup.LIGHT,
            listOf(
                f("size", "Size", 0f, 1f, 0.5f, TrackHint.WIDTH),
                f("strength", "Strength", 0f, 1f, 0.8f, TrackHint.OPACITY),
                n("ghosts", "Reflections", 0, 8, 4, TrackHint.PLAIN),
                f("streak", "Streak", 0f, 1f, 0.4f, TrackHint.WIDTH),
                f("angle", "Direction", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°"),
                ch("aim", "Reflections", 0, "Through the center", "Along the direction"),
                n("speed", "Shimmer", 0, 8, 0),
            ),
            listOf(col("color", "Light", 0xFFFFE2B0), col("ghost", "Reflections", 0xFF7FD8FF)),
            blend = ModBlend.ADD, anchorLabel = "Light source",
            description = "A light source with a glow, a streak and reflections along the line through the element's center. " +
                "Direction turns the streak (0° = across); with Reflections \"Along the direction\" the reflections follow it too. " +
                "Move the light with the anchor (e.g. an anchor that moves).",
        ),
        // ---- light & shape -----------------------------------------------------------------
        ModSpec(
            ModType.GLOW, "Glow", ModGroup.LIGHT,
            listOf(
                f("radius", "Radius", 0f, 1f, 0.4f, TrackHint.WIDTH),
                f("strength", "Strength", 0f, 2f, 1f, TrackHint.OPACITY),
                n("speed", "Pulses", 0, 8, 0),
            ),
            listOf(col("color", "Glow color", 0xFFFFE14D)),
            blend = ModBlend.BEHIND,
        ),
        ModSpec(
            ModType.OUTLINE, "Outline", ModGroup.LIGHT,
            listOf(f("width", "Width", 0f, 1f, 0.3f, TrackHint.WIDTH), n("speed", "Color cycle", -4, 4, 0)),
            listOf(col("color", "Outline color", 0xFFFFFFFF)),
            blend = ModBlend.BEHIND,
            description = "A solid border around the shape (stack several for the classic sticker look).",
        ),
        ModSpec(
            ModType.SHADOW, "Drop shadow", ModGroup.LIGHT,
            listOf(
                f("distance", "Distance", 0f, 1f, 0.3f, TrackHint.WIDTH),
                f("angle", "Angle", 0f, 360f, 120f, TrackHint.ANGLE, "%.0f°"),
                f("blur", "Blur", 0f, 1f, 0.3f, TrackHint.SOFTNESS),
                f("strength", "Darkness", 0f, 1f, 0.5f, TrackHint.OPACITY),
            ),
            listOf(col("color", "Shadow color", 0xFF000000)),
            blend = ModBlend.BEHIND, anchorLabel = "Light source",
            description = "With an anchor the shadow points away from it (a moving light).",
        ),
        ModSpec(
            ModType.SHINE, "Shine", ModGroup.LIGHT,
            listOf(
                n("speed", "Sweeps", 1, 6, 1),
                f("width", "Width", 0f, 1f, 0.3f, TrackHint.WIDTH),
                f("angle", "Angle", 0f, 180f, 60f, TrackHint.ANGLE, "%.0f°"),
                f("amount", "Brightness", 0f, 1f, 0.8f, TrackHint.EXPOSURE),
                f("pause", "Pause", 0f, 0.9f, 0.5f),
            ),
            listOf(col("color", "Shine color", 0xFFFFFFFF)),
            blend = ModBlend.ADD, clip = true,
            description = "A glint sweeping over the element.",
        ),
        ModSpec(
            ModType.SCANLINES, "Scanlines", ModGroup.LIGHT,
            listOf(
                f("spacing", "Spacing", 0f, 1f, 0.3f, TrackHint.WIDTH), f("amount", "Darkness", 0f, 1f, 0.5f, TrackHint.OPACITY), n("speed", "Scroll", -4, 4, 1),
                ch("dir", "Lines", 0, "Horizontal", "Vertical", "Free"),
                ParamSpec("rot", "Rotation", -180f, 180f, 0f, ParamKind.FLOAT, track = TrackHint.ANGLE, format = "%.0f°", visible = { k -> Math.round(k("dir")) == 2 }),
            ),
            blend = ModBlend.MULTIPLY, clip = true,
            description = "Old TV lines.",
            direction = DirSpec("dir", native = 0, free = 2, fixed = mapOf(1 to 90f)),
        ),
        ModSpec(
            ModType.VIGNETTE, "Spotlight", ModGroup.LIGHT,
            listOf(f("radius", "Radius", 0f, 1f, 0.5f, TrackHint.WIDTH), f("softness", "Softness", 0f, 1f, 0.5f, TrackHint.SOFTNESS), f("amount", "Darkness", 0f, 1f, 0.8f, TrackHint.OPACITY), n("speed", "Pulses", 0, 8, 0)),
            listOf(col("color", "Color", 0xFF000000)),
            blend = ModBlend.OVER, clip = true, anchorLabel = "Light center",
        ),
        // ---- distort -----------------------------------------------------------------------
        ModSpec(
            ModType.FISHEYE, "Fisheye / bulge", ModGroup.DISTORT,
            listOf(
                f("amount", "Bulge (− = pinch)", -1f, 1f, 0.6f, TrackHint.WIDTH, "%+.2f"),
                f("radius", "Radius", 0.05f, 1.5f, 0.7f, TrackHint.WIDTH),
                n("speed", "Pulses", 0, 8, 0),
            ),
            anchorLabel = "Center", clip = false,
            description = "A lens: bulges the middle out (fisheye) or pinches it in. Pulses: breathes in and out over the loop.",
        ),
        ModSpec(
            ModType.TWIRL, "Twirl", ModGroup.DISTORT,
            listOf(
                f("angle", "Twist", -720f, 720f, 180f, TrackHint.ANGLE, "%.0f°"),
                f("radius", "Radius", 0.05f, 1.5f, 0.7f, TrackHint.WIDTH),
                n("speed", "Swirls", -4, 4, 0),
            ),
            anchorLabel = "Center", clip = false,
            description = "Twists the picture around its center, strongest in the middle. Swirls: the twist turns back and forth over the loop.",
        ),
        ModSpec(
            ModType.RIPPLE, "Ripple", ModGroup.DISTORT,
            listOf(
                f("amount", "Strength", 0f, 1f, 0.4f, TrackHint.WIDTH),
                f("length", "Wave length", 0.02f, 0.5f, 0.12f, TrackHint.WIDTH),
                f("radius", "Radius", 0.05f, 2f, 1f, TrackHint.WIDTH),
                n("speed", "Waves / loop", -8, 8, 2),
            ),
            anchorLabel = "Center", clip = false,
            description = "Rings spreading from the center like a drop in water.",
        ),
        ModSpec(
            ModType.PIXELATE, "Pixelate", ModGroup.DISTORT,
            listOf(f("amount", "Block size", 0f, 1f, 0.3f, TrackHint.WIDTH), n("speed", "Pulses", 0, 8, 0)),
        ),
        ModSpec(
            ModType.WAVE, "Wave", ModGroup.DISTORT,
            listOf(
                f("amount", "Strength", 0f, 1f, 0.3f, TrackHint.HEIGHT),
                f("length", "Wave length", 0f, 1f, 0.5f, TrackHint.WIDTH),
                n("speed", "Waves", -6, 6, 2),
                ch("dir", "Direction", 0, "Sideways", "Up / down", "Both", "Free"),
                ParamSpec("rot", "Rotation", -180f, 180f, 0f, ParamKind.FLOAT, track = TrackHint.ANGLE, format = "%.0f°", visible = { k -> Math.round(k("dir")) == 3 }),
            ),
            description = "Wavy distortion (flag / underwater). Free = sideways, turned by the rotation.",
            direction = DirSpec("dir", native = 0, free = 3),
        ),
        ModSpec(
            ModType.RGB_SPLIT, "RGB split", ModGroup.DISTORT,
            listOf(f("amount", "Offset", 0f, 1f, 0.3f, TrackHint.WIDTH), n("speed", "Jitter", 0, 16, 4), f("angle", "Angle", 0f, 360f, 0f, TrackHint.ANGLE, "%.0f°")),
            description = "Color channels pulled apart (chromatic aberration).",
        ),
        ModSpec(
            ModType.GLITCH, "Glitch", ModGroup.DISTORT,
            listOf(f("amount", "Strength", 0f, 1f, 0.4f, TrackHint.NOISE), n("slices", "Slices", 2, 24, 8, TrackHint.PLAIN), n("speed", "Rate", 1, 16, 6), n("seed", "Seed", 0, 99, 1, TrackHint.PLAIN)),
            description = "Sliced, shifted rows with color noise.",
        ),
        ModSpec(
            ModType.ZOOM_BLUR, "Zoom blur", ModGroup.DISTORT,
            listOf(f("amount", "Strength", 0f, 1f, 0.3f, TrackHint.WIDTH), n("steps", "Steps", 2, 12, 6, TrackHint.PLAIN), n("speed", "Pulses", 0, 8, 0)),
            blend = ModBlend.REPLACE, anchorLabel = "Zoom center",
            description = "Speed blur toward the anchor.",
        ),
        ModSpec(
            ModType.BLUR, "Blur", ModGroup.DISTORT,
            listOf(
                f("radius", "Radius", 0f, 1f, 0.3f, TrackHint.SOFTNESS),
                ch("direction", "Direction", 0, "All", "Horizontal", "Vertical", "Free"),
                ParamSpec("rot", "Rotation", -180f, 180f, 0f, ParamKind.FLOAT, track = TrackHint.ANGLE, format = "%.0f°", visible = { k -> Math.round(k("direction")) == 3 }),
                n("speed", "Pulses", 0, 8, 0),
            ),
            blend = ModBlend.REPLACE,
            description = "Soft focus. Horizontal / vertical / free = a streak in one direction. Pulses: blurs and sharpens in step with the loop.",
            direction = DirSpec("direction", native = 1, free = 3),
        ),
        // ---- overlay -----------------------------------------------------------------------
        ModSpec(
            ModType.SPEED_LINES, "Speed lines", ModGroup.OVERLAY,
            listOf(
                ch("mode", "Kind", 0, "Anime focus", "Horizontal", "Vertical", "Free"),
                ParamSpec("rot", "Rotation", -180f, 180f, 0f, ParamKind.FLOAT, track = TrackHint.ANGLE, format = "%.0f°", visible = { k -> Math.round(k("mode")) == 3 }),
                n("count", "Lines", 8, 120, 48, TrackHint.PLAIN),
                f("length", "Length", 0f, 1f, 0.5f, TrackHint.WIDTH),
                f("thickness", "Thickness", 0f, 1f, 0.3f, TrackHint.WIDTH),
                f("inner", "Free middle", 0f, 1f, 0.45f, TrackHint.WIDTH),
                n("speed", "Flicker", 1, 16, 6),
            ),
            listOf(col("color", "Line color", 0xFF000000)),
            blend = ModBlend.BEHIND, anchorLabel = "Focus point",
            description = "Manga speed / focus lines; a speed effect. Free = horizontal lines turned by the rotation.",
            direction = DirSpec("mode", native = 1, free = 3),
        ),
        ModSpec(
            ModType.RAIN, "Rain", ModGroup.OVERLAY,
            listOf(
                n("count", "Drops", 10, 300, 80, TrackHint.PLAIN),
                f("angle", "Wind", -45f, 45f, 12f, TrackHint.ANGLE, "%.0f°"),
                f("length", "Length", 0f, 1f, 0.35f, TrackHint.HEIGHT),
                f("thickness", "Thickness", 0f, 1f, 0.25f, TrackHint.WIDTH),
                n("speed", "Falls", 1, 6, 2),
                f("splash", "Splashes", 0f, 1f, 0.4f),
                ch("place", "Area", 0, "Whole frame", "On element"),
            ),
            listOf(col("color", "Drop color", 0xCC9AC8FF)),
            blend = ModBlend.OVER,
            description = "Falling rain, loops seamlessly.",
        ),
        ModSpec(
            ModType.SPARKLES, "Sparkles", ModGroup.OVERLAY,
            listOf(
                n("count", "Sparkles", 1, 60, 12, TrackHint.PLAIN),
                f("size", "Size", 0f, 1f, 0.35f, TrackHint.WIDTH),
                f("spread", "Spread", 0f, 1f, 0.7f, TrackHint.WIDTH),
                n("speed", "Twinkles", 1, 8, 2),
                n("seed", "Seed", 0, 99, 3, TrackHint.PLAIN),
            ),
            listOf(col("color", "Color", 0xFFFFF7AE)),
            blend = ModBlend.OVER, anchorLabel = "Center",
        ),
        ModSpec(
            ModType.HEARTS, "Floating hearts", ModGroup.OVERLAY,
            listOf(
                n("count", "Hearts", 1, 30, 6, TrackHint.PLAIN),
                f("size", "Size", 0f, 1f, 0.4f, TrackHint.WIDTH),
                f("spread", "Spread", 0f, 1f, 0.6f, TrackHint.WIDTH),
                n("speed", "Rises", 1, 4, 1),
                n("seed", "Seed", 0, 99, 5, TrackHint.PLAIN),
            ),
            listOf(col("color", "Color", 0xFFFF4D8D)),
            blend = ModBlend.OVER, anchorLabel = "Start point",
        ),
        ModSpec(
            ModType.TRAIL, "Motion trail", ModGroup.OVERLAY,
            listOf(
                n("count", "Ghosts", 1, 8, 4, TrackHint.PLAIN),
                f("spacing", "Spacing", 0f, 1f, 0.3f, TrackHint.WIDTH),
                f("fade", "Fade", 0f, 1f, 0.6f, TrackHint.OPACITY),
            ),
            listOf(col("color", "Tint", 0x00FFFFFF)),
            blend = ModBlend.BEHIND,
            description = "Ghost copies where the element just was (speed effect). Tint alpha = how much it is tinted.",
        ),
        ModSpec(
            ModType.MOTION_BLUR, "Motion blur", ModGroup.DISTORT,
            listOf(
                f("shutter", "Shutter", 0f, 1f, 0.35f, TrackHint.WIDTH),
                n("samples", "Samples", 2, 16, 8, TrackHint.PLAIN),
                ch("align", "Window", 0, "Trailing", "Centered"),
            ),
            blend = ModBlend.REPLACE,
            description = "Smears the element along its own motion (averages it over a short time window). " +
                "Needs motion; best first in the stack, effects above it are not in the blurred copies.",
        ),
        ModSpec(
            ModType.BEND, "Bones", ModGroup.DISTORT,
            listOf(
                f("amount", "Floppiness", 0f, 2f, 1f, TrackHint.WIDTH),
                f("stiffness", "Stiffness", -0.5f, 0.5f, 0f, TrackHint.PLAIN, "%+.2f"),
                f("spring", "Springiness", -0.5f, 0.5f, 0f, TrackHint.PLAIN, "%+.2f"),
                f("smooth", "Smooth skin", 0f, 1f, 0.5f, TrackHint.SOFTNESS),
                b("limits", "Angle limits (bones keep their order)", false),
                ParamSpec(
                    "limit", "Limit", 5f, 100f, 50f, ParamKind.FLOAT, track = TrackHint.PLAIN, format = "%.0f %%",
                    visible = { k -> k("limits") > 0.5f },
                ),
            ),
            blend = ModBlend.REPLACE,
            description = "Makes the element floppy: its bones (Edit bones) lag behind, swing and stretch with its motion. " +
                "Stiffness / springiness / stretch are painted per bone with the brush; these sliders shift all bones. Needs motion. " +
                "Angle limits: every bone turns at most this share of the room to its neighbors (the bone it hangs on, the " +
                "bones beside it), so bones never swing past each other; the Limits tool sets it per bone.",
        ),
        ModSpec(
            ModType.MIRROR, "Mirror", ModGroup.DISTORT,
            listOf(
                ch("side", "Keep", 0, "Left half", "Right half", "Top half", "Bottom half", "Top left quarter"),
                f("angle", "Line angle", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°"),
                n("speed", "Turns", -4, 4, 0),
            ),
            blend = ModBlend.REPLACE,
            anchorLabel = "Mirror line through the element center",
            description = "One half of the element mirrored onto the other (or one quarter onto all four). " +
                "Line angle turns the mirror line; Turns spins it over the loop.",
        ),
        ModSpec(
            ModType.KALEIDOSCOPE, "Kaleidoscope", ModGroup.DISTORT,
            listOf(
                n("segments", "Segments", 2, 24, 6, TrackHint.PLAIN),
                f("angle", "Angle", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°"),
                n("speed", "Spin", -4, 4, 1),
                f("zoom", "Zoom", 0.25f, 3f, 1f, TrackHint.WIDTH),
                b("mirror", "Mirror every other segment", true),
            ),
            blend = ModBlend.REPLACE,
            anchorLabel = "Element center",
            description = "One wedge of the element repeated around its center like a kaleidoscope. " +
                "Spin turns the picture under the wedges (whole turns per loop), Zoom scales it.",
        ),
        ModSpec(
            ModType.INFINITE_ZOOM, "Infinite zoom", ModGroup.DISTORT,
            listOf(
                f("zoom", "Zoom per level", 1.2f, 6f, 2f, TrackHint.WIDTH, "%.1f×"),
                n("copies", "Levels", 2, 10, 5, TrackHint.PLAIN),
                n("speed", "Levels per loop (− = out)", -4, 4, 1),
                f("turn", "Turn per level", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°"),
                b("keep", "Keep the original on top", false),
            ),
            anchorLabel = "Center", clip = false,
            description = "The element inside itself, smaller and smaller, zooming in (or out) without end: the loop is seamless.",
        ),
        ModSpec(
            ModType.AFTERIMAGE, "Afterimage chain", ModGroup.OVERLAY,
            listOf(
                n("count", "Copies", 1, 16, 6, TrackHint.PLAIN),
                ch("timing", "Copies", 0, "Frozen snapshots", "Smooth"),
                n("rate", "Snapshots / loop", 4, 60, 24, TrackHint.PLAIN),
                n("gap", "Snapshots apart", 1, 8, 2, TrackHint.PLAIN),
                f("fade", "Fade out", 0f, 1f, 0.75f, TrackHint.OPACITY),
                f("tint", "Tint", 0f, 1f, 0.85f, TrackHint.SATURATION),
                f("hue", "Hue drift", -180f, 180f, 0f, TrackHint.HUE, "%.0f°"),
                f("glow", "Glow", 0f, 1f, 0.5f, TrackHint.SOFTNESS),
                f("drift", "Offset per copy", 0f, 1f, 0f, TrackHint.WIDTH),
                f("angle", "Offset direction", -180f, 180f, 180f, TrackHint.ANGLE, "%.0f°"),
                f("grow", "Size per copy", -1f, 1f, 0f, TrackHint.WIDTH),
                b("additive", "Additive (light)", false),
            ),
            listOf(col("a", "Newest copy", 0xFF00F0FF), col("b", "Oldest copy", 0xFFFF2BD6)),
            blend = ModBlend.BEHIND,
            description = "A chain of colored copies where the element was, fading away (cyber \"overdrive\" look). " +
                "Frozen = held snapshots, Smooth = follows the motion. Offset per copy makes a chain even without motion.",
        ),
        ModSpec(
            ModType.CAPTION, "Caption", ModGroup.OVERLAY,
            listOf(
                ch("place", "Place", 1, "Top", "Bottom", "Anchor"),
                f("size", "Size", 0f, 1f, 0.45f, TrackHint.WIDTH),
                f("outline", "Outline", 0f, 1f, 0.5f, TrackHint.WIDTH),
                ch("anim", "Animation", 0, "None", "Shake", "Pop", "Wave", "Rainbow", "Typewriter"),
                n("speed", "Speed", 1, 8, 2),
                b("bar", "Bar behind", false),
            ),
            listOf(col("color", "Text color", 0xFFFFFFFF), col("stroke", "Outline color", 0xFF000000), col("barColor", "Bar color", 0xFFE53935)),
            text = "WHEN THE",
            blend = ModBlend.OVER, anchorLabel = "Text position",
            description = "Meme text (bold with an outline).",
        ),
        // ---- meme --------------------------------------------------------------------------
        ModSpec(
            ModType.DEEP_FRY, "Deep fried", ModGroup.MEME,
            listOf(f("amount", "Fry", 0f, 1f, 0.7f, TrackHint.SATURATION), f("noise", "Crunch", 0f, 1f, 0.5f, TrackHint.NOISE), n("speed", "Sizzle", 0, 8, 2)),
            description = "Oversaturated, crunchy, orange: the deep-fried meme.",
        ),
        ModSpec(
            ModType.VAPORWAVE, "Vaporwave", ModGroup.MEME,
            listOf(f("amount", "Strength", 0f, 1f, 0.8f, TrackHint.HUE), n("speed", "Shift", -4, 4, 1), f("lines", "Scanlines", 0f, 1f, 0.3f, TrackHint.OPACITY)),
            description = "Pink / cyan aesthetic.",
        ),
        ModSpec(
            ModType.TRIGGERED, "Triggered", ModGroup.MEME,
            listOf(f("amount", "Red", 0f, 1f, 0.6f, TrackHint.SATURATION), f("shake", "Shake", 0f, 1f, 0.6f, TrackHint.NOISE), n("speed", "Rate", 2, 24, 12)),
            text = "TRIGGERED",
            description = "Red tint, jitter and the label bar.",
        ),
        ModSpec(
            ModType.JPEG, "Needs more JPEG", ModGroup.MEME,
            listOf(f("amount", "Blockiness", 0f, 1f, 0.6f, TrackHint.NOISE), n("levels", "Color levels", 2, 16, 5, TrackHint.PLAIN)),
            description = "Blocky low-quality look.",
        ),
        // ---- text ----------------------------------------------------------------------------
        ModSpec(
            ModType.TEXT_WAVE, "Letter wave", ModGroup.TEXT,
            listOf(f("amount", "Height", 0f, 1f, 0.4f, TrackHint.HEIGHT), f("length", "Wave length", 0f, 1f, 0.4f, TrackHint.WIDTH), n("speed", "Waves", -6, 6, 1)),
            description = "The letters ride a wave.",
        ),
        ModSpec(
            ModType.TEXT_JUMP, "Letter jump", ModGroup.TEXT,
            listOf(
                f("amount", "Height", 0f, 1f, 0.5f, TrackHint.HEIGHT), f("spread", "Letter delay", 0f, 1f, 0.5f, TrackHint.WIDTH),
                n("speed", "Rounds", 1, 8, 1), f("squash", "Squash", 0f, 1f, 0.4f, TrackHint.WIDTH),
            ),
            description = "Letters jump one after another.",
        ),
        ModSpec(
            ModType.TEXT_TYPE, "Typewriter", ModGroup.TEXT,
            listOf(n("speed", "Repeats", 1, 4, 1), f("hold", "Hold full text", 0f, 0.9f, 0.3f, TrackHint.WIDTH), b("erase", "Erase again", true), b("cursor", "Cursor", true)),
            description = "Letters appear one by one (and are erased again, so it loops).",
        ),
        ModSpec(
            ModType.TEXT_SHAKE, "Shaky letters", ModGroup.TEXT,
            listOf(f("amount", "Shake", 0f, 1f, 0.3f, TrackHint.NOISE), n("speed", "Rate", 1, 24, 8), f("twist", "Twist", 0f, 1f, 0.4f, TrackHint.ANGLE)),
            description = "Every letter trembles on its own (scared / angry text).",
        ),
        ModSpec(
            ModType.TEXT_RAINBOW, "Rainbow letters", ModGroup.TEXT,
            listOf(n("speed", "Color cycles", -4, 4, 1), f("spread", "Hue per letter", 0f, 1f, 0.3f, TrackHint.HUE), f("saturation", "Saturation", 0f, 1f, 0.85f, TrackHint.SATURATION)),
            description = "Each letter in its own color, cycling through the rainbow (the outline stays).",
        ),
        ModSpec(
            ModType.TEXT_POP, "Letter pop", ModGroup.TEXT,
            listOf(f("amount", "Pop", 0f, 1f, 0.5f, TrackHint.WIDTH), f("spread", "Letter delay", 0f, 1f, 0.5f, TrackHint.WIDTH), n("speed", "Rounds", 1, 8, 1)),
            description = "Letters grow and shrink one after another.",
        ),
        ModSpec(
            ModType.TEXT_FADE, "Letter fade", ModGroup.TEXT,
            listOf(
                n("speed", "Repeats", 1, 4, 1), f("spread", "Letter delay", 0f, 1f, 0.6f, TrackHint.WIDTH),
                f("hold", "Hold full text", 0f, 0.9f, 0.3f, TrackHint.WIDTH), b("out", "Fade out again", true),
            ),
            description = "Letters fade in one after another (and out again, so it loops).",
        ),
        ModSpec(
            ModType.TEXT_SPIN, "Spinning letters", ModGroup.TEXT,
            listOf(n("speed", "Turns", -4, 4, 1), f("spread", "Letter delay", 0f, 1f, 0.3f, TrackHint.WIDTH), b("flip", "Flip (around the upright)", false)),
            description = "Every letter spins around its own middle, one after another.",
        ),
        ModSpec(
            ModType.TEXT_SWING, "Swinging letters", ModGroup.TEXT,
            listOf(f("amount", "Swing", 0f, 1f, 0.4f, TrackHint.ANGLE), n("speed", "Swings", 1, 8, 1), f("spread", "Letter delay", 0f, 1f, 0.4f, TrackHint.WIDTH)),
            description = "Letters swing like signs hanging from their top.",
        ),
        ModSpec(
            ModType.TEXT_SCATTER, "Scatter & gather", ModGroup.TEXT,
            listOf(
                f("amount", "Distance", 0f, 1f, 0.6f, TrackHint.WIDTH), n("speed", "Repeats", 1, 4, 1),
                f("hold", "Hold gathered", 0f, 0.9f, 0.4f, TrackHint.WIDTH), f("twist", "Tumble", 0f, 1f, 0.5f, TrackHint.ANGLE), n("seed", "Variation", 0, 99, 0),
            ),
            description = "Letters fly in from all around, line up, and fly apart again.",
        ),
        ModSpec(
            ModType.TEXT_FLICKER, "Flickering letters", ModGroup.TEXT,
            listOf(f("amount", "Flicker", 0f, 1f, 0.5f, TrackHint.STROBE), n("speed", "Rate", 1, 24, 8), f("dim", "Dimmest", 0f, 1f, 0.15f, TrackHint.OPACITY), n("seed", "Variation", 0, 99, 0)),
            description = "Single letters flicker like a broken neon sign.",
        ),
        ModSpec(
            ModType.TEXT_GRADIENT, "Gradient letters", ModGroup.TEXT,
            listOf(n("speed", "Slides", -4, 4, 0), f("spread", "Across", 0f, 1f, 1f, TrackHint.WIDTH), b("mirror", "There and back", true)),
            listOf(col("from", "From", 0xFFFF4081), col("to", "To", 0xFF40C4FF)),
            description = "Letters colored from one color to another (sliding along, if you like; the outline stays).",
        ),
        ModSpec(
            ModType.TEXT_DROP, "Letter drop", ModGroup.TEXT,
            listOf(
                f("amount", "Height", 0f, 1f, 0.6f, TrackHint.HEIGHT), n("speed", "Repeats", 1, 4, 1),
                f("spread", "Letter delay", 0f, 1f, 0.5f, TrackHint.WIDTH), f("bounce", "Bounce", 0f, 1f, 0.5f, TrackHint.HEIGHT),
                f("hold", "Hold", 0f, 0.9f, 0.4f, TrackHint.WIDTH),
            ),
            description = "Letters drop in from above and bounce, then fall away again.",
        ),
    ).let { it + MoreModSpecs.specs + com.subspace.stickerlab.anim.GenFx.specs + NodeDefaults.spec + com.subspace.stickerlab.anim.ShaderImport.baseSpec }.map { AddedSpecs.extend(it) }.associateBy { it.type }

    fun spec(type: ModType): ModSpec = all.getValue(type)
    val types: List<ModType> get() = ModType.entries
    /** Effects by group, in the order of [ModGroup]. */
    fun byGroup(): Map<ModGroup, List<ModSpec>> = ModType.entries.filter { it != ModType.SHADER_FX }.map { spec(it) }.groupBy { it.group }.toSortedMap(compareBy { it.ordinal })
}

/** Settings of a particle system (values by key in [Element.particles]). */
object ParticleSpecs {
    val SHAPES = listOf(
        "Circle", "Square", "Star", "Heart", "Drop", "Streak", "Sparkle", "Ring", "Triangle", "Confetti", "Snowflake", "Sticker",
        "Smoke puff", "Flame", "Rock", "Shard", "Ember",
    ) + com.subspace.stickerlab.anim.ParticleShapes.names
    const val SHAPE_STICKER = 11
    val EMITTERS = listOf("Point", "Line", "Circle", "Area", "Ring", "Whole frame")
    val COLOR_MODES = listOf("Color 1", "1 → 2 over life", "Random 1 – 2", "Rainbow", "Rainbow over life", "Gradient over life", "Random from gradient")
    const val COLOR_GRADIENT_LIFE = 5
    const val COLOR_GRADIENT_RANDOM = 6

    /**
     * A random value of every particle: drawn from [lo]..[hi] (keys "<key>Lo" / "<key>Hi", within
     * [min]..[max]) through a distribution curve ([Element.particleDist]). [legacy]: the range the
     * old single "random" value gave (projects from before; null = the defaults).
     */
    class Randomizer(
        val key: String, val label: String, val min: Float, val max: Float, val lo: Float, val hi: Float,
        val format: String, val legacy: ((Element) -> Pair<Float, Float>?)? = null,
    ) {
        val loKey get() = key + "Lo"
        val hiKey get() = key + "Hi"

        /** The range of [el] (low, high), low may be above high. */
        fun range(el: Element): Pair<Float, Float> {
            val l = el.particles[loKey]; val h = el.particles[hiKey]
            if (l != null || h != null) return (l ?: lo) to (h ?: hi)
            return legacy?.invoke(el) ?: (lo to hi)
        }
    }

    private fun old(el: Element, k: String) = el.particles[k]

    val RANDOMIZERS: List<Randomizer> = listOf(
        Randomizer("sizeR", "Size (× size)", 0f, 2f, 0.6f, 1f, "×%.2f") { el -> old(el, "sizeVar")?.let { (1f - it) to 1f } },
        Randomizer("distR", "Distance (× distance)", 0f, 2f, 0.7f, 1f, "×%.2f") { el -> old(el, "speedVar")?.let { (1f - it) to 1f } },
        Randomizer("spinR", "Spin speed (× spin)", -2f, 2f, 0.5f, 1.5f, "×%.2f") { el -> old(el, "spinVar")?.let { (1f - it) to (1f + it) } },
        Randomizer("angleR", "Start angle", 0f, 360f, 0f, 360f, "%.0f°"),
        Randomizer("hueR", "Hue shift", -180f, 180f, 0f, 0f, "%+.0f°") { el -> old(el, "hueVar")?.let { (-it * 180f) to (it * 180f) } },
        Randomizer("mixR", "Color pick (1 → 2 / along the gradient)", 0f, 1f, 0f, 1f, "%.2f"),
    )

    fun randomizer(key: String) = RANDOMIZERS.firstOrNull { it.key == key }

    /** Ready-made distribution curves (x = uniform random, y = place in the range). */
    val DISTRIBUTIONS: List<Pair<String, List<CurvePoint>>> = listOf(
        "Even" to listOf(CurvePoint(0f, 0f), CurvePoint(1f, 1f)),
        "Mostly low" to listOf(CurvePoint(0f, 0f), CurvePoint(0.6f, 0.2f), CurvePoint(1f, 1f)),
        "Mostly high" to listOf(CurvePoint(0f, 0f), CurvePoint(0.4f, 0.8f), CurvePoint(1f, 1f)),
        "Middle" to listOf(CurvePoint(0f, 0f), CurvePoint(0.3f, 0.45f), CurvePoint(0.7f, 0.55f), CurvePoint(1f, 1f)),
        "Edges" to listOf(CurvePoint(0f, 0f), CurvePoint(0.35f, 0.06f), CurvePoint(0.65f, 0.94f), CurvePoint(1f, 1f)),
    )

    /**
     * What the angles of direction and gravity are measured in: Local = the system (they turn with
     * it), Global = the frame (they keep pointing the same way however the system turns), Anchor =
     * from the chosen anchor (see [Element.particleAnchor]): 90° (down) points at it, -90° (up) away.
     */
    val SPACES = listOf("Local", "Global", "Anchor")
    const val SPACE_LOCAL = 0
    const val SPACE_GLOBAL = 1
    const val SPACE_ANCHOR = 2

    val params: List<ParamSpec> = listOf(
        n("count", "Count", 1, 300, 40, TrackHint.PLAIN),
        n("cycles", "Repeats / loop", 1, 8, 1),
        f("life", "Life", 0.05f, 1f, 1f, TrackHint.WIDTH),
        n("seed", "Seed", 0, 999, 7, TrackHint.PLAIN),
        ch("shape", "Shape", 0, *SHAPES.toTypedArray()),
        // a spritesheet sticker as the sprite: which of its frames each particle shows
        ParamSpec(
            "sheetMode", "Sheet frames", 0f, (com.subspace.stickerlab.anim.SpriteSheets.PARTICLE_MODES.size - 1).toFloat(), 0f, ParamKind.CHOICE,
            com.subspace.stickerlab.anim.SpriteSheets.PARTICLE_MODES, visible = { k -> Math.round(k("shape")) == SHAPE_STICKER },
        ),
        // emitter
        ch("emitter", "Emitter", 0, *EMITTERS.toTypedArray()),
        f("emitW", "Emitter width", 0f, 1.5f, 0.3f, TrackHint.WIDTH),
        f("emitH", "Emitter height", 0f, 1.5f, 0.3f, TrackHint.HEIGHT),
        // movement
        f("direction", "Direction", -180f, 180f, -90f, TrackHint.ANGLE, "%.0f°"),
        f("spread", "Spread", 0f, 360f, 40f, TrackHint.ANGLE, "%.0f°"),
        ch("dirSpace", "Direction space", 0, *SPACES.toTypedArray()),
        f("speed", "Distance", 0f, 1.5f, 0.45f, TrackHint.SPEED),
        f("speedVar", "Distance random", 0f, 1f, 0.3f, TrackHint.NOISE),
        f("gravity", "Gravity", -1f, 1f, 0f, TrackHint.HEIGHT),
        f("gravityDir", "Gravity direction", -180f, 180f, 90f, TrackHint.ANGLE, "%.0f°"),
        ch("gravitySpace", "Gravity space", 0, *SPACES.toTypedArray()),
        f("drag", "Slow down", 0f, 1f, 0f),
        f("noise", "Noise", 0f, 1f, 0.1f, TrackHint.NOISE),
        f("noiseFreq", "Noise detail", 0f, 1f, 0.3f, TrackHint.NOISE),
        b("alignToMotion", "Point along the motion", false),
        b("leaveBehind", "Leave behind (trail when the system moves)", false),
        f("stretch", "Stretch by speed", 0f, 1f, 0f, TrackHint.WIDTH),
        // look
        f("size", "Size", 0f, 0.4f, 0.05f, TrackHint.WIDTH),
        f("sizeVar", "Size random", 0f, 1f, 0.4f, TrackHint.NOISE),
        f("sizeStart", "Size at birth", 0f, 2f, 1f, TrackHint.WIDTH),
        f("sizeEnd", "Size at death", 0f, 2f, 0.4f, TrackHint.WIDTH),
        f("fadeIn", "Fade in", 0f, 1f, 0.1f, TrackHint.OPACITY),
        f("fadeOut", "Fade out", 0f, 1f, 0.35f, TrackHint.OPACITY),
        // the trail behind every particle (ribbon, see ParticleDrawer.drawTrails)
        b("trail", "Trail", false),
        ch("trailTex", "Trail texture", 0, *com.subspace.stickerlab.anim.TrailTextures.names.toTypedArray()),
        f("trailLen", "Trail length (of the loop)", 0.02f, 0.6f, 0.12f, TrackHint.WIDTH, "%.2f"),
        f("trailWidth", "Trail width (× particle)", 0f, 2f, 0.7f, TrackHint.WIDTH, "×%.2f"),
        f("trailTaper", "Taper toward the end", 0f, 1f, 1f, TrackHint.PLAIN),
        f("trailFade", "Fade toward the end", 0f, 1f, 0.7f, TrackHint.OPACITY),
        n("trailSteps", "Trail smoothness", 4, 40, 14, TrackHint.PLAIN),
        ch("trailColor", "Trail color", 0, "Particle's", "Color 2", "Particle → Color 2"),
        ch("falloff", "Falloff curve", 0, "Linear", "Smooth", "Sharp", "Soft"),
        f("opacity", "Opacity", 0f, 1f, 1f, TrackHint.OPACITY),
        f("spin", "Spin", -4f, 4f, 0f, TrackHint.SPEED, "%.1f"),
        f("spinVar", "Spin random", 0f, 1f, 0.5f, TrackHint.NOISE),
        ch("colorMode", "Color", 1, *COLOR_MODES.toTypedArray()),
        f("hueVar", "Hue random", 0f, 1f, 0f, TrackHint.HUE),
        f("softness", "Edge glow", 0f, 1f, 0f, TrackHint.SOFTNESS),
        b("additive", "Add light (glow)", false),
        // how the particles mix with each other ("Add" is the old "additive" switch, which still counts when this is Normal)
        ch("blend", "Blending (particles over each other)", 0, *PARTICLE_BLENDS.map { it.first }.toTypedArray()),
        b("clipToFrame", "Wrap around the frame", false),
    )
    val colors: List<ColorSpec> = listOf(
        col("a", "Color 1", 0xFFFFD43B),
        col("b", "Color 2", 0xFFFF4D8D),
    )

    fun param(key: String) = params.firstOrNull { it.key == key }
    fun color(key: String) = colors.firstOrNull { it.key == key }

    /** Ready-made systems (meme / weather), applied as values. */
    val PRESETS: List<Pair<String, Map<String, Float>>> = listOf(
        "Fountain" to mapOf("count" to 50f, "emitter" to 0f, "direction" to -90f, "spread" to 30f, "speed" to 0.7f, "gravity" to 0.8f, "shape" to 0f, "colorMode" to 2f, "fadeOut" to 0.3f),
        "Rain" to mapOf(
            "count" to 120f, "emitter" to 1f, "emitW" to 1.4f, "direction" to 100f, "spread" to 0f, "speed" to 1.3f, "speedVar" to 0.1f,
            "shape" to 5f, "size" to 0.04f, "sizeVar" to 0.3f, "sizeStart" to 1f, "sizeEnd" to 1f, "fadeIn" to 0f, "fadeOut" to 0.05f,
            "alignToMotion" to 1f, "stretch" to 0.6f, "colorMode" to 0f, "opacity" to 0.7f, "noise" to 0f, "cycles" to 2f,
        ),
        "Snow" to mapOf(
            "count" to 70f, "emitter" to 1f, "emitW" to 1.4f, "direction" to 90f, "spread" to 20f, "speed" to 1.1f, "shape" to 10f,
            "size" to 0.035f, "sizeVar" to 0.6f, "sizeStart" to 1f, "sizeEnd" to 1f, "noise" to 0.35f, "colorMode" to 0f, "fadeOut" to 0.1f, "spin" to 0.5f,
        ),
        "Confetti" to mapOf(
            "count" to 80f, "emitter" to 0f, "direction" to -90f, "spread" to 120f, "speed" to 0.8f, "gravity" to 0.6f, "drag" to 0.4f,
            "shape" to 9f, "size" to 0.035f, "colorMode" to 3f, "spin" to 2f, "spinVar" to 1f, "fadeOut" to 0.2f, "sizeEnd" to 1f,
        ),
        "Hearts" to mapOf(
            "count" to 16f, "emitter" to 1f, "emitW" to 0.6f, "direction" to -90f, "spread" to 20f, "speed" to 0.6f, "shape" to 3f,
            "size" to 0.08f, "noise" to 0.3f, "sizeStart" to 0.5f, "sizeEnd" to 1.2f, "colorMode" to 0f, "fadeOut" to 0.4f,
        ),
        "Sparkle burst" to mapOf(
            "count" to 30f, "emitter" to 0f, "spread" to 360f, "speed" to 0.5f, "drag" to 0.7f, "shape" to 6f, "size" to 0.06f,
            "colorMode" to 4f, "additive" to 1f, "spin" to 1f, "fadeOut" to 0.5f, "sizeEnd" to 0.2f, "cycles" to 2f,
        ),
        "Fire" to mapOf(
            "count" to 90f, "emitter" to 1f, "emitW" to 0.35f, "direction" to -90f, "spread" to 25f, "speed" to 0.45f, "speedVar" to 0.5f,
            "shape" to 0f, "size" to 0.08f, "sizeStart" to 1f, "sizeEnd" to 0.1f, "noise" to 0.4f, "colorMode" to 1f, "softness" to 0.8f,
            "additive" to 1f, "fadeIn" to 0.05f, "fadeOut" to 0.6f, "cycles" to 2f,
        ),
        "Bubbles" to mapOf(
            "count" to 25f, "emitter" to 1f, "emitW" to 0.8f, "direction" to -90f, "spread" to 10f, "speed" to 0.9f, "shape" to 7f,
            "size" to 0.05f, "sizeVar" to 0.7f, "noise" to 0.3f, "colorMode" to 0f, "fadeOut" to 0.15f, "sizeStart" to 0.6f, "sizeEnd" to 1.1f,
        ),
        "Orbit ring" to mapOf(
            "count" to 24f, "emitter" to 4f, "emitW" to 0.8f, "emitH" to 0.8f, "speed" to 0f, "noise" to 0f, "shape" to 2f,
            "size" to 0.04f, "fadeIn" to 0f, "fadeOut" to 0f, "sizeEnd" to 1f, "colorMode" to 3f,
        ),
        "Smoke" to mapOf(
            "count" to 45f, "emitter" to 1f, "emitW" to 0.12f, "direction" to -90f, "spread" to 25f, "speed" to 0.55f, "speedVar" to 0.4f,
            "shape" to 0f, "size" to 0.12f, "sizeVar" to 0.5f, "sizeStart" to 0.4f, "sizeEnd" to 2f, "noise" to 0.45f, "noiseFreq" to 0.2f,
            "colorMode" to 1f, "softness" to 1f, "opacity" to 0.55f, "fadeIn" to 0.2f, "fadeOut" to 0.6f, "drag" to 0.3f, "spin" to 0.3f, "cycles" to 1f,
        ),
        "Fog" to mapOf(
            "count" to 30f, "emitter" to 5f, "direction" to 0f, "spread" to 30f, "speed" to 0.25f, "speedVar" to 0.5f,
            "shape" to 0f, "size" to 0.3f, "sizeVar" to 0.5f, "sizeStart" to 0.8f, "sizeEnd" to 1.4f, "noise" to 0.2f, "noiseFreq" to 0.1f,
            "colorMode" to 2f, "softness" to 1f, "opacity" to 0.35f, "fadeIn" to 0.35f, "fadeOut" to 0.45f, "clipToFrame" to 1f,
        ),
        "Money rain" to mapOf(
            "count" to 40f, "emitter" to 1f, "emitW" to 1.4f, "direction" to 90f, "spread" to 15f, "speed" to 1.2f, "shape" to 1f,
            "size" to 0.06f, "spin" to 1f, "spinVar" to 1f, "noise" to 0.3f, "colorMode" to 0f, "sizeEnd" to 1f, "fadeOut" to 0.05f,
        ),
        "Campfire" to mapOf(
            "count" to 70f, "emitter" to 1f, "emitW" to 0.25f, "direction" to -90f, "spread" to 18f, "speed" to 0.4f, "speedVar" to 0.5f,
            "shape" to 13f, "size" to 0.07f, "sizeStart" to 1.1f, "sizeEnd" to 0.15f, "noise" to 0.35f, "noiseFreq" to 0.5f, "colorMode" to 1f,
            "blend" to 1f, "fadeIn" to 0.05f, "fadeOut" to 0.55f, "cycles" to 3f, "life" to 0.8f,
        ),
        "Smoke column" to mapOf(
            "count" to 40f, "emitter" to 0f, "direction" to -90f, "spread" to 14f, "speed" to 0.8f, "speedVar" to 0.3f,
            "shape" to 12f, "size" to 0.1f, "sizeStart" to 0.5f, "sizeEnd" to 2.4f, "noise" to 0.3f, "noiseFreq" to 0.15f, "drag" to 0.35f,
            "colorMode" to 1f, "opacity" to 0.7f, "fadeIn" to 0.15f, "fadeOut" to 0.65f, "spin" to 0.2f, "cycles" to 1f,
        ),
        "Explosion debris" to mapOf(
            "count" to 45f, "emitter" to 0f, "spread" to 360f, "speed" to 0.75f, "speedVar" to 0.6f, "gravity" to 0.7f, "drag" to 0.3f,
            "shape" to 14f, "size" to 0.035f, "sizeVar" to 0.7f, "sizeStart" to 1f, "sizeEnd" to 0.8f, "spin" to 2.5f, "spinVar" to 1f,
            "colorMode" to 2f, "fadeIn" to 0f, "fadeOut" to 0.2f, "noise" to 0f, "cycles" to 1f,
        ),
        "Glass shards" to mapOf(
            "count" to 35f, "emitter" to 0f, "spread" to 360f, "speed" to 0.6f, "speedVar" to 0.6f, "gravity" to 0.5f, "drag" to 0.2f,
            "shape" to 15f, "size" to 0.04f, "sizeVar" to 0.6f, "sizeEnd" to 1f, "spin" to 3f, "spinVar" to 1f, "colorMode" to 2f,
            "opacity" to 0.85f, "fadeOut" to 0.25f, "noise" to 0f,
        ),
        "Ember shower" to mapOf(
            "count" to 60f, "emitter" to 1f, "emitW" to 0.6f, "direction" to -90f, "spread" to 50f, "speed" to 0.7f, "speedVar" to 0.6f,
            "shape" to 16f, "size" to 0.025f, "sizeVar" to 0.6f, "sizeEnd" to 0.3f, "noise" to 0.5f, "noiseFreq" to 0.6f, "colorMode" to 1f,
            "blend" to 1f, "fadeOut" to 0.5f, "cycles" to 2f,
        ),
        "Asteroid drift" to mapOf(
            "count" to 18f, "emitter" to 5f, "direction" to 160f, "spread" to 20f, "speed" to 0.5f, "speedVar" to 0.4f,
            "shape" to 14f, "size" to 0.05f, "sizeVar" to 0.8f, "sizeStart" to 1f, "sizeEnd" to 1f, "spin" to 0.4f, "spinVar" to 1f,
            "colorMode" to 2f, "fadeIn" to 0.1f, "fadeOut" to 0.1f, "noise" to 0f, "clipToFrame" to 1f,
        ),
    )
    val PRESET_COLORS: Map<String, Pair<Int, Int>> = mapOf(
        "Campfire" to (0xFFFFE066.toInt() to 0xFFFF3D00.toInt()),
        "Smoke column" to (0xFF5E6168.toInt() to 0xFFC7CAD1.toInt()),
        "Explosion debris" to (0xFF6D5B4B.toInt() to 0xFF3A322B.toInt()),
        "Glass shards" to (0xFFDDF4FF.toInt() to 0xFF9FD4F0.toInt()),
        "Ember shower" to (0xFFFFF0A0.toInt() to 0xFFFF4A00.toInt()),
        "Asteroid drift" to (0xFF8C8275.toInt() to 0xFF4F4840.toInt()),
        "Rain" to (0xFF9AC8FF.toInt() to 0xFF9AC8FF.toInt()),
        "Snow" to (0xFFFFFFFF.toInt() to 0xFFDDEEFF.toInt()),
        "Hearts" to (0xFFFF4D8D.toInt() to 0xFFFF9EC4.toInt()),
        "Fire" to (0xFFFFE14D.toInt() to 0xFFFF3B1F.toInt()),
        "Bubbles" to (0xFFBDF0FF.toInt() to 0xFFFFFFFF.toInt()),
        "Money rain" to (0xFF5FBF5A.toInt() to 0xFF2E7D32.toInt()),
        "Smoke" to (0xFF8A8F99.toInt() to 0xFFD9DCE2.toInt()),
        "Fog" to (0xFFE6ECF2.toInt() to 0xFFC9D3DE.toInt()),
    )
}
