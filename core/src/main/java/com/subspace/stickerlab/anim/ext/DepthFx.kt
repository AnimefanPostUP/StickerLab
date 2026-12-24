package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModType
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
private const val GOLD = 2.3999632f

// ---- blur by depth (shared by Depth of field, Focus pull, Bokeh, Miniature) ----------------------

/** A = focus, sharp half width, radius, highlights; B.x = six-sided. */
private const val DOF = """
    float R = A.z;
    float cc = R * clamp((abs(d - A.x) - A.y) / 0.25, 0.0, 1.0);
    float4 sum = s; float w = 1.0;
    for (int i = 1; i <= 44; i++) {
        float f = float(i);
        float rad = R * sqrt(f / 44.0); float an = f * 2.3999632;
        float rr = B.x > 0.5 ? rad * 0.8660254 / cos(mod(an, 1.0471976) - 0.5235988) : rad;
        float2 q = p + rr * float2(cos(an), sin(an));
        float tz = zz(q);
        float tc = R * clamp((abs(tz - A.x) - A.y) / 0.25, 0.0, 1.0);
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
    val rr0 = a[2]
    fun coc(v: Float) = rr0 * cl((abs(v - a[0]) - a[1]) / 0.25f)
    val cc = coc(d)
    var wr = r; var wg = gr; var wb = bl; var wa = al; var w = 1f
    for (i in 1..44) {
        val rad = rr0 * SPIRAL[i * 3]
        val rr = if (b[0] > 0.5f) rad * SPIRAL6[i] else rad
        val qx = x + rr * SPIRAL[i * 3 + 1]; val qy = y + rr * SPIRAL[i * 3 + 2]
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
        ModType.DEPTH_FIELD, "Depth of field", "Sharp at the focus distance, blurred nearer and further away, like a camera lens.",
        listOf(s.focus(0.38f), s.sharp(0.1f), s.size("Blur", 0.4f)), clip = false,
        plan = { pl -> pl.a(p("focus"), p("range") * 0.3f, radius()); true },
        agsl = "$DOF    return o;",
    ) { dof() }
    fx(
        ModType.DEPTH_FOCUS_PULL, "Focus pull", "The focus moves between two distances and back: first the front is sharp, then the back.",
        listOf(s.focus(0.25f, "from", "First focus"), s.focus(0.85f, "to", "Second focus"), s.sharp(0.1f), s.size("Blur", 0.45f), s.cycles("Pulls / loop", min = 1), s.hold(0.4f)), clip = false,
        plan = { pl ->
            val h = p("hold") * 0.48f
            pl.a(lerp(p("from"), p("to"), sm(h, 1f - h, pulse(n))), p("range") * 0.3f, radius()); true
        },
        agsl = "$DOF    return o;",
    ) { dof() }
    fx(
        ModType.DEPTH_BOKEH, "Bokeh lights", "Out-of-focus lights open into six-sided discs; the focus breathes.",
        listOf(s.focus(0.3f), s.sharp(0.1f), s.size("Disc size", 0.6f), s.amount("Bright discs", 0.7f), s.cycles("Breaths / loop")), clip = false,
        plan = { pl -> pl.a(p("focus"), p("range") * 0.3f, radius(0.07f) * (if (sp == 0) 1f else 0.7f + 0.3f * pulse()), amt); pl.b(1f); true },
        agsl = "$DOF    return o;",
    ) { dof() }
    fx(
        ModType.DEPTH_MINIATURE, "Miniature", "A thin sharp slice and strong colors: the scene looks like a small model.",
        listOf(s.focus(0.35f), s.sharp(0.05f), s.size("Blur", 0.55f), s.amount("Toy colors", 0.7f)), clip = false,
        plan = { pl -> pl.a(p("focus"), p("range") * 0.2f, radius()); pl.b(0f, amt); true },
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
        ModType.DEPTH_FOG, "Distance fog", "The further away, the more it disappears in fog. Turn off \"Clip\" to fill the empty parts too.",
        listOf(s.amount("Thickness", 0.75f), s.f("start", "Starts at", 0f, 1f, 0.2f, TrackHint.WIDTH), s.f("dens", "Closes in", 0f, 1f, 0.4f), s.cycles("Breaths / loop")),
        listOf(s.col("color", "Fog", 0xFFC9D6E8)),
        plan = { pl -> pl.a(p("start"), 0.8f + p("dens") * 9f, amt * (if (sp == 0) 1f else 0.8f + 0.2f * pulse())); pl.c1 = col("color"); amt > 0f },
        agsl = "    return cover(s, c1.rgb, A.z * (1.0 - exp(-A.y * max(0.0, d - A.x))));",
    ) { cover(c1, a[2] * (1f - exp(-a[1] * max(0f, d - a[0])))) }
    fx(
        ModType.DEPTH_FOG_ROLL, "Rolling fog", "Banks of fog drift between the layers, thicker further away.",
        listOf(s.amount("Thickness", 0.85f), s.size("Bank size", 0.5f), s.f("start", "Starts at", 0f, 1f, 0.15f, TrackHint.WIDTH), s.cycles("Drifts / loop"), s.seed()),
        listOf(s.col("color", "Fog", 0xFFDDE6F2)),
        plan = { pl -> pl.a(p("start"), 5f, amt, (0.08f + p("size") * 0.4f) * u); pl.b(0.9f * cos(TAU * sp * t), 0.9f * sin(TAU * sp * t)); pl.c1 = col("color"); amt > 0f },
        agsl = """
    float2 q = (p - ctr) / A.w;
    float v = gfbm(q.x + B.x + d * 3.0, q.y * 1.6 + B.y, 3.0);
    return cover(s, c1.rgb, A.z * (1.0 - exp(-A.y * max(0.0, d - A.x))) * sm(0.2, 0.62, v));""",
    ) {
        val qx = (x - g.cx) / a[3]; val qy = (y - g.cy) / a[3]
        cover(c1, a[2] * (1f - exp(-a[1] * max(0f, d - a[0]))) * sm(0.2f, 0.62f, g.fbm(qx + b[0] + d * 3f, qy * 1.6f + b[1], 3)))
    }
    fx(
        ModType.DEPTH_GROUND_MIST, "Ground mist", "Mist lies on the ground and climbs higher in the distance.",
        listOf(s.amount("Thickness", 0.85f), s.f("height", "Height", 0f, 1f, 0.45f, TrackHint.HEIGHT), s.size("Wisps", 0.4f), s.cycles("Drifts / loop"), s.seed()),
        listOf(s.col("color", "Mist", 0xFFE6EEF5)),
        plan = { pl ->
            pl.a(frame.top, frame.height(), amt, (0.06f + p("size") * 0.35f) * u)
            pl.b(0.8f * cos(TAU * sp * t), 0.8f * sin(TAU * sp * t), p("height")); pl.c1 = col("color"); amt > 0f
        },
        agsl = """
    float2 q = (p - ctr) / A.w;
    float v = gfbm(q.x * 0.6 + B.x, q.y * 1.8 + B.y, 5.0) - 0.5;
    float up = 1.0 - (p.y - A.x) / A.y;
    float top = B.z * (0.35 + 1.1 * d) + v * 0.35;
    return cover(s, c1.rgb, A.z * sm(top, top - 0.35, up) * (0.3 + 0.7 * d));""",
    ) {
        val qx = (x - g.cx) / a[3]; val qy = (y - g.cy) / a[3]
        val v = g.fbm(qx * 0.6f + b[0], qy * 1.8f + b[1], 5) - 0.5f
        val up = 1f - (y - a[0]) / a[1]
        val top = b[2] * (0.35f + 1.1f * d) + v * 0.35f
        cover(c1, a[2] * sm(top, top - 0.35f, up) * (0.3f + 0.7f * d))
    }
    fx(
        ModType.DEPTH_UNDERWATER, "Deep water", "Water swallows the red first, then everything; light ripples over what is near.",
        listOf(s.amount("Murky", 0.7f), s.f("light", "Light ripples", 0f, 1f, 0.5f), s.size("Ripple size", 0.4f), s.cycles("Ripples / loop")),
        listOf(s.col("color", "Water", 0xFF0B5C8A), s.col("glow", "Light", 0xFFBFF6FF)),
        plan = { pl -> pl.a(amt * 3.2f, p("light"), TAU / ((0.08f + p("size") * 0.25f) * u), TAU * sp * t); pl.c1 = col("color"); pl.c2 = col("glow"); true },
        agsl = """
    float k = A.x * d;
    float3 o = s.rgb * float3(exp(-1.6 * k), exp(-0.5 * k), exp(-0.3 * k));
    float4 v = tint(float4(o, s.a), c1.rgb, 1.0 - exp(-0.8 * k));
    float2 q = (p - ctr) * A.z;
    float n1 = sin(q.x + 1.6 * sin(q.y * 0.7 + A.w)); float n2 = sin(q.y * 1.1 + 1.7 * sin(q.x * 0.6 - A.w));
    float line = pow(max(0.0, 1.0 - abs(n1 + n2) * 0.5), 7.0);
    return float4(min(float3(v.a), v.rgb + c2.rgb * v.a * line * A.y * (1.0 - d)), v.a);""",
    ) {
        val k = a[0] * d
        r *= exp(-1.6f * k); gr *= exp(-0.5f * k); bl *= exp(-0.3f * k)
        tint(c1, 1f - exp(-0.8f * k))
        val qx = (x - g.cx) * a[2]; val qy = (y - g.cy) * a[2]
        val n1 = sin(qx + 1.6f * sin(qy * 0.7f + a[3])); val n2 = sin(qy * 1.1f + 1.7f * sin(qx * 0.6f - a[3]))
        val line = max(0f, 1f - abs(n1 + n2) * 0.5f).pow(7) * a[1] * (1f - d) * al
        r = min(al, r + c2[0] * line); gr = min(al, gr + c2[1] * line); bl = min(al, bl + c2[2] * line)
    }
    fx(
        ModType.DEPTH_HEAT_HAZE, "Heat haze", "Hot air shimmers in front of the distance; what is near stays still.",
        listOf(s.amount("Shimmer", 0.6f), s.size("Wave size", 0.35f), s.f("start", "Starts at", 0f, 1f, 0.25f, TrackHint.WIDTH), s.cycles("Waves / loop", 2, 8, 1)),
        plan = { pl -> pl.a(amt * 0.03f * u, TAU / ((0.03f + p("size") * 0.2f) * u), p("start"), TAU * n * t); amt > 0f },
        agsl = """
    float k = A.x * sm(A.z, A.z + 0.5, d);
    float2 q = p + k * float2(sin(p.y * A.y + A.w) + 0.5 * sin(p.y * A.y * 2.3 - 2.0 * A.w), 0.6 * cos(p.x * A.y * 0.7 + A.w));
    return zz(q) < d - 0.05 ? s : S(q);""", clip = false,
    ) {
        val k = a[0] * sm(a[2], a[2] + 0.5f, d)
        val qx = x + k * (sin(y * a[1] + a[3]) + 0.5f * sin(y * a[1] * 2.3f - 2f * a[3])); val qy = y + k * 0.6f * cos(x * a[1] * 0.7f + a[3])
        if (zz(qx, qy) >= d - 0.05f) take(qx, qy)
    }
    fx(
        ModType.DEPTH_MISTY_LAYERS, "Misty hills", "Every distance gets its own even tone, like mountain ranges in the morning.",
        listOf(s.amount(def = 0.85f), s.n("steps", "Tones", 2, 12, 5, TrackHint.WIDTH), s.cycles("Dawn / loop")),
        listOf(s.col("near", "Near", 0xFF24365C), s.col("far", "Far", 0xFFF3D9C8)),
        plan = { pl -> pl.a(i("steps").toFloat(), amt, if (sp == 0) 0f else 0.12f * osc(sp)); pl.c1 = col("near"); pl.c2 = col("far"); amt > 0f },
        agsl = """
    float k = floor(d * A.x + 0.5) / A.x;
    return tint(s, mix(c1.rgb, c2.rgb, clamp(k + A.z, 0.0, 1.0)) * (0.8 + 0.4 * lumOf(s)), A.y * (0.45 + 0.55 * k));""",
    ) {
        val k = floor(d * a[0] + 0.5f) / a[0]; val q = cl(k + a[2]); val l = 0.8f + 0.4f * lum()
        tint(lerp(c1[0], c2[0], q) * l, lerp(c1[1], c2[1], q) * l, lerp(c1[2], c2[2], q) * l, a[1] * (0.45f + 0.55f * k))
    }
}

internal fun DepthReg.depthLight() {
    fx(
        ModType.DEPTH_RIM, "Layer rim light", "The edge of everything near is lit where something further away is behind it.",
        listOf(s.amount(def = 0.9f), s.size("Width", 0.35f), s.ang("angle", "Light from", -60f), s.cycles("Turns / loop")),
        listOf(s.col("color", "Light", 0xFFFFE2A8)),
        plan = { pl -> val an = Math.toRadians(p("angle").toDouble()).toFloat() + TAU * sp * t; pl.a((0.01f + p("size") * 0.06f) * u, cos(an), sin(an), amt * 1.3f); pl.c1 = col("color"); amt > 0f },
        agsl = """
    float m = 0.0;
    for (int i = 1; i <= 8; i++) {
        float k = float(i) / 8.0;
        m = max(m, sm(0.02, 0.1, zz(p + A.yz * A.x * k) - d) * (1.0 - k * 0.85));
    }
    return float4(min(float3(s.a), s.rgb + c1.rgb * s.a * m * A.w), s.a);""",
    ) {
        var m = 0f
        for (i in 1..8) { val k = i / 8f; m = max(m, sm(0.02f, 0.1f, zz(x + a[1] * a[0] * k, y + a[2] * a[0] * k) - d) * (1f - k * 0.85f)) }
        val k = m * a[3] * al
        r = min(al, r + c1[0] * k); gr = min(al, gr + c1[1] * k); bl = min(al, bl + c1[2] * k)
    }
    /** How much nearer things around a point cover it: A.x radius. */
    val around = """
    float m = 0.0; float w = 0.0;
    for (int i = 1; i <= 28; i++) {
        float f = float(i) / 28.0; float an = float(i) * 2.3999632;
        float k = 1.0 - f * 0.8;
        m += k * clamp((d - zz(p + A.x * f * float2(cos(an), sin(an))) - 0.02) / 0.12, 0.0, 1.0); w += k;
    }
    m /= w;
"""
    fun Dz.around(): Float {
        var m = 0f; var w = 0f
        for (i in 1..28) {
            val f = i / 28f; val k = 1f - f * 0.8f
            m += k * cl((d - zz(x + a[0] * f * SPIRAL[i * 3 + 1], y + a[0] * f * SPIRAL[i * 3 + 2]) - 0.02f) / 0.12f); w += k
        }
        return m / w
    }
    fx(
        ModType.DEPTH_CONTACT, "Contact shadow", "Soft shade where something near touches what is behind it.",
        listOf(s.amount(def = 0.8f), s.size("Reach", 0.35f)), listOf(s.col("color", "Shade", 0xFF0A0A1E)),
        plan = { pl -> pl.a((0.01f + p("size") * 0.12f) * u, amt * 1.7f); pl.c1 = col("color"); amt > 0f },
        agsl = "$around    return cover(s, c1.rgb, m * A.y);", clip = false,
    ) { cover(c1, around() * a[1]) }
    fx(
        ModType.DEPTH_BACK_GLOW, "Glow between layers", "Colored light shines out from behind everything near onto what is further away.",
        listOf(s.amount(def = 0.85f), s.size("Reach", 0.5f), s.cycles("Pulses / loop")), listOf(s.col("color", "Glow", 0xFFFF4FD8)),
        plan = { pl -> pl.a((0.02f + p("size") * 0.16f) * u, amt * 1.9f * (if (sp == 0) 1f else 0.55f + 0.45f * pulse())); pl.c1 = col("color"); amt > 0f },
        agsl = "$around    return light(s, c1.rgb, m * A.y);", clip = false,
    ) { light(c1, around() * a[1]) }
    fx(
        ModType.DEPTH_SHADOWS, "Layer shadows", "Every layer throws a shadow onto the ones behind it: longer, the further they are apart.",
        listOf(s.amount(def = 0.6f), s.size("Length", 0.45f), s.ang("angle", "Falls toward", 50f), s.soft(0.4f), s.cycles("Sun swings / loop")),
        listOf(s.col("color", "Shadow", 0xFF10102A)),
        plan = { pl ->
            val an = Math.toRadians((p("angle") + if (sp == 0) 0f else 30f * osc(sp)).toDouble()).toFloat()
            pl.a(cos(an), sin(an), (0.02f + p("size") * 0.3f) * u, amt); pl.b(8f - 6.5f * p("soft")); pl.c1 = col("color"); amt > 0f
        },
        agsl = """
    float m = 0.0;
    for (int i = 1; i <= 24; i++) {
        float f = float(i) / 24.0;
        float df = d - zz(p - A.xy * A.z * f);
        if (df > 0.03) m = max(m, clamp((df / 0.6 - f) * B.x + 0.3, 0.0, 1.0));
    }
    return cover(s, c1.rgb, m * A.w);""", clip = false,
    ) {
        var m = 0f
        for (i in 1..24) {
            val f = i / 24f
            val df = d - zz(x - a[0] * a[2] * f, y - a[1] * a[2] * f)
            if (df > 0.03f) m = max(m, cl((df / 0.6f - f) * b[0] + 0.3f))
        }
        cover(c1, m * a[3])
    }
    fx(
        ModType.DEPTH_LAMP, "Lamp through depth", "A lamp travels from the front to the back and lights the layers it passes.",
        listOf(s.amount("Darkness", 0.75f), s.size("Lamp reach", 0.6f), s.f("slice", "Depth reach", 0f, 1f, 0.35f, TrackHint.WIDTH), s.cycles("Trips / loop", 1, 6, 1)),
        listOf(s.col("color", "Lamp", 0xFFFFD27A)), anchor = "Center",
        plan = { pl -> pl.a(0.5f - 0.42f * cos(TAU * n * t), 0.08f + p("slice") * 0.35f, (0.15f + p("size") * 0.8f) * u, amt); pl.c1 = col("color"); true },
        agsl = """
    float q = (d - A.x) / A.y;
    float l = exp(-q * q) * (1.0 - sm(0.1, 1.0, length(p - ctr) / A.z));
    float4 o = mulc(s, 1.0 - A.w * (1.0 - l));
    return float4(min(float3(s.a), o.rgb + c1.rgb * s.a * l * 0.45), s.a);""",
    ) {
        val q = (d - a[0]) / a[1]
        val dx = x - g.cx; val dy = y - g.cy
        val l = exp(-q * q) * (1f - sm(0.1f, 1f, sqrt(dx * dx + dy * dy) / a[2]))
        mul(1f - a[3] * (1f - l))
        val k = l * 0.45f * al
        r = min(al, r + c1[0] * k); gr = min(al, gr + c1[1] * k); bl = min(al, bl + c1[2] * k)
    }
    fx(
        ModType.DEPTH_SHAFTS, "Light shafts", "Light from far behind streams past everything near and draws long rays.",
        listOf(s.amount(def = 0.8f), s.size("Ray length", 0.7f), s.f("thr", "Blocks up to", 0f, 1f, 0.6f, TrackHint.WIDTH), s.cycles("Shimmers / loop", 2), s.seed()),
        listOf(s.col("color", "Light", 0xFFFFE9B0)), clip = false, anchor = "Top center",
        plan = { pl ->
            val q = anchorAt(0.5f, 0.05f)
            pl.a(q.x, q.y, 0.35f + 0.6f * p("size"), p("thr")); pl.b(amt, 0.7f * cos(TAU * sp * t), 0.7f * sin(TAU * sp * t), u * 1.1f); pl.c1 = col("color"); amt > 0f
        },
        agsl = """
    float2 v = (A.xy - p) * A.z; float m = 0.0; float k = 1.0; float w = 0.0;
    for (int i = 1; i <= 30; i++) {
        m += k * sm(A.w - 0.08, A.w + 0.08, zz(p + v * (float(i) / 30.0))); w += k; k *= 0.96;
    }
    m = pow(m / w, 2.2);
    float2 n = normalize(p - A.xy + 0.001);
    float ray = 0.35 + 1.1 * gnoise(n.x * 7.0 + B.y, n.y * 7.0 + B.z, 2.0);
    float o = B.x * m * ray * (1.0 - sm(0.1, 1.0, length(p - A.xy) / B.w));
    return light(s, c1.rgb, o * 0.8);""",
    ) {
        val vx = (a[0] - x) * a[2]; val vy = (a[1] - y) * a[2]
        var m = 0f; var k = 1f; var w = 0f
        for (i in 1..30) { m += k * sm(a[3] - 0.08f, a[3] + 0.08f, zz(x + vx * i / 30f, y + vy * i / 30f)); w += k; k *= 0.96f }
        m = (m / w).pow(2.2f)
        val dx = x - a[0] + 0.001f; val dy = y - a[1] + 0.001f; val l = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-3f)
        val ray = 0.35f + 1.1f * g.noise(dx / l * 7f + b[1], dy / l * 7f + b[2], 2)
        light(c1, b[0] * m * ray * (1f - sm(0.1f, 1f, l / b[3])) * 0.8f)
    }
    fx(
        ModType.DEPTH_NEON, "Neon gaps", "Neon light runs along every jump in depth, its color turning.",
        listOf(s.amount("Glow", 0.8f), s.size("Line width", 0.35f), s.cycles("Color turns / loop"), s.f("spread", "Colors", 0f, 1f, 0.4f)), clip = false,
        plan = { pl -> pl.a((0.003f + p("size") * 0.012f) * u, (0.02f + p("size") * 0.06f) * u, amt, sp * t); pl.b(p("spread") * 1.5f / u, p("spread") * 2f); amt > 0f },
        agsl = """
    float line = sm(0.02, 0.07, stepz(p, A.x));
    float gl = 0.0;
    for (int i = 1; i <= 16; i++) {
        float f = float(i) / 16.0; float an = float(i) * 2.3999632;
        gl += sm(0.02, 0.07, stepz(p + A.y * f * float2(cos(an), sin(an)), A.x)) * (1.1 - f);
    }
    float3 c = hue(A.w + (p.x - p.y) * B.x + d * B.y);
    return light(light(s, c, gl / 16.0 * 2.2 * A.z), mix(c, float3(1.0), 0.6), line * min(1.0, A.z * 1.4));""",
    ) {
        val line = sm(0.02f, 0.07f, step(x, y, a[0]))
        var gl = 0f
        for (i in 1..16) { val f = i / 16f; gl += sm(0.02f, 0.07f, step(x + a[1] * f * SPIRAL[i * 3 + 1], y + a[1] * f * SPIRAL[i * 3 + 2], a[0])) * (1.1f - f) }
        val c = hue(a[3] + (x - y) * b[0] + d * b[1])
        light(c, gl / 16f * 2.2f * a[2])
        light(lerp(c[0], 1f, 0.6f), lerp(c[1], 1f, 0.6f), lerp(c[2], 1f, 0.6f), line * min(1f, a[2] * 1.4f))
    }
    fx(
        ModType.DEPTH_FLASHLIGHT, "Camera flash light", "Lit from the camera: near is bright, the distance sinks into the dark. It flickers.",
        listOf(s.amount(def = 0.8f), s.f("reach", "Reach", 0f, 1f, 0.4f, TrackHint.WIDTH), s.f("flick", "Flicker", 0f, 1f, 0.3f), s.cycles("Flickers / loop", 3, 8)),
        listOf(s.col("color", "Light", 0xFFFFF4DC)),
        plan = { pl -> pl.a(2f + (1f - p("reach")) * 6f, amt, 1f - p("flick") * (0.5f + 0.5f * tnoise(max(1, sp), 0.3f)) * (if (sp == 0) 0f else 1f)); pl.c1 = col("color"); amt > 0f },
        agsl = """
    float l = exp(-A.x * d * d) * A.z;
    float4 o = mulc(s, mix(1.0, l * 1.55, A.y));
    return tint(o, c1.rgb, 0.18 * l * A.y);""",
    ) { val l = exp(-a[0] * d * d) * a[2]; mul(lerp(1f, l * 1.55f, a[1])); tint(c1, 0.18f * l * a[1]) }
    fx(
        ModType.DEPTH_LIGHTNING, "Storm behind", "Lightning lights up the distance; for a moment everything near is a dark silhouette.",
        listOf(s.amount(def = 0.9f), s.cycles("Strikes / loop", 2, 6, 1), s.f("dark", "Night", 0f, 1f, 0.45f)),
        listOf(s.col("color", "Flash", 0xFFDDE8FF)),
        plan = { pl ->
            val ph = fr(t * n)
            // a strike with a second one right after it, gone before the next
            val e = if (ph < 0.25f) 0f else exp(-(ph - 0.25f) * 14f) + (if (ph < 0.36f) 0f else 0.8f * exp(-(ph - 0.36f) * 9f))
            pl.a(amt * cl(e * (1f - sm(0.85f, 1f, ph))), p("dark") * 0.7f); pl.c1 = col("color"); true
        },
        agsl = """
    float far = sm(0.3, 0.8, d);
    float4 o = mulc(s, (1.0 - A.y) * (1.0 - A.x * 0.75 * (1.0 - far)));
    return cover(o, c1.rgb, A.x * far);""",
    ) { val far = sm(0.3f, 0.8f, d); mul((1f - a[1]) * (1f - a[0] * 0.75f * (1f - far))); cover(c1, a[0] * far) }
    fx(
        ModType.DEPTH_SCAN, "Depth scan", "A sheet of light passes through the scene from back to front and leaves a fading grid.",
        listOf(s.amount("Brightness", 0.9f), s.cycles("Scans / loop", 1, 6, 1), s.f("tilt", "Tilt", 0f, 1f, 0.45f, TrackHint.WIDTH), s.size("Grid", 0.4f)),
        listOf(s.col("color", "Light", 0xFF39FFC8)), clip = false,
        plan = { pl -> pl.a(1.35f - 2.05f * fr(n * t), amt, p("tilt") * 0.5f / frame.height(), max(3f, (0.02f + p("size") * 0.08f) * u)); pl.b(frame.centerY()); pl.c1 = col("color"); amt > 0f },
        agsl = """
    float q = d + (p.y - B.x) * A.z - A.x;
    float line = exp(-q * q * 900.0);
    float trail = q > 0.0 ? exp(-q * 7.0) : 0.0;
    float2 g2 = abs(fract((p - ctr) / A.w) - 0.5) * A.w;
    float grid = 1.0 - sm(0.4, 1.6, min(A.w * 0.5 - g2.x, A.w * 0.5 - g2.y));
    float solid = d < 0.995 ? 1.0 : 0.25;
    return light(s, c1.rgb, A.y * solid * (line + trail * (0.12 + 0.6 * grid)));""",
    ) {
        val q = d + (y - b[0]) * a[2] - a[0]
        val line = exp(-q * q * 900f); val trail = if (q > 0f) exp(-q * 7f) else 0f
        val gx = abs(fr((x - g.cx) / a[3]) - 0.5f) * a[3]; val gy = abs(fr((y - g.cy) / a[3]) - 0.5f) * a[3]
        val grid = 1f - sm(0.4f, 1.6f, min(a[3] * 0.5f - gx, a[3] * 0.5f - gy))
        light(c1, a[1] * (if (d < 0.995f) 1f else 0.25f) * (line + trail * (0.12f + 0.6f * grid)))
    }
    fx(
        ModType.DEPTH_SONAR, "Sonar pulse", "Rings of light run out from the camera into the distance and over everything they reach.",
        listOf(s.amount("Brightness", 0.85f), s.n("rings", "Rings", 1, 6, 2, TrackHint.WIDTH), s.cycles("Pulses / loop", 2, 8, 1)),
        listOf(s.col("color", "Pulse", 0xFF66F0FF)), clip = false, anchor = "Center",
        plan = { pl -> pl.a(1f / (u * 0.75f), i("rings").toFloat(), n * t, amt); pl.c1 = col("color"); amt > 0f },
        agsl = """
    float2 v = (p - ctr) * A.x;
    float l = sqrt(dot(v, v) + d * d * 1.4);
    float q = fract(l * A.y - A.z);
    float k = pow(q, 9.0) * sm(1.0, 0.96, q) * 1.5 / (0.6 + l);
    return light(s, c1.rgb, k * A.w * (d < 0.995 ? 1.0 : 0.35));""",
    ) {
        val vx = (x - g.cx) * a[0]; val vy = (y - g.cy) * a[0]
        val l = sqrt(vx * vx + vy * vy + d * d * 1.4f)
        val q = fr(l * a[1] - a[2])
        light(c1, q.pow(9) * sm(1f, 0.96f, q) * 1.5f / (0.6f + l) * a[3] * (if (d < 0.995f) 1f else 0.35f))
    }
}

internal fun DepthReg.depthLooks() {
    fx(
        ModType.DEPTH_VIEW, "Depth view", "Shows the depth itself: near in one color, far in the other.",
        listOf(s.amount("Contrast", 0.5f), s.f("mix", "Strength", 0f, 1f, 1f)), listOf(s.col("near", "Near", 0xFFFFFFFF), s.col("far", "Far", 0xFF101018)),
        plan = { pl -> pl.a(1f + amt * 3f, p("mix")); pl.c1 = col("near"); pl.c2 = col("far"); true },
        agsl = "    return tint(s, mix(c1.rgb, c2.rgb, clamp((d - 0.5) * A.x + 0.5, 0.0, 1.0)), A.y);",
    ) { val k = cl((d - 0.5f) * a[0] + 0.5f); tint(lerp(c1[0], c2[0], k), lerp(c1[1], c2[1], k), lerp(c1[2], c2[2], k), a[1]) }
    fx(
        ModType.DEPTH_GRADE, "Near & far colors", "One color cast for what is near, another for the distance: warm front, cold back.",
        listOf(s.amount(def = 0.7f), s.f("split", "Change at", 0f, 1f, 0.45f, TrackHint.WIDTH), s.soft(0.5f), s.cycles("Swaps / loop", 0)),
        listOf(s.col("near", "Near", 0xFFFFA24A), s.col("far", "Far", 0xFF3E6BFF)),
        plan = { pl -> pl.a(p("split"), 0.03f + p("soft") * 0.4f, amt, if (sp == 0) 0f else 1f - pulse()); pl.c1 = col("near"); pl.c2 = col("far"); amt > 0f },
        agsl = """
    float k = sm(A.x - A.y, A.x + A.y, d); k = mix(k, 1.0 - k, A.w);
    float3 c = mix(c1.rgb, c2.rgb, k); float l = lumOf(s);
    return tint(s, l < 0.5 ? 2.0 * l * c : 1.0 - 2.0 * (1.0 - l) * (1.0 - c), A.z * 0.75);""",
    ) {
        var k = sm(a[0] - a[1], a[0] + a[1], d); k = lerp(k, 1f - k, a[3])
        val l = lum()
        fun ch(i: Int): Float { val c = lerp(c1[i], c2[i], k); return if (l < 0.5f) 2f * l * c else 1f - 2f * (1f - l) * (1f - c) }
        tint(ch(0), ch(1), ch(2), a[2] * 0.75f)
    }
    fx(
        ModType.DEPTH_OUTLINE, "Depth outline", "A line around everything that stands in front of something else, not around its colors.",
        listOf(s.size("Line width", 0.35f), s.f("thr", "Only big steps", 0f, 1f, 0.15f), s.amount("Wobble", 0.3f), s.cycles("Redraws / loop", 4, 12)),
        listOf(s.col("color", "Line", 0xFF111118)), clip = false,
        plan = { pl -> pl.a((0.002f + p("size") * 0.02f) * u, 0.015f + p("thr") * 0.4f, amt * 0.008f * u, if (sp <= 0) 0f else step(sp) * 3.7f); pl.b(TAU / (0.05f * u)); pl.c1 = col("color"); true },
        agsl = """
    float2 q = p + A.z * float2(sin(p.y * B.x + A.w) + sin(p.y * B.x * 0.37 + A.w * 2.1), cos(p.x * B.x * 1.1 - A.w));
    float m = zz(q); float e = 0.0;
    for (int i = 0; i < 12; i++) { float an = float(i) * 0.5235988; e = max(e, abs(zz(q + A.x * float2(cos(an), sin(an))) - m)); }
    return cover(s, c1.rgb, sm(A.y, A.y * 1.8 + 0.01, e));""",
    ) {
        val qx = x + a[2] * (sin(y * b[0] + a[3]) + sin(y * b[0] * 0.37f + a[3] * 2.1f)); val qy = y + a[2] * cos(x * b[0] * 1.1f - a[3])
        val m = zz(qx, qy); var e = 0f
        for (i in 0 until 12) e = max(e, abs(zz(qx + a[0] * DIR12[i * 2], qy + a[0] * DIR12[i * 2 + 1]) - m))
        cover(c1, sm(a[1], a[1] * 1.8f + 0.01f, e))
    }
    fx(
        ModType.DEPTH_HATCH, "Hatched distance", "Ink hatching gets denser the further away something is.",
        listOf(s.amount(def = 0.8f), s.size("Line spacing", 0.35f), s.ang("angle", "Line angle", 45f), s.cycles("Slides / loop")),
        listOf(s.col("color", "Ink", 0xFF1B1B30)),
        plan = { pl -> val an = Math.toRadians(p("angle").toDouble()).toFloat(); pl.a(cos(an), sin(an), max(3f, (0.012f + p("size") * 0.05f) * u), sp * t); pl.b(amt); pl.c1 = col("color"); amt > 0f },
        agsl = """
    float k = sm(0.12, 0.95, d) * 0.85; float2 q = p - ctr;
    float v = abs(fract((q.x * A.x + q.y * A.y) / A.z + A.w) - 0.5) * A.z;
    float w = abs(fract((q.x * A.y - q.y * A.x) / A.z) - 0.5) * A.z;
    float ink = clamp(k * A.z * 0.5 - v + 0.5, 0.0, 1.0);
    if (k > 0.4) ink = max(ink, clamp((k - 0.4) * A.z * 0.7 - w + 0.5, 0.0, 1.0));
    return tint(s, c1.rgb, ink * B.x);""",
    ) {
        val k = sm(0.12f, 0.95f, d) * 0.85f; val qx = x - g.cx; val qy = y - g.cy
        val v = abs(fr((qx * a[0] + qy * a[1]) / a[2] + a[3]) - 0.5f) * a[2]
        val w = abs(fr((qx * a[1] - qy * a[0]) / a[2]) - 0.5f) * a[2]
        var ink = cl(k * a[2] * 0.5f - v + 0.5f)
        if (k > 0.4f) ink = max(ink, cl((k - 0.4f) * a[2] * 0.7f - w + 0.5f))
        tint(c1, ink * b[0])
    }
    fx(
        ModType.DEPTH_COLOR_POP, "Color at one depth", "Only one distance keeps its color, the rest is gray. The colored slice travels.",
        listOf(s.amount("Gray", 1f), s.focus(0.45f, "focus", "Colored distance"), s.f("range", "Slice", 0f, 1f, 0.25f, TrackHint.WIDTH), s.f("sweep", "Travel", 0f, 1f, 0.7f, TrackHint.WIDTH), s.cycles("Trips / loop")),
        plan = { pl -> pl.a(p("focus") + (if (sp == 0) 0f else p("sweep") * 0.5f * osc(sp)), 0.03f + p("range") * 0.4f, amt); amt > 0f },
        agsl = "    return tint(s, float3(lumOf(s)), A.z * sm(A.y, A.y + 0.12, abs(d - A.x)));",
    ) { val l = lum(); tint(l, l, l, a[2] * sm(a[1], a[1] + 0.12f, abs(d - a[0]))) }
    fx(
        ModType.DEPTH_PIXELATE, "Pixels in the distance", "The further away, the bigger the pixels.",
        listOf(s.size("Biggest pixels", 0.45f), s.f("start", "Starts at", 0f, 1f, 0.15f, TrackHint.WIDTH), s.b("turn", "Big pixels in front", false), s.cycles("Pulses / loop")), clip = false,
        plan = { pl -> pl.a(p("start"), (0.02f + p("size") * 0.11f) * u * (if (sp == 0) 1f else 0.5f + 0.5f * pulse()), p("turn")); true },
        agsl = """
    float z = A.z > 0.5 ? 1.0 - d : d;
    float n = floor(sm(A.x, 1.0, z) * 5.0 + 0.5);
    if (n < 1.0) return s;
    float cell = max(1.0, floor(A.y * n / 5.0 + 0.5));
    float2 q = ctr + (floor((p - ctr) / cell) + 0.5) * cell;
    return abs(zz(q) - d) > 0.06 ? s : S(q);""",
    ) {
        val zv = if (a[2] > 0.5f) 1f - d else d
        val n = floor(sm(a[0], 1f, zv) * 5f + 0.5f)
        if (n >= 1f) {
            val cell = max(1f, floor(a[1] * n / 5f + 0.5f))
            val qx = g.cx + (floor((x - g.cx) / cell) + 0.5f) * cell; val qy = g.cy + (floor((y - g.cy) / cell) + 0.5f) * cell
            if (abs(zz(qx, qy) - d) <= 0.06f) take(qx, qy)
        }
    }
    fx(
        ModType.DEPTH_HALFTONE, "Printed distance", "The distance turns into comic print dots, what is near stays a photo.",
        listOf(s.amount(def = 0.9f), s.size("Dot size", 0.35f), s.f("start", "Starts at", 0f, 1f, 0.3f, TrackHint.WIDTH), s.cycles("Slides / loop")),
        listOf(s.col("ink", "Ink", 0xFF22337A), s.col("paper", "Paper", 0xFFFFF3D6)),
        plan = { pl -> pl.a(max(3f, (0.012f + p("size") * 0.05f) * u), p("start"), amt, sp * t); pl.c1 = col("ink"); pl.c2 = col("paper"); amt > 0f },
        agsl = """
    float2 q = (p - ctr) / A.x; q = float2(q.x + q.y, q.y - q.x) * 0.7071068; q.x += A.w;
    float l = length(fract(q) - 0.5) * A.x;
    float dot1 = clamp(sqrt(clamp(1.0 - lumOf(s), 0.0, 1.0)) * 0.72 * A.x - l + 0.5, 0.0, 1.0);
    return tint(s, mix(c2.rgb, c1.rgb, dot1), A.z * sm(A.y, A.y + 0.35, d));""",
    ) {
        val px = (x - g.cx) / a[0]; val py = (y - g.cy) / a[0]
        val qx = fr((px + py) * 0.70710678f + a[3]) - 0.5f; val qy = fr((py - px) * 0.70710678f) - 0.5f
        val k = cl(sqrt(cl(1f - lum())) * 0.72f * a[0] - sqrt(qx * qx + qy * qy) * a[0] + 0.5f)
        tint(lerp(c2[0], c1[0], k), lerp(c2[1], c1[1], k), lerp(c2[2], c1[2], k), a[2] * sm(a[1], a[1] + 0.35f, d))
    }
    fx(
        ModType.DEPTH_ANAGLYPH, "3D glasses", "Red and cyan pictures shifted by depth: with 3D glasses the layers really stand apart.",
        listOf(s.amount("Depth", 0.5f), s.focus(0.45f, "focus", "Screen distance"), s.cycles("Breaths / loop")), clip = false,
        plan = { pl -> pl.a(amt * 0.16f * u * (if (sp == 0) 1f else 0.6f + 0.4f * pulse()), p("focus")); amt > 0f },
        agsl = """
    float2 l = p; float2 r = p;
    for (int i = 0; i < 4; i++) { l = p + float2(A.x * (A.y - zz(l)), 0.0); r = p - float2(A.x * (A.y - zz(r)), 0.0); }
    float4 a = S(l); float4 b = S(r);
    return float4(a.r, b.g, b.b, max(a.a, b.a));""",
    ) {
        var l = x; var q = x
        for (i in 0 until 4) { l = x + a[0] * (a[1] - zz(l, y)); q = x - a[0] * (a[1] - zz(q, y)) }
        smp(l, y); val lr = sr; val la = sa
        smp(q, y); r = lr; gr = sg; bl = sb; al = max(la, sa)
    }
    fx(
        ModType.DEPTH_RAINBOW, "Rainbow depth", "Every distance has a color of the rainbow, and the colors flow through the scene.",
        listOf(s.amount(def = 0.7f), s.f("bands", "Rainbows", 0.2f, 4f, 1.2f), s.cycles("Flows / loop", 1, 6, -6)),
        plan = { pl -> pl.a(p("bands"), sp * t, amt); amt > 0f },
        agsl = "    return tint(s, hue(d * A.x - A.y) * (0.25 + 0.95 * lumOf(s)), A.z);",
    ) { val c = hue(d * a[0] - a[1]); val l = 0.25f + 0.95f * lum(); tint(c[0] * l, c[1] * l, c[2] * l, a[2]) }
    fx(
        ModType.DEPTH_PAPER, "Paper theater", "Cut from colored paper, one sheet per distance, each with a little shadow on the next.",
        listOf(s.amount(def = 0.85f), s.n("steps", "Sheets", 2, 10, 5, TrackHint.WIDTH), s.size("Shadow", 0.35f), s.cycles("Sways / loop")),
        listOf(s.col("near", "Front sheet", 0xFFE4572E), s.col("far", "Back sheet", 0xFF76B7C9)),
        plan = { pl -> pl.a(i("steps").toFloat(), amt, (0.006f + p("size") * 0.05f) * u, if (sp == 0) 0.6f else 0.6f + 0.5f * osc(sp)); pl.c1 = col("near"); pl.c2 = col("far"); amt > 0f },
        agsl = """
    float k = floor(d * A.x + 0.5) / A.x;
    float l = floor(lumOf(s) * 3.0 + 0.5) / 3.0;
    float2 v = A.z * float2(A.w, 0.8); float m = 0.0;
    for (int i = 1; i <= 6; i++) m = max(m, zz(p - v * (float(i) / 6.0)) < d - 0.03 ? 1.0 - float(i) / 8.0 : 0.0);
    return tint(tint(s, mix(c1.rgb, c2.rgb, k) * (0.72 + 0.42 * l), A.y), float3(0.05, 0.05, 0.12), m * 0.5 * A.y);""",
    ) {
        val k = floor(d * a[0] + 0.5f) / a[0]; val l = 0.72f + 0.42f * floor(lum() * 3f + 0.5f) / 3f
        var m = 0f
        for (i in 1..6) if (zz(x - a[2] * a[3] * i / 6f, y - a[2] * 0.8f * i / 6f) < d - 0.03f) m = max(m, 1f - i / 8f)
        tint(lerp(c1[0], c2[0], k) * l, lerp(c1[1], c2[1], k) * l, lerp(c1[2], c2[2], k) * l, a[1])
        tint(0.05f, 0.05f, 0.12f, m * 0.5f * a[1])
    }
    fx(
        ModType.DEPTH_THERMAL, "Heat camera", "Near is hot, far is cold, in the colors of a heat camera.",
        listOf(s.amount(def = 0.95f), s.f("detail", "Detail", 0f, 1f, 0.4f), s.cycles("Warm-ups / loop")),
        plan = { pl -> pl.a(amt, p("detail"), if (sp == 0) 0f else 0.1f * osc(sp)); amt > 0f },
        agsl = """
    float v = clamp(mix(1.15 - d * 1.1, lumOf(s), A.y * 0.6) + A.z, 0.0, 1.0) * 5.0;
    float3 c = mix(float3(0.03, 0.02, 0.2), float3(0.35, 0.05, 0.6), clamp(v, 0.0, 1.0));
    c = mix(c, float3(0.9, 0.15, 0.35), clamp(v - 1.0, 0.0, 1.0));
    c = mix(c, float3(1.0, 0.5, 0.05), clamp(v - 2.0, 0.0, 1.0));
    c = mix(c, float3(1.0, 0.9, 0.2), clamp(v - 3.0, 0.0, 1.0));
    c = mix(c, float3(1.0), clamp(v - 4.0, 0.0, 1.0));
    return tint(s, c, A.x);""",
    ) {
        val v = cl(lerp(1.15f - d * 1.1f, lum(), a[1] * 0.6f) + a[2]) * 5f
        val i = v.toInt().coerceIn(0, 4) * 3; val k = v - i / 3
        tint(lerp(HEAT[i], HEAT[i + 3], k), lerp(HEAT[i + 1], HEAT[i + 4], k), lerp(HEAT[i + 2], HEAT[i + 5], k), a[0])
    }
    fx(
        ModType.DEPTH_HOLOGRAM, "Hologram distance", "The distance is only a flickering hologram with running lines; what is near is real.",
        listOf(s.amount(def = 0.9f), s.size("Line spacing", 0.3f), s.f("start", "Starts at", 0f, 1f, 0.2f, TrackHint.WIDTH), s.cycles("Lines / loop", 4, 12)),
        listOf(s.col("color", "Hologram", 0xFF4FD8FF)),
        plan = { pl ->
            pl.a(TAU / max(3f, (0.01f + p("size") * 0.04f) * u), TAU * sp * t, p("start"), amt); pl.b(1f - 0.15f * (0.5f + 0.5f * osc(3)) * (0.5f + 0.5f * osc(7)), 1f / u, t)
            pl.c1 = col("color"); amt > 0f
        },
        agsl = """
    float k = A.w * sm(A.z, A.z + 0.3, d);
    float ln = 0.72 + 0.28 * sin(p.y * A.x + A.y);
    float q = (fract(p.y * B.y + B.z) - 0.5) * 9.0; float bar = exp(-q * q);
    float v = (0.25 + 0.95 * lumOf(s)) * ln + bar * 0.35;
    float4 o = tint(s, c1.rgb * v, k);
    return o * (1.0 - k * (1.0 - 0.72 * B.x));""",
    ) {
        val k = a[3] * sm(a[2], a[2] + 0.3f, d)
        val ln = 0.72f + 0.28f * sin(y * a[0] + a[1])
        val q = (fr(y * b[1] + b[2]) - 0.5f) * 9f
        val v = (0.25f + 0.95f * lum()) * ln + exp(-q * q) * 0.35f
        tint(c1[0] * v, c1[1] * v, c1[2] * v, k)
        fade(1f - k * (1f - 0.72f * b[0]))
    }
}

private val DIR12 = FloatArray(24) { val an = it / 2 * 0.5235988f; if (it % 2 == 0) cos(an) else sin(an) }
private val HEAT = floatArrayOf(0.03f, 0.02f, 0.2f, 0.35f, 0.05f, 0.6f, 0.9f, 0.15f, 0.35f, 1f, 0.5f, 0.05f, 1f, 0.9f, 0.2f, 1f, 1f, 1f)

internal fun DepthReg.depthMoves() {
    fx(
        ModType.DEPTH_WIGGLE, "3D wiggle", "The view swings from side to side: near things slide more than far ones.",
        listOf(s.amount("Swing", 0.5f), s.focus(0.45f, "focus", "Stands still at"), s.f("up", "Up and down too", 0f, 1f, 0.3f, TrackHint.HEIGHT), s.cycles("Swings / loop", 1, 8, 1)), clip = false,
        plan = { pl -> pl.a(amt * 0.32f * u * osc(n), amt * 0.32f * u * p("up") * osc(n, 0.25f), p("focus")); amt > 0f },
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
        ModType.DEPTH_DOLLY, "Dolly zoom", "The front grows while the back shrinks, and back again.",
        listOf(s.amount(def = 0.5f), s.focus(0.45f, "focus", "Stands still at"), s.cycles("Moves / loop", 1, 6, 1)), clip = false, anchor = "Center",
        plan = { pl -> pl.a(amt * 1.9f * osc(n), p("focus")); amt > 0f },
        agsl = """
    float2 q = p;
    for (int i = 0; i < 6; i++) q = ctr + (p - ctr) / max(0.3, 1.0 + A.x * (A.y - zz(q)));
    return S(q);""",
    ) {
        var qx = x; var qy = y
        for (i in 0 until 6) { val k = max(0.3f, 1f + a[0] * (a[1] - zz(qx, qy))); qx = g.cx + (x - g.cx) / k; qy = g.cy + (y - g.cy) / k }
        take(qx, qy)
    }
    fx(
        ModType.DEPTH_TWIST, "Depth twist", "Near and far turn in opposite directions around the middle.",
        listOf(s.amount("Turn", 0.45f), s.focus(0.45f, "focus", "Stands still at"), s.size("Reach", 0.7f), s.cycles("Twists / loop", 1, 6, 1)), clip = false, anchor = "Center",
        plan = { pl -> pl.a(amt * 2.6f * osc(n), p("focus"), (0.2f + p("size") * 0.8f) * u); amt > 0f },
        agsl = """
    float2 v = p - ctr; float2 q = p;
    float k = 1.0 - sm(0.0, 1.0, length(v) / A.z);
    for (int i = 0; i < 6; i++) { float an = A.x * (zz(q) - A.y) * k; q = ctr + float2(v.x * cos(an) - v.y * sin(an), v.x * sin(an) + v.y * cos(an)); }
    return S(q);""",
    ) {
        val vx = x - g.cx; val vy = y - g.cy; var qx = x; var qy = y
        val k = 1f - sm(0f, 1f, sqrt(vx * vx + vy * vy) / a[2])
        for (i in 0 until 6) { val an = a[0] * (zz(qx, qy) - a[1]) * k; val co = cos(an); val si = sin(an); qx = g.cx + vx * co - vy * si; qy = g.cy + vx * si + vy * co }
        take(qx, qy)
    }
    fx(
        ModType.DEPTH_REVEAL, "Depth reveal", "The scene builds up from front to back, or from back to front, and goes the same way.",
        s.reveal(s.ch("from", "Starts with", 0, "The front", "The back"), s.soft(0.25f), s.f("edge", "Glowing edge", 0f, 1f, 0.6f)), listOf(s.col("color", "Edge", 0xFF8FE9FF)),
        plan = { pl -> val so = 0.03f + p("soft") * 0.4f; pl.a(rev.first * (1f + so), so, p("from"), p("edge")); pl.c1 = col("color"); true },
        agsl = """
    float o = clamp((d - 0.5) * 1.7 + 0.5, 0.0, 1.0); if (A.z > 0.5) o = 1.0 - o;
    float k = clamp((A.x - o) / A.y, 0.0, 1.0);
    return tint(s, c1.rgb, A.w * (1.0 - k)) * sm(0.0, 1.0, k);""",
    ) {
        var o = cl((d - 0.5f) * 1.7f + 0.5f); if (a[2] > 0.5f) o = 1f - o
        val k = cl((a[0] - o) / a[1])
        tint(c1, a[3] * (1f - k)); fade(sm(0f, 1f, k))
    }
    fx(
        ModType.DEPTH_DISSOLVE, "Distance burns away", "The furthest things crumble first; their edges glow.",
        listOf(s.amount("How far it goes", 0.8f), s.size("Crumbs", 0.35f), s.cycles("Times / loop", 1, 6, 1), s.seed()), listOf(s.col("color", "Embers", 0xFFFF7A1A)),
        plan = { pl -> pl.a(amt * 1.35f * pulse(n), (0.02f + p("size") * 0.14f) * u); pl.c1 = col("color"); amt > 0f },
        agsl = """
    float v = gfbm((p.x - ctr.x) / A.y, (p.y - ctr.y) / A.y, 4.0) - sm(0.1, 0.95, d) * A.x + 0.12;
    float4 o = tint(s, c1.rgb, A.x > 0.02 ? 1.0 - sm(0.0, 0.14, v) : 0.0);
    return o * sm(-0.02, 0.02, v);""",
    ) {
        val v = g.fbm((x - g.cx) / a[1], (y - g.cy) / a[1], 4) - sm(0.1f, 0.95f, d) * a[0] + 0.12f
        if (a[0] > 0.02f) tint(c1, 1f - sm(0f, 0.14f, v))
        fade(sm(-0.02f, 0.02f, v))
    }
    fx(
        ModType.DEPTH_RUSH, "Speed rush", "The distance streaks past as if you were racing in; what is near stays sharp.",
        listOf(s.amount("Speed", 0.65f), s.f("start", "Starts at", 0f, 1f, 0.2f, TrackHint.WIDTH), s.cycles("Surges / loop", 2, 8)), clip = false, anchor = "Center",
        plan = { pl -> pl.a(amt * 0.45f * (if (sp == 0) 1f else 0.55f + 0.45f * pulse()), p("start")); amt > 0f },
        agsl = """
    float k = A.x * sm(A.y, A.y + 0.45, d);
    if (k < 0.002) return s;
    float4 o = float4(0.0); float w = 0.0;
    for (int i = 0; i < 20; i++) {
        float2 q = p + (ctr - p) * k * (float(i) / 20.0);
        if (zz(q) < d - 0.06) continue;
        o += S(q); w += 1.0;
    }
    return w > 0.0 ? o / w : s;""",
    ) {
        val k = a[0] * sm(a[1], a[1] + 0.45f, d)
        if (k >= 0.002f) {
            var wr = 0f; var wg = 0f; var wb = 0f; var wa = 0f; var w = 0f
            for (i in 0 until 20) {
                val qx = x + (g.cx - x) * k * i / 20f; val qy = y + (g.cy - y) * k * i / 20f
                if (zz(qx, qy) < d - 0.06f) continue
                smp(qx, qy); wr += sr; wg += sg; wb += sb; wa += sa; w += 1f
            }
            if (w > 0f) { r = wr / w; gr = wg / w; bl = wb / w; al = wa / w }
        }
    }
    fx(
        ModType.DEPTH_SHOCKWAVE, "Depth shockwave", "A wave runs from the front to the back and bends each layer as it passes.",
        listOf(s.amount("Bend", 0.6f), s.size("Ripple size", 0.35f), s.cycles("Waves / loop", 1, 6, 1)), listOf(s.col("color", "Shine", 0xFFFFFFFF)), clip = false, anchor = "Center",
        plan = { pl -> pl.a(-0.35f + 1.75f * fr(n * t), amt * 0.05f * u, TAU / ((0.05f + p("size") * 0.3f) * u), TAU * 3 * n * t); pl.c1 = col("color"); amt > 0f },
        agsl = """
    float q = (d - A.x) / 0.2; float k = exp(-q * q);
    float2 v = p - ctr; float l = max(1.0, length(v));
    float wv = sin(l * A.z - A.w);
    float4 o = S(p + v / l * wv * A.y * k);
    return tint(o, c1.rgb, max(0.0, wv) * k * 0.35);""",
    ) {
        val q = (d - a[0]) / 0.2f; val k = exp(-q * q)
        val vx = x - g.cx; val vy = y - g.cy; val l = max(1f, sqrt(vx * vx + vy * vy))
        val wv = sin(l * a[2] - a[3])
        take(x + vx / l * wv * a[1] * k, y + vy / l * wv * a[1] * k)
        tint(c1, max(0f, wv) * k * 0.35f)
    }
    fx(
        ModType.DEPTH_GLITCH, "Layer glitch", "The layers slip apart in jumps, each on its own, with torn color edges.",
        listOf(s.amount(def = 0.7f), s.size("Slices", 0.4f), s.cycles("Jumps / loop", 4, 12, 1), s.seed()), clip = false,
        plan = { pl -> pl.a(amt, max(2f, (0.03f + p("size") * 0.2f) * u), (step(n * 2) % (n * 2)).toFloat(), 0.2f * u); amt > 0f },
        agsl = """
    float band = floor(d * 7.0 + 0.5); float row = floor((p.y - ctr.y) / A.y);
    if (ghash(band, A.z, 1.0) > A.x * 0.9) return s;
    float off = (ghash(band, A.z, 2.0) - 0.5) * A.w * A.x + (ghash(row, A.z, 3.0) > 0.7 ? (ghash(row, band, A.z + 4.0) - 0.5) * A.w * A.x : 0.0);
    float4 a = S(p + float2(off, 0.0)); float4 b = S(p + float2(off * 1.25 + 1.0, 0.0)); float4 c = S(p + float2(off * 0.75 - 1.0, 0.0));
    return float4(b.r, a.g, c.b, max(a.a, max(b.a, c.a)));""",
    ) {
        val band = floor(d * 7f + 0.5f).toInt(); val row = floor((y - g.cy) / a[1]).toInt(); val st = a[2].toInt()
        if (g.hash(band, st, 1) <= a[0] * 0.9f) {
            val off = (g.hash(band, st, 2) - 0.5f) * a[3] * a[0] + if (g.hash(row, st, 3) > 0.7f) (g.hash(row, band, st + 4) - 0.5f) * a[3] * a[0] else 0f
            smp(x + off * 1.25f + 1f, y); val r1 = sr; val a1 = sa
            smp(x + off * 0.75f - 1f, y); val b1 = sb; val a2 = sa
            smp(x + off, y); r = r1; gr = sg; bl = b1; al = max(sa, max(a1, a2))
        }
    }
}
