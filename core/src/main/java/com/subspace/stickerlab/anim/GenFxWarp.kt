package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/** An angle (radians) folded onto the front half of a turn (−π/2..π/2), mirrored behind. */
private fun frontAngle(a: Float): Float {
    var v = a % TAU
    if (v > PIF) v -= TAU
    if (v < -PIF) v += TAU
    return if (abs(v) > PIF / 2f) sign(v) * (PIF - abs(v)) else v
}

/** The choices of a "shape" setting that measures the distance from a middle ([shapeLen]). */
val SHAPE_METRICS = arrayOf("Circle", "Square", "Diamond", "Hexagon")

/** How far (dx, dy) is from the middle, measured along [shape] ([SHAPE_METRICS]). */
fun shapeLen(dx: Float, dy: Float, shape: Int): Float = when (shape) {
    1 -> max(abs(dx), abs(dy))
    2 -> (abs(dx) + abs(dy)) * 0.70710678f
    3 -> max(abs(dx) * 0.8660254f + abs(dy) * 0.5f, abs(dy))
    else -> sqrt(dx * dx + dy * dy)
}

/** [shapeLen] in AGSL. */
const val SHAPE_LEN_AGSL = """
float shapeLen(float dx, float dy, float k) {
    if (k > 0.5 && k < 1.5) return max(abs(dx), abs(dy));
    if (k > 1.5 && k < 2.5) return (abs(dx) + abs(dy)) * 0.70710678;
    if (k > 2.5) return max(abs(dx) * 0.8660254 + abs(dy) * 0.5, abs(dy));
    return length(float2(dx, dy));
}
"""

/** Distort effects of the fourth set: every pixel taken from another place. */
fun GenReg.distortFx() {
    val D = EffectGroup.DISTORT
    fx(
        EffectType.PINCH_PULSE, "Pinch / bulge pulse", D, "Bulges out and pinches in around the anchor (− = pinch first).",
        listOf(f("amount", "Bulge (− pinch)", -1f, 1f, 0.5f, TrackHint.WIDTH), f("radius", "Radius", 0.1f, 1.5f, 0.8f, TrackHint.WIDTH), speed("Pulses", 0, 8, 2), ch("shape", "Shape", 0, *SHAPE_METRICS), f("swirl", "Swirls with it", -1f, 1f, 0f, TrackHint.ANGLE)),
        warp {
            val rr = max(2f, p("radius") * rad); val k = amt * (if (sp == 0) 1f else sin(TAU * sp * t)) * 0.85f
            val shape = i("shape"); val swirl = p("swirl") * 3f * k
            if (abs(k) < 0.01f) null else WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = shapeLen(dx, dy, shape)
                if (r < rr && r > 0.01f) { val sr = rr * (r / rr).pow(1f + k); val th = swirl * (1f - r / rr) * (1f - r / rr); val ca = cos(th); val sa = sin(th); o[0] = cx + (dx * ca - dy * sa) * sr / r; o[1] = cy + (dx * sa + dy * ca) * sr / r }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.VORTEX_RINGS, "Vortex rings", D, "Rings twisting one way and the other around the anchor.",
        listOf(f("amount", "Twist", 0f, 180f, 40f, TrackHint.ANGLE, "%.0f°"), f("rings", "Ring width", 0.05f, 1f, 0.3f, TrackHint.WIDTH), speed("Swings", 0, 8, 1), ch("shape", "Ring shape", 0, *SHAPE_METRICS), n("flow", "Rings move per swing (± = in / out)", -4, 4, 0)),
        warp {
            val rw = p("rings") * rad; val rr = rad * 1.3f
            val shape = i("shape"); val move = fr((i("flow") * sp) * t)
            val k = Math.toRadians(amt.toDouble()).toFloat() * (if (sp == 0) 1f else sin(TAU * sp * t))
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = shapeLen(dx, dy, shape)
                if (r < rr) {
                    val th = -k * sin(TAU * r / rw - TAU * move) * (1f - r / rr)
                    val ca = cos(th); val sa = sin(th)
                    o[0] = cx + dx * ca - dy * sa; o[1] = cy + dx * sa + dy * ca
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.JELLO, "Jello wobble", D, "Wobbles like jelly from a fixed bottom: the top lags behind.",
        listOf(amount("Wobble", 0.5f), speed("Wobbles", 1, 8, 2), ch("fixed", "Held at", 0, "Bottom", "Top", "Left", "Right"), f("lag", "Lag along it", 0f, 4f, 2f, TrackHint.ANGLE)),
        warp {
            // the held edge, and which way "away from it" is: along y (bottom / top) or x (left / right)
            val side = i("fixed"); val upright = side < 2; val lag = p("lag")
            val edge = when (side) { 1 -> bounds.top; 2 -> bounds.left; 3 -> bounds.right; else -> bounds.bottom }
            val sign = if (side == 0 || side == 3) 1f else -1f
            val len = (if (upright) bounds.height() else bounds.width()).coerceAtLeast(1f)
            val stretch = 1f + amt * 0.05f * sin(TAU * 2 * sp * t)
            WarpFn { x, y, o ->
                val away = (edge - (if (upright) y else x)) * sign
                val k = (away / len).coerceIn(0f, 1.5f)
                val sway = amt * 0.12f * u * k * sin(TAU * sp * t - k * lag)
                val from = edge - sign * (away / stretch)
                if (upright) { o[0] = x - sway; o[1] = from } else { o[1] = y - sway; o[0] = from }
            }
        },
        clip = false,
    )
    fx(
        EffectType.SQUASH_WAVE, "Squash wave", D, "Bulges travel up through the element, squeezing it in and out.",
        listOf(amount(def = 0.4f), n("waves", "Waves", 1, 4, 1, TrackHint.PLAIN), speed("Passes", -6, 6, 1), ch("dir", "Travel", 0, "Upright (squeezes sideways)", "Sideways (squeezes up and down)")),
        warp {
            val lying = i("dir") == 1
            val from = if (lying) bounds.left else bounds.top; val len = (if (lying) bounds.width() else bounds.height()).coerceAtLeast(1f); val wv = i("waves")
            WarpFn { x, y, o ->
                val sc = 1f + amt * 0.35f * sin(TAU * (((if (lying) x else y) - from) / len * wv + sp * t))
                if (lying) o[1] = cy + (y - cy) / sc else o[0] = cx + (x - cx) / sc
            }
        },
        clip = false,
    )
    fx(
        EffectType.SHOCKWAVE, "Shockwave", D, "A ring of force bursting out from the anchor.",
        listOf(amount(def = 0.6f), f("width", "Ring width", 0f, 1f, 0.3f, TrackHint.WIDTH), speed("Waves", 1, 8, 1), ch("shape", "Shape", 0, *SHAPE_METRICS), n("rings", "Rings at once", 1, 4, 1, TrackHint.PLAIN), f("flash", "Flash", 0f, 1f, 0.25f, TrackHint.PLAIN)),
        warp {
            val wp = (0.02f + p("width") * 0.15f) * u; val shape = i("shape"); val count = i("rings").coerceIn(1, 4); val flash = p("flash")
            val q = FloatArray(count) { fr(sp * t + it.toFloat() / count) }
            val rr = FloatArray(count) { q[it] * rad * 2.2f }
            val a0 = FloatArray(count) { amt * 0.06f * u * (1f - q[it]) }
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = shapeLen(dx, dy, shape)
                if (r > 0.01f) {
                    var d = 0f; var light = 0f
                    for (k in 0 until count) {
                        val e = exp(-((r - rr[k]) / wp).let { it * it })
                        d += a0[k] * e; light += flash * e * (1f - q[k]) * amt
                    }
                    o[0] = cx + dx * (r - d) / r; o[1] = cy + dy * (r - d) / r; o[3] = light
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.TAFFY, "Taffy stretch", D, "Pulled apart sideways like taffy, thinning in the middle.",
        listOf(amount(def = 0.5f), speed("Pulls", 1, 8, 1), ang("angle", "Pull direction", 0f), f("neck", "Thin part", 0.1f, 1f, 0.35f, TrackHint.WIDTH), f("wave", "Wobbles", 0f, 1f, 0f)),
        warp {
            val k = amt * pulse(); val s = 1f + k * 0.6f
            val ar = Math.toRadians(p("angle").toDouble()); val ca = cos(ar).toFloat(); val sa = sin(ar).toFloat()
            val hw = ((abs(ca) * bounds.width() + abs(sa) * bounds.height()) * p("neck")).coerceAtLeast(1f)
            val wave = p("wave") * 0.12f * u
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy
                val along = dx * ca + dy * sa; val across = dy * ca - dx * sa
                val na = along / s; val nb = across * (1f + k * 0.6f * exp(-(along / hw).let { it * it })) + wave * sin(TAU * (0.4f * along / hw - sp * t))
                o[0] = cx + na * ca - nb * sa; o[1] = cy + na * sa + nb * ca
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.MAGNIFIER, "Magnifier", D, "A magnifying glass gliding over the element.",
        listOf(f("zoom", "Zoom", 1.1f, 3f, 1.8f, TrackHint.WIDTH), size("Lens size", 0.35f), speed("Loops", 1, 4, 1), ch("shape", "Lens shape", 0, *SHAPE_METRICS), ch("path", "Path", 0, "Figure eight", "Circle", "Side to side", "Up and down"), f("rim", "Rim width", 0f, 0.3f, 0.06f, TrackHint.WIDTH)),
        warp {
            val path = i("path")
            val (lcx, lcy) = magnifierAt(path)
            val rr = (0.1f + p("size") * 0.8f) * rad; val z = p("zoom"); val shape = i("shape"); val out = 1f + p("rim")
            WarpFn { x, y, o ->
                val dx = x - lcx; val dy = y - lcy; val r = shapeLen(dx, dy, shape)
                if (r < rr * out) {
                    if (r < rr) { o[0] = lcx + dx / z; o[1] = lcy + dy / z; o[3] = if (dx + dy < -rr * 0.9f) 0.25f else 0f } else o[3] = -0.6f
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.GLASS_BLOCKS, "Glass blocks", D, "Seen through a wall of glass blocks (Wobbles: the glass ripples).",
        listOf(size("Block size", 0.3f), amount(def = 0.5f), speed("Wobbles", 0, 8, 0), ch("layout", "Layout", 0, "Squares", "Offset rows", "Offset columns"), f("grout", "Grout lines", 0f, 1f, 0f, TrackHint.WIDTH)),
        warp {
            val s = (0.03f + p("size") * 0.2f) * u
            val layout = i("layout"); val grout = p("grout") * 0.15f
            WarpFn { x, y, o ->
                val shx = if (layout == 1) 0.5f * (floor(y / s).toInt() and 1) else 0f
                val shy = if (layout == 2) 0.5f * (floor(x / s).toInt() and 1) else 0f
                val ix = floor(x / s - shx); val iy = floor(y / s - shy)
                val lx = x / s - shx - ix - 0.5f; val ly = y / s - shy - iy - 0.5f
                val wob = if (sp == 0) 0f else 0.08f * s * sin(TAU * (sp * t + hash(ix.toInt(), iy.toInt())))
                o[0] = (ix + 0.5f + shx) * s + lx * s * (1f - amt * 0.6f) + wob
                o[1] = (iy + 0.5f + shy) * s + ly * s * (1f - amt * 0.6f) - wob
                o[3] = -0.18f * amt * (abs(lx) + abs(ly)) + 0.1f * amt * (-lx - ly)
                if (grout > 0f && max(abs(lx), abs(ly)) > 0.5f - grout) o[3] = -0.45f
            }
        },
        clip = false,
    )
    fx(
        EffectType.RIBBED_GLASS, "Glass", D, "Seen through ribbed (fluted) glass (Slides: the ribs move).",
        listOf(f("rib", "Rib width", 0f, 1f, 0.25f, TrackHint.WIDTH), amount(def = 0.6f), ch("dir", "Ribs", 0, "Upright", "Lying", "Diagonal", "Other diagonal", "Rings"), speed("Slides", -4, 4, 0), f("shine", "Shine", 0f, 1f, 0.5f)),
        warp {
            val rp = (0.01f + p("rib") * 0.08f) * u; val dir = i("dir"); val light = 0.24f * p("shine")
            WarpFn { x, y, o ->
                // across the ribs: the unit vector the light is bent along
                var ax = 1f; var ay = 0f
                val v = when (dir) {
                    0 -> x
                    1 -> { ax = 0f; ay = 1f; y }
                    2 -> { ax = 0.70710678f; ay = 0.70710678f; (x + y) * 0.70710678f }
                    3 -> { ax = 0.70710678f; ay = -0.70710678f; (x - y) * 0.70710678f }
                    else -> {
                        val dx = x - cx; val dy = y - cy; val r = max(0.01f, sqrt(dx * dx + dy * dy))
                        ax = dx / r; ay = dy / r; r
                    }
                }
                val ph = TAU * (v / rp - sp * t)
                val d = amt * rp * 0.6f * sin(ph)
                o[0] = x + d * ax; o[1] = y + d * ay
                o[3] = light * amt * cos(ph)
            }
        },
        clip = false,
    )
    fx(
        EffectType.FUNHOUSE, "Funhouse mirror", D, "A curved mirror: stretched tall at one end, squat at the other, swapping back and forth.",
        listOf(amount(def = 0.5f), speed("Swaps", 0, 8, 1), ch("dir", "Curve runs", 0, "Top to bottom", "Side to side"), n("bumps", "Bumps in the glass", 0, 5, 0, TrackHint.PLAIN)),
        warp {
            val side = i("dir") == 1
            val from = if (side) bounds.left else bounds.top; val len = (if (side) bounds.width() else bounds.height()).coerceAtLeast(1f)
            val k = if (sp == 0) 1f else sin(TAU * sp * t)
            val g = 1f + amt * 0.8f * k; val bumps = i("bumps")
            WarpFn { x, y, o ->
                val rel = ((if (side) x else y) - from) / len
                val sc = 1f + amt * 0.6f * (0.5f - rel.coerceIn(0f, 1f)) * k + (if (bumps == 0) 0f else amt * 0.4f * sin(TAU * (bumps * rel - sp * t)))
                val along = if (rel in 0f..1f) from + len * rel.pow(max(0.2f, g)) else if (side) x else y
                if (side) { o[1] = cy + (y - cy) / sc; o[0] = along } else { o[0] = cx + (x - cx) / sc; o[1] = along }
            }
        },
        clip = false,
    )
    fx(
        EffectType.SPHERE_SPIN, "Sphere spin", D, "Wrapped around a ball that turns.",
        listOf(size("Ball size", 0.5f), speed("Turns", -4, 4, 1), amount("Shading", 0.5f), ang("tilt", "Axis tilt", 0f), n("wraps", "Pictures around it", 1, 4, 1, TrackHint.PLAIN), f("wobble", "Axis wobbles", 0f, 60f, 0f, TrackHint.ANGLE, "%.0f°")),
        warp {
            val rr = min(bounds.width(), bounds.height()) * 0.5f * (0.6f + p("size") * 0.8f)
            val wr = i("wraps").toFloat(); val ar = Math.toRadians(tiltNow().toDouble()); val ca = cos(ar).toFloat(); val sa = sin(ar).toFloat()
            WarpFn { x, y, o ->
                val ox = x - cx; val oy = y - cy
                // the offset seen along the tilted axis (the light stays where it is)
                val dx = ox * ca + oy * sa; val dy = oy * ca - ox * sa; val r2 = ox * ox + oy * oy
                if (r2 >= rr * rr) { o[2] = 0f; return@WarpFn }
                val zz = sqrt(rr * rr - r2)
                val lon = (atan2(dx, zz) + TAU * sp * t).let { frontAngle(it * wr) }
                val lat = asin((dy / rr).coerceIn(-1f, 1f)).let { if (wr > 1f) frontAngle(it * wr) else it }
                val qx = rr * lon / (PIF / 2f); val qy = rr * lat / (PIF / 2f)
                o[0] = cx + qx * ca - qy * sa; o[1] = cy + qx * sa + qy * ca
                o[3] = -(1f - zz / rr) * 0.6f * amt + (if (ox + oy < -rr * 0.6f && r2 > rr * rr * 0.2f) 0.15f * amt else 0f)
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.CYLINDER_SPIN, "Cylinder spin", D, "Wrapped around an upright drum that turns.",
        listOf(size("Drum width", 0.5f), speed("Turns", -4, 4, 1), amount("Shading", 0.5f), ch("axis", "Drum", 0, "Upright", "Lying"), n("wraps", "Pictures around it", 1, 4, 1, TrackHint.PLAIN), f("bow", "Bowed edges", -1f, 1f, 0f)),
        warp {
            val lying = i("axis") == 1
            val rr = (if (lying) bounds.height() else bounds.width()) * 0.5f * (0.7f + p("size") * 0.6f)
            val wr = i("wraps").toFloat(); val bow = p("bow") * 0.4f * rr
            WarpFn { x, y, o ->
                val dx = if (lying) y - cy else x - cx
                if (abs(dx) >= rr) { o[2] = 0f; return@WarpFn }
                val th = frontAngle((asin(dx / rr) + TAU * sp * t) * wr)
                // seen from above or below: the rows curve round the drum
                if (bow != 0f) { val by = bow * (1f - cos(asin(dx / rr))); if (lying) o[0] = x + by else o[1] = y + by }
                if (lying) o[1] = cy + rr * th / (PIF / 2f) else o[0] = cx + rr * th / (PIF / 2f)
                o[3] = -(1f - cos(asin(dx / rr))) * 0.6f * amt
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.WAVING_FLAG, "Waving flag", D, "Waves like a flag on a pole at the left, with shading in the folds.",
        listOf(amount(def = 0.5f), n("waves", "Waves", 1, 4, 2, TrackHint.PLAIN), speed("Speed", -6, 6, 2), ch("pole", "Pole at", 0, "Left", "Right", "Top", "Bottom"), f("shade", "Fold shading", 0f, 1f, 0.5f)),
        warp {
            val pole = i("pole"); val hung = pole >= 2
            val from = when (pole) { 1 -> bounds.right; 2 -> bounds.top; 3 -> bounds.bottom; else -> bounds.left }
            val len = (if (hung) bounds.height() else bounds.width()).coerceAtLeast(1f) * (if (pole == 1 || pole == 3) -1f else 1f)
            val wv = i("waves"); val shade = 0.4f * p("shade")
            WarpFn { x, y, o ->
                val k = (((if (hung) y else x) - from) / len).coerceIn(0f, 1.2f)
                val ph = TAU * (k * wv - sp * t)
                val side = amt * 0.06f * u * sin(ph) * k; val along = amt * 0.01f * u * cos(ph) * k
                if (hung) { o[0] = x - side; o[1] = y - along } else { o[1] = y - side; o[0] = x - along }
                o[3] = shade * amt * cos(ph) * k
            }
        },
        clip = false,
    )
    fx(
        EffectType.LIQUID_WOBBLE, "Liquid wobble", D, "Big, slow, liquid wobbles all over.",
        listOf(amount(def = 0.5f), size("Wobble size", 0.4f), speed("Wobbles", 1, 4, 1), ch("axis", "Wobbles", 0, "All ways", "Sideways", "Up and down"), n("seed", "Seed", 0, 99, 0, TrackHint.PLAIN)),
        warp {
            val sc = (0.1f + p("size") * 0.5f) * u; val a0 = amt * 0.05f * u; val axis = i("axis")
            WarpFn { x, y, o ->
                if (axis != 2) o[0] = x + a0 * (loopNoise(x / sc, y / sc, sp) - 0.5f) * 2f
                if (axis != 1) o[1] = y + a0 * (loopNoise(x / sc, y / sc, sp, 1.5f, 7) - 0.5f) * 2f
            }
        },
        clip = false,
    )
    fx(
        EffectType.STRETCH_SMEAR, "Stretch smear", D, "Everything past a moving line is smeared out from it.",
        listOf(
            ch("dir", "Smear", 0, "Down", "Up", "Left", "Right", "Out from a column", "Out from a row"), amount("Line travel", 0.6f), speed("Sweeps", 1, 8, 1),
            f("position", "Line position", 0f, 1f, 0.5f, TrackHint.HEIGHT), f("fade", "Fade out", 0f, 1f, 0f),
        ),
        warp {
            val d = i("dir"); val k = p("position") + 0.45f * amt * sin(TAU * sp * t)
            val ly = bounds.top + bounds.height() * (if (d == 1) 1f - k else k)
            val lx = bounds.left + bounds.width() * (if (d == 2) 1f - k else k)
            val fade = p("fade")
            // "Out from a ...": everything farther than this from the middle line repeats the pixel there
            val half = (if (d == 4) bounds.width() else bounds.height()) * abs(k - 0.5f + 0.02f)
            val span = (if (d == 0 || d == 1 || d == 5) bounds.height() else bounds.width()).coerceAtLeast(1f)
            WarpFn { x, y, o ->
                var past = 0f
                when (d) {
                    0 -> if (y > ly) { past = y - ly; o[1] = ly }
                    1 -> if (y < ly) { past = ly - y; o[1] = ly }
                    2 -> if (x < lx) { past = lx - x; o[0] = lx }
                    3 -> if (x > lx) { past = x - lx; o[0] = lx }
                    4 -> if (abs(x - cx) > half) { past = abs(x - cx) - half; o[0] = if (x < cx) cx - half else cx + half }
                    else -> if (abs(y - cy) > half) { past = abs(y - cy) - half; o[1] = if (y < cy) cy - half else cy + half }
                }
                if (fade > 0f && past > 0f) o[2] = 1f - min(1f, past / span * fade * 2f)
            }
        },
        clip = false,
    )
    fx(
        EffectType.SLICE_SHIFT, "Slice shift", D, "Horizontal slices sliding back and forth against each other.",
        listOf(n("slices", "Slices", 2, 24, 8, TrackHint.PLAIN), amount(def = 0.4f), speed("Slides", 1, 8, 1), ch("dir", "Cut", 0, "Across (rows)", "Down (columns)", "Diagonal", "Other diagonal"), b("alt", "Alternate directions", true)),
        warp {
            val sl = i("slices"); val dir = i("dir"); val alt = p("alt") > 0.5f
            val r2 = 0.70710678f
            // across the slices (ax, ay) and along them (bx, by)
            val ax = when (dir) { 1 -> 1f; 2 -> r2; 3 -> -r2; else -> 0f }
            val ay = when (dir) { 1 -> 0f; 2, 3 -> r2; else -> 1f }
            val bx = ay; val by = -ax
            val span = abs(ax) * bounds.width() + abs(ay) * bounds.height()
            val sh = (span / sl).coerceAtLeast(0.01f)
            val from = when (dir) { 1 -> bounds.left; 2, 3 -> ax * bounds.centerX() + ay * bounds.centerY() - span / 2f; else -> bounds.top }
            WarpFn { x, y, o ->
                val k = floor((ax * x + ay * y - from) / sh).toInt()
                val d = amt * 0.12f * u * sin(TAU * (sp * t + k * 0.37f)) * (if (!alt || k % 2 == 0) 1f else -1f)
                o[0] = x - d * bx; o[1] = y - d * by
            }
        },
        clip = false,
    )
    fx(
        EffectType.BUBBLE_LENSES, "Bubble lenses", D, "A grid of little lenses swelling one after another.",
        listOf(size("Lens size", 0.3f), amount(def = 0.6f), speed("Swells", 0, 8, 1), ch("layout", "Layout", 0, "Grid", "Offset rows"), ch("order", "Swelling", 0, "Random", "Wave across", "From the middle")),
        warp {
            val s = (0.04f + p("size") * 0.2f) * u
            val offset = i("layout") == 1; val order = i("order")
            WarpFn { x, y, o ->
                val iy = floor(y / s); val shx = if (offset) 0.5f * (iy.toInt() and 1) else 0f
                val ix = floor(x / s - shx)
                val ccx = (ix + 0.5f + shx) * s; val ccy = (iy + 0.5f) * s
                val dx = x - ccx; val dy = y - ccy; val r = sqrt(dx * dx + dy * dy); val rr = s * 0.48f
                if (r < rr && r > 0.01f) {
                    val ph = when (order) {
                        1 -> -(ccx + ccy) / (s * 8f)
                        2 -> -sqrt((ccx - cx) * (ccx - cx) + (ccy - cy) * (ccy - cy)) / (s * 5f)
                        else -> hash(ix.toInt(), iy.toInt())
                    }
                    val k = amt * (if (sp == 0) 1f else 0.5f + 0.5f * sin(TAU * (sp * t + ph)))
                    val sr = rr * (r / rr).pow(1f + k)
                    o[0] = ccx + dx * sr / r; o[1] = ccy + dy * sr / r
                    o[3] = if (r > rr * 0.9f) -0.25f * k else 0.1f * k * (1f - r / rr)
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.SPIRAL_WARP, "Spiral warp", D, "Twisted into an endless spiral around the anchor (Turns: it spins).",
        listOf(f("amount", "Twist (− = other way)", -1f, 1f, 0.4f, TrackHint.ANGLE), speed("Turns", -4, 4, 0), ch("curve", "Spiral", 0, "Logarithmic", "Even turns", "Waves in and out")),
        warp {
            val curve = i("curve")
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = max(sqrt(dx * dx + dy * dy), rad * 0.05f)
                val bend = when (curve) { 1 -> (r / rad - 1f) * 2f; 2 -> sin(TAU * r / rad) * 0.6f; else -> ln(r / rad) }
                val th = -(amt * PIF * bend + TAU * sp * t)
                val ca = cos(th); val sa = sin(th)
                o[0] = cx + dx * ca - dy * sa; o[1] = cy + dx * sa + dy * ca
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.WIND_BLOW, "Wind blow", D, "Bent by gusts of wind, more at the top (− = blows the other way).",
        listOf(f("amount", "Wind (− = left)", -1f, 1f, 0.5f, TrackHint.WIDTH), speed("Gusts", 1, 8, 2), ch("fixed", "Held at", 0, "Bottom", "Top", "Left", "Right"), f("flutter", "Flutter", 0f, 1f, 0.15f, TrackHint.NOISE)),
        warp {
            val side = i("fixed"); val upright = side < 2; val fl = p("flutter")
            val edge = when (side) { 1 -> bounds.top; 2 -> bounds.left; 3 -> bounds.right; else -> bounds.bottom }
            val len = (if (upright) bounds.height() else bounds.width()).coerceAtLeast(1f) * (if (side == 1 || side == 2) -1f else 1f)
            val gust = 0.6f + 0.4f * sin(TAU * sp * t)
            WarpFn { x, y, o ->
                val a = if (upright) y else x
                val k = ((edge - a) / len).coerceIn(0f, 1.3f).pow(1.5f)
                val flutter = fl * sin(TAU * (a / (0.05f * u) + 3 * sp * t))
                val d = amt * 0.12f * u * k * (gust + flutter * k)
                if (upright) o[0] = x - d else o[1] = y - d
            }
        },
        clip = false,
    )
    fx(
        EffectType.QUAKE_SPLIT, "Quake split", D, "Cracks down the middle and the halves shake apart.",
        listOf(amount(def = 0.5f), f("jag", "Jagged crack", 0f, 1f, 0.6f, TrackHint.NOISE), speed("Quakes", 1, 8, 2), ch("dir", "Crack", 0, "Upright", "Lying"), f("light", "Crack dark / glowing", -1f, 1f, -0.7f)),
        warp {
            val jag = p("jag"); val off = amt * 0.035f * u * abs(sin(PIF * fr(sp * t))).pow(0.5f)
            val lying = i("dir") == 1; val light = p("light")
            WarpFn { x, y, o ->
                val a = if (lying) y else x; val b = if (lying) x else y
                val crack = (if (lying) cy else cx) + (if (lying) bounds.height() else bounds.width()) * 0.12f * jag * (noise(b / (0.06f * u), 0.5f) - 0.5f) * 2f
                val side = if (a < crack) -1f else 1f
                val na = a - side * off; val nb = b + side * off * 0.6f
                if (lying) { o[0] = nb; o[1] = na } else { o[0] = na; o[1] = nb }
                if (abs(a - crack) < off * 1.2f) o[3] = light
            }
        },
        clip = false,
    )
    fx(
        EffectType.CRACKED_GLASS, "Cracked glass", D, "Seen through cracked glass: shards slightly out of line.",
        listOf(size("Shard size", 0.4f), amount(def = 0.5f), speed("Wobbles", 0, 8, 0), seed(), f("edges", "Crack lines", -1f, 1f, 0.5f), ch("pattern", "Cracks", 0, "Shards", "Struck in the middle", "Square panes")),
        warp {
            val s = (0.05f + p("size") * 0.3f) * u; val line = p("edges"); val pattern = i("pattern"); val cv = FloatArray(3)
            WarpFn { x, y, o ->
                val v = if (pattern == 0) vor(x, y, s) else cracks(pattern, x, y, s, cv)
                val id = (v[2] * 1e6f).toInt(); val edge = v[1]
                val wob = if (sp == 0) 1f else 0.6f + 0.4f * sin(TAU * (sp * t + v[2]))
                val k = amt * 0.025f * u * wob
                o[0] = x + (hash(id, 1) - 0.5f) * k; o[1] = y + (hash(id, 2) - 0.5f) * k
                o[3] = (hash(id, 3) - 0.5f) * 0.2f * amt + (if (edge < 0.025f) line * amt else 0f)
            }
        },
        anchor = "Struck at", clip = false,
    )
    fx(
        EffectType.LINE_BOIL, "Line boil", D, "Hand-drawn jitter: the picture wiggles a little on every drawing.",
        listOf(amount(def = 0.5f), size("Wiggle size", 0.3f), speed("Drawings / loop", 1, 24, 8), ch("axis", "Wiggles", 0, "All ways", "Sideways", "Up and down"), n("seed", "Seed", 0, 99, 0, TrackHint.PLAIN), f("rough", "Rough lines", 0f, 1f, 0f)),
        warp {
            val sc = (0.01f + p("size") * 0.06f) * u; val a0 = amt * 0.006f * u; val st = step(n); val axis = i("axis"); val rough = p("rough") * a0
            WarpFn { x, y, o ->
                if (axis != 2) o[0] = x + a0 * (noise(x / sc, y / sc, st * 31) - 0.5f) * 2f
                if (axis != 1) o[1] = y + a0 * (noise(x / sc, y / sc, st * 31 + 7) - 0.5f) * 2f
                if (rough > 0f) {
                    if (axis != 2) o[0] += rough * (noise(x * 4f / sc, y * 4f / sc, st * 31 + 11) - 0.5f) * 2f
                    if (axis != 1) o[1] += rough * (noise(x * 4f / sc, y * 4f / sc, st * 31 + 17) - 0.5f) * 2f
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.TILE_SHUFFLE, "Tile shuffle", D, "Cut into tiles that swap places, like a sliding puzzle gone wild.",
        listOf(n("tiles", "Tiles per side", 2, 10, 4, TrackHint.PLAIN), amount("Chance", 0.5f), speed("Shuffles / loop", 1, 12, 4), seed(), ch("flip", "Moved tiles", 0, "As they are", "Mirrored", "Upside down", "Turned"), f("gap", "Gaps", 0f, 1f, 0f, TrackHint.WIDTH)),
        warp {
            val nt = i("tiles").coerceAtLeast(2); val tw = bounds.width() / nt; val th = bounds.height() / nt; val st = step(n)
            val bl = bounds.left; val bt = bounds.top; val flip = i("flip"); val gap = p("gap") * 0.2f
            WarpFn { x, y, o ->
                val ix = floor((x - bl) / tw).toInt(); val iy = floor((y - bt) / th).toInt()
                if (ix !in 0 until nt || iy !in 0 until nt) return@WarpFn
                val k = iy * nt + ix
                var lx = (x - bl) / tw - ix; var ly = (y - bt) / th - iy
                if (gap > 0f && (min(lx, 1f - lx) < gap / 2f || min(ly, 1f - ly) < gap / 2f)) { o[2] = 0f; return@WarpFn }
                if (hash(k, st) < amt) {
                    val j = (hash(k, st, 2) * nt * nt).toInt().coerceIn(0, nt * nt - 1)
                    if (flip == 0) { o[0] = x - ix * tw + (j % nt) * tw; o[1] = y - iy * th + (j / nt) * th }
                    else {
                        if (flip == 1) lx = 1f - lx
                        else if (flip == 2) ly = 1f - ly
                        else { val tmp = lx; lx = 1f - ly; ly = tmp }
                        o[0] = bl + ((j % nt) + lx) * tw; o[1] = bt + ((j / nt) + ly) * th
                    }
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.RING_ROTATE, "Ring rotate", D, "Cut into rings that turn, every other one the other way.",
        listOf(n("rings", "Rings", 2, 12, 5, TrackHint.PLAIN), f("radius", "Radius", 0.2f, 2f, 1.1f, TrackHint.WIDTH), speed("Turns", -4, 4, 1), b("alt", "Alternate directions", true), ch("shape", "Ring shape", 0, *SHAPE_METRICS)),
        warp {
            val rr = p("radius") * rad; val nr = i("rings").coerceAtLeast(2); val alt = p("alt") > 0.5f; val shape = i("shape")
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = shapeLen(dx, dy, shape)
                if (r < rr) {
                    val k = (r / rr * nr).toInt()
                    val th = -TAU * sp * t * (if (alt && k % 2 == 1) -1f else 1f)
                    val ca = cos(th); val sa = sin(th)
                    o[0] = cx + dx * ca - dy * sa; o[1] = cy + dx * sa + dy * ca
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.BLOCK_GLITCH, "Block glitch", D, "Random blocks of the picture jump out of place.",
        listOf(amount(def = 0.5f), n("blocks", "Blocks", 1, 16, 6, TrackHint.PLAIN), speed("Glitches / loop", 1, 24, 8), seed(), ch("dir", "Jumps", 0, "Sideways", "Up and down"), f("tint", "Block brightness", 0f, 1f, 0.5f)),
        warp {
            val st = step(n); if (hash(st, 99) < 0.25f) return@warp null
            val down = i("dir") == 1; val tint = 0.2f * p("tint")
            val nb = i("blocks"); val bw = bounds.width(); val bh = bounds.height()
            val rx = FloatArray(nb) { bounds.left + hash(st, it, 1) * bw }; val ry = FloatArray(nb) { bounds.top + hash(st, it, 2) * bh }
            val rw = FloatArray(nb) { (if (down) 0.03f + 0.15f * hash(st, it, 4) else 0.1f + 0.4f * hash(st, it, 3)) * bw }
            val rh = FloatArray(nb) { (if (down) 0.1f + 0.4f * hash(st, it, 3) else 0.03f + 0.15f * hash(st, it, 4)) * bh }
            val ox = FloatArray(nb) { (hash(st, it, 5) - 0.5f) * amt * (if (down) 0.05f else 0.4f) * bw }
            val oy = FloatArray(nb) { (hash(st, it, 6) - 0.5f) * amt * (if (down) 0.4f else 0.05f) * bh }
            WarpFn { x, y, o ->
                for (k in 0 until nb) if (x >= rx[k] && x < rx[k] + rw[k] && y >= ry[k] && y < ry[k] + rh[k]) {
                    o[0] = x + ox[k]; o[1] = y + oy[k]; o[3] = if (k % 2 == 0) tint else -tint
                    break
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.V_ROLL, "Vertical roll", D, "The picture rolls through like a TV losing its vertical hold.",
        listOf(f("amount", "Black bar", 0f, 1f, 0.4f, TrackHint.HEIGHT), speed("Rolls", -4, 4, 1), ch("dir", "Rolls", 0, "Up and down", "Sideways"), n("copies", "Pictures at once", 1, 4, 1, TrackHint.PLAIN)),
        warp {
            val side = i("dir") == 1
            val from = if (side) bounds.left else bounds.top; val to = if (side) bounds.right else bounds.bottom
            val len = (if (side) bounds.width() else bounds.height()).coerceAtLeast(1f); val bar = amt * 0.06f; val many = i("copies")
            WarpFn { x, y, o ->
                val a = if (side) x else y
                if (a < from || a > to) return@WarpFn
                val q = fr((a - from) / len * many + sp * t)
                if (side) o[0] = from + q * len else o[1] = from + q * len
                if (q < bar || q > 1f - bar * 0.3f) o[3] = -1f
            }
        },
        clip = false,
    )
}

/** Where the magnifier's lens is now on its [path] (Figure eight, Circle, Side to side, Up and down). */
fun Gx.magnifierAt(path: Int): Pair<Float, Float> {
    val w1 = bounds.width() * 0.3f; val h1 = bounds.height() * 0.25f
    val a = TAU * sp * t
    return when (path) {
        1 -> (cx + w1 * cos(a)) to (cy + h1 * sin(a))
        2 -> (cx + w1 * sin(a)) to cy
        3 -> cx to (cy + h1 * sin(a))
        else -> (cx + w1 * sin(a)) to (cy + h1 * sin(TAU * 2 * sp * t))
    }
}

/** The shard at ([x], [y]) of glass struck at the center (1) or of square panes (2), shards [s] large, as [vor] gives it: into [v]. */
fun Gx.cracks(pattern: Int, x: Float, y: Float, s: Float, v: FloatArray): FloatArray {
    if (pattern == 2) {
        val gx = x / s; val gy = y / s; val ix = floor(gx); val iy = floor(gy); val fx = gx - ix; val fy = gy - iy
        v[1] = min(min(fx, 1f - fx), min(fy, 1f - fy)); v[2] = hash(ix.toInt(), iy.toInt(), 9)
        return v
    }
    val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
    val a = (atan2(dy, dx) / TAU + 0.5f) * 13f; val ia = min(12f, floor(a)); val fa = a - ia
    val q = 1.6f * kotlin.math.ln(1f + r / s) + 0.9f * hash(ia.toInt(), 5, 3); val iq = floor(q); val fq = q - iq
    v[1] = min(min(fa, 1f - fa) * TAU / 13f * r / s, min(fq, 1f - fq) * (1f + r / s) / 1.6f)
    v[2] = hash(ia.toInt(), iq.toInt(), 9)
    return v
}

/** How far the spinning ball leans now, in degrees. */
fun Gx.tiltNow(): Float = p("tilt") + p("wobble") * sin(TAU * max(1, abs(sp)) * t)

/** Dolly zoom: how far the edges are in (−) or out now. */
fun Gx.dollyNow(): Float = amt * 0.5f * when (i("way")) { 1 -> -pulse(); 2 -> pulse(); else -> sin(TAU * sp * t) }

/** Draws the layer moved by [m] (camera moves). */
private fun Gx.moved(c: Canvas, p: Paint, m: Matrix, alpha: Float = 1f) {
    p.reset(); p.isFilterBitmap = true; p.isAntiAlias = true
    p.alpha = (alpha.coerceIn(0f, 1f) * 255).toInt()
    ctx.layer.draw(c, m, p)
}

/** Camera effects of the fourth set: the whole layer moved like a camera would. */
fun GenReg.cameraFx() {
    val K = EffectGroup.CAMERA
    fx(
        EffectType.HANDHELD, "Handheld", K, "The gentle drift and sway of a camera held by hand.",
        listOf(amount(def = 0.5f), speed("Detail", 1, 4, 1), f("roll", "Roll", 0f, 8f, 1f, TrackHint.PLAIN, "×%.2f"), f("zoom", "Zoom drift", 0f, 1f, 0f), f("nerves", "Nervous twitches", 0f, 1f, 0f), f("breath", "Breathing", 0f, 1f, 0f, TrackHint.HEIGHT)),
        // the same move the camera's view folds in (CameraMoves)
        draw { c, p -> moved(c, p, CameraMoves.matrix(m, t, cx, cy, u)!!); true },
        anchor = "Turn center", clip = false,
    )
    fx(
        EffectType.DOLLY_ZOOM, "Dolly zoom", K, "The vertigo shot: the middle stays, the edges rush in and out.",
        listOf(amount(def = 0.5f), speed("Zooms", 1, 4, 1), f("falloff", "Middle kept", 0.5f, 4f, 1.5f, TrackHint.WIDTH), ch("way", "Edges rush", 0, "In and out", "Only in", "Only out"), warpShape()),
        warp {
            val k = dollyNow(); val keep = p("falloff"); val shape = i("shape")
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = shapeLen(dx, dy, shape)
                val s = 1f + k * (r / rad).pow(keep)
                o[0] = cx + dx / s; o[1] = cy + dy / s
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.WHIP_PAN, "Whip pan", K, "A fast blurred swish out of the frame and back in from the other side.",
        listOf(amount("Distance", 0.6f), ang("angle", "Direction", 0f), speed("Whips", 1, 4, 1), f("hold", "Still time", 0f, 0.9f, 0.6f, TrackHint.WIDTH), f("blur", "Motion blur", 0f, 3f, 1f, TrackHint.SOFTNESS), ch("back", "Comes back", 0, "From the other side", "The way it went"), f("spin", "Turns with it", -180f, 180f, 0f, TrackHint.ANGLE, "%.0f°"), f("zoom", "Smaller on the way", -1f, 1f, 0f)),
        draw { c, p ->
            val q = fr(n * t); val hd = p("hold").coerceIn(0f, 0.9f)
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val dist = amt * 1.5f * u; val same = i("back") == 1; val spin = p("spin"); val zoom = p("zoom")
            fun off(v: Float): Float { if (v < hd) return 0f; val k = (v - hd) / (1f - hd); return if (k < 0.5f) sm(0f, 0.5f, k) else (sm(0.5f, 1f, k) - 1f) * (if (same) -1f else 1f) }
            val o0 = off(q)
            val moving = q >= hd
            if (!moving) { moved(c, p, Matrix()); return@draw true }
            val copies = 8
            for (k in 0 until copies) {
                val oo = off((q - k * 0.006f * p("blur")).coerceAtLeast(0f)).let { if (abs(it - o0) > 0.5f) o0 else it }
                val m = Matrix()
                if (spin != 0f) m.postRotate(spin * oo, cx, cy)
                if (zoom != 0f) { val z = 1f - 0.8f * zoom * abs(oo); m.postScale(z, z, cx, cy) }
                m.postTranslate(ca * dist * oo, sa * dist * oo)
                moved(c, p, m, 1.6f / copies)
            }
            true
        },
        clip = false,
    )
    fx(
        EffectType.CRASH_ZOOM, "Crash zoom", K, "Zooms in with sudden jolts, step by step, then starts over.",
        listOf(amount(def = 0.5f), n("steps", "Steps", 2, 5, 3, TrackHint.PLAIN), speed("Times / loop", 1, 4, 1),
            ch("way", "Zoom", 0, "In", "Out"), f("turn", "Turn per step", -45f, 45f, 0f, TrackHint.ANGLE, "%.0f°"), f("jolt", "Jolt", 0f, 5f, 1f, TrackHint.PLAIN, "×%.2f")),
        // the same move the camera's view folds in (CameraMoves)
        draw { c, p -> moved(c, p, CameraMoves.matrix(m, t, cx, cy, u)!!); true },
        anchor = "Zoom center", clip = false,
    )
    fx(
        EffectType.BARREL_ROLL, "Barrel roll", K, "A full roll of the camera with a little dip, then a rest.",
        listOf(amount("Dip", 0.4f), speed("Rolls (±)", -4, 4, 1), f("hold", "Rest", 0f, 0.9f, 0.4f, TrackHint.WIDTH),
            n("turns", "Turns per roll", 1, 4, 1), f("swerve", "Swerve", -1f, 1f, 0f), ch("way", "On the way", 0, "Smaller", "Bigger")),
        // the same move the camera's view folds in (CameraMoves)
        draw { c, p -> moved(c, p, CameraMoves.matrix(m, t, cx, cy, u)!!); true },
        anchor = "Turn center", clip = false,
    )
    fx(
        EffectType.SURVEILLANCE_PAN, "Surveillance pan", K, "Pans slowly side to side, pausing at each end like a security camera.",
        listOf(amount("Pan", 0.5f), speed("Pans", 1, 4, 1), f("hold", "Pause", 0f, 0.8f, 0.3f, TrackHint.WIDTH),
            ang("angle", "Direction", 0f), f("lean", "Lean at the ends", -30f, 30f, 0f, TrackHint.ANGLE, "%.0f°"), f("near", "Closer at the ends", 0f, 1f, 0f), n("steps", "In jerks (0 = smooth)", 0, 12, 0, TrackHint.PLAIN)),
        // the same move the camera's view folds in (CameraMoves)
        draw { c, p -> moved(c, p, CameraMoves.matrix(m, t, cx, cy, u)!!); true },
        clip = false,
    )
    fx(
        EffectType.DUTCH_SWING, "Dutch tilt swing", K, "The camera tilts one way and the other.",
        listOf(f("amount", "Tilt", 0f, 30f, 12f, TrackHint.ANGLE, "%.0f°"), speed("Swings", 1, 8, 1),
            f("lean", "Leans to", -45f, 45f, 0f, TrackHint.ANGLE, "%.0f°"), f("hold", "Pause at the ends", 0f, 0.9f, 0f, TrackHint.WIDTH), f("zoom", "Zoom in", 0f, 1f, 0f), f("aside", "Swings aside", -1f, 1f, 0f), f("near", "Closer at the ends", 0f, 1f, 0f)),
        // the same move the camera's view folds in (CameraMoves)
        draw { c, p -> moved(c, p, CameraMoves.matrix(m, t, cx, cy, u)!!); true },
        anchor = "Turn center", clip = false,
    )
    fx(
        EffectType.SPIN_ZOOM, "Spin zoom", K, "Spins around while zooming in and back out.",
        listOf(amount("Zoom", 0.5f), speed("Spins (±)", -4, 4, 1), ch("way", "Zoom goes", 0, "In", "Out"), ch("ease", "Turning", 0, "Steady", "Starts and stops")),
        // the same move the camera's view folds in (CameraMoves)
        draw { c, p -> moved(c, p, CameraMoves.matrix(m, t, cx, cy, u)!!); true },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.STUTTER, "Stutter (low fps)", K, "Plays the element's motion in a few choppy poses (draws the bare element: effects above this one are left out).",
        listOf(n("speed", "Poses / loop", 2, 24, 6, TrackHint.SPEED), ch("order", "Plays", 0, "Forward", "Backward", "Back and forth", "Random"), n("ghosts", "Ghosts of poses before", 0, 4, 0, TrackHint.PLAIN)),
        draw { c, p ->
            val db = ctx.drawBase ?: return@draw false
            val fps = n.coerceAtLeast(2)
            val order = i("order"); val now = floor(t * fps).toInt()
            // the pose of [k] steps ago
            fun pose(k: Int, a: Float) {
                val s = Math.floorMod(now - k, fps); val at = when (order) { 1 -> fps - 1 - s; 2 -> (fps - 1) - abs(2 * s - (fps - 1)); 3 -> (hash(s, 64) * fps).toInt().coerceAtMost(fps - 1); else -> s }
                p.reset(); p.isFilterBitmap = true; p.isAntiAlias = true
                if (a < 1f) p.alpha = (a * 255f).toInt()
                db(at.toFloat() / fps, c, p)
            }
            val g = i("ghosts")
            for (k in g downTo 1) pose(k, 0.6f * (1f - k / (g + 1f)))
            pose(0, 1f); true
        },
        clip = false,
    )
    fx(
        EffectType.WALKING_CAM, "Walking cam", K, "The bob and sway of a camera carried while walking.",
        listOf(amount(def = 0.5f), speed("Steps (pairs)", 1, 8, 2), f("sway", "Sway", 0f, 8f, 1f, TrackHint.PLAIN, "×%.2f"), f("bob", "Bob", 0f, 5f, 1f, TrackHint.PLAIN, "×%.2f")),
        // the same move the camera's view folds in (CameraMoves)
        draw { c, p -> moved(c, p, CameraMoves.matrix(m, t, cx, cy, u)!!); true },
        anchor = "Turn center", clip = false,
    )
}
