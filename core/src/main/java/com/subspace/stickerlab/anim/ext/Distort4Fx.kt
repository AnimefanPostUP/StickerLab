package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Soft edge width in px of the crops of this set. */
fun Gx.d4Soft() = 0.5f + p("soft") * 0.04f * u

/** Base crop radius of this set's shape crops. */
fun Gx.d4Size() = rad * (0.4f + 0.8f * p("size"))

/** Signed distance (positive inside) of a rounded box of half sizes [hx],[hy] and corner radius [cr]. */
fun d4Box(dx: Float, dy: Float, hx: Float, hy: Float, cr: Float): Float {
    val qx = abs(dx) - hx + cr; val qy = abs(dy) - hy + cr
    val ox = max(qx, 0f); val oy = max(qy, 0f)
    return -(sqrt(ox * ox + oy * oy) + min(max(qx, qy), 0f) - cr)
}

/** Gummy corner envelope: slow stretch, then (at [snap]) a snap with a damped wobble; 0 at q = 0 and 1. */
fun d4Gum(q: Float, snap: Float): Float =
    if (q < snap) { val k = q / snap; k * k } else { val s = (q - snap) / (1f - snap); (1f - s) * (1f - s) * cos(3f * PIF * s) }

/** Which corner ([k]: 0 top left, then clockwise) is pulled by the "corners" setting (1 or 0). */
fun d4Corner(which: Int, k: Int): Float = when (which) {
    1 -> k < 2; 2 -> k >= 2; 3 -> k == 0 || k == 3; 4 -> k == 1 || k == 2; 5 -> k == 0 || k == 2; else -> true
}.let { if (it) 1f else 0f }

/** "Cut the shape out": the crop's inside goes and the outside stays. */
private fun GenReg.d4Invert() = b("invert", "Cut the shape out", false)

/** Tug of war: how much later the second side pulls (radians). */
fun d4Tug(timing: Int): Float = when (timing) { 1 -> 0f; 2 -> PIF; else -> 2.2f }

/** The "angle" setting in radians. */
fun Gx.d4Turn(): Float = Math.toRadians(p("angle").toDouble()).toFloat()

/** The liquify brush now and a moment before: (x, y, drag x, drag y) twice, then 1 / size². Shared with the GPU port. */
fun d4Brush(g: Gx): FloatArray {
    val ax = 0.3f * g.bounds.width() * g.p("path"); val ay = 0.25f * g.bounds.height() * g.p("path")
    val rb = ((0.2f + 0.6f * g.p("size")) * g.rad).coerceAtLeast(2f); val dd = g.amt * 0.5f * rb; val tail = g.p("tail")
    val out = FloatArray(9)
    val a0 = TAU * g.sp * g.t
    for (k in 0..1) {
        val a = if (k == 0) a0 else a0 - 0.5f
        val x: Float; val y: Float; var vx: Float; var vy: Float
        when (g.i("route")) {
            1 -> { x = ax * cos(a); y = ay * sin(a); vx = -ax * sin(a); vy = ay * cos(a) }
            2 -> { x = ax * sin(2f * a); y = ay * sin(a); vx = 2f * ax * cos(2f * a); vy = ay * cos(a) }
            else -> { x = ax * sin(a); y = ay * sin(2f * a); vx = ax * cos(a); vy = 2f * ay * cos(2f * a) }
        }
        val l = sqrt(vx * vx + vy * vy).coerceAtLeast(0.001f)
        if (k == 0) { vx *= dd / l; vy *= dd / l } else { vx *= tail * dd / l; vy *= tail * dd / l }
        out[k * 4] = g.cx + x; out[k * 4 + 1] = g.cy + y; out[k * 4 + 2] = vx; out[k * 4 + 3] = vy
    }
    out[8] = 1f / (rb * rb)
    return out
}

/** Distort effects, set 4: shape crops (light & shape) and field / projection warps. */
fun GenReg.distort4Fx() {
    val L = EffectGroup.LIGHT
    val D = EffectGroup.DISTORT

    // ---- shape crops ----
    fx(
        EffectType.SQUIRCLE_CROP, "Rounded square crop", L, "A rounded-square mask whose corner radius changes.",
        listOf(size("Size", 0.6f), f("corner", "Corner", 0f, 1f, 0.3f), speed("Morphs", 0, 6, 1), soft(),
            f("ratio", "Width", 0.3f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), ang("angle", "Turn", 0f), d4Invert()),
        mask {
            val r = d4Size() * 0.9f; val s = d4Soft()
            val c0 = p("corner"); val e = if (sp == 0) 0f else pulse()
            val hw = r * p("ratio"); val cr = min(r, hw) * (c0 + (1f - c0) * e)
            val a = d4Turn(); val ca = cos(a); val sa = sin(a); val inv = i("invert") == 1
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val v = sm(-s, s, d4Box(dx * ca + dy * sa, dy * ca - dx * sa, hw, r, cr))
                if (inv) 1f - v else v
            }
        },
        anchor = "Center",
    )
    fx(
        EffectType.HEX_CROP, "Hex crop", L, "A hexagon-shaped frame that slowly rotates.",
        listOf(size("Size", 0.6f), speed("Turns", 0, 6, 1), soft(),
            n("sides", "Sides", 3, 12, 6, TrackHint.PLAIN), ang("angle", "Turn", 0f), d4Invert()),
        mask {
            val r = d4Size(); val s = d4Soft(); val ns = i("sides").coerceIn(3, 12); val hex = ns == 6; val sector = TAU / ns; val ap = if (hex) r * 0.8660254f else r * cos(PIF / ns)
            val inv = i("invert") == 1; val a = -TAU / ns * sp * t - d4Turn(); val ca = cos(a); val sa = sin(a)
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val px = dx * ca - dy * sa; val py = dx * sa + dy * ca
                val far = if (hex) { val rx = abs(px); val ry = abs(py); max(ry, rx * 0.8660254f + ry * 0.5f) } else {
                    val q = atan2(px, py) / sector
                    sqrt(px * px + py * py) * cos((q - floor(q + 0.5f)) * sector)
                }
                val v = sm(-s, s, ap - far)
                if (inv) 1f - v else v
            }
        },
        anchor = "Center",
    )
    fx(
        EffectType.BURST_CROP, "Comic burst crop", L, "A spiky speech-burst silhouette around the element.",
        listOf(size("Size", 0.6f), n("spikes", "Spikes", 6, 24, 12, TrackHint.PLAIN), speed("Boils", 0, 6, 1), soft(),
            f("inner", "Inner size", 0.2f, 1f, 0.7f, TrackHint.WIDTH), f("rough", "Uneven spikes", 0f, 1f, 0.35f), d4Invert()),
        mask {
            val r = d4Size(); val s = d4Soft(); val ns = i("spikes").coerceIn(3, 64)
            val st = if (sp == 0) 0 else step(sp * 4)
            val valley = r * p("inner"); val rough = p("rough"); val inv = i("invert") == 1
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy; val d = sqrt(dx * dx + dy * dy)
                var a = atan2(dy, dx) / TAU; if (a < 0f) a += 1f
                val ks = a * ns; val k = floor(ks).toInt().coerceIn(0, ns - 1); val f = ks - k
                val k1 = if (k + 1 >= ns) 0 else k + 1
                val l0 = r * (0.85f + rough * hash(k, 1 + st)); val l1 = r * (0.85f + rough * hash(k1, 1 + st))
                val rr = if (f < 0.5f) l0 + (valley - l0) * f * 2f else valley + (l1 - valley) * (f - 0.5f) * 2f
                val v = sm(-s, s, (rr - d) * 0.8f)
                if (inv) 1f - v else v
            }
        },
        anchor = "Center",
    )
    fx(
        EffectType.TICKET_CROP, "Ticket crop", L, "Notches cut out at the sides like a ticket.",
        listOf(size("Size", 0.9f), f("notch", "Notch size", 0f, 1f, 0.4f), n("notches", "Notches / side", 1, 4, 1, TrackHint.PLAIN), soft(0.1f),
            ch("at", "Notches", 0, "Left and right", "Top and bottom", "All around"), f("corner", "Corner rounding", 0f, 1f, 0.12f), d4Invert()),
        mask {
            val s = d4Soft(); val bcx = bounds.centerX(); val bcy = bounds.centerY()
            val hw = bounds.width() * 0.5f * (0.5f + 0.5f * p("size")); val hh = bounds.height() * 0.5f * (0.5f + 0.5f * p("size"))
            val nn = i("notches").coerceIn(1, 4)
            val nr = p("notch") * min(hw, hh) * 0.6f / nn.toFloat().pow(0.5f)
            val cr = p("corner") * min(hw, hh); val at = i("at"); val inv = i("invert") == 1
            MaskFn { x, y ->
                val dx = x - bcx; val dy = y - bcy
                var d = d4Box(dx, dy, hw, hh, cr)
                val ex = abs(dx) - hw; val fy = abs(dy) - hh
                for (k in 0 until nn) {
                    if (at != 1) {
                        val ny = -hh + (k + 0.5f) * (2f * hh / nn)
                        val ey = dy - ny
                        d = min(d, sqrt(ex * ex + ey * ey) - nr)
                    }
                    if (at != 0) {
                        val fx = dx + hw - (k + 0.5f) * (2f * hw / nn)
                        d = min(d, sqrt(fx * fx + fy * fy) - nr)
                    }
                }
                val v = sm(-s, s, d)
                if (inv) 1f - v else v
            }
        },
    )
    fx(
        EffectType.BLOB_MORPH_CROP, "Blob morph crop", L, "A smooth blob outline that morphs through shapes.",
        listOf(size("Size", 0.6f), amount("Wobble", 0.5f), speed("Morphs", 0, 6, 1), soft(),
            n("spin", "Turns / morph", -3, 3, 0), f("small", "Small bumps", 0f, 1f, 0.2f), d4Invert()),
        mask {
            val r = d4Size(); val s = d4Soft(); val w = amt * 0.3f
            val a = TAU * sp * t; val turned = i("spin") * a; val small = p("small"); val inv = i("invert") == 1
            val p1 = a + hash(1, 9) * TAU; val p2 = -a + hash(2, 9) * TAU; val p3 = 2f * a + hash(3, 9) * TAU
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy; val d = sqrt(dx * dx + dy * dy)
                val th = atan2(dy, dx) - turned
                val rr = r * (1f + w * (0.5f * sin(2f * th + p1) + 0.3f * sin(3f * th + p2) + small * sin(5f * th + p3)))
                val v = sm(-s, s, (rr - d) * 0.8f)
                if (inv) 1f - v else v
            }
        },
        anchor = "Center",
    )
    fx(
        EffectType.APERTURE_CROP, "Lens aperture crop", L, "A polygonal aperture opening and closing.",
        listOf(size("Size", 0.6f), n("blades", "Blades", 5, 10, 6, TrackHint.PLAIN), speed("Opens", 0, 6, 1), soft(),
            f("closed", "Smallest opening", 0.02f, 1f, 0.3f, TrackHint.WIDTH), f("twist", "Blades turn", -3f, 3f, 0.8f, TrackHint.ANGLE), ang("angle", "Turn", 0f), d4Invert()),
        mask {
            val s = d4Soft(); val nb = i("blades").coerceIn(3, 16)
            val shut = p("closed"); val inv = i("invert") == 1
            val open = shut + (1f - shut) * (if (sp == 0) 1f else 0.5f + 0.5f * cos(TAU * sp * t))
            val rr = d4Size() * open; val sector = TAU / nb; val ap = rr * cos(PIF / nb)
            val rot = (1f - open) * p("twist") + d4Turn()
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy; val d = sqrt(dx * dx + dy * dy)
                val a = atan2(dy, dx) - rot
                val q = a / sector; val ang = (q - floor(q) - 0.5f) * sector
                val v = sm(-s, s, ap - d * cos(ang))
                if (inv) 1f - v else v
            }
        },
        anchor = "Center",
    )
    fx(
        EffectType.KEYHOLE_SHADOW, "Keyhole shadow", L, "A keyhole of light on a black frame.",
        listOf(size("Size", 0.8f), f("outside", "Outside", 0f, 1f, 0f), speed("Drifts", 0, 4, 0), soft(0.3f),
            ang("angle", "Turn", 0f), f("slot", "Slot width", 0.3f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), f("path", "Drift size", 0f, 3f, 1f, TrackHint.PLAIN, "×%.2f").copy(visible = { k -> k("speed") > 0f })),
        mask {
            val sz = d4Size(); val s = d4Soft(); val dim = p("outside")
            val kx = cx + 0.25f * rad * p("path") * sin(TAU * sp * t); val ky = cy + 0.1f * rad * p("path") * sin(TAU * 2 * sp * t)
            val ccy = ky - 0.25f * sz; val cr = 0.36f * sz; val y0 = ky - 0.1f * sz; val y1 = ky + 0.6f * sz
            val a = d4Turn(); val ca = cos(a); val sa = sin(a); val slot = p("slot")
            MaskFn { x0, yy ->
                val x = if (a == 0f) x0 else kx + (x0 - kx) * ca + (yy - ky) * sa; val y = if (a == 0f) yy else ky - (x0 - kx) * sa + (yy - ky) * ca
                val dx = x - kx; val ey = y - ccy
                val dc = cr - sqrt(dx * dx + ey * ey)
                val hw = sz * (0.14f + 0.2f * (y - y0) / (0.7f * sz)) * slot
                val dt = min(min(y - y0, y1 - y), (hw - abs(dx)) * 0.98f)
                dim + (1f - dim) * sm(-s, s, max(dc, dt))
            }
        },
        anchor = "Center",
    )

    // ---- warps ----
    fx(
        EffectType.BARBER_TWIST, "Barber pole twist", D, "Diagonal stripes slide while the image stays curved.",
        listOf(amount(def = 0.6f), n("stripes", "Stripes", 2, 12, 5, TrackHint.PLAIN), speed("Slides", 0, 6, 1),
            f("slope", "Stripe slant", -3f, 3f, 1f, TrackHint.ANGLE), warpTurn("Pole angle"), warpShade()),
        warpT {
            val bw = bounds.width().coerceAtLeast(1f); val hw = bw * 0.5f; val bcx = bounds.centerX(); val top = bounds.top
            val slope = p("slope"); val nst = i("stripes").coerceAtLeast(1); val a = amt * 0.04f * u
            WarpFn { x, y, o ->
                val xn = (x - bcx) / hw
                if (abs(xn) < 1f) {
                    val uu = asin(xn) / (PIF * 0.5f)
                    o[0] = bcx + hw * (xn + amt * (uu - xn))
                    val ph = TAU * (nst * ((uu + 1f) * 0.5f + (y - top) / bw * slope) - sp * t)
                    o[1] = y + a * sin(ph)
                    o[3] = amt * (0.12f * sin(ph) - 0.25f * xn * xn)
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.GRAVITY_WELL, "Gravity well", D, "Pixels sink toward a moving mass.",
        listOf(amount(def = 0.6f), size("Well size", 0.4f), speed("Orbits", 0, 6, 1),
            roam(1), f("path", "Path size", 0f, 2.5f, 1f, TrackHint.PLAIN, "×%.2f"), warpShade()),
        warpT {
            val at = TAU * sp * t; val route = i("route"); val pk = p("path")
            val mx = cx + 0.35f * rad * pk * roamX(route, at); val my = cy + 0.35f * rad * pk * roamY(route, at)
            val rw = ((0.2f + 0.6f * p("size")) * rad).coerceAtLeast(2f); val k = amt * 1.5f
            WarpFn { x, y, o ->
                val dx = x - mx; val dy = y - my
                val g = exp(-(dx * dx + dy * dy) / (rw * rw))
                val f = 1f + k * g
                o[0] = mx + dx * f; o[1] = my + dy * f
                o[3] = -0.3f * amt * g
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.REPEL_FIELD, "Repel field", D, "A moving point pushes pixels away.",
        listOf(amount(def = 0.6f), size("Field size", 0.4f), speed("Loops", 0, 6, 1),
            roam(0), f("path", "Path size", 0f, 2.5f, 1f, TrackHint.PLAIN, "×%.2f"), warpShape("Field shape"), warpShade()),
        warpT {
            val a = TAU * sp * t
            val route = i("route"); val pk = p("path"); val shape = i("shape")
            val mx = cx + 0.4f * rad * pk * roamX(route, a); val my = cy + 0.3f * rad * pk * roamY(route, a)
            val rf = ((0.2f + 0.6f * p("size")) * rad).coerceAtLeast(2f); val pp = amt * 0.7f * rf
            WarpFn { x, y, o ->
                val dx = x - mx; val dy = y - my; val r = shapeLen(dx, dy, shape)
                val g = exp(-r * r / (rf * rf))
                val rs = r - pp * g
                if (rs <= 0f || r < 0.01f) o[2] = 0f
                else { o[0] = mx + dx * rs / r; o[1] = my + dy * rs / r; o[3] = 0.15f * amt * g }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.TUG_OF_WAR, "Tug of war", D, "Opposite sides pull in opposite directions.",
        listOf(amount(def = 0.6f), ch("axis", "Axis", 0, "Horizontal", "Vertical"), speed("Tugs", 0, 6, 1),
            ch("timing", "Sides pull", 0, "One a bit later", "Together", "In turn"), f("thin", "Thinner in the middle", 0f, 3f, 1f, TrackHint.WIDTH, "×%.2f")),
        warp {
            val vert = i("axis") == 1
            val ca = if (vert) bounds.centerY() else bounds.centerX(); val cb = if (vert) bounds.centerX() else bounds.centerY()
            val ha = ((if (vert) bounds.height() else bounds.width()) * 0.5f).coerceAtLeast(1f)
            val lp = 0.5f + 0.5f * sin(TAU * sp * t); val rp = 0.5f + 0.5f * sin(TAU * sp * t + d4Tug(i("timing")))
            val dd = amt * 0.3f * ha; val thin = 0.3f * p("thin") * amt * (lp + rp) * 0.5f
            WarpFn { x, y, o ->
                val pa = if (vert) y else x; val pb = if (vert) x else y
                val an = (pa - ca) / ha
                val sa = pa + sm(0f, 1f, -an) * lp * dd - sm(0f, 1f, an) * rp * dd
                val sb = cb + (pb - cb) * (1f + thin * (1f - min(abs(an), 1f)))
                if (vert) { o[0] = sb; o[1] = sa } else { o[0] = sa; o[1] = sb }
            }
        },
        clip = false,
    )
    fx(
        EffectType.CINCH_WAIST, "Cinch waist", D, "A band pinches in the middle, bulging above and below.",
        listOf(amount(def = 0.6f), size("Band height", 0.3f), speed("Cinches", 0, 6, 1),
            warpTurn("Angle"), b("flip", "Bulge instead", false), warpShade()),
        warpT {
            val hb = ((0.15f + 0.6f * p("size")) * rad).coerceAtLeast(2f); val k = amt * 0.45f * pulse() * (if (i("flip") == 1) -1f else 1f)
            WarpFn { x, y, o ->
                val yn = (y - cy) / hb
                val g0 = exp(-yn * yn)
                val sc = max(0.2f, 1f - k * g0 + 0.5f * k * (exp(-(yn - 1.6f) * (yn - 1.6f)) + exp(-(yn + 1.6f) * (yn + 1.6f))))
                o[0] = cx + (x - cx) / sc
                o[3] = -0.15f * k * g0
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.VERTIGO_WARP, "Vertigo zoom warp", D, "Center stretches while edges compress, dolly-zoom style.",
        listOf(amount(def = 0.6f), speed("Zooms", 1, 6, 1), f("reach", "Reach", 0.3f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), warpShape(), warpShade()),
        warpT {
            val shape = i("shape"); val r0 = rad * 1.3f * p("reach"); val k = (amt * 0.8f * sin(TAU * sp * t)).coerceIn(-0.6f, 0.9f)
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = shapeLen(dx, dy, shape)
                if (r > 0.01f && r < r0) {
                    val q = r / r0; val rs = r0 * q.pow(1f + k)
                    o[0] = cx + dx * rs / r; o[1] = cy + dy * rs / r
                    o[3] = -0.12f * abs(k) * q * q
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.BREATHING_GRID, "Breathing grid warp", D, "A warped grid that inflates and deflates smoothly.",
        listOf(amount(def = 0.6f), size("Cell size", 0.5f), speed("Breaths", 0, 6, 1), b("alt", "Alternate cells", false),
            warpTurn("Angle"), warpShade()),
        warpT {
            val cs = ((0.15f + 0.5f * p("size")) * rad).coerceAtLeast(4f); val h = cs * 0.5f
            val k = amt * 0.9f * (if (sp == 0) 1f else sin(TAU * sp * t)); val alt = i("alt") == 1
            WarpFn { x, y, o ->
                val gx = (x - cx) / cs + 0.5f; val gy = (y - cy) / cs + 0.5f
                val ix = floor(gx); val iy = floor(gy)
                val lx = (gx - ix) * 2f - 1f; val ly = (gy - iy) * 2f - 1f
                val kk = if (alt && ((ix.toInt() + iy.toInt()) and 1) == 1) -k else k
                val wx = cos(PIF * 0.5f * lx); val wy = cos(PIF * 0.5f * ly)
                o[0] = x - kk * 0.3f * h * sin(PIF * lx) * wy
                o[1] = y - kk * 0.3f * h * sin(PIF * ly) * wx
                o[3] = 0.2f * kk * wx * wy
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.INSIDE_OUT, "Inside out", D, "The image inverts through its center point.",
        listOf(amount(def = 0.8f), size("Radius", 0.5f), speed("Flips", 0, 6, 1), warpShape(), ang("twist", "Twist", 0f), warpShade()),
        warpT {
            val r0 = ((0.3f + 0.7f * p("size")) * rad).coerceAtLeast(2f); val e = amt * pulse(); val shape = i("shape")
            if (e <= 0.001f) return@warpT null
            val th = Math.toRadians(p("twist").toDouble()).toFloat() * e; val ca = cos(th); val sa = sin(th)
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = shapeLen(dx, dy, shape)
                if (r < 0.5f) o[2] = 0f
                else {
                    val rs = (1f - e) * r + e * r0 * r0 / r
                    val qx = dx * rs / r; val qy = dy * rs / r
                    o[0] = cx + qx * ca - qy * sa; o[1] = cy + qx * sa + qy * ca
                    o[3] = -0.2f * e * exp(-r * r / (r0 * r0))
                    o[2] = 1f - min(1f, 2f * e) * sm(1.3f * r0, 2f * r0, r)
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.POLAR_SLIDE, "Polar slide", D, "Polar coordinates scroll, giving a spiral-like shift.",
        listOf(amount(def = 0.5f), size("Ring width", 0.3f), speed("Slides", 0, 6, 1),
            warpShape("Ring shape"), ch("dir", "Rings move", 0, "Outward", "Inward"), warpShade()),
        warpT {
            val lw = ((0.1f + 0.6f * p("size")) * rad).coerceAtLeast(2f); val a = amt * 0.6f; val shape = i("shape"); val way = if (i("dir") == 1) -1 else 1
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = shapeLen(dx, dy, shape)
                val ph = TAU * (r / lw - way * sp * t)
                val th = a * sin(ph); val c = cos(th); val s = sin(th)
                o[0] = cx + dx * c - dy * s; o[1] = cy + dx * s + dy * c
                o[3] = 0.1f * amt * cos(ph)
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.TINY_PLANET_SPIN, "Tiny planet spin", D, "A tiny-planet projection that rotates.",
        listOf(amount("Projection", 1f), size("Planet size", 0.5f), speed("Spins", 0, 6, 1),
            b("inv", "Tunnel", false), ang("angle", "Turn", 0f), n("repeat", "Repeats around", 1, 6, 1, TrackHint.PLAIN), b("mirror", "Mirrored seam", false)),
        warp {
            val bw = bounds.width().coerceAtLeast(1f); val bh = bounds.height().coerceAtLeast(1f)
            val rp = ((0.6f + 0.8f * p("size")) * rad).coerceAtLeast(2f); val spin = sp * t + p("angle") / 360f
            val inv = i("inv") == 1; val rep = i("repeat").coerceAtLeast(1); val mir = i("mirror") == 1
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
                var a = atan2(dy, dx) / TAU; if (a < 0f) a += 1f
                var uu = fr((a + spin) * rep); if (mir) uu = 1f - abs(2f * uu - 1f)
                val px = bounds.left + uu * bw; val py = if (inv) bounds.top + r / rp * bh else bounds.bottom - r / rp * bh
                o[0] = x + (px - x) * amt; o[1] = y + (py - y) * amt
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.SQUARE_CIRCLE_WARP, "Square to circle warp", D, "Morphs the frame from square to disc and back.",
        listOf(amount(def = 1f), speed("Morphs", 0, 6, 1), ch("to", "Becomes", 0, "Disc", "Diamond", "Triangle", "Hexagon", "Star", "Flower"), f("hold", "Stays there", 0f, 0.9f, 0f)),
        warp {
            val hw = (bounds.width() * 0.5f).coerceAtLeast(1f); val hh = (bounds.height() * 0.5f).coerceAtLeast(1f)
            val e = amt * cl(pulse() / (1f - p("hold"))); val to = i("to")
            WarpFn { x, y, o ->
                val nx = (x - cx) / hw; val ny = (y - cy) / hh
                val m = max(abs(nx), abs(ny))
                if (m > 0.0001f) {
                    val l = goalLen(nx, ny, to)
                    val f = 1f + (l / m - 1f) * e
                    o[0] = cx + (x - cx) * f; o[1] = cy + (y - cy) * f
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.LIQUIFY_BRUSH, "Pixel liquify brush", D, "An invisible brush drags regions along a looping path.",
        listOf(amount(def = 0.6f), size("Brush size", 0.4f), speed("Loops", 1, 6, 1),
            ch("route", "Path", 0, "Figure eight", "Circle", "Upright eight"), f("path", "Path size", 0.2f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("tail", "Trail", 0f, 1f, 0.6f)),
        warp {
            val q = d4Brush(this)
            val p0x = q[0]; val p0y = q[1]; val v0x = q[2]; val v0y = q[3]; val p1x = q[4]; val p1y = q[5]; val v1x = q[6]; val v1y = q[7]; val inv = q[8]
            WarpFn { x, y, o ->
                val e0x = x - p0x; val e0y = y - p0y; val e1x = x - p1x; val e1y = y - p1y
                val f0 = exp(-(e0x * e0x + e0y * e0y) * inv); val f1 = exp(-(e1x * e1x + e1y * e1y) * inv)
                o[0] = x - v0x * f0 - v1x * f1; o[1] = y - v0y * f0 - v1y * f1
            }
        },
        clip = false,
    )
    fx(
        EffectType.MARIONETTE_WARP, "Marionette strings", D, "Several anchor points pulled up and down independently.",
        listOf(amount(def = 0.6f), n("strings", "Strings", 2, 6, 4, TrackHint.PLAIN), speed("Pulls", 0, 6, 1), seed(),
            f("height", "Strings held at", 0f, 0.9f, 0.3f, TrackHint.HEIGHT), warpTurn("Direction"), f("reach", "Pull reaches", 0.3f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), f("aside", "Pulls aside too", -1f, 1f, 0f)),
        warpT {
            val ns = i("strings").coerceIn(1, 6)
            val bw = bounds.width().coerceAtLeast(1f); val bh = bounds.height()
            val sg = (bw / ns * 0.8f * p("reach")).coerceAtLeast(2f); val inv = 1f / (sg * sg)
            val hs = FloatArray(ns); val xs = FloatArray(ns); val ys = FloatArray(ns)
            for (k in 0 until ns) {
                val kk = 1 + (hash(k, 4) * 2f).toInt().coerceAtMost(1)
                hs[k] = amt * 0.15f * u * sin(TAU * (kk * sp * t + hash(k, 3)))
                xs[k] = bounds.left + (k + 0.5f) / ns * bw
                ys[k] = bounds.top + bh * (p("height") + (if (k and 1 == 1) 0.2f else 0f))
            }
            val aside = p("aside")
            WarpFn { x, y, o ->
                var dy = 0f
                for (k in 0 until ns) {
                    val ex = x - xs[k]; val ey = y - ys[k]
                    dy += hs[k] * exp(-(ex * ex + ey * ey) * inv)
                }
                o[1] = y + dy; o[0] = x + dy * aside
            }
        },
        clip = false,
    )
    fx(
        EffectType.SOFT_BODY_WOBBLE, "Soft body wobble", D, "A wobble that lags behind a bouncing center.",
        listOf(amount(def = 0.6f), f("lag", "Lag", 0f, 1f, 0.5f), speed("Bounces", 1, 6, 1),
            f("squash", "Squash", 0f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), warpTurn("Direction")),
        warpT {
            val hgt = amt * 0.25f * rad; val lag = p("lag") * 0.25f; val sq = amt * 0.12f * p("squash")
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy
                val rn = min(sqrt(dx * dx + dy * dy) / rad, 2f)
                val tau = t - lag * rn
                val lift = hgt * abs(sin(PIF * sp * tau))
                val sx = 1f + sq * cos(TAU * sp * tau)
                o[0] = cx + dx / sx; o[1] = y + lift
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.GUMMY_CORNERS, "Gummy stretch corners", D, "Corners stretch out like pulled gum, then snap back.",
        listOf(amount(def = 0.6f), size("Gum size", 0.4f), speed("Pulls", 1, 6, 1), ch("order", "Corners", 1, "Together", "In turn"),
            ch("corners", "Which corners", 0, "All", "Top", "Bottom", "Left", "Right", "Two opposite"), f("snap", "Lets go at", 0.2f, 0.9f, 0.7f)),
        warp {
            val bl = bounds.left; val bt = bounds.top; val br = bounds.right; val bb = bounds.bottom
            val bw = bounds.width().coerceAtLeast(1f); val bh = bounds.height().coerceAtLeast(1f)
            val sg = ((0.2f + 0.6f * p("size")) * min(bw, bh) * 0.5f).coerceAtLeast(2f); val inv = 1f / (sg * sg)
            val ll = amt * 0.35f * min(bw, bh); val turn = i("order") == 1; val which = i("corners"); val sn = p("snap")
            val dl = sqrt(bw * bw + bh * bh); val ux = bw / dl; val uy = bh / dl
            val e0 = d4Gum(fr(sp * t), sn) * ll * d4Corner(which, 0); val e1 = d4Gum(fr(sp * t + if (turn) 0.25f else 0f), sn) * ll * d4Corner(which, 1)
            val e2 = d4Gum(fr(sp * t + if (turn) 0.5f else 0f), sn) * ll * d4Corner(which, 2); val e3 = d4Gum(fr(sp * t + if (turn) 0.75f else 0f), sn) * ll * d4Corner(which, 3)
            WarpFn { x, y, o ->
                val w0 = exp(-((x - bl) * (x - bl) + (y - bt) * (y - bt)) * inv) * e0
                val w1 = exp(-((x - br) * (x - br) + (y - bt) * (y - bt)) * inv) * e1
                val w2 = exp(-((x - br) * (x - br) + (y - bb) * (y - bb)) * inv) * e2
                val w3 = exp(-((x - bl) * (x - bl) + (y - bb) * (y - bb)) * inv) * e3
                o[0] = x - ux * (-w0 + w1 + w2 - w3)
                o[1] = y - uy * (-w0 - w1 + w2 + w3)
            }
        },
        clip = false,
    )
    fx(
        EffectType.SCANLINE_SHEAR_BURST, "Scanline shear burst", D, "Brief bursts of horizontal shear on random line groups.",
        listOf(amount(def = 0.6f), size("Line group", 0.3f), speed("Bursts", 1, 8, 2), seed(),
            f("lines", "Lines hit", 0.05f, 1f, 0.4f), f("skew", "Slant", 0f, 4f, 1f, TrackHint.PLAIN, "×%.2f"), warpTurn("Angle")),
        warpT {
            val nb = sp.coerceAtLeast(1) * 3; val slot = step(nb); val fq = fr(t * nb)
            val env = sm(0f, 0.1f, fq) * (1f - sm(0.3f, 0.45f, fq))
            if (env <= 0.001f) return@warpT null
            val gh = ((0.03f + 0.2f * p("size")) * u).coerceAtLeast(2f); val top = bounds.top
            val a = amt * 0.2f * u * env; val hit = p("lines"); val skew = 1.2f * p("skew")
            WarpFn { x, y, o ->
                val gy = (y - top) / gh; val b = floor(gy)
                val bi = b.toInt()
                if (hash(bi, slot, 3) < hit) {
                    val dir = hash(bi, slot, 5) * 2f - 1f
                    o[0] = x + a * (dir + skew * (gy - b - 0.5f) * (if (dir < 0f) -1f else 1f))
                    o[3] = 0.12f * env * amt
                }
            }
        },
        clip = false,
    )
}

/** How far out ([nx], [ny]) is in the shape a square becomes: 1 = on its edge ([GOAL_LEN_AGSL] is the same). */
internal fun goalLen(nx: Float, ny: Float, to: Int): Float {
    val r = sqrt(nx * nx + ny * ny)
    if (to <= 0) return r
    if (to == 1) return abs(nx) + abs(ny)
    val a = atan2(nx, -ny)
    if (to == 5) return r / (0.75f + 0.25f * cos(5f * a))
    val n = when (to) { 2 -> 3f; 3 -> 6f; else -> 5f }
    val w = TAU / n; val h = w / 2f; val d = abs(a - w * floor(a / w + 0.5f))
    // from a corner: along the side to the next one, or to the notch of a star
    val ri = if (to == 4) 0.5f else cos(h)
    return r * (cos(d) * ri * sin(h) - sin(d) * (ri * cos(h) - 1f)) / (ri * sin(h))
}

/** [goalLen] in AGSL. */
internal const val GOAL_LEN_AGSL = """
float goalLen(float nx, float ny, float to) {
    float r = length(float2(nx, ny));
    if (to < 0.5) return r;
    if (to < 1.5) return abs(nx) + abs(ny);
    float a = atan(nx, -ny);
    if (to > 4.5) return r / (0.75 + 0.25 * cos(5.0 * a));
    float n = to < 2.5 ? 3.0 : (to < 3.5 ? 6.0 : 5.0);
    float w = T / n; float h = w / 2.0; float d = abs(a - w * floor(a / w + 0.5));
    float ri = to > 3.5 ? 0.5 : cos(h);
    return r * (cos(d) * ri * sin(h) - sin(d) * (ri * cos(h) - 1.0)) / (ri * sin(h));
}
"""
