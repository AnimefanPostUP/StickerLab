package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/** Signed shortest distance from hue [b] to hue [a] on the circle (-0.5..0.5). */
private fun c1Sig(a: Float, b: Float): Float {
    var d = (a - b) % 1f
    if (d > 0.5f) d -= 1f else if (d < -0.5f) d += 1f
    return d
}

/** Color effects, set 1: hue, channel, saturation play. */
internal fun GenReg.color1Fx() {
    val C = ModGroup.COLOR

    fx(
        ModType.HUE_PINGPONG, "Hue ping-pong", C, "Hue swings back and forth over a limited arc instead of looping the wheel.",
        listOf(f("arc", "Arc", 0f, 180f, 60f, TrackHint.HUE, "%.0f°"), amount(def = 1f), speed("Swings", 1, 8, 1)),
        recolor {
            val hs = FloatArray(3)
            val shift = p("arc") / 360f * osc(sp)
            val k = amt
            PixFn { c, _, _ ->
                hsv(c, hs)
                if (hs[1] < 0.03f) c else mixRgb(c, fromHsv(hs[0] + shift, hs[1], hs[2], A(c)), k)
            }
        },
    )
    fx(
        ModType.HUE_FREEZE_BAND, "Hue freeze band", C, "Only a chosen hue band keeps swinging; the rest of the image stays still.",
        listOf(f("center", "Band hue", 0f, 360f, 0f, TrackHint.HUE, "%.0f°"), f("width", "Band width", 0.02f, 0.5f, 0.12f, TrackHint.WIDTH), soft(0.3f),
            f("range", "Swing", 0f, 180f, 90f, TrackHint.HUE, "%.0f°"), speed("Swings", 1, 8, 1)),
        recolor {
            val hs = FloatArray(3)
            val ctr = p("center") / 360f; val wd = p("width"); val sf = p("soft") * 0.25f + 0.01f
            val shift = p("range") / 360f * osc(sp)
            PixFn { c, _, _ ->
                hsv(c, hs)
                val w = (1f - sm(wd, wd + sf, hueDist(hs[0], ctr))) * sm(0.04f, 0.14f, hs[1])
                if (w <= 0f) c else fromHsv(hs[0] + shift * w, hs[1], hs[2], A(c))
            }
        },
    )
    fx(
        ModType.HUE_RIPPLE, "Hue ripple", C, "Rings of hue shift spread outward from the center like a pond.",
        listOf(f("shift", "Shift", 0f, 180f, 80f, TrackHint.HUE, "%.0f°"), f("rings", "Rings", 1f, 12f, 4f, TrackHint.WIDTH), speed("Waves", -6, 6, 1)),
        recolor {
            val deg = p("shift"); val rings = p("rings")
            val inv = 1f / rad
            PixFn { c, x, y ->
                val dx = x - cx; val dy = y - cy
                val d = sqrt(dx * dx + dy * dy) * inv
                hueRot(c, deg * sin(TAU * (d * rings - sp * t)))
            }
        },
    )
    fx(
        ModType.HUE_SCAN_BAR, "Hue scan bar", C, "A moving bar re-hues whatever it passes over, then the colors snap back.",
        listOf(f("shift", "Shift", 0f, 360f, 150f, TrackHint.HUE, "%.0f°"), f("width", "Bar width", 0.05f, 1f, 0.3f, TrackHint.WIDTH), soft(0.4f), ang(def = 0f), speed("Sweeps", 1, 6, 1)),
        recolor {
            val a = Math.toRadians(p("angle").toDouble())
            val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val deg = p("shift"); val wd = p("width"); val sf = p("soft") * wd + 0.01f
            val pos = -1.4f + 2.8f * fr(sp * t)
            val inv = 1f / rad
            PixFn { c, x, y ->
                val pr = ((x - cx) * ca + (y - cy) * sa) * inv
                val w = 1f - sm(wd * 0.5f, wd * 0.5f + sf, abs(pr - pos))
                if (w <= 0f) c else hueRot(c, deg * w)
            }
        },
    )
    fx(
        ModType.CHANNEL_ROLL, "Channel roll", C, "R, G and B take turns rotating into each other's place, one step per beat.",
        listOf(amount(def = 1f), f("ease", "Ease between steps", 0f, 1f, 0.3f, TrackHint.SOFTNESS), speed("Rolls / loop", 1, 6, 1)),
        recolor {
            val steps = 3 * n
            val s0 = step(steps); val fp = fr(t * steps)
            val e = p("ease")
            val ez = if (e <= 0.01f) 0f else sm(1f - e, 1f, fp)
            val k0 = s0 % 3; val k1 = (s0 + 1) % 3
            val k = amt
            fun roll(r: Int, g: Int, b: Int, kk: Int, ch: Int): Int = when ((ch + kk) % 3) { 0 -> r; 1 -> g; else -> b }
            PixFn { c, _, _ ->
                val r = R(c); val g = G(c); val b = B(c)
                val a0 = (roll(r, g, b, k0, 0) shl 16) or (roll(r, g, b, k0, 1) shl 8) or roll(r, g, b, k0, 2)
                val a1 = (roll(r, g, b, k1, 0) shl 16) or (roll(r, g, b, k1, 1) shl 8) or roll(r, g, b, k1, 2)
                val o = if (ez <= 0f) a0 or (0xFF shl 24) else mixRgb(a0 or (0xFF shl 24), a1 or (0xFF shl 24), ez)
                mixRgb(c, withA(o, A(c)), k)
            }
        },
    )
    fx(
        ModType.RED_ONLY_PULSE, "Red-only pulse", C, "The red channel breathes while green and blue stay put.",
        listOf(f("from", "Lowest", 0f, 1f, 0.3f, TrackHint.EXPOSURE), f("to", "Highest", 1f, 2f, 1.4f, TrackHint.EXPOSURE), speed("Pulses", 1, 8, 2)),
        recolor {
            val gain = lerp(p("from"), p("to"), pulse(sp))
            PixFn { c, _, _ -> rgb(A(c), rf(c) * gain, gf(c), bf(c)) }
        },
    )
    fx(
        ModType.BLUE_DRAIN, "Blue drain", C, "The blue channel slowly empties and refills, turning the image warm and back.",
        listOf(amount(def = 0.9f), f("warm", "Warm shift", 0f, 1f, 0.5f), speed("Cycles", 1, 4, 1)),
        recolor {
            val drain = amt * pulse(sp); val wm = p("warm")
            PixFn { c, _, _ ->
                val b = bf(c)
                rgb(A(c), rf(c) + b * drain * wm * 0.3f, gf(c) + b * drain * wm * 0.1f, b * (1f - drain))
            }
        },
    )
    fx(
        ModType.GREEN_SCREEN_WASH, "Green screen wash", C, "Green is pushed up in the shadows only, like a cheap chroma-key spill.",
        listOf(amount(def = 0.6f), f("reach", "Shadow reach", 0.2f, 1f, 0.6f, TrackHint.EXPOSURE), speed("Pulses", 0, 6, 0)),
        recolor {
            val reach = p("reach")
            val k = amt * (if (sp == 0) 1f else 0.4f + 0.6f * pulse(sp))
            PixFn { c, _, _ ->
                val sh = 1f - sm(0f, reach, lum(c))
                val s = sh * sh * k
                rgb(A(c), rf(c) - s * 0.12f, gf(c) + s * 0.45f, bf(c) - s * 0.15f)
            }
        },
    )
    fx(
        ModType.COMPLEMENT_FLIP, "Complement flip", C, "Every color jumps to its complement, then eases back.",
        listOf(amount(def = 1f), b("keepLight", "Keep brightness", true), soft(0.3f), speed("Flips", 1, 6, 1)),
        recolor {
            val hs = FloatArray(3)
            val sf = 0.05f + p("soft") * 0.4f
            val k = sm(0.5f - sf, 0.5f + sf, pulse(sp)) * amt
            val keep = i("keepLight") != 0
            if (k <= 0.001f) null else PixFn { c, _, _ ->
                if (keep) {
                    hsv(c, hs)
                    if (hs[1] < 0.02f) c else fromHsv(hs[0] + 0.5f * k, hs[1], hs[2], A(c))
                } else mixRgb(c, withA(0xFFFFFF - (c and 0xFFFFFF) or (0xFF shl 24), A(c)), k)
            }
        },
    )
    fx(
        ModType.TRIAD_ROTATE, "Triad rotate", C, "Colors snap between three hues 120° apart in turn.",
        listOf(amount(def = 1f), soft(0.3f), speed("Rounds / loop", 1, 6, 1)),
        recolor {
            val hs = FloatArray(3)
            val steps = 3 * n
            val fp = fr(t * steps)
            val off = (step(steps) + sm(1f - p("soft") * 0.9f - 0.05f, 1f, fp)) / 3f * (if (sp < 0) -1f else 1f)
            val k = amt
            PixFn { c, _, _ ->
                hsv(c, hs)
                if (hs[1] < 0.03f) c else mixRgb(c, fromHsv(hs[0] + off, hs[1], hs[2], A(c)), k)
            }
        },
    )
    fx(
        ModType.TETRAD_POP, "Tetrad pop", C, "Four evenly spaced hue sets flash through in sequence.",
        listOf(amount(def = 1f), f("flash", "Flash", 0f, 1f, 0.5f, TrackHint.EXPOSURE), speed("Rounds / loop", 1, 6, 1)),
        recolor {
            val hs = FloatArray(3)
            val steps = 4 * n
            val fp = fr(t * steps)
            val off = step(steps) / 4f * (if (sp < 0) -1f else 1f)
            val fl = p("flash") * (1f - fp) * (1f - fp) * (1f - fp)
            val k = amt
            PixFn { c, _, _ ->
                hsv(c, hs)
                if (hs[1] < 0.03f) c
                else mixRgb(c, fromHsv(hs[0] + off, hs[1], hs[2] + fl * 0.5f, A(c)), k)
            }
        },
    )
    fx(
        ModType.ANALOGOUS_DRIFT, "Analogous drift", C, "Neighboring hues slide against each other, for a calm shifting palette.",
        listOf(f("range", "Range", 0f, 90f, 30f, TrackHint.HUE, "%.0f°"), amount(def = 1f), speed("Drifts", 1, 6, 1)),
        recolor {
            val hs = FloatArray(3)
            val rg = p("range") / 360f; val k = amt
            PixFn { c, _, _ ->
                hsv(c, hs)
                if (hs[1] < 0.03f) c else mixRgb(c, fromHsv(hs[0] + rg * sin(TAU * (hs[0] + sp * t)), hs[1], hs[2], A(c)), k)
            }
        },
    )
    fx(
        ModType.HUE_BY_ROW, "Hue by row", C, "Each row of pixels has its own hue offset, scrolling upward.",
        listOf(f("shift", "Shift", 0f, 360f, 120f, TrackHint.HUE, "%.0f°"), f("bands", "Bands", 1f, 24f, 6f, TrackHint.WIDTH), b("rows", "Hard rows", false), speed("Scrolls", -6, 6, 1)),
        recolor {
            val deg = p("shift"); val bands = p("bands")
            val hard = i("rows") != 0
            val top = bounds.top; val hh = bounds.height().coerceAtLeast(1f)
            val rowCount = (bands * 6f).coerceAtLeast(2f)
            PixFn { c, _, y ->
                var v = (y - top) / hh
                if (hard) v = floor(v * rowCount) / rowCount
                hueRot(c, deg * sin(TAU * (v * bands + sp * t)))
            }
        },
    )
    fx(
        ModType.HUE_BY_DISTANCE, "Hue by distance", C, "Hue depends on distance from the center, giving a rainbow bullseye.",
        listOf(amount(def = 0.8f), f("rings", "Rainbows", 0.5f, 8f, 2f, TrackHint.WIDTH), f("minSat", "Color floor", 0f, 1f, 0.5f, TrackHint.SATURATION), speed("Flows", -6, 6, 1)),
        recolor {
            val hs = FloatArray(3)
            val rings = p("rings"); val ms = p("minSat"); val k = amt
            val inv = 1f / rad
            PixFn { c, x, y ->
                hsv(c, hs)
                val dx = x - cx; val dy = y - cy
                val d = sqrt(dx * dx + dy * dy) * inv
                mixRgb(c, fromHsv(d * rings - sp * t, maxOf(hs[1], ms), hs[2], A(c)), k)
            }
        },
    )
    fx(
        ModType.HUE_QUANTIZE, "Hue quantize", C, "Hues are snapped to a handful of fixed marker colors.",
        listOf(n("count", "Markers", 2, 8, 4, TrackHint.PLAIN), amount(def = 1f), f("punch", "Marker punch", 0f, 1f, 0.3f, TrackHint.SATURATION), speed("Turns", -4, 4, 0)),
        recolor {
            val hs = FloatArray(3)
            val set = floatArrayOf(0f, 0.08f, 0.15f, 0.33f, 0.5f, 0.6f, 0.75f, 0.9f)
            val cnt = i("count").coerceIn(2, 8)
            val pal = FloatArray(cnt) { set[it * 8 / cnt] }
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
        ModType.HUE_MIRROR, "Hue mirror", C, "Hue reflects around a pivot hue, so reds become blues and blues become reds.",
        listOf(f("pivot", "Pivot hue", 0f, 360f, 0f, TrackHint.HUE, "%.0f°"), amount(def = 1f), speed("Flips", 0, 6, 1)),
        recolor {
            val hs = FloatArray(3)
            val pv = p("pivot") / 360f
            val k = amt * (if (sp == 0) 1f else pulse(sp))
            PixFn { c, _, _ ->
                hsv(c, hs)
                if (hs[1] < 0.03f) c else {
                    val d = c1Sig(hs[0], pv)
                    fromHsv(pv + d * (1f - 2f * k), hs[1], hs[2], A(c))
                }
            }
        },
    )
    fx(
        ModType.WARM_COOL_SPLIT, "Warm cool split", C, "Warm hues get cooler and cool hues get warmer.",
        listOf(amount(def = 0.7f), f("balance", "Warm center", 0f, 360f, 30f, TrackHint.HUE, "%.0f°"), speed("Swings", 0, 6, 0)),
        recolor {
            val hs = FloatArray(3)
            val warmH = p("balance") / 360f; val coolH = warmH + 0.5f
            val k = amt * (if (sp == 0) 1f else pulse(sp))
            PixFn { c, _, _ ->
                hsv(c, hs)
                if (hs[1] < 0.03f) c else {
                    val w = cos(TAU * (hs[0] - warmH))
                    val target = if (w > 0f) coolH else warmH
                    val pull = abs(w) * k
                    fromHsv(hs[0] + c1Sig(target, hs[0]) * pull, hs[1], hs[2], A(c))
                }
            }
        },
    )
    fx(
        ModType.HUE_STROBE_SYNC, "Hue strobe", C, "The whole hue jumps by a fixed step on every beat.",
        listOf(n("beats", "Beats / loop", 2, 16, 4, TrackHint.PLAIN), n("jump", "Jump size", 1, 8, 1, TrackHint.PLAIN), amount(def = 1f)),
        recolor {
            val hs = FloatArray(3)
            val beats = i("beats").coerceAtLeast(2)
            val off = ((step(beats) * i("jump").coerceAtLeast(1)) % beats) / beats.toFloat()
            val k = amt
            if (off == 0f) null else PixFn { c, _, _ ->
                hsv(c, hs)
                if (hs[1] < 0.03f) c else mixRgb(c, fromHsv(hs[0] + off, hs[1], hs[2], A(c)), k)
            }
        },
    )
    fx(
        ModType.SAT_GATE, "Saturation gate", C, "Only pixels above a saturation threshold keep their color; the rest go gray.",
        listOf(f("threshold", "Threshold", 0f, 1f, 0.45f, TrackHint.SATURATION), soft(0.2f), amount("Gray", 1f, TrackHint.SATURATION), speed("Sweeps", 0, 6, 0)),
        recolor {
            val hs = FloatArray(3)
            val th = if (sp == 0) p("threshold") else (p("threshold") + 0.3f * osc(sp)).coerceIn(0f, 1f)
            val sf = p("soft") * 0.3f + 0.01f
            val k = amt
            PixFn { c, _, _ ->
                hsv(c, hs)
                val keep = sm(th - sf, th + sf, hs[1])
                sat(c, 1f - k * (1f - keep))
            }
        },
    )
    fx(
        ModType.MUTED_POP, "Muted pop", C, "Most colors are dulled while one hue stays vivid.",
        listOf(f("hue", "Vivid hue", 0f, 360f, 0f, TrackHint.HUE, "%.0f°"), f("tolerance", "Tolerance", 0.01f, 0.4f, 0.1f, TrackHint.WIDTH), amount("Dulling", 0.8f, TrackHint.SATURATION), speed("Turns", -4, 4, 0)),
        recolor {
            val hs = FloatArray(3)
            val target = fr(p("hue") / 360f + sp * t)
            val tol = p("tolerance"); val dull = amt
            PixFn { c, _, _ ->
                hsv(c, hs)
                val keep = 1f - sm(tol, tol + 0.12f, hueDist(hs[0], target))
                val muted = mixRgb(sat(c, 1f - dull * 0.85f), 0xFF808080.toInt(), dull * 0.1f)
                val vivid = sat(c, 1f + 0.35f * keep)
                mixRgb(muted, withA(vivid, A(c)), keep)
            }
        },
    )
}
