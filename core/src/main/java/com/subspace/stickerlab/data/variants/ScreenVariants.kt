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
)
