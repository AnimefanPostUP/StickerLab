package com.subspace.stickerlab.data.variants

import com.subspace.stickerlab.data.FxFamily
import com.subspace.stickerlab.data.EffectType.*
import com.subspace.stickerlab.data.family
import com.subspace.stickerlab.data.v

/** Effects on the screen itself: the lens, lights, looking through something, overlays of devices. */
internal val screenVariants: List<FxFamily> = listOf(
    family(
        LENS_FLARE,
        v("Blue cinema", LENS_FLARE, "streak" to 1.0, "ghosts" to 2, colors = mapOf("color" to 0xFF7FC8FF)),
        v("Anamorphic streaks", ANAMORPHIC),
        v("Big sun", LENS_FLARE, "size" to 0.9, "ghosts" to 8, "speed" to 1),
    ),
    family(
        LENS_DROPS,
        v("Heavy", LENS_DROPS, "count" to 35, "size" to 0.5, "speed" to 2),
        v("Running droplets", RAIN_ON_CAMERA),
        v("Melting snow", SNOW_ON_LENS),
    ),
    family(
        WINDSHIELD_WIPER,
        v("Dirty windshield", DIRTY_WINDSHIELD),
    ),
    family(
        STEAMY_GLASS,
        v("Bathroom mirror", STEAM_MIRROR),
    ),
    family(
        FROSTY_LENS,
        v("Freezing", FREEZING),
    ),
    family(
        LENS_DIRT,
        v("Smudged screen", SMUDGED_SCREEN),
    ),
    family(
        LENS_SPLAT,
        v("Bug", LENS_BUG),
        v("Finger", FINGER_ON_LENS),
    ),
    family(
        FILM_DAMAGE,
        v("Silent era", FILM_DAMAGE, "sepia" to 1.0, "flicker" to 0.8, "speed" to 18, "scratches" to 0.8),
        v("Light wear", FILM_DAMAGE, "scratches" to 0.2, "dust" to 0.3, "flicker" to 0.1, "weave" to 0.1, "sepia" to 0),
        v("Dust & hairs", FILM_DUST_PASS),
        v("Hair in the gate", GATE_HAIR),
        v("Cue marks", CUE_MARKS),
        v("Splice jump", FILM_SPLICE),
        v("Film burn", FILM_BURN),
    ),
    family(
        VHS,
        v("Worn tape", VHS, "noise" to 0.9, "tracking" to 1.0, "bleed" to 0.8),
        v("Clean tape", VHS, "noise" to 0.1, "tracking" to 0, "stamp" to 0),
        v("Player display", VCR_OSD),
    ),
    family(
        LIGHT_LEAK,
        v("Cool leak", LIGHT_LEAK, colors = mapOf("a" to 0xFF2D8CFF, "b" to 0xFF8A2DFF)),
        v("Golden", LIGHT_LEAK, "size" to 0.9, "amount" to 0.8, colors = mapOf("a" to 0xFFFFC24A, "b" to 0xFFFF7A1A)),
    ),
    family(
        CAMERA_FLASH,
        v("Paparazzi", PAPARAZZI),
        v("Flashbang", FLASHBANG),
        v("White-out", WHITEOUT),
        v("Thunder", THUNDER_FLASH),
    ),
    family(
        DAMAGE_FLASH,
        v("Low health", LOW_HEALTH),
        v("Poisoned", POISONED),
        v("Healing", HEALING),
        v("Overheat", OVERHEAT),
    ),
    family(
        RED_ALERT,
        v("Warning beacon", WARNING_BEACON),
        v("Hazard stripes", HAZARD_ALERT),
    ),
    family(
        SEARCHLIGHTS,
        v("Two-color premiere", SEARCHLIGHTS, "two" to 1, "count" to 4),
        v("Follow spots", FOLLOW_SPOTS),
        v("Square follow spots", FOLLOW_SPOTS, "shape" to 1f),
        v("Moving heads", MOVING_HEADS),
        v("Concert haze", CONCERT_HAZE),
        v("Stage wash", STAGE_WASH),
    ),
    family(
        LASER_SHOW,
        v("From the top", LASER_SHOW, "from" to 1, "count" to 16),
        v("Corners", LASER_SHOW, "from" to 2),
        v("Narrow fan", LASER_SHOW, "fan" to 0.45f),
        v("Security grid", LASER_GRID),
    ),
    family(
        FIRELIGHT,
        v("Horror underlight", UNDERLIGHT),
        v("Match", MATCH_LIGHT),
        v("Blue fire", FIRELIGHT, colors = mapOf("color" to 0xFF4A9CFF)),
    ),
    family(
        WINDOW_LIGHT,
        v("Stained glass", CHURCH_WINDOW),
        v("Sheer curtains", CURTAIN_GLOW),
        v("Moonlight", WINDOW_LIGHT, "angle" to -30, colors = mapOf("color" to 0xFF9FC0FF)),
    ),
    family(
        CLOUD_SHADOWS,
        v("Leaf shadows", LEAF_SHADOWS),
        v("Someone passing", PASSING_SHADOW),
    ),
    family(
        TRAIN_SHADOWS,
        v("Tree-lined road", TREE_FLICKER),
        v("Night drive", NIGHT_DRIVE),
        v("Tunnel", TUNNEL_LIGHTS),
    ),
    family(
        STREETLAMP,
        v("Swinging lamp", SWINGING_LAMP),
        v("Desk lamp", DESK_LAMP),
    ),
    family(
        LETTERBOX,
        v("Wide screen", LETTERBOX, "amount" to 0.22),
        v("Breathing", LETTERBOX, "speed" to 2),
        v("White bars", LETTERBOX, colors = mapOf("color" to 0xFFFFFFFF)),
    ),
    family(
        BINOCULARS,
        v("Telescope", TELESCOPE),
        v("Door peephole", PEEPHOLE),
    ),
    family(
        CHAIN_FENCE,
        v("Fly screen", FLY_SCREEN),
    ),
    family(
        CURTAINS,
        v("Side drapes", CURTAIN_SIDES),
    ),
    family(
        FILM_STRIP,
        v("Rolling sprockets", SPROCKET_ROLL),
    ),
    family(
        REC_FRAME,
        v("Dashcam", DASHCAM),
        v("Trail camera", TRAIL_CAMERA),
        v("Doorbell", DOORBELL_CAM),
        v("Baby monitor", BABY_MONITOR),
        v("Drone", DRONE_HUD),
    ),
    family(
        VIEWFINDER,
        v("Selfie camera", SELFIE_CAMERA),
        v("Capture corners", CAPTURE_CORNERS),
    ),
    family(
        PHONE_FRAME,
        v("Hole camera", PHONE_FRAME, "camera" to 1),
        v("Laptop", LAPTOP),
        v("Handheld console", HANDHELD_CONSOLE),
        v("App window", APP_WINDOW),
    ),
    family(
        FEED_POST,
        v("Short video", SHORT_VIDEO),
        v("Story", STORY_BARS),
        v("Live stream", LIVE_STREAM),
        v("Chat spam", LIVE_STREAM, "speed" to 12, "hearts" to 0),
        v("Swipe card", SWIPE_CARD),
    ),
    family(
        VIDEO_CALL,
        v("Incoming call", INCOMING_CALL),
    ),
    family(
        GAME_HUD,
        v("Racing", RACING_HUD),
        v("Fighting game", VERSUS_HUD),
        v("Battle menu", BATTLE_MENU),
        v("Arcade cabinet", ARCADE_SCREEN),
    ),
    family(
        END_CREDITS,
        v("Side panel", CREDITS_BAR),
    ),
    family(
        LENS_WIDE,
        v("Pincushion", LENS_WIDE, "shape" to 1, "late" to 0.6f),
        v("Mustache", LENS_WIDE, "shape" to 2, "amount" to 0.8f),
        v("Action cam", LENS_WIDE, "amount" to 0.9f, "late" to 0.8f, "dark" to 0.35f, "fringe" to 0.5f),
        v("Curved monitor", LENS_WIDE, "oval" to 1, "shape" to 1, "amount" to 0.7f, "late" to 0),
        v("Loose lens", LENS_WIDE, "tilt" to 0.8f, "speed" to 2, "breath" to 0.7f, "fringe" to 0.7f),
    ),
    family(
        LENS_FRESNEL,
        v("Lighthouse", LENS_FRESNEL, "rings" to 6, "size" to 1.5f, "speed" to 0, "turn" to 2, "glint" to 1, "groove" to 0.6f),
        v("Reading sheet", LENS_FRESNEL, "rings" to 34, "size" to 2, "amount" to 0.5f, "shape" to 1, "groove" to 0.2f),
        v("Hexagon ripples", LENS_FRESNEL, "shape" to 3, "rings" to 7, "speed" to 3, "fringe" to 0.7f),
        v("Bus door sheet", LENS_FRESNEL, "shape" to 4, "rings" to 14, "size" to 2, "shrink" to 1, "amount" to 0.4f),
    ),
    family(
        LENS_ROD,
        v("Glass tube wall", LENS_ROD, "count" to 7, "width" to 1, "angle" to 0, "shine" to 0.3f),
        v("Bent straws", LENS_ROD, "count" to 4, "width" to 0.5f, "bow" to 0.7f, "move" to 1, "angle" to 60),
        v("Thin bars", LENS_ROD, "count" to 14, "width" to 0.6f, "angle" to 90, "amount" to 0.5f),
    ),
    family(
        LENS_PANO,
        v("Perfect sweep", LENS_PANO, "shots" to 1, "pans" to 1, "pan" to 0.7f),
        v("Broken phone panorama", LENS_PANO, "shots" to 9, "miss" to 1, "tilt" to 0.8f, "light" to 0.6f, "speed" to 1),
        v("Photo collage", LENS_PANO, "shots" to 4, "amount" to 0, "miss" to 0.7f, "light" to 0.7f, "seam" to 0.8f, "pans" to 0),
        v("Tall tower", LENS_PANO, "dir" to 1, "view" to 145, "shots" to 3),
    ),
    family(
        LENS_BIFOCAL,
        v("Half-moon readers", LENS_BIFOCAL, "shape" to 2, "size" to 0.7f, "low" to 2.4f),
        v("Progressive", LENS_BIFOCAL, "soft" to 1, "low" to 2.6f),
        v("Spyhole in the glass", LENS_BIFOCAL, "shape" to 3, "size" to 0.45f, "line" to -0.4f, "low" to 3, "top" to 0.7f),
    ),
    family(
        LENS_LIQUID,
        v("Trembling drop", LENS_LIQUID, "petals" to 6, "rate" to 8, "slosh" to 0.35f, "size" to 0.7f),
        v("Rings in a cup", LENS_LIQUID, "petals" to 0, "rings" to 6, "slosh" to 0.8f, "amount" to 0.25f),
        v("Hollow bubble", LENS_LIQUID, "hollow" to 1, "rim" to 0.9f, "slosh" to 0.2f),
        v("Flower", LENS_LIQUID, "petals" to 5, "rings" to 1, "slosh" to 1, "spin" to 1, "rate" to 1, "size" to 1.3f),
    ),
    family(
        LENS_CONE,
        v("Pyramid", LENS_CONE, "sides" to 4, "amount" to 0.5f, "turn" to 1),
        v("Six pictures", LENS_CONE, "sides" to 6, "amount" to 0.7f, "size" to 1, "breath" to 0.15f),
        v("Swallowed", LENS_CONE, "way" to 1, "amount" to 0.6f, "tip" to 0.2f),
        v("Drill", LENS_CONE, "sides" to 9, "twist" to 0.8f, "turn" to 2),
    ),
    family(
        LENS_RING,
        v("Glass target", LENS_RING, "count" to 4, "width" to 0.8f),
        v("Square portal", LENS_RING, "shape" to 1, "turn" to 1, "width" to 0.7f, "move" to 2),
        v("Donut", LENS_RING, "speed" to 0, "width" to 0.9f, "radius" to 0.55f, "amount" to 0.9f),
        v("Diamond waves", LENS_RING, "shape" to 2, "count" to 6, "speed" to 2, "width" to 1, "amount" to 0.4f),
    ),
    family(
        LENS_CALCITE,
        v("Four images", LENS_CALCITE, "stack" to 1, "size" to 0.9f),
        v("All over", LENS_CALCITE, "size" to 2, "bevel" to 0, "shine" to 0, "amount" to 0.3f),
        v("Flat slab", LENS_CALCITE, "slant" to 0, "angle" to 0, "turn" to 0, "polar" to 0),
    ),
    family(
        LENS_PRISM,
        v("Whole spectrum", LENS_PRISM, "shape" to 0, "fringe" to 1),
        v("Rainbow rays", LENS_PRISM, "shape" to 3, "count" to 5, "width" to 0.8f, "amount" to 0.4f),
        v("Double wedges", LENS_PRISM, "shape" to 2, "count" to 3, "width" to 0.9f, "angle" to 90),
        v("Blinds", LENS_PRISM, "count" to 12, "width" to 0.7f, "angle" to 90, "amount" to 0.25f),
    ),
)
