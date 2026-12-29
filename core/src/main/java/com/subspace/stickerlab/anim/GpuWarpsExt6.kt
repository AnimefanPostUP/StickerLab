package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType

/**
 * Warp ports (same body format as [GpuWarps]) of the camera moves and reactions of
 * `ext/Reaction1Fx.kt`. Each effect's settings come from the same `Gx.rx1Xxx()` the CPU kernel
 * uses (12 floats: A, B, C); most are a pose: source = (A.x·x + A.y·y + B.x, A.z·x + A.w·y + B.y).
 */
object GpuWarpsExt6 {
    private fun RuntimeShader.abc(v: FloatArray) {
        f4("A", v[0], v[1], v[2], v[3]); f4("B", v[4], v[5], v[6], v[7]); f4("C", v[8], v[9], v[10], v[11])
    }

    private fun port(body: String, make: Gx.() -> FloatArray) = Port(body) { g -> abc(g.make()) }

    /** The pose plus a light (B.z) on every pixel. */
    private const val POSE = """
    o.xy = float2(A.x * x + A.y * y + B.x, A.z * x + A.w * y + B.y);
    o.w = B.z;"""

    val PORTS: Map<EffectType, Port> = mapOf(
        // ---- camera ----
        EffectType.FALLING_CAM to port("""
    o.xy = float2(A.x * x + A.y * y + B.x, A.z * x + A.w * y + B.y) + (ghash(floor(x), floor(y), 3.0) - 0.5) * 2.0 * B.z * C.xy;
    o.z = B.w;""") { rx1Falling() },
        EffectType.PINHOLE_WIGGLE to port("""
    o.xy = float2(A.x * x + A.y * y + B.x, A.z * x + A.w * y + B.y);
    float2 dv = float2(x, y) - B.zw;
    o.w = -C.y * smoothstep(0.2, 1.6, dot(dv, dv) * C.x);""") { rx1Pinhole() },
        EffectType.STOPMOTION_JITTER to port(POSE) { rx1Stop() },
        EffectType.BULLET_TIME to port("""
    float2 dv = float2(x, y) - ctr;
    if (A.w > 0.5) dv = dv.yx;
    float2 q = float2(dv.x / A.x, dv.y / max(0.3, 1.0 + A.y * dv.x));
    if (A.w > 0.5) q = q.yx;
    o.xy = ctr + q;
    o.w = A.z;""") { rx1Bullet() },
        EffectType.VERTIGO_SPIRAL to port("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float r2 = (dx * dx + dy * dy) * A.z;
    float th = A.y * (0.35 + 0.65 * exp(-r2));
    o.xy = turn(dx / A.x, dy / A.x, -th);
    o.w = -A.w * clamp(r2, 0.0, 1.0);""") { rx1Vertigo() },
        EffectType.LENS_BREATHING to port("""
    float2 dv = float2(x, y) - ctr;
    float k = A.x * (1.0 + A.y * min(dot(dv, dv) * A.z, 4.0));
    o.xy = ctr + dv / k;
    o.w = A.w;""") { rx1Breath() },
        EffectType.PAUSE_FREEZE to port("""
    if (A.x > 0.5) {
        o.xy = float2(x - A.y, y - A.z);
        float into = (y - B.x) * B.y;
        if (into > 0.0) {
            float f = clamp(into, 0.0, 1.0);
            float hv = ghash(floor(y / B.w), A.w, 7.0);
            o.x += B.z * f * (hv - 0.5) * 2.0;
            o.w = C.x * f * hv;
        }
    }""") { rx1Pause() },
        EffectType.REWIND_SCRUB to port("""
    float bh = max(bnd.w - bnd.y, 1.0);
    o.x = x + A.x + C.x * sin(T * (y / C.y + C.z));
    o.y = y + A.y;
    for (int i = 0; i < 4; i++) {
        float fi = float(i);
        if (fi < A.w) {
            float yc = bnd.y + bh * fract(fi / A.w - B.x);
            float f = 1.0 - abs(y - yc) / (bh * B.y);
            if (f > 0.0) {
                float row = floor(y / B.w);
                o.x += B.z * f * (ghash(row, A.z, fi) - 0.5) * 2.0;
                o.w += C.w * f * ghash(floor(x / (B.w * 3.0)), row, A.z + fi);
            }
        }
    }""") { rx1Rewind() },
        EffectType.FASTFORWARD_SKIM to port("""
    float bh = max(bnd.w - bnd.y, 1.0);
    float yc = bnd.y + bh * C.x;
    o.xy = float2(x - A.x, y + A.y);
    float f = 1.0 - abs(y - yc) / (bh * C.w);
    if (f > 0.0) {
        o.x += C.y * f * (ghash(floor(y / C.z), A.z, 5.0) - 0.5) * 2.0;
        o.w = 0.3 * amt * f;
    }
    if (A.w > 0.5) {
        for (int i = 0; i < 2; i++) {
            float lx = (x - (B.x - B.z + float(i) * B.z)) / B.z;
            if (lx >= 0.0 && lx <= 1.0 && abs(y - B.y) < (1.0 - lx) * B.z * 0.5) o.w = B.w;
        }
    }""") { rx1Forward() },
        EffectType.JUMP_CUT_PAIR to port(POSE) { rx1JumpCut() },
        EffectType.MATCH_CUT_SPIN to port(POSE) { rx1MatchSpin() },
        EffectType.SELFIE_STICK_SWAY to port(POSE) { rx1Selfie() },
        EffectType.BODYCAM_PULSE to port("""
    float2 dv = float2(x, y) - ctr;
    float rn2 = min(dot(dv, dv) * B.w, 6.0);
    float2 q = ctr + dv * (1.0 + B.z * (rn2 - 0.5));
    o.xy = float2(A.x * q.x + A.y * q.y + B.x, A.z * q.x + A.w * q.y + B.y);
    o.w = -C.x * clamp(rn2 * 0.5, 0.0, 1.0);""") { rx1Bodycam() },

        // ---- reactions ----
        EffectType.CRINGE_WINCE to port("""
    o.xy = float2(A.x * x + A.y * y + B.x + B.z * sin(T * (y * B.w + C.x)), A.z * x + A.w * y + B.y);""") { rx1Cringe() },
        EffectType.SHRUG_BOUNCE to port("""
    float xn = (x - bnd.x) * C.x; float yn = (y - bnd.y) * C.y;
    float side = smoothstep(0.12, 0.35, abs(xn - 0.5));
    float band = 1.0 - smoothstep(0.0, 0.3, abs(yn - 0.42));
    float hd = (1.0 - side) * (1.0 - smoothstep(0.2, 0.5, yn));
    if ((C.z > 0.5 && C.z < 1.5 && xn > 0.5) || (C.z > 1.5 && xn < 0.5)) side = 0.0;
    o.xy = float2(A.x * x + A.y * y + B.x, A.z * x + A.w * y + B.y + B.z * side * band - B.w * hd);""") { rx1Shrug() },
        EffectType.NOD_YES_BEAT to port("""
    float k = 1.0 - clamp((y - bnd.y) * C.x, 0.0, 1.0);
    o.xy = float2(A.x * x + A.y * y + B.x, A.z * x + A.w * y + B.y - B.z * k * k);
    o.w = -B.w * k;""") { rx1Nod() },
        EffectType.SHAKE_NO to port(POSE) { rx1ShakeNo() },
        EffectType.BOW_DOWN to port("""
    float k = 1.0 - clamp((y - bnd.y) * C.x, 0.0, 1.0);
    float qx = C.y + (x - C.y) / (1.0 + B.z * k);
    o.xy = float2(A.x * qx + A.y * y + B.x, A.z * qx + A.w * y + B.y);
    o.w = -B.w * k;""") { rx1Bow() },
        EffectType.DAB_SNAP to port(POSE) { rx1Dab() },
        EffectType.JUMP_JOY to port("""
    float sx = A.x * x + A.y * y + B.x; float sy = A.z * x + A.w * y + B.y;
    o.xy = float2(sx, sy);
    if (B.z > 0.0) {
        float ix = floor(sx / B.w); float iy = floor(sy / B.w);
        if (ghash(ix, iy, 11.0) > 0.6) {
            float ss = B.w * 0.4 * (0.5 + 0.5 * ghash(ix, iy, 12.0));
            float ax = abs(sx - (ix + 0.5) * B.w); float ay = abs(sy - (iy + 0.5) * B.w);
            float f = 1.0 - max(ax, ay) / ss;
            if (f > 0.0 && min(ax, ay) < 0.18 * ss * f) o.w = 0.9 * B.z * f;
        }
    }""") { rx1Jump() },
        EffectType.COLLAPSE_SLUMP to port("""
    float yn = (y - bnd.y) * C.x;
    float bk = 1.0 - abs(yn - 0.72) / 0.35;
    float bump = bk <= 0.0 ? 0.0 : bk * bk * (3.0 - 2.0 * bk);
    float qx = C.y + (x - C.y) / (1.0 + B.z * bump);
    o.xy = float2(A.x * qx + A.y * y + B.x, A.z * qx + A.w * y + B.y);
    o.w = B.w;""") { rx1Slump() },
        EffectType.PEEKABOO_REACT to port("""
    o.xy = float2(A.x * x + A.y * y + B.x, A.z * x + A.w * y + B.y);
    if (B.z < 0.5) { if (y > B.w) o.z = 0.0; }
    else if (B.z < 1.5) { if (x < B.w) o.z = 0.0; }
    else if (B.z < 2.5) { if (x > B.w) o.z = 0.0; }
    else { if (y < B.w) o.z = 0.0; }""") { rx1Peek() },
        EffectType.CONFUSED_SPIN to port("""
    o.xy = float2(A.x * x + A.y * y + B.x + B.z * sin(T * (y * B.w + C.x)), A.z * x + A.w * y + B.y);
    o.w = C.y;""") { rx1Confused() },
        EffectType.CHILL_SWAY to port(POSE) { rx1Chill() },
        EffectType.GULP_BEAT to port("""
    float e = (y - B.w) * C.x; float g = exp(-e * e);
    float qx = C.y + (x - C.y) / (1.0 + B.z * g);
    o.xy = float2(A.x * qx + A.y * y + B.x, A.z * qx + A.w * y + B.y);
    o.w = C.z * g;""") { rx1Gulp() },
    )
}
