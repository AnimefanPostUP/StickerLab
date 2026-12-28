package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.color4
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** generated warp ports (GenFx11b, GenFx14b, GenFx14c, GenFxTransition); same Port format as GpuWarps */
object GpuWarpsGen {
    private const val TAUF = 6.2831855f

    val PORTS: Map<EffectType, Port> = mapOf(
        // A = (bubbles, base radius, n), amt = bulge
        EffectType.BOILING to Port("""
    if (amt <= 0.0) return o;
    for (int k = 0; k < 40; k++) {
        float fk = float(k);
        if (fk >= A.x) break;
        float a = T * ghash(fk, 1.0, 0.0); float dd = sqrt(ghash(fk, 2.0, 0.0)) * 0.45;
        float bx = (bnd.x + bnd.z) * 0.5 + cos(a) * dd * (bnd.z - bnd.x);
        float by = (bnd.y + bnd.w) * 0.5 + sin(a) * dd * (bnd.w - bnd.y);
        float q = fract(A.z * t + ghash(fk, 3.0, 0.0));
        float r = A.y * (0.4 + 0.6 * ghash(fk, 4.0, 0.0)) * (0.2 + 0.8 * smoothstep(0.0, 0.8, q));
        by += B.x * (0.5 - q);
        float dx = x - bx; float dy = y - by;
        if (abs(dx) > r || abs(dy) > r) continue;
        float d = sqrt(dx * dx + dy * dy); if (d >= r) continue;
        float st = amt * (q < 0.85 ? smoothstep(0.0, 0.3, q) : 1.0 - (q - 0.85) / 0.15);
        float qq = 1.0 - d / r; float push = sqrt(qq) * st * 0.75 * B.y;
        o.xy = float2(bx + dx * (1.0 - push), by + dy * (1.0 - push));
        float rim = smoothstep(0.0, 0.12, qq) * (1.0 - smoothstep(0.12, 0.3, qq));
        o.w = st * (0.35 * qq * (-(dx + dy) / r) + 0.25 * rim) * A.w;
        break;
    }""") { g ->
            val r0 = g.rad * (0.06f + g.p("size") * 0.2f)
            f4("A", g.i("count").coerceIn(0, 40).toFloat(), r0, g.n.toFloat(), g.p("light") * (if (g.i("way") == 1) -1f else 1f))
            f4("B", g.p("rise") * 0.4f * g.bounds.height(), if (g.i("way") == 1) -1f else 1f)
        },
        // A = (shift, strip width, strips, height), B = (bottom, left, on)
        EffectType.SHREDDER to Port("""
    if (B.z < 0.5) return o;
    o.y = y - A.x;
    if (y > B.x) {
        float below = y - B.x; float si = floor((x - B.y) / A.y);
        float xs = x - (si + 0.5 - A.z / 2.0) * A.y * B.w * clamp(below / (A.w * 0.5), 0.0, 1.0);
        xs += sin(below / (A.y * 2.0) + si) * A.y * C.x * clamp(below / A.w, 0.0, 1.0);
        o.x = xs;
        if (fract((xs - B.y) / A.y) > C.y) o.z = 0.0; else o.z = 1.0 - clamp(below / (A.w * 0.45), 0.0, 1.0);
        o.w = -0.12;
    }""") { g ->
            val f = g.rev.first; val gg = 1f - f; val hh = g.bounds.height()
            val sw = max(2f, g.bounds.width() / g.i("strips"))
            f4("A", gg * hh * 1.15f, sw, g.i("strips").toFloat(), hh)
            f4("B", g.bounds.bottom, g.bounds.left, b(f < 0.999f), 0.3f * g.p("spread"))
            f4("C", 0.15f * g.p("curl"), if (g.p("cut") == 0.12f) 0.88f else 1f - g.p("cut"))
        },
        // A = (tiles across, tile size, rows, order), B = (left, top, shown, max dist), on when B.z < 0.999
        EffectType.FLIP_TILES to Port("""
    if (B.z >= 0.999) return o;
    float ti = floor((x - B.x) / A.y); float tj = floor((y - B.y) / A.y);
    float dl;
    if (A.w < 0.5) dl = (ti + tj) / max(1.0, A.x + A.z - 2.0);
    else if (A.w < 1.5) dl = ghash(ti, tj, 3.0);
    else if (A.w < 2.5) { float ax = ti + 0.5 - A.x / 2.0; float ay = tj + 0.5 - A.z / 2.0; dl = clamp(sqrt(ax * ax + ay * ay) / B.w, 0.0, 1.0); }
    else if (A.w < 3.5) dl = clamp(tj / max(1.0, A.z - 1.0), 0.0, 1.0);
    else dl = clamp(ti / max(1.0, A.x - 1.0), 0.0, 1.0);
    float pr = clamp((B.z - dl * 0.5) / 0.5, 0.0, 1.0);
    float cs = cos((1.0 - pr) * PI);
    float tcx = B.x + (ti + 0.5) * A.y; float lx = x - tcx;
    if (cs < 0.02 || abs(lx) > A.y * 0.5 * cs) { o.z = 0.0; return o; }
    o.x = tcx + lx / cs;
    o.w = -(1.0 - cs) * 0.35;""") { g ->
            val f = g.rev.first
            val nx = g.i("tiles"); val ts = max(2f, g.bounds.width() / nx); val ny = max(1, (g.bounds.height() / ts + 0.999f).toInt())
            val maxd = sqrt((nx * nx + ny * ny).toFloat()) * 0.5f
            f4("A", nx.toFloat(), ts, ny.toFloat(), g.i("order").toFloat())
            f4("B", g.bounds.left, g.bounds.top, f, maxd)
        },
        // A = (dir x, dir y, half, width), B = (smear, pos, env)
        EffectType.SMUDGE to Port("""
    if (B.z <= 0.0) return o;
    float dx = x - (bnd.x + bnd.z) * 0.5; float dy = y - (bnd.y + bnd.w) * 0.5;
    float s = dx * A.x + dy * A.y; float pp = -dx * A.y + dy * A.x;
    pp -= C.x * sin(s * T / (A.z * 0.9));
    pp -= (clamp(floor(pp / (A.w * 2.2) + (B.w - 1.0) * 0.5 + 0.5), 0.0, B.w - 1.0) - (B.w - 1.0) * 0.5) * A.w * 2.2;
    if (abs(pp) >= A.w || s > B.y || s < -A.z) return o;
    float across = 1.0 - (pp / A.w) * (pp / A.w);
    float k = B.z * across * B.x * smoothstep(0.0, A.w * 0.5, B.y - s) * smoothstep(-A.z, -A.z + A.w, s);
    o.xy = float2(x - A.x * k, y - A.y * k); o.w = 0.05 * across * B.z;""") { g ->
            val a = Math.toRadians(g.p("angle").toDouble()); val ux = cos(a).toFloat(); val uy = sin(a).toFloat()
            val half = max(g.bounds.width(), g.bounds.height()) * 0.6f + 1f
            val wd = max(2f, (0.04f + g.p("size") * 0.2f) * g.u); val ln = max(2f, (0.03f + g.p("length") * 0.3f) * g.u)
            val q = g.fr(g.n * g.t); val env = g.sm(0f, 0.08f, q) * (1f - g.sm(0.82f, 1f, q)); val pos = g.lerp(-half, half, g.sm(0f, 0.75f, q))
            f4("A", ux, uy, half, wd)
            f4("B", ln, pos, env, g.i("fingers").toFloat())
            f4("C", g.p("wavy") * 0.12f * g.u)
        },
        // A = (dir x, dir y, half, drag), B = (streaks, blade, row scale)
        EffectType.SQUEEGEE to Port("""
    float dx = x - (bnd.x + bnd.z) * 0.5; float dy = y - (bnd.y + bnd.w) * 0.5;
    float pp = -dx * A.y + dy * A.x;
    float s = dx * A.x + dy * A.y - B.w * pp * pp;
    if (s > B.y) return o;
    float row = 1.0 - B.x + B.x * gnoise(0.5, pp / B.z, 3.0);
    float k = exp((s - B.y) / A.w) * row;
    float sr = mix(s, B.y, k * 0.85);
    o.xy = float2(x + A.x * (sr - s), y + A.y * (sr - s)); o.w = 0.06 * k;""") { g ->
            val a = Math.toRadians(g.p("angle").toDouble()); val ux = cos(a).toFloat(); val uy = sin(a).toFloat()
            val half = max(g.bounds.width(), g.bounds.height()) * 0.6f + 1f
            val dd = max(2f, (0.03f + g.p("length") * 0.25f) * g.u)
            val room = kotlin.math.abs(g.p("bend")) * half
            val blade = g.lerp(-half - dd * 0.2f - room, half + dd * 5f + room, g.fr(g.n * g.t))
            f4("A", ux, uy, half, dd)
            f4("B", g.p("streaks"), blade, max(2f, g.u * 0.01f * g.p("grain")), g.p("bend") / half)
        },
        // A = (run length, density, streak width, n)
        EffectType.RAIN_WASH to Port("""
    float col = floor(((B.x > 0.5 ? y : x) + B.z * sin((B.x > 0.5 ? x : y) * T / (u * 0.25))) / A.z);
    if (ghash(col, 1.0, 0.0) > A.y) return o;
    float k = ghash(col, 2.0, 0.0);
    float off = A.x * k * k * (0.55 + 0.45 * cos(T * (A.w * t + ghash(col, 3.0, 0.0))));
    if (B.x > 0.5) o.x -= off * B.y; else o.y -= off * B.y; o.w = 0.07 * k;""") { g ->
            f4("A", max(2f, (0.02f + g.p("length") * 0.2f) * g.u), g.p("dense"), max(1f, (0.002f + g.p("size") * 0.02f) * g.u), g.n.toFloat())
            f4("B", b(g.i("dir") > 1), if (g.i("dir") % 2 == 1) -1f else 1f, g.p("wavy") * g.u * 0.03f)
        },
        // A = (radius, step)
        EffectType.SCATTER_BLUR to Port("""
    float xi = floor(floor(x) / A.z); float yi = floor(floor(y) / A.z);
    o.x = x + (ghash(xi, yi, A.y * 2.0) - 0.5) * 2.0 * A.x * B.x;
    o.y = y + (ghash(xi, yi, A.y * 2.0 + 1.0) - 0.5) * 2.0 * A.x * B.y;""") { g ->
            f4("A", max(1f, g.amt * 0.025f * g.u), if (g.sp == 0) 0f else g.step(g.n).toFloat(), max(1, (g.p("grain") * 0.06f * g.u).toInt()).toFloat())
            f4("B", b(g.i("way") != 2), b(g.i("way") != 1))
        },
        // A = (line y, band height, offset, row height), B = (step)
        EffectType.SCAN_GLITCH to Port("""
    float s = B.y < 0.5 ? y : (B.y < 1.5 ? B.z - y : (B.y < 2.5 ? x : B.z - x));
    float d = s - A.x;
    if (d < -A.y || d > A.y * 5.0 * B.w) return o;
    float k = d < 0.0 ? 1.0 + d / A.y : exp(-d / (A.y * 1.5 * B.w));
    float j = (ghash(floor(s / A.w), B.x, 0.0) - 0.5) * 2.0;
    if (B.y < 1.5) o.x = x + j * A.z * k; else o.y = y + j * A.z * k; o.w = abs(d) < A.w * 1.5 ? C.x : 0.12 * k;""") { g ->
            val fl = g.frame; val bh = max(2f, (0.01f + g.p("size") * 0.08f) * g.u); val dir = g.i("dir")
            f4("A", g.scanAt(bh), bh, max(1f, g.amt * 0.06f * g.u), max(1f, g.u * 0.004f))
            f4("B", g.step(g.n * 16).toFloat(), dir.toFloat(), if (dir < 2) fl.top + fl.bottom else fl.left + fl.right, g.p("tail"))
            f4("C", g.p("line"))
        },
        // A = (band height, density, step, mirror x)
        EffectType.MIRROR_GLITCH to Port("""
    float b = floor((B.y > 0.5 ? x : y) / A.x);
    if (ghash(b, A.z, 5.0) > A.y) return o;
    if (ghash(b, A.z, 6.0) < B.x) o.x = B.y > 0.5 ? 2.0 * (b + 0.5) * A.x - x : 2.0 * A.w - x;
    else o.y = B.y > 0.5 ? bnd.y + bnd.w - y : 2.0 * (b + 0.5) * A.x - y;""") { g ->
            f4("A", max(2f, (0.02f + g.p("size") * 0.15f) * g.u), g.p("dense"), g.step(g.n).toFloat(), g.bounds.centerX())
            f4("B", when (g.i("flip")) { 1 -> 2f; 2 -> -1f; else -> 0.6f }, g.i("dir").toFloat())
        },
        // A = (cx, cy, big, twist), B = (ring period, n)
        EffectType.HYPNOTIZED to Port("""
    float dx = x - A.x; float dy = y - A.y; float d = length(float2(dx, dy));
    float c = 1.0 - clamp(d / A.z, 0.0, 1.0);
    float a = A.w * c * c;
    float ca = cos(a); float sa = sin(a);
    o.xy = float2(A.x + dx * ca - dy * sa, A.y + dx * sa + dy * ca);
    o.w = 0.12 * B.z * amt * sin(T * (d / B.x - 2.0 * B.y * t)) * c;""") { g ->
            val r = g.scr(); val big = max(1f, hypot(r.width(), r.height()) * 0.5f)
            f4("A", r.centerX(), r.centerY(), big, g.amt * 1.6f * sin(TAUF * g.n * g.t))
            f4("B", max(4f, (0.04f + g.p("size") * 0.15f) * big), g.n.toFloat(), g.p("glow"))
        },
        // A = (drip width, melted, height, top), B = (on)
        EffectType.MELT_AWAY to Port("""
    if (B.x < 0.5) return o;
    float i0 = floor(x / A.x); float fx0 = fract(x / A.x);
    float d0 = ghash(i0, 5.0, 0.0); float d1 = ghash(i0 + 1.0, 5.0, 0.0);
    float drip = mix(d0, d1, fx0 * fx0 * (3.0 - 2.0 * fx0));
    float off = A.y * A.z * (0.25 + 0.75 * drip);
    bool up = B.y > 0.5;
    o.y = up ? y + off : y - off;
    o.z = clamp(1.0 - A.y * 1.3 + (1.0 - clamp((up ? B.z - y : y - A.w) / A.z, 0.0, 1.0)) * 0.2, 0.0, 1.0);""") { g ->
            val f = g.rev.first
            f4("A", (0.02f + g.p("size") * 0.1f) * g.u, 1f - f, g.bounds.height() * 1.2f, g.bounds.top)
            f4("B", b(f < 0.999f), b(g.i("dir") == 1), g.bounds.bottom)
        },
        // A = (strip height, top, shown, step), B = (on, melted)
        EffectType.GLITCH_IN to Port("""
    if (B.x < 0.5) return o;
    bool down = B.z > 0.5;
    float b = floor(((down ? x : y) - A.y) / A.x);
    if (ghash(b, A.w, 1.0) > A.z * 1.25) { o.z = 0.0; return o; }
    float jump = (ghash(b, A.w, 2.0) - 0.5) * B.y * u * 0.5;
    if (down) o.y = y + jump; else o.x = x + jump;
    o.w = ghash(b, A.w, 3.0) < B.y * 0.5 ? 0.3 : 0.0;""") { g ->
            val f = g.rev.first
            val bands = g.i("bands")
            val down = g.i("dir") == 1
            f4("A", (if (down) g.bounds.width() else g.bounds.height()).coerceAtLeast(1f) / bands, if (down) g.bounds.left else g.bounds.top, f, g.step(g.sp.coerceAtLeast(1) * 24).toFloat())
            f4("B", b(f < 0.999f), 1f - f, b(down))
        },
    )
}
