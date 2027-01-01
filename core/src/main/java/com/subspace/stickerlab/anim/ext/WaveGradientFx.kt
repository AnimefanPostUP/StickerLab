package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Gradients that run in waves: a way through the picture (across, round, around…), bent by two waves, along which up to
 * eight colors lie, shift and flow on. The same sum on the CPU ([WaveGradient.at]) and as a shader ([WAVES]).
 */

private const val AROUND = 2; private const val SPIRAL = 5; private const val BLOBS = 6
private const val THERE_AND_BACK = 0; private const val AGAIN = 1; private const val EDGE = 2; private const val ONCE = 3

private const val MOST = com.subspace.stickerlab.data.Gradients.MAX_STOPS

private fun fr(v: Float) = v - floor(v)

/** Everything the sum needs, worked out once a frame. */
private class WaveGradient(g: Gx) {
    val shape = g.i("shape"); val wave = g.i("wave"); val ends = g.i("ends")
    private val dir = Math.toRadians(g.p("angle").toDouble()).toFloat()
    val dx = cos(dir); val dy = sin(dir)
    /** After so many colors run through it is the same again. */
    private val lap = if (ends == THERE_AND_BACK) 2 else 1
    // (what goes around has to meet itself)
    val runs = g.p("runs").let { if (shape == AROUND || shape == SPIRAL) max(1f, it.roundToInt().toFloat()) * lap else it }
    val shift = g.p("shift") + if (ends == ONCE) 0.35f * sin(TAU * g.i("flow") * g.t) else -lap * fr(g.i("flow") * g.t)
    val high = 0.3f * g.p("height"); val many = 0.5f + 5.5f * g.p("many"); val run = fr(g.i("speed") * g.t); val second = 0.18f * g.p("second")
    val swirl = 3.5f * g.p("swirl"); val turn = TAU * g.t
    val bands = g.i("bands"); val soft = max(0.03f, g.p("bandSoft")); val mild = g.p("mild")
    val light = g.p("light"); val grain = g.p("grain") * 0.35f
    private val stops = com.subspace.stickerlab.data.Gradients.sorted(g.m)
    val count = stops.size
    /** The colors in their order and where they lie; the last one again for those there are not. */
    val places = FloatArray(MOST) { stops[min(it, count - 1)].pos }
    val colors = FloatArray(MOST * 4).also { o -> for (k in 0 until MOST) { val c = stops[min(k, count - 1)].color; o[k * 4] = (c shr 16 and 255) / 255f; o[k * 4 + 1] = (c shr 8 and 255) / 255f; o[k * 4 + 2] = (c and 255) / 255f; o[k * 4 + 3] = (c ushr 24) / 255f } }
    private val hue = TAU * (g.p("hue") / 360f + g.i("hueTurn") * g.t)
    val hc = cos(hue); val hs = sin(hue)

    private fun st(a: Float, b: Float, x: Float): Float { val k = ((x - a) / (b - a)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

    private fun waveAt(q: Float): Float {
        val f = fr(q)
        return when (wave) {
            1 -> 1f - 4f * abs(f - 0.5f)
            2 -> st(0.2f, 0.3f, f) * 2f - st(0.7f, 0.8f, f) * 2f - 1f
            3 -> 2f * abs(sin(TAU / 2 * f)) - 1f
            4 -> (sin(TAU * f) + 0.5f * sin(TAU * 2 * f + 1f) + 0.3f * sin(TAU * 3 * f + 2f)) * 0.62f
            else -> sin(TAU * f)
        }
    }

    /** The color (straight, r g b a into [o]) at a place, −1..1 across the picture. */
    fun at(px: Float, py: Float, o: FloatArray) {
        val r = sqrt(px * px + py * py)
        var x = px; var y = py
        if (swirl != 0f) { val a = swirl * max(0f, 1.2f - r); val c = cos(a); val s = sin(a); x = px * c - py * s; y = px * s + py * c }
        val a = x * dx + y * dy; val b = -x * dy + y * dx
        val round = if (r < 1e-5f) 0f else atan2(b, a) / TAU
        val base = when (shape) {
            0 -> a * 0.5f + 0.5f
            1 -> r
            AROUND -> round
            3 -> (abs(a) + abs(b)) * 0.8f
            4 -> max(abs(a), abs(b))
            SPIRAL -> round
            BLOBS -> 0.5f + 0.17f * (sin(a * 2.3f + turn) + sin(b * 2.9f - turn + 1f) + sin((a + b) * 1.7f + 2f * cos(turn)))
            else -> min(1f, abs(a) * 1.2f)
        } + if (shape == SPIRAL) r / runs * 1.5f else 0f
        // (what runs round has its waves along the way out)
        val along = if (shape == 0 || shape == BLOBS) b else if (shape == AROUND || shape == SPIRAL) r else round * (many + 0.5f).toInt().coerceAtLeast(1) * 2f / many
        val q = along * many * 0.5f - run
        val w = waveAt(q)
        val bend = high * w + second * sin(TAU * (a * many * 0.37f + b * many * 0.23f + run) + 1.7f)
        val k = (base + bend) * runs + shift
        var z = when (ends) {
            THERE_AND_BACK -> 1f - abs(2f * fr(k * 0.5f) - 1f)
            ONCE -> k.coerceIn(0f, 1f)
            else -> fr(k)
        }
        if (bands > 1) { val m = z * bands; z = (floor(m) + st(0.5f - soft / 2, 0.5f + soft / 2, fr(m))) / bands }
        // the two colors it lies between (the way back to the first one, where it comes again, is as long as one step)
        val u = if (ends == AGAIN) z * count / (count - 1f) else z
        var i0 = 0; var i1 = 0; var f0 = 0f
        if (u > 1f) { i0 = count - 1; f0 = min(1f, (u - 1f) * (count - 1f)) }
        else for (k in 0 until count - 1) if (u >= places[k]) { val d = places[k + 1] - places[k]; i0 = k; i1 = k + 1; f0 = if (d < 1e-6f) 1f else min(1f, (u - places[k]) / d) }
        val f = f0 + (f0 * f0 * (3f - 2f * f0) - f0) * mild
        i0 *= 4; i1 *= 4
        for (c in 0 until 4) o[c] = colors[i0 + c] + (colors[i1 + c] - colors[i0 + c]) * f
        if (hs != 0f || hc != 1f) {
            // turned around the gray axis
            val l = (o[0] + o[1] + o[2]) / 3f * (1f - hc); val s = hs * 0.57735f
            val r0 = o[0]; val g0 = o[1]; val b0 = o[2]
            o[0] = r0 * hc + l + s * (b0 - g0); o[1] = g0 * hc + l + s * (r0 - b0); o[2] = b0 * hc + l + s * (g0 - r0)
        }
        val add = light * 0.5f * (waveAt(q + 0.05f) - waveAt(q - 0.05f)) * high * 5f
        for (c in 0 until 3) o[c] = (o[c] + add).coerceIn(0f, 1f)
    }
}

private const val WAVES = """
uniform float4 box;
uniform float4 way;
uniform float4 kinds;
uniform float4 wav;
uniform float4 more;
uniform float4 band;
uniform float4 last;
uniform float2 hue;
uniform float4 cols[8];
uniform float places[8];
float st(float a, float b, float x) { float k = clamp((x - a) / (b - a), 0.0, 1.0); return k * k * (3.0 - 2.0 * k); }
float waveAt(float q) {
    float f = fract(q);
    if (kinds.y < 0.5) return sin(6.2831853 * f);
    if (kinds.y < 1.5) return 1.0 - 4.0 * abs(f - 0.5);
    if (kinds.y < 2.5) return st(0.2, 0.3, f) * 2.0 - st(0.7, 0.8, f) * 2.0 - 1.0;
    if (kinds.y < 3.5) return 2.0 * abs(sin(3.1415927 * f)) - 1.0;
    return (sin(6.2831853 * f) + 0.5 * sin(12.5663706 * f + 1.0) + 0.3 * sin(18.8495559 * f + 2.0)) * 0.62;
}
half4 main(float2 xy) {
    float2 p = (xy - box.xy) / box.z;
    float r = length(p);
    if (last.x != 0.0) { float t = last.x * max(0.0, 1.2 - r); float c = cos(t); float s = sin(t); p = float2(p.x * c - p.y * s, p.x * s + p.y * c); }
    float a = dot(p, way.xy); float b = -p.x * way.y + p.y * way.x;
    float round1 = r < 0.00001 ? 0.0 : atan(b, a) / 6.2831853;
    float base;
    if (kinds.x < 0.5) base = a * 0.5 + 0.5;
    else if (kinds.x < 1.5) base = r;
    else if (kinds.x < 2.5) base = round1;
    else if (kinds.x < 3.5) base = (abs(a) + abs(b)) * 0.8;
    else if (kinds.x < 4.5) base = max(abs(a), abs(b));
    else if (kinds.x < 5.5) base = round1 + r / way.z * 1.5;
    else if (kinds.x < 6.5) base = 0.5 + 0.17 * (sin(a * 2.3 + last.y) + sin(b * 2.9 - last.y + 1.0) + sin((a + b) * 1.7 + 2.0 * cos(last.y)));
    else base = min(1.0, abs(a) * 1.2);
    float along = kinds.x < 0.5 || (kinds.x > 5.5 && kinds.x < 6.5) ? b : (kinds.x > 1.5 && kinds.x < 2.5) || (kinds.x > 4.5 && kinds.x < 5.5) ? r : round1 * max(1.0, floor(wav.y + 0.5)) * 2.0 / wav.y;
    float q = along * wav.y * 0.5 - wav.z;
    float bend = wav.x * waveAt(q) + wav.w * sin(6.2831853 * (a * wav.y * 0.37 + b * wav.y * 0.23 + wav.z) + 1.7);
    float k = (base + bend) * way.z + way.w;
    float z = kinds.z < 0.5 ? 1.0 - abs(2.0 * fract(k * 0.5) - 1.0) : kinds.z > 2.5 ? clamp(k, 0.0, 1.0) : fract(k);
    if (band.x > 1.5) { float m = z * band.x; z = (floor(m) + st(0.5 - band.y / 2.0, 0.5 + band.y / 2.0, fract(m))) / band.x; }
    bool again = kinds.z > 0.5 && kinds.z < 1.5;
    float u = again ? z * kinds.w / (kinds.w - 1.0) : z;
    float4 from = cols[0]; float4 to = cols[0]; float f = 0.0;
    for (int k = 0; k < 7; k++) {
        if (float(k) < kinds.w - 1.5 && u >= places[k]) { float d = places[k + 1] - places[k]; from = cols[k]; to = cols[k + 1]; f = d < 0.000001 ? 1.0 : min(1.0, (u - places[k]) / d); }
    }
    if (u > 1.0) { from = cols[7]; to = cols[0]; f = min(1.0, (u - 1.0) * (kinds.w - 1.0)); }
    f += (f * f * (3.0 - 2.0 * f) - f) * band.z;
    float4 o = mix(from, to, f);
    float l = (o.r + o.g + o.b) / 3.0 * (1.0 - hue.x); float s = hue.y * 0.57735;
    o.rgb = o.rgb * hue.x + l + s * float3(o.b - o.g, o.r - o.b, o.g - o.r);
    o.rgb += more.x * 0.5 * (waveAt(q + 0.05) - waveAt(q - 0.05)) * wav.x * 5.0;
    if (more.y > 0.0) { float2 n = floor((xy - box.xy) / more.z); float3 h = fract(float3(n.x, n.y, n.x) * 0.1031); h += dot(h, h.yzx + 33.33); o.rgb += (fract((h.x + h.y) * h.z) - 0.5) * more.y; }
    o.rgb = clamp(o.rgb, 0.0, 1.0);
    return half4(half3(o.rgb * o.a), half(o.a));
}
"""

/** As in [WAVES]. */
private fun grainAt(x: Float, y: Float): Float {
    var a = fr(x * 0.1031f); var b = fr(y * 0.1031f); var c = a
    val d = a * (b + 33.33f) + b * (c + 33.33f) + c * (a + 33.33f)
    a += d; b += d; c += d
    return fr((a + b) * c)
}

private fun Gx.waves(c: Canvas, whole: Boolean): Boolean {
    val s = WaveGradient(this)
    val on = if (whole) seen ?: frame else bounds.let { b -> RectF(b).apply { inset(-rad, -rad) } }
    if (!on.intersect(0f, 0f, w.toFloat(), h.toFloat())) return false
    val mx = if (whole) frame.centerX() else cx; val my = if (whole) frame.centerY() else cy
    val half = if (whole) frame.width() / 2 else max(1f, max(bounds.width(), bounds.height()) / 2)
    val dot = max(1f, frame.width() / 540f)
    if (fx is GpuEffects || SimPicture.asShader) GpuPorts.make("wave gradient", WAVES) {
        setFloatUniform("box", mx, my, half, 0f); setFloatUniform("way", s.dx, s.dy, s.runs, s.shift)
        setFloatUniform("kinds", s.shape.toFloat(), s.wave.toFloat(), s.ends.toFloat(), s.count.toFloat()); setFloatUniform("wav", s.high, s.many, s.run, s.second)
        setFloatUniform("more", s.light, s.grain, dot, 0f); setFloatUniform("band", s.bands.toFloat(), s.soft, s.mild, 0f)
        setFloatUniform("last", s.swirl, s.turn, 0f, 0f); setFloatUniform("hue", s.hc, s.hs)
        setFloatUniform("cols", s.colors); setFloatUniform("places", s.places)
    }?.let { sh -> c.drawRect(on, Paint().apply { shader = sh }); return true }
    val sw = ceil(on.width() / dot).toInt().coerceAtLeast(1); val sh = ceil(on.height() / dot).toInt().coerceAtLeast(1)
    val px = IntArray(sw * sh)
    simRows(sh) { j ->
        val o = FloatArray(4)
        for (i in 0 until sw) {
            val x = on.left + (i + 0.5f) * dot - mx; val y = on.top + (j + 0.5f) * dot - my
            s.at(x / half, y / half, o)
            val g = if (s.grain <= 0f) 0f else (grainAt(floor(x / dot), floor(y / dot)) - 0.5f) * s.grain
            fun q(v: Float) = ((v + g) * 255f + 0.5f).toInt().coerceIn(0, 255)
            px[j * sw + i] = ((o[3] * 255f + 0.5f).toInt() shl 24) or (q(o[0]) shl 16) or (q(o[1]) shl 8) or q(o[2])
        }
    }
    val b = Bitmap.createBitmap(px, sw, sh, Bitmap.Config.ARGB_8888)
    c.drawBitmap(b, null, RectF(on.left, on.top, on.left + sw * dot, on.top + sh * dot), Paint(Paint.FILTER_BITMAP_FLAG))
    return true
}

internal fun GenReg.waveGradientFx() {
    fun ParamSpec.only(on: ((String) -> Float) -> Boolean) = copy(visible = on)
    fun list() = listOf(
        ch("shape", "Goes", 0, "Across", "Round", "Around", "Diamond", "Square", "Spiral", "Soft blobs", "Mirrored").copy(menu = true),
        ang(label = "Direction", def = 90f), f("runs", "Repeats side by side", 0.25f, 8f, 1.2f, TrackHint.WIDTH, "×%.2f"),
        ch("ends", "Its end", THERE_AND_BACK, "There and back", "First color again", "Hard edge", "Stays"),
        f("shift", "Gradient shift", -1f, 1f, 0f), n("flow", "Moves on / loop", -6, 6, 1),
        ch("wave", "Wave form", 0, "Soft", "Zigzag", "Steps", "Bumps", "Uneven"),
        f("height", "Height of the waves", 0f, 1f, 0.4f, TrackHint.HEIGHT), f("many", "Waves side by side", 0f, 1f, 0.25f, TrackHint.WIDTH), n("speed", "Waves run / loop", -6, 6, 1),
        f("second", "Second wave", 0f, 1f, 0.3f), f("swirl", "Swirl", -1f, 1f, 0f),
        n("count", "Colors", 2, MOST, 3, TrackHint.PLAIN), f("mild", "Longer color fields", 0f, 1f, 0.4f, TrackHint.SOFTNESS),
        f("hue", "Color turn", -180f, 180f, 0f, TrackHint.RAINBOW, "%.0f°"), n("hueTurn", "Color turns / loop", -4, 4, 0),
        ParamSpec("bands", "Bands", 0f, 24f, 0f, ParamKind.INT, track = TrackHint.PLAIN, format = "%.0f"), f("bandSoft", "Soft bands", 0f, 1f, 0.1f, TrackHint.SOFTNESS).only { k -> k("bands") > 1.5f },
        f("light", "Light on the waves", 0f, 1f, 0f), f("grain", "Grain", 0f, 1f, 0f),
        // (set in the Gradient Editor)
        n(com.subspace.stickerlab.data.Gradients.PLACED, "Places set", 0, MOST, 0, TrackHint.PLAIN).only { false },
    ) + (1..MOST).map { i -> f("s$i", "Place of color $i", 0f, 1f, (i - 1) / (MOST - 1f)).only { false } }
    fun colors() = listOf(col("c1", "Color 1", 0xFF5B2BE0), col("c2", "Color 2", 0xFFFF4FA3), col("c3", "Color 3", 0xFFFFC23D), col("c4", "Color 4", 0xFF35D0FF), col("c5", "Color 5", 0xFF2EE6A8), col("c6", "Color 6", 0xFFFFFFFF), col("c7", "Color 7", 0xFF15163A), col("c8", "Color 8", 0xFFFF6D00))
    fx(
        EffectType.WAVE_GRADIENT, "Wave gradient", EffectGroup.COLOR, "A gradient of two to eight colors over the element that bends in waves, shifts and flows on.",
        list(), draw { c, _ -> waves(c, false) }, colors = colors(), blend = ModBlend.OVER, anchor = "Middle",
    )
    fx(
        EffectType.WAVE_GRADIENT_BG, "Gradient waves", EffectGroup.BACKGROUND, "A gradient of two to eight colors behind the scene that bends in waves, shifts and flows on.",
        list(), draw { c, _ -> waves(c, true) }, colors = colors(), blend = ModBlend.BEHIND, clip = false,
    )
}
