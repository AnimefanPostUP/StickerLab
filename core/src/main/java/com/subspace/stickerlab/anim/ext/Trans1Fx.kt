package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** 0 outside, 1 inside; [d] = signed distance in px (positive inside), [s] = soft width. */
private fun Gx.tEdge(d: Float, s: Float) = sm(-s, s, d)

/** Packs the hex cell (pointy top, circumradius [cs]) under (px,py): axial q and r. */
private fun hexCell(px: Float, py: Float, cs: Float): Int {
    val qf = (0.57735026f * px - py / 3f) / cs
    val rf = (2f / 3f * py) / cs
    val sf = -qf - rf
    var rq = Math.round(qf).toFloat(); var rr = Math.round(rf).toFloat(); val rs = Math.round(sf).toFloat()
    val dq = abs(rq - qf); val dr = abs(rr - rf); val ds = abs(rs - sf)
    if (dq > dr && dq > ds) rq = -rr - rs else if (dr > ds) rr = -rq - rs
    return ((rq.toInt() + 32768) shl 16) or (rr.toInt() + 32768)
}

private fun hexQ(c: Int) = (c ushr 16) - 32768
private fun hexR(c: Int) = (c and 0xFFFF) - 32768

fun GenReg.trans1Fx() {
    val T = EffectGroup.TRANSITION

    // 1 ----------------------------------------------------------------
    fx(
        EffectType.TRIANGLE_WIPE, "Triangle wipe", T, "A field of triangles grows until the element is fully shown.",
        reveal(size("Triangle size", 0.35f), seed(), soft(), order(), turned(), wayShapes()),
        viewWipe { f, s ->
            val cs = (0.05f + p("size") * 0.25f) * u
            val order = i("order")
            // inside out, the lines between the full triangles would stay until the last moment, then go at once
            val seam = if (revAs != null) s else 0f
            MaskFn { x, y ->
                val gx = (x - cx) / cs; val gy = (y - cy) / cs
                val ix = floor(gx); val iy = floor(gy)
                var lx = gx - ix; var ly = gy - iy
                val up = lx + ly < 1f
                if (!up) { lx = 1f - lx; ly = 1f - ly }
                val id = ix.toInt(); val jd = iy.toInt() * 2 + (if (up) 0 else 1)
                val q = cl((f - (if (order == 0) hash(id, jd) else startAt(order, cx + (ix + 0.5f) * cs, cy + (iy + 0.5f) * cs)) * 0.6f) / 0.4f)
                val bary = min(lx, min(ly, 1f - lx - ly)) * 3f
                tEdge((bary - (1f - q) * 1.05f) * cs * 0.3f + seam * q, s)
            }
        },
    )

    // 2 ----------------------------------------------------------------
    fx(
        EffectType.HEX_BLOOM_WIPE, "Hexagon bloom wipe", T, "Hexagons open from the center outward.",
        reveal(size("Hexagon size", 0.35f), soft(), ch("order", "Order", 0, "From the center", "Left to right", "Random", "Top to bottom"), wide(), wayShapes()),
        viewWipe { f, s ->
            val cs = (0.06f + p("size") * 0.25f) * u
            val far = rad * 2.2f; val order = i("order")
            MaskFn { x, y ->
                val dx0 = x - cx; val dy0 = y - cy
                val c = hexCell(dx0, dy0, cs)
                val qi = hexQ(c); val ri = hexR(c)
                val hx = cs * 1.7320508f * (qi + ri * 0.5f); val hy = cs * 1.5f * ri
                val dx = abs(dx0 - hx); val dy = abs(dy0 - hy)
                val norm = max(dx, dx * 0.5f + dy * 0.8660254f) / (cs * 0.8660254f)
                val delay = when (order) {
                    0 -> cl(sqrt(hx * hx + hy * hy) / far)
                    2 -> hash(qi, ri)
                    else -> startAt(order, cx + hx, cy + hy)
                }
                val q = cl(f * 1.6f - delay * 0.6f)
                tEdge((q * 1.05f - norm) * cs * 0.8f, s)
            }
        },
        anchor = "Center",
    )

    // 3 ----------------------------------------------------------------
    fx(
        EffectType.PLUS_WIPE, "Plus sign wipe", T, "Plus-shaped holes widen into the whole picture.",
        reveal(size("Plus size", 0.3f), soft(), order("All together"), turned(), wayShapes()),
        viewWipe { f, s ->
            val cs = (0.06f + p("size") * 0.3f) * u
            val w = f * 0.52f; val order = i("order")
            MaskFn { x, y ->
                val lx = abs(fr((x - cx) / cs) - 0.5f); val ly = abs(fr((y - cy) / cs) - 0.5f)
                val ww = if (order == 0) w else cl(f * 1.6f - startAt(order, cx + (floor((x - cx) / cs) + 0.5f) * cs, cy + (floor((y - cy) / cs) + 0.5f) * cs) * 0.6f) * 0.52f
                tEdge((ww - min(lx, ly)) * cs, s)
            }
        },
    )

    // 4 ----------------------------------------------------------------
    fx(
        EffectType.SLAT_CROSSFADE, "Cross fade slats", T, "Thin vertical slats fade in at staggered times.",
        reveal(size("Slat width", 0.2f), seed(), ch("order", "Order", 0, "Random", "Left to right", "From the center"), f("fade", "Fade of a slat", 0.1f, 1f, 0.45f, TrackHint.SOFTNESS), turned("Slat angle"), wayShapes()),
        viewWipe { f, _ ->
            val cs = (0.03f + p("size") * 0.2f) * u
            val order = i("order"); val fd = p("fade").coerceIn(0.05f, 1f)
            MaskFn { x, _ ->
                val k = floor((x - cx) / cs).toInt()
                sm(0f, 1f, cl((f - (if (order == 0) hash(k) else startAt(order, cx + (k + 0.5f) * cs, cy)) * (1f - fd)) / fd))
            }
        },
    )

    // 5 ----------------------------------------------------------------
    fx(
        EffectType.RADIAL_FAN_WIPE, "Radial fan wipe", T, "Blades open like a paper fan from one point.",
        reveal(n("blades", "Blades", 2, 16, 6, TrackHint.PLAIN), ang("angle", "Rotation", 0f), soft(), ch("spin", "Turns", 0, "Clockwise", "Counterclockwise"), f("curve", "Curved blades", -1f, 1f, 0f), wayAround()),
        viewWipe { f, s ->
            val nb = i("blades").coerceAtLeast(1); val rot = p("angle") / 360f
            val back = i("spin") == 1; val cv = p("curve") * 0.3f / rad
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val r = max(sqrt(dx * dx + dy * dy), 1f)
                val a = (if (back) 1f - turnsOf(dy, dx) else turnsOf(dy, dx)) + rot + (1f - f) * 0.15f
                val lf = fr((a + r * cv) * nb)
                val d = (f * 1.0f - lf) / nb * TAU * r * 0.5f
                tEdge(d, s)
            }
        },
        anchor = "Center",
    )

    // 6 ----------------------------------------------------------------
    fx(
        EffectType.RING_WIPE, "Concentric ring wipe", T, "Rings turn on one after another from the center.",
        reveal(n("rings", "Rings", 2, 20, 8, TrackHint.PLAIN), soft(), ch("shape", "Ring shape", 0, *SHAPE_METRICS), turned("Tilt"), wide(), wayAround()),
        viewWipe { f, s ->
            val nr = i("rings").coerceAtLeast(1)
            val rw = rad * 2.2f / nr; val shape = i("shape")
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val d = shapeLen(dx, dy, shape) / rw
                val k = floor(d)
                val loc = d - k
                val q = cl(f * 1.6f - (k / nr) * 0.6f)
                if (q >= 0.999f) 1f else tEdge((q - loc) * rw, s)
            }
        },
        anchor = "Center",
    )

    // 7 ----------------------------------------------------------------
    fx(
        EffectType.SPIRAL_ARMS_WIPE, "Spiral arms wipe", T, "Several spiral arms sweep out the picture.",
        reveal(n("arms", "Arms", 2, 8, 3, TrackHint.PLAIN), f("twist", "Twist", 0f, 4f, 1.5f, TrackHint.PLAIN), soft(), ch("spin", "Turns", 0, "Clockwise", "Counterclockwise"), f("swirl", "Swirls while opening", -3f, 3f, 0f), wayAround()),
        viewWipe { f, s ->
            val na = i("arms").coerceAtLeast(1); val tw = p("twist")
            val back = i("spin") == 1; val sw = (1f - f) * p("swirl")
            val far = rad * 2.2f
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val d = sqrt(dx * dx + dy * dy)
                val dn = cl(d / far)
                val v = fr((if (back) 1f - turnsOf(dy, dx) else turnsOf(dy, dx)) * na + dn * tw + sw)
                val q = f * 1.4f - dn * 0.4f
                if (q >= 0.999f) 1f else tEdge((q - v) * TAU * max(d, 0.2f * rad) / na * 0.5f, s)
            }
        },
        anchor = "Center",
    )

    // 8 ----------------------------------------------------------------
    fx(
        EffectType.DIAG_STRIPE_WIPE, "Diagonal stripe wipe", T, "Slanted stripes slide in from alternating sides.",
        reveal(ang("angle", "Direction", 45f), size("Stripe width", 0.3f), soft(), ch("sides", "Stripes from", 0, "Alternating sides", "The same side", "Random sides"), f("stagger", "One after another", 0f, 1f, 0f), goesOut()),
        viewWipe { f, s ->
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val cs = (0.05f + p("size") * 0.25f) * u
            val big = rad * 1.25f; val sides = i("sides"); val st = p("stagger") * 1.5f
            MaskFn { x, y ->
                val al = (x - cx) * ca + (y - cy) * sa
                val ac = -(x - cx) * sa + (y - cy) * ca
                val k = floor(ac / cs).toInt()
                val q = if (st == 0f) f else cl(f * (1f + st) - hash(k, 1) * st)
                val front = -big + q * 2f * big
                val same = when (sides) { 1 -> true; 2 -> hash(k, 2) < 0.5f; else -> (k and 1) == 0 }
                if (same) tEdge(front - al, s) else tEdge(al + front, s)
            }
        },
    )

    // 9 ----------------------------------------------------------------
    fx(
        EffectType.BOWTIE_WIPE, "Bowtie wipe", T, "Two triangles meet in the middle and widen.",
        reveal(ch("dir", "Orientation", 0, "Horizontal", "Vertical"), soft(), n("wings", "Triangles", 2, 10, 2, TrackHint.PLAIN), turned("Tilt"), wayShapes()),
        viewWipe { f, s ->
            val vert = i("dir") == 1
            val lim = f * TAU * 0.25f; val nw = i("wings").coerceAtLeast(2); val sec = TAU / nw
            MaskFn { x, y ->
                val ax = abs(if (vert) y - cy else x - cx); val ay = abs(if (vert) x - cx else y - cy)
                val r = max(sqrt(ax * ax + ay * ay), 1f)
                if (nw == 2) tEdge((lim - atan2(ay, ax)) * r, s) else {
                    val th = if (vert) atan2(x - cx, y - cy) else atan2(y - cy, x - cx)
                    tEdge((f * 0.5f - abs(fr(th / sec + 0.5f) - 0.5f)) * sec * r, s)
                }
            }
        },
        anchor = "Center",
    )

    // 10 ---------------------------------------------------------------
    fx(
        EffectType.LENS_IRIS_WIPE, "Lens iris wipe", T, "A polygon aperture opens from the center.",
        reveal(n("blades", "Aperture blades", 3, 12, 6, TrackHint.PLAIN), ang("angle", "Rotation", 0f), soft(), f("spin", "Turns while opening", -4f, 4f, 0.8f), wide(), wayAround()),
        viewWipe { f, s ->
            val nb = i("blades").coerceAtLeast(3)
            val sector = TAU / nb
            val rot = Math.toRadians(p("angle").toDouble()).toFloat() + (1f - f) * p("spin")
            val ap = f * rad * 1.6f
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val r = sqrt(dx * dx + dy * dy)
                val a = atan2(dy, dx) - rot
                val ang = (fr(a / sector) - 0.5f) * sector
                tEdge(ap - r * cos(ang), s)
            }
        },
        anchor = "Center",
    )

    // 11 ---------------------------------------------------------------
    fx(
        EffectType.VENETIAN_SPIN, "Venetian spin", T, "Horizontal slats rotate to reveal the element.",
        reveal(size("Slat height", 0.25f), soft(), ch("order", "Order", 0, "Random", "Top to bottom", "From the middle", "All together"), turned("Slat angle"), wayShapes()),
        viewWipe { f, s ->
            val cs = (0.04f + p("size") * 0.25f) * u
            val order = i("order")
            MaskFn { x, y ->
                val iy = floor((y - cy) / cs).toInt()
                val q = cl(f * 1.4f - when (order) {
                    0 -> hash(iy)
                    1 -> cl((iy + 0.5f) * cs / rad * 0.5f + 0.5f)
                    2 -> cl(abs(iy + 0.5f) * cs / rad)
                    else -> f
                } * 0.4f)
                if (q >= 0.999f) 1f else {
                    val vis = sin(q * TAU * 0.25f)
                    val ly = abs(fr((y - cy) / cs) - 0.5f) * 2f
                    tEdge((vis - ly) * cs * 0.5f, s)
                }
            }
        },
    )

    // 12 ---------------------------------------------------------------
    fx(
        EffectType.STAIRCASE_WIPE, "Staircase wipe", T, "Blocks reveal in a diagonal staircase.",
        reveal(size("Block size", 0.35f), soft(), fromCorner(), goesOut()),
        viewWipe { f, s ->
            val cs = (0.06f + p("size") * 0.25f) * u
            val nx = ceil(bounds.width() / cs).toInt() + 1; val ny = ceil(bounds.height() / cs).toInt() + 1
            val tot = (nx + ny).coerceAtLeast(1).toFloat()
            MaskFn { x, y ->
                val gx = (x - bounds.left) / cs; val gy = (y - bounds.top) / cs
                val ix = floor(gx); val iy = floor(gy)
                val key = (ix + (ny - 1 - iy)) / tot
                val q = cl((f * 1.5f - key * 0.5f - 0.0f) * 1.0f - key * 0.2f)
                if (q >= 0.999f) 1f else {
                    val fromBottom = 1f - (gy - iy)
                    tEdge((q - fromBottom) * cs, s)
                }
            }
        },
    )

    // 13 ---------------------------------------------------------------
    fx(
        EffectType.SQUARE_FILL, "Random square fill", T, "Squares pop on at random until the picture is full.",
        reveal(size("Square size", 0.25f), seed(), order(), f("fade", "Fade in", 0f, 1f, 0f, TrackHint.SOFTNESS), turned(), wayShapes()),
        viewWipe { f, _ ->
            val cs = (0.04f + p("size") * 0.25f) * u
            val order = i("order"); val fd = p("fade")
            MaskFn { x, y ->
                val ix = floor((x - cx) / cs).toInt(); val iy = floor((y - cy) / cs).toInt()
                val h = hash(ix, iy)
                val key = if (order == 0) h else startAt(order, cx + (ix + 0.5f) * cs, cy + (iy + 0.5f) * cs) * 0.8f + h * 0.2f
                if (fd > 0.01f) cl((f * (1f + fd) - key) / fd) else if (key < f) 1f else 0f
            }
        },
    )

    // 14 ---------------------------------------------------------------
    fx(
        EffectType.DOT_GRID_WIPE, "Dot grid wipe", T, "Dots in a grid grow until they merge.",
        reveal(size("Dot spacing", 0.3f), soft(), ch("shape", "Dot shape", 0, *SHAPE_METRICS), order("All together"), turned("Grid angle"), wayShapes()),
        viewWipe { f, s ->
            val cs = (0.05f + p("size") * 0.25f) * u
            val r = f * 0.8f * cs; val shape = i("shape"); val order = i("order")
            MaskFn { x, y ->
                val lx = (fr((x - cx) / cs) - 0.5f) * cs; val ly = (fr((y - cy) / cs) - 0.5f) * cs
                val rr = if (order == 0) r else cl(f * 1.6f - startAt(order, x - lx, y - ly) * 0.6f) * 0.8f * cs
                tEdge(rr - shapeLen(lx, ly, shape), s)
            }
        },
    )

    // 15 ---------------------------------------------------------------
    fx(
        EffectType.BRICK_WIPE, "Brick wall wipe", T, "Bricks are laid row by row, alternating sides.",
        reveal(size("Brick height", 0.25f), soft(), fromBottom("Built from"), f("long", "Brick length", 1f, 6f, 2.5f, TrackHint.WIDTH, "×%.1f"), goesOut()),
        viewWipe { f, s ->
            val rh = (0.04f + p("size") * 0.2f) * u; val bw = rh * p("long")
            val rows = max(bounds.height() / rh, 1f)
            MaskFn { x, y ->
                val rb = floor((bounds.bottom - y) / rh)
                val key = cl(rb / rows)
                val q = cl((f * 1.5f - key * 0.5f) * 1.0f)
                if (q >= 0.999f) 1f else {
                    val odd = rb.toInt() and 1
                    val off = if (odd == 1) bw * 0.5f else 0f
                    val lx = fr((x - bounds.left + off) / bw)
                    val shown = if (odd == 1) 1f - lx else lx
                    tEdge((q - shown) * bw, s)
                }
            }
        },
    )

    // 16 ---------------------------------------------------------------
    fx(
        EffectType.COMIC_PANEL_WIPE, "Comic panel wipe", T, "Angled comic panels slam in one after another.",
        reveal(n("panels", "Panels", 2, 10, 4, TrackHint.PLAIN), ang("angle", "Panel slant", 15f), soft(), ch("sides", "Panels from", 0, "Above and below", "Above", "Below"), f("gap", "Gap", 0f, 0.15f, 0.03f, TrackHint.WIDTH), ch("order", "Order", 0, "Left to right", "Right to left", "From the middle", "All together"), goesOut()),
        viewWipe { f, s ->
            val np = i("panels").coerceAtLeast(1)
            val a = Math.toRadians(p("angle").toDouble()).toFloat()
            val tn = tan(a.coerceIn(-1.2f, 1.2f))
            val width = bounds.width() + abs(tn) * bounds.height() + 2f
            val pw = width / np
            val sides = i("sides"); val order = i("order")
            val gut = p("gap") * u * (1f - f)
            val hh = bounds.height()
            MaskFn { x, y ->
                val xs = (x - cx) + (y - cy) * tn + width * 0.5f
                val k = floor(xs / pw).toInt().coerceIn(0, np - 1)
                val q = cl((f * 1.6f - when (order) {
                    0 -> k.toFloat() / np
                    1 -> (np - 1 - k).toFloat() / np
                    2 -> abs(k + 0.5f - np * 0.5f) * 2f / np
                    else -> f
                } * 0.6f))
                val e = sm(0f, 1f, q)
                val lx = xs - k * pw
                val dEdge = min(lx, pw - lx) - gut
                val slide = if (sides == 1 || (sides == 0 && (k and 1) == 0)) (bounds.top + e * (hh + 2f)) - y else y - (bounds.bottom - e * (hh + 2f))
                min(tEdge(slide, s), tEdge(dEdge, s))
            }
        },
    )

    // 17 ---------------------------------------------------------------
    fx(
        EffectType.CRESCENT_WIPE, "Crescent wipe", T, "A growing moon shape reveals the element.",
        reveal(ang("angle", "Moon direction", 135f), soft(), f("bite", "Bite size", 0.3f, 1.05f, 0.95f, TrackHint.WIDTH), f("shift", "Bite position", 0f, 1f, 0.5f), wayAround()),
        viewWipe { f, s ->
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val ra = f * rad * 2.1f
            val k = 1f - f
            val rb = ra * p("bite") * k; val sh = p("shift")
            val bx = cx + ca * ra * sh * k * 1.6f; val by = cy + sa * ra * sh * k * 1.6f
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val ex = x - bx; val ey = y - by
                min(ra - sqrt(dx * dx + dy * dy), sqrt(ex * ex + ey * ey) - rb).let { tEdge(it, s) }
            }
        },
        anchor = "Center",
    )

    // 18 ---------------------------------------------------------------
    fx(
        EffectType.SUNRISE_WIPE, "Sunrise wipe", T, "A semicircle rises from the bottom and reveals the element.",
        reveal(soft(), fromBottom("Rises from"), n("count", "Rays", 3, 30, 12, TrackHint.PLAIN), f("ray", "Ray length", 0f, 0.6f, 0.04f, TrackHint.WIDTH), goesOut()),
        viewWipe { f, s ->
            val r0 = f * rad * 2.3f
            val oy = bounds.bottom; val nr = i("count").toFloat(); val ray = p("ray")
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - oy
                val a = atan2(dy, dx)
                val r = r0 * (1f + ray * (1f - f) * cos(a * nr))
                tEdge(r - sqrt(dx * dx + dy * dy), s)
            }
        },
    )

    // 19 ---------------------------------------------------------------
    fx(
        EffectType.HEARTBEAT_WIPE, "Heartbeat wipe", T, "A heart grows in pulses, each beat revealing a bit more.",
        reveal(n("beats", "Beats", 2, 8, 4, TrackHint.PLAIN), soft(), f("kick", "Recoil", 0f, 4f, 1f, format = "×%.1f"), turned("Tilt"), wide(), wayAround()),
        viewWipe { f, s ->
            val nb = i("beats").coerceAtLeast(1)
            val x0 = f * nb; val k = floor(x0); val frac = x0 - k
            val rise = sm(0f, 0.45f, frac)
            val recoil = 0.05f * sin(TAU * 0.5f * cl((frac - 0.45f) / 0.55f)) * (1f - f) * p("kick")
            val prog = cl((k + rise) / nb - recoil / nb * nb * 0.2f)
            val r = prog * rad * 2.1f
            if (r < 1f) MaskFn { _, _ -> 0f } else MaskFn { x, y ->
                val nx = (x - cx) / r * 1.2f; val ny = -(y - cy) / r * 1.2f + 0.15f
                val qq = nx * nx + ny * ny - 1f
                val v = qq * qq * qq - nx * nx * ny * ny * ny
                tEdge(-v * r * 0.5f, s)
            }
        },
        anchor = "Center",
    )

    // 20 ---------------------------------------------------------------
    fx(
        EffectType.WEDGE_FAN_WIPE, "Wedge fan wipe", T, "Wedges open one by one around a point.",
        reveal(n("wedges", "Wedges", 2, 12, 6, TrackHint.PLAIN), ang("angle", "Rotation", 0f), soft(), ch("spin", "Goes round", 0, "Clockwise", "Counterclockwise"), ch("order", "Order", 0, "One after another", "Random", "Every other one first", "All together"), wayShapes()),
        viewWipe { f, s ->
            val nw = i("wedges").coerceAtLeast(1); val rot = p("angle") / 360f
            val back = i("spin") == 1; val order = i("order")
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val r = max(sqrt(dx * dx + dy * dy), 1f)
                val a = (if (back) 1f - turnsOf(dy, dx) else turnsOf(dy, dx)) + rot
                val k = floor(a * nw)
                val kk = ((k.toInt() % nw) + nw) % nw
                val q = cl((f * 1.7f - when (order) {
                    0 -> kk.toFloat() / nw
                    1 -> hash(kk)
                    2 -> (kk and 1).toFloat()
                    else -> f
                } * 0.7f))
                if (q >= 0.999f) 1f else {
                    val c = abs(a * nw - k - 0.5f) * 2f // 0 at wedge center, 1 at its edges
                    tEdge((q - c) / nw * TAU * r * 0.25f, s)
                }
            }
        },
        anchor = "Center",
    )
}
