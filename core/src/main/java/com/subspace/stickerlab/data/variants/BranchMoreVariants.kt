package com.subspace.stickerlab.data.variants

import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.EffectType.*
import com.subspace.stickerlab.data.FxFamily
import com.subspace.stickerlab.data.family
import com.subspace.stickerlab.data.v

/** Groups the 300 BG2_*, 100 LENS2_*, 50 SHAPE_OV_*, and 40 SHAKE_* effects into clean variant families. */
internal val branchMoreVariants: List<FxFamily> by lazy {
    val bgFamilies = EffectType.entries
        .filter { it.name.startsWith("BG2_") }
        .chunked(5)
        .map { chunk ->
            val head = chunk.first()
            val vars = chunk.drop(1).map { t ->
                val nice = t.name.removePrefix("BG2_").lowercase().replace('_', ' ')
                    .replaceFirstChar { it.uppercase() }
                v(nice, t)
            }
            family(head, *vars.toTypedArray())
        }

    val lensFamilies = EffectType.entries
        .filter { it.name.startsWith("LENS2_") }
        .chunked(5)
        .map { chunk ->
            val head = chunk.first()
            val vars = chunk.drop(1).map { t ->
                val nice = t.name.removePrefix("LENS2_").lowercase().replace('_', ' ')
                    .replaceFirstChar { it.uppercase() }
                v(nice, t)
            }
            family(head, *vars.toTypedArray())
        }

    val shapeOvFamilies = listOf(
        family(
            SHAPE_OV_CONTOUR_GRID,
            v("Contour Stripes", SHAPE_OV_CONTOUR_STRIPES),
            v("Contour Dots", SHAPE_OV_CONTOUR_DOTS),
            v("Contour Zebra", SHAPE_OV_CONTOUR_ZEBRA),
            v("Contour Chevron", SHAPE_OV_CONTOUR_CHEVRON),
            v("Contour Waves", SHAPE_OV_CONTOUR_WAVES),
            v("Contour Cells", SHAPE_OV_CONTOUR_CELLS),
            v("Contour Hex", SHAPE_OV_CONTOUR_HEX),
            v("Contour Bricks", SHAPE_OV_CONTOUR_BRICKS),
            v("Contour Crosshatch", SHAPE_OV_CONTOUR_CROSSHATCH),
        ),
        family(
            SHAPE_OV_BEVEL_GLOSS,
            v("Bevel Satin", SHAPE_OV_BEVEL_SATIN),
            v("Bevel Candy", SHAPE_OV_BEVEL_CANDY),
            v("Bevel Chrome", SHAPE_OV_BEVEL_CHROME),
            v("Bevel Neon", SHAPE_OV_BEVEL_NEON),
        ),
        family(
            SHAPE_OV_CORE_GLOW,
            v("Core Pulse", SHAPE_OV_CORE_PULSE),
            v("Core Heartbeat", SHAPE_OV_CORE_HEARTBEAT),
            v("Core Heatmap", SHAPE_OV_CORE_HEATMAP),
            v("Core X-Ray", SHAPE_OV_CORE_XRAY),
        ),
        family(
            SHAPE_OV_RIM_FROST,
            v("Rim Moss", SHAPE_OV_RIM_MOSS),
            v("Rim Rust", SHAPE_OV_RIM_RUST),
            v("Rim Gold Leaf", SHAPE_OV_RIM_GOLD_LEAF),
            v("Rim Charred", SHAPE_OV_RIM_CHARRED),
            v("Rim Slime", SHAPE_OV_RIM_SLIME),
            v("Rim Lava", SHAPE_OV_RIM_LAVA),
            v("Rim Electric", SHAPE_OV_RIM_ELECTRIC),
            v("Rim Glitter", SHAPE_OV_RIM_GLITTER),
            v("Rim Velvet", SHAPE_OV_RIM_VELVET),
        ),
        family(
            SHAPE_OV_NORMAL_TOON,
            v("Normal Iridescent", SHAPE_OV_NORMAL_IRIDESCENT),
            v("Normal Pearl", SHAPE_OV_NORMAL_PEARL),
            v("Normal Holo", SHAPE_OV_NORMAL_HOLO),
            v("Normal Oil", SHAPE_OV_NORMAL_OIL),
            v("Normal Velvet", SHAPE_OV_NORMAL_VELVET),
            v("Normal Metal", SHAPE_OV_NORMAL_METAL),
            v("Normal Clay", SHAPE_OV_NORMAL_CLAY),
            v("Normal Wax", SHAPE_OV_NORMAL_WAX),
            v("Normal Glass", SHAPE_OV_NORMAL_GLASS),
        ),
        family(
            SHAPE_OV_SCAN_CONTOUR,
            v("Scan Radial", SHAPE_OV_SCAN_RADIAL),
            v("Flow Contour", SHAPE_OV_FLOW_CONTOUR),
            v("Flow Spiral", SHAPE_OV_FLOW_SPIRAL),
            v("Flow Drip", SHAPE_OV_FLOW_DRIP),
        ),
        family(
            SHAPE_OV_HALFTONE_SHAPE,
            v("Stipple Shape", SHAPE_OV_STIPPLE_SHAPE),
            v("Topo Map", SHAPE_OV_TOPO_MAP),
            v("Sonar Shape", SHAPE_OV_SONAR_SHAPE),
            v("Circuit Shape", SHAPE_OV_CIRCUIT_SHAPE),
        ),
    )

    val shakeFamilies = listOf(
        family(
            SHAKE_PHONE_HOLD,
            v("Selfie Arm", SHAKE_SELFIE_ARM),
            v("Handheld Breathe", SHAKE_HANDHELD_BREATHE),
            v("Handheld Nervous", SHAKE_HANDHELD_NERVOUS),
            v("Handheld Tired", SHAKE_HANDHELD_TIRED),
        ),
        family(
            SHAKE_WALK_STROLL,
            v("Walk Brisk", SHAKE_WALK_BRISK),
            v("Jogging Cam", SHAKE_JOGGING_CAM),
            v("Sprint Cam", SHAKE_SPRINT_CAM),
            v("Stairs Step", SHAKE_STAIRS_STEP),
        ),
        family(
            SHAKE_BODYCAM,
            v("Dashcam Road", SHAKE_DASHCAM_ROAD),
            v("Cobblestone", SHAKE_DASHCAM_COBBLESTONE),
            v("Train Clack", SHAKE_TRAIN_CLACK),
            v("Subway Rumble", SHAKE_SUBWAY_RUMBLE),
            v("Bus Idle", SHAKE_BUS_IDLE),
            v("Motorcycle Rev", SHAKE_MOTORCYCLE_REV),
        ),
        family(
            SHAKE_BOAT_SWELL,
            v("Choppy Sea", SHAKE_CHOPPY_SEA),
            v("Air Turbulence", SHAKE_TURBULENCE_AIR),
            v("Heli Rotor", SHAKE_HELI_ROTOR),
            v("Drone Hover", SHAKE_DRONE_HOVER),
            v("Drone Wind", SHAKE_DRONE_WIND),
        ),
        family(
            SHAKE_EARTHQUAKE_P,
            v("Earthquake S-Wave", SHAKE_EARTHQUAKE_S),
            v("Aftershock", SHAKE_AFTERSHOCK),
            v("Explosion Blast", SHAKE_EXPLOSION_BLAST),
            v("Heavy Footstep", SHAKE_HEAVY_FOOTSTEP),
        ),
        family(
            SHAKE_BASS_THUMP,
            v("Subwoofer Hum", SHAKE_SUBWOOFER_HUM),
            v("Punch Impact", SHAKE_PUNCH_IMPACT),
            v("Slap Recoil", SHAKE_SLAP_RECOIL),
            v("Headbang", SHAKE_HEADBANG),
        ),
        family(
            SHAKE_SHIVER_COLD,
            v("Caffeine Jitter", SHAKE_CAFFEINE_JITTER),
            v("Micro Tremor", SHAKE_TREMOR_MICRO),
            v("Whip Settle", SHAKE_WHIP_SETTLE),
            v("Tripod Wind", SHAKE_TRIPOD_WIND),
            v("Gimbal Drift", SHAKE_GIMBAL_DRIFT),
            v("Chaos Panic", SHAKE_CHAOS_PANIC),
        ),
    )

    bgFamilies + lensFamilies + shapeOvFamilies + shakeFamilies
}
