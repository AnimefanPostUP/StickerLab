package com.subspace.stickerlab.anim

import android.graphics.RuntimeShader
import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.b
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectType
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * GPU ports of `ext/Distort4Fx.kt`: the shape crops as masks (body of `float mask(float x, float y)`,
 * see [GpuRecolors]) and the warps (body format of [GpuWarps]). Per-frame values are computed
 * here as the CPU computes them and passed in A, B and C.
 */
object GpuWarpsExt4 {
    private const val BOX = """
float d4Box(float dx, float dy, float hx, float hy, float cr) {
    float qx = abs(dx) - hx + cr; float qy = abs(dy) - hy + cr;
    return -(length(float2(max(qx, 0.0), max(qy, 0.0))) + min(max(qx, qy), 0.0) - cr);
}
"""

    private const val INV = "float inv(float v) { return C.z > 0.5 ? 1.0 - v : v; }\n"

    /** A mask port; S = the soft edge width in px (C.w), C.x = the turn (radians), C.y = the keyhole's slot width, C.z = the shape is cut out ([inv]). */
    private fun mk(body: String, set: RuntimeShader.(Gx) -> Unit) = Port("    float s = C.w;\n$body", GpuRecolorsMore.HELP + BOX + INV) { g ->
        set(this, g)
        f4("C", g.d4Turn(), g.p("slot"), b(g.i("invert") == 1), g.d4Soft())
    }

    val MASKS: Map<EffectType, Port> = mapOf(
        EffectType.SQUIRCLE_CROP to mk("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    return inv(sm(-s, s, d4Box(dx * B.x + dy * B.y, dy * B.x - dx * B.y, A.z, A.x, A.y)));""") { g ->
            val r = g.d4Size() * 0.9f; val c0 = g.p("corner"); val e = if (g.sp == 0) 0f else g.pulse()
            val hw = r * g.p("ratio"); val a = g.d4Turn()
            f4("A", r, min(r, hw) * (c0 + (1f - c0) * e), hw)
            f4("B", cos(a), sin(a))
        },
        EffectType.HEX_CROP to mk("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float px = dx * A.y - dy * A.z; float py = dx * A.z + dy * A.y;
    float q = (px == 0.0 && py == 0.0) ? 0.0 : atan(px, py) / A.w;
    float dist = length(float2(px, py)) * cos((q - floor(q + 0.5)) * A.w);
    return inv(sm(-s, s, A.x - dist));""") { g ->
            val ns = g.i("sides").coerceIn(3, 12); val a = -TAU / ns * g.sp * g.t - g.d4Turn()
            f4("A", g.d4Size() * cos(PIF / ns), cos(a), sin(a), TAU / ns)
        },
        EffectType.BURST_CROP to mk("""
    float dx = x - ctr.x; float dy = y - ctr.y; float d = length(float2(dx, dy));
    float ks = turnsOf(dy, dx) * A.y;
    float k = clamp(floor(ks), 0.0, A.y - 1.0); float f = ks - k;
    float k1 = k + 1.0 >= A.y ? 0.0 : k + 1.0;
    float l0 = A.x * (0.85 + A.w * ghash(k, 1.0 + A.z, 0.0)); float l1 = A.x * (0.85 + A.w * ghash(k1, 1.0 + A.z, 0.0));
    float vl = A.x * B.x;
    float rr = f < 0.5 ? l0 + (vl - l0) * f * 2.0 : vl + (l1 - vl) * (f - 0.5) * 2.0;
    return inv(sm(-s, s, (rr - d) * 0.8));""") { g ->
            val st = if (g.sp == 0) 0 else g.step(g.sp * 4)
            f4("A", g.d4Size(), g.i("spikes").coerceIn(3, 64).toFloat(), st.toFloat(), g.p("rough"))
            f4("B", g.p("inner"))
        },
        EffectType.TICKET_CROP to mk("""
    float dx = x - B.x; float dy = y - B.y;
    float d = d4Box(dx, dy, A.x, A.y, A.w);
    float ex = abs(dx) - A.x; float fy = abs(dy) - A.y;
    for (int k = 0; k < 4; k++) {
        if (float(k) < B.z) {
            float ny = -A.y + (float(k) + 0.5) * (2.0 * A.y / B.z);
            if (B.w < 0.5 || B.w > 1.5) d = min(d, length(float2(ex, dy - ny)) - A.z);
            float fx = dx + A.x - (float(k) + 0.5) * (2.0 * A.x / B.z);
            if (B.w > 0.5) d = min(d, length(float2(fx, fy)) - A.z);
        }
    }
    return inv(sm(-s, s, d));""") { g ->
            val hw = g.bounds.width() * 0.5f * (0.5f + 0.5f * g.p("size")); val hh = g.bounds.height() * 0.5f * (0.5f + 0.5f * g.p("size"))
            val nn = g.i("notches").coerceIn(1, 4)
            f4("A", hw, hh, g.p("notch") * min(hw, hh) * 0.6f / nn.toFloat().pow(0.5f), g.p("corner") * min(hw, hh))
            f4("B", g.bounds.centerX(), g.bounds.centerY(), nn.toFloat(), g.i("at").toFloat())
        },
        EffectType.BLOB_MORPH_CROP to mk("""
    float dx = x - ctr.x; float dy = y - ctr.y; float d = length(float2(dx, dy));
    float th = atan(dy, dx) - A.z;
    float rr = A.x * (1.0 + A.y * (0.5 * sin(2.0 * th + B.x) + 0.3 * sin(3.0 * th + B.y) + A.w * sin(5.0 * th + B.z)));
    return inv(sm(-s, s, (rr - d) * 0.8));""") { g ->
            val a = TAU * g.sp * g.t
            f4("A", g.d4Size(), g.amt * 0.3f, g.i("spin") * a, g.p("small"))
            f4("B", a + g.hash(1, 9) * TAU, -a + g.hash(2, 9) * TAU, 2f * a + g.hash(3, 9) * TAU)
        },
        EffectType.APERTURE_CROP to mk("""
    float dx = x - ctr.x; float dy = y - ctr.y; float d = length(float2(dx, dy));
    float a = atan(dy, dx) - A.w;
    float ang = (fract(a / A.z) - 0.5) * A.z;
    return inv(sm(-s, s, A.y - d * cos(ang)));""") { g ->
            val nb = g.i("blades").coerceIn(3, 16)
            val shut = g.p("closed"); val open = shut + (1f - shut) * (if (g.sp == 0) 1f else 0.5f + 0.5f * cos(TAU * g.sp * g.t))
            val rr = g.d4Size() * open
            f4("A", rr, rr * cos(PIF / nb), TAU / nb, (1f - open) * g.p("twist") + g.d4Turn())
        },
        EffectType.KEYHOLE_SHADOW to mk("""
    float2 q = float2(x, y) - A.xy;
    float dx = q.x * cos(C.x) + q.y * sin(C.x); float qy = A.y - q.x * sin(C.x) + q.y * cos(C.x); float ey = qy - A.z;
    float dc = A.w - length(float2(dx, ey));
    float hw = B.z * (0.14 + 0.2 * (qy - B.x) / (0.7 * B.z)) * C.y;
    float dt = min(min(qy - B.x, B.y - qy), (hw - abs(dx)) * 0.98);
    return B.w + (1.0 - B.w) * sm(-s, s, max(dc, dt));""") { g ->
            val sz = g.d4Size()
            val kx = g.cx + 0.25f * g.rad * g.p("path") * sin(TAU * g.sp * g.t); val ky = g.cy + 0.1f * g.rad * g.p("path") * sin(TAU * 2 * g.sp * g.t)
            f4("A", kx, ky, ky - 0.25f * sz, 0.36f * sz)
            f4("B", ky - 0.1f * sz, ky + 0.6f * sz, sz, g.p("outside"))
        },
    )

    val PORTS: Map<EffectType, Port> = mapOf(
        EffectType.BARBER_TWIST to Port("""
    float xn = (x - A.y) / A.z;
    if (abs(xn) < 1.0) {
        float uu = asin(xn) / (PI * 0.5);
        o.x = A.y + A.z * (xn + amt * (uu - xn));
        float ph = T * (A.w * ((uu + 1.0) * 0.5 + (y - bnd.y) / A.x * B.y) - sp * t);
        o.y = y + B.x * sin(ph);
        o.w = amt * (0.12 * sin(ph) - 0.25 * xn * xn);
    }""") { g ->
            val bw = g.bounds.width().coerceAtLeast(1f)
            f4("A", bw, g.bounds.centerX(), bw * 0.5f, g.i("stripes").coerceAtLeast(1).toFloat())
            f4("B", g.amt * 0.04f * g.u, g.p("slope"))
        },
        EffectType.GRAVITY_WELL to Port("""
    float dx = x - A.x; float dy = y - A.y;
    float gw = exp(-(dx * dx + dy * dy) / (A.z * A.z));
    float f = 1.0 + A.w * gw;
    o.xy = float2(A.x + dx * f, A.y + dy * f);
    o.w = -0.3 * amt * gw;""") { g ->
            val at = TAU * g.sp * g.t; val route = g.i("route"); val pk = g.p("path")
            f4("A", g.cx + 0.35f * g.rad * pk * roamX(route, at), g.cy + 0.35f * g.rad * pk * roamY(route, at),
                ((0.2f + 0.6f * g.p("size")) * g.rad).coerceAtLeast(2f), g.amt * 1.5f)
        },
        EffectType.REPEL_FIELD to Port("""
    float dx = x - A.x; float dy = y - A.y; float r = shapeLen(dx, dy, B.x);
    float gw = exp(-r * r / (A.z * A.z));
    float rs = r - A.w * gw;
    if (rs <= 0.0 || r < 0.01) o.z = 0.0;
    else { o.xy = float2(A.x + dx * rs / r, A.y + dy * rs / r); o.w = 0.15 * amt * gw; }""") { g ->
            val a = TAU * g.sp * g.t; val route = g.i("route"); val pk = g.p("path")
            val rf = ((0.2f + 0.6f * g.p("size")) * g.rad).coerceAtLeast(2f)
            f4("A", g.cx + 0.4f * g.rad * pk * roamX(route, a), g.cy + 0.3f * g.rad * pk * roamY(route, a), rf, g.amt * 0.7f * rf)
            f4("B", g.i("shape").toFloat())
        },
        EffectType.TUG_OF_WAR to Port("""
    bool vert = B.z > 0.5;
    float pa = vert ? y : x; float pb = vert ? x : y;
    float an = (pa - A.x) / A.z;
    float sa = pa + smoothstep(0.0, 1.0, -an) * B.x * A.w - smoothstep(0.0, 1.0, an) * B.y * A.w;
    float sb = A.y + (pb - A.y) * (1.0 + B.w * (1.0 - min(abs(an), 1.0)));
    o.xy = vert ? float2(sb, sa) : float2(sa, sb);""") { g ->
            val vert = g.i("axis") == 1
            val ca = if (vert) g.bounds.centerY() else g.bounds.centerX(); val cb = if (vert) g.bounds.centerX() else g.bounds.centerY()
            val ha = ((if (vert) g.bounds.height() else g.bounds.width()) * 0.5f).coerceAtLeast(1f)
            val lp = 0.5f + 0.5f * sin(TAU * g.sp * g.t); val rp = 0.5f + 0.5f * sin(TAU * g.sp * g.t + d4Tug(g.i("timing")))
            f4("A", ca, cb, ha, g.amt * 0.3f * ha)
            f4("B", lp, rp, b(vert), 0.3f * g.p("thin") * g.amt * (lp + rp) * 0.5f)
        },
        EffectType.CINCH_WAIST to Port("""
    float yn = (y - ctr.y) / A.x;
    float g0 = exp(-yn * yn);
    float sc = max(0.2, 1.0 - A.y * g0 + 0.5 * A.y * (exp(-(yn - 1.6) * (yn - 1.6)) + exp(-(yn + 1.6) * (yn + 1.6))));
    o.x = ctr.x + (x - ctr.x) / sc;
    o.w = -0.15 * A.y * g0;""") { g ->
            f4("A", ((0.15f + 0.6f * g.p("size")) * g.rad).coerceAtLeast(2f), g.amt * 0.45f * g.pulse() * (if (g.i("flip") == 1) -1f else 1f))
        },
        EffectType.VERTIGO_WARP to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = shapeLen(dx, dy, A.z);
    if (r > 0.01 && r < A.x) {
        float q = r / A.x; float rs = A.x * pow(q, 1.0 + A.y);
        o.xy = ctr + float2(dx, dy) * rs / r;
        o.w = -0.12 * abs(A.y) * q * q;
    }""") { g ->
            f4("A", g.rad * 1.3f * g.p("reach"), (g.amt * 0.8f * sin(TAU * g.sp * g.t)).coerceIn(-0.6f, 0.9f), g.i("shape").toFloat())
        },
        EffectType.BREATHING_GRID to Port("""
    float gx = (x - ctr.x) / A.x + 0.5; float gy = (y - ctr.y) / A.x + 0.5;
    float ix = floor(gx); float iy = floor(gy);
    float lx = (gx - ix) * 2.0 - 1.0; float ly = (gy - iy) * 2.0 - 1.0;
    float kk = (A.z > 0.5 && mod(ix + iy, 2.0) > 0.5) ? -A.y : A.y;
    float wx = cos(PI * 0.5 * lx); float wy = cos(PI * 0.5 * ly);
    float h = A.x * 0.5;
    o.x = x - kk * 0.3 * h * sin(PI * lx) * wy;
    o.y = y - kk * 0.3 * h * sin(PI * ly) * wx;
    o.w = 0.2 * kk * wx * wy;""") { g ->
            f4("A", ((0.15f + 0.5f * g.p("size")) * g.rad).coerceAtLeast(4f),
                g.amt * 0.9f * (if (g.sp == 0) 1f else sin(TAU * g.sp * g.t)), b(g.i("alt") == 1))
        },
        EffectType.INSIDE_OUT to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = shapeLen(dx, dy, A.z);
    if (r < 0.5) o.z = 0.0;
    else {
        float rs = (1.0 - A.y) * r + A.y * A.x * A.x / r;
        o.xy = turn(dx * rs / r, dy * rs / r, A.w);
        o.w = -0.2 * A.y * exp(-r * r / (A.x * A.x));
        o.z = 1.0 - min(1.0, 2.0 * A.y) * smoothstep(1.3 * A.x, 2.0 * A.x, r);
    }""") { g ->
            val e = g.amt * g.pulse()
            f4("A", ((0.3f + 0.7f * g.p("size")) * g.rad).coerceAtLeast(2f), e, g.i("shape").toFloat(), Math.toRadians(g.p("twist").toDouble()).toFloat() * e)
        },
        EffectType.POLAR_SLIDE to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = shapeLen(dx, dy, A.z);
    float ph = T * (r / A.x - A.w * sp * t);
    o.xy = turn(dx, dy, A.y * sin(ph));
    o.w = 0.1 * amt * cos(ph);""") { g ->
            f4("A", ((0.1f + 0.6f * g.p("size")) * g.rad).coerceAtLeast(2f), g.amt * 0.6f, g.i("shape").toFloat(), if (g.i("dir") == 1) -1f else 1f)
        },
        EffectType.TINY_PLANET_SPIN to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y; float r = length(float2(dx, dy));
    float uu = fract((turnsOf(dy, dx) + A.w) * B.x); if (B.y > 0.5) uu = 1.0 - abs(2.0 * uu - 1.0);
    float px = bnd.x + uu * A.x; float py = B.z > 0.5 ? bnd.y + r / A.z * A.y : bnd.w - r / A.z * A.y;
    o.xy = float2(x + (px - x) * amt, y + (py - y) * amt);""") { g ->
            f4("A", g.bounds.width().coerceAtLeast(1f), g.bounds.height().coerceAtLeast(1f),
                ((0.6f + 0.8f * g.p("size")) * g.rad).coerceAtLeast(2f), g.sp * g.t + g.p("angle") / 360f)
            f4("B", g.i("repeat").coerceAtLeast(1).toFloat(), b(g.i("mirror") == 1), b(g.i("inv") == 1))
        },
        EffectType.SQUARE_CIRCLE_WARP to Port("""
    float nx = (x - ctr.x) / A.x; float ny = (y - ctr.y) / A.y;
    float m = max(abs(nx), abs(ny));
    if (m > 0.0001) {
        float f = 1.0 + (goalLen(nx, ny, A.w) / m - 1.0) * A.z;
        o.xy = ctr + float2(x - ctr.x, y - ctr.y) * f;
    }""") { g ->
            f4("A", (g.bounds.width() * 0.5f).coerceAtLeast(1f), (g.bounds.height() * 0.5f).coerceAtLeast(1f), g.amt * g.cl(g.pulse() / (1f - g.p("hold"))), g.i("to").toFloat())
        },
        EffectType.LIQUIFY_BRUSH to Port("""
    float2 e0 = float2(x, y) - A.xy; float2 e1 = float2(x, y) - B.xy;
    float f0 = exp(-dot(e0, e0) * C.x); float f1 = exp(-dot(e1, e1) * C.x);
    o.xy = float2(x, y) - A.zw * f0 - B.zw * f1;""") { g ->
            val q = d4Brush(g)
            f4("A", q[0], q[1], q[2], q[3])
            f4("B", q[4], q[5], q[6], q[7])
            f4("C", q[8])
        },
        EffectType.MARIONETTE_WARP to Port("""
    float bw = max(bnd.z - bnd.x, 1.0); float bh = bnd.w - bnd.y;
    float inv = 1.0 / (B.w * B.w);
    float dy = 0.0;
    for (int k = 0; k < 6; k++) {
        float fk = float(k);
        if (fk < B.z) {
            float hk = k == 0 ? A.x : (k == 1 ? A.y : (k == 2 ? A.z : (k == 3 ? A.w : (k == 4 ? B.x : B.y))));
            float ex = x - (bnd.x + (fk + 0.5) / B.z * bw);
            float ey = y - (bnd.y + bh * (C.x + (mod(fk, 2.0) > 0.5 ? 0.2 : 0.0)));
            dy += hk * exp(-(ex * ex + ey * ey) * inv);
        }
    }
    o.y = y + dy; o.x = x + dy * C.y;""") { g ->
            val ns = g.i("strings").coerceIn(1, 6)
            val bw = g.bounds.width().coerceAtLeast(1f)
            val hs = FloatArray(6)
            for (k in 0 until ns) {
                val kk = 1 + (g.hash(k, 4) * 2f).toInt().coerceAtMost(1)
                hs[k] = g.amt * 0.15f * g.u * sin(TAU * (kk * g.sp * g.t + g.hash(k, 3)))
            }
            f4("A", hs[0], hs[1], hs[2], hs[3])
            f4("B", hs[4], hs[5], ns.toFloat(), (bw / ns * 0.8f * g.p("reach")).coerceAtLeast(2f))
            f4("C", g.p("height"), g.p("aside"))
        },
        EffectType.SOFT_BODY_WOBBLE to Port("""
    float dx = x - ctr.x; float dy = y - ctr.y;
    float rn = min(length(float2(dx, dy)) / rad, 2.0);
    float tau = t - A.y * rn;
    float sx = 1.0 + A.z * cos(T * sp * tau);
    o.x = ctr.x + dx / sx;
    o.y = y + A.x * abs(sin(PI * sp * tau));""") { g ->
            f4("A", g.amt * 0.25f * g.rad, g.p("lag") * 0.25f, g.amt * 0.12f * g.p("squash"))
        },
        EffectType.GUMMY_CORNERS to Port("""
    float inv = B.x;
    float2 p = float2(x, y);
    float2 c0 = p - bnd.xy; float2 c1 = p - bnd.zy; float2 c2 = p - bnd.zw; float2 c3 = p - bnd.xw;
    float w0 = exp(-dot(c0, c0) * inv) * A.x;
    float w1 = exp(-dot(c1, c1) * inv) * A.y;
    float w2 = exp(-dot(c2, c2) * inv) * A.z;
    float w3 = exp(-dot(c3, c3) * inv) * A.w;
    o.x = x - B.y * (-w0 + w1 + w2 - w3);
    o.y = y - B.z * (-w0 - w1 + w2 + w3);""") { g ->
            val bw = g.bounds.width().coerceAtLeast(1f); val bh = g.bounds.height().coerceAtLeast(1f)
            val sg = ((0.2f + 0.6f * g.p("size")) * min(bw, bh) * 0.5f).coerceAtLeast(2f)
            val ll = g.amt * 0.35f * min(bw, bh); val turn = g.i("order") == 1
            val dl = sqrt(bw * bw + bh * bh)
            val q = g.sp * g.t; val which = g.i("corners"); val sn = g.p("snap")
            f4("A", d4Gum(g.fr(q), sn) * ll * d4Corner(which, 0), d4Gum(g.fr(q + if (turn) 0.25f else 0f), sn) * ll * d4Corner(which, 1),
                d4Gum(g.fr(q + if (turn) 0.5f else 0f), sn) * ll * d4Corner(which, 2), d4Gum(g.fr(q + if (turn) 0.75f else 0f), sn) * ll * d4Corner(which, 3))
            f4("B", 1f / (sg * sg), bw / dl, bh / dl)
        },
        EffectType.SCANLINE_SHEAR_BURST to Port("""
    float gy = (y - bnd.y) / A.x; float bi = floor(gy);
    if (ghash(bi, A.z, 3.0) < B.x) {
        float dir = ghash(bi, A.z, 5.0) * 2.0 - 1.0;
        o.x = x + A.y * (dir + B.y * (gy - bi - 0.5) * (dir < 0.0 ? -1.0 : 1.0));
        o.w = 0.12 * A.w * amt;
    }""") { g ->
            val nb = g.sp.coerceAtLeast(1) * 3; val fq = g.fr(g.t * nb)
            val env = g.sm(0f, 0.1f, fq) * (1f - g.sm(0.3f, 0.45f, fq))
            f4("A", ((0.03f + 0.2f * g.p("size")) * g.u).coerceAtLeast(2f), g.amt * 0.2f * g.u * env, g.step(nb).toFloat(), env)
            f4("B", g.p("lines"), 1.2f * g.p("skew"))
        },
    )
}
