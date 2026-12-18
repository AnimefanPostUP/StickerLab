package com.subspace.stickerlab.data

import com.subspace.stickerlab.data.ModType.*

/** The add-effect menu's tabs ([FxCat.tab]). */
object FxTab {
    const val EFFECTS = 0
    const val BACKGROUNDS = 1
    const val TEXT = 2
    /** Things drawn on or around the element (hats, glasses, bubbles, badges, doodles): not a filter of the picture. */
    const val DECALS = 3
    /** Effects on the screen itself (lens, film, bars): drawn after the camera, they never move or zoom with it ([ScreenSpace]). */
    const val SCREEN = 4
    /** Frames and edges around the picture: 40 patterns in 10 looks ([BorderSets]). */
    const val BORDERS = 5
}

/**
 * The screen space effects: drawn on the element's picture as the camera shows it (frame pixels),
 * after its other effects, so camera moves and zooms do not move, scale or cut them.
 */
object ScreenSpace {
    /** Types on the screen by default (and listed in the Screen space tab). */
    val TYPES: Set<ModType> = setOf(
        ModType.LIGHT_LEAK, ModType.FILM_DAMAGE, ModType.VHS, ModType.CRT_CURVE, ModType.LENS_DROPS, ModType.THUNDER_FLASH,
        ModType.LENS_FLARE, ModType.CAMERA_FLASH, ModType.INVERT_FLASH,
        ModType.PARTY_MODE, ModType.SEARCHLIGHTS, ModType.UNDERLIGHT, ModType.POLICE_LIGHTS, ModType.FIRELIGHT, ModType.WINDOW_LIGHT,
        ModType.BINOCULARS, ModType.LETTERBOX, ModType.REC_FRAME, ModType.FILM_STRIP, ModType.CURTAINS, ModType.CAMERA_SHUTTER,
        ModType.LENS_DIRT, ModType.STEAMY_GLASS, ModType.EYE_BLINK,
        // twelfth set (anim/GenFx12a.kt, GenFx12b.kt)
        ModType.LASER_SHOW, ModType.TV_GLOW, ModType.CAR_HEADLIGHTS, ModType.LIGHTHOUSE, ModType.PRISM_LIGHT, ModType.STAGE_WASH,
        ModType.NIGHT_DRIVE, ModType.RED_ALERT, ModType.MIRROR_BALL, ModType.FIREWORK_GLOW, ModType.SWINGING_LAMP, ModType.FLASHLIGHT,
        ModType.SUNRISE, ModType.GOBO_LIGHT, ModType.POWER_CUT,
        ModType.LENS_FRINGE, ModType.FILM_BURN, ModType.CUE_MARKS, ModType.WINDSHIELD_WIPER, ModType.FROSTY_LENS, ModType.UNDERWATER_VIEW,
        ModType.GATE_HAIR, ModType.ANAMORPHIC, ModType.FINGER_ON_LENS, ModType.AUTO_EXPOSURE, ModType.LENS_BUG, ModType.LENS_SPLAT,
        ModType.DEAD_PIXELS, ModType.LCD_PRESS,
        ModType.FILM_LEADER, ModType.VIEWFINDER, ModType.VIDEO_CALL, ModType.STORY_BARS, ModType.LIVE_STREAM, ModType.GAME_HUD,
        ModType.TELESCOPE, ModType.OLD_TV, ModType.PHONE_FRAME, ModType.APP_WINDOW, ModType.SLIDE_PROJECTOR, ModType.PILLARBOX_BLUR,
        ModType.PICTURE_IN_PICTURE, ModType.INSTANT_REPLAY, ModType.VCR_OSD, ModType.VIDEO_PLAYER, ModType.ARCADE_SCREEN,
        ModType.AUDIENCE, ModType.PLANE_WINDOW, ModType.REARVIEW_MIRROR, ModType.PEEPHOLE,        // thirteenth set (anim/GenFx13a.kt .. GenFx13d.kt)
        ModType.SHADOW_PUPPET, ModType.COPIER_SCAN, ModType.TRAFFIC_LIGHT, ModType.TRAIN_SHADOWS, ModType.CLOUD_SHADOWS,
        ModType.RAINY_WINDOW, ModType.LOW_HEALTH, ModType.LAVA_LAMP, ModType.DANCE_FLOOR, ModType.CROWD_LIGHTS,
        ModType.LIGHT_PAINTING, ModType.LASER_GRID, ModType.ECLIPSE, ModType.MATCH_LIGHT, ModType.STREETLAMP,
        ModType.PROJECTOR_BEAM, ModType.PASSING_SHADOW, ModType.RGB_GLOW, ModType.SONAR_PING, ModType.WELDING,
        ModType.CHURCH_WINDOW, ModType.WHITEOUT, ModType.TUNNEL_LIGHTS, ModType.AMBIENT_GLOW, ModType.DARKROOM,
        ModType.STADIUM_LIGHTS, ModType.STAR_TRAILS, ModType.SHAPED_BOKEH, ModType.WATERLINE, ModType.SNOW_ON_LENS,
        ModType.FILM_SPLICE, ModType.THROUGH_GLASS, ModType.FLY_EYE, ModType.ZEBRA_STRIPES, ModType.SPLIT_PRISM, ModType.HIGH_ISO,
        ModType.FILMED_SCREEN, ModType.DIGITAL_ZOOM, ModType.NEARSIGHTED, ModType.TEARY_EYES, ModType.COLOR_BLIND,
        ModType.MIGRAINE_AURA, ModType.EYE_FLOATERS, ModType.SUN_SPOT, ModType.VR_VIEW, ModType.CRYSTAL_BALL, ModType.FLY_SCREEN,
        ModType.SPLIT_DIOPTER, ModType.POLARIZER, ModType.SCREEN_GLARE, ModType.SMUDGED_SCREEN, ModType.BURN_IN, ModType.DASHCAM,
        ModType.DRONE_HUD, ModType.HISTOGRAM, ModType.PEEK_FINGERS, ModType.CHAIN_FENCE, ModType.SCORE_BUG, ModType.NOW_PLAYING,
        ModType.LOCK_SCREEN, ModType.NOTIFICATION, ModType.PAUSE_MENU, ModType.VERSUS_HUD, ModType.RACING_HUD, ModType.BATTLE_MENU,
        ModType.HANDHELD_CONSOLE, ModType.LAPTOP, ModType.GROUND_GLASS, ModType.COCKPIT, ModType.CAR_DASHBOARD, ModType.STORYBOARD,
        ModType.TRADING_CARD, ModType.MAGAZINE_COVER, ModType.MOVIE_POSTER, ModType.EDIT_TIMELINE, ModType.SPLIT_SCREEN,
        ModType.MULTICAM, ModType.TEST_CARD, ModType.CHANNEL_SURF, ModType.STREAM_ALERT, ModType.SELFIE_CAMERA,
        ModType.CODE_SCANNER, ModType.CROP_TOOL, ModType.SCREENSHOT, ModType.HEART_MONITOR, ModType.HELMET_HUD, ModType.END_CREDITS,
        ModType.SILENT_CARD, ModType.INCOMING_CALL, ModType.NAVIGATION, ModType.RETRO_COMPUTER, ModType.TAPE_LOADING,
        ModType.PHOTO_CAROUSEL, ModType.FEED_POST, ModType.SHORT_VIDEO, ModType.SWIPE_CARD, ModType.KISS_CAM, ModType.TRAIL_CAMERA,
        ModType.DOORBELL_CAM, ModType.BABY_MONITOR,
    )

    fun has(t: ModType) = t in TYPES

    /** [m] is drawn on the screen: as set on it, else by its type. */
    fun on(m: VisualMod) = m.screen ?: has(m.type)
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
    SMEAR("Smear & fade", FxTab.EFFECTS),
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
    DECAL_CRITTER("Critters & nature", FxTab.DECALS),
    DECAL_OBJECT("Props & objects", FxTab.DECALS),
    DECAL_SYMBOL("Symbols & icons", FxTab.DECALS),
    DECAL_SEASON("Holidays & seasons", FxTab.DECALS),

    // Backgrounds tab: things that fill the whole frame (then the Background variations)
    PATTERNS("Patterns", FxTab.BACKGROUNDS),
    WEATHER("Weather & sky", FxTab.BACKGROUNDS),
    PARTICLES("Floating & party", FxTab.BACKGROUNDS),
    FRAME_OVERLAY("Frame overlays", FxTab.BACKGROUNDS),

    // Screen space tab ([ScreenSpace]): on the screen, not in the scene
    SCREEN_LENS("Lens & film", FxTab.SCREEN),
    SCREEN_LIGHT("Screen lights", FxTab.SCREEN),
    SCREEN_FRAME("Screen bars & frames", FxTab.SCREEN),

    // Borders tab ([BorderSets]: 40 patterns x 10 looks)
    BORDER_LINES("Lines & glow", FxTab.BORDERS),
    BORDER_WAVES("Waves & ropes", FxTab.BORDERS),
    BORDER_SHAPES("Shapes", FxTab.BORDERS),
    BORDER_EDGES("Edges & arrows", FxTab.BORDERS),
    BORDER_CUTE("Hearts, stars & more", FxTab.BORDERS),
    BORDER_NATURE("Fire, leaves & gems", FxTab.BORDERS),
    BORDER_BANDS("Bands & corners", FxTab.BORDERS),
    BORDER_VIGNETTE("Vignettes & shades", FxTab.BORDERS),
    BORDER_GLOWS("Glows & light", FxTab.BORDERS),
    BORDER_GRUNGE("Hatching & dirt", FxTab.BORDERS),
    BORDER_PATTERNS("Border patterns", FxTab.BORDERS),
    BORDER_FRAMES("Simple frames", FxTab.BORDERS),
    BORDER_PLAYFUL("Playful frames", FxTab.BORDERS),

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
        // eighth set: fire & glow, smears
        put(FxCat.ELEMENTAL, BLAZE, SPIRIT_FLAME, CARTOON_FIRE, PIXEL_FIRE, BURNING_UP, FIRE_SPARKS, SMOKY_FLAME, RED_HOT)
        put(FxCat.OUTLINE, RISING_GLOW, LIGHT_BEAMS)
        put(FxCat.SMEAR, PIXEL_SMEAR, DRIFT_AWAY, WIND_STREAKS, MELT_SMEAR, ECHO_SMEAR, CHROMA_SMEAR, DITHER_SMEAR, SAND_BLOW, GLITCH_DRAG, INK_BLEED)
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
        // decals of the seventh set (anim/GenFxDecals3..6.kt)
        put(
            FxCat.DECAL_FACE,
            ANGRY_BROWS, WORRIED_BROWS, WHISKERS, ANIMAL_NOSE, SWIRL_CHEEKS, ANIME_SHINE, SHIFTY_EYES, SLEEPY_LIDS, EYELASHES,
            FACE_GEMS, NOSEBLEED, BEARD, BUCK_TEETH, SHOCK_MOUTH, CAT_MOUTH,
        )
        put(
            FxCat.DECAL_HEAD,
            PIRATE_HAT, VIKING_HELMET, TIARA, HAIR_BOW, JESTER_HAT, BERET, FEZ, STRAW_HAT, HARD_HAT, NINJA_HEADBAND, SPACE_HELMET,
            FOX_EARS, DINO_SPIKES, HEAD_SPROUT, ELF_EARS,
        )
        put(
            FxCat.DECAL_WEAR,
            ROUND_GLASSES, STAR_GLASSES, SKI_GOGGLES, HERO_MASK, VR_HEADSET, PEARL_NECKLACE, SCARF, NECKTIE, NECK_BANDANA,
            HOOP_EARRINGS, LOLLIPOP, SNORKEL, MEDAL, CHOKER, EAR_FLOWER,
        )
        put(
            FxCat.DECAL_AROUND,
            HEART_ORBIT, STAR_ORBIT, FIRE_RING, ELECTRIC_RING, RAINBOW_RING, COMET_ORBIT, SAKURA_PETALS, FEATHERS, RISING_BUBBLES,
            CONFETTI_BURST, GEM_ORBIT, MAGIC_CIRCLE, GROUND_SHADOW, CUPID_ARROW, STAR_SHOWER, ZAP_SPARKS, FLOWER_RING,
            WIND_SWIRLS, SOUND_WAVES, SPOTLIGHT_BEAM,
        )
        put(
            FxCat.DECAL_BUBBLE,
            CHAT_MESSAGE, SCROLL_BANNER, WOODEN_SIGN, ROAD_SIGN, STOP_SIGN, DIRECTION_SIGN, CHALKBOARD, LOWER_THIRD, RPG_DIALOG,
            REACTION_PILL, THOUGHT_DOTS, MARQUEE_TICKER, POP_BUBBLE, TAPE_LABEL, LETTER_TILES,
        )
        put(
            FxCat.DECAL_BADGE,
            CIRCLE_STAMP, REJECTED_X, DISCOUNT_TAG, SHIELD_BADGE, RANK_CHEVRONS, LAUREL_WREATH, CROWN_BADGE, NUMBER_STAR,
            HEX_BADGE, THUMBS_UP, FIRE_STREAK, PAW_STAMP, CERT_SEAL, GREEN_CHECK, RARE_GEM_BADGE,
        )
        put(
            FxCat.DECAL_GAME,
            PIXEL_HEARTS, PROGRESS_RING, LOADING_BAR, CHECKPOINT_FLAG, POWER_ORB, TREASURE_CHEST, GAME_OVER, PAUSE_ICON,
            PLAY_ICON, EQUALIZER_BARS, WIFI_BARS, TYPING_CURSOR, COUNTDOWN, ROBOT_CHECK, DOWNLOAD_ICON, LIKE_COUNTER,
            SUBSCRIBE_BUTTON, FORCE_FIELD, KEY_PICKUP, STAR_COLLECT,
        )
        put(
            FxCat.DECAL_DOODLE,
            DOODLE_HEARTS, SQUIGGLES, DOODLE_SPIRAL, DOODLE_FLOWERS, DOODLE_SUN, DOODLE_BOLT, HIGHLIGHTER, CROSS_OUT,
            EXCLAIM_MARKS, CUT_LINE, TALLY_MARKS, PAINT_SPLAT, X_MARKS_SPOT, DOODLE_CLOUD, CORNER_BRACKETS,
        )
        put(
            FxCat.DECAL_CRITTER,
            TINY_BIRD, LANDING_BUTTERFLY, SNAIL, LADYBUG, HONEYBEES, SPIDER_DROP, GOLDFISH, FROG_PEEK, CAT_PAWS, DUCKLINGS,
            MUSHROOMS, GRASS_TUFT, SUNFLOWER, VINES, CLOUD_SEAT, MOON_STARS, PAW_PRINTS, SUN_BUDDY,
        )
        put(
            FxCat.DECAL_OBJECT,
            BALLOON_STRING, COFFEE_CUP, ICE_CREAM, PIZZA_SLICE, DONUT, MICROPHONE, PHOTO_CAMERA, BOOK_STACK, MAGIC_WAND, GIFT_BOX,
            UMBRELLA, BOBA_TEA, CARTOON_BOMB, DUMBBELL, MAGNIFIER_GLASS, BOUQUET, GLOW_STICKS, ALARM_CLOCK,
        )
        put(
            FxCat.DECAL_SYMBOL,
            PEACE_SIGN, YIN_YANG, INFINITY_SIGN, MAP_PIN, HASHTAG, BIG_NOTE, BOLT_ICON, SKULL_ICON, DIAMOND_ICON, MOON_ICON,
            FLAME_ICON, ANCHOR_ICON, LOCK_ICON, BROKEN_HEART, HAZARD_SIGN, EYE_ICON, BULLSEYE,
        )
        put(
            FxCat.DECAL_SEASON,
            JACK_O_LANTERN, WITCH_HAT, SPIDER_WEB, REINDEER_ANTLERS, XMAS_LIGHTS, HOLLY, ORNAMENT, EASTER_EGG, HEART_GARLAND,
            BIRTHDAY_CAKE, PARTY_BLOWER, FLAG_BUNTING, FIREWORK_POP, LEPRECHAUN_HAT, NEW_YEAR_GLASSES, SNOW_CAP, PAPER_LANTERN,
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
        // eleventh set (anim/GenFx11a.kt, GenFx11b.kt)
        put(FxCat.RETRO, PHOTOCOPY, RECEIPT_PRINT, E_INK, OSCILLOSCOPE, INTERLACE, ANTIQUE_PHOTO)
        put(FxCat.BLUR, ONION_SKIN)
        put(FxCat.REPEAT, ZOETROPE, LENTICULAR)
        put(FxCat.TRANSITION, PORTAL, PUNCH_THROUGH)
        // screen space (last: moves them out of the categories above)
        put(FxCat.SCREEN_LENS, LIGHT_LEAK, FILM_DAMAGE, VHS, CRT_CURVE, LENS_DROPS, THUNDER_FLASH, LENS_FLARE, CAMERA_FLASH, INVERT_FLASH)
        put(FxCat.SCREEN_LIGHT, PARTY_MODE, SEARCHLIGHTS, UNDERLIGHT, POLICE_LIGHTS, FIRELIGHT, WINDOW_LIGHT)
        put(FxCat.SCREEN_FRAME, BINOCULARS, LETTERBOX, REC_FRAME, FILM_STRIP, CURTAINS, CAMERA_SHUTTER)
        put(FxCat.SCREEN_LENS, LENS_DIRT, STEAMY_GLASS)
        put(FxCat.SCREEN_FRAME, EYE_BLINK)
        // twelfth set
        put(
            FxCat.SCREEN_LIGHT,
            LASER_SHOW, TV_GLOW, CAR_HEADLIGHTS, LIGHTHOUSE, PRISM_LIGHT, STAGE_WASH, NIGHT_DRIVE, RED_ALERT, MIRROR_BALL,
            FIREWORK_GLOW, SWINGING_LAMP, FLASHLIGHT, SUNRISE, GOBO_LIGHT, POWER_CUT,
        )
        put(
            FxCat.SCREEN_LENS,
            LENS_FRINGE, FILM_BURN, CUE_MARKS, WINDSHIELD_WIPER, FROSTY_LENS, UNDERWATER_VIEW, GATE_HAIR, ANAMORPHIC,
            FINGER_ON_LENS, AUTO_EXPOSURE, LENS_BUG, LENS_SPLAT, DEAD_PIXELS, LCD_PRESS,
        )
        put(
            FxCat.SCREEN_FRAME,
            FILM_LEADER, VIEWFINDER, VIDEO_CALL, STORY_BARS, LIVE_STREAM, GAME_HUD, TELESCOPE, OLD_TV, PHONE_FRAME, APP_WINDOW,
            SLIDE_PROJECTOR, PILLARBOX_BLUR, PICTURE_IN_PICTURE, INSTANT_REPLAY, VCR_OSD, VIDEO_PLAYER, ARCADE_SCREEN, AUDIENCE,
            PLANE_WINDOW, REARVIEW_MIRROR, PEEPHOLE,
        )
        // thirteenth set
        put(
            FxCat.SCREEN_LIGHT,
            SHADOW_PUPPET, COPIER_SCAN, TRAFFIC_LIGHT, TRAIN_SHADOWS, CLOUD_SHADOWS, RAINY_WINDOW, LOW_HEALTH, LAVA_LAMP, DANCE_FLOOR,
            CROWD_LIGHTS, LIGHT_PAINTING, LASER_GRID, ECLIPSE, MATCH_LIGHT, STREETLAMP, PROJECTOR_BEAM, PASSING_SHADOW, RGB_GLOW,
            SONAR_PING, WELDING, CHURCH_WINDOW, WHITEOUT, TUNNEL_LIGHTS, AMBIENT_GLOW, DARKROOM, STADIUM_LIGHTS, STAR_TRAILS,
        )
        put(
            FxCat.SCREEN_LENS,
            SHAPED_BOKEH, WATERLINE, SNOW_ON_LENS, FILM_SPLICE, THROUGH_GLASS, FLY_EYE, ZEBRA_STRIPES, SPLIT_PRISM, HIGH_ISO,
            FILMED_SCREEN, DIGITAL_ZOOM, NEARSIGHTED, TEARY_EYES, COLOR_BLIND, MIGRAINE_AURA, EYE_FLOATERS, SUN_SPOT, VR_VIEW,
            CRYSTAL_BALL, FLY_SCREEN, SPLIT_DIOPTER, POLARIZER, SCREEN_GLARE, SMUDGED_SCREEN, BURN_IN,
        )
        put(
            FxCat.SCREEN_FRAME,
            DASHCAM, DRONE_HUD, HISTOGRAM, PEEK_FINGERS, CHAIN_FENCE, SCORE_BUG, NOW_PLAYING, LOCK_SCREEN, NOTIFICATION, PAUSE_MENU,
            VERSUS_HUD, RACING_HUD, BATTLE_MENU, HANDHELD_CONSOLE, LAPTOP, GROUND_GLASS, COCKPIT, CAR_DASHBOARD, STORYBOARD,
            TRADING_CARD, MAGAZINE_COVER, MOVIE_POSTER, EDIT_TIMELINE, SPLIT_SCREEN, MULTICAM, TEST_CARD, CHANNEL_SURF, STREAM_ALERT,
            SELFIE_CAMERA, CODE_SCANNER, CROP_TOOL, SCREENSHOT, HEART_MONITOR, HELMET_HUD, END_CREDITS, SILENT_CARD, INCOMING_CALL,
            NAVIGATION, RETRO_COMPUTER, TAPE_LOADING, PHOTO_CAROUSEL, FEED_POST, SHORT_VIDEO, SWIPE_CARD, KISS_CAM, TRAIL_CAMERA,
            DOORBELL_CAM, BABY_MONITOR,
        )
    }

    /** The menu category of effect [t]: an explicit pick, else from its render group. */
    fun of(t: ModType): FxCat {
        if (BorderSets.isBorder(t)) return BorderSets.catOf(t)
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
        MotionCat("Follow & aim", listOf("lookAt", "constrain", "eyeFollow", "leanTo", "stretchTo", "leash"), MotionTab.SPECIAL),
        MotionCat("React to a target", listOf("avoid", "attract", "proximity"), MotionTab.SPECIAL),
        MotionCat("Around a target", listOf("orbitTarget", "hangFrom"), MotionTab.SPECIAL),
    )

    /**
     * Every category of the menu: the standard ones (only motions that exist), More; on the
     * Special tab Follow & aim, React to a target, Around a target, Drawn paths (a drawn path, a recorded move) and Rig (bones).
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
