package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

private data class ShakePose(val tx: Float, val ty: Float, val rot: Float, val zoom: Float = 1f)

private fun GenReg.shakeFx(
    type: EffectType,
    label: String,
    about: String,
    poseFn: (ph: Float, k: Float, sc: Float) -> ShakePose,
) {
    fx(
        type, label, EffectGroup.CAMERA, about,
        listOf(
            amount("Strength", 0.6f),
            size("Intensity", 0.5f),
            speed("Speed / loop", 1, 8, 2),
            f("roll", "Camera roll", 0f, 2f, 1f, com.subspace.stickerlab.data.TrackHint.ANGLE),
            f("zoom", "Zoom punch", 0f, 2f, 1f, com.subspace.stickerlab.data.TrackHint.WIDTH),
        ),
        warp {
            if (amt <= 0f) return@warp null
            val k = amt
            val sc = 0.3f + p("size") * 1.4f
            val ph = sp * t * TAU
            val pose = poseFn(ph, k, sc)
            val dx = pose.tx * rad
            val dy = pose.ty * rad
            val rot = pose.rot * p("roll")
            val zm = 1f + (pose.zoom - 1f) * p("zoom")
            val c = cos(-rot) / zm
            val s = sin(-rot) / zm
            WarpFn { x, y, o ->
                val rx = x - cx - dx
                val ry = y - cy - dy
                o[0] = cx + rx * c - ry * s
                o[1] = cy + rx * s + ry * c
                o[2] = 1f
                o[3] = 0f
            }
        },
        clip = false,
    )
}

internal fun GenReg.shakeMoreFx() {
    // 1-5: Phone & Handheld
    shakeFx(EffectType.SHAKE_PHONE_HOLD, "Phone Hold", "Natural slight sway and micro-jitter of holding a phone.") { ph, k, sc ->
        val tx = (sin(ph) * 0.015f + sin(ph * 3f + 1.1f) * 0.006f) * k * sc
        val ty = (cos(ph * 2f + 0.4f) * 0.012f + sin(ph * 5f) * 0.004f) * k * sc
        val r = sin(ph + 0.7f) * 0.018f * k * sc
        ShakePose(tx, ty, r)
    }
    shakeFx(EffectType.SHAKE_SELFIE_ARM, "Selfie Arm", "Extended-arm wobble with gentle wrist roll.") { ph, k, sc ->
        val tx = sin(ph) * 0.025f * k * sc
        val ty = (sin(ph * 2f) * 0.018f + cos(ph * 3f) * 0.008f) * k * sc
        val r = sin(ph - 0.5f) * 0.035f * k * sc
        ShakePose(tx, ty, r)
    }
    shakeFx(EffectType.SHAKE_HANDHELD_BREATHE, "Handheld Breathe", "Slow, steady breathing rise and fall.") { ph, k, sc ->
        val ty = sin(ph) * 0.03f * k * sc
        val tx = cos(ph) * 0.008f * k * sc
        val z = 1f + sin(ph) * 0.015f * k * sc
        ShakePose(tx, ty, 0f, z)
    }
    shakeFx(EffectType.SHAKE_HANDHELD_NERVOUS, "Handheld Nervous", "Anxious, uneven hand tremor with quick twitches.") { ph, k, sc ->
        val tx = (sin(ph * 5f) * 0.018f + cos(ph * 9f) * 0.01f) * k * sc
        val ty = (cos(ph * 6f) * 0.018f + sin(ph * 11f) * 0.009f) * k * sc
        val r = sin(ph * 7f) * 0.025f * k * sc
        ShakePose(tx, ty, r)
    }
    shakeFx(EffectType.SHAKE_HANDHELD_TIRED, "Handheld Tired", "Heavy, sagging arm drift with slow corrections.") { ph, k, sc ->
        val ty = (sin(ph) * 0.035f + sin(ph * 2f) * 0.015f) * k * sc
        val tx = sin(ph + 1.3f) * 0.02f * k * sc
        val r = cos(ph) * 0.03f * k * sc
        ShakePose(tx, ty, r)
    }

    // 6-10: Walking & Running
    shakeFx(EffectType.SHAKE_WALK_STROLL, "Walk Stroll", "Relaxed walking bob and side-to-side sway.") { ph, k, sc ->
        val tx = sin(ph) * 0.028f * k * sc
        val ty = abs(sin(ph)) * -0.035f * k * sc
        val r = sin(ph) * 0.022f * k * sc
        ShakePose(tx, ty, r)
    }
    shakeFx(EffectType.SHAKE_WALK_BRISK, "Walk Brisk", "Brisk pace with sharper footstep dips.") { ph, k, sc ->
        val tx = sin(ph) * 0.035f * k * sc
        val ty = (abs(sin(ph)) * -0.05f + 0.02f) * k * sc
        val r = sin(ph) * 0.032f * k * sc
        ShakePose(tx, ty, r)
    }
    shakeFx(EffectType.SHAKE_JOGGING_CAM, "Jogging Cam", "Bouncy jogging rhythm with forward-back zoom.") { ph, k, sc ->
        val tx = sin(ph) * 0.04f * k * sc
        val ty = -abs(sin(ph)) * 0.07f * k * sc
        val r = sin(ph) * 0.045f * k * sc
        val z = 1f + abs(cos(ph)) * 0.03f * k * sc
        ShakePose(tx, ty, r, z)
    }
    shakeFx(EffectType.SHAKE_SPRINT_CAM, "Sprint Cam", "Intense sprinting bounce and aggressive roll.") { ph, k, sc ->
        val tx = sin(ph * 2f) * 0.06f * k * sc
        val ty = -abs(sin(ph * 2f)) * 0.09f * k * sc
        val r = sin(ph * 2f + 0.4f) * 0.07f * k * sc
        val z = 1f + sin(ph * 4f) * 0.04f * k * sc
        ShakePose(tx, ty, r, z)
    }
    shakeFx(EffectType.SHAKE_STAIRS_STEP, "Stairs Step", "Stepped upward/downward jolts like climbing stairs.") { ph, k, sc ->
        val step = sin(ph * 2f) + 0.4f * sin(ph * 4f)
        ShakePose(sin(ph) * 0.02f * k * sc, step * 0.045f * k * sc, sin(ph) * 0.025f * k * sc)
    }

    // 11-20: Vehicles & Travel
    shakeFx(EffectType.SHAKE_BODYCAM, "Bodycam", "Chest-mounted action camera with stiff jolts.") { ph, k, sc ->
        val tx = sin(ph * 2f) * 0.02f * k * sc
        val ty = sin(ph * 4f) * 0.03f * k * sc
        val r = sin(ph * 3f) * 0.03f * k * sc
        ShakePose(tx, ty, r, 1f + 0.02f * k * sc)
    }
    shakeFx(EffectType.SHAKE_DASHCAM_ROAD, "Dashcam Road", "Smooth highway vibration with occasional bumps.") { ph, k, sc ->
        val bump = exp(-((sin(ph) - 0.9f) * 8f).let { it * it })
        val ty = (sin(ph * 8f) * 0.008f + bump * 0.04f) * k * sc
        ShakePose(sin(ph * 5f) * 0.006f * k * sc, ty, sin(ph * 3f) * 0.01f * k * sc)
    }
    shakeFx(EffectType.SHAKE_DASHCAM_COBBLESTONE, "Cobblestone", "Rapid, rattling cobblestone road vibration.") { ph, k, sc ->
        val tx = sin(ph * 10f) * 0.022f * k * sc
        val ty = cos(ph * 12f) * 0.028f * k * sc
        val r = sin(ph * 9f) * 0.025f * k * sc
        ShakePose(tx, ty, r)
    }
    shakeFx(EffectType.SHAKE_TRAIN_CLACK, "Train Clack", "Rhythmic double-clack of train tracks.") { ph, k, sc ->
        val p1 = exp(-(((ph / TAU) - 0.2f) * 14f).let { it * it })
        val p2 = exp(-(((ph / TAU) - 0.32f) * 14f).let { it * it })
        val ty = (p1 + p2 * 0.8f) * 0.05f * k * sc
        ShakePose(sin(ph) * 0.015f * k * sc, ty, (p1 - p2) * 0.02f * k * sc)
    }
    shakeFx(EffectType.SHAKE_SUBWAY_RUMBLE, "Subway Rumble", "Heavy low-frequency subway car sway.") { ph, k, sc ->
        val tx = (sin(ph * 2f) * 0.03f + sin(ph * 7f) * 0.01f) * k * sc
        val ty = cos(ph * 6f) * 0.018f * k * sc
        val r = sin(ph * 2f + 0.5f) * 0.025f * k * sc
        ShakePose(tx, ty, r)
    }
    shakeFx(EffectType.SHAKE_BUS_IDLE, "Bus Idle", "Heavy diesel engine idle rattle.") { ph, k, sc ->
        val tx = sin(ph * 9f) * 0.012f * k * sc
        val ty = cos(ph * 11f) * 0.016f * k * sc
        ShakePose(tx, ty, sin(ph * 7f) * 0.008f * k * sc)
    }
    shakeFx(EffectType.SHAKE_MOTORCYCLE_REV, "Motorcycle Rev", "High-RPM engine buzz with revving surges.") { ph, k, sc ->
        val rev = 0.5f + 0.5f * sin(ph)
        val tx = sin(ph * 14f) * 0.018f * rev * k * sc
        val ty = cos(ph * 16f) * 0.018f * rev * k * sc
        ShakePose(tx, ty, sin(ph * 12f) * 0.015f * rev * k * sc)
    }
    shakeFx(EffectType.SHAKE_BOAT_SWELL, "Boat Swell", "Slow, rolling ocean swell.") { ph, k, sc ->
        val tx = sin(ph) * 0.04f * k * sc
        val ty = cos(ph) * 0.05f * k * sc
        val r = sin(ph + 0.8f) * 0.06f * k * sc
        ShakePose(tx, ty, r)
    }
    shakeFx(EffectType.SHAKE_CHOPPY_SEA, "Choppy Sea", "Unpredictable choppy wave pitching.") { ph, k, sc ->
        val tx = (sin(ph * 2f) * 0.03f + cos(ph * 3f) * 0.02f) * k * sc
        val ty = (cos(ph * 2f) * 0.04f + sin(ph * 5f) * 0.02f) * k * sc
        val r = (sin(ph * 3f) * 0.05f + cos(ph * 2f) * 0.03f) * k * sc
        ShakePose(tx, ty, r)
    }
    shakeFx(EffectType.SHAKE_TURBULENCE_AIR, "Air Turbulence", "Sudden airplane cabin drops and rattles.") { ph, k, sc ->
        val drop = sin(ph * 3f) * cos(ph * 5f) * 0.06f * k * sc
        val rattle = sin(ph * 11f) * 0.015f * k * sc
        ShakePose(rattle, drop, sin(ph * 4f) * 0.035f * k * sc)
    }

    // 21-30: Drones, Quakes & Impacts
    shakeFx(EffectType.SHAKE_HELI_ROTOR, "Heli Rotor", "Periodic rotor-blade thump and vibration.") { ph, k, sc ->
        val thump = sin(ph * 8f) * 0.025f * k * sc
        val hover = sin(ph) * 0.02f * k * sc
        ShakePose(hover + thump * 0.5f, thump, sin(ph * 8f) * 0.02f * k * sc)
    }
    shakeFx(EffectType.SHAKE_DRONE_HOVER, "Drone Hover", "Smooth, stabilized quadcopter drift.") { ph, k, sc ->
        ShakePose(sin(ph) * 0.022f * k * sc, cos(ph * 2f) * 0.018f * k * sc, sin(ph + 1f) * 0.015f * k * sc)
    }
    shakeFx(EffectType.SHAKE_DRONE_WIND, "Drone Wind", "Drone fighting sudden gusts of wind.") { ph, k, sc ->
        val gust = sin(ph * 3f) * sin(ph * 2f)
        ShakePose(gust * 0.05f * k * sc, sin(ph * 4f) * 0.025f * k * sc, gust * 0.05f * k * sc)
    }
    shakeFx(EffectType.SHAKE_EARTHQUAKE_P, "Earthquake P-Wave", "Sharp vertical seismic P-wave jolts.") { ph, k, sc ->
        val ty = sin(ph * 10f) * 0.05f * k * sc
        val tx = cos(ph * 9f) * 0.02f * k * sc
        ShakePose(tx, ty, sin(ph * 8f) * 0.02f * k * sc)
    }
    shakeFx(EffectType.SHAKE_EARTHQUAKE_S, "Earthquake S-Wave", "Heavy side-to-side rolling seismic wave.") { ph, k, sc ->
        val tx = sin(ph * 5f) * 0.08f * k * sc
        val ty = cos(ph * 6f) * 0.04f * k * sc
        val r = sin(ph * 5f + 0.5f) * 0.05f * k * sc
        ShakePose(tx, ty, r)
    }
    shakeFx(EffectType.SHAKE_AFTERSHOCK, "Aftershock", "Dying seismic tremor that settles.") { ph, k, sc ->
        val q = ph / TAU
        val env = exp(-q * 3.5f)
        ShakePose(sin(ph * 9f) * 0.07f * env * k * sc, cos(ph * 11f) * 0.05f * env * k * sc, sin(ph * 7f) * 0.04f * env * k * sc)
    }
    shakeFx(EffectType.SHAKE_EXPLOSION_BLAST, "Explosion Blast", "Violent shockwave hit with zoom punch.") { ph, k, sc ->
        val q = ph / TAU
        val env = exp(-q * 5f)
        val tx = sin(ph * 13f) * 0.09f * env * k * sc
        val ty = cos(ph * 15f) * 0.09f * env * k * sc
        val z = 1f + 0.12f * env * k * sc
        ShakePose(tx, ty, sin(ph * 10f) * 0.06f * env * k * sc, z)
    }
    shakeFx(EffectType.SHAKE_HEAVY_FOOTSTEP, "Heavy Footstep", "Giant monster footstep thud.") { ph, k, sc ->
        val q = ph / TAU
        val env = exp(-q * 6f)
        ShakePose(0f, abs(sin(ph * 6f)) * 0.09f * env * k * sc, sin(ph * 8f) * 0.03f * env * k * sc)
    }
    shakeFx(EffectType.SHAKE_BASS_THUMP, "Bass Thump", "Sub-bass speaker kick thumping the frame.") { ph, k, sc ->
        val q = (ph / TAU) % 0.5f
        val env = exp(-q * 12f)
        val z = 1f + 0.08f * env * k * sc
        ShakePose(0f, sin(ph * 12f) * 0.03f * env * k * sc, 0f, z)
    }
    shakeFx(EffectType.SHAKE_SUBWOOFER_HUM, "Subwoofer Hum", "Continuous deep bass speaker vibration.") { ph, k, sc ->
        ShakePose(sin(ph * 12f) * 0.02f * k * sc, cos(ph * 12f) * 0.02f * k * sc, 0f, 1f + sin(ph * 6f) * 0.02f * k * sc)
    }

    // 31-40: Impacts, Tremors & Specialty
    shakeFx(EffectType.SHAKE_PUNCH_IMPACT, "Punch Impact", "Quick lateral hit and damped recoil.") { ph, k, sc ->
        val q = ph / TAU
        val env = exp(-q * 6f)
        ShakePose(cos(ph * 10f) * 0.1f * env * k * sc, sin(ph * 8f) * 0.04f * env * k * sc, sin(ph * 9f) * 0.06f * env * k * sc)
    }
    shakeFx(EffectType.SHAKE_SLAP_RECOIL, "Slap Recoil", "Whip-like rotational snap and settle.") { ph, k, sc ->
        val q = ph / TAU
        val env = exp(-q * 5.5f)
        ShakePose(sin(ph * 7f) * 0.06f * env * k * sc, 0f, cos(ph * 7f) * 0.1f * env * k * sc)
    }
    shakeFx(EffectType.SHAKE_HEADBANG, "Headbang", "Energetic vertical headbanging nod.") { ph, k, sc ->
        val ty = sin(ph * 2f) * 0.08f * k * sc
        val r = sin(ph * 2f + 0.3f) * 0.05f * k * sc
        ShakePose(0f, ty, r, 1f + maxOf(0f, sin(ph * 2f)) * 0.05f * k * sc)
    }
    shakeFx(EffectType.SHAKE_SHIVER_COLD, "Shiver Cold", "Fast, tight shivering tremor.") { ph, k, sc ->
        ShakePose(sin(ph * 16f) * 0.022f * k * sc, cos(ph * 14f) * 0.012f * k * sc, sin(ph * 15f) * 0.015f * k * sc)
    }
    shakeFx(EffectType.SHAKE_CAFFEINE_JITTER, "Caffeine Jitter", "Hyperactive high-frequency jitter.") { ph, k, sc ->
        ShakePose(sin(ph * 18f) * 0.025f * k * sc, sin(ph * 21f) * 0.025f * k * sc, cos(ph * 17f) * 0.02f * k * sc)
    }
    shakeFx(EffectType.SHAKE_TREMOR_MICRO, "Micro Tremor", "Subtle, realistic optical-stabilizer micro-shake.") { ph, k, sc ->
        ShakePose(sin(ph * 9f) * 0.008f * k * sc, cos(ph * 11f) * 0.008f * k * sc, sin(ph * 7f) * 0.006f * k * sc)
    }
    shakeFx(EffectType.SHAKE_WHIP_SETTLE, "Whip Settle", "Fast pan overshoot that springs back.") { ph, k, sc ->
        val q = ph / TAU
        val env = exp(-q * 4f)
        ShakePose(sin(ph * 3f) * 0.12f * env * k * sc, 0f, sin(ph * 3f) * 0.04f * env * k * sc)
    }
    shakeFx(EffectType.SHAKE_TRIPOD_WIND, "Tripod Wind", "Stiff tripod vibrating in strong wind.") { ph, k, sc ->
        val gust = 0.4f + 0.6f * abs(sin(ph))
        ShakePose(sin(ph * 12f) * 0.016f * gust * k * sc, cos(ph * 10f) * 0.012f * gust * k * sc, 0f)
    }
    shakeFx(EffectType.SHAKE_GIMBAL_DRIFT, "Gimbal Drift", "Smooth, floating motorized gimbal drift.") { ph, k, sc ->
        ShakePose(sin(ph) * 0.045f * k * sc, sin(ph * 2f) * 0.025f * k * sc, cos(ph) * 0.025f * k * sc)
    }
    shakeFx(EffectType.SHAKE_CHAOS_PANIC, "Chaos Panic", "Wild, multi-axis panic camera shake.") { ph, k, sc ->
        val tx = (sin(ph * 7f) * 0.06f + cos(ph * 13f) * 0.04f) * k * sc
        val ty = (cos(ph * 8f) * 0.06f + sin(ph * 11f) * 0.04f) * k * sc
        val r = (sin(ph * 6f) * 0.07f + cos(ph * 9f) * 0.04f) * k * sc
        ShakePose(tx, ty, r, 1f + sin(ph * 5f) * 0.05f * k * sc)
    }
}
