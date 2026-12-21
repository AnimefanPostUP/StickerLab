package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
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

/** Reveal wipe: [make] gets the reveal (0 hidden .. 1 shown) and the soft edge width in px. */
private fun GenReg.twipe(make: Gx.(f: Float, s: Float) -> MaskFn) = mask {
    val f = rev.first
    when {
        f <= 0.001f -> MaskFn { _, _ -> 0f }
        f >= 0.999f -> MaskFn { _, _ -> 1f }
        else -> make(f, 0.5f + p("soft") * 0.04f * u)
    }
}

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

internal fun GenReg.trans1Fx() {
    val T = ModGroup.TRANSITION

    // 1 ----------------------------------------------------------------
    fx(
        ModType.TRIANGLE_WIPE, "Triangle wipe", T, "A field of triangles grows until the element is fully shown.",
        reveal(size("Triangle size", 0.35f), seed(), soft()),
        twipe { f, s ->
            val cs = (0.05f + p("size") * 0.25f) * u
            MaskFn { x, y ->
                val gx = (x - cx) / cs; val gy = (y - cy) / cs
                val ix = floor(gx); val iy = floor(gy)
                var lx = gx - ix; var ly = gy - iy
                val up = lx + ly < 1f
                if (!up) { lx = 1f - lx; ly = 1f - ly }
                val id = ix.toInt(); val jd = iy.toInt() * 2 + (if (up) 0 else 1)
                val q = cl((f - hash(id, jd) * 0.6f) / 0.4f)
                val bary = min(lx, min(ly, 1f - lx - ly)) * 3f
                tEdge((bary - (1f - q) * 1.05f) * cs * 0.3f, s)
            }
        },
    )

    // 2 ----------------------------------------------------------------
    fx(
        ModType.HEX_BLOOM_WIPE, "Hexagon bloom wipe", T, "Hexagons open from the center outward.",
        reveal(size("Hexagon size", 0.35f), soft()),
        twipe { f, s ->
            val cs = (0.06f + p("size") * 0.25f) * u
            val far = rad * 2.2f
            MaskFn { x, y ->
                val dx0 = x - cx; val dy0 = y - cy
                val c = hexCell(dx0, dy0, cs)
                val qi = hexQ(c); val ri = hexR(c)
                val hx = cs * 1.7320508f * (qi + ri * 0.5f); val hy = cs * 1.5f * ri
                val dx = abs(dx0 - hx); val dy = abs(dy0 - hy)
                val norm = max(dx, dx * 0.5f + dy * 0.8660254f) / (cs * 0.8660254f)
                val delay = cl(sqrt(hx * hx + hy * hy) / far)
                val q = cl(f * 1.6f - delay * 0.6f)
                tEdge((q * 1.05f - norm) * cs * 0.8f, s)
            }
        },
        anchor = "Center",
    )

    // 3 ----------------------------------------------------------------
    fx(
        ModType.PLUS_WIPE, "Plus sign wipe", T, "Plus-shaped holes widen into the whole picture.",
        reveal(size("Plus size", 0.3f), soft()),
        twipe { f, s ->
            val cs = (0.06f + p("size") * 0.3f) * u
            val w = f * 0.52f
            MaskFn { x, y ->
                val lx = abs(fr((x - cx) / cs) - 0.5f); val ly = abs(fr((y - cy) / cs) - 0.5f)
                tEdge((w - min(lx, ly)) * cs, s)
            }
        },
    )

    // 4 ----------------------------------------------------------------
    fx(
        ModType.SLAT_CROSSFADE, "Cross fade slats", T, "Thin vertical slats fade in at staggered times.",
        reveal(size("Slat width", 0.2f), seed()),
        twipe { f, _ ->
            val cs = (0.03f + p("size") * 0.2f) * u
            MaskFn { x, _ ->
                val k = floor((x - cx) / cs).toInt()
                sm(0f, 1f, cl((f - hash(k) * 0.55f) / 0.45f))
            }
        },
    )

    // 5 ----------------------------------------------------------------
    fx(
        ModType.RADIAL_FAN_WIPE, "Radial fan wipe", T, "Blades open like a paper fan from one point.",
        reveal(n("blades", "Blades", 2, 16, 6, TrackHint.PLAIN), ang("angle", "Rotation", 0f), soft()),
        twipe { f, s ->
            val nb = i("blades").coerceAtLeast(1); val rot = p("angle") / 360f
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val r = max(sqrt(dx * dx + dy * dy), 1f)
                val a = turnsOf(dy, dx) + rot + (1f - f) * 0.15f
                val lf = fr(a * nb)
                val d = (f * 1.0f - lf) / nb * TAU * r * 0.5f
                tEdge(d, s)
            }
        },
        anchor = "Center",
    )

    // 6 ----------------------------------------------------------------
    fx(
        ModType.RING_WIPE, "Concentric ring wipe", T, "Rings turn on one after another from the center.",
        reveal(n("rings", "Rings", 2, 20, 8, TrackHint.PLAIN), soft()),
        twipe { f, s ->
            val nr = i("rings").coerceAtLeast(1)
            val rw = rad * 2.2f / nr
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val d = sqrt(dx * dx + dy * dy) / rw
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
        ModType.SPIRAL_ARMS_WIPE, "Spiral arms wipe", T, "Several spiral arms sweep out the picture.",
        reveal(n("arms", "Arms", 2, 8, 3, TrackHint.PLAIN), f("twist", "Twist", 0f, 4f, 1.5f, TrackHint.PLAIN), soft()),
        twipe { f, s ->
            val na = i("arms").coerceAtLeast(1); val tw = p("twist")
            val far = rad * 2.2f
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val d = sqrt(dx * dx + dy * dy)
                val dn = cl(d / far)
                val v = fr(turnsOf(dy, dx) * na + dn * tw)
                val q = f * 1.4f - dn * 0.4f
                if (q >= 0.999f) 1f else tEdge((q - v) * TAU * max(d, 0.2f * rad) / na * 0.5f, s)
            }
        },
        anchor = "Center",
    )

    // 8 ----------------------------------------------------------------
    fx(
        ModType.DIAG_STRIPE_WIPE, "Diagonal stripe wipe", T, "Slanted stripes slide in from alternating sides.",
        reveal(ang("angle", "Direction", 45f), size("Stripe width", 0.3f), soft()),
        twipe { f, s ->
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val cs = (0.05f + p("size") * 0.25f) * u
            val big = rad * 1.25f
            MaskFn { x, y ->
                val al = (x - cx) * ca + (y - cy) * sa
                val ac = -(x - cx) * sa + (y - cy) * ca
                val k = floor(ac / cs).toInt()
                val front = -big + f * 2f * big
                if ((k and 1) == 0) tEdge(front - al, s) else tEdge(al + front, s) // odd stripes come from the other side
            }
        },
    )

    // 9 ----------------------------------------------------------------
    fx(
        ModType.BOWTIE_WIPE, "Bowtie wipe", T, "Two triangles meet in the middle and widen.",
        reveal(ch("dir", "Orientation", 0, "Horizontal", "Vertical"), soft()),
        twipe { f, s ->
            val vert = i("dir") == 1
            val lim = f * TAU * 0.25f
            MaskFn { x, y ->
                val ax = abs(if (vert) y - cy else x - cx); val ay = abs(if (vert) x - cx else y - cy)
                val r = max(sqrt(ax * ax + ay * ay), 1f)
                tEdge((lim - atan2(ay, ax)) * r, s)
            }
        },
        anchor = "Center",
    )

    // 10 ---------------------------------------------------------------
    fx(
        ModType.LENS_IRIS_WIPE, "Lens iris wipe", T, "A polygon aperture opens from the center.",
        reveal(n("blades", "Aperture blades", 3, 12, 6, TrackHint.PLAIN), ang("angle", "Rotation", 0f), soft()),
        twipe { f, s ->
            val nb = i("blades").coerceAtLeast(3)
            val sector = TAU / nb
            val rot = Math.toRadians(p("angle").toDouble()).toFloat() + (1f - f) * 0.8f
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
        ModType.VENETIAN_SPIN, "Venetian spin", T, "Horizontal slats rotate to reveal the element.",
        reveal(size("Slat height", 0.25f), soft()),
        twipe { f, s ->
            val cs = (0.04f + p("size") * 0.25f) * u
            MaskFn { x, y ->
                val iy = floor((y - cy) / cs).toInt()
                val q = cl(f * 1.4f - hash(iy) * 0.4f)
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
        ModType.STAIRCASE_WIPE, "Staircase wipe", T, "Blocks reveal in a diagonal staircase.",
        reveal(size("Block size", 0.35f), soft()),
        twipe { f, s ->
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
        ModType.SQUARE_FILL, "Random square fill", T, "Squares pop on at random until the picture is full.",
        reveal(size("Square size", 0.25f), seed()),
        twipe { f, _ ->
            val cs = (0.04f + p("size") * 0.25f) * u
            MaskFn { x, y ->
                val ix = floor((x - cx) / cs).toInt(); val iy = floor((y - cy) / cs).toInt()
                if (hash(ix, iy) < f) 1f else 0f
            }
        },
    )

    // 14 ---------------------------------------------------------------
    fx(
        ModType.DOT_GRID_WIPE, "Dot grid wipe", T, "Dots in a grid grow until they merge.",
        reveal(size("Dot spacing", 0.3f), soft()),
        twipe { f, s ->
            val cs = (0.05f + p("size") * 0.25f) * u
            val r = f * 0.8f * cs
            MaskFn { x, y ->
                val lx = (fr((x - cx) / cs) - 0.5f) * cs; val ly = (fr((y - cy) / cs) - 0.5f) * cs
                tEdge(r - sqrt(lx * lx + ly * ly), s)
            }
        },
    )

    // 15 ---------------------------------------------------------------
    fx(
        ModType.BRICK_WIPE, "Brick wall wipe", T, "Bricks are laid row by row, alternating sides.",
        reveal(size("Brick height", 0.25f), soft()),
        twipe { f, s ->
            val rh = (0.04f + p("size") * 0.2f) * u; val bw = rh * 2.5f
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
        ModType.COMIC_PANEL_WIPE, "Comic panel wipe", T, "Angled comic panels slam in one after another.",
        reveal(n("panels", "Panels", 2, 10, 4, TrackHint.PLAIN), ang("angle", "Panel slant", 15f), soft()),
        twipe { f, s ->
            val np = i("panels").coerceAtLeast(1)
            val a = Math.toRadians(p("angle").toDouble()).toFloat()
            val tn = tan(a.coerceIn(-1.2f, 1.2f))
            val width = bounds.width() + abs(tn) * bounds.height() + 2f
            val pw = width / np
            val gut = 0.03f * u * (1f - f)
            val hh = bounds.height()
            MaskFn { x, y ->
                val xs = (x - cx) + (y - cy) * tn + width * 0.5f
                val k = floor(xs / pw).toInt().coerceIn(0, np - 1)
                val q = cl((f * 1.6f - (k.toFloat() / np) * 0.6f))
                val e = sm(0f, 1f, q)
                val lx = xs - k * pw
                val dEdge = min(lx, pw - lx) - gut
                val slide = if ((k and 1) == 0) (bounds.top + e * (hh + 2f)) - y else y - (bounds.bottom - e * (hh + 2f))
                min(tEdge(slide, s), tEdge(dEdge, s))
            }
        },
    )

    // 17 ---------------------------------------------------------------
    fx(
        ModType.CRESCENT_WIPE, "Crescent wipe", T, "A growing moon shape reveals the element.",
        reveal(ang("angle", "Moon direction", 135f), soft()),
        twipe { f, s ->
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val ra = f * rad * 2.1f
            val k = 1f - f
            val rb = ra * 0.95f * k
            val bx = cx + ca * ra * 0.5f * k * 1.6f; val by = cy + sa * ra * 0.5f * k * 1.6f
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
        ModType.SUNRISE_WIPE, "Sunrise wipe", T, "A semicircle rises from the bottom and reveals the element.",
        reveal(soft()),
        twipe { f, s ->
            val r0 = f * rad * 2.3f
            val oy = bounds.bottom
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - oy
                val a = atan2(dy, dx)
                val r = r0 * (1f + 0.04f * (1f - f) * cos(a * 12f))
                tEdge(r - sqrt(dx * dx + dy * dy), s)
            }
        },
    )

    // 19 ---------------------------------------------------------------
    fx(
        ModType.HEARTBEAT_WIPE, "Heartbeat wipe", T, "A heart grows in pulses, each beat revealing a bit more.",
        reveal(n("beats", "Beats", 2, 8, 4, TrackHint.PLAIN), soft()),
        twipe { f, s ->
            val nb = i("beats").coerceAtLeast(1)
            val x0 = f * nb; val k = floor(x0); val frac = x0 - k
            val rise = sm(0f, 0.45f, frac)
            val recoil = 0.05f * sin(TAU * 0.5f * cl((frac - 0.45f) / 0.55f)) * (1f - f)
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
        ModType.WEDGE_FAN_WIPE, "Wedge fan wipe", T, "Wedges open one by one around a point.",
        reveal(n("wedges", "Wedges", 2, 12, 6, TrackHint.PLAIN), ang("angle", "Rotation", 0f), soft()),
        twipe { f, s ->
            val nw = i("wedges").coerceAtLeast(1); val rot = p("angle") / 360f
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val r = max(sqrt(dx * dx + dy * dy), 1f)
                val a = turnsOf(dy, dx) + rot
                val k = floor(a * nw)
                val kk = ((k.toInt() % nw) + nw) % nw
                val q = cl((f * 1.7f - (kk.toFloat() / nw) * 0.7f))
                if (q >= 0.999f) 1f else {
                    val c = abs(a * nw - k - 0.5f) * 2f // 0 at wedge center, 1 at its edges
                    tEdge((q - c) / nw * TAU * r * 0.25f, s)
                }
            }
        },
        anchor = "Center",
    )
}
