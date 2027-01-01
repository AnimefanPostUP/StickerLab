package com.subspace.stickerlab.anim

import com.subspace.stickerlab.anim.GpuGen.Port
import com.subspace.stickerlab.anim.GpuGen.f4
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/*
 * Camera lenses in front of the whole screen. Each is one formula: where the light arriving at a place comes from.
 * It is written twice, [Lens.at] for the CPU and [Lens.agsl] for the GPU, and both read the same twelve numbers
 * worked out by [Lens.prep]. What all of them have (color fringes, dark corners, where the lens is, what shows
 * past the edge) is added once around it: [lensPass] and [LensShaders].
 *
 * Places are counted from the middle of the lens, 1 = half the shorter side of the screen.
 */

/** Where the light at (x, y) comes from into o[0], o[1]; o[2] = light added there. [k] = the strength for this color, [im] = which picture of several. */
fun interface LensAt { fun at(x: Float, y: Float, k: Float, im: Int, P: FloatArray, o: FloatArray) }

/**
 * [prep] fills the twelve numbers and gives the strength (0 = nothing to do); [agsl] is the body of
 * `float3 lens(float x, float y, float k, float im)` with them as P0..P11. [images]: how many pictures lie
 * over each other, the odd ones as strong as [second].
 */
class Lens(
    val type: EffectType, val label: String, val about: String, val params: List<ParamSpec>,
    val prep: Gx.(P: FloatArray) -> Float, val at: LensAt, val agsl: String,
    val fringe: Float = 0.3f, val rainbow: Boolean = false,
    val images: Gx.() -> Int = { 1 }, val second: Gx.() -> Float = { 0f },
)

private fun fr(v: Float) = v - floor(v)
private fun sm(a: Float, b: Float, v: Float): Float { val k = ((v - a) / (b - a)).coerceIn(0f, 1f); return k * k * (3f - 2f * k) }
private fun mix(a: Float, b: Float, k: Float) = a + (b - a) * k
/** 0..1 by number, the same in the shaders. */
private fun pick(i: Float, s: Float) = fr(i * 0.618034f + s * 0.377f + fr(i * s * 0.1327f))
private fun Gx.rad1(key: String) = Math.toRadians(p(key).toDouble()).toFloat()

/** Distance from the middle measured so that its circles are circles, squares, diamonds or hexagons. */
private fun metric(x: Float, y: Float, shape: Int): Float {
    val a = abs(x); val b = abs(y)
    return when (shape) { 0 -> sqrt(x * x + y * y); 1 -> max(a, b); 2 -> (a + b) * 0.8f; else -> max(b, a * 0.866f + b * 0.5f) }
}

private const val LIB = """
float pick(float i, float s) { return fract(i * 0.618034 + s * 0.377 + fract(i * s * 0.1327)); }
float metric(float x, float y, float shape) {
    float a = abs(x); float b = abs(y);
    if (shape < 0.5) return length(float2(x, y));
    if (shape < 1.5) return max(a, b);
    if (shape < 2.5) return (a + b) * 0.8;
    return max(b, a * 0.866 + b * 0.5);
}
"""

object Lenses {
    private val r = GenReg()
    private fun on(key: String, spec: ParamSpec) = spec.copy(visible = { k -> k(key) != 0f })

    val ALL: List<Lens> = listOf(
        Lens(
            EffectType.LENS_WIDE, "Wide-angle lens",
            "Bends straight lines like a real wide or cheap zoom lens: barrel, pincushion or the wavy mustache kind. Fill the frame zooms in so far that no edge shows.",
            r.run { listOf(
                amount("Bend", 0.55f), ch("shape", "Kind", 0, "Barrel", "Pincushion", "Mustache"), f("late", "Only near the edge", 0f, 1f, 0.35f, TrackHint.WIDTH),
                ch("oval", "Bends", 0, "All around", "Sideways", "Up and down"), b("fit", "Fill the frame", true),
                f("tilt", "Lens held askew", 0f, 1f, 0f), on("tilt", ang("tiltA", "Askew toward", 30f)),
                speed("Breathes", 0, 6, 1), on("speed", f("breath", "Breathing", 0f, 1f, 0.25f)),
            ) },
            prep = { P ->
                val shape = i("shape"); val late = p("late"); val k = amt * (1f - p("breath") * 0.5f * (1f - osc(n, 0.25f)) * if (sp == 0) 0f else 1f)
                if (shape == 2) { P[0] = 2.6f; P[1] = -2.3f + late * 0.6f } else { P[0] = 1.3f * (1f - late); P[1] = 0.15f + 1.15f * late }
                P[2] = if (i("oval") == 2) 0f else 1f; P[3] = if (i("oval") == 1) 0f else 1f
                if (shape == 1) P[4] = 1f
                // (as much as the most bent place needs: the same for every moment)
                P[5] = if (i("fit") == 1 && shape != 1) (0..20).maxOf { q -> val r2 = q / 20f * (P[2] + P[3]) / 2f; 1f + amt * (P[0] * r2 + P[1] * r2 * r2) } else 1f
                P[6] = p("tilt") * 0.35f * cos(rad1("tiltA")); P[7] = p("tilt") * 0.35f * sin(rad1("tiltA"))
                k
            },
            at = { x, y, k, _, P, o ->
                val r2 = (x * x * P[2] + y * y * P[3]) * 0.5f
                var f = max(0.2f, 1f + k * (P[0] * r2 + P[1] * r2 * r2))
                if (P[4] > 0.5f) f = 1f / f
                f *= max(0.3f, 1f + P[6] * x + P[7] * y) / P[5]
                o[0] = x * f; o[1] = y * f; o[2] = 0f
            },
            agsl = """
    float r2 = (x * x * P2 + y * y * P3) * 0.5;
    float f = max(0.2, 1.0 + k * (P0 * r2 + P1 * r2 * r2));
    if (P4 > 0.5) f = 1.0 / f;
    f *= max(0.3, 1.0 + P6 * x + P7 * y) / P5;
    return float3(x * f, y * f, 0.0);""",
        ),
        Lens(
            EffectType.LENS_FRESNEL, "Fresnel lens",
            "The flat grooved lens of lighthouses and overhead projectors: every ring is a slice of a big lens, so the picture jumps from groove to groove.",
            r.run { listOf(
                amount("Magnifies", 0.6f), b("shrink", "Shrinks instead", false), n("rings", "Grooves", 2, 40, 9, TrackHint.LAYERS), f("size", "Lens size", 0.2f, 2f, 0.95f, TrackHint.WIDTH),
                f("curve", "Smooth grooves", 0f, 1f, 0f, TrackHint.SOFTNESS), ch("shape", "Grooves are", 0, "Circles", "Squares", "Diamonds", "Hexagons", "Straight"),
                f("groove", "Dark lines", 0f, 1f, 0.35f, TrackHint.OPACITY), f("glint", "Glints", 0f, 1f, 0.45f, TrackHint.EXPOSURE),
                speed("Grooves wander", 0, 8, 1), on("speed", b("inward", "Inward", false)), n("turn", "Glint turns", 0, 4, 1),
            ) },
            prep = { P ->
                P[0] = p("size"); P[1] = p("rings") / P[0]; P[2] = p("curve"); P[3] = fr(sp * t) * if (i("inward") == 1) -1f else 1f
                P[4] = i("shape").toFloat(); P[5] = p("groove"); P[6] = p("glint")
                val a = TAU * i("turn") * t - 2.2f; P[7] = cos(a); P[8] = sin(a)
                if (i("shrink") == 1) -amt * 1.2f else amt * 0.8f
            },
            at = { x, y, k, _, P, o ->
                val line = P[4] > 3.5f
                val rr = if (line) abs(x) else metric(x, y, P[4].toInt())
                o[0] = x; o[1] = y; o[2] = 0f
                if (rr < P[0]) {
                    val c = rr * P[1] - P[3]; val f = fr(c)
                    val rm = mix(max(0f, (floor(c) + 0.5f + P[3]) / P[1]), rr, P[2])
                    val q = (rr - k * rm) / max(rr, 1e-3f)
                    o[0] = x * q; if (!line) o[1] = y * q
                    val l = max(sqrt(x * x + y * y), 1e-3f)
                    val d = abs(x * P[7] + y * P[8]) / l
                    o[2] = P[6] * 0.7f * sm(0.45f, 1f, f) * d.pow(6f) - P[5] * 0.45f * (1f - sm(0f, 0.16f, min(f, 1f - f)))
                }
            },
            agsl = """
    bool line = P4 > 3.5;
    float rr = line ? abs(x) : metric(x, y, P4);
    if (rr >= P0) return float3(x, y, 0.0);
    float c = rr * P1 - P3; float f = fract(c);
    float rm = mix(max(0.0, (floor(c) + 0.5 + P3) / P1), rr, P2);
    float q = (rr - k * rm) / max(rr, 0.001);
    float d = abs(x * P7 + y * P8) / max(length(float2(x, y)), 0.001);
    return float3(x * q, line ? y : y * q, P6 * 0.7 * sm(0.45, 1.0, f) * pow(d, 6.0) - P5 * 0.45 * (1.0 - sm(0.0, 0.16, min(f, 1.0 - f))));""",
        ),
        Lens(
            EffectType.LENS_ROD, "Glass rods",
            "Solid glass rods in front of the camera: through each one the picture is squeezed, flipped and bright along one side.",
            r.run { listOf(
                amount("Refraction", 0.75f), n("count", "Rods", 1, 16, 1, TrackHint.LAYERS), f("width", "Thickness", 0.05f, 1f, 0.45f, TrackHint.WIDTH), ang("angle", "Angle", 20f),
                f("bow", "Bent rods", -1f, 1f, 0f), f("along", "Zoom along the rod", 0f, 1f, 0.15f, TrackHint.HEIGHT),
                f("shine", "Shine", 0f, 1f, 0.45f, TrackHint.EXPOSURE), f("shade", "Dark rims", 0f, 1f, 0.5f, TrackHint.OPACITY),
                ch("move", "Moves", 0, "Passes by", "Sways"), speed("Times / loop", 0, 6, 1), f("start", "Place", -1f, 1f, 0f),
            ) },
            prep = { P ->
                val a = rad1("angle"); P[0] = cos(a); P[1] = sin(a)
                P[2] = 4f / p("count"); P[3] = P[2] * 0.5f * p("width") * if (i("count") == 1) 0.6f else 1f
                P[4] = p("start") * 0.25f * p("count") + if (sp == 0) 0f else if (i("move") == 0) fr(sp * t) else osc(sp) * if (i("count") == 1) 0.2f else 0.5f
                P[5] = p("bow") * 0.5f; P[6] = p("shine"); P[7] = p("shade"); P[8] = p("along") * 0.8f
                amt
            },
            at = { x, y, k, _, P, o ->
                val b = -x * P[1] + y * P[0]; val a = x * P[0] + y * P[1] + P[5] * b * b
                val c = a / P[2] - P[4]; val v = (c - floor(c + 0.5f)) * P[2] / P[3]
                o[0] = x; o[1] = y; o[2] = 0f
                if (abs(v) < 1f) {
                    val v2 = v * v
                    val da = -P[3] * v * k * (2f + v2); val db = -b * P[8] * k * (1f - v2)
                    o[0] = x + da * P[0] - db * P[1]; o[1] = y + da * P[1] + db * P[0]
                    val s = (v + 0.45f) / 0.13f
                    o[2] = P[6] * 0.55f * exp(-s * s) - P[7] * 0.7f * v2 * v2 * v2
                }
            },
            agsl = """
    float b = -x * P1 + y * P0; float a = x * P0 + y * P1 + P5 * b * b;
    float c = a / P2 - P4; float v = (c - floor(c + 0.5)) * P2 / P3;
    if (abs(v) >= 1.0) return float3(x, y, 0.0);
    float v2 = v * v;
    float da = -P3 * v * k * (2.0 + v2); float db = -b * P8 * k * (1.0 - v2);
    float s = (v + 0.45) / 0.13;
    return float3(x + da * P0 - db * P1, y + da * P1 + db * P0, P6 * 0.55 * exp(-s * s) - P7 * 0.7 * v2 * v2 * v2);""",
        ),
        Lens(
            EffectType.LENS_PANO, "Stitched panorama",
            "A turning panorama camera: the view is rolled onto a cylinder and put together from shots that do not quite fit, each a bit higher, tilted or brighter.",
            r.run { listOf(
                amount("Curve", 0.8f), f("view", "Angle of view", 20f, 160f, 120f, TrackHint.VIEW_ANGLE, "%.0f°"), ch("bows", "Lines bow", 0, "Outward", "Inward"), ch("dir", "Turns", 0, "Sideways", "Up and down"),
                n("shots", "Shots", 1, 16, 5, TrackHint.LAYERS), f("miss", "Do not fit", 0f, 1f, 0.35f, TrackHint.NOISE), f("tilt", "Shots tilted", 0f, 1f, 0.25f), f("light", "Brightness jumps", 0f, 1f, 0.35f, TrackHint.EXPOSURE),
                f("seam", "Seams show", 0f, 1f, 0.2f, TrackHint.OPACITY), speed("Seams sweep across", 0, 4, 0), n("pans", "Looks around", 0, 4, 1), on("pans", f("pan", "How far", 0f, 1f, 0.3f, TrackHint.WIDTH)), seed(),
            ) },
            prep = { P ->
                P[0] = Math.toRadians(p("view").toDouble()).toFloat() / 2f; P[1] = i("bows").toFloat(); P[2] = i("dir").toFloat(); P[3] = p("shots")
                P[4] = p("miss"); P[5] = p("tilt"); P[6] = p("light"); P[7] = p("seam"); P[8] = fr(sp * t) * P[3]; P[9] = osc(i("pans")) * p("pan") * 0.4f; P[10] = p("seed")
                max(amt, 1e-3f)
            },
            at = { x, y, k, _, P, o ->
                val up = P[2] > 0.5f
                val a = if (up) y else x; val b = if (up) x else y
                val th = (a * P[0]).coerceIn(-1.42f, 1.42f)
                var a2: Float; var b2: Float
                if (P[1] < 0.5f) { a2 = mix(a, tan(th) / tan(P[0]), k); b2 = mix(b, b * cos(P[0]) / cos(th), k) }
                else { a2 = mix(a, sin(th) / sin(P[0]), k); b2 = mix(b, b * cos(th), k) }
                a2 += P[9]; o[2] = 0f
                if (P[3] > 1.5f) {
                    val s = (a + 1f) * 0.5f * P[3] - P[8]; val i0 = floor(s); val i = i0 - floor(i0 / P[3]) * P[3]; val f = s - i0
                    b2 += P[4] * (pick(i, P[10]) - 0.5f) * 0.35f + P[5] * (pick(i + 31f, P[10]) - 0.5f) * (f - 0.5f) * 0.9f
                    a2 += P[4] * (pick(i + 17f, P[10]) - 0.5f) * 0.15f
                    o[2] = P[6] * (pick(i + 53f, P[10]) - 0.5f) * 0.5f - P[7] * 0.6f * (1f - sm(0f, 0.02f * P[3], min(f, 1f - f)))
                }
                o[0] = if (up) b2 else a2; o[1] = if (up) a2 else b2
            },
            agsl = """
    bool up = P2 > 0.5;
    float a = up ? y : x; float b = up ? x : y;
    float th = clamp(a * P0, -1.42, 1.42);
    float a2; float b2; float l = 0.0;
    if (P1 < 0.5) { a2 = mix(a, tan(th) / tan(P0), k); b2 = mix(b, b * cos(P0) / cos(th), k); }
    else { a2 = mix(a, sin(th) / sin(P0), k); b2 = mix(b, b * cos(th), k); }
    a2 += P9;
    if (P3 > 1.5) {
        float s = (a + 1.0) * 0.5 * P3 - P8; float i0 = floor(s); float i = i0 - floor(i0 / P3) * P3; float f = s - i0;
        b2 += P4 * (pick(i, P10) - 0.5) * 0.35 + P5 * (pick(i + 31.0, P10) - 0.5) * (f - 0.5) * 0.9;
        a2 += P4 * (pick(i + 17.0, P10) - 0.5) * 0.15;
        l = P6 * (pick(i + 53.0, P10) - 0.5) * 0.5 - P7 * 0.6 * (1.0 - sm(0.0, 0.02 * P3, min(f, 1.0 - f)));
    }
    return up ? float3(b2, a2, l) : float3(a2, b2, l);""",
            fringe = 0.15f,
        ),
        Lens(
            EffectType.LENS_BIFOCAL, "Bifocal lens",
            "Reading glasses with two strengths: the picture jumps in size at a line that nods up and down.",
            r.run { listOf(
                amount("Strength", 1f), f("low", "Zoom of the segment", 0.3f, 4f, 1.9f, TrackHint.WIDTH, "×%.2f"), f("top", "Zoom of the rest", 0.3f, 4f, 0.85f, TrackHint.WIDTH, "×%.2f"),
                ch("shape", "Segment", 0, "Everything below a line", "Curved line", "Half moon", "Round"), f("size", "Segment size", 0.1f, 1.5f, 0.6f, TrackHint.WIDTH).copy(visible = { k -> k("shape") > 0.5f }),
                f("line", "Line height", -1f, 1f, 0.1f, TrackHint.HEIGHT), ang("angle", "Turned", 0f), f("soft", "No line (progressive)", 0f, 1f, 0f, TrackHint.SOFTNESS),
                f("edge", "Line shows", 0f, 1f, 0.5f, TrackHint.OPACITY), speed("Nods", 0, 6, 1), on("speed", f("nod", "Nodding", 0f, 1f, 0.35f, TrackHint.HEIGHT)),
            ) },
            prep = { P ->
                P[0] = p("low"); P[1] = p("top"); P[2] = i("shape").toFloat(); P[3] = p("size"); P[4] = p("line") + if (sp == 0) 0f else osc(n) * p("nod") * 0.6f
                P[5] = 0.006f + 0.5f * p("soft"); P[6] = p("edge") * (1f - p("soft")); P[7] = cos(rad1("angle")); P[8] = sin(rad1("angle"))
                amt
            },
            at = { x, y, k, _, P, o ->
                val a = x * P[7] + y * P[8]; val b = -x * P[8] + y * P[7]
                // (how far inside the segment, and the middle it magnifies around)
                val below = b - P[4]; var mb = P[4]; val s = when (P[2].toInt()) {
                    0 -> below
                    1 -> below + (a * a) * 0.35f / P[3] - 0.12f
                    2 -> { mb = P[4] + P[3] * 0.4f; min(below, P[3] - sqrt(a * a + below * below)) }
                    else -> { mb = P[4] + P[3]; val d = below - P[3]; P[3] - sqrt(a * a + d * d) }
                }
                val m = sm(-P[5], P[5], s)
                val zl = max(0.1f, 1f + (P[0] - 1f) * k); val zu = max(0.1f, 1f + (P[1] - 1f) * k)
                val a2 = mix(a / zu, a / zl, m); val b2 = mix(b / zu, mb + (b - mb) / zl, m)
                o[0] = a2 * P[7] - b2 * P[8]; o[1] = a2 * P[8] + b2 * P[7]
                val l = s / 0.012f; val g = (s - 0.02f) / 0.012f
                o[2] = P[6] * (0.4f * exp(-g * g) - 0.5f * exp(-l * l))
            },
            agsl = """
    float a = x * P7 + y * P8; float b = -x * P8 + y * P7;
    float below = b - P4; float mb = P4; float s;
    if (P2 < 0.5) s = below;
    else if (P2 < 1.5) s = below + (a * a) * 0.35 / P3 - 0.12;
    else if (P2 < 2.5) { mb = P4 + P3 * 0.4; s = min(below, P3 - length(float2(a, below))); }
    else { mb = P4 + P3; s = P3 - length(float2(a, below - P3)); }
    float m = sm(-P5, P5, s);
    float zl = max(0.1, 1.0 + (P0 - 1.0) * k); float zu = max(0.1, 1.0 + (P1 - 1.0) * k);
    float a2 = mix(a / zu, a / zl, m); float b2 = mix(b / zu, mb + (b - mb) / zl, m);
    float l = s / 0.012; float g = (s - 0.02) / 0.012;
    return float3(a2 * P7 - b2 * P8, a2 * P8 + b2 * P7, P6 * (0.4 * exp(-g * g) - 0.5 * exp(-l * l)));""",
            fringe = 0.1f,
        ),
        Lens(
            EffectType.LENS_LIQUID, "Liquid lens",
            "A drop of clear liquid held in a ring: it pumps between near and far, its surface swings in petals and rings, and it hangs a little to one side.",
            r.run { listOf(
                amount("Focus", 0.55f), b("hollow", "Hollow (shrinks)", false), f("size", "Size", 0.2f, 2f, 0.9f, TrackHint.WIDTH), speed("Pumps", 0, 8, 1), on("speed", f("pump", "Pumping", 0f, 1f, 0.35f)),
                f("slosh", "Waves", 0f, 1f, 0.45f, TrackHint.NOISE), n("petals", "Petals", 0, 12, 3, TrackHint.LAYERS), n("rings", "Rings", 0, 8, 2, TrackHint.LAYERS), n("rate", "Waves swing", 0, 12, 2), n("spin", "Waves turn", -4, 4, 1),
                f("rim", "Thick rim", 0f, 1f, 0.5f, TrackHint.WIDTH), f("sag", "Hangs down", 0f, 1f, 0.2f, TrackHint.HEIGHT), f("shine", "Shine", 0f, 1f, 0.5f, TrackHint.EXPOSURE),
            ) },
            prep = { P ->
                P[0] = p("size"); P[1] = p("petals"); P[2] = p("rings"); P[3] = p("slosh") * 0.16f * if (i("rate") == 0) 1f else cos(TAU * i("rate") * t); P[4] = TAU * i("spin") * t
                P[5] = p("rim"); P[6] = p("sag"); P[7] = p("shine"); P[8] = (if (i("hollow") == 1) -1.3f else 0.85f) * (1f - if (sp == 0) 0f else p("pump") * pulse(n))
                max(amt, 1e-3f)
            },
            at = { x, y, k, _, P, o ->
                val rr = sqrt(x * x + y * y); val q = rr / P[0]
                o[0] = x; o[1] = y; o[2] = 0f
                if (q < 1f) {
                    val e = 1f - q * q; val dx = x / max(rr, 1e-3f); val dy = y / max(rr, 1e-3f)
                    val th = P[1] * atan2(y, x + 1e-6f) + P[4]; val w = P[3] * e * sm(0f, 0.3f, q) * cos(3.1415927f * P[2] * q)
                    val dr = w * cos(th); val dt = w * 0.6f * (if (P[1] < 0.5f) 0f else sin(th)); val m = sm(0.78f, 1f, q)
                    val f = 1f - k * P[8] * e - P[5] * 1.7f * m * m
                    o[0] = x * f + dx * dr - dy * dt; o[1] = y * f + dy * dr + dx * dt - P[6] * 0.35f * e
                    val g = (q - 0.87f) / 0.05f
                    o[2] = P[7] * (max(0f, -dx * 0.6f - dy * 0.8f).pow(8f) * 0.8f * exp(-g * g) + w * cos(th) * 2f) - P[5] * 0.35f * m * m * m
                }
            },
            agsl = """
    float rr = length(float2(x, y)); float q = rr / P0;
    if (q >= 1.0) return float3(x, y, 0.0);
    float e = 1.0 - q * q; float dx = x / max(rr, 0.001); float dy = y / max(rr, 0.001);
    float th = P1 * atan(y, x + 0.000001) + P4; float w = P3 * e * sm(0.0, 0.3, q) * cos(3.1415927 * P2 * q);
    float dr = w * cos(th); float dt = w * 0.6 * (P1 < 0.5 ? 0.0 : sin(th)); float m = sm(0.78, 1.0, q);
    float f = 1.0 - k * P8 * e - P5 * 1.7 * m * m;
    float g = (q - 0.87) / 0.05;
    return float3(x * f + dx * dr - dy * dt, y * f + dy * dr + dx * dt - P6 * 0.35 * e,
        P7 * (pow(max(0.0, -dx * 0.6 - dy * 0.8), 8.0) * 0.8 * exp(-g * g) + w * cos(th) * 2.0) - P5 * 0.35 * m * m * m);""",
        ),
        Lens(
            EffectType.LENS_CONE, "Cone lens",
            "Glass ground to a point: everything moves the same distance to the middle, which shows double. With flat sides it is a cut prism with one picture per side.",
            r.run { listOf(
                amount("Shift", 0.45f), ch("way", "Picture", 0, "Pushed out (doubles the middle)", "Pulled in (hides the middle)"), n("sides", "Flat sides (2 = round)", 2, 16, 2, TrackHint.LAYERS),
                f("tip", "Blunt tip", 0f, 1f, 0.05f, TrackHint.SOFTNESS), f("size", "Lens size", 0.2f, 2f, 2f, TrackHint.WIDTH), f("twist", "Twist", -1f, 1f, 0f), f("edge", "Cut edges shine", 0f, 1f, 0.35f, TrackHint.EXPOSURE).copy(visible = { k -> k("sides") > 2.5f || k("size") < 2f }),
                speed("Breathes", 0, 6, 1), on("speed", f("breath", "Breathing", 0f, 1f, 0.35f)), n("turn", "Turns", -4, 4, 0).copy(visible = { k -> k("sides") > 2.5f }), ang("angle", "Angle", 0f).copy(visible = { k -> k("sides") > 2.5f }),
            ) },
            prep = { P ->
                P[0] = if (p("sides") < 2.5f) 0f else p("sides"); P[1] = rad1("angle") + TAU * i("turn") * t; P[2] = p("tip") * 0.8f + 0.004f; P[3] = p("size") * if (p("size") >= 2f) 3f else 1f
                P[4] = cos(p("twist") * 1.5f); P[5] = sin(p("twist") * 1.5f); P[6] = p("edge")
                amt * (if (i("way") == 1) -1f else 1f) * (1f - if (sp == 0) 0f else p("breath") * pulse(n))
            },
            at = { x, y, k, _, P, o ->
                val rr = sqrt(x * x + y * y)
                o[0] = x; o[1] = y; o[2] = 0f
                if (rr < P[3]) {
                    var dx = x / max(rr, 1e-3f); var dy = y / max(rr, 1e-3f); var d = rr; var l = 0f
                    if (P[0] > 0.5f) {
                        val seg = TAU / P[0]; val a = atan2(y, x + 1e-6f) - P[1]; val ia = floor(a / seg + 0.5f); val fa = ia * seg + P[1]
                        dx = cos(fa); dy = sin(fa); d = x * dx + y * dy
                        val s = (seg * 0.5f - abs(a - ia * seg)) * rr / 0.012f; l = exp(-s * s)
                    }
                    val c = k * d / (d + P[2]) * (1f - 0.3f * sm(P[3] * 0.9f, P[3], rr))
                    o[0] = x - c * (dx * P[4] - dy * P[5]); o[1] = y - c * (dx * P[5] + dy * P[4])
                    val e = (P[3] - rr) / 0.015f
                    o[2] = P[6] * 0.45f * (l + exp(-e * e))
                }
            },
            agsl = """
    float rr = length(float2(x, y));
    if (rr >= P3) return float3(x, y, 0.0);
    float dx = x / max(rr, 0.001); float dy = y / max(rr, 0.001); float d = rr; float l = 0.0;
    if (P0 > 0.5) {
        float seg = T / P0; float a = atan(y, x + 0.000001) - P1; float ia = floor(a / seg + 0.5); float fa = ia * seg + P1;
        dx = cos(fa); dy = sin(fa); d = x * dx + y * dy;
        float s = (seg * 0.5 - abs(a - ia * seg)) * rr / 0.012; l = exp(-s * s);
    }
    float c = k * d / (d + P2) * (1.0 - 0.3 * sm(P3 * 0.9, P3, rr));
    float e = (P3 - rr) / 0.015;
    return float3(x - c * (dx * P4 - dy * P5), y - c * (dx * P5 + dy * P4), P6 * 0.45 * (l + exp(-e * e)));""",
        ),
        Lens(
            EffectType.LENS_RING, "Glass ring lens",
            "Thick rings of glass around the middle that grow outward: inside each band the picture is turned inside out.",
            r.run { listOf(
                amount("Refraction", 0.7f), n("count", "Rings", 1, 10, 1, TrackHint.LAYERS), f("radius", "Radius", 0f, 1.5f, 0.6f, TrackHint.WIDTH), f("width", "Thickness", 0.05f, 1f, 0.5f, TrackHint.WIDTH),
                ch("shape", "Shape", 0, "Circles", "Squares", "Diamonds", "Hexagons"), on("shape", ang("angle", "Angle", 0f)), on("shape", n("turn", "Turns", -4, 4, 0)),
                f("shine", "Shine", 0f, 1f, 0.45f, TrackHint.EXPOSURE), f("shade", "Dark rims", 0f, 1f, 0.45f, TrackHint.OPACITY),
                ch("move", "Moves", 0, "Grows outward", "Shrinks inward", "Pulses"), speed("Times / loop", 0, 6, 1),
            ) },
            prep = { P ->
                P[0] = p("radius"); P[2] = 2.4f / p("count"); P[1] = P[2] * 0.5f * p("width") * if (i("count") == 1) 0.45f else 1f
                P[3] = if (sp == 0) 0f else when (i("move")) { 0 -> fr(sp * t); 1 -> -fr(sp * t); else -> osc(sp) * if (i("count") == 1) 0.12f else 0.5f }
                P[4] = i("shape").toFloat(); P[5] = p("shine"); P[6] = p("shade"); val a = rad1("angle") + TAU * i("turn") * t; P[7] = cos(a); P[8] = sin(a)
                amt
            },
            at = { x, y, k, _, P, o ->
                val rr = max(metric(x * P[7] + y * P[8], -x * P[8] + y * P[7], P[4].toInt()), 1e-3f)
                val c = (rr - P[0]) / P[2] - P[3]; val v = (c - floor(c + 0.5f)) * P[2] / P[1]; val rc = rr - v * P[1]
                val on = sm(0f, P[1], rc)
                o[0] = x; o[1] = y; o[2] = 0f
                if (abs(v) < 1f && on > 0f) {
                    val v2 = v * v; val f = (rr - P[1] * v * k * on * (2f + v2)) / rr
                    o[0] = x * f; o[1] = y * f
                    val s = (v + 0.45f) / 0.14f; val l = max(sqrt(x * x + y * y), 1e-3f)
                    o[2] = on * (P[5] * 0.6f * exp(-s * s) * (0.35f + 0.65f * max(0f, (-x * 0.6f - y * 0.8f) / l)) - P[6] * 0.65f * v2 * v2 * v2)
                }
            },
            agsl = """
    float rr = max(metric(x * P7 + y * P8, -x * P8 + y * P7, P4), 0.001);
    float c = (rr - P0) / P2 - P3; float v = (c - floor(c + 0.5)) * P2 / P1; float rc = rr - v * P1;
    float on = sm(0.0, P1, rc);
    if (abs(v) >= 1.0 || on <= 0.0) return float3(x, y, 0.0);
    float v2 = v * v; float f = (rr - P1 * v * k * on * (2.0 + v2)) / rr;
    float s = (v + 0.45) / 0.14; float l = max(length(float2(x, y)), 0.001);
    return float3(x * f, y * f, on * (P5 * 0.6 * exp(-s * s) * (0.35 + 0.65 * max(0.0, (-x * 0.6 - y * 0.8) / l)) - P6 * 0.65 * v2 * v2 * v2));""",
        ),
        Lens(
            EffectType.LENS_CALCITE, "Double-image crystal",
            "Iceland spar laid on the picture: a slanted block that shows everything twice. As the light is polarized, one image fades while the other gets stronger.",
            r.run { listOf(
                amount("Images apart", 0.45f), ch("stack", "Crystals", 0, "One (2 images)", "Two (4 images)"), f("size", "Crystal size (2 = all over)", 0.2f, 2f, 0.75f, TrackHint.WIDTH), ang("angle", "Crystal angle", -12f),
                f("slant", "Slanted", -1f, 1f, 0.4f), ang("dir", "Second image toward", 35f), n("turn", "Images circle", -4, 4, 1), f("share", "Strength of the second", 0f, 1f, 0.5f, TrackHint.OPACITY),
                f("polar", "Polarized", 0f, 1f, 0.5f, TrackHint.CONTRAST), speed("Fades across", 0, 8, 2), f("bevel", "Beveled edge", 0f, 1f, 0.5f, TrackHint.WIDTH), f("shine", "Edges shine", 0f, 1f, 0.5f, TrackHint.EXPOSURE),
            ) },
            prep = { P ->
                val a = rad1("dir") + TAU * i("turn") * t; P[0] = cos(a) * 0.4f; P[1] = sin(a) * 0.4f
                P[2] = p("size") * if (p("size") >= 2f) 4f else 1f; P[3] = cos(rad1("angle")); P[4] = sin(rad1("angle")); P[5] = p("slant") * 0.7f; P[6] = p("bevel"); P[7] = p("shine")
                amt
            },
            at = { x, y, k, im, P, o ->
                val uy = -x * P[4] + y * P[3]; val ux = x * P[3] + y * P[4] + P[5] * uy
                val ax = P[2] * 1.15f - abs(ux); val ay = P[2] * 0.8f - abs(uy); val s = min(ax, ay)
                o[0] = x; o[1] = y; o[2] = 0f
                if (s > 0f) {
                    val one = if (im % 2 == 1) k else 0f; val two = if (im >= 2) k else 0f
                    o[0] += P[0] * one + (P[0] - P[1]) * 0.7f * two; o[1] += P[1] * one + (P[0] + P[1]) * 0.7f * two
                    val b = P[6] * 0.16f * P[2].coerceAtMost(1f); val m = if (b <= 0f) 0f else 1f - (s / b).coerceIn(0f, 1f)
                    if (ax < ay) { val d = -sign(ux) * m * 0.22f; o[0] += d * P[3]; o[1] += d * P[4] } else { val d = -sign(uy) * m * 0.22f; o[0] -= d * P[4]; o[1] += d * P[3] }
                    val e = s / 0.012f; val i = (s - b) / 0.01f; val up = if (ax < ay) -sign(ux) else -sign(uy)
                    o[2] = P[7] * (0.5f * exp(-e * e) + 0.2f * exp(-i * i) + 0.16f * up * (if (m > 0f) 1f else 0f) + 0.03f)
                }
            },
            agsl = """
    float uy = -x * P4 + y * P3; float ux = x * P3 + y * P4 + P5 * uy;
    float ax = P2 * 1.15 - abs(ux); float ay = P2 * 0.8 - abs(uy); float s = min(ax, ay);
    if (s <= 0.0) return float3(x, y, 0.0);
    float one = mod(im, 2.0) > 0.5 ? k : 0.0; float two = im > 1.5 ? k : 0.0;
    float2 o = float2(x + P0 * one + (P0 - P1) * 0.7 * two, y + P1 * one + (P0 + P1) * 0.7 * two);
    float b = P6 * 0.16 * min(P2, 1.0); float m = b <= 0.0 ? 0.0 : 1.0 - clamp(s / b, 0.0, 1.0);
    float up = ax < ay ? -sign(ux) : -sign(uy); float d = up * m * 0.22;
    o += ax < ay ? float2(d * P3, d * P4) : float2(-d * P4, d * P3);
    float e = s / 0.012; float i = (s - b) / 0.01;
    return float3(o, P7 * (0.5 * exp(-e * e) + 0.2 * exp(-i * i) + 0.16 * up * (m > 0.0 ? 1.0 : 0.0) + 0.03));""",
            fringe = 0.2f,
            images = { if (i("stack") == 1) 4 else 2 },
            second = { val c = 0.5f + 0.5f * cos(TAU * sp * t); mix(p("share"), c, p("polar") * if (sp == 0) 0f else 1f) },
        ),
        Lens(
            EffectType.LENS_PRISM, "Rainbow prism",
            "Glass wedges in front of the camera bend the picture to the side and fan its colors out into a whole rainbow, not only red and blue.",
            r.run { listOf(
                amount("Bend", 0.45f), ch("shape", "Glass", 1, "One big wedge", "Bars", "Double wedges", "Rays from the middle"), n("count", "How many", 1, 16, 2, TrackHint.LAYERS).copy(visible = { k -> k("shape") > 0.5f }),
                f("width", "Width", 0.05f, 1f, 0.6f, TrackHint.WIDTH).copy(visible = { k -> k("shape") > 0.5f }), ang("angle", "Angle", 25f), f("curve", "Curved glass", -1f, 1f, 0.3f), f("soft", "Soft rims", 0f, 1f, 0.35f, TrackHint.SOFTNESS),
                f("glow", "Glass is bright", 0f, 1f, 0.3f, TrackHint.EXPOSURE), ch("move", "Moves", 0, "Passes by", "Sways"), speed("Times / loop", 0, 6, 1), f("start", "Place", -1f, 1f, 0f),
            ) },
            prep = { P ->
                P[0] = cos(rad1("angle")); P[1] = sin(rad1("angle")); P[2] = i("shape").toFloat(); val rays = i("shape") == 3
                P[3] = if (rays) p("count") else 4f / p("count"); P[4] = p("width") * if (!rays && i("count") == 1) 0.6f else 1f
                P[5] = p("start") * (if (rays) 0.5f else 0.25f * p("count")) + if (sp == 0) 0f else if (i("move") == 0) fr(sp * t) else osc(sp) * if (i("count") == 1) 0.2f else 0.5f
                P[6] = p("curve"); P[7] = p("soft"); P[8] = p("glow")
                amt * 0.6f
            },
            at = { x, y, k, _, P, o ->
                val b = -x * P[1] + y * P[0]; val a = x * P[0] + y * P[1]
                var dx = P[0]; var dy = P[1]; val w: Float; var l = 0f; val shape = P[2].toInt()
                if (shape == 0) { w = 1f + P[6] * (b * b - 0.3f) + 0.35f * (if (P[5] == 0f) 0f else sin(TAU * P[5])) }
                else {
                    val rr = max(sqrt(x * x + y * y), 1e-3f)
                    val c = (if (shape == 3) (atan2(y, x + 1e-6f) - atan2(P[1], P[0])) / TAU * P[3] else (a + P[6] * 0.4f * b * b) / P[3]) - P[5]
                    val v = (c - floor(c + 0.5f)) * 2f / P[4]
                    if (shape == 3) { dx = -y / rr; dy = x / rr }
                    val rim = 1f - sm(1f - max(0.02f, P[7]), 1f, abs(v))
                    w = rim * (if (shape == 2) (if (v < 0f) -1f else 1f) * (1f - abs(v) * 0.5f) else 1f) * if (shape == 3) sm(0f, 0.3f, rr) * (1f + P[6] * (rr - 0.5f)) else 1f
                    l = P[8] * 0.3f * rim * (if (shape == 2) 1f - abs(v) else 0.5f + 0.5f * v)
                }
                o[0] = x + dx * k * w; o[1] = y + dy * k * w; o[2] = l
            },
            agsl = """
    float b = -x * P1 + y * P0; float a = x * P0 + y * P1;
    float2 d = float2(P0, P1); float w; float l = 0.0;
    if (P2 < 0.5) w = 1.0 + P6 * (b * b - 0.3) + 0.35 * sin(T * P5);
    else {
        float rr = max(length(float2(x, y)), 0.001); bool ray = P2 > 2.5; bool two = P2 > 1.5 && P2 < 2.5;
        float c = (ray ? (atan(y, x + 0.000001) - atan(P1, P0)) / T * P3 : (a + P6 * 0.4 * b * b) / P3) - P5;
        float v = (c - floor(c + 0.5)) * 2.0 / P4;
        if (ray) d = float2(-y, x) / rr;
        float rim = 1.0 - sm(1.0 - max(0.02, P7), 1.0, abs(v));
        w = rim * (two ? (v < 0.0 ? -1.0 : 1.0) * (1.0 - abs(v) * 0.5) : 1.0) * (ray ? sm(0.0, 0.3, rr) * (1.0 + P6 * (rr - 0.5)) : 1.0);
        l = P8 * 0.3 * rim * (two ? 1.0 - abs(v) : 0.5 + 0.5 * v);
    }
    return float3(x + d.x * k * w, y + d.y * k * w, l);""",
            fringe = 0.8f, rainbow = true,
        ),
    )

    /** The settings every lens has after its own. */
    fun shared(l: Lens): List<ParamSpec> = r.run { listOf(
        f("fringe", "Chromatic aberration", 0f, 2f, l.fringe, TrackHint.RAINBOW), on("fringe", ch("colors", "Aberration colors", if (l.rainbow) 2 else 0, "Red and blue", "Purple and green", "Whole rainbow")),
        f("dark", "Dark corners", 0f, 1f, 0f, TrackHint.OPACITY), f("x", "Across", 0f, 1f, 0.5f), f("y", "Height", 0f, 1f, 0.5f, TrackHint.HEIGHT).down(),
        ch("past", "Past the edge", 0, "Mirrored", "What is there", "Repeated", "Edge stretched", "Black"),
    ) }

    val BY_TYPE = ALL.associateBy { it.type }

    /** In the numbers of a lens: it only moves what it shows, without colors, light and dark. */
    internal const val BARE = "\u0001bare"

    /** The lens [m] for the depth picture: every pixel's depth goes where the pixel itself went. */
    fun forDepth(m: com.subspace.stickerlab.data.Effect) = m.copy(params = m.params + mapOf("fringe" to 0f, "dark" to 0f, BARE to 1f), clip = false)
}

/** What a lens needs besides its own twelve numbers. */
private class LensSetup(g: Gx, lens: Lens) {
    val own = FloatArray(12)
    val k = lens.prep(g, own)
    val rect = g.scr()
    val unit = min(rect.width(), rect.height()) / 2f
    val x = rect.left + rect.width() * g.p("x"); val y = rect.top + rect.height() * g.p("y")
    val fringe = g.p("fringe") * 0.5f; val colors = g.i("colors")
    /** How many colors are looked up. */
    val taps = when { fringe <= 0f || k == 0f -> 1; colors == 0 -> 3; colors == 1 -> 2; else -> 9 }
    /** For the depth picture ([Lenses.forDepth]): what is past the edge is far away, not black. */
    val bare = (g.m.params[Lenses.BARE] ?: 0f) > 0.5f
    val dark = g.p("dark"); val past = g.i("past")
    val images = lens.images(g).coerceIn(1, 4); val second = lens.second(g).coerceIn(0f, 1f)
}

private fun GenReg.lensPass(lens: Lens) = pass {
    val s = LensSetup(this, lens)
    if (s.k == 0f && lens.type !in listOf(EffectType.LENS_LIQUID)) return@pass null
    PassFn { src, dst ->
        val o = FloatArray(3); val r = s.rect; val rw = r.width(); val rh = r.height()
        // how much of red, green and blue each tap brings
        val wr = FloatArray(s.taps); val wg = FloatArray(s.taps); val wb = FloatArray(s.taps); val at = FloatArray(s.taps)
        for (j in 0 until s.taps) {
            val l = if (s.taps == 1) 0f else -1f + 2f * j / (s.taps - 1); at[j] = l
            when (s.taps) {
                1 -> { wr[j] = 1f; wg[j] = 1f; wb[j] = 1f }
                2 -> { wr[j] = if (j == 0) 1f else 0f; wg[j] = 1f - wr[j]; wb[j] = wr[j] }
                3 -> { wr[j] = if (j == 0) 1f else 0f; wg[j] = if (j == 1) 1f else 0f; wb[j] = if (j == 2) 1f else 0f }
                else -> { wr[j] = max(0f, 1f - abs(l + 0.75f) / 0.75f); wg[j] = max(0f, 1f - abs(l) / 0.6f); wb[j] = max(0f, 1f - abs(l - 0.75f) / 0.75f) }
            }
        }
        val sr = wr.sum(); val sg = wg.sum(); val sb = wb.sum()
        for (y in 0 until h) for (x in 0 until w) {
            val qx = (x + 0.5f - s.x) / s.unit; val qy = (y + 0.5f - s.y) / s.unit
            var rr = 0f; var gg = 0f; var bb = 0f; var aa = 0f; var light = 0f
            for (im in 0 until s.images) {
                val share = if (s.images == 1) 1f else (if (im % 2 == 1) s.second else 1f - s.second) * if (s.images < 4) 1f else 0.5f
                if (share <= 0f) continue
                var ar = 0f
                for (j in 0 until s.taps) {
                    lens.at.at(qx, qy, s.k * (1f + at[j] * s.fringe), im, s.own, o)
                    if (j == s.taps / 2 && !s.bare) light += o[2] * share
                    var px = s.x + o[0] * s.unit; var py = s.y + o[1] * s.unit
                    var out = false
                    if (s.past != 1) {
                        var fx = (px - r.left) / rw; var fy = (py - r.top) / rh
                        when (s.past) {
                            0 -> { fx = fr(fx / 2f) * 2f; if (fx > 1f) fx = 2f - fx; fy = fr(fy / 2f) * 2f; if (fy > 1f) fy = 2f - fy }
                            2 -> { fx = fr(fx); fy = fr(fy) }
                            4 -> out = fx < 0f || fy < 0f || fx > 1f || fy > 1f
                        }
                        px = (r.left + fx * rw).coerceIn(r.left + 0.5f, r.right - 0.5f); py = (r.top + fy * rh).coerceIn(r.top + 0.5f, r.bottom - 0.5f)
                    }
                    val c = if (out) (if (s.bare) 0xFFFFFFFF else 0xFF000000).toInt() else sample(src, px, py)
                    val a = A(c) / 255f
                    rr += rf(c) * a * wr[j] / sr * share; gg += gf(c) * a * wg[j] / sg * share; bb += bf(c) * a * wb[j] / sb * share
                    ar = max(ar, a)
                }
                aa += ar * share
            }
            if (aa <= 0.002f) { dst[y * w + x] = 0; continue }
            val dx = (x + 0.5f - r.centerX()) / rw * 2f; val dy = (y + 0.5f - r.centerY()) / rh * 2f
            val v = 1f - s.dark * sm(0.45f, 1.35f, sqrt(dx * dx + dy * dy)); val d = if (light < 0f) max(0f, 1f + light) * v else v; val add = max(0f, light) * v
            dst[y * w + x] = rgb((aa * 255f + 0.5f).toInt(), rr / aa * d + add, gg / aa * d + add, bb / aa * d + add)
        }
    }
}

internal fun GenReg.lensFx() {
    for (l in Lenses.ALL) fx(l.type, l.label, EffectGroup.DISTORT, l.about, l.params + Lenses.shared(l), lensPass(l), clip = false)
}

/** The lenses on the GPU ([GpuPasses]): the same formulas, see [Lens.agsl]. */
object LensShaders {
    private val DECL = """
uniform float4 lensAt;
uniform float4 lensRect;
uniform float4 lensHow;
uniform float4 lensPics;
$LIB"""
    private const val MAIN = """
    float2 q = (float2(x, y) + 0.5 - lensAt.xy) / lensAt.z;
    float3 sum = float3(0.0); float al = 0.0; float light = 0.0; float taps = lensHow.y;
    float mid = floor(taps / 2.0);
    for (int m = 0; m < 4; m++) {
        float im = float(m);
        if (im >= lensPics.x) break;
        float share = lensPics.x < 1.5 ? 1.0 : (mod(im, 2.0) > 0.5 ? lensPics.y : 1.0 - lensPics.y) * (lensPics.x < 3.5 ? 1.0 : 0.5);
        if (share <= 0.0) continue;
        float3 part = float3(0.0); float3 all = float3(0.0); float ar = 0.0;
        for (int j = 0; j < 9; j++) {
            float fj = float(j);
            if (fj >= taps) break;
            float l = taps < 1.5 ? 0.0 : -1.0 + 2.0 * fj / (taps - 1.0);
            float3 wt = float3(1.0);
            if (taps > 3.5) wt = float3(max(0.0, 1.0 - abs(l + 0.75) / 0.75), max(0.0, 1.0 - abs(l) / 0.6), max(0.0, 1.0 - abs(l - 0.75) / 0.75));
            else if (taps > 2.5) wt = float3(fj < 0.5 ? 1.0 : 0.0, abs(fj - 1.0) < 0.5 ? 1.0 : 0.0, fj > 1.5 ? 1.0 : 0.0);
            else if (taps > 1.5) wt = fj < 0.5 ? float3(1.0, 0.0, 1.0) : float3(0.0, 1.0, 0.0);
            float3 o = lens(q.x, q.y, lensAt.w * (1.0 + l * lensHow.x), im);
            if (abs(fj - mid) < 0.5 && lensPics.z < 0.5) light += o.z * share;
            float2 s = lensAt.xy + o.xy * lensAt.z;
            bool gone = false;
            if (abs(lensHow.w - 1.0) > 0.5) {
                float2 f = (s - lensRect.xy) / lensRect.zw;
                if (lensHow.w < 0.5) f = 1.0 - abs(1.0 - fract(f / 2.0) * 2.0);
                else if (lensHow.w < 2.5) f = fract(f);
                else if (lensHow.w > 3.5) gone = f.x < 0.0 || f.y < 0.0 || f.x > 1.0 || f.y > 1.0;
                s = clamp(lensRect.xy + f * lensRect.zw, lensRect.xy + 0.5, lensRect.xy + lensRect.zw - 0.5);
            }
            float4 c = gone ? float4(float3(lensPics.z), 1.0) : float4(content.eval(s));
            part += c.rgb * wt; all += wt; ar = max(ar, c.a);
        }
        sum += part / all * share; al += ar * share;
    }
    if (al <= 0.002) return half4(0);
    float2 e = (float2(x, y) + 0.5 - lensRect.xy - lensRect.zw * 0.5) / lensRect.zw * 2.0;
    float v = 1.0 - lensHow.z * sm(0.45, 1.35, length(e));
    float d = light < 0.0 ? max(0.0, 1.0 + light) * v : v;
    return o4(sum / al * d + max(0.0, light) * v, al);"""

    /** P0..P11 are the twelve numbers in A, B and C. */
    private fun named(src: String) = Regex("\\bP(\\d+)\\b").replace(src) { val i = it.groupValues[1].toInt(); "ABC"[i / 4] + "." + "xyzw"[i % 4] }

    val PORTS: Map<EffectType, Port> = Lenses.ALL.associate { l ->
        l.type to Port(MAIN, DECL + "float3 lens(float x, float y, float k, float im) {" + named(l.agsl) + "\n}\n") { g ->
            val s = LensSetup(g, l); val P = s.own
            f4("A", P[0], P[1], P[2], P[3]); f4("B", P[4], P[5], P[6], P[7]); f4("C", P[8], P[9], P[10], P[11])
            f4("lensAt", s.x, s.y, s.unit, s.k); f4("lensRect", s.rect.left, s.rect.top, s.rect.width(), s.rect.height())
            f4("lensHow", s.fringe, s.taps.toFloat(), s.dark, s.past.toFloat()); f4("lensPics", s.images.toFloat(), s.second, if (s.bare) 1f else 0f)
        }
    }
}
