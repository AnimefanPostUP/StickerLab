package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Batch 9B: three transitions and the lens effects. Sizes follow the element ([elem], bounds), and
 * everything is placed from it, never from the layer. Per-frame numbers come from `bK…V()`
 * functions that the GPU ports (anim/GpuBatch9.kt) read too.
 */

/** Golden-spiral disc taps (unit radius), the same ones the shaders compute. */
private val bKTaps = FloatArray(48) { k ->
    val i = k / 2; val r = sqrt((i + 0.5f) / 24f); val a = i * 2.399963f
    if (k % 2 == 0) r * cos(a) else r * sin(a)
}

/** The average of a disc of radius [r] around a point into [o]; [boost] > 0 weights bright taps up (bokeh). */
private fun Gx.bKDisc(src: IntArray, x: Float, y: Float, r: Float, o: BKPm, boost: Float = 0f) {
    o.clear()
    var ws = 0f
    for (i in 0 until 24) {
        val c = sample(src, x + bKTaps[i * 2] * r, y + bKTaps[i * 2 + 1] * r)
        var wt = 1f
        if (boost > 0f) { val l = lum(c); wt += boost * l * l * l * l * (A(c) / 255f) }
        o.add(c, wt); ws += wt
    }
    o.scale(1f / ws)
}

/** Vector trace: center x, y, line width, pen (0..1 turns); fill, line alpha, box alpha, handle size; box. */
internal fun Gx.bKTraceV(): FloatArray {
    val f = rev.first
    val hs = max(2f, elem * 0.025f)
    return floatArrayOf(
        bounds.centerX(), bounds.centerY(), max(1f, elem * 0.01f) * (0.6f + amt), cl(f / 0.55f),
        sm(0.55f, 0.9f, f), 1f - sm(0.88f, 1f, f), if (p("box") > 0.5f) sm(0f, 0.08f, f) * (1f - sm(0.78f, 0.96f, f)) else 0f, hs,
        bounds.left - hs, bounds.top - hs, bounds.right + hs, bounds.bottom + hs,
    )
}

/** Vector trace: which way round the pen goes (1, -1) and the turns to add so it starts at the start angle. */
internal fun Gx.bKTraceFrom(): FloatArray {
    val way = if (i("dir") == 1) -1f else 1f
    return floatArrayOf(way, (0.25f - p("start") / 360f) * way)
}

/** Number of paper pieces. */
internal const val BK_PAPERS = 7

/** Paper pieces: 7 × (seed x, seed y, offset x, offset y), 7 × (cos, sin, 0, 0). */
internal fun Gx.bKPaperV(): Pair<FloatArray, FloatArray> {
    val f = rev.first
    val a = FloatArray(BK_PAPERS * 4); val b = FloatArray(BK_PAPERS * 4)
    val far = elem * (0.55f + amt * 0.7f); val from = i("from"); val turn = p("turn")
    for (k in 0 until BK_PAPERS) {
        // one piece in the middle, six round it
        val an = (k - 1) * 1.047f + hash(k, 41) * 0.6f
        val rr = if (k == 0) 0f else 0.34f
        a[k * 4] = bounds.centerX() + (cos(an) * rr + (hash(k, 42) - 0.5f) * 0.12f) * bounds.width()
        a[k * 4 + 1] = bounds.centerY() + (sin(an) * rr + (hash(k, 43) - 0.5f) * 0.12f) * bounds.height()
        val q = cl((f - k * 0.08f) / 0.45f)
        val rest = (1f - q) * (1f - q) * (1f - q)
        val side = if (from == 0) k % 4 else k % 2 * 2 + (from - 1)
        a[k * 4 + 2] = (if (side == 0) -1f else if (side == 2) 1f else 0f) * far * rest
        a[k * 4 + 3] = (if (side == 1) -1f else if (side == 3) 1f else 0f) * far * rest
        val th = (hash(k, 44) - 0.5f) * turn * rest
        b[k * 4] = cos(th); b[k * 4 + 1] = sin(th)
        // not yet on its way
        b[k * 4 + 2] = sm(0f, 0.12f, q)
    }
    return a to b
}

/** Zoom pop: center x, y, scale, streak; alpha, flash. */
internal fun Gx.bKZoomV(): FloatArray {
    val f = rev.first
    val far = 1f - sm(0f, 0.72f, f)
    val pop = sin(PIF * cl((f - 0.68f) / 0.32f))
    val d = (f - 0.72f) / 0.05f
    return floatArrayOf(
        bounds.centerX(), bounds.centerY(), (1f + amt * 0.5f * far * (if (i("from") == 1) -1f else 1f)) * (1f + 0.13f * amt * pop),
        (0.15f + amt * 0.75f) * (1f - sm(0.55f, 0.74f, f)), sm(0f, 0.2f, f), p("flash") * exp(-d * d), p("spin"),
    )
}

/** Rack focus: center x, y, depth axis x, y (per pixel); focus depth, blur radius, scale. */
internal fun Gx.bKRackV(): FloatArray {
    val q = fr(n * t)
    val v = cl((if (q < 0.5f) q else q - 0.5f) * 2f * 1.5f)
    val s = if (v <= 0f) 0f else 1f - exp(-4f * v) * cos(p("bounce") * v) * (1f - v)
    val at = if (sp == 0) 0.9f else if (q < 0.5f) 0.9f - 0.82f * s else 0.08f + 0.82f * s
    val a = Math.toRadians(p("angle").toDouble()).toFloat()
    return floatArrayOf(bounds.centerX(), bounds.centerY(), cos(a) / elem, sin(a) / elem, at, elem * (0.02f + amt * 0.09f), 1f + 0.05f * p("breathe") * amt * (at - 0.5f), p("sparkle"))
}

/** Soft focus: blur radius, how soft (0..1). */
internal fun Gx.bKSoftV(): FloatArray {
    val q = fr(n * t)
    val on = 0.42f + (0.5f - p("sharp")) * 0.6f
    val soft = (if (sp == 0) 1f else 1f - sm(on, on + 0.14f, q) * (1f - sm(0.8f, 0.96f, q))).let { lerp(it, 1f, p("least")) }
    return floatArrayOf(elem * 0.09f * amt * soft * p("wide"), soft * min(1f, amt * 1.3f), p("glow"))
}

/** Macro: focus x, y, sharp radius, ramp end; blur radius. */
internal fun Gx.bKMacroV(): FloatArray {
    val drift = elem * 0.07f
    val r0 = elem * (0.04f + p("size") * 0.2f)
    return floatArrayOf(cx + drift * sin(TAU * sp * t), cy + drift * 0.6f * sin(TAU * 2 * sp * t), r0, r0 + elem * 0.2f * p("ramp"), elem * (0.03f + amt * 0.13f), p("sparkle"), p("dark"), p("flat"))
}

/** Tilt shift: band center y, sharp half height, ramp, blur radius; saturation, band center x, sin, cos of its angle. */
internal fun Gx.bKTiltV(): FloatArray {
    val a = Math.toRadians(p("angle").toDouble()).toFloat()
    val c = cos(a); val s = sin(a)
    // the band sweeps across itself
    val off = bounds.height() * 0.3f * sin(TAU * sp * t)
    return floatArrayOf(
        cy + off * c, elem * (0.04f + p("size") * 0.18f), elem * 0.18f * p("ramp"), elem * (0.02f + amt * 0.1f), 1f + 0.55f * p("toy") * amt,
        cx - off * s, s, c,
    )
}

/** Swirly bokeh: center x, y, radius of the picture, arc (radians); phase, twist (the arms turn with the phase), arms, their strength; how far they wind. */
internal fun Gx.bKSwirlV(): FloatArray = floatArrayOf(cx, cy, max(4f, elem * (0.24f + p("size") * 0.4f)), amt * 1.8f, fr(sp * t), amt * 0.3f * sin(TAU * sp * t), i("arms").toFloat(), 0.09f * p("arm"), p("wind"))

/** How many out-of-focus lights the cat eye effect has. */
internal const val BK_LIGHTS = 14

/** Cat eye lights: 14 × (x, y, radius, alpha), 14 × (squeeze direction x, y, squeeze in px, second color?). */
internal fun Gx.bKEyesV(): Pair<FloatArray, FloatArray> {
    val a = FloatArray(BK_LIGHTS * 4); val b = FloatArray(BK_LIGHTS * 4)
    val e = elem; val lights = i("lights"); val far = p("spread"); val lid = p("lid")
    for (k in 0 until BK_LIGHTS) {
        val an = k * 2.399963f + hash(k, 61) * 0.7f
        val d = e * (0.36f + 0.42f * fr(k * 0.618f + 0.2f)) * far
        val x = cx + cos(an) * d + e * 0.035f * sin(TAU * (sp * t + hash(k, 62)))
        val y = cy + sin(an) * d * 0.9f + e * 0.035f * cos(TAU * (sp * t + hash(k, 63)))
        val r = max(3f, e * (0.045f + p("size") * 0.1f) * (0.6f + 0.8f * hash(k, 64)))
        a[k * 4] = x; a[k * 4 + 1] = y; a[k * 4 + 2] = r
        a[k * 4 + 3] = if (k >= lights) 0f else amt * (0.75f + 0.25f * sin(TAU * (sp * t + hash(k, 65))))
        val dx = x - cx; val dy = y - cy
        val l = max(1f, sqrt(dx * dx + dy * dy))
        b[k * 4] = dx / l; b[k * 4 + 1] = dy / l
        b[k * 4 + 2] = r * lid * cl((l / e - 0.2f) / 0.55f)
        b[k * 4 + 3] = (k % 2).toFloat()
    }
    return a to b
}

/** Anamorphic: reach, threshold, gain, row height; center y, cos, sin of the angle, center x; how uneven the rows are. */
internal fun Gx.bKAnaV(): FloatArray = Math.toRadians(p("angle").toDouble()).toFloat().let { a -> floatArrayOf(
    elem * (0.3f + p("size") * 0.7f), p("threshold"), amt * 4.5f * (0.88f + 0.12f * sin(TAU * max(1, n) * 3 * t * (if (sp == 0) 0 else 1))), max(2f, elem * 0.02f * p("rows")), cy, cos(a), sin(a), cx, p("uneven"),
) }

/** How many spots the star filter looks at. */
internal const val BK_SPOTS = 40

/** Star filter: points, turn (radians), spike length, threshold; spike width, strength. */
internal fun Gx.bKStarV(): FloatArray {
    val pts = 4 + 2 * i("points").coerceIn(0, 2)
    return floatArrayOf(
        pts.toFloat(), Math.toRadians(p("angle").toDouble()).toFloat() + fr(sp * t) * TAU / pts,
        elem * (0.08f + p("size") * 0.3f), p("threshold"), max(0.8f, elem * 0.012f * p("wide")), min(1f, amt * 1.4f), p("core"),
    )
}

/** The spots over the element where a highlight gets a star: 40 × (x, y, twinkle, 0). */
internal fun Gx.bKSpotsV(): FloatArray {
    val a = FloatArray(BK_SPOTS * 4); val tw = p("twinkle"); val calm = 0.72f + (0.28f - tw)
    for (k in 0 until BK_SPOTS) {
        val r = sqrt((k + 0.5f) / BK_SPOTS) * 0.52f
        val an = k * 2.399963f
        a[k * 4] = bounds.centerX() + cos(an) * r * bounds.width()
        a[k * 4 + 1] = bounds.centerY() + sin(an) * r * bounds.height()
        a[k * 4 + 2] = if (sp == 0) 1f else calm + tw * sin(TAU * (n * t + k * 0.37f))
    }
    return a
}

/** Diffusion: halo radius, threshold, halo gain, contrast softening. */
internal fun Gx.bKDiffV(): FloatArray {
    val br = 0.82f + 0.18f * sin(TAU * sp * t)
    return floatArrayOf(elem * (0.04f + p("size") * 0.15f) * br, p("threshold"), amt * 3f * br, amt * p("soft"), p("lift"), p("ring"))
}

internal fun GenReg.batch9BFx() {
    val T = EffectGroup.TRANSITION
    val K = EffectGroup.CAMERA

    fx(
        EffectType.VECTOR_TRACE_IN, "Vector trace in", T, "Lines draw the outline and color fills afterwards.",
        reveal(amount("Line weight", 0.6f), ang("start", "Starts at", 0f), ch("dir", "Drawn", 0, "Clockwise", "Counterclockwise"), b("box", "Selection box", true)),
        pass {
            val f = rev.first
            if (f >= 0.999f) return@pass null
            val v = bKTraceV()
            val line = col("color")
            val acc = BKPm()
            val lw = v[2]; val pen = v[3]
            val thin = max(0.6f, lw * 0.4f); val st = bKTraceFrom(); val way = st[0]; val at = st[1]
            bKPass { src, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                val e = sample(src, px, py)
                val a = fr(turnsOf(py - v[1], px - v[0]) * way + at)
                val head = pen < 1f && a <= pen && a > pen - 0.05f
                val r = if (head) lw * 1.8f else lw
                val l = sample(src, px - r, py); val rr = sample(src, px + r, py)
                val t0 = sample(src, px, py - r); val d = sample(src, px, py + r)
                val edge = sm(0.12f, 0.35f, max(
                    max(abs(A(rr) - A(l)), abs(A(d) - A(t0))) / 255f,
                    max(abs(lum(rr) * A(rr) - lum(l) * A(l)), abs(lum(d) * A(d) - lum(t0) * A(t0))) / 255f,
                ))
                acc.set(e)
                acc.scale(v[4])
                if (a <= pen) {
                    val wh = if (head) 0.85f else 0f
                    acc.over(lerp(rf(line), 1f, wh), lerp(gf(line), 1f, wh), lerp(bf(line), 1f, wh), edge * v[5])
                }
                if (v[6] > 0f && px > v[8] - v[7] && px < v[10] + v[7] && py > v[9] - v[7] && py < v[11] + v[7]) {
                    // the selection box with its eight handles
                    val ex = min(abs(px - v[8]), abs(px - v[10])); val ey = min(abs(py - v[9]), abs(py - v[11]))
                    val mx = abs(px - (v[8] + v[10]) * 0.5f); val my = abs(py - (v[9] + v[11]) * 0.5f)
                    val box = px >= v[8] - thin && px <= v[10] + thin && py >= v[9] - thin && py <= v[11] + thin && min(ex, ey) < thin
                    val hs = v[7]
                    val handle = (ex < hs && ey < hs) || (ex < hs && my < hs) || (ey < hs && mx < hs)
                    if (handle) {
                        val inner = if (ex < hs * 0.5f && (ey < hs * 0.5f || my < hs * 0.5f) || ey < hs * 0.5f && mx < hs * 0.5f) 1f else 0f
                        acc.over(lerp(rf(line), 1f, inner), lerp(gf(line), 1f, inner), lerp(bf(line), 1f, inner), v[6])
                    } else if (box) acc.over(rf(line), gf(line), bf(line), v[6] * 0.7f)
                }
                if (f <= 0.001f) 0 else acc.argb()
            }
        },
        colors = listOf(col("color", "Lines", 0xFF2F8CFF)), clip = false,
    )

    fx(
        EffectType.CUT_PAPER_ASSEMBLE, "Cut-paper assemble", T, "Paper shapes slide in and join up.",
        reveal(amount("Distance", 0.6f), ch("from", "Pieces come from", 0, "All four sides", "Left and right", "Above and below"), f("turn", "Turning", 0f, 8f, 2.2f), f("rim", "Paper edge", 0f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("shadow", "Shadow", 0f, 1f, 0.35f), seed()),
        pass {
            val f = rev.first
            if (f >= 0.999f) return@pass null
            val (a, b) = bKPaperV()
            val acc = BKPm()
            val ew = if (p("rim") <= 0f) 0f else max(1.2f, elem * 0.014f * p("rim")); val dark = p("shadow")
            val sh = max(1.5f, elem * 0.03f)
            val fin = 1f - sm(0.9f, 1f, f)
            var margin = 0f
            /** How deep inside piece [k] a point of the uncut picture is (negative = another piece). */
            fun inside(k: Int, x: Float, y: Float): Float {
                val ox = x - a[k * 4]; val oy = y - a[k * 4 + 1]
                val own = sqrt(ox * ox + oy * oy)
                margin = 1e6f
                for (j in 0 until BK_PAPERS) {
                    if (j == k) continue
                    val jx = x - a[j * 4]; val jy = y - a[j * 4 + 1]
                    margin = min(margin, sqrt(jx * jx + jy * jy) - own)
                    if (margin < 0f) break
                }
                return margin
            }
            bKPass { src, x, y ->
                acc.clear()
                for (k in 0 until BK_PAPERS) {
                    val vis = b[k * 4 + 2]
                    if (vis <= 0f) continue
                    val c = b[k * 4]; val s = b[k * 4 + 1]
                    for (pass in 0..1) {
                        // first the shadow, then the piece
                        if (pass == 0 && fin <= 0f) continue
                        val off = if (pass == 0) sh else 0f
                        val dx = x + 0.5f - off - a[k * 4 + 2] - a[k * 4]; val dy = y + 0.5f - off - a[k * 4 + 3] - a[k * 4 + 1]
                        val qx = a[k * 4] + dx * c + dy * s; val qy = a[k * 4 + 1] - dx * s + dy * c
                        val m = inside(k, qx, qy)
                        if (m < 0f) continue
                        val e = sample(src, qx, qy)
                        val al = A(e) / 255f * vis
                        if (al <= 0f) continue
                        if (pass == 0) acc.over(0f, 0f, 0f, al * dark * fin) else {
                            val rim = cl((ew - m) / 1f) * fin
                            acc.over(lerp(rf(e), 1f, rim), lerp(gf(e), 0.98f, rim), lerp(bf(e), 0.92f, rim), al)
                        }
                    }
                }
                acc.argb()
            }
        },
        clip = false,
    )

    fx(
        EffectType.ZOOM_BLUR_POP, "Zoom blur pop", T, "Starts as a streaky zoom blur that snaps sharp.",
        reveal(amount("Streaks", 0.7f), ch("from", "Zooms from", 0, "Larger", "Smaller"), f("spin", "Swirl", -2f, 2f, 0f), f("flash", "Flash", 0f, 1f, 0.4f)),
        pass {
            val f = rev.first
            if (f >= 0.999f) return@pass null
            val v = bKZoomV()
            val acc = BKPm()
            val ca = FloatArray(20) { cos(v[6] * v[3] * (it / 19f - 0.35f)) }; val sa = FloatArray(20) { sin(v[6] * v[3] * (it / 19f - 0.35f)) }
            bKPass { src, x, y ->
                val ax = x + 0.5f - v[0]; val ay = y + 0.5f - v[1]
                acc.clear()
                for (i in 0 until 20) {
                    val dx = ax * ca[i] - ay * sa[i]; val dy = ax * sa[i] + ay * ca[i]
                    val s = v[2] * (1f + v[3] * (i / 19f - 0.35f))
                    acc.add(sample(src, v[0] + dx / s, v[1] + dy / s), 0.05f)
                }
                if (acc.a > 0f) { val fl = v[5] * acc.a; acc.r = min(acc.a, acc.r + fl); acc.g = min(acc.a, acc.g + fl); acc.b = min(acc.a, acc.b + fl) }
                acc.scale(v[4])
                if (f <= 0.001f) 0 else acc.argb()
            }
        },
        clip = false,
    )

    fx(
        EffectType.RACK_FOCUS_BOUNCE, "Rack focus bounce", K, "Focus alternates between near and far areas.",
        listOf(amount(), speed("Racks / loop", 0, 6, 1), ang("angle", "Near side", 90f), f("bounce", "Bounce", 0f, 30f, 11f, format = "%.0f"), f("breathe", "Zoom with the focus", 0f, 5f, 1f, format = "×%.2f"), f("sparkle", "Bright lights", 0f, 15f, 2f, format = "%.1f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = bKRackV()
            val acc = BKPm()
            bKPass { src, x, y ->
                val dx = x + 0.5f - v[0]; val dy = y + 0.5f - v[1]
                val depth = cl(0.5f + dx * v[2] + dy * v[3])
                val r = v[5] * cl(abs(depth - v[4]) * 1.7f - 0.12f)
                val qx = v[0] + dx / v[6]; val qy = v[1] + dy / v[6]
                if (r < 0.5f) sample(src, qx, qy) else { bKDisc(src, qx, qy, r, acc, v[7]); acc.argb() }
            }
        },
        clip = false,
    )

    fx(
        EffectType.SOFTFOCUS_PULL, "Soft focus bloom pull", K, "A dreamy blur that sharpens on cue.",
        listOf(amount(), speed("Pulls / loop", 0, 6, 1), f("wide", "Blur width", 0.2f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("glow", "Glow", 0f, 1.5f, 0.55f), f("sharp", "Sharp for", 0f, 1f, 0.5f, TrackHint.WIDTH), f("least", "Stays soft", 0f, 1f, 0f, TrackHint.SOFTNESS)),
        pass {
            if (amt <= 0f) return@pass null
            val v = bKSoftV()
            val acc = BKPm(); val own = BKPm(); val tint = col("color"); val cr = rf(tint); val cg = gf(tint); val cb = bf(tint)
            bKPass { src, x, y ->
                val s = src[y * w + x]
                if (v[1] <= 0.001f) s else {
                    bKDisc(src, x + 0.5f, y + 0.5f, v[0], acc)
                    own.set(s)
                    val k = v[1] * 0.65f
                    fun mixed(o: Float, b: Float, ink: Float): Float { val m = o + (b - o) * k; return m + b * ink * (1f - m) * v[2] * v[1] }
                    val al = own.a + (acc.a - own.a) * k
                    own.r = min(al, mixed(own.r, acc.r, cr)); own.g = min(al, mixed(own.g, acc.g, cg)); own.b = min(al, mixed(own.b, acc.b, cb)); own.a = al
                    own.argb()
                }
            }
        },
        colors = listOf(col("color", "Glow", 0xFFFFFFFF)), clip = false,
    )

    fx(
        EffectType.MACRO_DEPTH, "Macro depth", K, "Very shallow depth of field with strong blur.",
        listOf(amount("Blur"), size("Sharp spot", 0.3f), speed("Drift", 0, 6, 1), f("flat", "Flat spot", 0.2f, 8f, 1.7f), f("ramp", "Soft transition", 0.1f, 4f, 1f, TrackHint.SOFTNESS, "×%.2f"), f("sparkle", "Bright lights", 0f, 20f, 7f, format = "%.1f"), f("dark", "Darken", 0f, 1f, 0.22f)),
        pass {
            if (amt <= 0f) return@pass null
            val v = bKMacroV()
            val acc = BKPm()
            bKPass { src, x, y ->
                val dx = x + 0.5f - v[0]; val dy = y + 0.5f - v[1]
                val k = sm(v[2], v[3], sqrt(dx * dx + dy * dy * v[7]))
                if (v[4] * k < 0.5f) src[y * w + x] else {
                    bKDisc(src, x + 0.5f, y + 0.5f, v[4] * k, acc, v[5])
                    val dim = 1f - v[6] * k
                    acc.r *= dim; acc.g *= dim; acc.b *= dim
                    acc.argb()
                }
            }
        },
        anchor = "Focus", clip = false,
    )

    fx(
        EffectType.TILTSHIFT_MINI, "Tilt shift miniature", K, "Blurred top and bottom bands that sweep.",
        listOf(amount(), size("Sharp band", 0.3f), speed("Sweeps", 0, 6, 1), ang("angle", "Band angle", 0f), f("ramp", "Soft transition", 0.1f, 4f, 1f, TrackHint.SOFTNESS, "×%.2f"), f("toy", "Toy colors", -1f, 3f, 1f, TrackHint.SATURATION, "×%.2f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = bKTiltV()
            val acc = BKPm()
            bKPass { src, x, y ->
                val r = v[3] * cl((abs((y + 0.5f - v[0]) * v[7] - (x + 0.5f - v[5]) * v[6]) - v[1]) / v[2])
                if (r < 0.5f) acc.set(src[y * w + x]) else bKDisc(src, x + 0.5f, y + 0.5f, r, acc)
                if (acc.a <= 0.002f) 0 else {
                    val l = (0.299f * acc.r + 0.587f * acc.g + 0.114f * acc.b) / acc.a
                    fun toy(c: Float) = cl((l + (c / acc.a - l) * v[4] - 0.5f) * 1.12f + 0.52f) * acc.a
                    acc.r = toy(acc.r); acc.g = toy(acc.g); acc.b = toy(acc.b)
                    acc.argb()
                }
            }
        },
        anchor = "Focus", clip = false,
    )

    fx(
        EffectType.SWIRLY_BOKEH, "Swirly bokeh lens", K, "Edge blur twisted into a spinning swirl.",
        listOf(amount("Swirl", 0.8f), size("Sharp center", 0.4f), speed("Spin (±)", -4, 4, 1), n("arms", "Arms", 0, 16, 6, TrackHint.PLAIN), f("arm", "Arm strength", 0f, 4f, 1f, format = "×%.2f"), f("wind", "Arm winding", -20f, 20f, 7f, format = "%.0f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = bKSwirlV()
            val acc = BKPm()
            val cs = FloatArray(20); val sn = FloatArray(20); val wt = FloatArray(20); val sc = FloatArray(20)
            for (i in 0 until 20) { wt[i] = 1f + 0.8f * cos(TAU * (i / 5f - v[4])); sc[i] = sin(i * 2.4f) }
            bKPass { src, x, y ->
                val dx = x + 0.5f - v[0]; val dy = y + 0.5f - v[1]
                val k = sm(0.3f, 1.05f, sqrt(dx * dx + dy * dy) / v[2])
                if (k <= 0.001f) src[y * w + x] else {
                    acc.clear(); var ws = 0f
                    val arm = v[7] * amt * k * sin(v[6] * turnsOf(dy, dx) * TAU + v[8] * sqrt(dx * dx + dy * dy) / v[2] - TAU * v[4])
                    for (i in 0 until 20) {
                        val a = ((i / 19f - 0.5f) * v[3] + v[5]) * k
                        cs[i] = cos(a); sn[i] = sin(a)
                        val m = 1f + 0.05f * k * sc[i] + arm
                        val c = sample(src, v[0] + (dx * cs[i] - dy * sn[i]) * m, v[1] + (dx * sn[i] + dy * cs[i]) * m)
                        val l = lum(c)
                        val ww = wt[i] * (1f + 3f * l * l * l * l * (A(c) / 255f))
                        acc.add(c, ww); ws += ww
                    }
                    acc.scale(1f / ws)
                    acc.argb()
                }
            }
        },
        anchor = "Center", clip = false,
    )

    fx(
        EffectType.CATEYE_BOKEH, "Cat eye bokeh", K, "Out-of-focus lights shaped like lens-clipped ellipses.",
        listOf(amount("Brightness", 0.8f), size("Light size", 0.45f), speed("Drift", 0, 6, 1), n("lights", "Lights", 1, BK_LIGHTS, BK_LIGHTS, TrackHint.PLAIN), f("spread", "Spread", 0f, 1.6f, 1f, format = "×%.2f"), f("lid", "Narrow shape", 0f, 0.95f, 0.62f), f("rim", "Bright rim", 0f, 1f, 0.35f), seed()),
        pass {
            if (amt <= 0f) return@pass null
            val (a, b) = bKEyesV()
            val c1 = col("color"); val c2 = col("color2"); val rim = p("rim"); val fill = 0.65f + (0.35f - rim)
            val acc = BKPm()
            bKPass { src, x, y ->
                acc.set(src[y * w + x])
                val px = x + 0.5f; val py = y + 0.5f
                for (k in 0 until BK_LIGHTS) {
                    val o = k * 4
                    val r = a[o + 2]
                    val dx = px - a[o]; val dy = py - a[o + 1]
                    if (abs(dx) > r + 1f || abs(dy) > r + 1f) continue
                    val ox = b[o] * b[o + 2]; val oy = b[o + 1] * b[o + 2]
                    val d = max(sqrt((dx - ox) * (dx - ox) + (dy - oy) * (dy - oy)), sqrt((dx + ox) * (dx + ox) + (dy + oy) * (dy + oy))) - r
                    val cov = cl(0.5f - d)
                    if (cov <= 0f) continue
                    val al = cov * a[o + 3] * (fill + rim * sm(-r * 0.22f, 0f, d))
                    val c = if (b[o + 3] > 0.5f) c2 else c1
                    // screened over what is there
                    acc.r += rf(c) * al * (1f - acc.r); acc.g += gf(c) * al * (1f - acc.g); acc.b += bf(c) * al * (1f - acc.b)
                    acc.a += al * (1f - acc.a)
                }
                acc.argb()
            }
        },
        colors = listOf(col("color", "Light", 0xFFFFD27A), col("color2", "Second light", 0xFF8FD0FF)), anchor = "Center", clip = false,
    )

    fx(
        EffectType.ANAMORPHIC_STREAKS, "Anamorphic streaks blue", K, "Horizontal blue flares from bright points.",
        listOf(amount(), size("Length", 0.5f), f("threshold", "Threshold", 0.2f, 0.95f, 0.75f, TrackHint.PLAIN), speed("Flicker", 0, 6, 1), ang("angle", "Angle", 0f), f("rows", "Streak thickness", 0.4f, 6f, 1f, TrackHint.WIDTH, "×%.2f"), f("uneven", "Uneven streaks", 0f, 1f, 1f), seed()),
        pass {
            if (amt <= 0f) return@pass null
            val v = bKAnaV()
            val tint = col("color")
            val acc = BKPm()
            bKPass { src, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                var sum = 0f
                for (i in -20..20) {
                    val q = i / 21f
                    val c = sample(src, px + q * v[0] * v[5], py + q * v[0] * v[6])
                    val wt = 1f - abs(q)
                    sum += wt * sm(v[1], v[1] + 0.2f, lum(c)) * (A(c) / 255f)
                }
                // some rows flare much more than others
                val row = hash(floor(((py - v[4]) * v[5] - (px - v[7]) * v[6]) / v[3]).toInt(), 9)
                val s = cl(sum / 21f * v[2] * ((0.15f + 1.35f * row * row) * v[8] + 0.6f * (1f - v[8])))
                acc.set(src[y * w + x])
                if (s > 0.003f) {
                    val white = s * s * 0.5f
                    acc.r += cl(rf(tint) + white) * s * (1f - acc.r); acc.g += cl(gf(tint) + white) * s * (1f - acc.g); acc.b += cl(bf(tint) + white) * s * (1f - acc.b)
                    acc.a += s * (1f - acc.a)
                }
                acc.argb()
            }
        },
        colors = listOf(col("color", "Flare", 0xFF2E7BFF)), clip = false,
    )

    fx(
        EffectType.STARFILTER, "Starfilter lens", K, "Bright points get cross-shaped spikes.",
        listOf(amount(), size("Spike length", 0.5f), ch("points", "Points", 0, "4", "6", "8"), ang("angle", "Angle", 45f), f("threshold", "Threshold", 0.2f, 0.95f, 0.8f, TrackHint.PLAIN), speed("Turn (±)", -4, 4, 1), f("wide", "Spike width", 0.3f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), f("core", "Center glow", 0.5f, 12f, 3.5f, format = "%.1f"), f("twinkle", "Twinkle", 0f, 0.5f, 0.28f)),
        pass {
            if (amt <= 0f) return@pass null
            val v = bKStarV()
            val spots = bKSpotsV()
            val tint = col("color")
            val acc = BKPm()
            val axes = v[0].toInt() / 2
            val cs = FloatArray(4) { cos(v[1] + it * TAU / v[0]) }; val sn = FloatArray(4) { sin(v[1] + it * TAU / v[0]) }
            val len = v[2]; val wid = v[4]
            // how bright each spot is, looked up once
            val br = FloatArray(BK_SPOTS)
            var looked = false
            bKPass { src, x, y ->
                if (!looked) {
                    looked = true
                    for (k in 0 until BK_SPOTS) {
                        val c = sample(src, spots[k * 4], spots[k * 4 + 1])
                        br[k] = sm(v[3], v[3] + 0.15f, lum(c)) * (A(c) / 255f) * spots[k * 4 + 2]
                    }
                }
                var s = 0f
                for (k in 0 until BK_SPOTS) {
                    if (br[k] <= 0f) continue
                    val dx = x + 0.5f - spots[k * 4]; val dy = y + 0.5f - spots[k * 4 + 1]
                    if (abs(dx) > len || abs(dy) > len) continue
                    var star = cl(1f - sqrt(dx * dx + dy * dy) / (wid * v[6]))
                    star *= star
                    for (j in 0 until axes) {
                        val fall = 1f - abs(dx * cs[j] + dy * sn[j]) / len
                        if (fall > 0f) star = max(star, cl(wid * fall + 0.5f - abs(dy * cs[j] - dx * sn[j])) * fall)
                    }
                    s += star * br[k] * (1f - s)
                }
                s *= v[5]
                acc.set(src[y * w + x])
                if (s > 0.003f) {
                    val white = s * s * 0.6f
                    acc.r += cl(rf(tint) + white) * s * (1f - acc.r); acc.g += cl(gf(tint) + white) * s * (1f - acc.g); acc.b += cl(bf(tint) + white) * s * (1f - acc.b)
                    acc.a += s * (1f - acc.a)
                }
                acc.argb()
            }
        },
        colors = listOf(col("color", "Spikes", 0xFFFFF2C0)), clip = false,
    )

    fx(
        EffectType.DIFFUSION_FILTER, "Diffusion filter", K, "Glow halos around highlights with softened contrast.",
        listOf(amount(), size("Halo size", 0.5f), f("threshold", "Threshold", 0.1f, 0.9f, 0.45f, TrackHint.PLAIN), speed("Breaths", 0, 6, 1), f("soft", "Soft contrast", 0f, 3f, 1f, format = "×%.2f"), f("lift", "Lifted blacks", 0f, 3f, 1f, format = "×%.2f"), f("ring", "Halo falloff", 0.1f, 1f, 0.55f)),
        pass {
            if (amt <= 0f) return@pass null
            val v = bKDiffV()
            val tint = col("color")
            val acc = BKPm()
            bKPass { src, x, y ->
                var halo = 0f
                for (i in 0 until 24) {
                    // two rings of the disc, so the glow falls off with distance
                    val m = if (i % 2 == 0) v[0] else v[0] * v[5]
                    val c = sample(src, x + 0.5f + bKTaps[i * 2] * m, y + 0.5f + bKTaps[i * 2 + 1] * m)
                    halo += sm(v[1], v[1] + 0.3f, lum(c)) * (A(c) / 255f)
                }
                val s = cl(halo / 24f * v[2] * 0.6f)
                acc.set(src[y * w + x])
                // lifted blacks, held-back whites
                val soft = v[3]
                val lift = v[4]; acc.r += (acc.a * 0.17f * lift - acc.r * 0.24f) * soft; acc.g += (acc.a * 0.17f * lift - acc.g * 0.24f) * soft; acc.b += (acc.a * 0.18f * lift - acc.b * 0.24f) * soft
                acc.r += rf(tint) * s * (1f - acc.r); acc.g += gf(tint) * s * (1f - acc.g); acc.b += bf(tint) * s * (1f - acc.b)
                acc.a += s * (1f - acc.a)
                acc.argb()
            }
        },
        colors = listOf(col("color", "Glow", 0xFFFFE6D0)), clip = false,
    )
}
