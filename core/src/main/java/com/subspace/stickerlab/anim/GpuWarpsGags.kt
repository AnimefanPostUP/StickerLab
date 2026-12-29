package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType

/** The GPU side of BODY_GAG: the same numbers as the CPU kernel ([gagPose]). */
object GpuWarpsGags {
    val PORTS: Map<EffectType, Port> = mapOf(
        EffectType.BODY_GAG to Port("""
    float2 q = float2(A.x * x + A.y * y + B.x, A.z * x + A.w * y + B.y);
    if (B.w > 0.0) q = (floor(q / B.w) + 0.5) * B.w;
    if (C.w != 0.0) {
        float2 e = (q - C.xy) / C.z;
        if (C.w > 0.0) { float w = exp(-(e.x * e.x * 0.9 + e.y * e.y * 3.2) * 1.4) * C.w; q.x = C.x + e.x * C.z / (1.0 + 0.9 * w); q.y += w * C.z * (1.5 * e.x * e.x - 0.18); }
        else { float w = -C.w * exp(-e.y * e.y * 4.0); q.x = C.x + e.x * C.z * (1.0 + 0.9 * w * exp(-e.x * e.x * 0.35)); q.y -= C.w * C.z * 0.1 * sin(e.x * 6.0) * exp(-e.y * e.y * 2.0); }
    }
    o.xy = q;
    o.w = B.z;""") { g -> val v = g.gagPose(); f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[5], v[6], v[7]); f4("C", v[8], v[9], v[10], v[11]) },
    )
}
