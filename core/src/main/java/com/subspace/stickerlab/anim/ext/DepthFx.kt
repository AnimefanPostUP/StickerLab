package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// The depth effects (see DepthFxKit.kt): focus and haze, light, looks, movement. Everything that
// moves goes through a whole number of cycles per loop.

private fun GenReg.focus(def: Float = 0.5f, key: String = "focus", label: String = "Focus distance") = f(key, label, 0f, 1f, def, TrackHint.WIDTH)
private fun GenReg.sharp(def: Float = 0.1f) = f("range", "Sharp range", 0f, 1f, def, TrackHint.WIDTH)
private fun GenReg.cycles(label: String, def: Int = 1, max: Int = 6, min: Int = 0) = speed(label, min, max, def)
private fun GenReg.blurs() = ch("side", "Blurs", 0, "Both sides", "Only what is behind", "Only what is in front")
private fun GenReg.discs(hex: Boolean = false) = if (hex) ch("shape", "Disc shape", 0, "Six-sided", "Round") else ch("shape", "Disc shape", 0, "Round", "Six-sided")
private fun GenReg.bright() = f("hi", "Bright spots stand out", 0f, 1f, 0f)
private fun GenReg.oval() = f("oval", "Oval discs", 0f, 0.8f, 0f, TrackHint.WIDTH)
private fun GenReg.twoColors(label: String = "Second color far away") = b("two", label, false)
private fun GenReg.turnedBy(label: String = "Turned", def: Float = 0f) = ang("turn", label, def)
private const val GOLD = 2.3999632f

// ---- blur by depth (shared by Depth of field, Focus pull, Bokeh, Miniature) ----------------------

/** A = focus, sharp half width, radius, highlights; B.x = six-sided, B.z = which side blurs, B.w = how much narrower the discs are. */
private const val DOF = """
    float R = A.z;
    float cc = R * clamp((defoc(d, A.x, B.z) - A.y) / 0.25, 0.0, 1.0);
    float4 sum = s; float w = 1.0;
    for (int i = 1; i <= 44; i++) {
        float f = float(i);
        float rad = R * sqrt(f / 44.0); float an = f * 2.3999632;
        float rr = B.x > 0.5 ? rad * 0.8660254 / cos(mod(an, 1.0471976) - 0.5235988) : rad;
        float2 q = p + rr * float2(cos(an) * (1.0 - B.w), sin(an));
        float tz = zz(q);
        float tc = R * clamp((defoc(tz, A.x, B.z) - A.y) / 0.25, 0.0, 1.0);
        if (tz > d) tc = min(tc, cc);
        float k = clamp(tc - rad + 1.0, 0.0, 1.0);
        if (k <= 0.0) continue;
        float4 v = S(q);
        if (A.w > 0.0) k *= 1.0 + A.w * 10.0 * sm(0.55, 1.0, lum(v.rgb));
        sum += v * k; w += k;
    }
    float4 o = sum / w;
"""

private fun Dz.dof() {
    val rr0 = a[2]; val side = b[2].toInt(); val slim = 1f - b[3]
    fun coc(v: Float) = rr0 * cl(((when (side) { 0 -> abs(v - a[0]); 1 -> v - a[0]; else -> a[0] - v }) - a[1]) / 0.25f)
    val cc = coc(d)
    var wr = r; var wg = gr; var wb = bl; var wa = al; var w = 1f
    for (i in 1..44) {
        val rad = rr0 * SPIRAL[i * 3]
        val rr = if (b[0] > 0.5f) rad * SPIRAL6[i] else rad
        val qx = x + rr * slim * SPIRAL[i * 3 + 1]; val qy = y + rr * SPIRAL[i * 3 + 2]
        val tz = zz(qx, qy)
        var tc = coc(tz)
        if (tz > d) tc = min(tc, cc)
        var k = cl(tc - rad + 1f)
        if (k <= 0f) continue
        smp(qx, qy)
        if (a[3] > 0f) k *= 1f + a[3] * 10f * sm(0.55f, 1f, 0.299f * sr + 0.587f * sg + 0.114f * sb)
        wr += sr * k; wg += sg * k; wb += sb * k; wa += sa * k; w += k
    }
    r = wr / w; gr = wg / w; bl = wb / w; al = wa / w
}

/** How far out the 44 taps are and their directions. */
private val SPIRAL = FloatArray(45 * 3) { val i = it / 3; when (it % 3) { 0 -> sqrt(i / 44f); 1 -> cos(i * GOLD); else -> sin(i * GOLD) } }
private val SPIRAL6 = FloatArray(45) { i -> val an = i * GOLD; 0.8660254f / cos(an % 1.0471976f - 0.5235988f) }

private fun Gx.radius(k: Float = 0.06f) = p("size").let { (0.1f + 0.9f * it) * k * 2f * u }

internal fun DepthReg.depthFocus() {
    fx(
        EffectType.DEPTH_FIELD, "Depth of field", "Sharp at the focus distance, blurred nearer and further away, like a camera lens.",
        listOf(s.focus(0.38f), s.sharp(0.1f), s.size("Blur", 0.4f), s.blurs(), s.discs(), s.bright()), clip = false,
        plan = { pl -> pl.a(p("focus"), p("range") * 0.3f, radius(), p("hi")); pl.b(i("shape").toFloat(), 0f, i("side").toFloat()); true },
        agsl = "$DOF    return o;",
    ) { dof() }
    fx(
        EffectType.DEPTH_FOCUS_PULL, "Focus pull", "The focus moves between two distances and back: first the front is sharp, then the back.",
        listOf(s.focus(0.25f, "from", "First focus"), s.focus(0.85f, "to", "Second focus"), s.sharp(0.1f), s.size("Blur", 0.45f), s.cycles("Pulls / loop", min = 1), s.hold(0.4f), s.discs(), s.bright(), s.oval()), clip = false,
        plan = { pl ->
            val h = p("hold") * 0.48f
            pl.a(lerp(p("from"), p("to"), sm(h, 1f - h, pulse(n))), p("range") * 0.3f, radius(), p("hi")); pl.b(i("shape").toFloat(), 0f, 0f, p("oval")); true
        },
        agsl = "$DOF    return o;",
    ) { dof() }
    fx(
        EffectType.DEPTH_BOKEH, "Bokeh lights", "Out-of-focus lights open into six-sided discs; the focus breathes.",
        listOf(s.focus(0.3f), s.sharp(0.1f), s.size("Disc size", 0.6f), s.amount("Bright discs", 0.7f), s.cycles("Breaths / loop"), s.discs(hex = true), s.blurs(), s.oval()), clip = false,
        plan = { pl -> pl.a(p("focus"), p("range") * 0.3f, radius(0.07f) * (if (sp == 0) 1f else 0.7f + 0.3f * pulse()), amt); pl.b(1f - i("shape"), 0f, i("side").toFloat(), p("oval")); true },
        agsl = "$DOF    return o;",
    ) { dof() }
    fx(
        EffectType.DEPTH_MINIATURE, "Miniature", "A thin sharp slice and strong colors: the scene looks like a small model.",
        listOf(s.focus(0.35f), s.sharp(0.05f), s.size("Blur", 0.55f), s.amount("Toy colors", 0.7f), s.blurs(), s.bright()), clip = false,
        plan = { pl -> pl.a(p("focus"), p("range") * 0.2f, radius(), p("hi")); pl.b(0f, amt, i("side").toFloat()); true },
        agsl = """$DOF
    float l = lum(o.rgb);
    float3 cc3 = l + (o.rgb - l) * (1.0 + B.y * 0.8);
    cc3 = mix(cc3, cc3 * cc3 * (3.0 * o.a - 2.0 * cc3) / max(o.a * o.a, 0.001), B.y * 0.5);
    return float4(clamp(cc3, float3(0.0), float3(o.a)), o.a);""",
    ) {
        dof()
        val l = 0.299f * r + 0.587f * gr + 0.114f * bl; val k = 1f + b[1] * 0.8f
        fun ch(v0: Float): Float { val v = l + (v0 - l) * k; return lerp(v, v * v * (3f * al - 2f * v) / max(al * al, 0.001f), b[1] * 0.5f).coerceIn(0f, al) }
        r = ch(r); gr = ch(gr); bl = ch(bl)
    }
    fx(
        EffectType.DEPTH_FOG, "Distance fog", "The further away, the more it disappears in fog. Turn off \"Clip\" to fill the empty parts too.",
        listOf(s.amount("Thickness", 0.75f), s.f("start", "Starts at", 0f, 1f, 0.2f, TrackHint.WIDTH), s.f("dens", "Closes in", 0f, 1f, 0.4f), s.cycles("Breaths / loop"), s.twoColors(), s.f("low", "Stays low", 0f, 1f, 0f, TrackHint.HEIGHT)),
        listOf(s.col("color", "Fog", 0xFFC9D6E8), s.col("color2", "Fog far away", 0xFFF2B48C)),
        plan = { pl -> pl.a(p("start"), 0.8f + p("dens") * 9f, amt * (if (sp == 0) 1f else 0.8f + 0.2f * pulse())); pl.b(p("two"), p("low"), frame.top, frame.height()); pl.c1 = col("color"); pl.c2 = col("color2"); amt > 0f },
        agsl = """
    float low = 1.0 - B.y * (1.0 - sm(0.15, 0.85, (p.y - B.z) / B.w));
    return cover(s, mix(c1.rgb, c2.rgb, B.x * sm(A.x, 1.01, d)), A.z * (1.0 - exp(-A.y * max(0.0, d - A.x))) * low);""",
    ) {
        val low = 1f - b[1] * (1f - sm(0.15f, 0.85f, (y - b[2]) / b[3]))
        cover(mixed(b[0] * sm(a[0], 1.01f, d)), a[2] * (1f - exp(-a[1] * max(0f, d - a[0]))) * low)
    }
    fx(
        EffectType.DEPTH_FOG_ROLL, "Rolling fog", "Banks of fog drift between the layers, thicker further away.",
        listOf(s.amount("Thickness", 0.85f), s.size("Bank size", 0.5f), s.f("start", "Starts at", 0f, 1f, 0.15f, TrackHint.WIDTH), s.cycles("Drifts / loop"), s.seed(), s.twoColors(), s.f("gaps", "Gaps", -1f, 1f, 0f)),
        listOf(s.col("color", "Fog", 0xFFDDE6F2), s.col("color2", "Fog far away", 0xFF9C8FD0)),
        plan = { pl -> pl.a(p("start"), 5f, amt, (0.08f + p("size") * 0.4f) * u); pl.b(0.9f * cos(TAU * sp * t), 0.9f * sin(TAU * sp * t), p("two"), p("gaps") * 0.2f); pl.c1 = col("color"); pl.c2 = col("color2"); amt > 0f },
        agsl = """
    float2 q = (p - ctr) / A.w;
    float v = gfbm(q.x + B.x + d * 3.0, q.y * 1.6 + B.y, 3.0);
    return cover(s, mix(c1.rgb, c2.rgb, B.z * sm(A.x, 1.01, d)), A.z * (1.0 - exp(-A.y * max(0.0, d - A.x))) * sm(0.2 + B.w, 0.62 + B.w, v));""",
    ) {
        val qx = (x - g.cx) / a[3]; val qy = (y - g.cy) / a[3]
        cover(mixed(b[2] * sm(a[0], 1.01f, d)), a[2] * (1f - exp(-a[1] * max(0f, d - a[0]))) * sm(0.2f + b[3], 0.62f + b[3], g.fbm(qx + b[0] + d * 3f, qy * 1.6f + b[1], 3)))
    }
    fx(
        EffectType.DEPTH_GROUND_MIST, "Ground mist", "Mist lies on the ground and climbs higher in the distance.",
        listOf(s.amount("Thickness", 0.85f), s.f("height", "Height", 0f, 1f, 0.45f, TrackHint.HEIGHT), s.size("Wisps", 0.4f), s.cycles("Drifts / loop"), s.seed(), s.ch("side", "Lies at", 0, "The bottom", "The top", "The left", "The right"), s.f("edge", "Soft edge", 0.02f, 1f, 0.35f, TrackHint.SOFTNESS), s.twoColors()),
        listOf(s.col("color", "Mist", 0xFFE6EEF5), s.col("color2", "Mist far away", 0xFFB9A6E0)),
        plan = { pl ->
            pl.a(frame.top, frame.height(), amt, (0.06f + p("size") * 0.35f) * u)
            pl.b(0.8f * cos(TAU * sp * t), 0.8f * sin(TAU * sp * t), p("height"), p("edge")); pl.c(i("side").toFloat(), frame.left, frame.width(), p("two")); pl.c2 = col("color2"); pl.c1 = col("color"); amt > 0f
        },
        agsl = """
    float2 q = (p - ctr) / A.w;
    float v = gfbm(q.x * 0.6 + B.x, q.y * 1.8 + B.y, 5.0) - 0.5;
    float up = 1.0 - (p.y - A.x) / A.y;
    if (C.x > 2.5) up = (p.x - C.y) / C.z; else if (C.x > 1.5) up = 1.0 - (p.x - C.y) / C.z; else if (C.x > 0.5) up = 1.0 - up;
    float top = B.z * (0.35 + 1.1 * d) + v * 0.35;
    return cover(s, mix(c1.rgb, c2.rgb, C.w * d), A.z * sm(top, top - B.w, up) * (0.3 + 0.7 * d));""",
    ) {
        val qx = (x - g.cx) / a[3]; val qy = (y - g.cy) / a[3]
        val v = g.fbm(qx * 0.6f + b[0], qy * 1.8f + b[1], 5) - 0.5f
        val up = when (c[0].toInt()) { 0 -> 1f - (y - a[0]) / a[1]; 1 -> (y - a[0]) / a[1]; 2 -> 1f - (x - c[1]) / c[2]; else -> (x - c[1]) / c[2] }
        val top = b[2] * (0.35f + 1.1f * d) + v * 0.35f
        cover(mixed(c[3] * d), a[2] * sm(top, top - b[3], up) * (0.3f + 0.7f * d))
    }
    fx(
        EffectType.DEPTH_UNDERWATER, "Deep water", "Water swallows the red first, then everything; light ripples over what is near.",
        listOf(s.amount("Murky", 0.7f), s.f("light", "Light ripples", 0f, 1f, 0.5f), s.size("Ripple size", 0.4f), s.cycles("Ripples / loop"), s.f("clear", "Clear up to", 0f, 1f, 0f, TrackHint.WIDTH), s.f("thin", "Fine ripples", 1f, 20f, 7f)),
        listOf(s.col("color", "Water", 0xFF0B5C8A), s.col("glow", "Light", 0xFFBFF6FF)),
        plan = { pl -> pl.a(amt * 3.2f, p("light"), TAU / ((0.08f + p("size") * 0.25f) * u), TAU * sp * t); pl.b(p("clear"), p("thin")); pl.c1 = col("color"); pl.c2 = col("glow"); true },
        agsl = """
    float k = A.x * max(0.0, d - B.x);
    float3 o = s.rgb * float3(exp(-1.6 * k), exp(-0.5 * k), exp(-0.3 * k));
    float4 v = tint(float4(o, s.a), c1.rgb, 1.0 - exp(-0.8 * k));
    float2 q = (p - ctr) * A.z;
    float n1 = sin(q.x + 1.6 * sin(q.y * 0.7 + A.w)); float n2 = sin(q.y * 1.1 + 1.7 * sin(q.x * 0.6 - A.w));
    float line = pow(max(0.0, 1.0 - abs(n1 + n2) * 0.5), B.y);
    return float4(min(float3(v.a), v.rgb + c2.rgb * v.a * line * A.y * (1.0 - d)), v.a);""",
    ) {
        val k = a[0] * max(0f, d - b[0])
        r *= exp(-1.6f * k); gr *= exp(-0.5f * k); bl *= exp(-0.3f * k)
        tint(c1, 1f - exp(-0.8f * k))
        val qx = (x - g.cx) * a[2]; val qy = (y - g.cy) * a[2]
        val n1 = sin(qx + 1.6f * sin(qy * 0.7f + a[3])); val n2 = sin(qy * 1.1f + 1.7f * sin(qx * 0.6f - a[3]))
        val line = max(0f, 1f - abs(n1 + n2) * 0.5f).pow(b[1]) * a[1] * (1f - d) * al
        r = min(al, r + c2[0] * line); gr = min(al, gr + c2[1] * line); bl = min(al, bl + c2[2] * line)
    }
    fx(
        EffectType.DEPTH_HEAT_HAZE, "Heat haze", "Hot air shimmers in front of the distance; what is near stays still.",
        listOf(s.amount("Shimmer", 0.6f), s.size("Wave size", 0.35f), s.f("start", "Starts at", 0f, 1f, 0.25f, TrackHint.WIDTH), s.cycles("Waves / loop", 2, 8, 1), s.turnedBy("Rises toward"), s.b("near", "What is near shimmers", false)),
        plan = { pl -> pl.a(amt * 0.03f * u, TAU / ((0.03f + p("size") * 0.2f) * u), p("start"), TAU * n * t); val an = Math.toRadians(p("turn").toDouble()).toFloat(); pl.b(cos(an), sin(an), p("near")); amt > 0f },
        agsl = """
    float k = A.x * sm(A.z, A.z + 0.5, B.z > 0.5 ? 1.0 - d : d);
    float2 h = float2(p.x * B.x + p.y * B.y, p.y * B.x - p.x * B.y);
    float2 o = k * float2(sin(h.y * A.y + A.w) + 0.5 * sin(h.y * A.y * 2.3 - 2.0 * A.w), 0.6 * cos(h.x * A.y * 0.7 + A.w));
    float2 q = p + float2(o.x * B.x - o.y * B.y, o.x * B.y + o.y * B.x);
    return zz(q) < d - 0.05 ? s : S(q);""", clip = false,
    ) {
        val k = a[0] * sm(a[2], a[2] + 0.5f, if (b[2] > 0.5f) 1f - d else d)
        val hx = x * b[0] + y * b[1]; val hy = y * b[0] - x * b[1]
        val ox = k * (sin(hy * a[1] + a[3]) + 0.5f * sin(hy * a[1] * 2.3f - 2f * a[3])); val oy = k * 0.6f * cos(hx * a[1] * 0.7f + a[3])
        val qx = x + (ox * b[0] - oy * b[1]); val qy = y + (ox * b[1] + oy * b[0])
        if (zz(qx, qy) >= d - 0.05f) take(qx, qy)
    }
    fx(
        EffectType.DEPTH_MISTY_LAYERS, "Misty hills", "Every distance gets its own even tone, like mountain ranges in the morning.",
        listOf(s.amount(def = 0.85f), s.n("steps", "Tones", 2, 12, 5, TrackHint.WIDTH), s.cycles("Dawn / loop"), s.f("blend", "Tones run together", 0f, 1f, 0f, TrackHint.SOFTNESS), s.f("front", "Also in front", 0f, 1f, 0.45f), s.b("three", "Color in the middle", false)),
        listOf(s.col("near", "Near", 0xFF24365C), s.col("far", "Far", 0xFFF3D9C8), s.col("mid", "Middle", 0xFFB06A9A)),
        plan = { pl -> pl.a(i("steps").toFloat(), amt, if (sp == 0) 0f else 0.12f * osc(sp), p("blend")); pl.b(p("front"), p("three")); pl.c3 = col("mid"); pl.c1 = col("near"); pl.c2 = col("far"); amt > 0f },
        agsl = """
    float k = mix(floor(d * A.x + 0.5) / A.x, d, A.w); float q = clamp(k + A.z, 0.0, 1.0);
    float3 co = B.y > 0.5 ? (q < 0.5 ? mix(c1.rgb, c3.rgb, q * 2.0) : mix(c3.rgb, c2.rgb, q * 2.0 - 1.0)) : mix(c1.rgb, c2.rgb, q);
    return tint(s, co * (0.8 + 0.4 * lumOf(s)), A.y * (B.x + (1.0 - B.x) * k));""",
    ) {
        val k = lerp(floor(d * a[0] + 0.5f) / a[0], d, a[3]); val q = cl(k + a[2]); val l = 0.8f + 0.4f * lum()
        fun ch(i: Int) = if (b[1] <= 0.5f) lerp(c1[i], c2[i], q) else if (q < 0.5f) lerp(c1[i], c3[i], q * 2f) else lerp(c3[i], c2[i], q * 2f - 1f)
        tint(ch(0) * l, ch(1) * l, ch(2) * l, a[1] * (b[0] + (1f - b[0]) * k))
    }
}

internal fun DepthReg.depthLight() {
    fx(
        EffectType.DEPTH_RIM, "Layer rim light", "The edge of everything near is lit where something further away is behind it.",
        listOf(s.amount(def = 0.9f), s.size("Width", 0.35f), s.ang("angle", "Light from", -60f), s.cycles("Turns / loop"), s.b("two", "Second light opposite", false), s.f("fall", "Fades inward", 0f, 1f, 0.85f, TrackHint.SOFTNESS)),
        listOf(s.col("color", "Light", 0xFFFFE2A8), s.col("color2", "Second light", 0xFF5AA8FF)),
        plan = { pl -> val an = Math.toRadians(p("angle").toDouble()).toFloat() + TAU * sp * t; pl.a((0.01f + p("size") * 0.06f) * u, cos(an), sin(an), amt * 1.3f); pl.b(p("two"), p("fall")); pl.c2 = col("color2"); pl.c1 = col("color"); amt > 0f },
        agsl = """
    float m = 0.0; float m2 = 0.0;
    for (int i = 1; i <= 8; i++) {
        float k = float(i) / 8.0;
        m = max(m, sm(0.02, 0.1, zz(p + A.yz * A.x * k) - d) * (1.0 - k * B.y));
        if (B.x > 0.5) m2 = max(m2, sm(0.02, 0.1, zz(p - A.yz * A.x * k) - d) * (1.0 - k * B.y));
    }
    return float4(min(float3(s.a), s.rgb + (c1.rgb * m + c2.rgb * m2) * s.a * A.w), s.a);""",
    ) {
        var m = 0f; var m2 = 0f
        for (i in 1..8) { val k = i / 8f; m = max(m, sm(0.02f, 0.1f, zz(x + a[1] * a[0] * k, y + a[2] * a[0] * k) - d) * (1f - k * b[1])); if (b[0] > 0.5f) m2 = max(m2, sm(0.02f, 0.1f, zz(x - a[1] * a[0] * k, y - a[2] * a[0] * k) - d) * (1f - k * b[1])) }
        val k = m * a[3] * al
        r = min(al, r + c1[0] * k); gr = min(al, gr + c1[1] * k); bl = min(al, bl + c1[2] * k)
        if (m2 > 0f) { val q = m2 * a[3] * al; r = min(al, r + c2[0] * q); gr = min(al, gr + c2[1] * q); bl = min(al, bl + c2[2] * q) }
    }
    /** How much nearer things around a point (moved by A.zw) cover it: A.x radius. */
    val around = """
    float m = 0.0; float w = 0.0;
    for (int i = 1; i <= 28; i++) {
        float f = float(i) / 28.0; float an = float(i) * 2.3999632;
        float k = 1.0 - f * 0.8;
        m += k * clamp((d - zz(p - A.zw + A.x * f * float2(cos(an), sin(an))) - 0.02) / 0.12, 0.0, 1.0); w += k;
    }
    m /= w;
"""
    fun Dz.around(): Float {
        var m = 0f; var w = 0f
        for (i in 1..28) {
            val f = i / 28f; val k = 1f - f * 0.8f
            m += k * cl((d - zz(x - a[2] + a[0] * f * SPIRAL[i * 3 + 1], y - a[3] + a[0] * f * SPIRAL[i * 3 + 2]) - 0.02f) / 0.12f); w += k
        }
        return m / w
    }
    fx(
        EffectType.DEPTH_CONTACT, "Contact shadow", "Soft shade where something near touches what is behind it.",
        listOf(s.amount(def = 0.8f), s.size("Reach", 0.35f), s.f("shift", "Falls to one side", 0f, 1f, 0f, TrackHint.WIDTH), s.ang("angle", "Toward", 60f).copy(visible = { k -> k("shift") > 0f }), s.f("soft", "Soft edge", 0f, 1f, 1f, TrackHint.SOFTNESS)), listOf(s.col("color", "Shade", 0xFF0A0A1E)),
        plan = { pl -> pl.a((0.01f + p("size") * 0.12f) * u, amt * 1.7f, p("shift") * 0.08f * u * cos(Math.toRadians(p("angle").toDouble()).toFloat()), p("shift") * 0.08f * u * sin(Math.toRadians(p("angle").toDouble()).toFloat())); pl.b(1f - p("soft")); pl.c1 = col("color"); amt > 0f },
        agsl = "$around    m = mix(m, sm(0.12, 0.2, m) * 0.6, B.x);\n    return cover(s, c1.rgb, m * A.y);", clip = false,
    ) { val m = around(); cover(c1, lerp(m, sm(0.12f, 0.2f, m) * 0.6f, b[0]) * a[1]) }
    fx(
        EffectType.DEPTH_BACK_GLOW, "Glow between layers", "Colored light shines out from behind everything near onto what is further away.",
        listOf(s.amount(def = 0.85f), s.size("Reach", 0.5f), s.cycles("Pulses / loop"), s.f("shift", "Shines to one side", 0f, 1f, 0f, TrackHint.WIDTH), s.ang("angle", "Toward", 60f).copy(visible = { k -> k("shift") > 0f }), s.twoColors("Second color further out")), listOf(s.col("color", "Glow", 0xFFFF4FD8), s.col("color2", "Glow further out", 0xFF3E7BFF)),
        plan = { pl -> pl.a((0.02f + p("size") * 0.16f) * u, amt * 1.9f * (if (sp == 0) 1f else 0.55f + 0.45f * pulse()), p("shift") * 0.1f * u * cos(Math.toRadians(p("angle").toDouble()).toFloat()), p("shift") * 0.1f * u * sin(Math.toRadians(p("angle").toDouble()).toFloat())); pl.b(p("two")); pl.c2 = col("color2"); pl.c1 = col("color"); amt > 0f },
        agsl = "$around    return light(s, mix(c1.rgb, c2.rgb, B.x * (1.0 - sm(0.0, 0.4, m))), m * A.y);", clip = false,
    ) { val m = around(); light(mixed(b[0] * (1f - sm(0f, 0.4f, m))), m * a[1]) }
    fx(
        EffectType.DEPTH_SHADOWS, "Layer shadows", "Every layer throws a shadow onto the ones behind it: longer, the further they are apart.",
        listOf(s.amount(def = 0.6f), s.size("Length", 0.45f), s.ang("angle", "Falls toward", 50f), s.soft(0.4f), s.cycles("Sun swings / loop"), s.f("swing", "Swing", 0f, 180f, 30f, TrackHint.ANGLE, "%.0f°").copy(visible = { k -> k("speed") > 0f }), s.f("fade", "Fades with distance", 0f, 1f, 0f)),
        listOf(s.col("color", "Shadow", 0xFF10102A)),
        plan = { pl ->
            val an = Math.toRadians((p("angle") + if (sp == 0) 0f else p("swing") * osc(sp)).toDouble()).toFloat()
            pl.a(cos(an), sin(an), (0.02f + p("size") * 0.3f) * u, amt); pl.b(8f - 6.5f * p("soft"), p("fade")); pl.c1 = col("color"); amt > 0f
        },
        agsl = """
    float m = 0.0;
    for (int i = 1; i <= 24; i++) {
        float f = float(i) / 24.0;
        float df = d - zz(p - A.xy * A.z * f);
        if (df > 0.03) m = max(m, clamp((df / 0.6 - f) * B.x + 0.3, 0.0, 1.0) * (1.0 - B.y * f));
    }
    return cover(s, c1.rgb, m * A.w);""", clip = false,
    ) {
        var m = 0f
        for (i in 1..24) {
            val f = i / 24f
            val df = d - zz(x - a[0] * a[2] * f, y - a[1] * a[2] * f)
            if (df > 0.03f) m = max(m, cl((df / 0.6f - f) * b[0] + 0.3f) * (1f - b[1] * f))
        }
        cover(c1, m * a[3])
    }
    fx(
        EffectType.DEPTH_LAMP, "Lamp through depth", "A lamp travels from the front to the back and lights the layers it passes.",
        listOf(s.amount("Darkness", 0.75f), s.size("Lamp reach", 0.6f), s.f("slice", "Depth reach", 0f, 1f, 0.35f, TrackHint.WIDTH), s.cycles("Trips / loop", 1, 6, 1), s.ch("path", "Trip", 0, "There and back", "Front to back", "Back to front"), s.f("sway", "Swings sideways", 0f, 1f, 0f, TrackHint.WIDTH), s.f("tint", "Lamp color", 0f, 1f, 0.45f)),
        listOf(s.col("color", "Lamp", 0xFFFFD27A)), anchor = "Center",
        plan = { pl ->
            val reach = 0.08f + p("slice") * 0.35f; val path = i("path")
            // one way: from out of sight to out of sight
            val q = fr(n * t); val z = if (path == 0) 0.5f - 0.42f * cos(TAU * n * t) else -2.2f * reach + (1f + 4.4f * reach) * (if (path == 1) q else 1f - q)
            pl.b(p("sway") * 0.4f * u * sin(TAU * n * t), p("tint"))
            pl.a(z, reach, (0.15f + p("size") * 0.8f) * u, amt); pl.c1 = col("color"); true
        },
        agsl = """
    float q = (d - A.x) / A.y;
    float l = exp(-q * q) * (1.0 - sm(0.1, 1.0, length(p - ctr - float2(B.x, 0.0)) / A.z));
    float4 o = mulc(s, 1.0 - A.w * (1.0 - l));
    return float4(min(float3(s.a), o.rgb + c1.rgb * s.a * l * B.y), s.a);""",
    ) {
        val q = (d - a[0]) / a[1]
        val dx = x - g.cx - b[0]; val dy = y - g.cy
        val l = exp(-q * q) * (1f - sm(0.1f, 1f, sqrt(dx * dx + dy * dy) / a[2]))
        mul(1f - a[3] * (1f - l))
        val k = l * b[1] * al
        r = min(al, r + c1[0] * k); gr = min(al, gr + c1[1] * k); bl = min(al, bl + c1[2] * k)
    }
    fx(
        EffectType.DEPTH_SHAFTS, "Light shafts", "Light from far behind streams past everything near and draws long rays.",
        listOf(s.amount(def = 0.8f), s.size("Ray length", 0.7f), s.f("thr", "Blocks up to", 0f, 1f, 0.6f, TrackHint.WIDTH), s.cycles("Shimmers / loop", 2), s.seed(), s.f("fine", "Rays", 1f, 20f, 7f), s.f("streak", "Ray contrast", 0f, 1f, 1f), s.f("far", "Reach", 0.3f, 2.5f, 1.1f, TrackHint.WIDTH)),
        listOf(s.col("color", "Light", 0xFFFFE9B0)), clip = false, anchor = "Top center",
        plan = { pl ->
            val q = anchorAt(0.5f, 0.05f)
            pl.a(q.x, q.y, 0.35f + 0.6f * p("size"), p("thr")); pl.b(amt, 0.7f * cos(TAU * sp * t), 0.7f * sin(TAU * sp * t), u * p("far")); pl.c(p("fine"), p("streak")); pl.c1 = col("color"); amt > 0f
        },
        agsl = """
    float2 v = (A.xy - p) * A.z; float m = 0.0; float k = 1.0; float w = 0.0;
    for (int i = 1; i <= 30; i++) {
        m += k * sm(A.w - 0.08, A.w + 0.08, zz(p + v * (float(i) / 30.0))); w += k; k *= 0.96;
    }
    m = pow(m / w, 2.2);
    float2 n = normalize(p - A.xy + 0.001);
    float ray = 1.0 - C.y + C.y * (0.35 + 1.1 * gnoise(n.x * C.x + B.y, n.y * C.x + B.z, 2.0));
    float o = B.x * m * ray * (1.0 - sm(0.1, 1.0, length(p - A.xy) / B.w));
    return light(s, c1.rgb, o * 0.8);""",
    ) {
        val vx = (a[0] - x) * a[2]; val vy = (a[1] - y) * a[2]
        var m = 0f; var k = 1f; var w = 0f
        for (i in 1..30) { m += k * sm(a[3] - 0.08f, a[3] + 0.08f, zz(x + vx * i / 30f, y + vy * i / 30f)); w += k; k *= 0.96f }
        m = (m / w).pow(2.2f)
        val dx = x - a[0] + 0.001f; val dy = y - a[1] + 0.001f; val l = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-3f)
        val ray = 1f - c[1] + c[1] * (0.35f + 1.1f * g.noise(dx / l * c[0] + b[1], dy / l * c[0] + b[2], 2))
        light(c1, b[0] * m * ray * (1f - sm(0.1f, 1f, l / b[3])) * 0.8f)
    }
    fx(
        EffectType.DEPTH_NEON, "Neon gaps", "Neon light runs along every jump in depth, its color turning.",
        listOf(s.amount("Glow", 0.8f), s.size("Line width", 0.35f), s.cycles("Color turns / loop"), s.f("spread", "Colors", 0f, 1f, 0.4f), s.ch("palette", "Palette", 0, "Rainbow", "One color", "Two colors"), s.f("core", "White core", 0f, 1f, 0.6f)), listOf(s.col("color", "Neon", 0xFFFF3FA4), s.col("color2", "Second neon", 0xFF27E0FF)), clip = false,
        plan = { pl -> pl.a((0.003f + p("size") * 0.012f) * u, (0.02f + p("size") * 0.06f) * u, amt, sp * t); pl.b(p("spread") * 1.5f / u, p("spread") * 2f, i("palette").toFloat(), p("core")); pl.c1 = col("color"); pl.c2 = col("color2"); amt > 0f },
        agsl = """
    float line = sm(0.02, 0.07, stepz(p, A.x));
    float gl = 0.0;
    for (int i = 1; i <= 16; i++) {
        float f = float(i) / 16.0; float an = float(i) * 2.3999632;
        gl += sm(0.02, 0.07, stepz(p + A.y * f * float2(cos(an), sin(an)), A.x)) * (1.1 - f);
    }
    float h = A.w + (p.x - p.y) * B.x + d * B.y;
    float3 c = B.z < 0.5 ? hue(h) : (B.z < 1.5 ? c1.rgb : mix(c1.rgb, c2.rgb, 0.5 - 0.5 * cos(h * T)));
    return light(light(s, c, gl / 16.0 * 2.2 * A.z), mix(c, float3(1.0), B.w), line * min(1.0, A.z * 1.4));""",
    ) {
        val line = sm(0.02f, 0.07f, step(x, y, a[0]))
        var gl = 0f
        for (i in 1..16) { val f = i / 16f; gl += sm(0.02f, 0.07f, step(x + a[1] * f * SPIRAL[i * 3 + 1], y + a[1] * f * SPIRAL[i * 3 + 2], a[0])) * (1.1f - f) }
        val h = a[3] + (x - y) * b[0] + d * b[1]
        val c = when (b[2].toInt()) { 0 -> hue(h); 1 -> c1; else -> mixed(0.5f - 0.5f * cos(h * TAU)) }; val core = b[3]
        light(c, gl / 16f * 2.2f * a[2])
        light(lerp(c[0], 1f, core), lerp(c[1], 1f, core), lerp(c[2], 1f, core), line * min(1f, a[2] * 1.4f))
    }
    fx(
        EffectType.DEPTH_FLASHLIGHT, "Camera flash light", "Lit from the camera: near is bright, the distance sinks into the dark. It flickers.",
        listOf(s.amount(def = 0.8f), s.f("reach", "Reach", 0f, 1f, 0.4f, TrackHint.WIDTH), s.f("flick", "Flicker", 0f, 1f, 0.3f), s.cycles("Flickers / loop", 3, 8), s.f("spot", "Round beam", 0f, 1f, 0f), s.f("tint", "Light color", 0f, 1f, 0.18f)),
        listOf(s.col("color", "Light", 0xFFFFF4DC)), anchor = "Center",
        plan = { pl -> pl.a(2f + (1f - p("reach")) * 6f, amt, 1f - p("flick") * (0.5f + 0.5f * tnoise(max(1, sp), 0.3f)) * (if (sp == 0) 0f else 1f)); pl.b(p("spot"), 1f / (0.6f * u), p("tint")); pl.c1 = col("color"); amt > 0f },
        agsl = """
    float l = exp(-A.x * d * d) * A.z * (1.0 - B.x * sm(0.3, 1.0, length(p - ctr) * B.y));
    float4 o = mulc(s, mix(1.0, l * 1.55, A.y));
    return tint(o, c1.rgb, B.z * l * A.y);""",
    ) {
        val dx = x - g.cx; val dy = y - g.cy
        val l = exp(-a[0] * d * d) * a[2] * (1f - b[0] * sm(0.3f, 1f, sqrt(dx * dx + dy * dy) * b[1]))
        mul(lerp(1f, l * 1.55f, a[1])); tint(c1, b[2] * l * a[1])
    }
    fx(
        EffectType.DEPTH_LIGHTNING, "Storm behind", "Lightning lights up the distance; for a moment everything near is a dark silhouette.",
        listOf(s.amount(def = 0.9f), s.cycles("Strikes / loop", 2, 6, 1), s.f("dark", "Night", 0f, 1f, 0.45f), s.f("again", "Second flash", 0f, 1f, 0.8f), s.f("sil", "Dark silhouettes", 0f, 1f, 0.75f)),
        listOf(s.col("color", "Flash", 0xFFDDE8FF)),
        plan = { pl ->
            val ph = fr(t * n)
            // a strike with a second one right after it, gone before the next
            val e = if (ph < 0.25f) 0f else exp(-(ph - 0.25f) * 14f) + (if (ph < 0.36f) 0f else p("again") * exp(-(ph - 0.36f) * 9f))
            pl.a(amt * cl(e * (1f - sm(0.85f, 1f, ph))), p("dark") * 0.7f, p("sil")); pl.c1 = col("color"); true
        },
        agsl = """
    float far = sm(0.3, 0.8, d);
    float4 o = mulc(s, (1.0 - A.y) * (1.0 - A.x * A.z * (1.0 - far)));
    return cover(o, c1.rgb, A.x * far);""",
    ) { val far = sm(0.3f, 0.8f, d); mul((1f - a[1]) * (1f - a[0] * a[2] * (1f - far))); cover(c1, a[0] * far) }
    fx(
        EffectType.DEPTH_SCAN, "Depth scan", "A sheet of light passes through the scene from back to front and leaves a fading grid.",
        listOf(s.amount("Brightness", 0.9f), s.cycles("Scans / loop", 1, 6, 1), s.f("tilt", "Tilt", 0f, 1f, 0.45f, TrackHint.WIDTH), s.size("Grid", 0.4f), s.ch("way", "Travels", 0, "Back to front", "Front to back", "There and back"), s.ch("pattern", "Pattern", 0, "Grid", "Lines", "Dots", "None"), s.f("tail", "Trail length", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        listOf(s.col("color", "Light", 0xFF39FFC8)), clip = false,
        plan = { pl ->
            val way = i("way"); val q = fr(n * t)
            val at = when (way) { 0 -> 1.35f - 2.05f * q; 1 -> -0.7f + 2.05f * q; else -> 1.35f - 2.05f * pulse(n) }
            // a trail longer than the way out, or on the way back, is gone before the turn
            val out = if (way == 0) 1f else 1f - sm(1f, 1.35f, at); val inn = if (way == 1) 1f else sm(-0.7f, 0f, at)
            pl.c(if (way == 0 && p("tail") <= 1f) 1f else out * inn)
            pl.a(at, amt, p("tilt") * 0.5f / frame.height(), max(3f, (0.02f + p("size") * 0.08f) * u)); pl.b(frame.centerY(), if (way == 1 || (way == 2 && q >= 0.5f)) -1f else 1f, i("pattern").toFloat(), 7f / p("tail")); pl.c1 = col("color"); amt > 0f
        },
        agsl = """
    float q = d + (p.y - B.x) * A.z - A.x;
    float line = exp(-q * q * 900.0);
    float trail = q * B.y > 0.0 ? exp(-q * B.y * B.w) * C.x : 0.0;
    float2 g2 = abs(fract((p - ctr) / A.w) - 0.5) * A.w;
    float grid = 1.0 - sm(0.4, 1.6, min(A.w * 0.5 - g2.x, A.w * 0.5 - g2.y));
    if (B.z > 2.5) grid = 0.0; else if (B.z > 1.5) grid = 1.0 - sm(A.w * 0.2, A.w * 0.3, length(g2)); else if (B.z > 0.5) grid = 1.0 - sm(0.4, 1.6, A.w * 0.5 - g2.y);
    float solid = d < 0.995 ? 1.0 : 0.25;
    return light(s, c1.rgb, A.y * solid * (line + trail * (0.12 + 0.6 * grid)));""",
    ) {
        val q = d + (y - b[0]) * a[2] - a[0]
        val line = exp(-q * q * 900f); val trail = if (q * b[1] > 0f) exp(-q * b[1] * b[3]) * c[0] else 0f
        val gx = abs(fr((x - g.cx) / a[3]) - 0.5f) * a[3]; val gy = abs(fr((y - g.cy) / a[3]) - 0.5f) * a[3]
        val grid = when (b[2].toInt()) {
            0 -> 1f - sm(0.4f, 1.6f, min(a[3] * 0.5f - gx, a[3] * 0.5f - gy))
            1 -> 1f - sm(0.4f, 1.6f, a[3] * 0.5f - gy)
            2 -> 1f - sm(a[3] * 0.2f, a[3] * 0.3f, sqrt(gx * gx + gy * gy))
            else -> 0f
        }
        light(c1, a[1] * (if (d < 0.995f) 1f else 0.25f) * (line + trail * (0.12f + 0.6f * grid)))
    }
    fx(
        EffectType.DEPTH_SONAR, "Sonar pulse", "Rings of light run out from the camera into the distance and over everything they reach.",
        listOf(s.amount("Brightness", 0.85f), s.n("rings", "Rings", 1, 6, 2, TrackHint.WIDTH), s.cycles("Pulses / loop", 2, 8, 1), s.ch("way", "Runs", 0, "Outward", "Inward"), s.f("thin", "Thin rings", 1f, 30f, 9f), s.twoColors()),
        listOf(s.col("color", "Pulse", 0xFF66F0FF), s.col("color2", "Pulse far away", 0xFFB45CFF)), clip = false, anchor = "Center",
        plan = { pl -> pl.a(1f / (u * 0.75f), i("rings").toFloat(), n * t, amt); pl.b(if (i("way") == 1) -1f else 1f, p("thin"), p("two")); pl.c2 = col("color2"); pl.c1 = col("color"); amt > 0f },
        agsl = """
    float2 v = (p - ctr) * A.x;
    float l = sqrt(dot(v, v) + d * d * 1.4);
    float q = fract(l * A.y * B.x - A.z);
    float k = pow(q, B.y) * sm(1.0, 0.96, q) * 1.5 / (0.6 + l);
    return light(s, mix(c1.rgb, c2.rgb, B.z * d), k * A.w * (d < 0.995 ? 1.0 : 0.35));""",
    ) {
        val vx = (x - g.cx) * a[0]; val vy = (y - g.cy) * a[0]
        val l = sqrt(vx * vx + vy * vy + d * d * 1.4f)
        val q = fr(l * a[1] * b[0] - a[2])
        light(mixed(b[2] * d), q.pow(b[1]) * sm(1f, 0.96f, q) * 1.5f / (0.6f + l) * a[3] * (if (d < 0.995f) 1f else 0.35f))
    }
}

internal fun DepthReg.depthLooks() {
    fx(
        EffectType.DEPTH_VIEW, "Depth view", "Shows the depth itself: near in one color, far in the other.",
        listOf(s.amount("Contrast", 0.5f), s.f("mix", "Strength", 0f, 1f, 1f), s.f("at", "Middle at", 0f, 1f, 0.5f, TrackHint.WIDTH), s.n("steps", "Steps (0 = smooth)", 0, 12, 0, TrackHint.PLAIN)), listOf(s.col("near", "Near", 0xFFFFFFFF), s.col("far", "Far", 0xFF101018)),
        plan = { pl -> pl.a(1f + amt * 3f, p("mix"), p("at"), i("steps").toFloat()); pl.c1 = col("near"); pl.c2 = col("far"); true },
        agsl = """
    float k = clamp((d - A.z) * A.x + 0.5, 0.0, 1.0);
    if (A.w > 0.5) k = floor(k * A.w + 0.5) / A.w;
    return tint(s, mix(c1.rgb, c2.rgb, k), A.y);""",
    ) { var k = cl((d - a[2]) * a[0] + 0.5f); if (a[3] > 0.5f) k = floor(k * a[3] + 0.5f) / a[3]; tint(lerp(c1[0], c2[0], k), lerp(c1[1], c2[1], k), lerp(c1[2], c2[2], k), a[1]) }
    fx(
        EffectType.DEPTH_GRADE, "Near & far colors", "One color cast for what is near, another for the distance: warm front, cold back.",
        listOf(s.amount(def = 0.7f), s.f("split", "Change at", 0f, 1f, 0.45f, TrackHint.WIDTH), s.soft(0.5f), s.cycles("Swaps / loop", 0), s.ch("mode", "Colors", 0, "Laid over", "Tinted", "Multiplied"), s.b("three", "Color in the middle", false)),
        listOf(s.col("near", "Near", 0xFFFFA24A), s.col("far", "Far", 0xFF3E6BFF), s.col("mid", "Middle", 0xFF62D08A)),
        plan = { pl -> pl.a(p("split"), 0.03f + p("soft") * 0.4f, amt, if (sp == 0) 0f else 1f - pulse()); pl.b(i("mode").toFloat(), p("three")); pl.c3 = col("mid"); pl.c1 = col("near"); pl.c2 = col("far"); amt > 0f },
        agsl = """
    float k = sm(A.x - A.y, A.x + A.y, d); k = mix(k, 1.0 - k, A.w);
    float3 c = mix(c1.rgb, c2.rgb, k); float l = lumOf(s);
    if (B.y > 0.5) c = mix(c, c3.rgb, 1.0 - abs(k * 2.0 - 1.0));
    if (B.x > 1.5) return tint(s, l * c, A.z * 0.75);
    if (B.x > 0.5) return tint(s, (0.25 + 0.95 * l) * c, A.z * 0.75);
    return tint(s, l < 0.5 ? 2.0 * l * c : 1.0 - 2.0 * (1.0 - l) * (1.0 - c), A.z * 0.75);""",
    ) {
        var k = sm(a[0] - a[1], a[0] + a[1], d); k = lerp(k, 1f - k, a[3])
        val l = lum()
        fun ch(i: Int): Float { var c = lerp(c1[i], c2[i], k); if (b[1] > 0.5f) c = lerp(c, c3[i], 1f - abs(k * 2f - 1f)); return if (b[0] > 1.5f) l * c else if (b[0] > 0.5f) (0.25f + 0.95f * l) * c else if (l < 0.5f) 2f * l * c else 1f - 2f * (1f - l) * (1f - c) }
        tint(ch(0), ch(1), ch(2), a[2] * 0.75f)
    }
    fx(
        EffectType.DEPTH_OUTLINE, "Depth outline", "A line around everything that stands in front of something else, not around its colors.",
        listOf(s.size("Line width", 0.35f), s.f("thr", "Only big steps", 0f, 1f, 0.15f), s.amount("Wobble", 0.3f), s.cycles("Redraws / loop", 4, 12), s.ch("where", "Drawn", 0, "On both sides of the edge", "Around what is near", "Inside what is near"), s.f("thin", "Thinner far away", 0f, 1f, 0f, TrackHint.WIDTH)),
        listOf(s.col("color", "Line", 0xFF111118)), clip = false,
        plan = { pl -> pl.a((0.002f + p("size") * 0.02f) * u, 0.015f + p("thr") * 0.4f, amt * 0.008f * u, if (sp <= 0) 0f else step(sp) * 3.7f); pl.b(TAU / (0.05f * u), i("where").toFloat(), p("thin")); pl.c1 = col("color"); true },
        agsl = """
    float2 q = p + A.z * float2(sin(p.y * B.x + A.w) + sin(p.y * B.x * 0.37 + A.w * 2.1), cos(p.x * B.x * 1.1 - A.w));
    float m = zz(q); float e = 0.0; float r = A.x * (1.0 - B.z * m);
    for (int i = 0; i < 12; i++) { float an = float(i) * 0.5235988; float v = zz(q + r * float2(cos(an), sin(an))) - m; e = max(e, B.y < 0.5 ? abs(v) : (B.y < 1.5 ? -v : v)); }
    return cover(s, c1.rgb, sm(A.y, A.y * 1.8 + 0.01, e));""",
    ) {
        val qx = x + a[2] * (sin(y * b[0] + a[3]) + sin(y * b[0] * 0.37f + a[3] * 2.1f)); val qy = y + a[2] * cos(x * b[0] * 1.1f - a[3])
        val m = zz(qx, qy); var e = 0f; val rr = a[0] * (1f - b[2] * m); val wh = b[1].toInt()
        for (i in 0 until 12) { val v = zz(qx + rr * DIR12[i * 2], qy + rr * DIR12[i * 2 + 1]) - m; e = max(e, when (wh) { 0 -> abs(v); 1 -> -v; else -> v }) }
        cover(c1, sm(a[1], a[1] * 1.8f + 0.01f, e))
    }
    fx(
        EffectType.DEPTH_HATCH, "Hatched distance", "Ink hatching gets denser the further away something is.",
        listOf(s.amount(def = 0.8f), s.size("Line spacing", 0.35f), s.ang("angle", "Line angle", 45f), s.cycles("Slides / loop"), s.ch("style", "Strokes", 0, "Crossed lines", "Lines", "Dots"), s.f("wavy", "Wavy", 0f, 1f, 0f), s.b("near", "Denser in front", false)),
        listOf(s.col("color", "Ink", 0xFF1B1B30)),
        plan = { pl -> val an = Math.toRadians(p("angle").toDouble()).toFloat(); pl.a(cos(an), sin(an), max(3f, (0.012f + p("size") * 0.05f) * u), sp * t); pl.b(amt, i("style").toFloat(), p("wavy") * 0.4f, p("near")); pl.c1 = col("color"); amt > 0f },
        agsl = """
    float k = sm(0.12, 0.95, B.w > 0.5 ? 1.0 - d : d) * 0.85; float2 q = p - ctr;
    float wv = B.z * sin((q.x * A.y - q.y * A.x) / A.z * 0.9);
    float v = abs(fract((q.x * A.x + q.y * A.y) / A.z + A.w + wv) - 0.5) * A.z;
    float w = abs(fract((q.x * A.y - q.y * A.x) / A.z) - 0.5) * A.z;
    if (B.y > 1.5) return tint(s, c1.rgb, clamp(sqrt(k) * A.z * 0.62 - length(float2(v, w)) + 0.5, 0.0, 1.0) * B.x);
    float ink = clamp(k * A.z * 0.5 - v + 0.5, 0.0, 1.0);
    if (k > 0.4 && B.y < 0.5) ink = max(ink, clamp((k - 0.4) * A.z * 0.7 - w + 0.5, 0.0, 1.0));
    return tint(s, c1.rgb, ink * B.x);""",
    ) {
        val k = sm(0.12f, 0.95f, if (b[3] > 0.5f) 1f - d else d) * 0.85f; val qx = x - g.cx; val qy = y - g.cy
        val v = abs(fr((qx * a[0] + qy * a[1]) / a[2] + a[3] + b[2] * sin((qx * a[1] - qy * a[0]) / a[2] * 0.9f)) - 0.5f) * a[2]
        val w = abs(fr((qx * a[1] - qy * a[0]) / a[2]) - 0.5f) * a[2]
        var ink = if (b[1] > 1.5f) cl(sqrt(k) * a[2] * 0.62f - sqrt(v * v + w * w) + 0.5f) else cl(k * a[2] * 0.5f - v + 0.5f)
        if (k > 0.4f && b[1] < 0.5f) ink = max(ink, cl((k - 0.4f) * a[2] * 0.7f - w + 0.5f))
        tint(c1, ink * b[0])
    }
    fx(
        EffectType.DEPTH_COLOR_POP, "Color at one depth", "Only one distance keeps its color, the rest is gray. The colored slice travels.",
        listOf(s.amount("Gray", 1f), s.focus(0.45f, "focus", "Colored distance"), s.f("range", "Slice", 0f, 1f, 0.25f, TrackHint.WIDTH), s.f("sweep", "Travel", 0f, 1f, 0.7f, TrackHint.WIDTH), s.cycles("Trips / loop"), s.f("soft", "Soft edge", 0.01f, 0.6f, 0.12f, TrackHint.SOFTNESS), s.b("inv", "The slice turns gray instead", false)), listOf(s.col("tone", "Tone of the gray", 0xFFFFFFFF)),
        plan = { pl -> pl.a(p("focus") + (if (sp == 0) 0f else p("sweep") * 0.5f * osc(sp)), 0.03f + p("range") * 0.4f, amt, p("soft")); pl.b(p("inv")); pl.c1 = col("tone"); amt > 0f },
        agsl = "    float k = sm(A.y, A.y + A.w, abs(d - A.x)); return tint(s, lumOf(s) * c1.rgb, A.z * (B.x > 0.5 ? 1.0 - k : k));",
    ) { val l = lum(); val k = sm(a[1], a[1] + a[3], abs(d - a[0])); tint(l * c1[0], l * c1[1], l * c1[2], a[2] * (if (b[0] > 0.5f) 1f - k else k)) }
    fx(
        EffectType.DEPTH_PIXELATE, "Pixels in the distance", "The further away, the bigger the pixels.",
        listOf(s.size("Biggest pixels", 0.45f), s.f("start", "Starts at", 0f, 1f, 0.15f, TrackHint.WIDTH), s.b("turn", "Big pixels in front", false), s.cycles("Pulses / loop"), s.n("steps", "Sizes", 1, 10, 5, TrackHint.PLAIN), s.f("grid", "Grid lines", 0f, 1f, 0f)), clip = false,
        plan = { pl -> pl.a(p("start"), (0.02f + p("size") * 0.11f) * u * (if (sp == 0) 1f else 0.5f + 0.5f * pulse()), p("turn"), i("steps").toFloat()); pl.b(p("grid")); true },
        agsl = """
    float z = A.z > 0.5 ? 1.0 - d : d;
    float n = floor(sm(A.x, 1.0, z) * A.w + 0.5);
    if (n < 1.0) return s;
    float cell = max(1.0, floor(A.y * n / A.w + 0.5));
    float2 q = ctr + (floor((p - ctr) / cell) + 0.5) * cell;
    if (abs(zz(q) - d) > 0.06) return s;
    float2 e = 0.5 - abs(p - q) / cell;
    return mulc(S(q), 1.0 - B.x * 0.7 * (1.0 - sm(0.0, 0.14, min(e.x, e.y))));""",
    ) {
        val zv = if (a[2] > 0.5f) 1f - d else d
        val n = floor(sm(a[0], 1f, zv) * a[3] + 0.5f)
        if (n >= 1f) {
            val cell = max(1f, floor(a[1] * n / a[3] + 0.5f))
            val qx = g.cx + (floor((x - g.cx) / cell) + 0.5f) * cell; val qy = g.cy + (floor((y - g.cy) / cell) + 0.5f) * cell
            if (abs(zz(qx, qy) - d) <= 0.06f) {
                take(qx, qy)
                if (b[0] > 0f) mul(1f - b[0] * 0.7f * (1f - sm(0f, 0.14f, 0.5f - max(abs(x - qx), abs(y - qy)) / cell)))
            }
        }
    }
    fx(
        EffectType.DEPTH_HALFTONE, "Printed distance", "The distance turns into comic print dots, what is near stays a photo.",
        listOf(s.amount(def = 0.9f), s.size("Dot size", 0.35f), s.f("start", "Starts at", 0f, 1f, 0.3f, TrackHint.WIDTH), s.cycles("Slides / loop"), s.ch("shape", "Print", 0, "Dots", "Lines", "Squares", "Diamonds"), s.turnedBy("Print angle")),
        listOf(s.col("ink", "Ink", 0xFF22337A), s.col("paper", "Paper", 0xFFFFF3D6)),
        plan = { pl -> pl.a(max(3f, (0.012f + p("size") * 0.05f) * u), p("start"), amt, sp * t); val an = Math.toRadians(p("turn").toDouble()).toFloat(); pl.b(cos(an), sin(an), i("shape").toFloat()); pl.c1 = col("ink"); pl.c2 = col("paper"); amt > 0f },
        agsl = """
    float2 q = (p - ctr) / A.x; q = float2(q.x * B.x + q.y * B.y, q.y * B.x - q.x * B.y); q = float2(q.x + q.y, q.y - q.x) * 0.7071068; q.x += A.w;
    float2 h = abs(fract(q) - 0.5);
    float l = (B.z < 0.5 ? length(h) : (B.z < 1.5 ? h.x * 1.4 : (B.z < 2.5 ? max(h.x, h.y) * 1.2 : (h.x + h.y) * 0.72))) * A.x;
    float dot1 = clamp(sqrt(clamp(1.0 - lumOf(s), 0.0, 1.0)) * 0.72 * A.x - l + 0.5, 0.0, 1.0);
    return tint(s, mix(c2.rgb, c1.rgb, dot1), A.z * sm(A.y, A.y + 0.35, d));""",
    ) {
        val ux = (x - g.cx) / a[0]; val uy = (y - g.cy) / a[0]
        val px = ux * b[0] + uy * b[1]; val py = uy * b[0] - ux * b[1]
        val qx = fr((px + py) * 0.70710678f + a[3]) - 0.5f; val qy = fr((py - px) * 0.70710678f) - 0.5f
        val l = when (b[2].toInt()) { 0 -> sqrt(qx * qx + qy * qy); 1 -> abs(qx) * 1.4f; 2 -> max(abs(qx), abs(qy)) * 1.2f; else -> (abs(qx) + abs(qy)) * 0.72f }
        val k = cl(sqrt(cl(1f - lum())) * 0.72f * a[0] - l * a[0] + 0.5f)
        tint(lerp(c2[0], c1[0], k), lerp(c2[1], c1[1], k), lerp(c2[2], c1[2], k), a[2] * sm(a[1], a[1] + 0.35f, d))
    }
    fx(
        EffectType.DEPTH_ANAGLYPH, "3D glasses", "Red and cyan pictures shifted by depth: with 3D glasses the layers really stand apart.",
        listOf(s.amount("Depth", 0.5f), s.focus(0.45f, "focus", "Screen distance"), s.cycles("Breaths / loop"), s.ch("glasses", "Glasses", 0, "Red and cyan", "Green and magenta", "Amber and blue"), s.f("gray", "Black and white", 0f, 1f, 0f)), clip = false,
        plan = { pl -> pl.a(amt * 0.16f * u * (if (sp == 0) 1f else 0.6f + 0.4f * pulse()), p("focus"), i("glasses").toFloat(), p("gray")); amt > 0f },
        agsl = """
    float2 l = p; float2 r = p;
    for (int i = 0; i < 4; i++) { l = p + float2(A.x * (A.y - zz(l)), 0.0); r = p - float2(A.x * (A.y - zz(r)), 0.0); }
    float4 a = S(l); float4 b = S(r);
    a.rgb = mix(a.rgb, float3(lum(a.rgb)), A.w); b.rgb = mix(b.rgb, float3(lum(b.rgb)), A.w);
    if (A.z > 1.5) return float4(a.r, a.g, b.b, max(a.a, b.a));
    if (A.z > 0.5) return float4(b.r, a.g, b.b, max(a.a, b.a));
    return float4(a.r, b.g, b.b, max(a.a, b.a));""",
    ) {
        var l = x; var q = x
        for (i in 0 until 4) { l = x + a[0] * (a[1] - zz(l, y)); q = x - a[0] * (a[1] - zz(q, y)) }
        fun grayed() { if (a[3] > 0f) { val v = 0.299f * sr + 0.587f * sg + 0.114f * sb; sr = lerp(sr, v, a[3]); sg = lerp(sg, v, a[3]); sb = lerp(sb, v, a[3]) } }
        smp(l, y); grayed(); val lr = sr; val lg = sg; val la = sa
        smp(q, y); grayed()
        when (a[2].toInt()) { 0 -> { r = lr; gr = sg }; 1 -> { r = sr; gr = lg }; else -> { r = lr; gr = lg } }
        bl = sb; al = max(la, sa)
    }
    fx(
        EffectType.DEPTH_RAINBOW, "Rainbow depth", "Every distance has a color of the rainbow, and the colors flow through the scene.",
        listOf(s.amount(def = 0.7f), s.f("bands", "Rainbows", 0.2f, 4f, 1.2f), s.cycles("Flows / loop", 1, 6, -6), s.ch("palette", "Palette", 0, "Rainbow", "Two colors"), s.n("steps", "Color steps (0 = smooth)", 0, 12, 0, TrackHint.PLAIN)), listOf(s.col("from", "First color", 0xFFFF5A3C), s.col("to", "Second color", 0xFF2C4BFF)),
        plan = { pl -> pl.a(p("bands"), sp * t, amt, i("palette").toFloat()); pl.b(i("steps").toFloat()); pl.c1 = col("from"); pl.c2 = col("to"); amt > 0f },
        agsl = """
    float h = d * A.x - A.y;
    if (B.x > 0.5) h = floor(h * B.x + 0.5) / B.x;
    float3 co = A.w > 0.5 ? mix(c1.rgb, c2.rgb, 0.5 - 0.5 * cos(h * T)) : hue(h);
    return tint(s, co * (0.25 + 0.95 * lumOf(s)), A.z);""",
    ) {
        var h = d * a[0] - a[1]; if (b[0] > 0.5f) h = floor(h * b[0] + 0.5f) / b[0]
        val c = if (a[3] > 0.5f) mixed(0.5f - 0.5f * cos(h * TAU)) else hue(h); val l = 0.25f + 0.95f * lum(); tint(c[0] * l, c[1] * l, c[2] * l, a[2])
    }
    fx(
        EffectType.DEPTH_PAPER, "Paper theater", "Cut from colored paper, one sheet per distance, each with a little shadow on the next.",
        listOf(s.amount(def = 0.85f), s.n("steps", "Sheets", 2, 10, 5, TrackHint.WIDTH), s.size("Shadow", 0.35f), s.cycles("Sways / loop"), s.f("fall", "Shadow falls down", -1.5f, 1.5f, 0.8f, TrackHint.HEIGHT), s.f("detail", "Picture on the paper", 0f, 1f, 0.42f), s.b("three", "Color in the middle", false)),
        listOf(s.col("near", "Front sheet", 0xFFE4572E), s.col("far", "Back sheet", 0xFF76B7C9), s.col("mid", "Middle sheet", 0xFFF2C14E)),
        plan = { pl -> pl.a(i("steps").toFloat(), amt, (0.006f + p("size") * 0.05f) * u, if (sp == 0) 0.6f else 0.6f + 0.5f * osc(sp)); pl.b(p("fall"), p("detail"), p("three")); pl.c3 = col("mid"); pl.c1 = col("near"); pl.c2 = col("far"); amt > 0f },
        agsl = """
    float k = floor(d * A.x + 0.5) / A.x;
    float l = floor(lumOf(s) * 3.0 + 0.5) / 3.0;
    float2 v = A.z * float2(A.w, B.x); float m = 0.0;
    for (int i = 1; i <= 6; i++) m = max(m, zz(p - v * (float(i) / 6.0)) < d - 0.03 ? 1.0 - float(i) / 8.0 : 0.0);
    float3 co = B.z > 0.5 ? (k < 0.5 ? mix(c1.rgb, c3.rgb, k * 2.0) : mix(c3.rgb, c2.rgb, k * 2.0 - 1.0)) : mix(c1.rgb, c2.rgb, k);
    return tint(tint(s, co * (0.72 + B.y * l), A.y), float3(0.05, 0.05, 0.12), m * 0.5 * A.y);""",
    ) {
        val k = floor(d * a[0] + 0.5f) / a[0]; val l = 0.72f + b[1] * floor(lum() * 3f + 0.5f) / 3f
        var m = 0f
        for (i in 1..6) if (zz(x - a[2] * a[3] * i / 6f, y - a[2] * b[0] * i / 6f) < d - 0.03f) m = max(m, 1f - i / 8f)
        fun ch(i: Int) = if (b[2] <= 0.5f) lerp(c1[i], c2[i], k) else if (k < 0.5f) lerp(c1[i], c3[i], k * 2f) else lerp(c3[i], c2[i], k * 2f - 1f)
        tint(ch(0) * l, ch(1) * l, ch(2) * l, a[1])
        tint(0.05f, 0.05f, 0.12f, m * 0.5f * a[1])
    }
    fx(
        EffectType.DEPTH_THERMAL, "Heat camera", "Near is hot, far is cold, in the colors of a heat camera.",
        listOf(s.amount(def = 0.95f), s.f("detail", "Detail", 0f, 1f, 0.4f), s.cycles("Warm-ups / loop"), s.ch("palette", "Palette", 0, "Heat colors", "White is hot", "Black is hot", "Night vision"), s.b("flip", "Far is hot", false)),
        plan = { pl -> pl.a(amt, p("detail"), if (sp == 0) 0f else 0.1f * osc(sp), i("palette").toFloat()); pl.b(p("flip")); amt > 0f },
        agsl = """
    float v = clamp(mix(1.15 - (B.x > 0.5 ? 1.0 - d : d) * 1.1, lumOf(s), A.y * 0.6) + A.z, 0.0, 1.0) * 5.0;
    if (A.w > 0.5) {
        float q = v / 5.0;
        return tint(s, A.w < 1.5 ? float3(q) : (A.w < 2.5 ? float3(1.0 - q) : float3(0.02, 0.08, 0.03) + q * float3(0.38, 0.92, 0.4)), A.x);
    }
    float3 c = mix(float3(0.03, 0.02, 0.2), float3(0.35, 0.05, 0.6), clamp(v, 0.0, 1.0));
    c = mix(c, float3(0.9, 0.15, 0.35), clamp(v - 1.0, 0.0, 1.0));
    c = mix(c, float3(1.0, 0.5, 0.05), clamp(v - 2.0, 0.0, 1.0));
    c = mix(c, float3(1.0, 0.9, 0.2), clamp(v - 3.0, 0.0, 1.0));
    c = mix(c, float3(1.0), clamp(v - 4.0, 0.0, 1.0));
    return tint(s, c, A.x);""",
    ) {
        val v = cl(lerp(1.15f - (if (b[0] > 0.5f) 1f - d else d) * 1.1f, lum(), a[1] * 0.6f) + a[2]) * 5f
        val q = v / 5f
        when (a[3].toInt()) {
            1 -> { tint(q, q, q, a[0]); return@fx }
            2 -> { tint(1f - q, 1f - q, 1f - q, a[0]); return@fx }
            3 -> { tint(0.02f + q * 0.38f, 0.08f + q * 0.92f, 0.03f + q * 0.4f, a[0]); return@fx }
        }
        val i = v.toInt().coerceIn(0, 4) * 3; val k = v - i / 3
        tint(lerp(DEPTH_HEAT[i], DEPTH_HEAT[i + 3], k), lerp(DEPTH_HEAT[i + 1], DEPTH_HEAT[i + 4], k), lerp(DEPTH_HEAT[i + 2], DEPTH_HEAT[i + 5], k), a[0])
    }
    fx(
        EffectType.DEPTH_HOLOGRAM, "Hologram distance", "The distance is only a flickering hologram with running lines; what is near is real.",
        listOf(s.amount(def = 0.9f), s.size("Line spacing", 0.3f), s.f("start", "Starts at", 0f, 1f, 0.2f, TrackHint.WIDTH), s.cycles("Lines / loop", 4, 12), s.ch("lines", "Lines run", 0, "Across", "Up and down"), s.f("bar", "Scan bar", 0f, 1f, 0.35f), s.f("flick", "Flicker", 0f, 1f, 0.15f), s.b("near", "Near is the hologram", false)),
        listOf(s.col("color", "Hologram", 0xFF4FD8FF)),
        plan = { pl ->
            pl.a(TAU / max(3f, (0.01f + p("size") * 0.04f) * u), TAU * sp * t, p("start"), amt); pl.b(1f - p("flick") * (0.5f + 0.5f * osc(3)) * (0.5f + 0.5f * osc(7)), 1f / u, t, p("bar")); pl.c(i("lines").toFloat(), p("near"))
            pl.c1 = col("color"); amt > 0f
        },
        agsl = """
    float k = A.w * sm(A.z, A.z + 0.3, C.y > 0.5 ? 1.0 - d : d); float along = C.x > 0.5 ? p.x : p.y;
    float ln = 0.72 + 0.28 * sin(along * A.x + A.y);
    float q = (fract(along * B.y + B.z) - 0.5) * 9.0; float bar = exp(-q * q);
    float v = (0.25 + 0.95 * lumOf(s)) * ln + bar * B.w;
    float4 o = tint(s, c1.rgb * v, k);
    return o * (1.0 - k * (1.0 - 0.72 * B.x));""",
    ) {
        val k = a[3] * sm(a[2], a[2] + 0.3f, if (c[1] > 0.5f) 1f - d else d); val along = if (c[0] > 0.5f) x else y
        val ln = 0.72f + 0.28f * sin(along * a[0] + a[1])
        val q = (fr(along * b[1] + b[2]) - 0.5f) * 9f
        val v = (0.25f + 0.95f * lum()) * ln + exp(-q * q) * b[3]
        tint(c1[0] * v, c1[1] * v, c1[2] * v, k)
        fade(1f - k * (1f - 0.72f * b[0]))
    }
}

private val DIR12 = FloatArray(24) { val an = it / 2 * 0.5235988f; if (it % 2 == 0) cos(an) else sin(an) }
internal val DEPTH_HEAT = floatArrayOf(0.03f, 0.02f, 0.2f, 0.35f, 0.05f, 0.6f, 0.9f, 0.15f, 0.35f, 1f, 0.5f, 0.05f, 1f, 0.9f, 0.2f, 1f, 1f, 1f)

internal fun DepthReg.depthMoves() {
    fx(
        EffectType.DEPTH_WIGGLE, "3D wiggle", "The view swings from side to side: near things slide more than far ones.",
        listOf(s.amount("Swing", 0.5f), s.focus(0.45f, "focus", "Stands still at"), s.f("up", "Up and down too", 0f, 1f, 0.3f, TrackHint.HEIGHT), s.cycles("Swings / loop", 1, 8, 1), s.turnedBy("Swing direction"), s.ch("motion", "Motion", 0, "Smooth", "Two pictures", "Three pictures")), clip = false,
        plan = { pl ->
            val motion = i("motion")
            fun held(v: Float) = when (motion) { 0 -> v; 1 -> if (v >= -0.001f) 1f else -1f; else -> if (v > 0.5f) 1f else if (v < -0.5f) -1f else 0f }
            val ph = if (motion == 0) 0f else 0.125f // no jump right at the seam
            val sx = amt * 0.32f * u * held(osc(n, ph)); val sy = amt * 0.32f * u * p("up") * held(osc(n, 0.25f + ph))
            val an = Math.toRadians(p("turn").toDouble()).toFloat(); val co = cos(an); val si = sin(an)
            pl.a(sx * co - sy * si, sx * si + sy * co, p("focus")); amt > 0f
        },
        agsl = """
    float2 q = p;
    for (int i = 0; i < 6; i++) q = p + A.xy * (zz(q) - A.z);
    return S(q);""",
    ) {
        var qx = x; var qy = y
        for (i in 0 until 6) { val k = zz(qx, qy) - a[2]; qx = x + a[0] * k; qy = y + a[1] * k }
        take(qx, qy)
    }
    fx(
        EffectType.DEPTH_DOLLY, "Dolly zoom", "The front grows while the back shrinks, and back again.",
        listOf(s.amount(def = 0.5f), s.focus(0.45f, "focus", "Stands still at"), s.cycles("Moves / loop", 1, 6, 1), s.f("bias", "More in than out", -1f, 1f, 0f), s.f("slide", "Slides sideways too", -1f, 1f, 0f)), clip = false, anchor = "Center",
        plan = { pl -> pl.a(amt * 1.9f * (osc(n) + p("bias")), p("focus"), p("slide") * 0.3f * u * osc(n)); amt > 0f },
        agsl = """
    float2 q = p;
    for (int i = 0; i < 6; i++) { float z = A.y - zz(q); q = ctr + (p - ctr) / max(0.3, 1.0 + A.x * z); q.x -= A.z * z; }
    return S(q);""",
    ) {
        var qx = x; var qy = y
        for (i in 0 until 6) { val dz = a[1] - zz(qx, qy); val k = max(0.3f, 1f + a[0] * dz); qx = g.cx + (x - g.cx) / k - a[2] * dz; qy = g.cy + (y - g.cy) / k }
        take(qx, qy)
    }
    fx(
        EffectType.DEPTH_TWIST, "Depth twist", "Near and far turn in opposite directions around the middle.",
        listOf(s.amount("Turn", 0.45f), s.focus(0.45f, "focus", "Stands still at"), s.size("Reach", 0.7f), s.cycles("Twists / loop", 1, 6, 1), s.f("bias", "Turned to one side", -1f, 1f, 0f), s.f("pull", "Zooms too", -1f, 1f, 0f)), clip = false, anchor = "Center",
        plan = { pl -> pl.a(amt * 2.6f * (osc(n) + p("bias")), p("focus"), (0.2f + p("size") * 0.8f) * u, p("pull") * 1.2f * osc(n)); amt > 0f },
        agsl = """
    float2 v = p - ctr; float2 q = p;
    float k = 1.0 - sm(0.0, 1.0, length(v) / A.z);
    for (int i = 0; i < 6; i++) { float z = zz(q) - A.y; float an = A.x * z * k; q = ctr + max(0.3, 1.0 + A.w * z * k) * float2(v.x * cos(an) - v.y * sin(an), v.x * sin(an) + v.y * cos(an)); }
    return S(q);""",
    ) {
        val vx = x - g.cx; val vy = y - g.cy; var qx = x; var qy = y
        val k = 1f - sm(0f, 1f, sqrt(vx * vx + vy * vy) / a[2])
        for (i in 0 until 6) { val dz = (zz(qx, qy) - a[1]); val an = a[0] * dz * k; val zo = max(0.3f, 1f + a[3] * dz * k); val co = cos(an); val si = sin(an); if (a[3] == 0f) { qx = g.cx + vx * co - vy * si; qy = g.cy + vx * si + vy * co } else { qx = g.cx + (vx * co - vy * si) * zo; qy = g.cy + (vx * si + vy * co) * zo } }
        take(qx, qy)
    }
    fx(
        EffectType.DEPTH_REVEAL, "Depth reveal", "The scene builds up from front to back, or from back to front, and goes the same way.",
        s.reveal(s.ch("from", "Starts with", 0, "The front", "The back"), s.soft(0.25f), s.f("edge", "Glowing edge", 0f, 1f, 0.6f), s.goesOut(), s.n("steps", "Layers (0 = smooth)", 0, 12, 0, TrackHint.PLAIN), s.f("rough", "Ragged edge", 0f, 1f, 0f)), listOf(s.col("color", "Edge", 0xFF8FE9FF)),
        plan = { pl -> val so = 0.03f + p("soft") * 0.4f; pl.a(rev.first * (1f + so), so, if ((i("from") == 1) != (i("out") == 1 && !rev.second)) 1f else 0f, p("edge")); pl.b(i("steps").toFloat(), p("rough") * 0.5f, 1f / (0.08f * u)); pl.c1 = col("color"); true },
        agsl = """
    float o = clamp((d - 0.5) * 1.7 + 0.5, 0.0, 1.0); if (A.z > 0.5) o = 1.0 - o;
    if (B.x > 0.5) o = floor(o * B.x + 0.5) / B.x;
    if (B.y > 0.0) o = clamp(o + (gnoise((p.x - ctr.x) * B.z, (p.y - ctr.y) * B.z, 6.0) - 0.5) * B.y, 0.0, 1.0);
    float k = clamp((A.x - o) / A.y, 0.0, 1.0);
    return tint(s, c1.rgb, A.w * (1.0 - k)) * sm(0.0, 1.0, k);""",
    ) {
        var o = cl((d - 0.5f) * 1.7f + 0.5f); if (a[2] > 0.5f) o = 1f - o
        if (b[0] > 0.5f) o = floor(o * b[0] + 0.5f) / b[0]
        if (b[1] > 0f) o = cl(o + (g.noise((x - g.cx) * b[2], (y - g.cy) * b[2], 6) - 0.5f) * b[1])
        val k = cl((a[0] - o) / a[1])
        tint(c1, a[3] * (1f - k)); fade(sm(0f, 1f, k))
    }
    fx(
        EffectType.DEPTH_DISSOLVE, "Distance burns away", "The furthest things crumble first; their edges glow.",
        listOf(s.amount("How far it goes", 0.8f), s.size("Crumbs", 0.35f), s.cycles("Times / loop", 1, 6, 1), s.seed(), s.ch("from", "Crumbles first", 0, "The distance", "What is near"), s.f("glow", "Glowing edge", 0f, 0.6f, 0.14f, TrackHint.WIDTH)), listOf(s.col("color", "Embers", 0xFFFF7A1A)),
        plan = { pl -> pl.a(amt * 1.35f * pulse(n), (0.02f + p("size") * 0.14f) * u, p("from"), p("glow")); pl.c1 = col("color"); amt > 0f },
        agsl = """
    float v = gfbm((p.x - ctr.x) / A.y, (p.y - ctr.y) / A.y, 4.0) - sm(0.1, 0.95, A.z > 0.5 ? 1.0 - d : d) * A.x + 0.12;
    float4 o = tint(s, c1.rgb, A.x > 0.02 && A.w > 0.005 ? 1.0 - sm(0.0, A.w, v) : 0.0);
    return o * sm(-0.02, 0.02, v);""",
    ) {
        val v = g.fbm((x - g.cx) / a[1], (y - g.cy) / a[1], 4) - sm(0.1f, 0.95f, if (a[2] > 0.5f) 1f - d else d) * a[0] + 0.12f
        if (a[0] > 0.02f && a[3] > 0.005f) tint(c1, 1f - sm(0f, a[3], v))
        fade(sm(-0.02f, 0.02f, v))
    }
    fx(
        EffectType.DEPTH_RUSH, "Speed rush", "The distance streaks past as if you were racing in; what is near stays sharp.",
        listOf(s.amount("Speed", 0.65f), s.f("start", "Starts at", 0f, 1f, 0.2f, TrackHint.WIDTH), s.cycles("Surges / loop", 2, 8), s.ch("dir", "Streaks", 0, "Toward the middle", "Round the middle", "Straight"), s.ang("angle", "Direction", 0f).copy(visible = { k -> Math.round(k("dir")) == 2 }), s.b("near", "What is near streaks", false)), clip = false, anchor = "Center",
        plan = { pl -> pl.a(amt * 0.45f * (if (sp == 0) 1f else 0.55f + 0.45f * pulse()), p("start"), i("dir").toFloat(), p("near")); val an = Math.toRadians(p("angle").toDouble()).toFloat(); pl.b(cos(an) * u * 0.5f, sin(an) * u * 0.5f); amt > 0f },
        agsl = """
    float k = A.x * sm(A.y, A.y + 0.45, A.w > 0.5 ? 1.0 - d : d);
    if (k < 0.002) return s;
    float4 o = float4(0.0); float w = 0.0;
    for (int i = 0; i < 20; i++) {
        float j = k * (float(i) / 20.0); float2 q = p + (ctr - p) * k * (float(i) / 20.0);
        if (A.z > 1.5) q = p + B.xy * j;
        else if (A.z > 0.5) { float2 v = p - ctr; float co = cos(j); float si = sin(j); q = ctr + float2(v.x * co - v.y * si, v.x * si + v.y * co); }
        if (zz(q) < d - 0.06) continue;
        o += S(q); w += 1.0;
    }
    return w > 0.0 ? o / w : s;""",
    ) {
        val k = a[0] * sm(a[1], a[1] + 0.45f, if (a[3] > 0.5f) 1f - d else d); val dir = a[2].toInt()
        if (k >= 0.002f) {
            var wr = 0f; var wg = 0f; var wb = 0f; var wa = 0f; var w = 0f
            for (i in 0 until 20) {
                val qx: Float; val qy: Float
                if (dir == 0) { qx = x + (g.cx - x) * k * i / 20f; qy = y + (g.cy - y) * k * i / 20f }
                else if (dir == 1) { val j = k * i / 20f; val co = cos(j); val si = sin(j); val vx = x - g.cx; val vy = y - g.cy; qx = g.cx + vx * co - vy * si; qy = g.cy + vx * si + vy * co }
                else { val j = k * i / 20f; qx = x + b[0] * j; qy = y + b[1] * j }
                if (zz(qx, qy) < d - 0.06f) continue
                smp(qx, qy); wr += sr; wg += sg; wb += sb; wa += sa; w += 1f
            }
            if (w > 0f) { r = wr / w; gr = wg / w; bl = wb / w; al = wa / w }
        }
    }
    fx(
        EffectType.DEPTH_SHOCKWAVE, "Depth shockwave", "A wave runs from the front to the back and bends each layer as it passes.",
        listOf(s.amount("Bend", 0.6f), s.size("Ripple size", 0.35f), s.cycles("Waves / loop", 1, 6, 1), s.ch("from", "Runs", 0, "Front to back", "Back to front"), s.f("wide", "Wave width", 0.05f, 0.7f, 0.2f, TrackHint.WIDTH), s.f("shine", "Shine", 0f, 1f, 0.35f)), listOf(s.col("color", "Shine", 0xFFFFFFFF)), clip = false, anchor = "Center",
        plan = { pl ->
            // a wide wave starts and ends further out, so it is out of sight there
            val e = max(0f, p("wide") - 0.2f) * 1.75f
            pl.b(p("wide"), p("shine")); pl.a(-0.35f - e + (1.75f + 2f * e) * (if (i("from") == 1) 1f - fr(n * t) else fr(n * t)), amt * 0.05f * u, TAU / ((0.05f + p("size") * 0.3f) * u), TAU * 3 * n * t); pl.c1 = col("color"); amt > 0f
        },
        agsl = """
    float q = (d - A.x) / B.x; float k = exp(-q * q);
    float2 v = p - ctr; float l = max(1.0, length(v));
    float wv = sin(l * A.z - A.w);
    float4 o = S(p + v / l * wv * A.y * k);
    return tint(o, c1.rgb, max(0.0, wv) * k * B.y);""",
    ) {
        val q = (d - a[0]) / b[0]; val k = exp(-q * q)
        val vx = x - g.cx; val vy = y - g.cy; val l = max(1f, sqrt(vx * vx + vy * vy))
        val wv = sin(l * a[2] - a[3])
        take(x + vx / l * wv * a[1] * k, y + vy / l * wv * a[1] * k)
        tint(c1, max(0f, wv) * k * b[1])
    }
    fx(
        EffectType.DEPTH_GLITCH, "Layer glitch", "The layers slip apart in jumps, each on its own, with torn color edges.",
        listOf(s.amount(def = 0.7f), s.size("Slices", 0.4f), s.cycles("Jumps / loop", 4, 12, 1), s.seed(), s.ch("axis", "Slips", 0, "Sideways", "Up and down"), s.f("split", "Color split", 0f, 4f, 1f, TrackHint.WIDTH, "×%.1f"), s.n("layers", "Layers", 2, 16, 7, TrackHint.PLAIN)), clip = false,
        plan = { pl -> pl.a(amt, max(2f, (0.03f + p("size") * 0.2f) * u), (step(n * 2) % (n * 2)).toFloat(), 0.2f * u); pl.b(i("axis").toFloat(), p("split"), i("layers").toFloat()); amt > 0f },
        agsl = """
    float band = floor(d * B.z + 0.5); float row = floor((B.x > 0.5 ? p.x - ctr.x : p.y - ctr.y) / A.y);
    if (ghash(band, A.z, 1.0) > A.x * 0.9) return s;
    float off = (ghash(band, A.z, 2.0) - 0.5) * A.w * A.x + (ghash(row, A.z, 3.0) > 0.7 ? (ghash(row, band, A.z + 4.0) - 0.5) * A.w * A.x : 0.0);
    float2 ax = B.x > 0.5 ? float2(0.0, 1.0) : float2(1.0, 0.0);
    float4 a = S(p + ax * off); float4 b = S(p + ax * (off * (1.0 + 0.25 * B.y) + B.y)); float4 c = S(p + ax * (off * (1.0 - 0.25 * B.y) - B.y));
    return float4(b.r, a.g, c.b, max(a.a, max(b.a, c.a)));""",
    ) {
        val band = floor(d * b[2] + 0.5f).toInt(); val row = floor((if (b[0] > 0.5f) x - g.cx else y - g.cy) / a[1]).toInt(); val st = a[2].toInt()
        if (g.hash(band, st, 1) <= a[0] * 0.9f) {
            val off = (g.hash(band, st, 2) - 0.5f) * a[3] * a[0] + if (g.hash(row, st, 3) > 0.7f) (g.hash(row, band, st + 4) - 0.5f) * a[3] * a[0] else 0f
            val o1 = off * (1f + 0.25f * b[1]); val o2 = off * (1f - 0.25f * b[1]); val down = b[0] > 0.5f
            if (down) smp(x, y + o1 + b[1]) else smp(x + o1 + b[1], y); val r1 = sr; val a1 = sa
            if (down) smp(x, y + o2 - b[1]) else smp(x + o2 - b[1], y); val b1 = sb; val a2 = sa
            if (down) smp(x, y + off) else smp(x + off, y); r = r1; gr = sg; bl = b1; al = max(sa, max(a1, a2))
        }
    }
}
