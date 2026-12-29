package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType

/**
 * Warp ports (same body format as [GpuWarps]) of the camera moves of `ext/Camera1Fx.kt`.
 * The pose is computed per frame by [Cam1.pose] (the same as the CPU warp) and passed as a
 * screen → scene homography in A, B, C.x (row by row, in rad units around ctr), extras in C.yzw.
 */
object GpuWarpsExt5 {
    private const val HEAD = """
    float2 n = (float2(x, y) - ctr) / rad;
    float qz = B.z * n.x + B.w * n.y + C.x;
    float2 m = float2(A.x * n.x + A.y * n.y + A.z, A.w * n.x + B.x * n.y + B.y) / max(qz, 0.05);
    if (qz < 0.05) o.z = 0.0;"""

    private const val TAIL = """
    o.xy = ctr + rad * m;"""

    private const val HITCH = """
    float r2 = min(dot(m, m) * C.z, 2.25);
    m *= max(0.05, (1.0 + C.y * r2) / (1.0 + 0.25 * C.y));"""

    private const val PARALLAX = """
    float d = clamp((y - bnd.y) / max(bnd.w - bnd.y, 1.0), 0.0, 1.0);
    if (C.z > 0.5) d = 1.0 - d;
    m -= C.y * (0.15 + 0.85 * d * d) * float2(cos(C.w), sin(C.w));"""

    private const val WATER = """
    m += float2(C.y * sin(n.y * 6.0 + C.z), C.y * 0.7 * sin(n.x * 5.0 + C.z));
    o.w = C.w * sin(n.x * 9.0 + n.y * 7.0 + C.z);"""

    private fun port(type: EffectType): Port {
        val extra = when (Cam1.extraOf(type)) {
            Cam1.HITCH -> HITCH
            Cam1.PARALLAX -> PARALLAX
            Cam1.WATER -> WATER
            else -> ""
        }
        return Port(HEAD + extra + TAIL) { g ->
            val m = FloatArray(12); Cam1.pose(type, g, m)
            f4("A", m[0], m[1], m[2], m[3])
            f4("B", m[4], m[5], m[6], m[7])
            f4("C", m[8], m[9], m[10], m[11])
        }
    }

    private val TYPES = listOf(
        EffectType.CRANE_UP, EffectType.CRANE_DOWN, EffectType.ORBIT_SHOT, EffectType.PUSH_IN_SLOW, EffectType.PULL_BACK_REVEAL,
        EffectType.TRUCK_SHOT, EffectType.PEDESTAL_RISE, EffectType.TILT_UP_REVEAL, EffectType.PAN_AND_SCAN, EffectType.RACK_ZOOM,
        EffectType.HITCHCOCK_ZOOM, EffectType.SNAP_ZOOM_PUNCH, EffectType.ROLL_REVEAL, EffectType.DUTCH_HOLD, EffectType.HANDHELD_RUN,
        EffectType.STEADICAM_FLOAT, EffectType.DRONE_RISE_SPIN, EffectType.DOLLY_PARALLAX, EffectType.SHOULDER_CAM, EffectType.CAR_RUMBLE,
        EffectType.GIMBAL_WHIP, EffectType.SLINGSHOT_CAM, EffectType.COASTER_DIP, EffectType.SWING_CAM, EffectType.UNDERWATER_DRIFT,
    )

    val PORTS: Map<EffectType, Port> = TYPES.associateWith { port(it) }
}
