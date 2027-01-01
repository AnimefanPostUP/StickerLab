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
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Lens swap: (zoom, barrel k) of this frame, cycling wide → normal → tele → wide. Shared with the GPU port. */
fun d2LensSwap(g: Gx): FloatArray {
    val zs = floatArrayOf(0.75f, 1f, 1.6f); val ks = floatArrayOf(0.35f, 0f, -0.08f)
    val q = (if (g.sp == 0) 0f else g.fr(g.sp * g.t)) * 3f
    val seg = floor(q).toInt().coerceIn(0, 2); val nx = (seg + 1) % 3
    val hh = g.p("dwell").coerceIn(0f, 0.9f) * 0.5f
    val f = g.sm(hh, 1f - hh, q - seg)
    val z = zs[seg] + (zs[nx] - zs[seg]) * f; val k = ks[seg] + (ks[nx] - ks[seg]) * f
    return floatArrayOf(1f + g.amt * g.p("range") * (z - 1f), g.amt * k)
}

/** Whirlpool drain: how far the image is drained (0..1), slow in, quick refill. Shared with the GPU port. */
fun d2Drain(g: Gx): Float {
    val q = g.fr(g.sp * g.t)
    return if (q < 0.8f) g.sm(0f, 1f, q / 0.8f) else 1f - g.sm(0f, 1f, (q - 0.8f) / 0.2f)
}

/** Page curl: (dir x, dir y, half extent, curl radius, curl line, shadow, bounds centre x, y). Shared with the GPU port. */
fun d2Curl(g: Gx): FloatArray {
    val ar = Math.toRadians(g.p("angle").toDouble()).toFloat()
    val ux = cos(ar); val uy = sin(ar)
    val e = 0.5f * (g.bounds.width() * abs(ux) + g.bounds.height() * abs(uy))
    val r = ((0.05f + 0.4f * g.p("size")) * g.rad).coerceAtLeast(2f)
    val gone = g.fr(g.sp * g.t); val q = if (g.i("back") == 1) 1f - abs(2f * gone - 1f) else gone
    val l = e + r - q * (2f * e + PIF * r + 2f * r)
    val sk = g.amt * 0.35f * min(1f, (1f - q) * 8f)
    return floatArrayOf(ux, uy, e, r, l, sk, g.bounds.centerX(), g.bounds.centerY())
}

/** The phase (turns) of band [b] of [count] in the order picked: random, a wave, every other one. */
fun Gx.d2Phase(b: Int, count: Int): Float = when (i("order")) { 1 -> b / count.toFloat(); 2 -> (b and 1) * 0.5f; else -> hash(b, 11) }

/** Distort effects, set 2: lenses, projections, twirls and folds. */
fun GenReg.distort2Fx() {
    val D = EffectGroup.DISTORT

    fx(
        EffectType.WATER_REFLECT_RIPPLE, "Water reflection ripple", D, "A reflection below the element with ripples running through it.",
        listOf(amount(def = 0.5f), size("Reflection length", 0.6f), speed("Ripples", 0, 8, 2),
            ch("side", "Reflection", 0, "Below", "Above", "Left", "Right"), f("gap", "Gap", 0f, 0.3f, 0f, TrackHint.WIDTH), f("strength", "Reflection strength", 0f, 1f, 0.65f, TrackHint.OPACITY), f("wave", "Ripple width", 0.02f, 0.25f, 0.06f, TrackHint.WIDTH)),
        warpT({ when (i("side")) { 1 -> 180f; 2 -> 90f; 3 -> -90f; else -> 0f } }) {
            val wl = bounds.bottom; val bh = bounds.height().coerceAtLeast(1f)
            val len = ((0.2f + 0.8f * p("size")) * bh).coerceAtLeast(2f)
            val a = amt * 0.04f * u; val lam = (p("wave") * u).coerceAtLeast(2f)
            val gap = p("gap") * u; val st = p("strength")
            WarpFn { x, y, o ->
                val d = y - wl - gap
                if (d > 0f) {
                    if (d >= len) o[2] = 0f else {
                        val k = d / len
                        val ph = TAU * (d / lam - sp * t) + 0.8f * sin(x / (lam * 2.3f))
                        val r = a * (0.3f + k) * sin(ph)
                        o[0] = x + r; o[1] = wl - d + 0.4f * r * cos(ph)
                        o[2] = st * (1f - k)
                        o[3] = 0.1f * amt * cos(ph) - 0.08f
                    }
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.PINCH_ROAM, "Pinch roam", D, "A pinch that wanders around the anchor on a loop path.",
        listOf(amount(def = 0.6f), size("Pinch size", 0.4f), f("path", "Path size", 0f, 1f, 0.6f), speed("Loops", 1, 4, 1),
            warpShape("Pinch shape"), roam(1), warpShade()),
        warpT {
            val pr = p("path"); val at = TAU * sp * t; val route = i("route"); val shape = i("shape")
            val lx = cx + bounds.width() * 0.35f * pr * roamX(route, at); val ly = cy + bounds.height() * 0.3f * pr * roamY(route, at)
            val rr = ((0.15f + p("size") * 0.8f) * rad).coerceAtLeast(2f); val k = amt * 1.5f
            WarpFn { x, y, o ->
                val dx = x - lx; val dy = y - ly; val r2 = shapeSq(dx, dy, shape) / (rr * rr)
                if (r2 < 1f) {
                    val f = 1f - r2; val s = 1f + k * f * f
                    o[0] = lx + dx * s; o[1] = ly + dy * s
                    o[3] = -0.15f * amt * f
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.LENS_SWAP, "Lens swap", D, "Cycles between wide-angle, normal and telephoto geometry.",
        listOf(amount(def = 0.7f), f("dwell", "Hold each lens", 0f, 0.9f, 0.4f), speed("Cycles", 0, 4, 1),
            f("range", "Zoom range", 0f, 2f, 1f, TrackHint.PLAIN, "×%.2f"), warpShade("Dark corners")),
        warpT {
            val zk = d2LensSwap(this); val z = zk[0]; val k = zk[1]; val r0 = rad * 1.2f
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy
                val rn2 = (dx * dx + dy * dy) / (r0 * r0)
                val f = max(0.2f, 1f + k * rn2) / z
                o[0] = cx + dx * f; o[1] = cy + dy * f
                o[3] = -0.25f * max(0f, k) * rn2
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.ANAMORPHIC_SQUEEZE, "Anamorphic squeeze", D, "A horizontal squeeze that breathes in and out, bending the top and bottom edges.",
        listOf(amount(def = 0.5f), f("bend", "Edge bend", 0f, 1f, 0.3f), speed("Breaths", 0, 6, 1),
            warpTurn("Angle"), b("flip", "The other way round", false)),
        warpT {
            val k = pulse(); val flip = i("flip") == 1
            val sx = (1f + amt * 0.5f * k).let { if (flip) 1f / it else it }; val sy = (1f + amt * 0.08f * k).let { if (flip) 1f / it else it }
            val bend = p("bend") * 0.3f * amt * k
            WarpFn { x, y, o ->
                val dy = (y - cy) / rad
                o[0] = cx + (x - cx) * sx * (1f + bend * dy * dy)
                o[1] = cy + (y - cy) / sy
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.PANINI_PROJECT, "Panini projection", D, "Wide-angle panini projection: verticals stay straight while the sides bend in.",
        listOf(amount(def = 0.8f), f("dist", "Compression", 0f, 2f, 1f), size("Field of view", 0.5f), speed("Breaths", 0, 6, 1), warpTurn("Angle")),
        warpT {
            val m = amt * pulse(); val d = p("dist"); val fl = (0.35f + 1.2f * (1f - p("size"))) * rad
            WarpFn { x, y, o ->
                val xx = (x - cx) / fl; val yy = (y - cy) / fl
                val k = xx * xx / ((d + 1f) * (d + 1f))
                val dsc = max(0f, k * k * d * d - (k + 1f) * (k * d * d - 1f))
                val clon = ((-k * d + sqrt(dsc)) / (k + 1f)).coerceIn(-1f, 1f)
                val s = (d + 1f) / max(0.01f, d + clon)
                val lon = atan2(xx, s * clon)
                if (abs(lon) > 1.45f) o[2] = 1f - m else {
                    val sx = tan(lon); val sy = yy / s / cos(lon)
                    o[0] = x + (cx + sx * fl - x) * m; o[1] = y + (cy + sy * fl - y) * m
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.STEREO_PLANET, "Stereographic planet", D, "The element wrapped into a tiny planet around the anchor (or a tunnel).",
        listOf(amount(def = 1f), size("Planet size", 0.5f), b("inv", "Tunnel", false), speed("Spins", 0, 4, 1),
            ang("angle", "Turn", 0f), n("repeat", "Repeats around", 1, 6, 1, TrackHint.PLAIN), b("mirror", "Mirrored seam", false)),
        warp {
            val pr = ((0.3f + 0.9f * p("size")) * rad).coerceAtLeast(2f); val inv = p("inv") > 0.5f; val rot = sp * t; val a0 = p("angle") / 360f; val rep = i("repeat").coerceAtLeast(1); val mir = i("mirror") == 1
            val bw = bounds.width(); val bh = bounds.height()
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy
                val f0 = sqrt(dx * dx + dy * dy) / pr
                if (f0 > 1f) o[2] = 1f - amt else {
                    val a = atan2(dx, -dy) / TAU
                    var ux = fr((a + 0.5f + rot + a0) * rep); if (mir) ux = 1f - abs(2f * ux - 1f)
                    val v = if (inv) f0 else 1f - f0
                    val sx = (bounds.left + ux * bw).coerceIn(bounds.left + 0.5f, bounds.right - 0.5f)
                    val sy = (bounds.top + v * bh).coerceIn(bounds.top + 0.5f, bounds.bottom - 0.5f)
                    o[0] = x + (sx - x) * amt; o[1] = y + (sy - y) * amt
                    o[3] = 0.15f * amt * sm(0.85f, 1f, f0)
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.MIRRORBALL_WARP, "Mirror ball", D, "The element reflected on a turning disco ball of mirror tiles.",
        listOf(amount("Sparkle", 0.6f), size("Ball size", 0.5f), n("tiles", "Tiles", 6, 30, 14, TrackHint.PLAIN), speed("Turns", 0, 4, 1),
            warpTurn("Axis angle"), f("edge", "Tile joints", 0f, 1f, 0.35f)),
        warpT {
            val br = ((0.3f + 0.8f * p("size")) * rad).coerceAtLeast(2f); val nt = i("tiles").coerceAtLeast(2); val ts = PIF / nt
            val rot = TAU * sp * t; val span = max(bounds.width(), bounds.height()) * 0.5f; val n2 = 2 * nt; val tw = n; val joint = p("edge")
            WarpFn { x, y, o ->
                val nx = (x - cx) / br; val ny = (y - cy) / br; val r2 = nx * nx + ny * ny
                if (r2 < 1f) {
                    val nz = sqrt(1f - r2)
                    val lat = asin(ny.coerceIn(-1f, 1f)); val lon = atan2(nx, nz) + rot
                    val fa = lat / ts; val fo = lon / ts
                    val ia = floor(fa); val io = floor(fo)
                    val ql = (ia + 0.5f) * ts; val qo = (io + 0.5f) * ts - rot
                    val cq = cos(ql)
                    val fx = cq * sin(qo); val fy = sin(ql); val fz = cq * cos(qo)
                    o[0] = cx + 2f * fz * fx * span; o[1] = cy + 2f * fz * fy * span
                    val e = min(min(fa - ia, 1f - fa + ia), min(fo - io, 1f - fo + io))
                    val h = hash(ia.toInt(), Math.floorMod(io.toInt(), n2), 5)
                    var sk = max(0f, sin(TAU * (2f * tw * t + h)))
                    sk *= sk; sk *= sk; sk *= sk
                    o[3] = -joint * (1f - sm(0f, 0.08f, e)) + amt * 0.6f * sk + 0.15f * (nz - 0.5f)
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.DROPLET_LENS_GRID, "Droplet lens grid", D, "A grid of tiny water droplets, each showing the scene upside down.",
        listOf(amount(def = 0.6f), size("Drop size", 0.35f), speed("Wobbles", 0, 6, 1), seed(),
            ch("layout", "Layout", 0, "Grid", "Bricks"), ch("view", "Seen in the drops", 0, "Upside down", "Upright"), f("fill", "Drops fill the grid", 0.4f, 1.1f, 1f, TrackHint.WIDTH, "×%.2f"), warpShade()),
        warpT {
            val s = ((0.08f + 0.3f * p("size")) * u).coerceAtLeast(4f); val zoom = 1f + 3f * amt
            val zm = if (i("view") == 1) -1f / zoom else zoom; val bricks = i("layout") == 1; val fill = p("fill")
            val l = bounds.left; val tp = bounds.top
            WarpFn { x, y, o ->
                val iy = floor((y - tp) / s); val sh = if (bricks && (iy.toInt() and 1) == 1) 0.5f else 0f; val ix = floor((x - l) / s - sh)
                val ccx = l + (ix + 0.5f + sh) * s; val ccy = tp + (iy + 0.5f) * s
                val h = hash(ix.toInt(), iy.toInt(), 3)
                val rr = s * 0.45f * fill * (0.85f + 0.15f * sin(TAU * (sp * t + h)))
                val dx = x - ccx; val dy = y - ccy; val q2 = (dx * dx + dy * dy) / (rr * rr)
                if (q2 < 1f && ccx > bounds.left && ccx < bounds.right && ccy > bounds.top && ccy < bounds.bottom) {
                    o[0] = ccx - dx * zm; o[1] = ccy - dy * zm
                    val hx = dx / rr + 0.4f; val hy = dy / rr + 0.4f
                    o[3] = -0.3f * q2 * q2 + 0.4f * exp(-(hx * hx + hy * hy) * 25f)
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.PEEPHOLE_FISH, "Peephole", D, "Extreme door-viewer fisheye with a dark rim, drifting slightly.",
        listOf(amount(def = 0.7f), size("Hole size", 0.6f), speed("Drift", 0, 4, 1),
            warpShape("Hole shape"), f("drift", "Drift size", 0f, 5f, 1f, TrackHint.PLAIN, "×%.2f"), warpShade("Dark rim")),
        warpT {
            val hr = ((0.4f + 0.8f * p("size")) * rad).coerceAtLeast(2f)
            val far = p("drift"); val shape = i("shape")
            val px = cx + 0.08f * hr * far * cos(TAU * sp * t); val py = cy + 0.08f * hr * far * sin(TAU * sp * t)
            val phi = 0.3f + 1.05f * amt; val tp = tan(phi); val rs = hr * (1f + 1.6f * amt)
            WarpFn { x, y, o ->
                val dx = x - px; val dy = y - py; val r = shapeLen(dx, dy, shape); val rn = r / hr
                if (rn < 1f) {
                    if (r > 0.01f) { val sr = rs * tan(rn * phi) / tp; o[0] = px + dx * sr / r; o[1] = py + dy * sr / r }
                    o[3] = -0.8f * amt * sm(0.7f, 1f, rn)
                } else o[3] = -0.85f * amt
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.WATER_GLASS_BEND, "Water glass", D, "Seen through a glass of water: flipped and magnified below the sloshing water line.",
        listOf(amount(def = 0.8f), size("Glass width", 0.45f), f("level", "Water level", 0f, 1f, 0.35f).down(), speed("Sloshes", 0, 6, 1),
            f("slosh", "Slosh height", 0f, 4f, 1f, TrackHint.PLAIN, "×%.2f"), warpTurn("Glass tilt"), warpShade()),
        warpT {
            val gw = ((0.15f + 0.7f * p("size")) * rad).coerceAtLeast(2f)
            val wl0 = bounds.top + p("level") * bounds.height(); val sl = 0.04f * u * p("slosh") * sin(TAU * sp * t)
            val lam = (0.08f * u).coerceAtLeast(2f); val wm = 0.012f * u + 1f
            WarpFn { x, y, o ->
                val dx = x - cx; val nx = dx / gw
                if (abs(nx) < 1f) {
                    val wl = wl0 + sl * nx; val e = nx * nx; val e4 = e * e * e * e
                    val hg = (nx + 0.55f) / 0.1f; val hl = exp(-hg * hg)
                    if (y > wl) {
                        val xs = cx - dx * (0.6f + 0.6f * e)
                        val dm = (y - wl) / wm
                        o[0] = x + (xs - x) * amt
                        o[1] = y + 0.01f * u * amt * sin(TAU * ((y - wl) / lam - sp * t))
                        o[3] = -0.3f * e4 + 0.25f * hl - 0.05f + 0.3f * exp(-dm * dm)
                    } else {
                        o[0] = x - dx * 0.08f * e * amt
                        o[3] = -0.15f * e4 + 0.2f * hl
                    }
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.PRISM_SPLIT_SHIFT, "Prism split", D, "The element repeated through a faceted prism, the copies turning together.",
        listOf(amount(def = 0.6f), n("facets", "Facets", 3, 8, 5, TrackHint.PLAIN), size("Center facet", 0.3f), speed("Turns", 0, 4, 1),
            ang("angle", "Angle", 0f), f("breath", "Copies breathe", 0f, 1f, 0.25f), warpShade("Edge light")),
        warpT {
            val nf = i("facets").coerceAtLeast(2); val rc = p("size") * rad * 0.8f; val rt = sp * t / nf + p("angle") / 360f; val br = p("breath")
            val dd = amt * 0.3f * rad * ((1f - br) + br * sin(TAU * sp * t)); val ew = 0.012f * u + 1f
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
                if (r > rc) {
                    val a0 = fr(atan2(dy, dx) / TAU - rt)
                    val fi = a0 * nf; val idx = floor(fi); val e = fi - idx
                    val da = TAU * ((idx + 0.5f) / nf + rt)
                    o[0] = x - dd * cos(da); o[1] = y - dd * sin(da)
                    val ed = min(e, 1f - e) * TAU / nf * r
                    o[3] = 0.3f * amt * (1f - sm(0f, ew, ed)) + 0.06f * amt * cos(da)
                }
                if (rc > 0f) o[3] += 0.3f * amt * (1f - sm(0f, ew, abs(r - rc)))
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.CYL_LENS_SLIDE, "Cylinder lens slide", D, "A vertical glass bar sliding across and magnifying what is under it.",
        listOf(amount(def = 0.6f), size("Bar width", 0.3f), speed("Passes", 0, 4, 1),
            n("bars", "Bars", 1, 5, 1, TrackHint.PLAIN), warpTurn("Direction"), warpShade()),
        warpT {
            val bwid = ((0.08f + 0.5f * p("size")) * rad).coerceAtLeast(2f)
            val q = if (sp == 0) 0.5f else fr(sp * t)
            val nb = i("bars").coerceIn(1, 5); val start = bounds.left - bwid; val way = bounds.width() + 2f * bwid; val k = amt * 1.5f
            WarpFn { x, y, o ->
                for (j in 0 until nb) {
                    val bx = start + (if (j == 0) q else fr(q + j / nb.toFloat())) * way; val dx = x - bx; val nx = dx / bwid
                    if (abs(nx) >= 1f) continue
                    val c = sqrt(1f - nx * nx)
                    o[0] = bx + dx / (1f + k * c)
                    val hg = (nx + 0.4f) / 0.15f
                    o[3] = 0.25f * amt * exp(-hg * hg) - 0.2f * amt * (1f - c)
                    break
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.KALEIDO_ZOOM, "Kaleido zoom", D, "A mirrored kaleidoscope that zooms endlessly inward.",
        listOf(amount("Zoom depth", 0.5f), n("mirrors", "Mirrors", 2, 12, 6, TrackHint.PLAIN), speed("Zooms", 0, 4, 1),
            ch("dir", "Direction", 0, "In", "Out"), n("turns", "Turns / zoom", -4, 4, 1), ang("angle", "Turn", 0f)),
        warp {
            val seg = PIF / i("mirrors").coerceAtLeast(1); val lz = ln(1.5f + 4f * amt); val r0 = 0.18f * rad; val q = sp * t; val kr = 1.15f * rad
            val way = if (i("dir") == 1) -1f else 1f; val tn = i("turns"); val a0 = Math.toRadians(p("angle").toDouble()).toFloat()
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = max(0.5f, sqrt(dx * dx + dy * dy))
                var a = atan2(dy, dx) + PIF * 0.5f - a0
                val p2 = 2f * seg; a -= floor(a / p2) * p2; if (a > seg) a = p2 - a
                val lf = fr(ln(r / r0) / lz - q * way)
                val rs = r0 * exp(lf * lz)
                val sa = a - seg * 0.5f - PIF * 0.5f + TAU * q * tn
                o[0] = cx + cos(sa) * rs; o[1] = cy + sin(sa) * rs
                o[3] = -0.2f * (1f - sm(0f, 0.12f, lf))
                o[2] = 1f - sm(kr * 0.85f, kr, r)
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.DOUBLE_TWIRL, "Double twirl", D, "Two vortices side by side, swirling in opposite directions.",
        listOf(amount(def = 0.6f), size("Vortex size", 0.45f), ang("angle", "Axis", 0f), speed("Swirls", 1, 6, 1),
            f("apart", "Distance apart", 0f, 1.5f, 0.5f), ch("way", "Swirl", 0, "Opposite ways", "The same way")),
        warp {
            val ar = Math.toRadians(p("angle").toDouble()).toFloat(); val ex = cos(ar) * p("apart") * rad; val ey = sin(ar) * p("apart") * rad
            val ax = cx + ex; val ay = cy + ey; val bx = cx - ex; val by = cy - ey
            val vr = ((0.25f + 0.8f * p("size")) * rad).coerceAtLeast(2f); val th = amt * 3f * sin(TAU * sp * t); val th2 = if (i("way") == 1) th else -th
            WarpFn { x, y, o ->
                var px = x; var py = y
                val d1x = px - ax; val d1y = py - ay; val r1 = sqrt(d1x * d1x + d1y * d1y) / vr
                if (r1 < 1f) {
                    val a = th * (1f - r1) * (1f - r1); val c = cos(a); val s = sin(a)
                    px = ax + d1x * c - d1y * s; py = ay + d1x * s + d1y * c
                }
                val d2x = px - bx; val d2y = py - by; val r2 = sqrt(d2x * d2x + d2y * d2y) / vr
                if (r2 < 1f) {
                    val a = th2 * (1f - r2) * (1f - r2); val c = cos(a); val s = sin(a)
                    px = bx + d2x * c - d2y * s; py = by + d2x * s + d2y * c
                }
                o[0] = px; o[1] = py
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.SPIRAL_ZOOM_OUT, "Spiral zoom", D, "A spiral twist with a zoom that swells out from the center.",
        listOf(amount(def = 0.6f), size("Reach", 0.5f), speed("Spirals", 1, 6, 1),
            f("twist", "Twist", -3f, 3f, 1f, TrackHint.ANGLE, "×%.2f"), f("zoom", "Zoom", -0.5f, 3f, 1f, TrackHint.WIDTH, "×%.2f")),
        warp {
            val k = pulse(); val sr = ((0.3f + 1.2f * p("size")) * rad).coerceAtLeast(2f)
            val th = k * amt * PIF * 1.5f * p("twist"); val zs = k * amt * 1.5f * p("zoom")
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val f = exp(-sqrt(dx * dx + dy * dy) / sr)
                val a = -th * f; val s = 1f + zs * f; val c = cos(a); val sn = sin(a)
                o[0] = cx + (dx * c - dy * sn) / s; o[1] = cy + (dx * sn + dy * c) / s
                o[3] = 0.1f * k * amt * f
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.WHIRLPOOL_DRAIN, "Whirlpool drain", D, "The element swirls down into a drain at the center, then refills.",
        listOf(amount("Swirl", 0.6f), size("Pool size", 0.6f), speed("Drains", 1, 4, 1),
            b("flip", "Swirl the other way", false), f("hole", "Drain size", 0f, 1.5f, 0.6f, TrackHint.WIDTH), warpShade()),
        warpT {
            val k = d2Drain(this); val pr = ((0.4f + p("size")) * rad).coerceAtLeast(2f)
            val sw = amt * 8f * k * (if (i("flip") == 1) -1f else 1f); val sc = 1f + 4f * k; val hole = k * p("hole") * pr
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy); val rn = r / pr
                val a = sw * 0.25f / (rn + 0.25f); val c = cos(a); val sn = sin(a)
                o[0] = cx + (dx * c - dy * sn) * sc; o[1] = cy + (dx * sn + dy * c) * sc
                if (k > 0f) o[2] = sm(hole * 0.5f, hole + 1f, r)
                o[3] = -0.45f * k * exp(-rn * 2f)
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.TORNADO_COLUMN, "Tornado column", D, "A tall spinning column of twist rising up through the element.",
        listOf(amount(def = 0.7f), size("Width", 0.35f), speed("Rises", 1, 6, 1),
            f("taper", "Narrower at the bottom", -0.9f, 0.9f, 0.6f), warpTurn("Angle"), warpShade()),
        warpT {
            val w0 = ((0.1f + 0.6f * p("size")) * rad).coerceAtLeast(2f); val bh = bounds.height().coerceAtLeast(1f)
            val lam = (0.5f * bh).coerceAtLeast(2f); val rot = TAU * sp * t; val top = bounds.top; val taper = p("taper")
            WarpFn { x, y, o ->
                val yn = ((y - top) / bh).coerceIn(0f, 1f)
                val cw = w0 * (1f - taper * yn)
                val ph = TAU * ((y - top) / lam + sp * t)
                val cc = cx + 0.25f * w0 * amt * sin(TAU * ((y - top) / (lam * 1.7f) + sp * t))
                val dx = x - cc; val nx = dx / cw
                if (abs(nx) < 1f) {
                    val a = asin(nx) + rot + amt * 3f * sin(ph)
                    val sx = cc + cw * sin(a)
                    val e = sm(0.75f, 1f, abs(nx))
                    o[0] = sx + (x - sx) * e
                    o[3] = (-0.3f * (1f - sqrt(1f - nx * nx)) + 0.12f * amt * cos(a)) * (1f - e)
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.TWIST_BANDS, "Twist bands", D, "Horizontal bands each twisting around the vertical axis by their own amount.",
        listOf(amount(def = 0.6f), n("bands", "Bands", 2, 16, 6, TrackHint.PLAIN), speed("Twists", 1, 6, 1), seed(),
            ch("order", "Order", 0, "Random", "Wave", "Every other one"), warpTurn("Angle"), warpShade()),
        warpT {
            val bh = bounds.height().coerceAtLeast(1f); val nb = i("bands").coerceAtLeast(1)
            WarpFn { x, y, o ->
                val bf = ((y - bounds.top) / bh).coerceIn(0f, 0.9999f) * nb; val b = floor(bf); val fb = bf - b
                val th = amt * 1.4f * sin(TAU * (sp * t + d2Phase(b.toInt(), nb)))
                var c = cos(th)
                if (abs(c) < 0.15f) c = if (c < 0f) -0.15f else 0.15f
                o[0] = cx + (x - cx) / c
                o[3] = 0.3f * (abs(c) - 1f) * amt + (if (c < 0f) -0.12f else 0f) - 0.15f * amt * (1f - sm(0f, 0.08f, min(fb, 1f - fb)))
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.PAGE_CURL_LOOP, "Page curl loop", D, "A page curl rolls across again and again, revealing the same page beneath.",
        listOf(amount("Shadow", 0.6f), size("Curl radius", 0.3f), ang("angle", "Direction", 0f), speed("Pages", 1, 4, 1),
            b("back", "Rolls back again", false), f("paper", "Back of the page", -0.6f, 0.6f, 0.1f, TrackHint.EXPOSURE)),
        warp {
            val c = d2Curl(this)
            val ux = c[0]; val uy = c[1]; val ext = c[2]; val cr = c[3]; val l = c[4]; val sk = c[5]; val bcx = c[6]; val bcy = c[7]; val paper = p("paper")
            WarpFn { x, y, o ->
                val pp = (x - bcx) * ux + (y - bcy) * uy
                val d = pp - l
                if (d >= 0f) {
                    if (d <= cr) {
                        val th = asin((d / cr).coerceIn(0f, 1f))
                        val sb = l + (PIF - th) * cr; val sf = l + th * cr
                        if (sb <= ext) {
                            o[0] = x + (sb - pp) * ux; o[1] = y + (sb - pp) * uy
                            o[3] = paper - 0.25f * amt * cos(th)
                        } else if (sf <= ext) {
                            o[0] = x + (sf - pp) * ux; o[1] = y + (sf - pp) * uy
                            o[3] = -0.25f * amt * sin(th)
                        } else o[3] = -sk
                    } else o[3] = -sk * exp(-(d - cr) / cr)
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.CYL_ROLL, "Cylinder roll", D, "The element wrapped around a turning cylinder, repeating as it rolls.",
        listOf(amount("Shading", 0.6f), size("Radius", 0.5f), speed("Rolls", 0, 4, 1),
            warpTurn("Direction"), f("shine", "Highlight at", -1f, 1f, -0.45f)),
        warpT {
            val bw = bounds.width().coerceAtLeast(1f); val cr = ((0.25f + 0.75f * p("size")) * bw * 0.5f).coerceAtLeast(2f)
            val off = sp * t * bw; val l = bounds.left; val hl = p("shine")
            WarpFn { x, y, o ->
                val nx = (x - cx) / cr
                if (abs(nx) >= 1f) o[2] = 0f else {
                    val a = asin(nx)
                    val sx = l + fr((a * cr + bw * 0.5f + off) / bw) * bw
                    o[0] = sx.coerceIn(l + 0.5f, bounds.right - 0.5f)
                    val c = sqrt(1f - nx * nx); val hg = (nx - hl) / 0.2f
                    o[3] = amt * (0.4f * (c - 1f) + 0.25f * exp(-hg * hg))
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.ORIGAMI_CREASE, "Origami crease", D, "Sharp creases cut the element into triangles that shift and catch the light.",
        listOf(amount(def = 0.5f), size("Fold size", 0.4f), speed("Shifts", 1, 6, 1), seed(),
            ch("cut", "Creases", 0, "Triangles", "Slanted triangles", "Squares"), warpTurn("Angle"), warpShade()),
        warpT {
            val s = ((0.15f + 0.6f * p("size")) * rad).coerceAtLeast(4f); val dd = amt * 0.25f * s
            val l = bounds.left; val tp = bounds.top; val ew = 0.01f * u + 1f; val cut = i("cut")
            WarpFn { x, y, o ->
                val gx = (x - l) / s; val gy = (y - tp) / s
                val ix = floor(gx); val iy = floor(gy); val fx = gx - ix; val fy = gy - iy
                val ev = cut == 1 || ((ix.toInt() + iy.toInt()) and 1) == 0
                val tri = if (cut == 2) 0 else if (ev) (if (fx > fy) 1 else 0) else (if (fx + fy > 1f) 1 else 0)
                val h = hash(ix.toInt(), iy.toInt(), 20 + tri)
                val da = TAU * hash(ix.toInt(), iy.toInt(), 30 + tri)
                val sw = sin(TAU * (sp * t + h))
                o[0] = x + dd * sw * cos(da); o[1] = y + dd * sw * sin(da)
                val dg = if (cut == 2) 1f else (if (ev) abs(fx - fy) else abs(fx + fy - 1f)) * 0.70710677f
                val bd = min(min(fx, 1f - fx), min(fy, 1f - fy))
                o[3] = 0.15f * amt * sw * cos(da - 0.8f) - 0.25f * amt * (1f - sm(0f, ew, min(dg, bd) * s))
            }
        },
        clip = false,
    )
    fx(
        EffectType.CUBE_CORNER, "Cube corner fold", D, "The element bent around the corner of a cube, its two faces turning in perspective.",
        listOf(amount(def = 0.6f), size("Perspective", 0.5f), speed("Turns", 0, 6, 1),
            b("inner", "Inside corner", false), warpTurn("Angle"), warpShade()),
        warpT {
            val phi = amt * (if (sp == 0) 1f else 0.7f + 0.3f * sin(TAU * sp * t))
            val cp = cos(phi); val sp2 = if (i("inner") == 1) -sin(phi) else sin(phi); val fl = (0.8f + 2.5f * (1f - p("size"))) * rad; val cw = 0.01f * u + 1f
            WarpFn { x, y, o ->
                val xx = x - cx; val ax = abs(xx)
                val den = fl * cp - ax * sp2
                if (den <= 0.01f * fl) o[2] = 0f else {
                    val sxa = ax * fl / den
                    val pf = (fl + sxa * sp2) / fl
                    o[0] = cx + (if (xx < 0f) -sxa else sxa); o[1] = cy + (y - cy) * pf
                    val cg = ax / cw
                    o[3] = (if (xx < 0f) -0.18f else 0.08f) * sp2 + 0.2f * sp2 * exp(-cg * cg)
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.FAN_FOLD, "Fan fold", D, "Radial pleats like a paper fan, folding and gathering around a pivot.",
        listOf(amount(def = 0.6f), n("pleats", "Pleats", 4, 32, 12, TrackHint.PLAIN), speed("Folds", 0, 6, 1), warpTurn("Direction"), warpShade()),
        warpT {
            val pv = anchorAt(0.5f, 0.95f); val px = pv.x; val py = pv.y
            val pa = PIF / i("pleats").coerceAtLeast(1); val cl = pulse()
            val gather = 1f + 0.5f * amt * cl; val lk = 0.4f + 0.6f * cl; val amp = amt * 0.15f * pa * lk
            WarpFn { x, y, o ->
                val dx = x - px; val dy = y - py; val r = sqrt(dx * dx + dy * dy)
                var rel = atan2(dy, dx) + PIF * 0.5f
                rel -= TAU * floor((rel + PIF) / TAU)
                val wv = TAU * rel / pa
                val sa = rel * gather - amp * sin(wv) - PIF * 0.5f
                o[0] = px + cos(sa) * r; o[1] = py + sin(sa) * r
                o[3] = 0.25f * amt * cos(wv) * lk
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.CURTAIN_PLEATS, "Curtain pleats", D, "Vertical drapes with soft shading, the hem swaying gently.",
        listOf(amount(def = 0.5f), n("pleats", "Pleats", 2, 20, 7, TrackHint.PLAIN), speed("Sways", 0, 6, 1),
            f("sway", "Hem sway", 0f, 4f, 1f, TrackHint.PLAIN, "×%.2f"), warpTurn("Angle"), warpShade()),
        warpT {
            val bw = bounds.width().coerceAtLeast(1f); val bh = bounds.height().coerceAtLeast(1f)
            val np = i("pleats").coerceAtLeast(1).toFloat(); val sw = amt * 0.15f * p("sway") * sin(TAU * sp * t)
            WarpFn { x, y, o ->
                val xn = (x - bounds.left) / bw; val yn = ((y - bounds.top) / bh).coerceIn(0f, 1f)
                val ph = TAU * (xn * np + sw * yn * yn)
                o[0] = x - amt * 0.3f * bw / np / TAU * sin(ph) - sw * yn * yn * bw * 0.25f
                o[1] = y - amt * 0.02f * u * yn * cos(ph)
                o[3] = 0.28f * amt * cos(ph) - 0.05f * amt
            }
        },
        clip = false,
    )
    fx(
        EffectType.SPHERE_SLIDE, "Sphere slide", D, "The element wrapped on a sphere, sliding across its surface.",
        listOf(amount("Shading", 0.6f), size("Sphere size", 0.6f), ang("angle", "Tilt", 0f), speed("Slides", 0, 4, 1),
            n("repeat", "Repeats around", 1, 4, 1, TrackHint.PLAIN), b("mirror", "Mirrored seam", false)),
        warp {
            val sr = ((0.3f + 0.8f * p("size")) * rad).coerceAtLeast(2f)
            val ar = Math.toRadians(p("angle").toDouble()).toFloat(); val ca = cos(ar); val sa = sin(ar)
            val off = sp * t; val rep = i("repeat").coerceAtLeast(1); val mir = i("mirror") == 1; val bw = bounds.width(); val bh = bounds.height()
            WarpFn { x, y, o ->
                val ux = (x - cx) / sr; val uy = (y - cy) / sr
                val nx = ux * ca + uy * sa; val ny = -ux * sa + uy * ca
                val r2 = nx * nx + ny * ny
                if (r2 >= 1f) o[2] = 0f else {
                    val nz = sqrt(1f - r2)
                    val lat = asin(ny.coerceIn(-1f, 1f)); val lon = atan2(nx, nz)
                    var su = fr((lon / PIF + 0.5f) * rep + off); if (mir) su = 1f - abs(2f * su - 1f)
                    val sv = lat / PIF + 0.5f
                    o[0] = (bounds.left + su * bw).coerceIn(bounds.left + 0.5f, bounds.right - 0.5f)
                    o[1] = (bounds.top + sv * bh).coerceIn(bounds.top + 0.5f, bounds.bottom - 0.5f)
                    val hx = nx + 0.35f; val hy = ny + 0.35f
                    o[3] = amt * (0.45f * (nz - 1f) + 0.35f * exp(-(hx * hx + hy * hy) * 12f))
                }
            }
        },
        anchor = "Center", clip = false,
    )
}
