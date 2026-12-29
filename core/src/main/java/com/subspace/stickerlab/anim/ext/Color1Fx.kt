package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Signed shortest distance from hue [b] to hue [a] on the circle (-0.5..0.5). */
private fun c1Sig(a: Float, b: Float): Float {
    var d = (a - b) % 1f
    if (d > 0.5f) d -= 1f else if (d < -0.5f) d += 1f
    return d
}

/** The marker hues of each "Markers from" of Hue quantize. */
internal val MARKER_HUES = arrayOf(
    floatArrayOf(0f, 0.08f, 0.15f, 0.33f, 0.5f, 0.6f, 0.75f, 0.9f),
    floatArrayOf(0f, 0.125f, 0.25f, 0.375f, 0.5f, 0.625f, 0.75f, 0.875f),
    floatArrayOf(0f, 0.03f, 0.06f, 0.09f, 0.11f, 0.14f, 0.95f, 0.91f),
    floatArrayOf(0.4f, 0.45f, 0.5f, 0.54f, 0.58f, 0.63f, 0.7f, 0.78f),
)

/** What a Screen wash adds to red, green and blue, per "Screen color". */
internal val WASH_SPILLS = arrayOf(floatArrayOf(-0.12f, 0.45f, -0.15f), floatArrayOf(-0.15f, -0.05f, 0.45f), floatArrayOf(0.45f, -0.12f, -0.15f))

/** How far the hue has gone round (0..1) at each beat of Hue strobe, per "Order". */
internal fun Gx.strobeHues(): FloatArray {
    val beats = i("beats").coerceAtLeast(2); val jump = i("jump").coerceAtLeast(1); val order = i("order")
    return FloatArray(beats) { st ->
        when (order) {
            1 -> ((beats - st) * jump % beats) / beats.toFloat()
            2 -> (min(st, beats - st) * jump % beats) / beats.toFloat()
            3 -> hash(st, jump, 7)
            else -> ((st * jump) % beats) / beats.toFloat()
        }
    }
}

/** Color effects, set 1: hue, channel, saturation play. */
fun GenReg.color1Fx() {
    val C = EffectGroup.COLOR

    fx(
        EffectType.HUE_PINGPONG, "Hue ping-pong", C, "Hue swings back and forth over a limited arc instead of looping the wheel.",
        listOf(f("arc", "Arc", 0f, 180f, 60f, TrackHint.HUE, "%.0f°"), amount(def = 1f), speed("Swings", 1, 8, 1), f("center", "Middle of the swing", -180f, 180f, 0f, TrackHint.HUE, "%.0f°")) + across(),
        recolor {
            val hs = FloatArray(3)
            val arc = p("arc") / 360f; val mid = p("center") / 360f; val ac = Across(this)
            val k = amt
            PixFn { c, x, y ->
                hsv(c, hs)
                if (hs[1] < 0.03f) c else mixRgb(c, fromHsv(hs[0] + (arc * ac.osc(x, y) + mid), hs[1], hs[2], A(c)), k)
            }
        },
    )
    fx(
        EffectType.HUE_FREEZE_BAND, "Hue freeze band", C, "Only a chosen hue band keeps swinging; the rest of the image stays still.",
        listOf(f("center", "Band hue", 0f, 360f, 0f, TrackHint.HUE, "%.0f°"), f("width", "Band width", 0.02f, 0.5f, 0.12f, TrackHint.WIDTH), soft(0.3f),
            f("range", "Swing", 0f, 180f, 90f, TrackHint.HUE, "%.0f°"), speed("Swings", 1, 8, 1),
            b("invert", "Swing all the others instead", false), f("rest", "Gray out what stays still", 0f, 1f, 0f, TrackHint.SATURATION)),
        recolor {
            val hs = FloatArray(3)
            val ctr = p("center") / 360f; val wd = p("width"); val sf = p("soft") * 0.25f + 0.01f
            val shift = p("range") / 360f * osc(sp)
            val inv = i("invert") != 0; val rest = p("rest")
            PixFn { c, _, _ ->
                hsv(c, hs)
                var w = (1f - sm(wd, wd + sf, hueDist(hs[0], ctr))) * sm(0.04f, 0.14f, hs[1])
                if (inv) w = 1f - w
                val o = if (w <= 0f) c else fromHsv(hs[0] + shift * w, hs[1], hs[2], A(c))
                if (rest > 0f) sat(o, 1f - rest * (1f - w)) else o
            }
        },
    )
    fx(
        EffectType.HUE_RIPPLE, "Hue ripple", C, "Rings of hue shift spread outward from the center like a pond.",
        listOf(f("shift", "Shift", 0f, 180f, 80f, TrackHint.HUE, "%.0f°"), f("rings", "Rings", 1f, 12f, 4f, TrackHint.WIDTH), speed("Waves", -6, 6, 1),
            ch("shape", "Ring shape", 0, *SHAPE_METRICS), b("hard", "Hard rings", false), f("fade", "Fades outward", 0f, 1f, 0f, TrackHint.SOFTNESS)),
        recolor {
            val deg = p("shift"); val rings = p("rings")
            val inv = 1f / rad
            val shape = i("shape"); val hard = i("hard") != 0; val fade = p("fade")
            PixFn { c, x, y ->
                val dx = x - cx; val dy = y - cy
                val d = shapeLen(dx, dy, shape) * inv
                var s = sin(TAU * (d * rings - sp * t))
                if (hard) s = if (s > 0f) 1f else -1f
                hueRot(c, if (fade > 0f) deg * s * cl(1f - fade * d) else deg * s)
            }
        },
    )
    fx(
        EffectType.HUE_SCAN_BAR, "Hue scan bar", C, "A moving bar re-hues whatever it passes over, then the colors snap back.",
        listOf(f("shift", "Shift", 0f, 360f, 150f, TrackHint.HUE, "%.0f°"), f("width", "Bar width", 0.05f, 1f, 0.3f, TrackHint.WIDTH), soft(0.4f), ang(def = 0f).copy(visible = { it("shape") < 0.5f }), speed("Sweeps", 1, 6, 1),
            ch("shape", "Shape", 0, "Bar", "Ring"), n("count", "Bars", 1, 5, 1, TrackHint.PLAIN), b("back", "Back and forth", false)),
        recolor {
            val a = Math.toRadians(p("angle").toDouble())
            val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val deg = p("shift"); val wd = p("width"); val sf = p("soft") * wd + 0.01f
            val ring = i("shape") == 1; val count = i("count").coerceAtLeast(1)
            // a ring starts out of the middle and leaves past the corners
            val out = if (ring) wd * 0.5f + sf else 0f
            val way = 2.8f + 2f * out
            val pos = -1.4f - out + way * (if (i("back") != 0) 0.5f - 0.5f * cos(TAU * sp * t) else fr(sp * t))
            val gap = way / count
            val inv = 1f / rad
            PixFn { c, x, y ->
                val pr = if (ring) sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) * inv * 2f - 1.4f else ((x - cx) * ca + (y - cy) * sa) * inv
                val d = if (count == 1) abs(pr - pos) else abs(fr((pr - pos) / gap + 0.5f) - 0.5f) * gap
                val w = 1f - sm(wd * 0.5f, wd * 0.5f + sf, d)
                if (w <= 0f) c else hueRot(c, deg * w)
            }
        },
    )
    fx(
        EffectType.CHANNEL_ROLL, "Channel roll", C, "R, G and B take turns rotating into each other's place, one step per beat.",
        listOf(amount(def = 1f), f("ease", "Ease between steps", 0f, 1f, 0.3f, TrackHint.SOFTNESS), speed("Rolls / loop", 1, 6, 1), b("back", "The other way round", false)) + partsInTurn(),
        recolor {
            val steps = 3 * n
            val s0 = step(steps); val fp = fr(t * steps)
            val e = p("ease")
            val ez = if (e <= 0.01f) 0f else sm(1f - e, 1f, fp)
            val way = if (i("back") != 0) 2 else 1 // two steps on = one back
            val parts = Parts(this)
            val k = amt
            fun roll(r: Int, g: Int, b: Int, kk: Int, ch: Int): Int = when ((ch + kk) % 3) { 0 -> r; 1 -> g; else -> b }
            PixFn { c, x, y ->
                val at = Math.floorMod(s0 + parts.at(x, y), 3)
                val k0 = at * way % 3; val k1 = (at + 1) * way % 3
                val r = R(c); val g = G(c); val b = B(c)
                val a0 = (roll(r, g, b, k0, 0) shl 16) or (roll(r, g, b, k0, 1) shl 8) or roll(r, g, b, k0, 2)
                val a1 = (roll(r, g, b, k1, 0) shl 16) or (roll(r, g, b, k1, 1) shl 8) or roll(r, g, b, k1, 2)
                val o = if (ez <= 0f) a0 or (0xFF shl 24) else mixRgb(a0 or (0xFF shl 24), a1 or (0xFF shl 24), ez)
                mixRgb(c, withA(o, A(c)), k)
            }
        },
    )
    fx(
        EffectType.RED_ONLY_PULSE, "Red-only pulse", C, "The red channel (or another one) breathes while the others stay put.",
        listOf(f("from", "Lowest", 0f, 1f, 0.3f, TrackHint.EXPOSURE), f("to", "Highest", 1f, 2f, 1.4f, TrackHint.EXPOSURE), speed("Pulses", 1, 8, 2), ch("channel", "Channel", 0, "Red", "Green", "Blue")) + across(),
        recolor {
            val lo = p("from"); val hi = p("to"); val chan = i("channel"); val ac = Across(this)
            PixFn { c, x, y ->
                val gain = lerp(lo, hi, ac.pulse(x, y))
                when (chan) {
                    1 -> rgb(A(c), rf(c), gf(c) * gain, bf(c))
                    2 -> rgb(A(c), rf(c), gf(c), bf(c) * gain)
                    else -> rgb(A(c), rf(c) * gain, gf(c), bf(c))
                }
            }
        },
    )
    fx(
        EffectType.BLUE_DRAIN, "Blue drain", C, "The blue channel (or another one) slowly empties and refills, turning the image warm and back.",
        listOf(amount(def = 0.9f), f("warm", "Warm shift", 0f, 1f, 0.5f), speed("Cycles", 1, 4, 1), ch("channel", "Drains", 0, "Blue", "Green", "Red")) + across(),
        recolor {
            val k = amt; val wm = p("warm"); val chan = i("channel"); val ac = Across(this)
            PixFn { c, x, y ->
                val drain = k * ac.pulse(x, y)
                when (chan) {
                    1 -> { val b = gf(c); rgb(A(c), rf(c) + b * drain * wm * 0.3f, b * (1f - drain), bf(c) + b * drain * wm * 0.1f) }
                    2 -> { val b = rf(c); rgb(A(c), b * (1f - drain), gf(c) + b * drain * wm * 0.1f, bf(c) + b * drain * wm * 0.3f) }
                    else -> { val b = bf(c); rgb(A(c), rf(c) + b * drain * wm * 0.3f, gf(c) + b * drain * wm * 0.1f, b * (1f - drain)) }
                }
            }
        },
    )
    fx(
        EffectType.GREEN_SCREEN_WASH, "Green screen wash", C, "Green is pushed up in the shadows, like a cheap chroma-key spill.",
        listOf(amount(def = 0.6f), f("reach", "Shadow reach", 0.2f, 1f, 0.6f, TrackHint.EXPOSURE), speed("Pulses", 0, 6, 0),
            ch("screen", "Screen color", 0, "Green", "Blue", "Red"), ch("where", "Spills on", 0, "Shadows", "Highlights", "Everything")),
        recolor {
            val reach = p("reach"); val where = i("where")
            val add = WASH_SPILLS[i("screen").coerceIn(0, WASH_SPILLS.size - 1)]
            val ar = add[0]; val ag = add[1]; val ab = add[2]
            val k = amt * (if (sp == 0) 1f else 0.4f + 0.6f * pulse(sp))
            PixFn { c, _, _ ->
                val sh = when (where) { 1 -> sm(1f - reach, 1f, lum(c)); 2 -> 0.8f; else -> 1f - sm(0f, reach, lum(c)) }
                val s = sh * sh * k
                rgb(A(c), rf(c) + s * ar, gf(c) + s * ag, bf(c) + s * ab)
            }
        },
    )
    fx(
        EffectType.COMPLEMENT_FLIP, "Complement flip", C, "Every color jumps to its complement, then eases back.",
        listOf(amount(def = 1f), b("keepLight", "Keep brightness", true), soft(0.3f), speed("Flips", 1, 6, 1),
            f("turn", "How far the hue flips", 30f, 330f, 180f, TrackHint.HUE, "%.0f°").copy(visible = { it("keepLight") > 0.5f })) + across(),
        recolor {
            val hs = FloatArray(3)
            val sf = 0.05f + p("soft") * 0.4f
            val turn = p("turn") / 360f; val ac = Across(this)
            val keep = i("keepLight") != 0
            if (!ac.on && sm(0.5f - sf, 0.5f + sf, ac.pulse0) * amt <= 0.001f) null else PixFn { c, x, y ->
                val k = sm(0.5f - sf, 0.5f + sf, ac.pulse(x, y)) * amt
                if (k <= 0.001f) c else if (keep) {
                    hsv(c, hs)
                    if (hs[1] < 0.02f) c else fromHsv(hs[0] + turn * k, hs[1], hs[2], A(c))
                } else mixRgb(c, withA(0xFFFFFF - (c and 0xFFFFFF) or (0xFF shl 24), A(c)), k)
            }
        },
    )
    fx(
        EffectType.TRIAD_ROTATE, "Triad rotate", C, "Colors snap between three hues 120° apart in turn.",
        listOf(amount(def = 1f), soft(0.3f), speed("Rounds / loop", 1, 6, 1), b("back", "The other way round", false)) + partsInTurn(),
        recolor {
            val hs = FloatArray(3)
            val steps = 3 * n
            val fp = fr(t * steps)
            val off = (step(steps) + sm(1f - p("soft") * 0.9f - 0.05f, 1f, fp)) / 3f * (if (i("back") != 0) -1f else 1f)
            val each = (if (i("back") != 0) -1f else 1f) / 3f; val parts = Parts(this)
            val k = amt
            PixFn { c, x, y ->
                hsv(c, hs)
                if (hs[1] < 0.03f) c else mixRgb(c, fromHsv(hs[0] + (off + parts.at(x, y) * each), hs[1], hs[2], A(c)), k)
            }
        },
    )
    fx(
        EffectType.TETRAD_POP, "Tetrad pop", C, "Four evenly spaced hue sets flash through in sequence.",
        listOf(amount(def = 1f), f("flash", "Flash", 0f, 1f, 0.5f, TrackHint.EXPOSURE), speed("Rounds / loop", 1, 6, 1), b("back", "The other way round", false)) + partsInTurn(),
        recolor {
            val hs = FloatArray(3)
            val steps = 4 * n
            val fp = fr(t * steps)
            val off = step(steps) / 4f * (if (i("back") != 0) -1f else 1f)
            val each = (if (i("back") != 0) -1f else 1f) / 4f; val parts = Parts(this)
            val fl = p("flash") * (1f - fp) * (1f - fp) * (1f - fp)
            val k = amt
            PixFn { c, x, y ->
                hsv(c, hs)
                if (hs[1] < 0.03f) c
                else mixRgb(c, fromHsv(hs[0] + (off + parts.at(x, y) * each), hs[1], hs[2] + fl * 0.5f, A(c)), k)
            }
        },
    )
    fx(
        EffectType.ANALOGOUS_DRIFT, "Analogous drift", C, "Neighboring hues slide against each other, for a calm shifting palette.",
        listOf(f("range", "Range", 0f, 90f, 30f, TrackHint.HUE, "%.0f°"), amount(def = 1f), speed("Drifts", 1, 6, 1), n("waves", "Waves around the wheel", 1, 6, 1, TrackHint.PLAIN)) + across(),
        recolor {
            val hs = FloatArray(3)
            val rg = p("range") / 360f; val k = amt
            val wv = i("waves").coerceAtLeast(1).toFloat(); val ac = Across(this)
            PixFn { c, x, y ->
                hsv(c, hs)
                if (hs[1] < 0.03f) c else mixRgb(c, fromHsv(hs[0] + rg * sin(TAU * (hs[0] * wv + sp * t - ac.behind(x, y))), hs[1], hs[2], A(c)), k)
            }
        },
    )
    fx(
        EffectType.HUE_BY_ROW, "Hue by row", C, "Each row of pixels has its own hue offset, scrolling upward.",
        listOf(f("shift", "Shift", 0f, 360f, 120f, TrackHint.HUE, "%.0f°"), f("bands", "Bands", 1f, 24f, 6f, TrackHint.WIDTH), b("rows", "Hard rows", false), speed("Scrolls", -6, 6, 1),
            ch("dir", "Bands run", 0, "Across", "Down", "Diagonal", "In rings"), f("bend", "Wavy bands", 0f, 1f, 0f, TrackHint.WIDTH)),
        recolor {
            val deg = p("shift"); val bands = p("bands")
            val hard = i("rows") != 0
            val top = bounds.top; val hh = bounds.height().coerceAtLeast(1f)
            val rowCount = (bands * 6f).coerceAtLeast(2f)
            val left = bounds.left; val ww = bounds.width().coerceAtLeast(1f)
            val dir = i("dir"); val bend = p("bend") * 0.12f; val inv = 1f / rad
            PixFn { c, x, y ->
                var v = when (dir) {
                    1 -> (x - left) / ww
                    2 -> ((x - left) / ww + (y - top) / hh) * 0.5f
                    3 -> sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) * inv
                    else -> (y - top) / hh
                }
                if (bend > 0f) v += bend * sin(TAU * 2f * (if (dir == 1) (y - top) / hh else (x - left) / ww))
                if (hard) v = floor(v * rowCount) / rowCount
                hueRot(c, deg * sin(TAU * (v * bands + sp * t)))
            }
        },
    )
    fx(
        EffectType.HUE_BY_DISTANCE, "Hue by distance", C, "Hue depends on distance from the center, giving a rainbow bullseye.",
        listOf(amount(def = 0.8f), f("rings", "Rainbows", 0.5f, 8f, 2f, TrackHint.WIDTH), f("minSat", "Color floor", 0f, 1f, 0.5f, TrackHint.SATURATION), speed("Flows", -6, 6, 1),
            ch("shape", "Shape", 0, *SHAPE_METRICS), n("twist", "Spiral arms", -6, 6, 0, TrackHint.PLAIN)),
        recolor {
            val hs = FloatArray(3)
            val rings = p("rings"); val ms = p("minSat"); val k = amt
            val inv = 1f / rad
            val shape = i("shape"); val twist = i("twist")
            PixFn { c, x, y ->
                hsv(c, hs)
                val dx = x - cx; val dy = y - cy
                val d = shapeLen(dx, dy, shape) * inv
                val arm = if (twist == 0) 0f else turnsOf(dy, dx) * twist
                mixRgb(c, fromHsv(d * rings - sp * t + arm, maxOf(hs[1], ms), hs[2], A(c)), k)
            }
        },
    )
    fx(
        EffectType.HUE_QUANTIZE, "Hue quantize", C, "Hues are snapped to a handful of fixed marker colors.",
        listOf(n("count", "Markers", 2, 8, 4, TrackHint.PLAIN), amount(def = 1f), f("punch", "Marker punch", 0f, 1f, 0.3f, TrackHint.SATURATION), speed("Turns", -4, 4, 0),
            ch("set", "Markers from", 0, "The marker box", "The whole wheel", "Warm hues", "Cool hues"), f("start", "Turn the markers", 0f, 360f, 0f, TrackHint.HUE, "%.0f°")),
        recolor {
            val hs = FloatArray(3)
            val set = MARKER_HUES[i("set").coerceIn(0, MARKER_HUES.size - 1)]; val start = p("start") / 360f
            val cnt = i("count").coerceIn(2, 8)
            val pal = FloatArray(cnt) { set[it * 8 / cnt] + start }
            val off = sp * t; val pn = p("punch"); val k = amt
            PixFn { c, _, _ ->
                hsv(c, hs)
                if (hs[1] < 0.05f) c else {
                    var best = pal[0]; var bd = 9f
                    for (q in pal) { val d = hueDist(hs[0], q); if (d < bd) { bd = d; best = q } }
                    mixRgb(c, fromHsv(best + off, hs[1] + (1f - hs[1]) * pn, hs[2], A(c)), k)
                }
            }
        },
    )
    fx(
        EffectType.HUE_MIRROR, "Hue mirror", C, "Hue reflects around a pivot hue, so reds become blues and blues become reds.",
        listOf(f("pivot", "Pivot hue", 0f, 360f, 0f, TrackHint.HUE, "%.0f°"), amount(def = 1f), speed("Flips", 0, 6, 1), f("turn", "Turn the mirrored hues", -180f, 180f, 0f, TrackHint.HUE, "%.0f°")) + across(),
        recolor {
            val hs = FloatArray(3)
            val pv = p("pivot") / 360f
            val a = amt; val turn = p("turn") / 360f; val ac = Across(this)
            PixFn { c, x, y ->
                hsv(c, hs)
                if (hs[1] < 0.03f) c else {
                    val k = a * ac.pulse(x, y)
                    val d = c1Sig(hs[0], pv)
                    fromHsv(pv + d * (1f - 2f * k) + turn * k, hs[1], hs[2], A(c))
                }
            }
        },
    )
    fx(
        EffectType.WARM_COOL_SPLIT, "Warm cool split", C, "Warm hues get cooler and cool hues get warmer.",
        listOf(amount(def = 0.7f), f("balance", "Warm center", 0f, 360f, 30f, TrackHint.HUE, "%.0f°"), speed("Swings", 0, 6, 0),
            f("apart", "Cool side at", 60f, 300f, 180f, TrackHint.HUE, "+%.0f°"), ch("only", "Moves", 0, "Both sides", "Only warm hues", "Only cool hues")) + across(),
        recolor {
            val hs = FloatArray(3)
            val warmH = p("balance") / 360f; val coolH = warmH + p("apart") / 360f
            val k = amt; val only = i("only"); val ac = Across(this)
            PixFn { c, x, y ->
                hsv(c, hs)
                if (hs[1] < 0.03f) c else {
                    val w = cos(TAU * (hs[0] - warmH))
                    val target = if (w > 0f) coolH else warmH
                    val pull = if (only != 0 && (only == 1) != (w > 0f)) 0f else abs(w) * (k * ac.pulse(x, y))
                    fromHsv(hs[0] + c1Sig(target, hs[0]) * pull, hs[1], hs[2], A(c))
                }
            }
        },
    )
    fx(
        EffectType.HUE_STROBE_SYNC, "Hue strobe", C, "The whole hue jumps by a fixed step on every beat.",
        listOf(n("beats", "Beats / loop", 2, 16, 4, TrackHint.PLAIN), n("jump", "Jump size", 1, 8, 1, TrackHint.PLAIN), amount(def = 1f), ch("order", "Order", 0, "Round the wheel", "Backward", "There and back", "Random")) + partsInTurn(),
        recolor {
            val hs = FloatArray(3)
            val beats = i("beats").coerceAtLeast(2)
            val hues = strobeHues(); val now = step(beats); val parts = Parts(this)
            val k = amt
            if (parts.split == 0 && hues[now % beats] == 0f) null else PixFn { c, x, y ->
                val off = hues[Math.floorMod(now + parts.at(x, y), beats)]
                hsv(c, hs)
                if (off == 0f || hs[1] < 0.03f) c else mixRgb(c, fromHsv(hs[0] + off, hs[1], hs[2], A(c)), k)
            }
        },
    )
    fx(
        EffectType.SAT_GATE, "Saturation gate", C, "Only pixels above a saturation threshold keep their color; the rest go gray.",
        listOf(f("threshold", "Threshold", 0f, 1f, 0.45f, TrackHint.SATURATION), soft(0.2f), amount("Gray", 1f, TrackHint.SATURATION), speed("Sweeps", 0, 6, 0),
            b("invert", "Gray the strong colors instead", false)) + grayRest(),
        recolor {
            val hs = FloatArray(3)
            val th = if (sp == 0) p("threshold") else (p("threshold") + 0.3f * osc(sp)).coerceIn(0f, 1f)
            val sf = p("soft") * 0.3f + 0.01f
            val k = amt; val inv = i("invert") != 0; val gray = GrayRest(this)
            PixFn { c, _, _ ->
                hsv(c, hs)
                val over = sm(th - sf, th + sf, hs[1])
                gray.at(c, k * (if (inv) over else 1f - over))
            }
        },
        colors = listOf(grayColor()),
    )
    fx(
        EffectType.MUTED_POP, "Muted pop", C, "Most colors are dulled while one hue stays vivid.",
        listOf(f("hue", "Vivid hue", 0f, 360f, 0f, TrackHint.HUE, "%.0f°"), f("tolerance", "Tolerance", 0.01f, 0.4f, 0.1f, TrackHint.WIDTH), amount("Dulling", 0.8f, TrackHint.SATURATION), speed("Turns", -4, 4, 0),
            b("two", "Keep a second hue", false), f("hue2", "Second hue", 0f, 360f, 210f, TrackHint.HUE, "%.0f°").copy(visible = { it("two") > 0.5f }),
            f("dark", "Darken the dull colors", 0f, 1f, 0f, TrackHint.EXPOSURE)),
        recolor {
            val hs = FloatArray(3)
            val target = fr(p("hue") / 360f + sp * t)
            val two = i("two") != 0; val target2 = fr(p("hue2") / 360f + sp * t); val dark = p("dark") * 0.8f
            val tol = p("tolerance"); val dull = amt
            PixFn { c, _, _ ->
                hsv(c, hs)
                var dist = hueDist(hs[0], target)
                if (two) dist = min(dist, hueDist(hs[0], target2))
                val keep = 1f - sm(tol, tol + 0.12f, dist)
                var muted = mixRgb(sat(c, 1f - dull * 0.85f), 0xFF808080.toInt(), dull * 0.1f)
                if (dark > 0f) muted = rgb(A(muted), rf(muted) * (1f - dark), gf(muted) * (1f - dark), bf(muted) * (1f - dark))
                val vivid = sat(c, 1f + 0.35f * keep)
                mixRgb(muted, withA(vivid, A(c)), keep)
            }
        },
    )
}
