package com.subspace.stickerlab.anim

import android.graphics.RectF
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

/** A smooth cosine bump around [c] with half-width [wd] (1 at the centre, 0 outside). */
private fun dist1Bump(q: Float, c: Float, wd: Float): Float {
    val d = abs(q - c)
    if (d >= wd) return 0f
    val k = cos(PIF * 0.5f * d / wd)
    return k * k
}

// ---- shared by the four sets ------------------------------------------------------------------------

/** "Turn": the whole warp turned around the effect's point ([warpT]). */
fun GenReg.warpTurn(label: String = "Turn") = ang("turn", label, 0f)

/** "Light and shadow": how strongly the warp lightens and darkens the picture ([warpT]). */
fun GenReg.warpShade(label: String = "Light and shadow") = f("shade", label, 0f, 3f, 1f, TrackHint.PLAIN, "×%.2f")

/** The shape distances from the middle are measured along ([shapeLen]). */
fun GenReg.warpShape(label: String = "Shape") = ch("shape", label, 0, *SHAPE_METRICS)

/** The path something wanders on ([roamX], [roamY]); [def] = the one it had. */
fun GenReg.roam(def: Int) = ch("route", "Path", def, "Figure eight", "Circle", "Side to side", "Up and down")

/** Where on its path (−1..1 each way) something is at angle [a] of the loop. */
fun roamX(route: Int, a: Float): Float = when (route) { 1 -> cos(a); 3 -> 0f; else -> sin(a) }
fun roamY(route: Int, a: Float): Float = when (route) { 0 -> sin(2f * a); 2 -> 0f; else -> sin(a) }

/**
 * A warp that can be turned by [turn] degrees around the effect's point, with the box it works in
 * turned along, and its light and shadow scaled by "shade" (either only where the effect has the
 * setting). The GPU does the same with the plain port ([GpuWarps]).
 */
fun GenReg.warpT(turn: Gx.() -> Float = { p("turn") }, make: Gx.() -> WarpFn?) = GenK.Warp({ turned(turn(), make) }, turn)

/** The "shade" setting, 1 for an effect without it. */
fun Gx.warpShade(): Float = if (m.spec.param("shade") != null) m.p("shade") else 1f

/** What a warp turned by [deg] sees: the element's box as it is around the turned axes. */
fun Gx.turnedBox(deg: Float): Gx {
    if (deg == 0f) return this
    val a = Math.toRadians(deg.toDouble()).toFloat(); val ca = cos(a); val sa = sin(a)
    val hw = (abs(ca) * bounds.width() + abs(sa) * bounds.height()) * 0.5f; val hh = (abs(sa) * bounds.width() + abs(ca) * bounds.height()) * 0.5f
    val dx = bounds.centerX() - cx; val dy = bounds.centerY() - cy
    val bx = cx + dx * ca + dy * sa; val by = cy - dx * sa + dy * ca
    return Gx(fx, m, ctx.withBounds(RectF(bx - hw, by - hh, bx + hw, by + hh)), orgX, orgY)
}

private fun Gx.turned(deg: Float, make: Gx.() -> WarpFn?): WarpFn? {
    val light = warpShade()
    if (deg == 0f && light == 1f) return make()
    val f = turnedBox(deg).make() ?: return null
    val a = Math.toRadians(deg.toDouble()).toFloat(); val ca = cos(a); val sa = sin(a); val px = cx; val py = cy
    return WarpFn { x, y, o ->
        val dx = x - px; val dy = y - py
        val tx = px + dx * ca + dy * sa; val ty = py - dx * sa + dy * ca
        o[0] = tx; o[1] = ty
        f.at(tx, ty, o)
        val qx = o[0] - px; val qy = o[1] - py
        o[0] = px + qx * ca - qy * sa; o[1] = py + qx * sa + qy * ca
        o[3] *= light
    }
}

/** [shapeLen] squared. */
fun shapeSq(dx: Float, dy: Float, shape: Int): Float = if (shape == 0) dx * dx + dy * dy else { val l = shapeLen(dx, dy, shape); l * l }

/** The turn that brings a warp made for the left side to the side picked ("Left", "Right", "Top", "Bottom"). */
fun fromLeft(side: Int): Float = when (side) { 1 -> 180f; 2 -> 90f; 3 -> -90f; else -> 0f }

/** Tidal pull: how far it is pulled (0..1): slowly out, then back from "snap" on. Shared with the GPU port. */
fun d1Tide(g: Gx): Float {
    val q = g.fr(g.sp * g.t); val sn = g.p("snap")
    // (1 − 0.8 is not exactly 0.2)
    val back = if (sn == 0.8f) 0.2f else 1f - sn
    return if (q < sn) { val k = q / sn; k * k * (3f - 2f * k) } else { val k = (q - sn) / back; 1f - k * k * (3f - 2f * k) }
}

/** Distort effects, set 1: wave, ripple, lens and sway warps. */
fun GenReg.distort1Fx() {
    val D = EffectGroup.DISTORT

    fx(
        EffectType.STANDING_WAVE, "Standing wave", D, "Fixed nodes with the regions between them vibrating up and down.",
        listOf(amount(def = 0.5f), n("nodes", "Nodes", 1, 12, 4, TrackHint.PLAIN), speed("Vibrations", 1, 8, 2), warpTurn("Angle"), warpShade()),
        warpT {
            val bw = bounds.width().coerceAtLeast(1f); val l = bounds.left; val nd = i("nodes").coerceAtLeast(1)
            val a = amt * 0.12f * u; val tt = sin(TAU * sp * t)
            WarpFn { x, y, o ->
                val s = sin(PIF * nd * (x - l) / bw)
                o[1] = y - a * s * tt
                o[3] = 0.12f * amt * s * tt
            }
        },
        clip = false,
    )
    fx(
        EffectType.CROSS_RIPPLE, "Crosshatch ripple", D, "Two perpendicular wave sets interfering with each other.",
        listOf(amount(def = 0.5f), size("Wavelength", 0.3f), speed("Waves", 1, 6, 1),
            warpTurn("Angle"), f("balance", "Sideways ↔ up and down", -1f, 1f, 0f)),
        warpT {
            val lam = ((0.15f + p("size") * 1.2f) * u).coerceAtLeast(2f); val a = amt * 0.05f * u
            val bal = p("balance"); val ax = a * min(1f, 1f - bal); val ay = a * min(1f, 1f + bal)
            WarpFn { x, y, o ->
                o[0] = x + ax * sin(TAU * (y / lam + sp * t))
                o[1] = y + ay * sin(TAU * (x / lam - sp * t))
            }
        },
        clip = false,
    )
    fx(
        EffectType.DIAGONAL_SWELL, "Diagonal swell", D, "Large slow waves rolling from corner to corner.",
        listOf(amount(def = 0.5f), n("waves", "Waves", 1, 6, 2, TrackHint.PLAIN), speed("Passes", 1, 6, 1), warpTurn("Direction"), warpShade()),
        warpT {
            val bw = bounds.width().coerceAtLeast(1f); val bh = bounds.height().coerceAtLeast(1f)
            val wv = i("waves").coerceAtLeast(1); val a = amt * 0.08f * u
            WarpFn { x, y, o ->
                val d = ((x - bounds.left) / bw + (y - bounds.top) / bh) * 0.5f
                val s = sin(TAU * (wv * d - sp * t))
                o[0] = x + a * s; o[1] = y + a * s
                o[3] = 0.15f * amt * cos(TAU * (wv * d - sp * t))
            }
        },
        clip = false,
    )
    fx(
        EffectType.CONCENTRIC_PULSE, "Concentric pulse", D, "Radial rings pushing pixels in and out from the anchor.",
        listOf(amount(def = 0.5f), size("Ring width", 0.3f), speed("Pulses", 1, 6, 1),
            warpShape("Ring shape"), ch("dir", "Rings move", 0, "Outward", "Inward"), f("fade", "Fade outward", 0f, 1f, 0f)),
        warp {
            val lam = ((0.1f + p("size")) * rad * 0.8f).coerceAtLeast(2f); val a = amt * 0.06f * u
            val shape = i("shape"); val way = if (i("dir") == 1) -1 else 1; val fade = p("fade"); val far = rad * 1.3f
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = shapeLen(dx, dy, shape)
                if (r > 0.01f) {
                    val d = a * (1f - fade * cl(r / far)) * sin(TAU * (r / lam - way * sp * t))
                    o[0] = cx + dx * (r + d) / r; o[1] = cy + dy * (r + d) / r
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.DROPLET_IMPACT, "Droplet impact", D, "A single splash ring from a hit point that fades as it spreads.",
        listOf(amount(def = 0.6f), size("Ring width", 0.3f), speed("Drops", 1, 6, 1),
            n("rings", "Rings", 1, 4, 1, TrackHint.PLAIN), warpShape("Ring shape"), warpShade()),
        warpT {
            val q = fr(sp * t); val rr = q * rad * 2f
            val wp = ((0.08f + p("size") * 0.4f) * rad).coerceAtLeast(2f)
            val a = amt * 0.1f * u * (1f - q) * (1f - q)
            val nr = i("rings").coerceIn(1, 4); val shape = i("shape")
            val hit = anchorAt(0.35f, 0.4f); val hx = hit.x; val hy = hit.y
            WarpFn { x, y, o ->
                val dx = x - hx; val dy = y - hy; val r = shapeLen(dx, dy, shape)
                if (r > 0.01f) {
                    var d = 0f; var light = 0f; var less = 1f
                    for (k in 0 until nr) {
                        // (the later rings follow the first one, each weaker)
                        val e = (r - rr + k * 2.6f * wp) / wp
                        val env = exp(-e * e)
                        d += a * env * cos(e * 2.2f) * less
                        light += 0.2f * amt * env * (1f - q) * sin(e * 2.2f) * less
                        less *= 0.7f
                    }
                    o[0] = hx + dx * (r + d) / r; o[1] = hy + dy * (r + d) / r
                    o[3] = light
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.RAIN_DIMPLES, "Rain dimples", D, "Many small ripples blossoming and fading, like rain on a pond.",
        listOf(amount(def = 0.6f), size("Drop size", 0.35f), speed("Rounds", 1, 4, 1), seed(),
            f("density", "Density", 0.05f, 1f, 1f), warpShape("Drop shape"), warpShade()),
        warpT {
            val s = ((0.12f + p("size") * 0.5f) * rad).coerceAtLeast(4f); val a = amt * 0.06f * u
            val dens = p("density"); val shape = i("shape")
            WarpFn { x, y, o ->
                val ix = floor(x / s).toInt(); val iy = floor(y / s).toInt()
                if (dens < 1f && hash(ix, iy, 4) > dens) return@WarpFn
                val px = hash(ix, iy, 1); val py = hash(ix, iy, 2); val ph = hash(ix, iy, 3)
                val q = fr(sp * t + ph)
                val dcx = (ix + 0.2f + 0.6f * px) * s; val dcy = (iy + 0.2f + 0.6f * py) * s
                val dx = x - dcx; val dy = y - dcy; val r = shapeLen(dx, dy, shape)
                val rr = q * s * 0.55f
                if (r > 0.01f && r < s * 0.6f) {
                    val e = (r - rr) / (s * 0.12f)
                    val env = exp(-e * e) * (1f - q)
                    val d = a * env * cos(e * 2f)
                    o[0] = x + dx / r * d; o[1] = y + dy / r * d
                    o[3] = 0.18f * amt * env * sin(e * 2f)
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.HEATWAVE_V, "Vertical heatwave", D, "Fine vertical shimmer rising upward like air over hot asphalt.",
        listOf(amount(def = 0.5f), size("Fineness", 0.4f), speed("Rise", 1, 8, 2), seed(),
            ch("from", "Strongest at", 0, "Bottom", "Top", "Everywhere"), warpTurn("Direction")),
        warpT {
            val lam = ((0.06f + (1f - p("size")) * 0.4f) * u).coerceAtLeast(2f); val a = amt * 0.03f * u
            val bh = bounds.height().coerceAtLeast(1f); val ph = hash(3, 5) * TAU; val from = i("from")
            WarpFn { x, y, o ->
                val k = ((y - bounds.top) / bh).coerceIn(0f, 1f)
                val low = when (from) { 1 -> 1f - 0.5f * k; 2 -> 1f; else -> 0.5f + 0.5f * k }
                val s = sin(TAU * (y / lam + sp * t)) + 0.5f * sin(TAU * (y * 1.7f / lam + 2 * sp * t) + ph + x * 0.01f)
                o[0] = x + a * low * s
            }
        },
        clip = false,
    )
    fx(
        EffectType.SEASICK_SWAY, "Seasick sway", D, "The image slowly rolls and stretches like a rocking ship.",
        listOf(amount(def = 0.5f), speed("Rocks", 1, 4, 1),
            f("stretch", "Stretching", 0f, 3f, 1f, TrackHint.PLAIN, "×%.2f"), f("bob", "Bob up and down", 0f, 1f, 0f)),
        warp {
            val ang = amt * 0.18f * sin(TAU * sp * t)
            val s = 1f + amt * 0.08f * p("stretch") * cos(TAU * 2 * sp * t)
            val bob = p("bob") * 0.12f * u * cos(TAU * sp * t)
            val ca = cos(-ang); val sa = sin(-ang)
            WarpFn { x, y, o ->
                val dx = (x - cx) / s; val dy = (y - cy) / (2f - s)
                o[0] = cx + dx * ca - dy * sa; o[1] = cy + dx * sa + dy * ca - bob
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.JELLYFISH_PULSE, "Jellyfish pulse", D, "A bell-like squeeze that propagates downward through the element.",
        listOf(amount(def = 0.5f), speed("Pulses", 1, 6, 1), n("waves", "Waves", 1, 4, 1, TrackHint.PLAIN), warpTurn("Direction"), f("lift", "Up and down", 0f, 5f, 1f, TrackHint.PLAIN, "×%.1f"), f("tail", "Tail swings", 0f, 1f, 0f)),
        warpT {
            val bh = bounds.height().coerceAtLeast(1f); val wv = i("waves"); val lift = p("lift"); val tail = p("tail")
            WarpFn { x, y, o ->
                val k = ((y - bounds.top) / bh).coerceIn(0f, 1f)
                val sx = 1f + amt * 0.3f * (1f - 0.5f * k) * sin(TAU * (sp * t - k * wv))
                o[0] = cx + (x - cx) / sx
                o[0] += tail * 0.15f * u * k * k * sin(TAU * (sp * t - 0.5f * k))
                o[1] = y - lift * amt * 0.05f * u * sin(TAU * (sp * t - k * wv))
            }
        },
        clip = false,
    )
    fx(
        EffectType.TIDAL_PULL, "Tidal pull", D, "A slow one-directional drag that snaps back.",
        listOf(amount(def = 0.5f), ang("angle", "Direction", 0f), speed("Pulls", 1, 6, 1),
            f("snap", "Snaps back at", 0.3f, 0.95f, 0.8f), f("even", "Whole picture moves", 0f, 1f, 0f)),
        warp {
            val e = d1Tide(this); val even = p("even")
            val ar = Math.toRadians(p("angle").toDouble()).toFloat()
            val dxn = cos(ar); val dyn = sin(ar)
            val dist = amt * 0.35f * rad * e
            WarpFn { x, y, o ->
                val proj = ((x - cx) * dxn + (y - cy) * dyn) / rad
                val held = (0.5f + 0.5f * proj).coerceIn(0.1f, 1.2f); val wgt = held + (1f - held) * even
                o[0] = x - dxn * dist * wgt; o[1] = y - dyn * dist * wgt
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.CORNER_FLUTTER, "Flag corner flutter", D, "The far corners flutter more than the pinned left side.",
        listOf(amount(def = 0.6f), speed("Flutters", 1, 8, 2),
            ch("pin", "Pinned side", 0, "Left", "Right", "Top", "Bottom"), f("waves", "Waves", 0.3f, 4f, 1.3f), warpShade()),
        warpT({ fromLeft(i("pin")) }) {
            val bw = bounds.width().coerceAtLeast(1f); val bh = bounds.height().coerceAtLeast(1f); val wv = p("waves")
            WarpFn { x, y, o ->
                val xn = ((x - bounds.left) / bw).coerceIn(0f, 1f); val yn = ((y - bounds.top) / bh).coerceIn(0f, 1f)
                val wgt = xn * xn * (0.4f + 0.6f * abs(2f * yn - 1f))
                val ph = TAU * (sp * t - wv * xn)
                o[1] = y - amt * 0.14f * u * wgt * sin(ph)
                o[0] = x - amt * 0.05f * u * wgt * sin(2f * ph + yn * 2f)
                o[3] = 0.2f * amt * wgt * cos(ph)
            }
        },
        clip = false,
    )
    fx(
        EffectType.RIBBON_TWIST, "Ribbon twist", D, "The image twists along its width like a flat ribbon.",
        listOf(amount(def = 0.6f), n("twists", "Twists", 1, 4, 1, TrackHint.PLAIN), speed("Spins", 1, 4, 1), warpTurn("Angle"), warpShade()),
        warpT {
            val bw = bounds.width().coerceAtLeast(1f); val tw = i("twists").coerceAtLeast(1)
            WarpFn { x, y, o ->
                val xn = (x - bounds.left) / bw
                val th = amt * 1.3f * sin(TAU * (tw * xn * 0.5f + sp * t))
                var c = cos(th)
                if (abs(c) < 0.2f) c = if (c < 0f) -0.2f else 0.2f
                o[1] = cy + (y - cy) / c
                o[3] = 0.3f * (abs(c) - 1f) * amt + (if (c < 0f) -0.15f else 0f)
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.SINE_SHEAR_STACK, "Sine shear stack", D, "Horizontal bands sliding sideways with different sine phases.",
        listOf(amount(def = 0.5f), n("bands", "Bands", 2, 24, 8, TrackHint.PLAIN), speed("Slides", 1, 6, 1), seed(),
            ch("order", "Order", 0, "Random", "Wave", "Every other one"), warpTurn("Angle")),
        warpT {
            val bh = bounds.height().coerceAtLeast(1f); val nb = i("bands").coerceAtLeast(1)
            val a = amt * 0.15f * u; val order = i("order")
            WarpFn { x, y, o ->
                val b = floor(((y - bounds.top) / bh).coerceIn(0f, 0.9999f) * nb).toInt()
                val ph = when (order) { 1 -> b / nb.toFloat(); 2 -> (b and 1) * 0.5f; else -> hash(b, 7) }
                o[0] = x + a * sin(TAU * (sp * t + ph))
            }
        },
        clip = false,
    )
    fx(
        EffectType.ZIPPER_WAVE, "Zipper wave", D, "Alternate rows slide in opposite directions.",
        listOf(amount(def = 0.5f), size("Row height", 0.2f), speed("Zips", 1, 6, 1), f("grow", "Open at one end only", 0f, 1f, 0f), warpTurn("Angle")),
        warpT {
            val rh = ((0.04f + p("size") * 0.3f) * u).coerceAtLeast(2f); val a = amt * 0.15f * u
            val s = sin(TAU * sp * t); val grow = p("grow"); val bh = bounds.height().coerceAtLeast(1f)
            WarpFn { x, y, o ->
                val r = floor((y - bounds.top) / rh).toInt()
                o[0] = x + (if (r and 1 == 0) a else -a) * s * (1f - grow * (1f - cl((y - bounds.top) / bh)))
            }
        },
        clip = false,
    )
    fx(
        EffectType.ACCORDION_FOLD, "Accordion fold", D, "Vertical creases squeeze and spread the image like a bellows.",
        listOf(amount(def = 0.5f), n("folds", "Folds", 2, 12, 5, TrackHint.PLAIN), speed("Folds / loop", 1, 6, 1), warpTurn("Angle"), warpShade()),
        warpT {
            val bw = bounds.width().coerceAtLeast(1f); val fo = i("folds").coerceAtLeast(1)
            val tt = sin(TAU * sp * t)
            WarpFn { x, y, o ->
                val xn = (x - bounds.left) / bw
                val s = sin(TAU * xn * fo)
                o[0] = x + amt * 0.35f * bw / fo / TAU * s * tt
                o[3] = 0.2f * amt * cos(TAU * xn * fo) * tt
            }
        },
        clip = false,
    )
    fx(
        EffectType.HEARTBEAT_THROB, "Heartbeat throb", D, "A double-beat expansion pulsing out from the center.",
        listOf(amount(def = 0.6f), speed("Beats", 1, 6, 1),
            f("second", "Second beat", 0f, 1f, 0.7f), f("reach", "Reach", 0.2f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), warpShape()),
        warp {
            val q = fr(sp * t)
            val env = dist1Bump(q, 0.15f, 0.12f) + p("second") * dist1Bump(q, 0.38f, 0.12f)
            val k = amt * 0.25f * env; val far = p("reach"); val shape = i("shape")
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy
                val r2 = shapeSq(dx, dy, shape) / (rad * rad * far * far)
                val s = 1f + k * exp(-r2)
                o[0] = cx + dx / s; o[1] = cy + dy / s
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.PINCUSHION_PULSE, "Pincushion pulse", D, "The edges stretch inward, then outward, like a lens breathing.",
        listOf(amount(def = 0.5f), speed("Pulses", 1, 6, 1), ch("axis", "Bends", 0, "Both ways", "Sideways", "Up and down"), warpShape()),
        warp {
            val k = amt * 0.5f * sin(TAU * sp * t); val r0 = rad * 1.2f; val axis = i("axis"); val shape = i("shape")
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy
                val rn2 = shapeSq(dx, dy, shape) / (r0 * r0)
                val f = max(0.2f, 1f + k * rn2)
                if (axis != 2) o[0] = cx + dx * f
                if (axis != 1) o[1] = cy + dy * f
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.MOUSTACHE_DISTORT, "Moustache distortion", D, "Mixed barrel and pincushion warp that wavers.",
        listOf(amount(def = 0.5f), speed("Waver", 1, 6, 1),
            f("back", "Edges bend back", 0f, 2f, 1f, TrackHint.PLAIN, "×%.2f"), ch("axis", "Bends", 0, "Both ways", "Sideways", "Up and down")),
        warp {
            val k1 = -amt * (0.7f + 0.3f * sin(TAU * sp * t)); val k2 = -k1 * 0.9f * (0.8f + 0.2f * cos(TAU * sp * t)) * p("back")
            val r0 = rad * 1.2f; val axis = i("axis")
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy
                val rn2 = (dx * dx + dy * dy) / (r0 * r0)
                val f = max(0.2f, 1f + k1 * 0.5f * rn2 + k2 * 0.5f * rn2 * rn2 * 2f)
                if (axis != 2) o[0] = cx + dx * f
                if (axis != 1) o[1] = cy + dy * f
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.TILTSHIFT_SQUASH, "Tilt-shift squash", D, "A horizontal band is squeezed vertically while the rest stays steady.",
        listOf(amount(def = 0.5f), size("Band height", 0.3f), speed("Squashes", 1, 6, 1),
            warpTurn("Angle"), b("flip", "The other way round", false), warpShade()),
        warpT {
            val hb = ((0.1f + p("size") * 0.7f) * rad).coerceAtLeast(2f)
            val k = amt * 0.5f * pulse() * (if (i("flip") == 1) -1f else 1f)
            WarpFn { x, y, o ->
                val dy = y - cy
                val w = 1f - sm(hb * 0.7f, hb * 1.3f, abs(dy))
                o[1] = y - dy * k * w
                o[3] = -0.1f * k * w
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.FISHEYE_ROAM, "Fisheye roam", D, "A fisheye bulge drifting across the image.",
        listOf(amount(def = 0.7f), size("Lens size", 0.4f), speed("Loops", 1, 4, 1),
            warpShape("Lens shape"), roam(0), f("path", "Path size", 0f, 2f, 1f, TrackHint.PLAIN, "×%.2f")),
        warp {
            val at = TAU * sp * t; val route = i("route"); val pk = p("path"); val shape = i("shape")
            val lx = cx + bounds.width() * 0.3f * pk * roamX(route, at); val ly = cy + bounds.height() * 0.25f * pk * roamY(route, at)
            val rr = ((0.15f + p("size") * 0.8f) * rad).coerceAtLeast(2f); val k = amt * 1.2f
            WarpFn { x, y, o ->
                val dx = x - lx; val dy = y - ly; val r2 = shapeSq(dx, dy, shape) / (rr * rr)
                if (r2 < 1f) {
                    val s = 1f + k * (1f - r2)
                    o[0] = lx + dx / s; o[1] = ly + dy / s
                    o[3] = 0.15f * amt * (1f - r2) - 0.1f * amt * r2 * r2
                }
            }
        },
        clip = false,
    )
}
