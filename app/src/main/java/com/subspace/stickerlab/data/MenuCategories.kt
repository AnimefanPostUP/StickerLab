package com.subspace.stickerlab.data

import com.subspace.stickerlab.data.ModType.*

/** The add-effect menu's tabs ([FxCat.tab]). */
object FxTab {
    const val EFFECTS = 0
    const val BACKGROUNDS = 1
    const val TEXT = 2
    /** Things drawn on or around the element (hats, glasses, bubbles, badges, doodles): not a filter of the picture. */
    const val DECALS = 3
}

/**
 * The categories of the add-effect menu, in menu order. Only for the menu (and its search):
 * the renderer goes by [ModSpec.group]. [tab]: the menu tab the category is listed in.
 */
enum class FxCat(val label: String, val tab: Int) {
    // Effects tab
    COLOR("Color", FxTab.EFFECTS),
    FILTER("Filters", FxTab.EFFECTS),
    RETRO("Retro & screens", FxTab.EFFECTS),
    STYLIZE("Art styles", FxTab.EFFECTS),
    OUTLINE("Outline, glow & shadow", FxTab.EFFECTS),
    MATERIAL("Material", FxTab.EFFECTS),
    LIGHT("Light", FxTab.EFFECTS),
    ELEMENTAL("Fire, ice & energy", FxTab.EFFECTS),
    BLUR("Blur & echoes", FxTab.EFFECTS),
    GLITCH("Glitch", FxTab.EFFECTS),
    WARP("Warp & bend", FxTab.EFFECTS),
    REPEAT("Mirror & repeat", FxTab.EFFECTS),
    TRANSITION("Transitions", FxTab.EFFECTS),
    CAMERA("Camera", FxTab.EFFECTS),
    MEME("Meme", FxTab.EFFECTS),

    // Decals tab: things drawn on their own (props, marks, badges) that do not fill the frame
    DECAL_FACE("Face & eyes", FxTab.DECALS),
    DECAL_HEAD("Hats & headwear", FxTab.DECALS),
    DECAL_WEAR("Accessories", FxTab.DECALS),
    DECAL_AROUND("Around & floating", FxTab.DECALS),
    DECAL_BUBBLE("Bubbles & signs", FxTab.DECALS),
    DECAL_BADGE("Stamps & badges", FxTab.DECALS),
    DECAL_GAME("Game & UI", FxTab.DECALS),
    DECAL_DOODLE("Doodles & marks", FxTab.DECALS),

    // Backgrounds tab: things that fill the whole frame (then the Background variations)
    PATTERNS("Patterns", FxTab.BACKGROUNDS),
    WEATHER("Weather & sky", FxTab.BACKGROUNDS),
    PARTICLES("Floating & party", FxTab.BACKGROUNDS),
    FRAME_OVERLAY("Frame overlays", FxTab.BACKGROUNDS),

    // Text tab (only effects of ModGroup.TEXT)
    TEXT_IN_OUT("Text in & out", FxTab.TEXT),
    TEXT_MOTION("Text motion", FxTab.TEXT),
    TEXT_LOOK("Text look", FxTab.TEXT),
    TEXT_MOOD("Text moods", FxTab.TEXT),
}

object FxCategories {
    private val explicit: Map<ModType, FxCat> = buildMap {
        fun put(cat: FxCat, vararg types: ModType) = types.forEach { put(it, cat) }
        put(FxCat.RETRO, SCANLINES, VHS, FILM_DAMAGE, LED, SCREEN, TERMINAL_GREEN, RETRO_PALETTE, DITHER, PIXEL_ART, SECURITY_CAM, LOW_RES, JPEG)
        put(
            FxCat.OUTLINE, OUTLINE, GLOW, RAINBOW_GLOW, SHADOW, LONG_SHADOW, HALFTONE_SHADOW, SWING_SHADOW, INNER_GLOW, RIM_LIGHT,
            PRISM_EDGES, EXTRUDE, PAPER_STICKER, REFLECTION, NEON_EDGES, DRAW_ON,
        )
        put(FxCat.ELEMENTAL, FLAME_OUTLINE, FROST, SLIME, LIGHTNING, AURA, POWER_AURA, ELECTROCUTED)
        put(FxCat.BLUR, BLUR, ZOOM_BLUR, MOTION_BLUR, TRAIL, AFTERIMAGE, FEEDBACK, SLIT_SCAN, SOFT_FOCUS, FOCUS_PULL)
        put(FxCat.GLITCH, GLITCH, RGB_SPLIT, BLOCK_GLITCH, DATAMOSH, PIXEL_SORT, ROLLING_SHUTTER, V_ROLL, SLICE_SHIFT, PIXELATE, ANAGLYPH)
        put(FxCat.REPEAT, MIRROR, KALEIDOSCOPE, TILE, INFINITE_ZOOM, POLAR, TILE_SHUFFLE, POP_QUAD, SELF_MOSAIC)
        put(FxCat.MEME, IMPACT_FRAME)
        // decals (Decals tab): the earlier sets, sorted
        put(FxCat.DECAL_FACE, EMOTION_MARK, DIZZY, STEAM, TEAR_STREAMS, HYPNO_EYES, HEART_EYES, LASER_EYES, SLEEPY_ZZZ)
        put(FxCat.DECAL_HEAD, ANGEL_HALO, DEVIL_HORNS, CROWN, PARTY_HAT, CAT_EARS, HEAD_FIRE, MIND_BLOWN, IDEA_BULB, RAIN_CLOUD)
        put(FxCat.DECAL_WEAR, SUNGLASSES)
        put(
            FxCat.DECAL_AROUND,
            SPARKLES, HEARTS, BUTTERFLIES, RAINBOW_ARC, PULSE_RINGS, ATOM_ORBITS, STINK_LINES, BUZZING_FLIES, DUST_PUFFS, MUSIC_NOTES,
            LIKE_POPS, SYMBOL_POP, ACTION_BURST,
        )
        put(FxCat.DECAL_BUBBLE, CAPTION, SPEECH_BUBBLE, THOUGHT_BUBBLE, TYPING_DOTS)
        put(FxCat.DECAL_BADGE, STARBURST_BADGE)
        put(FxCat.DECAL_GAME, ERROR_POPUP, ACHIEVEMENT, CHART_UP, BREAKING_NEWS, LOADING_SPINNER, HEALTH_BAR)
        put(FxCat.DECAL_DOODLE, CENSOR_BAR, PIXEL_CENSOR)
        // decals of the sixth set (anim/GenFxDecals*.kt)
        put(
            FxCat.DECAL_FACE,
            BLUSH, SWEAT_DROP, GOOGLY_EYES, STAR_EYES, DOLLAR_EYES, X_EYES, SINGLE_TEAR, DROOL, SNOT_BUBBLE, GLOOM_LINES, TONGUE_OUT,
            VAMPIRE_FANGS, FRECKLES,
        )
        put(
            FxCat.DECAL_HEAD,
            TOP_HAT, COWBOY_HAT, WIZARD_HAT, SANTA_HAT, BASEBALL_CAP, BEANIE, CHEF_HAT, PROPELLER_CAP, BUNNY_EARS, BEAR_EARS,
            FLOWER_CROWN, HEADPHONES, UNICORN_HORN, ANTENNAE, GRAD_CAP,
        )
        put(
            FxCat.DECAL_WEAR,
            MUSTACHE, MONOCLE, NERD_GLASSES, HEART_GLASSES, GLASSES_3D, BOW_TIE, CLOWN_NOSE, BUBBLE_PIPE, GOLD_CHAIN, EYE_PATCH,
            FACE_MASK, PACIFIER,
        )
        put(
            FxCat.DECAL_AROUND,
            ORBIT_PLANETS, FAIRY_DUST, FLOWER_POPS, MOTION_LINES, IMPACT_STARS, SWEAT_SPLASH, QUESTION_MARKS, LOVE_LETTERS, LEAF_SWIRL,
            SNOWFLAKE_RING, LIGHT_ORBS, LUCKY_CLOVERS, SPOOKY_BATS, MINI_GHOSTS,
        )
        put(
            FxCat.DECAL_BUBBLE,
            SHOUT_BUBBLE, WHISPER_BUBBLE, HEART_BUBBLE, NAME_TAG, PRICE_TAG, WARNING_SIGN, NEON_SIGN, RIBBON_BANNER, PLACARD,
            CALLOUT_ARROW, BOUNCING_ARROW, STICKY_NOTE,
        )
        put(
            FxCat.DECAL_BADGE,
            STAMP_SLAM, VERIFIED_CHECK, WAX_SEAL, ROSETTE, STAR_RATING, TROPHY, GOLD_STAR, CORNER_RIBBON, HEART_STICKER, SMILEY_STICKER,
            PIN_BUTTON, HUNDRED_POINTS,
        )
        put(
            FxCat.DECAL_GAME,
            XP_POPUP, LEVEL_UP, COMBO_COUNTER, MANA_BAR, TARGET_LOCK, COIN_POP, MOUSE_CLICK, NOTIF_BADGE, LOW_BATTERY, QUEST_MARKER,
            DAMAGE_NUMBERS,
        )
        put(
            FxCat.DECAL_DOODLE,
            SCRIBBLE_CIRCLE, DOODLE_ARROW, UNDERLINE_SWOOSH, CHALK_STARS, DOODLE_CROWN, EMPHASIS_LINES, BANDAID, WASHI_TAPE, PAPER_CLIP,
            PUSH_PIN, KISS_MARK,
        )
        // fifth set
        put(FxCat.RETRO, POCKET_LCD, TELETEXT, CRT_CURVE)
        put(FxCat.OUTLINE, DOUBLE_OUTLINE, MARCHING_ANTS, OFFSET_OUTLINE)
        put(FxCat.ELEMENTAL, ICE_CUBE, SMOKE_WISPS, SPARK_SHOWER)
        put(FxCat.BLUR, SPIN_BLUR, DOUBLE_VISION)
        put(FxCat.GLITCH, SIGNAL_LOSS, BIT_CRUSH, SCREEN_TEAR)
        put(FxCat.REPEAT, CLONE_RING, STACK_COPIES)
        put(FxCat.WEATHER, AURORA_SKY)
        put(FxCat.PARTICLES, MONEY_RAIN, STREAMERS)
        put(FxCat.FRAME_OVERLAY, BINOCULARS, FILM_STRIP)
        put(FxCat.PATTERNS, PATTERN, BACKGROUND)
        put(FxCat.WEATHER, RAIN, WEATHER, FOG, STARFIELD, DRIFTING_CLOUDS, THUNDER_FLASH, SHOOTING_STARS, LENS_DROPS)
        put(FxCat.PARTICLES, CONFETTI, BUBBLES, FIREFLIES, EMBERS, DUST_MOTES, BOKEH_LIGHTS, GLITTER_RAIN, FIREWORKS, BALLOONS, PAPER_PLANES, CODE_RAIN)
        put(FxCat.FRAME_OVERLAY, SPEED_LINES, LETTERBOX, REC_FRAME, PHOTO_FRAME)
        // text
        put(
            FxCat.TEXT_IN_OUT,
            TEXT_TYPE, TEXT_FADE, TEXT_SCATTER, TEXT_DROP, TEXT_SCRAMBLE, TEXT_WORDS, TEXT_FLY_IN, TEXT_SLIDE_IN, TEXT_BLUR_IN, TEXT_WRITE,
            TEXT_FLAP, TEXT_RAIN, TEXT_MATRIX, TEXT_SLOT, TEXT_SPIRAL_IN, TEXT_SWING_IN, TEXT_GROW_IN, TEXT_FLIP_IN, TEXT_ROLL_IN,
            TEXT_BOUNCE_IN, TEXT_ELASTIC_IN, TEXT_STOMP_IN, TEXT_ORBIT, TEXT_FALL_APART, TEXT_FLOAT_AWAY, TEXT_EXPLODE, TEXT_TV_OFF,
            TEXT_POPCORN, TEXT_COUNTER, TEXT_KARAOKE, TEXT_HIGHLIGHT,
        )
        put(
            FxCat.TEXT_LOOK,
            TEXT_RAINBOW, TEXT_FLICKER, TEXT_GRADIENT, TEXT_GLITCH, TEXT_NEON, TEXT_EXTRUDE, TEXT_CHASE, TEXT_RANSOM, TEXT_SPARKLE,
            TEXT_SPOTLIGHT, TEXT_SCANLINE, TEXT_TILES, TEXT_BLOCKS, TEXT_DISCO, TEXT_FIRE, TEXT_ICE, TEXT_GOLD, TEXT_GLOW_PULSE,
            TEXT_NEON_RAINBOW, TEXT_RAINBOW_WAVE,
        )
        put(FxCat.TEXT_MOOD, TEXT_MOCKING, TEXT_LEET, TEXT_ANGRY, TEXT_LOVE, TEXT_SPOOKY, TEXT_SLEEPY)
    }

    /** The menu category of effect [t]: an explicit pick, else from its render group. */
    fun of(t: ModType): FxCat {
        val g = ModSpecs.spec(t).group
        // text effects always stay in the Text tab (only Texts can have them)
        if (g == ModGroup.TEXT) return explicit[t]?.takeIf { it.tab == FxTab.TEXT } ?: FxCat.TEXT_MOTION
        explicit[t]?.takeIf { it.tab != FxTab.TEXT }?.let { return it }
        return when (g) {
            ModGroup.COLOR -> FxCat.COLOR
            ModGroup.FILTER -> FxCat.FILTER
            ModGroup.STYLIZE -> FxCat.STYLIZE
            ModGroup.MATERIAL -> FxCat.MATERIAL
            ModGroup.LIGHT -> FxCat.LIGHT
            ModGroup.DISTORT -> FxCat.WARP
            ModGroup.TRANSITION -> FxCat.TRANSITION
            ModGroup.OVERLAY -> FxCat.DECAL_AROUND
            ModGroup.CAMERA -> FxCat.CAMERA
            ModGroup.REACTION -> FxCat.DECAL_AROUND
            ModGroup.MEME -> FxCat.MEME
            ModGroup.BACKGROUND -> FxCat.PATTERNS
            ModGroup.TEXT -> FxCat.TEXT_MOTION
        }
    }

    /** Effects by menu category, in the order of [FxCat] (each category in the order of [ModType]). */
    val byCat: Map<FxCat, List<ModSpec>> by lazy {
        ModType.entries.map { ModSpecs.spec(it) }.groupBy { of(it.type) }.toSortedMap(compareBy { it.ordinal })
    }
}

/** The categories of the Add motion menu: [names] in menu order. */
/** The add-motion menu's tabs ([MotionCat.tab]): the motions, and the special ones that follow, aim, draw a path or rig. */
object MotionTab {
    const val MOTIONS = 0
    const val SPECIAL = 1
}

data class MotionCat(val label: String, val names: List<String>, val tab: Int = MotionTab.MOTIONS)

object MotionCategories {
    /** The standard motions ([MotionSpecs.all]) by kind; anything not listed lands in "More". */
    private val standard: List<MotionCat> = listOf(
        MotionCat(
            "Basics",
            listOf(
                "bounce", "squeeze", "wobble", "spin", "roll", "pulse", "shake", "hover", "flip", "punch", "jelly", "pop", "breathe",
                "shiver", "jiggle", "heartbeat", "puff", "twitch", "elastic", "rubberBand", "boing", "settle", "accordion", "bubblegum", "springStretch", "squishPop", "spinOut", "squats",
            ),
        ),
        MotionCat(
            "Paths & loops",
            listOf(
                "orbit", "figure8", "teleport", "zigzag", "wander", "spiral", "lissajous", "screensaver", "loopLoop",
                "conveyor", "pingPong", "magnet", "pinball", "lasso", "chaseTail", "dash", "slideInOut", "peek", "throwArc", "boomerang",
                "yoyo", "zoomies", "bouncyWalk", "rollerCoaster", "carousel", "ferris", "plane", "bee", "drift", "spaceDrift",
            ),
        ),
        MotionCat(
            "Hops & falls",
            listOf(
                "dropIn", "rocket", "hopTurn", "tumbleToss", "slingshot", "stomp", "hiccup", "fallFloor", "coinToss", "pogo", "springHop",
                "bunnyHop", "jackInBox", "trampoline", "popcorn", "victoryFlip", "jumpRope", "tada", "gallop", "scoot", "bumpy", "slip",
                "faint", "flop", "swat", "glitchJump", "jackhammer", "hopscotch", "skip", "fistPump", "frogLeap", "kangaroo", "micDrop", "slamDunk", "jumpingJacks", "dribble",
            ),
        ),
        MotionCat(
            "Swing & sway",
            listOf(
                "swing", "sway", "pendulum", "metronome", "windSway", "rocker", "seesaw", "swingSeat", "bellRing", "flagWave", "drunk",
                "tailWag", "hula", "groove", "balloonTether", "cardTilt", "spinTop", "tick", "tightrope", "surf", "punchBag", "wreckingBall", "rockingHorse", "seasick", "yoga",
            ),
        ),
        MotionCat(
            "Float & fly",
            listOf(
                "floatWater", "bubbleRise", "flutter", "hoverboard", "twister", "kite", "leaf", "swim", "ghost", "helicopter", "parachute",
                "elevator", "levitate", "ship", "rowing", "crowdSurf", "tumbleDry", "tornado", "butterfly", "ufo",
            ),
        ),
        MotionCat(
            "Moods & gestures",
            listOf(
                "nod", "headbang", "bobble", "shakeNo", "shrug", "doubleTake", "sleepy", "laugh", "woozy", "greet", "bow", "curtsy", "yawn",
                "peekaboo", "suspicious", "fume", "sneeze", "gulp", "beg", "sniff", "wiggle", "jumpScare", "buzz", "melt", "excited",
                "duck", "sulk", "nervous", "proud", "shy", "facepalm", "headTilt", "lookAround", "tremble", "rage", "reachUp",
            ),
        ),
        MotionCat(
            "Dance & action",
            listOf(
                "danceBeat", "waddle", "moonwalk", "robot", "march", "tiptoe", "sideStep", "shuffle", "karate", "lunge", "hammer",
                "cartwheel", "headspin", "stadiumWave", "sneak", "skate", "dodge", "bellySlide", "inchworm", "recoil", "zap",
                "earthquake", "skid", "shimmy", "limbo", "drill", "boxing", "fishFlop", "snake", "windUp", "sprint",
            ),
        ),
        // not motions of their own: they follow or aim at a target (Special tab)
        MotionCat("Follow & aim", listOf("lookAt", "constrain"), MotionTab.SPECIAL),
    )

    /**
     * Every category of the menu: the standard ones (only motions that exist), More; on the
     * Special tab Follow & aim, Drawn paths (a drawn path, a recorded move) and Rig (bones).
     */
    val all: List<MotionCat> by lazy {
        val known = MotionSpecs.all.map { it.name }
        val listed = standard.flatMap { it.names }.toSet()
        val cats = standard.map { c -> c.copy(names = c.names.filter { it in known }) }.filter { it.names.isNotEmpty() }
        val rest = known.filter { it !in listed }
        cats + listOfNotNull(
            if (rest.isNotEmpty()) MotionCat("More", rest) else null,
            MotionCat("Drawn paths", listOf("path", "recorded"), MotionTab.SPECIAL),
            MotionCat("Rig", listOf("bones"), MotionTab.SPECIAL),
        )
    }

    /** The standard category lists, as written (for tests: every motion listed once). */
    val standardNames: List<String> get() = standard.flatMap { it.names }
}
