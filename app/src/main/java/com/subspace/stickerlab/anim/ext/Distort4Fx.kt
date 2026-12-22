package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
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
internal fun Gx.d4Soft() = 0.5f + p("soft") * 0.04f * u

/** Base crop radius of this set's shape crops. */
internal fun Gx.d4Size() = rad * (0.4f + 0.8f * p("size"))

/** Signed distance (positive inside) of a rounded box of half sizes [hx],[hy] and corner radius [cr]. */
internal fun d4Box(dx: Float, dy: Float, hx: Float, hy: Float, cr: Float): Float {
    val qx = abs(dx) - hx + cr; val qy = abs(dy) - hy + cr
    val ox = max(qx, 0f); val oy = max(qy, 0f)
    return -(sqrt(ox * ox + oy * oy) + min(max(qx, qy), 0f) - cr)
}

/** Gummy corner envelope: slow stretch, then a snap with a damped wobble; 0 at q = 0 and 1. */
internal fun d4Gum(q: Float): Float =
    if (q < 0.7f) { val k = q / 0.7f; k * k } else { val s = (q - 0.7f) / 0.3f; (1f - s) * (1f - s) * cos(3f * PIF * s) }

/** Distort effects, set 4: shape crops (light & shape) and field / projection warps. */
internal fun GenReg.distort4Fx() {
    val L = ModGroup.LIGHT
    val D = ModGroup.DISTORT

    // ---- shape crops ----
    fx(
        ModType.SQUIRCLE_CROP, "Rounded square crop", L, "A rounded-square mask whose corner radius changes.",
        listOf(size("Size", 0.6f), f("corner", "Corner", 0f, 1f, 0.3f), speed("Morphs", 0, 6, 1), soft()),
        mask {
            val r = d4Size() * 0.9f; val s = d4Soft()
            val c0 = p("corner"); val e = if (sp == 0) 0f else pulse()
            val cr = r * (c0 + (1f - c0) * e)
            MaskFn { x, y -> sm(-s, s, d4Box(x - cx, y - cy, r, r, cr)) }
        },
        anchor = "Center",
    )
    fx(
        ModType.HEX_CROP, "Hex crop", L, "A hexagon-shaped frame that slowly rotates.",
        listOf(size("Size", 0.6f), speed("Turns", 0, 6, 1), soft()),
        mask {
            val r = d4Size(); val s = d4Soft(); val ap = r * 0.8660254f
            val a = -TAU / 6f * sp * t; val ca = cos(a); val sa = sin(a)
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val rx = abs(dx * ca - dy * sa); val ry = abs(dx * sa + dy * ca)
                sm(-s, s, ap - max(ry, rx * 0.8660254f + ry * 0.5f))
            }
        },
        anchor = "Center",
    )
    fx(
        ModType.BURST_CROP, "Comic burst crop", L, "A spiky speech-burst silhouette around the element.",
        listOf(size("Size", 0.6f), n("spikes", "Spikes", 6, 24, 12, TrackHint.PLAIN), speed("Boils", 0, 6, 1), soft()),
        mask {
            val r = d4Size(); val s = d4Soft(); val ns = i("spikes").coerceIn(3, 64)
            val st = if (sp == 0) 0 else step(sp * 4)
            val valley = r * 0.7f
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy; val d = sqrt(dx * dx + dy * dy)
                var a = atan2(dy, dx) / TAU; if (a < 0f) a += 1f
                val ks = a * ns; val k = floor(ks).toInt().coerceIn(0, ns - 1); val f = ks - k
                val k1 = if (k + 1 >= ns) 0 else k + 1
                val l0 = r * (0.85f + 0.35f * hash(k, 1 + st)); val l1 = r * (0.85f + 0.35f * hash(k1, 1 + st))
                val rr = if (f < 0.5f) l0 + (valley - l0) * f * 2f else valley + (l1 - valley) * (f - 0.5f) * 2f
                sm(-s, s, (rr - d) * 0.8f)
            }
        },
        anchor = "Center",
    )
    fx(
        ModType.TICKET_CROP, "Ticket crop", L, "Notches cut out at the sides like a ticket.",
        listOf(size("Size", 0.9f), f("notch", "Notch size", 0f, 1f, 0.4f), n("notches", "Notches / side", 1, 4, 1, TrackHint.PLAIN), soft(0.1f)),
        mask {
            val s = d4Soft(); val bcx = bounds.centerX(); val bcy = bounds.centerY()
            val hw = bounds.width() * 0.5f * (0.5f + 0.5f * p("size")); val hh = bounds.height() * 0.5f * (0.5f + 0.5f * p("size"))
            val nn = i("notches").coerceIn(1, 4)
            val nr = p("notch") * min(hw, hh) * 0.6f / nn.toFloat().pow(0.5f)
            val cr = 0.12f * min(hw, hh)
            MaskFn { x, y ->
                val dx = x - bcx; val dy = y - bcy
                var d = d4Box(dx, dy, hw, hh, cr)
                val ex = abs(dx) - hw
                for (k in 0 until nn) {
                    val ny = -hh + (k + 0.5f) * (2f * hh / nn)
                    val ey = dy - ny
                    d = min(d, sqrt(ex * ex + ey * ey) - nr)
                }
                sm(-s, s, d)
            }
        },
    )
    fx(
        ModType.BLOB_MORPH_CROP, "Blob morph crop", L, "A smooth blob outline that morphs through shapes.",
        listOf(size("Size", 0.6f), amount("Wobble", 0.5f), speed("Morphs", 0, 6, 1), soft()),
        mask {
            val r = d4Size(); val s = d4Soft(); val w = amt * 0.3f
            val a = TAU * sp * t
            val p1 = a + hash(1, 9) * TAU; val p2 = -a + hash(2, 9) * TAU; val p3 = 2f * a + hash(3, 9) * TAU
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy; val d = sqrt(dx * dx + dy * dy)
                val th = atan2(dy, dx)
                val rr = r * (1f + w * (0.5f * sin(2f * th + p1) + 0.3f * sin(3f * th + p2) + 0.2f * sin(5f * th + p3)))
                sm(-s, s, (rr - d) * 0.8f)
            }
        },
        anchor = "Center",
    )
    fx(
        ModType.APERTURE_CROP, "Lens aperture crop", L, "A polygonal aperture opening and closing.",
        listOf(size("Size", 0.6f), n("blades", "Blades", 5, 10, 6, TrackHint.PLAIN), speed("Opens", 0, 6, 1), soft()),
        mask {
            val s = d4Soft(); val nb = i("blades").coerceIn(3, 16)
            val open = 0.3f + 0.7f * (if (sp == 0) 1f else 0.5f + 0.5f * cos(TAU * sp * t))
            val rr = d4Size() * open; val sector = TAU / nb; val ap = rr * cos(PIF / nb)
            val rot = (1f - open) * 0.8f
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy; val d = sqrt(dx * dx + dy * dy)
                val a = atan2(dy, dx) - rot
                val q = a / sector; val ang = (q - floor(q) - 0.5f) * sector
                sm(-s, s, ap - d * cos(ang))
            }
        },
        anchor = "Center",
    )
    fx(
        ModType.KEYHOLE_SHADOW, "Keyhole shadow", L, "A keyhole of light on a black frame.",
        listOf(size("Size", 0.8f), f("outside", "Outside", 0f, 1f, 0f), speed("Drifts", 0, 4, 0), soft(0.3f)),
        mask {
            val sz = d4Size(); val s = d4Soft(); val dim = p("outside")
            val kx = cx + 0.25f * rad * sin(TAU * sp * t); val ky = cy + 0.1f * rad * sin(TAU * 2 * sp * t)
            val ccy = ky - 0.25f * sz; val cr = 0.36f * sz; val y0 = ky - 0.1f * sz; val y1 = ky + 0.6f * sz
            MaskFn { x, y ->
                val dx = x - kx; val ey = y - ccy
                val dc = cr - sqrt(dx * dx + ey * ey)
                val hw = sz * (0.14f + 0.2f * (y - y0) / (0.7f * sz))
                val dt = min(min(y - y0, y1 - y), (hw - abs(dx)) * 0.98f)
                dim + (1f - dim) * sm(-s, s, max(dc, dt))
            }
        },
        anchor = "Center",
    )

    // ---- warps ----
    fx(
        ModType.BARBER_TWIST, "Barber pole twist", D, "Diagonal stripes slide while the image stays curved.",
        listOf(amount(def = 0.6f), n("stripes", "Stripes", 2, 12, 5, TrackHint.PLAIN), speed("Slides", 0, 6, 1)),
        warp {
            val bw = bounds.width().coerceAtLeast(1f); val hw = bw * 0.5f; val bcx = bounds.centerX(); val top = bounds.top
            val nst = i("stripes").coerceAtLeast(1); val a = amt * 0.04f * u
            WarpFn { x, y, o ->
                val xn = (x - bcx) / hw
                if (abs(xn) < 1f) {
                    val uu = asin(xn) / (PIF * 0.5f)
                    o[0] = bcx + hw * (xn + amt * (uu - xn))
                    val ph = TAU * (nst * ((uu + 1f) * 0.5f + (y - top) / bw) - sp * t)
                    o[1] = y + a * sin(ph)
                    o[3] = amt * (0.12f * sin(ph) - 0.25f * xn * xn)
                }
            }
        },
        clip = false,
    )
    fx(
        ModType.GRAVITY_WELL, "Gravity well", D, "Pixels sink toward a moving mass.",
        listOf(amount(def = 0.6f), size("Well size", 0.4f), speed("Orbits", 0, 6, 1)),
        warp {
            val mx = cx + 0.35f * rad * cos(TAU * sp * t); val my = cy + 0.35f * rad * sin(TAU * sp * t)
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
        ModType.REPEL_FIELD, "Repel field", D, "A moving point pushes pixels away.",
        listOf(amount(def = 0.6f), size("Field size", 0.4f), speed("Loops", 0, 6, 1)),
        warp {
            val a = TAU * sp * t
            val mx = cx + 0.4f * rad * sin(a); val my = cy + 0.3f * rad * sin(2f * a)
            val rf = ((0.2f + 0.6f * p("size")) * rad).coerceAtLeast(2f); val pp = amt * 0.7f * rf
            WarpFn { x, y, o ->
                val dx = x - mx; val dy = y - my; val r = sqrt(dx * dx + dy * dy)
                val g = exp(-r * r / (rf * rf))
                val rs = r - pp * g
                if (rs <= 0f || r < 0.01f) o[2] = 0f
                else { o[0] = mx + dx * rs / r; o[1] = my + dy * rs / r; o[3] = 0.15f * amt * g }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.TUG_OF_WAR, "Tug of war", D, "Opposite sides pull in opposite directions.",
        listOf(amount(def = 0.6f), ch("axis", "Axis", 0, "Horizontal", "Vertical"), speed("Tugs", 0, 6, 1)),
        warp {
            val vert = i("axis") == 1
            val ca = if (vert) bounds.centerY() else bounds.centerX(); val cb = if (vert) bounds.centerX() else bounds.centerY()
            val ha = ((if (vert) bounds.height() else bounds.width()) * 0.5f).coerceAtLeast(1f)
            val lp = 0.5f + 0.5f * sin(TAU * sp * t); val rp = 0.5f + 0.5f * sin(TAU * sp * t + 2.2f)
            val dd = amt * 0.3f * ha; val thin = 0.3f * amt * (lp + rp) * 0.5f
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
        ModType.CINCH_WAIST, "Cinch waist", D, "A band pinches in the middle, bulging above and below.",
        listOf(amount(def = 0.6f), size("Band height", 0.3f), speed("Cinches", 0, 6, 1)),
        warp {
            val hb = ((0.15f + 0.6f * p("size")) * rad).coerceAtLeast(2f); val k = amt * 0.45f * pulse()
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
        ModType.VERTIGO_WARP, "Vertigo zoom warp", D, "Center stretches while edges compress, dolly-zoom style.",
        listOf(amount(def = 0.6f), speed("Zooms", 1, 6, 1)),
        warp {
            val r0 = rad * 1.3f; val k = (amt * 0.8f * sin(TAU * sp * t)).coerceIn(-0.6f, 0.9f)
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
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
        ModType.BREATHING_GRID, "Breathing grid warp", D, "A warped grid that inflates and deflates smoothly.",
        listOf(amount(def = 0.6f), size("Cell size", 0.5f), speed("Breaths", 0, 6, 1), b("alt", "Alternate cells", false)),
        warp {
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
        ModType.INSIDE_OUT, "Inside out", D, "The image inverts through its center point.",
        listOf(amount(def = 0.8f), size("Radius", 0.5f), speed("Flips", 0, 6, 1)),
        warp {
            val r0 = ((0.3f + 0.7f * p("size")) * rad).coerceAtLeast(2f); val e = amt * pulse()
            if (e <= 0.001f) return@warp null
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
                if (r < 0.5f) o[2] = 0f
                else {
                    val rs = (1f - e) * r + e * r0 * r0 / r
                    o[0] = cx + dx * rs / r; o[1] = cy + dy * rs / r
                    o[3] = -0.2f * e * exp(-r * r / (r0 * r0))
                    o[2] = 1f - min(1f, 2f * e) * sm(1.3f * r0, 2f * r0, r)
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.POLAR_SLIDE, "Polar slide", D, "Polar coordinates scroll, giving a spiral-like shift.",
        listOf(amount(def = 0.5f), size("Ring width", 0.3f), speed("Slides", 0, 6, 1)),
        warp {
            val lw = ((0.1f + 0.6f * p("size")) * rad).coerceAtLeast(2f); val a = amt * 0.6f
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
                val ph = TAU * (r / lw - sp * t)
                val th = a * sin(ph); val c = cos(th); val s = sin(th)
                o[0] = cx + dx * c - dy * s; o[1] = cy + dx * s + dy * c
                o[3] = 0.1f * amt * cos(ph)
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.TINY_PLANET_SPIN, "Tiny planet spin", D, "A tiny-planet projection that rotates.",
        listOf(amount("Projection", 1f), size("Planet size", 0.5f), speed("Spins", 0, 6, 1)),
        warp {
            val bw = bounds.width().coerceAtLeast(1f); val bh = bounds.height().coerceAtLeast(1f)
            val rp = ((0.6f + 0.8f * p("size")) * rad).coerceAtLeast(2f); val spin = sp * t
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
                var a = atan2(dy, dx) / TAU; if (a < 0f) a += 1f
                val uu = fr(a + spin)
                val px = bounds.left + uu * bw; val py = bounds.bottom - r / rp * bh
                o[0] = x + (px - x) * amt; o[1] = y + (py - y) * amt
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.SQUARE_CIRCLE_WARP, "Square to circle warp", D, "Morphs the frame from square to disc and back.",
        listOf(amount(def = 1f), speed("Morphs", 0, 6, 1)),
        warp {
            val hw = (bounds.width() * 0.5f).coerceAtLeast(1f); val hh = (bounds.height() * 0.5f).coerceAtLeast(1f)
            val e = amt * pulse()
            WarpFn { x, y, o ->
                val nx = (x - cx) / hw; val ny = (y - cy) / hh
                val m = max(abs(nx), abs(ny))
                if (m > 0.0001f) {
                    val l = sqrt(nx * nx + ny * ny)
                    val f = 1f + (l / m - 1f) * e
                    o[0] = cx + (x - cx) * f; o[1] = cy + (y - cy) * f
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.LIQUIFY_BRUSH, "Pixel liquify brush", D, "An invisible brush drags regions along a looping path.",
        listOf(amount(def = 0.6f), size("Brush size", 0.4f), speed("Loops", 1, 6, 1)),
        warp {
            val ax = 0.3f * bounds.width(); val ay = 0.25f * bounds.height()
            val rb = ((0.2f + 0.6f * p("size")) * rad).coerceAtLeast(2f); val dd = amt * 0.5f * rb
            val a0 = TAU * sp * t; val a1 = a0 - 0.5f
            val p0x = cx + ax * sin(a0); val p0y = cy + ay * sin(2f * a0)
            val p1x = cx + ax * sin(a1); val p1y = cy + ay * sin(2f * a1)
            var v0x = ax * cos(a0); var v0y = 2f * ay * cos(2f * a0)
            var v1x = ax * cos(a1); var v1y = 2f * ay * cos(2f * a1)
            val l0 = sqrt(v0x * v0x + v0y * v0y).coerceAtLeast(0.001f); v0x *= dd / l0; v0y *= dd / l0
            val l1 = sqrt(v1x * v1x + v1y * v1y).coerceAtLeast(0.001f); v1x *= 0.6f * dd / l1; v1y *= 0.6f * dd / l1
            val inv = 1f / (rb * rb)
            WarpFn { x, y, o ->
                val e0x = x - p0x; val e0y = y - p0y; val e1x = x - p1x; val e1y = y - p1y
                val f0 = exp(-(e0x * e0x + e0y * e0y) * inv); val f1 = exp(-(e1x * e1x + e1y * e1y) * inv)
                o[0] = x - v0x * f0 - v1x * f1; o[1] = y - v0y * f0 - v1y * f1
            }
        },
        clip = false,
    )
    fx(
        ModType.MARIONETTE_WARP, "Marionette strings", D, "Several anchor points pulled up and down independently.",
        listOf(amount(def = 0.6f), n("strings", "Strings", 2, 6, 4, TrackHint.PLAIN), speed("Pulls", 0, 6, 1), seed()),
        warp {
            val ns = i("strings").coerceIn(1, 6)
            val bw = bounds.width().coerceAtLeast(1f); val bh = bounds.height()
            val sg = (bw / ns * 0.8f).coerceAtLeast(2f); val inv = 1f / (sg * sg)
            val hs = FloatArray(ns); val xs = FloatArray(ns); val ys = FloatArray(ns)
            for (k in 0 until ns) {
                val kk = 1 + (hash(k, 4) * 2f).toInt().coerceAtMost(1)
                hs[k] = amt * 0.15f * u * sin(TAU * (kk * sp * t + hash(k, 3)))
                xs[k] = bounds.left + (k + 0.5f) / ns * bw
                ys[k] = bounds.top + bh * (0.3f + (if (k and 1 == 1) 0.2f else 0f))
            }
            WarpFn { x, y, o ->
                var dy = 0f
                for (k in 0 until ns) {
                    val ex = x - xs[k]; val ey = y - ys[k]
                    dy += hs[k] * exp(-(ex * ex + ey * ey) * inv)
                }
                o[1] = y + dy
            }
        },
        clip = false,
    )
    fx(
        ModType.SOFT_BODY_WOBBLE, "Soft body wobble", D, "A wobble that lags behind a bouncing center.",
        listOf(amount(def = 0.6f), f("lag", "Lag", 0f, 1f, 0.5f), speed("Bounces", 1, 6, 1)),
        warp {
            val hgt = amt * 0.25f * rad; val lag = p("lag") * 0.25f; val sq = amt * 0.12f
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
        ModType.GUMMY_CORNERS, "Gummy stretch corners", D, "Corners stretch out like pulled gum, then snap back.",
        listOf(amount(def = 0.6f), size("Gum size", 0.4f), speed("Pulls", 1, 6, 1), ch("order", "Corners", 1, "Together", "In turn")),
        warp {
            val bl = bounds.left; val bt = bounds.top; val br = bounds.right; val bb = bounds.bottom
            val bw = bounds.width().coerceAtLeast(1f); val bh = bounds.height().coerceAtLeast(1f)
            val sg = ((0.2f + 0.6f * p("size")) * min(bw, bh) * 0.5f).coerceAtLeast(2f); val inv = 1f / (sg * sg)
            val ll = amt * 0.35f * min(bw, bh); val turn = i("order") == 1
            val dl = sqrt(bw * bw + bh * bh); val ux = bw / dl; val uy = bh / dl
            val e0 = d4Gum(fr(sp * t)) * ll; val e1 = d4Gum(fr(sp * t + if (turn) 0.25f else 0f)) * ll
            val e2 = d4Gum(fr(sp * t + if (turn) 0.5f else 0f)) * ll; val e3 = d4Gum(fr(sp * t + if (turn) 0.75f else 0f)) * ll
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
        ModType.SCANLINE_SHEAR_BURST, "Scanline shear burst", D, "Brief bursts of horizontal shear on random line groups.",
        listOf(amount(def = 0.6f), size("Line group", 0.3f), speed("Bursts", 1, 8, 2), seed()),
        warp {
            val nb = sp.coerceAtLeast(1) * 3; val slot = step(nb); val fq = fr(t * nb)
            val env = sm(0f, 0.1f, fq) * (1f - sm(0.3f, 0.45f, fq))
            if (env <= 0.001f) return@warp null
            val gh = ((0.03f + 0.2f * p("size")) * u).coerceAtLeast(2f); val top = bounds.top
            val a = amt * 0.2f * u * env
            WarpFn { x, y, o ->
                val gy = (y - top) / gh; val b = floor(gy)
                val bi = b.toInt()
                if (hash(bi, slot, 3) < 0.4f) {
                    val dir = hash(bi, slot, 5) * 2f - 1f
                    o[0] = x + a * (dir + 1.2f * (gy - b - 0.5f) * (if (dir < 0f) -1f else 1f))
                    o[3] = 0.12f * env * amt
                }
            }
        },
        clip = false,
    )
}
