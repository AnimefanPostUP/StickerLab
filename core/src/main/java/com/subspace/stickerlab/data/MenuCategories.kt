package com.subspace.stickerlab.data

import com.subspace.stickerlab.data.EffectType.*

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
    val TYPES: Set<EffectType> = setOf(
        EffectType.LIGHT_LEAK, EffectType.FILM_DAMAGE, EffectType.VHS, EffectType.CRT_CURVE, EffectType.LENS_DROPS, EffectType.THUNDER_FLASH,
        EffectType.LENS_FLARE, EffectType.CAMERA_FLASH, EffectType.INVERT_FLASH,
        EffectType.PARTY_MODE, EffectType.SEARCHLIGHTS, EffectType.UNDERLIGHT, EffectType.POLICE_LIGHTS, EffectType.FIRELIGHT, EffectType.WINDOW_LIGHT,
        EffectType.BINOCULARS, EffectType.LETTERBOX, EffectType.REC_FRAME, EffectType.FILM_STRIP, EffectType.CURTAINS, EffectType.CAMERA_SHUTTER,
        EffectType.LENS_DIRT, EffectType.STEAMY_GLASS, EffectType.EYE_BLINK,
        // twelfth set (anim/GenFx12a.kt, GenFx12b.kt)
        EffectType.LASER_SHOW, EffectType.TV_GLOW, EffectType.CAR_HEADLIGHTS, EffectType.LIGHTHOUSE, EffectType.PRISM_LIGHT, EffectType.STAGE_WASH,
        EffectType.NIGHT_DRIVE, EffectType.RED_ALERT, EffectType.MIRROR_BALL, EffectType.FIREWORK_GLOW, EffectType.SWINGING_LAMP, EffectType.FLASHLIGHT,
        EffectType.SUNRISE, EffectType.GOBO_LIGHT, EffectType.POWER_CUT,
        EffectType.LENS_FRINGE, EffectType.FILM_BURN, EffectType.CUE_MARKS, EffectType.WINDSHIELD_WIPER, EffectType.FROSTY_LENS, EffectType.UNDERWATER_VIEW,
        EffectType.GATE_HAIR, EffectType.ANAMORPHIC, EffectType.FINGER_ON_LENS, EffectType.AUTO_EXPOSURE, EffectType.LENS_BUG, EffectType.LENS_SPLAT,
        EffectType.DEAD_PIXELS, EffectType.LCD_PRESS,
        EffectType.FILM_LEADER, EffectType.VIEWFINDER, EffectType.VIDEO_CALL, EffectType.STORY_BARS, EffectType.LIVE_STREAM, EffectType.GAME_HUD,
        EffectType.TELESCOPE, EffectType.OLD_TV, EffectType.PHONE_FRAME, EffectType.APP_WINDOW, EffectType.SLIDE_PROJECTOR, EffectType.PILLARBOX_BLUR,
        EffectType.PICTURE_IN_PICTURE, EffectType.INSTANT_REPLAY, EffectType.VCR_OSD, EffectType.VIDEO_PLAYER, EffectType.ARCADE_SCREEN,
        EffectType.AUDIENCE, EffectType.PLANE_WINDOW, EffectType.REARVIEW_MIRROR, EffectType.PEEPHOLE,
        // thirteenth set (anim/GenFx13a.kt .. GenFx13d.kt)
        EffectType.SHADOW_PUPPET, EffectType.COPIER_SCAN, EffectType.TRAFFIC_LIGHT, EffectType.TRAIN_SHADOWS, EffectType.CLOUD_SHADOWS,
        EffectType.RAINY_WINDOW, EffectType.LOW_HEALTH, EffectType.LAVA_LAMP, EffectType.DANCE_FLOOR, EffectType.CROWD_LIGHTS,
        EffectType.LIGHT_PAINTING, EffectType.LASER_GRID, EffectType.ECLIPSE, EffectType.MATCH_LIGHT, EffectType.STREETLAMP,
        EffectType.PROJECTOR_BEAM, EffectType.PASSING_SHADOW, EffectType.RGB_GLOW, EffectType.SONAR_PING, EffectType.WELDING,
        EffectType.CHURCH_WINDOW, EffectType.WHITEOUT, EffectType.TUNNEL_LIGHTS, EffectType.AMBIENT_GLOW, EffectType.DARKROOM,
        EffectType.STADIUM_LIGHTS, EffectType.STAR_TRAILS, EffectType.SHAPED_BOKEH, EffectType.WATERLINE, EffectType.SNOW_ON_LENS,
        EffectType.FILM_SPLICE, EffectType.THROUGH_GLASS, EffectType.FLY_EYE, EffectType.ZEBRA_STRIPES, EffectType.SPLIT_PRISM, EffectType.HIGH_ISO,
        EffectType.FILMED_SCREEN, EffectType.DIGITAL_ZOOM, EffectType.NEARSIGHTED, EffectType.TEARY_EYES, EffectType.COLOR_BLIND,
        EffectType.MIGRAINE_AURA, EffectType.EYE_FLOATERS, EffectType.SUN_SPOT, EffectType.VR_VIEW, EffectType.CRYSTAL_BALL, EffectType.FLY_SCREEN,
        EffectType.SPLIT_DIOPTER, EffectType.POLARIZER, EffectType.SCREEN_GLARE, EffectType.SMUDGED_SCREEN, EffectType.BURN_IN, EffectType.DASHCAM,
        EffectType.DRONE_HUD, EffectType.HISTOGRAM, EffectType.PEEK_FINGERS, EffectType.CHAIN_FENCE, EffectType.SCORE_BUG, EffectType.NOW_PLAYING,
        EffectType.LOCK_SCREEN, EffectType.NOTIFICATION, EffectType.PAUSE_MENU, EffectType.VERSUS_HUD, EffectType.RACING_HUD, EffectType.BATTLE_MENU,
        EffectType.HANDHELD_CONSOLE, EffectType.LAPTOP, EffectType.GROUND_GLASS, EffectType.COCKPIT, EffectType.CAR_DASHBOARD, EffectType.STORYBOARD,
        EffectType.TRADING_CARD, EffectType.MAGAZINE_COVER, EffectType.MOVIE_POSTER, EffectType.EDIT_TIMELINE, EffectType.SPLIT_SCREEN,
        EffectType.MULTICAM, EffectType.TEST_CARD, EffectType.CHANNEL_SURF, EffectType.STREAM_ALERT, EffectType.SELFIE_CAMERA,
        EffectType.CODE_SCANNER, EffectType.CROP_TOOL, EffectType.SCREENSHOT, EffectType.HEART_MONITOR, EffectType.HELMET_HUD, EffectType.END_CREDITS,
        EffectType.SILENT_CARD, EffectType.INCOMING_CALL, EffectType.NAVIGATION, EffectType.RETRO_COMPUTER, EffectType.TAPE_LOADING,
        EffectType.PHOTO_CAROUSEL, EffectType.FEED_POST, EffectType.SHORT_VIDEO, EffectType.SWIPE_CARD, EffectType.KISS_CAM, EffectType.TRAIL_CAMERA,
        EffectType.DOORBELL_CAM, EffectType.BABY_MONITOR,
        // lenses in front of the camera (ext/LensFx.kt)
        EffectType.LENS_WIDE, EffectType.LENS_FRESNEL, EffectType.LENS_ROD, EffectType.LENS_PANO, EffectType.LENS_BIFOCAL,
        EffectType.LENS_LIQUID, EffectType.LENS_CONE, EffectType.LENS_RING, EffectType.LENS_CALCITE, EffectType.LENS_PRISM,
        // ext batch two
        EffectType.RACK_FOCUS_BOUNCE, EffectType.SOFTFOCUS_PULL, EffectType.MACRO_DEPTH, EffectType.TILTSHIFT_MINI, EffectType.SWIRLY_BOKEH,
        EffectType.CATEYE_BOKEH, EffectType.ANAMORPHIC_STREAKS, EffectType.STARFILTER, EffectType.DIFFUSION_FILTER, EffectType.PROMIST_BLOOM,
        EffectType.VINTAGE_SWIRL, EffectType.CHROMA_EDGE_PULL, EffectType.FOCUS_HUNTING, EffectType.IRIS_PULSE, EffectType.LENS_CLEAN_WIPE,
        EffectType.FOCUS_RING, EffectType.LONG_EXPOSURE_STARS, EffectType.FREEZE_BORDER, EffectType.DIOPTER_BLUR, EffectType.FILM_DUST_PASS,
        EffectType.DIRTY_WINDSHIELD, EffectType.STEAM_MIRROR, EffectType.RAIN_ON_CAMERA, EffectType.CRACKED_SCREEN, EffectType.TORN_CORNER_OVERLAY,
        EffectType.TAPE_CROSSES, EffectType.POLAROID_STACK_EDGE, EffectType.STICKER_SHEET_BORDER, EffectType.SPROCKET_ROLL, EffectType.COBWEB_CORNERS,
        EffectType.IVY_FRAME, EffectType.CURTAIN_SIDES, EffectType.CREDITS_BAR, EffectType.BARCODE_SCAN, EffectType.MINIMAP_CORNER,
        EffectType.RADAR_SWEEP_SCREEN, EffectType.QUEST_BANNER, EffectType.CAPTURE_CORNERS,
        // fourteenth set (anim/GenFx14c.kt, GenFx14d.kt)
        EffectType.TIPSY, EffectType.HYPNOTIZED, EffectType.FAINTING, EffectType.SEEING_STARS, EffectType.ROSE_GLASSES, EffectType.ASTIGMATISM,
        EffectType.DAMAGE_FLASH, EffectType.DIP_TO_BLACK, EffectType.PAPARAZZI, EffectType.MAGIC_BURST, EffectType.HAZARD_ALERT, EffectType.SPOTTED,
        // fifteenth set (anim/GenFx15.kt)
        EffectType.FOLLOW_SPOTS, EffectType.CONCERT_HAZE, EffectType.COLOR_CHASE, EffectType.MOVING_HEADS, EffectType.LED_CURTAIN, EffectType.FOOTLIGHTS, EffectType.BLINDERS, EffectType.PYRO_FLAMES,
        EffectType.DESK_LAMP, EffectType.FRIDGE_LIGHT, EffectType.RING_LIGHT, EffectType.BUG_ZAPPER, EffectType.HEAT_LAMP, EffectType.STUDIO_LIGHTS, EffectType.FLUORESCENT, EffectType.AQUARIUM_GLOW,
        EffectType.LEAF_SHADOWS, EffectType.TREE_FLICKER, EffectType.SUN_ON_WATER, EffectType.CURTAIN_GLOW, EffectType.NEON_WINDOW, EffectType.MORNING_MIST, EffectType.STORM_LIGHT,
        EffectType.FLASHBANG, EffectType.ELECTRIC_SHOCK, EffectType.POISONED, EffectType.FREEZING, EffectType.HEALING, EffectType.WARNING_BEACON, EffectType.OVERHEAT,
        EffectType.SC_COMIC_HALFTONE, EffectType.SC_THERMAL_HUD, EffectType.SC_NIGHT_GOGGLES, EffectType.SC_RAINBOW_PRISM, EffectType.SC_STAGE_TRUSS,
        EffectType.SC_CAMCORDER_90S, EffectType.SC_SNIPER_SCOPE, EffectType.SC_SUBWAY_WINDOW, EffectType.SC_NEON_SIGN_GLOW, EffectType.SC_VHS_TRACKING,
        EffectType.SC_HEART_VIGNETTE, EffectType.SC_LIGHTNING_STORM, EffectType.SC_ARCADE_BEZEL, EffectType.SC_UNDERWATER_BUBBLES, EffectType.SC_FROST_CORNERS,
        EffectType.SC_POLAROID_SNAP, EffectType.SC_FIREFLY_NIGHT, EffectType.SC_GLITCH_BARS, EffectType.SC_SPOTLIGHT_SWEEP, EffectType.SC_BUBBLE_TEA_HUD,
        EffectType.LENS2_FISHEYE_ULTRA, EffectType.LENS2_FISHEYE_SOFT, EffectType.LENS2_FISHEYE_PULSE, EffectType.LENS2_BARREL_WIDE, EffectType.LENS2_PINCUSHION_TIGHT,
        EffectType.LENS2_MUSTACHE_WARP, EffectType.LENS2_ANAMORPHIC_H, EffectType.LENS2_ANAMORPHIC_V, EffectType.LENS2_PANINI_PROJ, EffectType.LENS2_MERCATOR_CURVE,
        EffectType.LENS2_SPHERE_BUBBLE, EffectType.LENS2_DOME_GLASS, EffectType.LENS2_CONCAVE_MIRROR, EffectType.LENS2_CONVEX_MIRROR, EffectType.LENS2_HYPERBOLIC,
        EffectType.LENS2_LOG_POLAR, EffectType.LENS2_TINY_PLANET_LENS, EffectType.LENS2_WORMHOLE_LENS, EffectType.LENS2_BLACK_HOLE_LENS, EffectType.LENS2_GRAVITY_LENS,
        EffectType.LENS2_FRESNEL_RINGS, EffectType.LENS2_FRESNEL_SQUARE, EffectType.LENS2_FRESNEL_HEX, EffectType.LENS2_BULLSEYE_GLASS, EffectType.LENS2_RIPPLE_LENS,
        EffectType.LENS2_DROPLET_CENTER, EffectType.LENS2_DROPLET_GRID, EffectType.LENS2_RAIN_DROP_LENS, EffectType.LENS2_DEW_BEADS, EffectType.LENS2_OIL_DROP_LENS,
        EffectType.LENS2_CYLINDER_H, EffectType.LENS2_CYLINDER_V, EffectType.LENS2_CYLINDER_DIAG, EffectType.LENS2_FLUTED_GLASS, EffectType.LENS2_REEDED_GLASS,
        EffectType.LENS2_RIBBED_VERTICAL, EffectType.LENS2_RIBBED_HORIZ, EffectType.LENS2_CORRUGATED_LENS, EffectType.LENS2_LOUVER_GLASS, EffectType.LENS2_VENETIAN_LENS,
        EffectType.LENS2_PRISM_TRI, EffectType.LENS2_PRISM_HEX, EffectType.LENS2_PRISM_SPLIT, EffectType.LENS2_PRISM_KALEIDO, EffectType.LENS2_PRISM_MIRROR,
        EffectType.LENS2_BIFOCAL_TOP, EffectType.LENS2_BIFOCAL_BOT, EffectType.LENS2_BIFOCAL_SPLIT, EffectType.LENS2_MAGNIFIER_ROUND, EffectType.LENS2_MAGNIFIER_SQ,
        EffectType.LENS2_JEWEL_FACETS, EffectType.LENS2_DIAMOND_CUT_LENS, EffectType.LENS2_CRYSTAL_BALL_LENS, EffectType.LENS2_ICE_BLOCK_LENS, EffectType.LENS2_QUARTZ_LENS,
        EffectType.LENS2_TWIRL_CENTER, EffectType.LENS2_TWIRL_PULSE, EffectType.LENS2_SWIRL_VORTEX, EffectType.LENS2_WHIRLPOOL_LENS, EffectType.LENS2_SPIRAL_GLASS,
        EffectType.LENS2_WAVE_SIN_H, EffectType.LENS2_WAVE_SIN_V, EffectType.LENS2_WAVE_CROSS, EffectType.LENS2_HEAT_SHIMMER_LENS, EffectType.LENS2_MIRAGE_LENS,
        EffectType.LENS2_WATER_SURFACE_LENS, EffectType.LENS2_POOL_CAUSTIC_LENS, EffectType.LENS2_UNDERWATER_BEND, EffectType.LENS2_JELLY_LENS, EffectType.LENS2_WOBBLE_GLASS,
        EffectType.LENS2_FUNHOUSE_TALL, EffectType.LENS2_FUNHOUSE_WIDE, EffectType.LENS2_FUNHOUSE_WAVE, EffectType.LENS2_FUNHOUSE_PINCH, EffectType.LENS2_FUNHOUSE_BULGE,
        EffectType.LENS2_TILT_TOP, EffectType.LENS2_TILT_BOT, EffectType.LENS2_TILT_LEFT, EffectType.LENS2_TILT_RIGHT, EffectType.LENS2_DUTCH_LENS,
        EffectType.LENS2_KEYSTONE_H, EffectType.LENS2_KEYSTONE_V, EffectType.LENS2_TRAPEZOID_LENS, EffectType.LENS2_PERSPECTIVE_FLOOR, EffectType.LENS2_PERSPECTIVE_CEIL,
        EffectType.LENS2_FLY_EYE_HEX, EffectType.LENS2_FLY_EYE_GRID, EffectType.LENS2_COMPOUND_LENS, EffectType.LENS2_MOSAIC_LENS, EffectType.LENS2_GLASS_BLOCKS_LENS,
        EffectType.LENS2_PEBBLE_GLASS, EffectType.LENS2_HAMMERED_GLASS, EffectType.LENS2_FROSTED_REFRACT, EffectType.LENS2_CRACKED_LENS, EffectType.LENS2_SHATTER_GLASS,
        EffectType.LENS2_DOUBLE_VISION_LENS, EffectType.LENS2_GHOST_GLASS, EffectType.LENS2_ECHO_LENS, EffectType.LENS2_ZOETROPE_LENS, EffectType.LENS2_CRT_BULGE_LENS,
    )

    fun has(t: EffectType) = t in TYPES

    /** [m] is drawn on the screen: as set on it, else by its type. */
    fun on(m: Effect) = m.screen ?: has(m.type)
}

/**
 * The pages of the add-effect menu: the sub navbar under a tab ([tab]), in menu order. A page
 * holds a few categories ([FxCat]: the jump strip beside the grid) of effects that belong
 * together, so no tab shows dozens of categories at once. [label]: its full name (search, titles);
 * [short]: the one-word name on its sub navbar chip (all of a tab's fit one row).
 */
enum class FxPage(val label: String, val tab: Int, val short: String = label) {
    // Effects tab
    FX_COLOR("Color", FxTab.EFFECTS),
    FX_STYLE("Style", FxTab.EFFECTS),
    FX_OUTLINE("Outline", FxTab.EFFECTS, "Edge"),
    FX_LIGHT("Light", FxTab.EFFECTS),
    FX_DEFORM("Deform", FxTab.EFFECTS, "Warp"),
    FX_GLITCH("Glitch", FxTab.EFFECTS),
    FX_MOMENTS("Transitions", FxTab.EFFECTS, "In/Out"),
    FX_DEPTH("Depth", FxTab.EFFECTS),
    /** What is simulated: worked out from one moment to the next ([com.subspace.stickerlab.anim.LoopSim]). */
    FX_FLUID("Fluid", FxTab.EFFECTS),
    /** Tools that work with pictures (nodes, grab writes, masks) rather than looks of their own. */
    FX_SPECIAL("Special", FxTab.EFFECTS),

    // Decals tab
    DC_WEAR("Face & wear", FxTab.DECALS, "Face"),
    DC_AROUND("Around", FxTab.DECALS),
    DC_SIGNS("Signs & UI", FxTab.DECALS, "Signs"),
    DC_DOODLE("Doodles & props", FxTab.DECALS, "Doodle"),

    // Backgrounds tab: the Background variations by kind ([BgPages]), then what is laid over the frame
    BG_BASICS("Basics", FxTab.BACKGROUNDS, "Plain"),
    BG_STRIPES("Stripes", FxTab.BACKGROUNDS, "Lines"),
    BG_PATTERNS("Patterns", FxTab.BACKGROUNDS, "Tiles"),
    BG_CIRCLES("Circles", FxTab.BACKGROUNDS, "Rings"),
    BG_NOISE("Noise", FxTab.BACKGROUNDS),
    /** The simulated ones ([FX_FLUID]) that fill the frame. */
    BG_FLUID("Fluid", FxTab.BACKGROUNDS),
    BG_CUTE("Cute", FxTab.BACKGROUNDS),
    BG_THEMES("Themes", FxTab.BACKGROUNDS, "Theme"),
    BG_OVERLAYS("Scenes & overlays", FxTab.BACKGROUNDS, "Scene"),

    // Screen space tab
    SC_LENS("Lens & film", FxTab.SCREEN, "Lens"),
    SC_LIGHTS("Lights", FxTab.SCREEN),
    SC_VIEWS("Views", FxTab.SCREEN),
    SC_SCREENS("Screens & HUDs", FxTab.SCREEN, "HUD"),
    /** Background styles laid over the picture ([ScreenStyles]). */
    SC_OVER("Weather & overlays", FxTab.SCREEN, "Over"),

    // Borders tab
    BD_LINES("Lines", FxTab.BORDERS),
    BD_SHAPES("Shapes", FxTab.BORDERS),
    BD_SHADES("Shades & glow", FxTab.BORDERS, "Glow"),
    BD_BANDS("Bands & patterns", FxTab.BORDERS, "Bands"),

    // Text tab
    TX_IN_OUT("In & out", FxTab.TEXT, "In/Out"),
    TX_MOTION("Motion", FxTab.TEXT),
    TX_LOOK("Look & mood", FxTab.TEXT, "Look"),
    ;

    companion object {
        /** The pages of menu tab [tab], in order. */
        fun of(tab: Int): List<FxPage> = entries.filter { it.tab == tab }
    }
}

/**
 * The categories of the add-effect menu, in menu order (each on its [page]). Only for the menu (and
 * its search): the renderer goes by [EffectSpec.group]. [tab]: the menu tab the category is listed in.
 */
enum class FxCat(val label: String, val page: FxPage) {
    // Effects › Color: colors that move, plain color changes, ready-made photo looks
    COLOR_SHIFT("Color shifts", FxPage.FX_COLOR),
    GRADIENTS("Gradients", FxPage.FX_COLOR),
    COLOR("Adjust & recolor", FxPage.FX_COLOR),
    FILTER("Photo & film looks", FxPage.FX_COLOR),
    CAM_FILTER("Camera filters", FxPage.FX_COLOR),
    // Effects › Style: the whole picture redrawn in another medium
    RETRO("Retro & screens", FxPage.FX_STYLE),
    STYLIZE("Drawn & painted", FxPage.FX_STYLE),
    STYLE_PRINT("Print & paper", FxPage.FX_STYLE),
    STYLE_CRAFT("Crafts & mosaics", FxPage.FX_STYLE),
    // Effects › Outline: around the shape, on its border
    OUTLINE("Outlines", FxPage.FX_OUTLINE),
    EDGE_LINES("Along the edge", FxPage.FX_OUTLINE),
    OUTLINE_GLOW("Glow & shadow", FxPage.FX_OUTLINE),
    FIRE("Fire & smoke", FxPage.FX_OUTLINE),
    ELEMENTAL("Ice, goo & energy", FxPage.FX_OUTLINE),
    // Effects › Light: light on the element and what it is made of
    LIGHT("Light", FxPage.FX_LIGHT),
    MATERIAL("Shiny & glossy", FxPage.FX_LIGHT),
    MATERIAL_NATURAL("Natural & worn", FxPage.FX_LIGHT),
    SPOTLIGHTS("Spotlights", FxPage.FX_LIGHT),
    LASERS("Lasers", FxPage.FX_LIGHT),
    // Effects › Deform: the shape bent, squished, copied or smeared
    WARP("Warp & lens", FxPage.FX_DEFORM),
    WARP_SQUISH("Squish & stretch", FxPage.FX_DEFORM),
    REPEAT("Mirror & repeat", FxPage.FX_DEFORM),
    SMEAR("Smear & fade", FxPage.FX_DEFORM),
    MOVED("Moved & stretched", FxPage.FX_DEFORM),
    CROWD("Crowds & formations", FxPage.FX_DEFORM),
    // Effects › Glitch
    GLITCH("Glitch", FxPage.FX_GLITCH),
    BLUR("Blur & echoes", FxPage.FX_GLITCH),
    // Effects › Transitions: in and out, the camera, memes
    TRANSITION("Wipes & reveals", FxPage.FX_MOMENTS),
    TRANSITION_BREAK("Break apart & pop", FxPage.FX_MOMENTS),
    CAMERA("Camera", FxPage.FX_MOMENTS),
    MEME("Meme", FxPage.FX_MOMENTS),
    // Effects › Depth: by how far away things are ([com.subspace.stickerlab.anim.DepthFx])
    DEPTH_FOCUS("Focus & haze", FxPage.FX_DEPTH),
    DEPTH_LIGHT("Light between layers", FxPage.FX_DEPTH),
    DEPTH_LOOK("Looks by distance", FxPage.FX_DEPTH),
    DEPTH_MOVE("Moving in depth", FxPage.FX_DEPTH),
    // Effects › Special
    SPECIAL("Nodes, grabs & masks", FxPage.FX_SPECIAL),
    /** Worked out from one moment to the next ([com.subspace.stickerlab.anim.LoopSim]). */
    SIMULATION("Water, smoke & waves", FxPage.FX_FLUID),
    SIM_FALLS("Waterfalls", FxPage.FX_FLUID),

    // Decals tab: things drawn on their own (props, marks, badges) that do not fill the frame
    DECAL_FACE("Face & eyes", FxPage.DC_WEAR),
    DECAL_HEAD("Hats & headwear", FxPage.DC_WEAR),
    DECAL_WEAR("Accessories", FxPage.DC_WEAR),
    DECAL_AROUND("Around & floating", FxPage.DC_AROUND),
    DECAL_CRITTER("Critters & nature", FxPage.DC_AROUND),
    DECAL_SEASON("Holidays & seasons", FxPage.DC_AROUND),
    DECAL_BUBBLE("Bubbles & signs", FxPage.DC_SIGNS),
    DECAL_BADGE("Stamps & badges", FxPage.DC_SIGNS),
    DECAL_GAME("Game & UI", FxPage.DC_SIGNS),
    DECAL_DOODLE("Doodles & marks", FxPage.DC_DOODLE),
    DECAL_OBJECT("Props & objects", FxPage.DC_DOODLE),
    DECAL_SYMBOL("Symbols & icons", FxPage.DC_DOODLE),

    // Backgrounds tab: effects that fill the whole frame (the Background variations are on [BgPages])
    GRADIENT_BGS("Gradients", FxPage.BG_BASICS),
    PATTERNS("Patterns & backdrops", FxPage.BG_BASICS),
    /** Put together from settings; the single drawings of the page ([BgPages]) are their variants. */
    PATTERN_MAKERS("Shape & line patterns", FxPage.BG_CUTE),
    WEATHER("Weather & sky", FxPage.BG_OVERLAYS),
    PARTICLES("Floating & party", FxPage.BG_OVERLAYS),
    SCENE_CITY("City & streets", FxPage.BG_OVERLAYS),
    SCENE_LAND("Landscapes", FxPage.BG_OVERLAYS),
    SCENE_SPACE("Planets & space", FxPage.BG_OVERLAYS),
    SCENE_SMOKE("Smoke & fire", FxPage.BG_OVERLAYS),
    /** Worked out from one moment to the next, and moved by the elements ([com.subspace.stickerlab.anim.Movers]). */
    SCENE_SIM("Living water & smoke", FxPage.BG_FLUID),
    SCENE_FALLS("Waterfalls", FxPage.BG_FLUID),
    SCENE_DEBRIS("Debris & objects", FxPage.BG_OVERLAYS),

    // Screen space tab ([ScreenSpace]): on the screen, not in the scene
    SCREEN_LENS("On the lens", FxPage.SC_LENS),
    SCREEN_BEND("Lens distortion", FxPage.SC_LENS),
    SCREEN_FILM("Film, tape & pixels", FxPage.SC_LENS),
    SCREEN_EYES("Eyes & vision", FxPage.SC_LENS),
    SCREEN_LIGHT("Party & stage", FxPage.SC_LIGHTS),
    SCREEN_LAMP("Lamps & glow", FxPage.SC_LIGHTS),
    SCREEN_OUTSIDE("Sky & passing by", FxPage.SC_LIGHTS),
    SCREEN_FLASH("Flashes & alerts", FxPage.SC_LIGHTS),
    SCREEN_FRAME("Camera & film", FxPage.SC_VIEWS),
    SCREEN_LOOK("Look through", FxPage.SC_VIEWS),
    SCREEN_DEVICE("Phones & apps", FxPage.SC_SCREENS),
    SCREEN_TV("TV & games", FxPage.SC_SCREENS),

    // Borders tab ([BorderSets]: 40 patterns x 10 looks)
    BORDER_LINES("Lines & glow", FxPage.BD_LINES),
    BORDER_WAVES("Waves & ropes", FxPage.BD_LINES),
    BORDER_EDGES("Edges & arrows", FxPage.BD_LINES),
    BORDER_FRAMES("Simple frames", FxPage.BD_LINES),
    BORDER_SHAPES("Shapes", FxPage.BD_SHAPES),
    BORDER_CUTE("Hearts, stars & more", FxPage.BD_SHAPES),
    BORDER_NATURE("Fire, leaves & gems", FxPage.BD_SHAPES),
    BORDER_PLAYFUL("Playful frames", FxPage.BD_SHAPES),
    BORDER_VIGNETTE("Vignettes & shades", FxPage.BD_SHADES),
    BORDER_GLOWS("Glows & light", FxPage.BD_SHADES),
    BORDER_GRUNGE("Hatching & dirt", FxPage.BD_SHADES),
    BORDER_BANDS("Bands & corners", FxPage.BD_BANDS),
    BORDER_PATTERNS("Border patterns", FxPage.BD_BANDS),

    // Text tab (only effects of EffectGroup.TEXT)
    TEXT_IN_OUT("Text in & out", FxPage.TX_IN_OUT),
    TEXT_MOTION("Text motion", FxPage.TX_MOTION),
    TEXT_LOOK("Text look", FxPage.TX_LOOK),
    TEXT_MOOD("Text moods", FxPage.TX_LOOK),
    ;

    val tab: Int get() = page.tab
}

/**
 * The Background effect's variations ([com.subspace.stickerlab.anim.BgStyles.CATEGORIES], by index)
 * on the Backgrounds tab's pages, in menu order. Every category is on exactly one page.
 */
object BgPages {
    val PAGES: Map<FxPage, List<Int>> = linkedMapOf(
        // plain colors and gradients
        FxPage.BG_BASICS to listOf(10),
        // stripes & lines, zigzags & chevrons, waves & flow
        FxPage.BG_STRIPES to listOf(0, 11, 4),
        // dots & circles, grids & tiles, geometric, bold & graphic, textiles & paper
        FxPage.BG_PATTERNS to listOf(1, 2, 12, 29, 15),
        // rays & spirals, kaleidoscope & mandala, op art & illusions, psychedelic
        FxPage.BG_CIRCLES to listOf(3, 20, 13, 18),
        // clouds & noise, fluid & marble, cells & organic, crystals & gems, glitch & noise art
        FxPage.BG_NOISE to listOf(5, 21, 6, 24, 28),
        // shapes, funny & cute, soft & pastel, food & sweets, party & holiday
        FxPage.BG_CUTE to listOf(7, 14, 27, 22, 19),
        // nature & elements, weather & sky, space & light, retro & pop, comic & manga, tech & digital, sci-fi & HUD
        FxPage.BG_THEMES to listOf(16, 23, 9, 8, 25, 17, 26),
    )

    /** The variation categories on [page] (none on pages without variations). */
    fun of(page: FxPage): List<Int> = PAGES[page].orEmpty()
}

object FxCategories {
    /**
     * Each effect's category and its place in it ([rank]: the order it is listed in below, so
     * similar effects sit together). Effects not listed go by their render group, after these.
     */
    private val rank = HashMap<EffectType, Int>()
    private val explicit: Map<EffectType, FxCat> = buildMap {
        fun put(cat: FxCat, vararg types: EffectType) = types.forEach { put(it, cat); rank[it] = rank.size }
        // ---- Effects tab -------------------------------------------------------------------------
        put(FxCat.SPECIAL, NODE_FX, MASK, GRAB_PASS)
        put(
            FxCat.COLOR_SHIFT,
            HUE_CYCLE, STROBE, TINT_PULSE, RAINBOW, HUE_WAVE, SAT_PULSE, TEMP_SWEEP, LUMA_RAINBOW, PALETTE_SHUFFLE,
            DAY_NIGHT, HUE_AROUND, HUE_CHECKER, COLOR_FOCUS, HUE_CELLS, BRIGHT_WAVE, LIGHT_INVERT,
            CHANNEL_SWAP, COLOR_POP,
        )
        put(FxCat.GRADIENTS, GRADIENT, WAVE_GRADIENT, GRADIENT_MAP, GRADIENT_SWEEP)
        put(
            FxCat.COLOR,
            ADJUST, BLACK_WHITE, COLOR_KEY, CURVES, SHARPEN, POSTERIZE, HUE_STEPS, DUOTONE, THRESHOLD, SOLARIZE,
            SPLIT_TONE, NEONIZE, PASTELIZE, CANDY_COLORS,
        )
        put(
            FxCat.FILTER,
            PHOTO_FILTER, NOISE, CYANOTYPE, TWO_STRIP, EXPIRED_FILM, NIGHT_CITY, BW_FILM, MATTE_FADE, SUN_BLEACHED,
            UNDERWATER_TINT, GOLDEN_HOUR, MOONLIGHT, LOFI, LOW_KEY, NEGATIVE_FILM, CROSS_PROCESS, BLEACH_BYPASS, INFRARED,
            BLACKLIGHT, PHOTO_DEVELOP,
        )
        put(
            FxCat.CAM_FILTER,
            CAM_VIVID, CAM_VIVID_WARM, CAM_VIVID_COOL, CAM_DRAMATIC, CAM_DRAMATIC_WARM, CAM_DRAMATIC_COOL, CAM_MONO,
            CAM_SILVERTONE, CAM_CHARCOAL, CAM_SUNNY, CAM_CHILLY, CAM_PASTEL, CAM_ROSY, CAM_PEACHY, CAM_MINT,
            CAM_LAVENDER, CAM_CRISP, CAM_MOODY, CAM_PORTRAIT_FILM, CAM_SLIDE_FILM, CAM_INSTANT, CAM_SEVENTIES,
            CAM_DESERT, CAM_FOREST, CAM_OCEAN, CAM_TASTY, CAM_SOFT_GLOW, CAM_NIGHT_OUT, CAM_MUTED, CAM_ESPRESSO,
        )
        put(
            FxCat.RETRO,
            SCANLINES, JPEG, LED, SCREEN, DITHER, RETRO_PALETTE, LOW_RES, TERMINAL_GREEN, PIXEL_ART, SECURITY_CAM,
            POCKET_LCD, TELETEXT, E_INK, OSCILLOSCOPE, INTERLACE, DOT_MATRIX, VISION, ASCII_ART,
        )
        put(
            FxCat.STYLIZE,
            SKETCH, TOON, OIL_PAINT, CROSSHATCH, POINTILLISM, BRUSH_STROKES, COLORED_PENCIL, STIPPLE, CHALK, INK_WASH,
            CONTOUR_LINES, FLOW_LINES, BLUEPRINT, RIDGELINES,
        )
        put(
            FxCat.STYLE_PRINT,
            HALFTONE, CMYK_HALFTONE, WOODCUT, ENGRAVING, GUILLOCHE, RUBBER_STAMP, RISOGRAPH, MOIRE, PHOTOCOPY, RECEIPT_PRINT,
            ANTIQUE_PHOTO, PAPER_CUTOUT, PAPER_LAYERS, STENCIL_SPRAY,
            MIMEOGRAPH, FAX_PRINT, LETTERPRESS, COLORING_BOOK, TORN_PAPER,
        )
        put(
            FxCat.STYLE_CRAFT,
            CROSS_STITCH, KNIT, EMBROIDERY, TOY_BRICKS, FUSE_BEADS, STAINED_GLASS, LOW_POLY, HEX_PIXELATE, CIRCLE_PACK,
            JIGSAW, STRING_ART, WORD_FILL, TURING_PATTERN,
            QUILT, TILE_MOSAIC, BASKET_WEAVE, PEG_LIGHTS, BUTTON_ART, PIN_ART,
        )
        put(
            FxCat.OUTLINE,
            OUTLINE, DOUBLE_OUTLINE, OFFSET_OUTLINE, MARCHING_ANTS, PAPER_STICKER, DRAW_ON, NEON_EDGES, PRISM_EDGES, EXTRUDE,
            PEARL_OUTLINE, ZIGZAG_OUTLINE, STITCH_OUTLINE, BRUSH_OUTLINE, RAINBOW_OUTLINE, PIXEL_OUTLINE, BULB_OUTLINE, OUTLINE_RIPPLE,
        )
        put(
            FxCat.EDGE_LINES,
            EDGE_SHAPES, EDGE_TRAIL, EDGE_TEXT, EDGE_ROPE, EDGE_VINE, EDGE_ARCS, EDGE_FUR, EDGE_BURST, EDGE_COMETS, EDGE_PULSE,
            EDGE_ZIPPER, EDGE_RIBBON, EDGE_HANDLES, EDGE_NUMBERS, EDGE_TICKS, EDGE_FOAM, EDGE_GEAR, EDGE_STARS, EDGE_LACE, EDGE_WARNING,
            EDGE_ANTS, EDGE_PETALS, EDGE_HATCH, EDGE_CHAIN, EDGE_SCISSORS,
            EDGE_TRAIN, EDGE_LIGHTS, EDGE_RULER, EDGE_FILM, EDGE_THORNS, EDGE_PIANO, EDGE_GEMS, EDGE_FRINGE, EDGE_FLAMES, EDGE_DNA,
            EDGE_BUNTING, EDGE_DOMINOES, EDGE_PAPERCLIPS, EDGE_SINE_BRAID, EDGE_NOTES, EDGE_PAW_TRAIL, EDGE_ICICLES, EDGE_CANDY_CANE, EDGE_CARDS, EDGE_SNAKE,
            EDGE_CHALK_DASH, EDGE_WAVES,
        )
        put(
            FxCat.OUTLINE_GLOW,
            GLOW, RAINBOW_GLOW, INNER_GLOW, RIM_LIGHT, RISING_GLOW, LIGHT_BEAMS, AURA, SHADOW, LONG_SHADOW, HALFTONE_SHADOW,
            SWING_SHADOW, REFLECTION,
        )
        put(
            FxCat.FIRE,
            FLAME_OUTLINE, BLAZE, SPIRIT_FLAME, CARTOON_FIRE, PIXEL_FIRE, BURNING_UP, RED_HOT, FIRE_SPARKS, SMOKY_FLAME,
            SMOKE_WISPS, SPARK_SHOWER,
            SMOLDER, COMET_TAIL, SMOKE_RINGS, SPARKLER,
        )
        put(
            FxCat.ELEMENTAL,
            LIGHTNING, ELECTROCUTED, POWER_AURA, FROST, ICE_CUBE, SLIME,
            ICICLES, SNOW_PILE, CRYSTAL_SPIKES, PETRIFY, GOO_BUBBLES, PUDDLE_RIPPLES, PLASMA_SKIN, CHARGE_UP, MAGNET_FIELD, SHADOW_TENDRILS,
        )
        put(
            FxCat.LIGHT,
            SHINE, VIGNETTE, GLARE, GOD_RAYS, CAUSTICS, BLOOM, HALATION, DISCO_LIGHTS, NEON_FLICKER, CANDLELIGHT, GLINTS,
            DAPPLED_LIGHT, SUNBURST, GLOW_IN_DARK, RELIGHT, SILHOUETTE, HOLO_PROJECTOR,
        )
        put(
            FxCat.MATERIAL,
            HOLO_FOIL, GLITTER, SEQUIN_FLIP, CHROME, GOLD, BRUSHED_METAL, GLASS, CRYSTAL, PLASTIC, ENAMEL_PIN, NEON_TUBE,
            PUFFY, EMBOSS, HARD_CANDY, GUMMY, SOAP_BUBBLE, WET_GLOSS, LIQUID_FILL, SHRINK_WRAP,
        )
        put(
            FxCat.MATERIAL_NATURAL,
            CLAY, WOOD, MARBLE, FABRIC, FELT, LEATHER, CRUMPLED, PEEL_CORNER, RUST, LAVA_ROCK, CRAQUELURE,
            MOSS, TREE_BARK, GRANITE, CONCRETE, CARDBOARD, DENIM, FUR, SCALES,
        )
        put(
            FxCat.SPOTLIGHTS,
            SPOT_STAGE, SPOT_CROSS, SPOT_RGB, SPOT_CHASE, SPOT_SEARCH, SPOT_SNAP, SPOT_IRIS, SPOT_WATCHTOWER,
            SPOT_HELICOPTER, SPOT_SHADOW, SPOT_UPLIGHTS, SPOT_BACK, SPOT_COLOR_WASH, SPOT_PIN, SPOT_DUSTY,
            SPOT_BALLROOM, SPOT_CASCADE, SPOT_HEARTBEAT, SPOT_FAILING, SPOT_GELS, SPOT_RING, SPOT_SPIRAL,
            SPOT_SIDE, SPOT_MOONBEAM, SPOT_SWEEP, SPOT_STAR_ENTRANCE, SPOT_BOUNCE, SPOT_CURTAIN, SPOT_BEAM_FAN,
            SPOT_ZOOM,
        )
        put(
            FxCat.LASERS,
            LASER_FAN, LASER_TUNNEL, LASER_SHEET, LASER_CONE, LASER_WAVES, LASER_SPIRAL, LASER_STARBURST,
            LASER_CROSSFIRE, LASER_HEIST, LASER_SCISSORS, LASER_BODY_SCAN, LASER_SIGHT, LASER_SIGHTS,
            LASER_RAIN, LASER_RINGS, LASER_CAGE, LASER_PYRAMID, LASER_HARP, LASER_BOUNCE, LASER_FIGURE,
            LASER_HALO, LASER_BLAST, LASER_CUTTER, LASER_FLOOR, LASER_STARS, LASER_LIQUID_SKY, LASER_STROBE,
            LASER_WEB, LASER_CROWN, LASER_TRACER,
        )
        put(FxCat.SCENE_SIM, SIM_WAVES_BG, SIM_LENS_BG, CHANGE_GLOW_BG, SIM_BUBBLES_BG, SIM_SMOKE_BG, SIM_INK_BG)
        put(FxCat.SCENE_FALLS, SIM_FALL_BG, SIM_FALL_STEPS_BG, SIM_FALL_ROCKS_BG, SIM_FALL_THIN_BG, SIM_FALL_SPOUT_BG)
        put(FxCat.SIM_FALLS, SIM_FALL_ON, SIM_FALL_POUR, SIM_FALL_CURTAIN)
        put(FxCat.SIMULATION, SIM_WATER, SIM_LENS, SIM_WAVES, SIM_BUBBLES, SIM_SMOKE, SIM_INK, CHANGE_GLOW)
        put(
            FxCat.WARP,
            WAVE, FISHEYE, TWIRL, RIPPLE, PINCH_PULSE, VORTEX_RINGS, SHOCKWAVE, SPIRAL_WARP, BLACK_HOLE, RING_ROTATE,
            HEAT_HAZE, DISPLACE, PERSPECTIVE, MAGNIFIER, BUBBLE_LENSES, GLASS_BLOCKS, RIBBED_GLASS, CRACKED_GLASS, LINE_BOIL,
            WIGGLEGRAM, QUAKE_SPLIT,
        )
        put(
            FxCat.WARP_SQUISH,
            BEND, JELLO, SQUASH_WAVE, TAFFY, FUNHOUSE, LIQUID_WOBBLE, WIND_BLOW, WAVING_FLAG, TWIST_3D, SPHERE_SPIN,
            CYLINDER_SPIN, PAPER_FOLD, BOILING, INFLATE, GOOEY, MORPH_SHAPE, DRIP, STRETCH_SMEAR,
        )
        put(FxCat.MOVED, MOVE_BLUR, MOVE_STREAKS, MOVE_SPLIT, MOVE_GLOW, MOVE_FADE, STRAIN_COLORS, STRAIN_WRINKLES, STRAIN_TEAR)
        put(
            FxCat.REPEAT,
            MIRROR, KALEIDOSCOPE, TILE, TILE_SHUFFLE, INFINITE_ZOOM, POLAR, SELF_MOSAIC, POP_QUAD, CLONE_RING, STACK_COPIES,
            LENTICULAR, ZOETROPE,
            CARD_FAN, SPIRAL_CLONES, PARADE, MIRROR_GRID, NESTED_COPIES, MANDALA_COPIES, STICKER_BOMB,
        )
        put(
            FxCat.SMEAR,
            PIXEL_SMEAR, DRIFT_AWAY, WIND_STREAKS, MELT_SMEAR, ECHO_SMEAR, CHROMA_SMEAR, DITHER_SMEAR, SAND_BLOW,
            GLITCH_DRAG, INK_BLEED,
            SMUDGE, BURST_SMEAR, SWIRL_SMEAR, SQUEEGEE, RAIN_WASH, FRAYED_EDGES, FEATHER_EDGES,
        )
        put(
            FxCat.CROWD,
            COPY_FORMATION, DEPTH_QUEUE, PYRAMID_STACK, ARMY_RANKS, CHORUS_LINE, CROWD_SEA, ORBIT_COPIES, CAROUSEL_COPIES,
            TUNNEL_COPIES, STAIRWAY_COPIES, DOMINO_ROW, FLOCK_COPIES, GALAXY_COPIES, WAVE_GRID, STADIUM_WAVE,
            HELIX_COPIES, COPY_RAIN, FLOATING_COPIES, CONGA_LINE, TOTEM_STACK, SIZE_LINEUP, INFINITE_MIRRORS,
            CLONE_BURST, FERRIS_WHEEL, STARBURST_COPIES, HEX_COPIES, CHECKER_COPIES, DEPTH_SCATTER, HYPER_FLYBY,
            FORMATION_MORPH, ECHO_LADDER, TIME_RING, SHADOW_CLONES, RAINBOW_COPIES, SNAKE_CHAIN, COPY_FLOOR,
            COPY_WALL, BOUNCE_HOUSE, CIRCLE_DANCE, ESCALATOR, TUMBLE_COPIES,
        )
        put(
            FxCat.GLITCH,
            GLITCH, RGB_SPLIT, BLOCK_GLITCH, SLICE_SHIFT, SCREEN_TEAR, SIGNAL_LOSS, V_ROLL, DATAMOSH, PIXEL_SORT, PIXELATE,
            BIT_CRUSH, ROLLING_SHUTTER, ANAGLYPH, FUZZ,
            ZIPPER_GLITCH, SCAN_GLITCH, MIRROR_GLITCH, STUCK_BLOCKS, XOR_GLITCH, PALETTE_GLITCH,
        )
        put(
            FxCat.BLUR,
            BLUR, ZOOM_BLUR, SPIN_BLUR, MOTION_BLUR, SOFT_FOCUS, FOCUS_PULL, DOUBLE_VISION, TRAIL, AFTERIMAGE, ONION_SKIN,
            FEEDBACK, SLIT_SCAN,
            JITTER_BLUR, BOKEH_BLUR, BLUR_WAVE, FOCUS_SPOT, SCATTER_BLUR, CHROMA_BLUR,
        )
        put(
            FxCat.TRANSITION,
            WIPE, CIRCLE_WIPE, HEART_WIPE, STAR_WIPE, DIAMOND_WIPE, CHECKER_WIPE, SPIRAL_WIPE, CLOCK_WIPE, PINWHEEL_WIPE,
            BARN_DOORS, ZIGZAG_WIPE, WAVE_WIPE, BLINDS, RADAR_REVEAL, SCAN_REVEAL, INK_REVEAL, BRUSH_REVEAL, BUBBLE_REVEAL,
            TILE_POP, FLIP_TILES,
        )
        put(
            FxCat.TRANSITION_BREAK,
            DISSOLVE, SHATTER, DISINTEGRATE, CRUMBLE_PILE, MELT_AWAY, PIXEL_RESOLVE, PIXEL_SCATTER, GLITCH_IN, TV_ON_OFF,
            ZOOM_POP, SPIN_IN, UNFOLD, PORTAL, PUNCH_THROUGH, SHREDDER, FLOCK_AWAY, TORN_HALF,
        )
        put(
            FxCat.CAMERA,
            CAMERA_MOVE, SCREEN_SHAKE, KEN_BURNS, HANDHELD, WALKING_CAM, DOLLY_ZOOM, WHIP_PAN, CRASH_ZOOM, BEAT_ZOOM,
            SHAKE_PHONE_HOLD, SHAKE_SELFIE_ARM, SHAKE_HANDHELD_BREATHE, SHAKE_HANDHELD_NERVOUS, SHAKE_HANDHELD_TIRED,
            SHAKE_WALK_STROLL, SHAKE_WALK_BRISK, SHAKE_JOGGING_CAM, SHAKE_SPRINT_CAM, SHAKE_STAIRS_STEP,
            SHAKE_BODYCAM, SHAKE_DASHCAM_ROAD, SHAKE_DASHCAM_COBBLESTONE, SHAKE_TRAIN_CLACK, SHAKE_SUBWAY_RUMBLE,
            SHAKE_BUS_IDLE, SHAKE_MOTORCYCLE_REV, SHAKE_BOAT_SWELL, SHAKE_CHOPPY_SEA, SHAKE_TURBULENCE_AIR,
            SHAKE_HELI_ROTOR, SHAKE_DRONE_HOVER, SHAKE_DRONE_WIND, SHAKE_EARTHQUAKE_P, SHAKE_EARTHQUAKE_S,
            SHAKE_AFTERSHOCK, SHAKE_EXPLOSION_BLAST, SHAKE_HEAVY_FOOTSTEP, SHAKE_BASS_THUMP, SHAKE_SUBWOOFER_HUM,
            SHAKE_PUNCH_IMPACT, SHAKE_SLAP_RECOIL, SHAKE_HEADBANG, SHAKE_SHIVER_COLD, SHAKE_CAFFEINE_JITTER,
            SHAKE_TREMOR_MICRO, SHAKE_WHIP_SETTLE, SHAKE_TRIPOD_WIND, SHAKE_GIMBAL_DRIFT, SHAKE_CHAOS_PANIC,
            SPIN_ZOOM, BARREL_ROLL, DUTCH_SWING, SURVEILLANCE_PAN, STUTTER, SPEED_RAMP,
        )
        put(
            FxCat.MEME,
            DEEP_FRY, VAPORWAVE, TRIGGERED, IMPACT_FRAME, BASS_BOOST, THUMB_SHOCK, CURSED, BIG_EYES, WANTED, SAD_MODE, NUKED,
            SUBTITLES, OUT_OF_BOUNDS, SNOW_GLOBE, TRACTOR_BEAM, BODY_GAG, SPLIT_GAG, MEME_FORMAT, CRASH_SCREEN, STONKS, GAG_RAIN,
        )
        // ---- Backgrounds tab (effects that fill the frame) ------------------------------------
        put(
            FxCat.PATTERN_MAKERS,
            SHAPE_PATTERN, LINE_PATTERN,
        )
        put(FxCat.GRADIENT_BGS, WAVE_GRADIENT_BG)
        put(
            FxCat.PATTERNS,
            PATTERN, BACKGROUND, SPEED_LINES, PHOTO_FRAME,
            SILHOUETTE_WALLPAPER, WORD_WALLPAPER, SHAPE_RIPPLES, BLOB_BACKDROP, COLOR_BACKDROP, STUDIO_BACKDROP,
            BG_CYBER_GRID, BG_SUNBURST_RETRO, BG_ISOMETRIC_CUBES, BG_HEX_HONEYCOMB, BG_CHECKER_WARP,
            BG_TUNNEL_RINGS, BG_POLKA_BOUNCE, BG_DIAGONAL_BARBER, BG_ZIGZAG_CHEVRON, BG_BRICK_MASONRY,
            BG_DIAMOND_ARGYLE, BG_PLASMA_WAVES, BG_VORONOI_CELLS, BG_SPIRAL_HYPNOSIS, BG_CRT_SCAN_GRID,
            BG_MATRIX_GLYPHS, BG_CIRCUIT_TRACES, BG_MEMPHIS_POP, BG_TERRAZZO_CHIPS, BG_STAINED_SHARDS,
            BG_WAVE_RIBBONS, BG_CONCENTRIC_SQUARES, BG_KALEIDO_PETALS, BG_DOT_MATRIX_WAVE, BG_NEON_LASER_GRID,
            BG_CRUMPLED_PAPER_BG, BG_NOTEBOOK_LINES, BG_GRAPH_PAPER_BG, BG_BLUEPRINT_GRID_BG, BG_DENIM_WEAVE_BG,
            BG_KNITTED_SWEATER_BG, BG_WOOD_GRAIN_BG, BG_MARBLE_SWIRL_BG, BG_GOLD_FOIL_BG, BG_COMIC_HALFTONE_BG, BG_CHALKBOARD_BG,
            BG2_PLASMA_NEON, BG2_PLASMA_PASTEL, BG2_PLASMA_FIRE, BG2_PLASMA_OCEAN, BG2_PLASMA_TOXIC,
            BG2_VORONOI_GOLD, BG2_VORONOI_ICE, BG2_VORONOI_LAVA, BG2_VORONOI_CANDY, BG2_VORONOI_CYBER,
            BG2_GRID_SYNTH, BG2_GRID_MATRIX, BG2_GRID_BLUEPRINT, BG2_GRID_RETRO, BG2_GRID_LASER,
            BG2_STRIPE_CANDY, BG2_STRIPE_BEE, BG2_STRIPE_ZEBRA, BG2_STRIPE_SUNSET, BG2_STRIPE_NEON,
            BG2_DOTS_COMIC, BG2_DOTS_LED, BG2_DOTS_PASTEL, BG2_DOTS_DISCO, BG2_DOTS_BOBA,
            BG2_WAVE_OCEAN, BG2_WAVE_SILK, BG2_WAVE_AUDIO, BG2_WAVE_AURORA, BG2_WAVE_HEAT,
            BG2_RING_SONAR, BG2_RING_TARGET, BG2_RING_PORTAL, BG2_RING_RIPPLE, BG2_RING_ORBIT,
            BG2_SPIRAL_CANDY, BG2_SPIRAL_GALAXY, BG2_SPIRAL_VORTEX, BG2_SPIRAL_HYPNO, BG2_SPIRAL_SHELL,
            BG2_CHECKER_CHESS, BG2_CHECKER_PICNIC, BG2_CHECKER_RACING, BG2_CHECKER_VAPOR, BG2_CHECKER_PIXEL,
            BG2_STAR_NIGHT, BG2_STAR_WARP, BG2_STAR_SPARKLE, BG2_STAR_GOLD, BG2_STAR_NEBULA,
            BG2_SKY_DAWN, BG2_SKY_NOON, BG2_SKY_DUSK, BG2_SKY_MIDNIGHT, BG2_SKY_STORM,
            BG2_SKY_SAKURA, BG2_SKY_AUTUMN, BG2_SKY_WINTER, BG2_SKY_TROPICAL, BG2_SKY_MARS,
            BG2_CLOUD_FLUFFY, BG2_CLOUD_COTTON, BG2_CLOUD_THUNDER, BG2_CLOUD_SMOKE, BG2_CLOUD_MIST,
            BG2_WATER_POOL, BG2_WATER_ABYSS, BG2_WATER_LAGOON, BG2_WATER_ICE, BG2_WATER_SWAMP,
            BG2_FIRE_EMBER, BG2_FIRE_INFERNO, BG2_FIRE_BLUE, BG2_FIRE_MAGMA, BG2_FIRE_TORCH,
            BG2_FOREST_PINE, BG2_FOREST_BAMBOO, BG2_FOREST_JUNGLE, BG2_FOREST_AUTUMN, BG2_FOREST_MYSTIC,
            BG2_DESERT_SAND, BG2_DESERT_CANYON, BG2_DESERT_OASIS, BG2_DESERT_NIGHT, BG2_DESERT_RED,
            BG2_MOUNTAIN_SNOW, BG2_MOUNTAIN_DUSK, BG2_MOUNTAIN_MIST, BG2_MOUNTAIN_VOLCANO, BG2_MOUNTAIN_ALPINE,
            BG2_GARDEN_MEADOW, BG2_GARDEN_ROSE, BG2_GARDEN_LAVENDER, BG2_GARDEN_SUNFLOWER, BG2_GARDEN_MOSS,
            BG2_WEATHER_RAIN, BG2_WEATHER_SNOW, BG2_WEATHER_HAIL, BG2_WEATHER_SLEET, BG2_WEATHER_WIND,
            BG2_CITY_CYBER, BG2_CITY_NOIR, BG2_CITY_SUNSET, BG2_CITY_PIXEL, BG2_CITY_PASTEL,
            BG2_NEON_ARCADE, BG2_NEON_CLUB, BG2_NEON_SIGN, BG2_NEON_TUNNEL, BG2_NEON_RAIN,
            BG2_STAGE_VELVET, BG2_STAGE_SPOT, BG2_STAGE_DISCO, BG2_STAGE_LASER, BG2_STAGE_CONCERT,
            BG2_SPACE_VOID, BG2_SPACE_QUASAR, BG2_SPACE_PULSAR, BG2_SPACE_COMET, BG2_SPACE_ECLIPSE,
            BG2_PLANET_RING, BG2_PLANET_GAS, BG2_PLANET_MOON, BG2_PLANET_ALIEN, BG2_PLANET_SUN,
            BG2_MAGIC_RUNE, BG2_MAGIC_FAIRY, BG2_MAGIC_CRYSTAL, BG2_MAGIC_POTION, BG2_MAGIC_AURA,
            BG2_GAME_PIXEL, BG2_GAME_RPG, BG2_GAME_SCI, BG2_GAME_RETRO, BG2_GAME_HUD,
            BG2_TECH_CIRCUIT, BG2_TECH_BINARY, BG2_TECH_HOLO, BG2_TECH_SCAN, BG2_TECH_RADAR,
            LASER_LINE_1, LASER_LINE_2, LASER_LINE_3, LASER_LINE_4, LASER_LINE_5, LASER_LINE_6, LASER_LINE_7, LASER_LINE_8, LASER_LINE_9, LASER_LINE_10,
            LASER_LINE_11, LASER_LINE_12, LASER_LINE_13, LASER_LINE_14, LASER_LINE_15, LASER_LINE_16, LASER_LINE_17, LASER_LINE_18, LASER_LINE_19, LASER_LINE_20,
            LASER_LINE_21, LASER_LINE_22, LASER_LINE_23, LASER_LINE_24, LASER_LINE_25, LASER_LINE_26, LASER_LINE_27, LASER_LINE_28, LASER_LINE_29, LASER_LINE_30,
            LASER_LINE_31, LASER_LINE_32, LASER_LINE_33, LASER_LINE_34, LASER_LINE_35, LASER_LINE_36, LASER_LINE_37, LASER_LINE_38, LASER_LINE_39, LASER_LINE_40,
            LASER_LINE_41, LASER_LINE_42, LASER_LINE_43, LASER_LINE_44, LASER_LINE_45, LASER_LINE_46, LASER_LINE_47, LASER_LINE_48, LASER_LINE_49, LASER_LINE_50,
            LASER_LINE_51, LASER_LINE_52, LASER_LINE_53, LASER_LINE_54, LASER_LINE_55, LASER_LINE_56, LASER_LINE_57, LASER_LINE_58, LASER_LINE_59, LASER_LINE_60,
            LASER_LINE_61, LASER_LINE_62, LASER_LINE_63, LASER_LINE_64, LASER_LINE_65, LASER_LINE_66, LASER_LINE_67, LASER_LINE_68, LASER_LINE_69, LASER_LINE_70,
            LASER_LINE_71, LASER_LINE_72, LASER_LINE_73, LASER_LINE_74, LASER_LINE_75, LASER_LINE_76, LASER_LINE_77, LASER_LINE_78, LASER_LINE_79, LASER_LINE_80,
            LASER_LINE_81, LASER_LINE_82, LASER_LINE_83, LASER_LINE_84, LASER_LINE_85, LASER_LINE_86, LASER_LINE_87, LASER_LINE_88, LASER_LINE_89, LASER_LINE_90,
            LASER_LINE_91, LASER_LINE_92, LASER_LINE_93, LASER_LINE_94, LASER_LINE_95, LASER_LINE_96, LASER_LINE_97, LASER_LINE_98, LASER_LINE_99, LASER_LINE_100,
            LASER_LINE_101, LASER_LINE_102, LASER_LINE_103, LASER_LINE_104, LASER_LINE_105, LASER_LINE_106, LASER_LINE_107, LASER_LINE_108, LASER_LINE_109, LASER_LINE_110,
            LASER_LINE_111, LASER_LINE_112, LASER_LINE_113, LASER_LINE_114, LASER_LINE_115, LASER_LINE_116, LASER_LINE_117, LASER_LINE_118, LASER_LINE_119, LASER_LINE_120,
            LASER_LINE_121, LASER_LINE_122, LASER_LINE_123, LASER_LINE_124, LASER_LINE_125, LASER_LINE_126, LASER_LINE_127, LASER_LINE_128, LASER_LINE_129, LASER_LINE_130,
            LASER_LINE_131, LASER_LINE_132, LASER_LINE_133, LASER_LINE_134, LASER_LINE_135, LASER_LINE_136, LASER_LINE_137, LASER_LINE_138, LASER_LINE_139, LASER_LINE_140,
            LASER_LINE_141, LASER_LINE_142, LASER_LINE_143, LASER_LINE_144, LASER_LINE_145, LASER_LINE_146, LASER_LINE_147, LASER_LINE_148, LASER_LINE_149, LASER_LINE_150,
            LASER_LINE_151, LASER_LINE_152, LASER_LINE_153, LASER_LINE_154, LASER_LINE_155, LASER_LINE_156, LASER_LINE_157, LASER_LINE_158, LASER_LINE_159, LASER_LINE_160,
            LASER_LINE_161, LASER_LINE_162, LASER_LINE_163, LASER_LINE_164, LASER_LINE_165, LASER_LINE_166, LASER_LINE_167, LASER_LINE_168, LASER_LINE_169, LASER_LINE_170,
            LASER_LINE_171, LASER_LINE_172, LASER_LINE_173, LASER_LINE_174, LASER_LINE_175, LASER_LINE_176, LASER_LINE_177, LASER_LINE_178, LASER_LINE_179, LASER_LINE_180,
            LASER_LINE_181, LASER_LINE_182, LASER_LINE_183, LASER_LINE_184, LASER_LINE_185, LASER_LINE_186, LASER_LINE_187, LASER_LINE_188, LASER_LINE_189, LASER_LINE_190,
            LASER_LINE_191, LASER_LINE_192, LASER_LINE_193, LASER_LINE_194, LASER_LINE_195, LASER_LINE_196, LASER_LINE_197, LASER_LINE_198, LASER_LINE_199, LASER_LINE_200,
            LASER_LINE_201, LASER_LINE_202, LASER_LINE_203, LASER_LINE_204, LASER_LINE_205, LASER_LINE_206, LASER_LINE_207, LASER_LINE_208, LASER_LINE_209, LASER_LINE_210,
            LASER_LINE_211, LASER_LINE_212, LASER_LINE_213, LASER_LINE_214, LASER_LINE_215, LASER_LINE_216, LASER_LINE_217, LASER_LINE_218, LASER_LINE_219, LASER_LINE_220,
            LASER_LINE_221, LASER_LINE_222, LASER_LINE_223, LASER_LINE_224, LASER_LINE_225, LASER_LINE_226, LASER_LINE_227, LASER_LINE_228, LASER_LINE_229, LASER_LINE_230,
            LASER_LINE_231, LASER_LINE_232, LASER_LINE_233, LASER_LINE_234, LASER_LINE_235, LASER_LINE_236, LASER_LINE_237, LASER_LINE_238, LASER_LINE_239, LASER_LINE_240,
            LASER_LINE_241, LASER_LINE_242, LASER_LINE_243, LASER_LINE_244, LASER_LINE_245, LASER_LINE_246, LASER_LINE_247, LASER_LINE_248, LASER_LINE_249, LASER_LINE_250,
            LASER_LINE_251, LASER_LINE_252, LASER_LINE_253, LASER_LINE_254, LASER_LINE_255, LASER_LINE_256, LASER_LINE_257, LASER_LINE_258, LASER_LINE_259, LASER_LINE_260,
            LASER_LINE_261, LASER_LINE_262, LASER_LINE_263, LASER_LINE_264, LASER_LINE_265, LASER_LINE_266, LASER_LINE_267, LASER_LINE_268, LASER_LINE_269, LASER_LINE_270,
            LASER_LINE_271, LASER_LINE_272, LASER_LINE_273, LASER_LINE_274, LASER_LINE_275, LASER_LINE_276, LASER_LINE_277, LASER_LINE_278, LASER_LINE_279, LASER_LINE_280,
            LASER_LINE_281, LASER_LINE_282, LASER_LINE_283, LASER_LINE_284, LASER_LINE_285, LASER_LINE_286, LASER_LINE_287, LASER_LINE_288, LASER_LINE_289, LASER_LINE_290,
            LASER_LINE_291, LASER_LINE_292, LASER_LINE_293, LASER_LINE_294, LASER_LINE_295, LASER_LINE_296, LASER_LINE_297, LASER_LINE_298, LASER_LINE_299, LASER_LINE_300,
            BG2_TILE_SUBWAY, BG2_TILE_MOSAIC, BG2_TILE_HEX, BG2_TILE_BRICK, BG2_TILE_TERRAZZO,
            BG2_CARPET_90S, BG2_CARPET_HOTEL, BG2_CARPET_BOWLING, BG2_CARPET_CASINO, BG2_CARPET_CINEMA,
            BG2_HEART_PINK, BG2_HEART_RED, BG2_HEART_NEON, BG2_HEART_GOLD, BG2_HEART_PIXEL,
            BG2_PARTY_CONFETTI, BG2_PARTY_STREAMER, BG2_PARTY_BALLOON, BG2_PARTY_FIREWORK, BG2_PARTY_GLITTER,
            BG2_FOOD_DONUT, BG2_FOOD_PIZZA, BG2_FOOD_BOBA, BG2_FOOD_CANDY, BG2_FOOD_CREAM,
            BG2_FOOD_MELON, BG2_FOOD_CHOCO, BG2_FOOD_MINT, BG2_FOOD_BERRY, BG2_FOOD_LEMON,
            BG2_PAPER_CRUMPLE, BG2_PAPER_NOTE, BG2_PAPER_GRAPH, BG2_PAPER_KRAFT, BG2_PAPER_ORIGAMI,
            BG2_FABRIC_DENIM, BG2_FABRIC_KNIT, BG2_FABRIC_PLAID, BG2_FABRIC_VELVET, BG2_FABRIC_SILK,
            BG2_STONE_MARBLE, BG2_STONE_GRANITE, BG2_STONE_SLATE, BG2_STONE_GOLD, BG2_STONE_SILVER,
            BG2_WOOD_OAK, BG2_WOOD_WALNUT, BG2_WOOD_BAMBOO, BG2_WOOD_PINE, BG2_WOOD_CHARRED,
            BG2_ART_COMIC, BG2_ART_POP, BG2_ART_CHALK, BG2_ART_INK, BG2_ART_OIL,
            BG2_ART_WATERCOLOR, BG2_ART_SKETCH, BG2_ART_STAINED, BG2_ART_GRAFFITI, BG2_ART_MEMPHIS,
        )
        put(
            FxCat.WEATHER,
            RAIN, FOG, WEATHER, STARFIELD, DRIFTING_CLOUDS, SHOOTING_STARS, AURORA_SKY,
            SANDSTORM, DOWNPOUR, RAIN_SOAKED, SUN_SHOWER, ASH_FALL, WINDY_DAY, TUMBLEWEED, METEOR_STRIKE,
            BG_TWILIGHT_GRADIENT, BG_SUNSET_HORIZON, BG_NORTHERN_LIGHTS, BG_STORM_CLOUDS, BG_RAINBOW_MIST,
            BG_SNOWY_TWILIGHT, BG_UNDERWATER_RAYS,
        )
        put(
            FxCat.PARTICLES,
            CONFETTI, BUBBLES, FIREFLIES, EMBERS, DUST_MOTES, BOKEH_LIGHTS, GLITTER_RAIN, BALLOONS, FIREWORKS, PAPER_PLANES,
            CODE_RAIN, MONEY_RAIN, STREAMERS,
            DANDELION_SEEDS, PARTY_POPPERS, CANDY_RAIN, POPCORN, JELLYFISH, BIRDS_FLYING, FISH_SCHOOL,
            BG_PASTEL_HEARTS, BG_FLOATING_STARS, BG_CONFETTI_PARTY_BG, BG_BUBBLE_POP_BG, BG_SPARKLE_DREAM,
            BG_MUSIC_NOTES_BG, BG_PAW_PRINTS_BG, BG_EMOJI_PATTERN_BG, BG_DONUT_SPRINKLES, BG_PIZZA_PARTY_BG,
            BG_BOBA_PEARLS_BG, BG_ICE_CREAM_SWIRL, BG_WATERMELON_SLICE, BG_FAIRY_DUST_BG, BG_CANDY_CLOUDS,
            BG_FIREWORK_NIGHT_BG,
        )
        put(
            FxCat.SCENE_CITY,
            CITY_SKYLINE, CITY_NIGHTS, NEON_STREET, HIGHWAY, STREET_CROSSING, ELEVATED_TRAIN, ROOFTOPS,
            RAINY_DOWNTOWN, SUBWAY_RIDE, CITY_FLYOVER, SKYSCRAPER_CLIMB, CYBER_CITY, SUBURB, HARBOR,
            CONSTRUCTION_SITE, SUNSET_CITY, BILLBOARDS, BRIDGE_CROSSING, OLD_TOWN, OFFICE_WINDOWS, TAXI_RIDE,
            FLYING_CARS,
            BG_NEON_METROPOLIS, BG_RAINY_ALLEY, BG_ROOFTOP_TWILIGHT, BG_PIXEL_CITY_NIGHT, BG_SUBWAY_TILES,
            BG_ARCADE_CARPET, BG_DISCO_FLOOR_BG, BG_STAGE_CURTAINS_BG, BG_SPOTLIGHT_STAGE_BG,
        )
        put(
            FxCat.SCENE_LAND,
            ROLLING_HILLS, MOUNTAIN_RANGE, PINE_FOREST, DESERT_DUNES, OCEAN_WAVES, BEACH_SHORE, MEADOW, SNOWY_PEAKS,
            VOLCANO, WATERFALL, RIVER_FLOW, FARM_FIELDS, ISLAND, CANYON, JUNGLE, AUTUMN_PARK, NIGHT_LAKE, ICEBERGS,
            SAVANNA, WIND_FARM, TRAIN_WINDOW, CLOUD_SEA,
            BG_CHERRY_BLOSSOM_SKY, BG_AUTUMN_FOREST_BG, BG_CORAL_REEF_SEA, BG_DEEP_ABYSS, BG_SUNLIT_MEADOW,
            BG_DESERT_MIRAGE, BG_BAMBOO_GROVE, BG_VOLCANO_GLOW, BG_CRYSTAL_CAVERN, BG_FOGGY_PINE_VALLEY,
            BG_MOONLIT_RIPPLES, BG_GOLDEN_WHEAT, BG_MUSHROOM_GLADE, BG_ICE_GLACIER, BG_LAVA_FLOW_BG,
            BG_TROPICAL_PALMS, BG_STARRY_CAMP, BG_CANYON_DUSK,
        )
        put(
            FxCat.SCENE_SPACE,
            RINGED_PLANET, SOLAR_SYSTEM, MOON_SURFACE, ASTEROID_BELT, SPACE_DEBRIS, GAS_GIANT, PLANET_RISE, NEBULA,
            SPACE_STATION, WARP_SPEED, COMET_FLYBY, ACCRETION_DISK, BINARY_STARS, MOON_ORBITS, SATELLITES,
            ROCKET_FLYBY, UFO_FLYBY, ALIEN_PLANET, PULSAR, SPIRAL_GALAXY,
            BG_DEEP_NEBULA, BG_CYBER_TUNNEL, BG_HYPERDRIVE_STARS, BG_SYNTHWAVE_HORIZON, BG_BLACK_HOLE_BG,
            BG_GALAXY_SWIRL, BG_CONSTELLATION_MAP, BG_ORBITAL_RINGS, BG_ALIEN_MOONS, BG_SOLAR_FLARES,
            BG_HOLOGRAM_GRID, BG_QUANTUM_PARTICLES, BG_PORTAL_VORTEX, BG_MAGIC_RUNES_BG,
        )
        put(
            FxCat.SCENE_SMOKE,
            SMOKE_PLUME, CAMPFIRE, CHIMNEY_SMOKE, SMOKE_SCREEN, EXHAUST_PUFFS, FIRE_WALL, FIREBALL_ORBIT,
            GROUND_FIRES, WELD_SPARKS, EMBER_STORM, STEAM_VENTS, TORCHES, INFERNO, FIRE_TORNADO, SMOKE_WAKE,
            FOG_BANK, FLAME_CIRCLE, CANDLES, EXPLOSION, COLOR_SMOKE,
        )
        put(
            FxCat.SCENE_DEBRIS,
            FLYING_DEBRIS, RUBBLE_FALL, GLASS_BURST, PAPER_STORM, LEAF_STORM, FLOATING_CRATES, FLYING_BOOKS,
            TORNADO, CARS_PASSING, PLANES_FLYBY, HOT_AIR_BALLOONS, SHIPS_SAILING, FREIGHT_TRAIN, HELICOPTERS, KITES,
            FLOATING_ISLANDS, GEARS, SKY_LANTERNS, FLOATING_SHAPES, LOWPOLY_ROCKS, TOY_BLOCKS, SPINNING_COINS,
            BOUNCING_BALLS, FALLING_FEATHERS, METEOR_SHOWER, SCRAP_WHIRL,
        )
        // ---- Screen space tab ([ScreenSpace]) ----------------------------------------------------
        put(
            FxCat.SCREEN_LENS,
            LENS_FLARE, ANAMORPHIC, SHAPED_BOKEH, LENS_FRINGE, LENS_DIRT, LENS_DROPS, SNOW_ON_LENS, STEAMY_GLASS,
            FROSTY_LENS, WINDSHIELD_WIPER, FINGER_ON_LENS, LENS_BUG, LENS_SPLAT, UNDERWATER_VIEW, WATERLINE, SPLIT_DIOPTER,
            SPLIT_PRISM, POLARIZER, SC_RAINBOW_PRISM, SC_HEART_VIGNETTE, SC_UNDERWATER_BUBBLES, SC_FROST_CORNERS,
        )
        put(
            FxCat.SCREEN_BEND,
            LENS_WIDE, LENS_FRESNEL, LENS_ROD, LENS_PANO, LENS_BIFOCAL, LENS_LIQUID, LENS_CONE, LENS_RING, LENS_CALCITE, LENS_PRISM,
            LENS2_FISHEYE_ULTRA, LENS2_FISHEYE_SOFT, LENS2_FISHEYE_PULSE, LENS2_BARREL_WIDE, LENS2_PINCUSHION_TIGHT,
            LENS2_MUSTACHE_WARP, LENS2_ANAMORPHIC_H, LENS2_ANAMORPHIC_V, LENS2_PANINI_PROJ, LENS2_MERCATOR_CURVE,
            LENS2_SPHERE_BUBBLE, LENS2_DOME_GLASS, LENS2_CONCAVE_MIRROR, LENS2_CONVEX_MIRROR, LENS2_HYPERBOLIC,
            LENS2_LOG_POLAR, LENS2_TINY_PLANET_LENS, LENS2_WORMHOLE_LENS, LENS2_BLACK_HOLE_LENS, LENS2_GRAVITY_LENS,
            LENS2_FRESNEL_RINGS, LENS2_FRESNEL_SQUARE, LENS2_FRESNEL_HEX, LENS2_BULLSEYE_GLASS, LENS2_RIPPLE_LENS,
            LENS2_DROPLET_CENTER, LENS2_DROPLET_GRID, LENS2_RAIN_DROP_LENS, LENS2_DEW_BEADS, LENS2_OIL_DROP_LENS,
            LENS2_CYLINDER_H, LENS2_CYLINDER_V, LENS2_CYLINDER_DIAG, LENS2_FLUTED_GLASS, LENS2_REEDED_GLASS,
            LENS2_RIBBED_VERTICAL, LENS2_RIBBED_HORIZ, LENS2_CORRUGATED_LENS, LENS2_LOUVER_GLASS, LENS2_VENETIAN_LENS,
            LENS2_PRISM_TRI, LENS2_PRISM_HEX, LENS2_PRISM_SPLIT, LENS2_PRISM_KALEIDO, LENS2_PRISM_MIRROR,
            LENS2_BIFOCAL_TOP, LENS2_BIFOCAL_BOT, LENS2_BIFOCAL_SPLIT, LENS2_MAGNIFIER_ROUND, LENS2_MAGNIFIER_SQ,
            LENS2_JEWEL_FACETS, LENS2_DIAMOND_CUT_LENS, LENS2_CRYSTAL_BALL_LENS, LENS2_ICE_BLOCK_LENS, LENS2_QUARTZ_LENS,
            LENS2_TWIRL_CENTER, LENS2_TWIRL_PULSE, LENS2_SWIRL_VORTEX, LENS2_WHIRLPOOL_LENS, LENS2_SPIRAL_GLASS,
            LENS2_WAVE_SIN_H, LENS2_WAVE_SIN_V, LENS2_WAVE_CROSS, LENS2_HEAT_SHIMMER_LENS, LENS2_MIRAGE_LENS,
            LENS2_WATER_SURFACE_LENS, LENS2_POOL_CAUSTIC_LENS, LENS2_UNDERWATER_BEND, LENS2_JELLY_LENS, LENS2_WOBBLE_GLASS,
            LENS2_FUNHOUSE_TALL, LENS2_FUNHOUSE_WIDE, LENS2_FUNHOUSE_WAVE, LENS2_FUNHOUSE_PINCH, LENS2_FUNHOUSE_BULGE,
            LENS2_TILT_TOP, LENS2_TILT_BOT, LENS2_TILT_LEFT, LENS2_TILT_RIGHT, LENS2_DUTCH_LENS,
            LENS2_KEYSTONE_H, LENS2_KEYSTONE_V, LENS2_TRAPEZOID_LENS, LENS2_PERSPECTIVE_FLOOR, LENS2_PERSPECTIVE_CEIL,
            LENS2_FLY_EYE_HEX, LENS2_FLY_EYE_GRID, LENS2_COMPOUND_LENS, LENS2_MOSAIC_LENS, LENS2_GLASS_BLOCKS_LENS,
            LENS2_PEBBLE_GLASS, LENS2_HAMMERED_GLASS, LENS2_FROSTED_REFRACT, LENS2_CRACKED_LENS, LENS2_SHATTER_GLASS,
            LENS2_DOUBLE_VISION_LENS, LENS2_GHOST_GLASS, LENS2_ECHO_LENS, LENS2_ZOETROPE_LENS, LENS2_CRT_BULGE_LENS,
        )
        put(
            FxCat.SCREEN_FILM,
            FILM_DAMAGE, VHS, LIGHT_LEAK, FILM_BURN, CUE_MARKS, GATE_HAIR, FILM_SPLICE, CRT_CURVE, AUTO_EXPOSURE, HIGH_ISO,
            ZEBRA_STRIPES, DIGITAL_ZOOM, FILMED_SCREEN, DEAD_PIXELS, LCD_PRESS, SCREEN_GLARE, SMUDGED_SCREEN, BURN_IN,
            SC_COMIC_HALFTONE, SC_VHS_TRACKING,
        )
        put(
            FxCat.SCREEN_EYES,
            NEARSIGHTED, TEARY_EYES, COLOR_BLIND, MIGRAINE_AURA, EYE_FLOATERS, SUN_SPOT,
            TIPSY, HYPNOTIZED, FAINTING, SEEING_STARS, ROSE_GLASSES, ASTIGMATISM,
        )
        put(
            FxCat.SCREEN_LIGHT,
            PARTY_MODE, SEARCHLIGHTS, LASER_SHOW, STAGE_WASH, MIRROR_BALL, GOBO_LIGHT, DANCE_FLOOR, CROWD_LIGHTS, LASER_GRID,
            RGB_GLOW, STADIUM_LIGHTS, FIREWORK_GLOW, LIGHT_PAINTING, LAVA_LAMP, PROJECTOR_BEAM,
            FOLLOW_SPOTS, CONCERT_HAZE, COLOR_CHASE, MOVING_HEADS, LED_CURTAIN, FOOTLIGHTS, BLINDERS, PYRO_FLAMES,
            SC_STAGE_TRUSS, SC_SPOTLIGHT_SWEEP,
        )
        put(
            FxCat.SCREEN_LAMP,
            FIRELIGHT, UNDERLIGHT, TV_GLOW, SWINGING_LAMP, FLASHLIGHT, MATCH_LIGHT, STREETLAMP, WELDING, AMBIENT_GLOW,
            DARKROOM, SONAR_PING, COPIER_SCAN, TRAFFIC_LIGHT, PRISM_LIGHT, CHURCH_WINDOW, POWER_CUT,
            DESK_LAMP, FRIDGE_LIGHT, RING_LIGHT, BUG_ZAPPER, HEAT_LAMP, STUDIO_LIGHTS, FLUORESCENT, AQUARIUM_GLOW,
            SC_NEON_SIGN_GLOW,
        )
        put(
            FxCat.SCREEN_OUTSIDE,
            WINDOW_LIGHT, SUNRISE, ECLIPSE, STAR_TRAILS, CLOUD_SHADOWS, RAINY_WINDOW, CAR_HEADLIGHTS, NIGHT_DRIVE,
            TUNNEL_LIGHTS, TRAIN_SHADOWS, LIGHTHOUSE, SHADOW_PUPPET, PASSING_SHADOW,
            LEAF_SHADOWS, TREE_FLICKER, SUN_ON_WATER, CURTAIN_GLOW, NEON_WINDOW, MORNING_MIST, STORM_LIGHT,
            SC_SUBWAY_WINDOW, SC_FIREFLY_NIGHT,
        )
        put(
            FxCat.SCREEN_FLASH,
            CAMERA_FLASH, INVERT_FLASH, THUNDER_FLASH, WHITEOUT, POLICE_LIGHTS, RED_ALERT, LOW_HEALTH,
            DAMAGE_FLASH, DIP_TO_BLACK, PAPARAZZI, MAGIC_BURST, HAZARD_ALERT, SPOTTED,
            FLASHBANG, ELECTRIC_SHOCK, POISONED, FREEZING, HEALING, WARNING_BEACON, OVERHEAT,
            SC_LIGHTNING_STORM, SC_GLITCH_BARS,
        )
        put(
            FxCat.SCREEN_FRAME,
            REC_FRAME, VIEWFINDER, CAMERA_SHUTTER, LETTERBOX, FILM_STRIP, FILM_LEADER, END_CREDITS, SILENT_CARD, STORYBOARD,
            DASHCAM, DRONE_HUD, HISTOGRAM, GROUND_GLASS, TRAIL_CAMERA, DOORBELL_CAM, BABY_MONITOR, EDIT_TIMELINE, MULTICAM,
            SC_POLAROID_SNAP,
        )
        put(
            FxCat.SCREEN_LOOK,
            BINOCULARS, TELESCOPE, PEEPHOLE, CRYSTAL_BALL, FLY_EYE, VR_VIEW, THROUGH_GLASS, FLY_SCREEN, CHAIN_FENCE,
            PLANE_WINDOW, REARVIEW_MIRROR, CAR_DASHBOARD, COCKPIT, HELMET_HUD, CURTAINS, EYE_BLINK, PEEK_FINGERS, AUDIENCE,
            SC_NIGHT_GOGGLES, SC_SNIPER_SCOPE,
        )
        put(
            FxCat.SCREEN_DEVICE,
            PHONE_FRAME, LOCK_SCREEN, NOTIFICATION, INCOMING_CALL, NAVIGATION, SELFIE_CAMERA, CODE_SCANNER, CROP_TOOL,
            SCREENSHOT, PHOTO_CAROUSEL, FEED_POST, SHORT_VIDEO, SWIPE_CARD, STORY_BARS, LIVE_STREAM, STREAM_ALERT,
            VIDEO_CALL, NOW_PLAYING, VIDEO_PLAYER, PICTURE_IN_PICTURE, PILLARBOX_BLUR, APP_WINDOW, LAPTOP,
            SC_BUBBLE_TEA_HUD,
        )
        put(
            FxCat.SCREEN_TV,
            OLD_TV, SLIDE_PROJECTOR, VCR_OSD, TEST_CARD, CHANNEL_SURF, INSTANT_REPLAY, SCORE_BUG, KISS_CAM, SPLIT_SCREEN,
            ARCADE_SCREEN, GAME_HUD, PAUSE_MENU, VERSUS_HUD, RACING_HUD, BATTLE_MENU, HANDHELD_CONSOLE, RETRO_COMPUTER,
            TAPE_LOADING, HEART_MONITOR, TRADING_CARD, MAGAZINE_COVER, MOVIE_POSTER,
            SC_THERMAL_HUD, SC_CAMCORDER_90S, SC_ARCADE_BEZEL,
        )
        // ---- Decals tab ---------------------------------------------------------------------------
        put(
            FxCat.DECAL_FACE,
            EMOTION_MARK, DIZZY, STEAM, TEAR_STREAMS, HYPNO_EYES, HEART_EYES, LASER_EYES, SLEEPY_ZZZ,
        )
        put(
            FxCat.DECAL_HEAD,
            ANGEL_HALO, DEVIL_HORNS, CROWN, PARTY_HAT, CAT_EARS, HEAD_FIRE, MIND_BLOWN, IDEA_BULB, RAIN_CLOUD,
        )
        put(
            FxCat.DECAL_WEAR,
            SUNGLASSES,
        )
        put(
            FxCat.DECAL_AROUND,
            SPARKLES, HEARTS, BUTTERFLIES, RAINBOW_ARC, PULSE_RINGS, ATOM_ORBITS, STINK_LINES, BUZZING_FLIES, DUST_PUFFS,
            MUSIC_NOTES, LIKE_POPS, SYMBOL_POP, ACTION_BURST,
            SHAPE_OV_CONTOUR_GRID, SHAPE_OV_CONTOUR_STRIPES, SHAPE_OV_CONTOUR_DOTS, SHAPE_OV_CONTOUR_ZEBRA, SHAPE_OV_CONTOUR_CHEVRON,
            SHAPE_OV_CONTOUR_WAVES, SHAPE_OV_CONTOUR_CELLS, SHAPE_OV_CONTOUR_HEX, SHAPE_OV_CONTOUR_BRICKS, SHAPE_OV_CONTOUR_CROSSHATCH,
            SHAPE_OV_BEVEL_GLOSS, SHAPE_OV_BEVEL_SATIN, SHAPE_OV_BEVEL_CANDY, SHAPE_OV_BEVEL_CHROME, SHAPE_OV_BEVEL_NEON,
            SHAPE_OV_CORE_GLOW, SHAPE_OV_CORE_PULSE, SHAPE_OV_CORE_HEARTBEAT, SHAPE_OV_CORE_HEATMAP, SHAPE_OV_CORE_XRAY,
            SHAPE_OV_RIM_FROST, SHAPE_OV_RIM_MOSS, SHAPE_OV_RIM_RUST, SHAPE_OV_RIM_GOLD_LEAF, SHAPE_OV_RIM_CHARRED,
            SHAPE_OV_RIM_SLIME, SHAPE_OV_RIM_LAVA, SHAPE_OV_RIM_ELECTRIC, SHAPE_OV_RIM_GLITTER, SHAPE_OV_RIM_VELVET,
            SHAPE_OV_NORMAL_TOON, SHAPE_OV_NORMAL_IRIDESCENT, SHAPE_OV_NORMAL_PEARL, SHAPE_OV_NORMAL_HOLO, SHAPE_OV_NORMAL_OIL,
            SHAPE_OV_NORMAL_VELVET, SHAPE_OV_NORMAL_METAL, SHAPE_OV_NORMAL_CLAY, SHAPE_OV_NORMAL_WAX, SHAPE_OV_NORMAL_GLASS,
            SHAPE_OV_SCAN_CONTOUR, SHAPE_OV_SCAN_RADIAL, SHAPE_OV_FLOW_CONTOUR, SHAPE_OV_FLOW_SPIRAL, SHAPE_OV_FLOW_DRIP,
            SHAPE_OV_HALFTONE_SHAPE, SHAPE_OV_STIPPLE_SHAPE, SHAPE_OV_TOPO_MAP, SHAPE_OV_SONAR_SHAPE, SHAPE_OV_CIRCUIT_SHAPE,
        )
        put(
            FxCat.DECAL_BUBBLE,
            CAPTION, SPEECH_BUBBLE, THOUGHT_BUBBLE, TYPING_DOTS,
        )
        put(
            FxCat.DECAL_BADGE,
            STARBURST_BADGE,
        )
        put(
            FxCat.DECAL_GAME,
            UI_POPUP, ERROR_POPUP, ACHIEVEMENT, CHART_UP, LOADING_SPINNER, HEALTH_BAR,
        )
        put(
            FxCat.DECAL_FACE,
            BLUSH, SWEAT_DROP, GOOGLY_EYES, STAR_EYES, DOLLAR_EYES, X_EYES, SINGLE_TEAR, DROOL, SNOT_BUBBLE, GLOOM_LINES,
            TONGUE_OUT, VAMPIRE_FANGS, FRECKLES,
        )
        put(
            FxCat.DECAL_HEAD,
            TOP_HAT, COWBOY_HAT, WIZARD_HAT, SANTA_HAT, BASEBALL_CAP, BEANIE, CHEF_HAT, PROPELLER_CAP, BUNNY_EARS, BEAR_EARS,
            FLOWER_CROWN, HEADPHONES, UNICORN_HORN, ANTENNAE, GRAD_CAP,
        )
        put(
            FxCat.DECAL_WEAR,
            MUSTACHE, MONOCLE, NERD_GLASSES, HEART_GLASSES, GLASSES_3D, BOW_TIE, CLOWN_NOSE, BUBBLE_PIPE, GOLD_CHAIN,
            EYE_PATCH, FACE_MASK, PACIFIER,
        )
        put(
            FxCat.DECAL_AROUND,
            ORBIT_PLANETS, FAIRY_DUST, FLOWER_POPS, MOTION_LINES, IMPACT_STARS, SWEAT_SPLASH, QUESTION_MARKS, LOVE_LETTERS,
            LEAF_SWIRL, SNOWFLAKE_RING, LIGHT_ORBS, LUCKY_CLOVERS, SPOOKY_BATS, MINI_GHOSTS,
        )
        put(
            FxCat.DECAL_BUBBLE,
            SHOUT_BUBBLE, WHISPER_BUBBLE, HEART_BUBBLE, NAME_TAG, PRICE_TAG, NEON_SIGN, RIBBON_BANNER, PLACARD,
            CALLOUT_ARROW, BOUNCING_ARROW, STICKY_NOTE, BREAKING_NEWS,
        )
        put(
            FxCat.DECAL_BADGE,
            STAMP_SLAM, VERIFIED_CHECK, WAX_SEAL, ROSETTE, STAR_RATING, GOLD_STAR, CORNER_RIBBON, HEART_STICKER,
            SMILEY_STICKER, PIN_BUTTON, HUNDRED_POINTS, CENSOR_BAR, PIXEL_CENSOR,
        )
        put(
            FxCat.DECAL_GAME,
            XP_POPUP, LEVEL_UP, COMBO_COUNTER, MANA_BAR, TARGET_LOCK, COIN_POP, MOUSE_CLICK, NOTIF_BADGE, LOW_BATTERY,
            QUEST_MARKER, DAMAGE_NUMBERS,
        )
        put(
            FxCat.DECAL_DOODLE,
            SCRIBBLE_CIRCLE, DOODLE_ARROW, UNDERLINE_SWOOSH, CHALK_STARS, DOODLE_CROWN, EMPHASIS_LINES, KISS_MARK,
        )
        put(
            FxCat.DECAL_FACE,
            ANGRY_BROWS, WORRIED_BROWS, WHISKERS, ANIMAL_NOSE, SWIRL_CHEEKS, ANIME_SHINE, SHIFTY_EYES, SLEEPY_LIDS,
            EYELASHES, FACE_GEMS, NOSEBLEED, BEARD, BUCK_TEETH, SHOCK_MOUTH, CAT_MOUTH,
        )
        put(
            FxCat.DECAL_HEAD,
            PIRATE_HAT, VIKING_HELMET, TIARA, HAIR_BOW, JESTER_HAT, BERET, FEZ, STRAW_HAT, HARD_HAT, NINJA_HEADBAND,
            SPACE_HELMET, FOX_EARS, DINO_SPIKES, HEAD_SPROUT, ELF_EARS,
        )
        put(
            FxCat.DECAL_WEAR,
            ROUND_GLASSES, STAR_GLASSES, SKI_GOGGLES, HERO_MASK, VR_HEADSET, PEARL_NECKLACE, SCARF, NECKTIE, NECK_BANDANA,
            HOOP_EARRINGS, LOLLIPOP, SNORKEL, MEDAL, CHOKER, EAR_FLOWER,
        )
        put(
            FxCat.DECAL_AROUND,
            HEART_ORBIT, STAR_ORBIT, FIRE_RING, ELECTRIC_RING, RAINBOW_RING, COMET_ORBIT, SAKURA_PETALS, FEATHERS,
            RISING_BUBBLES, CONFETTI_BURST, GEM_ORBIT, MAGIC_CIRCLE, GROUND_SHADOW, CUPID_ARROW, STAR_SHOWER, ZAP_SPARKS,
            FLOWER_RING, WIND_SWIRLS, SOUND_WAVES, SPOTLIGHT_BEAM,
        )
        put(
            FxCat.DECAL_BUBBLE,
            CHAT_MESSAGE, SCROLL_BANNER, WOODEN_SIGN, ROAD_SIGN, STOP_SIGN, DIRECTION_SIGN, CHALKBOARD, LOWER_THIRD,
            RPG_DIALOG, THOUGHT_DOTS, MARQUEE_TICKER, POP_BUBBLE, TAPE_LABEL, LETTER_TILES,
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
            SUBSCRIBE_BUTTON, FORCE_FIELD, KEY_PICKUP, STAR_COLLECT, REACTION_PILL,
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
            BALLOON_STRING, COFFEE_CUP, ICE_CREAM, PIZZA_SLICE, DONUT, MICROPHONE, PHOTO_CAMERA, BOOK_STACK, MAGIC_WAND,
            GIFT_BOX, UMBRELLA, BOBA_TEA, CARTOON_BOMB, DUMBBELL, MAGNIFIER_GLASS, BOUQUET, GLOW_STICKS, ALARM_CLOCK,
            BANDAID, WASHI_TAPE, PAPER_CLIP, PUSH_PIN, TROPHY,
        )
        put(
            FxCat.DECAL_SYMBOL,
            PEACE_SIGN, YIN_YANG, INFINITY_SIGN, MAP_PIN, HASHTAG, BIG_NOTE, BOLT_ICON, SKULL_ICON, DIAMOND_ICON, MOON_ICON,
            FLAME_ICON, ANCHOR_ICON, LOCK_ICON, BROKEN_HEART, WARNING_SIGN, HAZARD_SIGN, EYE_ICON, BULLSEYE,
        )
        put(
            FxCat.DECAL_SEASON,
            JACK_O_LANTERN, WITCH_HAT, SPIDER_WEB, REINDEER_ANTLERS, XMAS_LIGHTS, HOLLY, ORNAMENT, EASTER_EGG, HEART_GARLAND,
            BIRTHDAY_CAKE, PARTY_BLOWER, FLAG_BUNTING, FIREWORK_POP, LEPRECHAUN_HAT, NEW_YEAR_GLASSES, SNOW_CAP,
            PAPER_LANTERN,
        )
        // ---- Text tab -----------------------------------------------------------------------------
        put(
            FxCat.TEXT_IN_OUT,
            TEXT_TYPE, TEXT_FADE, TEXT_SCATTER, TEXT_DROP, TEXT_SCRAMBLE, TEXT_WORDS, TEXT_FLY_IN, TEXT_SLIDE_IN,
            TEXT_BLUR_IN, TEXT_WRITE, TEXT_FLAP, TEXT_RAIN, TEXT_MATRIX, TEXT_SLOT, TEXT_SPIRAL_IN, TEXT_SWING_IN,
            TEXT_GROW_IN, TEXT_FLIP_IN, TEXT_ROLL_IN, TEXT_BOUNCE_IN, TEXT_ELASTIC_IN, TEXT_STOMP_IN, TEXT_ORBIT,
            TEXT_FALL_APART, TEXT_FLOAT_AWAY, TEXT_EXPLODE, TEXT_TV_OFF, TEXT_POPCORN, TEXT_KARAOKE,
            TEXT_HIGHLIGHT, TEXT_ENTER, TEXT_REVEAL,
        )
        put(
            FxCat.TEXT_LOOK,
            TEXT_RAINBOW, TEXT_FLICKER, TEXT_GRADIENT, TEXT_GLITCH, TEXT_NEON, TEXT_EXTRUDE, TEXT_CHASE, TEXT_RANSOM,
            TEXT_SPARKLE, TEXT_SPOTLIGHT, TEXT_SCANLINE, TEXT_TILES, TEXT_BLOCKS, TEXT_DISCO, TEXT_FIRE, TEXT_ICE, TEXT_GOLD,
            TEXT_GLOW_PULSE, TEXT_NEON_RAINBOW, TEXT_RAINBOW_WAVE, TEXT_COUNTER, TEXT_FILL, TEXT_EXTRAS,
        )
        put(
            FxCat.TEXT_MOOD,
            TEXT_MOCKING, TEXT_LEET, TEXT_ANGRY, TEXT_LOVE, TEXT_SPOOKY, TEXT_SLEEPY,
        )
        // ---- ext batch 200: Stylize and Light ----
        put(
            FxCat.STYLE_PRINT,
            DUOTONE_OFFSET, MESH_POSTER, SWISS_GRID, BAUHAUS_SHAPES, MEMPHIS_CONFETTI, VAPOR_GRID_SKIN, BRUTALIST_BLOCK,
            RISO_MISPRINT, POSTER_BLEED, ISO_CUBES, PIXEL_ISO, VOXEL_TOWERS, BARCODE_ART, QR_MOSAIC,
            CIRCUIT_SKIN, BLUEPRINT_NOTES, TOPO_MAP, SHEET_MUSIC, SEISMOGRAPH, THERMAL_CAMERA_PAL, COMIC_PANEL_SPLIT,
            MANGA_TONE, PULP_COVER, NEWSPAPER_DOTS, RETRO_AD, WANTED_PRINT, PASSPORT_PHOTO, MUGSHOT_LINES,
            SUN_PRINT, XRAY_FILM,
        )
        put(
            FxCat.STYLIZE,
            VORONOI_STAINED, DELAUNAY_SHARDS, HEX_TILE_SHIFT, SPIROGRAPH_LINES, WIRE_SPHERE, LISSAJOUS_SCRIBBLE, PERLIN_CONTOURS,
            REACTION_DIFFUSION_SKIN, CELLULAR_AUTOMATA, LSYSTEM_BRANCHES, TRUCHET_TILES, MAZE_RENDER, DOT_GRID_WAVES, LINE_SCAN_PORTRAIT,
            CONCENTRIC_PORTRAIT, SPIRAL_PORTRAIT, HALFTONE_TRIANGLES, TYPO_PORTRAIT, EMOJI_MOSAIC, COLOR_CHIPS, SCRATCHBOARD,
            BATIK_CRACKLE, MARBLED_PAPER, DOT_TRAILS, BYZANTINE_ICON, ROSEMALING, STENCIL_LAYERS_POP, WAX_RELIEF,
            ZENTANGLE_FILL, FLIPBOOK_PENCIL, LENTICULAR_CARD, WIREFRAME_MESH, CONTOUR_CARDS, STAMP_COLLAGE, RECORD_GROOVES,
        )
        put(
            FxCat.STYLE_CRAFT,
            KANTHA_QUILT, IKAT_WEAVE, LATCH_HOOK_RUG, MACRAME_KNOTS, SASHIKO_PANEL, SAND_MANDALA, PAPER_QUILLING,
            AZULEJO_TILES, LASER_CUT_LAYERS, STICKY_NOTE_WALL, DOMINO_PORTRAIT, DICE_MOSAIC, ORIGAMI_FACETS, RIBBON_WEAVE,
            FRIDGE_MAGNETS,
        )
        put(
            FxCat.RETRO,
            BAYER_DITHER_WAVE, BLUE_NOISE_STIPPLE, ONE_BIT_SHADED, TWO_BIT_GRAY, ATARI_RASTER_BARS, SPRITE_FLICKER, TILE_MAP_STYLE,
            MODE7_FLOOR, ASCII_COLOR_MATRIX, BRAILLE_DOTS, HEX_DUMP, BINARY_SKIN, PUNCH_CARD, STITCH_CHART,
            LEGO_PLATE, PERLER_MELT, PEGBOARD, LED_CUBE, FLIP_DISC_BOARD, SPLIT_FLAP_IMAGE,
        )
        put(
            FxCat.OUTLINE_GLOW,
            STACKED_SHADOWS, CUTOUT_SHADOW, CONTACT_SHADOW, FLOATING_SHADOW, COLOR_SHADOW, PIXEL_SHADOW, DASHED_SHADOW,
            HATCHED_SHADOW, FAKE_AO, LIGHT_WRAP, SOFT_PENUMBRA, CAST_WALL, FLOOR_REFLECT_BLUR, LASER_TRACE_EDGE,
            PLASMA_CORONA, FROSTED_RIM, INTERFERENCE_EDGE, RIBBON_HALO, GHOST_CONTOURS, BULB_STUDS, GILDED_SWEEP,
            PINSTRIPE_AURA, SHARD_HALO, DRIP_LIGHT, EDGE_EQUALIZER, ATMOS_RIM, VENETIAN_LIGHT,
        )
        put(
            FxCat.LIGHT,
            BEAMS_DUST, WATER_SHAFTS, CANOPY_LIGHT, CATHEDRAL_SHAFT, SEARCH_FOG, LAMP_CONE, SUN_PILLAR,
            LIGHT_CURTAIN, TYNDALL_BEAM, BACKLIT_SMOKE, CREPUSCULAR_BURST, SPOT_CONE_PAIR, SUNDOG_PAIR, ICE_PILLARS,
            AURORA_BACKLIGHT, FIREFLY_HALO, MOONBOW_ARC, GLORY_RINGS, HORIZON_FLASH, ZODIACAL_LIGHT, LANTERN_GLOW,
            BIOLUME_WAKE, IRIDESCENT_CLOUD, SUN_GLADE, EMBER_UPLIGHT, TWILIGHT_WEDGE, CANDLE_TRIO, FLOOR_TILES_GLOW,
            FILM_PROJECTOR_CONE, NEON_BACKBOARD, SPARKLER_LOOPS, KALEIDO_LIGHT, CAUSTIC_FLOOR, LASER_FAN_BACK, SCANNER_BAR,
            HOLO_PEDESTAL, THREE_POINT_LIGHT, RGB_SPOTS, GLYPH_HALO, PORTAL_SWIRL_LIGHT, FLASH_BURSTS, GLASS_SPILL,
            TESLA_ARCS, LIGHTHOUSE_BACK, BLACK_SUN_CORONA, PRISM_STREAKS,
        )
        put(
            FxCat.OUTLINE,
            INFLATE_BEVEL, CHISEL_BEVEL, STICKER_PEEL_EDGE, TORN_EDGE_SHAPE, STAMP_PERF, INNER_STROKE_PULSE, SKETCHY_OUTLINE,
            GRADIENT_OUTLINE, OUTLINE_DASH_SPIN, DUP_OUTLINE, NOTCH_OUTLINE, BARBED_OUTLINE, PILLOW_SHADING, CUTOUT_EMBOSS,
            LAYER_SANDWICH, NEON_TUBE_BEND, CHALK_OUTLINE, STITCHED_PATCH, BUBBLE_WRAP_EDGE, MELTED_EDGE, SUNKEN_PRINT,
            RIMLIT_CUTOUT, COIN_RIM, INK_BLOT_HALO, DOORWAY_GLOW, HALO_RING_TILTED, POLY_FRAME_MORPH,
            CHROME_RIM, SCALLOP_OUTLINE, BURN_RIM, HOLO_RIM, WAX_SEAL_RIM,
            VELVET_RIM, DOUBLE_NEON_RIM, CRYSTAL_BEVEL_RIM, WOOD_FRAME_RIM, FROST_CREEP_RIM, CARBON_EDGE_RIM, CONFETTI_RIM, RADAR_RING_RIM,
            INWARD_RIPPLE, INWARD_GLOW_SWEEP, INWARD_SCAN_RING, INWARD_FROST_BITE, INWARD_SHADOW_CREEP,
            INWARD_RAINBOW_BANDS, INWARD_PLASMA_VEINS, INWARD_HEAT_BURN, INWARD_HALFTONE_FADE, INWARD_GOLD_LEAF,
            INWARD_NEON_ECHO, INWARD_INK_BLEED, INWARD_PIXEL_DISSOLVE, INWARD_HOLO_FOIL, INWARD_ZEBRA_PULSE,
            INWARD_ACID_ETCH, INWARD_VELVET_SHADE, INWARD_SPARKLE_DUST, INWARD_SONAR_IMPLODE, INWARD_CHROME_BEVEL,
        )
        // ---- ext batch two ----
        put(
            FxCat.COLOR,
            COLOR_ECHO, STAINED_TINT,
        )
        put(
            FxCat.FILTER,
            SCREEN_DOOR, SUBPIXEL_STRIPES, OLED_GHOST, OVERCOMPRESSED,
        )
        put(
            FxCat.MATERIAL_NATURAL,
            VELVET, CORDUROY, BURLAP, WOOL_YARN, CROCHET, TERRY_TOWEL, SUEDE,
            SNAKESKIN, CROC_LEATHER, CORK_BOARD, BAMBOO, STRAW_WEAVE, MOSS_FUR, CORAL_REEF,
            SEASHELL_RIDGE, BONE_MATERIAL, EGGSHELL, HONEYCOMB_MAT, SPIDER_SILK, CARDBOARD_CORRUGATED, BRICK_WALL,
            TILE_FLOOR, ASPHALT_ROAD, CHAIN_LINK_WEAVE, CHAINMAIL, PAPER_BAG, TISSUE_PAPER, WALLPAPER_PEEL,
            GRAFFITI_WALL, CHALK_PAVEMENT, EMBOSSED_SEAL, DEBOSSED_LEATHER,
        )
        put(
            FxCat.MATERIAL,
            SATIN, MATTE_RUBBER, SILICONE_SOFT, VINYL_RECORD, LEGO_PLASTIC, FROSTED_ACRYLIC, STAINED_LEAD,
            LAVA_GLASS, BLOWN_GLASS, SEA_GLASS, JELLY_CUBE, GELATIN_WOBBLE, WATER_DROPLET_SKIN, OIL_SLICK,
            MILK_POUR, CHOCOLATE_MELT, CARAMEL_DRIP, WAX_CANDLE, ICE_CRACKED, SNOW_POWDER, COTTON_CANDY,
            CARBON_FIBER, SILICON_WAFER, NEON_ACRYLIC, LED_STRIP_WRAP, ORIGAMI_FOIL, GOLD_LEAF, PORCELAIN,
        )
        put(
            FxCat.TRANSITION,
            CARD_FLIP_GRID, PAGE_TURN_BOOK, BLINDS_PULL, GARAGE_DOOR, ELEVATOR_DOORS, SPIN_DOOR, WHIP_CUT_LEFT,
            DOLLY_REVEAL, POP_UP_BOOK, SLOT_SPIN, CUBE_TURN, CYL_UNROLL, PROGRESSIVE_JPEG, CHANNEL_STAGGER_IN,
            WIRE_TO_SOLID, HOLOGRAM_BOOT, PIXEL_SORT_RESOLVE, VECTOR_TRACE_IN,
        )
        put(
            FxCat.TRANSITION_BREAK,
            ZOOM_THROUGH_HOLE, RUBBER_SNAP_IN, TRAMPOLINE_RISE, PARACHUTE_DROP, MAGNET_SNAP, CUT_PAPER_ASSEMBLE, ZOOM_BLUR_POP,
        )
        put(
            FxCat.CAMERA,
            RACK_FOCUS_BOUNCE, SOFTFOCUS_PULL, MACRO_DEPTH, TILTSHIFT_MINI, SWIRLY_BOKEH, CATEYE_BOKEH, ANAMORPHIC_STREAKS,
            STARFILTER, DIFFUSION_FILTER, PROMIST_BLOOM, VINTAGE_SWIRL, CHROMA_EDGE_PULL, FOCUS_HUNTING, IRIS_PULSE,
            LENS_CLEAN_WIPE, FOCUS_RING, SLOW_SHUTTER_DRAG, REAR_CURTAIN, STROBE_PHOTO, LONG_EXPOSURE_STARS, FREEZE_BORDER,
            AF_BRACKETS, FACE_DETECT_BOX, SLOWMO_SMEAR, BULLET_FREEZE, REVERSE_ECHO, DIOPTER_BLUR,
        )
        put(
            FxCat.DECAL_AROUND,
            HAND_GAG, BREATH_STREAM, STATUS_AURA, FLYING_PROP,
            SHOCK_JAW_DROP, BLUSH_STEAM, RAGE_VEINS, JOY_TEARS, SWEAT_FLOOD, HEARTBREAK_CRACK, LOVESTRUCK_BOUNCE,
            PIXIE_TRAILS, PETAL_BURST, STARDUST_SPIRAL, SMOKE_RINGS_RISE, GLITTER_BOMB, INK_SPLASH_BURST, WATER_BALLOON_BURST,
            PRICE_LABELS, CHECKOUT_BEEP, HEARTS_ROW, XP_ORBS, LOOT_BEAM, FACE_SCAN_MESH, DATA_TAGS,
            HEX_SHIELD_BUBBLE, SAT_RING, GRAVITY_RINGS, WORMHOLE_EDGE, AWKWARD_SILENCE, EVIL_GRIN_AURA, COLD_SHOULDER_FROST,
            BRAIN_FOG, EUREKA_SPARK,
        )
        put(
            FxCat.PARTICLES,
            SPORE_CLOUD, LIGHTNING_BUGS, NEON_DUST, COIN_SHOWER, GEM_RAIN, SPARKS_CASCADE, CONFETTI_CANNONS,
            FEATHER_FIGHT, SOAP_FOAM, DRAGONFLIES, MOTH_SWARM, BAT_COLONY, MURMURATION, STICKY_CLOUD,
            PLANE_SQUADRON, PEARL_POUR, LANTERN_SKY, FAIRY_STRING, DISCO_DOTS, BEAM_GRID_FLOOR, NEON_SIGNS_STACK,
            STREETLIGHT_MOTHS, ROPE_TASSELS, STAGE_SMOKE_FLOOR, INVADERS_ROW, PAC_CHASE, BLOCK_STACK_FALL, PONG_RALLY,
            SNAKE_GRID, PLATFORM_COINS, DIGITAL_RAIN_HEAVY, COSMIC_LANE, COMET_PAIR,
        )
        put(
            FxCat.SCREEN_FRAME,
            FILM_DUST_PASS, DIRTY_WINDSHIELD, STEAM_MIRROR, RAIN_ON_CAMERA, CRACKED_SCREEN, TORN_CORNER_OVERLAY, TAPE_CROSSES,
            POLAROID_STACK_EDGE, STICKER_SHEET_BORDER, SPROCKET_ROLL, COBWEB_CORNERS, IVY_FRAME, CURTAIN_SIDES, CREDITS_BAR,
            BARCODE_SCAN, MINIMAP_CORNER, RADAR_SWEEP_SCREEN, QUEST_BANNER, CAPTURE_CORNERS,
        )
        put(
            FxCat.DEPTH_FOCUS,
            DEPTH_FIELD, DEPTH_FOCUS_PULL, DEPTH_BOKEH, DEPTH_MINIATURE, DEPTH_FOG, DEPTH_FOG_ROLL,
            DEPTH_GROUND_MIST, DEPTH_UNDERWATER, DEPTH_HEAT_HAZE, DEPTH_MISTY_LAYERS,
        )
        put(
            FxCat.DEPTH_LIGHT,
            DEPTH_RIM, DEPTH_CONTACT, DEPTH_BACK_GLOW, DEPTH_SHADOWS, DEPTH_LAMP, DEPTH_SHAFTS,
            DEPTH_NEON, DEPTH_FLASHLIGHT, DEPTH_LIGHTNING, DEPTH_SCAN, DEPTH_SONAR,
        )
        put(
            FxCat.DEPTH_LOOK,
            DEPTH_VIEW, DEPTH_GRADE, DEPTH_OUTLINE, DEPTH_HATCH, DEPTH_COLOR_POP, DEPTH_PIXELATE,
            DEPTH_HALFTONE, DEPTH_ANAGLYPH, DEPTH_RAINBOW, DEPTH_PAPER, DEPTH_THERMAL, DEPTH_HOLOGRAM,
        )
        put(
            FxCat.DEPTH_MOVE,
            DEPTH_WIGGLE, DEPTH_DOLLY, DEPTH_TWIST, DEPTH_REVEAL, DEPTH_DISSOLVE, DEPTH_RUSH,
            DEPTH_SHOCKWAVE, DEPTH_GLITCH,
        )
    }

    /** The menu category of effect [t]: an explicit pick, else from its render group. */
    fun of(t: EffectType): FxCat = of(t, EffectSpecs.spec(t).group)

    /** The same while the specs are still being put together ([g] = its render group). */
    internal fun of(t: EffectType, g: EffectGroup): FxCat {
        if (BorderSets.isBorder(t)) return BorderSets.catOf(t)
        // text effects always stay in the Text tab (only Texts can have them)
        if (g == EffectGroup.TEXT) return explicit[t]?.takeIf { it.tab == FxTab.TEXT } ?: FxCat.TEXT_MOTION
        explicit[t]?.takeIf { it.tab != FxTab.TEXT }?.let { return it }
        return when (g) {
            EffectGroup.COLOR -> FxCat.COLOR
            EffectGroup.FILTER -> FxCat.FILTER
            EffectGroup.STYLIZE -> FxCat.STYLIZE
            EffectGroup.MATERIAL -> FxCat.MATERIAL
            EffectGroup.LIGHT -> FxCat.LIGHT
            EffectGroup.DISTORT -> FxCat.WARP
            EffectGroup.TRANSITION -> FxCat.TRANSITION
            EffectGroup.OVERLAY -> FxCat.DECAL_AROUND
            EffectGroup.CAMERA -> FxCat.CAMERA
            EffectGroup.REACTION -> FxCat.DECAL_AROUND
            EffectGroup.MEME -> FxCat.MEME
            EffectGroup.BACKGROUND -> FxCat.PATTERNS
            EffectGroup.TEXT -> FxCat.TEXT_MOTION
        }
    }

    /** Effects by menu category, in the order of [FxCat] (each category in its listed order, then that of [EffectType]). */
    val byCat: Map<FxCat, List<EffectSpec>> by lazy {
        EffectType.entries.filter { it != EffectType.SHADER_FX }.map { EffectSpecs.spec(it) }.groupBy { of(it.type) }
            .mapValues { (_, l) -> l.sortedBy { rank[it.type] ?: Int.MAX_VALUE } }
            .toSortedMap(compareBy { it.ordinal })
    }
}

/** The add-motion menu's tabs ([MotionCat.tab]): the motions, and the special ones that follow, aim, draw a path or bone system. */
object MotionTab {
    const val MOTIONS = 0
    const val SPECIAL = 1
}

/**
 * The pages of the add-motion menu: the sub navbar under a tab ([tab]), in menu order, as
 * [FxPage] is for the effects. A page holds a few categories ([MotionCat]: the jump strip beside
 * the grid). [label]: its full name (search); [short]: the one-word name on its chip.
 */
enum class MotionPage(val label: String, val tab: Int, val short: String = label) {
    // Motions tab
    MO_BOUNCE("Bounce & shake", MotionTab.MOTIONS, "Bounce"),
    MO_SWING("Spin & swing", MotionTab.MOTIONS, "Swing"),
    MO_JUMP("Jumps & falls", MotionTab.MOTIONS, "Jump"),
    MO_PATH("Paths & travel", MotionTab.MOTIONS, "Path"),
    MO_FLOAT("Float & fly", MotionTab.MOTIONS, "Fly"),
    MO_MOOD("Moods & gestures", MotionTab.MOTIONS, "Mood"),
    MO_DANCE("Dance & action", MotionTab.MOTIONS, "Dance"),
    MO_DEPTH("Depth", MotionTab.MOTIONS),

    // Special tab
    SP_TARGET("Target", MotionTab.SPECIAL),
    SP_DRAWN("Paths & bones", MotionTab.SPECIAL, "Paths"),
    ;

    companion object {
        /** The pages of menu tab [tab], in order. */
        fun of(tab: Int): List<MotionPage> = entries.filter { it.tab == tab }
    }
}

/** A category of the Add motion menu: [names] in menu order, on [page]. */
data class MotionCat(val label: String, val names: List<String>, val page: MotionPage = MotionPage.MO_BOUNCE) {
    val tab: Int get() = page.tab
}

object MotionCategories {
    /** The standard motions ([MotionSpecs.all]) by kind; anything not listed lands in "More". */
    private val standard: List<MotionCat> = listOf(
        // Bounce & shake: the element stays in place and squashes, pulses or trembles
        MotionCat(
            "Bounce & squash",
            listOf(
                "bounce", "squeeze", "jelly", "boing", "elastic", "rubberBand", "springStretch", "squishPop", "accordion", "bubblegum",
                "settle", "puff", "wobble", "squats",
            ),
            MotionPage.MO_BOUNCE,
        ),
        MotionCat("Pulse & pop", listOf("pulse", "heartbeat", "breathe", "pop", "punch", "hiccup"), MotionPage.MO_BOUNCE),
        MotionCat(
            "Shake & jitter",
            listOf("shake", "shiver", "jiggle", "twitch", "buzz", "tremble", "earthquake", "jackhammer", "drill", "glitchJump"),
            MotionPage.MO_BOUNCE,
        ),
        // Spin & swing: turning around its pivot
        MotionCat(
            "Spin & flip",
            listOf("spin", "roll", "flip", "spinOut", "hopTurn", "tumbleToss", "coinToss", "victoryFlip", "cartwheel", "headspin", "spinTop", "tumbleDry", "windUp"),
            MotionPage.MO_SWING,
        ),
        MotionCat(
            "Swing & rock",
            listOf("swing", "pendulum", "metronome", "rocker", "seesaw", "swingSeat", "bellRing", "rockingHorse", "wreckingBall", "punchBag", "tick"),
            MotionPage.MO_SWING,
        ),
        MotionCat(
            "Sway & lean",
            listOf("sway", "windSway", "flagWave", "drunk", "tailWag", "hula", "cardTilt", "tightrope", "surf", "seasick", "yoga", "balloonTether"),
            MotionPage.MO_SWING,
        ),
        // Jumps & falls: up into the air and back down
        MotionCat(
            "Hops & jumps",
            listOf(
                "springHop", "bunnyHop", "pogo", "trampoline", "popcorn", "jumpRope", "skip", "hopscotch", "frogLeap", "kangaroo",
                "jumpingJacks", "stomp", "jackInBox", "gallop",
            ),
            MotionPage.MO_JUMP,
        ),
        MotionCat("Launch & throw", listOf("rocket", "slingshot", "throwArc", "boomerang", "yoyo", "tada", "slamDunk", "dribble"), MotionPage.MO_JUMP),
        MotionCat("Drops & falls", listOf("dropIn", "fallFloor", "faint", "flop", "slip", "skid", "bumpy", "fishFlop", "melt"), MotionPage.MO_JUMP),
        // Paths & travel: moving across the frame
        MotionCat(
            "Loops & orbits",
            listOf("orbit", "figure8", "spiral", "lissajous", "loopLoop", "carousel", "ferris", "chaseTail", "lasso", "rollerCoaster"),
            MotionPage.MO_PATH,
        ),
        MotionCat(
            "Wander & bounce off",
            listOf("wander", "zigzag", "screensaver", "pingPong", "pinball", "zoomies", "conveyor", "magnet", "drift", "spaceDrift"),
            MotionPage.MO_PATH,
        ),
        MotionCat("Enter & exit", listOf("teleport", "dash", "slideInOut", "peek", "peekaboo", "jumpScare", "elevator"), MotionPage.MO_PATH),
        // Float & fly
        MotionCat(
            "Float & hover",
            listOf("hover", "floatWater", "bubbleRise", "levitate", "ghost", "hoverboard", "parachute", "ship", "rowing", "swim", "crowdSurf"),
            MotionPage.MO_FLOAT,
        ),
        MotionCat(
            "Fly & flutter",
            listOf("flutter", "butterfly", "bee", "kite", "leaf", "helicopter", "plane", "ufo", "twister", "tornado"),
            MotionPage.MO_FLOAT,
        ),
        // Moods & gestures
        MotionCat(
            "Nods & greetings",
            listOf("nod", "shakeNo", "bobble", "greet", "bow", "curtsy", "headTilt", "lookAround", "doubleTake", "shrug", "reachUp", "beg"),
            MotionPage.MO_MOOD,
        ),
        MotionCat("Happy & silly", listOf("laugh", "excited", "proud", "wiggle", "fistPump", "headbang", "micDrop", "sneeze", "sniff"), MotionPage.MO_MOOD),
        MotionCat("Tired & sad", listOf("sleepy", "yawn", "woozy", "sulk", "shy", "facepalm", "gulp"), MotionPage.MO_MOOD),
        MotionCat("Scared & angry", listOf("suspicious", "nervous", "fume", "rage", "duck", "dodge", "recoil"), MotionPage.MO_MOOD),
        // Dance & action
        MotionCat(
            "Dance",
            listOf("danceBeat", "groove", "moonwalk", "robot", "shimmy", "shuffle", "limbo", "stadiumWave"),
            MotionPage.MO_DANCE,
        ),
        MotionCat(
            "Walk & sneak",
            listOf("waddle", "march", "tiptoe", "sideStep", "sneak", "skate", "bellySlide", "inchworm", "snake", "sprint", "scoot", "bouncyWalk"),
            MotionPage.MO_DANCE,
        ),
        MotionCat("Fight & sport", listOf("karate", "lunge", "hammer", "boxing", "swat", "zap"), MotionPage.MO_DANCE),
        // Depth: seen through the camera's field of view
        MotionCat("Near & far", listOf("depthFloat", "depthBounce", "depthShake"), MotionPage.MO_DEPTH),
        MotionCat("Through depth", listOf("depthFly", "depthOrbit", "depthTunnel"), MotionPage.MO_DEPTH),
        MotionCat("Whole scene", listOf("layerWave", "layerUnfold", "parallaxSway"), MotionPage.MO_DEPTH),
        // not motions of their own: they follow or aim at a target (Special tab)
        MotionCat("Follow & aim", listOf("lookAt", "constrain", "eyeFollow", "leanTo", "stretchTo", "leash"), MotionPage.SP_TARGET),
        MotionCat("React to a target", listOf("avoid", "attract", "proximity"), MotionPage.SP_TARGET),
        MotionCat("Around a target", listOf("orbitTarget", "hangFrom"), MotionPage.SP_TARGET),
    )

    /**
     * Every category of the menu: the standard ones (only motions that exist), More; on the
     * Special tab Follow & aim, React to a target, Around a target, Drawn paths (a drawn path, a recorded move) and BoneSystem (bones).
     */
    val all: List<MotionCat> by lazy {
        val known = MotionSpecs.all.map { it.name }
        val listed = standard.flatMap { it.names }.toSet()
        val cats = standard.map { c -> c.copy(names = c.names.filter { it in known }) }.filter { it.names.isNotEmpty() }
        val rest = known.filter { it !in listed }
        cats + listOfNotNull(
            if (rest.isNotEmpty()) MotionCat("More", rest, MotionPage.MO_DANCE) else null,
            MotionCat("Drawn paths", listOf("path", "recorded"), MotionPage.SP_DRAWN),
        )
    }

    /** The categories of [page], in menu order. */
    fun of(page: MotionPage): List<MotionCat> = all.filter { it.page == page }

    /** The standard category lists, as written (for tests: every motion listed once). */
    val standardNames: List<String> get() = standard.flatMap { it.names }
}
