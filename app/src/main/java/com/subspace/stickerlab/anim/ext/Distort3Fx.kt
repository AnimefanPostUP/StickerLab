package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Rubber sheet: a smooth pull (0..1) then an elastic snap back that wobbles to rest at [q] = 1. */
internal fun d3RubberE(q: Float): Float =
    if (q < 0.45f) { val k = q / 0.45f; k * k * (3f - 2f * k) }
    else { val k = (q - 0.45f) / 0.55f; exp(-4f * k) * cos(TAU * 1.25f * k) * (1f - k) }

/** Hand tremor: this frame's offset (x, y, px) and turn (radians), from [Gx.step]-held random twitches. */
internal fun d3Tremor(g: Gx): FloatArray {
    val nt = g.i("twitches").coerceAtLeast(1)
    val s = g.step(nt)
    val live = g.hash(s, 51) < 0.65f
    val fine = g.amt * 0.004f * g.u
    var dx = fine * g.tnoise(nt, 0.3f); var dy = fine * g.tnoise(nt, 0.71f); var th = 0f
    if (live) {
        dx += (g.hash(s, 52) - 0.5f) * 2f * g.amt * 0.025f * g.u
        dy += (g.hash(s, 53) - 0.5f) * 2f * g.amt * 0.025f * g.u
        th = (g.hash(s, 54) - 0.5f) * g.amt * 0.05f
    }
    return floatArrayOf(dx, dy, th)
}

/** Smoke warp: the stream function (two octaves, the second turning the other way). */
private fun Gx.d3Psi(xx: Float, yy: Float, ox: Float, oy: Float): Float =
    noise(xx + ox, yy + oy, 81) + 0.5f * noise(2f * xx - oy, 2f * yy + ox, 82)

/** Cathedral glass: the height of the lumps. */
private fun Gx.d3Lump(xx: Float, yy: Float, ox: Float, oy: Float): Float =
    noise(xx + ox, yy + oy, 121) + 0.4f * noise(xx * 2.3f + 3.1f, yy * 2.3f + 7.7f, 122)

/** Distort effects, set 3: pulls, slats and tiles, jitters and textured glass. */
internal fun GenReg.distort3Fx() {
    val D = ModGroup.DISTORT

    // ---- pulls and pinches -------------------------------------------------------------------------
    fx(
        ModType.RUBBER_SHEET, "Rubber sheet pull", D, "A point is pulled away as if on stretchy fabric, then snaps back and wobbles.",
        listOf(amount(def = 0.6f), size("Reach", 0.4f), ang("angle", "Direction", -30f), speed("Pulls", 1, 6, 1)),
        warp {
            val e = d3RubberE(fr(sp * t)); val ar = Math.toRadians(p("angle").toDouble()).toFloat()
            val dist = amt * 0.45f * rad * e; val ddx = cos(ar) * dist; val ddy = sin(ar) * dist
            val sg = ((0.15f + p("size") * 0.9f) * rad).coerceAtLeast(2f); val inv = 1f / (sg * sg)
            WarpFn { x, y, o ->
                var qx = x - cx - ddx; var qy = y - cy - ddy
                var wg = exp(-(qx * qx + qy * qy) * inv)
                qx = x - ddx * wg - cx; qy = y - ddy * wg - cy
                wg = exp(-(qx * qx + qy * qy) * inv)
                o[0] = x - ddx * wg; o[1] = y - ddy * wg
                o[3] = 0.1f * amt * wg * e
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.PIN_PUCKER, "Pull pin pucker", D, "The image gathers into creases toward a point, like cloth pinched by a pin.",
        listOf(amount(def = 0.6f), n("creases", "Creases", 3, 16, 7, TrackHint.PLAIN), size("Reach", 0.5f), speed("Puckers", 1, 6, 1)),
        warp {
            val k = amt * 0.7f * pulse(sp); val rr = ((0.3f + p("size") * 1.2f) * rad).coerceAtLeast(2f)
            val nc = i("creases").coerceAtLeast(1).toFloat()
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
                if (r > 0.01f && r < rr) {
                    val th = atan2(dy, dx); val f = 1f - r / rr; val wg = f * f
                    val cr = cos(nc * th)
                    val gg = k * wg * (1f + 0.6f * cr)
                    val th2 = th + k * wg * 0.15f * sin(nc * th)
                    val r2 = r * (1f + gg)
                    o[0] = cx + r2 * cos(th2); o[1] = cy + r2 * sin(th2)
                    o[3] = -0.2f * k * wg * (0.5f + 0.5f * cr)
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.BOWTIE_PINCH, "Bowtie pinch", D, "Squeezes in at the middle into an hourglass shape, then lets go.",
        listOf(amount(def = 0.6f), size("Waist height", 0.35f), speed("Pinches", 1, 6, 1)),
        warp {
            val k = amt * 0.9f * pulse(sp); val hb = ((0.1f + p("size") * 0.9f) * rad).coerceAtLeast(2f)
            WarpFn { x, y, o ->
                val dy = (y - cy) / hb; val gy = exp(-dy * dy)
                o[0] = cx + (x - cx) * (1f + k * gy)
                o[1] = y - (y - cy) * 0.15f * k * gy
                o[3] = -0.1f * k * gy
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.EGG_BULGE, "Egg shape bulge", D, "One end swells like an egg, and the swollen end turns around the center.",
        listOf(amount(def = 0.6f), size("Bulge size", 0.5f), speed("Turns", 1, 4, 1)),
        warp {
            val ph = TAU * sp * t; val ex = cos(ph); val ey = sin(ph)
            val rr = ((0.6f + p("size") * 0.8f) * rad).coerceAtLeast(2f); val k = amt * 0.8f
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy
                var side = cl(0.5f + (dx * ex + dy * ey) / rr); side *= side
                val wg = side * exp(-1.5f * (dx * dx + dy * dy) / (rr * rr))
                val s = 1f + k * wg
                o[0] = cx + dx / s; o[1] = cy + dy / s
                o[3] = 0.12f * amt * wg
            }
        },
        anchor = "Center", clip = false,
    )

    // ---- slats, strips and tiles -------------------------------------------------------------------
    fx(
        ModType.VENETIAN_SLIDE, "Venetian slide", D, "Horizontal slats tilt like blinds and slide alternately left and right.",
        listOf(amount(def = 0.6f), n("slats", "Slats", 3, 24, 8, TrackHint.PLAIN), speed("Slides", 1, 6, 1)),
        warp {
            val sh = bounds.height().coerceAtLeast(1f) / i("slats").coerceAtLeast(1); val top = bounds.top
            val c = cos(amt * 1.1f * pulse(sp)); val a = amt * 0.12f * u * sin(TAU * sp * t)
            WarpFn { x, y, o ->
                val si = floor((y - top) / sh).toInt()
                val sc = top + (si + 0.5f) * sh
                val ly = (y - sc) / c
                if (abs(ly) > sh * 0.5f + 0.5f) { o[2] = 0f; return@WarpFn }
                o[1] = sc + ly
                o[0] = x + if (si and 1 == 0) a else -a
                o[3] = -0.3f * (1f - c) + 0.3f * (1f - c) * ly / sh
            }
        },
        clip = false,
    )
    fx(
        ModType.COLUMN_DROP, "Column drop", D, "Vertical strips fall by different amounts and rise back again.",
        listOf(amount(def = 0.6f), n("strips", "Strips", 3, 32, 10, TrackHint.PLAIN), speed("Drops", 1, 6, 1), seed()),
        warp {
            val bw = bounds.width().coerceAtLeast(1f); val ns = i("strips").coerceAtLeast(1)
            val q = fr(sp * t); val md = amt * 0.5f * bounds.height()
            WarpFn { x, y, o ->
                val si = floor((x - bounds.left) / bw * ns).toInt()
                val hi = hash(si, 11); val lq = cl((q - hash(si, 12) * 0.4f) / 0.6f)
                val e = sin(PIF * lq); val e2 = e * e
                o[1] = y - md * (0.3f + 0.7f * hi) * e2
                o[3] = -0.1f * amt * e2 * hi
            }
        },
        clip = false,
    )
    fx(
        ModType.STAIRCASE_SHIFT, "Staircase shift", D, "Rows shift sideways in a stepped diagonal, like a staircase.",
        listOf(amount(def = 0.5f), size("Step height", 0.25f), speed("Shifts", 1, 6, 1)),
        warp {
            val rh = ((0.03f + p("size") * 0.25f) * u).coerceAtLeast(2f)
            val a = amt * 0.5f * rh * sin(TAU * sp * t)
            WarpFn { x, y, o ->
                val rc = floor((y - cy) / rh + 0.5f)
                o[0] = x - a * rc
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.SHATTER_DRIFT, "Shatter drift", D, "Irregular shards drift and turn slightly out of alignment, cracks showing between them.",
        listOf(amount(def = 0.5f), size("Shard size", 0.4f), speed("Drifts", 1, 6, 1), seed()),
        warp {
            val cs = ((0.12f + p("size") * 0.6f) * rad).coerceAtLeast(4f); val pl = pulse(sp)
            val a = amt * 0.12f * rad * pl; val rot = amt * 0.15f * pl
            WarpFn { x, y, o ->
                val v = vor(x + 0.55f * y, y * 1.2f, cs, 3)
                val id = v[2]; val edge = v[1]
                val an = id * TAU * 5f; val mg = 0.4f + 0.6f * fr(id * 7.3f)
                val th = -rot * (fr(id * 3.7f) - 0.5f); val ca = cos(th); val sa = sin(th)
                val dx = x - cx; val dy = y - cy
                o[0] = cx + dx * ca - dy * sa - cos(an) * a * mg
                o[1] = cy + dx * sa + dy * ca - sin(an) * a * mg
                o[3] = (fr(id * 11.3f) - 0.5f) * 0.16f * amt * pl - 0.3f * amt * pl * (1f - sm(0f, 0.06f, edge))
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.VORONOI_SLIDE, "Voronoi slide", D, "Irregular cells each slide back and forth in their own direction.",
        listOf(amount(def = 0.5f), size("Cell size", 0.45f), speed("Slides", 1, 6, 1), seed()),
        warp {
            val cs = ((0.15f + p("size") * 0.8f) * rad).coerceAtLeast(4f); val a = amt * 0.15f * rad
            WarpFn { x, y, o ->
                val id = vor(x, y, cs, 5)[2]
                val an = id * TAU * 3f
                val m = sin(TAU * (sp * t + fr(id * 17.1f)))
                o[0] = x - a * m * cos(an); o[1] = y - a * m * sin(an)
                o[3] = 0.06f * amt * m * cos(an)
            }
        },
        clip = false,
    )
    fx(
        ModType.TILE_ROTATE, "Tile rotation", D, "The image splits into grid squares that each turn, in a wave across the grid.",
        listOf(amount(def = 0.6f), size("Tile size", 0.35f), speed("Waves", 1, 6, 1)),
        warp {
            val ts = ((0.1f + p("size") * 0.6f) * rad).coerceAtLeast(4f); val mt = amt * PIF * 0.5f; val hs = ts * 0.5f + 0.5f
            WarpFn { x, y, o ->
                val ix = floor((x - bounds.left) / ts); val iy = floor((y - bounds.top) / ts)
                val tcx = bounds.left + (ix + 0.5f) * ts; val tcy = bounds.top + (iy + 0.5f) * ts
                val th = mt * sin(TAU * sp * t - (ix + iy) * 0.6f); val ca = cos(th); val sa = sin(th)
                val lx = x - tcx; val ly = y - tcy
                val rx = lx * ca + ly * sa; val ry = -lx * sa + ly * ca
                if (abs(rx) > hs || abs(ry) > hs) { o[2] = 0f; return@WarpFn }
                o[0] = tcx + rx; o[1] = tcy + ry
                o[3] = -0.12f * amt * abs(sa)
            }
        },
        clip = false,
    )
    fx(
        ModType.BRICK_OFFSET, "Brick offset", D, "Every other row shifts by half a brick, like a brick wall, with the joints showing.",
        listOf(amount(def = 0.6f), size("Brick size", 0.35f), speed("Shifts", 1, 6, 1)),
        warp {
            val bh = ((0.06f + p("size") * 0.35f) * u).coerceAtLeast(3f); val bwd = bh * 2.2f
            val e0 = pulse(sp); val e = e0 * e0 * (3f - 2f * e0)
            val sh = amt * 0.5f * bwd * e; val mw = bh * 0.08f + 0.5f
            WarpFn { x, y, o ->
                val ry = y - bounds.top; val r = floor(ry / bh).toInt()
                val off = if (r and 1 == 1) sh else 0f
                o[0] = x - off
                val ly = ry - r * bh; val jx = x - bounds.left - off
                val lx = jx - floor(jx / bwd) * bwd
                val dd = min(min(ly, bh - ly), min(lx, bwd - lx))
                o[3] = -0.3f * amt * e * (1f - sm(0f, mw, dd))
            }
        },
        clip = false,
    )

    // ---- jitters and noise -------------------------------------------------------------------------
    fx(
        ModType.PIXEL_DRIFT_UP, "Pixel drift up", D, "Little blocks of pixels slowly rise and fade, as if the image were evaporating.",
        listOf(amount(def = 0.6f), size("Pixel size", 0.2f), speed("Rises", 1, 4, 1), seed()),
        warp {
            val cs = ((0.008f + p("size") * 0.05f) * u).coerceAtLeast(1f)
            val dist = amt * 0.25f * rad; val dens = 0.04f + 0.2f * amt
            WarpFn { x, y, o ->
                val ix = floor(x / cs).toInt(); val iy = floor(y / cs).toInt()
                val hh = hash(ix, iy, 21)
                if (hh < dens) {
                    val q = fr(sp * t + hash(ix, iy, 22))
                    o[1] = y + dist * q * (0.4f + 0.6f * hash(ix, iy, 23))
                    o[0] = x + sin(q * TAU + hh * 9f) * cs * 0.5f
                    o[2] = 1f - q
                }
            }
        },
        clip = false,
    )
    fx(
        ModType.EDGE_CRAWL, "Edge crawl", D, "The outer parts wiggle while the middle holds still, so the outline crawls on its own.",
        listOf(amount(def = 0.6f), size("Edge band", 0.4f), speed("Crawls", 1, 8, 2), seed()),
        warp {
            val bcx = bounds.centerX(); val bcy = bounds.centerY()
            val hx = (bounds.width() * 0.5f).coerceAtLeast(1f); val hy = (bounds.height() * 0.5f).coerceAtLeast(1f)
            val inner = 0.9f - 0.6f * p("size"); val sc = (0.05f * u).coerceAtLeast(1f); val a = amt * 0.06f * u
            val ox = 1.5f * cos(TAU * sp * t); val oy = 1.5f * sin(TAU * sp * t)
            WarpFn { x, y, o ->
                val ex = (x - bcx) / hx; val ey = (y - bcy) / hy
                val wg = sm(inner, 0.95f, sqrt(ex * ex + ey * ey))
                if (wg > 0f) {
                    val xx = x / sc + ox; val yy = y / sc + oy
                    o[0] = x + a * wg * (noise(xx, yy, 31) - 0.5f)
                    o[1] = y + a * wg * (noise(xx + 7.3f, yy + 3.1f, 32) - 0.5f)
                }
            }
        },
        clip = false,
    )
    fx(
        ModType.NOISE_SCRUB, "Noise scrub", D, "A fine grainy warp rubbing back and forth, as if scrubbed with a rough cloth.",
        listOf(amount(def = 0.5f), size("Grain", 0.3f), ang("angle", "Direction", 0f), speed("Scrubs", 1, 8, 3)),
        warp {
            val sc = ((0.004f + p("size") * 0.03f) * u).coerceAtLeast(0.8f)
            val ar = Math.toRadians(p("angle").toDouble()).toFloat(); val dx = cos(ar); val dy = sin(ar)
            val sw = 3f * sin(TAU * sp * t); val a = amt * 0.05f * u
            WarpFn { x, y, o ->
                val al = (x * dx + y * dy) / (sc * 4f) + sw; val ac = (-x * dy + y * dx) / sc
                val n1 = noise(al, ac, 41) - 0.5f; val n2 = noise(al + 5.1f, ac + 2.7f, 42) - 0.5f
                o[0] = x + a * (n1 * dx - n2 * dy * 0.5f)
                o[1] = y + a * (n1 * dy + n2 * dx * 0.5f)
                o[3] = 0.08f * amt * n1
            }
        },
        clip = false,
    )
    fx(
        ModType.HAND_TREMOR, "Hand tremor", D, "A fine, quick twitch at irregular moments, like a shaky hand holding the picture.",
        listOf(amount(def = 0.5f), n("twitches", "Twitches / loop", 6, 48, 20, TrackHint.PLAIN), seed()),
        warp {
            val tr = d3Tremor(this); val ca = cos(-tr[2]); val sa = sin(-tr[2]); val mx = tr[0]; val my = tr[1]
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy
                o[0] = cx + dx * ca - dy * sa - mx
                o[1] = cy + dx * sa + dy * ca - my
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.BOIL_RADIAL, "Boil wobble radial", D, "The outline wobbles in and out from the center, changing every few frames like hand-drawn boil.",
        listOf(amount(def = 0.5f), n("boils", "Boils / loop", 2, 24, 8, TrackHint.PLAIN), size("Lumpiness", 0.4f), seed()),
        warp {
            val so = step(i("boils").coerceAtLeast(1)) * 7
            val sc = ((0.15f + (1f - p("size")) * 0.6f) * rad).coerceAtLeast(2f); val a = amt * 0.16f * rad; val r0 = rad * 0.3f
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
                if (r > 0.01f) {
                    val nv = noise(x / sc, y / sc, 61 + so) - 0.5f
                    val dr = a * nv * cl(r / r0)
                    o[0] = cx + dx * (r - dr) / r; o[1] = cy + dy * (r - dr) / r
                    o[3] = 0.15f * amt * nv
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.CRINKLE_WARP, "Paper crinkle warp", D, "Sharp little folds, as if the picture were printed on a crumpled sheet.",
        listOf(amount(def = 0.6f), size("Fold size", 0.35f), speed("Crumples", 0, 6, 0), seed()),
        warp {
            val sc = ((0.06f + p("size") * 0.4f) * rad).coerceAtLeast(2f); val k = 0.35f + 0.65f * pulse(sp)
            val a = amt * 0.12f * rad * k
            WarpFn { x, y, o ->
                val xx = x / sc; val yy = y / sc
                val r1 = 1f - abs(2f * noise(xx, yy, 71) - 1f)
                val r2 = 1f - abs(2f * noise(xx * 2.1f + 3.3f, yy * 2.1f + 1.7f, 72) - 1f)
                val r3 = 1f - abs(2f * noise(xx + 9.1f, yy + 4.4f, 73) - 1f)
                val r4 = 1f - abs(2f * noise(xx * 2.1f + 6.2f, yy * 2.1f + 8.8f, 74) - 1f)
                o[0] = x + a * (r1 * 0.65f + r2 * 0.35f - 0.5f)
                o[1] = y + a * (r3 * 0.65f + r4 * 0.35f - 0.5f)
                o[3] = 0.3f * amt * k * (r1 - 0.6f)
            }
        },
        clip = false,
    )

    // ---- flows -------------------------------------------------------------------------------------
    fx(
        ModType.SMOKE_WARP, "Smoke warp", D, "Slow curling displacement from flowing noise, like the image seen through smoke.",
        listOf(amount(def = 0.6f), size("Curl size", 0.5f), speed("Swirls", 1, 4, 1), seed()),
        warp {
            val sc = ((0.15f + p("size") * 0.8f) * rad).coerceAtLeast(2f); val a = amt * 0.12f * rad
            val ox = 1.2f * cos(TAU * sp * t); val oy = 1.2f * sin(TAU * sp * t); val ep = 0.35f
            WarpFn { x, y, o ->
                val xx = x / sc; val yy = y / sc
                val gx = (d3Psi(xx + ep, yy, ox, oy) - d3Psi(xx - ep, yy, ox, oy)) / (2f * ep)
                val gy = (d3Psi(xx, yy + ep, ox, oy) - d3Psi(xx, yy - ep, ox, oy)) / (2f * ep)
                o[0] = x + a * gy; o[1] = y - a * gx
                o[3] = 0.05f * amt * (gx + gy)
            }
        },
        clip = false,
    )
    fx(
        ModType.OIL_SWIRL_WARP, "Oil swirl warp", D, "Marbled swirling flows that keep folding into each other, like oil on water.",
        listOf(amount(def = 0.6f), size("Swirl size", 0.5f), speed("Swirls", 1, 4, 1), seed()),
        warp {
            val sc = ((0.2f + p("size") * 0.9f) * rad).coerceAtLeast(2f); val a = amt * 0.12f * rad
            val an = TAU * sp * t
            val o1x = 1.3f * cos(an); val o1y = 1.3f * sin(an); val o2x = 1.3f * cos(1f - an); val o2y = 1.3f * sin(1f - an)
            WarpFn { x, y, o ->
                val xx = x / sc; val yy = y / sc
                val n1 = noise(xx + o1x, yy + o1y, 91) - 0.5f; val n2 = noise(xx + 5.2f + o1x, yy + 1.3f + o1y, 92) - 0.5f
                val x2 = xx + 3f * n1; val y2 = yy + 3f * n2
                val m1 = noise(x2 + o2x, y2 + o2y, 93) - 0.5f; val m2 = noise(x2 + 1.7f + o2x, y2 + 9.2f + o2y, 94) - 0.5f
                o[0] = x + a * (2f * m1 + n1); o[1] = y + a * (2f * m2 + n2)
                o[3] = 0.1f * amt * (m1 - m2)
            }
        },
        clip = false,
    )
    fx(
        ModType.UNDERWATER_WOBBLE, "Underwater wobble", D, "A slow, broad lens shimmer with soft caustic light, like looking through a pool.",
        listOf(amount(def = 0.5f), size("Wave scale", 0.5f), speed("Waves", 1, 4, 1)),
        warp {
            val lam = ((0.3f + p("size") * 1.2f) * rad).coerceAtLeast(4f); val kf = TAU / lam
            val ph = TAU * sp * t; val a = amt * 0.035f * rad
            val k2 = kf * 1.13f; val k3 = kf * 0.87f
            WarpFn { x, y, o ->
                val p1 = kf * x + ph; val p2 = k2 * (-0.5f * x + 0.866f * y) - ph; val p3 = k3 * (-0.5f * x - 0.866f * y) + 2f * ph
                val c1 = cos(p1); val c2 = cos(p2); val c3 = cos(p3)
                val gx = kf * c1 - 0.5f * k2 * c2 - 0.5f * k3 * c3
                val gy = 0.866f * k2 * c2 - 0.866f * k3 * c3
                o[0] = x + a * gx / kf; o[1] = y + a * gy / kf
                val hs = sin(p1) + sin(p2) + sin(p3)
                o[3] = 0.12f * amt * (max(0f, hs - 1f) * 0.8f - 0.15f)
            }
        },
        clip = false,
    )

    // ---- textured glass ----------------------------------------------------------------------------
    fx(
        ModType.FOGGY_GLASS_WARP, "Foggy glass warp", D, "Soft frosted refraction: fine grainy offsets plus slow small waves, slightly brightened.",
        listOf(amount(def = 0.5f), size("Frost", 0.4f), speed("Drift", 0, 4, 1), seed()),
        warp {
            val sc = ((0.01f + p("size") * 0.06f) * u).coerceAtLeast(1f); val sc2 = sc * 6f
            val a = amt * 0.02f * u; val a2 = amt * 0.015f * u
            val ox = 1.2f * cos(TAU * sp * t); val oy = 1.2f * sin(TAU * sp * t)
            WarpFn { x, y, o ->
                val f1 = noise(x / sc, y / sc, 101) - 0.5f; val f2 = noise(x / sc + 3.7f, y / sc + 8.1f, 102) - 0.5f
                val xx = x / sc2 + ox; val yy = y / sc2 + oy
                val w1 = noise(xx, yy, 103) - 0.5f; val w2 = noise(xx + 5.5f, yy + 2.2f, 104) - 0.5f
                o[0] = x + 2f * (a * f1 + a2 * w1); o[1] = y + 2f * (a * f2 + a2 * w2)
                o[3] = 0.06f * amt + 0.05f * amt * f1
            }
        },
        clip = false,
    )
    fx(
        ModType.REEDED_SLIDE, "Reeded glass slide", D, "Vertical glass flutes slide across, each one bending the view behind it.",
        listOf(amount(def = 0.6f), size("Flute width", 0.3f), speed("Slides", 0, 6, 1)),
        warp {
            val fw = ((0.04f + p("size") * 0.3f) * u).coerceAtLeast(3f); val sh = sp * t
            WarpFn { x, y, o ->
                val uu = fr((x - bounds.left) / fw + sh) * 2f - 1f
                o[0] = x - amt * 0.7f * fw * sin(PIF * 0.5f * uu)
                o[3] = amt * (0.06f - 0.16f * uu * uu + 0.05f * uu)
            }
        },
        clip = false,
    )
    fx(
        ModType.PEBBLED_GLASS, "Pebbled glass", D, "Irregular round bumps of glass magnify the scene, with a small highlight on each.",
        listOf(amount(def = 0.6f), size("Pebble size", 0.35f), speed("Sway", 0, 4, 1), seed()),
        warp {
            val cs = ((0.06f + p("size") * 0.4f) * rad).coerceAtLeast(3f); val k = amt * 0.7f
            val shx = 0.35f * cs * cos(TAU * sp * t); val shy = 0.35f * cs * sin(TAU * sp * t)
            WarpFn { x, y, o ->
                val gx = (x + shx) / cs; val gy = (y + shy) / cs
                val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
                var best = 9f; var vx = 0f; var vy = 0f; var br = 1f
                for (j in -1..1) for (i in -1..1) {
                    val ax = ix + i; val ay = iy + j
                    val qx = gx - (ax + 0.2f + 0.6f * hash(ax, ay, 111)); val qy = gy - (ay + 0.2f + 0.6f * hash(ax, ay, 112))
                    val pr = 0.45f + 0.2f * hash(ax, ay, 113)
                    val sc = sqrt(qx * qx + qy * qy) / pr
                    if (sc < best) { best = sc; vx = qx; vy = qy; br = pr }
                }
                if (best < 1f) {
                    val hg = sqrt(1f - best * best)
                    o[0] = x - vx * cs * k * hg; o[1] = y - vy * cs * k * hg
                    val lx = vx / br + 0.35f; val ly = vy / br + 0.35f
                    o[3] = 0.12f * amt * (hg - 0.5f) + 0.25f * amt * cl(1f - (lx * lx + ly * ly) * 8f)
                } else o[3] = -0.05f * amt
            }
        },
        clip = false,
    )
    fx(
        ModType.CATHEDRAL_WARP, "Frosted cathedral warp", D, "Old textured church glass: large rounded lumps bend the view over a fine frosted grain.",
        listOf(amount(def = 0.6f), size("Lump size", 0.6f), speed("Shift", 0, 4, 0), seed()),
        warp {
            val sc = ((0.2f + p("size") * 0.9f) * rad).coerceAtLeast(4f); val a = amt * 0.1f * rad
            val st = (sc * 0.08f).coerceAtLeast(1f); val at = amt * 0.012f * rad
            val ox = 0.8f * cos(TAU * sp * t); val oy = 0.8f * sin(TAU * sp * t); val ep = 0.3f
            WarpFn { x, y, o ->
                val xx = x / sc; val yy = y / sc
                val gx = (d3Lump(xx + ep, yy, ox, oy) - d3Lump(xx - ep, yy, ox, oy)) / (2f * ep)
                val gy = (d3Lump(xx, yy + ep, ox, oy) - d3Lump(xx, yy - ep, ox, oy)) / (2f * ep)
                val tx = noise(x / st, y / st, 123) - 0.5f; val ty = noise(x / st + 4.4f, y / st + 1.9f, 124) - 0.5f
                o[0] = x - a * gx + at * tx; o[1] = y - a * gy + at * ty
                o[3] = -0.06f * amt * (gx + gy) + 0.03f * amt
            }
        },
        clip = false,
    )
    fx(
        ModType.SPINNING_STRIPS, "Spinning strips", D, "Each vertical strip turns around its own axis like a rotating sign, in a wave.",
        listOf(amount("Depth", 0.6f), n("strips", "Strips", 2, 24, 8, TrackHint.PLAIN), speed("Turns", 1, 4, 1), f("stagger", "Wave", 0f, 1f, 0.5f)),
        warp {
            val ns = i("strips").coerceAtLeast(1); val sw = bounds.width().coerceAtLeast(1f) / ns
            val stg = p("stagger"); val hw = sw * 0.5f
            WarpFn { x, y, o ->
                val si = floor((x - bounds.left) / sw)
                val sc = bounds.left + (si + 0.5f) * sw
                val ph = TAU * (sp * t - stg * si / ns)
                val c = cos(ph); val s = sin(ph)
                if (abs(c) < 0.03f) { o[2] = 0f; return@WarpFn }
                val lx = (x - sc) / c
                if (abs(lx) > hw) { o[2] = 0f; return@WarpFn }
                o[0] = sc + lx
                o[1] = cy + (y - cy) / (1f + amt * 0.2f * s * lx / hw)
                o[3] = amt * 0.3f * (abs(c) - 1f) + if (c < 0f) -0.15f * amt else 0f
            }
        },
        clip = false,
    )
}
